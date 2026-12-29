#!/usr/bin/env bash
# Restore drill for the AppView's Postgres (docs/runbooks/appview-backup-restore.md) against the local Docker stack: takes an
# encrypted logical dump of the appview database, restores it into a scratch database in the same container, checks the restore
# against the source (Flyway's latest applied migration, the installed extensions, every table's row count), then drops the
# scratch database. Starts appview-db if it isn't running. Safe to rerun: a scratch database left by an interrupted run is replaced.
#
# Encryption: age when installed, to AGE_RECIPIENT and decrypted with the AGE_IDENTITY file, or to a throwaway key pair made for
# this run when AGE_RECIPIENT is unset. Without age, openssl AES-256-CBC with PBKDF2 under APPVIEW_BACKUP_PASSPHRASE, or a random
# throwaway passphrase when it is unset. The dump exists only encrypted, in a temp folder removed on exit.
#
#   scripts/appview-restore-drill.sh
#   APPVIEW_BACKUP_PASSPHRASE=... scripts/appview-restore-drill.sh
#   AGE_RECIPIENT=age1... AGE_IDENTITY=~/keys/appview-backup.txt scripts/appview-restore-drill.sh
set -euo pipefail
cd "$(dirname "$0")/.."

COMPOSE=(docker compose -f docker/compose.yaml)
SERVICE="${DRILL_SERVICE:-appview-db}"
DB_USER="${DRILL_DB_USER:-appview}"
SOURCE_DB="${DRILL_SOURCE_DB:-appview}"
SCRATCH_DB="${DRILL_SCRATCH_DB:-appview_restore_drill}"
PBKDF2_ITER=600000

step() { printf '==> %s\n' "$*"; }
die() {
  printf 'error: %s\n' "$*" >&2
  exit 1
}

# The scratch database is dropped, so it must never name the source or anything else in the container.
[[ $SCRATCH_DB =~ ^[a-z_][a-z0-9_]*_restore_drill$ ]] || die "DRILL_SCRATCH_DB must be a plain name ending in _restore_drill"
[[ $SOURCE_DB =~ ^[a-z_][a-z0-9_]*$ ]] || die "DRILL_SOURCE_DB must be a plain database name"
command -v docker >/dev/null || die "docker isn't installed"

# Notices (such as DROP ... IF EXISTS skipping) are noise here; warnings and errors still show.
in_db() { "${COMPOSE[@]}" exec -T -e PGOPTIONS="-c client_min_messages=warning" "$SERVICE" "$@"; }
psql_in() {
  local db=$1
  shift
  in_db psql -X -q -A -t -v ON_ERROR_STOP=1 -U "$DB_USER" -d "$db" "$@"
}

WORK="$(mktemp -d)"
cleanup() {
  psql_in postgres -c "DROP DATABASE IF EXISTS $SCRATCH_DB WITH (FORCE)" >/dev/null 2>&1 || true
  rm -rf "$WORK"
}
trap cleanup EXIT

# Each public table and its row count, one "table count" line each, sorted by table.
counts() {
  local sql
  sql="$(psql_in "$1" -c "SELECT string_agg(format('SELECT %L, count(*) FROM %I', tablename, tablename), ' UNION ALL ')
    FROM pg_tables WHERE schemaname = 'public'")"
  [[ -n $sql ]] || die "$1 has no tables"
  psql_in "$1" -F ' ' -c "$sql ORDER BY 1"
}
migration() {
  psql_in "$1" -c "SELECT version || ' (' || count(*) OVER () || ' applied)' FROM flyway_schema_history WHERE success
    ORDER BY installed_rank DESC LIMIT 1"
}
extensions() { psql_in "$1" -c "SELECT string_agg(extname || ' ' || extversion, ', ' ORDER BY extname) FROM pg_extension"; }

step "Postgres ($SERVICE)"
if [[ -z "$("${COMPOSE[@]}" ps -q --status running "$SERVICE" 2>/dev/null)" ]]; then
  echo "    starting it"
fi
# Starts it when stopped and waits for its pg_isready healthcheck; --no-recreate leaves an existing container as it is.
up=$("${COMPOSE[@]}" up -d --no-recreate --wait --wait-timeout 60 "$SERVICE" 2>&1) || {
  printf '%s\n' "$up" >&2
  die "$SERVICE isn't accepting connections"
}
in_db pg_isready -q -U "$DB_USER" -d "$SOURCE_DB" || die "$SERVICE isn't accepting connections"
[[ "$(psql_in "$SOURCE_DB" -c "SELECT to_regclass('public.flyway_schema_history') IS NOT NULL")" == t ]] ||
  die "$SOURCE_DB has no Flyway history: start the AppView once so it migrates"

if command -v age >/dev/null; then
  if [[ -n ${AGE_RECIPIENT:-} ]]; then
    [[ -r ${AGE_IDENTITY:-} ]] || die "AGE_RECIPIENT needs AGE_IDENTITY, the identity file that decrypts it"
    recipient="$AGE_RECIPIENT"
    identity="$AGE_IDENTITY"
    method="age, to AGE_RECIPIENT"
  else
    age-keygen -o "$WORK/drill-identity.txt" 2>/dev/null
    recipient="$(age-keygen -y "$WORK/drill-identity.txt")"
    identity="$WORK/drill-identity.txt"
    method="age, to a throwaway key pair"
  fi
  encrypt() { age -r "$recipient"; }
  decrypt() { age -d -i "$identity"; }
else
  command -v openssl >/dev/null || die "neither age nor openssl is installed"
  if [[ -n ${APPVIEW_BACKUP_PASSPHRASE:-} ]]; then
    passphrase="$APPVIEW_BACKUP_PASSPHRASE"
    method="openssl AES-256-CBC + PBKDF2, under APPVIEW_BACKUP_PASSPHRASE"
  else
    passphrase="$(openssl rand -hex 32)"
    method="openssl AES-256-CBC + PBKDF2, under a throwaway passphrase (age isn't installed)"
  fi
  # The passphrase reaches openssl through its environment only, never its arguments.
  encrypt() { DRILL_PASSPHRASE="$passphrase" openssl enc -aes-256-cbc -pbkdf2 -iter "$PBKDF2_ITER" -salt -pass env:DRILL_PASSPHRASE; }
  decrypt() { DRILL_PASSPHRASE="$passphrase" openssl enc -d -aes-256-cbc -pbkdf2 -iter "$PBKDF2_ITER" -pass env:DRILL_PASSPHRASE; }
fi

step "Encrypted dump of $SOURCE_DB ($method)"
counts "$SOURCE_DB" >"$WORK/before"
dump="$WORK/$SOURCE_DB.dump.enc"
started=$SECONDS
in_db pg_dump -U "$DB_USER" -d "$SOURCE_DB" -Fc | encrypt >"$dump"
counts "$SOURCE_DB" >"$WORK/after"
[[ "$(head -c 5 "$dump")" != PGDMP ]] || die "the dump file isn't encrypted"
echo "    $(wc -c <"$dump" | tr -d ' ') bytes in $((SECONDS - started)) s"

step "Restore into $SCRATCH_DB"
psql_in postgres -c "DROP DATABASE IF EXISTS $SCRATCH_DB WITH (FORCE)" >/dev/null
psql_in postgres -c "CREATE DATABASE $SCRATCH_DB" >/dev/null
started=$SECONDS
decrypt <"$dump" | in_db pg_restore -U "$DB_USER" -d "$SCRATCH_DB" --no-owner --no-privileges --exit-on-error
echo "    restored in $((SECONDS - started)) s"
counts "$SCRATCH_DB" >"$WORK/restored"

step "Compare"
failed=0
source_migration="$(migration "$SOURCE_DB")"
restored_migration="$(migration "$SCRATCH_DB")"
if [[ $source_migration == "$restored_migration" ]]; then
  echo "    Flyway: $restored_migration"
else
  echo "    MISMATCH Flyway: source $source_migration, restored $restored_migration"
  failed=1
fi
source_extensions="$(extensions "$SOURCE_DB")"
restored_extensions="$(extensions "$SCRATCH_DB")"
if [[ $source_extensions == "$restored_extensions" ]]; then
  echo "    extensions: $restored_extensions"
else
  echo "    MISMATCH extensions: source $source_extensions, restored $restored_extensions"
  failed=1
fi
# A table the AppView wrote to while the dump ran counted differently before and after it: its restored count must lie between
# the two. Every other table must match exactly.
awk '
  FILENAME == ARGV[1] { before[$1] = $2; next }
  FILENAME == ARGV[2] { after[$1] = $2; next }
  { restored[$1] = $2 }
  END {
    for (t in restored) if (!(t in before)) { print "    MISMATCH " t ": restored but not in the source"; bad = 1 }
    for (t in before) {
      tables++
      lo = before[t] + 0; hi = (t in after) ? after[t] + 0 : lo
      if (lo > hi) { x = lo; lo = hi; hi = x }
      if (!(t in restored)) { print "    MISMATCH " t ": missing from the restore"; bad = 1; continue }
      r = restored[t] + 0
      rows += r
      if (r < lo || r > hi) { print "    MISMATCH " t ": source " before[t] ", restored " r; bad = 1 }
      else if (lo != hi) { print "    " t ": written during the dump (" before[t] " -> " after[t] "), restored " r; moved++ }
    }
    printf "    %d tables, %d rows checked%s\n", tables, rows, moved ? " (" moved " written during the dump)" : ""
    exit bad
  }
' "$WORK/before" "$WORK/after" "$WORK/restored" || failed=1

step "Drop $SCRATCH_DB"
psql_in postgres -c "DROP DATABASE $SCRATCH_DB WITH (FORCE)" >/dev/null

if ((failed)); then
  die "the restore doesn't match the source"
fi
echo "Restore drill passed."
