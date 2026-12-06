# Tasks

## 1. Generated detekt types

- [x] 1.1 Have the generator write `config/detekt/generated-lexicon.yml`, setting `NameGeneratedLexiconArguments.types` to every top-level generated type by qualified name, sorted. Add a generator test over the fixture lexicons.
- [x] 1.2 Wire it in:
  - `generateLexiconModels` writes it under `build/`, and `generateLexiconDetektTypes` copies it to `config/detekt`
  - `checkGeneratedLexiconTypes` (in `check`) fails, naming the file, when the committed copy differs
  - `QualityConventionPlugin` passes it to detekt after `detekt.yml`
- [x] 1.3 Remove the hand `types` and `packages` lists from `detekt.yml`. Drop `packages` from the rule if nothing uses it, and update its tests. `detekt` still flags graph and atgrp positional calls.

## 2. Generator gaps

- [x] 2.1 Add fixture tests for each case, then fix whatever the generator gets wrong:
  - a record with a lexicon field `type`, whose `$type` is held by a `property` override (`recordType`)
  - a nested def given a top-level `kotlin` name
  - a query with no params
  - a ref to a hand-written def whose `kotlin` override is nested (`ActivityMedia.Image`)
- [x] 2.2 Regenerate `org.atgrp`, `community.lexicon` and graph, and confirm the golden files and their output change only where a fix intends.

## 3. Generate the four namespaces

- [x] 3.1 Add `app.activitytracker.gear`, `.importer`, `.moderation` and `.place` to `generated` in `lexicon-overrides.json`. Add `kotlin` overrides that keep every current class name (`GearItemRecord`, `GearMount`, `GearAutoAssignRecord`, `GearCollectionRecord`, `GearSportDefault`, `GearSensorLink`, `GearProfileLink`, `SegmentCandidate`, `SegmentCandidateCheck`, `SubjectHandoff`, `DiveSitePosition`, `GetModerationRole`, …), a `constants` override for `GearType`, and `kotlin` overrides on the hand-written targets `feed.activity#image` (`ActivityMedia.Image`) and `club.defs#area` (`ClubArea`).
- [x] 3.2 Delete the schema types:
  - from `app/Gear.kt`, keeping `GearMainTotal`
  - the gear, importer and moderation methods and types from `app/Queries.kt`, keeping the dive-site queries
  - `PlaceView` and `SearchPlaces` from `app/Clubs.kt`
- [x] 3.3 Add `app/GearHelpers.kt` (or keep the helpers in `Gear.kt` as extensions) with:
  - `GearType`'s kinds table and `known`, `kinds`, `knownKind` and `mainTotal`
  - `GearTotals.ZERO` and `GearAutoAssignRecord.RKEY`
  - the query objects' constants (`GetSegmentLines.MAX_LIMIT`, and `SearchPlaces.MIN_QUERY_LENGTH`, `MAX_QUERY_LENGTH`, `MAX_LIMIT` and `UNAVAILABLE`)
  - a header comment
- [x] 3.4 Move KDoc from the deleted types that says more than the lexicon descriptions into those descriptions. Run `lintLexicons`.
- [x] 3.5 Point `Nsid`'s `GEAR_*`, `IMPORTER_*`, `MODERATION_*` and `PLACE_*` constants at the generated `TYPE` and `NSID`.
- [x] 3.6 Remove overrides the drift check reports as stale until `:core-lexicon:jvmTest` passes.

## 4. Dependents

- [x] 4.1 Update callers of the renamed `MAX_*` limits (`GearItemRecord`, `GearCollectionRecord` and `GearAutoAssignRecord`) and add the helper-extension imports across:
  - `core/data`
  - the gear and club features
  - `server/appview`
  - `server/segment-importer`
- [x] 4.2 Name the arguments of every positional call to the new types that detekt reports.
- [x] 4.3 Extend the NSID agreement test (`GraphNsidTest`, renamed for what it covers if it grows) to every record and method of the four namespaces.

## 5. Docs and verification

- [x] 5.1 Update the docs:
  - `.agents/rules/lexicons.md`: the generated list, refs to hand-written defs by `kotlin` override, and the generated detekt types file
  - the `lexicon-change` skill
  - the generated list in `AGENTS.md`
- [x] 5.2 Run `./gradlew check` and the iOS `xcodebuild` build (the stub check), and fix what fails.
