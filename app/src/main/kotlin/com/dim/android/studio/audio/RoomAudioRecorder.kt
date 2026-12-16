package com.dim.android.studio.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import com.dim.android.audio.AudioInputRouter
import com.dim.android.audio.AudioRouteSession
import com.dim.android.service.ServiceBridge
import java.io.File
import kotlin.math.sqrt

data class RoomRecordingResult(
  val file: File,
  val durationMs: Long,
  val saved: Boolean,
)

/**
 * Wraps Android [MediaRecorder] for room capture in universal MPEG-4 AAC `.m4a`
 * (44.1 kHz, 96 kbps) with pause/resume, amplitude metering, and elapsed clock tracking.
 */
class RoomAudioRecorder(private val context: Context) {
  private val lock = Any()
  private var recorder: MediaRecorder? = null
  private var routeSession: AudioRouteSession? = null
  private var currentFile: File? = null
  private var recording = false
  private var paused = false
  private var accumulatedMs = 0L
  private var segmentStartElapsedMs = 0L

  val isRecording: Boolean
    get() = synchronized(lock) { recording }

  val isPaused: Boolean
    get() = synchronized(lock) { paused }

  fun start(outputFile: File) {
    synchronized(lock) {
      cleanupLocked(deleteFile = false)
      outputFile.parentFile?.let { parent ->
        if (!parent.exists()) parent.mkdirs()
      }

      val mr =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          MediaRecorder(context.applicationContext)
        } else {
          @Suppress("DEPRECATION")
          MediaRecorder()
        }

      try {
        val micSource = ServiceBridge.getSettingsStore(context.applicationContext).settings.value.micInputSource
        val route = AudioInputRouter.acquireRoute(context.applicationContext, micSource)
        routeSession = route
        mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mr.setAudioChannels(1)
        mr.setAudioSamplingRate(SAMPLE_RATE_HZ)
        mr.setAudioEncodingBitRate(BIT_RATE_BPS)
        mr.setOutputFile(outputFile.absolutePath)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          route.preferredInputDevice?.let { dev -> runCatching { mr.setPreferredDevice(dev) } }
        }
        mr.prepare()
        mr.start()

        recorder = mr
        currentFile = outputFile
        recording = true
        paused = false
        accumulatedMs = 0L
        segmentStartElapsedMs = SystemClock.elapsedRealtime()
      } catch (t: Throwable) {
        runCatching { mr.reset() }
        runCatching { mr.release() }
        runCatching { outputFile.delete() }
        recorder = null
        currentFile = null
        recording = false
        paused = false
        throw t
      }
    }
  }

  fun pause(): Boolean =
    synchronized(lock) {
      val mr = recorder ?: return false
      if (!recording || paused) return false
      val stoppedCleanly =
        runCatching {
          mr.pause()
          true
        }.getOrDefault(false)
      if (stoppedCleanly) {
        accumulatedMs += (SystemClock.elapsedRealtime() - segmentStartElapsedMs).coerceAtLeast(0L)
        paused = true
      }
      stoppedCleanly
    }

  fun resume(): Boolean =
    synchronized(lock) {
      val mr = recorder ?: return false
      if (!recording || !paused) return false
      val resumedCleanly =
        runCatching {
          mr.resume()
          true
        }.getOrDefault(false)
      if (resumedCleanly) {
        segmentStartElapsedMs = SystemClock.elapsedRealtime()
        paused = false
      }
      resumedCleanly
    }

  fun currentElapsedMs(): Long =
    synchronized(lock) {
      if (!recording) return 0L
      if (paused) {
        accumulatedMs
      } else {
        accumulatedMs + (SystemClock.elapsedRealtime() - segmentStartElapsedMs).coerceAtLeast(0L)
      }
    }

  fun pollAmplitude(): Float =
    synchronized(lock) {
      val mr = recorder ?: return 0f
      if (!recording || paused) return 0f
      val raw = runCatching { mr.maxAmplitude }.getOrDefault(0)
      val normalized = (raw / 24576f).coerceIn(0f, 1f)
      sqrt(normalized)
    }

  fun stopAndSave(): RoomRecordingResult? =
    synchronized(lock) {
      val file = currentFile ?: return null
      val mr = recorder
      val finalDurationMs =
        if (!recording) {
          0L
        } else if (paused) {
          accumulatedMs
        } else {
          accumulatedMs + (SystemClock.elapsedRealtime() - segmentStartElapsedMs).coerceAtLeast(0L)
        }

      var stopOk = false
      if (mr != null) {
        stopOk = runCatching { mr.stop() }.isSuccess
        runCatching { mr.reset() }
        runCatching { mr.release() }
      }

      runCatching { routeSession?.release() }
      routeSession = null
      recorder = null
      currentFile = null
      recording = false
      paused = false
      accumulatedMs = 0L

      val validFile = stopOk && file.exists() && file.length() > 0L && finalDurationMs >= MIN_SAVE_DURATION_MS
      if (!validFile) {
        runCatching { file.delete() }
      }
      RoomRecordingResult(
        file = file,
        durationMs = finalDurationMs,
        saved = validFile,
      )
    }

  fun cancel() {
    synchronized(lock) {
      cleanupLocked(deleteFile = true)
    }
  }

  private fun cleanupLocked(deleteFile: Boolean) {
    val mr = recorder
    val file = currentFile
    if (mr != null) {
      if (recording) {
        runCatching { mr.stop() }
      }
      runCatching { mr.reset() }
      runCatching { mr.release() }
    }
    if (deleteFile && file != null) {
      runCatching { file.delete() }
    }
    runCatching { routeSession?.release() }
    routeSession = null
    recorder = null
    currentFile = null
    recording = false
    paused = false
    accumulatedMs = 0L
  }

  companion object {
    private const val SAMPLE_RATE_HZ = 44100
    private const val BIT_RATE_BPS = 96000
    private const val MIN_SAVE_DURATION_MS = 400L
  }
}
