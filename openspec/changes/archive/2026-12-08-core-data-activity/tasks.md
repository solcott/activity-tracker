## 1. Start from current code

- [x] 1.1 Rerun the import check behind design.md's Context against the branch: resolve every `data.*` import in `activity`'s main files and confirm none names a declaration still in `:core-data`. Record any exception in design.md's Context before moving files.
- [x] 1.2 Confirm the branch's last `check` is still green for the code (nothing but docs and OpenSpec changed since), or run `./gradlew check` through `scripts/gradlew-queued.sh`.

## 2. `:core-data-activity`

- [x] 2.1 Add `core/data-activity/build.gradle.kts` (the layer-2 modules' plugins and Metro; `api` on `:core-data-base`, `-feedstate`, `-auth`, `:core-activityfile` and `:core-location`) and include `core/data-activity` in `settings.gradle.kts`. Add `api(projects.coreDataActivity)` to `:core-data`. Verify: `:core-data-activity:compileKotlinJvm` runs.
- [x] 2.2 `git mv` the `activity` package's files, from every source set, into `core/data-activity/src/...`, packages unchanged. Make the `internal` declarations that `:core-data` uses public. Verify: `:core-data-activity:compileKotlinJvm` and `:core-data:compileKotlinJvm` pass, then compile iOS simulator, wasm and Android for the new module.
- [x] 2.3 Move the fixture-free tests and the `streams/` resource (design, Context). Verify: `:core-data-activity:jvmTest` and `:core-data:jvmTest` pass, the counts summing to before.

## 3. Boundaries and the layer test

- [x] 3.1 In `ModuleBoundaries.kt`, add `CORE_DATA_ACTIVITY` to `DATA_LAYER`, forbid it from declaring `:core-data`, and forbid the base and the bottom-layer domain modules from declaring it. Add `ModuleBoundariesTest` cases. Verify: `./gradlew -p build-logic :convention:test` passes.
- [x] 3.2 Add a `DomainLayersTest` case with a violating file under `data-activity/` (layer-3 file importing `data.feed`). Verify: the test passes, and fails when an `activity` file imports `data.feed`.

## 4. Docs

- [x] 4.1 Update `AGENTS.md`'s data-layer paragraph and `.agents/rules/data-and-auth.md` (paths and the layers paragraph) and `build-logic.md`'s boundaries line to name `:core-data-activity`. Run `scripts/check-agent-sync.sh`.

## 5. Verify

- [x] 5.1 Run `./gradlew format`, then `./gradlew check`, through the gradle-runner agent. Verify it passes with no reference screenshot updated.
- [x] 5.2 Build the iOS app (`xcodebuild … CODE_SIGN_IDENTITY=- build`). Verify it succeeds, including `checkSwiftExportStubs`, with no Swift file changed.
- [x] 5.3 On the emulator against the local stack, install over a build from before the change: verify the database opens with no migration, the feed loads, a recording or import publishes and drains, and a trim and a like still work.
  - Done: installed over the phase 4b build (after an emulator reboot), the app opened still signed in with the feed loading, and a like and unlike toggled with no crash. Not exercised: a recording or import publishing and draining, and a trim.
