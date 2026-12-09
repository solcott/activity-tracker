# Design

## Context

`Views.timeline` builds `shown` (own or effectively followed authors as an uncorrelated subquery, the feed filter, and not muted) and `feedRows(viewer)`. That one is `visibleTo` (per-row `EXISTS` for follower, follow-back and blocks, plus `served`: account status and labels), `unhidden` (labels) and `shownInFeeds` (combined members and recordings). `cardedTimeline` then:

1. calls `cardBatches(rows)`: a `GROUP BY author, import_batch HAVING count >= 5` over every backfilled row matching all of the above;
2. reads the activity page with `notCollapsedInto(batches)`, one `OR` term per batch;
3. merges posts, reposts (already page-bounded by `timelineRepostPage`'s batches) and cards in Kotlin.

`importCardView` recounts a carded batch for its view. The seeder (`seed-base.sql`) creates no `import_batch` rows. All measurements so far are at 10,000 athletes, about 2 years of activities.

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
- Otherwise the statement log (`statements.txt`) picks which of D2 and D3 to do, in that order.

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

**D4. Same harness, same seed.** Each candidate is measured as the perf doc's method says: seed once, run main and the change with `LOADTEST_SKIP_SEED`, compare `bodies/` with `diff -r`, and record p50 and p95 per viewer and page plus the slowest statement.

## Risks / Trade-offs

- **[D2's refill loops]** If a viewer's page is almost entirely carded rows, refilling could take several rounds. → Rounds double like the repost walk, capped at 2,000 rows, and the cap is measured on the importer-follower viewer. Past the cap the page ends early with a cursor, which the keyset already supports.
- **[Card position at page edges]** A card whose position sits exactly on the cursor must land on one page only. → The keyset compares `(position, key)` with the same tie-break as today, and a test puts a card on the boundary.
- **[A 100,000-athlete seed is slow and large]** → It's a separate profile (`LOADTEST_ATHLETES`), run on demand, never in `check`. The perf doc records the seed size and time.
- **[The numbers say nothing's wrong]** → That's a valid outcome: the change records it, and the timeline stays as it is.
