package com.dim.android.firewall.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.dim.android.DimApp
import com.dim.android.MainActivity
import com.dim.android.R

class DimGuardTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileUi()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        val repository = (application as DimApp).firewallRepository
        val isRunning = FirewallRuntimeState.snapshot.value.isRunning

        if (isRunning) {
            repository.setFirewallEnabledAsync(false)
            DimGuardVpnService.stop(applicationContext)
            updateTileState(active = false, subtitleText = getString(R.string.qs_tile_inactive_subtitle))
            return
        }

        val consentIntent = VpnService.prepare(this)
        if (consentIntent == null) {
            repository.setFirewallEnabledAsync(true)
            DimGuardVpnService.start(applicationContext)
            updateTileState(active = true, subtitleText = getString(R.string.qs_tile_active_subtitle))
        } else {
            // VPN consent has not been granted yet; open MainActivity with a one-time in-memory token
            val token = FirewallRuntimeState.issueTileEnableToken()
            val launchIntent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_TILE_ENABLE_TOKEN, token)
                putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_GUARD)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    204,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pendingIntent)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(launchIntent)
            }
        }
    }

    private fun syncTileUi() {
        val snapshot = FirewallRuntimeState.snapshot.value
        val subtitle = if (snapshot.isRunning) {
            "${snapshot.activeNetwork.displayLabel} · ${snapshot.activeBlockedCount} blocked"
        } else {
            getString(R.string.qs_tile_inactive_subtitle)
        }
        updateTileState(active = snapshot.isRunning, subtitleText = subtitle)
    }

    private fun updateTileState(active: Boolean, subtitleText: String) {
        val tile = qsTile ?: return
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.qs_tile_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitleText
        }
        tile.updateTile()
    }

    companion object {
        const val EXTRA_TILE_ENABLE_TOKEN = "com.dim.android.firewall.EXTRA_TILE_ENABLE_TOKEN"
    }
}
