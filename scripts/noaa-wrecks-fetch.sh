#!/usr/bin/env bash
# Downloads NOAA's charted wreck points in a box (sites/site-import) from ENC Direct to GIS, the Office of Coast Survey's live chart layers
# (AWOIS, the older wreck database, is retired): for each scale band, harbour to general, its <Band>.Wreck_point layer's points that have
# a chart name (OBJNAM) or a chart note (INFORM), in WGS 84, page by page, each tagged with its band. NOAA chart data is in the US public
# domain. The result is one GeoJSON text sequence that `extract-sites --wrecks` reads; it is written beside its target and moved into
# place only once complete, so a failed download never leaves a partial file.
#
#   scripts/noaa-wrecks-fetch.sh "<west> <south> <east> <north>" <out.geojsonl>
#
# Needs curl and jq. scripts/segment-fetch.sh <region> --wrecks runs it over the preset's SITES_BBOX, or else its BBOX.
set -euo pipefail

[[ $# -eq 2 ]] || {
  echo "usage: scripts/noaa-wrecks-fetch.sh \"<west> <south> <east> <north>\" <out.geojsonl>" >&2
  exit 2
}
read -r west south east north <<<"$1"
[[ -n "${north:-}" ]] || {
  echo "the box is west south east north, in degrees" >&2
  exit 2
}
out="$2"

missing=()
command -v curl >/dev/null || missing+=("curl")
command -v jq >/dev/null || missing+=("jq (brew install jq)")
if [[ ${#missing[@]} -gt 0 ]]; then
  printf 'Install first: %s\n' "${missing[@]}" >&2
  exit 1
fi

base="${NOAA_ENC_DIRECT:-https://encdirect.noaa.gov/arcgis/rest/services/encdirect}"
size="${NOAA_PAGE_SIZE:-1000}"
where=$(jq -rn '"OBJNAM IS NOT NULL OR INFORM IS NOT NULL" | @uri')
fields="OBJL,OBJNAM,INFORM,CATWRK,VALSOU,WATLEV,DSNM"

rm -f "$out.part"
: >"$out.part"
for band in harbour approach coastal general; do
  service="$base/enc_$band/MapServer"
  # Layer ids differ per band and may change between chart loads, so the layer is found by name, with its object id field, which some
  # bands name OBJECTID and others don't, for a stable page order.
  layer='' oid=''
  # Fetched on its own first: a failure inside the process substitution below would read as a missing layer.
  layers=$(curl -fsSL --retry 3 "$service/layers?f=json") || {
    echo "$service/layers didn't answer; nothing written" >&2
    rm -f "$out.part"
    exit 1
  }
  read -r layer oid < <(jq -r '[.layers[]? | select(.name | endswith(".Wreck_point"))][0] // empty | "\(.id) \([.fields[]? | select(.type == "esriFieldTypeOID") | .name][0])"' <<<"$layers") || true
  [[ -n "${layer:-}" && -n "${oid:-}" && "$oid" != null ]] || {
    echo "$service has no Wreck_point layer; nothing written" >&2
    rm -f "$out.part"
    exit 1
  }
  offset=0
  count=0
  while :; do
    page=$(curl -fsSL --retry 3 "$service/$layer/query?where=$where&outFields=$fields&geometry=$west,$south,$east,$north&geometryType=esriGeometryEnvelope&inSR=4326&spatialRel=esriSpatialRelIntersects&outSR=4326&orderByFields=$oid&resultOffset=$offset&resultRecordCount=$size&f=geojson")
    # An error page or a body that isn't a feature collection ends the run before anything is moved into place.
    rows=$(jq -e '.features | arrays | length' <<<"$page") || {
      echo "$service/$layer answered without features: $(head -c 300 <<<"$page")" >&2
      rm -f "$out.part"
      exit 1
    }
    jq -c --arg band "$band" '.features[] | .properties.band = $band' <<<"$page" >>"$out.part"
    count=$((count + rows))
    # The server caps a page at its own maxRecordCount, which may be under $size: it says more are left with exceededTransferLimit (at
    # the top level, or in properties in some versions), so a short page ends the band only when that's absent. The next page starts
    # after the rows actually returned.
    more=$(jq -r '(.exceededTransferLimit // .properties.exceededTransferLimit // false) | tostring' <<<"$page")
    [[ $rows -gt 0 && ($more == true || $rows -eq $size) ]] || break
    offset=$((offset + rows))
  done
  echo "    $band: $count named or noted wreck points"
done
mv "$out.part" "$out"
features=$(wc -l <"$out" | tr -d ' ')
echo "    $out ($features wreck points)"
# An outage often answers with no features rather than an error; a box with no charted coast has none either.
[[ $features -gt 0 ]] || echo "    warning: no NOAA wreck points in the box; check ENC Direct if the box has coast" >&2
