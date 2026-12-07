package com.dim.android.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.dim.android.security.KeystoreCrypto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class DictationProvider(val label: String, val shortLabel: String) {
  GEMINI("Gemini (Live + Batch)", "Gemini"),
  GROQ("Groq (Whisper Large v3)", "Groq"),
  OPENAI("OpenAI (gpt-4o-transcribe)", "OpenAI"),
}

enum class GroqWhisperModel(val label: String, val modelId: String) {
  TURBO("Whisper Large v3 Turbo (Fastest)", "whisper-large-v3-turbo"),
  LARGE_V3("Whisper Large v3 (Highest Accuracy)", "whisper-large-v3"),
}

enum class TranscriptionMode(val label: String, val apiValue: String) {
  SMART("Smart (Clean & Format)", "SMART"),
  VERBATIM("Verbatim (Word-for-Word)", "VERBATIM"),
}

enum class LanguagePreset(
  val label: String,
  val codes: List<String>,
  val whisperIsoCode: String?,
) {
  AUTO("Auto-Detect (85+)", emptyList(), null),
  ENGLISH_BANGLA("English + Bangla", listOf("en-US", "bn-BD"), null),
  BANGLA_ONLY("Bangla (bn-BD)", listOf("bn-BD"), "bn"),
  ENGLISH_ONLY("English (en-US)", listOf("en-US"), "en"),
}

enum class RetentionPolicy(val label: String, val millis: Long?) {
  FOREVER("Keep Forever", null),
  SEVEN_DAYS("Delete After 7 Days", 7L * 24L * 60L * 60L * 1000L),
  TWENTY_FOUR_HOURS("Delete After 24 Hours", 24L * 60L * 60L * 1000L),
  DONT_SAVE("Don't Save History (Off)", 0L),
}

enum class OverlayTriggerMode(val label: String) {
  ON_TEXT_BOX_FOCUS("Show When Text Box Is Focused"),
  ALWAYS_VISIBLE("Always Show Floating Bubble"),
}

enum class AppFilterMode(val label: String) {
  ALL_EXCEPT_EXCLUDED("All Apps Except Excluded (Recommended)"),
  ONLY_SELECTED("Only Selected Apps"),
}

enum class SilenceAutoStop(val label: String, val millis: Long) {
  OFF("Manual Stop Only", 0L),
  TWO_SEC("Auto-Stop After 2s Silence", 2_000L),
  THREE_SEC("Auto-Stop After 3s Silence", 3_000L),
  FIVE_SEC("Auto-Stop After 5s Silence", 5_000L),
}

enum class ContextToneMode(
  val label: String,
  val shortLabel: String,
  val description: String,
) {
  CLEAN("Clean", "Clean", "Standard grammar and filler cleanup"),
  FORMAL_EMAIL(
    "Formal Email",
    "Email",
    "Polished email with greeting, clear paragraphs, and sign-off",
  ),
  BULLET_SUMMARY(
    "Bullet Summary",
    "Bullets",
    "Extracts key points into concise, scannable bullet points",
  ),
  CASUAL_CHAT("Casual Chat", "Casual", "Natural, conversational phrasing for messages"),
  ACADEMIC("Academic", "Academic", "Structured, formal academic tone"),
}

data class DictationSettings(
  val provider: DictationProvider = DictationProvider.GEMINI,
  val apiKey: String = "",
  val groqApiKey: String = "",
  val openaiApiKey: String = "",
  val liveModel: String = "gemini-3.5-transcribe-live",
  val batchFallbackModel: String = "gemini-3.5-transcribe",
  val groqModel: GroqWhisperModel = GroqWhisperModel.TURBO,
  val groqAiCleanup: Boolean = true,
  val liveStreaming: Boolean = true,
  val batchFallbackEnabled: Boolean = true,
  val transcriptionMode: TranscriptionMode = TranscriptionMode.SMART,
  val toneMode: ContextToneMode = ContextToneMode.CLEAN,
  val diarizeSpeakers: Boolean = false,
  val languagePreset: LanguagePreset = LanguagePreset.AUTO,
  val autoCapitalize: Boolean = true,
  val trailingSpace: Boolean = true,
  val micBoost: Boolean = true,
  val targetRms: Float = 0.15f,
  val maxGain: Float = 20.0f,
  val overlayTriggerMode: OverlayTriggerMode = OverlayTriggerMode.ON_TEXT_BOX_FOCUS,
  val floatingMicEnabled: Boolean = true,
  val floatingMicSizeDp: Int = 50,
  val floatingMicOpacity: Float = 0.92f,
  val appFilterMode: AppFilterMode = AppFilterMode.ALL_EXCEPT_EXCLUDED,
  val excludedApps: Set<String> = emptySet(),
  val allowedApps: Set<String> = emptySet(),
  val silenceAutoStop: SilenceAutoStop = SilenceAutoStop.OFF,
  val keyboardReviewBeforeInsert: Boolean = true,
  val hapticFeedback: Boolean = true,
  val retentionPolicy: RetentionPolicy = RetentionPolicy.SEVEN_DAYS,
  val customVocabulary: List<String> = emptyList(),
  val voiceTriggers: List<VoiceTrigger> = emptyList(),
  val frictionEnabled: Boolean = false,
  val frictionTargetApps: Set<String> = emptySet(),
  val frictionAppDailyLimitsMinutes: Map<String, Int> = emptyMap(),
  val frictionWaitSeconds: Int = 5,
  val frictionCooldownMinutes: Int = 5,
  val frictionPrompts: List<String> = MindfulFrictionDefaults.DEFAULT_PROMPTS,
  val frictionLastRefreshedMs: Long = 0L,
  val acceptedTermsVersion: Int = 0,
) {
  fun keyFor(target: DictationProvider = provider): String =
    when (target) {
      DictationProvider.GEMINI -> apiKey
      DictationProvider.GROQ -> groqApiKey
      DictationProvider.OPENAI -> openaiApiKey
    }

  fun activeApiKey(): String = keyFor(provider)

  fun configuredProviders(): List<DictationProvider> =
    DictationProvider.entries.filter { keyFor(it).isNotBlank() }

  fun isOverlayAllowedForPackage(pkg: String?): Boolean {
    return when (appFilterMode) {
      AppFilterMode.ALL_EXCEPT_EXCLUDED -> pkg.isNullOrBlank() || !excludedApps.contains(pkg)
      AppFilterMode.ONLY_SELECTED -> !pkg.isNullOrBlank() && allowedApps.contains(pkg)
    }
  }

  companion object {
    const val CURRENT_TERMS_VERSION = 4

    internal fun sanitizeDailyLimits(raw: Map<String, Int>): Map<String, Int> =
      raw
        .mapNotNull { (pkg, mins) ->
          val cleanPkg = pkg.trim()
          val clamped = mins.coerceIn(0, 720)
          if (cleanPkg.isEmpty() || clamped <= 0) null else cleanPkg to clamped
        }
        .toMap()
  }
}

class SettingsStore(context: Context) {
  private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences("dictation_settings", Context.MODE_PRIVATE)
  private val json = Json { ignoreUnknownKeys = true }

  private val _settings = MutableStateFlow(load())
  val settings: StateFlow<DictationSettings> = _settings.asStateFlow()

  private fun load(): DictationSettings {
    val geminiKey = KeystoreCrypto.decrypt(prefs.getString(KEY_API_ENCRYPTED, "") ?: "")
    val groqKey = KeystoreCrypto.decrypt(prefs.getString(KEY_GROQ_ENCRYPTED, "") ?: "")
    val openaiKey = KeystoreCrypto.decrypt(prefs.getString(KEY_OPENAI_ENCRYPTED, "") ?: "")
    val vocab = decodeStringList(KEY_CUSTOM_VOCAB)
    val excluded = decodeStringList(KEY_EXCLUDED_APPS).toSet()
    val allowed = decodeStringList(KEY_ALLOWED_APPS).toSet()
    val triggers = decodeVoiceTriggers()
    val frictionApps = decodeStringList(KEY_FRICTION_TARGET_APPS).toSet()
    val frictionDailyLimits = decodeDailyLimitsMap()
    val frictionPrompts =
      if (prefs.contains(KEY_FRICTION_PROMPTS)) {
        decodeStringList(KEY_FRICTION_PROMPTS)
          .map { it.trim() }
          .filter { it.isNotEmpty() }
          .ifEmpty { MindfulFrictionDefaults.DEFAULT_PROMPTS }
      } else {
        MindfulFrictionDefaults.DEFAULT_PROMPTS
      }

    return DictationSettings(
      provider = enumByName(prefs.getString(KEY_PROVIDER, null), DictationProvider.GEMINI),
      apiKey = geminiKey,
      groqApiKey = groqKey,
      openaiApiKey = openaiKey,
      groqModel = enumByName(prefs.getString(KEY_GROQ_MODEL, null), GroqWhisperModel.TURBO),
      groqAiCleanup = prefs.getBoolean(KEY_GROQ_CLEANUP, true),
      liveStreaming = prefs.getBoolean(KEY_LIVE_STREAMING, true),
      batchFallbackEnabled = prefs.getBoolean(KEY_BATCH_FALLBACK, true),
      transcriptionMode =
        enumByName(prefs.getString(KEY_MODE, null), TranscriptionMode.SMART),
      toneMode =
        enumByName(prefs.getString(KEY_TONE_MODE, null), ContextToneMode.CLEAN),
      diarizeSpeakers = prefs.getBoolean(KEY_DIARIZE_SPEAKERS, false),
      languagePreset =
        enumByName(prefs.getString(KEY_LANG_PRESET, null), LanguagePreset.AUTO),
      autoCapitalize = prefs.getBoolean(KEY_AUTO_CAP, true),
      trailingSpace = prefs.getBoolean(KEY_TRAILING_SPACE, true),
      micBoost = prefs.getBoolean(KEY_MIC_BOOST, true),
      overlayTriggerMode =
        enumByName(prefs.getString(KEY_OVERLAY_TRIGGER, null), OverlayTriggerMode.ON_TEXT_BOX_FOCUS),
      floatingMicEnabled = prefs.getBoolean(KEY_FLOATING_ENABLED, true),
      floatingMicSizeDp = prefs.getInt(KEY_FLOATING_SIZE_DP, 50).coerceIn(38, 72),
      floatingMicOpacity = prefs.getFloat(KEY_FLOATING_OPACITY, 0.92f).coerceIn(0.3f, 1.0f),
      appFilterMode =
        enumByName(prefs.getString(KEY_APP_FILTER_MODE, null), AppFilterMode.ALL_EXCEPT_EXCLUDED),
      excludedApps = excluded,
      allowedApps = allowed,
      silenceAutoStop =
        enumByName(prefs.getString(KEY_SILENCE_STOP, null), SilenceAutoStop.OFF),
      keyboardReviewBeforeInsert = prefs.getBoolean(KEY_KEYBOARD_REVIEW, true),
      hapticFeedback = prefs.getBoolean(KEY_HAPTIC, true),
      retentionPolicy =
        enumByName(prefs.getString(KEY_RETENTION, null), RetentionPolicy.SEVEN_DAYS),
      customVocabulary = vocab.take(1000),
      voiceTriggers = triggers.take(200),
      frictionEnabled = prefs.getBoolean(KEY_FRICTION_ENABLED, false),
      frictionTargetApps = frictionApps,
      frictionAppDailyLimitsMinutes = frictionDailyLimits,
      frictionWaitSeconds = prefs.getInt(KEY_FRICTION_WAIT_SEC, 5).coerceIn(1, 60),
      frictionCooldownMinutes = prefs.getInt(KEY_FRICTION_COOLDOWN_MIN, 5).coerceIn(1, 120),
      frictionPrompts = frictionPrompts.take(200),
      frictionLastRefreshedMs = prefs.getLong(KEY_FRICTION_LAST_REFRESHED, 0L),
      acceptedTermsVersion = prefs.getInt(KEY_TERMS_VERSION, 0),
    )
  }

  private fun decodeStringList(key: String): List<String> {
    val raw = prefs.getString(key, "[]") ?: "[]"
    return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
  }

  private fun decodeVoiceTriggers(): List<VoiceTrigger> {
    val raw = prefs.getString(KEY_VOICE_TRIGGERS, "[]") ?: "[]"
    return runCatching { json.decodeFromString<List<VoiceTrigger>>(raw) }.getOrDefault(emptyList())
  }

  private fun decodeDailyLimitsMap(): Map<String, Int> {
    val raw = prefs.getString(KEY_FRICTION_APP_DAILY_LIMITS, null) ?: return emptyMap()
    return runCatching {
      DictationSettings.sanitizeDailyLimits(json.decodeFromString<Map<String, Int>>(raw))
    }.getOrDefault(emptyMap())
  }

  fun updateApiKey(rawKey: String, provider: DictationProvider = DictationProvider.GEMINI) {
    val trimmed = rawKey.trim()
    val prefKey =
      when (provider) {
        DictationProvider.GEMINI -> KEY_API_ENCRYPTED
        DictationProvider.GROQ -> KEY_GROQ_ENCRYPTED
        DictationProvider.OPENAI -> KEY_OPENAI_ENCRYPTED
      }
    _settings.value =
      when (provider) {
        DictationProvider.GEMINI -> _settings.value.copy(apiKey = trimmed)
        DictationProvider.GROQ -> _settings.value.copy(groqApiKey = trimmed)
        DictationProvider.OPENAI -> _settings.value.copy(openaiApiKey = trimmed)
      }
    ioScope.launch {
      val encrypted = KeystoreCrypto.encrypt(trimmed)
      prefs.edit { putString(prefKey, encrypted) }
    }
  }

  fun update(transform: (DictationSettings) -> DictationSettings) {
    val prev = _settings.value
    val nextRaw = transform(prev)
    val vocabChanged = prev.customVocabulary != nextRaw.customVocabulary
    val excludedChanged = prev.excludedApps != nextRaw.excludedApps
    val allowedChanged = prev.allowedApps != nextRaw.allowedApps
    val triggersChanged = prev.voiceTriggers != nextRaw.voiceTriggers
    val frictionAppsChanged = prev.frictionTargetApps != nextRaw.frictionTargetApps
    val frictionPromptsChanged = prev.frictionPrompts != nextRaw.frictionPrompts

    var next =
      if (vocabChanged) {
        nextRaw.copy(
          customVocabulary =
            nextRaw.customVocabulary
              .map { w -> w.trim() }
              .filter { w -> w.isNotEmpty() }
              .distinct()
              .take(1000)
        )
      } else {
        nextRaw
      }

    if (triggersChanged) {
      next = next.copy(voiceTriggers = next.voiceTriggers.take(200))
    }
    if (frictionPromptsChanged) {
      val cleaned =
        next.frictionPrompts
          .map { it.trim() }
          .filter { it.isNotEmpty() }
          .distinct()
          .take(200)
          .ifEmpty { MindfulFrictionDefaults.DEFAULT_PROMPTS }
      next = next.copy(frictionPrompts = cleaned)
    }

    val sanitizedLimits = DictationSettings.sanitizeDailyLimits(next.frictionAppDailyLimitsMinutes)
    if (sanitizedLimits != next.frictionAppDailyLimitsMinutes) {
      next = next.copy(frictionAppDailyLimitsMinutes = sanitizedLimits)
    }
    val frictionDailyLimitsChanged =
      prev.frictionAppDailyLimitsMinutes != next.frictionAppDailyLimitsMinutes

    _settings.value = next

    ioScope.launch {
      prefs.edit {
        putString(KEY_PROVIDER, next.provider.name)
        putString(KEY_GROQ_MODEL, next.groqModel.name)
        putBoolean(KEY_GROQ_CLEANUP, next.groqAiCleanup)
        putBoolean(KEY_LIVE_STREAMING, next.liveStreaming)
        putBoolean(KEY_BATCH_FALLBACK, next.batchFallbackEnabled)
        putString(KEY_MODE, next.transcriptionMode.name)
        putString(KEY_TONE_MODE, next.toneMode.name)
        putBoolean(KEY_DIARIZE_SPEAKERS, next.diarizeSpeakers)
        putString(KEY_LANG_PRESET, next.languagePreset.name)
        putBoolean(KEY_AUTO_CAP, next.autoCapitalize)
        putBoolean(KEY_TRAILING_SPACE, next.trailingSpace)
        putBoolean(KEY_MIC_BOOST, next.micBoost)
        putString(KEY_OVERLAY_TRIGGER, next.overlayTriggerMode.name)
        putBoolean(KEY_FLOATING_ENABLED, next.floatingMicEnabled)
        putInt(KEY_FLOATING_SIZE_DP, next.floatingMicSizeDp.coerceIn(38, 72))
        putFloat(KEY_FLOATING_OPACITY, next.floatingMicOpacity.coerceIn(0.3f, 1.0f))
        putString(KEY_APP_FILTER_MODE, next.appFilterMode.name)
        putString(KEY_SILENCE_STOP, next.silenceAutoStop.name)
        putBoolean(KEY_KEYBOARD_REVIEW, next.keyboardReviewBeforeInsert)
        putBoolean(KEY_HAPTIC, next.hapticFeedback)
        putString(KEY_RETENTION, next.retentionPolicy.name)
        putBoolean(KEY_FRICTION_ENABLED, next.frictionEnabled)
        putInt(KEY_FRICTION_WAIT_SEC, next.frictionWaitSeconds.coerceIn(1, 60))
        putInt(KEY_FRICTION_COOLDOWN_MIN, next.frictionCooldownMinutes.coerceIn(1, 120))
        putLong(KEY_FRICTION_LAST_REFRESHED, next.frictionLastRefreshedMs)
        putInt(KEY_TERMS_VERSION, next.acceptedTermsVersion)
        if (vocabChanged) {
          putString(KEY_CUSTOM_VOCAB, json.encodeToString(next.customVocabulary))
        }
        if (excludedChanged) {
          putString(KEY_EXCLUDED_APPS, json.encodeToString(next.excludedApps.toList().sorted()))
        }
        if (allowedChanged) {
          putString(KEY_ALLOWED_APPS, json.encodeToString(next.allowedApps.toList().sorted()))
        }
        if (triggersChanged) {
          putString(KEY_VOICE_TRIGGERS, json.encodeToString(next.voiceTriggers))
        }
        if (frictionAppsChanged) {
          putString(
            KEY_FRICTION_TARGET_APPS,
            json.encodeToString(next.frictionTargetApps.toList().sorted()),
          )
        }
        if (frictionDailyLimitsChanged) {
          putString(
            KEY_FRICTION_APP_DAILY_LIMITS,
            json.encodeToString(next.frictionAppDailyLimitsMinutes),
          )
        }
        if (frictionPromptsChanged) {
          putString(KEY_FRICTION_PROMPTS, json.encodeToString(next.frictionPrompts))
        }
      }
    }
  }

  private inline fun <reified T : Enum<T>> enumByName(name: String?, fallback: T): T {
    if (name.isNullOrBlank()) return fallback
    return runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)
  }

  companion object {
    private const val KEY_PROVIDER = "provider"
    private const val KEY_API_ENCRYPTED = "api_key_enc"
    private const val KEY_GROQ_ENCRYPTED = "groq_key_enc"
    private const val KEY_OPENAI_ENCRYPTED = "openai_key_enc"
    private const val KEY_GROQ_MODEL = "groq_model"
    private const val KEY_GROQ_CLEANUP = "groq_ai_cleanup"
    private const val KEY_LIVE_STREAMING = "live_streaming"
    private const val KEY_BATCH_FALLBACK = "batch_fallback"
    private const val KEY_MODE = "transcription_mode"
    private const val KEY_TONE_MODE = "context_tone_mode"
    private const val KEY_DIARIZE_SPEAKERS = "diarize_speakers"
    private const val KEY_LANG_PRESET = "language_preset"
    private const val KEY_AUTO_CAP = "auto_capitalize"
    private const val KEY_TRAILING_SPACE = "trailing_space"
    private const val KEY_MIC_BOOST = "mic_boost"
    private const val KEY_OVERLAY_TRIGGER = "overlay_trigger"
    private const val KEY_FLOATING_ENABLED = "floating_mic_enabled"
    private const val KEY_FLOATING_SIZE_DP = "floating_mic_size_dp"
    private const val KEY_FLOATING_OPACITY = "floating_mic_opacity"
    private const val KEY_APP_FILTER_MODE = "app_filter_mode"
    private const val KEY_EXCLUDED_APPS = "excluded_apps"
    private const val KEY_ALLOWED_APPS = "allowed_apps"
    private const val KEY_SILENCE_STOP = "silence_auto_stop"
    private const val KEY_KEYBOARD_REVIEW = "keyboard_review_before_insert"
    private const val KEY_HAPTIC = "haptic_feedback"
    private const val KEY_RETENTION = "retention_policy"
    private const val KEY_CUSTOM_VOCAB = "custom_vocabulary"
    private const val KEY_VOICE_TRIGGERS = "voice_triggers"
    private const val KEY_FRICTION_ENABLED = "friction_enabled"
    private const val KEY_FRICTION_TARGET_APPS = "friction_target_apps"
    private const val KEY_FRICTION_APP_DAILY_LIMITS = "friction_app_daily_limits"
    private const val KEY_FRICTION_WAIT_SEC = "friction_wait_seconds"
    private const val KEY_FRICTION_COOLDOWN_MIN = "friction_cooldown_minutes"
    private const val KEY_FRICTION_PROMPTS = "friction_prompts"
    private const val KEY_FRICTION_LAST_REFRESHED = "friction_last_refreshed_ms"
    private const val KEY_TERMS_VERSION = "accepted_terms_version"
  }
}
