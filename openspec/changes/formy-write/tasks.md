# Tasks

## 1. Lexicons and the setting's grant

- [x] 1.1 Add `app.activitytracker.actor.sharePrefs` (key `self`, optional `formy` boolean) in the generated `actor` namespace, an `Nsid` constant aliasing its `TYPE`, and the record in the athlete space declaration's `collections` (not `indexedCollections`). Verify with `./gradlew lintLexicons`, `LexiconMirrorTest` and `AppCollectionsTest` in `:core-lexicon:jvmTest`.
- [x] 1.2 Add an optional `sha256` (lowercase hex, 64 characters) to `feed.activitySource` in the JSON, then regenerate the models and `config/detekt/generated-lexicon.yml`. Verify with `LexiconMirrorTest` and `checkGeneratedLexiconTypes`.
- [x] 1.3 Map `actor.sharePrefs` to the `PrivateActivities` grant feature in `GrantStatus`. Verify with a `GrantStatus` test that a grant lacking the collection reports that feature.

## 2. Projection

- [x] 2.1 Add `FormyProjection.of` in `:core-data-activity`. It reads only the Public layout's record, its category tiers and the source, and builds a `FormyActivityRecord` using:
  - decimal-string metres and metres per second (`FormyValues`), and pool length in metres;
  - for a hidden start, day precision at 12:00 UTC on the local date, with no offset;
  - metrics only for categories at Public;
  - `FormySports.toFormy`;
  - `createdWith` naming our client;
  - `sources` only for an import with a hash, with no `id` and no `file`.

  Verify with `jvmTest` cases for each scenario under "Publish only what is public", "Never publish source files or external ids" and "Fit the record to the shared lexicon".
- [x] 2.2 Simplify the route with `TrackMath.simplify`, doubling the tolerance until at most 1000 points remain, and write one altitude per kept point from the Public streams' altitude, encoded with `FormyValues.encodeAltitude`. Verify with a test that a 6000-point route spans its first and last points in at most 1000, with as many altitudes as points, and that a hidden map writes neither.
- [x] 2.3 Add a leak test: for every `DetailCategory` at each tier narrower than Public, the projection holds none of that category's fields. A category added later must fail the test until it is mapped. Verify that the test passes and fails on a deliberately unmapped category.
- [x] 2.4 Give the projection a `FormyWorkout` form for `FormyMatch`, and check that a projected record round-trips through `FormyRecords.sanitize` unchanged. Verify with tests.

## 3. Setting

- [x] 3.1 Add `SharePrefsRepository` over `actor.sharePrefs` in `self`: read once per session, off when missing or unreadable, saved through `saveSelfRecord`, and refused with the sign-in-again error when the grant predates the record (`canUse`, like leaderboard brackets). Verify with `:core-data:jvmTest` repository tests over a fake PDS.
- [x] 3.2 Add the "Share public activities with other apps (for-my.space)" switch to Settings with its strings, `SaveWaitingNote`, `:app-fixtures` samples, and the Compose and SwiftUI views (`generateIosResources`). Verify with a presenter test, a UI test, new screenshots (`updateDebugScreenshotTestDefaultTestSuite`) and iOS snapshots on the iOS 26.0 simulator.

## 4. Keeping records in step

- [x] 4.1 Add the `syncFormy` operation (`@StringKey`, contributed into the outbox kinds), held by the activity's rkey: add `space.for-my.activity` to `OutboxHold`'s activity group. On each attempt it:
  - reads the setting and the activity from every place;
  - decides whether rkey R qualifies: Public, not a combined member, not a `recordingOf` recording, and the setting on;
  - re-reads `space.for-my.activity/R`, then puts the projection or deletes our record, never touching another app's.

  Verify with `OutboxOperationTest`-style tests for each scenario under "Which activities are shared" and "Never edit another app's record".
- [x] 4.2 Queue `syncFormy` after the writes of publish, batch save, edit, trim, re-trim sweeps, combine and split (for every rkey they touch), and gear and category changes. Verify with tests that a title edited offline updates the for-my record once drained, and that a split gives each Public member its record back.
- [x] 4.3 In `ActivityMoves`, delete our for-my record before narrowing writes anything, and queue `syncFormy` after a widening to Public. Verify with a test that stops the move after each write: no attempt leaves our for-my record while a narrower copy exists.
- [x] 4.4 Make `ActivityManager.delete` (and member deletes that split a combined activity) also delete `space.for-my.activity/R`, whoever wrote it, in the same queued batch. Name the other app in the delete confirmation when another app wrote the record. Verify with a repository test, plus a UI test of the confirmation text in Compose and on iOS.
- [x] 4.5 Turning the setting on or off queues a resumable `formyBackfill` or `formyWithdraw` operation that cancels the pending opposite one. Backfill pages Public activities newest first; withdraw pages for-my records and deletes only ours. Both write in `applyWrites` batches with a cursor in the payload, as bulk writes. Verify with tests: 300 activities interrupted midway and resumed, and other apps' records left alone.

## 5. Write-time dedup and file hashes

- [x] 5.1 Compute an import's SHA-256 with `core/atproto`'s `sha256` from the original file's bytes, and store it in the `feed.activitySource` record's `sha256`. Verify with an import test asserting the hash of a known FIT file.
- [x] 5.2 Before a new activity's first enqueue (record, manual, import, batch import), list the athlete's `space.for-my.activity` records newest first back to one day before the earliest start (one listing per batch). Run `FormyMatch` against the drafts' projections, checking at the start and again just before the enqueue. On a unique match from another app with no `feed.activity` at that rkey, take its rkey. A failed listing goes ahead with a fresh rkey. Verify with tests for "Race already synced to another app" and "Lookup fails".

## 6. Link back

- [x] 6.1 Add `space.for-my.activity_url_template` (`<public URL>/profile/{did}/activity/{rkey}`) to the AppView's `/oauth/client-metadata.json`. Verify with an AppView test that formy-read's `FormyClients` accepts our own metadata and links to the record. Verify with an `AppLinkRoutes` test that the expanded path opens `ActivityDetailScreen` for `at://D/app.activitytracker.feed.activity/R`.

## 7. Docs and integration

- [x] 7.1 Describe the for-my mirror in AGENTS.md and `.agents/rules/data-and-auth.md`: the setting, `syncFormy`, the narrowing order, and that the AppView hides our own records by rkey. Verify by running `rules-check-drift` with no drift reported.
- [x] 7.2 On the local stack, as alice with the setting on, publish a Public run and confirm the run at `space.for-my.activity/R` in her repo. Narrow it to Followers and confirm the record is gone. Turn the setting off and confirm every record of ours is deleted. Verify by reading her repo with `listRecords` after each step.
- [x] 7.3 Run `./gradlew check` and the iOS build and tests, and confirm they pass.

## Workflow follow-up

- Archive the change once reviewed, then sync `feed/formy-mirror` into the main specs.
