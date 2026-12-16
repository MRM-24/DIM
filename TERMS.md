# Terms and Conditions — DIM

Effective Version: **2.0** (Terms Version **4**)  
Package ID: `com.dim.android`  
Original Creator & Copyright Holder: **MRM-24**  
Official Repository: https://github.com/MRM-24/DIM

By downloading, installing, accessing, or tapping **"Proceed"** in **DIM** (`com.dim.android`), you acknowledge that you have read, understood, and agree to be bound by these Terms and Conditions, the [Privacy Policy](PRIVACY.md), and the [GNU General Public License v3.0](LICENSE). If you do not agree, do not use the application and uninstall it from your device.

---

## 1. Open Source License & Mandatory Attribution
DIM is free, open-source software licensed under the **GNU General Public License v3.0 (GPL-3.0)** (see [LICENSE](LICENSE) and [NOTICE](NOTICE)).
- You are free to inspect, compile, run, modify, and redistribute the source code under the conditions of GPL-3.0.
- **Mandatory Attribution:** Anyone copying, forking, repackaging, or redistributing this software or derivative works (in source or compiled APK form) **must retain copyright and attribution crediting MRM-24**, preserve the repository link `https://github.com/MRM-24/DIM`, prominently document any modifications with dates, and distribute the entire derivative work under **GPL-3.0** with full Corresponding Source made available.
- **License Precedence:** Nothing in these Terms restricts your rights under GNU GPL v3.0 with respect to the source code or redistribution of the Program; if any usage provision conflicts with GPL-3.0 regarding software licensing freedoms, GPL-3.0 controls for those licensing rights.

---

## 2. Zero Developer Infrastructure & Bring-Your-Own-Key (BYOK) AI Services
- **No Developer Backend:** `MRM-24` operates no servers, remote VPN relays, cloud databases, user accounts, analytics platforms, or telemetry services.
- **Direct BYOK Architecture:** DIM's AI capabilities—voice dictation, speaker diarization, Context & Tone note reformatting, Studio room-recording transcription/diarization, AI Voice Triggers (`AI_INSTRUCTION`), AI Trigger Drafting, and manual **"Refresh Sarcastic Deck (BYOK)"** prompt generation—are client-side Bring-Your-Own-Key (BYOK) tools. You must supply your own API key from a supported third-party AI provider (**Google Gemini**, **Groq**, or **OpenAI**).
- **Temporary Large-File Uploads (Gemini Files API):** When you explicitly transcribe a Room Recorder `.m4a` file larger than `4 MB` using Google Gemini, DIM uploads the file temporarily via Gemini's Files API under your own key and deletes it immediately after processing completes or fails.
- **Billing, Quotas & Key Security:** You are solely responsible for:
  - Creating and maintaining your API account(s) directly with Google, Groq, or OpenAI.
  - All usage fees, overages, token/audio charges, rate limits, and quota limits billed to your API key.
  - Safeguarding your API keys, keeping your Android device secure, and rotating or revoking compromised keys immediately.
  - Complying with the Terms of Service, Acceptable Use Policies, and pricing rules of your chosen API provider.
- **AI Output & Speaker-Diarization Accuracy:** Speech-to-text transcription, Context & Tone reformatting, custom AI directives, and multi-speaker diarization/summaries can mishear, omit, misattribute speaker labels, or alter words—particularly across accents, overlapping speech, noisy rooms, technical identifiers, or mixed languages. **You are solely responsible for reviewing and verifying all dictated, diarized, or exported text before sending, saving, or acting on it**, especially in medical, legal, financial, or safety-critical contexts.

---

## 3. Inbuilt Room Recorder & Multi-Speaker Recording Consent
- **Local Recording Storage:** The **Record (`StudioTab`)** module saves `.m4a` audio recordings and Keystore-encrypted transcript metadata strictly locally on your device (`allowBackup="false"` excludes them from cloud/ADB backups; uninstalling the app permanently removes them). You are responsible for exporting (`.txt`, `.srt`, `.md`) and backing up any recordings or transcripts you wish to keep.
- **Lawful Recording & Multi-Person Consent:** Before recording any meeting, call, interview, lecture, or multi-person room conversation, **you are solely responsible for notifying participants and obtaining all legally required consents** (including one-party, two-party, or all-party consent rules) under applicable local, national, and international laws.

---

## 4. Local Net Firewall, Mindful App Friction, Daily Time Limits & Digital Wellbeing Disclaimers
- **Net Firewall — On-Device Packet Sink Only (Not a Privacy VPN):** DIM's **Net Firewall** uses Android's `VpnService` API solely to route blocked apps into an on-device packet sink (`DimGuardVpnService`) with zero remote VPN servers, zero traffic encryption/tunneling to third parties, and zero packet inspection. It does **not** mask your IP address, encrypt external internet traffic for third-party apps, or replace a remote VPN service.
- **Single Active Android VPN Slot:** Android permits only **one active `VpnService` app at a time**. Enabling Net Firewall will disconnect any other active VPN app, and starting another VPN app will automatically revoke DIM's local VPN session.
- **Impact of Per-App & System Rules:** Blocking apps—especially system packages, Google Play services, carrier services, messaging apps, banking/authentication apps, or work-profile components (when **Show System Apps** is enabled)—can break push notifications, calls, background sync, security updates, or app functionality. You are solely responsible for the Wi-Fi and Mobile Data rules you configure.
- **Best-Effort OS-Level Enforcement & Timed Auto-Unlock:** Local `VpnService` blocklist routing and **Net Guard Timed Auto-Unlock** (`wifi_unlock_at_json` / `mobile_unlock_at_json`) are subject to Android OS architecture, carrier/kernel behavior (such as certain privileged OS/tethering/VoLTE/captive-portal paths), and OEM battery optimization policies that may pause background services or defer idle `AlarmManager.setAndAllowWhileIdle` wakeups if unrestricted battery is not granted (expired rules are also pruned on next reload, app open, or `BootReceiver` startup). **DIM does not guarantee leak-proof or fail-closed network isolation.**
- **DIM Self-Bypass:** DIM (`com.dim.android`) automatically excludes itself from Net Firewall blocklists so your BYOK dictation, Studio diarization, and manual prompt-refresh requests continue working while Net Firewall is active.
- **Mindful App Friction, Daily App Time Limits & Digital Wellbeing Streaks Disclaimer:** **App Friction** and **Daily App Time Limits** (`Always 0m` or `1m–720m/day`) are purely local, self-directed focus tools (`DailyAppUsageTracker` + `MindfulFrictionOverlay`) paired with local **Digital Wellbeing & Resist Streak** metrics (`dim_friction_wellbeing`, resetting Weekly or Monthly). They are **not** a medical/clinical tool, parental control, enterprise MDM, or tamper-proof app lock (users may wait out the countdown, grant a temporary pass, reset local counters, revoke permissions, or turn off Accessibility). Timing estimates depend on whether optional Android **Usage Access** (`PACKAGE_USAGE_STATS`) is granted or DIM's local Accessibility session timer (`dim_daily_app_usage`, paused on screen-off) is used, and estimated minutes reclaimed are rough self-tracking estimates only. Sarcastic reflection prompts are satirical/humorous by design and fully editable/removable by you.

---

## 4b. Market Watch (Informational Price Estimates)
- **Public Reference Data Only:** The **Market** tab (**Market Watch**) provides informational Dhaka retail price ranges in Bangladeshi Taka (`৳` / BDT) based on a built-in baseline and optional manual HTTPS syncs from public Trading Corporation of Bangladesh (`tcb.gov.bd`) daily reports.
- **No Price Guarantee:** Real-world market prices fluctuate by neighborhood, stall, produce grade, and time of day. Market Watch estimates, trends, Fair Price Checker ratings, and Shopping List totals are provided strictly for personal budgeting convenience without warranty of accuracy.

---

## 5. Age Eligibility
- **EU / EEA / UK Users:** You must be **at least 16 years old** (or the minimum digital consent age permitted under applicable local law with verifiable parental/guardian consent) to use DIM.
- **All Other Regions (International):** You must be **at least 13 years old** (or the minimum age required under applicable local law, with parent or legal guardian consent and supervision where required for minors).
- You must also meet the minimum age and eligibility requirements of your chosen third-party AI provider (**Google Gemini**, **Groq**, or **OpenAI**).

---

## 6. Permissions & International Lawful Use
Permissions and legal responsibilities apply globally as follows:
- **Microphone (`RECORD_AUDIO` + `FOREGROUND_SERVICE_MICROPHONE`):** Activated **only** when you explicitly start dictation or Room Recorder and stopped immediately when recording ends or is cancelled.
- **Accessibility Service (`BIND_ACCESSIBILITY_SERVICE`):** Used strictly locally to (1) detect **non-password** focused text fields (`isPassword == false`) for the floating mic bubble and text insertion (`ACTION_SET_TEXT` first; `EXTRA_IS_SENSITIVE` clipboard fallback with restore/clear only when required; password fields and incognito IME mode ignored), and (2) optionally check foreground `packageName` only for user-selected Mindful App Friction, local daily foreground app timers, and local Resist Streak updates. Screen contents and keystrokes are never logged or uploaded.
- **Usage Access (`android.permission.PACKAGE_USAGE_STATS`) — Optional:** Disabled by default. When explicitly granted by you, queried strictly on-device **only** for apps you select under App Friction to read accurate daily system usage totals without transmitting any usage data off-device.
- **Display Over Other Apps (`SYSTEM_ALERT_WINDOW`):** Optional fallback for the floating mic bubble when Accessibility is not used.
- **VPN Service (`BIND_VPN_SERVICE`), Package Visibility (`QUERY_ALL_PACKAGES`), Boot Auto-Start (`RECEIVE_BOOT_COMPLETED`), Battery Exemption (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) & Notifications (`POST_NOTIFICATIONS`):** Used strictly locally on-device to list apps for Net Firewall, App Friction, and Overlay filters, operate the local blocklist firewall and Quick Settings tile, resume Net Firewall after reboot when configured, and display required foreground notifications for Net Firewall, Room Recorder, and Floating Mic.
- **Compliance with Applicable Laws:** You must use DIM lawfully in compliance with all applicable national and international laws, including obtaining **lawful consent before recording, transcribing, or diarizing any third party's voice or private room conversation**, complying with telecommunications, cyber security, and data protection laws, and refraining from covert surveillance, harassment, fraud, or unlawful interception.
- **Third-Party App Rules:** You are solely responsible for complying with the terms of service of any messaging, banking, workplace, examination, or gaming app in which you use voice dictation, screen overlays, mindful friction, or network blocking.

---

## 7. Anti-Cheat & Competitive Gaming Overlay Risk Warning
- Competitive online mobile games—including but not limited to **PUBG Mobile**, **BGMI**, **Call of Duty Mobile (CODM)**, and **Free Fire**—deploy automated anti-cheat systems that may flag floating screen overlays (`TYPE_ACCESSIBILITY_OVERLAY` or `SYSTEM_ALERT_WINDOW`) or active Accessibility services regardless of benign intent.
- **Required Safeguard Before Gaming:** Before launching any competitive game, open **Settings → Floating Mic Bubble → Per-App Overlay Filter → Exclude All Detected Games** (or switch to **Only Selected Apps** allowlist mode), keep games excluded from App Friction, and/or turn off **Enable Floating Mic** / Accessibility.
- **Zero Liability for Account Penalties:** The creator (`MRM-24`) is not liable for any warnings, temporary suspensions, or permanent bans issued by third-party games, apps, or platforms.

---

## 8. Android 13+ Sideload Restricted Settings
- Android 13+ and compatible OEM systems mark APKs installed outside Google Play as "Restricted" for Accessibility and Display Over Other Apps permissions by default.
- Unlocking those permissions requires explicit user confirmation in Android **App Info → three-dot menu (`⋮`) → Allow restricted settings**. This is a standard Android OS safeguard applied to sideloaded open-source software.

---

## 9. Disclaimer of Warranties ("AS IS")
TO THE MAXIMUM EXTENT PERMITTED BY APPLICABLE LAW (AND CONSISTENT WITH GNU GPL V3.0 SECTION 15), DIM IS PROVIDED **"AS IS"** AND **"AS AVAILABLE"**, WITHOUT WARRANTY OF ANY KIND, EXPRESS, IMPLIED, OR STATUTORY, INCLUDING WITHOUT LIMITATION ANY IMPLIED WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE, TITLE, NON-INFRINGEMENT, UNINTERRUPTED OPERATION, ACCURACY OF AI TRANSCRIPTION, SPEAKER DIARIZATION, OR DAILY USAGE TIMING, OR COMPLETENESS OF LOCAL FIREWALL BLOCKING OR APP FRICTION.

---

## 10. Maximum Limitation of Liability
DIM is free, personal, open-source software distributed at zero cost by an individual developer (`MRM-24`). TO THE MAXIMUM EXTENT PERMITTED BY APPLICABLE LAW (CONSISTENT WITH GNU GPL V3.0 SECTIONS 16 AND 17):
- IN NO EVENT SHALL `MRM-24` OR ANY CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, PUNITIVE, OR CONSEQUENTIAL DAMAGES WHATSOEVER—INCLUDING LOSS OF DATA OR RECORDINGS, CORRUPTED OR INACCURATE TRANSCRIPTS OR SPEAKER LABELS, THIRD-PARTY API CHARGES OR QUOTA EXHAUSTION, COMPROMISED API KEYS, DISRUPTED NETWORK CONNECTIVITY, MISSED NOTIFICATIONS, THIRD-PARTY VPN DISPLACEMENT, DEVICE MALFUNCTION, OR THIRD-PARTY APP/GAME ACCOUNT BANS OR SUSPENSIONS—ARISING OUT OF OR RELATING TO THE USE OR INABILITY TO USE THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGES.
- WHERE APPLICABLE CONSUMER OR STATUTORY LAW DOES NOT PERMIT COMPLETE EXCLUSION OF CERTAIN LIABILITIES, LIABILITY IS LIMITED TO THE MINIMUM EXTENT PERMITTED BY LAW (AND IN NO EVENT EXCEEDING ZERO FEES PAID TO THE DEVELOPER, OR THE MINIMUM STATUTORY AMOUNT).

---

## 11. Indemnification, Severability, No Waiver & Updates
- **Indemnification:** To the fullest extent permitted by applicable law, you agree to indemnify, defend, and hold harmless `MRM-24` and project contributors from and against any third-party claims, demands, damages, losses, liabilities, fines, and reasonable legal expenses arising out of or relating to: (a) your misuse of DIM; (b) unauthorized or unlawful recording of any person or room conversation without lawful consent; (c) your firewall or friction configuration or violation of third-party app, game, or API provider terms of service; or (d) your breach of these Terms or applicable law.
- **Severability:** If any provision of these Terms is determined by a court of competent jurisdiction to be invalid, illegal, or unenforceable, that provision shall be enforced to the maximum extent permissible and the remaining provisions shall remain in full force and effect.
- **No Waiver:** Any failure by `MRM-24` to enforce any right or provision of these Terms shall not constitute a waiver of that right or provision.
- **Updates:** Future releases of DIM may update these Terms or the Privacy Policy and increment `CURRENT_TERMS_VERSION` (currently `4`), requiring renewed review and acknowledgment in-app before continued use.
