# Deployer: the Deploying status — design

The board already carries a `Deploying` status between `In review` and `In Testing`, but no agent moves a card
through it. The deployer merges, waits for the deployment and closes the story without ever changing the status, so a
story merged and mid-deployment looks exactly like one still waiting for review. This change makes the deployer own
the missing transition.

## Goal

When the deployer starts a deployment — that is, once its merge has succeeded — it moves the card from
`tracker.statuses.review` to `tracker.statuses.deploying`. When every deployment run is green and the story is closed,
it moves the card to `tracker.statuses.in_testing`, as it does today.

## Non-goals

- No change to who moves the card out of `In Testing`: the user runs the QA and moves it to `Done`.
- No change to the review loop, the conflict-resolution passes or the merge gate.
- No board change: the `Deploying` option exists (project `ndopify`, #6).
- No change to the deployer's permissions.

## Decisions

- **Move after the merge, not before the gate.** The status change is the first thing §3 (deployment) does, so it
  also happens on a merged resume when §1 and §2 are skipped. A refused merge, a red check or a §2b conflict handoff
  never moves the card: those runs still end in `In review`.
- **A failed deployment stays in `Deploying`.** A run still red after its two restarts, or a rerun GitHub refuses,
  leaves the card in `Deploying` and the issue open. `In review` no longer describes a merged story, and the card
  needs to show that a human must act. Running `story merge <pr-number>` resumes the deployer from `Deploying`.
- **`Deploying` is a valid starting state.** The deployer's precondition and §1 accept a story in `In review` or
  `Deploying`; a `Deploying` story whose PR is not merged is a stop, because the status and the merge disagree.
- **The label lives in the profile.** `tracker.statuses.deploying` is added to `.claude/project-profile.md`; the
  agents and skills keep naming it through the profile, never as a literal.

## Affected files

- `.claude/project-profile.md` — the new `deploying` status.
- `.claude/agents/deployer.md` — precondition, board options, §1 gate, §3 move, blocked case, report, stop list.
- `.claude/skills/story/SKILL.md` — the `merge` mode and the `ship` start-point table.
- `.claude/skills/ship-sprint/SKILL.md` — the merge-blocked report.
- `docs/agentic-workflow.md` — the board table and the deployer's rows.
