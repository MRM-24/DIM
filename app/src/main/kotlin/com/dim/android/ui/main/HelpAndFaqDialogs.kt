package com.dim.android.ui.main

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.dim.android.security.SecurityGuard
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dim.android.data.DictationProvider
import com.dim.android.ui.theme.GlassCard
import com.dim.android.ui.theme.GlassDialogSurface
import com.dim.android.ui.theme.GlassRowContainer
import com.dim.android.ui.theme.StatusPill
import com.dim.android.ui.theme.dimColors

private data class ProviderTutorial(
  val provider: DictationProvider,
  val tabLabel: String,
  val badge: String,
  val isFreeTierAvailable: Boolean,
  val url: String,
  val keyPrefix: String,
  val steps: List<String>,
  val tip: String,
)

private val PROVIDER_TUTORIALS =
  listOf(
    ProviderTutorial(
      provider = DictationProvider.GEMINI,
      tabLabel = "Gemini (Free)",
      badge = "Recommended • Unlimited Live Streaming",
      isFreeTierAvailable = true,
      url = "https://aistudio.google.com/app/apikey",
      keyPrefix = "Starts with AIza...",
      steps =
        listOf(
          "Tap 'Open Key Page' below to visit Google AI Studio (aistudio.google.com/app/apikey).",
          "Sign in with any normal Google / Gmail account.",
          "Tap 'Create API key' (choose 'Create API key in new project' if asked).",
          "Copy the generated key (starts with AIza...). Never share it publicly.",
          "Back in DIM, open Settings → Gemini API Key (or tap the Key chip on Dictate), paste it, and tap Save.",
        ),
      tip =
        "Keep 'Live Streaming (gemini-3.5-transcribe-live)' enabled in Settings for unlimited free-tier RPM/RPD and lowest latency.",
    ),
    ProviderTutorial(
      provider = DictationProvider.GROQ,
      tabLabel = "Groq (Free)",
      badge = "Ultra-Fast Whisper • Generous Free Tier",
      isFreeTierAvailable = true,
      url = "https://console.groq.com/keys",
      keyPrefix = "Starts with gsk_...",
      steps =
        listOf(
          "Tap 'Open Key Page' below to visit GroqCloud Console (console.groq.com/keys).",
          "Sign in with Google, GitHub, or email (no credit card required for the free tier).",
          "Tap 'Create API Key', enter a label like DIM, and submit.",
          "Copy the key immediately (starts with gsk_...) — Groq only shows it once.",
          "In DIM Settings, paste it under Groq API Key and switch Speech Provider to Groq Whisper.",
        ),
      tip =
        "Groq Whisper Large v3 Turbo is great for short batch clips; enable 'Groq AI Smart Cleanup' for cleaner punctuation.",
    ),
    ProviderTutorial(
      provider = DictationProvider.OPENAI,
      tabLabel = "OpenAI",
      badge = "Paid API Credits Required",
      isFreeTierAvailable = false,
      url = "https://platform.openai.com/api-keys",
      keyPrefix = "Starts with sk-... / sk-proj-...",
      steps =
        listOf(
          "Tap 'Open Key Page' below to open OpenAI Platform (platform.openai.com/api-keys).",
          "Sign in and make sure prepaid API billing credits are added under Billing.",
          "Tap '+ Create new secret key', give it a name, and copy it right away.",
          "In DIM Settings, paste it under OpenAI API Key and select OpenAI as your provider.",
        ),
      tip =
        "Important: A $20/month ChatGPT Plus subscription does NOT cover OpenAI API usage. For completely free usage, choose Google Gemini or Groq.",
    ),
  )

private enum class FaqActionType {
  NONE,
  API_GUIDE,
  RESTRICTED_GUIDE,
}

private data class FaqItem(
  val question: String,
  val answer: String,
  val category: String,
  val action: FaqActionType = FaqActionType.NONE,
)

private val FAQ_ITEMS =
  listOf(
    FaqItem(
      category = "API Keys",
      question = "How do I get a free API key to start using DIM?",
      answer =
        "Both Google Gemini (via Google AI Studio) and Groq (via GroqCloud Console) offer free API keys without needing a credit card. Sign in with your Google account at aistudio.google.com/app/apikey, create a key (AIza...), paste it in Setup, and you are ready to dictate.",
      action = FaqActionType.API_GUIDE,
    ),
    FaqItem(
      category = "API Keys",
      question = "Why does Gemini say 'quota / 3 out of 3 RPM' exceeded on batch mode?",
      answer =
        "Google's classic batch transcribe endpoint has a low free-tier RPM limit (e.g., 3 RPM), whereas Gemini Live streaming ('gemini-3.5-transcribe-live') has generous unlimited Live RPM/RPD. Make sure 'Live Streaming' stays turned ON in Settings → Gemini Streaming.",
    ),
    FaqItem(
      category = "Net Guard",
      question = "How does DIM Net Guard block Wi-Fi and Mobile Data without root?",
      answer =
        "DIM Net Guard uses Android's standard local VpnService API. When enabled and at least one app is blocked on your active network, only blocked apps are routed into a local on-device packet sink where packets are dropped in memory. Allowed apps bypass the VPN completely, zero traffic goes to remote servers, and DIM automatically excludes itself so your AI dictation and Studio calls always work.",
    ),
    FaqItem(
      category = "Net Guard",
      question = "How does Net Guard Timed Auto-Unlock work?",
      answer =
        "Tap any app row in Guard → Net Firewall (or choose 'Set Timer on Blocked Apps' from the top menu) to apply a temporary Wi-Fi, Mobile Data, or combined block (`15m`, `30m`, `1h`–`24h`, or custom `1–1440m`, or permanent `Always`). Unlock timestamps stay locally in DataStore, and while Net Guard is active, `AlarmManager.setAndAllowWhileIdle` wakes it cleanly even in Doze so expired blocks unlock automatically without needing extra permissions.",
    ),
    FaqItem(
      category = "Net Guard",
      question = "Why can't another VPN run at the same time as DIM Net Guard?",
      answer =
        "Android OS permits only one active VpnService app at a time. Turning on DIM Net Guard disconnects any other VPN app, and starting another VPN app automatically pauses DIM Net Guard.",
    ),
    FaqItem(
      category = "Net Guard",
      question = "How do I use the DIM Guard Quick Settings tile and Boot Auto-Start?",
      answer =
        "Edit your Android Quick Settings shade and drag the 'DIM Guard' tile into your active tiles to toggle the firewall in one tap. For reliable background protection across screen-off sleep and reboots, enable 'Auto-Start on Boot' in Guard/Settings and grant Unrestricted Battery + OEM App Launch permissions.",
    ),
    FaqItem(
      category = "Languages",
      question = "Which provider is best for Bangla, Banglish, and English?",
      answer =
        "Google Gemini Live performs best for Bangla (bn-BD), English, and natural mixed Bangla + English speech. Under Settings → Language, choose 'English + Bangla' or 'Bangla (bn-BD)' (or 'Auto-Detect') and add common names/slang to the Dictionary tab.",
    ),
    FaqItem(
      category = "Tone & Formatting",
      question = "How do Context & Tone Modes and Reformat work?",
      answer =
        "Select Clean, Formal Email, Bullet Summary, Casual Chat, or Academic right above Quick Mic Test (or tap the tone chip on DIM Voice Keyboard / Settings). Live dictation keeps your custom vocabulary and code syntax intact and formats automatically. You can also tap Reformat on any saved note card to switch tones anytime—and tap Undo to restore the original transcript.",
    ),
    FaqItem(
      category = "Permissions",
      question = "Why does Android block Accessibility with 'Restricted setting'?",
      answer =
        "Android 13+ (across standard and OEM builds) automatically locks Accessibility for any APK installed outside Google Play until you unlock it once: open Phone Settings → Apps → DIM → tap the ⋮ menu (top-right) → Allow restricted settings → authenticate → then enable Text-Box Detector.",
      action = FaqActionType.RESTRICTED_GUIDE,
    ),
    FaqItem(
      category = "Permissions",
      question = "Do I need to grant 'Display Over Other Apps' (Overlay Fallback)?",
      answer =
        "No — it is completely optional. When Text-Box Detector (Accessibility) is ON, DIM uses Android's safer accessibility overlay automatically. Granting Overlay Fallback is unnecessary unless your ROM restricts accessibility overlays.",
    ),
    FaqItem(
      category = "Gaming Safety",
      question = "Can the floating egg icon trigger anti-cheat warnings in PUBG, BGMI, or CODM?",
      answer =
        "Competitive games scan for active screen overlays and accessibility windows. Before opening games, go to Settings → Floating Mic Bubble → Per-App Overlay Filter and tap 'Exclude All Detected Games' (or switch to 'Only Selected Apps') so the overlay hides completely inside games.",
    ),
    FaqItem(
      category = "Floating Egg",
      question = "How do I move, resize, change opacity, or hide the floating egg mic?",
      answer =
        "In Settings → Floating Mic Bubble, adjust Mic Bubble Size (38–72 dp) and Opacity (30%–100%). Press and drag the egg anywhere on screen; drag it onto the center ✕ target to dismiss it until the next text box or toggle.",
    ),
    FaqItem(
      category = "Floating Egg",
      question = "Why did the floating egg not appear on a text box?",
      answer =
        "Check five things: (1) Text-Box Detector (Accessibility) is ON, (2) Unrestricted Battery is enabled so Android doesn't sleep the service, (3) you are NOT in an excluded app in Per-App Overlay Filter, (4) the text field is not a password field (passwords are always ignored for security), and (5) you are not already using DIM Voice Keyboard (where the bubble hides intentionally).",
    ),
    FaqItem(
      category = "Keyboard",
      question = "How do I use DIM Voice Keyboard and switch back to Gboard?",
      answer =
        "Enable 'Voice Keyboard' in Quick Setup, then tap Android's keyboard switcher icon in the bottom navigation bar while typing. Tap the center mic to speak with Spotify-style scrolling captions, review or backspace if needed, insert, and tap the keyboard icon to return to Gboard.",
    ),
    FaqItem(
      category = "Room Studio",
      question = "How does Room Studio record, diarize, and export long conversations?",
      answer =
        "Open the Record tab to capture meetings, interviews, or lectures to local encrypted-metadata .m4a files while using other apps. Tap Transcribe & Diarize to separate Speaker 1, Speaker 2, etc., play back audio with synced turn highlighting (-10s / +10s seek), rename speaker labels, or export clean TXT, SRT subtitles, or Markdown. Recordings over 4 MB use Gemini's temporary Files API and are deleted automatically right after transcription. Always obtain all-party consent where required by law.",
    ),
    FaqItem(
      category = "Triggers & Diarize",
      question = "How do Voice Triggers and Dictation Speaker Diarization work?",
      answer =
        "In Library → Triggers, create Static Snippets (say a trigger phrase like 'my zoom' to paste a URL or email instantly) or AI Directives (prefix speech like 'reply professionally' or 'bug report' so your chosen BYOK LLM formats the rest into an action-ready response—or tap AI Draft Instruction to generate the prompt automatically). Toggle Diarize above Quick Mic Test to tag Speaker 1 / Speaker 2 during voice dictation.",
    ),
    FaqItem(
      category = "App Friction & Wellbeing",
      question = "How do Daily App Time Limits, Mindful Friction, Usage Access, and Resist Streaks work?",
      answer =
        "Under Guard → App Friction, select distracting apps such as social media or video feeds. You can keep 0m (Always ask on every launch) or set per-app / bulk Daily Time Limits (e.g., 15m, 30m, 1h, up to 720m/day) before pause screens appear—including mid-session alerts if you hit your limit while inside the app. By default DIM tracks foreground time locally (`dim_daily_app_usage`, paused immediately on screen-off and reset at midnight). Optionally granting Usage Access (`PACKAGE_USAGE_STATS`) queries OS daily usage locally ONLY for your friction-selected apps with zero off-device sharing. Resist Streaks (`dim_friction_wellbeing`) auto-reset Weekly (Monday) or Monthly (1st of month).",
    ),
    FaqItem(
      category = "Market Watch",
      question = "Where do Market Watch prices come from, and does it work offline?",
      answer =
        "Market Watch ships with a 70-item Dhaka retail baseline (vegetables, fish, meat, rice, oil, and spices) translated into English with BDT (৳) prices and Romanized local hints. Tap Sync Live anytime to fetch the latest public Trading Corporation of Bangladesh (TCB) daily retail report directly from tcb.gov.bd over HTTPS—no API key or account needed. Synced prices and your shopping list are cached locally in DataStore (`dim_market_watch`) so everything works smoothly offline.",
    ),
    FaqItem(
      category = "Market Watch",
      question = "What tools are inside the Market tab?",
      answer =
        "Beyond browsing prices by category, searching, and checking Best Value Today deals, the Market tab includes a Shopping List with custom weights/quantities and live BDT totals, a 500g Portion Guide, a Fair Price Checker to see whether a vendor's quote is fair or overpriced, a Market Price Quiz, and a 6-Season Bangladesh Produce Calendar.",
    ),
    FaqItem(
      category = "Notes",
      question = "How do Notes work with voice dictation?",
      answer =
        "Open Voice → Notes to create plain-text notes, bulleted lists, or interactive checklists with color tags, categories, and pinning. Tap Voice Append inside the editor to dictate directly into a note, or tap the Note icon on any dictation history entry, Daily Brief story, or Repo Radar project to save it straight into Notes—stored locally in DataStore (`dim_notes_store`).",
    ),
    FaqItem(
      category = "Daily Brief",
      question = "How does Daily Brief fetch headlines and convert currencies?",
      answer =
        "Daily Brief aggregates public RSS feeds from Bangladesh (The Daily Star, The Business Standard, Dhaka Tribune) and global outlets (BBC, Al Jazeera, The Guardian, DW, Ars Technica), extracting article cover thumbnails into visual cards and clustering duplicate headlines into one story with cross-source links. It also includes a BDT FX Converter and live Did You Know facts (powered by Wikipedia On This Day & live trivia, with a Fresh shuffle button).",
    ),
    FaqItem(
      category = "Freebies & Perks",
      question = "Where do Freebies & Perks offers come from?",
      answer =
        "Under News → Freebies & Perks, DIM aggregates live free games across Steam, Epic Games Store, GOG, Ubisoft Connect, Itch.io, Humble, and Fanatical (from Epic, GamerPower, and CheapShark 100%-off public APIs) alongside curated AI & Student offers (Google AI Pro Student, GitHub Student Pack, JetBrains, Figma Education, Notion, Azure, Perplexity, Canva), with store filters, cover artwork, USD value, expiry dates, and claim conditions.",
    ),
    FaqItem(
      category = "Voice & Backup",
      question = "Can I import external audio for diarization, dictate in Banglish, or back up my data?",
      answer =
        "Yes! In Voice → Record, tap Import Pre-Recorded Audio to bring in any MP3, M4A, WAV, or OGG file from your device for full speaker diarization. Under Settings → Language, choose Banglish (Romanized Bangla) for Latin-script Bengali messaging. Under Settings → Backup & Restore, export or restore your Notes, settings, custom vocabulary, triggers, and bookmarks anytime as a portable JSON file.",
    ),
    FaqItem(
      category = "Repo Radar",
      question = "What is Repo Radar and how does live GitHub discovery work?",
      answer =
        "Repo Radar helps you discover trending open-source projects and free alternatives to paid software (such as Notion, Photoshop, Figma, Slack, or Google Photos). It ships with a curated offline catalog and replacement stacks, and syncs live trending projects or custom searches directly from GitHub's public Search API.",
    ),
    FaqItem(
      category = "Market Watch",
      question = "Does Market Watch include Fish, Mutton, Beef, and Chicken?",
      answer =
        "Yes! The Fish & Meat category covers Rohu (Rui), Hilsa (Ilish), Pangas, Tilapia, Katla, Prawn (Chingri), Mutton (Khashi), Beef, Broiler Chicken, and Sonali Chicken with custom icons and live Bangladesh TCB daily sheet price sync.",
    ),
    FaqItem(
      category = "Security",
      question = "How does DIM protect itself from malicious third-party apps?",
      answer =
        "DIM hardens its entire attack surface: all internal services are unexported, allowTaskReparenting=false blocks task hijacking, Android 12+ setHideOverlayWindows + filterTouchesWhenObscured block tapjacking overlays, external links strictly enforce HTTPS-only CATEGORY_BROWSABLE intents (blocking javascript:/file:/intent: injection), TLS rejects cleartext and user-installed MITM CAs, all PendingIntents are FLAG_IMMUTABLE, BootReceiver accepts only OS-protected broadcasts, and untrusted JSON backups (2 MB) and audio imports (100 MB) are size-validated.",
    ),
    FaqItem(
      category = "Privacy & Terms",
      question = "Does the developer collect my voice recordings, firewall traffic, or API keys?",
      answer =
        "Never. DIM has zero developer servers, zero remote VPN relays, zero analytics, and zero ads. Audio travels directly over TLS (HTTPS/WSS) to the AI provider you choose; API keys, local dictation history, and Room Studio recording metadata are encrypted at rest via Android Keystore AES-256-GCM; password and incognito IME fields never dictate or save history; Net Guard inspects zero packets; and App Friction checks only foreground package names locally.",
    ),
  )

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApiKeyGuideDialog(
  initialProvider: DictationProvider = DictationProvider.GEMINI,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val dim = MaterialTheme.dimColors
  var selectedProvider by rememberSaveable { mutableStateOf(initialProvider) }
  var copiedProvider by remember { mutableStateOf<DictationProvider?>(null) }

  val tutorial =
    remember(selectedProvider) {
      PROVIDER_TUTORIALS.first { it.provider == selectedProvider }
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
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(dim.warningContainer)
                .border(1.dp, dim.warningBorder, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Key,
              contentDescription = null,
              tint = dim.accentGold,
              modifier = Modifier.size(18.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "How to Get an API Key",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Step-by-step BYOK setup for new users",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Spacer(Modifier.size(10.dp))

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          PROVIDER_TUTORIALS.forEach { item ->
            FilterChip(
              selected = selectedProvider == item.provider,
              onClick = {
                selectedProvider = item.provider
                copiedProvider = null
              },
              label = { Text(item.tabLabel) },
            )
          }
        }

        Spacer(Modifier.size(6.dp))
        HorizontalDivider(color = dim.cardBorderSubtle)

        LazyColumn(
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              .padding(vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            StatusPill(
              text = tutorial.badge,
              accentColor =
                if (tutorial.isFreeTierAvailable) dim.readyGreen else dim.warningAmber,
              containerColor =
                if (tutorial.isFreeTierAvailable) dim.readyContainer else dim.warningContainer,
              borderColor =
                if (tutorial.isFreeTierAvailable) dim.readyBorder else dim.warningBorder,
              showDot = true,
            )
          }

          GlassCard(
            cornerRadius = 16.dp,
            contentPadding = PaddingValues(14.dp),
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text(
                text = "Website: ${tutorial.url}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = "Key format: ${tutorial.keyPrefix}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              HorizontalDivider(color = dim.cardBorderSubtle)
              tutorial.steps.forEachIndexed { idx, step ->
                Row(
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  Box(
                    modifier =
                      Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(dim.warningContainer)
                        .border(1.dp, dim.warningBorder, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = "${idx + 1}",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = dim.accentGold,
                    )
                  }
                  Text(
                    text = step,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                  )
                }
              }
            }
          }

          GlassCard(
            cornerRadius = 16.dp,
            highlighted = true,
            highlightColor = dim.accentGold,
            contentPadding = PaddingValues(12.dp),
          ) {
            Text(
              text = "Tip: ${tutorial.tip}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = {
                val cb =
                  context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cb?.setPrimaryClip(ClipData.newPlainText("api_key_url", tutorial.url))
                copiedProvider = tutorial.provider
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(if (copiedProvider == tutorial.provider) "Link Copied!" else "Copy Link")
            }

            Button(
              onClick = {
                runCatching {
                  SecurityGuard.safeOpenExternalUrl(context, tutorial.url)
                }
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1.25f),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text("Open Key Page")
            }
          }

          Text(
            text =
              "Security: Your key is encrypted locally via Android Keystore (AES-256-GCM) and sent only directly to ${tutorial.provider.shortLabel}.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
                    }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          Button(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) {
            Text("Done")
          }
        }
      }
    }
  }
}

@Composable
fun FaqDialog(
  onDismiss: () -> Unit,
  onOpenApiGuide: (DictationProvider) -> Unit,
  onOpenRestrictedHelp: () -> Unit,
) {
  val dim = MaterialTheme.dimColors
  var query by remember { mutableStateOf("") }
  var expandedIndex by rememberSaveable { mutableIntStateOf(0) }

  val filteredItems =
    remember(query) {
      val q = query.trim().lowercase()
      if (q.isEmpty()) {
        FAQ_ITEMS
      } else {
        FAQ_ITEMS.filter { item ->
          item.question.lowercase().contains(q) ||
            item.answer.lowercase().contains(q) ||
            item.category.lowercase().contains(q)
        }
      }
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    GlassDialogSurface(
      modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.88f),
      cornerRadius = 24.dp,
    ) {
      Column(modifier = Modifier.fillMaxSize().padding(18.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(dim.warningContainer)
                .border(1.dp, dim.warningBorder, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
              contentDescription = null,
              tint = dim.accentGold,
              modifier = Modifier.size(18.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Frequently Asked Questions",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Setup, API keys, Studio, Guard, Streaks & privacy",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Spacer(Modifier.size(10.dp))

        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          label = { Text("Search FAQ...") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.size(10.dp))
        HorizontalDivider(color = dim.cardBorderSubtle)

        LazyColumn(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          contentPadding = PaddingValues(vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (filteredItems.isEmpty()) {
            item(key = "faq_empty") {
              Text(
                text = "No matching FAQ found. Try searching 'key', 'guard', 'vpn', 'PUBG', or 'egg'.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp),
              )
            }
          } else {
            itemsIndexed(filteredItems, key = { _, item -> item.question }) { idx, item ->
              val isExpanded = expandedIndex == idx || query.isNotBlank()
              GlassRowContainer(
                selected = isExpanded,
                onClick = {
                  expandedIndex = if (expandedIndex == idx) -1 else idx
                },
              ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                      Text(
                        text = item.category.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = dim.accentGold,
                        fontWeight = FontWeight.Bold,
                      )
                      Spacer(Modifier.size(2.dp))
                      Text(
                        text = item.question,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                      )
                    }
                    Icon(
                      imageVector =
                        if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }

                  AnimatedVisibility(visible = isExpanded) {
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                      HorizontalDivider(color = dim.cardBorderSubtle)
                      Spacer(Modifier.size(8.dp))
                      Text(
                        text = item.answer,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      when (item.action) {
                        FaqActionType.API_GUIDE -> {
                          Spacer(Modifier.size(8.dp))
                          OutlinedButton(
                            onClick = {
                              onDismiss()
                              onOpenApiGuide(DictationProvider.GEMINI)
                            },
                            shape = RoundedCornerShape(12.dp),
                          ) {
                            Text("Open Step-by-Step API Key Guide")
                          }
                        }
                        FaqActionType.RESTRICTED_GUIDE -> {
                          Spacer(Modifier.size(8.dp))
                          OutlinedButton(
                            onClick = {
                              onDismiss()
                              onOpenRestrictedHelp()
                            },
                            shape = RoundedCornerShape(12.dp),
                          ) {
                            Text("Open Restricted Settings Guide")
                          }
                        }
                        FaqActionType.NONE -> Unit
                      }
                    }
                  }
                }
              }
            }
          }
        }

        Spacer(Modifier.size(6.dp))
        val faqCtx = LocalContext.current
        GlassRowContainer(
          onClick = {
            runCatching { SecurityGuard.safeOpenExternalUrl(faqCtx, "https://t.me/Dim_24") }
          },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
              Text(
                text = "Need help or want to suggest an update?",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = "Message the author on Telegram (@Dim_24)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Send,
              contentDescription = "Open Telegram",
              tint = MaterialTheme.dimColors.accentGoldBright,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        Spacer(Modifier.size(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedButton(
            onClick = {
              onDismiss()
              onOpenApiGuide(DictationProvider.GEMINI)
            },
            shape = RoundedCornerShape(12.dp),
          ) {
            Text("API Key Tutorial")
          }
          Button(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) {
            Text("Close")
          }
        }
      }
    }
  }
}
