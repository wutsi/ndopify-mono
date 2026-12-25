# #893 One CTA on the Espace agent home's requested visit card: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#893](https://github.com/wutsi/ndopify-mono/issues/893) (`UI: yes`)
**Base:** 9841fb42a1400d908d04d19bbbd451b02795184f
**Builds on:** none
**Prototype (approved):** [`.bir/stories/893/prototype/`](../stories/893/prototype/index.html)

**Goal:** On the Espace agent home, a requested Visit card shows one CTA at a time: while its form is open the card's own button is hidden, and the form's only submit reads *Confirmer la visite*. *Retour* closes the form and brings the card's button back. The mandate page's match card keeps #857's controls.

**Architecture:** Partner Central only. The shared `fragments/visit-schedule.html` takes two more parameters: `hide` (the home card hides its button when open; the mandate card keeps its visible disabled button) and `submitLabel` (*Confirmer la visite* on the home card, *Confirmer* on the mandate card). `visit-schedule.js` hides the home card's button while its form is open, identified by the `data-visit-schedule-hide` attribute, and shows it again on *Retour*; the mandate card keeps its `aria-disabled` flow. One `home.css` rule collapses the empty actions row while the button is hidden.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain JavaScript and CSS, jsoup; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`; `node:test` with jsdom for the page scripts.

**Spec:** the story body of #893 (AC1–AC5, *Assumptions*) and the approved prototype `.bir/stories/893/prototype/`. It stands on the default branch after #886 and #887 merged: #886's visit-fee-free `home.css` and page scripts, and #887's visit-page danger zone, its `assets/css/visit.css` comment and its `visit-confirm` page-script fixture. None of them touches the home requested card; keep every one of them as the default branch has them.

Paths below are relative to `modules/ndopify-partner-central/` unless noted; `ui/` is `src/main/kotlin/com/wutsi/ndopify/npc/ui/`, `templates/` is `src/main/resources/templates/`, and tests mirror `ui/`.

## File Structure

| File | Change |
| --- | --- |
| `templates/fragments/visit-schedule.html` | `button` fragment gains `hide` (hidden while open, no `role`/`aria-disabled`, `data-visit-schedule-hide`); `form` fragment gains `submitLabel`; header comment |
| `templates/fragments/visit-card.html` | Home requested card passes `hide = true` and `submitLabel = 'Confirmer la visite'` |
| `templates/fragments/visit-detail.html` | Mandate card passes `hide = false` and `submitLabel = 'Confirmer'`; rendered output unchanged |
| `templates/index.html` | Header comment: the home card's button is hidden while its form is open, submit *Confirmer la visite* |
| `src/main/assets/css/home.css` | One rule: `.visit-card__actions:has(> [hidden]) { display: none; }` |
| `src/main/assets/js/visit-schedule.js` | Home card hides its button while the form is open and shows it again on *Retour*; mandate card unchanged; header comment |
| `src/test/kotlin/.../ui/home/HomeTemplateTest.kt` | AC1, AC2, AC3, AC4 tests: open card hides its button and submit reads *Confirmer la visite*; closed card; *Déplacer la visite* card; *Retour* link |
| `src/test/kotlin/.../ui/mandate/MandateTemplateTest.kt` | AC5 test: the mandate card keeps its visible disabled button and *Confirmer* submit |
| `src/test/js/page-scripts.test.mjs` | Home visit test: open hides the button, *Retour* shows it and focuses it, the submit goes busy; mandate test unchanged |
| `docs/prototype/partner-central/v2/index.html`, `assets/js/visit.js`, `assets/css/home.css`, `README.md` | Standing prototype: fold only #893's delta, keeping #887's danger-zone visit page, `assets/css/visit.css` comment and `README.md` row |

## Global Constraints

- **SOC-1, SOC-4, KISS-1, KISS-5, YAGNI-1, API-3.** Partner Central only. No server, DTO, endpoint, configuration or e-mail change. No new page, component or variant.
- **DRY-1.** The requested visit's button and form keep one home, `visit-schedule.html`, used by both cards; the in-place script keeps one home, `visit-schedule.js`, used by both pages; `VisitCards` keeps deciding the button's label and prefill; the submit label is passed from each card's call site.
- **DS-1, DS-2, DS-5.** Port the approved prototype; do not redesign it. The one added rule is the prototype's `.visit-card__actions:has(> [hidden]) { display: none; }`; no new token, variant or component.
- **WEB-1, WEB-2, WEB-3, WEB-5.** Opening, closing, confirming and every outcome work without JavaScript (`GET /?visit=<id>` renders the button hidden and the form open, *Retour* is a link); the script only does the same in place. French copy; dates use the tenant's format.
- **A11Y-1, A11Y-2, A11Y-3, A11Y-6.** The hidden button is out of the accessibility tree (`hidden` attribute, never opacity); the form's submit keeps its visually hidden suffix naming the card; opening focuses the day, *Retour* shows the button before focusing it; targets stay 44 px.
- **SEC-1, SEC-2, TEN-2.** No new endpoint or data. The form posts the existing `POST /visits/{id}/schedule`; `from=home` stays a fixed server-side destination; the `?visit=` `Long` parsing and the visit read are unchanged.
- **TDD-1, TDD-2, TDD-4, TDD-8.** Failing test first; each criterion has a test named after its `AC<n>` label; the regression test fails on the two CTAs before the fix.
- **DOC-2, DOC-3.** Update the KDoc and template/script comments whose rule changes; no comment restates the code.
- **Exact copy:** *Confirmer la visite*, *Déplacer la visite*, *Confirmer*, *Retour*, *Envoi…*.
- **Do not change:** #857's mandate card behaviour, the visit page, #862's schedule-page origin links and redirects, `HomeController`, the outcomes, the form's fields and prefill, the card's other contents.

## Review Focus

- **Home-only behaviour across the shared fragment and script.** The mandate card passes `hide = false` and `submitLabel = 'Confirmer'`; its rendered markup (`aria-disabled="true"`, `role="link"`, no `href` when open; *Confirmer*) and its script flow stay as #857 leaves them, so `MandateTemplateTest`'s `AC1 AC8` and `AC7 AC11` tests and the `mandate-visit` page-script test stay green.
- **Both labels on the home card.** A *Déplacer la visite* card hides its button when the form opens and the open form's only submit reads *Confirmer la visite*; *Retour* restores the card's own label.
- **No JavaScript.** `GET /?visit=<id>` renders the home button `hidden` with no `href`, `role` or `aria-disabled`, the form open with submit *Confirmer la visite*, and *Retour* pointing at `/#visit-{id}-title`.
- **The script's two modes.** Home: open sets `button.hidden = true`; *Retour* sets `button.hidden = false`, restores `href` from `data-open-url` and focuses the button. Mandate: unchanged `aria-disabled` flow. The mode comes from the button's `data-visit-schedule-hide` attribute, never from a page or card class.
- **CSS collapse.** `.visit-card__actions:has(> [hidden]) { display: none; }` collapses the empty action row on a phone; without it the gap between the card body and the open form is 16 px instead of 8 px. It matches the approved prototype exactly.
- **Comments.** `visit-schedule.html`'s header says the open button keeps its link role and `aria-disabled` — now true only on the mandate card; `index.html`'s and `visit-schedule.js`'s headers likewise.
- **Standing prototype.** Fold only #893's delta into `docs/prototype/partner-central/v2/`; keep #857's, #862's, #860's and #887's deltas and the baseline's own fixtures (the story prototype's 24 Dec 2026 snapshots are review snapshots, not a change to the standing prototype). Never copy a story-prototype file wholesale over v2: the story prototype predates #887, so its `visit.html`, `assets/css/visit.css` and `initVisit` script would revert #887's danger zone; keep v2's copies.
- **Hand-edited input.** An unknown, malformed or missing `?visit=` still opens no form and shows the card's button.

---

### Task 1: The template and stylesheet — the home card's one CTA

**Files:** Modify `templates/fragments/visit-schedule.html`, `templates/fragments/visit-card.html`, `templates/fragments/visit-detail.html`, `templates/index.html`, `src/main/assets/css/home.css`. Test: `HomeTemplateTest`, `MandateTemplateTest`.

- [ ] **Step 1: Failing tests.** In `HomeTemplateTest`:

  Rename `AC1 AC6 AC7 - the requested card opens its prefilled form without JavaScript` to `AC1 AC2 AC4 AC7 - the requested card opens its prefilled form without JavaScript`, and replace its button block with:

  ```kotlin
  val button = card.selectFirst("[data-visit-schedule]")!!
  assertEquals("Confirmer la visite", button.ownText().trim())
  assertTrue(button.hasClass("btn--secondary"))
  assertTrue(button.hasAttr("hidden"))
  assertFalse(button.hasAttr("href"))
  assertFalse(button.hasAttr("role"))
  assertFalse(button.hasAttr("aria-disabled"))
  assertEquals("true", button.attr("data-visit-schedule-hide"))
  ```

  and replace its last line (`assertEquals("Confirmer", form.selectFirst("button[type=submit]")?.ownText()?.trim())`) with:

  ```kotlin
  assertEquals("Confirmer la visite", form.selectFirst("button[type=submit]")?.ownText()?.trim())
  ```

  Rename `AC6 - a closed requested card has one button and no old picker` to `AC1 AC2 - a closed requested card has one button and no old picker`, and replace its body between the `val card = …` and `ScriptFixtures.write("home-visit", page)` lines with:

  ```kotlin
  val button = card.selectFirst("[data-visit-schedule]")!!
  assertEquals("Confirmer la visite", button.ownText().trim())
  assertFalse(button.hasAttr("hidden"))
  assertEquals("/?visit=7001#visit-7001-title", button.attr("href"))
  assertEquals(1, card.select("[data-visit-schedule]").size)
  assertNull(card.selectFirst("details"))
  assertTrue(card.selectFirst("[data-visit-schedule-form]")!!.hasAttr("hidden"))
  assertNull(card.selectFirst("select[name=date]"))
  assertEquals(
      "Confirmer la visite",
      card.selectFirst("[data-visit-schedule-form] button[type=submit]")?.ownText()?.trim(),
  )
  ```

  In `AC3 - a slot that can no longer be booked reads Deplacer la visite and keeps the requested hour`, add after the `assertTrue(button.text().startsWith("Déplacer la visite"))` line:

  ```kotlin
  assertTrue(button.hasAttr("hidden"))
  ```

  and after the `select[name=time]` assertion:

  ```kotlin
  assertEquals("Confirmer la visite", form.selectFirst("button[type=submit]")?.ownText()?.trim())
  ```

  In `an unknown or malformed visit parameter opens no form`, add inside the loop:

  ```kotlin
  assertFalse(page.selectFirst("[data-visit-schedule]")!!.hasAttr("hidden"))
  ```

  In `MandateTemplateTest`, add:

  ```kotlin
  @Test
  fun `AC5 - the mandate card keeps its visible disabled button and Confirmer submit`() {
      doReturn(VisitFixtures.NOW).whenever(clock).millis()
      withVisits(VisitFixtures.summary(VisitFixtures.requested().copy(mandateId = 201, matchId = 9001)))
      doReturn(APPROVED).whenever(mandateClient).get(201)

      val card = render(get("/mandates/201").param("visit", "7001")).selectFirst("[data-match-id=9001]")!!
      val button = card.selectFirst("[data-visit-schedule]")!!
      assertFalse(button.hasAttr("hidden"))
      assertEquals("true", button.attr("aria-disabled"))
      assertFalse(button.hasAttr("href"))
      assertEquals(
          "Confirmer",
          card.selectFirst("[data-visit-schedule-form] button[type=submit]")?.ownText()?.trim(),
      )
  }
  ```

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='HomeTemplateTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (repository root). Expected: the new home assertions FAIL on the old button and submit label; the mandate test PASSES.

- [ ] **Step 3: Implement.** In `templates/fragments/visit-schedule.html`, change the two fragment signatures and their markup:

  ```html
  <a th:fragment="button(v, label, openUrl, open, ctaClass, hide)"
     class="btn btn--secondary btn--compact" th:classappend="${ctaClass}"
     th:attr="href=${open ? null : openUrl},data-open-url=${openUrl},role=${open and !hide ? 'link' : null},aria-disabled=${open and !hide ? 'true' : null},hidden=${open and hide ? 'hidden' : null},data-visit-schedule-hide=${hide ? 'true' : null}"
     data-visit-schedule><th:block
          th:text="${v.requestedSlotValid ? 'Confirmer la visite' : 'Déplacer la visite'}">Confirmer la visite</th:block><span
          class="visually-hidden" th:text="| — ${label} — ${v.whenLabel}|"></span></a>

  <form th:fragment="form(v, label, from, pageUrl, anchor, open, formClass, submitLabel)" method="post"
        th:class="${formClass}" th:action="${v.scheduleUrl}" novalidate
        data-visit-schedule-form th:attr="hidden=${open ? null : 'hidden'}">
      <!--/* the hidden fields, the visit-slot date and time fields unchanged */-->
      <div class="form__actions">
          <a class="btn btn--outline" th:href="|${pageUrl}#${anchor}|" data-visit-schedule-back>Retour<span
                  class="visually-hidden" th:text="| — ${label}|"></span></a>
          <button type="submit" class="btn btn--primary"><th:block th:text="${submitLabel}">Confirmer la visite</th:block><span
                  class="visually-hidden" th:text="| — ${label}|"></span></button>
      </div>
  </form>
  ```

  Update the header comment: on the home card (`hide`) the open button is hidden instead of disabled and the submit reads the card's label; on the mandate card the button keeps its link role and `aria-disabled` and the submit reads *Confirmer*.

  In `templates/fragments/visit-card.html`, pass the home card's two parameters:

  ```html
  <th:block th:replace="~{fragments/visit-schedule :: button(${v}, ${v.customerName}, ${openUrl}, ${open}, null, true)}"></th:block>
  ```
  ```html
  <th:block th:replace="~{fragments/visit-schedule :: form(${v}, ${v.customerName}, 'home', '/', |visit-${v.id}-title|, ${open}, 'visit-card__form', 'Confirmer la visite')}"></th:block>
  ```

  In `templates/fragments/visit-detail.html`, pass the mandate card's unchanged output:

  ```html
  <th:block th:replace="~{fragments/visit-schedule :: button(${v}, ${label}, ${openUrl}, ${open}, 'match-fragment__cta', false)}"></th:block>
  ```
  ```html
  <th:block th:replace="~{fragments/visit-schedule :: form(${v}, ${label}, 'mandate', ${pageUrl}, ${anchor}, ${open}, 'match-fragment__form', 'Confirmer')}"></th:block>
  ```

  In `templates/index.html`, update the header comment's sentence about the requested visit's card: while its form is open the card's button is hidden and the form's submit reads *Confirmer la visite*.

  In `src/main/assets/css/home.css`, add right after the `.visit-card__actions` rule:

  ```css
  /* A hidden card button collapses its actions row, so the open form keeps the card's 8px gap on a phone. */
  .visit-card__actions:has(> [hidden]) {
      display: none;
  }
  ```

- [ ] **Step 4: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='HomeTemplateTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: PASS, including #857's mandate tests unchanged. Commit `fix(npc): hide the home card's visit button while its form is open`.

### Task 2: The script — hide and restore the home card's button

**Files:** Modify `src/main/assets/js/visit-schedule.js`. Test: `src/test/js/page-scripts.test.mjs`.

- [ ] **Step 1: Failing test.** In `page-scripts.test.mjs`, replace the `AC1 AC6 - home visit: …` test with:

  ```js
  test("AC1 AC2 - home visit: the button hides while its form is open, Retour shows it and the submit goes busy", async () => {
      const page = await load("home-visit");
      assert.deepEqual(page.errors, []);
      const card = page.document.querySelector("[data-visit-card]");
      const button = card.querySelector("[data-visit-schedule]");
      const form = card.querySelector("[data-visit-schedule-form]");
      const date = form.querySelector("input[name=date]");
      assert.equal(form.hidden, true);
      assert.equal(button.hidden, false);

      button.dispatchEvent(new page.window.MouseEvent("click", { bubbles: true, cancelable: true }));
      assert.equal(form.hidden, false);
      assert.equal(button.hidden, true);
      assert.equal(button.hasAttribute("aria-disabled"), false);
      assert.equal(page.document.activeElement, date);

      date.value = "2026-11-09";
      card.querySelector("[data-visit-schedule-back]").dispatchEvent(
          new page.window.MouseEvent("click", { bubbles: true, cancelable: true })
      );
      assert.equal(form.hidden, true);
      assert.equal(date.value, "2026-11-07");
      assert.equal(button.hidden, false);
      assert.equal(button.getAttribute("href"), "/?visit=7001#visit-7001-title");
      assert.equal(page.document.activeElement, button);

      button.dispatchEvent(new page.window.MouseEvent("click", { bubbles: true, cancelable: true }));
      assert.equal(button.hidden, true);
      form.dispatchEvent(new page.window.Event("submit", { bubbles: true, cancelable: true }));
      assert.equal(form.querySelector('[type="submit"]').getAttribute("aria-disabled"), "true");
  });
  ```

  Leave the `AC1 AC7 - mandate page: …` test and every fixture unchanged: it stays green. Leave #887's `visit-confirm` fixture and its `AC3 - the visit danger zone opens its confirmation in place and Retour restores the link` test unchanged too: they stay green.

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='HomeTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`,
  then `mvn -pl modules/ndopify-partner-central -am test` (which runs the page-script tests). Expected: the new home test FAILS (`button.hidden` stays false after the click).

- [ ] **Step 3: Implement.** In `src/main/assets/js/visit-schedule.js`, read the home mode once per form:

  ```js
  $all("[data-visit-schedule-form]").forEach(function (form) {
      var button = $("[data-visit-schedule]", form.parentElement);
      if (!button) return;
      var hide = button.hasAttribute("data-visit-schedule-hide");

      button.addEventListener("click", function (event) {
          event.preventDefault();
          if (!hide && button.getAttribute("aria-disabled") === "true") return;
          if (hide) {
              button.hidden = true;
          } else {
              button.removeAttribute("href");
              button.setAttribute("role", "link");
              button.setAttribute("aria-disabled", "true");
          }
          form.hidden = false;
          var day = $('input[name="date"]', form);
          if (day) day.focus();
      });

      $all("[data-visit-schedule-back]", form).forEach(function (back) {
          back.addEventListener("click", function (event) {
              event.preventDefault();
              form.reset();
              form.hidden = true;
              button.setAttribute("href", button.getAttribute("data-open-url"));
              if (hide) {
                  button.hidden = false;
              } else {
                  button.removeAttribute("role");
                  button.removeAttribute("aria-disabled");
              }
              button.focus();
          });
      });

      window.NdUtil.guardSubmit(form, "Envoi…");
  });
  ```

  Update the header comment: the home card hides its button while the form is open (`data-visit-schedule-hide`) and *Retour* shows it again; the mandate card keeps the button visible and `aria-disabled`.

- [ ] **Step 4: Run** both commands from Step 2, then `mvn -pl modules/ndopify-partner-central -am verify`. Expected: PASS (ktlint, tests, page scripts, coverage gate). Commit `fix(npc): show the home visit card's one CTA`.

### Task 3: The standing prototype and the full check

**Files:** Modify, in `docs/prototype/partner-central/v2/`: `index.html`, `assets/js/visit.js`, `assets/css/home.css`, `README.md`.

- [ ] **Step 1: Fold only #893's delta into the standing prototype**, touching nothing else there. The approved story prototype in `.bir/stories/893/prototype/` is a copy of v2 as it was before #887, with this delta and refreshed 24 Dec 2026 review fixtures; fold only the delta and keep v2's own fixtures and #857's, #862's, #860's and #887's deltas. Never copy `visit.html`, `assets/css/visit.css` or any `initVisit` code from the story prototype: #887's danger zone, its `assets/css/visit.css` comment and its `README.md` row are already in v2 and stay as they are.
  - `index.html`: the two static requested cards' and the card template's submit text becomes *Confirmer la visite*; the section comment's "*Retour* and *Confirmer*" becomes "*Retour* and *Confirmer la visite*". Keep the fixture dates and every other line.
  - `assets/js/visit.js`: in `renderHomeVisits`'s `card()`: `confirmButton.textContent = "Confirmer la visite"`; the button's click sets `scheduleButton.hidden = true` instead of the `aria-disabled`/`role` lines; the *Retour* click sets `scheduleButton.hidden = false`, restores its `href` from `data-open-url` and focuses it; the `?visit=<id>` open path sets `scheduleButton.hidden = true`. Drop the `#860` comment above `var actions` (`// #860: one action button …`), as the story prototype does; keep every other comment. Leave `initVisit` (including #887's `[data-visit-cancel-*]` lines and `openCloseFromQuery`) and `partner-central.js`'s `fillVisit` (the mandate match card) untouched.
  - `assets/css/home.css`: add `.visit-card__actions:has(> [hidden]) { display: none; }` after the `.visit-card__actions` rule, exactly as in the story prototype.
  - `README.md`: add one row at the end of the change table, after the #887 row — `| index.html, assets/js/visit.js, assets/css/home.css, README.md (#893) | … |` — describing the one-CTA home card (button hidden while the form is open, submit *Confirmer la visite*, *Retour* restores the button; mandate card and visit page unchanged), and a short `## To review #893` section after the #860 section, before `## Out of scope, never promised here`, naming `index.html?visit=7001`, `index.html?visit=7002`, `index.html?visit=7019` and the unchanged `mandate.html?id=204&visit=7001`. Keep the #860 and #887 rows, the #860 section and the updated 7004 origin row as they are.
- [ ] **Step 2: Check in a browser** at 390 and 1440 px that a requested card on `index.html` opens, hides its button, shows *Retour* and the submit *Confirmer la visite*, closes on *Retour* and restores the button and its focus; `index.html?visit=7001` and `?visit=7002` show the open form without a card button; `mandate.html?id=204&visit=7001` still shows the visible disabled button and *Confirmer*; `visit.html?id=7004` still shows #887's danger-zone « Annuler la visite » link and `visit.html?id=7004&close=cancel` its confirmation; the render matches `.bir/stories/893/prototype/`.
- [ ] **Step 3: Run** `mvn -pl modules/ndopify-partner-central -am verify`. Expected: `BUILD SUCCESS`. Commit `docs(prototype): show the home visit card's single CTA`.

## QA

```yaml
- ac: AC1
  type: manual
  title: Confirm the requested slot from the home card
  as: busy-agent
  start: "partner-central: /"
  steps:
    - As a Customer of one of your mandates, open the link of a proposal e-mail, accept the property and request an on-site visit for the day after tomorrow at 10h30
    - As the Agent, open the Espace agent home and find the requested visit card under "Visites" > "À confirmer"
    - On desktop, check the card is two columns with "Confirmer la visite" on the right; on a phone, check it is two rows with the button below on the right
    - Click "Confirmer la visite"
    - Without changing the day or the time, click the form's "Confirmer la visite"
  expect:
    - A form opens in the card with the requested day in a date field and 10h30 chosen, while the card's "Confirmer la visite" button is hidden
    - The form's only submit reads "Confirmer la visite", with "Retour" beside it
    - The page stays on the Espace agent home at "Visites"
    - The message "Visite confirmée" names the Customer, the date with its year, and 10:30
    - The card shows "Confirmée" and has no button
  prototype: .bir/stories/893/prototype/partner-central/home-visit-7001-open.html
  note: was #860 AC1. Each run needs a new visit request, on a property without an open visit. The prototype index is .bir/stories/893/prototype/index.html.
- ac: AC2
  type: covered
  title: Retour closes the form and restores the card's button
  note: HomeTemplateTest pins the Retour link back to the card; the home page-script test presses Retour after changing the day and checks the button is shown again with its link and focus.
- ac: AC3
  type: covered
  title: The Déplacer la visite card shows the same single CTA
  note: HomeTemplateTest pins the hidden button, the submit label and the prefill on a gone-slot card; the script hides the button whatever its label.
- ac: AC4
  type: covered
  title: Works without JavaScript
  note: HomeTemplateTest renders /?visit=7001 with the button hidden, the form open and the submit Confirmer la visite, without any script.
- ac: AC5
  type: covered
  title: The mandate card and the other pages stay as they are
  note: MandateTemplateTest pins the mandate card's visible disabled button and Confirmer submit; the mandate page-script test and #860's outcome tests stay green.
```
