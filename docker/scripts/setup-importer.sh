#!/usr/bin/env bash
# Sets up the segment importer's service account (segments/segment-import) on the local PDS: creates importer.test if it doesn't exist and
# an app password for it, and writes SEGMENT_IMPORTER_DID, SEGMENT_IMPORTER_IDENTIFIER, SEGMENT_IMPORTER_PASSWORD and
# SEGMENT_IMPORTER_PDS_URL to docker/.env, which scripts/segment-import.sh and the AppView's run task read. A stored app password is
# kept while it still signs in. Safe to rerun, and scripts/dev.sh runs it every time, so a reset stack gets the account back. Prints its DID.
# Usage: docker/scripts/setup-importer.sh
set -euo pipefail

cd "$(dirname "$0")/.."
# shellcheck source=lib.sh
source scripts/lib.sh

pds="http://localhost:2583"
name=importer

(($# == 0)) || {
  echo "usage: setup-importer.sh" >&2
  exit 1
}

did=$(session_for "$name" "$pds" | jq -r .did)

ensure_app_password "$name" "$pds" SEGMENT_IMPORTER_PASSWORD importer
[[ ${SEGMENT_IMPORTER_IDENTIFIER:-} == "$name.test" ]] || set_env SEGMENT_IMPORTER_IDENTIFIER "$name.test"
[[ -n ${SEGMENT_IMPORTER_PDS_URL:-} ]] || set_env SEGMENT_IMPORTER_PDS_URL "$pds"
[[ ${SEGMENT_IMPORTER_DID:-} == "$did" ]] || set_env SEGMENT_IMPORTER_DID "$did"
echo "$did"
