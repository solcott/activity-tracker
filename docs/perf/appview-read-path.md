# AppView read path at scale

Measured on 2026-12-03 on a throwaway PostgreSQL 17 (`postgres:17-alpine`, the image `docker/compose.yaml`'s `appview-db` uses), seeded
with about 10,000 athletes, then read through the real routes. The goal was to find which reads slow down first as data grows, and why.
It proposed fixes to be landed separately; problems 1, 3, 4, 5 and 6 and timeline reposts (problem 7) have since been fixed, problem
2 for Mayors, and every board's privacy checks through a ranked-efforts table (see "After fixes 1, 4 and 5", "After fix 3", "After fix 2
for Mayors", "After the reposts, board list and activity ranks batch" and "After board efforts").

## Summary

- **The single biggest cost is Postgres JIT, not the queries.** Stock settings JIT-compile every privacy-heavy statement, which adds 2 to
  8 s per statement. A timeline page takes 9 to 13 s with JIT on and 0.24 to 0.5 s with JIT off. Turning JIT off is a setting on the
  AppView's connections, not a code change (problem 1).
- **The privacy predicates' main cost is wrong row estimates, not the time to run them.** Correlated `EXISTS` chains make Postgres
  estimate 1 row, and it then picks nested-loop plans that can take 18 s (Mayors for a signed-in viewer). Rewriting the viewer-constant
  checks as uncorrelated sets brought that statement to 119 ms with identical rows. It isn't a uniform win, though: two queries for a
  heavy follower got slower (problem 2).
- **Segment leaderboards do 4 full-board scans plus one query per entry (40 statements),** taking 0.5 to 4.7 s (problem 3).
- **Cheap predicate and index fixes.** A redundant `uri IN (...)` stops a whole-table hash in like and comment counts (472 to 51 ms;
  problem 4). An index on `activities(started_at, uri)` takes the club feed from 887 to 34 ms (problem 5).
- **What holds up.** `checkAccess`, follower lists, likes, profiles, segment search and comment threads stay well under 100 ms at this
  scale with JIT off.

## After fixes 1, 4 and 5

Problems 1, 4 and 5 are fixed: the AppView's pool turns JIT off on each PostgreSQL connection (`DatabaseFactory.dataSource`, which the
harness now opens too), like and comment counts and lists also limit the subject side to the page's URIs, and `V90` adds
`activities_started_idx`. Rerun on 2026-12-03 against one seed, without and then with the like and comment change (p50 ms; "before" is
the earlier JIT-off run on its own seed):

| Read | Viewer | Before | Fixes 1 and 5 | Fixes 1, 4 and 5 |
|---|---|---:|---:|---:|
| getTimeline p1 | average | 299 | 273 | 226 |
| getTimeline p1 | follower of popular | 243 | 190 | 129 |
| getTimeline p11 | average | 240 | 197 | 144 |
| getAuthorActivities popular | stranger | 185 | 167 | 95 |
| getAuthorActivities popular | logged out | 362 | 325 | 88 |
| getAuthorActivities followed | average | 188 | 175 | 97 |
| getClubFeed | member | 675 | 59 | 61 |
| getActivity public | stranger | 22 | 16 | 17 |
| getLikes (219) | stranger | 9 | 7 | 7 |

Fix 4 changed no plan where a page held one subject (`getActivity`, `getLikes`, `getComments` stay within noise). The first run after a
fresh seed read 3 to 10 times slower on several small reads while the laptop was busy, and isn't counted. Problems 2, 3 and 6 are still
open: leaderboards take 0.6 to 4.5 s, and signed-in Mayors still flips between about 1 s and 11 s from call to call.

## After fix 3

Problem 3's fix A is in: `placesOn` reads a leaderboard's page, every rank on it and the viewer's own place from one statement, `RANK()`
over the grouped bests in a subquery, so the `ahead` and `before` counts are gone, and the page's and the viewer's entries share one
read of their efforts. `effortViews` reads each athlete's best per segment in one grouped query instead of one `MIN` per pair. A
leaderboard request runs 8 statements instead of 40, and `getActivitySegments` 17 to 18 instead of 21 to 22.

Measured on 2026-12-04 on one seed, main and then the fix, each a warm run (p50 ms; unchanged reads such as `getTimeline` and
`getComments` agree within about 6% between the two runs):

| Read | Viewer | Main | Fix 3 |
|---|---|---:|---:|
| getSegmentLeaderboard all-time | logged out | 1,536 | 709 |
| getSegmentLeaderboard all-time | average | 1,616 | 840 |
| getSegmentLeaderboard following | average | 644 | 520 |
| getSegmentLeaderboard following | heavy | 981 | 630 |
| getSegmentLeaderboard ageGroup | average | 4,661 | 1,847 |
| getActivitySegments | stranger | 524 | 342 |
| getActivitySegments | author | 373 | 344 |

**Generic plans.** The windowed statement ran in 0.21 s for the age-group board when explained with its values filled in, but its median
through the app was 1.38 s. The Postgres driver switches a statement to a server-side prepared statement after 5 runs, and Postgres may
then plan it once for every parameter; for this statement that generic plan is the slow one. Forcing custom plans on the whole
connection (`plan_cache_mode = force_custom_plan`) took the age-group board to 610 ms but made the timeline and comment threads 2 to 4
times slower, since each of their statements was then planned on every call (about 23 ms each here). So only the windowed statement
forces a custom plan (`customPlanned`: `SET LOCAL` around it, on PostgreSQL only). The rerun with it was taken while the laptop was
overloaded (load average about 420), so its absolute times aren't comparable; within each run, the age-group ranking statement went from
3.1 times the board-list statement's time to 0.47 times, and the other boards' ratios didn't change. Forcing custom plans everywhere
didn't change Mayors (about 11.5 s either way), so Mayors' cost is problem 2's estimates, not plan caching.

What's left on leaderboards: the board list (`boardsOf`, 0.4 s) is now the slowest statement on every board and could come from the same
pass when no board is requested; fix B (denormalized bests) would remove the 12,000-row privacy check altogether. `topRank` in
`getActivitySegments` still counts the athletes ahead for each effort (problem 6). Mayors and its `CountBoard` still use the
`ahead`/`before` counts.

## After fix 2 for Mayors

Problem 2's fix A is in for the Mayors board only. `visibleTo` takes `viewerSets`: the same tier rules, with the viewer's effective
follows, effective followers and blocks either way read as uncorrelated sets (`admitsBySets`, with `effectiveFollowersOf` beside
`effectivelyFollowedBy`) instead of per-row `EXISTS`. It reaches the board through `usesVisibleTo`, `rowsVisibleTo` and
`listedActivityRows`; Mayors opts in, and nothing else does, since the same rewrite made the heavy follower's following leaderboard and
timeline reposts slower (problem 2). `RuleParityTest` checks that the set form admits exactly what `visibleTo` does in every follow,
approval and block state between two athletes, and on the loadtest database the Mayors page statement, run without its limit, returned
the same 1,157 rows in the same order both ways.

Measured on 2026-12-04 on one seed, main and then the fix, each a warm run after a discarded cold one, with the machine quiet (p50 / p95
ms; every other read agrees within noise between the two runs):

| Read | Viewer | Main | Fix 2 (Mayors) |
|---|---|---:|---:|
| getSegmentMayors | average | 1,239 / 11,515 | 598 / 674 |
| getSegmentMayors | logged out | 512 / 539 | 516 / 560 |

The signed-in board's 1-or-11-second flip is gone: its page statement went from 361 ms to 59 ms, and the board list (`boardsOf`, 0.4 s)
is again its slowest statement. Other queries could opt in the same way, each measured with the heavy follower first.

## After the reposts, board list and activity ranks batch

Three fixes, measured together on one seed:

- **Timeline reposts (problem 7).** `timelineRepostPage` walks the reposts by the viewer and those they follow newest first, in batches
  of 2, 8, 32... pages (at most 2,000), read with nothing but that author check, and runs the whole rule (privacy, blocks, mutes, the
  later-repost and post-position checks) on each batch's URIs alone, until the page is full or the reposts run out. Batches are
  consecutive in feed order and the rule is unchanged, so the page is the one the single statement gave. Before, Postgres ran the whole
  rule over every followed athlete's reposts (401 for the heavy viewer) and then sorted; one block check alone compared 1.7 million rows.
  No index was needed: the author check reads `reposts_author_sort_idx` with the follow set hashed once.
- **Activity ranks (problem 6).** `topRanks` replaces the per-effort `topRank`: one statement for which of the activity's candidate
  efforts are on their boards, and one for the athlete's best and `RANK()` on every board at once, partitioned by segment and e-bike.
  The `ahead` count is gone.
- **Board list.** `boardsOf` is planned for its own parameters (`customPlanned`), like the board itself: its generic plan took 3 times as
  long as its custom one (198 ms against 66 ms for a logged-out viewer).

Measured on 2026-12-04, main and then the batch, each a warm run on the same seed with the machine quiet (load average under 5; p50 ms,
statements per request):

| Read | Viewer | Main | Batch |
|---|---|---:|---:|
| getTimeline p1 | average | 203 | 128 |
| getTimeline p1 | heavy | 445 | 157 |
| getTimeline p11 | heavy | 475 | 191 |
| getSegmentLeaderboard all-time | logged out | 287 | 144 |
| getSegmentLeaderboard all-time | average | 413 | 366 |
| getSegmentLeaderboard following | heavy | 375 | 325 |
| getSegmentLeaderboard ageGroup | average | 423 | 371 |
| getSegmentMayors | logged out | 320 | 180 |
| getSegmentMayors | average | 381 | 329 |
| getActivitySegments (3 efforts) | stranger | 128 (11) | 56 (8) |

The heavy viewer's repost page went from one 317 ms statement to two: the batch read (8 ms) and the whole rule on its rows (28 ms). The
timeline's slowest statement is now the activities page, about 35 ms.
Reads the batch doesn't touch agree within noise between the two runs. Boards run 2 more statements (`SET LOCAL` and its reset).

**What didn't work.** Reading the board list's follows and blocks as sets (`viewerSets`, as Mayors does) gained nothing on a quiet
machine, and with a custom plan it made the heavy follower's following board take 58 s: Postgres chose a nested loop from the set form's
estimates, which is problem 2's trap. So the board list keeps the per-row checks. A run taken while the machine was busy (load average
30 to 70) had first suggested a 2-times gain; reads the change didn't touch were 2 times slower in that run too, so it was discarded.

What's left: the board list and the board still each read every effort on the segment with its privacy checks (about 190 ms for a
signed-in viewer here); fix B (denormalized bests) is the way to remove that. Done in "After board efforts", as a ranked-efforts table.

## After board efforts

Every segment board reads one table, `segment_board_efforts` (dev/appview-read-path, `segments/BoardEfforts.kt`): one row per effort the
boards may rank, holding its board type, elapsed time, dates, author, the narrowest tier it's visible at as a level, and until when a
label or the account's status withholds it. The leaderboard, its board list, Mayors, Regulars, an activity's ranks and the Trail page's
leaders all filter it with one per-athlete test (the tier level against the viewer's follow and follower sets, blocks, withheld) instead
of the per-row privacy chain. Every writer of what a row derives from refreshes the row's scope in its own transaction, the worker
rebuilds the table at startup when the trusted labelers change, and operators can check drift and rebuild it on the admin Health page.

Measured on 2026-12-08 on one seed (434,700 board rows from 460,650 efforts), the baseline and then this change, each a warm run with
`LOADTEST_SKIP_SEED`. The machine was busy (load average 50 to 85 from other work), so absolute times are inflated; reads the change
doesn't touch (the timeline pages) agree within 15% between the two runs. Every response body was identical between them, boards,
Mayors and activity segments included (p50 ms, slowest statement ms in brackets; 12 statements per board, 10 for Mayors, both runs):

| Read | Viewer | Before | After |
|---|---|---:|---:|
| getSegmentLeaderboard all-time | logged out | 159 | 165 |
| getSegmentLeaderboard all-time | average | 375 | 151 |
| getSegmentLeaderboard following | average | 287 | 137 |
| getSegmentLeaderboard following | heavy | 344 (215) | 200 (57) |
| getSegmentLeaderboard ageGroup | average | 373 | 110 |
| getSegmentLeaderboard thisYear | average | 374 | 113 |
| getSegmentMayors | logged out | 214 | 101 |
| getSegmentMayors | average | 413 | 140 |
| getSegmentMayors following | heavy | 491 (267) | 220 (48) |
| getActivitySegments (3 efforts) | author | 49 | 69 |
| getActivitySegments (3 efforts) | logged out | 22 | 23 |

A second pair, taken as the load fell (84 during the baseline, 22 to 43 during the change), gave the same picture with every board under
125 ms and activity segments at 6 to 25 ms; it isn't tabled because its baseline ran under twice the load. The heavy follower's boards
are faster, not slower, so the follow and follower sets stay uncorrelated `IN` subqueries. The board list (`boardsOf`) is no longer the
slowest statement on a board: it reads the same table.

The seeder fills the table with one full rebuild after seeding: 17.9 s for those 434,700 rows, which is also about how long the worker's
startup rebuild takes at this size.

**Author pages by sets (fix 2A).** `getAuthorActivities` and `getAuthorActivitiesByStart` were tried with `viewerSets = true`. Bodies were
identical, but every author page was slower in the paired run (own 19 to 77 ms, followed 100 to 173 ms, a popular athlete's for a
follower 110 to 207 ms), so the change was reverted and author pages keep the per-row checks.

**Measuring.** The harness now saves each read's first response body under `<out>/bodies`, so two runs can be compared with
`diff -r`. Compare them on one seed only: the seeder's record keys come from the clock, so two seeds pick different subjects (hot segment,
activities) and every body differs. Seed once, then run each side with `LOADTEST_SKIP_SEED=true`, and check `statements.txt` to be sure
which code ran.

What's left on boards: nothing structural. A board reads its segment's rows through `(segment_uri, board, elapsed_s)` and the viewer's
follow sets.

## Timeline at scale: 10,000 athletes with import batches

Measured for openspec/changes/timeline-at-scale (group 1) on main at 10,000 athletes, with imported history added to the seed:
503 import batches from 253 athletes (30 of the popular athletes ranked 101 to 200 and 2% of the rest), 215,142 backfilled activities
in all, so 515,142 activities. Two new timeline viewers: *sparse* follows 253 athletes from the quiet end, and *importer follower* is the
ordinary athlete following the most importers (18).

Measured twice. The first run had the stock image's `jit = on` and a machine far busier than in the runs above (load average near
200); the table is the rerun on the same seed recipe with `jit = off`, as in production, and a quiet machine (load average about 6).
The average viewer follows 60 athletes, the sparse one 253, the heavy one 2,043 and the importer follower 18 importers.

| Read | Viewer | p50 / p95 ms | Statements | SQL ms | `cardBatches` ms | `cardBatches` share |
|---|---|---:|---:|---:|---:|---:|
| getTimeline p1 | average | 809 / 851 | 41 | 781 | 106 | 14% |
| getTimeline p1 | heavy | 829 / 870 | 25 | 813 | 310 | 38% |
| getTimeline p1 | follower of popular | 295 / 594 | 25 | 282 | 114 | 40% |
| getTimeline p11 | average | 743 / 814 | 39 | 721 | 96 | 13% |
| getTimeline p11 | heavy | 492 / 850 | 25 | 477 | 308 | 65% |
| getTimeline p1 | sparse | 282 / 555 | 25 | 271 | 114 | 42% |
| getTimeline p11 | sparse | 381 / 820 | 41 | 360 | 114 | 32% |
| getTimeline p1 | importer follower | 275 / 559 | 25 | 257 | 151 | 59% |
| getTimeline p11 | importer follower | 370 / 424 | 25 | 357 | 152 | 43% |

`cardBatches` (the `GROUP BY author_did, import_batch` over every backfilled row the viewer may see) is the slowest statement of
every timeline read, and its time doesn't fall with the page: it reads all of a viewer's followed import history on each page. The
rest is spread over many smaller statements: for the average viewer, the page's post and repost reads (four of 49 to 75 ms each) and
the like and comment counts (38 to 49 ms), which is why that viewer is far over the 128 ms measured before the batch above while
`cardBatches` is only 14% of it.

**Gate (design D1): not met.** every viewer misses the 300 ms target and `cardBatches` is over 20% of the SQL for every viewer but the average one, so groups 2
(page-local import batches) and 3 (`timelineAdmits`) go ahead. The 100,000-athlete run doesn't change that answer; it is still wanted
as the baseline the after-numbers (task 4.1) are compared with.

### 100,000 athletes

The same seed at ten times the size (`LOADTEST_ATHLETES=100000 LOADTEST_ACTIVITIES=3000000 LOADTEST_LIKES=15000000
LOADTEST_COMMENTS=3000000 LOADTEST_EFFORTS=5000000 LOADTEST_POSTS=30000 LOADTEST_BLOCKS=50000 LOADTEST_MUTES=30000`, segments left at
5,000), on `postgres:17-alpine` with `jit = off` as in production and a quiet machine (load average about 6). 4,686,047 activities, of
which 1,686,047 are imported history; the database came to 34 GB and the seed took about 43 minutes (likes 483 s, efforts 552 s, the
board efforts rebuild 709 s, activities 355 s). The average viewer here follows 13 athletes, the sparse one 233, the heavy one 2,007
and the importer follower 10 importers.

| Read | Viewer | p50 / p95 ms | Statements | SQL ms | Slowest statement | `cardBatches` ms |
|---|---|---:|---:|---:|---|---:|
| getTimeline p1 | average | 4,450 / 4,753 | 39 | 4,428 | page query, 2,341 | 1,427 |
| getTimeline p1 | heavy | 2,111 / 2,177 | 39 | 2,089 | `cardBatches` | 1,489 |
| getTimeline p1 | follower of popular | 3,502 / 3,812 | 25 | 3,485 | `cardBatches` | 1,392 |
| getTimeline p11 | average | 11,779 / 12,502 | 39 | 11,765 | page query, 9,434 | 1,531 |
| getTimeline p11 | heavy | 2,652 / 2,833 | 41 | 2,630 | `cardBatches` | 1,502 |
| getTimeline p1 | sparse | 2,474 / 2,743 | 25 | 2,456 | `cardBatches` | 1,415 |
| getTimeline p11 | sparse | 5,424 / 5,905 | 25 | 5,408 | page query, 3,720 | 1,453 |
| getTimeline p1 | importer follower | 2,194 / 2,413 | 28 | 2,177 | `cardBatches` | 1,423 |
| getTimeline p11 | importer follower | 4,622 / 4,950 | 39 | 4,606 | page query, 2,792 | 1,449 |

Every viewer misses the 300 ms target, by 7 to 40 times. Two statements account for it:

- **`cardBatches`, about 1.4 to 1.5 s for every viewer on every page.** It groups all of the viewer's followed import history whatever
  the page holds, so it costs the same for 10 followed athletes as for 2,000. This is D2's problem, as at 10,000.
- **The page query itself (`feedRows`), 0.4 to 9.4 s, worst for viewers who follow few athletes.** The planner walks
  `activities_sort_idx` (all activities by `sort_at`) backwards and filters each row by author, expecting followed authors' rows to
  turn up often. For the average viewer's page 11 it read and discarded 868,924 rows to find 31 (plan `23-getTimeline_p11-average`).
  For the heavy viewer the same walk finds rows quickly (171 ms on page 1). `activities_author_sort_idx (author_did, sort_at)` exists
  but isn't used: the follow set is a hashed subplan, so the planner can't walk each author's index range and merge them. Neither D2
  nor D3 addresses this: it needs a per-author walk (for example a `LATERAL` read of each followed author's newest rows before the
  cursor, merged and limited), measured for the heavy viewer too, whose plan is fine today.

Other reads at this size stayed fast (`getActivity` 37 ms, `getAuthorActivities own` 20 ms p50).

### After page-local import batches (D2)

The same 100,000-athlete database (`LOADTEST_SKIP_SEED`), with `PageCards` (`api/ImportCards.kt`) in place of the whole-history
`cardBatches`. Every response body is identical to main's (`diff -r` of `bodies/`). The machine was a little busier than for main's run
(load average 4 to 13 against about 6), so small differences are noise; these aren't small.

| Read | Viewer | Main p50 / p95 | D2 p50 / p95 | Slowest statement after |
|---|---|---:|---:|---|
| getTimeline p1 | average | 4,450 / 4,753 | 914 / 963 | page query, 507 |
| getTimeline p1 | heavy | 2,111 / 2,177 | 378 / 389 | post page, 83 |
| getTimeline p1 | follower of popular | 3,502 / 3,812 | 661 / 710 | page query, 248 |
| getTimeline p11 | average | 11,779 / 12,502 | 3,845 / 3,946 | page query, 3,423 |
| getTimeline p11 | heavy | 2,652 / 2,833 | 383 / 403 | page query, 92 |
| getTimeline p1 | sparse | 2,474 / 2,743 | 247 / 265 | page query, 62 |
| getTimeline p11 | sparse | 5,424 / 5,905 | 1,108 / 1,174 | page query, 844 |
| getTimeline p1 | importer follower | 2,194 / 2,413 | 271 / 285 | batch window, 61 |
| getTimeline p11 | importer follower | 4,622 / 4,950 | 793 / 860 | page query, 521 |

The whole-history aggregate is gone from every page; the batch window that replaced it costs 60 to 120 ms. What's left over 300 ms
is the page query walking every activity for viewers who follow few athletes (D5), and the post and repost reads (D6).

### After the per-author walk, named post authors and timeline-scoped admits (D5, D6, D3)

The same database, every body identical to main's. Each column is a run of this code, one after the other, with the timeline's activity
read forced (`LOADTEST_PER_AUTHOR`) or the tier check switched (`LOADTEST_SCOPED_ADMITS`), so the columns compare under the same load.
"Chosen" is what landed. p50 ms:

| Viewer (follows) | Page | Walk over every activity | Per author | Chosen | Chosen, `visibleTo` | Main |
|---|---|---:|---:|---:|---:|---:|
| average (13) | 1 | 858 | 281 | 276 | 300 | 4,450 |
| average (13) | 11 | 9,603 | 280 | 277 | 288 | 11,779 |
| follower of popular (14) | 1 | 633 | 313 | 307 | 340 | 3,502 |
| sparse (233) | 1 | 232 | 221 | 178 | 195 | 2,474 |
| sparse (233) | 2 | 311 | 259 | 254 | 294 | |
| sparse (233) | 6 | 722 | 249 | 252 | 286 | |
| sparse (233) | 11 | 1,035 | 223 | 226 | 259 | 5,424 |
| importer follower (246) | 1 | 241 | 363 | 205 | 239 | 2,194 |
| importer follower (246) | 2 | 277 | 392 | 388 | 494 | |
| importer follower (246) | 6 | 543 | 380 | 376 | 486 | |
| importer follower (246) | 11 | 750 | 357 | 354 | 459 | 4,622 |
| heavy (2,007) | 1 | 318 | 1,415 | 329 | 368 | 2,111 |
| heavy (2,007) | 11 | 330 | 1,449 | 336 | 373 | 2,652 |

- **Per author (D5, `api/TimelineWalk.kt`)** reads a floor the page can't reach below from a few rows of each followed author, then their
  rows above it. Postgres reads each author's rows whole, so the floor costs about 0.75 ms per followed author: it beats walking every
  activity on every page for viewers following few, on deep pages for those following hundreds, and never for 2,000. Hence the choice:
  per author on every page up to 50 follows, after the first page up to 500, and the walk above 500. Its one measured loss is the importer
  follower's page 2 (388 ms against 277); every other page is as fast or faster.
- **Named post authors (D6)** let the post page read `posts_author_sort_idx` instead of walking every post: 55 to 60 ms down to 5 to 17 ms
  up to 500 follows. The repost reads (5 to 46 ms) were left alone.
- **Timeline-scoped admits (D3)** drop the follower and block checks the timeline's own authors already pass: 4 to 21% off every viewer.

Every timeline page measured is now under 400 ms p50 and 410 ms p95, and the average viewer's 277 ms. That's still over the 300 ms p95
target for some viewers, but it's spread across statements (the per-author floor, the import-card window, likes and comments counts),
not a walk of the table. The walking that fan-out-on-write would remove is now bounded by what the viewer follows, never by the size of
`activities`, so these numbers don't justify fan-out-on-write.

### Toward 300 ms p95 (timeline-p95)

The same 100,000-athlete database, seeded again from main as of `bfcb2b98` (the seed now gives the average viewer 13 follows, the sparse
one 233, the heavy one 2,007 and the importer follower 246). Each column is one timeline-only run (`LOADTEST_SKIP_SEED`,
`LOADTEST_ONLY=getTimeline`) of this change's code with its fixes switched on one at a time, except the baseline, which is `bfcb2b98`
itself, all one after the other on a machine at load average 5 to 13. Every column's bodies are identical to the baseline's (`diff -r`).
The seed run's own timeline numbers (heavy viewer 909 and 2,625 ms) came from a cold cache straight after seeding and aren't used. p50 /
p95 ms:

| Viewer, page | Baseline | Guessed floor (D2) | + card window indexes (D3) | + follow list for posts and reposts (D4) | Landed |
|---|---:|---:|---:|---:|---:|
| average, 1 | 265 / 343 | 262 / 335 | 184 / 252 | 179 / 246 | 180 / 248 |
| average, 11 | 258 / 413 | 244 / 397 | 172 / 309 | 167 / 301 | 169 / 315 |
| heavy, 1 | 338 / 394 | 339 / 363 | 294 / 310 | 232 / 263 | 237 / 271 |
| heavy, 11 | 319 / 341 | 313 / 337 | 274 / 296 | 225 / 241 | 222 / 236 |
| follower of popular, 1 | 347 / 455 | 320 / 408 | 271 / 357 | 257 / 346 | 257 / 353 |
| sparse, 1 | 200 / 222 | 189 / 219 | 141 / 160 | 129 / 145 | 130 / 146 |
| sparse, 11 | 229 / 243 | 157 / 174 | 96 / 121 | 87 / 106 | 89 / 106 |
| importer follower, 1 | 227 / 259 | 200 / 212 | 160 / 188 | 152 / 171 | 151 / 180 |
| importer follower, 2 | 398 / 421 | 227 / 239 | 187 / 205 | 172 / 186 | 171 / 189 |
| importer follower, 11 | 376 / 392 | 193 / 213 | 151 / 168 | 147 / 162 | 145 / 162 |

- **Guessed floor (D2, `TimelineWalk.perAuthor`).** The floor is read with only the cursor and the shareable tiers, which Postgres answers
  from `activities_author_sort_idx` after about two entries per author; the page read with the full rule checks it, lowering it when a
  page comes back short. The floor statement went from 165 ms to 6 ms for the importer follower. No new index was needed (task 2.3).
- **Card window (D3, `PageCards`).** V108 adds two partial indexes over backfilled rows: `(author_did, posted_at)`, which the window uses
  when it names its authors (up to 500 follows), and `(posted_at)`, which the heavy viewer's window uses instead. The window went from 45
  to 65 ms to 6 to 25 ms for every viewer; with only the first index the heavy viewer's stayed at 55 to 60 ms.
- **Follow list (D4, `TimelineWalk.followSet`).** Each statement was measured with the list on its own. It made the post and repost reads
  faster for every viewer (heavy viewer's page 11: 274 to 245 ms with posts alone), so those two take it. The activity reads were slower
  with it: 160 to 216 ms for the importer follower's first page, and the heavy viewer's walk over every activity went from 294 to 922 ms
  p50 (2,532 on page 11), as Postgres gave up the ordered walk for the list. Those keep the subquery.
- **Counts checked once per giver (D5) didn't land.** Reading the likes and comments first and checking each distinct giver once cut the
  follower of popular's p95 by 20 ms, but slowed the sparse viewer's first page by 24 ms (17%) and the importer follower's page 11 by 15
  ms, measured back to back with the single statement. By the change's rule (no viewer slower) it was reverted.

What still misses 300 ms p95: the follower of popular (353), whose page spends 130 ms counting the likes on popular athletes' activities
and 64 ms counting comments, which D5 didn't fix without costing others; and the average viewer's page 11 (315), whose p50 is 169 ms and
whose p95 moved between 301 and 413 ms across runs, so its tail is the machine's more than the query's. Every other page is under 275 ms
p95. While seeding, the segment leaderboard reads took about 11 s a call at this size; that's outside this change.

### Interaction counts (timeline-counts)

A fresh seed of the same 100,000-athlete recipe from this branch (main as of `bfd4823a` plus timeline-p95), with the same viewers (the
average 13 follows, the heavy 2,007, the sparse 233, the importer follower 10 importers). Each column is one timeline-only run of 100
timed calls per read (`LOADTEST_RUNS=100`), one straight after the other at load average 6 to 10. Bodies are identical in both
(`diff -r`). p50 / p95 ms:

| Viewer, page | Baseline (pairs counted in Kotlin) | Givers counted in the statement (D2) |
|---|---:|---:|
| average, 1 | 201 / 223 | 188 / 207 |
| average, 11 | 192 / 205 | 188 / 203 |
| heavy, 1 | 241 / 261 | 241 / 263 |
| heavy, 11 | 231 / 246 | 230 / 250 |
| follower of popular, 1 | 218 / 236 | 211 / 231 |
| sparse, 1 | 135 / 150 | 129 / 139 |
| sparse, 2 | 107 / 118 | 107 / 117 |
| sparse, 6 | 113 / 127 | 112 / 126 |
| sparse, 11 | 112 / 124 | 110 / 124 |
| importer follower, 1 | 158 / 175 | 158 / 177 |
| importer follower, 2 | 177 / 192 | 172 / 185 |
| importer follower, 6 | 156 / 171 | 156 / 175 |
| importer follower, 11 | 137 / 168 | 137 / 159 |

- **Every page is under 300 ms p95 at the baseline.** The follower of popular's first page is 236 ms and the average viewer's page 11
  205 ms. timeline-p95's 353 and 315 ms were the 29th of 30 calls on a busier machine; with 100 calls the tails are steady.
- **Where the counts' time goes (1.3).** The likes statement is still each page's slowest: 97 ms for the follower of popular (4,779 likes
  on 30 activities) and 76 ms for the average viewer (3,667). Its plan reads each like through `likes_subject_idx` with the label and
  account checks inline (about 65 ms), then three block anti-joins, one probe per like each (about 45 ms); sorting and returning the
  pairs takes about 5 ms. The comments count (59 and 37 ms) reads 1,251 and 760 comments with the audience, label, mute and hide checks
  per row; its grouping is under 6 ms. So the cost is the per-row checks, not the rows returned.
- **Givers counted in the statement (D2) didn't land.** `COUNT(DISTINCT giver)` over a subquery mapping members to their combined
  activity with a `CASE` gave the same counts (a parity test over the viewer matrix) and the same statement time (95 against 97 ms), as
  the plan predicted. The heavy viewer's pages and the importer follower's pages 1 and 6 came out 2 to 4 ms slower at p95, so by the
  change's rule (no viewer slower) it was reverted.
- **No derived count (D3).** Its condition, a page over 300 ms with the checks as the cost, isn't met. If the timeline needs to go
  faster, a stored count of viewer-independent admitted likes (and comments by audience tier) is still the lever: the counts are 40 to
  60% of every page's SQL time.

## How to rerun it

The harness lives in its own source set, `server/appview/src/loadTest`, and has its own task. `check` and `test` never run it.

```bash
docker run -d --name appview-loadtest --shm-size=1g -e POSTGRES_USER=appview -e POSTGRES_PASSWORD=appview -e POSTGRES_DB=appview -p 5440:5432 \
  postgres:17-alpine -c shared_buffers=512MB -c work_mem=16MB -c maintenance_work_mem=512MB -c max_wal_size=4GB -c synchronous_commit=off
LOADTEST_JDBC_URL=jdbc:postgresql://localhost:5440/appview scripts/gradlew-queued.sh :server-appview:loadTest
# Again without reseeding, e.g. after an index or setting change:
LOADTEST_JDBC_URL=... LOADTEST_SKIP_SEED=true LOADTEST_OUT=build/lt2 scripts/gradlew-queued.sh :server-appview:loadTest
docker rm -f appview-loadtest
```

The task fails unless `LOADTEST_JDBC_URL` names a `jdbc:postgresql:` database, and it refuses the local stack's port 5433. The seeder
drops and recreates schema `public`, so the database must be a throwaway one. Seed sizes can be changed with `LOADTEST_ATHLETES`,
`_ACTIVITIES`, `_LIKES`, `_COMMENTS`, `_SEGMENTS`, `_EFFORTS`, `_POSTS`, `_BLOCKS` and `_MUTES`. Run counts are set with `LOADTEST_RUNS`
(default 30) and `LOADTEST_WARMUP` (default 5). `LOADTEST_ONLY` times only the reads whose name starts with it (such as
`getTimeline`) and `LOADTEST_VIEWERS` only those viewers' (such as `liked,average`). A `LOADTEST_SKIP_SEED` run must repeat the seed's size variables: the harness picks its heavy and sparse viewers from
`LOADTEST_ATHLETES`, so without it a 100,000-athlete database is timed with viewers of 38 and 7 follows.

- **Seeder** (`Seeder.kt` and `resources/loadtest/*.sql`). It applies the real Flyway migrations (`DatabaseFactory.migrate`, including
  `db/vendor/postgresql`) and fills most tables with set-based SQL. Segments (with their cells, boxes and statuses) and posts (with their
  quote chains) go through the real `Indexer`, so their derived rows are exactly what production writes.
- **Harness** (`Harness.kt`). It starts the real `appView(...)` module in Ktor's `TestApplication` on that database. Requests carry
  service-auth JWTs signed by one test key, which a `ServiceAuthVerifier` accepts for every DID. Each read gets 5 warm-up calls, then 30
  timed calls. A `GlobalStatementInterceptor` (`StatementLog.kt`) records every SQL statement with its arguments filled in. For each
  read, the harness then runs `EXPLAIN (ANALYZE, BUFFERS)` on the slowest statement and on any statement over 5 ms. It writes
  `results.md`, `statements.txt` and `plans/`.

## Data

| Table | Rows | Notes |
|---|---:|---|
| actors | 10,001 | 200 have `followPolicy: approve` (2%) |
| follows | 746,727 | Each athlete follows a median of 60 (lognormal). The top 200 athletes have 2,000 to 5,000 followers each; the most followed has 5,013. Athletes 9,001 to 9,020 follow about 2,040 each. Follower counts: p50 23, p90 29, p99 2,202 |
| follow_approvals | 3,550 | 80% of followers of approving athletes |
| blocks | 4,999 | 2,446 in repos, 2,553 in interactions spaces; skewed toward popular athletes |
| mutes | 3,000 | |
| activities | 300,000 | Over 2 years: public 210k, followers 45k, mutuals 30k, self 15k |
| activity_details / activity_streams | 89,903 / 180,244 | |
| activity_gear | 43,066 | |
| likes | 1,372,213 | Drawn from each author's followers (1.5M draws, minus duplicates) |
| comments | 268,477 | 75% top level, the rest replies; with audiences; 1% hidden |
| posts / reposts | 3,000 / 2,000 | Proposal shares and quote chains; 10% in a followers space |
| segments | 5,000 | All active (importer). Half in a 0.3° city cluster, half over 3° |
| segment_efforts / segment_tracks | 767,747 / 153,550 | The hottest segment has 18,254 efforts; 1% are implausibly fast; 2% of tracks are excluded from leaderboards |
| club_members | 3,738 | 5 clubs; the first has 2,474 confirmed members |
| labels | 38 | `!takedown` / `!hide` from the trusted labeler |

The full seed took 434 s on a laptop (Apple Silicon, shared with other builds). The slowest steps were likes (81 s), efforts (101 s),
segments indexed in 8 parallel lanes (76 s) and posts indexed one at a time (55 s). The database came to 3.5 GB.

The seed above had no import batches or cards (the current seed adds them; see "Timeline at scale"), and has no group pairs, activity invites, dive sites or trail reports. Reads that depend on those tables are
measured against empty tables here.

## Results

The *JIT on* column is a stock `postgres:17` (`jit = on`, `jit_above_cost = 100000`), which is what the compose file runs and what a
default managed Postgres runs. *JIT off* is the same data and code with `ALTER DATABASE appview SET jit = off`. *Custom plans* adds
`plan_cache_mode = force_custom_plan` on top of JIT off (see problem 2). Times are milliseconds per request, end to end through Ktor.
Statement counts are per request. The machine was shared with other Gradle builds, so treat differences under about 20% as noise.

| Read | Viewer | JIT on p50 / p95 | JIT off p50 / p95 | Custom plans p50 / p95 | Statements | Slowest statement, JIT off | Response |
|---|---|---:|---:|---:|---:|---:|---|
| getTimeline p1 | average | 8,812 / 10,608 | 299 / 382 | 676 / 702 | 37 | 90 | feed=30 |
| getTimeline p1 | heavy | 12,543 / 43,950 | 461 / 491 | 793 / 827 | 23 | 342 | feed=30 |
| getTimeline p1 | follower of popular | 10,731 / 13,815 | 243 / 292 | 722 / 749 | 39 | 68 | feed=30 |
| getTimeline p11 | average | 870 / 8,340 | 240 / 264 | 736 / 768 | 39 | 74 | feed=30 |
| getTimeline p11 | heavy | 1,060 / 1,248 | 505 / 524 | 806 / 831 | 23 | 346 | feed=30 |
| getAuthorActivities own | average | 29 / 45 | 32 / 44 | 206 / 220 | 20 | 15 | activities=30 |
| getAuthorActivities followed | average | 173 / 185 | 188 / 214 | 353 / 374 | 22 | 110 | activities=30 |
| getAuthorActivities popular | stranger | 175 / 348 | 184 / 199 | 349 / 364 | 22 | 102 | activities=30 |
| getAuthorActivities popular | follower | 260 / 508 | 207 / 220 | 368 / 383 | 22 | 113 | activities=30 |
| getAuthorActivities popular | mutual | 196 / 208 | 206 / 218 | 366 / 392 | 22 | 109 | activities=30 |
| getAuthorActivities popular | logged out | 344 / 372 | 362 / 387 | 292 / 314 | 20 | 230 | activities=30 |
| getActivity public+details+gear | stranger | 22 / 213 | 22 / 220 | 200 / 215 | 18 | 4 | comments=0 |
| getActivity public+details+gear | follower | 17 / 20 | 25 / 34 | 199 / 217 | 18 | 4 | comments=0 |
| getActivity public+details+gear | mutual | 18 / 24 | 20 / 35 | 199 / 212 | 18 | 4 | comments=0 |
| getActivity public+details+gear | logged out | 14 / 58 | 14 / 69 | 56 / 62 | 17 | 3 | comments=0 |
| getActivity followers tier | follower | 20 / 25 | 26 / 48 | 198 / 210 | 18 | 6 | comments=0 |
| getComments thread page (54) | follower | 60 / 223 | 71 / 235 | 752 / 781 | 27 | 4 | comments=30 threads=30 |
| getComments thread page (54) | stranger | 44 / 71 | 72 / 86 | 750 / 781 | 27 | 4 | comments=30 threads=30 |
| getComments thread page (54) | logged out | 29 / 120 | 51 / 134 | 368 / 388 | 26 | 4 | comments=30 threads=30 |
| getLikes (219) | stranger | 7 / 22 | 9 / 27 | 34 / 36 | 5 | 4 | likes=30 |
| getLikes (219) | logged out | 9 / 37 | 8 / 24 | 22 / 28 | 5 | 4 | likes=30 |
| getProfile popular | stranger | 53 / 96 | 59 / 79 | 57 / 59 | 16 | 37 | sports=2 |
| getProfile popular | follower | 54 / 97 | 60 / 115 | 58 / 63 | 16 | 38 | sports=2 |
| getProfile popular | logged out | 45 / 84 | 51 / 58 | 36 / 41 | 9 | 37 | sports=2 |
| getProfile own | average | 7 / 10 | 9 / 10 | 25 / 28 | 7 | 4 | sports=2 |
| getFollowers popular (5013) | stranger | 16 / 36 | 18 / 40 | 38 / 43 | 17 | 8 | followers=30 |
| getFollowers popular (5013) | logged out | 8 / 13 | 8 / 16 | 8 / 12 | 8 | 4 | followers=30 |
| getFollows heavy (2043) | average | 21 / 30 | 21 / 30 | 40 / 52 | 17 | 9 | follows=30 |
| getSegmentLeaderboard all-time | logged out | 1,643 / 1,998 | 1,628 / 1,739 | 509 / 537 | 39 | 515 | entries=30 boards=1 |
| getSegmentLeaderboard all-time | average | 2,197 / 13,196 | 1,841 / 2,088 | 1,710 / 1,745 | 40 | 498 | entries=30 boards=1 |
| getSegmentLeaderboard following | average | 1,355 / 12,160 | 689 / 874 | 1,239 / 1,290 | 40 | 469 | entries=30 boards=1 |
| getSegmentLeaderboard following | heavy | 1,338 / 1,532 | 962 / 1,065 | 1,458 / 1,494 | 40 | 468 | entries=30 boards=1 |
| getSegmentLeaderboard ageGroup | average | 5,848 / 13,616 | 4,685 / 5,956 | 1,755 / 1,777 | 40 | 1,378 | entries=30 boards=1 |
| getSegmentMayors | logged out | 553 / 586 | 518 / 545 | 215 / 230 | 7 | 339 | entries=30 boards=1 |
| getSegmentMayors | average | 22,532 / 27,916 | 1,190 / 11,368 | 10,447 / 10,669 | 8 | 395 | entries=30 boards=1 |
| searchSegments city box | logged out | 50 / 60 | 47 / 52 | 21 / 23 | 9 | 36 | segments=30 |
| searchSegments city box | average | 30 / 42 | 26 / 33 | 31 / 38 | 9 | 19 | segments=30 |
| searchSegments 1° box | average | 50 / 59 | 42 / 56 | 51 / 61 | 9 | 28 | segments=30 |
| getActivitySegments | author | 610 / 871 | 406 / 477 | 725 / 744 | 24 | 96 | efforts=5 |
| getActivitySegments | stranger | 611 / 700 | 406 / 424 | 740 / 773 | 23 | 95 | efforts=5 |
| getClubFeed | member | 1,960 / 2,296 | 675 / 704 | 855 / 880 | 20 | 643 | activities=30 |
| getClubStats | member | 78 / 108 | 77 / 99 | 100 / 108 | 11 | 20 | sports=4 |
| getClubLeaderboard run | member | 54 / 60 | 48 / 57 | 68 / 74 | 11 | 17 | entries=30 |
| checkAccess followers | follower | 2 / 5 | 2 / 4 | 4 / 5 | 4 | 0 | read=true,write=false |
| checkAccess mutuals | mutual | 5 / 6 | 4 / 5 | 6 / 9 | 5 | 2 | read=true,write=false |
| checkAccess mutuals | stranger | 3 / 3 | 2 / 2 | 4 / 4 | 4 | 0 | read=false,write=false |
| searchActors 'athlete12' | average | 22 / 139 | 19 / 22 | 38 / 44 | 11 | 11 | actors=30 |
| searchActors 'Athlete 77' | average | 16 / 22 | 15 / 19 | 32 / 35 | 11 | 6 | actors=30 |

Each viewer, picked from the seed by `Subjects.kt`:

- **average**: the athlete closest to the median of 60 follows.
- **heavy**: follows 2,043 athletes.
- **popular**: the most followed athlete, with 5,013 followers. It is read by a **stranger** (neither follows the other), a
  **follower** and a **mutual**, none of whom is in any block, mute or label.

`checkAccess` is the managed-space call a PDS makes for one reader. The comment thread is the activity with the most top-level comments
(54).

## Problems, ranked by impact

### 1. Postgres JIT compiles every big privacy query, for 2 to 8 s per statement

The privacy predicates make the planner's cost estimates huge: the timeline's posts query is costed at 1.15M. Every estimate is over
`jit_above_cost` and `jit_optimize_above_cost`, so each execution compiles, optimizes and inlines over 1,000 LLVM functions, which
takes 2.4 to 7.8 s, and then runs in 10 to 200 ms. Exposed's statements aren't cached long enough for that compile to pay off. This
alone makes every timeline page take 9 to 13 s, the following leaderboards about 2.6 s more, and the club feed 1.3 s more.

```
-- getTimeline p1 / average: the posts page (postRows), median 6,994 ms
Limit  (cost=2796.08..1157211.03 rows=19) (actual time=6009.157..6031.863 rows=30 loops=1)
  ->  Nested Loop Anti Join  (...) (actual time=171.928..194.628 rows=30 loops=1)
        ...
JIT:
  Functions: 1291
  Options: Inlining true, Optimization true, Expressions true, Deforming true
  Timing: Generation 51.067 ms, Inlining 82.113 ms, Optimization 2764.085 ms, Emission 3135.875 ms, Total 6033.140 ms
Execution Time: 6086.597 ms
```

The plan tree under the `Limit` finishes in 195 ms; the other 5.8 s is JIT. With JIT off, the same statement runs in 11.5 ms.

**Fix: turn JIT off for the AppView's connections.** This is Postgres-only, and it is connection config rather than a migration (the
database name differs per deploy). In `DatabaseFactory`, when the URL is `jdbc:postgresql:`, set Hikari's
`connectionInitSql = "SET jit = off"`, or `ALTER ROLE appview SET jit = off` in the deploy. Expected gain, measured: timeline p1 goes
from 8.8 to 12.5 s down to 0.24 to 0.46 s, and Mayors (average) from 22.5 s down to 1.2 s at p50. Raising `jit_above_cost` would work
too, but these costs are already inflated by misestimates (problem 2), so no threshold is safe.

*Verification:* this changes no results. The test suite runs on H2, which never sees the setting. Rerun the harness to confirm the
latency.

### 2. Per-row privacy subqueries make the planner guess 1 row, then pick nested-loop plans that blow up (Mayors: 18 s for one statement)

`visibleTo` for a signed-in viewer is an OR of tiers. Each tier is a correlated `EXISTS` over `follows`, and inside it sit
`effectiveFollow()` (two more `EXISTS`) and `blocked()` (an `EXISTS` over an OR of two pairs). Postgres gives each correlated `EXISTS`
a fixed selectivity guess, and the guesses multiply. The Mayors query for the average viewer estimates 205 efforts on the segment, then
83, then 1, when there are 1,503. With an outer side of "1 row", a nested loop that seq-scans `segment_tracks` on every iteration looks
cheapest:

```
-- getSegmentMayors / average: per-athlete effort counts on the hottest segment, 14,800 ms median (22,263 ms in EXPLAIN)
Nested Loop  (cost=1852532.69..1869426.05 rows=1) (actual time=180.714..19991.472 rows=1425 loops=1)
  Join Filter: ((segment_efforts.track_uri)::text = (segment_tracks.uri)::text)
  Rows Removed by Join Filter: 108035883
  ->  Nested Loop  (cost=1852532.69..1861489.68 rows=1) (actual time=180.594..225.135 rows=1449 loops=1)
        ->  Merge Anti Join  (...rows=81) (actual ... rows=1449 loops=1)
              ->  Bitmap Heap Scan on segment_efforts  (cost=1060.86..1852385.13 rows=205) (actual ... rows=1503 loops=1)
  ->  Seq Scan on segment_tracks  (cost=0.00..6052.50 rows=150709) (actual time=0.002..8.066 rows=74560 loops=1449)
        Filter: (NOT leaderboard_excluded)
```

The logged-out viewer's query is just `visibility = 'public'`, so it gets a sane plan for the same board: 553 ms in all.

The same estimate collapse explains why the in-app medians sit far above EXPLAIN of the same SQL with literal values. pgjdbc switches to
server-prepared statements after 5 executions, and Postgres then may adopt a *generic* plan, whose estimates are worse still. The
ageGroup board's slowest statement takes 1,378 ms in the app and 197 ms in EXPLAIN; Mayors (average) is bimodal, p50 1.2 s and p95
11.4 s, with JIT off. With `plan_cache_mode = force_custom_plan`, every execution
plans with the real values. That fixes the boards whose generic plans were the bad ones: ageGroup goes from 4.7 s to 1.8 s, and the
logged-out leaderboard from 1.6 s to 0.5 s. But Mayors (average) then takes 10.4 s on *every* call, because the custom plan is the
18-second nested loop above. And planning these predicates turns out to be expensive in its own right: `getActivity` goes from 20 to
200 ms, and the comment thread page from 70 to 750 ms, with the same statements and the same plans.

**Fix A: compute the viewer's follow and block sets once per request, as uncorrelated subqueries or arrays.** For a known viewer `V`,
`admits` can be written without correlating to the row's author:

```
visibility = 'public'
OR author = V
OR (visibility = 'followers' AND author IN (effectivelyFollowedBy(V)))
OR (visibility = 'mutuals'   AND author IN (effectivelyFollowedBy(V)) AND author IN (effectiveFollowersOf(V)))
AND author NOT IN (SELECT subject_did FROM blocks WHERE author_did = V UNION ALL SELECT author_did FROM blocks WHERE subject_did = V)
```

`effectivelyFollowedBy` already exists and keeps `effectiveFollow()` inside. `effectiveFollowersOf(V)` is the mirror: `follows` where
`subject_did = V`, with `effectiveFollow()`. Each is computed once (a hashed SubPlan) instead of once per row, and the planner estimates
it from real statistics. This is H2-portable. It applies only to `visibleTo(viewer: Did?)`; the per-row-viewer overload (like givers)
stays correlated. `blocks.author_did` and `subject_did` are `NOT NULL`, so `NOT IN` has no NULL trap.

Measured by rewriting the captured statements' viewer-constant `EXISTS` this way (see Tools) and comparing on the same
database, JIT off, minimum of 2 runs, same result rows in every case:

| Statement | Correlated | Rewritten |
|---|---:|---:|
| Mayors counts, average viewer | 18,293 ms | 119 ms |
| Author activities likes hydrate, follower viewer | 205 ms | 28 ms |
| Activity segments rank count, stranger | 65 ms | 38 ms |
| Leaderboard page, average, all-time | 305 ms | 278 ms |
| Timeline p1 posts / activities, average | 11 / 34 ms | 11 / 32 ms |
| Leaderboard following, heavy viewer (2,043 follows) | 307 ms | **1,334 ms** |
| Timeline p1 reposts, heavy viewer | 609 ms | **3,388 ms** |

Uncorrelated `IN` isn't a win everywhere: for a viewer who follows 2,000 athletes, the hashed set is large, and the planner sometimes
picks a worse join order. So land it per query, guarded by the harness: Mayors, boards and `getAuthorActivities` first. Leave the
timeline's author filter as it is, since it already uses `ownOrFollowed` with an uncorrelated `IN`. The alternative is to read the sets
into Kotlin once per request and bind them as one array parameter, `author = ANY(?)`. That is Postgres-only unless Exposed's array
`anyFrom` is confirmed to render on H2 too (H2 2.x has arrays, but check `TestH2`). It also stays one parameter however many athletes
the viewer follows, which matters because of the comment in `Views.timeline`.

**Not a fix: `plan_cache_mode = force_custom_plan`.** As measured above, it trades a few bad generic plans for planning cost on every
call (+150 to 700 ms on ordinary reads) and keeps the bad custom plans. Leave the default. The planning cost is a second reason for fix
A: each correlated `EXISTS` chain is planned anew wherever `visibleTo` appears, and a page query holds dozens of them.

*Verification for A:* `RuleParityTest` already checks `SpaceAccess.canRead` against `visibleTo`'s tier admission for every combination
of follow, approval and block between two athletes. Run it plus `ActivityVisibilityTest`, `BlocksTest`, `FollowRequestsTest`,
`DetailVisibilityTest`, `SegmentLeaderboardsTest`, `SegmentMayorsTest`, `CommentThreadsTest`, `QuoteChainsTest` and `TimelineRepostsTest`
unchanged. Then rerun the harness on Postgres. Its result-row comparison catches any set difference at scale. Those tests cover the
semantics only on H2, so it's worth running the same privacy suites against the loadtest Postgres once before landing.

### 3. Segment leaderboards scan the whole board 4 times, then run one query per entry (1.6 to 4.7 s)

*Fixed (fix A), see "After fix 3".*

`leaderboard` computes the same aggregate over every rankable, visible effort on the segment 4 times per request:

1. `boardsOf` counts per type.
2. The page itself (`bests`).
3. `ahead` counts athletes ahead of the first entry.
4. `before` counts athletes ahead, breaking ties.

Each pass does the full privacy check on about 12,000 efforts, at 300 to 500 ms each, or 1.4 s for the ageGroup board. On top of that,
`effortViews` runs one `SELECT MIN(elapsed_s)` per (athlete, segment) pair on the page. That is an **N+1: 30 extra statements per page**,
which is why a leaderboard request runs 39 to 40 statements. Mayors does the same, with 3 full passes and 7 to 8 statements.

```
-- getSegmentLeaderboard all-time / logged out: the page query, 516 ms median
Limit  (actual time=138.263..148.925 rows=30)
  ->  Sort ->  GroupAggregate  (actual ... rows=4817)
        ->  Nested Loop Semi Join  (actual ... rows=12083)
              ->  Gather Merge -> Merge Anti Join ... (7 levels of anti joins: actors.status, labels x3, blocks, prefs, exclusions)
                    ->  Bitmap Heap Scan on segment_efforts  (rows=12953)  Rows Removed by Filter: 5494
```

**Fix A (H2-portable query rewrite):** compute the board once:

```sql
SELECT author_did, best, RANK() OVER (ORDER BY best), ROW_NUMBER() OVER (ORDER BY best, author_did)
FROM (bests ...) b
```

Window functions work on both H2 and Postgres. Read the page, its competition ranks and the total from that one result, and drop the
separate `ahead`/`before` counts. The board list (`boardsOf`) can come from the same scan when no board is requested, with
`GROUP BY e_bike, sport` over the same filtered rows. Batch `effortViews`' bests as one
`GROUP BY author_did, segment_uri ... WHERE author_did IN (...) AND segment_uri IN (...)`, keeping only the pairs on the page. Expected:
40 statements down to about 8, and 1.6 to 1.8 s down to about 0.5 s for the all-time board (one pass instead of four, no N+1).

**Fix B (denormalized, later):** keep each athlete's best per (segment, board type, effort tier) in a table the matcher maintains. A
viewer's board is then the minimum over the tiers they're admitted to, which turns a 12,000-row privacy check into about one row per
athlete. That's more work and needs its own review, because a best must still drop with the track, the activity, the setting and the
segment, as `deleteEfforts` does now.

*Verification:* `SegmentLeaderboardsTest` (ranks, ties, the earliest of equal times, brackets, following) and `SegmentMayorsTest`
unchanged, plus comparing the harness's leaderboard response bodies before and after.

### 4. Like and comment counts hash all 300,000 activities on every page (0.1 to 0.6 s per list)

`admittedLikes` and `admittedComments` join `likes` (or `comments`) to the subject table and filter
`likes.subject_uri IN (<page's uris>)`. Postgres doesn't carry that `ANY` across the join to `activities.uri`, so for any page whose like
count is more than a few hundred, it builds a hash of the entire `activities` table:

```
-- getAuthorActivities popular / logged out: viewer-likes hydrate, 230 ms median, 578 ms in EXPLAIN
Hash Join  (actual time=518.038..555.183 rows=3282 loops=1)
  Hash Cond: ((likes.subject_uri)::text = (activities.uri)::text)
  ->  Index Scan using likes_subject_idx on likes  (actual ... rows=3282)
        Index Cond: ((subject_uri)::text = ANY ('{...30 uris...}'))
  ->  Hash  (actual time=516.617..516.618 rows=300000)  Batches: 2  Memory Usage: 24164kB
        ->  Seq Scan on activities  (actual time=0.032..395.321 rows=300000)
```

**Fix (H2-portable predicate):** also constrain the subject side, `subject.uri inList uris`, wherever the like or comment side is
constrained. It is redundant, because the join condition already makes the two equal, so the semantics can't change. Measured with
the same statement: 472 ms down to 51 ms. Every activity list hydrates this way (`likeCounts`, `viewerLikes`, `commentCounts`), so the
gain applies to the timeline, profiles, club feeds and author pages. Expected: about −150 ms on `getAuthorActivities` for a popular
athlete, and it grows linearly with the activity count.

*Verification:* `PostInteractionsTest`, `CommentLikesTest`, `CommentThreadsTest`, `ActivityVisibilityTest` (counts per viewer), unchanged.

### 5. The club feed checks privacy on every member activity before sorting (0.7 s, linear in the club's size)

The club feed is ordered by `started_at DESC, uri DESC`. `activities` has only `(author_did, started_at)`, no global `started_at`
index, so Postgres fetches all 52,020 activities of the club's 2,474 members, runs the full privacy chain on each (73,670 privacy
subplan calls), then keeps the top 30:

```
-- getClubFeed / member, 643 ms median (JIT off)
Limit -> Sort  (top-N heapsort)  Sort Key: activities.started_at DESC, activities.uri DESC
  ->  Nested Loop Anti Join  (cost=1.40..8274091.83 rows=871) (actual time=45.912..1429.587 rows=52020 loops=1)
        ->  Seq Scan on club_members (rows=2474)
        ->  Memoize -> Index Scan using activities_author_batch_idx on activities (rows=21 loops=2474)
```

**Fix (H2-portable index, `db/migration`):** `CREATE INDEX activities_started_idx ON activities (started_at, uri)`. Postgres can then
walk it backward and stop after 30 rows that pass. Measured by creating it briefly on the loadtest database (then dropping it): 887 ms
down to 34 ms. The cost is one more index on the hottest write table. A separate step, not measured here: club feeds and the timeline
could share fix 2A's per-request sets.

*Verification:* `ClubViewsTest` (club feed order, prefs, hidden activities, blocks) unchanged; `MigrationVersionsTest` for the new
migration.

### 6. `getActivitySegments` ranks each effort with its own full-board counts (N+1 per effort, 0.4 s for 5 efforts)

*Fixed: `topRanks` reads every board's rank in one partitioned statement (see "After the reposts, board list and activity ranks
batch").*

`topRank` runs `ahead(...)`, a `COUNT(*)` over the whole board, plus an id check for **each** effort on the activity. On top of that
come `effortViews`' per-pair `MIN` queries (problem 3). An activity with 5 efforts runs 23 to 24 statements, and the time grows with
both the effort count and each segment's board size. **Fix:** with problem 3's single-pass board this becomes one windowed query per
segment, or batch all of the activity's segments into one `GROUP BY segment_uri, author_did` best table and rank in one pass. This is
H2-portable. *Verification:* `SegmentEffortsTest`, `SegmentLeaderboardsTest`.

### 7. Smaller things

- **Timeline reposts** (*fixed by batching, not an index; see "After the reposts, board list and activity ranks batch"*)
  (`api/Reposts.kt`) read every repost of every followed author, check each one's privacy, then sort. There's no
  index walk on `reposts.sort_at` across authors. With 2,000 reposts in all it takes 90 ms (average viewer) to 345 ms (heavy), and it
  grows linearly with repost volume. It's the next timeline cost after JIT. A `(sort_at)` index walk, like the activities query's
  `activities_sort_idx` plan, is the likely fix.
- **`getProfile`** spends about 37 ms on one statement for a popular athlete; it's fine at this scale.
- **N+1 check.** The timeline's 23 to 39 statements are batched per page (`hydrate`, `postViews` use `inList`), with no N+1. The only
  N+1s found are `effortViews`' bests (problems 3 and 6) and `topRank`'s per-effort counts (problem 6).
- **Fast paths that hold up.** `checkAccess` takes 2 to 5 ms; follower and follow lists of 5,000 and 2,000 take 8 to 21 ms;
  `getLikes`, 8 to 9 ms; `searchActors`, 15 to 19 ms; `searchSegments`, 26 to 47 ms; `getActivity`, 14 to 26 ms; the comment thread page,
  50 to 72 ms; club stats and the club leaderboard, 48 to 77 ms.
- **Write path, an aside.** Indexing took about 15 ms per segment with 8 lanes (about 74 ms one at a time) and about 18 ms per post. That
  is the indexer's normal path, not measured further.

## Mention suggestions (`feed.getMentionSuggestions`)

Asked each time typing pauses after an @ (feed/mentions), so it was measured before it shipped. A reduced seed (10,000 athletes, 60,000
activities, 60,000 comments, 5,000 segments, 100,000 efforts), medians of 30 calls, the quieter of two runs, on a machine that was
also running builds, so read them as upper bounds:

| Text after the @ | Statements | p50 ms (average / heavy) |
|---|---:|---:|
| none: the conversation and the places covered | 28 | 29 / 30 |
| `a`, which starts every one of the 10,000 handles | 25 | 77 / 92 |
| `athlete12` | 31 to 33 | 55 / 66 |
| `se`, which names thousands of segments | 53 | 67 / 66 |

- **One letter is the worst case.** `a` sorts all 10,000 matching accounts by match, nearness and handle: a sequential scan of `actors` and a
  top-N sort, 41 ms of execution for the heavy viewer. It grows with the number of accounts that start with a letter, and it is the same
  match sign-in's typeahead uses.
- **Planning outweighs running** on the activity's own statements (39 ms to plan, 1 ms to run, for the commenters), because of the tier and
  block subqueries. A prepared statement's plan is reused only after its fifth run on a connection.
- **An N+1 this found, fixed.** `searchPathNames` built the views of each segment group in its own round of about a dozen statements, 144
  in all for `se` (124 to 358 ms). It now builds every group's members in one round.

**In a club** (feed/mentions, clubs/club-discussions), measured on 2026-12-24 with 100,000 athletes whose handles all start with `a` and a
club of 7,603 members, PostgreSQL 17, `jit = off`, medians of 15 calls after 45 to warm up:

| Text after the @ | Statements | A club's thread, p50 ms | No club, p50 ms (average / heavy) | Before this change (average / heavy) |
|---|---:|---:|---:|---:|
| none | 10 (28) | 9 | 26 / 38 | 27 / 32 |
| `a`, which starts all 100,000 handles | 24 (31) | 69 | 189 / 483 | 365 / 429 |
| `athlete12` | 24 (30) | 60 | 56 / 70 | 49 / 77 |
| `se` | 33 (54) | 39 | 52 / 40 | 42 / 40 |

- **Ranking every match took 316 ms for one letter.** While enough accounts match by handle, no name can come before them, so one letter now
  ranks only the first by handle and whoever is near the writer. Longer text narrows by itself and is ranked whole, as before.
- **A reused plan undid that.** After five runs on a connection PostgreSQL kept one plan for every letter: 446 ms for the statement, against
  3 ms planned for the letter asked. `customPlanned` (`api/PlanCache.kt`) has it planned each time.
- **Without a club, one letter is still slow** for someone who follows 2,000 accounts (0.48 s, about what it was), most of it in working
  out whom they follow and who follows them.

## Short trail name searches (`feed.searchPathNames`)

Two letters took 0.5 to 1.2 s without a box, where three mostly took 0.1 s or less, on the Search tab and in the @ list, which waits
on this search. Measured on 2026-12-23 on the local stack's database (PostgreSQL 17, JIT off: 202,736 segments, 16,671 paths) by
calling `SegmentViews.searchPathNames` with a limit of 8 as a signed-in viewer, 6 warm-up calls and then the median of 11, the old
and new builds taking turns query by query. The machine was running other builds, so compare within a row.

**What the time was.**

- A two-letter pattern in the middle of a name, `%da%`, holds no whole trigram, so V52's index narrows nothing: its bitmap scan returned
  all 204,445 entries (400 ms), and the recheck then read 53,040 heap pages to keep 6,328 rows. The planner expects 8,146 rows from the
  index, so it picks that over a sequential scan, which takes 0.2 to 0.36 s for the same rows.
- A location doubled it for some queries (`da`, `se`, `oa`, `tr`, `ro`) because the statement ran twice. Nearest first, the first 100
  segments lay on too few trails to fill a page, so `bestHits` read a second batch, which scans everything again.

**The change** (`nameTiers` and `RankedRows`, `api/NameMatch.kt`). Under three characters, the segments are read in two tiers.
First, names with a word starting with the query (ranks whole, prefix and word), which the index does narrow by, a word's start
having trigrams of its own. Then, only if those don't fill the page, the mid-word matches, which all rank after them, matched
against the name joined with nothing so that no index applies. Their exclusion of word starts is over the joined name too:
PostgreSQL tries the cheaper condition first, and over the plain name that was the exclusion, run on every row, which took about
twice as long for `zz` and `ng`. The two are complements, and batches keep their sizes and offsets, so the rows and their order are
unchanged: all 60 responses compared (15 queries, each without a location, with one, and in two boxes) were byte-identical.

| Query | No location | Near | 0.2° box | 0.9° × 1° box |
|---|---:|---:|---:|---:|
| `da` | 538 → 44 | 1,028 → 61 | 1,084 → 140 | 1,409 → 168 |
| `wi` | 535 → 52 | 538 → 60 | 543 → 68 | 908 → 280 |
| `se` | 574 → 50 | 1,034 → 72 | 531 → 78 | 1,913 → 374 |
| `oa` | 598 → 39 | 1,187 → 54 | 760 → 304 | 2,663 → 820 |
| `st` | 608 → 60 | 655 → 65 | 786 → 197 | 1,799 → 214 |
| `tr` | 581 → 75 | 1,062 → 133 | 621 → 199 | 2,053 → 752 |
| `ro` | 647 → 340 | 1,222 → 647 | 553 → 283 | 3,252 → 2,410 |
| `zz` | 505 → 188 | 500 → 194 | 499 → 37 | 514 → 656 |
| `ng` | 599 → 247 | 721 → 253 | 630 → 110 | 1,096 → 819 |
| `d` | 1,569 → 538 | 923 → 329 | 1,077 → 397 | 4,359 → 1,054 |

Milliseconds, before → after; the `zz` and `ng` afters come from a later run, with the exclusion over the joined name. For scale,
unchanged in both builds: `dai` 19 to 35, `win` 39 to 99, `bear` 21 to 250, `tra` 72 to 670 and `roa` 300 to 1,250.

**Measure with bound parameters.** `EXPLAIN` with the values written in picked the cells-first plan for a boxed two-letter query, while
the AppView's prepared statement picked the full index scan (470 to 500 ms for a 0.2° box). Joining the name with nothing in every case,
boxed or not, is what gave the boxed columns above.

**What's left.**

- A pair that starts few words (`zz`, `ng`) still reads every segment once, 0.19 to 0.25 s. In a box a degree wide, `zz` got slower
  (0.51 to 0.66 s), since it now drives from the box's cells. Narrowing these needs an index over pairs of letters: `pg_bigm` isn't
  in the image, and a GIN index over an array of pairs would need a PostgreSQL-only function and predicate.
- A pair that starts a word in most names (`ro`: 58,000 of them) sorts them all, as `roa` does.
- `feed.searchSegmentNames` and `feed.searchSiteNames` match the same way: see the next section.

## Short segment and site name searches (`feed.searchSegmentNames`, `feed.searchSiteNames`)

The race course picker (segment names) and map browse and the @ list (site names) match as trail names did. Measured on 2026-12-24
on a throwaway PostgreSQL 17 (JIT off) holding a copy of the local stack's `public` schema (202,737 segments). The local database has
12 sites, so sites were seeded into the copy, named after its segments: 20,000 and, in a second copy, 200,000. `SiteViews.searchNames`
was called with its default page and `SegmentViews.searchNames` for rides, 20 a page, as a signed-in viewer, 6 warm-up calls and then
the median of 11, the old and new builds taking turns query by query. The machine was running other builds, so compare within a row.

**What the time was.** As for trail names, a two-letter pattern gave the trigram index nothing to narrow by. The segment statement read
all 202,737 entries of `segments_current_name_trgm_idx` before narrowing by anything else. Sites showed the same: `da` near a point
took 276 ms in SQL, and 125 ms with the index kept out. At 20,000 sites every two-letter site query took under 60 ms. At 200,000 they
took 0.25 to 0.5 s without a box.

**The change.** Sites are read in two tiers, as trails are (`nameTiers` and `RankedRows`). Their pages are read by offset, so a page
past the word starts first counts them (`RankedRows`' `count`), one more query on those pages only. Segments stay one statement, which
under three characters matches the name joined with nothing (`nameHolds`), so the trigram index isn't used: a box's cells drive the
query, or the status index does. Two tiers don't suit segments, whose groups are ranked by their best member and ordered by the
nearest of all their matching members. Tried in SQL (near a point, no box, `EXPLAIN ANALYZE`), a tier of the groups holding a word
start took `da` from 340 to 14 ms and `oa` from 370 to 3 ms, but `ro` from 362 to 460 ms and `d` from 321 to 356 ms, since finding
those groups costs more than one pass when most names match.

All 192 responses compared (16 queries, each without a location, with one, and in two boxes, on the three data sets) were
byte-identical.

Sites, 200,000:

| Query | No location | Near | 0.2° box | 0.9° × 1° box |
|---|---:|---:|---:|---:|
| `da` | 274 → 14 | 268 → 13 | 108 → 13 | 163 → 92 |
| `wi` | 276 → 30 | 258 → 24 | 107 → 13 | 163 → 91 |
| `se` | 279 → 24 | 268 → 22 | 107 → 14 | 168 → 94 |
| `oa` | 357 → 7 | 334 → 6 | 107 → 22 | 170 → 89 |
| `st` | 341 → 29 | 346 → 28 | 107 → 15 | 181 → 87 |
| `tr` | 270 → 45 | 274 → 41 | 107 → 15 | 164 → 94 |
| `ro` | 360 → 190 | 343 → 175 | 110 → 18 | 178 → 102 |
| `zz` | 245 → 128 | 268 → 141 | 111 → 20 | 175 → 161 |
| `ng` | 304 → 174 | 287 → 182 | 126 → 27 | 167 → 183 |
| `d` | 506 → 107 | 494 → 110 | 124 → 21 | 222 → 145 |

At 20,000 sites the two-letter queries went from 56 ms or less to 31 ms or less, a few boxed ones up to 10 ms slower.

Segments:

| Query | No location | Near | 0.2° box | 0.9° × 1° box |
|---|---:|---:|---:|---:|
| `da` | 539 → 242 | 587 → 288 | 498 → 66 | 571 → 359 |
| `wi` | 596 → 266 | 558 → 265 | 505 → 109 | 576 → 342 |
| `se` | 568 → 284 | 500 → 234 | 509 → 152 | 667 → 388 |
| `oa` | 644 → 357 | 586 → 344 | 456 → 101 | 747 → 514 |
| `st` | 571 → 293 | 470 → 302 | 411 → 135 | 805 → 577 |
| `tr` | 532 → 215 | 445 → 211 | 432 → 69 | 594 → 313 |
| `ro` | 578 → 350 | 559 → 348 | 437 → 96 | 823 → 706 |
| `zz` | 485 → 233 | 507 → 201 | 483 → 52 | 567 → 197 |
| `ng` | 611 → 260 | 598 → 274 | 464 → 84 | 578 → 337 |
| `d` | 842 → 549 | 838 → 485 | 569 → 127 | 1,953 → 1,494 |

Milliseconds, before → after. Queries of three letters or more are matched as before. For scale, their segment timings ran from 7 to
560 ms (`dai` to `roa`), and the same statement's two medians differed by up to twice on small ones, which is the machine's noise.

**An index for the segment statement** (`V141__segment_name_search_index.sql`). A pair of letters still read every segment of the
sport: in a plan with a point and no box, about 280 of 375 ms read 55,700 rides from 35,000 table pages, to group and rank them on a
few narrow columns. `segments_name_search_idx` is on `(sport, status)` and carries the other columns the statement reads, so
PostgreSQL answers from 2,900 of its pages (an index-only scan). It takes 84 MB next to the table's 486 MB. `nameHolds` is still
needed: given the plain name, the planner still took the trigram index for `da` and `zz`. Timed as above on two copies of the data,
with the index and without it (PostgreSQL only, so H2 has none); all 64 responses were identical. `feed.searchPathNames`, which reads
the same table, also gave identical responses, and the index changed neither its plan nor its time.

| Query | No location | Near | 0.2° box | 0.9° × 1° box |
|---|---:|---:|---:|---:|
| `da` | 234 → 62 | 211 → 59 | 64 → 66 | 266 → 126 |
| `wi` | 311 → 64 | 196 → 67 | 63 → 65 | 273 → 131 |
| `se` | 251 → 76 | 212 → 76 | 66 → 65 | 336 → 194 |
| `oa` | 280 → 152 | 276 → 143 | 66 → 65 | 466 → 313 |
| `st` | 274 → 139 | 268 → 135 | 70 → 70 | 583 → 413 |
| `tr` | 215 → 71 | 207 → 72 | 64 → 68 | 310 → 176 |
| `ro` | 295 → 160 | 297 → 154 | 64 → 68 | 597 → 441 |
| `zz` | 185 → 49 | 180 → 53 | 61 → 52 | 182 → 50 |
| `ng` | 218 → 79 | 222 → 72 | 83 → 63 | 324 → 144 |
| `d` | 420 → 283 | 452 → 266 | 77 → 58 | 1,310 → 1,113 |

Milliseconds, without → with. The machine was quieter than for the table above, so the starting numbers are lower. Queries of three
letters or more take the same time either way (`dai` to `roa`, 3 to 330 ms). A small box is unchanged, since its cells drive it.

**What's left.**

- Pairs most names hold (`oa`, `st`, `ro`) still take 0.14 to 0.15 s near a point, spent grouping and sorting what they match. The
  race course picker, the only client, sends at least two letters, a point and a sport, and no box, so one letter (0.27 s near a
  point, 1.1 s in a box a degree wide) is reachable only by calling the API directly.
- A column the statement comes to read has to join the index, or the search reads the table again. An index-only scan also reads
  the table for pages changed since the last vacuum, so right after a large import it gains less until autovacuum has run.
- A rare pair (`zz`, `ng`) still scans the sites once, as it does the trail segments.

## The Inbox (`notification.listNotifications`, `notification.getUnreadCount`)

The count is asked for by every open app when it starts, on each return to it and every 5 minutes, and the list with each visit to the
Inbox (graph/inbox-updates), so both were measured before they shipped. A reduced seed (10,000 athletes, 60,000 activities, 109,307
comments), with two Inboxes made to be bad: `refused` has 50,000 mentions its policy refuses beside 18 it admits, and `unreadable` admits
everyone and has 28,183 mentions, most on activities it may not see. PostgreSQL 17, `jit = off`, medians after a warm-up:

| Read | Statements | p50 ms (refused / unreadable / average / popular) |
|---|---:|---:|
| `listNotifications` | 16 to 24 | 81 / 35 / 29 / 55 |
| `listNotifications`, 100 at a time | 17 to 24 | 78 / 115 / 28 / 58 |
| `getUnreadCount` since they last looked | 7 to 15 | 68 / 26 / 31 / 21 |
| `getUnreadCount` of everything | 7 to 14 | 74 / 100 / 21 / 32 |

- **Candidates first, and no more than 2,000 of them.** The first version joined every row to its comment, its three kinds of subject and
  the rules, then took a page: the planner expects those rules to pass one row, so it joined 69,000 of them one by one, in 14 s. `Listing`
  now takes the newest 300 rows the index entry alone doesn't rule out (the mention policy is judged on the writer kept in the row), judges
  only those, and goes on to 2,000 only when a page is still short. Past that the page comes back short with a cursor.
- **Planning cost four times what running did.** The judging statement names every rule for each kind of subject (261 subqueries): 115 ms to
  plan and 5 to 30 to run, planned again on every request, which put a page at 160 to 380 ms. With its candidates bounded one plan suits
  every athlete, so `genericPlanned` makes PostgreSQL keep it. The first five runs on each connection still plan.
- **The number of statements doesn't grow with the page.** The two more are `SET LOCAL` and its reset, twice when 300 rows weren't enough.
- **The backfill** (V140) of 130,000 comments took 5.1 s.

**With the texts that mention someone** (descriptions, posts, reports and bios beside the comments, `text_kind`), measured again on the
same reduced seed plus a `texts` Inbox where every other item is one of them. "Comments alone" is the same request from a session that
doesn't ask for `text-mentions`:

| Read | Statements | p50 ms (refused / unreadable / average / popular / texts) | Comments alone |
|---|---:|---:|---:|
| `listNotifications` | 8 to 23 | 70 / 39 / 23 / 37 / 45 | 53 / 35 / 23 / 37 / 44 |
| `listNotifications`, 100 at a time | 8 to 23 | 68 / 112 / 24 / 38 / 40 | 55 / 123 / 23 / not measured / 46 |
| `getUnreadCount` since they last looked | 7 to 13 | 64 / 14 / 47 / not measured / 40 | 50 / 16 / 37 / not measured / 33 |
| `getUnreadCount` of everything | 7 to 13 | 56 / 109 / not measured / not measured / 36 | 48 / 107 / not measured / not measured / 38 |

- **An Inbox of comments alone costs what it did**, and the texts add at most 17 ms, on the Inbox made to be bad.
- **Warm up long enough.** The plan is kept per connection after five runs, and the pool has ten: with the default warm-up the medians were
  160 to 430 ms, nearly all of it planning. These used `LOADTEST_WARMUP=90`, which runs into the rate limit near the end; those are the reads
  marked not measured.

**With clubs' threads and descriptions** (`club-mentions`), measured on 2026-12-24 with 100,000 athletes and a `clubs` Inbox: 50,000
mentions in the threads of the 20 clubs its athlete is in. "Before" is the AppView from before this change on the same database, its
Inbox of comments and other texts alone. Medians after 25 calls to warm up (40 for the earlier AppView):

| Read | p50 ms (clubs / average / popular / texts) | Before (average / popular / texts) |
|---|---:|---:|
| `listNotifications` | 59 / 18 / 27 / 37 | 22 / 32 / 44 |
| `getUnreadCount` since they last looked | 37 / 32 / 23 / 34 | 39 / 21 / 39 |
| `getUnreadCount` of everything | 35 / not noted / not noted / not noted | 32 / 29 / 43 |

- **A club was checked per item.** Whether the athlete reads each item's club was asked once an item: 157 statements and 144 ms for a page,
  145 and 126 ms for the count. Their clubs are now read once for the request (`discussionsReadBy`): 26 and 14 statements.
- **The two Inboxes made to be bad stay slow to count**: 102 ms (`refused`) and 135 ms (`unreadable`), 166 and 173 ms for everything. The
  earlier AppView took 72 and 138 ms, and 114 and 171 for everything, so only `refused` got slower. It warmed up for longer, which may be
  part of that.
- **A page of a thread with mentions**: `getComments` takes 49 ms for 50 comments and `getThreads` 56 ms, 20 statements each.
- **Rolling back is safe.** The earlier AppView, run against this database (V143, 50,000 thread and 20 description rows), answers the list
  and the count and shows none of them.

**With what others did** (`inbox-reactions`: likes, reposts, quotes, follows, approvals and joins), measured on 2026-12-25 on the reduced seed
(316,417 likes, 748,725 follows) with a `liked` Inbox: 50,000 likes, 3,000 on the newest of its athlete's 501 rides and 94 on each other.
`LOADTEST_VIEWERS=liked`, medians after 15 calls to warm up; "First" is the first version, and `average` was measured on it alone:

| Read | p50 ms (liked) | First (liked / average) | Comments alone (liked) |
|---|---:|---:|---:|
| `listNotifications` | 152 | 457 / 34 | 24 |
| `listNotifications`, 100 at a time | 300 | 1,418 / 36 | 21 |
| `getUnreadCount` since they last looked | 66 | 126 / 35 | 27 |
| `getUnreadCount` of everything | 67 | 139 / 39 | 17 |

- **The things come first, then who.** Grouping 50,000 likes by what they are on is an index-only read of 13 ms. The newest things' latest
  shown like takes 3 ms, since each is found from its newest down.
- **A plan kept for any things read the whole Inbox.** Who liked a page's things took 331 ms on the generic plan and 98 on its own, so it is
  `customPlanned`. The statement for each thing's latest like is not: planning it takes 20 ms and running it 4.
- **Everything else walked past the likes.** The candidates for comments, texts and follows are read newest first, through all 50,000 likes,
  up to three times a request. V146's partial index leaves likes and reposts out, and the query says so in words PostgreSQL can match
  (`NOT_GROUPED`): the judging statement went from 42 to 8 ms.
- **No more than 500 of a thing's likes are judged** (`MOST_JUDGED`), at some 18 µs each, and the row says "499+ others" past that. That
  bounds what one very liked ride costs. Of a page's 152 ms, 92 still go to judging some 3,100 likes, so an Inbox with about a hundred on
  every row stays over the 100 ms we aimed for. A lower limit would make ordinary rows inexact, and a stored count can't be used, since who
  is counted depends on blocks, mutes and tiers when it is read.
- **The backfill** (V145) of those likes, follows and the rest took 54 s, on a machine busy with other builds; about 1.1 million rows, two
  thirds of them follows. It is one transaction, so stopped midway it starts again from nothing.

## Tools

The `EXPLAIN` statements and plans are in the harness output, under `server/appview/build/loadtest/` by default. The rewrite
experiments under problem 2 used a small script that turns viewer-constant follow and block `EXISTS` in a captured statement into
uncorrelated `IN`, then runs both versions with `EXPLAIN (ANALYZE)` and compares their result rows. It isn't committed, because it
rewrites SQL text; the real change belongs in `TierAccess.kt`.
