# DIM

> **Version 1.0** (`com.dim.android`) · Open-Source Android **AI Voice Dictation**, **Diarized Room Studio**, **Local No-Root Net Guard Firewall**, and **Mindful App Friction & Digital Wellbeing** by **MRM-24**

**DIM** is an open-source, privacy-first Android suite built with Kotlin, Jetpack Compose, and Material 3 (`minSdk 26`, `compileSdk 36`, `targetSdk 36`) inside a **5-tab obsidian-gold Glassmorphism UI** — delivering Bring-Your-Own-Key (BYOK) AI voice dictation, Voice Keyboard, Floating Mic Bubble, Voice Triggers, an inbuilt `.m4a` Room Recorder with multi-speaker diarization and time-synced playback, a local no-root per-app VPN firewall, and selective Mindful App Friction with local Digital Wellbeing & Resist Streaks.

- **Official Repository & Releases:** [github.com/MRM-24/DIM](https://github.com/MRM-24/DIM) · [Releases](https://github.com/MRM-24/DIM/releases)

---

## Highlights & Features (v1.0)

### 5-Tab Glassmorphism Architecture
Navigate seamlessly across `FloatingGlassNavigationBar` under a unified `BrandedTopBar` showing live **Guard** (`Guard` / `Guard · N`) and **Dictation** (`Gemini` / `Groq` / `OpenAI`) status pills:

1. **Dictate (`HomeTab`)**
   - **Quick Setup & Diagnostics:** One-tap readiness checklist for API Key, Microphone, Text-Box Detector (Accessibility), Unrestricted Battery, optional Overlay Fallback, and Voice Keyboard (with an Android 13+ Restricted Settings helper).
   - **Quick Mic Test & Live Captions:** Test microphone input with Quiet-Mic AGC boost, live audio level meter, streaming captions, Mute/Cancel controls, and instant copy.
   - **Speaker Diarization Mode (`Diarize`):** Optional multi-speaker turn formatting (`Speaker 1: ...`, `Speaker 2: ...`) right from dictation via Gemini, Groq, or OpenAI.
   - **Context & Tone Modes + Voice Trigger Pipeline + 1-Tap Reformat & Undo:** Switch between **Clean**, **Formal Email**, **Bullet Summary**, **Casual Chat**, and **Academic** on the Dictate tab, Voice Keyboard, or Settings. Applies offline Text Snippets and custom AI Prompt Triggers automatically, preserves `snake_case`, `camelCase`, CLI flags, and custom vocabulary, and lets you reformat or **Undo** any saved history card anytime.
   - **Searchable Encrypted History:** Local SQLite history (`dictation_history.db`) encrypted via Android Keystore AES-256-GCM with configurable retention (`Don't Save`, `24 Hours`, `7 Days`, `Keep Forever`).

2. **Record (`StudioTab` — Inbuilt Room Recorder & Diarized Studio)**
   - **Background-Safe Room Recorder (`RoomRecorderService`):** Captures `.m4a` audio (`MPEG_4` / `AAC`, 44.1 kHz, 96 kbps) as a foreground microphone service with live animated waveform bars, `MM:SS` timer, Start / Pause / Resume, **Bookmark Moment** pins, and Stop & Save.
   - **BYOK Multi-Speaker Diarization & Summary (`DiarizationClient`):** Transcribe and diarize saved room recordings into timestamped speaker turns + an AI summary using **Google Gemini** (`gemini-3.5-flash` with automatic Gemini Files API upload + immediate `DELETE` cleanup for recordings > 4 MB), **Groq** (`verbose_json` + `openai/gpt-oss-20b`), or **OpenAI** (`whisper-1` + `gpt-4o-mini`).
   - **Time-Synced Lyrics / Subtitle Player (`RoomAudioPlayer`):** Scrubber slider, **`-10s`** / **`+10s`** jumps, `1x` / `1.25x` / `1.5x` / `2x` playback speed, Auto-Scroll Sync, tap any transcript line to jump straight to that moment, and **Speaker Rename** aliases (`Speaker 1` → e.g. `Alex`).
   - **Transcript Export:** Copy formatted text, **Share** via system share sheet (`FileProvider` scoped to temporary cache `exports/`), or **Save As** `.txt`, `.srt` subtitles, or `.md`.

3. **Guard (`GuardHubTab` — Segmented Net Firewall + App Friction & Digital Wellbeing)**
   - **Net Firewall (`GuardTab` — Local-Only `VpnService` Blocklist):**
     - Uses `VpnService.Builder.addAllowedApplication` **strictly for blocked apps**, routing them into an on-device TUN packet sink with zero remote servers, zero packet forwarding, and zero traffic logging. Allowed apps bypass the VPN completely with zero speed loss or extra battery drain.
     - Independent per-app **Wi-Fi** and **Mobile Data** toggles with real-time `ConnectivityManager.NetworkCallback` switching, mandatory `com.dim.android` self-bypass (never blocks BYOK AI calls even when 0 apps are blocked), Quick Settings tile (**DIM Guard**), boot auto-start, battery & OEM App Launch shortcuts, search, `All` / `Blocked` / `User` / `System Apps` filters, **Allow All Apps**, and **Reset Rules**.
   - **App Friction & Digital Wellbeing (`MindfulFrictionTab`):**
     - **Digital Wellbeing & Resist Streaks (`DigitalWellbeingStreakCard`):** Tracks local attempts, resisted opens, focus rate, current & best resist streak, estimated minutes reclaimed, and per-app breakdown in `dim_friction_wellbeing` `SharedPreferences`—with automatic **Weekly** (Monday) or **Monthly** (1st of month) resets, manual reset, and an optional **Open Phone Wellbeing** shortcut when available on the device (**zero `PACKAGE_USAGE_STATS` permission and zero telemetry**).
     - **Selective Mindful Launch Overlay:** Intercepts only apps you toggle ON using `DictationAccessibilityService` checking foreground `packageName` locally (**never reads screen text or keystrokes; zero background network workers**). Displays `MindfulFrictionOverlay` with your live streak encouragement, animated wait countdown (`3s`–`15s`), **Stay Focused (Go Home)**, and temporary timed passes (`2m`–`30m`).
     - **Prompt Deck:** Ships with **30+ built-in offline sarcastic reflection prompts** plus custom prompt editing and a strictly manual, user-tapped **"Refresh Sarcastic Deck (BYOK)"** button.

4. **Library (`LibraryTab` — Segmented Dictionary + Voice Triggers)**
   - **Dictionary (`DictionaryTab`):** Store up to **1,000 Custom Vocabulary** terms (plus quick suggestions) for names, technical jargon, and multilingual/Banglish accuracy.
   - **Triggers:** Create, edit, toggle, and delete **Voice Triggers** (`PHRASE`, `EXACT`, `PREFIX`) supporting both offline **Text Snippets** (`SNIPPET`) and **Custom AI Prompt Triggers** (`AI_INSTRUCTION`, including an optional **AI Draft Instruction** helper).

5. **Settings (`SettingsTab`)**
   - Multi-provider BYOK API keys & models (**Google Gemini**, **Groq**, **OpenAI**), default **Speaker Diarization**, Transcription & Tone defaults, Language presets (`Auto-Detect (85+)`, `English + Bangla`, `Bangla (bn-BD)`, `English (en-US)`), Quiet-Mic AGC Boost, Silence Auto-Stop, **DIM Voice Keyboard**, **Floating Mic Bubble** (size `38–72 dp`, opacity `30%–100%`, trigger mode, Per-App Overlay Filter with 1-tap **Exclude All Detected Games**), Retention Policy, Net Firewall & App Friction quick controls, Security Hardening summary, built-in **API Key Guides**, searchable **FAQ**, and **Terms / Privacy / License** viewer.

---

## Security & Privacy Architecture

- **Zero Backend, Zero Telemetry, Zero Silent Background Workers:** No developer servers, no remote VPN relays, no analytics/ad SDKs, no cookies, no `PACKAGE_USAGE_STATS` permission, and no `WorkManager` / background network polling.
- **Android Keystore AES-256-GCM Encryption:** All BYOK API keys (`dictation_settings`), saved dictation transcripts (`dictation_history.db`), and Studio recording metadata/diarized transcripts (`recordings_meta/`) are encrypted at rest via `KeystoreCrypto`.
- **On-Device Hardening:** `FLAG_SECURE` on the API key dialog, `filterTouchesWhenObscured` anti-tapjacking, `allowBackup="false"` + backup/extraction exclusion rules, strict TLS (`cleartextTrafficPermitted="false"`), URL/credential scrubbing in errors, unexported internal components (`FloatingDictationService`, `RoomRecorderService`, `MicBridgeActivity`, `DimGuardVpnService`, `FileProvider`), and strict password/incognito field bypass (`isPassword`, `IME_FLAG_NO_PERSONALIZED_LEARNING`, `EXTRA_IS_SENSITIVE` clipboard fallback with auto-restore).
- Read full legal & privacy disclosures: [PRIVACY.md](PRIVACY.md) · [TERMS.md](TERMS.md) · [NOTICE](NOTICE) · [LICENSE](LICENSE)

---

## Permissions Overview

| Permission | Purpose | Scope / Safeguard |
|---|---|---|
| `RECORD_AUDIO` (+ `FOREGROUND_SERVICE_MICROPHONE`) | Voice capture during dictation & Room Recorder | Active **only** while dictating or recording; never passive or on boot |
| `BIND_ACCESSIBILITY_SERVICE` | Floating Mic cursor insertion & optional App Friction | Ignores password fields; friction checks foreground `packageName` only; never logs/uploads screen contents |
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
2. Create `keystore.properties` in the repository root (`D:\AI\WEB\DIM\keystore.properties` — **gitignored; never commit this file or `*.jks` files**):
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
- To also build and upload the signed Release APK artifact (**`DIM-V1.0-release-apk`** → `DIM-V1.0-release.apk`), configure all four secrets under **GitHub Repository → Settings → Secrets and variables → Actions**:
  - `DIM_KEYSTORE_BASE64` — Base64-encoded release `.jks` keystore (`base64 -w 0 dim-release.jks` on Linux/macOS, or `[Convert]::ToBase64String([IO.File]::ReadAllBytes("dim-release.jks"))` in PowerShell)
  - `DIM_KEYSTORE_PASSWORD` — Keystore password
  - `DIM_KEY_ALIAS` — Signing key alias
  - `DIM_KEY_PASSWORD` — Signing key password

---

## License & Mandatory Attribution

Licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE) and [NOTICE](NOTICE).  
Anyone copying, forking, repackaging, or redistributing DIM or derivative works (in source or compiled APK form) must **retain copyright notices crediting MRM-24**, preserve the repository link (`https://github.com/MRM-24/DIM`), document modifications with dates, and distribute derivative works under **GPL-3.0** with full Corresponding Source.
