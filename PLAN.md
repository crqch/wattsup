# WATTS up: Product & Engineering Plan

> **One-liner:** a focused, open-source push-up companion for Android that counts reps hands-free,
> keeps your streak alive, and, only if you opt in, adds your reps to a live global counter.

This document is the source of truth for product, design and engineering decisions. Everything
needed to rebuild the app from scratch (copy, colours, type, layout, illustrations, algorithms,
data shapes and API contracts) lives here. No external artwork, screenshots, fonts or datasets are
required; all graphics are original to this project (vector / Canvas drawings plus generated
transparent counting-guide illustrations) and all typefaces are open source.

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

- **Wordmark:** `watts` set in Inter Tight Black (tight tracking, lowercase) with a small rounded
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
| `paper` | `#F4F3EE` | `#0A0B09` | Screen background |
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

- Volt is a **seasoning**, never a surface: live dot, up badge, depth meter fill, PR badge, the dark
  theme's global card, tracking highlights. Target ≤ 8 % of pixels.
- The global card is the single inverted block on Home: black in light mode, volt in dark mode.
- On the full-screen workout camera surface, colours are fixed to near-black `#080907`, off-white
  `#F7F8F2`, muted `#9CA093`, volt and `#FF5B49` for end/discard.

### 2.3 Typography

Bundle open-source fonts as static TTFs (no runtime download):

- **Inter Tight**: display and UI (weights 400, 500, 600, 700, 800, 900).
- **JetBrains Mono**: uppercase micro-labels, timers, technical metadata (weights 500, 700).

| Style | Font | Size / line | Tracking | Notes |
| --- | --- | --- | --- | --- |
| `displayHero` | Inter Tight Black | responsive 44-82 sp / 0.9× | −3 % | Today count, global count |
| `displayXL` | Inter Tight Black | 120-148 sp / 0.85× | −4 % | Live rep count |
| `screenTitle` | Inter Tight Black | 44 sp / 1.0 | −2.5 sp | `settings`, `your history` |
| `onboardingTitle` | Inter Tight Black | 40 sp / 1.02 | −1.8 sp | Welcome / feature titles |
| `cardTitle` | Inter Tight Bold | 23 sp / 1.1 | −0.6 sp | `this week`, section headings |
| `statValue` | Inter Tight Bold | 28 sp / 1.0 | −0.8 sp | Week / month / all-time numbers |
| `body` | Inter Tight Medium | 16 sp / 1.45 | 0 | Supporting copy |
| `bodyStrong` | Inter Tight SemiBold | 16 sp / 1.45 | 0 | Emphasised phrases inside body copy |
| `label` | JetBrains Mono Medium | 11 sp / 1.2 | +1.3 sp, uppercase | `SET 01`, `WORKOUT COMPLETE`, section headers |
| `button` | Inter Tight Bold | 17 sp / 1.0 | −0.2 sp | Pill buttons |
| `caption` | JetBrains Mono Medium | 10 sp / 1.3 | +0.8 sp | Timer chips, tiny metadata |

Hero numbers shrink by digit count (Today: ≤3 digits 80 sp, 4 → 72, 5 → 62, 6 → 54, 7 → 46,
8+ → 40; global card: 4+ digits 62 sp shrinking to 38 sp for 12+; live rep counter: ≤2 digits 148,
3 → 124, 4 → 100, 5+ → 82; Summary/detail hero: ≤2 digits 124, 3 → 108, 4 → 86, 5 → 70, 6+ → 58).
The Home stat strip uses compact notation from 10,000 up (`12.4k`, `1.2m`) while heroes always show
the full grouped number (`9,727,929`). Every animated count uses a shared `RollingNumber` that rolls
whole numbers: a single eased float counts through intermediate integers (0 to 24 visibly passes 1,
2, 3), adjacent whole values slide vertically with velocity-driven blur, layout width stays stable,
and accessibility exposes only the final formatted value. Values animate with 32-bit integers so
the final frame is exact.

### 2.4 Layout, shape, depth

- Screen side padding **20 dp**; card inner padding **24 dp**; gap between home cards **12 dp**.
- Radii: hero cards **30 dp**, grouped settings cards **28 dp**, inset stat strips **22 dp**, list
  rows **24 dp**, dialogs/sheets **32 dp**, circular buttons **full**, pills **full**.
- Buttons: height **58 dp** (primary), **48 dp** (small); circular icon buttons **56 dp**; minimum
  touch target 48 dp.
- Elevation is drawn, not shadowed: cards sit directly on `paper`; the global card gets a soft
  radial volt/ink glow only; primary buttons use the `ink` or neon `volt` fill; each screen adds a
  soft radial glow behind the top-right area. Decorative line rings are gone entirely, keeping the
  layout minimal and fast.
- Edge-to-edge: content pads by `statusBars` / `navigationBars` through Compose insets. Portrait
  phone layout is the design target (360-430 dp wide); content is vertically scrollable so small
  screens and large font scales never clip.

### 2.5 Motion

- Screen changes: `AnimatedContent` slide by 20-25 % of width + fade over 270 ms in, 220 ms out.
- Press feedback: pill and circle buttons scale to 0.97 / 0.93 with a 90 ms tween; no ripple on
  custom buttons; rows use the platform ripple.
- Counts: every visible count uses `RollingNumber` (Today, week/month/all-time, streak, global total,
  live set count, Summary and detail heroes, heatmap stats, last-7-days total, history rows). It
  counts through intermediate whole numbers with vertical slide and velocity-driven blur over
  300-680 ms per call; a mid-flight value change continues from the current displayed point without
  resetting. Rest progress updates with the 200 ms timer tick.
- Rep counted: the live number rolls to the new value and springs with a subtle scale pop, the depth
  meter fills, and one light haptic tick fires.
- Toggles and theme: segmented controls slide their ink pill between options and animate label
  colours over ~220 ms; switches animate track, border, thumb and dot colours; changing the theme
  crossfades the entire Material palette over 300 ms.
- Hold actions: holding `finish set` or modal `finish` runs for 1.5 seconds. Instead of a straight
  left-to-right wipe, a soft radial volt bloom expands from the centre with two wobbling trailing
  lobes, a glossy top highlight and a slight pill compression; releasing early drains smoothly and
  cancels. The label switches to `keep holding` while active.
- Live global count: the rolling odometer above; live status uses a static dot with a soft halo
  (the web dashboard adds a CSS expanding ring for its live pill).
- Onboarding: horizontal slide (one third of width in, one quarter out) + fade between pages; the
  mono step label updates `01 / 03` → `02 / 03` → `03 / 03`.
- All motion is finite tween/spring based, so screenshots and UI tests settle deterministically;
  there are no infinite decorative animations in the Android UI.

### 2.6 Original artwork

1. **Push-up heatmap:** 15-week contribution grid of rounded squares with five intensity levels
   (recessed empty surface through four volt opacities), a thin ink ring on today, and milestone
   emojis pinned to the top-right corner of their day cell and rotated like stickers. The first
   tracking day carries `🐣`; future achievements can add more `HeatmapBadge` entries without
   changing the grid. Used on Home, History and the AppWidget.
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
   8 dp) that fill volt left-to-right as the tracked face approaches the "down" threshold.
5. **Empty history:** a large minimalist `0` over empty space with no line motif or mascots.
6. **Widget:** a rounded ink AppWidget card drawing today's reps, streak, active days and the same
   heatmap grid with the rotated first-day chick emoji; wide, stacked and compact layouts.

---

## 3. Screen specifications

Navigation is a small in-app stack managed by `MainViewModel` (no nav library needed) rendered with
`AnimatedContent`: Onboarding → Home, with Home → Workout → Summary, Home → History → History
detail, Home → Settings. System Back inside a `WattsDialog` dismisses the dialog first; on pages
with a back button it pops the stack; on Home it backgrounds the app. On the active workout, system
Back and the top-left `stop` pill both open the finish-session confirmation modal instead of ending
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

Scrollable column, 20 dp sides. Top bar: wordmark left, 44 dp circular surface settings button
(gear icon) right.

1. **Today card** (`surface`, 30 dp radius):
   - Hero row only (no eyebrow label): rolling hero number + two-line label **push-ups / today**
     (22 sp Bold), with a tiny volt dot in an ink-tinted ring beside the first line. The number
     rolls through whole values into place on entry and on changes.
   - Inset strip (`surfaceAlt`, 22 dp radius, inset 10 dp from the card edges, 18 × 16 dp padding):
     three equal columns: value 28 sp Bold over a 13 sp `inkMuted` label `this week`, `this month`,
     `all time`. Values of 10,000+ use compact notation.
2. **Push-up heatmap card** (`surface`, 30 dp radius, 20 dp padding):
   - Header row: `push-up heatmap` (23 sp Bold) left; flame glyph + rolling streak number right.
   - `PushupHeatmapGrid` fills full width at 108 dp height: 15 week columns (oldest left, current
     week right), 7 rows from the chosen week start, five intensity levels (surfaceAlt then four
     volt opacities), thin ink ring on today, and rotated hatching-chick emoji overlapping the
     first tracking day's corner.
   - Footer row: `15 weeks` left and `N active days · N reps` right in mono caption.
3. **Global counter card** (inverted block, 30 dp radius, 24 dp padding, min-height 168 dp):
   - Soft radial volt/ink glow anchored top-right; no line artwork.
   - Header row: `global push-ups` (22 sp Bold) left; 46 dp outlined circle containing a custom
     line-drawn globe glyph on the right.
   - Big animated number (hero ~52-62 sp depending on digit count) formatted with locale grouping
     (`9,727,929`).
   - Footer row: status left: dot with halo + mono `LIVE` / `CONNECTING…` / `OFFLINE` (volt dot
     when live in light mode, `onGlobalCard` dot on the volt card in dark mode); right: mono
     `TODAY +12,480` when a snapshot is known, `LAST SEEN 5M AGO` when offline with a cache, or
     `WAITING FOR SERVER` when no snapshot exists.
   - States: never connected and no cache → number shows `···`; cached → cached number while
     `CONNECTING…` or `OFFLINE`; live → server number. All offsets and statuses are real text nodes
     and the rolling number is read as its full grouped value by accessibility services.
4. **Action row:** 12 dp gap: primary pill `start workout` fills remaining width, 58 dp tall,
   neon `volt` background with `ink` label and no play icon; beside it a 58 dp circular `surface`
   history button (history icon, 1 dp hairline).

Home bottom padding 24 dp; Source of truth flows from Room + DataStore + global stream so every
value updates live when returning from a workout or changing settings.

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
- **Top bar:** 46 dp glass pill `stop` with visible label (opens the finish confirmation modal);
  centre column: mono `SET 01` and a tracking status chip; right 46 dp glass circle camera toggle
  (on/off) in the full edition. The lite edition hides the camera toggle but keeps the same side
  slot width so the chip stays centred. Chip content:
  - `manual mode` with a volt dot in the lite edition when the session is running
  - `camera off` whenever the pipeline is unavailable (denied permission or binding failure)
  - `find a spot for your phone` while searching for a face (calibrating without a face, or no
    face in view)
  - `calibrating · hold your plank` during the ~0.8 s baseline capture while a face is visible
  - `counting` with a volt dot when tracking up/down with a face found
  - overridden by `paused` or `resting` when those states apply.
- **Centre stage:** giant rolling current-set count (Inter Tight Black, 148 sp for ≤2 digits),
  with a subtle scale pop + haptic per rep. Under it, a mono row `TOTAL 24` (rolling, dims to
  `TOTAL 0` before the first rep) and, in the full edition, the 8-bar **depth meter** which fills
  volt as the face approaches the down threshold; bars stay faint when not tracking. The lite
  edition replaces the meter with a mono `TAP +1 FOR EVERY REP` hint, and its get-ready copy reads
  `get set, then tap +1 after every rep. counting starts in a moment.` with
  `get comfortable and ready to count your reps.` above `start now`.
- **Bottom controls (minimal floating, no heavy dock card):** 16 dp side margins above the
  navigation inset.
  - Row 1: timer chip (`timer icon + mm:ss`, glass pill) on the left; dot + mono `LIVE` or
    `PAUSED` on the right.
  - Row 2: 56 dp circular glass **pause/resume** button, 56 dp circular glass **+1** button
    (adds a manual rep, works even while paused), and flex primary white pill **finish set**
    (enabled when current set has ≥ 1 rep and the session is not paused; disabled otherwise with
    35 % opacity). Finishing a set is a 1.5 second hold: an organic radial volt bloom expands from
    the centre with wobbling lobes, gloss and subtle scale, shows `keep holding`, and completes
    only after the full duration; releasing early drains the bloom and cancels. A quick tap does
    nothing.
  - Top-left `stop` pill opens the finish confirmation modal (see below); it never ends a session
    on tap.
- **Finish confirmation modal:** a dark `WattsDialog` titled `finish this session?` with body copy
  summarising logged reps, `keep going` to dismiss and return to the session, and a `finish` pill
  that uses the same 1.5 second fluid hold. System Back, the top-left `stop` pill and
  `finish workout` from the rest sheet all open this modal.
- **Camera off / denied:** on first entry, if permission is not granted, the system camera
  permission dialog is launched once. If denied or unavailable, the screen stays fully usable with
  manual `+1`; a compact glass nudge under the top bar reads `camera off · counting manually` with
  an `allow camera` text button (re-requests or opens app settings after a permanent denial).
  Toggling the camera button off immediately unbinds the camera and marks the set manual.
- **Rest sheet:** after `finish set` with ≥ 1 rep, the current set is appended, the current count
  resets to 0, set number increments and a 30 s rest begins. A bottom sheet (same dock footprint,
  expanded) shows: mono volt `REST`, title `set 1 logged.` with a check + `14 reps` summary chip,
  large countdown rounded up (`0:29` while 28.4 s remain), `next set in` / `rest 0:01` labels, a
  full-width volt progress bar, a glass `+30s` pill and a white `skip rest` pill, and a centred
  `finish workout` text button. Countdown reaching 0 automatically starts the next set. Active
  timer pauses during rest; rest time accumulates separately (the sheet's small `rest m:ss` label
  shows accumulated rest so far). `finish workout` opens the finish confirmation modal; confirming
  with the hold moves to Summary.

### 3.4 Workout summary

`paper` background with a soft volt radial glow top-right, no line artwork. Scrollable column,
20 dp sides.

- Top row: mono label `WORKOUT COMPLETE` + date (`FRI, DEC 18 · 4:17 PM`), right 46 dp circular `X`
  (`back home`) that returns Home.
- Hero: rolling total count (124 sp for 2 digits, shrinking with digit count, using the shared
  odometer) + `push-ups` label, with a 9 dp-gap `PERSONAL BEST` pill (volt, bolt glyph) when total
  reps are strictly greater than every earlier workout: the first saved workout is always a
  personal best. Otherwise a subtle `surfaceAlt` `SET LOGGED` pill.
- **Stats card** (`surface`, 30 dp radius): 2 × 2 grid divided by hairlines: `ACTIVE TIME`
  (`1:32`), `AVG / REP` (`0.72s`), `SETS` (`3`), `BEST SET` (`12`). Each cell has a mono uppercase
  label over a 26 sp Bold value.
- **Set breakdown** inside the same card below a divider: mono `SETS`, a horizontally scrollable
  row of 38 dp-tall rounded chips showing each set's reps. The first occurrence of the best set is
  a `volt` chip; other chips are `surfaceAlt`. A workout with no badge (History detail for a
  non-best workout) raises the `push-ups` label so it stays visually attached to the hero number.
- Actions at bottom: primary pill `share result` (opens Android Sharesheet with text
  `I just knocked out 28 push-ups in 3 sets, 1:32 active time. watts up.`), ghost pill `done`
  48 dp tall (→ Home). Saving already happened before this screen; the contribution (if opted in)
  is queued and sent in the background.

### 3.5 History

- Header: 46 dp back circle, mono label `EVERY SET COUNTS`, title `your history` (44 sp Black);
  a mono `${workouts.size} SAVED` count sits at the top-right when history is non-empty. Below the
  header, a sliding `SegmentedControl` switches between `list` and `heatmap`.
- **Empty state:** a big minimalist `0` (112 sp Black) over paper with no line artwork, title
  `no workouts yet.`, body *"your first set is one tap away."*, neon `start a set` pill (224 dp
  wide, no play icon).
- **List mode (non-empty):**
  - `last 7 days` card (`surface`, 30 dp radius, 20 × 20 dp padding): header `last 7 days` + rolling
    total `96 REPS` (compact above 10k); 7 columns each with an 88 dp-tall bottom-aligned track
    (12 dp wide rounded bars, today's bar `volt`, other bars `ink`, zero days a 6 dp faint dot) and
    a day letter below. Bar height is proportional to that day's reps (minimum 10 dp).
  - Day groups in reverse chronological order. Group header mono uppercase (`TODAY`, `YESTERDAY`,
    `TUE · DEC 16`; include year when different). Each workout is a `surface` card (24 dp radius,
    18 dp padding, 10 dp gap): rolling hero number (30 sp Black) + `push-ups` + meta
    `3 sets · 1:32`, right an `ink` pill with short duration (`1m 32s` in mono 11 sp `onInk`) and
    chevron. Row click → History detail. Ripple/clipped press feedback.
- **Heatmap mode:** a `surface` card (30 dp radius, 20 dp padding) titled `push-up heatmap` with
  flame + rolling current streak at the right. A 150 dp `PushupHeatmapGrid` shows the last 15 weeks
  using the chosen Sunday/Monday week start; days before the tracking start date stay empty and
  non-active. Active days rise through four volt levels, today has a thin ink ring, and the first
  tracking day carries a rotated `🐣` badge overlapping its top-right corner. Below: rolling
  `reps`, `active days` and `best day` stats, then `🐣 started <date>` and `15 weeks` captions.
  The badge model is a list so future milestone emojis can be added without changing the grid.
- Back returns Home; system Back pops to Home.

### 3.6 History detail

Back circle top-left, mono `WORKOUT` label, 44 dp circular delete button top-right. Hero number,
`push-ups`, human date line (`tuesday, dec 16 · 4:17 pm`), optional `PERSONAL BEST` pill. Reuses the
Summary stats + sets card. Bottom: primary `share result`; text button `delete workout` in danger.
Delete opens a confirm dialog: title `delete this workout?`, body *"it disappears from your
history, but reps already shared to the global count stay counted."*, with `keep it` / `delete`.
Confirming removes the Room row, navigates back to History and recomputes stats. Pending unsent
contributions for a deleted workout are removed from the queue. The delete control appears both
as the top-right trash circle and the bottom `delete workout` text action. Navigation is done by
the ViewModel when the row is deleted; a missing workout id renders blank paper without side
effects (important while the exiting AnimatedContent branch is still fading out).

### 3.7 Settings

Scrollable, 20 dp sides. Header: 44 dp back circle, mono `MAKE IT YOURS`, title `settings`.
Sections are mono uppercase labels (`inkMuted`, 11 sp) above `surface` cards (28 dp radius) with
internal dividers. Rows are 62 dp min-height with title 17 sp SemiBold; secondary text 13.5 sp
`inkMuted`.

1. **APPEARANCE**: segmented control `auto / light / dark` in an inset `surfaceAlt` pill. Theme
   applies immediately and persists, crossfading the palette over 300 ms. Below a divider, `week
   starts on` offers `sunday / monday` in a sliding segmented control; it updates both heatmaps
   and weekday order together and persists.
2. **COUNTING**: full edition: `sensitivity` row + description *"how far you need to dip before a
   rep counts."* with segmented `relaxed / balanced / strict`; divider; `counting guide` row
   (chevron) opens the guide dialog: Face-distance illustration, 4 numbered tips, and the privacy
   note *"frames are analysed live on-device by ML Kit and are never saved or uploaded."* Lite
   edition: a single card reading `manual counting` / *"tap +1 after every rep. no camera, no
   detector, no extra permission needed."* with no sensitivity control or camera guide.
3. **REMINDERS**: `daily nudge` switch; when on, divider row `time` showing e.g. `7:00 AM` with
   chevron → custom Material 3 time picker dialog in 12/24 h system format. Turning on from Android
   13+ first requests `POST_NOTIFICATIONS`; if denied (or notifications are disabled at OS level)
   the switch stays off and an inline note explains how to allow notifications in system settings
   with an `open settings` shortcut. Scheduling uses `AlarmManager` inexact repeating daily + boot
   re-schedule.
4. **GLOBAL COUNT**: `share my reps` switch; dynamic subtitle: when on *"sharing is on · you've
   added 84 reps to the world count."*; when off *"off · your reps never leave this phone."*
   Divider; `connection` row: leading globe tile, title `connection`, secondary
   `live · connected · wattsup.crqch.dev` (or `connecting…` / `offline · will retry`), trailing
   status dot + chevron → dialog titled `global counter server` with a `BasicTextField`, helper
   text *"default: https://wattsup.crqch.dev (the hosted watts up counter)."* and cancel/save
   pills. Saving validates a full `http://` or `https://` URL with a non-empty host, otherwise
   shows `use a full http:// or https:// URL` in the danger colour; valid saves trim trailing
   slashes and restart the stream. Card footer privacy note: *"only a finished workout's rep count,
   a random install ID and finish time are sent. never camera frames or personal details."* Both
   switches expose their row title as accessibility label (`daily nudge`, `share my reps`).
5. **DATA**: rows for `export data`, `import data` and destructive `clear local history` (clear is
   disabled when there are no workouts, no local shared reps and the tracking start is today).
   - **Export data** opens Android's CreateDocument file picker with a suggested JSON filename;
     writes a readable `wattsup-backup` schema v1 file containing every workout and the effective
     tracking start date. The result appears in a dialog (`backup saved …`).
   - **Import data** opens OpenDocument, reads at most 8 MB, validates the file strictly, then asks
     for confirmation because replacing local history cannot be undone. Confirming atomically
     replaces workouts, clears unsent queue rows, restores the backup's start date (normalised
     to the earliest workout if needed) and never queues imported workouts for the global counter.
   - **Clear local history** asks for confirmation: *"this deletes every workout on this phone,
     resets your stats, clears unsent global contributions and restarts your calendar today. reps
     already counted globally stay counted."* It deletes workouts, clears unsent queue entries,
     sets the local shared-reps counter to 0 and sets the tracking start date to today; settings
     and opt-in choice stay intact.
   - Backup result/failure messages also open in a dialog with an `ok` action.
6. **GOOGLE DRIVE**: optional on-device Google authorization and Drive backup. Rows
   `back up to google drive` (saves the same JSON backup in the user's Drive) and
   `restore from google drive` (downloads, validates, asks for confirmation, then replaces local
   history and restores the calendar start date; imported workouts are never queued). Uses the
   non-sensitive `drive.file` scope via Play services `AuthorizationClient`; no accounts or tokens
   are stored by the app, and local export/import remains the fallback. While busy the rows are
   disabled with a `working…` trailing hint; setup, fingerprints and limits are in
   [`docs/GOOGLE_DRIVE.md`](docs/GOOGLE_DRIVE.md).
7. **ABOUT**: `version` row (`0.3.0 (3)` full, `0.3.0-lite (3)` lite, read from
   `BuildConfig.APP_VERSION_LABEL`), `open source` row (opens repository URL in browser),
   `privacy` row (chevron → plain-language privacy dialog), `licences` row (chevron → dialog listing
   Inter Tight OFL, JetBrains Mono OFL, AndroidX, OkHttp, Kotlin, kotlinx.serialization, and in the
   full edition ML Kit and CameraX). Footer: small wordmark + `free & open source · made to move.`

Toggles use a custom animated 50 × 30 dp track (on = `ink` track with `onInk` thumb and volt dot;
off = `surfaceAlt` track with `inkFaint` thumb) whose track, border, thumb and dot colours ease
between states for clear on/off feedback in both themes.

### 3.8 Dialogs & system UI

Custom `WattsDialog`: full-width with 24 dp screen margins, 32 dp radius `surface`, 24 dp padding,
title 24 sp Bold, body 15 sp `inkMuted`, two pill actions (primary `ink` fill, secondary ghost).
Status bar and navigation bar are transparent; icon appearance follows the active theme. System
back dismisses top-most dialog/sheet.

---

## 4. Hands-free rep counting

All face processing happens on-device using **CameraX** (front camera, `Preview` + `ImageAnalysis`
via `LifecycleCameraController`) and **ML Kit Face Detection** (bundled, fast performance mode,
no landmarks/contours/classification). Only a single derived number (relative face size) reaches
the counter; no image frame ever leaves the analyzer or is written to storage.

### 4.1 Signal

For each analysed frame with a face, ML Kit returns a bounding box in rotated image coordinates.
We compute a rotation-invariant face scale:

```
faceScale = sqrt(box.width * box.height / (imageWidth * imageHeight))
```

When the user lowers toward the floor, the face gets closer to the lens → `faceScale` increases.
The counter applies an exponential moving average (`alpha = 0.45`) to reduce jitter.

### 4.2 Calibration & baseline

- On start/resume/new set the tracker enters **Calibrating** and collects valid scales until at
  least 800 ms have elapsed since the first sample and at least 6 samples exist (about 17 samples
  at 20 fps; faster cameras collect more). The baseline `B` = median of the samples collected up
  to that point, so an early outlier cannot pull it. The user is expected to be in the top/plank
  position while it calibrates (`calibrating · hold your plank`). Face-loss frames pause the
  calibration without throwing away samples already collected.
- While in the **UP** phase, if the smoothed scale is below `B`, the baseline slowly follows it
  down (`B += 0.06 * (scale - B)`). This makes the tracker tolerant of a user who starts closer to
  the floor, or who drifts backward during a set. The baseline never drifts upward during UP.

### 4.3 State machine

Sensitivity presets (ratios relative to baseline):

| Preset | `downRatio` | `upRatio` | Confirm frames | Cooldown |
| --- | --- | --- | --- | --- |
| `relaxed` | 1.06 | 1.015 | 2 | 380 ms |
| `balanced` (default) | 1.12 | 1.035 | 3 | 450 ms |
| `strict` | 1.20 | 1.06 | 4 | 520 ms |

"Confirm frames" is the number of consecutive frames for which **both** the smoothed value and
the current raw sample must satisfy the threshold. The raw-sample requirement is what rejects a
one- or two-frame face-box glitch before it can enter DOWN: the EMA tail from a spike still sits
above the threshold for a few frames, but without matching raw frames the confirmation counter
resets to zero.

```
UP:
  if smoothed > B * downRatio AND raw > B * downRatio for `confirm` consecutive frames
     AND time since last rep >= cooldown:
      → DOWN (reset up counter, depth = 1)
  if smoothed < B: B slowly follows smoothed down (baseline drift)
  else: reset down counter

DOWN:
  if smoothed < B * upRatio AND raw < B * upRatio for `confirm` consecutive frames:
      emit 1 rep; lastRepAt = now; → UP (depth falls back toward top level)
  else: reset up counter
```

Depth for the UI meter is the normalised progress across the threshold band: in UP
`(smoothed/B − 1) / (downRatio − 1)`, in DOWN `(smoothed/B − upRatio) / (downRatio − upRatio)`,
clamped to 0..1. While DOWN the meter stays mostly filled until the rep returns to UP.

### 4.4 Robustness

- **No face for > 1 s:** drop confirmations; if in DOWN, return to UP without counting. Keep the
  baseline; when the face returns, continue tracking. Status shows `find a spot for your phone`.
- **Paused / rest / camera off:** no samples are consumed; analyzer skips frames immediately and
  closes each `ImageProxy`. Resume resets to Calibrating.
- **Performance:** CameraX delivers only the latest frame (keep-only-latest backpressure), and
  [FaceAnalyzer] additionally guards ML Kit with an atomic `processing` flag so at most one
  detection task is in flight; frames arriving meanwhile are closed unread. Frame callbacks for
  non-active states are closed without invoking ML Kit. Analysis results are dispatched on ML
  Kit's main-thread listener and the analyzer is shut down with its executor when the preview
  leaves composition.
- **Manual override:** the `+1` button adds a rep regardless of camera state and works while paused.
  It shares the same count animation and haptic.
- **Plausibility:** counts are processed per frame (max 1 rep per emission); the cooldown enforces
  a physical minimum rep time. No server-side validation depends on these; client values are
  sanity-clamped.
- **Front camera fallback:** if binding fails (no front camera, emulator, camera in use), catch the
  error, show `camera unavailable · counting manually`, keep the session fully usable in manual
  mode, never crash. Toggling the camera button retries binding.
- **Camera pipeline details:** `LifecycleCameraController` is bound to the front camera with
  preview + image analysis enabled and a compatible `PreviewView`. Analysis runs on a dedicated
  single-thread executor; the analyzer, executor and lazy ML Kit detector are closed when the
  preview leaves composition. Runtime permission is requested once when the workout opens; after a
  permanent denial the `allow camera` nudge opens the app's system settings page instead.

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
- Ending the workout goes through the finish confirmation modal (from the `stop` pill, system Back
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
├── LICENSE                     GPL-3.0-or-later
├── assets/icon.svg             master brand mark (used to derive launcher icon)
├── docs/
│   ├── PRIVACY.md              plain-language privacy policy
│   ├── API.md                  server API reference
│   ├── licenses/               SIL OFL texts for Inter Tight and JetBrains Mono
│   └── screenshots/            18 generated Compose screenshots + live server dashboard capture
├── app/                        Android application module (Kotlin, Jetpack Compose)
├── server/                     Bun + TypeScript realtime counter server + web dashboard
└── output/                     built APKs (gitignored)
```

### 6.2 Android stack

- Kotlin 2.0.21, Coroutines/Flow, kotlinx.serialization JSON.
- Jetpack Compose (BOM 2024.12.01), Material 3 as a primitives layer only (custom components and
  theme), Compose Animation, Material Icons Extended (icons only), Activity Compose, Lifecycle
  runtime/viewmodel compose.
- Single Activity (`MainActivity`), edge-to-edge, portrait.
- Manual DI via `WattsApplication.container` (`AppContainer`): Room database, DAOs, repositories,
  OkHttp clients, `GlobalRepository`, `ReminderScheduler`, `RepTracker` factory.
- Unidirectional data flow: `MainViewModel` exposes immutable UI states via `StateFlow`; screens are
  stateless composables receiving state + lambdas. The ViewModel coordinates repositories, workout
  session state, timers and navigation stack, and survives configuration changes.
- Editions: one product flavor dimension (`edition`) with two flavors sharing the same
  `applicationId` (`com.wattsup.app`) and signing key so switching between them is an in-place
  update that preserves local data.
  - `full`: unified universal APK containing every ABI (`arm64-v8a`, `armeabi-v7a`, `x86`,
    `x86_64`), CameraX and bundled ML Kit face detection. Camera: CameraX
    `LifecycleCameraController` + `PreviewView` in an `AndroidView`; ML Kit bundled face detector;
    a single-thread analyzer executor shut down on dispose. Camera errors, including native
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
    remindersEnabled, reminderMinutes, globalOptIn, deviceId, serverUrl, contributedReps,
    trackingSince, cached global snapshot fields. When `trackingSince` is absent on an upgrade, the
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
  background coroutine via `goAsync`, renders a bitmap with `PushupHeatmapRenderer` and updates
  `RemoteViews`. `MainViewModel` calls `requestRefresh` after workout save, delete, clear, import
  and Drive restore. The widget uses no additional permissions.
- Reminders: `AlarmManager.setInexactRepeating` daily + `ReminderReceiver` + `BootReceiver`;
  notification channel `daily_nudge`; runtime `POST_NOTIFICATIONS` on API 33+.
- Sharing: Android Sharesheet via `Intent.ACTION_SEND` plain text (no image generation required).
- Fonts: Inter Tight + JetBrains Mono static TTFs in `res/font` under SIL OFL 1.1; licence texts
  bundled in `docs/licenses/` and the in-app licences dialog.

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
  SettingsRepository.kt    DataStore Settings flow, install ID, cache, mutators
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
  Heatmap.kt               HeatmapCalculator, PushupHeatmap/Week/Day, HeatmapBadge milestone model
widget/
  PushupHeatmapWidgetProvider.kt  AppWidget provider, Room query, RemoteViews, refresh helper
  PushupHeatmapRenderer.kt        canvas bitmap renderer for wide/stacked/compact widgets
  WidgetGeometry.kt               pure widget size, mode and grid-fitting math
ui/
  WattsApp.kt              theme application + AnimatedContent navigation + global back handling
  ArchitectureGate.kt      startup ABI check + WrongArchitectureScreen fallback
  theme/                   Color.kt tokens, Type.kt fonts/styles, Theme.kt (WattsTheme.colors)
  components/
    Artwork.kt             FaceDistanceArt (light/dark PNGs), ManualCountArt, GlobeLockArt,
                           GlobeGlyph, RadialGlow, dots
res/drawable-nodpi/        counting_guide_light.png, counting_guide_dark.png (transparent guide art)
    Components.kt          Wordmark, PillButton, GhostTextButton, CircleIconButton,
                           SegmentedControl, WattsSwitch, WattsCard, SettingRow, WattsDialog,
                           StatCell, MicroLabel
    PushupHeatmap.kt       shared 15-week heatmap grid with intensity levels, today ring, emojis
    RollingNumber.kt       whole-number rolling counter with vertical slide and velocity blur
  screens/                 OnboardingScreen, HomeScreen, WorkoutScreen (RestSheet),
                           SummaryScreen, HistoryScreen, HistoryDetailScreen, WorkoutDetailParts,
                           SettingsScreen (Google Drive, guide/privacy/licences/server/clear/time
                           dialogs)
full/java/...              CameraPreview.kt (CameraX + ML Kit), WorkoutRoute.kt (camera permission
                           host)
lite/java/...              WorkoutRoute.kt (manual-only host, no camera permission)
util/Formatters.kt         number/date/duration/clock/share formatting helpers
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
- `HeatmapCalculator.compute`: builds a rolling 15-week grid ending on the current week, honoring
  the selected week start and tracking start date. Fixed daily reps thresholds map to levels 0..4
  (0, 1-9, 10-19, 20-34, 35+). It returns total reps, active days, best day, current streak, first
  day and a badge list; the first day emits the rotated `🐣` badge. Days before tracking or after
  today stay empty, while future days remain faint placeholders.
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
active|resting ──requestFinish() [stop, system Back, rest finish]──▶ finish confirmation modal
modal ──keep going──▶ previous active|resting state (session preserved)
modal ──hold finish 1.5s──▶ if total>0: save Workout → Summary : pop Home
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

The complete full-edition Android JVM suite is **120 tests**: 77 unit tests, 18 Compose screenshot
renders, 18 screen-flow tests, 1 dedicated Back-navigation test and 6 end-to-end integration tests.
The lite edition adds 3 manual-only edition tests (123 total via `testLiteDebugUnitTest`). Server
tests add another 16.

- **JVM unit tests (JUnit 4, 77 tests):**
  - `RepCounterTest` (13 tests): median calibration ignoring outliers, sample+time calibration
    gate, five clean reps with max one count per sample, holding down/up without extras, one- and
    two-frame spike rejection, relaxed vs balanced vs strict thresholds, cooldown bounce
    suppression, baseline drift when starting closer to the floor, face loss mid-DOWN cancelling
    without a count and clean reacquire, absence during calibration, disabled/reset behaviour,
    NaN/negative/zero samples, progress and depth values.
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
  - `HeatmapCalculatorTest` (6 tests): fixed rep thresholds, Sunday and Monday week grids, today and
    future marks, tracking-window clipping, streak anchoring, best day/total reps, first-day badge
    emission and future tracking clamp.
  - `RollingNumberTest` (2 tests): final formatted accessibility semantics/custom description and
    mid-flight retarget settling without crashing.
  - `WidgetGeometryTest` (5 tests): wide/stacked/compact mode breakpoints, size sanitising, grid
    fitting and aspect handling for widget bitmaps.
- **Robolectric + Roborazzi screenshot tests (`ScreenshotTest`, 18 screenshots):** real Compose
  rendering through Robolectric 4.18.1 native graphics at 412 dp widths xhdpi, SDK 35, with fixed
  sample data (UTC, `en-US`): Onboarding welcome / counting with the redesigned guide artwork /
  opt-in selected; Home light, dark live, light offline with the push-up heatmap and chick badge;
  workout get-ready countdown, counting, rest and manual/no-camera; Summary with personal best;
  History populated, empty, heatmap with chick badge and detail; Settings light and dark (tall
  viewport); and the counting guide illustration in dark theme. PNGs are recorded into
  `app/build/outputs/roborazzi/` and copied to `docs/screenshots/`; `20-widget-heatmap.png` is a
  direct widget renderer capture and the server dashboard is captured separately in headless
  Chromium (`16-server-dashboard.png`).
- **Robolectric UI flow tests (`FlowTest`, 18 tests):** onboarding gating and both opt-in
  outcomes; Home live values, heatmap and primary callbacks; workout zero-rep/disabled, paused,
  counting and rest-sheet control wiring; prepare countdown and skip; quick tap vs short hold for
  finishing a set and finish modal keep-going/hold-to-finish; Summary share/done; empty/populated
  History and heatmap with first-day emoji; History detail delete cancel/confirm; Settings
  segments, week-start selection, labeled switches, backup result dialog, guide/privacy/clear
  dialogs, server URL validation and empty-history disabled clear row; and the
  `WrongArchitectureScreen` mismatch explanation plus releases link. `WorkoutBackTest` drives
  AndroidX back dispatch while a workout is active: system Back opens the finish modal without
  finishing, quick taps do nothing and only the full hold ends the session.
  `GoogleDriveAuthFlowTest` (3 tests) covers consent resolution, cancellation and authorization
  failure.
- **Lite edition tests (`LiteEditionTest`, 3 tests in `src/testLite`):** manual-only onboarding copy
  and footer, settings with `manual counting` copy and no sensitivity/camera guide plus the
  `0.3.0-lite (3)` version row, and `WorkoutRoute` reporting camera inactive with no camera controls
  while manual `+1` still fires.
- **End-to-end wiring tests:** `AppIntegrationTest` drives the real `WattsApp` + `MainViewModel`
  + `AppContainer` (DataStore, Room, repositories) through onboarding → keep it local → get-ready
  countdown skip → manual workout → hold-to-finish set → rest → finish modal hold → Summary → Home
  stats → History → Settings opt-in toggle; then exports a real backup file, imports a backup with
  an older tracking date, clears history (resetting the start date and shared reps) and re-imports,
  asserting persistence and zero queued rows while opted out. `GlobalSyncIntegrationTest` drives
  the real opt-in pipeline against MockWebServer: an initial 503 keeps the queue row, the retry
  posts a byte-identical idempotent payload, success clears the queue, increments `sharedReps` and
  caches the snapshot; turning opt-in off removes an undelivered row and sends nothing afterwards;
  workouts saved while off create no queue row. `GoogleDriveIntegrationTest` drives Settings →
  Google Drive backup and restore through the real ViewModel and repository with a fake gateway,
  including JSON validation, confirmation cancel/confirm, tracking-date restore and no queued
  imports.
- **Server tests (`bun test`, 16 tests):** end-to-end over HTTP/SSE with temporary SQLite files:
  health/static routes, dashboard/fonts, CORS/OPTIONS/method/404 handling, contribution happy
  path and duplicate idempotency, UUID case normalisation and salted-hash storage, old-vs-today
  attribution, timestamp clamping, UTC rollover, validation matrix (400/413/415 + all field
  rules), count and rep rate limits, SSE initial/broadcast/multi-client/heartbeat, and SQLite
  persistence across reopen. `bun run typecheck` is clean.
- **Live smoke check:** the Bun server was started against a seeded throwaway database and
  exercised with curl (`/api/v1/health`, `/api/v1/global`, `/`) plus a headless Chromium capture
  of the dashboard (`EventSource` reached `live stream` and rendered the formatted total).
- **Lint & build:** `./gradlew :app:lintFullDebug :app:lintLiteDebug` (no errors),
  `:app:testFullDebugUnitTest`, `:app:testLiteDebugUnitTest`, `:app:assembleFullDebug`,
  `:app:assembleLiteDebug`, `:app:assembleFullRelease`, `:app:assembleLiteRelease` (signed locally
  with an untracked keystore; release R8 + resource shrinking). `bun test` and `bun run typecheck`
  in `server/`.

### 7.2 Manual verification checklist (device)

- Onboarding on fresh install → selecting "keep it local" results in zero network POSTs (server
  logs quiet); selecting "join" queues and delivers a contribution after a workout.
- Camera permission granted/denied/permanently denied paths; front camera preview shows face
  clearly; 5 slow push-ups count 5; quick jitter adds none; pause, resume, camera toggle, +1 manual.
- Get-ready countdown (3-2-1, auto-start and `start now` skip); 1.5 second hold-to-finish set
  (quick tap ignored, early release drains the fluid bloom and cancels, full hold logs); visible
  `stop` pill/system Back/rest finish open the modal, `keep going` preserves the session, quick
  finish tap ignored and the full hold saves.
- Multi-set flow: hold finish set → rest countdown → auto next set; +30 s; skip rest; finish during
  rest via modal hold.
- Kill app mid-workout (no partial workout saved); portrait lock confirmed; background/foreground
  pauses the camera pipeline and resumes into fresh calibration.
- Global counter updates live in two clients simultaneously; server stop → `OFFLINE` + cached
  value; server start → auto reconnect + queue drain.
- Theme crossfade, sliding segmented controls, animated switches, whole-number count-up and
  motion-blur readability, reduced-motion feel; week-start Sunday/Monday updates both heatmaps.
- Heatmap: 15-week grid, active intensity levels, today ring, rotated chick emoji on tracking day
  one, pre-tracking emptiness, active days/reps/best day stats, History list/heatmap switch.
- Widget: place the push-up heatmap widget, resize across wide/stacked/compact, tap to open app,
  verify counts/streak/grid/chick refresh after workout save/delete/import/clear in light and dark.
- No decorative line artwork anywhere; neon start button and minimal active-set controls render
  cleanly over camera and no-camera backgrounds.
- Backup export/import with the system document picker: JSON file content, import confirmation,
  invalid-file rejection, tracking date restore, clear-history reset of calendar and shared reps.
- Google Drive backup on a Play-services device after registering the Android OAuth client: first
  consent sheet, backup creating visible `wattsup-backup.json`, second backup updating in place,
  restore confirmation/cancel, tracking-date restore, no queued imports, revoked access message,
  and fallback behavior when Play services is unavailable.
- Reminders (toggle, permission request, time picker, notification on trigger, reboot), share
  sheet, delete workout, clear history, server URL validation.
- 320 dp / 360 dp / 430 dp widths, large font scale 1.3×, gesture navigation, dark and light.

### 7.3 Release checklist

1. Release candidate work stays on the `dev` branch; merge to `main` and tag only after sign-off.
   Bump `appVersionCode` / `appVersionName` in `app/build.gradle.kts`; the version row reads
   `BuildConfig.APP_VERSION_LABEL` per edition (`0.3.0 (3)` full, `0.3.0-lite (3)` lite).
2. Confirm the default server URL points at the deployed HTTPS endpoint
   (`https://wattsup.crqch.dev`) or override with `-PwattsupServerUrl=https://...`.
3. Run server `bun test`, `bunx tsc --noEmit`; deploy container with persistent volume.
4. Run `./gradlew clean :app:testFullDebugUnitTest :app:testLiteDebugUnitTest :app:lintFullDebug :app:lintLiteDebug :app:assembleFullRelease :app:assembleLiteRelease`.
   For Google Drive, register the Android OAuth clients for the release package and signing
   certificate as described in [`docs/GOOGLE_DRIVE.md`](docs/GOOGLE_DRIVE.md).
5. Sign with a private release keystore (never committed); verify both APK signatures, confirm the
   full APK is the unified bundle with every ABI and the lite APK has no `CAMERA` permission or
   native face-detector libraries, then install both on device.
6. Regenerate screenshots (`:app:recordRoborazziFullDebug --tests "com.wattsup.app.ui.ScreenshotTest"`),
   update `docs/screenshots/` and the widget renderer capture, then tag release and attach both
   APKs (full unified and lite) and the server image digest.
7. Confirm `PLAN.md`, `README.md` and app copy contain no third-party trademarks or references.

---

## 8. Out of scope for 0.3.0 / next ideas

- Heatmap achievement emojis beyond the first-day chick (milestone/time badges; model already
  supports a badge list), widgets for other stats or streak-only views.
- Google Fit / Health Connect export (v1 keeps sharing to the Android Sharesheet).
- iOS client, accounts, friend leaderboards, teams, custom daily goals, widgets.
- Share-image card rendering (v1 shares polished plain text through the system sheet).
- Server horizontal scaling (single Bun process + SQLite is intentional for a community counter;
  moving to Postgres/Redis later keeps the same API contract).
