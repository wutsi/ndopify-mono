# A Peer's Performance Summary on the Agent Profile (#709) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #709 · **Epic:** #707 (PRD-003) · **Blocked by:** #708

**Goal:** Any signed-in agent of the tenant opens the existing agent profile (`/agent?id=<id>`) — a peer's from an
agent card or listing, or their own from the account menu — and reads a compact *Performance* section per Location and
Vente and period (trailing 12 months first, then all time): *Taux d'acceptation*, *Taux de conversion*, *Taux de visite
réalisée*, *Mandats clôturés* and *Visites réalisées*, raw figures only, with inactive-type, no-activity and unavailable
states while the rest of the profile stays intact.

**Architecture:** `ndopify-partner-central` reuses #708's read model, DTOs, `NdAgentClient.performance`,
`ui/performance` rules and ported `performance.css`; it adds the compact profile view model in `ui/agent`, reads the
performance in parallel as a secondary read that degrades to an inline warning, and ports the approved section into
`templates/agent.html`. Shared French labels/messages and the status fragments live in one place used by both the *Ma
performance* page and the profile. The standing prototype `docs/prototype/partner-central/v2/` gains the approved
profile screens. No `ndopify-server`, `ndopify-dto`, schema, PRD README/index or new CSS token/JS change.

**Tech Stack:** Kotlin, Spring Boot (Thymeleaf BFF), `kotlin.test` with `mockito-kotlin`, `MockMvc` standalone with a
real Thymeleaf engine and Jsoup, Maven.

**Spec:** story https://github.com/wutsi/ndopify-mono/issues/709 — its enriched body (acceptance criteria AC1–AC6) is
the design artifact. Approved prototype (PRD-003 index status `ready`, Prototype column set; every criterion maps to a
shown page/state, delta `none`):
[`docs/prd/003-agent-metrics/prototype/agent.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/003-agent-metrics/prototype/agent.html),
[`agent-own.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/003-agent-metrics/prototype/agent-own.html),
their [`README.md`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/003-agent-metrics/prototype/README.md) and
[`assets/css/performance.css`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/003-agent-metrics/prototype/assets/css/performance.css),
with PRD-003
[`README.md`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/003-agent-metrics/README.md) §5–§7, §9, §11.
Prerequisite plan: [`708-npc-server-dto-an-agent-sees-their-own-performance-per-trans.md`](708-npc-server-dto-an-agent-sees-their-own-performance-per-trans.md).
Port the approved screens; do not redesign them. The prototype's `?state=` switcher and `prototype.js` are review-only
and never reach production.

## Global Constraints

- **Scope (SOC-1, SOC-3, SOC-4, YAGNI-1, YAGNI-2):** only `ndopify-partner-central` (the agent profile controller,
  view model/rules, `templates/agent.html`, shared `ui/performance` copy/rules/fragments and their tests) and the
  standing prototype `docs/prototype/partner-central/v2/`. No `ndopify-server`, `ndopify-dto`, migration, `pom.xml`,
  PRD `README.md` or PRD index change; no new endpoint, table, stored field or personal data. Do not add *Ma
  performance* page behavior, cancellation rate, mandate buckets or counts/definitions to the compact profile.
- **One read model and one set of definitions (DRY-1, DRY-2, API-3, API-5):** consume #708's
  `GetAgentPerformanceResponse`/`AgentPerformance`, `GET /v1/agents/{id}/performance` and `NdAgentClient.performance`
  unchanged. Rates come from the returned counts through #708's `PerformanceRules.rate` (half-up whole percentage with
  a no-break space before `%`, or `—` at a zero denominator); inactive types through `PerformanceRules.active`; type
  rows in `RENTAL` (Location) then `SALE` (Vente) order through one shared `PerformanceRules.byType`; French labels
  through one `PerformanceCopy` and the shared status messages through the one `performance-states` fragment, each
  defined once and used by both surfaces. Never duplicate the percentage rule, metric definitions or user-visible
  performance copy in the profile, and never mirror a fragment's status message as a Kotlin constant.
- **Access and isolation (AUTH-1, AUTH-2, AUTH-3, AUTH-4, AUTH-7, TEN-1, TEN-2):** `/agent` stays authenticated by
  the existing `SecurityConfiguration` (no public path added); the viewed agent comes only from `id`, the viewer only
  from `CurrentAgent`; an unknown or another tenant's agent keeps the existing 404 *Agent introuvable* panel with no
  performance section or performance read; any signed-in agent of the tenant may read another agent's aggregate
  performance (PRD-003 §7, the server read's guarantee from #708); aggregate figures only, no customer identity,
  contact, document, per-mandate detail, rank or score.
- **Secondary read and operations (OPS-1, OPS-4, OPS-18, BIND-1):** `NdAgentClient.performance` uses the existing
  bounded `RestClient` with explicit timeouts. The controller catches `RestClientException` around the performance read
  only, logs the agent id and error status/message (never a response body or personal data), and renders the profile
  with the inline unavailable warning. A failed performance read never fails the profile, listings or locations.
- **UI and design system (WEB-1, WEB-2, WEB-3, WEB-5, DS-1, DS-2, DS-3, DS-5, DS-7, A11Y-1, A11Y-2, A11Y-3, A11Y-4):**
  port the approved prototype's markup, classes, order and copy into `templates/agent.html`; server-rendered, working
  with JavaScript disabled; period links are real anchors ordered *12 derniers mois* then *Tout le temps* with
  `aria-current="page"` on the current period; heading *Performance* for a peer and *Ma performance* for own profile;
  Location and Vente cards side by side at every width (no horizontal scroll at 390 px); French labels and numbers
  through `TenantFormatter`; hidden `?state=`/`data-screen-state`/`prototype.js` never in production. No new CSS token,
  colour, size, spacing, radius or JS; `performance.css` ported by #708 and the shipped `.column--wide`, `.card`,
  `.review--reference`, `.alert--warning`/`.alert--info` and `.period-nav` rules carry the approved design.
- **Privacy (PRIV-2, PRIV-13, PRIV-19):** aggregate counts/rates only; logs carry ids/status, never a response body or
  PII; test fixtures and prototype samples are synthetic.
- **Tests (TDD-2, TDD-3, TDD-8):** every acceptance criterion has at least one test named `AC<n> - …` at its level:
  unit tests for `AgentProfileRules.periodUrl`, `AgentPerformanceSummaryViews` and `AgentProfileViews`, controller
  tests for the period parameter, parallel secondary read and failure degradation, and real Thymeleaf/Jsoup template
  tests for `agent.html` (AC1–AC6). Tests use `kotlin.test` assertions and `mockito-kotlin`; no JUnit assertions and no
  private-internals assertions. #708's `AgentPerformanceEndpointTest` remains the endpoint level for the API answers
  (401, 404 `AGENT_NOT_FOUND`, tenant isolation, peer read).
- **Docs (DOC-2, DOC-3):** KDoc on the new view classes/functions explains the non-obvious rules (own vs peer heading,
  period links, zero denominator, inactive/empty/unavailable); template comments describe the model attributes and
  states; no `AGENTS.md` or module-instruction narration.
- **Verification:** touched tests with
  `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='…'`; full reactor `mvn verify -Dheadless=true`
  (ktlint, all tests, coverage gate; server endpoint tests need the local MySQL and GreenMail). Format with
  `mvn -pl modules/ndopify-partner-central antrun:run@ktlint-format`.

## Review Focus

1. **Definitions or labels drift between *Ma performance* and the profile.** The profile must not compute a rate,
   parse a period, normalise the two type rows or spell a shared French label on its own. It calls `PerformanceRules`'s
   one rate/`byType`/`active`/`period` logic, `PerformanceCopy` for labels and the shared `performance-states` fragments
   for the status messages (no status-message constants in `PerformanceCopy`, DRY-1/YAGNI-2); a zero denominator shows
   `—`, the half-up `%` keeps its no-break space, and a type with no activity shows *Aucune activité*, never `0 %`.
   Pinned by `AgentPerformanceSummaryViewsTest` and `AgentProfileTemplateTest` AC2/AC4.
2. **A failed performance read breaks the profile or leaks internals.** The performance read is a secondary read in the
   parallel wave after the agent is known: catch `RestClientException`, log only the agent id and status/message, keep
   the hero, account menu, listings and *À propos*, render the warning sentence with no stack trace or server body, and
   answer 200 for an existing profile. Pinned by `AgentProfileControllerTest` AC5 and `AgentProfileTemplateTest` AC5.
3. **Period parsing or URL context wrong.** `?period=all` selects all time; absent, `?period=12m` and unknown values
   select the trailing 12 months (reuse `PerformanceRules.period`); period links preserve the viewed agent's `id`, a
   `page` only when above 1 and a validated `back`; the default link omits `period` and all time adds `period=all`; the
   current link carries `aria-current="page"`. Pinned by `AgentProfileRulesTest`, `AgentProfileControllerTest` and
   `AgentProfileTemplateTest` AC1/AC3.
4. **Own profile mistaken for a peer, or isolation lost.** Heading *Ma performance* only when the viewed agent id
   equals the signed-in viewer's id; a peer reads *Performance*; the viewed agent comes only from `id`; a signed-out
   request redirects to sign-in; an unknown or other-tenant agent renders the 404 *Agent introuvable* panel without
   reading performance. Pinned by controller and template tests AC1/AC6.
5. **Prototype port drift, hidden prototype state or CSS/scope creep.** Markup, classes, order (hero → Performance →
   *Ses annonces* → *À propos*), labels and the four states must match the approved `agent.html`/`agent-own.html`; never
   ship the `?state=` switcher, `data-screen-state`, hidden state blocks or `prototype.js`; widen the container to
   `.column--wide` as approved; add no CSS token/hex/px or JS and no server/DTO/PRD README change; the standing v2
   prototype records the port. Pinned by AC1/AC2/AC4/AC5 template tests and the Task 5 audits.

---

### Task 1: Port the approved profile screens into the standing prototype and share performance copy/state fragments

Port the approved screens into the standing prototype first and centralise the user-visible copy and the two type
rows so the profile cannot duplicate #708's labels or formulas.

**Files:**
- Create: `docs/prototype/partner-central/v2/agent-own.html`
- Modify: `docs/prototype/partner-central/v2/agent.html`
- Modify: `docs/prototype/partner-central/v2/performance.html` (account block link to `agent-own.html`)
- Modify: `docs/prototype/partner-central/v2/README.md` (add a `#709` row)
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceCopy.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceRules.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViews.kt`
- Create: `modules/ndopify-partner-central/src/main/resources/templates/fragments/performance-states.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/performance.html`
- Test: existing `PerformanceRulesTest`, `PerformanceViewsTest`, `PerformanceControllerTest`, `PerformanceTemplateTest`
  must stay green

**Interfaces:**
- Consumes: #708's `AgentPerformance`, `AgentPerformancePeriod`, `PerformanceRules` (`period`, `rate`, `percent`,
  `active`), `PerformanceViews.of`, `PerformancePeriodLinkView(label, href, current)` and the approved prototype pages
  `docs/prd/003-agent-metrics/prototype/agent.html`, `agent-own.html`, `assets/css/performance.css` and
  `assets/js/prototype.js`.
- Produces:
  - `PerformanceCopy` object in `com.wutsi.ndopify.npc.ui.performance` holding the shared French labels and
    definitions (no status-message constants):
    `OWN_HEADING = "Ma performance"`, `PEER_HEADING = "Performance"`, `PERIOD_12_MONTHS = "12 derniers mois"`,
    `PERIOD_ALL_TIME = "Tout le temps"`, `RATE_ACCEPTANCE = "Taux d'acceptation"`,
    `RATE_CONVERSION = "Taux de conversion"`, `RATE_CANCELLATION = "Taux d'annulation"`,
    `RATE_VISIT = "Taux de visite réalisée"`, `DEFINITION_ACCEPTANCE = "Acceptées sur offres répondues"`,
    `DEFINITION_CONVERSION = "Clôturés sur mandats pris en charge"`,
    `DEFINITION_CANCELLATION = "Annulés sur mandats pris en charge"`,
    `DEFINITION_VISIT = "Visites réalisées sur visites attribuées"`, `CLOSED_MANDATES = "Mandats clôturés"`,
    `COMPLETED_VISITS = "Visites réalisées"`, `MANDATES_TAKEN_ON = "Mandats pris en charge"`,
    `IN_PROGRESS = "En cours"`, `CANCELLED = "Annulés"`, `CLOSED = "Clôturés"`, and
    `fun listingTypeLabel(type: ListingType): String` returning `"Location"` for `RENTAL`, `"Vente"` for `SALE` and
    the type's name otherwise.
  - `PerformanceRules.byType(performances: List<AgentPerformance>?): List<AgentPerformance>` returning exactly the
    `RENTAL` then `SALE` rows, filling a missing row and ignoring unknown listing types.
  - `templates/fragments/performance-states.html`, the single source of the status-message copy, with fragments
    `unavailable(retryUrl)` (`.alert.alert--warning` + `~{fragments/icon :: warning}` +
    `Performance indisponible pour le moment. Réessayez plus tard.`, plus a *Réessayer* link to `retryUrl` only when
    `retryUrl` is non-null), `emptyPeriod(line)` (`.alert.alert--info` + `~{fragments/icon :: info}` + title
    `Pas encore d'activité sur cette période`, plus `Les statistiques apparaissent après avoir accepté et clos des
    mandats et réalisé des visites.` only when `line` is true) and `noActivity` (`<p>Aucune activité</p>`). The
    status messages (*Aucune activité*, *Pas encore d'activité sur cette période*, its explanation line,
    *Performance indisponible pour le moment. Réessayez plus tard.*, *Réessayer*) exist only as literals in this
    fragment — no Kotlin constants in `PerformanceCopy` or elsewhere duplicate them.

- [ ] **Step 1: Port the standing prototype screens.** Create
  `docs/prototype/partner-central/v2/agent-own.html` from the approved `agent-own.html` (own-profile heading *Ma
  performance*, default 12-month render and `?period=all`, period links and the *Ma performance* account-menu link),
  with its stylesheet/script links pointed at the v2 assets (`assets/css/partner-central.css`, `assets/css/agent.css`,
  `assets/css/performance.css`, the prototype-only state script) and page links pointed at the v2 pages
  (`performance.html`, `profile/edit.html`, `login.html`, `agent.html`). In `docs/prototype/partner-central/v2/agent.html`
  add the link to `assets/css/performance.css` and the approved compact *Performance* section markup (peer heading
  *Performance*, states `last-12-months` default, `all-time` via `?period=all`, `inactive-type`, `no-activity`,
  `unavailable`) between the hero and *Ses annonces*, preserving the existing dynamic sample agent/listing behaviour,
  and add the *Ma performance* account-menu link to `performance.html` as in the approved prototype. Include the v2
  prototype-only state switcher (reuse the script from #708's v2 `performance-prototype.js` without attaching a second
  account-menu handler if `partner-central.js` already handles it). Update `v2/performance.html`'s account block link
  to `agent-own.html`. Add a `#709` row to `v2/README.md` naming the profile's compact *Performance* section, the
  own-profile *Ma performance* heading, the three rates + *Mandats clôturés* + *Visites réalisées*, the default 12
  months, the four states and the 390 px side-by-side cards. Do not modify or delete any other standing prototype file.
- [ ] **Step 2: Render check the standing pages.** Serve `docs/prototype/partner-central/v2/` locally (for example
  `python3 -m http.server`) and open `agent.html`, `agent.html?period=all`, `agent.html?state=inactive-type`,
  `agent.html?state=no-activity`, `agent.html?state=unavailable`, `agent-own.html`, `agent-own.html?period=all` and
  `performance.html` at 390, 768 and 1440 px with JavaScript on and off. Expected: the approved design, the two cards
  side by side at every width, no horizontal scroll at 390 px, no console error, default 12 months with JavaScript off.
- [ ] **Step 3: Centralise the shared performance copy and type rows.** Create `PerformanceCopy.kt` with the label and
  definition constants and `listingTypeLabel` above — no constants for the status messages, which belong only to the
  fragment. Refactor #708's `PerformanceViews.kt` to build its labels/definitions from `PerformanceCopy` and its type
  rows from the new `PerformanceRules.byType`, so no French performance label still lives only in `PerformanceViews` and
  no row-normalisation logic exists twice. Keep `PerformanceViews.of`'s signature and behavior unchanged. Create
  `templates/fragments/performance-states.html` with the three fragments above as the single source of the status
  messages, and replace the inline unavailable alert, empty-period alert and `<p>Aucune activité</p>` in
  `templates/performance.html` with `th:replace` calls (`unavailable(${view.retryUrl})`, `emptyPeriod(true)`,
  `noActivity`), keeping the rendered HTML identical. Do not add Kotlin constants mirroring the fragment's strings.
- [ ] **Step 4: Verify the #708 surface unchanged.** From `modules/ndopify-partner-central` run
  `mvn -Pfast test -Dtest='PerformanceRulesTest,PerformanceViewsTest,PerformanceControllerTest,PerformanceTemplateTest'`.
  Expected: PASS — the shared copy/fragment refactor changed no *Ma performance* behavior or rendered markup.

---

### Task 2: Profile performance summary view model and period URLs

Build the compact profile section's model as pure functions with unit tests, reusing #708's rules and copy.

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentPerformanceSummaryView.kt`
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentPerformanceSummaryViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileRules.kt`
- Test: create `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentPerformanceSummaryViewsTest.kt`
- Test: modify `AgentProfileRulesTest.kt`, `AgentProfileViewsTest.kt`, `AgentProfileFixtures.kt`

**Interfaces:**
- Consumes: `AgentPerformance`, `AgentPerformancePeriod`, `ListingType`, `TenantFormatter`,
  `PerformanceRules.rate`, `PerformanceRules.active`, `PerformanceRules.byType`, `PerformanceCopy`,
  `ui.performance.PerformancePeriodLinkView(label, href, current)`.
- Produces:
  - `data class AgentPerformanceRateView(val label: String, val value: String)`
  - `data class AgentPerformanceCountView(val label: String, val value: String)`
  - `data class AgentPerformanceTypeView(val listingType: ListingType, val label: String, val active: Boolean, val rates: List<AgentPerformanceRateView>, val counts: List<AgentPerformanceCountView>)`
  - `data class AgentPerformanceSummaryView(val heading: String, val unavailable: Boolean, val periods: List<PerformancePeriodLinkView>, val types: List<AgentPerformanceTypeView>, val emptyPeriod: Boolean)`
  - `AgentProfileView` gains `val performance: AgentPerformanceSummaryView`; `AgentProfileViews.of` signature becomes
    `of(agent: Agent, listings: AgentListingsPage?, images: Map<Long, List<ListingImage>>, locations: Map<Long, Location>, performance: List<AgentPerformance>?, period: AgentPerformancePeriod, own: Boolean, formatter: TenantFormatter, back: String?): AgentProfileView`
    and fills `performance` from `AgentPerformanceSummaryViews.of`.
  - `AgentPerformanceSummaryViews.of(agentId: Long, page: Int, back: String?, period: AgentPerformancePeriod, own: Boolean, performances: List<AgentPerformance>?, formatter: TenantFormatter): AgentPerformanceSummaryView`.
  - `AgentProfileRules.periodUrl(id: Long, period: AgentPerformancePeriod, page: Int, back: String?): String`:
    `/agent?id=<id>`, plus `page` only when `page > 1`, plus a validated `back` (reusing `AgentProfileRules.back`),
    plus `period=all` only when `period == ALL_TIME`; encoded with `UriComponentsBuilder`.

- [ ] **Step 1: Write failing tests.** In `AgentProfileRulesTest` add
  `AC1 - periodUrl orders default 12 months without period and all time with period all, keeping page and valid back`
  (assert `/agent?id=30`, `/agent?id=30&period=all`, `/agent?id=30&page=2&back=/listings/501&period=all`, and that an
  unsafe `back` is dropped). Add a synthetic performance fixture to `AgentProfileFixtures` matching the approved peer
  sample (12m RENTAL answered 13, accepted 11, took on 11, closed 8, assigned 22, completed 18; 12m SALE answered 5,
  accepted 4, took on 4, closed 2, assigned 8, completed 5; all-time rows too; an inactive type; both inactive). In
  `AgentPerformanceSummaryViewsTest` add:
  - `AC1 - a peer profile is headed Performance while the own profile is headed Ma performance`, with period links
    labelled `12 derniers mois` then `Tout le temps` pointing at `/agent?id=30` and `/agent?id=30&period=all` and the
    current one marked.
  - `AC2 - active Location and Vente cards show the three rates and two counts in order with tenant formatting`:
    labels `Taux d'acceptation`, `Taux de conversion`, `Taux de visite réalisée`, then `Mandats clôturés`,
    `Visites réalisées`; values `85\u00A0%`, `73\u00A0%`, `82\u00A0%`, formatted closed count and completed count
    (using `TenantFormatter`); no definitions or rate counts.
  - `AC2 - a rate with a zero denominator shows an em dash`: a type active through accepted offers/closed mandates but
    with `assignedVisits = 0` yields `—` for *Taux de visite réalisée*.
  - `AC3 - both types are returned Location then Vente and a missing row is zero-filled`, and `all time` period links
    mark *Tout le temps* current.
  - `AC4 - an inactive type has no rates or counts and both inactive marks the period empty`.
  - `AC5 - null performances produce the unavailable view with the heading preserved and no periods or cards`.
  Run `mvn -Pfast test -Dtest='AgentProfileRulesTest,AgentPerformanceSummaryViewsTest'` from
  `modules/ndopify-partner-central` and report the red failures.
- [ ] **Step 2: Implement the period URL helper.** Add `AgentProfileRules.periodUrl` using
  `UriComponentsBuilder.fromPath("/agent")` with `id`, optional `page` when above 1, optional validated `back`, and
  `period=all` only for `ALL_TIME` (reuse `AgentPerformancePeriod`); no `period` parameter for `LAST_12_MONTHS`.
- [ ] **Step 3: Implement the view classes and builder.** Create `AgentPerformanceSummaryView.kt` and
  `AgentPerformanceSummaryViews.kt` as specified. `of` sets the heading from `PerformanceCopy.PEER_HEADING` /
  `OWN_HEADING`; returns the unavailable view (heading kept, `periods = emptyList()`, `types = emptyList()`,
  `emptyPeriod = false`) when `performances == null`; otherwise builds the two period links from
  `AgentProfileRules.periodUrl(agentId, …, page, back)` with the current flag on the selected period, maps
  `PerformanceRules.byType(performances)` into types with `PerformanceCopy.listingTypeLabel`, `PerformanceRules.active`,
  the three rates through `PerformanceRules.rate(accepted, answered, formatter)`,
  `PerformanceRules.rate(closed, tookOn, formatter)`,
  `PerformanceRules.rate(completed, assigned, formatter)`, and the two counts
  `formatter.count(closedMandates.toLong())` / `formatter.count(completedVisits.toLong())` under
  `PerformanceCopy.CLOSED_MANDATES` / `COMPLETED_VISITS`; inactive types carry empty rates/counts;
  `emptyPeriod = types.none { it.active }`. Add `performance` to `AgentProfileView` and fill it in
  `AgentProfileViews.of` from `AgentPerformanceSummaryViews.of(...)`; update `AgentProfileViewsTest`'s existing `of`
  calls with a fixture response and period.
- [ ] **Step 4: Green.** Rerun
  `mvn -Pfast test -Dtest='AgentProfileRulesTest,AgentProfileViewsTest,AgentPerformanceSummaryViewsTest'`; expected
  PASS.

---

### Task 3: Read the profile's performance as a secondary read

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileController.kt`
- Test: modify `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileControllerTest.kt`
- Test: modify `AgentProfileTemplateTest.kt` (stub the new performance call before Task 4's template changes)

**Interfaces:**
- Consumes: `NdAgentClient.performance(agentId: Long, period: AgentPerformancePeriod): GetAgentPerformanceResponse`
  (#708), `PerformanceRules.period(value: String?): AgentPerformancePeriod` (#708), `AgentProfileViews.of` (Task 2),
  `Parallel` (existing), `CurrentAgent`.
- Produces: `AgentProfileController.show(id, page, back, period, model, response)`:
  - parses `requestedPeriod = PerformanceRules.period(period)` (`all` → `ALL_TIME`; null, `12m`, unknown →
    `LAST_12_MONTHS`);
  - keeps the existing required reads (agent, listings) and wave-2 reads (images, locations), adding a parallel
    `performanceCall = parallel.async { performance(agentId, requestedPeriod) }` after the agent is confirmed present;
  - private `performance(agentId: Long, period: AgentPerformancePeriod): List<AgentPerformance>?` calls
    `agentClient.performance(agentId, period).performances` and catches `RestClientException`, logging
    `LOGGER.warn("No performance for agent $agentId: ${ex.message}")` and returning null (never logs a response body);
  - passes `performance`, `requestedPeriod` and `own = viewer.id == agent.id` to `AgentProfileViews.of`.

- [ ] **Step 1: Write failing controller tests.** In `AgentProfileControllerTest`'s `setUp`, stub
  `doReturn(GetAgentPerformanceResponse(period = LAST_12_MONTHS, performances = AgentProfileFixtures.PERFORMANCES)).whenever(agentClient).performance(any(), any())`.
  Add tests:
  - `AC1 - the default period reads the trailing 12 months while ?period=all reads all time`: `get("/agent?id=30")`
    verifies `performance(30, LAST_12_MONTHS)`; `get("/agent?id=30&period=all")` verifies `performance(30, ALL_TIME)`;
    `?period=12m` and `?period=unknown` verify `LAST_12_MONTHS`; the model's `profile.performance` has the matching
    current period and heading `Performance`.
  - `AC1 - the own profile is marked own while a peer profile is not`: mock `agentClient.get(20)` returning the
    signed-in `ProfileFixtures.AGENT`, render `/agent?id=20`, assert `profile.performance.heading == "Ma performance"`;
    the existing peer render stays `Performance`.
  - `AC5 - a failed performance read leaves the profile rendered`: make `agentClient.performance` throw
    `ResourceAccessException("down")` and then `HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)`; assert
    status 200, `missing == false`, the profile name/listings still present and `profile.performance.unavailable == true`
    with the heading kept.
  - `AC6 - signed-out requests redirect to sign-in` (name the existing `not an agent` endpoint case or add a named
    case).
  - `AC6 - an unknown agent renders the 404 panel without reading performance`: `agentClient.get(99)` null; assert 404,
    `missing == true`, `profile == null`, and `verify(agentClient, never()).performance(eq(99L), any())`.
  - `AC6 - another agent of the tenant is readable by the signed-in agent`: `/agent?id=30` reads agent 30's
    performance, not the viewer's id, and marks the section as peer.
  Run `mvn -Pfast test -Dtest='AgentProfileControllerTest'` and report the red failures.
- [ ] **Step 2: Implement the controller read.** Add the `period: String?` `@RequestParam(required = false)` to
  `show` (after `back`, before `model`), resolve the period with `PerformanceRules.period(period)`, start the
  performance call in wave 2 after `agent != null`, join it through the existing `join`, and pass the performance,
  period and `own` to `AgentProfileViews.of`. Add the catch/log helper described above; keep the agent and listings
  failure behavior unchanged and never call the performance read for a missing agent id.
- [ ] **Step 3: Green and align the existing template test setup.** Stub the performance call in
  `AgentProfileTemplateTest.setUp` with the same fixture so the existing template tests can render the profile.
  Rerun `mvn -Pfast test -Dtest='AgentProfileControllerTest,AgentProfileTemplateTest'`; expected PASS.

---

### Task 4: Render the compact Performance section in `templates/agent.html`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/agent.html`
- Test: modify `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileTemplateTest.kt`
- No CSS/JS change expected: `.column--wide`, `.period-nav`, `.performance-types`, `.performance-card`,
  `.performance-value`, `.review--reference`, `.alert--warning` and `.alert--info` already ship from #708/partner
  assets. If a rendered prototype rule is missing, fix only by reusing an existing token/rule; never add a token/hex/px.

**Interfaces:**
- Consumes: `AgentProfileView.performance` (`AgentPerformanceSummaryView` from Task 2) and the shared fragments
  `fragments/performance-states.html` (`unavailable(retryUrl)`, `emptyPeriod(line)`, `noActivity`) from Task 1, plus
  existing `fragments/head`, `fragments/site-header`, `fragments/icon`.
- Produces: `templates/agent.html` with `<body data-page="agent">`, the container `<div class="column column--wide">`,
  the *Performance* section (`<section class="section" id="performance" aria-labelledby="performance-title">` with
  `<h2 id="performance-title" th:text="${profile.performance.heading}">Performance</h2>`) rendered for an existing
  profile between the hero `</header>` and the listings section, inside `article[data-agent]` (and absent on the
  `missing` panel).

- [ ] **Step 1: Write failing template tests.** Extend `AgentProfileTemplateTest`'s render helper with an optional
  `period` parameter and add:
  - `AC1 - a peer profile shows the Performance section before Ses annonces with the default period links`: assert
    `#performance` exists, heading text `Performance`, `.period-nav a` texts `12 derniers mois`, `Tout le temps` with
    hrefs `/agent?id=30` and `/agent?id=30&period=all`, `aria-current="page"` on `12 derniers mois`, the section
    precedes `#listings` in the DOM, the container has `column--wide`, and there is no `[data-screen-state]` or hidden
    state block.
  - `AC1 - the own profile heading reads Ma performance`: mock `agentClient.get(20)` to `ProfileFixtures.AGENT` and
    render `/agent?id=20`; assert the heading is `Ma performance`.
  - `AC1 - the all-time period marks Tout le temps current`: render `/agent?id=30&period=all`; assert
    `aria-current="page"` is on `Tout le temps` and it links to `/agent?id=30&period=all`.
  - `AC2 - active Location and Vente cards show the three rates and the two counts`: assert the two cards in order
    `Location` then `Vente` inside `.performance-types`, the five rows in each card in order with the fixture values
    (`85\u00A0%`, `73\u00A0%`, `82\u00A0%`, formatted `8`, `18` for Location and `80\u00A0%`, `50\u00A0%`,
    `63\u00A0%`, `2`, `5` for Vente), no `.performance-definition` or `.performance-count`, no `Taux d'annulation`,
    `Mandats pris en charge`, `En cours`, `Annulés` or `Clôturés`, and no rank/score element or word.
  - `AC2 - a zero-denominator rate shows an em dash`: use an active type with `assignedVisits = 0`; assert the visit
    rate cell reads `—`.
  - `AC3 - the all-time figures render when ?period=all`: stub the all-time response; assert the all-time values and
    that the hero, listings and *À propos* still render.
  - `AC4 - inactive type and empty period render Aucune activité`: one inactive type renders *Aucune activité* in its
    card while the other card shows its rates; both inactive renders `.alert--info` with `Pas encore d'activité sur
    cette période` (and not the own-page `Les statistiques apparaissent…` line), both cards read *Aucune activité*, no
    `0\u00A0%` appears, and the current period link stays marked.
  - `AC5 - an unavailable performance read keeps the rest of the profile`: make the performance call throw; assert
    status 200, the hero name, listings titles and `À propos` section render, `#performance .alert--warning` reads
    `Performance indisponible pour le moment. Réessayez plus tard.`, and no stack trace, `Exception`, server body or
    period nav/cards is rendered.
  - `AC6 - a missing agent renders Agent introuvable with no Performance section`: extend the existing `missing` test
    to assert `#performance` is null and the 404 panel still renders.
  Run `mvn -Pfast test -Dtest='AgentProfileTemplateTest'` and report the red failures.
- [ ] **Step 2: Port the section into the template.** Widen `<div class="column">` to
  `<div class="column column--wide">`. Insert the Performance section inside `article[data-agent]` right after the hero
  `</header>`: heading from `profile.performance.heading`; when `profile.performance.unavailable`, render
  `<div th:replace="~{fragments/performance-states :: unavailable(null)}"></div>`; otherwise render the period nav looping
  `profile.performance.periods` (label, href, `aria-current` when current), the empty-period info alert
  `<div th:if="${profile.performance.emptyPeriod}" th:replace="~{fragments/performance-states :: emptyPeriod(false)}"></div>`,
  and `<div class="performance-types">` over `profile.performance.types`: each `<section class="card performance-card"
  th:id="|performance-${type.listingType}-card|" th:attr="aria-labelledby=|performance-${type.listingType}-title|">`,
  an `<h2 th:id="|performance-${type.listingType}-title|" th:text="${type.label}">Location</h2>`, and either
  `<p th:replace="~{fragments/performance-states :: noActivity}"></p>` when inactive, or a
  `<dl class="review review--reference">` with rate rows (`<dt class="review__term" th:text="${row.label}">…</dt>`,
  `<dd class="review__value"><strong class="performance-value" th:text="${row.value}">…</strong></dd>`) then count
  rows (`<dt class="review__term" th:text="${row.label}">…</dt>`,
  `<dd class="review__value"><strong th:text="${row.value}">…</strong></dd>`). Keep the template comment (Thymeleaf
  `<!--/* … */-->`) describing `profile.performance` states; use no `?state=`, `data-screen-state`, hidden state
  blocks or `prototype.js`.
- [ ] **Step 3: Green and module suite.** From `modules/ndopify-partner-central` run
  `mvn -Pfast test -Dtest='AgentProfileRulesTest,AgentProfileViewsTest,AgentProfileControllerTest,AgentProfileTemplateTest,AgentPerformanceSummaryViewsTest,PerformanceRulesTest,PerformanceViewsTest,PerformanceControllerTest,PerformanceTemplateTest,HomeTemplateTest,ProfileTemplateTest'`;
  expected PASS. Confirm the built `target/classes/public/assets/dist/app.min.css` contains the `.performance-types`
  and `.period-nav` rules already ported by #708.
- [ ] **Step 4: Commit.** Stage only the files this plan names (never `git add -A`) and commit with `Refs #709`.

---

### Task 5: Final verification and audits

**Files:** none new; a review sweep.

- [ ] **Step 1: Full reactor verification.** From the repository root run `mvn verify -Dheadless=true`. Expected:
  BUILD SUCCESS — ktlint, all tests (including #708's `Performance*` and `AgentPerformanceEndpointTest` with peer read,
  anonymous 401, unknown/other-tenant 404 and tenant-isolated counts) and the coverage gates pass. Report any
  environment gap honestly (do not work around it).
- [ ] **Step 2: Audit the port and production boundary.** Run
  `grep -rn "prototype.js\|data-screen-state\|?state=" modules/ndopify-partner-central/src/main/resources/templates/agent.html modules/ndopify-partner-central/src/main/resources/templates/fragments/performance-states.html`
  and confirm it prints nothing. Confirm `templates/agent.html` has no `.performance-definition` or
  `.performance-count`, no `Taux d'annulation`, no rank/score, and uses only shared fragments for *Aucune activité*,
  the empty-period alert and the unavailable alert; confirm `PerformanceCopy` declares no constants mirroring those
  fragment literals (`NO_ACTIVITY`, `EMPTY_PERIOD`, `EMPTY_PERIOD_LINE`, `UNAVAILABLE`, `RETRY`). Confirm no CSS/JS
  file changed unless required to reuse an existing rule, and no new hex/px/token was added.
- [ ] **Step 3: Audit the read path, scope and dependencies.** Run `git diff --stat origin/main` and confirm only
  `ndopify-partner-central` and `docs/prototype/partner-central/v2/` files changed: no `modules/ndopify-server`,
  `modules/ndopify-dto`, migration, `docs/prd/003-agent-metrics/README.md` or `docs/prd/README.md` change. Confirm
  `PerformanceRules.rate`, `active`, `byType`, `period` and `PerformanceCopy` are shared by
  `PerformanceViews` and `AgentPerformanceSummaryViews` (no duplicated formula or French label, and no status-message
  constants duplicating the shared fragment), the profile read uses `GET /v1/agents/{id}/performance` via
  `NdAgentClient.performance` only (no new endpoint or client), and `AgentProfileController` catches
  `RestClientException` without logging a response body. Confirm the story links every open story-level prerequisite
  and no parent or closed story (`#708`, the only prerequisite, is closed and merged; remove any stale `blockedBy`
  link to it).

---

## Self-review

- **Spec coverage:** AC1 → Task 2 (`periodUrl`, headings/period links), Task 3 (period parse/call, own flag), Task 4
  (`#performance` placement/heading/period nav, own-profile test); AC2 → Task 2 view tests (three rates + two counts,
  half-up `%`, `—`) and Task 4 template tests (card order/values, no definitions/counts/cancellation/rank); AC3 → Task
  2 both-type order/zero fill, Task 3 period calls, Task 4 all-time figures; AC4 → Task 2 inactive/empty, Task 4
  *Aucune activité*/empty alert; AC5 → Task 2 unavailable view, Task 3 failed-read degradation, Task 4 intact profile
  warning; AC6 → Task 3 redirect/missing/no-read/peer tests, Task 4 missing-panel test, plus #708's endpoint tests for
  401/404/tenant isolation and PRD-003 §7 peer read.
- **Placeholders:** none — file paths, view model types, rule/copy names, exact French labels, URL forms, period
  values, test names and assertions are pinned; only the bodies the signatures and tests determine are left to the
  developer.
- **Type consistency:** `AgentPerformanceSummaryView` fields (`heading`, `unavailable`, `periods`, `types`,
  `emptyPeriod`) match the template bindings; `PerformancePeriodLinkView` is reused from #708's `ui/performance` view
  model; `AgentPerformanceTypeView` (`listingType`, `label`, `active`, `rates`, `counts`) matches Task 4's loops;
  `AgentProfileViews.of`'s added parameters (`performance`, `period`, `own`) match Task 3's call;
  `PerformanceRules.byType`/`rate`/`active`/`period` and `PerformanceCopy` names are consistent across tasks; the
  status messages live only as literals in `fragments/performance-states.html`, with no `PerformanceCopy` constants.

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so no runner runs on TEST: every criterion is a
page-level check on `/agent?id=<id>` and is `manual` with the reason no runner checks it. Run the manual checks on TEST
after deployment with a signed-in agent and a peer/own profile; the approved prototype path is given for the screen
checks. The server read's API answers (401, 404, tenant isolation, peer read) are already covered by #708's endpoint
tests and its own QA.

```yaml
- ac: AC1
  type: manual
  title: Performance section shows with period links and default 12 months
  expect:
    - A peer profile (/agent?id=<other>) shows the heading Performance between the agent header and Ses annonces; the signed-in agent's own profile shows Ma performance.
    - The period links are 12 derniers mois then Tout le temps, with 12 derniers mois marked aria-current page by default and Tout le temps at /agent?id=<id>&period=all; ?period=12m and an unknown value show the default.
    - With JavaScript disabled the section and its links still render.
  note: no runner on — the profile configures no qa.ui; needs a signed-in browser, a peer profile and the signed-in agent's own profile.
  prototype: docs/prd/003-agent-metrics/prototype/agent.html

- ac: AC2
  type: manual
  title: Compact cards show the three rates and two counts per type
  expect:
    - Location and Vente cards sit side by side at 390, 768 and 1440 px with no horizontal scroll, Location then Vente.
    - Each active card lists Taux d'acceptation, Taux de conversion, Taux de visite réalisée, Mandats clôturés and Visites réalisées, with whole percentages rounded half-up and a no-break space before %, tenant-formatted counts, and — for a zero denominator.
    - No counts or definitions beside the rates, no Taux d'annulation, no mandate buckets and no rank, score or comparison appear.
  note: no runner on — the profile configures no qa.ui; needs a signed-in agent with activity in both transaction types and a browser at the three widths.
  prototype: docs/prd/003-agent-metrics/prototype/agent.html

- ac: AC3
  type: manual
  title: Period switch reads 12-month or all-time figures
  expect:
    - The default profile shows the trailing-12-month figures as of today; ?period=all shows all-time figures, both with Location then Vente and zero counts for an empty type.
    - Switching period keeps the viewed agent's header, listings and À propos rendered.
  note: no runner on — the profile configures no qa.ui; needs a signed-in agent with activity inside and outside the last 12 months.
  prototype: docs/prd/003-agent-metrics/prototype/agent.html

- ac: AC4
  type: manual
  title: Inactive type and empty period show Aucune activité
  expect:
    - When one type has no activity in the period, its card keeps its place and reads Aucune activité, never 0 %, while the other card shows its figures.
    - When neither type has activity, an info alert reads Pas encore d'activité sur cette période and both cards read Aucune activité, with the selected period still marked current.
  note: no runner on — the profile configures no qa.ui; needs an agent with one inactive type and an agent with no activity in the selected period.
  prototype: docs/prd/003-agent-metrics/prototype/agent.html

- ac: AC5
  type: manual
  title: Unavailable performance read leaves the profile intact
  expect:
    - When the performance read fails, the hero, account menu, Ses annonces and À propos still render and the page answers 200.
    - Only the Performance section shows Performance indisponible pour le moment. Réessayez plus tard., with no stack trace, internal message or server response body.
  note: no runner on — the profile configures no qa.ui; needs the performance read forced to fail or the server stopped during a browser check.
  prototype: docs/prd/003-agent-metrics/prototype/agent.html

- ac: AC6
  type: manual
  title: Profile performance access and missing agent stay isolated
  expect:
    - A signed-out request to /agent?id=<id> redirects to sign-in.
    - A signed-in agent sees another agent of the same tenant's compact performance; an unknown or another tenant's agent id shows Agent introuvable with status 404 and no Performance section.
    - The section shows aggregate figures only: no customer identity, contact, document, per-mandate detail, rank or score.
  note: no runner on — the profile configures no qa.ui; needs a browser session signed out and signed in, plus an unknown or other-tenant agent id.
  prototype: docs/prd/003-agent-metrics/prototype/agent.html
```
