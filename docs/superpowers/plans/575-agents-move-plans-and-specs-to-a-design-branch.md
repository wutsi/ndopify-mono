# Move plans and specs to a design branch — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Move story plans and design specs off `main` onto a long-lived `design` branch, with the agent workflow, the docs and every existing issue/PR link updated, and no plan or spec left on `main`.

**Architecture:** The `design` branch is cut once from the `origin/main` tip and never merged either way; it holds `docs/superpowers/plans/`, `docs/prd/<NNN>-<slug>/plans/` and `docs/superpowers/specs/` at their current paths. The analyst publishes its plan there in its own commit and keeps the prototype and `MEMORY.md` lesson on the default branch; the brainstorming flow commits specs there. Every consumer resolves a plan or spec by path from `origin/design`. A one-shot migration rewrites the existing records' cross-links and the GitHub bodies/comments that point at them; `main` keeps only a pointer README.

**Tech Stack:** git, GitHub CLI (`gh api`, `gh pr`, `gh issue`), Markdown agent instructions; no application code.

**Spec:** the approved design is the story body of [#575](https://github.com/wutsi/ndopify-mono/issues/575). The design draft read at grooming (`docs/superpowers/specs/2026-12-07-design-branch-design.md`) is not a repository file and is not committed: the story body is the design artifact, and this plan restates every decision it needs. The draft implementation plan read at grooming is likewise an input; this file replaces it at the contract path.

## Global Constraints

- Paths are unchanged: `<plans.dir>` (`docs/superpowers/plans`), `<prd.dir>/<NNN>-<slug>/<plans.prd_subdir>`,
  `docs/superpowers/specs`.
- No plan or spec file may exist on `main` after the deletion commit, except the pointer
  `docs/superpowers/README.md`.
- `design` is never merged into `main`; `main` is never merged into `design`.
- Links: absolute `blob/main/...` for repository files; relative between records on the design branch; absolute
  `blob/design/...` in GitHub bodies and comments.
- Grooming and spec writing are frozen from Task 1 until the deletion PR merges. The merge-time re-scan (Task 8) runs
  immediately before the merge.
- The migration script is one-off, lives in a temp directory, and is never committed.
- The rewrite is idempotent: a second dry run must match zero bodies and zero comments.
- `docs/reviews/` and `docs/superpowers/sprints/` are gitignored; they are not in the repository and are not touched.
- The deployer never writes to the default branch; this change does not touch it.
- Text and code are in English; no UI text is touched.

**Rule IDs this plan commits to:** `DRY-1` (the branch name is defined once, in `design.branch`; agent files refer to
it), `DOC-3` (the human docs change in the same PR; the agent instructions describe conventions, not one feature),
`DOC-7` (`CLAUDE.md` stays within its 300-line budget — replace text, do not append), `KISS-1` and `YAGNI-1` (one
branch, one pointer, one profile key; no pruning, no archive, no extra tool), `OPS-20` (the deletion is irreversible:
the branch exists first, the re-scan guards it, and the rollback is a copy from a clone or a backup), and `BIND-1` (a
missing mechanism — `design.branch`, the branch on the remote, the `tracker.statuses.ready` option — stops the run; it
is not invented).

## Review Focus

- **A record deleted from `main` without a copy on `design`.** The branch is cut first (Task 1), but a groom that runs
  during the freeze can add a record after the cut. Task 8's re-scan lists every `docs/**/plans/*.md` and
  `docs/superpowers/specs/*.md` still on `origin/main` and copies each file that is **absent from `origin/design`**
  before the merge; Task 7 verifies a plan, a PRD plan and a spec resolve on `origin/design`.
- **A consumer that still reads the plan from `main` or the checkout.** Task 3 greps every changed agent and skill
  file for the old form; a remaining `git log origin/<repository.default_branch> -- plan` or a working-tree grep is a
  finding.
- **A relative link from a record to a repository file.** The `design` branch's copies of `modules/`, `.claude/` and
  the docs are frozen, so a relative link points at a stale file. Task 1 rewrites the three real relative links and
  verifies the one remaining `](../.claude/...)` is inside a fenced markdown sample, not a rendered link.
- **A partial analyst publication.** The prototype and `MEMORY.md` land on `main` first; if the plan push to `design`
  then fails, the story must not reach Ready. Task 2 orders the commits, guards each with
  `git diff --cached --name-only`, and states that a failed plan push is a gate.
- **A rewrite that misses closed issues/PRs or touches a non-`wutsi` comment.** Task 6 paginates every issue and PR
  (`state=all`), every issue comment, and filters comments by author; its second dry run must match zero.
- **A push to `design` starting a module workflow.** The module workflows trigger on `main` only. Task 1 verifies no
  run is queued for the `design` push.

---

### Task 1: Bootstrap the `design` branch, the pointer and the moved records' links

**Files:**
- Create on `design`: `docs/superpowers/README.md` (the pointer)
- Modify on `design`: the 5 plan files that link another plan with `blob/main/docs/superpowers/plans/`, and the 1 PRD
  plan file that links a PRD plan with `blob/main/docs/prd/<NNN>/plans/`:
  `253-buyer-creates-a-search-mandate-for-a-purchase.md`, `254-owner-creates-a-listing-mandate-to-sell.md`,
  `256-sales-exclude-land-listings-lacking-required-documents.md`,
  `257-sale-search-and-listing-contract-templates.md`,
  `274-sales-capture-and-match-buildings-by-levels-and-units.md`, and
  `docs/prd/001-offer-process/plans/521-server-one-final-pdf-to-both-customers.md`
- Modify on `design`: the 3 plan files with a relative link to a repository file:
  `286-npc-favicon.md`, `2026-11-28-prototype-design-process.md`,
  `429-agents-shell-asks-first-per-agent-allow-lists.md`
- Create: the local branch `chore/design-branch` from `origin/main`

**Interfaces:**
- Produces: the remote branch `design` at the `main` tip plus the pointer and the rewritten links; the local change
  branch for Tasks 2–7. The branch already contains every existing plan and spec, because it is cut from
  `origin/main` — do not copy them one by one.

- [ ] **Step 1: Confirm the branch does not exist, then create it from the current `main` tip**

```bash
git fetch origin
if git ls-remote --exit-code --heads origin design; then
  echo "design already exists — stop and inspect"
  exit 1
fi
git push origin origin/main:refs/heads/design
git fetch origin design
git rev-parse origin/design origin/main   # same commit
```

- [ ] **Step 2: Start the publish branch and write the pointer**

```bash
git switch -c design-publish origin/design
```

Write `docs/superpowers/README.md`:

```markdown
# Superpowers records

Story plans (`plans/`) and design specs (`specs/`) live on the `design` branch at these paths
(<https://github.com/wutsi/ndopify-mono/tree/design/docs/superpowers>), never on `main`.
`docs/prd/<NNN>-<slug>/plans/` moved the same way.

Read one with `git fetch origin design && git show origin/design:<path>`.
PRDs and prototypes stay on `main`.
```

- [ ] **Step 3: Rewrite the moved records' links**

```bash
# plan -> plan links now resolve on the design branch
grep -rl 'blob/main/docs/superpowers/plans/' docs/superpowers/plans docs/prd/001-offer-process/plans \
  | while IFS= read -r f; do sed -i '' 's|blob/main/docs/superpowers/plans/|blob/design/docs/superpowers/plans/|g' "$f"; done
grep -rl 'blob/main/docs/prd/\([^/]*\)/plans/' docs/superpowers/plans docs/prd/001-offer-process/plans \
  | while IFS= read -r f; do sed -i '' -E 's|blob/main/docs/prd/([^/]*)/plans/|blob/design/docs/prd/\1/plans/|g' "$f"; done
# the three real relative links to repository files become absolute links to main
sed -i '' 's|(\.\./\.\./\.\./modules/|(https://github.com/wutsi/ndopify-mono/blob/main/modules/|g' docs/superpowers/plans/286-npc-favicon.md
sed -i '' 's|(\.\./CONTRIBUTING\.md)|(https://github.com/wutsi/ndopify-mono/blob/main/CONTRIBUTING.md)|g' docs/superpowers/plans/2026-11-28-prototype-design-process.md
sed -i '' 's|(\.\./opencode\.jsonc)|(https://github.com/wutsi/ndopify-mono/blob/main/opencode.jsonc)|g' docs/superpowers/plans/429-agents-shell-asks-first-per-agent-allow-lists.md
```

The `](../.claude/references/engineering/web-principles.md)` occurrence in
`2026-11-28-prototype-design-process.md` is inside a fenced markdown sample describing a documentation edit; it is not
a rendered link and stays.

- [ ] **Step 4: Verify the link rewrite**

```bash
git grep -n 'blob/main/docs/.*/plans/' -- docs/superpowers docs/prd | wc -l   # 0
git grep -n '](\.\./' -- docs/superpowers/plans docs/prd
# one match only: the fenced sample in 2026-11-28-prototype-design-process.md
git diff --stat
```

- [ ] **Step 5: Commit and push to `design`**

```bash
git add docs/superpowers/README.md docs/superpowers/plans docs/prd/001-offer-process/plans
git commit -m "docs: add the design-branch pointer; link records relatively" \
  -m "Refs #575"
git push origin HEAD:design
```

- [ ] **Step 6: Verify the branch and start the change branch**

```bash
git cat-file -e origin/design:docs/superpowers/README.md
git cat-file -e origin/design:docs/superpowers/plans/575-agents-move-plans-and-specs-to-a-design-branch.md
git cat-file -e origin/design:docs/superpowers/specs/2026-12-06-ship-sprint-more-lanes-design.md
git cat-file -e origin/design:docs/prd/001-offer-process/plans/521-server-one-final-pdf-to-both-customers.md
gh run list --branch design --limit 5   # no module workflow run
git switch -c chore/design-branch origin/main
```

---

### Task 2: Profile and analyst publication

**Files:**
- Modify: `.claude/project-profile.md` (the `plans:` block)
- Modify: `.claude/agents/analyst.md` (opening, §3, §4, §5, *Lessons*, *Stop and ask*, *Done when*)

**Interfaces:**
- Produces: `design.branch: design`; the analyst publishes two commits — prototype and `MEMORY.md` on the default
  branch first, the plan alone on `design` last — and links the plan as `blob/design/...`.

- [ ] **Step 1: Add `design.branch` to the profile**

Add before `plans:`:

```yaml
design:
  # Long-lived branch holding the process records: story plans (plans.dir and every PRD's plans/) and design specs
  # (docs/superpowers/specs). Never merged into repository.default_branch.
  branch: design
```

Under `plans:`, `publish: push` gets the comment `# push the plan to design.branch — never the default branch`.

- [ ] **Step 2: Rewrite the analyst's opening, links, publication, and done checks**

- Opening: "…and its plan on the `design.branch` branch."
- §3, after the prototype baseline: "Links in the plan are absolute `blob/main/...` URLs for repository files; linked
  records on the design branch (its spec, another plan) are relative. Never a relative link to a repository file: the
  `design` branch's copies are frozen."
- §4 replaces the single-commit block with this sequence:

```bash
git -C <worktree> status --porcelain
git fetch origin
git -C <worktree> rebase origin/<repository.default_branch>

# 1. default-branch commit: prototype files and MEMORY.md only, when present
git -C <worktree> add <prototype-paths>          # UI: yes only
git -C <worktree> add MEMORY.md                  # only when the plan produced a lesson
git -C <worktree> diff --cached --name-only      # only those files
git -C <worktree> commit -m "docs(<scope>): add the <topic> prototype and lesson" -m "Refs #<id>" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: analyst\nAI-Model: <provider/model>'
git -C <worktree> push origin HEAD:<repository.default_branch>

# 2. plan commit: the plan alone, on the design branch
git fetch origin <design.branch>
git -C <worktree> switch -c plan-publish-<id> origin/<design.branch>
git -C <worktree> add <plan-dir>/<id>-<title>.md
git -C <worktree> diff --cached --name-only      # only the plan
git -C <worktree> commit -m "docs(<scope>): add the <topic> plan" -m "Refs #<id>" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: analyst\nAI-Model: <provider/model>'
git -C <worktree> push origin HEAD:<design.branch>
git -C <worktree> switch <groom-branch>
```

When the story is `UI: no` and the plan produced no lesson, skip step 1. When only a prototype is present, use
`docs(<scope>): add the <topic> prototype`; when only a lesson is present, use
`docs(memory): add the <topic> lesson` and commit `MEMORY.md` alone.
- Rules: `plans.publish` must be `push`; `design.branch` missing or absent on the remote is a stop and ask, never a
  silent create; `git diff --cached --name-only` guards each commit; a rejected plan push fetches, rebases on
  `origin/<design.branch>`, retries once, then stops; a failed plan push after the default-branch push is a gate (the
  story never reaches Ready); a revised plan is a new commit on `design.branch` at the same path; the plan is never on
  the story branch or in the PR.
- §4's `plans.publish` sentence says the analyst publishes the plan to `design.branch` and the prototype/`MEMORY.md`
  to the default branch; the old "For `UI: no`, omit the prototype add and commit only the plan" paragraph is
  replaced by the variants above.
- Worktree removal: switch back to `<groom-branch>`, then remove the worktree and both local branches
  (`<groom-branch>` and `plan-publish-<id>`).
- §5 link: `blob/<design.branch>/<plan-dir>/<id>-<title>.md`.
- *Lessons*: the lesson still goes in the default-branch commit.
- *Stop and ask*: add "a push to the design branch" beside the default-branch push.
- *Done when*: "the plan is on `<design.branch>` at `<plan-dir>/<id>-<title>.md` (verify with
  `git fetch origin <design.branch> && git cat-file -e origin/<design.branch>:<plan-dir>/<id>-<title>.md`)" and the
  grooming worktree and both local branches are removed.

- [ ] **Step 3: Verify**

```bash
grep -n 'design.branch' .claude/project-profile.md .claude/agents/analyst.md
grep -n 'plan on the default branch\|plan to the default branch' .claude/agents/analyst.md   # nothing
grep -n 'blob/<repository.default_branch>' .claude/agents/analyst.md                       # nothing
```

- [ ] **Step 4: Commit**

```bash
git add .claude/project-profile.md .claude/agents/analyst.md
git commit -m "chore(agents): publish story plans to the design branch (profile, analyst)" \
  -m "Refs #575"
```

---

### Task 3: Consumers — developer, reviewer, deployer, ship-sprint, prd-to-story

**Files:**
- Modify: `.claude/agents/developer.md` (resolve the story; plan/spec reading; PR body)
- Modify: `.claude/agents/reviewer.md` (resolve; missing record is `blocked`)
- Modify: `.claude/agents/deployer.md` (Gate)
- Modify: `.claude/skills/ship-sprint/SKILL.md` (profile keys; lock analysis)
- Modify: `.claude/skills/prd-to-story/SKILL.md` (plan grep)

**Interfaces:**
- Consumes: `design.branch`.
- Produces: every consumer reads the plan (and its spec) with `git show origin/<design.branch>:<path>` after
  `git fetch origin <design.branch>`; a missing plan or spec is a stop/block.

- [ ] **Step 1: Developer** — in the story-resolution section, after the story: fetch `origin <design.branch>` and
  read the plan (and the spec it links) by path from `origin/<design.branch>`. State that the records are not in the
  worktree and are never edited or committed; the PR body's plan link is the `blob/<design.branch>/...` URL.
- [ ] **Step 2: Reviewer** — in the resolve section, fetch `origin <design.branch>` and read the plan (and its spec)
  by path. In the review section, a plan — or a spec the plan links — absent from the branch is `OUTCOME: blocked`,
  the missing path in `NOTES`.
- [ ] **Step 3: Deployer** — in the Gate, fetch and read the plan by path; a plan absent from the branch is a stop
  before the merge.
- [ ] **Step 4: ship-sprint** — add `design.branch` to the profile keys it reads; read each queued story's plan from
  `origin/<design.branch>`, not the checkout.
- [ ] **Step 5: prd-to-story** — replace the working-tree grep with
  `git grep -l 'PRD-NNN' origin/<design.branch> -- <plans.dir> <prd path>/<plans.prd_subdir>` after
  `git fetch origin <design.branch>`.
- [ ] **Step 6: Verify**

```bash
grep -rn 'origin/design\|design.branch' .claude/agents/developer.md .claude/agents/reviewer.md \
  .claude/agents/deployer.md .claude/skills/ship-sprint/SKILL.md .claude/skills/prd-to-story/SKILL.md
grep -rn 'git log.*origin/<repository.default_branch>.*plan\|blob/<repository.default_branch>' .claude   # nothing
```

- [ ] **Step 7: Commit**

```bash
git add .claude/agents/developer.md .claude/agents/reviewer.md .claude/agents/deployer.md \
  .claude/skills/ship-sprint/SKILL.md .claude/skills/prd-to-story/SKILL.md
git commit -m "chore(agents): read story plans and specs from the design branch" \
  -m "Refs #575"
```

---

### Task 4: Human-facing docs and MEMORY

**Files:**
- Modify: `CLAUDE.md` (the `docs/prd/` and `docs/superpowers/` bullets)
- Modify: `docs/agentic-workflow.md` (Ready row, analyst row, groom row)
- Modify: `docs/prd/README.md` (the `plans/` bullet)
- Modify: `docs/prd/001-offer-process/README.md` (the Plans line)
- Modify: `MEMORY.md` (the sibling-plan lesson)

- [ ] **Step 1: `CLAUDE.md`** — say plans and specs live on the `design` branch at the same paths, are never on
  `main`, and only the pointer `docs/superpowers/README.md` remains; specs written by the brainstorming flow go there
  too. The PRD's `plans/` folder lives on the branch as well. Keep the file within 300 lines (`DOC-7`): replace the
  existing sentences, do not append a second paragraph.
- [ ] **Step 2: `docs/agentic-workflow.md`** — the Ready row, the analyst row and the groom row say "plan on the
  `design` branch".
- [ ] **Step 3: PRD docs** — `docs/prd/README.md` says the `plans/` folder lives on the `design` branch;
  `docs/prd/001-offer-process/README.md` links the PRD's plans folder on the branch.
- [ ] **Step 4: MEMORY** — amend the one lesson whose advice changes: "A sibling story's plan on the default branch…"
  becomes "A sibling story's plan on the design branch…". Leave the other lessons, including the one this story's
  groom added, as written; they describe the past or remain true.
- [ ] **Step 5: Verify**

```bash
grep -rn 'plan on the default branch\|plan.*default branch' CLAUDE.md docs/agentic-workflow.md docs/prd/README.md
grep -rn 'design branch' CLAUDE.md docs/agentic-workflow.md docs/prd/README.md | wc -l
wc -l CLAUDE.md   # <= 300
```

- [ ] **Step 6: Commit**

```bash
git add CLAUDE.md docs/agentic-workflow.md docs/prd/README.md docs/prd/001-offer-process/README.md MEMORY.md
git commit -m "docs: document the design branch" -m "Refs #575"
```

---

### Task 5: Delete the plans and specs from `main`, add the pointer

**Files:**
- Delete: `docs/superpowers/plans/*.md` (219 files at implementation time, including this plan)
- Delete: `docs/prd/001-offer-process/plans/` (19 files)
- Delete: `docs/superpowers/specs/*.md` (40 files)
- Create: `docs/superpowers/README.md` (same text as Task 1)

- [ ] **Step 1: Delete the trees and write the pointer**

```bash
git rm -r docs/superpowers/plans docs/prd/001-offer-process/plans docs/superpowers/specs
mkdir -p docs/superpowers
# write the same README.md text as Task 1
```

- [ ] **Step 2: Verify nothing is left**

```bash
git ls-files docs/superpowers docs/prd/001-offer-process/plans
# only docs/superpowers/README.md
```

- [ ] **Step 3: Commit**

```bash
git add docs/superpowers/README.md
git commit -m "docs(plans): move story plans and specs to the design branch" -m "Refs #575"
```

---

### Task 6: Rewrite the existing issue and PR links

**Files:** none committed; the script is written under the temp directory.

**Interfaces:**
- Consumes: the `design` branch from Task 1 (so rewritten links resolve immediately).
- Produces: 0 remaining `blob/main/docs/.../plans/` or `blob/main/docs/superpowers/specs/` links in issue/PR bodies
  and comments.

- [ ] **Step 1: Write the rewrite script** (temp dir, not committed) using
  `gh api --paginate 'repos/wutsi/ndopify-mono/issues?state=all&per_page=100'` and
  `gh api --paginate 'repos/wutsi/ndopify-mono/issues/comments?per_page=100'`. It replaces
  `blob/main/docs/superpowers/plans/`, `blob/main/docs/prd/*/plans/` and `blob/main/docs/superpowers/specs/` with the
  `blob/design/...` form; PATCHes only bodies that match; skips any comment whose author is not `wutsi`; sleeps 0.8 s
  between writes; supports `--dry-run`.
- [ ] **Step 2: Dry run** — at grooming the inventory was 160 issue/PR bodies (39 issues + 121 PRs) and 163 issue
  comments, of which 2 bodies and 1 comment link a spec. This story's plan comment adds one plan comment, so expect
  160 bodies and 164 comments just before the freeze. A body matching both patterns is counted once. The dry run's
  list is the authority; the counts are a freshness check, not a hardcoded assertion.
- [ ] **Step 3: Execute** — paced under GitHub's content-creation limit.
- [ ] **Step 4: Dry run again** — 0 bodies, 0 comments.
- [ ] **Step 5: Spot-check** three rewritten links (one issue, one PR, one spec) with
  `curl -o /dev/null -s -w '%{http_code}'` — 200.

---

### Task 7: Whole-branch verification and pull request

- [ ] **Step 1: Verification suite**

```bash
git ls-tree -r HEAD -- docs/superpowers docs/prd/001-offer-process/plans | grep -c '\.md'   # 1 (README)
git cat-file -e origin/design:docs/superpowers/plans/575-agents-move-plans-and-specs-to-a-design-branch.md
git cat-file -e origin/design:docs/superpowers/specs/2026-12-06-ship-sprint-more-lanes-design.md
git cat-file -e origin/design:docs/prd/001-offer-process/plans/521-server-one-final-pdf-to-both-customers.md
grep -rn 'blob/main/docs/.*/plans/\|blob/main/docs/superpowers/specs/' CLAUDE.md .claude docs --exclude='2026-12-07-design-branch-design.md'   # nothing
grep -rn 'on the default branch' .claude/agents/analyst.md        # nothing about plans
```

- [ ] **Step 2: Push the change branch and open the PR**

```bash
git push -u origin chore/design-branch
gh pr create --title "chore(agents): move plans and specs to a design branch" --body-file <temp-body>
```

The PR body names: the story (#575), the design (the story body; the approved draft was not committed), the migration
steps already run, the verification output, and the merge-time re-scan note. No module workflow runs (docs and
`.claude` paths only); no check reported counts as green.

- [ ] **Step 3: Commit** — none; this task commits nothing.

---

### Task 8: Merge-time re-scan and merge

- [ ] **Step 1: Re-scan `origin/main`** for `docs/**/plans/*.md` and `docs/superpowers/specs/*.md`; copy only the
  files **absent from `origin/design`** (a straggler) and push them to `design`:

```bash
git fetch origin
comm -23 \
  <(git ls-tree -r --name-only origin/main -- docs | grep -E '^docs/.*/plans/.*\.md$|^docs/superpowers/specs/.*\.md$' | sort) \
  <(git ls-tree -r --name-only origin/design -- docs | sort) \
  > /tmp/design-stragglers.txt
cat /tmp/design-stragglers.txt   # expected: empty
# for each path in the file: git show origin/main:<path> > <path> on a branch at origin/design; commit; push
```

Do not copy a file that already exists on `design`: that would overwrite the Task 1 link rewrites. The freeze makes a
**new** record the only expected straggler; an edit to an existing record during the freeze is a stop and a question.
Apply Task 1's link rewrite to a copied straggler if it contains a `blob/main` plan link.

- [ ] **Step 2: Update the PR** with the straggler list (expected: none).
- [ ] **Step 3: Merge** the PR (the human's or reviewer's call), then verify `origin/main` has no plan or spec file
  and the rewritten links still return 200:

```bash
git fetch origin
git ls-tree -r --name-only origin/main -- docs/superpowers docs/prd/001-offer-process/plans | grep -c '\.md'   # 1
curl -o /dev/null -s -w '%{http_code}' https://github.com/wutsi/ndopify-mono/blob/design/docs/superpowers/plans/575-agents-move-plans-and-specs-to-a-design-branch.md   # 200
```

- [ ] **Step 4: One post-merge grooming round (the one recorded in the design).** On a scratch story, run one grooming
  and brainstorming session: the plan lands on `design`; the prototype files and the `MEMORY.md` lesson (when present)
  land on `main`; a spec written by the brainstorming flow lands on `design`, never on `main`. Record the result in the
  PR or the story.
