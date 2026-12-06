# Tasks

## 1. Space-type output in the generator

- [x] 1.1 Parse `"type": "space"` defs as `LexType.Space` (key, collections, description), and teach the drift check that a space def is mirrored by its generated object.
- [x] 1.2 Generate an object per space def, named `<Def>SpaceType` unless a `kotlin` override names it, with `NSID`, `KEY` and `collections` in the lexicon's order. Add it to the detekt types list. Add fixture tests for `any` and `literal:self` keys and for collection order.
- [x] 1.3 Regenerate the already-generated namespaces and confirm their golden files and output don't change.

## 2. Generate the two namespaces

- [x] 2.1 Add `app.activitytracker.actor` and `.space` to `generated` in `lexicon-overrides.json`. Add `kotlin` overrides that keep every current class name: `DetailVisibilities`, `PrivacyZone`, `ProfileDetails`, `TrainingDetails`, `ProfileViewerState`, and any others the drift check reports. Add a `constants` override for `Visibility`, and one for each of `FollowPolicy`, `GroupMode`, `Threshold` and `ThresholdSource` that is a field's `knownValues`.
- [x] 2.2 Delete the hand-written schema types:
  - the actor records and objects from `app/Records.kt`
  - the actor views from `app/Views.kt`
  - `GetProfile`, `SearchActors` and `NotifySpace` from `app/Queries.kt`
  - `Visibility`'s constants and any constants objects now generated
- [x] 2.3 Move helpers to extensions in the hand-written files beside the types, with call sites reading the same:
  - `Visibility`'s `rank`, `isNoWiderThan`, `narrower` and `narrowestBy`
  - `DetailVisibilities.get` (`operator`) and `of`
  - `ActivityDefaultsRecord.resolved()`
  - the `RKEY`s
  - `GroupMode.isOn`
  - the limits the lexicon doesn't state
  - Add a test that `Visibility.all` is public, followers, mutuals, self.
- [x] 2.4 List each hand-picked limit as lexicon-stated (it takes the generated name) or not (it stays an extension under its current name).
- [x] 2.5 Point `Nsid`'s `ACTOR_*` and `SPACE_*` constants at the generated `TYPE`, `NSID` and space-type `NSID`. Replace `AthleteSpaceDeclaration` with `AthleteSpaceType.collections` in `AppCollections`, `GrantStatus`, `SessionClients` and their tests, and delete `AthleteSpaceDeclarationTest`.
- [x] 2.6 Move KDoc from the deleted types that says more than the lexicon descriptions into those descriptions, and run `lintLexicons`.
- [x] 2.7 Remove overrides the drift check reports as stale until `:core-lexicon:jvmTest` passes.

## 3. Dependents

- [x] 3.1 Update callers of renamed limits and add the helper-extension imports across `core/data`, the features, `app/fixtures` and `server/appview`.
- [x] 3.2 Name the arguments of every positional call to the new types that detekt reports, mapping each argument by the old hand-written parameter order. Record any call whose meaning the new order would have changed.
- [x] 3.3 Extend `GeneratedNsidTest` to every actor record and method and to every space type.

## 4. Docs and verification

- [x] 4.1 Update the docs:
  - `.agents/rules/lexicons.md`: the generated list and space-type objects
  - the `lexicon-change` skill: a space type's collections now come from its lexicon
  - the generated list in `AGENTS.md`
- [x] 4.2 Run `:core-lexicon:generateLexiconDetektTypes`, then `./gradlew check` and the iOS `xcodebuild` build (the stub check), and fix what fails.
