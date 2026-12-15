# Show expired and completed visits on the Espace agent home — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #726 · **Epic:** none · **Blocked by:** none

**Goal:** Keep an expired or completed visit visible in the Espace agent home's *Visites* section for 72 hours after it ends, in read-only *Expirées* and *Terminées* groups, with a bounded server read that selects recently ended visits.

**Architecture:** `SearchVisitRequest` gains an optional `ended-from` instant; `VisitService.search` applies it only to `EXPIRED` (expiry = later of `createdAt + expire-after` and `requestedAt`) and `COMPLETED` (`checkedOutAt`), leaving other statuses and every existing filter untouched. Partner Central's `NdVisitClient.search` forwards the parameter, `VisitRules` owns the 72 h grace rule and `HOME` statuses, `VisitCards` builds the two new groups with the strongest-ended-first order and the existing card helpers, `HomeController` performs one bounded HOME search, and `templates/index.html` ports the approved prototype's two groups using the existing `visit-card` fragment. No CSS, JavaScript, migration, configuration key or new endpoint is added.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA Criteria API, MySQL 8, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, `MockRestServiceServer`, `MockMvc` with jsoup.

**Spec:** [story #726](https://github.com/wutsi/ndopify-mono/issues/726) — the enriched body, acceptance criteria AC1–AC7 and assumptions are the design artifact.

**Approved prototype (approved 2026-12-15):** [docs/prototype/partner-central/v2/index.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/index.html), its `assets/js/visit.js` and `README.md` record for #726. It is already committed on `main`; port it, never redesign it. No CSS, component or token was added there.

## File Structure

- `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/visit/dto/SearchVisitRequest.kt` — add the optional `endedFrom` query field (`ended-from`), additive and wire-compatible.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/service/VisitService.kt` — add the `ended-from` predicate to `search`, using the injected `VisitPolicyProperties.expireAfter`.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/endpoint/SearchRecentVisitEndpointTest.kt` (new) and `modules/ndopify-server/src/test/resources/db/test/visit/SearchRecentVisitEndpoint.sql` (new) — endpoint coverage for AC6.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdVisitClient.kt` — forward `endedFrom` as `ended-from` on `search`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitRules.kt` — `GRACE`, `HOME`, `graceFrom`, `endedAt`, `inGrace`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCardView.kt` — `VisitCardsView` gains `expired` and `completed` lists.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCards.kt` — filter/sort/build the two grace groups through shared helpers.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt` — one bounded HOME search with the cutoff and `VISITS_LIMIT = 100`.
- `modules/ndopify-partner-central/src/main/resources/templates/index.html` — *Expirées* then *Terminées* groups after the fold, plus the updated empty-state condition and template comment.
- `modules/ndopify-partner-central/src/main/resources/templates/fragments/visit-card.html` — comment only (the fragment is reused as is).
- Tests: `NdVisitClientTest.kt`, `VisitRulesTest.kt`, `VisitFixtures.kt`, `VisitCardsTest.kt`, `HomeControllerTest.kt`, `HomeTemplateTest.kt` under `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/`.

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1 | Task 3 `VisitCardsTest` (`AC1 - expired grace card`, `AC1 - grace cards keep the co-brokerage agent footer`); Task 5 `HomeTemplateTest` (`AC1 - expired visit renders read-only in Expirées`) |
| AC2 | Task 3 `VisitCardsTest` (`AC2 - completed grace card`); Task 5 `HomeTemplateTest` (`AC2 - completed visit renders read-only in Terminées`) |
| AC3 | Task 2 `VisitRulesTest` (`AC3 - ended at and the inclusive grace boundary`); Task 3 `VisitCardsTest` (`AC3 - grace window and statuses are exact`, `AC3 - ended grace sorts newest ended first`); Task 1 `SearchRecentVisitEndpointTest` boundary tests |
| AC4 | Task 4 `HomeControllerTest` (`AC4 - home visits read includes the grace window`); Task 5 `HomeTemplateTest` (`AC4 - grace groups follow the open visits and omit empty ones`, `AC4 - triage counts stay on open visits`) |
| AC5 | Task 5 `HomeTemplateTest` (`AC5 - grace cards keep customer and listing fallbacks`, existing `visits unavailable` / `not verified - no visit section`); Task 4 `HomeControllerTest` (`visits unavailable`) |
| AC6 | Task 1 `SearchRecentVisitEndpointTest` (all tests); Task 2 `NdVisitClientTest` (`AC6 - search forwards ended-from`) |
| AC7 | Task 5 `HomeTemplateTest` (`AC7 - grace cards are one real link with no scripted control`); full verification keeps visit/mandate/listing suites green and no CSS/JS/template beyond `index.html` and the fragment comment changes |

## Global Constraints

- **Modules:** `modules/ndopify-dto`, `modules/ndopify-server`, `modules/ndopify-partner-central`. `ndopify-web-core`, `ndopify-esignature`, `ndopify-web`, `DESIGN.md`, CSS and JavaScript are untouched.
- **SOC-1, SOC-2, SOC-4:** the query filter lives in `VisitService.search`; the grace arithmetic in `VisitRules`; card construction in `VisitCards`; `HomeController` only passes the cutoff and joins reads; the template only loops over the view model.
- **DRY-1, DRY-4:** one 72 h constant (`VisitRules.GRACE`), one end-instant rule (`VisitRules.endedAt`), one HOME status list (`VisitRules.HOME`), one `graceFrom` cutoff helper; status labels/tones come from `VisitRules.tag`; listing/customer/agent helpers already in `VisitCards` are reused; the contract stays in `ndopify-dto`.
- **KISS-1, KISS-5, YAGNI-1, YAGNI-2:** no new endpoint, error code, status, migration, configuration key, CSS rule, JavaScript or template fragment; extend the existing search with one optional filter and reuse `.visit-card`, `.visit-group`, `.status-tag`.
- **TDD-1, TDD-2, TDD-3, TDD-7, TDD-8:** every new behaviour starts as a failing test through the public surface (endpoint, client URL, pure rules, view model, MockMvc, rendered Thymeleaf); `kotlin.test` assertions only, mockito-kotlin, `MockRestServiceServer`; tests are named after their `AC<n>`.
- **DOC-2, DOC-3:** KDoc on the new/edited public rules, `VisitCards` and `HomeController.loadVisits`; update the template comments; no `AGENTS.md` change (feature facts belong in KDoc/tests/plan).
- **API-1, API-3, API-5, API-7, BIND-1:** `ended-from` is additive and optional; `ndopify-dto`, `ndopify-server` and `ndopify-partner-central` stay compatible whichever deploys first; the request stays bounded at `VISITS_LIMIT = 100`, `OffsetLimitPageRequest` still caps at 100; no response shape changes.
- **AUTH-1, AUTH-3, AUTH-4, AUTH-7:** the search stays authenticated and restricted by `VisitAccessService`; a caller naming another agent is still refused 403 `VISIT_ACCESS_DENIED` without confirming existence; the new parameter never widens scope.
- **TEN-2, TEN-6:** Hibernate's `@TenantId` filter still runs on every query; the endpoint test proves a recent ended visit of another tenant and another agent is excluded/refused.
- **SEC-2, SEC-4, SEC-5:** Thymeleaf renders escaped customer/listing text; no new log line or personal data; errors expose no internals. **PRIV-2, PRIV-6, PRIV-13, PRIV-19:** summaries carry no code, address, agent comment or feedback; the cards show only the existing summary fields; fixtures are synthetic.
- **WEB-1, WEB-2, WEB-3, WEB-5, A11Y-1, A11Y-2, A11Y-4, A11Y-6:** server-rendered, no JavaScript needed; mobile-first; status tags carry their words (*Expirée* / *Terminée*), the customer name is the card's real link, headings are `h3`, dates go through `TenantFormatter`/`VisitSlots`.
- **DS-1, DS-2, DS-3, DS-5:** port the approved prototype exactly (group labels, order, date wording, fallbacks); reuse existing components/tokens; omit empty groups and show the empty state only when every group is empty; no new styling.
- **OPS-4, OPS-9:** one bounded read (100 rows) for the home; a failed visit read shows the section unavailable; failed listing/customer secondary reads leave their line fallback.

## Review Focus

1. **The grace boundary and expiry formula drift.** An expired visit's end is `max(createdAt + policy.expireAfter, requestedAt)`, not `createdAt + 48 h` alone, and the boundary at `now − 72 h` is inclusive; completed visits use `checkedOutAt` and never a missing one. A wrong comparator, a timeout-style strict boundary or a requested-slot regression would show the wrong visits. Pin: Task 1 `expired expiry uses the later of the 48 h floor and the requested slot`, Task 2 `AC3 - ended at and the inclusive grace boundary`, Task 3 `AC3 - grace window and statuses are exact`.
2. **The home read asks for the wrong set or loses old rows.** The new NPC must request `REQUESTED + CONFIRMED + CHECKED_IN + EXPIRED + COMPLETED` with `ended-from = graceFrom(now)` and `limit = 100`; a call that asks only OPEN hides the feature, and asking ended statuses without the server filter lets old visits consume the cap. Pin: Task 4 `AC4 - home visits read includes the grace window` with exact argument verification and Task 1's boundary/limit tests.
3. **Old or non-grace-ended visits leak into the new groups.** `CANCELLED`, `NO_SHOW`, stale `REQUESTED`/`CONFIRMED`, completed visits without check-out and visits ended before the inclusive cutoff must never enter `expired` or `completed`. Pin: Task 3 `AC3 - grace window and statuses are exact` and Task 5's old-visit omission test.
4. **Existing groups and other pages regress.** `VisitCards.of` is also called by the mandate and listing pages (`VisitRules.COUNTED`), which read only `requested` and `upcoming`; the new lists must be additive defaults, existing group content/fold/actions/order unchanged, triage counts open-only, and the template's new groups must come after the fold. Pin: existing VisitCards/Mandate/Listing template tests, Task 5 `AC4 - grace groups follow the open visits and omit empty ones` and `AC4 - triage counts stay on open visits`.
5. **A grace card becomes actionable or loses its fallbacks.** Reusing `requestedVisitCard` would add confirm/change controls, and a non-null `expiresIn` would show a countdown; the cards must use `visitCard`, show *Expirée* neutral / *Terminée* success, keep the linked customer name, listing fallback and co-brokerage footer, and work without JavaScript. Pin: Task 3 card tests, Task 5 `AC1 - ...`, `AC2 - ...`, `AC5 - ...`, `AC7 - ...`.
6. **The shared contract changes in a breaking way.** `ended-from` must be optional and ignored by an older server; requests without it must return exactly today's results and order; refusals and tenant isolation must stay unchanged; no response field or error code changes. Pin: Task 1 `without ended-from the search is unchanged`, `other statuses are unaffected by ended-from` and `another agent is refused`; Task 2 client tests.

---

### Task 1: Add the optional `ended-from` filter to the server visit search (AC6)

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/visit/dto/SearchVisitRequest.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/service/VisitService.kt`
- Create: `modules/ndopify-server/src/test/resources/db/test/visit/SearchRecentVisitEndpoint.sql`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/endpoint/SearchRecentVisitEndpointTest.kt`

**Interfaces:**
- Consumes: `VisitService.policy.expireAfter` (`VisitPolicyProperties`), existing `VisitService.search` criteria builder, `AuthorizationAwareEndpointIntegrationTest`.
- Produces: `SearchVisitRequest.endedFrom: Instant? = null` bound with `@param:BindParam("ended-from")`; `GET /v1/visits?ended-from=<ISO instant>` keeps `EXPIRED` rows whose expiry `max(createdAt + policy.expireAfter, requestedAt)` is `>= ended-from`, keeps `COMPLETED` rows whose `checkedOutAt` is `>= ended-from`, and leaves statuses other than `EXPIRED`/`COMPLETED` unaffected. No method signature changes.

- [ ] **Step 1: Write the failing endpoint fixture.** Create `SearchRecentVisitEndpoint.sql` with only `T_VISIT` rows (the test's `@Sql` loads `VisitFixtures.sql` first). Use local tenant times (`Africa/Douala`), agent 20 for the caller, agent 30 for another agent and tenant 2 for isolation:

```sql
-- 20: EXPIRED, floor expiry 2026-11-03 00:00 (created 2026-11-01 00:00 + 48h)
-- 21: EXPIRED, requested slot later: expiry 2026-11-05 10:00
-- 22: COMPLETED, checked out 2026-11-04 12:00
-- 23: COMPLETED, checked out 2026-11-01 12:00 (old)
-- 24: CANCELLED, cancelled 2026-11-04 12:00 (non-grace status)
-- 25: CONFIRMED, scheduled 2026-12-01 10:00 (open)
-- 26: COMPLETED with NULL checked_out_at (never in grace)
-- 30: agent 30's recent EXPIRED (other agent)   90: tenant 2's recent EXPIRED (other tenant)
INSERT INTO T_VISIT(
    id, tenant_id, match_id, mandate_id, listing_id, agent_id, customer_id, status, type,
    requested_at, scheduled_at, code, checked_in_at, checked_out_at, cancelled_by, cancellation_reason,
    cancelled_at, created_at
) VALUES
    (20, 1, 1, 1, 101, 20, 10, 'EXPIRED', 'ON_SITE', '2026-11-02 10:00:00', NULL, NULL, NULL, NULL, NULL, NULL, NULL, '2026-11-01 00:00:00'),
    (21, 1, 1, 1, 101, 20, 10, 'EXPIRED', 'ON_SITE', '2026-11-05 10:00:00', NULL, NULL, NULL, NULL, NULL, NULL, NULL, '2026-11-01 00:00:00'),
    (22, 1, 1, 1, 101, 20, 10, 'COMPLETED', 'ON_SITE', '2026-11-03 10:00:00', '2026-11-04 11:00:00', '1111', '2026-11-04 11:05:00', '2026-11-04 12:00:00', NULL, NULL, NULL, '2026-11-01 00:00:00'),
    (23, 1, 1, 1, 101, 20, 10, 'COMPLETED', 'ON_SITE', '2026-10-31 10:00:00', '2026-11-01 11:00:00', '2222', '2026-11-01 11:05:00', '2026-11-01 12:00:00', NULL, NULL, NULL, '2026-10-30 00:00:00'),
    (24, 1, 1, 1, 101, 20, 10, 'CANCELLED', 'ON_SITE', '2026-11-01 10:00:00', '2026-12-02 10:00:00', NULL, NULL, NULL, 'CUSTOMER', 'Empêchement', '2026-11-04 12:00:00', '2026-11-01 00:00:00'),
    (25, 1, 1, 1, 101, 20, 10, 'CONFIRMED', 'ON_SITE', '2026-11-01 10:00:00', '2026-12-01 10:00:00', '3333', NULL, NULL, NULL, NULL, NULL, '2026-11-01 00:00:00'),
    (26, 1, 1, 1, 101, 20, 10, 'COMPLETED', 'ON_SITE', '2026-11-01 10:00:00', '2026-11-04 09:00:00', '4444', '2026-11-04 09:05:00', NULL, NULL, NULL, NULL, '2026-11-01 00:00:00'),
    (30, 1, 6, 4, 109, 30, 10, 'EXPIRED', 'ON_SITE', '2026-11-04 10:00:00', NULL, NULL, NULL, NULL, NULL, NULL, NULL, '2026-11-01 00:00:00'),
    (90, 2, 9, 9, 901, 90, 90, 'EXPIRED', 'ON_SITE', '2026-11-04 10:00:00', NULL, NULL, NULL, NULL, NULL, NULL, NULL, '2026-11-01 00:00:00');
```

- [ ] **Step 2: Write the failing endpoint tests.** Create `SearchRecentVisitEndpointTest` extending `AuthorizationAwareEndpointIntegrationTest` with `@Sql(value = ["/db/test/clean.sql", "/db/test/visit/VisitFixtures.sql", "/db/test/visit/SearchRecentVisitEndpoint.sql"])`. Use the existing `search(url)` and `at(date, hour, minute)` helpers (Douala zone):

```kotlin
@Test
fun `AC6 - ended-from keeps recent expired and completed visits`() {
    val visits = search("/v1/visits?status=EXPIRED&status=COMPLETED&ended-from=${at("2026-11-03", 12, 0)}")
    assertEquals(listOf(21L, 22L), visits.map { it.id }) // 20, 23, 26 old/null; 30 and 90 out of scope
}

@Test
fun `AC6 - the ended-from boundary is inclusive`() {
    assertEquals(
        listOf(20L, 21L),
        search("/v1/visits?status=EXPIRED&ended-from=${at("2026-11-03", 0, 0)}").map { it.id },
    )
    assertEquals(
        listOf(21L),
        search("/v1/visits?status=EXPIRED&ended-from=${at("2026-11-03", 0, 1)}").map { it.id },
    )
    assertEquals(
        listOf(22L),
        search("/v1/visits?status=COMPLETED&ended-from=${at("2026-11-04", 12, 0)}").map { it.id },
    )
}

@Test
fun `AC6 - expired expiry uses the later of the 48 h floor and the requested slot`() {
    assertEquals(
        listOf(21L),
        search("/v1/visits?status=EXPIRED&ended-from=${at("2026-11-05", 9, 0)}").map { it.id },
    )
    assertTrue(search("/v1/visits?status=EXPIRED&ended-from=${at("2026-11-05", 11, 0)}").isEmpty())
}

@Test
fun `AC6 - other statuses are unaffected by ended-from`() {
    assertEquals(
        listOf(21L, 25L),
        search("/v1/visits?status=CONFIRMED&status=EXPIRED&ended-from=${at("2026-11-05", 0, 0)}").map { it.id },
    )
}

@Test
fun `AC6 - without ended-from the search is unchanged`() {
    val visits = search("/v1/visits?status=EXPIRED&status=COMPLETED")
    assertEquals(setOf(20L, 21L, 22L, 23L, 26L), visits.map { it.id }.toSet())
}

@Test
fun `AC6 - another agent is refused and another tenant stays hidden`() {
    val response = rest.getForEntity(
        "/v1/visits?agent-id=30&ended-from=${at("2026-11-03", 0, 0)}",
        ErrorResponse::class.java,
    )
    assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
    assertEquals(ErrorCode.VISIT_ACCESS_DENIED, response.body?.error?.code)
}
```

- [ ] **Step 3: Run the new test to verify it fails.** Run:
`cd modules/ndopify-server && mvn -Pfast test -Dtest=SearchRecentVisitEndpointTest`
Expected: `SearchVisitRequest` has no `endedFrom` / binding does not filter, so the recent-ended assertions fail (the filtered requests return the older rows too); the access test passes.

- [ ] **Step 4: Add the optional field to the DTO.** In `SearchVisitRequest`, add the trailing defaulted parameter with the kebab-case binding and a KDoc comment that says only `EXPIRED` and `COMPLETED` are affected:

```kotlin
@param:BindParam("ended-from") val endedFrom: Instant? = null,
```

- [ ] **Step 5: Add the predicate to `VisitService.search`.** After the `statuses` predicate and before `scheduledFrom`, add:

```kotlin
request.endedFrom?.let { ended ->
    val since = Date.from(ended)
    val expiredSince = Date(since.time - policy.expireAfter.toMillis())
    predicates.add(
        cb.or(
            cb.and(
                cb.equal(root.get<VisitStatus>("status"), VisitStatus.EXPIRED),
                cb.or(
                    cb.greaterThanOrEqualTo(root.get<Date>("createdAt"), expiredSince),
                    cb.greaterThanOrEqualTo(root.get<Date>("requestedAt"), since),
                ),
            ),
            cb.and(
                cb.equal(root.get<VisitStatus>("status"), VisitStatus.COMPLETED),
                cb.greaterThanOrEqualTo(root.get<Date>("checkedOutAt"), since),
            ),
            cb.not(root.get<VisitStatus>("status").`in`(listOf(VisitStatus.EXPIRED, VisitStatus.COMPLETED))),
        ),
    )
}
```

Keep the existing sort, limit and all other predicates untouched; `expiredSince` is `since - expireAfter`, so `createdAt >= expiredSince` is `createdAt + expireAfter >= since` and the `OR requestedAt >= since` is exactly `max(createdAt + expireAfter, requestedAt) >= since`.

- [ ] **Step 6: Run the server search tests to verify they pass.** Run:
`cd modules/ndopify-server && mvn -Pfast test -Dtest=SearchRecentVisitEndpointTest,SearchVisitEndpointTest`
Expected: PASS for both (existing search tests prove no regression when `ended-from` is absent).

- [ ] **Step 7: Commit.**

```bash
git add modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/visit/dto/SearchVisitRequest.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/service/VisitService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/endpoint/SearchRecentVisitEndpointTest.kt \
  modules/ndopify-server/src/test/resources/db/test/visit/SearchRecentVisitEndpoint.sql
git commit -m "feat(dto, server): filter recent ended visits by ended-from" -m "Refs #726"
```

### Task 2: Forward the cutoff in the Partner Central client and own the grace rule (AC3, AC6)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdVisitClient.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitRules.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdVisitClientTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitRulesTest.kt`

**Interfaces:**
- Consumes: Task 1's `ended-from` query parameter.
- Produces:
  - `NdVisitClient.search(agentId: Long, statuses: List<VisitStatus>, limit: Int = 20, mandateId: Long? = null, endedFrom: Instant? = null): List<VisitSummary>` — appends `ended-from=<Instant>` only when `endedFrom != null`; existing callers with defaults keep the same URL.
  - `VisitRules.GRACE: Long` = `3 * DAY` (72 h in milliseconds), `VisitRules.HOME: List<VisitStatus>` = `OPEN + listOf(EXPIRED, COMPLETED)`, `VisitRules.graceFrom(now: Long): Instant` = `Instant.ofEpochMilli(now - GRACE)`, `VisitRules.endedAt(visit: Visit): Long?` (`EXPIRED` → `expiresAt(visit)`, `COMPLETED` → `checkedOutAt?.time`, else `null`), `VisitRules.inGrace(visit: Visit, now: Long): Boolean` = `endedAt(visit) >= now - GRACE` (inclusive, false when null).

- [ ] **Step 1: Write the failing client test.** In `NdVisitClientTest`, add a test that expects the cutoff in the query string and returns a summary:

```kotlin
@Test
fun `AC6 - search forwards ended-from`() {
    server.expect(
        requestTo(
            "http://localhost:8080/v1/visits?agent-id=20&status=EXPIRED&status=COMPLETED" +
                "&ended-from=2026-11-02T10:00:00Z&limit=100",
        ),
    )
        .andExpect(method(HttpMethod.GET))
        .andRespond(
            withSuccess(
                json(SearchVisitResponse(listOf(VisitSummary(id = 7001, status = VisitStatus.EXPIRED)))),
                MediaType.APPLICATION_JSON,
            ),
        )

    assertEquals(
        listOf(7001L),
        client.search(
            20,
            listOf(VisitStatus.EXPIRED, VisitStatus.COMPLETED),
            limit = 100,
            endedFrom = Instant.parse("2026-11-02T10:00:00Z"),
        ).map { it.id },
    )
    server.verify()
}
```

If the URI builder encodes `:` in the expected query, keep the assertion exact to the builder's output (the contract is the same `ended-from` value) — never rewrite the production URL into another form.

- [ ] **Step 2: Write the failing rules tests.** In `VisitRulesTest`, add:

```kotlin
@Test
fun `AC3 - home statuses and grace window`() {
    assertEquals(
        listOf(
            VisitStatus.REQUESTED, VisitStatus.CONFIRMED, VisitStatus.CHECKED_IN,
            VisitStatus.EXPIRED, VisitStatus.COMPLETED,
        ),
        VisitRules.HOME,
    )
    assertEquals(3 * 24 * hour, VisitRules.GRACE)
    assertEquals(date("2026-11-02T10:00:00Z").toInstant(), VisitRules.graceFrom(NOW))
}

@Test
fun `AC3 - ended at and the inclusive grace boundary`() {
    val expired = VisitFixtures.expired()
    assertEquals(VisitRules.expiresAt(expired), VisitRules.endedAt(expired))
    assertEquals(VisitFixtures.completed().checkedOutAt!!.time, VisitRules.endedAt(VisitFixtures.completed()))
    assertNull(VisitRules.endedAt(VisitFixtures.requested()))
    assertNull(VisitRules.endedAt(VisitFixtures.completed().copy(checkedOutAt = null)))

    val ended = VisitFixtures.completed().checkedOutAt!!.time
    assertTrue(VisitRules.inGrace(VisitFixtures.completed(), ended + VisitRules.GRACE))
    assertFalse(VisitRules.inGrace(VisitFixtures.completed(), ended + VisitRules.GRACE + 1))
    assertFalse(VisitRules.inGrace(VisitFixtures.completed().copy(checkedOutAt = null), NOW))
    assertFalse(VisitRules.inGrace(VisitFixtures.requested().copy(status = VisitStatus.CANCELLED), NOW))
}
```

- [ ] **Step 3: Run the new tests to verify they fail.** Run:
`mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='NdVisitClientTest,VisitRulesTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: compilation fails on missing `endedFrom`, `GRACE`, `HOME`, `graceFrom`, `endedAt`, `inGrace` and `VisitFixtures.expired`.

- [ ] **Step 4: Add the grace rules.** In `VisitRules`, add the public `GRACE` constant next to `DAY`, the `HOME` list next to `OPEN`, and the three helpers with KDoc stating the expiry formula, `checkedOutAt`, and the inclusive `now - GRACE` cutoff. In `NdVisitClient`, add `endedFrom: Instant? = null` to `search`, pass it through private `find(...)`, and append `endedFrom?.let { uri.queryParam("ended-from", it) }` after the status query parameters and before `limit` (existing no-cutoff URLs stay byte-identical). Add `fun expired()` to `VisitFixtures`:

```kotlin
fun expired() = requested().copy(
    status = VisitStatus.EXPIRED,
    createdAt = date("2026-11-01T10:00:00Z"),
    requestedAt = date("2026-11-03T09:30:00Z"),
)
```

Its expiry is `2026-11-03T10:00:00Z` (the 48 h floor is later than the requested slot), inside `NOW`'s 72 h window.

- [ ] **Step 5: Run the tests to verify they pass.** Run the Step 3 command again. Expected: PASS, including every existing `NdVisitClientTest` and `VisitRulesTest` unchanged.

- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdVisitClient.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitRules.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdVisitClientTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitRulesTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitFixtures.kt
git commit -m "feat(npc): own the visit grace window and forward ended-from" -m "Refs #726"
```

### Task 3: Model the expired and completed visit cards (AC1, AC2, AC3)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCardView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCards.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCardsTest.kt`

**Interfaces:**
- Consumes: Task 2's `VisitRules.HOME`, `GRACE`, `endedAt`, `inGrace`; existing `VisitCards` helpers `name`, `coBrokerage`, `agent`, `listing`, `visitKind`, `whenText`.
- Produces: `VisitCardsView.expired: List<VisitCardView> = emptyList()` and `VisitCardsView.completed: List<VisitCardView> = emptyList()` (appended with defaults so existing constructors and mandate/listing callers are source-compatible). `VisitCards.of(...)` populates both from the same `visits` list: `EXPIRED` with `VisitRules.inGrace` sorted by `endedAt` descending, `COMPLETED` with `VisitRules.inGrace` sorted by `endedAt` descending; each card has `tag = stateTag = VisitRules.tag(Panel.EXPIRED/COMPLETED)`, no `expiresAt`/`expiresIn`, `urgent = false`, the same customer name/link identity, type · listing line and co-brokerage agent footer as open cards.

- [ ] **Step 1: Write the failing view-model tests.** In `VisitCardsTest`, add:

```kotlin
@Test
fun `AC1 - expired grace card`() {
    val cards = of(listOf(summary(VisitFixtures.expired())))
    val card = cards.expired.single()

    assertEquals(7001L, card.id)
    assertEquals("Sandrine Eboa", card.customerName)
    assertEquals(VisitStatus.EXPIRED, card.status)
    assertEquals(VisitRules.Tag("Expirée", "neutral"), card.tag)
    assertEquals(card.tag, card.stateTag)
    assertEquals("mar. 3 novembre 2026 à 10:30", card.whenLabel)
    assertEquals("Sur place · Appartement 3 chambres · Bonapriso", card.listing)
    assertNull(card.expiresAt)
    assertNull(card.expiresIn)
    assertFalse(card.urgent)
    assertTrue(cards.requested.isEmpty())
    assertTrue(cards.upcoming.isEmpty())
    assertTrue(cards.completed.isEmpty())
}

@Test
fun `AC2 - completed grace card`() {
    val cards = of(listOf(summary(VisitFixtures.completed())))
    val card = cards.completed.single()

    assertEquals(VisitStatus.COMPLETED, card.status)
    assertEquals(VisitRules.Tag("Terminée", "success"), card.tag)
    assertEquals("Aujourd'hui · 10:30", card.whenLabel)
    assertEquals("Sur place · Appartement 3 chambres · Bonapriso", card.listing)
    assertNull(card.expiresAt)
    assertNull(card.expiresIn)
    assertTrue(cards.expired.isEmpty())
}

@Test
fun `AC3 - ended grace sorts newest ended first`() {
    val newerExpired = VisitFixtures.expired().copy(id = 7002) // expiry 2026-11-03T10:00Z
    val olderExpired = VisitFixtures.expired().copy(
        id = 7003,
        createdAt = date("2026-11-01T08:00:00Z"),
        requestedAt = date("2026-11-02T08:00:00Z"),
    ) // expiry 2026-11-03T08:00Z
    val newerCompleted = VisitFixtures.completed().copy(id = 7004) // checked out NOW - 25 min
    val olderCompleted = VisitFixtures.completed().copy(
        id = 7005,
        checkedOutAt = date("2026-11-04T10:00:00Z"),
    )

    val cards = of(
        listOf(summary(newerExpired), summary(olderExpired), summary(newerCompleted), summary(olderCompleted)),
    )

    assertEquals(listOf(7002L, 7003L), cards.expired.map { it.id })
    assertEquals(listOf(7004L, 7005L), cards.completed.map { it.id })
}
```

```kotlin
@Test
fun `AC3 - grace window and statuses are exact`() {
    val boundaryExpired = VisitFixtures.expired().copy(
        id = 7002,
        createdAt = date("2026-10-31T10:00:00Z"),
        requestedAt = date("2026-11-01T09:00:00Z"),
    ) // expiry = NOW - 72 h exactly
    val oldExpired = VisitFixtures.expired().copy(
        id = 7003,
        createdAt = date("2026-10-29T10:00:00Z"),
        requestedAt = date("2026-10-31T09:00:00Z"),
    )
    val boundaryCompleted = VisitFixtures.completed().copy(
        id = 7004,
        checkedOutAt = date("2026-11-02T10:00:00Z"),
    )
    val oldCompleted = VisitFixtures.completed().copy(
        id = 7005,
        checkedOutAt = date("2026-11-02T09:59:59.999Z"),
    )
    val nullCheckout = VisitFixtures.completed().copy(id = 7006, checkedOutAt = null)
    val cancelled = VisitFixtures.confirmed().copy(
        id = 7007,
        status = VisitStatus.CANCELLED,
        cancelledAt = date("2026-11-05T09:00:00Z"),
    )
    val noShow = VisitFixtures.confirmed().copy(
        id = 7008,
        status = VisitStatus.NO_SHOW,
        scheduledAt = date("2026-11-04T09:00:00Z"),
    )

    val cards = of(
        listOf(
            summary(boundaryExpired), summary(oldExpired), summary(boundaryCompleted),
            summary(oldCompleted), summary(nullCheckout), summary(cancelled), summary(noShow),
        ),
    )

    assertEquals(listOf(7002L), cards.expired.map { it.id })
    assertEquals(listOf(7004L), cards.completed.map { it.id })
    assertTrue(cards.requested.isEmpty())
    assertTrue(cards.upcoming.isEmpty())
}

@Test
fun `AC1 - grace cards keep the co-brokerage agent footer and fallbacks`() {
    val card = VisitCards.of(
        listOf(summary(VisitFixtures.expired().copy(listingId = 3012, customerId = 999))),
        mapOf(3012L to listingSummary().copy(agentId = VisitFixtures.OTHER_AGENT_ID)),
        emptyMap(),
        LOCATIONS,
        NOW,
        TENANT,
        VisitFixtures.FORMATTER,
        agents = mapOf(VisitFixtures.OTHER_AGENT_ID to VisitFixtures.OTHER_AGENT),
        back = "/#visits-title",
    ).expired.single()

    assertEquals("Client", card.customerName)
    assertEquals("Sur place · Appartement 3 chambres · Bonapriso", card.listing)
    assertTrue(card.coBrokerage)
    assertEquals("Clarisse Mbarga", card.agent?.name)
    assertEquals("/agent?id=30&back=/%23visits-title", card.agent?.profileUrl)
}
```

- [ ] **Step 2: Run the view-model tests to verify they fail.** Run:
`mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='VisitCardsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: compilation fails on missing `expired`/`completed` fields.

- [ ] **Step 3: Add the view fields and build the groups.** Append `expired` and `completed` to `VisitCardsView` with defaults. In `VisitCards.of`, keep requested/upcoming construction unchanged, then build:
  - `expired`: `EXPIRED` visits with `VisitRules.inGrace(visit, now)`, sorted by `VisitRules.endedAt(it)` descending, `whenLabel = VisitSlots.dateTimeLabel(visit.requestedAt, tenant, formatter)` (requested slot, no relative wording);
  - `completed`: `COMPLETED` visits with `VisitRules.inGrace(visit, now)`, sorted by `VisitRules.endedAt(it)` descending, `whenLabel = VisitRules.whenLabel(visit.scheduledAt ?: visit.checkedOutAt ?: visit.requestedAt, today, tenant, formatter)` (scheduled slot with existing Aujourd'hui wording).
  Build each card through one private helper using the existing `name`, `coBrokerage`, `agent`, `listing`, `visitKind` and `whenText` helpers; set `tag` and `stateTag` to `VisitRules.tag(Panel.EXPIRED)` / `VisitRules.tag(Panel.COMPLETED)`, `expiresAt = null`, `expiresIn = null`, `urgent = false`, and pass `agents`/`back` for the co-brokerage footer. Update the `VisitCards` KDoc to describe both grace groups and their order.

- [ ] **Step 4: Run the view tests to verify they pass.** Run the Step 2 command again. Expected: PASS, including the existing `VisitCardsTest` cases.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCardView.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCards.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCardsTest.kt
git commit -m "feat(npc): model the home's expired and completed visit cards" -m "Refs #726"
```

### Task 4: Read the home's open and recently ended visits (AC4, AC5)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeControllerTest.kt`

**Interfaces:**
- Consumes: Task 1's `ended-from`, Task 2's `NdVisitClient.search(..., endedFrom = ...)` and `VisitRules.HOME`/`graceFrom`, Task 3's `VisitCardsView.expired`/`completed`.
- Produces: `HomeController.VISITS_LIMIT = 100` (companion constant); `loadVisits(agent: Agent, now: Long)` calls `visitClient.search(agent.id, VisitRules.HOME, limit = VISITS_LIMIT, endedFrom = VisitRules.graceFrom(now))` once and returns `null` on `RestClientException`; `show` calls `parallel.async { loadVisits(agent, now) }`; all other home sections and counts unchanged.

- [ ] **Step 1: Write the failing controller test.** In `HomeControllerTest`, add the helper and tests:

```kotlin
private fun stubVisits(visits: List<VisitSummary>, now: Long = VisitFixtures.NOW) {
    doReturn(visits).whenever(visitClient)
        .search(AGENT.id, VisitRules.HOME, HomeController.VISITS_LIMIT, null, VisitRules.graceFrom(now))
}

@Test
fun `AC4 - home visits read includes the grace window`() {
    doReturn(VisitFixtures.NOW).whenever(clock).millis()
    val oldExpired = VisitFixtures.expired().copy(
        id = 7009,
        createdAt = VisitFixtures.date("2026-10-20T10:00:00Z"),
        requestedAt = VisitFixtures.date("2026-10-22T09:00:00Z"),
    )
    stubVisits(
        listOf(
            VisitFixtures.summary(VisitFixtures.requested()),
            VisitFixtures.summary(VisitFixtures.expired()),
            VisitFixtures.summary(VisitFixtures.completed()),
            VisitFixtures.summary(oldExpired),
        ),
    )

    val result = mvc.perform(get("/")).andReturn()

    verify(visitClient).search(
        AGENT.id, VisitRules.HOME, HomeController.VISITS_LIMIT, null, VisitRules.graceFrom(VisitFixtures.NOW),
    )
    val visits = visitCards(result)
    assertEquals(1, visits.requested.size)
    assertEquals(1, visits.expired.size)
    assertEquals(1, visits.completed.size)
    assertEquals(false, visits.unavailable)
}
```

Update every existing `HomeControllerTest` visit stub from `search(AGENT.id, VisitRules.OPEN)` to `stubVisits(...)` with the same visit list (and the changed-clock test at `visits unavailable`/`no customers` accordingly), and widen the setUp/never matchers to the five-argument call (`search(any(), any(), any(), anyOrNull(), anyOrNull())`).

- [ ] **Step 2: Run the controller tests to verify they fail.** Run:
`mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='HomeControllerTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: `AC4 - home visits read includes the grace window` fails (the controller still requests `OPEN`).

- [ ] **Step 3: Update `HomeController`.** Add `const val VISITS_LIMIT = 100` to the companion and change `loadVisits` to:

```kotlin
private fun loadVisits(agent: Agent, now: Long): List<VisitSummary>? =
    try {
        visitClient.search(
            agent.id,
            VisitRules.HOME,
            limit = VISITS_LIMIT,
            endedFrom = VisitRules.graceFrom(now),
        )
    } catch (ex: RestClientException) {
        LOGGER.warn("No visits for agent ${agent.id}: ${ex.message}")
        null
    }
```

Change the wave-1 call to `loadVisits(agent, now)`. Keep `loadVisitListings`, `loadVisitCustomers`, `visitAgents`, `requestedCount`, `todayCount` and `todayHref` logically unchanged (the ended visits join the existing secondary joins so their listing/customer/agent lines resolve; they never enter `upcoming`, so the triage counts stay open-only). Update the class KDoc for the *Visites* section's new grace groups.

- [ ] **Step 4: Run the controller and visit-view tests to verify they pass.** Run:
`mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='HomeControllerTest,VisitCardsTest,VisitRulesTest,NdVisitClientTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeControllerTest.kt
git commit -m "feat(npc): read recent ended visits on the Espace agent home" -m "Refs #726"
```

### Task 5: Port the approved prototype into the home template (AC1, AC2, AC4, AC5, AC7)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/index.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/visit-card.html` (comment only)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt`

**Interfaces:**
- Consumes: Task 3's `VisitCardsView.expired`/`completed` and the existing `fragments/visit-card.html :: visitCard(v)` fragment; Task 4's controller read.
- Produces: after `<details class="visit-more">` and before the empty-state paragraph, two `.visit-group` blocks guarded by `th:if="${!#lists.isEmpty(visits.expired)}"` (`data-visit-group="expired"`, `<h3 class="visit-group__title">Expirées</h3>`) and `th:if="${!#lists.isEmpty(visits.completed)}"` (`data-visit-group="completed"`, `<h3 class="visit-group__title">Terminées</h3>`), each iterating its list with `visitCard(v)`; the empty state adds `#lists.isEmpty(visits.expired)` and `#lists.isEmpty(visits.completed)` to its condition.

- [ ] **Step 1: Write the failing template tests.** In `HomeTemplateTest`, update the visit stubs to the same `stubVisits` helper as Task 4 and widen the unavailable/never matchers to five arguments. Add:

```kotlin
@Test
fun `AC1 - expired visit renders read-only in Expirees`() {
    doReturn(VisitFixtures.NOW).whenever(clock).millis()
    stubVisits(
        listOf(
            VisitFixtures.summary(VisitFixtures.requested().copy(id = 7001)),
            VisitFixtures.summary(VisitFixtures.confirmed().copy(id = 7005)),
            VisitFixtures.summary(VisitFixtures.expired().copy(id = 7002)),
            VisitFixtures.summary(VisitFixtures.completed().copy(id = 7003)),
        ),
    )
    doReturn(listOf(VisitFixtures.listingSummary())).whenever(listingClient).searchByIds(any())
    doReturn(listOf(VisitFixtures.customerSummary())).whenever(customerClient).search(any())

    val page = render(get("/"))

    assertEquals(
        listOf("requested", "upcoming", "expired", "completed"),
        page.select("[data-visits-section] > .visit-group").map { it.attr("data-visit-group") },
    )
    assertEquals("Expirées", page.selectFirst("[data-visit-group=expired] .visit-group__title")?.text())
    val card = page.selectFirst("[data-visit-group=expired] [data-visit-card]")!!
    assertEquals("7002", card.attr("data-visit-id"))
    assertEquals("/visits/7002", card.selectFirst("[data-visit-link]")?.attr("href"))
    assertEquals("Sandrine Eboa", card.selectFirst("[data-visit-link]")?.text())
    assertEquals("Expirée", card.selectFirst("[data-visit-tag]")?.text())
    assertEquals("status-tag status-tag--neutral", card.selectFirst("[data-visit-tag]")?.className())
    assertEquals("mar. 3 novembre 2026 à 10:30", card.selectFirst("[data-visit-when]")?.text())
    assertEquals("Sur place · Appartement 3 chambres · Bonapriso", card.selectFirst("[data-visit-listing]")?.text())
    assertNull(card.selectFirst("[data-visit-timer]"))
    assertNull(card.selectFirst("[data-visit-actions]"))
    assertNull(card.selectFirst("form"))
}

@Test
fun `AC2 - completed visit renders read-only in Terminees`() {
    doReturn(VisitFixtures.NOW).whenever(clock).millis()
    stubVisits(listOf(VisitFixtures.summary(VisitFixtures.completed().copy(id = 7003))))
    doReturn(listOf(VisitFixtures.listingSummary())).whenever(listingClient).searchByIds(any())
    doReturn(listOf(VisitFixtures.customerSummary())).whenever(customerClient).search(any())

    val page = render(get("/"))
    assertEquals("Terminées", page.selectFirst("[data-visit-group=completed] .visit-group__title")?.text())
    val card = page.selectFirst("[data-visit-group=completed] [data-visit-card]")!!
    assertEquals("/visits/7003", card.selectFirst("[data-visit-link]")?.attr("href"))
    assertEquals("Terminée", card.selectFirst("[data-visit-tag]")?.text())
    assertEquals("status-tag status-tag--success", card.selectFirst("[data-visit-tag]")?.className())
    assertEquals("Aujourd'hui · 10:30", card.selectFirst("[data-visit-when]")?.text())
    assertNull(card.selectFirst("[data-visit-timer]"))
    assertNull(card.selectFirst("[data-visit-actions]"))
    assertNull(card.selectFirst("form"))
}
```

Add the remaining tests:

```kotlin
@Test
fun `AC4 - grace groups follow the open visits and omit empty ones`() {
    doReturn(VisitFixtures.NOW).whenever(clock).millis()
    stubVisits(listOf(VisitFixtures.summary(VisitFixtures.expired().copy(id = 7002))))
    doReturn(listOf(VisitFixtures.listingSummary())).whenever(listingClient).searchByIds(any())
    doReturn(listOf(VisitFixtures.customerSummary())).whenever(customerClient).search(any())

    val page = render(get("/"))
    assertNotNull(page.selectFirst("[data-visit-group=expired]"))
    assertNull(page.selectFirst("[data-visit-group=completed]"))
    assertNull(page.selectFirst("[data-visits-empty]"))

    doReturn(VisitFixtures.NOW).whenever(clock).millis()
    val old = VisitFixtures.expired().copy(
        id = 7009,
        createdAt = VisitFixtures.date("2026-10-20T10:00:00Z"),
        requestedAt = VisitFixtures.date("2026-10-22T09:00:00Z"),
    )
    stubVisits(listOf(VisitFixtures.summary(old)))
    val empty = render(get("/"))
    assertNull(empty.selectFirst("[data-visit-group=expired]"))
    assertNull(empty.selectFirst("[data-visit-group=completed]"))
    assertNotNull(empty.selectFirst("[data-visits-empty]"))
}

@Test
fun `AC4 - triage counts stay on open visits`() {
    doReturn(VisitFixtures.NOW).whenever(clock).millis()
    stubVisits(
        listOf(
            VisitFixtures.summary(VisitFixtures.expired().copy(id = 7002)),
            VisitFixtures.summary(VisitFixtures.completed().copy(id = 7003)),
        ),
    )
    doReturn(listOf(VisitFixtures.listingSummary())).whenever(listingClient).searchByIds(any())
    doReturn(listOf(VisitFixtures.customerSummary())).whenever(customerClient).search(any())

    val page = render(get("/"))
    assertNull(page.selectFirst(".home-intro__counts"))
    assertNotNull(page.selectFirst("[data-visit-group=expired]"))
    assertNotNull(page.selectFirst("[data-visit-group=completed]"))
}

@Test
fun `AC5 - grace cards keep customer and listing fallbacks`() {
    doReturn(VisitFixtures.NOW).whenever(clock).millis()
    stubVisits(
        listOf(
            VisitFixtures.summary(VisitFixtures.expired().copy(id = 7002)),
            VisitFixtures.summary(VisitFixtures.completed().copy(id = 7003)),
        ),
    )
    doReturn(emptyList<ListingSummary>()).whenever(listingClient).searchByIds(any())
    doThrow(ResourceAccessException("timeout")).whenever(customerClient).search(any())

    val page = render(get("/"))
    val card = page.selectFirst("[data-visit-group=expired] [data-visit-card]")!!
    assertEquals("Client", card.selectFirst("[data-visit-link]")?.text())
    assertEquals("Sur place · Annonce n° 3012", card.selectFirst("[data-visit-listing]")?.text())
    assertNull(page.selectFirst("[data-visits-unavailable]"))
}

@Test
fun `AC7 - grace cards are one real link with no scripted control`() {
    doReturn(VisitFixtures.NOW).whenever(clock).millis()
    stubVisits(listOf(VisitFixtures.summary(VisitFixtures.expired().copy(id = 7002))))
    doReturn(listOf(VisitFixtures.listingSummary())).whenever(listingClient).searchByIds(any())
    doReturn(listOf(VisitFixtures.customerSummary())).whenever(customerClient).search(any())

    val card = render(get("/")).selectFirst("[data-visit-group=expired] [data-visit-card]")!!
    assertEquals(1, card.select("a").size)
    assertEquals("/visits/7002", card.selectFirst("a")?.attr("href"))
    assertTrue(card.select("button, form, details, select").isEmpty())
    assertEquals("Expirée", card.selectFirst("[data-visit-tag]")?.text())
}
```

- [ ] **Step 2: Run the template tests to verify they fail.** Run:
`mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='HomeTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: the new grace tests fail (the template has no *Expirées*/*Terminées* groups; the request stub fails/renders no ended cards).

- [ ] **Step 3: Port the approved prototype's two groups.** In `templates/index.html`, after the `visit-more` `<details>` block and before `<p class="assignments__empty" data-visits-empty ...>`, insert the approved static markup using the existing `visitCard` fragment (no new CSS classes, no timer, no actions, no `requestedVisitCard`):

```html
<div class="visit-group" th:if="${!#lists.isEmpty(visits.expired)}" data-visit-group="expired">
    <h3 class="visit-group__title">Expirées</h3>
    <ul class="assignments visit-cards" data-visit-list>
        <th:block th:each="v : ${visits.expired}">
            <li th:replace="~{fragments/visit-card :: visitCard(${v})}"></li>
        </th:block>
    </ul>
</div>
<div class="visit-group" th:if="${!#lists.isEmpty(visits.completed)}" data-visit-group="completed">
    <h3 class="visit-group__title">Terminées</h3>
    <ul class="assignments visit-cards" data-visit-list>
        <th:block th:each="v : ${visits.completed}">
            <li th:replace="~{fragments/visit-card :: visitCard(${v})}"></li>
        </th:block>
    </ul>
</div>
```

Update the empty-state `th:if` condition to add `and #lists.isEmpty(visits.expired) and #lists.isEmpty(visits.completed)` while keeping `and !visits.unavailable`. Update the top template comment (the Thymeleaf `<!--/* ... */-->` block) to describe the two grace groups after the open/upcoming groups and their fold, the 72 h window, read-only cards and open-only triage counts. Update only the comment of `fragments/visit-card.html` to state the fragment is shared by ongoing, day-grouped, folded and ended-grace lists; change no markup there.

- [ ] **Step 4: Run the template and related suites to verify they pass.** Run:
`mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='HomeTemplateTest,VisitTemplateTest,MandateTemplateTest,ListingTemplateTest,VisitCardsTest,HomeControllerTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS (existing visit/mandate/listing template tests stay green, proving only *Visites* changed).

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/index.html \
  modules/ndopify-partner-central/src/main/resources/templates/fragments/visit-card.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt
git commit -m "feat(npc): render expired and completed visits on the home" -m "Refs #726"
```

### Task 6: Final verification and audit

**Files:** none new.

- [ ] **Step 1: Run the full reactor verification.** From the repository root run:
`mvn verify -Dheadless=true`
Expected: BUILD SUCCESS — ktlint, the server endpoint tests with MySQL, the NPC tests including `page-scripts.test.mjs`, and the JaCoCo coverage gates. Report any environment gap honestly; never work around it.

- [ ] **Step 2: Audit the diff and scope.** Run `git diff --stat origin/main` and confirm it touches only:
`modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/visit/dto/SearchVisitRequest.kt`,
`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/service/VisitService.kt`,
the new server endpoint test/fixture,
`NdVisitClient.kt`, `VisitRules.kt`, `VisitCardView.kt`, `VisitCards.kt`, `HomeController.kt`,
`templates/index.html`, `templates/fragments/visit-card.html` (comment only),
and the named tests/fixtures. Confirm no `ndopify-web-core`, `ndopify-esignature`, `ndopify-web`, CSS, JavaScript, migration, `AGENTS.md`, `docs/prd/` or `docs/prototype/` change rides in the implementation commits (the approved prototype commit is separate on `main`).

- [ ] **Step 3: Audit the port and the read.** Confirm `templates/index.html` contains the `data-visit-group="expired"` / `"completed"` groups after `visit-more`, the headings *Expirées* / *Terminées*, the fragment `visitCard` (never `requestedVisitCard`), the extended empty-state condition, and the updated Thymeleaf comment. Confirm `HomeController.loadVisits` is the only home visit search and passes `VisitRules.HOME`, `VISITS_LIMIT = 100` and `VisitRules.graceFrom(now)`; confirm `VisitRules` has one `GRACE`, one `endedAt` and one `inGrace`; confirm `VisitService` applies `ended-from` only to `EXPIRED` and `COMPLETED` and leaves other statuses untouched.

## Self-review

- **Spec coverage:** AC1 → Task 3 expired card + Task 5 template group; AC2 → Task 3 completed card + Task 5 template group; AC3 → Task 1 boundaries + Task 2 rules + Task 3 filter/sort; AC4 → Task 4 read + Task 5 order/empty/counts; AC5 → Task 4 failed read + Task 5 fallbacks; AC6 → Task 1 endpoint filter/access/tenant + Task 2 client; AC7 → Task 5 link/no-control test + existing suites + final verification.
- **Placeholders:** none; every test step names its concrete fixtures and assertions.
- **Type consistency:** `SearchVisitRequest.endedFrom: Instant?`, `NdVisitClient.search(..., endedFrom: Instant?)`, `VisitRules.graceFrom(now): Instant`, `VisitRules.HOME`, `VisitRules.GRACE`, `VisitRules.endedAt(visit): Long?`, `VisitRules.inGrace(visit, now)`, `VisitCardsView.expired/completed: List<VisitCardView>`, `HomeController.VISITS_LIMIT` match across tasks.
- **Review Focus:** every listed failure mode has a failing test in its owning task.

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so no runner runs on TEST. The browser checks are `manual` with that reason; the boundary, server, fallback and markup checks are pinned by the repository's tests (`covered`). Run the manual checks on TEST after the deployment with a signed-in verified agent whose home has recent expired/completed visits and the approved prototype open for comparison.

```yaml
- ac: AC1
  type: manual
  title: Expired visits stay read-only in Expirées for 3 days
  expect:
    - On the Espace agent home, the Visites section shows a group headed Expirées after the open/upcoming groups and their fold.
    - An expired visit whose expiry is within the last 72 h appears there with the status tag Expirée (neutral), the customer name linking to its visit page, the requested-slot date line and the listing line; it has no countdown and no confirm/change control.
    - An expired visit older than 72 h is not shown in the section.
  note: no runner on — the profile configures no qa.ui; needs a signed-in agent with a recent expired visit and a browser.
  prototype: docs/prototype/partner-central/v2/index.html

- ac: AC2
  type: manual
  title: Completed visits stay read-only in Terminées for 3 days
  expect:
    - On the Espace agent home, the Visites section shows a group headed Terminées after Expirées.
    - A completed visit whose check-out is within the last 72 h appears there with the status tag Terminée (success), the customer name linking to its visit page, the scheduled-slot date line and the listing line; it has no countdown and no confirm/change control.
    - A completed visit checked out more than 72 h ago is not shown in the section.
  note: no runner on — the profile configures no qa.ui; needs a signed-in agent with a recent completed visit and a browser.
  prototype: docs/prototype/partner-central/v2/index.html

- ac: AC3
  type: covered
  title: The 72 h grace window, statuses and newest-ended ordering are exact
  note: VisitRulesTest, VisitCardsTest and SearchRecentVisitEndpointTest pin the inclusive now−72 h boundary, the max(createdAt+48h, requestedAt) expiry formula, checkedOutAt, excluded statuses/missing check-out and newest-ended-first sorting; deployed configuration changes nothing in the default arithmetic.

- ac: AC4
  type: covered
  title: Existing Visites groups, folds, counts and empty state keep working
  note: HomeTemplateTest pins the group order after visit-more, empty-group omission, the empty state only when every group is empty, and open-only triage counts; HomeControllerTest pins the single bounded HOME read.

- ac: AC5
  type: covered
  title: Failed reads degrade to unavailable and fallbacks as today
  note: HomeControllerTest and HomeTemplateTest pin the unavailable alert, the Client and type · Annonce n° <id> fallbacks and the unverified-agent gate; the deployed template cannot change the rendered behavior.

- ac: AC6
  type: covered
  title: The server visit search selects recently ended visits with ended-from
  note: SearchRecentVisitEndpointTest calls GET /v1/visits against MySQL and pins the inclusive boundary, expiry formula, checkedOutAt, unaffected statuses, unchanged no-parameter behavior, agent refusal and agent/tenant scope; NdVisitClientTest pins the forwarded query parameter.

- ac: AC7
  type: manual
  title: Only the Visites section changes and the cards work without JavaScript
  expect:
    - The visit page, mandate pages, listing pages, co-brokerage block, e-signature portal and public web site behave as before.
    - At 390, 768 and 1440 px with JavaScript disabled, the Expirées and Terminées cards render with one keyboard-reachable customer link, status words, and no horizontal scrolling.
  note: no runner on — the profile configures no qa.ui; needs a browser at the three widths with JavaScript disabled.
  prototype: docs/prototype/partner-central/v2/index.html
```
