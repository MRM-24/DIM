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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.dim.android.firewall.data.FirewallRepository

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

    @Test
    fun pruneExpiredPreferences_removesExpiredAndStaleEntriesIndependently() {
        val nowMs = 10_000L
        val prefs = FirewallPreferences(
            blockedWifi = setOf(
                "com.app.expired",
                "com.app.active",
                "com.app.perm",
                "com.app.both"
            ),
            blockedMobile = setOf(
                "com.app.both",
                "com.app.mobileExpired"
            ),
            wifiUnlockAt = mapOf(
                "com.app.expired" to 10_000L,
                "com.app.active" to 25_000L,
                "com.app.both" to 9_000L,
                "com.app.stale" to 50_000L
            ),
            mobileUnlockAt = mapOf(
                "com.app.both" to 30_000L,
                "com.app.mobileExpired" to 5_000L,
                "com.app.staleMobile" to 60_000L
            )
        )

        val (pruned, changed) = FirewallRepository.pruneExpiredPreferences(prefs, nowMs)
        assertTrue(changed)
        assertEquals(setOf("com.app.active", "com.app.perm"), pruned.blockedWifi)
        assertEquals(setOf("com.app.both"), pruned.blockedMobile)
        assertEquals(mapOf("com.app.active" to 25_000L), pruned.wifiUnlockAt)
        assertEquals(mapOf("com.app.both" to 30_000L), pruned.mobileUnlockAt)

        val (secondPass, secondChanged) = FirewallRepository.pruneExpiredPreferences(pruned, nowMs)
        assertFalse(secondChanged)
        assertEquals(pruned, secondPass)
    }

    @Test
    fun earliestUnlockTimestamp_ignoresStaleAndExpiredAndReturnsMinimum() {
        val nowMs = 10_000L
        val emptyOrStale = FirewallPreferences(
            blockedWifi = setOf("com.app.expired"),
            blockedMobile = emptySet(),
            wifiUnlockAt = mapOf(
                "com.app.expired" to 10_000L,
                "com.app.stale" to 12_000L
            ),
            mobileUnlockAt = mapOf(
                "com.app.staleMobile" to 11_000L
            )
        )
        assertNull(FirewallRepository.earliestUnlockTimestamp(emptyOrStale, nowMs))

        val mixed = FirewallPreferences(
            blockedWifi = setOf("com.app.a", "com.app.b"),
            blockedMobile = setOf("com.app.c"),
            wifiUnlockAt = mapOf(
                "com.app.a" to 25_000L,
                "com.app.b" to 8_000L,
                "com.app.unblocked" to 12_000L
            ),
            mobileUnlockAt = mapOf(
                "com.app.c" to 18_000L,
                "com.app.unblockedMobile" to 11_000L
            )
        )
        assertEquals(18_000L, FirewallRepository.earliestUnlockTimestamp(mixed, nowMs))
    }

    @Test
    fun buildFirewallUiState_exposesPerNetworkTimersAndTimedCount() {
        val apps = listOf(
            InstalledApp(packageName = "com.example.alpha", label = "Alpha", isSystemApp = false, uid = 10001),
            InstalledApp(packageName = "com.example.beta", label = "Beta", isSystemApp = false, uid = 10002),
            InstalledApp(packageName = "com.android.sys", label = "System", isSystemApp = true, uid = 1000)
        )
        val installedPkgSet = apps.mapTo(HashSet()) { it.packageName }
        val prefs = FirewallPreferences(
            firewallEnabled = true,
            showSystemApps = true,
            blockedWifi = setOf("com.example.alpha", "com.example.beta"),
            blockedMobile = setOf("com.example.alpha", "com.android.sys"),
            wifiUnlockAt = mapOf(
                "com.example.alpha" to 20_000L,
                "com.example.uninstalled" to 11_000L
            ),
            mobileUnlockAt = mapOf(
                "com.example.alpha" to 15_000L,
                "com.example.beta" to 99_000L,
                "com.android.sys" to 40_000L
            )
        )

        val state = buildFirewallUiState(
            apps = apps,
            installedPackageSet = installedPkgSet,
            isLoading = false,
            prefs = prefs,
            activeNetwork = ActiveNetworkType.WIFI,
            snapshot = RuntimeSnapshot(isRunning = true, tunnelActive = true),
            searchQuery = "",
            selectedFilter = AppFilter.ALL,
            isBatteryExempt = true
        )

        assertEquals(2, state.timedRulesCount)
        assertEquals(3, state.totalAppsWithRulesCount)

        val alpha = state.visibleApps.first { it.app.packageName == "com.example.alpha" }
        assertEquals(20_000L, alpha.wifiUnlockAtMs)
        assertEquals(15_000L, alpha.mobileUnlockAtMs)
        assertEquals(15_000L, alpha.earliestUnlockAtMs)

        val beta = state.visibleApps.first { it.app.packageName == "com.example.beta" }
        assertNull(beta.wifiUnlockAtMs)
        assertNull(beta.mobileUnlockAtMs)
        assertNull(beta.earliestUnlockAtMs)

        val sys = state.visibleApps.first { it.app.packageName == "com.android.sys" }
        assertNull(sys.wifiUnlockAtMs)
        assertEquals(40_000L, sys.mobileUnlockAtMs)
        assertEquals(40_000L, sys.earliestUnlockAtMs)
    }
}
