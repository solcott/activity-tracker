# Proposal

## Why

Phase 7 (`core-data-profile`) gave `profile`, layer 5, a module of its own. What is left in `:core-data` is layer 6: nine domains (`clubs`, `divesites`, `export`, `gear`, `importsave`, `invites`, `segments`, `sport`, `units`), 76 main files and about 10,300 lines. They import only the modules below them and, within layer 6, only `units` (which `invites` and `segments` import). With every lower layer already in a module of its own, all nine can move in one phase, which ends the split: a change in one domain stops recompiling the other eight, and `:core-data` is left holding no domain code.

## What Changes

- **Nine new modules beneath `:core-data`**, one per domain, packages unchanged, files moved with `git mv`: `:core-data-units`, `:core-data-clubs`, `:core-data-divesites`, `:core-data-export`, `:core-data-gear`, `:core-data-importsave`, `:core-data-invites`, `:core-data-segments` and `:core-data-sport` (`core/data-<domain>`). Each depends with `api` on the modules below it that it imports, and on no sibling except `units`, which `invites` and `segments` declare.
- **Platform files move with their domain:** `export`'s and `importsave`'s `androidMain`, `iosMain`, `jvmMain`, `nonWebMain` and `wasmJsMain` sources (the `ExportFilesBindings` and `SourceKeeperBindings` actuals, the file-system, OPFS, bookmark and Android source keepers), with the libraries they use (`kmp-zip`, FileKit, `kotlinx-io`).
- **`units` gets its own layer.** The layer tables put `units` at 6 and the other eight at 7, so `invites` and `segments` depend on a lower layer and no two modules of one layer depend on each other.
- **`:core-data` keeps no domain code.** It declares every data module with `api`, as today, so presenters, the host and the apps change nothing. It keeps its `jvmMain` test helpers (`signedInTestSession`, `testClubSessions`, `testImportSaves`, `InMemoryExportFiles`, `testAccountCleanups`, `fakeGetComments`), which presenter tests and `composeApp` use, and the tests that need `FakeAthletePds`, `TestProfiles`, `TestSegments` or those helpers.
- **Fixture-free tests move** with the code they test: `ArchiveNamesTest`, `BlobRefsTest` (export), `GearAutoAssignTest` (gear), `BookmarkSourceKeeperTest` (importsave), `SegmentRouteTest` and `LeaderboardBracketsTest` (segments).
- **`DomainLayersTest`** reads the nine modules (its loader already reads every `core/data-*` module but the base) and checks the new table.
- **`checkModuleBoundaries`:** the nine join `DATA_MODULE_LAYERS`, `units` at 6 and the rest at 7, below `:core-data`.

## Capabilities

### New Capabilities

### Modified Capabilities
- `dev/module-boundaries`: each layer-6 domain has a module of its own beneath `:core-data`, `units` beneath the other eight, and `:core-data` holds no domain code.

## Impact

- `settings.gradle.kts`, nine new `build.gradle.kts` files, and `core/data/build.gradle.kts` (nine `api` lines; the `implementation` libraries only the moved code used leave it).
- 76 main files and 6 tests move. No class, package or signature changes outside the data layer except the boundary rules' layer table.
- `internal` declarations used across the new module lines (by a sibling, or by `:core-data`'s tests and test helpers) become public; the compiler names each.
- The Swift export reaches the data layer through `:iosShell`'s signatures, so no export change is expected; the stub check must still pass.
- Docs: `AGENTS.md`, `.agents/rules/data-and-auth.md` and `build-logic.md`.
