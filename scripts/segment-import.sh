#!/usr/bin/env bash
# One import run for a region (segments/segment-import): extract its candidate segments from an OpenStreetMap extract and any agency trail
# datasets and mapped datasets for it (GeoJSON text sequences, see server/segment-importer/README.md), stage them in the AppView, publish the ridden ones as
# the importer's service account, refine the segments already published with the candidates' finer lines and names, then publish the
# trails and named roads those segments, and athletes' segments there, lie on (segments/path-import). Each step must
# succeed before the next runs, and every step is safe to repeat, so a scheduler can simply run this again.
#
#   scripts/segment-import.sh <region> [--all] [--sites | --sites-only] [--wrecks] [--handoff]
#   scripts/segment-import.sh <region> [file.osm.pbf] [--agency usfs|nps|blm=<file.geojsonl>]... [--dataset <mapping.json>=<file.geojsonl>]... [--lang <code>] [--all] [--sites] [--handoff]
#
# With no inputs, the region's preset (scripts/segment-regions/<region>.conf) names them, and scripts/segment-fetch.sh downloads them first.
# --all publishes every staged candidate that duplicates no live segment, ridden or not. --sites then also extracts the region's dive sites, summits and passes
# from its whole OSM extract (and a US preset's GNIS_STATE file's summits OSM lacks) (a preset's download, not the trails-only cut) and publishes those that duplicate no live site
# (sites/site-import); a preset's SITES_BBOX first cuts that extract to its box (eg-red-sea: Egypt's Red Sea coast, not its
# Mediterranean one). --sites-only does just that, skipping the segment steps. --wrecks, with --sites or --sites-only and a preset, also
# fetches NOAA's charted wrecks in the preset's SITES_BBOX (else its BBOX) and adds the named ones OSM lacks as dive sites, no deeper than
# the preset's WRECKS_MAX_DEPTH (60 m unless set); those near an OSM dive site of the same name are listed for review in
# build/segment-import/<region>-sites-wreck-review.tsv instead. --handoff finally republishes the segments and sites athletes deleted or left behind while others still
# used them, whatever their region (segments/segment-handoffs).
#
# With an OSM extract, after the sites the run also extracts the region's amenities (trailheads, parking, water, toilets, shelters, huts,
# viewpoints, waterfalls, bike repair stations, slipways, dive centres) near the lines and sites its files hold, from the whole extract,
# and stages them in the AppView as the region's reference data, replacing its earlier run's (places/amenities). --sites-only does so only
# when an earlier run's candidates and paths files are still in build/segment-import.
#
# The service account comes from SEGMENT_IMPORTER_IDENTIFIER, SEGMENT_IMPORTER_PASSWORD and SEGMENT_IMPORTER_PDS_URL (and APPVIEW_URL,
# APPVIEW_DID for an AppView other than the local one, whose DID the importer derives, device mode included), in the environment or
# docker/.env. The AppView's SEGMENT_IMPORTER_DID must name the same account.
#
# When build/terrain holds terrain tiles (scripts/terrain-fetch.sh), extract names two-way trails by their climb, and refine renames those
# already published.
#
# REF_BRIDGE_M, in the environment, sets how far a trail may follow roads that carry its own ref between two of its parts, in meters
# (extract's --ref-bridge-m; 1000 unless set).
set -euo pipefail

usage() {
  echo "usage: scripts/segment-import.sh <region> [file.osm.pbf] [--agency usfs|nps|blm=<file.geojsonl>]... [--dataset <mapping.json>=<file.geojsonl>]... [--lang <code>] [--all] [--sites | --sites-only] [--wrecks] [--handoff]" >&2
  echo "  dataset: a city, county or state trail layer read through its mapping file (scripts/segment-datasets/<id>.json)" >&2
  echo "  region: lower-case letters, digits and dashes, such as us-utah; with no inputs, its preset in scripts/segment-regions names them" >&2
  echo "  lang: the region's two-letter language code, en unless given (or the preset's)" >&2
  echo "  --all: publish every staged candidate, ridden or not" >&2
  echo "  --sites: also publish the region's OSM dive sites, from the whole extract (cut to the preset's SITES_BBOX, if it sets one)" >&2
  echo "  --sites-only: publish only the dive sites, skipping the segment steps" >&2
  echo "  --wrecks: with --sites or --sites-only and a preset, also publish NOAA's named charted wrecks OSM lacks" >&2
  echo "  --handoff: also republish handed-off segments and sites, of every region" >&2
  exit 2
}
[[ $# -ge 1 ]] || usage
region="$1"
shift
cd "$(dirname "$0")/.."

inputs=()
lang=
all=false
sites=false
segments=true
handoff=false
wrecks=false
wrecks_file=
wrecks_max_depth=
sites_bbox=
gnis=
pbf=
while [[ $# -gt 0 ]]; do
  if [[ $1 == --all ]]; then
    all=true
    shift
  elif [[ $1 == --sites ]]; then
    sites=true
    shift
  elif [[ $1 == --sites-only ]]; then
    sites=true
    segments=false
    shift
  elif [[ $1 == --wrecks ]]; then
    wrecks=true
    shift
  elif [[ $1 == --handoff ]]; then
    handoff=true
    shift
  elif [[ $1 == --lang ]]; then
    [[ $# -ge 2 ]] || usage
    lang="$2"
    shift 2
  elif [[ $1 == --agency ]]; then
    [[ $# -ge 2 && $2 == *=* ]] || usage
    file="${2#*=}"
    [[ -f "$file" ]] || {
      echo "No such agency dataset: $file" >&2
      exit 2
    }
    inputs+=(--agency "$2")
    shift 2
  elif [[ $1 == --dataset ]]; then
    [[ $# -ge 2 && $2 == *=* ]] || usage
    for file in "${2%%=*}" "${2#*=}"; do
      [[ -f "$file" ]] || {
        echo "No such mapping or dataset: $file" >&2
        exit 2
      }
    done
    inputs+=(--dataset "$2")
    shift 2
  else
    [[ -f "$1" ]] || {
      echo "No such extract: $1" >&2
      exit 2
    }
    inputs+=("$1")
    pbf="$1"
    shift
  fi
done

# NOAA wrecks come only with sites, and only for a preset, whose box they're fetched in (sites/site-import).
if $wrecks && { ! $sites || [[ ${#inputs[@]} -gt 0 ]]; }; then
  echo "--wrecks needs --sites or --sites-only, and a preset region with no input files" >&2
  usage
fi

if [[ ${#inputs[@]} -eq 0 ]]; then
  preset="scripts/segment-regions/$region.conf"
  [[ -f "$preset" ]] || {
    echo "No inputs and no preset for $region: give its files, or add $preset" >&2
    exit 2
  }
  fetch_args=()
  ! $wrecks || fetch_args=(--wrecks)
  scripts/segment-fetch.sh "$region" ${fetch_args[@]+"${fetch_args[@]}"}
  AGENCIES='' DATASETS='' REGION_LANG='' SITES_BBOX='' GNIS_STATE='' WRECKS_MAX_DEPTH=''
  # shellcheck source=/dev/null
  source "$preset"
  fetched="build/segment-import/$region"
  inputs+=("$fetched/$region-trails.osm.pbf")
  pbf="$fetched/$(basename "$GEOFABRIK")-latest.osm.pbf"
  for kind in $AGENCIES; do inputs+=(--agency "$kind=$fetched/$kind.geojsonl"); done
  for id in $DATASETS; do inputs+=(--dataset "scripts/segment-datasets/$id.json=$fetched/datasets/$id.geojsonl"); done
  [[ -n "$lang" ]] || lang="${REGION_LANG:-en}"
  sites_bbox="$SITES_BBOX"
  [[ -z "$GNIS_STATE" ]] || gnis="$fetched/gnis.txt"
  ! $wrecks || wrecks_file="$fetched/noaa-wrecks.geojsonl"
  wrecks_max_depth="$WRECKS_MAX_DEPTH"
fi
[[ -n "$lang" ]] || lang=en
# Amenities read the whole extract, never the sites' SITES_BBOX cut.
amenities_pbf="$pbf"
if $sites && [[ -z "$pbf" ]]; then
  echo "--sites needs an OSM extract" >&2
  exit 2
fi

out="build/segment-import/$region.ndjson"
paths_out="build/segment-import/$region-paths.ndjson"
mkdir -p "$(dirname "$out")"
importer() { ./gradlew -q :server-segment-importer:run --args="$*"; }

if $segments; then
  echo "==> extract $region"
  # Terrain tiles scripts/terrain-fetch.sh writes name two-way trails that clearly climb "(uphill)" and "(downhill)"
  # (segments/segment-direction); TERRAIN_TILES_ZOOM, as the AppView reads it, when they aren't at zoom 12.
  terrain=()
  if [[ -d build/terrain/${TERRAIN_TILES_ZOOM:-12} ]]; then
    terrain=(--terrain build/terrain --terrain-zoom "${TERRAIN_TILES_ZOOM:-12}")
  fi
  bridge=()
  if [[ -n "${REF_BRIDGE_M:-}" ]]; then
    bridge=(--ref-bridge-m "$REF_BRIDGE_M")
  fi
  importer extract "${inputs[@]}" --region "$region" --lang "$lang" --out "$out" --paths "$paths_out" \
    ${terrain[@]+"${terrain[@]}"} ${bridge[@]+"${bridge[@]}"}
  echo "==> stage $out"
  importer stage "$out"
  if $all; then
    echo "==> publish $region (every candidate)"
    importer publish --region "$region" --all "$out"
  else
    echo "==> publish $region"
    importer publish --region "$region"
  fi
  echo "==> refine $region"
  importer refine "$out"
  echo "==> publish-paths $region"
  importer publish-paths "$paths_out"
fi
if $sites; then
  sites_out="build/segment-import/$region-sites.ndjson"
  if [[ -n "$sites_bbox" ]]; then
    command -v osmium >/dev/null || {
      echo "Install first: osmium (brew install osmium-tool)" >&2
      exit 1
    }
    read -r west south east north <<<"$sites_bbox"
    [[ -n "$north" ]] || {
      echo "SITES_BBOX is west south east north" >&2
      exit 2
    }
    clipped="build/segment-import/$region-sites.osm.pbf"
    echo "==> clip $pbf to $sites_bbox"
    osmium extract -b "$west,$south,$east,$north" "$pbf" -O -o "$clipped.part.osm.pbf"
    mv "$clipped.part.osm.pbf" "$clipped"
    pbf="$clipped"
  fi
  echo "==> extract-sites $region"
  site_args=()
  [[ -z "$gnis" ]] || site_args=(--gnis "$gnis")
  [[ -z "$wrecks_file" ]] || site_args+=(--wrecks "$wrecks_file")
  [[ -z "$wrecks_file" || -z "$wrecks_max_depth" ]] || site_args+=(--wrecks-max-depth "$wrecks_max_depth")
  importer extract-sites "$pbf" --region "$region" --out "$sites_out" ${site_args[@]+"${site_args[@]}"}
  echo "==> publish-sites $sites_out"
  importer publish-sites "$sites_out"
fi
# Staging replaces the region's amenities of earlier runs, so a --sites-only run (whose lines come from an earlier run's files) stages
# them only when those files are here: without them it would drop every amenity near the region's trails.
amenities=true
if ! $segments && [[ ! -f "$out" || ! -f "$paths_out" ]]; then
  amenities=false
  echo "==> skip amenities: --sites-only without $out and $paths_out would drop those near the region's trails;" \
    "run extract-amenities and stage-amenities by hand for a region with no segments" >&2
fi
if $amenities && [[ -n "$amenities_pbf" ]]; then
  amenities_out="build/segment-import/$region-amenities.ndjson"
  echo "==> extract-amenities $region"
  importer extract-amenities "$amenities_pbf" --region "$region" --dir build/segment-import
  echo "==> stage-amenities $amenities_out"
  importer stage-amenities "$amenities_out"
fi
if $handoff; then
  echo "==> handoff"
  importer handoff
fi
