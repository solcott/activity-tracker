#!/usr/bin/env bash
# Keeps the one `upstream-watch` issue in step with a `./gradlew checkUpstream` report (dev/upstream-tracking, the upstream-watch
# workflow): opens it when there is something to report and none is open, replaces an open one's body and comments with what is new
# since its last report, and closes it when every source is at its pin or reviewed. A quiet week with no issue open posts nothing.
#
# Usage: scripts/upstream-watch-issue.sh <report.md> <summary.json>   (needs gh, signed in with issues: write, and jq)
set -euo pipefail

report=$1
summary=$2
label=upstream-watch

empty=$(jq -r '.empty' "$summary")
unchecked=$(jq -r '.unchecked' "$summary")
open=$(gh issue list --label "$label" --state open --limit 1 --json number --jq '.[0].number // empty')

if [[ "$empty" == true && "$unchecked" == 0 ]]; then
  if [[ -n "$open" ]]; then
    gh issue close "$open" --comment "Every upstream source is at its pin or reviewed."
    echo "Closed #$open: everything is current."
  else
    echo "Nothing to report."
  fi
  exit 0
fi

if [[ -z "$open" ]]; then
  gh label create "$label" --color BFD4F2 --description "The weekly upstream watch's report" --force >/dev/null
  gh issue create --title "Upstream watch: $(date -u +%Y-%m-%d)" --label "$label" --body-file "$report"
  exit 0
fi

# Each report line ends in <!-- key:… -->; what the open issue's body doesn't hold yet is new since its last report.
previous=$(gh issue view "$open" --json body --jq '.body' | grep -o '<!-- key:[^ ]* -->' || true)
new_lines=$(grep -F -- '<!-- key:' "$report" | while IFS= read -r line; do
  key=$(grep -o '<!-- key:[^ ]* -->' <<<"$line")
  grep -qxF -- "$key" <<<"$previous" || printf '%s\n' "$line"
done)

gh issue edit "$open" --body-file "$report"
if [[ -n "$new_lines" ]]; then
  printf 'New since the last report:\n\n%s\n' "$new_lines" | gh issue comment "$open" --body-file -
  echo "Updated #$open with what is new."
else
  echo "Updated #$open; nothing new since the last report."
fi
