# The Offer Page Reuses the Contract Signature Card — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The e-signature offer page's *Votre signature* step renders the signer and the signing date in the contract page's blue card (`dl.review.signature`, accessible name *Votre signature*), with the offer's deadline as a third row, then the consent box and the two actions; the standing prototype's four buyer-signing states mirror it.

**Architecture:** `ndopify-esignature` only. The approved PRD-001 prototype's card is ported into `templates/offer.html`'s `sign` form, replacing the `review--reference` sheet; `.signature` already ships in `esignature.css` (the contract page's card), so no class, token or CSS rule is added. `OfferSignTemplateTest` pins the card, its accessible name, its rows, their order and the no-deadline case. The standing prototype `src/main/html/offer.html` mirrors it in its four buyer-signing states. Approved PR #598 already carries this change; this plan is the contract it is reviewed against.

**Tech Stack:** Spring Boot + Thymeleaf 3, Kotlin, JUnit 5 with `kotlin.test` and jsoup in the module's real-Thymeleaf `OfferSignTemplateTest`.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/599 — the enriched story (its *Context*, *Acceptance criteria*, *Prototype approved* note and *Assumptions*) is the design artifact. The approved prototype is the baseline to port, never to redesign:

- [PRD-001 — Offers on a mandate](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/README.md) — §6 *Buyer signs*;
- [prototype/offer-customer.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/offer-customer.html) — the four buyer-signing states (`buyer-sign`, `buyer-sign-sale`, `buyer-sign-error`, `buyer-refuse-error`) with `<dl class="review signature" aria-label="Votre signature">`;
- [prototype/assets/css/app.css](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/assets/css/app.css) — the `dl.review.signature` rule, the shipped `.signature` box;
- [prototype/README.md](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/README.md) — the #599 story record, approved 2026-12-07;
- [PR #598](https://github.com/wutsi/ndopify-mono/pull/598) — the approved implementation this plan records.

The contract page's own card, the source of this look, is [templates/sign.html](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/src/main/resources/templates/sign.html) (`dl.review.signature` at the sign step) and its `.signature` rule in [esignature.css](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/src/main/resources/public/assets/css/esignature.css).

There is no open story-level prerequisite: #515 (the offer page's sign step, consent gate and template test) is merged and closed, and a closed story is not a `blockedBy` link. The final offer PDF's refused-signature alignment belongs to #600, not this story; no `ndopify-server` file changes here.

## Global Constraints

- **Module:** `modules/ndopify-esignature` only. `Shared code: none`: no `ndopify-dto`, `ndopify-server`, `ndopify-web-core`, `ndopify-partner-central`, controller, view, model, script, `pom.xml` or migration change, and no release. The final PDF is #600's and out of scope.
- **DS-1, DS-2, DS-5:** the card is the shipped component — `dl.review.signature` styled by esignature.css's `.signature` rule (subtle fill, `1px` border, `--space-2`/`--space-4` inset) and the `review` list anatomy. No new class, token, CSS rule or value; port the approved prototype, do not redesign it.
- **WEB-1, WEB-2:** the step stays server-rendered; the card adds no focusable element and no script. The consent gate and the two buttons work without JavaScript, and the server's consent refusal remains the no-JavaScript fallback.
- **WEB-5:** `view.signDate` and `view.deadline` are already formatted by `OfferSignViews` through the module's `TenantFormatter`; the template prints them as-is — never a hard-coded pattern, month or currency.
- **A11Y-1, A11Y-2:** the card is a real `<dl>` of `dt`/`dd` rows in document order; `aria-label="Votre signature"` names the group under the step's `h2` and status badge; the rows put the term above the value, and no control is added or lost.
- **TDD-2, TDD-3:** the template test changes first and asserts the rendered DOM through jsoup and `kotlin.test`; the fixtures stay the module's own (`OfferFixtures`, `TenantFixtures`).
- **KISS-1, YAGNI-1:** one `dl` and one test per task; no fragment, no new model attribute, no helper. The deadline row's `th:if` is already there and must survive the copy.
- **DOC-3:** the template's header comment and the standing prototype's header comment state what the sign step now reuses; no `CLAUDE.md` or PRD `README.md` change. The prototype record itself lives in the PRD prototype `README.md`, written by the analyst.

## Review Focus

1. **The deadline row is dropped or made unconditional.** A straight copy of the contract card omits the offer's third row, or keeps it without `th:if` and prints an empty date on an offer with no deadline. Pinned by Task 2's new `the card has no deadline row without one`.
2. **The owner's sheet or another step gets the card.** A broad replace also hits the owner's *Votre décision* reference sheet, the frozen conditions sheet or the signed proof. Only the `view.step == 'sign'` form's `dl` changes; the owner's sheet keeps `review review--reference`. Pinned by the existing owner tests in `OfferSignTemplateTest`.
3. **The card is rebuilt, not reused.** A new `.offer-signature` class, a new CSS block or a token override in the template is a DS-2/DS-5 violation. The diff adds no CSS; `.signature` is already in esignature.css. Pinned by the diff's file list and by `dl.signature` in the test.
4. **The card's accessible name is lost or renamed.** `aria-label="Votre signature"` is the approved, approved-in-PR name; dropping it or renaming it to the `h2` copy silently changes the group's accessible name. Pinned by the `aria-label` assertion.
5. **The rows or the order change.** The card must read *Signataire*, *Date de signature*, then *À signer avant le*; a reordered or renamed row fails the test's `dt` list.
6. **The consent box or the CTAs move.** The card precedes the consent field and `.sign-actions`; the two submits keep their `name="action"` values and their order. Pinned by the `dl.signature, div.field, div.sign-actions` order assertion and the existing button assertions.
7. **A fifth prototype state or the owner state changes.** The standing prototype has exactly four buyer-signing cards; the owner's *Votre décision* and the proof states stay reference lists. Pinned by Task 1's `grep` count and render check.

---

### Task 1: The standing prototype's four buyer-signing states

The standing prototype is the design record the template is derived from, so it is aligned first. `src/main/html/` is never served and nothing tests it; the verification is a count and a render check, not a test.

**Files:**
- Modify: `modules/ndopify-esignature/src/main/html/offer.html` (the `buyer-sign`, `buyer-sign-sale`, `buyer-sign-error` and `buyer-refuse-error` states)

**Interfaces:**
- Consumes: the approved `docs/prd/001-offer-process/prototype/offer-customer.html` (its four `<dl class="review signature" aria-label="Votre signature">` blocks and three rows) and the existing standing prototype's state markup and switcher.
- Produces: the standing prototype the template mirrors — four buyer cards as `dl.review.signature`, each with *Signataire*, *Date de signature*, *À signer avant le*, the consent box, its hint, the error summary and the two actions; the owner's `owner-review` / `owner-review-sale` and the proof states untouched.

- [ ] **Step 1: Replace the four buyer signer sheets with the contract page's card**

In each of `data-screen-state="buyer-sign"`, `data-screen-state="buyer-sign-sale"`, `data-screen-state="buyer-sign-error"` and `data-screen-state="buyer-refuse-error"`, change:

```html
<dl class="review review--reference">
```

to:

```html
<dl class="review signature" aria-label="Votre signature">
```

Keep each block's three `review__item` rows (*Signataire*, *Date de signature*, *À signer avant le*) and its values, the paragraph above, the consent `label.choice`, the hint, the error summary and the `.sign-actions` links exactly as they are. Do not touch `data-screen-state="owner-review"`, `owner-review-sale`, `buyer-signed`, `buyer-approved`, `buyer-refused-owner`, `buyer-refused`, `buyer-withdrawn`, `buyer-expired`, the sign-in or `not-yours` states.

- [ ] **Step 2: Verify the four cards and no fifth**

Run:

```bash
grep -c 'class="review signature"' modules/ndopify-esignature/src/main/html/offer.html
grep -c 'class="review review--reference"' modules/ndopify-esignature/src/main/html/offer.html
```

Expected: `4` for the card; the reference count is the remaining sheets (the frozen conditions sheet and the owner's decision sheets), with the owner's states still `review review--reference`.

- [ ] **Step 3: Render-check the four states**

Serve the folder statically (for example `cd modules/ndopify-esignature/src/main/html && python3 -m http.server 8766`) and open `offer.html?state=buyer-sign`, `?state=buyer-sign-sale`, `?state=buyer-sign-error` and `?state=buyer-refuse-error` at 390 px and 1280 px. Check: the card has the subtle blue fill, the hairline and the three rows in order; the consent box and *Signer l'offre* / *Refuser l'offre* follow in the same order; the error summary stays first on the two error states; the page does not scroll sideways at 390 px. Open `?state=owner-review` and `?state=buyer-signed` to confirm their sheets and proof are unchanged.

- [ ] **Step 4: Commit**

```bash
git add modules/ndopify-esignature/src/main/html/offer.html
git commit -m "docs(esignature): mirror the contract signature card in the offer prototype" -m "Refs #599"
```

### Task 2: The served sign step

**Files:**
- Modify: `modules/ndopify-esignature/src/main/resources/templates/offer.html` (the `view.step == 'sign'` form's signer sheet and the header comment)
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignTemplateTest.kt`

**Interfaces:**
- Consumes: `OfferSignView.signerName`, `.signDate` and `.deadline` (built by `OfferSignViews`, already tenant-formatted), the shipped `.signature` rule in esignature.css, and the test's `sign()` helper (`views.build(OFFER, LISTING, LOCATIONS, null)`).
- Produces: the rendered markup `dl.review.signature[aria-label="Votre signature"]` with `dt` list `["Signataire", "Date de signature", "À signer avant le"]` (the last only when a deadline exists) and `dd` list `["Sandrine Eboa", "10 déc. 2026", "16 déc. 2026"]` on the fixture.

- [ ] **Step 1: Write the failing test**

In `OfferSignTemplateTest`, in `one form, two submits, the consent label and hint verbatim`, replace the two lines:

```kotlin
val values = form.select("dl.review dd").map { it.text() }
assertEquals(listOf("Sandrine Eboa", "10 déc. 2026", "16 déc. 2026"), values) // The deadline is a date only
```

with:

```kotlin
// The contract page's card: the signer and the date, then the offer's deadline as a third row.
val signature = form.selectFirst("dl.signature")
assertNotNull(signature)
assertEquals("Votre signature", signature.attr("aria-label"))
assertEquals(
    listOf("Signataire", "Date de signature", "À signer avant le"),
    signature.select("dt").map { it.text() },
)
assertEquals(
    listOf("Sandrine Eboa", "10 déc. 2026", "16 déc. 2026"),
    signature.select("dd").map { it.text() }, // The deadline is a date only
)
assertEquals(
    listOf("review signature", "field", "sign-actions"),
    form.select("dl.signature, div.field, div.sign-actions").map { it.className() },
)
assertNull(form.selectFirst("dl.review--reference"))
```

Then add a new test after it:

```kotlin
@Test
fun `the card has no deadline row without one`() {
    val form = render(views.build(OFFER.copy(deadline = null), LISTING, LOCATIONS, null))
        .selectFirst("form[data-offer-sign-form]")
    assertNotNull(form)

    val signature = form.selectFirst("dl.signature")
    assertNotNull(signature)
    assertEquals(listOf("Signataire", "Date de signature"), signature.select("dt").map { it.text() })
    assertEquals(listOf("Sandrine Eboa", "10 déc. 2026"), signature.select("dd").map { it.text() })
}
```

- [ ] **Step 2: Run the template test to verify it fails**

Run: `cd modules/ndopify-esignature && mvn test -Dtest=OfferSignTemplateTest`
Expected: `one form, two submits…` fails on `assertNotNull(signature)` (the form has no `dl.signature`; the sheet is `dl.review.review--reference`), and `the card has no deadline row without one` fails the same way.

- [ ] **Step 3: Implement the card in the `sign` form**

In `templates/offer.html`, in the `<form th:if="${view.step == 'sign'}" …>` block, change only the signer sheet:

```html
<dl class="review review--reference">
```

to:

```html
<dl class="review signature" aria-label="Votre signature">
```

Keep its three `review__item` rows and their `th:text` bindings, the deadline row's `th:if="${view.deadline != null}"`, the hidden `contentHash`, the consent `.field`, the error paragraph and `.sign-actions` exactly as they are. In the template's header comment, add one sentence to the `step == 'sign'` description: the buyer's signer details are the contract page's signature card (`dl.review.signature`), with the offer's deadline as its third row (#599). Do not touch the owner's `owner-review` form, the frozen conditions sheet, the signed proof or the refusal confirmation.

- [ ] **Step 4: Run the template test to verify it passes**

Run: `cd modules/ndopify-esignature && mvn test -Dtest=OfferSignTemplateTest`
Expected: BUILD SUCCESS, every test in the class green.

- [ ] **Step 5: Run the module's gate**

Run: `cd modules/ndopify-esignature && mvn verify`
Expected: BUILD SUCCESS — ktlint clean, the module's tests green, the JaCoCo gate met. No MySQL or running server is needed.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-esignature/src/main/resources/templates/offer.html \
        modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignTemplateTest.kt
git commit -m "feat(esignature): reuse the contract signature card on the offer page" -m "Refs #599"
```
