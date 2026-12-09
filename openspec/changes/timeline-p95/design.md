# Design

## Context

The timeline after timeline-at-scale (archived `2026-12-09-timeline-at-scale`, design D2 to D6): `Views.timeline` reads activities through `TimelineWalk` (per author up to 50 follows, past page 1 up to 500, else the walk over every activity), import cards through `PageCards`, posts and reposts beside them, then hydrates the page (like and comment counts, reposts, quotes). The figures below come from the last run's statement log and plans at 100,000 athletes (`build/lt-r-all/statements.txt`, `plans/`), the "Chosen" column of `docs/perf/appview-read-path.md`. The database they ran on has been removed. The seeder rebuilds it (about 45 minutes, 34 GB), and the harness already forces each read (`LOADTEST_PER_AUTHOR`, `LOADTEST_SCOPED_ADMITS`) and saves bodies.

Since that run, `main` changed the code these fixes touch, without changing what it reads: `TimelineWalk` now counts each followed athlete once (`followedByViewer()` leaves out a follow of oneself, `follows` counts distinct subjects, `cutoffs` keeps one entry per author), since two follow records of one athlete raised the floor and cut pages short; `PageCards.activityPage` and `TimelineWalk.newest` page through the shared `fillKeysetPage`, `GrowingReads` and `keysetPage` (`api/Paging.kt`); the timeline's rows come from `listedActivityRows(viewer, visible = timelineVisibleTo(viewer))`; and `effectivelyFollowing(author)` (`api/ActorDetails.kt`) is the where-clause of `effectivelyFollowedBy`. The numbers above predate this, which is one more reason the baseline (D1) is taken on the current code.

What each slow page spends, in milliseconds:

| Viewer (follows), page | SQL | Floor | Card window | Likes | Comments | Posts | Reposts |
|---|---:|---:|---:|---:|---:|---:|---:|
| importer follower (246), 2 to 11 | 333 to 367 | 162 to 165 | 44 to 47 | 16 to 50 | 8 to 22 | 17 | 16 to 17 |
| follower of popular (14), 1 | 292 | 20 | 52 | 105 | 68 | 6 | 5 |
| heavy (2,007), 1 and 11 | 312 to 318 | n/a | 40 to 63 | 16 | 8 | 79 to 82 | 45 + 16 |
| average (13), 1 and 11 | 254 to 256 | 10 to 13 | 61 to 67 | 81 to 87 | 35 to 37 | 4 | 4 |

The causes, read from the plans:
- **Floor.** For each follow, the cutoff subquery's tier condition is an `OR` over visibilities, so Postgres reads the author's rows through a `BitmapOr` on `activities_author_visibility_sort_idx`. That fetches every one of their ~69 rows (about 950 buffers per author) and sorts them to find the k-th. timeline-at-scale tried forcing an ordered scan of `activities_author_sort_idx` under the same full predicate and found it 25 times worse: each row passed through every anti-join and label check before the scan could stop.
- **Card window.** `cardsBefore`'s `DISTINCT author_did, import_batch … posted_at >= lowest` uses `activities_backfilled_batch_idx (author_did, import_batch, posted_at)` with `posted_at` as its only index condition, so it scans the whole partial index, every importer's batches, and filters the follow set per entry (3,949 entries for 738 kept).
- **Follow set.** For the heavy viewer, each statement that names follows rebuilds the effective-follow set as a subplan (1,992 follows with approval and block checks, 6 to 21 ms each). The post page, the repost walk, the repost page, the card window and the activity walk each do it.
- **Likes.** For the follower of a popular athlete, 4,933 likes on 30 activities each pass four label probes, two account status probes and three block probes, about 20 µs a like. The `follows` check for non-public tiers runs once per distinct giver (1,586 loops), so givers repeat about three times across a page.

## Goals / Non-Goals

**Goals:**
- Every measured page under 300 ms p95 at 100,000 athletes, or as close as fixes that pass the gate get it, with the rest recorded.
- Each fix stands alone and can be dropped if it fails its measurement.

**Non-Goals:**
- Stored like or comment counts, and fan-out-on-write (see the proposal).
- Author pages, posts outside the timeline, and the filtered timeline: they share some predicates, but only the timeline is measured here. Where a shared predicate gains a set form, existing callers keep the per-row one.
- Changing `TimelineWalk`'s thresholds, unless a fix moves the crossover and the harness shows it.

## Decisions

**D1. Gate and order.** Rebuild the 100,000-athlete seed once and keep it (`LOADTEST_SKIP_SEED`) for every run. Take a baseline on the current code first, since the machine's load changes the numbers. Then each fix runs as its own column beside the baseline in the same sitting, as timeline-at-scale's last table did. A fix lands only if `diff -r` of `bodies/` against the baseline is empty and no viewer's p95 is slower beyond noise (5% or 10 ms, whichever is larger, rechecked once before reverting). The order is D2, D3, D4, D5: cheapest and most certain first, so later columns measure on top of what landed.

**D2. The floor is a guess, checked by the page read.** Today the floor is exact: each author's k-th row under the full predicate. That exactness is what makes it read every row. Instead:
- Guess each author's k-th row from a cheap predicate: their rows before the cursor in a tier the viewer may be admitted to (`public` and `followers` for every follow, `mutuals` only where they follow back, the tier rule `timelineVisibleTo` passes to `tierAdmits`, `api/TierAccess.kt`). Read it in index order and stop at k, with no label, member, recording or block checks. A covering index `(author_did, sort_at, visibility)` (or the existing `(author_did, sort_at)` if the plan shows a short heap walk is fine) makes this a few index entries per author.
- Read the page above the floor with the full predicate, as now. The cheap predicate admits a superset of the full one, so each author's guessed k-th row is no older than the true one, and the floor may be too high. Correctness then comes from the page read, not the floor. If at least a page of rows lies above the floor, the newest page of them is exactly the rule's page, because every row of the true page is at or above the page-th newest row found. If fewer, lower the floor (k doubled, as `GrowingReads` grows `fillKeysetPage`'s reads) and read again. Below that, use the walk without a floor once k reaches the page size.
- The guess keeps `main`'s one-entry-per-author rule: it reads authors from `followedByViewer()` (distinct, the viewer left out and added once on their own), since the floor counts entries as authors, and a duplicate would raise it as the bug fixed in `302b00ea` did.
- Why this isn't the 25× case: the ordered scan stops after k index entries because no per-row anti-join sits in it. Those checks run only in the page read, over rows above the floor.
- *Alternative:* keep the exact floor and add `visibility` to an index so the `BitmapOr` becomes three ordered scans merged. Rejected: Postgres 17 can't merge ordered scans of an `IN` list on a middle index column, so it still reads and sorts, and the full predicate's checks still run per row.

**D3. Card window by author and post time.** Add a PostgreSQL-only partial index `(author_did, posted_at) WHERE import_batch IS NOT NULL AND sort_at < posted_at` (`db/vendor/postgresql`, next free version). `cardsBefore` adds `TimelineWalk.named(Activities.authorDid)` to the window's condition, so up to 500 follows it is one range per named author. Above 500, `named` is `TRUE`, and the measurement decides between the global scan and one more partial index led by `posted_at`. `cardBatches` for decided keys already seeks by `(author_did, import_batch)` and stays as it is.
- *Alternative:* reorder the existing index to `(author_did, posted_at, import_batch)`. Rejected: `decide` reads by `(author_did, import_batch)`, which that order would slow.

**D4. Follow set once per request.** `TimelineWalk` already reads the followed DIDs for `named` (from `followedByViewer()`: distinct, without the viewer). It reads them once per request in every case, and `follows` becomes their count (one statement fewer). A statement that names the viewer's own rows through the follow set keeps doing so: the viewer is added to the list explicitly, as `named` does, never assumed from a follow of oneself. Statements that today embed `effectivelyFollowedBy(viewer)` as a subquery take the list instead (`inList`, which the driver sends as an array). That covers the walk's author condition, the post and repost reads and the card window. On H2 the list is the same as the subquery, so tests compare the two (`forced`-style switch). The heavy viewer is the risk: a 2,000-element list may tempt the planner into per-author bitmap scans for the walk over every activity, the plan that was 1,415 ms. So the walk keeps the subquery form above `PER_AUTHOR_MAX` unless the harness shows the list no slower there. Each statement is switched only where its own numbers improve.

**D5. Counts check each distinct giver once.** `likeCounts` and `commentCounts` (`api/InteractionCounts.kt`) become two steps in one transaction. They are shared: activity views (`Views.hydrate`), post views (`PostCounts`) and club discussion threads (`ClubDiscussionViews`) all count through them, so the split applies to all three subjects and the parity test covers each. Likes count distinct givers per subject; comments count comment rows, so for comments step 1 returns `(subject, comment, giver)` rows rather than a grouped count:
1. The page's `(subject, giver)` pairs, with only the checks tied to the activity: the giver's tier check against the subject (`visibleTo(Likes.authorDid)`, per row as now), the hide and audience rules for comments, and blocks between giver and author.
2. The distinct givers from step 1, checked once each against what depends only on the giver and the viewer: account served, labels, blocks either way with the viewer, and mutes where the read applies them. The result is a set, and Kotlin counts the pairs whose giver passes.

Both steps are the existing predicates, applied to fewer rows. A parity test runs each count both ways over the full viewer matrix (spec: a set read once gives the per-row check's results).
- *Alternative:* read the viewer's blocks and mutes and all trusted labels into Kotlin lists and pass them as literals. Rejected as the default: the label table is small in the seed but unbounded in production, and timeline-at-scale's `viewerSets` showed that uncorrelated sets can trap the planner. Checking per distinct giver needs no new list of unbounded size.

## Risks / Trade-offs

- [A guessed floor too high for a viewer whose follows post mostly in tiers they can't see] → each lowering doubles k and rereads. The harness's sparse and importer-follower viewers, plus a test seeded with Only me and one-way Mutuals rows, check that this stays one or two rounds. Past the page size it falls back to the walk without a floor.
- [Two-step counts send up to a few thousand DIDs from step 1 to step 2] → they are sent as one array parameter, not text. If a page's distinct givers pass a measured bound (for example 5,000), use the single-statement form.
- [Plans differ between the seed and production data] → each change is a plan the harness measured on PostgreSQL 17 with JIT off. The perf doc records the plan's shape, so a later regression can be compared.
- [H2 runs none of the index or plan behaviour] → tests prove results only; timing is proven only by the harness, which is why every fix is gated on it.

## Migration Plan

One PostgreSQL-only index migration for D3, and possibly a portable one for D2's covering index. Both are created on deploy and need no backfill or requeue. Rolling back the code leaves harmless indexes; dropping them needs a new migration.

## Open Questions

- Whether D2 needs the covering index or reads `(author_did, sort_at)` well enough. The plan decides; either way the approach and tasks stay the same.
- Whether the heavy viewer's card window wants the `posted_at`-led index (D3, above 500 follows).
