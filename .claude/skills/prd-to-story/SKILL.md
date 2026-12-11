---
name: prd-to-story
description: Use when a PRD must become board work — the user asks to break a PRD into stories, file an epic with its sub-issues, or slice a feature vertically for the tracker. Not for grooming, planning or implementing the stories it files.
---

# PRD to stories

One PRD becomes one epic and its sub-issues: each sub-issue a vertical slice, all filed in
`tracker.statuses.backlog`. You file; you never groom, plan or implement. Enriching a story — acceptance criteria,
the `UI:` flag, blockers, the plan — is the `analyst`'s job at grooming.

You dispatch no agent.

## Inputs

- Read the repository's agent instructions (`AGENTS.md`, or `CLAUDE.md`), `MEMORY.md` and the project profile. Their
  rules win; the profile supplies every board value.
- The argument is `PRD-NNN` or a path. Resolve it to `<prd.dir>/<NNN>-<slug>/`; missing or ambiguous → ask.
- Read the PRD's `README.md` in full, the PRD index, and `references.product_doc` / `references.design_system` when a
  slice touches a screen. Do not re-ask what they answer.
- Read what already cites it: `gh issue list --search "PRD-NNN in:body" --state all`, and, after
  `git fetch origin <design.branch>`, `git grep -l "PRD-NNN" origin/<design.branch> -- <plans.dir>
  <prd path>/<plans.prd_subdir>` — then the plans and open stories on the same domain, by the PRD's feature word and
  glossary terms. A story or plan that contradicts the PRD is reported to the user, never followed and never forked.
- Preconditions — stop and say which one fails: the profile's `platform` is `github`; the PRD folder is committed on
  the default branch (`git ls-files <prd path>` is not empty — a story that cites an uncommitted PRD sends the
  developer to a file its checkout lacks); the PRD has its index row; §9 has no blocking open question. A PRD still
  marked `draft` is fileable: the split's approval is the gate.

## Worktree

Work in a throwaway worktree cut from GitHub's default branch, like the product-manager, so the primary checkout's
branch, dirtiness and lag are never touched. Run every command inside it, and remove it and its branch after the push in
§4.

```bash
git fetch origin
git worktree add .worktrees/prd-<NNN>-stories -b stories/<NNN> origin/<repository.default_branch>
```

Reuse an existing one only when `git -C <worktree> status --porcelain` prints nothing and it is based on the default
branch; otherwise stop and report. A worktree that will not remove cleanly is a stop, never `--force`.

## 1. Cut the slices

**Seeds are the PRD §6 flows.** A flow already ends in something a persona does or sees, which is what makes it
vertical. Supporting work — a migration, a contract, a job — folds into the first slice that makes it visible.

**One exception:** a migration that several slices need before any of them can show anything is the first slice, and
it is schema/domain only. Every other slice carries its own schema/domain change, its backend/API and the UI (or
delivery) that shows it, and its verification. A slice shipping only one of those is horizontal: fold it.

**The other PRD sections hold you to it:**

- §5's numbered capabilities are the completeness list: every one is delivered, and the slice that completes it cites
  it. A capability whose surface genuinely spans two slices is cited by each slice that completes a part, and the
  epic names the split.
- §6's screens and states are the surface each slice must reach.
- §2's "must be able to" is the outcome test: name the persona and what they can now do.
- §3's non-goals and anti-goals bind every slice; §5's *Out of scope* appears in none.
- §7's roles and tenancy constrain each slice, and are constraints, not story content.

**Size: one slice = one `writing-plans` session.** Split when the slice needs more than one capability a persona can
name in a sentence, a set of screens, or a request paragraph that needs a third "and". Module count is a smell, not a
rule: `dto` and `web-core` are contracts, and one persona outcome that spans four apps is still one slice — but a
slice that would need two plans is two slices, and there is no "slightly too big".

**Vertical test:** at the end of the slice a persona from §2 can see or do something they could not before, and the
product is coherent without the next slice. Reject "the server side of X", "the screen for X", "support for Y" — fold
them. A slice with no screen is allowed when the outcome is not a screen (an e-mailed document, a PDF, a public
page): the outcome is still the persona's. A slice whose persona is reached only through another slice's outcome (the
public page after an acceptance) is vertical when it carries the read or the delivery that feeds its own surface.

**Order:** only real dependencies order the slices — a slice whose work needs another's merged work comes after it.
Nothing else.

Before writing, prove: every §5 capability is delivered and cited by the slice that completes it; every §6 screen in
at least one; the dependency graph is acyclic; no slice fails the size or vertical test; nothing out of scope
appears.

## 2. Write

**Epic title:** `<feature>: <what the customer gets>` — the domain, not a module.

**Epic body** — the PRD and its prototype are linked at the top, absolutely (an issue body renders outside the repo
tree). Build both URLs from `gh repo view --json nameWithOwner,defaultBranchRef` and the resolved paths:

```markdown
**PRD:** [PRD-NNN — <name>](https://github.com/<owner>/<repo>/blob/<default-branch>/<prd.dir>/<NNN>-<slug>/README.md)
**Prototype:** [<prd.dir>/<NNN>-<slug>/prototype/](https://github.com/<owner>/<repo>/tree/<default-branch>/<prd.dir>/<NNN>-<slug>/prototype)

## Problem

<the gap, from §1, in the PRD's terms>

## Decision

<one paragraph: the shape chosen and why; the §9 decisions it settles>

## Stories

- [ ] #<n> **<title>**      <!-- filled once the issues exist -->

## Order

<#a> → <#b>; <#c> and <#d> after <#a>

## Out of scope

<§5 Out of scope, and anything this split deferred>
```

**Story title:** `<scope>: <capability>`, where scope is the profile's `components[].title_prefix` for the components
the slice touches, joined with `tracker.story_title.separator`. The prefix is **derived after** the slice is settled,
from its `Components:` line — never a seed — and the capability never names a layer. A user-facing slice that renders as
a single `server` prefix is a fragment: fold it.

**Story body:**

```markdown
## Original request

<one paragraph: who, what they can now do, end to end, in product words — no implementation>

## Slice

- **Covers:** PRD-NNN §n, §n
- **Not in this slice:** <capabilities this slice leaves out, by name>
- **Depends on:** <the slices it waits for, by name, or none>
- **Components:** <components[].name, …>
- **Order:** n of N

Part of #<epic>
```

**Never in a story body:** acceptance criteria or Given/When/Then; a data model, endpoints, file paths or status
enums; estimates; a test plan; the `UI:` flag; a question to the user. Those are the analyst's at
grooming — a body that pre-empts them is groomed twice, by two authors.

**No forward issue numbers.** Name a sibling by its capability ("the buyer's signature"), never by number; the epic's
checklist carries the numbers.

English; UI copy examples in `product.ui_language`.

## 3. Gate

Show the epic title and one table — *Story | Modules | Ends when | Depends on* — then how many issues will be
created, and that the PRD index and §11 will be updated and pushed. Ask for approval. Nothing is created before it,
and a revised split revises the table.

## 4. File

Read the board once, through the shared snapshot (GHB-1), and the repository over REST; never carry an id from an
earlier run or a document:

```bash
bash .claude/scripts/gh-board.sh snapshot <tracker.project>   # writes the cache, prints its path
bash .claude/scripts/gh-board.sh ids                          # project id, Status field id, option ids
gh repo view --json nameWithOwner,defaultBranchRef            # for the PRD links
```

1. Create the epic with `gh issue create --title … --body-file … --label <tracker.issue_labels.epic>`, add it to the
   board, and set Status to `tracker.statuses.backlog`.
2. Create the slices in dependency order, each `gh issue create --parent <epic>` and `--blocked-by` its existing
   blockers, labelled `<tracker.issue_labels.story>`; add each to the board; Backlog.
3. Edit the epic body once, with the numbers.
4. Update the PRD index's *Story* column and the PRD's §11 *Story* line with the epic, then commit them in the worktree
   (push gate: `git diff --cached --name-only` touches only those two files) and push
   `HEAD:<repository.default_branch>`, with the attribution trailers of `.claude/references/harnesses.md`, naming the
   session's agent (never the skill's name), harness and model. Remove the worktree and its branch afterwards; a
   worktree that will not remove cleanly is a stop.
5. Verify over REST (GHB-2): `gh api repos/<owner>/<repo>/issues/<epic>/sub_issues --jq 'length'` counts the slices,
   `gh api repos/<owner>/<repo>/issues/<slice>/dependencies/blocked_by --jq '[.[].number]'` matches the plan, and every
   item reads Backlog in a refreshed snapshot (`bash .claude/scripts/gh-board.sh snapshot <tracker.project> --refresh`).
6. Report the table with the numbers, and that grooming is next (`story groom <id>`).

## Re-run

The epic is the open issue whose body cites `PRD-NNN`; a slice is matched by its **Slice** block. Update the title,
the brief and the blockers that changed; create the slices that are missing; report — never close, delete or
renumber. A filed slice no longer in the split is reported to the user, who decides.

## Stop and ask

- the argument resolves to no PRD, or several;
- the PRD is not committed on the default branch, or §9 has a blocking open question;
- a §5 capability has no slice, a §6 screen has no slice, or the graph cycles;
- a slice fails the size or vertical test and cannot be split;
- an existing story or plan contradicts the PRD;
- the board, the project or a status option cannot be resolved;
- the user has not approved the table.

## Red flags

| Thought | Reality |
|---|---|
| "The stories must be ready for the developer" | Ready is the analyst's, after grooming. Filing is a brief. |
| "Acceptance criteria keep the split honest" | The §5 completeness list does. Two authors of the criteria write two stories. |
| "The PDF is server-only, so it is its own story" | No screen is fine; no persona outcome is not. |
| "The prefix is `server`, so this is a server story" | The prefix is derived from the slice's modules; a slice is shaped by its persona outcome. |
| "I'll number the siblings now" | Forward numbers rewrite every body; name capabilities. |
| "These board ids worked last run" | Ids change; read them. |
| "The PRD is untracked but I'll file anyway" | The plan cites a file main does not have; the developer cannot open it. |
| "The old plans say otherwise" | The PRD wins; report the contradiction. |
| "One more story won't hurt" | Every slice fits one plan; small is the point. |

## Done when

One epic and its slices are filed — every §5 capability covered exactly once, every slice vertical and sized for one
plan — each in Backlog, parented and blocked in order, the epic's checklist naming them, the epic linking the PRD and
its prototype, the PRD index and §11 naming the epic, and the user holding the table.
