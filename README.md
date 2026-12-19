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
  <img alt="Kotlin + Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-C9F23C?style=flat-square&labelColor=0C0D0B">
  <img alt="Server: Bun + SQLite" src="https://img.shields.io/badge/server-Bun%20%2B%20SQLite-C9F23C?style=flat-square&labelColor=0C0D0B">
</p>

---

## What it does

- **Hands-free counting.** Put your phone on the floor facing you. The front camera watches how close
  your face gets and counts clean reps on-device with CameraX + ML Kit Face Detection. Frames never
  leave the phone, are never saved, and manual `+1` is always one tap away.
- **Focused workouts.** Giant live count, set tracking, a 30-second rest sheet with `+30s` / `skip`
  / `finish workout`, optional pause, manual mode when the camera is off or unavailable, and a soft
  haptic tick per rep.
- **A home for your progress.** Today / this week / this month / all-time totals, a seven-day streak
  strip, History with a last-7-days bar card and per-day groups, a detail view with set breakdown,
  personal-best tags and system sharing.
- **A real global counter.** Home shows a live world total streamed from your server over
  Server-Sent Events. Finishing a workout while opted in queues one tiny, idempotent contribution and
  retries safely if the network drops.
- **Opt-in by design.** Onboarding makes you choose: "join the global count" or "keep it local",
  with nothing preselected. You can change your mind at any time; turning sharing off clears every
  queued unsent rep immediately. No account, no ads, no analytics, no paywall.
- **Crafted interface.** A complete original design system: Inter Tight + JetBrains Mono, warm paper
  and ink, electric volt accent, rounded cards, hand-drawn Canvas artwork, light/dark/system themes,
  and an optional daily reminder.
- **Open-source server included.** A zero-runtime-dependency Bun + TypeScript + SQLite service with a
  live web dashboard, SSE fan-out, idempotent contributions, validation, rate limits, tests and a
  Dockerfile.

## Screenshots

<p align="center">
  <img src="docs/screenshots/01-onboarding-welcome.png" width="200" alt="Onboarding welcome">
  <img src="docs/screenshots/02-onboarding-counting.png" width="200" alt="Onboarding hands-free counting">
  <img src="docs/screenshots/03-onboarding-optin.png" width="200" alt="Onboarding opt-in choice">
</p>
<p align="center">
  <img src="docs/screenshots/04-home-light.png" width="200" alt="Home light">
  <img src="docs/screenshots/05-home-dark-live.png" width="200" alt="Home dark with live global count">
  <img src="docs/screenshots/07-workout-counting.png" width="200" alt="Active workout counting">
</p>
<p align="center">
  <img src="docs/screenshots/08-workout-rest.png" width="200" alt="Rest sheet">
  <img src="docs/screenshots/10-summary-personal-best.png" width="200" alt="Workout summary">
  <img src="docs/screenshots/11-history.png" width="200" alt="History">
</p>
<p align="center">
  <img src="docs/screenshots/12-history-empty.png" width="200" alt="Empty history">
  <img src="docs/screenshots/14-settings-light.png" width="200" alt="Settings light">
  <img src="docs/screenshots/15-settings-dark.png" width="200" alt="Settings dark">
</p>

<p align="center">
  <img src="docs/screenshots/16-server-dashboard.png" width="720" alt="Live web dashboard served by the watts up counter server">
</p>

All app screenshots are real Jetpack Compose renders produced by the screenshot test suite, with no
design mockups, stock images, or third-party artwork. The dashboard capture is the real page served
by `server/` with the stream connected. Offline, manual-mode, empty-state and detail shots live in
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
│   ├── API.md              server API reference, env vars, Docker, smoke tests
│   ├── licenses/           SIL OFL texts for Inter Tight and JetBrains Mono
│   └── screenshots/        generated Compose screenshots (15) + server dashboard
├── app/                    Android app (Kotlin 2.0, Jetpack Compose, Room, CameraX, ML Kit)
├── server/                 Bun + TypeScript realtime counter + web dashboard + tests
└── output/                 built debug/release APKs (gitignored)
```

## Quick start

### 1. Run the global counter server

Requirements: [Bun](https://bun.sh) 1.x. No runtime npm dependencies.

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
for deployment. A production deployment should sit behind HTTPS.

### 2. Build and run the Android app

Requirements: JDK 17+ (JDK 21 tested), Android SDK Platform 35 and Build-Tools 35.0.0, and an
`ANDROID_HOME` environment variable or `local.properties` with `sdk.dir=...`.

```bash
./gradlew :app:assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk  (application ID com.wattsup.app.debug)
```

Install on an emulator or device with `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

The debug build talks to `http://10.0.2.2:8787` by default. That is the Android emulator's alias for
your computer's `localhost`, so a server started with `bun start` works out of the box in an emulator.
On a physical phone, open **Settings → Global count → Connection** and enter your computer/server's
LAN or HTTPS URL, or build with a baked-in default:

```bash
./gradlew :app:assembleDebug -PwattsupServerUrl=http://192.168.1.50:8787
# or: WATTSUP_SERVER_URL=https://counter.example.com ./gradlew :app:assembleRelease
```

The URL is validated at runtime (`http://` or `https://`), and changing it clears the cached global
count and reconnects the stream.

**Linux ARM64 build hosts:** Google's default `aapt2` artifact is x86_64. Use an aarch64 `aapt2`
(e.g. via `android.aapt2FromMavenOverride=/path/to/aapt2` in `~/.gradle/gradle.properties`). On
x86_64 developer machines no override is needed.

### Release builds

```bash
./gradlew :app:assembleRelease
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

### Global counter and opt-in delivery

- The app reads the aggregate stream `GET /api/v1/stream` (SSE) regardless of sharing choice. Live →
  cached-on-offline → reconnect loop with 1-15 s backoff. Cached totals are persisted so an offline
  Home shows the last known number honestly labelled `OFFLINE · LAST SEEN …`.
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

Read [`docs/PRIVACY.md`](docs/PRIVACY.md) for the complete data inventory and [`docs/API.md`](docs/API.md)
for endpoints and status codes.

## Testing

| Suite | Command | What it covers |
| --- | --- | --- |
| JVM unit tests | `./gradlew :app:testDebugUnitTest` | `RepCounterTest` (calibration, noise rejection, sensitivities, face loss, cooldown, drift), `DashboardCalculatorTest` (totals, week boundaries, streaks, history groups, personal bests), `FormattersTest`, `GlobalApiTest` (minimal payload, response classification, SSE/snapshot parsing against MockWebServer). |
| Robolectric UI tests | same command / `:app:recordRoborazziDebug` | `ScreenshotTest` renders 15 real Compose screens at 412 × 915 dp (xhdpi) with fixed sample data; `FlowTest` exercises onboarding gating, workout controls, rest sheet, share/done, history rows, delete confirmation, settings segments/toggles/dialogs and URL validation through the semantics tree. |
| End-to-end wiring tests | same command | `AppIntegrationTest` drives the real `WattsApp` + `MainViewModel` + `AppContainer` through onboarding → opt-out → manual workout → set/rest → Summary → Home → History → Settings opt-in toggle, asserting Room/DataStore/pending-queue state. `GlobalSyncIntegrationTest` drives the real opt-in queue against a MockWebServer: 503 retry with an identical payload, duplicate-safe acknowledgement, shared-rep counter, snapshot cache, and queue clearing when opting out. |
| Server tests | `cd server && bun test` | Happy path, idempotency, UUID normalisation, timestamp clamping, UTC day rollover, validation matrix (400/413/415/429), rate limits, SSE initial/broadcast/heartbeat, CORS, health, static dashboard/fonts and SQLite persistence across reopen. |
| TypeScript | `cd server && bun run typecheck` | Strict typecheck of server and tests. |
| Android lint | `./gradlew :app:lintDebug` | Passes with no errors. |

Screenshot recording writes PNGs to `app/build/outputs/roborazzi/`; the curated set is copied to
`docs/screenshots/`. Robolectric native graphics (4.18.1) makes these renders possible on Linux
aarch64 without an emulator. Reproducing screenshots on a different CPU architecture can shift a few
anti-aliasing channel values, so record and verify on the same architecture.

### Manual verification notes

This workspace had no KVM/emulator, so camera framing, ML Kit frame rates on physical hardware and
the system notification shade were not exercised on a live device; the analyzer math, state machine,
permission fallbacks, reminders scheduling code, APK packaging and all non-camera flows are covered by
the automated suites above. See “Manual verification checklist” in [`PLAN.md` §7.2](PLAN.md#72-manual-verification-checklist-device)
for a device pass before publishing.

## Design and documentation

- [`PLAN.md`](PLAN.md): product principles, full design system (colours, type, motion, original
  artwork), screen-by-screen specs, counting algorithm, privacy model, API contract, architecture,
  test plan and release checklist.
- [`docs/PRIVACY.md`](docs/PRIVACY.md): plain-language privacy policy.
- [`docs/API.md`](docs/API.md): server API reference and operations.
- **Fonts:** Inter Tight and JetBrains Mono under the SIL Open Font License 1.1; licence texts are in
  [`docs/licenses/`](docs/licenses/) and listed in the in-app licences dialog.
- **Artwork:** every illustration, ring motif and icon is drawn in Compose/vector code in this
  repository. `assets/icon.svg` is the master brand mark used to derive the adaptive launcher icon.

## License

[GPL-3.0-or-later](LICENSE) © watts up contributors. Contributions are welcome. Keep the camera on-device and the
global count opt-in.
