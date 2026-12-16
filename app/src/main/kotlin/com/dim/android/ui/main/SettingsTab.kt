package com.dim.android.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dim.android.BuildConfig
import com.dim.android.data.AppFilterMode
import com.dim.android.data.AppThemeMode
import android.speech.tts.TextToSpeech
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import com.dim.android.data.CommuteBriefDepth
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.dim.android.audio.AudioInputRouter
import com.dim.android.audio.CommuteVoiceResolver
import com.dim.android.handsfree.HandsFreeCommandService
import com.dim.android.data.CommuteVoiceType
import com.dim.android.data.MicInputSource
import androidx.compose.material.icons.automirrored.rounded.Send
import com.dim.android.data.ContextToneMode
import com.dim.android.security.SecurityGuard
import java.util.Locale
import com.dim.android.data.DictationProvider
import com.dim.android.data.DictationSettings
import com.dim.android.data.GroqWhisperModel
import com.dim.android.data.LanguagePreset
import com.dim.android.data.OverlayTriggerMode
import com.dim.android.data.RetentionPolicy
import com.dim.android.data.SilenceAutoStop
import com.dim.android.data.TranscriptionMode
import com.dim.android.firewall.ui.FirewallUiState
import com.dim.android.security.ApiKeyFormatter
import com.dim.android.ui.theme.GlassCard
import com.dim.android.ui.theme.GlassRowContainer
import com.dim.android.ui.theme.StatusPill
import com.dim.android.ui.theme.dimColors
import kotlin.math.roundToInt

private val SECURITY_BULLETS =
  listOf(
    "API keys, dictation history & Room Studio recording metadata encrypted via Android Keystore (AES-256-GCM)",
    "Anti-tapjacking & overlay defense: filterTouchesWhenObscured + Android 12+ setHideOverlayWindows block malicious third-party overlays over DIM",
    "Task-hijacking protection (allowTaskReparenting=false) & strictly unexported internal services prevent third-party control",
    "Strict HTTPS-only external browser guard (CATEGORY_BROWSABLE) blocks javascript:, file://, content://, and intent:// URI injection",
    "System-CA-only TLS (usesCleartextTraffic=false, followSslRedirects=false) with zero user-CA MITM trust",
    "All PendingIntents use FLAG_IMMUTABLE; BootReceiver accepts only OS-protected BOOT_COMPLETED and MY_PACKAGE_REPLACED broadcasts",
    "Untrusted imports capped and validated (2 MB JSON backup cap, 100 MB audio import cap; API keys excluded from backups)",
    "API key dialog protected with FLAG_SECURE (blocks screenshots/screen-capture); passwords & incognito fields never dictate or log",
    "Net Guard VpnService filters blocked apps locally in memory with zero remote servers or packet logging; DIM excludes itself automatically",
    "Release APK signed with private keystore, R8 minified, allowBackup=false active",
  )

private val ALL_SECTION_KEYS =
  setOf(
    "appearance",
    "backup",
    "provider_keys",
    "transcription_lang",
    "audio_floating",
    "commute_audio",
    "net_guard",
    "privacy_security",
    "help_legal",
  )

@Composable
fun SettingsTab(
  settings: DictationSettings,
  firewallUiState: FirewallUiState,
  accessibilityConnected: Boolean,
  diagnostics: List<String>,
  onSetThemeMode: (AppThemeMode) -> Unit,
  onOpenGuardTab: () -> Unit,
  onSetAutoStartOnBoot: (Boolean) -> Unit,
  onSetShowSystemApps: (Boolean) -> Unit,
  onOpenBackgroundSettings: () -> Unit,
  onShowBackgroundCard: () -> Unit,
  onSelectProvider: (DictationProvider) -> Unit,
  onEditApiKey: (DictationProvider) -> Unit,
  onOpenApiKeyGuide: (DictationProvider) -> Unit,
  onSetGroqModel: (GroqWhisperModel) -> Unit,
  onSetGroqCleanup: (Boolean) -> Unit,
  onSetLiveStreaming: (Boolean) -> Unit,
  onSetBatchFallback: (Boolean) -> Unit,
  onSetAutoProviderFailover: (Boolean) -> Unit = {},
  onSetClipboardPrivacyGuard: (Boolean) -> Unit = {},
  onSetMicInputSource: (MicInputSource) -> Unit = {},
  onSetHandsFreeOfflineSpeech: (Boolean) -> Unit = {},
  onSetCommuteVoiceType: (CommuteVoiceType) -> Unit = {},
  onSetCommuteBriefDepth: (CommuteBriefDepth) -> Unit = {},
  onSetCommuteSpeechRate: (Float) -> Unit = {},
  onSetMode: (TranscriptionMode) -> Unit,
  onSetToneMode: (ContextToneMode) -> Unit,
  onSetDiarizeSpeakers: (Boolean) -> Unit,
  onSetLanguage: (LanguagePreset) -> Unit,
  onSetAutoCapitalize: (Boolean) -> Unit,
  onSetTrailingSpace: (Boolean) -> Unit,
  onSetMicBoost: (Boolean) -> Unit,
  onSetHaptic: (Boolean) -> Unit,
  onSetFloatingEnabled: (Boolean) -> Unit,
  onSetFloatingSizeDp: (Int) -> Unit,
  onSetFloatingOpacity: (Float) -> Unit,
  onSetOverlayTrigger: (OverlayTriggerMode) -> Unit,
  onOpenAppFilter: () -> Unit,
  onSetSilenceAutoStop: (SilenceAutoStop) -> Unit,
  onSetKeyboardReview: (Boolean) -> Unit,
  onSetRetention: (RetentionPolicy) -> Unit,
  onExportBackup: () -> Unit = {},
  onRestoreBackup: () -> Unit = {},
  onClearHistory: () -> Unit,
  onOpenFaq: () -> Unit,
  onOpenLegalDialog: () -> Unit,
  contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
) {
  val maskedGemini = remember(settings.apiKey) { ApiKeyFormatter.mask(settings.apiKey) }
  val maskedGroq = remember(settings.groqApiKey) { ApiKeyFormatter.mask(settings.groqApiKey) }
  val maskedOpenAi = remember(settings.openaiApiKey) { ApiKeyFormatter.mask(settings.openaiApiKey) }
  val dim = MaterialTheme.dimColors

  var expandedSections by remember { mutableStateOf(emptySet<String>()) }
  val allExpanded = expandedSections.size == ALL_SECTION_KEYS.size

  fun toggleSection(key: String) {
    expandedSections =
      if (key in expandedSections) expandedSections - key else expandedSections + key
  }

  val activeKeyConfigured =
    when (settings.provider) {
      DictationProvider.GEMINI -> settings.apiKey.isNotBlank()
      DictationProvider.GROQ -> settings.groqApiKey.isNotBlank()
      DictationProvider.OPENAI -> settings.openaiApiKey.isNotBlank()
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item(key = "settings_top_bar") {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Settings",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Tap any section below to expand or collapse",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        TextButton(
          onClick = {
            expandedSections = if (allExpanded) emptySet() else ALL_SECTION_KEYS
          },
        ) {
          Text(
            text = if (allExpanded) "Collapse All" else "Expand All",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }

    // 1. Appearance & Theme
    item(key = "sec_appearance") {
      CollapsibleSettingsSection(
        title = "Appearance & Theme",
        subtitle = settings.themeMode.label,
        icon = Icons.Rounded.Palette,
        expanded = "appearance" in expandedSections,
        onToggle = { toggleSection("appearance") },
      ) {
        ThemeModeSelectorCard(
          selectedMode = settings.themeMode,
          onSelectMode = onSetThemeMode,
        )
      }
    }

    // 2. Backup & Restore
    item(key = "sec_backup") {
      CollapsibleSettingsSection(
        title = "Backup & Restore",
        subtitle = "Instant portable JSON export & restore",
        icon = Icons.Rounded.Backup,
        expanded = "backup" in expandedSections,
        onToggle = { toggleSection("backup") },
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Export or restore your Notes, theme, language, custom vocabulary, voice triggers, and saved News/Radar/Freebies bookmarks as a portable JSON file. API keys stay excluded for safety.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = onExportBackup,
              modifier = Modifier.weight(1f),
              shape = RoundedCornerShape(12.dp),
            ) {
              Text("Backup Now", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
              onClick = onRestoreBackup,
              modifier = Modifier.weight(1f),
              shape = RoundedCornerShape(12.dp),
            ) {
              Text("Restore File", fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }
    }

    // 3. Speech Provider & API Keys
    item(key = "sec_provider_keys") {
      CollapsibleSettingsSection(
        title = "Speech Provider & API Keys",
        subtitle = "${settings.provider.label} · ${if (activeKeyConfigured) "Key set" else "Key needed"}",
        icon = Icons.Rounded.Key,
        expanded = "provider_keys" in expandedSections,
        onToggle = { toggleSection("provider_keys") },
      ) {
        SubLabel("Speech Provider")
        DictationProvider.entries.forEach { prov ->
          RadioRowItem(
            label = prov.label,
            selected = settings.provider == prov,
            onClick = { onSelectProvider(prov) },
          )
        }

        SubLabel("API Keys (Encrypted)")
        ApiKeyRow(
          title = "Gemini API Key (Free Tier Unlimited Live)",
          masked = maskedGemini,
          isSet = settings.apiKey.isNotBlank(),
          onClick = { onEditApiKey(DictationProvider.GEMINI) },
        )
        ApiKeyRow(
          title = "Groq API Key (Optional)",
          masked = maskedGroq,
          isSet = settings.groqApiKey.isNotBlank(),
          onClick = { onEditApiKey(DictationProvider.GROQ) },
        )
        ApiKeyRow(
          title = "OpenAI API Key (Optional)",
          masked = maskedOpenAi,
          isSet = settings.openaiApiKey.isNotBlank(),
          onClick = { onEditApiKey(DictationProvider.OPENAI) },
        )
        val backupCount = settings.configuredProviders().count { it != settings.provider }
        SwitchRowItem(
          title = "Auto-Failover to Backup Provider",
          subtitle =
            if (backupCount > 0) "Automatically switches to your backup provider if primary hits rate limit or network error"
            else "Add a second API key (e.g. Groq or Gemini) to enable instant failover",
          checked = settings.autoProviderFailover,
          onCheckedChange = onSetAutoProviderFailover,
        )

        OutlinedButton(
          onClick = { onOpenApiKeyGuide(settings.provider) },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(17.dp))
          Spacer(Modifier.width(8.dp))
          Text("How to Get API Keys (Step-by-Step Guide)")
        }

        if (settings.provider == DictationProvider.GEMINI) {
          SubLabel("Gemini Streaming")
          SwitchRowItem(
            title = "Live Streaming (gemini-3.5-transcribe-live)",
            subtitle = "Unlimited RPM/RPD Free Tier with Spotify-style live captions",
            checked = settings.liveStreaming,
            onCheckedChange = onSetLiveStreaming,
          )
          SwitchRowItem(
            title = "Batch Fallback (gemini-3.5-transcribe)",
            subtitle = "Retry via REST if WebSocket disconnects",
            checked = settings.batchFallbackEnabled,
            onCheckedChange = onSetBatchFallback,
          )
        }

        if (settings.provider == DictationProvider.GROQ) {
          SubLabel("Groq Whisper Options")
          GroqWhisperModel.entries.forEach { gm ->
            RadioRowItem(
              label = gm.label,
              selected = settings.groqModel == gm,
              onClick = { onSetGroqModel(gm) },
            )
          }
          SwitchRowItem(
            title = "Groq AI Smart Cleanup",
            subtitle = "Polish punctuation & fillers using openai/gpt-oss-20b in Smart mode",
            checked = settings.groqAiCleanup,
            onCheckedChange = onSetGroqCleanup,
          )
        }
      }
    }

    // 4. Transcription, Tone & Language
    item(key = "sec_transcription_lang") {
      CollapsibleSettingsSection(
        title = "Transcription, Tone & Language",
        subtitle = "${settings.languagePreset.label} · ${settings.toneMode.label}",
        icon = Icons.Rounded.Translate,
        expanded = "transcription_lang" in expandedSections,
        onToggle = { toggleSection("transcription_lang") },
      ) {
        SubLabel("Transcription Mode")
        TranscriptionMode.entries.forEach { mode ->
          RadioRowItem(
            label = mode.label,
            selected = settings.transcriptionMode == mode,
            onClick = { onSetMode(mode) },
          )
        }

        SubLabel("Context & Tone Mode")
        ContextToneMode.entries.forEach { tone ->
          RadioRowItem(
            label = "${tone.label} — ${tone.description}",
            selected = settings.toneMode == tone,
            onClick = { onSetToneMode(tone) },
          )
        }

        SubLabel("Language")
        LanguagePreset.entries.forEach { preset ->
          RadioRowItem(
            label = preset.label,
            selected = settings.languagePreset == preset,
            onClick = { onSetLanguage(preset) },
          )
        }

        SwitchRowItem("Auto-Capitalize", null, settings.autoCapitalize, onSetAutoCapitalize)
        SwitchRowItem("Trailing Space After Paste", null, settings.trailingSpace, onSetTrailingSpace)
        SwitchRowItem(
          title = "Dictation Speaker Diarization",
          subtitle = "Label Speaker 1 / Speaker 2 during voice dictation (uses multi-speaker audio mode)",
          checked = settings.diarizeSpeakers,
          onCheckedChange = onSetDiarizeSpeakers,
        )
      }
    }

    // 5. Audio & Floating Mic
    item(key = "sec_audio_floating") {
      CollapsibleSettingsSection(
        title = "Audio & Floating Mic",
        subtitle = if (settings.floatingMicEnabled) "Floating On · ${settings.floatingMicSizeDp} dp · ${settings.silenceAutoStop.label}" else "Floating Off · ${settings.silenceAutoStop.label}",
        icon = Icons.Rounded.Mic,
        expanded = "audio_floating" in expandedSections,
        onToggle = { toggleSection("audio_floating") },
      ) {
        SwitchRowItem(
          title = "Quiet-Mic AGC Boost",
          subtitle = "Amplifies soft speech cleanly without clipping",
          checked = settings.micBoost,
          onCheckedChange = onSetMicBoost,
        )

        MicInputSourceSection(
          selectedSource = settings.micInputSource,
          onSelectSource = onSetMicInputSource,
        )
        HandsFreeNeckbandSection(
          offlineSpeechEnabled = settings.handsFreeOfflineSpeech,
          onToggleOfflineSpeech = onSetHandsFreeOfflineSpeech,
        )
        SwitchRowItem(
          title = "Review Caption Before Insert (Keyboard)",
          subtitle = "Scroll and read full finalized text before inserting",
          checked = settings.keyboardReviewBeforeInsert,
          onCheckedChange = onSetKeyboardReview,
        )
        SwitchRowItem(
          title = "Haptic Feedback",
          subtitle = "Subtle vibration on start and paste",
          checked = settings.hapticFeedback,
          onCheckedChange = onSetHaptic,
        )

        SubLabel("Floating Mic Bubble")
        Text(
          text =
            "Service: ${if (accessibilityConnected) "Connected" else "Waiting for Accessibility"} · Mode: ${settings.overlayTriggerMode.label}",
          style = MaterialTheme.typography.labelSmall,
          color = if (accessibilityConnected) dim.readyGreen else dim.warningAmber,
          modifier = Modifier.padding(horizontal = 4.dp),
        )
        if (diagnostics.isNotEmpty()) {
          Text(
            text = "Recent: ${diagnostics.takeLast(3).reversed().joinToString(" | ")}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
          )
        }
        SwitchRowItem(
          title = "Enable Floating Mic",
          subtitle = "Drag to center (✕) to close; hidden automatically in Voice Keyboard mode",
          checked = settings.floatingMicEnabled,
          onCheckedChange = onSetFloatingEnabled,
        )

        if (settings.floatingMicEnabled) {
          SliderRowItem(
            title = "Mic Bubble Size",
            valueLabel = "${settings.floatingMicSizeDp} dp",
            initialValue = settings.floatingMicSizeDp.toFloat(),
            valueRange = 38f..72f,
            formatPreview = { "${it.roundToInt()} dp" },
            onCommit = { onSetFloatingSizeDp(it.roundToInt()) },
          )
          SliderRowItem(
            title = "Mic Bubble Opacity",
            valueLabel = "${(settings.floatingMicOpacity * 100).roundToInt()}%",
            initialValue = settings.floatingMicOpacity,
            valueRange = 0.3f..1.0f,
            formatPreview = { "${(it * 100).roundToInt()}%" },
            onCommit = onSetFloatingOpacity,
          )
          SubLabel("Floating Icon Visibility")
          OverlayTriggerMode.entries.forEach { mode ->
            RadioRowItem(
              label = mode.label,
              selected = settings.overlayTriggerMode == mode,
              onClick = { onSetOverlayTrigger(mode) },
            )
          }
          val filterSummary =
            if (settings.appFilterMode == AppFilterMode.ALL_EXCEPT_EXCLUDED) {
              if (settings.excludedApps.isEmpty()) {
                "Active in all apps (tap to exclude games)"
              } else {
                "Hidden in ${settings.excludedApps.size} excluded app(s)/game(s)"
              }
            } else {
              "Active ONLY in ${settings.allowedApps.size} selected app(s)"
            }
          GlassRowContainer(onClick = onOpenAppFilter) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                  text = "Per-App Overlay Filter",
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                )
                Text(
                  text = filterSummary,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              OutlinedButton(onClick = onOpenAppFilter, shape = RoundedCornerShape(12.dp)) {
                Text("Apps")
              }
            }
          }
        }

        SubLabel("Silence Auto-Stop")
        SilenceAutoStop.entries.forEach { opt ->
          RadioRowItem(
            label = opt.label,
            selected = settings.silenceAutoStop == opt,
            onClick = { onSetSilenceAutoStop(opt) },
          )
        }
      }
    }

    // 6. Net Guard & Firewall
    item(key = "sec_net_guard") {
      val guardSubtitle =
        if (firewallUiState.isFirewallActive) {
          "Active · ${firewallUiState.activeNetworkBlockedCount} blocked · ${firewallUiState.totalAppsWithRulesCount} rules"
        } else {
          "Paused · ${firewallUiState.totalAppsWithRulesCount} rule(s) saved"
        }
      CollapsibleSettingsSection(
        title = "Net Guard & Firewall",
        subtitle = guardSubtitle,
        icon = Icons.Rounded.Shield,
        expanded = "net_guard" in expandedSections,
        onToggle = { toggleSection("net_guard") },
      ) {
        val active = firewallUiState.isFirewallActive
        @OptIn(ExperimentalLayoutApi::class)
        GlassCard(
          cornerRadius = 16.dp,
          highlighted = active,
          highlightColor = if (active) dim.readyGreen else dim.accentGold,
          contentPadding = PaddingValues(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            ) {
              Box(
                modifier =
                  Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) dim.readyContainer else dim.warningContainer)
                    .border(
                      width = 1.dp,
                      color = if (active) dim.readyBorder else dim.warningBorder,
                      shape = RoundedCornerShape(10.dp),
                    ),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Shield,
                  contentDescription = null,
                  tint = if (active) dim.readyGreen else dim.accentGold,
                  modifier = Modifier.size(18.dp),
                )
              }
              Column {
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                  itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "DIM Net Guard",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  StatusPill(
                    text = if (active) "Active" else "Paused",
                    accentColor = if (active) dim.readyGreen else dim.warningAmber,
                    containerColor = if (active) dim.readyContainer else dim.warningContainer,
                    borderColor = if (active) dim.readyBorder else dim.warningBorder,
                    showDot = true,
                  )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                  text =
                    if (active) {
                      "${firewallUiState.activeNetwork.displayLabel} · ${firewallUiState.activeNetworkBlockedCount} blocked"
                    } else {
                      "${firewallUiState.totalAppsWithRulesCount} app rule(s) saved · Self-bypass active"
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            OutlinedButton(onClick = onOpenGuardTab, shape = RoundedCornerShape(12.dp)) {
              Text("Guard")
            }
          }
        }

        val frictionActive = settings.frictionEnabled && settings.frictionTargetApps.isNotEmpty()
        @OptIn(ExperimentalLayoutApi::class)
        GlassRowContainer(onClick = onOpenGuardTab) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Mindful App-Launch Friction",
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                )
                StatusPill(
                  text =
                    when {
                      frictionActive -> "Active"
                      settings.frictionEnabled -> "No Apps"
                      else -> "Off"
                    },
                  accentColor =
                    if (frictionActive) dim.accentGoldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                  containerColor =
                    if (frictionActive) dim.warningContainer
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                  borderColor = if (frictionActive) dim.warningBorder else dim.cardBorderSubtle,
                )
              }
              Spacer(Modifier.height(2.dp))
              val timedCount = settings.frictionAppDailyLimitsMinutes.count { (pkg, mins) -> pkg in settings.frictionTargetApps && mins > 0 }
              val timingLabel = if (timedCount > 0) " • $timedCount daily limit(s)" else ""
              Text(
                text = "${settings.frictionTargetApps.size} target app(s)$timingLabel • ${settings.frictionWaitSeconds}s pause • ${settings.frictionCooldownMinutes}m pass",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            OutlinedButton(onClick = onOpenGuardTab, shape = RoundedCornerShape(12.dp)) {
              Text("Open")
            }
          }
        }

        SwitchRowItem(
          title = "Auto-Start on Boot",
          subtitle = "Resume Net Guard automatically after reboot if enabled",
          checked = firewallUiState.autoStartOnBoot,
          onCheckedChange = onSetAutoStartOnBoot,
        )
        SwitchRowItem(
          title = "Show System Apps",
          subtitle = "Display system and carrier packages in the Guard firewall list",
          checked = firewallUiState.showSystemApps,
          onCheckedChange = onSetShowSystemApps,
        )

        GlassRowContainer(onClick = onOpenBackgroundSettings) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
              Text(
                text = "Background & Battery Settings",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
              )
              Text(
                text =
                  if (firewallUiState.isBatteryExempt) {
                    "Unrestricted battery is active — open OEM app launch controls"
                  } else {
                    "Allow unrestricted execution so OEM power savers don't stop Guard or Mic"
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            OutlinedButton(onClick = onOpenBackgroundSettings, shape = RoundedCornerShape(12.dp)) {
              Text("Open")
            }
          }
        }

        if (firewallUiState.backgroundCardDismissed) {
          GlassRowContainer(onClick = onShowBackgroundCard) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                  text = "Re-show Background Banner",
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                )
                Text(
                  text = "Restore the battery exemption tip on the Guard tab",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              OutlinedButton(onClick = onShowBackgroundCard, shape = RoundedCornerShape(12.dp)) {
                Text("Show")
              }
            }
          }
        }
      }
    }

    // 6b. Commute Audio Brief (TTS)
    item(key = "sec_commute_audio") {
      CollapsibleSettingsSection(
        title = "Commute Audio Brief",
        subtitle = "${settings.commuteVoiceType.label} · ${settings.commuteBriefDepth.label}",
        icon = Icons.AutoMirrored.Rounded.VolumeUp,
        expanded = "commute_audio" in expandedSections,
        onToggle = { toggleSection("commute_audio") },
      ) {
        CommuteAudioSettingsContent(
          settings = settings,
          onSetVoiceType = onSetCommuteVoiceType,
          onSetDepth = onSetCommuteBriefDepth,
          onSetSpeechRate = onSetCommuteSpeechRate,
        )
      }
    }

    // 7. History, Privacy & Security Hardening
    item(key = "sec_privacy_security") {
      CollapsibleSettingsSection(
        title = "History, Privacy & Security",
        subtitle = "${settings.retentionPolicy.label} · Hardened",
        icon = Icons.Rounded.VerifiedUser,
        expanded = "privacy_security" in expandedSections,
        onToggle = { toggleSection("privacy_security") },
      ) {
        SubLabel("Clipboard & Keyboard Privacy")
        SwitchRowItem(
          title = "Block Keyboard Clipboard Capture",
          subtitle = "Never write dictated text to Android clipboard so keyboards like PixelBoard/Gboard can't capture it",
          checked = settings.clipboardPrivacyGuard,
          onCheckedChange = onSetClipboardPrivacyGuard,
        )

        SubLabel("History Retention")
        RetentionPolicy.entries.forEach { policy ->
          RadioRowItem(
            label = policy.label,
            selected = settings.retentionPolicy == policy,
            onClick = { onSetRetention(policy) },
          )
        }

        Button(
          onClick = onClearHistory,
          shape = RoundedCornerShape(14.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Clear All Saved History", fontWeight = FontWeight.SemiBold)
        }

        SubLabel("Security Hardening Active")
        GlassCard(
          cornerRadius = 16.dp,
          highlighted = true,
          highlightColor = dim.readyGreen,
          contentPadding = PaddingValues(12.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SECURITY_BULLETS.forEach { bullet ->
              Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Box(
                  modifier =
                    Modifier
                      .padding(top = 5.dp)
                      .width(3.dp)
                      .height(10.dp)
                      .clip(RoundedCornerShape(2.dp))
                      .background(dim.readyGreen),
                )
                Text(
                  text = bullet,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }

    // 8. Help, FAQ, Legal & Diagnostics
    item(key = "sec_help_legal") {
      CollapsibleSettingsSection(
        title = "Help, FAQ, Support & Legal",
        subtitle = "DIM v${BuildConfig.VERSION_NAME} · Author @Dim_24 · ${if (accessibilityConnected) "Accessibility Connected" else "Accessibility Waiting"}",
        icon = Icons.AutoMirrored.Rounded.HelpOutline,
        expanded = "help_legal" in expandedSections,
        onToggle = { toggleSection("help_legal") },
      ) {
        val settingsCtx = LocalContext.current
        GlassCard(
          cornerRadius = 16.dp,
          highlighted = true,
          highlightColor = dim.accentGold,
          contentPadding = PaddingValues(14.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = null,
                tint = dim.accentGoldBright,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Contact Author & Updates",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Text(
              text = "Facing an issue, have a question, or want to suggest upcoming features? Reach the developer directly on Telegram.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
              onClick = {
                runCatching { SecurityGuard.safeOpenExternalUrl(settingsCtx, "https://t.me/Dim_24") }
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(8.dp))
              Text("Message @Dim_24 on Telegram", fontWeight = FontWeight.SemiBold)
            }
          }
        }

        GlassRowContainer(onClick = onOpenFaq) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
              Text(
                "Frequently Asked Questions (FAQ)",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
              )
              Text(
                "Answers on API keys, Net Guard, Fish & Meat Market, Freebies & Security",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            OutlinedButton(onClick = onOpenFaq, shape = RoundedCornerShape(12.dp)) {
              Text("Open")
            }
          }
        }

        GlassRowContainer(onClick = { onOpenApiKeyGuide(settings.provider) }) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
              Text(
                "API Key Tutorial & Links",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
              )
              Text(
                "Step-by-step instructions for Google AI Studio, Groq & OpenAI",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            OutlinedButton(
              onClick = { onOpenApiKeyGuide(settings.provider) },
              shape = RoundedCornerShape(12.dp),
            ) {
              Text("Guide")
            }
          }
        }

        OutlinedButton(
          onClick = onOpenLegalDialog,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(17.dp))
          Spacer(Modifier.width(8.dp))
          Text("Terms, Privacy Policy & License")
        }

        val frictionLabel =
          if (settings.frictionEnabled) "${settings.frictionTargetApps.size} apps" else "Off"
        Text(
          text =
            "DIM v${BuildConfig.VERSION_NAME} • Guard: ${if (firewallUiState.isFirewallActive) "Active" else "Off"} • Friction: $frictionLabel • Accessibility: ${if (accessibilityConnected) "Connected" else "Waiting"}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )

        if (diagnostics.isNotEmpty()) {
          SubLabel("Overlay Diagnostics (Local Only)")
          diagnostics.takeLast(8).reversed().forEach { line ->
            Text(
              text = line,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
            )
          }
        }
      }
    }

    item(key = "bottom_pad") { Spacer(Modifier.height(6.dp)) }
  }
}

@Composable
private fun CollapsibleSettingsSection(
  title: String,
  subtitle: String,
  icon: ImageVector,
  expanded: Boolean,
  onToggle: () -> Unit,
  content: @Composable ColumnScope.() -> Unit,
) {
  val dim = MaterialTheme.dimColors
  val chevronRotation by animateFloatAsState(
    targetValue = if (expanded) 180f else 0f,
    label = "settings_chevron",
  )

  GlassCard(
    cornerRadius = 18.dp,
    highlighted = expanded,
    highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
    contentPadding = PaddingValues(0.dp),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier.size(32.dp),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Icon(
          imageVector = Icons.Rounded.ExpandMore,
          contentDescription = if (expanded) "Collapse" else "Expand",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(22.dp).rotate(chevronRotation),
        )
      }

      AnimatedVisibility(
        visible = expanded,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          HorizontalDivider(color = dim.cardBorderSubtle, thickness = 0.75.dp)
          Spacer(Modifier.height(2.dp))
          content()
        }
      }
    }
  }
}

@Composable
private fun ApiKeyRow(
  title: String,
  masked: String,
  isSet: Boolean,
  onClick: () -> Unit,
) {
  val dim = MaterialTheme.dimColors
  GlassRowContainer(selected = isSet, onClick = onClick) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          Box(
            modifier =
              Modifier
                .width(3.dp)
                .height(12.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (isSet) dim.readyGreen else dim.warningAmber),
          )
          Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
          )
        }
        Spacer(Modifier.height(2.dp))
        Text(
          text = masked,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(start = 14.dp),
        )
      }
      OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
      ) {
        Text(if (isSet) "Change" else "Set")
      }
    }
  }
}

@Composable
private fun SectionHeader(title: String, icon: ImageVector? = null) {
  Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(16.dp),
        )
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
      )
    }
    Spacer(Modifier.height(5.dp))
    HorizontalDivider(color = MaterialTheme.dimColors.cardBorderSubtle)
  }
}

@Composable
private fun SubLabel(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp),
  )
}

@Composable
private fun SwitchRowItem(
  title: String,
  subtitle: String?,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  GlassRowContainer(onClick = { onCheckedChange(!checked) }) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        if (!subtitle.isNullOrBlank()) {
          Spacer(Modifier.height(2.dp))
          Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
  }
}

@Composable
private fun RadioRowItem(label: String, selected: Boolean, onClick: () -> Unit) {
  GlassRowContainer(selected = selected, onClick = onClick) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      RadioButton(selected = selected, onClick = onClick)
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
      )
    }
  }
}

@Composable
private fun SliderRowItem(
  title: String,
  valueLabel: String,
  initialValue: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  formatPreview: (Float) -> String,
  onCommit: (Float) -> Unit,
) {
  var sliderValue by remember(initialValue) { mutableFloatStateOf(initialValue) }
  GlassRowContainer {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Text(
          text = if (sliderValue == initialValue) valueLabel else formatPreview(sliderValue),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Bold,
        )
      }
      Slider(
        value = sliderValue,
        onValueChange = { sliderValue = it },
        valueRange = valueRange,
        onValueChangeFinished = { onCommit(sliderValue) },
      )
    }
  }
}

@Composable
private fun ThemeModeSelectorCard(
  selectedMode: AppThemeMode,
  onSelectMode: (AppThemeMode) -> Unit,
) {
  val dim = MaterialTheme.dimColors
  GlassCard(contentPadding = PaddingValues(12.dp)) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AppThemeMode.entries.forEach { mode ->
          val selected = mode == selectedMode
          val (canvasColor, cardColor, accentColor) =
            when (mode) {
              AppThemeMode.AMOLED_DARK ->
                Triple(Color(0xFF000000), Color(0xFF151921), Color(0xFFF5B731))
              AppThemeMode.LIGHT ->
                Triple(Color(0xFFF5F6F8), Color(0xFFFFFFFF), Color(0xFFC27D00))
              AppThemeMode.CLASSIC_GLASS ->
                Triple(Color(0xFF090A0F), Color(0xFF1B2235), Color(0xFFFFD166))
            }

          Column(
            modifier =
              Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(
                  if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                  else MaterialTheme.colorScheme.surfaceContainerLow,
                )
                .border(
                  width = if (selected) 1.5.dp else 0.75.dp,
                  color =
                    if (selected) MaterialTheme.colorScheme.primary
                    else dim.cardBorderSubtle,
                  shape = RoundedCornerShape(16.dp),
                )
                .clickable { onSelectMode(mode) }
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            // Mini phone surface preview
            Box(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(canvasColor)
                  .border(0.75.dp, dim.cardBorderSubtle, RoundedCornerShape(10.dp))
                  .padding(6.dp),
            ) {
              Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
              ) {
                Box(
                  modifier =
                    Modifier
                      .fillMaxWidth(0.7f)
                      .height(14.dp)
                      .clip(RoundedCornerShape(5.dp))
                      .background(cardColor),
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(
                    modifier =
                      Modifier
                        .fillMaxWidth(0.55f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(cardColor),
                  )
                  Box(
                    modifier =
                      Modifier
                        .width(16.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(accentColor),
                  )
                }
              }
              if (selected) {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = "Selected",
                  tint = accentColor,
                  modifier = Modifier.size(16.dp).align(Alignment.TopEnd),
                )
              }
            }

            Text(
              text = mode.shortLabel,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              color =
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
      Text(
        text = selectedMode.description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}



@Composable
private fun MicInputSourceSection(
  selectedSource: MicInputSource,
  onSelectSource: (MicInputSource) -> Unit,
) {
  val context = LocalContext.current
  val dim = MaterialTheme.dimColors
  var btPermGranted by remember { mutableStateOf(AudioInputRouter.hasBluetoothPermission(context)) }
  var connectedBt by remember(btPermGranted) { mutableStateOf(AudioInputRouter.listConnectedBluetoothMics(context)) }
  val btPermLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      btPermGranted = granted || AudioInputRouter.hasBluetoothPermission(context)
      connectedBt = AudioInputRouter.listConnectedBluetoothMics(context)
    }

  SubLabel("Microphone Input (Phone / Bluetooth Neckband)")
  Text(
    text =
      when {
        !btPermGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
          "Grant Bluetooth permission so DIM can detect and route audio from your neckband/headset."
        connectedBt.isNotEmpty() ->
          "Connected Bluetooth mic: ${connectedBt.joinToString(", ")}"
        else ->
          "No Bluetooth mic connected right now — using Phone Microphone."
      },
    style = MaterialTheme.typography.bodySmall,
    color = if (connectedBt.isNotEmpty()) dim.readyGreen else MaterialTheme.colorScheme.onSurfaceVariant,
  )
  if (!btPermGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    OutlinedButton(
      onClick = { btPermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) },
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text("Allow Bluetooth Mic Access")
    }
  }
  MicInputSource.entries.forEach { src ->
    RadioRowItem(
      label = "${src.label} — ${src.description}",
      selected = selectedSource == src,
      onClick = {
        onSelectSource(src)
        connectedBt = AudioInputRouter.listConnectedBluetoothMics(context)
      },
    )
  }
}

@Composable
private fun HandsFreeNeckbandSection(
  offlineSpeechEnabled: Boolean,
  onToggleOfflineSpeech: (Boolean) -> Unit,
) {
  val context = LocalContext.current
  val dim = MaterialTheme.dimColors
  val isArmed by HandsFreeCommandService.isArmed.collectAsState()
  val statusText by HandsFreeCommandService.lastStatus.collectAsState()

  SubLabel("Hands-Free Neckband Commands (Push-to-Talk)")
  Text(
    text = "Privacy-first: Zero always-on listening. Mic only opens when you press your neckband button, tap the Quick Settings tile (DIM Command), or tap Speak below.",
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
  SwitchRowItem(
    title = "Arm Neckband Push-to-Talk",
    subtitle = if (isArmed) statusText else "Off · Press neckband Play/Pause or Headset button when armed",
    checked = isArmed,
    onCheckedChange = { enable ->
      if (enable) HandsFreeCommandService.arm(context) else HandsFreeCommandService.disarm(context)
    },
  )
  SwitchRowItem(
    title = "Prefer Offline On-Device Speech (Zero Network)",
    subtitle = "Uses Android's local speech recognizer for basic English commands without calling any API",
    checked = offlineSpeechEnabled,
    onCheckedChange = onToggleOfflineSpeech,
  )
  OutlinedButton(
    onClick = { HandsFreeCommandService.triggerOnce(context) },
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Text("Speak Push-to-Talk Command Now")
  }
  Text(
    text = "Try saying: '2 kg alu 110, rickshaw 60' · 'egg price' · '50 dollars in taka' · 'note: call Rafi' · 'play brief' · 'today\'s spending'",
    style = MaterialTheme.typography.labelSmall,
    color = dim.accentGold,
  )
}

@Composable
private fun CommuteAudioSettingsContent(
  settings: DictationSettings,
  onSetVoiceType: (CommuteVoiceType) -> Unit,
  onSetDepth: (CommuteBriefDepth) -> Unit,
  onSetSpeechRate: (Float) -> Unit,
) {
  val context = LocalContext.current
  val dim = MaterialTheme.dimColors
  var previewTts by remember { mutableStateOf<TextToSpeech?>(null) }

  DisposableEffect(Unit) {
    val engine = TextToSpeech(context.applicationContext) { }
    previewTts = engine
    onDispose {
      runCatching {
        engine.stop()
        engine.shutdown()
      }
      previewTts = null
    }
  }

  SubLabel("Voice Type (English)")
  CommuteVoiceType.entries.forEach { voiceType ->
    RadioRowItem(
      label = "${voiceType.label} — ${voiceType.description}",
      selected = settings.commuteVoiceType == voiceType,
      onClick = { onSetVoiceType(voiceType) },
    )
  }

  SubLabel("Reading Depth")
  CommuteBriefDepth.entries.forEach { depth ->
    RadioRowItem(
      label = "${depth.label} — ${depth.description}",
      selected = settings.commuteBriefDepth == depth,
      onClick = { onSetDepth(depth) },
    )
  }

  SubLabel("Speaking Speed")
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    listOf(0.85f to "0.85x", 1.0f to "1.0x", 1.15f to "1.15x", 1.3f to "1.3x").forEach { (rate, label) ->
      val selected = kotlin.math.abs(settings.commuteSpeechRate - rate) < 0.03f
      Box(
        modifier =
          Modifier
            .weight(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(
              if (selected) dim.accentGold.copy(alpha = 0.22f)
              else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            )
            .border(
              1.dp,
              if (selected) dim.accentGold else dim.cardBorderSubtle,
              RoundedCornerShape(10.dp),
            )
            .clickable { onSetSpeechRate(rate) }
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
          color = if (selected) dim.accentGoldBright else MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }

  OutlinedButton(
    onClick = {
      val engine = previewTts ?: return@OutlinedButton
      CommuteVoiceResolver.applyEnglishVoice(
        engine = engine,
        voiceType = settings.commuteVoiceType,
        speechRate = settings.commuteSpeechRate,
      )
      engine.speak(
        "Good day. This is your Dim Commute Audio voice preview.",
        TextToSpeech.QUEUE_FLUSH,
        null,
        "dim_voice_preview",
      )
    },
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
    Spacer(Modifier.width(8.dp))
    Text("Preview Voice (${settings.commuteVoiceType.label})")
  }
}
