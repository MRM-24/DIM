package com.dim.android.freebies.ui

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dim.android.MainActivity
import com.dim.android.R
import com.dim.android.freebies.data.CachedFreebiesBundle
import com.dim.android.freebies.data.FreebiesFetcher
import com.dim.android.freebies.data.FreebiesRepository
import com.dim.android.freebies.model.FreebieCategory
import com.dim.android.freebies.model.FreebieOffer
import com.dim.android.freebies.model.FreebiesCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FreebiesUiState(
  val allOffers: List<FreebieOffer> = FreebiesCatalog.CURATED_PERKS,
  val filteredOffers: List<FreebieOffer> = FreebiesCatalog.CURATED_PERKS,
  val selectedCategory: FreebieCategory = FreebieCategory.ALL,
  val searchQuery: String = "",
  val savedIds: Set<String> = emptySet(),
  val claimedIds: Set<String> = emptySet(),
  val hideClaimed: Boolean = false,
  val alertsEnabled: Boolean = true,
  val isRefreshing: Boolean = false,
  val lastUpdatedMs: Long = 0L,
)

class FreebiesViewModel(application: Application) : AndroidViewModel(application) {
  private val appCtx: Context = application.applicationContext
  private val repository = FreebiesRepository(appCtx)
  private val fetcher = FreebiesFetcher()

  private val selectedCategory = MutableStateFlow(FreebieCategory.ALL)
  private val searchQuery = MutableStateFlow("")
  private val isRefreshing = MutableStateFlow(false)
  private val hideClaimed = MutableStateFlow(false)

  private val cacheState =
    repository.cacheFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = CachedFreebiesBundle(),
    )

  val uiState: StateFlow<FreebiesUiState> =
    combine(cacheState, selectedCategory, searchQuery, isRefreshing, hideClaimed) { bundle, category, query, refreshing, hideDone ->
      val combined = bundle.liveOffers + FreebiesCatalog.CURATED_PERKS
      val q = query.trim().lowercase()
      val filtered =
        combined.filter { offer ->
          val matchesCat =
            when (category) {
              FreebieCategory.ALL -> true
              FreebieCategory.SAVED -> offer.id in bundle.savedIds
              FreebieCategory.STEAM ->
                offer.categoryKey == "games" && offer.platform.contains("steam", ignoreCase = true)
              FreebieCategory.EPIC ->
                offer.categoryKey == "games" && offer.platform.contains("epic", ignoreCase = true)
              FreebieCategory.GOG_OTHER ->
                offer.categoryKey == "games" &&
                  !offer.platform.contains("steam", ignoreCase = true) &&
                  !offer.platform.contains("epic", ignoreCase = true)
              else -> offer.categoryKey.equals(category.key, ignoreCase = true)
            }
          val matchesQuery =
            q.isBlank() ||
              offer.title.lowercase().contains(q) ||
              offer.platform.lowercase().contains(q) ||
              offer.summary.lowercase().contains(q) ||
              offer.conditions.lowercase().contains(q)
          val matchesClaimed = !hideDone || offer.id !in bundle.claimedIds
          matchesCat && matchesQuery && matchesClaimed
        }
      FreebiesUiState(
        allOffers = combined,
        filteredOffers = filtered,
        selectedCategory = category,
        searchQuery = query,
        savedIds = bundle.savedIds,
        claimedIds = bundle.claimedIds,
        hideClaimed = hideDone,
        alertsEnabled = bundle.alertsEnabled,
        isRefreshing = refreshing,
        lastUpdatedMs = bundle.lastUpdatedMs,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = FreebiesUiState(),
    )

  private var autoRefreshChecked = false

  fun ensureFresh() {
    if (autoRefreshChecked) return
    autoRefreshChecked = true
    viewModelScope.launch {
      val current = repository.cacheFlow.first()
      val staleMs = 2L * 3600L * 1000L
      if (current.liveOffers.isEmpty() || System.currentTimeMillis() - current.lastUpdatedMs > staleMs) {
        refreshNow()
      }
    }
  }

  fun refreshNow() {
    if (isRefreshing.value) return
    viewModelScope.launch {
      isRefreshing.value = true
      try {
        val before = repository.cacheFlow.first()
        val live = fetcher.fetchLiveFreeGames()
        if (live.isNotEmpty()) {
          val newlyFound =
            if (before.seenIds.isNotEmpty()) live.filter { it.id !in before.seenIds }
            else emptyList()
          repository.saveLiveOffers(
            offers = live,
            updatedAtMs = System.currentTimeMillis(),
            markSeenIds = live.map { it.id }.toSet(),
          )
          if (before.alertsEnabled && newlyFound.isNotEmpty()) {
            postNewFreebiesNotification(newlyFound)
          }
        }
      } finally {
        isRefreshing.value = false
      }
    }
  }

  fun selectCategory(category: FreebieCategory) {
    selectedCategory.value = category
  }

  fun setSearchQuery(query: String) {
    searchQuery.value = query
  }

  fun toggleSaved(offerId: String) {
    viewModelScope.launch { repository.toggleSaved(offerId) }
  }

  fun toggleClaimed(offerId: String) {
    viewModelScope.launch { repository.toggleClaimed(offerId) }
  }

  fun markClaimed(offerId: String) {
    viewModelScope.launch { repository.markClaimed(offerId) }
  }

  fun toggleHideClaimed() {
    hideClaimed.value = !hideClaimed.value
  }

  fun toggleAlerts() {
    viewModelScope.launch {
      repository.setAlertsEnabled(!cacheState.value.alertsEnabled)
    }
  }

  private fun postNewFreebiesNotification(newOffers: List<FreebieOffer>) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(appCtx, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) return
    }
    val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    val channelId = "dim_freebies_alerts"
    val channel =
      NotificationChannel(
        channelId,
        "Freebies & Game Giveaways",
        NotificationManager.IMPORTANCE_DEFAULT,
      ).apply {
        description = "Alerts when new free games or student perks are discovered"
      }
    nm.createNotificationChannel(channel)

    val top = newOffers.first()
    val title =
      if (newOffers.size == 1) "Free Now: ${top.title}"
      else "${newOffers.size} New Free Games Available"
    val body =
      if (newOffers.size == 1) "${top.platform} · Worth ${top.originalPriceUsd} (${top.endsLabel})"
      else "${top.title} (${top.originalPriceUsd}) and ${newOffers.size - 1} more on Epic/Steam/PC"

    val intent =
      Intent(appCtx, MainActivity::class.java).apply {
        putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_NEWS)
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val pi =
      PendingIntent.getActivity(
        appCtx,
        4012,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val notification =
      NotificationCompat.Builder(appCtx, channelId)
        .setSmallIcon(R.drawable.brand_logo)
        .setContentTitle(title)
        .setContentText(body)
        .setAutoCancel(true)
        .setContentIntent(pi)
        .build()
    nm.notify(4012, notification)
  }
}
