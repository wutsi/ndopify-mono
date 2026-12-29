#!/usr/bin/env bash
# Fails when an agent instructions file or ARCHITECTURE.md outgrows the byte budget it states (`Budget: N B`, DOC-7).
# Run from the repository root; the agent-docs workflow runs it on every pull request that touches one of these files.
set -euo pipefail

status=0
for file in AGENTS.md ARCHITECTURE.md modules/*/AGENTS.md; do
  budget=$(grep -oE 'Budget: [0-9,]+ B' "$file" | head -1 | grep -oE '[0-9,]+' | tr -d ',' || true)
  if [[ -z "$budget" ]]; then
    echo "::error file=$file::no 'Budget: N B' line"
    status=1
    continue
  fi
  size=$(wc -c <"$file" | tr -d ' ')
  if ((size > budget)); then
    echo "::error file=$file::$size B, over its $budget B budget: replace or prune text in the same PR"
    status=1
  else
    echo "ok   $file: $size / $budget B"
  fi
done
exit $status
