# Achievements, profile and streak freeze

The former History destination is now the **profile** hub opened from the single Home profile
button. It combines the optional name + profile-photo header (set during onboarding or edited
later), the current-streak/total-reps/active-days stats, and three tabs: `achievements`,
`history`, and `progress`. The achievements tab opens with `earned X out of Y available` in
lowercase Plus Jakarta Sans, with the X and Y numbers highlighted in neon (dark theme) or ink
(light theme) instead of the muted sentence colour (no top-bar or monospaced `EARNED` label). Scrolling and the
active tab live in a `ProfileUiState`
owned above the navigation destination so opening a session detail and returning does not reset
the scroll position. Tapping today's push-ups card on Home opens the profile on `history`; tapping
the `your progress` card header opens it on `progress`; the profile button opens `achievements`.

A branded startup loading screen — the one-line `watts` wordmark whose up-arrow badge fills
bottom-up in neon (no extra copy) — with a minimum 700 ms dwell waits for settings, workouts,
freezes, dashboard, global cache and the initial achievement/heatmap math (all off the main
thread), then fades into Home or Onboarding so launch count-up animations never compete with
startup work. Profile tabs can be dragged horizontally
(`achievements` ↔ `history` ↔ `progress`): content follows the finger with selector-matched
velocity blur/stretch, resists at the edges, snaps back below threshold, and slides out/in when
switching tabs. Tapping the segmented selector uses the same slide-in plus velocity-blur transition
from the matching side.
Picked profile photos open a circular crop editor with pinch-zoom and drag framing, then export a
512px square JPEG. Decoded profile photos stay in a small in-memory cache so returning from a
session detail renders the picture immediately instead of flashing the placeholder monogram. The heatmap grid initialises
its horizontal scroll at the newest week, so Home opens with today already centred instead of
flashing from the right edge. Compatible APK architectures are cached per install so launch skips
the archive scan.

## Achievements

The achievements tab is a flat list calculated purely from local workout history by
`AchievementCalculator`. Earned entries (progressive cards with at least one checkpoint plus
unlocked badges and hidden eggs) are sorted before all remaining entries.

- **Progressive cards** pair one supporting stat with the next target above a single connected
  milestone rail. Earned milestones are filled volt check nodes, the next target is an ink ring,
  and later milestones sit quietly in `surfaceAlt`; a separate progress bar is no longer needed.
  - `streak` — tiers at 2, 7, 14, 30, 100, 250 and 500 days, showing the personal best (the live
    current streak lives in the stats strip) and next goal.
  - `reps in a day` — tiers at 10, 25, 50, 100 and 200 reps, showing today, best day and next goal.
  - `lifetime reps` — tiers at 100, 500, 1,000, 5,000 and 10,000 reps, showing checkpoints earned
    (`N/5`) and the next goal.
- **Individual badges** show a quiet locked row (dimmed emoji tile, muted title, lock icon) or a
  compact earned row with a tinted emoji tile, description, date, and a volt check (or `×N` pill
  for repeatable events: personal-best and best-day records, comebacks, double/triple sessions,
  strong finishes, even splits, climbing sets, time/calendar events, weekly/monthly consistency,
  and first shared contributions). One-time milestones include day one, first rep, set of
  ten/twenty, century days and shared-world milestones. Only major earned badges keep a volt border.
- **Hidden easter eggs** are masked as `hidden achievement` until unlocked: early bird, night owl,
  dawn and dusk, weekend double, leap day, fresh start, anniversary, even split and climbing.
- The list opens with `earned X out of Y available`; locked entries sit under a matching lowercase
  `locked` heading. Tracks, earned badges and locked badges are separated into clear groups so
  earned badges start sooner and the list scans in three passes. Earned cards get press-scale
  feedback, while locked rows stay compact and recede. The streak statistic and streak card use
  the same `Whatshot` flame icon as the heatmap header. Opening
  Profile uses one shared reveal timeline and static stat numbers so it opens without constructing
  dozens of per-card animations or rolling text measurers. Day One is deduplicated across
  entries/unlocks/heatmap pins and links to the first session of the first day. Horizontal swipes
  on the profile tab content move between the three tabs.
- **Associated sessions:** every unlock records the workout session(s) that produced it, plus the
  milestone title for progressive checkpoints. Tapping an unlocked achievement with exactly one
  associated session navigates straight to that workout; with several sessions it opens a bottom
  sheet listing every producing workout with its date, milestone, reps, sets and duration, and each
  row opens that workout. Locked achievements are not tappable. The workout detail screen shows an
  `ACHIEVEMENTS EARNED` section listing every badge and progressive milestone produced by that
  session, with major tiers highlighted.
- Unlock events produce heatmap badges (highest-priority badge per date, with day one kept on the
  first tracked day). The day drawer lists *all* achievements earned that date under
  `ACHIEVEMENTS EARNED`, collapsing duplicate repeatable rows, and shows both name and unlock
  description (for example `hundred club` — `100+ reps in one day`). Its workout log cards open
  the corresponding session detail and dismiss the drawer.

## Streak freeze

The Room table `streak_freezes` (database version 2, migration 1 → 2 creates it) stores
`id`, `startDate`, `endDate`, an optional private `reason` and `createdAt`.

- The streak card only shows a conversational **restore your streak** callout when
  `StreakCalculator.missedDayGaps` finds unfrozen missed days (gaps between active/frozen days or
  a trailing gap up to yesterday). When there are no missed days nothing is shown.
- The callout names the missed date(s) and explains that restoring keeps the streak alive without
  adding reps and that the reason stays private. It opens a bottom sheet listing missed-day gaps
  and the private restore log.
- Restoring a gap opens a bottom drawer with an optional reason. Frozen days count as effective streak
  days in `DashboardCalculator`, `HeatmapCalculator` and `AchievementCalculator` but never add
  reps, active days or workout logs. Reasons appear only in the user's private log.
- Clearing local history clears freezes; backup import/restore also clears local freezes because
  it replaces history.

## Celebrations

`MainViewModel` compares newly calculated unlock keys against the locally persisted seen-key set
after each finished workout or added freeze, marking them seen and queueing one
`AchievementCelebration` per unlock. Queued celebrations play back-to-back, one animation per
achievement (never combined), but never auto-dismiss: the finite entrance settles and holds until
the user taps `accept` (or `accept & next` when more unlocks are queued).

`AchievementCelebrationOverlay` plays a restrained, app-native medallion sequence on a deep ink
field: a soft radial volt bloom, fine concentric hairlines, one quiet hairline ripple carrying the
badge landing outward, a spring-settled badge with a subtle tilt, the milestone number rolling in
the app's odometer style, and staggered copy plus the accept pill. Major milestones
(100/250/500-day streaks, 100/200-rep days, 5,000/10,000 lifetime reps, etc.) run slightly longer
with a second ripple. It respects the system animator scale: with animations off it snaps to the
settled frame. Existing unlocks are seeded once off the main thread so upgrades do not replay old
popups.

## Profile defaults and photos

Onboarding page 4 (`04 / 04`) optionally collects a name and a profile photo through the native
photo picker. Picked images are copied and downscaled into private app storage
(`ProfilePhotoStore`); without a photo the header shows a clean initial-letter avatar. Skipping the
step or leaving the name blank generates a neutral fallback (`Alex`, `Jordan`, `Sam`, `Riley`, …)
persisted in DataStore; legacy auto-generated 0.4.1 names are refreshed on upgrade without blocking
the first Home frame. Pressing the profile picture itself (or its camera badge) opens the picker in
both onboarding and the edit-profile sheet; a small X badge removes an existing photo. The profile
header's avatar pencil badge and `edit` action open the edit sheet.
