#!/usr/bin/env bash
# Describes a public trail dataset for writing a mapped dataset's mapping file (segments/trail-datasets), and writes nothing:
# - an ArcGIS feature layer: its fields with their types and coded values, its feature count, its geometry type, and the licence and
#   credit text its item publishes, with HTML stripped;
# - a dataset on a Socrata open data portal: its columns with their types, its line column, its row count and last update, the distinct
#   values (with counts) of each text column with at most 20 of them, and its stated licence and attribution. A link-only asset, which has
#   no rows, is reported as one.
#
#   scripts/segment-dataset-probe.sh <layer-url>
#   scripts/segment-dataset-probe.sh <portal-host> <dataset-id>
#   scripts/segment-dataset-probe.sh <socrata-url>
#
# The layer URL ends in /FeatureServer/<n> or /MapServer/<n>, such as Draper City's trails:
#   https://services2.arcgis.com/nAPVXppTJAHM40Se/arcgis/rest/services/Draper_City_Trails_view/FeatureServer/1
# A Socrata dataset is its portal's host and its four-by-four id, such as Denver's trails: data.colorado.gov hmjx-udkf, or any of the
# portal's URLs for it (https://data.colorado.gov/resource/hmjx-udkf.json).
#
# Needs curl and jq. Check the licence text yourself: the mapping must name an open licence the importer accepts (CC0-1.0, PDDL-1.0,
# public-domain, CC-BY-4.0 or ODC-By-1.0), and a layer published with only a disclaimer has none.
set -euo pipefail

usage() {
  echo "usage: scripts/segment-dataset-probe.sh <layer-url> | <portal-host> <dataset-id> | <socrata-url>" >&2
  exit 2
}
[[ $# -eq 1 || $# -eq 2 ]] || usage
socrata_id='[a-z0-9]{4}-[a-z0-9]{4}'
host='' dataset='' layer=''
if [[ $# -eq 2 ]]; then
  host="$1" dataset="$2"
  [[ "$dataset" =~ ^$socrata_id$ ]] || {
    echo "Not a Socrata dataset id: $dataset (it is xxxx-xxxx)" >&2
    exit 2
  }
elif [[ "$1" =~ /(FeatureServer|MapServer)/[0-9]+/?$ ]]; then
  layer="${1%/}"
elif [[ "$1" =~ ^https?://([^/]+)/.*/($socrata_id)([./?]|$) ]]; then
  host="${BASH_REMATCH[1]}" dataset="${BASH_REMATCH[2]}"
else
  echo "Not a layer URL or a Socrata dataset: $1 (a layer URL ends in /FeatureServer/<n> or /MapServer/<n>)" >&2
  exit 2
fi
missing=()
command -v curl >/dev/null || missing+=("curl")
command -v jq >/dev/null || missing+=("jq (brew install jq)")
if [[ ${#missing[@]} -gt 0 ]]; then
  printf 'Install first: %s\n' "${missing[@]}" >&2
  exit 1
fi

fetch() { curl -fsSL --retry 3 "$1"; }
# Text with its HTML tags dropped, entities for spaces and ampersands decoded, and runs of blank lines squeezed.
plain() { sed -e 's/<[^>]*>/ /g' -e 's/&nbsp;/ /g' -e 's/&amp;/\&/g' -e 's/&quot;/"/g' -e "s/&#39;/'/g" | tr -s ' ' | sed 's/^ //' | cat -s; }

# A Socrata dataset, through its metadata and SoQL queries on its resource endpoint.
if [[ -n "$dataset" ]]; then
  meta=$(fetch "https://$host/api/views/$dataset.json")
  soql() { curl -fsSL --retry 3 -G "https://$host/resource/$dataset.json" --data-urlencode "\$query=$1"; }
  echo "Dataset:   $(jq -r '.name' <<<"$meta") (https://$host/d/$dataset)"
  echo "Type:      $(jq -r '.viewType' <<<"$meta")"
  if [[ "$(jq -r '.viewType' <<<"$meta")" != tabular ]]; then
    echo
    echo "A link to another page, not a dataset: it has no rows to import."
    [[ -z "$(jq -r '.metadata.accessPoints // empty' <<<"$meta")" ]] || jq -r '.metadata.accessPoints | to_entries[] | "  \(.key): \(.value)"' <<<"$meta"
    exit 0
  fi
  echo "Geometry:  $(jq -r '[.columns[] | select(.dataTypeName | test("line|point|polygon")) | "\(.fieldName) (\(.dataTypeName))"] | join(", ") | if . == "" then "none" else . end' <<<"$meta")"
  echo "Rows:      $(soql 'SELECT count(*)' | jq -r '.[0].count // "unknown"')"
  updated=$(jq -r '.rowsUpdatedAt // empty' <<<"$meta")
  [[ -z "$updated" ]] || echo "Updated:   $(date -u -r "$updated" +%F 2>/dev/null || date -u -d "@$updated" +%F)"
  echo
  echo "Columns:"
  while IFS=$'\t' read -r column type; do
    line="  $column ($type)"
    if [[ "$type" == text ]]; then
      values=$(soql "SELECT \`$column\`, count(*) AS n GROUP BY \`$column\` ORDER BY n DESC LIMIT 21")
      if [[ $(jq length <<<"$values") -le 20 ]]; then
        line+=": $(jq -r --arg c "$column" '[.[] | "\((.[$c] // "") | if . == "" then "(blank)" else . end) \(.n)"] | join(", ")' <<<"$values")"
      fi
    fi
    echo "$line"
  done < <(jq -r '.columns[] | select(.fieldName | startswith(":") | not) | "\(.fieldName)\t\(.dataTypeName)"' <<<"$meta")
  echo
  echo "Licence and credit:"
  echo "  Licence: $(jq -r '.license.name // "(none)"' <<<"$meta")$(jq -r '.license.termsLink // empty | " (" + . + ")"' <<<"$meta")"
  echo "  Attribution: $(jq -r '.attribution // "(none)"' <<<"$meta")$(jq -r '.attributionLink // empty | " (" + . + ")"' <<<"$meta")"
  exit 0
fi

info=$(fetch "$layer?f=json")
if jq -e '.error' >/dev/null <<<"$info"; then
  echo "The service answered an error: $(jq -r '.error.message' <<<"$info")" >&2
  exit 1
fi
count=$(fetch "$layer/query?where=1%3D1&returnCountOnly=true&f=json" | jq -r '.count // "unknown"')

echo "Layer:     $(jq -r '.name' <<<"$info")"
echo "Geometry:  $(jq -r '.geometryType | sub("^esriGeometry"; "") | ascii_downcase' <<<"$info")"
echo "Features:  $count"
echo "Page size: $(jq -r '.maxRecordCount // "unknown"' <<<"$info") (pagination: $(jq -r '.advancedQueryCapabilities.supportsPagination // "unknown"' <<<"$info"))"
edited=$(jq -r '.editingInfo.lastEditDate // empty' <<<"$info")
[[ -z "$edited" ]] || echo "Edited:    $(date -u -r $((edited / 1000)) +%F 2>/dev/null || date -u -d "@$((edited / 1000))" +%F)"
echo
echo "Fields:"
jq -r '.fields[] | "  \(.name) (\(.type | sub("^esriFieldType"; "")))" +
  (if .domain.codedValues then ": " + ([.domain.codedValues[] | if (.code | tostring) == .name then .name else "\(.code)=\(.name)" end] | join(", ")) else "" end)' <<<"$info"

# The layer's own copyright text, then its item's licence and credit, found through the service's serviceItemId.
echo
echo "Licence and credit:"
copyright=$(jq -r '.copyrightText // empty' <<<"$info")
[[ -z "$copyright" ]] || echo "  Layer copyright: $(plain <<<"$copyright")"
service="${layer%/*}"
item=$(fetch "$service?f=json" | jq -r '.serviceItemId // empty')
if [[ -n "$item" ]]; then
  portal="https://www.arcgis.com/sharing/rest/content/items/$item"
  details=$(fetch "$portal?f=json")
  echo "  Item: https://www.arcgis.com/home/item.html?id=$item"
  echo "  Credits: $(jq -r '.accessInformation // "(none)"' <<<"$details" | plain)"
  echo "  Licence:"
  jq -r '.licenseInfo // "(none)"' <<<"$details" | plain | sed 's/^/    /'
else
  echo "  The service names no item; find its licence on the publisher's open data site."
fi
