# Mandate and Listing Stats Downstream Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Move the mandate and listing stats read models and their endpoints into a downstream package, so `mandate` and `listing` no longer depend on `match`, `visit` or `offer`, without changing a URL, a response or an access check.

**Architecture:** A new top-level `com.wutsi.ndopify.stats.server` domain holds the two read models (`service/`) and their two controllers (`endpoint/`). It may depend on every domain; `mandate.server` and `listing.server` only lose their forbidden imports. The DTOs stay in `ndopify-dto`'s `mandate.dto` / `listing.dto`, so nothing crosses a module boundary and Partner Central is untouched.

**Tech Stack:** Kotlin, Spring Boot (Spring MVC, Spring Data JPA, Hibernate multi-tenancy), Maven, `kotlin.test`, `@Sql` fixtures.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/662 — the enriched story body is the design of record.

## Global Constraints

- **SOC-1, SOC-2, SOC-4** — one concern per class; keep the module's `endpoint/` → `service/` layering; the move touches the new package and the two originals only.
- **KISS-1, KISS-5** — no new abstraction, interface or configuration; follow the existing `<Entity>Endpoints` / `*Service` pattern.
- **YAGNI-1, YAGNI-2** — no new DTO, endpoint, field or refactor; delete each file the move leaves behind.
- **TDD-2, TDD-6** — a pure move: the existing endpoint tests must pass before and after, unchanged except for their package; no behavioural test is added or rewritten.
- **DOC-2, DOC-3** — KDoc on the new public controllers; remove the stats clause from the `ListingEndpoints` KDoc in the same change.
- **BIND-1** — the repository has every mechanism this plan uses; invent none.
- **API-2, API-3** — same two URLs, same request and response DTOs, same statuses and error codes; no wire change.
- **AUTH-2, AUTH-3, AUTH-7** — the server-side access checks move with the endpoints; the refusal tests move with them.
- **TEN-1, TEN-2** — the counts keep relying on the repositories' Hibernate tenant filtering; no hand-written tenant predicate.

## Review Focus

- **The listing stats route's 401.** `/v1/listings/*` is in `PublicEndpoints.TENANT`, so the anonymous 401 on `/v1/listings/stats` comes from `ListingAccessService` calling `CallerService.getPrincipal`, not from Spring Security. The moved controller must keep that call first — pinned by `ListingStatsEndpointTest.anonymous`.
- **Error order 400 → 404 → 403.** A missing id is `HTTP_MISSING_PARAMETER`, an unknown or another tenant's id is `*_NOT_FOUND` before any access check, and only then the 403 — pinned by the moved `no … id`, `another tenant's …` and `another agent's …` tests.
- **A stats method left in the original controller.** The same `/stats` mapping in both the old and new class fails the Spring context at startup, so the full server `verify` (which loads many contexts) is the gate, not just the two moved tests.
- **Tenant isolation of the counts.** The repositories filter by `@TenantId`; adding a manual tenant predicate would be a violation and would drift — pinned by `another tenant's offers are not counted` in both moved test classes.
- **An incomplete move.** A service copied instead of moved leaves the forbidden import in `mandate/server` or `listing/server` — pinned by the `grep` step in Task 2.

---

### Task 1: Move the two read models into the downstream domain

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/service/MandateStatsService.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/service/ListingStatsService.kt`
- Delete: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateStatsService.kt`
- Delete: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingStatsService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/endpoint/ListingEndpoints.kt`

**Interfaces:**
- Consumes: `MandateStatsService.search(mandateIds: List<Long>): List<MandateStats>` and `ListingStatsService.search(listingIds: List<Long>): List<ListingStats>` — signatures and bodies unchanged.
- Produces: `com.wutsi.ndopify.stats.server.service.MandateStatsService` and `com.wutsi.ndopify.stats.server.service.ListingStatsService`, same constructors (`MatchRepository`, `VisitRepository`, `OfferRepository`, `VisitPolicyProperties`, `Clock`).

- [ ] **Step 1: Move both service files**

From the repository root:

```bash
mkdir -p modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/service
git mv modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateStatsService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/service/MandateStatsService.kt
git mv modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingStatsService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/service/ListingStatsService.kt
```

- [ ] **Step 2: Change each moved file's package declaration**

In both files, replace the first line:

```kotlin
package com.wutsi.ndopify.stats.server.service
```

Keep the imports, KDoc and body exactly as they were. `MandateStatsService` imports `match.dto`, `match.server.dao`, `offer.server.dao`, `visit.dto`, `visit.server.dao` and `visit.server.service`; that is the point of the downstream package, so leave them.

- [ ] **Step 3: Point the existing endpoints at the new services**

In [`MandateEndpoints.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt), replace the import `com.wutsi.ndopify.mandate.server.service.MandateStatsService` with `com.wutsi.ndopify.stats.server.service.MandateStatsService`. The constructor parameter type does not change.

In [`ListingEndpoints.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/endpoint/ListingEndpoints.kt), replace the import `com.wutsi.ndopify.listing.server.service.ListingStatsService` with `com.wutsi.ndopify.stats.server.service.ListingStatsService`. The constructor parameter type does not change.

- [ ] **Step 4: Compile**

Run:

```bash
mvn -Pfast -pl modules/ndopify-server -am test-compile
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 5: Run the two stats endpoint tests**

The classes still live in their old packages at this point; the URLs they call are the ones that matter. `ndopify-server` endpoint tests need the local MySQL (root, no password) and SMTP on `localhost:1025`.

Run:

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='MandateStatsEndpointTest,ListingStatsEndpointTest' \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD SUCCESS`, no failure in either class. This proves the read models moved with no behavioural change.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server
git commit -m "refactor(server): move the stats read models downstream" -m "Refs #662"
```

---

### Task 2: Move the two endpoints and their tests into the downstream domain

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/endpoint/MandateStatsEndpoints.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/endpoint/ListingStatsEndpoints.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt` (remove the stats method, its constructor parameter and its two stats imports)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/endpoint/ListingEndpoints.kt` (remove the stats method, its constructor parameter and its two stats imports; update the class KDoc)
- Move: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateStatsEndpointTest.kt` → `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/endpoint/MandateStatsEndpointTest.kt`
- Move: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/endpoint/ListingStatsEndpointTest.kt` → `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/endpoint/ListingStatsEndpointTest.kt`

**Interfaces:**
- Consumes: the two services from Task 1; `MandateService.findAllByIds(Collection<Long>)`, `MandateAccessService.ensureCanRead(MandateEntity)`, `ListingService.findAllByIds(Collection<Long>)`, `ListingAccessService.ensureAreAgent(Collection<ListingEntity>)`.
- Produces: `GET /v1/mandates/stats?mandate-id=…` → `SearchMandateStatsResponse` and `GET /v1/listings/stats?listing-id=…` → `SearchListingStatsResponse`, exactly as today.

- [ ] **Step 1: Create `MandateStatsEndpoints.kt`**

File: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/endpoint/MandateStatsEndpoints.kt`.

```kotlin
package com.wutsi.ndopify.stats.server.endpoint

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.mandate.dto.SearchMandateStatsRequest
import com.wutsi.ndopify.mandate.dto.SearchMandateStatsResponse
import com.wutsi.ndopify.mandate.server.service.MandateAccessService
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.stats.server.service.MandateStatsService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The mandate activity read model ([MandateStatsService]), downstream of the mandate domain because it counts
 * matches, visits and offers. Only the mandate's agent or an admin may read it ([MandateAccessService]). Errors, in
 * order: 400 [ErrorCode.HTTP_MISSING_PARAMETER] without an id, 404 [ErrorCode.MANDATE_NOT_FOUND] for an unknown or
 * another tenant's mandate, 403 [ErrorCode.MANDATE_ACCESS_DENIED] otherwise.
 */
@RestController
@RequestMapping("/v1/mandates")
class MandateStatsEndpoints(
    private val service: MandateService,
    private val access: MandateAccessService,
    private val statsService: MandateStatsService,
) {
    // MOVE: the `@GetMapping("/stats") fun stats(...)` body from MandateEndpoints.kt, verbatim.
}
```

Move the body from `MandateEndpoints.kt` lines 68–85 (the `@GetMapping("/stats")` annotation and the `fun stats(@ModelAttribute request: SearchMandateStatsRequest): SearchMandateStatsResponse` function), preserving its checks and return exactly.

- [ ] **Step 2: Create `ListingStatsEndpoints.kt`**

File: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats/server/endpoint/ListingStatsEndpoints.kt`.

```kotlin
package com.wutsi.ndopify.stats.server.endpoint

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.listing.dto.SearchListingStatsRequest
import com.wutsi.ndopify.listing.dto.SearchListingStatsResponse
import com.wutsi.ndopify.listing.server.service.ListingAccessService
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.stats.server.service.ListingStatsService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The listing activity read model ([ListingStatsService]), downstream of the listing domain because it counts
 * matches, visits and received offers. Only the agent of every requested listing may read it
 * ([ListingAccessService.ensureAreAgent]). Errors, in order: 400 [ErrorCode.HTTP_MISSING_PARAMETER] without an id,
 * 404 [ErrorCode.LISTING_NOT_FOUND] for an unknown or another tenant's listing, 403 [ErrorCode.HTTP_ACCESS_DENIED]
 * otherwise.
 */
@RestController
@RequestMapping("/v1/listings")
class ListingStatsEndpoints(
    private val service: ListingService,
    private val accessService: ListingAccessService,
    private val statsService: ListingStatsService,
) {
    // MOVE: the `@GetMapping("/stats") fun stats(...)` body from ListingEndpoints.kt, verbatim.
}
```

Move the body from `ListingEndpoints.kt` lines 61–78, verbatim.

- [ ] **Step 3: Remove the stats code from the original controllers**

In `MandateEndpoints.kt`:
- delete the `@GetMapping("/stats")` / `fun stats(...)` block (current lines 68–85);
- delete the constructor parameter `private val statsService: MandateStatsService,`;
- delete the imports `com.wutsi.ndopify.mandate.dto.SearchMandateStatsRequest`, `com.wutsi.ndopify.mandate.dto.SearchMandateStatsResponse` and `com.wutsi.ndopify.stats.server.service.MandateStatsService`.

In `ListingEndpoints.kt`:
- delete the `@GetMapping("/stats")` / `fun stats(...)` block (current lines 61–78);
- delete the constructor parameter `private val statsService: ListingStatsService,`;
- delete the imports `com.wutsi.ndopify.listing.dto.SearchListingStatsRequest`, `com.wutsi.ndopify.listing.dto.SearchListingStatsResponse` and `com.wutsi.ndopify.stats.server.service.ListingStatsService`;
- update the class KDoc to drop the stats clause, keeping the public-read and write sentences:

```kotlin
/**
 * The reads are public (`PublicEndpoints.TENANT`), of the PUBLISHED listings only without a token
 * ([ListingAccessService]); the writes need a token, any user's: no access check yet. The exact location of a listing
 * is only for an admin or the listing's agent.
 */
```

`BadRequestException`, `Error`, `ErrorCode`, `Parameter`, `ParameterType` and `NotFoundException` stay imported: the remaining methods still use them.

- [ ] **Step 4: Move the two endpoint tests**

```bash
mkdir -p modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/endpoint
git mv modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateStatsEndpointTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/endpoint/MandateStatsEndpointTest.kt
git mv modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/endpoint/ListingStatsEndpointTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats/server/endpoint/ListingStatsEndpointTest.kt
```

In each moved test, replace the `package` declaration with `package com.wutsi.ndopify.stats.server.endpoint`. Change nothing else: the `@Sql` fixture paths, the URLs and the assertions stay exactly as they are.

- [ ] **Step 5: Compile**

```bash
mvn -Pfast -pl modules/ndopify-server -am test-compile
```

Expected: `BUILD SUCCESS`. A leftover `stats` method in either original controller does not fail here; the next step does.

- [ ] **Step 6: Run the two moved endpoint tests**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='MandateStatsEndpointTest,ListingStatsEndpointTest' \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD SUCCESS`, no failure. A duplicate `/stats` mapping or a missing route fails context startup here.

- [ ] **Step 7: Prove the forbidden imports are gone**

```bash
grep -R "com\.wutsi\.ndopify\.\(match\|visit\|offer\)" \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server
```

Expected: no output (exit code 1 from `grep`).

- [ ] **Step 8: Prove the DTOs and the web apps are untouched**

```bash
git status --porcelain
```

Expected: every path shown starts with `modules/ndopify-server/`. No `modules/ndopify-dto/`, `modules/ndopify-partner-central/`, `modules/ndopify-esignature/` or `modules/ndopify-web/` path appears.

- [ ] **Step 9: Run the full server verification**

```bash
mvn -pl modules/ndopify-server -am verify
```

Expected: `BUILD SUCCESS` — ktlint, every server test (including the two moved classes and the remaining `MandateEndpoints` / `ListingEndpoints` suites) and the JaCoCo gate pass.

- [ ] **Step 10: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/stats \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/stats \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server
git commit -m "refactor(server): move the stats endpoints downstream" -m "Refs #662"
```
