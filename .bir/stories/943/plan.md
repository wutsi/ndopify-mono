# The Agent reads their commissions total on Ma performance: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**PRD:** PRD-009
**Story:** [#943](https://github.com/wutsi/ndopify-mono/issues/943) (`UI: yes`)
**Base:** 2541c47b1aed042a66bdb356de96efe05e66d14a
**Builds on:** none
**Prototype (approved):** reused from PRD-009 — [`.bir/prd/009-closing-commission-email/prototype/partner-central/performance.html`](../prd/009-closing-commission-email/prototype/partner-central/performance.html) (*Ma performance*: the *Commissions* row after *Total des locations* / *Total des ventes* on active Location and Vente cards, 12 months and all time, inactive type, active with zero, no activity, older server, unavailable, mobile); delta: none

**Stands on:** merged #708 (the agent-stats read model and *Ma performance*), #709 (the peer profile's compact *Performance* section), #709's stats rename (`GET /v1/agents/{id}/stats`, the deprecated `/performance` alias) and #940's `compactMoney` formatting; #941's `T_EARNED_COMMISSION`, `EarnedCommissionEntity` and `EarnedCommissionRepository.findByMandateId`; #942's `Mandate.earnedCommission` and the sandbox's closed mandates 3027–3034 with their recorded `EarnedCommission`; and #934–#936's sandbox busy-Agent fixtures 3013–3026 (the lease-agreement mandates under offer with their accepted assignments, which add to the busy Agent's in-progress counts without changing its closed counts or commissions totals). Paths below are relative to the repository root.

**Goal:** Each active Location and Vente card of *Ma performance* shows a *Commissions* row after *Total des locations* / *Total des ventes*: the sum of the Agent's recorded Earned commissions for that type and period, selected by closing date and in the tenant's short money. An active type with no recorded commission shows the zero total, an inactive type keeps *Aucune activité*, switching the period recomputes the row, a read from an older server omits the row, the peer-visible *Performance* section never shows commissions, only the Agent (or an admin) reads the total, and the sandbox's busy Agent demonstrates it.

**Architecture:** `ndopify-dto` adds the optional `AgentStats.earnedCommissions` (a wire-compatible long, `null` when an older server omits it or the caller may not read the earnings). `ndopify-server`'s `EarnedCommissionRepository` (#941) gains one grouped sum over `T_EARNED_COMMISSION` by Listing type since a closing date cutoff, tenant-filtered by Hibernate; `AgentStatsService` reads it with the same period cutoff as its other rows and adds it to each type's `AgentStats`; `AgentStatsEndpoints` blanks it for a caller who is neither the agent nor an admin (`AgentAccessService.canSeeEarnings`), covering both the `/stats` route and the deprecated `/performance` alias. `ndopify-partner-central`'s `PerformanceViews` appends the *Commissions* row after the closed-deals total (the template, JS and copy list are unchanged; one optional-money rule replaces `PerformanceRules.total`); the standing prototype's `performance.html`, `assets/css/performance.css` and `README.md` fold only this story's delta. `ndopify-sandbox` answers `GET /v1/agents/{id}/stats` from a new `SandboxAgentStats` that mirrors the server's definitions over its world, including #942's recorded commissions. No new endpoint, route, error code, migration, table or DTO type.

**Tech Stack:** Kotlin, Spring Boot, Spring Data JPA, Thymeleaf; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`, jsoup, `@SpringBootTest` in the sandbox; Maven.

**Spec:** the enriched body of story #943 (AC1–AC7, *Decisions*, *Dependencies, risks and assumptions*, *Out of scope*) and the approved PRD-009 prototype `.bir/prd/009-closing-commission-email/prototype/partner-central/performance.html` (its *Commissions* states).

## File Structure

| File | Change |
| --- | --- |
| `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentStats.kt` | Add `earnedCommissions: Long? = null` (the sum of the Agent's recorded Earned commissions for the type and period) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/EarnedCommissionRepository.kt` | Add the projection `AgentStatsCommissionTotal` and `sumEarnedAmountByAgentIdSince(agentId, from)` (on #941's repository) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentAccessService.kt` | Add `canSeeEarnings(agent)` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsService.kt` | Inject `EarnedCommissionRepository`; sum the recorded Earned commissions per type and closing date; KDoc |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/endpoint/AgentStatsEndpoints.kt` | Blank `earnedCommissions` for a caller who may not read the agent's earnings (both routes) |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceCopy.kt` | Add `COMMISSIONS = "Commissions"` |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceRules.kt` | Rename `total` to `money` (the one optional-total formatter of the closed-deals and commissions totals); KDoc |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViews.kt` | Add the *Commissions* row after the closed-deals total, before *Visites réalisées*, omitted when null; KDoc |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceView.kt` | KDoc of `PerformanceCountView.total` |
| `modules/ndopify-partner-central/src/main/assets/css/performance.css` | Port the approved prototype's desktop grid rule for the performance cards (from 640 px) |
| `docs/prototype/partner-central/v2/performance.html` | Fold only #943's delta from PRD-009's prototype: the *Commissions* rows on the active cards (last-12-months, all-time, inactive-type, zero-closed) and the `older-server` state; update the page comment |
| `docs/prototype/partner-central/v2/assets/css/performance.css` | Fold only #943's delta from PRD-009's prototype: the same desktop grid rule, keeping the file's comments |
| `docs/prototype/partner-central/v2/README.md` | Fold only #943's row and `## To review #943` note |
| `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxAgentStats.kt` | New: the persona's `AgentStats` rows from the world, with the server's definitions and its recorded Earned commissions |
| `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/endpoint/AgentEndpoints.kt` | `stats` answers `SandboxAgentStats.of(agent.id, requested)` |
| Tests | `AgentAccessServiceTest`, `AgentStatsServiceTest`, `AgentStatsEndpointTest` (+ `AgentStatsEndpointTest.sql`), `PerformanceRulesTest`, `PerformanceViewsTest`, `PerformanceTemplateTest`, `PerformanceViewFixtures`, `AgentStatsSummaryViewsTest`, `AgentProfileTemplateTest`, `SandboxAgentStatsTest` (new), `AgentEndpointsTest` (sandbox) |

Paths under `.../` in the tests column shorten `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/`, `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/` and `modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/`.

## Global Constraints

- **SOC-1, SOC-4, KISS-1, DRY-1, DRY-2, YAGNI-1, DEEP-1.** One sum query (`EarnedCommissionRepository.sumEarnedAmountByAgentIdSince`), read once by `AgentStatsService`; one optional-total formatter (`PerformanceRules.money`) for the closed-deals and commissions totals; one label (`PerformanceCopy.COMMISSIONS`); one gate (`AgentAccessService.canSeeEarnings`). No new endpoint, DTO type on another contract, migration, configuration key or component; the *Ma performance* template, JS and view model stay unchanged.
- **API-3, API-4, API-6.** `AgentStats.earnedCommissions` is optional and additive (a wire-compatible DTO change: an older server omits it, an older client ignores it); no new route (`routes.txt` unchanged); no new `ErrorCode`; the existing 200/400/401/404 answers and their order are unchanged; the deprecated `/performance` alias answers the same payload as `/stats`.
- **DATA-3, TEN-1, TEN-2, TEN-6.** No schema change; the sum goes through `EarnedCommissionRepository` (Hibernate's tenant filter, #941) with no hand-written tenant predicate; another Tenant's record is never found (the endpoint test holds one Tenant's rows and the other Tenant's row).
- **SEC-2, SEC-4, SEC-5, PRIV-2, PRIV-13, PRIV-19.** `earnedCommissions` is returned to the agent itself (the agent's party is the caller's party) or an admin only; `null` for another agent's peer read (`AgentAccessService.canSeeEarnings`, tested at the service and the endpoint); no log line carries an amount; the sandbox figures are synthetic (`(démo)` customers, `@demo.invalid`, `XAF` amounts, dates relative to `SandboxWorld`).
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-8.** A failing test first; every criterion has an `AC<n>` test at its level: server unit (`AgentAccessServiceTest`, `AgentStatsServiceTest`) and endpoint tests (`AgentStatsEndpointTest` against MySQL); Partner Central rule, view and template tests (`PerformanceRulesTest`, `PerformanceViewsTest`, `PerformanceTemplateTest`); the peer section's view and template tests (`AgentStatsSummaryViewsTest`, `AgentProfileTemplateTest`); sandbox world and endpoint tests (`SandboxAgentStatsTest`, `AgentEndpointsTest`).
- **DOC-2, DOC-3, DOC-4.** KDoc says what the sum and the row are and the non-obvious rules (why the peer read is blank, why `null` omits the row); French UI copy, English code, comments and docs; no `AGENTS.md`, `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, `docs/references/design/` or `MEMORY.md` edit.
- **WEB-1, WEB-2, WEB-3, WEB-5, A11Y-2, A11Y-3, DS-2, DS-3, DS-4, DS-5.** The page stays server-rendered and works without JavaScript; the row reuses the existing *Ma performance* count rows (`dl.review .review__item`, `dd.review__value.performance-total`) with the tenant's short money (`compactMoney`) and no-break spaces; French copy verbatim from the approved prototype (*Commissions* on Location and Vente alike); amounts through `TenantFormatter`; no new component, variant or token.
- **Exact wording kept:** *Commissions*; `640K\u00A0FCFA`, `36,5M\u00A0FCFA`, `0\u00A0FCFA`; never *frais de service*.
- **Do not change:** the existing *Ma performance* metrics and their definitions (#708); the closed-deals total's cohort and wording; the peer profile's compact *Performance* section (no commissions row); the closure e-mails and the closing record (#941); the closed Mandate page (#942); the live commission estimates (#940); `ndopify-mail`, `ndopify-web`, `ndopify-esignature`, `ndopify-web-core`, `ndopify-cli`; any existing busy-Agent sandbox fixture.

## Review Focus

- **Domain language.** The existing *Ma performance* code and KDoc say "transaction type" where `GLOSSARY.md`'s *Listing type* avoids it (`AgentStats`, `PerformanceRules`, `PerformanceView`); this plan writes the new code, KDoc and copy with *Listing type* (or *Location* / *Vente*) and never renames the existing wording (PRD-009 §5.4 itself says transaction type); a story that renames it is not this one.
- **One figure, one cohort.** The sum reads `T_EARNED_COMMISSION.earned_amount` (#941's recorded net Earned commission) by `agentId`, `listingType` and `closed_at` — never the Mandate's gross `commission_amount`, never recomputed from the Mandate, and never selected by the assignment's `modifiedAt` (PRD-009 D8: *Ma performance*'s existing rows keep their start-event cohorts; only the commissions total selects by closing date). The 12-month cutoff is the same calendar-month instant in UTC as the other rows (`from`), inclusive; `ALL_TIME` passes `null`. A type with no record is `0`, never `null`, when the caller may read the earnings.
- **Null means omit, not zero.** The server returns `0` for an active type with no record (and for an inactive one); `null` only for an older server that omits the field or a caller who may not read the agent's earnings. `PerformanceRules.money` maps `null` to `null` so `PerformanceViews` omits the row instead of showing a false zero, exactly like `closedDealsValue`. An older server omitting both fields must render none of the two money rows.
- **The read gate.** `GET /v1/agents/{id}/stats` is also the peer-view read (#709): `AgentStatsEndpoints` must blank `earnedCommissions` on every row when `AgentAccessService.canSeeEarnings(agent)` is false — another agent, a customer, a peer profile read — and keep it for the agent itself and an admin. The deprecated `/performance` alias shares `response`, so it answers the same. Never gate by the field's presence alone; test own, peer and admin reads at the endpoint, and the predicate at its unit test. The call of `AgentStatsService.get` is unchanged (it computes the rows); the endpoint strips `copy(earnedCommissions = null)`.
- **The peer section stays unchanged.** `AgentStatsSummaryViews` only reads the fields it always read; a test copies fixtures carrying `earnedCommissions` and proves the compact section still renders its three rates and two counts, no *Commissions* row (view and template).
- **The 0 FCFA vs 640K FCFA states.** `PerformanceTemplateTest` fixtures carry `earnedCommissions` (RENTAL_12M 640 000 → `640K\u00A0FCFA`, SALE_12M 36 500 000 → `36,5M\u00A0FCFA`, the approved prototype's samples); an active type with `0` renders `0\u00A0FCFA`; an inactive type renders *Aucune activité* with no counts; a fixture copying `closedDealsValue = null` alone still renders the *Commissions* row (two independent rows), and copying both fields `null` renders neither.
- **The standing prototype fold.** Copy only #943's delta from `git show origin/bir:.bir/prd/009-closing-commission-email/prototype/partner-central/performance.html` and its `assets/css/performance.css`: the *Commissions* rows on the active cards of `last-12-months`, `all-time`, `inactive-type` and `zero-closed`, the `older-server` state block, and the desktop grid rule (`@media (min-width: 640px) { .performance-card .review--reference .review__item { grid-template-columns: minmax(6.5rem, 10rem) minmax(0, 1fr); } }`) — the same rule goes into the production `modules/ndopify-partner-central/src/main/assets/css/performance.css` after `.performance-card .review`. Do **not** copy the PRD prototype's stripped comments or its `README.html`, #942's closed-Mandate samples/JS or #940's rounding. The approved samples show the same *Commissions* totals in both periods; keep them verbatim. In `docs/prototype/partner-central/v2/README.md`, add one row to *Changes from the current prototype* for #943 and, after `## To review #942` and before `## Out of scope, never promised here`, a `## To review #943` note naming `performance.html` (12 months, active with commissions), `?period=all`, `?state=inactive-type`, `?state=zero-closed`, `?state=no-activity`, `?state=unavailable`, `?state=older-server`, and the same URLs at 390 px; never revert #934's, #935's, #936's, #940's or #942's rows or sections.
- **Sandbox truthfulness.** `SandboxAgentStats` mirrors the server's definitions exactly over the world: answered assignments are `ACCEPTED`, `DECLINED` and `EXPIRED` (`PENDING` excluded) joined to their Mandate's status and Listing type; closed-deals value sums `finalPrice` over closed accepted mandates; visits group by their **listing's** Listing type (as `VisitRepository.countByAgentIdSince`); the commissions sum reads `Mandate.earnedCommission.earned.amount` of the agent's CLOSED mandates (the chat-onboarded 3031 has none) selected by `closedAt`. Both types are always returned (RENTAL then SALE) and an unknown type is ignored; the sample `AGENT_ID`'s own read is served, another persona's is the existing 404 (`own(id)`). The busy Agent's totals are RENTAL `542 000` (3029's `150 000` + 3033's `392 000`) and SALE `24 000 000` (3027 and 3028, `12 000 000` each), its closed accepted mandates 2 RENTAL / 2 SALE with `closedDealsValue` `545 000` / `480 000 000`; #934–#936's merged lease-agreement fixtures 3013–3026 are the busy Agent's accepted `UNDER_OFFER` rental mandates, so they count as in-progress mandates (not closed) and leave those closed figures and commissions totals unchanged; every world date is recent, so 12 months and all time are equal. Never change an existing busy-Agent fixture (#934–#936, #942).

---

### Task 1: The stats contract and the server's commissions sum (`ndopify-dto`, `ndopify-server`)

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentStats.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/EarnedCommissionRepository.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentAccessService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/endpoint/AgentStatsEndpoints.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/service/AgentAccessServiceTest.kt`, `.../stats/server/service/AgentStatsServiceTest.kt`, `.../stats/server/endpoint/AgentStatsEndpointTest.kt`, fixture `modules/ndopify-server/src/test/resources/db/test/agent/AgentStatsEndpointTest.sql`

**Interfaces:**
- Consumes: #941's `EarnedCommissionEntity` (`agentId: Long`, `listingType: ListingType`, `closedAt: Date`, `earnedAmount: Long`) and `EarnedCommissionRepository`; existing `AssignmentRepository`, `VisitRepository`, `AgentService.findById(id: Long): AgentEntity`, `AgentEntity.party`, `CallerService`, `AgentStatsEndpoints.response`, `AgentStatsService.get(id, period)`.
- Produces: `AgentStats.earnedCommissions: Long? = null`; `AgentStatsCommissionTotal { val listingType: ListingType; val total: Long }` and `EarnedCommissionRepository.sumEarnedAmountByAgentIdSince(agentId: Long, from: Date?): List<AgentStatsCommissionTotal>`; `AgentAccessService.canSeeEarnings(agent: AgentEntity): Boolean`; `AgentStatsService(private ..., visitDao: VisitRepository, earnedCommissionDao: EarnedCommissionRepository, clock: Clock)` (same `get(agentId, period): List<AgentStats>` signature); `AgentStatsEndpoints(agentService, service, access: AgentAccessService)`.
- Weighed against: a new endpoint `GET /v1/agents/{id}/commissions` (rejected: *Ma performance* already reads `/stats`, one API contract, no new route); returning the total to every caller of `/stats` (rejected: that read is the peer-view read too; PRD-009 §7 keeps an agent's earnings its own); summing `T_MANDATE.finalPrice` or recomputing the rate on read (rejected: PRD-009 D1/D8 — the closing record is the one frozen figure, selected by closing date, legacy closes contributing 0).

**Steps:**
- [ ] **Step 1: Write the failing tests first.**

Add to `AgentAccessServiceTest` (add the imports `kotlin.test.assertFalse` and `kotlin.test.assertTrue`):

```kotlin
    @Test
    fun `canSeeEarnings - the agent itself`() {
        whenever(callerService.findPartyIdOrNull(principal)).thenReturn(100L)

        assertTrue(service.canSeeEarnings(agent))
    }

    @Test
    fun `canSeeEarnings - an admin`() {
        whenever(callerService.isAdmin(principal)).thenReturn(true)

        assertTrue(service.canSeeEarnings(agent))
    }

    @Test
    fun `canSeeEarnings - another agent`() {
        whenever(callerService.findPartyIdOrNull(principal)).thenReturn(200L)

        assertFalse(service.canSeeEarnings(agent))
    }

    @Test
    fun `canSeeEarnings - a caller without a party or an agent without one`() {
        whenever(callerService.findPartyIdOrNull(principal)).thenReturn(null)
        assertFalse(service.canSeeEarnings(agent))
        assertFalse(service.canSeeEarnings(AgentEntity(id = 11, party = PartyEntity())))
    }
```

Add to `AgentStatsServiceTest`: the mock `private val earnedCommissionDao = mock<EarnedCommissionRepository>()`, `service = AgentStatsService(assignmentDao, visitDao, earnedCommissionDao, clock)`, a fixture type

```kotlin
    private data class CommissionTotal(
        override val listingType: ListingType,
        override val total: Long,
    ) : AgentStatsCommissionTotal
```

and, in `emptyAllTime()`, `whenever(earnedCommissionDao.sumEarnedAmountByAgentIdSince(20L, null)).thenReturn(emptyList())`; then the tests:

```kotlin
    @Test
    fun `AC2 - earned commissions sum per listing type by closing date`() {
        val cutoff = Date.from(Instant.parse("2025-12-14T10:00:00Z"))
        val statuses = listOf(AssignmentStatus.ACCEPTED, AssignmentStatus.DECLINED, AssignmentStatus.EXPIRED)
        whenever(assignmentDao.countByAgentIdAndStatusInSince(20L, statuses, cutoff)).thenReturn(emptyList())
        whenever(visitDao.countByAgentIdSince(20L, cutoff)).thenReturn(emptyList())
        whenever(earnedCommissionDao.sumEarnedAmountByAgentIdSince(20L, cutoff)).thenReturn(
            listOf(
                CommissionTotal(ListingType.RENTAL, 245_000L),
                CommissionTotal(ListingType.SALE, 12_000_000L),
            ),
        )
        whenever(assignmentDao.countByAgentIdAndStatusInSince(20L, statuses, null)).thenReturn(emptyList())
        whenever(visitDao.countByAgentIdSince(20L, null)).thenReturn(emptyList())
        whenever(earnedCommissionDao.sumEarnedAmountByAgentIdSince(20L, null)).thenReturn(
            listOf(
                CommissionTotal(ListingType.RENTAL, 425_000L),
                CommissionTotal(ListingType.SALE, 23_500_000L),
            ),
        )

        val recent = service.get(20L, AgentStatsPeriod.LAST_12_MONTHS)
        val all = service.get(20L, AgentStatsPeriod.ALL_TIME)

        assertEquals(245_000L, recent.first().earnedCommissions)
        assertEquals(12_000_000L, recent.last().earnedCommissions)
        assertEquals(425_000L, all.first().earnedCommissions)
        assertEquals(23_500_000L, all.last().earnedCommissions)
        verify(earnedCommissionDao).sumEarnedAmountByAgentIdSince(20L, cutoff)
        verify(earnedCommissionDao).sumEarnedAmountByAgentIdSince(20L, null)
    }

    @Test
    fun `AC3 - a type with no recorded commission returns 0 and an unknown type is ignored`() {
        emptyAllTime()
        whenever(earnedCommissionDao.sumEarnedAmountByAgentIdSince(20L, null)).thenReturn(
            listOf(
                CommissionTotal(ListingType.SALE, 12_000_000L),
                CommissionTotal(ListingType.UNKNOWN, 9_000L),
            ),
        )

        val stats = service.get(20L, AgentStatsPeriod.ALL_TIME)

        assertEquals(0L, stats.first().earnedCommissions)
        assertEquals(12_000_000L, stats.last().earnedCommissions)
    }
```

Add a `T_MANDATE` row, a `T_ASSIGNMENT` row and the `T_EARNED_COMMISSION` rows to `AgentStatsEndpointTest.sql` (after its existing inserts):

```sql
-- 302: agent 30's closed rental mandate, so another agent of the same tenant has a recorded Earned commission.
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, property_category, city_id,
    property_type, rooms, price, price_periodicity_type, currency_code, final_price
) VALUES
    (302, 1, 10, 30, 'CLOSED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', 200000);

INSERT INTO T_ASSIGNMENT(id, tenant_id, mandate_id, agent_id, status, score, created_at, modified_at, expires_at) VALUES
    (32, 1, 302, 30, 'ACCEPTED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00');

-- Recorded Earned commissions (#941): 101/201 closed within 12 months, 108/207 closed 13 months ago, 109 an UNKNOWN
-- listing type (ignored), 302 agent 30's (never agent 20's), 991 Tenant 2's (never Tenant 1's).
INSERT INTO T_EARNED_COMMISSION(
    tenant_id, mandate_id, agent_id, listing_type, closed_at, commission_rate, base, lease_term, currency_code,
    commission_amount, co_brokerage_rate, co_brokerage_share, earned_amount
) VALUES
    (1, 101, 20, 'RENTAL', NOW(), 8.33, 2940000, 12, 'XAF', 245000, NULL, NULL, 245000),
    (1, 108, 20, 'RENTAL', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 13 MONTH), 5.00, 3600000, 12, 'XAF', 180000, NULL, NULL, 180000),
    (1, 201, 20, 'SALE', NOW(), 5.00, 240000000, NULL, 'XAF', 12000000, NULL, NULL, 12000000),
    (1, 207, 20, 'SALE', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 13 MONTH), 5.00, 230000000, NULL, 'XAF', 11500000, NULL, NULL, 11500000),
    (1, 109, 20, 'UNKNOWN', NOW(), 5.00, 1000000, NULL, 'XAF', 50000, NULL, NULL, 50000),
    (1, 302, 30, 'RENTAL', NOW(), 5.00, 150000, 12, 'XAF', 7500, NULL, NULL, 7500),
    (2, 991, 90, 'RENTAL', NOW(), 5.00, 150000, 12, 'XAF', 7500, NULL, NULL, 7500);
```

Add to `AgentStatsEndpointTest` (imports `kotlin.test.assertNull`, `kotlin.test.assertTrue`):

```kotlin
    @Test
    fun `AC2 - the commissions total follows the closing date cohort and sums the agent's records by type`() {
        val recent = stats()
        val all = stats(period = "ALL_TIME")

        assertEquals(245_000L, recent.performances[0].earnedCommissions)
        assertEquals(12_000_000L, recent.performances[1].earnedCommissions)
        assertEquals(425_000L, all.performances[0].earnedCommissions)
        assertEquals(23_500_000L, all.performances[1].earnedCommissions)
    }

    @Test
    fun `AC6 - another caller reads the counts without the earnings and an admin reads them`() {
        userId = 12L
        val peer = stats()

        assertEquals(6, peer.performances[0].answeredAssignments)
        assertNull(peer.performances[0].earnedCommissions)
        assertNull(peer.performances[1].earnedCommissions)

        val own = stats(30L)
        assertEquals(7_500L, own.performances[0].earnedCommissions)
        assertEquals(0L, own.performances[1].earnedCommissions)

        userId = 11L
        val admin = asAdmin { stats() }
        assertEquals(245_000L, admin.performances[0].earnedCommissions)
        assertEquals(12_000_000L, admin.performances[1].earnedCommissions)
    }
```

Update the existing `AgentStatsEndpointTest` cases the new field and fixture row touch:

- `AC1 - the stats response carries the assignment counts and no deprecated offer counts`: add `"earnedCommissions"` to `expectedFields`; assert 12-month `earnedCommissions` 245 000 (first row) and 12 000 000 (last row), and all-time 425 000 / 23 500 000 on both `/stats` and the `/performance` alias.
- `AC3 - the 12-month window selects start events with current state while all time includes everything`: the `expected(...)` helper takes `earnedCommissions: Long` and sets it on `AgentStats`; pass 245 000 / 12 000 000 (recent) and 425 000 / 23 500 000 (all).
- `both types are returned Location then Vente with zeros for an empty type` (`stats(30L)` read as agent 20, a peer read): rental now has 2 answered, 2 accepted, 2 closed, 1 assigned and 1 completed visit, `closedDealsValue` 500 000 and `earnedCommissions` null (assignment 32 and mandate 302 were added; the peer read is blanked); the SALE expectation is `AgentStats(listingType = ListingType.SALE, answeredAssignments = 0, acceptedAssignments = 0, closedDealsValue = 0L, earnedCommissions = null)`.
- `AC2 - another agent of the same tenant may read the aggregate`: add `assertNull(response.performances[0].earnedCommissions)` and `assertNull(response.performances[1].earnedCommissions)`.

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AgentAccessServiceTest,AgentStatsServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: the new tests fail (the class does not compile until Step 3).

- [ ] **Step 3: Implement the DTO, the sum query, the gate and the service.**

In `AgentStats.kt`, add after `closedDealsValue`, and extend the class KDoc (`[earnedCommissions]` is the recorded commissions total):

```kotlin
    /**
     * Raw sum of `earnedAmount` over this type's recorded Earned commissions (#941) whose closing date is in the
     * period, or `0` when the sum is zero or the type is inactive; `null` only when an older server omits the field
     * or the caller may not read the agent's earnings (not the agent itself nor an admin). A closed mandate that
     * recorded none (its contract stated no rate, or it closed before the record existed) contributes nothing.
     */
    val earnedCommissions: Long? = null,
```

In `EarnedCommissionRepository.kt` (created by #941), add the projection above the interface and the query method inside it (imports `com.wutsi.ndopify.listing.dto.ListingType`, `org.springframework.data.jpa.repository.Query`, `java.util.Date`):

```kotlin
/** Sum of an agent's recorded Earned commissions, by Listing type. */
interface AgentStatsCommissionTotal {
    val listingType: ListingType
    val total: Long
}
```

```kotlin
    /**
     * Sums `earnedAmount` of the agent's recorded Earned commissions in [from] (the closing timestamp,
     * [EarnedCommissionEntity.closedAt]) or later; null means all time. Grouped by Listing type; tenant-filtered by
     * Hibernate (no row of another Tenant is counted).
     */
    @Query(
        "SELECT e.listingType AS listingType, COALESCE(SUM(e.earnedAmount), 0) AS total " +
            "FROM EarnedCommissionEntity e " +
            "WHERE e.agentId = :agentId AND (:from IS NULL OR e.closedAt >= :from) " +
            "GROUP BY e.listingType"
    )
    fun sumEarnedAmountByAgentIdSince(agentId: Long, from: Date?): List<AgentStatsCommissionTotal>
```

In `AgentAccessService`, add:

```kotlin
    /**
     * Whether the caller may read an agent's earnings — its recorded Earned commissions total (PRD-009 §7): the
     * agent itself (the caller's party is the agent's) or an admin ([CallerService.isAdmin]). Never another agent,
     * a customer nor a peer profile view. 401 AUTH_UNAUTHORIZED without a token.
     */
    fun canSeeEarnings(agent: AgentEntity): Boolean {
        val principal = callerService.getPrincipal()
        if (callerService.isAdmin(principal)) {
            return true
        }
        val partyId = callerService.findPartyIdOrNull(principal)
        return agent.party.id != null && partyId == agent.party.id
    }
```

In `AgentStatsService`: add the constructor parameter `private val earnedCommissionDao: EarnedCommissionRepository,` after `visitDao` (import `EarnedCommissionRepository`), and in `get`, after the assignments/visits loops:

```kotlin
        earnedCommissionDao.sumEarnedAmountByAgentIdSince(agentId, from).forEach { row ->
            val counts = counts(row.listingType, rental, sale) ?: return@forEach
            counts.earnedCommissions += row.total
        }
```

and set `earnedCommissions = earnedCommissions` in `Counts.toStats(...)`, adding `var earnedCommissions = 0L` to `Counts`. Update the class KDoc: the definitions paragraph adds that the commissions total is the raw sum of `earnedAmount` over the agent's recorded Earned commissions (#941) of the Listing type, selected by closing date (`closedAt`) at or after the period cutoff (the existing rows keep their start-event cohorts) and `0` when none; another agent's, another Tenant's and an unknown Listing type's records never count.

In `AgentStatsEndpoints`: add the constructor parameter `private val access: AgentAccessService,` (import `com.wutsi.ndopify.agent.server.service.AgentAccessService`), and in `response`:

```kotlin
        val agent = agentService.findById(id)
        val performances = service.get(id, requested).let { rows ->
            if (access.canSeeEarnings(agent)) rows else rows.map { it.copy(earnedCommissions = null) }
        }
        return GetAgentStatsResponse(
            period = requested,
            performances = performances,
        )
```

and its KDoc: the stats answer the agent's recorded Earned commissions total to the agent itself (or an admin) only — `null` on every row for another caller (the peer-view read).

- [ ] **Step 4: Run** `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AgentAccessServiceTest,AgentStatsServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: PASS. Then, with the local MySQL (`AGENTS.md` *Environment Setup*), `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AgentStatsEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: PASS.

---

### Task 2: *Ma performance*'s Commissions row and the standing prototype fold (`ndopify-partner-central`, `docs/prototype/partner-central/v2`)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceCopy.kt`, `PerformanceRules.kt`, `PerformanceViews.kt`, `PerformanceView.kt`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/performance.css`
- Fold: `docs/prototype/partner-central/v2/performance.html`, `docs/prototype/partner-central/v2/assets/css/performance.css`, `docs/prototype/partner-central/v2/README.md`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceRulesTest.kt`, `PerformanceViewsTest.kt`, `PerformanceTemplateTest.kt`, `PerformanceViewFixtures.kt`; `.../ui/agent/AgentStatsSummaryViewsTest.kt`, `AgentProfileTemplateTest.kt`

**Interfaces:**
- Consumes: `AgentStats.earnedCommissions` (Task 1); the existing `PerformanceViews.counts`, `PerformanceCountView(label, value, total)`, `PerformanceCopy.COMMISSIONS` of the new constant and `formatter.compactMoney(amount)`.
- Produces: `PerformanceCopy.COMMISSIONS = "Commissions"`; `PerformanceRules.money(value: Long?, formatter: TenantFormatter): String?` (renamed from `total`); `PerformanceViews.counts` appending `PerformanceCountView(PerformanceCopy.COMMISSIONS, money, total = true)` right after the closed-deals total, before *Visites réalisées*, only when `earnedCommissions` is non-null. No template, JS or view-model signature change.
- Weighed against: a new `PerformanceCountView` flag or a separate commissions section (rejected: the row is another `total` count row of the same list, as the prototype shows); formatting in the template (rejected: the view model holds every formatted value); keeping `PerformanceRules.total` and adding a second identical helper for commissions (rejected: one optional-total formatter).

**Steps:**
- [ ] **Step 1: Write the failing tests first.**

In `PerformanceViewFixtures`, add to each fixture: `RENTAL_12M.earnedCommissions = 640_000L`, `SALE_12M = 36_500_000L`, `RENTAL_ALL_TIME = 1_000_000L`, `SALE_ALL_TIME = 40_000_000L`, `ZERO_RENTAL = 0L`, `ZERO_SALE = 0L`, `VISITS_ONLY = 0L`.

In `PerformanceRulesTest`, update the `PerformanceRules.total(...)` calls to `PerformanceRules.money(...)` (same expected strings: `18M\u00A0FCFA`, `1,2M\u00A0FCFA`, `0\u00A0FCFA`, `null`).

In `PerformanceViewsTest`, update every exact `counts` list and the `.single { it.total }` lookups for the new row, and add:

```kotlin
    @Test
    fun `AC1 - the commissions total sits after the closed-deals total before the visits`() {
        val view = PerformanceViews.of(listOf(RENTAL_12M, SALE_12M), AgentStatsPeriod.LAST_12_MONTHS, formatter)

        val rental = view.types[0]
        assertEquals(
            listOf(
                PerformanceCountView("Mandats pris en charge", "7"),
                PerformanceCountView("En cours", "2"),
                PerformanceCountView("Annulés", "1"),
                PerformanceCountView("Clôturés", "4"),
                PerformanceCountView("Total des locations", "18M\u00A0FCFA", true),
                PerformanceCountView("Commissions", "640K\u00A0FCFA", true),
                PerformanceCountView("Visites réalisées", "11"),
            ),
            rental.counts,
        )
        val sale = view.types[1]
        assertEquals(
            listOf("Mandats pris en charge", "En cours", "Annulés", "Clôturés", "Total des ventes", "Commissions", "Visites réalisées"),
            sale.counts.map { it.label },
        )
        assertEquals("36,5M\u00A0FCFA", sale.counts.single { it.label == PerformanceCopy.COMMISSIONS }.value)
        assertTrue(sale.counts.single { it.label == PerformanceCopy.COMMISSIONS }.total)
    }

    @Test
    fun `AC2 - the commissions total follows the selected period`() {
        val recent = PerformanceViews.of(listOf(RENTAL_12M, SALE_12M), AgentStatsPeriod.LAST_12_MONTHS, formatter)
        val all = PerformanceViews.of(listOf(RENTAL_ALL_TIME, SALE_ALL_TIME), AgentStatsPeriod.ALL_TIME, formatter)

        assertEquals(
            PerformanceCountView("Commissions", "640K\u00A0FCFA", true),
            recent.types[0].counts.single { it.label == PerformanceCopy.COMMISSIONS },
        )
        assertEquals(
            PerformanceCountView("Commissions", "1M\u00A0FCFA", true),
            all.types[0].counts.single { it.label == PerformanceCopy.COMMISSIONS },
        )
        assertEquals(
            PerformanceCountView("Commissions", "40M\u00A0FCFA", true),
            all.types[1].counts.single { it.label == PerformanceCopy.COMMISSIONS },
        )
    }

    @Test
    fun `AC3 - an active type with no recorded commission shows the zero total`() {
        val view = PerformanceViews.of(
            listOf(VISITS_ONLY, SALE_12M.copy(earnedCommissions = 0L)),
            AgentStatsPeriod.LAST_12_MONTHS,
            formatter,
        )

        assertEquals(
            PerformanceCountView("Commissions", "0\u00A0FCFA", true),
            view.types[0].counts.single { it.label == PerformanceCopy.COMMISSIONS },
        )
        assertEquals(
            PerformanceCountView("Commissions", "0\u00A0FCFA", true),
            view.types[1].counts.single { it.label == PerformanceCopy.COMMISSIONS },
        )
    }

    @Test
    fun `AC4 - an inactive type keeps no counts and an omitted earnedCommissions omits the commissions row`() {
        val inactive = PerformanceViews.of(listOf(RENTAL_12M, ZERO_SALE), AgentStatsPeriod.LAST_12_MONTHS, formatter)
        assertEquals(emptyList(), inactive.types[1].counts)
        assertTrue(inactive.types[1].counts.none { it.label == PerformanceCopy.COMMISSIONS })

        val older = PerformanceViews.of(
            listOf(RENTAL_12M.copy(earnedCommissions = null), SALE_12M.copy(earnedCommissions = null)),
            AgentStatsPeriod.LAST_12_MONTHS,
            formatter,
        )
        assertEquals(
            PerformanceCountView("Total des locations", "18M\u00A0FCFA", true),
            older.types[0].counts.single { it.total },
        )
        assertTrue(older.types[0].counts.none { it.label == PerformanceCopy.COMMISSIONS })
        assertTrue(older.types[1].counts.none { it.label == PerformanceCopy.COMMISSIONS })
    }
```

and rewrite `AC4 - an omitted closedDealsValue omits the total row instead of a false zero` to copy both fields (`closedDealsValue = null, earnedCommissions = null`), keeping its assertions (5 counts, no total row, no `Total des`, no `0\u00A0FCFA`). Update the existing tests' expected lists: `AC5` (rental and sale counts with the Commissions row: `640K\u00A0FCFA`, `36,5M\u00A0FCFA`), `AC2 - Ma performance shows the acceptance rate...` (rental counts), `AC1 - each active card carries the tenant-formatted total after Clôturés` (label-based `single { it.label == PerformanceCopy.TOTAL_RENTAL }` and `indexOfFirst { it.label == PerformanceCopy.TOTAL_RENTAL }`; add the commissions row's position), `AC2 - the total changes with the selected period...` (`single { it.label == PerformanceCopy.TOTAL_RENTAL }` / `TOTAL_SALE`, not `single { it.total }`), `AC3 - zero closed...` (`single { it.label == PerformanceCopy.TOTAL_RENTAL }`; add `Commissions` `0\u00A0FCFA`), `AC2 - the total changes...` all-time rental `1M\u00A0FCFA` commissions.

In `PerformanceTemplateTest`, add a helper beside `countValue` (it uses `wholeText()`, which keeps the no-break spaces already pinned by the existing tests — `countValue`'s `.text()` turns them into plain spaces):

```kotlin
    private fun money(card: Element, label: String): String? =
        card.select("dl.review .review__item")
            .firstOrNull { it.selectFirst(".review__term")?.text() == label }
            ?.selectFirst(".review__value")
            ?.wholeText()
```

and the tests:

```kotlin
    @Test
    fun `AC1 - the Commissions row follows the closed-deals total with the tenant's short money`() {
        val page = render()

        val rental = page.selectFirst("#performance-RENTAL-card")!!
        assertEquals(
            listOf(
                "Mandats pris en charge",
                "En cours",
                "Annulés",
                "Clôturés",
                "Total des locations",
                "Commissions",
                "Visites réalisées",
            ),
            countTerms(rental),
        )
        assertEquals(
            listOf("7", "2", "1", "4", "18M\u00A0FCFA", "640K\u00A0FCFA", "11"),
            countValues(rental),
        )
        val commissions = rental.select("dd.performance-total")[1]
        assertEquals("Commissions", commissions.previousElementSibling()?.text())
        assertEquals("640K\u00A0FCFA", commissions.wholeText())

        val sale = page.selectFirst("#performance-SALE-card")!!
        assertEquals(
            listOf("Mandats pris en charge", "En cours", "Annulés", "Clôturés", "Total des ventes", "Commissions", "Visites réalisées"),
            countTerms(sale),
        )
        assertEquals(
            listOf("5", "2", "1", "2", "125M\u00A0FCFA", "36,5M\u00A0FCFA", "4"),
            countValues(sale),
        )
    }

    @Test
    fun `AC2 - Tout le temps recomputes the Commissions row`() {
        val all = render("/performance?period=all")

        assertEquals("1M\u00A0FCFA", money(all.selectFirst("#performance-RENTAL-card")!!, "Commissions"))
        assertEquals("40M\u00A0FCFA", money(all.selectFirst("#performance-SALE-card")!!, "Commissions"))
    }

    @Test
    fun `AC3 - an active type with no recorded commission shows 0 FCFA`() {
        doReturn(GetAgentStatsResponse(AgentStatsPeriod.LAST_12_MONTHS, listOf(VISITS_ONLY, ZERO_SALE)))
            .whenever(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)

        val rental = render().selectFirst("#performance-RENTAL-card")!!

        assertEquals("0\u00A0FCFA", money(rental, "Commissions"))
        assertEquals("Total des locations", rental.select("dd.performance-total")[0].previousElementSibling()?.text())
        assertEquals("Commissions", rental.select("dd.performance-total")[1].previousElementSibling()?.text())
    }

    @Test
    fun `AC4 - an older server omitting earnedCommissions shows no Commissions row`() {
        doReturn(
            GetAgentStatsResponse(
                AgentStatsPeriod.LAST_12_MONTHS,
                listOf(RENTAL_12M.copy(earnedCommissions = null), SALE_12M.copy(earnedCommissions = null)),
            ),
        ).whenever(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)

        val page = render()
        val rental = page.selectFirst("#performance-RENTAL-card")!!

        assertEquals(
            listOf("Mandats pris en charge", "En cours", "Annulés", "Clôturés", "Total des locations", "Visites réalisées"),
            countTerms(rental),
        )
        assertFalse(page.text().contains("Commissions"))
    }
```

and update the existing `PerformanceTemplateTest` expectations: `AC5 - active Location and Vente cards...` (rental 11 rows / 7 counts, labels and values with the Commissions row), `AC1 - active cards show the bold tenant-formatted total after Clôturés` (`dd.performance-total` 4 rows, values `18M\u00A0FCFA`, `640K\u00A0FCFA`, `125M\u00A0FCFA`, `36,5M\u00A0FCFA`; the terms lists include `Commissions`), `AC3 - zero closed shows 0 FCFA while inactive shows no total` (the first `dd.performance-total` is still `Total des locations`; add `money(rental, "Commissions") == "0\u00A0FCFA"` and `sale.selectFirst("dd.performance-total") == null` still), `AC4 - an older server omitting closedDealsValue shows no total row or false zero` (copy `closedDealsValue = null, earnedCommissions = null`; add `assertFalse(page.text().contains("Commissions"))`), `AC5 - the default render is complete without JavaScript` (4 `dd.performance-total` rows and their values), `AC3 - the renamed stats response renders the Ma performance rates, counts and total` (rental/sale value lists add `640K\u00A0FCFA` / `36,5M\u00A0FCFA`).

In `AgentStatsSummaryViewsTest`, add:

```kotlin
    @Test
    fun `AC6 - the compact Performance section never shows commissions`() {
        val view = summary(
            performances = listOf(
                RENTAL_12M.copy(earnedCommissions = 640_000L),
                SALE_12M.copy(earnedCommissions = 36_500_000L),
            ),
        )

        assertEquals(
            listOf(
                AgentStatsCountView("Mandats clôturés", "8"),
                AgentStatsCountView("Visites réalisées", "18"),
            ),
            view.types[0].counts,
        )
        assertTrue(view.types.flatMap { it.counts }.none { it.label == PerformanceCopy.COMMISSIONS })
    }
```

and in `AgentProfileTemplateTest`'s `AC5 - the compact Performance section shows no total value`, copy `earnedCommissions = 640_000L` / `36_500_000L` onto the rows and add `assertFalse(section.text().contains("Commissions"))`; add `"Commissions"` to the forbidden labels of `AC2 - active Location and Vente cards show the three rates and the two counts`.

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='PerformanceRulesTest,PerformanceViewsTest,PerformanceTemplateTest,AgentStatsSummaryViewsTest,AgentProfileTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: the new tests fail (the fixtures and model lack the commissions row until Step 3; `PerformanceRules.money` does not exist).

- [ ] **Step 3: Implement the view, the CSS and fold the standing prototype.**

`PerformanceCopy.kt`: add `const val COMMISSIONS = "Commissions"` after `TOTAL_SALE`.

`PerformanceRules.kt`: rename `total` to `money` with the KDoc: "The tenant-formatted short money of an optional money total (the closed-deals total, the commissions total): `null` when the server omitted the field (an older server) or the caller may not read the earnings, so the view omits the row instead of showing a false zero; `0` formats as the tenant's zero." Update the object's KDoc to name both totals.

`PerformanceViews.kt`: in `counts()`, rename the call to `PerformanceRules.money(performance.closedDealsValue, formatter)` and add after the closed-deals total, before the completed-visits row:

```kotlin
        val commissions = PerformanceRules.money(performance.earnedCommissions, formatter)
        if (commissions != null) {
            counts += PerformanceCountView(
                label = PerformanceCopy.COMMISSIONS,
                value = commissions,
                total = true,
            )
        }
```

Update the object's KDoc: an active type's counts include the closed-deals total after `Clôturés` and the commissions total right after it, each only when its field on `AgentStats` is non-null: `null` means an older server omitted the field (or the caller may not read the agent's earnings), so the row is omitted instead of showing a false zero; a non-null `0` renders the formatted zero total.

`PerformanceView.kt`: `PerformanceCountView`'s KDoc: `[total]` marks the key money rows — the closed-deals total after `Clôturés` and the commissions total after it; it is false for the count rows.

Production CSS: in `modules/ndopify-partner-central/src/main/assets/css/performance.css`, after `.performance-card .review { margin-top: 0; }`:

```css
/* Two cards share the column: a narrower term column leaves the totals their room from 640px. */
@media (min-width: 640px) {
    .performance-card .review--reference .review__item {
        grid-template-columns: minmax(6.5rem, 10rem) minmax(0, 1fr);
    }
}
```

Then fold only #943's delta into the standing prototype:

- `docs/prototype/partner-central/v2/performance.html`, from `git show origin/bir:.bir/prd/009-closing-commission-email/prototype/partner-central/performance.html`: add the `<dt class="review__term">Commissions</dt><dd class="review__value performance-total">…</dd>` item right after `Total des locations` / `Total des ventes`, before `Visites réalisées`, in `last-12-months` (Location `640K&nbsp;FCFA`, Vente `36,5M&nbsp;FCFA`), `all-time` (the same two samples), `inactive-type` (Location `640K&nbsp;FCFA`; Vente keeps `Aucune activité`) and `zero-closed` (Location `0&nbsp;FCFA`); add the `older-server` state block (both cards with no Commissions row) hidden as the PRD prototype has it; update the page's header comment to list `older-server` among the states.
- `docs/prototype/partner-central/v2/assets/css/performance.css`: add the same media rule after `.performance-card .review { margin-top: 0; }`, keeping the file's comments.
- `docs/prototype/partner-central/v2/README.md`: one row in *Changes from the current prototype* for #943 (the *Commissions* row after *Total des locations* / *Total des ventes*, the zero and inactive states, the omitted row from an older server, the desktop grid rule), and a `## To review #943` section after `## To review #942` and before `## Out of scope, never promised here` with a table of the URLs above; never revert #934's, #935's, #936's, #940's or #942's rows or sections.

- [ ] **Step 4: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='PerformanceRulesTest,PerformanceViewsTest,PerformanceTemplateTest,AgentStatsSummaryViewsTest,AgentProfileTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: PASS; then `mvn -Pfast -pl modules/ndopify-partner-central -am test` for the module's whole suite (page-script tests unchanged).

---

### Task 3: The sandbox's persona stats and commissions (`ndopify-sandbox`)

**Files:**
- Create: `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxAgentStats.kt`
- Modify: `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/endpoint/AgentEndpoints.kt`
- Test: `modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/world/SandboxAgentStatsTest.kt` (new), `.../sandbox/endpoint/AgentEndpointsTest.kt`

**Interfaces:**
- Consumes: `SandboxWorld.startedAt`; `SandboxMandates.mandates` and `SandboxMandates.assignments`; `SandboxVisitsAndOffers.visits`; `SandboxListings.listing(id: Long): Listing?` (`Listing.listingType`); #942's `Mandate.earnedCommission: EarnedCommission?` (`EarnedCommission.earned: Money`, `Money.amount: Long`); `AgentEndpoints.stats`, `AgentEndpoints.own(id)`.
- Produces: `SandboxAgentStats(world: SandboxWorld, mandates: SandboxMandates, listings: SandboxListings, visitsAndOffers: SandboxVisitsAndOffers)` with `of(agentId: Long, period: AgentStatsPeriod): List<AgentStats>`; `AgentEndpoints(private ..., agentStats: SandboxAgentStats)` whose `stats` answers `GetAgentStatsResponse(period = requested, performances = agentStats.of(agent.id, requested))`.
- Weighed against: returning commissions alone without the other counts (rejected: an active type needs its activity counts and a card renders every row; an `earnedCommissions`-only row would keep the type inactive and show no row); duplicating only the commissions sum in the endpoint (rejected: the sandbox mirrors `AgentStatsService`'s definitions from its world, as `ListingStats` does for listings); adding a 13-month-old closed record to demonstrate the period cutoff (rejected: every sandbox fixture is recent and a closed deal needs its whole Deal; `AgentStatsServiceTest`/`AgentStatsEndpointTest` pin the cohort).

**Steps:**
- [ ] **Step 1: Write the failing sandbox tests first.**

Add `SandboxAgentStatsTest`:

```kotlin
package com.wutsi.ndopify.sandbox.world

import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateStatus
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SandboxAgentStatsTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-18T22:30:00Z"), ZoneOffset.UTC)
    private val world = SandboxWorld(clock)
    private val mandates = SandboxMandates(world, Personas(world))
    private val listings = SandboxListings(world, mandates)
    private val visitsAndOffers = SandboxVisitsAndOffers(world, mandates, listings)
    private val stats = SandboxAgentStats(world, mandates, listings, visitsAndOffers)

    private fun rows(period: AgentStatsPeriod = AgentStatsPeriod.LAST_12_MONTHS) =
        stats.of(Personas.BUSY_AGENT_ID, period)

    @Test
    fun `AC7 - the busy agent's commissions total per type comes from its recorded Earned commissions`() {
        val rental = rows().first()
        val sale = rows().last()

        // 3029 (co-brokered listing, earned 150 000) + 3033 (buyer's rental, earned 392 000), the no-rate 3031 none
        assertEquals(542_000L, rental.earnedCommissions)
        // 3027 and 3028, the same-agent close, 12 000 000 each
        assertEquals(24_000_000L, sale.earnedCommissions)
        assertEquals(ListingType.RENTAL, rental.listingType)
        assertEquals(ListingType.SALE, sale.listingType)
        assertEquals(rental.earnedCommissions, rows(AgentStatsPeriod.ALL_TIME).first().earnedCommissions)
        assertEquals(sale.earnedCommissions, rows(AgentStatsPeriod.ALL_TIME).last().earnedCommissions)
    }

    @Test
    fun `AC7 - the busy agent's counts follow the server's definitions over its world`() {
        val rental = rows().first()
        val sale = rows().last()

        assertTrue(rental.answeredAssignments > 0 && rental.acceptedAssignments > 0)
        assertTrue(sale.answeredAssignments > 0 && sale.acceptedAssignments > 0)
        assertEquals(rental.mandatesTakenOn, rental.inProgressMandates + rental.cancelledMandates + rental.closedMandates)
        assertEquals(sale.mandatesTakenOn, sale.inProgressMandates + sale.cancelledMandates + sale.closedMandates)
        // 3029 and 3033 closed with an accepted assignment (the chat-onboarded 3031 has none); 3027 and 3028 for the sale
        assertEquals(2, rental.closedMandates)
        assertEquals(2, sale.closedMandates)
        assertEquals(545_000L, rental.closedDealsValue)
        assertEquals(480_000_000L, sale.closedDealsValue)

        // The chat-onboarded closed rental listing 3031 states no rate: no contract, no recorded Earned commission
        val noRate = mandates.mandates.single { it.id == SandboxMandates.CLOSED_NO_RATE_LISTING }
        assertEquals(MandateStatus.CLOSED, noRate.status)
        assertNull(noRate.contractId)
        assertNull(noRate.earnedCommission)
    }

    @Test
    fun `AC7 - the new agent reads zero-filled inactive rows`() {
        val rows = stats.of(Personas.NEW_AGENT_ID, AgentStatsPeriod.LAST_12_MONTHS)

        assertEquals(listOf(ListingType.RENTAL, ListingType.SALE), rows.map { it.listingType })
        rows.forEach { row ->
            assertEquals(0, row.answeredAssignments)
            assertEquals(0, row.mandatesTakenOn)
            assertEquals(0, row.assignedVisits)
            assertEquals(0L, row.closedDealsValue)
            assertEquals(0L, row.earnedCommissions)
        }
    }
}
```

and in `AgentEndpointsTest`: update `AC2 - the new agent is verified and owns nothing` to expect two zero-filled inactive rows (`listOf(ListingType.RENTAL, ListingType.SALE)`, `answeredAssignments` 0, `earnedCommissions` 0), and add:

```kotlin
    @Test
    fun `AC7 - the busy agent reads its commissions total per type on both periods`() {
        val token = signIn(Personas.BUSY_AGENT)

        for (period in listOf("LAST_12_MONTHS", "ALL_TIME")) {
            val stats = get("/v1/agents/1003/stats?period=$period", token, GetAgentStatsResponse::class.java)

            assertEquals(200, stats.statusCode.value())
            assertEquals(
                listOf(ListingType.RENTAL, ListingType.SALE),
                stats.body!!.performances.map { it.listingType },
            )
            assertEquals(542_000L, stats.body!!.performances[0].earnedCommissions, period)
            assertEquals(24_000_000L, stats.body!!.performances[1].earnedCommissions, period)
        }
    }
```

(imports `ListingType`.) The `AC7 - another persona's agent is not found` and `AC6 - the agent held as data...` cases keep their 404.

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-sandbox -am test -Dtest='SandboxAgentStatsTest,AgentEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: the new tests fail (`SandboxAgentStats` does not exist; the endpoint still answers an empty list).

- [ ] **Step 3: Implement `SandboxAgentStats` and wire `AgentEndpoints`.**

Create `SandboxAgentStats.kt`:

```kotlin
package com.wutsi.ndopify.sandbox.world

import com.wutsi.ndopify.agent.dto.AgentStats
import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.visit.dto.VisitStatus
import org.springframework.stereotype.Component
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Date

/**
 * The signed-in persona's agent stats as `ndopify-server`'s `AgentStatsService` computes them (#708, #943), from the
 * world: the agent's answered assignments (ACCEPTED, DECLINED, EXPIRED) and their mandates' current status, the visits
 * assigned to it grouped by their listing's Listing type, the sum of `finalPrice` over its closed accepted mandates,
 * and the sum of the Earned commissions recorded at Closing (#942's `Mandate.earnedCommission`) selected by closing
 * date. `LAST_12_MONTHS` cuts at 12 calendar months before the start in UTC (inclusive); `ALL_TIME` passes no cutoff.
 * Location then Vente, always both, zero-filled; an unknown Listing type is ignored.
 */
@Component
class SandboxAgentStats(
    private val world: SandboxWorld,
    private val mandates: SandboxMandates,
    private val listings: SandboxListings,
    private val visitsAndOffers: SandboxVisitsAndOffers,
) {
    fun of(agentId: Long, period: AgentStatsPeriod): List<AgentStats> {
        val from = if (period == AgentStatsPeriod.ALL_TIME) {
            null
        } else {
            Date.from(ZonedDateTime.ofInstant(world.startedAt, ZoneOffset.UTC).minusMonths(12).toInstant())
        }
        val byType = mapOf(ListingType.RENTAL to Counts(), ListingType.SALE to Counts())
        val mandatesById = mandates.mandates.associateBy { it.id }
        mandates.assignments
            .filter {
                it.agentId == agentId && it.status in ANSWERED_STATUSES &&
                    (from == null || !it.modifiedAt.before(from))
            }
            .forEach { assignment ->
                val mandate = mandatesById[assignment.mandateId] ?: return@forEach
                val counts = byType[mandate.listingType] ?: return@forEach
                counts.answeredAssignments++
                if (assignment.status == AssignmentStatus.ACCEPTED) {
                    counts.acceptedAssignments++
                    counts.mandatesTakenOn++
                    when (mandate.status) {
                        MandateStatus.CLOSED -> {
                            counts.closedMandates++
                            counts.closedDealsValue += mandate.finalPrice ?: 0L
                        }
                        MandateStatus.CANCELLED -> counts.cancelledMandates++
                        else -> counts.inProgressMandates++
                    }
                }
            }
        visitsAndOffers.visits
            .filter { it.agentId == agentId && (from == null || !it.createdAt.before(from)) }
            .forEach { visit ->
                val type = listings.listing(visit.listingId)?.listingType ?: return@forEach
                val counts = byType[type] ?: return@forEach
                counts.assignedVisits++
                if (visit.status == VisitStatus.COMPLETED) {
                    counts.completedVisits++
                }
            }
        mandates.mandates
            .filter {
                it.agentId == agentId && it.status == MandateStatus.CLOSED &&
                    (from == null || it.closedAt?.let { closedAt -> !closedAt.before(from) } == true)
            }
            .forEach { mandate ->
                val counts = byType[mandate.listingType] ?: return@forEach
                counts.earnedCommissions += mandate.earnedCommission?.let { it.earned.amount } ?: 0L
            }
        return listOf(
            byType.getValue(ListingType.RENTAL).toStats(ListingType.RENTAL),
            byType.getValue(ListingType.SALE).toStats(ListingType.SALE),
        )
    }

    private class Counts {
        var answeredAssignments = 0
        var acceptedAssignments = 0
        var mandatesTakenOn = 0
        var inProgressMandates = 0
        var cancelledMandates = 0
        var closedMandates = 0
        var assignedVisits = 0
        var completedVisits = 0
        var closedDealsValue = 0L
        var earnedCommissions = 0L

        fun toStats(type: ListingType) = AgentStats(
            listingType = type,
            answeredAssignments = answeredAssignments,
            acceptedAssignments = acceptedAssignments,
            mandatesTakenOn = mandatesTakenOn,
            inProgressMandates = inProgressMandates,
            cancelledMandates = cancelledMandates,
            closedMandates = closedMandates,
            assignedVisits = assignedVisits,
            completedVisits = completedVisits,
            closedDealsValue = closedDealsValue,
            earnedCommissions = earnedCommissions,
        )
    }

    private companion object {
        val ANSWERED_STATUSES =
            listOf(AssignmentStatus.ACCEPTED, AssignmentStatus.DECLINED, AssignmentStatus.EXPIRED)
    }
}
```

In `AgentEndpoints`: add the constructor parameter `private val agentStats: SandboxAgentStats,` (import `com.wutsi.ndopify.sandbox.world.SandboxAgentStats`), and replace `stats`:

```kotlin
    @GetMapping("/{id}/stats")
    fun stats(
        @PathVariable id: Long,
        @RequestParam(required = false) period: AgentStatsPeriod?,
    ): GetAgentStatsResponse {
        val agent = own(id)
        val requested = period ?: AgentStatsPeriod.LAST_12_MONTHS
        return GetAgentStatsResponse(period = requested, performances = agentStats.of(agent.id, requested))
    }
```

and its KDoc: the stats are the signed-in persona's own, built from the world.

- [ ] **Step 4: Run** `mvn -Pfast -pl modules/ndopify-sandbox -am test -Dtest='SandboxAgentStatsTest,AgentEndpointsTest,ServerRouteParityTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: PASS.

---

### Task 4: Verify the touched modules

- [ ] **Step 1:** From the repository root run `python3 ~/.bir/kit/scripts/verify.py format dto`, `format server`, `format partner-central` and `format sandbox`, then `compile dto`, `compile server`, `compile partner-central` and `compile sandbox`.
- [ ] **Step 2:** Run `python3 ~/.bir/kit/scripts/verify.py full dto`, `full server` (with the local MySQL and SMTP), `full partner-central` and `full sandbox`. Expected: every module suite, ktlint and the coverage gate pass.
- [ ] **Step 3:** Confirm the tree has no leftover `.bir/` record, no `GLOSSARY.md`, `PRODUCT.md`, `MEMORY.md` or `AGENTS.md` change; the developer adds `MEMORY.md` only if this story taught a lesson with no other home. Confirm the standing prototype fold touched only `performance.html`, `assets/css/performance.css` and `README.md` (no `README.html`, no `partner-central.js`, no #934–#936, #940 or #942 row reverted).

---

## QA

```yaml
- ac: AC1
  type: manual
  title: "Each active card shows the Commissions total after the closed-deals total"
  as: busy-agent
  start: "partner-central: /performance"
  steps:
    - Sign in as the busy agent and open /performance
    - On the Location card, read the rows after Clôturés
    - On the Vente card, read the rows after Clôturés
  expect:
    - On Location, Commissions sits immediately after Total des locations and before Visites réalisées, reading 542K FCFA (the co-brokered listing 3029's 150 000 FCFA earned plus the buyer's rental 3033's 392 000 FCFA earned)
    - On Vente, Commissions sits immediately after Total des ventes and before Visites réalisées, reading 24M FCFA (the same-agent close 3027 and 3028, 12 000 000 FCFA earned each)
    - Both Commissions values are bold like Total des locations / Total des ventes
    - The Commissions row appears on Location and Vente alike, never the words frais de service
  prototype: .bir/prd/009-closing-commission-email/prototype/partner-central/performance.html
  note: The sandbox serves the busy agent's stats from its world with #942's recorded Earned commissions; PerformanceViewsTest and PerformanceTemplateTest pin the row's position, wording and short money; AgentStatsEndpointTest pins the closing-date cohort (a commission closed 13 months ago counts only in ALL_TIME).
- ac: AC2
  type: covered
  title: "The commissions total sums the Agent's recorded Earned commissions by Listing type and closing date in the period"
  note: AgentStatsServiceTest and AgentStatsEndpointTest pin the per-type sum of earned_amount, the 12-month closing-date cutoff (inclusive, 13 months ago excluded) versus ALL_TIME, the unknown Listing type ignored, and another Agent's row of the same Tenant and the other Tenant's row never counted; PerformanceViewsTest and PerformanceTemplateTest pin the row following the selected period.
- ac: AC3
  type: covered
  title: "An active type with no recorded commission shows the zero total"
  note: AgentStatsEndpointTest pins a type with no record returning 0; PerformanceViewsTest and PerformanceTemplateTest pin the active type's Commissions row reading 0 FCFA (the sandbox has no active type without commissions).
- ac: AC4
  type: manual
  title: "An inactive type keeps Aucune activité and shows no Commissions row"
  as: new-agent
  start: "partner-central: /performance"
  steps:
    - Sign in as the new agent and open /performance
    - Read the Location and Vente cards
  expect:
    - The Location card reads Aucune activité and shows no Commissions row
    - The Vente card reads Aucune activité and shows no Commissions row
    - The info alert reads Pas encore d'activité sur cette période
  prototype: .bir/prd/009-closing-commission-email/prototype/partner-central/performance.html
  note: The sandbox's new agent owns nothing, so both types are inactive; PerformanceViewsTest and PerformanceTemplateTest pin that an inactive type renders no counts and no Commissions row.
- ac: AC5
  type: covered
  title: "A read from an older server omits the Commissions row"
  note: PerformanceViewsTest and PerformanceTemplateTest pin that an omitted earnedCommissions omits the Commissions row with no false zero while the closed-deals total stays; the state cannot be produced against a deployed server.
- ac: AC6
  type: covered
  title: "The commissions total is the Agent's own read, and the peer-visible Performance section never shows it"
  note: AgentAccessServiceTest pins canSeeEarnings for the agent itself, an admin, another agent and a caller without a party; AgentStatsEndpointTest pins the peer read returning null earnedCommissions with the counts intact and an admin reading them; AgentStatsSummaryViewsTest and AgentProfileTemplateTest pin the compact Performance section rendering its three rates and two counts only, even when the rows carry earnedCommissions.
- ac: AC7
  type: covered
  title: "The sandbox's busy Agent reads its commissions total on Ma performance, the new Agent no activity"
  note: SandboxAgentStatsTest pins the busy agent's rows from its world — earnedCommissions 542 000 (Location) and 24 000 000 (Vente), 2 closed accepted mandates each side, closed deals value 545 000 / 480 000 000, the no-rate chat-onboarded listing without a record — and the new agent's zero-filled inactive rows; AgentEndpointsTest pins the served stats on both periods and the 404 for another persona.
```
