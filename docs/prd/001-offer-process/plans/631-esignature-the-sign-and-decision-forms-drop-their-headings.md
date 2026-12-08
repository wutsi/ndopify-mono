# The Sign and Decision Forms Drop Their Headings — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The e-signature offer page's buyer `sign` form and owner `owner-review` form lose their `.section-head` — the *Votre signature* / *Votre décision* heading and the *À signer* / *À décider* status tag — and the buyer's read-the-terms sentence; each form keeps a programmatic accessible name and its existing `--space-4` top gap, and every other element stays.

**Architecture:** `ndopify-esignature` only. The approved PRD-001 prototype is ported into `templates/offer.html`: the `view.step == 'sign'` form (already `class="form"`) and the `view.step == 'owner-review'` form (already `class="sign-block"`) lose their `.section-head` div and the buyer's instruction paragraph; `aria-labelledby` becomes `aria-label` on both so no removed id is referenced. No CSS changes: `.form[data-consent-scope]` and `.sign-block` already carry the `--space-4` top margin from #599, and the forms keep those bindings. The standing prototype `src/main/html/offer.html` mirrors the same delta in its four buyer states and two owner states. `OfferSignTemplateTest` pins the headings' absence, the sentence's absence, the accessible names, the top-gap bindings, the consent summary's first-child position and the unchanged content.

**Tech Stack:** Spring Boot + Thymeleaf 3, Kotlin, JUnit 5 with `kotlin.test` and jsoup in the module's real-Thymeleaf `OfferSignTemplateTest`.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/631 — the enriched story (its *Context*, *Prototype*, *Acceptance criteria* and *Assumptions*) is the design artifact. The approved prototype is the baseline to port, never to redesign:

- [PRD-001 — Offers on a mandate](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/README.md) — §6 *Buyer signs* and the owner's decision;
- [prototype/offer-customer.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/offer-customer.html) — `buyer-sign`, `buyer-sign-sale`, `buyer-sign-error`, `buyer-refuse-error`, `owner-review` and `owner-review-sale` without the `.section-head` and the sentence, each form carrying `aria-label="Votre signature"` / `aria-label="Votre décision"`;
- [prototype/README.md](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/README.md) — the approved *This slice — story #631* record and the state list;
- [prototype/assets/css/app.css](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/assets/css/app.css) — the shipped `.form[data-consent-scope]` and `.sign-block` `--space-4` top margin (unchanged).

The served page is [templates/offer.html](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/src/main/resources/templates/offer.html), tested by [OfferSignTemplateTest](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignTemplateTest.kt). The standing prototype is [src/main/html/offer.html](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/src/main/html/offer.html), recorded by [its README](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/src/main/html/README.md).

There is no open story-level prerequisite: #515 and #516 (the two forms) and #599 (the forms' top gap) are merged and closed, and a closed story is not a `blockedBy` link. The owner's state badge and the buyer's sentence are deleted, not moved: the page title and the card's deadline row carry the state (approved 2026-12-08). No `ndopify-server`, `ndopify-dto` or `ndopify-web-core` file changes here.

## Global Constraints

- **Module:** `modules/ndopify-esignature` only. `Shared code: none`: no controller, view, model, script, `pom.xml`, migration, `ndopify-dto`, `ndopify-server` or `ndopify-web-core` change, and no release.
- **DS-1, DS-2, DS-5:** reuse the shipped components as they are — `.form[data-consent-scope]`, the `.sign-block` card, `dl.review.signature`, `review review--reference`, `field`/`choice`, `sign-actions`, the status-tag variants. The delta deletes markup and swaps one attribute; no class, token, hex, size or CSS rule is added or changed in `app.css`, `src/main/html/assets/css/esignature.css` or `src/main/resources/public/assets/css/esignature.css`. Do not restyle the cards or the page spacing.
- **WEB-1, WEB-2:** both steps stay server-rendered and work without JavaScript; no script is touched. `esignature.js`'s consent gate and the server's consent refusal remain the no-JavaScript path.
- **WEB-3, A11Y-8:** the four buyer states and the two owner states reflow in one column at 390 px and 200 % zoom with no horizontal scroll; the actions stay full-width on a phone through the shipped `.sign-actions` rules.
- **WEB-5:** French UI. The only copy change is the deletion of « Lisez les conditions ci-dessus, puis signez-les ou refusez-les. »; the dates and amounts stay the `TenantFormatter` output `OfferSignViews` already prints.
- **A11Y-1, A11Y-2:** removing the two `h2`s must not skip a heading level — the page keeps its `h1`, `Conditions de l'offre` `h2` and `Documents` `h3`; each form keeps a programmatic name through `aria-label`, and no `aria-labelledby` may point at a removed id.
- **TDD-1, TDD-2, TDD-3:** the template test changes first and asserts the rendered DOM through jsoup and `kotlin.test`, through the public rendering surface; the fixtures stay the module's own (`OfferFixtures`, `TenantFixtures`).
- **KISS-1, YAGNI-1:** markup deletion plus one attribute per form; no helper, fragment, model attribute or new component. The owner's card and the buyer's signature card stay exactly as shipped.
- **DOC-3:** the template's header comment and the standing prototype's header comment and README record the change in the same PR. No `CLAUDE.md`, `DESIGN.md` or PRD `README.md` change; the prototype record was written by the analyst in the PRD prototype `README.md`.

## Review Focus

1. **A dangling `aria-labelledby` survives.** The heading that held the id is deleted, so a form left with `aria-labelledby` has no name and assistive technology announces nothing. Pinned by Task 1's `assertEquals("", form.attr("aria-labelledby"))` and the `aria-label` assertion on both forms.
2. **The sentence or a badge survives in one branch.** The served `sign` form is shared by rental, sale and the two consent errors, but the standing prototype has four separate buyer states; missing one leaves the copy or the tag on a sale or error screen. Pinned by Task 1's `assertFalse(text(page).contains(...))` on the sign and both consent errors and Task 2's `grep` counts.
3. **The owner's form is missed or its card is stripped.** Removing `.section-head` is not removing `.sign-block`: the owner's decision keeps its border, fill and inset. Pinned by Task 1's `assertTrue(form.hasClass("sign-block"))`, `assertNull(form.selectFirst(".section-head"))` and `assertNull(form.selectFirst(".status-tag"))` on the owner form.
4. **The top gap is lost.** Dropping `data-consent-scope` from the buyer form, or `sign-block` from the owner's, removes the `--space-4` margin from #599 and glues the form to the sheet. Pinned by the same two bindings asserted in Task 1, plus Task 2's browser check of the 24 px gap.
5. **The rest moves.** The consent error summary must stay the form's first child, the signature card/consent/actions order must hold, and the owner's first paragraph must stay the buyer's approval line. Pinned by Task 1's `assertEquals(0, summary.elementSiblingIndex())` and the existing `one form, two submits…`, `the owner's review…` and `the card has no deadline row without one` tests, which must stay green untouched.
6. **A heading level is skipped or a second state badge appears elsewhere.** Deleting the two `h2`s leaves the page's `h1` → `h2` → `h3` order intact; adding a replacement badge or a new heading breaks the approved look. Pinned by the absence assertions on `.status-tag` and the first heading, and by the prototype diff's removed-only file list.

---

### Task 1: The served sign and decision forms

**Files:**
- Modify: `modules/ndopify-esignature/src/main/resources/templates/offer.html` (the `view.step == 'sign'` form, the `view.step == 'owner-review'` form and the header comment)
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignTemplateTest.kt`

**Interfaces:**
- Consumes: `OfferSignView` steps `sign` and `owner-review` built by `OfferSignViews` from the existing `OFFER`, `WITH_OWNER`, `LISTING` and `LOCATIONS` fixtures; the test helpers `sign(vararg)` and `render(view, vararg)`.
- Produces: the rendered markup `form.form[data-offer-sign-form][aria-label="Votre signature"]` with no `.section-head`, no `.status-tag` and no instruction sentence, keeping `data-consent-scope`, `method="post"`, its action, the hidden `contentHash`, `dl.review.signature`, `div.field` and `div.sign-actions`; and `form.sign-block[data-offer-owner-form][aria-label="Votre décision"]` with no `.section-head` and no `.status-tag`, keeping its approval line, `dl.review.review--reference`, deadline row, consent and actions.

- [ ] **Step 1: Write the failing tests**

In `OfferSignTemplateTest`, add these three tests next to `one form, two submits, the consent label and hint verbatim` and `the owner's review shows the buyer, the full sheet, the consent and the two answers`:

```kotlin
@Test
fun `the sign form has no heading, badge nor read-the-terms sentence`() {
    val page = sign()
    val form = page.selectFirst("form[data-offer-sign-form]")
    assertNotNull(form)

    assertNull(form.selectFirst(".section-head"))
    assertNull(page.selectFirst("#buyer-sign-title"))
    assertFalse(form.text().contains("Votre signature"))
    assertFalse(text(page).contains("Lisez les conditions ci-dessus, puis signez-les ou refusez-les."))
    assertNull(form.selectFirst(".status-tag"))
    // The removed heading's id is gone with it; the form keeps its accessible name another way.
    assertEquals("Votre signature", form.attr("aria-label"))
    assertEquals("", form.attr("aria-labelledby"))
    // The shipped #599 rule gives the top gap: .form[data-consent-scope] { margin-top: var(--space-4) }
    assertTrue(form.hasAttr("data-consent-scope"))
}

@Test
fun `the sign consent errors open with their summary and no sentence`() {
    listOf("sign" to "Offre non signée", "refuse" to "Offre non refusée").forEach { (error, title) ->
        val page = sign("consentError" to error)
        val form = page.selectFirst("form[data-offer-sign-form]")
        assertNotNull(form)

        assertNull(form.selectFirst(".section-head"))
        assertFalse(text(form).contains("Lisez les conditions ci-dessus"))
        val summary = form.selectFirst("[data-consent-summary]")
        assertNotNull(summary)
        assertEquals(title, summary.selectFirst(".alert__title")?.text())
        assertEquals(0, summary.elementSiblingIndex()) // First in focus order
    }
}

@Test
fun `the owner's decision form has no heading nor badge`() {
    val page = render(views.build(WITH_OWNER, LISTING, LOCATIONS, null))
    val form = page.selectFirst("form[data-offer-owner-form]")
    assertNotNull(form)

    assertNull(form.selectFirst(".section-head"))
    assertNull(page.selectFirst("#owner-review-title"))
    assertFalse(form.text().contains("Votre décision"))
    assertFalse(form.text().contains("À décider"))
    assertNull(form.selectFirst(".status-tag"))
    // The removed heading's id is gone with it; the form keeps its accessible name another way.
    assertEquals("Votre décision", form.attr("aria-label"))
    assertEquals("", form.attr("aria-labelledby"))
    // The owner's card keeps its own --space-4 top margin: .sign-block { margin-top: var(--space-4) }
    assertTrue(form.hasClass("sign-block"))
    assertTrue(form.hasAttr("data-consent-scope"))
}
```

- [ ] **Step 2: Run the template test to verify it fails**

Run: `cd modules/ndopify-esignature && mvn -Pfast test -Dtest='OfferSignTemplateTest'`
Expected: FAIL — the three new tests fail on `assertNull(form.selectFirst(".section-head"))`, on the heading text and on the missing `aria-label`; the rest of the class stays green.

- [ ] **Step 3: Delete the heads and the sentence, and name the forms**

In `templates/offer.html`, change the buyer's form opening and remove its block and sentence:

```html
            <form th:if="${view.step == 'sign'}" class="form" method="post" novalidate
                  th:action="@{/offers/{id}(id=${linkId})}" aria-labelledby="buyer-sign-title"
                  data-consent-scope data-offer-sign-form>
                <div class="section-head">
                    <h2 class="sign-block__title" id="buyer-sign-title">Votre signature</h2>
                    <span class="status-tag status-tag--warning">À signer</span>
                </div>
```

to:

```html
            <form th:if="${view.step == 'sign'}" class="form" method="post" novalidate
                  th:action="@{/offers/{id}(id=${linkId})}" aria-label="Votre signature"
                  data-consent-scope data-offer-sign-form>
```

and delete the paragraph that follows the consent error summary:

```html
                <p>Lisez les conditions ci-dessus, puis signez-les ou refusez-les.</p>
```

In the same template, change the owner's form opening and remove its block:

```html
            <form th:if="${view.step == 'owner-review'}" class="sign-block" method="post" novalidate
                  th:action="@{/offers/{id}(id=${linkId})}" aria-labelledby="owner-review-title"
                  data-consent-scope data-offer-owner-form>
                <div class="section-head">
                    <h2 class="sign-block__title" id="owner-review-title">Votre décision</h2>
                    <span class="status-tag status-tag--warning">À décider</span>
                </div>
```

to:

```html
            <form th:if="${view.step == 'owner-review'}" class="sign-block" method="post" novalidate
                  th:action="@{/offers/{id}(id=${linkId})}" aria-label="Votre décision"
                  data-consent-scope data-offer-owner-form>
```

Keep every other line of both forms: the buyer's consent error summary, `dl.review.signature` with its rows and `th:if` deadline, the hidden `contentHash`, the consent field and hint, the error paragraph, the two `.sign-actions` buttons; the owner's approval paragraph, `review review--reference` list, deadline row, consent field, error paragraph and actions. In the template's header comment, add a #631 sentence: the buyer's `sign` form and the owner's `owner-review` form carry no section head and no state badge, and the buyer's read-the-terms sentence is gone; both keep their `aria-label` and the #599 top gap. Do not touch the refusal/approval confirmation forms, the signed proof, the frozen sheet or `sign.html`.

- [ ] **Step 4: Run the template test to verify it passes**

Run: `cd modules/ndopify-esignature && mvn -Pfast test -Dtest='OfferSignTemplateTest'`
Expected: BUILD SUCCESS — every test in the class green, including the tests already there.

- [ ] **Step 5: Run the module's gate**

Run: `cd modules/ndopify-esignature && mvn verify`
Expected: BUILD SUCCESS — ktlint clean, the module's tests green, the JaCoCo gate met. No MySQL or running server is needed.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-esignature/src/main/resources/templates/offer.html \
        modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignTemplateTest.kt
git commit -m "feat(esignature): drop the offer sign and decision form headings" -m "Refs #631"
```

### Task 2: The standing prototype

The standing prototype is the design record the template is derived from, so it mirrors the served change. `src/main/html/` is never served and nothing tests it; the verification is a count and a render check, not a test.

**Files:**
- Modify: `modules/ndopify-esignature/src/main/html/offer.html` (the `buyer-sign`, `buyer-sign-sale`, `buyer-sign-error`, `buyer-refuse-error`, `owner-review` and `owner-review-sale` states and the header comment)
- Modify: `modules/ndopify-esignature/src/main/html/README.md` (a #631 state note)

**Interfaces:**
- Consumes: the approved `docs/prd/001-offer-process/prototype/offer-customer.html` (its six states with `aria-label` and without `.section-head`) and the standing prototype's own state markup and switcher.
- Produces: the same six states in `src/main/html/offer.html` — no `.section-head`, no instruction sentence, `aria-label` on each form, `data-consent-scope` / `sign-block` kept, and the three `.sign-block` cards that stay (the buyer's signed proof and the two owner decisions).

- [ ] **Step 1: Mirror the four buyer states**

In `data-screen-state="buyer-sign"`, `buyer-sign-sale`, `buyer-sign-error` and `buyer-refuse-error`, change the section opening from `<section class="form" aria-labelledby="…-title" data-consent-scope>` to `<section class="form" aria-label="Votre signature" data-consent-scope>`, delete the `.section-head` div below it (the `h2` *Votre signature* and the *À signer* `status-tag`), and delete the `<p>Lisez les conditions ci-dessus, puis signez-les ou refusez-les.</p>` line. Keep each state's error summary, signature card, consent field, hint and actions untouched.

- [ ] **Step 2: Mirror the two owner states**

In `data-screen-state="owner-review"` and `owner-review-sale`, change the section opening from `<section class="sign-block" aria-labelledby="…-title" data-consent-scope>` (the rental also carries `data-consent-scope`; keep whatever it already has) to `<section class="sign-block" aria-label="Votre décision" …>` and delete the `.section-head` div (the `h2` *Votre décision* and the *À décider* tag). Keep the card, the approval paragraph, the `review review--reference` list, the deadline row, the consent field and the actions.

- [ ] **Step 3: Record it in the prototype's comments and README**

In the `offer.html` header comment, add a #631 sentence: the sign and decision forms carry no heading, no state badge and no read-the-terms sentence; each keeps its `aria-label` and the #599 top gap. In `src/main/html/README.md`, add one bullet under *States*:

```markdown
- **#631, the sign and decision forms:** `buyer-sign`, `buyer-sign-sale`, `buyer-sign-error` and
  `buyer-refuse-error` carry no section head, no « À signer » badge and no read-the-terms sentence;
  `owner-review` and `owner-review-sale` carry no section head and no « À décider » badge. Each form keeps its
  accessible name (`aria-label`) and its `--space-4` top gap.
```

- [ ] **Step 4: Verify the six states and the three kept cards**

Run:

```bash
grep -c 'class="section-head"' modules/ndopify-esignature/src/main/html/offer.html
grep -c 'Lisez les conditions ci-dessus' modules/ndopify-esignature/src/main/html/offer.html
grep -c 'aria-label="Votre signature"' modules/ndopify-esignature/src/main/html/offer.html
grep -c 'aria-label="Votre décision"' modules/ndopify-esignature/src/main/html/offer.html
grep -c 'id="buyer-sign-title"' modules/ndopify-esignature/src/main/html/offer.html
grep -c 'id="owner-review-title"' modules/ndopify-esignature/src/main/html/offer.html
grep -c 'class="sign-block"' modules/ndopify-esignature/src/main/html/offer.html
```

Expected: `0`, `0`, `8` (the four forms plus the four shipped signature cards), `2` (the two owner forms), `0`, `0`, `3` (the buyer's signed proof and the two owner cards).

- [ ] **Step 5: Render-check the six states**

Serve the folder statically (for example `cd modules/ndopify-esignature/src/main/html && python3 -m http.server 8766`) and open `offer.html?state=buyer-sign`, `?state=buyer-sign-sale`, `?state=buyer-sign-error`, `?state=buyer-refuse-error`, `?state=owner-review` and `?state=owner-review-sale` at 390 px and 1280 px. Check: no heading or badge above the card, the sentence gone, the form's top gap still reads 24 px, the error summary first on the two error states, the owner's card unchanged, no horizontal scroll at 390 px.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-esignature/src/main/html/offer.html \
        modules/ndopify-esignature/src/main/html/README.md
git commit -m "docs(esignature): drop the offer form headings in the standing prototype" -m "Refs #631"
```
