## 1. Measure

- [x] 1.1 Start the throwaway `postgres:17-alpine` load-test container with `jit = off` and seed the 100,000-athlete profile in the background (`docs/perf/appview-read-path.md`, "How to rerun it"); done when the seed finishes
- [x] 1.2 Run the timeline reads on this branch's tip with `LOADTEST_SKIP_SEED`, `LOADTEST_ONLY=getTimeline` and `LOADTEST_RUNS=100` as the baseline; done when bodies, statements, plans and p50/p95 per read are saved under `build/` with the load average
- [x] 1.3 Read the likes and comments statements' plans for the follower of popular and the average viewer; done when the perf doc says how their time splits between the per-like checks and the rows returned

## 2. Count in the statement (D2)

- [x] 2.1 Tests first: activity, post and thread like counts over the viewer matrix (the athlete, a follower, a mutual, a pending follower, each side of a block with a giver, a taken-down, hidden or deactivated giver, a combined activity whose member and itself one giver liked), equal with the new form and the current one; done when they pass on the current code
- [x] 2.2 Count distinct givers in the statement, with the counted-as mapping in it, behind a switch; done when 2.1 and the like, post, club discussion and timeline tests pass
- [x] 2.3 Measure with and without the switch back to back: bodies identical (`diff -r`), no viewer's p95 slower; record the numbers in the perf doc, and revert 2.2 if it fails (reverted: the heavy and importer follower viewers 2 to 4 ms slower, the statement no faster)
- [x] 2.4 Decide on D3 from 2.3 and 1.3: done when the perf doc says whether the follower of popular is under 300 ms p95 and, if not, whether the per-like checks are the cost; skip group 3 when it is under or they aren't

## 3. Derived counts (D3, only if 2.4 calls for it)

Skipped: 2.4 found every page under 300 ms p95 (docs/perf/appview-read-path.md, "Interaction counts").

- [ ] 3.1 Tests first: the stored and live counts give the same numbers for every viewer in the matrix (both block directions, a muter, labelled and hidden comments, narrower audiences, members), and after each writer (like, comment, follow, approval, block, tier move, label, account status) the table equals a rebuild; done when they fail only for want of the table
- [ ] 3.2 Add the table and its portable migration at the next shared version, and the rebuild; done when `MigrationVersionsTest` passes and a rebuild on the test data equals the live counts
- [ ] 3.3 Write the counts from every writer in its own transaction, holding the athletes' `actors` rows first; done when 3.1's writer tests pass
- [ ] 3.4 Serve the counts from the table less the viewer's blocks (and, for comments, by audience tier less mutes, labels and hides), behind a switch; done when 3.1 and the like, comment, post, club discussion and timeline tests pass
- [ ] 3.5 Add the drift check and rebuild to the admin Health page and the startup rebuild when the trusted labelers change; done when `AdminPrivacyTest` and an admin test of the rebuild pass
- [ ] 3.6 Measure as in 2.3; record the numbers, and revert group 3 if it fails

## 4. Finish

- [x] 4.1 `:server-appview:test`, detekt and ktfmt pass (gradle-runner)
- [x] 4.2 Record the final table in `docs/perf/appview-read-path.md` (baseline, each step's column, what landed, what still misses 300 ms p95 and why), and update `.agents/rules/appview.md` for how counts are read (and the table's writers, if group 3 landed)
- [x] 4.3 Remove the load-test container and its volume; done when `docker ps -a` no longer lists it
