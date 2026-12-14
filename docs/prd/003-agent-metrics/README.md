# Agent performance metrics

**PRD:** PRD-003 · **Status:** ready
**UI:** yes
**Created:** 2026-12-14
**Sources:** `PRODUCT.md` · interview conversation of 2026-12-14 (no issue filed) · existing activity stats, assignment, mandate and visit lifecycle

## 1. Problem & why now

An agent cannot see how well they are performing: how many mandate offers they accept, how many mandates they close,
or how many visits they complete — let alone split by transaction type (Location and Vente). Those facts exist in
assignment offers, mandates and visits, but no agent-level read model or surface exposes them. Agents cannot learn
where they lose mandates or visits, and peers cannot see each other's track record in the network.

The mandate dispatcher already scores an agent's responsiveness, but tenant-wide and across both transaction types;
it cannot favour the agents who perform best on rentals versus sales. This PRD gives agents their own performance and
shows a compact performance summary on their agent profile to peers. Using these metrics in dispatch scoring is a
later PRD.

## 2. Users & jobs

The personas are `PRODUCT.md`'s (*Users*) — agents, of two kinds (démarcheurs and real estate agents attached to an
agency); this feature adds none.

| Persona | Job to be done | Must be able to |
|---|---|---|
| Agent (own view) | Understand their own performance per transaction type and improve it | Read their rates and counts for Location and Vente, over all time or the last 12 months |
| Agent (peer view) | Compare a peer's track record when choosing whom to work with | Read a compact performance summary on another agent's profile, in the tenant |

## 3. Outcomes

**Goals** — every agent sees their own performance per transaction type, with the counts behind each rate; any agent
sees a compact performance summary on any agent's profile, without a ranking; every metric has one clear definition.

**Success metrics** — names to instrument, no targets: *Ma performance* page views; agent-profile performance-section
views; agents with at least one view of their own performance; repeat views; profile opens following a performance
section view; performance-read failures.

**Non-goals** — changing mandate dispatch scoring (later PRD); a leaderboard, rank, position or composite score; a
staff/operator/admin view or CLI read; cross-tenant comparison; an arbitrary date-range picker; historical snapshots
or time series; per-mandate, per-visit or customer detail; export.

**Anti-goals** — an invented composite or ranking; customer data on either surface; rates that contradict their
counts or between the two pages; performance shown across tenants; a performance read that breaks the agent profile.

## 4. Solution overview

One agent-performance view computed live from existing assignment, mandate and visit data, per agent and per
transaction type (Location for rentals, Vente for sales), over two periods: the trailing 12 months first, then all time. It is
surfaced in Partner Central in two places: the signed-in agent's own *Ma performance* page (full breakdown, counts
behind each rate) and a compact *Performance* section on the existing agent profile page, visible to any signed-in
agent of the tenant (three CVRs plus mandates clôturés and visites réalisées; raw figures only, no rank).

Alternatives rejected: a leaderboard with names and photos (the owner chose a profile summary instead); a composite
score or per-metric rankings (no weights are decided, and raw figures stay honest); a separate tracking store (the
data already exists and existing activity stats are computed on read); changing dispatch scoring now (deferred until
the metrics exist and are observed); a staff/admin view (no admin console exists, and staff views are out of scope).

## 5. Scope & constraints

**In scope**

1. **Assignment CVR (*Taux d'acceptation*)** = accepted assignment offers ÷ answered offers (accepted + declined +
   expired). Offers still pending are excluded: they have not been answered yet.
2. **Mandate outcomes** — the mutually exclusive buckets of mandates the agent took on (offers whose assignment the
   agent accepted, whatever happens after): *En cours* (took on and neither cancelled nor closed), *Annulés*
   (cancelled before closing) and *Clôturés* (closed after an accepted offer). The three always sum to the mandates the
   agent took on.
3. **Mandate CVR (*Taux de conversion*)** = *Clôturés* ÷ all mandates the agent took on; a cancelled mandate counts
   as a failure. **Cancellation rate (*Taux d'annulation*)** = *Annulés* ÷ the same denominator — the three buckets'
   shares sum to 100 %.
4. **Visits** — *Visites réalisées* = completed visits assigned to the agent. **Visit CVR (*Taux de visite réalisée*)**
   = completed visits ÷ every visit assigned to the agent, whether the customer requested it or the agent booked it;
   cancelled, expired and no-show visits count as not completed.
5. **Transaction types** — Location (rental) and Vente (sale) are always shown side by side; a type with no activity
   in the period is marked *Aucune activité*.
6. **Periods** — the trailing 12 months first and selected by default, then all time. The 12-month window selects activity by its start event —
   offers answered, mandates took on, visits created in the last 12 months — with each item's current state as of
   today, so every numerator stays inside its denominator.
7. ***Ma performance*** — the signed-in agent's own page, reached from the account menu: per type and period, every
   rate with its counts behind it, the three mandate buckets and visits completed.
8. **Performance section on the agent profile** — the existing `/agent?id=<id>` page gains a compact section per type
   and period: the three CVRs, mandates clôturés and visites réalisées. Visible to any signed-in agent of the tenant.
9. Metrics are computed live from current data on each page view; no snapshot, no new personal data.

**Out of scope** — dispatch scoring; ranking/leaderboard; composite score; staff/operator/admin UI or CLI; arbitrary
date ranges; historical snapshots or trends; per-mandate/customer breakdowns; notifications; export.

**Constraints** — modules: `ndopify-server` (metrics read model and access), `ndopify-dto` (contracts if shared),
`ndopify-partner-central` (both surfaces). Tenant-scoped: no tenant sees another's agents or data. *Ma performance* is
for the signed-in agent only; the profile section is for any signed-in agent of the same tenant. Aggregate metrics
only — no customer identity, contact, document or mandate list. Server-rendered, works without JavaScript; French UI;
numbers and percentages go through the tenant formatter; the profile stays usable when the performance read fails.

## 6. Experience

### Flows

- **See my performance:** signed-in agent opens the account menu → *Ma performance* → sees the last 12 months by
  default, with all time as the second period link (encoded in the URL) → reads Location and Vente side by side:
  each rate with its numerator and
  denominator, the *En cours / Annulés / Clôturés* counts and *Visites réalisées*.
- **See a peer's performance:** an agent opens another agent's profile from an agent card or a listing → the
  *Performance* section shows that agent's three CVRs, mandates clôturés and visites réalisées per type and period;
  no rank, no comparison widget.
- **Empty/partial:** a type with no activity shows *Aucune activité*; a period with no activity shows *Pas encore
  d'activité sur cette période* (on *Ma performance*, with a short line that numbers appear after accepting and
  completing mandates); a direct or saved link to a period keeps working.
- **Read fails:** on the profile, only the *Performance* section shows *Performance indisponible pour le moment* and
  the rest of the page renders; on *Ma performance* the page says the performance is unavailable and invites a
  retry.

### Screens

| Screen | Entry point | Purpose | Data shown | Actions | Roles | States |
|---|---|---|---|---|---|---|
| *Ma performance* | Account menu item on signed-in pages | Understand one's own performance | Per Location/Vente and period: assignment CVR, conversion rate, cancellation rate, visit CVR with their counts; *En cours / Annulés / Clôturés*; *Visites réalisées*; period selector | Switch period | Signed-in agent (own only) | default (12 months), all time selected, no activity, inactive type, unavailable, mobile |
| Agent profile — *Performance* section | Own profile from account menu; peer profile from agent cards/listings (`/agent?id=<id>`) | Show a compact performance summary to peers | Per Location/Vente and period: assignment CVR, conversion rate, visit CVR, *Mandats clôturés*, *Visites réalisées*; period selector | Switch period | Any signed-in agent in the tenant | activity, no activity in period, inactive type, unavailable (rest of page intact), mobile |

### Content & language

French, direct and field-appropriate. Labels: *Ma performance*; peer-section heading *Performance*; *Location*,
*Vente*; *Taux d'acceptation*, *Taux de conversion*, *Taux d'annulation*, *Taux de visite réalisée*; *Mandats pris en
charge*, *En cours*, *Annulés*, *Clôturés*, *Mandats clôturés*, *Visites réalisées*; period links *12 derniers mois*
first, then *Tout le temps*. Empty states: *Aucune activité* for an inactive type; *Pas encore d'activité sur cette période*;
on the agent's own page a short line that statistics appear after accepting and closing mandates and completing
visits. Error: *Performance indisponible pour le moment. Réessayez plus tard.* Rates and counts never stand alone
without their definition on the full page; no colour-only signal.

## 7. Roles, data & permissions

- **Signed-in agent — own view:** sees their own *Ma performance* page; no other agent's *Ma performance* page is
  reachable.
- **Signed-in agent — peer view:** sees the *Performance* section of any agent of their tenant on that agent's
  profile (the profile already shows name, photo, type, city, sectors, biography and published listings).
- **No staff view:** operator/admin console and CLI reads of these metrics are out of scope; existing operator CLI
  records are untouched.
- **Data:** aggregate counts and rates only; no customer identity, contact, document or per-mandate detail; no new
  personal field is collected or stored — metrics are derived live from assignment offers, mandates and visits.
- **Tenancy:** one tenant's agents and metrics are never visible from another tenant; an unknown or other-tenant
  agent answers as the profile already does (not found).
- **Sample data for the prototype:** synthetic agent names, numbers and states (active in both types, one type only,
  no activity, unavailable read) — no real people or customer data.

## 8. Risks & assumptions

| Risk | Impact | Mitigation |
|---|---|---|
| Peer visibility motivates gaming (e.g. accepting then abandoning mandates, rushing completions) | Metrics distort the behaviour they measure | Raw metrics only, no rank or score, no targets; counts shown with rates; review after release |
| Small samples make a rate look extreme (1 of 1) | Agents and peers misread performance | Counts shown next to every rate; buckets show volume; no ranking amplifies it |
| Two surfaces disagree | Trust in the metrics collapses | One definition, one read model for both pages |
| Performance read fails | Agent profile breaks | Secondary read on the profile with an inline unavailable message |
| Peer sees business-sensitive performance | Discomfort or conflict | Explicit owner decision; aggregate only, tenant-scoped, no customer data; raw figures without rank |

## 9. Decisions & open questions

### Decisions

| # | Decision | Why | Alternatives rejected |
|---|---|---|---|
| 1 | Assignment CVR = accepted ÷ answered offers (accepted + declined + expired), pending excluded | Only answered offers are outcomes; matches dispatch's responsiveness measure | All offers sent counting pending as failures |
| 2 | Mandate CVR = closed ÷ all mandates the agent took on; cancelled counts as failure | End-to-end measure of what the agent took on | Approved-only denominator; ended-only denominator |
| 3 | Cancellation rate = cancelled ÷ same denominator; *En cours / Annulés / Clôturés* are exclusive and sum to took-on | Rates and buckets agree, sum to 100 % | Cancellation over ended mandates only |
| 4 | Visit CVR = completed ÷ every visit assigned to the agent (customer-requested or agent-booked) | Reflects all visits the agent is responsible for | Customer-requested visits only |
| 5 | Split by transaction type — Location and Vente — always side by side; inactive type marked *Aucune activité* | The owner wants performance per transaction type; stable layout | Hiding the inactive type |
| 6 | Two periods: trailing 12 months and all time; the window is a start-event cohort with current state | Coherent numerators inside denominators | Outcome-date window |
| 7 | Metrics computed live from existing data; no tracking store or snapshot | Data exists; matches existing activity stats; no new pipeline | Event tracking; nightly snapshots |
| 8 | Own full view on dedicated *Ma performance* page from account menu; compact summary on existing `/agent?id=<id>` profile | Both agreed by the owner; details for self, summary for peers | Leaderboard; single surface only |
| 9 | No leaderboard, ranking, rank, score or composite | Owner declined a named leaderboard and a composite; raw figures only | Per-metric rankings; composite score |
| 10 | Profile section shows three CVRs + mandates clôturés + visites réalisées; *Ma performance* adds counts behind each rate and the buckets | Compact peer summary, detailed own view | Same complete set on both surfaces |
| 11 | Dispatch scoring not changed in this PRD | Metrics must exist and be observed first; owner deferred it | Changing assignment scoring now |
| 12 | Peer visibility tenant-wide, aggregate only; no staff/admin/CLI view | No admin console exists; owner asked for peer visibility | Staff view; cross-tenant |
| 13 | No snapshot/history; the trailing 12 months is shown first and selected by default on both surfaces, all time is the second period link | Owner asked for last 12 months first, then overall; recent performance is the primary view | All time first/default |
| Prototype delta, #713 | *Ma performance* active cards gain a `Total des locations` / `Total des ventes` row after *Clôturés* (bold `--color-fg`, no-wrap, compact money), plus the `zero-closed` active-type state showing `0 FCFA` | AC1, AC2, AC3, AC5 | - |

### Open questions

| # | Question | Owner | Blocks design? |
|---|---|---|---|
| — | None — every decision is settled; dispatch scoring is a later PRD | — | No |

## 10. Glossary

| Term | Meaning |
|---|---|
| **Assignment offer** | The exclusive, time-boxed offer of a mandate to one agent; answered accepted, declined or expired |
| **Mandate took on** (*Mandat pris en charge*) | A mandate whose assignment offer the agent accepted; from then it carries the agent until closed or cancelled |
| **Assignment CVR** (*Taux d'acceptation*) | Accepted assignment offers ÷ answered offers (accepted + declined + expired) |
| **Mandate CVR** (*Taux de conversion*) | Closed mandates ÷ all mandates the agent took on |
| **Cancellation rate** (*Taux d'annulation*) | Cancelled mandates ÷ all mandates the agent took on |
| **Visit CVR** (*Taux de visite réalisée*) | Completed visits ÷ every visit assigned to the agent |
| **Visites réalisées** | Completed visits assigned to the agent |
| **En cours / Annulés / Clôturés** | Mutually exclusive buckets of mandates took on: active, cancelled before closing, closed after an accepted offer |
| **Transaction type** | Location (rental) or Vente (sale) |
| **Trailing 12 months** | Start-event cohort (offers answered, mandates took on, visits created) in the last twelve months, current state as of today |

## 11. Handoff to design

- **Story:** #707 · PRD-003
- **Module(s):** `ndopify-server` (agent performance read model, access), `ndopify-dto` (shared metrics contract if
  needed), `ndopify-partner-central` (*Ma performance* page, *Performance* section on the agent profile)
- **Prototype directory:** `docs/prd/003-agent-metrics/prototype/`
- **Plans:** `plans/` in this PRD's folder
- **Screens & states:** see §6 (do not repeat)
- **Sample data:** synthetic agents and metrics only — both transaction types active, one type only, no activity,
  inactive type, unavailable read; no real names, customers or documents
- **Design constraints:** `DESIGN.md` governs components and tokens; UX-1/UX-2 states are in §6; pages are
  server-rendered and work without JavaScript, phone-first, French, tenant-formatted numbers and percentages
