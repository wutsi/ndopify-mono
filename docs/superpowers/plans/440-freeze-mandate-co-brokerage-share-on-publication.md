# Freeze a Mandate's Co-Brokerage Share Once Its Listing Is Published — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Freeze a LISTING mandate's co-brokerage share once its listing has been published, and show the share's amount on the co-brokerage form page (with a live preview as the agent types) while toning the rate down on the match cards.

**Architecture:** `ndopify-dto` gains the 409 `MANDATE_CO_BROKERAGE_LOCKED` code, released first. `ndopify-server` refuses a co-brokerage change on a mandate whose listing has a `published_at`, through a `MandateListingPublication` interface the listing domain implements (the same direction as `OriginListingResolver`). `ndopify-partner-central` hides the *Modifier* and shows a frozen hint, adds the current offer, the basis sentence and a script-enhanced live estimate to the form page, and ports the approved prototype's CSS for the row border and the card rate.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA + Flyway/MySQL 8, Thymeleaf 3, JUnit 5 + `kotlin.test`, Mockito-Kotlin, MockMvc + jsoup, the esbuild `partner-central` bundle and its `node:test` + jsdom suite.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/440 — the enriched story (the design artifact), after #427's merged work.

**Approved prototype (on the default branch with this plan — the baseline to port, not to design again):**

- `modules/ndopify-partner-central/src/main/html/v2/mandate.html` — the frozen *Co-courtage* section (`?listing=published`) and the toned-down `.co-brokerage-highlight`.
- `modules/ndopify-partner-central/src/main/html/v2/mandate/co-brokerage.html` — the current offer, the basis sentence and the live *Nouveau co-courtage (estimation)* line.
- `modules/ndopify-partner-central/src/main/html/v2/assets/css/home.css` — `.co-brokerage .review__item`, `.co-brokerage-current*`, `.co-brokerage-highlight__share/amount`.
- `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js` — the frozen state and the preview arithmetic.
- `modules/ndopify-partner-central/src/main/html/v2/README.md` — the #440 record, states and critique.

## Global Constraints

- **Modules:** `modules/ndopify-dto` (released first), `modules/ndopify-server`, `modules/ndopify-partner-central`. `ndopify-web`, `ndopify-esignature` and `ndopify-web-core` are untouched.
- **API-3 / API-4:** additive only — one new 409 error code; `CoBrokerage`, `Mandate`, `Match`, `Listing` and `ListingSummary` keep their fields. The co-brokerage action's check order: 404 `MANDATE_NOT_FOUND` → 403 `MANDATE_ACCESS_DENIED` → 409 `MANDATE_ALREADY_CLOSED` → 409 `MANDATE_CO_BROKERAGE_LOCKED` → 400 `HTTP_INVALID_PARAMETER` (rate) → 409 `MANDATE_VERSION_CONFLICT`.
- **API-5 / DRY-4:** the DTO change is committed, merged and released, and `<ndopify-dto.version>` bumped, before the server and Partner Central build against it (Task 1 is the gate).
- **DATA-3:** no migration — `T_LISTING.published_at` already exists; the lock reads it and never writes it.
- **TEN-1 / TEN-2:** the lock query runs through the tenant-filtered `ListingRepository`; no hand-written tenant predicate.
- **AUTH-2 / AUTH-3:** the co-brokerage action's access is unchanged (the assigned agent or an admin); the lock is a state conflict, never a permission.
- **SOC-1 / DRY-1:** the estimate formula stays in `CoBrokerageEstimates`; the frozen sentence, the estimate sentence and the compact amount stay in `CoBrokerageLabels`; the live preview derives from the server's current offer and never recomputes a commission rate.
- **KISS-1 / YAGNI-1:** no new endpoint, no new DTO field, no per-tenant lock flag, no history table, no settlement.
- **TDD-2 / TDD-3:** every test asserts observable behaviour through the endpoint, the service, the rendered HTML or the jsdom page; the repository's `kotlin.test`, mockito-kotlin, MockMvc + jsoup and `node:test` conventions.
- **WEB-1 / WEB-5 / A11Y-4 / A11Y-5:** the mandate page and the form post without JavaScript; the live preview is an enhancement; amounts go through `TenantFormatter` / `NdUtil.compactNumber`; the frozen hint and the card rate carry meaning in text and weight, never colour alone; the form keeps its one French error.
- **WEB-5 / DRY-1:** wherever the base accompanies the share, it reads in parentheses — `40 % — 57,6K FCFA (sur 1,44M FCFA)`, never `, sur …` — on the mandate row and the form page's current offer. The match / proposal cards and the read-only listing line carry no base.
- **DS-1 / DS-2 / DS-5:** the approved prototype's tokens and its named `.co-brokerage-current` / `.co-brokerage-highlight` variants are ported, not redesigned.
- **DOC-3:** both modules' `CLAUDE.md` change in the same PR as the behaviour.
- **OPS-1:** the form page's listing read uses the existing `NdListingClient` (bounded by `RestConfiguration`); no new client or timeout.
- **PRIV-2 / PRIV-13:** the share and its estimate stay agent-side; the listing read adds no customer data, and no log line carries the amount.

## Review Focus

1. **The lock's place in the error order.** A published listing with an out-of-range value answers 409 `MANDATE_CO_BROKERAGE_LOCKED`, not 400; a CLOSED/CANCELLED mandate still answers 409 `MANDATE_ALREADY_CLOSED` first; a stale version on a published listing answers the lock, not the version conflict. Pinned by Task 2's endpoint tests.
2. **`publishedAt` rather than a single status.** A listing that was published and is now SOLD or RENTED stays locked; a never-published listing stays editable. Pinned by Task 2's PUBLISHED and DRAFT fixture rows.
3. **The mandate domain never depends on the listing domain.** `MandateService` injects `MandateListingPublication`, never `ListingRepository`; the listing domain implements it. A server compile with no listing import under `mandate/server` proves it.
4. **The form page's listing read failure.** A failed `findIdByMandate` / `get` redirects with `CHANGED`, never renders a form the server will refuse. Pinned by Task 4's controller test.
5. **The live preview.** It derives from the current offer (`current amount × typed rate ÷ current rate`), is hidden for an empty/invalid value, shows the typed share alone with a 0 rate or no amount, never `0 FCFA` / `NaN`, and never changes the saved line. Pinned by Task 5's jsdom test.
6. **The frozen hint vs a closed/cancelled mandate.** A CLOSED/CANCELLED mandate keeps today's read-only state and never shows the frozen hint. Pinned by Task 3's view test.
7. **The read-only listing line.** Another agent's published listing still shows the share and amount (or the share alone), with or without `?match=`; `ListingController` and `listing.html` are untouched. Pinned by the existing listing template tests.

---

### Task 1: The DTO lock code (a release gate for every other task)

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt` (the mandate block, after `MANDATE_ALREADY_CLOSED`)
- Modify: `pom.xml:52` (`<ndopify-dto.version>`)

**Interfaces:**
- Produces: `ErrorCode.MANDATE_CO_BROKERAGE_LOCKED` — consumed by Task 2.

- [ ] **Step 1: Add the error code**

```kotlin
/** A listing mandate's co-brokerage share is frozen once its listing is published (#440). */
val MANDATE_CO_BROKERAGE_LOCKED = "$PREFIX:mandate:co-brokerage-locked"
```

Its URN is `urn:wutsi:ndopify:error:mandate:co-brokerage-locked`; a 409, one meaning.

- [ ] **Step 2: Build the DTO alone**

Run: `mvn -q -pl modules/ndopify-dto -am install -DskipTests`
Expected: BUILD SUCCESS.

- [ ] **Step 3: Open, merge and release the DTO change**

Commit `feat(dto): add the co-brokerage lock error code` (`Refs #440`), open its PR and get it merged. Merging to `main` runs
`ndopify-dto-main.yml`, which releases the next version (currently `0.0.122-SNAPSHOT` → `0.0.122`) and tags it.
Expected: the workflow completes, and `git fetch --tags && git tag --list 'ndopify-dto-*'` shows the new tag.

- [ ] **Step 4: Consume the released version**

Rebase the story branch on `main`, set `<ndopify-dto.version>` in `pom.xml` to the released version, and commit
`fix dependencies: ndopify-dto <version>`.

Run: `mvn -q -pl modules/ndopify-server -am -DskipTests compile`
Expected: BUILD SUCCESS — no `-SNAPSHOT` remains in `pom.xml`.

---

### Task 2: The published-listing gate in ndopify-server

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateListingPublication.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingMandatePublication.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/dao/ListingRepository.kt:27`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt:72-99,196-213`
- Modify: `modules/ndopify-server/CLAUDE.md` (the *mandate* domain's **Co-brokerage** paragraph)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/UpdateMandateCoBrokerageEndpointTest.kt`
- Test fixture: `modules/ndopify-server/src/test/resources/db/test/mandate/UpdateMandateCoBrokerageEndpoint.sql`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceTest.kt:70-97`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceCloseDealTest.kt:30-52`

**Interfaces:**
- Consumes: `ErrorCode.MANDATE_CO_BROKERAGE_LOCKED` (Task 1).
- Produces: `MandateListingPublication.isPublished(mandateId: Long): Boolean`; `ListingRepository.existsByMandateIdAndPublishedAtIsNotNull(mandateId: Long): Boolean`.

- [ ] **Step 1: Add the fixture rows**

Append to `UpdateMandateCoBrokerageEndpoint.sql`: a published LISTING mandate (10, APPROVED) with a PUBLISHED listing
(1000, `published_at` set), and an editable LISTING mandate (11, APPROVED) with a DRAFT listing (1001, `published_at`
NULL). Both are agent 20's, customer 10, city 2370201, with a signed `c-10` / `c-11` SALE_LISTING contract at 5 %.

```sql
INSERT INTO T_CONTRACT(
    id, tenant_id, number, type, status, content_url, content_hash, duration_months, commission_rate,
    commission_rate_percent, signature_requested_at, signature_deadline
) VALUES
    ('c-10', 1, 'MNDT-2026-000010', 'SALE_LISTING', 'SIGNED', 'https://cdn.ndopify.com/10.html', NULL, 6, 5, 5.00, NULL, NULL),
    ('c-11', 1, 'MNDT-2026-000011', 'SALE_LISTING', 'SIGNED', 'https://cdn.ndopify.com/11.html', NULL, 6, 5, 5.00, NULL, NULL);

INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, contract_id, status, mandate_type, listing_type, city_id, property_type,
    rooms, price, price_periodicity_type, currency_code, final_price, co_brokerage_rate, version,
    created_at, modified_at
) VALUES
    (10, 1, 10, 20, 'c-10', 'APPROVED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (11, 1, 10, 20, 'c-11', 'APPROVED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00');

INSERT INTO T_LISTING(
    id, tenant_id, version, mandate_id, agent_id, property_category, listing_type, status, city_id, price,
    currency_code, price_periodicity_type, created_at, modified_at, published_at, ownership_verified
) VALUES
    (1000, 1, 0, 10, 20, 'RESIDENTIAL', 'SALE', 'PUBLISHED', 2370201, 25000000, 'XAF', 'NONE', '2024-06-10 00:00:00', '2024-06-10 00:00:00', '2024-06-11 00:00:00', true),
    (1001, 1, 0, 11, 20, 'RESIDENTIAL', 'SALE', 'DRAFT', 2370201, 25000000, 'XAF', 'NONE', '2024-06-10 00:00:00', '2024-06-10 00:00:00', NULL, false);
```

- [ ] **Step 2: Write the failing endpoint tests**

Add to `UpdateMandateCoBrokerageEndpointTest`:

```kotlin
@Test
fun `update - a published listing is 409`() {
    val response = rest.postForEntity(
        "/v1/mandates/10/co-brokerage",
        UpdateMandateCoBrokerageRequest(rate = 20, version = 0),
        ErrorResponse::class.java,
    )

    assertEquals(HttpStatus.CONFLICT, response.statusCode)
    assertEquals(ErrorCode.MANDATE_CO_BROKERAGE_LOCKED, response.body!!.error.code)
    assertEquals(50, mandateDao.findById(10).get().coBrokerageRate)
}

@Test
fun `update - a published listing refuses an invalid share with the lock`() {
    val response = rest.postForEntity(
        "/v1/mandates/10/co-brokerage",
        UpdateMandateCoBrokerageRequest(rate = 51),
        ErrorResponse::class.java,
    )

    assertEquals(HttpStatus.CONFLICT, response.statusCode)
    assertEquals(ErrorCode.MANDATE_CO_BROKERAGE_LOCKED, response.body!!.error.code)
}

@Test
fun `update - an unpublished listing still stores the share`() {
    val response = rest.postForEntity(
        "/v1/mandates/11/co-brokerage",
        UpdateMandateCoBrokerageRequest(rate = 30, version = 0),
        GetMandateCoBrokerageResponse::class.java,
    )

    assertEquals(HttpStatus.OK, response.statusCode)
    assertEquals(30, response.body!!.coBrokerage.rate)
    assertEquals(30, mandateDao.findById(11).get().coBrokerageRate)
}
```

- [ ] **Step 3: Run the tests to verify they fail**

Run: `mvn -q -pl modules/ndopify-server -am test -Dtest=UpdateMandateCoBrokerageEndpointTest`
Expected: FAIL — the published-listing cases answer 200 (`update - stores the share` already uses the SEARCH mandate 1).

- [ ] **Step 4: Declare the mandate-domain interface**

```kotlin
package com.wutsi.ndopify.mandate.server.service

/**
 * Whether a mandate's listing has been published. Declared by the mandate domain and implemented by the listing
 * domain ([com.wutsi.ndopify.listing.server.service.ListingMandatePublication]), so that the mandate never depends
 * on the listing one: the co-brokerage share freezes through this interface only.
 */
interface MandateListingPublication {
    /** True once the mandate's listing was published (PUBLISHED, SOLD or RENTED); false without a listing. */
    fun isPublished(mandateId: Long): Boolean
}
```

- [ ] **Step 5: Add the listing-domain implementation and query**

Add to `ListingRepository`:

```kotlin
// #440: the co-brokerage share freezes once the mandate's listing has ever been published
fun existsByMandateIdAndPublishedAtIsNotNull(mandateId: Long): Boolean
```

Create `ListingMandatePublication`:

```kotlin
package com.wutsi.ndopify.listing.server.service

import com.wutsi.ndopify.listing.server.dao.ListingRepository
import com.wutsi.ndopify.mandate.server.service.MandateListingPublication
import org.springframework.stereotype.Service

/** The listing domain's [MandateListingPublication]: the mandate's listing, once it has a `publishedAt`. */
@Service
class ListingMandatePublication(
    private val dao: ListingRepository,
) : MandateListingPublication {
    override fun isPublished(mandateId: Long): Boolean = dao.existsByMandateIdAndPublishedAtIsNotNull(mandateId)
}
```

- [ ] **Step 6: Refuse the write in `MandateService.updateCoBrokerage`**

Inject `private val listingPublication: MandateListingPublication` beside the other collaborators (after
`originListingResolver`). In `updateCoBrokerage`, after `ensureNotClosed(mandate)` and before the rate range check:

```kotlin
if (mandate.mandateType == MandateType.LISTING && listingPublication.isPublished(mandate.id!!)) {
    throw ConflictException(error = Error(code = ErrorCode.MANDATE_CO_BROKERAGE_LOCKED))
}
```

Update its KDoc to the order above: `404 MANDATE_NOT_FOUND, 403 MANDATE_ACCESS_DENIED, 409 MANDATE_ALREADY_CLOSED,
409 MANDATE_CO_BROKERAGE_LOCKED (a LISTING mandate whose listing is published), 400 HTTP_INVALID_PARAMETER (rate
outside 0..50), then 409 MANDATE_VERSION_CONFLICT`.

Update the two unit tests that construct `MandateService`: `MandateServiceTest` gets a
`private val listingPublication = mock<MandateListingPublication>()` field passed as `listingPublication = listingPublication`;
`MandateServiceCloseDealTest` passes `listingPublication = mock()`. A mock answers `false`, so their existing cases keep
their behaviour.

- [ ] **Step 7: Run the tests to verify they pass**

Run: `mvn -q -pl modules/ndopify-server -am test -Dtest=UpdateMandateCoBrokerageEndpointTest`
Expected: PASS (the three new tests and every existing one).

- [ ] **Step 8: Update the server's module note**

In `modules/ndopify-server/CLAUDE.md`, the mandate domain's **Co-brokerage** paragraph: add the lock — a LISTING
mandate whose listing has a `published_at` refuses the write with 409 `MANDATE_CO_BROKERAGE_LOCKED`, checked after
`MANDATE_ALREADY_CLOSED` and before the range check; the fact comes from the listing domain through
`MandateListingPublication` (the mandate never depends on the listing domain); the listing projection and the e-mail
are unchanged.

- [ ] **Step 9: Commit**

```bash
git add modules/ndopify-server
git commit -m "feat(server): freeze a mandate's co-brokerage share once its listing is published" -m "Refs #440"
```

---

### Task 3: Partner Central — the frozen mandate section and the toned-down card rate

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateView.kt:70-78`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt:53-63,145-151`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt:405-416,792-808`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html:142-156` (the row's base in parentheses)
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css` (the `.co-brokerage` / `.co-brokerage-highlight` block)
- Modify: `modules/ndopify-partner-central/CLAUDE.md` (the **Co-courtage** paragraph)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/CoBrokerageLabelsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `CoBrokerage`, `CoBrokerageEstimates` (already on `main`).
- Produces: `CoBrokerageLabels.frozen(hasAmount: Boolean): String`; `MandateViews.of(..., coBrokerage: CoBrokerage? = null, listingPublished: Boolean = false)`.

- [ ] **Step 1: Write the failing label and view tests**

`CoBrokerageLabelsTest`:

```kotlin
@Test
fun `a frozen row names the publication and keeps the estimate caveat`() {
    assertEquals(
        "Le co-courtage est figé depuis la publication de l'annonce.",
        CoBrokerageLabels.frozen(hasAmount = false),
    )
    assertEquals(
        "Le co-courtage est figé depuis la publication de l'annonce ; le montant reste une estimation.",
        CoBrokerageLabels.frozen(hasAmount = true),
    )
}
```

`MandateViewsTest` (the existing `view()` helper gains `listingPublished: Boolean = false`):

```kotlin
@Test
fun `a published listing freezes the share and words the hint`() {
    val view = view(
        APPROVED.copy(mandateType = MandateType.LISTING, listingType = ListingType.SALE),
        coBrokerage = CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")),
        listingPublished = true,
    )

    assertFalse(view.coBrokerage!!.editable)
    assertTrue(view.coBrokerage!!.hint!!.startsWith("Le co-courtage est figé"))
}

@Test
fun `a closed mandate with a published listing keeps its estimate hint`() {
    val view = view(
        APPROVED.copy(
            status = MandateStatus.CLOSED,
            mandateType = MandateType.LISTING,
            listingType = ListingType.SALE,
        ),
        coBrokerage = CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")),
        listingPublished = true,
    )

    assertFalse(view.coBrokerage!!.editable)
    assertEquals("Estimé sur le prix du mandat ; le montant définitif dépend de la vente.", view.coBrokerage!!.hint)
}
```

- [ ] **Step 2: Write the failing template test**

In `MandateTemplateTest`, using the existing `listingClient` mock:

```kotlin
@Test
fun `a published listing's co-brokerage has no modifier and the frozen hint`() {
    doReturn(MANDATE.copy(status = MandateStatus.APPROVED, mandateType = MandateType.LISTING, listingType = ListingType.SALE))
        .whenever(mandateClient).get(201)
    doReturn(OwnershipVerification(OwnershipVerificationStatus.VERIFIED)).whenever(mandateClient).ownership(201)
    doReturn(501L).whenever(listingClient).findIdByMandate(201, 20)
    doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = Date()))
        .whenever(listingClient).get(501)
    // A published listing also builds its Propositions: this test only cares about the co-brokerage section
    doReturn(emptyList<Any>()).whenever(matchClient).searchByListings(listOf(501), MatchRules.SENT)
    doReturn(CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")))
        .whenever(mandateClient).coBrokerage(201)

    val section = coBrokerageSection()

    assertNull(section.selectFirst("a[data-co-brokerage-edit]"))
    assertEquals(
        "Le co-courtage est figé depuis la publication de l'annonce ; le montant reste une estimation.",
        section.selectFirst(".co-brokerage__hint")?.text(),
    )
}
```

Also update the existing `a sale's co-brokerage section reads the share, the estimate, the base and the hint` test: its row
now reads `50 % — 6,25M FCFA (sur 250M FCFA)` (the base in parentheses, not `, sur …`).

- [ ] **Step 3: Run the tests to verify they fail**

Run: `mvn -q -pl modules/ndopify-partner-central -am test -Dtest='CoBrokerageLabelsTest,MandateViewsTest,MandateTemplateTest'`
Expected: FAIL — `frozen` does not exist; the view still marks the section editable; the template still shows *Modifier*.

- [ ] **Step 4: Implement the label, the view and the controller**

`CoBrokerageLabels`:

```kotlin
/** The frozen row's hint, once the listing is published; the estimate's caveat stays when an amount is shown. */
fun frozen(hasAmount: Boolean): String =
    "Le co-courtage est figé depuis la publication de l'annonce" +
        if (hasAmount) " ; le montant reste une estimation." else "."
```

`MandateViews.of` gains `listingPublished: Boolean = false` and builds:

```kotlin
coBrokerage = coBrokerage?.let { offer ->
    CoBrokerageView(
        parts = CoBrokerageLabels.parts(offer, formatter),
        hint = if (status in MandateRules.ACTIVE && listingPublished) {
            CoBrokerageLabels.frozen(offer.amount != null)
        } else {
            offer.amount?.let { CoBrokerageLabels.hint(sale) }
        },
        editable = status in MandateRules.ACTIVE && !listingPublished,
    )
}
```

`MandateController.show` passes `listing?.publishedAt != null` as the last argument to its `view(...)` helper, which
passes it on to `MandateViews.of`. A SEARCH mandate's `listing` is null (the `listingId` helper returns null), so the
flag is false; a CLOSED/CANCELLED mandate keeps its estimate hint because `status in ACTIVE` is false.

- [ ] **Step 5: Port the prototype's CSS**

In `src/main/assets/css/home.css`, under the co-brokerage block:

- Add `.co-brokerage .review__item { border-bottom: 0; }` — the `.co-brokerage + .mandate-progress` top border is the
  one separator (the prototype's comment explains it).
- Replace `.co-brokerage-highlight__share`'s filled badge rule with `font: 700 var(--step-hint) / 1.4 var(--font-body);
  font-variant-numeric: tabular-nums; white-space: nowrap;`, and `.co-brokerage-highlight__amount` with
  `font: 600 var(--step-hint) / 1.4 var(--font-body); overflow-wrap: break-word;`.
- Keep the rest of the block (the info surface, the label, the flex layout) as it is.

In `templates/mandate.html`, the row keeps its markup and classes; change the base separators so the base reads in
parentheses: `, sur&nbsp;` becomes ` (sur&nbsp;` and a closing `)` follows the base value. The row then reads
`50 % — 6,25M FCFA (sur 250M FCFA)`. The prototype's `assets/css/home.css` and `mandate.html` are the exact baseline.

- [ ] **Step 6: Run the tests to verify they pass**

Run: `mvn -q -pl modules/ndopify-partner-central -am test -Dtest='CoBrokerageLabelsTest,MandateViewsTest,MandateTemplateTest'`
Expected: PASS.

- [ ] **Step 7: Update the module note**

In `modules/ndopify-partner-central/CLAUDE.md`, the **Co-courtage** paragraph: the *Modifier* and the form are gone
once the mandate's listing is published (the frozen hint replaces the estimate hint; a CLOSED/CANCELLED mandate keeps
its existing read-only state), and the match/proposal card's rate is at the card's fact size, bold, with the compact
amount beside it (no filled badge).

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-partner-central
git commit -m "feat(npc): freeze the co-brokerage share once the listing is published" -m "Refs #440"
```

---

### Task 4: Partner Central — the form page's current offer and basis sentence

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageController.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate/co-brokerage.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css` (the `.co-brokerage-current*` block)
- Modify: `modules/ndopify-partner-central/CLAUDE.md` (the **Co-courtage** paragraph)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageTemplateTest.kt`

**Interfaces:**
- Consumes: `NdListingClient.findIdByMandate(mandateId, agentId): Long?`, `NdListingClient.get(id): Listing`,
  `CoBrokerageLabels.parts(offer, formatter): CoBrokerageParts`.
- Produces: the model `parts: CoBrokerageParts?`, `offer: CoBrokerage?`, `currency`, `decimalSeparator`.

- [ ] **Step 1: Write the failing controller tests**

The controller gains `NdListingClient` and `TenantContext`; update the test's construction and stub
`findIdByMandate` explicitly (a mocked `Long?` method answers `0`, not `null`):

```kotlin
private val listingClient = mock<NdListingClient>()
private val tenantContext = mock<TenantContext>()

// in setUp()
doReturn(TenantFixtures.TENANT).whenever(tenantContext).getTenant()
doReturn(null).whenever(listingClient).findIdByMandate(any(), any())
```

```kotlin
@Test
fun `a published listing goes back to its page`() {
    doReturn(MANDATE.copy(status = MandateStatus.APPROVED, mandateType = MandateType.LISTING))
        .whenever(mandateClient).get(201)
    doReturn(501L).whenever(listingClient).findIdByMandate(201, 20)
    doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = Date()))
        .whenever(listingClient).get(501)

    val result = mvc.perform(get("/mandates/201/co-brokerage")).andReturn()

    assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
    verify(mandateClient, never()).coBrokerage(any())
}

@Test
fun `a failed listing read goes back with a change`() {
    doReturn(MANDATE.copy(status = MandateStatus.APPROVED, mandateType = MandateType.LISTING))
        .whenever(mandateClient).get(201)
    doThrow(RestClientException("down")).whenever(listingClient).findIdByMandate(201, 20)

    val result = mvc.perform(get("/mandates/201/co-brokerage")).andReturn()

    assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
    assertEquals(MandateController.CHANGED, outcome(result))
}

@Test
fun `an unpublished listing keeps the form open`() {
    doReturn(MANDATE.copy(status = MandateStatus.APPROVED, mandateType = MandateType.LISTING))
        .whenever(mandateClient).get(201)
    doReturn(501L).whenever(listingClient).findIdByMandate(201, 20)
    doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.DRAFT, publishedAt = null))
        .whenever(listingClient).get(501)

    val result = mvc.perform(get("/mandates/201/co-brokerage")).andReturn()

    assertEquals("mandate/co-brokerage", result.modelAndView?.viewName)
    assertEquals(CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")), model(result)["offer"])
}

@Test
fun `the form model carries the current offer parts`() {
    val result = mvc.perform(get("/mandates/201/co-brokerage")).andReturn()

    val parts = model(result)["parts"] as CoBrokerageParts
    assertEquals("50 %", parts.share)
    assertEquals("6,25M FCFA", parts.amount?.replace('\u00A0', ' '))
    assertEquals("250M FCFA", parts.base?.replace('\u00A0', ' '))
}
```

- [ ] **Step 2: Write the failing template test**

```kotlin
@Test
fun `the page repeats the current offer and names the sale's basis`() {
    doReturn(MANDATE.copy(listingType = ListingType.SALE)).whenever(mandateClient).get(201)

    val page = render(get("/mandates/201/co-brokerage"))
    val panel = page.selectFirst("[data-co-brokerage-current]")!!

    assertEquals("Votre co-courtage actuel", panel.selectFirst(".co-brokerage-current__label")?.text())
    assertEquals(
        "50 % — 6,25M FCFA (sur 250M FCFA)",
        panel.selectFirst(".co-brokerage-current__value")?.text()?.replace('\u00A0', ' '),
    )
    assertEquals(
        "Votre part s'applique au prix final de la transaction.",
        panel.selectFirst(".co-brokerage-current__basis")?.text(),
    )
    assertTrue(page.selectFirst("[data-co-brokerage-preview]")!!.hasAttr("hidden"))
    assertEquals("FCFA", page.body().attr("data-currency"))
    assertEquals(",", page.body().attr("data-decimal-separator"))
}
```

Add a rental case asserting *Votre part s'applique au total des loyers sur la durée de la location.*, and a no-estimate
case (`CoBrokerage(0)` or `CoBrokerage(50)`) asserting the share alone: no amount, no base.

- [ ] **Step 3: Run the tests to verify they fail**

Run: `mvn -q -pl modules/ndopify-partner-central -am test -Dtest='MandateCoBrokerageControllerTest,MandateCoBrokerageTemplateTest'`
Expected: FAIL — the controller has no listing gate/model, the template has no current panel.

- [ ] **Step 4: Implement the controller**

Add `private val listingClient: NdListingClient` and `private val tenantContext: TenantContext` to the constructor
(after `mandateClient`). In `show`, after the ACTIVE check:

```kotlin
when (published(mandate, agent)) {
    null -> {
        redirect.addFlashAttribute(MandateController.CO_BROKERAGE_OUTCOME, MandateController.CHANGED)
        return back(mandate.id)
    }
    true -> return back(mandate.id)
    false -> {}
}
```

The helper distinguishes "no listing" from "the read failed":

```kotlin
/** Whether the mandate's listing is published: false without a listing, null when the read failed. */
private fun published(mandate: Mandate, agent: Agent): Boolean? {
    if (mandate.mandateType != MandateType.LISTING) return false
    val id = try {
        listingClient.findIdByMandate(mandate.id, agent.id)
    } catch (ex: RestClientException) {
        LOGGER.warn("No listing of mandate ${mandate.id}: ${ex.message}")
        return null
    } ?: return false
    val listing = try {
        listingClient.get(id)
    } catch (ex: RestClientException) {
        LOGGER.warn("No listing $id of mandate ${mandate.id}: ${ex.message}")
        return null
    }
    return listing.publishedAt != null
}
```

`render` adds `parts`, `offer`, `currency` and `decimalSeparator`:

```kotlin
val parts = offer?.let { CoBrokerageLabels.parts(it, formatter()) }
model.addAttribute("parts", parts)
model.addAttribute("offer", offer)
model.addAttribute("currency", formatter().currency())
model.addAttribute("decimalSeparator", formatter().decimalSeparator())
```

`show` passes the loaded `offer`; the error path in `save` loads it as a secondary read (`lookup(...) {
mandateClient.coBrokerage(mandate.id) }`) so the current panel survives a field error. A failed read just leaves the
panel out.

- [ ] **Step 5: Port the prototype's template**

In `templates/mandate/co-brokerage.html`, add `data-currency` / `data-decimal-separator` to `<body>` and the current
panel above the form, as the prototype's `mandate/co-brokerage.html` does:

```html
<body data-page="mandate-co-brokerage"
      th:attr="data-currency=${currency}, data-decimal-separator=${decimalSeparator}">
...
<div class="co-brokerage-current" th:if="${parts != null}" data-co-brokerage-current
     th:attr="data-current-amount-value=${offer?.amount?.amount}, data-current-rate-value=${offer?.rate}">
    <p class="co-brokerage-current__label">Votre co-courtage actuel</p>
    <p class="co-brokerage-current__value"><strong class="co-brokerage-current__share"
            data-current-share th:text="${parts.share}">50&nbsp;%</strong><span class="co-brokerage-current__amount"
            data-current-amount th:if="${parts.amount != null}">&nbsp;—&nbsp;<span
            th:text="${parts.amount}">6,25M FCFA</span></span><span class="co-brokerage-current__base"
            data-current-base th:if="${parts.base != null}"> (sur&nbsp;<span
            th:text="${parts.base}">250M FCFA</span>)</span></p>
    <div class="co-brokerage-current__preview" data-co-brokerage-preview hidden>
        <p class="co-brokerage-current__label">Nouveau co-courtage (estimation)</p>
        <p class="co-brokerage-current__value"><strong class="co-brokerage-current__share" data-preview-share></strong><span
                class="co-brokerage-current__amount" data-preview-amount hidden></span></p>
    </div>
    <p class="co-brokerage-current__basis" th:if="${sale}">Votre part s'applique au prix final de la transaction.</p>
    <p class="co-brokerage-current__basis" th:unless="${sale}">Votre part s'applique au total des loyers sur la durée de
        la location.</p>
</div>
```

Port the prototype's `.co-brokerage-current*` rules from `src/main/html/v2/assets/css/home.css` to
`src/main/assets/css/home.css`.

- [ ] **Step 6: Run the tests to verify they pass**

Run: `mvn -q -pl modules/ndopify-partner-central -am test -Dtest='MandateCoBrokerageControllerTest,MandateCoBrokerageTemplateTest'`
Expected: PASS.

- [ ] **Step 7: Update the module note**

In `modules/ndopify-partner-central/CLAUDE.md`, the **Co-courtage** paragraph: the form page repeats the current
offer (share, compact amount, base) and the basis sentence (a sale's final price / a rental's total rent over its
duration); a direct URL on a frozen mandate goes back to the mandate page.

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-partner-central
git commit -m "feat(npc): show the current co-brokerage amount and its base on the form page" -m "Refs #440"
```

---

### Task 5: Partner Central — the live preview as the agent types

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/assets/js/mandate.js` (the `initMandateCoBrokerage` function and its `DOMContentLoaded` branch)
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageTemplateTest.kt` (write the `mandate-co-brokerage` script fixture)
- Test: `modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs`
- Modify: `modules/ndopify-partner-central/CLAUDE.md` (the **Co-courtage** paragraph)

**Interfaces:**
- Consumes: the `data-co-brokerage-current` panel's `data-current-amount-value` / `data-current-rate-value`;
  `NdUtil.compactNumber`, `currency()`, `decimalSeparator()` (already in `mandate.js`).

- [ ] **Step 1: Write the failing jsdom test**

In `page-scripts.test.mjs`:

```js
test("the co-brokerage page previews the new estimate as the share is typed", async () => {
    const { document, errors } = await load("mandate-co-brokerage");
    assert.deepEqual(errors, []);
    const input = document.querySelector("input[name=rate]");
    const preview = document.querySelector("[data-co-brokerage-preview]");
    assert.equal(preview.hidden, false);
    input.value = "30";
    input.dispatchEvent(new document.defaultView.Event("input"));
    assert.equal(document.querySelector("[data-preview-share]").textContent.replace(/\u00A0/g, " "), "30 %");
    assert.equal(document.querySelector("[data-preview-amount]").textContent.replace(/\u00A0/g, " "), " — 3,75M FCFA");
    input.value = "51";
    input.dispatchEvent(new document.defaultView.Event("input"));
    assert.equal(preview.hidden, true);
});
```

- [ ] **Step 2: Save the fixture from the template test**

In `MandateCoBrokerageTemplateTest`, add `ScriptFixtures.write("mandate-co-brokerage", render(get("/mandates/201/co-brokerage")))`
(import `com.wutsi.ndopify.npc.ui.ScriptFixtures`).

- [ ] **Step 3: Run the tests to verify they fail**

Run: `mvn -q -pl modules/ndopify-partner-central -am test`
Expected: the Kotlin tests pass; the jsdom test fails (the preview stays hidden / no handler).

- [ ] **Step 4: Implement the preview**

In `src/main/assets/js/mandate.js`, inside the IIFE:

```js
/* ---------- mandate/co-brokerage.html (#440) ---------- */

// The new estimate as the agent types, derived from the saved offer: current amount × typed rate ÷ current rate.
function initMandateCoBrokerage() {
    var input = document.querySelector("input[name=rate]");
    var panel = document.querySelector("[data-co-brokerage-current]");
    var preview = document.querySelector("[data-co-brokerage-preview]");
    if (!input || !panel || !preview) return;
    var currentAmount = panel.hasAttribute("data-current-amount-value")
        ? Number(panel.getAttribute("data-current-amount-value")) : null;
    var currentRate = panel.hasAttribute("data-current-rate-value")
        ? Number(panel.getAttribute("data-current-rate-value")) : null;
    var share = preview.querySelector("[data-preview-share]");
    var amount = preview.querySelector("[data-preview-amount]");
    function render() {
        var typed = input.value.trim();
        var rate = /^\d{1,2}$/.test(typed) ? Number(typed) : null;
        if (rate === null || rate > 50) {
            preview.hidden = true;
            return;
        }
        preview.hidden = false;
        share.textContent = rate + "\u00A0%";
        var value = currentAmount !== null && isFinite(currentAmount) && currentRate > 0 && rate > 0
            ? Math.round(currentAmount * rate / currentRate)
            : null;
        amount.hidden = value === null;
        if (value !== null) {
            amount.textContent = "\u00A0—\u00A0" + window.NdUtil.compactNumber(value, decimalSeparator()) +
                "\u00A0" + currency();
        }
    }
    input.addEventListener("input", render);
    render();
}
```

and in `DOMContentLoaded`:

```js
if (page === "mandate-co-brokerage") initMandateCoBrokerage();
```

- [ ] **Step 5: Run the tests to verify they pass**

Run: `mvn -q -pl modules/ndopify-partner-central -am test`
Expected: PASS, including the jsdom preview case.

- [ ] **Step 6: Update the module note**

In `modules/ndopify-partner-central/CLAUDE.md`, the **Co-courtage** paragraph: as the agent types a whole 0..50, the
form previews the new estimate (`current amount × typed share ÷ current share`, from the server's current offer; the
saved line never changes; hidden for an invalid value; the share alone with a 0 rate or no amount; a script
enhancement, the no-JS page shows the saved offer).

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-partner-central
git commit -m "feat(npc): preview the new co-brokerage amount as the agent types" -m "Refs #440"
```

---

### Task 6: Final verification

- [ ] **Step 1: Build and test the affected modules**

Run:
```bash
mvn -q -pl modules/ndopify-dto -am install -DskipTests
mvn -q -pl modules/ndopify-server -am verify
mvn -q -pl modules/ndopify-partner-central -am verify
```
Expected: BUILD SUCCESS for each — ktlint, the server's endpoint/integration tests (MySQL running), the Partner
Central unit/template tests and the jsdom page-script suite, and the coverage gates.

- [ ] **Step 2: Confirm the tree is clean**

Run: `git status --porcelain`
Expected: nothing but the files this plan changed (the plan and the prototype are already committed by the analyst).

- [ ] **Step 3: Report the result**

No commit: this task only verifies. If a test fails, fix it in the task that owns the code, not here.
