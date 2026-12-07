# Agent workflow hardening Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Carry the deployer handoff through `story` and the developer, remove every force-push instruction from the workflow, fix the six doc contradictions, and add a `check_agents` script with tests and CI on the agent files.

**Architecture:** Prose edits to `.claude/` and the agent docs, plus one standalone Python checker (stdlib only) under `.github/tools/` with `unittest` tests and a new `agents.yml` workflow. The checker parses the prompts as text and asserts the cross-file invariants the audit found unowned; each rule ships with a failing fixture.

**Tech Stack:** Markdown agent instructions, Python 3 stdlib, GitHub Actions.

**Spec:** docs/superpowers/specs/2026-12-07-agents-workflow-hardening-design.md

## Global Constraints

- `.claude/agents/*.md` is shared with Claude Code: no `model:` in frontmatter, no harness-specific field.
- No agent or skill instructs a force-push, `--force-with-lease` included. Permissions keep the denies; they become unreachable.
- The workflow stays project-agnostic: repository values only via `.claude/project-profile.md`.
- `python3` stdlib only; no network, no modules, no secrets.
- English in code, comments, docs and prompts; French only in UI copy examples (none here).

## Review Focus

- A handoff that reaches `reviewer` when the head did not move, or `developer` after the head did — the loop from `#571` must not come back in `story`.
- A conflict on the reviewer's or developer's merge: it must be resolved by the author (developer) or handed off (reviewer), never force-pushed.
- The checker passing on a real drift because its regex is too loose; every rule needs a failing fixture.
- The docs table and `opencode.jsonc` disagreeing on a model after a future change — the check must fail loudly, naming both.
- A profile key renamed in one place and used in another — the check must name the key and the file.

---

### Task 1: Carry the deployer handoff through `story` and the developer

**Files:**
- Modify: `.claude/skills/story/SKILL.md`
- Modify: `.claude/agents/developer.md`

**Interfaces:**
- Consumes: the deployer's `OUTCOME: handoff`, `NEXT: review <pr>` / `NEXT: implement <id>`, and its PR comment naming the conflicting paths (`#571`).
- Produces: a `ship` that reaches the author; the terms `conflict handoff` used by both files.

- [ ] **Step 1: Mode table and merge mode in `story`**

In the *Agents* table, replace the `merge` row's done with the handoff:
`| merge <pr-number> | deployer | STATUS: <tracker.statuses.in_testing>, NEXT: none — or a handoff: NEXT: review <pr> (new head) or NEXT: implement <id> (semantic) |`

In `### merge <pr-number>`, after "A branch the deployer could not delete is a block…", add:

```markdown
A deployer handoff is not a deployment: report `NEXT: review <pr>` (a mechanical conflict resolved — the head moved and
needs a review) or `NEXT: implement <id>` (a semantic conflict, nothing pushed — the author resolves it). The story
stays in `tracker.statuses.review`; no deployment run exists to report.
```

- [ ] **Step 2: Two route rows in `story`'s Ship table**

After the `Final — Changes requested` row, add:

```markdown
| an open pull request whose latest deployer handoff is `NEXT: review <pr>` | `reviewer` (the new head) |
| an open pull request whose latest deployer handoff is `NEXT: implement <id>` | `developer` (the conflict handoff) |
```

And in the `NEXT` follow-up paragraph, name it: "deployer `NEXT: review <pr>` → reviewer; deployer `NEXT: implement <id>`
→ developer (the conflict handoff)."

- [ ] **Step 3: Add the conflict-handoff case to the developer's precondition**

Replace the precondition's tail ("A `Round n — Changes requested (reviewer)` pass is not yours: stop and point at `review <pr>` or `ship` — the reviewer owns it. Otherwise stop.") with:

```markdown
A `Round n — Changes requested (reviewer)` pass is not yours: stop and point at `review <pr>` or `ship` — the reviewer
owns it. Otherwise stop — unless the deployer's latest handoff comment on the PR says `NEXT: implement <id>`: then the
resume first addresses the conflict handoff (*Address a conflict handoff*).
```

- [ ] **Step 4: Add the section**

After *Address the review*, add:

```markdown
## Address a conflict handoff

Reached on the resume when the latest review is `<Round n|Final> — Approved` on the head and the deployer's handoff
comment is newer than it. The deployer resolved what it could and left you the rest; nothing is pushed. The story stays
in `tracker.statuses.review`.

1. Work in the story's worktree: `git fetch origin`, then `git merge origin/<repository.default_branch>`.
2. Resolve every conflict under §2's rules — the plan is the authority for what each side meant; a semantic choice the
   plan does not settle is your judgment, recorded in the merge commit's body. Build and test the resolution; never
   trust a textual merge.
3. Commit `chore: merge <default_branch> into <branch>` (attribution trailers), run the push gate and the shared-module
   release procedure of §4 exactly as for any push, push, and wait for the checks green.
4. Report `NEXT: review <pr-number>`.
```

- [ ] **Step 5: Verify and commit**

```bash
grep -n "conflict handoff" .claude/skills/story/SKILL.md .claude/agents/developer.md
grep -n "deployer handoff" .claude/skills/story/SKILL.md
git add .claude/skills/story/SKILL.md .claude/agents/developer.md
git commit -m "fix(agents): carry the deployer handoff into story and the developer"
```

Expected: the developer knows both handoff directions; `story` routes `NEXT: review` and `NEXT: implement`.

### Task 2: Ban force-push; merge instead of rebase after a fix

**Files:**
- Modify: `.claude/agents/reviewer.md`
- Modify: `.claude/agents/developer.md`
- Modify: `docs/agentic-workflow.md`

**Interfaces:**
- Consumes: nothing new; the deployer's §2b is already merge-not-rebase, so the workflow becomes uniform.
- Produces: no `--force` instruction anywhere in `.claude/agents/` or `.claude/skills/`, which Task 4 checks.

- [ ] **Step 1: Reviewer's branch step**

In `## 4. Resolve` step 3, replace the rebase sentence with:

```markdown
3. **Branch** — revert the local snapshot edit, `git fetch origin`, then merge the default branch:
   `git merge origin/<repository.default_branch>`. The released commits are already upstream, so the merge is theirs and
   they do not appear in the PR's three-dot diff. A merge that conflicts is not yours to resolve: `git merge --abort`,
   edit the review body to `(author)`, and hand off with the conflicting paths. Commit the version bump for the released
   shared modules, push gate → `git push origin <branch>`. Never rebase, never force: the branch's history is the
   story's.
```

Update the closing sentence of *Stop and ask* from "never force-push except `--force-with-lease` after a rebase" to
"never force-push" — the permission still denies it.

- [ ] **Step 2: Developer's branch step**

In §4 *Branch*, replace the rebase and `--force-with-lease` text with:

```markdown
Revert the local `-SNAPSHOT` edit (`git checkout -- <version_file>`), `git fetch origin`, then merge the default branch:
`git merge origin/<repository.default_branch>`. The library commits stay in the history as already-upstream merges and
do not appear in the PR's three-dot diff. A conflict is yours: resolve it against the plan, build and test, and carry
the resolution in the merge commit. Commit `fix dependencies: <module> <version>, …` with the released versions not yet
on the default branch. Push gate → `git push -u origin <branch>`. Never rebase, never force.
```

- [ ] **Step 3: Docs table**

`docs/agentic-workflow.md`, reviewer row: replace "no force-push except `--force-with-lease` after a rebase" with
"never force-pushes — it merges the default branch instead of rebasing".

- [ ] **Step 4: Verify and commit**

```bash
grep -rn "force-with-lease" .claude/agents .claude/skills docs/agentic-workflow.md || echo none
grep -rn "rebase" .claude/agents/reviewer.md .claude/agents/developer.md || echo none
git add .claude/agents/reviewer.md .claude/agents/developer.md docs/agentic-workflow.md
git commit -m "fix(agents): never force-push; merge the default branch after a fix"
```

Expected: `none` for `--force-with-lease` everywhere; no rebase instruction left (a "never rebase" prohibition may remain).

### Task 3: Resolve the six doc contradictions

**Files:**
- Modify: `.claude/skills/prd-to-story/SKILL.md`
- Modify: `MEMORY.md`
- Modify: `CLAUDE.md`
- Modify: `.claude/agent-report.md`
- Modify: `docs/agentic-workflow.md`
- Modify: `.claude/skills/README.md`

**Interfaces:**
- Produces: a `MEMORY.md` header the checker can ignore, a plan-naming rule, `staged` in the vocabulary, a worktree in `prd-to-story`.

- [ ] **Step 1: `prd-to-story` worktree**

After *Inputs*, add a `## Worktree` section: cut a throwaway worktree from GitHub's default branch exactly like the
product-manager (`git worktree add .worktrees/prd-<NNN>-stories -b stories/<NNN> origin/<repository.default_branch>`),
run every command inside it, and remove it after the push in §4; a worktree that will not remove cleanly is a stop.
Replace §4's "commit and push to the default branch" with the push gate from the worktree, and add the removal.

- [ ] **Step 2: `MEMORY.md` header**

Line 3: "Lessons that no other rule file holds, 100 at most, appended by whoever learns them: no order is required and
two lanes that both append keep both, in either order. Read it before acting: it ranks below `CLAUDE.md`, the module
docs and the rule sets. Writing, format, promotion: see *Memory* under *Cross-module rules* in `CLAUDE.md`."

Append the session lesson, in the format:

```markdown
- 2026-12-07 · [implementer] The instructions a session loads can lag the checkout it works in; read `CLAUDE.md`, the profile and the agent files from `origin/main` before auditing or changing them — an audit cited a doc line a merged PR had already fixed, and a branch cut from a stale local `main` carried an unpublished commit into its PR. (#571)
```

- [ ] **Step 3: Plan naming in `CLAUDE.md`**

Line 53: "`docs/superpowers/plans/` — implementation plans. A story files `<id>-<title>.md` (the plan's id contract); a
change with no story — an agent or workflow change — files `<YYYY-MM-DD>-<topic>.md`. Kept after the work as the design
record; `docs/superpowers/specs/` holds the design documents and `docs/reviews/` the code reviews."

- [ ] **Step 4: `staged` in the report template**

`agent-report.md` line 11: `OUTCOME: done|handoff|gate|blocked` stays for agents; after the list, add: "A skill's own
child contract may add an outcome — `staged` is the `story` skill's under `--to-review` — and it is never an agent's
`OUTCOME`."

- [ ] **Step 5: `ship-sprint` is OpenCode-only**

`docs/agentic-workflow.md` *Running it* table, `ship-sprint` row: append "(OpenCode only: it needs the `general`
subagent, `subagent_depth` and background subagents)". Same note in `.claude/skills/README.md`'s skills table row.

- [ ] **Step 6: Verify and commit**

```bash
grep -n "newest last" MEMORY.md || echo ok
grep -n "YYYY-MM-DD" CLAUDE.md
grep -n "staged" .claude/agent-report.md
grep -n "OpenCode only" docs/agentic-workflow.md .claude/skills/README.md
grep -n "Worktree" .claude/skills/prd-to-story/SKILL.md
git add .claude/skills/prd-to-story/SKILL.md MEMORY.md CLAUDE.md .claude/agent-report.md docs/agentic-workflow.md .claude/skills/README.md
git commit -m "docs(agents): settle the plan, memory, outcome and harness conventions"
```

### Task 4: `check_agents` — the cross-file invariants, with tests

**Files:**
- Create: `.github/tools/check_agents.py`
- Create: `.github/tools/test_check_agents.py`
- Create: `.github/workflows/agents.yml`
- Modify: `.claude/project-profile.md` only if the check finds a key mismatch (none expected)

**Interfaces:**
- Consumes: the prose as text; `opencode.jsonc`; the profile's YAML block; `docs/agentic-workflow.md`'s agent table.
- Produces: `main(root: Path) -> list[str]` (one `file:line: message` per finding), `main` returning `[]` on a clean
  tree; exit 1 when not empty.

- [ ] **Step 1: Write the failing tests first**

`test_check_agents.py` builds a minimal tree in a `tempfile.TemporaryDirectory` (agents dir, skills dir, profile,
`opencode.jsonc`, docs table) and asserts one finding per rule:

```python
def test_unknown_outcome(self):
    self.write("agents/x.md", "OUTCOME: shipped\n")
    self.assertEqual(1, len(check_agents.main(self.root)))
```

Cover: unknown outcome; `Round 1 — Changes requested` without a fixer; two spellings of `Conflict-Pass`; an undefined
`tracker.statuses.nope`; a model mismatch between `opencode.jsonc` and the docs table; a `model:` in an agent frontmatter;
a `--force-with-lease` instruction; and a clean fixture returning `[]`.

- [ ] **Step 2: Run the tests, watch them fail**

Run: `python3 -m unittest discover -s .github/tools -p 'test_*.py' -v`
Expected: `ModuleNotFoundError: No module named 'check_agents'` (or all failing).

- [ ] **Step 3: Write `check_agents.py`**

One function per rule, each returning findings; `main(root)` runs them all. Rules and exact matches:

1. **Outcomes** — every `OUTCOME: <token>` and every `OUTCOME: a|b|c` item in `.claude/agents/` and `.claude/skills/`
   is in `{done, handoff, gate, blocked, staged}`; an agent file may not use `staged`.
2. **Round labels** — every `Round <x> — Approved|Changes requested` has `<x>` ∈ `{n, <n>, 1, 2, 3}`; every `Changes
   requested` names `(author)` or `(reviewer)`.
3. **Conflict passes** — the only `Conflict-Pass: <x>` spellings are `<n>/2` and the counter regex
   `[0-9]\+/2`; both appear in `deployer.md` and `reviewer.md`.
4. **Profile keys** — every `tracker.statuses.<k>`, `repository.<k>`, `plans.<k>`, `prd.<k>`, `sprint.<k>`,
   `deployment.<k>`, `prototype.<k>`, `verification.<k>` used under `.claude/` exists in the profile's first YAML block.
5. **Models** — the agent ids and models in `opencode.jsonc`'s `agents` block equal the rows of the docs agent table
   (name and model); every id has a `.claude/agents/<id>.md`.
6. **No model in an agent** — no `model:` line in `.claude/agents/*.md` frontmatter.
7. **No force-push instruction** — in `.claude/agents/*.md` and `.claude/skills/*/SKILL.md`, a line containing
   `--force` must be a `resource:` line whose rule denies/asks, or a bare prohibition ("never force"); otherwise it is a
   finding naming the line.

Each finding is `f"{path}:{line}: {message}"`. `main` prints them and returns them.

- [ ] **Step 4: Run the tests, watch them pass, and the real tree**

Run: `python3 -m unittest discover -s .github/tools -p 'test_*.py' -v` → all green.
Run: `python3 .github/tools/check_agents.py` → exit 0 (the prose from Tasks 1–3 is the clean fixture).

- [ ] **Step 5: The CI job**

`.github/workflows/agents.yml`: `name: agents`; on `pull_request` and `push` to `main`, paths `.claude/**`,
`.github/tools/**`, `.github/workflows/agents.yml`, `docs/agentic-workflow.md`, `opencode.jsonc`, `AGENTS.md`,
`CLAUDE.md`, `MEMORY.md`; one `ubuntu-latest` job: `actions/checkout@v4`, `python3 -m unittest discover …`, then
`python3 .github/tools/check_agents.py`.

- [ ] **Step 6: Commit**

```bash
git add .github/tools .github/workflows/agents.yml
git commit -m "test(agents): check the prompt invariants in CI"
```

### Task 5: Whole-branch verification and PR

- [ ] **Step 1: Run everything**

```bash
python3 -m unittest discover -s .github/tools -p 'test_*.py' -v
python3 .github/tools/check_agents.py
git diff --stat origin/main...HEAD
```

Expected: tests green, checker silent, only `.claude/`, `docs/` agent files, `MEMORY.md`, `CLAUDE.md`, `.github/tools/`
and the workflow in the diff.

- [ ] **Step 2: Read-through**

The `story` merge mode, the Ship route rows, the developer's new case, the reviewer/developer branch steps, and the
docs table agree; no `--force` instruction remains; the fixtures each fail for their rule and only their rule.

- [ ] **Step 3: Fresh review, then PR**

Dispatch a reviewer subagent over `git merge-base origin/main HEAD..HEAD`; fix Critical/Important; push
`feat/agents-workflow-hardening`; open the PR (no story: the workflow changes outside the story path, which is itself
`G6`; say so in the body).
