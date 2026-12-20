# Achievements, profile and streak freeze

The former History destination is now the **profile** hub opened from the single Home profile
button. It combines the optional name + avatar header (set during onboarding or edited later),
current-streak/total-reps/active-days stats, and three tabs: `achievements`, `history`, and
`progress`.

## Achievements

The achievements tab is a flat list calculated purely from local workout history by
`AchievementCalculator`:

- **Progressive cards** show checkmarks with relative counts and a progress bar:
  - `streak` — tiers at 2, 7, 14, 30, 100, 250 and 500 days, showing the current streak, personal
    best (used for attained tiers), the next goal and a `streak freeze` entry point.
  - `reps in a day` — tiers at 10, 25, 50, 100 and 200 reps, showing today, best day and next goal.
  - `lifetime reps` — tiers at 100, 500, 1,000, 5,000 and 10,000 reps with checkpoints.
- **Individual badges** show a ghosted locked state or the unlocked emoji, date and a `×N` count
  for repeatable events (personal-best and best-day records, comebacks, double/triple sessions,
  strong finishes, even splits, climbing sets, time/calendar events, weekly/monthly consistency,
  and first shared contributions). One-time milestones include day one, first rep, set of ten/twenty,
  century days and shared-world milestones.
- **Hidden easter eggs** are masked as `hidden achievement` until unlocked: early bird, night owl,
  dawn and dusk, weekend double, leap day, fresh start, anniversary, even split and climbing.
- Unlock events produce heatmap badges (highest-priority badge per date, with day one kept on the
  first tracked day) and day-drawer achievement rows.

## Streak freeze

The Room table `streak_freezes` (database version 2, migration 1 → 2 creates it) stores
`id`, `startDate`, `endDate`, an optional private `reason` and `createdAt`.

- The streak card opens a bottom sheet listing unfrozen missed-day gaps (between active/frozen days
  and a trailing gap up to yesterday) and the private freeze log.
- Freezing a gap opens a dialog with an optional reason. Freezes count as effective streak days in
  `DashboardCalculator`, `HeatmapCalculator` and `AchievementCalculator` but never add reps, active
  days or workout logs. Reasons appear only in the user's freeze log.
- Clearing local history clears freezes; backup import/restore also clears local freezes because
  it replaces history.

## Celebrations

`MainViewModel` compares newly calculated unlock keys against the locally persisted seen-key set
after each finished workout or added freeze, marking them seen and queueing an
`AchievementCelebration`. The primary unlock is shown in `AchievementCelebrationOverlay` with a
finite burst/pop animation; major milestones (100/250/500-day streaks, 100/200-rep days,
5,000/10,000 lifetime reps, etc.) get a longer rare burst, rays and a rolling milestone number.
Other unlocks from the same workout are listed underneath in an `ALSO UNLOCKED` strip. Existing
unlocks are seeded once so upgrades do not replay historical popups.

## Profile defaults

Onboarding page 4 (`04 / 04`) optionally collects a name and one of eight emoji avatars. Skipping
or leaving fields blank generates a motivating fallback (for example `Native Pusher`, `Chad`,
`Rep Machine`) persisted in DataStore; the profile header's `edit` action lets the user change
both later.
