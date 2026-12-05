# Tasks

Start only after `add-club-events` has merged to main (it also edits `ClubIndex.kt`, `ClubDiscovery.kt` and takes migration V93). Rebase onto it first.

## 1. Schema

- [ ] 1.1 Add `V<next>__club_handle_check.sql` (`ALTER TABLE clubs ADD COLUMN handle_check_due_at BIGINT`, the next free number after add-club-events) and `Clubs.handleCheckDueAt` in `db/ClubTables.kt`. Verify that `MigrationVersionsTest` and the existing club tests pass.

## 2. Club handle checks in the indexer

- [ ] 2.1 In `index/ClubIndex.kt`, drop `ensureClub`'s `handle` parameter (a new row is `handle.invalid`, due null). Add `storeClubHandle(club, check, nextDue)`, which writes the handle only for Verified/Invalid, clamped to `HANDLE_CHARS`, and refreshes `search_name` when the handle changes, plus `markClubHandleDue(club)`. Verify with the existing club index tests.
- [ ] 2.2 Add `Indexer.recheckClubHandle(did): HandleCheck?` beside `recheckHandle` (shares `handles.check` and the PLC-pause-aware `nextCheck`, null with no club row). Make `markHandleDue` also mark a club row due on `#identity`. Verify with tests in `HandleSweepTest` (or a new `ClubHandleCheckTest`): Verified stores the handle and makes the next check due in 24 h; Unreachable keeps a verified handle and is due in 1 h or at the pause's end; Invalid stores `handle.invalid`; an `#identity` event for a club makes it due.

## 3. Sweep and discovery

- [ ] 3.1 Have `HandleSweep` check clubs: a named DID is checked as an athlete and/or a club by which rows exist (`Indexer.knowsClub`); `dueBatch` also reads due clubs (nulls first); a round loops while either batch was full. Verify that an end-to-end sweep test where only clubs are due finishes and verifies them, and that the existing `HandleSweepTest` cases still pass (unknown DIDs still cost no time).
- [ ] 3.2 Change `ClubDiscovery.sighted` so it looks nothing up: one transaction `ensureClub` plus mark due, then announce the spaces, then `identityChanges.handleDue(club)` after the commit. `notified` keeps its inline check through `check` plus `storeClubHandle`. Verify with tests: a sighted club is `handle.invalid` until `sweep.runDue()`, then shows its verified handle; a club whose handle points at another DID stays `handle.invalid`; `notifyClub` with lookups unreachable keeps a club's verified handle.
- [ ] 3.3 Add a Jetstream ingestion test (beside `JetstreamSkipTest`, driving `JetstreamConsumer` with a scripted `frames`): a club declaration followed by an athlete's activity commit, with a `HandleLookup` that suspends until released (and a second run where it throws). The activity is indexed while the lookup is still pending, no event lands in `ingest_failures`, and the club's handle appears only after the sweep runs with the lookup released.

## 4. Lookups by handle

- [ ] 4.1 Make `clubRow` in `api/ClubViews.kt` answer null for `handle.invalid` (with or without `@`). Verify with a `ClubViewsTest` case: two clubs stored as `handle.invalid`, `getClub` for `handle.invalid` is not found (no exception), and each is still found by DID showing `handle.invalid`.

## 5. Docs and integration

- [ ] 5.1 Update `.agents/rules/appview.md` ("Identity lookups are cached and paced": club sightings write `handle.invalid`, due, and the sweep checks clubs too) and the CLAUDE.md data-flow sentence on handles if it needs it. Verify with `scripts/check-agent-sync.sh`.
- [ ] 5.2 Run `scripts/gradlew-queued.sh :server-appview:test` and `scripts/gradlew-queued.sh :server-appview:detekt ktfmtCheck` (or the gradle-runner agent) and verify both pass.

## Workflow follow-up

- Commit in small commits by concern, only when the user asks.
- Archive the change (`/opsx:archive`) after review.
