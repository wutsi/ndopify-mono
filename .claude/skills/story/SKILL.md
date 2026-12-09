---
name: story
description: Use to take a story through its lifecycle by orchestrating the analyst, developer, reviewer and deployer agents - `groom <story-id>`, `implement <story-id>` (`push` is an alias), `review <pr-number>`, `merge <pr-number>`, `ship <story-id>` (`--to-review` stops at the approved pull request). Triggers on "groom story", "implement story", "push story", "review story PR", "merge story PR", "ship story" - not for a generic PR review.
---

# Story workflow

You orchestrate one story through its lifecycle. The agents own the work; you validate the argument, dispatch the
right agent, relay its gates and follow its report. You never implement, review, merge, push, edit the board or touch
git yourself.

**Arguments:** `$ARGUMENTS` is `<mode> <id>`. Modes: `groom <story-id>`, `implement <story-id>`, `push <story-id>`
(an alias of `implement`), `review <pr-number>`, `merge <pr-number>`, `ship <story-id>`, `ship <story-id> --to-review`
(the chain stops at the approved pull request). If the mode or the id is missing, ask for it — never guess the story or
the pull request.

**Read first:** the repository's agent instructions (`AGENTS.md`, or `CLAUDE.md` when there is no `AGENTS.md`),
`MEMORY.md`, and the project profile (`.claude/project-profile.md`), including the reference documents it lists under
`references` — notably the GitHub API budget (`GHB-*`). Their rules win. The profile
supplies `tracker.statuses.*`, `repository.story_ref` and `repository.default_branch`. If the profile is missing or its
`platform` is not `github`, stop and ask. Never hardcode a board, a field id, a status label or a branch.

## Agents

| Mode | Agent | The agent's done |
|---|---|---|
| `groom <story-id>` | `analyst` | `STATUS: <tracker.statuses.ready>`, `NEXT: implement <id>` |
| `implement <story-id>`, `push <story-id>` | `developer` | `NEXT: review <pr>`, or `STATUS: <tracker.statuses.done>` for a library-only story |
| `review <pr-number>` | `reviewer` | `APPROVAL: yes`, `NEXT: merge <pr>` — or `OUTCOME: handoff`, `NEXT: implement <id>` |
| `merge <pr-number>` | `deployer` | `STATUS: <tracker.statuses.in_testing>`, `NEXT: none` — or a handoff: `NEXT: review <pr>` (new head) or `NEXT: implement <id>` (semantic) |
| `ship <story-id>` | `developer` → `reviewer` → `deployer` | the chain in *Ship* |
| `ship <story-id> --to-review` | `developer` → `reviewer` | `OUTCOME: staged`, `STATUS: <tracker.statuses.review>` |

`designer` is a child of the analyst (a story) or the product-manager (a PRD). Never dispatch it from this skill.

## Dispatch

- **Dispatch in the foreground.** Never set the subagent tool's background flag: the call returns the child's report,
  so this session cannot end its turn with a phase still running. Independent children of one step go in that same
  step, where they still run together. Background belongs to `ship-sprint`'s root alone.
- **A report is the completion signal.** `OUTCOME: done` while `NOTES` names a child still running is a parked
  session, not a finished phase: resume its session, never treat it as done. An idle child is not a finished child.
- Use the harness's subagent tool with the agent ID above (`analyst`, `developer`, `reviewer`, `deployer`), passing the
  mode's id and the repository path. Never a generic agent, never `fork`. A prompt is enough:

  ```text
  Run the <agent> agent for <mode> <id> in <repository path>. Follow your instructions to their "Done when".
  ```

- Model: pass the profile's `agent_models.<harness>.<agent>` as the subagent tool's `model` (`claude` under Claude
  Code). When the harness or the agent has no entry, or the tool takes no model (OpenCode, configured in
  `opencode.jsonc`), pass none.

- Keep the child session id. The agent's final message is its report, in the format of `.claude/agent-report.md` —
  `OUTCOME`, `GATE`, `STORY`, `BRANCH`, `WORKTREE`, `PR`, `PLAN`, `PROTOTYPE`, `STATUS`, `RELEASES`, `APPROVAL`,
  `NEXT`, `NOTES`. Read that, never its tool transcript.
- `OUTCOME: done` — in `ship`, follow `NEXT`; in an explicit mode, report the result and stop.
- `OUTCOME: staged` — only under `--to-review`: report the pull request and the status, and stop. `ship-sprint` owns the
  merge from there.
- `OUTCOME: gate` — show the user the questions in `NOTES`, or the prototype paths (`GATE: prototype`), then send their
  answer to the same child session and wait. If the harness cannot resume a child, re-dispatch the same agent for the
  same phase with the questions already asked and the answers so far: the later phases rebuild their state from git,
  the pull request and the story, but the analyst's answers exist only in that session.
- `OUTCOME: handoff` — the phase ended as expected and another agent continues: in `ship`, follow `NEXT`; in an
  explicit mode, report it and stop.
- `OUTCOME: blocked` — report `NOTES` and stop.
- Unknown agent — report the block (`<agent>` is not registered) and tell the user to register or reload the agents.
  Never fall back to a generic agent or do the phase yourself.

## Modes

### `groom <story-id>`

Grooming starts from `tracker.statuses.backlog` or `tracker.statuses.triaged`: dispatch `analyst <story-id>`. Relay its
question and prototype gates. On done, report `PLAN`, `PROTOTYPE` and `STATUS`; the next action is `implement <id>`.

### `implement <story-id>` and `push <story-id>`

Dispatch `developer <story-id>`. `push` is the same mode, kept as an alias. On done, report `PR` and `STATUS`; next is
`review <pr>`. A library-only story reports `STATUS: <tracker.statuses.done>` and `NEXT: none`: report it and stop.

### `review <pr-number>`

Dispatch `reviewer <pr-number>`. Relay its question gates. On `APPROVAL: yes`, report it; next is `merge <pr>`. A
handoff (`OUTCOME: handoff`, `NEXT: implement <id>`) reports the findings and the developer as the next action. A
`Final` review with findings stops: report the findings in `NOTES`, the pull request link and the reviewer's `NEXT`.

### `merge <pr-number>`

Dispatch `deployer <pr-number>`. Report the deployment outcome, `STATUS`, and the story's removed worktree and local
branch. The card moves from `tracker.statuses.review` to `tracker.statuses.deploying` at the merge and ends in
`tracker.statuses.in_testing`, not Done: the QA and the move to Done are the user's. A deployment still red after its
restarts leaves the story in `tracker.statuses.deploying` and the issue open; report the failing run and every attempt. A branch the
deployer could not delete is a block, reported with the branch name — never a done.

A deployer handoff is not a deployment: report `NEXT: review <pr>` (a mechanical conflict resolved — the head moved and
needs a review) or `NEXT: implement <id>` (a semantic conflict, nothing pushed — the author resolves it). The story
stays in `tracker.statuses.review`; no deployment run exists to report.

## Ship

`ship <story-id>` runs the phases in sequence, each in a fresh agent session. Resolve the start point first.

`--to-review` ends the chain at the reviewer's approval: where the routing below would dispatch the `deployer`, stop
instead and report `OUTCOME: staged` with `PR` and `STATUS: <tracker.statuses.review>`. Nothing else changes — the
routing, the review rounds and the gates are the same. A pull request already merged under `--to-review` is reported
the same way, staged, without dispatching anyone.

Read the story's status once, through the shared board snapshot (GHB-1), and the issue and pull request over REST
(GHB-2):

```bash
bash .claude/scripts/gh-board.sh snapshot <tracker.project>   # writes the cache, prints its path
bash .claude/scripts/gh-board.sh status <id>
gh api -X GET search/issues -f q='repo:<owner>/<repo> is:pr "<repository.story_ref with the id>" in:body' \
  --jq '.items[] | {number, state, merged_at}'
gh api repos/<owner>/<repo>/pulls/<pr>/reviews --jq '.[-1] | {body, commit_id, submitted_at}'
gh api repos/<owner>/<repo>/pulls/<pr> --jq .head.sha
gh api repos/<owner>/<repo>/issues/<pr>/comments --paginate \
  --jq '[.[] | select(.body | contains("ai-agent: deployer"))] | last | {body, createdAt: .created_at}'
```

A deployer handoff is the newest PR comment carrying the deployer's footer. It wins over a review only when its
`createdAt` is later than the review's `submitted_at` and the head has not moved since; with no review row, the handoff
cannot win. Otherwise the review rows below decide.

Replace the id in `repository.story_ref`. If the issue has no project item or more than one, or the search returns
several pull requests, stop and ask.

Route on the latest review's body and `commit_id`: `<Round n|Final> — Approved` on the head → deployer; `Final —
Changes requested` → stop, the cap is reached; `Round n — Changes requested (reviewer)` on the head → reviewer;
`Round n — Changes requested (author)` on the head → developer; any other review whose head has moved since → reviewer.
The head is `gh api repos/<owner>/<repo>/pulls/<pr> --jq .head.sha`.

Resolve the start point in this order; the first row that matches wins:

| State | Start with |
|---|---|
| `tracker.statuses.in_testing` | report shipped and stop; the QA and the move to `tracker.statuses.done` are the user's |
| `tracker.statuses.done` | report done and stop |
| a merged pull request, with the story in `tracker.statuses.review` or `tracker.statuses.deploying` | `deployer` |
| a merged pull request in any other status | stop; the status and the merge disagree |
| `tracker.statuses.backlog` or `tracker.statuses.triaged` | stop; ask the user to run `groom <id>` |
| a closed pull request that is not merged | stop and ask |
| an open pull request whose latest review is `Final — Changes requested` | stop; the three rounds are spent, the user fixes and reruns `review <pr>` |
| an open pull request whose latest deployer handoff is newer than the latest review with no commit since, `NEXT: review <pr>` | `reviewer` (the new head) |
| an open pull request whose latest deployer handoff is newer than the latest review with no commit since, `NEXT: implement <id>` | `developer` (the conflict handoff) |
| an open pull request whose latest review is `Round n — Changes requested (author)` on its head | `developer` (address the review) |
| an open pull request whose latest review is `Round n — Changes requested (reviewer)` on its head | `reviewer` (resume its resolve) |
| an open pull request whose latest review is `<Round n|Final> — Approved` on its head | `deployer` |
| an open pull request, with the story in `tracker.statuses.review` | `reviewer` |
| an open pull request in any other status | stop; the status and the pull request disagree |
| no pull request, with the story in `tracker.statuses.ready` or `tracker.statuses.in_progress` | `developer` |
| no pull request, with the story in `tracker.statuses.review` | `developer` (resume the push) |
| anything else | stop and ask |

Then follow each report's `NEXT`: developer `NEXT: review <pr>` → reviewer; reviewer `NEXT: implement <id>` →
developer; reviewer `NEXT: merge <pr>` → deployer; deployer `NEXT: review <pr>` → reviewer; deployer
`NEXT: implement <id>` → developer (the conflict handoff); deployer `NEXT: none` → the chain ends with the story in
`tracker.statuses.in_testing` and the QA left to the user, provided its report shows the story's worktree and local
branch removed. A developer `STATUS: <tracker.statuses.done>` with `NEXT: none` is a library-only story: the chain
ends there. A gate is relayed and the same session resumed; `blocked` stops the chain.

The main thread only orchestrates: no code, commit, push, review, merge or board edit.

## Report

Report the mode, the phases run, the outcome, the pull request and plan links, the story status, the story's
worktree/branch cleanup, and what is left for the user. Do not repeat the agents' tool output.

## Stop and ask

Stop instead of guessing when: the mode or id is missing; the profile is missing or its platform is not GitHub; an
agent is not registered; an agent is blocked; `ship` cannot resolve the status or finds several pull requests; a gate
needs the user's answer. Never guess a story or a pull request.

## Done when

The mode's agent reported `done` and the report names the next action — after a `merge`, that report also shows the
story's worktree and local branch removed — or the reviewer handed a pass to the developer and the chain is at the
developer, or with `--to-review` the reviewer approved and the report is `OUTCOME: staged`, or the chain stopped on
`blocked` (including a branch the deployer could not delete), on a `Final` review, or on a gate, and the user knows
why.
