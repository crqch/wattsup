<p align="center">
  <img src="assets/icon.svg" width="84" height="84" alt="watts up icon">
</p>

<h1 align="center">watts up</h1>

<p align="center">
  <strong>push-ups, powered up.</strong><br>
  A free, open-source Android app that counts your push-ups hands-free,<br>
  tracks your streak, and keeps your data private.
</p>

<p align="center">
  <a href="https://github.com/crqch/wattsup/releases"><strong>Download APK</strong></a> ·
  <a href="https://wattsup.crqch.dev"><strong>Live global count</strong></a> ·
  <a href="CHANGELOG.md">Changelog</a>
</p>

<p align="center">
  <a href="LICENSE"><img alt="GPL-3.0-or-later license" src="https://img.shields.io/badge/license-GPL--3.0--or--later-0C0D0B?style=flat-square"></a>
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-C9F23C?style=flat-square&labelColor=0C0D0B">
  <img alt="Version 0.4.11" src="https://img.shields.io/badge/version-0.4.11-C9F23C?style=flat-square&labelColor=0C0D0B">
  <img alt="Kotlin + Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-C9F23C?style=flat-square&labelColor=0C0D0B">
</p>

<p align="center">
  <img src="docs/promo/hero.png" width="100%" alt="watts up screens: home, live set counting and workout summary">
</p>

## See it in action

<p align="center">
  <img src="docs/promo/demo.gif" width="720" alt="A full push-up set counted, held to finish, saved and added to the home screen in watts up">
</p>

## Why watts up?

- **Hands-free rep counting.** Place your phone flat on the floor beneath you, screen up. The front camera tracks your face moving down and back up to count clean reps automatically, with no wearables and no tapping. Prefer manual mode? `+1` is always one tap away.
- **Built to stay out of your way.** A quick get-ready countdown eases you into your set, subtle haptics confirm each rep, and a 1.5 second hold finishes the set so accidental taps never cut a workout short. Between sets, a 30 second rest timer keeps you moving.
- **Progress at a glance.** Track daily, weekly, monthly and all-time totals alongside your streak and personal bests. Scroll back through your full activity heatmap, tap any day to inspect its sets, or pin a resizable widget right to your home screen.
- **Your data stays yours.** No account, no ads, no trackers. Everything is stored locally on your phone, with easy JSON export/import and optional backup to your own Google Drive.
- **Optional global counter.** See the live worldwide push-up total from [wattsup.crqch.dev](https://wattsup.crqch.dev). Contributing your reps is completely opt-in: when enabled, only your rep count, finish time and a random install ID are sent.

<p align="center">
  <img src="docs/promo/progress.png" width="100%" alt="watts up home in dark mode, history progress view and workout log on phone mockups">
</p>

<p align="center">
  <img src="docs/promo/settings.png" width="100%" alt="watts up settings in light and dark themes on phone mockups">
</p>

<p align="center">
  <img src="docs/promo/widgets.png" width="100%" alt="watts up home screen widgets in wide, compact and stacked sizes">
</p>

Want to see more? Browse [`docs/screenshots/`](docs/screenshots) for onboarding, rest mode, manual mode, the counting guide and the server dashboard.

## Download & install

Grab the latest APK (**v0.4.11**) from the [Releases page](https://github.com/crqch/wattsup/releases). Requires **Android 8.0 or newer**.

| Edition | Best for | What's included |
| --- | --- | --- |
| **Full** *(recommended)* | Most phones | Hands-free front-camera counting + manual `+1` |
| **Lite** | Camera-free or low-storage devices | Manual `+1` only, no camera permissions, tiny APK |

> **Switching later?** Both editions share the same app ID and signing key, so you can switch between Full and Lite without losing your workouts, streaks or settings.

## Privacy in brief

- **Camera:** Frames are processed entirely on your phone and are never saved or uploaded.
- **Storage:** Workouts stay on your device unless you manually export a backup or connect your own Google Drive.
- **Global counter:** Off by default. Turning it off at any time clears anything waiting to be sent.

Read the full [privacy policy](docs/PRIVACY.md) for details.

---

## For developers

<details>
<summary><strong>Build & run from source</strong></summary>

### Server (Bun 1.x, zero runtime npm dependencies)

```bash
cd server
bun install
bun start        # http://localhost:8787
```

### Android app (JDK 17+, Android SDK 35)

```bash
./gradlew :app:assembleFullDebug
./gradlew :app:assembleLiteDebug
```

To point a debug build at your local server, pass `-PwattsupServerUrl=http://10.0.2.2:8787`.

### Tests

```bash
./gradlew :app:testFullDebugUnitTest   # 207 tests
./gradlew :app:testLiteDebugUnitTest   # 210 tests
cd server && bun test                  # 16 tests
```

### Project structure

* `app/`: Android app (Kotlin, Jetpack Compose, Room) with `full` and `lite` flavors
* `server/`: Realtime global counter and live dashboard (Bun, TypeScript, SQLite)
* `docs/`: Privacy policy, API and Drive docs, screenshots, promo art and font licences
* `PLAN.md`: Product, design system, counting algorithm and engineering plan
* `CHANGELOG.md`: Version history

Dig deeper: [Server API](docs/API.md) · [Google Drive setup](docs/GOOGLE_DRIVE.md) · [Detector review](docs/DETECTOR_REVIEW.md) · [Achievements](docs/ACHIEVEMENTS.md) · [Engineering plan](PLAN.md)

</details>

## Licence & credits

Licensed under **GPL-3.0-or-later**. Copyright (C) 2026 watts up contributors. The **watts up** name and logo are project branding and may not be used to brand modified versions.

Typography uses [Plus Jakarta Sans](https://github.com/tokotype/PlusJakartaSans) and [JetBrains Mono](https://www.jetbrains.com/lp/mono/) under the SIL Open Font License (see [`docs/licenses/`](docs/licenses)). All icons, illustrations and screen artwork are original to this project. No trackers, no ads, no third-party analytics.
