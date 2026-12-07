package com.dim.android.ui.main

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.provider.Settings
import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dim.android.data.DailyAppUsageTracker
import com.dim.android.data.DictationProvider
import com.dim.android.data.DictationSettings
import com.dim.android.firewall.ui.FirewallViewModel
import com.dim.android.firewall.ui.GuardHubTab
import com.dim.android.security.SecurityGuards
import com.dim.android.studio.ui.StudioTab
import com.dim.android.studio.ui.StudioViewModel
import com.dim.android.ui.theme.BrandedTopBar
import com.dim.android.ui.theme.DimBackdrop
import com.dim.android.ui.theme.FloatingGlassNavigationBar
import com.dim.android.ui.theme.GlassDialogSurface
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
  vm: MainScreenViewModel = viewModel(),
  studioVm: StudioViewModel = viewModel(),
  firewallVm: FirewallViewModel = viewModel(),
  requestedTab: Int? = null,
  onRequestedTabConsumed: () -> Unit = {},
  onEnableFirewall: () -> Unit = {},
  onDisableFirewall: () -> Unit = {},
  onRequestBatteryExemption: () -> Unit = {},
  onOpenBackgroundSettings: () -> Unit = {},
) {
  val context = LocalContext.current
  val activity = context as? Activity
  val lifecycleOwner = LocalLifecycleOwner.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val layoutDirection = LocalLayoutDirection.current

  val settings by vm.settings.collectAsState()
  val firewallUiState by firewallVm.uiState.collectAsState()
  var selectedTab by rememberSaveable { mutableIntStateOf(0) }
  var editingKeyProvider by remember { mutableStateOf<DictationProvider?>(null) }
  var guideProvider by remember { mutableStateOf<DictationProvider?>(null) }
  var showFaqDialog by remember { mutableStateOf(false) }
  var showAppFilterDialog by remember { mutableStateOf(false) }
  var showLegalDialog by remember { mutableStateOf(false) }
  var showRestrictedHelp by remember { mutableStateOf(false) }

  LaunchedEffect(requestedTab) {
    if (requestedTab != null) {
      selectedTab = requestedTab.coerceIn(0, 4)
      onRequestedTabConsumed()
    }
  }

  val micLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      vm.refreshPermissions()
    }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        vm.refreshPermissions()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  DisposableEffect(editingKeyProvider, activity) {
    SecurityGuards.setWindowSecure(activity, editingKeyProvider != null)
    onDispose { SecurityGuards.setWindowSecure(activity, false) }
  }

  if (settings.acceptedTermsVersion < DictationSettings.CURRENT_TERMS_VERSION) {
    TermsConsentScreen(
      onAccept = vm::acceptTerms,
      onOpenRestrictedHelp = { showRestrictedHelp = true },
    )
    if (showRestrictedHelp) {
      RestrictedSettingsHelpDialog(
        onDismiss = { showRestrictedHelp = false },
        onOpenAppInfo = {
          showRestrictedHelp = false
          context.startActivity(
            Intent(
              Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
              "package:${context.packageName}".toUri(),
            ),
          )
        },
      )
    }
    return
  }

  val permissions by vm.permissions.collectAsState()
  val accessibilityConnected by vm.accessibilityConnected.collectAsState()
  val hasKey = settings.activeApiKey().isNotBlank()
  val a11yReady = accessibilityConnected || permissions.accessibilityEnabled
  val coreReady = hasKey && permissions.micGranted && a11yReady

  DimBackdrop {
    Scaffold(
      containerColor = Color.Transparent,
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      topBar = {
        BrandedTopBar(
          providerShortLabel = settings.provider.shortLabel,
          isDictationReady = coreReady,
          isFirewallActive = firewallUiState.isFirewallActive,
          activeBlockedCount = firewallUiState.activeNetworkBlockedCount,
          onDictationStatusClick = { editingKeyProvider = settings.provider },
          onGuardStatusClick = { selectedTab = 2 },
          onHelpClick = { showFaqDialog = true },
        )
      },
      snackbarHost = {
        SnackbarHost(snackbarHostState) { data ->
          Snackbar(
            snackbarData = data,
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
          )
        }
      },
      bottomBar = {
        FloatingGlassNavigationBar(
          selectedTab = selectedTab,
          onSelectTab = { selectedTab = it },
        )
      },
    ) { innerPadding ->
      val navBottom = innerPadding.calculateBottomPadding()
      val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
      val imeOpen = imeBottom > navBottom
      val tabContentPadding =
        PaddingValues(
          start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
          end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
          top = innerPadding.calculateTopPadding() + 12.dp,
          bottom = if (imeOpen) 14.dp else navBottom + 14.dp,
        )

      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .then(if (imeOpen) Modifier.padding(bottom = imeBottom) else Modifier),
      ) {
        Crossfade(
          targetState = selectedTab,
          animationSpec = tween(durationMillis = 160),
          label = "main_tab_crossfade",
        ) { tabIndex ->
          when (tabIndex) {
            0 -> {
              val history by vm.history.collectAsState()
              val testState by vm.testState.collectAsState()
              val testOutput by vm.testOutput.collectAsState()
              val reformattingId by vm.reformattingId.collectAsState()
              HomeTab(
                settings = settings,
                permissions = permissions,
                accessibilityConnected = accessibilityConnected,
                history = history,
                testState = testState,
                testOutput = testOutput,
                reformattingId = reformattingId,
                onSetToneMode = vm::setToneMode,
                onSetDiarizeSpeakers = vm::setDiarizeSpeakers,
                onOpenApiKeyDialog = { editingKeyProvider = settings.provider },
                onOpenApiKeyGuide = { guideProvider = it },
                onRequestMic = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                onOpenOverlaySettings = {
                  val intent =
                    Intent(
                      Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                      "package:${context.packageName}".toUri(),
                    )
                  context.startActivity(intent)
                },
                onOpenAccessibilitySettings = {
                  context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                },
                onOpenBatterySettings = {
                  context.startActivity(
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                  )
                },
                onOpenImeSettings = {
                  context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                },
                onOpenRestrictedHelp = { showRestrictedHelp = true },
                onToggleTestMic = vm::toggleInAppTest,
                onToggleTestMute = vm::toggleInAppTestMute,
                onCancelTestMic = vm::cancelInAppTest,
                onClearTestOutput = vm::clearTestOutput,
                onCopyText = { text ->
                  vm.copyToClipboard(text)
                  scope.launch { snackbarHostState.showSnackbar("Copied to clipboard") }
                },
                onDeleteEntry = vm::deleteHistoryEntry,
                onReformatEntry = { entry, tone ->
                  vm.reformatHistoryEntry(entry, tone) { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                  }
                },
                onUndoReformatEntry = { id ->
                  vm.undoHistoryReformat(id)
                  scope.launch { snackbarHostState.showSnackbar("Original transcript restored") }
                },
                contentPadding = tabContentPadding,
              )
            }
            1 ->
              StudioTab(
                studioVm = studioVm,
                settings = settings,
                micGranted = permissions.micGranted,
                contentPadding = tabContentPadding,
                onRequestMic = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                onOpenApiKeyDialog = { editingKeyProvider = settings.provider },
                onCopyText = { text ->
                  vm.copyToClipboard(text)
                  scope.launch { snackbarHostState.showSnackbar("Copied to clipboard") }
                },
                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
              )
            2 -> {
              val frictionBlockedCount by vm.frictionBlockedCount.collectAsState()
              val frictionProceededCount by vm.frictionProceededCount.collectAsState()
              val wellbeingState by vm.wellbeingState.collectAsState()
              val usageAccessGranted by vm.usageAccessGranted.collectAsState()
              val dailyAppUsageMs by vm.dailyAppUsageMs.collectAsState()
              val isRefreshingPrompts by vm.isRefreshingPrompts.collectAsState()
              GuardHubTab(
                uiState = firewallUiState,
                settings = settings,
                wellbeingState = wellbeingState,
                accessibilityReady = a11yReady,
                usageAccessGranted = usageAccessGranted,
                dailyAppUsageMs = dailyAppUsageMs,
                frictionBlockedCount = frictionBlockedCount,
                frictionProceededCount = frictionProceededCount,
                isRefreshingPrompts = isRefreshingPrompts,
                contentPadding = tabContentPadding,
                onToggleMasterFirewall = { enable ->
                  if (enable) onEnableFirewall() else onDisableFirewall()
                },
                onToggleWifiRule = firewallVm::toggleWifiRule,
                onToggleMobileRule = firewallVm::toggleMobileRule,
                onSearchQueryChanged = firewallVm::onSearchQueryChanged,
                onFilterSelected = firewallVm::onFilterSelected,
                onToggleShowSystemApps = firewallVm::setShowSystemApps,
                onToggleAutoStartOnBoot = firewallVm::setAutoStartOnBoot,
                onAllowAll = firewallVm::allowAll,
                onResetRules = firewallVm::resetRules,
                onRefreshApps = firewallVm::refreshApps,
                onRequestBatteryExemption = onRequestBatteryExemption,
                onOpenBackgroundSettings = onOpenBackgroundSettings,
                onDismissBackgroundCard = firewallVm::dismissBackgroundCard,
                onShowBackgroundCard = firewallVm::showBackgroundCard,
                onSetTimedBlock = firewallVm::setTimedBlock,
                onSetBulkTimedUnlock = firewallVm::setBulkTimedUnlock,
                onToggleFrictionEnabled = vm::setFrictionEnabled,
                onToggleFrictionApp = vm::toggleFrictionApp,
                onSelectCommonDistractingApps = vm::selectCommonDistractingApps,
                onClearFrictionApps = vm::clearFrictionApps,
                onSetFrictionWaitSeconds = vm::setFrictionWaitSeconds,
                onSetFrictionCooldownMinutes = vm::setFrictionCooldownMinutes,
                onAddFrictionPrompt = vm::addFrictionPrompt,
                onRemoveFrictionPrompt = vm::removeFrictionPrompt,
                onResetFrictionPrompts = vm::resetFrictionPrompts,
                onRefreshFrictionPromptsAi = {
                  vm.refreshFrictionPromptsAi { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                  }
                },
                onSetFrictionResetCycle = vm::setFrictionResetCycle,
                onResetFrictionWellbeingStats = vm::resetFrictionWellbeingStats,
                onSetFrictionAppDailyLimit = vm::setFrictionAppDailyLimit,
                onSetBulkFrictionDailyLimit = vm::setBulkFrictionDailyLimit,
                onOpenAccessibilitySettings = {
                  context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                },
                onOpenUsageAccessSettings = {
                  context.startActivity(DailyAppUsageTracker.buildUsageAccessSettingsIntent(context))
                },
                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
              )
            }
            3 -> {
              val isDraftingTrigger by vm.isDraftingTrigger.collectAsState()
              LibraryTab(
                settings = settings,
                isDraftingTrigger = isDraftingTrigger,
                contentPadding = tabContentPadding,
                onAddVocabularyTerm = vm::addVocabularyTerm,
                onRemoveVocabularyTerm = vm::removeVocabularyTerm,
                onUpsertVoiceTrigger = vm::upsertVoiceTrigger,
                onToggleVoiceTrigger = vm::toggleVoiceTriggerEnabled,
                onRemoveVoiceTrigger = vm::removeVoiceTrigger,
                onDraftInstructionWithAi = vm::draftTriggerInstructionWithAi,
                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
              )
            }
            else -> {
              val diagnostics by vm.overlayDiagnostics.collectAsState()
              SettingsTab(
                settings = settings,
                firewallUiState = firewallUiState,
                accessibilityConnected = accessibilityConnected,
                diagnostics = diagnostics,
                onOpenGuardTab = { selectedTab = 2 },
                onSetAutoStartOnBoot = firewallVm::setAutoStartOnBoot,
                onSetShowSystemApps = firewallVm::setShowSystemApps,
                onOpenBackgroundSettings = onOpenBackgroundSettings,
                onShowBackgroundCard = firewallVm::showBackgroundCard,
                onSelectProvider = vm::setProvider,
                onEditApiKey = { editingKeyProvider = it },
                onOpenApiKeyGuide = { guideProvider = it },
                onSetGroqModel = vm::setGroqModel,
                onSetGroqCleanup = vm::setGroqAiCleanup,
                onSetLiveStreaming = vm::setLiveStreaming,
                onSetBatchFallback = vm::setBatchFallback,
                onSetMode = vm::setTranscriptionMode,
                onSetToneMode = vm::setToneMode,
                onSetDiarizeSpeakers = vm::setDiarizeSpeakers,
                onSetLanguage = vm::setLanguagePreset,
                onSetAutoCapitalize = vm::setAutoCapitalize,
                onSetTrailingSpace = vm::setTrailingSpace,
                onSetMicBoost = vm::setMicBoost,
                onSetHaptic = vm::setHapticFeedback,
                onSetFloatingEnabled = vm::setFloatingMicEnabled,
                onSetFloatingSizeDp = vm::setFloatingMicSizeDp,
                onSetFloatingOpacity = vm::setFloatingMicOpacity,
                onSetOverlayTrigger = vm::setOverlayTriggerMode,
                onOpenAppFilter = {
                  vm.loadInstalledApps()
                  showAppFilterDialog = true
                },
                onSetSilenceAutoStop = vm::setSilenceAutoStop,
                onSetKeyboardReview = vm::setKeyboardReviewBeforeInsert,
                onSetRetention = vm::setRetentionPolicy,
                onClearHistory = {
                  vm.clearAllHistory()
                  scope.launch { snackbarHostState.showSnackbar("History cleared") }
                },
                onOpenFaq = { showFaqDialog = true },
                onOpenLegalDialog = { showLegalDialog = true },
                contentPadding = tabContentPadding,
              )
            }
          }
        }
      }
    }
  }

  editingKeyProvider?.let { targetProvider ->
    var keyDraft by remember(targetProvider) { mutableStateOf(settings.keyFor(targetProvider)) }
    val placeholder =
      when (targetProvider) {
        DictationProvider.GEMINI -> "AIza... Gemini API Key"
        DictationProvider.GROQ -> "gsk_... Groq API Key"
        DictationProvider.OPENAI -> "sk-... OpenAI API Key"
      }
    Dialog(
      onDismissRequest = { editingKeyProvider = null },
      properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
    ) {
      GlassDialogSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 24.dp,
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(34.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                  .border(
                    1.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    RoundedCornerShape(10.dp),
                  ),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
            }
            Text(
              text = "${targetProvider.shortLabel} API Key",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
          }

          Text(
            text =
              "Stored encrypted via Android Keystore (AES-256-GCM). Screen capture is blocked while this dialog is open.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          TextButton(
            onClick = { guideProvider = targetProvider },
          ) {
            Text("Don't have a key? View ${targetProvider.shortLabel} step-by-step guide →")
          }

          OutlinedTextField(
            value = keyDraft,
            onValueChange = { keyDraft = it },
            label = { Text(placeholder) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
          ) {
            TextButton(onClick = { editingKeyProvider = null }) {
              Text("Cancel")
            }
            Spacer(Modifier.size(8.dp))
            Button(
              onClick = {
                vm.saveApiKey(keyDraft, targetProvider)
                editingKeyProvider = null
              },
              shape = RoundedCornerShape(14.dp),
            ) {
              Text("Save")
            }
          }
        }
      }
    }
  }

  if (showAppFilterDialog) {
    val installedApps by vm.installedApps.collectAsState()
    val loadingApps by vm.loadingApps.collectAsState()
    AppFilterDialog(
      settings = settings,
      installedApps = installedApps,
      loadingApps = loadingApps,
      onSetMode = vm::setAppFilterMode,
      onToggleApp = vm::toggleAppInFilter,
      onExcludeAllGames = vm::excludeAllDetectedGames,
      onClearSelected = vm::clearSelectedAppsForCurrentMode,
      onRefreshApps = { vm.loadInstalledApps(force = true) },
      onDismiss = { showAppFilterDialog = false },
    )
  }

  if (showLegalDialog) {
    LegalInfoDialog(onDismiss = { showLegalDialog = false })
  }

  if (showRestrictedHelp) {
    RestrictedSettingsHelpDialog(
      onDismiss = { showRestrictedHelp = false },
      onOpenAppInfo = {
        showRestrictedHelp = false
        context.startActivity(
          Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "package:${context.packageName}".toUri(),
          ),
        )
      },
    )
  }

  guideProvider?.let { target ->
    ApiKeyGuideDialog(
      initialProvider = target,
      onDismiss = { guideProvider = null },
    )
  }

  if (showFaqDialog) {
    FaqDialog(
      onDismiss = { showFaqDialog = false },
      onOpenApiGuide = { guideProvider = it },
      onOpenRestrictedHelp = { showRestrictedHelp = true },
    )
  }
}
