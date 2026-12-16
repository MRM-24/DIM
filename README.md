<div align="center">
  <img src="app/src/main/res/drawable-nodpi/brand_logo.png" width="96" alt="DIM Logo" />
  <h1>DIM</h1>
  <p>
    <strong>Version 3.0</strong> (<code>com.dim.android</code>, <code>versionCode = 3</code>) ·
    Open-Source Android <strong>AI Voice Dictation</strong>, <strong>Notes &amp; Diarized Room Studio</strong>,
    <strong>Local No-Root Net Guard Firewall</strong>, <strong>Mindful App Friction</strong>,
    <strong>Market &amp; Expense Watch</strong>, <strong>Daily News &amp; Freebies</strong>, and <strong>Repo Radar</strong> by <strong>MRM-24</strong>
  </p>
  <p>
    <strong>Android 8.0+ (API 26–36)</strong> ·
    <strong>Zero Telemetry</strong> ·
    <strong>GPL-3.0</strong> ·
    <a href="https://github.com/MRM-24/DIM">GitHub</a> ·
    <a href="https://github.com/MRM-24/DIM/releases">Releases</a> ·
    <a href="PRIVACY.md">Privacy Policy</a> ·
    <a href="TERMS.md">Terms</a>
  </p>
</div>

**DIM** is an open-source, privacy-first Android suite built with Kotlin, Jetpack Compose, and Material 3 (`minSdk 26`, `compileSdk 36`, `targetSdk 36`) supporting **AMOLED Dark**, **Light**, and **Classic Glass** themes — bringing together Bring-Your-Own-Key (BYOK) AI voice dictation, Banglish normalization, Voice Keyboard, Floating Mic Bubble, Voice Triggers, Quick Notes, an inbuilt `.m4a` Room Recorder with multi-speaker diarization and time-synced playback, a local no-root per-app VPN firewall, Mindful App Friction with Daily App Time Limits and Resist Streaks, Dhaka Market & Expense tracking, Daily News & Freebies, and GitHub Repo Radar.

---

## App Navigation Overview

DIM is organized into 5 bottom navigation tabs plus a dedicated Settings view, Home Screen Widget, and Quick Settings Tiles:

1. **Voice** (`VoiceHubTab`) — Unified top segmented bar with four workspaces:
   - **Dictate**: BYOK Quick Mic Test, Diarize toggle, Context & Tone modes, setup readiness chips, Banglish override learning, and AES-256-GCM encrypted dictation history.
   - **Notes**: On-device structured notes with color tags, categories, and 1-tap export from dictation, diarized meeting minutes, News, or Radar.
   - **Record**: Background-safe `.m4a` Room Recorder with live waveform bars, Pause/Resume, Bookmark Moment pins, BYOK diarization, time-synced `-10s` / `+10s` lyrics player, speaker aliases, and `.txt` / `.srt` / `.md` export.
   - **Library**: Custom Vocabulary dictionary (up to 1,000 terms) and Voice Triggers (offline Text Snippets + custom AI Prompt Directives).
2. **Guard** (`GuardHubTab`) — Segmented network and digital-wellbeing shield:
   - **Net Firewall**: Local no-root `VpnService` per-app Wi-Fi / Mobile Data blocklist with Timed Auto-Unlock countdowns (`AlarmManager.setAndAllowWhileIdle`).
   - **App Friction & Wellbeing**: Selective mindful launch friction overlay, per-app and bulk Daily App Time Limits, Focus Schedules, offline + optional BYOK prompt deck, and local Weekly/Monthly Resist Streaks.
3. **Market** (`MarketWatchTab`) — 70-item Dhaka retail price catalog with offline cache, live TCB `.xlsx` price sync, shopping budget dock, Market tools, and Voice Expense Ledger.
4. **News** (`NewsHubTab`) — Curated daily news feed with deduplication and offline-cached reading, plus a **Freebies** sub-tab and 1-tap Save to Notes.
5. **Radar** (`RepoRadarTab`) — Curated open-source GitHub repository discovery with 1-tap Save to Notes.
6. **Settings & System Surfaces** — `SettingsTab` (top-bar toggle) for **AMOLED Dark / Light / Classic Glass** themes, BYOK keys (Gemini, Groq, OpenAI), audio input routing, Commute Brief settings, Voice Keyboard, Floating Mic Bubble filtering, JSON backup/restore, and Help/Legal dialogs — alongside **Home Screen Widget** (`DimQuickWidgetProvider`) and Quick Settings tiles (**DIM Guard**, **Voice Note**, **Hands-Free**).

---

## Highlights & Features (v3.0)

### Seamless In-Place Upgrade (`v1.0` / `v2.0` → `v3.0`)
- **Same Package ID:** `DIM v3.0` keeps `applicationId = "com.dim.android"` and increments `versionCode = 3` (`versionName = "3.0"`). When signed with the same release keystore, updating over `v1.0` / `v2.0` preserves local settings, encrypted keys, history, rules, notes, and streaks in place (`CURRENT_TERMS_VERSION = 4` prompts review when upgrading from older terms versions).

### Themes & Core Workspaces
Choose between **AMOLED Dark** (pitch-black `#010102` + burnished gold `#F2B94B`), **Light**, and **Classic Glass** (`#090A0F` + `#F7B731`) under a unified `BrandedTopBar` showing live **Guard** (`Guard` / `Guard · N`) and **Dictation** (`Gemini` / `Groq` / `OpenAI`) status pills:

1. **Voice (`VoiceHubTab`: Dictate, Notes, Record, Library)**
   - **Quick Setup & Diagnostics:** One-tap readiness checklist for API Key, Microphone, Text-Box Detector (Accessibility), Unrestricted Battery, optional Overlay Fallback, and Voice Keyboard (with an Android 13+ Restricted Settings helper).
   - **Quick Mic Test & Live Captions:** Test microphone input with Quiet-Mic AGC boost, live audio level meter, streaming captions, audio input routing / Commute voice options, Mute/Cancel controls, and instant copy.
   - **Speaker Diarization Mode (`Diarize`):** Optional multi-speaker turn formatting (`Speaker 1: ...`, `Speaker 2: ...`) right from dictation via Gemini, Groq, or OpenAI.
   - **Context & Tone Modes + Banglish + Voice Trigger Pipeline + 1-Tap Reformat & Undo:** Switch between **Clean**, **Formal Email**, **Bullet Summary**, **Casual Chat**, and **Academic** on the Dictate tab, Voice Keyboard, or Settings. Applies offline Text Snippets, Banglish normalization overrides, and custom AI Prompt Triggers automatically, preserves `snake_case`, `camelCase`, CLI flags, and custom vocabulary, and lets you reformat or **Undo** any saved history card anytime.
   - **Searchable Encrypted History & Notes:** Local SQLite history (`dictation_history.db`) encrypted via Android Keystore AES-256-GCM with configurable retention (`Don't Save`, `24 Hours`, `7 Days`, `Keep Forever`), plus tagged local `NotesTab` notes.
   - **Room Recorder & Diarized Studio (`StudioTab`):** Background-safe `.m4a` foreground recorder (`RoomRecorderService`, `MPEG_4` / `AAC`, 44.1 kHz, 96 kbps) with live waveform bars, `MM:SS` timer, Start / Pause / Resume, **Bookmark Moment** pins, BYOK diarization & summary + Meeting Minutes export to Notes, Time-Synced Lyrics / Subtitle Player (`-10s` / `+10s` jumps, `1x`–`2x` speed, Speaker Rename), and `.txt` / `.srt` / `.md` export.
   - **Library (`LibraryTab`):** Store up to **1,000 Custom Vocabulary** terms and create, edit, toggle, or AI-draft **Voice Triggers** (`PHRASE`, `EXACT`, `PREFIX`; offline `SNIPPET` or custom `AI_INSTRUCTION`).

2. **Guard (`GuardHubTab` — Segmented Net Firewall + App Friction, Daily Timers & Digital Wellbeing)**
   - **Net Firewall (`GuardTab` — Local-Only `VpnService` Blocklist):**
     - Uses `VpnService.Builder.addAllowedApplication` **strictly for blocked apps**, routing them into an on-device TUN packet sink with zero remote servers, zero packet forwarding, and zero traffic logging. Allowed apps bypass the VPN completely with zero speed loss or extra battery drain.
     - Independent per-app **Wi-Fi** and **Mobile Data** toggles with real-time `ConnectivityManager.NetworkCallback` switching, mandatory `com.dim.android` self-bypass (never blocks BYOK AI calls even when 0 apps are blocked), Quick Settings tile (**DIM Guard**), boot auto-start, battery & OEM App Launch shortcuts, search, `All` / `Blocked` / `User` / `System Apps` filters, **Allow All Apps**, and **Reset Rules**.
     - **Timed Auto-Unlock (`FirewallBlockTimerDialog`):** Tap any app row (or **Set Timer on Blocked Apps** in the hero menu) to configure per-app or bulk temporary block durations (`Always 0m`, `15m`, `30m`, `1h`, `2h`, `4h`, `8h`, `24h`, or custom `1–1440m`) independently for **Wi-Fi**, **Mobile Data**, or **Both**, with live countdown indicators (`N timed` pill / `Auto-unlocks in ...`) and automatic Doze-safe unblocking via `AlarmManager.setAndAllowWhileIdle` (`ACTION_RELOAD`) using zero extra permissions and zero remote servers.
   - **App Friction, Daily Time Limits & Digital Wellbeing (`MindfulFrictionTab`):**
     - **Daily App Time Limits (`DailyAppUsageTracker`):** Set per-app or bulk daily allowances (`Always 0m`, `15m`, `30m`, `45m`, `1h`, `1.5h`, `2h`, or custom `1–720m/day`) before mindful friction prompts appear, including live usage progress bars per app and a mid-session timer check when an active session hits its daily allowance.
     - **Dual Local Timing:** Works out of the box using DIM's local Accessibility foreground session timer (`dim_daily_app_usage`, paused immediately on `ACTION_SCREEN_OFF` and reset daily at midnight), plus optional **Usage Access (`PACKAGE_USAGE_STATS`)** if you choose to grant it for exact system-wide daily app usage parity (queried strictly on-device **only** for friction-selected apps, with zero off-device transmission).
     - **Digital Wellbeing & Resist Streaks (`DigitalWellbeingStreakCard`):** Tracks local attempts, resisted opens, focus rate, current & best resist streak, estimated minutes reclaimed, and per-app breakdown in `dim_friction_wellbeing` `SharedPreferences`—with automatic **Weekly** (Monday) or **Monthly** (1st of month) resets, manual reset, Focus Schedules, and an optional **Open Phone Wellbeing** shortcut when available on the device.
     - **Selective Mindful Launch Overlay:** Intercepts only apps you toggle ON using `DictationAccessibilityService` checking foreground `packageName` locally (**never reads screen text or keystrokes; zero background network workers**). Displays `MindfulFrictionOverlay` with your live streak encouragement, daily timer status when reached, animated wait countdown (`3s`–`15s`), **Stay Focused (Go Home)**, and temporary timed passes (`2m`–`30m`).
     - **Prompt Deck:** Ships with **30+ built-in offline sarcastic reflection prompts** plus custom prompt editing and a strictly manual, user-tapped **"Refresh Sarcastic Deck (BYOK)"** button.

3. **Market (`MarketWatchTab` — Dhaka Retail Price Tracker, Shopping Budget & Voice Expense Ledger)**
   - **70-Item English Dhaka Catalog:** Browse vegetables, fish, meat, rice, cooking oil, lentils, eggs, and spices with custom produce icons and subtle Romanized local hints (e.g., *Alu*, *Lomba Begun*, *Lal Shak*).
   - **Live TCB Sync & Offline Cache:** Works offline out of the box and caches synced prices + shopping lists in Jetpack DataStore (`dim_market_watch`). Tap **Sync Live** to fetch and natively parse public Trading Corporation of Bangladesh (`tcb.gov.bd`) `.xlsx` reports with automatic Bangla-to-English translation.
   - **Shopping List, Expense Ledger & Market Tools:** Interactive shopping budget with custom weight/quantity controls, floating live total dock, **Voice Expense Ledger** (`ExpenseLedgerPanel`), **Best Value Today** highlights, **500g Portion Guide**, **Fair Price Checker**, **Market Price Quiz**, and **6-Season Produce Calendar**.

4. **News & Radar (`NewsHubTab` + `RepoRadarTab`)**
   - **News & Freebies (`NewsHubTab`):** Fetch and deduplicate curated daily stories (`NewsFeedFetcher`, `NewsDeduplicator`), browse **Freebies**, and save stories directly into **Notes**.
   - **Repo Radar (`RepoRadarTab`):** Discover curated open-source repositories (`RadarFetcher`) and save favorites directly into **Notes**.

5. **Settings (`SettingsTab`)**
   - Appearance (**AMOLED Dark**, **Light**, **Classic Glass**), multi-provider BYOK API keys & models (**Google Gemini**, **Groq**, **OpenAI**), Audio Input Routing & Hands-Free / Commute settings, default **Speaker Diarization**, Transcription & Tone defaults, Language presets (`Auto-Detect (85+)`, `English + Bangla`, `Bangla (bn-BD)`, `English (en-US)`), Quiet-Mic AGC Boost, Clipboard Privacy Guard, **DIM Voice Keyboard**, **Floating Mic Bubble** (size `38–72 dp`, opacity `30%–100%`, trigger mode, Per-App Overlay Filter), Retention Policy, JSON Backup & Restore, Net Firewall & App Friction quick controls, Security Hardening summary, built-in **API Key Guides**, searchable **FAQ**, and **Terms / Privacy / License** viewer.

---

## Security & Privacy Architecture

- **Zero Backend, Zero Telemetry, Zero Silent Background Workers:** No developer servers, no remote VPN relays, no analytics/ad SDKs, no cookies, and no `WorkManager` / background network polling.
- **Android Keystore AES-256-GCM Encryption:** All BYOK API keys (`dictation_settings`), saved dictation transcripts (`dictation_history.db`), and Studio recording metadata/diarized transcripts (`recordings_meta/`) are encrypted at rest via `KeystoreCrypto`.
- **On-Device Hardening:** `FLAG_SECURE` on the API key dialog, `filterTouchesWhenObscured` anti-tapjacking, `allowBackup="false"` + backup/extraction exclusion rules, strict TLS (`cleartextTrafficPermitted="false"`), URL/credential scrubbing in errors, unexported internal components (`FloatingDictationService`, `RoomRecorderService`, `MicBridgeActivity`, `DimGuardVpnService`, `FileProvider`), and strict password/incognito field bypass (`isPassword`, `IME_FLAG_NO_PERSONALIZED_LEARNING`, `EXTRA_IS_SENSITIVE` clipboard fallback with auto-restore).
- Read full legal & privacy disclosures: [PRIVACY.md](PRIVACY.md) · [TERMS.md](TERMS.md) · [NOTICE](NOTICE) · [LICENSE](LICENSE)

---

## Permissions Overview

| Permission | Purpose | Scope / Safeguard |
|---|---|---|
| `RECORD_AUDIO` (+ `FOREGROUND_SERVICE_MICROPHONE`) | Voice capture during dictation & Room Recorder | Active **only** while dictating or recording; never passive or on boot |
| `BIND_ACCESSIBILITY_SERVICE` | Floating Mic cursor insertion, optional App Friction & local daily timer | Ignores password fields; friction/timer checks foreground `packageName` only; never logs/uploads screen contents |
| `PACKAGE_USAGE_STATS` (Usage Access — Optional) | Exact system-wide daily usage totals for Daily App Time Limits | Disabled by default; queried locally **only** for friction-selected apps (`frictionTargetApps`); zero off-device upload |
| `SYSTEM_ALERT_WINDOW` | Optional fallback floating mic overlay | Not needed when Accessibility Service, Room Recorder, Net Firewall, or Voice Keyboard is used |
| `BIND_VPN_SERVICE` (+ `FOREGROUND_SERVICE_SPECIAL_USE`) | Local Net Firewall blocklist TUN packet sink | 100% on-device; zero remote servers; excludes `com.dim.android` |
| `QUERY_ALL_PACKAGES` | List apps in **Net Firewall**, **App Friction**, & **Overlay Filter** | Read locally on-device only; never transmitted |
| `RECEIVE_BOOT_COMPLETED` | Auto-start Net Firewall after reboot/app update | Runs only if firewall + Auto-Start on Boot + VPN consent are enabled |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Optional unrestricted background reliability | Prevents OEM battery killers from pausing Net Firewall / Room Recorder / Accessibility |
| `POST_NOTIFICATIONS` | Foreground service status notifications | Silent low-priority status for active Net Firewall, Room Recorder, & Floating Mic |
| `INTERNET` & `ACCESS_NETWORK_STATE` | Direct TLS BYOK AI calls & Wi-Fi/Mobile detection | Connects only on explicit user action to Gemini, Groq, or OpenAI with your API key |

> **Android 13+ Sideload Note:** For APKs installed outside Google Play, unlock Accessibility/Overlay under Android **App Info → `⋮` menu → Allow restricted settings**.

---

## Building from Source

### Prerequisites
- **JDK 17** (configured via `jvmToolchain(17)`)
- **Gradle 9.1.0** (included via Gradle Wrapper `./gradlew` / `.\gradlew.bat`)
- **Android SDK** (`compileSdk 36`, `minSdk 26`, `targetSdk 36`)

### Debug & Unit Tests (No Keystore Required)
```bash
# Linux / macOS
./gradlew testDebugUnitTest lintDebug assembleDebug
```
```powershell
# Windows PowerShell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```
- Debug APK output: `app/build/outputs/apk/debug/DIM-debug.apk`

### Signed Release Build (Local `keystore.properties`)
Release builds enable R8 code shrinking (`isMinifyEnabled = true`), resource shrinking (`isShrinkResources = true`), and `vcsInfo { include = false }`.

1. Generate a private release keystore **outside** the repository (or anywhere gitignored):
   ```bash
   keytool -genkeypair -v -keystore ../dim-release.jks -alias dim_release -keyalg RSA -keysize 4096 -validity 10000
   ```
2. Create `keystore.properties` in the repository root (`<repo-root>/keystore.properties` — **gitignored; never commit this file or `*.jks` files**):
   ```properties
   storeFile=../dim-release.jks
   storePassword=your_keystore_password
   keyAlias=dim_release
   keyPassword=your_key_password
   ```
   *(Alternatively, set `DIM_KEYSTORE_PATH`, `DIM_KEYSTORE_PASSWORD`, `DIM_KEY_ALIAS`, and `DIM_KEY_PASSWORD` environment variables.)*
3. Build the signed release APK:
   ```bash
   # Linux / macOS
   ./gradlew assembleRelease
   ```
   ```powershell
   # Windows PowerShell
   .\gradlew.bat assembleRelease
   ```
- Release APK output: `app/build/outputs/apk/release/DIM-release.apk`

---

## GitHub Actions CI & Secrets

The workflow [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) (**Build DIM APK**) runs on `push` / `pull_request` (`main`, `master`) and manual `workflow_dispatch`:
- Always executes `./gradlew testDebugUnitTest lintDebug assembleDebug --stacktrace` and uploads **`DIM-debug-apk`** (`DIM-debug.apk`).
- To also build and upload the signed Release APK artifact (**`DIM-V2.0-release-apk`** → `DIM-V2.0-release.apk`), configure all four secrets under **GitHub Repository → Settings → Secrets and variables → Actions**:
  - `DIM_KEYSTORE_BASE64` — Base64-encoded release `.jks` keystore (`base64 -w 0 dim-release.jks` on Linux/macOS, or `[Convert]::ToBase64String([IO.File]::ReadAllBytes("dim-release.jks"))` in PowerShell)
  - `DIM_KEYSTORE_PASSWORD` — Keystore password
  - `DIM_KEY_ALIAS` — Signing key alias
  - `DIM_KEY_PASSWORD` — Signing key password

---

## License & Mandatory Attribution

Licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE) and [NOTICE](NOTICE).  
Anyone copying, forking, repackaging, or redistributing DIM or derivative works (in source or compiled APK form) must **retain copyright notices crediting MRM-24**, preserve the repository link (`https://github.com/MRM-24/DIM`), document modifications with dates, and distribute derivative works under **GPL-3.0** with full Corresponding Source.
