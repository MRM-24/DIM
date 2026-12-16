package com.dim.android.studio.data

import android.content.Context
import com.dim.android.gemini.DiarizedTranscriptResult
import com.dim.android.security.KeystoreCrypto
import com.dim.android.security.SecurityGuards
import com.dim.android.studio.model.RecordingSession
import com.dim.android.studio.model.RecordingStatus
import com.dim.android.studio.model.TranscriptSegment
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

interface SessionCipher {
  fun encrypt(plaintext: String): String

  fun decrypt(stored: String): String
}

object KeystoreSessionCipher : SessionCipher {
  private const val ENC_PREFIX = "enc_v1:"

  override fun encrypt(plaintext: String): String {
    if (plaintext.isBlank()) return ""
    return ENC_PREFIX + KeystoreCrypto.encrypt(plaintext)
  }

  override fun decrypt(stored: String): String {
    if (stored.isBlank()) return ""
    return if (stored.startsWith(ENC_PREFIX)) {
      KeystoreCrypto.decrypt(stored.removePrefix(ENC_PREFIX))
    } else {
      stored
    }
  }
}

/**
 * Stores room recording `.m4a` audio files in `filesDir/recordings` and Keystore-encrypted
 * session metadata + diarized segments + speaker renames + bookmark pins in `filesDir/recordings_meta`.
 */
class StudioRepository internal constructor(
  private val recordingsDir: File,
  private val metaDir: File,
  private val cipher: SessionCipher = KeystoreSessionCipher,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
  constructor(context: Context) : this(
    recordingsDir = File(context.applicationContext.filesDir, RECORDINGS_DIR),
    metaDir = File(context.applicationContext.filesDir, META_DIR),
    cipher = KeystoreSessionCipher,
  )

  private val ioScope = CoroutineScope(SupervisorJob() + ioDispatcher)
  private val fileMutex = Mutex()
  private val json = Json { ignoreUnknownKeys = true }

  private val _sessions = MutableStateFlow<List<RecordingSession>>(emptyList())
  val sessions: StateFlow<List<RecordingSession>> = _sessions.asStateFlow()

  init {
    refreshAsync()
  }

  fun refreshAsync() {
    ioScope.launch { refresh() }
  }

  suspend fun refresh(): List<RecordingSession> =
    withContext(ioDispatcher) {
      fileMutex.withLock {
        val loaded = readAllLocked(normalizeStaleTranscribing = true)
        _sessions.value = loaded
        loaded
      }
    }

  fun createPendingAudioFile(sessionId: String): File {
    if (!recordingsDir.exists()) recordingsDir.mkdirs()
    val safeId = sanitizeId(sessionId)
    return File(recordingsDir, "rec_$safeId.m4a")
  }

  fun createImportedAudioFile(sessionId: String, extension: String): File {
    if (!recordingsDir.exists()) recordingsDir.mkdirs()
    val safeId = sanitizeId(sessionId)
    val cleanExt = extension.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "m4a" }.take(6)
    return File(recordingsDir, "imp_${safeId}.$cleanExt")
  }

  fun audioFileFor(session: RecordingSession): File {
    if (!recordingsDir.exists()) recordingsDir.mkdirs()
    val safeName = File(session.audioFileName).name
    return File(recordingsDir, safeName)
  }

  suspend fun saveNewRecording(
    id: String,
    title: String,
    createdAtMs: Long,
    durationMs: Long,
    audioFileName: String,
    bookmarks: List<Long> = emptyList(),
  ): RecordingSession =
    withContext(ioDispatcher) {
      val cleanId = sanitizeId(id)
      val session =
        RecordingSession(
          id = cleanId,
          title = title.trim().ifEmpty { "Room Recording" },
          createdAtMs = createdAtMs,
          durationMs = durationMs.coerceAtLeast(0L),
          audioFileName = File(audioFileName).name,
          bookmarks = bookmarks.filter { it >= 0L }.distinct().sorted(),
          status = RecordingStatus.READY,
        )
      fileMutex.withLock {
        writeSessionLocked(session)
        _sessions.value = readAllLocked(normalizeStaleTranscribing = false)
      }
      session
    }

  suspend fun markTranscribing(sessionId: String): RecordingSession? =
    updateSession(sessionId) { session ->
      session.copy(
        status = RecordingStatus.TRANSCRIBING,
        errorMessage = null,
      )
    }

  suspend fun saveDiarizedResult(
    sessionId: String,
    result: DiarizedTranscriptResult,
  ): RecordingSession? =
    updateSession(sessionId) { session ->
      val existingAliases = session.speakerAliases
      val segments =
        result.segments.mapIndexedNotNull { idx, turn ->
          val cleanText = turn.text.trim()
          if (cleanText.isEmpty()) return@mapIndexedNotNull null
          val speakerKey = turn.speaker.trim().ifEmpty { "Speaker 1" }
          val speakerLabel =
            existingAliases[speakerKey]?.trim()?.takeIf { it.isNotEmpty() } ?: speakerKey
          val start = turn.startMs.coerceAtLeast(0L)
          val end = maxOf(turn.endMs, start)
          TranscriptSegment(
            id = "${session.id}_seg_$idx",
            speakerKey = speakerKey,
            speakerLabel = speakerLabel,
            startMs = start,
            endMs = end,
            text = cleanText,
          )
        }
      session.copy(
        summary = result.summary.trim(),
        segments = segments,
        status = RecordingStatus.TRANSCRIBED,
        errorMessage = null,
      )
    }

  suspend fun markError(sessionId: String, errorMessage: String): RecordingSession? =
    updateSession(sessionId) { session ->
      val safeMsg = SecurityGuards.sanitizeErrorMessage(errorMessage, "Transcription failed")
      session.copy(
        status = RecordingStatus.ERROR,
        errorMessage = safeMsg,
      )
    }

  suspend fun renameSession(sessionId: String, newTitle: String): RecordingSession? {
    val cleanTitle = newTitle.trim()
    if (cleanTitle.isEmpty()) return null
    return updateSession(sessionId) { session ->
      session.copy(title = cleanTitle.take(120))
    }
  }

  suspend fun renameSpeaker(
    sessionId: String,
    speakerKey: String,
    newName: String,
  ): RecordingSession? {
    val cleanKey = speakerKey.trim()
    if (cleanKey.isEmpty()) return null
    val cleanName = newName.trim()
    return updateSession(sessionId) { session ->
      val nextAliases = session.speakerAliases.toMutableMap()
      val effectiveLabel =
        if (cleanName.isEmpty() || cleanName == cleanKey) {
          nextAliases.remove(cleanKey)
          cleanKey
        } else {
          nextAliases[cleanKey] = cleanName.take(60)
          cleanName.take(60)
        }
      val nextSegments =
        session.segments.map { seg ->
          if (seg.speakerKey.trim() == cleanKey) {
            seg.copy(speakerLabel = effectiveLabel)
          } else {
            seg
          }
        }
      session.copy(
        speakerAliases = nextAliases,
        segments = nextSegments,
      )
    }
  }

  suspend fun addBookmark(sessionId: String, positionMs: Long): RecordingSession? {
    val clamped = positionMs.coerceAtLeast(0L)
    return updateSession(sessionId) { session ->
      val nextBookmarks = (session.bookmarks + clamped).distinct().sorted()
      session.copy(bookmarks = nextBookmarks)
    }
  }

  suspend fun deleteSession(sessionId: String) {
    withContext(ioDispatcher) {
      val cleanId = sanitizeId(sessionId)
      fileMutex.withLock {
        val metaFile = metaFileForId(cleanId)
        val existing = readMetaFileLocked(metaFile)
        if (existing != null) {
          runCatching { audioFileFor(existing).delete() }
        }
        runCatching { metaFile.delete() }
        _sessions.value = readAllLocked(normalizeStaleTranscribing = false)
      }
    }
  }

  private suspend fun updateSession(
    sessionId: String,
    transform: (RecordingSession) -> RecordingSession,
  ): RecordingSession? =
    withContext(ioDispatcher) {
      val cleanId = sanitizeId(sessionId)
      fileMutex.withLock {
        val current = readMetaFileLocked(metaFileForId(cleanId)) ?: return@withContext null
        val updated = transform(current)
        writeSessionLocked(updated)
        _sessions.value = readAllLocked(normalizeStaleTranscribing = false)
        updated
      }
    }

  private fun readAllLocked(normalizeStaleTranscribing: Boolean): List<RecordingSession> {
    if (!metaDir.exists()) return emptyList()
    val files = metaDir.listFiles { _, name -> name.endsWith(META_EXT) } ?: return emptyList()
    val items = mutableListOf<RecordingSession>()
    for (file in files) {
      val parsed = readMetaFileLocked(file) ?: continue
      val normalized =
        if (normalizeStaleTranscribing && parsed.status == RecordingStatus.TRANSCRIBING) {
          val fallbackStatus =
            if (parsed.segments.isNotEmpty()) RecordingStatus.TRANSCRIBED else RecordingStatus.READY
          parsed.copy(status = fallbackStatus).also { writeSessionLocked(it) }
        } else {
          parsed
        }
      items.add(normalized)
    }
    return items.sortedByDescending { it.createdAtMs }
  }

  private fun readMetaFileLocked(file: File): RecordingSession? {
    if (!file.exists() || !file.isFile) return null
    return runCatching {
      val raw = file.readText(Charsets.UTF_8).trim()
      if (raw.isEmpty()) return null
      val decrypted = cipher.decrypt(raw)
      if (decrypted.isBlank()) return null
      json.decodeFromString<RecordingSession>(decrypted)
    }.getOrNull()
  }

  private fun writeSessionLocked(session: RecordingSession) {
    if (!metaDir.exists()) metaDir.mkdirs()
    val target = metaFileForId(session.id)
    val tmp = File(metaDir, "${sanitizeId(session.id)}$META_EXT.tmp")
    val encoded = json.encodeToString(session)
    val encrypted = cipher.encrypt(encoded)
    tmp.writeText(encrypted, Charsets.UTF_8)
    if (target.exists()) {
      target.delete()
    }
    if (!tmp.renameTo(target)) {
      target.writeText(encrypted, Charsets.UTF_8)
      tmp.delete()
    }
  }

  private fun metaFileForId(id: String): File = File(metaDir, "${sanitizeId(id)}$META_EXT")

  private fun sanitizeId(raw: String): String =
    raw.replace(Regex("[^A-Za-z0-9_-]"), "_").ifEmpty { "session" }

  companion object {
    private const val RECORDINGS_DIR = "recordings"
    private const val META_DIR = "recordings_meta"
    private const val META_EXT = ".meta"

    @Volatile private var instance: StudioRepository? = null

    fun getInstance(context: Context): StudioRepository {
      return instance
        ?: synchronized(this) {
          instance
            ?: StudioRepository(context.applicationContext).also { created ->
              instance = created
            }
        }
    }
  }
}
