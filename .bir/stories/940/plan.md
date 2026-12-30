# Round every commission amount half-up to the nearest 1 000: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**PRD:** PRD-009
**Story:** [#940](https://github.com/wutsi/ndopify-mono/issues/940) (`UI: yes`)
**Base:** 414aa93b8b1c6087550b5a0bfc8c00473e8cf355
**Builds on:** none
**Prototype (approved):** reused from PRD-009 — [`.bir/prd/009-closing-commission-email/prototype/partner-central/mandate.html`](../prd/009-closing-commission-email/prototype/partner-central/mandate.html) (the Commission and Co-courtage estimates, the match and proposal cards), [`.bir/prd/009-closing-commission-email/prototype/partner-central/mandate/contract.html`](../prd/009-closing-commission-email/prototype/partner-central/mandate/contract.html) (the estimate and its typed preview), [`.bir/prd/009-closing-commission-email/prototype/partner-central/mandate/co-brokerage.html`](../prd/009-closing-commission-email/prototype/partner-central/mandate/co-brokerage.html) (the current estimate and its typed preview) and [`.bir/prd/009-closing-commission-email/prototype/partner-central/listing.html`](../prd/009-closing-commission-email/prototype/partner-central/listing.html) (another agent's listing); delta: none

**Stands on:** merged #424/#257 (the mandate's commission rate and the contract page's estimate), #427/#440 (the co-brokerage estimate and page), #445 (the rental's lease term), #525 (a listing mandate's share) and #934/#935/#936 (the Lease agreement section and pages, the sandbox's lease mandates and listings, their template and page-script tests, and #934's `PhoneNumbers` helper that `MandateViews` now uses), whose code and copy this change keeps.

**Goal:** Every commission amount the platform shows as an estimate is a whole thousand of the mandate's currency, rounded half-up to the nearest 1 000, a positive amount never below 1 000: the mandate page's live *Commission* estimate, the contract send page's estimate and its preview as the rate is typed, and the co-brokerage estimate on the mandate page, the co-brokerage page, another Agent's listing, a match or proposal card and the co-brokerage match e-mail (and the sandbox's mock of them). A co-brokerage estimate is the mandate's rounded commission times the share, rounded by the same rule, so it equals the share the closing record will store. Prices, rents, leases' bases, deal values and closed-deals totals stay unrounded.

**Architecture:** `ndopify-server` adds `CommissionAmounts`, the one rounding rule, and `CoBrokerageEstimates.of` computes the rounded commission then the rounded share (base unchanged, currency unchanged). The `CoBrokerage` DTO carries the rounded amount unchanged; every consumer (mandate page's *Co-courtage* row, listing, match/proposal cards, co-brokerage match e-mail) reads it. `ndopify-partner-central` computes its own live estimates (it cannot depend on the server): `MandateContractRules` gains the same rule (`roundCommission`, `commission`) for the mandate page's *Commission* row and the contract send page's estimate, and `assets/js/mandate.js` carries the client mirror for the two typed previews (contract rate, co-brokerage share). `ndopify-sandbox` mirrors the rule in `SandboxCommissions` for `SandboxListings.coBrokerage`. The approved PRD-009 prototype's rounding delta is folded into `docs/prototype/partner-central/v2/`. No `ndopify-dto`, `ndopify-mail`, `ndopify-web`, `ndopify-esignature`, `ndopify-web-core` or `ndopify-cli` change.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain HTML/JS; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`, jsoup; `node:test` with jsdom for page scripts; Maven.

**Spec:** the enriched body of story #940 (AC1–AC4, *Decisions* and *Dependencies, risks and assumptions*) and the approved PRD-009 prototype. Paths below are relative to the repository root.

## File Structure

| File | Change |
| --- | --- |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/CommissionAmounts.kt` | New: the rounding rule (half-up to the nearest 1 000, a positive amount never below 1 000, 0 stays 0) and the commission/share helpers; the later closing record (#941) reuses it |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/CoBrokerageEstimates.kt` | `of` computes the rounded commission then the rounded share; the base stays unrounded; KDoc |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/CommissionAmountsTest.kt` | New: half-up, floor, zero, the two-step commission and share |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/CoBrokerageEstimatesTest.kt` | Update the rounded amounts; AC3 `245 000` example; AC4 the base stays unrounded |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/service/ListingCoBrokerageServiceTest.kt` | Expected amounts `50 000` and `25 000` |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateCoBrokerageEndpointTest.kt` | Expected rental amount `50 000` |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/endpoint/ListingCoBrokerageEndpointTest.kt` | Expected rental amount `50 000` |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateMailLabelsTest.kt` | AC3: the match e-mail line carries the rounded estimate (`50 % — 123K FCFA`) |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractRules.kt` | `roundCommission`, `commission(rate, base)`; `estimate` uses the rule; KDoc |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt` | `commission` calls the shared rule; unused `BigDecimal`/`RoundingMode` imports out; KDoc; keep #934's `PhoneNumbers` formatting |
| `modules/ndopify-partner-central/src/main/assets/js/mandate.js` | `roundCommissionAmount`; the contract estimate and co-brokerage preview use it; header comment |
| `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractRulesTest.kt` | AC1/AC2: rounded estimate, `245 000` example, half-up, floor |
| `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViewsTest.kt` | AC1: `245 000` example; update `249 900` → `250 000` |
| `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt` | AC1: the rental *Commission* row reads `245K FCFA`; keep #934–#936's Contrat de bail tests |
| `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractTemplateTest.kt` | AC2: `245 000` × 12 estimate `245K FCFA (sur 2,94M FCFA)`; write the `mandate-contract-rounding` fixture |
| `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageTemplateTest.kt` | AC3: current offer `50 % — 123K FCFA (sur 2,94M FCFA)`; write the `mandate-co-brokerage-rounding` fixture |
| `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/CoBrokerageLabelsTest.kt` | AC3: the card/row text carries the rounded estimate (`50 % - 123K FCFA`) |
| `modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs` | AC2/AC3: the two rounding fixtures, their tests and their `ALL_FIXTURES` entries after #934–#936's lease-agreement entries (keep those) |
| `docs/prototype/partner-central/v2/assets/js/partner-central.js` | Fold only #940's rounding delta: `roundCommissionAmount` and its four call sites |
| `docs/prototype/partner-central/v2/README.md` | Fold only #940's row and `## To review #940` section into the standing prototype's change log, after #936's and keeping #934–#936's rows and sections |
| `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxCommissions.kt` | New: the sandbox mirror of the rounding rule and the co-brokerage estimate |
| `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxListings.kt` | `coBrokerage` uses `SandboxCommissions`; KDoc; keep #934–#936's lease listings, whose amounts stay whole thousands |
| `modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/world/SandboxCommissionsTest.kt` | New: the `245 000` example, `50 000`, the floor, the zero share |
| `modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/world/SandboxListingsTest.kt` | Expected formula calls `SandboxCommissions` (values unchanged; keep #934–#936's listing list) |
| `modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/world/SandboxMandatesTest.kt` | Expected formula calls `SandboxCommissions` (values unchanged; keep #934–#936's lease tests) |
| `modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/endpoint/MandateEndpointsTest.kt` | AC3: the sandbox co-brokerage amount `144 000` for mandate 3004; keep the lease mandates in the list and status tests |

## Global Constraints

- **SOC-1, SOC-4, KISS-1, KISS-5, DRY-1, DEEP-1, YAGNI-1.** One rounding rule per module (server, Partner
  Central, sandbox) because the web apps and the sandbox never depend on `ndopify-server`; inside a module the rule
  lives once and every estimate calls it. No new DTO field, endpoint, migration, e-mail template, page, component,
  variant, token or CSS value. The `CoBrokerage` DTO's shape and meaning do not change (only its rounded amount).
- **API-3, DATA-3.** The server keeps its read contract: `CoBrokerage.amount` is whole thousands, `base` stays the
  exact price or rent × lease term, `rate` stays the share; a missing rate, base or currency still returns the share
  alone. No schema change.
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-8.** Failing test first; each criterion AC1–AC4 is pinned by tests named after
  its label at its level: server unit and endpoint tests (the DTO and the e-mail line), Partner Central rule/view/
  template tests and the jsdom page-script tests, sandbox unit and endpoint tests. The rule and its boundaries are
  tested at the unit level where compact money would hide a difference (`244 902` → `244,9K` vs `245K`).
- **WEB-1, WEB-2, WEB-3, WEB-5, DS-2, DS-5.** Pages stay server-rendered and work without JavaScript; the typed
  previews are enhancements over the server-rendered estimate; amounts use the tenant's `TenantFormatter` and the
  unchanged compact/full money format; no layout, copy or token change — only the computed amount.
- **SEC-1, SEC-2, AUTH-2, TEN-2, PRIV-2.** No new input, endpoint or read; the estimate stays tenant-scoped and of
  the mandate's own currency; no new personal data, log line or error message.
- **DOC-2, DOC-3.** Update the KDoc and comments whose statements stop being true: `CoBrokerageEstimates`'s and
  `MandateContractRules.estimate`'s “whole unit”, `MandateViews.commission`, `mandate.js`'s header and preview
  comments, `SandboxListings.coBrokerage`'s mirror note. No `AGENTS.md`, `GLOSSARY.md`, `PRODUCT.md`,
  `DESIGN.md` or `docs/references/design/` edit.
- **Exact wording kept:** the *Commission* and *Co-courtage* / *Votre co-courtage* labels and hints, the contract
  page's `Soit environ … (sur …)` and the co-brokerage page's `Votre co-courtage actuel` / `Nouveau co-courtage
  (estimation)`. No `frais de service` label (PRD-009 §5 item 5 belongs to #941–#943 and the offer form's drift is
  out of scope).
- **Do not change:** prices, rents, leases' bases, deal values, closed-deals totals and any other money;
  finalised deals, the closing record, closure e-mails, the closed mandate's recorded commission or *Ma
  performance* (#941–#943); commission rates, contract terms, the base rules or the co-brokerage share rules; the
  `CoBrokerage` null/zero behavior; #934–#936's lease-agreement sandbox fixtures and listings, Partner Central's
  Contrat de bail tests and page-script fixtures; the standing prototype's lease-agreement pages
  (`mandate.html`, `mandate/lease-agreement*.html`, `lease.js`, `lease.css`) and README rows and sections, and its
  #942/#943 design.

## Review Focus

- **Two-step rounding, not one step.** `CoBrokerageEstimates.of` must round the commission to the nearest 1 000
  first, then apply the share and round again; `rate × share × base / 10 000` rounded once gives a different
  figure (`49 980` vs `50 000`; `122 451` vs `123 000`). `CommissionAmounts.round` is half-up (`1 500` → `2 000`,
  `1 499` → `1 000`), a positive amount never rounds below `1 000` (`500` → `1 000`, `1` → `1 000`) and a
  non-positive amount (a zero share) stays `0`.
- **Both shares agree.** The sandbox's `SandboxCommissions.coBrokerage`, the server's
  `CoBrokerageEstimates.of`, Partner Central's `MandateContractRules.commission` and `mandate.js`'s
  `roundCommissionAmount` are mirrors; the same examples (`245 000 × 12` at `8,33 %`; `50 %` of `245 000`) must
  read the same in each module's tests.
- **The base is never rounded.** `CoBrokerage.base`, the contract page's `data-commission-base` and its
  `(sur …)` label keep the exact price or rent × lease term; a mandate with a non-multiple-of-1 000 base still
  shows that base unchanged while its commission rounds.
- **The typed previews.** `mandate.js`'s contract preview rounds `base × typed rate / 100`; the co-brokerage
  page's preview keeps deriving from the saved offer (`saved amount × typed share ÷ saved share`) and rounds that
  result; both hide on an invalid value and never show `0 FCFA` / `NaN`. Without JavaScript the server-rendered
  estimate stands.
- **The standing prototype fold.** Copy only #940's delta from the PRD-009 prototype into
  `docs/prototype/partner-central/v2/assets/js/partner-central.js` (`roundCommissionAmount` and its uses in
  `coBrokerageOf`, `commissionLabel`, `initMandateContract`'s estimate and `initMandateCoBrokerage`'s preview);
  never copy the new closed-mandate fixtures (`322`, `324`, `325`), offers `8080`–`8082`, `RECORDED_COMMISSIONS`,
  `recordedCommissionOf`, the closed-state branches (#942) or `performance.html` / `performance.css` (#943).
- **Shared files with #934–#936 (merged).** `SandboxListings.kt` carries their lease listings (5113–5121) and
  `page-scripts.test.mjs` their lease fixtures and tests; `MandateViews.kt` formats phones through #934's
  `PhoneNumbers` helper; `MandateTemplateTest`, `SandboxMandatesTest` and `MandateEndpointsTest` carry their lease
  tests and mandates. Keep every one of them when editing, and do not revert
  `docs/prototype/partner-central/v2/mandate.html`, its lease pages and assets, or its `README.md` rows and
  `## To review #934`–`#936` sections.
- **Sandbox immutability.** `SandboxListings.coBrokerage` keeps computing the same fixtures' values — the existing
  samples and #934–#936's lease listings (`295 000 × 12` at `10 %` → `177 000`), all already whole thousands; no
  existing sample, count or route changes.

---

### Task 1: The server's rounding rule and the co-brokerage estimate (AC3, AC4)

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/CommissionAmounts.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/CoBrokerageEstimates.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/CommissionAmountsTest.kt` (new),
  `.../CoBrokerageEstimatesTest.kt`, `.../listing/server/service/ListingCoBrokerageServiceTest.kt`,
  `.../mandate/server/endpoint/GetMandateCoBrokerageEndpointTest.kt`,
  `.../listing/server/endpoint/ListingCoBrokerageEndpointTest.kt`,
  `.../mandate/server/mail/MandateMailLabelsTest.kt`

**Interfaces:**
- Consumes: existing `CoBrokerageEstimates.of(rate: Int, commissionRate: Double?, base: Long?, currency: String): CoBrokerage`
  and `base(...)`; the callers are `MandateService.coBrokerage`, `ListingCoBrokerageService.offer` (also read by the
  co-brokerage match e-mail), `MandateEndpoints`, `ListingEndpoints`.
- Produces: `CommissionAmounts.round(amount: BigDecimal): Long`, `CommissionAmounts.commission(commissionRate:
  Double, base: Long): Long`, `CommissionAmounts.share(commission: Long, rate: Int): Long` in
  `com.wutsi.ndopify.mandate.server.service`; the later closing record (#941) reuses them for the earned
  commission, the share and the net. `CoBrokerageEstimates.of` keeps its signature; only the amount's value
  changes.
- Weighed against: computing the share in one step from `rate × share × base` (rejected: a different figure from
  the closing share, PRD-009 D16); a `BigDecimal` formula copied at each caller (rejected: the rule is one and
  #941 needs the same one).

- [ ] **Step 1: Write the failing server tests.**

Add `CommissionAmountsTest`:

```kotlin
package com.wutsi.ndopify.mandate.server.service

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals

/** The commission amount's rounding rule: half-up to the nearest 1 000, a positive amount never below 1 000. */
class CommissionAmountsTest {
    @Test
    fun `AC3 - rounds half-up to the nearest 1 000`() {
        assertEquals(245_000, CommissionAmounts.round(BigDecimal("244902")))
        assertEquals(2_000, CommissionAmounts.round(BigDecimal("1500")))
        assertEquals(1_000, CommissionAmounts.round(BigDecimal("1499")))
        assertEquals(123_000, CommissionAmounts.round(BigDecimal("122500")))
    }

    @Test
    fun `AC3 - a positive amount is never below 1 000, a non-positive amount is 0`() {
        assertEquals(1_000, CommissionAmounts.round(BigDecimal("1")))
        assertEquals(1_000, CommissionAmounts.round(BigDecimal("500")))
        assertEquals(0, CommissionAmounts.round(BigDecimal("0")))
        assertEquals(0, CommissionAmounts.round(BigDecimal("-500")))
    }

    @Test
    fun `AC3 - the commission and the share round in two steps`() {
        assertEquals(245_000, CommissionAmounts.commission(8.33, 2_940_000))
        assertEquals(123_000, CommissionAmounts.share(245_000, 50))
        assertEquals(0, CommissionAmounts.share(245_000, 0))
        assertEquals(1_000, CommissionAmounts.share(1_000, 1))
    }
}
```

Update `CoBrokerageEstimatesTest` (the `8.33` on `1 200 000` becomes `50 000`; add the PRD-009 example and the
unrounded base):

```kotlin
    @Test
    fun `AC3 - the amount is the rounded commission times the share, rounded`() {
        assertEquals(
            CoBrokerage(50, Money(625_000, "XAF"), Money(25_000_000, "XAF")),
            CoBrokerageEstimates.of(50, 5.0, 25_000_000, "XAF"),
        )
        // 8,33 % × 1 200 000 = 99 960 → 100 000; 50 % = 50 000
        assertEquals(
            CoBrokerage(50, Money(50_000, "XAF"), Money(1_200_000, "XAF")),
            CoBrokerageEstimates.of(50, 8.33, 1_200_000, "XAF"),
        )
        // PRD-009 §5.6: 245 000 × 12 = 2 940 000 at 8,33 % = 244 902 → 245 000; 50 % = 122 500 → 123 000
        assertEquals(
            CoBrokerage(50, Money(123_000, "XAF"), Money(2_940_000, "XAF")),
            CoBrokerageEstimates.of(50, 8.33, 2_940_000, "XAF"),
        )
    }

    @Test
    fun `AC4 - the base stays unrounded`() {
        val offer = CoBrokerageEstimates.of(50, 5.0, 12_500, "XAF")

        assertEquals(Money(12_500, "XAF"), offer.base)
        assertEquals(Money(1_000, "XAF"), offer.amount)
    }
```

Update `ListingCoBrokerageServiceTest`: `the listing's lease term wins over the mandate's` expects `50_000`;
`the mandate's lease term is the fallback` expects `25_000`. Update
`GetMandateCoBrokerageEndpointTest` and `ListingCoBrokerageEndpointTest`: the rental's `49_980` becomes `50_000`.
Add to `MandateMailLabelsTest`:

```kotlin
    @Test
    fun `AC3 - the co-brokerage line carries the rounded estimate`() {
        val offer = CoBrokerageEstimates.of(50, 8.33, 2_940_000, "XAF")

        assertEquals(
            "Co-courtage de l'agent du bien : 50 % — 123K FCFA",
            MandateMailLabels.coBrokerage(offer, formatter),
        )
    }
```

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='CommissionAmountsTest,CoBrokerageEstimatesTest,ListingCoBrokerageServiceTest,GetMandateCoBrokerageEndpointTest,ListingCoBrokerageEndpointTest,MandateMailLabelsTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: the new assertions fail (or the new test class does not compile until Step 3).

- [ ] **Step 3: Implement `CommissionAmounts` and the two-step estimate.**

Create `CommissionAmounts.kt`:

```kotlin
package com.wutsi.ndopify.mandate.server.service

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * The one rounding rule of every commission amount (PRD-009 §5.6, D16): half-up to the nearest 1 000 units of the
 * mandate's currency, a positive amount never below 1 000; a computed zero (a zero share) stays 0. Prices, rents and
 * bases are never rounded here. The live co-brokerage estimate ([CoBrokerageEstimates]) and the closing record call
 * it, so the estimate and the final figure agree.
 */
object CommissionAmounts {
    const val PRECISION = 1_000L

    /** [amount] rounded half-up to the nearest 1 000; 0 for a non-positive amount, at least 1 000 otherwise. */
    fun round(amount: BigDecimal): Long {
        if (amount.signum() <= 0) return 0
        val rounded = amount.divide(BigDecimal.valueOf(PRECISION), 0, RoundingMode.HALF_UP)
            .multiply(BigDecimal.valueOf(PRECISION))
            .toLong()
        return maxOf(PRECISION, rounded)
    }

    /** The commission of [commissionRate] percent on [base], rounded by [round]. */
    fun commission(commissionRate: Double, base: Long): Long =
        round(BigDecimal.valueOf(commissionRate).multiply(BigDecimal.valueOf(base)).movePointLeft(2))

    /** The share of [commission] at [rate] percent, rounded by [round]; a zero share computes zero. */
    fun share(commission: Long, rate: Int): Long =
        if (rate <= 0) {
            0
        } else {
            round(BigDecimal.valueOf(commission).multiply(BigDecimal.valueOf(rate.toLong())).movePointLeft(2))
        }
}
```

Change `CoBrokerageEstimates.of` (and drop its now-unused `BigDecimal`/`RoundingMode` imports):

```kotlin
        val commission = CommissionAmounts.commission(commissionRate, base)
        val amount = CommissionAmounts.share(commission, rate)
        return CoBrokerage(rate, Money(amount, currency), Money(base, currency))
```

Update the KDoc of `of` (the amount is the rounded commission times the share, rounded).

- [ ] **Step 4: Run** `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='CommissionAmountsTest,CoBrokerageEstimatesTest,ListingCoBrokerageServiceTest,GetMandateCoBrokerageEndpointTest,ListingCoBrokerageEndpointTest,MandateMailLabelsTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: PASS.

---

### Task 2: Partner Central's live estimates, the typed previews and the standing prototype (AC1, AC2, AC3, AC4)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractRules.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/assets/js/mandate.js`
- Fold: `docs/prototype/partner-central/v2/assets/js/partner-central.js`,
  `docs/prototype/partner-central/v2/README.md`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractRulesTest.kt`,
  `.../MandateViewsTest.kt`, `.../MandateTemplateTest.kt`, `.../MandateContractTemplateTest.kt`,
  `.../MandateCoBrokerageTemplateTest.kt`, `.../CoBrokerageLabelsTest.kt`,
  `modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs`

**Interfaces:**
- Consumes: the server's `CoBrokerage` DTO (its `amount` now rounded by Task 1) through `CoBrokerageLabels` and the
  existing controllers — no controller, client or template change; `MandateContractRules.base(mandate)` and the
  contract controller's `commissionEstimate` / `commissionBaseLabel` model attributes.
- Produces: `MandateContractRules.roundCommission(amount: BigDecimal): Long` and
  `MandateContractRules.commission(rate: Double, base: Long): Long`; `estimate(rate: String, base: Long?): Long?`
  keeps its signature but returns the rounded amount. `mandate.js` gains the client mirror
  `roundCommissionAmount(amount)`.
- Weighed against: rounding only in `MandateViews`/`MandateContractRules` and leaving `mandate.js` unrounded
  (rejected: the preview would disagree with the server-rendered estimate as the rate is typed); changing the
  co-brokerage page's preview to recompute from the mandate's commission (rejected: the page has no rate/base and
  the approved prototype keeps deriving it from the saved offer).

- [ ] **Step 1: Write the failing Partner Central tests.**

In `MandateContractRulesTest`, replace the estimate test with:

```kotlin
    @Test
    fun `AC2 - estimate - the typed rate of the base, rounded half-up to the nearest 1 000`() {
        assertEquals(12_500_000, MandateContractRules.estimate("5", 250_000_000))
        assertEquals(120_000, MandateContractRules.estimate("8,33", 1_440_000))
        assertEquals(120_000, MandateContractRules.estimate("8.33", 1_440_000))
        // PRD-009 §5.6: 245 000 × 12 at 8,33 % = 244 902 → 245 000
        assertEquals(245_000, MandateContractRules.estimate("8,33", 2_940_000))
        assertEquals(2_000, MandateContractRules.estimate("5", 30_000))
        assertEquals(1_000, MandateContractRules.estimate("1", 50))
    }

    @Test
    fun `AC1 - commission - the contract rate on the base, rounded half-up to the nearest 1 000`() {
        assertEquals(245_000, MandateContractRules.commission(8.33, 2_940_000))
        assertEquals(2_000, MandateContractRules.roundCommission(BigDecimal("1500")))
        assertEquals(1_000, MandateContractRules.roundCommission(BigDecimal("500")))
        assertEquals(0, MandateContractRules.roundCommission(BigDecimal("0")))
    }
```

(add `import java.math.BigDecimal` to the test file).

In `MandateViewsTest`, update `a rental contract shows its commission on the rent over the lease term` to expect
`FORMATTER.compactMoney(250_000, "XAF")` (249 900 rounds to 250 000), and add:

```kotlin
    @Test
    fun `AC1 - a rental's commission estimate reads a whole thousand`() {
        val view = view(
            MANDATE.copy(listingType = ListingType.RENTAL, price = Money(245_000, "XAF"), leaseTerm = 12),
            contract = CONTRACT.copy(commissionRate = 8.33),
        )

        // 8,33 % of 12 × 245 000 = 244 902 → 245 000; the row reads 245K FCFA, not 244,9K FCFA
        assertEquals("8,33 %\u00A0—\u00A0" + FORMATTER.compactMoney(245_000, "XAF"), view.commission)
        assertFalse(view.commission!!.contains("244,9"))
    }
```

In `MandateTemplateTest`, make `a rental's terms show its commission` use a `245 000`/month rental over 12 months
and expect `FORMATTER.compactMoney(245_000, "XAF")` (the row reads `245K FCFA`, not `244,9K FCFA`); the hint and
the remaining assertions stay, and keep #934–#936's Contrat de bail tests the file now carries.

In `MandateContractTemplateTest`, add:

```kotlin
    @Test
    fun `AC2 - a rental's commission estimate is a whole thousand`() {
        doReturn(MANDATE.copy(listingType = ListingType.RENTAL, price = Money(245_000, "XAF"), leaseTerm = 12))
            .whenever(mandateClient).get(201)

        val page = render("/mandates/201/contract")

        assertEquals(
            "Soit environ 245K FCFA (sur 2,94M FCFA).",
            text(page.selectFirst("[data-commission-estimate]")),
        )
        assertEquals("2940000", page.selectFirst("[data-commission-estimate]")?.attr("data-commission-base"))
    }

    @Test
    fun `the rounding page is the fixture of the page-script test`() {
        doReturn(MANDATE.copy(listingType = ListingType.RENTAL, price = Money(245_000, "XAF"), leaseTerm = 12))
            .whenever(mandateClient).get(201)

        ScriptFixtures.write("mandate-contract-rounding", render("/mandates/201/contract"))
    }
```

In `MandateCoBrokerageTemplateTest`, add:

```kotlin
    @Test
    fun `AC3 - the current offer carries the rounded estimate and the unrounded base`() {
        doReturn(CoBrokerage(50, Money(123_000, "XAF"), Money(2_940_000, "XAF")))
            .whenever(mandateClient).coBrokerage(201)

        val panel = render(get("/mandates/201/co-brokerage")).selectFirst("[data-co-brokerage-current]")!!

        assertEquals(
            "50 % — 123K FCFA (sur 2,94M FCFA)",
            panel.selectFirst(".co-brokerage-current__value")?.text()?.replace('\u00A0', ' '),
        )
    }

    @Test
    fun `the rounding page is the fixture of the page-script test`() {
        doReturn(CoBrokerage(50, Money(123_000, "XAF"), Money(2_940_000, "XAF")))
            .whenever(mandateClient).coBrokerage(201)

        ScriptFixtures.write("mandate-co-brokerage-rounding", render(get("/mandates/201/co-brokerage")))
    }
```

(The current offer's line is the first `.co-brokerage-current__value` of `templates/mandate/co-brokerage.html`.)

In `CoBrokerageLabelsTest`, add:

```kotlin
    @Test
    fun `AC3 - the cards and the row show the rounded estimate`() {
        val offer = CoBrokerage(50, Money(123_000, "XAF"), Money(2_940_000, "XAF"))

        assertEquals(
            CoBrokerageCallout("Co-courtage :", "50 % - " + formatter.compactMoney(123_000, "XAF")),
            CoBrokerageLabels.other(offer, formatter),
        )
        val parts = CoBrokerageLabels.parts(offer, formatter)
        assertEquals(formatter.compactMoney(123_000, "XAF"), parts.amount)
        assertEquals(formatter.compactMoney(2_940_000, "XAF"), parts.base)
    }
```

In `page-scripts.test.mjs`, add to `ALL_FIXTURES` the two fixtures `"mandate-contract-rounding"` and
`"mandate-co-brokerage-rounding"` after #934–#936's lease-agreement entries (keeping those), then add after the
lease-agreement tests:

```js
test("AC2 - mandate, contract: the commission estimate rounds half-up to the nearest 1 000", async () => {
    const { document, errors } = await load("mandate-contract-rounding");
    assert.deepEqual(errors, []);
    const input = document.querySelector("#commissionRate");
    const estimate = document.querySelector("[data-commission-estimate]");
    const amount = () => document.querySelector("[data-commission-estimate-amount]").textContent.replace(/\u00A0/g, " ");
    assert.equal(estimate.hidden, false);
    assert.equal(amount(), "245K FCFA");
    assert.equal(
        document.querySelector("[data-commission-estimate-base]").textContent.replace(/\u00A0/g, " "),
        " (sur 2,94M FCFA)"
    );
    const typed = (value) => {
        input.value = value;
        input.dispatchEvent(new document.defaultView.Event("input"));
    };
    typed("8");
    assert.equal(amount(), "235K FCFA");
    typed("8,33");
    assert.equal(amount(), "245K FCFA");
    typed("21");
    assert.equal(estimate.hidden, true);
});

test("AC3 - mandate, co-brokerage: the typed preview rounds half-up to the nearest 1 000", async () => {
    const { document, errors } = await load("mandate-co-brokerage-rounding");
    assert.deepEqual(errors, []);
    const input = document.querySelector("input[name=rate]");
    const amount = document.querySelector("[data-preview-amount]");
    assert.equal(
        document.querySelector("[data-current-amount]").textContent.replace(/\u00A0/g, " "),
        " — 123K FCFA"
    );
    input.value = "30";
    input.dispatchEvent(new document.defaultView.Event("input"));
    assert.equal(amount.textContent.replace(/\u00A0/g, " "), " — 74K FCFA");
    input.value = "50";
    input.dispatchEvent(new document.defaultView.Event("input"));
    assert.equal(amount.textContent.replace(/\u00A0/g, " "), " — 123K FCFA");
});
```

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateContractRulesTest,MandateViewsTest,MandateTemplateTest,MandateContractTemplateTest,MandateCoBrokerageTemplateTest,CoBrokerageLabelsTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: the new/updated assertions fail.

- [ ] **Step 3: Implement the Kotlin rule and use it in the two views.**

In `MandateContractRules`, add (keeping `BigDecimal` and `RoundingMode`):

```kotlin
    /** The commission amount's rounding rule (PRD-009 §5.6, D16): half-up to the nearest 1 000, a positive amount
     * never below 1 000; a non-positive amount stays 0. Mirrored by ndopify-server's `CommissionAmounts` and by
     * `mandate.js`. */
    const val COMMISSION_PRECISION = 1_000L

    /** [amount] rounded by the commission rule. */
    fun roundCommission(amount: BigDecimal): Long {
        if (amount.signum() <= 0) return 0
        val rounded = amount.divide(BigDecimal.valueOf(COMMISSION_PRECISION), 0, RoundingMode.HALF_UP)
            .multiply(BigDecimal.valueOf(COMMISSION_PRECISION))
            .toLong()
        return maxOf(COMMISSION_PRECISION, rounded)
    }

    /** The commission of [rate] percent on [base], rounded by [roundCommission]. */
    fun commission(rate: Double, base: Long): Long =
        roundCommission(BigDecimal.valueOf(rate).multiply(BigDecimal.valueOf(base)).movePointLeft(2))
```

and make `estimate` return `roundCommission(BigDecimal.valueOf(value).multiply(BigDecimal.valueOf(base)).movePointLeft(2))`
after its existing null checks; update its KDoc to “rounded half-up to the nearest 1 000 (a positive amount never
below 1 000)”.

In `MandateViews.commission`, compute the amount with the shared rule and remove the `BigDecimal` / `RoundingMode`
imports (nothing else uses them once the commission calls the rule; keep #934's `PhoneNumbers` formatting):

```kotlin
        val amount = MandateContractRules.base(mandate)?.let { base -> MandateContractRules.commission(rate, base) }
```

- [ ] **Step 4: Update `mandate.js`.**

Add the client mirror beside the other helpers and use it in both previews:

```js
    // The commission amount's rounding rule (PRD-009 §5.6), mirroring MandateContractRules.roundCommission: half-up
    // to the nearest 1 000, a positive amount never below 1 000, a non-positive amount (a zero share) 0.
    function roundCommissionAmount(amount) {
        if (!(amount > 0)) return 0;
        return Math.max(1000, Math.round(amount / 1000) * 1000);
    }
```

- in `initCommissionEstimate`: `Math.round(base * rate / 100)` becomes
  `roundCommissionAmount(base * rate / 100)`;
- in `initMandateCoBrokerage`: `Math.round(currentAmount * rate / currentRate)` becomes
  `roundCommissionAmount(currentAmount * rate / currentRate)`;
- update the header's clauses for the contract estimate and the co-brokerage preview to say the amounts are rounded
  by the commission rule (and that the preview derives from the saved offer).

- [ ] **Step 5: Fold the approved prototype's #940 delta into the standing prototype.**

In `docs/prototype/partner-central/v2/assets/js/partner-central.js`, from
`git show origin/bir:.bir/prd/009-closing-commission-email/prototype/partner-central/assets/js/partner-central.js`,
bring **only**:

- the `roundCommissionAmount(amount)` function (the `if (!(amount > 0)) return 0; return Math.max(1000,
  Math.round(amount / 1000) * 1000);` rule), placed beside `coBrokerageOf`;
- its use in `coBrokerageOf` (`var commission = roundCommissionAmount(base * rate / 100);` then `amount:
  roundCommissionAmount(commission * share / 100)`), keeping the current base;
- its use in `commissionLabel` (`roundCommissionAmount(base * value / 100)`);
- its use in `initMandateContract`'s `renderEstimate` (`roundCommissionAmount(base * rate / 100)`);
- its use in `initMandateCoBrokerage`'s `renderPreview` (`roundCommissionAmount(current.amount * rate /
  current.share)`).

Do **not** copy the PRD prototype's new closed-mandate fixtures (`322`, `324`, `325`), offers `8080`–`8082`,
`RECORDED_COMMISSIONS`, `recordedCommissionOf`, the closed-state branches (#942) or `performance.html` /
`performance.css` (#943), and do not change any HTML or CSS. In `docs/prototype/partner-central/v2/README.md`, add
only a row to the changes table for #940 right after #936's row (commission amounts round half-up to the nearest
1 000 on the mandate page, the contract send page, the co-brokerage page, another agent's listing and the
match/proposal cards; prices, rents and bases stay unrounded) and a short `## To review #940` section after
`## To review #936` and before `## Out of scope`, naming the review URLs (`mandate.html?id=204`,
`mandate/contract.html?id=204`, `mandate/co-brokerage.html?id=301`, `listing.html?id=5001`); never revert
#934–#936's rows or sections, nor touch the lease-agreement pages and assets.

- [ ] **Step 6: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateContractRulesTest,MandateViewsTest,MandateTemplateTest,MandateContractTemplateTest,MandateCoBrokerageTemplateTest,CoBrokerageLabelsTest' -Dsurefire.failIfNoSpecifiedTests=false`, then `mvn -pl modules/ndopify-partner-central -am test` (which runs the page-script tests). Expected: PASS.

---

### Task 3: The sandbox mirror of the rule (AC3, AC4)

**Files:**
- Create: `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxCommissions.kt`
- Modify: `modules/ndopify-sandbox/src/main/kotlin/com/wutsi/ndopify/sandbox/world/SandboxListings.kt`
- Test: `modules/ndopify-sandbox/src/test/kotlin/com/wutsi/ndopify/sandbox/world/SandboxCommissionsTest.kt` (new),
  `.../SandboxListingsTest.kt`, `.../SandboxMandatesTest.kt`,
  `.../endpoint/MandateEndpointsTest.kt`

**Interfaces:**
- Consumes: `SandboxListings.coBrokerage(listing, mandates)`'s inputs (the listing's mandate contract rate, the
  listing's price/lease term and `CO_BROKERAGE_RATE`); the existing `SandboxMandates.coBrokerages` constants
  (already whole thousands).
- Produces: `SandboxCommissions.round(amount: BigDecimal): Long` and
  `SandboxCommissions.coBrokerage(commissionRate: Double, base: Long, rate: Int): Long` in
  `com.wutsi.ndopify.sandbox.world`, mirroring `ndopify-server`'s `CommissionAmounts` and
  `CoBrokerageEstimates.of`. The sandbox adds no fixture and changes no existing sample's value.
- Weighed against: calling `Math.round(commissionRate * rate * base / 10_000)` (rejected: one-step rounding gives
  the server's old figure, not the story's rule); duplicating the formula inline in `SandboxListings` (rejected:
  the rule is unit-tested once).

- [ ] **Step 1: Write the failing sandbox tests.**

Add `SandboxCommissionsTest`:

```kotlin
package com.wutsi.ndopify.sandbox.world

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals

/** The sandbox mirror of the commission rounding rule. */
class SandboxCommissionsTest {
    @Test
    fun `AC3 - the co-brokerage estimate is the rounded commission times the share, rounded`() {
        // PRD-009 §5.6: 245 000 × 12 at 8,33 % = 244 902 → 245 000; 50 % = 122 500 → 123 000
        assertEquals(123_000, SandboxCommissions.coBrokerage(8.33, 2_940_000, 50))
        assertEquals(50_000, SandboxCommissions.coBrokerage(8.33, 1_200_000, 50))
        assertEquals(625_000, SandboxCommissions.coBrokerage(5.0, 25_000_000, 50))
        assertEquals(0, SandboxCommissions.coBrokerage(5.0, 25_000_000, 0))
    }

    @Test
    fun `AC3 - rounds half-up, never below 1 000 for a positive amount`() {
        assertEquals(2_000, SandboxCommissions.round(BigDecimal("1500")))
        assertEquals(1_000, SandboxCommissions.round(BigDecimal("1499")))
        assertEquals(1_000, SandboxCommissions.round(BigDecimal("500")))
        assertEquals(0, SandboxCommissions.round(BigDecimal("0")))
    }
}
```

`SandboxListingsTest`'s existing `assertEquals(240_000L * 12, other.base!!.amount)` already pins AC4's unrounded
base on the sandbox. Update `SandboxListingsTest`'s `AC3 - the stats and co-brokerage shares are the server's`:
`assertEquals(SandboxCommissions.coBrokerage(SandboxListings.OTHER_COMMISSION_RATE, 240_000L * 12,
SandboxListings.CO_BROKERAGE_RATE), other.amount!!.amount)` (the value stays `144_000`). The #934–#936 lease
listings (`LEASE_RENT = 295_000` over 12 months at 10 %) stay `177 000` under the two-step rule; leave the listing,
status and count tests as they are.
Update `SandboxMandatesTest`'s `AC6 - the sale's owner check is verified and its co-brokerage share follows the
server's formula` (the file now has a second `AC6 - ` test):
`assertEquals(SandboxCommissions.coBrokerage(rate, sale.price.amount, share.rate), share.amount!!.amount)` (stays
`2_125_000`).
In `MandateEndpointsTest`'s `AC3 - the new rental and its owner check and co-brokerage share`, add
`assertEquals(144_000, share.coBrokerage.amount!!.amount)` (keep the lease mandates in the list and status tests).

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-sandbox -am test -Dtest='SandboxCommissionsTest,SandboxListingsTest,SandboxMandatesTest,MandateEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: fail (the new class is missing).

- [ ] **Step 3: Implement the mirror.**

Create `SandboxCommissions.kt`:

```kotlin
package com.wutsi.ndopify.sandbox.world

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * The sandbox's mirror of the commission rounding rule (PRD-009 §5.6, D16), as ndopify-server's
 * `CommissionAmounts` and `CoBrokerageEstimates.of` compute it: half-up to the nearest 1 000 units of the mandate's
 * currency, a positive amount never below 1 000, a zero share 0. Prices, rents and bases are never rounded.
 */
object SandboxCommissions {
    const val PRECISION = 1_000L

    /** [amount] rounded half-up to the nearest 1 000; 0 for a non-positive amount, at least 1 000 otherwise. */
    fun round(amount: BigDecimal): Long {
        if (amount.signum() <= 0) return 0
        val rounded = amount.divide(BigDecimal.valueOf(PRECISION), 0, RoundingMode.HALF_UP)
            .multiply(BigDecimal.valueOf(PRECISION))
            .toLong()
        return maxOf(PRECISION, rounded)
    }

    /** The co-brokerage estimate: the rounded commission of [commissionRate] percent on [base], times [rate], rounded. */
    fun coBrokerage(commissionRate: Double, base: Long, rate: Int): Long {
        val commission = round(
            BigDecimal.valueOf(commissionRate).multiply(BigDecimal.valueOf(base)).movePointLeft(2),
        )
        if (rate <= 0) return 0
        return round(BigDecimal.valueOf(commission).multiply(BigDecimal.valueOf(rate.toLong())).movePointLeft(2))
    }
}
```

In `SandboxListings.coBrokerage`, replace the one-line `Math.round(...)` with
`val amount = SandboxCommissions.coBrokerage(commissionRate, base, CO_BROKERAGE_RATE)` and update its KDoc to name
the rounding rule.

- [ ] **Step 4: Run** `mvn -Pfast -pl modules/ndopify-sandbox -am test -Dtest='SandboxCommissionsTest,SandboxListingsTest,SandboxMandatesTest,MandateEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: PASS.

---

## QA

```yaml
- ac: AC1
  type: covered
  title: "The mandate page's live commission estimate is a whole thousand"
  note: MandateContractRulesTest and MandateViewsTest pin the 245 000 × 12 at 8,33 % example (244 902 → 245 000), the half-up boundaries and the 1 000 floor; MandateTemplateTest pins the Commission row reading 245K FCFA and keeping its unrounded base hint; the mandate page's compact money hides some differences (119 952 → 120 000 both read 120K), so the rule is pinned at the view level too.
- ac: AC2
  type: covered
  title: "The contract send page's estimate and its typed preview are whole thousands"
  note: MandateContractRulesTest and MandateContractTemplateTest pin the server-rendered estimate (soit environ 245K FCFA sur 2,94M FCFA) and the unrounded base; the page-scripts test on mandate-contract-rounding pins the preview following the typed rate (8 → 235K, 8,33 → 245K) and hiding on an invalid rate; the existing mandate-contract test stays green.
- ac: AC3
  type: covered
  title: "Every co-brokerage estimate is the rounded commission times the share, rounded by the same rule"
  note: CommissionAmountsTest, CoBrokerageEstimatesTest, ListingCoBrokerageServiceTest and the two endpoint tests pin the two-step amount (50 000 instead of 49 980; 123 000 instead of 122 451), the zero share and the 1 000 floor; MandateMailLabelsTest and CoBrokerageLabelsTest pin the e-mail line and the card/row text; MandateCoBrokerageTemplateTest and the page-scripts test on mandate-co-brokerage-rounding pin the current offer and the typed preview (74K); SandboxCommissionsTest, SandboxListingsTest and MandateEndpointsTest pin the sandbox mirror and endpoint amount.
- ac: AC4
  type: covered
  title: "Prices, rents, bases, deal values and closed-deals totals stay unrounded"
  note: CoBrokerageEstimatesTest pins a 12 500 base staying 12 500 while its commission rounds; MandateContractRulesTest pins base() returning rent × lease term exactly; MandateContractTemplateTest pins data-commission-base and the (sur 2,94M FCFA) label; CoBrokerageLabelsTest pins the base part; no performance or closed-deals code is touched and its tests stay green.
```
