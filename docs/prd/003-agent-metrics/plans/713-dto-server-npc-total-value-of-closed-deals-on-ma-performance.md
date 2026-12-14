# Total Value of Closed Deals on Ma Performance (#713) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #713 · **Epic:** #707 (PRD-003) · **Blocked by:** #712

**Goal:** Each active Location and Vente card on *Ma performance* shows the total value of the signed-in agent's
closed deals for the selected period (`Total des locations` / `Total des ventes` after `Clôturés`, tenant-formatted
short money, bold, never wrapping), including the formatted zero `0 FCFA` for an active type with no closed mandate,
backed by one additive optional `closedDealsValue` field on the agent stats API.

**Architecture:** `ndopify-dto` adds `closedDealsValue: Long? = null` to `AgentStats`; `ndopify-server` sums
`MandateEntity.finalPrice` in the existing accepted-assignment query projection (same `CLOSED` bucket, tenant filter
and start-event cohort as *Clôturés*) and returns the raw per-type sum; `ndopify-partner-central` formats it through
`TenantFormatter.compactMoney` and inserts the approved total row after `Clôturés` in the *Ma performance* view
model and template, reusing the approved `.performance-total` rule. The standing prototype
`docs/prototype/partner-central/v2/` records the ported delta. No migration, no new endpoint, no profile change.

**Tech Stack:** Kotlin, Spring Boot (REST API + Thymeleaf BFF), JPA/Hibernate multi-tenancy, MySQL/Flyway,
`kotlin.test` with `mockito-kotlin`, `MockMvc` standalone with a real Thymeleaf engine and Jsoup,
`MockRestServiceServer`, Maven.

**Spec:** story https://github.com/wutsi/ndopify-mono/issues/713 — its enriched body (acceptance criteria AC1–AC5)
is the design artifact. `UI: yes` comes from PRD-003
([`README.md`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/003-agent-metrics/README.md), status `ready`,
Prototype column set). The approved prototype is
[`docs/prd/003-agent-metrics/prototype/performance.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/003-agent-metrics/prototype/performance.html),
its [`README.md`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/003-agent-metrics/prototype/README.md),
[`index.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/003-agent-metrics/prototype/index.html) and
[`assets/css/performance.css`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/003-agent-metrics/prototype/assets/css/performance.css):
the totals delta (`0b8fc4a`) plus the approved `?state=zero-closed` delta. Every criterion maps to a shown page/state
(`AC1` active cards on `last-12-months`, `all-time` and `inactive-type`; `AC2` the two periods; `AC3` `inactive-type`,
`zero-closed`, `no-activity`, `unavailable` and `agent.html`/`agent-own.html` unchanged; `AC4` no screen change;
`AC5` no-JavaScript default render and the unchanged profile). Port the approved screens; do not redesign them. The
prototype's `?state=` switcher and `prototype.js` are review-only and never reach production.
Prerequisite plan: [`712-dto-server-npc-rename-agent-performance-to-agent-stats.md`](712-dto-server-npc-rename-agent-performance-to-agent-stats.md)
(this plan uses the merged #712 names `AgentStats`, `AgentStatsPeriod`, `GetAgentStatsResponse`, `AgentStatsService`,
`AgentStatsEndpoints`, `AgentStatsOfferCount`, `NdAgentClient.stats`, `AgentStatsEndpointTest.sql`, etc.).

## Global Constraints

- **Scope (SOC-1, SOC-3, SOC-4, YAGNI-1, YAGNI-2):** only `ndopify-dto`
  (`com.wutsi.ndopify.agent.dto.AgentStats`), `ndopify-server` (`mandate.server.dao.AssignmentRepository`,
  `stats.server.service.AgentStatsService`, their tests and the `AgentStatsEndpointTest` fixture) and
  `ndopify-partner-central` (`ui/performance` copy/rules/views, `templates/performance.html`,
  `src/main/assets/css/performance.css`, the `ui/agent` tests, and their tests) and the standing prototype
  `docs/prototype/partner-central/v2/` (`performance.html`, `README.md`). No `ndopify-web-core`, `ndopify-esignature`,
  `ndopify-web`, `ndopify-cli`, `pom.xml`, `docs/prd/README.md`, PRD `README.md` (its §9 delta row is already on the
  default branch from the analyst), migration, table, stored field, new endpoint, profile template/CSS/JS,
  `/v1/agents/{id}/performance` alias change or new route.
- **One definition of the total (DRY-1, DRY-2, DRY-4, KISS-1, KISS-5):** the server computes the raw sum of
  `MandateEntity.finalPrice` over the agent's `ACCEPTED` assignment offers whose mandate is `CLOSED`, grouped by the
  mandate's `listingType`, using the same `(:from IS NULL OR a.modifiedAt >= :from)` cohort and Hibernate tenant
  filter as the *Clôturés* count. `LAST_12_MONTHS` sums only closed mandates took on within the trailing 12 calendar
  months (UTC, inclusive); `ALL_TIME` sums every closed mandate of the type. Declined/expired assignments, cancelled or
  in-progress mandates, another agent, another tenant and unknown listing types never contribute. A closed mandate
  with a legacy `null` `finalPrice` stays in the count and contributes 0. An active type with no closed mandate gets
  `0`; the server never returns `null` for a type it answered.
- **Additive wire contract (API-1, API-2, API-3, API-4, API-5, DATA-1, DATA-2, DATA-3):**
  `AgentStats.closedDealsValue: Long? = null` is the only DTO change, appended after the existing fields; existing
  JSON keys, `period`/`performances`, `AgentStatsPeriod` values, status codes and error order (401 →
  400 → 404) are unchanged. The server always populates `closedDealsValue` (raw `Long`, `0` when empty), and the
  deprecated `/performance` alias shares the same response method and payload. `null` means only "an older server
  omitted the field": a new reader facing that omission omits the total row rather than showing a false `0 FCFA`. No
  Flyway migration, column, entity field or schema change.
- **Access and tenancy (AUTH-1, AUTH-2, AUTH-3, AUTH-4, AUTH-7, TEN-1, TEN-2, TEN-6):** no new route or public
  path; the existing authentication, `AgentService.findById` 404 and Hibernate `@TenantId` filtering stay in force;
  `/performance` keeps taking the agent only from `CurrentAgent`; aggregate value only, no customer identity,
  contact, document, per-mandate detail or currency conversion.
- **Presentation and UI (WEB-1, WEB-2, WEB-3, WEB-5, DS-1, DS-2, DS-3, DS-5, A11Y-1, A11Y-4):** the total is
  formatted only through `TenantFormatter.compactMoney` (tenant currency, French decimal comma, non-breaking space;
  e.g. `18M\u00A0FCFA`, `1,2M\u00A0FCFA`, `0\u00A0FCFA`) — never a hard-coded `FCFA`, separator or pattern. Port
  the approved prototype's markup, order and copy: `Total des locations` / `Total des ventes` after `Clôturés` and
  before `Visites réalisées`, `<dd class="review__value performance-total">`, `.performance-total` = bold `700`,
  `--color-fg`, `white-space: nowrap`. Inactive and empty-period cards render no total row; `zero-closed` shows
  `0 FCFA` with zero-denominator rates still `—` / `0 sur 0`; unavailable keeps its warning and *Réessayer*; the page
  works server-rendered without JavaScript, at 390/768/1440 px with no horizontal overflow. The compact *Performance*
  section on `/agent?id=<id>` (`templates/agent.html`) and `AgentStatsSummaryViews` are untouched and show no total.
  Hidden prototype state (`?state=`, `data-screen-state`, `prototype.js`) never appears in production.
- **Privacy and operations (PRIV-2, PRIV-6, PRIV-13, PRIV-19, OPS-1, OPS-4, OPS-18, BIND-1):** aggregate money and
  counts only; fixtures and prototype samples synthetic; no new log of personal data or server body; the existing
  bounded `RestClient` and unavailable fallback are reused; a failed read still degrades `/performance` to its
  unavailable view and leaves the profile intact.
- **Tests (TDD-2, TDD-3, TDD-8):** every acceptance criterion has at least one test named `AC<n> - …` at its level:
  DTO compile covered by server/client tests, server service + endpoint integration tests through `/v1/agents/{id}/stats`
  and its `/performance` alias against MySQL, unit tests for `PerformanceRules`/`PerformanceViews`, real
  Thymeleaf/Jsoup template tests for `performance.html` and `agent.html`, and `MockRestServiceServer` client tests
  for the JSON field present/omitted. `kotlin.test` assertions and `mockito-kotlin` only; no JUnit assertions and no
  private-internals assertions.
- **Docs (DOC-2, DOC-3):** KDoc on the DTO field, projection, service, rules and view classes states the sum scope,
  cohort, null-legacy and omitted-field rules; the template comment describes the new total row; no `AGENTS.md` or
  module-instruction narration.
- **Verification:** DTO `mvn -Pfast -pl modules/ndopify-dto -am test-compile`; server
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AgentStatsServiceTest,AgentStatsEndpointTest'` (needs local
  MySQL root/no password and GreenMail on 3025); Partner Central
  `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='NdAgentClientTest,PerformanceRulesTest,PerformanceViewsTest,PerformanceControllerTest,PerformanceTemplateTest,AgentStatsSummaryViewsTest,AgentProfileTemplateTest,AgentProfileControllerTest'`;
  full reactor `mvn verify -Dheadless=true`. Format with `mvn -pl <module> antrun:run@ktlint-format`.

## Review Focus

1. **Wrong sum scope, double count or stale state.** The JPQL must keep the exact accepted+closed row set and the
   same start-event cohort as *Clôturés*: declined/expired offers, cancelled/in-progress/under-offer mandates,
   unknown listing types, another agent and another tenant contribute nothing; a closed mandate with a `null`
   `finalPrice` counts as closed but adds 0; `closedDealsValue` and `closedMandates` must agree for every type and
   period. Pinned by `AgentStatsServiceTest` and `AgentStatsEndpointTest` AC1/AC2/AC3.
2. **A false zero across a rolling deployment.** Server and web app deploy separately: the server always sends `0`
   for an empty set, an older server omits the key, and the new page must omit the total row (never render
   `0 FCFA`) when the field is absent. The field is nullable at the DTO boundary and the view checks null separately
   from zero. Pinned by `AgentStatsServiceTest` zero case, `AgentStatsEndpointTest` AC4/AC3, `NdAgentClientTest` AC4
   and `PerformanceViewsTest`/`PerformanceTemplateTest` AC4.
3. **Money formatting drift or a styling deviation.** All values go through `TenantFormatter.compactMoney` with the
   tenant's locale/currency and non-breaking space; zero renders `0 FCFA`, not `—` or an empty cell; the label is
   `Total des locations` / `Total des ventes`, placed after `Clôturés` and before `Visites réalisées`, styled only
   by the approved `.performance-total` rule (bold `700`, `--color-fg`, nowrap). No hard-coded `FCFA`, no template
   formatting logic, no new CSS token or component. Pinned by `PerformanceRulesTest`/`PerformanceViewsTest` AC1/AC3
   and `PerformanceTemplateTest` AC1.
4. **Prototype port drift or scope creep into the profile.** The *Ma performance* template must match the approved
   states (`last-12-months`, `all-time`, `inactive-type`, `zero-closed`, `no-activity`, `unavailable`), with
   zero-denominator dashes preserved, no total row on inactive/empty cards, no hidden prototype state or
   `prototype.js`, and the same rendered DOM at all widths with no JS. The compact *Performance* section on
   `/agent?id=<id>` stays byte-for-byte behaviourally unchanged (no total, no extra rows). The standing v2
   prototype records the port. Pinned by template/agent tests AC3/AC5 and Task 3 audits.
5. **Contract, alias or isolation drift hidden under the additive field.** Existing JSON keys, counts, status
   codes, error order (401 → 400 → 404), tenant isolation and access rules stay unchanged; `/performance` alias
   returns the same payload including `closedDealsValue`; no migration, new endpoint, column or public path is
   added; the page still reads only the signed-in agent. Pinned by the existing endpoint tests plus the new
   `AgentStatsEndpointTest` AC4 raw-JSON/alias assertions and the Task 3 scope audit.

---

### Task 1: Port the approved prototype delta and add `closedDealsValue` to the AgentStats contract

Port the approved totals + `zero-closed` delta into the standing prototype and the production presentation, add the
one additive DTO field and make *Ma performance* render the total with null-omission. This story's UI step does not
redesign the approved prototype.

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentStats.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceCopy.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceRules.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/performance.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/performance.css`
- Modify: `docs/prototype/partner-central/v2/performance.html`
- Modify: `docs/prototype/partner-central/v2/README.md`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViewFixtures.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceRulesTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAgentClientTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileTemplateTest.kt`
  (and `AgentStatsSummaryViewsTest.kt` if the profile summary test lacks the no-total pin)

**Interfaces:**
- Consumes: the #712 names `AgentStats`, `AgentStatsPeriod`, `GetAgentStatsResponse`, `NdAgentClient.stats`,
  `PerformanceCopy`, `PerformanceRules`, `PerformanceView`, `PerformanceViews`, `TenantFormatter.compactMoney`,
  `templates/performance.html`, `fragments/performance-states.html`, and the approved prototype markup/CSS.
- Produces:
  - `AgentStats.closedDealsValue: Long? = null` (last constructor parameter; KDoc: raw sum of `finalPrice` over
    this type's closed mandates in the period; `0` when the sum is zero or the type is inactive; `null` only when
    an older server omits the field; additive wire key `closedDealsValue`, existing fields untouched).
  - `PerformanceCopy.TOTAL_RENTAL = "Total des locations"`, `PerformanceCopy.TOTAL_SALE = "Total des ventes"`,
    `PerformanceCopy.totalLabel(type: ListingType): String` (`RENTAL` → `TOTAL_RENTAL`, `SALE` → `TOTAL_SALE`,
    other → `type.name`, never reached by the two-row view).
  - `PerformanceRules.total(value: Long?, formatter: TenantFormatter): String?` — `null` returns `null`; otherwise
    `formatter.compactMoney(value)` (0 → `0\u00A0FCFA`, locale currency/decimal separator/nbsp preserved).
  - `PerformanceCountView(label: String, value: String, total: Boolean = false)`; `PerformanceViews.counts`
    inserts `PerformanceCountView(PerformanceCopy.totalLabel(performance.listingType),
    PerformanceRules.total(performance.closedDealsValue, formatter)!!, total = true)` after `CLOSED` and before
    `COMPLETED_VISITS` only when `closedDealsValue != null` (inactive types still get empty lists).
  - Template `templates/performance.html`: each count `<dd class="review__value"
    th:classappend="${c.total} ? 'performance-total' : null" th:text="${c.value}">…</dd>`; the template comment
    names the total row. `src/main/assets/css/performance.css` adds the approved rule:
    `.performance-total { color: var(--color-fg); font-weight: 700; white-space: nowrap; }`.
  - Standing prototype `docs/prototype/partner-central/v2/performance.html`: add the approved
    `data-screen-state="zero-closed"` block copied from the PRD prototype (same labels, copy, `0\u00A0FCFA` total
    row after `Clôturés`, `—` / `0 sur 0` rates, inactive Vente, no total) and update its comment's state list;
    totals rows/CSS are already present from `0b8fc4a`. Add one row to `docs/prototype/partner-central/v2/README.md`
    recording the #713 port (totals row after *Clôturés* + `?state=zero-closed` `0 FCFA`).

- [ ] **Step 1: Port the approved screens into the standing prototype and the production presentation.** Copy the
  approved `zero-closed` state block from
  `docs/prd/003-agent-metrics/prototype/performance.html` into
  `docs/prototype/partner-central/v2/performance.html` unchanged in structure/copy (no new CSS; `.performance-total`
  is already in `v2/assets/css/performance.css`); update its state comment and add the `#713` entry to
  `docs/prototype/partner-central/v2/README.md` in the same style as the `#708`/`#709` rows. In
  `modules/ndopify-partner-central/src/main/assets/css/performance.css` add the exact `.performance-total` rule from
  the approved prototype CSS. Update `templates/performance.html` (counts loop class append + comment) as in
  **Interfaces**. Do not touch `templates/agent.html`, `agent-own.html` or any other prototype page.
- [ ] **Step 2: Add the additive DTO field.** In `AgentStats.kt` append `val closedDealsValue: Long? = null` after
  `completedVisits` with its KDoc (sum scope, `0` vs omitted `null`). Do not rename, reorder or remove any existing
  DTO field/default. Run `mvn -Pfast -pl modules/ndopify-dto -am test-compile`; expected BUILD SUCCESS.
- [ ] **Step 3: Write the failing Partner Central tests.** Update `PerformanceViewFixtures` to give the approved
  sample totals: `RENTAL_12M` `closedDealsValue = 18_000_000L`, `SALE_12M = 125_000_000L`, `RENTAL_ALL_TIME =
  27_000_000L`, `SALE_ALL_TIME = 125_000_000L`, `VISITS_ONLY = 0L`, `ZERO_RENTAL`/`ZERO_SALE = 0L` (named
  arguments). Add/update:
  - `PerformanceRulesTest`: `AC1 - closedDealsValue formats as short tenant money and is omitted when null`:
    `PerformanceRules.total(18_000_000L, FORMATTER) == "18M\u00A0FCFA"`,
    `1_200_000L == "1,2M\u00A0FCFA"`, `0L == "0\u00A0FCFA"`, `null == null`.
  - `PerformanceViewsTest`: update the existing exact counts expectations to include the total row after
    `Clôturés`; add `AC1 - each active card carries the tenant-formatted total after Clôturés` (Location
    `PerformanceCountView("Total des locations", "18M\u00A0FCFA", true)`, Vente
    `PerformanceCountView("Total des ventes", "125M\u00A0FCFA", true)`, positioned after `Clôturés` and before
    `Visites réalisées`), `AC2 - the total changes with the selected period and follows the closed count`
    (12-month 18M/125M vs all-time 27M/125M with their `Clôturés` values 4/2 vs 6/2), `AC3 - zero closed shows the
    formatted zero total while an inactive type omits it` (`VISITS_ONLY + ZERO_SALE`: active Location has
    `Total des locations` `"0\u00A0FCFA"` and rates `—`/`0 sur 0`; inactive Vente has empty counts, no total),
    and `AC4 - an omitted closedDealsValue omits the total row instead of a false zero`
    (`RENTAL_12M.copy(closedDealsValue = null)`: no `PerformanceCountView.total == true` and no `0\u00A0FCFA`).
  - `PerformanceTemplateTest`: update existing count-row counts/labels/values to include the new six-row list;
    add `AC1 - active cards show the bold tenant-formatted total after Clôturés` (assert the `dd.performance-total`
    texts `18M\u00A0FCFA` / `125M\u00A0FCFA` and the term order `Clôturés`, `Total des locations`/`Total des
    ventes`, `Visites réalisées`), `AC2 - switching to all time recomputes the totals with the closed counts`
    (`/performance?period=all` shows `27M\u00A0FCFA` / `125M\u00A0FCFA` and counts 6/2 vs default 4/2),
    `AC3 - zero closed shows 0 FCFA while inactive shows no total` (VISITS_ONLY + ZERO_SALE: Location total
    `0\u00A0FCFA`, three dash rates with `0 sur 0`; Vente `Aucune activité` with no `Total des` text), `AC4 - an
    older server omitting closedDealsValue shows no total row or false zero` (no `.performance-total`, no
    `Total des`, rates and counts still present), and `AC5 - the default render is complete without JavaScript
    and carries no prototype state` (existing no-`prototype.js`/no-`?state=` assertions plus the total present as
    text). Keep the existing unavailable and empty-period assertions passing.
  - `NdAgentClientTest`: `AC4 - stats parses closedDealsValue and treats an omitted field as null` — mock a
    `GET /v1/agents/30/stats?period=LAST_12_MONTHS` JSON body containing `"closedDealsValue":55000000` and assert
    it parses to `55000000L`; a second response omitting the key parses to `null` (no false zero).
  - `AgentProfileTemplateTest` (and `AgentStatsSummaryViewsTest`): add `AC5 - the compact Performance section shows
    no total value` — render a profile response whose `AgentStats` carry a non-null `closedDealsValue` and assert
    the profile cards keep only `Mandats clôturés` / `Visites réalisées`, no `.performance-total`, no `Total des`.
  - Run the touched tests red first from `modules/ndopify-partner-central`:
    `mvn -Pfast test -Dtest='NdAgentClientTest,PerformanceRulesTest,PerformanceViewsTest,PerformanceTemplateTest,AgentStatsSummaryViewsTest,AgentProfileTemplateTest'`
    and report the failures.
- [ ] **Step 4: Implement the copy, rule and view mapping.** Add `TOTAL_RENTAL`, `TOTAL_SALE`, `totalLabel` to
  `PerformanceCopy`; add `total` to `PerformanceRules`; add `total: Boolean = false` to `PerformanceCountView`; in
  `PerformanceViews.counts` insert the total row after `CLOSED` and before `COMPLETED_VISITS` only when
  `closedDealsValue != null`. Keep `PerformanceViews` handling `null` performances/older-server rows unchanged.
- [ ] **Step 5: Green.** Rerun the touched Partner Central tests from Step 3; expected PASS. Also run
  `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='PerformanceControllerTest,AgentProfileControllerTest'`;
  expected PASS. Commit only the files this task names with `Refs #713`.

---

### Task 2: Aggregate closed-deal value in the server read model and expose it additively

Add the per-type sum to the existing accepted-assignment query and service, return it from `/stats` and the
deprecated `/performance` alias with the same contract, and pin the cohort, legacy-null, zero, isolation and wire
cases against MySQL.

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepository.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/endpoint/AgentStatsEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/resources/db/test/agent/AgentStatsEndpointTest.sql`

**Interfaces:**
- Consumes: `AgentStats.closedDealsValue` (Task 1), the #712 `AgentStatsService` / `AgentStatsEndpoints` /
  `AgentStatsOfferCount` / `AgentStatsEndpointTest` and their SQL fixture, `AssignmentEntity.modifiedAt`,
  `MandateEntity.finalPrice`, `MandateStatus.CLOSED`, `AssignmentStatus.ACCEPTED`.
- Produces:
  - `AgentStatsOfferCount { val listingType: ListingType; val assignmentStatus: AssignmentStatus; val mandateStatus:
    MandateStatus; val total: Long; val closedDealsValue: Long }` and the JPQL query in
    `AssignmentRepository.countByAgentIdAndStatusInSince` adding
    `COALESCE(SUM(COALESCE(m.finalPrice, 0)), 0) AS closedDealsValue` while keeping the `WHERE`
    (`a.agentId = :agentId AND a.status IN :statuses AND (:from IS NULL OR a.modifiedAt >= :from)`) and
    `GROUP BY m.listingType, a.status, m.status` unchanged.
  - `AgentStatsService`'s `Counts` gains `closedDealsValue = 0L`; in the accepted offers loop
    `MandateStatus.CLOSED` adds `row.closedDealsValue` alongside `closedMandates += total`; `toStats` sets
    `closedDealsValue = closedDealsValue` so every returned type (active, zero-closed or inactive) carries a non-null
    `Long` (`0` for an empty set). No change to bucket, visit or period logic; KDoc records the sum scope and the
    legacy-null rule.
  - Endpoint tests/fixture: `AgentStatsEndpointTest.sql` adds `final_price` values to `T_MANDATE` (`101` rental
    recent `300000`, `108` rental old `NULL` legacy closed, `109` unknown `999999` ignored, `201` sale recent
    `32000000`, `207` sale old `23000000`; other mandates may stay default/NULL), plus synthetic agent `40`
    (party `400`, `T_AGENT` row, one accepted `T_MATCH` `401` and one COMPLETED `T_VISIT` `16` on listing `101`)
    for an active Location type with zero closed mandates; it does not change agents `20`, `30` or `90` counts.
- [ ] **Step 1: Write the failing server tests.** Update `AgentStatsServiceTest`'s `OfferCount` implementation to
  supply `closedDealsValue` (default `0`), then add:
  - `AC1 - closedDealsValue sums finalPrice of closed accepted mandates per type`: accepted+closed rental rows with
    values `1_200_000` and `0` (legacy null) sum to `1_200_000`; accepted+cancelled/in-progress and
    declined/expired rows with non-zero projection values are ignored; sale accepted+closed `55_000_000`; unknown
    listing type ignored; assert `closedDealsValue` equals `closedMandates`-consistent sum per type.
  - `AC2 - the 12-month view sums only within the cutoff while all time sums every closed mandate`: mock different
    rows for the cutoff Date and `null`; assert recent rental `18_000_000` / closed 4 vs all-time `27_000_000` /
    closed 6, and that the cutoff query arguments remain the start-event cutoff.
  - `AC3 - an active type with zero closed mandates returns 0 and a legacy null price contributes 0`: visits-only
    active rental has `closedDealsValue = 0` and inactive sale `0`; a closed accepted row with value `0` keeps
    `closedMandates` count 1 and adds `0`.
  Update `AgentStatsEndpointTest`: its `expected(...)` helper takes `closedDealsValue` and every existing
  expectation is updated to the server's non-null raw value (`0` for empty/inactive types; fixture values where
  relevant); the existing error/access/period tests stay unchanged. Add:
  - `AC1 - closedDealsValue sums finalPrice of closed mandates per transaction type`: recent rental
    `closedDealsValue == 300000L`, recent sale `32000000L`; all-time rental `300000L`, all-time sale `55000000L`,
    with the matching `closedMandates` counts.
  - `AC2 - closedDealsValue uses the trailing-12-month cohort and agrees with the closed count`: recent excludes the
    13-month-old sale `207` (`23000000`) and old rental `108` (legacy `NULL` -> `0`, still counted in
    `closedMandates` 2 all-time); assert recent sale `32000000`/closed 1 vs all-time `55000000`/closed 2 and
    rental recent `300000`/closed 1 vs all-time `300000`/closed 2.
  - `AC3 - an active type with zero closed mandates returns 0 while inactive stays zero`: GET
    `/v1/agents/40/stats` returns Location with `assignedVisits == 1`, `closedMandates == 0`,
    `closedDealsValue == 0L` and Vente inactive with `closedDealsValue == 0L`.
  - `AC4 - the stats response keeps existing JSON fields and adds closedDealsValue additively`: raw String GET
    `/v1/agents/20/stats`, Jackson `ObjectMapper().readTree` root field set is `setOf("period", "performances")`
    and each `performances` element field set is the nine existing fields plus `closedDealsValue`; GET the same
    payload from `/v1/agents/20/stats?period=ALL_TIME` and the deprecated `/v1/agents/20/performance?period=ALL_TIME`
    are equal including `closedDealsValue`.
  Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AgentStatsServiceTest,AgentStatsEndpointTest'` and
  report the red failures (needs local MySQL + GreenMail; report any environment gap honestly).
- [ ] **Step 2: Implement the projection and service sum.** Update `AgentStatsOfferCount` and the JPQL query with
  `COALESCE(SUM(COALESCE(m.finalPrice, 0)), 0) AS closedDealsValue` (keeping the query's where/group and KDoc
  updated for the sum and null legacy price); update `AgentStatsService`'s `Counts`, accepted/closed branch and
  `toStats` mapping. Do not add a second query, endpoint or repository method.
- [ ] **Step 3: Green.** Rerun the server test command from Step 1; expected PASS. Update the fixture comments to
  record the new final-price values and synthetic agent 40. Commit only the files this task names with `Refs #713`.

---

### Task 3: Final verification and audits

**Files:** none new; a review sweep.

- [ ] **Step 1: Full reactor verification.** From the repository root run `mvn verify -Dheadless=true`;
  expected BUILD SUCCESS (ktlint, all tests, coverage gates; server endpoint tests need local MySQL and GreenMail).
  Report any environment gap honestly; never work around a failing gate.
- [ ] **Step 2: Audit the prototype boundary and formatting.** Run
  `grep -rn "prototype.js\|data-screen-state\|?state=" modules/ndopify-partner-central/src/main/resources/templates/performance.html modules/ndopify-partner-central/src/main/assets/css/performance.css`
  and confirm it prints nothing; confirm `templates/performance.html` has `.performance-total` only through
  `c.total`, no `FCFA`, no pattern/currency literal, and `src/main/assets/css/performance.css` adds only the
  approved `.performance-total` rule (no hex/new token/px). Confirm the standing
  `docs/prototype/partner-central/v2/performance.html` has totals + `zero-closed` and its README records #713, and
  that `agent.html`, `agent-own.html` and `AgentStatsSummaryViews` contain no total.
- [ ] **Step 3: Audit the read path, contract and scope.** Run `git diff --stat origin/main` and confirm only the
  files named in Tasks 1–2 changed: `ndopify-dto` AgentStats, `ndopify-server` AssignmentRepository/AgentStatsService
  + its tests/fixture, `ndopify-partner-central` performance copy/rules/views/template/CSS + tests (and profile tests
  only), and the standing v2 prototype files. Confirm no migration, new table/column/stored field, new endpoint,
  public route, `docs/prd/README.md` or PRD `README.md` change; confirm the count/sum query shares the tenant-filtered
  join and cohort and the `/stats`/`/performance` alias shares one response method; confirm no customer identity or
  per-mandate detail is exposed and fixtures are synthetic (PRIV-19).
- [ ] **Step 4: Commit.** Stage only the changed files above (never `git add -A`), commit with `Refs #713` (the
  developer's PR carries attribution and verification report).

---

## Self-review

- **Spec coverage:** AC1 → Task 1 (`PerformanceRules.total`/`PerformanceViews`/template AC1 tests) and Task 2
  (`AgentStatsServiceTest`/`AgentStatsEndpointTest` AC1 sum); AC2 → Task 2 AC2 cutoff/cohort/count-agreement tests
  and Task 1 AC2 period-switch view/template tests; AC3 → Task 1 zero-closed/inactive/empty/unavailable and Task 2
  active-zero/legacy-null tests, plus unchanged template assertions; AC4 → Task 1 DTO/client null-omission tests and
  Task 2 raw-JSON/alias/error tests; AC5 → Task 1 profile no-total and no-JS/no-prototype template tests, Task 3
  port audits and manual viewport QA. Every criterion has an `AC<n>` test and a QA entry below.
- **Placeholders:** none — file paths, DTO/view names, labels, formatting method, SQL projection/cohort, fixture
  values, test names and assertions are pinned; the only developer judgement is body syntax the signatures and
  tests already determine.
- **Type consistency:** `AgentStats.closedDealsValue: Long?` is shared across the DTO, server (`Long` raw sum),
  `NdAgentClient.stats`, `PerformanceRules.total(Long?, TenantFormatter)`, `PerformanceView`'s
  `PerformanceCountView.total: Boolean` and the template binding `c.total`; #712's renamed types are used
  consistently (`AgentStats*`, `AgentStatsOfferCount`, `AgentStatsService`, `AgentStatsEndpointTest`).

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so no runner runs on TEST. The server sum, cohort,
wire contract and page rendering logic are covered by the unit/integration/template tests above; each acceptance
criterion also has a manual TEST check below, run after deployment with a signed-in agent and a browser (and a curl
call for AC4), with the approved prototype path given for the screen checks.

```yaml
- ac: AC1
  type: manual
  title: Each active Ma performance card shows the total value of closed deals
  expect:
    - On /performance, each active Location/Vente card shows Total des locations / Total des ventes immediately after Clôturés and before Visites réalisées.
    - The amount is the tenant-formatted short money sum of finalPrice over the agent's closed mandates of that type and period (Location monthly rents, Vente sale prices), bold in the primary text colour, on one line with a non-breaking space before FCFA.
  note: no runner on — the profile configures no qa.ui; needs a signed-in agent with closed mandates of both types and a browser at 390/768/1440 px. Server sum and formatting are also covered by the code's tests.
  prototype: docs/prd/003-agent-metrics/prototype/performance.html

- ac: AC2
  type: manual
  title: The total follows the 12-month / all-time cohort and agrees with Clôturés
  expect:
    - The default /performance view sums only closed mandates took on in the trailing 12 months; /performance?period=all sums every closed mandate of the type.
    - Switching between 12 derniers mois and Tout le temps recomputes the total with the rest of the card, and the total agrees with the card's Clôturés count.
  note: no runner on — the profile configures no qa.ui; needs an agent with closed mandates inside and outside 12 months. Cohort and cutoff arithmetic are also covered by the server tests.
  prototype: docs/prd/003-agent-metrics/prototype/performance.html

- ac: AC3
  type: manual
  title: Card states stay intact and an active type with zero closed shows 0 FCFA
  expect:
    - An inactive type card reads Aucune activité and shows no total; a period with no activity shows Pas encore d'activité sur cette période and both Aucune activité cards.
    - A failed read keeps Performance indisponible pour le moment. Réessayez plus tard. with its Réessayer link; zero-denominator rates keep — with 0 sur 0.
    - An active type with zero closed mandates in the period shows its total row as 0 FCFA (not a dash, not a missing row).
  note: no runner on — the profile configures no qa.ui; needs an agent active with zero closed mandates, one inactive type, an empty period and a forced read failure.
  prototype: docs/prd/003-agent-metrics/prototype/performance.html

- ac: AC4
  type: manual
  title: The stats API adds closedDealsValue without changing the existing contract
  expect:
    - GET /v1/agents/<id>/stats?period=... and the deprecated /performance alias return 200 with the existing JSON keys unchanged plus closedDealsValue per type holding the raw sum of finalPrice over that type's closed mandates in the period.
    - 401/400/404 status codes and error order, tenant isolation and access rules are unchanged; no schema or migration change is deployed.
    - An older server omitting closedDealsValue leaves the page without a total row (no false 0 FCFA); an older client ignores the new field.
  note: no runner on — the profile configures no qa.api; needs a curl call with an agent token against /stats and /performance and a browser check after a deployment-order mismatch. Wire compatibility and arithmetic are also covered by the server and client tests.
  prototype: docs/prd/003-agent-metrics/prototype/performance.html

- ac: AC5
  type: manual
  title: The change stays on Ma performance and works without JavaScript
  expect:
    - The compact Performance section on /agent?id=<id> renders exactly as before with no total value row or label.
    - /performance renders server-side with total values as text with JavaScript disabled, no horizontal overflow at 390, 768 and 1440 px, and all existing #708 page behaviours preserved.
  note: no runner on — the profile configures no qa.ui; needs a signed-in browser with JavaScript disabled and three viewport widths, plus a peer/own profile check.
  prototype: docs/prd/003-agent-metrics/prototype/performance.html
```
