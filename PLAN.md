# WATTS up: Product & Engineering Plan

> **One-liner:** a focused, open-source push-up companion for Android that counts reps hands-free,
> keeps your streak alive, and, only if you opt in, adds your reps to a live global counter.

This document is the source of truth for product, design and engineering decisions. Everything
needed to rebuild the app from scratch (copy, colours, type, layout, illustrations, algorithms,
data shapes and API contracts) lives here. No external artwork, screenshots, fonts or datasets are
required; all graphics are original to this project (vector / Canvas drawings plus generated
transparent counting-guide illustrations) and all typefaces are open source.

> **0.4.16 revision note:** every bottom drawer now applies an iOS-style card-stack
> presentation: the whole app scales to 92% into a 24 dp rounded card over a near-black backdrop
> (with light system bar icons even in the light theme), driven frame for frame from the drawer's
> live offset so dragging, settling, scrim dismissal and predictive back zoom the card in and out
> in sync with no trailing delay. The finish-session drawer shares the same drag-synced recede and
> predictive back preview. Bottom drawers use an edge-to-edge fullscreen dialog window so the
> scrim covers the status bar and tall sheets keep their actions on screen, and buttons inside a
> drawer slide it down before dismissing it. Debug builds install
> alongside release under the label `watts up debug` with an inverted volt launcher icon. Version
> is `0.4.16` / version code `27`.
>
> **0.4.15 revision note:** the achievement celebration is now a restrained ink/volt bloom with
> hairline rings, a single landing ripple, spring-settled badge, rolling milestone number and
> staggered type instead of shader rays/particles; it holds until accept and snaps under reduced
> motion. Version is `0.4.15` / version code `26`.
>
> **0.4.14 revision note:** heatmap day-drawer workout log cards open their session detail (and
> dismiss the drawer); the session detail header drops its top-left back circle and the Summary
> screen drops its top-right `back home` X (system/predictive back and the bottom `done` button
> still exit). Version is `0.4.14` / version code `25`.
>
> **0.4.13 revision note:** profile and settings drop the top-left circular back button (system and
> predictive back still navigate); the `earned X out of Y available` numbers use neon/ink
> highlights; detector thresholds rise to relaxed 1.44×/1.08×, balanced
> 1.54×/1.12×, strict 1.66×/1.15× with a 480 ms descent dwell measured from descent onset and a
> lower upward-drift ceiling, rejecting ~1.36× head-to-chest twists recorded at ~11 fps; the launch
> website adds a profile/achievements section and refreshed app captures. Version is `0.4.13` /
> version code `24`.
>
> **0.4.12 revision note:** the crop editor centers its title, circle, hint and action buttons
> as one group with reserved vertical margins so dialog window insets cannot push the buttons off
> screen. Version is `0.4.12` / version code `23`.
>
> **0.4.11 revision note:** the crop editor dialog forces a match-parent window height so its
> bottom action row is never pushed below the display. Version is `0.4.11` / version code `22`.
>
> **0.4.10 revision note:** the profile photo crop editor sizes its circle from the available
> safe-drawing bounds so the cancel/use-photo action row always stays on screen; profile tab drag
> pointer input sits outside the translating graphics layer so drag deltas never flip direction.
> Version is `0.4.10` / version code `21`.
>
> **0.4.9 revision note:** heatmap intensity is relative to the largest day in the tracked range
> (quartiles of `maxDayReps`) instead of fixed rep buckets; profile drag switches faster via a lower
> threshold, fling velocity and shorter 90/150 ms transitions; the unlocked count moves into the
> achievements list as `earned X out of Y available` in lowercase Plus Jakarta Sans; picked profile
> photos pass through a circular pinch/drag crop editor; privacy, licences and all remaining
> dialog confirmations/time picker/server editor open as bottom drawers; theme switching blends
> the palette in one composition instead of crossfading two copies of the app. Version is `0.4.9` /
> version code `20`.
>
> **0.4.8 revision note:** segmented-selector tab changes use the same slide-in plus
> velocity-blur transition as profile drag releases; the `X / Y UNLOCKED` meter appears only on
> the achievements tab and its low-contrast progress bar is removed. Version is `0.4.8` /
> version code `19`.
>
> **0.4.7 revision note:** the startup loading screen is the one-line `watts` wordmark with its
> arrow badge filling bottom-up in neon, no extra copy. Version is `0.4.7` / version code `18`.
>
> **0.4.6 revision note:** heatmap day drawers list every achievement earned that day with
> descriptions beneath each label/emoji; the branded loading screen has a finite progress bar and
> minimum 700 ms dwell with fade into the app; profile pull-up reveal animations are removed and
> replaced by finger-following tab dragging with velocity-driven horizontal blur/stretch and slide
> transitions; profile photo editing is triggered by pressing the picture/camera badge (small X
> removes it) instead of text buttons; rolling-number blur render effects are cached per quantized
> radius; the finish-session drawer slides/drags like a real bottom sheet; detector thresholds rise
> (balanced 1.28× down / 1.08× return) with a 380 ms DOWN dwell to reject quick head/chin dips.
> Version is `0.4.6` / version code `17`.
>
> **0.4.5 revision note:** rolling-number hardware blur and trail fallback are restored; a branded
> startup loading screen gates settings/Room/dashboard/global-cache/achievement warmup so Home's
> launch animation runs alone, profile tabs support horizontal swipe, profile photos use an
> in-memory bitmap cache to avoid placeholder flashes when returning from session detail, the
> small dot beside `pushing since` is removed, and the workout detail screen lists the
> achievements earned in that session. DataStore default writes and main-thread
> `OkHttpClient` / PackageManager work are dropped from launch. Version is `0.4.5` / version
> code `16`.
>
> **0.4.4 revision note:** Profile streak surfaces use the shared `Whatshot` flame icon, Profile
> opening is lighter (one shared reveal timeline, static stat numbers, no per-checkpoint springs,
> timed background achievement warmup), rolling numbers drop per-frame hardware blur/trails for
> smooth launch animations, the finish-session confirmation is an in-window drawer instead of a
> separate dialog window, and celebrations use a restrained ink/volt shader field that holds until
> the user taps `accept` / `accept & next` (never auto-dismissing). Version is `0.4.4` / version
> code `15`.
>
> **0.4.3 revision note:** profile scroll/tab/reveal state persists across workout detail
> navigation, Home heatmap opens pre-scrolled to the newest week with no right-to-centre flash,
> achievement math is lazy and only computed while the profile is visible, legacy-name writes and
> historical seeding no longer block or crowd the launch frame, and the architecture gate caches
> compatible installs. Day One is deduplicated and linked to the first first-day session. The
> profile view gets a distill/bolder/delight pass (hero unlock meter, avatar edit badge, bolder
> typography/stats, EARNED/LOCKED sections, earned-card volt treatment and press feedback);
> haptic feedback copy is now `vibrations on some actions`. Version is `0.4.3` / version code `14`.
>
> **0.4.2 revision note:** earned achievements sort before locked ones, tapping an unlocked
> achievement opens its producing workout directly (single session) or a session-log drawer listing
> every associated workout and date, and every unlock gets its own queued celebration animation
> driven by an AGSL `RuntimeShader` (rotating rays, shockwaves, particles, twinkle) with a Canvas
> fallback and longer rare treatment for major milestones. Profile setup uses a native photo picker
> stored privately plus neutral generated names; History/Progress share the staggered card reveal;
> Home today pushes opens the profile on History and the progress card opens it on Progress; the
> streak-restore callout only appears when missed days can actually be recovered. Startup
> achievement math, unlock seeding and heatmap work run off the main thread. Version is `0.4.2` /
> version code `13`.
>
> **0.4.1 revision note:** the history hub becomes a profile page with optional onboarding
> name/photo (neutral generated fallbacks when skipped), a flat achievements list with
> progressive streak/daily/lifetime checkpoints, repeatable `×N` records and hidden easter eggs,
> private optional-reason streak freezes backed by Room migration 1 → 2, heatmap achievement pins,
> and animated unlock celebrations (with a rare burst and rolling count for hard milestones such as
> 10,000 lifetime reps).
>
> **0.4.0 revision note:** temporary detector-review tooling (`BuildConfig.DETECTOR_REVIEW`) adds a
> live workout overlay with raw/smoothed face scale, baseline, thresholds and confirmation counters
> plus an UP CHECK diagnosis, and records numeric per-frame telemetry and workout events to local
> JSON sessions that can be exported and analyzed with `tools/analyze_detector_telemetry.py`
> (see [`docs/DETECTOR_REVIEW.md`](docs/DETECTOR_REVIEW.md)). No camera frames or images are saved.
> Telemetry-driven tuning lowers confirmation to time-gated low-frame-rate thresholds, preserves
> pending confirmations across short face-loss gaps, caps baseline drift after gaps, adapts the
> baseline symmetrically at calm tops and adds a peak-relative return fallback for stale baselines.
> Version is `0.4.0` / version code `11`.
>
> **0.3.7 revision note:** the wider Plus Jakarta Sans replaces Inter Tight across the app and
> widget renderer. Home and Settings use inverse bottom-radius panels over a black field. Workout
> haptics use direct platform vibrator effects with a Settings toggle, and a first-launch camera
> throughput probe chooses the analysis resolution. The in-app `your progress` heatmap centers the
> current week, scrolls back through older history with lowercase wide-font month labels aligned
> to their starting column, clamps milestone emojis inside the grid, and opens an expandable day
> detail drawer plus counting guide, delete confirmation and finish-session confirmation drawers.
> The minimal widget shows only the watts wordmark, a big rep number and the responsive square-cell
> progress grid. Predictive back follows the gesture and continues to completion without
> restarting. Selective rolling digits clip the full text layout so spacing never shifts. The
> Advanced settings accordion animates, and clear local history uses a drawer with a hold-to-clear
> action. The project is licensed under GPL-3.0. The expandable day drawer now respects the
> status-bar inset at full height, and RollingNumber remembers settled values per live navigation
> entry (cleared on push/pop) so back navigation does not replay number transitions while fresh
> visits roll again. Dark theme lifts its paper/card surfaces and uses pure black lower fields so
> the inverse rounded panel stays visible. See [`CHANGELOG.md`](CHANGELOG.md) for details.

---

## 1. Product principles

1. **One job, done beautifully.** Open the app, see your day, start a set. Everything else is one
   layer down.
2. **Quietly athletic.** High-contrast editorial typography, oversized numerals, generous rounded
   cards, one electric accent. No dashboards full of charts, no guilt, no paywalls.
3. **Private by default.** Camera frames are processed entirely on-device and are never stored.
   Workouts live on the phone. Sharing to the global counter is an explicit, reversible opt-in.
4. **Honest live data.** The global counter is a real count from real opt-in contributions, streamed
   in real time. When the server is unreachable we say so and show the last known value.
5. **Free and open source.** Every feature is available to every user. No accounts, no ads, no
   subscriptions.
6. **Feels alive, stays calm.** Motion is used to confirm a rep, celebrate a set and show that the
   world is counting, never to decorate idle screens.

### Naming & voice

- Product name: **WATTS up** (written `watts up` in the app label; wordmark reads **watts** followed
  by a small volt `up` arrow badge).
- Voice: lowercase, short, warm, never shouty. Buttons are verbs (`start workout`, `finish set`,
  `share result`). Numbers are the hero; supporting copy gets out of the way.
- Taglines: `push-ups, powered up.` · `every rep counts.` · `hands-free reps.` ·
  `your reps. your call.`
- Micro-copy rules: no exclamation marks in body copy, no shaming ("you haven't worked out"),
  no fake urgency. Empty states point to the next action.

---

## 2. Brand & visual identity

### 2.1 The mark

- **Wordmark:** `watts` set in Plus Jakarta Sans ExtraBold/Black (tight tracking, lowercase) with a small rounded
  badge (18 × 18 dp) containing an upward arrow / `up` glyph sitting on the baseline to its right.
  The badge is volt with ink glyph on light surfaces, and swaps colour with the surface on dark.
- **App icon (adaptive, API 26+):** 108 × 108 vector: ink background, volt zig-zag "W" stroke
  joined to a white upward arrow at the top-right, aligned inside the 66 dp safe zone. Monochrome
  layer uses the same path in white. Source-of-truth SVG kept at `assets/icon.svg`.
- **Notification icon:** flat white W + arrow silhouette, 24 dp grid.

### 2.2 Colour tokens

Two complete themes plus **System** (follows Android). Light is the default on first launch.

| Token | Light | Dark | Use |
| --- | --- | --- | --- |
| `paper` | `#F4F3EE` | `#131611` | Screen background / inverse panel |
| `surface` | `#FFFFFF` | `#151713` | Cards, sheets, inputs |
| `surfaceAlt` | `#ECEBE4` | `#1E211B` | Inset stat strips, selected tracks, pills |
| `ink` | `#0C0D0B` | `#F4F6EE` | Primary text, primary buttons, active pills |
| `onInk` | `#F9F9F5` | `#0C0D0B` | Text/icons placed on `ink` |
| `inkMuted` | `#71746B` | `#9B9F93` | Body copy, supporting labels |
| `inkFaint` | `#AAA9A0` | `#62665C` | Future days, disabled content, decoration |
| `hairline` | `#E2E0D7` | `#282C24` | Dividers, outlined pills |
| `volt` | `#C9F23C` | `#CEFB40` | Brand accent: live dot, up badge, streak flame on dark, PR badge |
| `inkOnVolt` | `#0C0D0B` | `#0C0D0B` | Text/icons placed on volt |
| `globalCard` | `#0C0D0B` | `#CEFB40` | Home global counter card |
| `onGlobalCard` | `#F9F9F5` | `#0C0D0B` | Primary text on global card |
| `onGlobalCardMuted` | `#9DA096` | `#4F5B1C` | Secondary text on global card |
| `danger` | `#D84632` | `#FF6B57` | End/discard/delete actions |

Usage rules:

- Volt is a **seasoning**, never a surface: up badge, depth meter fill, PR badge, active heatmap
  cells, tracking highlights and primary action buttons. Target ≤ 8 % of pixels.
- Home's paper panel ends in rounded bottom corners over a black lower field; the global count sits
  unboxed on that black field in both themes. Settings uses the same paper-over-black reveal for
  its credits. Legacy `globalCard` colour tokens remain defined but are no longer used for a card.
- On the full-screen workout camera surface, colours are fixed to near-black `#080907`, off-white
  `#F7F8F2`, muted `#9CA093`, volt and `#FF5B49` for end/discard.

### 2.3 Typography

Bundle open-source fonts as static TTFs (no runtime download):

- **Plus Jakarta Sans**: display and UI (weights 400, 500, 600, 700, 800; `FontWeight.Black` maps
  to the bundled 800 cut). Wider counters and a visibly broader silhouette than the previous Inter
  Tight. `InterTight` and `Inter` remain source aliases pointing at this family.
- **JetBrains Mono**: uppercase micro-labels, timers, technical metadata (weights 500, 700).

| Style | Font | Size / line | Tracking | Notes |
| --- | --- | --- | --- | --- |
| `displayHero` | Plus Jakarta Sans ExtraBold/Black | responsive 44-82 sp / 0.9× | −3 % | Today count, global count |
| `displayXL` | Plus Jakarta Sans ExtraBold/Black | 120-148 sp / 0.85× | −4 % | Live rep count |
| `screenTitle` | Plus Jakarta Sans ExtraBold/Black | 44 sp / 1.0 | −2.5 sp | `settings`, `your history` |
| `onboardingTitle` | Plus Jakarta Sans ExtraBold/Black | 40 sp / 1.02 | −1.8 sp | Welcome / feature titles |
| `cardTitle` | Plus Jakarta Sans Bold | 23 sp / 1.1 | −0.6 sp | `this week`, section headings |
| `statValue` | Plus Jakarta Sans Bold | 28 sp / 1.0 | −0.8 sp | Week / month / all-time numbers |
| `body` | Plus Jakarta Sans Medium | 16 sp / 1.45 | 0 | Supporting copy |
| `bodyStrong` | Plus Jakarta Sans SemiBold | 16 sp / 1.45 | 0 | Emphasised phrases inside body copy |
| `label` | JetBrains Mono Medium | 11 sp / 1.2 | +1.3 sp, uppercase | `SET 01`, `REST`, section headers |
| `button` | Plus Jakarta Sans Bold | 17 sp / 1.0 | −0.2 sp | Pill buttons |
| `caption` | JetBrains Mono Medium | 10 sp / 1.3 | +0.8 sp | Timer chips, tiny metadata |

Hero numbers shrink by digit count (Today: ≤3 digits 80 sp, 4 → 72, 5 → 62, 6 → 54, 7 → 46,
8+ → 40; global card: 4+ digits 62 sp shrinking to 38 sp for 12+; live rep counter: ≤2 digits 148,
3 → 124, 4 → 100, 5+ → 82; Summary/detail hero: ≤2 digits 124, 3 → 108, 4 → 86, 5 → 70, 6+ → 58).
The Home stat strip uses compact notation from 10,000 up (`12.4k`, `1.2m`) while heroes always show
the full grouped number (`9,727,929`). Every animated count uses a shared `RollingNumber` that rolls
whole numbers: a single eased float counts through intermediate integers (0 to 24 visibly passes 1,
2, 3), adjacent whole values slide vertically across a 3D drum with foreshortening, edge fade, seam
shading and velocity-driven blur/tilt, layout width stays stable, and accessibility exposes only
the final formatted value. Values animate with 32-bit integers so the final frame is exact. Time,
average per rep, sets, best set, set chips, rest countdowns, session timers, history duration chips
and heatmap day totals all use `RollingNumber` as well.

### 2.4 Layout, shape, depth

- Screen side padding **20 dp**; card inner padding **24 dp**; gap between home cards **12 dp**.
- Radii: hero cards **30 dp**, grouped settings cards **28 dp**, inset stat strips **22 dp**, list
  rows **24 dp**, dialogs/sheets **32 dp**, circular buttons **full**, pills **full**.
- Buttons: height **58 dp** (primary), **48 dp** (small); circular icon buttons **56 dp**; minimum
  touch target 48 dp.
- Elevation is drawn, not shadowed: cards sit directly on `paper`; primary buttons use the `ink`
  or neon `volt` fill; each screen adds a soft dithered radial glow behind the top-right area.
  Decorative line and ring artwork is gone entirely, keeping the layout minimal and fast.
- Home and Settings place their scrolling paper content in a panel with 32 dp rounded bottom
  corners over a black lower field. Home's global counter and Settings' wordmark/credits sit on that
  black field; Home's `start workout` / history action bar is fixed above the navigation inset
  instead of scrolling with content.
- Edge-to-edge: content pads by `statusBars` / `navigationBars` through Compose insets. Portrait
  phone layout is the design target (360-430 dp wide); content is vertically scrollable so small
  screens and large font scales never clip.

### 2.5 Motion

- Screen changes: `AnimatedContent` slide by 20-25 % of width + fade over 270 ms in, 220 ms out.
- Press feedback: pill and circle buttons scale to 0.97 / 0.93 with a 90 ms tween; no ripple on
  custom buttons; rows use the platform ripple.
- Counts: every visible count uses `RollingNumber` (Today, week/month/all-time, streak, global total,
  live set count, timers, average per rep, sets, best set, rest countdowns, Summary and detail
  heroes, progress stats, Heatmap day drawer totals, last-7-days total, history rows and duration
  chips). It counts through intermediate whole numbers on a 3D drum with vertical foreshortening,
  seam shadows, edge fade and velocity-driven blur/tilt over 300-680 ms per call; a mid-flight value
  change continues from the current displayed point without resetting. Only characters that differ
  between adjacent formatted values roll; unchanged prefix/suffix characters stay fixed and crisp
  on a static layer. Both layers clip the full text layout at the changed character bounds, so
  glyph spacing and letter gaps between moving and static digits remain exact. Rest progress
  updates with the 200 ms timer tick and eases linearly between ticks instead of jumping.
- Rep counted: the live number rolls to the new value and springs with a subtle scale pop, the depth
  meter fills, and a direct platform vibrator tick fires (unless haptics are disabled).
- Toggles and theme: segmented controls slide their ink pill between options on an interruptible
  spring with velocity-driven horizontal blur applied in a graphicsLayer render effect; switches
  spring their 24 dp thumb across a 20 dp travel (4 dp inset on both sides) with a subtle velocity
  blur and animate track/border colours, with no centre dot; changing the theme crossfades the
  entire Material palette over 300 ms. Turning on haptics in Settings plays a rising multi-pulse
  vibrator preview.
- Hold actions: holding `finish set` or drawer `finish` runs for 1.5 seconds. Instead of a straight
  left-to-right wipe, a soft radial volt bloom expands from the centre with two wobbling trailing
  lobes, a glossy top highlight and a slight pill compression; releasing early drains smoothly and
  cancels. The label sweeps vertically (upward slide, like the rolling numbers) between `finish set`
  and `keep holding` instead of swapping instantly. While held, platform haptic pulses grow in
  intensity and duration, ending in a firm double pulse if the hold completes.
- Live global count: the rolling odometer above with no status dot, `LIVE` label or last-seen text
  (the web dashboard keeps its own live indicator for the server page).
- Onboarding: horizontal slide (one third of width in, one quarter out) + fade between pages; the
  mono step label updates `01 / 03` → `02 / 03` → `03 / 03`.
- All motion is finite tween/spring based, so screenshots and UI tests settle deterministically;
  there are no infinite decorative animations in the Android UI.

### 2.6 Original artwork

1. **Your progress heatmap:** contribution grid of rounded squares showing the latest 15 columns
   (105 days) in view with the current week centered, plus 7 trailing future columns and any older
   history extending to the left; it scrolls horizontally starting centered on today. Lowercase
   short month labels (`nov`, `dec`, ...) in wide Plus Jakarta Sans sit along the top, left-aligned
   to the cell edge of the column where each month begins. Five intensity levels (recessed empty
   surface through four volt opacities), a thin ink ring on today, and milestone emojis pinned to
   the top-right corner of their day cell and rotated like stickers, clamped inside the grid bounds
   so an edge/today badge never clips. The first tracking day carries a rotated `🐣`; future
   achievements can add more `HeatmapBadge(date, emoji, rotationDegrees, label)` entries without
   changing the grid. Cells are tappable and open the day-detail bottom drawer. Used on Home,
   History and the AppWidget (widget shows a responsive recent-week window).
2. **Face-distance illustration (onboarding + counting guide):** a side-view pose diagram drawn
   for the project and stored as transparent PNGs (`res/drawable-nodpi/counting_guide_light.png`
   and `counting_guide_dark.png`). A grey outline shows the raised high-plank position; a solid ink
   silhouette shows the lowered push-up pose, with a bold curved downward arrow between them. The
   phone lies flat on the floor at the right in side profile, its top-surface front-camera lens near
   the person-facing edge, with a lime field-of-view cone, three progressive sensing arcs and
   corner tracking brackets framing the lowered face. The dark-theme variant recolors the figure
   to off-white, keeps the volt accents and lifts the phone tones so the artwork works on dark
   cards. No text, faces or photos; transparent background lets card surfaces show through.
3. **Opt-in illustration:** an outlined globe circle with two latitude curves and one longitude
   curve, a volt dot in the centre, and three tiny outward ticks, paired with a small lock glyph.
4. **Depth meter:** eight 4 dp rounded bars with symmetric heights (8, 12, 16, 20, 20, 16, 12,
   8 dp) that fill volt left-to-right as the tracked face approaches the "down" threshold. Shown
   only while camera tracking is active (not while preparing, resting, paused or in manual mode,
   where `TAP +1 FOR EVERY REP` appears instead).
5. **Empty history:** a large minimalist `0` over empty space with no line motif or mascots.
6. **Widget:** a minimal rounded ink AppWidget card with a soft corner glow showing only the
   `watts` wordmark with its volt arrow badge, one big push-up number and a responsive recent-week
   heatmap grid with square cells and the rotated first-day chick emoji. Compact widgets under
   190 dp use 8 recent weeks; any landscape widget with width/height ratio >= 1.35 (including real
   Pixel 4x2 bounds around 366x199 dp) puts the wordmark and number beside the grid; taller wide
   widgets place the grid below them. `minResizeHeight` is 40 dp and the renderer minimum height
   is 48 dp so users can shrink the widget vertically. There is no `TODAY` label, no streak, no
   active-days caption, no indicator dot and no `15 WEEKS` text. The preview drawable is rendered
   from the real widget renderer.

---

## 3. Screen specifications

Navigation is a small in-app stack managed by `MainViewModel` (no nav library needed) rendered with
`AnimatedContent`: Onboarding → Home, with Home → Workout → Summary, Home → History → History
detail, Home → Settings. Predictive back is enabled in the manifest
(`android:enableOnBackInvokedCallback="true"`) and handled by `PredictiveBackHandler`: while the
user drags back from History, Settings, History detail or Summary, the destination screen is
rendered underneath and the top screen translates right and scales slightly with gesture progress.
Releasing completes pop navigation; cancelling returns the top screen. On Home the handler is
disabled so the system predictive home animation runs. System Back inside a drawer/dialog dismisses
it first; on pages with a back button it pops the stack; on Home it backgrounds the app. On the active workout, system Back and
the top-left `stop` pill both open the finish-session confirmation bottom drawer instead of ending
the session: its `finish` action is a 1.5 second hold (save with any reps → Summary, zero reps → Home)
and `keep going` dismisses it. Onboarding pages 2-3 handle Back internally to return to the
previous page.

> **Exiting-content rule:** `AnimatedContent` keeps the outgoing screen composed while it fades or
> slides out. That outgoing branch must never contain navigation side effects such as
> `LaunchedEffect { goHome() }` when its state becomes null; otherwise ending a workout would
> immediately clobber the incoming Summary target. Workout/Summary/detail branches therefore render
> plain paper when their state is momentarily null; all navigation happens only in ViewModel
> actions. `AppIntegrationTest` guards this handoff end to end.

### 3.1 Onboarding (first launch only, 3 pages)

Full-screen `paper` background with a subtle volt radial glow top-right. Top row: back circle
(page 2+ only) and mono step indicator `01 / 03`. Bottom-anchored content, scrollable if needed.

- **Page 1: Welcome.** Open paper space with a soft radial volt glow; no line artwork. Title:
  `welcome to` + wordmark `watts↑` on its own line. Body: *"push-ups, powered up. watts up counts
  your reps hands-free, keeps your streak alive, and shows you the world pushing with you."*
  Supporting muted paragraph: *"no account. no paywall. your workouts stay on your phone."* Primary
  CTA: `let's go`.
- **Page 2: Hands-free counting (full edition).** Card with the Face-distance illustration. Label:
  `HOW IT COUNTS`. Title: `hands-free reps.` Body: *"set your phone on the floor facing you. watts
  up watches how close your face gets to the camera and counts every clean rep. no wearables, no
  tapping."* Small bullet list with check icons: `front camera only`, `frames stay on your phone`,
  `tap +1 anytime to add a missed rep`. Primary CTA: `got it`.
- **Page 2: Manual counting (lite edition).** Card with the original tap-target illustration
  (`ManualCountArt`: volt "+1" button, ripple rings and `TAP +1 AFTER EACH REP` pill). Label:
  `HOW IT COUNTS`. Title: `tap to count.` Body: *"keep your phone within reach. tap +1 after every
  rep. no camera, no setup, no wearables, and it works on any phone."* Bullets: `no camera
  permission needed`, `works on any phone`, `hold finish set when a set is done`. Primary CTA:
  `got it`. Page 1 body and the page 3 footer omit camera/hands-free wording in this edition.
- **Page 3: Global count is opt-in.** Card with the globe/lock illustration. Label: `YOUR CALL`.
  Title: `your reps. your call.` Body: *"you can always see the live global push-up count. sharing
  is opt-in: we only send the number of reps in a finished workout and a random install ID."*
  Two large selectable option rows (26 dp radius, radio indicator, icon). The selected row gets a
  2 dp `ink` border, a `volt` icon tile and a `volt` check circle with `ink` check; unselected rows
  keep a 1 dp `hairline` border and an empty outlined circle:
  - **join the global count**: *"add my workout totals to the live world count."*
  - **keep it local**: *"nothing leaves this phone. you can change this anytime."*
  CTA: `start moving` (disabled until one option is selected). Footer note (full): *"never shared:
  camera frames, face data, location, contacts or an account."* Lite omits camera frames and face
  data from that note.

Completing page 3 writes `onboarded = true` and `globalOptIn = selection` then opens Home.

### 3.2 Home

Black root background (`#080907`) with a scrolling column above a fixed bottom action bar. The
upper content sits in a paper panel (`colors.paper`, 32 dp rounded bottom corners) with 20 dp side
padding and status-bar inset; that panel ends above the black lower field.

1. **Top bar:** wordmark left, 44 dp circular surface settings button (gear icon, content
   description `settings`) right.
2. **Today card** (`surface`, 30 dp radius):
   - Hero row only (no eyebrow label, no indicator dot): rolling hero number + two-line label
     **push-ups / today** (22 sp Bold). The number rolls through 3D whole values into place on
     entry and on changes.
   - Inset strip (`surfaceAlt`, 22 dp radius, inset 10 dp from the card edges, 18 × 16 dp padding):
     three equal columns: value 28 sp Bold over a 13 sp `inkMuted` label `this week`, `this month`,
     `all time`. Values of 10,000+ use compact notation.
3. **Your progress card** (`surface`, 30 dp radius, 20 dp padding):
   - Header row: `your progress` (23 sp Bold) left; flame glyph + rolling streak number right.
   - `PushupHeatmapGrid` fills full width at 132 dp height: lowercase wide-font month labels
     along the top left-aligned to each month's starting column, then the latest 15 week columns
     with the current week centered (7 trailing future columns sit to its right and older history
     extends and scrolls to the left), 7 rows from the chosen week start, five intensity levels
     (surfaceAlt then four volt opacities), thin ink ring on today, and rotated hatching-chick
     emoji overlapping the first tracking day's corner, clamped inside the grid so it never
     clips. Every non-future cell is tappable; choosing a day opens `HeatmapDayDetailDialog` as an
     expandable bottom drawer (opens partially, drag up to maximize) with that day's total reps,
     achievement badges, workout logs, sets, duration and start time. Tapping future cells does
     nothing.
   - Footer row (right aligned): `N active days · N reps` in mono caption. There is no `last 15
     weeks` label.
4. **Global counter (unboxed on the black lower field):** a 24 dp gap separates the rounded paper
   panel from this section. Header row `global push-ups` in off-white left and mono `TODAY +12,480`
   right when a snapshot exists. Below it, the big rolling grouped total (`9,727,929`) in off-white,
   sized 58 sp down to 32 sp by digit count; `···` when no snapshot is known. There is no card,
   globe button, connection status, status dot or last-seen text. Offline/connecting states keep
   showing the cached or live number without extra chrome.
5. **Fixed action bar:** black background matching the lower field, navigation-bar inset, 20 dp side
   padding and 12 dp vertical padding. 12 dp gap: primary pill `start workout` fills remaining
   width, 58 dp tall, neon `volt` background with `ink` label and no play icon; beside it a 58 dp
   circular glass history button (history icon, content description `your history`). This row stays
   fixed while the content above scrolls.

Source of truth flows from Room + DataStore + global stream so every value updates live when
returning from a workout or changing settings.

### 3.3 Active workout (full-screen, fixed dark palette)

- **Background:** `#080907`. When camera permission is granted and the camera is on, a full-screen
  front-camera `PreviewView` sits at 40 % opacity under a 25 % black scrim and a vertical gradient
  (`#080907` 18 % at top → 40 % mid → 86 % above the dock → 97 % at the bottom). Without a camera
  preview, only a soft volt radial glow sits behind the stage. Keep screen on while this screen is
  active.
- **Get-ready countdown:** starting a workout opens in `preparing` for 3 seconds before counting
  begins. A centred volt stage reads `get ready`, shows the 3-2-1 countdown and `get into plank
  position.`, with a `start now` pill to skip straight to counting. The tracker stays disabled,
  manual rep controls are hidden, and the camera analyzer stays idle until the countdown ends or
  is skipped.
- **Top bar:** 46 dp glass pill `stop` with visible label (opens the finish confirmation drawer);
  centre column: rolling mono `SET 01` and a tracking status line as **plain text** (no pill, no
  background, no indicator dot); right 46 dp glass circle camera toggle (on/off) in the full
  edition. The lite edition hides the camera toggle but keeps the same side slot width so the
  status stays centred. Status content:
  - `manual mode` in volt in the lite edition when the session is running
  - `camera off` whenever the pipeline is unavailable (denied permission, binding failure or
    toggled off)
  - `find a spot for your phone` while searching for a face (calibrating without a face, or no
    face in view)
  - `calibrating · hold your plank` during the ~0.45 s baseline capture while a face is visible
  - `counting` in volt when tracking up/down with a face found
  - overridden by `paused` or `resting` when those states apply. `LIVE` and all indicator dots are
    removed from the active workout.
- **Centre stage:** giant rolling current-set count (Plus Jakarta Sans ExtraBold/Black, 148 sp for
  ≤2 digits) with 3D drum depth on movement and a subtle scale pop + direct vibrator tick per rep.
  Under it, a mono row `TOTAL 24` (rolling, dims to `TOTAL 0` before the first rep) and, when the
  camera tracker is active, the 8-bar **depth meter** which fills volt as the face approaches the
  down threshold. While preparing, resting, paused or in manual/camera-off states the meter is
  replaced by the mono `TAP +1 FOR EVERY REP` hint. The lite edition get-ready copy reads
  `get set, then tap +1 after every rep. counting starts in a moment.` with
  `get comfortable and ready to count your reps.` above `start now`.
- **Bottom controls (minimal floating, no heavy dock card):** 16 dp side margins above the
  navigation inset.
  - Row 1: rolling timer chip (`timer icon + mm:ss`, glass pill) on the left. There is no `LIVE`
    or indicator dot; pause/rest states are shown in the top-bar status.
  - Row 2: 56 dp circular glass **pause/resume** button, 56 dp circular glass **+1** button
    (adds a manual rep, works even while paused), and flex primary white pill **finish set**
    (enabled when current set has ≥ 1 rep and the session is not paused; disabled otherwise with
    35 % opacity). Finishing a set is a 1.5 second hold: an organic radial volt bloom expands from
    the centre with wobbling lobes, gloss and subtle scale, shows `keep holding`, and completes
    only after the full duration; releasing early drains the bloom and cancels. A quick tap does
    nothing. While holding, the vibrator emits pulses that grow in intensity and duration, ending
    with a firm double pulse on completion and cancelling on early release (all gated by the
    haptics setting). Pause/resume and skip-rest controls emit softer control ticks.
  - Top-left `stop` pill opens the finish confirmation drawer (see below); it never ends a session
    on tap.
- **Finish confirmation drawer:** a dark bottom drawer (rounded top corners, drag handle, no
  `FINISH SESSION` eyebrow) titled `finish this session?` (or `leave without a workout?` when zero
  reps) with body copy summarising logged reps, `keep going` to dismiss and return to the session,
  and a `finish` pill that uses the same 1.5 second fluid hold. System Back, the top-left `stop`
  pill and `finish workout` from the rest sheet all open this drawer. Its `finish` hold uses the
  same rising haptic pulse sequence.
- **Camera off / denied:** on first entry, if permission is not granted, the system camera
  permission dialog is launched once. If denied or unavailable, the screen stays fully usable with
  manual `+1`; a plain-text line under the top bar (no pill, border or dot) reads
  `camera off · counting manually` with an `allow camera` text button (re-requests or opens app
  settings after a permanent denial). Toggling the camera button off immediately unbinds the camera
  and marks the set manual.
- **Rest sheet:** after `finish set` with ≥ 1 rep, the current set is appended, the current count
  resets to 0, set number increments and a 30 s rest begins. A bottom sheet (same dock footprint,
  expanded) shows: mono volt `REST`, rolling title `set 1 logged.` with a check + rolling `14 reps`
  summary chip, large rolling countdown rounded up (`0:29` while 28.4 s remain), rolling `next set
  in` / `rest 0:01` labels, a full-width volt progress bar whose width animates smoothly between
  the 200 ms timer ticks, a glass `+30s` pill and a white `skip rest` pill, and a centred `finish
  workout` text button. Countdown reaching 0 automatically starts the next set. Active
  timer pauses during rest; rest time accumulates separately (the sheet's small `rest m:ss` label
  shows accumulated rest so far). `finish workout` opens the finish confirmation drawer; confirming
  with the hold moves to Summary.

### 3.4 Workout summary

`paper` background with a soft volt radial glow top-right, no line artwork. Scrollable column,
20 dp sides.

- Top row: date (`FRI, DEC 18 · 4:17 PM`) left; no header close/back circle. System/predictive
  back and the bottom `done` action return Home. There is no `WORKOUT COMPLETE` label.
- Hero: rolling total count (124 sp for 2 digits, shrinking with digit count, using the shared
  odometer) + `push-ups` label, with a 9 dp-gap `PERSONAL BEST` pill (volt, bolt glyph) when total
  reps are strictly greater than every earlier workout: the first saved workout is always a
  personal best. There is no `SET LOGGED` pill; non-best workouts simply show the hero.
- **Stats card** (`surface`, 30 dp radius): 2 × 2 grid divided by hairlines: `ACTIVE TIME`
  (`1:32`), `AVG / REP` (`0.72s`), `SETS` (`3`), `BEST SET` (`12`). Each cell has a mono uppercase
  label over a rolling 26 sp Bold value so time, average, sets and best set animate like the hero
  numbers (final formatted value exposed to accessibility).
- **Set breakdown** inside the same card below a divider: mono `SETS`, a horizontally scrollable
  row of 38 dp-tall rounded chips showing each set's reps (rolling values). The first occurrence of
  the best set is a `volt` chip; other chips are `surfaceAlt`. A workout with no badge (History detail for a
  non-best workout) raises the `push-ups` label so it stays visually attached to the hero number.
- Actions at bottom: primary pill `share result` (opens Android Sharesheet with text
  `I just knocked out 28 push-ups in 3 sets, 1:32 active time. watts up.`), ghost pill `done`
  48 dp tall (→ Home). Saving already happened before this screen; the contribution (if opted in)
  is queued and sent in the background.

### 3.5 History

- Header: no back circle (system back returns home); title `your history` (44 sp Black)
  `${workouts.size} SAVED` count sits at the top-right when history is non-empty (the old
  `EVERY SET COUNTS` label is removed). Below the header, a sliding `SegmentedControl` switches
  between `list` and `progress`.
- **Empty state:** a big minimalist `0` (112 sp Black) over paper with no line artwork, title
  `no workouts yet.`, body *"your first set is one tap away."*, neon `start a set` pill (224 dp
  wide, no play icon).
- **List mode (non-empty):**
  - `last 7 days` card (`surface`, 30 dp radius, 20 × 20 dp padding): header `last 7 days` + rolling
    total `96 REPS` (compact above 10k); 7 columns each with an 88 dp-tall bottom-aligned track
    (12 dp wide rounded bars, today's bar `volt`, other bars `ink`, zero days leave the track empty
    with no dot) and a day letter below. Bar height is proportional to that day's reps (minimum
    10 dp).
  - Day groups in reverse chronological order. Group header mono uppercase (`TODAY`, `YESTERDAY`,
    `TUE · DEC 16`; include year when different). Each workout is a `surface` card (24 dp radius,
    18 dp padding, 10 dp gap): rolling hero number (30 sp Black) + `push-ups` + meta
    `3 sets · 1:32`, right an `ink` pill with a rolling short duration (`1m 32s` in mono 11 sp
    `onInk`) and chevron. Row click → History detail. Ripple/clipped press feedback.
- **Progress mode:** a `surface` card (30 dp radius, 20 dp padding) titled `your progress` with
  flame + rolling current streak at the right. A 172 dp `PushupHeatmapGrid` shows lowercase
  wide-font month labels left-aligned to their month-start columns plus the latest 15 columns
  (105 days) using the chosen Sunday/Monday week start, centered on the current week with 7
  trailing future columns; older history extends the grid further back and makes it horizontally
  scrollable. Days before the tracking start date stay empty and non-active. Active days rise
  through four volt levels, today has a thin ink ring, and the first tracking day carries a rotated
  `🐣` badge overlapping its top-right corner (clamped inside the grid when near an edge). Every non-future cell is clickable (with
  accessibility actions and per-day descriptions) and opens `HeatmapDayDetailDialog` as an
  expandable bottom drawer (starts at the half-height anchor and can be dragged up to a
  full-screen maximize): date title, weekday/today/started-tracking subtitle, rolling total reps,
  achievement badge rows (rotated emoji + label), and workout log cards with reps, sets, active
  duration and start time; empty days show a quiet empty state. The drawer has a `done` action and
  dismisses on back/scrim tap. Below the grid: rolling `reps`, `active days` and `best day` stats, then `🐣
  started <date>`. There is no `last 15 weeks` label. The badge model is a list of `(date, emoji,
  rotationDegrees, label)` entries so future milestone emojis can be added without changing the
  grid.
- Back returns Home; system Back pops to Home.

The default view is 15 columns of 7 days = 105 days anchored on the week containing today
(including future days at the end of the current week), extended backwards to the earliest tracked
day or workout (capped at 520 weeks) whenever older history exists. Pre-tracking and future days
count as empty. The UI no longer labels the window "last 15 weeks"; short month labels anchor the
horizontal axis instead.

### 3.6 History detail

No header back circle; the top `WORKOUT` label and top-right delete circle are removed. Hero
rolling number, `push-ups`, human date line (`tuesday, dec 16 · 4:17 pm`), optional `PERSONAL BEST`
pill. Reuses the Summary stats + sets card (all stats and set chips roll). Bottom: primary `share
result`; text button `delete workout` in danger. Delete opens a confirm bottom drawer: title `delete
this workout?`, body *"it disappears from your history, but reps already shared to the global count
stay counted."*, with `keep it` / `delete`. Confirming removes the Room row, navigates back to History
and recomputes stats. Pending unsent contributions for a deleted workout are removed from the
queue. Navigation is done by the ViewModel when the row is deleted; a missing workout id renders
blank paper without side effects (important while the exiting AnimatedContent branch is still
fading out).

### 3.7 Settings

Black root background with a paper panel (`colors.paper`, 32 dp rounded bottom corners) over a
black lower field. The whole page scrolls as a column: header and main settings cards live in the
paper panel; the black lower field revealed below it holds the dark About section, credits and a
collapsible Advanced section at the absolute bottom. Header: no back circle (system back returns home), title `settings`,
subtitle `make the count fit your day.` (the old mono `MAKE IT YOURS` heading is gone). Section
labels are lowercase Plus Jakarta Sans Bold 14.5 sp headings (`inkMuted`) above `surface` cards
(28 dp radius) with internal dividers or dark `WorkoutDock` cards with `WorkoutGlassBorder`
hairline borders. Rows are 62 dp minimum height with title 17 sp SemiBold and secondary text
13.5-14 sp `inkMuted`.

Paper panel sections, in order:

1. **look & feel**: inset `surfaceAlt` segmented control `auto / light / dark`. Theme applies
   immediately and persists, blending the palette over 300 ms inside one composition (no duplicate
   tree, so the selector pill never double-exposes). Below, `week starts on` with
   subtitle `the first day of your week on home, history and your progress.` and a sliding segmented
   control `sunday / monday`; updates both progress views and weekday order together and persists.
2. **how it counts**: full edition: `sensitivity` with subtitle `how far you dip before a rep
   counts.` and segmented `relaxed / balanced / strict`; divider; `counting guide` (`camera setup,
   privacy and tips`, chevron) opens the counting guide as a **bottom drawer**: face-distance
   illustration, numbered tips, privacy note *"frames are analysed live on-device by ML Kit and
   are never saved or uploaded."* and a `got it` button. Lite edition: a single card reading
   `manual counting` / *"tap +1 after every rep. no camera, no detector, no extra permission
   needed."* with no sensitivity control or camera guide. Divider; `haptic feedback` switch with
   subtitle `vibrations on some actions`, exposing `haptic feedback` as its accessibility
   label. Off disables rep ticks, control ticks and hold pulses while keeping controls usable.
   Switching it on plays a happy rising multi-pulse vibrator preview (like the hold-button pulse
   family) instead of a single flat buzz.
3. **gentle nudges**: `daily nudge` switch with subtitle `one quiet local notification a day`; when
   on, divider row `time` showing e.g. `7:00 AM` with chevron → bottom drawer with the Material 3
   time picker in 12/24 h system format. Turning on from Android 13+ first requests `POST_NOTIFICATIONS`; if
   denied (or notifications are disabled at OS level) the switch stays off and an inline note
   explains how to allow notifications in system settings with an `open settings` shortcut.
   Scheduling uses `AlarmManager` inexact repeating daily + boot re-schedule.
4. **sharing & server**: `share my reps` switch; dynamic subtitle: when on *"sharing is on · you've
   added 84 reps to the world count."*; when off *"off · your reps never leave this phone."*
   Divider; `connection` row: leading globe tile, title `connection`, secondary
   `live · connected · wattsup.crqch.dev` (or `connecting…` / `offline · will retry`), trailing
   chevron only (no status dot) → bottom drawer titled `global counter server` with a `BasicTextField`,
   helper text *"default: https://wattsup.crqch.dev (the hosted watts up counter)."* and cancel/save
   pills. Saving validates a full `http://` or `https://` URL with a non-empty host, otherwise
   shows `use a full http:// or https:// URL` in the danger colour; valid saves trim trailing
   slashes and restart the stream. Card footer privacy note: *"only a finished workout's rep count,
   a random install ID and finish time are sent. never camera frames or personal details."* (lite
   omits "camera frames or"). Both switches expose their row title as accessibility label
   (`daily nudge`, `share my reps`).
5. **cloud backup**: optional on-device Google authorization and Drive backup. Rows
   `back up to google drive` (*"save a JSON backup to your google drive."*, becomes *"saving to
   google drive…"* while busy) and `restore from google drive` (*"replace local history with the
   backup saved in your drive."*, becomes *"restoring from google drive…"*), with a footer note
   that it uses Google sign-in and only sees files watts up creates in Drive. Restore validates,
   asks for confirmation, then replaces local history and restores the start date; imported
   workouts are never queued. Uses the non-sensitive `drive.file` scope via Play services
   `AuthorizationClient`; no accounts or tokens are stored by the app, and local export/import
   remains the fallback. While busy the rows are disabled with a `working…` trailing hint; setup,
   fingerprints and limits are in [`docs/GOOGLE_DRIVE.md`](docs/GOOGLE_DRIVE.md).

Black lower field, in order:

6. **about** (dark themed even in light mode): section label in `WorkoutMuted`, then a rounded-28
   `WorkoutDock` card with a `WorkoutGlassBorder` hairline and `WorkoutText`/`WorkoutMuted` rows:
   `version` (`0.4.16 (27)` full, `0.4.16-lite (27)` lite, read from `BuildConfig.APP_VERSION_LABEL`),
   `open source` (`GPL-3.0 · view the code on GitHub`), `privacy` (`what leaves your phone, in plain
   words`, chevron → plain-language privacy bottom drawer), `licences` (`open-source software and
   fonts`, chevron → bottom drawer listing Plus Jakarta Sans OFL, JetBrains Mono OFL, AndroidX,
   OkHttp, Kotlin, kotlinx.serialization, and in the full edition ML Kit and CameraX).
7. **credits**: centered 21 sp `watts` wordmark and `free & open source · made to move.` above the
   navigation-bar inset.
8. **advanced** (animated collapsible accordion, absolute bottom): a dark card whose top row is
   `advanced` with subtitle `your data, exports and detector review` in full builds (or
   `your data, exports and local reset` when detector review is unavailable) and a rotating
   chevron; tapping animates the rows open/closed with expand/shrink height plus fade over about
   220-260 ms, and reveals the dark `your data` rows plus optional detector-review controls:
   - `export data` (*"save a JSON backup of your workouts and start date."*) opens Android's
     CreateDocument file picker with a suggested JSON filename; writes a readable `wattsup-backup`
     schema v1 file containing every workout and the effective tracking start date. Result dialogs
     read `backup saved with N workout(s). history starts YYYY-MM-DD.` (plus *"history was replaced
     and history starts ..."* on import/restore).
   - `import data` (*"restore a backup and replace local history."*) opens OpenDocument, reads at
     most 8 MB, validates the file strictly, then asks for confirmation because replacing local
     history cannot be undone. Confirming atomically replaces workouts, clears unsent queue rows,
     restores the backup's start date (normalised to the earliest workout if needed) and never
     queues imported workouts for the global counter.
   - `clear local history` (danger colour, disabled when there is nothing to clear; subtitle
     *"delete N saved workout(s), reset stats and start fresh today."* / *"reset your local shared
     count and start fresh today."* / *"no saved workouts on this phone."*) opens a dark bottom
     drawer titled `clear local history?` with the explanation *"this deletes every workout on
     this phone, resets your stats, returns your local shared-reps count to zero and starts your
     history fresh today. reps already counted globally stay counted."*, a glass `keep it` pill
     and a hold-to-confirm `clear` pill (1.5 second hold with rising vibrator pulses; haptics
     follow the Settings toggle). Completing the hold deletes workouts, clears unsent queue
     entries, resets the local shared-reps counter to 0 and sets the tracking start date to
     today; settings and opt-in choice stay intact.
   - Backup result/failure messages open in a bottom drawer with an `ok` action.
   - When `BuildConfig.DETECTOR_REVIEW` is enabled in the full edition, dark divider-separated rows
     inside the same accordion expose `review overlay` and `record telemetry` switches (volt/glass
     dark styling), `start review workout`, and `recorded sessions` (opens the dark sessions sheet
     with per-session export and clear all). Telemetry is local numeric data only; see
     [`docs/DETECTOR_REVIEW.md`](docs/DETECTOR_REVIEW.md).

`SegmentedControl` animates its ink pill with an interruptible spring and velocity-driven
horizontal blur applied in a `graphicsLayer` render effect (sampled on every animated frame),
crisp at rest. `WattsSwitch` is a 52 × 32 dp track with a 24 dp thumb, 4 dp inset on both sides
(travel 20 dp so on/off padding is identical), spring animation with subtle velocity blur and no
centre dot or indicator dot.

### 3.8 Dialogs & system UI

Custom `WattsBottomSheet`: dialog-hosted modal bottom drawer with 32 dp top corners, offset-linked
scrim, anchored drag, drag handle, navigation-bar padding and its own predictive back handler. Its
dialog uses an edge-to-edge non-floating window theme (`WattsSheetDialogTheme`, short-edge cutout
support) so the scrim extends under the status bar and tall drawer content anchors to the real
display bottom instead of overflowing past it. It
reports its live offset to the root host (`SheetBackdropHost`) so the app scales to 92% toward its
center, clips to 24 dp rounded corners over a near-black backdrop and keeps system bar icons light
in lockstep with drags, settling animations, scrim dismissal (immediate zoom back in) and
predictive back progress; removing a sheet programmatically glides the card back over 180 ms. The
finish-session drawer drives the same recede directly from its drag and predictive back preview.
Debug builds override the launcher label to `watts up debug` and swap to an inverted volt icon so
they are easy to tell apart from release installs. Every popup uses `WattsBottomSheet`: privacy, licences, counting guide,
server editor, daily nudge time picker, restore-streak reason, backup/import/restore
confirmations, backup/telemetry messages, workout deletion, clear-history confirmation,
achievement sessions, edit profile, heatmap day detail and the finish-session confirmation
(dark `WorkoutDock` surface where noted). The only other `Dialog` is the full-screen profile-photo
crop editor; achievement celebrations and the finish drawer are in-window overlays. The day detail drawer opens at the partially-expanded anchor and can be swiped up to
maximize to full screen, with status-bar top padding on the drag handle so the title clears the
clock and status icons; the delete and clear-history drawers use normal expanded sheets (clear
history's final button is a 1.5 second hold). `stop` never ends a session on tap; its drawer has
no `FINISH SESSION` text. Predictive back is enabled through
`android:enableOnBackInvokedCallback="true"` and a `PredictiveBackHandler` drives an interactive
preview: while gesturing back from History, Settings, detail or Summary, the destination screen is
rendered underneath and the top screen translates right, scales slightly and fades with gesture
progress. Releasing continues from the current offset to full completion and swaps the stack with
no second animation; cancelling eases back to zero. On Home the handler is disabled so the system
predictive home animation runs. `RollingNumber` keeps a bounded session memory of settled values scoped by
navigation entry (`LocalRollingNumberScope`). `MainViewModel` clears a screen's scope when it is
pushed or popped, so destination numbers are already settled during predictive-back preview and
after the swap, while fresh visits roll in again. Once the gesture commits, the preview layer is
hidden and the top layer uses zero transform until the stack swaps, preventing any flash of an
underlying Home screen when popping back to History.

Status bar and navigation bar are transparent. Status icons follow the active theme except on the
dark workout surface; Home and Settings keep light navigation-bar icons in both themes because
their lower field is black. System back dismisses the top-most drawer/dialog first.

---

## 4. Hands-free rep counting

All face processing happens on-device using **CameraX** (front camera, `Preview` + `ImageAnalysis`
bound through `ProcessCameraProvider` with `ResolutionSelector`) and **ML Kit Face Detection**
(bundled, fast performance mode, no landmarks/contours/classification). A one-time first-launch
benchmark (`CameraPerformanceProbe`) measures local detector throughput on generated bitmaps at
320x240 and 480x360 without needing camera permission, stores the result in private preferences,
and chooses 480x360 only when large-frame throughput is at least 12 fps. Only a single derived
number (relative face size) reaches the counter; no image frame ever leaves the analyzer or is
written to storage.

### 4.1 Signal

For each analysed frame with a face, ML Kit returns a bounding box in rotated image coordinates.
We compute a rotation-invariant face scale:

```
faceScale = sqrt(box.width * box.height / (imageWidth * imageHeight))
```

When the user lowers toward the floor, the face gets closer to the lens → `faceScale` increases.
The counter applies an exponential moving average (`alpha = 0.45` at a 50 ms reference frame
interval, time-normalized so 8-60 fps streams respond over similar wall-clock time) to reduce
jitter. The largest detected face is used when ML Kit returns more than one.

### 4.2 Calibration & baseline

- On start/resume/new set the tracker enters **Calibrating** and collects valid scales until at
  least 450 ms have elapsed since the first sample and at least 4 samples exist (about 9 samples
  at 20 fps; faster cameras collect more). The baseline `B` = median of the samples collected up
  to that point, so an early outlier cannot pull it. The user is expected to be in the top/plank
  position while it calibrates (`calibrating · hold your plank`). Face-loss frames pause the
  calibration without throwing away samples already collected.
- While in the **UP** phase, the baseline slowly follows the smoothed scale down (`B += 0.06 *
  (smoothed - B)`) and, when no down confirmation is pending and the smoothed ratio is still calm
  below `upRatio + 0.10`, gently follows it upward (`B += 0.02 * (smoothed - B)`). This handles
  users who start closer/farther from the phone or shift during a set without letting the baseline
  chase an active descent. Drift uses a delta capped at
  150 ms and is skipped on the first frame after a face-loss gap longer than 250 ms, so one low
  post-gap reading cannot collapse the baseline.
- A peak-relative return fallback (`smoothed` and raw both below 55 % of the deepest smoothed scale
  seen in DOWN) closes a rep when the top baseline drifted low, then re-anchors the baseline
  toward the return level.

### 4.3 State machine

Sensitivity presets (ratios relative to baseline):

| Preset | `downRatio` | `upRatio` | Confirm frames | Min confirm window | Cooldown |
| --- | --- | --- | --- | --- | --- |
| `relaxed` | 1.44 | 1.08 | 2 | 70 ms | 480 ms |
| `balanced` (default) | 1.54 | 1.12 | 2 | 80 ms | 560 ms |
| `strict` | 1.66 | 1.15 | 3 | 120 ms | 660 ms |

The DOWN transition requires `confirmFrames` valid frames for which **both** the smoothed value
and the current raw sample clear `downRatio`, spanning at least the min confirm window. This
still rejects one- and two-frame spikes at 20+ fps (two 50 ms frames span 50 ms, below 70 ms) while
counting a real two-frame descent at ~10 fps (two 95 ms frames). Pending confirmations survive
short face-loss gaps (up to 1 s) because ML Kit often loses the very close face at the bottom of a
push-up. The UP transition accepts one valid frame where both smoothed and raw are below `upRatio`,
or the peak-relative fallback triggers. A 480 ms minimum DOWN dwell is measured from descent onset
(first smoothed or raw ratio above `upRatio + 0.06`) so quick head dips cancel while slow or
low-FPS descents that clear the raised threshold late still count. This also rejects shallow
~1.36× face-box bumps from twisting the head toward the chest, which telemetry showed can last
about a second at ~11 fps.

```
UP:
  if smoothed > B * downRatio AND raw > B * downRatio for `confirmFrames` valid frames
     spanning >= confirmMinMs AND time since last rep >= cooldown:
      → DOWN (reset up counter, depth = 1, peak = smoothed)
  gently track B toward smoothed on normal frames (down always; up only at calm top)
  else: reset down counter

DOWN:
  peak = max(peak, smoothed)
  if (smoothed < B * upRatio AND raw < B * upRatio)
     OR (smoothed < peak * 0.55 AND raw < peak * 0.55):
      if time since descent onset < 480 ms: cancel → UP without counting
      else: emit 1 rep; lastRepAt = now; → UP (re-anchor B if only the peak rule matched)
  else: reset up counter
```

Depth for the UI meter is the normalised progress across the threshold band: in UP
`(smoothed/B − 1) / (downRatio − 1)`, in DOWN `(smoothed/B − upRatio) / (downRatio − upRatio)`,
clamped to 0..1. While DOWN the meter stays mostly filled until the rep returns to UP.

### 4.4 Robustness

- **No face for > 1.5 s:** drop confirmations; if in DOWN, return to UP without counting. Short
  face-loss gaps (≤ 1 s) preserve pending confirmation counters. Keep the baseline; when the face
  returns, continue tracking. Status shows `find a spot for your phone`.
- **Paused / rest / camera off:** no samples are consumed; analyzer skips frames immediately and
  closes each `ImageProxy`. Resume resets to Calibrating.
- **Performance:** CameraX delivers only the latest frame (`STRATEGY_KEEP_ONLY_LATEST`), and
  `FaceAnalyzer` guards ML Kit with a single in-flight task so at most one detection runs; frames
  arriving meanwhile are closed unread and every `ImageProxy` is closed exactly once. Frame
  callbacks for non-active states are closed without invoking ML Kit. A `@Keep` warm-up benchmark
  (`MlKitFaceBenchmark`) and warm-up frame prepare the detector before counting, the largest face
  box is selected, and analysis uses the probe-selected target resolution. Frame timestamps are
  captured at frame start. The analyzer and executor are shut down when the preview leaves
  composition.
- **Manual override:** the `+1` button adds a rep regardless of camera state and works while paused.
  It shares the same count animation and haptic.
- **Plausibility:** counts are processed per frame (max 1 rep per emission); the cooldown enforces
  a physical minimum rep time. No server-side validation depends on these; client values are
  sanity-clamped.
- **Front camera fallback:** if binding fails (no front camera, emulator, camera in use), catch the
  error, show `camera unavailable · counting manually`, keep the session fully usable in manual
  mode, never crash. Toggling the camera button retries binding.
- **Camera pipeline details:** `ProcessCameraProvider` binds `Preview` + `ImageAnalysis` to
  `PreviewView.surfaceProvider` with the front camera selector, YUV output, display rotation and a
  `ResolutionSelector` from the probe's chosen width/height. Analysis runs on a dedicated
  single-thread executor; the analyzer, executor, warm-up bitmap and ML Kit detector are closed
  when the preview leaves composition, and async bind completion guards against disposal. Runtime
  permission is requested once when the workout opens; after a permanent denial the `allow
  camera` nudge opens the app's system settings page instead.

### 4.5 Timer & rest model

- `elapsedMs` is **active** workout time. It advances in 200 ms ticks using `SystemClock.elapsedRealtime`
  deltas only while the session is active and not paused and not resting.
- Starting a workout enters `preparing` for 3 seconds. During that countdown active elapsed time
  does not advance and the tracker is disabled; `skipPrepare` or the countdown reaching zero starts
  the first set.
- Holding `finish set` for the full 1.5 seconds with `currentReps > 0` (and not paused or preparing)
  appends the set, resets `currentReps`, increments the set index, pauses active time and starts a
  30 s rest (`restRemainingMs`). Releasing early cancels without logging the set. `+30s` adds 30 s.
- When rest reaches 0 or `skip rest` is tapped, rest ends, rest time accumulates into `restMs`, the
  tracker resets to Calibrating and active time resumes.
- Ending the workout goes through the finish confirmation drawer (from the `stop` pill, system Back
  or the rest sheet's `finish workout`). Its `finish` action only fires after the 1.5 second hold;
  `keep going`
  closes the modal and preserves the session. Ending includes `currentReps` as the final set when
  > 0. If the total is 0 nothing is saved and the user returns Home.
- `startedAt` is recorded when the session opens (before the countdown); `completedAt` at save.
  `localDate` is derived from `completedAt` in the device time zone. `avgRepMs = elapsedMs / totalReps`.

---

## 5. Global counter & privacy

### 5.1 Opt-in contract

- Onboarding asks explicitly; nothing is preselected. The choice is stored locally
  (`globalOptIn`).
- **When opt-in is ON:** after a workout with ≥ 1 rep is saved, a contribution is queued locally
  and POSTed: `{ deviceId, workoutId, reps, completedAt }`.
  - `deviceId`: random UUID v4 generated once on install; not linked to an account, advertising ID,
    phone number, email or hardware identifier.
  - `workoutId`: random UUID v4 per workout, used for idempotent retries.
  - `reps`: integer total for the workout (client clamps to 1..2000).
  - `completedAt`: ISO-8601 finish time.
- **Never sent:** camera frames, face measurements, per-set breakdown, workout duration, history,
  streak, analytics, location, contacts, installed apps, advertising identifiers.
- **Offline queue:** pending contributions live in the local Room table `pending_contributions`
  and are retried on reconnect and periodically (every 30 s while pending). A successful POST (or a
  duplicate acknowledgement) deletes the queue row and adds the reps to the store's local
  `sharedReps` counter.
- **Turning opt-in OFF** immediately deletes all pending unsent contributions and sends nothing
  further. Reps already accepted by the server cannot be un-counted (stated plainly in the UI).
- **Reading** the global counter is public and works regardless of opt-in; the SSE stream carries
  only aggregate counts.
- **Clearing local history** deletes workouts and pending queue rows (unsent reps are never sent),
  resets the local `sharedReps` counter to 0 and restarts the tracking date today, moving the
  heatmap's first-day chick badge to today and refreshing the widget. Accepted contributions stay
  in the global total. Widgets read only the local Room database and make no extra network calls.
- **Backups** are local files chosen through Android's document picker: JSON schema v1 with
  `format`, `schemaVersion`, `exportedAt`, `trackingSince` and `workouts`. Export never uploads
  anything. Import strictly validates the file before replacing workouts, restores the backup's
  tracking start date and never queues imported workouts for the global counter. Imported history
  can earn local stats but produces no network requests.
- **Google Drive backup** is optional and only runs when the user taps back up or restore. Play
  services `AuthorizationClient` performs the Google account chooser and consent on-device for the
  `drive.file` scope; the app never stores accounts or tokens. `GoogleDriveApi` calls Drive v3 REST
  directly (search, resumable upload, download) to store a visible `wattsup-backup.json`, and
  `GoogleDriveClient` validates downloads with `BackupCodec`. Restoring asks for confirmation and
  replaces local history without queueing imported workouts. No watts up backend is involved.
- **Deleting a workout** removes any pending unsent queue row for it; accepted contributions stay.
- No accounts, no device fingerprinting beyond the random install ID, no IP storage in the
  database. The server hashes the install ID with a configurable pepper before storing (for abuse
  limits only). TLS is expected in production; local HTTP is allowed for development.

### 5.2 Server behaviour

- Lightweight Bun + TypeScript single service with SQLite (`bun:sqlite`), zero runtime dependencies.
  The hosted community instance runs at `https://wattsup.crqch.dev` and is the Android app's default
  server; self-hosting remains fully supported.
- Stores contributions in `contributions` keyed by unique `workout_id` (idempotency). Aggregate
  snapshot is cached in memory and recomputed at startup / on each accepted contribution.
- Server-side validation: UUID format for `deviceId` and `workoutId`; `reps` integer 1..2000;
  `completedAt` valid ISO timestamp, clamped to now if more than 5 minutes in the future or older
  than 7 days. Malformed JSON / wrong content type → `400`; too many requests per hashed install
  → `429` with `Retry-After`; body > 8 KB → `413`.
- Rate limits (in-memory, per hashed install ID): at most 60 accepted contributions per 5 minutes
  and at most 10,000 reps per hour. Good enough for a community counter; documented as tunable.
- Real-time: Server-Sent Events at `GET /api/v1/stream`. On connect the server sends a `snapshot`
  event; every accepted contribution broadcasts a new `snapshot` to all clients. Heartbeat comment
  `: ping` every 20 s keeps proxies open. CORS `*` on API routes by default (configurable with
  `CORS_ORIGIN`).
- Static live web dashboard at `/` (same brand tokens) shows the global total, today's reps,
  workouts today and live connection state, and explains the opt-in contract.
- Graceful shutdown, WAL mode, `DATA_DIR` for the SQLite file, `PORT` (default 8787) and optional
  `WATTSUP_PEPPER`.

### 5.3 API contract

Hosted instance: `https://wattsup.crqch.dev`. Base path `/api/v1`. All JSON responses use
`Content-Type: application/json; charset=utf-8`.

`Snapshot` object:

```json
{
  "total": 9727929,
  "today": 12480,
  "workoutsToday": 612,
  "updatedAt": 1766000000000
}
```

`updatedAt` is epoch milliseconds UTC. `today` is the UTC calendar day of the server; the web
dashboard and app label it as today's global total without claiming it matches the user's local day.

| Method | Path | Purpose |
| --- | --- | --- |
| `GET` | `/api/v1/health` | `{ "ok": true, "uptimeSeconds": 123 }` |
| `GET` | `/api/v1/global` | Current `Snapshot` (`Cache-Control: no-store`) |
| `GET` | `/api/v1/stream` | SSE stream of `snapshot` events (initial + on change) |
| `POST` | `/api/v1/contributions` | Idempotently add a workout's reps |
| `OPTIONS` | `/api/v1/*` | CORS preflight (`204`) |

`POST /api/v1/contributions` request:

```json
{
  "deviceId": "7c0d9f1e-5a3b-4d8e-9c4f-2a6b8d0e1f23",
  "workoutId": "b1f4e8a2-3c5d-4e6f-8a7b-9c0d1e2f3a4b",
  "reps": 28,
  "completedAt": "2026-12-18T16:17:00.000Z"
}
```

Responses:

- `201 Created`: `{ "accepted": true, "duplicate": false, "reps": 28, "snapshot": { ...Snapshot } }`
  for `POST /api/v1/contributions`. Duplicate acknowledgements do not broadcast on SSE.
- `200 OK`: idempotent duplicate (same `workoutId` already recorded):
  `{ "accepted": true, "duplicate": true, "reps": 28, "snapshot": { ...Snapshot } }`
- `400 Bad Request`: `{ "error": "invalid_request", "message": "reps must be an integer between 1 and 2000" }`
  (also `invalid_json` for unparseable bodies)
- `405 Method Not Allowed`: wrong method on a known route (includes `Allow`).
- `404 Not Found`: unknown API route (`{ "error": "not_found", ... }`).
- `413 Payload Too Large`: `{ "error": "payload_too_large", ... }`
- `415 Unsupported Media Type`: `Content-Type` must be `application/json`.
- `429 Too Many Requests`: `{ "error": "rate_limited", "message": "..." }` + `Retry-After` seconds.

SSE format:

```
event: snapshot
data: {"total":9727929,"today":12480,"workoutsToday":612,"updatedAt":1766000000000}

: ping
```

### 5.4 App-side global state

`GlobalRepository` exposes a `StateFlow<GlobalUiState>` with:

- `connection`: `CONNECTING | LIVE | OFFLINE`
- `snapshot: GlobalSnapshot?`
- `lastUpdatedAt: Long?` (local receipt time, persisted with the cached total/today/workouts)

The local `sharedReps` counter (sum of acknowledged contributions) and the cached snapshot live
in DataStore as part of [Settings], so they survive restarts and are shown in Settings even
before the stream reconnects. `GlobalUiState` itself stays a compact three-field state.

On app start and whenever the server URL changes: load the cached snapshot (if any) with status
`CONNECTING`, open the SSE stream with OkHttp `EventSource` in a loop (back-off 1 s → 2 s → 4 s → …
max 15 s, reset after a snapshot arrives), parse `snapshot` events, mark `LIVE`, persist changed
values. The dedicated SSE client uses a 45 s read timeout, larger than the server's 20 s comment
heartbeat, so a silent dead stream surfaces as a failure instead of hanging, while heartbeats keep
a healthy stream alive. On SSE failure/close, set `OFFLINE` (keeping the cached snapshot) and
schedule reconnect. A successful queued POST updates the snapshot immediately; out-of-order
snapshots with a lower total (or equal total and older `updatedAt`) never overwrite newer state.
Changing the server URL clears state and cache before connecting to the new host.

Queued contributions are drained under a `Mutex`: explicitly requested by the ViewModel right
after a workout is saved while opted in, when opt-in turns on, whenever a stream snapshot arrives
(including the initial `LIVE` snapshot after a reconnect), after a successful delivery while more
rows remain, and every 30 s while rows exist. For each row the drainer re-checks that opt-in is
still on, then POSTs the identical payload (same `workoutId`, `reps`, `completedAt`). On 2xx the
queue row is deleted, `sharedReps` increments and the cached snapshot updates. On network errors,
`401/403/404/408/429/5xx`, or malformed success bodies the row stays queued for a later retry. On
`400/413/415/422` the permanently rejected row is dropped to avoid poison-pill retries. Turning
opt-in off waits for any in-flight request to finish and then clears every remaining queue row;
`onOptInChanged` covers both toggling paths and the settings collector repeats the guarantee.

---

## 6. Technical architecture

### 6.1 Repository layout

```
.
├── PLAN.md                     this document
├── README.md                   setup, build, run, architecture summary
├── LICENSE                     GPL-3.0 (GNU General Public License v3.0)
├── assets/icon.svg             master brand mark (used to derive launcher icon)
├── docs/
│   ├── PRIVACY.md              plain-language privacy policy
│   ├── API.md                  server API reference
│   ├── licenses/               SIL OFL texts for Plus Jakarta Sans and JetBrains Mono
│   └── screenshots/            18 Compose renders + 3 widget captures + server dashboard capture
├── app/                        Android application module (Kotlin, Jetpack Compose)
├── server/                     Bun + TypeScript realtime counter server + web dashboard
└── output/                     built APKs (gitignored)
```

### 6.2 Android stack

- Kotlin 2.0.21, Coroutines/Flow, kotlinx.serialization JSON.
- Jetpack Compose (BOM 2024.12.01), Material 3 as a primitives layer only (custom components and
  theme), Compose Animation, Material Icons Extended (icons only), Activity Compose, Lifecycle
  runtime/viewmodel compose.
- Single Activity (`MainActivity`), edge-to-edge, portrait. Predictive back is enabled with
  `android:enableOnBackInvokedCallback="true"` on `<application>`.
- Manual DI via `WattsApplication.container` (`AppContainer`): Room database, DAOs, repositories,
  OkHttp clients, `GlobalRepository`, `ReminderScheduler`, `RepTracker` factory, plus the one-shot
  `CameraPerformanceProbe.ensureMeasured` startup benchmark.
- Unidirectional data flow: `MainViewModel` exposes immutable UI states via `StateFlow`; screens are
  stateless composables receiving state + lambdas. The ViewModel coordinates repositories, workout
  session state, timers and navigation stack, and survives configuration changes.
- Editions: one product flavor dimension (`edition`) with two flavors sharing the same
  `applicationId` (`com.wattsup.app`) and signing key so switching between them is an in-place
  update that preserves local data.
  - `full`: unified universal APK containing every ABI (`arm64-v8a`, `armeabi-v7a`, `x86`,
    `x86_64`), CameraX and bundled ML Kit face detection. Camera: `ProcessCameraProvider` binding
    `Preview` + `ImageAnalysis` to a `PreviewView` in an `AndroidView`; ML Kit bundled fast face
    detector warmed up before use; a single-thread analyzer executor shut down on dispose; target
    resolution from the first-launch `CameraPerformanceProbe`. `-PwattsupAbi=<abi>` optionally
    filters packaged native libraries for smaller review builds. Camera errors, including native
    `UnsatisfiedLinkError`/`Throwable` failures, never crash and fall back to manual +1.
  - `lite`: manual `+1` counting only; no CameraX, no ML Kit, no `CAMERA` permission (manifest
    overlay in `src/full/AndroidManifest.xml`), version suffix `-lite`, universal tiny APK. Shared
    UI reads `BuildConfig.CAMERA_COUNTING` to swap onboarding copy/art, settings rows, privacy and
    licence text, workout copy and camera controls. `src/full/java` and `src/lite/java` each
    provide a `WorkoutRoute` with the same signature; `CameraPreview.kt` lives only in `full`.
- Install diagnostics: `ArchitectureGate` wraps `WattsApp` at startup and runs
  `ApkArchitecture.inspect(sourceDir, Build.SUPPORTED_ABIS)` on a background dispatcher. It reads
  `lib/<abi>/` entries from the installed APK zip and compares them with the device ABIs; an APK
  with no native libraries or an unreadable archive fails open. Mismatches show
  `WrongArchitectureScreen` (lists both ABI sets and links to the releases page). Android Package
  Manager normally blocks mismatched installs before launch, so this is a defensive fallback for
  future splits or single-ABI sideloads. The unified full APK always passes.
- Persistence:
  - **Room** `wattsup.db`: `workouts` (id TEXT PK, startedAt, completedAt, localDate, reps, setsCsv,
    durationMs, restMs) and `pending_contributions` (workoutId TEXT PK, reps, completedAt).
  - **DataStore Preferences** `watts_settings`: onboarded, themeMode, sensitivity, weekStart,
    remindersEnabled, reminderMinutes, globalOptIn, hapticsEnabled, deviceId, serverUrl,
    contributedReps, trackingSince, cached global snapshot fields. The camera probe stores
    `samples_per_second`, `analysis_width`, `analysis_height`, `measured_at` and `benchmark_done`
    in the separate `wattsup_camera_profile` SharedPreferences file. When `trackingSince` is absent on an upgrade, the
    ViewModel initializes it from the earliest saved workout (or today when there are none).
- Network: OkHttp 4.12 (`EventSource` SSE + JSON POST), kotlinx.serialization. Default server URL is
  the hosted `https://wattsup.crqch.dev`, overridable at build time via `-PwattsupServerUrl=...` /
  `WATTSUP_SERVER_URL` or at runtime in Settings. Cleartext traffic remains enabled so a local
  development server (for example `http://10.0.2.2:8787`) works; production builds point at HTTPS.
- Backups: SAF CreateDocument/OpenDocument streams JSON through `ContentResolver` with an 8 MB
  import cap; `BackupCodec` performs strict schema validation with friendly messages.
- Google Drive backup: Play services Auth (`play-services-auth` 21.4.0) supplies short-lived
  on-device OAuth tokens for the `drive.file` scope; `GoogleDriveApi` calls Drive v3 REST through
  OkHttp (`files.list`, resumable `files.create`/`files.update`, `files.get?alt=media`). Android
  OAuth client IDs are recorded per build type in `BuildConfig.GOOGLE_DRIVE_CLIENT_ID`; no API key
  or client secret is embedded and no refresh tokens are stored on the device.
- Home-screen widget: `PushupHeatmapWidgetProvider` (`AppWidgetProvider`) queries Room on a
  background coroutine via `goAsync`, renders square-cell bitmaps with `PushupHeatmapRenderer` for
  compact/wide/stacked layouts (recent-week windows via `WidgetHeatmap.kt`), resolves launcher
  bounds per orientation and on Android 12+ maps exact `SizeF` options to matching `RemoteViews`.
  `MainViewModel` calls `requestRefresh` after workout save, delete, clear, import and Drive
  restore. The launcher preview drawable is a PNG rendered by the same widget renderer
  (`res/drawable-nodpi/widget_pushup_heatmap_preview.png`). The widget uses no additional
  permissions.
- Reminders: `AlarmManager.setInexactRepeating` daily + `ReminderReceiver` + `BootReceiver`;
  notification channel `daily_nudge`; runtime `POST_NOTIFICATIONS` on API 33+.
- Sharing: Android Sharesheet via `Intent.ACTION_SEND` plain text (no image generation required).
- Licensing: the app and project source are GPL-3.0 (see `LICENSE`); the About row, licences
  dialog and repository docs reflect GPL-3.0, while bundled third-party libraries and fonts keep
  their own licenses.
- Fonts: Plus Jakarta Sans (400-800) + JetBrains Mono static TTFs in `res/font` under SIL OFL 1.1;
  licence texts bundled in `docs/licenses/` and the in-app licences dialog.

### 6.3 Package map (`app/src/main/java/com/wattsup/app`)

```
WattsApplication.kt        Application + AppContainer creation + notification channel
AppContainer.kt            manual dependency graph
MainActivity.kt            edge-to-edge host, sets content inside ArchitectureGate
MainViewModel.kt           navigation stack, settings, dashboard, workout session, tracker,
                           collection, Google Drive consent/backup/restore state
data/
  db/                      Entities.kt, Daos.kt, WattsDatabase.kt (Room)
  WorkoutRepository.kt     Room-backed workouts + pending contribution queue
  SettingsRepository.kt    DataStore Settings flow, install ID, cache, mutators (incl. haptics)
  CameraPerformanceProbe.kt first-launch ML Kit throughput benchmark + preferred resolution
  GlobalRepository.kt      SSE loop, snapshot state/cache, contribution drain, backoff
  ReminderScheduler.kt     AlarmManager scheduler, notification channel, Reminder/Boot receivers
  GlobalApi.kt             OkHttp contribution POST, PostResult, GlobalJson snapshot parsing
  GoogleDriveAuth.kt       GoogleDriveAuth interface + Play services AuthorizationClient wrapper
  GoogleDriveApi.kt        Drive v3 REST client: find, resumable upload, download, friendly errors
  GoogleDriveClient.kt     GoogleDriveGateway contract + BackupCodec validation and restore wiring
domain/
  Models.kt                Workout, Settings, DashboardData, DayMark, GlobalUiState, CalendarDay,
                           CalendarWeek, MonthCalendar, WeekStart, ActiveWorkout, enums
  DashboardCalculator.kt   pure stats/streak/week/personal-best/7-day-chart/month-calendar logic
  BackupCodec.kt           backup schema v1 encode/decode, strict validation, friendly error messages
  RepCounter.kt            pure face-scale state machine (calibration, sensitivity, robustness)
  ApkArchitecture.kt       reads APK lib/<abi> entries and checks compatibility with device ABIs
  Heatmap.kt               HeatmapCalculator (fixed window or scrollable-history expansion),
                           PushupHeatmap/Week/Day, HeatmapBadge milestone model (with label) and
                           per-day workout/badge filters
widget/
  PushupHeatmapWidgetProvider.kt  AppWidget provider, Room query, RemoteViews/SizeF map, refresh
  PushupHeatmapRenderer.kt        canvas bitmap renderer for wide/stacked/compact square-cell layouts
  WidgetGeometry.kt               pure widget size, mode and grid-fitting math
  WidgetHeatmap.kt                recent-week windowing and visible totals/badge filtering
ui/
  WattsApp.kt              theme application + AnimatedContent navigation + PredictiveBackHandler
                           preview layer
  ArchitectureGate.kt      startup ABI check + WrongArchitectureScreen fallback
  theme/                   Color.kt tokens, Type.kt fonts/styles, Theme.kt (WattsTheme.colors)
  components/
    Artwork.kt             FaceDistanceArt (light/dark PNGs), ManualCountArt, GlobeLockArt,
                           GlobeGlyph, RadialGlow (dithered native gradient), FakeCameraPreview
res/drawable-nodpi/        counting_guide_light.png, counting_guide_dark.png (transparent guide art),
                           widget_pushup_heatmap_preview.png (real renderer capture)
    Components.kt          Wordmark, PillButton, GhostTextButton, CircleIconButton,
                           SegmentedControl (spring + velocity blur), WattsSwitch (spring + blur,
                           no thumb dot, equal 4 dp inset), WattsCard, SettingRow,
                           WattsBottomSheet (all bottom drawers), StatCell, MicroLabel
    PushupHeatmap.kt       shared tappable scrollable progress grid centered on the current week,
                           lower-case wide-font month labels aligned to column cells, clamped
                           emoji badges and per-day accessibility nodes
    HeatmapDayDialog.kt    day detail bottom drawer (logs, sets, duration, achievements, empty state)
    RollingNumber.kt       whole-number 3D drum counter that rolls only changing characters,
                           with static prefix/suffix layer and velocity blur/tilt
  screens/                 OnboardingScreen, HomeScreen, WorkoutScreen (RestSheet),
                           SummaryScreen, HistoryScreen, HistoryDetailScreen, WorkoutDetailParts,
                           SettingsScreen (inverse panel + black credits reveal, haptics toggle,
                           Google Drive, guide/privacy/licences/server/clear/time drawers)
full/java/...              CameraPreview.kt (CameraX + ML Kit), WorkoutRoute.kt (camera permission
                           host)
lite/java/...              WorkoutRoute.kt (manual-only host, no camera permission)
util/Formatters.kt         number/date/duration/clock/share formatting helpers
util/AppHaptics.kt         platform Vibrator/VibratorManager rep ticks, control ticks, hold pulses,
                           and the rising multi-pulse preview when haptics are enabled
```

### 6.4 Stats & streak rules (`DashboardCalculator`)

- All grouping uses `localDate` stored on each workout (`yyyy-MM-dd`) in the device's local zone.
- `todayReps`: sum of reps where `localDate == today`.
- `weekReps`: sum in the current week containing `today` (week starts Sunday or Monday per the
  explicit `settings.weekStart`, which defaults from `WeekFields.of(locale).firstDayOfWeek`; Sunday
  in `en-US`, Monday in `en-GB`); `monthReps`: current calendar month; `allTimeReps`: every workout.
- `weekDays`: seven `DayMark(dayOfWeek, letter, reps, isToday, isFuture)` entries in week order.
  A day is `done` when `reps > 0`; label letters come from the locale's short weekday names, first
  character uppercased.
- `streak`: if today has reps, count consecutive days backwards from today; otherwise if yesterday
  has reps, count backwards from yesterday; else 0. One workout of ≥ 1 rep keeps a day alive.
- `last7Days`: 7 `DayBar(localDate, letter, reps, isToday)` ending today, used for the History bar
  card.
- `personalBest(workout, all): Boolean`: true when workout total reps is strictly greater than the
  max total of all previous workouts (started earlier) or workout is the first. Reused in Summary
  and detail.
- `HeatmapCalculator.compute`: builds a rolling grid anchored on the current week (default 15
  columns = 105 days), honoring the selected week start and tracking start date. With
  `scrollableHistory = true` (Home, History, WattsApp) it extends backwards to cover the earliest
  tracked day or workout (capped at 520 weeks) and appends 7 trailing future columns
  (`FUTURE_TRAILING_WEEKS`) so a 15-column viewport centered by scrolling to the end puts the
  current week in the middle. Widgets keep the fixed 15-week window and show a recent subset via
  `WidgetHeatmap.recentWeeks`. Intensity maps to levels 0..4 relative to the largest day in the
  tracked range (empty 0, then the 25/50/75/100% quartiles of `maxDayReps`, so the best day is
  always full volt). It returns total reps, active days, best day, current streak, first
  day and a badge list; the first day emits the rotated `🐣` badge with `label = "day one"`. Days
  before tracking or after today stay empty, while future days remain faint placeholders.
  `workoutsForDay` and `badgesForDay` filter logs/achievements for the day drawer.
- `computeMonthCalendar`: returns a month grid for the requested month clamped to the tracking
  window (`trackingSince` to today). Each cell is `null` for leading/trailing grid padding or a
  `CalendarDay(date, dayOfMonth, reps, isToday, isActive, isFuture, isStartDate, isBeforeTracking)`.
  Days before the tracking date stay faint and inactive; active days require `reps > 0`; month
  totals (`totalReps`, `activeDays`, `bestStreak`) include only active days in the displayed month.
  `weekdayLetters` follow `settings.weekStart`. Requesting a month before the tracking month clamps
  to that month; a future request clamps to the current month; `canGoOlder`/`canGoNewer` describe
  the available navigation.
- `globalOptIn` affects only networking/queue; local stats are identical either way.

### 6.5 Workout session state machine

`MainViewModel` holds `ActiveWorkout?`:

```
idle ──startWorkout()──▶ preparing(remaining=3_000, set=1, current=0, sets=[], elapsed=0)
preparing ──tick()/skipPrepare()/remaining==0──▶ active(set=1, tracker reset → calibrating)
active ──repCounted()/addManualRep()──▶ active(current+1, total+1, repPulse+1)
active ──pause()──▶ paused(pauseStartedAt)      ──resume()──▶ active (tracker reset → calibrating)
active ──hold finish set 1.5s [current>0, not paused]──▶ resting(setDone, restRemaining=30_000, current=0, set+1)
resting ──tick()/skipRest()/restRemaining==0──▶ active(set new, tracker reset)
active|resting ──requestFinish() [stop, system Back, rest finish]──▶ finish confirmation drawer
drawer ──keep going──▶ previous active|resting state (session preserved)
drawer ──hold finish 1.5s──▶ if total>0: save Workout → Summary : pop Home
```

All mutating entry points are synchronized because camera analyzer callbacks arrive off the main
thread; timer ticks and UI actions run on the main dispatcher.

### 6.6 Server layout (`server/`)

```
package.json, tsconfig.json, Dockerfile, .dockerignore
src/
  index.ts        entry, env config, Bun.serve, static/API routing, graceful shutdown
  app.ts          createApp(deps) wiring routes + SSE hub (testable with ephemeral port + memory/temp DB)
  db.ts           SQLite schema, insert-or-get, aggregate snapshot queries
  validation.ts   UUID, reps, timestamp parsing + clamping, error helpers
  rateLimit.ts    sliding-window limits per hashed install ID
  sse.ts          client registry, broadcast, heartbeat
  public/index.html  live web dashboard (inline CSS/JS, brand tokens, EventSource)
test/
  api.test.ts     bun:test end-to-end API/SSE/idempotency/rate-limit/validation tests
```

Env: `PORT` (8787), `HOST` (0.0.0.0), `DATA_DIR` (./data), `DB_PATH` (optional override),
`WATTSUP_PEPPER` (default `wattsup-local-pepper`), `CORS_ORIGIN` (default `*`),
`RATE_LIMIT_MAX` (60/5min), `DAILY_REPS_LIMIT` (10000/hour). `Dockerfile` uses `oven/bun:1` with
`/data` volume. Server tests cover happy path, validation (all fields), body size, idempotency,
rate limits, snapshot arithmetic incl. today boundary, SSE initial + broadcast + heartbeat config,
CORS/OPTIONS, health and static dashboard.

---

## 7. Quality plan

### 7.1 Automated tests

The complete full-edition Android JVM suite is **156 tests**: 112 unit/component/renderer tests,
18 Compose screenshot renders, 19 Robolectric screen-flow tests, 1 dedicated Back-navigation test
and 6 end-to-end integration tests. The lite edition adds 3 manual-only edition tests (159 total
via `testLiteDebugUnitTest`). Server tests add another 16.

- **JVM unit, component and renderer tests (112, JUnit 4 + Robolectric):**
  - `RepCounterTest` (17 tests): median calibration ignoring outliers, shortened
    sample+time calibration gate (450 ms / 4 samples), five clean reps with max one count per
    sample, holding down/up without extras, one- and two-frame spike rejection, 60 fps spike
    rejection and rep counting, 8 fps counting, rate-adaptive calibration and confirmation,
    relaxed vs balanced vs strict thresholds, cooldown bounce suppression, baseline drift when
    starting closer to the floor, face loss mid-DOWN cancelling without a count and clean
    reacquire with 1.5 s grace, absence during calibration, disabled/reset behaviour,
    NaN/negative/zero samples, progress and depth values.
  - `CameraPerformanceProbeTest` (8 tests): profile selection thresholds, invalid/negative
    throughput sanitising, small/large preference persistence, corrupt preference fallback,
    benchmark failure fallback, one-shot done marker, profile-independent preference reading and
    Robolectric skip.
  - `WorkoutPolishTest` (4 tests): plain-text active-workout status without `LIVE` or dots,
    rolling stats/rest content descriptions, hold-to-confirm completion and early release, and
    haptics-disabled workout behavior.
  - `AppHapticsTest` (2 tests): every feedback call, including the varied preview pattern used when
    haptics are switched on, is safe with haptics disabled and with the Robolectric vibrator
    service, including clamped pulse intensities.
  - `DashboardCalculatorTest` (15 tests): today/week/month/all-time with Sunday-first and
    Monday-first locales, explicit Sunday/Monday week-start overrides, week strips, 7-day bars,
    history groups and labels, calendar month and year rollovers, streak anchoring (today,
    yesterday, gap, zero, zero-rep workouts, boundary runs), active days, empty dataset, personal
    bests, large counts, and month calendar windowing (clamping to tracking/today, pre-start blanks,
    start-date marker, month totals/active days/best streak, Monday-first grid, future clamping).
  - `FormattersTest` (7 tests): grouped/compact counts, durations, timers, countdown rounding,
    avg-rep and short durations, 12/24h clocks, weekday letters, history labels, relative
    updates, singular-aware share text.
  - `BackupCodecTest` (7 tests): chronological round trip, empty-history round trip, tracking start
    normalisation to the earliest workout, UUID lowercase normalisation and future fields ignored,
    malformed/foreign/too-large/version rejection, strict per-field validation before replacing
    data, and optional metadata tolerance.
  - `GlobalApiTest` (8 tests, MockWebServer): exact four-field payload, UTC ISO `completedAt`,
    accepted/duplicate parsing, permanent vs retryable status classification, malformed success
    bodies, network/unused-port failures, invalid base URLs, snapshot parser edge cases.
  - `GoogleDriveApiTest` (9 tests, MockWebServer): Drive search query and scope headers, resumable
    create and update uploads, download and `BackupCodec` validation, missing/invalid backup
    messages, 401 reconnection, quota/429/missing-session errors, oversized download rejection,
    network errors and metadata tolerance.
  - `ApkArchitectureTest` (5 tests): unified APK is compatible with Arm and x86 devices, single-ABI
    APKs reject devices with other architectures, APKs without native libraries pass everywhere,
    unreadable/non-zip sources fail open and an empty device ABI list fails open.
  - `HeatmapCalculatorTest` (9 tests): fixed rep thresholds, Sunday and Monday week grids, today and
    future marks, tracking-window clipping, streak anchoring, best day/total reps, day-one badge
    emission with `label = "day one"` and rotation, future tracking clamp, per-day workout sorting
    and badge filtering, plus scrollable history extending past the 15-column window with seven
    trailing future columns only when requested while fixed widget/window mode stays at 15.
  - `HeatmapGridTest` (3 tests): slot hit-testing for taps including edges/gaps, invalid input
    handling, future handling and per-day date descriptions, plus lowercase short month labels
    at month boundaries.
  - `RollingNumberTest` (6 tests): final formatted accessibility semantics/custom description,
    mid-flight retarget settling, changing-character diff isolation (seconds digit, carry,
    prefixes/suffixes and length changes), velocity blur caps, perspective/fade helper math and
    depth/tilt direction helpers.
  - `WidgetGeometryTest` (8 tests): orientation-aware option bounds, compact/wide/stacked mode
    breakpoints including realistic 366x199 dp 4x2 widgets, 48 dp minimum height sanitising,
    square-cell grid fitting, responsive week-count selection including near-tie fallback,
    recent-week totals recomputation and badge filtering.
  - `WidgetRendererTest` (4 tests): renders the minimal wordmark + big count + heatmap-grid widget
    bitmap at 4x2, 4x3, 2x2 and 3x3 sizes, checks opaque card pixels and transparent rounded
    corners, and writes review captures to `app/build/outputs/roborazzi/` (`widget-wide-4x2.png`,
    `widget-stacked-4x3.png`, `widget-compact-2x2.png`, `widget-square-3x3.png`). The wide capture
    is also bundled as `res/drawable-nodpi/widget_pushup_heatmap_preview.png` for the launcher
    widget picker.
- **Robolectric + Roborazzi screenshot tests (`ScreenshotTest`, 18 screenshots):** real Compose
  rendering through Robolectric 4.18.1 native graphics at 412 dp widths xhdpi, SDK 35, with fixed
  sample data (UTC, `en-US`): Onboarding welcome / counting with the redesigned guide artwork /
  opt-in selected; Home light, dark live and light offline with the inverse panel, unboxed global
  count and heatmap with chick badge; workout get-ready countdown, counting, rest and
  manual/no-camera with soft camera-preview glow and plain-text status; Summary with personal
  best; History populated, empty, heatmap with chick badge and detail without top header; Settings
  light and dark with haptics toggle and the black credits reveal; and the counting guide
  illustration in dark theme. PNGs are recorded into `app/build/outputs/roborazzi/` and copied to
  `docs/screenshots/`; `20-widget-heatmap.png`, `21-widget-compact.png` and
  `22-widget-stacked.png` are direct widget renderer captures and the server dashboard is
  captured separately in headless Chromium (`16-server-dashboard.png`). Home screenshots use the
  scrollable progress model so the current week is centered with the chick badge visible.
- **Robolectric UI flow tests (`FlowTest`, 19 tests):** onboarding gating and both opt-in
  outcomes; Home live values, unboxed global count, `your progress` card, heatmap and primary
  callbacks; workout zero-rep/disabled, paused, counting and rest-sheet control wiring with
  plain-text status; prepare countdown and skip; quick tap vs short hold for finishing a set and
  finish drawer keep-going/hold-to-finish; Summary share/done and absent `WORKOUT COMPLETE` /
  `SET LOGGED` labels; empty/populated History and progress view with first-day emoji and no
  `last 15 weeks` label; tapping a heatmap day opens the bottom drawer with logs and the day-one
  achievement badge; History detail delete cancel/confirm in the delete bottom drawer without the
  removed top header;
  Settings segments, week-start selection, labeled switches including `haptic feedback`, backup
  result dialog, drawer-based counting guide, dark About card, animated `advanced` accordion
  expanding export/import/clear rows, hold-to-confirm clear-history drawer, privacy dialogs,
  server URL validation and empty-history disabled clear row; and the `WrongArchitectureScreen` mismatch explanation plus releases link.
  `WorkoutBackTest` drives AndroidX back dispatch while a workout is active: system Back opens the
  finish drawer without finishing, quick taps do nothing and only the full hold ends the session.
  `SheetBackdropTest` (5 tests) verifies that the root backdrop host scales the app card
  proportionally with live progress, that dragging the sheet down and back up zooms the card in
  and out live, that scrim dismissal zooms back in during the collapse animation, that content
  dismiss buttons slide the sheet down before invoking the parent dismiss callback, and that
  predictive back started/progressed/cancelled/committed drives the sheet and card together.
  `WorkoutBackdropTest` verifies the finish-session drawer keeps the workout zoomed out while
  recording samples trigger recompositions, and restores full size when the drawer closes.
  `ProfileAchievementsTest` also checks that Progress tab content stretches to the viewport bottom
  and a horizontal drag started on the empty bottom area switches tabs.
  `GoogleDriveAuthFlowTest` (3 tests) covers consent resolution, cancellation and authorization
  failure.
- **Lite edition tests (`LiteEditionTest`, 3 tests in `src/testLite`):** manual-only onboarding copy
  and footer, settings with `manual counting` copy and no sensitivity/camera guide plus the
  `0.4.16-lite (27)` version row, and `WorkoutRoute` reporting camera inactive with no camera controls
  while manual `+1` still fires.
- **End-to-end wiring tests (6 tests):** `AppIntegrationTest` drives the real `WattsApp` +
  `MainViewModel` + `AppContainer` (DataStore, Room, repositories) through onboarding -> keep it
  local -> get-ready countdown skip -> manual workout -> hold-to-finish set -> rest -> finish
  drawer hold -> Summary -> Home stats -> History -> Settings opt-in toggle; then exports a real backup
  file, imports a backup with an older tracking date, clears history (resetting the start date and
  shared reps) and re-imports, asserting persistence and zero queued rows while opted out.
  `GlobalSyncIntegrationTest` drives the real opt-in pipeline against MockWebServer: an initial 503
  keeps the queue row, the retry posts a byte-identical idempotent payload, success clears the
  queue, increments `sharedReps` and caches the snapshot; turning opt-in off removes an undelivered
  row and sends nothing afterwards; workouts saved while off create no queue row.
  `GoogleDriveIntegrationTest` drives Settings -> cloud backup backup and restore through the real
  ViewModel and repository with a fake gateway, including JSON validation, confirmation
  cancel/confirm, tracking-date restore and no queued imports.
- **Server tests (`bun test`, 16 tests):** end-to-end over HTTP/SSE with temporary SQLite files:
  health/static routes, dashboard/fonts, CORS/OPTIONS/method/404 handling, contribution happy
  path and duplicate idempotency, UUID case normalisation and salted-hash storage, old-vs-today
  attribution, timestamp clamping, UTC rollover, validation matrix (400/413/415 + all field
  rules), count and rep rate limits, SSE initial/broadcast/multi-client/heartbeat, and SQLite
  persistence across reopen. `bun run typecheck` is clean.
- **Live smoke check:** the Bun server was started against a seeded throwaway database and
  exercised with curl (`/api/v1/health`, `/api/v1/global`, `/`) plus a headless Chromium capture
  of the dashboard (`EventSource` reached `live stream` and rendered the formatted total).
- **Lint & build:** `./gradlew :app:lintFullDebug :app:lintLiteDebug` (0 errors),
  `:app:testFullDebugUnitTest`, `:app:testLiteDebugUnitTest`, `:app:assembleFullDebug`,
  `:app:assembleLiteDebug`, `:app:assembleFullRelease`, `:app:assembleLiteRelease` (signed locally
  with an untracked keystore; release R8 + resource shrinking). `bun test` and `bun run typecheck`
  in `server/`.

### 7.2 Manual verification checklist (device)

- Onboarding on fresh install: wider Plus Jakarta Sans text has no clipping; selecting "keep it
  local" results in zero network POSTs (server logs quiet); selecting "join" queues and delivers a
  contribution after a workout.
- Camera permission granted/denied/permanently denied paths; first-launch benchmark completes
  once and stores a profile; front camera preview shows face clearly; 5 slow push-ups count 5;
  quick jitter adds none; pause, resume, camera toggle, +1 manual.
- Predictive back gesture on Android 13+ works across Onboarding, Home/History/Settings stacks
  and dismisses open drawers/dialogs first. While dragging back from History or Settings, the
  Home screen is visible underneath as the top screen slides right; releasing lands on Home and
  cancelling snaps back.
- Get-ready countdown (3-2-1, auto-start and `start now` skip); 1.5 second hold-to-finish set
  (quick tap ignored, early release drains the fluid bloom and cancels, full hold logs); rising
  hold vibrations on the finish-set and finish-session buttons; `stop` and rest finish open a
  dark bottom drawer with no `FINISH SESSION` text; `keep going` preserves the session; quick
  finish tap ignored and the full hold saves.
- Multi-set flow: hold finish set -> rest sheet -> smooth rest progress bar moves continuously
  between timer ticks -> auto next set; +30 s; skip rest; finish during rest via drawer hold.
  Timer and rest countdown numbers keep unchanged digits still and roll only the changing digit
  (for example seconds units), with blur/tilt limited to the rolling slice and exact spacing
  preserved between static and moving digits. Hold buttons sweep their label vertically between
  `finish set` and `keep holding`.
- Kill app mid-workout (no partial workout saved); portrait lock confirmed; background/foreground
  pauses the camera pipeline and resumes into fresh calibration.
- Global counter updates live in two clients simultaneously; server stop -> cached value remains
  on the black lower field without status or last-seen text; server start -> auto reconnect +
  queue drain. Light theme shows a clear gap between the paper panel and `global push-ups`.
- Theme crossfade, segmented controls and switches show visible velocity blur during movement and
  stay crisp at rest, switch thumb has equal 4 dp inset on both sides, whole-number counts roll
  with 3D drum depth; week-start Sunday/Monday updates both progress views.
- Home inverse bottom-radius panel, unboxed global count, fixed start/history bar; Settings
  inverse black lower field contains the dark About card, credits, and the collapsible `advanced`
  card at the very bottom with export/import/clear history; `MAKE IT YOURS` is gone and no
  indicator or switch-thumb dots remain.
- Turning on `haptic feedback` in Settings plays a short happy rising/varied vibration pattern;
  off silences all workout haptics. Requesting haptics mid-workout works after enabling.
- Heatmap (`your progress`): starts with the latest 15 columns using the chosen Sunday/Monday
  week start with the current week centered and 7 empty future columns to its right, extends and
  scrolls horizontally when older history exists, opens centered on today with no `last 15 weeks`
  text; lowercase wide-font month labels align to the left edge of the column where each month
  begins; active intensity levels, today ring, rotated chick emoji on tracking day one clamped
  inside the grid (visible even when tracking starts today at an edge), pre-tracking emptiness,
  active days/reps/best day stats. Tapping past/today/before-tracking days opens the day bottom
  drawer with logs, sets, duration, start time and achievement badge plus `done`; it opens partially
  and can be swiped up to maximize, and future days ignore taps. History header shows no
  `EVERY SET COUNTS` label.
- Counting guide opens as a bottom drawer with the illustration, tips, privacy note and `got it`.
- Widget: place the progress widget at 2x2, 4x2, 4x3 and 3x3, verify only the watts wordmark, big
  rep count and square-cell progress grid appear (no TODAY, streak, active days, captions or
  dots); a 4x2 wide widget shows the wordmark/number beside the grid rather than one column,
  vertical resize can shrink it toward one row, tap opens the app, and refresh works after
  workout save/delete/import/clear.
- Summary has no `WORKOUT COMPLETE` or `SET LOGGED` labels (personal best remains when earned);
  Active workout has no `LIVE` or indicator dots, plain-text status and camera-off nudge; History
  detail has no top `WORKOUT` label or top delete circle, bottom `delete workout` opens the
  delete confirmation bottom drawer and still works.
- Backup export/import via `advanced` (animated expand/collapse): JSON content, import
  confirmation, invalid-file rejection, tracking date restore. Clear history opens a drawer whose
  `clear` button requires a 1.5 second hold (quick tap does nothing) and resets history and shared
  reps.
- Google Drive backup on a Play-services device after registering the Android OAuth client: first
  consent sheet, backup creating visible `wattsup-backup.json`, second backup updating in place,
  restore confirmation/cancel, tracking-date restore, no queued imports, revoked access message,
  and fallback behavior when Play services is unavailable.
- Reminders (toggle, permission request, time picker, notification on trigger, reboot), share
  sheet, delete workout, clear history, server URL validation.
- 320 dp / 360 dp / 430 dp widths, large font scale 1.3x, gesture navigation, dark and light.

### 7.3 Release checklist

1. Release work lands on the `dev` branch, merges via pull request, and is tagged on `main` only
   after sign-off. The current published release is `0.4.15` / version code `26`; the next release
   on `dev` is `0.4.16` / version code `27` in `app/build.gradle.kts`, and version rows read
   `BuildConfig.APP_VERSION_LABEL` per edition (`0.4.16 (27)` full, `0.4.16-lite (27)` lite). Do
   not create tags or GitHub releases before sign-off.
2. Confirm the default server URL points at the deployed HTTPS endpoint
   (`https://wattsup.crqch.dev`) or override with `-PwattsupServerUrl=https://...`.
3. Run server `bun test`, `bunx tsc --noEmit`; deploy container with persistent volume.
4. Run `./gradlew clean :app:testFullDebugUnitTest :app:testLiteDebugUnitTest :app:lintFullDebug :app:lintLiteDebug`
   and build release APKs. For Google Drive, register the Android OAuth clients for the release
   package and signing certificate as described in [`docs/GOOGLE_DRIVE.md`](docs/GOOGLE_DRIVE.md).
5. Sign with a private release keystore (never committed); verify signatures (v2+), R8 mapping,
   version/ABI packaging with `aapt2 dump badging` and `apksigner verify`. For an arm64-v8a review
   build use `./gradlew :app:assembleFullRelease -PwattsupAbi=arm64-v8a` and confirm only
   `lib/arm64-v8a/` is packaged, then install on the target device.
6. Regenerate screenshots
   (`:app:recordRoborazziFullDebug --tests "com.wattsup.app.ui.ScreenshotTest"`), regenerate widget
   captures by running `:app:testFullDebugUnitTest --tests "com.wattsup.app.widget.WidgetRendererTest"`,
   copy the curated PNGs to `docs/screenshots/` and copy `widget-wide-4x2.png` over
   `app/src/main/res/drawable-nodpi/widget_pushup_heatmap_preview.png`, then tag the release and
   attach APKs and the server image digest. Use unambiguous release asset names:
   `wattsup-<version>-full-universal.apk` (full edition, all ABIs, recommended),
   `wattsup-<version>-lite-universal.apk` (lite edition, all ABIs), and optional single-ABI full
   builds named `wattsup-<version>-full-<abi>-only.apk` such as `full-arm64-v8a-only`. Publishing
   the GitHub release triggers `.github/workflows/update-website-downloads.yml`, which verifies the
   two universal asset names and updates the direct APK links in `website/index.html`; use its
   `workflow_dispatch` trigger to rerun after replacing assets.
7. Confirm `PLAN.md`, `README.md` and app copy contain no third-party trademarks, no em/en dashes
   and no stale Inter Tight references (server dashboard fonts are documented separately).

---

## 8. Out of scope for 0.4.16 / next ideas

- Saving additional heatmap achievement emojis from the UI beyond the first-day chick: the
  `(date, emoji, rotationDegrees, label)` badge list and day drawer already render any pinned
  milestone badge, but milestone authoring rules are future work; widgets for other stats or
  streak-only views.
- Choosing a camera resolution manually in Settings: the first-launch throughput probe selects it
  automatically (480x360 only at 12+ fps, otherwise 320x240).
- Google Fit / Health Connect export (v1 keeps sharing to the Android Sharesheet).
- iOS client, accounts, friend leaderboards, teams, custom daily goals, extra widgets.
- Share-image card rendering (v1 shares polished plain text through the system sheet).
- Server horizontal scaling (single Bun process + SQLite is intentional for a community counter;
  moving to Postgres/Redis later keeps the same API contract).
