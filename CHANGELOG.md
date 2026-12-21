# Changelog

What changed in each version of watts up. APK downloads are on the [Releases page](https://github.com/crqch/wattsup/releases).

## 0.4.16

- **iOS-style drawer backdrop:** opening any bottom drawer scales the whole app to 92% into a 24 dp rounded card over a near-black backdrop with light system bar icons. The zoom tracks the drawer's live offset frame for frame while dragging, settling, dismissing from the scrim and during predictive back gestures, and zooms back in immediately without trailing delay; the finish-session drawer mirrors the same drag and predictive back behavior. Drawers use an edge-to-edge fullscreen window so the scrim covers the status bar and tall drawers keep their buttons on screen, and buttons inside a drawer slide it down before dismissing it.
- **Progress tab fills the viewport:** the tab content area in Profile now stretches to the remaining screen height on every tab, so horizontal tab drags work anywhere down to the bottom of the Progress tab instead of only on top of the heatmap card.
- **Distinct debug builds:** debug APKs now install as `watts up debug` with an inverted volt launcher icon, making them easy to tell apart from release installs side by side.
- **Version:** bumped to 0.4.16 (versionCode 27); full suite 215 tests, lite suite 218 tests, lint 0 errors.

## 0.4.15

- **Classier achievement celebration:** replaced the shader rays and particles with a quiet ink field, soft radial volt bloom, fine concentric hairlines, one restrained landing ripple, a spring-settled medallion, the app-style rolling milestone number and staggered copy/accept button. Plays once and holds; reduced-motion / animator scale 0 snaps to the settled frame.
- **Version:** bumped to 0.4.15 (versionCode 26); full suite 208 tests, lite suite 211 tests, lint 0 errors.

## 0.4.14

- **Heatmap day logs open sessions:** each workout log card in the heatmap day drawer is now tappable (with a chevron affordance), dismisses the drawer and opens that session detail from both Home and Profile.
- **Session view header cleaned up:** removed the top-left chevron back circle from the session detail screen; system and predictive back still return to the profile/history tab you came from.
- **Summary header cleaned up:** removed the redundant top-right `back home` X circle from the workout summary; the bottom `done` action and system/predictive back return Home.
- **Distilled profile achievements:** progressive tracks now render as tighter cards with one connected milestone rail (volt checks for earned tiers, ink ring for the next target, quiet future nodes) and badge rows are denser and easier to scan.
- **Version:** bumped to 0.4.14 (versionCode 25); full suite 208 tests, lite suite 211 tests, lint 0 errors.

## 0.4.13

- **Header back buttons removed:** profile and settings no longer show a top-left chevron back circle; system back and the predictive back gesture still return to the previous screen.
- **Achievements count contrast:** the numbers in `earned X out of Y available` are now bold and accented (neon volt in dark theme, ink in light) so the progress count stands out from the muted sentence.
- **Detector rejects head-twist false reps:** telemetry at ~11 fps showed twisting the head toward the chest can sustain a face-box bump of only ~1.31–1.36× for about a second while real push-ups reach ~1.8–2.2×. Thresholds rose again (`relaxed` 1.44×/1.08×, `balanced` 1.54×/1.12×, `strict` 1.66×/1.15×); upward baseline drift now stops at `upRatio + 0.10` instead of chasing an active descent; the 480 ms DOWN dwell starts at descent onset so low-FPS reps that clear the higher threshold late still count; `upRatio` 1.12 recovers real returns that previously stalled above the up line.
- **Website refreshed:** landing page now covers profile & achievements, profile photo cropping, streak freezes, sensitivity presets, best-day-scaled heatmap colours and day-drawer achievements, with updated app screenshots and a new achievements section.
- **Version:** bumped to 0.4.13 (versionCode 24); full suite 208 tests, lite suite 211 tests, lint 0 errors.

## 0.4.12

- **Crop editor actions always visible:** the crop circle, title, hint and `cancel` / `use photo` buttons now form a vertically centered group with reserved bottom breathing room instead of anchoring actions to the window bottom (which dialog windows can place past the display edge).
- **Version:** bumped to 0.4.12 (versionCode 23); full suite 207 tests, lite suite 210 tests, lint 0 errors.

## 0.4.11

- **Crop dialog window height:** the crop editor dialog now forces its window to match-parent height instead of wrapping content, so the `cancel` / `use photo` action row stays inside the display above the gesture bar.
- **Version:** bumped to 0.4.11 (versionCode 22); full suite 207 tests, lite suite 210 tests, lint 0 errors.

## 0.4.10

- **Crop dialog fits every screen:** the photo crop editor now respects safe-drawing insets and sizes the circular preview from the available height, keeping the `cancel` / `use photo` buttons above the navigation bar on short or tall screens.
- **Profile drag direction fixed:** tab content pointer tracking now sits outside the translating graphics layer, so the moving content can no longer feed back into drag deltas and occasionally reverse the drag direction.
- **Roomier privacy & licences drawers:** raised the scroll height caps and widened spacing between privacy sections and licence rows so the drawers no longer feel clamped.
- **Version:** bumped to 0.4.10 (versionCode 21); full suite 206 tests, lite suite 209 tests, lint 0 errors.

## 0.4.9

- **Heatmap colours now scale to your best day:** previously intensity used fixed rep buckets (0, 1–9, 10–19, 20–34, 35+). Levels 1–4 are now quartiles relative to the highest daily total in the tracked range, so the best day always reaches full neon and lighter/harder days stay proportional even at low or high volumes.
- **Snappier profile tab drag:** lower switch threshold (18% width), fling velocity detection, and faster transitions (90 ms exit + 150 ms settle; selector 190 ms) so dragging responds immediately.
- **Earned count inside achievements:** removed the top-right `X / Y UNLOCKED` meter and its pop-in; the achievements list now opens with `earned X out of Y available` in lowercase Plus Jakarta Sans instead of the monospaced `EARNED` heading.
- **Profile photo cropping:** picking a profile picture now opens a circular crop editor with pinch-zoom and drag framing; confirming writes a 512px square crop and uses it for the avatar.
- **Drawer-based popups:** privacy, licences, global counter server, daily nudge time picker, restore-streak reason, backup/import/restore confirmations and backup/telemetry messages now open as bottom drawers instead of centered dialogs. The full-screen crop editor stays a dedicated dialog.
- **Cleaner theme switch:** the whole-app crossfade was replaced by a single-composition palette blend, so the settings selector no longer double-exposes its pill during a theme change and its labels track the live palette.
- **Version:** bumped to 0.4.9 (versionCode 20); full suite 206 tests, lite suite 209 tests, lint 0 errors.

## 0.4.8

- **Selector tab transitions:** changing profile tabs directly via the segmented selector now uses the same slide + velocity-driven horizontal blur/stretch language as a drag release, entering from the matching side and settling crisply instead of swapping instantly.
- **Unlocked count placement:** the `X / Y UNLOCKED` meter now appears only on the `achievements` tab, and its barely visible progress track was removed.
- **Version:** bumped to 0.4.8 (versionCode 19); full suite 204 tests, lite suite 207 tests, lint 0 errors.

## 0.4.7

- **Loading screen redesign:** the loader is now just the `watts` wordmark in one line with its up-arrow badge filling bottom-up in neon (the arrow flips from muted to ink as the neon passes it). No extra loading copy or progress bar remains.
- **Version:** bumped to 0.4.7 (versionCode 18); full suite 204 tests, lite suite 207 tests, lint 0 errors.

## 0.4.6

- **Heatmap day drawer achievements:** the day drawer now lists *all* achievements earned that day (not just the single highest-priority heatmap pin) under an `ACHIEVEMENTS EARNED` heading, each with emoji, name and description (for example `hundred club` → `100+ reps in one day`, `day one` → `the first day of your tracking journey`). Duplicate repeatable rows collapse per day.
- **Visible branded loading screen:** the startup screen now has a finite progress bar and a minimum 700 ms dwell (extended by real startup work) with a fade transition into Home/Onboarding, so it is actually visible on fast devices and masks the first Home composition.
- **Interactive profile tab drag:** removed the old pull-up stagger reveal entirely. Profile tab content now follows the finger while dragging, applies velocity-driven horizontal blur/stretch like the segmented selector pill, resists at the first/last tab, snaps back below threshold, and slides out/in when switching tabs.
- **Photo picker on the picture itself:** removed the `change photo` / `remove` text buttons from the edit-profile sheet and onboarding. Pressing the profile picture (or its camera badge) opens the native picker; a small X badge removes the photo when one is set.
- **RollingNumber blur cache:** restored blur render effects reuse quantized `BlurEffect` instances across frames instead of allocating a new blur every frame, reducing residual launch animation cost while keeping the blur.
- **Finish-session drawer:** now slides in with a spring + fading scrim instead of popping, follows vertical drag gestures from the handle/sheet, dismisses on drag past threshold or downward velocity, snaps back otherwise, and animates out before keep-going/finish callbacks.
- **Detector less sensitive:** raised `relaxed` / `balanced` / `strict` thresholds (balanced now 1.28× down / 1.08× return vs 1.12× / 1.035×), raw samples build confirmation counts so ~10 fps reps still register, and a 380 ms minimum DOWN dwell cancels quick chin/head dips instead of counting them.
- **Version:** bumped to 0.4.6 (versionCode 17); full suite 204 tests, lite suite 207 tests, lint 0 errors.

## 0.4.5

- **Rolling-number blur restored:** the anisotropic hardware `BlurEffect` (Android 12+) and directional trail fallback are back exactly as before; the real launch lag was startup work overlapping the launch animation, not the blur.
- **Branded loading screen + startup gating:** settings, workouts, freezes, dashboard, global cache and the initial achievement/heatmap math now finish off the main thread behind a quiet `watts` loading screen, then reveal a fully populated Home/Onboarding with no background compute competing with the launch count-up animations. `ensureDefaults` skips DataStore writes when defaults already exist, `OkHttpClient` construction is lazy, and the architecture gate uses APK file mtime instead of a PackageManager call.
- **Profile tab swipe:** horizontal swipes on the Profile content move between `achievements`, `history` and `progress` without interfering with vertical scrolling.
- **Avatar placeholder flash fixed:** decoded profile pictures are kept in a small in-memory cache, so returning from a session detail renders the photo immediately instead of flashing the initial-letter placeholder.
- **Profile header cleanup:** removed the small indicator dot beside `pushing since`.
- **Session achievements:** the workout detail screen now shows an `ACHIEVEMENTS EARNED` section with every badge and progressive milestone produced by that session (major tiers highlighted, each with emoji, title and description).
- **Version:** bumped to 0.4.5 (versionCode 16); full suite 201 tests, lite suite 204 tests, lint 0 errors.

## 0.4.4

- **Streak icon consistency:** the Profile streak statistic and streak achievement card now use the same `Whatshot` flame icon as the `your progress` heatmap header instead of the 🔥 emoji.
- **Faster Profile open:** the tab reveal is one shared `Animatable` with deferred layer reads (no per-card animation states/effects), profile stats and progressive metrics render as static crisp numbers instead of creating a dozen rolling text measurers, and checkpoint tiles no longer instantiate individual spring animations. Achievement math is warmed just after the first launch frame so Profile opens from cache.
- **Smoother launch rolling numbers:** removed the per-frame hardware blur render effects and extra trail text samples from `RollingNumber`; velocity still drives drum tilt, scale and shading, so several counters can roll smoothly at launch.
- **Finish workout overlay:** the finish-session confirmation is now an in-window animated bottom drawer composed inside the workout screen instead of a separate `ModalBottomSheet` dialog window, removing the opening lag behind the camera preview.
- **Achievement celebration:** redesigned the shader into a restrained ink backdrop with a localized volt bloom, thin shockwave rings, soft rays and sparse twinkling dust. The animation plays once and holds; it never auto-dismisses. Every unlock requires an explicit `accept` (or `accept & next` when more unlocks are queued).
- **Version:** bumped to 0.4.4 (versionCode 15); full suite 199 tests, lite suite 202 tests, lint 0 errors.

## 0.4.3

- **Startup & heatmap flash:** full achievement math now runs only while the profile is visible (Home gets a lightweight base heatmap), dashboard/heatmap calculations run on `Dispatchers.Default`, legacy-name migration no longer blocks the first Home frame, historical unlock seeding waits 1.2 s off the main thread and only seeds history that existed at launch, and the compatible-architecture check is cached per install so repeat launches skip the ZIP scan and blank frame. The heatmap now opens with its horizontal window already pinned to the newest week, eliminating the first-frame jump where today started on the right and flashed to the centre.
- **Profile navigation state:** scrolling, the active tab and the one-time card reveal now live above the navigation destination (`ProfileUiState` keyed per profile launch), so opening a workout from an achievement and coming back keeps the exact scroll position and does not replay the pull-up reveal animation.
- **Day one duplicate fix:** Day One is deduplicated across achievement entries/unlocks and pinned heatmap badges, and now links to the first session of the first day instead of listing every session from that day.
- **Profile design pass (distill / bolder / delight):** bolder display name and unlock meter with a progress bar, avatar edit badge, larger stats, richer earned cards with volt borders/tinted tiles and compact locked rows, `EARNED` / `LOCKED` section labels, press-scale feedback on achievement cards, and session-sheet total reps.
- **Settings copy:** `haptic feedback` subtitle is now `vibrations on some actions`.
- **Version:** bumped to 0.4.3 (versionCode 14); full suite 199 tests, lite suite 202 tests, lint 0 errors.

## 0.4.2

- **Achievement sessions and ordering:** earned achievements now always appear before locked ones. Tapping an unlocked achievement opens its workout directly when a single session produced it, or a bottom-sheet session log listing every producing workout and date (with milestones for progressive achievements) when there are several. Repeatable and progressive achievements now carry their associated workout sessions computed from local history.
- **Celebrations:** every unlock now gets its own full-screen animation, queued and played back-to-back instead of combining several unlocks in one card. The animation is a real timeline-driven celebration using an AGSL `RuntimeShader` (rotating rays, shockwave rings, orbiting particles, twinkling sparks and volt glow) on Android 13+, with an equivalent Canvas fallback on older releases; the badge pops with a wobbling energy ring and major milestones run longer and brighter.
- **Startup performance:** achievement/heatmap calculation and historical unlock seeding moved off the main thread into background-dispatched flows, startup profile-name setup no longer blocks the first frame, and Profile no longer recomputes achievements/heatmap already prepared by the ViewModel — fixing the startup lag spike.
- **Profile identity:** replaced emoji avatars with a native photo picker (copied and downscaled into private app storage) and a clean initial-letter fallback; replaced cringe auto-generated names with neutral fallbacks (`Alex`, `Jordan`, `Sam`, …) and refresh 0.4.1's legacy generated names on upgrade.
- **Profile tabs and shortcuts:** grouped cards on the History and Progress tabs now share the same staggered rise-in transition as Achievements. Tapping today's push-ups card on Home opens the profile on History; tapping the progress card header opens the profile on Progress.
- **Streak freeze:** the restore callout only appears when there are unfrozen missed days to recover, and now explains the specific missed date(s), that restoring keeps the streak alive without adding reps, and that the reason stays private. The restore sheet and log use matching conversational copy.
- **Version:** bumped to 0.4.2 (versionCode 13); full suite 196 tests, lite suite 199 tests, lint 0 errors.

## 0.4.1

- **Profile hub:** replaced the history screen with a profile page combining the name/avatar header, streak/reps/active-day stats, achievements, workout history and the scrollable progress heatmap behind the single Home profile button. Added optional onboarding profile setup with motivating generated names/avatars when skipped, plus profile editing.
- **Achievements:** added a flat achievement list with progressive streak checkpoints (2, 7, 14, 30, 100, 250, 500 days showing current streak, personal best, achieved tiers and next goal), progressive reps-in-a-day and lifetime-reps checkmark tiers, repeatable badges with `×N` counts (records, comebacks, double days, time/calendar achievements and more), and hidden easter-egg achievements for time, calendar and set-quality surprises. Unlocked achievements pin their emoji to the heatmap.
- **Streak freeze:** added private, optional-reason streak freezes stored locally in Room (database migration 1 → 2) with a missed-day picker and freeze log in the profile; frozen days restore streak continuity in Dashboard, Home and achievements without adding reps or active days.
- **Achievement celebrations:** new unlocks queue a finite full-screen celebration with a burst/pop animation; major milestones such as 10,000 lifetime reps or 100/250/500-day streaks use a longer rare burst, rays and a rolling milestone number, with additional same-workout unlocks listed underneath. Historical unlocks are seeded once so upgrades do not replay old popups.
- **Version:** bumped to 0.4.1 (versionCode 12); full suite 187 tests, lite suite 190 tests, lint 0 errors.

## 0.4.0

- **Detector review tooling (optional, in Settings → advanced):** added a live workout overlay showing face scale, smoothed value, baseline, thresholds, ratios, confirmation counters and an explicit UP CHECK diagnosis when a rep does not close. Added per-frame telemetry recording with local JSON session storage, export through the document picker, and a `tools/analyze_detector_telemetry.py` session analyzer. Controls (`review overlay`, `record telemetry`, `start review workout`, `recorded sessions`) live inside the Advanced accordion in Settings and are enabled via `BuildConfig.DETECTOR_REVIEW`; numeric telemetry only, no camera frames or images are saved.
- **Detection tuning from telemetry:** lowered DOWN confirmation to time-gated 2 frames (balanced: 2 frames over ≥70 ms) so rapid reps at ~10 fps no longer reset every confirmation; the UP transition accepts one confirmed return frame; pending confirmations survive short face-loss gaps (≤1 s); baseline drift is delta-capped and skipped after gaps so a low post-gap reading cannot collapse it; baseline adapts upward at calm tops and re-anchors via a peak-relative return fallback. Replaying the recorded 61 s session now counts 26 reps instead of 8.
- **Version:** bumped to 0.4.0 (versionCode 11); full suite 169 tests, lite suite 172 tests, lint 0 errors.

## 0.3.7

- **Dark inverse panel contrast:** lifted the dark theme paper/panel and card surfaces to a slightly lighter charcoal and switched Home/Settings lower fields to pure black (`FieldBlack`), so the inverse bottom-radius paper panel over the black field is clearly visible in dark theme just like in light theme.
- **Version:** bumped to 0.3.7 (versionCode 10); full suite 156 tests, lite suite 159 tests, lint 0 errors.

## 0.3.6

- **Per-entry number sessions:** rolling-number settled values are now scoped to each navigation entry via `LocalRollingNumberScope`. `MainViewModel` clears the scope when a screen is pushed or popped, so fresh visits roll in normally again while screens still below the top of the stack (such as Home under History/Detail) keep their settled values during predictive-back previews.
- **No Home flash on back:** while a predictive-back commit is pending, the preview layer is hidden and the top layer uses zero gesture transform, so popping from a workout detail to History no longer flashes Home for a frame.
- **Version:** bumped to 0.3.6 (versionCode 9); full suite 156 tests, lite suite 159 tests, lint 0 errors.

## 0.3.5

- **Day drawer safe area:** added top status-bar padding to the expandable day stats drawer so maximizing it no longer overlaps the clock/status icons.
- **No number replay on back:** `RollingNumber` remembers its last settled value for each display identity during the session, so returning via predictive back (preview or committed navigation) keeps numbers settled instead of replaying the count-up animation.
- **Version:** bumped to 0.3.5 (versionCode 8); full suite 156 tests, lite suite 159 tests, lint 0 errors.

## 0.3.4

- **Licence details:** the About row and licences dialog show GPL-3.0 for watts up alongside the licences of bundled fonts and libraries.
- **Seamless predictive back:** the back gesture now continues from the live gesture offset to completion instead of resetting and replaying a second animation. The destination screen stays visible underneath and the navigation swap is instant once the fade completes.
- **Digit spacing while rolling:** selective rolling now clips the full text layout instead of stitching separately measured substrings, so spacing and letter gaps between moving and static digits stay identical after the transition.
- **Animated Advanced accordion:** expanding and collapsing the Advanced settings card now animates its height and chevron.
- **Clear history drawer:** clear local history opens as a dark bottom drawer, and its final `clear` action is a 1.5 second hold button with rising haptics.
- **Expandable day drawer:** the heatmap day stats drawer now opens partially and can be swiped up to maximize to full screen.
- **Version:** bumped to 0.3.4 (versionCode 7); full suite 156 tests, lite suite 159 tests, lint 0 errors.

## 0.3.3

- **Progress view fixes:** current week now sits centered in the grid using seven trailing future columns instead of hugging the right edge. The day-one/today emoji badge is clamped inside the grid so it stays visible even at edges, month labels align to the left edge of their starting column, and they use lowercase Plus Jakarta Sans instead of uppercase mono. Removed `EVERY SET COUNTS` from History.
- **Rolling digits:** `RollingNumber` now compares adjacent formatted strings and rolls only the characters that actually change (for example the seconds digit while the rest of the timer stays crisp). Static digits stay sharp and still while only changing digits move, blur and tilt.
- **Hold label sweep:** the hold button label now sweeps vertically between `finish set` and `keep holding` instead of swapping instantly.
- **Delete confirmation drawer:** deleting a workout from History detail opens a bottom drawer instead of a center modal.
- **Predictive back:** replaced the plain back handler with `PredictiveBackHandler`; while gesturing back from History, Settings, detail or summary, the destination screen is revealed underneath as the top screen slides with the gesture.
- **Widget sizing:** wide launchers reporting a 4x2 widget around 366x200 dp now stay in the side-by-side wide layout, and the minimum resize height drops to 40 dp so the widget can be shrunk vertically.
- **Tests:** 156 full-edition tests and 159 lite-edition tests.

## 0.3.2

- **Minimal widget:** the home-screen widget is now just the watts wordmark, a big push-up number and the square-cell progress grid. Removed the TODAY label, streak, active days, captions and indicator dots; the preview image is rendered from the real widget renderer.
- **Progress heatmap:** renamed the in-app element to `your progress` (and the History switch to list / progress). It now starts with the latest 15 columns, extends back through older history, scrolls horizontally with the newest days in view, and adds short month labels along the top. Removed the "last 15 weeks" label.
- **Bottom drawers:** tapping a heatmap day, opening the counting guide and opening the finish-session confirmation now slide up as bottom drawers instead of center modals. Removed the `FINISH SESSION` heading.
- **Workout and summary polish:** the rest countdown progress bar now moves smoothly between timer ticks. Removed `WORKOUT COMPLETE` and `SET LOGGED` from the finished session screen; personal best remains.
- **Settings layout:** the About section (version, open source, privacy, licences) moved into the black inverse-radius lower field with dark cards and buttons. Your data (export, import, clear local history) moved into a collapsible `advanced` section below the credits at the very bottom of Settings.
- **Motion and haptics:** segmented controls and switches now show real velocity-driven blur while moving, and the switch thumb keeps equal left/right padding in both states. Turning on `haptic feedback` in Settings plays a happy rising multi-pulse pattern instead of one flat buzz.
- **Back gesture:** enabled Android predictive back (`android:enableOnBackInvokedCallback`).
- **Home spacing:** added breathing room between the light paper panel and the black global push-ups section.
- **Tests:** 155 full-edition tests and 158 lite-edition tests, including scrollable history, month labels and the redesigned widget renderer.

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
