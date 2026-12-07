# Design

## Context

### What the contracts take from `:core-data`

Across `:app-common-api` and the 24 feature API modules: 64 imports of `data.di.SessionScope` and 52 other distinct names. Where they live:

**Already in a file of their own, and pure:**
- `CardPreviewData`, `CombineCue`, `DataKind`, `SegmentedPolyline` (in `CombinedRoute.kt`);
- `activity.trim.*`: `KeptSpan`, `TrimRules`, `TrimSuggestion`, `TrimTotals`;
- `GrantStatus`, `GrantFeature`;
- `ClubInvite`, `ClubJoinRequest`, `SentClubInvite`, `EventIcs`;
- `ModerationDecision`, `BlurReason`, `WarnReason`;
- `CalendarDate`, `DetailGroup`, `DetailsVisibility`, `ProfileSports` (in `OwnProfile.kt`, beside other value types);
- `BoardMeta`.

**Value types declared inside a repository's file.** They're pure: data classes, enums and sealed interfaces over lexicon types, `Instant` and primitives.
- `UploadQueue.kt`: `UploadItem`, `UploadSource`, `UploadImport`, `ImportSaveStatus`, `UploadQueueView`, `UploadSummary`, plus `ImportProgress`.
- `UploadLog.kt`: `UploadState`.
- `RejectedChanges.kt`: `RejectedChange`, with its nested `Kind`.
- `ActivityExporter.kt`: `ExportFormat`, `ExportedFile`.
- `LeaveJob.kt`: `LeaveStep`.
- `SignOutCheck.kt`: `PendingWork`.
- `SignUpHosts.kt`: `SignUpHost`, `HostCheck`, `PrivateData`, `SignUpMethod`.
- `ClubEventRepository.kt`: `RsvpAnswer`.
- `ClubModerationRepository.kt`: `ReviewAnswer`, `ClubReportsWaiting`.
- `DiveSiteRepository.kt`: `RegularsMeta`.
- `GroupPrefsRepository.kt`: `GroupChoice`.
- `SegmentNames.kt`: `SharedPlace`.
- `ReportRepository.kt`: `ReportTarget`, `ReportReason`.
- `LocalComments.kt`: `SentComment`.

**Not a plain move:**
- `AuthCoordinator.Status`, a sealed interface nested in the `@SingleIn(AppScope::class)` coordinator.
- `ReportRepository.MAX_NOTE_LENGTH` (`ReportTexts`, `ReportScreen`).
- `ClubEventRepository.zoneOf` (`ClubEventTexts`, `ClubEventScreens`), and its default duration, which `ClubEventScreens` names in a comment.
- `feed.isPending`, an extension on `PostView` in `LocalPosts.kt`, reading `PENDING_CID` from the root `PendingCid.kt`.
- `ExportArchive`, which holds an `ArchiveZipper` (export files on disk) and writes through it.
- `toDataError`, which `UiError.of(kind, cause)` calls. It maps `XrpcException`, `OAuthException`, `IOException` and `SerializationException` to a `DataError`, so it needs `:core-atproto`.

### Who reaches `:core-data` through the contracts today

- **Feature presenters:** the convention gives them their sibling API module with `api`, and through it `:app-common-api` → `:core-data`. They also get `:app-common-presenter` (`implementation`).
- **Feature UIs:** they get `:app-common-ui` (`implementation`), which reaches `:core-data` through `api(projects.appCommonApi)`. Feature UI sources import nothing from `:core-data` that isn't already in `:core-model`.
- **`:app-common-ui`:** imports `HeldPhotos`, `photoCid`, `PickedFileSource`, `ExportFiles`, `ArchiveZipper`, `downloadArchive` and `writeTo`, which are real data-layer code.
- **`:app-fixtures`:** imports 41 names, including the export plumbing for samples.
- **Already declaring `:core-data` themselves:** `:app-host`, `:iosShell`, `:app-graph` and the four app shells.

### What the contract modules also get from `:core-data` today

`api(libs.dataresult)` (`DataError` in `UiError`), `api(libs.dataresult.uistate)`, `filekit-core` and Room's runtime. They reach `:core-location`, `:core-activityfile` and `:core-lexicon` through it too.

### Swift

Swift names 16 of the moved types by their full Kotlin names (`data.auth.AuthCoordinator.Status`, `data.export.ExportArchive`, `data.clubs.ClubInvite`, …). Swift export spells a reached module's types by package, as phase 1's iOS build confirmed.

## Goals / Non-Goals

**Goals:**
- No contract module declares or reaches `:core-data` or `:core-atproto`.
- Feature UI modules don't have `:core-data` on their compile classpath.
- The moved types keep their packages and their Swift spellings, except `AuthCoordinator.Status`.
- No behavior change: `check` and the iOS build pass, with no screenshot reference updated.

**Non-Goals:**
- The base data module.
- Splitting `:core-data` by domain.
- Taking `:app-common-ui`, `:app-host` or `:iosShell` off `:core-data`.
- Renaming packages.
- Moving value types that no contract names: `PostShare`, `ProposalChange`, `OwnProfile` and the like stay unless a compile proves a contract needs one.

## Decisions

### 1. The types go to `:core-model`, and each repository-file type gets its own file

Each type moves into `core/model/src/commonMain/kotlin/<its package path>/`, in a file named after it, or after a small family (`UploadQueueViews.kt` for the upload queue's six types, `SignUpHostChecks.kt` for the four sign-up types). Its KDoc and its `@Immutable` move with it. The repository file keeps its class and imports the type from the same package, so nothing else changes.

`SessionScope` moves to `core/model/.../data/di/SessionScope.kt`. It's a sealed marker interface with no imports, and Metro reads it by class, so a module boundary doesn't matter to it.

`:core-model`'s rules already allow this: the types hold no state, storage, network access or injection, and they need only the lexicon, `kotlin.time`, kotlinx-datetime (through `:core-activityfile`'s `api`), the Compose annotations and `:core-location` (`GeoPoint`), all within `:core-model`'s declared dependencies. If a type needs a library `:core-model` lacks, the task stops and reports it rather than adding one silently. As applied, `:core-model` gained three pure additions, all within the boundary rules: `:core-location` (`Gpx.MIME_TYPE` in `ExportFormat`), `dataresult` (`DataError` in `AuthStatus.Failed`) and the serialization plugin (`SentClubInvite`, which the data layer keeps as JSON).

Where a file holds both a contract's type and logic that needs the data layer, only the type moves: `CombineCue` and `DataKind` leave `CombineCues` and `DataKinds` (which need `ActivityMatcher` and `ActivityCombiner`) behind, and `TrimRules.canTrim(draft)` becomes an extension beside `TrimDrafts`. Pure helpers a moved file uses move with it (`LapSpeed`, `TrimSeries`, `TrimCut`, `TrimDistance`), and those `:core-data` calls (`TrimCut`, `TrimSeries`, `grantStatusOf`) go from `internal` to public.

Alternative considered: a separate `:core-contract-types` module. That's one more module for no rule `:core-model` doesn't already state. It's rejected.

### 2. `AuthCoordinator.Status` becomes `AuthStatus` (package `data.auth`)

A nested type can't leave its outer class. `AuthCoordinator.status` becomes a `StateFlow<AuthStatus>`, and every Kotlin reference (`AuthCoordinator.Status.X`) becomes `AuthStatus.X`. Swift's one reference follows. The same goes for any Swift alias in `Kotlin/KotlinTypes.swift`, so the iOS build proves it.

Alternative considered: a nested type alias. Kotlin's nested type aliases are still experimental in 2.5, and Swift export wouldn't carry one, so it's rejected.

### 3. Constants and helpers the contracts read get model homes; repositories delegate

- **`ReportLimits`** (`data.moderation`) holds `const val MAX_NOTE_LENGTH = 1900`. `ReportRepository` reads it, and the contracts read `ReportLimits.MAX_NOTE_LENGTH`.
- **`ClubEventTimes`** (`data.clubs`) holds `zoneOf(id)`, and `ClubEventRepository` and its callers call it. The default event length stays in the repository: only the data layer reads it, and the club contract has its own `DEFAULT_DURATION_MINUTES`.
- **`PostView.isPending`** moves to `:core-model` (`data.feed`, `PostPending.kt`), and so do `PENDING_CID` and `isPendingCid` (root `data` package). `:core-data` keeps using them from there.

### 4. `ExportArchive` writes through an interface

`:core-model` gets `fun interface ArchiveSource { suspend fun zip(id: String, at: LocalDateTime, write: suspend (ByteArray) -> Unit) }` (`data.export`). `ExportArchive` moves there unchanged except that its private zipper is typed `ArchiveSource`. `:core-data`'s `ArchiveZipper` implements `ArchiveSource`, and every `ExportArchive(…, zipper)` call compiles as it is. Equality, `MIME_TYPE` and `nameOf` move with it.

### 5. `UiError.of(kind, Throwable)` becomes a companion extension in `:app-common-presenter`

`UiError`'s companion stays, with the extension in `:app-common-presenter`'s `Errors.kt`: `fun UiError.Companion.of(kind: UiError.Kind, cause: Throwable): UiError = UiError(kind, cause.toDataError())`. The extension sits in package `app`, the same as `UiError`, so callers in that package need no import. Callers in feature packages (settings, record, moderation, names) add `import io.github.solcott.activitytracker.app.of`.

`ErrorTextsTest` in `:app-common-api` builds its `UiError` with a `DataError` directly instead.

Alternative considered: moving `toDataError` into `:core-atproto` and letting contracts depend on it. That would leave the network client on every contract's classpath, which is what this change removes. It's rejected.

### 6. Dependencies

- **`:app-common-api`:**
  - `api(projects.coreData)` becomes `api(projects.coreModel)`;
  - add `api(libs.dataresult)` for `UiError.reason`, plus whatever else the compile shows it used through `:core-data` (`dataresult-uistate` comes from the API convention).
- **Presenter convention** (`FeaturePresenterConventionPlugin`): `implementation(project(":core-data"))`.
- **`:app-common-presenter`:** `api(projects.coreData)`, since its helpers take repositories in public signatures.
- **`:app-common-ui`:** `implementation(projects.coreData)`. `HeldPhotoFetcher` names `HeldPhotos` publicly, but only the app shells use it, and they declare `:core-data` themselves, so feature UIs still don't see it.
- **`:app-fixtures`:** nothing. Its only data-layer use was the sample `ExportArchive`'s zipper, which is now a no-op `ArchiveSource`, so the fixtures keep to contracts and lexicon.
- **Unchanged:** `:app-host`, `:iosShell`, `:app-graph` and the shells already declare it.

### 7. The boundary rule

In `boundaryViolation`, an `Api`-kind module depending on `:core-data` or `:core-atproto` fails with "API modules never depend on the data layer or the atproto client". The case goes before the generic API rule. `ModuleBoundariesTest` flips `assertNull(boundaryViolation(":app-common-api", ":core-data"))` to `assertNotNull`, and adds a feature API case and a `:core-atproto` case.

### 8. Order of work

Compile-driven:
1. Move the types and helpers, so `:core-data` and `:core-model` compile.
2. Switch `:app-common-api` to `:core-model`.
3. Compile every contract module and fix what fails. Each failure is a name this inventory missed, or a library the contracts reached through `:core-data`.
4. Then the presenters, UIs, fixtures and shells.

## Risks / Trade-offs

- **The inventory may miss names.** It counted imports, but a contract can also name a `:core-data` type in its own package with no import (a same-package helper), or through a wildcard. The compile in step 8 catches every one, and the tasks treat each as part of this change, provided the type is pure. A non-pure one stops the work for a decision.
- **Swift.** Moved types keep their spellings, but the rename to `AuthStatus` changes one Swift name. Types Swift reached through `:core-data` now come through `:core-model`, which phase 1 showed works. The iOS build and `checkSwiftExportStubs` are part of verification.
- **The fixtures and `:app-common-ui` keep `:core-data`.** It's honest: they use data-layer code (held photos, archive zipping). Feature UIs no longer see it, since `:app-common-ui` takes it with `implementation`, unless a public `:app-common-ui` signature names a data-layer type. Then it's `api`, and feature UIs see it again. If so, the task reports which signature, rather than accepting it silently.
- **Diff size.** About 20 files split, and the `AuthStatus` rename touches presenters, contracts, fixtures and one Swift file. It's mechanical, but wide, so it's split into commits by step.
