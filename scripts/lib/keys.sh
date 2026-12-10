# shellcheck shell=bash
# Private-key generation for the scripts that make one: scripts/dev.sh (the AppView's P-256 key), scripts/fly-setup.sh (the same for
# production) and docker/scripts/setup-labeler.sh (Ozone's secp256k1 label key). Source it; it sets no shell options.

# Prints a fresh private scalar on CURVE (an openssl curve name: prime256v1, secp256k1) as 64 lowercase hex chars. Fails, printing
# nothing, when openssl can't make one.
ec_private_hex() {
  openssl ecparam -name "$1" -genkey -noout | openssl ec -text -noout 2>/dev/null | ec_scalar_hex
}

# Reads `openssl ec -text` from stdin and prints its private scalar as 64 hex chars: the hex pairs after "priv:", left-padded to 32 bytes.
# Padded before trimming: openssl prints 31 bytes for a scalar whose top byte is 0, and `${key: -64}` of a shorter string is empty.
# Fails on anything that isn't a 32-byte, non-zero scalar.
ec_scalar_hex() {
  local key
  key=$(sed -n '/^priv:/,/^pub:/p' | grep -v -e '^priv:' -e '^pub:' | tr -d ' :\n')
  key=$(printf '%064s' "$key" | tr ' ' 0)
  key=${key: -64}
  [[ $key =~ ^[0-9a-f]{64}$ && $key =~ [1-9a-f] ]] || return 1
  printf '%s\n' "$key"
}
