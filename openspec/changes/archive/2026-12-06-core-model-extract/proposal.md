# Proposal

## Why

`:core-data` is about 25k lines across 21 packages: the Room database, the outbox, OAuth sessions, every repository, and pure helpers such as unit conversion, the sport catalog, training zones and chart axes. The design system (`:ui-designsystem`) uses only those pure helpers, yet it declares `api(projects.coreData)`, so every Compose UI module sees Room, Ktor, Metro and the repositories. A pure helper also can't be reused or tested without that whole module.

This is the first, smallest step of splitting `:core-data`: give the pure code a module of its own, so the design system stops depending on the data layer.

## What Changes

- **A new `:core-model` module (`core/model`)** holds the pure client code that `:core-data` holds today. It is pure Kotlin Multiplatform: no Room, Metro, Ktor or OAuth, and no project module but `:core-lexicon`, `:core-activityfile` and `:core-location`. It takes these packages from `:core-data`:
  - `units`, except `UnitsRepository`, with each platform's `Decimals` and `DeviceRegion` actuals;
  - `training`;
  - `chart`;
  - `layout`;
  - `text`;
  - `sport`, except `RecentActivityTypes`.
- **Package names stay the same** (`io.github.solcott.activitytracker.data.units` and so on), so no import changes anywhere and Swift spells every type as it does today.
- **`:core-data` depends on `:core-model` with `api`**, so every module that reaches these types through `:core-data` today, including the feature API modules, `:app-common-api` and `:iosShell`, still compiles unchanged.
- **`:ui-designsystem` depends on `:core-model` instead of `:core-data`.**
- **`checkModuleBoundaries` enforces both rules:**
  - a `:ui-*` module never depends on `:core-data`;
  - `:core-model` depends on no project module but `:core-lexicon`, `:core-activityfile` and `:core-location`, and declares no Room, Metro or Ktor library.
- **Out of scope**, for later changes:
  - **A base data module.** Moving the database, DAOs, outbox, DI scopes and `SessionClients` into a base module the domain code builds on.
  - **A domain split.** Per-domain data modules, which first need the cycles between `activity` and `feed`, `segments`, `clubs`, `profile` and `gear` broken.
  - **Contracts off `:core-data`.** `:app-common-api` and the feature API modules can't drop `:core-data` yet. They use more than pure types: the DI scopes (`data.di`, in 64 imports across the API modules), `toDataError`, `ClubEventRepository.zoneOf`, `isPending`, and types such as `SharedPlace`, `CardPreviewData`, `CombineCue` and `SegmentedPolyline` that live beside repositories. Moving those types first needs the base data module.
  - **Renaming the moved packages** from `data.*` to a `model.*` package.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `dev/module-boundaries`: adds a requirement that pure client models live in a module apart from the data layer, and that the design system depends on them rather than on the data layer, with the build failing on either edge.

## Impact

- **Build:**
  - `settings.gradle.kts` (the new `core/model`);
  - a new `core/model/build.gradle.kts`;
  - `core/data/build.gradle.kts`;
  - `ui/designsystem/build.gradle.kts`;
  - `build-logic/convention/src/main/kotlin/ModuleBoundaries.kt` and its test.
- **Code:** about 30 source files and their tests move from `core/data/src/*/kotlin/.../data/{units,training,chart,layout,text,sport}` to `core/model/src/*`, unchanged.
- **Quality tooling:**
  - The moved files' entries leave `core/data/detekt-baseline.xml`, and `:core-model` gets a baseline of its own if any are left.
  - `checkSwiftExportStubs` must still pass. The Swift code names `ChartAxis`, `BandStop`, `ZoneTone`, `PixelSpan`, `ChartBreakLabel`, `UnitSystem`, `SportCategory` and `ThresholdChange`, which now reach Swift through `:core-model` instead of `:core-data`.
- **Docs:** `AGENTS.md`/`CLAUDE.md` (the commands and the architecture paragraph on shared modules), and the module list in `build-logic.md` if it names `:core-data`'s contents.
- **Unaffected:**
  - runtime behavior;
  - the Room schema;
  - the AppView;
  - lexicons.
