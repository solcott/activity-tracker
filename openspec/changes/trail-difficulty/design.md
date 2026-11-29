# Design

## Context

Trail attributes already flow through one shape end to end (see proposal.md, Why): the importer reads each source's fields into `WayFacts`, `TrailAttributeCombiner` combines them along a line into `TrailAttributes` with a `TrailSources` entry per detail, the AppView stores the object as JSON in the `trail` column and cleans it on the way out (`TrailAttributesSanitizer`), and both clients turn it into rows through `TrailTexts` and `TrailContributionTexts` (`:feature-segment-api`). The iOS Trail details section draws whatever groups Kotlin hands it (`TrailDetailsSection.swift` reads `TrailDetailGroup.shownRows`), so it needs no Swift change for a new row, only the strings the catalog generator carries over.

Suggestions are generic over `TrailDetail` (`core/lexicon` `TrailDetails.kt`): `suggestable`, `valueOf`, `replace`, `isSuggestion` and the AppView's indexer and effective-detail code all key on its names, so a new detail joins them by being added there. Mapped datasets (`DatasetMapping`, `MappedRules`) read each attribute from one field through a value table; `MappedRules.facts` already receives the candidate's sport group.

A parallel session works on trail-attribute conflation in the importer, so importer edits stay in the mapping, the facts and the one combiner line for the new field.

## Goals / Non-Goals

**Goals:**
- One source-neutral `difficulty` field, carried like the other difficulty scales through every layer with no table or migration change (the `trail` column is JSON).
- Mapping files that name a difficulty field once, or per sport group, with typos absorbed by the value table.
- A Difficulty row that reads naturally beside the specialist scales on Compose and SwiftUI.

**Non-Goals:**
- Map line colours: `TrailRating` (segments/trail-ratings) keeps reading the specialist scales only. Mapping Easy/Moderate/Difficult onto green, blue and black would claim the sign-system precision the proposal says the data doesn't have.
- Deriving difficulty from OSM or agency tags, or the specialist scales from difficulty.
- Path filters by difficulty on the Trail browse page.

## Decisions

### Lexicon: an open-enum string, ordered easiest to hardest
`trailAttributes.difficulty` is a string with `knownValues` `easy`, `moderate`, `difficult`, `very_difficult` (maxLength 32), like `pisteDifficulty`. `trailSources` gains `difficulty`, and `trailDetailInfo.detail` and `feed.trailDetailSuggestion#detail` gain it in their `knownValues`. In Kotlin a `TrailDifficulty` object holds the four values in order (`all`), and `TrailDetail.DIFFICULTY = "difficulty"` joins `all`, `suggestable`, `valueOf`, `replace`, `clear` and `fits`. Integer 0-3 was rejected: words keep records readable, and every other worded scale is a string.

### Combine: the existing `hardest(order)` rule
`WayFacts.difficulty` and `line.hardest(TrailDifficulty.all) { it.difficulty }` in `TrailAttributeCombiner`, plus its `TrailDetail.DIFFICULTY` source entry. No new rule: the spec puts difficulty with the other difficulties.

### Mapping: `fields` per sport group beside `field`
`DatasetMapping.AttributeField` gains `fields: Map<String, String>?` (sport group to field). An attribute gives exactly one of `field` and `fields`; `fields` is accepted only for `difficulty`, the one attribute whose meaning differs by sport, and its keys must be `SegmentSportGroup`s. `difficulty` joins `ATTRIBUTES` with `TrailDifficulty.all` as its vocabulary, so its values table is required and checked. `MappedRules` resolves the field for the candidate's group (`fields[group]`, or `field` for any group) and matches the value through the normalised table, so a typo listed in the table (`Beginer`) maps like the right spelling and anything unlisted gives nothing. `attributeFields` and `unmatched` include every per-group field, so drifting values are still reported. A separate top-level `difficulty` block was rejected: the existing attribute shape already has field + values, and the only new idea is "which field".

Draper's file maps `Difficulty` with `Easy`, `Moderate`, `Difficult`, `Very Difficult`.

### Paths take a per-group difficulty only when the groups agree
A path's facts for a way are one group's (`Paths.attributesOf` keeps the most open of each group's facts). With per-group fields that would pick a difficulty by group order. So the path's facts keep `difficulty` only when every group's facts for that way give the same value, else none; a group the mapping gives no field counts as disagreeing, since a bike rating shown on a trail page would mislead hikers. With one field every group agrees, so single-field datasets are unaffected.

### AppView: sanitizer only
`TrailAttributesSanitizer.clean` keeps `difficulty` within `TrailDifficulty.all`. Suggestions, votes and the effective detail go through the generic `TrailDetail` code, and the `detail` columns are wide enough for `difficulty`.

### Clients: row first in the Difficulty card, for every sport group
`TrailTexts.difficulties` puts `trail_detail_difficulty` first, with values `trail_difficulty_<value>`; `ScaleFilter` doesn't filter it. `TrailContributionTexts` adds it to `difficultyKeys` and `options`, so the sheet, picker, question rows and quick-check machinery pick it up. `TrailDetail.all` lists it first so the cards and detail order agree.

### Design pass (impeccable, critique, native: Assessment A in this context)
Evidence: the iOS `segment-sample.trail` snapshot and the Compose segment references; DESIGN.md (The Trailhead Board, Sign Colours Mean Difficulty, Numbers Lead) and PRODUCT.md (athletes "checking how hard it is"). Surface mode: Operate, so restraint and consistency over expression.

- **Place: first in the card.** The card today opens with a specialist scale ("MTB / Intermediate: roots, rocks and small steps"), which only riders who know the scale can weigh. A plain four-step rating is the answer most visitors came for and applies to every sport group, so it leads, and the specialist scales follow as the detail behind it. Putting it after Trail class (the spec's listing order) would bury the most legible fact under the least legible one.
- **Label: "Difficulty", kept.** Under a card titled Difficulty it repeats the heading, which was the one stutter the critique found. Alternatives ("Overall", "Rating", "Local rating") were weighed and rejected: the same label titles the row's sheet, its suggestion question ("Difficulty: Difficult?") and the quick check, where it stands alone without the card, and "Local rating" would go stale once riders adopt a value. The spec's wording stays.
- **Value: words only, no swatch or icon.** The trail-sign greens, blues and blacks are reserved for the map's ratings (Sign Colours Mean Difficulty), and a coloured chip would imply that sign system. The value is short, so the existing row puts label leading and value trailing on one line, like Trail class, with no stacked layout.
- **Wording: Easy, Moderate, Difficult, Very difficult.** Sentence case like every other value ("Demanding mountain hiking"), easiest to hardest in the picker as the other scales are. No descriptions under the options: the sources define none, and inventing "rocky, steep" glosses would put words in Draper's mouth.
- **Accessibility:** the row reads "Difficulty, Moderate"; touch targets and Dynamic Type come from the existing row, untouched.

A polish pass with impeccable on the rendered Compose screenshots and iOS snapshots follows the UI tasks.

**Polish pass (after build).** Reviewed the `localDataset` sample's Compose reference (`SegmentLayout_tall-phone…_localDataset`) and iOS snapshots (light and dark). The row leads the Difficulty card, takes the one-line label-leading, value-trailing layout Trail class uses, with "Local trail data" under it like every sourced row, and reads in both schemes with no new colour. No fixes. Seen in passing and left out of scope: on iOS a stacked row's source caption (the MTB row's) sits inset from the card's trailing edge where one-line rows' captions align to it, which predates this change.

## Risks / Trade-offs

- [A dataset's "Moderate" isn't comparable across cities] → the row says what the source says, the source line names it ("Local trail data"), and riders can correct it.
- [Old clients ignore `difficulty`] → it's optional and unknown keys are dropped, so records and suggestions still decode; old clients simply show no row.
- [A per-group mapping with a missing group gives that group no difficulty] → intended (spec scenario "No field for the group").
- [The conflation session edits `TrailAttributeCombiner`] → this change adds one line and one source entry there; a merge conflict would be trivial.

## Migration Plan

No database migration. Re-running Draper's import (`scripts/segment-import.sh us-utah`, which extracts, refines and republishes paths) fills `difficulty` on its published segments and paths; no backfill is needed elsewhere.
