#!/usr/bin/env bash
# Verifies that Claude Code and Antigravity configurations are properly synchronized.
set -euo pipefail

ROOT_DIR="$(git rev-parse --show-toplevel 2>/dev/null || pwd)"
cd "$ROOT_DIR"

FAILED=0

if ! command -v jq >/dev/null 2>&1; then
  echo "❌ Error: jq is not installed; it is needed to check the config files."
  exit 1
fi

check_symlink() {
  local link="$1"
  local expected_target="$2"

  if [[ ! -L "$link" ]]; then
    echo "❌ Error: $link is not a symbolic link."
    FAILED=1
    return
  fi

  local target
  target="$(readlink "$link")"
  if [[ "$target" != "$expected_target" ]]; then
    echo "❌ Error: $link points to '$target', expected '$expected_target'."
    FAILED=1
    return
  fi

  if [[ ! -e "$link" ]]; then
    echo "❌ Error: $link is a broken symbolic link (target does not exist)."
    FAILED=1
    return
  fi

  echo "✅ $link -> $target"
}

check_json() {
  local file="$1"
  if [[ ! -f "$file" ]]; then
    echo "❌ Error: $file does not exist."
    FAILED=1
    return
  fi

  if ! jq . "$file" >/dev/null 2>&1; then
    echo "❌ Error: $file contains invalid JSON."
    FAILED=1
    return
  fi

  echo "✅ $file is valid JSON."
}

check_executable() {
  local file="$1"
  if [[ ! -x "$file" ]]; then
    echo "❌ Error: $file is not executable."
    FAILED=1
    return
  fi

  echo "✅ $file is executable."
}

echo "=== Checking Root Guidelines Symlinks ==="
check_symlink "CLAUDE.md" "AGENTS.md"
check_symlink "GEMINI.md" "AGENTS.md"

echo ""
echo "=== Checking Configuration Directory Symlinks ==="
check_symlink ".claude/rules" "../.agents/rules"
check_symlink ".claude/agents" "../.agents/agents"
check_symlink ".claude/hooks" "../.agents/hooks"
check_symlink ".gemini/skills" "../.agents/skills"
check_symlink ".agents/mcp_config.json" "../.mcp.json"

# Every skill of ours is linked, a new one included. gradle-runner and lexicon-auditor are subagents in Claude Code, impeccable installs
# its own copy per tool, and the OpenSpec ones are checked below.
own_skills="$(cd .agents/skills && find . -maxdepth 1 -mindepth 1 -type d ! -name 'openspec*' ! -name gradle-runner \
  ! -name lexicon-auditor ! -name impeccable | sed 's#^\./##' | sort)"
for skill in $own_skills; do
  check_symlink ".claude/skills/$skill" "../../.agents/skills/$skill"
done

echo ""
echo "=== Checking Config File Validity ==="
check_json ".mcp.json"
check_json ".claude/settings.json"
check_json ".agents/hooks.json"

echo ""
echo "=== Checking Hook Parity ==="
claude_hooks="$(jq -r '.. | .command? // empty' .claude/settings.json | grep -oE '[a-z-]+\.sh' | sort -u)"
agents_hooks="$(jq -r '.. | .command? // empty' .agents/hooks.json | grep -oE '[a-z-]+\.sh' | sort -u)"
if [[ "$claude_hooks" != "$agents_hooks" ]]; then
  echo "❌ Error: .claude/settings.json and .agents/hooks.json wire different hooks:"
  diff <(echo "$claude_hooks") <(echo "$agents_hooks") || true
  FAILED=1
else
  echo "✅ Both configs wire: ${claude_hooks//$'\n'/ }"
fi

echo ""
echo "=== Checking OpenSpec Skill Links ==="
# OpenSpec installs its workflows as skills in .agents/skills (Antigravity reads them through .gemini/skills);
# Claude Code needs one link per skill in .claude/skills.
openspec_skills="$(cd .agents/skills && find . -maxdepth 1 -mindepth 1 -type d -name 'openspec*' | sed 's#^\./##' | sort)"
if [[ -z "$openspec_skills" ]]; then
  echo "❌ Error: no OpenSpec skills found in .agents/skills."
  FAILED=1
fi
for skill in $openspec_skills; do
  check_symlink ".claude/skills/$skill" "../../.agents/skills/$skill"
done
claude_openspec="$(cd .claude/skills && find . -maxdepth 1 -mindepth 1 -name 'openspec*' | sed 's#^\./##' | sort)"
if [[ "$claude_openspec" != "$openspec_skills" ]]; then
  echo "❌ Error: .agents/skills (<) and .claude/skills (>) list different OpenSpec skills:"
  diff <(echo "$openspec_skills") <(echo "$claude_openspec") || true
  FAILED=1
fi

echo ""
echo "=== Checking For Machine-Specific Links ==="
# Antigravity rewrites paths into absolute file:/// links, which break in worktrees and on other machines.
if abs_links="$(grep -rnI 'file:///' AGENTS.md .agents .claude/skills 2>/dev/null)"; then
  echo "❌ Error: absolute file:/// links found; use paths relative to the file:"
  echo "$abs_links"
  FAILED=1
else
  echo "✅ No absolute file:/// links."
fi

echo ""
echo "=== Checking Hook Scripts Executability ==="
for hook in .agents/hooks/*.sh; do
  check_executable "$hook"
done

echo ""
if [[ "$FAILED" -eq 0 ]]; then
  echo "🎉 All Claude Code <-> Antigravity synchronization checks passed!"
  exit 0
else
  echo "💥 One or more synchronization checks failed."
  exit 1
fi
