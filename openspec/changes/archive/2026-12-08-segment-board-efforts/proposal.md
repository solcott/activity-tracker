# Proposal

## Why

Segment leaderboards are the slowest reads left on the AppView's read path (`docs/perf/appview-read-path.md`). On the load-test seed, a board takes 144 ms logged out and about 370 ms signed in. Every request reads every effort on the segment (about 12,000 on the busiest) through the whole privacy chain: the effort's tier, its activity's row, account status, takedown and `!hide` labels, the hidden-from-leaderboards setting, excluded tracks and the speed cap. That's seven anti-joins and correlated `EXISTS` per row. Each board request does this twice, once for the board list and once for the board itself.

Almost all of that chain is the same for every viewer. Only "is this athlete me, someone I follow, a mutual, or in a block with me" depends on who is asking.

## What Changes

- **A table of ranked efforts.** A new AppView table, `segment_board_efforts`:
  - It holds one row per effort a board could rank: the segment, athlete, activity, board type (e-bike or the activity's sport), elapsed time, date and start time.
  - Each row carries the **tier** the effort is visible at: the narrowest of the effort's tier (already the narrowest of its activity's, Map and Pace/Speed tiers) and its activity row's tier.
  - Each row carries a **withheld-until** time: whether, and until when, the effort is withheld from everyone but its athlete, by account status, `!takedown` or `!hide`.
  - Exclusions that apply to everyone are already applied, so their efforts have no row: the athlete hides from leaderboards, the track is excluded, or the effort is faster than the speed cap.
- **One definition, refreshed by key.** The rows come from a single refresh routine built from the same predicates the boards use today. A refresh takes an activity, an athlete or a segment: it deletes that key's rows and re-derives them. Every write that can change what a board ranks calls it in the same transaction:
  - effort writes and deletes;
  - activity indexing and deletion;
  - segment preferences;
  - segment tracks;
  - account status;
  - labels;
  - re-lining a segment.
  A full rebuild runs at startup when the set of trusted labelers changes, and on demand from the admin site.
- **Every board reads the table.** Leaderboards, the board list, Mayors, `getActivitySegments`' ranks and the Trail page's leaders read `segment_board_efforts` instead of joining efforts, activities, tracks, preferences and labels.
  - The viewer check becomes one integer comparison per row. Each row's tier is stored as a level (public 0, followers 1, mutuals 2, only the athlete 3). The viewer's relationship to each athlete (self, mutual, follower, stranger, or blocked) is read once as a set, not per row. The existing bests, ranks and counts then run over the admitted rows unchanged.
  - The segment's own checks (active, a run, served to the viewer), the period window, the following scope and the age, weight and gender filters stay at query time.
- **No change to what anyone sees.** Every board, rank, count and leader is exactly what today's rule gives, for every viewer. A parity test holds this against today's predicates, kept in test code as the oracle. The load-test harness also compares response bodies before and after.
- **Author pages read the viewer's graph as sets.** `getAuthorActivities` uses the set form of `visibleTo` (`viewerSets`, as Mayors already does), measured first with the heavy follower (about 2,000 follows). It lands only if the harness shows it no slower for that viewer and faster for the average one. Otherwise it is dropped, and the result is recorded in the perf doc.

## Capabilities

### New Capabilities
- `dev/appview-read-path`: the engineering rules for the AppView's read path. Boards read a derived table that is kept exactly in step with the efforts and settings it comes from, and that gives the same results as the privacy rule for every viewer. A rewrite of a read's viewer check (such as the set form) lands only when measured against the heavy viewer.

### Modified Capabilities
None. No change to what any viewer sees on a leaderboard, Mayors board, activity ranks or Trail page leaders (`segments/segment-leaderboards`, `segments/segment-mayors`, `segments/segment-efforts`).

## Impact

- **AppView:**
  - a new Flyway migration (V100) for `segment_board_efforts` and its indexes;
  - a new `segments/BoardEfforts.kt` (the refresh routine and its rebuild);
  - refresh calls in the matcher, `deleteEfforts`, the elevation pass, the indexer (activities, segment prefs, segment tracks, segment records, account status) and `LabelStore`;
  - `api/SegmentViews.kt` and `api/CountBoards.kt` read the table;
  - `api/Views.kt` (`authorActivities`) opts into `viewerSets`;
  - the admin Health page gains a rebuild action.
- **Tests:** a new board parity test and a refresh-consistency test. The existing `SegmentLeaderboardsTest`, `SegmentMayorsTest`, `SegmentEffortsTest`, `SegmentPathsTest` and `RuleParityTest` stay unchanged.
- **Load test:** the seeder fills the new table through the rebuild. `docs/perf/appview-read-path.md` gains an "After board efforts" section.
- **Clients, lexicons, APIs:** no change.
