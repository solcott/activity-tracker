# Proposal

## Why

Some goals aren't totals: beating a time on a local segment, reaching an FTP, or running a pace over a distance. These goals read data that each has its own privacy rules (segment efforts, training thresholds, pace and speed streams), so they come apart from `add-goals`, which they build on.

## What Changes

- **A new goal kind, mark**, with three subjects:
  - a segment time: met by an effort at or under the target;
  - an FTP: met when the athlete's threshold history reaches the target;
  - a pace over a distance: met by an activity whose best effort over that distance is at or under the target.

  Each subject has an optional date to reach it by.
- **Progress** is the current best against the target ("Best 4:05 · 5 s to go").
- **Privacy:** another viewer sees the current value only at the narrowest of the goal's visibility and its source's:
  - segment efforts as the segment efforts spec serves them;
  - FTP at the threshold detail's visibility;
  - pace at the activity's Pace/Speed category.

  A viewer who may not see the source sees the goal without a current value.
- **The Goals page** gains a Marks card, and a mark's page shows its attempts over time against the target.
- **Say when it's met** extends to segment time and distance time marks: the activity that beat it says "Segment time goal met", naming no segment or time. FTP has no activity to mark.
- **The Segment page** offers Set a time goal under the athlete's efforts, or shows their goal for that segment.

## Capabilities

### New Capabilities
- `goals/goal-marks`: mark subjects, how each is met and measured, and what each viewer is served.

### Modified Capabilities
- `goals/goal-records`: the mark kind.
- `goals/goals-page`: the Marks card, a mark's page, the new goal form for marks, and the feed's goal tiles.
- `goals/goal-met-marks`: marks for segment time and distance time goals.
- `segments/segment-page`: Set a time goal.

## Impact

- **Lexicons:** the mark fields on `goal.goal` and its views, and `bestEfforts` on `feed.activity` and `feed.activityDetails` in the Pace/Speed category.
- **Client:** works out each activity's best efforts over the standard distances when it records, imports, combines or trims one. Activities saved before this have none.
- **AppView:** indexes the FTP entries of every tier's private details, a new kind of stored private data, used only for FTP marks. Indexes best efforts by origin, and reads segment efforts, FTP entries and best efforts per viewer.
- **Client screens:** the Marks card, a mark's page, the form and the feed tiles, on Compose and iOS.
- **Sketches:** the Marks card in `.impeccable/mocks/decision/goals-page-v2.html`.
