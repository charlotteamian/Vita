<div align="center">

# Vita

**Keep your health data on your phone and understand your body quietly over time.**  
*本地优先、免费开源的 Android 多源健康与生活记录应用。*

[![Latest Release](https://img.shields.io/github/v/release/charlotteamian/Vita?style=flat-square&color=0ea5e9&label=Release)](https://github.com/charlotteamian/Vita/releases/latest)
[![Android CI](https://img.shields.io/github/actions/workflow/status/charlotteamian/Vita/android-ci.yml?branch=main&style=flat-square&label=Android%20CI)](https://github.com/charlotteamian/Vita/actions/workflows/android-ci.yml)
[![Android 9+](https://img.shields.io/badge/Android-9%2B%20(API%2028)-3DDC84?style=flat-square&logo=android&logoColor=white)](#quick-start)
[![Kotlin & Compose](https://img.shields.io/badge/Kotlin%20%2B%20Compose-Material%203-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](#tech-stack--local-build)
[![License: MIT](https://img.shields.io/badge/License-MIT-22c55e?style=flat-square)](LICENSE)

[Download Latest](https://github.com/charlotteamian/Vita/releases/latest) · [Screenshots](#screenshots) · [Privacy & Data Boundaries](PRIVACY.md) · [Changelog](CHANGELOG.md) · [中文](README.md)

</div>

---

## Why Vita

- **Multi-Source Aggregation — Even Without a Watch**  
  Unifies **Garmin (Global & China)**, **Android Health Connect** (bridging Samsung Health, Mi Fitness, Fitbit, and more), **Apple Health ZIP / XML history imports**, and your **phone's built-in step sensor**—so Vita works right out of the box even with no wearable attached.
- **Understand Your Body's Rhythm**  
  Combines a **60-day personal baseline readiness score**, **4-stage sleep tracking with timezone correction**, **optional Bayesian cycle prediction**, **timestamped mood journaling**, and **custom habit tracking** on one cohesive timeline.
- **Your Data Stays Yours**  
  Local **Room SQLite** storage with Android automatic cloud/device backup disabled, **optional AES-256-GCM passphrase-encrypted SAF JSON backups**, and **one-click Clear All Data** in Settings. Optional AI insights connect directly via **9 BYOK HTTPS presets**—zero Vita backend servers, zero ads, zero tracking.

---

## Screenshots

> Screenshot slots are ready in [`docs/assets/`](docs/assets/README.md). Drop sanitized screenshots into that folder and uncomment the table below to showcase them here.

<!--
| Today Overview | Mood & Habit Logging | Data & Calendar | AI Trend Insights |
| :---: | :---: | :---: | :---: |
| ![Today Overview](docs/assets/today.png) | ![Mood & Habit Logging](docs/assets/record.png) | ![Data & Calendar](docs/assets/data.png) | ![AI Trend Insights](docs/assets/trends.png) |
-->

---

## App Overview (4 Tabs)

Vita keeps navigation focused across four core tabs (with Settings tucked cleanly into the top-right corner of the **Today** tab):

| Tab | What You Can Do |
|---|---|
| **Today** (`今日`) | View steps, workouts, sleep, heart rate, stress, Body Battery, SpO₂, and daily goals (steps, active calories, workout minutes); customize visible metric cards, review your 60-day personal baseline readiness score, daily brief, and anomaly alerts. |
| **Record** (`记录`) | Log multiple timestamped mood entries and notes per day with custom moods and flexible reminder times; create custom habits with calendar back-filling and streaks; optionally toggle cycle & spotting/symptom logging. |
| **Data** (`数据`) | Explore daily, weekly, monthly, yearly, and all-time charts plus an interactive data calendar; inspect 4-stage sleep and workout details, edit workout titles/categories/notes locally, and view parsed Garmin daily archives. |
| **Trends** (`趋势`) | Powered by **optional BYOK AI Insights**: configure your own API key in Settings to generate on-demand multi-week/long-term health trend analyses saved locally. When unconfigured, the screen guides you through setup and never uploads data in the background. |

> Additional universal settings: Dark / Light / System themes, Metric & Imperial units, customizable stride length, optional privacy screen, optional short-night-walk filter, first-launch onboarding, and an in-app Help Center.

---

## Optional AI Insights (Direct BYOK HTTPS)

AI Insights are **off by default**. Once you enter your own API key in **Settings → AI Insights** and confirm the data-sharing notice, Vita sends requests **directly over HTTPS** from your device to your chosen provider. API keys are isolated per provider and encrypted via **Android Keystore (AES-256-GCM)**, and prompts are gender-neutral and automatically adapt to your system locale (Chinese / English).

Built-in direct HTTPS presets:

| Provider | API Dialect | Default Model | Endpoint |
|---|---|---|---|
| **DeepSeek** | OpenAI Compatible | `deepseek-chat` | `https://api.deepseek.com/v1` |
| **Claude** | Anthropic Messages | `claude-sonnet-4-6` | `https://api.anthropic.com` |
| **OpenAI** | OpenAI Compatible | `gpt-5.1` | `https://api.openai.com/v1` |
| **Kimi** | OpenAI Compatible | `kimi-latest` | `https://api.moonshot.cn/v1` |
| **Qwen (通义千问)** | OpenAI Compatible | `qwen-plus` | `https://dashscope.aliyuncs.com/compatible-mode/v1` |
| **Zhipu (智谱)** | OpenAI Compatible | `glm-4.6` | `https://open.bigmodel.cn/api/paas/v4` |
| **Gemini** | OpenAI Compatible | `gemini-2.5-flash` | `https://generativelanguage.googleapis.com/v1beta/openai` |
| **OpenRouter** | OpenAI Compatible | `anthropic/claude-sonnet-4.5` | `https://openrouter.ai/api/v1` |
| **Custom** | OpenAI Compatible | User-defined | Any `https://` OpenAI-compatible URL |

---

## Quick Start

Requires **Android 9+ (API 28+)**.

1. **Install the APK**  
   Download `Vita-<version>.apk` from [GitHub Releases](https://github.com/charlotteamian/Vita/releases/latest) and install it. First launch opens an interactive **onboarding walkthrough**, and you can revisit guides anytime under **Settings → Help Center**.  
   > Existing users upgrading from earlier GitHub Releases should install directly over the current app—**do not uninstall or clear app data**. Subsequent updates can be checked and verified in **Settings → Check for Updates**.
2. **Connect Your Data Sources**  
   Choose any combination in **Account & Data Sources / Settings**:
   - **Health Connect**: Grant the health permissions you want (partial grants are supported) to pull data from Samsung Health, Mi Fitness, Fitbit, etc.
   - **Garmin Direct Sync**: Sign in directly to Garmin Global or Garmin China for incremental or historical sync.
   - **Apple Health Import**: Import an exported `export.zip` or `export.xml` archive.
   - **Phone Step Sensor**: Track daily steps directly on your phone with no wearable needed.
3. **Personalize, Back Up & Optionally Enable AI**  
   Pick your theme, unit system, daily goals, and cycle-tracking preference in **Settings**; optionally add a BYOK AI key and export an **AES-256-GCM passphrase-encrypted JSON backup** via Android SAF.

---

## Privacy & Network Boundaries

Vita runs **no backend server, no analytics, and no ads**. Your health data lives locally on your phone by default.

```mermaid
flowchart LR
    subgraph Sources["Data Sources (Local / Opt-In Sync)"]
        HC["Android Health Connect"]
        AH["Apple Health ZIP / XML"]
        Sensor["Phone Step Sensor & Manual Logs"]
        Garmin["Garmin Global / China"]
    end

    subgraph Device["Your Android Device (Local Sandbox)"]
        DB["Room SQLite Database"]
        KS["Android Keystore + DataStore"]
        SAF["SAF JSON Backup (Optional AES-256-GCM)"]
    end

    subgraph OptionalNet["Optional HTTPS Endpoints (User-Triggered Only)"]
        AI["Chosen AI Provider HTTPS API (BYOK)"]
        Weather["Open-Meteo (~11 km Coarse Coords)"]
        GH["GitHub Releases (Manual Update Check)"]
    end

    HC --> DB
    AH --> DB
    Sensor --> DB
    Garmin <-->|"Direct HTTPS"| DB
    DB <--> SAF
    DB -. "On-Demand Analysis" .-> AI
    KS -. "Per-Provider Encrypted Key" .-> AI
    Device -. "Opt-In Weather Context" .-> Weather
    Device -. "Manual Update Check" .-> GH
```

Every storage and network boundary (see full details in [PRIVACY.md](PRIVACY.md)):

| Component / Endpoint | When It Runs | Data Scope & Safeguards |
|---|---|---|
| **Local Room DB & Android Keystore** | Always on-device | All health records, logs, and encrypted secrets stay local. Android cloud backup and device transfer are disabled (`allowBackup="false"`). |
| **Garmin Sync** (`connect.garmin.com` / `connect.garmin.cn`) | Only when signed in and syncing | Direct device-to-Garmin HTTPS sync with no Vita relay server. |
| **Optional BYOK AI Insights** (User's chosen HTTPS endpoint) | Only when configured, consented, and manually triggered | Sends aggregated health summaries, mood notes, habit summaries, and (if enabled) cycle context over strict `https://`. |
| **Optional Weather** (`api.open-meteo.com`) | Only when enabled with coarse location permission | Coordinates are rounded to `0.1°` (**~11 km** coarse grid); exact GPS is never requested or transmitted. |
| **GitHub Update Check** (`api.github.com` / `github.com`) | Only when checking updates in Settings | Downloads latest release manifest & APK, verifies package ID, version code, pinned signing certificate SHA-256, and APK SHA-256 locally before handing off to Android's installer. |

You can wipe everything at any time via **Settings → Clear All Data**, which stops sensors, clears all Room tables, DataStore preferences, Keystore secrets, cached APKs, and local Garmin sessions.

---

## Tech Stack & Local Build

- **Stack**: Kotlin 2.0.21 · Jetpack Compose (Material 3) · Navigation Compose · Room 2.6.1 (KSP) · Android Health Connect · WorkManager · Jetpack DataStore · Vico 2.0 · OkHttp 4.12 · kotlinx.serialization
- **Requirements**: JDK 17, Android SDK 35 (`minSdk = 28`, `targetSdk = 35`), Python 3.10+ (for release tooling unit tests)

```bash
# Run unit tests and build Debug + R8-minified open-source Release APKs
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease

# Run Android Lint and release script unit tests
./gradlew :app:lintDebug
python3 -m unittest discover -s scripts -p 'test_*.py'
```

- Contribution workflow & coding standards: [CONTRIBUTING.md](CONTRIBUTING.md)
- Release pipeline, build types & signing verification: [docs/releases.md](docs/releases.md)
- Security model & private vulnerability reporting: [SECURITY.md](SECURITY.md)

---

## Disclaimers & License

> **Medical & Non-Contraceptive Disclaimer**: Vita is designed for personal wellness tracking and informational purposes only and is **not a medical device**. Metrics, personal baseline scores, anomaly alerts, optional cycle predictions (including fertile / low-conception-probability window estimates), and optional AI-generated insights do **not** constitute medical advice, diagnosis, or treatment, and must **never** be used for contraception or clinical decisions. Always consult a qualified healthcare professional for medical concerns.

> **Third-Party Trademarks & Unofficial Integration Disclaimer**: Garmin®, Apple Health®, Samsung Health®, Xiaomi / Mi Fitness®, Fitbit®, Google Health Connect™, and all listed AI or weather services are trademarks or registered trademarks of their respective owners. Vita is an independent, unofficial open-source project and is not affiliated with, endorsed by, or sponsored by any of these companies.

Licensed under the [MIT License](LICENSE). Copyright © 2026 Vita Contributors.
