# Design

## Context

See proposal.md (Why) for the motivation. How a board picks its efforts today (`api/SegmentViews.kt`):

- **The efforts query.** `boardOf` builds the filter, and `placesOn`, `boardsOf`, `topRanks`, `placesOnBoards`, `entries`, `pathBests`/`chosenEfforts` and Mayors' `CountBoard` all run it over `rankedEfforts()`. That is `segment_efforts` joined to `activities`, `segments` and `segment_tracks`. The filter combines:
  - `SegmentPlace.usesVisibleTo(viewer)`: the effort's tier (`SegmentEfforts.visibility`, already the narrowest of its activity's, Map and Pace/Speed tiers) through `visibleTo`; `listedActivityRows` (the activity row's own tier, plus `unhidden`); and the segment served to the viewer;
  - `rankable()`: segment active and ranked, plus `rankableEffort()`. That in turn means not `hidesFromLeaderboards`, not `excludedFromLeaderboards`, and `plausibleEffort` (the speed cap, from `segments.sport` and `distance_m`);
  - the board type (e-bike, or `activities.sport`), the period window, the following scope and the brackets.
- **What depends on the viewer.** Only three things:
  - tier admission (follows, approvals, blocks);
  - the author's exemption from `served` (account status, `!takedown`) and from `unhidden` (`!hide`);
  - the segment's own served check.

  Everything else is the same for every viewer.
- **Admission is downward closed.** A viewer admitted to Mutuals is admitted to Followers and Public, and one admitted to Followers is admitted to Public. A block admits nothing, and the athlete is admitted to everything. So "admitted to tier A and to tier B" equals "admitted to the narrower of A and B". This is what lets one stored tier stand for the two checks made today.
- **Labels can expire.** They carry `exp`, and `trustedLabel` filters on it at read time. Their effect also depends on `LabelSources.trusted`, which comes from config.
- **Roles.** Indexing runs only in the single worker process (`dev/appview-roles`). API processes only read.

## Goals / Non-Goals

**Goals:**
- Board reads stop joining four tables and evaluating correlated `EXISTS` per effort.
- The rule keeps a single definition. The table is derived from the same predicates, never from a second copy of the rules.
- Results are identical for every viewer, and that is proven by tests that use the existing predicates as the oracle.

**Non-Goals:**
- Per-athlete best or count tables, for all-time or any window. Rejected for now (see Decisions); this table is their natural base if one is ever needed.
- Dive-site Regulars (`dive_site_visits`). That board is small and keeps today's query.
- `getSegmentEfforts` (an athlete's own effort list) and `notRankedReasons`. Both read single activities or athletes and keep the source tables.
- The timeline, club feed and comment reads.

## Decisions

### 1. One row per rankable effort, with tier and withheld-until

The table is `segment_board_efforts`, keyed by the effort's `id`. Its columns:
- `segment_uri`, `author_did`, `activity_uri`;
- `board`, a `SegmentBoard` token: the e-bike token, or the activity's sport;
- `elapsed_s`, `started_on`, `started_at`;
- `tier`, a small int: public 0, followers 1, mutuals 2, and only-me or unknown 3. It holds the larger of the effort's level and its activity row's level;
- `withheld_until`, a nullable long:
  - null when the effort is served and unhidden to everyone;
  - `Long.MAX_VALUE` when it is withheld with no end: the account isn't active, or a label without `exp` applies;
  - otherwise the latest `exp` of the labels that apply.

Indexes are `(segment_uri, board, elapsed_s)`, `(segment_uri, board, started_on)`, `(activity_uri)` and `(author_did)`.

Efforts that fail a check applying to every viewer get no row: `hidesFromLeaderboards`, `excludedFromLeaderboards` and `plausibleEffort`. The rule applies these to the athlete too, so dropping the rows changes no one's board.

The segment's status, kind and served check stay out of the table. They are one row per board, cheap to join, and they change by pins and derivation in places that are not per effort.

*Alternative:* add these columns to `segment_efforts`. Rejected because that table also serves effort lists, elevation and data quality, and the board indexes and "no row when excluded" would not fit it.

*Alternative:* per-athlete bests per tier (fix B as first written). Rejected because windowed boards (today, this week, last month, this year and so on) can't use them, and Mayors' counts and reached dates would each need their own table.

### 2. The viewer check: one comparison against the athlete's relationship

The read joins `segment_board_efforts` (plus `segments` for status and served) and admits a row when both hold:
- `tier <= level(author)`, where `level` is:
  - 3 for the viewer themself;
  - -1 when either has blocked the other (`notBlockedBySets`' sets);
  - 2 when the author is in `effectivelyFollowedBy(V)` and in `effectiveFollowersOf(V)`;
  - 1 when the author is only in `effectivelyFollowedBy(V)`;
  - 0 otherwise;
- `withheld_until IS NULL OR withheld_until <= now OR author = V`.

Signed out, the check is `tier = 0 AND (withheld_until IS NULL OR withheld_until <= now)`.

The sets are uncorrelated subqueries, which Postgres hashes once. That's the same form Mayors uses now. Its known trap, a nested loop chosen from the sets' estimates, came from joins that this read no longer has: it's a single-table index range on one segment and board.

The same filter goes into every existing reader. So `placesOn`, `boardsOf`, `CountBoard`, `topRanks`, `placesOnBoards`, `pathBests` and `chosenEfforts` keep their aggregates, `RANK()`, keysets and `customPlanned`, with only the row source changed. `entries`/`effortViews`, which need the chosen effort's details, join back to `segment_efforts` by `id` for the page's rows only.

*Alternative:* read the viewer's follows and blocks into Kotlin and bind them as an array. Rejected because a parameter list grows with the follow count, and it isn't portable to H2 (perf doc, problem 2). If the harness shows the heavy follower slower with the sets, the fallback is to join the sets as derived tables keyed by author rather than `IN`. The load-test run measures this.

### 3. Refreshing by key, from the rule's own predicates

`segments/BoardEfforts.kt` has one routine: `refreshBoardEfforts(scope)`. `scope` is an activity URI, an author DID, a segment URI, or everything.
- **What it does.** It deletes the scope's rows, then inserts them again in a single `INSERT … SELECT` over `segment_efforts ⋈ activities ⋈ segment_tracks ⋈ segments`.
- **What the select uses.** The existing `rankableEffort()` predicate selects the rows. `tier` is computed from the two visibility columns. `withheld_until` is a `CASE` over `actors.status` and the trusted labels of the account and of the activity at its CID. The labels use the same `labelled`/`trustedLabel` helpers, extended to give the latest `exp`.
- **Why.** The table can't drift from the rule by a second hand-written copy.
- **Where it's called.** Each writer calls it in the transaction that changes the source:

| Writer | Scope |
|---|---|
| Matcher: effort insert (`SegmentMatcher` batchInsert), effort visibility update | activity |
| `deleteEfforts` / `SegmentElevation` delete | the efforts' activities |
| Indexer: activity upsert, tier move, delete (visibility, sport and CID all feed the table) | activity |
| Segment track upsert/delete (`leaderboardExcluded`) | activity |
| Segment prefs upsert/delete (`hideFromLeaderboards`) | author |
| `actors.status` updates (`Indexer` account events) | author |
| `LabelStore` upsert/negation/delete | the subject: author for a DID, activity for an activity URI; anything else is ignored |
| Segment record index, when a segment's line, sport or distance changes | segment |

- **Expired labels.** The `LabelStore` sweep that deletes them needs no refresh: `withheld_until` already made them lapse at `exp`. Its delete still refreshes, which is harmless.
- **Missing a writer would be a silent drift.** So a refresh-consistency test runs each of these writes and compares the table to a full rebuild. Grepping the writers is part of the task list, not of this design.

### 4. Rebuilds

- **On demand.** A full rebuild is `refreshBoardEfforts(everything)` in one transaction. Readers keep seeing the old rows until it commits (MVCC on Postgres). On the load-test seed it's an `INSERT … SELECT` of about 300k rows; its time is recorded in the perf doc.
- **At startup.** The worker stores the fingerprint of `LabelSources.trusted` it last built with, in a one-row table. At startup, after taking the worker lock and before starting workers, it rebuilds when the fingerprint differs or no fingerprint exists. The first deploy of this change therefore builds the table.
- **From the admin site.** The Health page gets a "Rebuild board efforts" action, worker role only.
- **The migration.** V100 creates the table empty and leaves filling it to the worker. Flyway SQL can't call the Kotlin predicates, and a hand-written fill would be the second copy decision 3 avoids.

### 5. Author pages by sets

`authorActivities` (and `authorActivitiesByStart`, which shares its filter) passes `viewerSets = true` to `listedActivityRows`, and to the hydrations where the viewer is constant, as Mayors does. It lands only under the measured condition in the spec. Otherwise it is reverted in the same change and the numbers are recorded.

## Risks / Trade-offs

- **[A writer forgets to refresh, so boards drift]** → All refreshes go through one routine. A consistency test covers every writer in the table above. The admin rebuild repairs drift in production, and a drift check on the Health page compares row counts with a rebuild's count for a sample of segments.
- **[The parity oracle drifts from production code]** → The oracle is today's `boardOf` and `usesVisibleTo` predicates, moved unchanged into test sources. The production predicates stay in use by `getSegmentEfforts`, `notRankedReasons` and the refresh itself, so the shared helpers can't quietly diverge.
- **[Refreshes add write cost]** → Most writers already touch the same activity's efforts. A refresh by activity is a few rows. A refresh by author (a settings change, an account label) touches all of an athlete's efforts, which is rare.
- **[The set form slows the heavy follower]** → It's measured per the spec, with the derived-table join as the fallback (decision 2).
- **[Labels from a newly trusted labeler apply only after a restart]** → This is already true of `LabelSources.trusted`, which is read at startup. The startup rebuild covers it.
- **[One large transaction on rebuild]** → It runs only at startup and on demand. The worker holds no other work during it.

## Migration Plan

1. Deploy: V100 creates the empty table. The worker starts, finds no fingerprint, rebuilds, and only then starts its workers. Until the rebuild commits, API processes on the new code read an empty table, so boards are briefly empty during the first deploy. That's acceptable pre-launch. The alternative is to deploy the worker first and the API once it reports ready.
2. Rollback: the previous build ignores the table. Drop it with a later migration if this is abandoned.

## Open Questions

- Whether `boardsOf`'s list can come from the same pass as the board when none is requested (the perf doc's note under fix 3). It can be measured after this lands without changing the table.
