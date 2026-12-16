package com.dim.android.studio.ui

import android.app.Application
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dim.android.data.DictationSettings
import com.dim.android.gemini.DiarizationClient
import com.dim.android.security.SecurityGuards
import com.dim.android.studio.audio.PlaybackSeekMath
import com.dim.android.studio.audio.RoomAudioPlayer
import com.dim.android.studio.audio.RoomPlaybackState
import com.dim.android.studio.data.StudioRepository
import com.dim.android.studio.export.TranscriptExporter
import com.dim.android.studio.model.ExportFormat
import com.dim.android.studio.model.RecordingSession
import com.dim.android.studio.model.TranscriptSegment
import com.dim.android.studio.service.RoomRecorderRuntime
import com.dim.android.studio.service.RoomRecorderService
import com.dim.android.studio.service.RoomRecorderState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

class StudioViewModel(application: Application) : AndroidViewModel(application) {
  private val appCtx: Context
    get() = getApplication<Application>().applicationContext

  private val repository = StudioRepository.getInstance(appCtx)
  private val audioPlayer = RoomAudioPlayer()
  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(180, TimeUnit.SECONDS)
      .writeTimeout(120, TimeUnit.SECONDS)
      .build()
  private val diarizationClient = DiarizationClient(httpClient)
  private val transcriptionJobs = mutableMapOf<String, Job>()

  val sessions: StateFlow<List<RecordingSession>> = repository.sessions
  val recorderState: StateFlow<RoomRecorderState> = RoomRecorderRuntime.state
  val playbackState: StateFlow<RoomPlaybackState> = audioPlayer.state

  private val _selectedSessionId = MutableStateFlow<String?>(null)
  val selectedSessionId: StateFlow<String?> = _selectedSessionId.asStateFlow()

  private val _autoScrollEnabled = MutableStateFlow(true)
  val autoScrollEnabled: StateFlow<Boolean> = _autoScrollEnabled.asStateFlow()

  private val _seekJumpSignal = MutableStateFlow(0)
  val seekJumpSignal: StateFlow<Int> = _seekJumpSignal.asStateFlow()


  fun importAudioFromUri(
    uri: Uri,
    onFeedback: (String) -> Unit,
  ) {
    viewModelScope.launch {
      val result =
        withContext(Dispatchers.IO) {
          runCatching {
            val resolver = appCtx.contentResolver
            var displayName = "Imported Audio"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
              if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                  val raw = cursor.getString(idx)
                  if (!raw.isNullOrBlank()) displayName = raw
                }
              }
            }
            val extFromName = displayName.substringAfterLast('.', "").lowercase()
            val mime = resolver.getType(uri).orEmpty().lowercase()
            val ext =
              when {
                extFromName in setOf("m4a", "mp3", "wav", "ogg", "aac", "flac", "webm", "amr", "3gp", "opus") -> extFromName
                "mpeg" in mime || "mp3" in mime -> "mp3"
                "wav" in mime -> "wav"
                "ogg" in mime -> "ogg"
                "flac" in mime -> "flac"
                "webm" in mime -> "webm"
                else -> "m4a"
              }
            val cleanTitle = displayName.substringBeforeLast('.').trim().ifBlank { "Imported Audio" }
            val sessionId = UUID.randomUUID().toString()
            val destFile = repository.createImportedAudioFile(sessionId, ext)

            resolver.openInputStream(uri)?.use { input ->
              destFile.outputStream().use { output ->
                input.copyTo(output)
              }
            } ?: error("Could not read selected audio file")

            if (!destFile.exists() || destFile.length() == 0L) {
              destFile.delete()
              error("Selected audio file is empty")
            }

            val durationMs =
              runCatching {
                val mmr = MediaMetadataRetriever()
                try {
                  mmr.setDataSource(destFile.absolutePath)
                  mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                } finally {
                  mmr.release()
                }
              }.getOrDefault(0L)

            repository.saveNewRecording(
              id = sessionId,
              title = cleanTitle,
              createdAtMs = System.currentTimeMillis(),
              durationMs = durationMs,
              audioFileName = destFile.name,
            )
          }
        }
      result
        .onSuccess { session ->
          onFeedback("Imported '${session.title}' — tap Transcribe to diarize")
        }
        .onFailure { err ->
          onFeedback(err.message ?: "Could not import audio file")
        }
    }
  }

  fun startRecording(title: String? = null) {
    if (audioPlayer.state.value.isPlaying) {
      audioPlayer.pause()
    }
    RoomRecorderService.start(appCtx, title)
  }

  fun pauseRecording() {
    RoomRecorderService.pause(appCtx)
  }

  fun resumeRecording() {
    RoomRecorderService.resume(appCtx)
  }

  fun bookmarkMoment() {
    RoomRecorderService.bookmark(appCtx)
  }

  fun stopAndSaveRecording() {
    RoomRecorderService.stopAndSave(appCtx)
  }

  fun cancelRecording() {
    RoomRecorderService.cancel(appCtx)
  }

  fun consumeCompletedRecording() {
    RoomRecorderRuntime.consumeCompletedSessionId()
  }

  fun clearRecorderError() {
    RoomRecorderRuntime.clearError()
  }

  fun openPlayer(sessionId: String, autoPlay: Boolean = false) {
    val session = sessions.value.firstOrNull { it.id == sessionId } ?: return
    _selectedSessionId.value = sessionId
    val curPlayback = audioPlayer.state.value
    if (curPlayback.loadedSessionId != sessionId || (!curPlayback.isPrepared && !curPlayback.isPreparing)) {
      audioPlayer.load(
        sessionId = sessionId,
        audioFile = repository.audioFileFor(session),
        fallbackDurationMs = session.durationMs,
        autoPlay = autoPlay,
      )
    } else if (autoPlay && !curPlayback.isPlaying) {
      audioPlayer.play()
    }
  }

  fun closePlayer() {
    audioPlayer.pause()
    _selectedSessionId.value = null
  }

  fun togglePlayPause() {
    val activeId = _selectedSessionId.value ?: return
    val curPlayback = audioPlayer.state.value
    if (curPlayback.loadedSessionId != activeId || (!curPlayback.isPrepared && !curPlayback.isPreparing)) {
      openPlayer(activeId, autoPlay = true)
    } else {
      audioPlayer.togglePlayPause()
    }
  }

  fun seekTo(ms: Long) {
    audioPlayer.seekTo(ms)
    _seekJumpSignal.value += 1
  }

  fun seekBackward10s() {
    audioPlayer.seekBy(-SEEK_STEP_MS)
    _seekJumpSignal.value += 1
  }

  fun seekForward10s() {
    audioPlayer.seekBy(SEEK_STEP_MS)
    _seekJumpSignal.value += 1
  }

  fun seekToSegment(segment: TranscriptSegment) {
    val activeId = _selectedSessionId.value ?: return
    val session = sessions.value.firstOrNull { it.id == activeId } ?: return
    val curPlayback = audioPlayer.state.value
    val targetMs = segment.startMs.coerceAtLeast(0L)
    if (curPlayback.loadedSessionId != activeId || (!curPlayback.isPrepared && !curPlayback.isPreparing)) {
      audioPlayer.load(
        sessionId = activeId,
        audioFile = repository.audioFileFor(session),
        fallbackDurationMs = session.durationMs,
        autoPlay = true,
        initialPositionMs = targetMs,
      )
    } else {
      audioPlayer.seekTo(targetMs)
      if (!curPlayback.isPlaying) {
        audioPlayer.play()
      }
    }
    _seekJumpSignal.value += 1
  }

  fun cyclePlaybackSpeed() {
    val next = PlaybackSeekMath.nextSpeed(audioPlayer.state.value.speed)
    audioPlayer.setSpeed(next)
  }

  fun setSpeed(speed: Float) {
    audioPlayer.setSpeed(speed)
  }

  fun toggleAutoScroll() {
    _autoScrollEnabled.value = !_autoScrollEnabled.value
  }

  fun addBookmarkDuringPlayback(sessionId: String, positionMs: Long) {
    viewModelScope.launch {
      repository.addBookmark(sessionId, positionMs)
    }
  }

  fun renameRecording(sessionId: String, newTitle: String) {
    viewModelScope.launch {
      repository.renameSession(sessionId, newTitle)
    }
  }

  fun renameSpeaker(sessionId: String, speakerKey: String, newName: String) {
    viewModelScope.launch {
      repository.renameSpeaker(sessionId, speakerKey, newName)
    }
  }

  fun deleteRecording(sessionId: String) {
    transcriptionJobs.remove(sessionId)?.cancel()
    if (audioPlayer.state.value.loadedSessionId == sessionId) {
      audioPlayer.release()
    }
    if (_selectedSessionId.value == sessionId) {
      _selectedSessionId.value = null
    }
    viewModelScope.launch {
      repository.deleteSession(sessionId)
    }
  }

  fun transcribeAndDiarize(
    sessionId: String,
    settings: DictationSettings,
    speakerHintCount: Int? = null,
    onMissingApiKey: () -> Unit,
    onFeedback: (String) -> Unit,
  ) {
    if (settings.activeApiKey().isBlank()) {
      onFeedback("Add your ${settings.provider.shortLabel} API key in Settings first.")
      onMissingApiKey()
      return
    }
    if (transcriptionJobs[sessionId]?.isActive == true) {
      return
    }
    val session = sessions.value.firstOrNull { it.id == sessionId } ?: return
    val audioFile = repository.audioFileFor(session)
    if (!audioFile.exists() || audioFile.length() == 0L) {
      viewModelScope.launch {
        repository.markError(sessionId, "Audio file is missing on device.")
        onFeedback("Audio file is missing on device.")
      }
      return
    }

    val job =
      viewModelScope.launch {
        repository.markTranscribing(sessionId)
        try {
          val result =
            diarizationClient.transcribeAndDiarizeRecording(
              audioFile = audioFile,
              mimeType =
                when (audioFile.extension.lowercase()) {
                  "mp3" -> "audio/mpeg"
                  "wav" -> "audio/wav"
                  "ogg", "opus" -> "audio/ogg"
                  "flac" -> "audio/flac"
                  "webm" -> "audio/webm"
                  "aac" -> "audio/aac"
                  "amr" -> "audio/amr"
                  "3gp" -> "audio/3gpp"
                  else -> AUDIO_MIME_MP4
                },
              durationMs = session.durationMs,
              settings = settings,
              speakerHintCount = speakerHintCount,
            )
          repository.saveDiarizedResult(sessionId, result)
          val count = result.segments.size
          onFeedback(
            if (count > 0) "Transcript ready ($count dialogue turns)"
            else "Transcription finished (no speech detected)",
          )
        } catch (ce: CancellationException) {
          throw ce
        } catch (t: Throwable) {
          val safeMsg = SecurityGuards.sanitizeErrorMessage(t.message, "Transcription failed")
          repository.markError(sessionId, safeMsg)
          onFeedback(safeMsg)
        } finally {
          transcriptionJobs.remove(sessionId)
        }
      }
    transcriptionJobs[sessionId] = job
  }

  fun buildExportContent(session: RecordingSession, format: ExportFormat): String =
    TranscriptExporter.export(session, format)

  fun suggestedExportFileName(session: RecordingSession, format: ExportFormat): String =
    TranscriptExporter.sanitizeFileName(session.title, format)

  fun createShareIntent(session: RecordingSession, format: ExportFormat): Intent {
    val content = TranscriptExporter.export(session, format)
    val exportDir = File(appCtx.cacheDir, EXPORTS_CACHE_DIR).apply { if (!exists()) mkdirs() }
    val fileName = TranscriptExporter.sanitizeFileName(session.title, format)
    val exportFile = File(exportDir, fileName)
    exportFile.writeText(content, Charsets.UTF_8)

    val uri =
      FileProvider.getUriForFile(
        appCtx,
        "${appCtx.packageName}.fileprovider",
        exportFile,
      )

    val sendIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = format.shareMimeType
        putExtra(Intent.EXTRA_SUBJECT, session.title)
        putExtra(Intent.EXTRA_STREAM, uri)
        if (format != ExportFormat.SRT) {
          putExtra(Intent.EXTRA_TEXT, content)
        }
        clipData = ClipData.newUri(appCtx.contentResolver, session.title, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    return Intent.createChooser(sendIntent, "Share ${format.label}")
  }

  fun writeExportToUri(
    uri: Uri,
    content: String,
    onResult: (Boolean, String) -> Unit,
  ) {
    viewModelScope.launch {
      val outcome =
        withContext(Dispatchers.IO) {
          runCatching {
            val stream = appCtx.contentResolver.openOutputStream(uri)
              ?: error("Unable to open destination file")
            stream.use { out ->
              out.write(content.toByteArray(Charsets.UTF_8))
              out.flush()
            }
          }
        }
      if (outcome.isSuccess) {
        onResult(true, "Transcript exported")
      } else {
        onResult(
          false,
          SecurityGuards.sanitizeErrorMessage(outcome.exceptionOrNull()?.message, "Export failed"),
        )
      }
    }
  }

  override fun onCleared() {
    transcriptionJobs.values.forEach { it.cancel() }
    transcriptionJobs.clear()
    audioPlayer.close()
    super.onCleared()
  }

  companion object {
    const val SEEK_STEP_MS = 10_000L
    private const val AUDIO_MIME_MP4 = "audio/mp4"
    private const val EXPORTS_CACHE_DIR = "exports"
  }
}
