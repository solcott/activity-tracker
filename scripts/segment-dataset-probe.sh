#!/usr/bin/env bash
# Describes a public ArcGIS feature layer for writing a mapped dataset's mapping file (segments/trail-datasets): its fields with their
# types and coded values, its feature count, its geometry type, and the licence and credit text its item publishes, with HTML stripped.
# It writes nothing.
#
#   scripts/segment-dataset-probe.sh <layer-url>
#
# The layer URL ends in /FeatureServer/<n> or /MapServer/<n>, such as Draper City's trails:
#   https://services2.arcgis.com/nAPVXppTJAHM40Se/arcgis/rest/services/Draper_City_Trails_view/FeatureServer/1
#
# Needs curl and jq. Check the licence text yourself: the mapping must name an open licence the importer accepts (CC0-1.0, PDDL-1.0,
# public-domain, CC-BY-4.0 or ODC-By-1.0), and a layer published with only a disclaimer has none.
set -euo pipefail

[[ $# -eq 1 ]] || {
  echo "usage: scripts/segment-dataset-probe.sh <layer-url>" >&2
  exit 2
}
layer="${1%/}"
[[ "$layer" =~ /(FeatureServer|MapServer)/[0-9]+$ ]] || {
  echo "Not a layer URL: $layer (it ends in /FeatureServer/<n> or /MapServer/<n>)" >&2
  exit 2
}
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
