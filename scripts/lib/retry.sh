# shellcheck shell=bash
# Waiting for something to come true, for scripts/dev.sh and docker/scripts/lib.sh. Source it; it sets no shell options.

# Runs a command until it succeeds, up to TRIES times DELAY seconds apart; fails if it never does. Usage: retry <tries> <delay> <command...>
retry() {
  local tries=$1 delay=$2 i
  shift 2
  for ((i = 1; i <= tries; i++)); do
    "$@" && return 0
    ((i < tries)) && sleep "$delay"
  done
  return 1
}

# Retries a GET of URL every 2 s until it answers 2xx, for TIMEOUT seconds in all, each try giving up after 5. Quiet; fails if it never
# does. Usage: wait_url <url> <timeout>
wait_url() {
  curl -fs -o /dev/null -m 5 --retry $(($2 / 2)) --retry-delay 2 --retry-all-errors --retry-max-time "$2" "$1"
}

# As retry, sleeping TIMEOUT seconds in all, DELAY apart; the time the command itself takes comes on top.
# Usage: wait_until <timeout> <delay> <command...>
wait_until() {
  local timeout=$1 delay=$2
  shift 2
  retry $((timeout / delay + 1)) "$delay" "$@"
}
