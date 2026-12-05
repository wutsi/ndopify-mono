# The Offer Page Spaces Its Panel, Says It in One Sentence and Puts Supprimer in a Danger Zone — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The offer page (`/offers/{id}`) changes in three ways:
- Its status panel sits a gap below the property line.
- The panel says the draft's state in one sentence and keeps only *Modifier*.
- *Supprimer le brouillon* and its two-step confirmation move to the page's last section, the danger zone, as
  `DESIGN.md` › *Destructive actions* › *Danger zone (placement)* requires.

**Architecture:** The change is markup, copy and CSS in `ndopify-partner-central`'s `templates/offer/show.html`, with
its template tests. The danger zone reuses the mandate page's end-section classes (`home.css` `.mandate-close*`)
instead of copying them. The controller already computes `deleting` (`?delete=1` and `view.deletable`), so neither
it, the views, the DTO nor the server changes. The standing prototype is aligned first.

**Tech Stack:** Thymeleaf 3; CSS in the esbuild bundle (`build-assets.mjs`); JUnit 5 with `kotlin.test`; jsoup in
the real-Thymeleaf `OfferTemplateTest`.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/527. The enriched story is the design artifact: ACs 1 to 8,
its *Decisions* and its *Prototype* section. The approved prototype is the baseline to port, never to redesign. It
was approved 2026-12-05 and is on the default branch with this plan:
- `docs/prd/001-offer-process/prototype/offer-a.html`: states `draft`, `draft-delete`, `draft-sale` and
  `draft-delete-sale` are what production ships; the later states are for #515 to #519.
- `offer-b.html`, `assets/css/app.css` (the `#527` rules), and `README.md` (assumptions 14 and 16).

## Global Constraints

- **`DESIGN.md` › *Destructive actions* › *Danger zone (placement)*** (commits `3c2323a9` and `e744ae42`) governs
  the destructive action. The draft has one final action and no normal ending, so its zone is headed by that action's
  name. *Fin de l'offre*, with a *Clôturer* `btn--outline` beside *Déclarer Sans suite*, belongs to the accepted
  states (#515 to #519), not to this port.
  - It is the page's last section, after *Conditions de l'offre*.
  - It has a visible heading that names the action. Never « Zone de danger », « Danger » or « Fin de l'offre ».
  - Then one sentence on what happens and what can't be undone, then the step-1 `btn--danger` link.
  - Step 2 renders in the same section, in place of the sentence and the link, under the kept heading.
  - The link's anchor is that heading.
  - The section renders only when the action is possible: never empty, never a disabled `btn--danger`.
  - Also follow *Destructive actions* steps 1 and 2: server-rendered, no `confirm()`, and a submit that names the
    action next to a non-danger way back.
- **Module:** `modules/ndopify-partner-central` only. `Shared code: none`, so there is no release. `DESIGN.md`, the
  DTO, the server, web-core and the other web apps stay untouched.
- **Exact copy** (from the approved `offer-a.html`, states `draft` / `draft-delete`):
  - The panel title stays `Brouillon`, and its one paragraph is `Ce brouillon n'est pas encore parti chez votre
    client.`
  - The danger zone heading is `Supprimer le brouillon`, with `id="delete-title"`.
  - Its sentence is `Le brouillon et ses conditions seront supprimés, sans retour possible.`
  - Its link is `Supprimer le brouillon`, with href `/offers/{id}?delete=1#delete-title`.
  - The confirmation's sentence is `Le brouillon <number> sera supprimé et le bien pourra recevoir une autre offre.
    Définitif.` Its actions are `Retour` (`btn--outline`, href `/offers/{id}`) and the `Supprimer le brouillon`
    submit (`btn--danger`).
- **Classes:** reuse these as they are:
  - the section is `home-section mandate-close`;
  - the heading is `mandate-panel__title`;
  - the link box is `mandate-panel__actions mandate-close__buttons`;
  - the form is `form mandate-close__form`.

  There is no new component or variant (**DS-2**), and tokens only (**DS-1**).
- **DS-5:** port the approved pages. Name any other deviation in the PR.
- **DS-6, WEB-1:** the confirmation is a server-rendered `method="post"` form that works without JavaScript.
- **A11Y-1, A11Y-3:**
  - Headings stay in document order: `h1`, then the panel's `h2`, *Conditions de l'offre*, then the danger zone's
    `h2`.
  - The section and the form are `aria-labelledby="delete-title"`.
  - Every `aria-labelledby` resolves.
- **TDD-2, TDD-3, TDD-4:** this is a bug fix. The template tests change first, must fail, and assert the rendered DOM
  with `kotlin.test`.
- **KISS-1, YAGNI-1:**
  - No new model attribute, view field, fragment or script.
  - `.offer-ending__form` has no user after this change, so its rules leave `offers.css`.
- **SOC-4:** the offer page's spacing goes in `offers.css`. The danger zone's selector joins `home.css`'s existing
  `.mandate-close` rule.
- **DOC-3:** `modules/ndopify-partner-central/CLAUDE.md` and `src/main/html/v2/README.md` change in the same PR.

## Review Focus

1. **The confirmation hides the page.** Today `?delete=1` drops the panel and the sheet (`th:if="${!deleting}"` and
   `th:unless="${deleting}"`). Now both stay, and only the danger zone's sentence and link give way to the form. This
   is pinned by Task 2's `the deletion confirmation opens in the danger zone and keeps the page`.
2. **A danger link left in the panel.** *Supprimer* or any `btn--danger` must not stay next to *Modifier*. This is
   pinned by Task 2's `the draft panel says it in one sentence and keeps only Modifier`.
3. **`?delete=1` on an offer that can't be deleted.** There must be no section, no form and no disabled button. This
   is pinned by Task 2's `an offer that can't be deleted has no danger zone, even with delete=1`.
4. **The anchor.** The step-1 link must land on the section heading (`#delete-title`). That heading must exist in both
   steps, and exactly once. This is pinned by Task 2's danger zone and confirmation tests.
5. **#526 on the same lines.** #526 (Ready) renames *Documents annoncés* in the same `show.html` and
   `OfferTemplateTest`. Whichever lands second rebases and keeps both. Don't reintroduce the old heading or the
   draft's second paragraph. This is checked in Task 3, Step 3.

---

### Task 1: Align the standing prototype's offer page with the approved pages

**Files:**
- Modify `modules/ndopify-partner-central/src/main/html/v2/offer/show.html`:
  - The `[data-offer-ending]` section (around lines 224-242) becomes the danger zone: `class="home-section
    mandate-close"` and a visible `h2.mandate-panel__title` that names the action. Drop the `visually-hidden` h2.
  - One sentence and the step-1 button go in `.mandate-panel__actions.mandate-close__buttons`.
  - The form becomes `form mandate-close__form`, opened in place of the sentence and the button.
- Modify `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`, the offer page script:
  - The section heading reads `Supprimer le brouillon` on `DRAFT` and `Retirer l'offre` on an open offer.
  - The sentence is the approved one for each action.
  - Opening the form hides the sentence and the button, not the heading.
- Modify `modules/ndopify-partner-central/src/main/html/v2/assets/css/offers.css`:
  - Add the panel's `margin-top: var(--space-4)` after the property line.
  - Add the `.offer-sheet ~ .mandate-close` gap (`margin-top: var(--space-4); padding-top: 0; border-top: 0`). Use
    `~`, because the refusal section and the prototype controls sit between the sheet and the zone here.
  - Keep the `.offer-ending*` rules. The refusal section still uses them, and nothing in `src/main/html/` is deleted
    or "cleaned up" (`CLAUDE.md` › *Prototypes*).
- Modify `modules/ndopify-partner-central/src/main/html/v2/README.md`: add a #527 row after the #514 (and #526) row.

**Scope:** only the draft's panel sentence, the margin and the danger zone. The later states' one-sentence copy, and
the refusal relay staying in the panel, are ported by the stories that implement those states (#515 to #519) from the
approved `offer-a.html` / `offer-b.html`.

**Interfaces:**
- Consumes: the approved `docs/prd/001-offer-process/prototype/offer-a.html` (`draft`, `draft-delete`,
  `awaiting-buyer`, `withdraw-form`) and `assets/css/app.css`.
- Produces: the standing prototype that the production template mirrors.

- [ ] **Step 1:** Edit `show.html` and `offers.css` as listed above. The draft's panel text, read by
  `partner-central.js` for `DRAFT`, becomes `Ce brouillon n'est pas encore parti chez votre client.`
- [ ] **Step 2:** Edit `partner-central.js` so the danger zone's heading, sentence and form follow the action. The
  copy is the approved `offer-a.html`'s `draft` / `draft-delete` and `awaiting-buyer` / `withdraw-form`.
- [ ] **Step 3:** Open `v2/offer/show.html?id=8002` and `?id=8008` at 390 px and at 1440 px, then follow the danger
  link. Check:
  - the console has no error;
  - the zone is last and its heading stays when the form opens;
  - *Retour* brings the button back;
  - the page reads with JavaScript off.
- [ ] **Step 4:** Add the README row. In the `offer/show.html` / `offers.css` / `partner-central.js` (#527) row:
  - the panel sits a gap below the property line;
  - the draft's panel is one sentence and has only *Modifier*;
  - *Supprimer le brouillon* / *Retirer l'offre* move to the page's danger zone (DESIGN.md *Danger zone
    (placement)*), with the confirmation opening there.
- [ ] **Step 5:** Commit `docs(npc): move the offer page's danger actions to a danger zone in the standing prototype`
  (`Refs #527`).

### Task 2: The offer page — margin, one sentence, danger zone

**Files:**
- Modify `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html`:
  - Lines 68-84, the panel:
    - drop `th:if="${!deleting}"`;
    - one `<p>` with the exact copy;
    - `.mandate-panel__actions` keeps only `[data-offer-edit]`, under `th:if="${offer.editable}"`.
  - Lines 86-100: the current delete form moves into the danger zone.
  - Line 102, the sheet: drop `th:unless="${deleting}"`.
  - After the sheet (before `</th:block>`), add the danger zone, shown with `th:if="${offer.deletable}"`:
    - `<section class="home-section mandate-close" aria-labelledby="delete-title" data-offer-danger>`;
    - `<h2 class="mandate-panel__title" id="delete-title">`;
    - under `th:unless="${deleting}"`: the sentence `<p>`, and the `.mandate-panel__actions.mandate-close__buttons`
      div holding `<a class="btn btn--danger" data-offer-delete th:href="@{|/offers/${offer.id}?delete=1#delete-title|}">`;
    - under `th:if="${deleting}"`: `<form class="form mandate-close__form" method="post" novalidate
      data-offer-delete-form aria-labelledby="delete-title" th:action="@{/offers/{id}/delete(id=${offer.id})}">`,
      holding the confirmation sentence (number through `th:text`) and `.form__actions` (*Retour*, then the submit).
  - Update the template's header comment, which says « A draft has only "Modifier" and "Supprimer" »:
    - the panel has *Modifier*;
    - *Supprimer le brouillon* is the last section (DESIGN.md *Danger zone (placement)*);
    - `?delete=1` opens its confirmation in place.
- Modify `modules/ndopify-partner-central/src/main/assets/css/offers.css`:
  - add `.offer-meta + .mandate-panel { margin-top: var(--space-4); }`;
  - delete `.offer-ending__form` and `.offer-ending__form > * + *` (lines 165-174).
- Modify `modules/ndopify-partner-central/src/main/assets/css/home.css`, line 979: add `.offer-sheet + .mandate-close`
  to the existing `.home-section + .mandate-close` selector list. That rule is reused, not copied.
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`

**Interfaces:**
- Consumes: the existing model (`offer.editable`, `offer.deletable`, `offer.number`, `offer.id`, `offer.mandateId`,
  `deleting`). Nothing new.
- Produces: `[data-offer-danger]`, `#delete-title`, and `[data-offer-delete]` / `[data-offer-delete-form]` inside the
  danger zone. These are the test hooks.

- [ ] **Step 1: Change the tests first.** Base them on the class's `offer` fixture (8002, a `DRAFT`):
  - Rename `the draft shows its number, Brouillon, its property and only Modifier and Supprimer` to `the draft panel
    says it in one sentence and keeps only Modifier`. Keep its head, meta and back-link assertions. Replace the panel
    assertions with:
    ```kotlin
    val panel = page.selectFirst("[data-offer-panel]")!!
    assertEquals(listOf("Ce brouillon n'est pas encore parti chez votre client."), panel.select("p").map { plain(it) })
    assertEquals(listOf("Modifier"), panel.select(".mandate-panel__actions .btn").map { it.text() })
    assertNull(panel.selectFirst(".btn--danger"))
    assertNull(panel.selectFirst("[data-offer-delete]"))
    ```
  - New test `the danger zone is the last section, named by its action`:
    ```kotlin
    val zone = page.selectFirst("section[data-offer-danger]")!!
    assertTrue(zone.hasClass("mandate-close"))
    assertEquals("delete-title", zone.attr("aria-labelledby"))
    assertEquals("Supprimer le brouillon", zone.selectFirst("h2#delete-title")?.text())
    assertEquals("Le brouillon et ses conditions seront supprimés, sans retour possible.", plain(zone.selectFirst("p")))
    val link = zone.selectFirst(".mandate-close__buttons a[data-offer-delete]")!!
    assertEquals("/offers/8002?delete=1#delete-title", link.attr("href"))
    assertEquals("Supprimer le brouillon", link.text())
    assertTrue(link.hasClass("btn--danger"))
    assertTrue(zone.previousElementSibling()!!.hasAttr("data-offer-sheet"))
    assertNull(zone.nextElementSibling())
    assertNull(zone.selectFirst("form"))
    assertEquals(1, page.select("#delete-title").size)
    ```
  - Rename `the deletion confirmation is a server-rendered POST form with a danger submit` to `the deletion
    confirmation opens in the danger zone and keeps the page`. Render with `delete=1`, then:
    ```kotlin
    val zone = page.selectFirst("section[data-offer-danger]")!!
    assertEquals("Supprimer le brouillon", zone.selectFirst("h2#delete-title")?.text())
    assertNull(zone.selectFirst("[data-offer-delete]"))
    val form = zone.selectFirst("form[data-offer-delete-form]")!!
    // method "post", action "/offers/8002/delete", aria-labelledby "delete-title"
    assertTrue(plain(form)!!.contains("Le brouillon OFF-2026-000042 sera supprimé et le bien pourra recevoir une autre offre. Définitif."))
    // "Retour" is a.btn--outline -> "/offers/8002"; the submit is "Supprimer le brouillon", btn--danger
    assertNotNull(page.selectFirst("[data-offer-panel] [data-offer-edit]"))
    assertNotNull(page.selectFirst("[data-offer-sheet]"))
    assertEquals(1, page.select("#delete-title").size)
    ```
    It drops the old `assertNull` on the panel and the sheet.
  - New test `an offer that can't be deleted has no danger zone, even with delete=1`. Use
    `doReturn(offer.copy(status = OfferStatus.UNKNOWN)).whenever(offerClient).get(8002)`. For both `get("/offers/8002")`
    and `.param("delete", "1")`, assert:
    - `assertNull(page.selectFirst("[data-offer-danger]"))`
    - `assertNull(page.selectFirst("form[data-offer-delete-form]"))`
    - `assertTrue(page.select(".btn--danger").isEmpty())`
- [ ] **Step 2: Run the tests.** `cd modules/ndopify-partner-central && mvn test -Dtest=OfferTemplateTest`.
  Expected: FAIL. The panel has two paragraphs and *Supprimer*, there is no `[data-offer-danger]`, and the panel and
  sheet are absent with `delete=1`.
- [ ] **Step 3:** Make the `show.html`, `offers.css` and `home.css` edits listed in *Files*.
- [ ] **Step 4: Run the tests again.** `mvn test -Dtest='Offer*Test'`. Expected: PASS. `OfferControllerTest`'s `delete
  confirmation is rendered on delete 1` and `delete posts and returns to the mandate` pass unchanged.
- [ ] **Step 5:** Commit `fix(npc): space the offer panel, say it in one sentence and move Supprimer to a danger zone`
  (`Refs #527`).

### Task 3: Documentation and verification

**Files:**
- Modify `modules/ndopify-partner-central/CLAUDE.md`, the offer bullet around line 508. Change « and only *Modifier* /
  *Supprimer* (sending is a later story); the deletion is a server-rendered POST confirmation… » to say:
  - the panel says the state in one sentence and has *Modifier*;
  - *Supprimer le brouillon* is the page's last section (DESIGN.md *Danger zone (placement)*, reusing `home.css`'s
    `.mandate-close`);
  - `?delete=1` opens the POST confirmation there.

  Don't restate `DESIGN.md`.

- [ ] **Step 1:** Make the `CLAUDE.md` edit (DOC-3).
- [ ] **Step 2:** `cd modules/ndopify-partner-central && mvn verify`. Expected: BUILD SUCCESS, with ktlint, the tests,
  the page-script tests and the coverage gate all passing.
- [ ] **Step 3:** Run `grep -n -E "offer-ending|Le bien ne change pas|Supprimer ce brouillon|Documents annoncés" src/main/resources/templates/offer/show.html src/main/assets/css/offers.css`.
  Expected: no match. (*Documents annoncés* goes with #526. If #526 hasn't landed yet, that one match is expected.)
- [ ] **Step 4:** Run the app (`mvn spring-boot:run`, port 8081) against a local server and open a draft at 390 px,
  with JavaScript on and off. Check:
  - there is a gap below the property line;
  - the panel has one sentence and *Modifier*;
  - the danger zone is last, and *Supprimer le brouillon* lands on its heading;
  - *Retour* closes the confirmation;
  - posting deletes the draft and returns to the mandate with the flash.
- [ ] **Step 5:** In the PR description:
  - name the approved prototype paths and state *no deviation*;
  - cite `DESIGN.md` › *Destructive actions* › *Danger zone (placement)*;
  - include the web and coding definition-of-done checklists.
