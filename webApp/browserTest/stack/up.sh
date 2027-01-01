#!/usr/bin/env bash
# Starts the signed-in browser test's network (compose.yaml), publishes our space-type and permission-set lexicons on its PDS, which a
# sign-in needs to be granted them. Writes <env-file> with keys and a password made for this run, and the addresses the test reaches the
# gateway and the PDS at (GATEWAY, PDS). signedIn.test.js makes its own athletes. scripts/web-browser-test.sh --signed-in runs it.
# Usage: webApp/browserTest/stack/up.sh <env-file>
set -euo pipefail

env_file=${1:?usage: up.sh <env-file>}
(
  umask 077
  for key in PDS_JWT_SECRET PDS_ADMIN_PASSWORD RELAY_ADMIN_PASSWORD TEST_PASSWORD; do echo "$key=$(openssl rand -hex 16)"; done
  for key in PDS_ROTATION_KEY APPVIEW_SIGNING_KEY; do echo "$key=$(openssl rand -hex 32)"; done
) >"$env_file"
env_file=$(realpath "$env_file")
cd "$(dirname "${BASH_SOURCE[0]}")"
# shellcheck disable=SC1090
source "$env_file"

compose() { docker compose -f compose.yaml --env-file "$env_file" "$@"; }

# POSTs JSON to the PDS and prints the answer. Usage: post <method> <json> [curl args...]
post() {
  local method=$1 body=$2
  shift 2
  curl -fsS -X POST -H 'Content-Type: application/json' "$@" -d "$body" "http://$pds/xrpc/$method"
}

compose up -d --wait pds
pds=$(compose port pds 2583)

session=$(post com.atproto.server.createAccount "$(jq -n --arg pw "$TEST_PASSWORD" \
  '{handle: "lexicons.test", email: "lexicons@example.test", password: $pw}')")
did=$(jq -r .did <<<"$session")
jwt=$(jq -r .accessJwt <<<"$session")
while IFS= read -r file; do
  case $(jq -r '.defs.main.type' "$file") in space | permission-set) ;; *) continue ;; esac
  post com.atproto.repo.putRecord "$(jq -c --arg did "$did" '{repo: $did, collection: "com.atproto.lexicon.schema", rkey: .id,
    validate: false, record: ({"$type": "com.atproto.lexicon.schema"} + .)}' "$file")" -H "Authorization: Bearer $jwt" >/dev/null
done < <(find ../../../lexicons -name '*.json' | sort)

# The PDS reads the lexicons' account when it starts.
export LEXICON_AUTHORITY_DID=$did
compose up -d --wait pds
# Jetstream before the AppView, which waits longer after each connection it can't make.
compose up -d --wait relay site
compose up -d jetstream
compose up -d --wait appview
{
  echo "GATEWAY=$(compose port gateway 443)"
  echo "PDS=$(compose port pds 2583)"
} >>"$env_file"
