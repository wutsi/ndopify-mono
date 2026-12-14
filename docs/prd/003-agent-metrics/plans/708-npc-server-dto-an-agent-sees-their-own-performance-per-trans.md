# An Agent Sees Their Own Performance per Transaction Type (#708) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #708 · **Epic:** #707 (PRD-003) · **Blocked by:** none

**Goal:** A signed-in agent opens *Ma performance* from the account menu and reads their own performance for Location
and Vente side by side over the trailing 12 months (selected by default, all time as the second period link):
*Taux d'acceptation*, *Taux de conversion*, *Taux d'annulation* and *Taux de visite réalisée* with their counts,
*Mandats pris en charge* split into *En cours / Annulés / Clôturés*, and *Visites réalisées* — with inactive-type,
no-activity and unavailable states, server-rendered without JavaScript.

**Architecture:** `ndopify-dto` adds the additive agent-performance contract; `ndopify-server` adds a live read model
in the existing `stats` domain (one JPQL aggregate over `T_ASSIGNMENT` joined to `T_MANDATE`, one over `T_VISIT`
joined to `T_LISTING`, a forward-only index migration and `GET /v1/agents/{id}/performance`); `ndopify-partner-central`
adds the `/performance` page, the account-menu entry, the view rules and the ported stylesheet; the standing
prototype `docs/prototype/partner-central/v2/` gains the ported screen. No new stored data, no web-core or other module
change.

**Tech Stack:** Kotlin, Spring Boot (REST API + Thymeleaf BFF), JPA/Hibernate multi-tenancy, Flyway/MySQL, `kotlin.test`
with `mockito-kotlin`, `MockMvc` standalone with a real Thymeleaf engine and Jsoup, Maven.

**Spec:** story https://github.com/wutsi/ndopify-mono/issues/708 — its enriched body (acceptance criteria AC1–AC8) is
the design artifact. Approved prototype (PRD-003 index status `ready`, Prototype column set; every criterion maps to a
shown state, delta `none`):
[`docs/prd/003-agent-metrics/prototype/performance.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/003-agent-metrics/prototype/performance.html),
its [`README.md`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/003-agent-metrics/prototype/README.md) and
[`assets/css/performance.css`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/003-agent-metrics/prototype/assets/css/performance.css),
with PRD-003 [`README.md`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/003-agent-metrics/README.md) §5–§7,
§9, §11. Port the approved screen; do not redesign it. The prototype's `?state=` switcher and `prototype.js` are
review-only and never reach production.

## Global Constraints

- **Scope (SOC-1, SOC-3, SOC-4):** `ndopify-dto` (three new files), `ndopify-server` (one migration, two repository
  queries, `stats` service + endpoint, tests), `ndopify-partner-central` (template, CSS asset + `build-assets.mjs`,
  account-menu fragment, `ui/performance` controller/rules/views/client, tests) and the standing prototype
  `docs/prototype/partner-central/v2/`. No `ndopify-web-core`, `ndopify-esignature`, `ndopify-web`, `ndopify-cli`,
  `pom.xml`, PRD `README.md` or PRD index change. The only schema change is one additive, forward-only index migration
  (DATA-1, DATA-2, DATA-3): no table, column, entity field or stored snapshot (YAGNI-1, PRIV-2).
- **Contract (API-1, API-2, API-3, API-4, API-5):** the new DTOs are additive; no existing field, error code or
  endpoint changes. Reuse `AGENT_NOT_FOUND`, `HTTP_INVALID_PARAMETER`, `HTTP_ACCESS_DENIED` and `AUTH_UNAUTHORIZED`
  with their current meanings. `GET /v1/agents/{id}/performance` is tenant-scoped by Hibernate `@TenantId` through
  `AgentService` and the repositories (TEN-1, TEN-2): 401 without a token, 400 for an invalid/UNKNOWN `period`, 404
  `AGENT_NOT_FOUND` for an unknown or another tenant's agent. Any authenticated caller of the tenant may read an
  agent's aggregate performance (PRD-003 §7 peer view; AUTH-1, AUTH-2, AUTH-3, AUTH-4, AUTH-7).
- **One definition of every metric (DRY-1, DRY-2):** the server returns raw counts for the two transaction types,
  always in the order `RENTAL` (Location) then `SALE` (Vente), zeros for a type with no activity, ignoring any other
  `listingType`. Assignment CVR = accepted offers ÷ answered offers (`ACCEPTED + DECLINED + EXPIRED`; `PENDING`
  excluded). Mandates took on = accepted assignment offers; *En cours* = any mandate status other than `CLOSED` and
  `CANCELLED`; *Annulés* = `CANCELLED`; *Clôturés* = `CLOSED`; the three buckets sum to mandates took on; conversion =
  *Clôturés* ÷ took on; cancellation = *Annulés* ÷ took on. Visit CVR = `COMPLETED` visits ÷ every visit assigned to
  the agent (`REQUESTED`, `CONFIRMED`, `CHECKED_IN`, `COMPLETED`, `CANCELLED`, `EXPIRED`, `NO_SHOW` all count in the
  denominator; cancelled/expired/no-show/open count as not completed). The 12-month window is a start-event cohort:
  `AssignmentEntity.modifiedAt` for answered offers and mandates took on, `VisitEntity.createdAt` for visits, cutoff
  inclusive at `clock.instant()` minus 12 calendar months (UTC); each item's current state is read as of today.
  `ALL_TIME` has no cutoff. Visit type comes from its listing's `listingType`.
- **Presentation rules (WEB-5, DRY-1, KISS-1):** rates are whole percentages rounded half-up, formatted through the
  module's `TenantFormatter.count` plus a no-break space and `%` (`78\u00A0%`); a zero denominator renders `—` with
  `0 sur 0`; every count goes through `TenantFormatter.count`. A type is inactive only when its answered offers,
  mandates took on and assigned visits are all zero. The view model and template reuse the clone's exact French labels
  and definitions from the approved prototype; no business rule or string copy is duplicated in the template.
- **UI (WEB-1, WEB-2, WEB-3, DS-1, DS-2, DS-3, DS-5, DS-7, A11Y-1, A11Y-4):** port the approved prototype's markup,
  classes, order and copy; server-rendered, working with JavaScript disabled; period links are real anchors ordered
  *12 derniers mois* then *Tout le temps* with `aria-current="page"` on the selected one (`/performance` and
  `/performance?period=all`; `?period=12m` and unknown values show the default). No new CSS token, colour, size or JS;
  the new stylesheet uses the shipped tier-2 tokens and reuses the shipped `.column--wide` and `.alert .btn` rules.
  Location and Vente stay side by side at every width, no horizontal scroll at 390 px. Add *Ma performance* to the
  shared account menu on every signed-in page (before *Modifier mon profil*), never on signed-out/public pages.
- **Data and privacy (PRIV-2, PRIV-6, PRIV-13, PRIV-19):** aggregate counts only; no customer identity, contact,
  document, mandate list or per-mandate detail; logs name only agent id, status/counts (never a response body or PII);
  test fixtures and the prototype sample are synthetic. No new mechanism or retry loop: `NdAgentClient` uses the
  existing bounded `RestClient` (`BIND-1`, `OPS-1`, `OPS-4` — a failed read degrades the page to its unavailable
  state, `OPS-18` logs it).
- **Tests (TDD-2, TDD-3, TDD-4, TDD-7, TDD-8):** every acceptance criterion has at least one test named `AC<n> - …`
  at its level: endpoint integration through `/v1/agents/{id}/performance` against MySQL for the API answers (AC2,
  AC3, AC4, AC8), unit tests for the view rules, and real Thymeleaf/Jsoup template tests for the page (AC1, AC5–AC8).
  Tests use `kotlin.test` assertions and `mockito-kotlin`, no JUnit assertions. No test asserts private internals.
- **Docs (DOC-2, DOC-3):** KDoc on the new service, endpoint, client method and rules explains the non-obvious rules
  (check order, cohort definitions, zero denominator); template comments describe the model attributes. No `AGENTS.md`
  or module-instruction narration.
- **Verification:** `mvn verify -Dheadless=true` from the repository root (ktlint, all tests, coverage gate; server
  endpoint tests need the local MySQL and GreenMail). Formatting fixes with `mvn antrun:run@ktlint-format`.

## Review Focus

1. **Metric definitions drift or double-count.** The hidden failures are in the JPQL: `PENDING` must not enter the
   answered denominator; a declined/expired assignment must not count as a mandate took on; both queries must join
   through the tenant-filtered entities so another tenant's row pointing at the same mandate/listing is excluded; an
   agent's accepted assignment count is the took-on count (no double count if the same mandate appears in several
   assignments); `UNKNOWN` listing types are not returned. Pinned by `AgentPerformanceEndpointTest`'s AC2/AC3 cases and
   `AgentPerformanceServiceTest`.
2. **Numerator outside its denominator or wrong cohort.** The 12-month cutoff applies only to the start-event timestamp
   (`AssignmentEntity.modifiedAt` for answered/accepted, `VisitEntity.createdAt`), never to a mandate's `closedAt` or
   a visit's outcome date; the bucket/conversion figures use the mandate's current status. A mandate took on inside the
   window then closed now is *Clôturés*; one took on before the window is absent from the 12-month read and present in
   all time. A visit created inside the window and completed/cancelled counts in that period's denominator by its
   current status. Pinned by the AC4 endpoint cases and the service cutoff test.
3. **Rates contradict counts.** One percentage rule (half-up whole percentage) in `PerformanceRules`; `—` with `0 sur
   0` when the denominator is zero; counts and rates formatted through `TenantFormatter`; no hard-coded `%` pattern,
   no double rounding in template or server. Pinned by `PerformanceRulesTest`, `PerformanceViewsTest` and the template's
   rendered values.
4. **Scope creep into the profile page or a second read surface.** This story implements only *Ma performance*; the
   profile's *Performance* section is #709 and must not be added to `agent.html`, `agent-own.html` or the contract as a
   second endpoint. The endpoint is deliberately reusable by agent id for #709 — do not add a duplicate `/me`
   endpoint or duplicate calculation there.
5. **Access and tenant leak.** The endpoint must resolve the agent through the tenant-filtered service and answer 404
   `AGENT_NOT_FOUND` for an unknown or another tenant's agent, never 403 confirming existence; anonymous is 401; the
   page takes the agent only from `CurrentAgent` (no id parameter or form/URL identity). `period=UNKNOWN` or a bad enum
   is 400 `HTTP_INVALID_PARAMETER`. Pinned by endpoint and controller tests.
6. **A failed read breaks the page or leaks internals.** `PerformanceController` catches `RestClientException`, logs
   only the agent id and message, and renders the unavailable view with a *Réessayer* link to the same period; the
   header/account menu stay, no stack trace or server body appears. Pinned by the AC7 controller/template tests.
7. **Prototype port drift and the shared account menu.** Labels, definitions, order, classes, `aria-labelledby`, period
   nav order/`aria-current`, the two-card grid at 390 px and all four states must match the approved prototype; no
   `?state=` switcher, `data-screen-state`, `prototype.js` or hub CSS/script in production. Adding the menu item
   changes the first `.user-menu__item` on every signed-in page — update `HomeTemplateTest`/`ProfileTemplateTest` and
   keep the menu absent when signed out. Pinned by AC1/AC5/AC6/AC7 template tests and the existing home/profile
   template tests.
8. **An index migration that isn't forward-only or a leaked new token.** The migration adds only the visit index
   (`tenant_id, agent_id, created_at`), no data/columns, and prod's `common`/`local` migration locations stay intact;
   `performance.css` declares no new hex, arbitrary px, radius or spacing beyond DESIGN.md's `rounded.none`; the
   approved prototype README and PRD §9 stay untouched (delta `none`).

---

### Task 1: Port the approved *Ma performance* screen into the standing prototype and production assets

The approved prototype is the baseline to port, never to redesign (DS-5). The standing prototype is the design record
(`docs/prototype/partner-central/v2/`, never served, never deleted or cleaned up). Port the product screen first;
production tasks mirror it.

**Files:**
- Create: `docs/prototype/partner-central/v2/performance.html`
- Create: `docs/prototype/partner-central/v2/assets/css/performance.css`
- Create: `docs/prototype/partner-central/v2/assets/js/performance-prototype.js`
- Modify: `docs/prototype/partner-central/v2/README.md` (add a #708 row in its existing table style)
- Create: `modules/ndopify-partner-central/src/main/resources/templates/performance.html`
- Create: `modules/ndopify-partner-central/src/main/assets/css/performance.css`
- Modify: `modules/ndopify-partner-central/build-assets.mjs` (`CSS` list, add `"performance"` after `"agent"`)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/user-menu.html`
- Test: modify `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt`
  (account menu assertion) and
  `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/profile/ProfileTemplateTest.kt`
  (account menu assertion)

**Interfaces:**
- Consumes: the approved prototype page `docs/prd/003-agent-metrics/prototype/performance.html`, its
  `assets/css/performance.css` and `assets/js/prototype.js`; the standing prototype's `docs/prototype/partner-central/v2/`
  assets (`assets/css/partner-central.css`, `profile/edit.html`, `login.html`, `agent.html`).
- Produces: the standing `v2/performance.html` + `v2/assets/css/performance.css` + `v2/assets/js/performance-prototype.js`
  (prototype-only state switcher, never copied to production); production `templates/performance.html` reading model
  attribute `view` (`PerformanceView` from Task 4: `unavailable`, `retryUrl`, `periods` with `label`/`href`/`current`,
  `emptyPeriod`, `types` with `listingType`/`label`/`active`/`rates` (`label`/`definition`/`value`/`count`) and
  `counts` (`label`/`value`)); production `assets/css/performance.css` in the bundle; the account menu with
  `<a class="user-menu__item" href="/performance" ...>Ma performance</a>` before *Modifier mon profil*,
  `aria-current="page"` when model attribute `accountCurrent` is `"performance"` (existing `"profile"` behaviour kept).

- [ ] **Step 1: Port the standing prototype page and assets.** Copy the approved `performance.html` to
  `docs/prototype/partner-central/v2/performance.html` with its four states (`last-12-months` default, `all-time`,
  `inactive-type`, `no-activity`, `unavailable`) and the account menu; adjust its links to the standing v2 pages
  (`profile/edit.html`, `login.html`, `performance.html`, and the account block to `agent.html` — the own-profile
  page is #709). Copy the approved `assets/css/performance.css` unchanged to `v2/assets/css/performance.css`, and copy
  the approved `assets/js/prototype.js` to `v2/assets/js/performance-prototype.js` so the states stay inspectable;
  update the page's `<link>`/`<script>` paths to the v2 assets. Do not modify or delete any other standing prototype
  file. Add a `#708` row to `v2/README.md` naming *Ma performance*, the side-by-side Location/Vente cards, the
  default 12 months, the four states and that the profile section is #709.
- [ ] **Step 2: Render check the standing page.** Serve `docs/prototype/partner-central/v2/` (for example
  `python3 -m http.server`) and open `performance.html`, `performance.html?period=all`,
  `performance.html?state=inactive-type`, `performance.html?state=no-activity` and
  `performance.html?state=unavailable` at 390, 768 and 1440 px, with JavaScript on and off. Expected: the approved
  design, two cards side by side at every width, no horizontal scroll at 390 px, no console error, default 12 months
  with JavaScript off.
- [ ] **Step 3: Port the production stylesheet.** Copy the approved prototype's product declarations into
  `modules/ndopify-partner-central/src/main/assets/css/performance.css`: the `:root --rounded-none: 0` (DESIGN.md
  `rounded.none`), the `.card` box from the prototype, `.period-nav__list` / `.period-nav a` and its hover/current
  states, `.performance-types`, `.performance-card.card` and its 640 px rule, `.performance-card > * + *`,
  `.performance-card > h2`, `.performance-value`, `.performance-definition`, `.performance-count`,
  `.performance-card .review`. Omit the prototype-only hub rules (`.site-header__side`, `.proto-link`, `.hub-*`,
  `.proto-footer`), and omit `.column--wide` and the mobile `.alert .btn` rule because `home.css` and
  `partner-central.css` already ship them. Add `"performance"` to the `CSS` list in
  `modules/ndopify-partner-central/build-assets.mjs` after `"agent"`. No new hex, size, radius or spacing value.
- [ ] **Step 4: Write the production template.** Create `templates/performance.html` from the approved page with
  `<body data-page="performance">`, `<head th:replace="~{fragments/head :: head('Ma performance — Ndopify Partner
  Central', |Votre performance par type de transaction : Location et Vente.|, false)}">`,
  `<th:block th:replace="~{fragments/site-header :: header(@{/}, true)}">`, `<main id="main" class="page">`,
  `<div class="column column--wide">`, the `<header class="page-intro"><h1>Ma performance</h1></header>`, and only the
  view's selected state server-rendered (no hidden states, no `?state=` switcher, no `prototype.js`,
  `data-screen-state` or hub markup):
  - unavailable: `<div class="alert alert--warning">` with `~{fragments/icon :: warning}`, the sentence
    `Performance indisponible pour le moment. Réessayez plus tard.` and
    `<a class="btn btn--primary" th:href="${view.retryUrl}">Réessayer</a>`, no period nav nor cards;
  - otherwise `<nav class="period-nav" aria-label="Période">` over `view.periods` (`th:text="${p.label}"`,
    `th:href="${p.href}"`, `th:attr="aria-current=${p.current ? 'page' : null}"`);
  - `th:if="${view.emptyPeriod}"`: `<div class="alert alert--info">` with `~{fragments/icon :: info}`, `<p
    class="alert__title">Pas encore d'activité sur cette période</p>` and the line `Les statistiques apparaissent
    après avoir accepté et clos des mandats et réalisé des visites.`;
  - `<div class="performance-types">` with one `<section class="card performance-card" th:each="type :
    ${view.types}" th:id="|performance-${type.listingType}-card|" th:attr="aria-labelledby=|performance-${type.listingType}-title|">`,
    `<h2 th:id="|performance-${type.listingType}-title|" th:text="${type.label}">Location</h2>`, and for an active
    type a `<dl class="review review--reference">`: each rate row with `<dt class="review__term"><span
    th:text="${r.label}">…</span><span class="performance-definition" th:text="${r.definition}">…</span></dt>` and
    `<dd class="review__value"><strong class="performance-value" th:text="${r.value}">…</strong><span
    class="performance-count" th:text="${r.count}">…</span></dd>`, then each count row with `<dt
    class="review__term" th:text="${c.label}">…</dt><dd class="review__value" th:text="${c.value}">…</dd>`; an
    inactive type renders `<p>Aucune activité</p>` instead of the list. Keep the template comment describing the model
    attributes and states.
- [ ] **Step 5: Add the account-menu entry.** In `templates/fragments/user-menu.html` add the *Ma performance* item
  `<a class="user-menu__item" th:href="@{/performance}" th:attr="aria-current=${accountCurrent == 'performance' ? 'page' : null}">Ma performance</a>`
  as the first `.user-menu__item`, before *Modifier mon profil* and the logout form; update the fragment's header
  comment to name `accountCurrent` values `"performance"` and `"profile"`. In `HomeTemplateTest`, change the account
  menu assertion to expect *Ma performance* first (`href="/performance"`) then *Modifier mon profil* (`href="/profile"`)
  and still no `aria-current` on the home page; in `ProfileTemplateTest`, change the `first()` assertion to assert the
  profile link by selector `.user-menu__item[href=/profile]` (and keep its `aria-current` assertion).
- [ ] **Step 6: Run the touched tests and build the bundle.** From `modules/ndopify-partner-central`:
  `mvn -Pfast test -Dtest='HomeTemplateTest,ProfileTemplateTest'`. Expected: PASS. Confirm
  `target/classes/public/assets/dist/app.min.css` contains the ported `.period-nav` and `.performance-types` rules
  after the build.

---

### Task 2: DTO contract

**Files:**
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentPerformancePeriod.kt`
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentPerformance.kt`
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/GetAgentPerformanceResponse.kt`

**Interfaces:**
- Consumes: `com.wutsi.ndopify.listing.dto.ListingType` and `java.time`-free DTO conventions of `ndopify-dto`.
- Produces (exact names and fields; all fields defaulted for Jackson and partial callers):
  - `enum class AgentPerformancePeriod { UNKNOWN, LAST_12_MONTHS, ALL_TIME }`
  - `data class AgentPerformance(val listingType: ListingType = ListingType.UNKNOWN, val answeredOffers: Int = 0, val acceptedOffers: Int = 0, val mandatesTakenOn: Int = 0, val inProgressMandates: Int = 0, val cancelledMandates: Int = 0, val closedMandates: Int = 0, val assignedVisits: Int = 0, val completedVisits: Int = 0)`
  - `data class GetAgentPerformanceResponse(val period: AgentPerformancePeriod = AgentPerformancePeriod.UNKNOWN, val performances: List<AgentPerformance> = emptyList())`

- [ ] **Step 1: Add the period enum** in package `com.wutsi.ndopify.agent.dto`, starting with `UNKNOWN` (the server's
  converters and defensive default), then `LAST_12_MONTHS`, `ALL_TIME`; KDoc says `LAST_12_MONTHS` is the trailing
  12-month start-event cohort and the API's default.
- [ ] **Step 2: Add `AgentPerformance`** in the same package, importing `ListingType`. KDoc each field's meaning and
  invariants: `acceptedOffers <= answeredOffers` (pending excluded), `inProgressMandates + cancelledMandates +
  closedMandates == mandatesTakenOn`, `closedMandates / mandatesTakenOn` is conversion, `cancelledMandates /
  mandatesTakenOn` is cancellation, `completedVisits <= assignedVisits` (every assigned visit counts in the
  denominator), and a type with all counts zero is inactive.
- [ ] **Step 3: Add `GetAgentPerformanceResponse`** with `period` and `performances` (the endpoint returns Location
  `RENTAL` first and Vente `SALE` second, always both rows with zeros when empty).
- [ ] **Step 4: Compile the DTO module.** `mvn -Pfast -pl modules/ndopify-dto -am test-compile`. Expected: BUILD SUCCESS
  (this module has no tests; Task 3's endpoint test covers serialization).

---

### Task 3: Server read model, migration and endpoint

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V43_0__agent-performance-visit-index.sql`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepository.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/dao/VisitRepository.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/service/AgentPerformanceService.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/endpoint/AgentPerformanceEndpoints.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/service/AgentPerformanceServiceTest.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/endpoint/AgentPerformanceEndpointTest.kt`
- Create: `modules/ndopify-server/src/test/resources/db/test/agent/AgentPerformanceEndpointTest.sql`

**Interfaces:**
- Consumes: `AgentPerformancePeriod`, `AgentPerformance`, `GetAgentPerformanceResponse` (Task 2),
  `AgentService.findById(id)` (throws 404 `AGENT_NOT_FOUND`, tenant-filtered), `AssignmentEntity`,
  `MandateEntity`, `VisitEntity`, `ListingEntity`, the injected `Clock`.
- Produces:
  - projection `AgentPerformanceOfferCount { listingType: ListingType; assignmentStatus: AssignmentStatus; mandateStatus: MandateStatus; total: Long }` and `AssignmentRepository.countByAgentIdAndStatusInSince(agentId: Long, statuses: Collection<AssignmentStatus>, from: Date?): List<AgentPerformanceOfferCount>`;
  - projection `AgentPerformanceVisitCount { listingType: ListingType; status: VisitStatus; total: Long }` and `VisitRepository.countByAgentIdSince(agentId: Long, from: Date?): List<AgentPerformanceVisitCount>`;
  - `AgentPerformanceService.get(agentId: Long, period: AgentPerformancePeriod): List<AgentPerformance>`;
  - `GET /v1/agents/{id}/performance?period=LAST_12_MONTHS|ALL_TIME` returning `GetAgentPerformanceResponse`.

- [ ] **Step 1: Add the forward-only index migration.** Create `V43_0__agent-performance-visit-index.sql` containing
  `CREATE INDEX I_VISIT_agent_created ON T_VISIT(tenant_id, agent_id, created_at);` only. It is expand-only and
  compatible with the previous release (DATA-1, DATA-2, DATA-3, DATA-9); no table, column or data change. The query's
  capacity is bounded to one agent's visits in the period by this index (OPS-23).
- [ ] **Step 2: Add the two repository aggregates.** In `AssignmentRepository` add the projection and the JPQL query
  `SELECT m.listingType AS listingType, a.status AS assignmentStatus, m.status AS mandateStatus, COUNT(a) AS total`
  `FROM AssignmentEntity a JOIN a.mandate m` `WHERE a.agentId = :agentId AND a.status IN :statuses AND (:from IS NULL
  OR a.modifiedAt >= :from)` `GROUP BY m.listingType, a.status, m.status`. In `VisitRepository` add the projection and
  the JPQL query `SELECT l.listingType AS listingType, v.status AS status, COUNT(v) AS total` `FROM VisitEntity v
  JOIN ListingEntity l ON l.id = v.listingId` `WHERE v.agentId = :agentId AND (:from IS NULL OR v.createdAt >=
  :from)` `GROUP BY l.listingType, v.status`. Both rely on Hibernate's `@TenantId` filtering of both entities — no
  hand-written tenant predicate (TEN-1, TEN-2). Keep the KDocs stating that `from` null means all time and that
  `modifiedAt` is the answer/acceptance timestamp.
- [ ] **Step 3: Write the failing service and endpoint tests.** Add `AgentPerformanceServiceTest` (plain class,
  mocked repositories and a fixed `Clock`) with `AC4 - the 12-month cutoff is 12 calendar months before the clock and
  all time passes no cutoff`, `AC2 - assignment and mandate rows map to accepted/answered counts and exclusive
  buckets`, `AC3 - every visit status counts in assigned visits and only COMPLETED in completed visits`,
  `unknown listing types are ignored and both types are returned in RENTAL then SALE order with zeros`. Add
  `AgentPerformanceEndpointTest` extending `AuthorizationAwareEndpointIntegrationTest` with
  `@Sql(value = ["/db/test/clean.sql", "/db/test/agent/AgentPerformanceEndpointTest.sql"])` and the SQL fixture:
  tenants 1/2, agents 20 (caller user 11), 30 (same tenant, user 12), 90 (tenant 2); a synthetic mix of RENTAL and
  SALE mandates with assignments (accepted inside/outside 12 months, declined, expired, pending), current mandate
  statuses (`ASSIGNED`, `APPROVED`, `UNDER_OFFER`, `CANCELLED`, `CLOSED`), listings and visits (all statuses inside
  the window, an old completed visit outside it, another agent's and another tenant's rows pointing at the same
  mandate/listing). Name cases `AC2 - assignment and mandate metrics follow their definitions per transaction type`,
  `AC3 - visit metrics count every assigned visit in the denominator`, `AC4 - the 12-month window selects start events
  with current state while all time includes everything`, `both types are returned Location then Vente with zeros for
  an empty type`, `another agent of the same tenant may read the aggregate`, `unknown agent is not found`, `another
  tenant's agent is not found`, `anonymous is unauthorized`, `unknown period is a bad request`, and `last 12 months is
  the default`. Use SQL dates relative to `UTC_TIMESTAMP()` (`DATE_SUB(UTC_TIMESTAMP(), INTERVAL 13 MONTH)` for
  outside-window rows) so the fixtures stay true over time. Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AgentPerformanceServiceTest,AgentPerformanceEndpointTest'`
  and report the red failures before Step 4 (server tests need the local MySQL and GreenMail).
- [ ] **Step 4: Implement the service and endpoint.**
  - `AgentPerformanceService`: compute `from = if (period == ALL_TIME) null else Date.from(ZonedDateTime.ofInstant(clock.instant(), ZoneOffset.UTC).minusMonths(12).toInstant())`; query assignments with `statuses = listOf(ACCEPTED, DECLINED, EXPIRED)` and visits with the same `from`; map rows into two `AgentPerformance` accumulators keyed only by `ListingType.RENTAL` and `ListingType.SALE` (ignore any other type). For every assignment row add `total` to `answeredOffers`; for `ACCEPTED` rows also add to `acceptedOffers` and `mandatesTakenOn`, and add to `closedMandates` (`mandateStatus == CLOSED`), `cancelledMandates` (`CANCELLED`) or `inProgressMandates` (anything else). For every visit row add to `assignedVisits`, and add to `completedVisits` when `status == COMPLETED`. Return `listOf(rental, sale)` in that order. KDoc lists the definitions, cohort rules, zero semantics and unknown-type rule in one place.
  - `AgentPerformanceEndpoints` in `stats.server.endpoint` (`@RestController @RequestMapping("/v1/agents")`): `@GetMapping("/{id}/performance")` with `@PathVariable id: Long` and `@RequestParam(required = false) period: AgentPerformancePeriod?`; null means `LAST_12_MONTHS`, `UNKNOWN` throws `BadRequestException(Error(code = ErrorCode.HTTP_INVALID_PARAMETER, parameter = Parameter(name = "period", type = ParameterType.PARAMETER_TYPE_QUERY)))` (Spring's enum conversion refusal already reaches `ControllerErrorHandler` as `HTTP_INVALID_PARAMETER`); then `agentService.findById(id)` for the 404 `AGENT_NOT_FOUND` check, then `GetAgentPerformanceResponse(period, service.get(id, period))`. KDoc documents the error order 401 `AUTH_UNAUTHORIZED` → 400 `HTTP_INVALID_PARAMETER` → 404 `AGENT_NOT_FOUND`, the tenant-scoped read and that any authenticated caller of the tenant may read the aggregate (PRD-003 §7 peer view).
- [ ] **Step 5: Green.** Rerun
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AgentPerformanceServiceTest,AgentPerformanceEndpointTest'`;
  expected PASS. Confirm the migration ran on the clean database and the fresh-checkout migration history is unchanged
  (V42_0 untouched).

---

### Task 4: Partner Central client, view rules, controller and rendered page

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAgentClient.kt`
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceRules.kt`
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceView.kt`
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViews.kt`
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceController.kt`
- Test: modify `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAgentClientTest.kt`
- Test: create `PerformanceRulesTest.kt`, `PerformanceViewFixtures.kt`, `PerformanceViewsTest.kt`,
  `PerformanceControllerTest.kt`, `PerformanceTemplateTest.kt` under
  `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/`

**Interfaces:**
- Consumes: `AgentPerformance`, `AgentPerformancePeriod`, `GetAgentPerformanceResponse` (Task 2),
  `GET /v1/agents/{id}/performance` (Task 3), `CurrentAgent`, `TenantContext`, `TenantFormatter`, `ProfileRules.header`,
  `fragments/head`, `fragments/site-header`, `fragments/icon`, and the `view` model contract of Task 1's template.
- Produces:
  - `NdAgentClient.performance(agentId: Long, period: AgentPerformancePeriod): GetAgentPerformanceResponse` (GET `/v1/agents/{id}/performance?period=<enum name>`; `RestClientException` propagates).
  - `PerformanceRules`: `period(value: String?): AgentPerformancePeriod` (`"all"` → `ALL_TIME`, else including `"12m"`/null/unknown → `LAST_12_MONTHS`), `url(period): String` (`/performance` or `/performance?period=all`), `percent(numerator: Int, denominator: Int): Int?` (null at denominator 0, half-up via `BigDecimal`), `rate(numerator, denominator, formatter): String` (`"78\u00A0%"` via `formatter.count`, or `"—"` at 0 denominator), `fraction(numerator, denominator, formatter): String` (`"7 sur 9"` via `formatter.count`), `active(performance): Boolean` (answeredOffers, mandatesTakenOn or assignedVisits > 0).
  - `PerformanceView` data classes: `PerformancePeriodLinkView(label, href, current)`, `PerformanceRateView(label, definition, value, count)`, `PerformanceCountView(label, value)`, `PerformanceTypeView(listingType, label, active, rates, counts)`, `PerformanceView(period, periods, types, emptyPeriod, unavailable, retryUrl)`.
  - `PerformanceViews.of(performances: List<AgentPerformance>?, period: AgentPerformancePeriod, formatter: TenantFormatter): PerformanceView` — null builds the unavailable view (no periods/cards, `retryUrl = PerformanceRules.url(period)`); otherwise maps fixed `RENTAL` then `SALE` (filling a missing row with zeros), builds the two period links with Labels *12 derniers mois* (`/performance`, current on 12m) then *Tout le temps* (`/performance?period=all`, current on all), each active type's four rate rows with exact labels/definitions (*Taux d'acceptation* / *Acceptées sur offres répondues*; *Taux de conversion* / *Clôturés sur mandats pris en charge*; *Taux d'annulation* / *Annulés sur mandats pris en charge*; *Taux de visite réalisée* / *Visites réalisées sur visites attribuées*), and five count rows (*Mandats pris en charge*, *En cours*, *Annulés*, *Clôturés*, *Visites réalisées*); `emptyPeriod = types.none { it.active }`.
  - `PerformanceController`: `@GetMapping("/performance") fun show(@RequestParam(required = false) period: String?, model: Model): String` returning view `"performance"`; gets the agent from `CurrentAgent` (null → `SignInRequiredException`), calls `ProfileRules.header(agent, model)` and sets `accountCurrent = "performance"`, resolves the tenant/formatter on the request thread, catches `RestClientException` around `agentClient.performance(agent.id, requested)` (logs agent id and message only), and puts `view` in the model. `SecurityConfiguration` needs no rule: `/performance` is authenticated by the existing `anyRequest().authenticated()`.

- [ ] **Step 1: Write the failing tests.** Add to `NdAgentClientTest` a `performance` case expecting
  `GET http://localhost:8080/v1/agents/30/performance?period=ALL_TIME` and parsing `GetAgentPerformanceResponse`
  (plus a server-error case propagating). Add `PerformanceRulesTest` (`AC4 - ?period=all selects all time while
  default, 12m and unknown select 12 months`; rate half-up and zero denominator; fraction and active rules). Add
  `PerformanceViewFixtures` (synthetic Serge prototype sample: 12m RENTAL answered 9 accepted 7 took on 7 = 2 + 1 + 4,
  assigned 15 completed 11; 12m SALE answered 6 accepted 5 took on 5 = 2 + 1 + 2, assigned 6 completed 4; all-time
  rows; an empty type; a visits-only active type with zero offer denominators) and `PerformanceViewsTest`
  (`AC5 - active Location and Vente cards carry the exact labels, definitions, rates and counts`, `AC6 - inactive type
  and empty period are marked`, `AC7 - null performances build the unavailable view with the period retry URL`, zero
  denominator `—`/`0 sur 0`, fixed order and missing type filled with zeros). Add `PerformanceControllerTest`
  (MockMvc standalone + `HttpClientErrorHandler`, `ProfileFixtures.mockLocations` for `tenantContext`, mocked
  `CurrentAgent`/`NdAgentClient`): default calls `performance(20, LAST_12_MONTHS)`, `?period=all` calls `ALL_TIME`,
  `?period=12m`/unknown calls `LAST_12_MONTHS`, sets `accountCurrent`/header attrs; `RestClientException` yields
  `unavailable=true` with status 200; `CurrentAgent.get()` null redirects `/login`; `AC8 - a non-agent signs in and the
  page reads only the signed-in agent`. Add `PerformanceTemplateTest` (real Thymeleaf engine + Jsoup, like
  `AgentProfileTemplateTest`/`ProfileTemplateTest`): `AC1 - the account menu opens Ma performance with the period
  links and default`, `AC5 - active Location and Vente cards show rates, definitions and counts`, `AC6 - inactive type
  and empty period render Aucune activité`, `AC7 - a failed read shows the unavailable state with a retry`, plus the
  all-time and zero-denominator renders and the exact French copy/nbsp `%`/`aria-current`/side-by-side `.performance-types`
  assertions. Run the touched tests red first
  (`mvn -Pfast test -Dtest='NdAgentClientTest,PerformanceRulesTest,PerformanceViewsTest,PerformanceControllerTest,PerformanceTemplateTest'`
  from `modules/ndopify-partner-central`) and report the failures.
- [ ] **Step 2: Implement the client method.** In `NdAgentClient` add `performance(agentId: Long, period:
  AgentPerformancePeriod): GetAgentPerformanceResponse` calling
  `GET /v1/agents/{id}/performance?period=...` through the shared `RestClient` and returning `.body<GetAgentPerformanceResponse>()
  ?: GetAgentPerformanceResponse()`; KDoc says errors propagate to the controller's unavailable fallback.
- [ ] **Step 3: Implement the rules and views.** Write `PerformanceRules` and `PerformanceViews` in
  `ui/performance` exactly as the Interfaces define, with no HTTP or template dependency in the rules. Copy the French
  labels/definitions verbatim from the approved prototype; format with `TenantFormatter.count` and join `%` with
  `\u00A0` (and counts as `N sur M`). Keep every rule in the rules/views, never in the template.
- [ ] **Step 4: Implement the controller and wire the template.** Write `PerformanceController` with the exact
  dependency constructor and model attributes (`view`, `accountCurrent`, header attributes); `PerformanceViews.of`
  receives the response's `performances`. Make the Task 1 template render the unavailable, active, inactive-type and
  no-activity states from this model; check that the rendered HTML has one `h1`, both card headings in order and no
  hidden prototype states. Run the touched tests green.
- [ ] **Step 5: Full module verification.** From `modules/ndopify-partner-central` run `mvn verify` (ktlint, whole
  test suite, coverage gate, page-script tests). Expected: BUILD SUCCESS.

---

### Task 5: Final verification and audits

**Files:** none new; a review sweep.

- [ ] **Step 1: Full reactor verification.** From the repository root run `mvn verify -Dheadless=true`. Expected:
  BUILD SUCCESS — the DTO compiles, the server endpoint/service/repository tests pass against MySQL and GreenMail, both
  modules' ktlint/coverage/page-script gates pass. Report any environment gap honestly (do not work around it).
- [ ] **Step 2: Audit the prototype and production boundary.** Run
  `grep -rn "prototype.js\|data-screen-state\|?state=" modules/ndopify-partner-central/src/main/resources/templates/performance.html modules/ndopify-partner-central/src/main/assets` and confirm it prints nothing; the production
  page has no `?state` switcher, hub CSS or prototype script. Confirm `performance.css` adds no hex, arbitrary size,
  radius or spacing value beyond DESIGN.md's `rounded.none` (grep `#[0-9a-fA-F]` and inspect every `px`).
- [ ] **Step 3: Audit the read path and scope.** Run
  `grep -rn "performance" modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto` and confirm no
  customer identity, mandate id/list detail or second endpoint was added; confirm `docs/prd/003-agent-metrics/README.md`
  and the PRD index are unmodified and `git status --porcelain` names only files this plan names. Confirm the new
  endpoint has tests for anonymous 401, unknown/other-tenant 404, same-tenant peer read and tenant-filtered counts
  (Review Focus 2, 4, 5).
- [ ] **Step 4: Commit.** `git add` only the changed files above (never `git add -A`), commit with the story trailer
  `Refs #708`; the developer's PR carries the usual attribution and verification report.

---

## Self-review

- **Spec coverage:** AC1 → Task 1 (account menu, template/period links) and Task 4 (`AC1` template/controller tests);
  AC2 → Task 2/3 (`AgentPerformanceServiceTest`/`AgentPerformanceEndpointTest` AC2); AC3 → Task 3 AC3 tests; AC4 →
  Task 2/3/4 cutoff, default and all-time tests; AC5 → Task 1 port + Task 4 `PerformanceViewsTest`/`PerformanceTemplateTest`
  AC5; AC6 → Task 4 AC6 view/template tests and Task 1 inactive/no-activity markup; AC7 → Task 4 AC7 controller/template
  tests; AC8 → Task 3 endpoint access/isolation tests and Task 4 controller/template AC8. Every criterion has an
  `AC<n>` test and a QA entry below.
- **Placeholders:** none — file paths, DTO names, query grouping, labels/definitions, period URLs and error codes are
  named. The only judgement for the developer is the JPQL nullable `from` guard, covered by the all-time test.
- **Type consistency:** `AgentPerformancePeriod` (`UNKNOWN`, `LAST_12_MONTHS`, `ALL_TIME`) is shared by DTO, server,
  endpoint query parameter and Partner Central; counts are `Int` in DTOs, `Long` in JPQL projections; `PerformanceView`
  field names match Task 1's template bindings.

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so no runner runs on TEST: the metric definitions
(AC2–AC4) are covered by the server's endpoint tests, and the page and access checks (AC1, AC5–AC8) are manual, with
the reason no runner checks them. Run the manual checks on TEST after the deployment with a signed-in agent; the
approved prototype path is given for the screen checks.

```yaml
- ac: AC1
  type: manual
  title: The account menu opens Ma performance with 12 months selected by default
  expect:
    - On a signed-in page, the account menu shows Ma performance before Modifier mon profil and Déconnexion, linking to /performance.
    - /performance shows the h1 Ma performance and the period links 12 derniers mois then Tout le temps, with 12 derniers mois marked aria-current page.
    - /performance?period=all marks Tout le temps as current; /performance?period=12m shows the 12-month view; with JavaScript disabled the content and links still render.
  note: no runner on — the profile configures no qa.ui; needs a signed-in browser, the account menu and JavaScript disabled.
  prototype: docs/prd/003-agent-metrics/prototype/performance.html

- ac: AC2
  type: covered
  title: Assignment and mandate metrics follow their definitions per transaction type
  note: the server's endpoint test counts real MySQL rows for answered, accepted, took-on, in-progress, cancelled and closed; no deployed configuration or gateway changes the arithmetic.

- ac: AC3
  type: covered
  title: Visit metrics count every assigned visit in the denominator
  note: the server's endpoint test counts real MySQL rows for every visit status and both listing types; no deployed configuration or gateway changes the arithmetic.

- ac: AC4
  type: covered
  title: The 12-month window selects start events with current state; all time includes everything
  note: the server's service and endpoint tests pin the cutoff, start-event cohort and current-state buckets; no deployed configuration or gateway changes the arithmetic.

- ac: AC5
  type: manual
  title: Ma performance shows Location and Vente side by side with rates, counts and definitions
  expect:
    - The Location and Vente cards sit side by side at 390, 768 and 1440 px with no horizontal scroll.
    - Each active card shows Taux d'acceptation (Acceptées sur offres répondues, with its N sur N count), Taux de conversion (Clôturés sur mandats pris en charge), Taux d'annulation (Annulés sur mandats pris en charge), Taux de visite réalisée (Visites réalisées sur visites attribuées), then Mandats pris en charge, En cours, Annulés, Clôturés and Visites réalisées.
    - Every rate shows its whole percentage rounded half-up with a no-break space before %, its definition and its counts; a zero denominator reads — with 0 sur 0.
  note: no runner on — the profile configures no qa.ui; needs a signed-in agent with activity in both types and a browser at the three widths.
  prototype: docs/prd/003-agent-metrics/prototype/performance.html

- ac: AC6
  type: manual
  title: Inactive type and empty period show Aucune activité
  expect:
    - When one type has no activity in the period, its card keeps its place beside the other and reads Aucune activité, never 0 %.
    - When neither type has activity in the period, an info alert reads Pas encore d'activité sur cette période and Les statistiques apparaissent après avoir accepté et clos des mandats et réalisé des visites., and both cards read Aucune activité.
    - The selected period keeps aria-current page and both period links remain usable in both states.
  note: no runner on — the profile configures no qa.ui; needs an agent with one inactive type and one with no activity in 12 months.
  prototype: docs/prd/003-agent-metrics/prototype/performance.html

- ac: AC7
  type: manual
  title: A failed performance read shows the unavailable message with Réessayer
  expect:
    - When the performance read fails on /performance, the page still renders its header and account menu and shows Performance indisponible pour le moment. Réessayez plus tard. with a Réessayer link.
    - The Réessayer link returns to the same period, /performance for 12 months and /performance?period=all for all time.
    - No stack trace, internal message or server response body is shown.
  note: no runner on — the profile configures no qa.ui; needs the performance read forced to fail or the server stopped during a browser check.
  prototype: docs/prd/003-agent-metrics/prototype/performance.html

- ac: AC8
  type: manual
  title: Ma performance is authenticated and tenant-scoped to the signed-in agent
  expect:
    - Opening /performance signed out redirects to sign-in.
    - A signed-in agent sees only their own performance; no query or path parameter changes which agent the page shows.
    - A direct GET /v1/agents/<unknown-or-other-tenant-id>/performance with a valid token returns 404 AGENT_NOT_FOUND; without a token it returns 401.
  note: no runner on — the profile configures no qa.api; needs a browser session and a curl call with an agent token.
```
