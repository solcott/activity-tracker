#!/usr/bin/env bash
# The AppView database's daily encrypted dump (docker/appview-backup.Dockerfile; docs/runbooks/appview-backup-restore.md, section 2).
# Streams `pg_dump -Fc` through `age` to `<BACKUP_BUCKET>/daily/appview-<date>.dump.age`, and on the 1st of a month also to
# `monthly/`, so no plaintext touches disk or leaves the host's network; then pings BACKUP_PING_URL, a dead-man's-switch check that
# alerts the operators when a day passes without one. The bucket's object lock and lifecycle rules keep and expire them (14 days for
# daily/, 92 for monthly/); this job never deletes.
#
# Environment: PGHOST, PGPORT, PGDATABASE, PGUSER, PGPASSWORD, PGSSLMODE (libpq's own); AGE_RECIPIENT (age1…); BACKUP_BUCKET
# (rclone REMOTE:BUCKET, the remote configured by RCLONE_CONFIG_<REMOTE>_*); BACKUP_PING_URL (optional locally).
set -euo pipefail

: "${PGHOST:?}" "${PGDATABASE:?}" "${PGUSER:?}" "${AGE_RECIPIENT:?}" "${BACKUP_BUCKET:?}"
[[ $AGE_RECIPIENT =~ ^age1[a-z0-9]+$ ]] || {
  echo "AGE_RECIPIENT isn't an age public key" >&2
  exit 1
}

day=$(date -u +%F)
name="appview-$day.dump.age"
daily="$BACKUP_BUCKET/daily/$name"

echo "dumping $PGDATABASE to $daily"
# pipefail: a failed pg_dump or age fails the job before the ping, so a missed day alerts.
pg_dump --format=custom --no-owner --no-privileges | age --recipient "$AGE_RECIPIENT" | rclone rcat "$daily"
size=$(rclone size --json "$daily" | sed -n 's/.*"bytes":\([0-9]*\).*/\1/p')
[[ ${size:-0} -gt 0 ]] || {
  echo "the stored dump is empty" >&2
  exit 1
}
echo "stored $size bytes"

if [[ $(date -u +%d) == 01 ]]; then
  rclone copyto "$daily" "$BACKUP_BUCKET/monthly/$name"
  echo "kept as this month's"
fi

if [[ -n ${BACKUP_PING_URL:-} ]]; then
  curl --fail --silent --show-error --max-time 10 --retry 3 "$BACKUP_PING_URL" >/dev/null
fi
