package com.dim.android.ui.main

import android.Manifest
import android.app.Application
import android.net.Uri
import com.dim.android.backup.DimBackupManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dim.android.data.AppFilterMode
import com.dim.android.data.AppThemeMode
import com.dim.android.data.CommuteBriefDepth
import com.dim.android.data.CommuteVoiceType
import com.dim.android.data.MicInputSource
import com.dim.android.data.ContextToneMode
import com.dim.android.data.DailyAppUsageTracker
import com.dim.android.data.DictationEntry
import com.dim.android.data.DictationProvider
import com.dim.android.data.DictationSettings
import com.dim.android.data.FrictionCooldownManager
import com.dim.android.data.FrictionResetCycle
import com.dim.android.data.FrictionWellbeingState
import com.dim.android.data.GroqWhisperModel
import com.dim.android.data.InstalledAppItem
import com.dim.android.data.InstalledAppsLoader
import com.dim.android.data.LanguagePreset
import com.dim.android.data.MindfulFrictionDefaults
import com.dim.android.data.OverlayTriggerMode
import com.dim.android.data.RetentionPolicy
import com.dim.android.data.SilenceAutoStop
import com.dim.android.data.TranscriptionMode
import com.dim.android.data.VoiceTrigger
import com.dim.android.security.SecurityGuards
import com.dim.android.service.DictationCoordinator
import com.dim.android.service.DictationPhase
import com.dim.android.service.DictationUiState
import com.dim.android.service.ServiceBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PermissionSnapshot(
  val micGranted: Boolean = false,
  val overlayGranted: Boolean = false,
  val accessibilityEnabled: Boolean = false,
  val batteryUnrestricted: Boolean = false,
  val imeEnabled: Boolean = false,
)

class MainScreenViewModel(application: Application) : AndroidViewModel(application) {
  private val appCtx: Context
    get() = getApplication<Application>().applicationContext
  private val settingsStore = ServiceBridge.getSettingsStore(appCtx)
  private val historyRepo = ServiceBridge.getHistoryRepository(appCtx)
  private val testCoordinator = DictationCoordinator(appCtx, settingsStore, historyRepo)

  val settings: StateFlow<DictationSettings> = settingsStore.settings
  val history: StateFlow<List<DictationEntry>> = historyRepo.entries
  val accessibilityConnected: StateFlow<Boolean> = ServiceBridge.accessibilityConnected
  val overlayDiagnostics: StateFlow<List<String>> = ServiceBridge.diagnostics
  val testState: StateFlow<DictationUiState> = testCoordinator.state
  val frictionBlockedCount: StateFlow<Int> = FrictionCooldownManager.blockedCount
  val frictionProceededCount: StateFlow<Int> = FrictionCooldownManager.proceededCount
  val wellbeingState: StateFlow<FrictionWellbeingState> = FrictionCooldownManager.wellbeingState
  val dailyAppUsageMs: StateFlow<Map<String, Long>> = DailyAppUsageTracker.dailyUsageMs

  private val _usageAccessGranted = MutableStateFlow(false)
  val usageAccessGranted: StateFlow<Boolean> = _usageAccessGranted.asStateFlow()

  private val _permissions = MutableStateFlow(PermissionSnapshot())
  val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

  private val _testOutput = MutableStateFlow("")
  val testOutput: StateFlow<String> = _testOutput.asStateFlow()

  private val _installedApps = MutableStateFlow<List<InstalledAppItem>>(emptyList())
  val installedApps: StateFlow<List<InstalledAppItem>> = _installedApps.asStateFlow()

  private val _loadingApps = MutableStateFlow(false)
  val loadingApps: StateFlow<Boolean> = _loadingApps.asStateFlow()

  private val _reformattingId = MutableStateFlow<Long?>(null)
  val reformattingId: StateFlow<Long?> = _reformattingId.asStateFlow()

  private val _isRefreshingPrompts = MutableStateFlow(false)
  val isRefreshingPrompts: StateFlow<Boolean> = _isRefreshingPrompts.asStateFlow()

  private val _isDraftingTrigger = MutableStateFlow(false)
  val isDraftingTrigger: StateFlow<Boolean> = _isDraftingTrigger.asStateFlow()

  private val _isGeneratingMinutes = MutableStateFlow(false)
  val isGeneratingMinutes: StateFlow<Boolean> = _isGeneratingMinutes.asStateFlow()

  init {
    FrictionCooldownManager.init(appCtx)
    DailyAppUsageTracker.init(appCtx)
    refreshPermissions()
  }

  fun refreshPermissions() {
    FrictionCooldownManager.init(appCtx)
    DailyAppUsageTracker.init(appCtx)
    val mic =
      ContextCompat.checkSelfPermission(appCtx, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    val overlay = Settings.canDrawOverlays(appCtx)
    val a11y = ServiceBridge.isAccessibilityEnabledInSystem(appCtx)
    val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val batteryUnrestricted = pm?.isIgnoringBatteryOptimizations(appCtx.packageName) == true
    val ime = ServiceBridge.isImeEnabled(appCtx)
    val usageAccess = DailyAppUsageTracker.hasUsageAccessPermission(appCtx)
    _usageAccessGranted.value = usageAccess
    _permissions.value =
      PermissionSnapshot(
        micGranted = mic,
        overlayGranted = overlay,
        accessibilityEnabled = a11y,
        batteryUnrestricted = batteryUnrestricted,
        imeEnabled = ime,
      )
    ServiceBridge.syncOverlayServiceFromForeground(appCtx)
    refreshDailyUsageAsync()
  }

  private fun refreshDailyUsageAsync() {
    val targetApps = settingsStore.settings.value.frictionTargetApps
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        DailyAppUsageTracker.getEffectiveDailyUsageMs(appCtx, targetApps)
      }
    }
  }

  fun saveApiKey(rawKey: String, provider: DictationProvider = DictationProvider.GEMINI) {
    settingsStore.updateApiKey(rawKey, provider)
  }

  fun setThemeMode(mode: AppThemeMode) {
    settingsStore.update { it.copy(themeMode = mode) }
  }

  fun setProvider(provider: DictationProvider) {
    settingsStore.update { it.copy(provider = provider) }
  }

  fun setGroqModel(model: GroqWhisperModel) {
    settingsStore.update { it.copy(groqModel = model) }
  }

  fun setGroqAiCleanup(enabled: Boolean) {
    settingsStore.update { it.copy(groqAiCleanup = enabled) }
  }

  fun setLiveStreaming(enabled: Boolean) {
    settingsStore.update { it.copy(liveStreaming = enabled) }
  }

  fun setMicInputSource(source: MicInputSource) {
    settingsStore.update { it.copy(micInputSource = source) }
  }

  fun setHandsFreeOfflineSpeech(enabled: Boolean) {
    settingsStore.update { it.copy(handsFreeOfflineSpeech = enabled) }
  }

  fun setCommuteVoiceType(voiceType: CommuteVoiceType) {
    settingsStore.update { it.copy(commuteVoiceType = voiceType) }
  }

  fun setCommuteBriefDepth(depth: CommuteBriefDepth) {
    settingsStore.update { it.copy(commuteBriefDepth = depth) }
  }

  fun setCommuteSpeechRate(rate: Float) {
    settingsStore.update { it.copy(commuteSpeechRate = rate.coerceIn(0.75f, 1.5f)) }
  }

  fun setClipboardPrivacyGuard(enabled: Boolean) {
    settingsStore.update { it.copy(clipboardPrivacyGuard = enabled) }
  }

  fun setAutoProviderFailover(enabled: Boolean) {
    settingsStore.update { it.copy(autoProviderFailover = enabled) }
  }

  fun setFocusSchedule(
    enabled: Boolean,
    startHour: Int,
    endHour: Int,
    extraWaitSeconds: Int,
  ) {
    settingsStore.update {
      it.copy(
        focusScheduleEnabled = enabled,
        focusScheduleStartHour = startHour.coerceIn(0, 23),
        focusScheduleEndHour = endHour.coerceIn(0, 23),
        focusScheduleExtraWaitSeconds = extraWaitSeconds.coerceIn(0, 45),
      )
    }
  }

  fun setBatchFallback(enabled: Boolean) {
    settingsStore.update { it.copy(batchFallbackEnabled = enabled) }
  }

  fun setTranscriptionMode(mode: TranscriptionMode) {
    settingsStore.update { it.copy(transcriptionMode = mode) }
  }

  fun setToneMode(toneMode: ContextToneMode) {
    settingsStore.update { it.copy(toneMode = toneMode) }
  }

  fun setDiarizeSpeakers(enabled: Boolean) {
    settingsStore.update { it.copy(diarizeSpeakers = enabled) }
  }

  fun reformatHistoryEntry(
    entry: DictationEntry,
    targetTone: ContextToneMode,
    onFeedback: (String) -> Unit,
  ) {
    if (_reformattingId.value != null) return
    val sourceRaw = entry.originalText?.takeIf { it.isNotBlank() } ?: entry.text
    _reformattingId.value = entry.id
    viewModelScope.launch {
      try {
        val reformatted = testCoordinator.reformatText(sourceRaw, targetTone)
        if (reformatted.isBlank()) {
          onFeedback("Reformat returned empty output")
        } else {
          historyRepo.applyReformattedVariant(entry.id, reformatted, targetTone)
          onFeedback("Reformatted as ${targetTone.label}")
        }
      } catch (t: Throwable) {
        onFeedback(SecurityGuards.sanitizeErrorMessage(t.message, "Reformat failed"))
      } finally {
        _reformattingId.value = null
      }
    }
  }

  fun undoHistoryReformat(id: Long) {
    historyRepo.undoReformat(id)
  }

  fun setLanguagePreset(preset: LanguagePreset) {
    settingsStore.update { it.copy(languagePreset = preset) }
  }


  fun setAutoCapitalize(enabled: Boolean) {
    settingsStore.update { it.copy(autoCapitalize = enabled) }
  }

  fun setTrailingSpace(enabled: Boolean) {
    settingsStore.update { it.copy(trailingSpace = enabled) }
  }

  fun setMicBoost(enabled: Boolean) {
    settingsStore.update { it.copy(micBoost = enabled) }
  }

  fun setHapticFeedback(enabled: Boolean) {
    settingsStore.update { it.copy(hapticFeedback = enabled) }
  }

  fun setOverlayTriggerMode(mode: OverlayTriggerMode) {
    settingsStore.update { it.copy(overlayTriggerMode = mode) }
    ServiceBridge.syncOverlayServiceFromForeground(appCtx)
  }

  fun setFloatingMicEnabled(enabled: Boolean) {
    settingsStore.update { it.copy(floatingMicEnabled = enabled) }
    ServiceBridge.syncOverlayServiceFromForeground(appCtx)
  }

  fun setFloatingMicSizeDp(sizeDp: Int) {
    settingsStore.update { it.copy(floatingMicSizeDp = sizeDp.coerceIn(38, 72)) }
  }

  fun setFloatingMicOpacity(opacity: Float) {
    settingsStore.update { it.copy(floatingMicOpacity = opacity.coerceIn(0.3f, 1.0f)) }
  }

  fun setSilenceAutoStop(stop: SilenceAutoStop) {
    settingsStore.update { it.copy(silenceAutoStop = stop) }
  }

  fun setKeyboardReviewBeforeInsert(enabled: Boolean) {
    settingsStore.update { it.copy(keyboardReviewBeforeInsert = enabled) }
  }

  fun setRetentionPolicy(policy: RetentionPolicy) {
    settingsStore.update { it.copy(retentionPolicy = policy) }
    historyRepo.pruneExpired(policy)
  }

  fun loadInstalledApps(force: Boolean = false) {
    if (_loadingApps.value || (!force && _installedApps.value.isNotEmpty())) return
    _loadingApps.value = true
    viewModelScope.launch {
      try {
        _installedApps.value = InstalledAppsLoader.loadLaunchableApps(appCtx)
      } finally {
        _loadingApps.value = false
      }
    }
  }

  fun setAppFilterMode(mode: AppFilterMode) {
    settingsStore.update { it.copy(appFilterMode = mode) }
    ServiceBridge.syncOverlayServiceFromForeground(appCtx)
  }

  fun toggleAppInFilter(packageName: String) {
    settingsStore.update { st ->
      if (st.appFilterMode == AppFilterMode.ALL_EXCEPT_EXCLUDED) {
        val next =
          if (packageName in st.excludedApps) st.excludedApps - packageName
          else st.excludedApps + packageName
        st.copy(excludedApps = next)
      } else {
        val next =
          if (packageName in st.allowedApps) st.allowedApps - packageName
          else st.allowedApps + packageName
        st.copy(allowedApps = next)
      }
    }
    ServiceBridge.syncOverlayServiceFromForeground(appCtx)
  }

  fun excludeAllDetectedGames() {
    val gamePkgs = _installedApps.value.filter { it.isGame }.map { it.packageName }.toSet()
    if (gamePkgs.isEmpty()) return
    settingsStore.update { st ->
      st.copy(
        appFilterMode = AppFilterMode.ALL_EXCEPT_EXCLUDED,
        excludedApps = st.excludedApps + gamePkgs,
      )
    }
    ServiceBridge.syncOverlayServiceFromForeground(appCtx)
  }

  fun clearSelectedAppsForCurrentMode() {
    settingsStore.update { st ->
      if (st.appFilterMode == AppFilterMode.ALL_EXCEPT_EXCLUDED) {
        st.copy(excludedApps = emptySet())
      } else {
        st.copy(allowedApps = emptySet())
      }
    }
    ServiceBridge.syncOverlayServiceFromForeground(appCtx)
  }

  fun acceptTerms() {
    settingsStore.update {
      it.copy(acceptedTermsVersion = DictationSettings.CURRENT_TERMS_VERSION)
    }
  }

  fun upsertBanglishOverride(wrong: String, right: String) {
    val cleanWrong = wrong.trim().lowercase()
    val cleanRight = right.trim()
    if (cleanWrong.isEmpty() || cleanRight.isEmpty()) return
    settingsStore.update { cur ->
      val next = cur.banglishOverrides.toMutableMap()
      next[cleanWrong] = cleanRight
      cur.copy(banglishOverrides = next)
    }
  }

  fun removeBanglishOverride(wrong: String) {
    val cleanWrong = wrong.trim().lowercase()
    settingsStore.update { cur ->
      cur.copy(banglishOverrides = cur.banglishOverrides - cleanWrong)
    }
  }

  fun generateMeetingMinutes(
    transcriptText: String,
    title: String,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit,
  ) {
    if (_isGeneratingMinutes.value) return
    val clean = transcriptText.trim()
    if (clean.isEmpty()) {
      onError("Transcribe the recording first before generating meeting minutes.")
      return
    }
    _isGeneratingMinutes.value = true
    viewModelScope.launch {
      try {
        val minutes = testCoordinator.generateMeetingMinutes(clean, title)
        if (minutes.isBlank()) {
          onError("Could not generate meeting minutes.")
        } else {
          onSuccess(minutes)
        }
      } catch (t: Throwable) {
        onError(SecurityGuards.sanitizeErrorMessage(t.message, "Meeting minutes failed"))
      } finally {
        _isGeneratingMinutes.value = false
      }
    }
  }

  fun addVocabularyTerm(term: String) {
    val clean = term.trim()
    if (clean.isEmpty()) return
    settingsStore.update { st ->
      st.copy(customVocabulary = (listOf(clean) + st.customVocabulary).distinct().take(1000))
    }
  }

  fun removeVocabularyTerm(term: String) {
    settingsStore.update { st ->
      st.copy(customVocabulary = st.customVocabulary.filterNot { it == term })
    }
  }

  fun upsertVoiceTrigger(trigger: VoiceTrigger) {
    val cleanPhrase = trigger.phrase.trim()
    val cleanContent = trigger.content.trim()
    if (cleanPhrase.isEmpty() || cleanContent.isEmpty()) return
    val clean = trigger.copy(phrase = cleanPhrase, content = cleanContent)
    settingsStore.update { st ->
      val idx = st.voiceTriggers.indexOfFirst { it.id == clean.id }
      val next =
        if (idx >= 0) {
          st.voiceTriggers.toMutableList().apply { set(idx, clean) }
        } else {
          listOf(clean) + st.voiceTriggers
        }
      st.copy(voiceTriggers = next.take(200))
    }
  }

  fun toggleVoiceTriggerEnabled(id: String) {
    settingsStore.update { st ->
      st.copy(
        voiceTriggers =
          st.voiceTriggers.map { trig ->
            if (trig.id == id) trig.copy(enabled = !trig.enabled) else trig
          },
      )
    }
  }

  fun removeVoiceTrigger(id: String) {
    settingsStore.update { st ->
      st.copy(voiceTriggers = st.voiceTriggers.filterNot { it.id == id })
    }
  }

  fun draftTriggerInstructionWithAi(
    goalDescription: String,
    onResult: (String) -> Unit,
    onError: (String) -> Unit,
  ) {
    if (_isDraftingTrigger.value) return
    val cleanGoal = goalDescription.trim()
    if (cleanGoal.isEmpty()) {
      onError("Enter a short goal description first")
      return
    }
    _isDraftingTrigger.value = true
    viewModelScope.launch {
      try {
        val drafted = testCoordinator.draftTriggerInstruction(cleanGoal)
        if (drafted.isBlank()) {
          onError("AI returned an empty instruction")
        } else {
          onResult(drafted)
        }
      } catch (t: Throwable) {
        onError(SecurityGuards.sanitizeErrorMessage(t.message, "AI draft failed"))
      } finally {
        _isDraftingTrigger.value = false
      }
    }
  }

  fun setFrictionEnabled(enabled: Boolean) {
    settingsStore.update { it.copy(frictionEnabled = enabled) }
  }

  fun toggleFrictionApp(packageName: String) {
    if (packageName.isBlank() || packageName == appCtx.packageName) return
    settingsStore.update { st ->
      val next =
        if (packageName in st.frictionTargetApps) st.frictionTargetApps - packageName
        else st.frictionTargetApps + packageName
      st.copy(frictionTargetApps = next)
    }
    refreshDailyUsageAsync()
  }

  fun selectCommonDistractingApps(installedPackages: Set<String>) {
    val matched =
      installedPackages.filterTo(LinkedHashSet()) { pkg ->
        pkg in COMMON_DISTRACTING_PACKAGES ||
          COMMON_DISTRACTING_PREFIXES.any { prefix -> pkg.startsWith(prefix) }
      }
    if (matched.isEmpty()) return
    settingsStore.update { st ->
      st.copy(frictionTargetApps = st.frictionTargetApps + matched)
    }
    refreshDailyUsageAsync()
  }

  fun clearFrictionApps() {
    settingsStore.update { it.copy(frictionTargetApps = emptySet()) }
    refreshDailyUsageAsync()
  }

  fun setFrictionAppDailyLimit(packageName: String, minutes: Int) {
    val cleanPkg = packageName.trim()
    if (cleanPkg.isEmpty() || cleanPkg == appCtx.packageName) return
    val clamped = minutes.coerceIn(0, 720)
    settingsStore.update { st ->
      val nextLimits = st.frictionAppDailyLimitsMinutes.toMutableMap()
      if (clamped <= 0) {
        nextLimits.remove(cleanPkg)
      } else {
        nextLimits[cleanPkg] = clamped
      }
      st.copy(frictionAppDailyLimitsMinutes = nextLimits)
    }
    refreshDailyUsageAsync()
  }

  fun setBulkFrictionDailyLimit(packages: Set<String>, minutes: Int) {
    val validPkgs = packages.map { it.trim() }.filter { it.isNotEmpty() && it != appCtx.packageName }
    if (validPkgs.isEmpty()) return
    val clamped = minutes.coerceIn(0, 720)
    settingsStore.update { st ->
      val nextLimits = st.frictionAppDailyLimitsMinutes.toMutableMap()
      validPkgs.forEach { pkg ->
        if (clamped <= 0) {
          nextLimits.remove(pkg)
        } else {
          nextLimits[pkg] = clamped
        }
      }
      st.copy(frictionAppDailyLimitsMinutes = nextLimits)
    }
    refreshDailyUsageAsync()
  }

  fun setFrictionWaitSeconds(seconds: Int) {
    settingsStore.update { it.copy(frictionWaitSeconds = seconds.coerceIn(1, 60)) }
  }

  fun setFrictionCooldownMinutes(minutes: Int) {
    settingsStore.update { it.copy(frictionCooldownMinutes = minutes.coerceIn(1, 120)) }
  }

  fun addFrictionPrompt(prompt: String) {
    val clean = prompt.trim()
    if (clean.isEmpty()) return
    settingsStore.update { st ->
      st.copy(frictionPrompts = (listOf(clean) + st.frictionPrompts).distinct().take(200))
    }
  }

  fun removeFrictionPrompt(prompt: String) {
    settingsStore.update { st ->
      val remaining = st.frictionPrompts.filterNot { it == prompt }
      st.copy(
        frictionPrompts = remaining.ifEmpty { MindfulFrictionDefaults.DEFAULT_PROMPTS },
      )
    }
  }

  fun resetFrictionPrompts() {
    settingsStore.update {
      it.copy(
        frictionPrompts = MindfulFrictionDefaults.DEFAULT_PROMPTS,
        frictionLastRefreshedMs = 0L,
      )
    }
  }

  fun setFrictionResetCycle(cycle: FrictionResetCycle) {
    FrictionCooldownManager.setResetCycle(appCtx, cycle)
  }

  fun resetFrictionWellbeingStats() {
    FrictionCooldownManager.resetWellbeingStats(appCtx)
  }

  fun refreshFrictionPromptsAi(onFeedback: (String) -> Unit) {
    if (_isRefreshingPrompts.value) return
    _isRefreshingPrompts.value = true
    viewModelScope.launch {
      try {
        val fresh = testCoordinator.generateSarcasticPrompts(12)
        if (fresh.isEmpty()) {
          onFeedback("AI returned no prompts")
        } else {
          settingsStore.update { st ->
            st.copy(
              frictionPrompts = (fresh + st.frictionPrompts).distinct().take(60),
              frictionLastRefreshedMs = System.currentTimeMillis(),
            )
          }
          onFeedback("Added ${fresh.size} fresh sarcastic prompts")
        }
      } catch (t: Throwable) {
        onFeedback(SecurityGuards.sanitizeErrorMessage(t.message, "Prompt refresh failed"))
      } finally {
        _isRefreshingPrompts.value = false
      }
    }
  }

  fun deleteHistoryEntry(id: Long) {
    historyRepo.deleteEntry(id)
  }


  fun exportUserBackup(uri: Uri, onResult: (String) -> Unit) {
    viewModelScope.launch {
      val res = DimBackupManager.exportBackupToUri(getApplication(), uri, settingsStore)
      onResult(res.getOrElse { "Backup failed: ${it.message ?: "unknown error"}" })
    }
  }

  fun restoreUserBackup(uri: Uri, onResult: (String) -> Unit) {
    viewModelScope.launch {
      val res = DimBackupManager.restoreBackupFromUri(getApplication(), uri, settingsStore)
      onResult(res.getOrElse { "Restore failed: ${it.message ?: "invalid backup file"}" })
    }
  }

  fun clearAllHistory() {
    historyRepo.clearAll()
  }

  fun copyToClipboard(text: String) {
    val cb = appCtx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cb.setPrimaryClip(ClipData.newPlainText("dim", text))
  }

  fun toggleInAppTest() {
    val phase = testCoordinator.state.value.phase
    if (phase == DictationPhase.LISTENING || phase == DictationPhase.MUTED) {
      testCoordinator.finishAndDeliver()
    } else {
      testCoordinator.start { delivered ->
        _testOutput.value =
          if (_testOutput.value.isBlank()) delivered else "${_testOutput.value}$delivered"
      }
    }
  }

  fun toggleInAppTestMute() {
    testCoordinator.toggleMute()
  }

  fun cancelInAppTest() {
    testCoordinator.cancel()
  }

  fun clearTestOutput() {
    _testOutput.value = ""
  }

  override fun onCleared() {
    testCoordinator.cancel()
    super.onCleared()
  }

  companion object {
    private val COMMON_DISTRACTING_PACKAGES =
      setOf(
        "com.instagram.android",
        "com.instagram.barcelona",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.google.android.youtube",
        "com.twitter.android",
        "com.reddit.frontpage",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.snapchat.android",
        "tv.twitch.android.app",
        "com.pinterest",
        "com.netflix.mediaclient",
        "com.discord",
        "org.telegram.messenger",
      )

    private val COMMON_DISTRACTING_PREFIXES =
      listOf(
        "com.zhiliaoapp.",
        "com.ss.android.ugc.",
      )
  }
}
