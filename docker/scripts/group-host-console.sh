#!/usr/bin/env bash
# Runs the group host's console (its pages: signing in as a group, consenting to an app) on the Docker host at 127.0.0.1:2601 (a PDS refuses a loopback client at localhost), from the
# console build inside the pinned group-host image, with the Mac's own Node. The host sends browsers here (CONSOLE_URL in
# docker/compose.yaml), and the console hands /xrpc, /oauth, /oauth-client-metadata.json, /console and /img back to the host at :2600. Needed for a club sign-in
# (add-clubs-core 6.9); nothing else uses it. Stop it with Ctrl-C.
set -euo pipefail

cd "$(dirname "$0")/.."
# shellcheck source=../../scripts/lib/env-file.sh
source ../scripts/lib/env-file.sh
# The console's public address in device mode (GROUP_HOST_CONSOLE_URL in .env), where members' PDSes fetch its client metadata.
GROUP_HOST_CONSOLE_URL=""
[[ -f .env ]] && GROUP_HOST_CONSOLE_URL="$(env_file_get .env GROUP_HOST_CONSOLE_URL)"
# The copy goes in the repo's ignored .dev/, never the system's temp folder: docker compose cp keeps the image's old file
# times, so macOS's temp cleanup removed the files under a running console and its pages stopped loading.
dir="$PWD/../.dev/group-host-console"
rm -rf "$dir"
mkdir -p "$dir"
docker compose cp group-host:/app/. "$dir/"
cd "$dir"
PORT=2601 ORIGIN="${GROUP_HOST_CONSOLE_URL:-http://127.0.0.1:2601}" GROUP_HOST=http://localhost:2600 exec node build
