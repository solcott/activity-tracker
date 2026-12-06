# Design

## Context

The generator (`:tools-lexicon`) writes `org.atgrp`, `community.lexicon` and our `graph`, `gear`, `importer`, `moderation` and `place` into the shared `lexicon.app` package:
- records carry `TYPE` and methods carry `NSID`, which `Nsid` aliases
- helpers are extensions in hand-written files beside the types
- names the convention doesn't give come from `kotlin` overrides, which also name hand-written ref targets
- the generator writes the detekt list that `NameGeneratedLexiconArguments` checks

The last change found that positional calls must be mapped to names by the old parameter order: `SegmentCandidate`'s generated order swapped two fields.

What the survey of `actor` and `space` found:

- **Space defs.** `space.athlete`, `space.club`, `space.clubDiscussion` and `space.clubEvents` have `"type": "space"`, a `key` (`any` or `literal:self`) and a `collections` list. The parser reads them as `LexType.Other`, and the generator writes nothing for them. `Nsid.SPACE_*` spells their ids by hand. `AthleteSpaceDeclaration.collections` copies the athlete space's 32 collections by hand, and `AthleteSpaceDeclarationTest` checks the copy against the JSON. `AppCollections`, `GrantStatus` and `SessionClients` read it. `space.notifySpace` is an ordinary procedure (`NotifySpace`).
- **Names.** Records follow the convention (`ProfileRecord`, `PrivacyZonesRecord`, `SegmentPrefsRecord`…). The objects mostly don't:

  | Def | Current class | Convention |
  |---|---|---|
  | `activityDefaults#details` | `DetailVisibilities` | `Details` |
  | `privacyZones#zone` | `PrivacyZone` | `Zone` |
  | `defs#details` | `ProfileDetails` | `Details` |
  | `defs#training` | `TrainingDetails` | `Training` |
  | `defs#viewerState` | `ProfileViewerState` | `ViewerState` |

  `Location`, `SportTraining`, `TrainingSetAt`, `ThresholdEntry`, `ProfileViewBasic`, `LatestActivity`, `ProfileView`, `GetProfile` and `SearchActors` already match. `defs#details` and `activityDefaults#details` would both be `Details`, so their overrides are required anyway.
- **`Visibility`.** It is the constants object for the string def `defs#visibility` (`public`, `followers`, `mutuals`, `self`, in that order). It also carries `all` and the ordering helpers `rank`, `isNoWiderThan`, `narrower` and `narrowestBy`. Those helpers are privacy logic, which AGENTS.md keeps hand-written.
- **Members and companions.** Behaviour on schema types:
  - `DetailVisibilities` has `operator fun get(category)` and `of(map)`
  - `ActivityDefaultsRecord` has `resolved()`, returning the hand-written `DefaultVisibilities`
  - most `self` records have `RKEY`
  - many limits: `PrivacyZonesRecord`'s `MAX_ZONES`, `MIN_RADIUS_METERS`, `MAX_METERS` and `STEP_METERS`; `PrivacyZone.MAX_LABEL_LENGTH`; `ProfileDetails`' `MAX_WEIGHT_GRAMS` and `MAX_HEIGHT_MM`; `TrainingDetails`' `MAX_FTP`, `MIN_HEART_RATE`, `MAX_HEART_RATE`, `MAX_MODEL_LENGTH`, `MAX_AUTO_UPDATE`, `MAX_SPORTS`, `MAX_HISTORY` and the threshold-speed range; `ThresholdEntry.MAX_VALUE`; `ClubPrefsRecord.MAX_HIDDEN_CLUBS`
- **Constants objects beside them.** `FollowPolicy`, `GroupMode` (with `isOn`), `Threshold` and `ThresholdSource` sit in the same files. Whether each one is a lexicon field's `knownValues` decides whether it gets a `constants` override or stays hand-written.
- **Existing overrides.** `defs#details`, `#latestActivity`, `#profileView`, `#sportTraining`, `#thresholdEntry`, `#training` and `space.notifySpace` already have field overrides (`Long`s and others), which carry over.
- **Swift.** The iOS app names only `ProfileViewBasic.self`, `Visibility.self` and `PrivacyZone.self`, so turning members into extensions changes no Swift call.

## Goals / Non-Goals

**Goals:**
- Generate `actor` and `space` with no change to any serialized form, class name or package.
- Generate space-type declarations, so `Nsid.SPACE_*` and every space type's collection list come from the lexicon.
- Keep every hand-written call compiling, with an import added where a helper becomes an extension. Keep every call's meaning by mapping positional arguments by the old order.

**Non-Goals:**
- Generating `club` or `feed`. Those are later changes.
- Changing any limit's value or any privacy rule. `Visibility`'s helpers and `AthleteSpace` (the tier keys) stay hand-written.
- Generating anything from a space def's `title` or `description` beyond KDoc.

## Decisions

1. **Space defs get a generated object.**
   - For each `space` def, the generator writes an object named for the def plus `SpaceType` (`AthleteSpaceType`, `ClubSpaceType`, `ClubDiscussionSpaceType`, `ClubEventsSpaceType`; a `kotlin` override can rename one). The object holds `NSID`, `KEY` and `collections: List<String>` in the lexicon's order, with the description as KDoc.
   - The parser gets a `LexType.Space`, and the drift check treats a space def as mirrored by its generated object.
   - `Nsid.SPACE_X` aliases `XSpaceType.NSID`. `AthleteSpaceDeclaration` goes, and its callers read `AthleteSpaceType.collections`. Its test is replaced by a generator fixture test, since the generated list can't drift.
   - *Alternative:* keep `AthleteSpaceDeclaration` and its test. Rejected: it is exactly the hand copy the generated namespaces exist to remove.
   - *Alternative:* name the objects `AthleteSpace`. Rejected: that name is taken by the hand-written tier keys.
2. **Keep names with `kotlin` overrides**, for the five objects in the table above and any others the drift check reports. The existing field overrides carry over.
3. **`Visibility` becomes generated constants with hand-written helpers.**
   - A `constants` override names `defs#visibility`'s object `Visibility`.
   - `rank`, `isNoWiderThan`, `narrower` and `narrowestBy` become extensions on it, in a hand-written file, unchanged.
   - `rank` reads `Visibility.all`, whose order the generator takes from `knownValues`. A test asserts the order is public, followers, mutuals, self, so a lexicon reorder can't silently widen what a tier admits.
4. **Members become extensions:**
   - `DetailVisibilities.get` becomes an `operator` extension, and `of` a companion extension, so `details[category]` and `DetailVisibilities.of(map)` read the same
   - `ActivityDefaultsRecord.resolved()` becomes an extension
   - `RKEY`s become companion extensions, as `GearAutoAssignRecord.RKEY` did
5. **Limits:**
   - Limits the lexicon states take the generated names, and callers follow. For example, `ProfileDetails.MAX_WEIGHT_GRAMS` becomes whatever `maximum` on `weight` generates.
   - Limits the lexicon doesn't state stay as companion extensions with their current names: `STEP_METERS`, `MIN_RADIUS_METERS`, and any `MIN_*` the generator doesn't emit, since `minLength` and `minimum` aren't generated.
   - The apply step lists each limit as one or the other, and moves a missing lexicon bound into the lexicon only when the value already matches.
6. **Constants objects beside the types** (`FollowPolicy`, `GroupMode`, `Threshold`, `ThresholdSource`):
   - Each one that is a field's `knownValues` gets a `constants` override, and its helpers (`GroupMode.isOn`) become extensions.
   - One that isn't stays hand-written where it is.
7. **Named arguments by the old order.** Every positional call the rule reports is fixed by mapping arguments through the old hand-written signatures (`git show` of the pre-change files), then checked against the generated names. Any call whose old and new order differ is reported in the change's commit as a fixed bug.

## Risks / Trade-offs

- **The privacy-order invariant.** `Visibility.rank` depends on `all`'s order. Mitigation: the order test in decision 3, plus the AppView's visibility tests, which run in `check`.
- **New generator output.** Space objects are a new kind of output. Mitigation: fixture tests for both key forms and for collection order, and the NSID agreement test extended to every space type.
- **Wide caller churn.** Profiles and visibility are read across most features and the AppView, so the import and rename changes touch many files. Mitigation: every helper keeps its call-site spelling, and only limit names change.
- **Swift export.** Generated signatures pass `checkSwiftExportSources` by construction. Mitigation: the iOS build's stub check confirms the profile and settings screens.
- **Doc comments.** Hand-written KDoc that the descriptions lack would be lost. Mitigation: move what matters into the lexicon `description` fields, as before.
