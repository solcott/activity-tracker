# Design

## Context

The generator (`:tools-lexicon`) already writes `org.atgrp`, `community.lexicon` and `app.activitytracker.graph`. Graph established the shape for one of our own namespaces:
- it is generated into the shared `lexicon.app` package
- records carry `TYPE` and methods carry `NSID`, which `Nsid` aliases
- helpers become extensions in a hand-written file
- refs into hand-written namespaces name their existing classes

What the survey of the four namespaces found:

- **Names.** Most current class names aren't what the convention gives:
  - records: `GearItemRecord` (convention `ItemRecord`), `GearAutoAssignRecord`, `GearCollectionRecord`
  - gear objects: `GearMount`, `GearSportDefault`, `GearSensorLink`, `GearProfileLink`
  - importer objects: `SegmentCandidate`, `SegmentCandidateCheck`, `SubjectHandoff`, `DiveSitePosition`
  - methods: `GetModerationRole` (convention `GetRole`)
  - `place.searchPlaces#placeView` lives at the top level as `PlaceView`
  - `gear.defs`' views (`GearView`, `GearTotals`, `ActorGearItem`…) and `SensorKey` already match.
- **Refs out of these namespaces into hand-written ones.** These are `feed.defs#activityView` (`ActivityView`), `feed.defs#commentView` (`CommentView`), `feed.defs#trailAttributes` (`TrailAttributes`), `feed.activity#image` (`ActivityMedia.Image`, not `Image`) and `club.defs#area` (`ClubArea`, not `Area`). The generator names a ref's class by the target's `kotlin` override, else by convention, so the last two would name classes that don't exist.
- **Refs into these namespaces.** `feed`, `club`, `actor` and the athlete space refer to gear and moderation defs. Their hand-written types already use the current class names, so keeping every name keeps them compiling.
- **`GearItemRecord`.** It has a lexicon field `type` and holds `$type` as `recordType`.
- **`GearType`.** It is a known-values object with a kinds table and helpers (`known`, `kinds`, `knownKind`, `mainTotal`).
- **Hand-written logic in the same files.** `GearMainTotal` (an enum), `GearMounts`, `MountGraph`, `SensorKeys` and `SensorGear` aren't schema types.
- **Companion helpers and constants:**
  - `GearTotals.ZERO` and `GearAutoAssignRecord.RKEY`
  - `MAX_*` constants with hand-picked names (`MAX_NAME`, `MAX_BRAND`)
  - constants on query objects: `GetSegmentLines.MAX_LIMIT`, and `SearchPlaces.MIN_QUERY_LENGTH`, `MAX_QUERY_LENGTH`, `MAX_LIMIT` and `UNAVAILABLE`
- **No params.** `GetModerationRole` has no params (`NoParamsSerializer`).
- **`Long` overrides.** `gear.item`, `gear.defs#gearTotals`, `gear.defs#gearStarting` and `importer.defs#agreement` have them already.
- **The detekt rule.** `NameGeneratedLexiconArguments` covers graph through a hand-kept `types` list in `config/detekt/detekt.yml`. These namespaces would add about 50 names to it, and every later namespace more.

## Goals / Non-Goals

**Goals:**
- Generate the four namespaces with no change to any serialized form, class name or package.
- Keep every reference from hand-written code compiling, with an import added where a helper becomes an extension.
- Make the named-argument check follow the generated namespaces without a hand-kept list.

**Non-Goals:**
- Generating `actor`, `club`, `feed` or `space`. Those are later changes.
- Moving the dive-site queries (`feed.*DiveSite*`), which only sit beside the importer types in `Queries.kt`.
- Changing what any limit's value is. Only the names of the lexicon-derived `MAX_*` constants change.

## Decisions

1. **Keep names with `kotlin` overrides, and name ref targets the same way.**
   - **Generated defs:** each generated def whose current name differs from the convention gets `kotlin` in `lexicon-overrides.json` (`"app.activitytracker.gear.item": {"kotlin": "GearItemRecord"}`, `"…importer.defs#candidate": {"kotlin": "SegmentCandidate"}`, `"…moderation.getRole": {"kotlin": "GetModerationRole"}`). `place.searchPlaces#placeView` needs none: a nested def is already generated at the top level as `PlaceView`..
   - **Hand-written ref targets:** `feed.activity#image` and `club.defs#area` get a `kotlin` override too (`ActivityMedia.Image`, `ClubArea`). The drift check already honours `kotlin` for any def, so it ties the hand-written class to its def, and the generator's `refType` picks it up with no generator change.
   - *Alternative:* teach the generator to find hand-written classes by scanning the classpath. Rejected: the generator runs before `core/lexicon` compiles, and the override is one line that the drift check keeps honest.
2. **`$type` beside a `type` field.** Generate it with a `property` override named `recordType`, as hand-written. If the generator can't name the `$type` property, add that as a generator option, with a fixture test.
3. **Helpers become extensions in the hand-written files beside the types** (`app/Gear.kt`, `app/SensorKeys.kt`, `app/Queries.kt`, `app/Clubs.kt`), as `app/Graph.kt` does for graph:
   - `GearType`'s kinds table and its helpers become extensions on the generated constants object (`fun GearType.known(type: String)`), so `GearType.known(x)` keeps reading the same.
   - `GearTotals.ZERO` and `GearAutoAssignRecord.RKEY` become companion extensions.
   - The query objects' constants become extensions on the generated objects (`val SearchPlaces.MAX_LIMIT`).
   - `GearMainTotal`, `GearMounts`, `SensorKeys` and the rest stay where they are.
   - *Alternative:* a generator option to emit extra companion constants. Rejected: it moves app policy into the overrides file.
4. **Lexicon limits take the generated names.** The spec already allows it (`MAX_<FIELD>_GRAPHEMES`, `MAX_<FIELD>_LENGTH`, `MAX_<FIELD>`), so `GearItemRecord.MAX_NAME` becomes `MAX_NAME_GRAPHEMES`, and callers follow. About 7 files use them.
   - `MAX_BRAND` covers both `brand` and `model`, so it becomes the two generated constants.
5. **`Nsid` aliases** for every record and method in the four namespaces (`GEAR_ITEM = GearItemRecord.TYPE`, `IMPORTER_GET_HANDOFFS = GetHandoffs.NSID`), with an agreement test like `GraphNsidTest` covering them all.
6. **The detekt rule's types come from the generator.**
   - The generator also writes `config/detekt/generated-lexicon.yml`, a detekt config fragment that sets `NameGeneratedLexiconArguments.types` to every top-level type it generated, by qualified name. That covers `org.atgrp` and `community.lexicon` too, so `packages` can go.
   - `QualityConventionPlugin` passes it to detekt after `detekt.yml` (detekt merges configs).
   - The file is committed. `generateLexiconModels` writes it under `build/`, and `generateLexiconDetektTypes` copies it into `config/detekt`. A `checkGeneratedLexiconTypes` task in `check` fails when it differs, as `checkIosResources` does for iOS resources.
   - The hand `types` list for graph goes.
   - *Alternatives:* (a) the rule reads a file under `build/`, which every module's detekt would need as an input along with a cross-project dependency on `generateLexiconModels`; (b) a staleness check over the hand list, which keeps the chore and only reports it. Both were rejected: the committed file is reviewable, needs no task wiring between projects, and follows a pattern the repo already has.
7. **Named arguments at call sites.** Once the rule covers the new types, fix every positional call it reports, as the merge did for graph.

## Risks / Trade-offs

- **Generator gaps.** Gaps could surface: the `$type` property beside a `type` field, a nested def promoted to the top level (`PlaceView`), a no-params query, and a ref target with a nested `kotlin` name (`ActivityMedia.Image`). Each gets a fixture test when fixed. Graph fixed similar gaps the same way.
- **Doc comments.** Hand-written KDoc that the lexicon's descriptions don't carry is lost. Mitigation: move what matters into the lexicon `description` fields in the same change, since the generator writes them as KDoc.
- **Compose stability.** The generator already writes `@Immutable` where the hand types had it, and `composeStabilityCheck` covers the `-api` modules that read gear types.
- **Swift export.** Generated signatures pass `checkSwiftExportSources` by construction, and the iOS build's stub check confirms nothing in the gear screens became a stub.
- **Generated detekt config.** It's one more generated file to keep in step. The check in `check` makes forgetting loud rather than silent.
