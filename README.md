<p align="center">
  <img src="assets/icon.svg" width="84" height="84" alt="watts up icon">
</p>

<h1 align="center">watts up</h1>

<p align="center"><strong>push-ups, powered up.</strong><br>
An open-source Android app that counts your push-ups hands-free, keeps your streak going,<br>
and shows you the world pushing with you. Only if you feel like sharing.</p>

<p align="center">
  <a href="https://github.com/crqch/wattsup/releases"><strong>Download the app</strong></a> ·
  <a href="https://wattsup.crqch.dev"><strong>Live global count</strong></a> ·
  <a href="CHANGELOG.md">Changelog</a>
</p>

<p align="center">
  <a href="LICENSE"><img alt="GPL-3.0-or-later license" src="https://img.shields.io/badge/license-GPL--3.0--or--later-0C0D0B?style=flat-square"></a>
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-C9F23C?style=flat-square&labelColor=0C0D0B">
  <img alt="Version 0.3.7" src="https://img.shields.io/badge/version-0.3.7-C9F23C?style=flat-square&labelColor=0C0D0B">
  <img alt="Kotlin + Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-C9F23C?style=flat-square&labelColor=0C0D0B">
</p>

<p align="center">
  <img src="docs/promo/hero.png" width="100%" alt="watts up screens: home, live set counting and workout summary">
</p>

## See it move

<p align="center">
  <img src="docs/promo/demo.gif" width="720" alt="A full push-up set counted, held to finish, saved and added to the home screen in watts up">
</p>

<p align="center">
  <sub>49 seconds, no sound. <a href="docs/promo/demo-9x16.gif">Vertical cut</a></sub>
</p>

## What it does

- **Counts while you push.** Put your phone on the floor facing you. The front camera watches how close your face gets and counts clean reps on-device. Frames never leave the phone and are never saved. If the camera is off, denied or unavailable, manual `+1` is always one tap away.
- **A workout screen that gets out of the way.** A short get-ready countdown, a giant rolling rep count, a 1.5 second hold to finish a set, a 30 second rest sheet with a smoothly moving bar, pause, and a stop button that opens a bottom drawer. Haptics tick on each rep, rise while you hold finish, and play a happy little pattern when you switch haptics on in Settings.
- **Progress you can actually see.** Today, this week, this month and all-time totals. The `your progress` view keeps today centered, has lowercase short month labels, scrolls back through your whole history beyond 105 days, and opens any day's sets and stats in a bottom drawer. Streaks, a full workout log, personal bests, and a minimal resizable home-screen widget with the watts wordmark, a big rep count and the progress grid.
- **Settings that stay out of the way.** About, privacy and licences live in a dark card on the black lower field, while export, import and clear history sit in an animated collapsible `advanced` section at the bottom of Settings; clearing local history opens a drawer with a hold-to-confirm button. Your data stays yours: no account, no ads, no analytics. If you use Google Drive, you can back up to your own Drive with on-device sign-in and the narrow `drive.file` scope.
- **A global counter, if you opt in.** Home shows the live world total from [wattsup.crqch.dev](https://wattsup.crqch.dev). Sharing is off unless you turn it on during onboarding or later in Settings. Only the rep count, finish time and a random install ID are sent.

<p align="center">
  <img src="docs/promo/progress.png" width="100%" alt="watts up home in dark mode, history progress view and workout log on phone mockups">
</p>

<p align="center">
  <img src="docs/promo/settings.png" width="100%" alt="watts up settings in light and dark themes on phone mockups">
</p>

<p align="center">
  <img src="docs/promo/widgets.png" width="100%" alt="watts up home screen widgets in wide, compact and stacked sizes">
</p>

More screens live in [`docs/screenshots/`](docs/screenshots), including onboarding, rest, manual mode, the counting guide and the server dashboard.

## Get it

APKs are on the [Releases page](https://github.com/crqch/wattsup/releases). The app needs Android 8.0 or newer.

| Build | What you get |
| --- | --- |
| **full** | Hands-free front-camera counting plus manual `+1`. This is the one to grab for most phones. |
| **lite** | Manual `+1` only. No camera permission, no camera libraries, a tiny APK for low-end or camera-free devices. |

Both builds share the same app ID and signing key, so moving between them keeps your workouts, settings and streaks. The newest version is **0.3.7**.

## Privacy in one breath

Camera frames are processed on your phone and never leave it. Workouts live on your phone unless you export or back them up. Global sharing is opt-in and can be turned off at any time, which also clears anything still waiting to send. Read the [privacy policy](docs/PRIVACY.md) for the full picture.

## Run it yourself

Server (Bun 1.x, no runtime npm dependencies):

```bash
cd server
bun install
bun start        # http://localhost:8787
```

Android app (JDK 17+, Android SDK 35):

```bash
./gradlew :app:assembleFullDebug
./gradlew :app:assembleLiteDebug
```

Point a debug build at your own server with `-PwattsupServerUrl=http://10.0.2.2:8787`.

```bash
./gradlew :app:testFullDebugUnitTest   # 156 tests
./gradlew :app:testLiteDebugUnitTest   # 159 tests
cd server && bun test                  # 16 tests
```

Dig deeper: [docs/API.md](docs/API.md) for the server, [docs/GOOGLE_DRIVE.md](docs/GOOGLE_DRIVE.md) for Drive setup, and [PLAN.md](PLAN.md) for the full design, counting algorithm and test plan.

## What's in the repo

- `app/`: Android app in Kotlin, Jetpack Compose and Room, with `full` and `lite` flavors
- `server/`: realtime counter and live dashboard in Bun, TypeScript and SQLite
- `docs/`: privacy policy, API and Drive docs, screenshots, promo art and font licences
- `PLAN.md`: product, design system and engineering plan
- `CHANGELOG.md`: what changed in each version

## Credits

GPL-3.0-or-later licensed. Copyright (C) 2026 watts up contributors. The watts up name and logo are project branding and may not be used to brand modified versions. Type is [Plus Jakarta Sans](https://github.com/tokotype/PlusJakartaSans) and [JetBrains Mono](https://www.jetbrains.com/lp/mono/), both under the SIL Open Font License (texts in [`docs/licenses/`](docs/licenses)). Icons, illustrations and screen artwork are original to this project. No trackers, no ads, no third-party analytics.
