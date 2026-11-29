# Proposal

## Why

Local and state trail layers rate how hard each trail is, in words riders of every sport understand: Draper City rates every trail Easy, Moderate, Difficult or Very Difficult, and UGRC gives separate bike and hike ratings on about 9,000 Utah trails. Our trail attributes only hold specialist scales (SAC, MTB S0-S6, IMBA, piste), so mapping those plain ratings onto, say, IMBA would claim a precision the data doesn't have.

## What Changes

- `feed.defs#trailAttributes` gains an optional, source-neutral `difficulty`: `easy`, `moderate`, `difficult` or `very_difficult` (an open enum).
- A mapped dataset (`segments/trail-datasets`) may give a difficulty table, either from one field for every sport group or from a field per sport group. Its value table also covers a dataset's typos.
- Difficulty combines like the other difficulty scales: the hardest value along at least 50 m of the line.
- The Segment and Trail pages show a "Difficulty" row in the Difficulty card for every sport group, natively on iOS.
- Riders can suggest and confirm difficulty like the other community details (`segments/trail-detail-suggestions`), and its source is served like theirs.
- Depends on `segment-dataset-mappings`.

## Capabilities

### New Capabilities
<!-- none -->

### Modified Capabilities
- `segments/trail-attributes`: the record object, the combine rule and the Trail details rows gain difficulty.
- `segments/trail-datasets` (added by `segment-dataset-mappings`): mapped datasets may give a difficulty, per sport group.
- `segments/trail-detail-suggestions`: difficulty is suggestable.

## Impact

- `lexicons/app/activitytracker/feed/defs.json` (`trailAttributes.difficulty`, the `trailSources` key, `trailDetailInfo.detail` knownValues), `feed/trailDetailSuggestion.json`'s detail, the `core/lexicon` mirror, the AppView's view filtering, effective-detail and suggestion vocabularies.
- `server/segment-importer`: mapping parsing, `WayFacts`, `TrailAttributeCombiner`.
- The Segment and Trail pages' Difficulty card and the suggest picker on Compose and iOS. Strings go in `:ui-resources` and through `generateIosResources`.
- **UI design:** the Difficulty row, its place among the existing scales and its picker wording are designed with the `impeccable:impeccable` skill against `DESIGN.md` before any UI code. Once built, they're critiqued and polished with it on Compose (Android, desktop, web) and SwiftUI screenshots.
- Screenshot references and iOS snapshot tests for the new row.
