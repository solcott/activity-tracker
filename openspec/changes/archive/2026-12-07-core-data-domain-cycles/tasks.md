## 1. Start from current code

- [x] 1.1 Ask the user before merging `main` into this branch. Trail stewards (`add-trail-stewards`) edits `clubs` and `segments/TrailReports.kt` there. Merge only once its in-progress club edits are committed, then resolve conflicts against phase 3's moves. *Done: merged as `3a54c288` with no conflicts.*
- [x] 1.2 Rerun the import inventory behind design.md's Context table against the merged code, and add any new cross-domain import to the table and to the right task below. *Done: one new import, `clubs/ClubTrailRepository` → `NewPhoto`, which group 3 covers.*
- [x] 1.3 Run `./gradlew check` through `scripts/gradlew-queued.sh` and confirm it's green before any edit. *Done: green after `1ccea663` fixed stewards' `LongParameterList`; the iOS build passed.*

## 2. The layer test, with today's violations listed

- [x] 2.1 Add `DomainLayersTest` to `core/data/src/jvmTest` as design Decision 6 describes. Include the layer table, the unknown-package failure and the layer-6 cycle check.
- [x] 2.2 Give it a `KNOWN` set of today's violating imports, as `file → import` pairs. The test fails on any violation not in `KNOWN`, and on any `KNOWN` entry that no longer occurs, so the list can only shrink. Each group below removes its entries.
- [x] 2.3 Add test cases that feed the checker small in-memory sources: a lower layer importing a higher one fails, a same-layer import fails, an unknown package fails, an import resolving to `:core-data-base` passes.

## 3. Domain-neutral helpers to `:core-data-base`

- [x] 3.1 Move `activity/ActivityPhotos.kt` (`NewPhoto`, `HeldPhotos`, `upload`, `mediaViews`) with `git mv` into `core/data-base`, with its package unchanged. Make its `internal` members public.
- [x] 3.2 Take `undoingOnFailure` out of `ActivityRepository.kt` into `activity/UndoingOnFailure.kt` in `core/data-base`, with its package unchanged, and make it public.
- [x] 3.3 Remove the `KNOWN` entries these resolve: imports of these names from `clubs`, `feed`, `gear`, `profile` and `segments`. Run `:core-data:jvmTest` and `:core-data-base:jvmTest`. *Done: none of the 36 `KNOWN` entries were these, since every importer sits above `activity`. `ActivityEdit` and `MediaEdit` stayed in `:core-data`, in `activity/ActivityEdits.kt`, because they describe an activity edit, and moving them broke smart casts.*

## 4. `streams` into `activity`

- [x] 4.1 Move `streams/StreamAnalytics.kt` into `activity/` with `git mv`, change its package, and update every importer across the repo.
- [x] 4.2 Remove `streams` from the layer table and its `KNOWN` entries. Run `:core-data:jvmTest`.

## 5. `FeedState` below `activity`

- [x] 5.1 Create `data.feedstate.FeedState` (`@SingleIn(SessionScope::class)`, `@Inject`) with the overlays and cache writes design Decision 3 lists. `git mv` the `Local*` files, `CommentCountMoves` and `InteractionSubject` into `feedstate/`, and move `CachedLike` with them. Add `ActivityViews` (`activity`, `streams`, `ownViewsStartedBetween`) in `activity`, implemented by `FeedRepository`.
- [x] 5.2 Make `FeedRepository` take `FeedState` and forward each overlay property and moved read it exposes today. Add a test that the forwarded overlays are the same instances.
- [x] 5.3 Switch `activity`'s files (`ActivityRepository`, `ActivityManager`, `ActivityMoves`, `ActivityExporter`, `CombineSuggestions`, `RouteTrimmer`) to `FeedState`. Reads go through `ActivityViews`.
- [x] 5.4 Switch `profile/BlockRepository`, `profile/RecentSearches` and, where enough, other domains' overlay-only uses to `FeedState`. Leave `clubs` and `segments` for group 8. *Done for `BlockRepository`, `RecentSearches` and `GearSaves`; `GearRepository` keeps `FeedRepository` for `withLocalChanges`, which is allowed since `gear` sits above `feed`.*
- [x] 5.5 Update imports of the moved `Local*` types outside `:core-data`. Update the tests that build `FeedRepository` by hand. Remove the `activity → feed` and `profile → feed` entries this resolves from `KNOWN`. Run `:core-data:jvmTest` and `:composeApp:jvmTest`.

## 6. `activity`'s hooks (except clubs and segments)

- [x] 6.1 `PublishedTypes` in `activity`, implemented by `sport/RecentActivityTypes` with `@ContributesBinding`. `ActivityRepository` calls the hook instead of `RecentActivityTypes`.
- [x] 6.2 Move `TrainingNarrowing` from `profile` to `activity`, and add `TrainingVisibility` (`saved()` and `queued()`) in `activity`, implemented in `profile` over `ownTrainingVisibility`/`queuedTrainingVisibility`. `ActivityZonesStore` uses the hook. Update `ProfileSaves`'s import.
- [x] 6.3 `QueuedSaves` in `activity`, implemented by `importsave/ImportSaves`. `UploadQueue` uses it for `running` and `end`, and keeps reading its own DAOs.
- [x] 6.4 Add no-op fakes for these hooks to `commonTest`, update hand-built fixtures, and remove the resolved `KNOWN` entries. Run `:core-data:jvmTest`.

## 7. `auth` names no domain

- [x] 7.1 Declare `AccountCleanup`, `PendingWork` and `SignInRedirect` in `data.auth` with `@Multibinds(allowEmpty = true)`. Give `AccountCleanup` an explicit order, so `LeaveJob` keeps cancelling exports after it clears saves.
- [x] 7.2 `AuthRepository` (sign-out and session end) and `LeaveJob` run every `AccountCleanup`, catching and logging each failure as today. `SignOutCheck` builds its summary from `PendingWork`. `AuthCoordinator` routes a redirect through `SignInRedirect`.
- [x] 7.3 Contribute these: `ImportSaves` and `DataExports` (cleanup and pending work), `UploadQueue` (pending work) and `RecentSearches` (cleanup).
- [x] 7.4 Tests: sign-out and session end clear every contributed domain, and one failing cleanup doesn't stop the rest. The sign-out check reports uploads, saves and exports as before. Leaving cancels a running export. Remove the resolved `KNOWN` entries, then run `:core-data:jvmTest`.

  Note: the pending-work hook is `PendingWorkCheck` (`:core-model` already has the `PendingWork` summary it fills in). `AccountCleanup` also has `holdsLeave`, which `DataExportCleanup` answers, so `LeaveJob` asks whether an export is running without naming `export`; `LeaveJob` runs every cleanup through `AuthRepository.discardAccount`.

## 8. `clubs` and `segments` (last; after trail stewards lands)

- [x] 8.1 `SegmentTrackHooks` in `activity`, implemented in `segments` over `SegmentTracks` and `SegmentTrackSweeper`. Move `SegmentTrackMarks` to `activity` or `:core-model` (check its users). `ActivityRepository` and `ActivityManager` call the hook within the same steps as today.
- [x] 8.2 `ClubFeedDefaults` in `activity`, implemented by `clubs/ClubPrefsRepository`, carrying `ClubFeedStart` (check its users). `ActivityDefaults.clubFeed()` uses the hook.
- [x] 8.3 Contribute `GroupSessionStore` and `LiveSegmentStore` as `AccountCleanup`, and `ClubSignIns` as `SignInRedirect`. `AuthRepository` and `AuthCoordinator` no longer import `clubs` or `segments`.
- [x] 8.4 Switch `clubs` and `segments` overlay-only uses to `FeedState` where that's enough.
- [x] 8.5 Tests: publishing, editing, trimming and deleting with segment matching on still write, replace and delete the segment track. A club sign-in redirect completes the club's sign-in. Remove the last `KNOWN` entries and delete the `KNOWN` mechanism.

  Note: the segment hook is two interfaces, `SegmentTrackWrites` (on `SegmentTracks`) and `SegmentTrackSweep` (on `SegmentTrackSweeper`), and `ClubFeedDefaults` is on `ClubPrefsRepository` itself, so callers and fixtures pass the same objects. `SegmentTrackMarks` and `ClubFeedStart` moved to `activity/SegmentTrackHooks.kt`. 8.3 landed with group 7. Of 8.4, only `TrailReports` (held photos) takes `FeedState`; `ClubDiscussionRepository` needs `FeedRepository.withCommentCount`. Existing `SegmentTrackTest` covers 8.5's segment track cases; `AuthCoordinatorTest` gains the redirect case.

## 9. Verify and document

- [x] 9.1 `DomainLayersTest` passes with no known violations.
- [x] 9.2 `./gradlew check` is green. The iOS build (`xcodebuild … build`) passes, including `checkSwiftExportStubs`.
- [x] 9.3 On a device or emulator, against the local stack:
  - publish an activity with segment matching on, then edit and delete it;
  - sign out with an upload pending, and confirm the warning;
  - sign back in;
  - confirm the feed, likes, comments and blocks behave as before.

  Note (2026-12-07, Android emulator, API 33):
  - Checked and working:
    - the sign-out warning for a pending upload;
    - signing out and back in;
    - the feed;
    - liking and commenting on bob's ride;
    - blocking bob, which hid his rides, and unblocking him from Blocked accounts;
    - a manual activity: published to the PDS, edited (`clubsHidden` saved), and deleted (`RecordNotFound` afterwards).
  - Segment track, checked after copying in the Android import fix (`XmlWalk` crashed on `removeLast()` below API 35; fixed on its own branch): a routed run imported from GPX wrote its `feed.segmentTrack` to alice's `self` space; trimming 6:45 from its start replaced the track (new cid); deleting the activity removed the track (`RecordNotFound`).
- [x] 9.4 Update `.agents/rules/data-and-auth.md` and `AGENTS.md`'s data-layer paragraph: the layers, `FeedState`, and hooks contributed upward. Run `scripts/check-agent-sync.sh`.
