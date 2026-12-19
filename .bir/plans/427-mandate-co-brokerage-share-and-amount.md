# A Mandate's Co-Brokerage Share and Estimated Amount — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A mandate states the share of its own commission a co-broking agent earns (default 50, 0..50), editable from Partner Central, and shows the estimate that share is worth on the mandate's own figures — on the mandate page, both sides of a co-brokerage match, the read-only listing and the co-brokerage e-mail — never in the customer's contract.

**Architecture:** `ndopify-dto` carries a new agent-only `CoBrokerage(rate, amount, base)` contract, its update request and the listing projection DTOs, released first. `ndopify-server` adds the expand-only `T_MANDATE.co_brokerage_rate INT NOT NULL DEFAULT 50` (default `ndopify.mandate.co-brokerage.rate: 50` on creation), one pure `CoBrokerageEstimates` object (the base and the commission × share maths, in `BigDecimal`, rounded once), `GET|POST /v1/mandates/{id}/co-brokerage` for the mandate's agent, `GET /v1/listings/co-brokerage?listing-id=` for any agent reading another agent's listing, and the e-mail line. The `Mandate`, `Match`, `Listing` and `ListingSummary` DTOs are unchanged: the customer and the anonymous public never receive the rate. `ndopify-partner-central` ports the approved prototype: the *Co-courtage* section and its form page, the highlighted co-brokerage block on both match cards, the read-only listing line.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA + Flyway/MySQL 8, Thymeleaf 3, MJML, JUnit 5 + `kotlin.test`, Mockito-Kotlin, MockMvc + jsoup, the esbuild `partner-central` bundle.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/427 — the enriched story (the design artifact), after #424's merged work.

**Approved prototype (on the default branch with this plan — the baseline to port, not to design again):**

- `modules/ndopify-partner-central/src/main/html/v2/mandate.html` — the *Co-courtage* section after the contact card, the match-card and listing-side proposal-card highlighted co-brokerage blocks (the rate as the leading figure) under the card title.
- `modules/ndopify-partner-central/src/main/html/v2/mandate/co-brokerage.html` — the form page.
- `modules/ndopify-partner-central/src/main/html/v2/listing.html` — the read-only *Bien d'un autre agent* line.
- `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js` — samples, states and the prototype arithmetic.
- `modules/ndopify-partner-central/src/main/html/v2/assets/css/home.css` — `.co-brokerage`, `.co-brokerage-highlight`.
- `modules/ndopify-partner-central/src/main/html/v2/README.md` — the journey, states and critique record.

## Global Constraints

- **Modules:** `modules/ndopify-dto` (released first), `modules/ndopify-server`, `modules/ndopify-partner-central`. `ndopify-web`, `ndopify-esignature` and `ndopify-web-core` are untouched — the rate is agent-facing and never on the public DTOs.
- **API-3:** additive only — new endpoints and new DTO types; `Mandate`, `Match`, `Listing` and `ListingSummary` keep their fields (the customer and the anonymous public read them).
- **API-5:** the DTO change is released and `<ndopify-dto.version>` bumped **before** the server and npc build against it — Task 1 is a gate for Tasks 2–8.
- **DATA-1 / DATA-3:** one new migration, the next free version after #424's `V28_0` (`V29_0` on today's `main`); never edit an existing one. Expand-only: `ADD COLUMN co_brokerage_rate INT NOT NULL DEFAULT 50` — the previous release keeps working, and the column is never dropped or tightened.
- **DATA-6:** no history table, no backfill job beyond the column default, no drop — the current value is the record.
- **TEN-2:** the column lives on the tenant-scoped `T_MANDATE`; every read and write goes through the tenant-filtered repository, never a hand-written tenant predicate.
- **SEC-1:** the share is validated at the boundary — a whole number 0..50 — by the server, and mirrored by the page's rules; an out-of-range value writes nothing.
- **AUTH-2 / AUTH-3:** the share's reads and writes are the mandate's agent or an admin (`MandateAccessService`); the listing projection is any agent of the tenant; the customer and the anonymous public are refused, with their refusal tested.
- **PRIV-2 / PRIV-13:** the rate and its estimate are agent-side data; they never reach a customer DTO, an error message or a log line, and the signed contract is untouched.
- **SOC-1 / SOC-4:** the estimate's formula lives in one object shared by the mandate and listing reads; controllers and endpoints only map and format.
- **DRY-1:** the share's text, the estimate's text and the compact amount live once per module — `CoBrokerageLabels` on the page, `MandateMailLabels.coBrokerage` and the server's `TenantFormatter.compactMoney` in the e-mail.
- **KISS-1 / YAGNI-1:** no configurable bounds, no per-tenant default, no co-brokerage history, no settlement.
- **TDD-2 / DOC-3:** every test asserts observable behaviour through the service, the endpoint or the rendered HTML; both modules' `CLAUDE.md` change in the same PR.
- **WEB-1 / A11Y-4 / A11Y-5 / DS-1 / DS-2 / DS-5:** the section and the form are server-rendered and post without JavaScript; one French error under the field with the answer kept; the tokens and the prototype's look are ported, not redesigned; the match cards' co-brokerage block carries its emphasis in the label, the type size and the weight, never in colour alone; one named variant serves both cards.
- **OPS-19:** `ndopify.mandate.co-brokerage.rate` has a documented default (50) and reads from the environment like the other mandate defaults.

## Review Focus

1. **The estimate's base.** A sale uses its price, the final price once the deal is closed; a rental its rent × its lease term; no amount (never `0`) when a figure is missing. Pinned by Task 3's `CoBrokerageEstimatesTest` and `GetMandateCoBrokerageEndpointTest`, and Task 4's listing estimates.
2. **The share is not a contract term.** Changing it on a PENDING_APPROVAL or APPROVED mandate leaves the contract's status, content and signature request untouched, and does not go through the criteria update that cancels it. Pinned by Task 3's `update - a PENDING_APPROVAL mandate keeps its contract` and Task 6's controller test posting to `/co-brokerage`.
3. **The customer and the anonymous public never see the rate.** `Mandate`, `Match`, `Listing` and `ListingSummary` are unchanged; both new reads are agent-only. Pinned by Task 3's customer/other-agent refusals and Task 4's customer/anonymous refusals.
4. **The default 50 is stored.** A mandate created after the change carries the configured default, and every pre-existing row reads 50. Pinned by Task 2's create test and Task 3's `get - the default rate of a new mandate`.
5. **The highlighted block on both sides, nowhere else, with the rate leading.** A co-brokerage match shows the block on the search card and on the listing-side proposal card, the rate rendered larger and heavier than the card's facts (the approved appearance) with the amount in the same block; an own-inventory match and an own-client proposal show nothing; the read-only listing line stays the quiet note. Pinned by Task 7's view and template tests.
6. **A whole share, a compact amount.** The share reads `50 %` (never `50.0`), every amount goes through the tenant's compact money (`6,25M FCFA`, never `6 250 000 FCFA` or a hard-coded *FCFA*). Pinned by Task 5's formatter test and Task 6's `CoBrokerageLabelsTest`.
7. **The rate's own route.** The share is written only by `POST /v1/mandates/{id}/co-brokerage`; no page posts it to `POST /v1/mandates/{id}`, which would cancel a PENDING_APPROVAL contract. Pinned by Task 3's contract-survival test and Task 6's `a rental's share is sent to the co-brokerage action`.

---

### Task 1: The DTO contract (a release gate for every other task)

**Files:**
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/CoBrokerage.kt`
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/UpdateMandateCoBrokerageRequest.kt`
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/GetMandateCoBrokerageResponse.kt`
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/listing/dto/ListingCoBrokerage.kt`
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/listing/dto/SearchListingCoBrokerageRequest.kt`
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/listing/dto/SearchListingCoBrokerageResponse.kt`
- Modify: `pom.xml:52` (`<ndopify-dto.version>`)

**Interfaces:**
- Produces: `CoBrokerage(rate: Int, amount: Money?, base: Money?)`, `UpdateMandateCoBrokerageRequest(rate: Int, version: Long?)`, `GetMandateCoBrokerageResponse(coBrokerage: CoBrokerage)`, `ListingCoBrokerage(listingId: Long, coBrokerage: CoBrokerage)`, `SearchListingCoBrokerageRequest(listingIds: List<Long>)`, `SearchListingCoBrokerageResponse(offers: List<ListingCoBrokerage>)` — consumed by Tasks 3–8.

- [ ] **Step 1: Write the mandate-side types**

```kotlin
package com.wutsi.ndopify.mandate.dto

import com.wutsi.ndopify.refdata.dto.Money

/**
 * A mandate's co-brokerage offer: the share of the mandate agent's own commission a co-broking agent earns, and the
 * estimate computed on the mandate's figures. [amount] and [base] are null together when a figure is missing (no
 * contract yet, no price, or a rental without a lease term); a computed zero is a [Money] with amount 0.
 */
data class CoBrokerage(
    val rate: Int = 50,
    val amount: Money? = null,
    val base: Money? = null,
)
```

```kotlin
package com.wutsi.ndopify.mandate.dto

/** A mandate's new co-brokerage share, 0..50; [version] is the mandate's, for the optimistic-lock 409. */
data class UpdateMandateCoBrokerageRequest(
    val rate: Int = 50,
    val version: Long? = null,
)
```

```kotlin
package com.wutsi.ndopify.mandate.dto

data class GetMandateCoBrokerageResponse(
    val coBrokerage: CoBrokerage = CoBrokerage(),
)
```

- [ ] **Step 2: Write the listing-side types**

```kotlin
package com.wutsi.ndopify.listing.dto

import com.wutsi.ndopify.mandate.dto.CoBrokerage

/** One listing's mandate co-brokerage offer, as another agent reads it. */
data class ListingCoBrokerage(
    val listingId: Long = -1,
    val coBrokerage: CoBrokerage = CoBrokerage(),
)
```

```kotlin
package com.wutsi.ndopify.listing.dto

import org.springframework.web.bind.annotation.BindParam

data class SearchListingCoBrokerageRequest(
    @param:BindParam("listing-id") val listingIds: List<Long> = emptyList(),
)
```

```kotlin
package com.wutsi.ndopify.listing.dto

data class SearchListingCoBrokerageResponse(
    val offers: List<ListingCoBrokerage> = emptyList(),
)
```

- [ ] **Step 3: Build the DTO alone**

Run: `mvn -q -pl modules/ndopify-dto -am install -DskipTests`
Expected: BUILD SUCCESS.

- [ ] **Step 4: Open, merge and release the DTO change**

Commit `feat(dto): carry a mandate's co-brokerage offer` (`Refs #427`), open its PR and get it merged. Merging to `main` runs
`ndopify-dto-main.yml`, which releases `ndopify-dto-<next>` and tags it.
Expected: the workflow completes, and `git fetch --tags && git tag --list 'ndopify-dto-*'` shows the new tag.

- [ ] **Step 5: Consume the released version**

Rebase the story branch on `main`, set `<ndopify-dto.version>` in `pom.xml` to the released version, and commit
`fix dependencies: ndopify-dto <version>`.

Run: `mvn -q -pl modules/ndopify-server -am -DskipTests compile`
Expected: BUILD SUCCESS — no `-SNAPSHOT` remains in `pom.xml`.

---

### Task 2: The mandate row and its default

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V29_0__mandate-co-brokerage-rate.sql`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/MandateEntity.kt:47`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt:68-91,270-295`
- Modify: `modules/ndopify-server/src/main/resources/application.yml:353-356`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceTest.kt`

**Interfaces:**
- Consumes: the released `ndopify-dto` (Task 1).
- Produces: `MandateEntity.coBrokerageRate: Int = 50`; the creation default from
  `ndopify.mandate.co-brokerage.rate` — consumed by Task 3.

- [ ] **Step 1: Write the migration**

```sql
ALTER TABLE T_MANDATE
    ADD COLUMN co_brokerage_rate INT NOT NULL DEFAULT 50;
```

- [ ] **Step 2: Write the failing create test**

In `MandateServiceTest`, add to the `service()` helper's arguments `coBrokerageRate = 50`, then:

```kotlin
@Test
fun `create - stores the default co-brokerage rate`() {
    service.create(request("test@example.com"))

    val captured = argumentCaptor<MandateEntity>()
    verify(dao).save(captured.capture())
    assertEquals(50, captured.firstValue.coBrokerageRate)
}
```

- [ ] **Step 3: Run the test to verify it fails**

Run: `cd modules/ndopify-server && mvn test -Dtest=MandateServiceTest`
Expected: FAIL to compile — `MandateEntity` has no `coBrokerageRate`, and the service has no such argument.

- [ ] **Step 4: Add the field and the default**

In `MandateEntity`, after `contractId`:

```kotlin
    /** The share of this mandate's own commission a co-broking agent earns, in % (0..50); a mandate condition, not a contract term. */
    val coBrokerageRate: Int = 50,
```

In `MandateService`'s constructor, next to `saleCommissionRate`:

```kotlin
    @param:Value("\${ndopify.mandate.co-brokerage.rate}") private val coBrokerageRate: Int,
```

In `create`'s `MandateEntity(...)`, after `contractId`-adjacent fields (beside `customerId`):

```kotlin
                coBrokerageRate = coBrokerageRate,
```

In `application.yml`, under `ndopify.mandate` after `contract:`:

```yaml
        co-brokerage:
            rate: 50                       # A new mandate's share of its own commission a co-broking agent earns, in %
```

- [ ] **Step 5: Run the test to verify it passes**

Run: `cd modules/ndopify-server && mvn test -Dtest=MandateServiceTest`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/resources/db/migration/common/V29_0__mandate-co-brokerage-rate.sql \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/MandateEntity.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt \
  modules/ndopify-server/src/main/resources/application.yml \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceTest.kt
git commit -m "feat(server): store a mandate's co-brokerage share" -m "Refs #427"
```

---

### Task 3: The estimate and the mandate's co-brokerage route

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/CoBrokerageEstimates.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt:82-119`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/CoBrokerageEstimatesTest.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateCoBrokerageEndpointTest.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/UpdateMandateCoBrokerageEndpointTest.kt`
- Create: `modules/ndopify-server/src/test/resources/db/test/mandate/GetMandateCoBrokerageEndpoint.sql`
- Create: `modules/ndopify-server/src/test/resources/db/test/mandate/UpdateMandateCoBrokerageEndpoint.sql`

**Interfaces:**
- Consumes: `MandateEntity.coBrokerageRate` (Task 2); `ContractEntity.successCommissionRate: BigDecimal?` and `Contract.commissionRate: Double?` as #424's merged plan defines them.
- Produces: `CoBrokerageEstimates.base(listingType, price, leaseTerm, finalPrice): Long?`,
  `CoBrokerageEstimates.of(rate, commissionRate, base, currency): CoBrokerage`,
  `MandateService.coBrokerage(mandate): CoBrokerage`, `MandateService.updateCoBrokerage(id, request): MandateEntity`
  — consumed by Task 4 (the same object) and Task 6 (the endpoint).

- [ ] **Step 1: Write the failing estimate test**

```kotlin
class CoBrokerageEstimatesTest {
    @Test
    fun `the amount is the commission rate on the base times the share`() {
        assertEquals(CoBrokerage(50, Money(625_000, "XAF"), Money(25_000_000, "XAF")),
            CoBrokerageEstimates.of(50, 5.0, 25_000_000, "XAF"))
        assertEquals(CoBrokerage(50, Money(49_980, "XAF"), Money(1_200_000, "XAF")),
            CoBrokerageEstimates.of(50, 8.33, 1_200_000, "XAF"))
    }

    @Test
    fun `a zero share computes a zero amount`() {
        assertEquals(CoBrokerage(0, Money(0, "XAF"), Money(25_000_000, "XAF")),
            CoBrokerageEstimates.of(0, 5.0, 25_000_000, "XAF"))
    }

    @Test
    fun `no rate, no base nor a currency is the share alone`() {
        for (offer in listOf(
            CoBrokerageEstimates.of(50, null, 25_000_000, "XAF"),
            CoBrokerageEstimates.of(50, 5.0, null, "XAF"),
            CoBrokerageEstimates.of(50, 5.0, 25_000_000, ""),
        )) {
            assertEquals(50, offer.rate)
            assertNull(offer.amount)
            assertNull(offer.base)
        }
    }

    @Test
    fun `a sale's base is its price, the final price once closed`() {
        assertEquals(25_000_000, CoBrokerageEstimates.base(ListingType.SALE, 25_000_000, null, null))
        assertEquals(30_000_000, CoBrokerageEstimates.base(ListingType.SALE, 25_000_000, null, 30_000_000))
        assertNull(CoBrokerageEstimates.base(ListingType.SALE, 0, null, null))
    }

    @Test
    fun `a rental's base is its rent times its lease term`() {
        assertEquals(1_200_000, CoBrokerageEstimates.base(ListingType.RENTAL, 100_000, 12, null))
        assertEquals(1_440_000, CoBrokerageEstimates.base(ListingType.RENTAL, 120_000, 12, 120_000))
        assertNull(CoBrokerageEstimates.base(ListingType.RENTAL, 100_000, null, null))
        assertNull(CoBrokerageEstimates.base(ListingType.RENTAL, 0, 12, null))
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `cd modules/ndopify-server && mvn test -Dtest=CoBrokerageEstimatesTest`
Expected: FAIL to compile — `CoBrokerageEstimates` does not exist.

- [ ] **Step 3: Write `CoBrokerageEstimates`**

```kotlin
package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.refdata.dto.Money
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * The co-brokerage estimate: the mandate's own success commission (its contract's rate on its base) times the share a
 * co-broking agent earns. The platform collects nothing; the agents settle offline. A share of 0 computes 0.
 */
object CoBrokerageEstimates {
    const val MIN_RATE = 0
    const val MAX_RATE = 50

    /**
     * The commission's base: a sale's final price once the deal is closed, else its price; a rental's total rent over
     * its lease term. Null when the price is unknown, or a rental has no lease term.
     */
    fun base(listingType: ListingType, price: Long, leaseTerm: Int?, finalPrice: Long?): Long? =
        if (listingType == ListingType.SALE) {
            (finalPrice ?: price).takeIf { it > 0 }
        } else {
            val rent = (finalPrice ?: price).takeIf { it > 0 }
            val months = leaseTerm?.takeIf { it > 0 }
            if (rent == null || months == null) null else rent * months
        }

    /** The offer, with the amount on [base] and that base; the share alone without a rate, a base or a currency. */
    fun of(rate: Int, commissionRate: Double?, base: Long?, currency: String): CoBrokerage {
        if (commissionRate == null || base == null || currency.isBlank()) {
            return CoBrokerage(rate)
        }
        val amount = BigDecimal.valueOf(commissionRate)
            .multiply(BigDecimal.valueOf(rate.toLong()))
            .multiply(BigDecimal.valueOf(base))
            .divide(BigDecimal.valueOf(10_000), 0, RoundingMode.HALF_UP)
            .toLong()
        return CoBrokerage(rate, Money(amount, currency), Money(base, currency))
    }
}
```

- [ ] **Step 4: Run it to verify it passes**

Run: `cd modules/ndopify-server && mvn test -Dtest=CoBrokerageEstimatesTest`
Expected: PASS.

- [ ] **Step 5: Write the failing endpoint tests**

`GetMandateCoBrokerageEndpointTest.kt`, with `@Sql(value = ["/db/test/clean.sql", "/db/test/mandate/GetMandateCoBrokerageEndpoint.sql"])`,
`roles = arrayOf(RoleCode.ADMIN)` (the admin cases) and the `as(token)` / `anonymousUser` helpers for the refusals:

```kotlin
@Test
fun `get - a sale mandate's estimate`() {
    val response = rest.getForEntity("/v1/mandates/1/co-brokerage", GetMandateCoBrokerageResponse::class.java)

    assertEquals(HttpStatus.OK, response.statusCode)
    val offer = response.body!!.coBrokerage
    assertEquals(50, offer.rate)
    assertEquals(625_000, offer.amount!!.amount)
    assertEquals("XAF", offer.amount!!.currency)
    assertEquals(25_000_000, offer.base!!.amount)
}

@Test
fun `get - a rental's estimate on its rent times its lease term`() {
    val offer = rest.getForEntity("/v1/mandates/2/co-brokerage", GetMandateCoBrokerageResponse::class.java).body!!.coBrokerage

    assertEquals(50, offer.rate)
    assertEquals(49_980, offer.amount!!.amount)
    assertEquals(1_200_000, offer.base!!.amount)
}

@Test
fun `get - a closed sale uses the final price`() {
    val offer = rest.getForEntity("/v1/mandates/3/co-brokerage", GetMandateCoBrokerageResponse::class.java).body!!.coBrokerage

    assertEquals(750_000, offer.amount!!.amount)
    assertEquals(30_000_000, offer.base!!.amount)
}

@Test
fun `get - a rental without a lease term has the share alone`() {
    val offer = rest.getForEntity("/v1/mandates/4/co-brokerage", GetMandateCoBrokerageResponse::class.java).body!!.coBrokerage

    assertEquals(50, offer.rate)
    assertNull(offer.amount)
    assertNull(offer.base)
}

@Test
fun `get - a mandate without a contract has the share alone`() {
    val offer = rest.getForEntity("/v1/mandates/5/co-brokerage", GetMandateCoBrokerageResponse::class.java).body!!.coBrokerage

    assertNull(offer.amount)
}

@Test
fun `get - a zero share computes zero`() {
    val offer = rest.getForEntity("/v1/mandates/6/co-brokerage", GetMandateCoBrokerageResponse::class.java).body!!.coBrokerage

    assertEquals(0, offer.rate)
    assertEquals(0, offer.amount!!.amount)
    assertEquals(25_000_000, offer.base!!.amount)
}

@Test
fun `get - a mandate stored without a rate reads the default 50`() {
    // mandate 9's insert omits co_brokerage_rate: the column's NOT NULL DEFAULT 50 applies
    val offer = rest.getForEntity("/v1/mandates/9/co-brokerage", GetMandateCoBrokerageResponse::class.java).body!!.coBrokerage

    assertEquals(50, offer.rate)
}

@Test
fun `get - another agent is 403`() {
    val response = `as`(createAccessToken(application = ApplicationCode.PARTNER_CENTRAL)) {
        rest.getForEntity("/v1/mandates/7/co-brokerage", ErrorResponse::class.java)
    }

    assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
    assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body!!.error.code)
}

@Test
fun `get - the customer is 403`() {
    // the fixture's customer party, its user's token: no agent, so ensureCanUpdate refuses
    val response = `as`(createAccessToken(userId = 21, roles = arrayOf("ROLE_USER"))) {
        rest.getForEntity("/v1/mandates/1/co-brokerage", ErrorResponse::class.java)
    }

    assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
}

@Test
fun `get - no token is 401`() {
    anonymousUser = true
    val response = rest.getForEntity("/v1/mandates/1/co-brokerage", ErrorResponse::class.java)

    assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
}
```

`UpdateMandateCoBrokerageEndpointTest.kt`, with its own `@Sql` fixture:

```kotlin
@Test
fun `update - stores the share`() {
    val response = rest.postForEntity("/v1/mandates/1/co-brokerage",
        UpdateMandateCoBrokerageRequest(rate = 30, version = 0), GetMandateCoBrokerageResponse::class.java)

    assertEquals(HttpStatus.OK, response.statusCode)
    assertEquals(30, response.body!!.coBrokerage.rate)
    assertEquals(375_000, response.body!!.coBrokerage.amount!!.amount)
}

@Test
fun `update - zero is accepted`() { /* POST 0 -> 200, rate 0, amount 0 */ }

@Test
fun `update - above 50 is 400`() {
    val response = rest.postForEntity("/v1/mandates/1/co-brokerage",
        UpdateMandateCoBrokerageRequest(rate = 51), ErrorResponse::class.java)

    assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
    assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body!!.error.code)
    assertEquals("rate", response.body!!.error.parameter?.name)
}

@Test
fun `update - a closed mandate is 409`() { /* mandate 3 CLOSED -> MANDATE_ALREADY_CLOSED */ }

@Test
fun `update - a stale version is 409`() { /* version = 99 -> MANDATE_VERSION_CONFLICT */ }

@Test
fun `update - a pending approval mandate keeps its contract`() {
    // mandate 7: PENDING_APPROVAL, contract c-7 PENDING_SIGNATURE with a content hash and a signature request
    val response = rest.postForEntity("/v1/mandates/7/co-brokerage",
        UpdateMandateCoBrokerageRequest(rate = 20, version = 0), GetMandateCoBrokerageResponse::class.java)

    assertEquals(HttpStatus.OK, response.statusCode)
    val contract = contractDao.findById("c-7").get()
    assertEquals(ContractStatus.PENDING_SIGNATURE, contract.status)
    assertEquals("hash-7", contract.contentHash)
    assertNotNull(contract.signatureRequestedAt)
    assertEquals(20, mandateDao.findById(7).get().coBrokerageRate)
}

@Test
fun `update - another agent is 403`() { /* the as(token) pattern, mandate 7 -> MANDATE_ACCESS_DENIED */ }

@Test
fun `update - no token is 401`() { /* anonymousUser = true */ }
```

The fixtures: `GetMandateCoBrokerageEndpoint.sql` inserts the mandates (agent 101, customer 1001) and their contracts:

| mandate | status | type | price | leaseTerm | finalPrice | contract | contract rate | share |
|---|---|---|---|---|---|---|---|---|
| 1 | ASSIGNED | SEARCH · SALE | 25 000 000 XAF | – | – | c-1 (SALE_SEARCH) | 5.00 | 50 |
| 2 | APPROVED | SEARCH · RENTAL | 100 000 XAF / mois | 12 | – | c-2 (SEARCH) | 8.33 | 50 |
| 3 | CLOSED | LISTING · SALE | 25 000 000 XAF | – | 30 000 000 | c-3 (SALE_LISTING) | 5.00 | 50 |
| 4 | APPROVED | SEARCH · RENTAL | 100 000 XAF / mois | null | – | c-4 (SEARCH) | 8.33 | 50 |
| 5 | ASSIGNED | SEARCH · SALE | 25 000 000 XAF | – | – | – | – | 50 |
| 6 | ASSIGNED | SEARCH · SALE | 25 000 000 XAF | – | – | c-6 (SALE_SEARCH) | 5.00 | 0 |
| 7 | PENDING_APPROVAL | LISTING · SALE | 25 000 000 XAF | – | – | c-7 (SALE_LISTING, PENDING_SIGNATURE) | 5.00 | 50 |
| 8 | ASSIGNED | SEARCH · SALE | 25 000 000 XAF | – | – | – | – | 50 (agent 201, another agent) |
| 9 | ASSIGNED | SEARCH · SALE | 25 000 000 XAF | – | – | – | – | inserted without `co_brokerage_rate` (the column's default) |

`UpdateMandateCoBrokerageEndpoint.sql` reuses rows 1, 3 and 7. The version values must match the rows' `version` column (0 unless the fixture sets one; the stale-version test posts 99).

- [ ] **Step 6: Run them to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='GetMandateCoBrokerageEndpointTest,UpdateMandateCoBrokerageEndpointTest'`
Expected: FAIL — the routes do not exist (404).

- [ ] **Step 7: Add the service methods**

In `MandateService`, after `visitFee`:

```kotlin
    /** The mandate's co-brokerage offer, estimated on its own figures: its contract's rate and its own base. */
    fun coBrokerage(mandate: MandateEntity): CoBrokerage {
        val contract = mandate.contractId?.let { contractService.findByIdOrNull(it) }
        val base = CoBrokerageEstimates.base(mandate.listingType, mandate.price, mandate.leaseTerm, mandate.finalPrice)
        return CoBrokerageEstimates.of(mandate.coBrokerageRate, contract?.successCommissionRate?.toDouble(), base, mandate.currencyCode)
    }

    /**
     * Sets the mandate's co-brokerage share: 404 MANDATE_NOT_FOUND, 403 MANDATE_ACCESS_DENIED, 409
     * MANDATE_ALREADY_CLOSED, 400 HTTP_INVALID_PARAMETER (rate outside 0..50), 409 MANDATE_VERSION_CONFLICT. It is a
     * mandate condition, not a contract term: the contract keeps its status, its content and its signature request.
     */
    @Transactional
    fun updateCoBrokerage(id: Long, request: UpdateMandateCoBrokerageRequest): MandateEntity {
        val mandate = findByIdForUpdate(id)
        access.ensureCanUpdate(mandate)
        ensureNotClosed(mandate)
        if (request.rate !in CoBrokerageEstimates.MIN_RATE..CoBrokerageEstimates.MAX_RATE) {
            throw invalid("rate")
        }
        if (request.version != null && request.version != mandate.version) {
            throw ConflictException(error = Error(code = ErrorCode.MANDATE_VERSION_CONFLICT))
        }
        return dao.save(mandate.copy(coBrokerageRate = request.rate, modifiedAt = Date(clock.millis())))
    }
```

- [ ] **Step 8: Add the endpoints**

In `MandateEndpoints`, after `get`:

```kotlin
    /**
     * The mandate's co-brokerage offer, for its agent (or an admin): the share and the estimate on its own figures.
     * Never the customer's: the offer is an arrangement between agents.
     */
    @GetMapping("/{id}/co-brokerage")
    fun coBrokerage(@PathVariable id: Long): GetMandateCoBrokerageResponse {
        val mandate = service.findById(id)
        access.ensureCanUpdate(mandate)
        return GetMandateCoBrokerageResponse(service.coBrokerage(mandate))
    }

    /** Sets the mandate's co-brokerage share; its contract, if any, is untouched. */
    @PostMapping("/{id}/co-brokerage")
    fun updateCoBrokerage(
        @PathVariable id: Long,
        @RequestBody @Valid request: UpdateMandateCoBrokerageRequest,
    ): GetMandateCoBrokerageResponse {
        val mandate = service.updateCoBrokerage(id, request)
        return GetMandateCoBrokerageResponse(service.coBrokerage(mandate))
    }
```

- [ ] **Step 9: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='CoBrokerageEstimatesTest,GetMandateCoBrokerageEndpointTest,UpdateMandateCoBrokerageEndpointTest'`
Expected: PASS (MySQL running, Flyway applies `V29_0`).

- [ ] **Step 10: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/CoBrokerageEstimates.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/CoBrokerageEstimatesTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateCoBrokerageEndpointTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/UpdateMandateCoBrokerageEndpointTest.kt \
  modules/ndopify-server/src/test/resources/db/test/mandate/GetMandateCoBrokerageEndpoint.sql \
  modules/ndopify-server/src/test/resources/db/test/mandate/UpdateMandateCoBrokerageEndpoint.sql
git commit -m "feat(server): expose and update a mandate's co-brokerage offer" -m "Refs #427"
```

---

### Task 4: The listings' co-brokerage projection

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt:114-123`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingCoBrokerageService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingAccessService.kt:74-76`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/endpoint/ListingEndpoints.kt:52-91`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/endpoint/ListingCoBrokerageEndpointTest.kt`
- Create: `modules/ndopify-server/src/test/resources/db/test/listing/ListingCoBrokerageEndpoint.sql`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/service/ContractServiceTest.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/service/ListingCoBrokerageServiceTest.kt`

**Interfaces:**
- Consumes: `CoBrokerageEstimates` (Task 3), `MandateEntity.coBrokerageRate` (Task 2), `ContractEntity.successCommissionRate` (#424).
- Produces: `ContractService.findAllByIds(ids: Collection<String>): List<ContractEntity>`;
  `ListingAccessService.ensureCallerIsAgent()`;
  `ListingCoBrokerageService.offers(listings: Collection<ListingEntity>): List<ListingCoBrokerage>` and
  `offer(listing: ListingEntity): CoBrokerage`; `GET /v1/listings/co-brokerage` — consumed by Task 5 (the mailet) and Tasks 7–8.

- [ ] **Step 1: Write the failing contract batch test**

In `ContractServiceTest`:

```kotlin
@Test
fun `findAllByIds - returns the rows it has, ignoring the others`() {
    doReturn(listOf(ContractEntity(id = "c-1"), ContractEntity(id = "c-2")))
        .whenever(dao).findAllById(listOf("c-1", "c-2", "c-3"))

    assertEquals(listOf("c-1", "c-2"), service.findAllByIds(listOf("c-1", "c-2", "c-3")).map { it.id })
}
```

- [ ] **Step 2: Write the failing endpoint test**

`ListingCoBrokerageEndpointTest.kt`: `@Sql(clean, db/test/listing/ListingCoBrokerageEndpoint.sql)`, an agent token
(`ApplicationCode.PARTNER_CENTRAL`, `ROLE_USER`, the fixture's user 11 mapped to agent 101), and:

```kotlin
@Test
fun `get - a sale listing's offer`() {
    val response = rest.getForEntity("/v1/listings/co-brokerage?listing-id=1", SearchListingCoBrokerageResponse::class.java)

    assertEquals(HttpStatus.OK, response.statusCode)
    val offer = response.body!!.offers.single()
    assertEquals(1, offer.listingId)
    assertEquals(50, offer.coBrokerage.rate)
    assertEquals(625_000, offer.coBrokerage.amount!!.amount)
    assertEquals(25_000_000, offer.coBrokerage.base!!.amount)
}

@Test
fun `get - a rental's offer on the listing's rent times its lease term`() { /* listing 2 -> 49 980 on 1 200 000 */ }

@Test
fun `get - a listing without a lease term has the share alone`() { /* listing 3 -> amount null, base null */ }

@Test
fun `get - several listings in one call`() { /* listing-id=1&listing-id=2 -> two offers, ids 1 and 2 */ }

@Test
fun `get - an unknown listing is 404`() { /* listing-id=99 -> LISTING_NOT_FOUND */ }

@Test
fun `get - a draft listing is 404`() { /* listing 4 DRAFT -> LISTING_NOT_FOUND (ensureCanRead) */ }

@Test
fun `get - a customer is 403`() { /* a token whose party holds no agent -> HTTP_ACCESS_DENIED */ }

@Test
fun `get - no token is 401`() { /* anonymousUser = true */ }

@Test
fun `get - no listing-id is 400`() { /* HTTP_MISSING_PARAMETER, parameter listing-id */ }
```

The fixture: listings 1 (PUBLISHED, SALE, price 25 000 000 XAF, mandate 1 share 50, contract 5.00), 2 (PUBLISHED, RENTAL, price 100 000/mois, leaseTerm 12, mandate 2 share 50, contract 8.33), 3 (PUBLISHED, RENTAL, price 100 000/mois, no leaseTerm on the listing nor the mandate, share 50), 4 (DRAFT, mandate 1).

- [ ] **Step 3: Run them to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='ContractServiceTest,ListingCoBrokerageEndpointTest'`
Expected: FAIL — `findAllByIds` is unknown and the route is 404.

- [ ] **Step 4: Add the batch read and the access check**

`ContractService`, after `findById`:

```kotlin
    // One read for several contracts, for a page that shows their rates: never one query per row
    fun findAllByIds(ids: Collection<String>): List<ContractEntity> = dao.findAllById(ids).toList()
```

`ListingAccessService`, after `ensureIsAgent(listing)`:

```kotlin
    /** The co-brokerage offers are for agents: an authenticated caller whose party is an agent of the tenant. */
    fun ensureCallerIsAgent() {
        val principal = callerService.getPrincipal()
        val partyId = callerService.findPartyIdOrNull(principal)
        if (partyId == null || agentService.findByPartyIdOrNull(partyId) == null) {
            throw ForbiddenException(error = Error(code = ErrorCode.HTTP_ACCESS_DENIED))
        }
    }
```

- [ ] **Step 5: Write `ListingCoBrokerageService`**

```kotlin
package com.wutsi.ndopify.listing.server.service

import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.listing.dto.ListingCoBrokerage
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.server.service.CoBrokerageEstimates
import org.springframework.stereotype.Service

/**
 * What another agent earns on a listing: the listing's mandate share, its contract's rate and the listing's own base
 * (its price, or its rent × its lease term, falling back to the mandate's). An estimate is null when a figure is
 * missing; the read never fails for it.
 */
@Service
class ListingCoBrokerageService(
    private val contractService: ContractService,
) {
    fun offers(listings: Collection<ListingEntity>): List<ListingCoBrokerage> {
        val contracts = contractService
            .findAllByIds(listings.mapNotNull { it.mandate.contractId }.distinct())
            .associateBy { it.id }
        return listings.map { listing ->
            ListingCoBrokerage(listing.id ?: -1, offer(listing, contracts[listing.mandate.contractId]))
        }
    }

    fun offer(listing: ListingEntity): CoBrokerage =
        offer(listing, listing.mandate.contractId?.let { contractService.findByIdOrNull(it) })

    private fun offer(listing: ListingEntity, contract: ContractEntity?): CoBrokerage {
        val mandate = listing.mandate
        val base = CoBrokerageEstimates.base(
            listing.listingType,
            listing.price,
            listing.leaseTerm ?: mandate.leaseTerm,
            mandate.finalPrice,
        )
        return CoBrokerageEstimates.of(
            mandate.coBrokerageRate,
            contract?.successCommissionRate?.toDouble(),
            base,
            listing.currencyCode,
        )
    }
}
```

- [ ] **Step 6: Add the endpoint**

In `ListingEndpoints`, after `get`:

```kotlin
    /**
     * The co-brokerage offer of several listings, for agents: the listing's mandate share and the estimate on its own
     * figures. The customer and the anonymous public are refused; the listing itself stays public.
     */
    @GetMapping("/co-brokerage")
    fun coBrokerage(@ModelAttribute request: SearchListingCoBrokerageRequest): SearchListingCoBrokerageResponse {
        if (request.listingIds.isEmpty()) {
            throw BadRequestException(
                error = Error(
                    code = ErrorCode.HTTP_MISSING_PARAMETER,
                    parameter = Parameter(name = "listing-id", type = ParameterType.PARAMETER_TYPE_QUERY),
                )
            )
        }
        val ids = request.listingIds.distinct()
        val listings = service.findAllByIds(ids)
        if (listings.size != ids.size) {
            throw NotFoundException(error = Error(code = ErrorCode.LISTING_NOT_FOUND))
        }
        listings.forEach { accessService.ensureCanRead(it) }
        accessService.ensureCallerIsAgent()
        return SearchListingCoBrokerageResponse(offers = coBrokerageService.offers(listings))
    }
```

Wire `coBrokerageService: ListingCoBrokerageService` into the endpoint's constructor. The literal `/co-brokerage`
route is not shadowed by `/{id}`: Spring prefers the literal, as it already does for `/stats`.

- [ ] **Step 7: Write the service test**

`ListingCoBrokerageServiceTest` with a mocked `ContractService`: `offers` asks for the distinct contract ids in one call;
a listing without a contract gets the share alone; the listing's lease term wins over the mandate's; a sale uses the
mandate's `finalPrice` once closed.

- [ ] **Step 8: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='ContractServiceTest,ListingCoBrokerageServiceTest,ListingCoBrokerageEndpointTest'`
Expected: PASS.

- [ ] **Step 9: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingCoBrokerageService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingAccessService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/endpoint/ListingEndpoints.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/service/ContractServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/service/ListingCoBrokerageServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/endpoint/ListingCoBrokerageEndpointTest.kt \
  modules/ndopify-server/src/test/resources/db/test/listing/ListingCoBrokerageEndpoint.sql
git commit -m "feat(server): project a listing's co-brokerage offer to agents" -m "Refs #427"
```

---

### Task 5: The co-brokerage line in the e-mail

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatter.kt:69-75`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateMailLabels.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/mail/CoBrokerageMatchMailet.kt:34-105`
- Modify: `modules/ndopify-server/src/main/resources/mail/match/co_brokerage_matches.mjml:39-42`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatterTest.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateMailLabelsTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/mail/CoBrokerageMatchMailetTest.kt`

**Interfaces:**
- Consumes: `ListingCoBrokerageService.offer(listing)` (Task 4), `CoBrokerage` (Task 1).
- Produces: `TenantFormatter.compactMoney(amount: Long, currencyCode: String): String`,
  `MandateMailLabels.coBrokerage(offer: CoBrokerage, formatter: TenantFormatter): String` — the e-mail's one line.

- [ ] **Step 1: Write the failing formatter and label tests**

```kotlin
@Test
fun `compactMoney reads the compact amount and the currency`() {
    val formatter = TenantFormatter(tenant.copy(currencySymbol = "FCFA"))

    assertEquals("150K FCFA", formatter.compactMoney(150_000, "XAF"))
    assertEquals("6,25M FCFA", formatter.compactMoney(6_250_000, "XAF"))
    assertEquals("150K EUR", formatter.compactMoney(150_000, "EUR"))
}

@Test
fun `coBrokerage reads the listing agent's share and estimate`() {
    val formatter = TenantFormatter(tenant.copy(currencySymbol = "FCFA"))

    assertEquals(
        "Co-courtage de l'agent du bien : 50 % — 150K FCFA",
        MandateMailLabels.coBrokerage(CoBrokerage(50, Money(150_000, "XAF"), Money(1_500_000, "XAF")), formatter),
    )
    assertEquals(
        "Co-courtage de l'agent du bien : 50 %",
        MandateMailLabels.coBrokerage(CoBrokerage(50), formatter),
    )
}
```

The tenant fixture's currency is `XAF`; its `currencySymbol` is `FCFA` in the seeded tenant. The compact format uses `,`.

- [ ] **Step 2: Write the failing mailet test**

In `CoBrokerageMatchMailetTest`, with the mocked `ListingCoBrokerageService` returning
`CoBrokerage(50, Money(150_000, "XAF"), Money(1_500_000, "XAF"))` for the listing, capture the context passed to
`mailBodyResolver.resolve` and assert its single listing carries
`"co_brokerage" to "Co-courtage de l'agent du bien : 50 % — 150K FCFA"`.

- [ ] **Step 3: Run them to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='TenantFormatterTest,MandateMailLabelsTest,CoBrokerageMatchMailetTest'`
Expected: FAIL — `compactMoney` and `coBrokerage` are unknown.

- [ ] **Step 4: Add `compactMoney` and the label**

`TenantFormatter`, after `money`:

```kotlin
    /**
     * "150K FCFA", "6,25M FCFA": [compactNumber] and the amount's currency — the tenant's symbol for its own currency,
     * the code for another — as the co-brokerage lines show it. Mirrors `ndopify-web-core`'s `compactMoney`.
     */
    fun compactMoney(amount: Long, currencyCode: String = tenant.currencyCode): String {
        val currency = if (currencyCode == tenant.currencyCode) tenant.currencySymbol else currencyCode
        return listOf(compactNumber(amount), currency).filter { it.isNotEmpty() }.joinToString(" ")
    }
```

`MandateMailLabels`:

```kotlin
    /** "Co-courtage de l'agent du bien : 50 % — 150K FCFA"; the share alone without an estimate. Never a customer. */
    fun coBrokerage(offer: CoBrokerage, formatter: TenantFormatter): String =
        "Co-courtage de l'agent du bien : ${offer.rate} %" +
            (offer.amount?.let { " — " + formatter.compactMoney(it.amount, it.currency) } ?: "")
```

- [ ] **Step 5: Wire the mailet**

In `CoBrokerageMatchMailet`, add `private val coBrokerageService: ListingCoBrokerageService` and, in the per-listing
`mapOf(...)`, after `"score"`:

```kotlin
                            "co_brokerage" to MandateMailLabels.coBrokerage(coBrokerageService.offer(listing), formatter),
```

- [ ] **Step 6: Render the line in the template**

In `co_brokerage_matches.mjml`, after the `<b>{{title}}</b> — {{price}} ({{score}} %)` line:

```html
                                <br/>
                                {{co_brokerage}}
```

- [ ] **Step 7: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='TenantFormatterTest,MandateMailLabelsTest,CoBrokerageMatchMailetTest'`
Expected: PASS.

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatter.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateMailLabels.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/mail/CoBrokerageMatchMailet.kt \
  modules/ndopify-server/src/main/resources/mail/match/co_brokerage_matches.mjml \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatterTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateMailLabelsTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/mail/CoBrokerageMatchMailetTest.kt
git commit -m "feat(server): state the co-brokerage offer in the match e-mail" -m "Refs #427"
```

---

### Task 6: Partner Central — the clients, the *Co-courtage* section and its form page

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt`
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/CoBrokerageLabels.kt`
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageForm.kt`
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageRules.kt`
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt:357-527,770-790`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateView.kt:62-65`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt:52-61,139-147`
- Create: `modules/ndopify-partner-central/src/main/resources/templates/mandate/co-brokerage.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html:122`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClientTest.kt`
- Create: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/CoBrokerageLabelsTest.kt`
- Create: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageRulesTest.kt`
- Create: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageControllerTest.kt`
- Create: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `CoBrokerage`, `UpdateMandateCoBrokerageRequest`, `GetMandateCoBrokerageResponse` (Task 1); the server routes (Task 3); the approved prototype.
- Produces: `NdMandateClient.coBrokerage(id): CoBrokerage`, `NdMandateClient.updateCoBrokerage(id, request): CoBrokerage`;
  `CoBrokerageLabels.value / hint / own / other`; `MandateView.coBrokerage: CoBrokerageView?`;
  `MandateViews.of(..., coBrokerage: CoBrokerage? = null)` — consumed by Task 7 (the proposal card's block) and the mandate page.

- [ ] **Step 1: Write the failing label test**

```kotlin
class CoBrokerageLabelsTest {
    private val formatter = TenantFixtures.FORMATTER

    @Test
    fun `the value reads the share, the compact amount and the base`() {
        assertEquals(
            "50 % — 6,25M FCFA, sur 250M FCFA",
            CoBrokerageLabels.value(CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")), formatter),
        )
    }

    @Test
    fun `without an estimate the value reads the share alone`() {
        assertEquals("50 %", CoBrokerageLabels.value(CoBrokerage(50), formatter))
        assertEquals("0 %", CoBrokerageLabels.value(CoBrokerage(0), formatter))
    }

    @Test
    fun `the cards name whose share it is and lead with the rate`() {
        val offer = CoBrokerage(50, Money(150_000, "XAF"), Money(1_500_000, "XAF"))

        assertEquals(CoBrokerageCallout("Votre co-courtage :", "50 %", "— 150K FCFA"), CoBrokerageLabels.own(offer, formatter))
        assertEquals(
            CoBrokerageCallout("Co-courtage de l'agent du bien :", "50 %", "— 150K FCFA"),
            CoBrokerageLabels.other(offer, formatter),
        )
        assertEquals(
            CoBrokerageCallout("Co-courtage de l'agent du bien :", "40 %", null),
            CoBrokerageLabels.other(CoBrokerage(40), formatter),
        )
    }

    @Test
    fun `the hint names the estimate's base per type`() {
        assertTrue(CoBrokerageLabels.hint(sale = true).startsWith("Estimé sur le prix du mandat"))
        assertTrue(CoBrokerageLabels.hint(sale = false).startsWith("Estimé sur le loyer du mandat"))
    }
}
```

- [ ] **Step 2: Write the failing rules/controller/view/template tests**

`MandateCoBrokerageRulesTest`:

```kotlin
@Test
fun `a whole number from 0 to 50 is accepted`() {
    assertEquals(0, MandateCoBrokerageRules.rate("0"))
    assertEquals(50, MandateCoBrokerageRules.rate("50"))
    assertEquals(30, MandateCoBrokerageRules.rate(" 30 "))
}

@Test
fun `a blank, a decimal or an out-of-range value is refused`() {
    for (value in listOf("", "50,5", "51", "-1", "abc")) {
        assertNull(MandateCoBrokerageRules.rate(value), value)
    }
}

@Test
fun `a wrong value is one field error`() {
    assertEquals(mapOf("rate" to "Indiquez un nombre entier de 0 à 50."), MandateCoBrokerageRules.errors(MandateCoBrokerageForm(rate = "51")))
}
```

`MandateCoBrokerageControllerTest` (standalone `MockMvc`, mocked `NdMandateClient`):

```kotlin
@Test
fun `the form opens pre-filled with the share`() { /* GET /mandates/1/co-brokerage -> view, form.rate == "50" */ }

@Test
fun `a wrong share keeps the answer`() { /* POST 51 -> view mandate/co-brokerage, errors["rate"], form.rate == "51" */ }

@Test
fun `a valid share is sent to the co-brokerage action`() {
    // POST 30 -> redirect:/mandates/1 with flash coBrokerage=saved; captor on updateCoBrokerage(1, request)
    //   -> request.rate == 30, request.version == the mandate's
}

@Test
fun `a closed mandate goes back to its page`() { /* GET on a CLOSED mandate -> redirect:/mandates/1, no form */ }

@Test
fun `a stale share goes back to the mandate page`() { /* the client throws 409 -> redirect with coBrokerage=changed */ }
```

`MandateViewsTest`:

```kotlin
@Test
fun `a sale's co-brokerage reads its share, amount and base`() {
    val view = views.of(mandate = PENDING, customer = CUSTOMER, contract = CONTRACT,
        coBrokerage = CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")))

    assertEquals("50 % — 6,25M FCFA, sur 250M FCFA", view.coBrokerage!!.value)
    assertTrue(view.coBrokerage!!.editable)
}

@Test
fun `without an estimate the section reads the share and no hint`() {
    val view = views.of(mandate = PENDING, customer = CUSTOMER, contract = CONTRACT, coBrokerage = CoBrokerage(50))

    assertEquals("50 %", view.coBrokerage!!.value)
    assertNull(view.coBrokerage!!.hint)
}

@Test
fun `a closed mandate's co-brokerage is read-only`() {
    val view = views.of(mandate = CLOSED, customer = CUSTOMER, contract = CONTRACT, coBrokerage = CoBrokerage(50))

    assertFalse(view.coBrokerage!!.editable)
}
```

`MandateTemplateTest`: `a sale's section shows the co-brokerage` (the section exists, the row reads the value, the
*Modifier* link points to `/mandates/{id}/co-brokerage`), `a closed mandate has no modifier`, `the form page shows one
field and its error`, `the form posts without JavaScript` (a real `<form method="post">` with the field named `rate`).

- [ ] **Step 3: Run them to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='CoBrokerageLabelsTest,MandateCoBrokerageRulesTest,MandateCoBrokerageControllerTest,MandateCoBrokerageTemplateTest,MandateViewsTest,MandateTemplateTest'`
Expected: FAIL — the classes and the model attribute do not exist.

- [ ] **Step 4: Add the client methods**

In `NdMandateClient`, after `requestApproval`:

```kotlin
    fun coBrokerage(id: Long): CoBrokerage =
        rest.get()
            .uri("/v1/mandates/{id}/co-brokerage", id)
            .retrieve()
            .body<GetMandateCoBrokerageResponse>()
            ?.coBrokerage
            ?: CoBrokerage()

    fun updateCoBrokerage(id: Long, request: UpdateMandateCoBrokerageRequest): CoBrokerage =
        rest.post()
            .uri("/v1/mandates/{id}/co-brokerage", id)
            .body(request)
            .retrieve()
            .body<GetMandateCoBrokerageResponse>()
            ?.coBrokerage
            ?: CoBrokerage()
```

- [ ] **Step 5: Write `CoBrokerageLabels`**

`CoBrokerageLabels` (package `...npc.ui.mandate`):

```kotlin
/** A card's co-brokerage block: the label naming whose share it is, the rate as the leading figure, then the compact amount; [amount] is null without an estimate. */
data class CoBrokerageCallout(val label: String, val rate: String, val amount: String? = null)

/**
 * The co-brokerage wording: the share, the estimate and the base it was computed on, and whose mandate it is. The
 * amounts go through the tenant's compact money; a whole share reads "50 %".
 */
object CoBrokerageLabels {
    fun value(offer: CoBrokerage, formatter: TenantFormatter): String {
        val amount = offer.amount?.let { formatter.compactMoney(it.amount, it.currency) }
        val base = offer.base?.let { formatter.compactMoney(it.amount, it.currency) }
        return (listOfNotNull(amount?.let { "${offer.rate} % — $it" } ?: "${offer.rate} %") +
            listOfNotNull(base?.let { "sur $it" })).joinToString(", ")
    }

    /** The estimate sentence, per the mandate's base; null is the section's own when it has no estimate. */
    fun hint(sale: Boolean): String = if (sale) {
        "Estimé sur le prix du mandat ; le montant définitif dépend de la vente."
    } else {
        "Estimé sur le loyer du mandat ; le montant définitif dépend du bail\u00A0signé."
    }

    fun own(offer: CoBrokerage, formatter: TenantFormatter): CoBrokerageCallout =
        CoBrokerageCallout(
            "Votre co-courtage :",
            "${offer.rate} %",
            offer.amount?.let { "— " + formatter.compactMoney(it.amount, it.currency) },
        )

    fun other(offer: CoBrokerage, formatter: TenantFormatter): CoBrokerageCallout =
        CoBrokerageCallout(
            "Co-courtage de l'agent du bien :",
            "${offer.rate} %",
            offer.amount?.let { "— " + formatter.compactMoney(it.amount, it.currency) },
        )
}
```

- [ ] **Step 6: Write the form and its rules**

`MandateCoBrokerageForm(rate: String)` (a String on purpose, so a hand-edited value is a field error), and:

```kotlin
object MandateCoBrokerageRules {
    const val DEFAULT = 50
    const val MIN = 0
    const val MAX = 50
    const val INVALID = "Indiquez un nombre entier de 0 à 50."

    /** The whole share as typed, or null for anything outside 0..50 with no decimals. */
    fun rate(value: String): Int? = value.trim().toIntOrNull()?.takeIf { it in MIN..MAX }

    fun prefill(offer: CoBrokerage?): MandateCoBrokerageForm =
        MandateCoBrokerageForm(rate = (offer?.rate ?: DEFAULT).toString())

    fun errors(form: MandateCoBrokerageForm): Map<String, String> =
        if (rate(form.rate) == null) mapOf("rate" to INVALID) else emptyMap()

    fun request(form: MandateCoBrokerageForm, version: Long?): UpdateMandateCoBrokerageRequest =
        UpdateMandateCoBrokerageRequest(rate = rate(form.rate)!!, version = version)
}
```

- [ ] **Step 7: Write `MandateCoBrokerageController`**

It mirrors `MandateContractController` (read it as the pattern):

- `@RequestMapping("/mandates/{id}/co-brokerage")`, `VIEW = "mandate/co-brokerage"`, `CHANGED_STATUSES = {403, 404, 409}`.
- `@GetMapping show`: `id.toLongOrNull()` → `load` (`mandateClient.get(id).takeIf { it.status in MandateRules.ACTIVE }`), else
  `redirect:/mandates/{id}`; then `coBrokerage(id)` — a failed read flashes `error` and redirects to the mandate page (as
  an unreadable contract does on the send page) — and `render(agent, mandate, MandateCoBrokerageRules.prefill(offer), emptyMap(), model)`.
- `@PostMapping send`: `errors = MandateCoBrokerageRules.errors(form)`; invalid → re-render; else
  `act(id, "saved", redirect) { mandateClient.updateCoBrokerage(id, MandateCoBrokerageRules.request(form, mandate.version)) }`;
  a 409/403/404 flashes `changed`, another failure `error`; success flashes `saved` on `MandateController.OUTCOME`,
  redirect `redirect:/mandates/{id}`.
- `render`: model attributes `mandate`, `form`, `errors`.

- [ ] **Step 8: Wire the section into the mandate page and the views**

`MandateController.render`: after the contact/other reads, `val coBrokerage = lookup("co-brokerage of mandate ${mandate.id}") { mandateClient.coBrokerage(mandate.id) }`; pass it to `view(mandate, locations, listingId, coBrokerage)` → `MandateViews.of(..., coBrokerage = coBrokerage)` (add the parameter to the private `view(...)`). In `outcome(...)`, add `"saved"` → « Co-courtage enregistré. » (success); an `error` → « Le co-courtage n'a pas pu être modifié. » (error).

`MandateView`: add

```kotlin
    /** The mandate's co-brokerage share and estimate; null when the read failed (no section then). */
    val coBrokerage: CoBrokerageView? = null,
```

and

```kotlin
data class CoBrokerageView(
    /** "50 % — 6,25M FCFA, sur 250M FCFA", or "50 %" without an estimate. */
    val value: String,
    /** The estimate sentence; null without an estimate. */
    val hint: String?,
    /** The *Modifier* link shows while the mandate is ACTIVE. */
    val editable: Boolean,
)
```

`MandateViews.of(..., coBrokerage: CoBrokerage? = null)` sets

```kotlin
            coBrokerage = coBrokerage?.let { offer ->
                CoBrokerageView(
                    value = CoBrokerageLabels.value(offer, formatter),
                    hint = offer.amount?.let { CoBrokerageLabels.hint(sale) },
                    editable = mandate.status in MandateRules.ACTIVE,
                )
            },
```

- [ ] **Step 9: Port the section into `mandate.html`**

Insert the prototype's section (`v2/mandate.html:222-249`) after the contact card (`</section>` at line 122), with
`th:if="${m.coBrokerage != null}"`, `data-co-brokerage`, the head (title + *Modifier* link
`th:if="${m.coBrokerage.editable}"` to `@{/mandates/{id}/co-brokerage(id=${m.id})}`), the intro per `m.sale`, the
`review` row (`Votre co-courtage` / `m.coBrokerage.value`), the hint `th:if="${m.coBrokerage.hint != null}"`.

- [ ] **Step 10: Port the form page**

`templates/mandate/co-brokerage.html`: the prototype's `v2/mandate/co-brokerage.html` ported to the controller's model
(`mandate`, `form`, `errors`), with the real `th:action="@{/mandates/{id}/co-brokerage(id=${mandate.id})}"`, the field
`name="rate"`, the error under it, `aria-invalid`, and the hint block; a file comment listing the model attributes as
`contract.html` does.

- [ ] **Step 11: Port the section's CSS**

`src/main/assets/css/home.css`: port the prototype's `.co-brokerage`, `.co-brokerage__*` rules
(`v2/assets/css/home.css` #427 block) with the existing tokens; keep them in `home.css`, already bundled — no new file,
so `build-assets.mjs` is unchanged.

- [ ] **Step 12: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='CoBrokerageLabelsTest,MandateCoBrokerageRulesTest,MandateCoBrokerageControllerTest,MandateCoBrokerageTemplateTest,MandateViewsTest,MandateTemplateTest,NdMandateClientTest'`
Expected: PASS.

- [ ] **Step 13: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/ \
  modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/main/resources/templates/mandate/co-brokerage.html \
  modules/ndopify-partner-central/src/main/assets/css/home.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/ \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClientTest.kt
git commit -m "feat(npc): show and edit a mandate's co-brokerage share" -m "Refs #427"
```

---

### Task 7: Partner Central — the highlighted co-brokerage block on both match cards

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdListingClient.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchView.kt:12-38`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViews.kt:30-39,99-115`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt:97-113`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt:420-470`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt:357-527,824-859`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` (the match and proposal templates)
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdListingClientTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `CoBrokerageLabels` (Task 6), `ListingCoBrokerage`, `SearchListingCoBrokerageResponse` (Task 1), the route (Task 4), the mandate's own `CoBrokerage` (Task 3/6).
- Produces: `NdListingClient.coBrokerage(listingIds: List<Long>): Map<Long, CoBrokerage>`;
  `MatchViews.section(..., coBrokerage: Map<Long, CoBrokerage> = emptyMap())`;
  `MatchView.coBrokerage: CoBrokerageCallout?`; `ProposalRow.coBrokerage: CoBrokerageCallout?`;
  `ListingViews.clients(..., coBrokerage: CoBrokerage? = null)`.

- [ ] **Step 1: Write the failing client test**

In `NdListingClientTest`, using `MockRestServiceServer`: `coBrokerage(listOf(1, 2))` calls
`GET /v1/listings/co-brokerage?listing-id=1&listing-id=2` and returns the two offers keyed by `listingId`; an empty list
makes no call.

- [ ] **Step 2: Write the failing view tests**

`MatchViewsTest`:

```kotlin
@Test
fun `a co-brokerage match shows the listing agent's share and estimate`() {
    val section = MatchViews.section(PENDING, listOf(MATCH.copy(coBrokerage = true)), LISTINGS, emptyMap(), LOCATIONS, TODAY,
        FORMATTER, coBrokerage = mapOf(5001L to CoBrokerage(50, Money(150_000, "XAF"), Money(1_500_000, "XAF"))))

    assertEquals(
        CoBrokerageCallout("Co-courtage de l'agent du bien :", "50 %", "— 150K FCFA"),
        section.matches.single().coBrokerage,
    )
}

@Test
fun `an own-inventory match shows no co-brokerage`() {
    val section = MatchViews.section(PENDING, listOf(MATCH), LISTINGS, emptyMap(), LOCATIONS, TODAY, FORMATTER,
        coBrokerage = mapOf(5001L to CoBrokerage(50)))

    assertNull(section.matches.single().coBrokerage)
}

@Test
fun `a co-brokerage match without an estimate shows the share alone`() { /* block.rate == "50 %", block.amount == null */ }
```

`ListingViewsTest`:

```kotlin
@Test
fun `another agent's client proposal shows your co-brokerage`() {
    val clients = ListingViews.clients(listOf(MATCH.copy(coBrokerage = true, agentId = 201)), emptyList(), emptyList(),
        emptyList(), AGENT_ID, TENANT, NOW, FORMATTER, coBrokerage = CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")))

    assertEquals(
        CoBrokerageCallout("Votre co-courtage :", "50 %", "— 6,25M FCFA"),
        clients.proposals.rows.single().coBrokerage,
    )
}

@Test
fun `the agent's own client shows no co-brokerage`() { /* a row whose mandate is the agent's -> coBrokerage null */ }
```

`MandateTemplateTest`: the match card's highlighted block sits under the card title, with `.co-brokerage-highlight__label`
reading the label, `.co-brokerage-highlight__share` the rate and `.co-brokerage-highlight__amount` the estimate (absent
without one); the proposal card's block likewise; an own-inventory card and an own-client card render no block.

- [ ] **Step 3: Run them to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='NdListingClientTest,MatchViewsTest,ListingViewsTest,MandateTemplateTest'`
Expected: FAIL to compile — the new fields and parameter do not exist.

- [ ] **Step 4: Add the client method and the views**

`NdListingClient`, after `stats`:

```kotlin
    /** The co-brokerage offer of several listings, by listing id; an empty list makes no call. */
    fun coBrokerage(listingIds: List<Long>): Map<Long, CoBrokerage> {
        if (listingIds.isEmpty()) return emptyMap()
        return rest.get()
            .uri { uri ->
                listingIds.forEach { uri.queryParam("listing-id", it) }
                uri.path("/v1/listings/co-brokerage").build()
            }
            .retrieve()
            .body<SearchListingCoBrokerageResponse>()
            ?.offers
            ?.associate { it.listingId to it.coBrokerage }
            ?: emptyMap()
    }
```

`MatchView`: add `val coBrokerage: CoBrokerageCallout? = null,`.
`MatchViews.section(..., coBrokerage: Map<Long, CoBrokerage> = emptyMap())`: pass it to `view(...)`; in `view`, set
`coBrokerage = if (match.coBrokerage) coBrokerage[listing.id]?.let { CoBrokerageLabels.other(it, formatter) } else null,`.
`ProposalRow`: add `val coBrokerage: CoBrokerageCallout? = null,`.
`ListingViews.clients(..., coBrokerage: CoBrokerage? = null)`: in the row, `coBrokerage = if (mandate == null) coBrokerage?.let { CoBrokerageLabels.own(it, formatter) } else null,`.

`MandateController.render`:

```kotlin
        val coBrokerageOffers = matches?.filter { it.coBrokerage }?.map { it.listingId }?.distinct()
            ?.takeIf { it.isNotEmpty() }
            ?.let { ids -> lookup("co-brokerage of listings ${ids.size}") { listingClient.coBrokerage(ids) }.orEmpty() }
            .orEmpty()
```

pass `coBrokerage = coBrokerageOffers` to `MatchViews.section(...)`, and pass the mandate's own `coBrokerage` (read in
Task 6) to `listingClients(agent, listing, coBrokerage)` → `ListingViews.clients(..., coBrokerage = coBrokerage)`.

- [ ] **Step 5: Add the block to the match card template**

In `templates/mandate.html`, add the prototype's block to the match card's template under `.assignment__head` (the
prototype's `data-match-template`): a `<div class="co-brokerage-highlight" th:if="${match.coBrokerage != null}">` with
the label (`match.coBrokerage.label` in `.co-brokerage-highlight__label`) and a
`.co-brokerage-highlight__value` holding the rate in `<strong class="co-brokerage-highlight__share">`
(`match.coBrokerage.rate`) and the amount in a `<span class="co-brokerage-highlight__amount">` shown only when
`match.coBrokerage.amount != null`. No icon, no link, no control.

- [ ] **Step 6: Add the block to the proposal card template and port the CSS**

The same block (the prototype's `data-proposals-template`) in the proposal card's template under its
`.assignment__head`, reading `row.coBrokerage`. Port `.co-brokerage-highlight` and its child rules
(`__label`, `__value`, `__share`, `__amount`, the 640 px one-line rule) from the prototype's `home.css` into
`src/main/assets/css/home.css`, with the existing tokens and no new hard-coded value: the rate stays the leading figure
and the emphasis is carried by the label, the size and the weight, never by colour alone.

- [ ] **Step 7: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='NdListingClientTest,MatchViewsTest,ListingViewsTest,MandateTemplateTest,MandateControllerTest'`
Expected: PASS.

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdListingClient.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/ \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
  modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/main/assets/css/home.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdListingClientTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): state the co-brokerage offer on both match cards" -m "Refs #427"
```

---

### Task 8: Partner Central — the read-only listing line (deliberately quiet)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingController.kt:91-165`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt:14-65`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt:72-83`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/listing.html:78-81`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/listing.css`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingTemplateTest.kt`

**Interfaces:**
- Consumes: `NdListingClient.coBrokerage` (Task 7), `CoBrokerageLabels.other` (Task 6).
- Produces: `ListingView.coBrokerage: CoBrokerageCallout?`; `ListingViews.of(..., coBrokerage: CoBrokerageCallout? = null)`.

- [ ] **Step 1: Write the failing controller/template tests**

`ListingControllerTest`:

```kotlin
@Test
fun `another agent's listing reads the co-brokerage offer`() {
    // a read-only listing 5001; listingClient.coBrokerage(listOf(5001)) returns CoBrokerage(50, 150K, 1.5M)
    // -> model listing.coBrokerage == CoBrokerageCallout("Co-courtage de l'agent du bien :", "50 %", "— 150K FCFA")
}

@Test
fun `the owner's listing makes no co-brokerage read`() {
    // the owner's page: verify(listingClient, never()).coBrokerage(any())
}

@Test
fun `a failed co-brokerage read leaves the line out`() {
    // the client throws RestClientException -> the page renders, listing.coBrokerage == null
}
```

`ListingTemplateTest`: the read-only sheet (`?id=5001`) shows the line in the `data-listing-origin` block — its label,
rate and amount as one quiet note, never the card's `.co-brokerage-highlight` block — with and without a `?match=`; an
own listing never shows it.

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='ListingControllerTest,ListingTemplateTest'`
Expected: FAIL — no such field or read.

- [ ] **Step 3: Wire the read and the view**

`ListingController.show`, in the read-only branch:

```kotlin
        val coBrokerage = if (readOnly) {
            lookup("co-brokerage of listing ${listing.id}") { listingClient.coBrokerage(listOf(listing.id)) }
                ?.get(listing.id)
                ?.let { CoBrokerageLabels.other(it, formatter()) }
        } else {
            null
        }
```

pass `coBrokerage = coBrokerage` to `ListingViews.of(...)`.
`ListingView`: add `val coBrokerage: CoBrokerageCallout? = null,`.
`ListingViews.of(..., coBrokerage: CoBrokerageCallout? = null)`: set it on the view.

- [ ] **Step 4: Port the line into `listing.html`**

In `templates/listing.html`, inside/after the `data-listing-origin` paragraph:

```html
                    <p class="listing-origin__co-brokerage" th:if="${l.coBrokerage != null}" data-listing-co-brokerage>
                        <span th:text="${l.coBrokerage.label}">Co-courtage de l'agent du bien :</span>
                        <span th:text="${l.coBrokerage.rate}">50 %</span><strong
                            th:if="${l.coBrokerage.amount != null}" th:text="${l.coBrokerage.amount}">— 150K FCFA</strong>
                    </p>
```

The line stays the quiet note of the block: it does not take `.co-brokerage-highlight` nor its styles, since the
prominence requirement is about the two match cards.

- [ ] **Step 5: Port its CSS**

Port `.listing-origin__co-brokerage` from the prototype's `listing.css` into `src/main/assets/css/listing.css`.

- [ ] **Step 6: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='ListingControllerTest,ListingTemplateTest,PublishedListingAccessTest'`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingController.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt \
  modules/ndopify-partner-central/src/main/resources/templates/listing.html \
  modules/ndopify-partner-central/src/main/assets/css/listing.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingTemplateTest.kt
git commit -m "feat(npc): state the co-brokerage offer on another agent's listing" -m "Refs #427"
```

---

### Task 9: Documentation and verification

**Files:**
- Modify: `modules/ndopify-server/CLAUDE.md` (the mandate domain, the listing domain, the e-mail)
- Modify: `modules/ndopify-partner-central/CLAUDE.md` (the mandate page, the match card, the read-only listing)
- Modify: `MEMORY.md` only if a lesson met its criteria (none expected)

- [ ] **Step 1: Update the server docs**

In `modules/ndopify-server/CLAUDE.md`, in the mandate domain paragraph: the `coBrokerageRate` field (0..50, default
`ndopify.mandate.co-brokerage.rate` 50, `V29_0`), `GET|POST /v1/mandates/{id}/co-brokerage` (the agent or an admin,
never the customer; the contract untouched), the estimate's rule and the compact formatting. In the listing paragraph:
`GET /v1/listings/co-brokerage` (any agent; the listing's mandate share, its contract's rate and its own base; the
customer and the public refused). In the match paragraph: the e-mail's line.

- [ ] **Step 2: Update the Partner Central docs**

In `modules/ndopify-partner-central/CLAUDE.md`, the mandate page paragraph: the *Co-courtage* section (after the
contact card, the estimate's base per type, the *Modifier* form page, ACTIVE only), the match card and listing-side
proposal highlighted blocks (under the title, the rate as the leading figure with the amount, the share alone when not
computable, `.co-brokerage-highlight`), the read-only listing line (quiet, not the block).

- [ ] **Step 3: Verify the server**

Run: `cd modules/ndopify-server && mvn verify`
Expected: BUILD SUCCESS — ktlint, the endpoint tests against MySQL (Flyway applies `V29_0`), the mailet tests, JaCoCo.

- [ ] **Step 4: Verify Partner Central**

Run: `cd modules/ndopify-partner-central && mvn verify`
Expected: BUILD SUCCESS — the asset bundle builds, the unit/template tests and `page-scripts.test.mjs` pass.

- [ ] **Step 5: Walk the story's acceptance criteria on the branch**

Start `ndopify-server` and `ndopify-partner-central`, seed a mandate, and check: the section at 50 % with the sale/rental
estimate and compact amounts; the form (valid, invalid, no JavaScript); a PENDING_APPROVAL mandate's contract unchanged
after a share change; a CLOSED mandate read-only; a co-brokerage match card and a listing-side proposal card with the
highlighted block (the rate leading, share alone when not computable); another agent's published listing with the quiet
line, with and without `?match=`; the co-brokerage e-mail's line; the customer's match page and the public listing
showing no rate.
Expected: AC 1–15 hold.

- [ ] **Step 6: Confirm the migration is expand-only**

Run: `git diff origin/main -- modules/ndopify-server/src/main/resources/db/migration/`
Expected: one added file (the next free version), no modified one, no `DROP`/`MODIFY`/`CONSTRAINT`.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-server/CLAUDE.md modules/ndopify-partner-central/CLAUDE.md
git commit -m "docs(server,npc): document a mandate's co-brokerage share" -m "Refs #427"
```

---

## Self-Review

- **Spec coverage:** AC 1–2 (default + update) → Tasks 2, 3; AC 3–4 (not a contract term, access) → Task 3; AC 5–8 (the page section, the form, read-only) → Task 6; AC 9–10 (both highlighted blocks, the rate leading) → Task 7; AC 11 (read-only listing) → Task 8; AC 12 (e-mail) → Task 5; AC 13 (contract and send page unchanged) → no task touches them (Tasks 3's survival test proves it); AC 14 (DTO release, formatter, compact) → Tasks 1, 5, 6; AC 15 (prototype ported, docs) → Tasks 6–9.
- **Types:** `Int` for the share, `Long`/`Money` for amounts at the API, `BigDecimal` in the estimate, `Double?` for #424's contract rate; `CoBrokerage`/`CoBrokerageCallout`/`CoBrokerageView` are distinct by role (API, card, page) and named consistently across tasks; `CoBrokerageCallout(label, rate, amount)` keeps the card's label, the leading rate and the compact amount apart, so the template renders each at its own emphasis.
- **Names used across tasks:** `CoBrokerageEstimates.base/of`, `ListingCoBrokerageService.offers/offer`, `ContractService.findAllByIds`, `ListingAccessService.ensureCallerIsAgent`, `TenantFormatter.compactMoney`, `MandateMailLabels.coBrokerage`, `CoBrokerageLabels.value/hint/own/other`, `MandateCoBrokerageRules.rate/prefill/errors/request`, `MandateView.coBrokerage`, `MatchView.coBrokerage`, `ProposalRow.coBrokerage`, `ListingView.coBrokerage`.
- **Review Focus mapping:** 1 → Task 3's estimate/endpoint tests, Task 4's listing tests; 2 → Task 3's contract-survival test, Task 6's controller test; 3 → Task 3's customer/other-agent refusals, Task 4's customer/anonymous refusals; 4 → Task 2's create test, Task 3's default; 5 → Task 7's view/template tests (the block's label, rate and amount) and Task 8's quiet-line test; 6 → Task 5's formatter test, Task 6's label test; 7 → Task 3's survival test, Task 6's action test.
- **Proportion:** the plan names the prototype as the markup baseline instead of transcribing it; every step leaves one reasonable action.
