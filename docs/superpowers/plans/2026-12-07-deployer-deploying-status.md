# Deployer Deploying Status Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the `deployer` move a story's card from `In review` to `Deploying` once its merge succeeds, and to `In Testing` when the deployment is green and the issue closed.

**Architecture:** Prose-only change to five files. `.claude/project-profile.md` gains `tracker.statuses.deploying`; `.claude/agents/deployer.md` accepts that status as a starting state and moves the card at the start of §3 (deployment), which covers the merged-resume path; the `story` and `ship-sprint` skills treat `Deploying` as a valid merged state and as the status a blocked merge leaves behind; `docs/agentic-workflow.md` documents the column. No permission, workflow, application or release change.

**Tech Stack:** Markdown agent instructions; the `gh` CLI (`gh project item-edit`); `grep` for verification.

**Spec:** `docs/superpowers/specs/2026-12-07-deployer-deploying-status-design.md` (on the `design` branch).

## Global Constraints

- The status label lives only in `.claude/project-profile.md`; every agent and skill names it as `tracker.statuses.deploying`, never as a literal. (repository rule: never hardcode a status label)
- The deployer moves the card to `Deploying` only after a successful merge — at the start of §3 — so a red check, a refused merge or a §2b conflict handoff leaves it in `tracker.statuses.review`. (the approved design)
- A deployment still red after its restarts leaves the card in `tracker.statuses.deploying` and the issue open; `story merge <pr-number>` resumes from there. (the approved design)
- `Deploying` with an unmerged PR is a stop; the status and the merge disagree.
- The deployer still never moves a story to Done; the user's QA and the move to `tracker.statuses.done` are theirs.
- No frontmatter, permission, workflow, application, module, DTO or release change.
- The behaviour and the four documents that describe it ship in the same PR. (DOC-3)
- Instructions and comments stay in English. (DOC-4)
- Each task commits on the implementation branch; the plan and spec stay on the `design` branch.

## Review Focus

- A merged story left in `In review` while the deployment runs — the move must be the first action of §3, and it must also happen on a merged resume when §1 and §2 are skipped.
- A card moved to `Deploying` by a run that never merged — gate validation, the checks wait and the conflict handoff run before the merge and must not touch the status.
- A failed deployment reported with `STATUS: <tracker.statuses.review>` — after a successful merge the card is in `Deploying`, and the blocked report must say so.
- `story ship` refusing to resume a merged PR whose story is `Deploying` ("a merged pull request in any other status") — the start-point table must route it to the `deployer`.
- `ship-sprint`, the deployer's board reads and the docs disagreeing on the status name or the blocked case — every reader of the merged state must accept `Deploying`.

---

### Task 1: Profile and deployer — accept `Deploying` as a starting state

**Files:**
- Modify: `.claude/project-profile.md` (`tracker.statuses`)
- Modify: `.claude/agents/deployer.md` (frontmatter description, intro, *Precondition*, *Story tracker*, §1 *Gate*)

**Interfaces:**
- Consumes: nothing.
- Produces the status key Task 2 uses: `tracker.statuses.deploying`, resolved from the board's `Deploying` option.

- [ ] **Step 1: Add the status to the profile**

After the line `    review: In review` in `tracker.statuses`, insert:

```yaml
    deploying: Deploying
```

- [ ] **Step 2: Name the move in the agent's description and intro**

In the frontmatter, replace:

```markdown
description: Use when a PR is approved and ready to ship — merge it, wait for its deployment, then close the story and move it to the testing status.
```

with:

```markdown
description: Use when a PR is approved and ready to ship — merge it, move the story to the deploying status, wait for its deployment, then close the story and move it to the testing status.
```

In the intro, replace:

```markdown
You ship one story: merge the pull request a review approved on its head, wait for the deployment the merge starts,
then close the story and move it to the testing status.
```

with:

```markdown
You ship one story: merge the pull request a review approved on its head — the card moves to the deploying status —
wait for the deployment the merge starts, then close the story and move it to the testing status.
```

- [ ] **Step 3: Accept `Deploying` in the precondition**

Replace:

```markdown
**Precondition:** the PR's body references a story (the profile's `repository.story_ref`), that story is in the
profile's `tracker.statuses.review`, and the PR is open or merged. A merged PR skips the gate and the merge and resumes
at the deployment wait.
```

with:

```markdown
**Precondition:** the PR's body references a story (the profile's `repository.story_ref`), that story is in the
profile's `tracker.statuses.review` or `tracker.statuses.deploying`, and the PR is open or merged. A story in
`tracker.statuses.deploying` is a resume: its merge succeeded and its deployment did not finish. A merged PR skips the
gate and the merge and resumes at the deployment wait.
```

- [ ] **Step 4: Require the board option**

Replace:

```markdown
no board, or more than one, stop and ask. The deployer needs the options for `tracker.statuses.review` and
`tracker.statuses.in_testing`; a board without an equivalent for either is a stop-and-ask.
```

with:

```markdown
no board, or more than one, stop and ask. The deployer needs the options for `tracker.statuses.review`,
`tracker.statuses.deploying` and `tracker.statuses.in_testing`; a board without an equivalent for any of them is a
stop-and-ask.
```

- [ ] **Step 5: Stop on a `Deploying` story whose PR is not merged**

In §1, replace:

```markdown
from the story (*Story tracker*). The story must be in
`tracker.statuses.review`; a story in `tracker.statuses.in_testing` or `tracker.statuses.done` ends the run.
```

with:

```markdown
from the story (*Story tracker*). The story must be in `tracker.statuses.review`; a story in
`tracker.statuses.deploying` here has an unmerged PR, so the status and the merge disagree — a stop. A story in
`tracker.statuses.in_testing` or `tracker.statuses.done` ends the run.
```

- [ ] **Step 6: Verify and commit**

```bash
grep -n 'deploying: Deploying' .claude/project-profile.md
grep -c 'tracker.statuses.deploying' .claude/agents/deployer.md
git add .claude/project-profile.md .claude/agents/deployer.md
git commit -m "docs(agents): accept the Deploying status in the deployer"
```

Expected: one profile match; the deployer count is 4.

### Task 2: Deployer — move the card and keep a failed deployment there

**Files:**
- Modify: `.claude/agents/deployer.md` (§3 *Deployment*, *Report*, *Stop and ask*, *Done when*)

**Interfaces:**
- Consumes: `tracker.statuses.deploying` from Task 1.
- Produces: the status vocabulary the `story` and `ship-sprint` skills describe in Tasks 3–4 — the card is `Deploying` from the merge to the close, and stays there when the deployment blocks.

- [ ] **Step 1: Move the card when §3 starts**

In §3, replace:

```markdown
## 3. Deployment

The deployment is the set of GitHub Actions runs the merge commit started on the profile's
`repository.default_branch`.
```

with:

```markdown
## 3. Deployment

Before reading the runs, move the story to `tracker.statuses.deploying` (*Story tracker*); a story already there is
left as it is. This is the only status move before §4: §1's gate, the checks wait and §2b run before the merge, so a
story that never merged stays in `tracker.statuses.review`. A merged resume (§1 and §2 skipped) reaches this section
too and makes the same move.

The deployment is the set of GitHub Actions runs the merge commit started on the profile's
`repository.default_branch`.
```

- [ ] **Step 2: Leave a blocked deployment in `Deploying`**

In §3, replace:

```markdown
  block: report the run URL, the conclusion, the attempt and how many restarts were made, and leave the story in
  `tracker.statuses.review` and the issue open.
```

with:

```markdown
  block: report the run URL, the conclusion, the attempt and how many restarts were made, and leave the story in
  `tracker.statuses.deploying` and the issue open — the merge succeeded, so the card stays where the deployment left
  it, and running `merge <pr-number>` again resumes from there.
```

- [ ] **Step 3: Report the blocked status correctly**

In *Report*, replace:

```markdown
still red after its restarts keeps `STATUS: <tracker.statuses.review>` and `APPROVAL: yes`.
```

with:

```markdown
still red after its restarts keeps `STATUS: <tracker.statuses.deploying>` and `APPROVAL: yes`.
```

- [ ] **Step 4: Stop list and Done when**

In *Stop and ask*, replace `lacks the review or testing status` with `lacks the review, deploying or testing status`.

In *Done when*, replace:

```markdown
(no approved head, a red check, a run still red after its restarts, a refused rerun, a refused merge for another
reason, a null merge commit, a dirty worktree, a surviving local branch, a missing profile value)
```

with:

```markdown
(no approved head, a red check, a run still red after its restarts — the card then stays in
`tracker.statuses.deploying` — a refused rerun, a refused merge for another reason, a null merge commit, a dirty
worktree, a surviving local branch, a missing profile value)
```

- [ ] **Step 5: Verify and commit**

```bash
f=.claude/agents/deployer.md
grep -q 'Before reading the runs, move the story to `tracker.statuses.deploying`' "$f" && \
grep -q 'the card stays where the deployment left' "$f" && \
grep -q 'STATUS: <tracker.statuses.deploying>' "$f" && \
grep -q 'lacks the review, deploying or testing status' "$f" && \
grep -q 'the card then stays in' "$f" && echo PASS
```

Expected: `PASS`. Also read §3 and confirm the move paragraph comes before the runs listing and applies to the merged
resume.

- [ ] **Step 6: Commit**

```bash
git add .claude/agents/deployer.md
git commit -m "feat(agents): move the card to Deploying while the deployer ships"
```

### Task 3: `story` skill — a Deploying story resumes the deployer

**Files:**
- Modify: `.claude/skills/story/SKILL.md` (`merge <pr-number>` mode, *Ship* start-point table)

**Interfaces:**
- Consumes: the status timing from Task 2.
- Produces: the routing Tasks 4–5 rely on — `Deploying` is a merged-in-flight state, not a disagreement.

- [ ] **Step 1: Name the in-flight status in the merge mode**

In the `merge <pr-number>` paragraph of *Modes*, replace:

```markdown
The story ends in `tracker.statuses.in_testing`, not Done: the QA and the move to Done are the user's. A deployment still red after its restarts leaves the story in `tracker.statuses.review` and the issue open; report
the failing run and every attempt.
```

with:

```markdown
The card moves from `tracker.statuses.review` to `tracker.statuses.deploying` at the merge and ends in
`tracker.statuses.in_testing`, not Done: the QA and the move to Done are the user's. A deployment still red after its
restarts leaves the story in `tracker.statuses.deploying` and the issue open; report the failing run and every attempt.
```

- [ ] **Step 2: Route a merged PR in `Deploying` to the deployer**

In the *Ship* start-point table, replace:

```markdown
| a merged pull request, with the story in `tracker.statuses.review` | `deployer` |
```

with:

```markdown
| a merged pull request, with the story in `tracker.statuses.review` or `tracker.statuses.deploying` | `deployer` |
```

- [ ] **Step 3: Verify and commit**

```bash
f=.claude/skills/story/SKILL.md
grep -q 'tracker.statuses.deploying' "$f" && \
grep -q 'leaves the story in `tracker.statuses.deploying`' "$f" && \
grep -q 'or `tracker.statuses.deploying` | `deployer`' "$f" && echo PASS
git add .claude/skills/story/SKILL.md
git commit -m "docs(story): resume the deployer from Deploying"
```

Expected: `PASS`.

### Task 4: `ship-sprint` — a blocked merge leaves the card in `Deploying`

**Files:**
- Modify: `.claude/skills/ship-sprint/SKILL.md` (*Reports* table, merge `blocked` row)

**Interfaces:**
- Consumes: the blocked status from Task 2.
- Produces: nothing later tasks use.

- [ ] **Step 1: Fix the blocked row**

Replace:

```markdown
| merge `blocked` — a deployment still red after its restarts, a refused merge, a surviving worktree or branch | record the reason, stop the run; the story stays in `tracker.statuses.review` |
```

with:

```markdown
| merge `blocked` — a deployment still red after its restarts, a refused merge, a surviving worktree or branch | record the reason, stop the run; a story whose merge succeeded stays in `tracker.statuses.deploying` (a refused merge, before any deployment, leaves it in `tracker.statuses.review`) |
```

- [ ] **Step 2: Verify and commit**

```bash
grep -q 'stays in `tracker.statuses.deploying`' .claude/skills/ship-sprint/SKILL.md && echo PASS
git add .claude/skills/ship-sprint/SKILL.md
git commit -m "docs(ship-sprint): a blocked deployment leaves the card in Deploying"
```

Expected: `PASS`.

### Task 5: Docs — the board gains the Deploying column

**Files:**
- Modify: `docs/agentic-workflow.md` (*The board* table, agent row, command row)

**Interfaces:**
- Consumes: the behaviour Tasks 2–4 describe.
- Produces: nothing later tasks use.

- [ ] **Step 1: Add the board row**

After `| In review | \`developer\` | the pull request is open and references the story |`, insert:

```markdown
| Deploying | `deployer` | merged; waiting for the deployment workflow to finish |
```

- [ ] **Step 2: Name the move in the deployer's rows**

In the `deployer` agent row (one line — keep the table row on one line), replace:

```markdown
waits for its deployment (restarting a failed run up to twice), closes the story, moves it to In Testing
```

with:

```markdown
moves the card to Deploying, waits for its deployment (restarting a failed run up to twice), closes the story, moves it to In Testing
```

In the `story merge <pr-number>` command row (one line), replace:

```markdown
| `story merge <pr-number>` | `deployer` | merge, wait for deployment (restarting a failed run up to twice), close the story, In Testing
```

with:

```markdown
| `story merge <pr-number>` | `deployer` | merge (In review → Deploying), wait for deployment (restarting a failed run up to twice), close the story, In Testing
```

- [ ] **Step 3: Verify and commit**

```bash
f=docs/agentic-workflow.md
grep -q '^| Deploying | `deployer` |' "$f" && \
grep -q 'moves the card to Deploying' "$f" && \
grep -q 'merge (In review → Deploying)' "$f" && echo PASS
git add docs/agentic-workflow.md
git commit -m "docs: the board documents the Deploying status"
```

Expected: `PASS`.

---

**Done when:** every task is committed, `grep -rn 'statuses.deploying' .claude docs/agentic-workflow.md` shows the
profile key and each reader, no agent or skill still says a failed deployment leaves the story in
`tracker.statuses.review`, and the plan's own `Spec` file is on the `design` branch.
