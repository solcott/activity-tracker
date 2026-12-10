# shellcheck shell=bash
# Reads and writes KEY=VALUE lines in a dotenv file (docker/.env) for scripts/dev.sh and docker/scripts/lib.sh. Source it; it sets no
# shell options. Values are taken literally: no character in one (|, &, \, /) is special.

# Prints the value of KEY's last line in FILE, nothing when FILE has none.
env_file_get() {
  KEY=$2 awk 'index($0, ENVIRON["KEY"] "=") == 1 { value = substr($0, length(ENVIRON["KEY"]) + 2); found = 1 }
    END { if (found) print value }' "$1"
}

# Sets KEY=VALUE in FILE, replacing every existing KEY line, else appending one. Rewrites the file in place, so its mode stays.
env_file_set() {
  local file=$1 key=$2 value=$3 updated
  if grep -q "^$key=" "$file"; then
    updated=$(KEY=$key VALUE=$value awk 'index($0, ENVIRON["KEY"] "=") == 1 { print ENVIRON["KEY"] "=" ENVIRON["VALUE"]; next } { print }' "$file")
    printf '%s\n' "$updated" >"$file"
  else
    printf '\n%s=%s\n' "$key" "$value" >>"$file"
  fi
}
