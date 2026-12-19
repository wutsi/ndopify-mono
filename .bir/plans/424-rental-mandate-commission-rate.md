# The Mandate Commission as a Rate of Its Base — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every mandate's contract states a success commission as a percentage of the base the mandate names — the final sale price, or the total rent of the lease actually signed — stored as a decimal, rendered the way the sale's already is, and never computed as an amount; and the visitor-paid *Frais de visite* clause leaves the four mandate-contract templates.

**Architecture:** `ndopify-dto` carries `commissionRate` as a `Double?` on the three contract contracts and is released first. `ndopify-server` adds the expand-only `T_CONTRACT.commission_rate_percent DECIMAL(5,2)` (backfilled from the legacy `commission_rate`, read through a fallback), validates one rate 1..20 with two decimals at most for every mandate contract type, defaults a sale to `5` and a rental to `8.33` (`ndopify.mandate.contract.{sale,rental}-commission-rate`), formats it through `TenantFormatter.rate` and words it per type in the four MJML templates, which no longer state the visit fee. `ndopify-partner-central` ports the approved prototype: the field on every mandate with its type's suffix/hint, and the mandate page's *Termes du contrat* row for a rental.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Thymeleaf 3, MJML, Flyway/MySQL 8, JUnit 5 + `kotlin.test`, Mockito-Kotlin, MockMvc + jsoup, the esbuild `partner-central` bundle.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/424

**Approved prototype (on the default branch with this plan — the baseline to port, not to design again):**

- `modules/ndopify-partner-central/src/main/html/v2/mandate/contract.html` — *Commission* on every mandate, `% du loyer total` / `% du prix`, its hint per type, the `8,33` rental render.
- `modules/ndopify-partner-central/src/main/html/v2/mandate.html` — the *Termes du contrat* section, rental commission row included, above *Vérification du propriétaire*.
- `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js` — `contractOf`, `commissionLabel`, `renderTerms` and the field's `validCommission` (prototype only).
- `modules/ndopify-partner-central/src/main/html/v2/assets/css/home.css` — the `10rem` percent-suffix room.
- `modules/ndopify-partner-central/src/main/html/v2/README.md` — the review table, journey, states and critique record.
- `modules/ndopify-esignature/src/main/html/sign.html` — the sample signed contract without a visit-fee line, its rental commission worded with its base.

## Global Constraints

- **Modules:** `modules/ndopify-dto` (released first), `modules/ndopify-server`, `modules/ndopify-partner-central`. `ndopify-web`, `ndopify-esignature` production code and `ndopify-web-core` are untouched (the prototype samples are already on the default branch with this plan).
- **API-1 / API-3:** `commissionRate` is retyped, not duplicated: the DTO carries one decimal rate whose meaning is documented per type; the JSON shape stays a number (a whole rate serialises as `5.0`).
- **API-5:** the DTO change is released and `<ndopify-dto.version>` bumped **before** the server and npc build against it — Task 1 is a gate for Tasks 2–8.
- **DATA-1 / DATA-3:** one new migration `V28_0`; never edit an existing one. It is expand-only: a new nullable `commission_rate_percent`, backfilled from `commission_rate`, no drop and no retype. The previous release (writing only `commission_rate`) keeps working during the rollout, and the new code reads `commission_rate_percent` else `commission_rate`.
- **DATA-6:** dropping the legacy `commission_rate` column and its read fallback is a separate, measured story — not this plan.
- **TEN-2:** the new column lives on the tenant-scoped `T_CONTRACT`; every read still goes through the tenant-filtered repository, and nothing reads contracts outside a tenant context.
- **SEC-1:** the rate is validated at the boundary — 1..20, two decimals at most — by one server object shared by the mandate and contract services, and mirrored by the page's rules.
- **DRY-1:** the bounds live once per module (`CommissionRates` on the server, `MandateRates` in npc, the latter documented as the server's mirror, as the current `MIN_COMMISSION`/`MAX_COMMISSION` pair already is).
- **DRY-4:** the shared contract change is a release, consumed after the bump — never a copied DTO.
- **KISS-1 / YAGNI-1:** no commission amount, no co-brokerage rate, no new field beyond the one rate, no new endpoint.
- **TDD-2:** every test asserts observable behaviour through the service, the endpoint or the rendered HTML — never a private helper.
- **DOC-3:** both modules' `CLAUDE.md` change in the same PR as the behaviour (AC 14).
- **WEB-1 / A11Y-5 / DS-5:** the send page is server-rendered and posts without JavaScript; one error under the field, every answer kept; the templates port the approved prototype rather than redesigning it.
- **PRIV-2:** no new personal data; the rate is contract data on an existing tenant-scoped row.
- **UI copy (French, exact):** suffix `% du prix` (sale) / `% du loyer total` (rental); hints *Du prix de vente final, due seulement si la vente se conclut grâce à vous. Réglée directement à vous.* / *Du loyer total sur la durée du bail signé, due seulement si le bail se conclut grâce à vous. Réglée directement à vous.*; field error *Indiquez un pourcentage de 1 à 20, avec deux décimales au plus.*; terms row `8,33 % du loyer total sur la durée du bail signé`; contract clause `{{commission}} du loyer total sur la durée du bail signé` / `{{commission}} du prix de vente`.
- **Visit-fee preservation:** the sentence *Aucun paiement n'est effectué via Ndopify.* belongs to the fee paragraph being removed. Keep it true: in `search.mjml`, `listing.mjml` and `listing_sale.mjml` the fee `<li>` is replaced by `<li>Aucun paiement n'est effectué via Ndopify.</li>`; `search_sale.mjml` already states it inside its commission clause, so nothing replaces its fee `<li>`.
- `mvn verify` green per module: `ndopify-server` needs MySQL (endpoint tests), `ndopify-partner-central` builds the asset bundle (needs network for `npm ci`).
- Commits are conventional and scoped (`feat(dto):`, `feat(server):`, `test(server):`, `feat(npc):`, `docs(server,npc):`), each with `Refs #424`.

## Review Focus

1. **One effective rate per send (content vs stored terms).** A legacy rental contract re-sent without a `commissionRate` must generate *8,33 % du loyer total…* **and** persist 8.33 — content and terms computed from one value. Pinned by Task 4's `request approval - a legacy rental re-sent without a rate states and stores the default`.
2. **The rollout window.** A row holding only the legacy `commission_rate` must read its rate through the fallback, and a row with only the new column must read it too. Pinned by Task 2's `get - a legacy contract reads its rate` and `get - a contract's decimal rate`.
3. **Formatting, not a raw decimal.** The contract and the page read `8,33` with the tenant's separator, and a whole rate still reads `5` (never `5,00` or `5.0`). Pinned by Task 5's `a whole rate keeps no decimals` and Task 7's `a sale's whole commission reads 5 %`.
4. **No orphan clause where the fee left.** No output of any of the four templates contains *Frais de visite*, and each still states *Aucun paiement n'est effectué via Ndopify.* Pinned by Task 5's `no contract states a visit fee` and `the no-payment sentence survives`.
5. **The field's error keeps the answers.** A wrong rate re-renders the page with one message under the field, `aria-invalid`, and the duration, fee and rate as typed. Pinned by Task 6's `a wrong rate keeps the answers`.
6. **A rental with no stored rate shows no row.** The mandate page must not print `0 %` or an empty commission for a legacy rental or a mandate without a contract. Pinned by Task 7's `no rate, no commission row`.
7. **Two sources for the default, deliberately.** The server's `rental-commission-rate` (8.33) and npc's `DEFAULT_RENTAL_COMMISSION` (8.33) are the same number in two modules, as the sale's 5 already is; a tenant override changes only what an API request omitting the rate receives. Documented in both `CLAUDE.md`s, not pinned by a test.

---

### Task 1: The DTO carries the commission as a decimal rate (gate for every other task)

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/contract/dto/Contract.kt:18-19`
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/contract/dto/CreateContractRequest.kt:18-19`
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/RequestMandateApprovalRequest.kt`
- Modify: `pom.xml:52` (`<ndopify-dto.version>`)

**Interfaces:**
- Produces: `Contract.commissionRate: Double?`, `CreateContractRequest.commissionRate: Double?`, `RequestMandateApprovalRequest.commissionRate: Double?` — the same property name, null meaning "no rate recorded" (a legacy rental, or a lease agreement).

- [ ] **Step 1: Retype the three fields**

In each of the three classes, replace `val commissionRate: Int? = null` with:

```kotlin
    // The success commission, in % of the base the contract states: the final sale price, or the lease's total rent
    // over its signed duration (1..20, two decimals at most). Null on a legacy rental row
    val commissionRate: Double? = null,
```

In `RequestMandateApprovalRequest`'s KDoc, replace *"and, for a sale mandate, its commission in % of the sale price"* with *"and its commission in % of the base the mandate states (the sale price, or the signed lease's total rent)"*; in `CreateContractRequest`, replace *"A sale contract's commission in % of the sale price (1..20); ignored by the other types"* with *"A mandate contract's commission in % of its base (1..20, two decimals at most); ignored by a LEASE_AGREEMENT"*.

- [ ] **Step 2: Build the DTO alone**

Run: `mvn -q -pl modules/ndopify-dto -am install -DskipTests`
Expected: BUILD SUCCESS (no consumer is compiled: `-pl` limits the build to the DTO and its parent).

- [ ] **Step 3: Open, merge and release the DTO change**

Commit `feat(dto): carry the mandate commission as a decimal rate` (`Refs #424`), open its PR and get it merged. Merging to `main` runs `ndopify-dto-main.yml`, which releases `ndopify-dto-<next>` and tags it.
Expected: the workflow run completes, and `git tag --list 'ndopify-dto-*'` on `origin/main` shows the new tag.

- [ ] **Step 4: Consume the released version on the story branch**

Rebase the story branch on `main`, then set `<ndopify-dto.version>` in `pom.xml` to the released version and commit `fix dependencies: ndopify-dto <version>`.

Run: `mvn -q -pl modules/ndopify-server -am -DskipTests compile`
Expected: BUILD SUCCESS — the released artefact resolves; no `-SNAPSHOT` remains in `pom.xml`.

---

### Task 2: The contract row keeps a decimal rate with a legacy fallback

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V28_0__contract-commission-rate-percent.sql`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/domain/ContractEntity.kt:39-40`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/mapper/ContractMapper.kt:26`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/endpoint/GetContractEndpointTest.kt`
- Test fixture: `modules/ndopify-server/src/test/resources/db/test/contract/GetContractEndpoint.sql`

**Interfaces:**
- Produces: `ContractEntity.commissionRatePercent: BigDecimal?` (the stored column), `ContractEntity.successCommissionRate: BigDecimal?` (the read value: the new column, else the legacy one), consumed by Task 3 (writes `commissionRatePercent`), Task 5 (formats `successCommissionRate`) and Task 4 (the re-send fallback).

- [ ] **Step 1: Write the migration**

```sql
ALTER TABLE T_CONTRACT
    ADD COLUMN commission_rate_percent DECIMAL(5,2) NULL;

UPDATE T_CONTRACT
    SET commission_rate_percent = commission_rate
    WHERE commission_rate IS NOT NULL;
```

- [ ] **Step 2: Write the failing endpoint tests**

In `GetContractEndpointTest.kt`, replace `get - a sale contract's commission` with:

```kotlin
    @Test
    fun `get - a sale contract's rate`() {
        val response = rest.getForEntity("/v1/contracts/c-2", GetContractResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(ContractType.SALE_SEARCH, response.body!!.contract.type)
        assertEquals(7.0, response.body!!.contract.commissionRate)
    }

    @Test
    fun `get - a legacy contract reads its rate`() {
        // c-5 is written by the previous release: the legacy commission_rate only
        val response = rest.getForEntity("/v1/contracts/c-5", GetContractResponse::class.java)

        assertEquals(7.0, response.body!!.contract.commissionRate)
    }

    @Test
    fun `get - a contract's decimal rate`() {
        // c-6 is a rental: the new column holds 8.33, the legacy one is null
        val response = rest.getForEntity("/v1/contracts/c-6", GetContractResponse::class.java)

        assertEquals(8.33, response.body!!.contract.commissionRate)
    }

    @Test
    fun `get - a rental without a rate has none`() {
        val response = rest.getForEntity("/v1/contracts/c-3", GetContractResponse::class.java)

        assertNull(response.body!!.contract.commissionRate)
    }
```

In `GetContractEndpoint.sql`, add the `commission_rate_percent` column to both `INSERT INTO T_CONTRACT` column lists, and add three rows: `c-5` (SEARCH, legacy `commission_rate = 7`, new column NULL), `c-6` (SEARCH, legacy NULL, `commission_rate_percent = 8.33`), `c-3` (SEARCH, both NULL).

- [ ] **Step 3: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=GetContractEndpointTest`
Expected: FAIL — `c-5`/`c-6` unknown (404), `commissionRate` is still an `Int?` (7.0 ≠ 7).

- [ ] **Step 4: Add the column to the entity and the fallback**

In `ContractEntity.kt`, keep the legacy field for reading and add the new one:

```kotlin
    // The legacy whole-percent column (V17_0): read only, V28_0 moves it to commissionRatePercent
    val commissionRate: Int? = null,

    // The success commission in % of the contract's base (the final sale price, or the signed lease's total rent), two
    // decimals at most; null on a legacy rental row. V28_0 backfills it from commissionRate
    val commissionRatePercent: BigDecimal? = null,
```

and, after the `@Version` field, the one read path:

```kotlin
    // A contract written before V28_0 carries only the legacy whole percentage: read it as the rate
    val successCommissionRate: BigDecimal?
        get() = commissionRatePercent ?: commissionRate?.toBigDecimal()
```

- [ ] **Step 5: Read it in the mapper**

In `ContractMapper.toContract`, replace `commissionRate = entity.commissionRate` with `commissionRate = entity.successCommissionRate?.toDouble()`.

- [ ] **Step 6: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=GetContractEndpointTest`
Expected: PASS — including the three fixture rows.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-server/src/main/resources/db/migration/common/V28_0__contract-commission-rate-percent.sql \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/domain/ContractEntity.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/mapper/ContractMapper.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/endpoint/GetContractEndpointTest.kt \
  modules/ndopify-server/src/test/resources/db/test/contract/GetContractEndpoint.sql
git commit -m "feat(server): store a contract's commission as a decimal rate" -m "Refs #424"
```

---

### Task 3: One rate rule for every mandate contract type

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/CommissionRates.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt:60-67,138-194,209-241,480-503`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/service/ContractServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/endpoint/CreateContractEndpointTest.kt`

**Interfaces:**
- Consumes: `ContractEntity.commissionRatePercent` (Task 2).
- Produces: `CommissionRates.of(rate: Double?): BigDecimal?` — validated (1..20, two decimals at most, else `BadRequestException` with `parameter.name = "commissionRate"`), converted with `BigDecimal.valueOf`; `null` stays `null`. Consumed by Task 4.

- [ ] **Step 1: Write the failing service tests**

In `ContractServiceTest.kt`, replace the four commission tests with:

```kotlin
    @Test
    fun `create - a rental keeps its decimal commission`() {
        val contract = service.create(request(ContractType.SEARCH, commissionRate = 8.33))

        assertEquals(BigDecimal("8.33"), contract.successCommissionRate)
    }

    @Test
    fun `create - a mandate contract needs a commission`() {
        for (type in listOf(ContractType.SEARCH, ContractType.SALE_SEARCH)) {
            val exception = assertFailsWith<BadRequestException> { service.create(request(type, commissionRate = null)) }

            assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, exception.error.code)
            assertEquals("commissionRate", exception.error.parameter?.name)
        }
    }

    @Test
    fun `create - an out-of-range commission is 400`() {
        for (rate in listOf(0.0, 21.0)) {
            assertEquals("commissionRate", assertFailsWith<BadRequestException> {
                service.create(request(ContractType.SALE_SEARCH, commissionRate = rate))
            }.error.parameter?.name)
        }
        verify(dao, never()).save(any())
    }

    @Test
    fun `create - more than two decimals is 400`() {
        assertEquals("commissionRate", assertFailsWith<BadRequestException> {
            service.create(request(ContractType.SEARCH, commissionRate = 8.333))
        }.error.parameter?.name)
    }

    @Test
    fun `create - a lease agreement ignores the commission`() {
        val contract = service.create(request(ContractType.LEASE_AGREEMENT, commissionRate = 7.0))

        assertNull(contract.successCommissionRate)
    }

    @Test
    fun `set terms - a rental's commission`() {
        doReturn(ContractEntity(id = "c-2", status = ContractStatus.DRAFT, type = ContractType.SEARCH))
            .whenever(dao).findByIdForUpdate("c-2")

        assertEquals(BigDecimal("8.33"), service.setTerms("c-2", commissionRate = 8.33).successCommissionRate)
    }

    @Test
    fun `set terms - an out-of-range or over-precise commission is 400`() {
        doReturn(ContractEntity(id = "c-1", status = ContractStatus.DRAFT, type = ContractType.SALE_LISTING))
            .whenever(dao).findByIdForUpdate("c-1")

        for (rate in listOf(0.0, 21.0, 8.333)) {
            assertEquals("commissionRate", assertFailsWith<BadRequestException> {
                service.setTerms("c-1", commissionRate = rate)
            }.error.parameter?.name)
        }
    }
```

(Keep the duration/fee tests untouched; the `request(type, commissionRate)` helper's parameter becomes `Double?`.)

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=ContractServiceTest`
Expected: FAIL to compile — `commissionRate` is `Int?` in the helper, `successCommissionRate` is unknown to the compiler.

- [ ] **Step 3: Write `CommissionRates`**

```kotlin
package com.wutsi.ndopify.contract.server.service

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import java.math.BigDecimal

/**
 * The success commission every mandate contract states: 1..20 % of the contract's base with two decimals at most, as
 * stored in T_CONTRACT (DECIMAL(5,2)). The mandate service hands over the type default when a request omits it; a
 * LEASE_AGREEMENT has none.
 */
object CommissionRates {
    val MIN: BigDecimal = BigDecimal("1")
    val MAX: BigDecimal = BigDecimal("20")
    const val MAX_SCALE = 2

    /** The rate as stored, or null; 400 HTTP_INVALID_PARAMETER on `commissionRate` when out of range or too precise. */
    fun of(rate: Double?): BigDecimal? = rate?.let { value ->
        val decimal = BigDecimal.valueOf(value)
        if (decimal < MIN || decimal > MAX || decimal.scale() > MAX_SCALE) throw invalid(value)
        decimal
    }

    private fun invalid(value: Double) = BadRequestException(
        Error(
            code = ErrorCode.HTTP_INVALID_PARAMETER,
            parameter = Parameter(name = "commissionRate", type = ParameterType.PARAMETER_TYPE_PAYLOAD),
        ),
    )
}
```

- [ ] **Step 4: Apply it in `ContractService`**

- Delete `SALE_TYPES`, `MIN_COMMISSION`, `MAX_COMMISSION`; add `private val MANDATE_TYPES = setOf(ContractType.SEARCH, ContractType.LISTING, ContractType.SALE_SEARCH, ContractType.SALE_LISTING)`.
- `create`: `val commissionRate = normalizeCommission(request.type, request.commissionRate)` stays, with

```kotlin
    // A mandate contract states its rate; a lease agreement has none (a rate sent with it is validated, then dropped)
    private fun normalizeCommission(type: ContractType, commissionRate: Double?): BigDecimal? {
        val rate = CommissionRates.of(commissionRate)
        return if (type in MANDATE_TYPES) rate ?: throw invalidParameter("commissionRate", "null") else null
    }
```

  and `ContractEntity(..., commissionRatePercent = commissionRate)`.
- `setTerms(..., commissionRate: Double? = null)`: drop the `SALE_TYPES` condition; when the rate is non-null, `normalizeCommission(contract.type, commissionRate)` (400 on a bad value, null for a `LEASE_AGREEMENT`) and store it in `commissionRatePercent`.
- Update the KDoc lines that say "a sale contract's commission is 1..20 % of the sale price (a rental ignores it)" to "every mandate contract's commission is 1..20 % of its base, two decimals at most; a lease agreement has none".

- [ ] **Step 5: Update the create endpoint test**

In `CreateContractEndpointTest.kt`: `create - stores a sale's commission` → assert 8.33 on a SEARCH contract (rename `create - stores a rental's decimal commission`); `create - a sale needs a commission` → `create - a mandate contract needs a commission` (loop over SEARCH and SALE_SEARCH, 400 `HTTP_INVALID_PARAMETER`); `create - a rental ignores the commission` → `create - a lease agreement ignores the commission`.

- [ ] **Step 6: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='ContractServiceTest,CreateContractEndpointTest'`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/CommissionRates.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/service/ContractServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/endpoint/CreateContractEndpointTest.kt
git commit -m "feat(server): validate one commission rate for every mandate contract" -m "Refs #424"
```

---

### Task 4: A rental mandate defaults and stores its rate

**Files:**
- Modify: `modules/ndopify-server/src/main/resources/application.yml:353-356`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt:86-92,475-494,687-720,746-791`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/RequestMandateApprovalEndpointTest.kt`

**Interfaces:**
- Consumes: `CommissionRates.of(Double?)` (Task 3), `ContractEntity.successCommissionRate` (Task 2).
- Produces: the contract a send generates and stores always carries a rate — sale `saleCommissionRate`, rental `rentalCommissionRate`, else the request's, else the contract's own.

- [ ] **Step 1: Write the failing endpoint tests**

In `RequestMandateApprovalEndpointTest.kt`, update/replace the commission tests:

```kotlin
    @Test
    fun `request approval - a sale search gets the default commission`() {
        val response = rest.postForEntity("/v1/mandates/6/request-approval", null, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val captured = argumentCaptor<CreateContractRequest>()
        verify(contractService).create(captured.capture())
        assertEquals(5.0, captured.firstValue.commissionRate) // ndopify.mandate.contract.sale-commission-rate
    }

    @Test
    fun `request approval - a rental keeps the rate it is sent`() {
        val response = rest.postForEntity(
            "/v1/mandates/1/request-approval",
            RequestMandateApprovalRequest(commissionRate = 7.5),
            Any::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        val captured = argumentCaptor<CreateContractRequest>()
        verify(contractService).create(captured.capture())
        assertEquals(ContractType.SEARCH, captured.firstValue.type)
        assertEquals(7.5, captured.firstValue.commissionRate)
        verify(contractService).setTerms("c-1", null, null, 7.5)
    }

    @Test
    fun `request approval - a rental without a rate gets the default`() {
        val response = rest.postForEntity("/v1/mandates/1/request-approval", null, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val captured = argumentCaptor<CreateContractRequest>()
        verify(contractService).create(captured.capture())
        assertEquals(8.33, captured.firstValue.commissionRate) // ndopify.mandate.contract.rental-commission-rate
    }

    @Test
    fun `request approval - a legacy rental re-sent without a rate states and stores the default`() {
        // c-1 already exists (no rate, written by the previous release): the request omits the rate
        val response = rest.postForEntity("/v1/mandates/1/request-approval", null, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val generated = argumentCaptor<ContractEntity>()
        verify(contractGenerator).generate(any(), generated.capture())
        assertEquals(BigDecimal("8.33"), generated.firstValue.commissionRatePercent)
        verify(contractService).setTerms("c-1", null, null, 8.33)
    }

    @Test
    fun `request approval - an out-of-range or over-precise commission is 400`() {
        for (rate in listOf(0.0, 21.0, 8.333)) {
            val response = rest.postForEntity(
                "/v1/mandates/6/request-approval",
                RequestMandateApprovalRequest(commissionRate = rate),
                ErrorResponse::class.java,
            )

            assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
            assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body!!.error.code)
            assertEquals("commissionRate", response.body!!.error.parameter?.name)
        }
        verify(contractService, never()).create(any())
    }
```

Also update the existing duration/fee test's `verify(contractService).setTerms("c-4", 3, Money(5000, "XAF"), null)` to the effective rate of that fixture's mandate (a sale → `5.0` if the request omits it; state the fixture's listing type in the assertion comment). The mocked `contractService.findById`/`findByIdForUpdate` must return `ContractEntity(id = "c-…", type = …)` with `commissionRatePercent = null` unless a test needs a legacy rate.

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=RequestMandateApprovalEndpointTest`
Expected: FAIL — a rental is still sent `null`, and `setTerms` receives `7.5` only on the sale path.

- [ ] **Step 3: Add the rental property**

In `application.yml`, under `ndopify.mandate.contract`:

```yaml
        contract:
            duration-months: 6             # A mandate's contract is valid for 6 months from its signature
            sale-commission-rate: 5        # A sale mandate's success commission, in % of the final sale price
            rental-commission-rate: 8.33   # A rental mandate's success commission, in % of the signed lease's total rent
```

- [ ] **Step 4: Wire the service**

In `MandateService`, replace the `saleCommissionRate: Int` property with:

```kotlin
    // The rate a contract gets when the request omits it, like the duration's default
    @param:Value("\${ndopify.mandate.contract.sale-commission-rate}") private val saleCommissionRate: Double,
    @param:Value("\${ndopify.mandate.contract.rental-commission-rate}") private val rentalCommissionRate: Double,
```

`requestApproval`'s pre-check becomes `CommissionRates.of(request?.commissionRate)` (validates, discards). `createContract` sends `commissionRate = request?.commissionRate ?: defaultCommission(mandate)`. Replace the `withTerms` extension with:

```kotlin
    /** The one rate this send states: the request's, else the contract's own, else the type's default. */
    private fun commissionRate(mandate: MandateEntity, contract: ContractEntity, request: RequestMandateApprovalRequest?): BigDecimal =
        CommissionRates.of(request?.commissionRate)
            ?: contract.successCommissionRate
            ?: CommissionRates.of(defaultCommission(mandate))!!

    /** A sale mandate's contract is a percentage of the final sale price; a rental's, of the signed lease's total rent. */
    private fun defaultCommission(mandate: MandateEntity): Double =
        if (mandate.listingType == ListingType.SALE) saleCommissionRate else rentalCommissionRate

    /** The contract with the terms being sent, without persisting them: step 2 generates their content, step 3 saves. */
    private fun ContractEntity.withTerms(mandate: MandateEntity, request: RequestMandateApprovalRequest?) =
        copy(
            durationMonths = request?.durationMonths ?: durationMonths,
            visitFeeAmount = request?.visitFee?.amount ?: visitFeeAmount,
            commissionRatePercent = commissionRate(mandate, this, request),
        )
```

In `requestApproval`, step 2 passes `mandate` to `withTerms(mandate, request)`. In `completeApproval`, keep the locked contract (`val contract = contractService.findByIdForUpdate(contractId)`) and call `contractService.setTerms(contractId, request?.durationMonths, request?.visitFee, commissionRate(mandate, contract, request).toDouble())` — the **same** value the content was generated from. Update the KDoc of `requestApproval` (lines 460-461) so it says a rental states its rate instead of storing none.

- [ ] **Step 5: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=RequestMandateApprovalEndpointTest`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/resources/application.yml \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/RequestMandateApprovalEndpointTest.kt
git commit -m "feat(server): store a rental mandate's commission rate" -m "Refs #424"
```

---

### Task 5: The contract states the rate of its base, and no visit fee

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatter.kt:62-70`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractGenerator.kt:147-165`
- Modify: `modules/ndopify-server/src/main/resources/mandate/contract/search.mjml:5,225-227,229-230`
- Modify: `modules/ndopify-server/src/main/resources/mandate/contract/listing.mjml:6,245-247,249-250`
- Modify: `modules/ndopify-server/src/main/resources/mandate/contract/search_sale.mjml:5,205-207`
- Modify: `modules/ndopify-server/src/main/resources/mandate/contract/listing_sale.mjml:7,227-229`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatterTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractGeneratorTest.kt`

**Interfaces:**
- Consumes: `ContractEntity.successCommissionRate` (Task 2).
- Produces: `TenantFormatter.rate(value: BigDecimal): String` — the rate with the tenant's decimal separator, two decimals at most, trailing zeros dropped.

- [ ] **Step 1: Write the failing formatter test**

In `TenantFormatterTest.kt`:

```kotlin
    @Test
    fun `a rate reads with the tenant's decimal separator, no trailing zeros`() {
        val formatter = TenantFormatter(tenant)

        assertEquals("8,33", formatter.rate(BigDecimal("8.33")))
        assertEquals("5", formatter.rate(BigDecimal("5")))
        assertEquals("8,5", formatter.rate(BigDecimal("8.5")))
        assertEquals("20", formatter.rate(BigDecimal("20")))
        assertEquals("8.33", TenantFormatter(tenant.copy(locales = listOf("en-CM"))).rate(BigDecimal("8.33")))
    }
```

- [ ] **Step 2: Write the failing generator tests**

In `MandateContractGeneratorTest.kt`, delete `search - states the visit fee and who receives it`, `search - no visit fee` and `listing - the visitors pay the fee, not the owner`, and add:

```kotlin
    @Test
    fun `a rental contract states the commission of the signed lease`() {
        for (mandate in listOf(search, listing)) {
            val html = generator.generate(mandate, contract.copy(commissionRatePercent = BigDecimal("8.33")))

            assertTrue(html.contains("8,33 % du loyer total sur la durée du bail signé"), html)
            assertFalse(html.contains("1 mois de loyer"), html)
            assertFalse(html.contains("1 mois du loyer stipulé dans le bail"), html)
        }
    }

    @Test
    fun `no contract states a visit fee`() {
        // The four templates: a rental SEARCH / LISTING and a sale SEARCH / LISTING mandate
        val contracts = listOf(
            search to contract.copy(visitFeeAmount = 5000, visitFeeCurrency = "XAF"),
            listing to contract.copy(visitFeeAmount = 5000, visitFeeCurrency = "XAF"),
            saleSearch to contract.copy(commissionRatePercent = BigDecimal("7")),
            saleListing to contract.copy(commissionRatePercent = BigDecimal("7")),
        )

        for ((mandate, contract) in contracts) {
            val html = generator.generate(mandate, contract)

            assertFalse(html.contains("Frais de visite"), html)
            assertTrue(html.contains("Aucun paiement n'est effectué via Ndopify."), html)
        }
    }

    @Test
    fun `a whole rate keeps no decimals`() {
        val html = generator.generate(saleListing, contract.copy(commissionRatePercent = BigDecimal("5")))

        assertTrue(html.contains("5 % du prix de vente"), html)
        assertFalse(html.contains("5,00 %"), html)
    }
```

Reuse the file's existing `search` / `listing` / `saleSearch` / `saleListing` fixtures (create the two sale ones if the file only has `mandate`/`listing`/`building`: a SEARCH and a LISTING mandate whose `listingType = ListingType.SALE`). Update the existing sale commission tests to `commissionRatePercent = BigDecimal("5")` / `BigDecimal("7")` and their expected strings to `5 %` / `7 % du prix de vente`.

- [ ] **Step 3: Run them to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='TenantFormatterTest,MandateContractGeneratorTest'`
Expected: FAIL — `rate` is unknown, the rental contract still says *1 mois de loyer*, and the templates still print the fee.

- [ ] **Step 4: Add `TenantFormatter.rate`**

After `money`:

```kotlin
    /**
     * A percentage with at most two decimals, dropping trailing zeros ("8,33", "5"), in the tenant's locale: a contract's
     * commission rate is contract text, never a computed amount.
     */
    fun rate(value: BigDecimal): String =
        DecimalFormat("0.##", DecimalFormatSymbols.getInstance(locale)).format(value)
```

- [ ] **Step 5: Feed the generator and drop the fee variables**

In `MandateContractGenerator.context`, replace the commission line with:

```kotlin
            // "5 %" / "8,33 %": the templates name the base it applies to, a rate and never an amount
            "commission" to contract.successCommissionRate
                ?.takeIf { rate -> rate > BigDecimal.ZERO }
                ?.let { rate -> "${formatter.rate(rate)} %" },
```

and delete the `"visit_fee"` and `"has_visit_fee"` entries (no template references them after Step 6).

- [ ] **Step 6: Rewrite the four templates**

In `search.mjml` and `listing.mjml`, replace the fee `<li>` block (lines 225-227 / 245-247) with:

```html
                        <li>
                            Aucun paiement n'est effectué via Ndopify.
                        </li>
```

and the commission `<li>` with:

- `search.mjml`: `<b>Commission de succès</b> : {{commission}} du loyer total sur la durée du bail signé, exigible uniquement à la signature effective du contrat de bail trouvé par l'intermédiaire du Mandataire.`
- `listing.mjml`: `<b>Commission de succès</b> : {{commission}} du loyer total sur la durée du bail signé, exigible uniquement à la signature effective du contrat de bail avec un locataire présenté par le Mandataire.`

In `search_sale.mjml` and `listing_sale.mjml`, delete the fee `<li>` block only (lines 205-207 / 227-229); their commission clauses stay as they are. In all four, drop `visit_fee, has_visit_fee` from the `- contract:` comment at the top.

- [ ] **Step 7: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='TenantFormatterTest,MandateContractGeneratorTest'`
Expected: PASS.

- [ ] **Step 8: Update the server docs**

In `modules/ndopify-server/CLAUDE.md`:
- the `request-approval` paragraph (line 414): *a sale's `commissionRate` 1..20* → *a `commissionRate` of 1..20 % with two decimals at most, whatever the mandate's type*;
- the contract paragraph (lines 498-503): replace the *a sale contract's success commission … a rental and a legacy …* sentences with the new rule — `commission_rate_percent` (`V28_0`, `DECIMAL(5,2)`, read as `successCommissionRate` with the legacy `commission_rate` as fallback; the legacy column and its fallback go with their own story), required for the four mandate types, null for a `LEASE_AGREEMENT`, default 5 for a sale and 8.33 for a rental, the generator wording the rental's base and no template stating the visit fee (which stays on the contract row and the mandate page).

- [ ] **Step 9: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatter.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractGenerator.kt \
  modules/ndopify-server/src/main/resources/mandate/contract/ modules/ndopify-server/CLAUDE.md \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatterTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractGeneratorTest.kt
git commit -m "feat(server): word a rental's commission and drop the contract's visit fee" -m "Refs #424"
```

---

### Task 6: The send page asks for every mandate's rate

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateRates.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractRules.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractController.kt:55-120`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate/contract.html:4-15,30-62`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateRatesTest.kt` (new)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractRulesTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractTemplateTest.kt`

**Interfaces:**
- Consumes: `Contract.commissionRate: Double?` (Task 1), the approved prototype above.
- Produces: `MandateRates.parse(value: String): Double?`, `MandateRates.format(rate: Double, separator: String): String`; `MandateContractRules.DEFAULT_SALE_COMMISSION = 5.0`, `DEFAULT_RENTAL_COMMISSION = 8.33`, `prefill(contract: Contract?, separator: String, sale: Boolean): MandateContractForm`, `errors(form, currentDuration, sale)`, `request(form, currency, sale)`. Task 7 consumes `MandateRates.format`.

- [ ] **Step 1: Write the failing `MandateRates` test**

```kotlin
class MandateRatesTest {
    @Test
    fun `parse accepts a comma or a dot, two decimals at most`() {
        assertEquals(8.33, MandateRates.parse("8,33"))
        assertEquals(8.33, MandateRates.parse("8.33"))
        assertEquals(8.0, MandateRates.parse("8"))
        assertEquals(20.0, MandateRates.parse("20"))
    }

    @Test
    fun `parse refuses a blank, an out-of-range or an over-precise rate`() {
        for (value in listOf("", "0", "21", "8,333", "abc", "1,2,3")) {
            assertNull(MandateRates.parse(value), value)
        }
    }

    @Test
    fun `format uses the tenant separator and drops trailing zeros`() {
        assertEquals("8,33", MandateRates.format(8.33, ","))
        assertEquals("5", MandateRates.format(5.0, ","))
        assertEquals("8.33", MandateRates.format(8.33, "."))
    }
}
```

- [ ] **Step 2: Write the failing rules/controller/template tests**

`MandateContractRulesTest`: `prefill - a rental opens on the rental default` (`prefill(null, ",")` → `commissionRate == "8,33"`), `prefill - a sale opens on the sale default` (→ `"5"`), `prefill - a contract's decimal rate` (a `Contract(commissionRate = 10.0)` → `"10"`), `errors - the rate is checked whatever the mandate's type` (blank/0/21/8,333 → the exact message, `sale` no longer a parameter), `request - the rate is sent for a rental too` (`request(form, "XAF").commissionRate == 8.33`).

`MandateContractControllerTest`: `the send page of a rental shows the 8,33 default`, `a rental sends its rate` (captor on `requestApproval` asserts `8.33`; a rental mandate whose contract states 10 sends `10.0`), `a wrong rate keeps the answers` (POST `commissionRate = "8,333"` → view `mandate/contract`, `result.modelAndView!!.model["errors"]` carries `commissionRate`, `form.durationMonths` / `form.visitFee` unchanged), and delete `a rental ignores a commission`; `the send page of a sale shows the commission pre-filled` and `a sale without a commission is a field error` stay, the first now asserting the sale's `% du prix`.

`MandateContractTemplateTest`: replace `a rental has no commission field` with `a rental asks for its commission` — the page selects `#commissionRate` with `value="8,33"`, the suffix `% du loyer total`, the hint naming the signed lease, `required` and no `disabled`; `a sale asks for its commission` asserts `% du prix` and the sale hint; `a sale's commission error shows under its field` stays and is joined by the rental case.

- [ ] **Step 3: Run them to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='MandateRatesTest,MandateContractRulesTest,MandateContractControllerTest,MandateContractTemplateTest'`
Expected: FAIL — `MandateRates` does not exist; the rental page has no field.

- [ ] **Step 4: Write `MandateRates`**

```kotlin
package com.wutsi.ndopify.npc.ui.mandate

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * The commission rate's text form on the contract page: a percentage of the base the mandate states, 1..20 with two
 * decimals at most, typed with a comma or a dot. Mirrors ndopify-server's `CommissionRates` (its bounds included) and
 * the server re-checks every value.
 */
object MandateRates {
    const val MIN = 1.0
    const val MAX = 20.0
    private const val MAX_SCALE = 2

    /** The rate as typed, or null for anything that isn't 1..20 with two decimals at most. */
    fun parse(value: String): Double? =
        value.trim().replace(" ", "").replace("\u00A0", "").replace("\u202F", "")
            .replace(',', '.')
            .toBigDecimalOrNull()
            ?.takeIf { it.scale() <= MAX_SCALE && it >= BigDecimal.valueOf(MIN) && it <= BigDecimal.valueOf(MAX) }
            ?.toDouble()

    /** "8,33" / "5": the tenant's decimal separator, two decimals at most, trailing zeros dropped. */
    fun format(rate: Double, separator: String): String =
        DecimalFormat("0.##", DecimalFormatSymbols(Locale.ROOT).apply { decimalSeparator = separator[0] })
            .format(BigDecimal.valueOf(rate).setScale(MAX_SCALE, RoundingMode.HALF_UP))
}
```

- [ ] **Step 5: Apply it in the rules, the controller and the template**

`MandateContractRules`: replace `DEFAULT_COMMISSION` with `DEFAULT_SALE_COMMISSION = 5.0` / `DEFAULT_RENTAL_COMMISSION = 8.33`; `prefill(contract, separator)` returns `default(contract, sale)` formatted by `MandateRates.format(rate, separator)` with `rate = contract?.commissionRate?.takeIf { it > 0 } ?: (if (sale) DEFAULT_SALE_COMMISSION else DEFAULT_RENTAL_COMMISSION)` (the rules take `sale: Boolean` in `prefill`, `errors` and `request` — the page always knows the mandate's type); `errors` checks `MandateRates.parse(form.commissionRate) == null` with the message *Indiquez un pourcentage de 1 à 20, avec deux décimales au plus.*; `request` always sets `commissionRate = MandateRates.parse(form.commissionRate)`. Update the object's KDoc (a rental states its rate too).

`MandateContractController`: build one `TenantFormatter(tenantContext.getTenant())` in `show` and `send`; `prefill(contract, formatter.decimalSeparator(), sale)`; `errors(form, currentDuration, sale)` and `request(form, currency, sale)` keep their `sale` argument. No other change to the outcomes.

`templates/mandate/contract.html`: drop `th:if="${sale}"` on the commission field; `inputmode="decimal"`; the suffix `<span aria-hidden="true" class="input-unit__suffix" th:text="${sale} ? '% du prix' : '% du loyer total'">% du loyer total</span>`; two hints with `th:if="${sale}"` / `th:unless="${sale}"` carrying the exact copy from Global Constraints; update the file's comment (lines 4-15) to say every mandate states its rate and no script is needed.

- [ ] **Step 6: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='MandateRatesTest,MandateContractRulesTest,MandateContractControllerTest,MandateContractTemplateTest'`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateRates.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractRules.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractController.kt \
  modules/ndopify-partner-central/src/main/resources/templates/mandate/contract.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/
git commit -m "feat(npc): ask for the commission on every mandate" -m "Refs #424"
```

---

### Task 7: The mandate page words a rental's commission

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt:142-147`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html:504-508`
- Modify: `modules/ndopify-partner-central/CLAUDE.md:315-330`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`
- Test fixture: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCardsTest.kt:58-63`

**Interfaces:**
- Consumes: `MandateRates.format` (Task 6), `Contract.commissionRate: Double?` (Task 1).
- Produces: `MandateView.commission: String?` — `8,33 % du loyer total sur la durée du bail signé` or `7 % du prix de vente`, null without a rate.

- [ ] **Step 1: Write the failing view/template tests**

`MandateViewsTest`: replace `a rental has no commission row` with

```kotlin
    @Test
    fun `a rental contract shows its commission`() {
        val view = views.of(mandate = PENDING, customer = CUSTOMER, contract = CONTRACT.copy(commissionRate = 8.33))

        assertEquals("8,33 % du loyer total sur la durée du bail signé", view.commission)
    }

    @Test
    fun `a sale's whole commission reads 5 %`() {
        val view = views.of(
            mandate = PENDING.copy(listingType = ListingType.SALE),
            customer = CUSTOMER,
            contract = CONTRACT.copy(commissionRate = 5.0),
        )

        assertEquals("5 % du prix de vente", view.commission)
    }

    @Test
    fun `no rate, no commission row`() {
        val view = views.of(mandate = PENDING, customer = CUSTOMER, contract = CONTRACT.copy(commissionRate = null))

        assertNull(view.commission)
    }
```

`MandateTemplateTest`: replace `a rental's terms have no commission` with `a rental's terms show its commission` — the terms block's rows read `["Durée", "Commission", "Frais de visite"]` and the commission value is `8,33 % du loyer total sur la durée du bail signé`; keep `a sale's terms show its commission` (now `7 % du prix de vente` with `commissionRate = 7.0`).

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='MandateViewsTest,MandateTemplateTest'`
Expected: FAIL — the rental's `commission` is null and the row is absent.

- [ ] **Step 3: Word it in the view**

In `MandateViews.of`, replace the `commission` block with:

```kotlin
            commission = contract?.commissionRate
                ?.takeIf { it > 0 }
                ?.let { rate ->
                    MandateRates.format(rate, formatter.decimalSeparator()) + " % " +
                        if (sale) "du prix de vente" else "du loyer total sur la durée du bail signé"
                },
```

and update the template's comment at `templates/mandate.html:504` (a sale *and* a rental state their commission; a rental's is of the signed lease's total rent).

- [ ] **Step 4: Update the fixtures and the module docs**

`MandateCardsTest.CONTRACT` gains `commissionRate = 7.0` where a test expects a rate (and every other `Contract(commissionRate = 7)` becomes `7.0`). In `modules/ndopify-partner-central/CLAUDE.md`, the send-page sentence (lines 317-323: *a sale's Commission (1–20 % of the sale price, default 5; the field renders only for a `SALE` mandate)*) becomes every mandate's commission (1–20 % with two decimals, default 5 for a sale and 8,33 for a rental, suffix and hint per type), and the terms sentence (line 324: *a sale's commission (`7 % du prix de vente`)*) becomes a commission row worded for the mandate's type (`8,33 % du loyer total sur la durée du bail signé` on a rental).

- [ ] **Step 5: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='MandateViewsTest,MandateTemplateTest'`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt \
  modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/CLAUDE.md \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/
git commit -m "feat(npc): show a rental mandate's commission on its page" -m "Refs #424"
```

---

### Task 8: Both modules verify green

**Files:** none (verification only).

- [ ] **Step 1: Server**

Run: `cd modules/ndopify-server && mvn verify`
Expected: BUILD SUCCESS — ktlint, the endpoint tests against MySQL (Flyway applies `V28_0`), the generator tests, JaCoCo.

- [ ] **Step 2: Partner Central**

Run: `cd modules/ndopify-partner-central && mvn verify`
Expected: BUILD SUCCESS — the asset bundle builds, the unit/template tests and `page-scripts.test.mjs` pass; no page script error on `mandate` / `mandate-contract`.

- [ ] **Step 3: Walk the acceptance criteria on the branch**

Start `mvn spring-boot:run` in `modules/ndopify-partner-central` (port 8081, with `ndopify-server` seeded): open a rental mandate's `GET /mandates/{id}/contract` (8,33, `% du loyer total`), submit `8.33`, then open `GET /mandates/{id}` and read the *Termes du contrat* row; open a sale's contract page at 7 (`% du prix`); submit `8,333` and check the one error with the answers kept. Check a sent contract's HTML (`contentUrl`) states no *Frais de visite* and reads `8,33 % du loyer total sur la durée du bail signé`.
Expected: each acceptance criterion 1–13 of the story holds.

- [ ] **Step 4: Confirm the migration is expand-only**

Run: `git diff origin/main -- modules/ndopify-server/src/main/resources/db/migration/`
Expected: one added file `V28_0__contract-commission-rate-percent.sql`, no modified one, no `DROP`/`MODIFY`.

---

## Self-Review

- **Spec coverage:** AC 1–4 → Task 6; AC 5 → Tasks 3–4; AC 6–7, 9 → Task 5; AC 8 → Task 7; AC 10–11 → Task 2; AC 12 → Task 5; AC 13 → the approved prototype (already on the default branch); AC 14 → Tasks 5 and 7 (docs), with the DTO's own comments in Task 1.
- **Types:** `Double?` in the DTO and the services' boundary; `BigDecimal?` in `T_CONTRACT`, the entity, `successCommissionRate` and `TenantFormatter.rate`; `MandateRates` uses `Double` on the page, matching the DTO.
- **Names used across tasks:** `CommissionRates.of`, `ContractEntity.commissionRatePercent`, `ContractEntity.successCommissionRate`, `TenantFormatter.rate`, `MandateRates.parse`, `MandateRates.format`, `MandateContractRules.DEFAULT_SALE_COMMISSION` / `DEFAULT_RENTAL_COMMISSION` — consistent between the tasks that produce and consume them.
- **Deliberate breaking change:** a rental contract created through `POST /v1/contracts` without a `commissionRate` now answers 400 (as a sale already did); `MandateService` always supplies one. Recorded here rather than hidden.
