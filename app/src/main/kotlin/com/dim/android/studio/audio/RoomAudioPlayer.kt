package com.dim.android.studio.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class RoomPlaybackState(
  val loadedSessionId: String? = null,
  val isPreparing: Boolean = false,
  val isPrepared: Boolean = false,
  val isPlaying: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val speed: Float = 1.0f,
  val errorMessage: String? = null,
)

object PlaybackSeekMath {
  val SUPPORTED_SPEEDS = listOf(1.0f, 1.25f, 1.5f, 2.0f)

  fun clampSeekPosition(targetMs: Long, durationMs: Long): Long {
    val safeDuration = durationMs.coerceAtLeast(0L)
    return targetMs.coerceIn(0L, safeDuration)
  }

  fun seekBy(currentMs: Long, deltaMs: Long, durationMs: Long): Long =
    clampSeekPosition(currentMs + deltaMs, durationMs)

  fun nextSpeed(currentSpeed: Float): Float {
    val idx = SUPPORTED_SPEEDS.indexOfFirst { kotlin.math.abs(it - currentSpeed) < 0.05f }
    return if (idx < 0) SUPPORTED_SPEEDS[0] else SUPPORTED_SPEEDS[(idx + 1) % SUPPORTED_SPEEDS.size]
  }
}

/**
 * Safe [MediaPlayer] wrapper providing async preparation, clamped `-10s`/`+10s` seeking,
 * variable speed (`1x`..`2x`) via [android.media.PlaybackParams], and 60ms position ticks.
 */
class RoomAudioPlayer {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var player: MediaPlayer? = null
  private var tickJob: Job? = null
  private var pendingAutoPlay = false
  private var pendingInitialSeekMs = 0L

  private val _state = MutableStateFlow(RoomPlaybackState())
  val state: StateFlow<RoomPlaybackState> = _state.asStateFlow()

  fun load(
    sessionId: String,
    audioFile: File,
    fallbackDurationMs: Long = 0L,
    autoPlay: Boolean = false,
    initialPositionMs: Long = 0L,
  ) {
    releasePlayerOnly()
    if (!audioFile.exists() || audioFile.length() == 0L) {
      _state.value =
        RoomPlaybackState(
          loadedSessionId = sessionId,
          durationMs = fallbackDurationMs.coerceAtLeast(0L),
          speed = _state.value.speed,
          errorMessage = "Audio file is missing on disk.",
        )
      return
    }

    pendingAutoPlay = autoPlay
    pendingInitialSeekMs = initialPositionMs.coerceAtLeast(0L)
    val preservedSpeed = _state.value.speed

    _state.value =
      RoomPlaybackState(
        loadedSessionId = sessionId,
        isPreparing = true,
        isPrepared = false,
        isPlaying = false,
        positionMs = initialPositionMs.coerceAtLeast(0L),
        durationMs = fallbackDurationMs.coerceAtLeast(0L),
        speed = preservedSpeed,
        errorMessage = null,
      )

    val mp = MediaPlayer()
    player = mp
    try {
      mp.setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_MEDIA)
          .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
          .build(),
      )
      mp.setDataSource(audioFile.absolutePath)
      mp.setOnPreparedListener { preparedMp ->
        if (player !== preparedMp) return@setOnPreparedListener
        val duration = preparedMp.duration.toLong().coerceAtLeast(fallbackDurationMs).coerceAtLeast(0L)
        val clampedSeek = PlaybackSeekMath.clampSeekPosition(pendingInitialSeekMs, duration)
        if (clampedSeek > 0L) {
          runCatching { preparedMp.seekTo(clampedSeek, MediaPlayer.SEEK_CLOSEST) }
        }
        _state.value =
          _state.value.copy(
            isPreparing = false,
            isPrepared = true,
            durationMs = duration,
            positionMs = clampedSeek,
            errorMessage = null,
          )
        if (pendingAutoPlay) {
          pendingAutoPlay = false
          play()
        }
      }
      mp.setOnCompletionListener { completedMp ->
        if (player !== completedMp) return@setOnCompletionListener
        tickJob?.cancel()
        tickJob = null
        val duration = _state.value.durationMs
        _state.value =
          _state.value.copy(
            isPlaying = false,
            positionMs = duration,
          )
      }
      mp.setOnErrorListener { errorMp, what, extra ->
        if (player !== errorMp) return@setOnErrorListener true
        releasePlayerOnly()
        _state.value =
          _state.value.copy(
            isPreparing = false,
            isPrepared = false,
            isPlaying = false,
            errorMessage = "Audio playback failed ($what/$extra).",
          )
        true
      }
      mp.prepareAsync()
    } catch (_: Throwable) {
      releasePlayerOnly()
      _state.value =
        _state.value.copy(
          isPreparing = false,
          isPrepared = false,
          isPlaying = false,
          errorMessage = "Unable to open audio recording.",
        )
    }
  }

  fun play() {
    val mp = player ?: return
    val cur = _state.value
    if (!cur.isPrepared) {
      pendingAutoPlay = true
      return
    }
    if (cur.durationMs > 0L && cur.positionMs >= cur.durationMs - 150L) {
      runCatching { mp.seekTo(0L, MediaPlayer.SEEK_CLOSEST) }
      _state.value = _state.value.copy(positionMs = 0L)
    }
    runCatching {
      runCatching { mp.playbackParams = mp.playbackParams.setSpeed(cur.speed) }
      if (!mp.isPlaying) {
        mp.start()
      }
      _state.value = _state.value.copy(isPlaying = true, errorMessage = null)
      startPositionTickLoop()
    }.onFailure {
      _state.value = _state.value.copy(isPlaying = false, errorMessage = "Unable to start playback.")
    }
  }

  fun pause() {
    tickJob?.cancel()
    tickJob = null
    pendingAutoPlay = false
    val mp = player
    if (mp != null && _state.value.isPrepared) {
      runCatching {
        if (mp.isPlaying) {
          mp.pause()
        }
        val pos = mp.currentPosition.toLong().coerceAtLeast(0L)
        _state.value = _state.value.copy(isPlaying = false, positionMs = pos)
      }.onFailure {
        _state.value = _state.value.copy(isPlaying = false)
      }
    } else {
      _state.value = _state.value.copy(isPlaying = false)
    }
  }

  fun togglePlayPause() {
    if (_state.value.isPlaying) pause() else play()
  }

  fun seekTo(targetMs: Long) {
    val cur = _state.value
    val clamped = PlaybackSeekMath.clampSeekPosition(targetMs, cur.durationMs)
    if (cur.isPrepared) {
      val mp = player
      if (mp != null) {
        runCatching { mp.seekTo(clamped, MediaPlayer.SEEK_CLOSEST) }
      }
    } else {
      pendingInitialSeekMs = clamped
    }
    _state.value = cur.copy(positionMs = clamped)
  }

  fun seekBy(deltaMs: Long) {
    val cur = _state.value
    val target = PlaybackSeekMath.seekBy(cur.positionMs, deltaMs, cur.durationMs)
    seekTo(target)
  }

  fun setSpeed(speed: Float) {
    val safeSpeed = speed.coerceIn(0.5f, 2.5f)
    val cur = _state.value
    _state.value = cur.copy(speed = safeSpeed)
    val mp = player ?: return
    if (cur.isPrepared && cur.isPlaying) {
      runCatching {
        mp.playbackParams = mp.playbackParams.setSpeed(safeSpeed)
      }
    }
  }

  fun release() {
    releasePlayerOnly()
    _state.value = RoomPlaybackState(speed = _state.value.speed)
  }

  fun close() {
    release()
    scope.cancel()
  }

  private fun releasePlayerOnly() {
    tickJob?.cancel()
    tickJob = null
    pendingAutoPlay = false
    val mp = player
    player = null
    if (mp != null) {
      runCatching {
        if (mp.isPlaying) mp.stop()
      }
      runCatching { mp.reset() }
      runCatching { mp.release() }
    }
  }

  private fun startPositionTickLoop() {
    tickJob?.cancel()
    tickJob =
      scope.launch {
        while (isActive && _state.value.isPlaying) {
          val mp = player ?: break
          if (!_state.value.isPrepared) break
          val pos = runCatching { mp.currentPosition.toLong().coerceAtLeast(0L) }.getOrNull()
          if (pos != null) {
            val dur = _state.value.durationMs
            _state.value =
              _state.value.copy(
                positionMs = if (dur > 0L) pos.coerceAtMost(dur) else pos,
              )
          }
          delay(TICK_INTERVAL_MS)
        }
      }
  }

  companion object {
    const val TICK_INTERVAL_MS = 60L
  }
}
