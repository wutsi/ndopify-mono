# GitHub API budget

**Audience:** every agent that reads or writes the board, an issue or a pull request — `analyst`, `developer`,
`reviewer`, `deployer` — and the `story`, `ship-sprint` and `prd-to-story` skills. The IDs below (`GHB-1`, …) are the
vocabulary a report cites.

**Why:** the token every agent shares gets **5000 GraphQL points per hour** and **5000 REST requests per hour** (search
has 30 per minute). GitHub Projects v2 has **no REST API**: the board is GraphQL-only. A sprint that resolves the board
in every agent and retries in a loop exhausts the GraphQL budget mid-run; `gh pr merge`, `gh issue close` and
`gh project item-edit` then fail with `GraphQL: API rate limit already exceeded`, and the stories stall in Review.
REST has its own bucket and was barely used (94 of 5000) when the GraphQL one was exhausted.

**A single rate-limit read can lie.** GitHub's backends served counters about 2,700 points apart for the same token
(2,796 left on one read, 60 on the next, seconds later), so a healthy-looking `remaining` is not evidence the burst
will fit. `gh-board.sh rate` samples the GraphQL `rateLimit` three times and reports the **worst** reading; treat that
as the truth, and after any rate-limit error believe the error over a later read.

Levels are the engineering sets': **MUST** blocks a run and is a stop-and-report, **SHOULD** is the default unless the
report states a reason, **CONSIDER** is a judgement call.

## GHB-1 (MUST) — One board read per run, through `gh-board.sh`

Projects v2 has no REST API, so the board is the one GraphQL thing the workflow cannot avoid. Read it **once**, through
the cache, and reuse it for every agent of the run:

```bash
bash .claude/scripts/gh-board.sh snapshot <tracker.project>   # writes/reuses the cache, prints its path
bash .claude/scripts/gh-board.sh item <story-id>              # {item_id, status, title}
bash .claude/scripts/gh-board.sh status <story-id>            # the status name only
bash .claude/scripts/gh-board.sh ids                          # project id, Status field id, option ids
bash .claude/scripts/gh-board.sh rate                         # GraphQL worst of 3 samples + REST, with resets
bash .claude/scripts/gh-board.sh clear                        # invalidate after a board write
```

- The cache is `<git-common-dir>/ndopify-board.json` — shared by every worktree of the clone, outside the tracked tree.
  It holds `project`, `status_field` (id, name, options) and `items` (`id`, `status`, `title`, `content.number`).
- `snapshot` reuses a cache younger than `BOARD_TTL_MIN` minutes (10 by default) and **rebuilds** an older or missing
  one. The rebuild is the only place the workflow runs `gh project list`, `item-list` or `field-list`: agents never run
  them themselves, and never a second time when the snapshot already answered.
- A cold or stale cache is therefore a normal `snapshot` call, not a stop. A story still missing after that rebuild is
  one `snapshot <tracker.project> --refresh`, then a stop and ask.
- The path is derived from the clone, so every worktree and agent finds the same file; nothing has to be passed in the
  dispatch prompt.

## GHB-2 (MUST) — REST first for issues and pull requests

Everything GitHub exposes over REST is read over REST, through `gh api`. GraphQL is reserved for the board (GHB-1) and
the few fields REST does not carry (the issue's `parent`).

| Need | Use | Not |
|---|---|---|
| issue body, state | `gh api repos/<o>/<r>/issues/<n>` | `gh issue view --json` |
| issue comments | `gh api repos/<o>/<r>/issues/<n>/comments --paginate` | `gh issue view --comments` |
| sub-issues | `gh api repos/<o>/<r>/issues/<n>/sub_issues --paginate` | GraphQL `subIssues` |
| a story's blockers | `gh api repos/<o>/<r>/issues/<n>/dependencies/blocked_by --paginate` | GraphQL `blockedBy` |
| what a story blocks | `gh api repos/<o>/<r>/issues/<n>/dependencies/blocking --paginate` | GraphQL `blocking` |
| the parent | GraphQL `parent` — the one issue field REST does not carry (besides the board) | |
| a pull request | `gh api repos/<o>/<r>/pulls/<n>` | `gh pr view --json` |
| PR files / reviews / review comments | `…/pulls/<n>/files`, `…/reviews`, `…/comments` (`--paginate`) | `gh pr view --json files,reviews,comments` |
| the PR of a story | `gh api -X GET search/issues -f q='repo:<r> is:pr "<story_ref>" in:body'` | `gh pr list --search` |
| checks | `gh pr checks <n>` (REST) | |
| merge, close, edit, comment | `gh pr merge`, `gh issue close/edit/comment` (REST) | |

`gh repo view`, `gh pr diff` and `gh pr checks` are already REST; keep them.

## GHB-3 (MUST) — One wait, one retry; never a retry loop

A rate-limit error is not transient and does not clear in 45 seconds. On the first one, read the reset, wait once, retry
once; on the second, stop and report (`blocked` in a lane), with the bucket and the reset time.

```bash
gh api rate_limit --jq '.resources.graphql.reset'   # the reset window is stable; 'remaining' may not be
wait=$(( $(gh api rate_limit --jq .resources.graphql.reset) - $(date +%s) + 5 ))
[ "$wait" -gt 0 ] && sleep "$wait"    # once
```

**Never** `for i in $(seq …)`, `sleep 45` inside a loop, or a retry that multiplies: each attempt consumes the budget it
is waiting for and starves the other lanes of the same token.

## GHB-4 (SHOULD) — Check before a burst

Before a snapshot refresh, a queued story's enrichment or a batch of board writes, run `gh-board.sh rate` — it reports
the worst of three samples, because one read can overstate the budget by thousands of points. Below 500 GraphQL points
left, defer the non-essential reads to after the reset rather than spending the last points on them.

## GHB-5 (MUST) — A board write invalidates the cache

After a successful `gh project item-edit`, run `gh-board.sh clear`. Do not edit the file in place; the next reader
snapshots again. A stale cache is how a story is moved twice or skipped.

## GHB-6 (MUST) — Serialize board writes

One `item-edit` at a time, and no parallel fan-out of status writes across lanes. The write is short; a storm of them is
what the secondary rate limit answers. The merge child already serializes the merges; the same discipline applies to
the card.

## What this costs

A sprint of four lanes used to resolve the full board in every agent of every phase — roughly 16 `item-list` scans per
run — and retried a stuck merge in a loop for 40 minutes. One cached snapshot per run plus REST reads keeps the GraphQL
budget for the board and the merges. The MCP GitHub server may use a different credential; its budget is separate, so
do not assume its failures and the shell's are the same bucket.
