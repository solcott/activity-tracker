# shellcheck shell=bash
# What the scripts that download open data share: scripts/boundary-fetch.sh, scripts/segment-fetch.sh, scripts/segment-dataset-probe.sh
# and scripts/noaa-wrecks-fetch.sh. Source it; it sets no shell options.

# The same allow-list the importer enforces when it reads a mapping (segments/trail-datasets).
ALLOWED_LICENSES=" CC0-1.0 PDDL-1.0 public-domain CC-BY-4.0 ODC-By-1.0 "

# ogr2ogr's flags for any layer into a GeoJSON text sequence in WGS 84: curves are linearized and dates kept as text, which the importer
# never reads, and GDAL doesn't warn about picking among datum transformations, whose differences of about a metre don't matter here.
# shellcheck disable=SC2034 # read by the scripts that source this
OGR_GEOJSONSEQ=(-f GeoJSONSeq -t_srs EPSG:4326 -nlt CONVERT_TO_LINEAR -mapFieldType "DateTime=String,Date=String,Time=String"
  -ct_opt WARN_ABOUT_DIFFERENT_COORD_OP=NO)

# The tools need_tool didn't find, which require_tools names.
MISSING_TOOLS=()

# Notes a tool that isn't installed. Usage: need_tool <command> [what to tell the user to install]
need_tool() { command -v "$1" >/dev/null || MISSING_TOOLS+=("${2:-$1}"); }

# Exits 1, listing them, when need_tool found any missing.
require_tools() {
  if [[ ${#MISSING_TOOLS[@]} -gt 0 ]]; then
    printf 'Install first: %s\n' "${MISSING_TOOLS[@]}" >&2
    exit 1
  fi
}

# Exits unless dataset ID's mapping file exists (else saying NO_MAPPING), gives that id and names an open licence. Needs jq, except to
# say the file is missing. Call it for every dataset before anything is downloaded. Usage: check_mapping <id> <mapping> <no-mapping>
check_mapping() {
  local id=$1 mapping=$2 license
  [[ -f "$mapping" ]] || {
    echo "$3" >&2
    exit 2
  }
  [[ "$(jq -r '.id // ""' "$mapping")" == "$id" ]] || {
    echo "$mapping: its id isn't $id" >&2
    exit 2
  }
  license=$(jq -r '.license // "none"' "$mapping")
  [[ "$ALLOWED_LICENSES" == *" $license "* ]] || {
    echo "$mapping: dataset $id isn't openly licensed (license $license; allowed:$ALLOWED_LICENSES); nothing downloaded" >&2
    exit 1
  }
}

# Prints FILE's size as du does, such as 12M.
file_size() { du -h "$1" | cut -f1; }

# Downloads URL to FILE only when the server's copy is newer: curl -z asks only for one newer than ours, and leaves FILE.part empty or
# absent when it isn't. Call it on its own, so set -e ends the script when curl fails. Usage: fetch_if_newer <url> <file>
fetch_if_newer() {
  local url=$1 file=$2 newer=()
  rm -f "$file.part"
  [[ -f "$file" ]] && newer=(-z "$file")
  curl -fsSL --retry 3 "${newer[@]+"${newer[@]}"}" -o "$file.part" "$url"
  if [[ -s "$file.part" ]]; then
    mv "$file.part" "$file"
  else
    rm -f "$file.part"
    echo "    unchanged since the last download"
  fi
}

# Moves the complete OUT.part into place as OUT, a GeoJSON text sequence, and prints its size and its count of NOUN. A service outage
# often answers with no features rather than an error, so none prints WARNING. Usage: finish_geojsonl <out> <noun> <warning>
finish_geojsonl() {
  local out=$1 count
  mv "$out.part" "$out"
  count=$(wc -l <"$out" | tr -d ' ')
  echo "    $out ($(file_size "$out"), $count $2)"
  [[ $count -gt 0 ]] || echo "    warning: $3" >&2
}
