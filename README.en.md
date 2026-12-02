<div align="center">

<h1>Vita</h1>

<p><strong>Local-First, Privacy-Focused Personal Health &amp; Life Tracker for Android</strong></p>

<p>
  <a href="https://github.com/charlotteamian/Vita/releases/latest"><img src="https://img.shields.io/github/v/release/charlotteamian/Vita?style=flat-square&label=Release" alt="Latest Release" /></a>
  <a href="https://github.com/charlotteamian/Vita/actions/workflows/android-ci.yml"><img src="https://github.com/charlotteamian/Vita/actions/workflows/android-ci.yml/badge.svg" alt="Android CI" /></a>
  <img src="https://img.shields.io/badge/Android-9%2B%20(API%2028%2B)-3DDC84?style=flat-square" alt="Android 9+" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue?style=flat-square" alt="MIT License" /></a>
</p>

<p>
  <a href="README.md">简体中文</a> ·
  <a href="PRIVACY.md">Privacy Notice</a> ·
  <a href="CHANGELOG.md">Changelog</a> ·
  <a href="https://github.com/charlotteamian/Vita/releases/latest">Download APK</a>
</p>

</div>

---

Vita keeps your watch, phone, and daily wellbeing records on your own device — **no self-hosted backend, no telemetry, and no ads**, so you can track and understand your health offline without creating a cloud account.

## Screenshots

| Today | Record | Data | Trends |
| :---: | :---: | :---: | :---: |
| <img src="docs/assets/today.png" alt="Today screen" width="210" /> | <img src="docs/assets/record.png" alt="Record screen" width="210" /> | <img src="docs/assets/data.png" alt="Data screen" width="210" /> | <img src="docs/assets/trends.png" alt="Trends screen" width="210" /> |

## Core Features

### 1. Supported Data Sources
- **Garmin Direct Sync**: Sync steps, heart rate, sleep stages, stress, Body Battery, and workouts directly from Garmin Global (`garmin.com`) or Garmin China (`garmin.cn`).
- **Android Health Connect**: Aggregate authorized health records written by compatible system apps.
- **Apple Health Import**: Parse `export.zip` / `export.xml` exported from iOS to migrate your historical health archive.
- **Built-in Phone Step Sensor**: Automatically fills in daily step counts using the device step sensor when you are not wearing your Garmin watch.

### 2. Four Core Tabs
- **Today**: Overview of steps, workouts, sleep, heart rate / resting HR, Body Battery & stress, status score & anomaly alerts, quick mood entry, and an optional AI daily brief.
- **Record**: Daily schedule planning, habit streaks, multi-dimensional mood journaling (with backfill and weather tags), and menstrual cycle tracking with Bayesian cycle forecasting.
- **Data**: Detailed daily charts and breakdowns for steps, heart rate, sleep, workouts, and Garmin/phone metrics.
- **Trends**: Week / month / year comparisons, long-term pattern insights, and optional AI weekly/monthly reviews.

### 3. Optional Bring-Your-Own-Key (BYOK) AI Insights
- Disabled by default; HTTPS requests are sent only to the provider you explicitly configure when you trigger an analysis. API keys are encrypted per provider with Android Keystore + AES-256-GCM.
- Supports **DeepSeek, Claude, OpenAI, Kimi, Qwen, Zhipu, Gemini, OpenRouter**, and **custom HTTPS OpenAI-compatible endpoints**.

### 4. Customization & Comfort
- Light, Dark, and System themes, English & Chinese UI, Metric/Imperial units, custom daily goals, and configurable Today cards.
- Custom mood reminder times, early-morning brief-walk filtering, and a recent-tasks screen-capture privacy toggle.

## Privacy & Backup

- **On-Device Storage & Opt-In Network**: Regular health records live in a local Room SQLite database with Android Auto Backup disabled (`allowBackup="false"`). Network calls happen only for features you enable: Garmin sync, optional coarse weather via Open-Meteo (coordinates rounded to 1 decimal place, ~11 km), your chosen AI provider, and manual GitHub Releases update checks (verified with SHA-256 and signing-certificate checks). See [PRIVACY.md](PRIVACY.md) for full details.
- **Encrypted Backup & Wipe**: Export or restore local backups as JSON via Android SAF with optional passphrase-based AES-256-GCM encryption, or clear all local data in one tap.

## Installation & Build

Download the latest signed APK from [GitHub Releases](https://github.com/charlotteamian/Vita/releases/latest).

> **Upgrade note**: Install new APKs directly over the existing version to keep your data — **do not uninstall first**, as Android deletes private app data on uninstall.

<details>
<summary>Build from source &amp; tech stack</summary>

- **Tech Stack**: Kotlin 2.0.21 · Jetpack Compose (Material 3) · Navigation Compose · Room 2.6.1 (KSP) · Android Health Connect · WorkManager · Jetpack DataStore · Vico 2.0 · OkHttp 4.12 · kotlinx.serialization
- **Requirements**: Android Studio (with JDK 17+), Android SDK Platform 35, `minSdk 28`

```bash
# Run unit tests and build Debug / Release APKs
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease

# Run Android Lint and script unit tests
./gradlew :app:lintDebug
python3 -m unittest discover -s scripts -p 'test_*.py'
```

See [CONTRIBUTING.md](CONTRIBUTING.md), [docs/releases.md](docs/releases.md), and [SECURITY.md](SECURITY.md) for more details.

</details>

## Disclaimers & License

- **Medical Disclaimer**: Health metrics, trend summaries, cycle/fertile-window forecasts, and AI outputs in Vita are for informational and personal wellness purposes only and **do not constitute medical diagnosis, treatment advice, or contraception guidance**. Consult a qualified clinician for medical concerns.
- **Third-Party Trademarks**: Garmin®, Apple Health®, Google Health Connect™, and optional AI/weather providers belong to their respective owners; Vita is an independent open-source project with no affiliation or endorsement.
- **License**: Released under the [MIT License](LICENSE).
