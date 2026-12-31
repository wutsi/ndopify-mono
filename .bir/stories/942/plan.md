# The Agent reads the recorded commission and co-brokerage share on a closed mandate: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**PRD:** PRD-009
**Story:** [#942](https://github.com/wutsi/ndopify-mono/issues/942) (`UI: yes`)
**Base:** d48b8139358c327f31b1fc06b3740e8474c408ac
**Builds on:** none
**Prototype (approved):** reused from PRD-009 — [`.bir/prd/009-closing-commission-email/prototype/partner-central/mandate.html`](../../prd/009-closing-commission-email/prototype/partner-central/mandate.html) (the closed Mandate page: the recorded *Commission* row and its sale/rental hint, the closed listing's recorded *Co-courtage* share, the no-rate and legacy-closure states); delta: none

**Stands on:** merged #520 (the one close path, `dealOfferId`), #427/#440/#525 (a Mandate's co-brokerage share, frozen once its listing is published, LISTING-only), #924 (a closed Mandate's main Offer line), #489/#516 (a closed listing's received offers), and the now-merged plans of its five former blockers: #941 (`T_EARNED_COMMISSION`, `EarnedCommissionEntity`, `EarnedCommissionRepository.findByMandateId`, `EarnedCommissionRecorder`), #940 (`CommissionAmounts`, `CoBrokerageEstimates` rounded, `MandateContractRules.commission`, `SandboxCommissions`, the standing prototype's `roundCommissionAmount`), #934/#935/#936 (the sandbox busy-Agent lease fixtures 3013–3026, listings 5113–5121, offers 9003–9009, `SandboxLeaseAgreements`, `searchByListingMandate`, `PhoneNumbers` in `MandateViews`), and #972 (`MandateService`'s `maxNewSearchesPerDay`). Paths below are relative to the repository root.

**Goal:** A CLOSED Mandate's *Commission* row reads the Earned commission recorded at its Closing (#941) instead of recomputing an estimate: the contract's rate, the rounded Commission amount and the hint (*Calculée sur le prix de vente final.* on a sale; *Calculée sur N mois du loyer convenu.* on a rental, N the Deal's recorded lease term); a CLOSED listing Mandate's *Co-courtage* row reads the Co-brokerage share recorded at closing, else the configured share rate alone; a chat-onboarded Mandate with no rate has no row and one closed before the record existed keeps its contract's rate alone, never recomputed; only the Mandate's Agent (or an admin) reads the record; the sandbox's busy Agent demonstrates the closed sale, rental, co-brokered, same-agent and no-rate Mandates with their recorded figures; no other Mandate-page change is made.

**Architecture:** `ndopify-dto` adds `EarnedCommission` (the recorded closing figures: rate, Commission, base, lease term, Co-brokerage rate, share, Earned commission) and `Mandate.earnedCommission`. `ndopify-server` maps the `T_EARNED_COMMISSION` row (#941) into it on `GET /v1/mandates/{id}` for the Mandate's Agent or an admin only (`MandateAccessService.canSeeCommission`, like `canSeeNationality`, never its Customer nor the agent it is only offered to); `MandateService.coBrokerage` answers the recorded Co-brokerage rate, share and base for a CLOSED listing Mandate (else the configured share rate alone), never the live estimate. `ndopify-partner-central`'s `MandateViews` builds a CLOSED Mandate's *Commission* row and hint from `Mandate.earnedCommission`, or from its contract's rate alone without a record, or none without a contract rate; the template, CSS and page scripts are unchanged. `ndopify-sandbox` adds the busy Agent's five closed Mandates with their recorded figures and their Deals (accepted closed Offers, SOLD/RENTED listings, accepted Matches), and lets a listing's Agent read a received Offer as the server does. No new endpoint, route, migration, template, CSS or JS rule.

**Tech Stack:** Kotlin, Spring Boot, JPA/Flyway (existing `T_EARNED_COMMISSION` from #941), Thymeleaf; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`, jsoup, `@SpringBootTest` in the sandbox; Maven.

**Spec:** the enriched body of story #942 (AC1–AC5, *Decisions*, *Dependencies, risks and assumptions*, *Out of scope*) and the approved PRD-009 prototype `.bir/prd/009-closing-commission-email/prototype/partner-central/mandate.html` (its closed states).

## File Structure

| File | Change |
| --- | --- |
| `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/EarnedCommission.kt` | New: the recorded Earned commission of a closed Mandate, as its Agent reads it |
| `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/Mandate.kt` | Add `earnedCommission: EarnedCommission?` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateAccessService.kt` | Add `canSeeCommission(mandate)` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mapper/MandateMapper.kt` | Map `EarnedCommissionEntity?` to `Mandate.earnedCommission` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt` | Inject `EarnedCommissionRepository`; add `earnedCommission(mandate)`; `coBrokerage(mandate)` reads the record for a CLOSED listing |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt` | `get` passes the record to the mapper for the Mandate's Agent (or an admin) only |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt` | CLOSED Mandate's Commission row and hint from the record, rate alone without a record; helpers `recordedCommission`, `recordedCommissionHint`, `rateOnly` |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateView.kt` | KDoc of `commission` / `commissionHint` |
| `docs/prototype/partner-central/v2/assets/js/partner-central.js` | Fold only #942's delta from the PRD-009 prototype: closed samples 322/324/325, `RECORDED_COMMISSIONS`, `recordedCommissionOf`, the CLOSED branches of `renderTerms` and `renderCoBrokerage`, offers 8080–8082, `closed-sale` sample handling |
| `docs/prototype/partner-central/v2/README.md` | Fold only #942's row and `## To review #942` note |
| `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxMandates.kt` | The busy Agent's five closed Mandates, the other Agent's three counterpart Mandates, their contracts (where stated), assignments, recorded figures and co-brokerage entries |
| `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxListings.kt` | Four closed listings (5122–5125) and four accepted Matches (6027–6030), appended |
| `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxVisitsAndOffers.kt` | Four closed accepted Offers (9010–9013), appended |
| `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/endpoint/VisitOfferAccess.kt` | `readOffer` also admits the listing's Agent for a received Offer (as `OfferService.find`); its class KDoc updated |
| `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/endpoint/OfferEndpoints.kt` | KDoc only: its home `received` sentence no longer matches the world (behaviour unchanged) |
| Tests | `MandateAccessServiceTest`, `MandateMapperTest`, `MandateServiceTest`, `GetMandateEndpointTest` (+ `GetMandateEndpoint.sql`), `GetMandateCoBrokerageEndpointTest` (+ `GetMandateCoBrokerageEndpoint.sql`), `MandateViewsTest`, `MandateTemplateTest`, `SandboxMandatesTest`, `SandboxListingsTest`, `SandboxVisitsAndOffersTest`, `MandateEndpointsTest`, `MandatePageReadsTest`, `OfferEndpointsTest` |

Paths under `.../` in the tests column shorten `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/`.

## Global Constraints

- **SOC-1, SOC-4, KISS-1, KISS-5, DRY-1, DRY-2, YAGNI-1, DEEP-1, DEEP-5.** The recorded closing figures have one client contract (`EarnedCommission`, mapped in `MandateMapper.toEarnedCommission` once) and one server read (`MandateService.earnedCommission` / `coBrokerage` read #941's record; the live estimate is never recomputed on a closed Mandate). The *Commission* row's wording lives once in `MandateViews`; the *Co-courtage* row keeps its existing `CoBrokerage` read and `CoBrokerageLabels`. No new endpoint, DTO field on `MandateSummary`, migration, configuration key, template, CSS, JS rule or component.
- **API-3, API-4, API-6.** The new `Mandate.earnedCommission` is optional and additive (a wire-compatible DTO change: an older server omits it, an older client ignores it); no new route (`routes.txt` unchanged); no new `ErrorCode`; the existing 200/403/404 answers and their order are unchanged. `GET /v1/mandates/{id}/co-brokerage` keeps its shape (`rate`, `amount`, `base`) and its LISTING-only 400.
- **DATA-3, TEN-1, TEN-2, TEN-6.** No schema change; the read goes through `EarnedCommissionRepository.findByMandateId` (Hibernate's tenant filter, #941); no hand-written tenant predicate; another Tenant's record is never found (the repository test already pins the filter); the endpoint tests hold one Tenant's rows.
- **SEC-1, SEC-2, SEC-4, SEC-5, PRIV-2, PRIV-13, PRIV-19.** `earnedCommission` is returned to the Mandate's Agent or an admin only: null for its Customer (who reads `GET /v1/mandates/{id}`) and for the agent it is only offered to (`MandateAccessService.canSeeCommission`, tested); the sandbox figures are synthetic (`(démo)` customers, `@demo.invalid`, `XAF` amounts, dates relative to `SandboxWorld`). No log line or error message carries an amount or a rate.
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-8.** A failing test first; every criterion has an `AC<n>` test at its level: server unit (`MandateAccessServiceTest`, `MandateMapperTest`, `MandateServiceTest`) and endpoint tests (`GetMandateEndpointTest`, `GetMandateCoBrokerageEndpointTest` against MySQL); Partner Central view and template tests (`MandateViewsTest`, `MandateTemplateTest`); sandbox world and endpoint tests (`SandboxMandatesTest`, `SandboxListingsTest`, `SandboxVisitsAndOffersTest`, `MandateEndpointsTest`, `MandatePageReadsTest`, `OfferEndpointsTest`).
- **DOC-2, DOC-3, DOC-4.** KDoc says what the row and the record are and the non-obvious rules (why a closed Mandate never recomputes, who reads the record); French UI copy, English code, comments and docs; no `AGENTS.md`, `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, `docs/references/design/` or `MEMORY.md` edit.
- **WEB-1, WEB-2, WEB-3, WEB-5, A11Y-2, A11Y-3, DS-2, DS-3, DS-4, DS-5.** The page stays server-rendered and works without JavaScript; the recorded row reuses the existing *Commission* row (`[data-terms-commission]`, `[data-terms-commission-hint]`, `.hint.terms__hint`) and *Co-courtage* row (`[data-co-brokerage-value]`) with their existing compact money and no-break spaces; French copy verbatim from the approved prototype (*Commission*, *Co-courtage*, *Calculée sur le prix de vente final.*, *Calculée sur N mois du loyer convenu.*, *Le contrat n'a pas été envoyé.*); amounts and rates through `TenantFormatter` / `MandateRates`; no new component, variant, token, CSS or JS.
- **Exact wording kept:** `8,33 % — 245K FCFA` (`Montant` in `TenantFormatter.compactMoney`, `\u00A0—\u00A0`); *Calculée sur le prix de vente final.*; *Calculée sur 12 mois du loyer convenu.*; `5 % du prix de vente`; `8,33 % du loyer total sur la durée du bail signé`; *Le contrat n'a pas été envoyé.*; *Votre co-courtage* / `50 % — 150K FCFA (sur 3,6M FCFA)`; no *frais de service*.
- **Do not change:** the live Commission and Co-brokerage estimates of an open or cancelled Mandate (#940); the closure e-mails and the closing record (#941); the *Ma performance* commissions total (#943); closing, offer, contract or rate rules; the Mandate template, CSS and page scripts; the co-brokerage page, received-offer pages, contract send page, home and mandate cards; `ndopify-mail`, `ndopify-web`, `ndopify-esignature`, `ndopify-web-core`, `ndopify-cli`; any existing busy-Agent persona state, the lease fixtures (mandates 3013–3026, listings 5113–5121, offers 9003–9009) or `OTHER_MANDATES` / `PUBLIC_SITE_MANDATES` / `OTHER_LISTINGS` / `PUBLIC_SITE_LISTINGS` lists.

## Review Focus

- **Recorded, never recomputed.** On a CLOSED Mandate the *Commission* row reads `Mandate.earnedCommission` — its `rate` and `commission` (the Mandate's own rounded Commission), not `commissionRate × the Mandate's own base`; the sandbox's closed rental search 3033 (budget `200 000`/month, accepted rent `245 000`, record `245 000`) and the closed sale (mandate price `250M`, accepted price `240M`, record `12 000 000`) show the difference. The hint on a rental uses the record's `leaseTerm` (the Deal's), not the Mandate's own `leaseTerm`. `MandateViews` must read the row from the record even when the contract read failed (a closed Mandate's contract is a secondary read); a legacy close (no record, contract rate present) shows the rate alone and no hint; no contract rate at all shows no row.
- **One figure, read everywhere.** `MandateService.coBrokerage` never calls `CoBrokerageEstimates.of` for a CLOSED listing Mandate: it answers the record's `coBrokerageRate`, `coBrokerageShare` and `base` when a share was recorded, else `CoBrokerage(mandate.coBrokerageRate)` (rate alone, no amount nor base) — a same-Agent close (record with `coBrokerageShare` null) and a legacy close (no record) included. The *Co-courtage* row's `Modifier` is absent on a CLOSED Mandate (existing `editable` rule); the row stays a secondary read (failing, the section is left out).
- **The read gate.** `GET /v1/mandates/{id}` returns `earnedCommission` to the Mandate's Agent and an admin only: `MandateAccessService.canSeeCommission` is false for its Customer, the agent it is only offered to and another agent; `MandateService.earnedCommission` returns null for any status but CLOSED (so an APPROVED/MANDATE with a stale row never exposes it). Never gate by the DTO's presence alone; test both the endpoint (agent reads, customer null) and the predicate (admin/agent/customer/pending/other).
- **The domain boundary.** The DTO change is additive and optional (`EarnedCommission` defaults on every field, `Mandate.earnedCommission` default null); `MandateMapper.toMandate` keeps its signature through a defaulted parameter; `MandateService`'s new constructor dependency is `EarnedCommissionRepository` (#941, `mandate.server.dao`), no new dependency direction.
- **Sandbox truthfulness and immutability.** The five closed Mandates of the busy Agent (3027, 3028, 3029, 3031, 3033) are appended without touching 3001–3026 or the other Agent's fixtures; each has its Deal's closed Offer (`OWNER_APPROVED`, `closedAt`, `OfferCloseReason.DEAL_CLOSED`), its SOLD/RENTED listing and (for listings) its accepted Match, so no closed page shows *Offre indisponible* or an empty history that cannot happen; the listing's Agent reads its received Offer (`VisitOfferAccess.readOffer`, mirroring `OfferService.find`'s listing-agent gate on `RECEIVED`); the side of a co-brokered or no-rate Deal that belongs to the other Agent (3030, 3032, 3034) stays unreadable to the busy Agent (403) and has no contract in the world; listings 5122–5125 go **last** in `SandboxListings.listings` (the photos rotate by position) and their photos keep unique ids; no existing sample or count changes except the lists that now include the new ids (`Mes mandats` ended, the home's sent offers, matches, and each listing's received-offer thread; the home's `received` stays unbuilt, its KDoc updated in Task 3).
- **The standing prototype fold.** Copy only #942's delta from `git show origin/bir:.bir/prd/009-closing-commission-email/prototype/partner-central/assets/js/partner-central.js` into `docs/prototype/partner-central/v2/assets/js/partner-central.js`: the samples 322/324/325, `RECORDED_COMMISSIONS` (it calls #940's `roundCommissionAmount`, already folded), `recordedCommissionOf`, the CLOSED branches of `renderTerms` and `renderCoBrokerage`, offers 8080–8082, and in the existing `closed-sale` sample block the `MANDATES[id].party === "bailleur"` guard around `state.closedListingId` plus `saveState(id, state)` (the rest of the block, `CLOSED_SAMPLES` included, is already in the standing prototype). Do **not** copy #940's `roundCommissionAmount` and its call sites (in place already), #943's `performance.html` / `performance.css` / performance fixtures, the PRD's `mandate.html` / CSS or `README.html`; never revert #934–#936's or #940's README rows.
- **Shared files with #934–#936 and #940 (all merged).** Keep their sandbox fixtures (mandates 3013–3026, listings 5113–5121, offers 9003–9009, `SandboxLeaseAgreements`) and their tests' expectations, appending the new fixtures after them so the photo rotation (by position in `SandboxListings.listings`) and the existing lists stay intact; `MandateViews.kt`'s `commission` already uses #940's `MandateContractRules.commission` and its `contact` uses #934–#936's `PhoneNumbers` — only the CLOSED wiring and the new helpers are added; `MandateViewsTest` / `MandateTemplateTest` keep #940's rounded examples green; `MandateService` keeps #972's `@param:Value` parameters and `MandateServiceTest.service(...)` passes them.

---

### Task 1: The DTO and the server's recorded-commission read (`ndopify-dto`, `ndopify-server`)

**Files:**
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/EarnedCommission.kt`
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/Mandate.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateAccessService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mapper/MandateMapper.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateAccessServiceTest.kt`, `.../mandate/server/mapper/MandateMapperTest.kt`, `.../mandate/server/service/MandateServiceTest.kt`, `.../mandate/server/endpoint/GetMandateEndpointTest.kt`, `.../mandate/server/endpoint/GetMandateCoBrokerageEndpointTest.kt`, fixtures `modules/ndopify-server/src/test/resources/db/test/mandate/GetMandateEndpoint.sql`, `.../GetMandateCoBrokerageEndpoint.sql`

**Interfaces:**
- Consumes: #941 merged — `EarnedCommissionEntity` (fields `mandateId`, `agentId`, `listingType`, `closedAt`, `commissionRate: BigDecimal`, `base: Long`, `leaseTerm: Int?`, `currencyCode: String`, `commissionAmount: Long`, `coBrokerageRate: Int?`, `coBrokerageShare: Long?`, `earnedAmount: Long`), `EarnedCommissionRepository.findByMandateId(mandateId: Long): EarnedCommissionEntity?` (`mandate.server.dao`) and `T_EARNED_COMMISSION` (migration `V65_0`); #940 merged (`CommissionAmounts` is not called here — the record is already rounded); existing `MandateEntity`, `MandateMapper.toMandate`, `MandateAccessService`, `MandateEndpoints.get`, `MandateService.coBrokerage`, and `MandateService`'s constructor with #972's `@param:Value` parameters (`coBrokerageRate`, `maxNewSearchesPerDay`).
- Produces: `EarnedCommission(rate: Double, commission: Money, base: Money, leaseTerm: Int?, coBrokerageRate: Int?, coBrokerageShare: Money?, earned: Money)` in `com.wutsi.ndopify.mandate.dto`; `Mandate.earnedCommission: EarnedCommission? = null`; `MandateAccessService.canSeeCommission(mandate: MandateEntity): Boolean`; `MandateMapper.toMandate(..., earnedCommission: EarnedCommissionEntity? = null)` and `MandateMapper.toEarnedCommission(entity: EarnedCommissionEntity): EarnedCommission`; `MandateService.earnedCommission(mandate: MandateEntity): EarnedCommissionEntity?`; `MandateService(private ..., earnedCommissionDao: EarnedCommissionRepository, ...)` (added after `maxNewSearchesPerDay`); `MandateService.coBrokerage(mandate)` answering the recorded share on a CLOSED listing.
- Weighed against: a new endpoint `GET /v1/mandates/{id}/commission` (rejected: a new route, client and sandbox route for a field the mandate read already serves); putting the record only in `CoBrokerage` (rejected: the *Commission* row is on every Mandate, not only listings, and `CoBrokerage` is LISTING-only, 400 on a search); returning `earnedCommission` to every caller of `GET /v1/mandates/{id}` (rejected: the Customer reads its own Mandate; PRD-009 §7 keeps an Agent's earnings its own); recomputing on read (rejected: PRD-009 D1/D10, the record is the one figure).

**Steps:**
- [ ] **Step 1: Write the failing server tests first.**

Add to `MandateAccessServiceTest` (imports `AssignmentStatus` already there):

```kotlin
    @Test
    fun `canSeeCommission - admin`() {
        doReturn(true).whenever(callerService).isAdmin(principal)

        assertTrue(service.canSeeCommission(mandate))
    }

    @Test
    fun `canSeeCommission - the mandate's agent`() {
        caller(partyId = 200L)

        assertTrue(service.canSeeCommission(mandate))
    }

    @Test
    fun `canSeeCommission - not its customer`() {
        caller(partyId = 100L)

        assertFalse(service.canSeeCommission(mandate))
    }

    @Test
    fun `canSeeCommission - not the agent it's only offered to`() {
        caller(partyId = 300L)
        doReturn(true).whenever(assignmentDao).existsByMandateAndAgentIdAndStatus(mandate, 30L, AssignmentStatus.PENDING)

        assertFalse(service.canSeeCommission(mandate))
    }
```

Add to `MandateMapperTest` (imports `com.wutsi.ndopify.mandate.server.domain.EarnedCommissionEntity`, `java.math.BigDecimal` and `com.wutsi.ndopify.refdata.dto.Money`):

```kotlin
    @Test
    fun `maps the recorded Earned commission`() {
        val record = EarnedCommissionEntity(
            mandateId = 1L,
            agentId = 20L,
            listingType = ListingType.RENTAL,
            commissionRate = BigDecimal("8.33"),
            base = 2_940_000,
            leaseTerm = 12,
            currencyCode = "XAF",
            commissionAmount = 245_000,
            coBrokerageRate = 50,
            coBrokerageShare = 123_000,
            earnedAmount = 368_000,
        )

        val commission = mapper.toMandate(MandateEntity(id = 1L, status = MandateStatus.CLOSED), earnedCommission = record)
            .earnedCommission!!

        assertEquals(8.33, commission.rate)
        assertEquals(Money(245_000, "XAF"), commission.commission)
        assertEquals(Money(2_940_000, "XAF"), commission.base)
        assertEquals(12, commission.leaseTerm)
        assertEquals(50, commission.coBrokerageRate)
        assertEquals(Money(123_000, "XAF"), commission.coBrokerageShare)
        assertEquals(Money(368_000, "XAF"), commission.earned)
    }

    @Test
    fun `no recorded Earned commission when none is given`() {
        assertNull(mapper.toMandate(MandateEntity(id = 1L, status = MandateStatus.CLOSED)).earnedCommission)
    }
```

Add to `MandateServiceTest`: the mock `private val earnedCommissionDao = mock<EarnedCommissionRepository>()` and pass `earnedCommissionDao = earnedCommissionDao` in the existing `service(coBrokerageRate = 50, maxNewSearchesPerDay = 3)` helper (which already passes those two named arguments); then (imports `CoBrokerage`, `EarnedCommissionEntity`, `EarnedCommissionRepository`, `java.math.BigDecimal`):

```kotlin
    @Test
    fun `AC2 - a closed listing's co-brokerage reads its recorded share`() {
        val mandate = MandateEntity(
            id = 1L,
            status = MandateStatus.CLOSED,
            mandateType = MandateType.LISTING,
            listingType = ListingType.RENTAL,
            contractId = "c-1",
            price = 300_000,
            leaseTerm = 12,
            currencyCode = "XAF",
            coBrokerageRate = 50,
        )
        doReturn(
            EarnedCommissionEntity(
                mandateId = 1L,
                agentId = 20L,
                listingType = ListingType.RENTAL,
                commissionRate = BigDecimal("8.33"),
                base = 3_600_000,
                leaseTerm = 12,
                currencyCode = "XAF",
                commissionAmount = 300_000,
                coBrokerageRate = 50,
                coBrokerageShare = 150_000,
                earnedAmount = 150_000,
            ),
        ).whenever(earnedCommissionDao).findByMandateId(1L)

        assertEquals(
            CoBrokerage(50, Money(150_000, "XAF"), Money(3_600_000, "XAF")),
            service.coBrokerage(mandate),
        )
    }

    @Test
    fun `AC2 - a closed listing with no recorded share reads the share rate alone`() {
        val mandate = MandateEntity(
            id = 1L,
            status = MandateStatus.CLOSED,
            mandateType = MandateType.LISTING,
            listingType = ListingType.SALE,
            contractId = "c-1",
            price = 250_000_000,
            currencyCode = "XAF",
            coBrokerageRate = 40,
        )
        doReturn(
            EarnedCommissionEntity(
                mandateId = 1L,
                agentId = 20L,
                listingType = ListingType.SALE,
                commissionRate = BigDecimal("5"),
                base = 240_000_000,
                currencyCode = "XAF",
                commissionAmount = 12_000_000,
                earnedAmount = 12_000_000,
            ),
        ).whenever(earnedCommissionDao).findByMandateId(1L)

        assertEquals(CoBrokerage(40), service.coBrokerage(mandate))
    }

    @Test
    fun `AC2 - a closed listing with no record reads the share rate alone`() {
        val mandate = MandateEntity(
            id = 1L,
            status = MandateStatus.CLOSED,
            mandateType = MandateType.LISTING,
            listingType = ListingType.SALE,
            contractId = "c-1",
            price = 250_000_000,
            currencyCode = "XAF",
            coBrokerageRate = 50,
        )
        doReturn(null).whenever(earnedCommissionDao).findByMandateId(1L)

        assertEquals(CoBrokerage(50), service.coBrokerage(mandate))
    }

    @Test
    fun `AC4 - the recorded commission is read only for a closed mandate`() {
        val record = EarnedCommissionEntity(mandateId = 1L, agentId = 20L)
        doReturn(record).whenever(earnedCommissionDao).findByMandateId(1L)

        assertEquals(record, service.earnedCommission(MandateEntity(id = 1L, status = MandateStatus.CLOSED, agentId = 20L)))
        assertNull(service.earnedCommission(MandateEntity(id = 1L, status = MandateStatus.APPROVED, agentId = 20L)))
        verify(earnedCommissionDao).findByMandateId(1L) // Once: the open mandate queried nothing
    }
```

Add to `GetMandateEndpoint.sql` (after the closed mandate 5 insert, before `T_ASSIGNMENT`):

```sql
-- #942: mandate 5's recorded Earned commission (the co-brokered rental: 245 000 x 12 at 8.33 %, 50 % share)
INSERT INTO T_EARNED_COMMISSION(
    tenant_id, mandate_id, agent_id, listing_type, closed_at, commission_rate, base, lease_term,
    currency_code, commission_amount, co_brokerage_rate, co_brokerage_share, earned_amount
) VALUES
    (1, 5, 20, 'RENTAL', '2026-12-01 00:00:00', 8.33, 2940000, 12, 'XAF', 245000, 50, 123000, 368000);
```

Add to `GetMandateEndpointTest`:

```kotlin
    @Test
    fun `AC4 - a closed mandate's agent reads its recorded Earned commission`() {
        userId = 15L // Agent 20, mandate 5's

        val recorded = get(5).earnedCommission!!

        assertEquals(8.33, recorded.rate)
        assertEquals(Money(245_000, "XAF"), recorded.commission)
        assertEquals(Money(2_940_000, "XAF"), recorded.base)
        assertEquals(12, recorded.leaseTerm)
        assertEquals(50, recorded.coBrokerageRate)
        assertEquals(Money(123_000, "XAF"), recorded.coBrokerageShare)
        assertEquals(Money(368_000, "XAF"), recorded.earned)
    }

    @Test
    fun `AC4 - the mandate's customer reads no recorded commission`() {
        userId = 13L // Customer 10, mandate 5's customer

        val mandate = get(5)

        assertEquals(MandateStatus.CLOSED, mandate.status)
        assertNull(mandate.earnedCommission)
    }

    @Test
    fun `AC4 - an open mandate has no recorded commission`() {
        userId = 15L

        assertNull(get(3).earnedCommission)
    }
```

Extend `GetMandateCoBrokerageEndpoint.sql` with two closed listing mandates (10: closed before the record existed; 11: a same-Agent close, its configured share 40 and a record without a share) and the records of mandates 3 and 11:

```sql
-- #942: a CLOSED listing mandate reads its recorded Co-brokerage share. 3: co-brokered, recorded share 750 000 on 30M;
-- 10: closed before the record existed (no record); 11: a same-Agent close (recorded without a share, configured share 40)
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, contract_id, status, mandate_type, listing_type, city_id, property_type,
    rooms, price, price_periodicity_type, currency_code, final_price, co_brokerage_rate, version,
    created_at, modified_at
) VALUES
    (10, 1, 10, 20, 'c-3', 'CLOSED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', 30000000, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (11, 1, 10, 20, 'c-3', 'CLOSED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', 30000000, 40, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00');

INSERT INTO T_EARNED_COMMISSION(
    tenant_id, mandate_id, agent_id, listing_type, closed_at, commission_rate, base, lease_term,
    currency_code, commission_amount, co_brokerage_rate, co_brokerage_share, earned_amount
) VALUES
    (1, 3, 20, 'SALE', '2024-06-10 00:00:00', 5.00, 30000000, NULL, 'XAF', 1500000, 50, 750000, 750000),
    (1, 11, 20, 'SALE', '2024-06-10 00:00:00', 5.00, 30000000, NULL, 'XAF', 1500000, NULL, NULL, 1500000);
```

In `GetMandateCoBrokerageEndpointTest`, replace `get - a closed sale uses the final price` (the live estimate) with the three recorded cases:

```kotlin
    @Test
    fun `AC2 - a closed listing reads its recorded Co-brokerage share`() {
        val offer = offer(3)

        assertEquals(50, offer.rate)
        assertEquals(750_000, offer.amount!!.amount)
        assertEquals(30_000_000, offer.base!!.amount)
    }

    @Test
    fun `AC2 - a closed listing with no record has the share alone`() {
        val offer = offer(10)

        assertEquals(50, offer.rate)
        assertNull(offer.amount)
        assertNull(offer.base)
    }

    @Test
    fun `AC2 - a same-Agent close has the share alone`() {
        val offer = offer(11)

        assertEquals(40, offer.rate)
        assertNull(offer.amount)
        assertNull(offer.base)
    }
```

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateAccessServiceTest,MandateMapperTest,MandateServiceTest,GetMandateEndpointTest,GetMandateCoBrokerageEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false` (with the local MySQL). Expected: the new tests fail (classes do not compile until Step 3).

- [ ] **Step 3: Implement the DTO and the server reads.**

Create `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/EarnedCommission.kt`:

```kotlin
package com.wutsi.ndopify.mandate.dto

import com.wutsi.ndopify.refdata.dto.Money

/**
 * The Earned commission a Mandate recorded at its Closing (#941, PRD-009 §5.1), read on a closed Mandate (#942): the
 * Mandate contract's Commission [rate], the Mandate's own rounded [commission] on the Deal's [base], the Deal's
 * [leaseTerm] on a rental, the Deal's [coBrokerageRate] and the listing Mandate's [coBrokerageShare] when two Agents
 * shared the Deal, and the Agent's [earned] commission (its own [commission] less the share it owes, or plus the share
 * it receives). Returned to the Mandate's Agent only (and an admin): never to its Customer nor to the Agent it is only
 * offered to.
 */
data class EarnedCommission(
    /** The Mandate contract's Commission rate, in %, as the contract states it (e.g. 8.33). */
    val rate: Double = 0.0,
    /** The Mandate's own Commission, rounded half-up to the nearest 1 000, in the Mandate's currency. */
    val commission: Money = Money(),
    /** The Deal's base: the accepted Offer's final sale price, or on a rental its rent × its lease term. */
    val base: Money = Money(),
    /** The Deal's lease term in months on a rental; null on a sale. */
    val leaseTerm: Int? = null,
    /** The Deal's Co-brokerage rate, in %, when two Agents shared the Deal; null otherwise. */
    val coBrokerageRate: Int? = null,
    /** The Co-brokerage share the listing Mandate's Agent owes, when one was recorded; null otherwise. */
    val coBrokerageShare: Money? = null,
    /** The Agent's Earned commission: its own Commission less the share it owes, or plus the share it receives. */
    val earned: Money = Money(),
)
```

In `Mandate.kt`, add after the deprecated `dealOutside` field, before `cancellationCode`:

```kotlin
    /**
     * The Earned commission recorded for a CLOSED Mandate at its Closing (#941, PRD-009 §5.1), read by its Agent
     * (#942); null when the Mandate is not closed, recorded none (closed before the record existed, or its contract
     * states no rate), or the caller may not read the Agent's earnings (its Customer, the agent it's only offered to).
     */
    val earnedCommission: EarnedCommission? = null,
```

In `MandateAccessService`, add after `canSeeNationality`:

```kotlin
    /**
     * Whether the caller may read a Mandate's recorded closing commission (#942, PRD-009 §7: an Agent's earnings are
     * its own): an admin, or the Mandate's agent. Never its customer, nor the agent it's only offered to.
     */
    fun canSeeCommission(mandate: MandateEntity): Boolean {
        val principal = callerService.getPrincipal()
        if (callerService.isAdmin(principal)) {
            return true
        }
        val agentId = findAgentId(principal)
        return agentId != null && mandate.agentId == agentId
    }
```

In `MandateMapper`, add the parameter `earnedCommission: EarnedCommissionEntity? = null` to `toMandate`, map `earnedCommission = earnedCommission?.let { toEarnedCommission(it) }` after `dealOutside` and before `cancellationCode`, and add (imports `EarnedCommission`, `EarnedCommissionEntity`):

```kotlin
    /**
     * The recorded closing figures (#941, PRD-009 §7) as a closed Mandate's Agent reads them (#942): the contract's
     * Commission rate, the Mandate's own rounded Commission, the Deal's base and lease term, the Co-brokerage rate and
     * share when two Agents shared the Deal, and the Earned commission.
     */
    fun toEarnedCommission(entity: EarnedCommissionEntity): EarnedCommission {
        val currency = entity.currencyCode
        return EarnedCommission(
            rate = entity.commissionRate.toDouble(),
            commission = Money(entity.commissionAmount, currency),
            base = Money(entity.base, currency),
            leaseTerm = entity.leaseTerm,
            coBrokerageRate = entity.coBrokerageRate,
            coBrokerageShare = entity.coBrokerageShare?.let { Money(it, currency) },
            earned = Money(entity.earnedAmount, currency),
        )
    }
```

In `MandateService`: add the constructor parameter `private val earnedCommissionDao: EarnedCommissionRepository,` as the last parameter, after `maxNewSearchesPerDay` (the two `@param:Value` parameters `coBrokerageRate` and `maxNewSearchesPerDay` stay where they are), and replace `coBrokerage(mandate)` with (adding `earnedCommission` before it; import `EarnedCommissionRepository`):

```kotlin
    /**
     * The Earned commission a CLOSED Mandate recorded at Closing (#941, PRD-009 §5.1); null on any other Mandate or one
     * with no record (closed before the record existed, or its contract states no Commission rate).
     */
    fun earnedCommission(mandate: MandateEntity): EarnedCommissionEntity? =
        if (mandate.status == MandateStatus.CLOSED) {
            earnedCommissionDao.findByMandateId(mandate.id ?: return null)
        } else {
            null
        }

    /**
     * The LISTING mandate's co-brokerage offer (the caller runs [ensureIsListing] first). Open: its contract's success
     * commission on the base the mandate names (a sale's price, or a rental's rent × its lease term) times its share;
     * the share alone when one of them is unknown, never a computed zero for a missing figure. CLOSED (#942): the
     * Co-brokerage rate and share recorded at Closing when the Deal was co-brokered and the listing stated a rate,
     * else the configured share rate alone (a same-Agent close, a legacy close) — never a recomputed estimate.
     */
    fun coBrokerage(mandate: MandateEntity): CoBrokerage {
        if (mandate.status == MandateStatus.CLOSED) {
            val recorded = earnedCommission(mandate)
            val share = recorded?.coBrokerageShare
            return if (recorded != null && share != null) {
                CoBrokerage(
                    rate = recorded.coBrokerageRate ?: mandate.coBrokerageRate,
                    amount = Money(share, recorded.currencyCode),
                    base = Money(recorded.base, recorded.currencyCode),
                )
            } else {
                CoBrokerage(mandate.coBrokerageRate)
            }
        }
        val contract = mandate.contractId?.let { contractService.findByIdOrNull(it) }
        val base = CoBrokerageEstimates.base(mandate.listingType, mandate.price, mandate.leaseTerm, mandate.finalPrice)
        return CoBrokerageEstimates.of(
            mandate.coBrokerageRate,
            contract?.successCommissionRate?.toDouble(),
            base,
            mandate.currencyCode,
        )
    }
```

In `MandateEndpoints.get`, pass the record inside the `mapper.toMandate(...)` call:

```kotlin
        return GetMandateResponse(
            mandate = mapper.toMandate(
                entity = mandate,
                visitFee = service.visitFee(mandate),
                tenantCountry = tenantCountry(),
                withNationality = access.canSeeNationality(mandate), // Never the agent it's only offered to
                earnedCommission = if (access.canSeeCommission(mandate)) service.earnedCommission(mandate) else null,
            )
        )
```

- [ ] **Step 4: Run** `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateAccessServiceTest,MandateMapperTest,MandateServiceTest,GetMandateEndpointTest,GetMandateCoBrokerageEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: PASS (with the local MySQL). Confirm `GetMandateCoBrokerageEndpointTest`'s other cases stay green (the open estimates from #940, unchanged).

---

### Task 2: Partner Central's closed-Mandate terms and the standing prototype fold (`ndopify-partner-central`, `docs/prototype/partner-central/v2`)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt`, `MandateView.kt`
- Fold: `docs/prototype/partner-central/v2/assets/js/partner-central.js`, `docs/prototype/partner-central/v2/README.md`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViewsTest.kt`, `.../MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `Mandate.earnedCommission` (`EarnedCommission`, Task 1); #940 merged (`MandateContractRules.commission(rate, base)`) and the existing `MandateViews.commission(mandate, rate, formatter)` / `commissionHint(mandate)`; `MandateRates.format(rate, separator)`; `TenantFormatter.compactMoney(amount, currency)`; the existing template rows (`[data-terms-commission]`, `[data-terms-commission-hint]`).
- Produces: `MandateViews.of`'s `commission` / `commissionHint` for a CLOSED Mandate: the record's `MandateRates.format(rate) + " %\u00A0—\u00A0" + compactMoney(commission)` and the hint, or the contract's rate alone (`rateOnly`) without a hint, or null without a rate. No signature change.
- Weighed against: reading the record in the template or a script (rejected: the page is server-rendered; the template already renders `m.commission` / `m.commissionHint`); building the *Co-courtage* row from `Mandate.earnedCommission` in Partner Central (rejected: the configured share rate for a no-share close still comes from `GET /v1/mandates/{id}/co-brokerage`, whose server side now answers the record).

**Steps:**
- [ ] **Step 1: Write the failing Partner Central tests first.**

Add to `MandateViewsTest` (import `EarnedCommission`):

```kotlin
    @Test
    fun `AC1 - a closed rental's commission reads its recorded Commission and the deal's lease term`() {
        val view = view(
            APPROVED.copy(
                status = MandateStatus.CLOSED,
                listingType = ListingType.RENTAL,
                price = Money(200_000, "XAF", PeriodicityType.MONTHLY),
                leaseTerm = 12,
                finalPrice = 300_000,
                earnedCommission = EarnedCommission(
                    rate = 8.33,
                    commission = Money(245_000, "XAF"),
                    base = Money(2_940_000, "XAF"),
                    leaseTerm = 12,
                ),
            ),
            contract = CONTRACT.copy(commissionRate = 8.33),
        )

        // The record's 245 000, never 8,33 % of the mandate's own 200 000 x 12 (199 920 -> 200 000)
        assertEquals("8,33 %\u00A0—\u00A0" + FORMATTER.compactMoney(245_000, "XAF"), view.commission)
        assertEquals("Calculée sur 12\u00A0mois du loyer convenu.", view.commissionHint)
    }

    @Test
    fun `AC1 - a closed sale's commission reads its recorded Commission on the final sale price`() {
        val view = view(
            APPROVED.copy(
                status = MandateStatus.CLOSED,
                listingType = ListingType.SALE,
                price = Money(250_000_000, "XAF", PeriodicityType.NONE),
                earnedCommission = EarnedCommission(
                    rate = 5.0,
                    commission = Money(12_000_000, "XAF"),
                    base = Money(240_000_000, "XAF"),
                ),
            ),
            contract = CONTRACT.copy(commissionRate = 5.0),
        )

        assertEquals("5 %\u00A0—\u00A0" + FORMATTER.compactMoney(12_000_000, "XAF"), view.commission)
        assertEquals("Calculée sur le prix de vente final.", view.commissionHint)
    }

    @Test
    fun `AC1 - the recorded commission reads even when the contract cannot be loaded`() {
        val view = view(
            APPROVED.copy(
                status = MandateStatus.CLOSED,
                listingType = ListingType.RENTAL,
                leaseTerm = 12,
                earnedCommission = EarnedCommission(
                    rate = 8.33,
                    commission = Money(245_000, "XAF"),
                    leaseTerm = 12,
                ),
            ),
            contract = null,
        )

        assertEquals("8,33 %\u00A0—\u00A0" + FORMATTER.compactMoney(245_000, "XAF"), view.commission)
        assertEquals("Calculée sur 12\u00A0mois du loyer convenu.", view.commissionHint)
    }

    @Test
    fun `AC3 - a closed mandate with no record keeps its contract rate alone`() {
        val rental = view(
            APPROVED.copy(status = MandateStatus.CLOSED, listingType = ListingType.RENTAL),
            contract = CONTRACT.copy(commissionRate = 8.33),
        )
        assertEquals("8,33 % du loyer total sur la durée du bail signé", rental.commission)
        assertNull(rental.commissionHint)

        val sale = view(
            APPROVED.copy(
                status = MandateStatus.CLOSED,
                listingType = ListingType.SALE,
                price = Money(250_000_000, "XAF", PeriodicityType.NONE),
            ),
            contract = CONTRACT.copy(commissionRate = 5.0),
        )
        assertEquals("5 % du prix de vente", sale.commission)
        assertNull(sale.commissionHint)
    }

    @Test
    fun `AC3 - a closed mandate whose contract states no rate has no commission row`() {
        val view = view(
            APPROVED.copy(status = MandateStatus.CLOSED, listingType = ListingType.RENTAL),
            contract = CONTRACT.copy(commissionRate = null),
        )

        assertNull(view.commission)
        assertNull(view.commissionHint)
    }
```

Add to `MandateTemplateTest` (import `EarnedCommission`):

```kotlin
    @Test
    fun `AC1 - a closed mandate's Commission row reads its recorded Commission`() {
        doReturn(
            APPROVED.copy(
                status = MandateStatus.CLOSED,
                closedAt = date("2026-12-22T10:00:00Z"),
                listingType = ListingType.RENTAL,
                leaseTerm = 12,
                earnedCommission = EarnedCommission(
                    rate = 8.33,
                    commission = Money(245_000, "XAF"),
                    base = Money(2_940_000, "XAF"),
                    leaseTerm = 12,
                ),
            ),
        ).whenever(mandateClient).get(201)
        doReturn(CONTRACT.copy(commissionRate = 8.33)).whenever(contractClient).get("c-201")

        val section = render(get("/mandates/201")).selectFirst("[data-terms-section]")!!

        assertEquals(
            ("8,33 %\u00A0—\u00A0" + FORMATTER.compactMoney(245_000, "XAF")).replace('\u00A0', ' '),
            section.selectFirst("[data-terms-commission]")?.text(),
        )
        val hint = section.selectFirst("[data-terms-commission-hint]")!!
        assertTrue(hint.hasClass("hint"))
        assertEquals("Commission", hint.closest(".review__item")?.selectFirst(".review__term")?.text())
        assertEquals("Calculée sur 12 mois du loyer convenu.", hint.text().replace('\u00A0', ' '))
    }

    @Test
    fun `AC3 - a closed mandate with no record keeps its rate alone without a hint`() {
        doReturn(APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-12-22T10:00:00Z")))
            .whenever(mandateClient).get(201)
        doReturn(CONTRACT.copy(commissionRate = 8.33)).whenever(contractClient).get("c-201")

        val section = render(get("/mandates/201")).selectFirst("[data-terms-section]")!!

        assertEquals("8,33 % du loyer total sur la durée du bail signé", section.selectFirst("[data-terms-commission]")?.text())
        assertNull(section.selectFirst("[data-terms-commission-hint]"))
    }

    @Test
    fun `AC3 - a closed chat-onboarded listing has no Commission row`() {
        doReturn(
            MANDATE.copy(
                status = MandateStatus.CLOSED,
                closedAt = date("2026-12-22T10:00:00Z"),
                mandateType = MandateType.LISTING,
                listingType = ListingType.RENTAL,
                contractId = null,
            ),
        ).whenever(mandateClient).get(201)

        val section = render(get("/mandates/201")).selectFirst("[data-terms-section]")!!

        assertTrue(section.text().contains("Le contrat n'a pas été envoyé."))
        assertNull(section.selectFirst("[data-terms-commission]"))
        assertFalse(section.select(".review__term").any { it.text() == "Commission" })
    }
```

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateViewsTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: the new tests fail (outcome without the record, or the class does not compile until Task 1's DTO exists).

- [ ] **Step 3: Implement the view and fold the standing prototype.**

In `MandateViews.of`, after `commissionRate` (the existing `val commissionRate = ...`), compute:

```kotlin
        // #942: a CLOSED Mandate's Commission row reads the recorded Earned commission (#941) when one exists; a legacy
        // close keeps its contract's rate alone; any other status keeps the rounded live estimate.
        val recorded = mandate.earnedCommission?.takeIf { status == MandateStatus.CLOSED }
        val commission = when {
            recorded != null -> recordedCommission(recorded, formatter)
            status == MandateStatus.CLOSED -> commissionRate?.let { rateOnly(mandate, it, formatter) }
            else -> commissionRate?.let { rate -> commission(mandate, rate, formatter) }
        }
        val commissionHint = when {
            recorded != null -> recordedCommissionHint(recorded, sale)
            status == MandateStatus.CLOSED -> null
            else -> commissionRate?.let { commissionHint(mandate) }
        }
```

and in the `MandateView(...)` constructor replace the existing

```kotlin
            commission = commissionRate
                ?.let { rate -> commission(mandate, rate, formatter) },
            commissionHint = commissionRate
                ?.let { commissionHint(mandate) },
```

with `commission = commission, commissionHint = commissionHint,`. Add the three helpers after `commission(...)` (import `EarnedCommission`):

```kotlin
    /**
     * A CLOSED mandate's recorded Commission row (#942): the closing record's rate then its rounded Commission,
     * "8,33 % — 245K FCFA", never recomputed from the mandate's current price or lease term.
     */
    private fun recordedCommission(recorded: EarnedCommission, formatter: TenantFormatter): String =
        MandateRates.format(recorded.rate, formatter.decimalSeparator()) + " %\u00A0—\u00A0" +
            formatter.compactMoney(recorded.commission.amount, recorded.commission.currency)

    /**
     * The closing record's hint: the final sale price, or the Deal's recorded lease term on a rental
     * ("Calculée sur 12 mois du loyer convenu."); null on a rental record without a lease term.
     */
    private fun recordedCommissionHint(recorded: EarnedCommission, sale: Boolean): String? =
        if (sale) {
            "Calculée sur le prix de vente final."
        } else {
            recorded.leaseTerm?.takeIf { it > 0 }?.let { "Calculée sur $it\u00A0mois du loyer convenu." }
        }

    /**
     * A CLOSED mandate with no closing record (closed before the record existed): its contract's rate alone and what
     * it applies to, never a recomputed amount.
     */
    private fun rateOnly(mandate: Mandate, rate: Double, formatter: TenantFormatter): String {
        val percent = MandateRates.format(rate, formatter.decimalSeparator()) + " %"
        return if (mandate.listingType == ListingType.SALE) {
            "$percent du prix de vente"
        } else {
            "$percent du loyer total sur la durée du bail signé"
        }
    }
```

Update `MandateView.kt`'s KDoc above `commission` and `commissionHint` (keep the two property declarations as they are):

```kotlin
    /**
     * The contract's commission: on a CLOSED mandate, the recorded Earned commission's rate then its Commission,
     * "8,33 % — 245K FCFA" (a legacy close: the rate and what it applies to, no amount); otherwise the rate then its
     * rounded estimate on the mandate's base, "7 % — 17,5M FCFA", or the rate and what it applies to without a base.
     * Null without a contract or a preview, or without a rate.
     */
    val commission: String?,

    /** The commission's note: the recorded base on a CLOSED mandate, what the estimate is computed on otherwise; null without an amount. */
    val commissionHint: String? = null,
```

Fold only #942's delta into the standing prototype. From `git show origin/bir:.bir/prd/009-closing-commission-email/prototype/partner-central/assets/js/partner-central.js`, bring into `docs/prototype/partner-central/v2/assets/js/partner-central.js`:

- the closed Mandate samples `322`, `324` and `325` in `MANDATES` (after `321`);
- `RECORDED_COMMISSIONS` (`301`, `304`, `313`, `314`, `322`, `325`) after `CONTRACT_TERMS` (its `recordedCommissionOf` calls #940's `roundCommissionAmount`, already folded);
- `recordedCommissionOf(id)` after `commissionHint(id)`;
- in `renderTerms`'s contract branch, replacing the unconditional `$("[data-terms-commission]").textContent = commissionLabel(id, contract.commissionRate);` and its note with the PRD's `commissionText`/`commissionNote` CLOSED branch (`recordedCommissionOf`, the rate-and-amount text, the sale/rental hint, the rate-alone other branch);
- in `renderCoBrokerage`, replacing `var info = coBrokerageOf(id);` with the PRD's CLOSED branch (`recordedCommissionOf`'s `coBrokerageShare` and `base`, `coBrokerageShareOf`'s rate alone otherwise);
- the closed Offers `8080`, `8081`, `8082` in `OFFERS`;
- in the existing `closed-sale` sample block (`render()`), the PRD's two changes only: wrap `state.closedListingId = state.closedListingId || "601";` in `if (MANDATES[id].party === "bailleur") { ... }` and add `saveState(id, state);` at the end of the `if (closedSample)` block. (`CLOSED_SAMPLES` and the rest of the block are already in the standing prototype.)

Do **not** copy #940's `roundCommissionAmount` and its four call sites (already folded), #943's `performance.html` / `performance.css` / performance fixtures, #934–#936's lease samples/pages (`MANDATES` 2xx/3xx lease ids, `LEASE_*`, `lease.js`, `lease.css`), the PRD's `mandate.html`, CSS or `README.html`. In `docs/prototype/partner-central/v2/README.md`, add one row to *Changes from the current prototype* for #942 (the closed Mandate page's recorded *Commission* and *Co-courtage* rows, the no-rate and legacy states) and, before *Out of scope, never promised here*, a `## To review #942` note naming the review URLs: `mandate.html?id=322` (co-brokered sale listing), `mandate.html?id=325` (co-brokered rental listing), `mandate.html?state=closed-sale` and `mandate.html?id=301&state=closed-sale` (sale buyer's and listing mandates, no share), `mandate.html?state=closed` and `mandate.html?id=314&state=closed` (rental buyer's and listing mandates), `mandate.html?id=324` (chat-onboarded listing, no rate), `mandate.html?state=closed-legacy` (rate alone), and the same URLs at 390 px; never revert #934–#936's or #940's rows.

- [ ] **Step 4: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateViewsTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: PASS; then run the module's full `mvn -Pfast -pl modules/ndopify-partner-central -am test` to keep the page-script tests green (no page script changed).

---

### Task 3: The sandbox's closed Mandates and their Deals (`ndopify-sandbox`)

**Files:**
- Modify: `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxMandates.kt`, `SandboxListings.kt`, `SandboxVisitsAndOffers.kt`
- Modify: `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/endpoint/VisitOfferAccess.kt`
- Modify (KDoc only): `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/endpoint/OfferEndpoints.kt`
- Test: `modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/world/SandboxMandatesTest.kt`, `SandboxListingsTest.kt`, `SandboxVisitsAndOffersTest.kt`, `.../sandbox/endpoint/MandateEndpointsTest.kt`, `MandatePageReadsTest.kt`, `OfferEndpointsTest.kt`

**Interfaces:**
- Consumes: `EarnedCommission` (Task 1) on the world's `Mandate` DTOs; the merged #934/#935/#936 fixtures (mandates 3013–3026, listings 5113–5121, offers 9003–9009, `SandboxLeaseAgreements`) and #934's `searchByListingMandate`; `SandboxListings.published(...)`, `match(...)`; `SandboxVisitsAndOffers.offers`; `OfferCloseReason.DEAL_CLOSED`.
- Produces (appended to the busy Agent's book, existing entries untouched):
  - Mandates `CLOSED_SALE = 3027`, `CLOSED_SAME_AGENT_LISTING = 3028`, `CLOSED_CO_BROKERED_LISTING = 3029`, `CLOSED_NO_RATE_LISTING = 3031`, `CLOSED_RENTAL = 3033` (busy Agent), and the other Agent's `CLOSED_CO_BROKERED_SEARCH = 3030`, `CLOSED_NO_RATE_SEARCH = 3032`, `CLOSED_RENTAL_LISTING = 3034` (data only, no contract in the world, never readable by the busy Agent);
  - Contracts `ctr-3027`, `ctr-3028` (5 %, 6 months), `ctr-3029` (8.33 %, 12 months) and `ctr-3033` (8.33 %, 12 months), all signed before the start with `renewalEnded = true`; assignments `4027`, `4028`, `4029`, `4033` (ACCEPTED);
  - listings `CLOSED_SALE_LISTING = 5122` (SOLD), `CLOSED_CO_BROKERED_LISTING = 5123` (RENTED), `CLOSED_NO_RATE_LISTING = 5124` (RENTED), `CLOSED_RENTAL_LISTING = 5125` (RENTED, other Agent's); matches `CLOSED_SALE_MATCH = 6027`, `CLOSED_CO_BROKERED_MATCH = 6028`, `CLOSED_NO_RATE_MATCH = 6029`, `CLOSED_RENTAL_MATCH = 6030`, all ACCEPTED;
  - Offers `CLOSED_SALE_OFFER = 9010`, `CLOSED_CO_BROKERED_OFFER = 9011`, `CLOSED_NO_RATE_OFFER = 9012`, `CLOSED_RENTAL_OFFER = 9013`, all `OWNER_APPROVED`, `closedAt` set, `OfferCloseReason.DEAL_CLOSED`, `matchId` 6027–6030;
  - `SandboxMandates.coBrokerage(mandateId)`: `3028` → `CoBrokerage(50)`, `3029` → `CoBrokerage(50, Money(150_000, "XAF"), Money(3_600_000, "XAF"))`, `3031` → `CoBrokerage(50)`;
  - `VisitOfferAccess.readOffer(id)`: the search Mandate's Agent at every status, or the listing Mandate's Agent for an Offer in `OfferStatuses.RECEIVED`'s set (WITH_AGENT, WITH_OWNER, OWNER_APPROVED, OWNER_REFUSED, CLOSED_BY_ACCEPTANCE); its class KDoc's offer bullet updated to match (`ownOffer`/actions stay the search agent's).
- Weighed against: a closed Mandate with no deal Offer or no listing (rejected: a state the server never produces, and the page would show *Offre indisponible* or an impossible empty history); a co-brokered closed Mandate whose search side is the busy Agent's own (rejected: a co-brokered Deal has two Agents, and a same-Agent close would then be mislabelled); leaving `VisitOfferAccess.readOffer` search-agent-only (rejected: the listing's Agent then cannot read its closed Deal's Offer, though the server's `OfferService.find` admits it for a received Offer).

**Steps:**
- [ ] **Step 1: Write the failing sandbox tests first.**

Extend `MandateEndpointsTest` (add the imports `CoBrokerage`, `EarnedCommission`, `GetOfferResponse`, `OfferCloseReason`, `OfferStatus`, `SearchOfferResponse` and `kotlin.test.assertNotNull`):

```kotlin
    @Test
    fun `AC5 - the busy agent reads its closed mandates' recorded figures`() {
        val token = signIn(Personas.BUSY_AGENT)

        val sale = get("/v1/mandates/3027", token, GetMandateResponse::class.java).body!!.mandate
        assertEquals(MandateStatus.CLOSED, sale.status)
        assertEquals(
            EarnedCommission(
                rate = 5.0,
                commission = Money(12_000_000, "XAF"),
                base = Money(240_000_000, "XAF"),
                earned = Money(12_000_000, "XAF"),
            ),
            sale.earnedCommission,
        )

        // The recorded 245 000, not 8,33 % of its own 200 000 x 12 (199 920 -> 200 000)
        val rental = get("/v1/mandates/3033", token, GetMandateResponse::class.java).body!!.mandate
        assertEquals(Money(245_000, "XAF"), rental.earnedCommission!!.commission)
        assertEquals(Money(2_940_000, "XAF"), rental.earnedCommission!!.base)
        assertEquals(12, rental.earnedCommission!!.leaseTerm)

        val coBrokered = get("/v1/mandates/3029/co-brokerage", token, GetMandateCoBrokerageResponse::class.java).body!!.coBrokerage
        assertEquals(CoBrokerage(50, Money(150_000, "XAF"), Money(3_600_000, "XAF")), coBrokered)
        listOf(3028L, 3031L).forEach { id ->
            val alone = get("/v1/mandates/$id/co-brokerage", token, GetMandateCoBrokerageResponse::class.java).body!!.coBrokerage
            assertEquals(CoBrokerage(50), alone, "$id")
        }

        val noRate = get("/v1/mandates/3031", token, GetMandateResponse::class.java).body!!.mandate
        assertNull(noRate.contractId)
        assertNull(noRate.earnedCommission)

        // The listing's Agent reads its closed Deal's Offer (received), as the server lets it
        val offer = get("/v1/offers/9011", token, GetOfferResponse::class.java).body!!.offer
        assertEquals(OfferStatus.OWNER_APPROVED, offer.status)
        assertEquals(OfferCloseReason.DEAL_CLOSED, offer.closeReason)
        assertNotNull(offer.closedAt)
        assertEquals(
            listOf(9011L),
            get("/v1/offers?listing-mandate-id=3029&limit=100", token, SearchOfferResponse::class.java).body!!.offers.map { it.id },
        )

        // The other Agent's closed mandates of those Deals stay nobody's to read
        listOf(3030L, 3032L, 3034L).forEach { id ->
            val response = get("/v1/mandates/$id", token, ErrorResponse::class.java)
            assertEquals(403, response.statusCode.value(), "$id")
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body!!.error.code, "$id")
        }
    }
```

Update `MandateEndpointsTest`'s `AC1 - Mes mandats holds the busy agent's mandates`: the `ended(1003)` list becomes `listOf(3011L to MandateStatus.CANCELLED, 3027L to MandateStatus.CLOSED, 3028L to MandateStatus.CLOSED, 3029L to MandateStatus.CLOSED, 3031L to MandateStatus.CLOSED, 3033L to MandateStatus.CLOSED)` (the world's `createdAt` descending order; the active list and its `contractId` map keep the lease mandates #934–#936 added).

Extend `SandboxMandatesTest` (add the import `com.wutsi.ndopify.mandate.dto.CoBrokerage`):

```kotlin
    @Test
    fun `AC5 - the busy agent's closed mandates record their Earned commission`() {
        val closed = mandates.mandates.filter { it.status == MandateStatus.CLOSED && it.agentId == Personas.BUSY_AGENT_ID }
        assertEquals(
            listOf(
                SandboxMandates.CLOSED_SALE,
                SandboxMandates.CLOSED_SAME_AGENT_LISTING,
                SandboxMandates.CLOSED_CO_BROKERED_LISTING,
                SandboxMandates.CLOSED_NO_RATE_LISTING,
                SandboxMandates.CLOSED_RENTAL,
            ),
            closed.map { it.id },
        )
        val start = world.startedAt
        closed.forEach { mandate ->
            assertNotNull(mandate.closedAt, "${mandate.id}")
            assertTrue(mandate.closedAt!!.toInstant().isBefore(start), "${mandate.id}")
            assertTrue(!mandate.closedAt!!.before(mandate.approvedAt), "${mandate.id}")
            assertTrue(!mandate.createdAt.before(mandates.customers.single { it.id == mandate.customerId }.createdAt), "${mandate.id}")
        }

        val sale = closed.first { it.id == SandboxMandates.CLOSED_SALE }
        assertEquals(Money(12_000_000, "XAF"), sale.earnedCommission!!.commission)
        assertEquals(Money(240_000_000, "XAF"), sale.earnedCommission!!.base)
        assertNull(sale.earnedCommission!!.leaseTerm)

        // The recorded 245 000, not 8,33 % of the mandate's own 200 000 x 12 (199 920 -> 200 000)
        val rental = closed.first { it.id == SandboxMandates.CLOSED_RENTAL }
        assertEquals(200_000L, rental.price.amount)
        assertEquals(Money(245_000, "XAF"), rental.earnedCommission!!.commission)
        assertEquals(Money(2_940_000, "XAF"), rental.earnedCommission!!.base)
        assertEquals(12, rental.earnedCommission!!.leaseTerm)

        val coBrokered = closed.first { it.id == SandboxMandates.CLOSED_CO_BROKERED_LISTING }
        assertEquals(CoBrokerage(50, Money(150_000, "XAF"), Money(3_600_000, "XAF")), mandates.coBrokerage(coBrokered.id))
        assertEquals(Money(150_000, "XAF"), coBrokered.earnedCommission!!.coBrokerageShare)
        assertEquals(Money(150_000, "XAF"), coBrokered.earnedCommission!!.earned)
        listOf(SandboxMandates.CLOSED_SAME_AGENT_LISTING, SandboxMandates.CLOSED_NO_RATE_LISTING).forEach { id ->
            assertEquals(CoBrokerage(50), mandates.coBrokerage(id), "$id")
        }
        assertNull(closed.first { it.id == SandboxMandates.CLOSED_NO_RATE_LISTING }.contractId)
        assertNull(closed.first { it.id == SandboxMandates.CLOSED_NO_RATE_LISTING }.earnedCommission)
    }
```

and in `AC7 - the new mandates are states the server produces at any start`, add `MandateStatus.CLOSED to ContractStatus.SIGNED` to `contractStatuses`, and replace the per-mandate loop's contract assertions with:

```kotlin
            mandates.mandates.filter { it.agentId == Personas.BUSY_AGENT_ID }.forEach { mandate ->
                val customer = mandates.customers.single { it.id == mandate.customerId }
                assertFalse(mandate.createdAt.before(customer.createdAt), "$start ${mandate.id}")
                val contract = mandates.contracts.singleOrNull { it.id == mandate.contractId }
                if (mandate.contractId == null) {
                    assertNull(contract, "$start ${mandate.id}")
                } else {
                    assertEquals(contractStatuses[mandate.status], contract?.status, "$start ${mandate.id}")
                    contract?.let {
                        assertEquals(
                            mandate.status in setOf(MandateStatus.CANCELLED, MandateStatus.CLOSED),
                            it.renewalEnded,
                            "$start ${it.id}",
                        )
                    }
                }
            }
```

(the chat-onboarded closed `3031` has no contract; the four other new contracts are `SIGNED` with `renewalEnded = true`).

Extend `SandboxListingsTest`'s `AC4 - one match per stage, each on a published listing`: append the four `ACCEPTED` entries to the expected statuses, and in its `forEach` replace the three assertions that assume every match is the busy Agent's on a `PUBLISHED` listing with:

```kotlin
        val closedMatches = setOf(
            SandboxListings.CLOSED_SALE_MATCH,
            SandboxListings.CLOSED_CO_BROKERED_MATCH,
            SandboxListings.CLOSED_NO_RATE_MATCH,
            SandboxListings.CLOSED_RENTAL_MATCH,
        )
        matches.forEach { match ->
            val listing = listings.listing(match.listingId)!!
            val search = mandates.mandates.single { it.id == match.mandateId }
            if (match.id in closedMatches) {
                assertTrue(listing.status in setOf(ListingStatus.SOLD, ListingStatus.RENTED), "${match.id}")
            } else {
                assertEquals(ListingStatus.PUBLISHED, listing.status, "${match.id}")
            }
            assertEquals(MandateType.SEARCH, search.mandateType, "${match.id}")
            assertEquals(listing.price, match.listingPrice, "${match.id}")
            assertEquals(search.agentId, match.agentId, "${match.id}")
            assertEquals(listing.agentId != search.agentId, match.coBrokerage, "${match.id}")
        }
```

and set `own`'s expected ids to `PROPOSED_MATCH`, `OWN_VISIT_MATCH`, `OWN_REQUESTED_VISIT_MATCH`, `CLOSED_SALE_MATCH`, asserting each own match's listing belongs to the busy Agent (`listings.listing(it.listingId)!!.agentId == Personas.BUSY_AGENT_ID`). Add:

```kotlin
    @Test
    fun `AC5 - the closed listings are SOLD or RENTED on the busy agent's closed mandates`() {
        val expected = mapOf(
            SandboxListings.CLOSED_SALE_LISTING to (ListingStatus.SOLD to SandboxMandates.CLOSED_SAME_AGENT_LISTING),
            SandboxListings.CLOSED_CO_BROKERED_LISTING to (ListingStatus.RENTED to SandboxMandates.CLOSED_CO_BROKERED_LISTING),
            SandboxListings.CLOSED_NO_RATE_LISTING to (ListingStatus.RENTED to SandboxMandates.CLOSED_NO_RATE_LISTING),
            SandboxListings.CLOSED_RENTAL_LISTING to (ListingStatus.RENTED to SandboxMandates.CLOSED_RENTAL_LISTING),
        )
        expected.forEach { (id, pair) ->
            val listing = listings.listing(id)!!
            assertEquals(pair.first, listing.status, "$id")
            assertEquals(pair.second, listing.mandateId, "$id")
            assertNotNull(listing.closedAt, "$id")
            assertEquals(MandateStatus.CLOSED, mandates.mandates.single { it.id == listing.mandateId }.status, "$id")
            assertEquals(listing.closedAt, mandates.mandates.single { it.id == listing.mandateId }.closedAt, "$id")
        }
        assertEquals(SandboxListings.OTHER_AGENT_ID, listings.listing(SandboxListings.CLOSED_RENTAL_LISTING)!!.agentId)
    }
```

Add to `SandboxVisitsAndOffersTest` (add the imports `com.wutsi.ndopify.offer.dto.OfferCloseReason` and `kotlin.test.assertNotNull`):

```kotlin
    @Test
    fun `AC5 - the closed Deals' offers are closed accepted Offers`() {
        val world = SandboxWorld(Clock.fixed(Instant.parse("2026-12-18T22:30:00Z"), ZoneOffset.UTC))
        val mandates = SandboxMandates(world, Personas(world))
        val visitsAndOffers = SandboxVisitsAndOffers(world, mandates, SandboxListings(world, mandates))

        listOf(
            Triple(SandboxVisitsAndOffers.CLOSED_SALE_OFFER, SandboxListings.CLOSED_SALE_LISTING, SandboxListings.CLOSED_SALE_MATCH),
            Triple(SandboxVisitsAndOffers.CLOSED_CO_BROKERED_OFFER, SandboxListings.CLOSED_CO_BROKERED_LISTING, SandboxListings.CLOSED_CO_BROKERED_MATCH),
            Triple(SandboxVisitsAndOffers.CLOSED_NO_RATE_OFFER, SandboxListings.CLOSED_NO_RATE_LISTING, SandboxListings.CLOSED_NO_RATE_MATCH),
            Triple(SandboxVisitsAndOffers.CLOSED_RENTAL_OFFER, SandboxListings.CLOSED_RENTAL_LISTING, SandboxListings.CLOSED_RENTAL_MATCH),
        ).forEach { (id, listingId, matchId) ->
            val offer = visitsAndOffers.offer(id)!!
            assertEquals(OfferStatus.OWNER_APPROVED, offer.status, "$id")
            assertEquals(listingId, offer.listingId, "$id")
            assertEquals(matchId, offer.matchId, "$id")
            assertEquals(OfferCloseReason.DEAL_CLOSED, offer.closeReason, "$id")
            assertNotNull(offer.closedAt, "$id")
            assertTrue(offer.closedAt!!.toInstant().isBefore(world.startedAt), "$id")
            assertTrue(!offer.closedAt!!.before(offer.createdAt), "$id")
        }
    }
```

Extend `OfferEndpointsTest`: update `AC1 - the Espace agent's offers` to the post-#942 home: `home.sent` ids `[9013L, 9010L, 9002L, 9001L]`, statuses `[OWNER_APPROVED, OWNER_APPROVED, AWAITING_BUYER, DRAFT]`, the customer name per offer (`9010` and `9013` are `Sophie Locataire (démo)`, `9001` and `9002` `Marc Locataire (démo)`), and `home.received` still empty; add `AC5 - a closed listing's Agent reads its received closed Offer` (as `busy-agent`, `GET /v1/offers/9011` → 200 and `GET /v1/offers?listing-mandate-id=3029&limit=100` → `[9011]`; as `new-agent` → 403 `MANDATE_ACCESS_DENIED`; the world has no DRAFT on the busy Agent's listing, so `readOffer`'s `RECEIVED` status gate is exercised on the accepted Offers, and the DRAFT 9001 stays its search agent's alone in `AC7`).

Extend `MandatePageReadsTest` with a test `AC5 - every read of a closed mandate's page answers` listing the reads `MandateController.render` makes for `/mandates/3027` and `/mandates/3033` (search: `/v1/mandates/{id}`, `/documents`, `/v1/contracts/ctr-{id}`, `/v1/customers/{id}`, `/v1/assignments?mandate-id={id}&status=ACCEPTED`, `/v1/offers/{dealOfferId}`, `/v1/locations?id=…`) and for `/mandates/3028`, `/mandates/3029` and `/mandates/3031` (listing: the same plus `/v1/mandates/{id}/co-brokerage`, `/v1/offers?listing-mandate-id={id}&limit=100`, `/v1/listings?mandate-id={id}&agent-id=1003&limit=1`, `/v1/listings/{listingId}`, `/v1/listings/stats?listing-id={listingId}`, `/v1/matches?listing-id={listingId}&status=ACCEPTED&status=REJECTED&limit=100`, the proposal card's `/v1/mandates?id=…&agent-id=1003`, `/v1/customers?id=…`, `/v1/visits?agent-id=1003&status=…&listing-id={listingId}&limit=100`, `/v1/visits/co-brokerage?listing-id={listingId}` and `/v1/locations?id=…`), and the home reads of the new ended mandates (`/v1/mandates?agent-id=1003&status=CLOSED&status=CANCELLED&closed-from=…`).

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-sandbox -am test -Dtest='SandboxMandatesTest,SandboxListingsTest,SandboxVisitsAndOffersTest,MandateEndpointsTest,MandatePageReadsTest,OfferEndpointsTest,ServerRouteParityTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: the new assertions fail (the fixtures are missing).

- [ ] **Step 3: Add the world fixtures and the read rule.**

In `SandboxMandates.kt` (companion constants, contracts, mandates, assignments, co-brokerage entries; append at the **end** of each list — the `contracts` list ends with `cancelledLeaseContract()`, the `mandates` list with the lease fixtures 3013–3026, the `assignments` list with `LEASE_CANCELLED_ASSIGNMENT` — so the merged #934–#936 fixtures keep their order):

| Mandate | Kind · Listing | Agent | Customer | Contract | Price / terms | Created / Approved / Closed (days ago) | Final price | Deal offer | Recorded figures |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `3027` `CLOSED_SALE` | SEARCH · SALE | busy | `VISITING_CUSTOMER` (2005) | `ctr-3027` 5 %, 6 months, signed 10 d ago | 250 000 000 FCFA `NONE` | 12 / 10 / 2 | 240 000 000 | 9010 | rate 5, commission 12 000 000, base 240 000 000, leaseTerm null, earned 12 000 000 |
| `3028` `CLOSED_SAME_AGENT_LISTING` | LISTING · SALE | busy | `OWNER_CUSTOMER` (2002) | `ctr-3028` 5 %, 6 months, signed 10 d ago | 250 000 000 FCFA `NONE` | 12 / 10 / 2 | 240 000 000 | 9010 | the same as 3027 (no share) |
| `3029` `CLOSED_CO_BROKERED_LISTING` | LISTING · RENTAL | busy | `LANDLORD_CUSTOMER` (2004) | `ctr-3029` 8,33 %, 12 months, signed 20 d ago | 300 000 FCFA/month, lease term 12 | 25 / 20 / 3 | 300 000 | 9011 | rate 8,33, commission 300 000, base 3 600 000, lease term 12, co-brokerage rate 50, share 150 000, earned 150 000 |
| `3030` `CLOSED_CO_BROKERED_SEARCH` | SEARCH · RENTAL | other | `TENANT_CUSTOMER` (2003) | none in the world | 300 000 FCFA/month, lease term 12 | 9 / 8 / 3 | 300 000 | 9011 | rate 8,33, commission 300 000, base 3 600 000, lease term 12, co-brokerage rate 50, share 150 000, earned 450 000 |
| `3031` `CLOSED_NO_RATE_LISTING` | LISTING · RENTAL | busy | `LANDLORD_CUSTOMER` (2004) | none (chat-onboarded) | 180 000 FCFA/month, lease term 12 | 26 / 24 / 4 | 180 000 | 9012 | none (no Commission rate stated) |
| `3032` `CLOSED_NO_RATE_SEARCH` | SEARCH · RENTAL | other | `TENANT_CUSTOMER` (2003) | none in the world | 180 000 FCFA/month, lease term 12 | 8 / 7 / 4 | 180 000 | 9012 | rate 8,33, commission 180 000, base 2 160 000, lease term 12, co-brokerage rate 50, share null, earned 180 000 |
| `3033` `CLOSED_RENTAL` | SEARCH · RENTAL | busy | `VISITING_CUSTOMER` (2005) | `ctr-3033` 8,33 %, 12 months, signed 30 d ago | 200 000 FCFA/month, lease term 12 | 30 / 25 / 5 | 245 000 | 9013 | rate 8,33, commission 245 000, base 2 940 000, lease term 12, co-brokerage rate 50, share 147 000, earned 392 000 |
| `3034` `CLOSED_RENTAL_LISTING` | LISTING · RENTAL | other | `REQUESTING_CUSTOMER` (2006) | none in the world | 245 000 FCFA/month, lease term 12 | 32 / 28 / 5 | 245 000 | 9013 | rate 10, commission 294 000, base 2 940 000, lease term 12, co-brokerage rate 50, share 147 000, earned 147 000 |

Each carries `EarnedCommission` built from its recorded figures (Money in `XAF`; `leaseTerm` null on the sale), and `status = CLOSED`, `dealOfferId`, `closedAt` (and `modifiedAt`), `finalPrice`, `coBrokerageRate = 50` where stated. The four contracts (`ctr-3027` SEARCH · SALE as `ContractType.SALE_SEARCH`, `ctr-3028` LISTING · SALE as `SALE_LISTING`, `ctr-3029` LISTING · RENTAL as `LISTING`, `ctr-3033` SEARCH · RENTAL as `SEARCH`, `sequence` the mandate id like the existing `contract(...)` calls) are built with `contract(...)` and copied `renewalEnded = true`; assignments `4027`, `4028`, `4029`, `4033` with `accepted(...)`; the co-brokerage entries:

```kotlin
    private val coBrokerages: Map<Long, CoBrokerage> = mapOf(
        APPROVED_SALE to CoBrokerage(...),      // existing
        APPROVED_LETTING to CoBrokerage(...),   // existing
        CLOSED_SAME_AGENT_LISTING to CoBrokerage(rate = CO_BROKERAGE_RATE),
        CLOSED_CO_BROKERED_LISTING to CoBrokerage(
            rate = CO_BROKERAGE_RATE,
            amount = Money(150_000L, CURRENCY),
            base = Money(3_600_000L, CURRENCY),
        ),
        CLOSED_NO_RATE_LISTING to CoBrokerage(rate = CO_BROKERAGE_RATE),
    )
```

In `SandboxListings.kt`, append the four `published(...)` entries at the **end** of `listings` — after `UNBOOKABLE_VISIT_LISTING`, which stays last among the pre-existing entries (the photos rotate by position in `listings`; append, never insert) — and the four `match(...)` entries at the end of `matches`. Add the companion constants:

```kotlin
        const val CLOSED_SALE_LISTING = 5122L
        const val CLOSED_CO_BROKERED_LISTING = 5123L
        const val CLOSED_NO_RATE_LISTING = 5124L
        const val CLOSED_RENTAL_LISTING = 5125L

        const val CLOSED_SALE_MATCH = 6027L
        const val CLOSED_CO_BROKERED_MATCH = 6028L
        const val CLOSED_NO_RATE_MATCH = 6029L
        const val CLOSED_RENTAL_MATCH = 6030L
```

and the four `published(...)` entries (SALE for 5122, RENTED for the rentals; `closedDaysAgo` matching the mandate's close: 2 for 3028/5122, 3 for 3029/5123, 4 for 3031/5124, 5 for 3034/5125; a `publishedDaysAgo` older than `closedDaysAgo`; prices 250 000 000, 300 000, 180 000, 245 000; the mandates `3028`, `3029`, `3031`, `3034`; agents busy, busy, busy, `OTHER_AGENT_ID`; neighbourhoods Bonapriso / Bonanjo / Akwa / Bonanjo), then the four `match(...)` entries (ACCEPTED, scores, `proposedAt`/`answeredAt` before the close, `search = mandates.mandates.single { it.id == … }` for `3027`, `3030`, `3032`, `3033`, in the matches' order 6027–6030). The new listings stay out of `OTHER_LISTINGS` and `PUBLIC_SITE_LISTINGS`.

In `SandboxVisitsAndOffers.kt`, append the four closed Offers to `offers` (a `closedOffer(...)` helper: `status = OWNER_APPROVED`, `price`, `leaseTerm`/`advanceRent`/`securityDeposit` on the rentals, `matchId` the listing's accepted Match (`6027`–`6030`), `customerName`/`sellerName` from the Deal's customers, `sellerAgentId`/`buyerAgentId` as in the table, `createdAt`/`sentAt`/`forwardedAt`/`transmittedAt` before `closedAt = world.daysAgo(closedDays)`, `closeReason = OfferCloseReason.DEAL_CLOSED`, `modifiedAt = closedAt`, `version = 3`; numbers `OFF-<year>-00000N` with sequences 10–13). Their `mandateId`s are `3027`, `3030`, `3032`, `3033`, and their `listingId`s `5122`–`5125`.

In `VisitOfferAccess.kt`, replace `readOffer` (keeping `ownOffer` for the actions; `customers` is the injected `SandboxMandates`, `listings` is `ListingAccess` and `mandates` is `MandateAccess`; update the class KDoc's `- an offer, and every action on it` bullet so it says the read admits the listing's Agent once received while the actions stay the search Agent's):

```kotlin
    private val RECEIVED = setOf(
        OfferStatus.WITH_AGENT,
        OfferStatus.WITH_OWNER,
        OfferStatus.OWNER_APPROVED,
        OfferStatus.OWNER_REFUSED,
        OfferStatus.CLOSED_BY_ACCEPTANCE,
    )

    /**
     * The offer [id] as the persona reads it — the server's `OfferService.find`: the search mandate's agent at every
     * status, or the listing mandate's agent once the offer was received (`OfferStatuses.RECEIVED`); 404
     * OFFER_NOT_FOUND, then 403 MANDATE_ACCESS_DENIED.
     */
    fun readOffer(id: Long): Offer {
        val offer = world.offer(id) ?: throw NotFoundException(ErrorCode.OFFER_NOT_FOUND)
        val searchAgent = customers.mandates.firstOrNull { it.id == offer.mandateId }?.agentId
        val listingAgent = customers.mandates.firstOrNull { it.id == listings.find(offer.listingId).mandateId }?.agentId
        val agentId = mandates.agentId()
        val allowed = agentId == searchAgent || (agentId == listingAgent && offer.status in RECEIVED)
        if (!allowed) throw AccessDeniedException(ErrorCode.MANDATE_ACCESS_DENIED)
        return offer
    }
```

(`OfferStatus` is already imported.)

In `OfferEndpoints.kt`, update only the class KDoc's home sentence (`received` none, since no other agent's buyer made an offer on its listings): the world now holds the closed received Offers 9011 and 9012 on the busy Agent's listings, while the home still lists only `sent` (out of scope for #942); no behaviour change.

- [ ] **Step 4: Update the tests' lists** the new fixtures now appear in (`MandateEndpointsTest` ended mandates, `OfferEndpointsTest` home offers and received offers, `SandboxMandatesTest`/`SandboxListingsTest`/`SandboxVisitsAndOffersTest` lists and the `AC7` contract map as above, `MandatePageReadsTest` reads):

In `SandboxVisitsAndOffersTest`'s `AC6 - each requested visit has an accepted match of its own on a published listing`, replace the `takeLast(2)` assertion (the two visit listings no longer end the list now that 5122–5125 are appended after them) with:

```kotlin
        // The new closed listings come after them, so every earlier listing keeps its position and its rotated photos
        assertEquals(
            listOf(
                SandboxListings.REQUESTED_VISIT_LISTING,
                SandboxListings.UNBOOKABLE_VISIT_LISTING,
                SandboxListings.CLOSED_SALE_LISTING,
                SandboxListings.CLOSED_CO_BROKERED_LISTING,
                SandboxListings.CLOSED_NO_RATE_LISTING,
                SandboxListings.CLOSED_RENTAL_LISTING,
            ),
            listings.listings.takeLast(6).map { it.id },
        )
```

Then run `mvn -Pfast -pl modules/ndopify-sandbox -am test -Dtest='SandboxMandatesTest,SandboxListingsTest,SandboxVisitsAndOffersTest,MandateEndpointsTest,MandatePageReadsTest,OfferEndpointsTest,ServerRouteParityTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: PASS.

---

### Task 4: Verify the touched modules

- [ ] **Step 1:** From the repository root run `python3 ~/.bir/kit/scripts/verify.py format dto`, `format server`, `format partner-central`, `format sandbox` and `compile dto`, `compile server`, `compile partner-central`, `compile sandbox`.
- [ ] **Step 2:** Run `python3 ~/.bir/kit/scripts/verify.py full dto`, `full server` (with the local MySQL and SMTP), `full partner-central` and `full sandbox`. Expected: every module suite, ktlint and the coverage gate pass.
- [ ] **Step 3:** Confirm the tree has no leftover `.bir/` record, no `GLOSSARY.md`, `PRODUCT.md`, `MEMORY.md` or `AGENTS.md` change; the developer adds `MEMORY.md` only if this story taught a lesson with no other home. Confirm the standing prototype fold touched only `docs/prototype/partner-central/v2/assets/js/partner-central.js` and `README.md` (no `mandate.html`, CSS, performance file, `#934`–`#936` or `#940` rows reverted).

---

## QA

**Environment:** sandbox

```yaml
- ac: AC1
  type: manual
  title: "A closed mandate's Commission row reads the recorded Commission"
  as: busy-agent
  start: "partner-central: /mandates/3033"
  steps:
    - Sign in as the busy agent and open /mandates/3033 (closed rental search: budget 200 000 FCFA/month, deal rent 245 000 FCFA/month over 12 months)
    - Read the Commission row of Termes du contrat
    - Open /mandates/3027 (closed sale: asking 250 000 000 FCFA, deal price 240 000 000 FCFA) and read its Commission row
  expect:
    - On /mandates/3033 the Commission row reads "8,33 % — 245K FCFA", the recorded 245 000 FCFA and not 8,33 % of the mandate's own 200 000 x 12 (200 000 FCFA)
    - Its hint reads "Calculée sur 12 mois du loyer convenu."
    - On /mandates/3027 the Commission row reads "5 % — 12M FCFA", the recorded 12 000 000 FCFA and not 5 % of 250 000 000 FCFA (12,5M FCFA), with the hint "Calculée sur le prix de vente final."
  prototype: .bir/prd/009-closing-commission-email/prototype/partner-central/mandate.html
  note: The sandbox holds the busy agent's closed mandates 3027 and 3033 with their recorded figures; MandateViewsTest and MandateTemplateTest pin the recorded row, the sale and rental hints and the record read when the contract cannot be loaded; GetMandateEndpointTest pins the record from T_EARNED_COMMISSION.
- ac: AC2
  type: manual
  title: "A closed listing mandate's Co-courtage row reads the share recorded at closing"
  as: busy-agent
  start: "partner-central: /mandates/3029"
  steps:
    - Open /mandates/3029 (co-brokered closed rental listing: 300 000 FCFA/month over 12 months, recorded share) and read the Co-courtage section
    - Open /mandates/3028 (same-agent closed sale listing) and /mandates/3031 (chat-onboarded closed rental listing) and read their Co-courtage sections
  expect:
    - On /mandates/3029 the Co-courtage row reads "50 % — 150K FCFA (sur 3,6M FCFA)" with no Modifier action
    - On /mandates/3028 and /mandates/3031 the Co-courtage row reads "50 %" alone, with no amount and no base, never a recomputed estimate
    - The Commission row on /mandates/3029 reads "8,33 % — 300K FCFA" and its hint "Calculée sur 12 mois du loyer convenu."
  prototype: .bir/prd/009-closing-commission-email/prototype/partner-central/mandate.html
  note: The sandbox serves the recorded co-brokerage share of 3029 and the rate alone of 3028 and 3031; MandateServiceTest and GetMandateCoBrokerageEndpointTest pin the recorded share, the same-agent and the legacy-closure share-alone cases; MandateTemplateTest pins the row.
- ac: AC3
  type: manual
  title: "A mandate with no rate has no Commission row; a legacy close keeps its rate alone; other statuses are unchanged"
  as: busy-agent
  start: "partner-central: /mandates/3031"
  steps:
    - Open /mandates/3031 (chat-onboarded closed rental listing with no contract) and read Termes du contrat
    - Open /mandates/3002 (approved sale listing) and /mandates/3003 (approved rental search) and read their Commission rows
  expect:
    - On /mandates/3031 the terms section reads "Le contrat n'a pas été envoyé." and shows no Commission row
    - On /mandates/3002 and /mandates/3003 the Commission row keeps the rounded live estimate on the mandate's own base with its estimate hint, unchanged
    - A closed mandate with no record shows its contract's rate alone ("5 % du prix de vente" or "8,33 % du loyer total sur la durée du bail signé") with no amount and no hint
  prototype: .bir/prd/009-closing-commission-email/prototype/partner-central/mandate.html
  note: The sandbox has no legacy-closure sample; the no-rate state is /mandates/3031 and the open mandates are unchanged. MandateViewsTest and MandateTemplateTest pin the no-rate, legacy-closure and unchanged open/cancelled rows.
- ac: AC4
  type: covered
  title: "The recorded commission is read by the mandate's Agent only"
  note: GetMandateEndpointTest pins the closed mandate's agent reading the recorded figures from T_EARNED_COMMISSION, the mandate's customer reading none, and an open mandate carrying none; MandateAccessServiceTest pins canSeeCommission for an admin, the mandate's agent, its customer and the agent it's only offered to; MandateServiceTest pins the read only for a CLOSED mandate; MandateMapperTest pins the mapping.
- ac: AC5
  type: covered
  title: "The sandbox's busy Agent shows its closed sale, rental, co-brokered, same-agent and no-rate mandates with their recorded figures"
  note: SandboxMandatesTest, SandboxListingsTest and SandboxVisitsAndOffersTest pin the five closed mandates 3027/3028/3029/3031/3033 with their recorded figures, the co-brokerage entries, the listings 5122-5125, the matches 6027-6030 and the closed offers 9010-9013; MandateEndpointsTest pins the agent's reads, the listing agent's received offer 9011 and the other agent's 3030/3032/3034 refused; MandatePageReadsTest pins every page read answering; OfferEndpointsTest pins the received closed offer; ServerRouteParityTest stays green.
```
