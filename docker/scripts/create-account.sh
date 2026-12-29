#!/usr/bin/env bash
# Creates <name>.test on the local PDS and seeds an athlete profile record.
# Usage: docker/scripts/create-account.sh alice
set -euo pipefail

cd "$(dirname "$0")/.."
# shellcheck source=lib.sh
source scripts/lib.sh

name="${1:?usage: create-account.sh <name>}"
handle="${name}.test"
pds="http://localhost:2583"

session=$(create_account "$name" "$pds")

did=$(jq -r .did <<<"$session")
jwt=$(jq -r .accessJwt <<<"$session")

post "$pds" com.atproto.repo.putRecord -H "Authorization: Bearer $jwt" -d "$(jq -n --arg did "$did" --arg name "$name" '{
  repo: $did, collection: "app.activitytracker.actor.profile", rkey: "self", validate: false,
  record: {"$type": "app.activitytracker.actor.profile", displayName: $name}}')" >/dev/null

echo "Created $handle ($did). Sign in with handle '$handle' and TEST_ACCOUNT_PASSWORD from docker/.env."
