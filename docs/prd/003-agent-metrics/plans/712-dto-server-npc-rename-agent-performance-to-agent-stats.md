# Rename the Agent Read Model from AgentPerformance to AgentStats (#712) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #712 · **Epic:** #707 (PRD-003) · **Blocked by:** none (#708 and #709 are merged and closed)

**Goal:** The agent aggregate read model uses the repository's `*Stats` vocabulary across the shared contract, the
server and Partner Central — `AgentStats`, `AgentStatsPeriod`, `GetAgentStatsResponse`, `AgentStatsService`,
`AgentStatsEndpoints`, `AgentStatsOfferCount`, `AgentStatsVisitCount` and `NdAgentClient.stats` — served at
`GET /v1/agents/{id}/stats?period=...`, with the old `/performance` path kept as a deprecated alias and a client
fallback so either deployment order keeps both pages working and their content, figures and copy unchanged.

**Architecture:** `ndopify-dto` renames its three agent read-model files; `ndopify-server` renames the stats service,
endpoint, projections and tests, maps both `/{id}/stats` and `/{id}/performance` onto one shared response method and
keeps the query/cohort logic untouched; `ndopify-partner-central` renames `NdAgentClient.stats` (calls `/stats`, falls
back to `/performance` on a 404) and the contract-backed view/test symbols to `AgentStats*`, leaving every
`Performance*` page/section class, template, stylesheet, URL and French copy unchanged. No migration, DTO field, JSON
key, error code, endpoint behaviour, template, CSS/JS or prototype change.

**Tech Stack:** Kotlin, Spring Boot (REST API + Thymeleaf BFF), JPA/Hibernate multi-tenancy, MySQL/Flyway, `kotlin.test`
with `mockito-kotlin`, `MockMvc` standalone with a real Thymeleaf engine and Jsoup, `MockRestServiceServer`, Maven.

**Spec:** story https://github.com/wutsi/ndopify-mono/issues/712 — its enriched body (acceptance criteria AC1–AC4) is
the design artifact. `UI: yes` comes from PRD-003 (`docs/prd/003-agent-metrics/README.md`, status `ready`, Prototype
column set): the approved prototype is already committed at
[`docs/prd/003-agent-metrics/prototype/`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/003-agent-metrics/prototype/README.md)
(`performance.html`, `agent-own.html`, `agent.html` and their states), and every acceptance criterion maps to those
existing screens unchanged — **delta: none**, no designer pass, no screen or state added. Port the approved screens as
they are; do not redesign or touch them. Prerequisite plans:
[`708-npc-server-dto-an-agent-sees-their-own-performance-per-trans.md`](708-npc-server-dto-an-agent-sees-their-own-performance-per-trans.md),
[`709-npc-server-a-peer-s-performance-summary-on-the-agent-profile.md`](709-npc-server-a-peer-s-performance-summary-on-the-agent-profile.md).

## Global Constraints

- **Scope (SOC-1, SOC-3, SOC-4, YAGNI-1, YAGNI-2):** only `ndopify-dto` (`com.wutsi.ndopify.agent.dto`),
  `ndopify-server` (`stats.server.service`, `stats.server.endpoint`, the two repository projections, their tests and the
  renamed SQL fixture) and `ndopify-partner-central` (the agent/stats client, `ui/agent` and `ui/performance` types,
  their tests). No `ndopify-web-core`, `ndopify-esignature`, `ndopify-web`, `ndopify-cli`, `pom.xml`, template, CSS/JS,
  prototype, `docs/prd/003-agent-metrics/README.md`, PRD index, migration file or README change. No new metric, field,
  endpoint behaviour, table, stored data or personal data; do not remove the deprecated alias or the client fallback
  (a later cleanup story removes them, OPS-22).
- **One `*Stats` contract and one behaviour (DRY-1, DRY-4, KISS-1, KISS-5, API-1, API-3, API-4, API-5):** the shared
  contract types are `AgentStats`, `AgentStatsPeriod` and `GetAgentStatsResponse`, with the same fields, defaults and
  wire names (`period`, `performances`; enum values `UNKNOWN`, `LAST_12_MONTHS`, `ALL_TIME`). `GET /v1/agents/{id}/stats`
  returns the same status codes, error order (401 → 400 → 404), tenant isolation, values and JSON field names as the old
  read; `GET /v1/agents/{id}/performance` is the deprecated alias calling the same response method (no duplicated
  validation or mapping). `NdAgentClient.stats` calls `/stats` and falls back to `/performance` only on a 404, so an
  older server (no `/stats` route) and a newer server with either client both work; a non-404 error propagates to the
  existing unavailable fallback.
- **Naming rule (AC1, DOC-1):** no `AgentPerformance` symbol remains in production or test source (class, interface,
  enum, function, file, import, KDoc reference or test fixture name). Page/section classes named for the French
  *Ma performance* / *Performance* surfaces — `PerformanceRules`, `PerformanceViews`, `PerformanceController`,
  `PerformanceCopy`, `PerformanceView`, their templates/fragments, `performance.css` and the `/performance` page URL —
  keep their names. Contract-backed view/test symbols become `AgentStats*`: `AgentStatsSummaryViews`,
  `AgentStatsSummaryView`, `AgentStatsRateView`, `AgentStatsCountView`, `AgentStatsTypeView` and
  `AgentStatsSummaryViewsTest`.
- **Access and tenancy (AUTH-1, AUTH-2, AUTH-3, AUTH-4, AUTH-7, TEN-1, TEN-2, TEN-6, SEC-5):** both `/stats` and the
  `/performance` alias stay authenticated by the existing `SecurityConfiguration` (no public path added), resolve the
  agent through tenant-filtered `AgentService.findById(id)`, answer 404 `AGENT_NOT_FOUND` for an unknown or another
  tenant's agent, 400 `HTTP_INVALID_PARAMETER` for an invalid/`UNKNOWN` `period`, 401 `AUTH_UNAUTHORIZED` without a
  token, in that order; aggregate figures only, no customer identity, contact or per-mandate detail.
- **Data and prototype (DATA-2, OPS-20, DS-5, WEB-1, WEB-2):** no migration is added or edited —
  `V43_0__agent-performance-visit-index.sql` keeps its path and content; no schema, column or stored field changes. The
  approved prototype is the baseline and is already ported in `templates/` and
  `docs/prototype/partner-central/v2/`; this story changes no screen, state, copy, layout, CSS token or JS, and both
  pages keep working server-rendered without JavaScript.
- **Tests (TDD-2, TDD-3, TDD-8):** every acceptance criterion has at least one test named `AC<n> - …` at its level:
  server endpoint integration tests through `/v1/agents/{id}/stats` and its `/performance` alias for the API answers
  and JSON contract (AC1, AC2, AC4), unit tests for service/view rules, `MockRestServiceServer` client tests for the
  path and 404 fallback (AC2), and existing real-Thymeleaf/Jsoup template tests (plus one named AC3 test per page) for
  unchanged rendering (AC3). Tests use `kotlin.test` assertions and `mockito-kotlin`; no JUnit assertions and no
  private-internals assertions.
- **Docs and privacy (DOC-2, DOC-3, PRIV-2, PRIV-13, PRIV-19):** update the KDoc that names the renamed types and the
  endpoint path, including the deprecated alias and the non-obvious 404 fallback; no `AGENTS.md`/module-instruction
  narration; no personal data in logs; fixtures stay synthetic.
- **Verification:** DTO compile `mvn -Pfast -pl modules/ndopify-dto -am test-compile`; touched server tests
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AgentStatsServiceTest,AgentStatsEndpointTest'` (needs the
  local MySQL and GreenMail); touched Partner Central tests
  `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='NdAgentClientTest,PerformanceRulesTest,PerformanceViewsTest,PerformanceControllerTest,PerformanceTemplateTest,AgentProfileRulesTest,AgentProfileViewsTest,AgentProfileControllerTest,AgentProfileTemplateTest,AgentStatsSummaryViewsTest'`;
  full reactor `mvn verify -Dheadless=true`. Format with `mvn -pl <module> antrun:run@ktlint-format`.

## Review Focus

1. **A missed `AgentPerformance*` symbol, import, projection, KDoc reference or fixture name.** AC1 fails on any
   remaining occurrence or on a page/section class renamed past the stated boundary (`PerformanceRules`,
   `PerformanceViews`, `PerformanceController`, `PerformanceCopy`, `PerformanceView`, templates, `performance.css`,
   `/performance` URL must stay). Pinned by the compile of the renamed modules, the full test run and the Task 5
   `grep -rn "AgentPerformance" modules --include='*.kt' --include='*.sql'` audit.
2. **The deprecated `/performance` alias drifts from `/stats`.** Both paths must share one response method: same
   default (`LAST_12_MONTHS`), validation (null period default, `UNKNOWN` or bad enum → 400 `HTTP_INVALID_PARAMETER`),
   `AgentService.findById` check (404 `AGENT_NOT_FOUND`, tenant-isolated), payload and error order. Pinned by
   `AgentStatsEndpointTest` payload-equality and error tests on both paths plus the existing AC2/AC3 metric tests.
3. **The client fallback swallows an error, masks a missing agent or drops the period.** `NdAgentClient.stats` falls back
   to `/performance` only on the `HttpClientErrorException` 404 of `/stats`, keeps the same `period.name`, lets a 404
   from the alias propagate (never swallowing it into an empty response), and propagates 400/401/500 without calling
   the alias. Pinned by `NdAgentClientTest`'s `/stats` parse, 404 fallback, 404-on-both and 500 tests.
4. **Wire or schema drift hidden under the rename.** JSON keys `period` and `performances`, the enum names
   `LAST_12_MONTHS` / `ALL_TIME` / `UNKNOWN`, the field count, status codes and error codes stay identical; no Flyway
   migration is added or edited; no response field changes. Pinned by `AgentStatsEndpointTest`'s raw-JSON field-set and
   error-code tests and the Task 5 migration/DTO audits.
5. **Partner Central page or copy drift, or template/CSS/prototype touched.** The renamed `AgentStatsSummaryViews` and
   `NdAgentClient.stats` must produce the same view models and rendered HTML as before; `AgentProfileView.performance`
   and the template bindings (`profile.performance`, `view.*`) stay as they are; no template, CSS, JS or prototype file
   changes and no French label, definition, rounding or period link changes. Pinned by the existing unchanged page
   tests plus the AC3 template tests and Task 5 scope audit.
6. **Cleanup scope creep.** Do not delete the `/performance` alias or the client fallback yet (AC2/out of scope; a later
   cleanup story removes them once both apps are deployed), do not rename the `/performance` Partner Central route, and
   do not rename `AgentProfileController`'s private `performance(...)` helper or `AgentProfileView.performance` field
   (they are surface/field names, not `AgentPerformance` symbols).

---

### Task 1: Confirm the approved prototype port is unchanged (delta none)

The PRD's approved prototype is already ported into production templates and the standing
`docs/prototype/partner-central/v2/` by #708 and #709; this story adds no screen and no state (`UI: yes` from PRD-003,
delta none). Verify the baseline; never redesign or edit it.

**Files:** none modified.
- Read: `docs/prd/003-agent-metrics/prototype/performance.html`, `agent-own.html`, `agent.html`, `README.md`, `assets/css/performance.css`
- Read: `docs/prototype/partner-central/v2/performance.html`, `agent-own.html`, `agent.html`, `README.md`
- Read: `modules/ndopify-partner-central/src/main/resources/templates/performance.html`, `agent.html`, `fragments/performance-states.html`, `fragments/user-menu.html`

- [ ] **Step 1: Confirm the port matches the approved prototype.** Read the approved and standing/ported screens and
  confirm the three pages, states (`last-12-months` default, `all-time`, `inactive-type`, `no-activity`, `unavailable`),
  period links, Location/Vente cards and French copy are already the approved ones; note the standing `v2/README.md`
  rows for #708/#709. Expected: no drift and no file change in this task. If any drift is found, report it instead of
  redesigning or changing a screen (DS-5, out of scope).
- [ ] **Step 2: Pin the page baseline before any rename.** From `modules/ndopify-partner-central` run
  `mvn -Pfast test -Dtest='PerformanceTemplateTest,AgentProfileTemplateTest'`. Expected: PASS.

---

### Task 2: Rename the shared agent stats contract in `ndopify-dto`

**Files:**
- Rename: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentPerformance.kt` →
  `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentStats.kt`
- Rename: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentPerformancePeriod.kt` →
  `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentStatsPeriod.kt`
- Rename: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/GetAgentPerformanceResponse.kt` →
  `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/GetAgentStatsResponse.kt`

**Interfaces:**
- Consumes: `com.wutsi.ndopify.listing.dto.ListingType`, existing DTO conventions.
- Produces (exact names, fields, defaults and JSON names unchanged):
  - `enum class AgentStatsPeriod { UNKNOWN, LAST_12_MONTHS, ALL_TIME }`
  - `data class AgentStats(val listingType: ListingType = ListingType.UNKNOWN, val answeredOffers: Int = 0, val acceptedOffers: Int = 0, val mandatesTakenOn: Int = 0, val inProgressMandates: Int = 0, val cancelledMandates: Int = 0, val closedMandates: Int = 0, val assignedVisits: Int = 0, val completedVisits: Int = 0)`
  - `data class GetAgentStatsResponse(val period: AgentStatsPeriod = AgentStatsPeriod.UNKNOWN, val performances: List<AgentStats> = emptyList())`

- [ ] **Step 1: Rename the three files and declarations.** Keep every field name, default, enum constant order and
  KDoc invariant/definition; change only the type names and the wording *performance* → *stats* in the KDoc (no
  `AgentPerformance` text left in the package). `GetAgentStatsResponse.performances` keeps its wire name
  `performances` and `period` stays `period`.
- [ ] **Step 2: Compile the DTO module.** Run `mvn -Pfast -pl modules/ndopify-dto -am test-compile`. Expected: BUILD
  SUCCESS (this module has no tests; Task 3's endpoint test covers serialization).

---

### Task 3: Rename the server read model and add `/stats` with the deprecated `/performance` alias

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepository.kt`
  (`AgentPerformanceOfferCount` → `AgentStatsOfferCount`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/dao/VisitRepository.kt`
  (`AgentPerformanceVisitCount` → `AgentStatsVisitCount`)
- Rename: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/service/AgentPerformanceService.kt` →
  `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsService.kt`
- Rename: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/endpoint/AgentPerformanceEndpoints.kt` →
  `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/endpoint/AgentStatsEndpoints.kt`
- Rename: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/service/AgentPerformanceServiceTest.kt` →
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsServiceTest.kt`
- Rename: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/endpoint/AgentPerformanceEndpointTest.kt` →
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/endpoint/AgentStatsEndpointTest.kt`
- Rename: `modules/ndopify-server/src/test/resources/db/test/agent/AgentPerformanceEndpointTest.sql` →
  `modules/ndopify-server/src/test/resources/db/test/agent/AgentStatsEndpointTest.sql`

**Interfaces:**
- Consumes: `AgentStats`, `AgentStatsPeriod`, `GetAgentStatsResponse` (Task 2), `AgentService.findById(id)`,
  `AssignmentRepository`, `VisitRepository`, the injected `Clock`.
- Produces:
  - projection `AgentStatsOfferCount { listingType: ListingType; assignmentStatus: AssignmentStatus; mandateStatus: MandateStatus; total: Long }` returned by `AssignmentRepository.countByAgentIdAndStatusInSince(agentId, statuses, from)`;
  - projection `AgentStatsVisitCount { listingType: ListingType; status: VisitStatus; total: Long }` returned by `VisitRepository.countByAgentIdSince(agentId, from)`;
  - `AgentStatsService.get(agentId: Long, period: AgentStatsPeriod): List<AgentStats>` (same query/cohort/bucket logic, same fixed `RENTAL` then `SALE` order, same `Counts.toStats(type)` mapping);
  - `AgentStatsEndpoints`:
    - `@GetMapping("/{id}/stats") fun stats(@PathVariable id: Long, @RequestParam(required = false) period: AgentStatsPeriod?): GetAgentStatsResponse`
    - `@Deprecated("Use GET /v1/agents/{id}/stats; kept until both apps run the renamed path") @GetMapping("/{id}/performance") fun legacyStats(@PathVariable id: Long, @RequestParam(required = false) period: AgentStatsPeriod?): GetAgentStatsResponse`
    - both delegate to a private `response(id: Long, period: AgentStatsPeriod?): GetAgentStatsResponse` holding the existing default (`LAST_12_MONTHS`), `UNKNOWN` → 400 `HTTP_INVALID_PARAMETER` check, `agentService.findById(id)` 404 check and `GetAgentStatsResponse(period = requested, performances = service.get(id, requested))`.

- [ ] **Step 1: Rename and adjust the tests first.** Rename the test files and SQL fixture above; update the `@Sql`
  reference to `/db/test/agent/AgentStatsEndpointTest.sql`, all imports/constructors/projection implementations
  (`AgentStats`, `AgentStatsPeriod`, `AgentStatsService`, `AgentStatsOfferCount`, `AgentStatsVisitCount`), and the
  endpoint test helper to call `/v1/agents/$agentId/stats`. Relabel the inherited metric/access cases to this story's
  criteria: `AC3 - assignment and mandate metrics follow their definitions per transaction type`,
  `AC3 - visit metrics count every assigned visit in the denominator`,
  `AC3 - the 12-month window selects start events with current state while all time includes everything`,
  `both types are returned Location then Vente with zeros for an empty type`,
  `AC2 - another agent of the same tenant may read the aggregate`, `AC2 - unknown agent is not found`,
  `AC2 - another tenant's agent is not found`, `AC2 - anonymous is unauthorized`,
  `AC2 - unknown period is a bad request`, `AC2 - last 12 months is the default`; in `AgentStatsServiceTest`
  likewise relabel `AC3 - the 12-month cutoff is 12 calendar months before the clock and all time passes no cutoff` and
  `AC3 - assignment and mandate rows map to accepted/answered counts and exclusive buckets` (the visit-status test
  already reads `AC3 - …`; keep `unknown listing types are ignored …`). Add these tests:
  - In `AgentStatsEndpointTest`:
    - `AC1 - the stats path answers the renamed GetAgentStatsResponse and AgentStatsPeriod`: GET
      `/v1/agents/20/stats` returns 200 `GetAgentStatsResponse` whose `period` is `AgentStatsPeriod.LAST_12_MONTHS`.
    - `AC2 - the deprecated performance alias answers the same payload as stats`: GET `/v1/agents/20/stats?period=ALL_TIME`
      and GET `/v1/agents/20/performance?period=ALL_TIME` both return 200 with equal `GetAgentStatsResponse` values.
    - `AC2 - the deprecated performance alias keeps the same errors`: GET `/v1/agents/999/performance` → 404
      `AGENT_NOT_FOUND`; GET `/v1/agents/20/performance?period=UNKNOWN` → 400 `HTTP_INVALID_PARAMETER`; with
      `anonymousUser = true`, GET `/v1/agents/20/performance` → 401 `AUTH_UNAUTHORIZED`.
    - `AC4 - the stats response keeps the period and performances JSON fields`: GET `/v1/agents/20/stats` as
      `String`, parse with `com.fasterxml.jackson.databind.ObjectMapper().readTree(body)`, assert the root field names
      are `setOf("period", "performances")` and the first `performances` element's field names are
      `setOf("listingType", "answeredOffers", "acceptedOffers", "mandatesTakenOn", "inProgressMandates", "cancelledMandates", "closedMandates", "assignedVisits", "completedVisits")`.
  - In `AgentStatsServiceTest`: keep the existing AC3-labelled assertions unchanged in value; no new branch is added.
- [ ] **Step 2: Run the server tests red.** Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AgentStatsServiceTest,AgentStatsEndpointTest'` (needs local
  MySQL, root no password, and GreenMail on 3025). Expected: red/compile failure on the not-yet-renamed declarations.
  Report the failures before implementing.
- [ ] **Step 3: Implement the server rename and the alias.** Rename the projections, service, endpoint and tests as in
  **Interfaces**; keep every query, bucket, cutoff, status list and KDoc definition intact (update KDoc type links to
  the new names and document both paths, the deprecated alias and the error order 401 → 400 → 404). The alias's
  `legacyStats` and `stats` share one private `response(...)` so there is no second validation or mapping. The
  `V43_0__agent-performance-visit-index.sql` migration is not touched.
- [ ] **Step 4: Green.** Rerun
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AgentStatsServiceTest,AgentStatsEndpointTest'`. Expected:
  PASS.

---

### Task 4: Rename the Partner Central client and contract-backed view symbols; add the 404 fallback

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAgentClient.kt`
- Rename: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentPerformanceSummaryView.kt` →
  `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryView.kt`
- Rename: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentPerformanceSummaryViews.kt` →
  `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryViews.kt`
- Modify: `.../ui/agent/AgentProfileController.kt`, `AgentProfileRules.kt`, `AgentProfileView.kt`, `AgentProfileViews.kt`
- Modify: `.../ui/performance/PerformanceRules.kt`, `PerformanceView.kt`, `PerformanceViews.kt`, `PerformanceController.kt`
- Rename: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentPerformanceSummaryViewsTest.kt` →
  `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryViewsTest.kt`
- Modify tests/fixtures: `.../client/ndopify/NdAgentClientTest.kt`, `.../ui/agent/AgentProfileControllerTest.kt`,
  `AgentProfileFixtures.kt`, `AgentProfileRulesTest.kt`, `AgentProfileTemplateTest.kt`, `AgentProfileViewsTest.kt`,
  `.../ui/performance/PerformanceControllerTest.kt`, `PerformanceRulesTest.kt`, `PerformanceTemplateTest.kt`,
  `PerformanceViewFixtures.kt`, `PerformanceViewsTest.kt`

**Interfaces:**
- Consumes: `AgentStats`, `AgentStatsPeriod`, `GetAgentStatsResponse` (Task 2); server paths `/v1/agents/{id}/stats`
  and `/v1/agents/{id}/performance` (Task 3).
- Produces:
  - `NdAgentClient.stats(agentId: Long, period: AgentStatsPeriod): GetAgentStatsResponse`:
    `GET /v1/agents/{id}/stats?period=<period.name>`; on `HttpClientErrorException` with status `NOT_FOUND` only, calls
    `GET /v1/agents/{id}/performance?period=<period.name>` with the same period; any other error or a 404 from the
    alias propagates. Return `.body<GetAgentStatsResponse>() ?: GetAgentStatsResponse()`; both requests use the
    existing bounded `RestClient`.
  - `data class AgentStatsRateView(val label: String, val value: String)`,
    `data class AgentStatsCountView(val label: String, val value: String)`,
    `data class AgentStatsTypeView(val listingType: ListingType, val label: String, val active: Boolean, val rates: List<AgentStatsRateView>, val counts: List<AgentStatsCountView>)`,
    `data class AgentStatsSummaryView(val heading: String, val unavailable: Boolean, val periods: List<PerformancePeriodLinkView>, val types: List<AgentStatsTypeView>, val emptyPeriod: Boolean)`.
  - `AgentStatsSummaryViews.of(agentId: Long, page: Int, back: String?, period: AgentStatsPeriod, own: Boolean, performances: List<AgentStats>?, formatter: TenantFormatter): AgentStatsSummaryView` (same heading/periods/types/emptyPeriod/unavailable rules as before).
  - `PerformanceRules`, `PerformanceViews`, `PerformanceController`, `PerformanceCopy`, `PerformanceView`,
    `PerformancePeriodLinkView`, `PerformanceRateView`, `PerformanceCountView`, `PerformanceTypeView` keep their names;
    `AgentProfileView.performance` keeps its field name and type changed to `AgentStatsSummaryView`; templates and
    `/performance` URLs are untouched.

- [ ] **Step 1: Write/adjust the failing tests.**
  - Rename `AgentPerformanceSummaryViewsTest.kt` → `AgentStatsSummaryViewsTest.kt`; update imports/types and every
    `AgentPerformance*View` reference to `AgentStats*View`; assertions stay unchanged.
  - In every test/fixture file above, replace `AgentPerformance` imports/constructors with
    `AgentStats`/`AgentStatsPeriod`/`GetAgentStatsResponse` and every `agentClient.performance(` stub/verify with
    `agentClient.stats(`; keep all existing assertions on copy, figures, URLs and states unchanged.
  - In `NdAgentClientTest`:
    - Rename the happy-path case to `AC1 - stats parses the AgentStats contract from the stats path`, expecting
      `GET http://localhost:8080/v1/agents/30/stats?period=ALL_TIME` and asserting the same parsed counts/types on the
      same JSON body.
    - Add `AC2 - stats falls back to the performance path when the stats path answers 404`: expect
      `GET .../v1/agents/30/stats?period=LAST_12_MONTHS` answering 404, then expect
      `GET .../v1/agents/30/performance?period=LAST_12_MONTHS` answering the same JSON body; call
      `client.stats(30, AgentStatsPeriod.LAST_12_MONTHS)`, assert the parsed response and `server.verify()`.
    - Add `AC2 - stats propagates a 404 when the alias also answers 404`: expect 404 on `/stats?period=LAST_12_MONTHS`
      then 404 on `/performance?period=LAST_12_MONTHS`; assert `assertFailsWith<HttpClientErrorException.NotFound>` and
      `server.verify()`.
    - Rename the server-error case to `AC2 - stats propagates a non-404 error without falling back`: expect 500 on
      `/v1/agents/30/stats?period=LAST_12_MONTHS` only; assert `assertFailsWith<HttpServerErrorException>` and
      `server.verify()` (an unexpected call to `/performance` would fail it).
  - Add AC3 tests pinning the unchanged pages through the renamed contract:
    - `PerformanceTemplateTest`: `AC3 - the renamed stats response renders the Ma performance page unchanged` — render
      `/performance` with `GetAgentStatsResponse(AgentStatsPeriod.LAST_12_MONTHS, listOf(RENTAL_12M, SALE_12M))` and
      assert the `h1` is `Ma performance`, the period links are `/performance` then `/performance?period=all`, and the
      Location and Vente cards show the existing fixture values (`85\u00A0%`, `73\u00A0%`, `82\u00A0%`, formatted `8`,
      `18`, and `80\u00A0%`, `50\u00A0%`, `63\u00A0%`, `2`, `5`).
    - `AgentProfileTemplateTest`: `AC3 - the renamed stats response renders the compact profile section unchanged` —
      render `/agent?id=30` with the `AgentProfileFixtures.PERFORMANCES` response and assert `#performance` exists
      between the header and `#listings`, heading `Performance`, the two period links and the same five rows per card
      as the existing AC2 template test.
- [ ] **Step 2: Run the Partner Central tests red.** From `modules/ndopify-partner-central` run
  `mvn -Pfast test -Dtest='NdAgentClientTest,PerformanceRulesTest,PerformanceViewsTest,PerformanceControllerTest,PerformanceTemplateTest,AgentProfileRulesTest,AgentProfileViewsTest,AgentProfileControllerTest,AgentProfileTemplateTest,AgentStatsSummaryViewsTest'`.
  Expected: red/compile failure on the not-yet-renamed methods/types; report the failures.
- [ ] **Step 3: Implement the client, rename the symbols and wire the pages.** In `NdAgentClient` replace
  `performance(...)` with `stats(agentId: Long, period: AgentStatsPeriod): GetAgentStatsResponse`:

  ```kotlin
  fun stats(agentId: Long, period: AgentStatsPeriod): GetAgentStatsResponse =
      try {
          getStats(agentId, period, "/v1/agents/{id}/stats")
      } catch (ex: HttpClientErrorException) {
          if (ex.statusCode == HttpStatus.NOT_FOUND) {
              getStats(agentId, period, "/v1/agents/{id}/performance")
          } else {
              throw ex
          }
      }

  private fun getStats(agentId: Long, period: AgentStatsPeriod, path: String): GetAgentStatsResponse =
      rest.get()
          .uri("$path?period={period}", agentId, period.name)
          .retrieve()
          .body<GetAgentStatsResponse>()
          ?: GetAgentStatsResponse()
  ```

  Update its KDoc to name `/stats`, the deprecated `/performance` fallback on 404 and that other errors propagate. Rename
  the two view files/classes to `AgentStats*` and update every reference in `AgentProfileController`,
  `AgentProfileViews`, `AgentProfileRules`, `PerformanceRules`, `PerformanceViews`, `PerformanceView`,
  `PerformanceController` to `AgentStats`/`AgentStatsPeriod`; both controllers call `agentClient.stats(...)` and keep
  their existing `RestClientException` unavailable fallback and log wording. Update the KDoc type links
  (`[AgentStatsPeriod]`, `[AgentStats]`) and keep all page/template/CSS/URL names and strings unchanged.
- [ ] **Step 4: Green.** Rerun the command from Step 2. Expected: PASS.

---

### Task 5: Final verification, audits and commit

**Files:** none new; a review sweep.

- [ ] **Step 1: Full reactor verification.** From the repository root run `mvn verify -Dheadless=true`. Expected: BUILD
  SUCCESS — ktlint, all tests (including the renamed server endpoint/service tests against MySQL and GreenMail, and
  Partner Central's page-script/template tests) and coverage gates pass. Report any environment gap honestly (do not
  work around it).
- [ ] **Step 2: Audit the rename and the naming boundary.** Run
  `grep -rn "AgentPerformance" modules --include='*.kt' --include='*.sql'` and confirm it prints nothing (the
  migration file `V43_0__agent-performance-visit-index.sql` is lower-case `agent-performance` and stays untouched);
  run `grep -rn "\.performance(" modules/ndopify-partner-central/src` and confirm it prints nothing; confirm the
  renamed paths exist (`AgentStats.kt`, `AgentStatsPeriod.kt`, `GetAgentStatsResponse.kt`, `AgentStatsService.kt`,
  `AgentStatsEndpoints.kt`, `AgentStatsSummaryView.kt`, `AgentStatsSummaryViews.kt`, `AgentStatsSummaryViewsTest.kt`,
  `AgentStatsEndpointTest.kt`, `AgentStatsServiceTest.kt`, `AgentStatsEndpointTest.sql`) and that
  `PerformanceRules`, `PerformanceViews`, `PerformanceController`, `PerformanceCopy`, `PerformanceView`,
  `templates/performance.html`, `templates/agent.html`, `performance.css` and the `/performance` route are unchanged.
- [ ] **Step 3: Audit scope, wire compatibility and cleanup condition.** Run `git diff --stat origin/main` (plus
  `git status --porcelain` for the new files) and confirm only `ndopify-dto`, `ndopify-server` and
  `ndopify-partner-central` Kotlin/test files plus the renamed SQL fixture changed: no `db/migration` file, template,
  CSS, JS, prototype, `docs/prd/003-agent-metrics/README.md`, PRD index, `pom.xml` or README change. Confirm the
  deprecated alias and client fallback are both present with the removal condition recorded in KDoc/plan (later cleanup
  story), the response JSON keys/error codes are unchanged, and no `blockedBy` link is needed (#708 and #709 are closed
  and merged; the story links no open prerequisite).
- [ ] **Step 4: Commit.** Stage only the files this plan names (never `git add -A`) and commit with `Refs #712`; the
  developer's PR carries the usual attribution and verification report.

---

## Self-review

- **Spec coverage:** AC1 → Task 2 (DTO names), Task 3 (server projections/service/endpoint/test renames), Task 4
  (client method, `AgentStats*` view/test symbols, page classes kept), Task 5 audit; AC2 → Task 3 (`/stats` mapping,
  deprecated `/performance` alias sharing one response method, endpoint payload/error tests) and Task 4 (`stats`
  path, 404 fallback, non-404 propagation tests); AC3 → existing endpoint/service/client/view/template tests with
  unchanged assertions plus the two `AC3` template tests, Task 1 baseline; AC4 → Task 3 raw-JSON field-set and
  error-code tests, Task 5 no-migration/no-field audit.
- **Placeholders:** none — file paths, class/method names, signatures, URL paths, test names and assertions, exact
  JSON keys and rule IDs are pinned; only routine bodies the signatures and tests determine are left to the developer.
- **Type consistency:** `AgentStatsPeriod`/`AgentStats`/`GetAgentStatsResponse` are used by DTO, server service/endpoint,
  repositories' projections and Partner Central client/views; `GetAgentStatsResponse.performances` (parameter and JSON
  key) stays `performances`; `AgentStatsSummaryViews.of` matches `AgentProfileViews.of`'s calls; `NdAgentClient.stats`
  matches both controllers' calls; the `stats()`/`legacyStats()` endpoint methods both return the same
  `GetAgentStatsResponse`.

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so no runner runs on TEST: the renaming audit and
wire/schema checks (AC1, AC4) are `covered` by compile/tests/audit, while the deployed API paths (AC2) and the two
unchanged pages (AC3) are `manual` with the reason no runner checks them. Run the manual checks on TEST after the
deployment with a signed-in agent; the approved prototype path is given for the page check.

```yaml
- ac: AC1
  type: covered
  title: One AgentStats naming convention with no AgentPerformance symbol left
  note: the rename is checked at compile time by the renamed DTOs, service, endpoint, projections, client method, view classes and tests, and the source audit finds no AgentPerformance symbol; no deployed environment changes source identifiers.

- ac: AC2
  type: manual
  title: Stats path serves the same read and the deprecated performance alias stays compatible
  expect:
    - GET /v1/agents/<id>/stats?period=LAST_12_MONTHS and GET /v1/agents/<id>/stats?period=ALL_TIME return 200 with the same period, performances rows, counts and order as GET /v1/agents/<id>/performance with the same period.
    - Without a token both paths return 401 AUTH_UNAUTHORIZED; with an invalid or UNKNOWN period both return 400 HTTP_INVALID_PARAMETER; an unknown or another tenant's agent id returns 404 AGENT_NOT_FOUND on both.
    - Both Partner Central pages (/performance and /agent?id=<id>) still show the agent's figures through the renamed client call.
  note: no runner on — the profile configures no qa.api; needs a valid agent token and calls to both paths on TEST; the client's 404 fallback to /performance is pinned by NdAgentClientTest.

- ac: AC3
  type: manual
  title: Ma performance and the profile Performance section render unchanged
  expect:
    - /performance renders the same heading, period links, Location and Vente cards, rates, definitions, counts and inactive, no-activity and unavailable states as before.
    - /agent?id=<id> renders the same compact Performance section (heading Ma performance for the own profile, Performance for a peer), period links, three rates and two counts per type and the four states as before, with the rest of the profile intact.
    - No visible copy, figure, metric definition, rounding or layout changes in either page.
  note: no runner on — the profile configures no qa.ui; needs a signed-in browser on both pages with activity and an inactive or empty type.
  prototype: docs/prd/003-agent-metrics/prototype/performance.html

- ac: AC4
  type: covered
  title: The wire contract and schema stay unchanged beyond the rename
  note: the server endpoint test pins the period and performances JSON keys, the unchanged error codes and status order through the real application, no migration or DTO field is added, and no deployed configuration changes the payload or schema.
```
