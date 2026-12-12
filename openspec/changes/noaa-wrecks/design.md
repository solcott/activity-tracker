# Design

## Context

Dive sites come into the importer's sites file from `extract-sites`, which already merges a second, agency source: USGS GNIS summits (`Gnis.kt`), read from a downloaded file, kept only where no OSM summit is within 100 m, then published by `publish-sites` through `importer.checkSites` (50 m for kind dive). NOAA wrecks follow the same path.

Research for the proposal's first question (December 2026):

- **AWOIS is retired.** Coast Survey's wrecks page says it no longer updates AWOIS and points to ENC Direct. The combined `public_wrecks/Wrecks_And_Obstructions` service answers "not started", MarineCadastre's 2023 synthesis zip is gone (404) and its OceanReports service is not found.
- **ENC Direct is live.** `encdirect.noaa.gov/arcgis/rest/services/encdirect/enc_<band>/MapServer` has a `<Band>.Wreck_point` layer per scale band (overview has none; general, coastal, approach, harbour do), with S-57 attributes `OBJL` (159 = wreck), `OBJNAM`, `INFORM`, `CATWRK`, `VALSOU` (least depth, m), `WATLEV`, `DSNM`. It supports box queries, `f=geojson`, pagination and 1,000 records a page. NOAA chart data is a US government work, in the public domain.
- **Few names.** About 170 of ~17,400 wreck points across the four bands have `OBJNAM`; about 600 more have a note (`INFORM`), some naming the vessel ("F/V Pacific Knight"). No layer exposes `QUAPOS` (position quality).

The user chose ENC Direct, with names widened to notes and radius from scale band; a near-name wreck is reported, not published; the depth limit is per region.

## Goals / Non-Goals

**Goals:**
- One NOAA reader and filter pass, pure and unit-tested, inside `extract-sites`.
- A fetch that needs only curl and jq and only runs on `--wrecks`.

**Non-Goals:**
- A wreck subtype on the record (wrecks are kind `dive`; the radius carries the uncertainty).
- Wreck areas, obstructions, AWOIS archives, or wrecks outside a preset's box.
- Publishing anything in this change's verification: fixtures and local tests only.

## Decisions

1. **Fetch (`scripts/noaa-wrecks-fetch.sh <west south east north> <out>`, run by `segment-fetch.sh --wrecks`).** A script of its own, so it can be run and checked on a small box without the OSM download. For each band (harbour, approach, coastal, general) the script finds the `*.Wreck_point` layer id by name from `layers?f=json` (ids differ per band and may change), then pages `query` with `where=OBJNAM IS NOT NULL OR INFORM IS NOT NULL` (the server drops the unnamed ~95%), the preset's box (`SITES_BBOX`, else `BBOX`), `outSR=4326`, `orderByFields=OBJECTID`, `f=geojson`, and writes each feature with `properties.band` set, as one GeoJSON text sequence `noaa-wrecks.geojsonl`. Fetched every run, as agency trails are: the service gives no modified date. Alternative: ogr2ogr's ESRIJSON driver, as mapped datasets use; rejected because it doesn't let us tag the band and needs GDAL for a sites-only run.
2. **Reader (`NoaaWrecks.kt`).** `readNoaaWrecks(lines)` parses each feature into a `NoaaWreck(objl, name, note, depth, waterLevel, band, at)`; a line that isn't a point feature is skipped. `noaaWreckSites(wrecks, maxDepthM)` applies the filters in the spec's order, names, then merges bands; `noaaWrecksBesides(sites, osmDives)` splits them into kept and near-name review rows. Kept separate from the reader so tests drive each rule on in-memory wrecks.
3. **Names.** `OBJNAM` trimmed, a `Wreck "X"` wrapper unwrapped; else the first vessel prefix match in `INFORM`'s first 40 characters, `F\V` read as `F/V`, followed by up to four words that start with a capital or digit. All-capital names are title-cased with the prefix kept. Generic names and names with fewer than three letters or digits are dropped. Notes like "Sunken barge" or "Reported" never qualify, since they name no vessel.
4. **Radius by band, merge by band.** 100/150/300/500 m for harbour/approach/coastal/general: the coarser the chart, the less precisely a point is placed. Points whose names agree (`NameAgreement`) within 2 km are one wreck; the most detailed band's point wins, ties broken by the smaller position key, so the result doesn't depend on fetch order.
5. **Ids.** `noaa-<lat×1e5>_<lon×1e5>` of the kept point: record-key safe, independent of `OBJECTID` (which isn't stable across chart loads) and of the name. A re-charted position gives a new id; `publish-sites` then finds the importer's earlier site within 50 m and publishes nothing new.
6. **OSM first, then near-name review.** Against the extract's OSM dive sites (a grid, like `gnisSummitsBesides`): within 50 m → dropped; within 2 km with agreeing names → dropped and reported. Names agree through `NameAgreement` with a wreck word list (`GenericWords.WRECKS`: vessel prefixes, "wreck", "shipwreck", "of the", "the"). The report is a TSV beside the sites file (`<out minus .ndjson>-wreck-review.tsv`), written only when wrecks were read, and its row count is printed.
7. **CLI.** `extract-sites … --wrecks <noaa-wrecks.geojsonl> [--wrecks-max-depth <m>]`; `--wrecks-max-depth` needs `--wrecks`. `segment-import.sh --wrecks` needs `--sites` or `--sites-only` and a preset, passes `--wrecks` to `segment-fetch.sh`, and the preset's `WRECKS_MAX_DEPTH` to extract.

## Risks / Trade-offs

- [Few wrecks get in: a few hundred nationally] → Expected; the change is cheap and the reader is ready if NOAA republishes a named wreck set.
- [Note-derived names can be wrong ("F/V Captain K" for a note about a different boat)] → Only a vessel-prefixed name near the start counts; the near-name report and athletes' renames catch the rest.
- [Band merge could join two different wrecks of one name within 2 km] → Rare for named vessels; the cost is one site instead of two.
- [Layer ids or field names change] → Ids are looked up by layer name; the reader fails loudly on a feature without `OBJL`, and the fetch warns on zero features.
- [ENC Direct outage answers with an error page] → `curl -f` and a jq parse fail the fetch before anything is written over the last good file.
