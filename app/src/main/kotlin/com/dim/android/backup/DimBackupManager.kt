package com.dim.android.backup

import android.content.Context
import android.net.Uri
import com.dim.android.data.AppThemeMode
import com.dim.android.data.ContextToneMode
import com.dim.android.data.LanguagePreset
import com.dim.android.data.SettingsStore
import com.dim.android.data.TranscriptionMode
import com.dim.android.data.VoiceTrigger
import com.dim.android.freebies.data.FreebiesRepository
import com.dim.android.news.data.NewsRepository
import com.dim.android.notes.data.NotesRepository
import com.dim.android.notes.model.NoteItem
import com.dim.android.radar.data.RadarRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class DimUserBackup(
  val version: Int = 1,
  val exportedAtMs: Long = System.currentTimeMillis(),
  val themeMode: String = AppThemeMode.AMOLED_DARK.name,
  val languagePreset: String = LanguagePreset.AUTO.name,
  val toneMode: String = ContextToneMode.CLEAN.name,
  val transcriptionMode: String = TranscriptionMode.SMART.name,
  val customVocabulary: List<String> = emptyList(),
  val voiceTriggers: List<VoiceTrigger> = emptyList(),
  val notes: List<NoteItem> = emptyList(),
  val newsSavedIds: List<String> = emptyList(),
  val radarSavedRepos: List<String> = emptyList(),
  val freebiesSavedIds: List<String> = emptyList(),
)

object DimBackupManager {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
  }

  suspend fun exportBackupToUri(
    context: Context,
    uri: Uri,
    settingsStore: SettingsStore,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val settings = settingsStore.settings.value
        val notes = NotesRepository(context).notesFlow.first()
        val newsBundle = NewsRepository(context).cacheFlow.first()
        val radarBundle = RadarRepository(context).cacheFlow.first()
        val freebiesBundle = FreebiesRepository(context).cacheFlow.first()

        val payload =
          DimUserBackup(
            exportedAtMs = System.currentTimeMillis(),
            themeMode = settings.themeMode.name,
            languagePreset = settings.languagePreset.name,
            toneMode = settings.toneMode.name,
            transcriptionMode = settings.transcriptionMode.name,
            customVocabulary = settings.customVocabulary,
            voiceTriggers = settings.voiceTriggers,
            notes = notes,
            newsSavedIds = newsBundle.savedIds.toList(),
            radarSavedRepos = radarBundle.savedFullNames.toList(),
            freebiesSavedIds = freebiesBundle.savedIds.toList(),
          )

        val encoded = json.encodeToString(payload)
        context.contentResolver.openOutputStream(uri)?.use { out ->
          out.write(encoded.toByteArray(Charsets.UTF_8))
          out.flush()
        } ?: error("Unable to open destination file")

        val totalBookmarks =
          payload.newsSavedIds.size + payload.radarSavedRepos.size + payload.freebiesSavedIds.size
        "Backed up ${notes.size} notes, ${settings.customVocabulary.size} vocab terms & $totalBookmarks bookmarks"
      }
    }

  suspend fun restoreBackupFromUri(
    context: Context,
    uri: Uri,
    settingsStore: SettingsStore,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val raw =
          context.contentResolver.openInputStream(uri)?.use { input ->
            input.readBytes().toString(Charsets.UTF_8)
          } ?: error("Unable to read backup file")

        val backup = json.decodeFromString<DimUserBackup>(raw)

        val theme = runCatching { AppThemeMode.valueOf(backup.themeMode) }.getOrNull()
        val lang = runCatching { LanguagePreset.valueOf(backup.languagePreset) }.getOrNull()
        val tone = runCatching { ContextToneMode.valueOf(backup.toneMode) }.getOrNull()
        val mode = runCatching { TranscriptionMode.valueOf(backup.transcriptionMode) }.getOrNull()

        settingsStore.update { cur ->
          cur.copy(
            themeMode = theme ?: cur.themeMode,
            languagePreset = lang ?: cur.languagePreset,
            toneMode = tone ?: cur.toneMode,
            transcriptionMode = mode ?: cur.transcriptionMode,
            customVocabulary =
              if (backup.customVocabulary.isNotEmpty()) backup.customVocabulary
              else cur.customVocabulary,
            voiceTriggers =
              if (backup.voiceTriggers.isNotEmpty()) backup.voiceTriggers
              else cur.voiceTriggers,
          )
        }

        if (backup.notes.isNotEmpty()) {
          NotesRepository(context).saveNotes(backup.notes)
        }
        if (backup.freebiesSavedIds.isNotEmpty()) {
          FreebiesRepository(context).setSavedIds(backup.freebiesSavedIds.toSet())
        }
        val newsRepo = NewsRepository(context)
        val existingNews = newsRepo.cacheFlow.first().savedIds
        for (id in backup.newsSavedIds) {
          if (id !in existingNews) newsRepo.toggleSaved(id)
        }
        val radarRepo = RadarRepository(context)
        val existingRadar = radarRepo.cacheFlow.first().savedFullNames
        for (fullName in backup.radarSavedRepos) {
          if (fullName !in existingRadar) radarRepo.toggleSaved(fullName)
        }

        "Restored ${backup.notes.size} notes, ${backup.customVocabulary.size} vocab terms & settings"
      }
    }
}
