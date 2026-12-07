# The Offer Page and Form Compare the Offer with Its Listing — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A's offer page shows the listing's key facts and asking figures in a full *L'annonce* section after *Documents*, and the offer form shows each term's asking figure beside its field plus a signed compact delta for the rent or price — all from the listing both screens already read.

**Architecture:** `ndopify-partner-central` only. The offer page's `OfferViews` reuses the published listing's facts (extracted once with the listing page) and builds the asking rows; the template splits *Conditions de l'offre*, *Documents* and *L'annonce* into three full sections. The form's `OfferPropertyView` carries the listing's asks and `OfferViews.priceDelta` renders the initial signed delta; `mandate.js` restates it as the agent types, never changing the input. The approved prototype is ported into the standing prototype and the production templates; no server, DTO, web-core, migration or new read.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf 3, JUnit 5 with `kotlin.test` and `mockito-kotlin`, jsoup on the real Thymeleaf render, Thymeleaf `MockMvc` standalone, jsdom for the page script, Maven.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/591. The enriched story body and its *Prototype approved* section are the design artifact. The approved prototype is the baseline to port, never to redesign:
- https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/offer-a.html — `?state=draft` (rental), `draft-sale`, `accepted`, `accepted-sale`, `draft-listing-unreadable`, `draft-no-documents`;
- https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/offer-form.html — `rental`, `sale`, `errors`, `no-documents`, `edit`, `edit-sale`, `changed`, `edit-no-listing`;
- https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/README.md — the #591 section, its state record and critique;
- https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/README.md — PRD-001, the product input.

The story's *UI: yes* / *Shared code: none* lines stand. No open story-level prerequisite: the plan builds on merged work only (#514, #515, #516, #552, all closed). #589 and #590 are later/independent edits of the same pages; whichever lands second rebases. There is no `blockedBy` to add.

## Global Constraints

- **Modules:** `modules/ndopify-partner-central` and the approved PRD prototype. No `ndopify-server`, `ndopify-dto`, `ndopify-web-core`, `ndopify-esignature` or `ndopify-web` change; `Shared code: none`, no release, no migration.
- **SOC-1, SOC-4:** the view builds every label and formatted value from the DTOs; the template computes no business rule; the offer page and the form stay separate controllers and view builders.
- **DRY-1, DRY-4:** the listing's facts are built once (`PublishedListingViews.facts`, reused by the listing page and the offer page); the asking rows reuse `OfferRules.price`; the script's compact money is `NdUtil.compactNumber`, the client twin of `TenantFormatter.compactMoney`; no second copy of the fact icons (one fragment).
- **KISS-1:** no new abstraction, dependency, endpoint or page; the existing `review--specs`, `.listing-facts`, `.offer-sheet`, `.field__hint` and `.choices` patterns carry the change.
- **YAGNI-1:** no hero image, no new read, no counter-offer, no editable comparison; the listing is shown as read now.
- **TDD-2:** each task starts with its failing test, and the test asserts observable page/model behaviour.
- **DOC-3:** the KDocs of the changed views name the current-vs-frozen rule; feature behaviour stays out of `CLAUDE.md`; French UI, English code and docs.
- **TEN-2:** every asking figure and delta goes through `TenantFormatter` (`money`, `compactMoney`, `decimalSeparator`); the script reads the body's `data-currency` and `data-decimal-separator`, never a hard-coded "FCFA" or ",".
- **DS-1, DS-2, DS-3, DS-5:** tokens and shipped components only; the form's legend/section-title styling is a named page-level exception scoped to `[data-page="offer-form"]`; every state (default, empty, failed read, errors) is rendered; the approved prototype is ported, not redesigned.
- **WEB-1:** every page works without JavaScript; the script only restates the delta and never changes the input or the posted value.
- **A11Y-4:** the sign (+/−), not the colour alone, states the direction; every value keeps its label association; the ask/delta row wraps at 390 px.
- **PRIV-2:** *L'annonce* shows only the listing's public facts and asks — no customer, contact, identity document or private address.
- **DATA-3:** no schema, DTO field or API change; the listing both screens already read carries every value.

## Review Focus

1. **The offer's frozen record absorbs the listing's current asks.** *L'annonce* must read as the listing now, not as part of the offer's frozen terms; an agent reading a sent offer must not think the owner changed the offer. Pinned by Task 2's view tests and Task 3's template test.
2. **A failed listing read hides too much or too little.** Only *L'annonce* disappears; *Conditions* and *Documents* stay; a merely unpublished/closed listing is still read and keeps *L'annonce*. Pinned by Task 3's two template tests.
3. **The script's delta disagrees with the server's.** The static delta and the typed one must use the same compact format, currency and decimal separator; a missing `data-decimal-separator` or a hard-coded "FCFA" breaks a non-default tenant. Pinned by Task 4's delta tests, Task 5's EUR template test and Task 6's page-script test.
4. **The form's asks appear for terms the listing does not state, or the old ask row survives.** A missing `advanceRent`/`securityDeposit`/`leaseTerm` must omit its hint, and the removed `[data-offer-reference]` must not be reintroduced. Pinned by Task 4's property tests and Task 5's template test.
5. **The port drops a data attribute or the equal-state hidden.** `data-price-ask`, `data-price-period`, `data-price-delta` and `th:hidden` are what the script needs; a copied block that loses one silently stops updating. Pinned by Task 5's template test and Task 6's page-script test.
6. **The three sections break the page's spacing or the danger-zone selector.** `.offer-sheet + .offer-signatures` and `.offer-sheet + .mandate-close` still apply after the split, including when *L'annonce* is omitted. Pinned by Task 3's section-order test and the existing danger-zone tests.
7. **The form's title CSS leaks to other pages.** The `--step-h4` legend/title rule stays scoped to `[data-page="offer-form"]`; the other wizards' legends keep their size. Pinned by Task 5's template test.

---

### Task 1: Port the approved pages into the standing prototype

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/show.html`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/new.html`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/css/offers.css`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/README.md`

**Interfaces:**
- Consumes: the approved PRD pages above.
- Produces: the standing mockups the production templates are compared against; no runtime code.

- [ ] **Step 1: Read the approved pages and their #591 record.** Open `offer-a.html`, `offer-form.html` and the `README.md` #591 section; note the three sections, the *L'annonce* markup, the form's section titles, the ask/delta row and the empty-documents copy.

- [ ] **Step 2: Port the offer page.** In `v2/offer/show.html`, split the terms sheet into *Conditions de l'offre*, *Documents* and *L'annonce* (in that order, each its own `h2`), move the documents list and the empty sentence (*Aucun document transmis.*) into *Documents*, and add *L'annonce* (facts, asks, *Voir l'annonce*). Adapt the mockup's `?mandate=&match=&offer=` URLs and `../assets` paths; keep its existing state switcher.

- [ ] **Step 3: Port the form.** In `v2/offer/new.html`, remove the *Un brouillon garde ces conditions…* hint, turn *Le bien* into an `h2` section with its value, add the per-term asks and the rent/price ask + signed delta row, and add the delta CSS/JS to `v2/assets/css/offers.css` / `v2/assets/js/partner-central.js` as the approved prototype does.

- [ ] **Step 4: Verify the mockups.** `grep -n "L'annonce\|Aucun document transmis\|offer-form__section\|field__delta" modules/ndopify-partner-central/src/main/html/v2/offer/show.html modules/ndopify-partner-central/src/main/html/v2/offer/new.html` shows the new blocks; open both mockups and their state variants. Update `v2/README.md` with one line naming #591.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/html/v2
git commit -m "docs(npc): port the offer listing comparison mockups"
```

---

### Task 2: The offer page's listing view

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/PublishedListingViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt`

**Interfaces:**
- Consumes: `Listing` (`price`, `currencyCode`, `pricePeriodicityType`, `advanceRent`, `securityDeposit`, `leaseTerm`, `listingType`), `PublishedListingViews.facts` (made `internal`), `OfferRules.price`, `TenantFormatter`.
- Produces:
  - `internal fun PublishedListingViews.facts(listing: Listing, formatter: TenantFormatter): List<FactView>`
  - `data class OfferListingView(val facts: List<FactView>, val asks: List<SpecView>, val url: String)`
  - `OfferView.listing: OfferListingView?`
  - `internal fun OfferViews.listingAsks(listing: Listing, formatter: TenantFormatter): List<SpecView>`

- [ ] **Step 1: Write the failing tests.** In `OfferViewsTest`, add:

```kotlin
@Test
fun `the offer page carries the listing's facts and asks`() {
    val view = OfferViews.of(OfferFixtures.RENTAL_OFFER, OfferFixtures.RENTAL, OfferFixtures.LOCATIONS, "Sandrine Eboa", FORMATTER)

    val listing = view.listing!!
    assertEquals(listOf("2 chambres", "Meublé"), listing.facts.map { it.value })
    assertEquals(
        listOf("Loyer demandé", "Avance demandée", "Caution demandée", "Durée du bail demandée"),
        listing.asks.map { it.label },
    )
    assertEquals(FORMATTER.money(300_000) + " / mois", listing.asks.first().value)
    assertEquals("3 mois", listing.asks[1].value)
    assertEquals("2 mois", listing.asks[2].value)
    assertEquals("12 mois", listing.asks[3].value)
    assertEquals("/listings/3012", listing.url)
}

@Test
fun `a sale's asks are its price only`() {
    val view = OfferViews.of(OfferFixtures.SALE_OFFER, OfferFixtures.SALE, OfferFixtures.LOCATIONS, "Patrice Owona", FORMATTER)

    assertEquals(listOf("Prix demandé"), view.listing!!.asks.map { it.label })
    assertEquals(FORMATTER.money(250_000_000), view.listing!!.asks.single().value)
}

@Test
fun `an unreadable listing leaves no listing view`() {
    val view = OfferViews.of(OfferFixtures.RENTAL_OFFER, null, emptyMap(), null, FORMATTER)

    assertNull(view.listing)
    assertEquals("Annonce n° 3012", view.listingTitle)
}
```

- [ ] **Step 2: Run them to verify they fail.** `cd modules/ndopify-partner-central && mvn test -Dtest=OfferViewsTest` — expected: compilation failure on `OfferView.listing` / `listingAsks`.

- [ ] **Step 3: Implement the view.** Make `PublishedListingViews.facts` `internal` (keep its KDoc: the listing page and the offer page share it). In `OfferView.kt` add `OfferListingView` and `OfferView.listing: OfferListingView? = null`. In `OfferViews.of`, build:

```kotlin
listing = listing?.let {
    OfferListingView(
        facts = PublishedListingViews.facts(it, formatter),
        asks = listingAsks(it, formatter),
        url = "/listings/${it.id}",
    )
}
```

Add `listingAsks` (internal): a sale returns `listOfNotNull(price.takeIf { it > 0 }?.let { SpecView("Prix demandé", OfferRules.price(Money(it, listing.currencyCode, listing.pricePeriodicityType), formatter)) })`; a rental returns the four rows (`Loyer demandé` via `OfferRules.price`, `Avance demandée` = `"$it mois"` or `"Pas d'avance"` when 0, `Caution demandée` = `"$it mois"` or `"Pas de caution"` when 0, `Durée du bail demandée` = `"$it mois"`), each omitted when its listing field is null.

- [ ] **Step 4: Run the tests to verify they pass.** `mvn test -Dtest=OfferViewsTest` — expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/PublishedListingViews.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt
git commit -m "feat(npc): build the offer page's listing comparison view"
```

---

### Task 3: The offer page's three sections

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html`
- Create: `modules/ndopify-partner-central/src/main/resources/templates/fragments/listing-facts.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/listing.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/offers.css`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingTemplateTest.kt` (existing; prove the fragment refactor)

**Interfaces:**
- Consumes: `OfferView.listing` (Task 2), `o.documents`, `o.listingId`, the existing `review :: items` fragment.
- Produces: `fragments/listing-facts.html :: facts(List<FactView>)`; `data-offer-sheet`, `data-offer-documents-section`, `data-offer-listing` hooks.

- [ ] **Step 1: Write the failing template tests.** In `OfferTemplateTest`, replace the two tests that read `[data-offer-sheet]`'s `h3` with:

```kotlin
@Test
fun `the offer page renders conditions, documents and the listing`() {
    val page = render(get("/offers/8002"))

    val sections = page.select("section.offer-sheet")
    assertEquals(listOf("Conditions de l'offre", "Documents", "L'annonce"), sections.map { it.selectFirst("h2")?.text() })
    assertEquals("Documents", sections[1].selectFirst("h2")?.text())
    assertEquals("Aucun document transmis.", plain(sections[1].selectFirst("[data-offer-no-documents]")))
    assertEquals("Loyer demandé", sections[2].selectFirst("dl.review--specs dt")?.text())
    assertEquals("/listings/3012", sections[2].selectFirst("a[data-offer-listing-link]")?.attr("href"))
}

@Test
fun `a failed listing read leaves conditions and documents, not the listing`() {
    doThrow(ResourceAccessException("down")).whenever(listingClient).get(3012)

    val page = render(get("/offers/8002"))

    assertEquals(listOf("Conditions de l'offre", "Documents"), page.select("section.offer-sheet h2").map { it.text() })
    assertTrue(page.text().contains("Annonce n° 3012"))
    assertNull(page.selectFirst("[data-offer-listing]"))
}
```

Keep one assertion that the documents list (`[data-offer-documents]`) lives in the Documents section and that *L'annonce* has the facts (`[data-listing-facts]`).

- [ ] **Step 2: Run them to verify they fail.** `cd modules/ndopify-partner-central && mvn test -Dtest=OfferTemplateTest` — expected: FAIL (the current page has one `section.offer-sheet` with an `h3` Documents).

- [ ] **Step 3: Extract the facts fragment.** Create `templates/fragments/listing-facts.html` with the `th:switch` SVG block from `listing.html` as `th:fragment="facts(items)"`, keeping `class="listing-facts"` and `data-listing-facts`; `th:if="${!#lists.isEmpty(items)}"`. Replace `listing.html`'s inline list with `~{fragments/listing-facts :: facts(${l.published.facts})}`.

- [ ] **Step 4: Split the offer page.** In `offer/show.html`, keep the *Conditions* `section.offer-sheet[data-offer-sheet]` (customer + `offer.terms` only), add `section.offer-sheet[data-offer-documents-section]` with h2 *Documents*, the list (`data-offer-documents`) and `<p class="field__hint" th:if="${#lists.isEmpty(offer.documents)}" data-offer-no-documents>Aucun document transmis.</p>`, then `<section class="offer-sheet" data-offer-listing th:if="${offer.listing != null}">` with h2 *L'annonce*, `<div class="offer-comparison">`, the facts fragment, `<dl class="review review--specs">` over `offer.listing.asks`, and `<p><a th:href="${offer.listing.url}" data-offer-listing-link>Voir l'annonce</a></p>`. Add `.offer-comparison > * + * { margin-top: var(--space-3); }` to `offers.css`; the shipped `.listing-facts` (listing.css) styles the facts, and the `.offer-sheet` spacing rules still apply.

- [ ] **Step 5: Run the offer and listing template tests.** `mvn test -Dtest=OfferTemplateTest,ListingTemplateTest` — expected: PASS. Update the danger-zone tests (currently `zone.previousElementSibling()!!.hasAttr("data-offer-sheet")`) to assert the previous sibling `hasClass("offer-sheet")`: the last section is now *L'annonce* (`data-offer-listing`), or *Documents* (`data-offer-documents-section`) when the listing cannot be read. The *Signature* section's `.offer-sheet + .offer-signatures` rule still applies for the same reason.

- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/offer/show.html \
  modules/ndopify-partner-central/src/main/resources/templates/fragments/listing-facts.html \
  modules/ndopify-partner-central/src/main/resources/templates/listing.html \
  modules/ndopify-partner-central/src/main/assets/css/offers.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt
git commit -m "feat(npc): show the listing beside the offer's terms"
```

---

### Task 4: The form's asking figures and delta view

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt`

**Interfaces:**
- Consumes: `Listing`, `OfferForm`, `FindPropertyRules.parseAmount`, `OfferRules.price`, `TenantFormatter.compactMoney`, `money`, `decimalSeparator`.
- Produces:
  - `OfferPropertyView` gains `askedPriceValue: Long?`, `askedPricePeriod: String?`, `askedAdvance: String?`, `askedDeposit: String?`, `askedLeaseTerm: String?`
  - `data class OfferPriceDeltaView(val amount: String, val tone: String)`; `tone` is `"below"` or `"above"`.
  - `fun OfferViews.priceDelta(form: OfferForm, listing: Listing?, formatter: TenantFormatter): OfferPriceDeltaView?`

- [ ] **Step 1: Write the failing view tests.** In `OfferViewsTest`:

```kotlin
@Test
fun `the form's property carries the listing's asks`() {
    val property = OfferViews.property(OfferFixtures.RENTAL, OfferFixtures.LOCATIONS, FORMATTER)

    assertEquals(300_000L, property.askedPriceValue)
    assertEquals(" / mois", property.askedPricePeriod)
    assertEquals("3 mois", property.askedAdvance)
    assertEquals("2 mois", property.askedDeposit)
    assertEquals("12 mois", property.askedLeaseTerm)
}

@Test
fun `a missing listing leaves the asks unknown`() {
    val property = OfferViews.property(null, 3012, emptyMap(), FORMATTER)

    assertNull(property.askedPriceValue)
    assertNull(property.askedAdvance)
    assertNull(property.askedDeposit)
    assertNull(property.askedLeaseTerm)
}

@Test
fun `the delta is signed, compact and tenant-formatted`() {
    assertEquals(
        OfferPriceDeltaView("-65K FCFA / mois", "below"),
        OfferViews.priceDelta(OfferForm(rent = "235 000"), OfferFixtures.RENTAL, FORMATTER),
    )
    assertEquals(
        OfferPriceDeltaView("+20K FCFA / mois", "above"),
        OfferViews.priceDelta(OfferForm(rent = "320 000"), OfferFixtures.RENTAL, FORMATTER),
    )
    assertNull(OfferViews.priceDelta(OfferForm(rent = "300 000"), OfferFixtures.RENTAL, FORMATTER))
    assertNull(OfferViews.priceDelta(OfferForm(rent = ""), OfferFixtures.RENTAL, FORMATTER))
    assertEquals(
        OfferPriceDeltaView("-10M FCFA", "below"),
        OfferViews.priceDelta(OfferForm(price = "240 000 000"), OfferFixtures.SALE, FORMATTER),
    )
}
```

- [ ] **Step 2: Run them to verify they fail.** `mvn test -Dtest=OfferViewsTest` — expected: compilation failure on the new fields/`priceDelta`.

- [ ] **Step 3: Implement.** Extend `OfferPropertyView` and both `property` overloads: `askedPriceValue = listing.price.takeIf { it > 0 }`, `askedPricePeriod = if (listing.pricePeriodicityType == PeriodicityType.MONTHLY) " / mois" else ""`, `askedAdvance = listing.advanceRent?.let { if (it > 0) "$it mois" else "Pas d'avance" }` (a sale leaves the three rental fields null), `askedDeposit` likewise with *Pas de caution*, `askedLeaseTerm = listing.leaseTerm?.let { "$it mois" }` (rental only). Add `priceDelta`:

```kotlin
fun priceDelta(form: OfferForm, listing: Listing?, formatter: TenantFormatter): OfferPriceDeltaView? {
    if (listing == null || listing.price <= 0) return null
    val sale = FindPropertyRules.isSale(listing.listingType)
    val typed = FindPropertyRules.parseAmount(if (sale) form.price else form.rent) ?: return null
    val diff = typed - listing.price
    if (diff == 0L) return null
    val period = if (listing.pricePeriodicityType == PeriodicityType.MONTHLY) " / mois" else ""
    return OfferPriceDeltaView(
        amount = (if (diff < 0) "-" else "+") + formatter.compactMoney(kotlin.math.abs(diff), listing.currencyCode) + period,
        tone = if (diff < 0) "below" else "above",
    )
}
```

- [ ] **Step 4: Run the tests to verify they pass.** `mvn test -Dtest=OfferViewsTest` — expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt
git commit -m "feat(npc): carry the listing's asks and price delta on the offer form"
```

---

### Task 5: The form's sections, asks and delta row

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/form.html`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/partner-central.css`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferFormTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferControllerTest.kt`

**Interfaces:**
- Consumes: `OfferPropertyView` (Task 4), `priceDelta` (Task 4).
- Produces: `priceDelta` and `decimalSeparator` model attributes; the template hooks `data-price-input`, `data-price-ask`, `data-price-period`, `data-price-delta`, `.field__reference`, `.field__delta--below/above`, `.offer-form__section-title/value`.

- [ ] **Step 1: Write the failing template tests.** In `OfferFormTemplateTest`, replace the `[data-offer-reference]` assertions and add:

```kotlin
@Test
fun `the form titles its sections and shows each ask`() {
    val page = render(get("/mandates/204/offers/new").param("match", "9008"))

    assertEquals("Le bien", page.selectFirst("h2.offer-form__section-title")?.text())
    assertEquals("Conditions de la location", page.selectFirst("fieldset legend")?.text())
    assertEquals("Documents", page.selectFirst("#offer-documents legend")?.text())
    assertEquals("Demandé : 300 000 FCFA / mois", plain(page.selectFirst("#rent-ask")))
    assertEquals("Demandé : 3 mois", plain(page.selectFirst("#advanceRent-ask")))
    assertEquals("Demandé : 2 mois", plain(page.selectFirst("#securityDeposit-ask")))
    assertEquals("Demandé : 12 mois", plain(page.selectFirst("#leaseTerm-ask")))
    assertNull(page.selectFirst("[data-offer-reference]"))
    assertFalse(page.text().contains("Un brouillon garde ces conditions"))
    assertEquals("300000", page.selectFirst("input#rent")?.attr("data-price-ask"))
    assertEquals("/ mois", page.selectFirst("input#rent")?.attr("data-price-period"))
    assertTrue(page.selectFirst("#rent-delta")!!.hasAttr("hidden"))
}

@Test
fun `the form's delta is below the asking rent on an edit`() {
    val page = render(get("/mandates/204/offers/8002/edit"))

    val delta = page.selectFirst("#rent-delta")!!
    assertFalse(delta.hasAttr("hidden"))
    assertEquals("-65K FCFA / mois", plain(delta))
    assertTrue(delta.hasClass("field__delta--below"))
}

@Test
fun `a sale shows the asking price and no rental ask`() {
    // the existing sale test's setup
    val page = render(get("/mandates/204/offers/new").param("match", "9007"))

    assertEquals("Demandé : 250 000 000 FCFA", plain(page.selectFirst("#priceSale-ask")))
    assertNull(page.selectFirst("#advanceRent-ask"))
    assertTrue(page.selectFirst("#priceSale-delta")!!.hasAttr("hidden"))
}
```

In `OfferControllerTest`, assert the model: `priceDelta` is a `OfferPriceDeltaView("-65K FCFA / mois", "below")` on the edit form and `decimalSeparator` is present.

- [ ] **Step 2: Run them to verify they fail.** `mvn test -Dtest=OfferFormTemplateTest,OfferControllerTest` — expected: FAIL (`[data-offer-reference]` is still there, no `#rent-ask`).

- [ ] **Step 3: Implement the controller.** In `renderForm`, after `val formatter = formatter()` add `model.addAttribute("priceDelta", OfferViews.priceDelta(form, listing, formatter))` and `model.addAttribute("decimalSeparator", formatter.decimalSeparator())`.

- [ ] **Step 4: Implement the template.** Set `<body data-page="offer-form" th:attr="data-currency=${currency}, data-decimal-separator=${decimalSeparator}">`. Remove the draft `div.hint` and the `review.review--reference[data-offer-reference]` block; add `<section class="offer-form__section"><h2 class="offer-form__section-title">Le bien</h2><p class="offer-form__section-value" th:text="${property.label}">…</p></section>`. Under the rent input add `data-price-input`, `th:attr="data-price-ask=${property.askedPriceValue}, data-price-period=${property.askedPricePeriod}"`, `aria-describedby="rent-ask rent-delta"`, and one row:

```html
<p class="field__reference" th:if="${property.askedPrice != null}">
    <span class="field__hint" id="rent-ask" th:text="|Demandé : ${property.askedPrice}|">Demandé : 300 000 FCFA / mois</span>
    <span class="field__delta" id="rent-delta" data-price-delta
          th:classappend="${priceDelta != null} ? ' field__delta--' + ${priceDelta.tone}"
          th:hidden="${priceDelta == null}" th:text="${priceDelta?.amount}"></span>
</p>
```

Do the same for the sale `#price` field (`priceSale-ask` / `priceSale-delta`, no period). Add the advance/deposit/lease hints (`id="advanceRent-ask"` etc.) with `th:if` and `th:text="|Demandé : ${property.askedAdvance}|"`, and make each select's `aria-describedby` conditional on the hint. In `partner-central.css`, add `.field__reference` (flex, wrap, ask left, delta right), `.field__delta` (`--step-hint`, 600, tabular), `.field__delta--below` (`--color-error-fg`), `.field__delta--above` (`--color-success-fg`), and the page-scoped section titles (`[data-page="offer-form"] .offer-form__section-title, [data-page="offer-form"] .choices__legend { font-family: var(--font-heading); font-size: var(--step-h4); font-weight: 700; line-height: 1.3; }`), with the page-level-exception comment.

- [ ] **Step 5: Run the tests to verify they pass.** `mvn test -Dtest=OfferFormTemplateTest,OfferControllerTest` — expected: PASS.

- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/offer/form.html \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt \
  modules/ndopify-partner-central/src/main/assets/css/partner-central.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferFormTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferControllerTest.kt
git commit -m "feat(npc): show each ask and the price delta on the offer form"
```

---

### Task 6: The live delta on the offer form

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/assets/js/mandate.js`
- Test: `modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferFormTemplateTest.kt` (the fixture already writes `offer-form`)

**Interfaces:**
- Consumes: `window.NdUtil.compactNumber(value, decimalSeparator)`, the page's `currency()` / `decimalSeparator()` helpers, the `[data-price-input]` attributes (Task 5).
- Produces: `initOfferForm` updating `[data-price-delta]` on `input`, never changing the input's value.

- [ ] **Step 1: Write the failing page-script test.** In `page-scripts.test.mjs`, after the comment-counter test:

```js
test("offer form: the signed delta follows the typed rent (#591)", async () => {
    const page = await load("offer-form");
    assert.deepEqual(page.errors, []);
    const delta = page.document.querySelector("#rent-delta");
    assert.equal(delta.hidden, true, "equal, hidden");
    type(page, "#rent", "235000");
    assert.equal(delta.hidden, false);
    assert.equal(delta.textContent.replace(/\u00a0/g, " "), "-65K FCFA / mois");
    assert.ok(delta.classList.contains("field__delta--below"));
    type(page, "#rent", "320000");
    assert.equal(delta.textContent.replace(/\u00a0/g, " "), "+20K FCFA / mois");
    assert.ok(delta.classList.contains("field__delta--above"));
    type(page, "#rent", "300000");
    assert.equal(delta.hidden, true);
});
```

- [ ] **Step 2: Run it to verify it fails.** `cd modules/ndopify-partner-central && mvn test` (the Kotlin template test writes the fixture; the `page-script-tests` execution runs the JS) — expected: FAIL on the hidden delta staying hidden.

- [ ] **Step 3: Implement `initOfferForm`'s delta.** Add a loop over `[data-price-input]`:

```js
function initOfferDelta() {
    $all("[data-price-input]").forEach(function (input) {
        var field = input.closest(".field");
        var out = field && $("[data-price-delta]", field);
        if (!out) return;
        var ask = parseInt(input.getAttribute("data-price-ask"), 10);
        var period = input.getAttribute("data-price-period") || "";
        function render() {
            out.classList.remove("field__delta--below", "field__delta--above");
            var raw = String(input.value || "").replace(/\D/g, "");
            if (!raw || !(ask > 0)) { out.hidden = true; out.textContent = ""; return; }
            var value = parseInt(raw, 10);
            if (value === ask) { out.hidden = true; out.textContent = ""; return; }
            var below = value < ask;
            out.textContent = (below ? "-" : "+") + window.NdUtil.compactNumber(Math.abs(value - ask), decimalSeparator()) +
                "\u00a0" + currency() + (period ? " " + period : "");
            out.classList.add(below ? "field__delta--below" : "field__delta--above");
            out.hidden = false;
        }
        input.addEventListener("input", render);
        render();
    });
}
```

Call `initOfferDelta()` from `initOfferForm` after the comment counter/busy setup. It never writes `input.value`.

- [ ] **Step 4: Run the tests to verify they pass.** `mvn test` — expected: PASS, including the page-script test and every fixture's no-error test.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/assets/js/mandate.js \
  modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs
git commit -m "feat(npc): restate the offer form's price delta as the agent types"
```

---

### Task 7: Verify the module

**Files:** none.

- [ ] **Step 1: Run the module's full gate.** `cd modules/ndopify-partner-central && mvn verify` — expected: ktlint, all Kotlin tests, the page-script tests and the JaCoCo gate pass.

- [ ] **Step 2: Check the rendered pages.** With JavaScript off, the offer page shows the three sections and the form the ask; the delta is the static server-rendered one. At 390 px, the form's ask/delta row wraps under the ask and the page's sections stack, with no horizontal scroll. The failed listing read keeps *Conditions* and *Documents* and removes *L'annonce*.

- [ ] **Step 3: Commit the final state if the checks found a fix.** Stage only the files the fix touched (never `git add -A`), then:

```bash
git commit -m "fix(npc): align the offer listing comparison with the approved prototype"
```

---

## Self-Review

- **Spec coverage:** AC-1/AC-2 → Tasks 2–3; AC-3/AC-4 → Task 3; AC-5 → Task 3's failed-read test; AC-6/AC-7/AC-8 → Tasks 4–6; AC-9 → Tasks 4–6's formatter/tenant tests; AC-10 → Task 5's EUR template test and Task 6's formatter; AC-11 → Task 3/5's template tests and Task 7's manual check; AC-12 → the Global Constraints (no server/DTO/web-core/migration/new read) and Task 2's reused listing read.
- **Type consistency:** `OfferListingView`, `OfferPriceDeltaView`, `OfferPropertyView` fields and `OfferViews.priceDelta` are defined in Task 2/4 and consumed by name in Tasks 3/5.
- **Review Focus:** each line names its test in Tasks 2–6.
- **Proportion:** the plan leaves the bodies to the implementer; the test snippets pin the observable behaviour and the exact copy/format.
