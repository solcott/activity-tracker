## 1. Generator and overrides

- [x] 1.1 Add `keepUnknownFields: List<String>` (namespace prefixes) to `Overrides`, and make `DefOverride.keepUnknownFields` a `Boolean?` whose explicit `false` needs a `reason`
- [x] 1.2 In the generator, compute the object defs each record in a listed namespace reaches through its fields, and default `keepUnknownFields` to true for those records and objects; generator TestKit/unit tests with expected output for a record, a nested object, a shared object and an opt-out
- [x] 1.3 List `app.activitytracker` in `core/lexicon/lexicon-overrides.json`'s `keepUnknownFields`; remove the now-redundant per-def `true` on `goal.goal` and `goal.goal#mark`
- [x] 1.4 Run `generateLexiconModels` and check the generated diff adds `unknownFields` to records and reachable objects only, not to views

## 2. Mirror check

- [x] 2.1 Teach `MirrorCheck` the namespace default, so `checkKeepsUnknown` checks every defaulted type
- [x] 2.2 Add the pass over `Nsid.writtenCollections`: a record in a listed namespace without `unknownFields` and without a reasoned opt-out is a finding naming it
- [x] 2.3 Tests: a written record missing the property fails, an opt-out with a reason passes, an opt-out without one fails, upstream records are skipped

## 3. Write paths

- [x] 3.1 Audit every repository that changes an existing record (`:core-data-activity`, `-profile`, `-gear`, `-goals`, `-clubs`, `-segments`, `-feed`, the settings records) and list each path that rebuilds a record instead of starting from the stored or queued one
- [x] 3.2 Change each listed path to start from the stored or queued record, or carry the stored record's unknown fields onto the rebuilt one with `AtJson.keepingUnknown` (`core/lexicon-atproto`, nested objects too, never list items)
  - [x] Activity moves and repairs (`ActivityPlaces.write`: each place keeps its own record's fields, so none moves to another tier)
  - [x] Combined rebuilds and trims (`keptFrom`, `queueLayout` over the stored places)
  - [x] Profile details per tier (`DetailsPlan`, `AthleteSpaces.put`)
  - [x] Organization (`OrganizationRepository.save`) and club event details (`ClubEventRepository.edit`)
  - [x] One-record settings written whole (`writeSelfRecord`: privacy zones, grouping, gear auto-assign); segment and club prefs already merge by field (`SelfRecordSaves`)
  - [x] Club goal edit (`ClubGoalRepository.edit`), segment name rename (`SegmentNames.edit`), club pin kind change (`ClubDiscussionRepository.pin`, new TID)
  - [x] Records the feature layer builds whole: goal puts (`GoalSaves`), gear items (`GearSaves.apply`), gear collections (`GearCollectionChange.applyTo`); the club profile already copies the stored record
  - [x] Recomputed data records over an existing rkey: streams, track, zones and segment track, exempt by design (design.md); zone moves copy the record
  - [x] Choices restated on each change (votes, stars, vouch, block, mute, follow approvals and declines, invites, comment hides): exempt by design (design.md)
- [x] 3.3 Look for comparisons of a decoded record with a freshly built one (no-op write checks) and compare known fields where `unknownFields` would now differ
- [x] 3.4 Round-trip tests: the shared helper (`KeepingUnknownTest`: nested objects, a null or decoded stored record), privacy zones through `writeSelfRecord` (top level and a zone), goal edits from the form, gear items in place and moved, gear collections; queued sends read the stored record when sent, so a retry or an offline edit keeps them the same way

## 4. Platforms and checks

- [x] 4.1 Build the iOS export and run `checkSwiftExportStubs`; fix any Swift view that constructs a changed record type
- [x] 4.2 `./gradlew :core-lexicon:jvmTest :tools-lexicon:test` and the touched `:core-data-*` jvm tests
- [x] 4.3 `./gradlew check`
