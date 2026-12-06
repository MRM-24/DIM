package com.dim.android.audio

import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Real-time automatic gain control (AGC), active-window RMS speech detection,
 * and 16-bit little-endian PCM / WAV encoding for quiet-microphone robustness.
 */
object AudioDsp {
  fun computeRms(samples: FloatArray): Double {
    if (samples.isEmpty()) return 0.0
    var sumSq = 0.0
    for (s in samples) {
      val d = s.toDouble()
      sumSq += d * d
    }
    return sqrt(sumSq / samples.size)
  }

  fun computeActiveRms(samples: FloatArray, windowSamples: Int = 1600): Double {
    if (samples.isEmpty()) return 0.0
    val win = max(1, min(windowSamples, samples.size))
    var peakRms = 0.0
    var idx = 0
    while (idx < samples.size) {
      val end = min(samples.size, idx + win)
      var sumSq = 0.0
      for (i in idx until end) {
        val d = samples[i].toDouble()
        sumSq += d * d
      }
      val rms = sqrt(sumSq / (end - idx))
      if (rms > peakRms) peakRms = rms
      idx = end
    }
    return peakRms
  }

  fun shortPcmToFloat(pcm: ShortArray, count: Int = pcm.size): FloatArray {
    val out = FloatArray(count)
    for (i in 0 until count) {
      out[i] = pcm[i] / 32768.0f
    }
    return out
  }

  fun floatToPcm16LeBytes(samples: FloatArray): ByteArray {
    val out = ByteArray(samples.size * 2)
    for (i in samples.indices) {
      val clamped = samples[i].coerceIn(-1.0f, 1.0f)
      val s = (clamped * 32767.0f).toInt().coerceIn(-32768, 32767)
      out[i * 2] = (s and 0xFF).toByte()
      out[i * 2 + 1] = ((s ushr 8) and 0xFF).toByte()
    }
    return out
  }

  fun normalizeBatchAudio(
    samples: FloatArray,
    targetRms: Float = 0.15f,
    maxGain: Float = 20.0f,
    peakLimit: Float = 0.95f,
    noiseFloorRms: Double = 0.0002,
  ): FloatArray {
    if (samples.isEmpty()) return samples
    val rms = computeRms(samples)
    if (rms < noiseFloorRms) return samples
    var gain = min(maxGain.toDouble(), targetRms.toDouble() / rms)
    var peak = 0.0f
    for (s in samples) {
      val a = abs(s)
      if (a > peak) peak = a
    }
    if (peak > 0.0f) {
      gain = min(gain, peakLimit.toDouble() / peak.toDouble())
    }
    if (gain <= 1.05 && peak <= peakLimit) return samples
    val g = gain.toFloat()
    return FloatArray(samples.size) { i -> samples[i] * g }
  }

  fun encodeWavBytes(pcm16LeBytes: ByteArray, sampleRate: Int = 16000): ByteArray {
    val totalDataLen = pcm16LeBytes.size + 36
    val byteRate = sampleRate * 2
    val out = ByteArrayOutputStream(44 + pcm16LeBytes.size)
    fun writeIntLe(v: Int) {
      out.write(v and 0xFF)
      out.write((v ushr 8) and 0xFF)
      out.write((v ushr 16) and 0xFF)
      out.write((v ushr 24) and 0xFF)
    }
    fun writeShortLe(v: Int) {
      out.write(v and 0xFF)
      out.write((v ushr 8) and 0xFF)
    }
    out.write("RIFF".toByteArray(Charsets.US_ASCII))
    writeIntLe(totalDataLen)
    out.write("WAVEfmt ".toByteArray(Charsets.US_ASCII))
    writeIntLe(16) // PCM subchunk size
    writeShortLe(1) // PCM format
    writeShortLe(1) // Mono
    writeIntLe(sampleRate)
    writeIntLe(byteRate)
    writeShortLe(2) // Block align
    writeShortLe(16) // Bits per sample
    out.write("data".toByteArray(Charsets.US_ASCII))
    writeIntLe(pcm16LeBytes.size)
    out.write(pcm16LeBytes)
    return out.toByteArray()
  }
}

class StreamingGainNormalizer(
  private val targetRms: Float = 0.15f,
  private val maxGain: Float = 20.0f,
  private val peakLimit: Float = 0.95f,
  private val noiseFloorRms: Double = 0.0003,
) {
  private var gain: Float = 1.0f

  fun process(chunk: FloatArray): FloatArray {
    if (chunk.isEmpty()) return chunk
    val rms = AudioDsp.computeRms(chunk)
    var peak = 0.0f
    for (s in chunk) {
      val a = abs(s)
      if (a > peak) peak = a
    }

    if (rms >= noiseFloorRms) {
      val desired = min(maxGain, (targetRms / max(rms, 1e-6)).toFloat())
      val alpha = if (desired > gain) 0.35f else 0.65f
      gain = (1.0f - alpha) * gain + alpha * desired
      gain = gain.coerceIn(1.0f, maxGain)
    } else {
      gain = max(1.0f, gain * 0.92f)
    }

    var effectiveGain = gain
    if (peak > 0.0f && peak * effectiveGain > peakLimit) {
      effectiveGain = peakLimit / peak
      gain = min(gain, effectiveGain)
    }
    if (abs(effectiveGain - 1.0f) < 0.02f) return chunk
    return FloatArray(chunk.size) { i -> chunk[i] * effectiveGain }
  }
}
