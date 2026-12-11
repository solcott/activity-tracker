# Design

## Context

See proposal.md for why. What exists today:

- **Goals.** `goal.goal` is indexed by origin into `goals` (`index/GoalIndex.kt`). Progress is never stored. `GoalViews.progressOf` totals it live per viewer from `activities` through `goalCounted(author, viewer)`, then hands days and tries to the shared `GoalProgress` in `core/lexicon/.../app/Goals.kt`. Kinds are checked in `GoalRecord.known`, `GoalIndex.requireValues` and `GoalMarks.MARKED_KINDS`.
- **Segment efforts.** `segment_efforts` holds every effort, each with the narrowest of its activity's tier and its Map and Pace/Speed categories (`SegmentMatcher.effortVisibility`). `SegmentPlace.usesVisibleTo(viewer)` (`api/Place.kt`) is the one per-viewer rule for effort lists. Leaderboard rows (`segment_board_efforts`) leave out unrankable efforts, which a goal still counts.
- **Thresholds.** FTP history is in `actor.defs#training.history`. The AppView keeps training only when it's Public (`actors.training`). `actor.privateDetails` in the tier spaces is not indexed: V13 dropped that table on purpose, and the indexer says private details "are never stored".
- **Best efforts.** Nothing computes them. Streams are stored per tier, but the AppView doesn't analyse them. Card previews (`lapSpeeds`, `depthProfile`) are the model: the client computes them in `CardPreviewData` when it records, imports or combines, `ActivityTrimmer` recomputes them, and `DetailCategory` files them under a category so `ActivityLayout` places them.
- The latest migration is `V113__goal_met_marks.sql`. V112 belongs to another branch.

## Goals / Non-Goals

**Goals:**
- Marks reuse the goal record, its places, its visibility and `getGoals`/`getGoal`, with progress still worked out live per viewer.
- Every value a mark shows comes from a source the viewer may already see, judged by that source's existing rule.

**Non-Goals:**
- Backfilling best efforts for activities saved before this change.
- Say when it's met for an FTP mark, which has no activity to mark.
- Pace marks for sports other than running, or for distances outside the standard list.
- Indexing any private detail other than FTP entries.

## Decisions

### 1. The record: kind `mark` with a `mark` object; the target stays in `targets`
`goal.goal` gains `mark` (`#mark`):
- `subject` (open: `segmentTime`, `ftp`, `distanceTime`);
- `segment` (a strong ref to a `feed.segment`) for a segment time;
- `distance` in metres for a distance time.

`start` is the first date it counts, and `end` is the date to reach it by. The target is the latest entry of `targets`, judged across the whole span, since a mark has one span. A distance time counts runs, so `sports` is `["run"]`. A new `#mark` keeps unknown subjects round-tripping like unknown kinds.

*Alternative:* a separate `goal.mark` record. Rejected: it would need its own places, indexing, views and pauses-free copy of everything `goal.goal` already has.

### 2. Best efforts are client-computed details in the Pace/Speed category
`feed.activity` and `feed.activityDetails` gain `bestEfforts`: up to 7 `{distance, seconds}` for the standard distances the activity covers. `DetailCategory` files it under speed, so `ActivityLayout` keeps it in the activity record when Pace/Speed is as wide as the activity, else in that tier's `activityDetails`.

A pure `BestEfforts.of(distance, time)` in `:core-model` works it out with a two-pointer sweep over the distance and time stream: the fastest elapsed time between any two samples covering each distance, interpolated at the far end. `CardPreviewData`, `ActivityTrimmer` and combining call it. Edits that don't touch streams leave it alone.

*Alternative (rejected by the user):* the AppView computing it from stored streams, which would cover past activities but means fetching every stream blob.

### 3. The AppView indexes best efforts by origin
`activity_best_efforts (activity_uri, origin, author_did, distance_m, seconds, started_on, visibility)` is filled from the activity record and each details record, the way `activity_gear` takes references by origin, and replaced on each upsert or delete of either. A viewer counts a row only when `visibleTo` admits them to its origin's tier and they may see the activity (`goalCounted`). That's the same rule as the details merge, so a narrower Pace/Speed never leaks through the goal.

### 4. FTP history from every tier, FTP entries only
`actor.privateDetails` joins the tier collections the syncer indexes, but its indexer keeps only `training.history` entries whose threshold is `functionalThresholdPower` and whose sport is absent or cycling, plus the top-level `functionalThresholdPower` as an entry at `setAt`. They go into `athlete_ftp (author_did, origin, visibility, watts, set_at)`, replaced whole per origin on each upsert, and deleted with the record or when the space stops being readable (the syncer's drop path). The public profile's training feeds the same table with origin `repo`, so one read serves both.

It's served only through mark progress: a viewer counts the rows whose tier `visibleTo` admits them. The privacy model gains this table. It's the one new private datum this change stores, and nothing else of the private details is kept, so V13's rule still holds for every other detail.

*Alternative:* serve FTP only when training is Public. Rejected by the user, because a follower allowed to see the training would see no value.

### 5. Mark progress in `GoalViews`, judged in shared code
`progressOf` gains a mark branch that loads the viewer's attempts since `start` (up to `end`) as `(date, value)`:
- **segment time:** `segment_efforts` for the athlete and segment, filtered by `SegmentPlace.usesVisibleTo(viewer)` and not taken down;
- **FTP:** `athlete_ftp` rows the viewer is admitted to, by `set_at`;
- **distance time:** `activity_best_efforts` at the goal's distance for the athlete's counted runs.

A shared `MarkProgress(record, today, attempts)` beside `GoalProgress` works out the best, the outcome (met on the first attempt reaching the target, missed after `end`) and the attempt list. Both the AppView and client tests run it. `periodView` serves the best as `value`, the target as `target`, the outcome, and a new `attempts` array (`#attempt`: `day`, `value`, at most 200 most recent). Attempts carry no URI, so a viewer learns only dates and values of efforts, runs or entries they may already see.

### 6. Progress is live; only met marks are derived
A mark's progress stores nothing: each read counts afresh, at one indexed query per mark, bounded by the athlete's attempts on one segment or distance. The one thing stored is the met mark when Say when it's met is on (decision 9), as for other kinds.

### 7. The form's best and segment list come from one owner-only query
`goal.getMarkPreview(subject, segment?, distance?)` serves the athlete alone their all-time best for that subject and the segments they have efforts on, most recent first, at most 50. The form merges those with the starred segments the client already reads. The existing `getGoalHistoryPreview` keeps its volume-and-sessions guard.

### 8. Client screens
`GoalTexts`, `GoalGlance` and `GoalCharts` (`feature/goals/api`) gain the mark's words and `MarkChart`, a `LineChart` of dots against a dashed target, so Compose and SwiftUI draw the same chart. `GoalsScreen` gains the Marks card section. `NewGoalScreen` gains the mark fields. `GoalDetailScreen` switches on kind to the mark layout.

### 9. Say when it's met for segment and distance times
`MARKED_KINDS` gains `mark`, limited to the `segmentTime` and `distanceTime` subjects. `rederiveGoalMarks` loads the athlete's own attempts, each with its activity URI, as the owner sees them, runs `MarkProgress`, and writes one `goal_met_marks` row for the met attempt's activity with `period_start` set to the goal's start. `feed.defs#goalMet` gains an open `subject`, so the mark reads "Segment time goal met" or "Distance time goal met" and names no segment or distance. Rederive gets two more triggers:
- the matcher's effort writes for an author (insert, delete, `retier`), which come in after the activity's own upsert;
- best-effort index writes, which already run on activity and details upserts.

The new goal form and the mark's page reuse `SayWhenMetSwitch`, whose line follows the subject.

*Alternative:* marking the FTP entry's source activity. Rejected: threshold entries name no activity reliably, and a test effort isn't the activity the athlete would expect to carry it.

### 10. The segment page reads the athlete's own goals
The Segment page's presenter takes `GoalRepository` and finds the athlete's current `segmentTime` mark whose `segment` is this segment among their own goals, which `getGoals` already serves them. It shows "Your goal: under 4:00 · Best 4:05" opening `GoalDetailScreen`, or Set a time goal opening `NewGoalScreen` with a new optional `segment` argument that presets the mark. No new query is needed, and only the athlete's own goals are read, so no other viewer's page shows them. `feature/segments` reaches `feature/goals` only through `-api`.

## Risks / Trade-offs

- [Activities saved before the change never count toward a distance time] → The form says "Counts runs saved from now on" under a distance time's target.
- [Storing FTP from private spaces widens what the AppView holds] → FTP entries only, tier-tagged, served only through mark progress, dropped with the space; written into `privacy-model.md` and `appview.md`'s inventory.
- [A follower may see a mark in progress that the athlete sees met] → This is intended, and matches how volume progress counts per viewer. A spec scenario covers it.
- [Segment efforts are re-tiered when an activity's tiers change] → Reading `segment_efforts.visibility` at request time follows `retier()` with no extra work.
- [The matcher writes efforts after the activity is indexed, so a mark can lag a ride by one matcher pass] → It's the same lag segment efforts already have. Rederive runs after each effort write for the author.
- [The best-effort sweep could be slow on very long streams] → It's O(n) per distance over the downsampled stream already used for previews. A unit test bounds a 10-hour stream.

## Migration Plan

One Flyway migration (V114, or the next free version on main) creates `activity_best_efforts` and `athlete_ftp`. After deploy, the syncer's next pass over each tier space indexes existing `actor.privateDetails`, so FTP history fills in without a backfill job. Rollback drops both tables. Clients that don't know `mark` already list it as a goal from a newer version.
