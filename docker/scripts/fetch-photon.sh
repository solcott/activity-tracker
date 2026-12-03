#!/usr/bin/env bash
# Fetches Photon (komoot/photon, Apache-2.0) and GraphHopper's US database dump (OpenStreetMap data, ODbL 1.0) for the local
# stack's opt-in place search (openspec add-clubs-core design D10), into build/photon:
#
#   docker/scripts/fetch-photon.sh            # about 10.5 GB to download, more once unpacked
#   docker compose -f docker/compose.yaml --profile places up -d photon
#
# Downloads resume where they stopped; a finished step is skipped when run again.
set -euo pipefail

PHOTON_VERSION=1.3.0
JAR_URL="https://github.com/komoot/photon/releases/download/${PHOTON_VERSION}/photon-${PHOTON_VERSION}.jar"
DUMP_URL="https://download1.graphhopper.com/public/north-america/usa/photon-db-usa-1.0-latest.tar.bz2"

root="$(cd "$(dirname "$0")/../.." && pwd)"
dir="${PHOTON_DIR:-$root/build/photon}"
mkdir -p "$dir"

if [[ ! -f "$dir/photon.jar" ]]; then
  echo "Fetching Photon ${PHOTON_VERSION}"
  curl -fL --retry 3 -o "$dir/photon.jar.part" "$JAR_URL"
  mv "$dir/photon.jar.part" "$dir/photon.jar"
fi

if [[ ! -d "$dir/photon_data" ]]; then
  dump="$dir/photon-db-usa.tar.bz2"
  echo "Fetching the US database dump (about 10.5 GB) to $dump"
  curl -fL --retry 3 -C - -o "$dump" "$DUMP_URL"
  echo "Unpacking"
  if command -v pbzip2 >/dev/null; then
    pbzip2 -dc "$dump" | tar -x -C "$dir"
  else
    tar -xjf "$dump" -C "$dir"
  fi
  rm "$dump"
fi

echo "Photon is ready in $dir. Start it with: docker compose -f docker/compose.yaml --profile places up -d photon"
