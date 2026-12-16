package com.dim.android.market.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dim.android.market.model.MarketSnapshot
import com.dim.android.market.model.PriceRange
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.marketWatchDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "dim_market_watch",
)

/**
 * DataStore-backed repository for Market Watch offline price caching and
 * persistent shopping list storage.
 */
class MarketRepository(
  private val context: Context,
  private val fetcher: MarketPriceFetcher = MarketPriceFetcher(),
) {

  private val json =
    Json {
      ignoreUnknownKeys = true
      encodeDefaults = true
    }

  val snapshotFlow: Flow<MarketSnapshot> =
    context.marketWatchDataStore.data.map { prefs ->
      val raw = prefs[KEY_SNAPSHOT_JSON]
      if (raw.isNullOrBlank()) {
        defaultSnapshot()
      } else {
        runCatching { json.decodeFromString<MarketSnapshot>(raw) }
          .getOrElse { defaultSnapshot() }
      }
    }

  val cartFlow: Flow<Map<String, Double>> =
    context.marketWatchDataStore.data.map { prefs ->
      val raw = prefs[KEY_CART_JSON]
      if (raw.isNullOrBlank()) {
        emptyMap()
      } else {
        runCatching { json.decodeFromString<Map<String, Double>>(raw) }
          .getOrElse { emptyMap() }
          .filterValues { it > 0.0 }
      }
    }

  suspend fun saveCart(cart: Map<String, Double>) {
    val sanitized = cart.filterValues { it > 0.0 }
    context.marketWatchDataStore.edit { prefs ->
      prefs[KEY_CART_JSON] = json.encodeToString(sanitized)
    }
  }

  suspend fun refreshPrices(): Result<MarketSnapshot> {
    if (!isNetworkAvailable()) {
      return Result.failure(IllegalStateException("Device is offline. Showing cached prices."))
    }
    val current = snapshotFlow.first()
    val merged = MarketCatalog.mergeWithOverrides(current.items)
    val baselineRanges =
      merged
        .filter { it.isAvailable }
        .associate { it.id to PriceRange(it.minPrice, it.maxPrice) }

    val fetched = fetcher.fetchLatestFromTcb(baselineRanges)
    return fetched.map { fresh ->
      val combinedItems = current.items.toMutableMap()
      combinedItems.putAll(fresh.items)
      val updatedSnapshot = fresh.copy(items = combinedItems)
      context.marketWatchDataStore.edit { prefs ->
        prefs[KEY_SNAPSHOT_JSON] = json.encodeToString(updatedSnapshot)
      }
      updatedSnapshot
    }
  }

  fun isNetworkAvailable(): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }

  private fun defaultSnapshot(): MarketSnapshot =
    MarketSnapshot(
      updatedDate = MarketCatalog.BASELINE_UPDATED_DATE,
      lastSyncedEpochMs = 0L,
      sourceLabel = "TCB Baseline & Dhaka Retail Estimates",
      sourceUrl = MarketPriceFetcher.TCB_LISTING_URL,
      items = emptyMap(),
    )

  companion object {
    private val KEY_SNAPSHOT_JSON = stringPreferencesKey("market_snapshot_json")
    private val KEY_CART_JSON = stringPreferencesKey("market_cart_json")
  }
}
