# The listing page's Sous offre state Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** On Partner Central, a published listing whose mandate is under offer reads *Sous offre* (success) on `/listings/{id}`, its read-only lens explains that the property stays visitable but takes no new offer, and the offer form explains a `LISTING_UNDER_OFFER` refusal instead of showing the generic failure.

**Architecture:** Two page-only branches in `ndopify-partner-central`, both driven by the `Listing.underOffer` flag already returned by ndopify-server: `ui/listing` adds the tag and one sentence to the listing page (the `ListingRules` tag rule keeps its existing wording for every other caller), and `ui/offer` adds a fourth locked view of the offer form, reached on `GET`, on the `POST` pre-check and on the server's 409. No new read, no DTO, no server change.

**Tech Stack:** Kotlin, Spring Boot MVC, Thymeleaf, kotlin.test, mockito-kotlin, JUnit 5, ktlint, Maven. French UI.

**Spec:** issue [#556](https://github.com/wutsi/ndopify-mono/issues/556) (enriched body with AC-1…AC-8) and PRD-001 `docs/prd/001-offer-process/README.md`; the approved prototype is `docs/prd/001-offer-process/prototype/listing.html` (read-only lens under offer, owner lens under offer, unchanged published/closed/locked/unavailable) and the `listing-under-offer` state of `docs/prd/001-offer-process/prototype/offer-form.html`.

## Global Constraints

- Module: `modules/ndopify-partner-central` only. No `ndopify-server`, `ndopify-dto`, `ndopify-web-core` nor migration change; no release.
- No new server read: the state is `Listing.underOffer` from the listing read the page already makes (YAGNI-1).
- Copy, verbatim: tag **Sous offre**; read-only sentence **L'annonce reste visible et visitable, mais n'accepte plus d'offres.**; form heading **Ce bien est sous offre** with the same sentence and **Retour aux biens correspondants**.
- Tone: the tag is `success` (`status-tag--success`), per `DESIGN.md`'s badge table and the mandate page's *Sous offre* (#516). The form's view is the existing `alert alert--warning` pattern.
- The tag rule is page-only: `ListingRules.tag(listing)` keeps its current wording for the mandate line, *Mes mandats* (#550) and *Suivi des biens* (#557). Only the listing page's call passes the under-offer state.
- The union of both pages stays server-rendered and works without JavaScript (WEB-1, WEB-5); the state is carried by words, never colour alone (A11Y-4).
- Reuse the existing component and tokens — `.status-tag`, `.hint`, `.alert--warning`, `.mandate-panel__actions`; add no component, variant or token (DS-1, DS-2, DS-3).
- Port the approved prototype; do not redesign it (DS-5). The only named deviation: the prototype's `offer-meta` line above the locked form is not ported, because the production locked views (`OfferController.renderLocked`) carry no `property` model attribute — say so in the PR.
- One concern per class in its existing package; follow the module's layering and naming (SOC-1, SOC-2, KISS-1, KISS-5).
- Fixed, user-visible strings live in the view rules or the template, never duplicated (DRY-1); tests first (TDD-1, TDD-2), with the repository's kotlin.test / mockito-kotlin conventions (TDD-3), a regression test starting every bug fix (TDD-4).
- KDocs change with the behaviour in the same commit (DOC-2, DOC-3); do not add feature behaviour to `modules/ndopify-partner-central/CLAUDE.md` (its own scope rule).

## Review Focus

- **Tag precedence and leakage:** `Sous offre` must never replace `Fermée` on a `RENTED`/`SOLD` listing, and must never appear on the mandate line, *Mes mandats* or *Suivi des biens* — those callers keep `ListingRules.tag(listing)` without the page flag.
- **The publication date:** an under-offer published listing reads exactly *Sous offre*, never *Sous offre le 22 oct. 2026*.
- **The sentence's audience and content:** it shows on the read-only lens only (never the owner's) and names no offer number, buyer, owner, price or date.
- **The form's three paths:** `GET /mandates/{id}/offers/new`, the `POST` pre-check and the server's 409 `LISTING_UNDER_OFFER` all render the same locked view — none falls into the form or the generic *Action impossible…* sentence.
- **The unchanged neighbours:** a failed listing read still renders *unavailable*/*locked*, never an under-offer state, and a published listing not under offer renders exactly as today.

---

### Task 1: The listing page's under-offer state

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingRules.kt` (`tag`)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt` (a field)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt` (`of`)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/listing.html` (tag date, sentence)
- Modify (standing prototype): `modules/ndopify-partner-central/src/main/html/v2/listing.html`, `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`, `modules/ndopify-partner-central/src/main/html/v2/README.md`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingRulesTest.kt`, `ListingViewsTest.kt`, `ListingControllerTest.kt`, `ListingTemplateTest.kt`

**Interfaces:**
- Produces: `ListingRules.tag(listing: Listing, publicationHold: Boolean = false, underOffer: Boolean = false): ListingRules.Tag`; the `UNDER_OFFER` tag is `Tag("Sous offre", "success")` and is returned only when `underOffer && listing.status == ListingStatus.PUBLISHED`.
- Produces: `ListingView.underOffer: Boolean = false` — true only for a `PUBLISHED` listing whose mandate is under offer.
- Produces (template): `[data-listing-under-offer]` marks the read-only lens's sentence.

- [ ] **Step 1: Write the failing rule test**

In `ListingRulesTest`, after the existing `tag` tests:

```kotlin
@Test
fun `an under-offer published listing reads Sous offre, page only`() {
    assertEquals(
        ListingRules.Tag("Sous offre", "success"),
        ListingRules.tag(Listing(status = ListingStatus.PUBLISHED, underOffer = true), underOffer = true),
    )
    // Every other caller keeps its wording: the mandate line, Mes mandats, Suivi des biens.
    assertEquals(
        ListingRules.Tag("Publiée", "success"),
        ListingRules.tag(Listing(status = ListingStatus.PUBLISHED, underOffer = true)),
    )
    assertEquals(
        ListingRules.Tag("Fermée", "neutral"),
        ListingRules.tag(Listing(status = ListingStatus.SOLD, underOffer = true), underOffer = true),
    )
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=ListingRulesTest`
Expected: FAIL — `ListingRules.tag` has no `underOffer` parameter.

- [ ] **Step 3: Add the page-only branch to `ListingRules.tag`**

Next to the existing tag constants, add `private val UNDER_OFFER_TAG = Tag("Sous offre", "success")`. Extend the signature to `fun tag(listing: Listing, publicationHold: Boolean = false, underOffer: Boolean = false): Tag` and put its first branch as `underOffer && listing.status == ListingStatus.PUBLISHED -> UNDER_OFFER_TAG`. Extend the function's KDoc: the under-offer label is the listing page's own variant, the one caller that passes it, while every other page keeps the status's wording.

- [ ] **Step 4: Run it to verify it passes**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=ListingRulesTest`
Expected: PASS.

- [ ] **Step 5: Write the failing view and page tests**

In `ListingViewsTest` (the private `of(...)` helper is already there):

```kotlin
@Test
fun `an under-offer published listing reads Sous offre`() {
    val view = of(COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT, underOffer = true))

    assertTrue(view.underOffer)
    assertEquals(ListingRules.Tag("Sous offre", "success"), view.tag)
}

@Test
fun `a listing not under offer keeps its state`() {
    val published = of(COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT))
    assertFalse(published.underOffer)
    assertEquals(ListingRules.Tag("Publiée", "success"), published.tag)

    val sold = of(COMPLETE.copy(status = ListingStatus.SOLD, publishedAt = SENT, underOffer = true))
    assertFalse(sold.underOffer)
    assertEquals(ListingRules.Tag("Fermée", "neutral"), sold.tag)
}
```

In `ListingControllerTest` (its `model(...)` helper returns the model):

```kotlin
@Test
fun `an under-offer listing reaches the page`() {
    doReturn(LISTING.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT, underOffer = true))
        .whenever(listingClient).get(501)

    val view = model(mvc.perform(get("/listings/501")).andReturn())["listing"] as ListingView

    assertTrue(view.underOffer)
    assertEquals(ListingRules.Tag("Sous offre", "success"), view.tag)
}
```

In `ListingTemplateTest`:

```kotlin
@Test
fun `an under-offer published listing reads Sous offre, owner lens`() {
    val page = render(COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT, underOffer = true))

    val tag = page.selectFirst("[data-listing-tag]")!!
    assertEquals("Sous offre", tag.text())
    assertEquals("status-tag status-tag--success", tag.className())
    assertNull(page.selectFirst("[data-listing-under-offer]"))
}

@Test
fun `another agent's under-offer listing adds the sentence`() {
    doReturn(ProfileFixtures.AGENT.copy(id = 999)).whenever(agentClient).get(999)

    val page = render(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999, publishedAt = SENT, underOffer = true))

    assertEquals("Sous offre", page.selectFirst("[data-listing-tag]")?.text())
    assertEquals(
        "L'annonce reste visible et visitable, mais n'accepte plus d'offres.",
        page.selectFirst("[data-listing-under-offer]")?.text(),
    )
    assertFalse(page.selectFirst("[data-listing-under-offer]")!!.text().contains("Mandat n°"))
}

@Test
fun `a closed listing under offer keeps Fermée`() {
    for (status in listOf(ListingStatus.SOLD, ListingStatus.RENTED)) {
        val page = render(COMPLETE.copy(status = status, publishedAt = SENT, underOffer = true))

        assertEquals("Fermée", page.selectFirst("[data-listing-tag]")?.text())
        assertNull(page.selectFirst("[data-listing-under-offer]"))
    }
}
```

- [ ] **Step 6: Run them to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='ListingViewsTest,ListingControllerTest,ListingTemplateTest'`
Expected: FAIL — `ListingView` has no `underOffer`, and the template renders *Publiée le …*.

- [ ] **Step 7: Implement the view and port the approved prototype into the template**

- `ListingView`: add `val underOffer: Boolean = false` with the KDoc "A PUBLISHED listing whose mandate is under offer: the tag reads Sous offre, and the read-only lens adds one sentence; the owner's does not."
- `ListingViews.of`: `val underOffer = listing.underOffer && listing.status == ListingStatus.PUBLISHED`, set `underOffer = underOffer` on the view and call `ListingRules.tag(listing, publicationHold, underOffer)`.
- `templates/listing.html`: in the `[data-listing-tag]` text expression add `and !l.underOffer` to the "PUBLISHED and publishedAt" test, so the date suffix never follows *Sous offre*; immediately after the `.page-intro` closing tag, add the approved sentence block:

```html
<!-- #556: the read-only lens says what the state means for the co-broker; the owner's agent keeps its page. -->
<div class="hint" th:if="${l.underOffer and l.readOnly}" data-listing-under-offer>
    <svg th:replace="~{fragments/icon :: info}"></svg>
    <p>L'annonce reste visible et visitable, mais n'accepte plus d'offres.</p>
</div>
```

- [ ] **Step 8: Run them to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='ListingRulesTest,ListingViewsTest,ListingControllerTest,ListingTemplateTest'`
Expected: PASS.

- [ ] **Step 9: Update the module's standing prototype from the approved PRD page**

- `v2/listing.html` + `v2/assets/js/partner-central.js`: add the under-offer state behind `?under-offer=1` on the read-only sample (`listing.html?id=5001&under-offer=1`). Overlay the flag on the loaded listing (`Object.assign({}, listing, { underOffer: true })`) in both `initListing` and its `render()`; add `LISTING_TAGS.UNDER_OFFER = ["Sous offre", "success"]`, make `listingTag` return it when `listing.underOffer && listing.status === "PUBLISHED"`, drop the date suffix for that state, and show a hidden `[data-listing-under-offer]` hint only on the read-only lens. The owner sample 706 is `VERIFIED`, so the standing prototype demonstrates the read-only lens; say in the PR that the owner lens is recorded by the approved PRD page.
- `v2/README.md`: one row for #556 naming the sample and the two states (tag, read-only sentence).

- [ ] **Step 10: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing modules/ndopify-partner-central/src/main/resources/templates/listing.html modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing modules/ndopify-partner-central/src/main/html/v2/listing.html modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js modules/ndopify-partner-central/src/main/html/v2/README.md
git commit -m "feat(npc): the listing page says Sous offre" -m "Refs #556"
```

---

### Task 2: The offer form's under-offer locked view

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/form.html`
- Modify (standing prototype): `modules/ndopify-partner-central/src/main/html/v2/offer/new.html`, `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`, `modules/ndopify-partner-central/src/main/html/v2/README.md`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferControllerTest.kt`, `OfferFormTemplateTest.kt`

**Interfaces:**
- Consumes: nothing from Task 1 (this page reads its own listing).
- Produces: `OfferController.LOCKED_UNDER_OFFER = "under-offer"`, placed in the model under `locked`; the template marks the view `[data-offer-locked-under-offer]`.

- [ ] **Step 1: Write the failing controller tests**

In `OfferControllerTest`:

```kotlin
@Test
fun `form - an under-offer listing is the locked view`() {
    doReturn(OfferFixtures.RENTAL.copy(underOffer = true)).whenever(listingClient).get(3012)

    val result = mvc.perform(get("/mandates/204/offers/new").param("match", "9008")).andReturn()

    assertEquals("offer/form", result.modelAndView?.viewName)
    assertEquals(OfferController.LOCKED_UNDER_OFFER, model(result)["locked"])
}

@Test
fun `create - an under-offer listing is the locked view without a call`() {
    doReturn(OfferFixtures.RENTAL.copy(underOffer = true)).whenever(listingClient).get(3012)

    val result = mvc.perform(
        renderForm("rent" to "300 000", "advanceRent" to "0", "securityDeposit" to "0", "leaseTerm" to "12"),
    ).andReturn()

    assertEquals(OfferController.LOCKED_UNDER_OFFER, model(result)["locked"])
    verify(offerClient, never()).create(any())
}
```

Add `ErrorCode.LISTING_UNDER_OFFER to OfferController.LOCKED_UNDER_OFFER` to the `cases` list of the existing `a server conflict renders the matching locked view` test.

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferControllerTest`
Expected: FAIL — `OfferController.LOCKED_UNDER_OFFER` does not exist and the under-offer listing renders the form.

- [ ] **Step 3: Implement the three paths in `OfferController`**

- Add `const val LOCKED_UNDER_OFFER = "under-offer"` beside `LOCKED_LISTING`.
- In `form()` and `create()`, after the existing `listing == null || status != PUBLISHED || type mismatch` check, add `if (listing.underOffer) return renderLocked(mandate, accepted, LOCKED_UNDER_OFFER, accepted.listingId, model)`.
- In `createFailed()`, before the 403/404 and the generic `else`, add `code == ErrorCode.LISTING_UNDER_OFFER -> renderLocked(mandate, match, LOCKED_UNDER_OFFER, match.listingId, model)`.
- Update the class KDoc: four locked views (add the under-offer one), and state that `LISTING_UNDER_OFFER` is checked on `GET`, on the `POST` pre-check and on the server's 409.

- [ ] **Step 4: Run them to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferControllerTest`
Expected: PASS.

- [ ] **Step 5: Write the failing template test**

In `OfferFormTemplateTest` (its `render`, `form` and `conflict` helpers are already there):

```kotlin
@Test
fun `an under-offer listing is the locked view`() {
    doReturn(OfferFixtures.RENTAL.copy(underOffer = true)).whenever(listingClient).get(3012)

    val page = render(get("/mandates/204/offers/new").param("match", "9008"))

    val locked = page.selectFirst("[data-offer-locked-under-offer]")!!
    assertEquals("Ce bien est sous offre", locked.selectFirst(".alert__title")?.text())
    assertEquals(
        "L'annonce reste visible et visitable, mais n'accepte plus d'offres.",
        plain(locked.selectFirst("p")),
    )
    assertEquals("/mandates/204#matches-title", locked.selectFirst("a.btn")?.attr("href"))
    assertNull(page.selectFirst("form[data-offer-form]"))
}

@Test
fun `a refused create on an under-offer listing explains it, never the generic failure`() {
    doThrow(conflict(ErrorCode.LISTING_UNDER_OFFER)).whenever(offerClient).create(any())

    val page = render(form("rent" to "300 000", "advanceRent" to "0", "securityDeposit" to "0", "leaseTerm" to "12"))

    assertNotNull(page.selectFirst("[data-offer-locked-under-offer]"))
    assertNull(page.selectFirst("[data-offer-error]"))
}
```

- [ ] **Step 6: Run it to verify it fails**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferFormTemplateTest`
Expected: FAIL — the template has no `[data-offer-locked-under-offer]` block, and the 409 renders `[data-offer-error]`.

- [ ] **Step 7: Port the approved locked view into `templates/offer/form.html`**

After the `locked == 'listing'` block and before the conflict block, add:

```html
<!--/* #556: the listing's mandate is under offer — no draft can be created; the state is said in words. */-->
<div th:if="${locked == 'under-offer'}" data-offer-locked-under-offer>
    <div class="page-intro">
        <h1>Faire une offre</h1>
    </div>
    <div class="alert alert--warning">
        <svg th:replace="~{fragments/icon :: warning}"></svg>
        <div>
            <h2 class="alert__title">Ce bien est sous offre</h2>
            <p>L'annonce reste visible et visitable, mais n'accepte plus d'offres.</p>
            <div class="mandate-panel__actions">
                <a class="btn btn--secondary" th:href="${back}">Retour aux biens correspondants</a>
            </div>
        </div>
    </div>
</div>
```

- [ ] **Step 8: Run it to verify it passes**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferFormTemplateTest`
Expected: PASS.

- [ ] **Step 9: Update the module's standing prototype from the approved PRD state**

- `v2/assets/js/partner-central.js` (`initOfferNew`): when `params.get("listing") === "under-offer"`, call the existing `lock("Ce bien est sous offre", "L'annonce reste visible et visitable, mais n'accepte plus d'offres.", "Retour aux biens correspondants", mandateHref)` and return, before the other listing checks.
- `v2/offer/new.html`: extend the header comment with `?listing=under-offer`.
- `v2/README.md`: one row for #556 naming the new locked state and its copy.

- [ ] **Step 10: Run the module's verification**

Run: `cd modules/ndopify-partner-central && mvn verify`
Expected: PASS — ktlint, the module's tests and the JaCoCo gate.

- [ ] **Step 11: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt modules/ndopify-partner-central/src/main/resources/templates/offer/form.html modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer modules/ndopify-partner-central/src/main/html/v2/offer/new.html modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js modules/ndopify-partner-central/src/main/html/v2/README.md
git commit -m "feat(npc): the offer form explains an under-offer listing" -m "Refs #556"
```
