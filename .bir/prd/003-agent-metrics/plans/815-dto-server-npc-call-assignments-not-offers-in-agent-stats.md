# Call assignments, not offers, in the agent stats — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #815 · **PRD:** PRD-003 (agent metrics) · **Blocked by:** none
**Base:** 7c36e7804bfecac89f76a80d1410f5fc00617a20
**Builds on:** none

**Goal:** The agent stats read model calls a mandate's assignment an **Assignment** (*Attribution*) in its wire
contract, its code and its documentation, and on *Ma performance*'s definition line: `GET /v1/agents/{id}/stats` (and
its deprecated `/performance` alias) adds `answeredAssignments` / `acceptedAssignments` beside the deprecated,
equally-filled `answeredOffers` / `acceptedOffers`; Partner Central reads the new fields with a fallback to the
deprecated ones; the *Ma performance* definition under *Taux d'acceptation* reads `Acceptées sur attributions
répondues`; the server projection is `AgentStatsAssignmentCount`.

**Architecture:** `ndopify-dto` adds two nullable additive fields to `AgentStats` and marks the two legacy fields
deprecated, keeping them filled. `ndopify-server`'s `AgentStatsService` sets both field pairs to the same counts,
renames its private `Counts` fields and the `AssignmentRepository` stats projection, and updates the stats KDoc.
`ndopify-partner-central` reads the new fields through two small fallback rules in `PerformanceRules` shared by
`PerformanceViews` and `AgentStatsSummaryViews`, and replaces the French definition in
`PerformanceCopy.DEFINITION_ACCEPTANCE` and the template fallback. No screen, layout, CSS, JS, route, migration,
endpoint or prototype changes.

**Tech Stack:** Kotlin 2.3, Spring Boot 4 (REST API + Thymeleaf BFF), JPA/Hibernate, `kotlin.test` with
`mockito-kotlin`, `MockMvc` standalone with a real Thymeleaf engine and Jsoup, `MockRestServiceServer`, Maven with
ktlint and JaCoCo.

**Spec:** [story #815](https://github.com/wutsi/ndopify-mono/issues/815) — its enriched body (acceptance criteria
AC1–AC4, prototype mapping, dependencies, risks, assumptions, approved French copy) is the design artifact.
`UI: yes` comes from [PRD-003](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/003-agent-metrics/README.md)
(status `ready`, Prototype column set): the approved prototype is
[`.bir/prd/003-agent-metrics/prototype/`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/003-agent-metrics/prototype/README.md)
(`performance.html`, `agent.html`, `agent-own.html` and their states). Every acceptance criterion maps to those
existing screens unchanged — **delta: none**, no designer pass, no screen or state added. The story's approved French
copy (`Acceptées sur attributions répondues`) is the approval record for the served definition line; the prototype
record on `bir` and `docs/prototype/` keep the pre-change baseline and are not edited by this story. The prerequisite
#816 has merged: the dispatch KDocs in `AssignmentRepository.kt` (lines 15 and 44) already say assignment, pinned by
`modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/AssignmentWordingTest.kt`, and `AgentStatsOfferCount` and
`countByAgentIdAndStatusInSince`'s KDoc remain this story's.

## File Structure

- **DTO (`ndopify-dto`)**
  - `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentStats.kt` — add the two nullable assignment
    fields, deprecate the two legacy fields, update the invariant KDoc and the field KDocs.
  - `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentStatsPeriod.kt` — KDoc wording only
    (assignments answered, mandates taken on).
- **Server (`ndopify-server`)**
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepository.kt` — rename
    `AgentStatsOfferCount` to `AgentStatsAssignmentCount` and update the stats projection/query KDoc only (the
    dispatcher KDocs at lines 15 and 44 are #816's merged wording, pinned by the server `AssignmentWordingTest`).
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsService.kt` — fill both
    field pairs, rename its private `Counts` fields and the `offers` local, update the definitions KDoc.
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsServiceTest.kt` —
    rename the `OfferCount` fixture to `AssignmentCount : AgentStatsAssignmentCount`, assert both field pairs, add the
    AC4 test.
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/endpoint/AgentStatsEndpointTest.kt` — update
    the expected rows and the raw-JSON field set, add the AC1 test.
- **Partner Central (`ndopify-partner-central`)**
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceRules.kt` — add
    `answered(AgentStats)` / `accepted(AgentStats)` fallback rules, `active()` uses `answered()`, KDoc says assignment
    and "mandates taken on".
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViews.kt` — rates
    use the fallback rules.
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryViews.kt` — the
    acceptance rate uses the fallback rules.
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceCopy.kt` —
    `DEFINITION_ACCEPTANCE = "Acceptées sur attributions répondues"`.
  - `modules/ndopify-partner-central/src/main/resources/templates/performance.html` — the static fallback of the
    definition reads `Acceptées sur attributions répondues`; nothing else in the template changes.
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceRulesTest.kt` —
    new-field `active` test plus the AC2 fallback tests.
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViewFixtures.kt` —
    the active fixtures set the new assignment fields.
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViewsTest.kt` —
    AC2 legacy-payload test, AC3 definition test and updated definition expectations.
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceTemplateTest.kt` —
    updated definitions expectation and the AC3 state test.
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileFixtures.kt` — the
    active fixtures set the new assignment fields.
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryViewsTest.kt` —
    AC2 legacy-payload test.
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAgentClientTest.kt` —
    AC2 parsing test for a new-server payload and an old-server payload.
- **Untouched:** `AgentStatsEndpoints.kt`, `GetAgentStatsResponse.kt`, `AgentStats`' other fields, `NdAgentClient.kt`,
  `agent.html`, `fragments/performance-states.html`, CSS/JS, every migration, the offer domain, `MandateOfferBotlet`,
  `offered-to`, the dispatcher KDocs of `AssignmentRepository.kt` (lines 15 and 44), the server `AssignmentWordingTest`
  that pins #816's wording, `docs/prototype/`, the PRD-003
  prototype on `bir`, PRD-003 `README.md` and the PRD index, `GLOSSARY.md`, `PRODUCT.md`, every `AGENTS.md`.

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1 | Task 3 `AC1 - the deprecated stats alias answers the same assignment counts` and the updated raw-JSON field-set test in `AgentStatsEndpointTest` (through `/v1/agents/{id}/stats` and `/performance`), plus the `AgentStatsServiceTest` equality assertions on both field pairs |
| AC2 | Task 4 `AC2 - the fallback reads the deprecated fields when the assignment fields are absent` and `AC2 - the assignment fields win when both pairs are present` (`PerformanceRulesTest`), `AC2 - a legacy server payload renders the same acceptance rate on Ma performance` (`PerformanceViewsTest`), `AC2 - a legacy server payload renders the same acceptance rate on the profile` (`AgentStatsSummaryViewsTest`), and `AC2 - stats parses the assignment fields and leaves them null when an older server omits them` (`NdAgentClientTest`) |
| AC3 | Task 5 `AC3 - the acceptance definition reads the approved French copy` (`PerformanceViewsTest`) and `AC3 - Ma performance shows the approved definition in every state that renders an active card` (`PerformanceTemplateTest`), plus the updated `AC5` definition expectations; `AgentProfileTemplateTest` keeps `.performance-definition` empty |
| AC4 | Task 3 `AC4 - the assignment count projection maps answered and accepted counts` in `AgentStatsServiceTest` (implements `AgentStatsAssignmentCount`), plus the Task 2–5 KDoc edits and the Review Focus 5 grep |

## Global Constraints

- **Scope (YAGNI-1, YAGNI-2, BIND-1, SOC-4):** only the files listed in *File Structure* and their tests. No other
  module, template, CSS/JS, route, error code, migration, stored field, prototype, PRD README/index, `AGENTS.md`,
  `GLOSSARY.md` or `PRODUCT.md` change. `ndopify-dto`, `ndopify-server` and `ndopify-partner-central` are the three
  components; merged #816 already reworded the dispatch KDocs of `AssignmentRepository.kt` (lines 15 and 44) — pinned
  by the server `AssignmentWordingTest` — and every other assignment-context "offer" outside this read model.
- **Approved copy (DS-4, DS-5, WEB-5):** the *Ma performance* definition under *Taux d'acceptation* is exactly
  `Acceptées sur attributions répondues`; replace `Acceptées sur offres répondues` in
  `PerformanceCopy.DEFINITION_ACCEPTANCE` and in the `performance.html` static fallback. No other label, definition,
  punctuation or non-breaking space changes; the compact *Performance* profile section keeps no definition line; UI
  copy stays French.
- **Additive, wire-compatible contract (API-1, API-3, API-5):** `AgentStats` keeps every existing field, default and
  JSON key, adds `answeredAssignments: Int? = null` and `acceptedAssignments: Int? = null` (`null` only when an older
  server omits the field, the `closedDealsValue` pattern), and marks `answeredOffers` / `acceptedOffers` with
  `@Deprecated` and a KDoc `@deprecated` note (the `Mandate.dealMatchId` pattern) while still filling them equal to
  the new fields. No field is removed, renamed, retyped or made mandatory; status codes, error order
  (401 → 400 → 404), tenant isolation and period cohorts are untouched.
- **One fallback rule (DRY-1, KISS-1, SOC-1):** Partner Central reads `answeredAssignments ?: answeredOffers` and
  `acceptedAssignments ?: acceptedOffers` only through `PerformanceRules.answered(performance)` and
  `PerformanceRules.accepted(performance)`; `PerformanceRules.active`, `PerformanceViews` and
  `AgentStatsSummaryViews` use them, with no second copy.
- **Vocabulary (DOC-1, DOC-2, DOC-3):** the stats KDoc and comments call the accepted/declined/expired dispatch states
  assignments, never "offers" or "assignment offers", and say "mandates taken on"; the projection is
  `AgentStatsAssignmentCount` and no `AgentStatsOfferCount` remains in main or test source. Identifiers and wire names
  outside the stats read model, the offer domain and French copy other than the approved definition stay unchanged;
  never edit `AGENTS.md`.
- **Tests (TDD-1, TDD-2, TDD-3, TDD-7, TDD-8):** every criterion has a test named `AC<n> - …` at its level: endpoint
  integration through `/v1/agents/{id}/stats` for the API fields and JSON shape (AC1), unit/client/template tests for
  the fallback (AC2), view and real-Thymeleaf template tests for the copy (AC3), a service unit test for the projection
  and field pairs (AC4). Use `kotlin.test` assertions and `mockito-kotlin`; update existing fixtures and assertions
  that quote the changed definition or rely on `AgentStats` equality; no fake tests.
- **Tenancy, privacy, no-JavaScript (TEN-1, TEN-2, TEN-6, PRIV-19, WEB-1, WEB-2):** the repository query stays
  Hibernate tenant-filtered and the endpoint rules unchanged; fixtures stay synthetic; *Ma performance* and the
  profile stay server-rendered and work without JavaScript; no new log or personal data.
- **Verification:** DTO compile `mvn -Pfast -pl modules/ndopify-dto -am test-compile`; server tests
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AgentStatsServiceTest,AgentStatsEndpointTest,AssignmentWordingTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (needs the local MySQL with root/no password and SMTP on localhost:1025 from `modules/ndopify-server/AGENTS.md`);
  Partner Central tests
  `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='NdAgentClientTest,PerformanceRulesTest,PerformanceViewsTest,PerformanceTemplateTest,PerformanceControllerTest,AgentStatsSummaryViewsTest,AgentProfileTemplateTest,AgentProfileControllerTest,AgentProfileViewsTest,AgentProfileRulesTest' -Dsurefire.failIfNoSpecifiedTests=false`;
  format with `mvn -pl <module> antrun:run@ktlint-format`; before finishing run `mvn -pl modules/ndopify-server -am verify`
  and `mvn -pl modules/ndopify-partner-central -am verify`.

## Review Focus

1. **Merged #816 wording in `AssignmentRepository.kt`.** #816 is merged: lines 15 and 44 already say assignment, and
   the server `AssignmentWordingTest` pins both strings. Apply Task 3 on top of that state; edit only the stats
   projection name/KDoc and `countByAgentIdAndStatusInSince`'s KDoc, and never revert or rename the dispatcher KDocs
   (or `AssignmentWordingTest` fails).
2. **The deprecated fields drift from the new ones.** The server must fill `answeredAssignments` / `acceptedAssignments`
   and `answeredOffers` / `acceptedOffers` with the same values on every returned row (active, zero-closed, inactive);
   `AgentStatsEndpointTest.expected` and the zero-row equality must include the new fields, and the raw JSON field set
   carries both new keys and the old ones with equal values on `/stats` and the `/performance` alias. Pinned by the
   AC1 tests and the updated JSON field-set test.
3. **The fallback is applied in only one path, or an older server's payload becomes zero.** `PerformanceRules.active`,
   `PerformanceViews.rates` and `AgentStatsSummaryViews.rates` must all call `PerformanceRules.answered` /
   `PerformanceRules.accepted`; a direct `answeredAssignments` read makes an older server's active type show
   *Aucune activité* or `—` / `0 sur 0`. Pinned by the AC2 tests on both surfaces and the client parsing test.
4. **The French definition misses a render path or changes other copy.** `PerformanceCopy.DEFINITION_ACCEPTANCE` and the
   `performance.html` static fallback both read `Acceptées sur attributions répondues`; no `offres répondues` remains in
   the Partner Central main sources or the rendered *Ma performance* states; the profile section still has no
   `.performance-definition`; no other definition, label, punctuation or non-breaking space changes. Pinned by the AC3
   tests and the updated `AC5` expectations.
5. **A missed or over-swept word.** After the tasks, grep the stats files for `offer`, `took on` and
   `AgentStatsOfferCount` (case-insensitive): the only allowed "offer" hits are the deprecated field names, their
   `@Deprecated` / `@deprecated` reasons and the old French string if quoted as the old value in tests; no hit in the
   offer domain, the dispatcher KDocs of `AssignmentRepository.kt` or any prototype changes. Pinned by the AC4 test and
   the grep audit.
6. **Prototype or scope drift.** The PR must touch no `.bir/`, `docs/prototype/`, PRD `README.md`/index, `AGENTS.md`,
   `GLOSSARY.md`, `PRODUCT.md`, migration, `AgentStatsEndpoints.kt` or `GetAgentStatsResponse.kt`; *Ma performance* stays
   server-rendered with the definition as text and works with JavaScript disabled. Pinned by the diff audit and the
   existing no-JavaScript template test.

---

### Task 1: Confirm the approved prototype mapping (delta none)

The approved PRD-003 prototype is already ported into the production templates by #708/#709/#713; this story adds no
screen and no state (`UI: yes` from PRD-003, delta none). The one served string this story changes is the approved
French copy recorded in the story; the prototype record on `bir` and `docs/prototype/` keep the pre-change baseline and
are not edited.

**Files:** none modified.
- Read (on the `bir` branch, never checked out): `.bir/prd/003-agent-metrics/prototype/performance.html`,
  `agent.html`, `agent-own.html`, `README.md`
- Read: `modules/ndopify-partner-central/src/main/resources/templates/performance.html`, `agent.html`,
  `fragments/performance-states.html`
- Read: story #815's *Prototype* and *Assumptions* sections

- [ ] **Step 1: Confirm the port matches the approved prototype.** Read the approved prototype pages and the production
  templates and confirm the screens, states (`last-12-months` default, `all-time`, `inactive-type`, `zero-closed`,
  `no-activity`, `unavailable`), period links, Location/Vente cards and French labels are already the approved ones; the
  only difference this story introduces is the approved definition string. Expected: no drift, no file change in this
  task; report any other drift instead of redesigning.
- [ ] **Step 2: Pin the page baseline before any change.** From the repository root run
  `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='PerformanceTemplateTest,AgentProfileTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: PASS.

---

### Task 2: `ndopify-dto` — add the assignment fields and deprecate the legacy fields

**Module:** `modules/ndopify-dto`

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentStats.kt`
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentStatsPeriod.kt`

**Interfaces:**
- Consumes: `com.wutsi.ndopify.listing.dto.ListingType`, the existing DTO conventions (every field has a default).
- Produces:
  - `AgentStats` gains `val answeredAssignments: Int? = null` and `val acceptedAssignments: Int? = null`, each `null`
    only when an older server omits it; keeps `answeredOffers: Int = 0` and `acceptedOffers: Int = 0`, annotated
    `@Deprecated("Use answeredAssignments; kept wire-compatible until a later release")` /
    `@Deprecated("Use acceptedAssignments; kept wire-compatible until a later release")` with KDoc `@deprecated`.
    All other fields, defaults and names are unchanged.
  - `AgentStatsPeriod` is unchanged as a type; only its KDoc wording changes.

- [ ] **Step 1: Edit `AgentStats.kt`.** Put the new field right after its deprecated counterpart and rewrite the KDoc
  to describe the assignment vocabulary and the nullable omission rule; keep every other field and default intact:

```kotlin
/**
 * An agent's aggregate stats for one transaction type and one period.
 *
 * Invariants: [acceptedAssignments] <= [answeredAssignments] (pending assignments are excluded; when the assignment
 * fields are absent, the deprecated [answeredOffers] / [acceptedOffers] carry the counts); [inProgressMandates] +
 * [cancelledMandates] + [closedMandates] == [mandatesTakenOn]; conversion is [closedMandates] / [mandatesTakenOn];
 * cancellation is [cancelledMandates] / [mandatesTakenOn]; [completedVisits] <= [assignedVisits] (every visit
 * assigned to the agent counts in the denominator). A type whose counts are all zero is inactive.
 */
data class AgentStats(
    /** The transaction type this row reports: RENTAL (Location) or SALE (Vente). */
    val listingType: ListingType = ListingType.UNKNOWN,
    /** @deprecated Use [answeredAssignments]; kept filled for older clients until a later release. */
    @Deprecated("Use answeredAssignments; kept wire-compatible until a later release")
    val answeredOffers: Int = 0,
    /**
     * Assignments answered: accepted, declined or expired; pending assignments are excluded. `null` only when an
     * older server omits the field.
     */
    val answeredAssignments: Int? = null,
    /** @deprecated Use [acceptedAssignments]; kept filled for older clients until a later release. */
    @Deprecated("Use acceptedAssignments; kept wire-compatible until a later release")
    val acceptedOffers: Int = 0,
    /** Accepted assignments; `null` only when an older server omits the field. */
    val acceptedAssignments: Int? = null,
    /** Mandates the agent took on: its accepted assignments, whatever happened after. */
    val mandatesTakenOn: Int = 0,
    /** Mandates taken on that are neither cancelled nor closed. */
    val inProgressMandates: Int = 0,
    /** Mandates cancelled before closing. */
    val cancelledMandates: Int = 0,
    /** Mandates closed after an accepted assignment. */
    val closedMandates: Int = 0,
    /** Every visit assigned to the agent, whatever its status. */
    val assignedVisits: Int = 0,
    /** Visits assigned to the agent whose status is completed. */
    val completedVisits: Int = 0,
    /**
     * Raw sum of `finalPrice` over this type's closed mandates in the period, or `0` when the sum is zero or the
     * type is inactive; `null` only when an older server omits the field. A closed mandate with a legacy null
     * `finalPrice` counts as closed and contributes 0 to the sum.
     */
    val closedDealsValue: Long? = null,
)
```

- [ ] **Step 2: Edit `AgentStatsPeriod.kt`.** Change only the KDoc wording: `LAST_12_MONTHS` says "assignments
  answered and mandates taken on whose answer/acceptance timestamp is within the last 12 months"; `ALL_TIME` says
  "Every assignment, mandate and visit of the agent, with no cutoff."
- [ ] **Step 3: Compile the DTO module.** Run
  `mvn -Pfast -pl modules/ndopify-dto -am test-compile`. Expected: BUILD SUCCESS (the DTO has no tests; Task 3's
  server tests cover serialization and deserialization).
- [ ] **Step 4: Commit.**

```bash
git add modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentStats.kt modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentStatsPeriod.kt
git commit -m "feat(dto): name the agent stats counts assignments" -m "Refs #815"
```

---

### Task 3: `ndopify-server` — fill both field pairs, rename the projection and the stats KDoc (AC1, AC4)

**Module:** `modules/ndopify-server`

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepository.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/endpoint/AgentStatsEndpointTest.kt`

**Interfaces:**
- Consumes: `AgentStats` fields from Task 2; `ListingType`, `AssignmentStatus`, `MandateStatus`, `VisitStatus`.
- Produces:
  - `AssignmentRepository`: `interface AgentStatsAssignmentCount { val listingType: ListingType; val assignmentStatus:
    AssignmentStatus; val mandateStatus: MandateStatus; val total: Long; val closedDealsValue: Long }`;
    `fun countByAgentIdAndStatusInSince(agentId: Long, statuses: Collection<AssignmentStatus>, from: Date?):
    List<AgentStatsAssignmentCount>` (same parameters, query and semantics); KDoc "Number of assignments of an agent,
    by listing type, assignment status and mandate status, and the raw sum of `MandateEntity.finalPrice` over the
    matching rows (a legacy null price contributes 0)." and query KDoc "Counts the agent's assignments in [statuses],
    grouped by listing type, assignment status and mandate status, …".
  - `AgentStatsService.get(agentId: Long, period: AgentStatsPeriod): List<AgentStats>` (unchanged signature): every
    returned `AgentStats` sets `answeredAssignments` = `answeredOffers` and `acceptedAssignments` = `acceptedOffers`
    to the same counts; the private `Counts` fields and the `offers` local are renamed to the assignment vocabulary;
    the class KDoc uses "assignments", "answered assignments", "accepted assignments" and "mandates taken on".
  - No endpoint, path, response type, error code, query or cohort changes.

- [ ] **Step 1: Write the failing tests.**

In `AgentStatsServiceTest`, import `AgentStatsAssignmentCount`, rename the private `OfferCount` data class to
`AssignmentCount : AgentStatsAssignmentCount` and update every fixture use. Add the new assertions to the existing
metric test (`AC3 - assignment and mandate rows map to accepted and answered counts and exclusive buckets`) and the
zero test:

```kotlin
        assertEquals(10, rental.answeredOffers)
        assertEquals(8, rental.acceptedOffers)
        assertEquals(10, rental.answeredAssignments)
        assertEquals(8, rental.acceptedAssignments)
        assertEquals(3, sale.answeredOffers)
        assertEquals(2, sale.acceptedOffers)
        assertEquals(3, sale.answeredAssignments)
        assertEquals(2, sale.acceptedAssignments)
```

and in `unknown listing types are ignored and both types are returned in RENTAL then SALE order with zeros`:

```kotlin
        assertEquals(listOf(0), stats.map { it.answeredAssignments }.distinct())
        assertEquals(listOf(0), stats.map { it.acceptedAssignments }.distinct())
```

Add the AC4 test:

```kotlin
    @Test
    fun `AC4 - the assignment count projection maps answered and accepted counts`() {
        emptyAllTime()
        whenever(
            assignmentDao.countByAgentIdAndStatusInSince(
                20L,
                listOf(AssignmentStatus.ACCEPTED, AssignmentStatus.DECLINED, AssignmentStatus.EXPIRED),
                null,
            ),
        ).thenReturn(
            listOf(
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.ACCEPTED, MandateStatus.CLOSED, 2),
                AssignmentCount(ListingType.RENTAL, AssignmentStatus.DECLINED, MandateStatus.APPROVED, 1),
            ),
        )

        val rental = service.get(20L, AgentStatsPeriod.ALL_TIME).first()

        assertEquals(3, rental.answeredAssignments)
        assertEquals(2, rental.acceptedAssignments)
        assertEquals(3, rental.answeredOffers)
        assertEquals(2, rental.acceptedOffers)
    }
```

In `AgentStatsEndpointTest`:
- Update `expected(...)` to set both field pairs to the same values: `answeredOffers = answered,
  answeredAssignments = answered, acceptedOffers = accepted, acceptedAssignments = accepted`.
- Update the empty-sale expectation to
  `AgentStats(listingType = ListingType.SALE, answeredAssignments = 0, acceptedAssignments = 0, closedDealsValue = 0L)`.
- Replace the existing `AC4 - the stats response keeps existing JSON fields and adds closedDealsValue additively` test
  with the AC1 wire test that also keeps the `closedDealsValue` assertions:

```kotlin
    @Test
    fun `AC1 - the stats response keeps existing JSON fields and adds the assignment counts beside the legacy counts`() {
        val response = rest.getForEntity("/v1/agents/20/stats", String::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val mapper = ObjectMapper()
        val root = mapper.readTree(response.body)
        assertEquals(setOf("period", "performances"), root.fieldNames().asSequence().toSet())
        val expectedFields = setOf(
            "listingType",
            "answeredOffers",
            "answeredAssignments",
            "acceptedOffers",
            "acceptedAssignments",
            "mandatesTakenOn",
            "inProgressMandates",
            "cancelledMandates",
            "closedMandates",
            "assignedVisits",
            "completedVisits",
            "closedDealsValue",
        )
        for (row in root.get("performances")) {
            assertEquals(expectedFields, row.fieldNames().asSequence().toSet())
            assertEquals(row.get("answeredOffers").asInt(), row.get("answeredAssignments").asInt())
            assertEquals(row.get("acceptedOffers").asInt(), row.get("acceptedAssignments").asInt())
        }
        assertEquals(6, root.get("performances").first().get("answeredAssignments").asInt())
        assertEquals(4, root.get("performances").first().get("acceptedAssignments").asInt())
        assertEquals(300_000L, root.get("performances").first().get("closedDealsValue").asLong())

        val statsAll = rest.getForEntity("/v1/agents/20/stats?period=ALL_TIME", String::class.java)
        val aliasAll = rest.getForEntity("/v1/agents/20/performance?period=ALL_TIME", String::class.java)

        assertEquals(HttpStatus.OK, statsAll.statusCode)
        assertEquals(HttpStatus.OK, aliasAll.statusCode)
        val statsTree = mapper.readTree(statsAll.body)
        val aliasTree = mapper.readTree(aliasAll.body)
        assertEquals(statsTree, aliasTree)
        assertEquals(300_000L, statsTree.get("performances").first().get("closedDealsValue").asLong())
        assertEquals(55_000_000L, statsTree.get("performances").last().get("closedDealsValue").asLong())
    }

    @Test
    fun `AC1 - the deprecated stats alias answers the same assignment counts`() {
        val stats = rest.getForEntity("/v1/agents/20/stats?period=ALL_TIME", GetAgentStatsResponse::class.java)
        val alias = rest.getForEntity("/v1/agents/20/performance?period=ALL_TIME", GetAgentStatsResponse::class.java)

        assertEquals(HttpStatus.OK, stats.statusCode)
        assertEquals(HttpStatus.OK, alias.statusCode)
        assertEquals(stats.body, alias.body)
        val rental = alias.body!!.performances[0]
        assertEquals(7, rental.answeredAssignments)
        assertEquals(7, rental.answeredOffers)
        assertEquals(5, rental.acceptedAssignments)
        assertEquals(5, rental.acceptedOffers)
    }
```

- [ ] **Step 2: Run the server tests red.** Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AgentStatsServiceTest,AgentStatsEndpointTest,AssignmentWordingTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (needs local MySQL root/no password and SMTP on localhost:1025). Expected: compile failure on
  `AgentStatsAssignmentCount` (the projection rename is not implemented yet); once it compiles, the new counts and the
  12-field JSON set fail until `AgentStatsService` fills the assignment fields and the deprecated fields equally.
- [ ] **Step 3: Implement the server read model.**
  - `AssignmentRepository.kt`: rename `AgentStatsOfferCount` → `AgentStatsAssignmentCount` (declaration, KDoc, the
    `countByAgentIdAndStatusInSince` return type) and update the projection KDoc and the query KDoc to say
    "assignments". Do not touch lines 15 / 44 (`AgentAssignmentCount` and the rank KDoc: #816's merged wording,
    pinned by `AssignmentWordingTest`) or the query.
  - `AgentStatsService.kt`: rename the private `Counts` fields to `answeredAssignments` / `acceptedAssignments` and the
    `offers` local to `assignments`; in `toStats` set `answeredOffers = answeredAssignments,
    answeredAssignments = answeredAssignments, acceptedOffers = acceptedAssignments, acceptedAssignments =
    acceptedAssignments`; rewrite the class KDoc to the assignment vocabulary and "mandates taken on" (definitions,
    the `ACCEPTED` assignments, declined/expired assignments, the period cohort and the closed-deals-value sum keep
    their meaning).
- [ ] **Step 4: Run the server tests green.** Run the same `mvn -Pfast …` command as Step 2. Expected: PASS.
- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsService.kt modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepository.kt modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsServiceTest.kt modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/endpoint/AgentStatsEndpointTest.kt
git commit -m "feat(server): serve the agent stats assignment counts beside the legacy counts" -m "Refs #815"
```

---

### Task 4: `ndopify-partner-central` — read the assignment counts with the deprecated fallback (AC2)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceRules.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryViews.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceRulesTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViewFixtures.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileFixtures.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAgentClientTest.kt`

**Interfaces:**
- Consumes: `AgentStats.answeredAssignments: Int?`, `AgentStats.acceptedAssignments: Int?`, the deprecated
  `AgentStats.answeredOffers: Int` / `AgentStats.acceptedOffers: Int`.
- Produces in `PerformanceRules`:
  - `fun answered(performance: AgentStats): Int` — `performance.answeredAssignments ?: performance.answeredOffers`.
  - `fun accepted(performance: AgentStats): Int` — `performance.acceptedAssignments ?: performance.acceptedOffers`.
  - `PerformanceRules.active(performance: AgentStats): Boolean` — `answered(performance) > 0 ||
    performance.mandatesTakenOn > 0 || performance.assignedVisits > 0`.
- `PerformanceViews.rates` and `AgentStatsSummaryViews.rates` read `PerformanceRules.accepted(performance)` /
  `PerformanceRules.answered(performance)`; no other signature changes and `NdAgentClient` is untouched (Jackson
  parses the nullable fields).

- [ ] **Step 1: Write the failing tests.**
  - `PerformanceViewFixtures.kt`: in the four active fixtures (`RENTAL_12M`, `SALE_12M`, `RENTAL_ALL_TIME`,
    `SALE_ALL_TIME`) replace `answeredOffers = N, acceptedOffers = M` with `answeredAssignments = N,
    acceptedAssignments = M` (values unchanged).
  - `AgentProfileFixtures.kt`: the same switch to `answeredAssignments` / `acceptedAssignments` in its four active
    `AgentStats` fixtures (the peer sample values unchanged).
  - `PerformanceRulesTest.kt`: update the `active` test to set `answeredAssignments = 1` (and rename it
    `active - answered assignments, mandates taken on or assigned visits`); add:

```kotlin
    @Test
    fun `AC2 - the fallback reads the deprecated fields when the assignment fields are absent`() {
        val legacy = AgentStats(
            listingType = ListingType.RENTAL,
            answeredOffers = 9,
            acceptedOffers = 7,
        )

        assertEquals(9, PerformanceRules.answered(legacy))
        assertEquals(7, PerformanceRules.accepted(legacy))
        assertTrue(PerformanceRules.active(legacy))
    }

    @Test
    fun `AC2 - the assignment fields win when both pairs are present`() {
        val current = AgentStats(
            listingType = ListingType.RENTAL,
            answeredOffers = 99,
            answeredAssignments = 1,
            acceptedOffers = 99,
            acceptedAssignments = 1,
        )

        assertEquals(1, PerformanceRules.answered(current))
        assertEquals(1, PerformanceRules.accepted(current))
    }
```

  - `PerformanceViewsTest.kt`: add:

```kotlin
    @Test
    fun `AC2 - a legacy server payload renders the same acceptance rate on Ma performance`() {
        val legacy = RENTAL_12M.copy(
            answeredAssignments = null,
            acceptedAssignments = null,
            answeredOffers = 9,
            acceptedOffers = 7,
        )

        val view = PerformanceViews.of(listOf(legacy, SALE_12M), AgentStatsPeriod.LAST_12_MONTHS, formatter)

        assertTrue(view.types[0].active)
        assertEquals("78\u00A0%", view.types[0].rates[0].value)
        assertEquals("7 sur 9", view.types[0].rates[0].count)
    }
```

  - `AgentStatsSummaryViewsTest.kt`: add:

```kotlin
    @Test
    fun `AC2 - a legacy server payload renders the same acceptance rate on the profile`() {
        val legacy = RENTAL_12M.copy(
            answeredAssignments = null,
            acceptedAssignments = null,
            answeredOffers = 13,
            acceptedOffers = 11,
        )

        val rental = summary(performances = listOf(legacy, SALE_12M)).types[0]

        assertTrue(rental.active)
        assertEquals(AgentStatsRateView("Taux d'acceptation", "85\u00A0%"), rental.rates[0])
    }
```

  - `NdAgentClientTest.kt`: add:

```kotlin
    @Test
    fun `AC2 - stats parses the assignment fields and leaves them null when an older server omits them`() {
        server.expect(requestTo("http://localhost:8080/v1/agents/30/stats?period=ALL_TIME"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    """{"period":"ALL_TIME","performances":[""" +
                        """{"listingType":"RENTAL","answeredOffers":15,"answeredAssignments":15,"acceptedOffers":12,"acceptedAssignments":12,"mandatesTakenOn":12,"inProgressMandates":4,"cancelledMandates":2,"closedMandates":6,"assignedVisits":24,"completedVisits":18}]}""",
                    MediaType.APPLICATION_JSON,
                ),
            )
        server.expect(requestTo("http://localhost:8080/v1/agents/30/stats?period=ALL_TIME"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    """{"period":"ALL_TIME","performances":[""" +
                        """{"listingType":"RENTAL","answeredOffers":9,"acceptedOffers":7,"mandatesTakenOn":7,"inProgressMandates":2,"cancelledMandates":1,"closedMandates":4,"assignedVisits":15,"completedVisits":11}]}""",
                    MediaType.APPLICATION_JSON,
                ),
            )

        val current = client.stats(30, AgentStatsPeriod.ALL_TIME)
        val legacy = client.stats(30, AgentStatsPeriod.ALL_TIME)

        server.verify()
        assertEquals(15, current.performances.single().answeredAssignments)
        assertEquals(12, current.performances.single().acceptedAssignments)
        assertEquals(15, current.performances.single().answeredOffers)
        assertNull(legacy.performances.single().answeredAssignments)
        assertNull(legacy.performances.single().acceptedAssignments)
        assertEquals(9, legacy.performances.single().answeredOffers)
    }
```

- [ ] **Step 2: Run the tests red.** Run
  `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='NdAgentClientTest,PerformanceRulesTest,PerformanceViewsTest,PerformanceTemplateTest,AgentStatsSummaryViewsTest,AgentProfileTemplateTest,AgentProfileControllerTest,AgentProfileViewsTest,AgentProfileRulesTest,PerformanceControllerTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: compile failure on `PerformanceRules.answered` / `accepted`; once those exist without the views updated,
  the fixture-based view/template tests fail on `—` / `0 sur 0`.
- [ ] **Step 3: Implement the fallback.**
  - `PerformanceRules.kt`: add the two functions with KDoc (the new assignment field, falling back to the deprecated
    legacy field when an older server omits it), make `active` use `answered(performance) > 0`, and rewrite the KDoc
    wording "answered offers, mandates took on" → "answered assignments, mandates taken on".
  - `PerformanceViews.kt`: `rates` passes `PerformanceRules.accepted(performance)` and
    `PerformanceRules.answered(performance)` to the acceptance rate.
  - `AgentStatsSummaryViews.kt`: the acceptance rate passes `PerformanceRules.accepted(performance)` and
    `PerformanceRules.answered(performance)`.
- [ ] **Step 4: Run the tests green.** Run the same `mvn -Pfast …` command as Step 2. Expected: PASS. Also run
  `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='PerformanceRulesTest,PerformanceViewsTest,PerformanceTemplateTest,AgentStatsSummaryViewsTest,AgentProfileTemplateTest,AgentProfileControllerTest,AgentProfileViewsTest,AgentProfileRulesTest,PerformanceControllerTest,NdAgentClientTest' -Dsurefire.failIfNoSpecifiedTests=false`
  to confirm every fixture-based page test stays green on the new fields.
- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceRules.kt modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViews.kt modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryViews.kt modules/ndopify-partner-central/src/test
git commit -m "feat(npc): read the agent stats assignment counts with the legacy fallback" -m "Refs #815"
```

---

### Task 5: `ndopify-partner-central` — the approved French definition under *Taux d'acceptation* (AC3)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceCopy.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/performance.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceTemplateTest.kt`

**Interfaces:**
- Consumes: `PerformanceCopy.DEFINITION_ACCEPTANCE` (rendered by `PerformanceViews` into `PerformanceRateView.definition`
  and bound by `templates/performance.html` as `${r.definition}` with its static fallback).
- Produces: `PerformanceCopy.DEFINITION_ACCEPTANCE = "Acceptées sur attributions répondues"`; the template fallback reads
  the same exact string; no other copy, markup, class, route or script changes.

- [ ] **Step 1: Write the failing tests.**
  - `PerformanceViewsTest.kt`: update the two `PerformanceRateView("Taux d'acceptation", "Acceptées sur offres
    répondues", …)` expectations to `"Acceptées sur attributions répondues"` and add:

```kotlin
    @Test
    fun `AC3 - the acceptance definition reads the approved French copy`() {
        val view = PerformanceViews.of(listOf(RENTAL_12M, SALE_12M), AgentStatsPeriod.LAST_12_MONTHS, formatter)

        assertEquals(
            "Acceptées sur attributions répondues",
            view.types[0].rates.first { it.label == PerformanceCopy.RATE_ACCEPTANCE }.definition,
        )
        assertEquals(
            "Acceptées sur attributions répondues",
            view.types[1].rates.first { it.label == PerformanceCopy.RATE_ACCEPTANCE }.definition,
        )
    }
```

  - `PerformanceTemplateTest.kt`: update the expected definitions list in
    `AC5 - active Location and Vente cards show rates, definitions and counts` (first item
    `"Acceptées sur attributions répondues"`) and add:

```kotlin
    @Test
    fun `AC3 - Ma performance shows the approved definition in every state that renders an active card`() {
        val default = render()
        assertEquals(
            "Acceptées sur attributions répondues",
            default.selectFirst("#performance-RENTAL-card .performance-definition")?.text(),
        )
        assertEquals(
            "Acceptées sur attributions répondues",
            default.selectFirst("#performance-SALE-card .performance-definition")?.text(),
        )
        assertFalse(default.text().contains("offres répondues"))

        val allTime = render("/performance?period=all")
        assertEquals(
            "Acceptées sur attributions répondues",
            allTime.selectFirst("#performance-RENTAL-card .performance-definition")?.text(),
        )
        assertFalse(allTime.text().contains("offres répondues"))

        doReturn(GetAgentStatsResponse(AgentStatsPeriod.LAST_12_MONTHS, listOf(RENTAL_12M, ZERO_SALE)))
            .whenever(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)
        val inactiveType = render()
        assertEquals(
            "Acceptées sur attributions répondues",
            inactiveType.selectFirst("#performance-RENTAL-card .performance-definition")?.text(),
        )
        assertFalse(inactiveType.text().contains("offres répondues"))

        doReturn(GetAgentStatsResponse(AgentStatsPeriod.LAST_12_MONTHS, listOf(VISITS_ONLY, ZERO_SALE)))
            .whenever(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)
        val zeroClosed = render()
        assertEquals(
            "Acceptées sur attributions répondues",
            zeroClosed.selectFirst("#performance-RENTAL-card .performance-definition")?.text(),
        )
        assertFalse(zeroClosed.text().contains("offres répondues"))

        doReturn(GetAgentStatsResponse(AgentStatsPeriod.LAST_12_MONTHS, listOf(ZERO_RENTAL, ZERO_SALE)))
            .whenever(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)
        val noActivity = render()
        assertTrue(noActivity.select(".performance-definition").isEmpty())
        assertFalse(noActivity.text().contains("offres répondues"))
    }
```

- [ ] **Step 2: Run the tests red.** Run
  `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='PerformanceViewsTest,PerformanceTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: FAIL — the definition still reads `Acceptées sur offres répondues`.
- [ ] **Step 3: Implement the copy.** In `PerformanceCopy.kt` set
  `const val DEFINITION_ACCEPTANCE = "Acceptées sur attributions répondues"`. In
  `templates/performance.html` change only the static fallback text inside the `performance-definition` span to
  `Acceptées sur attributions répondues` (keep the `th:text="${r.definition}"` binding, the rest of the template,
  markup, classes and comments unchanged).
- [ ] **Step 4: Run the tests green and the module gates.** Run
  `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='PerformanceViewsTest,PerformanceTemplateTest,PerformanceControllerTest,AgentStatsSummaryViewsTest,AgentProfileTemplateTest,AgentProfileControllerTest,AgentProfileViewsTest,AgentProfileRulesTest,PerformanceRulesTest,NdAgentClientTest' -Dsurefire.failIfNoSpecifiedTests=false`
  then `mvn -pl modules/ndopify-partner-central -am verify` and
  `mvn -pl modules/ndopify-server -am verify`. Expected: PASS.
- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceCopy.kt modules/ndopify-partner-central/src/main/resources/templates/performance.html modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViewsTest.kt modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceTemplateTest.kt
git commit -m "feat(npc): name the acceptance definition attributions on Ma performance" -m "Refs #815"
```

---

## QA

```yaml
- ac: AC1
  type: covered
  title: "The stats API carries answeredAssignments and acceptedAssignments beside the deprecated legacy fields"
  note: "The endpoint integration test against the Flyway-migrated MySQL asserts both new JSON keys and equal deprecated counts on /stats and the deprecated alias; deployment configuration cannot change that answer, so a check on TEST adds nothing."
- ac: AC2
  type: covered
  title: "Partner Central reads the assignment counts and falls back to the deprecated fields from an older server"
  note: "Client and view tests cover a new-server payload and a payload without the assignment fields on both pages; the parsing is in-process, so a check on TEST adds nothing."
- ac: AC3
  type: covered
  title: "Ma performance shows Acceptées sur attributions répondues under Taux d'acceptation in every active state"
  note: "View tests and real-Thymeleaf template tests assert the exact definition in the trailing-12-month, all-time, inactive-type and zero-closed states and its absence from the profile section; no configuration changes the copy, so a check on TEST adds nothing."
- ac: AC4
  type: covered
  title: "The stats read model names a mandate's assignment an Assignment and its projection AgentStatsAssignmentCount"
  note: "The AC4 service test compiles the renamed projection and maps its rows; the KDoc wording is source-only and pinned by the review grep, so a check on TEST adds nothing."
```
