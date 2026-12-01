# Tasks

## 1. Draper data and fixtures

- [x] 1.1 Fetch Draper City's trails layer (`Draper_City_Trails_view/FeatureServer/1`) with `ogr2ogr -f GeoJSONSeq` into the scratch build directory, and check design.md's example mapping against it (field names, coded values, `ID` filled and unique). Fix the example if anything differs. Verify: the field and value tables in design.md match a sample of 5 features, and `ID` has no blanks or repeats across all 180.
- [x] 1.2 Add `server/segment-importer/src/test/resources/draper-trails.geojsonl`, hand-written with Draper's real field names. It holds:
  - a multi-use trail
  - a foot-only trail with `BikesAllowed` `No` that runs along a way in `trails.osm`
  - a feature with no `ID`
  - a MultiLineString
  - an unnamed feature
  - a feature with unlisted `DogsAllowed` and `EquestriansAllowed` values.

  Verify: every line parses as a GeoJSON Feature (`jq -c . < file`).
- [x] 1.3 Add `scripts/segment-datasets/us-ut-draper.json` following design.md, and a test mapping `src/test/resources/datasets/test-draper.json` pointing at the fixture. Verify: `jq . <file>` parses both.

## 2. Lexicon: the `local` source

- [x] 2.1 Add `local` to the `trailSources` property knownValues and `trailDetailInfo.source` in `lexicons/app/activitytracker/feed/defs.json`, and update their descriptions. Add `TrailSource.LOCAL` in `core/lexicon` (`TrailAttributes.kt`, `TrailDetails.kt`). Verify: `./gradlew :core-lexicon:jvmTest` passes, with `TrailDetailSerializationTest` round-tripping `local`.
- [x] 2.2 Serve `local` as a detail source in the AppView (`segments/TrailDetails.kt`, `api/TrailAttributesSanitizer.kt` if it filters sources). Verify: a `TrailDetailSuggestionsTest` case where an importer segment's `sources` give `local` for dog, and `getSegment` serves source `local` for that detail.
- [x] 2.3 Run the `lexicon-auditor` agent over `feed/defs.json`. Verify: it reports no mismatches.

## 3. Importer: mapping files and the licence gate

- [x] 3.1 Add a `DatasetMapping` model parsed with kotlinx.serialization: id, title, service, licence, attribution, key, name, `open`, `closed`, `attributes`. Refuse a file missing licence, attribution, key or name, naming the file and the field. Verify: a `DatasetMappingTest` covering "Draper's mapping" and "Malformed mapping".
- [x] 3.2 Enforce the licence allow-list (`CC0-1.0`, `PDDL-1.0`, `public-domain`, `CC-BY-4.0`, `ODC-By-1.0`) when a mapping is parsed. Verify: `DatasetMappingTest` cases for "Attribution licence", "No licence" and "Non-commercial licence" (the importer side).
- [x] 3.3 Turn `AgencyRules` from an enum into a sealed interface. USFS, NPS and BLM become objects with unchanged bodies, and `ofKind` keeps resolving `usfs`, `nps` and `blm`. Verify: `AgencyRulesTest`, `AgencyRulesFactsTest`, `AgencyReaderTest` and `ExtractTest` pass unchanged, and `expected-candidates.ndjson` is byte-identical.
- [x] 3.4 Add `MappedRules(mapping) : AgencyRules`:
  - `kind` is the dataset id.
  - `license` and `attribution` come from the mapping.
  - `featureKey`, `nameOf`, `groupsOf` and `closedTo` come from the key, name, `open` and `closed` tables, matched case- and space-insensitively.
  - `facts()` gives surfaces, dog, horse, wheelchair, operator and website from `attributes`, with source `TrailSource.LOCAL`.

  Verify: a `MappedRulesTest` covering every scenario of the trail-datasets requirements "Mapped features qualify by their mapped uses", "Mapped features close trails to sport groups", "Mapped fields give trail attributes" and "A mapped feature's id is its key field".
- [x] 3.5 Report each mapped field's unmatched values with counts in the extract log (design.md, Risks). Verify: a `MappedRulesTest` case on the fixture logs `DogsAllowed` and `EquestriansAllowed` unmatched values once each.

## 4. Importer: licences through candidates, paths and publish

- [x] 4.1 Remove `LICENSE_AGENCY` as the only agency licence. Candidates take `rules.license` and `rules.attribution` from their trail's rules (`CandidateCutter`, `Extract`), and paths take theirs from `Paths.kt`. Bump `IMPORTER_VERSION` and `PATHS_VERSION`. Verify:
  - `ExtractTest` and `PathsTest` give a Draper fixture candidate and path `license` `CC-BY-4.0` and the attribution "Draper City GIS Division"
  - USFS, NPS and BLM still give `CC0-1.0`
  - `StageTest` refuses the old file version.
- [x] 4.2 Accept `--dataset <mapping.json>=<file.geojsonl>` in `extract`, repeatable beside `--agency`, counting as an input. Report skipped features under the dataset id. Verify:
  - `parse` tests for the new form, a missing mapping file and a refused licence
  - an `ExtractTest` on `trails.osm.pbf` plus the Draper fixture matching a new expected file (written with `UPDATE_EXPECTED=1` and reviewed): the foot-only feature closes the OSM `ride` candidate along it ("Bikes not allowed"), and the id-less feature is reported skipped.
- [x] 4.3 Check that `publish`, `refine` and `publish-paths` write the candidate's or path's own licence and attribution, not a constant. Verify: a `PublishTest` case for "Mapped dataset segment written" and a `PublishPathsTest` case giving a Draper path `CC-BY-4.0`.
- [x] 4.4 Document mapped datasets in `server/segment-importer/README.md`: the file format, licence gate and `--dataset`. Update `Main.kt`'s `USAGE` and AGENTS.md's command list. Verify: the README's `extract --dataset` command runs as written on the fixture.

## 5. Scripts: fetch, presets and probe

- [x] 5.1 Teach `scripts/segment-fetch.sh` to read `DATASETS` from a preset. For each, read `service.url`, `service.where`, `license` and `id` with `jq`, refuse a licence off the allow-list before downloading, and fetch through the existing `feature_service` and `ogr2ogr` path into `datasets/<id>.geojsonl` via `.part`. Add `jq` to the missing-tools check. Verify:
  - fetching `us-utah` writes `datasets/us-ut-draper.geojsonl` with 180 features
  - a temporary mapping with licence `none` stops before any download
  - an interrupted fetch leaves no `.geojsonl`.
- [x] 5.2 Confirm `ogr2ogr` pages past a service's `maxRecordCount` ("More features than a page"). If it doesn't, loop `resultOffset` in the script. Verify: fetching UGRC's TrailsAndPathways layer, filtered to a box holding more than 2,000 features, gives the same count as its `returnCountOnly` query.
- [x] 5.3 Pass `--dataset` through `scripts/segment-import.sh`, from the preset and on the command line, and add `DATASETS="us-ut-draper"` to `scripts/segment-regions/us-utah.conf` with a comment explaining the variable. Verify: `scripts/segment-import.sh us-utah --all` extracts with the Draper dataset; check its log for Draper candidates.
- [x] 5.4 Add `scripts/segment-dataset-probe.sh <layer-url>`. It prints fields with types and coded values, the feature count, the geometry type, and the item's licence and credit text with HTML stripped, and writes nothing to the repo. Add it to AGENTS.md's command list. Verify: probing Draper's layer prints `Difficulty`'s four values, 180 features, polyline and the CC BY 4.0 text. It must pass `./gradlew lintNonKotlin` (ShellCheck, shfmt).

## 6. Clients: source label and credit (designed with impeccable)

- [x] 6.1 Run the `impeccable:impeccable` skill against `DESIGN.md` for:
  - the "Local trail data" source label under a Trail details row
  - the agency credit naming its licence ("From Draper City GIS Division trail data · CC BY 4.0"): its wording, wrapping on narrow phones, and whether the licence links to its deed.

  Record the outcome in design.md under the credit-line decision. Verify: design.md holds the chosen wording and layout for both shells.
- [x] 6.2 Add "Local trail data" for `TrailSource.LOCAL` in `TrailTexts`/`TrailContributionFields`, with a new string in `ui/resources` strings.xml. Verify: `TrailContributionTextsTest` covers `local`, and `./gradlew generateIosResources` updates the String Catalog (`checkIosResources` passes).
- [x] 6.3 Give `SegmentCredit.Agency` the licence-naming line for `CC-BY-4.0` and `ODC-By-1.0` in `SegmentCreditTexts` and `creditOf`, as designed in 6.1. Verify: presenter and credit-text tests cover agency CC0 (unchanged text), CC BY with an attribution, and ODC-By without one.
- [x] 6.4 Add a Draper sample (CC BY, `local` sources) to `app/fixtures`' `SegmentSamples`/`PathSamples`, and update screenshots. Verify: `./gradlew :androidApp:updateDebugScreenshotTestDefaultTestSuite` produces the new references, reviewed. The iOS snapshot suites pass on an iOS 26.0 simulator, with the native page showing the same label and credit.
- [x] 6.5 Run the `impeccable:impeccable` critique on the Compose and SwiftUI screenshots from 6.4, and fix what it finds. Verify: the critique reports no open issues for the label and the credit.

## 7. Integration

- [x] 7.1 Run `./gradlew check`, `./gradlew :server-appview:test` and `./gradlew -p build-logic :convention:test` through the gradle-runner agent. Verify: all pass.
- [x] 7.2 On the local stack:
  - extract a Corner Canyon box from the Utah extract with `--dataset` Draper
  - stage it
  - seed three riders over a Draper candidate
  - publish
  - open the segment.

  Verify: the segment screen credits Draper City GIS Division under CC BY 4.0, the record has `source` `agency` and `license` `CC-BY-4.0`, and its Dogs row shows "Local trail data".

## Workflow follow-up

- Archive this change before archiving `trail-difficulty`, `utah-ugrc-import`, `official-trail-status`, `path-description-photo` and `colorado-open-datasets`, which add to the `segments/trail-datasets` capability it creates.
