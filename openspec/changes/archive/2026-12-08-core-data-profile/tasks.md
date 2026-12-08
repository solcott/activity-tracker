## 1. Start from current code

- [x] 1.1 Rerun the import check behind design.md's Context against the branch: resolve every `data.*` import in `profile`'s main files and confirm none names a declaration still in `:core-data`. Record any exception in design.md's Context before moving files.
- [x] 1.2 Confirm the branch's last `check` is still green for the code (only OpenSpec changed since), or run `./gradlew check` through `scripts/gradlew-queued.sh`.

## 2. `:core-data-profile`

- [x] 2.1 Add `core/data-profile/build.gradle.kts` (the sibling modules' plugins and Metro; `api` on `:core-data-base`, `-feedstate`, `-auth` and `-activity`) and include `core/data-profile` in `settings.gradle.kts`. Add `api(projects.coreDataProfile)` to `:core-data`. Verify: `:core-data-profile:compileKotlinJvm` runs.
- [x] 2.2 `git mv` the `profile` package's 12 main files into `core/data-profile/src/commonMain/...`, packages unchanged. Make the `internal` declarations that `:core-data` (main and tests) uses public. Verify: `:core-data-profile:compileKotlinJvm`, `:core-data:compileKotlinJvm` and `:core-data:compileTestKotlinJvm` pass, then compile iOS simulator, wasm and Android for the new module.
- [x] 2.3 Verify: `:core-data:jvmTest` passes with the same count as before, and `:composeApp:jvmTest` passes.

## 3. Boundaries and the layer test

- [x] 3.1 In `ModuleBoundaries.kt`, add `CORE_DATA_PROFILE` to `DATA_MODULE_LAYERS` at 5. Add a `ModuleBoundariesTest` case (it can't declare `:core-data`; the base, the layer-2 modules, `:core-data-activity` and `:core-data-feed` can't declare it; `:core-data` and presenters may; API and design-system modules may not). Verify: `./gradlew -p build-logic :convention:test` passes.
- [x] 3.2 Add a `DomainLayersTest` case with a violating file under `data-profile/` (a profile file importing `data.clubs`). Verify: the test passes.

## 4. Docs

- [x] 4.1 Update `AGENTS.md`'s data-layer paragraph, `.agents/rules/data-and-auth.md` (paths and the layers paragraph) and `build-logic.md`'s layer-table sentence to name `:core-data-profile`. Run `scripts/check-agent-sync.sh`.

## 5. Verify

- [x] 5.1 Run `./gradlew format`, then `./gradlew check`, through the gradle-runner agent. Verify it passes with no reference screenshot updated.
- [x] 5.2 Build the iOS app (`xcodebuild … CODE_SIGN_IDENTITY=- build`). Verify it succeeds, including `checkSwiftExportStubs`, with no Swift file changed.
- [x] 5.3 On the emulator against the local stack, install over a build from before the change: verify the database opens with no migration, the feed loads, the athlete's own profile opens and an edit saves, and another athlete's profile opens.
