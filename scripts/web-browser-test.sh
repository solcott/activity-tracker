#!/usr/bin/env bash
# The web app's production build in a real browser (dev/web-hosting): packs the site Gradle built into the image that serves it
# (docker/web.Dockerfile), runs that image, and opens it in the Chrome installed here (webApp/browserTest). CI's `web` job runs both.
#
#   ./gradlew :webApp:wasmJsBrowserDistribution -Pactivitytracker.productionHost=appview.at.internal
#   scripts/web-browser-test.sh
#
# --signed-in runs what an athlete does signed in instead, against a PDS, relay and AppView of its own (webApp/browserTest/stack), which
# needs the AppView built too. It takes the browsers to use; firefox and webkit are Playwright's own copies.
#
#   ./gradlew :server-appview:installDist
#   npm --prefix webApp/browserTest ci && (cd webApp/browserTest && npx playwright-core install firefox webkit)
#   scripts/web-browser-test.sh --signed-in [chromium firefox webkit]
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

signed_in=false
if [[ ${1:-} == --signed-in ]]; then
  signed_in=true
  shift
fi

site=webApp/build/dist/wasmJs/productionExecutable
if [[ ! -f $site/index.html ]]; then
  echo "No site at $site. Build it first:" >&2
  echo "  ./gradlew :webApp:wasmJsBrowserDistribution -Pactivitytracker.productionHost=appview.at.internal" >&2
  exit 1
fi
if $signed_in && [[ ! -x server/appview/build/install/server-appview/bin/server-appview ]]; then
  echo "No AppView to run. Build it first: ./gradlew :server-appview:installDist" >&2
  exit 1
fi

image=activity-tracker-web:browser-test
docker build -f docker/web.Dockerfile --build-context "site=$site" -t "$image" .
npm --prefix webApp/browserTest ci --no-audit --no-fund

if $signed_in; then
  stack=webApp/browserTest/stack
  env_file=$(mktemp)
  # Both run from the trap.
  # shellcheck disable=SC2329
  compose() { docker compose -f "$stack/compose.yaml" --env-file "$env_file" "$@"; }
  # shellcheck disable=SC2329
  stop_stack() {
    local status=$?
    if ((status != 0)); then compose logs --tail 40 appview pds relay jetstream gateway >&2 || true; fi
    compose down --volumes --timeout 1 >/dev/null 2>&1 || true
    rm -f "$env_file"
  }
  trap stop_stack EXIT
  "$stack/up.sh" "$env_file"
  set -a
  # shellcheck disable=SC1090
  source "$env_file"
  set +a
  failed=0
  for browser in "${@:-chromium}"; do
    echo "== $browser"
    BROWSER=$browser npm --prefix webApp/browserTest run test:signed-in || failed=1
  done
  exit "$failed"
fi

# A free port, so a run never meets another's. As locked down as a host could run it.
container=$(docker run -d --rm --read-only --cap-drop ALL -p 127.0.0.1::8080 "$image")
trap 'docker stop --time 1 "$container" >/dev/null' EXIT
address=$(docker port "$container" 8080/tcp)
if ! curl -fsS --retry 20 --retry-delay 1 --retry-all-errors -o /dev/null "http://$address/"; then
  docker logs "$container" >&2
  exit 1
fi

SITE_URL="http://$address" npm --prefix webApp/browserTest test
