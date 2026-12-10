# Tasks

## 1. Owner's shared page

- [x] 1.1 Build no `manage` for a shared activity (a `space.for-my.activity` URI) in `ActivityDetailPresenter`, so the owner's shared page offers no Edit, Delete, Trim, Combine or Export, and its menu holds only Open in the other app. Add an owner shared-page sample (`isOwn = true`) to `ActivityDetailSamples`. Verify with a presenter test that the owner's shared page has no `manage` and no Delete in `ownerMenu`, and that the other app's record is never queued for deletion from it.

## 2. Lexicons

- [x] 2.1 Add an optional `followDeletes` boolean (on when absent) to `actor.sharePrefs`, and a `#sharedCore {name, public}` def referenced by an optional `sharedCore` on `feed.defs#viewerState`. Regenerate the models and `config/detekt/generated-lexicon.yml`. Verify with `./gradlew lintLexicons`, `LexiconMirrorTest` and `checkGeneratedLexiconTypes`.
- [x] 2.2 Add the owner-only query `app.activitytracker.feed.getSharedCoreDeletes` (no parameters, returns the rkeys and when each was seen) and its `Nsid` and descriptor. Verify with `LexiconMirrorTest` and the `lexicon-auditor` agent reporting no mismatch.

## 3. AppView

- [x] 3.1 Add `APPVIEW_OWN_CLIENT_IDS` to the AppView config, defaulting to its hosted client metadata URL plus the native apps' client id, and a helper deciding whether a for-my row's client id is foreign (set and not ours). Verify with config tests, and a test that a row with no client id is never foreign.
- [x] 3.2 Add migration V105 (V102 and V103 are left to timeline-p95; formy_activities moved from V101 to V104 when main took V101): `formy_core_deletes(author_did, rkey, seen_at)` keyed by (did, rkey), and an index on `formy_activities(activity_uri)`. Add the table to `Indexer.ACCOUNT_ROWS`. Verify with the migration test on H2 and `AccountDeletionTest`.
- [x] 3.3 Write a tombstone in `FormyIndex.deleteFormyActivity` when the deleted row was foreign and an `activities` row exists at its `activity_uri`, for Jetstream and reindex deletes only (not decode failures or `profileChanged`). Drop it on upsert of the record, when the activity row goes (`Indexer` deletes, `dropSpace`, `deleteActor`), and after 30 days. Verify with indexer tests for each: foreign delete with and without our activity, our own record deleted, a record with no writer, decode failure, record re-created, activity deleted, and expiry.
- [x] 3.4 Serve `feed.getSharedCoreDeletes` through `xrpcViewerQuery`, listing only the viewer's own tombstones. Verify with route tests: the owner gets their list, anyone else gets only their own (empty), and an unauthenticated call is refused.
- [x] 3.5 Fill `viewer.sharedCore` in `Views.hydrate` for the owner only: one batched query on `formy_activities` by `activity_uri` for foreign rows, named through `FormyClients` after the transaction. Verify with view tests: the owner sees the other app's name, other viewers see none, and our own or writer-less records give none.

## 4. Drafts from a shared record

- [x] 4.1 Add `FormyDraft.from(record, blob?)` in `:core-data-activity`. With a file, cap the blob fetch at 50 MB, read it with `ActivityFileReader`, lay the record's title and description over it, and keep the file as the source (`feed/activity-source-file`). Without one, build a summary draft from `FormyActivities.asActivity`'s figures and the polyline route with no stream, track or segment track. Turn a day-precision start into local midnight in the record's `utcOffsetMinutes`, else the device zone, with Start time at Only me. The draft carries `rkey = K`. Verify with `jvmTest` cases for a FIT-backed record, a summary-only record, a day-precision start, an over-cap blob and an unreadable file (the last two fall back to the summary with a note).
- [x] 4.2 Add `stillFree`-style checking at save: just before queueing a draft with a shared rkey, re-read that rkey in the repo and every tier space and refuse with a clear error when an activity is already there. Verify with a repository test where a second device saved first.

## 5. Bring into the app

- [x] 5.1 Give `ImportActivityScreen` a `shared` argument (the for-my AT-URI), with its link route and `LinkSample` in `AppLinkRoutes`. The presenter fills the preview from `FormyDraft`, shows a From card above the form naming the app and the summary-only note when there's no file, prefills visibility from the athlete's defaults, and takes the public-copy note (section 7) from the shared view's name. Verify with presenter tests for both draft kinds and an `AppLinkRoutes` round-trip test.
- [x] 5.2 After saving, hide the shared URI from cached lists until the AppView indexes our activity (a `feed.deletes`-style overlay), and leave the other app's record and our for-my mirror untouched at K. Verify with a repository test that the run is listed once after save, and a test that no `space.for-my.activity/K` write is queued with sharing on.
- [x] 5.3 On the owner's shared page, add the From card's filled Bring into the app (explanation line, Open in the other app as a text action), opening the preview, in Compose and SwiftUI with strings (`generateIosResources`). Verify with a UI test that the owner sees it and another viewer doesn't, new screenshots (`updateDebugScreenshotTestDefaultTestSuite`) and iOS snapshots on the iOS 26.0 simulator.

## 6. Bring in all

- [x] 6.1 Add `SharedActivities.notBroughtIn()` in `:core-data-activity`: page the athlete's `space.for-my.activity` records from their repo newest first, keep those another app wrote, and drop rkeys holding a `feed.activity` of theirs (read once from the repo and each tier space). Add `hasAny()` reading one page. Verify with tests over a fake PDS: ours dropped, brought-in rkeys dropped, matched-but-not-brought-in kept, and a listing failure reported.
- [x] 6.2 Add shared records as a batch import source: a planned item kind holding the record's AT-URI and CID, re-read from the PDS (record, then blob) when the runner reaches it, an `UploadSource.Shared` label, and resume after a stopped run. Scanning yields summaries through `FormyDraft` so the duplicate search and in-batch check run unchanged. Verify with batch tests: 120 shared records with 3 repeating activities here lists 120 and flags those 3, two apps' copies of one workout are flagged in-batch, and an interrupted run resumes.
- [x] 6.3 Offer Bring in all: a tonal info banner leading the own activity list when a loaded page holds a shared activity ("N workouts from other apps aren't in the app yet", text button Bring in), and a row in Activity defaults' Other apps card when `hasAny()` finds one. Both open the batch import with the shared source. Compose and SwiftUI, strings, samples. Verify with presenter and UI tests, screenshots and iOS snapshots.

## 7. Public-copy note

- [x] 7.1 Add a `keptPublicBy: String?` to `VisibilityFields`, filled by `EditVisibility.seed` from `viewer.sharedCore` (falling back to the cached view offline) and by the Bring in preview from the shared view. Verify with presenter tests that Edit of a brought-in activity carries the name and one whose for-my record is ours carries none.
- [x] 7.2 Show the ink line "<App> keeps this workout public, whatever you choose here." with More under the choices of `VisibilityPicker`, `DetailVisibilityPicker`, `ActivityVisibilityForm` and the activity form's Who sees it, and under Edit's Who sees it card, in Compose and SwiftUI. Verify with UI tests, screenshots and iOS snapshots.

## 8. Following deletes

- [x] 8.1 Read and save `followDeletes` through `SharePrefsRepository` (on when absent), and add the switch row to Activity defaults' Other apps card with its explanation and More, in Compose and SwiftUI. Verify with a repository test, a presenter test, a UI test, screenshots and iOS snapshots.
- [x] 8.2 Add a session-start sweep run from `SessionRunner.runWork` (once per session, like `LegacyGroupMigration`): while `followDeletes` is on, call `feed.getSharedCoreDeletes`, and for each rkey read `space.for-my.activity/K` with `readOwnRepoRecord`; only a confirmed not-found queues the normal delete (`ActivityManager.delete` with the activity's view from `getActivity`). A found record or a failed read leaves the activity. Verify with tests: deleted in Kimbia deletes ours with its streams, track and source; PDS unreachable keeps it and retries next session; record still there keeps it; setting off does nothing; an activity already deleted is a no-op.

## 9. Docs and integration

- [x] 9.1 Describe adoption in AGENTS.md and `.agents/rules/data-and-auth.md`: Bring in at a shared rkey, the shared batch source, the tombstones and the confirmed-delete sweep, and `APPVIEW_OWN_CLIENT_IDS`. Verify by running `rules-check-drift` with no drift reported.
- [x] 9.2 On the local stack as alice, write a for-my record as another app (a fixed `createdWith`), bring it in as Followers, and confirm `feed.activity/K` in her Followers space and the other app's record unchanged. Then delete that record, start a new session, and confirm the activity is gone; repeat with the setting off and confirm it stays. Verify by reading her repo and spaces after each step.
- [x] 9.3 Run `./gradlew check` and the iOS build and tests, and confirm they pass.

## Workflow follow-up

- Archive the change once reviewed, then sync `feed/formy-adoption` into the main specs.
