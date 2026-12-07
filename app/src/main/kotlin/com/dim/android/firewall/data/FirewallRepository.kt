package com.dim.android.firewall.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dim.android.firewall.model.FirewallPreferences
import com.dim.android.firewall.model.InstalledApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.firewallDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dimguard_firewall_prefs"
)

class FirewallRepository(private val context: Context) {

    private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private object Keys {
        val FIREWALL_ENABLED = booleanPreferencesKey("firewall_enabled")
        val BLOCKED_WIFI = stringSetPreferencesKey("blocked_wifi_packages")
        val BLOCKED_MOBILE = stringSetPreferencesKey("blocked_mobile_packages")
        val WIFI_UNLOCK_AT_JSON = stringPreferencesKey("wifi_unlock_at_json")
        val MOBILE_UNLOCK_AT_JSON = stringPreferencesKey("mobile_unlock_at_json")
        val SHOW_SYSTEM_APPS = booleanPreferencesKey("show_system_apps")
        val AUTO_START_ON_BOOT = booleanPreferencesKey("auto_start_on_boot")
        val BACKGROUND_CARD_DISMISSED = booleanPreferencesKey("background_card_dismissed")
    }

    val preferencesFlow: Flow<FirewallPreferences> = context.firewallDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> prefs.toFirewallPreferences() }

    suspend fun setFirewallEnabled(enabled: Boolean) {
        context.firewallDataStore.edit { prefs ->
            prefs[Keys.FIREWALL_ENABLED] = enabled
        }
    }

    fun setFirewallEnabledAsync(enabled: Boolean): Job =
        persistenceScope.launch {
            setFirewallEnabled(enabled)
        }

    suspend fun toggleWifiBlock(packageName: String) {
        if (packageName == context.packageName) return
        context.firewallDataStore.edit { prefs ->
            toggleRuleForNetwork(
                prefs = prefs,
                blockedKey = Keys.BLOCKED_WIFI,
                unlockKey = Keys.WIFI_UNLOCK_AT_JSON,
                packageName = packageName
            )
        }
    }

    suspend fun toggleMobileBlock(packageName: String) {
        if (packageName == context.packageName) return
        context.firewallDataStore.edit { prefs ->
            toggleRuleForNetwork(
                prefs = prefs,
                blockedKey = Keys.BLOCKED_MOBILE,
                unlockKey = Keys.MOBILE_UNLOCK_AT_JSON,
                packageName = packageName
            )
        }
    }

    suspend fun setTimedBlock(
        packageName: String,
        applyWifi: Boolean,
        applyMobile: Boolean,
        durationMinutes: Int,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (packageName == context.packageName || packageName.isBlank()) return
        if (!applyWifi && !applyMobile) return

        context.firewallDataStore.edit { prefs ->
            val unlockAt = if (durationMinutes <= 0) {
                null
            } else {
                nowMs + durationMinutes.toLong() * 60_000L
            }

            if (applyWifi) {
                applyRuleWithTimer(
                    prefs = prefs,
                    blockedKey = Keys.BLOCKED_WIFI,
                    unlockKey = Keys.WIFI_UNLOCK_AT_JSON,
                    packageName = packageName,
                    unlockAt = unlockAt
                )
            }
            if (applyMobile) {
                applyRuleWithTimer(
                    prefs = prefs,
                    blockedKey = Keys.BLOCKED_MOBILE,
                    unlockKey = Keys.MOBILE_UNLOCK_AT_JSON,
                    packageName = packageName,
                    unlockAt = unlockAt
                )
            }
        }
    }

    suspend fun setBulkTimedUnlock(
        packages: Set<String>,
        durationMinutes: Int,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val targetPackages = packages.filterTo(HashSet()) { it != context.packageName && it.isNotBlank() }
        if (targetPackages.isEmpty()) return

        context.firewallDataStore.edit { prefs ->
            val unlockAt = if (durationMinutes <= 0) {
                null
            } else {
                nowMs + durationMinutes.toLong() * 60_000L
            }

            applyBulkTimerForNetwork(
                prefs = prefs,
                blockedKey = Keys.BLOCKED_WIFI,
                unlockKey = Keys.WIFI_UNLOCK_AT_JSON,
                targetPackages = targetPackages,
                unlockAt = unlockAt
            )
            applyBulkTimerForNetwork(
                prefs = prefs,
                blockedKey = Keys.BLOCKED_MOBILE,
                unlockKey = Keys.MOBILE_UNLOCK_AT_JSON,
                targetPackages = targetPackages,
                unlockAt = unlockAt
            )
        }
    }

    suspend fun pruneExpiredRules(nowMs: Long = System.currentTimeMillis()): Boolean {
        var didChange = false
        context.firewallDataStore.edit { prefs ->
            val current = prefs.toFirewallPreferences()
            val (pruned, changed) = pruneExpiredPreferences(current, nowMs)
            if (changed) {
                didChange = true
                prefs[Keys.BLOCKED_WIFI] = pruned.blockedWifi
                prefs[Keys.BLOCKED_MOBILE] = pruned.blockedMobile
                writeUnlockMap(prefs, Keys.WIFI_UNLOCK_AT_JSON, pruned.wifiUnlockAt)
                writeUnlockMap(prefs, Keys.MOBILE_UNLOCK_AT_JSON, pruned.mobileUnlockAt)
            }
        }
        return didChange
    }

    suspend fun allowAll() {
        context.firewallDataStore.edit { prefs ->
            prefs[Keys.BLOCKED_WIFI] = emptySet()
            prefs[Keys.BLOCKED_MOBILE] = emptySet()
            prefs.remove(Keys.WIFI_UNLOCK_AT_JSON)
            prefs.remove(Keys.MOBILE_UNLOCK_AT_JSON)
        }
    }

    suspend fun resetAllRules() {
        context.firewallDataStore.edit { prefs ->
            prefs[Keys.BLOCKED_WIFI] = emptySet()
            prefs[Keys.BLOCKED_MOBILE] = emptySet()
            prefs.remove(Keys.WIFI_UNLOCK_AT_JSON)
            prefs.remove(Keys.MOBILE_UNLOCK_AT_JSON)
            prefs[Keys.SHOW_SYSTEM_APPS] = false
            prefs[Keys.AUTO_START_ON_BOOT] = true
            prefs[Keys.BACKGROUND_CARD_DISMISSED] = false
        }
    }

    suspend fun setShowSystemApps(show: Boolean) {
        context.firewallDataStore.edit { prefs ->
            prefs[Keys.SHOW_SYSTEM_APPS] = show
        }
    }

    suspend fun setAutoStartOnBoot(enabled: Boolean) {
        context.firewallDataStore.edit { prefs ->
            prefs[Keys.AUTO_START_ON_BOOT] = enabled
        }
    }

    suspend fun setBackgroundCardDismissed(dismissed: Boolean) {
        context.firewallDataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_CARD_DISMISSED] = dismissed
        }
    }

    suspend fun loadInstalledApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val selfPackage = context.packageName

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launcherPackages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }.mapNotNullTo(HashSet()) { it.activityInfo?.packageName }

        val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
        }

        packages.mapNotNull { pkgInfo ->
            val appInfo = pkgInfo.applicationInfo ?: return@mapNotNull null
            if (pkgInfo.packageName == selfPackage) return@mapNotNull null

            val requestsInternet = pkgInfo.requestedPermissions
                ?.contains(Manifest.permission.INTERNET) == true
            val hasLauncher = pkgInfo.packageName in launcherPackages

            if (!requestsInternet && !hasLauncher) return@mapNotNull null

            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val label = pm.getApplicationLabel(appInfo).toString().ifBlank { pkgInfo.packageName }

            InstalledApp(
                packageName = pkgInfo.packageName,
                label = label,
                isSystemApp = isSystem,
                uid = appInfo.uid
            )
        }.sortedWith(compareBy<InstalledApp> { it.searchLabelLower }.thenBy { it.searchPackageLower })
    }

    private fun Preferences.toFirewallPreferences(): FirewallPreferences {
        val blockedWifi = this[Keys.BLOCKED_WIFI] ?: emptySet()
        val blockedMobile = this[Keys.BLOCKED_MOBILE] ?: emptySet()
        return FirewallPreferences(
            firewallEnabled = this[Keys.FIREWALL_ENABLED] ?: false,
            blockedWifi = blockedWifi,
            blockedMobile = blockedMobile,
            wifiUnlockAt = decodeUnlockMap(this[Keys.WIFI_UNLOCK_AT_JSON], blockedWifi),
            mobileUnlockAt = decodeUnlockMap(this[Keys.MOBILE_UNLOCK_AT_JSON], blockedMobile),
            showSystemApps = this[Keys.SHOW_SYSTEM_APPS] ?: false,
            autoStartOnBoot = this[Keys.AUTO_START_ON_BOOT] ?: true,
            backgroundCardDismissed = this[Keys.BACKGROUND_CARD_DISMISSED] ?: false
        )
    }

    private fun toggleRuleForNetwork(
        prefs: MutablePreferences,
        blockedKey: Preferences.Key<Set<String>>,
        unlockKey: Preferences.Key<String>,
        packageName: String
    ) {
        val current = prefs[blockedKey].orEmpty().toMutableSet()
        val added = current.add(packageName)
        if (!added) {
            current.remove(packageName)
            val unlockMap = decodeUnlockMap(prefs[unlockKey], current).toMutableMap()
            unlockMap.remove(packageName)
            writeUnlockMap(prefs, unlockKey, unlockMap)
        }
        prefs[blockedKey] = current
    }

    private fun applyRuleWithTimer(
        prefs: MutablePreferences,
        blockedKey: Preferences.Key<Set<String>>,
        unlockKey: Preferences.Key<String>,
        packageName: String,
        unlockAt: Long?
    ) {
        val blocked = prefs[blockedKey].orEmpty().toMutableSet()
        blocked.add(packageName)
        prefs[blockedKey] = blocked

        val unlockMap = decodeUnlockMap(prefs[unlockKey], blocked).toMutableMap()
        if (unlockAt != null && unlockAt > 0L) {
            unlockMap[packageName] = unlockAt
        } else {
            unlockMap.remove(packageName)
        }
        writeUnlockMap(prefs, unlockKey, unlockMap)
    }

    private fun applyBulkTimerForNetwork(
        prefs: MutablePreferences,
        blockedKey: Preferences.Key<Set<String>>,
        unlockKey: Preferences.Key<String>,
        targetPackages: Set<String>,
        unlockAt: Long?
    ) {
        val blocked = prefs[blockedKey].orEmpty()
        if (blocked.isEmpty()) return

        val unlockMap = decodeUnlockMap(prefs[unlockKey], blocked).toMutableMap()
        var touched = false
        for (pkg in blocked) {
            if (pkg in targetPackages) {
                if (unlockAt != null && unlockAt > 0L) {
                    unlockMap[pkg] = unlockAt
                } else {
                    unlockMap.remove(pkg)
                }
                touched = true
            }
        }
        if (touched) {
            writeUnlockMap(prefs, unlockKey, unlockMap)
        }
    }

    private fun writeUnlockMap(
        prefs: MutablePreferences,
        unlockKey: Preferences.Key<String>,
        map: Map<String, Long>
    ) {
        if (map.isEmpty()) {
            prefs.remove(unlockKey)
        } else {
            prefs[unlockKey] = json.encodeToString(map)
        }
    }

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
        }

        internal fun decodeUnlockMap(raw: String?, blockedPackages: Set<String>): Map<String, Long> {
            if (raw.isNullOrBlank() || blockedPackages.isEmpty()) return emptyMap()
            val decoded = runCatching { json.decodeFromString<Map<String, Long>>(raw) }
                .getOrDefault(emptyMap())
            if (decoded.isEmpty()) return emptyMap()
            return decoded.filter { (pkg, unlockAt) -> pkg in blockedPackages && unlockAt > 0L }
        }

        fun pruneExpiredPreferences(
            prefs: FirewallPreferences,
            nowMs: Long
        ): Pair<FirewallPreferences, Boolean> {
            val (newWifiBlocked, newWifiUnlock) = pruneNetworkRules(
                blocked = prefs.blockedWifi,
                unlockAt = prefs.wifiUnlockAt,
                nowMs = nowMs
            )
            val (newMobileBlocked, newMobileUnlock) = pruneNetworkRules(
                blocked = prefs.blockedMobile,
                unlockAt = prefs.mobileUnlockAt,
                nowMs = nowMs
            )

            val changed = newWifiBlocked != prefs.blockedWifi ||
                newMobileBlocked != prefs.blockedMobile ||
                newWifiUnlock != prefs.wifiUnlockAt ||
                newMobileUnlock != prefs.mobileUnlockAt

            if (!changed) {
                return prefs to false
            }

            return prefs.copy(
                blockedWifi = newWifiBlocked,
                blockedMobile = newMobileBlocked,
                wifiUnlockAt = newWifiUnlock,
                mobileUnlockAt = newMobileUnlock
            ) to true
        }

        private fun pruneNetworkRules(
            blocked: Set<String>,
            unlockAt: Map<String, Long>,
            nowMs: Long
        ): Pair<Set<String>, Map<String, Long>> {
            val expiredPackages = HashSet<String>()
            for ((pkg, ts) in unlockAt) {
                if (pkg in blocked && ts > 0L && ts <= nowMs) {
                    expiredPackages.add(pkg)
                }
            }
            val nextBlocked = if (expiredPackages.isEmpty()) {
                blocked
            } else {
                blocked.filterTo(LinkedHashSet(blocked.size)) { it !in expiredPackages }
            }
            val nextUnlock = unlockAt.filter { (pkg, ts) ->
                pkg in nextBlocked && ts > nowMs
            }
            return nextBlocked to nextUnlock
        }

        fun earliestUnlockTimestamp(prefs: FirewallPreferences, nowMs: Long): Long? {
            var earliest: Long? = null
            for ((pkg, ts) in prefs.wifiUnlockAt) {
                if (pkg in prefs.blockedWifi && ts > nowMs) {
                    earliest = if (earliest == null || ts < earliest) ts else earliest
                }
            }
            for ((pkg, ts) in prefs.mobileUnlockAt) {
                if (pkg in prefs.blockedMobile && ts > nowMs) {
                    earliest = if (earliest == null || ts < earliest) ts else earliest
                }
            }
            return earliest
        }
    }
}
