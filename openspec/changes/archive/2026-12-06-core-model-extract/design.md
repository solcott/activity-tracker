# Design

## Context

What the moving code imports today, outside its own packages:
- `:core-lexicon` types: `Sport`, `ActivityType`, `TrainingDetails`, the zone models and the threshold limits;
- `DeviceThresholds` from `:core-activityfile` (in `training/ThresholdUpdates.kt`);
- `androidx.compose.runtime.Immutable` (`libs.compose.runtime.annotation`);
- `doist.x.normalize` (in `text/Diacritics.kt`);
- `kotlin.math` and `kotlin.time`;
- platform locale APIs in the `units` actuals.

Two classes in those packages use the database or DI and stay behind in `:core-data`:
- `units/UnitsRepository.kt` (Metro, `SessionScope`, `ProfileRepository`);
- `sport/RecentActivityTypes.kt` (Metro, `AppDatabase`, `FeedRepository`).

The `units` package has `expect`/`actual` pairs:
- `Decimals` and `DeviceRegion`, with actuals in `commonJvmMain`, `iosMain` and `wasmJsMain`;
- `commonJvmMain` covers Android and desktop; `:core-data` also has a `nonWebMain` set.

`:ui-designsystem` imports from `:core-data` only the `units`, `sport`, `training`, `chart` and `layout` packages.

The move from the other side:
- `:app-common-api` and the 24 feature API modules import other `:core-data` packages too, including `data.di` in 64 places, so they keep `:core-data` in this change.
- The iOS app names eight of the moving types (`ChartAxis`, `BandStop`, `ZoneTone`, `PixelSpan`, `ChartBreakLabel`, `UnitSystem`, `SportCategory`, `ThresholdChange`). Swift export spells a type reached through another module's signatures by its full Kotlin name, because a reached module gets no top-level names.

`checkModuleBoundaries` (`build-logic/convention/src/main/kotlin/ModuleBoundaries.kt`):
- reads each module's declared project dependencies and applies `boundaryViolation(from, to)`;
- treats `:ui-*` modules as `ModuleKind.Ui` and `:core-*` modules as `Other`;
- doesn't look at external libraries today.

## Goals / Non-Goals

**Goals:**
- The pure helpers compile in a module with no Room, Metro, Ktor or OAuth.
- `:ui-designsystem` no longer sees the data layer.
- Nothing else changes: no import edits, no Swift edits, no behavior change. `check` and the iOS build pass with no reference screenshot updated.
- The two new boundaries fail the build when crossed.

**Non-Goals:**
- A base data module (database, outbox, DI scopes).
- Per-domain data modules.
- Taking `:app-common-api` or the feature API modules off `:core-data`.
- Renaming packages.
- Moving `ModerationDecision`, `SentComment`, `DetailGroup` or other single types out of domain packages. None of them would let a consumer drop `:core-data` yet.

## Decisions

### 1. Keep the package names

The files move with their packages unchanged (`io.github.solcott.activitytracker.data.units`, …). Kotlin allows a package to span modules, and these packages have no files left behind except `UnitsRepository` and `RecentActivityTypes`, which keep theirs.

Why:
- About 250 imports across feature modules, `:app-common-api`, `:ui-designsystem`, `:app-common-ui`, `:iosShell` and the tests stay as they are.
- Swift's fully spelled names stay valid, since they come from the package, not the module.
- The commit is a pure move that `git log --follow` traces.

Alternative considered: a `io.github.solcott.activitytracker.model.*` package. That's clearer, but it touches every import site and the Swift aliases in the same change as the module split. It's left for a later change, if ever.

### 2. The module: `core/model`, `:core-model`, `activitytracker.kmp.library`

It uses the same convention as `:core-lexicon` and `:core-location`, so it gets every client target, the `jvm()` test target, detekt, ktfmt and the Android namespace derived from its path. It applies no Room, KSP or Metro plugin.

Its dependencies:
- `api(projects.coreLexicon)`, since lexicon types are in its signatures;
- `api(projects.coreActivityfile)`, for `DeviceThresholds` in `ThresholdUpdates`' signature;
- `implementation(libs.compose.runtime.annotation)`;
- `implementation(libs.normalize)`.

It mirrors `:core-data`'s source sets: `commonMain`, `commonJvmMain`, `iosMain`, `wasmJsMain`, plus `commonTest` and `jvmTest`. The `commonJvm` group comes from the convention's default hierarchy template (`KmpLibraryConventionPlugin`), so the build script declares no source sets of its own.

`:core-data` adds `api(projects.coreModel)`, so modules that reach these types through `:core-data` today keep compiling. It also keeps `implementation(libs.normalize)` only if something left in `:core-data` still uses it.

### 3. `:ui-designsystem` switches to `api(projects.coreModel)`

It stays `api` because its public components take `UnitSystem`, `ChartAxis` and the like. `:ui-resources` doesn't need it.

Modules that relied on the design system to reach `:core-data` transitively: every `-ui` module and `:app-common-ui` also depend on their `-api` module or on `:app-common-api`, which carries `:core-data`, so they keep compiling. The full `check` confirms that.

### 4. Two boundary rules in `boundaryViolation`, plus a library check for `:core-model`

Two new cases in `boundaryViolation`:
- `from` starts with `:ui-` and `to == ":core-data"`: "design-system modules depend on :core-model, never on :core-data".
- `from == ":core-model"` and `to` isn't one of `:core-lexicon`, `:core-activityfile` or `:core-location`: ":core-model depends only on :core-lexicon, :core-activityfile and :core-location".

The task gets a third input, the declared external dependencies of `:core-model` (group and name). It fails on any whose group is `androidx.room`, `androidx.room3` (Room 3), `io.ktor` or `dev.zacsweers.metro`, or which is `androidx.sqlite`. This reads declared dependencies only, like the rest of the task, so it needs no resolution and stays cacheable.

Alternative considered: a separate task for the library rule. One task keeps one place to look and one test class (`ModuleBoundariesTest`).

### 5. Tests move with their code

Every test under the six packages moves to `:core-model`'s matching test set, except `UnitsRepositoryTest`: `ClockTest`, `DecimalsTest`, `DistanceFieldValueTest`, `UnitConversionsTest`, the training tests, the chart tests, `DiacriticsTest`, `SportCatalogTest`, `ClubStatSportCatalogTest` and the `ProviderActivityTypes` fixture. None uses the database or a fake PDS.

`:core-model`'s test dependencies are `kotlin("test")` from the convention, plus whatever those tests import today. The implementation step reads them.

### 6. Detekt baseline

`:core-data` has no `detekt-baseline.xml` today, so there's nothing to carry over. If `detekt` reports anything in `:core-model` that it didn't report in `:core-data`, for example a rule whose config is per module, fix the finding. Don't add a baseline.

## Risks / Trade-offs

- **A package split across two modules** (`data.units` and `data.sport` keep one file each in `:core-data`).
  - The risk: tools that assume one module per package, such as a future Swift export rule, could trip.
  - Mitigation: Kotlin and Swift export accept it today, and the iOS build and `checkSwiftExportStubs` are part of verification. If the stub check flags a declaration, move `UnitsRepository` to a `data.units.repository` package or rename the package then.
- **A transitive Metro runtime.** `:core-location` applies the Metro plugin, so `:core-model` reaches Metro's runtime through `:core-activityfile`. The spec forbids declaring it, not reaching it. Removing it would mean splitting `:core-location`, which is out of scope.
- **The Swift export moves types from one module to another.** Moved types now arrive through `:core-model`.
  - The risk: if the export spells a reached module's types differently from `:core-data`'s, the Swift code that names the eight types fails to compile.
  - Mitigation: build the iOS app. If it fails, give `:core-model` a `configure(projects.coreModel) { moduleName = … }` line like `:core-activityfile`'s and adjust the aliases.
- **Build time.** One more module adds a little configuration time, and `:core-data`'s compile shrinks by about 2,000 lines. No measurable change is expected either way. This change isn't about build speed.
