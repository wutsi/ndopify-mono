# Deployer restart of a failed deployment run Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let the deployer rerun a failed or timed-out deployment run up to two times, with a visible PR trace, before it blocks and leaves the story in In review.

**Architecture:** Prose-only change to five instruction/doc files. `.claude/agents/deployer.md` §3 gains the restart loop — read the run's `attempt`, classify the conclusion, sleep about 30 seconds, `gh run rerun` the whole run, poll `gh run view --json status,conclusion,attempt` until the new attempt completes, and re-classify — plus one PR comment per restart. Its *Report*, *Stop and ask* and *Done when* name the attempts and the still-red case. The `story` and `ship-sprint` skills and the two deployer docs describe the restarts without restating the cap. No permission, workflow, application or release change.

**Tech Stack:** Markdown agent instructions; the `gh` CLI (`gh run rerun`, `gh run view --json status,conclusion,attempt`); `sleep`.

**Spec:** the enriched body of issue #576 — https://github.com/wutsi/ndopify-mono/issues/576 (the design artifact; no separate spec document).

## Global Constraints

- The cap is the run's own `run_attempt`: restart only while `attempt < 3`, so at most two restarts. Attempt 1 is the original; a human's earlier rerun counts and is not fresh budget. (OPS-2)
- Only `failure` and `timed_out` restart. `cancelled`, `startup_failure`, `action_required` and every other conclusion block at once with the run URL, conclusion and attempt. (OPS-2)
- Rerun the whole run (`gh run rerun <run-id>`), never `--failed`; sleep about 30 seconds first; poll `gh run view <run-id> --json status,conclusion,attempt` until the expected attempt is `completed`. (OPS-2)
- A refused rerun consumes no attempt, posts no restart comment, and blocks with the reason. (OPS-2)
- One PR comment per restart: the deployer's attribution footer, the run link and `attempt <n>/3`, and no `NEXT:` line. (OPS-17)
- The story stays in `tracker.statuses.review` until every selected run is green; the deployer never moves it to Done.
- The concrete policy — cap, restartable conclusions, sleep, poll and comment — lives once, in §3; the other files name the behavior, not the numbers. (SOC-1, DRY-1)
- No frontmatter or permission change (`shell: "*"` already allows `gh run rerun`), no `.github/workflows/` change, no application, module, DTO or release. (YAGNI-1, BIND-1)
- The behavior change and the four documents that describe it ship in the same PR. (DOC-3)
- Instructions and comments stay in English. (DOC-4)
- The existing vocabulary — attempt, conclusion, restart — is reused rather than inventing new terms. (KISS-5)

## Review Focus

- A restart at `attempt` 3, or a local counter instead of GitHub's `run_attempt`, so a human's earlier rerun grants fresh budget — the cap must be read from the run each time.
- A non-restartable conclusion restarted (`cancelled`, `startup_failure`, `action_required`, `skipped`, `neutral`, `stale`) or a `--failed` rerun — only `failure` and `timed_out` restart, and the whole run is rerun.
- A restart PR comment with a `NEXT:` line, without the footer, or more than one per restart — `story ship`'s handoff detection must not mistake it for a handoff.
- A merged resume that blocks on a failed run inside the cap instead of restarting — the loop must apply with §1 skipped.
- A doc that restates the cap or the conclusions and drifts from §3 — the numbers live once, and the four other files only name the behavior.

---

### Task 1: Deployer §3 — read the attempt and restart a red run

**Files:**
- Modify: `.claude/agents/deployer.md` (§3 *Deployment*, lines 218–237)

**Interfaces:**
- Consumes: nothing.
- Produces the vocabulary Tasks 2–5 describe: the run's `attempt` (from `attempt: .run_attempt`), the restartable conclusions (`failure`, `timed_out`), the cap (`attempt < 3`), the `attempt <n>/3` comment, and the merged-resume rule.

- [ ] **Step 1: Add the attempt to the runs listing**

In §3's `gh api` call, replace the `--jq` expression

```bash
  --jq '.workflow_runs[] | {databaseId: .id, path, name, status, conclusion, url: .html_url}'
```

with

```bash
  --jq '.workflow_runs[] | {databaseId: .id, path, name, status, conclusion, attempt: .run_attempt, url: .html_url}'
```

- [ ] **Step 2: Replace the two closing bullets with the restart loop**

Replace:

```markdown
- Wait for each selected run: `gh run watch <run-id> --exit-status`.
- Only `success` counts as deployed. Any other conclusion (`failure`, `cancelled`, `timed_out`, `startup_failure`, …)
  stops the run: report the run's URL, and leave the story in `tracker.statuses.review` and the issue open.
```

with:

```markdown
- Wait for each selected run to finish: a run the listing already reports as `completed` is classified at once;
  otherwise poll `gh run view <run-id> --json status,conclusion,attempt` about every 30 seconds until `status` is
  `completed`, or use `gh run watch <run-id>`, whose non-zero exit on a red run is classified below, never an
  immediate stop.
- A run whose conclusion is `success` is deployed. A run whose conclusion is `failure` or `timed_out` is restarted
  while its `attempt` is below 3 — the cap is the run's own `run_attempt`, so attempt 1 is the original and the
  deployer starts at most two restarts; a human's earlier rerun counts, it is not fresh budget:
  1. Wait about 30 seconds (`sleep 30`).
  2. Rerun the whole run: `gh run rerun <run-id>`, never `--failed` — the artifact upload and the deploy belong to
     the same attempt. A non-zero exit (GitHub refuses: the run is too old, another rerun is running, the workflow is
     disabled) consumes no attempt: block with the run URL and the refusal reason.
  3. Comment the PR once with the attribution footer and the run link, stating `attempt <n>/3`, where `<n>` is the
     attempt the rerun starts (2 or 3) and the comment also names the previous conclusion. It carries no `NEXT:` line,
     so the orchestrator cannot mistake it for a handoff. If the comment cannot be posted, report `OUTCOME: blocked`
     with the reason.
  4. Poll `gh run view <run-id> --json status,conclusion,attempt` about every 30 seconds until the run's `attempt`
     is `<n>` and its `status` is `completed` — a poll still showing the old attempt is a retry, not a result — and
     classify that attempt's conclusion, back at this list. A new `failure`/`timed_out` below 3 restarts again.
- A run at `attempt` 3 that is still `failure` or `timed_out`, a run whose conclusion is any other value
  (`cancelled`, `startup_failure`, `action_required`, `skipped`, `neutral`, `stale`, …), or a refused rerun is a
  block: report the run URL, the conclusion, the attempt and how many restarts were made, and leave the story in
  `tracker.statuses.review` and the issue open.
- A merged resume (§1 skipped) reaches this section with no gate and applies the same loop: a failed run still
  inside the cap is restarted, not blocked.
```

- [ ] **Step 3: Verify the policy is in §3**

Run:

```bash
f=.claude/agents/deployer.md
grep -q 'attempt: .run_attempt' "$f" && \
grep -q 'gh run rerun <run-id>' "$f" && \
grep -q 'never `--failed`' "$f" && \
grep -q 'attempt` is below 3' "$f" && \
grep -q 'attempt <n>/3' "$f" && \
grep -q 'no `NEXT:` line' "$f" && \
grep -q 'A merged resume' "$f" && echo PASS
```

Expected: `PASS`. Also confirm each of `cancelled`, `startup_failure` and `action_required` appears in the block
bullet.

- [ ] **Step 4: Commit**

```bash
git add .claude/agents/deployer.md
git commit -m "feat(agents): let the deployer restart a failed deployment run"
```

### Task 2: Deployer — name the attempts in the report, the stop list and Done when

**Files:**
- Modify: `.claude/agents/deployer.md` (*Report*, *Stop and ask*, *Done when*)

**Interfaces:**
- Consumes: the attempt vocabulary and the still-red case from Task 1.
- Produces: nothing later tasks use.

- [ ] **Step 1: Report the attempt counts and the still-red case**

In *Report*, replace:

```markdown
`NEXT: none`, with the deployment run links (or `no deployment run`) and the removed worktree and branch in `NOTES`.
An error — a red check, a merge refused for a reason other than a conflict, a null merge commit, a red deployment
run, a local branch that survives its deletion — is `OUTCOME: blocked`, the reason and the failing run or branch in
`NOTES`; a red deployment keeps `STATUS: <tracker.statuses.review>` and `APPROVAL: yes`.
```

with:

```markdown
`NEXT: none`, with the deployment run links and their attempt counts (or `no deployment run`) and the removed
worktree and branch in `NOTES`. An error — a red check, a merge refused for a reason other than a conflict, a null
merge commit, a deployment run still red after its two restarts or a rerun GitHub refuses, a local branch that
survives its deletion — is `OUTCOME: blocked`, the reason and the failing run or branch in `NOTES`; a deployment run
still red after its restarts keeps `STATUS: <tracker.statuses.review>` and `APPROVAL: yes`.
```

- [ ] **Step 2: Stop and ask — the restart cap**

In *Stop and ask*, replace `deployment run is red;` (it wraps across two lines, after `the merge commit is null; a`)
with `deployment run is still red after its two restarts, or a rerun GitHub refuses;`.

Then replace:

```markdown
- An error above (red check, wrong base, a refused merge for another reason, null commit, red deployment, surviving
  branch) ends with `OUTCOME: blocked`.
```

with:

```markdown
- An error above (red check, wrong base, a refused merge for another reason, null commit, a run still red after its
  restarts, a refused rerun, surviving branch) ends with `OUTCOME: blocked`.
```

- [ ] **Step 3: Done when — green after its restarts**

In *Done when*, replace `The PR is merged, every selected deployment run is green, the issue is closed` with
`The PR is merged, every selected deployment run is green after its restarts, the issue is closed`.

Replace `(no approved head, a red check or run, a refused merge for another reason, a null merge commit, a dirty
worktree, a surviving local branch, a missing profile value)` with `(no approved head, a red check, a run still red
after its restarts, a refused rerun, a refused merge for another reason, a null merge commit, a dirty worktree, a
surviving local branch, a missing profile value)`.

- [ ] **Step 4: Verify the report names the attempts**

Run:

```bash
f=.claude/agents/deployer.md
grep -q 'their attempt counts' "$f" && \
grep -q 'still red after its two restarts' "$f" && \
grep -q 'still red after its restarts' "$f" && \
grep -q 'a refused rerun' "$f" && echo PASS
```

Expected: `PASS`.

- [ ] **Step 5: Commit**

```bash
git add .claude/agents/deployer.md
git commit -m "docs(agents): report the deployer's deployment attempts"
```

### Task 3: `story` skill — a red deployment is red after its restarts

**Files:**
- Modify: `.claude/skills/story/SKILL.md` (the `merge <pr-number>` paragraph)

**Interfaces:**
- Consumes: the restart behavior of Task 1.
- Produces: nothing later tasks use.

- [ ] **Step 1: Rewrite the red-deployment sentence**

In the `merge <pr-number>` paragraph of *Modes*, replace the sentence that wraps across two lines (the first line ends
with `A red`):

```markdown
A red
deployment leaves the story in `tracker.statuses.review` and the issue open; report the failing run.
```

with:

```markdown
A deployment still red after its two restarts leaves the story in `tracker.statuses.review` and the issue open; report
the failing run and every attempt.
```

- [ ] **Step 2: Verify and commit**

```bash
grep -n 'still red after its two restarts' .claude/skills/story/SKILL.md
git add .claude/skills/story/SKILL.md
git commit -m "docs(story): a red deployment is red after its restarts"
```

Expected: one match.

### Task 4: `ship-sprint` — the merge slot says the deployer restarts

**Files:**
- Modify: `.claude/skills/ship-sprint/SKILL.md` (*Lanes and resource locks*, *Run file*, *Reports*)

**Interfaces:**
- Consumes: the restart behavior of Task 1.
- Produces: nothing later tasks use.

- [ ] **Step 1: The merge-slot note**

Replace `a merge child builds nothing locally — the deployer only merges and watches CI.` (it wraps after `builds`)
with `a merge child builds nothing locally — the deployer only merges, watches CI and restarts a failed run (up to
twice).`

- [ ] **Step 2: The two "red deployment" mentions**

In *Run file*, replace:

```markdown
a red deployment, a refused merge
```

with:

```markdown
a deployment still red after its restarts, a refused merge
```

In *Reports*, replace:

```markdown
| merge `blocked` — red deployment, refused merge, surviving worktree or branch | record the reason, stop the run; the story stays in `tracker.statuses.review` |
```

with:

```markdown
| merge `blocked` — a deployment still red after its restarts, a refused merge, a surviving worktree or branch | record the reason, stop the run; the story stays in `tracker.statuses.review` |
```

- [ ] **Step 3: Verify and commit**

```bash
grep -n 'restarts a failed run' .claude/skills/ship-sprint/SKILL.md
grep -n 'still red after its restarts' .claude/skills/ship-sprint/SKILL.md
git add .claude/skills/ship-sprint/SKILL.md
git commit -m "docs(ship-sprint): the deployer restarts a failed deployment run"
```

Expected: one match for the merge-slot note and two for the red-deployment mentions.

### Task 5: The two deployer rows say it restarts a failed run

**Files:**
- Modify: `.claude/agents/README.md` (the required-skills table, the `deployer` row)
- Modify: `docs/agentic-workflow.md` (*The agents* and *Running it* tables)

**Interfaces:**
- Consumes: the restart behavior of Task 1.
- Produces: nothing later tasks use.

- [ ] **Step 1: Agents README**

Replace:

```markdown
| `deployer` | none — it merges, waits and reports |
```

with:

```markdown
| `deployer` | none — it merges, waits, restarts a failed run and reports |
```

- [ ] **Step 2: `docs/agentic-workflow.md`**

In *The agents*, replace:

```markdown
Merges the approved pull request, waits for its deployment, closes the story
```

with:

```markdown
Merges the approved pull request, waits for its deployment (restarting a failed run up to twice), closes the story
```

In *Running it*, replace:

```markdown
| `story merge <pr-number>` | `deployer` | merge, wait for deployment, close the story, In Testing
```

with:

```markdown
| `story merge <pr-number>` | `deployer` | merge, wait for deployment (restarting a failed run up to twice), close the story, In Testing
```

- [ ] **Step 3: Verify and commit**

```bash
grep -n 'restarts a failed run' .claude/agents/README.md
grep -n 'restarting a failed run up to twice' docs/agentic-workflow.md
git add .claude/agents/README.md docs/agentic-workflow.md
git commit -m "docs: the deployer restarts a failed deployment run"
```

Expected: one match in each file (`docs/agentic-workflow.md` has two).

### Task 6: Verify the five files agree and the change is scoped

**Files:**
- None modified.

**Interfaces:**
- Consumes: Tasks 1–5.
- Produces: the acceptance evidence for the report.

- [ ] **Step 1: Run the policy and agreement greps**

```bash
set -e
f=.claude/agents/deployer.md
grep -q 'attempt: .run_attempt' "$f"
grep -q 'gh run rerun <run-id>' "$f"
grep -q 'never `--failed`' "$f"
grep -q '`attempt` is below 3' "$f"
grep -q 'attempt <n>/3' "$f"
grep -q 'no `NEXT:` line' "$f"
grep -q 'A merged resume' "$f"
grep -q 'still red after its two restarts' "$f"
grep -q 'still red after its restarts' .claude/skills/story/SKILL.md
grep -q 'restarts a failed run' .claude/skills/ship-sprint/SKILL.md
grep -q 'restarts a failed run' .claude/agents/README.md
grep -q 'restarting a failed run up to twice' docs/agentic-workflow.md
echo PASS
```

Expected: `PASS`.

- [ ] **Step 2: Walk the classification table against the prose**

For each row, locate the paragraph of §3 that decides it and write the attempt/action in the PR body:

| Starting attempt | Conclusion | Expected deployer action |
|---|---|---|
| 1 | `failure` | sleep 30 s, rerun, comment `attempt 2/3`, poll, classify attempt 2 |
| 1 | `timed_out` | sleep 30 s, rerun, comment `attempt 2/3`, poll, classify attempt 2 |
| 2 | `failure` | sleep 30 s, rerun, comment `attempt 3/3`, poll, classify attempt 3 |
| 2 | `success` | deployed; no restart, no comment |
| 3 | `failure` | block with URL, conclusion, attempt, two restarts; In review, issue open |
| 1 | `cancelled` | block at once with URL, conclusion, attempt; no comment |
| 1 | `startup_failure` | block at once with URL, conclusion, attempt; no comment |
| 2 | `failure`, rerun refused | block with the refusal reason; no attempt consumed, no restart comment |
| merged resume, 1 | `failure` | restart; do not block |
| no selected run | — | close as today (`No deployment run started`) |

- [ ] **Step 3: Confirm the diff is scoped**

```bash
git diff --stat origin/main...HEAD
git diff --name-only origin/main...HEAD
```

Expected: exactly `.claude/agents/deployer.md`, `.claude/skills/story/SKILL.md`,
`.claude/skills/ship-sprint/SKILL.md`, `.claude/agents/README.md` and `docs/agentic-workflow.md` — no
`.github/workflows/`, no module, no DTO, no `pom.xml`, and no frontmatter permission line changed.

- [ ] **Step 4: Read-through**

Read §3 end to end and confirm: the attempt comes from GitHub, not a local counter; the cap is checked before every
rerun; the comment is written only after a rerun succeeds and has no `NEXT:`; a block names URL, conclusion and
attempt; the merged resume is explicit; the four other files agree and restate neither the cap nor the conclusion
list.
