package com.dim.android.service

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.core.content.ContextCompat

/**
 * Unexported, invisible 1-frame Activity bridge used only on Android 14+ if
 * starting the microphone foreground service from background hits a while-in-use restriction.
 */
class MicBridgeActivity : Activity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
      overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
    } else {
      @Suppress("DEPRECATION")
      overridePendingTransition(0, 0)
    }
  }

  override fun onResume() {
    super.onResume()
    val intent =
      Intent(this, FloatingDictationService::class.java).apply {
        action = FloatingDictationService.ACTION_START_MIC
      }
    runCatching { ContextCompat.startForegroundService(this, intent) }
    finish()
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      @Suppress("DEPRECATION")
      overridePendingTransition(0, 0)
    }
  }
}
