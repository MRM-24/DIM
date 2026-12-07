package com.dim.android.firewall.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dim.android.DimApp
import com.dim.android.firewall.model.ActiveNetworkType
import com.dim.android.firewall.model.AppFilter
import com.dim.android.firewall.model.FirewallPreferences
import com.dim.android.firewall.model.InstalledApp
import com.dim.android.firewall.service.DimGuardVpnService
import com.dim.android.firewall.service.FirewallRuntimeState
import com.dim.android.firewall.service.RuntimeSnapshot
import com.dim.android.firewall.util.BackgroundSettingsHelper
import com.dim.android.firewall.util.NetworkMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class AppRuleRowItem(
    val app: InstalledApp,
    val blockWifi: Boolean,
    val blockMobile: Boolean,
    val wifiUnlockAtMs: Long? = null,
    val mobileUnlockAtMs: Long? = null
) {
    val isAnyBlocked: Boolean get() = blockWifi || blockMobile
    val earliestUnlockAtMs: Long?
        get() = when {
            wifiUnlockAtMs != null && mobileUnlockAtMs != null -> minOf(wifiUnlockAtMs, mobileUnlockAtMs)
            else -> wifiUnlockAtMs ?: mobileUnlockAtMs
        }
}

@Immutable
data class FirewallUiState(
    val isLoading: Boolean = true,
    val firewallEnabled: Boolean = false,
    val isVpnRunning: Boolean = false,
    val isTunnelActive: Boolean = false,
    val activeNetwork: ActiveNetworkType = ActiveNetworkType.NONE,
    val activeNetworkBlockedCount: Int = 0,
    val totalAppsWithRulesCount: Int = 0,
    val timedRulesCount: Int = 0,
    val searchQuery: String = "",
    val selectedFilter: AppFilter = AppFilter.ALL,
    val showSystemApps: Boolean = false,
    val autoStartOnBoot: Boolean = true,
    val isBatteryExempt: Boolean = true,
    val backgroundCardDismissed: Boolean = false,
    val showBackgroundHelperCard: Boolean = false,
    val visibleApps: List<AppRuleRowItem> = emptyList(),
    val allApps: List<InstalledApp> = emptyList()
) {
    val isFirewallActive: Boolean
        get() = firewallEnabled && isVpnRunning
}

class FirewallViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = (application as DimApp).firewallRepository

    private val installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    private val isLoading = MutableStateFlow(true)
    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(AppFilter.ALL)
    private val isBatteryExempt = MutableStateFlow(
        BackgroundSettingsHelper.isIgnoringBatteryOptimizations(appContext)
    )

    private val activeNetworkFlow = NetworkMonitor.observeActiveNetwork(appContext)

    private data class InstalledAppsIndex(
        val apps: List<InstalledApp>,
        val packageSet: Set<String>
    )

    private val installedAppsIndexFlow = installedApps.map { apps ->
        InstalledAppsIndex(
            apps = apps,
            packageSet = apps.mapTo(HashSet(apps.size)) { it.packageName }
        )
    }

    private data class CoreInputs(
        val appsIndex: InstalledAppsIndex,
        val loading: Boolean,
        val prefs: FirewallPreferences,
        val network: ActiveNetworkType,
        val snapshot: RuntimeSnapshot
    )

    private val coreInputsFlow = combine(
        installedAppsIndexFlow,
        isLoading,
        repository.preferencesFlow,
        activeNetworkFlow,
        FirewallRuntimeState.snapshot
    ) { appsIndex, loading, prefs, network, snapshot ->
        CoreInputs(
            appsIndex = appsIndex,
            loading = loading,
            prefs = prefs,
            network = network,
            snapshot = snapshot
        )
    }

    val uiState: StateFlow<FirewallUiState> = combine(
        coreInputsFlow,
        searchQuery,
        selectedFilter,
        isBatteryExempt
    ) { core, query, filter, batteryExempt ->
        buildFirewallUiState(
            apps = core.appsIndex.apps,
            installedPackageSet = core.appsIndex.packageSet,
            isLoading = core.loading,
            prefs = core.prefs,
            activeNetwork = core.network,
            snapshot = core.snapshot,
            searchQuery = query,
            selectedFilter = filter,
            isBatteryExempt = batteryExempt
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = FirewallUiState()
        )

    init {
        viewModelScope.launch { repository.pruneExpiredRules() }
        refreshApps()
    }

    fun refreshApps() {
        viewModelScope.launch {
            isLoading.value = true
            installedApps.value = repository.loadInstalledApps()
            isLoading.value = false
        }
    }

    fun refreshBatteryStatus() {
        isBatteryExempt.value = BackgroundSettingsHelper.isIgnoringBatteryOptimizations(appContext)
        viewModelScope.launch { repository.pruneExpiredRules() }
    }

    fun onSearchQueryChanged(query: String) {
        searchQuery.value = query
    }

    fun onFilterSelected(filter: AppFilter) {
        selectedFilter.value = filter
        if (filter == AppFilter.SYSTEM && !uiState.value.showSystemApps) {
            viewModelScope.launch { repository.setShowSystemApps(true) }
        }
    }

    fun setShowSystemApps(show: Boolean) {
        viewModelScope.launch {
            repository.setShowSystemApps(show)
            if (!show && selectedFilter.value == AppFilter.SYSTEM) {
                selectedFilter.value = AppFilter.ALL
            }
        }
    }

    fun setAutoStartOnBoot(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoStartOnBoot(enabled)
        }
    }

    fun dismissBackgroundCard() {
        viewModelScope.launch {
            repository.setBackgroundCardDismissed(true)
        }
    }

    fun showBackgroundCard() {
        viewModelScope.launch {
            repository.setBackgroundCardDismissed(false)
            refreshBatteryStatus()
        }
    }

    fun enableFirewallAfterConsent() {
        viewModelScope.launch {
            repository.setFirewallEnabled(true)
            DimGuardVpnService.start(appContext)
        }
    }

    fun disableFirewall() {
        viewModelScope.launch {
            repository.setFirewallEnabled(false)
            DimGuardVpnService.stop(appContext)
        }
    }

    fun toggleWifiRule(packageName: String) {
        viewModelScope.launch {
            repository.toggleWifiBlock(packageName)
        }
    }

    fun toggleMobileRule(packageName: String) {
        viewModelScope.launch {
            repository.toggleMobileBlock(packageName)
        }
    }

    fun setTimedBlock(
        packageName: String,
        applyWifi: Boolean,
        applyMobile: Boolean,
        durationMinutes: Int
    ) {
        viewModelScope.launch {
            repository.setTimedBlock(packageName, applyWifi, applyMobile, durationMinutes)
        }
    }

    fun setBulkTimedUnlock(durationMinutes: Int) {
        viewModelScope.launch {
            val prefs = repository.preferencesFlow.first()
            repository.setBulkTimedUnlock(prefs.blockedWifi + prefs.blockedMobile, durationMinutes)
        }
    }

    fun allowAll() {
        viewModelScope.launch {
            repository.allowAll()
        }
    }

    fun resetRules() {
        viewModelScope.launch {
            repository.resetAllRules()
            selectedFilter.value = AppFilter.ALL
            searchQuery.value = ""
        }
    }
}

internal fun buildFirewallUiState(
    apps: List<InstalledApp>,
    installedPackageSet: Set<String>,
    isLoading: Boolean,
    prefs: FirewallPreferences,
    activeNetwork: ActiveNetworkType,
    snapshot: RuntimeSnapshot,
    searchQuery: String,
    selectedFilter: AppFilter,
    isBatteryExempt: Boolean
): FirewallUiState {
    val normalizedQuery = searchQuery.trim().lowercase()

    val activeBlockedCount = when (activeNetwork) {
        ActiveNetworkType.WIFI -> prefs.blockedWifi.count { it in installedPackageSet }
        ActiveNetworkType.MOBILE -> prefs.blockedMobile.count { it in installedPackageSet }
        ActiveNetworkType.NONE -> 0
    }
    val totalRulesCount = prefs.blockedWifi.count { it in installedPackageSet } +
        prefs.blockedMobile.count { it !in prefs.blockedWifi && it in installedPackageSet }

    var timedRulesCount = 0
    val visibleRows = buildList(apps.size) {
        for (app in apps) {
            val blockWifi = app.packageName in prefs.blockedWifi
            val blockMobile = app.packageName in prefs.blockedMobile
            val anyBlocked = blockWifi || blockMobile
            val wifiUnlockAtMs = if (blockWifi) prefs.wifiUnlockAt[app.packageName] else null
            val mobileUnlockAtMs = if (blockMobile) prefs.mobileUnlockAt[app.packageName] else null
            if (wifiUnlockAtMs != null || mobileUnlockAtMs != null) {
                timedRulesCount++
            }

            val systemVisibilityPass = when (selectedFilter) {
                AppFilter.SYSTEM -> app.isSystemApp
                AppFilter.USER -> !app.isSystemApp
                AppFilter.BLOCKED -> anyBlocked && (prefs.showSystemApps || !app.isSystemApp)
                AppFilter.ALL -> prefs.showSystemApps || !app.isSystemApp
            }
            if (!systemVisibilityPass) continue

            if (normalizedQuery.isNotEmpty() &&
                !app.searchLabelLower.contains(normalizedQuery) &&
                !app.searchPackageLower.contains(normalizedQuery)
            ) {
                continue
            }

            add(
                AppRuleRowItem(
                    app = app,
                    blockWifi = blockWifi,
                    blockMobile = blockMobile,
                    wifiUnlockAtMs = wifiUnlockAtMs,
                    mobileUnlockAtMs = mobileUnlockAtMs
                )
            )
        }
    }

    return FirewallUiState(
        isLoading = isLoading,
        firewallEnabled = prefs.firewallEnabled,
        isVpnRunning = snapshot.isRunning,
        isTunnelActive = snapshot.tunnelActive,
        activeNetwork = activeNetwork,
        activeNetworkBlockedCount = activeBlockedCount,
        totalAppsWithRulesCount = totalRulesCount,
        timedRulesCount = timedRulesCount,
        searchQuery = searchQuery,
        selectedFilter = selectedFilter,
        showSystemApps = prefs.showSystemApps,
        autoStartOnBoot = prefs.autoStartOnBoot,
        isBatteryExempt = isBatteryExempt,
        backgroundCardDismissed = prefs.backgroundCardDismissed,
        showBackgroundHelperCard = !isBatteryExempt && !prefs.backgroundCardDismissed,
        visibleApps = visibleRows,
        allApps = apps
    )
}
