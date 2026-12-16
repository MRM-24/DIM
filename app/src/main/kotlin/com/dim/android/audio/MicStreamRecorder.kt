package com.dim.android.audio

import android.annotation.SuppressLint
import android.content.Context
import com.dim.android.data.MicInputSource
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min

/**
 * Streams 16 kHz mono 16-bit PCM audio from the Android microphone using VOICE_RECOGNITION
 * (which enables platform acoustic echo cancellation / noise suppression / AGC).
 */
class MicStreamRecorder(
  private val sampleRate: Int = 16000,
  private val micBoost: Boolean = true,
  private val targetRms: Float = 0.15f,
  private val maxGain: Float = 20.0f,
  private val context: Context? = null,
  private val micInputSource: MicInputSource = MicInputSource.AUTO,
) {
  private val running = AtomicBoolean(false)
  private val muted = AtomicBoolean(false)
  private var thread: Thread? = null
  private val rawChunks = ArrayList<FloatArray>()
  private val rawLock = Any()

  var isMuted: Boolean
    get() = muted.get()
    set(value) {
      muted.set(value)
    }

  val isRecording: Boolean
    get() = running.get()

  @SuppressLint("MissingPermission")
  fun start(
    onBoostedPcmChunk: (ByteArray) -> Unit,
    onAudioLevel: (Float) -> Unit,
    onRawChunk: (FloatArray, Double) -> Unit = { _, _ -> },
    onError: (Throwable) -> Unit,
  ) {
    if (!running.compareAndSet(false, true)) return
    muted.set(false)
    synchronized(rawLock) { rawChunks.clear() }

    val frameSamples = sampleRate / 10 // 100 ms = 1600 samples
    val minBufBytes =
      AudioRecord.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
      )
    val bufferBytes = maxOf(minBufBytes, frameSamples * 2 * 4)

    val worker =
      Thread(
        {
          var recorder: AudioRecord? = null
          var routeSession: AudioRouteSession? = null
          try {
            routeSession = context?.let { AudioInputRouter.acquireRoute(it, micInputSource) }
            val audioSource =
              if (routeSession?.preferredInputDevice != null && micInputSource != MicInputSource.PHONE_MIC) {
                MediaRecorder.AudioSource.VOICE_COMMUNICATION
              } else {
                MediaRecorder.AudioSource.VOICE_RECOGNITION
              }
            recorder =
              AudioRecord(
                audioSource,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes,
              )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
              recorder.release()
              recorder =
                AudioRecord(
                  MediaRecorder.AudioSource.VOICE_RECOGNITION,
                  sampleRate,
                  AudioFormat.CHANNEL_IN_MONO,
                  AudioFormat.ENCODING_PCM_16BIT,
                  bufferBytes,
                )
            }
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
              throw IllegalStateException("Microphone AudioRecord failed to initialize")
            }
            routeSession?.preferredInputDevice?.let { dev ->
              runCatching { recorder.preferredDevice = dev }
            }

            val normalizer =
              if (micBoost) {
                StreamingGainNormalizer(
                  targetRms = targetRms,
                  maxGain = maxGain,
                  noiseFloorRms = 0.0003,
                )
              } else {
                null
              }

            val shortBuf = ShortArray(frameSamples)
            recorder.startRecording()

            while (running.get()) {
              val read = recorder.read(shortBuf, 0, frameSamples)
              if (read <= 0) continue

              if (muted.get()) {
                onAudioLevel(0.0f)
                continue
              }

              val rawFloat = AudioDsp.shortPcmToFloat(shortBuf, read)
              synchronized(rawLock) { rawChunks.add(rawFloat) }
              val rawRms = AudioDsp.computeRms(rawFloat)
              onRawChunk(rawFloat, rawRms)

              val processed = normalizer?.process(rawFloat) ?: rawFloat
              val displayRms = AudioDsp.computeRms(processed)
              onAudioLevel(min(1.0f, (displayRms * 5.0).toFloat()))
              onBoostedPcmChunk(AudioDsp.floatToPcm16LeBytes(processed))
            }
          } catch (t: Throwable) {
            if (running.get()) onError(t)
          } finally {
            runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
            runCatching { routeSession?.release() }
          }
        },
        "DimMicStream",
      )
    thread = worker
    worker.start()
  }

  fun stopAndCollectRaw(): FloatArray {
    running.set(false)
    runCatching { thread?.join(600) }
    thread = null

    val chunksCopy: List<FloatArray>
    synchronized(rawLock) {
      chunksCopy = rawChunks.toList()
      rawChunks.clear()
    }
    if (chunksCopy.isEmpty()) return FloatArray(0)
    val total = chunksCopy.sumOf { it.size }
    val out = FloatArray(total)
    var offset = 0
    for (c in chunksCopy) {
      c.copyInto(out, destinationOffset = offset)
      offset += c.size
    }
    return out
  }
}
