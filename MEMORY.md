# MEMORY.md

Lessons that no other rule file holds, newest last, 100 at most. Read it before acting: it ranks below `CLAUDE.md`,
the module docs and the rule sets. Writing, format, promotion: see *Memory* under *Cross-module rules* in `CLAUDE.md`.

## Lessons

- 2026-11-30 · [analyst] An issue body can restate an already-merged story's acceptance criteria verbatim; diff its Original request against the merged baseline before grooming — nearly planned #427's shipped feature again instead of #440's four-item delta. (#440)
- 2026-12-01 · [reviewer] When a POST starts redirecting to a page whose GET can itself redirect, every redirect branch of that GET must hand on the flash it was given (Spring consumes it there), not only the obvious one — otherwise a success can be reported as a failure. (#463)
- 2026-12-02 · [analyst] A marketing sentence can bundle several unbuilt money promises; audit every money claim on a page, not only the one the story names — kept a false visit-indemnity promise through prototype review and needed a revision round. (#472)
- 2026-12-03 · [analyst] When an epic promises one shared-contract release, groom every later story's DTO needs before that release is planned — #496's `receiptUrl` was missing from #485's Ready release and forced a revision of a Ready plan instead of shipping with it. (#496)
- 2026-12-03 · [analyst] A story can cite a design doc that lives only on an epic branch, not the default branch; restate in the plan what it needs and say where the doc is — the developer on main cannot open it. (#485)
- 2026-12-06 · [analyst] An issue's measured copy audit can predate pages that landed after it; re-measure the current default branch before planning the copy — three wrapping titles (offer received, owner verification, visit no-show) were missing from the table and forced a copy decision mid-prototype. (#547)
- 2026-12-05 · [analyst] Audit every amount on a prototype against TenantFormatter (short on lists, full on the offer/legal pages, non-breaking groups) before asking for approval; DESIGN.md states the rule and the #516 pages still broke it — cost a revision round. (#516)
- 2026-12-04 · [analyst] A standing prototype (`src/main/html/`) can predate the PRD that supersedes it; diff the two before planning and update the standing prototype from the approved PRD pages, never extend the old flow — the old offer form started from an accepted match and offered identity documents, against PRD-001's any-published-listing and no-identity rules. (#514)
- 2026-12-05 · [analyst] A PRD prototype may already render a later story's states as samples and the state table may still say "later"; that is not that story's approval — check the per-story record before skipping the designer, or a rental's copy calling the tenant an *acheteur* survives into the plan. (#517)
- 2026-12-05 · [analyst] A published DTO type cannot be removed in the same release that stops using it — the DTO releases before its consumers build, so removing it breaks main between the two; mark it deprecated and remove it in a later release (#520's close requests/fields stay one release). (#520)
- 2026-12-06 · [reviewer] When a story adds enum values, grep every `else` fallthrough on that enum in the consumers, not only the files its plan lists — `MandateOfferViews`' date line (absent from #516's plan) silently kept "Créée le" for the five new offer statuses and needed a review round to catch. (#516)
- 2026-12-06 · [analyst] A sibling story's plan on the default branch may already name the error codes, fields or release this story needs; read the plans of the stories before and after it in the epic and reuse them — #519's fall-through would otherwise have added the two error codes #520's plan already adds. (#519)
- 2026-12-06 · [reviewer] ktlint passes with unused imports in this repo, so a code removal must grep its own imports — removing the mandate/match close paths left four dead imports that no build gate reports. (#520)
