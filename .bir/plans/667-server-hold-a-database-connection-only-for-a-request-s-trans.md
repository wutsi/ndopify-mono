# Database Connection Per Transaction Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Turn Spring's open-session-in-view off in `ndopify-server` and load every response collection inside its service transaction, so a request holds a pooled connection only while a transaction runs and every endpoint answers exactly as today.

**Architecture:** The base `application.yml` sets `spring.jpa.open-in-view: false`, which removes the request-scoped `EntityManager` and its connection. Each endpoint whose mapper reads a lazy collection gets a dedicated read that loads it inside a transaction — an `@EntityGraph` repository query for the neighborhoods and the refdata roles, an `@EntityGraph` for the user application's roles, and two separate `Hibernate.initialize` calls for the KYC case's two collections. Shared `findById`/`findByPartyId` paths, offers and contracts are untouched.

**Tech Stack:** Kotlin, Spring Boot 4.2 (Spring MVC, Spring Data JPA, Hibernate 7), Maven, `kotlin.test`, `@Sql` fixtures, MySQL and GreenMail for the endpoint tests.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/667 — the enriched story body is the design of record.

## Global Constraints

- **SOC-1, SOC-2, SOC-4** — one concern per unit; keep the module's `endpoint/` → `service/` → `dao/` layering; a response's lazy load is the service's, the mapping stays the endpoint's.
- **KISS-1, KISS-5** — no new abstraction, interface or configuration flag; follow the existing `@EntityGraph` and `Hibernate.initialize` patterns of this module.
- **YAGNI-1, YAGNI-2** — no unrequested refactor: the shared reads, the dispatch, the jobs and the associations' fetch types stay as they are; delete nothing that is used.
- **TDD-1, TDD-2, TDD-4, TDD-6** — each task first runs the failing endpoint test and reports it, then makes it green; tests assert responses, never `Hibernate.isInitialized`; no test is rewritten to accommodate the change.
- **DOC-2, DOC-3** — KDoc on each new public service method says why it loads inside the call; do not edit the module `AGENTS.md` (a feature's behaviour belongs in its KDoc and tests).
- **BIND-1** — the repository has every mechanism this plan uses; invent none.
- **API-1, API-2, API-3** — same URLs, DTOs, statuses, error codes and error order; no entity or proxy escapes a response.
- **AUTH-2, AUTH-5** — the access checks stay where they are; the refresh and API-key-exchange tokens carry the current roles, read on every call.
- **TEN-1, TEN-2, TEN-6** — the reads keep relying on the repositories' Hibernate tenant filtering; no hand-written tenant predicate is added, and another tenant's agent/mandate still answers 404.
- **OPS-19** — the new setting has an explicit value and a documented default in the base configuration; no environment reaches it implicitly.

## Review Focus

- **A lazy collection read on the token paths.** `AuthenticationService.refresh` and `ApiKeyExchangeService.exchange` map `UserApplicationEntity.roles` outside any endpoint the story names; if the audit missed it, `RefreshAuthenticationEndpointTest` and `ExchangeApiKeyEndpointTest` turn red (Task 6).
- **A graph added to a shared load path.** `AgentService.findById`/`findByPartyIdOrNull` and `MandateService.findById` are used by the dispatch, the jobs and every access check; loading neighborhoods there would add a query per row. The plan adds dedicated reads only, and `DispatchMandateEndpointTest` / `MandateJobsTest` stay green (Tasks 2–3).
- **The KYC case's two bags.** `verifications` and `images` are both `@OneToMany` lists; one fetch join would multiply rows or raise `MultipleBagFetchException`. `GetKycCaseEndpointTest.with payment method` pins both collections non-empty after two separate initializations (Task 4).
- **A write that only OSIV flushed.** An endpoint that mutated a loaded entity without a transaction would silently stop persisting; the full endpoint suite's reload assertions are the backstop (Task 7).
- **A response or error order that moved.** Every endpoint test stays unchanged, including the 404s for another tenant's agent and mandate and the role lists of `GET /v1/applications` (Tasks 2–6, Task 7).

---

### Task 1: Disable open-session-in-view and pin the configuration

**Files:**
- Modify: [`modules/ndopify-server/src/main/resources/application.yml`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/resources/application.yml) (the `spring.jpa` block)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/OpenSessionInViewConfigurationTest.kt`

**Interfaces:**
- Consumes: the `qa` profile and the test resources already used by every endpoint test.
- Produces: OSIV off for the whole module; the property the other tasks rely on.

- [ ] **Step 1: Write the failing configuration test**

Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/OpenSessionInViewConfigurationTest.kt`:

```kotlin
package com.wutsi.ndopify.config

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.env.YamlPropertySourceLoader
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationContext
import org.springframework.core.io.ClassPathResource
import org.springframework.orm.jpa.support.OpenEntityManagerInViewInterceptor
import org.springframework.test.context.ActiveProfiles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * The pool is the only cap on concurrent requests: a request must not bind a persistence context (and its pooled
 * connection) outside its transactions. Spring Boot registers this interceptor only when `spring.jpa.open-in-view` is
 * true, so its absence is the setting's observable effect.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("qa")
class OpenSessionInViewConfigurationTest {
    @Autowired
    private lateinit var context: ApplicationContext

    @Test
    fun `no persistence context is bound to the request`() {
        assertTrue(context.getBeanNamesForType(OpenEntityManagerInViewInterceptor::class.java).isEmpty())
    }

    @Test
    fun `the base configuration disables it`() {
        val source = YamlPropertySourceLoader()
            .load("application.yml", ClassPathResource("application.yml"))
            .single()
        assertEquals("false", source.getProperty("spring.jpa.open-in-view")?.toString())
    }

    @Test
    fun `the deployed profiles do not turn it back on`() {
        listOf("application-prod.yml", "application-test.yml").forEach { name ->
            val source = YamlPropertySourceLoader().load(name, ClassPathResource(name)).single()
            assertNotEquals("true", source.getProperty("spring.jpa.open-in-view")?.toString())
        }
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='OpenSessionInViewConfigurationTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: FAIL — the interceptor bean is present and the base property is `null`. This is the red state of the configuration test.

- [ ] **Step 3: Set the property**

In `application.yml`, at the top of the existing `spring.jpa` block, add:

```yaml
    jpa:
        open-in-view: false
        show-sql: false
```

`application-prod.yml` and `application-test.yml` declare their own `spring.jpa` blocks but not this key: YAML merges the base value in, so no other file changes.

- [ ] **Step 4: Run the configuration test again**

Same command. Expected: PASS (3 tests).

- [ ] **Step 5: Record the endpoints this change breaks**

Run every endpoint test whose response maps a lazy collection out of its transaction:

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='GetAgentEndpointTest,GetAgentMeEndpointTest,SearchMandateEndpointTest,GetMandateEndpointTest,GetKycCaseEndpointTest,SearchApplicationEndpointTest,RefreshAuthenticationEndpointTest,ExchangeApiKeyEndpointTest' \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: all eight FAIL with a 500 where the test asserts 200 (`LazyInitializationException`). They are the red state of Tasks 2–6; keep the property `false`, do not revert it.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/resources/application.yml \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/OpenSessionInViewConfigurationTest.kt
git commit -m "perf(server): disable open-session-in-view" -m "Refs #667"
```

---

### Task 2: Load the agent's neighborhoods for its profile

**Files:**
- Modify: [`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/dao/AgentRepository.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/dao/AgentRepository.kt)
- Modify: [`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentService.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentService.kt)
- Modify: [`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/endpoint/AgentEndpoints.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/endpoint/AgentEndpoints.kt)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/endpoint/GetAgentEndpointTest.kt`, `GetAgentMeEndpointTest.kt` (existing)

**Interfaces:**
- Consumes: `AgentEntity.neighborhoodIds`, an `@ElementCollection` the response mapper reads.
- Produces: `AgentService.findWithNeighborhoodsById(id: Long): AgentEntity` and `AgentService.findWithNeighborhoodsByPartyId(partyId: Long): AgentEntity?`.

- [ ] **Step 1: Confirm the red state**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='GetAgentEndpointTest,GetAgentMeEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: FAIL — the profile read returns 500 when it maps `neighborhoodIds`.

- [ ] **Step 2: Add the two graph queries**

In `AgentRepository`, after `findByPartyId`:

```kotlin
// With its neighbourhoods, for a response mapped after the service's transaction has closed
@EntityGraph(attributePaths = ["neighborhoodIds"])
@Query("SELECT a FROM AgentEntity a WHERE a.id = :id")
fun findWithNeighborhoodsById(id: Long): AgentEntity?

@EntityGraph(attributePaths = ["neighborhoodIds"])
@Query("SELECT a FROM AgentEntity a WHERE a.party.id = :partyId")
fun findWithNeighborhoodsByPartyId(partyId: Long): AgentEntity?
```

Add the import `org.springframework.data.jpa.repository.Query` (`EntityGraph` is already imported).

- [ ] **Step 3: Add the two service reads**

In `AgentService`, after `findById`:

```kotlin
/** The agent and its neighbourhoods, loaded in this call: the profile mapper reads them after the service returns. */
fun findWithNeighborhoodsById(id: Long): AgentEntity {
    return dao.findWithNeighborhoodsById(id)
        ?: throw NotFoundException(error = Error(code = ErrorCode.AGENT_NOT_FOUND))
}

/** The caller's agent and its neighbourhoods, for `GET /v1/agents/me`; null when the party is no agent. */
fun findWithNeighborhoodsByPartyId(partyId: Long): AgentEntity? =
    dao.findWithNeighborhoodsByPartyId(partyId)
```

- [ ] **Step 4: Use them in the two profile endpoints**

In `AgentEndpoints.get`, replace `service.findById(id)` with `service.findWithNeighborhoodsById(id)`. In `AgentEndpoints.me`, replace `service.findByPartyIdOrNull(partyId)` with `service.findWithNeighborhoodsByPartyId(partyId)`; keep its `?: throw NotFoundException(... AGENT_NOT_FOUND)`.

`AgentTelegramEndpoints` keeps `findByPartyIdOrNull`: it never maps the neighborhoods.

- [ ] **Step 5: Run the two tests**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='GetAgentEndpointTest,GetAgentMeEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: PASS, including `listOf(111L, 222L)` on both, `telegram connected`, `not an agent`, `caller without party` and `anonymous`.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent
git commit -m "perf(server): load the agent's neighborhoods with its profile" -m "Refs #667"
```

---

### Task 3: Load the mandate's neighborhoods for its reads

**Files:**
- Modify: [`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/MandateRepository.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/MandateRepository.kt)
- Modify: [`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt)
- Modify: [`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/SearchMandateEndpointTest.kt`, `GetMandateEndpointTest.kt` (existing)

**Interfaces:**
- Consumes: `MandateEntity.neighborhoodIds`; the existing `MandateRepository.findWithNeighborhoodsById(id: Long)` graph query.
- Produces: `MandateService.findWithNeighborhoodsById(id: Long): MandateEntity`; `MandateService.search(request)` keeps its signature and returns entities whose neighborhoods are initialized.

- [ ] **Step 1: Confirm the red state**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='SearchMandateEndpointTest,GetMandateEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: FAIL — both mappers read `neighborhoodIds` after the service returns.

- [ ] **Step 2: Add the page query by ids**

In `MandateRepository`, next to `findWithNeighborhoodsById`:

```kotlin
// The page's mandates with their neighbourhoods, in one bounded query: no fetch join over the paginated search
@EntityGraph(attributePaths = ["neighborhoodIds"])
@Query("SELECT m FROM MandateEntity m WHERE m.id IN :ids")
fun findAllWithNeighborhoodsByIds(@Param("ids") ids: Collection<Long>): List<MandateEntity>
```

`EntityGraph`, `Query` and `Param` are already imported there.

- [ ] **Step 3: Load the search page's neighborhoods inside its transaction**

In `MandateService.search`, annotate the method `@Transactional` (the `jakarta.transaction.Transactional` import is already there) and replace its last line:

```kotlin
        val mandates = dao.findAll(spec, OffsetLimitPageRequest(request.offset, request.limit, Sort.by("id"))).content
        val ids = mandates.mapNotNull { it.id }
        if (ids.isEmpty()) {
            return mandates
        }
        // Loads the page's neighbourhoods in this transaction: the summary mapper reads them after it commits.
        val withNeighborhoods = dao.findAllWithNeighborhoodsByIds(ids).associateBy { it.id }
        return ids.map { id -> withNeighborhoods.getValue(id) }
```

- [ ] **Step 4: Add the full mandate's read**

In `MandateService`, after `findById`:

```kotlin
/** The mandate and its neighbourhoods, loaded in this call: `GET /v1/mandates/{id}` maps them after it returns. */
fun findWithNeighborhoodsById(id: Long): MandateEntity {
    return dao.findWithNeighborhoodsById(id)
        ?: throw NotFoundException(error = Error(code = ErrorCode.MANDATE_NOT_FOUND))
}
```

In `MandateEndpoints.get`, replace `service.findById(id)` with `service.findWithNeighborhoodsById(id)`. The other `service.findById(...)` calls stay: the co-brokerage, ownership and document reads do not map neighborhoods.

- [ ] **Step 5: Run the two tests**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='SearchMandateEndpointTest,GetMandateEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: PASS, including `neighborhoodIds = [111, 222]` on the list and the detail, and `by neighborhood ids`.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate
git commit -m "perf(server): load the mandate's neighborhoods with its reads" -m "Refs #667"
```

---

### Task 4: Load the KYC case's verifications and images

**Files:**
- Modify: [`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/KycService.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/KycService.kt)
- Modify: [`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/endpoint/KycEndpoints.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/endpoint/KycEndpoints.kt)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/endpoint/GetKycCaseEndpointTest.kt` (existing)

**Interfaces:**
- Consumes: `KycCaseRepository.findById`; `KycCaseEntity.verifications` and `.images`.
- Produces: `KycService.findWithDetailsById(id: String): KycCaseEntity`.

- [ ] **Step 1: Confirm the red state**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='GetKycCaseEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: FAIL — the two collection mappings run after `findById` returned and the request has no session.

- [ ] **Step 2: Add the case read**

In `KycService`, after `findById`:

```kotlin
/**
 * The case with its verifications and images, loaded inside this transaction: the response mapper reads them after it
 * commits. The two collections are initialized separately, never by one join: two bags would multiply the rows.
 */
@Transactional
fun findWithDetailsById(id: String): KycCaseEntity {
    val case = findById(id)
    Hibernate.initialize(case.verifications)
    Hibernate.initialize(case.images)
    return case
}
```

`Hibernate` and `jakarta.transaction.Transactional` are already imported in this file (the verifier already uses `Hibernate.initialize(claimed.images)`).

- [ ] **Step 3: Use it in the endpoint**

In `KycEndpoints.get`, replace `service.findById(id)` with `service.findWithDetailsById(id)`. The search endpoint keeps `findById`-free summaries, and the image-url path keeps `findImageById`.

- [ ] **Step 4: Run the test**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='GetKycCaseEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: PASS, including `with payment method` (2 verifications, 3 images), `without payment method` (two empty lists), and the 404s.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party
git commit -m "perf(server): load the KYC case's collections inside its read" -m "Refs #667"
```

---

### Task 5: Load the refdata applications' roles

**Files:**
- Modify: [`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/dao/ApplicationRepository.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/dao/ApplicationRepository.kt)
- Modify: [`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/ApplicationService.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/ApplicationService.kt)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/endpoint/SearchApplicationEndpointTest.kt` (existing)

**Interfaces:**
- Consumes: `ApplicationEntity.roles`, a bidirectional-free `@OneToMany`.
- Produces: `ApplicationService.search()` keeps its signature and returns applications whose roles are initialized.

- [ ] **Step 1: Confirm the red state**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='SearchApplicationEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: FAIL — `ApplicationMapper.toApplication` maps `entity.roles` after the repository call returned.

- [ ] **Step 2: Add the graph query**

In `ApplicationRepository`:

```kotlin
@EntityGraph(attributePaths = ["roles"])
@Query("SELECT a FROM ApplicationEntity a")
fun findAllWithRoles(): List<ApplicationEntity>
```

Add the imports `org.springframework.data.jpa.repository.EntityGraph` and `org.springframework.data.jpa.repository.Query`.

- [ ] **Step 3: Use it**

In `ApplicationService`:

```kotlin
fun search(): List<ApplicationEntity> {
    return dao.findAllWithRoles()
}
```

`findByCode`/`findByCodeOrNull` stay unchanged: they are used by authentication, which reads `supportedAuthTypes` (a converted column), never `roles`.

- [ ] **Step 4: Run the test**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='SearchApplicationEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: PASS — four applications, `admin` and `support` on `ADMIN_CONSOLE`, empty role lists on the other three.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata
git commit -m "perf(server): load the application roles with the application read" -m "Refs #667"
```

---

### Task 6: Load the user application's roles for token issuance

**Files:**
- Modify: [`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/dao/UserApplicationRepository.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/dao/UserApplicationRepository.kt)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoints/RefreshAuthenticationEndpointTest.kt` and `.../security/server/endpoint/ExchangeApiKeyEndpointTest.kt` (existing)

**Interfaces:**
- Consumes: `UserApplicationEntity.roles`, the granted roles a token is issued from.
- Produces: `UserApplicationRepository.findByMembershipAndApplication(...)` keeps its signature and returns the user application with its roles initialized.

- [ ] **Step 1: Confirm the red state**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='RefreshAuthenticationEndpointTest,ExchangeApiKeyEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: FAIL — `AuthenticationService.refresh` and `ApiKeyExchangeService.exchange` map `userApplication.roles` outside a transaction (`authenticate` is transactional and stays green).

- [ ] **Step 2: Add the entity graph**

In `UserApplicationRepository`, annotate the existing method:

```kotlin
@EntityGraph(attributePaths = ["roles"])
fun findByMembershipAndApplication(
    membership: MembershipEntity,
    application: ApplicationEntity,
): Optional<UserApplicationEntity>
```

Add the import `org.springframework.data.jpa.repository.EntityGraph`. The graph loads the roles in the same query, so `MembershipService.grantAccess` (which only checks presence) and `MatchLinkTokenService.create` keep working without a new transaction.

- [ ] **Step 3: Run the two tests**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='RefreshAuthenticationEndpointTest,ExchangeApiKeyEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: PASS — the refresh issues its token, and the API-key exchange carries `admin`, `read-only` and `apiKeyId`; every refusal reason is unchanged.

- [ ] **Step 4: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/dao/UserApplicationRepository.kt
git commit -m "perf(server): load the user application's roles with the grant" -m "Refs #667"
```

---

### Task 7: Pin the already-transactional paths and verify the module

**Files:**
- Test only: `GetContractEndpointTest`, `SearchContractEndpointTest`, `GetOfferEndpointTest`, `SearchOfferEndpointTest`, `UpdateOfferEndpointTest` (existing, unchanged)
- Verify: [`modules/ndopify-server`](https://github.com/wutsi/ndopify-mono/tree/main/modules/ndopify-server)

**Interfaces:**
- Consumes: everything from Tasks 1–6.
- Produces: proof that contract parties and offer documents need no change, and a green `verify`.

- [ ] **Step 1: Run the contract and offer reads**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='GetContractEndpointTest,SearchContractEndpointTest,GetOfferEndpointTest,SearchOfferEndpointTest,UpdateOfferEndpointTest' \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: PASS with no production change — `ContractService.findParties` queries the parties explicitly and `OfferService.find`/`update` are `@Transactional`, so `contractParties` and `documentIds` never load lazily outside a transaction.

- [ ] **Step 2: Check the property is the only OSIV setting**

```bash
grep -rn "open-in-view" modules/ndopify-server/src/main/resources
```

Expected: one line, `modules/ndopify-server/src/main/resources/application.yml:  open-in-view: false`.

- [ ] **Step 3: Run the whole module**

```bash
mvn -pl modules/ndopify-server -am verify
```

Expected: `BUILD SUCCESS` — ktlint, every endpoint and unit test, and the JaCoCo coverage gate. No endpoint test was edited in Tasks 1–6; the only new test is the configuration test of Task 1.

- [ ] **Step 4: Commit any ktlint fix only**

If `antrun:run@ktlint-format` changed a touched file, commit that formatter-only change; otherwise skip this step.

```bash
git status --porcelain
git add <the formatted files>
git commit -m "style(server): format the connection-per-transaction change" -m "Refs #667"
```
