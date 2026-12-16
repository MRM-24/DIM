package com.dim.android.freebies.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dim.android.freebies.model.FreebieOffer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.freebiesDataStore by preferencesDataStore(name = "dim_freebies_store")

data class CachedFreebiesBundle(
  val liveOffers: List<FreebieOffer> = emptyList(),
  val lastUpdatedMs: Long = 0L,
  val savedIds: Set<String> = emptySet(),
  val claimedIds: Set<String> = emptySet(),
  val seenIds: Set<String> = emptySet(),
  val alertsEnabled: Boolean = true,
)

class FreebiesRepository(private val context: Context) {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  val cacheFlow: Flow<CachedFreebiesBundle> =
    context.freebiesDataStore.data.map { prefs ->
      val live =
        prefs[KEY_LIVE_OFFERS_JSON]?.let { raw ->
          runCatching { json.decodeFromString<List<FreebieOffer>>(raw) }.getOrNull()
        }.orEmpty()
      CachedFreebiesBundle(
        liveOffers = live,
        lastUpdatedMs = prefs[KEY_LAST_UPDATED_MS] ?: 0L,
        savedIds = prefs[KEY_SAVED_IDS].orEmpty(),
        claimedIds = prefs[KEY_CLAIMED_IDS].orEmpty(),
        seenIds = prefs[KEY_SEEN_IDS].orEmpty(),
        alertsEnabled = prefs[KEY_ALERTS_ENABLED] ?: true,
      )
    }

  suspend fun saveLiveOffers(offers: List<FreebieOffer>, updatedAtMs: Long, markSeenIds: Set<String>) {
    context.freebiesDataStore.edit { prefs ->
      prefs[KEY_LIVE_OFFERS_JSON] = json.encodeToString(offers)
      prefs[KEY_LAST_UPDATED_MS] = updatedAtMs
      val existingSeen = prefs[KEY_SEEN_IDS].orEmpty()
      prefs[KEY_SEEN_IDS] = (existingSeen + markSeenIds).take(200).toSet()
    }
  }

  suspend fun toggleSaved(offerId: String) {
    context.freebiesDataStore.edit { prefs ->
      val cur = prefs[KEY_SAVED_IDS].orEmpty().toMutableSet()
      if (!cur.add(offerId)) cur.remove(offerId)
      prefs[KEY_SAVED_IDS] = cur
    }
  }

  suspend fun toggleClaimed(offerId: String) {
    context.freebiesDataStore.edit { prefs ->
      val cur = prefs[KEY_CLAIMED_IDS].orEmpty().toMutableSet()
      if (!cur.add(offerId)) cur.remove(offerId)
      prefs[KEY_CLAIMED_IDS] = cur
    }
  }

  suspend fun markClaimed(offerId: String) {
    context.freebiesDataStore.edit { prefs ->
      val cur = prefs[KEY_CLAIMED_IDS].orEmpty().toMutableSet()
      cur.add(offerId)
      prefs[KEY_CLAIMED_IDS] = cur
    }
  }

  suspend fun setSavedIds(ids: Set<String>) {
    context.freebiesDataStore.edit { prefs ->
      prefs[KEY_SAVED_IDS] = ids
    }
  }

  suspend fun setAlertsEnabled(enabled: Boolean) {
    context.freebiesDataStore.edit { prefs ->
      prefs[KEY_ALERTS_ENABLED] = enabled
    }
  }

  companion object {
    private val KEY_LIVE_OFFERS_JSON = stringPreferencesKey("freebies_live_v1")
    private val KEY_LAST_UPDATED_MS = longPreferencesKey("freebies_updated_ms_v1")
    private val KEY_SAVED_IDS = stringSetPreferencesKey("freebies_saved_ids_v1")
    private val KEY_CLAIMED_IDS = stringSetPreferencesKey("freebies_claimed_ids_v1")
    private val KEY_SEEN_IDS = stringSetPreferencesKey("freebies_seen_ids_v1")
    private val KEY_ALERTS_ENABLED = booleanPreferencesKey("freebies_alerts_enabled_v1")
  }
}
