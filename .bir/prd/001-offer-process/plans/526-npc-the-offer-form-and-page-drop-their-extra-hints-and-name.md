# The Offer Form and Page Drop Their Extra Hints — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Partner Central's offer form and offer page lose the hints that `DESIGN.md` *Field hints* forbids, and they
name the documents **Documents**.

**Architecture:** Copy and markup only, in `ndopify-partner-central`'s two offer templates and their template tests.
The standing prototype (`src/main/html/v2/offer/`) is aligned with the approved PRD-001 pages first. There are no
controller, rules, view, CSS, DTO or server changes.

**Tech Stack:** Thymeleaf 3, JUnit 5 with `kotlin.test`, jsoup through the module's real-Thymeleaf template tests.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/526 — the enriched story is the design artifact (AC 1 to 9).
The approved prototype is the baseline to port, never to design again. It is on the default branch with this plan:
`docs/prd/001-offer-process/prototype/offer-form.html`, `offer-a.html`, `offer-b.html`, `offer-pdf.html` (approved
2026-12-05). `offer-customer.html` is unchanged.

## Global Constraints

- **Module:** `modules/ndopify-partner-central` only. `DESIGN.md`, the DTO, the server, web-core and the other web
  apps are untouched. `Shared code: none`, so there is no release.
- **Exact copy:**
  - The legend and the offer page heading are `Documents`.
  - The error-summary link for `documentIds` is `Les documents`.
  - These are kept verbatim: `Cinq documents au plus peuvent être annoncés.`, `Aucun document annoncé.`, the
    no-documents message and the `<meta name="description">` texts.
- **DS-5:** port the approved pages. Any other deviation is named in the PR.
- **A11Y-1, A11Y-5:** the documents fieldset's `aria-describedby` lists only ids rendered on the page. With documents
  and no error it is `offer-documents-cap`. With documents and an error it is `offer-documents-cap documentIds-error`.
  With no document and an error it is `documentIds-error`. With no document and no error it is absent.
- **WEB-1:** the pages stay server-rendered and work without JavaScript.
- **TDD-2, TDD-3, TDD-4:** the template tests assert the rendered DOM, with `kotlin.test`. They change first and fail
  before the templates do.
- **KISS-1, YAGNI-1:** delete markup. Add no new fragment, CSS class, view field or flag.
- **DOC-3:** `modules/ndopify-partner-central/CLAUDE.md` and `src/main/html/v2/README.md` change in the same PR.

## Review Focus

1. **A dangling `aria-describedby`.** The fieldset today always names `offer-documents-hint offer-documents-cap
   documentIds-error`, even when the cap or the error is not rendered. Removing the hint is the moment to fix the
   whole list. This is pinned by Task 2's `the documents fieldset describes itself only with ids on the page`, in all
   four combinations.
2. **The no-documents form.** It renders neither cap nor hint, and its legend must still read `Documents`. This is
   pinned by Task 2's `the no documents state`.
3. **A stale-version or refused re-render of the edit form.** It is the same template on the `editing` branch, so it
   must lose the fixed hint too. This is pinned by Task 2's edit and stale-version tests asserting no
   `[data-offer-fixed]`.
4. **The empty documents on the offer page.** `Aucun document annoncé.` must follow the `Documents` heading
   directly, with no hint in between. This is pinned by Task 3's `the sheet with no document`.
5. **The standing prototype's script.** `partner-central.js` toggles `[data-offer-documents-note]`. If the element
   goes and the lines stay, the prototype page throws. This is checked in Task 1, Step 4.

---

### Task 1: Align the standing prototype with the approved pages

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/new.html`:
  - Remove the fixed-property hint (around line 119) and the documents hint `#offer-documents-hint` (around 253).
  - The legend `Documents annoncés` becomes `Documents`.
  - The fieldset's `aria-describedby` becomes `offer-documents-cap`.
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/show.html`: the heading (around 158) becomes
  `Documents`, and the `[data-offer-documents-note]` paragraph goes.
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`: remove the
  `documentsNote` lines (around 5775 and 5796) that toggled the removed paragraph.
- Modify: `modules/ndopify-partner-central/src/main/html/v2/README.md`: add a #526 row after the #514 row (the
  table of changes). Keep the rows that describe history.

**Interfaces:**
- Consumes: the approved `docs/prd/001-offer-process/prototype/offer-form.html` and `offer-a.html`.
- Produces: the standing prototype the production templates mirror.

- [ ] **Step 1:** Make the `new.html` edits above. Check them against `offer-form.html?state=rental`: the property
  block is followed directly by *Conditions de la location*, and the documents follow their legend directly.
- [ ] **Step 2:** Make the `show.html` and `partner-central.js` edits above.
- [ ] **Step 3:** Add the README row: `` `offer/new.html`, `offer/show.html`, `assets/js/partner-central.js` (#526) ``
  — *the form has no fixed-property hint and no documents hint; the documents are named* Documents *on the form
  and the page; the page's documents note is gone (DESIGN.md* Field hints*)*.
- [ ] **Step 4:** Open `v2/offer/new.html?mandate=204&match=9011` and `v2/offer/show.html?id=8010` and
  `?id=8002` at 390 px. Check the browser console: there are no errors, and the documents list or *Aucun document
  annoncé.* follows the heading.
- [ ] **Step 5:** Commit `docs(npc): drop the offer hints from the standing prototype` (`Refs #526`).

### Task 2: The offer form — no fixed hint, no documents hint, « Documents »

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/form.html`:
  - Lines 181-182: the error-summary link.
  - Lines 199-203: delete both `data-offer-fixed` paragraphs.
  - Lines 308-314: the fieldset's `aria-describedby`, the legend, and delete `#offer-documents-hint`.
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferFormTemplateTest.kt`

**Interfaces:**
- Consumes: the existing model (`documents`, `errors`, `editing`). Nothing new.
- Produces: nothing other tasks use.

- [ ] **Step 1: Change the tests first.**
  - In `the rental form has a real label per control and the listing's terms` (line 203), replace the hint assertion
    with `assertNull(page.selectFirst("[data-offer-fixed]"))`. Keep the `[data-offer-reference]` assertions.
  - Do the same in `the edit form is prefilled, keeps the property and hides the version` (line 311).
  - In `a stale version keeps the answers and shows the changed message`, add
    `assertNull(page.selectFirst("[data-offer-fixed]"))`.
  - In `the documents are the eligible ids, never an identity piece`, add these assertions:
    - `assertEquals("Documents", page.selectFirst("#offer-documents legend")?.text())`
    - `assertNull(page.selectFirst("#offer-documents-hint"))`
    - `assertEquals("Cinq documents au plus peuvent être annoncés.", plain(page.selectFirst("#offer-documents-cap")))`
  - In `the no documents state`, add `assertEquals("Documents", page.selectFirst("#offer-documents legend")?.text())`
    and `assertFalse(page.selectFirst("#offer-documents")!!.hasAttr("aria-describedby"))`.
  - In `the error summary links to the fields` (it already seeds `documentIds`), assert that the
    `a[href=#offer-documents]` text is `Les documents`.
  - New test `the documents fieldset describes itself only with ids on the page`: for each of the four combinations
    (documents or none, × `documentIds` error or none), every token of `#offer-documents`'s `aria-describedby`
    resolves with `page.getElementById(token) != null`. The attribute equals the value Global Constraints gives for
    that combination.
- [ ] **Step 2: Run the tests.** `cd modules/ndopify-partner-central && mvn test -Dtest=OfferFormTemplateTest`.
  Expected: FAIL on the hint, the legend, the summary and `aria-describedby`.
- [ ] **Step 3: Edit `form.html`.**
  - Delete the two `data-offer-fixed` paragraphs and `#offer-documents-hint`.
  - The legend becomes `Documents`, and the summary link `Les documents`.
  - Build the fieldset's `aria-describedby` from what renders: `offer-documents-cap` when
    `!#lists.isEmpty(documents)`, `documentIds-error` when `errors['documentIds']`, space-joined, and absent when
    neither applies. Use one `th:attr` expression; Thymeleaf drops an attribute whose value is `null`.
- [ ] **Step 4: Run the tests again.** `mvn test -Dtest='Offer*Test'`. Expected: PASS.
- [ ] **Step 5:** Commit `fix(npc): drop the offer form's extra hints and name the documents` (`Refs #526`).

### Task 3: The offer page — « Documents », no hint

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html:113-115`: the heading
  becomes `Documents`, and the `field__hint` paragraph goes.
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`

- [ ] **Step 1: Change the tests first.**
  - In `the sheet shows the full terms and the announced documents' figures` (line 157), expect `"Documents"`.
  - Add `assertNull(sheet.selectFirst("h3 + .field__hint"))` and
    `assertTrue(sheet.selectFirst("h3")!!.nextElementSibling()!!.hasAttr("data-offer-documents"))`.
  - New test `the sheet with no document`: render an offer whose `documents` is empty, using the fixtures in
    `OfferFixtures`. The element after the `h3` is `[data-offer-no-documents]`, reading `Aucun document annoncé.`.
- [ ] **Step 2: Run the tests.** `mvn test -Dtest=OfferTemplateTest`. Expected: FAIL.
- [ ] **Step 3:** Edit `show.html` as described in *Files*.
- [ ] **Step 4: Run the tests again.** `mvn test -Dtest=OfferTemplateTest`. Expected: PASS.
- [ ] **Step 5:** Commit `fix(npc): drop the offer page's documents hint` (`Refs #526`).

### Task 4: Documentation and verification

**Files:**
- Modify: `modules/ndopify-partner-central/CLAUDE.md`, line 503: replace `(no picker; the fixed-property hint)` with
  `(no picker, no hint: DESIGN.md *Field hints*)`. Name the documents fieldset *Documents* where the offer bullet
  describes it.

- [ ] **Step 1:** Make the `CLAUDE.md` edit (DOC-3). Don't restate `DESIGN.md`.
- [ ] **Step 2:** `cd modules/ndopify-partner-central && mvn verify`. Expected: BUILD SUCCESS, with ktlint, the tests,
  the page-script tests and the coverage gate passing.
- [ ] **Step 3:** Run `grep -rn -E "data-offer-fixed|offer-documents-hint|Documents annoncés|Données lues sur" src/main/resources/templates/offer`.
  Expected: no match.
- [ ] **Step 4:** In the PR description, name the approved prototype paths and state *no deviation*. Include the web
  and coding definition-of-done checklists.
