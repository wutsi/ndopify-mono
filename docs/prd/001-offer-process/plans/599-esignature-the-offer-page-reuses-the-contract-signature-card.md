# The Offer Page Reuses the Contract Signature Card — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The e-signature offer page's *Votre signature* step renders the signer and the signing date in the contract page's blue card (`dl.review.signature`, accessible name *Votre signature*), with the offer's deadline as a third row, then the consent box and the two actions — directly on the page, because the section is not an outer card. The standing prototype's four buyer-signing states mirror it; the owner's *Votre décision* and the signed proof keep their cards.

**Architecture:** `ndopify-esignature` only. The approved PRD-001 prototype is ported into `templates/offer.html`: the `view.step == 'sign'` form takes `class="form"` (the contract page's wrapper) instead of `sign-block`, and its `review--reference` signer sheet becomes the contract page's `dl.review.signature`. `.signature` already ships in `esignature.css`; the only CSS addition is `.form[data-consent-scope] { margin-top: var(--space-4) }` in both `esignature.css` copies — the top gap the `.sign-block` card gave, with an existing token. `OfferSignTemplateTest` pins the card, its accessible name, its rows, their order, the no-deadline case and the wrapper classes (buyer form `form`, owner form `sign-block`). The standing prototype `src/main/html/offer.html` and its CSS mirror it in the four buyer-signing states. Approved PR #598 carries the card; the wrapper correction is this revision's addition.

**Tech Stack:** Spring Boot + Thymeleaf 3, Kotlin, JUnit 5 with `kotlin.test` and jsoup in the module's real-Thymeleaf `OfferSignTemplateTest`.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/599 — the enriched story (its *Context*, *Acceptance criteria*, *Prototype* note and *Assumptions*) is the design artifact. The approved prototype is the baseline to port, never to redesign:

- [PRD-001 — Offers on a mandate](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/README.md) — §6 *Buyer signs*;
- [prototype/offer-customer.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/offer-customer.html) — the four buyer-signing states (`buyer-sign`, `buyer-sign-sale`, `buyer-sign-error`, `buyer-refuse-error`) as `<section class="form" … data-consent-scope>` with `<dl class="review signature" aria-label="Votre signature">` and no `sign-block`;
- [prototype/assets/css/app.css](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/assets/css/app.css) — the `dl.review.signature` rule (the shipped `.signature` box) and `.form[data-consent-scope]`'s top gap;
- [prototype/README.md](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/README.md) — the #599 story record, corrected and approved 2026-12-07;
- [PR #598](https://github.com/wutsi/ndopify-mono/pull/598) — the approved card implementation; it keeps the `sign-block` wrapper, which this plan removes.

The contract page's own step, the source of this look, is [templates/sign.html](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/src/main/resources/templates/sign.html): a `<form class="form">` with no outer card, the `dl.review.signature` card inside, then the consent and the action. Its `.signature` rule is in [esignature.css](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/src/main/resources/public/assets/css/esignature.css).

There is no open story-level prerequisite: #515 (the offer page's sign step, consent gate and template test) is merged and closed, and a closed story is not a `blockedBy` link. The final offer PDF's refused-signature alignment belongs to #600, not this story; no `ndopify-server` file changes here.

## Global Constraints

- **Module:** `modules/ndopify-esignature` only. `Shared code: none`: no `ndopify-dto`, `ndopify-server`, `ndopify-web-core`, `ndopify-partner-central`, controller, view, model, script, `pom.xml` or migration change, and no release. The final PDF is #600's and out of scope.
- **DS-1, DS-2, DS-5:** the card is the shipped component — `dl.review.signature` styled by esignature.css's `.signature` rule (subtle fill, `1px` border, `--space-2`/`--space-4` inset) and the `review` list anatomy. The wrapper is the shipped `.form` (the contract page's sign step), not a new component. No new class, token or value; the only CSS addition is `.form[data-consent-scope] { margin-top: var(--space-4) }`, the gap the card gave. Port the approved prototype, do not redesign it.
- **WEB-1, WEB-2:** the step stays server-rendered; the card adds no focusable element and no script. The consent gate and the two buttons work without JavaScript, and the server's consent refusal remains the no-JavaScript fallback.
- **WEB-5:** `view.signDate` and `view.deadline` are already formatted by `OfferSignViews` through the module's `TenantFormatter`; the template prints them as-is — never a hard-coded pattern, month or currency.
- **A11Y-1, A11Y-2:** the card is a real `<dl>` of `dt`/`dd` rows in document order; `aria-label="Votre signature"` names the group under the step's `h2` and status badge; the section is a `<section>`/`<form>` with no card, and the rows put the term above the value; no control is added or lost.
- **TDD-2, TDD-3:** the template test changes first and asserts the rendered DOM through jsoup and `kotlin.test`; the fixtures stay the module's own (`OfferFixtures`, `TenantFixtures`).
- **KISS-1, YAGNI-1:** one wrapper, one `dl`, one CSS rule and one test per task; no fragment, no new model attribute, no helper. The deadline row's `th:if` is already there and must survive the copy.
- **DOC-3:** the template's header comment and the standing prototype's header comment state what the sign step now reuses (the card, no outer card); no `CLAUDE.md` or PRD `README.md` change. The prototype record itself lives in the PRD prototype `README.md`, written by the analyst.

## Review Focus

1. **The deadline row is dropped or made unconditional.** A straight copy of the contract card omits the offer's third row, or keeps it without `th:if` and prints an empty date on an offer with no deadline. Pinned by Task 2's new `the card has no deadline row without one`.
2. **The outer card is removed from more than the buyer sign step.** The owner's *Votre décision* forms and the signed proofs are not signing moments and keep `.sign-block`; the frozen conditions sheet keeps `review--reference`. Only the `view.step == 'sign'` form and the four prototype buyer states change. Pinned by `assertFalse(form.hasClass("sign-block"))` on the sign form, `assertTrue(form.hasClass("sign-block"))` on the owner form, and Task 1's `3` remaining `sign-block` count.
3. **The card is rebuilt, or the wrapper fix becomes a restyle.** A new `.offer-signature` class, a new card, a token override or more than the one top-gap rule is a DS-2/DS-5 violation. `.signature` and `.form` are shipped; the only CSS added is `.form[data-consent-scope] { margin-top: var(--space-4) }`. Pinned by the diff's file list and the test's classes.
4. **The card's accessible name is lost or renamed.** `aria-label="Votre signature"` is the approved name; dropping it or renaming it to the `h2` copy silently changes the group's accessible name. Pinned by the `aria-label` assertion.
5. **The rows or the order change.** The card must read *Signataire*, *Date de signature*, then *À signer avant le*; a reordered or renamed row fails the test's `dt` list.
6. **The consent box or the CTAs move.** The card precedes the consent field and `.sign-actions`; the two submits keep their `name="action"` values and their order. Pinned by the `dl.signature, div.field, div.sign-actions` order assertion and the existing button assertions.
7. **The top gap is lost or hits another form.** Dropping `.sign-block` also drops its `margin-top`; without the scoped rule the heading glues to the sheet above, and a bare `.form` rule would also move the intro and code steps. Pinned by the CSS diff (`.form[data-consent-scope]` only) and Task 1's render check.
8. **A fifth prototype state or the owner state changes.** The standing prototype has exactly four buyer-signing sections without `sign-block`; the owner's *Votre décision* and the proof states keep theirs. Pinned by Task 1's `grep` counts and render check.

---

### Task 1: The standing prototype's four buyer-signing states

The standing prototype is the design record the template is derived from, so it is aligned first. `src/main/html/` is never served and nothing tests it; the verification is a count and a render check, not a test.

**Files:**
- Modify: `modules/ndopify-esignature/src/main/html/offer.html` (the `buyer-sign`, `buyer-sign-sale`, `buyer-sign-error` and `buyer-refuse-error` states)
- Modify: `modules/ndopify-esignature/src/main/html/assets/css/esignature.css` (the `.form[data-consent-scope]` top gap)

**Interfaces:**
- Consumes: the approved `docs/prd/001-offer-process/prototype/offer-customer.html` (its four `<section class="form" … data-consent-scope>` and `dl.review.signature` cards) and the existing standing prototype's state markup and switcher.
- Produces: the standing prototype the template mirrors — four buyer sections as `<section class="form" … data-consent-scope>` with no `sign-block` card, each with the `dl.review.signature` card, the consent box, its hint, the error summary and the two actions; the owner's `owner-review` / `owner-review-sale` and the proof states still `sign-block`.

- [ ] **Step 1: Drop the outer card from the four buyer sections**

In each of `data-screen-state="buyer-sign"`, `data-screen-state="buyer-sign-sale"`, `data-screen-state="buyer-sign-error"` and `data-screen-state="buyer-refuse-error"`, change the section wrapper:

```html
<section class="sign-block" aria-labelledby="buyer-sign-title" data-consent-scope>
```

to:

```html
<section class="form" aria-labelledby="buyer-sign-title" data-consent-scope>
```

(the same change in each state, with its own `aria-labelledby`). Keep everything inside unchanged: the `.section-head` with the *Votre signature* `h2` and the *À signer* tag, the error summary, the introduction paragraph, the `dl.review.signature` card with its three rows, the consent `label.choice`, its hint and the `.sign-actions` links. In the file's header comment, add one sentence: the four buyer-signing sections are plain forms on the page, not `.sign-block` cards; the owner's decision and the signed proof keep their cards. Do not touch `data-screen-state="owner-review"`, `owner-review-sale`, `buyer-signed`, `buyer-approved`, `buyer-refused-owner`, `buyer-refused`, `buyer-withdrawn`, `buyer-expired`, the sign-in or `not-yours` states.

- [ ] **Step 2: Restore the section's top gap**

In `src/main/html/assets/css/esignature.css`, next to the `.sign-block` rules, add:

```css
/* #599: the buyer-signing sections are the contract sign page's plain form, not a card; --space-4 is the page's
   section rhythm and the gap .sign-block used to give. Only the consent-gated forms lose the card. */
.form[data-consent-scope] {
    margin-top: var(--space-4);
}
```

- [ ] **Step 3: Verify the four sections and the three kept cards**

Run:

```bash
grep -c 'class="review signature"' modules/ndopify-esignature/src/main/html/offer.html
grep -c 'class="sign-block"' modules/ndopify-esignature/src/main/html/offer.html
grep -c 'class="form" aria-labelledby="buyer-' modules/ndopify-esignature/src/main/html/offer.html
```

Expected: `4` cards, `3` `sign-block` (the buyer's proof and the two owner decisions), `4` plain buyer forms.

- [ ] **Step 4: Render-check the four states**

Serve the folder statically (for example `cd modules/ndopify-esignature/src/main/html && python3 -m http.server 8766`) and open `offer.html?state=buyer-sign`, `?state=buyer-sign-sale`, `?state=buyer-sign-error` and `?state=buyer-refuse-error` at 390 px and 1280 px. Check: the section has no border or fill of its own; the blue card, the consent box and *Signer l'offre* / *Refuser l'offre* sit directly on the page in that order; the top gap to the sheet above is kept; the error summary stays first on the two error states; no horizontal scroll at 390 px. Open `?state=owner-review` and `?state=buyer-signed` to confirm their `.sign-block` cards are unchanged.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-esignature/src/main/html/offer.html \
        modules/ndopify-esignature/src/main/html/assets/css/esignature.css
git commit -m "docs(esignature): take the offer sign step out of its card in the prototype" -m "Refs #599"
```

### Task 2: The served sign step

**Files:**
- Modify: `modules/ndopify-esignature/src/main/resources/templates/offer.html` (the `view.step == 'sign'` form's wrapper, its signer sheet and the header comment)
- Modify: `modules/ndopify-esignature/src/main/resources/public/assets/css/esignature.css` (the `.form[data-consent-scope]` top gap)
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignTemplateTest.kt`

**Interfaces:**
- Consumes: `OfferSignView.signerName`, `.signDate` and `.deadline` (built by `OfferSignViews`, already tenant-formatted), the shipped `.signature` and `.form` rules in esignature.css, and the test's `sign()` helper (`views.build(OFFER, LISTING, LOCATIONS, null)`).
- Produces: the rendered markup `form.form[data-offer-sign-form]` (no `sign-block`) enclosing `dl.review.signature[aria-label="Votre signature"]`, with `dt` list `["Signataire", "Date de signature", "À signer avant le"]` (the last only when a deadline exists) and `dd` list `["Sandrine Eboa", "10 déc. 2026", "16 déc. 2026"]` on the fixture; the owner form keeps `sign-block`.

- [ ] **Step 1: Write the failing test**

In `OfferSignTemplateTest`, in `one form, two submits, the consent label and hint verbatim`, after `assertNotNull(form)` add:

```kotlin
assertTrue(form.hasClass("form"))
assertFalse(form.hasClass("sign-block"))
```

then replace the two lines:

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

In `the owner's review shows the buyer, the full sheet, the consent and the two answers`, after `assertNotNull(form)` add:

```kotlin
assertTrue(form.hasClass("sign-block")) // The owner's decision keeps its card
```

Then add a new test after the sign-step test:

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
Expected: `one form, two submits…` fails on `assertFalse(form.hasClass("sign-block"))` (the form is still `.sign-block`) and on `assertNotNull(signature)` (the sheet is `dl.review.review--reference`); `the card has no deadline row without one` fails the same way.

- [ ] **Step 3: Implement the plain form, the card and the top gap**

In `templates/offer.html`, in the `<form th:if="${view.step == 'sign'}" …>` block:

- change `class="sign-block"` to `class="form"` (the contract page's wrapper);
- change the signer sheet from `<dl class="review review--reference">` to `<dl class="review signature" aria-label="Votre signature">`.

Keep the form's `aria-labelledby`, `data-consent-scope` and `data-offer-sign-form`, its three `review__item` rows and their `th:text` bindings, the deadline row's `th:if="${view.deadline != null}"`, the hidden `contentHash`, the consent `.field`, the error paragraph and `.sign-actions` exactly as they are. In `esignature.css`, next to the `.sign-block` rules, add the same top-gap rule as the prototype:

```css
/* #599: the buyer-signing section is the contract sign page's plain form, not a card; --space-4 is the page's
   section rhythm and the gap .sign-block used to give. Only the consent-gated form loses the card. */
.form[data-consent-scope] {
    margin-top: var(--space-4);
}
```

In the template's header comment, add one sentence to the `step == 'sign'` description: the buyer's signer details are the contract page's signature card (`dl.review.signature`), the section is the contract page's plain `form` with no outer card, and the offer's deadline is the card's third row (#599). Do not touch the owner's `owner-review` form, the frozen conditions sheet, the signed proof or the refusal confirmation.

- [ ] **Step 4: Run the template test to verify it passes**

Run: `cd modules/ndopify-esignature && mvn test -Dtest=OfferSignTemplateTest`
Expected: BUILD SUCCESS, every test in the class green.

- [ ] **Step 5: Run the module's gate**

Run: `cd modules/ndopify-esignature && mvn verify`
Expected: BUILD SUCCESS — ktlint clean, the module's tests green, the JaCoCo gate met. No MySQL or running server is needed.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-esignature/src/main/resources/templates/offer.html \
        modules/ndopify-esignature/src/main/resources/public/assets/css/esignature.css \
        modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignTemplateTest.kt
git commit -m "feat(esignature): reuse the contract signature card on the offer page" -m "Refs #599"
```
