#!/usr/bin/env bash
# PreToolUse (run_command|Bash): guard Gradle runs. Refuses `--stop` and `--no-daemon`, points a direct `./gradlew` at the build
# queue, and warns when a Gradle build starts while `:desktopApp:hotRun --auto` is running.
# No pipefail: grep -q exiting early would SIGPIPE the ps pipeline and hide a running hotRun.
set -eu

# shellcheck source=lib.bash
source "$(dirname "$0")/lib.bash"

cmd=$(jq -r '.toolCall.args.CommandLine // .tool_input.command // empty' <<<"$input")

if ! grep -q 'gradlew' <<<"$cmd"; then
  allow
fi

# --stop kills every Gradle daemon of that version on the machine, other sessions' builds included; --no-daemon starts and drops a
# 6g JVM on every run. Only when gradlew (or the queue script) is the command run, not when a message or a search names the flag.
if grep -qE '(^|[;&|(])[[:space:]]*([^[:space:];&|]*/)?gradlew(-queued\.sh)?[[:space:]]([^;&|]*[[:space:]])?--(stop|no-daemon)([[:space:]]|$)' <<<"$cmd"; then
  reason='Never run Gradle with --stop (it kills every session'"'"'s daemons, other builds included) or --no-daemon (a fresh 6g JVM per run). Leave the daemons running; to end a stuck build, stop only the process you started.'
  if [[ $claude == true ]]; then
    jq -n --arg r "$reason" '{hookSpecificOutput: {hookEventName: "PreToolUse", permissionDecision: "deny", permissionDecisionReason: $r}}'
  else
    jq -n --arg r "$reason" '{decision: "deny", reason: $r}'
  fi
  exit 0
fi

if grep -qE 'hotRun|hotMcpServer|:reload' <<<"$cmd"; then
  allow
fi

# Bracketed first characters keep grep from matching its own command line. Two greps, not pgrep, so the task and its flag match in
# either order.
# shellcheck disable=SC2009
if ! ps -axo command 2>/dev/null | grep -E '[h]otRun' | grep -qE '[-]-auto|[-]-continuous'; then
  # A direct ./gradlew skips the machine-wide build slots that keep parallel sessions from swapping. A note for Claude, not a block.
  if [[ $claude == true ]] && grep -qE '(^|[;&|(])[[:space:]]*(\./)?gradlew([[:space:]]|$)' <<<"$cmd"; then
    note='Prefer scripts/gradlew-queued.sh <tasks> (or the gradle-runner agent) over ./gradlew, so parallel sessions queue for a build slot instead of swapping the machine.'
    jq -n --arg m "$note" '{hookSpecificOutput: {hookEventName: "PreToolUse", additionalContext: $m}}'
    exit 0
  fi
  allow
fi

# The backticks are Markdown for the agent, not a command substitution.
# shellcheck disable=SC2016
msg='A `:desktopApp:hotRun --auto` continuous build is running. It shares build/ with this Gradle run, which can fail with errors in modules you did not touch. Stop it first (pkill -f "desktopApp:hotRun"), or treat such a failure as contention and re-run.'

# Claude: a non-blocking warning. Antigravity: ask before running.
if [[ $claude == true ]]; then
  jq -n --arg m "$msg" '{systemMessage: $m, hookSpecificOutput: {hookEventName: "PreToolUse", additionalContext: $m}}'
else
  jq -n --arg m "$msg" '{decision: "ask", reason: $m}'
fi
exit 0
