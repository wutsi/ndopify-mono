# <Feature name>

**PRD:** PRD-NNN · **Status:** draft · ready for design
**UI:** yes|no
**Created:** YYYY-MM-DD
**Sources:** <product document> · <issue> · <files / prior art>

<!-- Every slot is filled or marked N/A. §2, §6, §7 and §11 are designer-critical:
     empty means not ready for design. Aim for 1,000–1,500 words. -->

## 1. Problem & why now

<!-- The problem, who feels it, today's workaround, the consequence of not solving it. -->

## 2. Users & jobs

<!-- Name the personas the product document defines for this feature and link to it; do not restate it. -->

| Persona | Job to be done | Must be able to |
|---|---|---|
| | | |

## 3. Outcomes

**Goals**

**Success metrics** — names to instrument, no invented targets

**Non-goals**

**Anti-goals** — what would make this a failure even if it works

## 4. Solution overview

<!-- One paragraph: the product shape chosen. Then the alternatives rejected in the
     approaches round and why (from brainstorming). -->

## 5. Scope & constraints

**In scope** — numbered capabilities

**Out of scope**

**Constraints** — modules, roles, tenancy, privacy, platform, deadlines

## 6. Experience

### Flows

<!-- trigger → steps → success/failure, one line per step -->

### Screens

| Screen | Entry point | Purpose | Data shown | Actions | Roles | States |
|---|---|---|---|---|---|---|
| | | | | | | |

<!-- States: default, empty, error, loading, denied, mobile. One row per screen. -->

### Content & language

<!-- UI language, tone, key labels and empty-state copy. Terms from the glossary in §10. -->

## 7. Roles, data & permissions

<!-- Who sees and does what; fields per screen; what mock data may show;
     tenancy and PII rules. -->

## 8. Risks & assumptions

| Risk | Impact | Mitigation |
|---|---|---|
| | | |

<!-- An assumption either points to its decision in §9 or is marked blocking there. -->

## 9. Decisions & open questions

### Decisions

| # | Decision | Why | Alternatives rejected |
|---|---|---|---|
| | | | |

### Open questions

| # | Question | Owner | Blocks design? |
|---|---|---|---|
| | | | |

## 10. Glossary

| Term | Meaning |
|---|---|
| | |

<!-- Reuse the domain-modeling glossary; link it where it lives. -->

## 11. Handoff to design

- **Story:** <issue, when filed> · PRD-NNN
- **Module(s):**
- **Prototype directory:** `prototype/` in this PRD's folder
- **Plans:** `plans/` in this PRD's folder
- **Screens & states:** see §6 (do not repeat)
- **Sample data:**
- **Design constraints:** the design system named by the profile (`references.design_system`) governs components and tokens; UX-1/UX-2 states are in §6.
