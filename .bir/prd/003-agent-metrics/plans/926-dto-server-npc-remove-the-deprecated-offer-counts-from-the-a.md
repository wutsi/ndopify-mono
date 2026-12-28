# Remove the deprecated offer counts from the agent stats — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #926 · **PRD:** PRD-003 (agent metrics) · **Blocked by:** none
**Base:** 3c22b843e87dd987745c6491514b7012281962e7
**Builds on:** none

**Goal:** The agent stats contract drops the deprecated `answeredOffers` / `acceptedOffers` counts: `AgentStats` keeps
only `answeredAssignments` / `acceptedAssignments` as non-null `Int = 0`, `GET /v1/agents/{id}/stats` (and its
deprecated `/performance` alias) stops sending the two old keys, and Partner Central reads the assignment fields
directly with no fallback and ignores the old fields in a mixed response.

**Architecture:** `ndopify-dto` removes the two `@Deprecated` fields from `AgentStats` and makes the two assignment
fields non-null. `ndopify-server`'s `AgentStatsService.toStats` stops writing the old pair; the endpoint test pins the
new JSON field set and a source-scan test pins the absence of the old names from every module's main sources.
`ndopify-partner-central` deletes the `PerformanceRules.answered` / `accepted` fallback rules and reads
`AgentStats.answeredAssignments` / `acceptedAssignments` directly in `PerformanceViews` and `AgentStatsSummaryViews`;
its Jackson deserializer ignores the old keys (`FAIL_ON_UNKNOWN_PROPERTIES: false`), which the client test pins.
No screen, layout, CSS, JS, route, template, migration, endpoint or prototype changes.

**Tech Stack:** Kotlin 2.3, Spring Boot 4 (REST API + Thymeleaf BFF), JPA/Hibernate, `kotlin.test` with
`mockito-kotlin`, `MockMvc` standalone with a real Thymeleaf engine and Jsoup, `MockRestServiceServer`, Maven with
ktlint and JaCoCo.

**Spec:** [story #926](https://github.com/wutsi/ndopify-mono/issues/926) — its enriched body (acceptance criteria
AC1–AC4, dependencies, risks, assumptions, out of scope) is the design artifact. `UI: no`: PRD-003 is `UI: yes` but
this slice reaches no §6 screen — it removes two deprecated wire fields and their fallback, and no page changes its
layout, states or French copy. No designer pass and no prototype change.

## File Structure

- **DTO (`ndopify-dto`)**
  - `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentStats.kt` — remove the two deprecated fields
    and their KDoc; make `answeredAssignments` and `acceptedAssignments` non-null `Int = 0`; drop the fallback clause
    from the invariant KDoc.
- **Server (`ndopify-server`)**
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsService.kt` — `toStats`
    stops setting `answeredOffers` / `acceptedOffers`; the KDoc and `Counts` names already use assignment wording and
    stay as they are.
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsServiceTest.kt` — drop the
    assertions on the removed fields.
  - `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/endpoint/AgentStatsEndpointTest.kt` —
    rewrite the AC1 JSON field-set test (no old keys, assignment counts unchanged) and switch the remaining old-field
    assertions to the assignment fields.
  - Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/AgentStatsLegacyFieldTest.kt` — AC4 source scan
    over every module's `src/main`.
- **Partner Central (`ndopify-partner-central`)**
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceRules.kt` —
    delete `answered()` / `accepted()`; `active()` reads `performance.answeredAssignments`.
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViews.kt` — the
    acceptance rate reads `performance.acceptedAssignments` / `performance.answeredAssignments`.
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryViews.kt` — the
    same direct read for the profile's acceptance rate.
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceRulesTest.kt` —
    `byType` fixtures use `answeredAssignments`; delete the two fallback tests.
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViewsTest.kt` —
    replace the legacy-payload test with the AC2 test.
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryViewsTest.kt` —
    replace the legacy-payload test with the AC2 test; the `visitsMissing` fixture uses the assignment fields.
  - `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAgentClientTest.kt` —
    payloads carry the assignment fields; replace the nullable-field test with the AC3 mixed-response test.
- **Untouched:** `AgentStatsPeriod.kt`, `GetAgentStatsResponse.kt`, `NdAgentClient.kt`, `AssignmentRepository.kt`,
  `AgentStatsEndpoints.kt`, `PerformanceCopy.kt`, `templates/performance.html`, `templates/agent.html`,
  `fragments/performance-states.html`, CSS/JS, the fixed fixtures (`PerformanceViewFixtures.kt`,
  `AgentProfileFixtures.kt` — they already set the assignment fields), every migration, every other module
  (`ndopify-web-core`, `ndopify-esignature`, `ndopify-web`, `ndopify-cli`, `ndopify-demo`), `docs/prototype/`, the
  PRD-003 prototype and `README.md` on `bir`, the PRD index, `GLOSSARY.md`, `PRODUCT.md`, `AGENTS.md` and the module
  instructions.

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1 | Task 1 `AC1 - the stats response carries the assignment counts and no deprecated offer counts` and `AC1 - the deprecated stats alias answers the same assignment counts` in `AgentStatsEndpointTest` (through `/v1/agents/{id}/stats` and the `/performance` alias), plus the updated `AgentStatsServiceTest` count assertions |
| AC2 | Task 2 `AC2 - Ma performance shows the acceptance rate from the assignment fields, an inactive type included` (`PerformanceViewsTest`), `AC2 - the profile Performance section shows the acceptance rate from the assignment fields, an inactive type included` (`AgentStatsSummaryViewsTest`), and the unchanged `PerformanceTemplateTest` / `AgentProfileTemplateTest` rendering both pages |
| AC3 | Task 2 `AC3 - stats ignores the deprecated offer counts beside the assignment counts` (`NdAgentClientTest`) |
| AC4 | Task 1 `AC4 - the deprecated offer count names are gone from every module's main sources` (`AgentStatsLegacyFieldTest`) |

## Global Constraints

- **Scope (YAGNI-1, YAGNI-2, BIND-1, SOC-4):** only the files listed in *File Structure* and their tests. No other
  module, template, CSS/JS, route, error code, migration, stored field, prototype, PRD README/index, `AGENTS.md`,
  `GLOSSARY.md` or `PRODUCT.md` change. The three components are `dto`, `server` and `partner-central`.
- **Contract removal with a stated path (API-1, API-3, API-5):** `AgentStats` loses `answeredOffers` and
  `acceptedOffers` now, because both sides of #815 are deployed on TEST and there is no production environment
  (story *Why it is safe now*); the stated migration path is the two orders below. Both orders work: a current Partner
  Central already reads the assignment fields, and a current server already sends them; either client ignores unknown
  JSON keys (`FAIL_ON_UNKNOWN_PROPERTIES: false`, root `AGENTS.md` *DTO changes*). Rolling the server back to a build
  older than #815 shows no answered nor accepted assignments without an error — roll Partner Central back with it
  (story *Risks*). `answeredAssignments` and `acceptedAssignments` become non-null `Int = 0`; no other field, default,
  JSON key, status code, error order (401 → 400 → 404), tenant isolation or period cohort changes.
- **One place for the counts, no dead fallback (DRY-1, KISS-1, YAGNI-2, DEEP-1):** Partner Central reads
  `AgentStats.answeredAssignments` and `acceptedAssignments` directly in `PerformanceRules.active`,
  `PerformanceViews.rates` and `AgentStatsSummaryViews.rates`; the fallback helpers `PerformanceRules.answered` /
  `accepted` are deleted, not kept as pass-throughs.
- **Vocabulary (DOC-1, DOC-2, DOC-3, DOC-4):** the stats KDoc, comments and new test names say assignment, never
  "offer"; the deprecated identifiers are named only where the tests of AC1 and AC3 quote the old wire keys; never
  edit `AGENTS.md`, `GLOSSARY.md` or `PRODUCT.md`. The existing "transaction type" wording in the stats files is
  pre-existing drift from `GLOSSARY.md`'s **Listing type** (*Avoid*: transaction type), not this story's rename; it
  stays (Review Focus).
- **Tests (TDD-1, TDD-2, TDD-3, TDD-7, TDD-8):** every criterion has a test named `AC<n> - …` at its level: endpoint
  integration through `/v1/agents/{id}/stats` for the JSON contract (AC1), view tests for both pages (AC2), a client
  parsing test across `MockRestServiceServer` (AC3), and a source-scan unit test (AC4). Use `kotlin.test` assertions
  and `mockito-kotlin`; update every existing fixture, payload and assertion that names the removed fields.
- **Tenancy, privacy, no-JavaScript (TEN-1, TEN-2, TEN-6, PRIV-19, WEB-1, WEB-2):** the repository query, access
  checks and template rendering are unchanged; the repositories stay Hibernate tenant-filtered; fixtures stay
  synthetic; *Ma performance* and the agent profile stay server-rendered and work without JavaScript; no new log,
  field or personal data.
- **Verification:** DTO compile `mvn -Pfast -pl modules/ndopify-dto -am test-compile`; server tests
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AgentStatsServiceTest,AgentStatsEndpointTest,AgentStatsLegacyFieldTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (needs the local MySQL with root/no password and SMTP on localhost:1025 from `modules/ndopify-server/AGENTS.md`);
  Partner Central tests `mvn -Pfast -pl modules/ndopify-partner-central -am test` (the whole module, about 30 s: its
  `page-script-tests` npm step needs every template test's fixtures, so a `-Dtest=` subset leaves it red);
  format with `mvn -pl <module> antrun:run@ktlint-format`; before finishing run
  `mvn -pl modules/ndopify-server -am verify` and `mvn -pl modules/ndopify-partner-central -am verify`.

## Review Focus

1. **A missed reference to the removed fields.** The DTO removal breaks `AgentStatsService`, `PerformanceRules` and any
   test still naming the old keys; after the tasks, grep
   `answeredOffers|acceptedOffers` over `modules/`: the only hits allowed are `AgentStatsLegacyFieldTest`'s
   forbidden-name list, the tests of AC1 (`AgentStatsEndpointTest`) and AC3 (`NdAgentClientTest`). The AC4 test pins
   every module's `src/main`.
2. **The wire contract drifts past the criteria.** `answeredAssignments` and `acceptedAssignments` are non-null
   `Int = 0` in the DTO and serialized always; no `@Deprecated` field or KDoc hint of a fallback remains; every other
   JSON key and default is unchanged; `/stats` and the `/performance` alias answer identical JSON. Pinned by the AC1
   tests and the `AgentStatsServiceTest` counts.
3. **A page reads the wrong field or keeps a dead fallback.** `PerformanceViews.rates`, `AgentStatsSummaryViews.rates`
   and `PerformanceRules.active` read the non-null fields directly; `PerformanceRules.answered` / `accepted` are
   gone; an inactive type still stays inactive (*Aucune activité*) and a period with no activity keeps its empty
   state. Pinned by the AC2 tests and the unchanged template tests.
4. **The mixed-version tolerance is assumed rather than pinned.** AC3 relies on Partner Central's Jackson ignoring
   unknown keys: the AC3 client test sends `answeredOffers` / `acceptedOffers` next to the assignment counts and
   asserts the new values are read without error. Do not leave the old JSON keys in any other client test.
5. **Pre-existing drift and scope.** The stats KDoc and `NdAgentClient.stats` KDoc still say "transaction type", which
   `GLOSSARY.md` lists under *Avoid* for **Listing type**; do not rename it in this story (out of scope). The PR must
   touch no `.bir/`, `docs/prototype/`, PRD `README.md`/index, template, CSS/JS, migration, endpoint, route, `AGENTS.md`,
   `GLOSSARY.md` or `PRODUCT.md`; *Ma performance* and the profile stay server-rendered without JavaScript.

---

### Task 1: `ndopify-dto` and `ndopify-server` — drop the deprecated fields and stop filling them (AC1, AC4)

**Modules:** `modules/ndopify-dto`, `modules/ndopify-server`

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentStats.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsService.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/endpoint/AgentStatsEndpointTest.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/AgentStatsLegacyFieldTest.kt`

**Interfaces:**
- Consumes: `com.wutsi.ndopify.agent.dto.AgentStats`, `AgentStatsPeriod`, `GetAgentStatsResponse`;
  `AgentStatsService.get(agentId: Long, period: AgentStatsPeriod): List<AgentStats>` (unchanged).
- Produces:
  - `AgentStats` drops `answeredOffers: Int` and `acceptedOffers: Int` (from the type and the JSON response);
    `answeredAssignments: Int = 0` and `acceptedAssignments: Int = 0` are non-null, in that order after
    `listingType`. Callers must know: an older server's payload that omits them deserializes them as `0`, and any
    serializer ignores unknown `answeredOffers` / `acceptedOffers` keys.
  - Design weighed (`DEEP-7`): removing the old fields and keeping the new ones non-null, against keeping both pairs
    nullable with the fallback. The removal won because the story ends the deprecation window; the rollback risk is
    documented in the story's *Risks*. `AgentStatsLegacyFieldTest` reads every module's `src/main` in-process (no
    fake, `DEEP-5`).
- **Intermediate state:** removing the DTO fields breaks `ndopify-partner-central`'s compilation until Task 2 lands;
  both tasks belong to one pull request. The server module compiles and tests green at the end of this task.

- [ ] **Step 1: Write the AC1 and AC4 tests (red).**

In `AgentStatsEndpointTest.kt`, add `import kotlin.test.assertFalse` and replace the JSON contract test:

```kotlin
    @Test
    fun `AC1 - the stats response carries the assignment counts and no deprecated offer counts`() {
        val response = rest.getForEntity("/v1/agents/20/stats", String::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val mapper = ObjectMapper()
        val root = mapper.readTree(response.body)
        assertEquals(setOf("period", "performances"), root.fieldNames().asSequence().toSet())
        val expectedFields = setOf(
            "listingType",
            "answeredAssignments",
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
            assertFalse(row.has("answeredOffers"))
            assertFalse(row.has("acceptedOffers"))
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
```

In the same file, update the other tests to the assignment fields:

- `AC1 - the deprecated stats alias answers the same assignment counts`: keep only
  `assertEquals(7, rental.answeredAssignments)` and `assertEquals(5, rental.acceptedAssignments)` (delete the two
  `answeredOffers` / `acceptedOffers` assertions).
- `AC3 - assignment and mandate metrics follow their definitions per transaction type`: rename the four reads to
  `rental.answeredAssignments`, `rental.acceptedAssignments`, `sale.answeredAssignments`,
  `sale.acceptedAssignments`.
- `both types are returned Location then Vente with zeros for an empty type`: rename
  `response.performances[0].answeredOffers` → `answeredAssignments` and `.acceptedOffers` → `.acceptedAssignments`.
- `AC3 - an active type with zero closed mandates returns 0 while inactive stays zero`:
  `sale.answeredOffers` → `sale.answeredAssignments`.
- `AC2 - another agent of the same tenant may read the aggregate`:
  `response.performances[0].answeredOffers` → `.answeredAssignments` and
  `response.performances[1].acceptedOffers` → `.acceptedAssignments`.
- `expected(...)`: delete the lines `answeredOffers = answered,` and `acceptedOffers = accepted,`.

In `AgentStatsServiceTest.kt`, delete every assertion on the removed fields:

- in `AC3 - assignment and mandate rows map to accepted and answered counts and exclusive buckets`, delete
  `assertEquals(10, rental.answeredOffers)`, `assertEquals(8, rental.acceptedOffers)`,
  `assertEquals(3, sale.answeredOffers)` and `assertEquals(2, sale.acceptedOffers)` (keep the four
  `answeredAssignments` / `acceptedAssignments` assertions);
- in `unknown listing types are ignored and both types are returned in RENTAL then SALE order with zeros`, delete
  `assertEquals(listOf(0), stats.map { it.answeredOffers }.distinct())` and
  `assertEquals(listOf(0), stats.map { it.acceptedOffers }.distinct())`;
- in `AC4 - the assignment count projection maps answered and accepted counts`, delete
  `assertEquals(3, rental.answeredOffers)` and `assertEquals(2, rental.acceptedOffers)`.

Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/AgentStatsLegacyFieldTest.kt`:

```kotlin
package com.wutsi.ndopify

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Pins the removal of the deprecated agent-stats offer counts: no module's main source names them any more.
 * Sources are not deployed, so nothing on TEST can check the names.
 */
class AgentStatsLegacyFieldTest {
    @Test
    fun `AC4 - the deprecated offer count names are gone from every module's main sources`() {
        val modules = File("../..", "modules")
        assertTrue(modules.isDirectory, "modules directory not found from ${File(".").absolutePath}")
        val oldNames = listOf("answeredOffers", "acceptedOffers")
        val extensions = setOf("kt", "html", "js", "css", "sql", "yml", "yaml", "properties", "txt", "xml", "mjml")
        val files = modules.listFiles().orEmpty()
            .filter { it.isDirectory }
            .flatMap { module ->
                File(module, "src/main").walkTopDown()
                    .filter { it.isFile && it.extension.lowercase() in extensions }
                    .toList()
            }
        assertTrue(files.any { it.name == "AgentStats.kt" }, "AgentStats.kt was not among the scanned sources")
        files.forEach { file ->
            val text = file.readText()
            oldNames.forEach { name ->
                assertFalse(text.contains(name), "${file.path} still names: $name")
            }
        }
    }
}
```

- [ ] **Step 2: Run the AC4 test red.**
  Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AgentStatsLegacyFieldTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: FAIL — the first main source still naming one of the two fields, e.g. `.../AgentStats.kt still names: answeredOffers`. (The AC1 endpoint test also fails while both old keys are still serialized; it needs the local MySQL.)

- [ ] **Step 3: Remove the fields from the DTO.** Replace `AgentStats.kt` with:

```kotlin
package com.wutsi.ndopify.agent.dto

import com.wutsi.ndopify.listing.dto.ListingType

/**
 * An agent's aggregate stats for one transaction type and one period.
 *
 * Invariants: [acceptedAssignments] <= [answeredAssignments] (pending assignments are excluded);
 * [inProgressMandates] + [cancelledMandates] + [closedMandates] == [mandatesTakenOn]; conversion is
 * [closedMandates] / [mandatesTakenOn]; cancellation is [cancelledMandates] / [mandatesTakenOn];
 * [completedVisits] <= [assignedVisits] (every visit assigned to the agent counts in the denominator). A type whose
 * counts are all zero is inactive.
 */
data class AgentStats(
    /** The transaction type this row reports: RENTAL (Location) or SALE (Vente). */
    val listingType: ListingType = ListingType.UNKNOWN,
    /** Assignments answered: accepted, declined or expired; pending assignments are excluded. */
    val answeredAssignments: Int = 0,
    /** Accepted assignments. */
    val acceptedAssignments: Int = 0,
    /** Mandates taken on: the agent's accepted assignments, whatever happened after. */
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

- [ ] **Step 4: Stop filling the deprecated fields in `AgentStatsService.kt`.** In `Counts.toStats`, delete the lines
  `answeredOffers = answeredAssignments,` and `acceptedOffers = acceptedAssignments,`; the rest of
  `toStats` and the class KDoc stay as they are.

- [ ] **Step 5: Run the server tests green.**
  Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AgentStatsServiceTest,AgentStatsEndpointTest,AgentStatsLegacyFieldTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (needs the local MySQL with root/no password and SMTP on localhost:1025). Expected: PASS — `AgentStatsLegacyFieldTest`
  scans the cleaned `src/main`, the endpoint tests see the 10-field JSON set without the old keys, and both `/stats` and
  `/performance` answer identical assignment counts.

- [ ] **Step 6: Compile the DTO alone.** Run `mvn -Pfast -pl modules/ndopify-dto -am test-compile`. Expected: BUILD SUCCESS.

- [ ] **Step 7: Commit.**

```bash
git add modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/agent/dto/AgentStats.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/service/AgentStatsServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/endpoint/AgentStatsEndpointTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/AgentStatsLegacyFieldTest.kt
git commit -m "feat(dto,server): drop the deprecated offer counts from the agent stats" -m "Refs #926"
```

---

### Task 2: `ndopify-partner-central` — read the non-null assignment counts and drop the fallback (AC2, AC3)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceRules.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryViews.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceRulesTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAgentClientTest.kt`

**Interfaces:**
- Consumes: `AgentStats.answeredAssignments: Int`, `AgentStats.acceptedAssignments: Int` (Task 1, non-null);
  `GetAgentStatsResponse` ('period', `performances`).
- Produces in `PerformanceRules`: `fun active(performance: AgentStats): Boolean` reading
  `performance.answeredAssignments > 0 || performance.mandatesTakenOn > 0 || performance.assignedVisits > 0`.
  `PerformanceRules.answered` and `PerformanceRules.accepted` are removed; `PerformanceViews.rates` and
  `AgentStatsSummaryViews.rates` read the two fields directly. `NdAgentClient` and its signatures are unchanged.
- The client seam is crossed with `MockRestServiceServer` over a hand-built `RestClient` (`DEEP-5`): the default
  Jackson 3 mapper ignores unknown properties and the deployed app sets
  `spring.jackson.deserialization.FAIL_ON_UNKNOWN_PROPERTIES: false` (`application.yml:13`), which is what makes AC3
  true without custom client code.

- [ ] **Step 1: Write the AC2 and AC3 tests, and update the tests that quote the removed fields.**

In `PerformanceRulesTest.kt`:
- in `byType - Location then Vente, missing row zero-filled and unknown types ignored`, replace `answeredOffers` with
  `answeredAssignments` in the three `AgentStats(...)` fixtures and in `assertEquals(0, filled[0].answeredOffers)`;
- delete the two fallback tests `AC2 - the fallback reads the deprecated fields when the assignment fields are absent`
  and `AC2 - the assignment fields win when both pairs are present` (`active` stays).

In `PerformanceViewsTest.kt`, replace `AC2 - a legacy server payload renders the same acceptance rate on Ma performance`
with:

```kotlin
    @Test
    fun `AC2 - Ma performance shows the acceptance rate from the assignment fields, an inactive type included`() {
        val view = PerformanceViews.of(listOf(RENTAL_12M, ZERO_SALE), AgentStatsPeriod.LAST_12_MONTHS, formatter)

        assertEquals(
            PerformanceRateView("Taux d'acceptation", "Acceptées sur attributions répondues", "78\u00A0%", "7 sur 9"),
            view.types[0].rates[0],
        )
        assertEquals(
            listOf(
                PerformanceCountView("Mandats pris en charge", "7"),
                PerformanceCountView("En cours", "2"),
                PerformanceCountView("Annulés", "1"),
                PerformanceCountView("Clôturés", "4"),
                PerformanceCountView("Total des locations", "18M\u00A0FCFA", true),
                PerformanceCountView("Visites réalisées", "11"),
            ),
            view.types[0].counts,
        )
        assertFalse(view.types[1].active)
        assertEquals(emptyList(), view.types[1].rates)
        assertEquals(emptyList(), view.types[1].counts)
    }
```

In `AgentStatsSummaryViewsTest.kt`, replace `AC2 - a legacy server payload renders the same acceptance rate on the
profile` with:

```kotlin
    @Test
    fun `AC2 - the profile Performance section shows the acceptance rate from the assignment fields, an inactive type included`() {
        val view = summary(performances = listOf(RENTAL_12M, ZERO_SALE))

        assertTrue(view.types[0].active)
        assertEquals(
            listOf(
                AgentStatsRateView("Taux d'acceptation", "85\u00A0%"),
                AgentStatsRateView("Taux de conversion", "73\u00A0%"),
                AgentStatsRateView("Taux de visite réalisée", "82\u00A0%"),
            ),
            view.types[0].rates,
        )
        assertFalse(view.types[1].active)
        assertEquals(emptyList(), view.types[1].rates)
        assertEquals(emptyList(), view.types[1].counts)
    }
```

and in the `visitsMissing` fixture of `AC2 - a rate with a zero denominator shows an em dash`, replace
`answeredOffers = 1,` / `acceptedOffers = 1,` with `answeredAssignments = 1,` / `acceptedAssignments = 1,`.

In `NdAgentClientTest.kt`:
- in `AC1 - stats parses the AgentStats contract from the stats path`, use
  `"answeredAssignments":15,"acceptedAssignments":12` for the RENTAL row and
  `"answeredAssignments":8,"acceptedAssignments":5` for the SALE row, and assert
  `response.performances[0].answeredAssignments`, `.acceptedAssignments` and
  `response.performances[1].answeredAssignments`;
- in `AC4 - stats parses closedDealsValue and treats an omitted field as null`, replace the two RENTAL payloads'
  keys with `"answeredAssignments":9,"acceptedAssignments":7`;
- in `AC2 - stats falls back to the performance path when the stats path answers 404`, rename the payload keys in the
  same way (RENTAL `answeredAssignments:9, acceptedAssignments:7`; SALE `answeredAssignments:6,
  acceptedAssignments:5`) and assert `response.performances[0].answeredAssignments`;
- replace `AC2 - stats parses the assignment fields and leaves them null when an older server omits them` with:

```kotlin
    @Test
    fun `AC3 - stats ignores the deprecated offer counts beside the assignment counts`() {
        server.expect(requestTo("http://localhost:8080/v1/agents/30/stats?period=ALL_TIME"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    """{"period":"ALL_TIME","performances":[""" +
                        """{"listingType":"RENTAL","answeredOffers":99,"answeredAssignments":15,"acceptedOffers":99,"acceptedAssignments":12,"mandatesTakenOn":12,"inProgressMandates":4,"cancelledMandates":2,"closedMandates":6,"assignedVisits":24,"completedVisits":18}]}""",
                    MediaType.APPLICATION_JSON,
                ),
            )

        val response = client.stats(30, AgentStatsPeriod.ALL_TIME)

        server.verify()
        val rental = response.performances.single()
        assertEquals(15, rental.answeredAssignments)
        assertEquals(12, rental.acceptedAssignments)
        assertEquals(6, rental.closedMandates)
    }
```

- [ ] **Step 2: Implement the direct reads.**
  - `PerformanceRules.kt`: delete the `answered(performance)` and `accepted(performance)` functions with their KDoc;
    change `active` to
    `fun active(performance: AgentStats): Boolean = performance.answeredAssignments > 0 || performance.mandatesTakenOn > 0 || performance.assignedVisits > 0`
    (wrapped as the existing two-line expression body).
  - `PerformanceViews.kt` in `rates`: pass `performance.acceptedAssignments` and `performance.answeredAssignments`
    to `rate(PerformanceCopy.RATE_ACCEPTANCE, …)` instead of `PerformanceRules.accepted(performance)` /
    `PerformanceRules.answered(performance)`.
  - `AgentStatsSummaryViews.kt` in `rates`: pass `performance.acceptedAssignments` and
    `performance.answeredAssignments` to `PerformanceRules.rate(…)` for the acceptance rate.

- [ ] **Step 3: Run the Partner Central tests green.**
  Run `mvn -Pfast -pl modules/ndopify-partner-central -am test` (the whole module, about 30 s). Expected: PASS —
  including the AC2 view tests, the AC3 mixed-response client test, the unchanged real-Thymeleaf page tests, and the
  `page-script-tests` npm step (which needs every template test's fixtures, so do not narrow this run with
  `-Dtest=`).

- [ ] **Step 4: Run both module gates and format.**
  Run `mvn -pl modules/ndopify-partner-central -am verify` and `mvn -pl modules/ndopify-server -am verify`; format with
  `mvn -pl <module> antrun:run@ktlint-format` on the two modules if either reports a violation (or pre-emptively on
  both). Expected: BUILD SUCCESS — ktlint, tests and JaCoCo coverage gate (server endpoint tests need the local MySQL
  and SMTP).

- [ ] **Step 5: Grep audit and commit.**
  Run `grep -rnE 'answeredOffers|acceptedOffers' modules --include='*.kt' | grep -v /target/` and confirm the only hits
  are the forbidden-name list of `AgentStatsLegacyFieldTest.kt`, the AC1 test in `AgentStatsEndpointTest.kt` and the
  AC3 test in `NdAgentClientTest.kt`. Then:

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceRules.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViews.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryViews.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceRulesTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAgentClientTest.kt
git commit -m "feat(npc): read the agent stats assignment counts without the offer fallback" -m "Refs #926"
```

---

## QA

```yaml
- ac: AC1
  type: covered
  title: "The stats response carries the assignment counts and no deprecated offer counts"
  note: "The endpoint integration test against the Flyway-migrated MySQL asserts the exact JSON field set and the same values on /stats and the deprecated /performance alias; deployment configuration cannot change a serialized response, so a check on TEST adds nothing."
- ac: AC2
  type: covered
  title: "Ma performance and the agent profile still show the same figures, an inactive type included"
  note: "View tests render both pages from the assignment fields, including an inactive type, and the real-Thymeleaf template tests render the same figures; no configuration changes the figures, so a check on TEST adds nothing."
- ac: AC3
  type: covered
  title: "Partner Central reads a mixed response with the old offer counts next to the assignment counts and ignores them"
  note: "The client test parses a payload carrying both old and new fields and reads the assignment counts; parsing runs in-process, so a check on TEST adds nothing."
- ac: AC4
  type: covered
  title: "The deprecated offer count names are gone from every module's main sources"
  note: "The AC4 source-scan test reads every module's main sources and fails on either old name; sources are not deployed, so a check on TEST adds nothing."
```
