# Design

## Context

`Views.timeline` builds `shown` (own or effectively followed authors as an uncorrelated subquery, the feed filter, and not muted) and `feedRows(viewer)`. That one is `visibleTo` (per-row `EXISTS` for follower, follow-back and blocks, plus `served`: account status and labels), `unhidden` (labels) and `shownInFeeds` (combined members and recordings). `cardedTimeline` then:

1. calls `cardBatches(rows)`: a `GROUP BY author, import_batch HAVING count >= 5` over every backfilled row matching all of the above;
2. reads the activity page with `notCollapsedInto(batches)`, one `OR` term per batch;
3. merges posts, reposts (already page-bounded by `timelineRepostPage`'s batches) and cards in Kotlin.

`importCardView` recounts a carded batch for its view. Posts and reposts are read beside the activities: `postPage` over `posts.rows and notRepostedLater(…)`, and `timelineRepostPage`, which walks followed reposts in doubling batches and filters each batch through `timelineReposts`, `laterTimelineRepost` and the post's own position; `postViews` then reads repost and quote counts per page.

**Measured (group 1, `docs/perf/appview-read-path.md`).** With import batches seeded and JIT off, every viewer misses the target: p50 0.3 to 0.8 s at 10,000 athletes and 2.1 to 11.8 s at 100,000. Three statements or groups of statements cause it:
1. `cardBatches`, about 0.1 to 0.3 s at 10,000 and 1.4 s at 100,000, for every viewer and page (D2).
2. The activity page query: PostgreSQL walks `activities_sort_idx` backwards over every activity and filters by author, because the follow set is a hashed subplan it can't turn into per-author index ranges. It's cheap for a heavy follower (whose authors' rows turn up often) and worst for viewers who follow few: 9.4 s and 868,924 rows read for the average viewer's page 11 at 100,000 (D5).
3. Post and repost reads: at 10,000, four statements of 49 to 75 ms on the average viewer's page (the post page, the repost walk, and repost lookups for one or two posts through the full post privacy chain), more than `cardBatches` (D6).

## Goals / Non-Goals

**Goals:**
- Numbers at a size and shape that exercise import cards and deep walks.
- Per-page import-card work bounded by the page, not by history.
- A cheaper per-row privacy check where measurement shows it's worth it, with identical results.

**Non-Goals:**
- Fan-out-on-write. A stored per-viewer timeline means a write per follower per activity, re-fanning on every tier change, follow, approval, block, mute and label, and a backfill per new follow. That's large and easy to get wrong for private tiers. It's justified only if the phase-1 numbers show that walking the followed athletes' activities by `sort_at` (not the checks on each row) misses the target for some viewer at 100,000 athletes. The perf doc will record that either way.
- Author pages, which fix 2A already measured.
- Any change in what a viewer sees.

## Decisions

**D1. Measure first, with a gate.** Phase 1 extends the seeder and runs the timeline on main.
- **Target:** p95 under 300 ms for every measured viewer on both pages at 100,000 athletes, PostgreSQL with JIT off as in production.
- If it's met and `cardBatches` is under 20% of the request, phases 2 and 3 are skipped. The change closes with the measurement recorded.
- Otherwise the statement log (`statements.txt`) picks which fixes to do. It shows all three problems, so the order is D2, D5, D6, then D3, each measured on its own against the previous one's result.

**D2. Page-local import batches.** Replace the whole-history aggregate with two bounded reads, then refill:
- (a) **Batches whose card falls in the page's range:** backfilled rows of shown authors grouped by batch, keeping groups whose `MAX(posted_at)` is before the cursor, newest first, limited to the page size. A card sorts at that maximum.
- (b) **Batches with rows on the page:** read the activity page with no collapse, plus a margin, and collect the batch keys of its backfilled rows.
- For the union of (a) and (b), count each batch exactly with today's predicate (`>= 5` the viewer may see). Drop the carded batches' rows from the page and refill from the keyset until it's full, in doubling rounds like `timelineRepostPage`.
- Cards and rows are the same as the whole-history read gives, because a carded batch's rows are dropped wherever they fall, and its card appears only on the page whose range holds its position.
- *Alternative:* a summary table per batch and tier level, refreshed by every writer like `segment_board_efforts`. Rejected for now: the card count depends on labels, account status, members and recordings per activity, so the table would need every writer of those to refresh it. D2 needs no new state.

**D3. Timeline-scoped admits.** Inside `timeline`, every author is the viewer or in `effectivelyFollowedBy(viewer)`, so the follower term of `tierAdmits` is already true. A `timelineAdmits` drops it and keeps:
- follow-back (Mutuals only), checked per row or by set, whichever the harness shows faster for the heavy and sparse viewers;
- blocks, checked per row;
- `served`, `unhidden` and `shownInFeeds`, as today.

A parity test, like `RuleParityTest`, compares `timelineAdmits` with `admits` over every follow, approval and block state for authors in the follow set.
- *Alternative:* the `viewerSets` form for the whole timeline. It's already measured worse for some reads (problem 2's trap), so it's not the default; D3 is one more measured candidate, not a switch.

**D5. Per-author page walk.** Replace the filtered walk of every activity with a walk of each shown author's rows:
- For each author in the viewer's own-or-followed set, read their newest rows before the cursor from `activities_author_sort_idx (author_did, sort_at)` with a `LATERAL` subquery limited to the page size plus the batch margin D2 needs, apply `feedRows` and the collapse to those candidates, and merge them by `(sort_at, uri)` descending with the page limit. Each author contributes at most a page, so the read is bounded by followed authors × page, never by the table.
- The `uri` tie-break needs the index to carry it: a migration replaces `activities_author_sort_idx` with `(author_did, sort_at, uri)` if the plan shows a sort on ties (Postgres-only DDL goes in `db/vendor/postgresql`; the portable index stays valid on H2).
- The heavy follower's current plan (the global walk) is already fast, so the harness decides whether the per-author form is used for everyone or only below a follow count. A threshold is a measured constant, read from the follow set's size in the same transaction, and both paths share one predicate, so they can't disagree.
- If a per-author `LATERAL` still misses the target for the sparse and average viewers at 100,000 athletes, that's the evidence fan-out-on-write needs, and the perf doc records it.
- *Alternative:* `UNION ALL` of per-author subqueries built in Kotlin. Rejected: an athlete may follow more accounts than a statement takes parameters, which is why `followed` is a subquery today.

*As built (D5):* H2, which the tests run on, has no `LATERAL`, so `TimelineWalk` reads per author in two portable statements. The first reads each author's feed position at their own k-th row (k = page ÷ authors, at least 1) as a correlated scalar subquery per follow; the page can't reach below the position at which those rows add up to a page (the floor), or, with too many quiet authors, the newest of the authors' page-th rows. The second reads the named authors' rows above the floor. Postgres reads each author's rows by bitmap, whole, so the floor costs about 0.75 ms per followed author whatever k is (forcing an ordered index scan was 25 times worse). The measured choice at 100,000 athletes (`docs/perf/appview-read-path.md`): per author on every page up to 50 follows, after the first page up to 500, and the walk over every activity above 500. Its one loss against the walk is the importer follower's page 2 (246 follows, 388 ms against 277); every other page measured is as fast or faster, up to 35 times. `TimelineWalk.forced` and `LOADTEST_PER_AUTHOR` force either read for tests and the harness, and `ImportCardsTest` walks every timeline both ways.

**D6. Bounded post and repost reads.** Diagnose each post and repost statement of a timeline page from its plan (`EXPLAIN (ANALYZE, BUFFERS)`, which the harness already writes), then rewrite only what the plans show:
- the post page (`postPage` with `notRepostedLater`) and the repost walk (`timelineRepostPage`) read through the same per-author form as D5 where they walk `posts`/`reposts` by position and filter by author;
- the per-post repost and quote lookups in `postViews` read only the page's post URIs before the privacy chain, so the chain runs on a handful of rows;
- `laterTimelineRepost` and `notRepostedLater` stay as rules, written as anti-joins limited to the page's subjects if the plan shows them evaluated per row over many rows.
- Each rewrite keeps the rules in `feed/reposts`, `feed/posts` and `feed/quote-posts`: same entries, same single placement at the latest repost, same counts.

*As built (D6):* the plans showed one problem. The post page walked all 30,000 posts by position to find a viewer's few (29,989 rows for 11), about 55 ms for every viewer plus as much planning. The repost walk and the per-post repost and quote lookups read 5 to 46 ms and were left as they are. `TimelineWalk.named` adds the viewer and their follows as a named list (up to 500 follows) to the post page, so Postgres reads `posts_author_sort_idx`: 5 to 17 ms. Above 500 follows posts are dense enough that the walk stays.

*As built (D3):* `timelineVisibleTo` drops the block check too, not only the follower term: an effective follow already excludes a block either way, so for the timeline's authors both hold. It keeps the Mutuals follow back per row (the set form wasn't needed) and `served`. `RuleParityTest` compares it with `visibleTo` over every author of each viewer's timeline, every tier, and open, approved, pending, blocked, one-way and mutual follows. Measured 4 to 21% faster for every viewer.

**D4. Same harness, same seed.** Each candidate is measured as the perf doc's method says: seed once, run main and the change with `LOADTEST_SKIP_SEED`, compare `bodies/` with `diff -r`, and record p50 and p95 per viewer and page plus the slowest statement.

## Risks / Trade-offs

- **[D2's refill loops]** If a viewer's page is almost entirely carded rows, refilling could take several rounds. → Rounds double like the repost walk, capped at 2,000 rows, and the cap is measured on the importer-follower viewer. Past the cap the page ends early with a cursor, which the keyset already supports.
- **[Card position at page edges]** A card whose position sits exactly on the cursor must land on one page only. → The keyset compares `(position, key)` with the same tie-break as today, and a test puts a card on the boundary.
- **[A 100,000-athlete seed is slow and large]** → It's a separate profile (`LOADTEST_ATHLETES`), run on demand, never in `check`. The perf doc records the seed size and time.
- **[D5's per-author fan-in for heavy followers]** A viewer following 2,000 athletes would run 2,000 index probes per page. → The harness measures it; if it's slower than today's walk for them, D5 applies only below a measured follow count, and both paths are covered by the same parity tests.
- **[D5's cursor ties]** Rows with equal `sort_at` across authors must keep today's `uri` order. → The merge orders by `(sort_at, uri)` exactly as the keyset does, and a test puts two authors' rows at the same `sort_at` on a page boundary.
- **[D6 rewrites several rule-bearing queries]** → Each one is covered by the existing `feed/reposts` and `feed/quote-posts` tests plus a harness body diff, and lands only if no viewer is slower.
- **[The numbers say nothing's wrong]** → That's a valid outcome: the change records it, and the timeline stays as it is.
