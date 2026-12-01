# Tasks

## 1. Status block in mappings

- [x] 1.1 Add `:server-trail-datasets` (`server/trail-datasets`): `DatasetStatus` (field, source, values, intervalMinutes 5..1440), its `problem()`, `stateOf(value)` (case- and space-insensitive; unlisted and blank are `unknown`), the licence allow-list, and `StatusDatasets.read(dir)` returning usable status-bearing datasets and the reason for each refused one; verify with its unit tests (Draper's values, `Seasonal`, an interval of 1 minute refused, a non-arcgis or unlicensed mapping refused)
- [x] 1.2 Give `DatasetMapping` an optional `status` checked by the shared code and move `ALLOWED_LICENSES` there; add Draper's `Condition` block (Open, Closed, Not City Maintained as unknown, 15 minutes, "Draper City") to `scripts/segment-datasets/us-ut-draper.json`; verify `DatasetMappingTest` covers a bad status block and the Draper file still reads

## 2. Features on candidates and paths (importer)

- [x] 2.1 Keep every mapped feature's keyed lines in `AgencyData` (`FeatureLine`) and add `FeatureMatcher` over the closure filter's cell index and distance, with the threshold in design.md; verify with tests: an OSM line on a Draper trail, a mapped candidate over two features in order, a crossing, a short connector ridden whole, a Vermont line along none
- [x] 2.2 Write `features` on candidates (`CandidateEntry`, at most 64) and paths (`PathEntry`, at most 256, including an absorbed agency path's), bump `IMPORTER_VERSION` and `PATHS_VERSION`, and regenerate the expected candidates and paths files; verify `./gradlew :server-segment-importer:test`
- [x] 2.3 Carry `features` through `stage` (`SegmentCandidate#features`), `publish` (`feed.segment#features`), `refine` (replace when different, remove when none, reported in its summary) and `publish-paths` (refresh like its other fields); verify with the Publish, Refine and PublishPaths tests

## 3. Lexicon

- [x] 3.1 Add `features` to `feed.segment`, `feed.path` and `importer.defs#segmentCandidate`; `feed.defs#officialStatus` on `segmentView`, `pathView` and `getPathConditions#segmentConditions`; mirror them in `core/lexicon` (`OfficialStatus`, `OfficialTrailState`); verify with serialization tests round-tripping each

## 4. AppView storage and indexing

- [x] 4.1 Add `V80__official_trail_status.sql` (`record_features`, `official_status_datasets`, `official_feature_status`, `segment_candidates.features`) and its Exposed tables; verify the AppView tests migrate on H2
- [x] 4.2 Index `features` from the importer's segments and paths only, replaced on update and dropped on delete, and keep staged candidates' features through put, check and getRidden; verify with indexer and candidate tests, including an athlete's segment naming Draper features being ignored

## 5. AppView status poller

- [x] 5.1 Add `TRAIL_DATASETS_DIR` to `AppViewConfig` and an `OfficialStatusPoller` (an `official-status` worker loop): startup upserts configured datasets and drops unconfigured ones; it polls due datasets through `Outbound` with keys and status only, no geometry, paged by `resultOffset`; on success writes states (since on change, unknown for missing keys) and the next due time; on failure keeps states and doubles the wait up to 4 intervals; verify with tests over a `MockEngine` layer (first poll with no start, Open→Closed sets since, a missing key becomes unknown, errors back off 30 then 60 minutes, a partial page read changes nothing, no folder polls nothing)
- [x] 5.2 Document `TRAIL_DATASETS_DIR` where the AppView's env is documented (README, `docker/.env.example`) and pass it through the Gradle `run` task from `docker/.env` (the repo has no AppView image to bake it into, and local runs must not poll real servers unasked); verify the README and env example name it

## 6. AppView views

- [x] 6.1 Add `OfficialStatuses.of(uris, now)` deriving closed/open/none, start, checkedAt and source, hiding stale datasets; serve it on every segment view and path view; verify with tests: one closed stretch, unknown plus open, closed and open starts, a stale feed hidden and back, signed out the same
- [x] 6.2 Give `getPathConditions` rows their `officialStatus`, list officially closed unreported segments with empty conditions, and order officially closed first; verify with a TrailReport views test

## 7. UI design

- [x] 7.1 Run `impeccable:impeccable` on the official status in the Segment page's Conditions card and on Trail page rows, its stale (absent) state and the card with only an official status, on Compose and SwiftUI, and record its decisions in design.md; verify design.md's UI section names icon, colour, wording and placement

## 8. Client

- [x] 8.1 Add the official line to `ConditionsCard` (`TrailReportTexts.card`: "Closed by Draper City · since this morning", "Open per Draper City"; the card shown with only an official status) and to the Trail page (`PathConditionsTexts.card` takes the path view: the trail's own status first, officially closed rows first reading "Closed by Draper City", closed lines on the map), with strings in `strings.xml`; verify with `TrailReportTextsTest` and presenter tests
- [x] 8.2 Draw it in Compose (`TrailConditions.kt`, `PathConditions.kt`, `PathUi.kt`) and add fixtures in `:app-fixtures`; verify `ContentLoadingConformanceTest` and the screenshot tests after updating references
- [x] 8.3 Draw it natively in SwiftUI (`TrailReportsSection.swift`, `PathPage.swift`), regenerate iOS resources (`generateIosResources`), and add or update snapshots; verify the iOS build and `xcodebuild test` snapshot suites on the iOS 26.0 simulator

## 9. Polish and checks

- [x] 9.1 Run `impeccable:impeccable` critique on Android, desktop, web and iOS screenshots of the new states, fix what it finds, and update the references and snapshots again; verify the screenshot tests and snapshots pass
- [x] 9.2 Run the `lexicon-auditor` agent over the changed lexicons and fix its findings; verify it reports no mismatches
- [x] 9.3 Run `./gradlew check` and fix failures; verify it passes

## Workflow follow-up

- Commit when the user asks, split by concern.
- Archive the change once reviewed, then deploy in the design's migration order (lexicon and AppView, `TRAIL_DATASETS_DIR`, then a us-utah import with refine and publish-paths).
