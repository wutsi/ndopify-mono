---
name: prd
description: Use when a feature needs a product requirements document before UI design or planning — the user asks for a PRD, a product brief, or a product-level description of a feature for the designer.
---

# PRD

A PRD is the product truth a designer and a planner build from. It is written **after** the questions are answered — never instead of them.

## Inputs

- Read `.agents/project-profile.yaml`. When it names a `references.product_doc` and that file exists, read it before the first question. Treat what it answers as settled; link to it rather than copy it. If the feature would contradict it, stop and put the contradiction to the user. Never create or edit the product document.
- Read the issue when one exists, and every file it references. Do not ask what they answer.
- Read `<prd.dir>/README.md`, the PRD index. If a PRD already exists for this feature, update its folder; do not fork it.

## 1. Intent — `brainstorming`

Invoke the `brainstorming` skill for the what and the why: open questions in the user's own words first, then the approaches with their trade-offs. Its design doc is not written and `writing-plans` is not invoked — the PRD is the design artifact. Keep its material for §1–§4 of the template.

## 2. Decisions — `grill-with-docs`

Invoke the `grill-with-docs` skill (`grilling` + `domain-modeling`). The template is the frontier: every empty slot is an open decision. Ask the whole frontier in numbered rounds, each with your recommended answer. Settle §2, §5–§8 and §10 slot by slot; record every settled decision in §9 with the user's reason, and domain terms in §10.

Never fill a slot with a guess. A decision that changes what gets built and the user cannot answer stays open: mark it blocking in §9 and do not hand the PRD to design.

Neither phase re-asks what the product document or the other phase settled.

## 3. Write

Create `<prd.dir>/<NNN>-<slug>/` and write its `README.md` from `prd-template.md` in this directory:

- `NNN` is the next free three-digit number in `<prd.dir>/README.md`; never reuse one. The folder is `NNN-<slug>`.
- The folder is the PRD's home: `README.md` (the PRD), `prototype/` (the HTML the designer builds), `images/` (screenshots and diagrams the PRD embeds), `plans/` (the plans of the epic's stories). Add the artifact folders as their content arrives.
- Add or update the PRD's row in `<prd.dir>/README.md`: number, slug, status, story link, prototype path. Status is `draft` until the owner approves, then `ready`; the product-manager fills the prototype column after approving the prototype. When the index does not exist, create it with those columns.
- Set the header's `UI: yes|no` during the interview; a `yes` makes §6 and §11 required.
- Cite the PRD as `PRD-NNN` in the story body; the id survives a folder rename.

- English; UI copy examples in the profile's `product.ui_language`.
- One screen per row; one line per fact. Aim for 1,000–1,500 words. If the feature does not fit, it is several PRDs: split.
- Product level only: no requirement IDs, data schema, endpoints, status enums, estimates or test plans. The plan owns implementation.
- Name the metrics to instrument; never invent a target, baseline or figure. The anti-fabrication rules in the product document apply.

## 4. Gate

Show the path and a five-line summary, then ask for approval. Approved: set the index row to `ready` and cite
`PRD-NNN` in the story. Publishing is the caller's — the product-manager commits after the prototype. Stop: never
write the plan, a prototype, or code. Not approved: back to §2.

## Red flags

| Thought | Reality |
|---|---|
| "I'll make reasonable assumptions" | That is a decision the user never made. Ask, or mark it blocking. |
| "A PRD is stronger with FR IDs and a data model" | That is the plan. The PRD states what users get and why. |
| "More detail helps the designer" | The designer needs screens, states, roles and data — not forty requirements. |
| "I'll add a prototype brief at the end too" | §6 is the brief; §11 only adds the module, directory and sample data. |
| "I know the target metric" | Name it; never invent a number. |
| "The product document is stale, I'll fix it" | Put the contradiction to the user. The product document has its own owner. |
| "The prototype belongs in the module tree" | The PRD is the home: the designer builds in its `prototype/`; the implementation ports it to the module. |
