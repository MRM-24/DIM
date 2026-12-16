package com.dim.android.notes.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dim.android.notes.model.NoteItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.notesDataStore by preferencesDataStore(name = "dim_notes_store")

class NotesRepository(private val context: Context) {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  val notesFlow: Flow<List<NoteItem>> =
    context.notesDataStore.data.map { prefs ->
      val raw = prefs[KEY_NOTES_JSON] ?: return@map emptyList()
      runCatching { json.decodeFromString<List<NoteItem>>(raw) }.getOrDefault(emptyList())
    }

  suspend fun saveNotes(notes: List<NoteItem>) {
    context.notesDataStore.edit { prefs ->
      prefs[KEY_NOTES_JSON] = json.encodeToString(notes)
    }
  }

  companion object {
    private val KEY_NOTES_JSON = stringPreferencesKey("notes_json_v1")
  }
}
