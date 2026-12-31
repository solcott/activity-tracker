# shellcheck shell=bash
# Probing a cloudflared tunnel, for scripts/dev.sh and docker/scripts/syncer-smoke.sh. Source it; it sets no shell options. Needs curl,
# jq and dig.

# Prints the hostname of the quick tunnel whose metrics are on PORT, nothing when there is none. Usage: quick_tunnel_host <port>
quick_tunnel_host() {
  curl -s -m 2 "http://127.0.0.1:$1/quicktunnel" 2>/dev/null | jq -r '.hostname // empty' 2>/dev/null || true
}

# Whether the cloudflared on this metrics port holds at least one edge connection (it logs "Registered tunnel connection" at the same
# time). Before that, the hostname can't answer. Usage: tunnel_registered <port>
tunnel_registered() {
  grep -qE '^cloudflared_tunnel_ha_connections [1-9]' <<<"$(curl -s -m 2 "http://127.0.0.1:$1/metrics" 2>/dev/null)"
}

# Tunnel hostnames are resolved with a public resolver, never the system one: a fresh quick tunnel's record doesn't exist for its
# first few seconds, and macOS's mDNSResponder caches that NXDOMAIN for trycloudflare.com's 60 s negative TTL, re-caching it on every
# poll. Prints the IP, nothing if the record doesn't exist yet; fails only if 1.1.1.1 can't be reached at all. Usage: tunnel_ip <host>
tunnel_ip() {
  local out
  out=$(dig +short +time=2 +tries=1 A "$1" @1.1.1.1 2>/dev/null) || return 1
  grep -E '^[0-9.]+$' <<<"$out" | head -n 1 || true
}
