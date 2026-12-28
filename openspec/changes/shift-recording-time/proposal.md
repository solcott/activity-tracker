# Proposal

## Why

A bike computer with a flat backup battery, or a dive computer left on home time, saves a recording at the wrong time. It lands on the wrong day and in the wrong week, isn't matched with the same activity from another device, and isn't grouped with the people who were there. The only way out today is to delete it.

## What Changes

- Edit activity lets the athlete move a recording to the right start time. The whole recording moves: its length, laps, charts, sets and track keep their places within it.
- The athlete picks the right date and time, or how far the clock was off, such as 7 hours.
- They can also correct the time zone alone, when the moment is right and the local time shown is wrong.
- The activity's page says to its athlete that its time was changed, and the recorded time can be restored.
- Its place in the profile, week, goals and club totals follows. Segment times don't change; the dates of its efforts do. Group matches are worked out again.
- On every platform, with the system's pickers on iOS.

Out of scope: changing how long a recording is (Trim does that); a clock that ran fast or slow; and shifting several activities at once.

## To settle in the design

- **Races and dated leaderboards:** a race's results count efforts started inside its window, so a typed time could put an old ride in a race. Decide whether a moved recording may enter race results at all. Period leaderboards, Mayors and personal records need the same decision.
- **Goals:** whether a moved recording may meet a goal it would otherwise have missed, as a corrected manual entry does.
- **Limits:** not into the future, and whether there is a largest shift.
- **Who sees that it was moved,** and where the recorded start is kept. With a hidden Start time, neither the old time nor the shift may show in a wider tier.
- **Combined activities:** moving a member rebuilds the combined activity, which is also how two devices with different clocks would be lined up. Decide whether a combined activity itself can be moved.
- **Importing the file again:** it must still be recognized as the same recording though the times no longer overlap.
- **Exports:** whether a rebuilt file holds the corrected time. The original file stays as imported.
- **Several dives from one logbook** are usually all off by the same amount. If one at a time is too slow, a batch shift is a change of its own.

A UI design round is due when the design and specs are written.

## Capabilities

### New Capabilities
- `feed/time-correction`: moving a recorded activity to the right start time or time zone, what moves with it, how it is marked and undone, and what it may not affect.

### Modified Capabilities
- `feed/activity-visibility`: Edit activity's About it card offers When on a recording.
- `feed/import-duplicates`: a moved recording is recognized when its file is imported again.
- `feed/combined-activities`: moving a member rebuilds the combined activity.
- `feed/detail-visibility`: where the recorded start is kept.
- `segments/segment-efforts`: an effort's date follows the activity.
- `segments/race-boards`: whether a moved recording counts.
- `feed/activity-export`: which start a rebuilt file holds.

## Impact

- **Needs:** `edit-manual-entries` (the When strip and the time picker) and `correct-recordings` (how a correction is marked and restored).
- **Shared code:** `feature/edit`, `app/common`, `core/data-activity`, `core/activityfile` (export), `app/fixtures`, strings.
- **iOS:** `EditActivityView`.
- **Lexicons:** probably a field for the recorded start, in the Start time category. Streams and segment tracks count seconds from the start, so their times needn't be rewritten.
- **AppView:** efforts, records, Mayors, group pairs, club event links, goals and club stats must all follow a changed start. Privacy: a moved start is never served more widely than Start time allows.
