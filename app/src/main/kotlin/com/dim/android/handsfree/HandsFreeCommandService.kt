package com.dim.android.handsfree

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.dim.android.MainActivity
import com.dim.android.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Privacy-first Neckband Push-to-Talk foreground service.
 * - Strictly OFF unless armed by the user.
 * - Never opens the microphone passively; only triggers a single short command
 *   when the user presses their Bluetooth neckband button or taps "Speak Command".
 */
class HandsFreeCommandService : Service() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private lateinit var engine: HandsFreeCommandEngine
  private var mediaSession: MediaSession? = null
  private var isCapturing = false

  override fun onCreate() {
    super.onCreate()
    engine = HandsFreeCommandEngine(this)
    ensureNotificationChannel()
    setupMediaSession()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP -> {
        _isArmed.value = false
        _lastStatus.value = "Off"
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_TRIGGER_ONCE -> {
        startAsForeground("Listening for command...")
        triggerPushToTalk(stopAfter = !_isArmed.value)
        return START_NOT_STICKY
      }
      else -> {
        _isArmed.value = true
        _lastStatus.value = "Armed · Press neckband button"
        startAsForeground("Ready · Press neckband button or tap Speak")
        return START_STICKY
      }
    }
  }

  private fun startAsForeground(statusText: String) {
    val notification = buildNotification(statusText)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
  }

  private fun setupMediaSession() {
    val session = MediaSession(this, "DimNeckbandPtt")
    session.setCallback(
      object : MediaSession.Callback() {
        override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
          val event =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
            } else {
              @Suppress("DEPRECATION")
              mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
            }
          if (event != null && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            when (event.keyCode) {
              KeyEvent.KEYCODE_HEADSETHOOK,
              KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
              KeyEvent.KEYCODE_MEDIA_PLAY,
              KeyEvent.KEYCODE_VOICE_ASSIST,
              -> {
                triggerPushToTalk(stopAfter = false)
                return true
              }
            }
          }
          return super.onMediaButtonEvent(mediaButtonIntent)
        }
      },
    )
    val state =
      PlaybackState.Builder()
        .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PLAY_PAUSE)
        .setState(PlaybackState.STATE_PAUSED, 0L, 1.0f)
        .build()
    session.setPlaybackState(state)
    session.isActive = true
    mediaSession = session
  }

  private fun triggerPushToTalk(stopAfter: Boolean) {
    if (isCapturing) return
    isCapturing = true
    serviceScope.launch {
      try {
        val result =
          engine.captureAndExecute { status ->
            _lastStatus.value = status
            updateNotification(status)
          }
        _lastStatus.value = result.uiSummary
        updateNotification(result.uiSummary)
      } finally {
        isCapturing = false
        if (stopAfter && !_isArmed.value) {
          stopForeground(STOP_FOREGROUND_REMOVE)
          stopSelf()
        }
      }
    }
  }

  private fun ensureNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val nm = getSystemService(NotificationManager::class.java) ?: return
      if (nm.getNotificationChannel(CHANNEL_ID) == null) {
        val ch =
          NotificationChannel(
            CHANNEL_ID,
            "Neckband Voice Commands",
            NotificationManager.IMPORTANCE_LOW,
          ).apply {
            description = "Push-to-talk hands-free neckband command controls (mic stays off until triggered)."
          }
        nm.createNotificationChannel(ch)
      }
    }
  }

  private fun updateNotification(statusText: String) {
    val nm = getSystemService(NotificationManager::class.java) ?: return
    nm.notify(NOTIFICATION_ID, buildNotification(statusText))
  }

  private fun buildNotification(statusText: String): Notification {
    val openIntent =
      PendingIntent.getActivity(
        this,
        401,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val speakIntent =
      PendingIntent.getService(
        this,
        402,
        Intent(this, HandsFreeCommandService::class.java).setAction(ACTION_TRIGGER_ONCE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val stopIntent =
      PendingIntent.getService(
        this,
        403,
        Intent(this, HandsFreeCommandService::class.java).setAction(ACTION_STOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_mic)
      .setContentTitle("DIM Neckband Push-to-Talk")
      .setContentText(statusText)
      .setOngoing(true)
      .setSilent(true)
      .setContentIntent(openIntent)
      .addAction(0, "Speak Command", speakIntent)
      .addAction(0, "Turn Off", stopIntent)
      .build()
  }

  override fun onDestroy() {
    _isArmed.value = false
    runCatching {
      mediaSession?.isActive = false
      mediaSession?.release()
    }
    mediaSession = null
    engine.shutdown()
    serviceScope.cancel()
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  companion object {
    private const val CHANNEL_ID = "dim_neckband_ptt"
    private const val NOTIFICATION_ID = 4108
    const val ACTION_ARM = "com.dim.android.handsfree.ARM"
    const val ACTION_TRIGGER_ONCE = "com.dim.android.handsfree.TRIGGER_ONCE"
    const val ACTION_STOP = "com.dim.android.handsfree.STOP"

    private val _isArmed = MutableStateFlow(false)
    val isArmed: StateFlow<Boolean> = _isArmed.asStateFlow()

    private val _lastStatus = MutableStateFlow("Off")
    val lastStatus: StateFlow<String> = _lastStatus.asStateFlow()

    fun arm(context: Context) {
      val intent = Intent(context, HandsFreeCommandService::class.java).setAction(ACTION_ARM)
      ContextCompat.startForegroundService(context, intent)
    }

    fun triggerOnce(context: Context) {
      val intent = Intent(context, HandsFreeCommandService::class.java).setAction(ACTION_TRIGGER_ONCE)
      ContextCompat.startForegroundService(context, intent)
    }

    fun disarm(context: Context) {
      val intent = Intent(context, HandsFreeCommandService::class.java).setAction(ACTION_STOP)
      context.startService(intent)
    }
  }
}
