package com.dim.android.firewall.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.dim.android.DimApp
import com.dim.android.firewall.service.DimGuardVpnService
import com.dim.android.firewall.service.FirewallRuntimeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != ACTION_QUICKBOOT_POWERON
        ) {
            return
        }

        if (FirewallRuntimeState.isRunningOrStarting()) {
            return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val repository = (appContext as DimApp).firewallRepository

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (FirewallRuntimeState.isRunningOrStarting()) {
                    return@launch
                }
                repository.pruneExpiredRules(System.currentTimeMillis())
                val prefs = repository.preferencesFlow.first()
                if (!FirewallRuntimeState.isRunningOrStarting() &&
                    prefs.firewallEnabled &&
                    prefs.autoStartOnBoot &&
                    VpnService.prepare(appContext) == null
                ) {
                    DimGuardVpnService.start(appContext)
                }
            } catch (_: IllegalStateException) {
                // Ignore background foreground-service restrictions on explicit/OEM broadcasts
            } catch (_: SecurityException) {
                // Ignore if VPN permission was concurrently revoked
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
    }
}
