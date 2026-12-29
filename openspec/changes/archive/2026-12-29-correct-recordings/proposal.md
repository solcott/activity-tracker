# Proposal

## Why

A watch guesses the distance of a treadmill run, and a gym machine's calories or an indoor ride's distance may never reach the file. Outdoors, a ride recorded without a heart rate strap or power meter has gaps its athlete could fill from another device. The athlete knows the right figure and can't enter it, so their totals and goals stay wrong.

## What Changes

- **Any recording:** Edit activity lets the athlete fill in figures its device didn't record: elevation gain, temperature, average and max heart rate, average power and calories. This holds with or without GPS.
- **A recording with no GPS track:** the athlete can also correct its distance. Pace and average speed follow.
- A figure the device recorded stays as it is, except that distance.
- With GPS, distance and speed stay locked, since segment efforts and leaderboards come from the same track. Moving and elapsed time stay locked on every recording.
- The page says which figures were edited or added. A corrected distance keeps the recorded one, which can be restored. A filled-in figure can be changed or cleared.
- On every platform, with the native form on iOS.

Out of scope: editing charts point by point; the start time (`shift-recording-time`); pool swims' lengths (`correct-pool-lengths`); and dives (`complete-recorded-dives`).

## Settled in the design

- **Layout:** the Figures strip manual entries have, with only the fields that can change.
- **What can be replaced:** distance alone, on a recording with no track, pool lengths or second leg. Everything else only fills a gap, and a recorded 0 is a gap.
- **Unread is not missing:** when the stored data can't be read, the strip says so and doesn't open.
- **Marks:** a list of the typed figures, stored with each figure, and the recorded distance. Whoever sees a figure sees that it was typed.
- **Charts, laps and best efforts** are rescaled with a corrected distance, so it can meet a distance time goal.
- **Trim** keeps what was typed. **Combining** prefers a recorded figure over an added one.
- **Exports:** rebuilt files hold the typed figures. The original stays as imported.
- **Elevation:** typed only, not worked out from terrain.

## Capabilities

### New Capabilities
- `feed/figure-corrections`: which figures of a recorded activity its athlete may correct or fill in, how a correction is marked and undone, and what follows it.

### Modified Capabilities
- `feed/activity-visibility`: Edit activity's About it card offers the figures.
- `feed/activity-trim`: a trim keeps what was typed.
- `feed/combined-activities`: a rebuild keeps what was typed.
- `feed/detail-visibility`: where a correction's recorded figure is stored.
- `feed/activity-export`: which figures a rebuilt file holds.
- `feed/import-duplicates`: a corrected activity is still recognized when its file is imported again.
- `goals/goal-marks`: best efforts follow a corrected distance.

## Impact

- **Needs:** `edit-manual-entries`, whose figures form it reuses.
- **Shared code:** `feature/edit`, `app/common`, `core/data-activity` (the edit, trim, combine), `core/activityfile` (export), `app/fixtures`, strings.
- **Lexicons:** `typedFigures` on `feed.activity` and `feed.activityDetails`, and `recordedDistance` on `feed.activity`, with the Kotlin mirror and AppView.
- **AppView:** goals, club stats and gear use follow the typed figures. Segment leaderboards don't change: they rank GPS tracks only.
