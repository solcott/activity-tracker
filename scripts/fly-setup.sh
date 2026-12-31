#!/usr/bin/env bash
# One-time setup of the production AppView on Fly.io (dev/production-deploy; docs/runbooks/appview-production.md). It creates paid
# resources, so an operator runs it, logged in with `flyctl auth login`; it asks before creating each one. Every step checks first,
# so re-running only does what is missing. Nothing it is given or generates is written to a tracked file.
#
#   scripts/fly-setup.sh --app NAME --host HOSTNAME [options]
#
#   --app NAME             the Fly app (also the FLY_APP repository variable)
#   --host HOSTNAME        the AppView's public hostname: its URL is https://HOSTNAME and its identity did:web:HOSTNAME, which every
#                          athlete space's policy names, so choose it once
#   --org SLUG             Fly organization (default: personal)
#   --cluster ID           an existing Managed Postgres cluster; without it, one is created (Developer plan, iad, Postgres 17) and
#                          the script stops so you can re-run it with the ID that create printed
#   --plan PLAN            plan for a new cluster (default: dev-256; basic before real athletes)
#   --admin DID=ROLE       an admin-site user, ROLE viewer or operator (repeatable)
#   --importer DID         the segment importer's account (SEGMENT_IMPORTER_DID)
#   --sha SHA              the published image to deploy first (default: the commit the last successful image run on main names in its
#                          title). Either way `docker manifest inspect` must find the image before it is deployed
#   --backup-bucket REMOTE:BUCKET  also schedule the daily encrypted dump (rclone remote and bucket; see below)
#   --age-recipient AGE1…  the operators' age public key the dumps are encrypted to (required with --backup-bucket)
#   --dry-run              print the flyctl commands, secrets masked, and change nothing
#
# Read from the environment, never from arguments, so they stay out of shell history:
#   FLY_PG_DIRECT_URL      the cluster's direct connection string (dashboard: Managed Postgres > Connect, the `direct.` host), asked
#                          for when unset
#   With --backup-bucket: RCLONE_CONFIG_<REMOTE>_* for the storage (for S3: _TYPE=s3, _PROVIDER, _ACCESS_KEY_ID, _SECRET_ACCESS_KEY,
#   _ENDPOINT), and BACKUP_PING_URL, the dead-man's-switch check pinged after each stored dump.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
# shellcheck source=lib/keys.sh
source scripts/lib/keys.sh
CONFIG="deploy/fly/appview.toml"
REGION="iad"
PG_VERSION=17

APP=""
HOST=""
ORG="personal"
CLUSTER=""
PLAN="dev-256"
ADMINS=()
IMPORTER=""
SHA=""
BACKUP_BUCKET=""
AGE_RECIPIENT=""
DRY_RUN=false

die() {
  echo "error: $*" >&2
  exit 1
}
step() { printf '\n==> %s\n' "$*"; }
usage() {
  sed -n '2,/^set -euo/p' "$0" | sed '$d' | sed 's/^# \{0,1\}//'
  exit "${1:-0}"
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --app) APP="${2:?}" && shift ;;
    --host) HOST="${2:?}" && shift ;;
    --org) ORG="${2:?}" && shift ;;
    --cluster) CLUSTER="${2:?}" && shift ;;
    --plan) PLAN="${2:?}" && shift ;;
    --admin) ADMINS+=("${2:?}") && shift ;;
    --importer) IMPORTER="${2:?}" && shift ;;
    --sha) SHA="${2:?}" && shift ;;
    --backup-bucket) BACKUP_BUCKET="${2:?}" && shift ;;
    --age-recipient) AGE_RECIPIENT="${2:?}" && shift ;;
    --dry-run) DRY_RUN=true ;;
    -h | --help) usage ;;
    *) die "unknown option $1 (see --help)" ;;
  esac
  shift
done

[[ -n $APP && -n $HOST ]] || usage 1
[[ $APP =~ ^[a-z0-9][a-z0-9-]*$ ]] || die "--app must be lowercase letters, digits and dashes"
[[ $HOST =~ ^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$ ]] || die "--host must be a lowercase hostname, no scheme or port"
for admin in ${ADMINS[@]+"${ADMINS[@]}"}; do
  [[ $admin =~ ^did:[a-z]+:[^=,]+=(viewer|operator)$ ]] || die "--admin takes DID=viewer or DID=operator, not $admin"
done
[[ -z $IMPORTER || $IMPORTER =~ ^did:[a-z]+:.+$ ]] || die "--importer takes a DID"
[[ -z $SHA || $SHA =~ ^[0-9a-f]{40}$ ]] || die "--sha takes a full commit SHA"
if [[ -n $BACKUP_BUCKET ]]; then
  [[ $BACKUP_BUCKET =~ ^[A-Za-z0-9_-]+:[a-z0-9.-]+$ ]] || die "--backup-bucket takes REMOTE:BUCKET"
  [[ $AGE_RECIPIENT =~ ^age1[a-z0-9]+$ ]] || die "--backup-bucket needs --age-recipient age1…"
fi

# Runs flyctl, or prints it on a dry run.
fly() {
  if $DRY_RUN; then
    echo "+ flyctl $*"
  else
    flyctl "$@"
  fi
}

# Feeds KEY=VALUE lines from stdin to `flyctl secrets import` for $APP, with any further flags (`--stage` holds them for the next deploy);
# a dry run prints only the keys.
import_secrets() {
  if $DRY_RUN; then
    echo "+ flyctl secrets import --app $APP $* <<< $(cut -d= -f1 | tr '\n' ' ')"
  else
    flyctl secrets import --app "$APP" "$@" >/dev/null
  fi
}

# Percent-decodes a connection string's user or password.
url_decode() { printf '%b' "${1//%/\\x}"; }

confirm() {
  $DRY_RUN && return 0
  local answer
  read -r -p "$1 [y/N] " answer
  [[ $answer =~ ^[Yy]$ ]] || die "stopped; nothing more was created"
}

# The same P-256 private scalar as scripts/dev.sh's ensure_signing_key (scripts/lib/keys.sh).
signing_key() {
  local key
  key=$(ec_private_hex prime256v1) || die "couldn't generate a P-256 key with openssl"
  printf '%s' "$key"
}

image_repo() {
  local remote
  remote=$(git remote get-url origin)
  remote=${remote%.git}
  remote=${remote#*github.com[:/]}
  printf 'ghcr.io/%s/appview' "$(tr '[:upper:]' '[:lower:]' <<<"$remote")"
}

if ! $DRY_RUN; then
  command -v flyctl >/dev/null || die "flyctl isn't installed (brew install flyctl)"
  flyctl auth whoami >/dev/null 2>&1 || die "not logged in: run flyctl auth login"
  command -v docker >/dev/null || die "docker isn't installed, which checks the image to deploy is published"
fi

step "App $APP"
if ! $DRY_RUN && flyctl status --app "$APP" >/dev/null 2>&1; then
  echo "exists"
else
  confirm "Create the Fly app $APP in $ORG?"
  fly apps create "$APP" --org "$ORG"
fi

step "Managed Postgres"
if [[ -z $CLUSTER ]]; then
  confirm "Create a Managed Postgres cluster ($PLAN, $REGION, Postgres $PG_VERSION) in $ORG? It is billed monthly."
  fly mpg create --name "$APP-db" --org "$ORG" --region "$REGION" --plan "$PLAN" --pg-major-version "$PG_VERSION"
  if ! $DRY_RUN; then
    echo "Re-run this script with --cluster <the ID printed above> to continue."
    exit 0
  fi
  CLUSTER="<cluster-id>"
fi
echo "cluster $CLUSTER"

# The direct connection: the worker's session advisory lock (WorkerLock) and named prepared statements need it, and the Developer
# plan has no pooler.
if $DRY_RUN; then
  FLY_PG_DIRECT_URL="postgresql://fly-user:secret@direct.example.flympg.net:5432/fly-db"
elif [[ -z ${FLY_PG_DIRECT_URL:-} ]]; then
  read -r -s -p "Direct connection string (postgresql://…@direct.….flympg.net/…): " FLY_PG_DIRECT_URL
  echo
fi
# The password runs to the last @, as a host can't hold one.
url_pattern='^postgres(ql)?://([^:@/]+):(.+)@([^@:/?]+)(:([0-9]+))?/([^?]+)'
[[ $FLY_PG_DIRECT_URL =~ $url_pattern ]] || die "not a postgresql://user:password@host[:port]/database URL"
PG_USER=$(url_decode "${BASH_REMATCH[2]}")
PG_PASSWORD=$(url_decode "${BASH_REMATCH[3]}")
PG_HOST=${BASH_REMATCH[4]}
PG_PORT=${BASH_REMATCH[6]:-5432}
PG_DB=${BASH_REMATCH[7]}
[[ $PG_HOST == direct.* ]] || echo "warning: $PG_HOST isn't the direct host; the worker's advisory lock fails through a transaction-mode pooler" >&2

step "pg_trgm on $PG_DB"
# The AppView's migration only creates it IF NOT EXISTS; the managed role may not create extensions itself.
fly mpg databases extensions enable pg_trgm --cluster "$CLUSTER" --database "$PG_DB"

step "Secrets"
existing=""
if ! $DRY_RUN; then
  # Read or stop: taking a failed read for "no secrets" would generate a signing key over the one in use.
  existing=$(flyctl secrets list --app "$APP") || die "couldn't list $APP's secrets, so can't tell whether APPVIEW_SIGNING_KEY is set"
fi
{
  echo "APPVIEW_PUBLIC_URL=https://$HOST"
  echo "APPVIEW_DID=did:web:$HOST"
  echo "DATABASE_URL=jdbc:postgresql://$PG_HOST:$PG_PORT/$PG_DB?sslmode=require"
  echo "DATABASE_USER=$PG_USER"
  echo "DATABASE_PASSWORD=$PG_PASSWORD"
  if [[ ${#ADMINS[@]} -gt 0 ]]; then
    (
      IFS=,
      echo "APPVIEW_ADMINS=${ADMINS[*]}"
    )
  fi
  [[ -z $IMPORTER ]] || echo "SEGMENT_IMPORTER_DID=$IMPORTER"
  # Generated only once: a new key is a rotation (docs/runbooks/appview-backup-restore.md, section 3).
  if ! grep -q '^APPVIEW_SIGNING_KEY\b' <<<"$existing"; then
    echo "APPVIEW_SIGNING_KEY=$(signing_key)"
  fi
} | import_secrets --stage
echo "staged for the deploy below"

step "First deploy"
if [[ -z $SHA ]]; then
  if $DRY_RUN; then
    SHA="<sha>"
  else
    command -v gh >/dev/null || die "pass --sha (gh isn't installed to find the last published image)"
    # The commit the image run published, from its title (appview-image.yml's run-name), not its headSha: that is main's tip when
    # the run started, which may be a later commit whose image doesn't exist yet.
    title=$(gh run list --workflow appview-image.yml --branch main --status success --limit 1 --json displayTitle --jq '.[0].displayTitle')
    SHA=${title#AppView image }
    [[ $SHA =~ ^[0-9a-f]{40}$ ]] || die "no published image found; pass --sha"
  fi
fi
image="$(image_repo):$SHA"
echo "image $image"
# As appview-deploy.yml does: a run whose publish job was skipped published nothing, and --sha may name a commit that never got an
# image. A dry run checks too when it has a commit and docker.
if $DRY_RUN && { [[ $SHA == "<sha>" ]] || ! command -v docker >/dev/null; }; then
  echo "+ docker manifest inspect $image"
else
  docker manifest inspect "$image" >/dev/null || die "not published: $image"
fi
fly deploy --config "$CONFIG" --app "$APP" --image "$image" --wait-timeout 5m

step "Second machine"
# Two machines, each with both roles: one indexes, the other serves the API and waits for the worker lock (dev/appview-roles). Fly
# places them on different hosts where it can, and keeps the count across deploys.
fly scale count 2 --app "$APP" --region "$REGION" --yes

step "Certificate for $HOST"
if ! $DRY_RUN && flyctl certs show "$HOST" --app "$APP" >/dev/null 2>&1; then
  echo "exists"
else
  fly certs add "$HOST" --app "$APP"
fi
fly ips list --app "$APP"

if [[ -n $BACKUP_BUCKET ]]; then
  # Its own app, so the AppView's deploys never touch the backup machine. Never deployed, so its secrets are set now, not staged: they
  # reach the machine created below, and an existing one is updated with them.
  BACKUP_APP="$APP-backup"
  step "Daily encrypted dump to $BACKUP_BUCKET (app $BACKUP_APP)"
  remote=${BACKUP_BUCKET%%:*}
  prefix="RCLONE_CONFIG_$(tr '[:lower:]-' '[:upper:]_' <<<"$remote")_"
  $DRY_RUN || [[ -n ${BACKUP_PING_URL:-} ]] || die "set BACKUP_PING_URL (the dead-man's-switch check) for --backup-bucket"
  $DRY_RUN || grep -q "^${prefix}TYPE=" < <(env) || die "set ${prefix}TYPE and the rest of the remote's rclone settings"
  if ! $DRY_RUN && flyctl status --app "$BACKUP_APP" >/dev/null 2>&1; then
    echo "app exists"
  else
    confirm "Create the Fly app $BACKUP_APP for a daily backup machine (shared-cpu-1x, 512 MB, a few minutes a day)?"
    fly apps create "$BACKUP_APP" --org "$ORG"
  fi
  {
    echo "BACKUP_BUCKET=$BACKUP_BUCKET"
    echo "AGE_RECIPIENT=$AGE_RECIPIENT"
    echo "PGHOST=$PG_HOST"
    echo "PGPORT=$PG_PORT"
    echo "PGDATABASE=$PG_DB"
    echo "PGUSER=$PG_USER"
    echo "PGPASSWORD=$PG_PASSWORD"
    echo "PGSSLMODE=require"
    echo "BACKUP_PING_URL=${BACKUP_PING_URL:-}"
    env | grep "^${prefix}" || true
  } | APP="$BACKUP_APP" import_secrets
  if ! $DRY_RUN && grep -q '"id"' <<<"$(flyctl machine list --app "$BACKUP_APP" --json 2>/dev/null || true)"; then
    echo "backup machine exists; a new image is 'flyctl machine update <id> --image … --app $BACKUP_APP'"
  else
    fly machine run "$(image_repo)-backup:$SHA" --app "$BACKUP_APP" --region "$REGION" --schedule daily \
      --vm-memory 512 --restart no
  fi
fi

step "Next"
cat <<EOF
1. Point DNS for $HOST at the addresses above (A to the IPv4, AAAA to the IPv6), or add the CNAME 'flyctl certs show $HOST --app $APP'
   gives; then check https://$HOST/.well-known/did.json.
2. Let CI deploy every main commit:
     flyctl tokens create deploy --app $APP --expiry 8760h | gh secret set FLY_API_TOKEN --env production
     gh variable set FLY_APP --body $APP
3. Check the cluster's backup retention and point-in-time restore in the dashboard and record them in
   docs/runbooks/appview-backup-restore.md, section 8 (Fly doesn't document them), and its connection limit against the
   AppView's 11 connections (22 during a blue-green deploy).
4. Before real athletes: "Before releasing to production" in docs/runbooks/appview-production.md, section 3.
EOF
