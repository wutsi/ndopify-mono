# server: listing verification and publication triggered on request: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#1003](https://github.com/wutsi/ndopify-mono/issues/1003) (`UI: no`, bug)
**Base:** b0b6887fe59a26f37af53ed653d39021b30ab3fc
**Builds on:** none

**Goal:** A Listing sent for verification or publication through its agent's endpoints is processed when the request
is made, instead of waiting for the scheduled Listing jobs. `ListingService.verify(id)` and `ListingService.publish(id)`
publish an in-process event inside their transition transaction; an asynchronous after-commit listener in
`ListingEventListener` runs the existing `ListingVerifierService.verify` or `ListingPublisherService.publish` for that
Listing, with its tenant set; `ListingJobs.verify` / `ListingJobs.publish` stay as the catch-up for a lost event or a
retry. Because the TEST QA set-up no longer depends on the Listing crons, `application-test.yml` stops overriding
`ndopify.listing.verify.cron` and `ndopify.listing.publish.cron` to `* * * * * ?` (every second), inheriting the base
profile's 15-minute schedule — the change #999 made before #1002 reverted it. No new endpoint, admin token, DTO,
migration or page; the QA set-up (`scripts/qa-setup.py`, `scripts/qa-common.py`) is unchanged.

**Architecture:** Within the `listing` domain of `ndopify-server`, the transition services (`ListingService`) gain an
`ApplicationEventPublisher` and publish two new events carrying `listingId` and `tenantId`; `ListingEventListener` —
already the listing's asynchronous AFTER_COMMIT listener — gains two handlers that reload the Listing in its tenant,
check its status is still `UNDER_VERIFICATION` / `PUBLISHING`, and call the existing `ListingVerifierService.verify` /
`ListingPublisherService.publish`. This follows `ARCHITECTURE.md`'s statement that asynchronous work is in-process
events backed up by scheduled jobs, and the existing listener's tenant/KVLogger pattern. No structural change: no
module, dependency or external system is added, and no statement of `ARCHITECTURE.md` becomes wrong. The in-process
event seam (ids + tenant, consumer async, job catch-up) was weighed (DEEP-7) against a synchronous call in the
endpoint (holds the request during model calls — OPS-11) and a new admin/ops force endpoint (duplicates the existing
endpoints and needs an admin token the QA set-up must not have — PRD-010). One `@Version`-ed Save still decides a
concurrent job/listener race, as it does between job instances today.

**Tech Stack:** Kotlin, Spring Boot (transactional events `@TransactionalEventListener`, `@Async`, `ApplicationEventPublisher`),
`kotlin.test`, `mockito-kotlin`, `TestRestTemplate` against MySQL with `@Sql` fixtures, `@MockitoBean`, Maven with
ktlint and JaCoCo, SnakeYAML; YAML profile, Markdown README.

**Spec:** the enriched body of story #1003 (`AC1`–`AC4`, decisions in its `## QA` checklist, dependencies, risks,
assumptions and out of scope) and its investigation record
`.bir/stories/1003/investigation.md`. No prototype: `UI:` is `no`; the story has no PRD (no parent epic).

## File Structure

Paths under `.../` shorten `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/`.

| File | Change |
| --- | --- |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/event/ListingVerificationRequestedEvent.kt` | New event `(listingId: Long, tenantId: Long)` published when a Listing is sent for verification |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/event/ListingPublicationRequestedEvent.kt` | New event `(listingId: Long, tenantId: Long)` published when a Listing is sent for publication |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingService.kt` | Inject `ApplicationEventPublisher`; `verify(id)` publishes `ListingVerificationRequestedEvent`, `publish(id)` publishes `ListingPublicationRequestedEvent` after its save (the entity `publish(listing)` used by the job publishes none); KDoc updated |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/event/ListingEventListener.kt` | Inject `ListingVerifierService` and `ListingPublisherService`; add `@Async @TransactionalEventListener(AFTER_COMMIT)` handlers `onListingVerificationRequested` and `onListingPublicationRequested`, each in the event's tenant with `TenantContext`/`KVLoggerThreadLocal` cleanup, skipping a Listing that moved on and only logging a failure |
| `modules/ndopify-server/src/main/resources/application-test.yml` | Remove the `ndopify.listing.verify` block (`cron: "* * * * * ?"`) and the `ndopify.listing.publish.cron` line; keep `publish.require-owner-verification: false` and `mandate.max-new-searches-per-day: 200` |
| `modules/ndopify-server/README.md` | Targeted edits: listing domain row names the listener next to the jobs; QA data story-936 bullet says the endpoints trigger verification/publication and the crons are inherited every 15 minutes (badges untouched) |
| `.agents/project-profile.yaml` | Comment on `environment.test.before[0]` timeout: the set-up now waits on the verification/publication models, not the crons; timeout stays 1800 |
| `.../listing/server/endpoint/VerifyListingTriggeredEndpointTest.kt` | New: `AC1` — `POST /v1/listings/{id}/verify` verifies without the job (`VERIFIED`, `DRAFT` with error, retry left) |
| `.../listing/server/service/ListingServiceTest.kt` | Add the mocked `ApplicationEventPublisher` to both constructors; event tests for `verify(id)`, `publish(id)`, refusals, and no event from the entity `publish(listing)` |
| `.../listing/server/event/ListingEventListenerTest.kt` | Constructor with verifier/publisher mocks; tests for both handlers: processed in tenant, moved-on skipped, failure only logged |
| `.../listing/server/endpoint/VerifyListingEndpointTest.kt` | Mock `ListingVerifierService`: success test awaits and sees the listener call it; refusals trigger nothing; transition assertions stay `UNDER_VERIFICATION` |
| `.../listing/server/endpoint/PublishListingEndpointTest.kt` | Mock `ListingContentGenerator` with a stubbed content; the success test becomes `AC2`; successful publish assertions expect `PUBLISHED` after `awaitAsyncTasks()` |
| `.../listing/server/endpoint/PublishListingWithoutOwnerVerificationEndpointTest.kt` | Mock `ListingContentGenerator` with a stubbed content; the successful publishes expect `PUBLISHED` after `awaitAsyncTasks()` |
| `.../listing/server/endpoint/OverrideOwnershipPublishEndpointTest.kt` | Mock `ListingContentGenerator` with a stubbed content; the overridden publish expects `PUBLISHED` after `awaitAsyncTasks()` |
| `.../listing/server/job/VerifyListingsJobTest.kt` | Job catch-up test only: extend `BaseEndpointIntegrationTest`, set `UNDER_VERIFICATION` through `jdbc` instead of `POST /verify`, keep the job assertions |
| `.../security/server/endpoint/QaSetUpScriptEndpointTest.kt` | Remove the `ListingJobs` bean, the `driveJobs()` helper and its call in `run()`; the story-936 test is named `AC4` |
| `.../security/server/service/QaTestEnvironmentConfigTest.kt` | Replace `AC8 - only TEST shortens the Listing crons and raises the new-search cap` with `AC3` — TEST overrides neither Listing cron and keeps the raised cap; base, PROD and `qa` unchanged |

No other file changes: `scripts/qa-setup.py`, `scripts/qa_common.py`, `.agents/project-profile.yaml`'s values,
`ListingJobs.kt`, `ListingVerifierService.kt`, `ListingPublisherService.kt`, `ListingEndpoints.kt`, any DTO, any
migration, `AGENTS.md`, `GLOSSARY.md`, `ARCHITECTURE.md` and the web apps stay as they are. No migration:
**Data repair:** none. The bug wrote no row or file; it only left Listings waiting for a cron.

## Global Constraints

- **API-1, API-3, API-4, API-6, API-8.** No route, DTO, error code or status enum changes: `POST /v1/listings/{id}/verify`
  and `/publish` keep their paths, `ListingAccessService.ensureCanUpdate` check, statuses and error codes in the same
  order. Only their documented timing changes — the work now runs on request — and their KDocs and tests say so in the
  same pull request. Events carry ids (`listingId`, `tenantId`), never an entity; a Listing that already moved on is
  skipped, so a redelivered event is harmless.
- **OPS-7, OPS-8, OPS-11, OPS-12, OPS-19, OPS-21.** Long work (vision and text models) stays off the request path: the
  endpoint only commits the transition and publishes the event; the listener does the work. Delivery is at-least-once
  in-process: the listener reloads the current row and guards on its status, and `ListingJobs` remains the documented
  catch-up for a lost event or a retry. No new configuration key and no operational surface; TEST stops overriding the
  crons, inheriting `application.yml`'s `0 */15 * * * ?` (`ndopify.listing.publish.require-owner-verification: false`
  and `mandate.max-new-searches-per-day: 200` stay on TEST).
- **TEN-2, TEN-3.** The listener sets `TenantContext` from the event's `tenantId` before loading the Listing or
  running the verifier/publisher, and removes it (with `KVLoggerThreadLocal`) in `finally`; the `@TenantId` filter
  stays the only isolation mechanism.
- **SEC-4, PRIV-13.** The listener logs the event name, `tenant_id`, `listing_id` and `success` only — the same
  identifiers as the notifications today, never content, a document, an address or a model prompt.
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-8.** The `AC1` and `AC2` tests are written and seen red before the listener
  exists, and the `AC3` config test before the YAML edit; each criterion has a test named after its `AC<n>` —
  `VerifyListingTriggeredEndpointTest` (`AC1`), `PublishListingEndpointTest` (`AC2`), `QaTestEnvironmentConfigTest`
  (`AC3`), `QaSetUpScriptEndpointTest` (`AC4`). Assertions and mocks use `kotlin.test` and `mockito-kotlin`.
- **DRY-1, KISS-1, KISS-5, SOC-1, SOC-2, DOC-2, DOC-3, BIND-1.** The work stays where it already is
  (`ListingVerifierService` / `ListingPublisherService`), the event pattern is the one `ListingEventListener` and the
  other domains already use, the tenant/logger boilerplate is repeated only as the existing handlers do, and the
  README/profile comments follow the behaviour in the same pull request. No new abstraction, flag, job or component;
  the repository already has `ApplicationEventPublisher`, `@TransactionalEventListener(AFTER_COMMIT)`, `@Async` and
  the `AsyncTaskTracker` test wait.
- **Exact fixture names and statuses.** `VerifyListingsJob.sql` (listings 100, 101, 102, `imageExtractor` mocked,
  images VERIFIED or one PENDING at `localhost:1`), `VerifyListingEndpoint.sql`, `PublishListingEndpoint.sql`
  (listing 100 VERIFIED with a valid owner), `PublishListingJob.sql`; statuses `UNDER_VERIFICATION`, `VERIFIED`,
  `DRAFT`, `PUBLISHING`, `PUBLISHED`; error codes `LISTING_NOT_DRAFT`, `LISTING_INCOMPLETE`, `LISTING_NOT_VERIFIED`,
  `LISTING_OWNERSHIP_NOT_VERIFIED`, `LISTING_OUTSIDE_NEIGHBORHOOD`, `INTERNAL_ERROR`.

## Steps

### Step 1: Write the regression tests first and see them red

- **Files:** create `.../listing/server/endpoint/VerifyListingTriggeredEndpointTest.kt`; modify
  `.../listing/server/endpoint/PublishListingEndpointTest.kt` and
  `.../security/server/service/QaTestEnvironmentConfigTest.kt`.
- **`VerifyListingTriggeredEndpointTest`** extends `AuthorizationAwareEndpointIntegrationTest` (`roles` =
  `arrayOf(RoleCode.ADMIN)`, as `VerifyListingsJobTest` does today), `@Sql(value = ["/db/test/clean.sql",
  "/db/test/listing/VerifyListingsJob.sql"])`, `@MockitoBean private lateinit var extractor:
  ListingImageInfoExtractor`, and `@Autowired private lateinit var jdbc: JdbcTemplate`. It posts
  `/v1/listings/$id/verify` through `rest`, calls `awaitAsyncTasks()` (the protected helper of
  `BaseEndpointIntegrationTest`), and reads `SELECT status, error_codes, retries FROM T_LISTING WHERE id=?` through
  `jdbc`. Its three tests:

```kotlin
@Test
fun `AC1 - a listing sent for verification is verified without the job`() {
    send(100L)

    awaitAsyncTasks()

    val listing = listing(100L)
    assertEquals("VERIFIED", listing["status"])
    assertEquals(null, listing["error_codes"])
    assertEquals(0, listing["retries"])
}

@Test
fun `AC1 - a listing a verifier rejects is sent back to draft without the job`() {
    send(101L)

    awaitAsyncTasks()

    val listing = listing(101L)
    assertEquals("DRAFT", listing["status"])
    assertEquals(ErrorCode.LISTING_OUTSIDE_NEIGHBORHOOD, listing["error_codes"])
}

@Test
fun `AC1 - a verifier failure leaves the listing for the job to retry`() {
    send(102L)

    awaitAsyncTasks()

    val listing = listing(102L)
    assertEquals("UNDER_VERIFICATION", listing["status"])
    assertEquals(1, listing["retries"])
    assertEquals(ErrorCode.INTERNAL_ERROR, listing["error_codes"])
}
```

- **`PublishListingEndpointTest`** gains `@MockitoBean private lateinit var generator: ListingContentGenerator` and a
  `@BeforeTest` stubbing `doReturn(ListingContentInfo(title = "Appartement à louer, 3 chambres, Yaoundé (Bastos)"))
  .whenever(generator).generate(any())`. Its `publish` test becomes `AC2 - a listing sent for publication is published
  without the job`: after `publish(100L)` it calls `awaitAsyncTasks()`, then asserts `ListingStatus.PUBLISHED`,
  `retries == 0` and `modifiedAt` after `2026-01-02`; the successful `publish freezes the ownership verification` test
  also awaits and expects `PUBLISHED` with `ownershipVerified == true`.
- **`QaTestEnvironmentConfigTest`**: replace the `AC8` test with `AC3`:

```kotlin
@Test
fun `AC3 - TEST inherits the base Listing crons and raises the new-search cap`() {
    val base = yaml("application.yml")
    val test = yaml("application-test.yml")
    val prod = yaml("application-prod.yml")
    val qa = yaml("application-qa.yml")

    assertEquals("0 */15 * * * ?", value(base, "ndopify", "listing", "verify", "cron"))
    assertEquals("0 */15 * * * ?", value(base, "ndopify", "listing", "publish", "cron"))
    assertEquals(3, value(base, "ndopify", "mandate", "max-new-searches-per-day"))

    assertNull(value(test, "ndopify", "listing", "verify", "cron"), "TEST overrides the verify cron")
    assertNull(value(test, "ndopify", "listing", "publish", "cron"), "TEST overrides the publish cron")
    assertEquals(200, value(test, "ndopify", "mandate", "max-new-searches-per-day"))

    assertEquals("0 15 */1 * * ?", value(prod, "ndopify", "listing", "verify", "cron"))
    assertEquals("0 0 */1 * * ?", value(prod, "ndopify", "listing", "publish", "cron"))
    assertNull(value(prod, "ndopify", "mandate", "max-new-searches-per-day"))

    assertEquals("-", value(qa, "ndopify", "listing", "verify", "cron"))
    assertEquals("-", value(qa, "ndopify", "listing", "publish", "cron"))
    assertNull(value(qa, "ndopify", "mandate", "max-new-searches-per-day"))
}
```

- **Run red (TDD-4):**

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VerifyListingTriggeredEndpointTest,PublishListingEndpointTest,QaTestEnvironmentConfigTest' -Dsurefire.failIfNoSpecifiedTests=false
```

  `VerifyListingTriggeredEndpointTest` fails because the Listing stays `UNDER_VERIFICATION` (no listener); the `AC2`
  test fails with `PUBLISHING` instead of `PUBLISHED`; `AC3` fails on `TEST overrides the verify cron`. Quote those
  failures in the pull request.

### Step 2: Publish the requested events from the transitions

- **Files:** create `.../listing/server/event/ListingVerificationRequestedEvent.kt` and
  `.../listing/server/event/ListingPublicationRequestedEvent.kt`; modify
  `.../listing/server/service/ListingService.kt`.

```kotlin
package com.wutsi.ndopify.listing.server.event

/**
 * Published by `ListingService.verify`, inside its transaction, when a listing is sent for verification
 * (UNDER_VERIFICATION). Carries ids rather than the entity, so listeners reload what they need. [tenantId] is the
 * listing's tenant, since listeners run on a thread that has none.
 */
data class ListingVerificationRequestedEvent(
    val listingId: Long,
    val tenantId: Long,
)
```

```kotlin
package com.wutsi.ndopify.listing.server.event

/**
 * Published by `ListingService.publish`, inside its transaction, when a listing is sent for publication (PUBLISHING).
 * Carries ids rather than the entity, so listeners reload what they need. [tenantId] is the listing's tenant, since
 * listeners run on a thread that has none.
 */
data class ListingPublicationRequestedEvent(
    val listingId: Long,
    val tenantId: Long,
)
```

- **`ListingService`**: add `private val eventPublisher: ApplicationEventPublisher` as the last constructor parameter
  (imports `org.springframework.context.ApplicationEventPublisher` and the two events). In `verify(id)`, after the
  save publish and return it; in `publish(id)`, after `publish(listing)` publish the publication event and return it.
  Do **not** publish from the entity overload `publish(listing)`: `ListingJobs.runVerified` calls it and publishes the
  same Listing in its second pass, so an event there would process it twice. The exact bodies:

```kotlin
        val saved = dao.save(
            listing.copy(
                status = ListingStatus.UNDER_VERIFICATION,
                modifiedAt = Date(clock.millis()),
            )
        )
        eventPublisher.publishEvent(ListingVerificationRequestedEvent(saved.id!!, saved.tenantId!!))
        return saved
```

```kotlin
        val saved = publish(listing)
        eventPublisher.publishEvent(ListingPublicationRequestedEvent(saved.id!!, saved.tenantId!!))
        return saved
```

  Update the two KDocs to say the verification/publication is requested asynchronously by the event handled in
  `ListingEventListener`, with `ListingJobs` catching up a lost event.
- **`ListingServiceTest`**: add `private val eventPublisher = mock<ApplicationEventPublisher>()` and pass it to both
  `ListingService` constructors. Add tests: `verify publishes a verification requested event` (the building fixture
  102 → `ListingVerificationRequestedEvent(102L, 1L)`), `a refused verify publishes no event` (listing 101
  `VERIFIED` → 409 `LISTING_NOT_DRAFT`, `verifyNoInteractions(eventPublisher)`), `publish publishes a publication
  requested event` (`service.publish(101L)` on a VERIFIED listing with a verified owner →
  `ListingPublicationRequestedEvent(101L, 1L)`), `a refused publish publishes no event` (listing 101 `DRAFT` → 409
  `LISTING_NOT_VERIFIED`, no interaction), and keep `a verified listing with a verified owner is sent for publication`
  pinning that the entity `service.publish(listing)` publishes no event (`verifyNoInteractions(eventPublisher)`).
- **Run:** the event tests pass while the Step 1 red tests stay red until Step 3:

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ListingServiceTest' -Dsurefire.failIfNoSpecifiedTests=false
```

### Step 3: Run the requested work in the after-commit listener

- **Files:** modify `.../listing/server/event/ListingEventListener.kt` and
  `.../listing/server/event/ListingEventListenerTest.kt`.
- **`ListingEventListener`**: add `ListingVerifierService` and `ListingPublisherService` constructor parameters
  (imports `ListingStatus` and the two services). Add the two handlers below beside `onListingPublished` and
  `onListingSentBack`, in the same tenant/logger style; each reloads the current row in its tenant, skips a Listing
  that moved on, and only logs a failure — the job retries it:

```kotlin
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onListingVerificationRequested(event: ListingVerificationRequestedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", ListingVerificationRequestedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("listing_id", event.listingId)

            val listing = service.findById(event.listingId)
            if (listing.status == ListingStatus.UNDER_VERIFICATION) {
                verifierService.verify(listing)
            }
            logger.add("success", true)
        } catch (ex: Exception) {
            logger.add("success", false)
            logger.setException(ex)
        } finally {
            logger.log()
            TenantContext.remove()
            KVLoggerThreadLocal.remove()
        }
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onListingPublicationRequested(event: ListingPublicationRequestedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", ListingPublicationRequestedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("listing_id", event.listingId)

            val listing = service.findById(event.listingId)
            if (listing.status == ListingStatus.PUBLISHING) {
                publisherService.publish(listing)
            }
            logger.add("success", true)
        } catch (ex: Exception) {
            logger.add("success", false)
            logger.setException(ex)
        } finally {
            logger.log()
            TenantContext.remove()
            KVLoggerThreadLocal.remove()
        }
    }
```

  Each handler's KDoc says why: the work runs on request instead of waiting for `ListingJobs`, which still retries a
  failure or catches up a lost event; a Listing that moved on is skipped; a failure is only logged.
- **`ListingEventListenerTest`**: pass verifier/publisher mocks to the constructor and add tests for both handlers:
  `verification requested - the listing is verified in its tenant` (a stub `service.findById(10L)` returning an
  `UNDER_VERIFICATION` listing; capture `TenantContext` inside the stubbed `verifierService.verify`; assert it was
  `7L`, both thread-locals are null after), `verification requested - a listing that moved on is not verified`
  (`VERIFIED` listing, `verify(verifierService, never()).verify(any())`), `verification requested - a failure is only
  logged`, and the same three for `onListingPublicationRequested` (`PUBLISHING`, moved on `PUBLISHED`, failure).
- **Run:** Step 1's `AC1` and `AC2` tests turn green:

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VerifyListingTriggeredEndpointTest,PublishListingEndpointTest,ListingEventListenerTest' -Dsurefire.failIfNoSpecifiedTests=false
```

### Step 4: Keep the existing endpoint and job tests aligned with the request path

- **Files:** modify `.../listing/server/endpoint/VerifyListingEndpointTest.kt`,
  `.../listing/server/endpoint/PublishListingEndpointTest.kt`,
  `.../listing/server/endpoint/PublishListingWithoutOwnerVerificationEndpointTest.kt`,
  `.../listing/server/endpoint/OverrideOwnershipPublishEndpointTest.kt`, and
  `.../listing/server/job/VerifyListingsJobTest.kt`.
- **`VerifyListingEndpointTest`**: add `@MockitoBean private lateinit var verifierService: ListingVerifierService` so
  the test never touches the image download of `cdn.example.com`; the `verify` test awaits the async task and asserts
  the transition stays `UNDER_VERIFICATION` plus `verify(verifierService).verify(any())`; the refusal tests still
  assert `UNDER_VERIFICATION`/`DRAFT` unchanged and no call to `verifierService`.
- **`PublishListingWithoutOwnerVerificationEndpointTest`** and **`OverrideOwnershipPublishEndpointTest`**: add
  `@MockitoBean private lateinit var generator: ListingContentGenerator` with the same content stub as
  `PublishListingEndpointTest`, call `awaitAsyncTasks()` before reading the Listing, and assert `PUBLISHED` for the
  successful publishes (`a pending owner is published`, `an in-flight owner is published`, `a verified owner is
  published`, `an override lets the gate publish`); the `ownershipVerified` assertions and every refusal test stay as
  they are.
- **`VerifyListingsJobTest`**: this class tests the job's catch-up only. Extend `BaseEndpointIntegrationTest` instead
  of `AuthorizationAwareEndpointIntegrationTest` (no HTTP call remains) and replace its `send(id)` helper with a
  direct fixture update, so no event is published:

```kotlin
    private fun sendForVerification(id: Long) {
        jdbc.update("UPDATE T_LISTING SET status = 'UNDER_VERIFICATION' WHERE id = ?", id)
    }
```

  Update its callers and KDoc: the job verifies Listings left `UNDER_VERIFICATION`, re-tries a failure, and
  `AC1`/`AC2` are covered by `VerifyListingTriggeredEndpointTest` and `PublishListingEndpointTest`.
- **Run:**

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VerifyListingEndpointTest,PublishListingEndpointTest,PublishListingWithoutOwnerVerificationEndpointTest,OverrideOwnershipPublishEndpointTest,VerifyListingsJobTest' -Dsurefire.failIfNoSpecifiedTests=false
```

### Step 5: The TEST QA set-up no longer drives the Listing jobs

- **Files:** modify `.../security/server/endpoint/QaSetUpScriptEndpointTest.kt`.
- Remove the `@Autowired private lateinit var jobs: ListingJobs` field and its import, the `driveJobs()` helper and
  its call inside the `while (process.isAlive)` loop of `run()`; `run()` keeps its timeout and waits for the script
  only. Rename the story-936 test to `AC4 - story 936 gets two rental Listing mandates Under offer, one awaiting its
  Lease agreement's signatures and one cancelled`; the story-936 `AC9` template test passes through the same path.
- **Run green** (`AC4`; it fails on the pre-fix code by timing out the script at 180 s):

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaSetUpScriptEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false
```

### Step 6: TEST inherits the base Listing cron schedule and the docs follow

- **Files:** modify `modules/ndopify-server/src/main/resources/application-test.yml`,
  `modules/ndopify-server/README.md`, `.agents/project-profile.yaml`.
- **`application-test.yml`**: delete the `ndopify.listing.verify` block (its only key, `cron: "* * * * * ?"`) and the
  `cron` line of `ndopify.listing.publish`. The `listing` section then reads exactly:

```yaml
    listing:
        publish:
            require-owner-verification: false  # Same as PROD: publish a PENDING or unusable verdict, never a contradicted one; the fact is still frozen
```

  Keep `mandate.max-new-searches-per-day: 200` and every other key unchanged.
- **`README.md`** (targeted edits; keep the badges at the head untouched):
  - the listing domain row names `ListingEventListener` and `ListingJobs` (catching up) with `ListingPublisherService`;
  - the story-936 bullet replaces the sentence "`verify` and `publish` while the TEST-only Listing verify and publish
    crons run (`ndopify.listing.verify.cron` and `ndopify.listing.publish.cron` every minute in `application-test.yml`
    only)" with "`verify` and `publish`, which trigger the server's verification and publication asynchronously; the
    Listing verify and publish crons run every 15 minutes, inherited from `application.yml`, catching up a Listing
    left pending".
- **`.agents/project-profile.yaml`**: update only the comment on the `environment.test.before` timeout to say the
  set-up waits on the Listing verification and publication models (`timeout: 1800` and every other value unchanged).
- **Run:**

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaTestEnvironmentConfigTest,QaTestDataInstructionsTest' -Dsurefire.failIfNoSpecifiedTests=false
```

### Step 7: Format, compile and verify

- From the repository root:

```bash
python3 ~/.bir/kit/scripts/verify.py format server
python3 ~/.bir/kit/scripts/verify.py compile server
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VerifyListingTriggeredEndpointTest,ListingServiceTest,ListingEventListenerTest,VerifyListingEndpointTest,PublishListingEndpointTest,PublishListingWithoutOwnerVerificationEndpointTest,OverrideOwnershipPublishEndpointTest,VerifyListingsJobTest,PublishListingsJobTest,QaSetUpScriptEndpointTest,QaTestEnvironmentConfigTest,QaTestDataInstructionsTest' -Dsurefire.failIfNoSpecifiedTests=false
```

- Then `python3 ~/.bir/kit/scripts/verify.py full server` (local MySQL and SMTP as the module `AGENTS.md` says) before
  the push. Every touched class and the full suite must pass, ktlint included.

## Review Focus

- **No new endpoint, admin token, DTO or migration.** `ListingEndpoints` is untouched; the existing routes keep their
  access checks (`ensureCanUpdate`), statuses and error codes; QA keeps acting as its personas through them
  (PRD-010). A `@OpsEndpoint`, a QA admin persona or a `X-QA-Secret` route is a finding.
- **An event only on a committed transition.** `verify(id)` publishes after its save; `publish(id)` publishes after
  `publish(listing)`; every refusal (409/403/404) throws before either and publishes nothing; the entity
  `publish(listing)` used by `ListingJobs.runVerified` publishes nothing (no duplicate work from the job's second pass).
- **The listener's tenant and cleanup.** Both handlers set `TenantContext` from `event.tenantId` before
  `service.findById` and the verifier/publisher, and remove `TenantContext` and `KVLoggerThreadLocal` in `finally`,
  even on failure; no manual tenant predicate is added (TEN-1/TEN-3). Logs carry ids and the event name only.
- **Idempotence and the job race.** Both handlers reload the row and guard on `UNDER_VERIFICATION` / `PUBLISHING`; a
  Listing that moved on is skipped, a failure is logged and left for `ListingJobs`; neither handler throws to the
  request or retries unboundedly. The job's catch-up (`ListingJobs.verify`, `ListingJobs.publish`) is untouched.
- **No model or network call in the test suite.** `VerifyListingEndpointTest`, `PublishListingEndpointTest`,
  `PublishListingWithoutOwnerVerificationEndpointTest`, `OverrideOwnershipPublishEndpointTest` mock
  `ListingVerifierService` or `ListingContentGenerator`; `VerifyListingTriggeredEndpointTest` uses the
  `VerifyListingsJob.sql` fixture whose images are VERIFIED or fail on `localhost:1`; `QaSetUpScriptEndpointTest` keeps
  its existing model, storage and Mailpit doubles. Every async assertion calls `awaitAsyncTasks()` first, so no test
  depends on a sleep. `QaSetUpScriptEndpointTest` drives no `ListingJobs` and turns no cron on.
- **TEST configuration only.** `application-test.yml` overrides neither Listing cron and keeps
  `publish.require-owner-verification: false` and `mandate.max-new-searches-per-day: 200`; base, PROD and `qa` values
  are unchanged (`QaTestEnvironmentConfigTest` pins them). TEST must not run the jobs every second.
- **Docs follow, budgets stay.** README and the profile comment match the behaviour in the same PR; no claim of an
  `application-test.yml` cron override remains; README badges are preserved (targeted edit); `AGENTS.md`,
  `GLOSSARY.md` and `ARCHITECTURE.md` are untouched. The domain language uses Listing, Publication and QA persona, no
  avoided word; existing `verify`/`publish` names in code are kept (no rename this story does not ask for).
- **No data repair.** No migration or repair script: the bug wrote no wrong data.

## QA

```yaml
- ac: AC1
  type: covered
  title: "Sending a Listing for verification triggers its verification without waiting for the Listing verify job"
  note: "VerifyListingTriggeredEndpointTest posts /v1/listings/{id}/verify against real MySQL with the Listing crons off and no job call, and asserts VERIFIED, DRAFT with the verifier's error code, or the retry left for the job; the deployed TEST runs the same code and listener, and its real vision model only decides the verifier's verdict, which the verifier's own tests cover."
- ac: AC2
  type: covered
  title: "Sending a Listing for publication triggers its publication without waiting for the Listing publish job"
  note: "PublishListingEndpointTest posts /v1/listings/{id}/publish against real MySQL with the Listing crons off and no job call, and asserts PUBLISHED with the generated content; the real text model only decides that content, as for the publisher today, and the refusals keep their error codes and save nothing."
- ac: AC3
  type: manual
  title: "TEST fires the Listing verify and publish jobs every 15 minutes at second 0, not every second"
  as: an operator with the Heroku CLI signed in to the ndopify-server-test app
  start: "server: heroku logs --app ndopify-server-test"
  steps:
    - "Once this story's deploy-test run is the current release on ndopify-server-test (heroku releases --app ndopify-server-test), run heroku logs --app ndopify-server-test --num 1500 and read the time stamps of the 'Running ListingJobs.verify()', 'Running ListingJobs.publish()' and 'Running ListingJobs.publishing()' lines."
    - "Watch heroku logs --app ndopify-server-test --tail for fifteen minutes after a fresh verify, publish or publishing line."
  expect:
    - "Every 'Running ListingJobs.verify()', 'Running ListingJobs.publish()' and 'Running ListingJobs.publishing()' line carries a time stamp at second 0 (hh:mm:00)."
    - "No two consecutive lines of the same job are less than 15 minutes apart; none appears at second 1, 2 or 30."
    - "The Listing job lines no longer repeat every second, and the recurring 'Error R14 (Memory quota exceeded)' lines are gone from the same window."
  note: "Reads the TEST app's Heroku logs only; no product account, secret or token is needed or written in a report. If no Listing is pending, the jobs log only their tenant start lines every 15 minutes."
- ac: AC4
  type: covered
  title: "The TEST QA set-up creates story 936's Under-offer states without any Listing job"
  note: "QaSetUpScriptEndpointTest runs scripts/qa-setup.py 936 against the server with the Listing crons off and without calling ListingJobs, and asserts both Listings PUBLISHED and both Under-offer states; the deployed TEST has the same endpoints and only the models differ, already covered by the set-up test."
```
