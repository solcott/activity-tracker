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

missing=()
command -v jq >/dev/null || missing+=("jq (brew install jq)")
command -v ogr2ogr >/dev/null || missing+=("ogr2ogr (brew install gdal)")
if [[ ${#missing[@]} -gt 0 ]]; then
  printf 'Install first: %s\n' "${missing[@]}" >&2
  exit 1
fi

# The same allow-list the importer enforces when it reads the mapping (segments/trail-datasets).
allowed_licenses=" CC0-1.0 PDDL-1.0 public-domain CC-BY-4.0 ODC-By-1.0 "
for id in "$@"; do
  mapping="scripts/boundary-datasets/$id.json"
  [[ -f "$mapping" ]] || {
    echo "No mapping for $id ($mapping)" >&2
    exit 2
  }
  [[ "$(jq -r '.id // ""' "$mapping")" == "$id" ]] || {
    echo "$mapping: its id isn't $id" >&2
    exit 2
  }
  license=$(jq -r '.license // "none"' "$mapping")
  [[ "$allowed_licenses" == *" $license "* ]] || {
    echo "$mapping: dataset $id isn't openly licensed (license $license; allowed:$allowed_licenses); nothing downloaded" >&2
    exit 1
  }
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
  where=$(jq -r '.service.where // "1=1"' "$mapping" | jq -sRr '@uri')
  echo "==> $id ($(jq -r '.license' "$mapping"), $(jq -r '.attribution // "no credit"' "$mapping"))"
  # GDAL's ESRIJSON driver pages through the layer when it advertises pagination; curves are linearized and dates kept as text.
  ogr2ogr -f GeoJSONSeq -t_srs EPSG:4326 -nlt CONVERT_TO_LINEAR -mapFieldType "DateTime=String,Date=String,Time=String" \
    -ct_opt WARN_ABOUT_DIFFERENT_COORD_OP=NO "$out.part" "ESRIJSON:$url/query?where=$where&outFields=*&outSR=4326&f=json"
  mv "$out.part" "$out"
  features=$(wc -l <"$out" | tr -d ' ')
  echo "    $out ($(du -h "$out" | cut -f1), $features features)"
  [[ $features -gt 0 ]] || echo "    warning: no features; check the service before staging" >&2
done
