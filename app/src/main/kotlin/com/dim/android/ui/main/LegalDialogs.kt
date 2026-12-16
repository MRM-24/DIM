package com.dim.android.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dim.android.R
import com.dim.android.ui.theme.DimBackdrop
import com.dim.android.ui.theme.GlassCard
import com.dim.android.ui.theme.GlassDialogSurface
import com.dim.android.ui.theme.dimColors

private data class LegalTopic(
  val title: String,
  val summary: String,
  val body: String,
)

private val CONSENT_TOPICS =
  listOf(
    LegalTopic(
      title = "1. Open Source License & Attribution",
      summary = "DIM v3.0 (com.dim.android) · GNU GPL v3.0 · Copyright (c) 2026 MRM-24",
      body =
        "• DIM v3.0 (com.dim.android) is an open-source Android voice dictation, Room Studio, Voice Triggers, Mindful App Friction, Daily App Time Limits, Digital Wellbeing & Resist Streaks, Net Guard firewall, and Market Watch (Dhaka retail price tracker) suite under Copyright (c) 2026 MRM-24 (https://github.com/MRM-24/DIM).\n" +
          "• Licensed under GNU GPL v3.0. Upgrading in place preserves your encrypted API keys, history, triggers, firewall rules, recordings, and streaks.\n" +
          "• Copies, forks, or redistributions must retain MRM-24 attribution, preserve the repository link, document changes, and share Corresponding Source under GPL-3.0.",
    ),
    LegalTopic(
      title = "2. Zero Backend & Zero Telemetry",
      summary = "No developer servers, no trackers, no ads, no cookies",
      body =
        "• No Developer Servers: MRM-24 operates no backend servers, remote VPN relays, cloud storage, or user accounts.\n" +
          "• Zero Data Collection: MRM-24 never receives, inspects, logs, or accesses your recordings, transcripts, triggers, daily app timers, wellbeing streaks, firewall rules, network packets, or personal data.\n" +
          "• Zero Trackers or Cookies: No ad SDKs, analytics, crash telemetry, background polling workers, or cookies.",
    ),
    LegalTopic(
      title = "3. Direct BYOK AI & Encrypted Storage",
      summary = "Your own Gemini, Groq, or OpenAI key · AES-256-GCM on-device",
      body =
        "• Direct Bring-Your-Own-Key (BYOK): Only when you actively dictate, reformat, transcribe/diarize a Studio recording, or tap AI Refresh Deck are inputs sent directly over TLS HTTPS/WSS to your chosen provider (Google Gemini, Groq, or OpenAI) using your own API key.\n" +
          "• Room Studio Files Cleanup: Local recordings save as .m4a files with Keystore AES-256-GCM encrypted metadata. Gemini recordings >4 MB uploaded temporarily to the Files API are deleted immediately after transcription.\n" +
          "• On-Device Security: API keys, history, and Studio metadata are encrypted via Android Keystore (AES-256-GCM); FLAG_SECURE blocks screenshots on the API key dialog; anti-tapjacking (filterTouchesWhenObscured + Android 12+ setHideOverlayWindows), allowTaskReparenting=false, strict HTTPS-only CATEGORY_BROWSABLE URL validation, system-CA-only TLS (usesCleartextTraffic=false, followSslRedirects=false), FLAG_IMMUTABLE PendingIntents, and strict backup/audio import size caps protect against third-party app abuse; cloud/ADB backups are disabled (allowBackup=false).\n" +
          "• Age Eligibility: 16+ in EEA/UK (or verifiable parental consent); 13+ elsewhere (with guardian consent where required).",
    ),
    LegalTopic(
      title = "4. Net Guard, Daily Limits & Wellbeing Streaks",
      summary = "100% on-device VpnService packet sink & local focus timers",
      body =
        "• Net Guard Packet Sink: Uses Android VpnService locally to drop packets from blocked apps in memory—zero remote VPN servers, zero packet inspection, zero IP masking. Timed auto-unlocks schedule locally via AlarmManager.setAndAllowWhileIdle. DIM excludes itself from blocklists.\n" +
          "• App Friction & Daily Limits: Checks only the foreground window packageName locally via Accessibility (zero screen text inspection). Local session timing pauses on screen-off and resets at midnight; optional Usage Access (PACKAGE_USAGE_STATS) queries OS daily usage locally only for friction-selected apps.\n" +
          "• Best-Effort Focus Aid: Self-directed focus tools, not medical advice, parental controls, or tamper-proof locks.",
    ),
    LegalTopic(
      title = "5. Market Watch (Public TCB Sync & Cache)",
      summary = "Manual HTTPS sync from tcb.gov.bd · Informational estimates only",
      body =
        "• Manual Public Fetch Only: Works offline out of the box with a 80-item Dhaka baseline (vegetables, leafy greens, fruits, spices, plus fish, mutton, beef & poultry). Only when you tap Sync Live does DIM fetch public TCB daily retail market reports (.xlsx) over HTTPS from tcb.gov.bd—sending zero personal data, device IDs, or API keys.\n" +
          "• Local Offline Cache: Synced prices, timestamps, and your Shopping List stay strictly on-device in DataStore (`dim_market_watch`).\n" +
          "• Informational Estimates: Prices, trends, and Fair Price ratings are Dhaka retail reference ranges; actual bazaar prices vary by stall, grade, and time of day.",
    ),
    LegalTopic(
      title = "6. Permissions & Recording Consent Laws",
      summary = "Microphone, Accessibility, VPN & all-party recording compliance",
      body =
        "• Microphone (RECORD_AUDIO): Active strictly while dictating or recording in Room Studio.\n" +
          "• Accessibility (BIND_ACCESSIBILITY_SERVICE): Inspects only non-password focused text fields for dictation and foreground packageName for App Friction. Overlay Fallback (SYSTEM_ALERT_WINDOW) is optional.\n" +
          "• System Permissions: BIND_VPN_SERVICE powers Net Guard; QUERY_ALL_PACKAGES lists installed apps locally for Firewall/Friction/Overlay filters; RECEIVE_BOOT_COMPLETED resumes Net Guard only on OS-protected BOOT_COMPLETED / MY_PACKAGE_REPLACED broadcasts when enabled.\n" +
          "• Lawful Recording Consent: You must obtain explicit consent from every participant wherever required by local/national wiretapping or privacy laws before recording or diarizing conversations.",
    ),
    LegalTopic(
      title = "7. Gaming Anti-Cheat & Android 13+ Sideloading",
      summary = "Exclude competitive games before playing · Standard Restricted unlock",
      body =
        "• Competitive Games: PUBG Mobile, BGMI, CODM, and Free Fire anti-cheat systems may flag overlays or Accessibility. Use Settings → Floating Mic Bubble → Per-App Overlay Filter → Exclude All Detected Games before playing.\n" +
          "• Android 13+ Restricted Settings: Sideloaded APKs outside Google Play require a one-time unlock in App Info → ⋮ → Allow restricted settings. Tap 'Restricted Help' below for exact steps.",
    ),
    LegalTopic(
      title = "8. Warranty Disclaimer & Liability Limit",
      summary = "Provided 'AS IS' · You manage your own BYOK API billing",
      body =
        "• Provided 'AS IS' and 'AS AVAILABLE' without warranty of any kind (including transcription accuracy, price accuracy, or firewall completeness). Always review dictated text before sending.\n" +
          "• To the maximum extent permitted by law, MRM-24 and contributors are not liable for any direct, indirect, incidental, or consequential damages, API fees, lost data, or third-party account penalties.\n" +
          "• Unenforceable clauses are severed without affecting remaining terms.",
    ),
  )

@Composable
fun TermsConsentScreen(
  onAccept: () -> Unit,
  onOpenRestrictedHelp: () -> Unit,
) {
  val scrollState = rememberScrollState()
  var acknowledged by rememberSaveable { mutableStateOf(false) }
  var expandedIndices by remember { mutableStateOf(setOf(0)) }
  val dim = MaterialTheme.dimColors

  val allExpanded = expandedIndices.size == CONSENT_TOPICS.size
  val bottomBarBg =
    if (dim.isGlass) Color(0xF50B0E17)
    else MaterialTheme.colorScheme.surface

  DimBackdrop {
    Scaffold(
      containerColor = Color.Transparent,
      bottomBar = {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .background(bottomBarBg)
              .navigationBarsPadding(),
        ) {
          HorizontalDivider(color = dim.cardBorderSubtle)
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable { acknowledged = !acknowledged }
                  .padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Checkbox(
                checked = acknowledged,
                onCheckedChange = { acknowledged = it },
              )
              Text(
                text =
                  "I have read and agree to the Terms, Privacy Policy, and GNU GPL v3.0 License.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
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
                Text("Restricted Help", maxLines = 1)
              }
              Button(
                onClick = onAccept,
                enabled = acknowledged,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
              ) {
                Text("Continue", fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
      },
    ) { padding ->
      LazyColumn(
        modifier =
          Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(padding)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            ,
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        item {
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
        // Clean Compact Hero Header
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.padding(top = 4.dp),
        ) {
          Image(
            painter = painterResource(id = R.drawable.brand_logo),
            contentDescription = "DIM logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(44.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Welcome to DIM",
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onSurface,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "v3.0 · Terms, Privacy & Open-Source License",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // At-a-Glance Summary Card
        GlassCard(
          cornerRadius = 18.dp,
          contentPadding = PaddingValues(14.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = "AT A GLANCE",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            ConsentHighlightRow(
              icon = Icons.Rounded.Shield,
              title = "Zero developer servers or tracking",
              subtitle = "Everything stays on your device unless you trigger a BYOK AI or TCB sync.",
            )
            ConsentHighlightRow(
              icon = Icons.Rounded.Lock,
              title = "Encrypted on-device storage",
              subtitle = "API keys, history & Studio metadata use Android Keystore AES-256-GCM.",
            )
            ConsentHighlightRow(
              icon = Icons.Rounded.Code,
              title = "100% open source (GNU GPL v3.0)",
              subtitle = "Built by MRM-24 · Auditable at github.com/MRM-24/DIM.",
            )
          }
        }

        // Section Header + Expand/Collapse All
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Full Terms & Disclosures",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = if (allExpanded) "Collapse all" else "Expand all",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier =
              Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                  expandedIndices =
                    if (allExpanded) emptySet()
                    else CONSENT_TOPICS.indices.toSet()
                }
                .padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }

        // Unified Grouped Accordion Card
        GlassCard(
          cornerRadius = 18.dp,
          contentPadding = PaddingValues(0.dp),
        ) {
          CONSENT_TOPICS.forEachIndexed { idx, topic ->
            val expanded = idx in expandedIndices
            Column(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clickable {
                    expandedIndices =
                      if (expanded) expandedIndices - idx else expandedIndices + idx
                  }
                  .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = topic.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = topic.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (expanded) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Icon(
                  imageVector =
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(20.dp),
                )
              }

              AnimatedVisibility(visible = expanded) {
                Text(
                  text = topic.body,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(top = 4.dp),
                )
              }
            }
            if (idx < CONSENT_TOPICS.lastIndex) {
              HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = dim.cardBorderSubtle,
              )
            }
          }
        }

        Spacer(Modifier.height(6.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun ConsentHighlightRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
) {
  Row(
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(32.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.primaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(16.dp),
      )
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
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

  val tabLabels = listOf("Terms", "Privacy", "License")

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    GlassDialogSurface(
      modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.84f),
      cornerRadius = 24.dp,
    ) {
      Column(modifier = Modifier.fillMaxSize().padding(18.dp)) {
        Text(
          text = "Legal & Privacy",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "DIM v3.0 · com.dim.android · MRM-24",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))

        // Clean Segmented Switcher
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(MaterialTheme.colorScheme.surfaceContainerHigh)
              .padding(3.dp),
          horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          tabLabels.forEachIndexed { idx, label ->
            val selected = tab == idx
            Box(
              modifier =
                Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(11.dp))
                  .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else Color.Transparent,
                  )
                  .clickable { tab = idx }
                  .padding(vertical = 8.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color =
                  if (selected) MaterialTheme.colorScheme.onPrimary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        Spacer(Modifier.height(10.dp))

        Column(
          modifier =
            Modifier
              .weight(1f)
              .fillMaxWidth()
              .verticalScroll(contentScroll),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          when (tab) {
            0 -> {
              LegalDialogCard(
                "Acceptance & Open Source",
                "Using DIM v3.0 (com.dim.android) constitutes acceptance of these Terms, the Privacy Policy, and GNU GPL v3.0 (Copyright (c) 2026 MRM-24, github.com/MRM-24/DIM).",
              )
              LegalDialogCard(
                "BYOK API Keys & Billing",
                "You supply your own Google Gemini, Groq, or OpenAI API keys. All usage fees, quotas, rate limits, and key security are solely your responsibility under your provider agreement.",
              )
              LegalDialogCard(
                "Net Guard, Daily Limits & Streaks",
                "Net Guard uses Android VpnService locally as an on-device packet sink (no remote VPN server, no IP masking; 1 active VPN slot per device) with local Doze-safe auto-unlock timers. App Friction and Daily Limits run strictly on-device as self-directed focus tools.",
              )
              LegalDialogCard(
                "Market Watch Estimates",
                "Market Watch displays informational Dhaka retail price ranges (BDT ৳) from a built-in baseline and optional manual HTTPS fetches of public TCB (tcb.gov.bd) reports. Actual bazaar prices vary; no accuracy warranty is made.",
              )
              LegalDialogCard(
                "Recording Consent & Gaming Safety",
                "Obtain all-party consent before recording conversations where required by law. Exclude competitive games (PUBG, BGMI, CODM, Free Fire) in Settings → Per-App Overlay Filter before playing. Provided 'AS IS' without warranty.",
              )
            }
            1 -> {
              LegalDialogCard(
                "Zero Backend & Zero Telemetry",
                "MRM-24 operates no servers, stores no recordings or personal data, inspects zero firewall packets, runs no ads, analytics, or background polling workers, and sets zero cookies.",
              )
              LegalDialogCard(
                "Direct BYOK Processing",
                "Audio and optional vocabulary/prompts travel directly over TLS HTTPS/WSS to your chosen provider (Gemini, Groq, or OpenAI) using your own key. Temporary Gemini Files uploads (>4 MB) delete automatically after transcription.",
              )
              LegalDialogCard(
                "On-Device Encryption & Hardening",
                "API keys, dictation history (dictation_history.db), and Room Studio metadata are encrypted via Android Keystore AES-256-GCM. FLAG_SECURE blocks screenshots on the API key dialog, and cloud/ADB backups are disabled (allowBackup=false).",
              )
              LegalDialogCard(
                "Market Watch Local Cache",
                "Works offline out of the box. Tapping Sync Live requests public TCB daily reports over HTTPS from tcb.gov.bd with zero personal data. Synced prices and your Shopping List stay local in DataStore (dim_market_watch).",
              )
              LegalDialogCard(
                "Notes, Daily Brief, Freebies, Radar & Backup",
                "Notes stay strictly local on your device (dim_notes_store). Daily Brief fetches public RSS feeds and exchange rates over HTTPS, and Repo Radar queries GitHub's public Search API and author avatars, and Freebies & Perks fetches public game giveaway feeds from Epic Games Store and GamerPower—sending zero personal identifiers, accounts, or API keys. Local JSON backups exclude API keys and stay strictly where you save them.",
              )
              LegalDialogCard(
                "Your Control & Erasure",
                "Choose history retention (Don't Save, 24h, 7d, Forever), delete individual notes/recordings, reset firewall/friction rules, revoke permissions anytime, or uninstall to wipe all local data and Keystore keys.",
              )
            }
            else -> {
              LegalDialogCard(
                "GNU General Public License v3.0",
                "DIM v3.0 (com.dim.android)\nCopyright (c) 2026 MRM-24\nRepository: https://github.com/MRM-24/DIM\n\nFree software licensed under GNU GPL v3.0 or later. Distributed 'AS IS' without warranty (Sections 15–17).",
              )
              LegalDialogCard(
                "Mandatory Attribution & Copyleft",
                "• Retain copyright notices crediting MRM-24 and linking to github.com/MRM-24/DIM in all copies, forks, and derivative works.\n• Document modifications with dates and publish Corresponding Source under GPL-3.0.",
              )
            }
          }
        }

        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          Button(onClick = onDismiss, shape = RoundedCornerShape(14.dp)) { Text("Close") }
        }
      }
    }
  }
}

@Composable
private fun LegalDialogCard(title: String, body: String) {
  val dim = MaterialTheme.dimColors
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(
          if (dim.isGlass) Color(0x66181F30)
          else MaterialTheme.colorScheme.surfaceContainerLow,
        )
        .border(0.75.dp, dim.cardBorderSubtle, RoundedCornerShape(14.dp))
        .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.Bold,
    )
    Text(
      text = body,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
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
