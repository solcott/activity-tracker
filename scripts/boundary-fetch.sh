#!/usr/bin/env bash
# Downloads boundary datasets (clubs/organization-accounts) for the admin site's land-manager boundary picker: each mapping's ArcGIS layer
# (scripts/boundary-datasets/<id>.json), its features that pass the mapping's filter, as a GeoJSON text sequence of polygons in WGS 84,
# into build/boundary-import/<id>.geojsonl. A mapping whose licence is off the allowed list is refused before anything is downloaded.
# Each file is written beside its target and moved into place only once complete. Stage them with the importer afterwards:
#
#   scripts/boundary-fetch.sh <id>...
#   ./gradlew :server-segment-importer:run --args="stage-boundaries scripts/boundary-datasets/<id>.json=build/boundary-import/<id>.geojsonl ..."
#
# Needs curl, jq (brew install jq) and ogr2ogr (brew install gdal).
set -euo pipefail

[[ $# -ge 1 ]] || {
  echo "usage: scripts/boundary-fetch.sh <id>..." >&2
  exit 2
}
cd "$(dirname "$0")/.."
# shellcheck source=lib/datasets.sh
source scripts/lib/datasets.sh

need_tool jq "jq (brew install jq)"
need_tool ogr2ogr "ogr2ogr (brew install gdal)"
require_tools

for id in "$@"; do
  mapping="scripts/boundary-datasets/$id.json"
  check_mapping "$id" "$mapping" "No mapping for $id ($mapping)"
  [[ "$(jq -r '.service.type // ""' "$mapping")" == "arcgis" && -n "$(jq -r '.service.url // ""' "$mapping")" ]] || {
    echo "$mapping: service.type must be arcgis, with a url" >&2
    exit 2
  }
done

dir="build/boundary-import"
mkdir -p "$dir"
for id in "$@"; do
  mapping="scripts/boundary-datasets/$id.json"
  out="$dir/$id.geojsonl"
  rm -f "$out.part"
  url=$(jq -r '.service.url' "$mapping")
  where=$(jq -r '.service.where // "1=1" | @uri' "$mapping")
  echo "==> $id ($(jq -r '.license' "$mapping"), $(jq -r '.attribution // "no credit"' "$mapping"))"
  # GDAL's ESRIJSON driver pages through the layer when it advertises pagination; curves are linearized and dates kept as text.
  ogr2ogr "${OGR_GEOJSONSEQ[@]}" "$out.part" "ESRIJSON:$url/query?where=$where&outFields=*&outSR=4326&f=json"
  mv "$out.part" "$out"
  features=$(wc -l <"$out" | tr -d ' ')
  echo "    $out ($(du -h "$out" | cut -f1), $features features)"
  [[ $features -gt 0 ]] || echo "    warning: no features; check the service before staging" >&2
done
