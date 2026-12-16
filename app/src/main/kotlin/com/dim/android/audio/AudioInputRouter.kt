package com.dim.android.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.dim.android.data.MicInputSource

class AudioRouteSession(
  val preferredInputDevice: AudioDeviceInfo?,
  private val audioManager: AudioManager?,
  private val usedCommunicationDevice: Boolean,
  private val usedLegacySco: Boolean,
) {
  fun release() {
    val am = audioManager ?: return
    if (usedCommunicationDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      runCatching { am.clearCommunicationDevice() }
    }
    if (usedLegacySco) {
      @Suppress("DEPRECATION")
      runCatching {
        am.isBluetoothScoOn = false
        am.stopBluetoothSco()
      }
    }
  }
}

/**
 * Manages Bluetooth neckband/headset vs. built-in phone microphone routing across
 * Android 8-15 (API 26-36), cleanly restoring normal A2DP media playback on release.
 */
object AudioInputRouter {
  fun hasBluetoothPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    return ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.BLUETOOTH_CONNECT,
    ) == PackageManager.PERMISSION_GRANTED
  }

  fun listConnectedBluetoothMics(context: Context): List<String> {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return emptyList()
    val names = LinkedHashSet<String>()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      runCatching {
        am.availableCommunicationDevices
          .filter { isBluetoothMicType(it.type) }
          .forEach { dev ->
            val label = dev.productName?.toString()?.trim().orEmpty()
            names.add(if (label.isNotEmpty()) label else "Bluetooth Headset")
          }
      }
    }

    runCatching {
      am.getDevices(AudioManager.GET_DEVICES_INPUTS)
        .filter { isBluetoothMicType(it.type) }
        .forEach { dev ->
          val label = dev.productName?.toString()?.trim().orEmpty()
          names.add(if (label.isNotEmpty()) label else "Bluetooth Headset")
        }
    }

    return names.toList()
  }

  fun acquireRoute(context: Context, source: MicInputSource): AudioRouteSession {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
      ?: return AudioRouteSession(null, null, false, false)

    val inputDevices = runCatching { am.getDevices(AudioManager.GET_DEVICES_INPUTS) }.getOrNull().orEmpty()
    val builtInMic = inputDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC }

    if (source == MicInputSource.PHONE_MIC) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching { am.clearCommunicationDevice() }
      } else {
        @Suppress("DEPRECATION")
        runCatching {
          if (am.isBluetoothScoOn) {
            am.isBluetoothScoOn = false
            am.stopBluetoothSco()
          }
        }
      }
      return AudioRouteSession(
        preferredInputDevice = builtInMic,
        audioManager = am,
        usedCommunicationDevice = false,
        usedLegacySco = false,
      )
    }

    // AUTO or BLUETOOTH_MIC: prefer connected Bluetooth SCO / BLE headset if available
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val btComm =
        runCatching {
          am.availableCommunicationDevices.firstOrNull { isBluetoothMicType(it.type) }
        }.getOrNull()
      val btInput = inputDevices.firstOrNull { isBluetoothMicType(it.type) }

      if (btComm != null && hasBluetoothPermission(context)) {
        val routed = runCatching { am.setCommunicationDevice(btComm) }.getOrDefault(false)
        if (routed) {
          return AudioRouteSession(
            preferredInputDevice = btInput ?: btComm,
            audioManager = am,
            usedCommunicationDevice = true,
            usedLegacySco = false,
          )
        }
      }
      if (btInput != null && hasBluetoothPermission(context)) {
        return AudioRouteSession(
          preferredInputDevice = btInput,
          audioManager = am,
          usedCommunicationDevice = false,
          usedLegacySco = false,
        )
      }
    } else {
      val btInput = inputDevices.firstOrNull { isBluetoothMicType(it.type) }
      @Suppress("DEPRECATION")
      if (btInput != null && am.isBluetoothScoAvailableOffCall) {
        val started =
          runCatching {
            am.startBluetoothSco()
            am.isBluetoothScoOn = true
            true
          }.getOrDefault(false)
        if (started) {
          return AudioRouteSession(
            preferredInputDevice = btInput,
            audioManager = am,
            usedCommunicationDevice = false,
            usedLegacySco = true,
          )
        }
      }
    }

    // Fallback to phone mic when no Bluetooth mic is connected
    return AudioRouteSession(
      preferredInputDevice = builtInMic,
      audioManager = am,
      usedCommunicationDevice = false,
      usedLegacySco = false,
    )
  }

  private fun isBluetoothMicType(type: Int): Boolean {
    if (type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) return true
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && type == AudioDeviceInfo.TYPE_BLE_HEADSET) {
      return true
    }
    return false
  }
}
