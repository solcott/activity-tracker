# shellcheck shell=bash
# Region presets (scripts/segment-regions/<region>.conf) and boxes, for scripts/segment-fetch.sh, scripts/segment-import.sh,
# scripts/terrain-fetch.sh and scripts/noaa-wrecks-fetch.sh. Source it; it sets no shell options.
# shellcheck disable=SC2034 # everything set here is read by the scripts that source this

# The preset file of REGION, from the repo root.
preset_path() { echo "scripts/segment-regions/$1.conf"; }

# Sources a preset, every key blanked first so none comes from the environment or an earlier preset.
load_preset() {
  GEOFABRIK='' BBOX='' AGENCIES='' DATASETS='' REGION_LANG='' GNIS_STATE='' SITES_BBOX='' WRECKS_MAX_DEPTH=''
  # shellcheck source=/dev/null
  source "$1"
}

# Splits a box, "west south east north" (or separated by SEPARATOR), into west, south, east and north; fails when it has fewer than four.
# Usage: read_box <box> [separator]
read_box() {
  IFS=${2:-$' \t\n'} read -r west south east north <<<"$1"
  [[ -n $north ]]
}
