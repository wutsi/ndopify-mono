# Prototype Design Process Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the designer's three-skill sequence a citable, prototype-scoped part of
`.claude/references/engineering/web-principles.md`, and scope the production side out explicitly.

**Architecture:** Three layers stay separate. `web-principles.md` owns the process (`UX-*`) and the binding
thresholds; the installed skills own the method and supply the numeric floor; the repository's own documents
(`DESIGN.md`, `ux/journeys/`) own the values. Nothing from the skills is copied in — only the binding floor is
restated, and only once.

**Tech Stack:** Markdown only. No code, no build, no tests.

**Spec:** `docs/superpowers/specs/2026-11-28-prototype-design-process-design.md`

## Global Constraints

- The rulebook is **project-agnostic**: it names no repository, module or framework. Naming the three design skills
  is allowed, but each is named by role and substitution must be stated.
- **No existing rule ID changes**: `WEB-1..7`, `A11Y-1..9`, `DS-1..8`, `BIND-1` keep their numbers and text unless a
  task says otherwise.
- **No section number is cited** anywhere in the repository; renaming headings is safe, adding a `## N.` reference is
  not.
- **The designer writes only under `src/main/html/`** — the plan must not require it to write a journey map or a
  critique artifact.
- A rule keeps the document's shape: one bolded ID + level, one sentence of rule, no restated code.

## Review Focus

- **A reader who has none of the three skills installed.** They must still be able to apply `UX-1..5` by role
  ("the repository's journey map", "the design skills' detector") — the rules cannot become `impeccable`-specific.
- **A reviewer who reads only §5/§6.** The DoD line and the new §5 rows must not imply a template re-critique.
- **A skill upgrade that changes a threshold.** Only `DS-9` and the §5 "stricter wins" row may resolve that conflict;
  no other rule should need editing.
- **The designer's permission boundary.** Every `UX-*` output must land in the prototype tree or the gate report.
- **An old citation.** Any existing `WEB-`/`A11Y-`/`DS-` citation in a plan or PR must still resolve to the same rule.

---

### Task 1: Add the prototype design process section

**Files:**
- Modify: `.claude/references/engineering/web-principles.md`

**Interfaces:**
- Produces: section headings `## 1. Prototype design process` … `## 7. Reviewer protocol`, and rule IDs
  `UX-1` … `UX-5`, cited by Task 2 and Task 3.
- Produces: the canonical one-line scope sentence reused by Task 2's agent wording.

- [x] **Step 1: Update the portability paragraph**

In `## 0. How to read this`, after the sentence ending `bind to what the repository's agent instructions
designate.`, add:

```markdown
The three design skills named below — `ux-journey-architect`, `power-design`, `impeccable` — are the ones the story
workflow installs. A repository that installs others substitutes them by role.
```

- [x] **Step 2: Update the audience paragraph**

The first paragraph names the designer "before it builds a prototype". Add the rule set it is held to by appending to
that sentence: `— the prototype process in §1 §1 governs how the prototype comes to exist; §2–§4 govern what it must
do.` (keep the existing `WEB-1` example sentence unchanged).

- [x] **Step 3: Insert the new section and renumber**

Insert this section immediately after `## 0. How to read this`'s content and before the current
`## 1. Baseline: works before it is enhanced`; renumber the following headings 1→2, 2→3, 3→4, 4→5, 5→6, 6→7. Body
text is unchanged. New section:

```markdown
## 1. Prototype design process

> The prototype decides the look; these rules make sure the look was decided, not stumbled into.

This section binds the agent that builds a prototype, before any markup exists. It governs how the page comes to
exist; §2–§4 govern what it must do once built, in the prototype and in the template alike.

- **UX-1 (MUST).** Journey first. Read the journey map the repository keeps for the module, and name in the
  prototype's design note the flow, the audience it serves, and the emotional risk points this story touches. A flow
  the map does not cover is a question for the human, not an invention: say so in the note and ask.
- **UX-2 (MUST).** States come from the map's pain points, not from the happy path. Enumerate the states the story
  implies — default, empty, loading, error, denied, success, and the interrupted-and-returning state — and name each
  in the design note. A state that exists in the map and not in the prototype is a finding.
- **UX-3 (MUST).** The prototype is built from the repository's design tokens and brand document, in the product
  language, with the design skills' numeric floor. Where a skill's threshold and §2–§3 disagree, the stricter value
  wins; where the repository's instructions are silent, `BIND-1` applies.
- **UX-4 (MUST).** Critique before the gate. Run the design skills' critique — the detector and the critique rubric —
  at 390, 768 and 1440 px, and fix every finding or list it in the design note with the reason it stands. A
  prototype is not reported ready with an open finding.
- **UX-5 (SHOULD).** Walk the flow as the map's personas — the confused first-timer, the keyboard and screen-reader
  user, the distracted mobile user — and record any requirement they add. Where the map already carries a baseline
  for them, say where the prototype disagrees with it.

The record lives where the builder can write: in the prototype tree or in the gate's design note. The module's journey
map is updated by whoever owns it, from that note — a prototype agent does not edit it.
```

- [x] **Step 4: Verify the headings and IDs**

Run: `grep -n "^## " .claude/references/engineering/web-principles.md && grep -c "^\*\*UX-" .claude/references/engineering/web-principles.md`
Expected: headings `0.` … `7.` in order with no gap and no duplicate; `5` for the `UX-` count.

- [x] **Step 5: Commit**

```bash
git add .claude/references/engineering/web-principles.md
git commit -m "docs: add the prototype design process to the web rules"
```

---

### Task 2: Scope the production side and record the advisory check

**Files:**
- Modify: `.claude/references/engineering/web-principles.md`

**Interfaces:**
- Consumes: `UX-4`, `UX-5`, `DS-5`, and the renumbered sections from Task 1.

- [x] **Step 1: Add `DS-9` to §4 (design system and content)**

After `DS-8`, add:

```markdown
- **DS-9 (CONSIDER).** The design skills' detector may be run on a changed template; its findings there are advisory.
  The template is judged on behaviour, access and truth (§2–§4), and its look is the approved prototype's (`DS-5`).
```

- [x] **Step 2: Add two rows to §5 (when the principles collide)**

Append to the table:

```markdown
| A design skill's rule vs this document | **The stricter value wins.** The skills own method and thresholds; this document owns behaviour, access and truth. |
| Prototype craft vs the production port | **The prototype holds the look; `DS-5` carries it across.** A template is not re-critiqued. |
```

- [x] **Step 3: Add the checkbox to §6 (definition of done)**

Add as the first checkbox:

```markdown
- [x] The prototype behind this change was approved with its journey, states and critique record (UX-1–UX-4)
```

- [x] **Step 4: Add the reviewer-protocol line to §7**

Append to the bullet list in `## 7. Reviewer protocol`:

```markdown
- **The designer's record is evidence, not an artefact.** Read the journey, state and critique note as support for
  the approved prototype; do not re-run the critique on the template (`DS-9`).
```

- [x] **Step 5: Verify no ID or section reference broke**

Run: `grep -n "DS-[0-9]\|UX-[0-9]\|WEB-[0-9]\|A11Y-[0-9]" .claude/references/engineering/web-principles.md | awk -F: '{print $3}' | sort | uniq -c | sort -rn | head`
Expected: every ID appears at least once, `DS-9` and `UX-1..5` present, no `section <n>` reference in body text.
Then: `git diff --stat .claude/references/engineering/web-principles.md` — a single file changed.

- [x] **Step 6: Commit**

```bash
git add .claude/references/engineering/web-principles.md
git commit -m "docs: scope the web rules' craft gate to the prototype"
```

---

### Task 3: Align the designer agent and the workflow page

**Files:**
- Modify: `.claude/agents/designer.md:41-65`
- Modify: `docs/agentic-workflow.md:45-47`

**Interfaces:**
- Consumes: `UX-1` … `UX-5` from Task 1.

- [x] **Step 1: Rewrite stage 3 of the skill list**

Replace item 3 with:

```markdown
3. `impeccable` — critique the result: its detector and critique rubric at 390, 768 and 1440 px; fix every finding,
   or list it in the design note with the reason it stands (UX-4).
```

- [x] **Step 2: Name the stage outputs**

In the bullet list under "Build or update only what the story needs", replace the first bullet with:

```markdown
- record in the design note the journey, the audience and its emotional risk points, and the states the story implies
  (UX-1, UX-2), then cover them: default, empty, error, loading, denied, and a narrow/mobile viewport;
```

- [x] **Step 3: Point the report at the record**

In the report bullet list, extend the design-note bullet with: `, including the journey and state record of UX-1/UX-2
and the critique findings of UX-4`.

- [x] **Step 4: Add the rulebook line to the workflow page**

After the sentence ending `[CONTRIBUTING.md](https://github.com/wutsi/ndopify-mono/blob/main/CONTRIBUTING.md) lists them.`, add:

```markdown
Their output is governed by the prototype process (`UX-1`–`UX-5`) in
[`.claude/references/engineering/web-principles.md`](../.claude/references/engineering/web-principles.md): journey,
states and critique are part of the gate, not a suggestion.
```

- [x] **Step 5: Verify the agent file still parses and cites live IDs**

Run: `grep -n "UX-" .claude/agents/designer.md docs/agentic-workflow.md`
Expected: `UX-1`, `UX-2`, `UX-4` cited in the designer; `UX-1`–`UX-5` cited in the workflow page; no citation of a
rule removed in Task 2.

- [x] **Step 6: Commit**

```bash
git add .claude/agents/designer.md docs/agentic-workflow.md
git commit -m "docs: point the designer at the prototype process rules"
```

---

### Task 4: Whole-document review

**Files:** none.

- [x] **Step 1: Read the rulebook top to bottom**

Read `.claude/references/engineering/web-principles.md` in full. Check: §1 reads as a process, not a restatement of
§2–§4; no sentence requires a skill the reader may not have; `UX-3` and `DS-9` do not contradict each other; the
`BIND-1` reference still resolves.

- [x] **Step 2: Confirm the spec's four verification points**

Run:
`grep -n "^## " .claude/references/engineering/web-principles.md; grep -rn "section [0-9]" .claude/references/engineering/ docs/agentic-workflow.md`
Expected: headings 0–7 in order; no `section <n>` reference outside the spec/plan.
Then `git status --short` — three modified files (the rulebook, the designer, the workflow page) and two new ones
(this plan and its spec).

- [x] **Step 3: Report**

Report the changed paths, the IDs added, and anything the user must decide (section titles, `UX-5` level).
