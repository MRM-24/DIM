package com.dim.android.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.dim.android.MainActivity
import com.dim.android.R
import com.dim.android.data.OverlayTriggerMode
import com.dim.android.security.SecurityGuards
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Unexported foreground service hosting microphone capture (`foregroundServiceType="microphone"`)
 * and acting as a fallback overlay only when AccessibilityService is not enabled.
 */
class FloatingDictationService : Service() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private lateinit var coordinator: DictationCoordinator
  private var fallbackOverlay: FloatingOverlayUi? = null
  private var stateJob: Job? = null
  private var settingsJob: Job? = null
  private var a11yJob: Job? = null
  private var dismissedByDrag = false

  override fun onCreate() {
    super.onCreate()
    ServiceBridge.init(this)
    ServiceBridge.attachOverlay(this)

    coordinator = ServiceBridge.getCoordinator(this)
    val settingsStore = ServiceBridge.getSettingsStore(this)
    val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager

    val overlayType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

    fallbackOverlay =
      FloatingOverlayUi(
        context = this,
        windowManager = wm,
        overlayWindowType = overlayType,
        onStartTap = { startRecordingWithForegroundMic() },
        onMuteTap = { coordinator.toggleMute() },
        onDoneTap = { coordinator.finishAndDeliver() },
        onCancelTap = {
          coordinator.cancel()
          stopForegroundMicIfIdle()
        },
        onDismissByDrag = {
          dismissedByDrag = true
          Toast.makeText(this, "Floating mic closed", Toast.LENGTH_SHORT).show()
          updateFallbackOverlayVisibility()
        },
      )

    createNotificationChannel()

    stateJob =
      serviceScope.launch {
        coordinator.state.collectLatest { st ->
          fallbackOverlay?.render(st)
          if (st.phase == DictationPhase.IDLE || st.phase == DictationPhase.ERROR) {
            stopForegroundMicIfIdle()
            if (st.statusMessage.isNotEmpty()) {
              Toast.makeText(this@FloatingDictationService, st.statusMessage, Toast.LENGTH_SHORT).show()
              coordinator.clearError()
            }
          }
          updateFallbackOverlayVisibility()
        }
      }

    settingsJob =
      serviceScope.launch {
        settingsStore.settings.collectLatest { st ->
          if (!st.floatingMicEnabled) dismissedByDrag = false
          fallbackOverlay?.applyAppearance(st.floatingMicSizeDp, st.floatingMicOpacity)
          updateFallbackOverlayVisibility()
        }
      }

    a11yJob =
      serviceScope.launch {
        ServiceBridge.accessibilityConnected.collectLatest { updateFallbackOverlayVisibility() }
      }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_START_MIC) {
      startRecordingWithForegroundMic()
    } else {
      updateFallbackOverlayVisibility()
    }
    return START_NOT_STICKY
  }

  override fun onBind(intent: Intent?): IBinder? = null

  fun onFocusVisibilityChanged(focused: Boolean) {
    serviceScope.launch { updateFallbackOverlayVisibility(focused) }
  }

  private fun updateFallbackOverlayVisibility(
    focusedOverride: Boolean = ServiceBridge.textFieldFocused.value,
  ) {
    val overlay = fallbackOverlay ?: return
    if (ServiceBridge.accessibilityConnected.value || !Settings.canDrawOverlays(this)) {
      overlay.hide()
      return
    }
    val settings = ServiceBridge.getSettingsStore(this).settings.value
    val phase = coordinator.state.value.phase
    val activeSession =
      phase == DictationPhase.LISTENING ||
        phase == DictationPhase.MUTED ||
        phase == DictationPhase.FINALIZING

    if (!settings.isOverlayAllowedForPackage(ServiceBridge.foregroundPackage.value)) {
      overlay.hide()
      return
    }
    if (activeSession) {
      overlay.show()
      return
    }
    if (!settings.floatingMicEnabled || dismissedByDrag || ServiceBridge.voiceImeActive.value) {
      overlay.hide()
      return
    }
    val shouldShow = settings.overlayTriggerMode == OverlayTriggerMode.ALWAYS_VISIBLE || focusedOverride
    if (shouldShow) {
      overlay.show()
    } else {
      overlay.hide()
    }
  }

  private fun startRecordingWithForegroundMic() {
    if (ServiceBridge.isPasswordFieldFocusedNow()) {
      Toast.makeText(this, "Dictation blocked on password fields for security", Toast.LENGTH_SHORT).show()
      stopForegroundMicIfIdle()
      return
    }
    val notif = buildForegroundNotification("DIM listening...")
    val promoted =
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
          startForeground(NOTIF_ID, notif)
        }
        true
      }.getOrElse { exc ->
        if (exc is SecurityException) {
          ServiceBridge.launchMicBridge(this)
        } else {
          Toast.makeText(
            this,
            SecurityGuards.sanitizeErrorMessage(exc.message, "Unable to start mic"),
            Toast.LENGTH_SHORT,
          ).show()
        }
        false
      }
    if (!promoted) return

    coordinator.start(
      shouldSaveHistory = { !ServiceBridge.isPasswordFieldFocusedNow() },
    ) { finalText ->
      when (ServiceBridge.insertTextIntoActiveApp(finalText)) {
        InsertResult.INSERTED -> Unit
        InsertResult.BLOCKED_PASSWORD -> {
          Toast.makeText(
            this,
            "Password field blocked for security",
            Toast.LENGTH_SHORT,
          ).show()
        }
        InsertResult.BLOCKED_CLIPBOARD_PRIVACY -> {
          Toast.makeText(
            this,
            "App blocked direct input — saved in DIM History (Clipboard Privacy ON)",
            Toast.LENGTH_SHORT,
          ).show()
        }
        InsertResult.NO_TARGET -> {
          val privacyGuard = ServiceBridge.getSettingsStore(this).settings.value.clipboardPrivacyGuard
          if (privacyGuard) {
            Toast.makeText(
              this,
              "No text field focused — saved in DIM History (Clipboard Privacy ON)",
              Toast.LENGTH_SHORT,
            ).show()
          } else if (SecurityGuards.copySensitiveToClipboard(this, finalText)) {
            Toast.makeText(
              this,
              "Copied to clipboard (marked sensitive; app blocked direct paste)",
              Toast.LENGTH_SHORT,
            ).show()
          }
        }
      }
      stopForegroundMicIfIdle()
    }
  }

  private fun stopForegroundMicIfIdle() {
    val phase = coordinator.state.value.phase
    if (phase == DictationPhase.IDLE || phase == DictationPhase.ERROR) {
      stopForeground(STOP_FOREGROUND_REMOVE)
    }
  }

  private fun createNotificationChannel() {
    val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channel =
      NotificationChannel(
        CHANNEL_ID,
        "DIM Live Mic",
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = "Shown only while microphone dictation is active"
        setShowBadge(false)
      }
    mgr.createNotificationChannel(channel)
  }

  private fun buildForegroundNotification(text: String): Notification {
    val openIntent =
      PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE,
      )
    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_mic)
      .setContentTitle("DIM")
      .setContentText(text)
      .setOngoing(true)
      .setContentIntent(openIntent)
      .build()
  }

  override fun onDestroy() {
    fallbackOverlay?.hide()
    fallbackOverlay = null
    ServiceBridge.attachOverlay(null)
    stateJob?.cancel()
    settingsJob?.cancel()
    a11yJob?.cancel()
    serviceScope.cancel()
    super.onDestroy()
  }

  companion object {
    const val ACTION_START_MIC = "com.dim.android.action.START_MIC"
    private const val CHANNEL_ID = "dim_mic_channel"
    private const val NOTIF_ID = 4102
  }
}
