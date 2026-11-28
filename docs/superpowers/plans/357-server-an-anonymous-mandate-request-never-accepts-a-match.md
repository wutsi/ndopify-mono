# An anonymous mandate request never accepts a match — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A `POST /v1/mandates` that does not prove it speaks for the customer whose e-mail it names may no longer turn
the customer's search interest into an `ACCEPTED` match: it records the match `PROPOSED`, the customer answers it, and
it never leaves the listing to be accepted later at the search's approval.

**Architecture:** The trust decision lives in `MandateService.create`, where the customer is resolved: the caller's
party (verified token → user → membership → party, `CallerService`) must be the party that owns the request's e-mail,
or nobody may own it yet (the visitor is the new customer). That decision travels on `ExistingSearchInterestEvent`;
`MatchInterestService` accepts (today's path) or proposes, and `MatchService.proposeInterest` is the proposal
counterpart of `acceptInterest` (same hard rules, same scoring, `PROPOSED` instead of `ACCEPTED`). The customer
answers on the existing match page, so no endpoint, e-mail template, status, DTO field or migration is added.

**Tech Stack:** Kotlin, Spring Boot, Spring Data JPA (MySQL), JUnit 5 / `kotlin.test`, mockito-kotlin, GreenMail
(`smtp`), Flyway SQL fixtures under `db/test/`.

**Spec:** GitHub issue #357 (enriched body: *Original request*, *Classification*, *Decision*, *Context*, *What
changes*, *Acceptance criteria*, *Decisions and assumptions*, *Out of scope*, *Risks*). The story left the choice
between a confirmation e-mail and a `PROPOSED` match to the analyst; the body records the choice and its reasons. This
plan was written against `origin/main` at `ef2c1dc9`.

## Global Constraints

- **Server only.** Files change under `modules/ndopify-server` (main and test) and one paragraph of
  `modules/ndopify-web/CLAUDE.md`. `UI: no` — no Thymeleaf template, no `src/main/html/` prototype, no web-app code
  change. `Shared code: none` — no `ndopify-dto` / `ndopify-web-core` change, no release, no Flyway migration.
- **No new status, error code, endpoint or DTO field.** `POST /v1/mandates` stays on `PublicEndpoints.TENANT`, still
  answers 200 with `CreateMandateResponse`, and the public listing page keeps its single generic confirmation (the
  response must not reveal whether the e-mail belongs to a customer).
- **Trusted** = the e-mail belongs to no party yet (a brand-new customer), or the caller's party is the party that
  owns it. The caller's party is `CallerService`' identity (verified token → `findByIdOrNull` user →
  `MembershipService.findByUserOrNull` → `party.id`), never a request field and never an unverified claim.
- **Untrusted request**: the event carries `accepted = false`; the listing is never stored as a search's
  `originListingId` (neither on an existing search nor on a new one); the match is `PROPOSED` only when the search
  has an agent, the listing is `PUBLISHED` and the Matcher's hard rules pass; the customer is e-mailed the proposal
  (`MatchProposedMailet`), the agent is **not** notified at that point.
- **Trusted request**: today's behaviour exactly (`ACCEPTED`, agent notified, accepted link e-mailed, origin kept and
  accepted at the search's approval).
- **An existing match whose status is not in `MatchService.OPEN_STATUSES`** (`PROPOSED`, `ACCEPTED`, `REJECTED`,
  `DISMISSED`) is left untouched: no save, no e-mail, no reopened answer.
- **Tests:** `kotlin.test` assertions, mockito-kotlin mocks; endpoint tests use `TestRestTemplate` against MySQL with a
  `db/test/` fixture. Run one class with `mvn test -Dtest=<Class>` from `modules/ndopify-server`; the module's
  `mvn verify` (ktlint, tests, JaCoCo) is green before the last commit and needs a local MySQL.
- **Docs ship with the behaviour** (DOC-3): the `MandateService.create`, `MatchService.proposeInterest`,
  `MatchInterestService` and listener KDocs are updated in their own task, the two `CLAUDE.md` in the last one.
- Follow the module layering: the endpoint only maps HTTP; the rules stay in the services; the match domain depends on
  `mandate`, never the reverse.

## Review Focus

1. **A signed-in customer posting the listing form** (its `public-portal` match-link token in the web app's cookie) is
   still `ACCEPTED` with the agent notified — Task 4's token test, and Task 1's `speaksForCustomer` unit test.
2. **A customer whose search has no agent yet**: nothing is stored as the search's origin, so its later approval
   accepts nothing — Task 1's unit tests (`no agent`, `no search`).
3. **A visitor with a brand-new e-mail**: the public funnel is unchanged (origin kept, accepted at approval) — Task 1's
   `a new e-mail keeps today's flow` test and Task 4's PROPOSED test proving `accepted` did not leak to new customers.
4. **A match the customer already rejected or accepted**: a repeat anonymous request does not re-propose nor reopen it,
   and sends no second e-mail — Task 2's `leaves a ... alone` tests and Task 3's `not e-mailed again` test.
5. **The agent's inbox**: no interest e-mail/Telegram on the untrusted path, but the customer's answer reaches it —
   Task 4's two e-mail assertions and its accept test.

---

### Task 1: The trust decision in `MandateService.create`

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/CallerService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/ExistingSearchInterestEvent.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt:67-90, 180-260`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceTest.kt`
- Update the other `ExistingSearchInterestEvent(...)` call sites the compiler reports (tests only; `grep -rn
  ExistingSearchInterestEvent modules/ndopify-server/src`).

**Interfaces:**
- Consumes: `PartyService.findByEmailOrNull(email: String): PartyEntity?` (lowercases the address);
  `CustomerService.findOrCreate(request: CreateCustomerRequest): CustomerEntity`.
- Produces: `CallerService.findPartyIdOrNull(): Long?` — the caller's party in the current tenant, null without a
  token or without a membership/party; `ExistingSearchInterestEvent(mandateId: Long, listingId: Long, tenantId: Long,
  accepted: Boolean)`.

- [ ] **Step 1: Write the failing tests**

In `MandateServiceTest`, turn `partyService` into a field (`private val partyService = mock<PartyService>()`), add
`private val callerService = mock<CallerService>()`, pass them to the `MandateService(...)` constructor (named
arguments, `callerService` after `partyService`), and add:

```kotlin
@Test
fun `an anonymous request on an existing search asks for a proposal, not an acceptance`() {
    givenCustomer()
    doReturn(PartyEntity(id = 301L, email = visitor.email)).whenever(partyService).findByEmailOrNull(visitor.email)
    doReturn(OriginListing(7L, 70L, true, criteria)).whenever(originListingResolver).resolve(7L)
    givenExistingSearch(MandateEntity(id = 42L, customerId = 10L, cityId = 2370201L))

    service.create(visitor)

    verify(eventPublisher).publishEvent(
        ExistingSearchInterestEvent(mandateId = 42L, listingId = 7L, tenantId = 1L, accepted = false),
    )
    // The listing is not remembered as the search's origin: nothing to accept when it is approved later
    verify(dao, never()).save(any())
}

@Test
fun `the customer's own token accepts the interest on its existing search`() {
    givenCustomer()
    doReturn(PartyEntity(id = 301L, email = visitor.email)).whenever(partyService).findByEmailOrNull(visitor.email)
    doReturn(301L).whenever(callerService).findPartyIdOrNull()
    doReturn(OriginListing(7L, 70L, true, criteria)).whenever(originListingResolver).resolve(7L)
    givenExistingSearch(MandateEntity(id = 42L, customerId = 10L, cityId = 2370201L))

    service.create(visitor)

    verify(eventPublisher).publishEvent(
        ExistingSearchInterestEvent(mandateId = 42L, listingId = 7L, tenantId = 1L, accepted = true),
    )
    val saved = argumentCaptor<MandateEntity>()
    verify(dao).save(saved.capture())
    assertEquals(7L, saved.firstValue.originListingId)
}

@Test
fun `an anonymous request for an existing party seeds no origin on the search it creates`() {
    givenCustomer()
    doReturn(PartyEntity(id = 301L, email = visitor.email)).whenever(partyService).findByEmailOrNull(visitor.email)
    doReturn(OriginListing(7L, 70L, true, criteria)).whenever(originListingResolver).resolve(7L)
    givenExistingSearch(null)

    val mandate = service.create(visitor)

    assertNull(mandate.originListingId)
    verify(eventPublisher).publishEvent(MandateCreatedEvent(mandateId = 1L, tenantId = 1L))
}

@Test
fun `a new e-mail keeps today's origin`() {
    givenCustomer()
    doReturn(OriginListing(7L, 70L, true, criteria)).whenever(originListingResolver).resolve(7L)
    givenExistingSearch(null)

    val mandate = service.create(visitor)

    assertEquals(7L, mandate.originListingId)
}
```

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=MandateServiceTest`
Expected: compilation fails on the missing `accepted` argument and on `findPartyIdOrNull()`.

- [ ] **Step 3: Implement**

`CallerService` — add, above the existing `getPrincipalOrNull`-based method (keep that one):

```kotlin
/** The caller's party in the current tenant, or null without a token (an anonymous caller of a public endpoint). */
fun findPartyIdOrNull(): Long? = getPrincipalOrNull()?.let { principal -> findPartyIdOrNull(principal) }
```

`ExistingSearchInterestEvent` — add the field with a KDoc line saying what `false` means: the request did not prove it
speaks for the customer, so the listing is proposed, not accepted, and it is never kept as the search's origin.

`MandateService.create` — inject `callerService: CallerService` (constructor, after `partyService`). Before
`customerService.findOrCreate`:

```kotlin
// A request speaks for the customer when nobody owns its e-mail yet (the visitor is the new customer), or when the
// caller's token is that party's: otherwise a stranger is asking for a listing on someone else's behalf
val owner = partyService.findByEmailOrNull(request.email)
val speaksForCustomer = owner == null || owner.id == callerService.findPartyIdOrNull()
```

In the existing-search branch: attach the origin only when `speaksForCustomer` (`if (speaksForCustomer &&
existing.originListingId == null)`), and publish `ExistingSearchInterestEvent(..., accepted = speaksForCustomer)`. On
the new-search path: `originListingId = origin?.id?.takeIf { origin.published && speaksForCustomer }`. Extend the
method's KDoc (the existing "public page" comment) with the rule: an untrusted request never stores the origin, so
`proposeOrigin` cannot accept it at approval.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=MandateServiceTest`
Expected: PASS, including the three pre-existing attach/create tests (their owner is unknown, so they stay trusted).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/CallerService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/ExistingSearchInterestEvent.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceTest.kt
git commit -m "feat(server): a request proves it speaks for the search's customer before its listing is accepted"
```

---

### Task 2: `MatchService.proposeInterest`

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt` (next to
  `acceptInterest`, ~416-476)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchServiceTest.kt`

**Interfaces:**
- Consumes: the class's existing `mandateDao.findWithNeighborhoodsById`, `listingDao`, `matcher.scoreInterest`,
  `distances`, `today`, `rank`, `dao.findByMandateAndListing`, `Interest(match: MatchEntity, changed: Boolean)` and
  `OPEN_STATUSES`.
- Produces: `MatchService.proposeInterest(mandateId: Long, listingId: Long): Interest?` — null when nothing can be
  proposed (a search without an agent, a listing not `PUBLISHED`, the Matcher ruling the pair out), otherwise the row
  moved to `PROPOSED` (`changed = true`) or the answered/proposed row left as it is (`changed = false`).

- [ ] **Step 1: Write the failing tests**

In `MatchServiceTest`, beside the `acceptInterest` tests, using its `givenInterest(score, match)` helper:

```kotlin
@Test
fun `proposeInterest stores a PROPOSED match under the min score`() {
    givenInterest(score(0.2), null)

    val interest = service.proposeInterest(MANDATE_ID, LISTING_ID)!!

    assertTrue(interest.changed)
    val captor = argumentCaptor<MatchEntity>()
    verify(matchDao).save(captor.capture())
    assertEquals(MatchStatus.PROPOSED, captor.firstValue.status)
    assertEquals(Date(clock.millis()), captor.firstValue.proposedAt)
    assertNull(captor.firstValue.answeredAt)
    assertEquals(listing1.price, captor.firstValue.listingPrice)
    assertEquals(0.2, captor.firstValue.score, 0.000001)
}

@Test
fun `proposeInterest proposes an ACTIVE match`() {
    givenInterest(score(0.9), MatchEntity(id = 9L, mandate = search, listing = listing1, status = MatchStatus.ACTIVE))

    assertTrue(service.proposeInterest(MANDATE_ID, LISTING_ID)!!.changed)
}

@Test
fun `proposeInterest proposes an EXPIRED match`() {
    givenInterest(score(0.9), MatchEntity(id = 9L, mandate = search, listing = listing1, status = MatchStatus.EXPIRED))

    assertTrue(service.proposeInterest(MANDATE_ID, LISTING_ID)!!.changed)
}

@Test
fun `proposeInterest leaves a PROPOSED match alone`() = assertNotProposed(MatchStatus.PROPOSED)

@Test
fun `proposeInterest leaves an ACCEPTED match alone`() = assertNotProposed(MatchStatus.ACCEPTED)

@Test
fun `proposeInterest leaves a REJECTED match and its reason alone`() {
    givenInterest(
        score(0.9),
        MatchEntity(
            id = 9L,
            mandate = search,
            listing = listing1,
            status = MatchStatus.REJECTED,
            rejectionReasonCode = MatchRejectionReason.PRICE,
            rejectionReason = "Trop cher",
        ),
    )

    val interest = service.proposeInterest(MANDATE_ID, LISTING_ID)!!

    assertFalse(interest.changed)
    assertEquals(MatchStatus.REJECTED, interest.match.status)
    assertEquals(MatchRejectionReason.PRICE, interest.match.rejectionReasonCode)
    verify(matchDao, never()).save(any())
}

@Test
fun `proposeInterest leaves a DISMISSED match alone`() = assertNotProposed(MatchStatus.DISMISSED)

@Test
fun `proposeInterest of a search without agent is null`() {
    doReturn(search.copy(agentId = null)).whenever(mandateDao).findWithNeighborhoodsById(MANDATE_ID)

    assertNull(service.proposeInterest(MANDATE_ID, LISTING_ID))
}

@Test
fun `proposeInterest of a listing not published is null`() {
    doReturn(Optional.of(listing1.copy(status = ListingStatus.SOLD))).whenever(listingDao).findById(LISTING_ID)

    assertNull(service.proposeInterest(MANDATE_ID, LISTING_ID))
}
```

with the helper:

```kotlin
private fun assertNotProposed(status: MatchStatus) {
    givenInterest(score(0.9), MatchEntity(id = 9L, mandate = search, listing = listing1, status = status))

    val interest = service.proposeInterest(MANDATE_ID, LISTING_ID)!!

    assertFalse(interest.changed)
    assertEquals(status, interest.match.status)
    verify(matchDao, never()).save(any())
}
```

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=MatchServiceTest`
Expected: compilation fails on `proposeInterest`.

- [ ] **Step 3: Implement `proposeInterest`**

Same guards and score as `acceptInterest` (`mandate.mandateType == SEARCH && mandate.agentId != null`, the listing
`PUBLISHED`, `matcher.scoreInterest(...) ?: return null`). With the existing row:

- status not in `OPEN_STATUSES` → `Interest(existing, changed = false)`, nothing saved;
- otherwise (and for a new row, `status = MatchStatus.PROPOSED`, `createdAt = now`) save its `proposed` copy: the
  `coBrokerage`/score/`listingPrice` fields `accepted` sets, with `status = PROPOSED` and `proposedAt = now`, and
  without touching `answeredAt` nor the rejection fields.
- catch `DataIntegrityViolationException` as `acceptInterest` does: re-read the row; if its status is not in
  `OPEN_STATUSES` return it unchanged, else save it `proposed`.

Update the class KDoc (the "A customer's interest" sentence in `MatchInterestService`'s style is Task 3; here say the
new method's rule in its own KDoc).

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=MatchServiceTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchServiceTest.kt
git commit -m "feat(server): propose a customer's listing interest instead of accepting it"
```

---

### Task 3: `MatchInterestService.proposeInterest` and the listener's dispatch

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchInterestService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/event/MatchInterestEventListener.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchInterestServiceTest.kt`

**Interfaces:**
- Consumes: `MatchService.proposeInterest` (Task 2); `MatchProposedEvent(matchIds: List<Long>, tenantId: Long)`;
  `Interest(match, changed)`.
- Produces: `MatchInterestService.proposeInterest(mandateId: Long, listingId: Long): Long?` — the match id, or null
  when nothing was proposed.

- [ ] **Step 1: Write the failing tests**

In `MatchInterestServiceTest`, add a `status` parameter to its `match()` helper (`status: MatchStatus =
MatchStatus.ACCEPTED`, passed to `MatchEntity(status = ...)`) and:

```kotlin
@Test
fun `a proposed interest e-mails the customer, never the agent`() {
    doReturn(Interest(match(status = MatchStatus.PROPOSED), true)).whenever(matchService).proposeInterest(1L, 2L)

    assertEquals(9L, service.proposeInterest(1L, 2L))

    verify(eventPublisher).publishEvent(MatchProposedEvent(listOf(9L), 1L))
    verify(notifier, never()).send(any(), any(), any(), any())
    verify(eventPublisher, never()).publishEvent(any<MatchInterestAcceptedEvent>())
}

@Test
fun `an already proposed match is not e-mailed again`() {
    doReturn(Interest(match(status = MatchStatus.PROPOSED), false)).whenever(matchService).proposeInterest(1L, 2L)

    assertEquals(9L, service.proposeInterest(1L, 2L))

    verify(eventPublisher, never()).publishEvent(any<MatchProposedEvent>())
}

@Test
fun `nothing is proposed when nothing can be`() {
    doReturn(null as Interest?).whenever(matchService).proposeInterest(1L, 2L)

    assertNull(service.proposeInterest(1L, 2L))

    verify(eventPublisher, never()).publishEvent(any())
    verify(notifier, never()).send(any(), any(), any(), any())
}
```

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=MatchInterestServiceTest`
Expected: compilation fails on `proposeInterest`.

- [ ] **Step 3: Implement**

`MatchInterestService.proposeInterest` mirrors `registerInterest` without the notifier: `matchService.proposeInterest`,
log `match_id`/`match_changed`, and when `interest.changed` publish `MatchProposedEvent(listOf(match.id!!),
match.tenantId!!)`; return `match.id`. Its KDoc: the customer is e-mailed the proposal, the agent learns the answer
(`MatchAnsweredNotifier`), never the interest. Update the class KDoc's first paragraph and `registerInterest`'s KDoc to
distinguish the accepted path from the proposed one.

`MatchInterestEventListener.onExistingSearchInterest`: `val matchId = if (event.accepted)
service.registerInterest(event.mandateId, event.listingId) else service.proposeInterest(event.mandateId,
event.listingId)`, and `logger.add("accepted", event.accepted)`. Update its KDoc.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=MatchInterestServiceTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchInterestService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/event/MatchInterestEventListener.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchInterestServiceTest.kt
git commit -m "feat(server): an unproven interest is proposed to the customer, the agent is not told"
```

---

### Task 4: The endpoint proves it (MySQL + SMTP)

**Files:**
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/AuthorizationAwareEndpointIntegrationTest.kt`
- Modify: `modules/ndopify-server/src/test/resources/db/test/mandate/CreateMandateEndpoint.sql`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/CreateMandateEndpointTest.kt`
  (the test `an existing search of the same city and type gets the listing as a match`, ~333-355)

**Interfaces:**
- Consumes: Task 1-3; the base class's `userId`, `createAccessToken(application, roles)`, `TENANT_ID`.
- Produces: `AuthorizationAwareEndpointIntegrationTest.as(token: String, block: () -> T): T` (protected) — runs the
  block with that access token, restoring the default caller afterwards.

- [ ] **Step 1: Extend the fixture**

In `CreateMandateEndpoint.sql`, after the `T_CUSTOMER (102, 1, 301)` row (the `existing.search@gmail.com` customer):

```sql
-- The customer's user and membership: its public-portal token is the only proof that a request is its own
INSERT INTO T_USER (id, email, deleted, created_at) VALUES
    (12, 'existing.search.user@gmail.com', false, '2026-10-01 10:00:00');

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
    (12, 1, 12, 301, false);
```

User 12, never user 11: the base class's default caller (user 11) must stay a stranger to the tenant so the anonymous
cases are anonymous.

- [ ] **Step 2: Write the failing endpoint tests**

Add `as(...)` to `AuthorizationAwareEndpointIntegrationTest`:

```kotlin
/** Runs [block] with [token] as the request's access token, then restores the test's own caller. */
protected fun <T> as(token: String, block: () -> T): T {
    accessTokenOverride = token
    try {
        return block()
    } finally {
        accessTokenOverride = null
    }
}
```

Replace the existing accepted-match test with, and add:

```kotlin
@Test
fun `an anonymous request proposes the listing on the customer's existing search`() {
    val response = rest.postForEntity(
        "/v1/mandates",
        visitor.copy(email = "existing.search@gmail.com"),
        CreateMandateResponse::class.java,
    )
    awaitAsyncTasks()

    assertEquals(HttpStatus.OK, response.statusCode)
    assertEquals(402L, response.body!!.mandateId)
    assertEquals(1, countSearches("existing.search@gmail.com"))
    assertEquals("PROPOSED", matchStatus(402L, 500L))

    // The customer is e-mailed the proposal, the agent is told nothing yet
    assertTrue(smtp.waitForIncomingEmail(5000, 1), "email not received")
    val recipients = smtp.receivedMessages.map { it.allRecipients.single().toString() }
    assertEquals(1, recipients.size, recipients.toString())
    assertTrue(recipients.single().contains("existing.search@gmail.com"), recipients.toString())
    assertTrue(smtp.receivedMessages.single().content.toString().contains("/match/"))
}

@Test
fun `the customer's own request accepts the listing on its existing search`() {
    userId = 12L
    val token = createAccessToken(application = ApplicationCode.PUBLIC_PORTAL, roles = emptyArray())

    val response = as(token) {
        rest.postForEntity(
            "/v1/mandates",
            visitor.copy(email = "existing.search@gmail.com"),
            CreateMandateResponse::class.java,
        )
    }
    awaitAsyncTasks()

    assertEquals(HttpStatus.OK, response.statusCode)
    assertEquals("ACCEPTED", matchStatus(402L, 500L))
    assertTrue(smtp.waitForIncomingEmail(5000, 2), "emails not received")
    val recipients = smtp.receivedMessages.map { it.allRecipients.single().toString() }
    assertTrue(recipients.any { it.contains("listing.agent@gmail.com") }, recipients.toString())
    assertTrue(recipients.any { it.contains("existing.search@gmail.com") }, recipients.toString())
}

@Test
fun `the customer accepting its proposal tells its agent`() {
    rest.postForEntity(
        "/v1/mandates",
        visitor.copy(email = "existing.search@gmail.com"),
        CreateMandateResponse::class.java,
    )
    awaitAsyncTasks()
    val matchId = rest.getForEntity("/v1/matches?mandate-id=402", SearchMatchResponse::class.java)
        .body!!.matches.single().id

    userId = 12L
    val token = createAccessToken(application = ApplicationCode.PUBLIC_PORTAL, roles = emptyArray())
    val accepted = as(token) { rest.postForEntity("/v1/matches/$matchId/accept", null, Void::class.java) }
    awaitAsyncTasks()

    assertEquals(HttpStatus.OK, accepted.statusCode)
    assertEquals("ACCEPTED", matchStatus(402L, 500L))
    assertTrue(
        smtp.receivedMessages.any { it.allRecipients.single().toString().contains("listing.agent@gmail.com") },
        smtp.receivedMessages.map { it.allRecipients.single().toString() }.toString(),
    )
}
```

(`Match` has an `id`; cast `matches.single()` accordingly, or read the id with a small `T_MATCH` query like
`matchStatus`. Import `ApplicationCode`, `SearchMatchResponse`.)

- [ ] **Step 3: Run them to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=CreateMandateEndpointTest`
Expected: the first test fails (`ACTUAL: null` status — no match stored, or still `ACCEPTED` if Tasks 1-3 are not in),
the token test fails the same way.

- [ ] **Step 4: Run them to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=CreateMandateEndpointTest`
Expected: PASS. Then the module gate:

Run: `cd modules/ndopify-server && mvn verify`
Expected: BUILD SUCCESS (ktlint + the module's tests + JaCoCo).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/AuthorizationAwareEndpointIntegrationTest.kt \
  modules/ndopify-server/src/test/resources/db/test/mandate/CreateMandateEndpoint.sql \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/CreateMandateEndpointTest.kt
git commit -m "test(server): an anonymous listing request proposes, the customer's own accepts"
```

---

### Task 5: The module docs

**Files:**
- Modify: `modules/ndopify-server/CLAUDE.md` (the mandate *create* paragraph, ~206-222; the match **A customer's
  interest** paragraph, ~639-649)
- Modify: `modules/ndopify-web/CLAUDE.md` (~43, the *Contacter l'agent* paragraph)

**Interfaces:** none (documentation only).

- [ ] **Step 1: Rewrite the two server paragraphs**

Mandate: replace "A customer who already has an open SEARCH mandate of the same city and listing type gets no second
one: the listing is kept as its origin (when it had none) and `ExistingSearchInterestEvent` published (see *match*)."
with the trust rule: the same search as today, but the listing is kept as its origin only when the request speaks for
the customer (a brand-new e-mail, or the caller's party is the party that owns it, `CallerService`), and the event
carries that decision — an untrusted request asks for a proposal, never an acceptance.

Match: in *A customer's interest*, say the event's `accepted` flag picks the path: `true` is today's *ACCEPTED* +
agent message + accepted link; `false` records the pair *PROPOSED* (`MatchService.proposeInterest`, the Matcher's hard
rules only), e-mails the customer the proposal (`MatchProposedMailet`) and tells the agent nothing — it hears the
customer's answer (`MatchAnsweredNotifier`). An already proposed/accepted/rejected/dismissed pair is left alone.

- [ ] **Step 2: Rewrite the web paragraph**

`modules/ndopify-web/CLAUDE.md`: "when the visitor's e-mail already has a SEARCH of that city and type,
ndopify-server records the interest as an ACCEPTED match instead (no client change)" becomes: it records the interest
on that search — *ACCEPTED* when the request carries that customer's own `public-portal` token (the web app forwards
the cookie), *PROPOSED* (the customer answers it) otherwise; no client change, the confirmation is the same in every
case.

- [ ] **Step 3: Commit**

```bash
git add modules/ndopify-server/CLAUDE.md modules/ndopify-web/CLAUDE.md
git commit -m "docs(server): an unproven listing interest is proposed, not accepted"
```

---

## Self-review

- **Spec coverage:** *What changes* bullets 1-4 → Tasks 1-3; bullet 5 (answered rows are final) → Task 2;
  acceptance criteria 1-3 → Task 4 (and 1-2 at the unit level); 5-7 → Task 1; 4 → Task 1 (`a new e-mail keeps today's
  origin`); 8 → Tasks 2-3; 9 → nothing changes the response (Task 4 asserts 200 and the same id); 10-11 → Task 4's
  `mvn verify` and Task 5.
- **Type consistency:** `existing`/`owner` naming, `accepted` on the event, `proposeInterest` on both services with
  the same `(Long, Long): Interest?` / `: Long?` shapes, `as(token) { }` in the base test class.
- **Review Focus:** each line names its owning task's test (Tasks 1, 2, 3, 4).
- **Proportion:** five tasks, each a single reviewable deliverable; no file is restructured.
