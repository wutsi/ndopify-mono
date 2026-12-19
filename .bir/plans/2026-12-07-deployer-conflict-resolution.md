# Deployer conflict resolution Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let the deployer resolve a mechanical merge conflict itself (two passes, then the author), push the branch and send the PR back to review instead of blocking on the user.

**Architecture:** Prose-only change to three agent/skill files. `deployer.md` gains a permission change and a new §2b that detects a conflict, classifies each conflicted path against a closed allowlist, merges the default branch into the story's branch, commits with a `Conflict-Pass: <n>/2` trailer and hands the head back to review. `reviewer.md` reviews a resolution as the pass it interrupted, without resetting its round budget. `ship-sprint/SKILL.md` learns the new `handoff` outcome: the PR leaves the merge queue and a lane re-runs review (or the author).

**Tech Stack:** Markdown agent instructions, `git`, `gh` (read-only here).

**Spec:** docs/superpowers/specs/2026-12-07-deployer-conflict-resolution-design.md

## Global Constraints

- Allowlist is closed: `MEMORY.md` (keep both lesson lines, either order), `version_file` hunks on a `shared_modules[].version_property` line (higher released version, never a `-SNAPSHOT`), `.github/badges/*.svg` (take the default branch's copy). Everything else is semantic.
- Merge, never rebase; push only `origin <branch>`; never the default branch; never `--force`.
- At most two resolution passes per PR, counted from `^Conflict-Pass: [0-9]+/2` trailers on the branch's commits.
- The merge stays `gh pr merge <pr> --<merge_method> --match-head-commit <approved-sha>`.
- The story stays in `tracker.statuses.review`; the deployer never moves it.
- French-free: instructions and comments in English (the repo rule).
- No agent file names a model; models live in `opencode.jsonc` / `project-profile.md`.

## Review Focus

- A semantic path (source, tests, `CLAUDE.md` prose, a workflow) resolved because it looked small — the allowlist must be a closed list, and every path outside it must abort.
- A third pass: the counter must be read from the PR's commits, not from memory, and the cap must hand off, not resolve.
- A force-push or a push to the default branch added to make the loop easier — must stay forbidden.
- A resolution merged in the same run, on an approval that covered the old head — must report `handoff` and merge nothing.
- `MEMORY.md` losing a lesson (one line dropped instead of both kept) — the allowlist says keep both.

---

### Task 1: Deployer — permissions, §2b, and the handoff report

**Files:**
- Modify: `.claude/agents/deployer.md`

**Interfaces:**
- Consumes: nothing.
- Produces the vocabulary Task 2 and Task 3 rely on: `Conflict-Pass: <n>/2` commit trailer, the mechanical allowlist, `OUTCOME: handoff` with `NEXT: review <pr-number>` (resolved) or `NEXT: implement <id>` (semantic / cap reached).

- [ ] **Step 1: Allow `edit` and guarded `git push`**

Replace the `permissions` block (lines 5–26) with:

```yaml
permissions:
    -   action: edit
        resource: "*"
        effect: allow
    -   action: shell
        resource: "*"
        effect: allow
    -   action: shell
        resource: "gh pr review*"
        effect: deny
    -   action: shell
        resource: "gh pr create*"
        effect: deny
    -   action: shell
        resource: "gh pr close*"
        effect: deny
    -   action: shell
        resource: "git push*--force"
        effect: deny
    -   action: shell
        resource: "git push*--force *"
        effect: deny
    -   action: shell
        resource: "git push* -f"
        effect: deny
    -   action: shell
        resource: "git push* -f *"
        effect: deny
    -   action: subagent
        resource: "*"
        effect: deny
```

- [ ] **Step 2: Fix the two sentences that say it never edits or pushes**

Line 33: replace "You never review, edit, push or open a pull request." with "You never review, approve or open a pull request. The one edit you make is the conflict resolution of §2b, pushed to the story's branch — never the default branch."

Line 49–51: replace "You read `MEMORY.md` and never write it: you have no `edit` permission, and a lesson belongs to the agent that received the correction — a `MEMORY.md` diff in the PR is the reviewer's call, never a reason to hold the merge." with "You read `MEMORY.md`; the only edit you may make to it is the keep-both resolution of §2b. A `MEMORY.md` diff in the PR is the reviewer's call, never a reason to hold the merge."

- [ ] **Step 3: Route a conflict to §2b from §2**

In §2, replace the paragraph "A null merge commit after a short retry is a stop. A merge the branch protection refuses is reported and stops. A conflict with the default branch is one of those refusals: report the conflicting files and the two branches, and never resolve it yourself — you have neither `edit` nor push. When `MEMORY.md` is among the files, add that *Memory* in `CLAUDE.md` carries the resolution (keep both lesson lines, in either order), so the user applies it and reruns `merge <pr-number>`. When the PR is already merged, skip this step and use its merge commit." with:

```markdown
A null merge commit after a short retry is a stop. A merge the branch protection refuses is reported and stops — except
a refusal caused by a conflict with the default branch, which goes to §2b once. When the PR is already merged, skip
this step and use its merge commit.
```

- [ ] **Step 4: Write §2b between §2 and §3**

Insert:

````markdown
## 2b. Conflict resolution

Only when the PR is `CONFLICTING` (`gh pr view <pr> --json mergeable,mergeStateStatus` at the gate, polling an
`UNKNOWN` state about 10 times, 15 seconds apart) or a merge was refused for a conflict. Never in a run that already
resolved one: a second conflict in the same run is a stop.

Count the PR's resolution passes first — the branch is the ledger:

```bash
git fetch origin
git log --format=%B origin/<repository.default_branch>..<branch> | grep -c '^Conflict-Pass: [0-9]\+/2' || true
```

Two passes already on the PR: hand off. Otherwise work in the story's worktree (`git worktree list`; `git worktree add
<path> <branch>` when it is gone) and try a merge:

```bash
git merge --no-commit origin/<repository.default_branch>
```

Merge, never rebase: the author's commits are not rewritten and the push is never forced. Classify every conflicted
path. A path outside the allowlist below — or an allowlisted file with a hunk outside its class — is a semantic
conflict: abort and hand off.

**The allowlist (closed):**

- `MEMORY.md` — keep both sides' appended lesson lines, in either order (`CLAUDE.md`, *Memory*). A hunk that removes
  or reorders an existing entry is semantic.
- `version_file` — only hunks on a `shared_modules[].version_property` line: take the higher released version. A
  `-SNAPSHOT` on either side, or any other hunk, is semantic.
- `.github/badges/*.svg` — take `origin/<repository.default_branch>`'s copy; CI regenerates them on the default branch.
- Nothing else. `AGENTS.md`/`CLAUDE.md` prose, source, tests, templates, migrations, workflows and `pom.xml` outside a
  version property are semantic even when the edit looks small.

**Resolve.** `git add` only the resolved paths, then:

```bash
git commit -m "chore: merge <repository.default_branch> into <branch>" \
  -m "Conflict-Pass: <n>/2" -m "Co-authored-by: OpenCode <noreply@opencode.ai>
AI-Agent: deployer
AI-Model: <provider/model>"
git push origin <branch>
```

Push the story's branch only — never the default branch, never `--force`. Comment the PR (attribution footer) with the
resolved files and the pass number, and end the run: the head moved, so the approval no longer covers it. Report
`OUTCOME: handoff`, `APPROVAL: no`, `STATUS: <tracker.statuses.review>`, `NEXT: review <pr-number>` — never merge in
this run.

**Hand off.** `git merge --abort` if a merge is in progress, leave the worktree clean apart from the local build
override, and report `OUTCOME: handoff`, `APPROVAL: no`, `STATUS: <tracker.statuses.review>`,
`NEXT: implement <id>`, name the semantic paths (or the exhausted cap) in `NOTES`. Nothing is pushed and no pass is
consumed.
````

- [ ] **Step 5: Add `handoff` to the Report, the stop list and Done when**

Report (§Report, after the question sentence): add "A resolution pass, or a handoff to the author, is `OUTCOME: handoff`, `APPROVAL: no`, `STATUS: <tracker.statuses.review>` and `NEXT: review <pr-number>` or `NEXT: implement <id>`."

Stop and ask: change "the merge is refused" to "the merge is refused for a reason other than a conflict", and add "a conflict again after a resolution in the same run".

Done when: after the "— or the deployer stopped and the report says why …" clause, add "— or it resolved a mechanical conflict and handed the new head to review (`NEXT: review <pr-number>`), or handed the author a semantic one or an exhausted cap (`NEXT: implement <id>`)".

- [ ] **Step 6: Verify by reading and grepping**

```bash
grep -n "Conflict-Pass" .claude/agents/deployer.md
grep -c "OUTCOME: handoff" .claude/agents/deployer.md
grep -n "never the default branch" .claude/agents/deployer.md
grep -c "effect: deny" .claude/agents/deployer.md
grep -n "action: edit" -A1 .claude/agents/deployer.md
```

Expected: the trailer; `2` handoff reports (review and implement); the push restriction; `8` denies (3 `gh` + 4 force-push + 1 subagent); and `edit` with `effect: allow`.

- [ ] **Step 7: Commit**

```bash
git add .claude/agents/deployer.md
git commit -m "feat(agents): let the deployer resolve a mechanical merge conflict"
```

### Task 2: Reviewer — a resolution is reviewed, not re-budgeted

**Files:**
- Modify: `.claude/agents/reviewer.md`

**Interfaces:**
- Consumes: the `Conflict-Pass: <n>/2` trailer and the allowlist from Task 1.
- Produces: nothing other tasks use.

- [ ] **Step 1: Pin the round label for a resolution head**

In *The loop*, after the paragraph ending "…resumes the resolve, not a new review." (line 121), add:

```markdown
A head moved by a deployer conflict resolution (a commit whose body carries `Conflict-Pass: <n>/2`) is not a new
round: review it under the label of the pass it follows — the same `Round <n>` or `Final` — and do not reset the
3+`Final` budget.
```

- [ ] **Step 2: Add the resolution check to the review checklist**

In §2's ordered list, after the *Instructions hygiene* bullet, add:

```markdown
- **Conflict resolution** — for a `Conflict-Pass` commit, compare the merge commit against both parents: no side's
  intent is dropped, every resolved path is on `deployer.md`'s allowlist, and a version property kept is the higher
  released one.
```

- [ ] **Step 3: Verify and commit**

```bash
grep -n "Conflict-Pass" .claude/agents/reviewer.md
git add .claude/agents/reviewer.md
git commit -m "docs(agents): review a deployer conflict resolution without a new round"
```

Expected: two matches (the loop rule and the checklist bullet).

### Task 3: ship-sprint — the `handoff` outcome frees the lane and re-queues the PR

**Files:**
- Modify: `.claude/skills/ship-sprint/SKILL.md`

**Interfaces:**
- Consumes: `OUTCOME: handoff` from the deployer (Task 1).
- Produces: nothing other tasks use.

- [ ] **Step 1: Rewrite the overlap sentence of the locks section**

Replace "Two stories may share any other module: their merges are serial, so an overlap surfaces as a merge conflict in the second one, and the deployer stops on it instead of guessing — `MEMORY.md` included, where the *Memory* section of `CLAUDE.md` says to keep both lesson lines." with:

```markdown
Two stories may share any other module: their merges are serial, so an overlap surfaces as a merge conflict in the
second one. The deployer resolves it when every conflicted file is mechanical (at most twice) and sends the PR back to
review, or hands it to that story's author — `MEMORY.md` included, where both lesson lines are kept.
```

- [ ] **Step 2: Free the lane on `handoff`**

Line 140: "A lane is free again when its child reports `staged`, `done`, `gate` or `blocked`" → add "or `handoff`".

- [ ] **Step 3: Add `handoff` to the merge child contract**

In *A merge*, `OUTCOME: done|gate|blocked` → `OUTCOME: done|handoff|gate|blocked`.

- [ ] **Step 4: Add the Reports row**

After the merge `done` row and before the merge `blocked` row:

```markdown
| merge `handoff` — a mechanical conflict resolved, or one handed to the author | record it, drop the PR from the merge queue, dispatch a lane (`ship <id> --to-review`) for that story when its locks are free; `NOTES` says `review <pr>` or `implement <id>` |
```

- [ ] **Step 5: Verify and commit**

```bash
grep -n "handoff" .claude/skills/ship-sprint/SKILL.md
git add .claude/skills/ship-sprint/SKILL.md
git commit -m "docs(ship-sprint): handle a deployer handoff after a conflict"
```

Expected: the lane-free line, the merge contract, the Reports row, and the earlier `handoff` mentions.

### Task 4: Drill the mechanics in a scratch clone

**Files:**
- None in the repository. Work in `$(mktemp -d)`.

**Interfaces:**
- Consumes: the exact commands of Task 1's §2b.
- Produces: evidence the procedure works, recorded in the commit's body or the report.

- [ ] **Step 1: Build the two-branch conflict**

```bash
d=$(mktemp -d) && cd "$d" && git init -q -b main && git config user.email a@b && git config user.name a
printf 'pom\n' > pom.xml && printf '# Memory\n' > MEMORY.md && printf '<svg/>\n' > badge.svg && git add . && git commit -qm init
git switch -qc feat/1-one && printf -- '- 2026-12-01 · [a] one — cost. (#1)\n' >> MEMORY.md && sed -i '' 's/^pom$/pom ndopify-dto.version=1.2.0/' pom.xml && git commit -qam one
git switch -q main && printf -- '- 2026-12-02 · [b] two — cost. (#2)\n' >> MEMORY.md && sed -i '' 's/^pom$/pom ndopify-dto.version=1.3.0/' pom.xml && git commit -qam two
git switch -q feat/1-one && git merge --no-commit main || true
```

Expected: `CONFLICT` on `MEMORY.md` and `pom.xml`.

- [ ] **Step 2: Apply the allowlist by hand and commit with the trailer**

Resolve `MEMORY.md` keeping both lines, `pom.xml` with `1.3.0`, then:

```bash
git add MEMORY.md pom.xml && git commit -qm "chore: merge main into feat/1-one" -m "Conflict-Pass: 1/2" -m "AI-Agent: deployer"
git log --format=%B main..HEAD | grep -c '^Conflict-Pass: [0-9]\+/2'
```

Expected: `1`.

- [ ] **Step 3: Prove the counter and the cap**

```bash
git switch -q -c feat/1-second main && printf 'x\n' > x && git commit -qam x
git merge --no-commit feat/1-one || true; git commit -qm "chore: merge main into feat/1-second" -m "Conflict-Pass: 2/2" -m "AI-Agent: deployer"
git log --format=%B main..HEAD | grep -c '^Conflict-Pass: [0-9]\+/2'
```

Expected: `1` for that branch (its own pass) and `2` counting both branches' passes when the merge brings the first
one in — the procedure reads the PR's branch, and the cap is a third conflict. Delete the scratch clone.

- [ ] **Step 4: Read-through the three files**

Confirm: the allowlist has no "and similar" clause; the only push is `git push origin <branch>`; the merge still
carries `--match-head-commit`; a resolution reports `handoff` and never merges; the reviewer's budget is not reset; the
ship-sprint table, the lane-free list and the merge contract agree.

- [ ] **Step 5: Commit the design and the plan**

```bash
git add docs/superpowers/specs/2026-12-07-deployer-conflict-resolution-design.md docs/superpowers/plans/2026-12-07-deployer-conflict-resolution.md
git commit -m "docs(specs): design and plan the deployer's conflict resolution"
```
