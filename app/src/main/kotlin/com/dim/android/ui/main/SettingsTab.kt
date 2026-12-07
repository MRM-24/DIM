package com.dim.android.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dim.android.BuildConfig
import com.dim.android.data.AppFilterMode
import com.dim.android.data.ContextToneMode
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
    "API key dialog protected with FLAG_SECURE (blocks screenshots/screen-capture)",
    "Room Studio long recordings (>4 MB) auto-delete temporary Gemini Files uploads immediately after transcription",
    "Mindful App Friction, Daily Time Limits & Resist Streaks inspect only foreground packageName/target app usage locally (optional Usage Access queried only for selected apps; local foreground timer resets at midnight; zero telemetry)",
    "Net Guard VpnService filters blocked apps locally in memory (timed auto-unlocks schedule locally without extra permissions; zero remote servers or packet logging)",
    "DIM excludes itself from Net Guard blocklists so BYOK dictation & Studio traffic always bypass cleanly",
    "Sensitive internal services unexported; anti-tapjacking touch filtering & allowBackup=false active",
    "Passwords & incognito IME fields never dictate, log, or copy to clipboard",
    "ACTION_SET_TEXT prioritized; clipboard fallback uses EXTRA_IS_SENSITIVE and auto-clears",
    "Release APK signed with private keystore, R8 minified, HTTPS/WSS TLS-only",
  )

@Composable
fun SettingsTab(
  settings: DictationSettings,
  firewallUiState: FirewallUiState,
  accessibilityConnected: Boolean,
  diagnostics: List<String>,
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
  onClearHistory: () -> Unit,
  onOpenFaq: () -> Unit,
  onOpenLegalDialog: () -> Unit,
  contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
) {
  val maskedGemini = remember(settings.apiKey) { ApiKeyFormatter.mask(settings.apiKey) }
  val maskedGroq = remember(settings.groqApiKey) { ApiKeyFormatter.mask(settings.groqApiKey) }
  val maskedOpenAi = remember(settings.openaiApiKey) { ApiKeyFormatter.mask(settings.openaiApiKey) }
  val dim = MaterialTheme.dimColors

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    item(key = "hdr_provider") { SectionHeader("Speech Provider") }

    items(DictationProvider.entries, key = { "prov_${it.name}" }) { prov ->
      RadioRowItem(
        label = prov.label,
        selected = settings.provider == prov,
        onClick = { onSelectProvider(prov) },
      )
    }

    item(key = "hdr_keys") { SectionHeader("API Keys (Encrypted)", Icons.Rounded.Key) }

    item(key = "key_gemini") {
      ApiKeyRow(
        title = "Gemini API Key (Free Tier Unlimited Live)",
        masked = maskedGemini,
        isSet = settings.apiKey.isNotBlank(),
        onClick = { onEditApiKey(DictationProvider.GEMINI) },
      )
    }

    item(key = "key_groq") {
      ApiKeyRow(
        title = "Groq API Key (Optional)",
        masked = maskedGroq,
        isSet = settings.groqApiKey.isNotBlank(),
        onClick = { onEditApiKey(DictationProvider.GROQ) },
      )
    }

    item(key = "key_openai") {
      ApiKeyRow(
        title = "OpenAI API Key (Optional)",
        masked = maskedOpenAi,
        isSet = settings.openaiApiKey.isNotBlank(),
        onClick = { onEditApiKey(DictationProvider.OPENAI) },
      )
    }

    item(key = "btn_api_key_guide") {
      OutlinedButton(
        onClick = { onOpenApiKeyGuide(settings.provider) },
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(
          imageVector = Icons.Rounded.Key,
          contentDescription = null,
          modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text("How to Get API Keys (Step-by-Step Guide)")
      }
    }

    if (settings.provider == DictationProvider.GEMINI) {
      item(key = "hdr_gemini_opts") { SectionHeader("Gemini Streaming") }

      item(key = "sw_live") {
        SwitchRowItem(
          title = "Live Streaming (gemini-3.5-transcribe-live)",
          subtitle = "Unlimited RPM/RPD Free Tier with Spotify-style live captions",
          checked = settings.liveStreaming,
          onCheckedChange = onSetLiveStreaming,
        )
      }

      item(key = "sw_fallback") {
        SwitchRowItem(
          title = "Batch Fallback (gemini-3.5-transcribe)",
          subtitle = "Retry via REST if WebSocket disconnects",
          checked = settings.batchFallbackEnabled,
          onCheckedChange = onSetBatchFallback,
        )
      }
    }

    if (settings.provider == DictationProvider.GROQ) {
      item(key = "hdr_groq_opts") { SectionHeader("Groq Whisper Options") }

      items(GroqWhisperModel.entries, key = { "gm_${it.name}" }) { gm ->
        RadioRowItem(
          label = gm.label,
          selected = settings.groqModel == gm,
          onClick = { onSetGroqModel(gm) },
        )
      }

      item(key = "sw_groq_cleanup") {
        SwitchRowItem(
          title = "Groq AI Smart Cleanup",
          subtitle = "Polish punctuation & fillers using openai/gpt-oss-20b in Smart mode",
          checked = settings.groqAiCleanup,
          onCheckedChange = onSetGroqCleanup,
        )
      }
    }

    item(key = "hdr_transcribe") { SectionHeader("Transcription Mode") }

    items(TranscriptionMode.entries, key = { "mode_${it.name}" }) { mode ->
      RadioRowItem(
        label = mode.label,
        selected = settings.transcriptionMode == mode,
        onClick = { onSetMode(mode) },
      )
    }

    item(key = "hdr_tone_mode") { SectionHeader("Context & Tone Mode") }

    items(ContextToneMode.entries, key = { "tone_${it.name}" }) { tone ->
      RadioRowItem(
        label = "${tone.label} — ${tone.description}",
        selected = settings.toneMode == tone,
        onClick = { onSetToneMode(tone) },
      )
    }

    item(key = "hdr_lang") { SectionHeader("Language") }

    items(LanguagePreset.entries, key = { "lang_${it.name}" }) { preset ->
      RadioRowItem(
        label = preset.label,
        selected = settings.languagePreset == preset,
        onClick = { onSetLanguage(preset) },
      )
    }

    item(key = "sw_cap") {
      SwitchRowItem("Auto-Capitalize", null, settings.autoCapitalize, onSetAutoCapitalize)
    }

    item(key = "sw_space") {
      SwitchRowItem("Trailing Space After Paste", null, settings.trailingSpace, onSetTrailingSpace)
    }

    item(key = "sw_diarize_speakers") {
      SwitchRowItem(
        title = "Dictation Speaker Diarization",
        subtitle = "Label Speaker 1 / Speaker 2 during voice dictation (uses multi-speaker audio mode)",
        checked = settings.diarizeSpeakers,
        onCheckedChange = onSetDiarizeSpeakers,
      )
    }

    item(key = "hdr_audio") { SectionHeader("Audio & Floating Mic") }

    item(key = "sw_boost") {
      SwitchRowItem(
        title = "Quiet-Mic AGC Boost",
        subtitle = "Amplifies soft speech cleanly without clipping",
        checked = settings.micBoost,
        onCheckedChange = onSetMicBoost,
      )
    }

    item(key = "sw_kb_review") {
      SwitchRowItem(
        title = "Review Caption Before Insert (Keyboard)",
        subtitle = "Scroll and read full finalized text before inserting",
        checked = settings.keyboardReviewBeforeInsert,
        onCheckedChange = onSetKeyboardReview,
      )
    }

    item(key = "sw_haptic") {
      SwitchRowItem(
        title = "Haptic Feedback",
        subtitle = "Subtle vibration on start and paste",
        checked = settings.hapticFeedback,
        onCheckedChange = onSetHaptic,
      )
    }

    item(key = "hdr_floating") { SectionHeader("Floating Mic Bubble") }

    item(key = "sw_floating_enabled") {
      SwitchRowItem(
        title = "Enable Floating Mic",
        subtitle = "Drag to center (✕) to close; hidden automatically in Voice Keyboard mode",
        checked = settings.floatingMicEnabled,
        onCheckedChange = onSetFloatingEnabled,
      )
    }

    if (settings.floatingMicEnabled) {
      item(key = "sl_floating_size") {
        SliderRowItem(
          title = "Mic Bubble Size",
          valueLabel = "${settings.floatingMicSizeDp} dp",
          initialValue = settings.floatingMicSizeDp.toFloat(),
          valueRange = 38f..72f,
          formatPreview = { "${it.roundToInt()} dp" },
          onCommit = { onSetFloatingSizeDp(it.roundToInt()) },
        )
      }

      item(key = "sl_floating_opacity") {
        SliderRowItem(
          title = "Mic Bubble Opacity",
          valueLabel = "${(settings.floatingMicOpacity * 100).roundToInt()}%",
          initialValue = settings.floatingMicOpacity,
          valueRange = 0.3f..1.0f,
          formatPreview = { "${(it * 100).roundToInt()}%" },
          onCommit = onSetFloatingOpacity,
        )
      }

      item(key = "sub_overlay") { SubLabel("Floating Icon Visibility") }

      items(OverlayTriggerMode.entries, key = { "ov_${it.name}" }) { mode ->
        RadioRowItem(
          label = mode.label,
          selected = settings.overlayTriggerMode == mode,
          onClick = { onSetOverlayTrigger(mode) },
        )
      }

      item(key = "row_app_filter") {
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
            OutlinedButton(
              onClick = onOpenAppFilter,
              shape = RoundedCornerShape(12.dp),
            ) {
              Text("Apps")
            }
          }
        }
      }
    }

    item(key = "sub_silence") { SubLabel("Silence Auto-Stop") }

    items(SilenceAutoStop.entries, key = { "sil_${it.name}" }) { opt ->
      RadioRowItem(
        label = opt.label,
        selected = settings.silenceAutoStop == opt,
        onClick = { onSetSilenceAutoStop(opt) },
      )
    }

    item(key = "hdr_net_guard") {
      SectionHeader("Net Guard & Firewall", Icons.Rounded.Shield)
    }

    item(key = "card_net_guard_summary") {
      val active = firewallUiState.isFirewallActive
      @OptIn(ExperimentalLayoutApi::class)
      GlassCard(
        cornerRadius = 18.dp,
        highlighted = active,
        highlightColor = if (active) dim.readyGreen else dim.accentGold,
        contentPadding = PaddingValues(14.dp),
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
                  .size(36.dp)
                  .clip(RoundedCornerShape(11.dp))
                  .background(if (active) dim.readyContainer else dim.warningContainer)
                  .border(
                    width = 1.dp,
                    color = if (active) dim.readyBorder else dim.warningBorder,
                    shape = RoundedCornerShape(11.dp),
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
                    "${firewallUiState.activeNetwork.displayLabel} · ${firewallUiState.activeNetworkBlockedCount} blocked · ${firewallUiState.totalAppsWithRulesCount} rules"
                  } else {
                    "${firewallUiState.totalAppsWithRulesCount} app rule(s) saved · Self-bypass active"
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          OutlinedButton(
            onClick = onOpenGuardTab,
            shape = RoundedCornerShape(12.dp),
          ) {
            Text("Guard")
          }
        }
      }
    }

    item(key = "row_guard_friction_summary") {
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
                  if (frictionActive) {
                    dim.accentGoldBright
                  } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                  },
                containerColor =
                  if (frictionActive) {
                    dim.warningContainer
                  } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                  },
                borderColor = if (frictionActive) dim.warningBorder else dim.cardBorderSubtle,
              )
            }
            Spacer(Modifier.height(2.dp))
            val timedCount = settings.frictionAppDailyLimitsMinutes.count { (pkg, mins) -> pkg in settings.frictionTargetApps && mins > 0 }
            val timingLabel = if (timedCount > 0) " • $timedCount daily limit(s)" else ""
            Text(
              text =
                "${settings.frictionTargetApps.size} target app(s)$timingLabel • ${settings.frictionWaitSeconds}s pause • ${settings.frictionCooldownMinutes}m pass",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          OutlinedButton(
            onClick = onOpenGuardTab,
            shape = RoundedCornerShape(12.dp),
          ) {
            Text("Open")
          }
        }
      }
    }

    item(key = "sw_guard_boot") {
      SwitchRowItem(
        title = "Auto-Start on Boot",
        subtitle = "Resume Net Guard automatically after reboot if enabled",
        checked = firewallUiState.autoStartOnBoot,
        onCheckedChange = onSetAutoStartOnBoot,
      )
    }

    item(key = "sw_guard_system_apps") {
      SwitchRowItem(
        title = "Show System Apps",
        subtitle = "Display system and carrier packages in the Guard firewall list",
        checked = firewallUiState.showSystemApps,
        onCheckedChange = onSetShowSystemApps,
      )
    }

    item(key = "row_guard_bg_settings") {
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
          OutlinedButton(
            onClick = onOpenBackgroundSettings,
            shape = RoundedCornerShape(12.dp),
          ) {
            Text("Open")
          }
        }
      }
    }

    if (firewallUiState.backgroundCardDismissed) {
      item(key = "row_guard_reshow_banner") {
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
            OutlinedButton(
              onClick = onShowBackgroundCard,
              shape = RoundedCornerShape(12.dp),
            ) {
              Text("Show")
            }
          }
        }
      }
    }

    item(key = "hdr_retention") { SectionHeader("History & Privacy Retention") }

    items(RetentionPolicy.entries, key = { "ret_${it.name}" }) { policy ->
      RadioRowItem(
        label = policy.label,
        selected = settings.retentionPolicy == policy,
        onClick = { onSetRetention(policy) },
      )
    }

    item(key = "btn_clear_history") {
      Spacer(Modifier.height(2.dp))
      Button(
        onClick = onClearHistory,
        shape = RoundedCornerShape(16.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(
          imageVector = Icons.Rounded.DeleteSweep,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text("Clear All Saved History", fontWeight = FontWeight.SemiBold)
      }
    }

    item(key = "hdr_security") {
      SectionHeader("Security Hardening Active", Icons.Rounded.VerifiedUser)
    }

    item(key = "security_card") {
      GlassCard(
        cornerRadius = 18.dp,
        highlighted = true,
        highlightColor = dim.readyGreen,
        contentPadding = PaddingValues(14.dp),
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
                    .padding(top = 6.dp)
                    .size(6.dp)
                    .clip(CircleShape)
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

    item(key = "hdr_help_faq") {
      SectionHeader("Help & FAQ", Icons.AutoMirrored.Rounded.HelpOutline)
    }

    item(key = "row_open_faq") {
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
              "Answers on free API keys, Net Guard VPN, games & Restricted Settings",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          OutlinedButton(onClick = onOpenFaq, shape = RoundedCornerShape(12.dp)) {
            Text("Open")
          }
        }
      }
    }

    item(key = "row_open_key_tutorial") {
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
    }

    item(key = "btn_legal_info") {
      Spacer(Modifier.height(4.dp))
      OutlinedButton(
        onClick = onOpenLegalDialog,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(
          imageVector = Icons.Rounded.Gavel,
          contentDescription = null,
          modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text("Terms, Privacy Policy & License")
      }
    }

    item(key = "app_version_footer") {
      val frictionLabel =
        if (settings.frictionEnabled) "${settings.frictionTargetApps.size} apps" else "Off"
      Text(
        text =
          "DIM v${BuildConfig.VERSION_NAME} • Guard: ${if (firewallUiState.isFirewallActive) "Active" else "Off"} • Friction: $frictionLabel • Accessibility: ${if (accessibilityConnected) "Connected" else "Waiting"}",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
      )
    }

    if (diagnostics.isNotEmpty()) {
      item(key = "hdr_diag") { SectionHeader("Overlay Diagnostics (Local Only)") }
      itemsIndexed(
        diagnostics.takeLast(8).reversed(),
        key = { idx, line -> "diag_${idx}_$line" },
      ) { _, line ->
        Text(
          text = line,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
        )
      }
    }

    item(key = "bottom_pad") { Spacer(Modifier.height(4.dp)) }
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
                .size(7.dp)
                .clip(CircleShape)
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
