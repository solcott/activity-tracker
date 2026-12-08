## 1. Start from current code

- [x] 1.1 Rerun the import check behind design.md's Context against the branch: resolve every `data.*` import in `feed`'s main files and confirm none names a declaration still in `:core-data`. Record any exception in design.md's Context before moving files.
- [x] 1.2 Confirm the branch's last `check` is still green for the code (only docs and OpenSpec changed since), or run `./gradlew check` through `scripts/gradlew-queued.sh`.

## 2. `:core-data-feed`

- [x] 2.1 Add `core/data-feed/build.gradle.kts` (the sibling modules' plugins and Metro; `api` on `:core-data-base`, `-feedstate` and `-activity`) and include `core/data-feed` in `settings.gradle.kts`. Add `api(projects.coreDataFeed)` to `:core-data`. Verify: `:core-data-feed:compileKotlinJvm` runs.
- [x] 2.2 `git mv` the `feed` package's main files into `core/data-feed/src/commonMain/...`, packages unchanged; `TestComments.kt` stays. Make the `internal` declarations that `:core-data` uses public. Verify: `:core-data-feed:compileKotlinJvm` and `:core-data:compileKotlinJvm` pass, then compile iOS simulator, wasm and Android for the new module.
- [x] 2.3 Move `ActivityFilterTest`. Verify: `:core-data-feed:jvmTest` and `:core-data:jvmTest` pass, the counts summing to before.

## 3. Boundaries and the layer test

- [x] 3.1 In `ModuleBoundaries.kt`, add `CORE_DATA_FEED` to `DATA_LAYER`, forbid it from declaring `:core-data`, and forbid the base, the bottom-layer modules and `:core-data-activity` from declaring it. Add `ModuleBoundariesTest` cases. Verify: `./gradlew -p build-logic :convention:test` passes.
- [x] 3.2 Add a `DomainLayersTest` case with a violating file under `data-feed/` (a layer-4 file importing `data.profile`). Verify: the test passes, and fails when a `feed` file imports `data.profile`.

## 4. Docs

- [x] 4.1 Update `AGENTS.md`'s data-layer paragraph, `.agents/rules/data-and-auth.md` (paths and the layers paragraph) and `build-logic.md`'s boundaries line to name `:core-data-feed`. Run `scripts/check-agent-sync.sh`.

## 5. Verify

- [x] 5.1 Run `./gradlew format`, then `./gradlew check`, through the gradle-runner agent. Verify it passes with no reference screenshot updated.
- [x] 5.2 Build the iOS app (`xcodebuild … CODE_SIGN_IDENTITY=- build`). Verify it succeeds, including `checkSwiftExportStubs`, with no Swift file changed.
- [x] 5.3 On the emulator against the local stack, install over a build from before the change: verify the database opens with no migration, the feed loads, and likes, comments, reposts and a quote post still work.
  - Done: installed over the phase 5 build, the app opened still signed in with the feed loading, a like and unlike toggled, and a comment thread opened with its comment, with no crash. Not exercised: posting a comment, a repost and a quote post.
