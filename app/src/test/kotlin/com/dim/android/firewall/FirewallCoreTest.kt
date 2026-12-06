package com.dim.android.firewall

import com.dim.android.firewall.model.ActiveNetworkType
import com.dim.android.firewall.model.AppFilter
import com.dim.android.firewall.model.FirewallPreferences
import com.dim.android.firewall.model.InstalledApp
import com.dim.android.firewall.service.DimGuardVpnService
import com.dim.android.firewall.service.FirewallRuntimeState
import com.dim.android.firewall.service.RuntimeSnapshot
import com.dim.android.firewall.ui.buildFirewallUiState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FirewallCoreTest {

    @After
    fun tearDown() {
        FirewallRuntimeState.resetForTest()
    }

    @Test
    fun tileEnableTokenIsSingleUseAndExpiresAfterTtl() {
        var nowMs = 1_000L
        FirewallRuntimeState.elapsedRealtimeMs = { nowMs }

        val token = FirewallRuntimeState.issueTileEnableToken()
        assertTrue(token.isNotBlank())
        assertFalse(FirewallRuntimeState.consumeTileEnableToken(null))
        assertFalse(FirewallRuntimeState.consumeTileEnableToken(""))
        assertFalse(FirewallRuntimeState.consumeTileEnableToken("wrong-token"))

        // Valid within TTL and consumed on first matching use
        assertTrue(FirewallRuntimeState.consumeTileEnableToken(token))
        assertFalse(FirewallRuntimeState.consumeTileEnableToken(token))

        // Expired token cannot be consumed
        val expiringToken = FirewallRuntimeState.issueTileEnableToken()
        nowMs += FirewallRuntimeState.TILE_TOKEN_TTL_MS + 1L
        assertFalse(FirewallRuntimeState.consumeTileEnableToken(expiringToken))
    }

    @Test
    fun startCoalescingAndRuntimeStateTransitionsWorkDeterministically() {
        var nowMs = 10_000L
        FirewallRuntimeState.elapsedRealtimeMs = { nowMs }

        assertFalse(FirewallRuntimeState.isRunningOrStarting())
        assertTrue(FirewallRuntimeState.tryBeginStart())
        assertTrue(FirewallRuntimeState.isRunningOrStarting())

        // Duplicate start within 5s coalesce window is rejected
        nowMs += FirewallRuntimeState.START_COALESCE_WINDOW_MS - 1L
        assertFalse(FirewallRuntimeState.tryBeginStart())

        // Once window expires, starting can be attempted again
        nowMs += 2L
        assertTrue(FirewallRuntimeState.tryBeginStart())

        // Running with 0 blocked apps keeps tunnelActive = false
        FirewallRuntimeState.markRunning(
            activeNetwork = ActiveNetworkType.WIFI,
            blockedCount = 0,
            tunnelActive = false
        )
        assertTrue(FirewallRuntimeState.snapshot.value.isRunning)
        assertFalse(FirewallRuntimeState.snapshot.value.tunnelActive)
        assertFalse(FirewallRuntimeState.tryBeginStart())

        FirewallRuntimeState.markStopped(ActiveNetworkType.NONE)
        assertFalse(FirewallRuntimeState.snapshot.value.isRunning)
        assertFalse(FirewallRuntimeState.snapshot.value.tunnelActive)
        assertEquals(0, FirewallRuntimeState.snapshot.value.activeBlockedCount)
    }

    @Test
    fun vpnTargetResolutionExcludesSelfAndUninstalledApps() {
        val selfPkg = "com.dim.android"
        val installed = setOf(selfPkg, "com.example.browser", "com.example.chat")

        val resolved = DimGuardVpnService.resolveBlockedPackages(
            blockedForActive = setOf(selfPkg, "com.example.browser", "com.missing.app", "  "),
            selfPackage = selfPkg,
            isPackageInstalled = { it in installed }
        )

        assertEquals(listOf("com.example.browser"), resolved)
        assertFalse(resolved.contains(selfPkg))

        // When only self or uninstalled apps remain, resolved list is empty so no TUN black-hole forms
        val emptyWhenOnlySelf = DimGuardVpnService.resolveBlockedPackages(
            blockedForActive = setOf(selfPkg, "com.missing.app"),
            selfPackage = selfPkg,
            isPackageInstalled = { it in installed }
        )
        assertTrue(emptyWhenOnlySelf.isEmpty())

        val prefs = FirewallPreferences(
            firewallEnabled = true,
            blockedWifi = setOf("com.example.browser"),
            blockedMobile = setOf("com.example.chat")
        )
        assertEquals(
            setOf("com.example.browser"),
            DimGuardVpnService.blockedPackagesForNetwork(prefs, ActiveNetworkType.WIFI)
        )
        assertEquals(
            setOf("com.example.chat"),
            DimGuardVpnService.blockedPackagesForNetwork(prefs, ActiveNetworkType.MOBILE)
        )
        assertTrue(
            DimGuardVpnService.blockedPackagesForNetwork(prefs, ActiveNetworkType.NONE).isEmpty()
        )
    }

    @Test
    fun appFilterAndRuleCountsRespectSystemVisibilityAndInstalledPackages() {
        val apps = listOf(
            InstalledApp(packageName = "com.example.alpha", label = "Alpha", isSystemApp = false, uid = 10001),
            InstalledApp(packageName = "com.example.beta", label = "Beta", isSystemApp = false, uid = 10002),
            InstalledApp(packageName = "com.android.sys", label = "System Net", isSystemApp = true, uid = 1000)
        )
        val installedSet = apps.mapTo(HashSet()) { it.packageName }
        val prefs = FirewallPreferences(
            firewallEnabled = true,
            blockedWifi = setOf("com.example.alpha", "com.android.sys", "com.uninstalled.ghost"),
            blockedMobile = setOf("com.example.alpha", "com.example.beta"),
            showSystemApps = false
        )
        val snapshot = RuntimeSnapshot(
            isRunning = true,
            tunnelActive = true,
            activeNetwork = ActiveNetworkType.WIFI,
            activeBlockedCount = 2
        )

        // ALL with showSystemApps = false hides system apps; counts exclude uninstalled ghost package
        val allHiddenSys = buildFirewallUiState(
            apps = apps,
            installedPackageSet = installedSet,
            isLoading = false,
            prefs = prefs,
            activeNetwork = ActiveNetworkType.WIFI,
            snapshot = snapshot,
            searchQuery = "",
            selectedFilter = AppFilter.ALL,
            isBatteryExempt = false
        )
        assertTrue(allHiddenSys.isFirewallActive)
        assertEquals(2, allHiddenSys.activeNetworkBlockedCount)
        assertEquals(3, allHiddenSys.totalAppsWithRulesCount)
        assertEquals(listOf("com.example.alpha", "com.example.beta"), allHiddenSys.visibleApps.map { it.app.packageName })

        // BLOCKED with showSystemApps = false hides blocked system apps
        val blockedHiddenSys = buildFirewallUiState(
            apps = apps,
            installedPackageSet = installedSet,
            isLoading = false,
            prefs = prefs,
            activeNetwork = ActiveNetworkType.WIFI,
            snapshot = snapshot,
            searchQuery = "",
            selectedFilter = AppFilter.BLOCKED,
            isBatteryExempt = false
        )
        assertEquals(listOf("com.example.alpha", "com.example.beta"), blockedHiddenSys.visibleApps.map { it.app.packageName })

        // BLOCKED with showSystemApps = true reveals blocked system apps
        val blockedWithSys = buildFirewallUiState(
            apps = apps,
            installedPackageSet = installedSet,
            isLoading = false,
            prefs = prefs.copy(showSystemApps = true),
            activeNetwork = ActiveNetworkType.WIFI,
            snapshot = snapshot,
            searchQuery = "",
            selectedFilter = AppFilter.BLOCKED,
            isBatteryExempt = true
        )
        assertEquals(
            listOf("com.example.alpha", "com.example.beta", "com.android.sys"),
            blockedWithSys.visibleApps.map { it.app.packageName }
        )

        // USER vs SYSTEM + search query
        val systemOnly = buildFirewallUiState(
            apps = apps,
            installedPackageSet = installedSet,
            isLoading = false,
            prefs = prefs.copy(showSystemApps = true),
            activeNetwork = ActiveNetworkType.MOBILE,
            snapshot = snapshot,
            searchQuery = "sys",
            selectedFilter = AppFilter.SYSTEM,
            isBatteryExempt = true
        )
        assertEquals(listOf("com.android.sys"), systemOnly.visibleApps.map { it.app.packageName })
        assertEquals(2, systemOnly.activeNetworkBlockedCount)

        val userFiltered = buildFirewallUiState(
            apps = apps,
            installedPackageSet = installedSet,
            isLoading = false,
            prefs = prefs.copy(showSystemApps = true),
            activeNetwork = ActiveNetworkType.NONE,
            snapshot = snapshot.copy(isRunning = false),
            searchQuery = "beta",
            selectedFilter = AppFilter.USER,
            isBatteryExempt = true
        )
        assertFalse(userFiltered.isFirewallActive)
        assertEquals(0, userFiltered.activeNetworkBlockedCount)
        assertEquals(listOf("com.example.beta"), userFiltered.visibleApps.map { it.app.packageName })
        assertEquals(
            listOf("com.example.alpha", "com.example.beta", "com.android.sys"),
            userFiltered.allApps.map { it.packageName }
        )
        assertNotEquals(userFiltered.selectedFilter, AppFilter.ALL)
    }
}
