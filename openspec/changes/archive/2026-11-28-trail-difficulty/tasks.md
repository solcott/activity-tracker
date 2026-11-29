# Tasks

## 1. Lexicon and Kotlin mirror

- [x] 1.1 Add `difficulty` (knownValues `easy`, `moderate`, `difficult`, `very_difficult`) to `feed.defs#trailAttributes`, a `difficulty` key to `#trailSources`, and `difficulty` to `#trailDetailInfo.detail` and `feed.trailDetailSuggestion#detail` knownValues; verify the JSON parses and the lexicon tests pass
- [x] 1.2 Mirror it in `core/lexicon`: `TrailAttributes.difficulty`, a `TrailDifficulty` values object, `TrailSources.difficulty`, and `TrailDetail.DIFFICULTY` first in `all` and in `suggestable`, `valueOf`, `replace`, `clear` and `fits`; add `TrailDetail` tests for a difficulty suggestion (valid value accepted, unknown value refused) and verify `:core-lexicon:jvmTest` passes

## 2. AppView

- [x] 2.1 Keep `difficulty` within `TrailDifficulty.all` in `TrailAttributesSanitizer` and its source with it; add sanitizer and `SegmentsTest` cases (difficulty alone served; an unknown value dropped; an adopted difficulty suggestion served with a community source) and verify `:server-appview:test` passes

## 3. Importer

- [x] 3.1 Add `WayFacts.difficulty` and combine it with `hardest(TrailDifficulty.all)` and its source in `TrailAttributeCombiner`; add the spec's "One difficult stretch" case to `TrailAttributeCombinerTest` and verify it passes
- [x] 3.2 Let a mapping's attribute give `fields` per sport group beside `field` (only for `difficulty`), add `difficulty` to `DatasetMapping.ATTRIBUTES`, and read it per group in `MappedRules` (`facts`, `attributeFields`, `unmatched`); add tests for the spec's four trail-datasets scenarios and the new mapping-file problems, and verify `:server-segment-importer:test` passes
- [x] 3.3 Keep a path's difficulty only when its way's sport groups agree (`Paths.attributesOf`); add a `PathsTest` case and verify it passes
- [x] 3.4 Map Draper's `Difficulty` field (`Easy`, `Moderate`, `Difficult`, `Very Difficult`) in `scripts/segment-datasets/us-ut-draper.json`; verify the mapping tests that read the shipped files pass
- [x] 3.5 Document `difficulty` and `fields` in `server/segment-importer/README.md` (mapped datasets and Trail attributes); verify the example matches the shipped Draper file

## 4. Shared texts and strings

- [x] 4.1 Add `trail_detail_difficulty` and `trail_difficulty_<value>` to `strings.xml`, show the row first in the Difficulty card for every sport group (`TrailTexts`) and make it suggestable (`TrailContributionTexts.difficultyKeys`, `options`); add `TrailTextsTest` and `TrailContributionTextsTest` cases (the spec's hike scenario; the picker's four options in order) and the new names to the texts name test, and verify `:feature-segment-ui:jvmTest` and `:feature-segment-api` tests pass
- [x] 4.2 Run `./gradlew generateIosResources` and verify `checkIosResources` passes with the new catalog entries

## 5. Samples, screenshots and snapshots

- [x] 5.1 Give the `localDataset` segment sample a `local` `difficulty: moderate` (the picker is the generic one `trailSuggest` already draws, so its four options are held by `TrailContributionTextsTest` rather than a new sample); verify `:app-fixtures` compiles and the segment UI tests pass
- [x] 5.2 Run `:androidApp:updateDebugScreenshotTestDefaultTestSuite`, look at the changed segment references, and verify `testDebugScreenshotTestDefaultTestSuite` passes
- [x] 5.3 Rerecord the affected iOS segment snapshots on an iOS 26.0 simulator, look at them, and verify a second `xcodebuild test` run of the segment suites passes

## 6. Polish and checks

- [x] 6.1 Run an impeccable polish pass on the rendered difficulty row (Compose references and iOS snapshots) against the design pass in design.md; apply any fixes and verify the screenshots again
- [x] 6.2 Run the lexicon-auditor agent on `feed.defs#trailAttributes`, `#trailSources`, `#trailDetailInfo` and `feed.trailDetailSuggestion`, fix what it finds, and verify a clean report
- [x] 6.3 Run `./gradlew check` on the affected modules (`:core-lexicon`, `:server-appview`, `:server-segment-importer`, `:feature-segment-*`, `:app-fixtures`, `:androidApp` screenshots) and verify it passes

## Workflow follow-up

- Commit when the user asks, in small commits by concern.
- Archive the change once reviewed.
