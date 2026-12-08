# Design

## Context

Observed on the code after phase 7 (`core-data-profile`). Main files include every source set; `jvmMain` test helpers are left out.

| Domain | Main files | Lines | Imports from `data.*` (by module) | Hooks it contributes |
|---|---|---|---|---|
| `units` | 1 | 90 | profile, base | |
| `clubs` | 14 | 3,290 | activity, auth, feed, feedstate, base | `AccountCleanup`, `ClubFeedDefaults`, `SignInRedirect` |
| `divesites` | 2 | 166 | activity, base | |
| `export` | 18 | 1,432 | activity, auth (with `account`), base | `AccountCleanup`, `PendingWorkCheck` |
| `gear` | 6 | 1,135 | activity, feed, feedstate, base | `OutboxOperation` |
| `importsave` | 13 | 954 | activity, auth (with `account`), base | `AccountCleanup`, `PendingWorkCheck`, `QueuedSaves` |
| `invites` | 1 | 319 | activity, feed, **units**, base | |
| `segments` | 20 | 2,867 | activity, auth, feed, feedstate, profile, **units**, base | `AccountCleanup`, `SegmentTrackWrites` |
| `sport` | 1 | 63 | activity, feed, base | `PublishedTypes` |

- Within layer 6 the only imports are `invites` → `units` and `segments` → `units`. No domain imports `clubs`, `divesites`, `export`, `gear`, `importsave`, `invites`, `segments` or `sport`.
- Platform source sets: only `export` (`androidMain`, `iosMain`, `jvmMain`, `nonWebMain`, `wasmJsMain`: the `ExportFilesBindings` actuals, `FileSystemExportFiles`, `ArchiveFile`, `OpfsExportFiles`, `ArchiveDownload`, `JsBulkBytes`) and `importsave` (the same five: the `SourceKeeperBindings` actuals, `AndroidSourceKeeper`, `BookmarkSourceKeeper`, `PickedFileSource`, `NoSourceKeeper`). Everything else is `commonMain`.
- Libraries only the moved code uses: `kmp-zip` and `kmp-zip-kotlinx` (export), `kotlinx-io-core` and `kotlinx-serialization-json-io` (export, importsave), `kotlin-retry` (export, units), FileKit (export, importsave; also an `api` of `:core-data` for presenters), and the Compose runtime annotation (gear, segments).
- `:core-data`'s `jvmMain` holds test helpers that presenter tests, `:app-common-presenter-testing` and `composeApp` use: `TestSession` (`signedInTestSession`), `TestClubSessions`, `TestAccountHooks` (`testAccountCleanups`, `testPendingWork`), `TestImportSaves`, `TestComments` and `InMemoryExportFiles` (with `testDataExports`). They name types from several domains, so they stay in `:core-data`.
- Tests of the moving code: 49 files in `jvmTest`. Six need no fixture from `:core-data` and move: `ArchiveNamesTest`, `BlobRefsTest`, `GearAutoAssignTest`, `BookmarkSourceKeeperTest`, `SegmentRouteTest`, `LeaderboardBracketsTest`. The rest use `FakeAthletePds`, `signedInTestSession`, `TestProfiles`, `TestSegments`, `ClubRepositoryFixture` or the helpers above, and stay. `SportUsageTest` tests `:core-model`'s `SportUsage` and stays.
- `DomainLayersTest` has every layer-6 domain at 6 and lets them import each other without a cycle (`TOP_DOMAINS`); `checkModuleBoundaries` has `:core-data` at the top of `DATA_MODULE_LAYERS`.

## Goals / Non-Goals

**Goals:**
- Every domain builds apart from the others: a change in one recompiles only it and the modules above it.
- `:core-data` holds no domain code, only the re-exports, the test helpers and the tests that need them.
- No import, package or signature changes outside the data layer, and every new edge is held by `check`.

**Non-Goals:**
- Changing behavior, the schema or the Room database.
- Extracting `FakeAthletePds`, `TestProfiles`, `TestSegments` or the `jvmMain` helpers so more tests can move (separate work).
- Retiring `:core-data` or pointing presenters at the domain modules directly.
- Splitting a domain further (`clubs` and `segments` stay one module each).

## Decisions

### 1. One module per domain, all in this phase

Each domain becomes `:core-data-<domain>` (`core/data-<domain>`), using the sibling modules' build script (`activitytracker.kmp.library`, serialization, Metro). Nine small modules rather than one `:core-data-top` keep the gain of the split: `gear` and `clubs` no longer recompile each other. They move in one phase because they don't depend on each other (bar `units`) and the pattern is the one phases 4 to 7 used.

### 2. `units` at layer 6, the other eight at 7

`invites` and `segments` import `units`, and the module rule lets a data module declare only a lower layer. Putting `units` at 6 and the rest at 7 keeps that one rule; `units` imports only `profile` and the base, so it fits below them.

### 3. Dependencies: `api` on what each imports

Each module declares with `api` the data modules it imports (Context's table), plus `:core-data-base`, since their types appear in signatures; the compile settles each. Libraries move with their users as `implementation`, except where `:core-data` already exposes them with `api` (FileKit, Room, `dataresult`), which the module declares the same way.

### 4. `:core-data` keeps its `api` lines and helpers, and drops what only moved code used

Its `api` declarations stay, so dependents see the same types, and it gains nine. Its `implementation` libraries that no remaining source or test uses (`kmp-zip`, `kotlinx-io`, `kotlin-retry` and the others the compile names) are removed. `commonMain` is left empty; the `jvmMain` helpers and the tests stay.

### 5. `internal` becomes public where another module uses it

The users across the new lines are `invites` and `segments` (calling `units`), and `:core-data`'s `jvmMain` helpers and tests. A declaration marked `internal` that one of them uses is made public; the compile names each. A test that needs an `internal` of its module and is fixture-free moves rather than widening it.

### 6. The layer test: one rule for every layer

With each domain in a module of its own, a domain can't import one of its own layer without declaring a sibling module, which `checkModuleBoundaries` refuses. `DomainLayersTest` follows: `units` at 6, the other eight at 7, and a same-layer import fails at every layer. Its top-layer allowance (`TOP_DOMAINS`) and cycle check go, and their test (`cycleAmongTopDomainsFails`) is replaced by one where a layer-7 file importing another layer-7 domain fails. A case from a moved module's path (`data-units` importing `segments`) is added. `:core-data`'s `jvmMain` test helpers move from layer 7 to 8, above every domain, and stay free to import each other (`TestClubSessions` uses `TestSession`).

### 7. Boundary rules

`ModuleBoundaries.kt` adds the nine constants to `DATA_MODULE_LAYERS` (`CORE_DATA_UNITS` at 6, the rest at 7). The table's rule then refuses a layer-7 module declaring another, `units` declaring any of them, any of them declaring `:core-data`, and any lower module declaring one; `DATA_LAYER` keeps API modules and the design system off them. `ModuleBoundariesTest` gets a case.

### 8. Swift export

`iosExport` reaches the data layer through `:iosShell`'s signatures; the packages and types don't change. The iOS build and the stub check confirm it.

## Risks / Trade-offs

- **Silently missing multibindings.** Seven domains contribute into sets and maps (`AccountCleanup`, `PendingWorkCheck`, `QueuedSaves`, `OutboxOperation`, `PublishedTypes`): a module left off a graph's classpath would drop them without a build error. Mitigation: every module stays reachable through `:core-data`'s `api`, `:composeApp:jvmTest` builds the real graph, and the emulator run exercises gear saves, imports, clubs and sign-out.
- **Platform actuals.** `export` and `importsave` carry `expect`/`actual` bindings in five source sets; a missed file fails one target's compile. Mitigation: compile JVM, Android, iOS simulator and wasm for both modules before the tests.
- **A large diff.** 82 files move in one change. Mitigation: `git mv` only, packages unchanged, and commits split by concern (the modules, the boundaries, the docs).
- **Few tests in the new modules** until the fixtures are extracted; the moved code stays covered by `:core-data`'s tests through the `api` dependencies.
- **Build cache.** The first build after the move is cold for `:core-data` and the nine modules.
