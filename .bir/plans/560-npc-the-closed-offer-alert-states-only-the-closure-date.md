# The Closed Offer Alert States Only the Closure Date — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** On agent A's offer page, the `closed` alert says *Location conclue* / *Vente conclue* and, in one sentence,
only the closure date — *Clôturée le 22 déc. 2026.* — with *Voir le mandat fermé* as its only action; it no longer
repeats the price, the two approval dates, the offer number or the listing number.

**Architecture:** The change is copy and markup in `ndopify-partner-central`'s `templates/offer/show.html`, a
date-only closure value added to `OfferView` / `OfferViews`, and the template and view tests. The approved prototype
(`docs/prd/001-offer-process/prototype/offer-a.html`, states `closed` / `closed-sale`) is the baseline. The standing
prototype (`src/main/html/v2/offer/show.html` and `assets/js/partner-central.js`) is aligned first. No server, DTO,
web-core, CSS or other page changes.

**Tech Stack:** Thymeleaf 3; Kotlin with `TenantFormatter`; JUnit 5 with `kotlin.test`; jsoup in the real-Thymeleaf
`OfferTemplateTest`; the static prototype's vanilla JS.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/560. The enriched story is the design artifact: AC-1 to AC-6,
*Risks*, *Assumptions* and *Prototype*. The approved prototype is the baseline to port, never to redesign. It was
applied to:
- `docs/prd/001-offer-process/prototype/offer-a.html`: the `closed` and `closed-sale` alerts now read the title, one
  *Clôturée le …* sentence and *Voir le mandat fermé*;
- `docs/prd/001-offer-process/prototype/index.html` and `docs/prd/001-offer-process/prototype/README.md`: their
  descriptions of those states.

## Global Constraints

- **Exact copy** (from the approved prototype):
  - title *Location conclue* (rental) / *Vente conclue* (sale);
  - one sentence: *Clôturée le 22 déc. 2026.* (rental) / *Clôturée le 21 déc. 2026.* (sale) in the prototype; production
    renders the offer's own `closedAt` through `TenantFormatter.date`, a date only;
  - one action: *Voir le mandat fermé* (`btn btn--outline`), linking to `/mandates/{mandateId}`.
- **The alert renders no** offer number, no closing price/rent, no approval date, no listing number and no
  listing-withdrawal sentence, and no other action. The page keeps its heading, property line, *Conditions de
  l'offre* sheet, *Signature* section and *Clôturée* tag; the danger zone stays absent (AC-3, AC-4).
- **Formatting** (DRY-1, WEB-5): the closure date goes through `TenantFormatter.date`; never a hard-coded month,
  separator or "FCFA". The existing `closedAt` (date and time) stays for the `closed-by-acceptance` alert and the
  received page; the new `closedOn` is the date-only value for this sentence.
- **Component reuse** (DS-1, DS-2, DS-5): `alert alert--success`, `alert__title`, the check `fragments/icon`, the
  `.mandate-panel__actions` box and `btn btn--outline`. No new component, variant, token or CSS.
- **No JavaScript required** (WEB-1): the alert and its action are server-rendered. The page script only enhances
  other states.
- **Layout** (WEB-3, A11Y-1, A11Y-2, A11Y-4, A11Y-8): one readable column, the title as the alert's `h2`, the action
  as a named link, the success meaning carried by the icon and the *Clôturée* tag, not colour alone; no horizontal
  scroll at 390 px or at 200 % zoom.
- **Scope:** `modules/ndopify-partner-central` only. `Shared code: none`, so no release. `DESIGN.md`, the DTO, the
  server, web-core and the other web apps stay untouched. The accepted, refused, expired, withdrawn and
  `closed-by-acceptance` states, and agent B's received page, are out of scope.
- **Tests** (TDD-2, TDD-3, TDD-4): this is a bug fix. The tests change first and must fail. Assert the rendered DOM
  with `kotlin.test` and jsoup, never a private field or an HTML string.
- **Simplicity** (KISS-1, YAGNI-1, YAGNI-2): one new view field and no helper; remove the standing prototype's
  `closedFacts()` once its only caller is gone. No refactor rides along.
- **Documentation** (DOC-3): the template's header comment, the standing prototype's header comment and
  `src/main/html/v2/README.md` change with the behaviour. The module `CLAUDE.md` has no closed-alert paragraph, so it
  stays untouched (DOC-7).

## Review Focus

1. **A fact left in the alert.** Any `<dl>`, price, approval date, offer number or listing number in the closed alert
   is a failure. Pinned by `a closed accepted offer states only its closure date`.
2. **The date format.** The sentence must read a date only (`22 déc. 2026`), not the close's date and time. Pinned by
   the same test asserting `TenantFormatter.date(CLOSED)` and by `OfferViewsTest` asserting `closedOn` beside the
   unchanged `closedAt`.
3. **The sale title.** A closed sale must read *Vente conclue*, not *Location conclue*. Pinned by
   `a closed accepted sale offer reads Vente conclue`.
4. **The other closed alert.** The `closed-by-acceptance` alert and the received page still read `closedAt` with its
   time; only `closedOn` is new. Pinned by the unchanged `OfferViewsTest` assertion `dateTime(CLOSED) == view.closedAt`.
5. **Dead prototype code.** `closedFacts()` has no caller after the port and leaves `partner-central.js` (YAGNI-2);
   the closed page must still render its sheet and signatures. Checked in Task 1, Steps 3 and 4.

---

### Task 1: Align the standing prototype with the approved pages

**Files:**
- Modify `modules/ndopify-partner-central/src/main/html/v2/offer/show.html`: the header comment (lines 46-48) says the
  closed state keeps the full price and both approval dates; it now says the alert states only the closure date.
- Modify `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`:
  - delete `closedFacts()` (lines 5880-5904) and its only call at line 5972;
  - in `stateContent()`, the `case "OWNER_APPROVED"` branch when `record.closedAt` is set, replace the sentence and the
    `body.push(closedFacts())` with one line:
    ```js
    title = sale ? "Vente conclue" : "Location conclue";
    body.push("Clôturée le " + formatDate(record.closedAt) + ".");
    break;
    ```
- Modify `modules/ndopify-partner-central/src/main/html/v2/README.md`: the #520 row's `closed` / `closed-sale` sentence
  and the two example rows (`offer/show.html?state=closed` and `?state=closed-sale`) describe the new copy; add a short
  #560 row naming the trim.

**Scope:** the closed state only. The accepted, refused, failed-close and received states keep their copy.

**Interfaces:**
- Consumes: the approved `docs/prd/001-offer-process/prototype/offer-a.html` states `closed` / `closed-sale` and the
  existing `formatDate` in `partner-central.js`.
- Produces: the standing prototype the production template mirrors, with no `closedFacts` helper.

- [ ] **Step 1:** Edit the header comment and the `OWNER_APPROVED` closed branch in `partner-central.js`.
- [ ] **Step 2:** Delete `closedFacts()` and add the README rows.
- [ ] **Step 3:** Open `v2/offer/show.html?state=closed` and `?state=closed-sale` at 390 px and 1440 px. Check the
  console has no error; the alert shows the title, *Clôturée le …*, and only *Voir le mandat fermé*; the sheet and the
  *Signature* section stay; no other action is present.
- [ ] **Step 4:** Open a state that still calls a removed helper path (for example `?state=closed-by-acceptance` and
  `?state=owner-approved`) and confirm no script error; the removed helper had no other caller.
- [ ] **Step 5:** Commit `docs(npc): trim the closed offer alert in the standing prototype` (`Refs #560`).

### Task 2: The closed offer alert — date only, one action

**Files:**
- Modify `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt`:
  - add `val closedOn: String? = null` next to `closedAt`, with the KDoc *"22 déc. 2026"; the deal's close date, a
    date only; null unless the accepted offer's deal closed.*
- Modify `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt`:
  - after `closedAt = offer.closedAt?.let { dateTime(it, formatter) },`, add
    `closedOn = offer.closedAt?.let { formatter.date(it) },`.
- Modify `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html`: the
  `th:if="${offer.state == 'closed'}"` alert (lines 296-339) keeps the check icon, the `h2` title and the
  `[data-offer-closed-deal]` hook, replaces its sentence and the whole `<dl class="review review--reference">` with
  `<p>Clôturée le <span th:text="${offer.closedOn}">22 déc. 2026</span>.</p>`, and keeps only the
  `.mandate-panel__actions` link `Voir le mandat fermé` (`btn btn--outline`, `data-offer-closed-mandate`,
  `th:href="@{/mandates/{id}(id=${offer.mandateId})}"`). Update the block's header comment (lines 296-300).
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`
  and `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt`.

**Interfaces:**
- Consumes: `offer.closedOn` (the date-only value), `offer.closedAt` (unchanged, date and time), `offer.mandateId`,
  `offer.sale`.
- Produces: `[data-offer-closed-deal]` with `h2.alert__title`, one `h2 + p`, one `.mandate-panel__actions` link; no
  other descendant. The `OfferTemplateTest` hooks are `[data-offer-closed-deal]`, `h2.alert__title`,
  `h2 + p`, `.mandate-panel__actions .btn`.

- [ ] **Step 1: Change the tests first.**
  - In `OfferViewsTest`, rename `a closed accepted offer reads closed with both approval dates and no action` to
    `a closed accepted offer reads closed with its date and no action`, and add after the `closedAt` assertion:
    ```kotlin
    assertEquals(FORMATTER.date(CLOSED), view.closedOn)
    ```
    Keep `assertEquals(dateTime(CLOSED), view.closedAt)` and the approval-date assertions.
  - In `OfferTemplateTest`, rename `a closed accepted offer has no action and both approval dates` to
    `a closed accepted offer states only its closure date` and replace its body with:
    ```kotlin
    doReturn(mandate.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(204)
    withOffer(OfferFixtures.CLOSED_OFFER)

    val page = render(get("/offers/8002"))

    val tag = page.selectFirst(".offer-head [data-offer-status]")!!
    assertEquals("Clôturée", tag.text())
    assertTrue(tag.hasClass("status-tag--neutral"))
    val closed = page.selectFirst("[data-offer-closed-deal]")!!
    assertTrue(closed.hasClass("alert--success"))
    assertEquals("Location conclue", closed.selectFirst("h2.alert__title")?.text())
    assertEquals(
        "Clôturée le ${TenantFixtures.FORMATTER.date(OfferFixtures.CLOSED)}.",
        plain(closed.selectFirst("h2 + p")),
    )
    assertNull(closed.selectFirst("dl"))
    val actions = closed.select(".mandate-panel__actions .btn")
    assertEquals(listOf("Voir le mandat fermé"), actions.map { it.text() })
    assertEquals("/mandates/204", actions.single().attr("href"))
    assertTrue(actions.single().hasClass("btn--outline"))
    assertNotNull(page.selectFirst("[data-offer-sheet]"))
    assertNotNull(page.selectFirst("[data-offer-signatures]"))
    assertNull(page.selectFirst("[data-offer-close]"))
    assertNull(page.selectFirst("[data-offer-danger]"))
    assertNull(page.selectFirst("form[data-offer-close-form]"))
    ```
  - Add a sale test after it:
    ```kotlin
    @Test
    fun `a closed accepted sale offer reads Vente conclue`() {
        doReturn(mandate.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(204)
        withOffer(
            OfferFixtures.SALE_OFFER.copy(
                status = OfferStatus.OWNER_APPROVED,
                signatures = listOf(OfferFixtures.SIGNATURE, OfferFixtures.OWNER_SIGNATURE),
                closedAt = OfferFixtures.CLOSED,
            ),
        )

        val page = render(get("/offers/8002"))

        assertEquals("Vente", page.selectFirst(".offer-head .status-tag--type")?.text())
        val closed = page.selectFirst("[data-offer-closed-deal]")!!
        assertEquals("Vente conclue", closed.selectFirst("h2.alert__title")?.text())
        assertEquals(
            "Clôturée le ${TenantFixtures.FORMATTER.date(OfferFixtures.CLOSED)}.",
            plain(closed.selectFirst("h2 + p")),
        )
    }
    ```
- [ ] **Step 2: Run the tests to verify they fail.** Run `cd modules/ndopify-partner-central && mvn test -Dtest='OfferTemplateTest,OfferViewsTest'`. Expected: FAIL — `closedOn` does not exist, and the template still renders the old sentence and `<dl>`.
- [ ] **Step 3: Implement the view field and the template.**
  - Add `closedOn` to `OfferView` and `OfferViews`.
  - Replace the `closed` alert in `show.html` as described in **Files** and update its header comment.
- [ ] **Step 4: Run the tests to verify they pass.** Run the same Maven command. Expected: PASS.
- [ ] **Step 5: Run the module's verification.** Run `cd modules/ndopify-partner-central && mvn verify`. Expected: PASS (ktlint, tests, coverage gate).
- [ ] **Step 6: Commit** `fix(npc): the closed offer alert states only the closure date` (`Refs #560`).

---

## Self-Review

- **Spec coverage:** AC-1 and AC-2 are pinned by the two `OfferTemplateTest` cases; AC-3 by `assertNull(closed.selectFirst("dl"))` and the exact sentence; AC-4 by the sheet/signature/absence assertions; AC-5 by the server-rendered template; AC-6 by the existing `.alert` layout and the no-new-CSS constraint.
- **Step scan:** each step names one action and its checkable result. The only open choice (the view field's name and type) is fixed as `closedOn: String?`.
- **Type consistency:** `closedOn` is a `String?` built by `OfferViews` and read by Thymeleaf; `closedAt` keeps its `String?` date-and-time type and its existing callers.
- **Review Focus:** each of the five points has a task and a test or check that pins it.
- **Proportion:** the change is a copy trim, one view field and two test cases; the plan stays shorter than the pages it modifies.
