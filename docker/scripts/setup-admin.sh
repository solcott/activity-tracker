#!/usr/bin/env bash
# Sets up the local admin of the AppView's admin site (admin/admin-site) on the local PDS: creates siteadmin.test if it doesn't exist and
# writes APPVIEW_ADMINS=<its DID>=operator to docker/.env, which the AppView's run task reads. Sign in at the AppView's /admin as
# siteadmin.test with TEST_ACCOUNT_PASSWORD. Safe to rerun, and scripts/dev.sh runs it every time, so a reset stack gets the account back.
# Prints its DID.
# Usage: docker/scripts/setup-admin.sh
set -euo pipefail

cd "$(dirname "$0")/.."
# shellcheck source=lib.sh
source scripts/lib.sh

pds="http://localhost:2583"
name="siteadmin" # the PDS reserves "admin" and "operator" as handles

(($# == 0)) || {
  echo "usage: setup-admin.sh" >&2
  exit 1
}

did=$(session_for "$name" "$pds" | jq -r .did)

[[ ${APPVIEW_ADMINS:-} == "$did=operator" ]] || set_env APPVIEW_ADMINS "$did=operator"
echo "$did"
