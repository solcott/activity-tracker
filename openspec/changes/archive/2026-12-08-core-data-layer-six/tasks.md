## 1. Start from current code

- [x] 1.1 Rerun the import survey behind design.md's Context against the branch: for each of the nine domains, resolve every `data.*` import in its main files (all source sets) to the module that declares it, and confirm none names a declaration of another layer-6 domain except `units`. Record any exception in design.md's Context before moving files.
- [x] 1.2 Confirm the branch's last `check` is still green for the code (only OpenSpec changed since), or run `./gradlew check` through `scripts/gradlew-queued.sh`.

## 2. The nine modules

- [x] 2.1 Add `core/data-<domain>/build.gradle.kts` for `units`, `clubs`, `divesites`, `export`, `gear`, `importsave`, `invites`, `segments` and `sport` (the sibling modules' plugins and Metro; `api` on the data modules each imports, per design.md's table; the libraries its code uses) and include each in `settings.gradle.kts`. Add their nine `api` lines to `:core-data`.
- [x] 2.2 `git mv` each domain's main files, every source set, into its module, packages unchanged. Leave `:core-data`'s `jvmMain` test helpers where they are. Make the `internal` declarations used across the new module lines public. Verify: each module's `compileKotlinJvm`, then `:core-data:compileKotlinJvm` and `:core-data:compileTestKotlinJvm`, pass.
- [x] 2.3 Remove from `:core-data` the `implementation` libraries nothing left in it uses. Verify: compile the nine modules and `:core-data` for iOS simulator, wasm and Android.
- [x] 2.4 `git mv` the six fixture-free tests (`ArchiveNamesTest`, `BlobRefsTest`, `GearAutoAssignTest`, `BookmarkSourceKeeperTest`, `SegmentRouteTest`, `LeaderboardBracketsTest`) into their modules' `jvmTest`; a test that turns out to need a `:core-data` fixture stays. Verify: the modules' `jvmTest`, `:core-data:jvmTest` and `:composeApp:jvmTest` pass, and the tests across `:core-data` and the nine modules add up to today's 1,017 plus any this change adds, less any it replaces.

## 3. Boundaries and the layer test

- [x] 3.1 In `ModuleBoundaries.kt`, add the nine constants to `DATA_MODULE_LAYERS`, `CORE_DATA_UNITS` at 6 and the rest at 7. Add a `ModuleBoundariesTest` case (a layer-7 module can't declare another, `units` can't declare one, none can declare `:core-data`, lower modules can't declare them; `:core-data` and presenters may; API and design-system modules may not). Verify: `./gradlew -p build-logic :convention:test` and `checkModuleBoundaries` pass.
- [x] 3.2 In `DomainLayersTest`, put `units` at 6 and the other eight at 7, and make a same-layer import fail at every layer, dropping `TOP_DOMAINS` and the cycle check. Replace `cycleAmongTopDomainsFails` with a case where a layer-7 file imports another layer-7 domain, and add one with a violating file under `data-units/` (importing `segments`). Verify: the test passes.

## 4. Docs

- [x] 4.1 Update `AGENTS.md`'s data-layer paragraph, `.agents/rules/data-and-auth.md` (paths and the layers paragraph) and `build-logic.md`'s layer-table sentence to name the nine modules, `units` beneath the rest, and `:core-data` as holding no domain code. Run `scripts/check-agent-sync.sh`.

## 5. Verify

- [x] 5.1 Run `./gradlew format`, then `./gradlew check`, through the gradle-runner agent. Verify it passes with no reference screenshot updated.
- [x] 5.2 Build the iOS app (`xcodebuild … CODE_SIGN_IDENTITY=- build`). Verify it succeeds, including `checkSwiftExportStubs`, with no Swift file changed.
- [x] 5.3 On the emulator against the local stack, install over a build from before the change: verify the database opens with no migration, the feed loads, the Clubs tab lists clubs and one opens, Settings' gear list opens and a gear edit saves, a segment page and its leaderboard open, switching units saves and switches back, and the import screen opens.
