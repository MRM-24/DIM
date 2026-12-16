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

enum class AppThemeMode(val label: String, val shortLabel: String, val description: String) {
  AMOLED_DARK("AMOLED Dark", "AMOLED", "True pitch-black OLED surfaces with warm gold"),
  LIGHT("Light", "Light", "Crisp white canvas with refined golden accents"),
  CLASSIC_GLASS("Classic Glass", "Classic", "Original obsidian & golden-egg glassmorphism"),
}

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
  BANGLISH("Banglish (Romanized Bangla)", listOf("bn-BD", "en-US"), null),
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

enum class MicInputSource(
  val label: String,
  val description: String,
) {
  AUTO("Auto (Prefer Bluetooth when connected)", "Uses connected Bluetooth neckband/headset mic, otherwise phone mic"),
  PHONE_MIC("Phone Microphone Only", "Always uses your phone's built-in mic even while Bluetooth is connected"),
  BLUETOOTH_MIC("Bluetooth Headset / Neckband", "Routes recording to your connected Bluetooth mic (falls back to phone if disconnected)"),
}

enum class CommuteVoiceType(
  val label: String,
  val description: String,
) {
  DEFAULT("System Default", "Uses your device's default English voice"),
  FEMALE("Female Voice", "Selects a clear female English voice"),
  MALE("Male Voice", "Selects a clear male English voice"),
}

enum class CommuteBriefDepth(
  val label: String,
  val description: String,
) {
  HEADLINES_ONLY("Headlines Only", "FX, bazaar highlights & top headlines"),
  FULL_STORIES("Full News Summaries", "Headlines plus full article summaries"),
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
  val banglishOverrides: Map<String, String> = emptyMap(),
  val voiceTriggers: List<VoiceTrigger> = emptyList(),
  val frictionEnabled: Boolean = false,
  val frictionTargetApps: Set<String> = emptySet(),
  val frictionAppDailyLimitsMinutes: Map<String, Int> = emptyMap(),
  val frictionWaitSeconds: Int = 5,
  val frictionCooldownMinutes: Int = 5,
  val frictionPrompts: List<String> = MindfulFrictionDefaults.DEFAULT_PROMPTS,
  val frictionLastRefreshedMs: Long = 0L,
  val focusScheduleEnabled: Boolean = false,
  val focusScheduleStartHour: Int = 22,
  val focusScheduleEndHour: Int = 7,
  val focusScheduleExtraWaitSeconds: Int = 10,
  val clipboardPrivacyGuard: Boolean = true,
  val autoProviderFailover: Boolean = true,
  val commuteVoiceType: CommuteVoiceType = CommuteVoiceType.DEFAULT,
  val commuteBriefDepth: CommuteBriefDepth = CommuteBriefDepth.HEADLINES_ONLY,
  val micInputSource: MicInputSource = MicInputSource.AUTO,
  val handsFreeOfflineSpeech: Boolean = false,
  val commuteSpeechRate: Float = 1.0f,
  val themeMode: AppThemeMode = AppThemeMode.AMOLED_DARK,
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

    internal fun sanitizeBanglishOverrides(raw: Map<String, String>): Map<String, String> =
      raw
        .entries
        .mapNotNull { (k, v) ->
          val cleanK = k.trim().lowercase()
          val cleanV = v.trim()
          if (cleanK.isEmpty() || cleanV.isEmpty() || cleanK.length > 64 || cleanV.length > 64) null
          else cleanK to cleanV
        }
        .take(500)
        .toMap()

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


object FocusScheduleHelper {
  fun isWithinWindow(hour24: Int, startHour: Int, endHour: Int): Boolean {
    val h = ((hour24 % 24) + 24) % 24
    val s = ((startHour % 24) + 24) % 24
    val e = ((endHour % 24) + 24) % 24
    if (s == e) return true
    return if (s < e) {
      h in s until e
    } else {
      h >= s || h < e
    }
  }

  fun effectiveWaitSeconds(settings: DictationSettings, hour24: Int): Int {
    val base = settings.frictionWaitSeconds.coerceIn(1, 60)
    if (!settings.focusScheduleEnabled) return base
    return if (isWithinWindow(hour24, settings.focusScheduleStartHour, settings.focusScheduleEndHour)) {
      (base + settings.focusScheduleExtraWaitSeconds.coerceIn(0, 45)).coerceAtMost(60)
    } else {
      base
    }
  }

  fun formatHour(hour24: Int): String {
    val h = ((hour24 % 24) + 24) % 24
    val ampm = if (h < 12) "AM" else "PM"
    val h12 = when {
      h == 0 -> 12
      h > 12 -> h - 12
      else -> h
    }
    return "$h12 $ampm"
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
    val banglishOverrides = decodeBanglishOverrides()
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
      banglishOverrides = banglishOverrides,
      voiceTriggers = triggers.take(200),
      frictionEnabled = prefs.getBoolean(KEY_FRICTION_ENABLED, false),
      frictionTargetApps = frictionApps,
      frictionAppDailyLimitsMinutes = frictionDailyLimits,
      frictionWaitSeconds = prefs.getInt(KEY_FRICTION_WAIT_SEC, 5).coerceIn(1, 60),
      frictionCooldownMinutes = prefs.getInt(KEY_FRICTION_COOLDOWN_MIN, 5).coerceIn(1, 120),
      frictionPrompts = frictionPrompts.take(200),
      frictionLastRefreshedMs = prefs.getLong(KEY_FRICTION_LAST_REFRESHED, 0L),
      focusScheduleEnabled = prefs.getBoolean(KEY_FOCUS_SCHED_ENABLED, false),
      focusScheduleStartHour = prefs.getInt(KEY_FOCUS_SCHED_START, 22).coerceIn(0, 23),
      focusScheduleEndHour = prefs.getInt(KEY_FOCUS_SCHED_END, 7).coerceIn(0, 23),
      focusScheduleExtraWaitSeconds = prefs.getInt(KEY_FOCUS_SCHED_EXTRA_SEC, 10).coerceIn(0, 45),
      clipboardPrivacyGuard = prefs.getBoolean(KEY_CLIPBOARD_PRIVACY_GUARD, true),
      autoProviderFailover = prefs.getBoolean(KEY_AUTO_PROVIDER_FAILOVER, true),
      commuteVoiceType =
        enumByName(prefs.getString(KEY_COMMUTE_VOICE_TYPE, null), CommuteVoiceType.DEFAULT),
      commuteBriefDepth =
        enumByName(prefs.getString(KEY_COMMUTE_DEPTH, null), CommuteBriefDepth.HEADLINES_ONLY),
      micInputSource = enumByName(prefs.getString(KEY_MIC_INPUT_SOURCE, null), MicInputSource.AUTO),
      handsFreeOfflineSpeech = prefs.getBoolean(KEY_HANDS_FREE_OFFLINE, false),
      commuteSpeechRate = prefs.getFloat(KEY_COMMUTE_RATE, 1.0f).coerceIn(0.75f, 1.5f),
      themeMode = enumByName(prefs.getString(KEY_THEME_MODE, null), AppThemeMode.AMOLED_DARK),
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

  private fun decodeBanglishOverrides(): Map<String, String> {
    val raw = prefs.getString(KEY_BANGLISH_OVERRIDES, null) ?: return emptyMap()
    return runCatching {
      DictationSettings.sanitizeBanglishOverrides(json.decodeFromString<Map<String, String>>(raw))
    }.getOrDefault(emptyMap())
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
    val sanitizedBanglish = DictationSettings.sanitizeBanglishOverrides(next.banglishOverrides)
    if (sanitizedBanglish != next.banglishOverrides) {
      next = next.copy(banglishOverrides = sanitizedBanglish)
    }
    val banglishOverridesChanged = prev.banglishOverrides != next.banglishOverrides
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
        putBoolean(KEY_FOCUS_SCHED_ENABLED, next.focusScheduleEnabled)
        putInt(KEY_FOCUS_SCHED_START, next.focusScheduleStartHour.coerceIn(0, 23))
        putInt(KEY_FOCUS_SCHED_END, next.focusScheduleEndHour.coerceIn(0, 23))
        putInt(KEY_FOCUS_SCHED_EXTRA_SEC, next.focusScheduleExtraWaitSeconds.coerceIn(0, 45))
        putBoolean(KEY_CLIPBOARD_PRIVACY_GUARD, next.clipboardPrivacyGuard)
        putBoolean(KEY_AUTO_PROVIDER_FAILOVER, next.autoProviderFailover)
        putString(KEY_COMMUTE_VOICE_TYPE, next.commuteVoiceType.name)
        putString(KEY_COMMUTE_DEPTH, next.commuteBriefDepth.name)
        putString(KEY_MIC_INPUT_SOURCE, next.micInputSource.name)
        putBoolean(KEY_HANDS_FREE_OFFLINE, next.handsFreeOfflineSpeech)
        putFloat(KEY_COMMUTE_RATE, next.commuteSpeechRate.coerceIn(0.75f, 1.5f))
        putString(KEY_THEME_MODE, next.themeMode.name)
        putInt(KEY_TERMS_VERSION, next.acceptedTermsVersion)
        if (vocabChanged) {
          putString(KEY_CUSTOM_VOCAB, json.encodeToString(next.customVocabulary))
        }
        if (banglishOverridesChanged) {
          putString(KEY_BANGLISH_OVERRIDES, json.encodeToString(next.banglishOverrides))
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
    private const val KEY_BANGLISH_OVERRIDES = "banglish_overrides"
    private const val KEY_VOICE_TRIGGERS = "voice_triggers"
    private const val KEY_FRICTION_ENABLED = "friction_enabled"
    private const val KEY_FRICTION_TARGET_APPS = "friction_target_apps"
    private const val KEY_FRICTION_APP_DAILY_LIMITS = "friction_app_daily_limits"
    private const val KEY_FRICTION_WAIT_SEC = "friction_wait_seconds"
    private const val KEY_FRICTION_COOLDOWN_MIN = "friction_cooldown_minutes"
    private const val KEY_FRICTION_PROMPTS = "friction_prompts"
    private const val KEY_FRICTION_LAST_REFRESHED = "friction_last_refreshed_ms"
    private const val KEY_FOCUS_SCHED_ENABLED = "focus_schedule_enabled"
    private const val KEY_FOCUS_SCHED_START = "focus_schedule_start_hour"
    private const val KEY_FOCUS_SCHED_END = "focus_schedule_end_hour"
    private const val KEY_FOCUS_SCHED_EXTRA_SEC = "focus_schedule_extra_wait_sec"
    private const val KEY_CLIPBOARD_PRIVACY_GUARD = "clipboard_privacy_guard"
    private const val KEY_AUTO_PROVIDER_FAILOVER = "auto_provider_failover"
    private const val KEY_COMMUTE_VOICE_TYPE = "commute_voice_type"
    private const val KEY_COMMUTE_DEPTH = "commute_brief_depth"
    private const val KEY_MIC_INPUT_SOURCE = "mic_input_source"
    private const val KEY_HANDS_FREE_OFFLINE = "hands_free_offline_speech"
    private const val KEY_COMMUTE_RATE = "commute_speech_rate"
    private const val KEY_THEME_MODE = "app_theme_mode"
    private const val KEY_TERMS_VERSION = "accepted_terms_version"
  }
}
