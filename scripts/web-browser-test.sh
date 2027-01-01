#!/usr/bin/env bash
# The web app's production build in a real browser (dev/web-hosting): packs the site Gradle built into the image that serves it
# (docker/web.Dockerfile), runs that image, and opens it in the Chrome installed here (webApp/browserTest). CI's `web` job runs it.
#
#   ./gradlew :webApp:wasmJsBrowserDistribution -Pactivitytracker.productionHost=appview.example.test
#   scripts/web-browser-test.sh
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

site=webApp/build/dist/wasmJs/productionExecutable
if [[ ! -f $site/index.html ]]; then
  echo "No site at $site. Build it first:" >&2
  echo "  ./gradlew :webApp:wasmJsBrowserDistribution -Pactivitytracker.productionHost=appview.example.test" >&2
  exit 1
fi

image=activity-tracker-web:browser-test
docker build -f docker/web.Dockerfile --build-context "site=$site" -t "$image" .

# A free port, so a run never meets another's. As locked down as a host could run it.
container=$(docker run -d --rm --read-only --cap-drop ALL -p 127.0.0.1::8080 "$image")
trap 'docker stop --time 1 "$container" >/dev/null' EXIT
address=$(docker port "$container" 8080/tcp)
if ! curl -fsS --retry 20 --retry-delay 1 --retry-all-errors -o /dev/null "http://$address/"; then
  docker logs "$container" >&2
  exit 1
fi

npm --prefix webApp/browserTest ci --no-audit --no-fund
SITE_URL="http://$address" npm --prefix webApp/browserTest test
