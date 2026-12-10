#!/usr/bin/env bash
# Checks that the local PDS serves atproto Spaces: as <name>.test, creates (or reuses) a member-list space, writes a record into it,
# reads it back as the owner, confirms an anonymous read is refused, and deletes the record. Safe to rerun.
# Usage: docker/scripts/spaces-smoke.sh alice [pds-url]
set -euo pipefail

cd "$(dirname "$0")/.."
# shellcheck source=lib.sh
source scripts/lib.sh

name="${1:?usage: spaces-smoke.sh <name> [pds-url]}"
pds="${2:-http://localhost:2583}"
space_type="app.activitytracker.smoke"
collection="app.activitytracker.smoke.note"

urlencode() { jq -rn --arg u "$1" '$u|@uri'; }
# shellcheck disable=SC2016 # JSON's "$type", not a shell expansion
policy='{"$type": "com.atproto.memberspace.policy"}'

session=$(post "$pds" com.atproto.server.createSession \
  -d "$(jq -n --arg id "$name.test" --arg pw "$TEST_ACCOUNT_PASSWORD" '{identifier: $id, password: $pw}')")
did=$(jq -r .did <<<"$session")
auth=(-H "Authorization: Bearer $(jq -r .accessJwt <<<"$session")")
space="at:space/$did/$space_type/smoke"
echo "ok   signed in as $name.test ($did)"

XRPC_ALLOW="SpaceAlreadyExists"
created=$(post "$pds" com.atproto.space.createSpace "${auth[@]}" \
  -d "$(jq -n --arg type "$space_type" --argjson policy "$policy" '{spaceType: $type, skey: "smoke", policy: $policy}')")
XRPC_ALLOW=""
[[ $created == *SpaceAlreadyExists* ]] && echo "ok   createSpace: already exists" || echo "ok   createSpace: $(jq -r '.space // empty' <<<"$created")"

xrpc "$pds" com.atproto.space.getSpace GET "${auth[@]}" -G --data "space=$(urlencode "$space")" >/dev/null
echo "ok   getSpace"

marker="smoke-$(date +%s)"
post "$pds" com.atproto.space.putRecord "${auth[@]}" -d "$(jq -n --arg space "$space" --arg did "$did" --arg collection "$collection" \
  --arg marker "$marker" '{space: $space, repo: $did, collection: $collection, rkey: "self", record: {"$type": $collection, text: $marker}}')" \
  >/dev/null
echo "ok   putRecord"

query=(-G --data "space=$(urlencode "$space")" --data "repo=$did" --data "collection=$collection" --data "rkey=self")
record=$(xrpc "$pds" com.atproto.space.getRecord GET "${auth[@]}" "${query[@]}")
[[ $record == *"\"text\":\"$marker\""* ]] || {
  echo "FAIL com.atproto.space.getRecord: value didn't round-trip: ${record:0:300}" >&2
  exit 1
}
echo "ok   getRecord as owner"

XRPC_ALLOW="AuthMissing AuthRequired"
anonymous=$(xrpc "$pds" com.atproto.space.getRecord GET "${query[@]}")
XRPC_ALLOW=""
[[ $anonymous == *'"error"'* ]] || {
  echo "FAIL com.atproto.space.getRecord: anonymous read wasn't refused" >&2
  exit 1
}
echo "ok   getRecord refused without credentials"

post "$pds" com.atproto.space.deleteRecord "${auth[@]}" -d "$(jq -n --arg space "$space" --arg did "$did" --arg collection "$collection" \
  '{space: $space, repo: $did, collection: $collection, rkey: "self"}')" >/dev/null
echo "ok   deleteRecord"

# Space deletion (leave-activity-tracker): a throwaway space per run, so the space above stays for the other checks.
gone="at:space/$did/$space_type/gone-$(date +%s)"
post "$pds" com.atproto.space.createSpace "${auth[@]}" \
  -d "$(jq -n --arg type "$space_type" --arg skey "${gone##*/}" --argjson policy "$policy" '{spaceType: $type, skey: $skey, policy: $policy}')" \
  >/dev/null
post "$pds" com.atproto.space.deleteSpace "${auth[@]}" -d "$(jq -n --arg space "$gone" '{space: $space}')" >/dev/null
echo "ok   deleteSpace"
post "$pds" com.atproto.space.deleteSpace "${auth[@]}" -d "$(jq -n --arg space "$gone" '{space: $space}')" >/dev/null
echo "ok   deleteSpace again is a no-op"
XRPC_ALLOW="SpaceNotFound"
after=$(xrpc "$pds" com.atproto.space.getSpace GET "${auth[@]}" -G --data "space=$(urlencode "$gone")")
XRPC_ALLOW=""
[[ $after == *SpaceNotFound* || $after == *deleted* ]] || {
  echo "FAIL com.atproto.space.getSpace: deleted space still served: ${after:0:300}" >&2
  exit 1
}
echo "ok   getSpace after deleteSpace: ${after:0:80}"
echo "Spaces smoke check passed on $pds"
