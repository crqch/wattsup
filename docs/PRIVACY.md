# Privacy, in plain words

WATTS up is built so you never have to trade your data for a push-up counter. This page describes
what the app does with information in the shipped open-source code. If you run your own server,
that server's operator is responsible for its logs and hosting environment.

WATTS up ships in two editions built from the same codebase. The **full** edition uses the optional
front camera for hands-free counting. The **lite** edition has manual `+1` counting only: it
contains no camera code or ML Kit Face Detection, does not request the `CAMERA` permission and is
suitable for low-end or camera-free devices. Everything else in this policy applies to both.

## What stays on your phone

- **Camera frames (full edition only).** The front camera is read only while a workout screen is
  open and the camera is switched on. ML Kit Face Detection runs entirely on-device. Frames are
  closed as soon as each detection finishes and are never written to storage, uploaded or shared.
  The lite edition never accesses the camera.
- **Face measurements.** Only a derived `faceScale` number (relative bounding-box size) is passed
  to the rep counter in memory. It disappears when the set ends.
- **Workouts, streaks and stats.** Saved workouts, set breakdowns, today/week/month/all-time totals,
  streak days, the 7-day chart and the push-up heatmaps live in a private Room database on your
  phone. The heatmaps use a local tracking start date (today on a fresh install, or your earliest
  saved workout when upgrading from an older build), so days before tracking began stay empty. The
  optional home-screen heatmap widget reads the same local database to draw your recent activity
  grid and does not make network requests.
- **Settings and reminders.** Theme, sensitivity, week start (Sunday or Monday), reminder time, the
  tracking start date, your local shared-reps count, the cached global snapshot and your opt-in
  choice live in Android DataStore. Reminders are scheduled locally with AlarmManager and shown by
  the app itself.
- **Your queued contributions.** If you opt in, a finished workout's contribution waits in a local
  queue until the server acknowledges it. Turning opt-in off deletes that queue immediately.
- **Backups you export.** Export data writes a plain-text JSON file containing your workouts and
  the tracking start date to a document you choose with Android's file picker. The file does not
  contain your install ID, opt-in choice, theme, reminders, server URL or shared-reps counter. It is
  not encrypted, so store or share it like any other personal fitness record. Nothing is uploaded by
  the app as part of export.

There are no watts up accounts, names, email addresses, phone numbers, contacts, location access,
advertising IDs, analytics SDKs, crash reporters or third-party trackers in the app. The network
code talks only to the global counter server you configure (new installs default to the community
instance at `https://wattsup.crqch.dev`) and, if you explicitly use Google Drive backup, Google's
OAuth and Drive APIs.

## Google Drive backup, only when you tap

- **What happens:** Settings → Google Drive → `back up to google drive` or
  `restore from google drive` opens Google's on-device account chooser and consent through Google
  Play services. No watts up server is involved.
- **What Google receives:** the OAuth request for
  `https://www.googleapis.com/auth/drive.file`, then the JSON backup file when you back up or the
  request to read that file when you restore. This scope only covers files watts up creates or you
  open with it; it does not grant access to the rest of your Drive.
- **What watts up stores:** nothing about your Google account. Access tokens are short lived and
  handled by Google Play services in memory, never written to watts up's database or DataStore.
- **What is in the file:** the same workouts and tracking start date as local export data. No
  install ID, opt-in choice, shared-reps counter, theme, reminders or server URL are included.
- **Your control:** you can skip Drive entirely or revoke watts up's access in your Google Account
  permissions. A backup is a visible `wattsup-backup.json` in your Drive, protected by your Google
  account, and is not separately encrypted by watts up. Restoring replaces local history only after
  you confirm; imported workouts are never sent to the global counter.

## What leaves your phone, only if you opt in

When **share my reps** is on (chosen explicitly during onboarding or in Settings), the app sends
one small JSON request per finished workout to:

```
POST <your server>/api/v1/contributions
Content-Type: application/json

{
  "deviceId": "<random UUID created on first launch>",
  "workoutId": "<random UUID for this workout>",
  "reps": 28,
  "completedAt": "2026-12-18T16:17:00Z"
}
```

That is the whole payload. No camera frames, face data, per-set details, duration, streak, history,
notes, location or personal details are included. The install ID is a random UUID with no link to
an account or hardware identifier; the server hashes it with a configurable pepper before storing it
and uses that hash only for duplicate-safe counting and abuse limits.

While you keep the app open (or bring it to the foreground later), it also reads the public,
aggregate-only stream at `GET <your server>/api/v1/stream`:

```
event: snapshot
data: {"total":9727929,"today":12480,"workoutsToday":612,"updatedAt":1766074680000}
```

Those four numbers are the only thing the stream carries. Reading the global counter is public and
works whether or not you share.

## What the server stores

- `workout_id` (unique, for idempotent retries)
- salted hash of the install ID (for rate limiting; no raw install ID, IP address or user agent is
  stored in the database)
- `reps`
- `completed_at` (clamped to server time if more than 5 minutes in the future or 7 days old)
- `created_at` (server receipt time)

The server returns aggregate totals. There is no per-device history endpoint and no way to look up
an individual's workouts. Standard web-server access logs at your hosting provider may contain IP
addresses and request metadata; that is outside the app's database and under the operator's control.

## Your controls

- **Onboarding:** nothing is preselected. "keep it local" sends no contributions ever; "join the
  global count" turns sharing on. You can choose again in Settings.
- **Settings → Global count → Share my reps:** turning this off deletes any queued unsent
  contributions and stops all future contribution requests. Reps the server already accepted cannot
  be un-counted, because the server keeps only anonymous totals.
- **Settings → Data → Export data:** saves a JSON backup of every workout plus the tracking start
  date to a location you choose. Using the Android share sheet after export is your choice; the app
  itself does not send the file anywhere.
- **Settings → Data → Import data:** after you pick a backup file and confirm, the app validates it,
  replaces local workouts with the backup, clears unsent queue rows and restores the backup's
  tracking start date so the heatmap stays consistent with the backup. Imported workouts are never
  sent to the global counter, and your theme, reminders, server URL, install ID, opt-in choice and
  current local shared-reps counter stay as they are on this device.
- **Settings → Data → Clear local history:** deletes every saved workout on the phone, resets your
  stats, clears unsent queue rows, returns the local shared-reps counter to zero and restarts the
  tracking window today. A backup exported after this reset carries today as its start date.
  Contributions already accepted by the server stay in the global total.
- **History → workout detail → Delete:** removes that workout and any unsent queue row for it.
- **Settings → Global count → Connection:** point the app at your own watts up server (for example a
  local development server). Changing the server clears the cached global count and reconnects the
  stream. Saving a server URL is validated as `http://` or `https://`; use HTTPS in production.
  Requests go to the configured host, whose operator is responsible for its own access logs.

## Permissions

| Permission | Why |
| --- | --- |
| `CAMERA` | Full edition only: optional hands-free counting with the front camera. Deny it and the workout screen remains fully usable with the manual `+1` button. The lite edition does not declare this permission. |
| `POST_NOTIFICATIONS` | Optional daily reminder. Requested only when you turn on "daily nudge" on Android 13+. |
| `INTERNET` | Reading the live global counter and, only when opted in, sending contribution totals. |
| `RECEIVE_BOOT_COMPLETED` | Restores your chosen daily reminder after a phone restart. |
| `VIBRATE` | Light haptic tick when a rep is counted. |

## Children and health data

WATTS up is a general-audience fitness utility. It does not provide medical advice, does not diagnose
or treat any condition, and does not collect health records. Workout statistics are self-reported
push-up counts.

## Contact and changes

This is an open-source project: open an issue in the repository to ask a question or suggest a
clarification. Material changes to this document will be made in the same repository history.
