# Tasks

## 1. Baseline (D1)

- [x] 1.1 Start a throwaway `postgres:17-alpine` load-test container (`docs/perf/appview-read-path.md`, "How to rerun it", with `jit = off`) and seed the 100,000-athlete profile in the background; done when the harness's first run finishes and `results.md` lists every timeline read
- [x] 1.2 Run the harness on the current code with `LOADTEST_SKIP_SEED` as the baseline; done when its `bodies/`, `statements.txt` and p50/p95 per timeline read are saved under `build/` and noted in the perf doc as this change's baseline, with the machine's load average

## 2. Guessed floor (D2)

- [x] 2.1 Tests first: timeline pages for a viewer whose followed authors' newest rows are Only me, Mutuals behind a one-way follow, labelled, muted, combined members and recordings, so a cheap floor lands too high; a viewer with two follow records of one athlete and a follow of themself (the case `302b00ea` fixed); plus a page at the end of history. Each gives the same pages and cursors with the per-author read forced as with the walk (`TimelineWalk.forced`), passing on the current code
- [x] 2.2 Implement the guessed floor in `TimelineWalk`: each author's k-th row under the tier-only predicate read in index order, the page read above it with the full predicate, and doubling k and reading again while fewer than a page come back, falling back to no floor once k reaches the page size; done when 2.1 and `ImportCardsTest`, `RuleParityTest` and the timeline tests pass
- [x] 2.3 Read the floor statement's plan on the seed; add the covering `(author_did, sort_at, visibility)` index (portable migration, next free version) only if the plan reads the heap per row; done when the plan shows an ordered index scan stopping after about k entries per author
- [x] 2.4 Measure against the baseline: bodies identical (`diff -r`), no viewer's p95 slower; record the numbers in the perf doc, and revert 2.2 and 2.3 if it fails

## 3. Card window by author and post time (D3)

- [x] 3.1 Add the PostgreSQL-only partial index `(author_did, posted_at) WHERE import_batch IS NOT NULL AND sort_at < posted_at` in `db/vendor/postgresql` at the next shared version; done when `MigrationVersionsTest` passes
- [x] 3.2 Name the authors in `PageCards.cardsBefore`'s window with `TimelineWalk.named`; done when `ImportCardsTest` passes and the window's plan on the seed uses the new index with an author condition
- [x] 3.3 Measure as in 2.4, including the heavy viewer; if their window is still over 20 ms, try a partial index led by `posted_at` as a second column of the run and keep it only if it wins; record either way

## 4. Follow set once per request (D4)

- [x] 4.1 Tests first: the timeline read with the follow set as a list and as the subquery gives the same pages for every viewer kind (follower, pending follower, approved mid-test, each side of a block, a muter, a viewer following themself or one athlete twice), on H2
- [x] 4.2 Read the effective follows once per request in `TimelineWalk`, derive `follows` from the list, and pass the list to the post, repost, card-window and walk statements behind a switch per statement; done when 4.1 and the timeline tests pass
- [x] 4.3 Measure each statement's switch on its own for the heavy, importer-follower and sparse viewers; keep the list form only where that statement is no slower, the walk over every activity included; record per statement

## 5. Counts per distinct giver (D5)

- [x] 5.1 Tests first: like and comment counts on activity, post and club thread subjects (`likeCounts` and `commentCounts` serve all three), both ways, over the viewer matrix (the athlete, a follower, a mutual, a pending follower, each side of a block with a giver, a muter, a taken-down or `!hide` giver, a deactivated giver, a hidden comment, a narrower audience, a combined activity's members), equal to the current per-row counts
- [x] 5.2 Split `likeCounts` and `commentCounts` (`api/InteractionCounts.kt`) into the per-pair read and a per-distinct-giver check, with the single-statement form kept above a distinct-giver bound; done when 5.1 and the existing like, comment, post, club discussion and timeline tests pass
- [x] 5.3 Measure as in 2.4, the follower of popular and average viewers first; record the numbers and revert if it fails

## 6. Finish

- [x] 6.1 `:server-appview:test`, detekt and ktfmt pass (gradle-runner)
- [x] 6.2 Record the final table in `docs/perf/appview-read-path.md` (baseline, each fix's column, what landed, and which pages still miss 300 ms p95 and why), and update `.agents/rules/appview.md`'s timeline note for what changed in `TimelineWalk`, `PageCards` and the counts
- [x] 6.3 Remove the load-test container and its volume; done when `docker ps -a` no longer lists it
