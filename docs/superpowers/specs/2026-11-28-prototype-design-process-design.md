# Prototype design process in the web rules — design

**Status:** approved 2026-11-28
**Touches:** `.claude/references/engineering/web-principles.md`, `.claude/agents/designer.md`,
`docs/agentic-workflow.md`

## Intent

The `designer` agent already runs three design skills in order (`ux-journey-architect` → `power-design` →
`impeccable`), but the shared rulebook those skills feed has no rule for that process. A reviewer can cite `WEB-1`
or `A11Y-4`; it cannot cite "the journey was never mapped" or "the critique never ran". The rulebook also leaves its
own thresholds unresolved ("the target size in the repository's instructions", "the target in the repository's
instructions (4.5:1 …)"), which is exactly what the skills supply.

The change writes the process into `web-principles.md` as citable rules, resolves the thresholds once, and leaves the
skills' method where it belongs: in the skills.

## Goals

- Add `UX-1` … `UX-5`, **prototype-scoped**, so the designer's sequence is a rule a reviewer can cite.
- Make the skills' numeric floor the same floor as §2–§3, with the stricter value winning — no second copy of the
  numbers.
- Say plainly that a production template is judged on behaviour, access and truth, not re-critiqued: the prototype
  holds the look and `DS-5` carries it across.
- Keep the document readable by a repository that installs different skills: name the three by role, with
  substitution allowed.

## Non-goals

- No new gate on the developer or the reviewer beyond one `CONSIDER` rule and one reviewer-protocol line.
- No vendoring of skill content, no new agent permissions, no change to the `designer`'s skill order.
- No journey-map authoring by the designer: it can write only under `src/main/html/`.

## Constraints found

- **The designer writes only under `*src/main/html/`.** Its journey, state and critique record therefore lives in the
  gate report's design note; the module's journey map is updated by whoever owns it, from that note.
- **The skills are installed, not vendored.** Restating their rules creates a duplicate that goes stale on the next
  skill update; restating only the binding numbers keeps one owner per threshold.
- **No rule ID carries a section number**, and nothing in the repository cites one, so inserting a section before §1
  is safe (only the headings renumber).

## Approaches considered

| # | Approach | Verdict |
| --- | --- | --- |
| A | Absorb `power-design`'s 20 web rules and `impeccable`'s craft floor into `web-principles.md`. | **Rejected.** Duplicates externally versioned documents, breaks the file's portability claim, gives one threshold two owners. |
| B | Extend the gate to the whole chain — designer, developer and reviewer. | **Rejected.** Puts taste into a rulebook whose definition of done is behaviour/access/truth, asks the reviewer to run skills its prompt never loads, and blocks merges on detector noise over Thymeleaf fragments. |
| C | **Chosen.** Process rules for the prototype, thresholds resolved once, production scoped out explicitly, one advisory template check. | Keeps the document's existing philosophy, gives every stage a citable ID, survives skill drift. |

## Decision

C, with two amendments agreed with the user:

1. **Label the scope.** The new section is titled for the prototype, and §5 gains one line: templates are judged on
   `WEB`/`A11Y`/`DS`; the look is approved in the prototype and carried by `DS-5`.
2. **Keep `detect` on templates advisory.** A `CONSIDER` rule records that the developer may run the design skills'
   detector on changed templates; findings are advisory, never blocking.

## What changes, file by file

- `web-principles.md`
  - **Portability paragraph:** the document may name the three design skills; a repository that installs others
    substitutes them by role.
  - **New §1 "Prototype design process"**: scope sentence + `UX-1` … `UX-5` + where the record goes. Sections 1–6
    renumber to 2–7.
  - **§3 (design system):** new `DS-9 (CONSIDER)` — advisory detector run on changed templates.
  - **§5 (when the principles collide):** two rows — skill rule vs document (stricter wins; document owns
    behaviour, access and truth), prototype craft vs production port (`DS-5` carries it, no re-critique).
  - **§6 (definition of done):** one checkbox for the approved prototype's journey/state/critique record.
  - **§7 (reviewer protocol):** one line — the designer's record is evidence for the approval, not a review artefact.
- `designer.md`: stage 3 states the concrete critique (detector + rubric, 390/768/1440, every finding fixed or listed
  with its reason), and the report says the design note carries the journey, state and critique record.
- `docs/agentic-workflow.md`: one line naming `web-principles.md`'s prototype process beside the three skills.

## Verification

Documentation only: no test suite, no build gate. Verified by reading the rendered diff and checking that
(i) every `UX-`/`DS-` ID exists once and is cited consistently, (ii) section headings run 0–7 without a gap,
(iii) no existing rule ID changed, and (iv) no section is referenced by number anywhere in the repository.
