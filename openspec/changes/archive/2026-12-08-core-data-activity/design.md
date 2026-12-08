# Design

## Context

Observed on the code after phase 4b (`core-data-layer-two`):

| | Files | Lines |
|---|---|---|
| `activity` main, `commonMain` | 43 (one more directory, `trim/`) | 6,799 |
| `InAppRecorder` actuals (android, ios, jvm, wasmJs) | 4 | 21 |
| tests in the `activity` package (`commonTest` 13, `jvmTest` 2) | 15 | 1,640 |

- What `activity` imports from `data.*`: `di` and `db` (the base), `feedstate` (9 imports) and `auth` (2), both now modules, and `units`, `sport`, `feed.SentComment` and `profile.AthleteSpaces`, which resolve to `:core-model` and `:core-data-base`, not to a domain in `:core-data` (checked by finding each declaration). It imports no declaration that `:core-data` still holds, so nothing needs inverting. The upward edges are the hooks phase 4a added.
- Other libraries it uses: `:core-activityfile` (26 imports), `:core-location` (29), the atproto client and `dataresult`, which the base already exposes with `api`, and kermit.
- Test placement. Moves, because nothing in them needs `:core-data`'s fixtures: the `activity` package's `commonTest` files (`ActivityDraftTest`, `ActivityPairingTest`, `CombineCueTest`, `PolylineDetailTest`, `PrivacySettingsTest`, `RouteBreaksTest`, `StreamAnalyticsTest`, `NoOpHooks`, and `trim/`'s five files), `CombineRulesTest` and `ReferenceRidePowerCurveTest` (with `jvmTest/resources/streams/edge840-mtb-power.csv`, which nothing else in `:core-data` reads) and, from the root package, `ActivityCombinerTest`, `ActivityMatcherTest` and `DataKindsTest`. Stays: every other root-package test that touches activity types, because it uses `FakeAthletePds`, `signedInTestSession`, `TestProfiles` or `TestSegments` (`ActivityRepositoryTest`, `UploadQueueTest`, `OutboxPacerTest`, `PrivacyZonesTest` and the rest).
- `NoOpHooks.kt` (no-op `PublishedTypes`, `TrainingVisibility` and `QueuedSaves`) has no user left anywhere; it moves with its package. Deleting it is a separate cleanup.
- Phases 3 and 4b are the model: the module's build script, `api` re-export from `:core-data`, making `internal` declarations public.

## Goals / Non-Goals

**Goals:**
- `activity` builds and tests apart from `:core-data`, so a change to the feed, profile or a layer-6 domain no longer recompiles it.
- No import, package or signature changes outside the data layer.
- The new edge is held by `check`.

**Non-Goals:**
- Moving feed, profile or any higher domain (later phases).
- Changing behavior, the schema or the Room database.
- Splitting `ActivityRepository` or `ActivityManager`, or deleting `NoOpHooks`.

## Decisions

### 1. One module, `:core-data-activity`

`activity` is one domain with one layer; its files call each other freely (the repository, manager, combiner, trimmer and upload queue share types), so splitting it would only add edges. It depends on `:core-data-base`, `:core-data-feedstate` and `:core-data-auth` with `api` (their types appear in its signatures; the compile settles each), `:core-activityfile` and `:core-location` with `api` as `:core-data` declares them.

### 2. `:core-data` re-exports it with `api`

As for the other modules, so every presenter, the host and the apps keep depending on `:core-data` only.

### 3. `internal` becomes public where `:core-data` uses it

`feed`, `profile`, `clubs`, `segments`, `importsave`, `export` and the rest call into `activity`. A declaration marked `internal` that code staying in `:core-data` calls is made public; the compile names each. No other visibility changes.

### 4. Only fixture-free tests move

A test moves when it needs nothing from `:core-data`'s jvmMain or jvmTest helpers. The two modules' test counts must sum to today's (`:core-data` 1,178 and the four layer-2 modules' 57, and `:composeApp` 55 unchanged).

### 5. The layer test reads the module

`DomainLayersTest.loadAll` already reads every `core/data-*` module but the base, so `core/data-activity` is read without a change to the loader. A violation case from the new module's path is added.

### 6. Boundary rules

`ModuleBoundaries.kt` gains `CORE_DATA_ACTIVITY`, which joins `DATA_LAYER`, so the API modules and the design system are kept off it. It is forbidden from declaring `:core-data`. The bottom-layer domain modules and the base are forbidden from declaring it, so a layer-2 module can't depend upward. `ModuleBoundariesTest` gets a case for each.

### 7. Swift export

`iosExport` reaches the data layer through `:iosShell`'s signatures, so the move changes nothing for Swift if the packages and types stay. The iOS build and the stub check confirm it.

## Risks / Trade-offs

- **Hooks and the session graph.** `activity` declares hooks (`@ContributesBinding` is on the higher domains' side) and contributes its own bindings per module. A missing `api` line would leave a binding out silently. Mitigation: `:composeApp:jvmTest` builds the real session graph, and the emulator run uses it.
- **Many callers need public declarations.** Higher domains use `activity` heavily, so the first compile may name dozens of `internal` declarations. They are fixed by deleting the keyword, with no behavior change.
- **Test fixtures.** `FakeAthletePds` and `TestSession` stay in `:core-data`, so most activity tests stay; the module's own coverage is thin until a later phase extracts fixtures.
- **Build cache.** The first build after the move is cold for `:core-data` and `:core-data-activity`.
