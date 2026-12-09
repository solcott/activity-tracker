# Tasks

## 1. The table and its refresh

- [x] 1.1 Add V100: `segment_board_efforts` (design decision 1, with its four indexes) and a one-row table for the trusted-labeler fingerprint. Add their `Tables.kt` objects. Verify `MigrationVersionsTest` passes and the migration applies on H2 and on the loadtest Postgres.
- [x] 1.2 Write `segments/BoardEfforts.kt` with `refreshBoardEfforts(scope)` for an activity, author, segment, or everything: delete the scope's rows, then one `INSERT … SELECT` using `rankableEffort()`. `tier` is the larger level of the effort's and activity's visibility. `withheld_until` comes from `actors.status` and the trusted labels of the account and of the activity at its CID, extending the label helpers to give the latest `exp`. Verify with an H2 test covering:
  - each tier pair;
  - a hidden athlete, an excluded track and an over-cap effort get no row;
  - account status, `!takedown`, `!hide`, a CID-pinned label after a re-put, and labels with and without `exp`.
- [x] 1.3 Rebuild at startup in the worker role, after the worker lock and before any worker starts, when the stored fingerprint of `LabelSources.trusted` differs or is missing. Then store the new fingerprint. Verify with a test: a first start builds the table, an unchanged restart doesn't rebuild, and adding a trusted source does.
- [x] 1.4 Add a "Rebuild board efforts" action to the admin Health page (worker role only), plus a drift check that compares stored row counts with a rebuild's count for a sample of segments. Verify with the admin page tests: the action rebuilds, and an injected missing row shows as drift.

## 2. Every writer refreshes

- [x] 2.1 Matcher and deletes: refresh by activity after the efforts `batchInsert`, after the effort visibility update in `SegmentMatcher`, and in `deleteEfforts` and `SegmentElevation`'s delete, all in the same transaction.
- [x] 2.2 Indexer: refresh by activity on activity upsert, tier move and delete. Refresh by activity on segment track upsert and delete. Refresh by author on segment prefs upsert and delete, and on `actors.status` updates. Refresh by segment when a segment record's line, sport or distance changes.
- [x] 2.3 Labels: in `LabelStore`, refresh the subject on upsert, negation and delete: by author for a DID, by activity for an activity URI, nothing for anything else.
- [x] 2.4 Grep every write to `segment_efforts`, `activities`, `segment_tracks`, `segment_prefs`, `actors.status`, `labels`, and `segments.line`/`sport`/`distance_m`. Confirm each one is covered by 2.1–2.3 or doesn't change a row, and list them in a comment in `BoardEfforts.kt`.
- [x] 2.5 Add a refresh-consistency test (H2). For each writer in 2.1–2.3, apply the write through its real code path and assert the table equals a full rebuild from the same sources. Include a mixed sequence across two athletes. Verify the test passes and fails when any one refresh call is removed.

## 3. Boards read the table

- [x] 3.1 Move today's board predicates (`boardOf`, and the `usesVisibleTo`/`rankable` combination it builds) unchanged into test sources as the parity oracle. Write `BoardParityTest`. It seeds two athletes in every follow, approval, pending, mutual and block state, with efforts at every tier pair, withheld and expiring labels, hidden, excluded and over-cap efforts, two boards and several dates. It asserts that every reader gives the oracle's result for every viewer (signed out, self, follower, mutual, pending, stranger, each side of a block):
  - entries, ranks, counts, reached dates and paging;
  - for every period, both scopes and a bracket filter.
- [x] 3.2 Add the table-backed board filter (design decision 2): the `level(author)` comparison and the withheld check, joined to `segments` for status, kind and served. Switch `placesOn`, `boardsOf` and `entries` (joining back to `segment_efforts` by `id` for the page). Verify `SegmentLeaderboardsTest` passes unchanged, and `BoardParityTest` passes for leaderboards.
- [x] 3.3 Switch Mayors' `CountBoard` rows and filter. Verify `SegmentMayorsTest` passes unchanged, and the parity test passes for Mayors.
- [x] 3.4 Switch `topRanks` and `placesOnBoards` (`getActivitySegments`) and the Trail page's `pathBests`/`chosenEfforts`. Verify `SegmentEffortsTest`, `SegmentPathsTest` and `PathProfileTest` pass unchanged, and the parity test passes for activity ranks and path leaders.
- [x] 3.5 Run `:server-appview:test` through the gradle-runner. Verify everything passes, `RuleParityTest` included.

## 4. Measured on PostgreSQL

- [x] 4.1 Make the load-test seeder fill the table through `refreshBoardEfforts(everything)` after seeding, and record the rebuild's time. Verify the loadtest task runs to the end.
- [x] 4.2 Run the harness on one seed: main, then this branch, each warm and with the machine quiet. Verify:
  - every board, Mayors, activity-segments and Trail page response body is identical between the two;
  - the heavy follower's boards are no slower.
  If the heavy follower is slower, switch the sets to derived-table joins (design decision 2) and rerun.
- [x] 4.3 Add an "After board efforts" section to `docs/perf/appview-read-path.md`: the before and after p50s and statement counts, the rebuild time, and the open item on `boardsOf` from the same pass. Update "What's left". Verify the doc's numbers match the harness's `results.md`.

## 5. Author pages by sets

- [x] 5.1 Pass `viewerSets = true` in `authorActivities` and `authorActivitiesByStart` (and in the hydrations where the viewer is constant). Verify `ActivityVisibilityTest`, `BlocksTest`, `FollowRequestsTest`, `DetailVisibilityTest` and `RuleParityTest` pass unchanged.
- [x] 5.2 Measure `getAuthorActivities` in the harness for the average viewer and the heavy follower, against 4.2's run. Keep the change only if the heavy follower is no slower and the bodies are identical; otherwise revert 5.1. Record the result either way in the perf doc. Verify the perf doc's entry matches `results.md`.

## 6. Integration

- [x] 6.1 Run `check` through the gradle-runner. Verify it passes, with format a no-op.
- [x] 6.2 Local stack: start it with `scripts/dev.sh`, then confirm in the admin site that the worker built the table at startup. Open a segment leaderboard and Mayors in the app, change a ride's visibility and see the board follow, then use "Rebuild board efforts" and confirm no drift is shown.

## Workflow follow-up

- Archive the change once it is committed and reviewed.
