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
  <img alt="Version 0.3.1" src="https://img.shields.io/badge/version-0.3.1-C9F23C?style=flat-square&labelColor=0C0D0B">
  <img alt="Kotlin + Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-C9F23C?style=flat-square&labelColor=0C0D0B">
  <img alt="Server: Bun + SQLite" src="https://img.shields.io/badge/server-Bun%20%2B%20SQLite-C9F23C?style=flat-square&labelColor=0C0D0B">
</p>

<p align="center">
  <a href="https://wattsup.crqch.dev"><strong>Live global dashboard</strong></a> ·
  <a href="https://github.com/crqch/wattsup/releases/tag/v0.3.1"><strong>Latest release (0.3.1)</strong></a> ·
  <a href="https://github.com/crqch/wattsup"><strong>Source</strong></a>
</p>

---

## What it does

- **Hands-free counting (full edition).** Put your phone on the floor facing you. The front camera
  watches how close your face gets and counts clean reps on-device with CameraX + ML Kit Face
  Detection. Frames never leave the phone, are never saved, and manual `+1` is always one tap away.
  A one-time first-launch benchmark measures local detector throughput on generated test bitmaps
  and picks the analysis resolution so slow devices stay responsive while fast devices get sharper
  frames.
- **A light manual edition.** The `lite` flavor skips CameraX and ML Kit entirely, requests no
  camera permission, and counts every rep with the `+1` button. It is a tiny universal APK for
  low-end phones, camera-free devices, or anyone who prefers to keep it simple.
- **A calmer start and safer finish.** Every workout opens with a 3 second get-ready countdown before
  counting begins. A floating `stop` pill is always one tap away and opens a finish confirmation
  modal. Finishing a set uses a short 1.5 second hold whose volt fill blooms organically like liquid
  instead of a straight wipe; the modal's finish action uses the same hold.
- **Focused workouts.** Giant whole-number rolling rep count with 3D drum depth and soft motion blur,
  set tracking, a 30 second rest sheet with `+30s` / `skip rest` / `finish workout`, pause, camera
  toggle, manual mode, plain-text tracking status with no `LIVE` badge and no indicator dots. Reps,
  pause/skip controls and hold-to-finish actions give direct platform vibrator feedback, and holding
  a finish button ramps up a rising pulse pattern. Haptics can be switched off in Settings.
- **A home for your progress.** Today / this week / this month / all-time totals and an interactive
  15-week (105-day) push-up heatmap with streak and five intensity levels. Tap any day in the
  heatmap to open that day's workouts, duration, set breakdown, start time and achievement badges.
  The first tracking day carries a rotated hatching chick emoji, and the badge model supports
  future achievement emojis. The same heatmap is available as a resizable home-screen widget.
  History has list and heatmap modes, a last-7-days bar card, per-day groups and a detail view with
  set breakdown, personal-best tags and system sharing.
- **A heatmap built around your streak.** History's heatmap shows active days as volt squares that
  climb through four intensities, marks today with an ink ring and keeps everything before the
  tracking start date empty. Reps, active days and best day are summarized below the grid, and the
  window is always labelled "last 15 weeks" (15 columns, 105 days including future days in the
  current week).
- **Your week, your way.** A Settings option switches the first day of the week between Sunday and
  Monday, updating the Home and History heatmaps and weekday labels together.
- **Backups that keep your progress honest.** Export a readable JSON backup of every workout plus the
  tracking start date; import replaces local history and restores that start date. Clearing local
  history restarts history today and resets the local shared-reps counter. Imported workouts are
  never queued for the global count.
- **Optional Google Drive backup.** Connect through Google sign-in on the device and save the same
  JSON backup as a visible `wattsup-backup.json` in your own Drive using only the narrow
  `drive.file` scope. No watts up account or access token is stored; local export and import remain
  the fallback if Play services is unavailable. Cloud setup is in
  [`docs/GOOGLE_DRIVE.md`](docs/GOOGLE_DRIVE.md).
- **A real global counter.** Home shows the live world total streamed from the hosted server at
  [wattsup.crqch.dev](https://wattsup.crqch.dev) over Server-Sent Events. It sits directly on the
  black lower field outside any card, with no connection status or last-seen line. Finishing a
  workout while opted in queues one tiny, idempotent contribution and retries safely if the network
  drops.
- **Opt-in by design.** Onboarding makes you choose: "join the global count" or "keep it local", with
  nothing preselected. You can change your mind at any time; turning sharing off clears every queued
  unsent rep immediately. No account, no ads, no analytics, no paywall.
- **Minimal crafted interface.** A complete original design system: the wider Plus Jakarta Sans +
  JetBrains Mono, warm paper and ink, electric volt accent, rounded cards, soft radial glows only
  (no line or ring artwork, indicator dots or switch-thumb dots), original pose artwork and
  illustrated guide, light/dark/system themes with a crossfaded theme switch, spring-animated
  segmented controls and switches with velocity blur, and an optional daily reminder. Home and
  Settings use inverse bottom-radius paper panels over a black lower field; Home's start and
  history actions stay fixed in place while Settings reveals the credits and wordmark below the
  panel.
- **Open-source server included.** A zero-runtime-dependency Bun + TypeScript + SQLite service with a
  live web dashboard, SSE fan-out, idempotent contributions, validation, rate limits, tests and a
  Dockerfile.

## 0.3.1 highlights

| Area | What changed |
| --- | --- |
| Wider typeface | Swapped Inter Tight for Plus Jakarta Sans (static 400 to 800) across the app and widget renderer, with legacy code aliases kept for imports. Updated the bundled OFL licence and the in-app licences dialog. |
| Home and Settings shells | Home and Settings now use paper panels with rounded bottom corners over a black lower field. Home's global count sits unboxed on black, the start/history action bar is fixed at the bottom, and all status/connection text is gone. Settings drops the `MAKE IT YOURS` header, rewrites copy and moves the wordmark/credits into the black reveal. |
| Settings controls | Removed connection and switch-thumb dots; segmented controls and switches now run interruptible spring animations with velocity-driven motion blur; added the `haptic feedback` toggle. |
| Haptics | Direct `Vibrator`/`VibratorManager` effects for counted reps and pause/resume/skip controls; hold-to-finish buttons emit an increasing pulse sequence and a firm completion pattern. Everything respects the haptics setting. |
| Camera performance and reliability | First-launch `CameraPerformanceProbe` benchmarks local ML Kit fast face detection at 320x240 and 480x360, stores measured samples/second and selects 480x360 only at 12+ fps. CameraX now binds Preview + ImageAnalysis with `KEEP_ONLY_LATEST`, one in-flight frame and warm detector; RepCounter calibration drops to 450 ms / 4 samples with rate-normalized smoothing and confirmation. |
| Widget redesign | Responsive compact (2x2), wide (4x2) and stacked (4x3) layouts with square cells fitted to the available box, orientation-aware bounds and Android 12+ exact-size RemoteViews maps. Removed the `15 WEEKS` caption and indicator dots, added clear visible-window captions and switched to `fitCenter` so cells never stretch. |
| Interactive heatmap and day dialog | Every non-future heatmap cell is tappable and accessible. `HeatmapDayDetailDialog` shows that day's total, workouts, sets, duration, start time and rotated achievement emojis. Badges gained a label field so future milestones can pin new emojis; the day-one badge is the rotated hatching chick. Labels now say "last 15 weeks" for the 105-day window. |
| Rolling numbers everywhere | `RollingNumber` gained vertical drum foreshortening, edge fade, moving seam shading and velocity-driven 3D tilt. Time, average per rep, sets, best set, set chips, rest countdowns and history duration chips now roll too. |
| Workout polish | Removed `LIVE`, indicator dots and pill styling from tracking status; camera-off status is plain text. The depth meter only appears while tracking is active, not while resting, paused, preparing or in manual mode. History detail drops its top `WORKOUT` header and top delete button while keeping the bottom `delete workout` action. |
| Detection and tests | Added `CameraPerformanceProbeTest`, `HeatmapGridTest`, `WorkoutPolishTest`, `AppHapticsTest` and `WidgetRendererTest` covering the new probe, clickable heatmap geometry, 3D rolling helpers, hold/haptic gating and rendered widget sizes. |

## 0.3.0 highlights

| Area | What changed |
| --- | --- |
| Full and lite editions | Two flavors share the same application ID and signing key. `full` ships the unified CameraX + ML Kit build; `lite` drops camera code, camera permission and detector libraries for a tiny manual `+1` APK with its own onboarding copy and artwork. |
| Google Drive backup | Optional on-device Google authorization with the narrow `drive.file` scope and a visible `wattsup-backup.json` in the user's Drive. Restore validates with `BackupCodec`, asks for confirmation and never queues imported workouts. |
| Heatmap and widget | A 15-week push-up heatmap card on Home and History, plus a resizable home-screen AppWidget with wide, stacked and compact layouts. Five intensity levels, today ring, streak and a rotated hatching-chick badge on tracking day one; the badge list is ready for future milestone emojis. |
| Minimal set screen | Floating `stop` pill, lighter controls without the heavy dock card, shorter 1.5 second hold, organic radial fluid bloom with subtle press scale, and a neon `start workout` button without a play icon. |
| Whole-number rolling counts | `RollingNumber` counts through intermediate whole numbers with vertical motion blur instead of independent per-digit reels. Every component that shows a count settles on the exact target value. |
| Lines removed | The concentric line motif is completely gone from every screen; backgrounds now use only soft radial glows. |
| Install diagnostics | Startup ABI inspection catches mismatched full/lite sideloads with a friendly explanation and release link. |
| Counting guide illustration | Replaced the abstract schematic with a clear pose illustration: raised-plank outline, lowered push-up silhouette, downward motion arrow, flat phone and lime camera field with face-tracking brackets. Transparent light and dark PNGs swap with the active theme so the artwork sits cleanly on both surfaces. |
| Test coverage | 120 full-edition tests and 123 lite-edition tests, including Drive REST, consent resolution, confirmed restore, heatmap calculations, rolling numbers, widget geometry and manual-edition checks. |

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
| **full** | Unified universal APK with `arm64-v8a`, `armeabi-v7a`, `x86` and `x86_64` native libraries, CameraX + bundled ML Kit Face Detection | Hands-free front camera plus manual `+1` | Optional, requested only when a workout opens | `~41 MB` (`app-full-release.apk`); arm64-only review build is smaller |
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
  <img src="docs/screenshots/18-history-heatmap.png" width="200" alt="History heatmap with the rotated hatching chick on tracking day one">
  <img src="docs/screenshots/14-settings-light.png" width="200" alt="Settings light">
</p>
<p align="center">
  <img src="docs/screenshots/15-settings-dark.png" width="200" alt="Settings dark">
  <img src="docs/screenshots/19-face-distance-guide-dark.png" width="200" alt="Redesigned counting guide illustration in dark theme">
  <img src="docs/screenshots/09-workout-manual.png" width="200" alt="Manual mode with camera off">
</p>

<p align="center">
  <img src="docs/screenshots/20-widget-heatmap.png" width="380" alt="Wide 4x2 home-screen push-up heatmap widget renderer capture">
</p>
<p align="center">
  <img src="docs/screenshots/21-widget-compact.png" width="150" alt="Compact 2x2 widget with eight recent weeks">
  <img src="docs/screenshots/22-widget-stacked.png" width="260" alt="Stacked 4x3 widget with full fifteen-week grid">
</p>

<p align="center">
  <img src="docs/screenshots/16-server-dashboard.png" width="720" alt="Live web dashboard served by the watts up counter server">
</p>

All app screenshots are real Jetpack Compose renders produced by the screenshot test suite, with no
design mockups, stock images or third-party artwork. `20-widget-heatmap.png`,
`21-widget-compact.png` and `22-widget-stacked.png` are direct captures of the Android widget
renderer bitmap at 4x2, 2x2 and 4x3 proportions. The dashboard capture is the real page served by
`server/` with the stream connected. Offline, empty-state, detail and component shots live in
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
│   ├── licenses/           SIL OFL texts for Plus Jakarta Sans and JetBrains Mono
│   └── screenshots/        18 Compose renders + 3 widget captures + server dashboard capture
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

On a physical phone, open **Settings → sharing & server → connection** and enter your computer or server's
LAN or HTTPS URL. The URL is validated at runtime (`http://` or `https://`), and changing it clears
the cached global count and reconnects the stream.

**Linux ARM64 build hosts:** Google's default `aapt2` artifact is x86_64. Use an aarch64 `aapt2`
(e.g. via `android.aapt2FromMavenOverride=/path/to/aapt2` in `~/.gradle/gradle.properties`). On
x86_64 developer machines no override is needed.

### Release builds

```bash
./gradlew :app:assembleFullRelease :app:assembleLiteRelease
```

For a single-architecture review build, such as an arm64-v8a APK for a Pixel 10:

```bash
./gradlew :app:assembleFullRelease -PwattsupAbi=arm64-v8a
```

`wattsupAbi` filters the packaged `lib/` folders to the requested ABI so the review APK stays small;
leave it unset for the universal release build.

Release builds enable R8 and resource shrinking. Signing is read from an untracked
`keystore.properties` at the repo root (keys `storeFile`, `storePassword`, `keyAlias`, `keyPassword`);
without it the release APK is unsigned. Never commit real signing keys.

## How it works

### On-device rep counting

A one-shot first-launch probe (`CameraPerformanceProbe.ensureMeasured`) benchmarks ML Kit's fast
face detector locally on generated face-like bitmaps at 320x240 and 480x360 and stores only the
measured throughput and chosen analysis resolution in private preferences. On the full edition the
camera analyzer computes one rotation-invariant number per frame:
`faceScale = sqrt(faceBoxArea / frameArea)`. A pure Kotlin state machine
([`RepCounter.kt`](app/src/main/java/com/wattsup/app/domain/RepCounter.kt)) smooths it with a
rate-normalized EMA, calibrates a top-position baseline from the first 450 ms (at least 4 samples),
then counts a rep only when both the smoothed and raw signal confirm a sustained dip and return.
Presets (`relaxed`, `balanced`, `strict`) tune thresholds, confirmation frames and cooldown. Losing
the face for 1.5 seconds cancels a partial dip without counting. The baseline drifts down while in
the top phase so starting slightly close to the floor still calibrates. If the camera is denied,
unavailable or switched off, the workout screen stays fully usable in manual mode. See
[`PLAN.md` §4](PLAN.md#4-hands-free-rep-counting) for the full algorithm and edge cases.

### Session lifecycle

Starting a workout opens a 3 second get-ready countdown (`get ready`, 3-2-1, `get into plank
position.`) while the tracker stays idle. The countdown can be skipped with `start now`; otherwise
the active timer and tracker begin automatically when it reaches zero. Finishing a set is a short
1.5 second hold; an organic volt bloom expands from the centre while holding and drains when
released early. System Back and the top-left `stop` pill open a finish-session modal instead of
ending the workout. Its `finish` action is the same 1.5 second hold. Finishing from the rest sheet
opens the same modal. Nothing is saved when the total is zero. Haptic feedback uses the platform
vibrator: a crisp tick per counted rep, softer control ticks and a rising pulse sequence while a
hold-to-finish button is pressed, with a firm double pulse on completion. The `haptic feedback`
switch in Settings mutes every workout vibration path.

### Global counter and opt-in delivery

- The app reads the aggregate stream `GET /api/v1/stream` (SSE) regardless of sharing choice. Live,
  cached-on-offline and reconnect loop with 1-15 s backoff. Cached totals are persisted so an offline
  Home still shows the last known number, with no connection status or last-seen text.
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

### Backups and tracking start

- A local `trackingSince` date anchors progress views. Fresh installs start tracking today; an
  upgrade from 0.1.0 with existing history anchors the date at the earliest saved workout. Clear
  local history restarts it today and importing a backup restores the file's date. The "last 15
  weeks" Home and History heatmaps (15 columns, a 105-day window ending on the current week) stay
  inside that window, leave earlier days empty and place a rotated hatching-chick emoji on the first
  day. Week start follows Settings.
- Export writes pretty-printed JSON containing `format: "wattsup-backup"`, `schemaVersion: 1`,
  `exportedAt`, `trackingSince` and the full `workouts` array (ids, timestamps, local dates, reps, set
  breakdown, active duration and rest). Fonts, theme, reminders, opt-in, install ID and shared-reps
  counter stay on the device.
- Import strictly validates the file before touching local data, asks for confirmation, replaces
  workouts atomically, clears unsent contribution rows and restores the backup's start date (clamped
  back to the earliest workout if needed). Imported workouts are never queued for the global count.
- Clearing local history deletes workouts, clears unsent queue rows, resets the local shared-reps
  counter to zero and restarts history today, so a backup made after a reset carries the new start
  date.

- **Google Drive backup** is optional and user triggered. The app asks Google Play services on the
  device for a short-lived access token with the `drive.file` scope, then calls the Drive v3 REST
  API to store `wattsup-backup.json` in the user's Drive. Restore downloads and validates the file
  with `BackupCodec` before showing a confirmation dialog. No account details or access tokens are
  stored by watts up, and imported workouts are never queued for the global counter. See
  [`docs/GOOGLE_DRIVE.md`](docs/GOOGLE_DRIVE.md) for Google Cloud setup and the package fingerprints.

### Heatmap, widget and rolling numbers

- `HeatmapCalculator` builds a 15-column (105-day) grid ending on the current week, using the
  selected Sunday or Monday week start and the tracking start date. Daily reps map to fixed levels 0
  to 4. The model exposes `HeatmapBadge(date, emoji, rotationDegrees, label)` entries so future
  achievements can pin more emojis to particular days; today the tracking start date emits the
  rotated hatching-chick badge. Labels call the window "last 15 weeks".
- Home and History render the grid with `PushupHeatmapGrid`, including a thin ink ring on today,
  the rotated milestone emoji overlapping its cell corner and tappable cells with per-day
  accessibility descriptions. Selecting a day opens `HeatmapDayDetailDialog` with the date, total
  reps, achievement emojis and every workout logged that day, including sets, duration and start
  time. `HistoryScreen` uses this heatmap view in place of the old month calendar.
- `PushupHeatmapWidgetProvider` serves a resize-aware home-screen AppWidget from a Room query on a
  background dispatcher. Its canvas renderer draws today's reps, streak, active days and a
  responsive recent-week heatmap on a rounded ink card: compact 2x2 widgets use 8 recent weeks,
  wide 4x2 widgets put the hero beside the grid, and stacked 4x3 widgets place the grid below it.
  Cells always stay square. The provider resolves launcher bounds per orientation and, on Android
  12+, renders exact-size RemoteViews per launcher-reported size. There is no "15 WEEKS" caption
  and no indicator dot; larger grids label the visible window instead. Widgets refresh after
  workouts are saved, deleted, imported, restored or cleared.
- `RollingNumber` animates whole numbers through intermediate integers (0 to 24 visibly counts
  through 1, 2, 3 and so on) using a single eased value, vertical sliding between adjacent integers,
  velocity-driven 3D drum perspective, seam shading and motion blur. Android 12+ uses an anisotropic
  `BlurEffect`; older releases fall back to a directional ghost trail. It is used for every
  prominent number, including timers, average per rep, sets, best set, rest countdowns, Heatmap day
  totals and History duration chips. Layout width stays stable across digit changes, mid-flight
  retargets continue smoothly, and accessibility exposes only the final formatted value.

Read [`docs/PRIVACY.md`](docs/PRIVACY.md) for the complete data inventory and [`docs/API.md`](docs/API.md)
for endpoints and status codes.

## Testing

| Suite | Command | What it covers |
| --- | --- | --- |
| JVM unit, component and renderer tests (109) | `./gradlew :app:testFullDebugUnitTest` | `RepCounterTest` (timing, 8-60 fps, calibration), `CameraPerformanceProbeTest` (profile selection, persistence, failure fallback, Robolectric skip), `WorkoutPolishTest` (haptic gating, hold behavior and final-value semantics), `AppHapticsTest` (disabled/enabled safe calls), `DashboardCalculatorTest`, `FormattersTest`, `BackupCodecTest`, `GlobalApiTest`, `GoogleDriveApiTest`, `ApkArchitectureTest`, `HeatmapCalculatorTest` (levels, week order, tracking window, streaks, badges and day filtering), `HeatmapGridTest` (tap hit-testing), `RollingNumberTest` (semantics, depth helpers and mid-flight retargeting), `WidgetGeometryTest` (layout modes, orientation bounds, grid fitting and recent-week windows) and `WidgetRendererTest` (real renderer bitmaps at 2x2, 3x3, 4x2 and 4x3). |
| Compose screenshot renders (18) | `./gradlew :app:recordRoborazziFullDebug --tests "com.wattsup.app.ui.ScreenshotTest"` | Real Compose renders through Robolectric 4.18.1 native graphics + Roborazzi at 412 dp widths (xhdpi), SDK 35, fixed sample data: onboarding, Home light/dark/offline with the inverse panel and heatmap, get-ready countdown, counting, rest, manual, Summary, History list/empty/heatmap with chick badge, detail, Settings light/dark with haptics and the black credits reveal, and the counting guide illustration in dark theme. |
| Robolectric UI flows (19) + back test (1) | `./gradlew :app:testFullDebugUnitTest` | `FlowTest`: onboarding gating, Home callbacks and layout, workout disabled/paused/counting/rest wiring and plain-text status, quick tap vs short hold for finishing a set, finish modal keep-going and hold-to-finish, prepare countdown and skip, Summary, History list/empty/heatmap with first-day emoji, clickable heatmap day dialog with logs and achievement badge, detail delete without the removed top header, Settings segments, week start, labeled switches including haptics, backup result dialog and dialogs, URL validation, and the wrong-architecture fallback screen. `WorkoutBackTest`: system Back on an active workout opens the modal and only the full hold finishes. |
| End-to-end wiring (6) | `./gradlew :app:testFullDebugUnitTest` | `AppIntegrationTest` drives the real `WattsApp` + `MainViewModel` + `AppContainer`: onboarding opt-out, prepare countdown skip, manual reps, hold-to-finish set, rest sheet, finish modal hold, Summary, Home, History, Settings opt-in toggle, backup export to a real file, import replacing history with an older start date, clear-history reset and re-import. `GlobalSyncIntegrationTest` drives opt-in delivery against MockWebServer: 503 retry with identical payload, duplicate-safe acknowledgement, shared-reps counter, snapshot cache and opt-out queue clearing. `GoogleDriveIntegrationTest` and `GoogleDriveAuthFlowTest` cover Drive backup/restore and Google sign-in consent resolution, cancellation and failure paths. |
| Lite edition (3) | `./gradlew :app:testLiteDebugUnitTest` | `LiteEditionTest` verifies manual-only onboarding copy and artwork labels, settings without sensitivity or camera guide (and the `0.3.1-lite (4)` version row), manual mode workout copy, no camera controls and `onCameraActiveChanged(false)`. |
| Server tests (16) | `cd server && bun test` | Happy path, idempotency, UUID normalisation, timestamp clamping, UTC day rollover, validation matrix (400/413/415/429), rate limits, SSE initial/broadcast/heartbeat, CORS, health, static dashboard/fonts and SQLite persistence across reopen. |
| TypeScript | `cd server && bun run typecheck` | Strict typecheck of server and tests. |
| Android lint | `./gradlew :app:lintFullDebug :app:lintLiteDebug` | Passes with 0 errors. |
| Live smoke check | manual / headless Chromium | Hosted Bun server verified over HTTPS: health, global snapshot, dashboard HTML, SSE initial snapshot and invalid POST returning 400 without counting fake reps. |

The full edition's Android JVM suite totals **153 tests** (109 unit and renderer tests + 18
screenshot renders + 19 Compose flow tests + 1 back test + 6 integration tests). The lite edition
runs the same shared suite plus its 3 edition-specific tests (156 total).
Screenshot recording writes PNGs to `app/build/outputs/roborazzi/`; the curated set is copied to
`docs/screenshots/`. Robolectric native graphics makes these renders possible on Linux aarch64
without an emulator. Reproducing screenshots on a different CPU architecture can shift a few
anti-aliasing channel values, so record and verify on the same architecture.

### Manual verification notes

This workspace had no KVM/emulator, so real camera framing, measured ML Kit throughput on a Pixel
10, vibrator feel, the system file picker, the notification shade and a live home-screen launcher
widget were not exercised on a live device. The analyzer math, state machine, benchmark fallbacks,
permission paths, backup I/O (through real ContentResolver file URIs in Robolectric), heatmap
calculations, widget geometry and renderer bitmaps, rolling-number animation, haptics gating code,
reminders scheduling, APK packaging and all non-camera flows are covered by the automated suites
above. See "Manual verification checklist" in
[`PLAN.md` §7.2](PLAN.md#72-manual-verification-checklist-device) for a device pass before
publishing.

## Design and documentation

- [`PLAN.md`](PLAN.md): product principles, full design system (colours, type, motion, original
  artwork), screen-by-screen specs, counting algorithm, privacy model, API contract, architecture,
  test plan and release checklist.
- [`docs/PRIVACY.md`](docs/PRIVACY.md): plain-language privacy policy.
- [`docs/API.md`](docs/API.md): server API reference and operations.
- **Fonts:** Plus Jakarta Sans and JetBrains Mono under the SIL Open Font License 1.1; licence texts
  are in [`docs/licenses/`](docs/licenses/) and listed in the in-app licences dialog.
- **Artwork:** every illustration and icon is drawn in Compose/vector code in this repository, with
  no decorative ring artwork; backgrounds use soft radial glows only. The counting guide uses
  project-generated transparent light and dark PNGs in `app/src/main/res/drawable-nodpi/`.
  `assets/icon.svg` is the master brand mark used to derive the adaptive launcher icon.

## License

[GPL-3.0-or-later](LICENSE) © watts up contributors. Contributions are welcome. Keep the camera on-device and the
global count opt-in.
