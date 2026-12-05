# Tasks

## 1. Operations in the outbox schema

- [x] 1.1 Add `payload`, `holdKey` and `label` to `OutboxEntity` (the existing `operation` column names an operation's kind), with a hand-written Room migration in `addAppMigrations` (`data/db/AppDatabase.kt`) that fills `holdKey` from the collection and rkey; verify with a new migration test in `OutboxDaoTest` that opens a database at the current schema holding queued rows and reads them back unchanged in meaning
- [x] 1.2 Introduce an `OutboxOperation` executor interface (plan from current PDS state, write, idempotent from any starting point) and route `OutboxProcessor.run` through it, with `put` and `delete` as the one-write kinds; verify `OutboxRejectionTest`, `OutboxDaoTest`, `UploadQueueTest` and `RejectedChangesTest` pass unchanged
- [x] 1.3 Hold, cancel, order (`sendOrder`) and log by `holdKey` instead of rkey: an activity's rkey for everything sharing it, collection plus rkey for other records; verify with a test in which a refused `actor.activityDefaults/self` doesn't hold a queued `actor.profile/self`
- [x] 1.4 Make Retry re-run an operation from a fresh plan and Discard delete it with every row it holds; verify with `RejectedChangesTest` cases for a refused multi-write operation
- [x] 1.5 Update the outbox section of `.agents/rules/data-and-auth.md` (operations, executors, `holdKey`) and verify `scripts/check-agent-sync.sh` passes

## 2. Conditional writes

- [x] 2.1 Add `swapRecord` to the `com.atproto.repo.putRecord` input in `lexicon/atproto/Repo.kt` (the repo has no vendored `com.atproto` JSON) and treat `InvalidSwap` as a conflict the operation re-plans from at once, up to 3 times, and the processor then counts as transient; verify with `RepoSerializationTest` in `core-lexicon` and an `OutboxOperationTest` case
- [x] 2.2 Add `InvalidSwap` behaviour to `FakeAthletePds` (reject a put whose `swapRecord` isn't the current CID) and verify with a fake-PDS unit test
- [x] 2.3 Write a field-merge helper for space singletons (read just before writing, replace only the changed fields) and a three-way merge for `actor.profile` (base, theirs, mine); verify with unit tests covering disjoint fields kept and the same field last-writer-wins

## 3. Visibility moves

- [x] 3.1 Add a `MoveActivity` operation whose executor is `ActivityPlaces.read` + `ActivityZonesStore.move` + `ActivityPlaces.save`, holding the activity's and its combined members' keys; verify with `ActivityVisibilityTest` cases that kill the run after each write and finish on the next run without the athlete acting
- [x] 3.2 Make `ActivityManager.setVisibility` and category-visibility saves queue a `MoveActivity` and return at once, deleting `drainBeforeMoving` and the direct path; verify `ActivityVisibilityTest`, `DetailPlacesTest`, `ActivityLayoutTest` and `ActivityZonesTest` pass, plus an offline narrowing test that the map leaves the repo only once the PDS answers
- [x] 3.3 Overlay pending `MoveActivity` visibility onto the feed cache and `feed.rewrites`, and expose a waiting-to-upload flag; verify with a repository test that the own views show the new tier at once and the flag clears when the last write is sent
- [x] 3.4 Show the waiting-to-upload note on the activity page and Edit in the shared UI and in `ActivityPage` / `EditActivityView` on iOS, with new samples in `:app-fixtures`; verify with UI tests, updated screenshot references and iOS snapshots
- [x] 3.5 Make `repairOnce` and `ActivityZonesStore.sweepOnce` queue `MoveActivity`/`put`/`delete` instead of writing, skipping any `holdKey` with a pending operation; verify with repair tests that a pending move is left alone and a stray two-place record is narrowed through the outbox, never widened
- [x] 3.6 Move gear item visibility moves (`GearRepository`) to an operation the same way; verify `GearRepositoryTest` with an interrupted move that finishes on a later run

## 4. Profile, private details and units

- [x] 4.1 Add a `SaveProfile` operation carrying the changed fields, the base CID and any new avatar as a shared blob row; its executor writes `actor.profile` with `swapRecord`, merges on conflict, and moves hidden details between tiers' `actor.privateDetails` write-before-remove; verify `ProfileRepositoryTest` and `AthleteSpacesTest` plus a two-device test where different fields both survive
- [x] 4.2 Route `ProfileRepository.save`/`saveProfile` and `UnitsRepository` through `SaveProfile`, keeping can't-queue checks (missing `space:` scope, PDS without Spaces) before anything is queued; verify `UnitsRepositoryTest` and a test that a can't-queue save throws and queues nothing
- [x] 4.3 Overlay pending profile fields and units onto the own profile and edit profile, with a waiting-to-upload flag; make the edit profile presenter close on a queued save and show only can't-queue failures; verify with presenter tests (offline save closes, can't-queue keeps the form)
- [x] 4.4 Draw the waiting note in the shared edit profile and in `EditProfileView` on iOS, with samples; verify UI tests, screenshot references and iOS snapshots

## 5. Follows and approvals

- [x] 5.1 Queue follow and unfollow (`ProfileRepository.follow`/`unfollow`) as `put`/`delete` operations with an overlay for the follow state; verify `ProfileRepositoryTest` and a presenter test that Follow offline shows Following at once
- [x] 5.2 Queue `FollowRequestsRepository.approve`, `removeFollower` and `decline`, with the bulk approval kept a step of `SaveProfile`'s executor, planning chunks of 200 `applyWrites` before the policy is written (design); verify `FollowRequestsRepositoryTest` with an interrupted bulk approval that finishes idempotently

## 6. Gear and invites

- [x] 6.1 Queue `GearRepository`, `GearCollections` and `GearDefaults` (`gear.autoAssign` and `gear.collection` as changes re-applied when sent, design §4) writes, with item overlays so Gear lists a saved item at once; verify `GearRepositoryTest`, `GearCollectionsTest` and `GearDefaultsTest`
- [x] 6.2 Make the gear editor presenter close on a queued save and show only can't-queue failures, in the shared UI and `EditGearView`; verify a presenter test, UI test and iOS snapshot for "Saved offline"
- [x] 6.3 Queue `ActivityInvitesRepository` writes (invite, decline, accept's snapshot copy); verify `ActivityInvitesTest`

## 7. Settings records

- [x] 7.1 Queue `ActivityDefaults`, `SegmentPrefsRepository`, `ClubPrefsRepository`, `LeaderboardBracketsRepository` and training zones through a `SaveSelfRecord` operation using the field merge; verify `ActivityDefaultsTest`, `LeaderboardBracketsRepositoryTest`, `ClubPrefsRepositoryTest` and a two-device merge test
- [x] 7.2 Overlay pending settings values with a waiting-to-upload flag, and make the Activity defaults, Segments & groups, Clubs and zones presenters show changes at once, keep choices available while unsent, and report only can't-queue failures; verify presenter tests for offline change and can't-queue failure on each page
- [x] 7.3 Draw the waiting note and failure text in the shared pages and in `ActivityDefaultsView`, `ClubsSettingsView`, `ZonesView` and `SportZonesView` on iOS (the zones forms return to Training zones on a queued save); verify UI tests, screenshot references and iOS snapshots
- [x] 7.4 Confirm privacy zones and the grouping choice still save immediately and report on the page; verify their existing presenter tests pass unchanged

## 8. Upload queue labels

- [x] 8.1 Fill `label` when queuing (activity name for a visibility change, the profile, a settings page, or the kind) and list refused operations by it, counting unsent ones without listing them; verify `UploadQueueTest` cases for a refused visibility change ("Visibility of Morning ride"), a refused Activity defaults change and an uploading profile save
- [x] 8.2 Show the labels in the shared Uploads screen and `UploadsView` on iOS with Retry and Discard; verify UI tests, screenshot references and iOS snapshots

## 9. Keeping one write path

- [x] 9.1 Add `NoDirectPdsWrites` to `:detekt-rules` flagging `putRecord`, `deleteRecord`, `createRecord`, `applyWrites`, `uploadBlob` and the spaces put and delete in `core/data` outside the outbox executors, with the allowlist (privacy zones, grouping choice, club-account writes, club host, `LeaveJob`, `ProfileSetup`, the `RouteTrimmer` marker, `AthleteSpaces.ensure`) in `config/detekt/detekt.yml`; verify `./gradlew :detekt-rules:test` and that `./gradlew detekt` reports no violations
- [x] 9.2 Add the rule to the CLAUDE.md commands list and `.agents/rules/data-and-auth.md`; verify `scripts/check-agent-sync.sh` passes

## 10. Integration

- [x] 10.1 Run `./gradlew check` and the iOS build and snapshot suites on an iOS 26.0 simulator; verify both pass
- [x] 10.2 On the local stack (`scripts/dev.sh`), change an activity's visibility, save the profile and change a default with the network off, kill the app, reopen online, and confirm on the PDS that each change finished and nothing was ever wider than chosen

## Workflow follow-up

- Archive the change once implementation is verified and reviewed.
