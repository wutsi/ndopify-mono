# Agent workflow follow-ups Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the handoff freshness computable, check the `NEXT` contract, review the plan itself, document the failed-QA path, and close the four small findings in the new prose.

**Architecture:** Prose edits to `story`, `developer`, `reviewer`, `deployer` and `docs/agentic-workflow.md`, plus one new checker rule (`NEXT`) and one widened rule (board labels, both ways) with fixtures.

**Tech Stack:** Markdown prompts, Python 3 stdlib, GitHub Actions.

**Spec:** docs/superpowers/specs/2026-12-07-agents-followups-design.md

## Global Constraints

- No force-push instruction; the checker enforces it.
- `.claude/agents/*.md` stays model-free; English prompts.
- The handoff and its consumer must name the same strings (`NEXT: review`, `NEXT: implement`, the deployer footer).
- The checker stays stdlib-only and line-based; it names file and line.

## Review Focus

- A freshness rule that still cannot be evaluated because a timestamp is missing from a projection.
- A `NEXT` mode one consumer handles and another does not (the #571/#572 class).
- A QA path that leaves the issue closed or the card in the wrong column.
- A checker rule that fires on a legitimate free-form `NEXT` (`answer the questions`).

---

### Task 1: The handoff's clock

**Files:**
- Modify: `.claude/skills/story/SKILL.md`
- Modify: `.claude/agents/developer.md`

**Interfaces:**
- Consumes: the deployer's comment and report (`NEXT: review|implement`).
- Produces: the exact comparison both files use.

- [ ] **Step 1: `story` reads the timestamps**

Replace the two reads in *Ship* with:

```bash
gh api repos/<owner>/<repo>/pulls/<pr>/reviews --jq '.[-1] | {body, commit_id, submitted_at}'
gh pr view <pr> --json headRefOid,comments \
  --jq '{head: .headRefOid,
         handoff: ([.comments[] | select(.body | contains("ai-agent: deployer"))] | last | {body, createdAt})}'
```

And the sentence beneath: "A deployer handoff is the newest PR comment carrying the deployer's footer. It wins over a
review only when its `createdAt` is later than the review's `submitted_at` and the head has not moved since; otherwise
the review rows below decide."

- [ ] **Step 2: The developer names the same comparison**

In the precondition, after "is newer than the latest review", add: "(its `createdAt` against the review's
`submittedAt`; the resume reads `gh pr view <pr> --json reviews,comments`)". In *Address a conflict handoff*, the same
parenthesis after "newer than it".

- [ ] **Step 3: Verify and commit**

```bash
grep -n "submitted_at\|createdAt" .claude/skills/story/SKILL.md .claude/agents/developer.md
git add .claude/skills/story/SKILL.md .claude/agents/developer.md
git commit -m "fix(agents): make the handoff freshness a comparison the skill can make"
```

Expected: `submitted_at` and `createdAt` on the reads; `submittedAt` named in the developer.

### Task 2: The reviewer reviews the plan; the docs carry the QA path

**Files:**
- Modify: `.claude/agents/reviewer.md`
- Modify: `docs/agentic-workflow.md`

**Interfaces:**
- Produces: the plan-soundness finding class; the QA return path.

- [ ] **Step 1: Plan soundness bullet**

Before `**Plan alignment**` in §2's checklist, add:

```markdown
- **Plan soundness** — the plan is the spec the code is held to: does it deliver the story's acceptance criteria, and
  does it mandate anything the repository rules forbid or a reasonable user would reject? A plan defect is not the
  author's to fix (neither of you may edit the plan): report it as `OUTCOME: gate`, `GATE: question`, naming the plan
  line, so the user revises it or has it re-groomed — never pass the code, and never bend the code to a bad plan.
```

- [ ] **Step 2: QA failure path**

In *What you still do yourself*, replace the QA bullet with:

```markdown
- run the QA on a story in In Testing and move it to Done once it passes. When it fails, the story is not Done: leave
  its card in In Testing, file the failure as a new story that cites the original and the failing scenario, and let it
  go through groom → implement → review → merge. The deployer removed the original's branch and merged its pull
  request, so a second merge cannot reuse them; when the fix ships, move the original to Done;
```

- [ ] **Step 3: Verify and commit**

```bash
grep -n "Plan soundness" .claude/agents/reviewer.md
grep -n "reopen the issue" docs/agentic-workflow.md
git add .claude/agents/reviewer.md docs/agentic-workflow.md
git commit -m "feat(agents): review the plan itself and document the failed-QA path"
```

### Task 3: The four small findings

**Files:**
- Modify: `.claude/agents/reviewer.md`
- Modify: `.claude/agents/deployer.md`
- Modify: `.github/tools/check_agents.py`
- Modify: `.github/tools/test_check_agents.py`

- [ ] **Step 1: Reviewer handoff and commit shape**

In §4 step 3: after "hand off with the conflicting paths", add "— the fixes you committed in this pass are discarded and
the author re-fixes the findings". Change "Commit the merge as … and the version bump for the released shared modules"
to "Commit the merge as `chore: merge <repository.default_branch> into <branch>`, then the version bump for the released
shared modules as their own commit".

- [ ] **Step 2: Deployer comment failure**

At the end of §2b *Hand off* (and the *Resolve* comment), add: "If the comment cannot be posted, report
`OUTCOME: blocked` with the reason: the comment is the handoff the orchestrator resumes from."

- [ ] **Step 3: Board labels, both ways**

In `check_board_labels`, after the existing loop, add the reverse:

```python
    present = {label for label, _ in _docs_board(root)}
    findings = [...]
    findings.extend(
        f"docs/agentic-workflow.md: tracker.statuses value {value!r} has no row in the board table"
        for value in sorted(values - present)
    )
```

- [ ] **Step 4: Fixtures**

In `test_check_agents.py`, make the clean fixture's docs carry a board row (`| Ready | analyst | enriched |`), add a
fixture where the profile has a status the docs table lacks, and a fixture where the reviewer's text hands off with a
discarded fix. Run:

```bash
python3 -m unittest discover -s .github/tools -p 'test_*.py' -v
```

- [ ] **Step 5: Commit**

```bash
git add .claude/agents/reviewer.md .claude/agents/deployer.md .github/tools
git commit -m "fix(agents): settle the handoff and board-label loose ends"
```

### Task 4: The `NEXT` contract in the checker

**Files:**
- Modify: `.github/tools/check_agents.py`
- Modify: `.github/tools/test_check_agents.py`

**Interfaces:**
- Produces: `check_next_targets(root) -> list[str]`, wired into `main`; the known modes
  `{groom, implement, review, merge, ship}`.

- [ ] **Step 1: Failing fixtures**

- an agent saying ``NEXT: ship <id>`` with no `ship` row in a fixture `story/SKILL.md` → one finding naming `ship`;
- the same with `ship` handled → no finding;
- an agent saying ``NEXT: answer the questions`` → no finding (free-form);
- the clean fixture unchanged.

- [ ] **Step 2: Implement**

```python
NEXT_MODES = {"implement", "review", "merge"}
NEXT_TARGET = re.compile(r"NEXT:\s*(implement|review|merge)\b")

def _next_handled(root, mode):
    for path in (root / ".claude/skills/story/SKILL.md", root / ".claude/skills/ship-sprint/SKILL.md"):
        for line in _read(path):
            if f"NEXT: {mode}" in line and any(m in line for m in ("→", "dispatch", "record it")):
                return True
    return False

def check_next_targets(root):
    return [
        f"{_rel(path, root)}:{number}: NEXT {mode!r} is not handled by story or ship-sprint"
        for path, number, line in _scan(root)
        for mode in [m.group(1) for m in NEXT_TARGET.finditer(line)]
        if not _next_handled(root, mode)
    ]
```

Wire it into `main`. Note in the docstring that `groom` and `ship` are entry modes, never `NEXT` targets, and that
free-form actions are allowed by the report template.

- [ ] **Step 3: Run and commit**

```bash
python3 -m unittest discover -s .github/tools -p 'test_*.py' -v
python3 .github/tools/check_agents.py
git add .github/tools
git commit -m "test(agents): enforce the NEXT contract"
```

### Task 5: Whole-branch check and PR

- [ ] **Step 1: Run everything**

```bash
python3 -m unittest discover -s .github/tools -p 'test_*.py' -v
python3 .github/tools/check_agents.py
git diff --stat origin/main...HEAD
```

- [ ] **Step 2: Read-through**

The freshness projection carries both timestamps; the reviewer's checklist opens with plan soundness; the QA path
reopens and returns; the reviewer/deployer wording is consistent; the two new rules have failing fixtures.

- [ ] **Step 3: Fresh review, push, PR**

Dispatch a reviewer subagent over `git merge-base origin/main HEAD..HEAD`; fix Critical/Important; push
`feat/agents-followups`; open the PR.
