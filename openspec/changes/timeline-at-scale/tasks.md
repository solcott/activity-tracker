# Tasks

## 1. Measure (gate)

- [ ] 1.1 Seed import batches in `seed-base.sql`: about 5% of athletes with 1 to 4 batches of 50 to 2,000 backfilled activities (`import_batch` set, `posted_at` more than 5 days after the end), spread across tiers like other activities
- [ ] 1.2 Add subjects in `Subjects.kt`: a sparse viewer (follows about 200 athletes with few recent activities) and an importer follower (follows at least 3 athletes with carded batches), next to average and heavy
- [ ] 1.3 Add timeline reads for the new subjects on pages 1 and 11 in the harness, with bodies saved
- [ ] 1.4 Run main at 10,000 athletes and at the 100,000-athlete profile; record p50/p95, statements and the slowest statement per read in `docs/perf/appview-read-path.md`, including `cardBatches`'s share
- [ ] 1.5 Apply the gate (design D1): if the target is met and `cardBatches` is under 20%, mark groups 2 and 3 not needed in the perf doc and skip to 4.2

## 2. Page-local import batches (D2)

- [ ] 2.1 Tests first: timeline tests for a batch split across pages, a card exactly on the cursor, a viewer who may see 4 of a batch's rows, a muted importer, a labelled activity in a batch, and a member or recording inside a batch, each giving the same pages as today's code
- [ ] 2.2 Implement the bounded batch reads (in range and on the page), exact counts for those, and the doubling refill in `cardedTimeline`/`ImportCards.kt`
- [ ] 2.3 Measure on the same seed against main: identical bodies, and timings recorded in the perf doc; land only if no viewer is slower

## 3. Timeline-scoped admits (D3)

- [ ] 3.1 A parity test comparing `timelineAdmits` with `admits` over every follow, approval and block state for followed authors, every tier
- [ ] 3.2 Implement `timelineAdmits` with the follow-back form the harness picks, used only by `timeline`
- [ ] 3.3 Measure as in 2.3 (heavy and sparse viewers first); land only if no viewer is slower, else record and revert

## 4. Finish

- [ ] 4.1 `:server-appview:test`, detekt and ktfmt pass
- [ ] 4.2 Record the outcome in `docs/perf/appview-read-path.md`, including whether the numbers justify fan-out-on-write, and update `.agents/rules/appview.md`'s timeline and import-card notes if the code changed
