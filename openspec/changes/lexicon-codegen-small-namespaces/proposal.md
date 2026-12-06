# Proposal

## Why

`app.activitytracker.graph` is generated now, but most of our own namespaces are still mirrored by hand, which leaves the drift check as the only guard against a Kotlin type that has fallen behind its lexicon. Four namespaces are small and self-contained: `gear` (7 lexicon files), `importer` (8), `moderation` (3) and `place` (1). Moving them next takes about 19 files off the hand-written mirror and tests the generator on what graph didn't have:
- refs into hand-written defs whose class doesn't follow the naming convention (`ActivityMedia.Image`, `ClubArea`)
- records with a field named `type`
- a large constants object with helpers (`GearType`)
- `Long` overrides
- a query with no params
- many classes whose names the convention doesn't give

## What Changes

- **Generated:** `app.activitytracker.gear`, `.importer`, `.moderation` and `.place` join the overrides' `generated` list, and `generateLexiconModels` writes their types into `lexicon.app`. The hand-written schema types go:
  - gear: `GearItemRecord`, `GearMount`, `GearAutoAssignRecord`, `GearSensorLink`, `GearProfileLink`, `GearCollectionRecord`, `GearSportDefault`, the `gear.defs` views and totals, and `GetGear`, `GetActorGear` and `GetGearActivities`
  - importer: `SegmentCandidate` and the other `importer.defs` types, and the seven importer methods
  - moderation: the moderation label, `GetSubject` and `GetModerationRole`
  - place: `PlaceView` and `SearchPlaces`
  - The hand-written logic beside them stays: `GearMounts`, `SensorKeys`, `SensorGear`, `GearMainTotal`, and the dive-site queries, which aren't in these namespaces.
- **Names kept:** every class keeps its current name. Overrides give the ones the convention doesn't (`kotlin`: `GearItemRecord`, `GetModerationRole`, `SegmentCandidate`, `DiveSitePosition`, `SubjectHandoff`…), and the drift check holds each one to its def.
- **Refs out:** `kotlin` overrides on the hand-written targets (`feed.activity#image` as `ActivityMedia.Image`, `club.defs#area` as `ClubArea`), so generated fields hold the existing types.
- **`Nsid` aliases:** the `GEAR_*`, `IMPORTER_*`, `MODERATION_*` and `PLACE_*` constants alias the generated `TYPE` and `NSID` instead of spelling the names again.
- **Helpers:** helpers and limits the hand-written types held become extensions in a hand-written file beside them:
  - `GearType`'s kinds and `known`/`kinds`/`mainTotal`
  - `GearTotals.ZERO`
  - `GearAutoAssignRecord.RKEY`
  - the query objects' `MAX_LIMIT`, `MIN_QUERY_LENGTH` and `UNAVAILABLE`
- **`MAX_*` renames:** the lexicon's limits take the generated names (`GearItemRecord.MAX_NAME` becomes `MAX_NAME_GRAPHEMES`), and their few callers follow.
- **NameGeneratedLexiconArguments:** the detekt rule learns the generated types from a list the generator writes, instead of the hand-kept `types` list in `detekt.yml`, which would grow by about 50 names here. Calls to the new types name every argument after the first.
- No serialized form changes, and nothing changes for Swift export.

## Capabilities

### New Capabilities

### Modified Capabilities
- `dev/lexicon-mirror`: the named-argument check covers every generated type, including those generated into a package shared with hand-written types, from the generator's own list.

## Impact

- **`core/lexicon`:**
  - `lexicon-overrides.json`
  - `app/Gear.kt`, `app/Queries.kt` and `app/Clubs.kt` lose their schema types
  - a new hand-written file of helpers
  - the `Nsid` aliases
  - tests: the round trips stay, and NSID agreement is added for the four namespaces
- **`tools/lexicon`:** the generator writes the generated-type list. It may need fixes for the cases above, each covered by a fixture test.
- **`detekt-rules` and `config/detekt/detekt.yml`:** the rule reads the generated list, and the hand list goes.
- **Callers:** `core/data` (gear repositories, auto-assign, places), the gear and club features' presenters, `server/appview` (gear views, importer routes, moderation, place search) and `server/segment-importer` follow the `MAX_*` renames and helper imports, and name their arguments.
- **iOS:** the gear screens read these types through the `-api` modules, so the Swift export stub check must stay clean.
