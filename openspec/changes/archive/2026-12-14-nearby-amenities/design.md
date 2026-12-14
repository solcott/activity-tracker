# Design

## Context

See proposal.md for why. What exists today:

- **The importer** (`server/segment-importer`) reads a region's OSM PBF in passes (`OsmReader`: `read()` for trails, `readDiveSites()` for sites with `keepsNode`/`keepsRelation` predicates). `extract` and `extract --paths` write `build/segment-import/<region>.ndjson` and `<region>-paths.ndjson`; `extract-sites` writes `<region>-sites.ndjson`. Segments and paths become records in the importer's repo through `RepoWriter`'s paced `applyWrites` (a 150,000-segment import is about 1,500 commits). Boundary datasets take a second road: `stage-boundaries` sends them straight into an AppView table with `importer.putBoundaries` / `finishBoundaries` (`BoundaryCandidateStore`), keyed by dataset and revision, so `finish` drops what an earlier run had and this run didn't. Only the configured `SEGMENT_IMPORTER_DID` may call those procedures, with service auth.
- **The AppView** has no PostGIS: points are `lat_e7`/`lng_e7` integers, lines are boxed (`BoxedLineTable`) and indexed on the 0.01° grid of `SegmentCells` (`segment_cells`, `site_cells`). Line math is in `core/location`'s `SegmentGeometry` (`nearestAlong`, `distanceToLineMeters`, `pointAlong`), already used for crags near a track (`CragDwell`) and segments along a path (`PathProfiles`). H2 runs the tests, so SQL stays portable.
- **The pages.** The trail page (`PathUi.kt`, iOS `PathPage`) draws `SegmentsMap` with one marker (the profile's scrub point); the segment page (`SegmentUi.kt`, iOS `SegmentPage`) and every site page (`SiteUi.kt`, iOS `SitePage`: dive sites, summits, passes, crags) draw `ActivityMap` with ends, gaps and the line arrow. Lists of places are `PlaceRow` (Compose and iOS) with a trailing value over unit (`MapBrowseTexts.awayParts`). Club events already build a directions link from a point (`ClubEventScreens`, Google Maps' `dir` URL). Map browse (`MapBrowse`, `MapBrowseLayout`, iOS `MapBrowse.swift`) loads rows per viewport up to a 1° box and has no point marks.

The design round picked A on all seven choices (`.impeccable/mocks/decision/nearby-amenities-details.html`); its contract is the place pages' surface brief, "Amenities round" (`.impeccable/surfaces/activitytracker-app-segment-segmentui-kt-place-pages.md`). The user also chose AppView reference data for storage, re-import as the way amenities stay fresh, and no athlete reports of a dry source in this change.

## Goals / Non-Goals

**Goals:**
- One amenity table the importer fills per region, with the kinds open to more (whitewater access next).
- Amenities along any line (a path, a segment) with distance along it and off it, and near any site, by query.
- The "Along the way" and "Nearby" cards, the map discs, selection with Directions, and street-zoom discs on browse, in Compose and SwiftUI.

**Non-Goals:**
- Amenity records in any repo, athlete-created or edited amenities, visits, regulars, boards or names voting.
- Reports about an amenity ("no water here"), and moderation of amenities beyond re-importing; a wrong one is fixed in OSM.
- Amenities on the activity page, in search, or along a recorded route.
- Whitewater put-ins, take-outs and portages themselves: `whitewater-sections` adds their kinds and rule.
- Opening hours parsed into "open now": the OSM string is shown as written.

## Decisions

### Reference data in the AppView, not records
The importer sends amenities with two new procedures, `importer.putAmenities` (a batch of up to 500 for a dataset and revision) and `importer.finishAmenities` (drop the dataset's amenities of other revisions), the boundary procedures' shape and guard (`NotImporter`). The dataset is the region (`osm-us-utah`), the revision the run's id.
- *Why:* a region holds tens of thousands of amenities (parking alone is millions worldwide); as records they'd be thousands of paced commits per region and a Jetstream tail for data nobody owns or edits. Boundaries already prove the road, and the data is public OSM, so nothing about it needs a repo's portability.
- *Alternative:* `feed.amenity` records in the importer's repo, indexed like sites. Rejected for volume and because replacement on re-import would be a delete per vanished point.
- *Trade-off:* the AppView's amenities can't be rebuilt from repos (repo reindex won't restore them). Re-running the region's `stage-amenities` does; the runbook says so.

### One table, a cell column, and an open kind
Flyway adds `amenities` at the next free version: `dataset`, `revision`, `osm_key` (`n123`, `w456`), `kind`, `name`, `lat_e7`, `lng_e7`, `cell` (its `SegmentCells.cellOf`), `details` (the known tags as JSON text), `source`, `license`, `imported_at`; unique on (`dataset`, `osm_key`, `kind`), indexed on `cell` and on (`lat_e7`, `lng_e7`). A key appearing in two regions' extracts is stored twice and served once (dedup by `osm_key` and `kind` at read).
- `kind` is the open enum `feed.defs#amenityKind`: `trailhead`, `parking`, `drinkingWater`, `toilets`, `shelter`, `hut`, `viewpoint`, `waterfall`, `bikeRepair`, `slipway`, `diveCentre`. `putAmenities` rejects a kind the AppView doesn't know (returned in `rejected`, like a bad boundary), and clients skip one they don't, so `whitewater-sections` adds `putIn`, `egress` and `portage` as known values with its own rule and nothing here changes shape.
- `details` holds `feed.defs#amenityDetails`: `hut` type (`alpine`, `wilderness`), `seasonal` (OSM's value as written, such as `summer` or `May-Oct`), `openingHours` (as written), `fee` (boolean), `water` (open `amenityWater`: `yes`, `treated`, `untreated`, `conditional`), `capacity` (parking spaces), `website`, `phone`. Strings are clamped to the lexicon's lengths.

### Extraction near what the region imported
A new `extract-amenities <region>` reads the PBF once more for nodes, ways and relations matching the amenity rules (`AmenityTags`, beside `DiveSiteTags` in `OsmData.kt`), takes a way's or relation's centroid (`siteCentroid`), and keeps an amenity only when it's useful to something the region imports, read from the region's `<region>.ndjson`, `-paths.ndjson` and `-sites.ndjson`:
- within 500 m of an extracted segment candidate or path line (lines indexed by cell, as `NearBox` does);
- `parking` only within 300 m of a line's end or of a `trailhead`, or within a site's reach for parking, since car parks line every street;
- anything within a site's reach for its kind: dive centres and slipways within 20 km of a dive site and parking within 500 m of it; trailheads, parking, water, toilets, shelters and huts within 3 km of a summit, pass or crag.

The rules (tags to kind):
- `highway=trailhead` → trailhead;
- `amenity=parking` (not `access=private`, `parking=underground`) → parking;
- `amenity=drinking_water`, `amenity=water_point`, and `natural=spring` with `drinking_water` other than `no` → drinkingWater;
- `amenity=toilets` (not `access=private`) → toilets;
- `amenity=shelter` (not `shelter_type=public_transport`) → shelter;
- `tourism=alpine_hut` / `wilderness_hut` → hut with its type;
- `tourism=viewpoint` → viewpoint;
- `waterway=waterfall` → waterfall;
- `amenity=bicycle_repair_station` → bikeRepair;
- `leisure=slipway` → slipway;
- `amenity=dive_centre` and `shop=scuba_diving` → diveCentre.

Checked against the OSM wiki and Geofabrik's extracts of Utah (mountain) and Hawaii (coastal) on 2026-12-13 (`osmium tags-filter`, nodes, ways and relations; before the import's nearness rules). Every kind has hits in both:

| Rule | Utah | Hawaii |
|---|---|---|
| `highway=trailhead` | 844 | 30 |
| `amenity=parking` | 23,641 | 6,678 |
| `amenity=drinking_water` | 621 | 158 |
| `amenity=water_point` | 24 | 2 |
| `natural=spring` (tagged `drinking_water`) | 4,461 (50) | 117 (0) |
| `amenity=toilets` | 2,887 | 896 |
| `amenity=shelter` (`public_transport`) | 3,752 (474) | 574 (137) |
| `tourism=alpine_hut` / `wilderness_hut` | 3 / 89 | 9 / 9 |
| `tourism=viewpoint` | 910 | 286 |
| `waterway=waterfall` (`natural=waterfall`: 0) | 561 | 327 |
| `amenity=bicycle_repair_station` | 124 | 5 |
| `leisure=slipway` (`leisure`/`amenity=boat_launch`: 0) | 301 | 58 |
| `amenity=dive_centre` / `shop=scuba_diving` | 3 / 5 | 8 / 20 |

Two rules changed from the list above after the counts:
- A spring is drinking water only when its `drinking_water` is `yes`, `treated`, `untreated` or `conditional`: almost no spring carries the tag (50 of 4,461 in Utah, 32 of those `no`), and an untagged spring isn't known to be water anyone should drink.
- A shelter also leaves out the `shelter_type`s that are structures rather than shelters: `parking`, `parking_canopy`, `bicycle_parking`, `drive`, `drive_through`, `fuel_station`, `mail` and `roller_coaster`.

Also from the OSM wiki: `amenity=drinking_water` and `water_point` tagged `drinking_water=no` aren't drinking water; parking and toilets leave out `access=no` as well as `private`; a fee given as an amount above zero counts as a fee (the sites' rule); a website without a scheme gets `https://`. The commands take files, as the importer's others do: `extract-amenities <file.osm.pbf> --region <id>` and `stage-amenities <region>-amenities.ndjson`.

It writes `<region>-amenities.ndjson`; `stage-amenities <region>` sends it in batches and finishes the run. `scripts/segment-import.sh --all` runs both after `extract-sites`. The rule table is data the whitewater change extends (`whitewater=put_in`, `egress`, `put_in;egress`, `portage`).
- *Alternative:* keep every amenity in the extract and filter at query time. Rejected: parking and toilets would swamp the table with city data no place page shows.
- *Trade-off:* an athlete-created segment far from any imported line finds no amenities until a region import covers it. Most segments lie on imported trails and roads.

### Along a line, near a site: one query each, computed on read
- `feed.getPlaceAmenities` takes `subject` (the at-uri of a path, segment or site). For a line it reads the amenities in the cells `SegmentCells.cellsOf(line, 300 m)` covers, then keeps those within 150 m of the line (300 m of an end for trailheads and parking), each with `along` (metres from the start to its nearest point, `nearestAlong`) and `off` (metres from the line), ordered by `along`; a segment measures in its own direction. For a site it reads the box of its reach (20 km for dive sites' dive centres and slipways, 500 m for parking at a dive site's entry, 3 km for the trail kinds at summits, passes and crags; a `SiteKind` setting beside its radius), keeps those within reach, each with `away` (metres from the centre), nearest first. At most 200 for a line and 20 for a site.
- `feed.searchAmenities` takes a box and `kinds`, refuses a box wider than 0.05° on either side with an empty list and `tooWide`, and returns at most 300.
- Both return `feed.defs#amenityView`: `key`, `kind`, `name`, `lat`, `lng` (1e-7 degrees), `details`, `importedAt`, and for `getPlaceAmenities` `along`/`off` or `away`.
- Served to whoever may call `getPath`, `getSegment` or `getSite`, including signed out where those are; a subject the caller can't see (a hidden or deleted segment) returns `NotFound`. No viewer state, no blocks or mutes: nothing has an author.
- *Why on read:* a line's amenities change when the line is edited or the import reruns; computing them per request from a cell lookup is a few hundred rows at most, cheaper than keeping a join table current. Responses are cached per subject and revision for an hour.
- *Alternative:* embedding amenities in `pathView`/`segmentView`/`siteView`. Rejected: it would slow the pages' first load for a card below the fold, and every view's tests would grow.

### Clients: one data path, one card, one mark
- **Data:** an `AmenityRepository` in a new `:core-data-amenities` on the same layer as `segments` and `sites` (it depends on `:core-data-base` only, `DomainLayersTest` updated), calling the two queries and mapping to `Amenity` in `:core-model`. The trail, segment and site presenters and `MapBrowse` read it; nothing is written.
- **State:** each page's state gains `amenities: AmenityList?` (`:app-common-api`): rows of kind, name or kind label, muted line, the trailing `ValueParts` ("3.2" over "mi in", Start, End, "6.2" over "mi away"), detail lines, the point and a directions link (the club event's builder moved to `:app-common-api`), plus the shown count and `expanded`. The page's selection gains `Amenity(key)` beside its own (a path's segment selection, a site's nothing), and the map gets `marks` and the selected key. Texts are `AmenityTexts` in `-api`, so iOS gets them through Swift export.
- **Compose:** `AmenityCard` in `:app-common-ui` (place rows with a `BrowseMark.Amenity(kind)` tile, the expanded row's key/value lines and an outlined Directions, Show all, the credit foot), used by `PathUi`, `SegmentUi` and `SiteUi`. The maps (`SegmentsMap`, `ActivityMap`) take `marks: ImmutableList<MapMark>` drawn as a symbol layer with a 24px surface disc and the glyph from zoom 14 (the selected one always), with the `PlacedMarks` fallback in previews and screenshots. Glyphs are Material symbols added to `:ui-resources` (`water_drop`, `wc`, `local_parking`, `hiking`, `roofing`, `cottage`, `visibility`, a waterfall glyph drawn for the set, `handyman`, `sailing`, `scuba_diving`).
- **iOS:** `AmenitySection` in `iosApp/iosApp/Design` over the shared state (system list rows, the expanded lines as a disclosure, Directions opens the link), and MapKit `Annotation`s in `SegmentsMapView` and `RouteMapView` shown while the camera's span is under 0.03°. Glyphs are SF Symbols (`drop.fill`, `toilet.fill`, `parkingsign`, `figure.hiking`, `house.lodge.fill`, `tent.fill`, `binoculars.fill`, `water.waves`, `wrench.adjustable.fill`, `sailboat.fill`, `figure.open.water.swim`) through `AppIcon`.
- **Browse:** `MapBrowse` asks `searchAmenities` when the viewport is under 0.05°, with the screen's kinds (Trails & roads: every kind but diveCentre and slipway; Dive sites: diveCentre and slipway). The discs never enter the rows or the count. Tapping one pins the browse card in its amenity form: the row, its lines and Directions, no Open.

### Credit
OSM data is ODbL: the card's foot is a muted "© OpenStreetMap contributors", and the expanded row adds "From OpenStreetMap, updated Dec 2026" (the import's month).

## Risks / Trade-offs

- [The 1-hour cache shows a removed amenity for an hour after an import] → acceptable for reference data; `finishAmenities` clears the cache for the dataset's cells.
- [A long trail with many water points crowds the card] → five rows then Show all; the map discs carry the rest.
- [OSM coverage is uneven: a trail with no mapped water shows nothing, which reads as "no water"] → no card at all rather than an empty one, and the card's title says "Along the way", never "Water".
- [A segment drawn the opposite way to a path puts the same tap at different distances] → each page measures its own line in its own direction, as the user rides it.
- [Map discs over a dense trailhead] → MapLibre's symbol collision drops overlapping discs except the selected one; MapKit draws at most 60 annotations, nearest the map's centre first.
- [Amenity data lost on an AppView database restore] → the backup covers the table like any other; without it, rerun `stage-amenities` per region (noted in the runbook and the skill).

## Migration Plan

Additive: a table, two importer procedures, two queries, and client cards that show only when the queries return something. Ship the AppView first; clients against an older AppView get `MethodNotImplemented` and show no card. Rollback is dropping the cards; the table can stay.
