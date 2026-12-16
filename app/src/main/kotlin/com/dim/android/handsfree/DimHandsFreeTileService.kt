package com.dim.android.handsfree

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.dim.android.R

/**
 * Quick Settings tile ("DIM Command") that fires a single privacy-first
 * Push-to-Talk voice command on your connected Bluetooth neckband or phone mic.
 */
class DimHandsFreeTileService : TileService() {

  override fun onStartListening() {
    super.onStartListening()
    val tile = qsTile ?: return
    tile.state = if (HandsFreeCommandService.isArmed.value) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
    tile.label = getString(R.string.qs_command_tile_label)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      tile.subtitle = getString(R.string.qs_command_tile_subtitle)
    }
    tile.updateTile()
  }

  override fun onClick() {
    super.onClick()
    HandsFreeCommandService.triggerOnce(this)
  }
}
