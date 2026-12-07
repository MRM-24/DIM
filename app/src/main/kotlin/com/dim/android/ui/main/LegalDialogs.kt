package com.dim.android.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dim.android.ui.theme.DimBackdrop
import com.dim.android.ui.theme.GlassCard
import com.dim.android.ui.theme.GlassDialogSurface
import com.dim.android.ui.theme.StatusPill
import com.dim.android.ui.theme.dimColors

private val ConsentBottomBarBg =
  Brush.verticalGradient(
    colors = listOf(Color(0xEB101420), Color(0xF8090A0F)),
  )

@Composable
fun TermsConsentScreen(
  onAccept: () -> Unit,
  onOpenRestrictedHelp: () -> Unit,
) {
  val scrollState = rememberScrollState()
  var hasScrolledToEnd by rememberSaveable { mutableStateOf(false) }
  var acknowledged by rememberSaveable { mutableStateOf(false) }
  val dim = MaterialTheme.dimColors

  val reachedEnd by remember {
    derivedStateOf {
      scrollState.maxValue == 0 || scrollState.value >= scrollState.maxValue - 24
    }
  }
  LaunchedEffect(reachedEnd) {
    if (reachedEnd) {
      hasScrolledToEnd = true
    }
  }

  DimBackdrop {
    Scaffold(
      containerColor = Color.Transparent,
      bottomBar = {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .background(ConsentBottomBarBg)
              .navigationBarsPadding(),
        ) {
          HorizontalDivider(color = dim.cardBorderSubtle)
          LinearProgressIndicator(
            progress = {
              val max = scrollState.maxValue
              when {
                hasScrolledToEnd -> 1f
                max <= 0 || max == Int.MAX_VALUE -> 0f
                else -> (scrollState.value.toFloat() / max.toFloat()).coerceIn(0f, 1f)
              }
            },
            modifier = Modifier.fillMaxWidth().height(3.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
          )
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            ScrollStatusIndicator(hasScrolledToEnd = hasScrolledToEnd)

            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable(enabled = hasScrolledToEnd) { acknowledged = !acknowledged }
                  .padding(vertical = 4.dp, horizontal = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Checkbox(
                checked = acknowledged,
                onCheckedChange = { checked ->
                  if (hasScrolledToEnd) acknowledged = checked
                },
                enabled = hasScrolledToEnd,
              )
              Text(
                text =
                  "I acknowledge that I have read, understood, and agree to the Terms & Conditions, Privacy Policy, and GNU GPL v3.0 License.",
                style = MaterialTheme.typography.bodySmall,
                color =
                  MaterialTheme.colorScheme.onSurface.copy(
                    alpha = if (hasScrolledToEnd) 1f else 0.55f,
                  ),
                modifier = Modifier.weight(1f),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = onOpenRestrictedHelp,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
              ) {
                Text("Restricted Help")
              }
              Button(
                onClick = onAccept,
                enabled = hasScrolledToEnd && acknowledged,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
              ) {
                Text("Proceed")
              }
            }
          }
        }
      },
    ) { padding ->
      Column(
        modifier =
          Modifier.fillMaxSize()
            .statusBarsPadding()
            .padding(padding)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        ConsentHeroHeader()

        LegalSectionCard(
          title = "1. Release v2.0, Open Source License & Attribution",
          body =
            "• DIM v2.0 (com.dim.android) is an open-source Android voice dictation, Room Studio, Voice Triggers, Mindful App Friction, Daily App Time Limits, Digital Wellbeing & Resist Streaks, and Net Guard privacy suite under Copyright (c) 2026 MRM-24 (repository: https://github.com/MRM-24/DIM).\n" +
              "• Licensed under the GNU General Public License v3.0 (GPL-3.0). Installing DIM v2.0 over DIM v1.0 upgrades seamlessly in place while preserving your encrypted API keys, history, triggers, firewall rules, recordings, and streaks.\n" +
              "• You are free to audit, build, modify, and share the source code under GPL-3.0. Anyone copying, forking, repackaging, or redistributing this app or code MUST retain copyright notices and attribution to MRM-24, preserve the repository link (https://github.com/MRM-24/DIM), document changes, and distribute modifications under GPL-3.0 with Corresponding Source.",
        )

        LegalSectionCard(
          title = "2. Zero Backend, Zero Telemetry & Zero Cookies",
          body =
            "• No Developer Servers: The author (MRM-24) operates no backend servers, no remote VPN relays, no cloud storage, and no user accounts.\n" +
              "• Zero Data Collection: MRM-24 never receives, inspects, logs, or accesses your voice recordings, room transcripts, voice triggers, daily app usage times, wellbeing streak stats, firewall rules, network packets, IP addresses, or personal data.\n" +
              "• Zero Trackers or Cookies: There are no advertising SDKs, analytics trackers, crash-reporting telemetry, background refresh workers, or tracking cookies.\n" +
              "• Data Controller Status (EU/EEA/UK GDPR & International): Because MRM-24 collects and stores zero personal data on any server, MRM-24 does not act as a central data controller processing your data.",
        )

        LegalSectionCard(
          title = "3. Direct BYOK Dictation, Room Studio, Voice Triggers & GDPR Rights",
          body =
            "• Direct Bring-Your-Own-Key (BYOK): Only when you actively start dictation, trigger an AI formatting/draft request, transcribe/diarize a Room Studio recording, reformat a note, or manually tap 'AI Refresh Deck' are relevant audio/text inputs sent directly from your device over TLS-encrypted HTTPS/WSS (cleartext disabled) to your chosen provider—Google Gemini (generativelanguage.googleapis.com), Groq (api.groq.com), or OpenAI (api.openai.com)—using your own API key.\n" +
              "• Room Studio Long Audio & Gemini Files Cleanup: Local room recordings are saved on-device as standard .m4a files, while transcripts, speaker labels, and recording index metadata (`recordings_meta`) are encrypted locally via Android Keystore (AES-256-GCM). For Gemini recordings over 4 MB, audio is uploaded temporarily to the Gemini Files API solely for transcription/diarization and deleted immediately in a guaranteed cleanup block once finished.\n" +
              "• External Processor Clarity: Your chosen AI provider is the external processor (or third-party controller) governed strictly by your own API account agreement, DPA, and privacy policy with that provider.\n" +
              "• On-Device Security: API keys, saved dictation history, and Room Studio metadata are encrypted locally via Android Keystore (AES-256-GCM). FLAG_SECURE blocks screenshots on the API key dialog, sensitive internal services are unexported, anti-tapjacking touch filtering is enabled, and cloud/ADB backups are disabled (allowBackup=false).\n" +
              "• Your Rights & Control: You control local retention (Don't Save, 24 Hours, 7 Days, or Forever), can delete individual dictation or recording items or wipe all history (Settings → Clear All Saved History), clear triggers/prompts/firewall rules anytime, revoke system permissions, or uninstall to remove all local data and Keystore keys.\n" +
              "• Age Eligibility: You must be 16+ in the EEA/UK (or have verifiable parental consent where allowed by local law) and 13+ elsewhere (with guardian consent where required by local law and provider API terms).",
        )

        LegalSectionCard(
          title = "4. Local Net Guard Firewall, Daily App Time Limits & Wellbeing Streaks",
          body =
            "• On-Device Packet Sink & Timed Auto-Unlock (Net Guard): DIM Net Guard uses Android's VpnService (BIND_VPN_SERVICE) solely to drop packets from apps you block on Wi-Fi or Mobile Data locally in memory—with zero remote VPN servers, zero packet payload inspection/logging, and zero IP masking. Per-app or bulk temporary block timers (`15m`–`24h` / custom `1–1440m`) store unlock timestamps locally and schedule wakeups via `AlarmManager.setAndAllowWhileIdle` while active so expired blocks unlock automatically in Doze without extra permissions. Android permits only one active VPN app at a time.\n" +
              "• Mandatory Self-Bypass: DIM automatically excludes its own package (com.dim.android) from Net Guard blocklists so BYOK dictation and Room Studio traffic bypass cleanly while Net Guard is active.\n" +
              "• Mindful App-Launch Friction & Daily Time Limits (Local Only): When enabled in Guard → App Friction, DIM's Accessibility service checks ONLY the active foreground window's `packageName` locally against your chosen apps—reading zero screen text, UI contents, notifications, or browsing history, with zero background WorkManager tasks. You may keep 0m (always ask on open) or configure daily free minutes (`friction_app_daily_limits`, 1–720m/day) with automatic mid-session limit checks. Local session timing (`dim_daily_app_usage`) pauses immediately on screen-off (`ACTION_SCREEN_OFF`) and resets daily at midnight; if you optionally grant Usage Access (`PACKAGE_USAGE_STATS`), DIM queries Android's UsageEvents locally ONLY for your friction-selected apps for system-wide parity and never transmits usage logs off-device.\n" +
              "• Digital Wellbeing & Resist Streaks (Local Only): DIM records resisted vs. proceeded counts, resist streaks, per-app breakdowns, and rough time-reclaimed estimates solely on-device (`dim_friction_wellbeing`), rolling over Weekly (Monday) or Monthly (1st of month) with a manual Reset option.\n" +
              "• Best-Effort Focus & Firewall Aid: App Friction, Daily Time Limits, and Wellbeing Streaks are self-directed focus tools (not medical/clinical tools, parental controls, MDM, or tamper-proof locks); firewall enforcement depends on Android OS/OEM battery policies.",
        )

        LegalSectionCard(
          title = "5. Permissions & Multi-Party Recording Laws",
          body =
            "• Microphone (RECORD_AUDIO + FOREGROUND_SERVICE_MICROPHONE): Active strictly while you dictate or actively record in Room Studio.\n" +
              "• Accessibility (BIND_ACCESSIBILITY_SERVICE): Inspects only non-password focused text fields (isPassword strictly ignored) for dictation and foreground `packageName` only for Mindful Friction & Daily Time Limits; inserts via ACTION_SET_TEXT first (EXTRA_IS_SENSITIVE clipboard fallback restoring/clearing prior contents when needed; incognito IME skips history/clipboard). Display Over Other Apps (SYSTEM_ALERT_WINDOW) is optional.\n" +
              "• Optional Usage Access (PACKAGE_USAGE_STATS): Optional permission that stays unused unless granted; queried locally strictly for apps you select under Guard → App Friction to match exact daily system usage, falling back seamlessly to DIM's local Accessibility foreground timer when not granted.\n" +
              "• Net Guard & System Permissions: BIND_VPN_SERVICE + FOREGROUND_SERVICE_SPECIAL_USE + ACCESS_NETWORK_STATE power the local firewall; QUERY_ALL_PACKAGES displays installed apps locally for Net Guard, App Friction, and Overlay filters; RECEIVE_BOOT_COMPLETED resumes Net Guard on reboot only if enabled; REQUEST_IGNORE_BATTERY_OPTIMIZATIONS helps prevent OEM background kills; POST_NOTIFICATIONS displays required foreground service status.\n" +
              "• Lawful & All-Party Recording Consent: You MUST obtain explicit consent from every participant whenever required by local/state/national wiretapping, privacy, or workplace recording laws before recording conversations in Room Studio or enabling Speaker Diarization.",
        )

        LegalSectionCard(
          title = "6. Anti-Cheat & Competitive Game Overlay Risk Warning",
          body =
            "• Competitive online mobile games—including PUBG Mobile, BGMI, Call of Duty Mobile (CODM), and Free Fire—run anti-cheat engines that may flag floating screen overlays or active Accessibility services regardless of intent.\n" +
              "• Before launching games, open Settings → Floating Mic Bubble → Per-App Overlay Filter → Exclude All Detected Games (or switch to Only Selected Apps allowlist mode), or turn off Floating Mic.\n" +
              "• MRM-24 is not responsible or liable for any third-party game or app warnings, suspensions, or account bans.",
        )

        LegalSectionCard(
          title = "7. Android 13+ Restricted Settings (Sideloaded APKs)",
          body =
            "• Android 13+ and compatible OEM systems mark sideloaded APKs installed outside Google Play as 'Restricted' for Accessibility and Overlay permissions by default.\n" +
              "• This is a standard Android OS security safeguard. Tap 'Restricted Help' below for exact App Info unlock steps, or audit the full source code under GPL-3.0.",
        )

        LegalSectionCard(
          title = "8. Warranty Disclaimer, Liability Limit, BYOK Billing & Severability",
          body =
            "• Open-Source 'AS IS' Disclaimer: Provided 'AS IS' and 'AS AVAILABLE' without express, implied, or statutory warranties (including accuracy of AI transcription or completeness of local firewall blocking). Always review dictated text before sending.\n" +
              "• Maximum Limitation of Liability: DIM is free, personal open-source software. To the maximum extent permitted by applicable law, MRM-24 and contributors shall not be liable for any direct, indirect, incidental, special, consequential, or punitive damages, lost data, API charges, compromised keys, disrupted network connectivity, or third-party account bans.\n" +
              "• BYOK Billing & Indemnification: You are solely responsible for safeguarding your API keys and paying any API fees from Google, Groq, or OpenAI, and you agree to indemnify MRM-24 for unlawful recording, misuse, or rule violations.\n" +
              "• Severability & Updates: Unenforceable clauses are severed without affecting remaining terms. Future updates may increment the terms version and ask for renewed consent.",
        )

        GlassCard(
          cornerRadius = 14.dp,
          highlighted = true,
          highlightColor = dim.accentGold,
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Shield,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "End of Terms, Privacy Policy & GNU GPL v3.0 Summary (DIM v2.0)",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }

        Spacer(Modifier.height(6.dp))
      }
    }
  }
}

@Composable
private fun ConsentHeroHeader() {
  val dim = MaterialTheme.dimColors
  GlassCard(
    cornerRadius = 20.dp,
    highlighted = true,
    highlightColor = dim.accentGold,
    contentPadding = PaddingValues(16.dp),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      StatusPill(
        text = "DIM v2.0 • GNU GPL v3.0",
        accentColor = dim.accentGoldBright,
        containerColor = dim.warningContainer,
        borderColor = dim.warningBorder,
        showDot = true,
      )
      Text(
        text = "Terms, Privacy & Safety Consent",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text =
          "Please read the full Terms & Conditions, Privacy Policy, Net Guard disclosures, and open-source license below before proceeding.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun ScrollStatusIndicator(hasScrolledToEnd: Boolean) {
  val dim = MaterialTheme.dimColors
  val containerColor =
    if (hasScrolledToEnd) dim.readyContainer else dim.warningContainer
  val contentColor =
    if (hasScrolledToEnd) dim.readyGreen else dim.accentGoldBright
  val borderColor =
    if (hasScrolledToEnd) dim.readyBorder else dim.warningBorder

  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(containerColor)
        .border(1.dp, borderColor, RoundedCornerShape(12.dp))
        .padding(horizontal = 12.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(
      imageVector =
        if (hasScrolledToEnd) Icons.Default.CheckCircle else Icons.Default.ArrowDownward,
      contentDescription = null,
      tint = contentColor,
      modifier = Modifier.size(18.dp),
    )
    Text(
      text =
        if (hasScrolledToEnd) {
          "End of document reached"
        } else {
          "Scroll to the bottom to read everything and unlock acknowledgment"
        },
      style = MaterialTheme.typography.labelMedium,
      color = contentColor,
      fontWeight = FontWeight.SemiBold,
    )
  }
}

@Composable
fun LegalInfoDialog(onDismiss: () -> Unit) {
  var tab by remember { mutableIntStateOf(0) }
  val contentScroll = rememberScrollState()
  val dim = MaterialTheme.dimColors

  LaunchedEffect(tab) {
    contentScroll.scrollTo(0)
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    GlassDialogSurface(
      modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.86f),
      cornerRadius = 24.dp,
    ) {
      Column(modifier = Modifier.fillMaxSize().padding(18.dp)) {
        Text(
          text = "Terms, Privacy & License",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "DIM v2.0 • com.dim.android • MRM-24",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Terms") })
          FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Privacy") })
          FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("License") })
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = dim.cardBorderSubtle)

        Column(
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              .verticalScroll(contentScroll)
              .padding(vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          when (tab) {
            0 -> {
              Text(
                "Terms & Conditions (DIM v2.0)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text =
                  "1. Acceptance & Open Source: Using DIM v2.0 (com.dim.android) constitutes acceptance of these Terms, the Privacy Policy, and GNU GPL v3.0 (Copyright (c) 2026 MRM-24, repository: https://github.com/MRM-24/DIM). Installing v2.0 over v1.0 updates seamlessly in place while preserving local encrypted settings, keys, and data.\n\n" +
                    "2. BYOK API Billing & Key Responsibility: You provide your own Google Gemini, Groq, or OpenAI API keys. All token/audio charges, quotas, rate limits, and key security are solely your responsibility under your agreement with your chosen provider.\n\n" +
                    "3. Local Net Guard Timed Auto-Unlock, Daily Time Limits & Wellbeing Streaks: Net Guard uses Android's VpnService locally as an on-device packet sink (no remote VPN server, no IP masking; only one active VPN slot per device), with per-app/bulk auto-unlock timers stored locally and scheduled via `AlarmManager.setAndAllowWhileIdle` while active (requiring zero extra permissions). Mindful App-Launch Friction checks only foreground `packageName` locally via Accessibility; Daily App Time Limits enforce user-configured daily allowances (`Always 0m` or `1–720m/day`) via local foreground timer (`dim_daily_app_usage`, paused on `ACTION_SCREEN_OFF`, reset at midnight) or optional Usage Access (`PACKAGE_USAGE_STATS`) queried strictly on-device for selected apps; Digital Wellbeing & Resist Streaks (`dim_friction_wellbeing`) auto-reset Weekly/Monthly as self-directed focus tools (not medical advice or tamper-proof locks). DIM excludes itself from Net Guard blocklists.\n\n" +
                    "4. Multi-Party Recording & International Laws: Users worldwide must obtain explicit all-party/two-party consent before recording conversations in Room Studio or using Speaker Diarization wherever required by law, comply with telecom/privacy/cyber laws, and follow third-party app rules.\n\n" +
                    "5. Anti-Cheat & Game Overlay Risk Warning: Competitive games (PUBG Mobile, BGMI, CODM, Free Fire) may flag overlays or Accessibility services. Exclude all games via Settings → Per-App Overlay Filter → Exclude All Detected Games before playing. MRM-24 is not liable for third-party account penalties.\n\n" +
                    "6. Age Eligibility: 16+ in EEA/UK (or parental consent where permitted); 13+ elsewhere (subject to local law and API provider terms).\n\n" +
                    "7. 'AS IS' Warranty Disclaimer, Liability Limit & Indemnification: Provided 'AS IS' without warranty of any kind. To the maximum extent permitted by law, MRM-24 is not liable for any damages, and you agree to indemnify MRM-24 for misuse, firewall rules, or unlawful recording. Unenforceable clauses are severed without affecting remaining terms.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            1 -> {
              Text(
                "Privacy Policy (DIM v2.0)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text =
                  "• Zero Backend, Zero Remote VPN, Zero Telemetry: MRM-24 operates no servers, stores no recordings/logs/personal data, inspects zero firewall packets, runs no analytics, ads, or background refresh workers, uses no cookies, and does not act as a central data controller.\n\n" +
                    "• Direct BYOK Processing (GDPR & International): Audio and optional custom vocabulary/prompts/triggers are sent directly from your device over TLS-encrypted HTTPS/WSS (cleartextTrafficPermitted=false) only to your chosen provider (generativelanguage.googleapis.com, api.groq.com, or api.openai.com) using your own API key.\n\n" +
                    "• Room Studio Audio & Temp File Cleanup: Local room recordings are stored as .m4a files on-device with AES-256-GCM encrypted metadata (`recordings_meta`). Gemini recordings over 4 MB uploaded to the Files API are deleted immediately in a `finally` cleanup block after transcription.\n\n" +
                    "• Local VpnService Packet Sink, Timed Auto-Unlock & Daily Time Limits: Net Guard drops blocked apps in memory using local firewall rules (`wifi_unlock_at_json` / `mobile_unlock_at_json` for timed auto-unlocks scheduled via `AlarmManager.setAndAllowWhileIdle`) and excludes `com.dim.android`. Mindful App Friction evaluates ONLY foreground `event.packageName` locally via Accessibility (zero screen text inspection, zero network requests unless you manually tap AI Refresh Deck). Daily App Time Limits persist local foreground time in `dim_daily_app_usage` (paused on `ACTION_SCREEN_OFF`, reset at midnight); if optional Usage Access (`PACKAGE_USAGE_STATS`) is granted, DIM queries system usage events strictly locally ONLY for your friction-selected apps. Resist Streaks persist locally in `dim_friction_wellbeing` with automatic Weekly (Monday) or Monthly (1st-of-month) resets.\n\n" +
                    "• On-Device Security Controls: API keys, dictation history (`dictation_history.db`), and Room Studio metadata are encrypted via Android Keystore (AES-256-GCM); FLAG_SECURE blocks screenshots on the API key dialog; sensitive internal services are unexported; error messages strip API keys/URLs; anti-tapjacking touch filtering is active; and cloud/ADB backups are disabled (allowBackup=false).\n\n" +
                    "• Permissions Boundaries: Microphone (`RECORD_AUDIO`) runs only while dictating or recording in Room Studio. Accessibility inspects only non-password focused text fields (`isPassword` ignored) and foreground `packageName`, inserting via `ACTION_SET_TEXT` first (`EXTRA_IS_SENSITIVE` clipboard fallback when needed; incognito IME skips history/clipboard). Optional `PACKAGE_USAGE_STATS` stays unused unless enabled and applies only to friction-selected apps. `QUERY_ALL_PACKAGES` populates Net Guard, App Friction, and Overlay app lists locally; `RECEIVE_BOOT_COMPLETED` resumes Net Guard on reboot only if enabled.\n\n" +
                    "• Your Rights & Retention Controls: Choose Don't Save, 24 Hours, 7 Days, or Forever retention; delete individual notes/recordings or clear all history; reset firewall rules, voice triggers, or API keys anytime; revoke permissions; or uninstall to wipe all local data and Keystore keys.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            else -> {
              Text(
                "GNU General Public License v3.0 (GPL-3.0)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text =
                  "DIM v2.0 (com.dim.android)\n" +
                    "Copyright (c) 2026 MRM-24\n" +
                    "Repository: https://github.com/MRM-24/DIM\n\n" +
                    "This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.\n\n" +
                    "Mandatory Attribution & Copyleft:\n" +
                    "• Appropriate copyright notices and attribution crediting MRM-24 and linking to https://github.com/MRM-24/DIM must remain intact in all copies, forks, and derivative works.\n" +
                    "• Modified builds must clearly state changes made with dates and must be licensed under GPL-3.0 with full Corresponding Source made available.\n" +
                    "• Distributed 'AS IS' without warranty (GPL-3.0 Sections 15–17).\n\n" +
                    "See the LICENSE and NOTICE files in the repository for full legal text.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          Button(onClick = onDismiss, shape = RoundedCornerShape(14.dp)) { Text("Close") }
        }
      }
    }
  }
}

@Composable
fun RestrictedSettingsHelpDialog(
  onDismiss: () -> Unit,
  onOpenAppInfo: () -> Unit,
) {
  val dim = MaterialTheme.dimColors
  Dialog(onDismissRequest = onDismiss) {
    GlassDialogSurface(
      modifier = Modifier.fillMaxWidth(),
      cornerRadius = 24.dp,
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Android 13+ Restricted Settings",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text =
              "On Android 13+ and custom OEM builds, APKs installed outside Google Play have Accessibility and Overlay locked under 'Restricted setting' by default — even when open-source and safe.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          HorizontalDivider(color = dim.cardBorderSubtle)
          Text(
            text =
              "How to unlock cleanly:\n" +
                "1. Note: 'Overlay Fallback' is OPTIONAL. If you enable Accessibility (or use Voice Keyboard), you do NOT need to grant Display Over Other Apps.\n" +
                "2. Tap 'Open App Info' below.\n" +
                "3. Tap the three-dot menu (⋮) at top-right of App Info.\n" +
                "4. Tap 'Allow restricted settings' and verify with fingerprint/PIN.\n" +
                "5. Return here and enable Accessibility Service.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onDismiss) { Text("Close") }
          Spacer(Modifier.size(8.dp))
          Button(onClick = onOpenAppInfo, shape = RoundedCornerShape(14.dp)) {
            Text("Open App Info")
          }
        }
      }
    }
  }
}

@Composable
private fun LegalSectionCard(title: String, body: String) {
  GlassCard(
    cornerRadius = 18.dp,
    contentPadding = PaddingValues(14.dp),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.SemiBold,
    )
    Spacer(Modifier.height(6.dp))
    Text(
      text = body,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
