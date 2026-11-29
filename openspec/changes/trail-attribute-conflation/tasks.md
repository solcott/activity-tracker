# Tasks

## 1. Precedence merge

- [x] 1.1 Add per-detail sources to `WayFacts` (`detailSources`, `sourceOf(detail)`) and make `TrailAttributeCombiner`'s `sources` read them; verify existing `TrailAttributeCombinerTest` still passes
- [x] 1.2 Add `SharedTread.merge(osm, agency)` with the `AGENCY_FIRST`/`OSM_FIRST` table per `TrailDetail` (season taken whole, a marked hook for `difficulty`); verify `SharedTreadTest` covers dog (dataset wins), surface (OSM wins), trail class gap filled, season whole, and per-field sources

## 2. Shared-tread index and runs

- [x] 2.1 Build `SharedTread(data)`: cell indexes of agency ways and of OSM ways not excluded (roads, steps) and not lifts, built lazily once per extract; per trail, pieces of each edge at most 5 m long, each sample's nearest other-source way within 15 m (ties by lower id), runs under 50 m dropped; verify `SharedTreadTest` for a long overlap, a 30 m crossing, and a parallel line 25 m away
- [x] 2.2 Give each stretch on a run `merge(own, lent)` and keep the rest as its own facts, lengths summing to the edge's; verify a test that the stretches' metres equal the line's

## 3. Candidates and paths

- [x] 3.1 Feed `CandidateCutter.attributesOf` the shared-tread stretches (pieces computed once per trail) and pass one `SharedTread` from `extract` through `candidatesOf` and `pathsOf`, logging the trail metres shared per dataset; verify a test where an OSM candidate along a Draper line gets `dog: leashed` with source `local`, and the Draper candidate gets the OSM way's MTB scale with source `osm`
- [x] 3.2 Feed `TrailPaths.attributesOf` the same stretches per way (the trail giving the way's longest run), and remove `folded`'s fill-in from the covered agency path and the now unused `filledFrom`; verify `PathsTest` for "Land manager's dog rule over OSM's" and "OSM path filled in from agency"
- [x] 3.3 Bump `IMPORTER_VERSION` and `PATHS_VERSION`, regenerate `expected-candidates*.ndjson` with `UPDATE_EXPECTED=1`, and check the diff changes only `trail` on overlapping lines (Lone Peak Summit and the OSM ways under it); verify `ExtractTest` passes
- [x] 3.4 Update `server/segment-importer/README.md` (trail attributes: shared tread and precedence; file versions); verify it no longer says an OSM path fills in only what it lacks

## 4. Verification

- [x] 4.1 Run `:server-segment-importer:test` and confirm it passes
