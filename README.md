<p align="center">
  <img src="assets/icon.svg" width="88" height="88" alt="watts up icon">
</p>

<h1 align="center">watts up</h1>

<p align="center"><strong>push-ups, powered up.</strong><br>
An open-source push-up companion for Android that counts reps hands-free, keeps your streak alive,
and, only if you opt in, adds your reps to a live global counter.</p>

<p align="center">
  <a href="LICENSE"><img alt="GPL-3.0-or-later license" src="https://img.shields.io/badge/license-GPL--3.0--or--later-0C0D0B?style=flat-square"></a>
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-C9F23C?style=flat-square&labelColor=0C0D0B">
  <img alt="Version 0.3.0" src="https://img.shields.io/badge/version-0.3.0-C9F23C?style=flat-square&labelColor=0C0D0B">
  <img alt="Kotlin + Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-C9F23C?style=flat-square&labelColor=0C0D0B">
  <img alt="Server: Bun + SQLite" src="https://img.shields.io/badge/server-Bun%20%2B%20SQLite-C9F23C?style=flat-square&labelColor=0C0D0B">
</p>

<p align="center">
  <a href="https://wattsup.crqch.dev"><strong>Live global dashboard</strong></a> ·
  <a href="https://github.com/crqch/wattsup/releases/tag/v0.3.0"><strong>Latest release (0.3.0)</strong></a> ·
  <a href="https://github.com/crqch/wattsup"><strong>Source</strong></a>
</p>

---

## What it does

- **Hands-free counting (full edition).** Put your phone on the floor facing you. The front camera
  watches how close your face gets and counts clean reps on-device with CameraX + ML Kit Face
  Detection. Frames never leave the phone, are never saved, and manual `+1` is always one tap away.
- **A light manual edition.** The `lite` flavor skips CameraX and ML Kit entirely, requests no
  camera permission, and counts every rep with the `+1` button. It is a tiny universal APK for
  low-end phones, camera-free devices, or anyone who prefers to keep it simple.
- **A calmer start and safer finish.** Every workout opens with a 3 second get-ready countdown before
  counting begins. Finishing a set requires holding the button for 3 seconds while it fills with volt
  color; leaving an active session with system Back or the close button opens a confirmation modal
  whose finish action is another 3 second hold.
- **Focused workouts.** Giant mechanical rolling rep count with soft motion blur, set tracking, a 30
  second rest sheet with `+30s` / `skip rest` / `finish workout`, pause, camera toggle, manual mode and
  a light haptic tick per rep.
- **A home for your progress.** Today / this week / this month / all-time totals, a seven-day streak
  strip, History with a last-7-days bar card and per-day groups, a detail view with set breakdown,
  personal-best tags and system sharing. Every count animates with the rolling odometer treatment.
- **A calendar built around your streak.** History now has list and calendar modes. The month grid
  shows active days as filled ink circles, marks today with a volt dot, rings the date tracking began
  and never shows months or days before that start date. Month totals, active days and best streak
  are summarized below the grid.
- **Your week, your way.** A Settings option switches the first day of the week between Sunday and
  Monday, updating the Home strip, weekday labels and the calendar together.
- **Backups that keep the calendar honest.** Export a readable JSON backup of every workout plus the
  tracking start date; import replaces local history and restores that start date. Clearing local
  history restarts tracking today and resets the local shared-reps counter. Imported workouts are
  never queued for the global count.
- **Optional Google Drive backup.** Connect through Google sign-in on the device and save the same
  JSON backup as a visible `wattsup-backup.json` in your own Drive using only the narrow
  `drive.file` scope. No watts up account or access token is stored; local export and import remain
  the fallback if Play services is unavailable. Cloud setup is in
  [`docs/GOOGLE_DRIVE.md`](docs/GOOGLE_DRIVE.md).
- **A real global counter.** Home shows the live world total streamed from the hosted server at
  [wattsup.crqch.dev](https://wattsup.crqch.dev) over Server-Sent Events. Finishing a workout while
  opted in queues one tiny, idempotent contribution and retries safely if the network drops.
- **Opt-in by design.** Onboarding makes you choose: "join the global count" or "keep it local", with
  nothing preselected. You can change your mind at any time; turning sharing off clears every queued
  unsent rep immediately. No account, no ads, no analytics, no paywall.
- **Crafted interface.** A complete original design system: Inter Tight + JetBrains Mono, warm paper
  and ink, electric volt accent, rounded cards, original Canvas artwork and illustrated guide,
  light/dark/system themes
  with a crossfaded theme switch, sliding segmented controls and an optional daily reminder.
- **Open-source server included.** A zero-runtime-dependency Bun + TypeScript + SQLite service with a
  live web dashboard, SSE fan-out, idempotent contributions, validation, rate limits, tests and a
  Dockerfile.

## 0.3.0 highlights

| Area | What changed |
| --- | --- |
| Full and lite editions | Two flavors share the same application ID and signing key. `full` ships the unified CameraX + ML Kit build; `lite` drops camera code, camera permission and detector libraries for a tiny manual `+1` APK with its own onboarding copy and artwork. |
| Google Drive backup | Optional on-device Google authorization with the narrow `drive.file` scope and a visible `wattsup-backup.json` in the user's Drive. Restore validates with `BackupCodec`, asks for confirmation and never queues imported workouts. |
| Signal ring artwork | Brand rings are now distorted organic bands with radial gradient bloom, sweep gradient highlights, partial bright arcs, dotted echoes and soft halos in Home, the global counter card, onboarding, History, Summary, Settings and the wrong-build screen. |
| Install diagnostics | Startup ABI inspection catches mismatched full/lite sideloads with a friendly explanation and release link. |
| Counting guide illustration | Replaced the abstract schematic with a clear pose illustration: raised-plank outline, lowered push-up silhouette, downward motion arrow, flat phone and lime camera field with face-tracking brackets. Transparent light and dark PNGs swap with the active theme so the artwork sits cleanly on both surfaces. |
| Test coverage | 106 full-edition tests and 109 lite-edition tests, including Drive REST, consent resolution, confirmed restore and manual-edition checks. |

## 0.2.0 highlights

| Area | What changed |
| --- | --- |
| Numbers | New `RollingNumber` odometer: fixed-width digit windows roll vertically with motion blur, including a 9 to 0 carry. Used on Today, week/month/all-time, streak, global total, live set count, summary/detail heroes, calendar stats, last-7-days total and more. |
| Toggles and theme | Segmented controls slide their ink pill between options and animate label colors; switches animate track, border, thumb and dot colors; changing the app theme crossfades the whole UI palette over 300 ms. |
| Calendar and week start | List/calendar switch in History, month navigation limited to the tracking window, ringed start date, today dot, per-month reps/active days/best streak, Sunday or Monday week start in Settings. |
| Backups | JSON export and import via the Android file picker, confirmation before replacing local history, strict schema validation, tracking start date round-trip, imported workouts never shared. |
| Session flow | 3 second get-ready countdown with `start now` skip; hold-for-3s finish-set button with left-to-right volt fill; hold-to-finish modal for Back, the close button and finishing from rest. |
| Counting guide art | Side-view pose diagram showing the raised plank, lowered push-up and phone on the floor with its camera field. |
| Default server | New installs use the hosted counter at `https://wattsup.crqch.dev`; local development URLs remain one build flag or one Settings edit away. |

## Editions

Two builds share the same application ID (`com.wattsup.app`) and signing key, so switching between
them is an in-place update that keeps workouts, settings, streaks and backups intact.

| Edition | What it includes | Counting | Camera permission | APK |
| --- | --- | --- | --- | --- |
| **full** | Unified universal APK with `arm64-v8a`, `armeabi-v7a`, `x86` and `x86_64` native libraries, CameraX + bundled ML Kit Face Detection | Hands-free front camera plus manual `+1` | Optional, requested only when a workout opens | `~41 MB` (`app-full-release.apk`) |
| **lite** | No CameraX, no ML Kit, no camera code and no `CAMERA` permission; original manual tap-target illustration and manual-only copy | Manual `+1` only | None | `~2.9 MB` (`app-lite-release.apk`) |

The full edition is intentionally one unified build rather than per-ABI splits, so a single
download works on every phone. As a defensive check (for example if a future split or a single-ABI
build is ever sideloaded onto the wrong processor), the app inspects the installed APK's
`lib/<abi>/` folders against `Build.SUPPORTED_ABIS` at startup and shows an explanatory "wrong
build" screen with a link to the releases page instead of failing later on a native library. Android
usually blocks mismatched installs before the app can launch, so this screen is a fallback.

## Screenshots

<p align="center">
  <img src="docs/screenshots/01-onboarding-welcome.png" width="200" alt="Onboarding welcome">
  <img src="docs/screenshots/02-onboarding-counting.png" width="200" alt="Onboarding hands-free counting">
  <img src="docs/screenshots/03-onboarding-optin.png" width="200" alt="Onboarding opt-in choice">
</p>
<p align="center">
  <img src="docs/screenshots/04-home-light.png" width="200" alt="Home light">
  <img src="docs/screenshots/05-home-dark-live.png" width="200" alt="Home dark with live global count">
  <img src="docs/screenshots/17-workout-prepare.png" width="200" alt="Workout get-ready countdown">
</p>
<p align="center">
  <img src="docs/screenshots/07-workout-counting.png" width="200" alt="Active workout counting">
  <img src="docs/screenshots/08-workout-rest.png" width="200" alt="Rest sheet">
  <img src="docs/screenshots/10-summary-personal-best.png" width="200" alt="Workout summary">
</p>
<p align="center">
  <img src="docs/screenshots/11-history.png" width="200" alt="History list">
  <img src="docs/screenshots/18-history-calendar.png" width="200" alt="History calendar limited to the tracking start date">
  <img src="docs/screenshots/14-settings-light.png" width="200" alt="Settings light">
</p>
<p align="center">
  <img src="docs/screenshots/15-settings-dark.png" width="200" alt="Settings dark">
  <img src="docs/screenshots/19-face-distance-guide-dark.png" width="200" alt="Redesigned counting guide illustration in dark theme">
  <img src="docs/screenshots/09-workout-manual.png" width="200" alt="Manual mode with camera off">
</p>

<p align="center">
  <img src="docs/screenshots/16-server-dashboard.png" width="720" alt="Live web dashboard served by the watts up counter server">
</p>

All app screenshots are real Jetpack Compose renders produced by the screenshot test suite, with no
design mockups, stock images or third-party artwork. The dashboard capture is the real page served
by `server/` with the stream connected. Offline, empty-state, detail and component shots live in
[`docs/screenshots/`](docs/screenshots/).

## Repository layout

```
.
├── PLAN.md                 product, design system, counting algorithm, privacy, API and test plan
├── README.md               this file
├── LICENSE                 GPL-3.0-or-later
├── assets/icon.svg         master brand mark (adapted into the Android adaptive icon)
├── docs/
│   ├── PRIVACY.md          plain-language privacy policy
│   ├── GOOGLE_DRIVE.md     optional Drive backup and Google Cloud OAuth setup
│   ├── API.md              server API reference, env vars, Docker, smoke tests
│   ├── licenses/           SIL OFL texts for Inter Tight and JetBrains Mono
│   └── screenshots/        18 generated Compose renders + server dashboard capture
├── app/                    Android app (Kotlin 2.0, Jetpack Compose, Room; full + lite flavors)
├── server/                 Bun + TypeScript realtime counter + web dashboard + tests
└── output/                 built debug/release APKs (gitignored)
```

## Quick start

### Global counter server

A hosted instance is live at **[https://wattsup.crqch.dev](https://wattsup.crqch.dev)** (dashboard at
`/`, API at `/api/v1/global`). To run your own, install [Bun](https://bun.sh) 1.x; there are no
runtime npm dependencies:

```bash
cd server
bun install        # dev-only: @types/bun + TypeScript for typechecking
bun start          # http://localhost:8787  → live dashboard at /
```

Useful checks:

```bash
bun test           # API, SSE, validation, idempotency, rate-limit and persistence tests
bun run typecheck
```

Configuration is environment-driven (`PORT`, `DATA_DIR`, `WATTSUP_PEPPER`, `CORS_ORIGIN`, rate-limit
windows, SSE heartbeat). See [`docs/API.md`](docs/API.md) and [`server/Dockerfile`](server/Dockerfile)
for deployment. Run your own instance behind HTTPS.

### Android app

Requirements: JDK 17+ (JDK 21 tested), Android SDK Platform 35 and Build-Tools 35.0.0, and an
`ANDROID_HOME` environment variable or `local.properties` with `sdk.dir=...`.

```bash
./gradlew :app:assembleFullDebug
# → app/build/outputs/apk/full/debug/app-full-debug.apk  (application ID com.wattsup.app.debug)

./gradlew :app:assembleLiteDebug
# → app/build/outputs/apk/lite/debug/app-lite-debug.apk  (application ID com.wattsup.app.debug)
```

Install on an emulator or device with `adb install -r app/build/outputs/apk/full/debug/app-full-debug.apk`
(or the lite APK instead). Release builds use the same flavor names:
`./gradlew :app:assembleFullRelease :app:assembleLiteRelease`.

Builds point at the hosted counter (`https://wattsup.crqch.dev`) by default, so the live global card
works out of the box. For local development, bake in the emulator loopback to a server started with
`bun start`:

```bash
./gradlew :app:assembleFullDebug -PwattsupServerUrl=http://10.0.2.2:8787
```

On a physical phone, open **Settings → Global count → Connection** and enter your computer or server's
LAN or HTTPS URL. The URL is validated at runtime (`http://` or `https://`), and changing it clears
the cached global count and reconnects the stream.

**Linux ARM64 build hosts:** Google's default `aapt2` artifact is x86_64. Use an aarch64 `aapt2`
(e.g. via `android.aapt2FromMavenOverride=/path/to/aapt2` in `~/.gradle/gradle.properties`). On
x86_64 developer machines no override is needed.

### Release builds

```bash
./gradlew :app:assembleFullRelease :app:assembleLiteRelease
```

Release builds enable R8 and resource shrinking. Signing is read from an untracked
`keystore.properties` at the repo root (keys `storeFile`, `storePassword`, `keyAlias`, `keyPassword`);
without it the release APK is unsigned. Never commit real signing keys.

## How it works

### On-device rep counting

The camera analyzer computes one rotation-invariant number per frame:
`faceScale = sqrt(faceBoxArea / frameArea)`. A pure Kotlin state machine
([`RepCounter.kt`](app/src/main/java/com/wattsup/app/domain/RepCounter.kt)) smooths it with an EMA,
calibrates a top-position baseline from the first ~800 ms (median), then counts a rep only when both
the smoothed and raw signal confirm a sustained dip and return. Presets (`relaxed`, `balanced`,
`strict`) tune thresholds, confirmation frames and cooldown. Losing the face for a second cancels a
partial dip without counting. The baseline drifts down while in the top phase so starting slightly
close to the floor still calibrates. If the camera is denied, unavailable or switched off, the
workout screen stays fully usable in manual mode. See [`PLAN.md` §4](PLAN.md#4-hands-free-rep-counting)
for the full algorithm and edge cases.

### Session lifecycle

Starting a workout opens a 3 second get-ready countdown (`get ready`, 3-2-1, `get into plank
position.`) while the tracker stays idle. The countdown can be skipped with `start now`; otherwise
the active timer and tracker begin automatically when it reaches zero. Finishing a set is a 3 second
hold; a volt fill grows across the button while holding and drains when released early. System Back
and the close button open a finish-session modal instead of ending the workout. Its `finish` action
is also a 3 second hold. Finishing from the rest sheet opens the same modal. Nothing is saved when
the total is zero.

### Global counter and opt-in delivery

- The app reads the aggregate stream `GET /api/v1/stream` (SSE) regardless of sharing choice. Live,
  cached-on-offline and reconnect loop with 1-15 s backoff. Cached totals are persisted so an offline
  Home shows the last known number honestly labelled `OFFLINE · LAST SEEN ...`.
- Opt-in is explicit and stored locally. After a finished workout with the switch on, the ViewModel
  saves the workout to Room and queues one row (`workoutId`, `reps`, `completedAt`). A background
  `Mutex`-serialized drainer POSTs queued rows with a random install ID, removes each row only after
  acknowledgement, updates the local shared-reps counter and cached snapshot, and retries transient
  failures. Retries resend the exact same payload; the server's unique `workout_id` makes delivery
  idempotent.
- Turning sharing off takes effect immediately: queued rows are deleted and no further contribution
  requests are sent. Workouts saved while off never create a queue row.
- The server hashes install IDs with `WATTSUP_PEPPER` before storing, validates every field, clamps
  implausible timestamps, rate-limits per install hash, broadcasts snapshots to all SSE clients, and
  serves a self-contained live web dashboard at `/`.

### Backups, calendar and tracking start

- A local `trackingSince` date anchors the calendar. Fresh installs start tracking today; an
  upgrade from 0.1.0 with existing history anchors the date at the earliest saved workout. Clear
  local history restarts it today and importing a backup restores the file's date. The History
  calendar only navigates between its month and the current month, shows earlier days as faint
  non-counting hints, rings the start date and marks today with a volt dot. Month totals, active
  days and best streak ignore anything outside that window.
- Export writes pretty-printed JSON containing `format: "wattsup-backup"`, `schemaVersion: 1`,
  `exportedAt`, `trackingSince` and the full `workouts` array (ids, timestamps, local dates, reps, set
  breakdown, active duration and rest). Fonts, theme, reminders, opt-in, install ID and shared-reps
  counter stay on the device.
- Import strictly validates the file before touching local data, asks for confirmation, replaces
  workouts atomically, clears unsent contribution rows and restores the backup's start date (clamped
  back to the earliest workout if needed). Imported workouts are never queued for the global count.
- Clearing local history deletes workouts, clears unsent queue rows, resets the local shared-reps
  counter to zero and restarts the calendar today, so a backup made after a reset carries the new
  start date.

- **Google Drive backup** is optional and user triggered. The app asks Google Play services on the
  device for a short-lived access token with the `drive.file` scope, then calls the Drive v3 REST
  API to store `wattsup-backup.json` in the user's Drive. Restore downloads and validates the file
  with `BackupCodec` before showing a confirmation dialog. No account details or access tokens are
  stored by watts up, and imported workouts are never queued for the global counter. See
  [`docs/GOOGLE_DRIVE.md`](docs/GOOGLE_DRIVE.md) for Google Cloud setup and the package fingerprints.

Read [`docs/PRIVACY.md`](docs/PRIVACY.md) for the complete data inventory and [`docs/API.md`](docs/API.md)
for endpoints and status codes.

## Testing

| Suite | Command | What it covers |
| --- | --- | --- |
| JVM unit tests (64) | `./gradlew :app:testFullDebugUnitTest` | `RepCounterTest`, `DashboardCalculatorTest` (including calendar window, start-date clamping, month stats and week-start overrides), `FormattersTest`, `BackupCodecTest` (round trip, normalisation and strict rejection matrix), `GlobalApiTest` (minimal payload and response classification against MockWebServer), `GoogleDriveApiTest` (Drive REST client, backup/restore payloads and token-free error paths) and `ApkArchitectureTest` (unified APK compatibility, single-ABI mismatch, no-native-libraries and fail-open cases). |
| Compose screenshot renders (18) | `./gradlew :app:recordRoborazziFullDebug --tests "com.wattsup.app.ui.ScreenshotTest"` | Real Compose renders through Robolectric 4.18.1 native graphics + Roborazzi at 412 dp widths (xhdpi), SDK 35, fixed sample data: onboarding, Home light/dark/offline, get-ready countdown, counting, rest, manual, Summary, History list/empty/calendar, detail, Settings light/dark with the tall layout, and the counting guide illustration in dark theme. |
| Robolectric UI flows (17) + back test (1) | `./gradlew :app:testFullDebugUnitTest` | `FlowTest`: onboarding gating, Home callbacks, workout disabled/paused/counting/rest wiring, quick tap vs 3 second hold for finishing a set, finish modal keep-going and hold-to-finish, prepare countdown and skip, Summary, History list and empty state, detail delete, Settings segments, week start, labeled switches, backup result dialog and dialogs, URL validation, and the wrong-architecture fallback screen. `WorkoutBackTest`: system Back on an active workout opens the modal and only the full hold finishes. |
| End-to-end wiring (6) | `./gradlew :app:testFullDebugUnitTest` | `AppIntegrationTest` drives the real `WattsApp` + `MainViewModel` + `AppContainer`: onboarding opt-out, prepare countdown skip, manual reps, hold-to-finish set, rest sheet, finish modal hold, Summary, Home, History, Settings opt-in toggle, backup export to a real file, import replacing history with an older start date, clear-history reset and re-import. `GlobalSyncIntegrationTest` drives opt-in delivery against MockWebServer: 503 retry with identical payload, duplicate-safe acknowledgement, shared-reps counter, snapshot cache and opt-out queue clearing. `GoogleDriveIntegrationTest` and `GoogleDriveAuthFlowTest` cover Drive backup/restore and Google sign-in consent resolution, cancellation and failure paths. |
| Lite edition (3) | `./gradlew :app:testLiteDebugUnitTest` | `LiteEditionTest` verifies manual-only onboarding copy and artwork labels, settings without sensitivity or camera guide (and the `0.3.0-lite (3)` version row), manual mode workout copy, no camera controls and `onCameraActiveChanged(false)`. |
| Server tests (16) | `cd server && bun test` | Happy path, idempotency, UUID normalisation, timestamp clamping, UTC day rollover, validation matrix (400/413/415/429), rate limits, SSE initial/broadcast/heartbeat, CORS, health, static dashboard/fonts and SQLite persistence across reopen. |
| TypeScript | `cd server && bun run typecheck` | Strict typecheck of server and tests. |
| Android lint | `./gradlew :app:lintFullDebug :app:lintLiteDebug` | Passes with no errors. |
| Live smoke check | manual / headless Chromium | Hosted Bun server verified over HTTPS: health, global snapshot, dashboard HTML, SSE initial snapshot and invalid POST returning 400 without counting fake reps. |

The full edition's Android JVM suite totals **106 tests** (64 unit + 18 screenshot + 17 flow + 1 back
+ 6 integration). The lite edition runs the same shared suite plus its 3 edition-specific tests (109
total). Screenshot recording writes PNGs to `app/build/outputs/roborazzi/`; the curated set is copied
to `docs/screenshots/`. Robolectric native graphics makes these renders possible on Linux aarch64
without an emulator. Reproducing screenshots on a different CPU architecture can shift a few
anti-aliasing channel values, so record and verify on the same architecture.

### Manual verification notes

This workspace had no KVM/emulator, so camera framing, ML Kit frame rates on physical hardware, the
system file picker and the notification shade were not exercised on a live device. The analyzer math,
state machine, permission fallbacks, backup I/O (through real ContentResolver file URIs in
Robolectric), reminders scheduling code, APK packaging and all non-camera flows are covered by the
automated suites above. See "Manual verification checklist" in
[`PLAN.md` §7.2](PLAN.md#72-manual-verification-checklist-device) for a device pass before publishing.

## Design and documentation

- [`PLAN.md`](PLAN.md): product principles, full design system (colours, type, motion, original
  artwork), screen-by-screen specs, counting algorithm, privacy model, API contract, architecture,
  test plan and release checklist.
- [`docs/PRIVACY.md`](docs/PRIVACY.md): plain-language privacy policy.
- [`docs/API.md`](docs/API.md): server API reference and operations.
- **Fonts:** Inter Tight and JetBrains Mono under the SIL Open Font License 1.1; licence texts are in
  [`docs/licenses/`](docs/licenses/) and listed in the in-app licences dialog.
- **Artwork:** every ring motif and icon is drawn in Compose/vector code in this repository, and the
  counting guide uses project-generated transparent light and dark PNGs in `app/src/main/res/drawable-nodpi/`.
  `assets/icon.svg` is the master brand mark used to derive the adaptive launcher icon.

## License

[GPL-3.0-or-later](LICENSE) © watts up contributors. Contributions are welcome. Keep the camera on-device and the
global count opt-in.
