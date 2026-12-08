# Proposal

## Why

Phase 4b (`core-data-layer-two`) gave the bottom layer of `:core-data`'s domains modules of their own: `:core-data-feedstate`, `-auth`, `-moderation` and `-recording`. `activity` is the next layer up (layer 3): it imports only those and the base, and reaches every higher domain through a hook it declares (`PublishedTypes`, `TrainingVisibility`, `QueuedSaves`, `SegmentTrackWrites`, `ClubFeedDefaults`). It is also the largest domain (47 main files, about 6,800 lines, the repository, manager, combiner, matcher, trimmer, privacy zones and upload queue), so moving it is what most shortens `:core-data`'s build and test cycle, and `feed`, `profile` and the layer-6 domains then move against a module that exists.

## What Changes

- **A new module `:core-data-activity`** (`core/data-activity`), beneath `:core-data`. It depends on `:core-data-base`, `:core-data-feedstate` and `:core-data-auth` (what `activity` imports), plus `:core-activityfile` and `:core-location`, and never on `:core-data`.
- **Files move with `git mv`, packages unchanged,** from every source set (`commonMain` and the `InAppRecorder` actuals for Android, iOS, JVM and wasm). No import in any other module changes. `:core-data` declares the module with `api`, as it does the others, so presenters and apps change nothing.
- **Tests move with their code** where they need nothing from `:core-data`'s fixtures: the `activity` package's tests (including `trim/`), `ReferenceRidePowerCurveTest` with its `streams/` resource, and the root-package `ActivityCombinerTest`, `ActivityMatcherTest` and `DataKindsTest`. Tests that need `FakeAthletePds`, `TestSession` or the hook builders stay in `:core-data`.
- **`DomainLayersTest` reads the new module,** and its layer table keeps `activity` at layer 3 across modules.
- **`checkModuleBoundaries`** gains `:core-data-activity`: forbidden wherever `:core-data` is, never depending on `:core-data`, and not depended on by any bottom-layer domain module or the base.

## Capabilities

### New Capabilities

### Modified Capabilities
- `dev/module-boundaries`: the `activity` domain has a module beneath `:core-data`, and no domain below it depends on that module.

## Impact

- `settings.gradle.kts` and one new `build.gradle.kts`; `core/data/build.gradle.kts` gains one `api` line.
- 47 main files, about 18 test files and one test resource move. No class, package or signature changes outside the data layer except the boundary rules in `build-logic`.
- `internal` declarations that `:core-data` still uses (the repositories above it call `activity`'s) become public; the compiler names each.
- The Swift export reaches the data layer through `:iosShell`'s signatures, so no export change is expected; the stub check must still pass.
- Docs: `AGENTS.md` and `.agents/rules/data-and-auth.md` and `build-logic.md`.
