# Privacy, in plain words

WATTS up is built so you never have to trade your data for a push-up counter. This page describes
what the app does with information in the shipped open-source code. If you run your own server,
that server's operator is responsible for its logs and hosting environment.

## What stays on your phone

- **Camera frames.** The front camera is read only while a workout screen is open and the camera
  is switched on. ML Kit Face Detection runs entirely on-device. Frames are closed as soon as each
  detection finishes and are never written to storage, uploaded or shared.
- **Face measurements.** Only a derived `faceScale` number (relative bounding-box size) is passed
  to the rep counter in memory. It disappears when the set ends.
- **Workouts, streaks and stats.** Saved workouts, set breakdowns, today/week/month/all-time totals,
  streak days and the 7-day chart live in a private Room database on your phone.
- **Settings and reminders.** Theme, sensitivity, reminder time and your opt-in choice live in
  Android DataStore. Reminders are scheduled locally with AlarmManager and shown by the app itself.
- **Your queued contributions.** If you opt in, a finished workout's contribution waits in a local
  queue until the server acknowledges it. Turning opt-in off deletes that queue immediately.

There are no accounts, names, email addresses, phone numbers, contacts, location access, advertising
IDs, analytics SDKs, crash reporters or third-party trackers in the app. The only network code talks
to the one global counter server you configure (the built-in default is a local development
address for the Android emulator).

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
- **Settings → Data → Clear local history:** deletes every saved workout on the phone, resets your
  stats and removes any unsent queue rows. Accepted contributions stay in the global total.
- **History → workout detail → Delete:** removes that workout and any unsent queue row for it.
- **Settings → Global count → Connection:** point the app at your own watts up server. Changing the
  server clears the cached global count and reconnects the stream. Saving a server URL is validated
  as `http://` or `https://`; use HTTPS in production.

## Permissions

| Permission | Why |
| --- | --- |
| `CAMERA` | Optional hands-free counting with the front camera. Deny it and the workout screen remains fully usable with the manual `+1` button. |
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
