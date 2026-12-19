# Dual-role visit search Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A customer that also has an agent record and searches visits from the public portal gets its customer
identity's visits, while the partner portal and the admin console keep the agent side and no search widens.

**Architecture:** `VisitAccessService.restrict` dispatches on the verified token's `application` claim: an admin's
search is returned as is; a `public-portal` caller with a customer record is restricted to that customer; every other
caller keeps today's resolution — its agent first, then its customer. The two scope checks move into private
`restrictAgent` / `restrictCustomer` helpers. No DTO, endpoint, schema or error-code change.

**Tech Stack:** Kotlin, Spring Boot, JUnit + `kotlin.test`, endpoint integration test through `TestRestTemplate`
against MySQL with `@Sql` fixtures, `AuthorizationAwareEndpointIntegrationTest` (`as`, `createAccessToken`).

**Spec:** issue #657, <https://github.com/wutsi/ndopify-mono/issues/657> — its *Problem*, *Expected*, *Acceptance
criteria* 1–4, *Context*, *Risks*, *Assumptions* and *Out of scope*.

## Global Constraints

- Module: `modules/ndopify-server` only. `Shared code: none`: no `ndopify-dto` or `ndopify-web-core` change, no
  migration, no endpoint signature, no new error code.
- API-3 / API-4: the contract does not change. `SearchVisitRequest` keeps its fields, `VISIT_ACCESS_DENIED` keeps its
  identifier and meaning, and the 401 → 403 order stays.
- TRUST-2 / TRUST-4 / TEN-2: the application comes from the verified `JwtPrincipal.getApplication()`, never a request
  parameter; the customer and agent lookups stay tenant-filtered through `CustomerService` / `AgentService` /
  `PartyService`.
- SOC-1 / SOC-2: `restrict` keeps the decision, the id resolution stays in `findCustomerId` / `findAgentId`, and each
  branch's check is one helper. DRY-1: the 403 check and `accessDenied()` stay single-sourced per branch.
- KISS-1 / KISS-5 / YAGNI-1: no flag, configuration key, new service or endpoint parameter; follow the `*AccessService`
  pattern of the other domains.
- TDD-2 / TDD-4: the regression tests assert the response through `GET /v1/visits` (ids, HTTP status, error code), and
  they land first and fail. TDD-3: `kotlin.test` assertions only.
- DOC-2 / DOC-3: `restrict`'s KDoc states the application split in the same task; no agent-instruction file changes.
- SEC-4 / PRIV-2: no new log line and no error message; the response carries visit summaries only, as today.

## Review Focus

- **A public-portal customer naming another customer's id.** Today the agent branch ignores `customer-id`; the fix must
  answer 403 `VISIT_ACCESS_DENIED`, never an empty or another customer's list. Pin: Task 1's
  `a customer that is also an agent asking for another customer's visits from the public portal`.
- **A normal public-portal customer.** The new branch must not touch a party that is only a customer. Pin: Task 1's
  `a pure customer on the public portal sees its own visits`.
- **The partner portal switching to the customer side.** A dual party on `partner-central` must still see its agent's
  visits. Pin: Task 1's `a customer that is also an agent searches that agent's visits from the partner portal`.
- **A public-portal caller without a customer record.** It must keep today's resolution, not become a 403. Pin: Task
  1's `a pure agent on the public portal keeps its own visits`.
- **The agent branch's own 403.** A dual `partner-central` caller naming another agent stays refused. Pin: Task 1's
  `a customer that is also an agent asking for another agent's visits from the partner portal`.
- **Existing scopes.** Tests `an agent sees its own visits only` and `a customer sees the visits of its own mandates
  only` in `SearchVisitEndpointTest` must pass unchanged after the fixture grows.

---

### Task 1: Reproduce the dual-role search (AC 1–4)

**Files:**
- Modify: `modules/ndopify-server/src/test/resources/db/test/visit/SearchVisitEndpoint.sql`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/endpoint/SearchVisitEndpointTest.kt`

**Interfaces:**
- Consumes: nothing from another task.
- Produces: a dual party in the fixture and six endpoint tests the next task must turn green. Fixture ids: party
  `700` / user `18` / membership `18` is customer `13` and agent `40`; visit `6` (customer `13`, agent `30`, listing
  `109`) and visit `7` (customer `11`, agent `40`, listing `101`).

- [ ] **Step 1: Write the fixture.** In `SearchVisitEndpoint.sql`, after the header comment and before the `T_VISIT`
  insert, add the dual party; then add visits `6` and `7` to the `T_VISIT` insert:

```sql
-- 6: customer 13, agent 30   7: customer 11, agent 40
-- 700 / user 18: customer 13's party, which is also agent 40 (a customer that is also an agent)

INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (700, 1, 'dual@gmail.com', 'Dual', 'Role');

INSERT INTO T_USER(id, email, deleted, created_at) VALUES
    (18, 'dual@gmail.com', false, '2024-06-10 00:00:00');

INSERT INTO T_MEMBERSHIP(id, tenant_id, user_id, party_id, deleted) VALUES
    (18, 1, 18, 700, false);

INSERT INTO T_CUSTOMER(id, tenant_id, party_id, whatsapp_number) VALUES
    (13, 1, 700, '+237600000013');

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id, whatsapp_number) VALUES
    (40, 1, 700, 2370201, '+237699000010');
```

```sql
    (6, 1, 6, 4, 109, 30, 13, 'CONFIRMED', 'ON_SITE',
     '2026-10-01 10:00:00', '2026-12-05 10:00:00', '6666', NULL, NULL, NULL, '2026-10-01 10:00:00'),
    (7, 1, 5, 2, 101, 40, 11, 'CONFIRMED', 'ON_SITE',
     '2026-10-01 10:00:00', '2026-12-06 10:00:00', '7777', NULL, NULL, NULL, '2026-10-01 10:00:00'),
```

- [ ] **Step 2: Write the failing tests.** In `SearchVisitEndpointTest`, import
  `com.wutsi.ndopify.refdata.dto.ApplicationCode` and add these six tests after
  `a party that is neither an agent nor a customer`:

```kotlin
@Test
fun `a pure customer on the public portal sees its own visits`() {
    userId = 13L
    val token = createAccessToken(application = ApplicationCode.PUBLIC_PORTAL, roles = emptyArray())

    val visits = `as`(token) { search("/v1/visits") }

    assertEquals(listOf(1L, 2L, 4L, 5L), visits.map { it.id })
}

@Test
fun `a customer that is also an agent searches its own visits from the public portal`() {
    userId = 18L
    val token = createAccessToken(application = ApplicationCode.PUBLIC_PORTAL, roles = emptyArray())

    val visits = `as`(token) { search("/v1/visits") }

    assertEquals(listOf(6L), visits.map { it.id })
}

@Test
fun `a customer that is also an agent searches that agent's visits from the partner portal`() {
    userId = 18L
    val token = createAccessToken(application = ApplicationCode.PARTNER_CENTRAL, roles = emptyArray())

    val visits = `as`(token) { search("/v1/visits") }

    assertEquals(listOf(7L), visits.map { it.id })
}

@Test
fun `a pure agent on the public portal keeps its own visits`() {
    userId = 11L
    val token = createAccessToken(application = ApplicationCode.PUBLIC_PORTAL, roles = emptyArray())

    val visits = `as`(token) { search("/v1/visits") }

    assertEquals(listOf(1L, 2L, 3L, 5L), visits.map { it.id })
}

@Test
fun `a customer that is also an agent asking for another customer's visits from the public portal`() {
    userId = 18L
    val token = createAccessToken(application = ApplicationCode.PUBLIC_PORTAL, roles = emptyArray())

    val response = `as`(token) { rest.getForEntity("/v1/visits?customer-id=11", ErrorResponse::class.java) }

    assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
    assertEquals(ErrorCode.VISIT_ACCESS_DENIED, response.body?.error?.code)
}

@Test
fun `a customer that is also an agent asking for another agent's visits from the partner portal`() {
    userId = 18L
    val token = createAccessToken(application = ApplicationCode.PARTNER_CENTRAL, roles = emptyArray())

    val response = `as`(token) { rest.getForEntity("/v1/visits?agent-id=20", ErrorResponse::class.java) }

    assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
    assertEquals(ErrorCode.VISIT_ACCESS_DENIED, response.body?.error?.code)
}
```

- [ ] **Step 3: Run the test class and confirm two failures.** From `modules/ndopify-server` (MySQL must be running):

  `mvn -Pfast test -Dtest=SearchVisitEndpointTest`

  Expected: `a customer that is also an agent searches its own visits from the public portal` fails with
  `expected:<[6]> but was:<[7]>`, and `a customer that is also an agent asking for another customer's visits from the
  public portal` fails with `expected:<403> but was:<200>`. The other new tests and the eleven existing tests pass.

- [ ] **Step 4: Commit the red tests and fixture.**

```bash
git add modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/endpoint/SearchVisitEndpointTest.kt \
        modules/ndopify-server/src/test/resources/db/test/visit/SearchVisitEndpoint.sql
git commit -m "test(server): reproduce the dual-role public-portal visit search"
```

### Task 2: Dispatch the visit search on the token's application (AC 1–4)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/service/VisitAccessService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/endpoint/SearchVisitEndpointTest.kt`
  (Task 1)

**Interfaces:**
- Consumes: Task 1's fixture and tests.
- Produces: the private helpers
  `restrictAgent(request: SearchVisitRequest, agentId: Long): SearchVisitRequest` and
  `restrictCustomer(request: SearchVisitRequest, customerId: Long): SearchVisitRequest`; no public signature changes.

- [ ] **Step 1: Implement the dispatch.** Import `com.wutsi.ndopify.refdata.dto.ApplicationCode`. Replace `restrict`
  and add the two helpers (keep `findAgentId`, `findCustomerId` and `accessDenied` as they are):

```kotlin
/**
 * The search the caller may run: an admin's as is; a customer's own on the public portal; otherwise an agent's
 * restricted to its own visits, or a customer's to its own mandates. 403 if it asks for another agent's or another
 * customer's.
 *
 * A party may be both a customer and an agent. The public portal is the customer's side, so there a customer that
 * also has an agent record searches its own visits, never that agent's; the partner portal, the admin console and the
 * other applications take the agent side first.
 */
fun restrict(request: SearchVisitRequest): SearchVisitRequest {
    val principal = callerService.getPrincipal()
    if (callerService.isAdmin(principal)) {
        return request
    }

    val customerId = findCustomerId(principal)
    if (customerId != null && principal.getApplication() == ApplicationCode.PUBLIC_PORTAL) {
        return restrictCustomer(request, customerId)
    }

    val agentId = findAgentId(principal)
    if (agentId != null) {
        return restrictAgent(request, agentId)
    }

    return restrictCustomer(request, customerId ?: throw accessDenied())
}

private fun restrictAgent(request: SearchVisitRequest, agentId: Long): SearchVisitRequest {
    if (request.agentIds.any { id -> id != agentId }) {
        throw accessDenied()
    }
    return request.copy(agentIds = listOf(agentId))
}

private fun restrictCustomer(request: SearchVisitRequest, customerId: Long): SearchVisitRequest {
    if (request.customerIds.any { id -> id != customerId }) {
        throw accessDenied()
    }
    return request.copy(customerIds = listOf(customerId))
}
```

- [ ] **Step 2: Run the test class and confirm it passes.** From `modules/ndopify-server`:

  `mvn -Pfast test -Dtest=SearchVisitEndpointTest`

  Expected: all tests pass, including the six new ones and the eleven existing ones.

- [ ] **Step 3: Run the module verification.** From `modules/ndopify-server`:

  `mvn verify`

  Expected: ktlint, the full test suite and the JaCoCo coverage gate pass (MySQL and the local SMTP server as
  documented in the root `CLAUDE.md`).

- [ ] **Step 4: Commit the fix.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/service/VisitAccessService.kt
git commit -m "fix(server): search a public-portal dual role as its customer"
```
