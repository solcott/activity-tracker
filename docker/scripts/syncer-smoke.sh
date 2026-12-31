#!/usr/bin/env bash
# Spike for add-activity-visibility: checks that a service with its own did:web can sync an atproto Spaces space on the local
# PDS. Starts a stub (syncer-smoke.py) on a second quick tunnel, so the PDS can resolve its DID document and reach the
# confirmRegistration and notifySpaceUpdate endpoint its registration names, then runs the check as <name>.test. --blob also
# round-trips a blob through a space record.
# Usage: docker/scripts/syncer-smoke.sh alice [--blob] [pds-url]
set -euo pipefail

cd "$(dirname "$0")/.."
# shellcheck source=lib.sh
source scripts/lib.sh
# shellcheck source=../../scripts/lib/cloudflared.sh
source ../scripts/lib/cloudflared.sh

name="${1:?usage: syncer-smoke.sh <name> [--blob] [pds-url]}"
shift
blob=""
if [[ ${1:-} == --blob ]]; then
  blob="--blob"
  shift
fi
pds="${1:-http://localhost:2583}"
stub_port=8099
metrics_port=20299

command -v cloudflared >/dev/null || {
  echo "cloudflared not installed: brew install cloudflared" >&2
  exit 1
}
log=$(mktemp -t syncer-smoke-tunnel)
cloudflared tunnel --url "http://localhost:$stub_port" --metrics "127.0.0.1:$metrics_port" >"$log" 2>&1 &
tunnel_pid=$!
trap 'kill $tunnel_pid 2>/dev/null || true' EXIT

# The quick tunnel's hostname, from cloudflared's metrics; sets $host.
tunnel_reports_host() {
  host=$(quick_tunnel_host "$metrics_port")
  [[ -n $host ]]
}
# Whether the hostname resolves publicly, so no resolver (the PDS's included) caches an NXDOMAIN by looking it up too early.
host_resolves() { [[ -n $(tunnel_ip "$host" || true) ]]; }

host=""
retry 30 1 tunnel_reports_host || fail "cloudflared didn't report a hostname; see $log"
retry 30 1 tunnel_registered "$metrics_port" || true
retry 30 2 host_resolves || true
ok "stub tunnel https://$host"

python3 -I "$(pwd)/scripts/syncer-smoke.py" "$name" "$pds" "$host" "$stub_port" "$TEST_ACCOUNT_PASSWORD" $blob
