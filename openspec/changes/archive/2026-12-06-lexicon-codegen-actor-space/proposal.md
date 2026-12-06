# Proposal

## Why

`graph`, `gear`, `importer`, `moderation` and `place` are generated now, so the drift check is no longer the only guard for those namespaces. Four of our namespaces are still mirrored by hand. `actor` (12 lexicon files) and `space` (5) are the next smallest. They also come first in dependency order: `club` and `feed` refer to `actor`'s views (`ProfileViewBasic` is everywhere), so generating `actor` first lets those later changes refer to generated types.

They also test the generator on things the earlier namespaces didn't have:
- **Space declarations.** The `space` lexicons declare space types (`"type": "space"`, with a `key` and a `collections` list). The generator has no output for them today, and the collection list `AthleteSpaceDeclaration` copies is kept by hand, with its own test.
- **A string def with known values that holds privacy logic.** `actor.defs#visibility`'s constants object `Visibility` carries `rank`, `isNoWiderThan`, `narrower` and `narrowestBy`.
- **Members on schema types.** Examples are `DetailVisibilities.get`/`of` and `ActivityDefaultsRecord.resolved()`.
- **Many hand-picked limits.** Examples are `MAX_WEIGHT_GRAMS`, `MAX_FTP`, `MIN_HEART_RATE` and `MAX_ZONES`.

## What Changes

- **Generated:** `app.activitytracker.actor` and `app.activitytracker.space` join the overrides' `generated` list. The hand-written schema types go:
  - actor: `ProfileRecord`, `PrivateDetailsRecord`, `ActivityDefaultsRecord`, `DetailVisibilities`, `PrivacyZonesRecord`, `PrivacyZone`, `RouteTrimRecord`, `SegmentPrefsRecord`, `GroupPrefsRecord`, `ClubPrefsRecord`, `LeaderboardBracketsRecord`, `Location`, `ProfileDetails`, `TrainingDetails`, `SportTraining`, `TrainingSetAt`, `ThresholdEntry`, `ProfileViewBasic`, `LatestActivity`, `ProfileView`, `ProfileViewerState`, `GetProfile`, `SearchActors` and the `Visibility` constants
  - space: `NotifySpace`
- **Space types generated:** for each `space` def, the generator writes an object holding its `NSID`, its key and its declared `collections`. `Nsid.SPACE_*` aliases those objects, and `AthleteSpaceDeclaration`'s hand-kept list (and the test that checks it against the JSON) gives way to the generated list.
- **Names kept:** every class keeps its current name. `kotlin` overrides give the ones the convention doesn't, such as `DetailVisibilities`, `PrivacyZone`, `ProfileDetails`, `TrainingDetails` and `ProfileViewerState`, and the drift check holds each one to its def.
- **Helpers:** they become extensions in the hand-written files beside the types, and read the same at call sites:
  - `Visibility`'s ordering helpers, which stay hand-written privacy logic
  - `DetailVisibilities.get`/`of`, `ActivityDefaultsRecord.resolved()`
  - the `RKEY`s and the limits the lexicon doesn't state
  - `FollowPolicy`, `GroupMode`, `Threshold` and `ThresholdSource`, unless an override generates them
- **Limit renames:** limits the lexicon states take the generated names (`MAX_<FIELD>`, `MAX_<FIELD>_LENGTH`, `MAX_<FIELD>_GRAPHEMES`), and their callers follow.
- **Named arguments:** calls to the new types name every argument after the first. Each positional argument is mapped by the old hand-written parameter order, so a call whose order changed keeps its meaning.
- **Unchanged:** no serialized form changes, and the Swift export stub check stays clean.

## Capabilities

### New Capabilities

### Modified Capabilities
- `dev/lexicon-mirror`: space-type declarations in a generated namespace are generated too, so their NSIDs and collection lists come from the lexicon.

## Impact

- **`core/lexicon`:**
  - `lexicon-overrides.json`
  - `app/Records.kt`, `app/Views.kt` and `app/Queries.kt` lose the actor and space schema types
  - helper extensions beside them
  - `Nsid` aliases
  - `AthleteSpaceDeclaration` and `AppCollections`
  - tests: the round trips stay, NSID agreement is added, and `AthleteSpaceDeclarationTest` goes
- **`tools/lexicon`:** a new output for `space` defs, with fixture tests. Other gaps that surface get fixes with tests.
- **Callers:**
  - `core/data`: profiles, privacy zones, activity defaults, prefs, grants (`GrantStatus`, `SessionClients`)
  - the profile, settings, record and club features
  - `server/appview`: profile views, the space syncer and access, prefs indexing
  - all of them follow the limit renames and helper imports, and name their arguments
- **iOS:** the profile and settings screens read these types through the `-api` modules. Swift uses only the types themselves (`ProfileViewBasic.self`, `Visibility.self`), so the stub check must stay clean.
