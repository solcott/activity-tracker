# Tasks

## 1. Move the contracts' types into `:core-model`

- [x] 1.1 Move `SessionScope` (`data/di/SessionScope.kt`) and the contract-named types that already have a file of their own to `core/model/src/commonMain` with `git mv`, packages unchanged:
  - `CardPreviewData`, `CombineCue`, `DataKind`, `CombinedRoute.kt`'s `SegmentedPolyline` (split it out if the file holds more);
  - `activity/trim`'s `KeptSpan`, `TrimRules`, `TrimSuggestion` and `TrimPreview.kt`'s `TrimTotals`;
  - `GrantStatus.kt`;
  - `ClubInvite.kt`, `EventIcs.kt`;
  - `ModerationDecision.kt`;
  - `CalendarDate.kt`, `DetailGroup.kt`;
  - `OwnProfile.kt`'s `ProfileSports`;
  - `BoardMeta.kt`.

  Split out only the named type wherever its file also holds code that needs the data layer. Verify: `:core-model:compileKotlinJvm` and `:core-data:compileKotlinJvm` pass.
- [x] 1.2 Split the value types out of repository files into files of their own under `:core-model`, same package, declarations and KDoc unchanged (design, decision 1):
  - `UploadQueue.kt`'s upload types;
  - `UploadState`;
  - `RejectedChange`;
  - `ExportFormat`, `ExportedFile`;
  - `LeaveStep`;
  - `PendingWork`;
  - the four sign-up types;
  - `RsvpAnswer`;
  - `ReviewAnswer`, `ClubReportsWaiting`;
  - `RegularsMeta`;
  - `GroupChoice`;
  - `SharedPlace`;
  - `ReportTarget`, `ReportReason`;
  - `SentComment`.

  Verify: both modules compile, and `:core-data:jvmTest` passes.
- [x] 1.3 Add `ReportLimits.MAX_NOTE_LENGTH` and `ClubEventTimes` (`zoneOf`; the default length stays in the repository, design decision 3) to `:core-model`, and point `ReportRepository`, `ClubEventRepository` and their callers at them. Move `PostView.isPending`, `PENDING_CID` and `isPendingCid` to `:core-model`. Verify: `:core-data:jvmTest` passes.
- [x] 1.4 Add `ArchiveSource` and move `ExportArchive` to `:core-model`, its zipper typed `ArchiveSource`. `ArchiveZipper` implements it. Verify: `:core-data:jvmTest` passes, including the export tests.
- [x] 1.5 Rename `AuthCoordinator.Status` to the top-level `AuthStatus` (`data.auth`, in `:core-model`), and update every Kotlin reference and the Swift one, plus any alias in `iosApp/iosApp/Kotlin/KotlinTypes.swift`. Verify: `grep -rn "AuthCoordinator.Status" --include=*.kt --include=*.swift .` finds nothing outside `build/`, and `:core-data:jvmTest` passes.

## 2. Contracts off `:core-data`

- [x] 2.1 Move `UiError.of(kind, Throwable)` to a `UiError.Companion` extension in `:app-common-presenter`'s `Errors.kt`, and import it where callers outside package `app` need it. `ErrorTextsTest` builds its `UiError` from a `DataError`. Verify: `:app-common-api:jvmTest` and `:app-common-presenter:compileKotlinJvm` pass.
- [x] 2.2 In `app/common/api/build.gradle.kts`, replace `api(projects.coreData)` with `api(projects.coreModel)`, and add `api(libs.dataresult)` and any other library the compile shows it used through `:core-data`. Then compile every contract module (`:app-common-api` and every `:feature-*-api`, the JVM and iOS simulator targets). For each name that fails to resolve:
  - if the type is pure, move it to `:core-model` as in 1.1 and 1.2, and record it in this task's note;
  - if it isn't pure, stop and report.

  Verify: every contract module compiles on JVM and iOS simulator, and `:app-common-api:jvmTest` passes.

## 3. Modules that use the data layer depend on it

- [x] 3.1 Add `implementation(project(":core-data"))` to `FeaturePresenterConventionPlugin`, `api(projects.coreData)` to `:app-common-presenter`, and `implementation(projects.coreData)` to `:app-common-ui`, using `api` only where a public signature names a data-layer type. Report any such signature in `:app-common-ui` (`HeldPhotoFetcher`'s, which only the shells use). `:app-fixtures` gets none: its sample archive takes a no-op `ArchiveSource`. Verify: `assemble` for the JVM, Android and wasm targets passes, as does `:iosExport`'s compile.
- [x] 3.2 Confirm feature UIs no longer see the data layer: `:feature-feed-ui`'s `jvmCompileClasspath` has no `core-data` (`dependencies --configuration jvmCompileClasspath`). Verify: that output names no `:core-data`.

## 4. The boundary rule

- [x] 4.1 In `ModuleBoundaries.kt`, fail an `Api`-kind module depending on `:core-data` or `:core-atproto` (design, decision 7). Update `ModuleBoundariesTest`: `:app-common-api` → `:core-data` now fails, and add a feature API case and a `:core-atproto` case. Verify: `./gradlew -p build-logic :convention:test` passes.
- [x] 4.2 Temporarily add `api(projects.coreData)` to `:feature-login-api`: `checkModuleBoundaries` fails, naming both modules. Revert it.

## 5. Docs

- [x] 5.1 Update the docs:
  - **`AGENTS.md`:** the architecture paragraph's `:app-common-api` and `:core-model` lines, and "Screens span three modules".
  - **`.agents/rules/build-logic.md`:** the `checkModuleBoundaries` rule list.
  - **`.agents/rules/compose-screens.md`:**
    - its mentions of `:core-data` types in states;
    - the "A `:core-data` model's plain `List` fields" and "sealed state of the contract or of `:core-data`" notes, where they now mean `:core-model`;
    - `UiError.of` and `toDataError`, now in `:app-common-presenter`.

  Verify: `scripts/check-agent-sync.sh` passes.

## 6. Verification

- [x] 6.1 Run `./gradlew format`, then `./gradlew check`, through the gradle-runner agent. Verify: it passes with no reference screenshot updated.
- [x] 6.2 Build the iOS app (`xcodebuild … CODE_SIGN_IDENTITY=- build`). Verify: it succeeds and `checkSwiftExportStubs` passes.

  Note: no contract signature names a `:core-data` type any more, so Swift export no longer generates an `ActivityTrackerCoreData` module. `KotlinTypes.swift` imports `ActivityTrackerCoreModel` in its place.
