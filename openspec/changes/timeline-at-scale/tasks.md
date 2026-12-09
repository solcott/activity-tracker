# Tasks

## 1. Measure (gate)

- [x] 1.1 Seed import batches in `seed-base.sql`: about 5% of athletes with 1 to 4 batches of 50 to 2,000 backfilled activities (`import_batch` set, `posted_at` more than 5 days after the end), spread across tiers like other activities (as built: 30 popular athletes and 2% of the rest, 1 to 3 batches of 50 to 1,500, about 215,000 activities at 10,000 athletes, since 5% with up to 4 batches of 2,000 would outweigh the base seed; imported history gets no efforts)
- [x] 1.2 Add subjects in `Subjects.kt`: a sparse viewer (follows about 200 athletes with few recent activities) and an importer follower (follows at least 3 athletes with carded batches), next to average and heavy
- [x] 1.3 Add timeline reads for the new subjects on pages 1 and 11 in the harness, with bodies saved
- [x] 1.4 Run main at 10,000 athletes and at the 100,000-athlete profile; record p50/p95, statements and the slowest statement per read in `docs/perf/appview-read-path.md`, including `cardBatches`'s share
- [x] 1.5 Apply the gate (design D1): if the target is met and `cardBatches` is under 20%, mark groups 2 to 5 not needed in the perf doc and skip to 6.2 (not met: groups 2 to 5 go ahead, see the perf doc)

## 2. Page-local import batches (D2)

- [ ] 2.1 Tests first: timeline tests for a batch split across pages, a card exactly on the cursor, a viewer who may see 4 of a batch's rows, a muted importer, a labelled activity in a batch, and a member or recording inside a batch, each giving the same pages as today's code
- [ ] 2.2 Implement the bounded batch reads (in range and on the page), exact counts for those, and the doubling refill in `cardedTimeline`/`ImportCards.kt`
- [ ] 2.3 Measure on the same seed against main: identical bodies, and timings recorded in the perf doc; land only if no viewer is slower

## 3. Per-author page walk (D5)

- [ ] 3.1 Tests first: timeline pages for a viewer following one, several and many athletes, two authors' activities at the same `sort_at` across a page boundary, a muted author, a block, a Mutuals activity behind a one-way follow and a batch collapsed into a card, each giving the same pages as before
- [ ] 3.2 Implement the `LATERAL` per-author read over `(author_did, sort_at)` merged by `(sort_at, uri)`, with the index migration if the plan needs `uri` in it
- [ ] 3.3 Measure on the 100,000-athlete seed for every viewer, heavy included; choose everyone or a measured follow-count threshold; identical bodies; land only if no viewer is slower

## 4. Post and repost reads (D6)

- [ ] 4.1 Read the plans of the post page, the repost walk, `notRepostedLater`/`laterTimelineRepost` and the per-post repost and quote lookups at both sizes, and record which ones walk or check too many rows
- [ ] 4.2 Rewrite those (per-author walks as in D5, page-URI-first lookups, anti-joins limited to the page's subjects), keeping the `feed/reposts`, `feed/posts` and `feed/quote-posts` tests passing
- [ ] 4.3 Measure as in 2.3; identical bodies; land only if no viewer is slower

## 5. Timeline-scoped admits (D3)

- [ ] 5.1 A parity test comparing `timelineAdmits` with `admits` over every follow, approval and block state for followed authors, every tier
- [ ] 5.2 Implement `timelineAdmits` with the follow-back form the harness picks, used only by `timeline`
- [ ] 5.3 Measure as in 2.3 (heavy and sparse viewers first); land only if no viewer is slower, else record and revert

## 6. Finish

- [ ] 6.1 `:server-appview:test`, detekt and ktfmt pass
- [ ] 6.2 Record the outcome in `docs/perf/appview-read-path.md` at both sizes, including whether the numbers justify fan-out-on-write, and update `.agents/rules/appview.md`'s timeline, import-card and repost notes if the code changed
