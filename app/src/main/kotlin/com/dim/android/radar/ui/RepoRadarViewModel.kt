package com.dim.android.radar.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dim.android.radar.data.CachedRadarBundle
import com.dim.android.radar.data.RadarCatalog
import com.dim.android.radar.data.RadarFetcher
import com.dim.android.radar.data.RadarRepository
import com.dim.android.radar.model.RadarArea
import com.dim.android.radar.model.RadarRepo
import com.dim.android.radar.model.RadarSortMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RepoRadarUiState(
  val allRepos: List<RadarRepo> = RadarCatalog.BASELINE_REPOS,
  val filteredRepos: List<RadarRepo> = RadarCatalog.BASELINE_REPOS,
  val selectedArea: RadarArea = RadarArea.ALL,
  val sortMode: RadarSortMode = RadarSortMode.TRENDING,
  val searchQuery: String = "",
  val savedOnly: Boolean = false,
  val savedFullNames: Set<String> = emptySet(),
  val isSyncing: Boolean = false,
  val lastUpdatedMs: Long = 0L,
  val liveSearchResults: List<RadarRepo> = emptyList(),
  val isLiveSearching: Boolean = false,
)

class RepoRadarViewModel(application: Application) : AndroidViewModel(application) {
  private val repository = RadarRepository(application.applicationContext)
  private val fetcher = RadarFetcher()

  private val selectedArea = MutableStateFlow(RadarArea.ALL)
  private val sortMode = MutableStateFlow(RadarSortMode.TRENDING)
  private val searchQuery = MutableStateFlow("")
  private val savedOnly = MutableStateFlow(false)
  private val isSyncing = MutableStateFlow(false)
  private val liveSearchResults = MutableStateFlow<List<RadarRepo>>(emptyList())
  private val isLiveSearching = MutableStateFlow(false)

  private val cacheState =
    repository.cacheFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = CachedRadarBundle(),
    )

  private val filterState =
    combine(selectedArea, sortMode, searchQuery, savedOnly) { area, sort, query, saved ->
      FilterParams(area, sort, query, saved)
    }

  private val syncState =
    combine(isSyncing, liveSearchResults, isLiveSearching) { syncing, liveSearch, searching ->
      SyncParams(syncing, liveSearch, searching)
    }

  val uiState: StateFlow<RepoRadarUiState> =
    combine(cacheState, filterState, syncState) { bundle, filters, sync ->
      // Merge curated baseline + live trending + live search without duplicates (case-insensitive)
      val mergedMap = LinkedHashMap<String, RadarRepo>()
      for (repo in RadarCatalog.BASELINE_REPOS) {
        mergedMap[repo.fullName.lowercase()] = repo
      }
      for (repo in bundle.liveRepos) {
        val key = repo.fullName.lowercase()
        if (key !in mergedMap) {
          mergedMap[key] = repo
        } else {
          // Update star/fork counts from live fetch while preserving curated metadata
          val existing = mergedMap[key]!!
          mergedMap[key] = existing.copy(stars = maxOf(existing.stars, repo.stars), forks = maxOf(existing.forks, repo.forks))
        }
      }
      for (repo in sync.liveSearchResults) {
        val key = repo.fullName.lowercase()
        if (key !in mergedMap) mergedMap[key] = repo
      }

      val all = mergedMap.values.toList()
      val q = filters.searchQuery.trim().lowercase()
      val filtered =
        all.filter { repo ->
          val matchesArea =
            filters.selectedArea == RadarArea.ALL ||
              repo.areaId.equals(filters.selectedArea.id, ignoreCase = true)
          val matchesSaved = !filters.savedOnly || repo.fullName in bundle.savedFullNames
          val matchesQuery =
            q.isBlank() ||
              repo.fullName.lowercase().contains(q) ||
              repo.summary.lowercase().contains(q) ||
              repo.language?.lowercase()?.contains(q) == true ||
              repo.topics.any { it.lowercase().contains(q) } ||
              repo.replaces.any { it.lowercase().contains(q) }
          matchesArea && matchesSaved && matchesQuery
        }

      val sorted =
        when (filters.sortMode) {
          RadarSortMode.TRENDING -> filtered.sortedByDescending { it.weeklyStars }
          RadarSortMode.STARS -> filtered.sortedByDescending { it.stars }
          RadarSortMode.RECENT -> filtered.sortedByDescending { it.updatedAtIso }
          RadarSortMode.NEW_RISING ->
            filtered.sortedWith(
              compareByDescending<RadarRepo> { it.isLiveFetched }.thenByDescending { it.weeklyStars },
            )
        }

      RepoRadarUiState(
        allRepos = all,
        filteredRepos = sorted,
        selectedArea = filters.selectedArea,
        sortMode = filters.sortMode,
        searchQuery = filters.searchQuery,
        savedOnly = filters.savedOnly,
        savedFullNames = bundle.savedFullNames,
        isSyncing = sync.isSyncing,
        lastUpdatedMs = bundle.lastUpdatedMs,
        liveSearchResults = sync.liveSearchResults,
        isLiveSearching = sync.isLiveSearching,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = RepoRadarUiState(),
    )

  private var initialAutoSyncChecked = false

  fun ensureFresh() {
    if (initialAutoSyncChecked) return
    initialAutoSyncChecked = true
    viewModelScope.launch {
      val current = repository.cacheFlow.first()
      val staleMs = 6L * 3600L * 1000L
      if (current.liveRepos.isEmpty() || System.currentTimeMillis() - current.lastUpdatedMs > staleMs) {
        refreshTrending()
      }
    }
  }

  fun refreshTrending() {
    if (isSyncing.value) return
    viewModelScope.launch {
      isSyncing.value = true
      try {
        val fetched = fetcher.fetchTrendingRepos()
        if (fetched.isNotEmpty()) {
          repository.saveLiveRepos(fetched, System.currentTimeMillis())
        }
      } finally {
        isSyncing.value = false
      }
    }
  }

  fun searchGitHubLive(onComplete: (Int) -> Unit = {}) {
    val q = searchQuery.value.trim()
    if (q.isBlank() || isLiveSearching.value) return
    viewModelScope.launch {
      isLiveSearching.value = true
      try {
        val results = fetcher.searchLiveRepos(q)
        liveSearchResults.value = results
        onComplete(results.size)
      } finally {
        isLiveSearching.value = false
      }
    }
  }

  fun selectArea(area: RadarArea) {
    selectedArea.value = area
  }

  fun selectSortMode(mode: RadarSortMode) {
    sortMode.value = mode
  }

  fun setSearchQuery(query: String) {
    searchQuery.value = query
    if (query.isBlank()) liveSearchResults.value = emptyList()
  }

  fun toggleSavedOnly() {
    savedOnly.value = !savedOnly.value
  }

  fun toggleSavedRepo(fullName: String) {
    viewModelScope.launch {
      repository.toggleSaved(fullName)
    }
  }

  private data class FilterParams(
    val selectedArea: RadarArea,
    val sortMode: RadarSortMode,
    val searchQuery: String,
    val savedOnly: Boolean,
  )

  private data class SyncParams(
    val isSyncing: Boolean,
    val liveSearchResults: List<RadarRepo>,
    val isLiveSearching: Boolean,
  )
}
