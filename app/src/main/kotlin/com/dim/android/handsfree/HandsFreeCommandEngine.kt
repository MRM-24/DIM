package com.dim.android.handsfree

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import com.dim.android.audio.AudioInputRouter
import com.dim.android.audio.CommuteVoiceResolver
import com.dim.android.audio.MicStreamRecorder
import com.dim.android.data.DictationProvider
import com.dim.android.data.DictationSettings
import com.dim.android.data.LanguagePreset
import com.dim.android.gemini.BanglishNormalizer
import com.dim.android.gemini.GeminiLiveClient
import com.dim.android.gemini.LiveSessionHandle
import com.dim.android.gemini.WhisperRestClient
import com.dim.android.service.ServiceBridge
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Privacy-first Push-to-Talk & Live Ledger capture engine:
 * - Never listens in the background (strictly on-demand per trigger).
 * - Uses the exact same Gemini 3.5 Live Transcribe streaming pipeline (+ BanglishNormalizer)
 *   as regular DIM Dictation for full accuracy.
 * - Supports manual start/stop capture for UI buttons (never cuts off mid-speech) and
 *   generous 3.5s pause / 30s max auto-stop for hands-free neckband commands.
 */
class HandsFreeCommandEngine(private val context: Context) {
  private val appCtx = context.applicationContext
  private val settingsStore = ServiceBridge.getSettingsStore(appCtx)
  private val geminiClient = GeminiLiveClient()
  private val whisperClient = WhisperRestClient(geminiClient.sharedHttpClient)
  private val mainHandler = Handler(Looper.getMainLooper())

  private var tts: TextToSpeech? = null
  private var ttsReady = false

  // Manual live capture state (used by Market Watch -> Ledger "Speak / Stop" button)
  private var manualRecorder: MicStreamRecorder? = null
  private var manualLiveSession: LiveSessionHandle? = null
  private var manualSettings: DictationSettings? = null

  /**
   * Starts manual-stop live capture using Gemini 3.5 Live Transcribe (or active provider)
   * with live interim captions and NO auto-cutoff. Call [stopManualLiveCapture] when finished.
   */
  fun startManualLiveCapture(
    onInterim: (String) -> Unit = {},
    onError: (String) -> Unit = {},
  ) {
    cancelManualLiveCapture()
    val settings = settingsStore.settings.value
    manualSettings = settings
    playChime(start = true)

    val useGeminiLive =
      settings.provider == DictationProvider.GEMINI &&
        settings.liveStreaming &&
        settings.apiKey.isNotBlank()

    val session =
      if (useGeminiLive) {
        geminiClient.startLiveSession(settings) { interim ->
          mainHandler.post { onInterim(interim) }
        }
      } else {
        null
      }
    manualLiveSession = session

    val recorder =
      MicStreamRecorder(
        sampleRate = 16000,
        micBoost = settings.micBoost,
        targetRms = settings.targetRms,
        maxGain = settings.maxGain,
        context = appCtx,
        micInputSource = settings.micInputSource,
      )
    manualRecorder = recorder

    recorder.start(
      onBoostedPcmChunk = { pcmBytes -> session?.pushAudio(pcmBytes) },
      onAudioLevel = {},
      onError = { err ->
        mainHandler.post { onError(err.message ?: "Microphone error") }
      },
    )
  }

  /**
   * Stops manual live capture, releases Bluetooth SCO immediately, and returns the
   * finalized high-accuracy transcript.
   */
  suspend fun stopManualLiveCapture(): String {
    val recorder = manualRecorder ?: return ""
    val session = manualLiveSession
    val settings = manualSettings ?: settingsStore.settings.value
    manualRecorder = null
    manualLiveSession = null
    manualSettings = null

    playChime(start = false)
    val rawSamples = withContext(Dispatchers.IO) { recorder.stopAndCollectRaw() }

    val rawText = finalizeTranscript(rawSamples, session, settings)
    return postProcessTranscript(rawText, settings)
  }

  fun cancelManualLiveCapture() {
    runCatching { manualLiveSession?.cancel() }
    runCatching { manualRecorder?.stopAndCollectRaw() }
    manualLiveSession = null
    manualRecorder = null
    manualSettings = null
  }

  suspend fun captureAndExecute(
    onStatus: (String) -> Unit = {},
  ): CommandExecutionResult {
    val settings = settingsStore.settings.value
    playChime(start = true)
    onStatus("Listening...")

    val transcript =
      try {
        if (settings.handsFreeOfflineSpeech) {
          captureWithAndroidOfflineSpeech(settings)
        } else {
          captureWithDimProviderLive(settings, onStatus)
        }
      } catch (e: Throwable) {
        playChime(start = false)
        val msg = e.message?.take(80) ?: "Could not capture voice command."
        speakConfirmation(msg, settings)
        return CommandExecutionResult(
          recognizedText = "",
          spokenResponse = msg,
          uiSummary = msg,
          actionType = "error",
        )
      }

    playChime(start = false)
    if (transcript.isBlank()) {
      val msg = "No speech detected."
      speakConfirmation(msg, settings)
      return CommandExecutionResult("", msg, msg, "empty")
    }

    onStatus("Running: $transcript")
    val result = HandsFreeCommandRouter.execute(appCtx, transcript)
    speakConfirmation(result.spokenResponse, settings)
    onStatus(result.uiSummary)
    return result
  }

  private suspend fun captureWithAndroidOfflineSpeech(settings: DictationSettings): String {
    val deferred = CompletableDeferred<String>()
    val route = AudioInputRouter.acquireRoute(appCtx, settings.micInputSource)
    var recognizer: SpeechRecognizer? = null

    try {
      withContext(Dispatchers.Main) {
        if (!SpeechRecognizer.isRecognitionAvailable(appCtx)) {
          deferred.complete("")
          return@withContext
        }
        recognizer =
          SpeechRecognizer.createSpeechRecognizer(appCtx).apply {
            setRecognitionListener(
              object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                  if (!deferred.isCompleted) deferred.complete("")
                }
                override fun onResults(results: Bundle?) {
                  val best =
                    results
                      ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                      ?.firstOrNull()
                      .orEmpty()
                  if (!deferred.isCompleted) deferred.complete(best)
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
              },
            )
          }
        val intent =
          Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US.toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
          }
        recognizer?.startListening(intent)
      }
      return withTimeoutOrNull(18_000L) { deferred.await() }.orEmpty().trim()
    } finally {
      withContext(Dispatchers.Main) {
        runCatching {
          recognizer?.stopListening()
          recognizer?.destroy()
        }
      }
      route.release()
    }
  }

  private suspend fun captureWithDimProviderLive(
    settings: DictationSettings,
    onStatus: (String) -> Unit,
  ): String {
    if (settings.activeApiKey().isBlank()) {
      return captureWithAndroidOfflineSpeech(settings)
    }

    val useGeminiLive =
      settings.provider == DictationProvider.GEMINI && settings.liveStreaming

    val session =
      if (useGeminiLive) {
        geminiClient.startLiveSession(settings) { interim ->
          if (interim.isNotBlank()) onStatus(interim)
        }
      } else {
        null
      }

    val recorder =
      MicStreamRecorder(
        sampleRate = 16000,
        micBoost = settings.micBoost,
        targetRms = settings.targetRms,
        maxGain = settings.maxGain,
        context = appCtx,
        micInputSource = settings.micInputSource,
      )

    var hasSpoken = false
    var lastSpeechMs = System.currentTimeMillis()
    val startMs = System.currentTimeMillis()
    var recordError: Throwable? = null

    recorder.start(
      onBoostedPcmChunk = { pcmBytes -> session?.pushAudio(pcmBytes) },
      onAudioLevel = {},
      onRawChunk = { _, rms ->
        if (rms >= 0.001) {
          hasSpoken = true
          lastSpeechMs = System.currentTimeMillis()
        }
      },
      onError = { err -> recordError = err },
    )

    // Generous 3.5s silence auto-stop after speech starts, or max 30s (never cuts off mid-pause)
    while (recorder.isRecording && recordError == null) {
      delay(150)
      val now = System.currentTimeMillis()
      val elapsed = now - startMs
      if (elapsed >= 30_000L) break
      if (hasSpoken && (now - lastSpeechMs) >= 3_500L && elapsed >= 1_800L) break
      if (!hasSpoken && elapsed >= 7_000L) break
    }

    val samples = withContext(Dispatchers.IO) { recorder.stopAndCollectRaw() }
    recordError?.let {
      session?.cancel()
      throw it
    }
    if (samples.size < 4000 && session?.hasTranscript != true) {
      session?.cancel()
      return ""
    }

    onStatus("Finalizing...")
    val rawText = finalizeTranscript(samples, session, settings)
    return postProcessTranscript(rawText, settings)
  }

  private suspend fun finalizeTranscript(
    rawSamples: FloatArray,
    session: LiveSessionHandle?,
    settings: DictationSettings,
  ): String {
    if (settings.activeApiKey().isBlank()) {
      session?.cancel()
      return ""
    }
    return when (settings.provider) {
      DictationProvider.GEMINI -> {
        val liveText =
          if (session != null) {
            runCatching { session.finish(10_000L) }.getOrNull().orEmpty().trim()
          } else {
            ""
          }
        if (liveText.isNotEmpty()) {
          liveText
        } else if (rawSamples.size >= 4000) {
          geminiClient.transcribeBatch(rawSamples, settings).trim()
        } else {
          ""
        }
      }
      DictationProvider.GROQ, DictationProvider.OPENAI -> {
        session?.cancel()
        if (rawSamples.size >= 4000) {
          whisperClient.transcribe(rawSamples, settings).trim()
        } else {
          ""
        }
      }
    }
  }

  private fun postProcessTranscript(raw: String, settings: DictationSettings): String {
    val clean = raw.trim()
    if (clean.isEmpty()) return ""
    return if (settings.languagePreset == LanguagePreset.BANGLISH) {
      BanglishNormalizer.normalize(clean, settings.banglishOverrides)
    } else {
      clean
    }
  }

  private fun playChime(start: Boolean) {
    runCatching {
      val tone = if (start) ToneGenerator.TONE_PROP_BEEP else ToneGenerator.TONE_PROP_ACK
      val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 65)
      tg.startTone(tone, 110)
      mainHandler.postDelayed({ runCatching { tg.release() } }, 220)
    }
  }

  fun speakConfirmation(text: String, settings: DictationSettings = settingsStore.settings.value) {
    val clean = text.trim()
    if (clean.isEmpty()) return
    mainHandler.post {
      if (tts != null && ttsReady) {
        CommuteVoiceResolver.applyEnglishVoice(tts!!, settings.commuteVoiceType, settings.commuteSpeechRate)
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "dim_cmd_reply")
        return@post
      }
      tts =
        TextToSpeech(appCtx) { status ->
          if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            tts?.let { engine ->
              CommuteVoiceResolver.applyEnglishVoice(engine, settings.commuteVoiceType, settings.commuteSpeechRate)
              engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "dim_cmd_reply")
            }
          }
        }
    }
  }

  fun shutdown() {
    cancelManualLiveCapture()
    runCatching {
      tts?.stop()
      tts?.shutdown()
    }
    tts = null
    ttsReady = false
  }
}
