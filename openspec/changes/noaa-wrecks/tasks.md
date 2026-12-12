# Tasks

## 1. NOAA wreck reader and filters

- [ ] 1.1 Add `NoaaWrecks.kt` with `readNoaaWrecks` (GeoJSON text sequence → wrecks with OBJL, name, note, depth, water level, band, position) and verify `NoaaWrecksTest` reads a trimmed fixture `noaa-wrecks.geojsonl` from four bands
- [ ] 1.2 Add naming (chart name, `Wreck "X"` unwrap, vessel prefix in the note's first 40 characters, title case for capitals, generic and short names dropped) and verify tests for each spec scenario
- [ ] 1.3 Add filters (obstruction, always dry, deeper than the limit, no depth kept) and verify tests at the default 60 m and a 100 m limit
- [ ] 1.4 Add radius by band, band merge (agreeing names within 2 km, most detailed wins) and position ids, and verify tests for the coastal-only and two-band scenarios and an id unchanged by a rename
- [ ] 1.5 Add `GenericWords.WRECKS` and the OSM split (within 50 m dropped; agreeing name within 2 km dropped and reported) and verify tests for the U-352 and Papoose scenarios

## 2. extract-sites wiring

- [ ] 2.1 Add `--wrecks` and `--wrecks-max-depth` to `extract-sites` (usage text included) and verify the command-line tests in `ExtractSitesTest` (parsing, `--wrecks-max-depth` without `--wrecks` refused)
- [ ] 2.2 Merge kept wrecks into the sites file and write the review TSV beside it, and verify an end-to-end test on `dive-sites.osm.pbf` plus the fixture: the file's NOAA entries carry `agency`, `CC0-1.0` and the NOAA attribution, and the TSV lists the near-name wreck

## 3. Scripts and presets

- [ ] 3.1 Add `scripts/noaa-wrecks-fetch.sh` (layer lookup by name, paged GeoJSON with band, atomic write, zero-feature warning) and `--wrecks` on `scripts/segment-fetch.sh`, and verify `lintNonKotlin`'s ShellCheck/shfmt pass and a fetch of a small box off North Carolina into the scratchpad gives banded features the reader accepts
- [ ] 3.2 Add `--wrecks` to `scripts/segment-import.sh` (needs `--sites`/`--sites-only`, passes `WRECKS_MAX_DEPTH`) and document `WRECKS_MAX_DEPTH` in the preset comments, and verify the usage error for `--wrecks` alone
- [ ] 3.3 Document the NOAA source in the `segment-import` skill's commands and verify `scripts/check-agent-sync.sh` passes

## 4. Verification

- [ ] 4.1 Run `:server-segment-importer:test` and `./gradlew check` through `gradle-runner` and verify both pass
