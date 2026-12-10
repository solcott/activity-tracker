## Why

At 100,000 athletes the follower of popular athletes is the one timeline viewer still over the 300 ms p95 target (353 ms, timeline-p95):
about 130 ms of the page counts the likes on its activities and 64 ms the comments. Every other part of a timeline page now costs about the
same however much history there is, but these counts check each like and comment on the page's activities against the privacy rules on
every view, so they grow with how popular the followed athletes are. timeline-p95 tried checking each distinct giver once and it slowed
other viewers more than it helped, so this needs another approach, tried cheapest first.

## What Changes

- Measure where the count statements spend their time on the 100,000-athlete seed, with more timed runs per read than before so p95 is
  stable.
- Count distinct givers in the statement instead of returning every (subject, giver) pair to the AppView and counting them there, with a
  combined activity's members counted toward it inside the statement.
- Only if the per-like checks still dominate: a derived count per subject of the likes (and comments) whose admission doesn't depend on
  the viewer, kept current by every writer of what it derives from, as `segment_board_efforts` is for leaderboards, from which a page
  subtracts only what depends on the viewer. It ships with a test comparing it with the live rule for every kind of viewer and a way to
  rebuild it.
- Each step lands only with every response body identical to the code before it and no viewer's p95 slower; its numbers go in the perf
  doc either way.
- Not in scope: the average viewer's page 11 (its p50 is 169 ms and its p95 moved between 301 and 413 ms across runs: noise, not query
  cost). No count, list or view changes what it shows.

## Capabilities

### New Capabilities

### Modified Capabilities
- `dev/appview-read-path`: adds that a page's interaction counts must not cost more as subjects collect more likes and comments, and that
  any stored form of a count must equal the live rule for every viewer and be rebuildable.

## Impact

- `server/appview`: `api/InteractionCounts.kt` (`likeCounts`, `commentCounts`, shared by activity, post and club thread counts), and
  only for the derived step a new table, its PostgreSQL-portable migration, its writers in the indexer, `LabelStore` and account status
  handling, a rebuild on the admin Health page, and `.agents/rules/appview.md`.
- Load test: `server/appview/src/loadTest` (seed reused; `LOADTEST_RUNS` raised for these runs), `docs/perf/appview-read-path.md`.
- No lexicon, client or API change.
