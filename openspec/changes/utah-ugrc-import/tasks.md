# Tasks

## 1. Mapping features

- [ ] 1.1 Add `require` (field to required values) to `DatasetMapping` with its file checks, and apply it in `MappedRules.groupsOf` only (closures ignore it; required fields join the unmatched report); add `MappedRulesTest` and `DatasetMappingTest` cases (the spec's proposed and closed scenarios, an empty value list refused) and verify they pass
- [ ] 1.2 Add `exclude` (per field: `blank`, `containing`) to `DatasetMapping` with its file checks and `MappedRules.excludes`; drop excluded features in `AgencyReader` before anything reads them, count them per dataset and report "Left out N <kind> features by their mapping" from extract; add tests (OSM source left out with no closure, blank source, a comma list naming the Forest Service) and verify they pass

## 2. Dataset precedence

- [ ] 2.1 Build extract's precedence list (agency kinds first, then mapped datasets, each in the order given) and pass it to `CandidateDedup.dedup`, ranking a candidate's dataset right after agency-over-OSM; add `CandidateDedupTest` cases (Draper over UGRC, Forest Service over UGRC whichever order they're given, no list behaves as before) and verify they pass
- [ ] 2.2 Fold an agency trail path that a surviving path of an earlier-ranked dataset covers by `IMPORTED_SHARE` into it after the OSM fold (`TrailPaths.folded`, kinds from `TrailPaths.of`), opening it to the dropped path's groups; add `PathsTest` cases for the spec's two path-import scenarios and verify they pass

## 3. UGRC

- [ ] 3.1 Write `scripts/segment-datasets/us-ut-ugrc.json` (service and where filter, CC-BY-4.0, "UGRC, WFRC", `Unique_ID`, `PrimaryName`, require, exclude, open, closed, attributes per design) and add `us-ut-ugrc` after `us-ut-draper` in `scripts/segment-regions/us-utah.conf`; add a `DatasetMappingTest` reading the shipped file and verify it passes
- [ ] 3.2 Add a UGRC fixture (`ugrc-trails.geojsonl`) covering the DataSource filter, status, designated uses, difficulty per group and a Draper duplicate, and `MappedRulesTest`/`ExtractTest` cases reading it through the shipped mapping for the spec's trail-candidates scenarios; verify `:server-segment-importer:test` passes
- [ ] 3.3 Document `require`, `exclude` and dataset order in `server/segment-importer/README.md` and the preset comment; verify the examples match the shipped files

## 4. Wrap-up

- [ ] 4.1 Run `./gradlew :server-segment-importer:check` (tests, ktfmt, detekt) and `lintNonKotlin`-relevant shell checks on the preset; fix what fails
