---
name: segment-import
description: Import trails, roads, ski pistes, dive sites, summits, passes, climbing crags, surf and swim spots, indoor venues and whitewater river sections (with their USGS gauge mapping files) from OpenStreetMap and agency or city datasets as segments (extract, stage, publish, refine, publish paths, dive sites, handoff), and the amenities near them (trailheads, parking, water, toilets, huts, put-ins, take-outs, portages, rapids and more) as AppView reference data. Use when the user asks to import or refresh a region's segments or dive sites, add a trail dataset, probe an ArcGIS or Socrata layer, or fetch terrain tiles.
---

# Segment and dive-site import

`:server-segment-importer` turns public lines into candidate segments, stages them in the AppView as the importer account
(`SEGMENT_IMPORTER_DID`), and publishes the ridden ones as `feed.segment` records in its repo. For a local run, the importer
account comes from `scripts/dev.sh` (see the `local-stack` skill, "Importing OSM segments"). Agency and city datasets need open
licences only.

## Commands

```bash
./gradlew :server-segment-importer:run --args="extract region.osm.pbf --agency usfs=build/usfs.geojsonl --region us-vermont --out build/us-vermont.ndjson"   # OSM and agency trails -> candidate segments
./gradlew :server-segment-importer:run --args="extract region.osm.pbf --region us-utah --out build/us-utah.ndjson --terrain build/terrain"   # also name two-way trails that climb "(uphill)"/"(downhill)" by terrain tiles
./gradlew :server-segment-importer:run --args="extract region.osm.pbf --dataset scripts/segment-datasets/us-ut-draper.json=build/draper.geojsonl --region us-utah --out build/us-utah.ndjson"   # also a city/county/state layer through its mapping file (segments/trail-datasets; open licences only)
./gradlew :server-segment-importer:run --args="stage build/us-vermont.ndjson"      # upload candidates to the AppView as the importer account
./gradlew :server-segment-importer:run --args="publish --region us-vermont"        # publish ridden candidates as feed.segment records (--all <file>: every one)
./gradlew :server-segment-importer:run --args="refine build/us-vermont.ndjson"     # give published segments their candidates' names and sport groups (nordic pistes once published as ski), and finer lines (same path only)
./gradlew :server-segment-importer:run --args="publish-paths build/us-vermont-paths.ndjson"   # publish the trails, rivers and roads (extract --paths) segments lie on; river paths take their gauges from scripts/river-gauges/<region>.json (--gauges <file> for another)
scripts/segment-import.sh us-vermont vermont-latest.osm.pbf [--agency usfs=<file>]... [--dataset <mapping.json>=<file>]... [--lang en]   # extract, stage, publish, refine and publish paths in one run
scripts/segment-import.sh us-utah --all           # a region with a preset (scripts/segment-regions/): fetch its OSM and agency data, then import and publish all
./gradlew :server-segment-importer:run --args="extract-sites region.osm.pbf --region eg-red-sea --out build/eg-red-sea-sites.ndjson"   # OSM dive sites (kind dive), named peaks/volcanoes (summit) and mountain passes or saddles on a highway (pass), 30 m, with ele in whole metres, OSM climbing crags and boulder fields (crag) with their routes, surf and swim spots (surf, swim) and indoor venues (venue) with their facilities -> sites file; prints the routes kept and the orphans under no crag
./gradlew :server-segment-importer:run --args="extract-sites utah.osm.pbf --region us-utah --out build/us-utah-sites.ndjson --gnis build/segment-import/us-utah/gnis.txt"   # plus USGS GNIS Domestic Names summits no OSM summit is within 100 m of (gnis-<feature id>, agency, CC0-1.0, USGS credit; the file has no elevation)
./gradlew :server-segment-importer:run --args="publish-sites build/eg-red-sea-sites.ndjson"   # publish sites no live site of their kind is within 50 m of as feed.site records (a feed.diveSite not yet moved counts as published), then the published crags' routes as feed.route records
./gradlew :server-segment-importer:run --args="move-sites"   # once, after the AppView that reads feed.site is deployed: move every feed.diveSite to a feed.site of kind dive under the same key (safe to re-run)
scripts/segment-import.sh us-florida --sites      # also extract and publish the region's OSM dive sites, summits and passes (from the whole extract), with a US preset's GNIS_STATE summits; segment-fetch.sh downloads the state's GNIS file
scripts/segment-import.sh eg-red-sea --sites-only   # only the dive sites, cut to the preset's SITES_BBOX
scripts/segment-import.sh <coastal-us-region> --sites --wrecks   # also NOAA's named charted wrecks OSM lacks, as agency dive sites credited to NOAA (ENC Direct; AWOIS is retired), no deeper than the preset's WRECKS_MAX_DEPTH (60 m unless set); near-name ones go to build/segment-import/<region>-sites-wreck-review.tsv for review
scripts/noaa-wrecks-fetch.sh "-76.5 34 -75 35.5" build/nc-wrecks.geojsonl   # just fetch NOAA's named or noted wreck points in a box, per chart band
./gradlew :server-segment-importer:run --args="extract-sites nc.osm.pbf --region us-north-carolina --out build/nc-sites.ndjson --wrecks build/nc-wrecks.geojsonl --wrecks-max-depth 100"   # the same as one step
./gradlew :server-segment-importer:run --args="extract-amenities utah.osm.pbf --region us-utah"   # amenities near the region's lines and sites (build/segment-import/us-utah{,-paths,-sites}.ndjson, those present; --dir for another folder) -> build/segment-import/us-utah-amenities.ndjson
./gradlew :server-segment-importer:run --args="stage-amenities build/segment-import/us-utah-amenities.ndjson"   # load them into the AppView as dataset osm-us-utah, replacing its earlier run's
./gradlew :server-segment-importer:run --args="handoff"   # republish active segments and sites their creators deleted or left behind (sites as feed.site of their kind)
scripts/segment-fetch.sh us-utah                  # just download a preset region's inputs into build/segment-import/<region>/
scripts/segment-dataset-probe.sh <layer-url>      # a public ArcGIS layer's fields, coded values, count, geometry and licence text, for writing a mapping file
scripts/segment-dataset-probe.sh data.colorado.gov hmjx-udkf   # the same for a Socrata dataset: columns, small columns' values, rows, licence and attribution
scripts/terrain-fetch.sh us-vermont               # terrain tiles for segment elevation into build/terrain (or a west,south,east,north box; --zoom, --out)
scripts/boundary-fetch.sh us-ut-counties us-ut-municipalities usfs-r4-forests   # jurisdiction boundaries into build/boundary-import/<id>.geojsonl
./gradlew :server-segment-importer:run --args="stage-boundaries scripts/boundary-datasets/us-ut-counties.json=build/boundary-import/us-ut-counties.geojsonl"   # stage them for the admin site's land-manager boundary picker (one run per dataset)
```

Prefer `scripts/segment-import.sh` (one run: extract, stage, publish, refine, publish paths) over the single steps. Region
presets live in `scripts/segment-regions/`, dataset mapping files in `scripts/segment-datasets/`.

A statewide extract runs for tens of minutes. Its steps log progress to stderr (`ImportProgress`): each step's start and duration, and
every 30 s the items done, the rate and about how long is left, so estimate a run's time left from the latest line.
`SEGMENT_IMPORTER_LOG=debug` logs every 5 s with per-step detail; `SEGMENT_IMPORTER_LOG=warn` turns progress off.

## Cave and cavern dive sites

`extract-sites` also reads named `natural=spring`, `natural=cave_entrance` and `natural=sinkhole` elements with a diving signal
(`sport=scuba_diving` or `free_diving`, or any `scuba_diving:*` tag); a dry cave has none and is never imported. A dive site's overhead type
is `scuba_diving:type` `cave` or `cavern`, else `cave` for a cave entrance or a `cave=yes` element, else none; cave and cavern nodes take
100 m. Its access comes from `fee` (yes or an amount), `access` (`permit`, `private`, `customers`) and `operator` (100 graphemes at most).
`publish-sites` writes both as the record's `diveType` and `access` (sites/site-import).

- **Missed caves.** A spring basin hiding a cave that OSM doesn't tag gets no type, so no overhead warning. Before publishing a region with
  springs or cenotes, look through its untyped springs and sinkholes in the sites file, and fix the tags in OpenStreetMap (add
  `scuba_diving:type=cave` or `cavern`) rather than guessing here.
- **Untyped backfill (follow-up).** `publish-sites` never rewrites a published site, so cave and cavern sites published before the type
  existed stay untyped. Typing them needs a backfill step, which doesn't exist yet.
- **Florida springs.** FDEP's springs layer has no open licence and no diving field, so it has no mapping (`scripts/segment-datasets/README.md`).

## Climbing crags

`extract-sites` also reads OSM's climbing scheme (sites/site-import) into `crag` sites, with `publish-sites` writing their `climbing`:
- **Crags:** a named `climbing=crag`, or a named `natural=cliff|rock|bare_rock|stone` with `sport=climbing` and no `climbing` tag. A node
  takes 75 m; a way or relation sits at its centroid with its farthest point plus 30 m, within 30 to 1000 m.
- **Boulder fields:** a named `climbing=area` holding boulders and no crag or area (its outline or its relation's members), or tagged
  `climbing:boulder=yes` with no crag inside, is one site counting its boulders as problems. A boulder inside it gives no site; any other
  named `climbing=boulder` is a site of its own.
- **Areas:** any other `climbing=area` is no site: the smallest named area holding a crag (by outline or membership) is its `area` line.
  An area mapped only as a node holds nothing, so its crags get no area until it's mapped as an outline or a `type=site` relation.
- **Routes** (`climbing=route`, `route_bottom`, `route_top`) are never sites, only counted into a crag without `climbing:routes`.
- **Details:** styles from `climbing:sport|trad|toprope|boulder` (`yes` or a count); routes from `climbing:routes`, else the sum of the style
  counts, else the routes inside; grades from the first of `climbing:grade:<system>:min|max` for `yds_class`, `hueco`, `font`, `french`,
  `uiaa`, `british_adjectival`, `ewbank`, `saxon`, `norwegian` (a grade over 16 characters is dropped); rock from `climbing:rock`.
- **Route records** (climbing/route-records): each named `climbing=route|route_bottom` node, way (at its first node) or relation (at its
  first member's) is a route of the crag relation or boulder field holding it as a member or inside its outline (the smallest first), else
  of the nearest crag whose radius holds its foot. A route under no crag is an orphan: left out, and counted in `extract-sites`' "left out
  N routes under no crag" line. Each one rides on its crag's sites file line (`routes`, sites file version 7) with id `osm-<type>-<id>`:
  - **Grade:** `climbing:grade:<system>` (no `:min|max`), the crag's grade system first, else the first tagged in the crags' order above.
  - **Style:** the first of `climbing:sport|trad|toprope|boulder|aid|ice|mixed=yes`; else boulder for a V-scale or Font grade; else the
    crag's first style; else sport.
  - **Length and pitches:** `climbing:length` (else `climbing:length:max`) in whole metres (`ft` converted), 1 to 2,000; `climbing:pitches`,
    1 to 100. The foot is the position; the credit is © OpenStreetMap contributors under ODbL-1.0.
- **Publishing routes:** `publish-sites` publishes a region's routes after its sites, as `feed.route` naming the crag by its current CID,
  only for crags the importer's repo holds (a crag left out as a duplicate leaves its routes out, counted as "left out with their crag
  unpublished"). `importer.checkRoutes` says which routes are indexed: a new one is created; one whose crag's CID changed is rewritten; any
  other is read back and rewritten in place (keeping its `createdAt`) only when its grade, style or other data changed in OSM. Re-running a
  region is safe, and is how OSM's route edits reach the app.
- **Open sources only.** OpenBeta is left out (its bulk files are unavailable, its API names no terms, and its 2020 US routes came from
  Mountain Project); Mountain Project and theCrag aren't openly licensed. Never read them. An agency's climbing-management layer comes in
  only through a dataset mapping whose licence allows republishing.
- **Per-region check.** Before publishing a region's crags, count the `crag` lines in its sites file against the crags you know are there,
  and look for areas with no crags (mapped as nodes, which name nothing) and crags with no grades; fix gaps in OpenStreetMap, not here.
  Then check its routes: compare the kept routes against the region's best-known crags (`jq 'select(.kind=="crag") | [.name,
  (.routes|length)]'` over the sites file), and look into a high orphan count, which usually means routes mapped as nodes beside a crag
  mapped as a node (75 m) or a cliff line whose routes lie past its radius: map the crag as an outline or a relation holding its routes.
  Spot-check a few routes' grades and styles against their OSM tags, and after publishing, that each crag's routes list on its page.

## Surf and swim spots

`extract-sites` also reads surf and swim spots (sites/site-import, water-spots) into `surf` and `swim` sites, with `publish-sites` writing
their `water`:
- **Surf spots:** a named element whose `sport` (split on `;`) holds `surfing`, `kitesurfing` or `windsurfing`, giving `water.sports`
  surf, kite and windsurf in that order. A node takes 300 m, or 1000 m when its sports are only kite and windsurf (a kite beach covers its
  bay); a way or relation sits at its centroid with its farthest point plus 50 m, within 50 to 3000 m.
- **Swim spots:** a named `leisure=swimming_area|bathing_place`, or a named `natural=water|beach|bay` with `sport=swimming`. A node takes
  150 m; an outline its farthest point plus 50 m, within 25 to 500 m.
- **Never spots:** `leisure=swimming_pool|water_park|sports_centre`, anything with `building`, `indoor=yes` or `location=indoor` (wave
  pools and pools are indoor venues').
- **Both:** an element that is both gives two sites, `osm-<type>-<id>` (surf) and `osm-<type>-<id>-swim`.
- **Break and water:** OSM has no break key, so the break is `reef` for `natural=reef` and `beach` for `natural=beach`, nothing else (point
  and river-mouth breaks come from athletes). The water is the element's own `water=lake|river|reservoir`, `sea` for `natural=bay`, else
  that of the smallest named `natural=water` lake, river or reservoir outline holding it; an open-coast spot with none of these has none.
- **Thin coverage.** OSM maps few breaks and swimming areas, so expect a region's sites file to hold far fewer spots than exist; athletes add
  the rest from their sessions and swims (Add spot). Count the `surf` and `swim` lines before publishing, and fix gaps in OpenStreetMap.
- **Beach advisories** (water quality, algae, closures) are agency layers mapped as site closures (`siteClosures` in a dataset mapping)
  of kind `swim` or `surf`; only a water kind may map a status to `advisory`, which shows as an Advisory band rather than Closed.

## Indoor venues

`extract-sites` also reads climbing gyms, pools, rinks and indoor tracks (sites/site-import, indoor-venues) into `venue` sites, with
`publish-sites` writing their `venue` (facilities and pool length; sites file version 8):
- **Containers:** a named `leisure=sports_centre|fitness_centre` is a venue when it holds (inside its outline, or as a relation member) or is
  tagged as a facility; a facility belongs to the smallest named container holding it. A fitness centre with none is no venue.
- **Climbing:** `sport=climbing` (in a `;` list) on a container gives `climbing`, plus `bouldering` with `climbing:boulder=yes`; with
  `climbing:boulder=yes` and a `no` on `climbing:toprope` or `climbing:sport` (and yes on neither) it gives `bouldering` alone.
- **Pool:** a `leisure=swimming_pool` inside or as the venue, or `sport=swimming` on a container, gives `pool`; a pool's `length` in metres
  becomes `poolLength` in centimetres (10 to 100 m kept), the longest when a centre holds several. **Rink:** `leisure=ice_rink` gives
  `iceRink`. **Indoor track:** `leisure=track` with `indoor=yes` gives `indoorTrack`; an outdoor track gives nothing (lap tracks leave
  indoor ones out, so the two never overlap).
- **Standalone:** a named pool, rink or indoor track in no named container is its own venue; an unnamed one there gives nothing.
- **Private pools never count:** `access=private|no|customers`, `swimming_pool=wading|plunge|hot_tub|reflecting`, or, unless tagged
  `access=yes|public`, one in a house, apartment or hotel building, or (outside a named container) in `landuse=residential`. The site
  read reads residential areas and those buildings only near the pools it must place, in four extra passes over the extract.
- **Placement:** a way or relation at its centroid with half its outline's bounding-box diagonal, within 15 to 500 m; a node 60 m. Ids are
  the container's (or standalone facility's) `osm-<type>-<id>`.
- **No filter change.** `extract-sites` reads the full region extract (clipped to `SITES_BBOX` when set), not the osmium trails filter
  `segment-fetch.sh` builds, so that filter needn't list `leisure=swimming_pool|ice_rink|fitness_centre`.
- **Per-region check.** Before publishing a region's venues, count its `venue` lines, then sample the pools for private ones: list them
  with `jq -c 'select(.kind=="venue" and (.venue.facilities|index("pool"))) | [.id,.name]'` over the sites file, open a dozen standalone
  ones (no other facility) on openstreetmap.org, and look for backyard, hotel, apartment or club pools; fix their `access` or landuse in
  OpenStreetMap, not here. Also check a few known climbing gyms and rinks are there and say the right facilities.

## Amenities

Amenities (places/amenities) are OSM points place pages list along a trail or segment and near a site, and map browse shows at street
zoom. They are AppView reference data, never records: `stage-amenities` sends a region's file as the dataset `osm-<region>` in batches of
500 (`importer.putAmenities`, one revision per run), then `importer.finishAmenities` removes the dataset's amenities of earlier runs, so
one deleted in OSM goes at the region's next import. A failed batch stops the run before the finish, so nothing is removed; rerun it.
Rejected keys (a kind the AppView doesn't know, a bad position) are listed. `scripts/segment-import.sh` runs both steps after the sites
whenever it has an OSM extract (the whole extract, never the SITES_BBOX cut). A repo reindex never restores them: after a database
restore without the `amenities` table, rerun `stage-amenities` for each region's last file (or the whole import).

- **Kinds and tags** (`AmenityTags.RULES` in `OsmData.kt`; an element matching rules of several kinds, such as a trailhead that is also a
  car park, is one amenity of each, under the same key `n<id>`, `w<id>` or `r<id>`; a way or relation sits at its centroid):
  - `trailhead`: `highway=trailhead`.
  - `parking`: `amenity=parking`, not `access=private|no` or `parking=underground`.
  - `drinkingWater`: `amenity=drinking_water` and `amenity=water_point` unless `drinking_water=no`, and `natural=spring` only with `drinking_water` `yes`, `treated`,
    `untreated` or `conditional` (most springs carry no such tag; one without says nothing about drinking it).
  - `toilets`: `amenity=toilets`, not `access=private|no`.
  - `shelter`: `amenity=shelter`, not `shelter_type` `public_transport`, `parking`, `parking_canopy`, `bicycle_parking`, `drive`,
    `drive_through`, `fuel_station`, `mail` or `roller_coaster`.
  - `hut`: `tourism=alpine_hut` (type alpine) or `wilderness_hut` (wilderness).
  - `viewpoint`: `tourism=viewpoint`; `waterfall`: `waterway=waterfall`; `bikeRepair`: `amenity=bicycle_repair_station`;
    `slipway`: `leisure=slipway`; `diveCentre`: `amenity=dive_centre` or `shop=scuba_diving`.
  - Whitewater (`whitewater` holds `;`-separated values): `putIn`: `put_in` (or `put-in`) without `egress`; `egress`: `egress` without
    a put-in; `putInEgress`: both (`put_in;egress`, `put-in;egress`) or `put_in_out`, one amenity and neither of the others; `portage`:
    `portage_way` (a way, at its centroid) and `portage`; `rapid`: `rapid` and `rapids`, named by `name` else `whitewater:rapid_name`.
- **Details kept:** name; `seasonal` (`yes` when only marked so, else as written, none for `no`); `opening_hours` as written; `fee`
  (`yes` or an amount above zero, else `no`); a water amenity's `drinking_water` quality; a car park's `capacity`; `website` (else
  `contact:website`, http(s) only, `https://` added when it has no scheme) and `phone` (else `contact:phone`, its first number); a
  rapid's class from `whitewater:rapid_grade` (read as a section grade is, below); a whitewater kind's `description` as `about` (200
  graphemes). Texts are cut to the lexicon's lengths; every other tag is dropped.
- **What's kept** (`keptAmenities`, `AmenityReach`), from the region's candidates, paths and sites files: anything within 500 m of a
  candidate's or path's line, but parking only within 300 m of a line's end or of a kept trailhead (car parks line every street); and
  anything within a site's reach for its kind: a dive site's dive centres and slipways within 20 km and parking within 500 m; a summit's,
  pass's or crag's trailheads, parking, water, toilets, shelters and huts within 3 km. The five whitewater kinds are kept only within
  500 m of a candidate or path open to `paddle` (never for a bike path or road along the river, nor for a site). The AppView serves them
  by its own reaches (whitewater ones only along paddle paths and segments).
- **More kinds:** the rule table is data; a new kind adds rows there and a known `amenityKind` value. An AppView that doesn't know a kind
  yet rejects it at `putAmenities`, so ship the AppView that knows it first: `putIn`, `egress`, `putInEgress`, `portage` and `rapid`
  need the AppView release of `whitewater-sections`.
- **Per-region check.** `extract-amenities` prints the count per kind. A kind at zero where the region surely has some (water on a desert
  trail network, dive centres on a dive coast) usually means OSM tags it another way: compare with `osmium tags-filter` counts before
  adding a rule.

## Whitewater sections

`extract` reads whitewater sections (segments/trail-candidates) as trails for `paddle` alone, published by `extract --paths` as paths of
kind `river`:
- **What's a section:** a `whitewater=section` way or relation, or a `type=route` + `route=whitewater` relation, named by `name` else
  `whitewater:section_name`; and a `waterway=river|stream|canal` way carrying `whitewater:section_name`, named by it alone (never `name`,
  the whole river's), adjacent ones of one section name joined as named trail ways are. Most mapped sections are the last kind. A
  waterway with a grade and no section name is no section; an unnamed section gives nothing. A `route=canoe` along the same water stays
  its own trail, and the usual duplicate rules choose between their candidates.
- **Downstream:** each joined line runs the way most of the length of the waterway ways it shares nodes with runs (a waterway section's
  own ways count); else, with `--terrain`, downhill when its terrain clearly falls (the net-change rule: 15 m and 3% of its length, which
  few long river stretches meet); else it's a plain two-way paddle `trail`, not a `river`. A `river`'s segments are all one-way
  downstream. The trails extract `segment-fetch.sh` filters keeps `whitewater` elements, section-named ways and rivers and canals (not
  streams, too many) for this; `read` reads the waterways a section shares nodes with in one extra pass, only when there's a section.
- **Class:** `whitewater:section_grade` (Roman or Arabic 1 to 6, `+`/`-` dropped, a range `II-III`, a harder value in parentheses
  `2 (3)`; `0`, `X` and letters give none) gives the `whitewaterClass` trail attribute, the lower bound; `whitewaterHardest` is the
  highest of the range's upper bound, the parenthesised value, the section's own `whitewater:rapid_grade` and the classes of the graded
  `whitewater=rapid(s)` within 150 m of it, given only above the class. A `route=whitewater` relation's grades pass to its member ways.
  The rapids come from the trails extract at `extract` time, so a path's and its segments' hardest are set there, not by
  `extract-amenities`.
- **Ids:** a river path's id hashes kind `river`, so a section that becomes orientable (or stops being) gets a new path. Its line's
  `sectionElements` in the paths file (`r<id>`, `w<id>`) are what a gauge mapping entry names.
- **Shipping order:** the AppView must know path kind `river` (and the five amenity kinds) before an import publishes river paths or
  stages whitewater amenities; an older AppView skips the paths and rejects the amenities.

### Gauge mapping files

`publish-paths` gives each `river` path the USGS gauge and runnable range (`feed.path#river`, in whole litres a second: cfs × 28.316846592,
m³/s × 1000) from `scripts/river-gauges/<region>.json` (format and rules in that folder's README; `--gauges` for another file). It lists
each entry it refuses and why: a section no imported river path is made from (or one that couldn't be oriented), a malformed element or
USGS site, a second entry for one section, and a range that is upside down, not above zero, in another unit or without a public http(s)
`source` (the gauge kept without it). A republish rewrites a path whose gauge or range changed and drops `river` from one the file no
longer lists. Review before every import: each element is the section meant (check it on openstreetmap.org), each site is the gauge on
that stretch (`https://waterdata.usgs.gov/monitoring-location/<site>/`), and each range matches its cited public source; American
Whitewater's data is never a source. No region has a mapped section yet (`us-utah.json` is empty: OSM maps no section in Utah as of
2026-12-15).

## Boundary datasets (land managers' jurisdictions)

Operators approve a land manager's grant with a boundary (clubs/organization-accounts), picked on the admin site's Stewards page from
the public boundaries the importer staged. A boundary dataset is a polygon layer of jurisdictions with a mapping file in
`scripts/boundary-datasets/<id>.json`: its `title`, open `license` and `attribution` (recorded as a picked boundary's source), the `kind`
of each boundary (`county`, `city`, `nationalForest`, `state`, `other`), `name` (the field, optional `case: "title"` for upper-case
names, and a `prefix`/`suffix` such as " County"), an optional `keyField` for a stable id (else the name's slug), and the ArcGIS
`service` (`url`, optional `where`). Utah's are `us-ut-counties` and `us-ut-municipalities` (UGRC, CC-BY-4.0) and `usfs-r4-forests`
(the Forest Service's Intermountain Region, public domain; layer 1, the detailed outlines, not layer 0's generalised ones).

1. `scripts/boundary-fetch.sh <id>...` checks each mapping's licence, then fetches its features as a GeoJSON text sequence in WGS 84.
2. `stage-boundaries <mapping.json>=<file.geojsonl>...` joins features sharing a key, simplifies each outline to about 20 m keeping
   its topology (coarser if it would pass the 2 MB a boundary may hold), snaps it to 6 decimals, and uploads the dataset as one run
   (`importer.putBoundaries`, then `finishBoundaries`, which removes the dataset's boundaries of earlier runs; approved grants keep
   their copy). Then the boundaries list in the picker by name.

For a new jurisdiction type, probe the layer with `scripts/segment-dataset-probe.sh <layer-url>` and write its mapping. Only open
licences are accepted, as for trail datasets.
