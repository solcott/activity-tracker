# Design

## Context

Observed on the code after phase 6 (`core-data-feed`):

| | Files | Lines |
|---|---|---|
| `profile` main (`commonMain` only) | 12 | 1,378 |
| tests in the `profile` package (`jvmTest`) | 7 | 1,771 |

- What `profile` imports from `data.*`: `activity` (20 imports), `di` and `db` (the base), `feedstate` (3), `auth.AccountCleanup` (`:core-data-auth`), `training.*` (`ThresholdChange`, `ThresholdUpdates`, `TrainingHistory`, in `:core-model`), and the base's `isInvalidSwap`, `ownBlobUrl`, `outcomeOf`, `outcomeFlow` and `readPages`. It imports no declaration that `:core-data` still holds, and not `feed`. `activity` imports `profile.AthleteSpaces`, which is the base's, not this module's.
- Metro: `ProfileTrainingVisibility` binds `activity`'s `TrainingVisibility` hook, `RecentSearchesCleanup` contributes an `AccountCleanup` into `auth`'s set, and `ProfileSaves` contributes its outbox operation into the base's map. Each moves with its contribution.
- Who calls `profile` from above: two files in `segments` and one in `units`, which stay in `:core-data`.
- Tests. None moves:
  - `ProfileRepositoryTest`, `ProfileFollowTest`, `ProfileSetupTest` and `FollowRequestsRepositoryTest` test the moving code but need `FakeAthletePds` and `TestProfiles` (`:core-data` jvmTest).
  - `AthleteSpacesTest` tests `:core-data-base`'s `AthleteSpaces`; `CalendarDateTest` and `ProfileSportsTest` test `:core-model`'s `CalendarDate` and `ProfileSports`. They share the package name only, so moving them into `:core-data-profile` would put them beside code they don't test.
- Phases 3 to 6 are the model: the build script, the `api` re-export, making `internal` declarations public, one line in `DATA_MODULE_LAYERS`.

## Goals / Non-Goals

**Goals:**
- `profile` builds apart from `:core-data`, so a change in a layer-6 domain no longer recompiles it.
- No import, package or signature changes outside the data layer.
- The new edge is held by `check`.

**Non-Goals:**
- Moving the layer-6 domains (later phases).
- Changing behavior, the schema or the Room database.
- Extracting `FakeAthletePds` or `TestProfiles` so the profile tests can move, or moving the three tests above to `:core-data-base` and `:core-model`, where their code is (each a separate piece of work).

## Decisions

### 1. One module, `:core-data-profile`

`profile` is one domain whose files share types (`ProfileRepository`, `OwnProfile`, `ProfileSaves`). It depends on `:core-data-base`, `:core-data-feedstate`, `:core-data-auth` and `:core-data-activity` with `api` (their types appear in its signatures; the compile settles each). It doesn't need `:core-data-feed`.

### 2. `:core-data` re-exports it with `api`

As for the other modules, so presenters, the host and the apps keep depending on `:core-data` only.

### 3. `internal` becomes public where `:core-data` uses it

The callers are `segments`, `units` and the profile tests that stay. A declaration marked `internal` that code staying in `:core-data` calls is made public; the compile names each.

### 4. No test moves, so the module has none of its own yet

Its code stays covered by the four tests in `:core-data`, which run against it through the `api` dependency. The `:core-data` test count stays at today's 1,016 plus any test this change adds.

### 5. The layer test reads the module

`DomainLayersTest.loadAll` reads every `core/data-*` module but the base, so `core/data-profile` is read with no loader change. A violating-file case from the new module's path is added (a profile file importing `data.clubs`).

### 6. Boundary rules

`ModuleBoundaries.kt` adds `CORE_DATA_PROFILE` to `DATA_MODULE_LAYERS` at 5. The table's one rule then forbids it from declaring `:core-data` and forbids the base, the bottom-layer modules, `:core-data-activity` and `:core-data-feed` from declaring it; `DATA_LAYER` (its keys) keeps the API modules and the design system off it. `ModuleBoundariesTest` gets a case.

### 7. Swift export

`iosExport` reaches the data layer through `:iosShell`'s signatures, so the move changes nothing for Swift if packages and types stay. The iOS build and the stub check confirm it.

## Risks / Trade-offs

- **Hook bindings in the session graph.** `TrainingVisibility` has one binding, from this module. If the module were left out of a graph, Metro would fail the build, not drop it silently; `RecentSearchesCleanup` and the `ProfileSaves` operation are multibindings, which could be missed silently. Mitigation: `:composeApp:jvmTest` builds the real graph, and the emulator run saves a profile and signs out.
- **No tests in the new module** until the fixtures are extracted.
- **Build cache.** The first build after the move is cold for `:core-data` and `:core-data-profile`.
