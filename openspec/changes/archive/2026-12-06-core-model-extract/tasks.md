# Tasks

## 1. The module

- [x] 1.1 Add `core/model` to `settings.gradle.kts`'s module list, next to `core/data`. Add `core/model/build.gradle.kts`:
  - applies `activitytracker.kmp.library`;
  - `commonMain`: `api(projects.coreLexicon)`, `api(projects.coreActivityfile)`, `implementation(libs.compose.runtime.annotation)` and `implementation(libs.normalize)`;
  - no Room, KSP or Metro plugin.

  Verify: `:core-model:tasks` configures.
- [x] 1.2 With `git mv`, move every source file of the `units`, `training`, `chart`, `layout`, `text` and `sport` packages from `core/data/src/<set>/kotlin/…/data/` to the same path under `core/model/src/<set>/`, except `units/UnitsRepository.kt` and `sport/RecentActivityTypes.kt`:
  - sets: `commonMain`, `commonJvmMain`, `iosMain`, `wasmJsMain`;
  - contents and package declarations unchanged.

  Verify: `git status` shows only renames for these files, and `find core/data/src -path '*/data/{units,sport}/*'` lists only the two files that stay.
- [x] 1.3 Move their tests to `core/model/src/{commonTest,jvmTest}` the same way, except `UnitsRepositoryTest`. Add to `:core-model` any test dependency they import that the convention doesn't provide.

  Verify: `:core-model:jvmTest` passes with the same test count these classes had in `:core-data`.

## 2. Dependents

- [x] 2.1 In `core/data/build.gradle.kts`, add `api(projects.coreModel)`. Drop `implementation(libs.normalize)` if nothing left in `:core-data` imports `doist.x.normalize`.

  Verify: `:core-data:compileKotlinJvm` and `:core-data:jvmTest` pass.
- [x] 2.2 In `ui/designsystem/build.gradle.kts`, replace `api(projects.coreData)` with `api(projects.coreModel)`.

  Verify: `:ui-designsystem:compileKotlinJvm` passes, and `grep -rn "activitytracker.data\." ui/designsystem/src` names only the moved packages.

## 3. Boundaries

- [x] 3.1 In `ModuleBoundaries.kt`, add two `boundaryViolation` cases:
  - a `:ui-*` module depending on `:core-data`;
  - `:core-model` depending on any project module but `:core-lexicon`, `:core-activityfile` and `:core-location`.

  Add cases for both to `ModuleBoundariesTest`.

  Verify: `./gradlew -p build-logic :convention:test` passes.
- [x] 3.2 Give `checkModuleBoundaries` `:core-model`'s declared external dependencies. Fail it, naming the module and the library, on any in group `androidx.room`, `androidx.room3` (Room 3, which this repo uses), `io.ktor` or `dev.zacsweers.metro`, or `androidx.sqlite`. Add a test for the failing and the passing case.

  Verify: `:convention:test` passes. Temporarily adding `implementation(libs.room.runtime)` to `:core-model` makes `checkModuleBoundaries` fail, naming both; then revert it.
- [x] 3.3 Check that both new project-edge rules fire: temporarily add `api(projects.coreData)` to `:ui-designsystem`, then to `:core-model`; `checkModuleBoundaries` fails, naming both modules each time. Revert both.

## 4. Docs

- [x] 4.1 Update `AGENTS.md` (which `CLAUDE.md` mirrors):
  - the architecture paragraph on shared homes gets `:core-model`: the pure unit, sport, training, chart, layout and text helpers, with no Room, Metro or network;
  - `.agents/rules/build-logic.md` gets the new boundaries if it lists `checkModuleBoundaries`' rules.

  Verify: `scripts/check-agent-sync.sh` passes.

## 5. Verification

- [x] 5.1 Run `./gradlew format`, then `./gradlew check` through the gradle-runner agent (`scripts/gradlew-queued.sh`). Verify: it passes with no reference screenshot updated, and the total test count equals the count before the change.
- [x] 5.2 Build the iOS app with `xcodebuild … CODE_SIGN_IDENTITY=- build`, which runs `:iosExport:embedSwiftExportForXcode` and `:iosExport:checkSwiftExportStubs`. Verify: it succeeds and the stub check reports nothing new. If Swift can't find a moved type, give `:core-model` a `moduleName` in `iosExport/build.gradle.kts` (design, Risks) and rebuild.
