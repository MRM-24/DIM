package com.dim.android.radar.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dim.android.radar.model.RadarRepo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.radarDataStore by preferencesDataStore(name = "dim_repo_radar_store")

data class CachedRadarBundle(
  val liveRepos: List<RadarRepo> = emptyList(),
  val lastUpdatedMs: Long = 0L,
  val savedFullNames: Set<String> = emptySet(),
)

class RadarRepository(private val context: Context) {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  val cacheFlow: Flow<CachedRadarBundle> =
    context.radarDataStore.data.map { prefs ->
      val live =
        prefs[KEY_LIVE_REPOS_JSON]?.let { raw ->
          runCatching { json.decodeFromString<List<RadarRepo>>(raw) }.getOrNull()
        }.orEmpty()
      CachedRadarBundle(
        liveRepos = live,
        lastUpdatedMs = prefs[KEY_LAST_UPDATED_MS] ?: 0L,
        savedFullNames = prefs[KEY_SAVED_NAMES].orEmpty(),
      )
    }

  suspend fun saveLiveRepos(repos: List<RadarRepo>, updatedAtMs: Long) {
    context.radarDataStore.edit { prefs ->
      prefs[KEY_LIVE_REPOS_JSON] = json.encodeToString(repos)
      prefs[KEY_LAST_UPDATED_MS] = updatedAtMs
    }
  }

  suspend fun toggleSaved(fullName: String) {
    context.radarDataStore.edit { prefs ->
      val current = prefs[KEY_SAVED_NAMES].orEmpty().toMutableSet()
      if (!current.add(fullName)) {
        current.remove(fullName)
      }
      prefs[KEY_SAVED_NAMES] = current
    }
  }

  companion object {
    private val KEY_LIVE_REPOS_JSON = stringPreferencesKey("radar_live_repos_v1")
    private val KEY_LAST_UPDATED_MS = longPreferencesKey("radar_last_updated_ms_v1")
    private val KEY_SAVED_NAMES = stringSetPreferencesKey("radar_saved_names_v1")
  }
}
