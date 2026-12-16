package com.dim.android.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import com.dim.android.audio.AudioDsp
import com.dim.android.audio.MicStreamRecorder
import com.dim.android.data.ContextToneMode
import com.dim.android.data.DictationProvider
import com.dim.android.data.DictationSettings
import com.dim.android.data.LanguagePreset
import com.dim.android.data.HistoryRepository
import com.dim.android.data.RetentionPruner
import com.dim.android.data.SettingsStore
import com.dim.android.data.VoiceTriggerEngine
import com.dim.android.gemini.DiarizationClient
import com.dim.android.gemini.GeminiLiveClient
import com.dim.android.gemini.GeminiLiveException
import com.dim.android.gemini.GeminiProtocol
import com.dim.android.gemini.LiveSessionHandle
import com.dim.android.gemini.ToneFormatterClient
import com.dim.android.gemini.WhisperRestClient
import com.dim.android.security.SecurityGuards
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

enum class DictationPhase {
  IDLE,
  LISTENING,
  MUTED,
  FINALIZING,
  REVIEW,
  ERROR,
}

data class DictationUiState(
  val phase: DictationPhase = DictationPhase.IDLE,
  val liveCaption: String = "",
  val reviewText: String = "",
  val audioLevel: Float = 0f,
  val statusMessage: String = "",
)

class DictationCoordinator(
  private val context: Context,
  private val settingsStore: SettingsStore,
  private val historyRepository: HistoryRepository,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val liveClient = GeminiLiveClient()
  private val whisperClient = WhisperRestClient(liveClient.sharedHttpClient)
  private val toneFormatter = ToneFormatterClient(liveClient.sharedHttpClient)
  private val diarizationClient = DiarizationClient(liveClient.sharedHttpClient)

  private val _state = MutableStateFlow(DictationUiState())
  val state: StateFlow<DictationUiState> = _state.asStateFlow()

  private var recorder: MicStreamRecorder? = null
  private var liveHandle: LiveSessionHandle? = null
  private var activeSettings: DictationSettings = settingsStore.settings.value
  private var startedAtMillis: Long = 0L
  private var pendingDurationMs: Long = 0L
  private var reviewBeforeDeliver: Boolean = false
  private var skipHistory: Boolean = false
  private var shouldSaveHistoryCheck: () -> Boolean = { true }
  private var pendingOriginalRawText: String? = null
  private var onDeliverCallback: ((String) -> Unit)? = null

  private val stopping = AtomicBoolean(false)
  private var hadSpeechEnergy = false
  private var lastSpeechMillis = 0L

  suspend fun reformatText(text: String, targetTone: ContextToneMode): String {
    val clean = toneFormatter.formatText(text, targetTone, settingsStore.settings.value)
    return clean.trim()
  }

  suspend fun draftTriggerInstruction(goalDescription: String): String {
    return toneFormatter.draftTriggerInstruction(goalDescription, settingsStore.settings.value).trim()
  }

  suspend fun generateSarcasticPrompts(count: Int = 12): List<String> {
    return toneFormatter.generateSarcasticPrompts(settingsStore.settings.value, count)
  }

  suspend fun generateMeetingMinutes(transcriptText: String, title: String): String {
    return toneFormatter.generateMeetingMinutes(transcriptText, title, settingsStore.settings.value).trim()
  }

  fun start(
    reviewBeforeDeliver: Boolean = false,
    skipHistory: Boolean = false,
    shouldSaveHistory: () -> Boolean = { true },
    onDeliver: (String) -> Unit,
  ) {
    val cur = _state.value.phase
    if (cur == DictationPhase.LISTENING ||
      cur == DictationPhase.MUTED ||
      cur == DictationPhase.FINALIZING
    ) {
      return
    }

    val settings = settingsStore.settings.value
    if (settings.activeApiKey().isBlank()) {
      _state.value =
        DictationUiState(
          phase = DictationPhase.ERROR,
          statusMessage = "Set your ${settings.provider.shortLabel} API key in Settings first.",
        )
      return
    }
    if (
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      _state.value =
        DictationUiState(
          phase = DictationPhase.ERROR,
          statusMessage = "Microphone permission is required.",
        )
      return
    }

    stopping.set(false)
    activeSettings = settings
    this.reviewBeforeDeliver = reviewBeforeDeliver
    this.skipHistory = skipHistory
    this.shouldSaveHistoryCheck = shouldSaveHistory
    pendingOriginalRawText = null
    onDeliverCallback = onDeliver
    startedAtMillis = System.currentTimeMillis()
    pendingDurationMs = 0L
    hadSpeechEnergy = false
    lastSpeechMillis = startedAtMillis

    val useGeminiLive =
      settings.provider == DictationProvider.GEMINI &&
        settings.liveStreaming &&
        !settings.diarizeSpeakers
    val session =
      if (useGeminiLive) {
        liveClient.startLiveSession(settings) { interim ->
          if (_state.value.phase == DictationPhase.LISTENING ||
            _state.value.phase == DictationPhase.MUTED
          ) {
            _state.value = _state.value.copy(liveCaption = interim)
          }
        }
      } else {
        null
      }
    liveHandle = session

    val mic =
      MicStreamRecorder(
        sampleRate = 16000,
        micBoost = settings.micBoost,
        targetRms = settings.targetRms,
        maxGain = settings.maxGain,
        context = context,
        micInputSource = settings.micInputSource,
      )
    recorder = mic

    val listeningStatus =
      if (settings.diarizeSpeakers) {
        "Listening (${settings.provider.shortLabel} · Diarize)..."
      } else {
        "Listening (${settings.provider.shortLabel})..."
      }

    _state.value =
      DictationUiState(
        phase = DictationPhase.LISTENING,
        liveCaption = "",
        reviewText = "",
        audioLevel = 0f,
        statusMessage = listeningStatus,
      )
    vibrateTick(settings)

    val autoStopMs = settings.silenceAutoStop.millis
    mic.start(
      onBoostedPcmChunk = { pcmBytes -> session?.pushAudio(pcmBytes) },
      onAudioLevel = { level ->
        val p = _state.value.phase
        if (p == DictationPhase.LISTENING) {
          _state.value = _state.value.copy(audioLevel = level)
        }
      },
      onRawChunk = { _, rms ->
        val now = System.currentTimeMillis()
        if (rms >= 0.001) {
          hadSpeechEnergy = true
          lastSpeechMillis = now
        } else if (autoStopMs > 0L && hadSpeechEnergy && now - lastSpeechMillis >= autoStopMs) {
          scope.launch { finishAndDeliver() }
        }
      },
      onError = { err ->
        scope.launch {
          session?.cancel()
          mic.stopAndCollectRaw()
          _state.value =
            DictationUiState(
              phase = DictationPhase.ERROR,
              statusMessage = err.message ?: "Microphone error",
            )
        }
      },
    )
  }

  fun toggleMute() {
    val mic = recorder ?: return
    val nextMute = !mic.isMuted
    mic.isMuted = nextMute
    _state.value =
      _state.value.copy(
        phase = if (nextMute) DictationPhase.MUTED else DictationPhase.LISTENING,
        audioLevel = if (nextMute) 0f else _state.value.audioLevel,
        statusMessage =
          if (nextMute) "Muted"
          else if (activeSettings.diarizeSpeakers) {
            "Listening (${activeSettings.provider.shortLabel} · Diarize)..."
          } else {
            "Listening (${activeSettings.provider.shortLabel})..."
          },
      )
  }

  fun finishAndDeliver() {
    if (!stopping.compareAndSet(false, true)) return
    val mic = recorder ?: run {
      stopping.set(false)
      return
    }
    val session = liveHandle
    val deliver = onDeliverCallback
    val settings = activeSettings
    val holdForReview = reviewBeforeDeliver

    _state.value =
      _state.value.copy(
        phase = DictationPhase.FINALIZING,
        audioLevel = 0f,
        statusMessage = if (settings.diarizeSpeakers) "Diarizing speakers..." else "Finalizing...",
      )

    scope.launch {
      try {
        val rawSamples = withContext(Dispatchers.IO) { mic.stopAndCollectRaw() }
        val durationMs = (rawSamples.size * 1000L) / 16000L
        val activeRms = AudioDsp.computeActiveRms(rawSamples, 1600)
        val hasLiveText = session?.hasTranscript == true

        if (durationMs < 250L || (activeRms < 0.0005 && !hasLiveText)) {
          session?.cancel()
          onDeliverCallback = null
          _state.value =
            DictationUiState(
              phase = DictationPhase.IDLE,
              statusMessage = if (durationMs < 250L) "Tap mic and speak" else "No speech detected",
            )
          return@launch
        }

        val rawText =
          if (settings.diarizeSpeakers) {
            session?.cancel()
            diarizationClient.transcribeAndDiarizeDictationPcm(rawSamples, settings, 16000)
          } else {
            try {
              when (settings.provider) {
                DictationProvider.GEMINI -> {
                  var liveOut = ""
                  var usedLive = false
                  if (session != null) {
                    try {
                      liveOut = session.finish(10_000L)
                      usedLive = true
                    } catch (_: GeminiLiveException) {
                      if (!settings.batchFallbackEnabled) {
                        throw GeminiLiveException("Live transcription failed")
                      }
                    }
                  }
                  if (usedLive) liveOut else liveClient.transcribeBatch(rawSamples, settings, 16000)
                }
                DictationProvider.GROQ, DictationProvider.OPENAI -> {
                  whisperClient.transcribe(rawSamples, settings, 16000)
                }
              }
            } catch (primaryErr: Throwable) {
              val backupProvider =
                if (settings.autoProviderFailover) {
                  settings.configuredProviders().firstOrNull { it != settings.provider }
                } else {
                  null
                }
              if (backupProvider == null) {
                throw primaryErr
              }
              _state.value =
                _state.value.copy(
                  statusMessage = "${settings.provider.shortLabel} busy — failing over to ${backupProvider.shortLabel}...",
                )
              val backupSettings = settings.copy(provider = backupProvider)
              when (backupProvider) {
                DictationProvider.GEMINI -> liveClient.transcribeBatch(rawSamples, backupSettings, 16000)
                DictationProvider.GROQ, DictationProvider.OPENAI -> whisperClient.transcribe(rawSamples, backupSettings, 16000)
              }
            }
          }

        val cleanBaseText =
          GeminiProtocol.cleanTranscript(
            rawText,
            autoCapitalize = settings.autoCapitalize,
            trailingSpace = false,
          )

        val afterSnippets =
          VoiceTriggerEngine.applyStaticSnippets(cleanBaseText, settings.voiceTriggers)
        val matchedAi =
          VoiceTriggerEngine.matchAiTrigger(afterSnippets, settings.voiceTriggers)

        var formattedText = afterSnippets
        var originalRaw: String? =
          if (afterSnippets != cleanBaseText && cleanBaseText.isNotBlank()) cleanBaseText else null

        if (matchedAi != null && matchedAi.payloadText.isNotBlank()) {
          _state.value =
            _state.value.copy(statusMessage = "Running trigger (${matchedAi.trigger.phrase})...")
          val aiResult =
            runCatching {
              toneFormatter.formatWithCustomInstruction(
                rawText = matchedAi.payloadText,
                instruction = matchedAi.trigger.content,
                settings = settings,
              )
            }.getOrNull()?.trim()
          if (!aiResult.isNullOrEmpty()) {
            originalRaw = cleanBaseText
            formattedText = aiResult
          }
        } else if (
          formattedText.isNotBlank() &&
          (settings.toneMode != ContextToneMode.CLEAN || settings.languagePreset == LanguagePreset.BANGLISH)
        ) {
          val label =
            if (settings.languagePreset == LanguagePreset.BANGLISH) "Banglish"
            else settings.toneMode.shortLabel
          _state.value =
            _state.value.copy(
              statusMessage =
                if (settings.languagePreset == LanguagePreset.BANGLISH) "Converting to Banglish..."
                else "Formatting ($label)...",
            )
          val formatted =
            runCatching {
              toneFormatter.formatText(formattedText, settings.toneMode, settings)
            }.getOrNull()?.trim()
          if (!formatted.isNullOrEmpty()) {
            originalRaw = cleanBaseText
            formattedText = formatted
          }
        }

        val finalText =
          if (formattedText.isNotBlank() && settings.trailingSpace && !formattedText.endsWith(" ")) {
            "$formattedText "
          } else {
            formattedText
          }

        if (finalText.isNotBlank()) {
          if (holdForReview) {
            pendingDurationMs = durationMs
            pendingOriginalRawText = originalRaw
            vibrateTick(settings)
            val words = RetentionPruner.countWords(finalText)
            _state.value =
              DictationUiState(
                phase = DictationPhase.REVIEW,
                liveCaption = finalText,
                reviewText = finalText,
                statusMessage = "$words words • Scroll to review, tap ✓ to insert",
              )
          } else {
            val allowSave = !skipHistory && shouldSaveHistoryCheck()
            if (allowSave) {
              withContext(Dispatchers.IO) {
                historyRepository.recordDictation(
                  text = finalText,
                  durationMs = durationMs,
                  mode = settings.transcriptionMode,
                  policy = settings.retentionPolicy,
                  toneMode = settings.toneMode,
                  originalRawText = originalRaw,
                )
              }
            }
            vibrateTick(settings)
            deliver?.invoke(finalText)
            onDeliverCallback = null
            _state.value = DictationUiState(phase = DictationPhase.IDLE)
          }
        } else {
          onDeliverCallback = null
          _state.value =
            DictationUiState(
              phase = DictationPhase.IDLE,
              statusMessage = "No speech transcribed",
            )
        }
      } catch (t: Throwable) {
        session?.cancel()
        onDeliverCallback = null
        _state.value =
          DictationUiState(
            phase = DictationPhase.ERROR,
            statusMessage = SecurityGuards.sanitizeErrorMessage(t.message, "Transcription failed"),
          )
      } finally {
        recorder = null
        liveHandle = null
        stopping.set(false)
      }
    }
  }

  fun commitReview() {
    val st = _state.value
    if (st.phase != DictationPhase.REVIEW) return
    val finalText = st.reviewText
    val deliver = onDeliverCallback
    val durationMs = pendingDurationMs
    val originalRaw = pendingOriginalRawText
    val settings = activeSettings
    val allowSave = !skipHistory && shouldSaveHistoryCheck()

    onDeliverCallback = null
    pendingOriginalRawText = null
    _state.value = DictationUiState(phase = DictationPhase.IDLE)

    if (finalText.isNotBlank()) {
      if (allowSave) {
        scope.launch(Dispatchers.IO) {
          historyRepository.recordDictation(
            text = finalText,
            durationMs = durationMs,
            mode = settings.transcriptionMode,
            policy = settings.retentionPolicy,
            toneMode = settings.toneMode,
            originalRawText = originalRaw,
          )
        }
      }
      vibrateTick(settings)
      deliver?.invoke(finalText)
    }
  }

  fun discardReview() {
    onDeliverCallback = null
    _state.value = DictationUiState(phase = DictationPhase.IDLE)
  }

  fun cancel() {
    stopping.set(true)
    val session = liveHandle
    val mic = recorder
    liveHandle = null
    recorder = null
    onDeliverCallback = null
    session?.cancel()
    scope.launch(Dispatchers.IO) { mic?.stopAndCollectRaw() }
    _state.value = DictationUiState(phase = DictationPhase.IDLE)
    stopping.set(false)
  }

  fun clearError() {
    if (_state.value.phase == DictationPhase.ERROR || _state.value.statusMessage.isNotEmpty()) {
      _state.value = DictationUiState(phase = DictationPhase.IDLE)
    }
  }

  private fun vibrateTick(settings: DictationSettings) {
    if (!settings.hapticFeedback) return
    runCatching {
      val vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
          vm?.defaultVibrator
        } else {
          @Suppress("DEPRECATION")
          context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
      vibrator?.vibrate(VibrationEffect.createOneShot(22, VibrationEffect.DEFAULT_AMPLITUDE))
    }
  }
}
