# Proposal

## Why

A bike computer with a flat backup battery, or a dive computer left on home time, saves a recording at the wrong time. It lands on the wrong day and in the wrong week, isn't matched with the same activity from another device, and isn't grouped with the people who were there. The only way out today is to delete it.

## What Changes

- Edit activity lets the athlete move a recording to the right start time. The whole recording moves: its length, laps, charts, sets and track keep their places within it.
- The athlete picks the right date and time, or how far the clock was off, such as 7 hours.
- They can also correct the time zone, keeping either the moment or the time on the clock.
- The activity's page says that its time was edited, to whoever sees the start time, and the recorded time can be restored.
- Its place in the profile, week, goals and club totals follows. Segment times don't change; the dates of its efforts do. Group matches are worked out again.
- A moved recording never counts as a race finish, and its athlete is told why.
- On every platform, with the system's pickers on iOS.

Out of scope: changing how long a recording is (Trim does that); a clock that ran fast or slow; and shifting several activities at once.

## Settled in the design

- **Layout:** the When strip that manual entries have, chosen from three.
- **Races and dated leaderboards:** never a race finish. Weekly and monthly leaderboards, Mayors and personal records count it on its new date.
- **Goals:** they follow, as for a corrected manual entry.
- **Limits:** it must have ended by now. There is no largest shift.
- **Who sees that it was moved:** whoever sees the start time. The recorded start is kept with it, in the same category.
- **Combined activities:** a member is moved and the combined activity rebuilt; the combined activity itself isn't moved.
- **Importing the file again:** it is compared with the recorded start, for exact copies only.
- **Exports:** a rebuilt file holds the corrected time; the original stays as imported.
- **Several dives from one logbook:** one at a time. A batch move would be a change of its own.

## Capabilities

### New Capabilities
- `feed/time-correction`: moving a recorded activity to the right start time or time zone, what moves with it, how it is marked and undone, and what it may not affect.

### Modified Capabilities
- `feed/activity-visibility`: Edit activity's About it card offers When on a recording.
- `feed/activity-trim`: a trim keeps the correction.
- `feed/formy-activities`: another app's copy of a moved activity stays hidden.
- `feed/import-duplicates`: a moved recording is recognized when its file is imported again.
- `feed/combined-activities`: moving a member rebuilds the combined activity.
- `feed/detail-visibility`: where the recorded start is kept.
- `segments/segment-efforts`: an effort's date follows the activity.
- `segments/race-boards`: whether a moved recording counts.
- `feed/activity-export`: which start a rebuilt file holds.

## Impact

- **Needs:** `edit-manual-entries` (the When strip and the time picker) and `correct-recordings` (how a correction is marked and restored).
- **Shared code:** `feature/edit`, `app/common`, `core/data-activity`, `feature/record` (its zone search moves to `app/common`), the race board's screen, `app/fixtures`, strings.
- **iOS:** `EditActivityView`.
- **Lexicons:** `recordedStart` on `feed.activity` and `feed.activityDetails`, in the Start time category. Streams and segment tracks count seconds from the start, so their times aren't rewritten.
- **AppView:** efforts, records, Mayors, group pairs, club event links, goals and club stats must all follow a changed start. Privacy: a moved start is never served more widely than Start time allows.
