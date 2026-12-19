# Changelog

What changed in each version of watts up. APK downloads are on the [Releases page](https://github.com/crqch/wattsup/releases).

## 0.3.1

- **Wider typeface:** switched the app and widget renderer from Inter Tight to Plus Jakarta Sans (weights 400 to 800). Updated the bundled OFL licence and the in-app licences dialog.
- **Home and Settings shells:** both screens now use paper panels with rounded bottom corners over a black lower field. Home's global count sits unboxed on black, the start workout and history buttons are fixed at the bottom, and connection/status text is gone.
- **Settings controls:** removed connection and switch-thumb dots, rewrote the section copy, dropped the `MAKE IT YOURS` header, and added spring animations with velocity blur to segmented controls and switches. Added a `haptic feedback` toggle.
- **Haptics:** reps, pause/resume/skip controls and hold-to-finish buttons now fire direct platform vibration. Holding a finish button ramps up a rising pulse sequence and finishes with a firm pulse. Everything respects the haptics setting.
- **Camera performance and reliability:** added a first-launch benchmark (`CameraPerformanceProbe`) that measures local ML Kit fast face detection at 320x240 and 480x360 and uses 480x360 only at 12+ fps. CameraX now binds Preview and ImageAnalysis with `KEEP_ONLY_LATEST`, one in-flight frame and a warm detector. Calibration drops to 450 ms and 4 samples, with rate-normalized smoothing and confirmation windows.
- **Widget redesign:** responsive compact (2x2), wide (4x2) and stacked (4x3) layouts with square cells fitted to the available space, orientation-aware bounds and exact-size RemoteViews maps on Android 12+. Removed the `15 WEEKS` caption and indicator dots.
- **Interactive heatmap and day dialog:** every non-future heatmap cell is tappable. The day dialog shows that day's total, workouts, sets, duration, start time and rotated achievement emojis. The day-one badge is a rotated hatching chick; the badge model can carry more emojis for future milestones. Window labels now read "last 15 weeks".
- **Rolling numbers everywhere:** `RollingNumber` gained vertical drum foreshortening, edge fade, seam shading and velocity-driven 3D tilt. Timers, average per rep, sets, best set, set chips, rest countdowns and history duration chips now roll too.
- **Workout polish:** removed `LIVE`, indicator dots and pill styling from tracking status. Camera-off status is plain text. The depth meter only shows while tracking is active. History detail drops its top `WORKOUT` header and top delete button while keeping the bottom delete action.
- **Tests:** added coverage for the performance probe, clickable heatmap geometry, 3D rolling helpers, hold and haptic gating, and rendered widget sizes. Full suite: 153 tests. Lite suite: 156 tests.

## 0.3.0

- **Full and lite editions:** two flavors share the same app ID and signing key. `full` ships CameraX and ML Kit for hands-free counting. `lite` drops the camera code, camera permission and detector libraries for a small manual `+1` APK with its own onboarding copy and artwork.
- **Google Drive backup:** optional on-device Google authorization with the `drive.file` scope. Backups are saved as a visible `wattsup-backup.json` in your own Drive. Restore validates the file, asks for confirmation, and never queues imported workouts for the global counter.
- **Heatmap and widget:** a 15-week push-up heatmap on Home and History, plus a resizable home-screen widget in wide, stacked and compact layouts. Five intensity levels, today ring, streak, and a rotated hatching-chick badge on tracking day one.
- **Minimal set screen:** floating `stop` pill, lighter controls without the heavy dock card, a shorter 1.5 second hold, an organic radial bloom that responds to the press, and a neon `start workout` button without a play icon.
- **Whole-number rolling counts:** `RollingNumber` counts through intermediate whole numbers with vertical motion blur instead of independent per-digit reels. Every count settles on its exact target.
- **Decorative lines removed:** the concentric line motif is gone from every screen. Backgrounds use soft radial glows only.
- **Install check:** startup ABI inspection catches mismatched full and lite sideloads with a plain-language screen and a release link.
- **Counting guide:** replaced the abstract schematic with a clear pose illustration: raised plank, lowered push-up, downward arrow, phone on the floor and a lime camera field with face-tracking brackets. Light and dark versions follow the active theme.
- **Tests:** 120 full-edition tests and 123 lite-edition tests, covering Drive REST and consent flow, confirmed restore, heatmap calculations, rolling numbers, widget geometry and manual-edition behavior.

## 0.2.0

- **Numbers:** new `RollingNumber` odometer with motion blur, including the 9 to 0 carry. Used on Today, week/month/all-time, streak, global total, live set count, summary and detail heroes, calendar stats and the last-7-days total.
- **Toggles and theme:** segmented controls slide their ink pill and animate label colors. Switches animate track, border, thumb and dot colors. Changing the theme crossfades the whole palette over 300 ms.
- **Calendar and week start:** list and calendar modes in History, month navigation limited to the tracking window, a ringed start date, today dot, per-month reps, active days and best streak. Added a Sunday or Monday week start option in Settings.
- **Backups:** JSON export and import through the Android file picker, confirmation before replacing local history, strict schema validation, tracking start date round-trip, and imported workouts never shared.
- **Session flow:** 3 second get-ready countdown with a `start now` skip. Hold-for-3s finish-set button with a volt fill. Hold-to-finish modal when leaving from Back, the close button or rest.
- **Counting guide:** side-view pose diagram showing the raised plank, lowered push-up, phone on the floor and its camera field.
- **Default server:** new installs point at the hosted counter at `https://wattsup.crqch.dev`. Local servers remain one build flag or one Settings edit away.

## 0.1.0

First public release.

- **Hands-free rep counting:** on-device counting with CameraX and ML Kit Face Detection. Manual `+1` works whenever the camera is off, denied or unavailable.
- **Workout flow:** sets, a 30 second rest sheet, pause, camera toggle, summary and personal bests.
- **Progress:** Home, streak strip, History, workout detail, sharing and an optional daily reminder.
- **Global counter:** live totals over Server-Sent Events, cached offline state, explicit opt-in, idempotent queued contributions and retry handling.
- **Design system:** Inter Tight and JetBrains Mono, light/dark/system themes, original vector artwork and 15 generated Compose screenshots.
- **Server:** Bun, TypeScript and SQLite with a live web dashboard, validation, rate limits, a Dockerfile and 16 API/SSE tests.
- **Privacy by default:** no accounts, no ads, no analytics. Camera frames stay on the device. Sharing sends only a random install ID, workout ID, rep count and finish time.
