package com.dim.android.studio.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.dim.android.MainActivity
import com.dim.android.R
import com.dim.android.security.SecurityGuards
import com.dim.android.studio.audio.RoomAudioRecorder
import com.dim.android.studio.data.StudioRepository
import com.dim.android.studio.export.TranscriptExporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class RoomRecorderState(
  val isRecording: Boolean = false,
  val isPaused: Boolean = false,
  val activeSessionId: String? = null,
  val title: String = "",
  val elapsedMs: Long = 0L,
  val amplitude: Float = 0f,
  val waveformHistory: List<Float> = emptyList(),
  val bookmarks: List<Long> = emptyList(),
  val completedSessionId: String? = null,
  val errorMessage: String? = null,
)

/**
 * Process-wide live state bridge for [RoomRecorderService] so [StudioViewModel] observes
 * live elapsed duration, waveform amplitude, bookmarks, and completed saves across tab switches and lock screens.
 */
object RoomRecorderRuntime {
  private val _state = MutableStateFlow(RoomRecorderState())
  val state: StateFlow<RoomRecorderState> = _state.asStateFlow()

  internal fun update(transform: (RoomRecorderState) -> RoomRecorderState) {
    _state.value = transform(_state.value)
  }

  fun consumeCompletedSessionId() {
    _state.value = _state.value.copy(completedSessionId = null)
  }

  fun clearError() {
    _state.value = _state.value.copy(errorMessage = null)
  }
}

/**
 * Unexported foreground microphone service hosting [RoomAudioRecorder] with silent elapsed
 * notification, Pause/Resume, Bookmark Moment, and Stop & Save controls.
 */
class RoomRecorderService : Service() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private lateinit var recorder: RoomAudioRecorder
  private lateinit var repository: StudioRepository
  private var meterJob: Job? = null
  private var activeSessionId: String? = null
  private var activeTitle: String = ""
  private var startedAtMs: Long = 0L
  private var lastNotifSecond: Long = -1L

  override fun onCreate() {
    super.onCreate()
    recorder = RoomAudioRecorder(applicationContext)
    repository = StudioRepository.getInstance(applicationContext)
    createNotificationChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_START -> handleStart(intent.getStringExtra(EXTRA_TITLE))
      ACTION_PAUSE -> handlePause()
      ACTION_RESUME -> handleResume()
      ACTION_BOOKMARK -> handleBookmark()
      ACTION_STOP -> handleStopAndSave()
      ACTION_CANCEL -> handleCancel()
      else -> {
        if (!recorder.isRecording) {
          stopSelf()
        }
      }
    }
    return START_NOT_STICKY
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun handleStart(customTitle: String?) {
    if (recorder.isRecording) return

    val micGranted =
      ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (!micGranted) {
      RoomRecorderRuntime.update {
        it.copy(
          isRecording = false,
          isPaused = false,
          errorMessage = "Microphone permission is required to record.",
        )
      }
      stopSelf()
      return
    }

    val now = System.currentTimeMillis()
    val sessionId = "${now}_${UUID.randomUUID().toString().take(8)}"
    val resolvedTitle =
      customTitle?.trim()?.takeIf { it.isNotEmpty() }
        ?: "Room Recording · ${SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(now))}"

    val initialNotif = buildNotification(elapsedMs = 0L, isPaused = false)
    val promoted =
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          startForeground(NOTIF_ID, initialNotif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
          startForeground(NOTIF_ID, initialNotif)
        }
        true
      }.getOrElse { exc ->
        RoomRecorderRuntime.update {
          it.copy(
            isRecording = false,
            isPaused = false,
            errorMessage = SecurityGuards.sanitizeErrorMessage(exc.message, "Unable to start foreground recorder"),
          )
        }
        false
      }
    if (!promoted) {
      stopSelf()
      return
    }

    val outputFile = repository.createPendingAudioFile(sessionId)
    runCatching {
      recorder.start(outputFile)
    }.onSuccess {
      activeSessionId = sessionId
      activeTitle = resolvedTitle
      startedAtMs = now
      lastNotifSecond = 0L
      RoomRecorderRuntime.update {
        RoomRecorderState(
          isRecording = true,
          isPaused = false,
          activeSessionId = sessionId,
          title = resolvedTitle,
          elapsedMs = 0L,
          amplitude = 0f,
          waveformHistory = emptyList(),
          bookmarks = emptyList(),
          completedSessionId = null,
          errorMessage = null,
        )
      }
      startMeterLoop()
    }.onFailure { exc ->
      RoomRecorderRuntime.update {
        RoomRecorderState(
          completedSessionId = it.completedSessionId,
          errorMessage = SecurityGuards.sanitizeErrorMessage(exc.message, "Failed to start audio recorder"),
        )
      }
      stopForeground(STOP_FOREGROUND_REMOVE)
      stopSelf()
    }
  }

  private fun handlePause() {
    if (!recorder.isRecording || recorder.isPaused) return
    if (recorder.pause()) {
      val elapsed = recorder.currentElapsedMs()
      RoomRecorderRuntime.update {
        it.copy(isPaused = true, amplitude = 0f, elapsedMs = elapsed)
      }
      updateNotification(elapsedMs = elapsed, isPaused = true)
    }
  }

  private fun handleResume() {
    if (!recorder.isRecording || !recorder.isPaused) return
    if (recorder.resume()) {
      val elapsed = recorder.currentElapsedMs()
      RoomRecorderRuntime.update {
        it.copy(isPaused = false, elapsedMs = elapsed)
      }
      updateNotification(elapsedMs = elapsed, isPaused = false)
    }
  }

  private fun handleBookmark() {
    if (!recorder.isRecording) return
    val elapsed = recorder.currentElapsedMs()
    var bookmarkCount = 0
    RoomRecorderRuntime.update { cur ->
      val next = (cur.bookmarks + elapsed).distinct().sorted()
      bookmarkCount = next.size
      cur.copy(bookmarks = next)
    }
    updateNotification(elapsedMs = elapsed, isPaused = recorder.isPaused, bookmarkCount = bookmarkCount)
  }

  private fun handleStopAndSave() {
    meterJob?.cancel()
    meterJob = null

    val sessionId = activeSessionId
    val title = activeTitle
    val createdAt = startedAtMs
    val bookmarks = RoomRecorderRuntime.state.value.bookmarks
    val result = recorder.stopAndSave()
    activeSessionId = null
    activeTitle = ""

    if (result != null && result.saved && sessionId != null) {
      persistScope.launch {
        withContext(NonCancellable) {
          val saved =
            repository.saveNewRecording(
              id = sessionId,
              title = title,
              createdAtMs = createdAt,
              durationMs = result.durationMs,
              audioFileName = result.file.name,
              bookmarks = bookmarks,
            )
          RoomRecorderRuntime.update {
            RoomRecorderState(completedSessionId = saved.id)
          }
        }
      }
    } else {
      RoomRecorderRuntime.update {
        RoomRecorderState(
          errorMessage =
            if (result != null && !result.saved) "Recording was too short to save."
            else null,
        )
      }
    }

    stopForeground(STOP_FOREGROUND_REMOVE)
    stopSelf()
  }

  private fun handleCancel() {
    meterJob?.cancel()
    meterJob = null
    recorder.cancel()
    activeSessionId = null
    activeTitle = ""
    RoomRecorderRuntime.update { RoomRecorderState() }
    stopForeground(STOP_FOREGROUND_REMOVE)
    stopSelf()
  }

  private fun startMeterLoop() {
    meterJob?.cancel()
    meterJob =
      serviceScope.launch {
        while (isActive && recorder.isRecording) {
          val paused = recorder.isPaused
          val elapsed = recorder.currentElapsedMs()
          val amp = if (paused) 0f else recorder.pollAmplitude()

          RoomRecorderRuntime.update { cur ->
            if (!cur.isRecording) cur
            else {
              val nextHistory =
                if (paused) cur.waveformHistory
                else (cur.waveformHistory + amp).takeLast(MAX_WAVEFORM_BARS)
              cur.copy(
                isPaused = paused,
                elapsedMs = elapsed,
                amplitude = amp,
                waveformHistory = nextHistory,
              )
            }
          }

          val currentSec = elapsed / 1000L
          if (currentSec != lastNotifSecond) {
            lastNotifSecond = currentSec
            updateNotification(elapsedMs = elapsed, isPaused = paused)
          }
          delay(METER_INTERVAL_MS)
        }
      }
  }

  private fun createNotificationChannel() {
    val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channel =
      NotificationChannel(
        CHANNEL_ID,
        getString(R.string.recorder_notification_channel_name),
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = "Silent status controls while Room Recorder is capturing audio"
        setShowBadge(false)
        setSound(null, null)
      }
    mgr.createNotificationChannel(channel)
  }

  private fun updateNotification(
    elapsedMs: Long,
    isPaused: Boolean,
    bookmarkCount: Int = RoomRecorderRuntime.state.value.bookmarks.size,
  ) {
    val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    mgr.notify(NOTIF_ID, buildNotification(elapsedMs, isPaused, bookmarkCount))
  }

  private fun buildNotification(
    elapsedMs: Long,
    isPaused: Boolean,
    bookmarkCount: Int = RoomRecorderRuntime.state.value.bookmarks.size,
  ): Notification {
    val openIntent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_RECORD)
      }
    val openPendingIntent =
      PendingIntent.getActivity(
        this,
        REQ_OPEN_APP,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val pauseResumeAction =
      if (isPaused) ACTION_RESUME else ACTION_PAUSE
    val pauseResumeLabel =
      if (isPaused) "Resume" else "Pause"
    val pauseResumePendingIntent =
      PendingIntent.getService(
        this,
        REQ_PAUSE_RESUME,
        Intent(this, RoomRecorderService::class.java).setAction(pauseResumeAction),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val bookmarkPendingIntent =
      PendingIntent.getService(
        this,
        REQ_BOOKMARK,
        Intent(this, RoomRecorderService::class.java).setAction(ACTION_BOOKMARK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val stopPendingIntent =
      PendingIntent.getService(
        this,
        REQ_STOP,
        Intent(this, RoomRecorderService::class.java).setAction(ACTION_STOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val clock = TranscriptExporter.formatClock(elapsedMs)
    val pinSuffix =
      if (bookmarkCount > 0) " · $bookmarkCount pin${if (bookmarkCount == 1) "" else "s"}" else ""
    val statusText =
      if (isPaused) "Paused · $clock$pinSuffix" else "Recording · $clock$pinSuffix"

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_mic)
      .setContentTitle(getString(R.string.recorder_notification_title))
      .setContentText(statusText)
      .setOngoing(true)
      .setSilent(true)
      .setOnlyAlertOnce(true)
      .setContentIntent(openPendingIntent)
      .addAction(0, pauseResumeLabel, pauseResumePendingIntent)
      .addAction(0, "Pin", bookmarkPendingIntent)
      .addAction(0, getString(R.string.recorder_notification_action_stop), stopPendingIntent)
      .build()
  }

  override fun onDestroy() {
    meterJob?.cancel()
    meterJob = null
    if (recorder.isRecording) {
      val sessionId = activeSessionId
      val title = activeTitle
      val createdAt = startedAtMs
      val bookmarks = RoomRecorderRuntime.state.value.bookmarks
      val result = recorder.stopAndSave()
      if (result != null && result.saved && sessionId != null) {
        persistScope.launch {
          withContext(NonCancellable) {
            val saved =
              repository.saveNewRecording(
                id = sessionId,
                title = title,
                createdAtMs = createdAt,
                durationMs = result.durationMs,
                audioFileName = result.file.name,
                bookmarks = bookmarks,
              )
            RoomRecorderRuntime.update { RoomRecorderState(completedSessionId = saved.id) }
          }
        }
      } else {
        RoomRecorderRuntime.update { RoomRecorderState() }
      }
    }
    serviceScope.cancel()
    super.onDestroy()
  }

  companion object {
    const val CHANNEL_ID = "dim_studio_recorder_channel"
    const val ACTION_START = "com.dim.android.studio.action.START"
    const val ACTION_PAUSE = "com.dim.android.studio.action.PAUSE"
    const val ACTION_RESUME = "com.dim.android.studio.action.RESUME"
    const val ACTION_BOOKMARK = "com.dim.android.studio.action.BOOKMARK"
    const val ACTION_STOP = "com.dim.android.studio.action.STOP"
    const val ACTION_CANCEL = "com.dim.android.studio.action.CANCEL"
    const val EXTRA_TITLE = "com.dim.android.studio.extra.TITLE"

    private const val NOTIF_ID = 4201
    private const val REQ_OPEN_APP = 4210
    private const val REQ_PAUSE_RESUME = 4211
    private const val REQ_BOOKMARK = 4212
    private const val REQ_STOP = 4213
    private const val METER_INTERVAL_MS = 80L
    private const val MAX_WAVEFORM_BARS = 36

    fun start(context: Context, title: String? = null) {
      val appCtx = context.applicationContext
      val micGranted =
        ContextCompat.checkSelfPermission(appCtx, Manifest.permission.RECORD_AUDIO) ==
          PackageManager.PERMISSION_GRANTED
      if (!micGranted) {
        RoomRecorderRuntime.update {
          it.copy(errorMessage = "Microphone permission is required to record.")
        }
        return
      }
      val intent =
        Intent(appCtx, RoomRecorderService::class.java).apply {
          action = ACTION_START
          if (!title.isNullOrBlank()) putExtra(EXTRA_TITLE, title)
        }
      runCatching { ContextCompat.startForegroundService(appCtx, intent) }
        .onFailure { exc ->
          RoomRecorderRuntime.update {
            it.copy(
              errorMessage = SecurityGuards.sanitizeErrorMessage(exc.message, "Cannot start recorder service"),
            )
          }
        }
    }

    fun pause(context: Context) = sendControl(context, ACTION_PAUSE)

    fun resume(context: Context) = sendControl(context, ACTION_RESUME)

    fun bookmark(context: Context) = sendControl(context, ACTION_BOOKMARK)

    fun stopAndSave(context: Context) = sendControl(context, ACTION_STOP)

    fun cancel(context: Context) = sendControl(context, ACTION_CANCEL)

    private fun sendControl(context: Context, actionName: String) {
      if (!RoomRecorderRuntime.state.value.isRecording) return
      val appCtx = context.applicationContext
      val intent = Intent(appCtx, RoomRecorderService::class.java).setAction(actionName)
      runCatching { appCtx.startService(intent) }
    }
  }
}
