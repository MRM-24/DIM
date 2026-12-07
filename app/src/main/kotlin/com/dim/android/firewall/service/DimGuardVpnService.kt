package com.dim.android.firewall.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.dim.android.DimApp
import com.dim.android.MainActivity
import com.dim.android.R
import com.dim.android.firewall.data.FirewallRepository
import com.dim.android.firewall.model.ActiveNetworkType
import com.dim.android.firewall.model.FirewallPreferences
import com.dim.android.firewall.util.NetworkMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.io.IOException

class DimGuardVpnService : VpnService() {

    private sealed interface EstablishOutcome {
        data class Established(val pfd: ParcelFileDescriptor, val addedCount: Int) : EstablishOutcome
        data object NoBlockedApps : EstablishOutcome
        data object Revoked : EstablishOutcome
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val tunMutex = Mutex()

    private var vpnInterface: ParcelFileDescriptor? = null
    private var packetDrainJob: Job? = null
    private var monitorJob: Job? = null
    private var autoUnlockJob: Job? = null

    private var lastAppliedNetwork: ActiveNetworkType? = null
    private var lastAppliedBlocked: Set<String>? = null
    private var isForegroundActive = false

    private val repository by lazy { (application as DimApp).firewallRepository }

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                repository.setFirewallEnabledAsync(false)
                stopFirewallInternal()
                return START_NOT_STICKY
            }
            ACTION_START, ACTION_RELOAD, null -> {
                if (intent?.action == ACTION_START &&
                    isForegroundActive &&
                    monitorJob?.isActive == true
                ) {
                    serviceScope.launch {
                        repository.pruneExpiredRules(System.currentTimeMillis())
                    }
                    return START_STICKY
                }
                if (!isForegroundActive) {
                    val initialNetwork = NetworkMonitor.getCurrentNetworkType(this)
                    promoteToForeground(initialNetwork, 0)
                }
                if (intent?.action == ACTION_RELOAD && monitorJob?.isActive == true) {
                    serviceScope.launch {
                        repository.pruneExpiredRules(System.currentTimeMillis())
                    }
                    return START_STICKY
                }
                startRuleAndNetworkObserver(ensureEnabled = intent?.action == ACTION_START)
                return START_STICKY
            }
            else -> return START_STICKY
        }
    }

    private fun startRuleAndNetworkObserver(ensureEnabled: Boolean) {
        if (monitorJob?.isActive == true) return

        monitorJob = serviceScope.launch {
            repository.pruneExpiredRules(System.currentTimeMillis())
            if (ensureEnabled && currentCoroutineContext().isActive) {
                // Guarantee DataStore reflects enabled=true before preferencesFlow is evaluated
                repository.setFirewallEnabled(true)
            }
            combine(
                repository.preferencesFlow,
                NetworkMonitor.observeActiveNetwork(applicationContext)
            ) { prefs, network ->
                prefs to network
            }.collect { (prefs, network) ->
                val nowMs = System.currentTimeMillis()
                val (_, hasExpired) = FirewallRepository.pruneExpiredPreferences(prefs, nowMs)
                if (hasExpired) {
                    repository.pruneExpiredRules(nowMs)
                    return@collect
                }
                if (!prefs.firewallEnabled) {
                    stopFirewallInternal()
                    return@collect
                }
                scheduleNextAutoUnlock(prefs, nowMs)
                applyRulesForNetwork(prefs, network)
            }
        }
    }

    private fun scheduleNextAutoUnlock(prefs: FirewallPreferences, nowMs: Long) {
        cancelAutoUnlock()
        val nextMs = FirewallRepository.earliestUnlockTimestamp(prefs, nowMs) ?: return
        val delayMs = (nextMs - nowMs).coerceAtLeast(250L)

        autoUnlockJob = serviceScope.launch {
            delay(delayMs)
            repository.pruneExpiredRules(System.currentTimeMillis())
        }

        val alarmManager = getSystemService(AlarmManager::class.java)
        if (alarmManager != null) {
            runCatching {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    nextMs,
                    buildReloadAlarmPendingIntent()
                )
            }
        }
    }

    private fun cancelAutoUnlock() {
        autoUnlockJob?.cancel()
        autoUnlockJob = null
        val alarmManager = getSystemService(AlarmManager::class.java) ?: return
        runCatching {
            alarmManager.cancel(buildReloadAlarmPendingIntent())
        }
    }

    private fun buildReloadAlarmPendingIntent(): PendingIntent {
        val reloadIntent = Intent(this, DimGuardVpnService::class.java).apply {
            action = ACTION_RELOAD
        }
        return PendingIntent.getForegroundService(
            this,
            AUTO_UNLOCK_ALARM_REQUEST_CODE,
            reloadIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private suspend fun applyRulesForNetwork(
        prefs: FirewallPreferences,
        network: ActiveNetworkType
    ) {
        tunMutex.withLock {
            val rawBlocked = blockedPackagesForNetwork(prefs, network)
            val targetPackages = resolveBlockedPackages(
                blockedForActive = rawBlocked,
                selfPackage = packageName,
                isPackageInstalled = ::isPackageAvailable
            )
            val targetSet = targetPackages.toSet()

            if (targetPackages.isEmpty()) {
                applyZeroBlockedState(network)
                return@withLock
            }

            if (vpnInterface != null &&
                network == lastAppliedNetwork &&
                targetSet == lastAppliedBlocked
            ) {
                return@withLock
            }

            when (val outcome = establishVpnTunnel(targetPackages)) {
                EstablishOutcome.Revoked -> {
                    // VPN consent was revoked or unavailable
                    withContext(NonCancellable) {
                        repository.setFirewallEnabled(false)
                    }
                    stopFirewallInternal()
                }
                EstablishOutcome.NoBlockedApps -> {
                    applyZeroBlockedState(network)
                }
                is EstablishOutcome.Established -> {
                    if (!currentCoroutineContext().isActive) {
                        runCatching { outcome.pfd.close() }
                        return@withLock
                    }
                    val previousInterface = vpnInterface
                    val previousDrain = packetDrainJob

                    vpnInterface = outcome.pfd
                    lastAppliedNetwork = network
                    lastAppliedBlocked = targetSet

                    packetDrainJob = launchPacketSink(outcome.pfd)

                    // Close previous TUN after the new one is active for seamless handoff
                    previousDrain?.cancel()
                    runCatching { previousInterface?.close() }

                    FirewallRuntimeState.markRunning(
                        activeNetwork = network,
                        blockedCount = outcome.addedCount,
                        tunnelActive = true
                    )
                    updateNotification(network, outcome.addedCount)
                    requestTileRefresh()
                }
            }
        }
    }

    private suspend fun applyZeroBlockedState(network: ActiveNetworkType) {
        if (!currentCoroutineContext().isActive) return
        if (vpnInterface == null &&
            lastAppliedNetwork == network &&
            lastAppliedBlocked == emptySet<String>() &&
            FirewallRuntimeState.snapshot.value.isRunning
        ) {
            return
        }

        val previousInterface = vpnInterface
        val previousDrain = packetDrainJob
        vpnInterface = null
        packetDrainJob = null

        previousDrain?.cancel()
        runCatching { previousInterface?.close() }

        lastAppliedNetwork = network
        lastAppliedBlocked = emptySet()

        // Never establish a TUN or call addAllowedApplication(packageName) when 0 apps are blocked,
        // because DIM holds INTERNET permission for AI dictation and must not black-hole itself.
        FirewallRuntimeState.markRunning(
            activeNetwork = network,
            blockedCount = 0,
            tunnelActive = false
        )
        updateNotification(network, 0)
        requestTileRefresh()
    }

    private fun establishVpnTunnel(targetPackages: List<String>): EstablishOutcome {
        val builder = Builder()
            .setSession("DIM Net Guard Firewall")
            .setMtu(1500)
            .addAddress(LOCAL_IPV4_ADDRESS, 32)
            .addAddress(LOCAL_IPV6_ADDRESS, 128)
            .addRoute("0.0.0.0", 0)
            .addRoute("::", 0)
            // Sink DNS servers keep DNS queries from blocked apps inside the local TUN packet sink
            // so blocked apps cannot leak DNS lookups outside the VPN interface.
            .addDnsServer(LOCAL_DNS_IPV4)
            .addDnsServer(LOCAL_DNS_IPV6)
            .setBlocking(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }

        // Lightweight blocklist routing: ONLY blocked apps enter the local TUN interface.
        // DIM itself and all allowed apps bypass the VPN completely with zero speed/battery overhead.
        var addedBlockedCount = 0
        for (pkg in targetPackages) {
            if (pkg == packageName) continue
            try {
                builder.addAllowedApplication(pkg)
                addedBlockedCount++
            } catch (_: PackageManager.NameNotFoundException) {
                // Skip uninstalled packages gracefully
            }
        }

        if (addedBlockedCount == 0) {
            return EstablishOutcome.NoBlockedApps
        }

        val pfd = runCatching { builder.establish() }.getOrNull() ?: return EstablishOutcome.Revoked
        return EstablishOutcome.Established(pfd, addedBlockedCount)
    }

    private fun isPackageAvailable(pkg: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(pkg, 0)
            }
        }.isSuccess
    }

    private fun launchPacketSink(pfd: ParcelFileDescriptor): Job {
        return serviceScope.launch(Dispatchers.IO) {
            val buffer = ByteArray(32767)
            try {
                FileInputStream(pfd.fileDescriptor).use { input ->
                    while (isActive) {
                        val bytesRead = input.read(buffer)
                        if (bytesRead < 0) break
                        // Intentionally drop all packets locally — zero external routing.
                    }
                }
            } catch (_: IOException) {
                // Expected when the TUN descriptor is closed during rebuild or shutdown
            }
        }
    }

    private fun stopFirewallInternal() {
        cancelAutoUnlock()

        monitorJob?.cancel()
        monitorJob = null

        packetDrainJob?.cancel()
        packetDrainJob = null

        runCatching { vpnInterface?.close() }
        vpnInterface = null
        lastAppliedNetwork = null
        lastAppliedBlocked = null

        val currentNetwork = NetworkMonitor.getCurrentNetworkType(this)
        FirewallRuntimeState.markStopped(currentNetwork)
        requestTileRefresh()

        isForegroundActive = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        repository.setFirewallEnabledAsync(false)
        stopFirewallInternal()
        super.onRevoke()
    }

    override fun onDestroy() {
        cancelAutoUnlock()
        packetDrainJob?.cancel()
        monitorJob?.cancel()
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        isForegroundActive = false
        FirewallRuntimeState.markStopped(NetworkMonitor.getCurrentNetworkType(this))
        requestTileRefresh()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun promoteToForeground(network: ActiveNetworkType, blockedCount: Int) {
        val notification = buildNotification(network, blockedCount)
        val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, foregroundType)
        isForegroundActive = true
    }

    private fun updateNotification(network: ActiveNetworkType, blockedCount: Int) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIFICATION_ID, buildNotification(network, blockedCount))
    }

    private fun buildNotification(network: ActiveNetworkType, blockedCount: Int): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_GUARD)
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, DimGuardVpnService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val blockedText = when (blockedCount) {
            1 -> "1 app blocked"
            else -> "$blockedCount apps blocked"
        }

        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_shield)
            .setContentTitle(getString(R.string.notification_title_active))
            .setContentText("${network.displayLabel} · $blockedText")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPendingIntent)
            .addAction(0, getString(R.string.notification_action_stop), stopPendingIntent)
            .build()
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun requestTileRefresh() {
        runCatching {
            TileService.requestListeningState(
                this,
                ComponentName(this, DimGuardTileService::class.java)
            )
        }
    }

    companion object {
        const val ACTION_START = "com.dim.android.firewall.ACTION_START"
        const val ACTION_STOP = "com.dim.android.firewall.ACTION_STOP"
        const val ACTION_RELOAD = "com.dim.android.firewall.ACTION_RELOAD"

        private const val NOTIFICATION_CHANNEL_ID = "dim_guard_firewall_channel"
        private const val NOTIFICATION_ID = 1042
        private const val AUTO_UNLOCK_ALARM_REQUEST_CODE = 2
        private const val LOCAL_IPV4_ADDRESS = "10.215.173.1"
        private const val LOCAL_IPV6_ADDRESS = "fd00:1:fd00:1:fd00:1:fd00:1"
        private const val LOCAL_DNS_IPV4 = "10.10.10.10"
        private const val LOCAL_DNS_IPV6 = "fd00:10:10::1"

        internal fun blockedPackagesForNetwork(
            prefs: FirewallPreferences,
            network: ActiveNetworkType
        ): Set<String> = when (network) {
            ActiveNetworkType.WIFI -> prefs.blockedWifi
            ActiveNetworkType.MOBILE -> prefs.blockedMobile
            ActiveNetworkType.NONE -> emptySet()
        }

        internal fun resolveBlockedPackages(
            blockedForActive: Set<String>,
            selfPackage: String,
            isPackageInstalled: (String) -> Boolean
        ): List<String> {
            if (blockedForActive.isEmpty()) return emptyList()
            val resolved = ArrayList<String>(blockedForActive.size)
            for (pkg in blockedForActive) {
                if (pkg == selfPackage || pkg.isBlank()) continue
                if (isPackageInstalled(pkg)) {
                    resolved.add(pkg)
                }
            }
            return resolved
        }

        fun start(context: Context) {
            if (!FirewallRuntimeState.tryBeginStart()) {
                return
            }
            val intent = Intent(context, DimGuardVpnService::class.java).apply {
                action = ACTION_START
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (t: Throwable) {
                FirewallRuntimeState.clearStarting()
                throw t
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, DimGuardVpnService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                context.startService(intent)
            }.onFailure {
                FirewallRuntimeState.markStopped(NetworkMonitor.getCurrentNetworkType(context))
            }
        }
    }
}
