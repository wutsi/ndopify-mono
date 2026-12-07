# Agent workflow hardening: the handoff, the force-push rule, and a check on the prompts

## Intent

Close the two live defects the audit found in the merged workflow — the deployer handoff missing from the `story`
skill, and a reviewer whose permission denies the force-push its own procedure instructs — and add the one mechanical
guard that stops that class of drift from recurring: a repository check plus a CI job on the agent files themselves.

## Why

`#571` gave the deployer a conflict resolution and a `handoff` report. `ship-sprint` learned it; `story` did not, so
`story merge` reports a deployment that never happened and `story ship` routes a semantic handoff into a developer that
stops on an approved head. Separately, the reviewer's §4 tells it to rebase and `--force-with-lease` while its
permission denies every `--force` variant, and the global `git push --force*` rule turns it into a human prompt that no
background agent answers. Both are behavioral defects in shipped prose.

Everything else in the workflow is prose: five files read the review label, five read the board statuses, two list the
outcomes. Nothing tests them, so each change re-opens the same drift. A small checker over the prompts is the cheapest
guard that catches it in CI.

## Goals

- `story merge` and `story ship` carry a deployer handoff to the review or to the author.
- The developer can address a conflict handoff on an approved head (the author's job, with the plan in hand).
- No agent or skill instructs a force-push; the reviewer and developer merge the default branch instead of rebasing.
- A `check_agents` script and an `agents.yml` job fail on: an unknown outcome, a malformed round label, a divergent
  `Conflict-Pass` spelling, a profile key that does not exist, a model that differs between `opencode.jsonc` and the
  docs table, a `model:` in an agent file, a force-push instruction.
- The remaining doc contradictions (plan naming, `MEMORY.md` ordering, `staged`, `prd-to-story` worktree,
  OpenCode-only sprint) are resolved.

## Non-goals

- Rewriting the two orchestrators into one routing table. The checker enforces their agreement; the merge is deferred
  until they are testable end to end.
- Changing the review loop, the board vocabulary, or any agent's model.
- Binding the deployer's `edit` path or giving sprint lanes a restricted agent (second pass, needs a harness test).
- Reviewing plans, or adding the QA-failure path (second pass, decisions recorded).
- Application code.

## Anti-goals

- A force-push anywhere in the agents or skills, including `--force-with-lease`.
- A checker that parses prose loosely enough to pass a real drift; each rule gets a failing fixture.
- A CI job that needs a network, a secret or a module build: it runs on a bare runner with `python3`.
- Making the skills less readable to save duplication.

## Constraints

- `.claude/agents/*.md` is shared with Claude Code: no `model:` there, no harness-specific field.
- The repo's CI is per module; a new `agents.yml` triggers on `.claude/**`, the agent docs, the profile, `MEMORY.md`,
  `CLAUDE.md`/`AGENTS.md`, `opencode.jsonc` and the checker itself. No badge, no deploy.
- `python3` stdlib only (`unittest`), so the job needs no install step.
- The prose stays project-agnostic; values come from `.claude/project-profile.md`.

## Approaches

- **A — enforce, don't deduplicate (chosen).** Keep the skills as they are, single-source the review-label rule in
  `docs/agentic-workflow.md`, and add `check_agents` to enforce the cross-file invariants. Cheap, reviewable, and the
  checker pays for itself on the next change; it does not eliminate the duplication.
- **B — one routing file read by both skills.** Removes the duplication properly, but two untestable orchestrators
  must be rewritten together and a single missing row silently strands a story. Rejected for now: the checker makes the
  duplication safe; the refactor earns its place once a dry-run harness exists.
- **C — allow `--force-with-lease` and narrow the global ask.** Keeps the current rebase flows, but depends on the
  harness's glob semantics (unknown for compound commands) and leaves two history styles. Rejected: banning force and
  merging instead makes the workflow uniform with the deployer's rule and needs no glob gamble.

## Decisions

- **`story` handoff.** The mode table gains the handoff outcomes; the merge mode reports `NEXT: review <pr>` (resolved,
  the head moved) or `NEXT: implement <id>` (semantic, unchanged head), story stays in `tracker.statuses.review`.
  The Ship route table gains two rows: an open PR whose deployer handoff asks for a review → `reviewer`; for the author →
  `developer`.
- **Developer conflict handoff.** The precondition gains the case: latest review `Approved` on the head and the
  deployer's handoff comment newer than it. The developer merges `origin/<repository.default_branch>`, resolves under
  §2's rules (the plan is the authority), builds and tests, commits `chore: merge <default> into <branch>`, pushes, and
  reports `NEXT: review <pr>`. It never stops on that state as it does today.
- **No force-push.** Reviewer §4 and developer §4 replace "rebase + `--force-with-lease`" with a merge of
  `origin/<default>` and a plain push: the released commits are already upstream, so they do not appear in the PR's
  three-dot diff. A merge that conflicts is resolved by the author (the developer, when it is the fixer; the reviewer
  hands off). The permission denies and the global ask stay as defence in depth, unreachable. The docs table stops
  promising `--force-with-lease`.
- **`check_agents.py`** in `.github/tools/`, `unittest` tests beside it, `agents.yml` running both. Rules: outcomes,
  round labels, `Conflict-Pass` spelling, profile keys (parsed from the profile's YAML block), model agreement between
  `opencode.jsonc` and the docs table, no `model:` in an agent, no force-push instruction. Each rule names the file and
  line; a clean tree is every rule with no finding.
- **Doc contradictions.** `prd-to-story` gets the throwaway-worktree step (like the product-manager). `MEMORY.md` drops
  "newest last" for "appended; no order required, two lanes keep both". `CLAUDE.md` names both plan conventions (story
  `<id>-<title>`, other work `<YYYY-MM-DD>-<topic>`). `agent-report.md` notes `staged` as a skill outcome.
  `ship-sprint` is labelled OpenCode-only in the docs and the skills README. A `MEMORY.md` line records the
  stale-instruction trap.

## Out of scope

- The routing-table refactor, plan review, the QA-failure path, permission binding, the restricted lane agent.
- `story`'s and `ship-sprint`'s end-to-end behaviour tests (no harness for them yet); the checker is the guard.
- Checker findings a line-based regex cannot see: a status typo inside a fenced block's prose, an `OUTCOME` token
  split across lines, a round label split across lines. Those need a Markdown-aware parser, not a regex.

## Verification

`python3 -m unittest discover -s .github/tools -p 'test_*.py'` is green, `python3 .github/tools/check_agents.py` exits
0 on the branch, and every rule has a failing fixture that proves it fails. Read-through: the deployer handoff is
handled in both orchestrators and by the developer; no file instructs `--force`; the docs table, `opencode.jsonc` and
the agent files agree; `prd-to-story` uses a worktree; the three conventions read consistently.
