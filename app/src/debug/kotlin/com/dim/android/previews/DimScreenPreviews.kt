package com.dim.android.previews

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dim.android.data.AppFrictionStats
import com.dim.android.data.ContextToneMode
import com.dim.android.data.DictationEntry
import com.dim.android.data.DictationProvider
import com.dim.android.data.DictationSettings
import com.dim.android.data.FrictionResetCycle
import com.dim.android.data.FrictionWellbeingState
import com.dim.android.data.TranscriptionMode
import com.dim.android.data.TriggerActionType
import com.dim.android.data.TriggerMatchMode
import com.dim.android.data.VoiceTrigger
import com.dim.android.firewall.model.ActiveNetworkType
import com.dim.android.firewall.model.AppFilter
import com.dim.android.firewall.model.InstalledApp
import com.dim.android.firewall.ui.AppRuleRowItem
import com.dim.android.firewall.ui.FirewallUiState
import com.dim.android.firewall.ui.GuardHubTab
import com.dim.android.firewall.ui.SEGMENT_APP_FRICTION
import com.dim.android.firewall.ui.SEGMENT_NET_FIREWALL
import com.dim.android.service.DictationPhase
import com.dim.android.service.DictationUiState
import com.dim.android.studio.audio.RoomPlaybackState
import com.dim.android.studio.model.RecordingSession
import com.dim.android.studio.model.RecordingStatus
import com.dim.android.studio.model.TranscriptSegment
import com.dim.android.studio.service.RoomRecorderState
import com.dim.android.studio.ui.StudioHomeListView
import com.dim.android.studio.ui.SyncedLyricsPlayerView
import com.dim.android.ui.main.HomeTab
import com.dim.android.ui.main.LibraryTab
import com.dim.android.ui.main.PermissionSnapshot
import com.dim.android.ui.theme.BrandedTopBar
import com.dim.android.ui.theme.DimBackdrop
import com.dim.android.ui.theme.DimTheme
import com.dim.android.ui.theme.FloatingGlassNavigationBar

private const val LIB_TRIGGERS_SEGMENT = 1

@Composable
private fun DimPreviewShell(
  selectedTab: Int,
  providerShortLabel: String = "Gemini",
  isDictationReady: Boolean = true,
  isFirewallActive: Boolean = true,
  activeBlockedCount: Int = 3,
  content: @Composable (PaddingValues) -> Unit,
) {
  DimTheme {
    Surface(
      modifier = Modifier.fillMaxSize(),
      color = MaterialTheme.colorScheme.background,
    ) {
      DimBackdrop {
        Scaffold(
          containerColor = Color.Transparent,
          contentWindowInsets = WindowInsets(0, 0, 0, 0),
          topBar = {
            BrandedTopBar(
              providerShortLabel = providerShortLabel,
              isDictationReady = isDictationReady,
              isFirewallActive = isFirewallActive,
              activeBlockedCount = activeBlockedCount,
              onDictationStatusClick = {},
              onGuardStatusClick = {},
              onHelpClick = {},
            )
          },
          bottomBar = {
            FloatingGlassNavigationBar(
              selectedTab = selectedTab,
              onSelectTab = {},
            )
          },
        ) { innerPadding ->
          val layoutDirection = LocalLayoutDirection.current
          val navBottom = innerPadding.calculateBottomPadding()
          val tabContentPadding =
            PaddingValues(
              start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
              end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
              top = innerPadding.calculateTopPadding() + 12.dp,
              bottom = navBottom + 14.dp,
            )
          Box(modifier = Modifier.fillMaxSize()) {
            content(tabContentPadding)
          }
        }
      }
    }
  }
}

private fun sampleInstalledApps(): List<InstalledApp> =
  listOf(
    InstalledApp("com.instagram.android", "Instagram", isSystemApp = false, uid = 10241),
    InstalledApp("com.zhiliaoapp.musically", "TikTok", isSystemApp = false, uid = 10242),
    InstalledApp("com.google.android.youtube", "YouTube", isSystemApp = false, uid = 10243),
    InstalledApp("com.twitter.android", "X", isSystemApp = false, uid = 10244),
    InstalledApp("com.whatsapp", "WhatsApp", isSystemApp = false, uid = 10245),
  )

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun DimDictatePreview() {
  val now = System.currentTimeMillis()
  val settings =
    DictationSettings(
      provider = DictationProvider.GEMINI,
      apiKey = "AIzaPreviewKeyExample",
      toneMode = ContextToneMode.CLEAN,
      diarizeSpeakers = true,
    )
  val history =
    listOf(
      DictationEntry(
        id = 101L,
        text =
          "Hey team, I finalized the DIM v2.0 release checklist with timed firewall auto-unlock and daily app limits ready for rollout.",
        createdAtMillis = now - 8L * 60_000L,
        durationMs = 9_200L,
        mode = TranscriptionMode.SMART.apiValue,
        toneMode = ContextToneMode.CLEAN.name,
        wordCount = 22,
      ),
      DictationEntry(
        id = 102L,
        text =
          "• Verify in-place v1.0 to v2.0 keystore update\n• Review synced room recording export\n• Publish release APK to GitHub",
        originalText =
          "verify in place v1 to v2 keystore update review synced room recording export publish release apk to github",
        createdAtMillis = now - 75L * 60_000L,
        durationMs = 11_800L,
        mode = TranscriptionMode.SMART.apiValue,
        toneMode = ContextToneMode.BULLET_SUMMARY.name,
        wordCount = 19,
      ),
    )

  DimPreviewShell(selectedTab = 0) { contentPadding ->
    HomeTab(
      settings = settings,
      permissions =
        PermissionSnapshot(
          micGranted = true,
          overlayGranted = true,
          accessibilityEnabled = true,
          batteryUnrestricted = true,
          imeEnabled = true,
        ),
      accessibilityConnected = true,
      history = history,
      testState = DictationUiState(phase = DictationPhase.IDLE),
      testOutput = "",
      reformattingId = null,
      onSetToneMode = {},
      onSetDiarizeSpeakers = {},
      onOpenApiKeyDialog = {},
      onOpenApiKeyGuide = {},
      onRequestMic = {},
      onOpenOverlaySettings = {},
      onOpenAccessibilitySettings = {},
      onOpenBatterySettings = {},
      onOpenImeSettings = {},
      onOpenRestrictedHelp = {},
      onToggleTestMic = {},
      onToggleTestMute = {},
      onCancelTestMic = {},
      onClearTestOutput = {},
      onCopyText = {},
      onDeleteEntry = {},
      onReformatEntry = { _, _ -> },
      onUndoReformatEntry = {},
      contentPadding = contentPadding,
    )
  }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun DimRoomRecorderPreview() {
  val now = System.currentTimeMillis()
  val recorderState =
    RoomRecorderState(
      isRecording = true,
      isPaused = false,
      activeSessionId = "live_rec_1",
      title = "Architecture Sync",
      elapsedMs = 204_000L,
      amplitude = 0.64f,
      waveformHistory =
        listOf(
          0.18f, 0.34f, 0.56f, 0.42f, 0.78f, 0.66f, 0.48f, 0.86f, 0.62f, 0.39f,
          0.73f, 0.58f, 0.45f, 0.70f, 0.82f, 0.54f, 0.37f, 0.65f, 0.75f, 0.49f,
        ),
      bookmarks = listOf(42_000L, 128_000L),
    )
  val sessions =
    listOf(
      RecordingSession(
        id = "rec_1",
        title = "Q4 Security & Privacy Audit",
        createdAtMs = now - 2L * 3_600_000L,
        durationMs = 18L * 60_000L + 42_000L,
        audioFileName = "rec_1.m4a",
        summary =
          "Reviewed Android Keystore AES-256-GCM encryption, Gemini Files API cleanup, and local daily limit timers.",
        speakerAliases = mapOf("Speaker 1" to "Alex", "Speaker 2" to "Sam"),
        bookmarks = listOf(78_000L),
        status = RecordingStatus.TRANSCRIBED,
        segments =
          listOf(
            TranscriptSegment("s1", "Speaker 1", "Speaker 1", 0L, 45_000L, "Confirmed all API keys stay encrypted locally."),
            TranscriptSegment("s2", "Speaker 2", "Speaker 2", 46_000L, 92_000L, "Temporary Files API uploads delete in finally."),
          ),
      ),
      RecordingSession(
        id = "rec_2",
        title = "Design Crit & Sprint Planning",
        createdAtMs = now - 26L * 3_600_000L,
        durationMs = 7L * 60_000L + 15_000L,
        audioFileName = "rec_2.m4a",
        status = RecordingStatus.READY,
      ),
    )

  DimPreviewShell(selectedTab = 1) { contentPadding ->
    StudioHomeListView(
      recorderState = recorderState,
      sessions = sessions,
      settings = DictationSettings(apiKey = "AIzaPreviewKeyExample"),
      micGranted = true,
      contentPadding = contentPadding,
      onRequestMic = {},
      onStartRecording = {},
      onPauseRecording = {},
      onResumeRecording = {},
      onBookmarkMoment = {},
      onStopAndSave = {},
      onCancelRecording = {},
      onTranscribe = {},
      onOpenPlayer = {},
      onRequestDelete = {},
      onRequestRename = {},
    )
  }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun DimSyncedLyricsPlayerPreview() {
  val now = System.currentTimeMillis()
  val segments =
    listOf(
      TranscriptSegment(
        id = "seg_1",
        speakerKey = "Speaker 1",
        speakerLabel = "Speaker 1",
        startMs = 12_000L,
        endMs = 76_000L,
        text = "Let's walk through the final DIM v2.0 checklist before signing the release APK.",
      ),
      TranscriptSegment(
        id = "seg_2",
        speakerKey = "Speaker 2",
        speakerLabel = "Speaker 2",
        startMs = 78_000L,
        endMs = 124_000L,
        text = "All 37 unit tests and Android Lint passed cleanly, and v1.0 in-place upgrades preserve encrypted keys, history, and streaks.",
      ),
      TranscriptSegment(
        id = "seg_3",
        speakerKey = "Speaker 1",
        speakerLabel = "Speaker 1",
        startMs = 125_000L,
        endMs = 168_000L,
        text = "Daily app timers also pause immediately on screen off and reset automatically at midnight.",
      ),
      TranscriptSegment(
        id = "seg_4",
        speakerKey = "Speaker 2",
        speakerLabel = "Speaker 2",
        startMs = 169_000L,
        endMs = 215_000L,
        text = "Great. Let's export the synced transcript as Markdown and SubRip captions next.",
      ),
    )
  val session =
    RecordingSession(
      id = "rec_player_preview",
      title = "Release Readiness Sync",
      createdAtMs = now - 3_600_000L,
      durationMs = 225_000L,
      audioFileName = "rec_player.m4a",
      summary =
        "Alex and Sam confirmed seamless v1.0-to-v2.0 upgrade compatibility, daily app time limits, and Doze-safe firewall auto-unlock timers.",
      segments = segments,
      speakerAliases = mapOf("Speaker 1" to "Alex", "Speaker 2" to "Sam"),
      bookmarks = listOf(78_000L, 145_000L),
      status = RecordingStatus.TRANSCRIBED,
    )
  val playbackState =
    RoomPlaybackState(
      loadedSessionId = session.id,
      isPreparing = false,
      isPrepared = true,
      isPlaying = true,
      positionMs = 82_000L,
      durationMs = 225_000L,
      speed = 1.25f,
    )

  DimPreviewShell(selectedTab = 1) { contentPadding ->
    SyncedLyricsPlayerView(
      session = session,
      playbackState = playbackState,
      autoScroll = false,
      seekJumpSignal = 0,
      settings = DictationSettings(apiKey = "AIzaPreviewKeyExample"),
      contentPadding = contentPadding,
      onBack = {},
      onEditTitle = {},
      onEditSpeaker = {},
      onAddBookmark = {},
      onTranscribe = {},
      onTogglePlayPause = {},
      onSeekTo = {},
      onSeekBack10 = {},
      onSeekForward10 = {},
      onCycleSpeed = {},
      onToggleAutoScroll = {},
      onTapSegment = {},
      onCopyTranscript = {},
      onShareFormat = {},
      onSaveFormat = {},
    )
  }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun DimNetFirewallPreview() {
  val now = System.currentTimeMillis()
  val apps = sampleInstalledApps()
  val visibleRows =
    listOf(
      AppRuleRowItem(
        app = apps[0],
        blockWifi = true,
        blockMobile = true,
        wifiUnlockAtMs = now + 44L * 60_000L + 30_000L,
        mobileUnlockAtMs = now + 44L * 60_000L + 30_000L,
      ),
      AppRuleRowItem(
        app = apps[1],
        blockWifi = true,
        blockMobile = true,
        wifiUnlockAtMs = now + 1L * 3_600_000L + 59L * 60_000L + 30_000L,
        mobileUnlockAtMs = now + 1L * 3_600_000L + 59L * 60_000L + 30_000L,
      ),
      AppRuleRowItem(
        app = apps[2],
        blockWifi = true,
        blockMobile = false,
      ),
      AppRuleRowItem(
        app = apps[3],
        blockWifi = false,
        blockMobile = true,
      ),
      AppRuleRowItem(
        app = apps[4],
        blockWifi = false,
        blockMobile = false,
      ),
    )
  val uiState =
    FirewallUiState(
      isLoading = false,
      firewallEnabled = true,
      isVpnRunning = true,
      isTunnelActive = true,
      activeNetwork = ActiveNetworkType.WIFI,
      activeNetworkBlockedCount = 3,
      totalAppsWithRulesCount = 4,
      timedRulesCount = 2,
      searchQuery = "",
      selectedFilter = AppFilter.ALL,
      showSystemApps = false,
      autoStartOnBoot = true,
      isBatteryExempt = true,
      backgroundCardDismissed = true,
      showBackgroundHelperCard = false,
      visibleApps = visibleRows,
      allApps = apps,
    )

  DimPreviewShell(selectedTab = 2, activeBlockedCount = 3) { contentPadding ->
    GuardHubTab(
      uiState = uiState,
      settings = DictationSettings(apiKey = "AIzaPreviewKeyExample"),
      wellbeingState = FrictionWellbeingState(),
      accessibilityReady = true,
      usageAccessGranted = true,
      dailyAppUsageMs = emptyMap(),
      frictionBlockedCount = 0,
      frictionProceededCount = 0,
      isRefreshingPrompts = false,
      contentPadding = contentPadding,
      onToggleMasterFirewall = {},
      onToggleWifiRule = {},
      onToggleMobileRule = {},
      onSearchQueryChanged = {},
      onFilterSelected = {},
      onToggleShowSystemApps = {},
      onToggleAutoStartOnBoot = {},
      onAllowAll = {},
      onResetRules = {},
      onRefreshApps = {},
      onRequestBatteryExemption = {},
      onOpenBackgroundSettings = {},
      onDismissBackgroundCard = {},
      onShowBackgroundCard = {},
      onSetTimedBlock = { _, _, _, _ -> },
      onSetBulkTimedUnlock = {},
      onToggleFrictionEnabled = {},
      onToggleFrictionApp = {},
      onSelectCommonDistractingApps = {},
      onClearFrictionApps = {},
      onSetFrictionWaitSeconds = {},
      onSetFrictionCooldownMinutes = {},
      onAddFrictionPrompt = {},
      onRemoveFrictionPrompt = {},
      onResetFrictionPrompts = {},
      onRefreshFrictionPromptsAi = {},
      onSetFrictionResetCycle = {},
      onResetFrictionWellbeingStats = {},
      onSetFrictionAppDailyLimit = { _, _ -> },
      onSetBulkFrictionDailyLimit = { _, _ -> },
      onOpenAccessibilitySettings = {},
      onOpenUsageAccessSettings = {},
      onShowMessage = {},
      initialSegment = SEGMENT_NET_FIREWALL,
    )
  }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun DimAppFrictionWellbeingPreview() {
  val apps = sampleInstalledApps()
  val now = System.currentTimeMillis()
  val settings =
    DictationSettings(
      apiKey = "AIzaPreviewKeyExample",
      frictionEnabled = true,
      frictionTargetApps =
        setOf(
          "com.instagram.android",
          "com.zhiliaoapp.musically",
          "com.google.android.youtube",
        ),
      frictionAppDailyLimitsMinutes =
        mapOf(
          "com.instagram.android" to 30,
          "com.zhiliaoapp.musically" to 30,
          "com.google.android.youtube" to 60,
        ),
      frictionWaitSeconds = 5,
      frictionCooldownMinutes = 5,
    )
  val wellbeingState =
    FrictionWellbeingState(
      resetCycle = FrictionResetCycle.WEEKLY,
      periodKey = "2026-W50",
      totalAttempts = 66,
      totalResisted = 55,
      totalProceeded = 11,
      currentStreak = 55,
      bestStreak = 55,
      estimatedMinutesPerResist = 5,
      appStats =
        mapOf(
          "com.instagram.android" to
            AppFrictionStats(
              packageName = "com.instagram.android",
              appLabel = "Instagram",
              attempts = 34,
              resisted = 28,
              proceeded = 6,
              currentStreak = 18,
              bestStreak = 18,
              lastAttemptMs = now - 300_000L,
            ),
          "com.zhiliaoapp.musically" to
            AppFrictionStats(
              packageName = "com.zhiliaoapp.musically",
              appLabel = "TikTok",
              attempts = 20,
              resisted = 17,
              proceeded = 3,
              currentStreak = 12,
              bestStreak = 12,
              lastAttemptMs = now - 900_000L,
            ),
          "com.google.android.youtube" to
            AppFrictionStats(
              packageName = "com.google.android.youtube",
              appLabel = "YouTube",
              attempts = 12,
              resisted = 10,
              proceeded = 2,
              currentStreak = 6,
              bestStreak = 8,
              lastAttemptMs = now - 1_800_000L,
            ),
        ),
    )
  val uiState =
    FirewallUiState(
      isLoading = false,
      firewallEnabled = true,
      isVpnRunning = true,
      isTunnelActive = true,
      activeNetwork = ActiveNetworkType.WIFI,
      activeNetworkBlockedCount = 3,
      totalAppsWithRulesCount = 4,
      timedRulesCount = 2,
      allApps = apps,
    )

  DimPreviewShell(selectedTab = 2, activeBlockedCount = 3) { contentPadding ->
    GuardHubTab(
      uiState = uiState,
      settings = settings,
      wellbeingState = wellbeingState,
      accessibilityReady = true,
      usageAccessGranted = true,
      dailyAppUsageMs =
        mapOf(
          "com.instagram.android" to 24L * 60_000L,
          "com.zhiliaoapp.musically" to 30L * 60_000L,
          "com.google.android.youtube" to 18L * 60_000L,
        ),
      frictionBlockedCount = 55,
      frictionProceededCount = 11,
      isRefreshingPrompts = false,
      contentPadding = contentPadding,
      onToggleMasterFirewall = {},
      onToggleWifiRule = {},
      onToggleMobileRule = {},
      onSearchQueryChanged = {},
      onFilterSelected = {},
      onToggleShowSystemApps = {},
      onToggleAutoStartOnBoot = {},
      onAllowAll = {},
      onResetRules = {},
      onRefreshApps = {},
      onRequestBatteryExemption = {},
      onOpenBackgroundSettings = {},
      onDismissBackgroundCard = {},
      onShowBackgroundCard = {},
      onSetTimedBlock = { _, _, _, _ -> },
      onSetBulkTimedUnlock = {},
      onToggleFrictionEnabled = {},
      onToggleFrictionApp = {},
      onSelectCommonDistractingApps = {},
      onClearFrictionApps = {},
      onSetFrictionWaitSeconds = {},
      onSetFrictionCooldownMinutes = {},
      onAddFrictionPrompt = {},
      onRemoveFrictionPrompt = {},
      onResetFrictionPrompts = {},
      onRefreshFrictionPromptsAi = {},
      onSetFrictionResetCycle = {},
      onResetFrictionWellbeingStats = {},
      onSetFrictionAppDailyLimit = { _, _ -> },
      onSetBulkFrictionDailyLimit = { _, _ -> },
      onOpenAccessibilitySettings = {},
      onOpenUsageAccessSettings = {},
      onShowMessage = {},
      initialSegment = SEGMENT_APP_FRICTION,
    )
  }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun DimVoiceTriggersPreview() {
  val settings =
    DictationSettings(
      apiKey = "AIzaPreviewKeyExample",
      customVocabulary = listOf("DIM", "Kotlin", "FlowRow", "VpnService", "MediaRecorder"),
      voiceTriggers =
        listOf(
          VoiceTrigger(
            id = "trig_email",
            phrase = "my email",
            actionType = TriggerActionType.SNIPPET,
            content = "alex.chen@studio.dev",
            matchMode = TriggerMatchMode.PHRASE,
            enabled = true,
          ),
          VoiceTrigger(
            id = "trig_reply",
            phrase = "reply professionally",
            actionType = TriggerActionType.AI_INSTRUCTION,
            content =
              "Rewrite the dictated text into a polite, concise executive reply with a clear next step.",
            matchMode = TriggerMatchMode.PREFIX,
            enabled = true,
          ),
          VoiceTrigger(
            id = "trig_zoom",
            phrase = "my zoom room",
            actionType = TriggerActionType.SNIPPET,
            content = "https://zoom.us/j/948271044",
            matchMode = TriggerMatchMode.EXACT,
            enabled = true,
          ),
        ),
    )

  DimPreviewShell(selectedTab = 3) { contentPadding ->
    LibraryTab(
      settings = settings,
      isDraftingTrigger = false,
      contentPadding = contentPadding,
      onAddVocabularyTerm = {},
      onRemoveVocabularyTerm = {},
      onUpsertVoiceTrigger = {},
      onToggleVoiceTrigger = {},
      onRemoveVoiceTrigger = {},
      onDraftInstructionWithAi = { _, _, _ -> },
      onShowMessage = {},
      initialSegment = LIB_TRIGGERS_SEGMENT,
    )
  }
}
