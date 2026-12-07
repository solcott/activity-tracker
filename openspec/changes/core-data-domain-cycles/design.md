# Design

## Context

The motivation is in proposal.md. Below is the state of `:core-data`'s `commonMain` as of the archive of `core-data-base` (commit `8fd9c7ed`). Each line is an import between domains that resolves to a declaration in `:core-data` itself. Imports that resolve to `:core-model` or `:core-data-base` don't count: phase 3 kept packages, so `data.activity`, `data.profile` and others exist in several modules.

| From → to | Files: what they use |
|---|---|
| activity → feed | `ActivityRepository`, `ActivityManager`, `ActivityMoves`, `ActivityExporter`, `CombineSuggestions`, `RouteTrimmer`: `FeedRepository`'s overlays (`rewrites`, `deletes`, `localComments`, `localReposts`, `localStreams`, `heldPhotos`), its cache updates (`updateCached`, `updateCachedCounts`, `updateCachedPost`), its reads (`activity(uri)`, `streams(uri)`, `ownViewsStartedBetween`), plus `CachedLike`, `InteractionSubject`, `LocalComments`, `LocalLikes`, `SentComment` and `asSubject` |
| activity → segments | `ActivityRepository`: `SegmentTracks.put`/`putSurfaceFixes`/`takeStale`, `SegmentTrackSweeper.sweep`. `ActivityManager`: `SegmentTracks.put`/`delete`/`marks`, `SegmentTrackMarks` |
| activity → clubs | `ActivityDefaults.clubFeed()`: `ClubPrefsRepository.startForNewActivity()`, `ClubFeedStart` |
| activity → importsave | `UploadQueue`: `ImportSaves.running` and `end()`, plus its own reads of the `importSaves` DAO |
| activity → profile | `ActivityZonesStore` implements `TrainingNarrowing` and calls `ownTrainingVisibility()` and `queuedTrainingVisibility()`, which are `internal` in `profile` and lean on `ownDetails` and `ownProfileRecord` |
| activity → sport | `ActivityRepository`: `RecentActivityTypes.remember(type)` |
| activity ↔ streams | `CombinedSummary`, `KeptStats` and `RouteBreaks` use `StreamAnalytics`; `StreamAnalytics` uses `CombinedRoute` |
| auth → others | `AuthRepository` (sign-out and session end): `ImportSaves.signedOut`, `DataExports.signedOut`, `GroupSessionStore.signedOut`, `RecentSearches.signedOut`, `LiveSegmentStore.signedOut`. `LeaveJob`: `DataExports.current`/`cancel`, `ImportSaves.signedOut`. `SignOutCheck`: `UploadQueue.summary`, `ImportSaves.hasSaves`, `DataExports.hasExport`. `AuthCoordinator`: `ClubSignIns.owns`/`complete` |
| clubs → auth | `ClubSignIns`, `GroupSessions`: `AuthBrowser`, `SecretCipher`, `decryptOrNull`, `PENDING_SIGN_IN_FOR` |
| feed → activity | `FeedRepository`: `OwnActivity`, `pendingActivity`. `OwnActivitySearch`: `MatchSpan`, `OwnActivity`. `LocalRewrites`: `HeldPhotos`, `mediaViews`. `QuotePosts`: `undoingOnFailure` |
| sport → feed | `RecentActivityTypes`: `FeedRepository.authorActivities` (the feed cache) |
| profile → feed | `BlockRepository`: `LocalBlocks`, `FeedRepository`. `RecentSearches`: `feed.localBlocks` |
| clubs, gear, profile, segments → activity | mostly `HeldPhotos`, `NewPhoto`, `upload` and `undoingOnFailure`; besides those, `segments` uses `CombinedRoute`, `PrivacyZones`, `RouteTrim`, `PublishTrim` and `ActivityTrackStore`, and `gear` uses `ActivityManager`, `ActivityPlaces` and `ActivityDevicesStore` |

The platform source sets add only test support (`jvmMain`'s `di/TestSession.kt` and `clubs/TestClubSessions.kt`) and `nonWebMain`'s `export/ArchiveFile.kt` (→ `activity.ExportedFile`). Neither forms a cycle.

The helpers `NewPhoto`, `HeldPhotos`, `SessionClients.upload` and `mediaViews` (`activity/ActivityPhotos.kt`) and `undoingOnFailure` (`activity/ActivityRepository.kt:588`) name no domain.

## Goals / Non-Goals

**Goals:**
- No import cycle between `:core-data`'s domain packages. A test fails on any import that goes against the layers.
- Each inversion keeps today's behaviour, its order of effects included: for example, the segment track is still written inside the same publish step.

**Non-Goals:**
- Creating new modules, apart from moving the helpers into the existing `:core-data-base`.
- Shrinking `FeedRepository`'s public surface for presenters.
- Ordering the domains inside layer 6. They may use each other as long as the test's cycle check passes (Decision 6).

## Decisions

### 1. The layers
| Layer | Packages |
|---|---|
| 1 | `:core-data-base` (any package) |
| 2 | `feedstate` (new), `account`, `auth`, `moderation`, `recording` |
| 3 | `activity` (which takes in `streams`) |
| 4 | `feed` |
| 5 | `profile` |
| 6 | `clubs`, `divesites`, `export`, `gear`, `importsave`, `invites`, `segments`, `sport`, `units` |
| 7 | `di` (test-support graphs in `jvmMain`) |

`profile` gets a layer of its own because `segments` and `units` both use `ProfileRepository`, and `profile` uses neither.

*Alternative:* one flat layer above `feed`, holding the order only with a cycle check. That was rejected: phase 4b needs to know what can move first, and a named order says it.

### 2. Helpers go to the base with their package kept
`git mv` moves `ActivityPhotos.kt` into `core/data-base`, along with `undoingOnFailure`, which comes out of `ActivityRepository.kt` into its own file `activity/UndoingOnFailure.kt`. Packages stay `data.activity`, as phase 3 did with `Places.kt` and the outbox. Any `internal` among them becomes public.

*Alternative:* a new package such as `data.media`. That was rejected because it changes imports in about 10 files for no gain: a split package is already the norm here.

### 3. `feedstate` takes the overlays and the cache-level operations activity needs
A new `@SingleIn(SessionScope::class)` class `FeedState` in package `data.feedstate` owns:
- `localLikes`, `localPosts`, `heldPhotos`, `rewrites`, `localStreams`, `deletes`, `localComments`, `commentMoves`, `localBlocks`, `localReposts`, `localQuotes` and `likeOverrides`;
- the Room feed-cache writes `updateCached`, `updateCachedCounts` and `updateCachedPost`;
- the AppView reads `activity` uses: `activity(uri)`, `streams(uri)` and the view-level range read behind `ownViewsStartedBetween`.

The `Local*` files, `CommentCountMoves`, `InteractionSubject` (with `CachedLike`, `asSubject` and `SentComment`) and `FeedDiscards` move into `feedstate`.

`FeedRepository` takes `FeedState`. It keeps its timeline, author, post, comment and club reads, and everything that returns `OwnActivity`. It forwards each overlay property it exposes today (`val heldPhotos get() = state.heldPhotos`, and so on) and the moved reads, so presenters keep compiling.

Domain code in `:core-data` that needs only the overlays or those reads takes `FeedState` in place of `FeedRepository`: `activity`, plus `profile/BlockRepository` and `RecentSearches` and `segments/SegmentNames` where that's enough.

*Rule for the implementer:* if a member that is to move needs a type from `activity` (for example, it returns `OwnActivity`), it stays in `FeedRepository`, and its caller in `activity` gets it through a hook (Decision 4). Record each such case in tasks.md.

*Alternative:* move all of `FeedRepository` below `activity`. That was rejected because its own-activity reads build `OwnActivity` from outbox rows, which is `activity`'s knowledge.

### 4. Inversions from `activity`: single bindings that the higher domain contributes
Each hook is an interface in `data.activity`, implemented in the higher domain with `@ContributesBinding(SessionScope::class)`:

| Hook (in `activity`) | Methods (from today's calls) | Implemented in |
|---|---|---|
| `SegmentTrackHooks` | `put`, `putSurfaceFixes`, `delete`, `marks`, `takeStale`, `sweep` | `segments` (`SegmentTracks` + `SegmentTrackSweeper`) |
| `ClubFeedDefaults` | `startForNewActivity(): ClubFeedStart` | `clubs` (`ClubPrefsRepository`) |
| `QueuedSaves` | `counts`, `running`, `end`, `cancel` as `UploadQueue` uses them | `importsave` (`ImportSaves`) |
| `PublishedTypes` | `remember(type)` | `sport` (`RecentActivityTypes`) |
| `TrainingVisibility` | `saved()`, `queued()` | `profile` (wrapping `ownTrainingVisibility`/`queuedTrainingVisibility`) |

The types these hooks carry (`SegmentTrackMarks`, `ClubFeedStart`) move to `activity` with `git mv`, or to `:core-model` if they're already pure values used by contracts. Check each one's users. `TrainingNarrowing` moves from `profile` to `activity`; `ProfileSaves` (layer 5) keeps calling it.

A single binding, not a set, because there is exactly one implementation and today's call sites need a return value.

*Alternative:* events on a `SharedFlow` that higher domains collect. That was rejected because it loses ordering and the failure path: a publish must fail if writing its segment track fails, as it does today.

### 5. `auth`'s hooks are multibound sets that it declares
Declared in `data.auth`, each with `@Multibinds(allowEmpty = true)`:
- `AccountCleanup { suspend fun signedOut(did: Did) }`. `AuthRepository` (both sign-out paths) and `LeaveJob` run every member in turn, catching and logging each failure as today. The contributions are `ImportSaves`, `DataExports` (`signedOut`, and `cancel` for leave, through a `leaving` flag or a second method), `GroupSessionStore`, `RecentSearches` and `LiveSegmentStore`.
- `PendingWork { suspend fun pending(did): PendingKind? }`. `SignOutCheck` combines them into today's summary. `UploadQueue`, `ImportSaves` and `DataExports` contribute.
- `SignInRedirect { fun owns(state: String?): Boolean; suspend fun complete(params) }`. `AuthCoordinator` hands a redirect to the first one that owns it, otherwise it treats it as the account's own. `ClubSignIns` contributes.

The order matters where today's code depends on it. In `LeaveJob`, `exports.cancel` comes after `saves.signedOut`. Where it matters, give the set an explicit `order` property and sort by it. Don't rely on the order Metro builds the set in.

*Alternative:* move the sign-out orchestration up to a top-level class above every domain. That was rejected because it would pull `AuthRepository` itself above the domains, and `clubs` needs `auth` below it.

### 6. The layer test is plain code in `:core-data`'s `jvmTest`
`DomainLayersTest` works in four steps:
1. It reads every `.kt` file under `core/data/src/*Main/kotlin`, finding the module directory the way existing source-reading tests do. `LexiconMirrorTest` is the example.
2. It indexes the top-level declarations per domain package.
3. For each `import …data.<pkg>.<Name>` whose `<Name>` is declared in `:core-data` under another domain, it checks that the importer's layer is above the imported one.
4. It also fails on a domain package missing from the table, and on a cycle within layer 6.

The failure message names the file, the import and both layers.

*Alternative:* Konsist. It was rejected: its layer assertions work by package, and phase 3's split packages mean a package name doesn't say which module a declaration lives in. The test has to resolve each import against `:core-data`'s own declarations anyway, which is most of the code.

### 7. `streams` folds into `activity`
`git mv streams/StreamAnalytics.kt activity/`, with the package changed and its users' imports updated. That's 8 files outside `:core-data` at most.

## Risks / Trade-offs

- **[Trail stewards edits `clubs` and `segments` on `main`]** → Merge `main` into this branch first (task group 1), and do the `clubs` and `segments` contributions last. If stewards is still in progress, stop before those groups.
- **[Metro reports a missing binding only when the graph is built]** → After each group, build `:app-graph` and `composeApp`'s graph through `:composeApp:jvmTest` and the iOS export, not just `:core-data` (tasks 5.5 and 9.2).
- **[The order of sign-out cleanup changes]** → Decision 5's `order`. `AuthRepositoryTest` and `LeaveJobTest` (or their equivalents) assert that every cleanup still runs and that one failing doesn't stop the rest.
- **[`FeedState` and `FeedRepository` both hold the overlays, and a caller reads a stale copy]** → There is one instance: `FeedRepository` forwards, it doesn't copy. A test asserts `feed.heldPhotos === state.heldPhotos`.
- **[Hand-built test fixtures]** → Many tests construct `ActivityRepository` and `FeedRepository` directly. Give the hooks no-op fakes in `commonTest` (`NoSegmentTracks`, and so on) so fixtures stay short.

## Migration Plan

This change only refactors code. There's no data or wire change, and rollback is a revert. Commit in small commits split by concern, one per task group, as the earlier phases did.
