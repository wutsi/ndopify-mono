#!/usr/bin/env bash
# Board snapshot cache for the agent workflow. See .claude/references/github-api-budget.md.
#
# GitHub Projects v2 is GraphQL-only and every agent shares one 5000-points/hour budget, so the board is read once per
# run and reused from this cache, not re-resolved by each agent or phase (GHB-1).
#
# Usage:
#   gh-board.sh snapshot <project-title> [--refresh]   # write the cache, print its path
#   gh-board.sh item <story-id>                        # {item_id, status, title}
#   gh-board.sh status <story-id>                      # the status name only
#   gh-board.sh ids                                    # project id, Status field id, option ids
#   gh-board.sh rate                                   # GraphQL worst of 3 samples and REST points, with resets
#   gh-board.sh clear                                  # invalidate after a board write
set -euo pipefail

TTL_MIN="${BOARD_TTL_MIN:-10}"

die() {
  printf 'gh-board: %s\n' "$*" >&2
  exit 1
}

cache_path() {
  printf '%s/ndopify-board.json\n' "$(git rev-parse --path-format=absolute --git-common-dir)"
}

is_fresh() {
  local cache
  cache="$(cache_path)"
  [ -f "$cache" ] || return 1
  [ "$TTL_MIN" -eq 0 ] && return 1
  [ -n "$(find "$cache" -mmin "-$TTL_MIN" 2>/dev/null)" ]
}

resolve_numbers() {
  local json="$1" title="$2"
  jq -r --arg title "$title" '.projects[] | select(.title == $title) | .number' <<<"$json"
}

snapshot() {
  local title="${1:-}" force="${2:-}"
  [ -n "$title" ] || die "usage: gh-board.sh snapshot <project-title> [--refresh]"
  local cache
  cache="$(cache_path)"
  if [ "$force" != "--refresh" ] && is_fresh; then
    printf '%s\n' "$cache"
    return 0
  fi

  local owner projects numbers number fields items login
  owner="$(gh repo view --json owner --jq .owner.login)" || die "cannot resolve the repository owner"
  projects="$(gh project list --owner "$owner" --format json)" || die "gh project list failed (rate limit? see 'gh-board.sh rate')"
  numbers="$(resolve_numbers "$projects" "$title")"
  if [ -z "$numbers" ]; then
    projects="$(gh project list --owner @me --format json)" || die "gh project list --owner @me failed"
    numbers="$(resolve_numbers "$projects" "$title")"
  fi
  [ -n "$numbers" ] || die "no project titled '$title'"
  [ "$(wc -l <<<"$numbers" | tr -d ' ')" -eq 1 ] || die "several projects titled '$title': $(tr '\n' ' ' <<<"$numbers")"
  number="$(head -n 1 <<<"$numbers")"
  login="$(jq -r --arg title "$title" '.projects[] | select(.title == $title) | .owner.login' <<<"$projects" | head -n 1)"

  fields="$(gh project field-list "$number" --owner "$login" --format json)" || die "gh project field-list failed"
  items="$(gh project item-list "$number" --owner "$login" --limit 1000 --format json)" || die "gh project item-list failed"

  dir="$(mktemp -d)"
  trap 'rm -rf "$dir"' EXIT
  printf '%s' "$projects" >"$dir/projects.json"
  printf '%s' "$fields" >"$dir/fields.json"
  printf '%s' "$items" >"$dir/items.json"
  jq -n \
    --arg owner "$login" \
    --arg title "$title" \
    --slurpfile projects "$dir/projects.json" \
    --slurpfile fields "$dir/fields.json" \
    --slurpfile items "$dir/items.json" \
    '{
      taken_at: (now | todate),
      owner: $owner,
      project: ($projects[0].projects[] | select(.title == $title)),
      status_field: ($fields[0].fields[] | select(.name == "Status")),
      items: ($items[0].items | map({
        id,
        status,
        title,
        content: {number: .content.number, type: .content.type}
      }))
    }' >"$dir/board.json"
  mv "$dir/board.json" "$cache"
  rm -rf "$dir"
  trap - EXIT
  printf '%s\n' "$cache"
}

require_cache() {
  local cache
  cache="$(cache_path)"
  [ -f "$cache" ] || die "no board snapshot; run: gh-board.sh snapshot <project-title>"
  printf '%s\n' "$cache"
}

item() {
  local id="${1:-}" cache
  [ -n "$id" ] || die "usage: gh-board.sh item <story-id>"
  cache="$(require_cache)"
  jq -e --argjson id "$id" \
    '.items[] | select(.content.number == $id) | {item_id: .id, status, title}' "$cache" \
    || die "story #$id is not on the board snapshot (refresh it: gh-board.sh snapshot <project-title> --refresh)"
}

status() {
  local id="${1:-}" cache
  [ -n "$id" ] || die "usage: gh-board.sh status <story-id>"
  cache="$(require_cache)"
  jq -er --argjson id "$id" '.items[] | select(.content.number == $id) | .status' "$cache" \
    || die "story #$id is not on the board snapshot (refresh it: gh-board.sh snapshot <project-title> --refresh)"
}

rate() {
  local min="" left reset_at core line last_reset=""
  for _ in 1 2 3; do
    line="$(gh api graphql -f query='{rateLimit{remaining resetAt}}' \
      --jq '.data.rateLimit | "\(.remaining) \(.resetAt)"' 2>/dev/null)" || continue
    left="${line%% *}"
    reset_at="${line#* }"
    [ -n "$left" ] || continue
    if [ -z "$min" ] || [ "$left" -lt "$min" ]; then min="$left"; fi
    [ -n "$last_reset" ] || last_reset="$reset_at"
  done
  [ -n "$min" ] || die "cannot read the GraphQL rate limit"
  core="$(gh api rate_limit --jq '.resources.core | "\(.remaining) \(.reset)"' 2>/dev/null || true)"
  printf 'graphql: %s left (worst of 3), resets %s\n' "$min" "$last_reset"
  [ -n "$core" ] && printf 'core: %s left, resets %s (epoch)\n' "${core% *}" "${core#* }"
}

ids() {
  local cache
  cache="$(require_cache)"
  jq -c '{
    project_id: .project.id,
    project_number: .project.number,
    status_field_id: .status_field.id,
    options: (.status_field.options | map({(.name): .id}) | add)
  }' "$cache"
}

case "${1:-}" in
snapshot)
  shift
  snapshot "$@"
  ;;
item)
  shift
  item "$@"
  ;;
status)
  shift
  status "$@"
  ;;
ids)
  ids
  ;;
rate)
  rate
  ;;
clear)
  rm -f "$(cache_path)"
  ;;
*)
  die "usage: gh-board.sh snapshot|item|status|ids|rate|clear"
  ;;
esac
