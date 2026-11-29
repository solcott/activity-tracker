# Tasks

## 1. Data checks

- [x] 1.1 Read both datasets' metadata live on data.colorado.gov (`/api/views/<id>.json`) and record their licence, attribution, columns, geometry column and value counts in design.md. Verify: Jefferson County states "Public Domain" and "Jefferson County"; Denver states the Open Data Commons Attribution License and "City and county of Denver"; CPW's `qqnv-7jrr` is an `href` with no columns.

## 2. Importer: Socrata services and mapped width

- [x] 2.1 `DatasetMapping.Service`: optional `url`, `host` and `dataset`; `problem()` refuses an unknown type, an ArcGIS service without a URL, and a Socrata one without a hostname or a four-by-four dataset id. Verify: `DatasetMappingTest` cases for a Socrata service, a missing host, a malformed id and an unknown type.
- [x] 2.2 `AttributeField.unit` (`m`, `cm`, `ft`), allowed only on the new free-text `width` attribute; `MappedRules.facts` gives `widthCm` through `FactValues.widthCm`. Verify: `DatasetMappingTest` refuses a unit on `surface` and an unknown unit; a `MappedRulesTest` or Colorado test reads `12.0` ft as 366 cm and a blank as none.

## 3. Mappings, fixtures and tests

- [x] 3.1 `scripts/segment-datasets/us-co-jeffco-open-space.json` and `us-co-denver-trails.json` as design.md says. Verify: `jq . <file>` parses both, and `DatasetMappingTest` reads both clean.
- [x] 3.2 Fixtures `src/test/resources/jeffco-trails.geojsonl` and `denver-trails.geojsonl` in Socrata's GeoJSON form (string properties, MultiLineStrings), with every `user_type` and `trail_diff`, Denver's kept classes, each surface, a width, a blank width, each jurisdiction, and the Sleepy S and Trading Post trails. Verify: every line parses with `jq -c .`.
- [x] 3.3 `ColoradoDatasetsTest` over the repository's mappings and the fixtures: groups and closures per `user_type`, difficulty, Denver's groups, surfaces, width and operator, keys named `<id>:<key>`, licence and attribution, and no unmatched values. Verify: `./gradlew :server-segment-importer:test` passes.

## 4. Fetch, probe and preset

- [x] 4.1 `scripts/segment-fetch.sh`: accept `socrata` services; read the metadata, refuse a link-only asset with "has no features", find the line column, page the GeoJSON resource endpoint by `:id` (`SOCRATA_PAGE_SIZE`, default 1000) with the mapping's filter and the box, and write GeoJSONSeq moved into place when complete. Verify: shellcheck and shfmt clean (`./gradlew lintNonKotlin`).
- [x] 4.2 `scripts/segment-dataset-probe.sh <host> <dataset-id>` (or a Socrata URL): name, geometry column, rows, update date, columns with types, distinct values for small text columns, licence and attribution; a link-only asset said so. Verify: lint clean.
- [x] 4.3 `scripts/segment-regions/us-colorado.conf`, with the comment on COTREX, CPW's State Parks link and internal-use layers. Verify: `bash -n`.
- [x] 4.4 `server/segment-importer/README.md`: Socrata services, the width attribute, the Colorado datasets and what stays out.

## 5. Hand checks against the live datasets

- [x] 5.1 Run the dataset part of the fetch for `us-colorado` (both datasets) and compare counts with SoQL `count(*)` for the same filter and box; repeat Denver with `SOCRATA_PAGE_SIZE=100` and check no `globalid` repeats. Verify: Jefferson County 987 lines, Denver 693, identical with paging.
- [x] 5.2 Fetch with a temporary mapping naming `qqnv-7jrr`, and with one naming the licence `none`. Verify: the first stops with "has no features" and leaves no file, the second refuses before downloading.
- [x] 5.3 Probe both datasets and `qqnv-7jrr`. Verify: Denver's `surface_ty` values, 7,690 rows and the ODC-By licence print; CPW's is reported as a link.
- [x] 5.4 Extract the fetched Colorado datasets with a small OSM cut (or the test OSM fixture) to see the mappings read live data with no unexpected unmatched values.

## 6. Close

- [x] 6.1 `./gradlew :server-segment-importer:test` and `lintNonKotlin` pass; ktfmt and detekt clean on the importer.
- [x] 6.2 Verify the change, sync its specs and archive it.
