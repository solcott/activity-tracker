#!/usr/bin/env bash
# Downloads a region's segment import inputs (segments/segment-import) from its preset, scripts/segment-regions/<region>.conf, into
# build/segment-import/<region>/: its Geofabrik OpenStreetMap extract (only when Geofabrik's is newer), cut down to the features the importer
# reads (<region>-trails.osm.pbf), and each preset agency's trails touching the region's box as a GeoJSON text sequence (<kind>.geojsonl),
# and each preset mapped dataset's features in the box that pass its mapping's filter (datasets/<id>.geojsonl; segments/trail-datasets).
# A mapped dataset whose mapping (scripts/segment-datasets/<id>.json) gives a licence off the allowed list is refused before anything is
# downloaded.
# It then fetches the terrain tiles over the box into build/terrain (scripts/terrain-fetch.sh, at TERRAIN_TILES_ZOOM or 12, skipping tiles
# already there), so the import extracts with terrain and names directions by climb (segments/segment-direction).
# Every file is written beside its target and moved into place only once complete, so a failed download never leaves a partial input.
#
#   scripts/segment-fetch.sh <region>
#
# Needs curl, osmium (brew install osmium-tool), and ogr2ogr (brew install gdal) and jq for agency trails and mapped datasets. scripts/segment-import.sh <region> runs this first.
set -euo pipefail

[[ $# -eq 1 ]] || {
  echo "usage: scripts/segment-fetch.sh <region>" >&2
  exit 2
}
region="$1"
cd "$(dirname "$0")/.."

preset="scripts/segment-regions/$region.conf"
[[ -f "$preset" ]] || {
  echo "No preset for $region: add $preset (see scripts/segment-regions/us-utah.conf)" >&2
  exit 2
}
GEOFABRIK='' BBOX='' AGENCIES='' DATASETS=''
# shellcheck source=/dev/null
source "$preset"
[[ -n "$GEOFABRIK" && -n "$BBOX" ]] || {
  echo "$preset must set GEOFABRIK and BBOX" >&2
  exit 2
}
read -r west south east north <<<"$BBOX"
[[ -n "$north" ]] || {
  echo "$preset: BBOX is west south east north" >&2
  exit 2
}

missing=()
command -v curl >/dev/null || missing+=("curl")
command -v osmium >/dev/null || missing+=("osmium (brew install osmium-tool)")
[[ -z "$AGENCIES$DATASETS" ]] || command -v ogr2ogr >/dev/null || missing+=("ogr2ogr (brew install gdal)")
[[ -z "$DATASETS" ]] || command -v jq >/dev/null || missing+=("jq (brew install jq)")
if [[ ${#missing[@]} -gt 0 ]]; then
  printf 'Install first: %s\n' "${missing[@]}" >&2
  exit 1
fi

# Every mapped dataset's mapping is read and its licence checked before anything is downloaded (segments/trail-datasets): the same
# allow-list the importer enforces when it reads the mapping.
allowed_licenses=" CC0-1.0 PDDL-1.0 public-domain CC-BY-4.0 ODC-By-1.0 "
for id in $DATASETS; do
  mapping="scripts/segment-datasets/$id.json"
  [[ -f "$mapping" ]] || {
    echo "$preset: no mapping for dataset $id ($mapping)" >&2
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
  [[ "$(jq -r '.service.type // ""' "$mapping")" == arcgis ]] || {
    echo "$mapping: service.type must be arcgis" >&2
    exit 2
  }
done

dir="build/segment-import/$region"
mkdir -p "$dir"

size() { du -h "$1" | cut -f1; }

# The extract: curl -z asks only for one newer than ours, and leaves the .part empty when it isn't.
extract="$dir/$(basename "$GEOFABRIK")-latest.osm.pbf"
echo "==> OpenStreetMap: https://download.geofabrik.de/$GEOFABRIK-latest.osm.pbf"
rm -f "$extract.part"
newer=()
[[ -f "$extract" ]] && newer=(-z "$extract")
curl -fsSL --retry 3 "${newer[@]+"${newer[@]}"}" -o "$extract.part" "https://download.geofabrik.de/$GEOFABRIK-latest.osm.pbf"
if [[ -s "$extract.part" ]]; then
  mv "$extract.part" "$extract"
else
  rm -f "$extract.part"
  echo "    unchanged since the last download"
fi
echo "    $extract ($(size "$extract"))"

# The trimmed extract, made again when the extract is newer or the filter changed: a stamp beside it records the filter it was made with.
trails="$dir/$region-trails.osm.pbf"
filter=(w/highway w/piste:type w/aerialway r/route)
stamp="$trails.filter"
if [[ ! -f "$trails" || "$extract" -nt "$trails" || "$(cat "$stamp" 2>/dev/null)" != "${filter[*]}" ]]; then
  osmium tags-filter "$extract" "${filter[@]}" -O -o "$trails.part.osm.pbf"
  mv "$trails.part.osm.pbf" "$trails"
  echo "${filter[*]}" >"$stamp"
fi
echo "    $trails ($(size "$trails"))"

# Agency trails: the services give no reliable modified date, so each run fetches them again.
feature_service() { # <service url> <layer>
  echo "$1/FeatureServer/$2/query?where=1%3D1&outFields=*&geometry=$west,$south,$east,$north&geometryType=esriGeometryEnvelope&inSR=4326&outSR=4326&f=json"
}
# Every agency layer becomes WGS 84 lines in the box. Curves (USFS) are linearized and dates kept as text, which the importer never reads,
# and GDAL doesn't warn about picking among NAD83 -> WGS 84 transformations, whose differences of about a metre don't matter for trails.
ogr=(-f GeoJSONSeq -t_srs EPSG:4326 -spat "$west" "$south" "$east" "$north" -spat_srs EPSG:4326
  -nlt CONVERT_TO_LINEAR -mapFieldType "DateTime=String,Date=String,Time=String" -ct_opt WARN_ABOUT_DIFFERENT_COORD_OP=NO)
for kind in $AGENCIES; do
  out="$dir/$kind.geojsonl"
  rm -f "$out.part"
  echo "==> $kind"
  case "$kind" in
    usfs)
      CPL_VSIL_CURL_ALLOWED_EXTENSIONS=.zip,.gdb,.gdbtable,.gdbtablx,.gdbindexes,.spx,.atx,.freelist ogr2ogr "${ogr[@]}" "$out.part" \
        /vsizip//vsicurl/https://data.fs.usda.gov/geodata/edw/edw_resources/fc/S_USA.TrailNFS_Publish.gdb.zip TrailNFS_Publish
      ;;
    nps)
      ogr2ogr "${ogr[@]}" "$out.part" \
        "$(feature_service https://services2.arcgis.com/FiaPA4ga0iQKduv3/arcgis/rest/services/National_Park_Service_Trails 0)"
      ;;
    blm)
      ogr2ogr "${ogr[@]}" "$out.part" \
        "$(feature_service https://services1.arcgis.com/KbxwQRRfWyEYLgp4/arcgis/rest/services/BLM_Natl_GTLF_Public_Managed_Trails 2)"
      ;;
    *)
      echo "$preset: unknown agency $kind (usfs, nps or blm)" >&2
      exit 2
      ;;
  esac
  mv "$out.part" "$out"
  features=$(wc -l <"$out" | tr -d ' ')
  echo "    $out ($(size "$out"), $features features)"
  # A service outage often answers with no features rather than an error.
  [[ $features -gt 0 ]] || echo "    warning: no $kind trails in the box; check the service before importing" >&2
done

# Mapped datasets: the layer's features that pass the mapping's filter and touch the box. GDAL's ESRIJSON driver pages through the
# service's resultOffset when the layer advertises pagination, so a layer with more features than a page comes in whole.
[[ -z "$DATASETS" ]] || mkdir -p "$dir/datasets"
for id in $DATASETS; do
  mapping="scripts/segment-datasets/$id.json"
  out="$dir/datasets/$id.geojsonl"
  rm -f "$out.part"
  url=$(jq -r '.service.url' "$mapping")
  where=$(jq -r '.service.where // "1=1" | @uri' "$mapping")
  echo "==> $id ($(jq -r '.license' "$mapping"), $(jq -r '.attribution' "$mapping"))"
  ogr2ogr "${ogr[@]}" "$out.part" \
    "$url/query?where=$where&outFields=*&geometry=$west,$south,$east,$north&geometryType=esriGeometryEnvelope&inSR=4326&outSR=4326&f=json"
  mv "$out.part" "$out"
  features=$(wc -l <"$out" | tr -d ' ')
  echo "    $out ($(size "$out"), $features features)"
  [[ $features -gt 0 ]] || echo "    warning: no $id features in the box; check the service before importing" >&2
done

# Terrain over the box, the tiles extract judges climbs by and the AppView samples segment elevation from.
echo "==> terrain"
scripts/terrain-fetch.sh "$region" --zoom "${TERRAIN_TILES_ZOOM:-12}"
