# Privacy Policy — DIM

Effective Version: **2.0** (Terms Version **4**)  
Package ID: `com.dim.android`  
Author / Maintainer: **MRM-24**  
Official Repository: https://github.com/MRM-24/DIM

This Privacy Policy explains clearly how **DIM** (`com.dim.android`) — an all-in-one Android voice, studio recording, local firewall, and digital-wellbeing privacy suite (**Dictate**, **Record**, **Guard**, **Library**, **Market**, and **Settings**) — handles audio, recordings, foreground package checks, daily app timers, local wellbeing streaks, network state, device permissions, and storage. Our guiding principle is strict data minimization: **DIM collects zero telemetry, operates zero developer servers, runs zero silent background network workers, and keeps your credentials, recordings, daily timers, wellbeing streaks, and firewall traffic under your control.**

---

## 1. Zero Backend, Zero Telemetry & Zero Background Polling
DIM operates **100% locally on your Android device** except when you explicitly initiate a BYOK AI request:
- **No Developer Servers:** `MRM-24` operates **no backend servers, no remote VPN servers, no cloud storage, and no user account system**.
- **Zero Data Collection:** `MRM-24` never receives, collects, inspects, logs, or stores your audio recordings, dictation transcripts, studio summaries, API keys, custom triggers, app blocklists, friction target apps, daily app usage times, wellbeing streak counters, network packets, IP addresses, or device identifiers.
- **No Background Network Refresh / Polling:** DIM contains **zero `WorkManager` jobs or silent scheduled background fetchers**. Network requests happen only when you explicitly start dictation, reformat a note, transcribe/diarize a room recording, tap **AI Draft Instruction**, tap **Refresh Sarcastic Deck (BYOK)**, or tap **Sync Live** in **Market Watch**.
- **Zero Analytics, Crash Trackers, or Ads:** The application contains **no advertising SDKs, no analytics trackers, and no third-party crash-reporting telemetry**.
- **Zero Cookies:** DIM is a native Android application and sets **no HTTP cookies, browser trackers, or cross-app tracking identifiers**.
- **Data Controller Clarification (EU/EEA/UK GDPR & International):** Because `MRM-24` neither collects, receives, accesses, nor stores any personal data on developer servers, `MRM-24` **does not act as a central data controller or data processor** collecting personal data.

---

## 2. Direct Bring-Your-Own-Key (BYOK) AI Processing & Encrypted Storage
When you explicitly start dictation, enable speaker diarization, tap **Reformat**, tap **Transcribe & Diarize** on a saved recording, tap **AI Draft Instruction** for a Voice Trigger, or explicitly tap **Refresh Sarcastic Deck (BYOK)**, audio and/or text (along with optional custom vocabulary terms, custom trigger instructions, or Context & Tone prompts you configured) is transmitted **directly from your Android device over TLS-encrypted HTTPS/WSS** (`cleartextTrafficPermitted="false"` in `network_security_config.xml`) strictly to the single AI provider you chose using **your own API key**:
- **Google Gemini:** `generativelanguage.googleapis.com`
- **Groq:** `api.groq.com`
- **OpenAI:** `api.openai.com`

**Large Room Recording Upload Lifecycle (Gemini Files API):**
- For Google Gemini transcription/diarization of recordings larger than `4 MB`, DIM uploads the `.m4a` file directly to Gemini's Files API (`generativelanguage.googleapis.com/upload/v1beta/files`) under your own API key strictly for transcription processing, and automatically issues a `DELETE` call for that temporary remote file inside a `finally` cleanup block right after transcription completes (or fails). Smaller recordings and Groq/OpenAI calls submit audio directly per request.

**On-Device Keystore AES-256-GCM Encryption (`KeystoreCrypto`):**
- **API Keys:** Your Gemini, Groq, and OpenAI API keys are encrypted at rest via **Android Keystore (`AES/GCM/NoPadding`, 256-bit key)** inside private `SharedPreferences` (`dictation_settings`). Error messages shown in the UI scrub URLs, query parameters (`?key=`), `Bearer` headers, and API key tokens before display.
- **Encrypted Dictation History:** Saved transcripts (`text` and `original_text` variants used for 1-tap Reformat & Undo) are encrypted at rest via **Android Keystore (`AES/GCM/NoPadding`, 256-bit)** (`enc_v1:`) inside a private on-device SQLite database (`dictation_history.db`). Legacy unencrypted rows, if any, are automatically migrated to encrypted storage.
- **Encrypted Studio Recording Metadata:** Room Recorder titles, diarized speaker segments, custom speaker renames/aliases, AI summaries, and timeline bookmarks are encrypted at rest via **Android Keystore (`AES/GCM/NoPadding`, 256-bit)** (`enc_v1:`) inside private on-device storage (`recordings_meta/`), while `.m4a` audio files remain in private app storage (`recordings/`).

**External Processor Relationship (GDPR / UK GDPR / International):**
- Your chosen API provider (**Google, Groq, or OpenAI**) acts as the external third-party processor (or independent controller depending on your account plan) under **your own API agreement, Data Processing Addendum (DPA), and privacy policy** with that provider—never under `MRM-24`.
- Cross-border data transfers occur strictly between your device and your chosen provider under their terms and safeguards at your explicit user-initiated command.

---

## 3. Local Room Recorder, Diarized Studio & Transcript Export
- **On-Device Audio Recording:** `RoomRecorderService` records audio locally to `.m4a` (`MPEG_4` / `AAC`, 44.1 kHz, 96 kbps) inside private app storage (`filesDir/recordings/`) **only** when you explicitly start a recording (supporting Start, Pause, Resume, Bookmark Moment, and Stop & Save).
- **Zero Automatic Upload:** Recordings are never uploaded automatically upon saving. Audio is sent to your chosen BYOK provider only when you explicitly tap **Transcribe & Diarize**.
- **User-Controlled Export & Sharing:** Exporting transcripts (`.txt`, `.srt`, `.md`) uses Android's document picker (`CreateDocument`, where you choose the exact local destination), manual clipboard copy, or user-initiated `Intent.ACTION_SEND` sharing via an unexported `FileProvider` scoped strictly to temporary cache (`cache/exports/`).

---

## 4. Local-Only `VpnService` Packet Sink (Net Firewall)
**Guard → Net Firewall** provides per-app Wi-Fi and Mobile Data blocking using Android's standard `VpnService` API without requiring root access:
- **Zero Remote VPN Servers:** DIM never connects to any external VPN server, proxy, or tunnel endpoint. All VPN routing stays strictly on your device.
- **Zero Traffic Inspection or Logging:** DIM never reads, parses, logs, modifies, sells, or uploads packet payloads, browsing history, DNS queries, or connection metadata.
- **Blocklist-Only Local Packet Sink:** When Net Firewall is enabled and at least one installed app is blocked for the active network (`Wi-Fi` or `Mobile Data`), `DimGuardVpnService` creates a local TUN interface (`10.215.173.1` / `fd00:1:fd00:1:fd00:1:fd00:1`, with sink DNS `10.10.10.10` / `fd00:10:10::1`) and attaches **only blocked apps** via `VpnService.Builder.addAllowedApplication`. Packets sent by blocked apps enter the local TUN descriptor and are immediately discarded in memory; allowed apps bypass the VPN completely with zero speed loss or remote tunneling. When zero apps are blocked on the active network (or the device is offline), no TUN tunnel is established while the firewall service remains armed.
- **Mandatory Self-Bypass (`com.dim.android`):** DIM explicitly excludes its own package from the Net Firewall app list and from TUN blocklist routing (and never routes itself into the packet sink). As a result, your BYOK dictation, Studio diarization, and manual prompt-refresh calls always bypass the local firewall cleanly, even when Net Firewall is active.
- **Local Rule Storage & Timed Auto-Unlock:** Firewall state, per-app Wi-Fi / Mobile Data rules, and optional expiry timestamps (`firewall_enabled`, `blocked_wifi_packages`, `blocked_mobile_packages`, `wifi_unlock_at_json`, `mobile_unlock_at_json`, `show_system_apps`, `auto_start_on_boot`, `background_card_dismissed`) are stored strictly locally in Jetpack DataStore (`dimguard_firewall_prefs`) and cleared automatically when unblocked or expired.
- **Doze-Safe Local Auto-Unlock Scheduling:** When you configure temporary per-app or bulk block durations (`15m`, `30m`, `1h`, `2h`, `4h`, `8h`, `24h`, or custom `1–1440m`), `DimGuardVpnService` pairs an in-service timer with Android's standard `AlarmManager.setAndAllowWhileIdle` wakeup (`ACTION_RELOAD`) while active so expired blocks prune and unlock reliably even during Doze—requiring **no extra permissions** and contacting **no external servers** (`BootReceiver` and `FirewallViewModel` also prune any expired rules locally on startup or reboot).

---

## 5. Local-Only Mindful App Friction, Daily Time Limits, Digital Wellbeing Streaks & Voice Triggers
**Guard → App Friction** helps you set daily app allowances or pause intentionally before opening distracting apps you selectively choose, and tracks your focus wins purely on-device:
- **Foreground `packageName` Only (Zero Screen Content Inspection):** When App Friction is enabled, `DictationAccessibilityService` listens for `TYPE_WINDOW_STATE_CHANGED` and checks **only** the foreground `event.packageName` locally against your selectively chosen target set (`frictionTargetApps`). It **never** inspects screen text, passwords, keystrokes, UI hierarchies, notifications, or behavioral analytics—and ignores DIM itself as well as critical system UI, settings, launcher, and keyboard packages.
- **Daily App Time Limits & Dual Local Timing (`DailyAppUsageTracker`):**
  - You can configure per-app or bulk daily allowances (`Always 0m` to ask on every launch, or `1m–720m` per day such as `15m`, `30m`, `1h`) in `friction_app_daily_limits`. If a daily allowance is not yet reached, the app opens normally without friction; once reached (including mid-session while the screen stays on), the mindful friction overlay triggers.
  - **Default Local Accessibility Timer (`dim_daily_app_usage`):** Works out of the box with zero Usage Access permission by accumulating active foreground session milliseconds locally in private `SharedPreferences` (`dim_daily_app_usage`), pausing immediately when you leave the app or on `ACTION_SCREEN_OFF`, and resetting automatically at midnight each day.
  - **Optional Usage Access (`android.permission.PACKAGE_USAGE_STATS`):** If you explicitly choose to grant Android's **Usage Access** permission for exact system-wide daily app time parity, DIM queries local `UsageEvents` strictly on-device **only** for the packages in your selected `frictionTargetApps` set (`computeDailyUsageFromEvents`). Usage totals are never queried for unselected apps and are never stored on developer servers or transmitted off your device.
  - An optional **"Open Phone Wellbeing"** shortcut also appears if Android resolves your device's built-in Digital Wellbeing screen (`com.android.settings.action.DIGITAL_WELLBEING_SETTINGS` or `com.google.android.apps.wellbeing`).
- **Local Digital Wellbeing & Resist Streaks (`dim_friction_wellbeing`):** Each time you respond to a Mindful Friction overlay on a selected app (either closing/going Home to resist, or proceeding after the countdown), `FrictionWellbeingStore` updates local counters in private `SharedPreferences` (`dim_friction_wellbeing`): total attempts, resisted count, proceeded count, current and best resist streaks, estimated minutes reclaimed, and per-app attempt/resist counts (`AppFrictionStats`). Counters automatically roll over **Weekly** (ISO week, every Monday) or **Monthly** (1st of each month) based on your preference, or can be reset manually at any time—never leaving your device.
- **Zero Silent Background Network Workers:** DIM ships with **30+ built-in offline sarcastic reflection prompts** plus any custom prompts you add locally. There is **no background network worker, scheduled polling, or telemetry**. Optional AI prompt generation (**"Refresh Sarcastic Deck (BYOK)"**) runs **strictly on your explicit manual tap** using your own BYOK API key.
- **Voice Triggers & Snippets (`Library → Triggers`):** Local **Text Snippets** (`SNIPPET`) expand purely offline inside `VoiceTriggerEngine`. **Custom AI Prompt Triggers** (`AI_INSTRUCTION`) only call your chosen BYOK provider when you speak a matching trigger phrase or tap **AI Draft Instruction**.

---

## 5b. Market Watch (Public TCB Retail Reports & Offline Cache)
**Market Watch** helps you track Dhaka daily retail grocery prices in English (`৳` / BDT) and build a local shopping budget:
- **Strictly Manual Public Fetch:** Market Watch includes a built-in 70-item Dhaka baseline so it works completely offline without any network call. Only when you manually tap **Sync Live** does DIM fetch public daily retail market price reports (`.xlsx`) over HTTPS from **Trading Corporation of Bangladesh (`tcb.gov.bd`)**—sending zero personal data, zero API keys, and zero cookies.
- **On-Device Storage (`dim_market_watch`):** Cached prices, sync timestamps, and your Shopping List items/quantities are stored strictly locally in Jetpack DataStore (`dim_market_watch`) and are never uploaded anywhere.

---

## 6. Permissions & Plain-Language Explanation
DIM requests only the Android permissions required for the dictation, studio recorder, local firewall, and mindful friction features you choose to enable:

- **Microphone (`RECORD_AUDIO`):** Active **only** while you explicitly start an in-app Quick Mic Test, Floating Mic dictation, DIM Voice Keyboard session, or **Room Recorder** session. Never listens passively in the background and never starts on boot. Paired with `FOREGROUND_SERVICE_MICROPHONE` so active Floating Mic and Room Recorder capture remain reliable under Android background rules.
- **Accessibility Service (`BIND_ACCESSIBILITY_SERVICE`):** Bound strictly by Android OS (`DictationAccessibilityService`) for two strictly scoped local purposes:
  1. **Floating Mic Dictation:** Detects only whether a **non-password** editable text field (`isPassword == false`) is focused to display the Floating Mic Bubble and insert dictated text (`ACTION_SET_TEXT` first; only when paste fallback is required, local clipboard paste tagged with `ClipDescription.EXTRA_IS_SENSITIVE`, then restoring/clearing prior clipboard content). Password fields (`isPassword == true`) and incognito keyboard mode (`IME_FLAG_NO_PERSONALIZED_LEARNING`) block recording/auto-paste and never save history or touch the clipboard.
  2. **Mindful App Friction & Local Daily Timer (Optional):** When enabled by you, checks **only** the foreground `event.packageName` locally against apps you selected (plus `ACTION_SCREEN_OFF` stop events) to track daily free allowances in `dim_daily_app_usage`, show `MindfulFrictionOverlay`, and update your local resist streak.
  - General screen contents and keystrokes are **never read into history, logged, saved, or uploaded**.
- **Usage Access (`android.permission.PACKAGE_USAGE_STATS`) — Optional:** Disabled by default and never required. When explicitly granted by you in Android Settings, queried strictly on-device **only** for packages in your selected `frictionTargetApps` set to compute today's system-wide app timer usage accurately. Never inspects unrelated apps and never leaves your device.
- **Display Over Other Apps (`SYSTEM_ALERT_WINDOW`) — Optional:** Strictly optional fallback if you want a floating mic bubble (`FloatingDictationService`) without enabling Accessibility Service. Not required when Accessibility Service, Room Recorder, Net Firewall, or DIM Voice Keyboard is used.
- **Local VPN Service (`BIND_VPN_SERVICE`):** Bound strictly by Android OS (`DimGuardVpnService`, `foregroundServiceType="specialUse"`) and gated by Android's explicit system VPN consent dialog (`VpnService.prepare`). Used exclusively to establish the on-device packet-sink TUN interface for blocked apps in Net Firewall—never to route traffic to external servers or inspect packets. Paired with `FOREGROUND_SERVICE_SPECIAL_USE` and `ACCESS_NETWORK_STATE` (to detect Wi-Fi vs Mobile Data switches locally).
- **Query All Installed Packages (`QUERY_ALL_PACKAGES` & `<queries>` `MAIN`/`LAUNCHER`):** Read strictly locally on-device solely to display installed user and system apps (with `INTERNET` permission or launcher activities, excluding DIM itself) inside the **Net Firewall** rule list, the **App Friction** selector, and the **Per-App Overlay Filter** (such as one-tap game exclusion). Installed package lists are never transmitted off your device.
- **Run at Startup (`RECEIVE_BOOT_COMPLETED`):** Used by `BootReceiver` (`BOOT_COMPLETED`, `QUICKBOOT_POWERON`, `MY_PACKAGE_REPLACED`) strictly to automatically resume **Net Firewall** protection after device reboot or app update—and **only** if both the master firewall switch and **Auto-Start on Boot** are enabled and Android VPN consent is already granted. Never starts microphone recording or dictation on boot.
- **Ignore Battery Optimizations (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) — Optional:** Allows you to grant unrestricted background execution so OEM power managers do not kill the local Net Firewall, Room Recorder, or Accessibility service while the screen is off.
- **Post Notifications (`POST_NOTIFICATIONS`):** Displays persistent, silent, low-priority foreground notifications required by Android OS while **DIM Net Guard** (with a one-tap **Pause** action), **DIM Room Recorder** (with a one-tap **Stop** action), or an active **Floating Mic** session is running.
- **Supporting Standard Permissions:** `INTERNET` (used strictly for direct TLS BYOK AI requests and manual Market Watch public TCB report sync), `FOREGROUND_SERVICE`, `VIBRATE` (optional haptic feedback), `BIND_INPUT_METHOD` (optional **DIM Voice Keyboard**), and `BIND_QUICK_SETTINGS_TILE` (optional **DIM Guard** Quick Settings tile).

---

## 7. Additional On-Device Security Controls
- **Screenshot & Recording Block (`FLAG_SECURE`):** Enabled whenever the API key entry dialog is open, blocking screenshots and screen recording of your keys.
- **Unexported Internal Components:** Sensitive internal components (`FloatingDictationService`, `RoomRecorderService`, `MicBridgeActivity`, `DimGuardVpnService`, and `FileProvider`) are `android:exported="false"` so third-party apps cannot trigger mic/room capture, inject IPC commands, read private exports, or hijack the firewall. OS-bound services (`DictationAccessibilityService`, `GeminiVoiceImeService`, `DimGuardTileService`) are protected by system-only permissions.
- **Anti-Tapjacking:** `filterTouchesWhenObscured = true` is enabled on the app window root to defend against overlay tapjacking.
- **Cloud & ADB Backups Disabled:** `android:allowBackup="false"` together with `backup_rules.xml` and `data_extraction_rules.xml` exclude local preferences, Keystore-encrypted API keys, dictation history, daily timer counters, wellbeing streak stats, Studio metadata, and recordings from cloud backups and ADB device transfers.
- **Strict TLS Transport:** `network_security_config.xml` enforces `cleartextTrafficPermitted="false"` across the app and AI provider domains using system certificate authorities only.

---

## 8. Local Data Retention & Your Privacy Rights (GDPR / UK GDPR / International)
Only the following data is stored **exclusively on your device**:
1. Android Keystore-encrypted API keys plus local dictation preferences, custom vocabulary terms (up to 1,000), Voice Triggers, daily app time limits (`friction_app_daily_limits`), and Per-App Overlay / App Friction configurations (`dictation_settings`).
2. Local daily app timer totals resetting at midnight (`dim_daily_app_usage`) and Digital Wellbeing & Resist Streak counters resetting Weekly or Monthly (`dim_friction_wellbeing`).
3. Local Net Firewall state, per-app Wi-Fi / Mobile Data blocklists, and timed auto-unlock expiry maps (`dimguard_firewall_prefs`).
4. Optional local dictation history in `dictation_history.db`, governed by your selected **Retention Policy** (**Don't Save History (Off)**, **Delete After 24 Hours**, **Delete After 7 Days** [default], or **Keep Forever**).
5. Local Room Recorder `.m4a` files (`recordings/`) and Keystore-encrypted Studio metadata/transcripts (`recordings_meta/`), kept locally until you delete them.
6. Local Market Watch cached price snapshots and Shopping List items (`dim_market_watch` DataStore), kept locally until cleared or uninstalled.

**How to Exercise Your Rights (Access, Erasure, Withdrawal, Portability):**
- **View, Copy, Reformat & Delete History:** Copy, reformat, undo, or delete individual entries on the **Dictate** tab, or delete all entries immediately via **Settings → Clear All Saved History**.
- **Delete Studio Recordings & Transcripts:** Delete any saved recording (along with its audio file and encrypted metadata) directly inside the **Record** tab, or export transcripts (`.txt` / `.srt` / `.md`) before deleting.
- **Reset Wellbeing Streaks, Daily Limits, Firewall Rules, Triggers & Friction Lists:** Tap **Reset** on the **Digital Wellbeing & Streaks** card, reset limits to `0m` (`Always`) or clear apps/prompts in **Guard → App Friction**, tap **Allow All Apps** / **Reset Rules** in **Guard → Net Firewall**, or delete Voice Triggers in **Library → Triggers**.
- **Delete Stored API Keys:** Clear an API key field and tap **Save** in Settings to erase it immediately.
- **Withdraw Permissions / Stop Processing:** Revoke Microphone, Accessibility, Usage Access, Overlay, VPN, Notification, or Battery Exemption permissions anytime in Android System Settings, or turn off Net Firewall / App Friction directly in the **Guard** tab, notification actions, or **DIM Guard** Quick Settings tile.
- **Complete Erasure:** Uninstalling DIM permanently deletes all local preferences, daily timers, wellbeing stats, DataStore rules, SQLite dictation history, Room Recorder `.m4a` files, Studio metadata, and Android Keystore keys.
- **Provider-Side Rights:** For audio or text already transmitted directly under your BYOK API key, requests for access, deletion, or statutory privacy rights must be submitted directly to Google, Groq, or OpenAI via your API account controls.

---

## 9. Children & Age Eligibility
- **EEA / UK:** You must be **16 years or older** (or meet your member state's minimum digital consent age with verifiable parental/guardian consent).
- **All Other Regions (International):** You must be **13 years or older** (or meet the minimum age required by applicable local law, with parent/guardian consent where required, as well as complying with Google, Groq, and OpenAI account age requirements).

---

## 10. Responsible & Lawful Use + Source Audit
Users worldwide are solely responsible for obtaining **lawful consent before recording, transcribing, or diarizing another person's speech or multi-person room conversations** (including complying with one-party, two-party, or all-party recording consent laws, wiretapping/eavesdropping statutes, workplace policies, and applicable data protection, telecommunications, and cyber security regulations). All source code is open for independent security and privacy inspection under GNU GPL v3.0 at `https://github.com/MRM-24/DIM`. If future releases update this Privacy Policy, `CURRENT_TERMS_VERSION` may be incremented so you can review and acknowledge changes in-app.
