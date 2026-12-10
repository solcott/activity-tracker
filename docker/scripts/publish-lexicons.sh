#!/usr/bin/env bash
# Publishes the repo's space-type and permission-set lexicons (lexicons/**.json whose main def is "type": "space" or
# "permission-set", such as org.atgrp's for clubs) as
# com.atproto.lexicon.schema records of lexicons.test, creating that account if it doesn't exist. The
# PDS resolves space declarations from this account when PDS_LEXICON_AUTHORITY_DID names it, which
# OAuth needs to grant a space: scope. Safe to rerun. Prints the account's DID on stdout.
# Usage: docker/scripts/publish-lexicons.sh
set -euo pipefail

cd "$(dirname "$0")/.."
# shellcheck source=lib.sh
source scripts/lib.sh

name="lexicons"
pds="http://localhost:2583"

session=$(session_for "$name" "$pds")
did=$(jq -r .did <<<"$session")
auth=(-H "Authorization: Bearer $(jq -r .accessJwt <<<"$session")")

published=()
while IFS= read -r file; do
  case $(jq -r '.defs.main.type' "$file") in space | permission-set) ;; *) continue ;; esac
  id=$(jq -r .id "$file")
  post "$pds" com.atproto.repo.putRecord "${auth[@]}" -d "$(jq -c --arg did "$did" '{repo: $did,
    collection: "com.atproto.lexicon.schema", rkey: .id, validate: false, record: ({"$type": "com.atproto.lexicon.schema"} + .)}' "$file")" >/dev/null
  echo "published $id" >&2
  published+=("$id")
done < <(find ../lexicons -name '*.json' | sort)

((${#published[@]} > 0)) || {
  echo "FAIL no space lexicons found under lexicons/" >&2
  exit 1
}

# The PDS keeps each declaration it resolved in its database, across restarts, and grants new sessions' space: scopes from that
# copy until it refreshes on its own schedule, so a collection added here would be refused as ScopeMissingError. Drop the
# copies of what was just published; the next sign-in resolves them again.
docker compose -f compose.yaml exec -T -w /app/node_modules/@atproto/pds pds node -e '
  const db = new (require("better-sqlite3"))("/pds/account.sqlite")
  const drop = db.prepare("delete from lexicon where nsid = ?")
  for (const nsid of process.argv.slice(1)) drop.run(nsid)
' "${published[@]}"
echo "$did"
