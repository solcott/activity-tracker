# shellcheck shell=bash
# Shared by the docker/scripts that talk to the local stack. Each runs `cd "$(dirname "$0")/.."` (into docker/) and then
# `source scripts/lib.sh`, which loads docker/.env. Not for appview-backup.sh, which is copied into its image alone.

[[ -f .env ]] || {
  echo "docker/.env missing: cp docker/.env.example docker/.env" >&2
  exit 1
}
# shellcheck disable=SC1091
source .env
# shellcheck source=../../scripts/lib/env-file.sh
source ../scripts/lib/env-file.sh
# shellcheck source=../../scripts/lib/retry.sh
source ../scripts/lib/retry.sh

# Sets KEY=VALUE in docker/.env, replacing an existing line.
set_env() { env_file_set .env "$1" "$2"; }

# Reports a check that passed.
ok() { echo "ok   $*"; }

# Reports a check that failed, on stderr, and exits 1.
fail() {
  echo "FAIL $*" >&2
  exit 1
}

# Prints TEXT percent-encoded for a query string. Usage: urlencode <text>
urlencode() { jq -rn --arg u "$1" '$u|@uri'; }

# Runs SQL once per PARAM, bound to its one placeholder, on DATABASE (a file in /pds) inside the PDS container, to drop what the PDS
# cached. It runs from the image's @atproto/pds folder, where better-sqlite3 resolves. Usage: pds_sql <database> <sql> <param>...
pds_sql() {
  docker compose -f compose.yaml exec -T -w /app/node_modules/@atproto/pds pds node -e '
    const [database, sql, ...params] = process.argv.slice(1)
    const statement = new (require("better-sqlite3"))(`/pds/${database}`).prepare(sql)
    for (const param of params) statement.run(param)
  ' "$@"
}

# Error names (space-separated) xrpc prints the body of instead of failing, such as SpaceAlreadyExists.
XRPC_ALLOW=""

# Runs one XRPC call and prints the response body. On no response, or a non-2xx whose error isn't in $XRPC_ALLOW, prints the call and
# the error and fails. Usage: xrpc <base-url> <method> <GET|POST> [curl args...]
xrpc() {
  local base=$1 method=$2 verb=$3 out status error
  shift 3
  out=$(curl -sS -w '\n%{http_code}' -X "$verb" "$@" "$base/xrpc/$method") || {
    echo "FAIL $method: no response from $base" >&2
    return 1
  }
  status=${out##*$'\n'}
  out=${out%$'\n'*}
  if [[ $status != 2* ]]; then
    error=$(jq -r '.error // empty' <<<"$out" 2>/dev/null || true)
    if [[ -n $error && " $XRPC_ALLOW " == *" $error "* ]]; then
      echo "$out"
      return
    fi
    echo "FAIL $method: HTTP $status ${out:0:300}" >&2
    return 1
  fi
  echo "$out"
}

# POSTs JSON to an XRPC method; as xrpc. Usage: post <base-url> <method> [curl args...]
post() {
  local base=$1 method=$2
  shift 2
  xrpc "$base" "$method" POST -H 'Content-Type: application/json' "$@"
}

# Prints a session for NAME.test on the PDS at BASE, signing in with TEST_ACCOUNT_PASSWORD (or PASSWORD). Never creates the account, so a
# mistyped name fails. Usage: sign_in <name> <base-url> [password]
sign_in() {
  local name=$1 base=$2 password=${3-$TEST_ACCOUNT_PASSWORD}
  post "$base" com.atproto.server.createSession \
    -d "$(jq -n --arg id "$name.test" --arg pw "$password" '{identifier: $id, password: $pw}')"
}

# Prints `"inviteCode":"<code>",` for a createAccount body when the PDS at BASE requires invites (device mode sets
# PDS_UNSAFE_DISABLE_INVITE_CODES=false, because its hostname is public), minting a single-use code through the admin API; prints
# nothing otherwise. Usage: invite_code <base-url>
invite_code() {
  local base=$1 code
  [[ $(curl -sS "$base/xrpc/com.atproto.server.describeServer" | jq -r '.inviteCodeRequired // false') == true ]] || return 0
  code=$(curl -sS -f -u "admin:$PDS_ADMIN_PASSWORD" -X POST -H 'Content-Type: application/json' \
    -d '{"useCount":1}' "$base/xrpc/com.atproto.server.createInviteCode" | jq -r .code) || {
      echo "FAIL couldn't mint an invite code (admin:\$PDS_ADMIN_PASSWORD)" >&2
      return 1
    }
  printf '"inviteCode":"%s",' "$code"
}

# Creates NAME.test on the PDS at BASE with TEST_ACCOUNT_PASSWORD (and an invite code when the PDS asks for one) and prints its session.
# Usage: create_account <name> <base-url>
create_account() {
  local name=$1 base=$2 invite
  invite=$(invite_code "$base") || return 1
  post "$base" com.atproto.server.createAccount -d "$(jq -n --argjson invite "{${invite%,}}" --arg name "$name" \
    --arg pw "$TEST_ACCOUNT_PASSWORD" '$invite + {handle: "\($name).test", email: "\($name)@example.test", password: $pw}')"
}

# Prints a session for NAME.test on the PDS at BASE, signing in, or creating the account if it can't sign in.
# Usage: session_for <name> <base-url>
session_for() {
  local name=$1 base=$2 session
  if session=$(sign_in "$name" "$base" 2>/dev/null); then
    echo "$session"
    return
  fi
  create_account "$name" "$base" || return 1
  echo "created $name.test" >&2
}

# Makes sure docker/.env's KEY holds an app password that signs NAME.test in on the PDS at BASE: a stored one is kept while it still
# works, else a new one, labelled LABEL-<time>, is made with the account password and written there. Services sign in with an app
# password, never the account password. Usage: ensure_app_password <name> <base-url> <key> <label>
ensure_app_password() {
  local name=$1 base=$2 key=$3 label=$4 session app_password
  sign_in "$name" "$base" "${!key:-}" >/dev/null 2>&1 && return
  session=$(session_for "$name" "$base") || return 1
  app_password=$(post "$base" com.atproto.server.createAppPassword -H "Authorization: Bearer $(jq -r .accessJwt <<<"$session")" \
    -d "$(jq -n --arg name "$label-$(date +%s)" '{name: $name}')" | jq -r .password) || return 1
  set_env "$key" "$app_password"
  echo "created an app password for $name.test" >&2
}
