# Detector review

Optional tooling for inspecting and recording face-scale push-up detector telemetry. It lives
inside **Settings → advanced** and is gated by `BuildConfig.DETECTOR_REVIEW`.

## What it does

1. **Live review overlay** on the workout screen. While enabled it shows:
   - detector phase (`UP` / `DOWN` / `CALIBRATING`) and face-found state,
   - sample rate (`fps`, `dtMs`),
   - raw face scale, smoothed face scale, calibrated baseline,
   - smoothed and raw ratios versus the baseline,
   - active `down` / `up` ratios and required confirmation frame/time window,
   - confirmation counters (`downConf`, `upConf`),
   - an explicit **UP CHECK** when in `DOWN`: whether both smoothed and raw are below the up line,
     how far above it they are, and whether the confirmation counter is advancing.

   When the “fully up” position is not counting, the overlay usually shows one of:
   - `above up line by 0.0xx: both smooth and raw must be < 1.035x` — the return reading is not
     below the up threshold relative to the calibrated baseline,
   - `face lost: confirmations reset; 1.5s without face cancels DOWN` — ML Kit dropped the face
     while returning up (short gaps up to 1 s preserve pending confirmations),
   - `in range: hold top to confirm ...` — the signal crossed the line but confirmation was not
     completed before the next descent or a reset.

2. **Telemetry recording**. With “record telemetry” on, every workout records:
   - session metadata (app version, device model, Android SDK, sensitivity preset and thresholds,
     probe-selected analysis resolution and measured throughput),
   - every analysed frame: timestamps, `dt`, face found/valid, face scale, smoothed scale,
     baseline, ratios, thresholds, phase, depth, confirm counters, calibration progress/sample
     count, baseline drift flag, rep-counted flag, set/current reps, ML Kit detection latency,
     face count, frame dimensions/rotation and normalised face bounding box,
   - coarse workout events (workout start/finish, counting started, pause/resume, camera on/off,
     calibration resets, rep counted, manual rep, set finished, rest start/skip/finish).

   **No camera frames or images are stored.** Only numeric geometry, timing and state data are
   written locally to the app's external files directory under `telemetry/` (up to 20 sessions,
   oldest pruned). Files are only shared when you explicitly export one through the document
   picker.

## Recording a troubleshooting session

1. Install the 0.4.13 review APK (`builds/wattsup-0.4.13-debug-arm64-review.apk` from `crqch/kalma-review`) or a local build (`./gradlew :app:assembleFullDebug` → `app/build/outputs/apk/full/debug/app-full-debug.apk`).
2. Open **Settings → advanced → start review workout**. This turns on both the overlay and
   recording and starts a workout immediately. (You can also toggle `review overlay` and
   `record telemetry` separately inside **advanced**.)
3. Do a normal set of push-ups, including several reps where you feel fully up but the count does
   not advance. The overlay lets you see the live values at the same time.
4. Finish the workout (hold **finish set** / **stop → finish**). Finishing with zero counted reps
   still saves the session, which is useful when the bug suppresses every rep.
5. Open **Settings → advanced → recorded sessions**, tap the session and save/export the
   JSON file, then share that file for analysis. The file is also pullable from
   `/sdcard/Android/data/com.wattsup.app/files/telemetry/` (or `com.wattsup.app.debug` for a
   local debug build) on a connected device.

## Analyzing the exported file

```bash
python3 tools/analyze_detector_telemetry.py wattsup-telemetry-YYYYMMDD-HHMMSS-xxxxxxxx.json
```

The script prints session metadata, events, signal statistics and a per-descent table. For each
descent it shows peak and return ratios, the estimated margin versus the up threshold, confirmation
counter progress, face-loss frames, and whether the rep was counted or why it was missed. It also
suggests an `upRatio` for any returns that plateaued above the current up line.

## Removing or promoting

This is intentionally isolated optional tooling. To disable it, set
`DETECTOR_REVIEW` to `false` (or delete the buildConfigField) and delete `domain/DetectorTelemetry.kt`,
`data/TelemetryStore.kt`, the detector-review rows in the Advanced accordion in `SettingsScreen`, the
overlay in `WorkoutScreen`, and the telemetry hooks in `MainViewModel` / `CameraPreview` /
`WorkoutRoute`.
