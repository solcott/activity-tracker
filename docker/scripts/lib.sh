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

# Creates NAME.test on the PDS at BASE with TEST_ACCOUNT_PASSWORD (and an invite code when the PDS asks for one) and prints its session.
# Usage: create_account <name> <base-url>
create_account() {
  local name=$1 base=$2 invite
  invite=$(scripts/invite-code.sh "$base") || return 1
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
