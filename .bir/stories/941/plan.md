# Each closed mandate's Agent receives a closure e-mail with their Earned commission: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**PRD:** PRD-009
**Story:** [#941](https://github.com/wutsi/ndopify-mono/issues/941) (`UI: yes`)
**Base:** ea2608c419347ee598f3093a740a3d7022a0579b
**Builds on:** #940 ([its plan](../940/plan.md))
**Builds on:** #934 ([its plan](../934/plan.md))
**Prototype (approved):** reused from PRD-009 — [`.bir/prd/009-closing-commission-email/prototype/server/mail/closure-agent-sale.html`](../../prd/009-closing-commission-email/prototype/server/mail/closure-agent-sale.html) (the sale closure e-mail: Buyer's agent, listing Agent, same-Agent close, co-brokered, no rate stated, mobile) and [`.bir/prd/009-closing-commission-email/prototype/server/mail/closure-agent-rental.html`](../../prd/009-closing-commission-email/prototype/server/mail/closure-agent-rental.html) (the rental closure e-mail: the same states); delta: none

**Stands on:** merged #520 (the one close path: `OfferCloseService.close` → `MandateService.closeOnOffer`, which publishes one `MandateClosedEvent` per closed mandate), #941's sibling plans #940 (the one commission rounding rule) and #942/#943 (the later readers of the record), #424/#257 (a mandate contract's Commission rate and base), #445 (a rental's lease term), #525 (a listing mandate's co-brokerage rate) and the mail baseline `docs/prototype/server/mail/`. From #934 this plan needs only its `clean.sql` cleanup line (`DELETE FROM T_LEASE_AGREEMENT;`): it keeps that line when adding its own, and takes the next free migration version (the profile's `conflicts.ordered` renumbers a later one).

**Goal:** At the closing of an accepted Offer, each closed mandate whose contract states a Commission rate records its agent's Earned commission from the Deal's frozen facts — the contract's rate on the accepted Offer's base (the final sale price, or on a rental its rent × the lease term), rounded half-up to the nearest 1 000 units of the currency with a positive amount never below 1 000 — with the listing mandate's Co-brokerage share when two agents shared the Deal; a mandate whose contract states no rate records none, nothing is recorded on a cancellation or a fall-through, and a recorded row is never updated. After the closing commits, each closed mandate's Agent receives one short e-mail in the approved prototype's copy confirming the closure — the property, the price or the rent and lease term, the closing date, their own Commission, and only on a co-brokered Deal the co-brokerage percentage, the share received or owed and the net Commission — with one *Voir le mandat* button to the closed mandate; a same-Agent close shows no co-brokerage line, a mandate with no rate gets the closure and the no-rate line, only the recipient's own figures appear, no Customer is e-mailed, and a failed send is logged and never retried.

**Architecture:** `ndopify-server`. The mandate domain owns the closing record: new `EarnedCommissionEntity` (`T_EARNED_COMMISSION`, one insert-only row per closed mandate with a rate), `EarnedCommissionRepository.findByMandateId`, and `EarnedCommissionRecorder`, which computes both mandates' rows from the accepted Offer's price, lease term and currency, each mandate's contract rate (`ContractService.findByIdOrNull(...).successCommissionRate`) and the listing mandate's co-brokerage rate, calling #940's `CommissionAmounts.commission` / `CommissionAmounts.share` and `CoBrokerageEstimates.base`. `OfferCloseService.close` calls the recorder inside its closing transaction, after `MandateService.closeOnOffer` returns the two closed mandates. The offer domain owns the closure e-mail (the mandate domain may not depend on listing or offer, `DomainDependencyTest`): `MandateClosureEventListener` is an `@Async @TransactionalEventListener(AFTER_COMMIT)` on the existing `MandateClosedEvent`, like `VisitMandateEventListener`; `MandateClosureMailService` loads the CLOSED mandate, its Offer, its Listing, its Agent and its recorded Earned commission, and hands them to `MandateClosureMailet`, which renders `ndopify-mail`'s new `/mail/mandate/closure.mjml` in the tenant's formats and mails the agent — always by e-mail, never Telegram. `docs/prototype/server/mail/` gains the two approved closure e-mail pages. No `ndopify-dto`, `ndopify-partner-central`, `ndopify-sandbox`, `ndopify-web`, `ndopify-esignature`, `ndopify-web-core` or `ndopify-cli` change, no endpoint, DTO field or configuration key is added.

**Tech Stack:** Kotlin, Spring Boot, JPA/Flyway, MJML/Mustache templates via `ndopify-mail`, `TenantFormatter`; `kotlin.test`, `mockito-kotlin`, GreenMail, jsoup; Maven.

**Spec:** the enriched body of story #941 (AC1–AC5, *Decisions*, *Dependencies, risks and assumptions*, *Out of scope*) and the approved PRD-009 prototype `.bir/prd/009-closing-commission-email/prototype/server/mail/closure-agent-sale.html` and `closure-agent-rental.html`. Paths below are relative to the repository root.

## File Structure

| File | Change |
| --- | --- |
| `modules/ndopify-server/src/main/resources/db/migration/common/V<next>_0__earned-commission.sql` | New migration (`<next>` is the next free version when implemented — highest existing `V<N>_0` plus one, today `V64_0`; profile `conflicts.ordered`): `T_EARNED_COMMISSION` and its agent/closing-date index |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/EarnedCommissionEntity.kt` | New: the frozen closing record of one closed mandate with a rate |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/EarnedCommissionRepository.kt` | New: `findByMandateId` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/EarnedCommissionRecorder.kt` | New: computes and saves each closed mandate's record from the Deal's facts, using #940's `CommissionAmounts` and `CoBrokerageEstimates.base` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferCloseService.kt` | Call the recorder in the closing transaction with the Offer's price, lease term and currency and the closed mandates; KDoc |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/MandateClosureEventListener.kt` | New: `@Async @TransactionalEventListener(AFTER_COMMIT)` on `MandateClosedEvent` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/MandateClosureMailService.kt` | New: resolves the closed mandate, its Offer, Listing, Agent and recorded Earned commission; calls the mailet |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/MandateClosureMailet.kt` | New: the closure e-mail, always by e-mail, in the tenant's formats |
| `modules/ndopify-mail/src/main/resources/mail/mandate/closure.mjml` | New: the closure e-mail template (search/listing, sale/rental, co-brokered, no rate) |
| `docs/prototype/server/mail/closure-agent-sale.html`, `docs/prototype/server/mail/closure-agent-rental.html` | Fold only #941's two approved closure e-mail pages into the standing mail prototype |
| `modules/ndopify-server/src/test/resources/db/test/clean.sql` | Add `DELETE FROM T_EARNED_COMMISSION;` before `T_MANDATE` (keeping #934's `DELETE FROM T_LEASE_AGREEMENT;`) |
| `modules/ndopify-server/src/test/resources/db/test/offer/CloseOfferCommissionEndpoint.sql` | New fixture: the two Deals' mandate contracts and rates on top of `OfferEndpoint.sql`, `HandoffOfferEndpoint.sql` and `CloseOfferEndpoint.sql` |
| `modules/ndopify-server/src/test/resources/db/test/mandate/EarnedCommissionRepositoryTest.sql` | New fixture: two rows, one per Tenant |
| `modules/ndopify-server/src/test/kotlin/.../mandate/server/service/EarnedCommissionRecorderTest.kt` | New: AC1, AC2 |
| `modules/ndopify-server/src/test/kotlin/.../mandate/server/dao/EarnedCommissionRepositoryTest.kt` | New: the read by mandate and tenant isolation (TEN-6), the index (TEN-8) |
| `modules/ndopify-server/src/test/kotlin/.../offer/server/service/OfferCloseServiceTest.kt` | Extend: the recorder's call and the refusal that records nothing |
| `modules/ndopify-server/src/test/kotlin/.../offer/server/mail/MandateClosureMailetTest.kt` | New: the recipient, subject, template and context per state (AC3, AC4) |
| `modules/ndopify-server/src/test/kotlin/.../offer/server/mail/MandateClosureTemplateTest.kt` | New: renders the template's states, the bold primary values, the absence of lines, no logo (AC3, AC4) |
| `modules/ndopify-server/src/test/kotlin/.../offer/server/service/MandateClosureMailServiceTest.kt` | New: closed vs cancelled, with/without commission, agent or offer (AC2, AC4, AC5) |
| `modules/ndopify-server/src/test/kotlin/.../offer/server/event/MandateClosureEventListenerTest.kt` | New: the tenant context and thread cleanup, a failing send logged and never rethrown (AC5) |
| `modules/ndopify-server/src/test/kotlin/.../offer/server/endpoint/CloseOfferCommissionEndpointTest.kt` | New: closing the co-brokered rental 6300 and the same-Agent sale 6301 — records, e-mails, no-rate, freeze, refusal, SMTP failure (AC1–AC5) |
| `modules/ndopify-server/src/test/kotlin/.../offer/server/endpoint/FallThroughOfferEndpointTest.kt` | Add: a fall-through records nothing and sends no closure e-mail (AC2, AC5) |
| `modules/ndopify-server/src/test/kotlin/.../mandate/server/endpoint/CancelMandateEndpointTest.kt` | Add: a cancellation records nothing and sends no closure e-mail (AC2, AC5) |

Paths under `.../` in the tests column shorten `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/`.

## Global Constraints

- **SOC-1, SOC-4, KISS-1, KISS-5, DRY-1, DRY-2, YAGNI-1, DEEP-1.** The closing record is written once (`EarnedCommissionRecorder`), read once (`EarnedCommissionRepository.findByMandateId`), and the rounding rule is #940's `CommissionAmounts`, never a second copy here. The closure e-mail is composed once (`MandateClosureMailet` holds the wording context, `closure.mjml` the copy); the listener only dispatches. No new abstraction, flag, interface, endpoint, DTO field, configuration key or dependency. The offer domain hosts the listener, the mail service and the mailet; the mandate domain imports no listing/offer class (`DomainDependencyTest`).
- **API-3, API-4.** No wire contract changes: no endpoint and no DTO is added or changed; no new `ErrorCode`. A refused closing keeps its existing codes and order, and records nothing.
- **DATA-1, DATA-2, DATA-3, DATA-5, DATA-7, DATA-8, DATA-4 unnecessary.** One new forward migration under `db/migration/common/` (the next free version when implemented, profile `conflicts.ordered`); never edit an applied migration; the table is additive and changes no existing row; it carries `tenant_id` from its first migration with the index its queries need (`TEN-8`), and a unique `(tenant_id, mandate_id)`; it is added to `clean.sql` before the tables it references; the migration runs against the test database through the endpoint tests.
- **TEN-1, TEN-2, TEN-6, TEN-8.** `EarnedCommissionEntity` carries `@TenantId`; never a hand-written tenant predicate; a repository test proves another Tenant's record is not found; the new table carries its tenant key and index from its first migration.
- **SEC-2, SEC-4, SEC-5, PRIV-2, PRIV-11, PRIV-13.** The e-mail carries only the recipient's own figures (never the other Agent's rate or Commission), no Customer data (the mailet never loads a Customer), no amount in the subject or preview; the failure log carries ids (`tenant_id`, `mandate_id`, the exception) only; the template escapes its values through the shared `MailBodyResolver` (`HtmlEscapeFilter`).
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-8.** Failing test first; each criterion AC1–AC5 is pinned by tests named after its label at its level: the recorder and mail-service unit tests, the mailet and template tests, the listener test, and the closing endpoint test (and the existing cancel/fall-through endpoint tests).
- **DOC-2, DOC-3, DOC-4.** KDoc says why; the enriched story, this plan and the tests carry the behaviour, never an `AGENTS.md`; UI copy, e-mails and labels are French, code and docs English.
- **WEB-5, A11Y-4, DS-3, DS-4, DS-5.** Dates, amounts and rates go through the tenant's `TenantFormatter`; the e-mail renders the approved prototype's copy verbatim (sale and rental, Buyer's agent and listing Agent, same-Agent close, co-brokered, no rate, the 375 px mobile rule via `.nd-btn`); the Commission values stay bold `#1d7edf` at 20 px (`line-height: 1.4`), the large-text AA threshold the prototype notes; the template takes its styles and button class from `mail/fragments/styles.mjml`, has no logo (the approved prototype shows none) and no `frais de service` (the one word is *Commission* on a rental too).
- **OPS-14.** The async listener sets `TenantContext` and a `DefaultKVLogger` on its thread and removes both in `finally`; a failure is logged (`success=false` with the exception) and never rethrown; no retry job or resend action exists.
- **Do not change:** the live Commission and co-brokerage estimates' rounding (#940); the closed mandate page's recorded Commission and Co-courtage rows (#942) and the *Ma performance* commissions total (#943); closing, offer, contract or rate rules; the opening and answered Offer e-mails; the lease agreement; `ndopify-dto`, `ndopify-partner-central`, `ndopify-sandbox`, `ndopify-web`, `ndopify-esignature`, `ndopify-web-core`, `ndopify-cli`; `AGENTS.md`, `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, `docs/references/design/`, `MEMORY.md`.

## Review Focus

- **Two-step rounding, not one step.** The share is the listing mandate's rounded Commission × the listing mandate's co-brokerage rate, rounded again by #940's `CommissionAmounts.share`; `rate × share × base / 10 000` rounded once gives a different figure (`123 000` vs `122 451`). The recorder must call #940's `CommissionAmounts.commission`, `CommissionAmounts.share` and `CoBrokerageEstimates.base` — never re-implement them.
- **Base from the accepted Offer, never the mandate.** A sale's base is `offer.price`; a rental's is `offer.price × offer.leaseTerm` (the Offer's lease term, not the mandate's or the listing's). Each mandate's record carries `leaseTerm` on a rental and null on a sale.
- **One row per closed mandate with a rate, frozen.** Both mandates get a row when both have a contract rate (a distinct `mandate_id` per Tenant); a same-Agent close records no share and no co-brokerage rate; a chat-onboarded listing with no contract records none; a co-brokered deal whose listing states no rate records the search mandate without a share; a cancellation and a fall-through call nothing; nothing ever updates a row. `OfferCloseService.close` calls the recorder inside its transaction, so a refusal rolls everything back.
- **The e-mail reads the record, not the current mandate.** The Commission, co-brokerage percentage, share and net come from the recorded `EarnedCommissionEntity`; without a record the no-rate copy renders and no amount is invented. The two closure e-mails never show the other Agent's rate or Commission, never name a Customer, no offer number, no terms block, no amount in the subject or preview; a same-Agent close shows no co-brokered line; the share label is *Part de co-courtage reçue* for a Search mandate and *Part de co-courtage due* for a Listing mandate, and the share and net lines appear only when a share was recorded.
- **The domain boundary.** The mandate domain gains only the record (`mandate.server`); the listener, the mail service and the mailet live in `offer.server` (the direction `DomainDependencyTest` allows, as `VisitMandateEventListener` does); `MandateClosureMailet` reuses `MandateMailLabels.mandateSubject` and `MandateMailLabels.price` (same module, `internal` allowed).
- **The post-commit delivery.** The listener is `@Async @TransactionalEventListener(AFTER_COMMIT)` on `MandateClosedEvent`; a rolled-back closing never runs it; a cancellation reaches it but `MandateClosureMailService` returns false for a mandate not `CLOSED`; `TenantContext` and `KVLoggerThreadLocal` are cleaned in `finally`; a failed SMTP send leaves the closing committed and is logged, with no retry.
- **The template and prototype fold.** `closure.mjml` uses the shared `styles.mjml` head, `mj-class="button-primary"` plus `css-class="nd-btn"` (the 375 px full-width rule), the approved copy verbatim with `<b>Label</b> : value` spacing, and the three Commission values in `<strong style="color:#1d7edf;font-size:20px;line-height:1.4;font-weight:bold;">`; no logo; `MailButtonTemplateTest` scans it. Fold only `closure-agent-sale.html` and `closure-agent-rental.html` into `docs/prototype/server/mail/` — never the PRD's `partner-central/` pages or its `README.html` index.
- **Shared files.** `clean.sql` keeps #934's `DELETE FROM T_LEASE_AGREEMENT;`; the new SQL fixture adds contracts to `CloseOfferEndpoint.sql`'s Deal without editing `CloseOfferEndpoint.sql` (the existing and #936's close tests keep their own fixtures); `OfferCloseEndpointTest` and `MandateServiceTest` stay untouched.

---

### Task 1: The Earned commission record at closing (`ndopify-server`, mandate domain)

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V<next>_0__earned-commission.sql`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/EarnedCommissionEntity.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/EarnedCommissionRepository.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/EarnedCommissionRecorder.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferCloseService.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferCloseServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/resources/db/test/clean.sql`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/EarnedCommissionRecorderTest.kt` (new), `.../mandate/server/dao/EarnedCommissionRepositoryTest.kt` (new), fixture `modules/ndopify-server/src/test/resources/db/test/mandate/EarnedCommissionRepositoryTest.sql` (new)

**Interfaces:**
- Consumes: #940's plan — `CommissionAmounts.round(amount: BigDecimal): Long`, `CommissionAmounts.commission(commissionRate: Double, base: Long): Long` and `CommissionAmounts.share(commission: Long, rate: Int): Long` in `com.wutsi.ndopify.mandate.server.service`; `CoBrokerageEstimates.base(listingType: ListingType, price: Long, leaseTerm: Int?, finalPrice: Long?): Long?`; `ContractService.findByIdOrNull(id: String): ContractEntity?` and `ContractEntity.successCommissionRate: BigDecimal?`; `MandateService.closeOnOffer(...)`'s returned `List<MandateEntity>` (the two saved CLOSED mandates); the Offer's `price`, `leaseTerm` and `currencyCode`.
- Produces: `EarnedCommissionEntity` (table `T_EARNED_COMMISSION`, `@TenantId tenantId`, `mandateId`, `agentId`, `listingType`, `closedAt`, `commissionRate`, `base`, `leaseTerm`, `currencyCode`, `commissionAmount`, `coBrokerageRate`, `coBrokerageShare`, `earnedAmount`); `EarnedCommissionRepository.findByMandateId(mandateId: Long): EarnedCommissionEntity?`; `EarnedCommissionRecorder.record(searchMandate: MandateEntity, listingMandate: MandateEntity, price: Long, leaseTerm: Int?, currencyCode: String, closedAt: Date)` in `com.wutsi.ndopify.mandate.server.service`; `OfferCloseService(private val dao: OfferRepository, private val listingDao: ListingRepository, private val mandateService: MandateService, private val earnedCommissionRecorder: EarnedCommissionRecorder, private val access: OfferAccessService, private val clock: Clock)`. `MandateService` and its `closeOnOffer(searchMandateId, listingMandateId, offerId, finalPrice, now)` keep their signature, so `MandateServiceTest` is untouched.
- Weighed against: columns on `T_MANDATE` (rejected: a mandate without a rate would need null columns, and #943 sums by agent, Listing type and closing date over closed commissions only — a frozen row per closed mandate with a rate is one insert, one read and one index); computing the figures on read (rejected: PRD-009 D1 requires the stored record every surface reads; a recompute would drift); recording inside `MandateService.closeOnOffer` (rejected: it would need the Offer's facts in the mandate domain, which may not depend on offer; `OfferCloseService.close` owns the Deal and passes plain facts).

**Steps:**
- [ ] **Step 1: Write the failing server unit tests.**

Add `EarnedCommissionRecorderTest`:

```kotlin
package com.wutsi.ndopify.mandate.server.service

import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.dao.EarnedCommissionRepository
import com.wutsi.ndopify.mandate.server.domain.EarnedCommissionEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import java.math.BigDecimal
import java.util.Date
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The closing record: each closed mandate's Earned commission from the accepted Offer's facts (PRD-009 §5.1). */
class EarnedCommissionRecorderTest {
    private val dao = mock<EarnedCommissionRepository>()
    private val contractService = mock<ContractService>()
    private val recorder = EarnedCommissionRecorder(dao, contractService)

    private val now = Date(1_800_000_000_000L)
    private val search = MandateEntity(
        id = 1L,
        agentId = 20L,
        contractId = "c-1",
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
    )
    private val listing = MandateEntity(
        id = 20L,
        agentId = 30L,
        contractId = "c-20",
        mandateType = MandateType.LISTING,
        listingType = ListingType.RENTAL,
        coBrokerageRate = 50,
    )

    @BeforeTest
    fun setUp() {
        doAnswer { it.getArgument<EarnedCommissionEntity>(0) }.whenever(dao).save(any())
        doReturn(ContractEntity(id = "c-1", commissionRatePercent = BigDecimal("8.33")))
            .whenever(contractService).findByIdOrNull("c-1")
        doReturn(ContractEntity(id = "c-20", commissionRatePercent = BigDecimal("8.33")))
            .whenever(contractService).findByIdOrNull("c-20")
    }

    private fun saved(times: Int = 2): List<EarnedCommissionEntity> {
        val captor = argumentCaptor<EarnedCommissionEntity>()
        verify(dao, times(times)).save(captor.capture())
        return captor.allValues
    }

    @Test
    fun `AC1 - records both closed mandates from the accepted offer's facts`() {
        recorder.record(search, listing, price = 245_000, leaseTerm = 12, currencyCode = "XAF", closedAt = now)

        val byMandate = saved().associateBy { it.mandateId }
        val searchRecord = byMandate.getValue(1L)
        val listingRecord = byMandate.getValue(20L)

        // 245 000 x 12 = 2 940 000 at 8,33 % = 244 902 -> 245 000; 50 % = 122 500 -> 123 000
        assertEquals(2_940_000, searchRecord.base)
        assertEquals(12, searchRecord.leaseTerm)
        assertEquals("XAF", searchRecord.currencyCode)
        assertEquals(BigDecimal("8.33"), searchRecord.commissionRate)
        assertEquals(245_000, searchRecord.commissionAmount)
        assertEquals(50, searchRecord.coBrokerageRate)
        assertEquals(123_000, searchRecord.coBrokerageShare)
        assertEquals(368_000, searchRecord.earnedAmount)
        assertEquals(20L, searchRecord.agentId)
        assertEquals(ListingType.RENTAL, searchRecord.listingType)
        assertEquals(now, searchRecord.closedAt)

        assertEquals(245_000, listingRecord.commissionAmount)
        assertEquals(123_000, listingRecord.coBrokerageShare)
        assertEquals(122_000, listingRecord.earnedAmount)
        assertEquals(30L, listingRecord.agentId)
    }

    @Test
    fun `AC1 - a sale's base is the final sale price and no lease term is stored`() {
        val saleSearch = search.copy(listingType = ListingType.SALE, contractId = "c-5")
        val saleListing = listing.copy(listingType = ListingType.SALE, contractId = "c-17")
        doReturn(ContractEntity(id = "c-5", commissionRatePercent = BigDecimal("5")))
            .whenever(contractService).findByIdOrNull("c-5")
        doReturn(ContractEntity(id = "c-17", commissionRatePercent = BigDecimal("5")))
            .whenever(contractService).findByIdOrNull("c-17")

        recorder.record(saleSearch, saleListing, price = 240_000_000, leaseTerm = null, currencyCode = "XAF", closedAt = now)

        val record = saved().first { it.mandateId == 1L }
        assertEquals(240_000_000, record.base)
        assertNull(record.leaseTerm)
        assertEquals(12_000_000, record.commissionAmount)
    }

    @Test
    fun `AC1 - the offer's price is the base, not the mandate's own price`() {
        // The mandate's own price is a different 90 000 000; 1 200 000 x 12 at 5 % = 720 000; 50 % = 360 000
        val owned = search.copy(price = 90_000_000, leaseTerm = 12, contractId = "c-5")
        doReturn(ContractEntity(id = "c-5", commissionRatePercent = BigDecimal("5")))
            .whenever(contractService).findByIdOrNull("c-5")

        recorder.record(
            owned,
            listing.copy(contractId = "c-5"),
            price = 1_200_000,
            leaseTerm = 12,
            currencyCode = "XAF",
            closedAt = now,
        )

        val record = saved().first { it.mandateId == 1L }
        assertEquals(1_200_000 * 12, record.base)
        assertEquals(720_000, record.commissionAmount)
        assertEquals(360_000, record.coBrokerageShare)
        assertEquals(1_080_000, record.earnedAmount)
    }

    @Test
    fun `AC1 - a same-agent close records no share and no co-brokerage rate`() {
        val sameListing = listing.copy(agentId = 20L, contractId = "c-1")

        recorder.record(search, sameListing, price = 245_000, leaseTerm = 12, currencyCode = "XAF", closedAt = now)

        saved().forEach { record ->
            assertEquals(245_000, record.commissionAmount)
            assertEquals(245_000, record.earnedAmount)
            assertNull(record.coBrokerageRate)
            assertNull(record.coBrokerageShare)
        }
    }

    @Test
    fun `AC1 - a positive Commission never rounds below 1 000`() {
        val floorSearch = search.copy(listingType = ListingType.SALE, contractId = "c-floor")
        doReturn(ContractEntity(id = "c-floor", commissionRatePercent = BigDecimal("1")))
            .whenever(contractService).findByIdOrNull("c-floor")

        recorder.record(
            floorSearch,
            listing.copy(listingType = ListingType.SALE, contractId = null),
            price = 50_000,
            leaseTerm = null,
            currencyCode = "XAF",
            closedAt = now,
        )

        // 1 % of 50 000 = 500 -> 1 000
        assertEquals(1_000, saved(1).single().commissionAmount)
    }

    @Test
    fun `AC2 - a mandate whose contract states no rate records none`() {
        // A chat-onboarded listing: no contract at all; its search mandate still records its own
        recorder.record(search, listing.copy(contractId = null), price = 245_000, leaseTerm = 12, currencyCode = "XAF", closedAt = now)

        val records = saved(1)
        assertEquals(listOf(1L), records.map { it.mandateId })
        // Co-brokered, but the listing states no rate: no share to owe or receive
        assertEquals(50, records.single().coBrokerageRate)
        assertNull(records.single().coBrokerageShare)
        assertEquals(245_000, records.single().earnedAmount)
    }

    @Test
    fun `AC2 - neither mandate has a rate - nothing is recorded`() {
        recorder.record(
            search.copy(contractId = null),
            listing.copy(contractId = null),
            price = 245_000,
            leaseTerm = 12,
            currencyCode = "XAF",
            closedAt = now,
        )

        verify(dao, never()).save(any())
    }
}
```

Add `EarnedCommissionRepositoryTest` (extends `TenantAwareEndpointIntegrationTest`, `@Sql(value = ["/db/test/clean.sql", "/db/test/offer/OfferEndpoint.sql", "/db/test/mandate/EarnedCommissionRepositoryTest.sql"])`):

```kotlin
    @Test
    fun `the record is read by mandate for the current tenant only`() {
        TenantContext.set(TENANT_ID)

        assertEquals(245_000L, dao.findByMandateId(1L)?.commissionAmount)
        assertNull(dao.findByMandateId(99L)) // Tenant 2's mandate is not found

        TenantContext.set(2L)
        assertNull(dao.findByMandateId(1L))
        assertEquals(1_000L, dao.findByMandateId(99L)?.commissionAmount)
    }

    @Test
    fun `the agent and closing date index exists`() {
        val count = jdbc.queryForObject(
            "SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics " +
                "WHERE table_schema = DATABASE() AND table_name = 'T_EARNED_COMMISSION' " +
                "AND index_name = 'I_EARNED_COMMISSION_agent_closed'",
            Int::class.java,
        )

        assertEquals(1, count)
    }
```

with the new fixture `EarnedCommissionRepositoryTest.sql` inserting one `T_EARNED_COMMISSION` row for `(tenant 1, mandate 1, agent 20)` with `commission_amount = 245000` and one for `(tenant 2, mandate 99, agent 90)` with `commission_amount = 1000` (all NOT NULL columns set; `listing_type = 'RENTAL'`, `commission_rate = 8.33`, `base = 2940000`, `lease_term = 12`, `currency_code = 'XAF'`, `earned_amount` set; the tenant 2 row with `'1.00'` rate, base 100000, no lease term, `earned_amount = 1000`).

Extend `OfferCloseServiceTest`: construct the service as `OfferCloseService(dao, listingDao, mandateService, earnedCommissionRecorder, access, clock)` with `private val earnedCommissionRecorder = mock<EarnedCommissionRecorder>()`, and add two tests:

```kotlin
    @Test
    fun `a mandate refusal records no Earned commission`() {
        doReturn(now).whenever(clock).millis()
        doReturn(offer).whenever(dao).findByIdForUpdate(8007L)
        doReturn(Optional.of(listing)).whenever(listingDao).findById(501L)
        doThrow(ConflictException(Error(ErrorCode.MANDATE_NOT_UNDER_OFFER)))
            .whenever(mandateService).closeOnOffer(1L, 2L, 8007L, 245000L, Date(now))

        assertFailsWith<ConflictException> { service.close(8007L, CloseOfferRequest(version = 3L)) }
        verify(earnedCommissionRecorder, never()).record(any(), any(), any(), any(), any(), any())
    }

    @Test
    fun `AC1 - a closing records both closed mandates' Earned commissions from the offer's facts`() {
        doReturn(now).whenever(clock).millis()
        doReturn(offer).whenever(dao).findByIdForUpdate(8007L)
        doReturn(Optional.of(listing)).whenever(listingDao).findById(501L)
        val closedSearch = searchMandate.copy(status = MandateStatus.CLOSED)
        val closedListing = listingMandate.copy(status = MandateStatus.CLOSED)
        doReturn(listOf(closedSearch, closedListing))
            .whenever(mandateService).closeOnOffer(1L, 2L, 8007L, 245000L, Date(now))
        doReturn(offer).whenever(dao).save(any())

        service.close(8007L, CloseOfferRequest(version = 3L))

        verify(earnedCommissionRecorder).record(
            searchMandate = closedSearch,
            listingMandate = closedListing,
            price = 245000L,
            leaseTerm = 12,
            currencyCode = "XAF",
            closedAt = Date(now),
        )
    }
```

(Set `currencyCode = "XAF", leaseTerm = 12` on the test's `offer` fixture; the existing refusal test is unchanged.)

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='EarnedCommissionRecorderTest,OfferCloseServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: the new tests fail (classes do not compile until Step 3).

- [ ] **Step 3: Implement the entity, repository, recorder and migration.**

Create `EarnedCommissionEntity.kt`:

```kotlin
package com.wutsi.ndopify.mandate.server.domain

import com.wutsi.ndopify.listing.dto.ListingType
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.TenantId
import java.math.BigDecimal
import java.util.Date

/**
 * The Earned commission one closed mandate recorded at Closing (#941, PRD-009 §5.1): the mandate's agent, its Listing
 * type, the closing date, the mandate contract's [commissionRate], the accepted Offer's [base] — the final sale price,
 * or on a rental the rent × the Offer's [leaseTerm] — the currency, the mandate's own rounded [commissionAmount], the
 * Deal's [coBrokerageRate] and [coBrokerageShare] when two agents shared the Deal (null otherwise), and the agent's
 * [earnedAmount] (own Commission less the Co-brokerage share it owes, or plus the share it receives). One row per
 * closed mandate with a rate, unique per Tenant (`UNIQUE(tenant_id, mandate_id)`); a mandate whose contract states no
 * rate has none, and a recorded row is never updated.
 */
@Entity
@Table(name = "T_EARNED_COMMISSION")
data class EarnedCommissionEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    // Left unset (null) on construction so Hibernate's TenantIdGeneration can populate it from the current
    // tenant on insert — mirrors MandateEntity.tenantId exactly.
    @TenantId
    val tenantId: Long? = null,

    val mandateId: Long = -1,
    val agentId: Long = -1,
    val listingType: ListingType = ListingType.UNKNOWN,
    val closedAt: Date = Date(),
    val commissionRate: BigDecimal = BigDecimal.ZERO,
    val base: Long = 0,
    val leaseTerm: Int? = null,
    val currencyCode: String = "",
    val commissionAmount: Long = 0,
    val coBrokerageRate: Int? = null,
    val coBrokerageShare: Long? = null,
    val earnedAmount: Long = 0,
)
```

Create `EarnedCommissionRepository.kt`:

```kotlin
package com.wutsi.ndopify.mandate.server.dao

import com.wutsi.ndopify.mandate.server.domain.EarnedCommissionEntity
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository

@Repository
interface EarnedCommissionRepository : CrudRepository<EarnedCommissionEntity, Long> {
    /** The Earned commission recorded at Closing for [mandateId], filtered by the current Tenant; null when none. */
    fun findByMandateId(mandateId: Long): EarnedCommissionEntity?
}
```

Create `EarnedCommissionRecorder.kt`:

```kotlin
package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.server.dao.EarnedCommissionRepository
import com.wutsi.ndopify.mandate.server.domain.EarnedCommissionEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.util.Date

/**
 * Records each closed mandate's agent's Earned commission when an accepted Offer closes (#941, PRD-009 §5.1): the
 * mandate contract's rate on the accepted Offer's base (the final sale price, or on a rental its rent × the Offer's
 * lease term), rounded by [CommissionAmounts]. When two agents shared the Deal (the listing mandate's agent is not the
 * search mandate's), the listing mandate records its Co-brokerage share — its co-brokerage rate applied to the listing
 * agent's rounded Commission, rounded by the same rule — and each agent earns its own Commission less the share it
 * owes or plus the share it receives; a same-agent close records no share. A mandate whose contract states no rate
 * records none, and a recorded row is never updated.
 *
 * Called by `OfferCloseService.close` inside its closing transaction, so a refused or rolled-back closing records
 * nothing.
 */
@Service
class EarnedCommissionRecorder(
    private val dao: EarnedCommissionRepository,
    private val contractService: ContractService,
) {
    fun record(
        searchMandate: MandateEntity,
        listingMandate: MandateEntity,
        price: Long,
        leaseTerm: Int?,
        currencyCode: String,
        closedAt: Date,
    ) {
        val listingType = searchMandate.listingType
        val base = CoBrokerageEstimates.base(listingType, price, leaseTerm, finalPrice = null)
        if (base == null || currencyCode.isBlank()) {
            return
        }
        val coBrokered = listingMandate.agentId != null &&
            searchMandate.agentId != null &&
            listingMandate.agentId != searchMandate.agentId
        val listingRate = rate(listingMandate)
        val searchRate = rate(searchMandate)
        val listingCommission = listingRate?.let { CommissionAmounts.commission(it.toDouble(), base) }
        val searchCommission = searchRate?.let { CommissionAmounts.commission(it.toDouble(), base) }
        val share = if (coBrokered && listingCommission != null) {
            CommissionAmounts.share(listingCommission, listingMandate.coBrokerageRate)
        } else {
            null
        }
        val coBrokerageRate = if (coBrokered) listingMandate.coBrokerageRate else null
        val term = leaseTerm?.takeIf { listingType == ListingType.RENTAL }

        if (listingRate != null && listingCommission != null && listingMandate.agentId != null) {
            save(
                mandate = listingMandate,
                rate = listingRate,
                base = base,
                leaseTerm = term,
                currencyCode = currencyCode,
                commissionAmount = listingCommission,
                coBrokerageRate = coBrokerageRate,
                coBrokerageShare = share,
                earnedAmount = listingCommission - (share ?: 0),
                closedAt = closedAt,
            )
        }
        if (searchRate != null && searchCommission != null && searchMandate.agentId != null) {
            save(
                mandate = searchMandate,
                rate = searchRate,
                base = base,
                leaseTerm = term,
                currencyCode = currencyCode,
                commissionAmount = searchCommission,
                coBrokerageRate = coBrokerageRate,
                coBrokerageShare = share,
                earnedAmount = searchCommission + (share ?: 0),
                closedAt = closedAt,
            )
        }
    }

    private fun rate(mandate: MandateEntity): BigDecimal? =
        mandate.contractId?.let { contractService.findByIdOrNull(it)?.successCommissionRate }

    private fun save(
        mandate: MandateEntity,
        rate: BigDecimal,
        base: Long,
        leaseTerm: Int?,
        currencyCode: String,
        commissionAmount: Long,
        coBrokerageRate: Int?,
        coBrokerageShare: Long?,
        earnedAmount: Long,
        closedAt: Date,
    ) {
        dao.save(
            EarnedCommissionEntity(
                mandateId = mandate.id!!,
                agentId = mandate.agentId!!,
                listingType = mandate.listingType,
                closedAt = closedAt,
                commissionRate = rate,
                base = base,
                leaseTerm = leaseTerm,
                currencyCode = currencyCode,
                commissionAmount = commissionAmount,
                coBrokerageRate = coBrokerageRate,
                coBrokerageShare = coBrokerageShare,
                earnedAmount = earnedAmount,
            )
        )
    }
}
```

Create the migration at the next free version (`V<next>_0__earned-commission.sql`; today `V64_0`):

```sql
-- #941 (PRD-009 §5.1): each closed mandate whose contract states a rate records its agent's Earned commission at
-- Closing. One insert-only row per closed mandate (frozen: nothing ever updates it); a mandate without a rate has
-- none. Additive: no existing row changes.
CREATE TABLE T_EARNED_COMMISSION (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    mandate_id BIGINT NOT NULL,
    agent_id BIGINT NOT NULL,
    listing_type VARCHAR(30) NOT NULL,
    closed_at DATETIME NOT NULL,
    commission_rate DECIMAL(5,2) NOT NULL,
    base BIGINT NOT NULL,
    lease_term INT DEFAULT NULL,
    currency_code VARCHAR(3) NOT NULL,
    commission_amount BIGINT NOT NULL,
    co_brokerage_rate INT DEFAULT NULL,
    co_brokerage_share BIGINT DEFAULT NULL,
    earned_amount BIGINT NOT NULL,
    UNIQUE (tenant_id, mandate_id),
    CONSTRAINT FK_EARNED_COMMISSION_tenant FOREIGN KEY (tenant_id) REFERENCES T_TENANT(id),
    CONSTRAINT FK_EARNED_COMMISSION_mandate FOREIGN KEY (mandate_id) REFERENCES T_MANDATE(id),
    CONSTRAINT FK_EARNED_COMMISSION_agent FOREIGN KEY (agent_id) REFERENCES T_AGENT(id),
    PRIMARY KEY (id)
) ENGINE = InnoDB;
CREATE INDEX I_EARNED_COMMISSION_agent_closed
    ON T_EARNED_COMMISSION(tenant_id, agent_id, listing_type, closed_at);
```

- [ ] **Step 4: Add the cleanup line and the repository fixture.** In `modules/ndopify-server/src/test/resources/db/test/clean.sql`, add `DELETE FROM T_EARNED_COMMISSION;` beside `DELETE FROM T_LEASE_AGREEMENT;` / before `DELETE FROM T_MANDATE;` (it references `T_MANDATE`, `T_AGENT` and `T_CONTRACT`'s siblings; keep #934's `DELETE FROM T_LEASE_AGREEMENT;`). Create `modules/ndopify-server/src/test/resources/db/test/mandate/EarnedCommissionRepositoryTest.sql` with the two rows of Step 1's repository test.

- [ ] **Step 5: Wire the recorder in `OfferCloseService`.** Add the constructor parameter `private val earnedCommissionRecorder: EarnedCommissionRecorder` after `mandateService`, import `com.wutsi.ndopify.mandate.server.service.EarnedCommissionRecorder`, and in `close`:

```kotlin
        val now = Date(clock.millis())
        val closed = mandateService.closeOnOffer(
            searchMandateId = searchMandateId,
            listingMandateId = listingMandateId,
            offerId = id,
            finalPrice = offer.price,
            now = now,
        )
        val closedById = closed.associateBy { it.id }
        earnedCommissionRecorder.record(
            searchMandate = closedById.getValue(searchMandateId),
            listingMandate = closedById.getValue(listingMandateId),
            price = offer.price,
            leaseTerm = offer.leaseTerm,
            currencyCode = offer.currencyCode,
            closedAt = now,
        )
        return dao.save(
```

Update the class KDoc: the close also records each closed mandate's Earned commission from the Offer's facts, inside the same transaction, so a refusal records nothing.

- [ ] **Step 6: Run** `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='EarnedCommissionRecorderTest,OfferCloseServiceTest' -Dsurefire.failIfNoSpecifiedTests=false` (unit, no database). Expected: PASS. Then, with the local MySQL and SMTP (`AGENTS.md` *Environment Setup*), `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='EarnedCommissionRepositoryTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: PASS.

---

### Task 2: The closure e-mail, its template and the standing prototype (`ndopify-server`, offer domain; `ndopify-mail`)

**Files:**
- Create: `modules/ndopify-mail/src/main/resources/mail/mandate/closure.mjml`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/MandateClosureMailet.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/MandateClosureMailService.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/MandateClosureEventListener.kt`
- Fold: `docs/prototype/server/mail/closure-agent-sale.html`, `docs/prototype/server/mail/closure-agent-rental.html`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/MandateClosureMailetTest.kt` (new), `.../offer/server/mail/MandateClosureTemplateTest.kt` (new), `.../offer/server/service/MandateClosureMailServiceTest.kt` (new), `.../offer/server/event/MandateClosureEventListenerTest.kt` (new), `.../offer/server/endpoint/CloseOfferCommissionEndpointTest.kt` (new), fixture `modules/ndopify-server/src/test/resources/db/test/offer/CloseOfferCommissionEndpoint.sql` (new); extend `.../offer/server/endpoint/FallThroughOfferEndpointTest.kt` and `.../mandate/server/endpoint/CancelMandateEndpointTest.kt`

**Interfaces:**
- Consumes: `MandateClosedEvent(mandateId: Long, tenantId: Long)` (published by `MandateService.closeOnOffer` and `MandateService.cancel`); `EarnedCommissionRepository.findByMandateId` (Task 1); `MandateService.findByIdOrNull(id: Long): MandateEntity?`; `OfferRepository.findById(id: Long)`; `ListingService.findById(id: Long)`; `AgentService.findById(id: Long)`; `TenantService.findById(id: Long)`; `LocationService.findByIdOrNull(id: Long)`; `TenantFormatter` (`date`, `money`, `rate`); `MandateMailLabels.mandateSubject(subject, mandateId)` and `MandateMailLabels.price(amount, currencyCode, periodicity, formatter)` (same module, `internal`); `MailService.send(Email)` and its `from`; `MailBodyResolver.resolve(path, context)`.
- Produces: `MandateClosureMailet.send(mandate: MandateEntity, agent: AgentEntity, listing: ListingEntity, offer: OfferEntity, commission: EarnedCommissionEntity?)` (TEMPLATE `/mail/mandate/closure.mjml`, SUBJECT `{{tenant_name}} : Votre mandat à {{city}} est clôturé`); `MandateClosureMailService.send(mandateId: Long): Boolean`; `MandateClosureEventListener.onMandateClosed(event: MandateClosedEvent)`.
- Weighed against: a Telegram notice to a linked agent (rejected: PRD-009 D11 — the closure e-mail is always e-mail; no Telegram message); sending from the closing transaction (rejected: a slow or failed SMTP must neither slow nor roll back the closing; the `AFTER_COMMIT` async listener does neither); computing the figures in the mailet (rejected: the record is the one source; a no-rate mandate has no record and gets the no-rate copy); two templates for Search and Listing mandates (rejected: the only difference is the opening sentence and the price label, which the template's `search`/`sale` flags carry, as `approved_listing.mjml` does for `sale`); a new footer partial (rejected: only these two templates' one footer line; inline like the sign-off the other templates repeat).

**Steps:**
- [ ] **Step 1: Write the failing unit tests first.**

Add `MandateClosureMailetTest` (`mockito-kotlin`, mocks `TenantService`, `LocationService`, `MailService`, `MailBodyResolver`; tenant `Ndopify` with `partnerCentralUrl = "https://partner.ndopify.com"`, `currencyCode = "XAF"`, `monetaryFormat = "#,###,##0 FCFA"`, `locales = listOf("fr-CM")`, `timeZone = "Africa/Douala"`; stub `mailService.from` with `doReturn("no-reply@wutsi.com").whenever(mailService).from`, `tenants.findById(1L)`, the city location id `2370201` → `Douala`, and `mailBodyResolver.resolve(any(), any())` → `"<html>closure</html>"`). Fixtures: search mandate 1 (`SEARCH`, `RENTAL`, `currencyCode` not on mandate; city `2370201`; `closedAt = date("2026-12-28T10:00")`), listing mandate 20 (`LISTING`, `RENTAL`), the rental listing `20` (`title = "Appartement 3 pièces"`), the plan's `OfferEntity` (price `245000`, `XAF`, `MONTHLY`, `leaseTerm = 12`) and `EarnedCommissionEntity` (`commissionRate = BigDecimal("8.33")`, `base = 2_940_000`, `leaseTerm = 12`, `currencyCode = "XAF"`, `commissionAmount = 245_000`, `coBrokerageRate = 50`, `coBrokerageShare = 123_000`, `earnedAmount = 368_000`), agent `20` (`Kim Possible`, `kim.possible@example.com`) and agent `30` (`John Doe`, `john.doe@example.com`). Cover, each named after its label:

```kotlin
    @Test
    fun `AC3 - the buyer's agent sale e-mail carries their own figures and the main mandate subject`() {
        mailet.send(
            mandate = saleSearchMandate,
            agent = agent20,
            listing = saleListing,
            offer = saleOffer,
            commission = saleSearchCommission, // 5 %, 25 000 000, share 12 500 000 received, net 37 500 000
        )

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("kim.possible@example.com", email.firstValue.recipient.email)
        assertEquals("Kim Possible", email.firstValue.recipient.displayName)
        assertEquals("Ndopify : Votre mandat à Douala est clôturé · mandat 1", email.firstValue.subject)
        assertEquals("<html>closure</html>", email.firstValue.body)
        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq("/mail/mandate/closure.mjml"), context.capture())
        assertEquals("Kim Possible", context.firstValue["recipient_name"])
        assertEquals("no-reply@wutsi.com", context.firstValue["sender_email"])
        assertEquals(1L, context.firstValue["mandate_id"])
        assertEquals(true, context.firstValue["search"])
        assertEquals(true, context.firstValue["sale"])
        assertEquals("Bien n° 20", context.firstValue["listing_title"]) // blank title -> fallback
        assertEquals("25 000 000 FCFA", context.firstValue["price"])
        assertEquals(null, context.firstValue["lease_term"])
        assertEquals("28/12/2026", context.firstValue["closed_at"])
        assertEquals(true, context.firstValue["has_commission"])
        assertEquals("5 %", context.firstValue["commission_rate"])
        assertEquals("25 000 000 FCFA", context.firstValue["commission_amount"])
        assertEquals(true, context.firstValue["co_brokered"])
        assertEquals("50 %", context.firstValue["co_brokerage_rate"])
        assertEquals("Part de co-courtage reçue", context.firstValue["share_label"])
        assertEquals("12 500 000 FCFA", context.firstValue["share_amount"])
        assertEquals("37 500 000 FCFA", context.firstValue["net_amount"])
        assertEquals("https://partner.ndopify.com/mandates/1", context.firstValue["mandate_url"])
    }

    @Test
    fun `AC3 - the listing agent rental e-mail names the rent, the lease term and the share due`() { /* ... */ }

    @Test
    fun `AC4 - a same-agent close sends no co-brokerage context`() {
        // listing agent 20 (sameAgent), commission with coBrokerageRate null, coBrokerageShare null, earnedAmount = commissionAmount
        // assert context["co_brokered"] == false, context["co_brokerage_rate"] == null,
        // context["share_label"] == "Part de co-courtage due" (Listing), context["share_amount"] == null, context["net_amount"] == null
    }

    @Test
    fun `AC4 - a no-rate mandate sends the no-rate context`() {
        // commission = null: context["has_commission"] == false, all commission_* / share_amount / net_amount null,
        // and with a co-brokered deal co_brokered true and co_brokerage_rate "50 %"
    }
```

Add `MandateClosureTemplateTest` (a real `MailBodyResolver` over `MjmlRenderer`, `DefaultMustacheFactory(ClasspathResolver())` and `MailFilterNull()`, as `MandateListingTemplateTest` does; parse with Jsoup). Context keys are the mailet's: `tenant_name`, `recipient_name`, `sender_email`, `city`, `mandate_id`, `mandate_url`, `search`, `sale`, `listing_title`, `price`, `lease_term`, `closed_at`, `has_commission`, `commission_rate`, `commission_amount`, `co_brokered`, `co_brokerage_rate`, `share_label`, `share_amount`, `net_amount`. Tests named after their labels:

- `AC3 - a co-brokered sale buyer's agent e-mail renders the prototype copy and the bold primary values`: search=true, sale=true, `listing_title = "Villa 5 chambres, Bonapriso, Douala"`, `price = "500 000 000 FCFA"`, `closed_at = "28/12/2026"`, commission `5 % — 25 000 000 FCFA`, `co_brokered = true`, `co_brokerage_rate = "50 %"`, `share_label = "Part de co-courtage reçue"`, `share_amount = "12 500 000 FCFA"`, `net_amount = "37 500 000 FCFA"`; assert the rendered text contains `Votre mandat de recherche n° 304 est clôturé.`-style copy (`mandate_id = 304`), `Bien : Villa 5 chambres, Bonapriso, Douala`, `Prix : 500 000 000 FCFA`, `Clôturé le : 28/12/2026`, `Commission : 5 % — 25 000 000 FCFA`, `Co-courtage : 50 %`, `Part de co-courtage reçue : 12 500 000 FCFA`, `Commission nette : 37 500 000 FCFA`, `Voir le mandat` linking `https://partner.ndopify.com/mandates/304`, `Envoyé via Ndopify · no-reply@wutsi.com`; assert each of the three value spans is a `<strong>` whose style contains `color:#1d7edf`, `font-size:20px`, `line-height:1.4`, `font-weight:bold`; assert no `<img` logo and no `frais de service`.
- `AC3 - a co-brokered rental listing e-mail renders Loyer, Durée du bail and the share due`: search=false, sale=false, `listing_title = "Appartement 3 pièces, Bonapriso, Douala"`, `price = "300 000 FCFA / mois"`, `lease_term = "12 mois"`, `mandate_id = 325`, `share_label = "Part de co-courtage due"`; assert `Votre mandat de mise en location n° 325 est clôturé.`, `Loyer : 300 000 FCFA / mois`, `Durée du bail : 12 mois`, `Co-courtage : 50 %`, `Part de co-courtage due : 150 000 FCFA`, `Commission nette : 150 000 FCFA`, and no `Prix` list label.
- `AC3 - a sale listing e-mail opens with the sale wording`: search=false, sale=true → `Votre mandat de vente n° 322 est clôturé.` and `Prix : …` (no `Loyer`).
- `AC4 - a same-agent e-mail renders no co-brokered line`: `co_brokered = false`, share/net null → text has `Commission : 5 % — 12 000 000 FCFA` and none of `Co-courtage`, `Part de co-courtage`, `Commission nette`.
- `AC4 - a no-rate co-brokered e-mail renders the percentage then the no-rate line`: `has_commission = false`, `commission_rate`/`commission_amount` null, `co_brokered = true`, `co_brokerage_rate = "50 %"`, share/net null → text has `Co-courtage : 50 %` and `Aucune commission n'est stipulée sur ce mandat.`, and no `Commission :` line nor any amount.
- `the preview names the city only` → the `mj-preview` text is `Votre mandat à Douala est clôturé.`.

Add `MandateClosureMailServiceTest` (mocks `MandateService`, `OfferRepository`, `ListingService`, `EarnedCommissionRepository`, `AgentService`, `MandateClosureMailet`): `AC3 - a closed mandate sends its closure e-mail` (CLOSED mandate with `agentId = 20`, `dealOfferId = 6300`, the offer's listing `120`, the recorded commission and the agent → `mailet.send(...)` verified with the loaded entities and true returned); `AC4 - a mandate with no recorded commission sends the no-rate copy` (null passed); `AC2 - a mandate without a deal offer or an agent sends nothing` (each case returns false, `verify(mailet, never()).send(...)`); `AC5 - a cancelled mandate sends nothing` (CANCELLED, returns false).

Add `MandateClosureEventListenerTest` (like `VisitMandateEventListenerTest`): `the closing commits - the closure e-mail is sent in the mandate tenant and the thread is cleaned` (the mock service captures `TenantContext.get()` = 7L; the call returns true; both contexts null afterwards); `AC5 - a failing send is logged, never rethrown, and the thread is cleaned` (`doThrow(RuntimeException("boom")).whenever(service).send(10L)`; no exception escapes; both contexts null).

Add `CloseOfferCommissionEndpointTest` (`AuthorizationAwareEndpointIntegrationTest`, `@Sql(value = ["/db/test/clean.sql", "/db/test/offer/OfferEndpoint.sql", "/db/test/offer/HandoffOfferEndpoint.sql", "/db/test/offer/CloseOfferEndpoint.sql", "/db/test/offer/CloseOfferCommissionEndpoint.sql"])`) and its fixture:

```sql
-- #941: the two Deals' mandate contracts and their rates on top of OfferEndpoint.sql, HandoffOfferEndpoint.sql and
-- CloseOfferEndpoint.sql. 6300 (search 1, listing 20): co-brokered rental, 245 000 x 12 at 8.33 %, 50 % share;
-- 6301 (search 5, listing 17): same-Agent (20) sale at 5 %.
INSERT INTO T_CONTRACT(
    id, tenant_id, number, type, status, content_url, duration_months, commission_rate, commission_rate_percent
) VALUES
    ('ctr-941-1', 1, 'MNDT-2026-009101', 'LISTING', 'SIGNED', 'https://cdn.ndopify.com/941-1.html', 12, 8, 8.33),
    ('ctr-941-20', 1, 'MNDT-2026-009120', 'LISTING', 'SIGNED', 'https://cdn.ndopify.com/941-20.html', 12, 8, 8.33),
    ('ctr-941-5', 1, 'MNDT-2026-009105', 'SALE_SEARCH', 'SIGNED', 'https://cdn.ndopify.com/941-5.html', 6, 5, 5.00),
    ('ctr-941-17', 1, 'MNDT-2026-009117', 'SALE_LISTING', 'SIGNED', 'https://cdn.ndopify.com/941-17.html', 6, 5, 5.00);

UPDATE T_MANDATE SET contract_id = 'ctr-941-1' WHERE id = 1;
UPDATE T_MANDATE SET contract_id = 'ctr-941-20' WHERE id = 20;
UPDATE T_MANDATE SET contract_id = 'ctr-941-5' WHERE id = 5;
UPDATE T_MANDATE SET contract_id = 'ctr-941-17' WHERE id = 17;
```

The test covers (user 11 = agent 20, the search agent of 6300 and the same agent of 6301; user 12 = agent 30, the listing agent of 6300; helper `close(id)` posting `/v1/offers/$id/close` with `CloseOfferRequest(version = 0)`; e-mails read with `awaitAsyncTasks()` then `smtp.waitForIncomingEmail(5000, n)` and `Jsoup.parse(mailBodyOf(message)).text()`):

- `AC1 - closing the co-brokered rental records both mandates with the rounded Commission, share and net`: close 6300 → 200; read the two rows through `EarnedCommissionRepository` (or `jdbc.queryForMap`) — mandate 1 (agent 20): base 2 940 000, lease_term 12, currency XAF, rate 8.33, commission 245 000, co-brokerage rate 50, share 123 000, earned 368 000, listing_type RENTAL, closed_at set; mandate 20 (agent 30): commission 245 000, share 123 000, earned 122 000.
- `AC1 - closing the same-Agent sale records no share`: close 6301 → 200; mandates 5 and 17 each: base 240 000 000, lease_term null, rate 5.00, commission 12 000 000, co-brokerage rate null, share null, earned 12 000 000.
- `AC1 - a later change to the mandate or the offer leaves the recorded figures frozen`: close 6300, then `UPDATE T_OFFER SET price = 900000 WHERE id = 6300` and `UPDATE T_MANDATE SET price = 900000, final_price = 900000 WHERE id IN (1, 20)`; the two rows' amounts, base and rate are unchanged.
- `AC2 - a mandate whose contract states no rate records none`: `UPDATE T_MANDATE SET contract_id = NULL WHERE id = 20`, close 6300 → 200; only mandate 1 has a row (commission 245 000, co-brokerage rate 50, share null, earned 245 000); the listing's e-mail contains `Co-courtage : 50 %` and `Aucune commission n'est stipulée sur ce mandat.` and no `Commission :`; the Buyer's agent's e-mail has its own `Commission : 8,33 % — 245 000 XAF`, `Co-courtage : 50 %`, no `Part de co-courtage reçue` nor `Commission nette`.
- `AC2 - a refused closing records nothing and sends no e-mail`: close 6303 → 409; no `T_EARNED_COMMISSION` row; `awaitAsyncTasks()` then no message in `smtp.receivedMessages`.
- `AC3 - closing the rental e-mails each agent only their own figures`: close 6300 → two messages, one to `kim.possible@example.com` (subject `Ndopify : Votre mandat à Yaounde est clôturé · mandat 1`) and one to `john.doe@example.com` (subject `… · mandat 20`); the Buyer's agent's text opens `Votre mandat de recherche n° 1 est clôturé.`, lists `Bien : Synthetic apartment 120`, `Loyer : 245 000 XAF / mois`, `Durée du bail : 12 mois`, `Clôturé le : <date>`, `Commission : 8,33 % — 245 000 XAF`, `Co-courtage : 50 %`, `Part de co-courtage reçue : 123 000 XAF`, `Commission nette : 368 000 XAF`, and a `Voir le mandat` link to `https://partner.ndopify.com/mandates/1`; the listing Agent's opens `Votre mandat de mise en location n° 20 est clôturé.`, with `Commission : 8,33 % — 245 000 XAF`, `Co-courtage : 50 %`, `Part de co-courtage due : 123 000 XAF`, `Commission nette : 122 000 XAF`, and links to `/mandates/20`; neither carries the other Agent's figures, an offer number (`OFF-`), nor a Customer address (`customer@example.com`, `owner@example.com`); the preview `Votre mandat à Yaounde est clôturé.` carries no amount.
- `AC3 - closing the same-Agent sale e-mails two closure e-mails with no co-brokerage line`: close 6301 → two messages to `kim.possible@example.com` (subjects `… · mandat 5` and `… · mandat 17`); each contains its own `Commission : 5 % — 12 000 000 XAF`, `Prix : 240 000 000 XAF`, `Voir le mandat` to its own mandate, and none of `Co-courtage`, `Part de co-courtage`, `Commission nette`.
- `AC5 - a failed send leaves the closing committed and is not retried`: `smtp.stop()`, close 6300 → 200, both mandates CLOSED with their two rows recorded, `awaitAsyncTasks()`, no message received; no second send after waiting (`smtp.receivedMessages` empty).

Extend `FallThroughOfferEndpointTest` with `AC2 - a fall-through records no Earned commission and sends no closure e-mail`: declare fall-through on 6006 → 200, `SELECT COUNT(*) FROM T_EARNED_COMMISSION` = 0, `awaitAsyncTasks()`, `smtp.receivedMessages` empty. Extend `CancelMandateEndpointTest` with `AC2 - a cancellation records no Earned commission and sends no closure e-mail`: cancel mandate 2 → 200, `SELECT COUNT(*) FROM T_EARNED_COMMISSION WHERE mandate_id = 2` = 0, `awaitAsyncTasks()`, `smtp.receivedMessages` empty.

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateClosureMailetTest,MandateClosureTemplateTest,MandateClosureMailServiceTest,MandateClosureEventListenerTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: fail (classes and template missing).

- [ ] **Step 3: Port the template and fold the standing prototype.**

Create `modules/ndopify-mail/src/main/resources/mail/mandate/closure.mjml`:

```mjml
<mjml>
    <mj-head>
        {{> mail/fragments/styles.mjml}}
        <mj-preview>Votre mandat à {{city}} est clôturé.</mj-preview>
    </mj-head>
    <mj-body css-class="body">
        <mj-wrapper background-color="#ffffff" border-radius="30px" padding="20px">
            <mj-section padding="0">
                <mj-column>
                    <!-- The 4 px primary rule at the card's top; the approved prototype has no logo -->
                    <mj-divider css-class="divider"/>

                    <mj-text>
                        Bonjour <strong>{{recipient_name}}</strong>,
                    </mj-text>
                    <mj-text>
                        {{#search}}Votre mandat de recherche{{/search}}{{^search}}{{#sale}}Votre mandat de vente{{/sale}}{{^sale}}Votre mandat de mise en location{{/sale}}{{/search}} n° <strong>{{mandate_id}}</strong> est clôturé.
                    </mj-text>

                    <!-- In an mj-text: MJML drops raw HTML outside of it -->
                    <mj-text>
                        <ul>
                            <li><b>Bien</b> : {{listing_title}}</li>
                            {{#sale}}
                            <li><b>Prix</b> : {{price}}</li>
                            {{/sale}}
                            {{^sale}}
                            <li><b>Loyer</b> : {{price}}</li>
                            <li><b>Durée du bail</b> : {{lease_term}}</li>
                            {{/sale}}
                            <li><b>Clôturé le</b> : {{closed_at}}</li>
                            {{#has_commission}}
                            <li><b>Commission</b> : <strong style="color:#1d7edf;font-size:20px;line-height:1.4;font-weight:bold;">{{commission_rate}} — {{commission_amount}}</strong></li>
                            {{/has_commission}}
                            {{#co_brokered}}
                            <li><b>Co-courtage</b> : {{co_brokerage_rate}}</li>
                            {{#share_amount}}
                            <li><b>{{share_label}}</b> : <strong style="color:#1d7edf;font-size:20px;line-height:1.4;font-weight:bold;">{{share_amount}}</strong></li>
                            <li><b>Commission nette</b> : <strong style="color:#1d7edf;font-size:20px;line-height:1.4;font-weight:bold;">{{net_amount}}</strong></li>
                            {{/share_amount}}
                            {{/co_brokered}}
                        </ul>
                    </mj-text>
                    {{^has_commission}}
                    <mj-text>
                        Aucune commission n'est stipulée sur ce mandat.
                    </mj-text>
                    {{/has_commission}}

                    {{#mandate_url}}
                    <!-- Button with class for CSS injection (full width on a phone) -->
                    <mj-button mj-class="button-primary" href="{{mandate_url}}" css-class="nd-btn" align="center">
                        Voir le mandat
                    </mj-button>
                    {{/mandate_url}}

                    <!-- Sign-off -->
                    <mj-spacer/>
                    <mj-text>
                        Cordialement,
                        <br/>
                        L'équipe {{tenant_name}}
                    </mj-text>

                    <!-- The 4 px primary rule at the card's bottom, then the baseline's footer line -->
                    <mj-divider css-class="divider"/>
                    <mj-text font-size="13px">
                        Envoyé via {{tenant_name}} · {{sender_email}}
                    </mj-text>
                </mj-column>
            </mj-section>
        </mj-wrapper>
    </mj-body>
</mjml>
```

Fold only the approved #941 delta into the standing mail prototype: copy `.bir/prd/009-closing-commission-email/prototype/server/mail/closure-agent-sale.html` and `closure-agent-rental.html` from the `bir` branch into `docs/prototype/server/mail/` (`closure-agent-sale.html`, `closure-agent-rental.html`). Never copy the PRD's `partner-central/` pages, `README.html` or its other mail pages.

- [ ] **Step 4: Implement the mailet, the mail service and the listener.**

Create `MandateClosureMailet.kt`:

```kotlin
package com.wutsi.ndopify.offer.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.domain.EarnedCommissionEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.mail.MandateMailLabels
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Tells a closed mandate's agent that the mandate is closed, with the recipient's own Commission and — only on a
 * co-brokered Deal — the Co-brokerage share and net Commission (#941, PRD-009 §5.2). Always by e-mail, even when the
 * agent linked Telegram (PRD-009 D11). The figures come from the recorded Earned commission ([commission]); without
 * one (a mandate whose contract states no rate) the copy says no Commission rate was stipulated. Only the recipient's
 * own figures appear: never a Customer, nor another Agent's rate or Commission.
 */
@Service
class MandateClosureMailet(
    private val tenantService: TenantService,
    private val locationService: LocationService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
) {
    companion object {
        const val TEMPLATE = "/mail/mandate/closure.mjml"
        const val SUBJECT = "{{tenant_name}} : Votre mandat à {{city}} est clôturé"
    }

    fun send(
        mandate: MandateEntity,
        agent: AgentEntity,
        listing: ListingEntity,
        offer: OfferEntity,
        commission: EarnedCommissionEntity?,
    ) {
        val tenant = tenantService.findById(mandate.tenantId!!)
        val city = locationService.findByIdOrNull(mandate.cityId)?.name ?: ""
        val party = agent.party
        val fullName = party.fullName()
        val formatter = TenantFormatter(tenant)
        val sale = mandate.listingType == ListingType.SALE
        val shareAmount = commission?.let { c -> c.coBrokerageShare?.let { formatter.money(it, c.currencyCode) } }
        val netAmount = commission?.let { c ->
            c.coBrokerageShare?.let { formatter.money(c.earnedAmount, c.currencyCode) }
        }
        mailService.send(
            Email(
                recipient = Receipient(email = party.email, displayName = fullName),
                subject = MandateMailLabels.mandateSubject(
                    SUBJECT.replace("{{tenant_name}}", tenant.name).replace("{{city}}", city),
                    mandate.id!!,
                ),
                body = mailBodyResolver.resolve(
                    path = TEMPLATE,
                    context = mapOf(
                        "tenant_name" to tenant.name,
                        "recipient_name" to fullName,
                        "sender_email" to mailService.from,
                        "city" to city,
                        "mandate_id" to mandate.id!!,
                        "mandate_url" to tenant.partnerCentralUrl?.let { url -> "$url/mandates/${mandate.id}" },
                        "search" to (mandate.mandateType == MandateType.SEARCH),
                        "sale" to sale,
                        "listing_title" to (listing.title?.ifBlank { null } ?: "Bien n° ${listing.id}"),
                        "price" to if (sale) {
                            formatter.money(offer.price, offer.currencyCode)
                        } else {
                            MandateMailLabels.price(offer.price, offer.currencyCode, offer.pricePeriodicityType, formatter)
                        },
                        "lease_term" to offer.leaseTerm?.takeIf { !sale }?.let { "$it mois" },
                        "closed_at" to mandate.closedAt?.let { formatter.date(it) },
                        "has_commission" to (commission != null),
                        "commission_rate" to commission?.let { formatter.rate(it.commissionRate) + " %" },
                        "commission_amount" to commission?.let { formatter.money(it.commissionAmount, it.currencyCode) },
                        "co_brokered" to (commission?.coBrokerageRate != null),
                        "co_brokerage_rate" to commission?.coBrokerageRate?.let { "$it %" },
                        "share_label" to if (mandate.mandateType == MandateType.SEARCH) {
                            "Part de co-courtage reçue"
                        } else {
                            "Part de co-courtage due"
                        },
                        "share_amount" to shareAmount,
                        "net_amount" to netAmount,
                    ),
                ),
            )
        )
    }
}
```

Create `MandateClosureMailService.kt`:

```kotlin
package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.dao.EarnedCommissionRepository
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.mail.MandateClosureMailet
import org.springframework.stereotype.Service

/**
 * The closure e-mail of a closed mandate (#941, PRD-009 §5.2): one e-mail per closed mandate to its agent, always by
 * e-mail (even when the agent linked Telegram, PRD-009 D11), sent after the closing commits. Reads the mandate's
 * recorded Earned commission ([EarnedCommissionRepository]) and the Deal's own facts (the Offer that closed it and its
 * Listing); a mandate without a record (its contract states no rate) gets the no-rate copy. A mandate that did not
 * close (a cancellation), without an agent or without a deal offer sends nothing. Returns whether it sent.
 */
@Service
class MandateClosureMailService(
    private val mandateService: MandateService,
    private val offerDao: OfferRepository,
    private val listingService: ListingService,
    private val earnedCommissionDao: EarnedCommissionRepository,
    private val agentService: AgentService,
    private val mailet: MandateClosureMailet,
) {
    fun send(mandateId: Long): Boolean {
        val mandate = mandateService.findByIdOrNull(mandateId) ?: return false
        val agentId = mandate.agentId
        val offerId = mandate.dealOfferId
        if (mandate.status != MandateStatus.CLOSED || agentId == null || offerId == null) {
            return false
        }
        val offer = offerDao.findById(offerId).orElse(null) ?: return false
        val listing = listingService.findById(offer.listing.id ?: return false)
        val commission = earnedCommissionDao.findByMandateId(mandateId)
        mailet.send(
            mandate = mandate,
            agent = agentService.findById(agentId),
            listing = listing,
            offer = offer,
            commission = commission,
        )
        return true
    }
}
```

Create `MandateClosureEventListener.kt`:

```kotlin
package com.wutsi.ndopify.offer.server.event

import com.wutsi.ndopify.mandate.server.event.MandateClosedEvent
import com.wutsi.ndopify.offer.server.service.MandateClosureMailService
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

/**
 * E-mails a closed mandate's agent the closure e-mail once the closing commits (#941, PRD-009 §5.2): nothing goes
 * out for a rolled-back closing or a cancellation (the mail service skips a mandate that is not CLOSED), and the
 * closing request doesn't wait for SMTP. A failed send is logged and never retried — the mandate is already closed and
 * the recorded Earned commission is the record. That thread has no request: the tenant and a logger are set on it for
 * the call, and removed afterwards since the executor threads are reused.
 */
@Component
class MandateClosureEventListener(
    private val mailService: MandateClosureMailService,
) {
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onMandateClosed(event: MandateClosedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", MandateClosedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("mandate_id", event.mandateId)

            val sent = mailService.send(event.mandateId)
            logger.add("email_sent", sent)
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
}
```

- [ ] **Step 5: Run the unit suite** `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateClosureMailetTest,MandateClosureTemplateTest,MandateClosureMailServiceTest,MandateClosureEventListenerTest' -Dsurefire.failIfNoSpecifiedTests=false` and `mvn -Pfast -pl modules/ndopify-mail -am test -Dtest='MailButtonTemplateTest,MailBodyResolverTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: PASS (the mail module scans every template's shared head and button classes).

- [ ] **Step 6: Run the endpoint tests** (with the local MySQL and SMTP) `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='CloseOfferCommissionEndpointTest,CancelMandateEndpointTest,FallThroughOfferEndpointTest,OfferCloseEndpointTest,DomainDependencyTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: PASS.

---

### Task 3: Verify the touched modules

- [ ] **Step 1:** From the repository root run `python3 ~/.bir/kit/scripts/verify.py format mail`, `python3 ~/.bir/kit/scripts/verify.py format server` and `python3 ~/.bir/kit/scripts/verify.py compile mail`, `python3 ~/.bir/kit/scripts/verify.py compile server`.
- [ ] **Step 2:** Run `python3 ~/.bir/kit/scripts/verify.py full mail`, then `python3 ~/.bir/kit/scripts/verify.py full server` (with the local MySQL and SMTP). Expected: the module suites, ktlint and the coverage gate pass.
- [ ] **Step 3:** Confirm the tree has no leftover `.bir/` record, no `GLOSSARY.md`, `PRODUCT.md`, `MEMORY.md` or `AGENTS.md` change; the developer adds `MEMORY.md` only if this story taught a lesson with no other home.

---

## QA

```yaml
- ac: AC1
  type: covered
  title: "At closing, each closed mandate records its agent's Earned commission from the deal's facts"
  note: EarnedCommissionRecorderTest pins the 245 000 x 12 at 8,33 % example (244 902 → 245 000 Commission, 123 000 share, 122 000 listing net, 368 000 buyer's-agent net), the sale base, the Offer's price as the base, the same-Agent close without a share and the half-up and 1 000 floor; CloseOfferCommissionEndpointTest pins the two rows from the closing endpoint (the co-brokered rental 6300 and the same-Agent sale 6301) and that a later price change leaves them frozen; EarnedCommissionRepositoryTest pins the read by mandate and the other Tenant's absence; OfferCloseServiceTest pins the recorder called in the closing transaction and not on a refusal.
- ac: AC2
  type: covered
  title: "A mandate with no rate records none, and a cancellation or a fall-through records nothing"
  note: EarnedCommissionRecorderTest pins a chat-onboarded listing with no contract (only the search mandate recorded, no share) and neither rate stating nothing; CloseOfferCommissionEndpointTest pins the no-rate closing 6300 and a refused closing (409, no row, no e-mail); CancelMandateEndpointTest and FallThroughOfferEndpointTest pin that a cancellation and a fall-through record no row and send no closure e-mail.
- ac: AC3
  type: manual
  title: "After the closing commits, each closed mandate's Agent receives one closure e-mail with their own figures"
  as: busy-agent
  start: "partner-central: /offers/<an accepted Offer whose search mandate is Under offer and whose owner accepted it>"
  steps:
    - Sign in as the Buyer's agent and open that accepted Offer
    - Click "Clôturer la location" (or "Clôturer la vente"), read the confirmation, then confirm the closing
    - Open the Buyer's agent's mailbox and the listing Agent's mailbox (two different agents on a co-brokered Deal), and read both closure e-mails
    - Open the Voir le mandat button of each e-mail
  expect:
    - Each e-mail's subject is "<tenant> : Votre mandat à <city> est clôturé · mandat <id>" with its own mandate number, and its preview names the city only
    - The Buyer's agent's e-mail opens with "Votre mandat de recherche n° <id> est clôturé.", the listing Agent's with "Votre mandat de vente n° <id> est clôturé." or "Votre mandat de mise en location n° <id> est clôturé."
    - Each lists Bien, Prix (or on a rental Loyer and Durée du bail), Clôturé le, its own Commission (rate — amount in bold primary), and on a co-brokered Deal Co-courtage 50 %, Part de co-courtage reçue (Buyer's agent) or due (listing Agent) and Commission nette, in bold primary
    - No other Agent's rate or Commission appears, there is no offer number nor mandate terms block, and no Customer receives an e-mail
    - Voir le mandat opens the recipient's closed mandate in Partner Central
  note: The sandbox mock answers the offer close with 501 and sends no closure e-mail; follow this script on TEST, with both agents' mailboxes readable. MandateClosureMailetTest, MandateClosureTemplateTest and CloseOfferCommissionEndpointTest pin the copy, the recipients and the send.
- ac: AC4
  type: covered
  title: "A same-agent close has no co-brokerage line, and a no-rate mandate gets the closure and the no-rate line"
  note: MandateClosureMailetTest and MandateClosureTemplateTest pin the same-Agent context (no Co-courtage, share or Commission nette line) and the no-rate copy (the percentage then "Aucune commission n'est stipulée sur ce mandat." without a Commission value); MandateClosureMailServiceTest pins the null commission passed for a mandate without a record; CloseOfferCommissionEndpointTest pins the same-Agent sale e-mails, the no-rate listing e-mail and the co-brokered Buyer's agent e-mail with the percentage alone and no share or net line.
- ac: AC5
  type: covered
  title: "A failed send is logged and never retried; a cancellation or a rolled-back closing sends no e-mail"
  note: MandateClosureEventListenerTest pins that a failing send is caught and logged in the Tenant context, never rethrown, and that both thread contexts are cleared; CloseOfferCommissionEndpointTest pins the closing committed with its records and no e-mail when the SMTP server is down (no retry job exists to try again); CancelMandateEndpointTest and FallThroughOfferEndpointTest pin no e-mail for a cancellation or a fall-through, and a refused closing (409) sends none.
```
