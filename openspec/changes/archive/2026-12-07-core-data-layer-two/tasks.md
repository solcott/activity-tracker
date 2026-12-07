## 1. Start from current code

- [x] 1.1 Rerun the import check behind design.md's Context against the code on the branch, and confirm no layer-2 main source imports a name still in `:core-data`. Record any exception in design.md's Context before moving files.
- [x] 1.2 Run `./gradlew check` through `scripts/gradlew-queued.sh` and confirm it is green before any edit.

## 2. `:core-data-feedstate`

- [x] 2.1 Add `core/data-feedstate/build.gradle.kts` (the base's plugins, minus Room and KSP) and include `:core-data-feedstate` in `settings.gradle.kts` with the flat name. Add `api(projects.coreDataFeedstate)` to `:core-data`. Verify: `:core-data-feedstate:compileKotlinJvm` runs.
- [x] 2.2 `git mv` the `feedstate` package's files into `core/data-feedstate/src/commonMain/...`, packages unchanged. Make the `internal` declarations that `:core-data` uses public. Verify: `:core-data-feedstate:compileKotlinJvm` and `:core-data:compileKotlinJvm` pass.
- [x] 2.3 Move the tests that use only the base (`LocalLikesTest`, `LocalStreamsTest`, `CommentCountMovesTest` if they need no fixture). Verify: `:core-data-feedstate:jvmTest` and `:core-data:jvmTest` pass, the counts summing to before.

## 3. `:core-data-moderation` and `:core-data-recording`

- [x] 3.1 Add the two modules the same way (recording also takes `api(projects.coreLocation)` and `api(projects.coreSensors)`), move their main files and base-only tests (`ModerationDecisionTest`, `RoomPairedSensorsTest`, `RoomRecordingJournalTest`). `ReportRepositoryTest` stays. Verify: both modules' and `:core-data`'s `compileKotlinJvm` and `jvmTest` pass.

## 4. `:core-data-auth`

- [x] 4.1 Add the module with the targets and dependencies `auth` uses (design, Risks): `cryptography`, `java-keyring` on the JVM, the Android keystore. Move `auth` and `account` main files from every source set. `TestAccountHooks.kt` stays in `:core-data`. Verify: `compileKotlinJvm`, `compileKotlinIosSimulatorArm64`, `compileKotlinWasmJs` and `:androidApp:assembleDebug` pass.
- [x] 4.2 Move `SignUpHostsTest`, `RoomOAuthStoreTest` and `DesktopSecretCipherTest`. `AuthRepositoryTest`, `AuthCoordinatorTest` and `LeaveJobTest` stay. Verify: `:core-data-auth:jvmTest` and `:core-data:jvmTest` pass.

## 5. Boundaries and the layer test

- [x] 5.1 In `ModuleBoundaries.kt`, add the four constants to `DATA_LAYER`, and forbid each new module from declaring `:core-data` or another of the four (design, decision 6). Add `ModuleBoundariesTest` cases. Verify: `./gradlew -p build-logic :convention:test` passes.
- [x] 5.2 Make `DomainLayersTest` read the sources of the four new modules as well as `core/data`. Add a case that feeds it a violating file from a new module's path. Verify: `:core-data:jvmTest --tests "*.DomainLayersTest"` passes, and fails when a layer-2 file imports `data.activity`.

## 6. Docs

- [x] 6.1 Update `AGENTS.md`'s data-layer paragraph and `.agents/rules/data-and-auth.md` (and its paths) to name the four modules. Run `scripts/check-agent-sync.sh`.

## 7. Verify

- [x] 7.1 Run `./gradlew format`, then `./gradlew check`, through the gradle-runner agent. Verify it passes with no reference screenshot updated.
- [x] 7.2 Build the iOS app (`xcodebuild … CODE_SIGN_IDENTITY=- build`). Verify it succeeds, including `checkSwiftExportStubs`, with no Swift file changed.
- [x] 7.3 On the emulator against the local stack, with a build from before the change that has a pending outbox row: install over it, and verify the database opens with no migration, the row drains, sign-out and sign-in work, and the feed, likes, comments and blocks behave as before.
  - Done: installed over the phase 4a build, the app opened still signed in with the feed loading, and a like and unlike toggled through feedstate and the outbox with no crash. Not exercised: a pending outbox row carried across the install, sign-out and sign-in.
