# Auto-propose own matches when they are created — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Propose an agent's own matches to the customer as soon as the matching of a mandate approval or a listing
publication has committed them, and keep `MatchJobs.autoPropose` as the safety net.

**Architecture:** `ndopify-server` only, match domain. `MatchRepository.findStalled` gains two optional scope filters
(`mandateId`, `listingId`), so "due for auto-proposal" stays one query. `MatchAutoProposalService` gains
`autoProposeMandate(mandateId)` and `autoProposeListing(listingId)`, which run the job's own selection, ranking,
`MatchProposalService.propose` and `MatchesAutoProposedEvent` path, scoped. `MatchEventListener.onMandateApproved`
(after `proposeOrigin`) and `onListingPublished` (after `matchListing`) call them on their executor thread, tenant set.
No new status, field, DTO, migration, config key, endpoint or web-app change.

**Tech Stack:** Kotlin 2 / Spring Boot, Spring Data JPA (JPQL), Spring events (`@Async`, `@TransactionalEventListener`),
`kotlin.test`, Mockito-Kotlin, GreenMail, MySQL/Flyway. Run everything from `modules/ndopify-server`.

**Spec:** story [#533](https://github.com/wutsi/ndopify-mono/issues/533) — the enriched issue body is the design
document (context, today, acceptance criteria, risks, assumptions, out of scope). `UI: no`, `Shared code: none`.
It builds on #492 (closed), whose plan is `docs/superpowers/plans/492-server-auto-propose-own-matches-keep-co-brokerage-gated.md`.

## Global Constraints

- `modules/ndopify-server` only: no `ndopify-dto`, no `ndopify-web-core`, no web app, no endpoint, no dependency, no
  `pom.xml` change. YAGNI-1.
- No new `MatchStatus`, entity field, DTO field, Flyway migration or config key; `after-hours` (0), `batch-size` (100)
  and both crons stay as they are.
- Not inside the matching: `MatchService.matchMandate` / `matchListing` are unchanged (signatures and return values
  included). The immediate path runs from `MatchEventListener`, after the matching returned, each propose in its own
  transaction (`MatchProposalService.propose`). SOC-1.
- One definition of "due": `findStalled`'s predicates (`status`, `createdAt <= before`, `coBrokerage = FALSE`, mandate
  status, listing status) serve the job and both scoped calls; the scopes are
  `(:mandateId IS NULL OR m.mandate.id = :mandateId)` and `(:listingId IS NULL OR m.listing.id = :listingId)`. No
  second copy of the query, no in-memory filter. DRY-1.
- Same ranking (`rankingScore`, then `score`, then id), same `MAX_PER_PROPOSAL` (20), same `MatchesAutoProposedEvent`
  publish after `propose` returns, same per-mandate failure isolation as `autoProposeDue`. KISS-5.
- `onMandateApproved` order: `matchMandate` → `proposeOrigin` → `autoProposeMandate`. The origin match is accepted,
  never proposed first.
- The listener keeps its shape: `TenantContext` and `KVLoggerThreadLocal` set from the event and removed in `finally`,
  every exception caught and logged, never rethrown; the new KV key is `auto_proposed_count`. TEN-2, OPS-14.
- Logs carry ids and counts only, never a customer, a listing title or an amount (SEC-4, OPS-14).
- `MatchJobs.autoPropose` is unchanged and stays the fallback (failed propose, crash, full executor queue, `rematch`,
  `POST /v1/matches/run`). OPS-7, OPS-10.
- Bounded: each scoped read is one page of `batch-size`; `autoProposeListing` proposes at most one batch per mandate
  found. OPS-9.
- TDD-1, TDD-2, TDD-3 — every test written and seen failing first, `kotlin.test` assertions, Mockito-Kotlin mocks; the
  integration test asserts match statuses and received e-mails, as `AutoProposeMatchesJobTest` does.
- DOC-2, DOC-3 — KDocs of `MatchAutoProposalService`, `MatchEventListener`, `MatchJobs.autoPropose` and `findStalled`,
  the `auto-propose` comments of `application.yml` / `application-prod.yml`, and the *Auto-proposal* paragraph of
  `modules/ndopify-server/CLAUDE.md` state the new behaviour in the same change.
- BIND-1 — no new mechanism: the existing event listener, service and repository are extended.

## Review Focus

- **The job and the listener propose the same rows at once.** `MatchEntity`'s `@Version` must make one `propose` fail
  and roll back, its `MatchProposedEvent` with it, so the customer gets one e-mail. Nothing new to build; Task 1's
  `autoProposeListing - a failing mandate does not stop the others` pins the isolation, Task 2's
  `the next job run proposes nothing again` the no-duplicate.
- **A co-brokerage fallback proposed at approval.** The gate is `coBrokerage = FALSE` in the shared query, not a
  listener check. Task 2's `co-brokerage is never proposed` approves a search whose only matches are another agent's
  listings and expects them `ACTIVE` and no e-mail.
- **The origin listing proposed before it is accepted.** The customer would get a proposal e-mail, then the accepted
  one. Task 2's listener test pins the order with `inOrder`.
- **A scoped call that ignores its scope.** A null-check typo in the JPQL (`IS NOT NULL`, a missing parenthesis around
  the `OR`) would propose every due match of the tenant from one publication. Task 2's
  `publication proposes the listing's own matches at once` seeds an unrelated due match on another mandate and expects
  it left `ACTIVE`.
- **Other integration tests now see proposals.** Any test that approves a SEARCH mandate or publishes a listing with
  matching fixtures now gets the proposal and notification e-mails asynchronously; an exact SMTP count or an `ACTIVE`
  assertion after such a flow can change. Task 2 Step 7 runs the whole module suite; fix only what this behaviour
  explains, and name each such test in the PR.

---

### Task 1: Scoped auto-proposal in `MatchAutoProposalService`

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/dao/MatchRepository.kt` (`findStalled`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchAutoProposalService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchAutoProposalServiceTest.kt`

**Interfaces:**
- Produces:
  - `MatchRepository.findStalled(status: MatchStatus, before: Date, mandateStatus: MandateStatus, listingStatus: ListingStatus, mandateId: Long?, listingId: Long?, page: Pageable): List<MatchEntity>` — `@Param("mandateId")` / `@Param("listingId")`, null meaning no filter; ordering unchanged (`createdAt`, `id`).
  - `MatchAutoProposalService.autoProposeMandate(mandateId: Long): Int` — proposes that mandate's due own matches (at most 20, best-ranked), publishes one `MatchesAutoProposedEvent`; returns the number proposed, 0 when none is due or the propose failed.
  - `MatchAutoProposalService.autoProposeListing(listingId: Long): Int` — for each distinct mandate with a due own match on that listing, `autoProposeMandate(mandateId)`; returns the sum.
  - `autoProposeDue(): Int` unchanged in behaviour, passing `mandateId = null, listingId = null`.

- [ ] **Step 1: Update the existing stubs, then write the failing tests**

In `MatchAutoProposalServiceTest`, every `findStalled(...)` stub gains the two scope arguments: named
`mandateId = null, listingId = null` where the stub is named, `anyOrNull(), anyOrNull()` (before the page matcher)
where it uses `any()`. Then add, with the existing `match(...)` helper and the same fixed clock:

```kotlin
private fun stubDue(matches: List<MatchEntity>, mandateId: Long? = null, listingId: Long? = null) {
    doReturn(matches).whenever(dao).findStalled(
        status = MatchStatus.ACTIVE,
        before = Date.from(Instant.parse("2026-11-14T12:00:00Z")),
        mandateStatus = MandateStatus.APPROVED,
        listingStatus = ListingStatus.PUBLISHED,
        mandateId = mandateId,
        listingId = listingId,
        page = PageRequest.of(0, 100),
    )
}

@Test
fun `autoProposeMandate proposes the mandate's due own matches, best rank first`() {
    stubDue(listOf(match(id = 11, mandateId = 1, score = 0.5), match(id = 10, mandateId = 1, score = 0.9)), mandateId = 1)
    doReturn(emptyList<MatchEntity>()).whenever(proposalService).propose(any())

    assertEquals(2, service.autoProposeMandate(1))

    verify(proposalService).propose(listOf(10L, 11L))
    val event = argumentCaptor<MatchesAutoProposedEvent>()
    verify(eventPublisher).publishEvent(event.capture())
    assertEquals(listOf(10L, 11L), event.firstValue.matchIds)
}

@Test
fun `autoProposeMandate proposes nothing when no match is due`() {
    stubDue(emptyList<MatchEntity>(), mandateId = 1)

    assertEquals(0, service.autoProposeMandate(1))

    verifyNoInteractions(proposalService, eventPublisher)
}

@Test
fun `autoProposeListing proposes each mandate with a due match on the listing`() {
    stubDue(listOf(match(id = 10, mandateId = 1, score = 0.9), match(id = 20, mandateId = 2, score = 0.8)), listingId = 101)
    stubDue(listOf(match(id = 10, mandateId = 1, score = 0.9), match(id = 12, mandateId = 1, score = 0.6)), mandateId = 1)
    stubDue(listOf(match(id = 20, mandateId = 2, score = 0.8)), mandateId = 2)
    doReturn(emptyList<MatchEntity>()).whenever(proposalService).propose(any())

    assertEquals(3, service.autoProposeListing(101))

    verify(proposalService).propose(listOf(10L, 12L)) // the mandate's due matches, not only the listing's
    verify(proposalService).propose(listOf(20L))
}

@Test
fun `autoProposeListing - a failing mandate does not stop the others`() {
    stubDue(listOf(match(id = 10, mandateId = 1, score = 0.9), match(id = 20, mandateId = 2, score = 0.8)), listingId = 101)
    stubDue(listOf(match(id = 10, mandateId = 1, score = 0.9)), mandateId = 1)
    stubDue(listOf(match(id = 20, mandateId = 2, score = 0.8)), mandateId = 2)
    doThrow(ObjectOptimisticLockingFailureException(MatchEntity::class.java, 10L))
        .whenever(proposalService).propose(listOf(10L))
    doReturn(emptyList<MatchEntity>()).whenever(proposalService).propose(listOf(20L))

    assertEquals(1, service.autoProposeListing(101))

    val event = argumentCaptor<MatchesAutoProposedEvent>()
    verify(eventPublisher).publishEvent(event.capture()) // one event: mandate 2's only
    assertEquals(listOf(20L), event.firstValue.matchIds)
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn test -Dtest=MatchAutoProposalServiceTest`
Expected: compilation FAIL (`findStalled` has no `mandateId` / `listingId`, no `autoProposeMandate` / `autoProposeListing`).

- [ ] **Step 3: Scope `findStalled`**

Add the two `@Param`s before `page` and `AND (:mandateId IS NULL OR m.mandate.id = :mandateId) AND (:listingId IS NULL
OR m.listing.id = :listingId)` to the JPQL, keeping every other predicate and the `ORDER BY`. Update the comment above
it: the job's whole batch, or one mandate's / one listing's due matches.

- [ ] **Step 4: Implement `autoProposeMandate` and `autoProposeListing`**

In `MatchAutoProposalService`, extract the read into a private `due(mandateId: Long?, listingId: Long?): List<MatchEntity>`
(same `before`, statuses and `PageRequest.of(0, batchSize)`); `autoProposeDue` = `due(null, null)` grouped by mandate as
today; `autoProposeMandate(id)` = `due(id, null)`, empty → 0, else the existing private `propose(matches)`;
`autoProposeListing(id)` = `due(null, id).map { it.mandate.id!! }.distinct().sumOf { autoProposeMandate(it) }`.
The class KDoc says it is called by `MatchJobs.autoPropose` (the whole batch, the fallback) and by `MatchEventListener`
right after a matching run (scoped).

- [ ] **Step 5: Run the tests to verify they pass**

Run: `mvn test -Dtest=MatchAutoProposalServiceTest+AutoProposeMatchesJobTest`
Expected: PASS (the job's integration test proves the unscoped query still selects what it did).

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/dao/MatchRepository.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchAutoProposalService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchAutoProposalServiceTest.kt
git commit -m "feat(server): auto-propose the due own matches of one mandate or listing" -m "Refs #533"
```

---

### Task 2: Propose at once after the matching, and document it

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/event/MatchEventListener.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/job/MatchJobs.kt` (KDoc of `autoPropose` only)
- Modify: `modules/ndopify-server/src/main/resources/application.yml` (`auto-propose.after-hours` comment), `application-prod.yml` (`auto-propose.cron` comment)
- Modify: `modules/ndopify-server/CLAUDE.md` (*Auto-proposal* paragraph of *match*; the `MatchJobs` line under *Scheduled jobs*)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/event/MatchEventListenerTest.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/event/AutoProposeOnMatchEventTest.kt`
- Create: `modules/ndopify-server/src/test/resources/db/test/match/AutoProposeOnMatchEvent.sql`

**Interfaces:**
- Consumes: `MatchAutoProposalService.autoProposeMandate(mandateId: Long): Int`, `autoProposeListing(listingId: Long): Int` (Task 1).
- Produces: `MatchEventListener(service: MatchService, proposalService: MatchProposalService, interestService: MatchInterestService, autoProposalService: MatchAutoProposalService)`.

- [ ] **Step 1: Write the failing listener unit tests**

In `MatchEventListenerTest`, add `private val autoProposalService = mock<MatchAutoProposalService>()` to the
constructor call, and:

```kotlin
@Test
fun `approved - own matches are auto-proposed after the origin is accepted`() {
    listener.onMandateApproved(MandateApprovedEvent(mandateId = 10L, tenantId = 7L))

    val order = inOrder(service, interestService, autoProposalService)
    order.verify(service).matchMandate(10L)
    order.verify(interestService).proposeOrigin(10L)
    order.verify(autoProposalService).autoProposeMandate(10L)
}

@Test
fun `approved - a matching failure proposes nothing`() {
    doThrow(IllegalStateException("boom")).whenever(service).matchMandate(10L)

    listener.onMandateApproved(MandateApprovedEvent(mandateId = 10L, tenantId = 7L))

    verify(autoProposalService, never()).autoProposeMandate(any())
}

@Test
fun `approved - an auto-proposal failure is only logged`() {
    doThrow(IllegalStateException("boom")).whenever(autoProposalService).autoProposeMandate(10L)

    listener.onMandateApproved(MandateApprovedEvent(mandateId = 10L, tenantId = 7L))

    assertNull(TenantContext.get())
    assertNull(KVLoggerThreadLocal.get())
}

@Test
fun `published - the listing's own matches are auto-proposed, in its tenant`() {
    var tenantId: Long? = null
    doAnswer {
        tenantId = TenantContext.get()
        1
    }.whenever(autoProposalService).autoProposeListing(20L)

    listener.onListingPublished(ListingPublishedEvent(listingId = 20L, tenantId = 7L))

    val order = inOrder(service, autoProposalService)
    order.verify(service).matchListing(20L)
    order.verify(autoProposalService).autoProposeListing(20L)
    assertEquals(7L, tenantId)
}

@Test
fun `published - a matching failure proposes nothing`() {
    doThrow(IllegalStateException("boom")).whenever(service).matchListing(20L)

    listener.onListingPublished(ListingPublishedEvent(listingId = 20L, tenantId = 7L))

    verify(autoProposalService, never()).autoProposeListing(any())
}
```

- [ ] **Step 2: Write the failing integration test and its fixture**

`AutoProposeOnMatchEvent.sql` starts from `db/test/match/RunMatchEndpoint.sql` (search 1 of customer 10 / agent 20,
listings A=101, B=102, C=103 matching it; D, E, 106 and 107 not), with:
- the tenant row of `AutoProposeMatchesJob.sql` (`public_portal_url 'https://www.ndopify.com'`, `currency_code`,
  `monetary_format`, `active = true`);
- the customer's user 13 / membership 13 / `T_USER_APPLICATION` 13 of `AutoProposeMatchesJob.sql`;
- agent 40 (party 400, `agent.forty@gmail.com`, no listing) and search 2 of customer 12 (party 102) with agent 40 and
  search 1's criteria and neighbourhood: its matching falls back to co-brokerage;
- search 3 of customer 10 with agent **30** (not 20: publishing listing 101 re-matches agent 20's searches only),
  `APPROVED`, search 1's criteria, and one `T_MATCH` row 50 (`mandate_id` 3, `listing_id` 106 — agent 30's own,
  `agent_id` 30, `co_brokerage = false`, `ACTIVE`, `created_at` a day ago): a due match outside every scope below.

`AutoProposeOnMatchEventTest : BaseEndpointIntegrationTest()`, `@Sql(["/db/test/clean.sql", "/db/test/match/AutoProposeOnMatchEvent.sql"])`,
`@Autowired listener: MatchEventListener`, `jobs: MatchJobs`, `jdbc: JdbcTemplate`, statuses read with SQL as in
`AutoProposeMatchesJobTest`:

```kotlin
@Test
fun `approval proposes the own matches at once`() {
    listener.onMandateApproved(MandateApprovedEvent(mandateId = 1L, tenantId = 1L))
    awaitAsyncTasks()

    assertEquals(
        mapOf(101L to MatchStatus.PROPOSED, 102L to MatchStatus.PROPOSED, 103L to MatchStatus.PROPOSED),
        statusesByListing(mandateId = 1L),
    )
    assertEquals(MatchStatus.ACTIVE, status(matchId = 50L)) // another mandate: left to the job
    assertTrue(smtp.waitForIncomingEmail(5000, 2), "proposal and notification e-mails not received")
    assertEquals(
        setOf(
            "Votre recherche : appartement à Yaounde · mandat 1",
            "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1",
        ),
        smtp.receivedMessages.map { it.subject }.toSet(),
    )
}

@Test
fun `publication proposes the listing's own matches at once`() {
    listener.onListingPublished(ListingPublishedEvent(listingId = 101L, tenantId = 1L))
    awaitAsyncTasks()

    assertEquals(MatchStatus.PROPOSED, statusesByListing(mandateId = 1L)[101L])
    assertEquals(MatchStatus.ACTIVE, status(matchId = 50L)) // the scope holds: not this listing
    assertTrue(smtp.waitForIncomingEmail(5000, 2))
    assertEquals(2, smtp.receivedMessages.size)
}

@Test
fun `co-brokerage is never proposed`() {
    listener.onMandateApproved(MandateApprovedEvent(mandateId = 2L, tenantId = 1L))
    awaitAsyncTasks()

    val statuses = statusesByListing(mandateId = 2L)
    assertTrue(statuses.isNotEmpty()) // the fallback matched other agents' listings
    assertTrue(statuses.values.all { it == MatchStatus.ACTIVE })
    assertFalse(smtp.waitForIncomingEmail(500, 1), "a co-brokerage match was proposed")
}

@Test
fun `the next job run proposes nothing again`() {
    listener.onMandateApproved(MandateApprovedEvent(mandateId = 1L, tenantId = 1L))
    awaitAsyncTasks()
    val proposedAt = proposedAt(mandateId = 1L)

    jobs.autoPropose()
    awaitAsyncTasks()

    assertEquals(proposedAt, proposedAt(mandateId = 1L))
    // 2 for mandate 1, then the job's 2 for mandate 3's match 50 (customer + agent 30), and no more
    assertTrue(smtp.waitForIncomingEmail(5000, 4))
    assertFalse(smtp.waitForIncomingEmail(500, 5), "mandate 1 was proposed or notified again")
}
```

`statusesByListing(mandateId)` = `SELECT listing_id, status FROM T_MATCH WHERE mandate_id = ?` as a map;
`status(matchId)` and `proposedAt(mandateId)` (`id` → `proposed_at`) likewise.

- [ ] **Step 3: Run the tests to verify they fail**

Run: `mvn test -Dtest=MatchEventListenerTest+AutoProposeOnMatchEventTest`
Expected: compilation FAIL (`MatchEventListener` takes three arguments), then, once compiled, the new tests FAIL with
the matches still `ACTIVE`.

- [ ] **Step 4: Call the scoped auto-proposal from the listener**

Inject `MatchAutoProposalService`. In `onMandateApproved`, after `proposeOrigin`:
`logger.add("auto_proposed_count", autoProposalService.autoProposeMandate(event.mandateId))`; in `onListingPublished`,
after `matchListing`: `logger.add("auto_proposed_count", autoProposalService.autoProposeListing(event.listingId))`;
both inside the existing `try`. The class KDoc adds: once a run committed its matches, the agent's own due matches are
proposed at once, `MatchJobs.autoPropose` catching up on what this misses.

- [ ] **Step 5: Run the tests to verify they pass**

Run: `mvn test -Dtest=MatchEventListenerTest+AutoProposeOnMatchEventTest+AutoProposeMatchesJobTest`
Expected: PASS

- [ ] **Step 6: Document the behaviour**

- `MatchJobs.autoPropose` KDoc: the safety net of the immediate proposal (failed propose, crash, `rematch`, ops run).
- `application.yml` `after-hours` comment: own matches are proposed once the matching committed them, the job proposing
  what that missed at its next run; `application-prod.yml` cron comment: the fallback runs hourly.
- `modules/ndopify-server/CLAUDE.md`, *Auto-proposal*: `MatchEventListener.onMandateApproved` (after `proposeOrigin`)
  and `onListingPublished` propose the agent's own due matches at once through
  `MatchAutoProposalService.autoProposeMandate` / `autoProposeListing` (the job's query, scoped by `findStalled`'s
  `mandateId` / `listingId`), so an own match no longer waits for the run; `MatchJobs.autoPropose` stays the fallback
  for a failed propose, a lost run, `rematch` and `POST /run`. Fix the `MatchJobs` line under *Scheduled jobs* to call
  `autoPropose` the fallback.

- [ ] **Step 7: Run the module's verification**

Run: `mvn verify` (from `modules/ndopify-server`, local MySQL running)
Expected: BUILD SUCCESS. A failing test that approves a SEARCH mandate or publishes a listing and now receives
proposal / notification e-mails, or sees `PROPOSED` instead of `ACTIVE`, is updated to the new behaviour and named in
the PR; any other failure is a bug in this change.

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/event/MatchEventListener.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/job/MatchJobs.kt \
  modules/ndopify-server/src/main/resources/application.yml \
  modules/ndopify-server/src/main/resources/application-prod.yml \
  modules/ndopify-server/CLAUDE.md \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/event/ \
  modules/ndopify-server/src/test/resources/db/test/match/AutoProposeOnMatchEvent.sql
git commit -m "feat(server): auto-propose own matches when they are created" -m "Refs #533"
```

## Acceptance criteria coverage

| AC | Covered by |
| --- | --- |
| 1 Approval proposes at once | Task 2 `approval proposes the own matches at once`; Task 1 `autoProposeMandate …` |
| 2 Publication proposes at once | Task 2 `publication proposes the listing's own matches at once`; Task 1 `autoProposeListing …` |
| 3 Co-brokerage gated | Task 2 `co-brokerage is never proposed` (shared `coBrokerage = FALSE`) |
| 4 Origin untouched | Task 2 `approved - own matches are auto-proposed after the origin is accepted` |
| 5 Same rules as the job | Task 1 (one `findStalled`, one ranking/propose path); `AutoProposeMatchesJobTest` unchanged |
| 6 Job stays the safety net | Task 2 `the next job run proposes nothing again` (match 50 caught up, mandate 1 not twice) |
| 7 Failure isolated | Task 1 `autoProposeListing - a failing mandate does not stop the others`; Task 2 listener failure tests |
| 8 Tenant | Task 2 `published - … in its tenant`; listener `finally` unchanged |
| 9 No new state | Global Constraints; no migration, DTO or config file in any task |
