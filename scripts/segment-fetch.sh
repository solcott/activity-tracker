#!/usr/bin/env bash
# Downloads a region's segment import inputs (segments/segment-import) from its preset, scripts/segment-regions/<region>.conf, into
# build/segment-import/<region>/: its Geofabrik OpenStreetMap extract (only when Geofabrik's is newer), cut down to the features the importer
# reads (<region>-trails.osm.pbf), and each preset agency's trails touching the region's box as a GeoJSON text sequence (<kind>.geojsonl),
# and each preset mapped dataset's features in the box that pass its mapping's filter (datasets/<id>.geojsonl; segments/trail-datasets),
# with an ArcGIS layer's last edit date beside them (datasets/<id>.meta.json; segments/trail-data-quality).
# A mapped dataset is an ArcGIS layer or a dataset on a Socrata portal (fetched page by page through its GeoJSON resource API). One whose
# mapping (scripts/segment-datasets/<id>.json) gives a licence off the allowed list is refused before anything is downloaded.
# It then fetches the terrain tiles over the box into build/terrain (scripts/terrain-fetch.sh, at TERRAIN_TILES_ZOOM or 12, skipping tiles
# already there), so the import extracts with terrain and names directions by climb (segments/segment-direction).
# Every file is written beside its target and moved into place only once complete, so a failed download never leaves a partial input.
#
#   scripts/segment-fetch.sh <region> [--wrecks]
#
# With --wrecks, also NOAA's charted wreck points in the preset's SITES_BBOX, else its BBOX (noaa-wrecks.geojsonl, through
# scripts/noaa-wrecks-fetch.sh; sites/site-import), fetched again each run.
#
# Needs curl, osmium (brew install osmium-tool), and ogr2ogr (brew install gdal) and jq for agency trails and mapped datasets. scripts/segment-import.sh <region> runs this first.
set -euo pipefail

[[ $# -eq 1 || ($# -eq 2 && $2 == --wrecks) ]] || {
  echo "usage: scripts/segment-fetch.sh <region> [--wrecks]" >&2
  exit 2
}
region="$1"
wrecks=false
[[ $# -eq 1 ]] || wrecks=true
cd "$(dirname "$0")/.."

preset="scripts/segment-regions/$region.conf"
[[ -f "$preset" ]] || {
  echo "No preset for $region: add $preset (see scripts/segment-regions/us-utah.conf)" >&2
  exit 2
}
GEOFABRIK='' BBOX='' AGENCIES='' DATASETS='' GNIS_STATE='' SITES_BBOX=''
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
[[ -z "$GNIS_STATE" ]] || command -v unzip >/dev/null || missing+=("unzip")
! $wrecks || command -v jq >/dev/null || missing+=("jq (brew install jq)")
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
  case "$(jq -r '.service.type // ""' "$mapping")" in
    arcgis)
      [[ -n "$(jq -r '.service.url // ""' "$mapping")" ]] || {
        echo "$mapping: an arcgis service needs a url" >&2
        exit 2
      }
      ;;
    socrata)
      [[ "$(jq -r '.service.host // ""' "$mapping")" =~ ^[a-z0-9.-]+\.[a-z]+$ &&
        "$(jq -r '.service.dataset // ""' "$mapping")" =~ ^[a-z0-9]{4}-[a-z0-9]{4}$ ]] || {
          echo "$mapping: a socrata service needs a host and a dataset id (xxxx-xxxx)" >&2
          exit 2
        }
      ;;
    *)
      echo "$mapping: service.type must be arcgis or socrata" >&2
      exit 2
      ;;
  esac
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

# The state's USGS GNIS Domestic Names file (sites/site-import), for the summits OSM lacks: only when USGS's is newer, unzipped to gnis.txt.
if [[ -n "$GNIS_STATE" ]]; then
  [[ "$GNIS_STATE" =~ ^[A-Z]{2}$ ]] || {
    echo "$preset: GNIS_STATE is a two-letter state code, such as UT" >&2
    exit 2
  }
  gnis_zip="$dir/gnis.zip"
  gnis_url="https://prd-tnm.s3.amazonaws.com/StagedProducts/GeographicNames/DomesticNames/DomesticNames_${GNIS_STATE}_Text.zip"
  echo "==> GNIS: $gnis_url"
  rm -f "$gnis_zip.part"
  newer=()
  [[ -f "$gnis_zip" ]] && newer=(-z "$gnis_zip")
  curl -fsSL --retry 3 "${newer[@]+"${newer[@]}"}" -o "$gnis_zip.part" "$gnis_url"
  if [[ -s "$gnis_zip.part" ]]; then
    mv "$gnis_zip.part" "$gnis_zip"
  else
    rm -f "$gnis_zip.part"
    echo "    unchanged since the last download"
  fi
  if [[ ! -f "$dir/gnis.txt" || "$gnis_zip" -nt "$dir/gnis.txt" ]]; then
    unzip -p "$gnis_zip" '*.txt' >"$dir/gnis.txt.part"
    mv "$dir/gnis.txt.part" "$dir/gnis.txt"
  fi
  echo "    $dir/gnis.txt ($(size "$dir/gnis.txt"))"
fi

# NOAA's charted wrecks in the sites box (sites/site-import): the service gives no modified date, so each run fetches them again.
if $wrecks; then
  echo "==> NOAA wrecks: ENC Direct"
  scripts/noaa-wrecks-fetch.sh "${SITES_BBOX:-$BBOX}" "$dir/noaa-wrecks.geojsonl"
fi

# The trimmed extract, made again when the extract is newer or the filter changed: a stamp beside it records the filter it was made with.
trails="$dir/$region-trails.osm.pbf"
# Lap tracks (segments/lap-tracks) need their track ways and the named venues around them (stadiums, schools, sports centres).
# Whitewater sections (segments/trail-candidates) need their section ways and relations, the rapids along them (for the hardest rapid),
# and the rivers and canals that tell which way they run; streams are left out, too many for a trails extract.
# shellcheck disable=SC2054 # osmium tags-filter takes a key's values comma-separated in one expression.
filter=(w/highway w/piste:type w/aerialway r/route "w/leisure=track,pumptrack,stadium,sports_centre" "wr/amenity=school,college,university"
  r/leisure=stadium,sports_centre nwr/whitewater w/whitewater:section_name "w/waterway=river,canal")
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

# A Socrata dataset's rows that pass the mapping's SoQL filter and touch the box, as GeoJSONSeq in WGS 84: the dataset's metadata names
# its line column (and tells a link-only asset, which has no rows, from a dataset), and the GeoJSON resource endpoint is read a page at a
# time in row-id order, so every row comes once, until a page comes back short.
socrata_fetch() { # <mapping> <out>
  local host dataset where meta geometry polygon offset=0 page rows
  local size="${SOCRATA_PAGE_SIZE:-1000}"
  host=$(jq -r '.service.host' "$1")
  dataset=$(jq -r '.service.dataset' "$1")
  where=$(jq -r '.service.where // ""' "$1")
  # Called on the left of ||, where set -e is off, so each step says itself that it failed.
  meta=$(curl -fsSL --retry 3 "https://$host/api/views/$dataset.json") || return 1
  geometry=$(jq -r 'if .viewType == "tabular" then [.columns[]? | select(.dataTypeName == "line" or .dataTypeName == "multiline") | .fieldName][0] // "" else "" end' <<<"$meta") || return 1
  [[ -n "$geometry" ]] || {
    echo "$1: dataset $dataset on $host has no features (it is a $(jq -r '.viewType // "unknown"' <<<"$meta") asset with no line column)" >&2
    return 1
  }
  polygon="POLYGON(($west $south, $east $south, $east $north, $west $north, $west $south))"
  where="${where:+($where) AND }intersects($geometry, '$polygon')"
  : >"$2"
  while :; do
    page=$(curl -fsSL --retry 3 -G "https://$host/resource/$dataset.geojson" --data-urlencode "\$where=$where" \
      --data-urlencode "\$order=:id" --data-urlencode "\$limit=$size" --data-urlencode "\$offset=$offset") || return 1
    rows=$(jq -e '.features | length' <<<"$page") || return 1
    jq -c '.features[]' <<<"$page" >>"$2" || return 1
    [[ $rows -eq $size ]] || break
    offset=$((offset + size))
  done
}

# Mapped datasets: the layer's features that pass the mapping's filter and touch the box. GDAL's ESRIJSON driver pages through an ArcGIS
# service's resultOffset when the layer advertises pagination, and socrata_fetch pages Socrata's, so a dataset with more features than a
# page comes in whole.
[[ -z "$DATASETS" ]] || mkdir -p "$dir/datasets"
for id in $DATASETS; do
  mapping="scripts/segment-datasets/$id.json"
  out="$dir/datasets/$id.geojsonl"
  rm -f "$out.part"
  echo "==> $id ($(jq -r '.license' "$mapping"), $(jq -r '.attribution' "$mapping"))"
  case "$(jq -r '.service.type' "$mapping")" in
    socrata)
      socrata_fetch "$mapping" "$out.part" || {
        rm -f "$out.part"
        exit 1
      }
      ;;
    *)
      url=$(jq -r '.service.url' "$mapping")
      where=$(jq -r '.service.where // "1=1" | @uri' "$mapping")
      ogr2ogr "${ogr[@]}" "$out.part" \
        "$url/query?where=$where&outFields=*&geometry=$west,$south,$east,$north&geometryType=esriGeometryEnvelope&inSR=4326&outSR=4326&f=json"
      # The layer's last edit, for the run's freshness report (segments/trail-data-quality); none when the service doesn't say.
      rm -f "$dir/datasets/$id.meta.json"
      edited=$(curl -fsSL --retry 3 "$url?f=json" | jq '.editingInfo.lastEditDate // empty') || edited=""
      [[ -z "$edited" ]] || jq -n --argjson at "$edited" '{lastEditDate: $at}' >"$dir/datasets/$id.meta.json"
      ;;
  esac
  mv "$out.part" "$out"
  features=$(wc -l <"$out" | tr -d ' ')
  echo "    $out ($(size "$out"), $features features)"
  [[ $features -gt 0 ]] || echo "    warning: no $id features in the box; check the service before importing" >&2
done

# Terrain over the box, the tiles extract judges climbs by and the AppView samples segment elevation from.
echo "==> terrain"
scripts/terrain-fetch.sh "$region" --zoom "${TERRAIN_TILES_ZOOM:-12}"
