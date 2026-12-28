# Proposal

## Why

A watch guesses the distance of a treadmill run, and a gym machine's calories or an indoor ride's distance may never reach the file. The athlete knows the right figure and can't enter it, so their totals and goals stay wrong.

## What Changes

- Edit activity lets the athlete correct the distance of a recording with no GPS track, and fill in figures its device didn't record: elevation gain, average and max heart rate, average power and calories.
- Pace and average speed follow the corrected distance.
- A corrected figure says it was edited, and the recorded one can be restored.
- A distance measured by GPS, and the speed that comes from it, stay locked, as does the start time.
- On every platform, with the native form on iOS.

Out of scope: editing charts point by point; shifting the time of a recording whose device had the wrong clock, which moves segment efforts and group matches and needs a change of its own; and recorded dives.

## To settle in the design

- **Which figures may be overridden:** this proposal lets only distance replace a recorded value, and everything else only fill a gap. Confirm that before writing the specs.
- **The distance stream:** scaling it to the corrected total keeps the charts, laps and best efforts in step with the page. Decide between that and changing the total alone. Best efforts count toward distance time goals, so scaling lets a typed figure meet one.
- **Where the recorded figure and the "edited" mark are kept,** and whether other viewers see the mark. Both probably need a new record field, placed in the figure's own detail category.
- **Later rewrites:** a trim or a rebuilt combined activity must keep a correction, as `setsEdited` does for sets.
- **Exports:** whether a rebuilt FIT file holds the corrected distance. The original file stays as imported.
- What counts as no GPS when a recording has only a few positions.

A UI design round is due when the design and specs are written.

## Capabilities

### New Capabilities
- `feed/figure-corrections`: which figures of a recorded activity its athlete may correct or fill in, how a correction is marked and undone, and what follows it.

### Modified Capabilities
- `feed/activity-visibility`: Edit activity's About it card offers the figures.
- `feed/activity-trim`: a trim keeps a correction.
- `feed/combined-activities`: a rebuild keeps a correction.
- `feed/detail-visibility`: where a correction's recorded figure is stored.
- `feed/activity-export`: which distance a rebuilt file holds.

## Impact

- **Needs:** `edit-manual-entries`, whose figures form it reuses.
- **Shared code:** `feature/edit`, `app/common`, `core/data-activity` (the edit, trim, combine), `core/activityfile` (export), `app/fixtures`, strings.
- **Lexicons:** probably a new field on `feed.activity` and `feed.activityDetails`, with the Kotlin mirror and AppView.
- **AppView:** goals, club stats and gear use follow the corrected distance. Segment leaderboards don't change: they rank GPS tracks only.
