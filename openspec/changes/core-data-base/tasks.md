# Tasks

## 1. Invert the outbox's domain references, still inside `:core-data`

- [x] 1.1 Make operation kinds a map multibinding (design, decision 2):
  - `SessionOutboxOperations` takes `Map<String, Provider<OutboxOperation>>`, declared `@Multibinds(allowEmpty = true)`;
  - `ActivityMoves`, `GearSaves`, `ProfileSaves`, `GearDefaults`, `GearCollections` and `SelfRecordSaves` each contribute themselves with `@ContributesIntoMap(SessionScope::class)` and `@StringKey` of their `KIND`.

  If Metro can't do `Provider` map values, use the fallback the design names and record it there. Verify: `:core-data:jvmTest` passes, including the outbox and each operation's tests, and `:composeApp:jvmTest` passes, since it builds the real session graph.
- [x] 1.2 Add `OutboxDiscards` and make `RejectedChanges` call a `Set<OutboxDiscards>` for discarded `put` and `delete` rows (design, decision 3). Move today's `forget` and `reloadCached` work into a handler the feed package contributes. Verify: `:core-data:jvmTest` passes, including the `RejectedChanges` tests, and `RejectedChanges.kt` imports nothing from `data.feed`.

## 2. Create `:core-data-base` and move the plumbing

- [x] 2.1 Add `core/data-base/build.gradle.kts` (design, decision 6) and include `:core-data-base` in `settings.gradle.kts`. Move Room's KSP lines, `room3 { }` and the `AppDatabaseConstructor` guard from `core/data/build.gradle.kts`, and add `api(projects.coreDataBase)` to `:core-data`. Verify: `:core-data-base:compileKotlinJvm` runs (empty module).
- [x] 2.2 `git mv` the base set into `core/data-base/src/<sourceSet>/kotlin/...` with packages unchanged (design, Context), along with:
  - its platform files: `DatabaseBindings.*`, `Sql.*`, `HttpBindings.*`, `OutcomeOf.*`;
  - `DesktopAppDirs.kt` and the JVM test helper `TestDatabase.jvm.kt` (`TestSession.kt` stays: it needs `auth`);
  - `core/data/schemas` to `core/data-base/schemas`.

  Then make the base's `internal` declarations that `:core-data` uses public (decision 5), and record any further file the compile pulls in, in design's Context. Verify:
  - `:core-data-base:compileKotlinJvm` and `:core-data:compileKotlinJvm` pass;
  - the base has no `import io.github.solcott.activitytracker.data.` of a name still in `:core-data`;
  - `git diff -M --stat` shows the schema JSON as renames with no content change.
- [x] 2.3 Move tests that test only base code (`OutboxProcessor`, `OutboxWriter`, `RejectedChanges`, `SelfRecordSaves`, `Places` and `AthleteSpaces` tests, and any others the compile shows) to `core/data-base/src/commonTest` or `jvmTest`. Leave tests that touch domain code in `:core-data`. Verify: `:core-data-base:jvmTest` and `:core-data:jvmTest` pass, with the two test counts summing to today's `:core-data` count (1,269) plus any tests 1.2 added.

  Note: what moved is the database's own tests (`data.db`: migrations, the outbox's DAO and query plans, recent searches, combine dismissals), which read the schemas by a path relative to the module, and `OutcomeOfTest`. The outbox and own-record tests build on `FakeAthletePds`, which reaches into the domains, so they stay in `:core-data`. 45 + 1,224 = 1,269.
- [x] 2.4 Compile every target: run `compileKotlinJvm compileTestKotlinJvm compileKotlinIosSimulatorArm64 compileKotlinWasmJs` and `:androidApp:assembleDebug`. Verify: all pass.

## 3. Boundary rules

- [x] 3.1 In `ModuleBoundaries.kt`, add `CORE_DATA_BASE` and forbid it wherever `:core-data` is forbidden, plus `:core-data-base` → `:core-data` (design, decision 7). Add `ModuleBoundariesTest` cases for an API module, a design-system module and the base itself. Verify: `./gradlew -p build-logic :convention:test` passes.

## 4. Tooling and docs

- [x] 4.1 Point the generated-schema guard in `.agents/hooks/guard-edits.sh` at `core/data-base/schemas/*`. Add `core/data-base/**` to `.agents/rules/data-and-auth.md`'s paths. Update `AGENTS.md`:
  - the data flow and DI paragraphs, saying where `AppDatabase`, the outbox and `SessionClients` live;
  - the `checkModuleBoundaries` mention in `.agents/rules/build-logic.md`.

  Verify: `scripts/check-agent-sync.sh` passes.
- [x] 4.2 Run `detektBaseline` for `:core-data` and `:core-data-base`. Verify: `:core-data:detekt` and `:core-data-base:detekt` pass with no hand edits to either baseline.

  Note: the repo keeps no detekt baselines (no `detekt-baseline.xml` is tracked), so there is nothing to regenerate; the full `check` runs detekt on both modules.

## 5. Verification

- [x] 5.1 Run `./gradlew format`, then `./gradlew check`, through the gradle-runner agent. Verify: it passes with no reference screenshot updated.
- [x] 5.2 Build the iOS app (`xcodebuild … CODE_SIGN_IDENTITY=- build`). Verify: it succeeds, `checkSwiftExportStubs` passes, and no Swift file changed.
- [x] 5.3 With `scripts/dev.sh` running, install the debug Android app over a build from before this change that has a pending outbox row. Verify:
  - the app opens its database with no migration;
  - the row drains;
  - a refused write can be discarded from the upload queue and its feed overlay goes away.

  Note: on a Pixel 9 Pro XL, a manual run was queued offline under the December 4 build. The new build was installed over it with `adb install -r`. It opened with "Uploading 1 activity" still listed and no Room errors in logcat. With the network back, the row drained and the run appeared in the feed from the AppView. A refused write can't be produced against the local PDS on demand, so the discard path is covered by `OutboxOperationTest`, `FeedPresenterTest` and `UploadsPresenterTest`, which run the real `RejectedChanges` with `FeedDiscards`.
