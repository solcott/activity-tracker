# Tasks

## 1. Lexicon

- [ ] 1.1 With the `lexicon-change` skill, add an optional `dataset` (1 to 64 of a-z, 0-9 and -) to `importer.defs#candidate`, an optional `quality` (`importer.defs#qualityReport`: per dataset its features, completeness per detail, freshness dates and suspect-line counts; per OSM/dataset pair and detail the shared and agreeing metres, all integers) to `importer.finishSegmentCandidates`'s input and an optional `qualityStored` to its output; mirror them in `core/lexicon` (`SegmentCandidate.dataset`, `SegmentQualityReport`, `FinishSegmentCandidates`) with a serialization test, and verify `:core-lexicon:jvmTest` passes

## 2. AppView storage

- [ ] 2.1 Add migration `V80__trail_data_quality.sql`: nullable `fit_m SMALLINT` on `segment_efforts` and `segment_candidate_riders`; `segment_datasets (candidate_id PK, dataset)`; `segment_line_fits (line_id PK, line_kind, dataset, fit_m)`; `line_fit_refits (line_id PK)`; `dataset_quality (dataset PK, fit_m, fitted_lines, unfitted_lines, corrections, computed_at)`; `import_quality (region PK, revision, report, finished_at)`; mirror them in `db/Tables.kt`
- [ ] 2.2 `putSegmentCandidates` writes each candidate's dataset to `segment_datasets` (upsert, never deleted on restaging or finish); `finishSegmentCandidates` stores a given quality report in `import_quality` replacing the region's row, refuses one over 256 KB (`qualityStored: false`) and still finishes, leaves the region's row when none is given, and drops removed candidates' line fits; add `SegmentCandidatesTest` cases (Draper dataset recorded, kept after restaging; report stored, replaced, kept when absent, refused when too large) and verify they pass

## 3. Line fit

- [ ] 3.1 The matcher records `fit_m` (median distance in whole metres from the track's points within each pass to the line) on each effort on an importer segment and each candidate ride, and nothing on other segments; add a pure test for the median and rounding (the spec's 2.4 m → 2 m) and verify it passes
- [ ] 3.2 Line fits: every path that drops efforts (`rewriteEfforts`) or candidate riders (a new `deleteCandidateRiders`, used by `dropSegmentUse`, `replaceCandidateRiders`, restaging and finish) deletes the touched lines' `segment_line_fits` rows and marks them in `line_fit_refits`; writing efforts or rides marks their lines; each matcher round refits marked lines: the median of each distinct athlete's median, kept only from `SEGMENT_ACTIVE_ATHLETES` athletes, with the line's dataset (`segment_datasets` by record key or candidate id, else `osm` or `agency` by source)
- [ ] 3.3 Add `TrailDataQualityTest` end to end over the indexer and matcher: the spec's five athletes (fit 3 m), two athletes (no fit), one athlete riding 40 times (counted once), matching turned off and an activity deleted (fit dropped), a candidate's fit, an athlete's own segment (no fit), and no served view (segment, effort, activity) holding a distance; verify they pass

## 4. Quality job

- [ ] 4.1 A `quality` job kind on the segment queue, queued by the hourly status pass when `dataset_quality` is a day old or empty, and by operators: it refits every line, then writes each dataset's fit (median of its lines' fits), fitted and unfitted line counts (its live published segments and its staged candidates not yet published), and per detail its correction rate (segments serving the detail from the importer, and those whose adopted community value differs), replacing `dataset_quality`; add tests for the spec's Draper fit, no fitted line, dog rule overturned and confirmed value scenarios and verify they pass

## 5. Importer reports

- [ ] 5.1 `extract` names each candidate's dataset (`osm`, `usfs`, `nps`, `blm` or the mapping id) in the candidates file and `stage` sends it; bump `IMPORTER_VERSION` and regenerate the expected-candidates fixtures
- [ ] 5.2 Completeness and freshness: per dataset, features read and how many give each detail; the layer's last edit date from `<dataset file dir>/<id>.meta.json` (`editingInfo.lastEditDate`, written by `segment-fetch.sh` for ArcGIS layers), the median of a mapping's `editDate` field, and for OSM the median timestamp of its trail ways (read from the `.osm.pbf`); add `DatasetMapping.editDate` with its file check; add tests (Draper surface 171 of 180, layer edit date, unknown, OSM median) and verify they pass
- [ ] 5.3 Line sanity: per dataset, lines over 500 m with fewer than 10 points per km, lines turning back over 150° between points under 20 m apart, and line ends 1 to 10 m from another trail line of any dataset they don't join; add tests for the spike and missed junction scenarios and verify they pass
- [ ] 5.4 Agreement: `SharedTread` records, per agency dataset and detail both sides give, the shared metres and those where the OSM and dataset values agree; add tests for the spec's agree/disagree and one-sided scenarios and verify they pass
- [ ] 5.5 `extract` writes `<out>-quality.json` and logs one summary line per dataset; `stage` reads it when present and sends it with the finish, printing whether the AppView stored it; add `ExtractTest`/`StageTest` cases (Utah-style run writes four sections, report sent, older file without a report) and verify `:server-segment-importer:test` passes

## 6. Admin site

- [ ] 6.1 Design the Datasets view with `impeccable:impeccable` against the admin site's existing pages and `admin.css`
- [ ] 6.2 Build it: a Datasets section on the Segments page (`segments/datasets`) with one row per dataset (fit with fitted/unfitted lines or "No fit yet", correction rates with their segment counts, and per region from the latest report: agreement, completeness, freshness, suspect lines and the report's date), each opening its worst-fitting published segments served to signed-out viewers (`segments/datasets/worst?dataset=`, 50 a page, linking to each segment page), and an operator action to recompute quality now; all reads in `SegmentAdminQueries`; add the pages to `AdminPrivacyTest` and tests for the Draper row, no fit yet, worst first and withheld segment; verify they pass
- [ ] 6.3 Check the view in a browser with fixture data and run impeccable's critique on screenshots; fix what it finds

## 7. Docs and wrap-up

- [ ] 7.1 Update `.agents/rules/appview.md` (line fit, `line_fit_refits`, the `quality` job, `segment_datasets`, `import_quality`), `CLAUDE.md`'s data-flow paragraph, `server/segment-importer/README.md` (quality report, `editDate`, meta files) and the change's notes on the backfill (operators rematch importer segments' tracks from the Queues page)
- [ ] 7.2 Run `:server-appview:test`, `:server-segment-importer:test`, `:core-lexicon:jvmTest` and the modules' ktfmt/detekt; run `lexicon-auditor` on the changed NSIDs and fix mismatches; verify the change and archive it
