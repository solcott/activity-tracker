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

## Capabilities

### New Capabilities
- `goals/goal-marks`: mark subjects, how each is met and measured, and what each viewer is served.

### Modified Capabilities
- `goals/goal-records`: the mark kind.
- `goals/goals-page`: the Marks card, a mark's page, and the new goal form for marks.

## Impact

- **Lexicons:** the mark fields on `goal.goal` and their views.
- **AppView:** reads segment efforts, threshold history and best efforts per viewer.
- **Client:** the Marks card, a mark's page and the form, on Compose and iOS.
- **Sketches:** the Marks card in `.impeccable/mocks/decision/goals-page-v2.html`.
