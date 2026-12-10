# shellcheck shell=bash
# Shared by the hooks, which source it as "$(dirname "$0")/lib.bash" (so it works through .claude/hooks and Antigravity's paths alike).
# Reads the tool call from stdin into $input and tells Claude Code's input (tool_input) from Antigravity's (toolCall.args).
# Not *.sh: scripts/check-agent-sync.sh requires every hook script to be executable, and this one is only sourced.

input=$(cat)
root="${CLAUDE_PROJECT_DIR:-$(git rev-parse --show-toplevel 2>/dev/null || pwd)}"
claude=$(jq 'has("tool_input")' <<<"$input")

# Lets the tool call go ahead. Claude Code rejects a top-level "decision" other than approve/block, so only Antigravity gets one.
allow() {
  [[ $claude == true ]] || echo '{"decision": "allow"}'
  exit 0
}

# Prints the file an edit targets (Antigravity's TargetFile, Claude Code's file_path) relative to the project root, nothing when the
# call names none.
edited_file() {
  local file
  file=$(jq -r '.toolCall.args.TargetFile // .tool_input.file_path // empty' <<<"$input")
  if [[ -n $file ]]; then
    echo "${file#"$root"/}"
  fi
}
