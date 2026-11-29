# Design

## Context

See proposal.md for why. Today:
- A mapping file's `service` is `{type, url, where}`. The fetch script refuses any type but `arcgis` and hands the layer's query URL to `ogr2ogr`, which pages through it. The importer parses `service` (its JSON reader refuses unknown keys) but never reads or checks it.
- `AgencyReader` reads any GeoJSONSeq, LineString or MultiLineString, with string or number properties, so the importer needs nothing new to read a Socrata dataset once it is GeoJSONSeq.
- A mapping's attributes are surface, difficulty, dog, horse, wheelchair, operator and website. Width comes only from OSM (`width`) and the Forest Service (tread width), through `WayFacts.widthCm`, which `SharedTread` already merges.

What the two datasets hold, checked live on data.colorado.gov on 2026-11-28:

**Jefferson County, `3ka2-m6zm`** ("Open Space Trails in Jefferson County 2020"): licence "Public Domain" (`PUBLIC_DOMAIN`), attribution "Jefferson County", rows last updated 2021-03-31, update frequency "Never". 987 rows, geometry column `the_geom` (multiline). Columns `objectid`, `trail_name`, `park_name`, `mileage`, `trail_diff`, `user_type`, `shape__len`. 194 rows have no `trail_name`.

| `user_type` | Least | More | Most |
|---|---|---|---|
| Multi Use | 601 | 221 | 45 |
| Hiker Only | 59 | 8 | 4 |
| No Bikes | 34 | 12 | |
| Bikes Only | | | 3 |

**Denver, `hmjx-udkf`** ("City of Denver Trails and Sidewalks"): licence "Open Data Commons Attribution License" (`ODC_BY`, opendatacommons.org/licenses/by/1.0), attribution "City and county of Denver", updated monthly from Denver's ArcGIS hub. 7,690 rows, geometry column `geometry` (multiline), key `globalid`.

| `type_class` | rows | unnamed |
|---|---|---|
| Park Circulation | 5,432 | 5,168 |
| Right of Way Walk | 1,426 | 1,421 |
| Minor | 293 | 1 |
| Regional | 151 | 0 |
| Neighborhood | 139 | 19 |
| Mountain | 129 | 14 |
| Access/Ramp | 104 | |
| Minor Trail | 15 | |
| (blank) | 1 | 1 |

`surface_ty`: Concrete 6,220, Crusher Fines 829, Asphalt 438, Natural Surface 144, Stone 21, Gravel 11, Brick 7, Wood Decking 5, Porous Concrete 3, Decking 2, blank 10. `width_ft` is feet as text ("10.0"), blank on 2,056 rows. `jurisdicti`: City & County of Denver 7,548, Jefferson County 117 (Red Rocks and other Mountain Parks), Clear Creek County 7, Douglas County 5, Outside Denver 13. `primary_us` is blank but for 3 running tracks.

**CPW's "Trails in Colorado State Parks", `qqnv-7jrr`**: `viewType` `href`, no columns; its resource endpoint answers an error rather than rows.

## Goals / Non-Goals

**Goals:**
- A Socrata dataset is one mapping file, like an ArcGIS layer, with the same licence gate, box and filter.
- The fetch's output stays GeoJSONSeq in WGS 84, so the importer's reading doesn't change.
- Jefferson County's and Denver's trails import with their uses, closures, difficulty, surface, width and operator.

**Non-Goals:**
- Other portal types (CKAN, WFS, plain downloads).
- COTREX, until CPW states a licence.
- Denver's sidewalks, park circulation paths and ramps.

## Decisions

### The service names a Socrata portal by host and dataset id
```json
"service": {"type": "socrata", "host": "data.colorado.gov", "dataset": "3ka2-m6zm", "where": "trail_name IS NOT NULL"}
```
- `DatasetMapping.Service` gains optional `host` and `dataset`, and `url` becomes optional. `problem()` now checks the service when one is given: `arcgis` needs a `url`, `socrata` a `host` (a hostname) and a `dataset` (Socrata's four-by-four id, `xxxx-xxxx`), and any other type is refused. The fetch script checks the same, so a typo fails before anything downloads.
- `where` is SoQL for Socrata, as it is SQL for ArcGIS: each portal's own filter language, passed through.
- The geometry column isn't written in the mapping. The fetch reads the dataset's metadata (`/api/views/<id>.json`) and takes its first line or multiline column. That same read tells a link-only asset (`viewType` not `tabular`, or no line column) from a dataset, so the fetch stops on it with "has no features" before asking for rows.
- Rejected:
  - A full resource URL in `url`: the fetch needs the host and id apart anyway (metadata and resource endpoints), and the spec names them that way.
  - Writing the geometry column in the mapping: one more field to get wrong, and the metadata read is needed for the link-only check regardless.

### Fetch: the GeoJSON resource endpoint, paged by `:id`
For each page the fetch asks `https://<host>/resource/<id>.geojson` with:
- `$where=(<mapping where>) AND intersects(<geometry>, 'POLYGON((w s, e s, e n, w n, w s))')`: features touching the box, as ArcGIS's envelope query keeps them;
- `$order=:id`, Socrata's row id, so pages are a fixed order and no row comes twice or is skipped;
- `$limit` (`SOCRATA_PAGE_SIZE`, default 1,000) and `$offset`.

It appends `jq -c '.features[]'` of each page to the `.part` file and stops at the first short page. Socrata serves GeoJSON in WGS 84, so no `ogr2ogr` step is needed; the file is moved into place only when every page has come in, as with the other inputs. `curl -f` and `pipefail` make any failed page fail the fetch.
- Rejected: `ogr2ogr` on the GeoJSON URL. GDAL's GeoJSON driver doesn't page Socrata, so a dataset over one page would come in cut short.

### Probe: `segment-dataset-probe.sh <host> <dataset-id>`
Given two arguments (or a Socrata URL holding a host and a four-by-four id), the probe reads the metadata and prints the dataset's name, type, geometry column, row count (`SELECT count(*)`), last update, each column with its type, and, for each text column with at most 20 distinct values, those values with counts. Then its licence name and terms link, attribution and attribution link. A link-only asset is reported as such, with no rows to describe. The ArcGIS form is unchanged.

### Mappings take a width
Denver's `width_ft` is the one width a mapped dataset gives so far, so `width` joins the mapping's attributes as a field read as written, in a unit the attribute names: `{"field": "width_ft", "unit": "ft"}`. `AttributeField` gains an optional `unit` (`m`, `cm` or `ft`; metres when absent), allowed only on `width`. `MappedRules.facts` reads the value with the unit through `FactValues.widthCm`, the same parser OSM's `width` uses, so a blank or non-number gives nothing. `TrailAttributeCombiner` and `SharedTread` already combine and merge `widthCm`, OSM's value first where both give one.
- Rejected: a values table from each width to text such as `10'`. Widths are numbers, not a vocabulary, and new ones would show as unmatched values.

### Jefferson County's mapping
- Key `objectid`, name `trail_name`, licence `public-domain`, attribution "Jefferson County". No filter: unnamed rows still close trails along them.
- `open`: `ride` by Multi Use or Bikes Only; `run` and `hike` by Multi Use, Hiker Only or No Bikes.
- `closed`: `ride` by Hiker Only or No Bikes; `run` and `hike` by Bikes Only.
- `difficulty` from `trail_diff` for every group: Least Difficult `easy`, More Difficult `moderate`, Most Difficult `difficult`. The county's three-step scale is the ski-area-style green/blue/black, which tops out at `difficult`; `very_difficult` isn't used.
- No operator: the rows don't name one, and the attribution already credits the county.

### Denver's mapping
- Key `globalid`, name `trail_name`, licence `ODC-By-1.0`, attribution "City and County of Denver" (the portal writes "City and county of Denver"; the credit uses the city's own capitalisation).
- Filter: `trail_name IS NOT NULL AND trail_name != '' AND type_class IN ('Regional', 'Mountain', 'Minor', 'Minor Trail', 'Neighborhood')`, 693 rows statewide. Sidewalks (Right of Way Walk), Park Circulation and Access/Ramp rows never leave the portal, and Denver closes nothing, so unnamed rows have no use here.
- `Minor` is kept beside `Minor Trail`. The proposal named only `Minor Trail`, but 293 `Minor` rows are named greenway trails (Goldsmith Gulch, Weir Gulch, Westerly Creek) against 15 `Minor Trail` ones: the same class under two spellings.
- `open`: `ride`, `run` and `hike` by Regional; `run` and `hike` by Mountain, Minor, Minor Trail and Neighborhood. No `closed`: nothing in the data says bikes are banned, and OSM's own access tags still decide.
- `surface` from `surface_ty`: Concrete, Asphalt, Porous Concrete and Brick `paved`; Crusher Fines `compacted`; Gravel `gravel`; Natural Surface `dirt`; Stone `rock`; Wood Decking and Decking `wood`.
- `width` from `width_ft` in feet.
- `operator` from `jurisdicti`: City & County of Denver as "City and County of Denver", and Jefferson, Clear Creek and Douglas County as written. "Outside Denver" (13 rows) isn't listed, so it gives no operator, and each run reports it as unmatched.

### `us-colorado` preset
`GEOFABRIK=north-america/us/colorado/colorado` (the same folder form as Utah's and Vermont's), `BBOX="-109.06 36.99 -102.04 41.00"`, `AGENCIES="usfs nps blm"`, `DATASETS="us-co-jeffco-open-space us-co-denver-trails"`, `REGION_LANG=en`. Its comment says why COTREX, CPW's State Parks link and layers published for internal use (Wisconsin DNR, Idaho IDPR) aren't listed.

### Testing
- `DatasetMappingTest`: Socrata services read and checked (missing host or dataset, a malformed id, an unknown type), the unit only on width, and the repository's two Colorado mappings read clean.
- `ColoradoDatasetsTest`, over hand-written fixtures with the datasets' real field names and values (`jeffco-trails.geojsonl`, `denver-trails.geojsonl`, as Socrata writes them: string properties, MultiLineStrings), through the repository's own mapping files: each `user_type`'s groups and closures, the difficulty table, Denver's classes, surfaces, width and operator, keys, and that no value in the fixtures is reported unmatched.
- The fetch and probe are checked by hand against both live datasets (task 5), including a run with `SOCRATA_PAGE_SIZE=100` so Denver's 693 rows span seven pages.

## Risks / Trade-offs

- **Jefferson County's lines date from 2020.** They may lag reroutes. OSM's lines still lead where both exist, and dedup and closures work on the lines as given.
- **Socrata's `:id` order and offset paging.** If the dataset is republished mid-fetch, pages could shift. The fetch takes seconds for these sizes, and a re-run fixes it.
- **Denver closes nothing.** A Mountain trail where bikes are banned (some Red Rocks trails) keeps an OSM ride candidate unless OSM tags it.
- **Rebases.** `official-trail-status` and `utah-ugrc-import` also edit `DatasetMapping` (a status field, required values). This change touches only `Service`, `AttributeField.unit` and the width line of `ATTRIBUTES`.
