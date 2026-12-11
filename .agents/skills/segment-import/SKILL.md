---
name: segment-import
description: Import trails, roads, ski pistes and dive sites from OpenStreetMap and agency or city datasets as segments (extract, stage, publish, refine, publish paths, dive sites, handoff). Use when the user asks to import or refresh a region's segments or dive sites, add a trail dataset, probe an ArcGIS or Socrata layer, or fetch terrain tiles.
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
./gradlew :server-segment-importer:run --args="publish-paths build/us-vermont-paths.ndjson"   # publish the trails and roads (extract --paths) segments lie on
scripts/segment-import.sh us-vermont vermont-latest.osm.pbf [--agency usfs=<file>]... [--dataset <mapping.json>=<file>]... [--lang en]   # extract, stage, publish, refine and publish paths in one run
scripts/segment-import.sh us-utah --all           # a region with a preset (scripts/segment-regions/): fetch its OSM and agency data, then import and publish all
./gradlew :server-segment-importer:run --args="extract-sites region.osm.pbf --region eg-red-sea --out build/eg-red-sea-sites.ndjson"   # OSM dive sites -> sites file
./gradlew :server-segment-importer:run --args="publish-sites build/eg-red-sea-sites.ndjson"   # publish sites no live site is within 50 m of as feed.diveSite records
scripts/segment-import.sh us-florida --sites      # also extract and publish the region's OSM dive sites (from the whole extract)
scripts/segment-import.sh eg-red-sea --sites-only   # only the dive sites, cut to the preset's SITES_BBOX
./gradlew :server-segment-importer:run --args="handoff"   # republish active segments and dive sites their creators deleted or left behind
scripts/segment-fetch.sh us-utah                  # just download a preset region's inputs into build/segment-import/<region>/
scripts/segment-dataset-probe.sh <layer-url>      # a public ArcGIS layer's fields, coded values, count, geometry and licence text, for writing a mapping file
scripts/segment-dataset-probe.sh data.colorado.gov hmjx-udkf   # the same for a Socrata dataset: columns, small columns' values, rows, licence and attribution
scripts/terrain-fetch.sh us-vermont               # terrain tiles for segment elevation into build/terrain (or a west,south,east,north box; --zoom, --out)
```

Prefer `scripts/segment-import.sh` (one run: extract, stage, publish, refine, publish paths) over the single steps. Region
presets live in `scripts/segment-regions/`, dataset mapping files in `scripts/segment-datasets/`.

A statewide extract runs for tens of minutes. Its steps log progress to stderr (`ImportProgress`): each step's start and duration, and
every 30 s the items done, the rate and about how long is left, so estimate a run's time left from the latest line.
`SEGMENT_IMPORTER_LOG=debug` logs every 5 s with per-step detail; `SEGMENT_IMPORTER_LOG=warn` turns progress off.
