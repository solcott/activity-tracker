# Proposal

## Why

A watch guesses the distance of a treadmill run, and a gym machine's calories or an indoor ride's distance may never reach the file. Outdoors, a ride recorded without a heart rate strap or power meter has gaps its athlete could fill from another device. The athlete knows the right figure and can't enter it, so their totals and goals stay wrong.

## What Changes

- **Any recording:** Edit activity lets the athlete fill in figures its device didn't record: elevation gain, average and max heart rate, average power and calories. This holds with or without GPS.
- **A recording with no GPS track:** the athlete can also correct its distance. Pace and average speed follow.
- A figure the device recorded stays as it is, except that distance.
- With GPS, distance and speed stay locked, since segment efforts and leaderboards come from the same track. Moving and elapsed time stay locked on every recording.
- A corrected distance says it was edited, and the recorded one can be restored. A filled-in figure can be changed or cleared.
- On every platform, with the native form on iOS.

Out of scope: editing charts point by point; the start time (`shift-recording-time`); pool swims' lengths (`correct-pool-lengths`); and dives (`complete-recorded-dives`).

## To settle in the design

- **Which figures may be overridden:** this proposal lets only distance replace a recorded value, and everything else only fill a gap. Confirm that before writing the specs.
- **Telling a gap from a hidden or unread value:** a figure must never be offered as missing because it couldn't be loaded.
- **Telling a filled-in figure from a recorded one later,** so it stays editable and a recorded one doesn't become so.
- **Elevation on a GPS recording:** a track with no altitude has no gain. Decide whether a typed one is enough or the app should work it out from terrain.
- **The distance stream:** scaling it to the corrected total keeps the charts, laps and best efforts in step with the page. Decide between that and changing the total alone. Best efforts count toward distance time goals, so scaling lets a typed figure meet one.
- **Where the recorded figure and the "edited" mark are kept,** and whether other viewers see the mark. Both probably need a new record field, placed in the figure's own detail category.
- **Later rewrites:** a trim or a rebuilt combined activity must keep what was typed, as `setsEdited` does for sets. Combining with a recording that has the missing figure needs a rule for which one wins.
- **Exports:** whether a rebuilt FIT file holds the typed figures. The original file stays as imported.
- What counts as no GPS when a recording has only a few positions.

A UI design round is due when the design and specs are written.

## Capabilities

### New Capabilities
- `feed/figure-corrections`: which figures of a recorded activity its athlete may correct or fill in, how a correction is marked and undone, and what follows it.

### Modified Capabilities
- `feed/activity-visibility`: Edit activity's About it card offers the figures.
- `feed/activity-trim`: a trim keeps what was typed.
- `feed/combined-activities`: a rebuild keeps what was typed.
- `feed/detail-visibility`: where a correction's recorded figure is stored.
- `feed/activity-export`: which figures a rebuilt file holds.

## Impact

- **Needs:** `edit-manual-entries`, whose figures form it reuses.
- **Shared code:** `feature/edit`, `app/common`, `core/data-activity` (the edit, trim, combine), `core/activityfile` (export), `app/fixtures`, strings.
- **Lexicons:** probably a new field on `feed.activity` and `feed.activityDetails`, with the Kotlin mirror and AppView.
- **AppView:** goals, club stats and gear use follow the typed figures. Segment leaderboards don't change: they rank GPS tracks only.
