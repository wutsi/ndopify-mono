# Move cancelling a visit to the danger zone on the visit page — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#887](https://github.com/wutsi/ndopify-mono/issues/887) (`UI: yes`)
**Base:** 6f74afce9286c7bb2e4759012b65a2c02c89e97f
**Builds on:** #886 ([886 — the hide-visit-fee plan](886-npc-web-hide-the-visit-fee-from-the-agent-and-public-pages.md))
**Prototype (approved):** [`.bir/stories/887/prototype/`](../stories/887/prototype/index.html)

**Goal:** On a CONFIRMED or WINDOW Visit page in Partner Central, cancelling leaves the action panel for a last-section
danger zone headed « Annuler la visite ». The zone has one sentence, a `btn--danger` link and its confirmation under
the kept heading (no duplicate title); its optional reason, Retour and submit keep working with and without
JavaScript, and keep the `back` origin. The WINDOW problem chooser keeps only the no-show declaration and appears
only once a no-show can be declared. « Refuser la demande » stays in the REQUESTED panel. No REQUESTED, CHECKED_IN,
COMPLETED, CANCELLED, EXPIRED or NO_SHOW Visit shows a danger zone. The design rule, the standing prototype and its
README move with the page. No server, DTO, demo, e-mail or other page changes.

**Architecture:** Partner Central only. `templates/visit.html` loses the CONFIRMED cancel block and the WINDOW cancel
choice and form; it gains the danger zone as the Visit wrapper's last section, rendered only for CONFIRMED and WINDOW
while `p.canCancel`. `assets/js/visit.js` keeps the in-place enhancement: it hides/shows the zone's lead sentence
with its link and confirmation, and focuses the reason. `VisitController.closeFor` ignores `?close=problem` before the
no-show threshold. `docs/references/design/patterns.md` and the standing prototype `docs/prototype/partner-central/v2/`
(`visit.html`, `assets/js/visit.js`, `README.md`) receive the story's delta. The approved prototype record is
`.bir/stories/887/prototype/`; read it there for reference and never edit it.

**Tech Stack:** Kotlin, Spring Boot 4, Thymeleaf 3, plain HTML/CSS/JS; `kotlin.test`, `mockito-kotlin`, standalone
`MockMvc`, jsoup; `node:test` with jsdom for Partner Central page scripts; Maven.

**Spec:** the story body of #887 (AC1–AC8, *Dependencies*, *Risks*, *Assumptions*, *Out of scope*) and the approved
prototype `.bir/stories/887/prototype/`.

**#886 overlap:** #886 is groomed before this story and removes the Visit fee line from `templates/visit.html`, the
`.visit-fee` rules from `visit.css` and three fee tests from `VisitTemplateTest.kt`. This plan assumes #886 merged
first: do not restore the fee line, and do not touch those removed tests. The snippets below do not depend on any fee
markup. `docs/prototype/` is untouched by #886, so the standing-prototype step here is unaffected by it.

Paths below are relative to the repository root unless a task says otherwise. `npc/` is
`modules/ndopify-partner-central/src/`; `main/` and `test/` sit under it.

## File Structure

| File | Change |
| --- | --- |
| `npc/main/resources/templates/visit.html` | Remove the CONFIRMED `.visit-close` cancel block and the WINDOW cancel choice/form; gate the WINDOW `.visit-close` no-show block on `p.canNoShow`; add the last-section danger zone (`#cancel-title`) for CONFIRMED and WINDOW; comments |
| `npc/main/assets/css/visit.css` | Comment only: the in-panel closure actions are refuse and no-show; cancel lives in `.section.mandate-close` |
| `npc/main/assets/js/visit.js` | Add `data-close-lead` hiding/showing alongside the buttons on open/close; existing in-place opener reused |
| `npc/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitController.kt` | `closeFor`: `CLOSE_PROBLEM` only while `page.canNoShow` |
| `npc/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitTemplateTest.kt` | AC1–AC6 template tests; danger-zone helper; `visit-confirm` script fixture |
| `npc/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitControllerTest.kt` | AC4/AC6 guards: `close=cancel` on CONFIRMED; `close=problem` before the no-show ignored |
| `npc/test/js/page-scripts.test.mjs` | `visit-confirm` fixture in `ALL_FIXTURES` and the AC3 in-place open/Retour test |
| `docs/references/design/patterns.md` | AC7: « Annuler la visite » leaves the visit-panel exception; « Refuser la demande » and « Déclarer l'absence » stay |
| `docs/prototype/partner-central/v2/visit.html`, `assets/js/visit.js`, `README.md` | AC7: same danger zone on CONFIRMED and WINDOW; problem chooser only no-show from the threshold; change row and origin row |
| `.bir/stories/887/prototype/` | Approved record only: read with `git show origin/bir:<path>`; never edited |

## Global Constraints

- **SOC-1, SOC-4, KISS-1, YAGNI-1, YAGNI-2, YAGNI-4.** Partner Central's Visit page only: no `ndopify-server`,
  `ndopify-dto`, demo, endpoint, DTO, error code, migration, e-mail or other page change. No new component, variant,
  token or CSS value: reuse the existing danger-zone pattern (`.section.mandate-close`, `.mandate-panel__title`,
  `.mandate-panel__actions`, `.mandate-close__buttons`, `.mandate-close__form`, `form.alert--warning`, `.form__actions`,
  `.btn--danger`, `.btn--outline`). Dead panel-cancel markup and its selectors leave with the move.
- **DRY-1, KISS-5, DS-2, DS-5.** Port the approved prototype's delta; do not redesign it. One danger-zone heading
  (`#cancel-title`) names the section and the confirmation form (`aria-labelledby="cancel-title"`), and the
  confirmation carries no `.alert__title`. The reused sentence « La visite sera annulée ; le client est prévenu par
  e-mail. » has one home per visible block (the lead and the confirmation, only one shown at a time).
- **TDD-1, TDD-2, TDD-3, TDD-8.** Failing test first; each criterion AC1–AC6 has a test named `AC<n> - <intent>` at
  its level; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`, jsoup and the page-scripts fixture conventions.
- **WEB-1, WEB-2, WEB-3, WEB-5.** The page stays server-rendered and works without JavaScript: `?close=cancel`
  renders the confirmation in the danger zone in place of the link. JavaScript only enhances it in place. UI copy
  stays French; code, comments, logs and docs stay English.
- **A11Y-1, A11Y-2, A11Y-3, A11Y-4, A11Y-6.** The section is `aria-labelledby="cancel-title"`; the link and form
  share the kept heading, and the form has no second title. The link carries `aria-controls="visit-cancel-form"` and
  `aria-expanded`; focus moves to the reason when the confirmation opens and returns to the link on Retour. The
  danger link keeps `btn--danger`'s token contrast and the existing 44 px target.
- **DOC-2, DOC-3.** Update the template header comment, the template CSS/JS comments and `docs/prototype/partner-central/v2/README.md`
  so no comment or note still names the removed panel cancel; no comment restates the code. No `AGENTS.md`,
  `GLOSSARY.md`, `PRODUCT.md` or other `docs/references/design/` edit.
- **Exact French copy kept:** « Annuler la visite » (heading, link and submit); « La visite sera annulée ; le client
  est prévenu par e-mail. » (lead and confirmation consequence); « Raison (facultatif, envoyée au client) »;
  « Retour »; « Un problème avec cette visite ? »; « Déclarer l'absence »; « Refuser la demande ». The no-show choice
  labels stay « Le client est absent ou ne répond pas » (on-site) and « Le client ne répond pas » (video). Never
  « Je ne peux pas assurer cette visite » or « Annuler la visite… ».
- **Do not change:** the public site, the Visit page's other panels and actions, the POST `/visits/{id}/cancel`
  contract, the `?close` route names, the no-show flow, the `back` origin validation, the request-refusal flow.
  Only `docs/references/design/patterns.md`'s exception sentence changes under `docs/references/design/`.

## Review Focus

- **The danger zone's condition and position.** It renders only when `p.canCancel` and the panel is `CONFIRMED` or
  `WINDOW`; it is the last child of `.visit`, after all state panels. REQUESTED (refusal stays in its panel),
  CHECKED_IN, COMPLETED, CANCELLED, EXPIRED, NO_SHOW and the locked view render none.
- **One heading, one visible sentence.** `h2#cancel-title` is the only heading in the section; the form carries
  `aria-labelledby="cancel-title"` and no `h2`/`.alert__title`. With JavaScript the lead `[data-close-lead]` hides
  when the form opens and returns on Retour; without JavaScript the server hides the lead and buttons on
  `?close=cancel`. The reason id is one unique `visit-cancel-reason`.
- **The WINDOW panel has no cancel left.** No « Je ne peux pas assurer cette visite », no `window-cancel-form`, no
  `confirmed-cancel-form`, no `close-title-cancel`; the no-show `.visit-close` block is gated on `p.canNoShow`, so
  before the threshold neither the chooser nor its toggle renders and `?close=problem` is ignored by `closeFor`.
- **Origin on every zone URL.** Link `/visits/{id}?close=cancel{backQuery}#cancel-title`, form action
  `/visits/{id}/cancel{pageQuery}`, Retour `/visits/{id}{pageQuery}`; `back` stays validated by `OriginRules`.
- **Old selectors are gone.** After the change, `git grep -n "close-title-cancel\|confirmed-cancel\|window-cancel\|Je ne peux pas assurer cette visite\|Annuler la visite…" -- modules/ndopify-partner-central/src docs/prototype/partner-central/v2 docs/references/design/patterns.md`
  stays empty (tests, template, CSS comments, JS comments and README).
- **No server, DTO or demo file.** `git diff --name-only 6f74afce9286c7bb2e4759012b65a2c02c89e97f -- modules/ndopify-server modules/ndopify-dto modules/ndopify-demo`
  is empty.

---

### Task 1: Move the Visit page's cancel action into the danger zone (AC1, AC2, AC4, AC6)

**Files:** `modules/ndopify-partner-central/` — `src/main/resources/templates/visit.html`,
`src/main/assets/css/visit.css`, `src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitController.kt`;
tests `src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitTemplateTest.kt`, `VisitControllerTest.kt`.

- [ ] **Step 1: Failing tests first.** In `VisitTemplateTest`, add the helper and the new/updated tests below. The
  approved prototype names the heading's id `cancel-title` and the reason's id `visit-cancel-reason`; the zone's
  section is `[data-visit-cancel]`, its link `[data-close-open=cancel]`, its form `form[data-cancel-form]`.

  ```kotlin
  private fun danger(page: Document) = page.selectFirst("[data-visit-cancel]")
  ```

  Replace `confirmed panel` with:

  ```kotlin
  @Test
  fun `AC1 - a confirmed visit shows the danger zone as the page's last section`() {
      val page = render(confirmed())
      val panel = panel(page, "CONFIRMED")!!

      assertEquals("Confirmée", page.selectFirst(".visit-intro .status-tag")?.text())
      assertTrue(panel.text().contains("Rue Njo-Njo, portail bleu, Derrière la pharmacie"))
      assertNotNull(panel.selectFirst("[data-map-link]"))
      assertNull(panel.selectFirst("form[data-cancel-form]"))
      assertNull(panel.selectFirst("[data-visit-close]"))
      assertNull(panel.selectFirst("form[data-checkin-form]"))
      assertEquals("sam. 7 novembre 2026 à 10:30", page.selectFirst(".visit-when--lead")?.text())

      val zone = danger(page)!!
      assertEquals(panel, zone.previousElementSibling())
      assertNull(zone.nextElementSibling())
      assertEquals("Annuler la visite", zone.selectFirst("h2#cancel-title")?.text())
      assertEquals(
          "La visite sera annulée ; le client est prévenu par e-mail.",
          zone.selectFirst("[data-close-lead]")!!.text().replace('\u00a0', ' '),
      )
      val link = zone.selectFirst("[data-close-open=cancel]")!!
      assertEquals("/visits/7001?close=cancel#cancel-title", link.attr("href"))
      assertEquals("Annuler la visite", link.text())
      assertEquals("btn btn--danger", link.className())
      assertTrue(zone.selectFirst("form[data-cancel-form]")!!.hasAttr("hidden"))
  }
  ```

  Replace `window panel` with:

  ```kotlin
  @Test
  fun `AC2 - a window visit keeps the danger zone and only the no-show choice`() {
      val page = render(window())
      val panel = panel(page, "WINDOW")!!

      assertEquals("À démarrer", page.selectFirst(".visit-intro .status-tag")?.text())
      val checkIn = panel.selectFirst("form[data-checkin-form]")!!
      assertEquals("/visits/7001/check-in", checkIn.attr("action"))
      assertNotNull(checkIn.selectFirst("input[name=code]"))
      assertEquals(3, checkIn.select("input[data-position-input]").size)
      assertEquals("/visits/7001/no-show", panel.selectFirst("form[data-noshow-form]")?.attr("action"))
      assertNull(panel.selectFirst("form[data-cancel-form]"))
      assertNull(panel.selectFirst("[data-close-open=cancel]"))
      assertEquals(1, panel.select(".visit-problem__choice").size)
      assertFalse(panel.text().contains("Je ne peux pas assurer cette visite"))

      val close = panel.selectFirst("[data-visit-close]")!!
      assertEquals("/visits/7001?close=no-show#close-title-noshow",
          close.selectFirst("[data-close-open=no-show]")?.attr("href"))
      assertNull(close.selectFirst("[data-close-form=cancel]"))
      assertTrue(close.selectFirst("[data-close-form=no-show]")!!.hasAttr("hidden"))

      val zone = danger(page)!!
      assertEquals(panel, zone.previousElementSibling())
      assertNull(zone.nextElementSibling())
      assertEquals("Annuler la visite", zone.selectFirst("h2#cancel-title")?.text())
      assertEquals(
          "/visits/7001?close=cancel#cancel-title",
          zone.selectFirst("[data-close-open=cancel]")?.attr("href"),
      )
  }
  ```

  Add:

  ```kotlin
  @Test
  fun `AC4 - only a visit that can be cancelled shows the danger zone`() {
      listOf(confirmed(), window()).forEach { visit ->
          assertNotNull(danger(render(visit)), visit.status.name)
      }
      listOf(
          requested(),
          checkedIn(),
          completed(),
          confirmed().copy(status = VisitStatus.CANCELLED),
          requested().copy(status = VisitStatus.EXPIRED),
          confirmed().copy(status = VisitStatus.NO_SHOW),
      ).forEach { visit ->
          val page = render(visit)
          assertNull(danger(page), visit.status.name)
          assertNull(page.selectFirst("[data-close-open=cancel]"), visit.status.name)
          assertFalse(page.text().contains("Annuler la visite"), visit.status.name)
      }
  }
  ```

  Update `window - before the no-show` to assert the panel has no `.visit-close`/toggle and the danger zone link is
  present; update `window - before the no-show ignores close no-show` and `requested ignores another close` likewise.
  Replace `window problem chooser opens with close=problem` and `the problem chooser has no absent choice before the
  no-show time` with:

  ```kotlin
  @Test
  fun `AC6 - the problem chooser opens with close=problem and offers only the no-show choice`() {
      doReturn(window()).whenever(visitClient).get(7001)
      val page = render(get("/visits/7001?close=problem"))
      val close = panel(page, "WINDOW")!!.selectFirst("[data-visit-close]")!!
      val trigger = close.selectFirst("[data-problem-toggle]")!!

      assertEquals("true", trigger.attr("aria-expanded"))
      assertFalse(close.selectFirst("[data-problem-options]")!!.hasAttr("hidden"))
      assertEquals(
          "/visits/7001?close=no-show#close-title-noshow",
          close.selectFirst("[data-close-open=no-show]")?.attr("href"),
      )
      assertNull(close.selectFirst("[data-close-open=cancel]"))
      assertNull(close.selectFirst("[data-close-form=cancel]"))
      assertEquals(
          "/visits/7001?close=cancel#cancel-title",
          danger(page)?.selectFirst("[data-close-open=cancel]")?.attr("href"),
      )
  }

  @Test
  fun `AC6 - the problem chooser is absent before the no-show time`() {
      doReturn(window().copy(scheduledAt = date("2026-11-05T09:50:00Z"))).whenever(visitClient).get(7001)
      val page = render(get("/visits/7001?close=problem"))
      val panel = panel(page, "WINDOW")!!

      assertNull(panel.selectFirst("[data-visit-close]"))
      assertNull(panel.selectFirst("[data-problem-toggle]"))
      assertNull(panel.selectFirst("[data-close-open=no-show]"))
      assertTrue(panel.text().contains("15 min après l'heure prévue"))
      assertNotNull(danger(page)?.selectFirst("[data-close-open=cancel]"))
  }
  ```

  Update `window close no show` so it expects no cancel form in the panel and the link still visible in the danger
  zone; replace `confirmed close cancel` and `window close cancel` with the two AC3 no-JavaScript tests below; update
  `every action is a form` so the cancel form is asserted in the danger zone from `?close=cancel`. Keep the existing
  `AC4 - the visit page's confirmations and actions keep the origin` test but point its window cancel assertions at
  the danger zone link (`?close=cancel...#cancel-title`) and its form action. Add the AC3 no-JavaScript and AC5 tests:

  ```kotlin
  @Test
  fun `AC3 - the danger zone opens its confirmation without JavaScript`() {
      doReturn(confirmed()).whenever(visitClient).get(7001)

      val page = render(get("/visits/7001?close=cancel"))
      val panel = panel(page, "CONFIRMED")!!
      assertNull(panel.selectFirst("[data-visit-close]"))
      assertNull(panel.selectFirst("form[data-cancel-form]"))

      val zone = danger(page)!!
      assertEquals("Annuler la visite", zone.selectFirst("h2#cancel-title")?.text())
      assertTrue(zone.selectFirst("[data-close-lead]")!!.hasAttr("hidden"))
      assertTrue(zone.selectFirst("[data-close-buttons]")!!.hasAttr("hidden"))
      val form = zone.selectFirst("form[data-cancel-form]")!!
      assertFalse(form.hasAttr("hidden"))
      assertEquals("post", form.attr("method"))
      assertEquals("/visits/7001/cancel", form.attr("action"))
      assertEquals("cancel-title", form.attr("aria-labelledby"))
      assertNull(form.selectFirst("h2, .alert__title"))
      assertTrue(form.hasClass("alert"))
      assertTrue(form.hasClass("alert--warning"))
      assertEquals("svg", form.children().first()?.tagName())
      assertNull(form.select(".alert--warning, .alert--info").firstOrNull { it !== form })
      assertEquals(
          "La visite sera annulée ; le client est prévenu par e-mail.",
          form.selectFirst("p")!!.text().replace('\u00a0', ' '),
      )
      assertNotNull(form.selectFirst("textarea#visit-cancel-reason[name=reason]"))
      assertEquals("btn btn--outline", form.selectFirst(".form__actions a")?.className())
      assertEquals("Retour", form.selectFirst(".form__actions a")?.text())
      assertEquals("/visits/7001", form.selectFirst(".form__actions a")?.attr("href"))
      assertEquals("btn btn--danger", form.selectFirst(".form__actions button[type=submit]")?.className())
      assertEquals("Annuler la visite", form.selectFirst(".form__actions button[type=submit]")?.text())
  }

  @Test
  fun `AC3 - the window's danger zone opens its confirmation without JavaScript`() {
      doReturn(window()).whenever(visitClient).get(7001)

      val page = render(get("/visits/7001?close=cancel"))
      val panel = panel(page, "WINDOW")!!
      assertNull(panel.selectFirst("form[data-cancel-form]"))
      val noShow = panel.selectFirst("[data-visit-close]")!!
      assertTrue(noShow.selectFirst("[data-close-form=no-show]")!!.hasAttr("hidden"))
      assertFalse(noShow.selectFirst("[data-close-buttons]")!!.hasAttr("hidden"))

      val zone = danger(page)!!
      assertEquals("Annuler la visite", zone.selectFirst("h2#cancel-title")?.text())
      assertTrue(zone.selectFirst("[data-close-buttons]")!!.hasAttr("hidden"))
      val form = zone.selectFirst("form[data-cancel-form]")!!
      assertFalse(form.hasAttr("hidden"))
      assertEquals("/visits/7001/cancel", form.attr("action"))
      assertEquals("cancel-title", form.attr("aria-labelledby"))
      assertNull(form.selectFirst("h2, .alert__title"))
      assertTrue(form.hasClass("alert"))
      assertTrue(form.hasClass("alert--warning"))
  }

  @Test
  fun `AC5 - the danger zone keeps the origin on its link, form and way back`() {
      val back = "/mandates/204#matches-title"
      val query = "?back=/mandates/204%23matches-title"
      val backQuery = "&back=/mandates/204%23matches-title"

      doReturn(confirmed()).whenever(visitClient).get(7001)
      val confirmed = danger(render(get("/visits/7001").param("back", back)))!!
      assertEquals(
          "/visits/7001?close=cancel$backQuery#cancel-title",
          confirmed.selectFirst("[data-close-open=cancel]")?.attr("href"),
      )
      assertEquals("/visits/7001/cancel$query", confirmed.selectFirst("form[data-cancel-form]")?.attr("action"))
      assertEquals("/visits/7001$query", confirmed.selectFirst("[data-close-back]")?.attr("href"))

      doReturn(window()).whenever(visitClient).get(7001)
      val window = danger(render(get("/visits/7001").param("back", back)))!!
      assertEquals(
          "/visits/7001?close=cancel$backQuery#cancel-title",
          window.selectFirst("[data-close-open=cancel]")?.attr("href"),
      )
      assertEquals("/visits/7001/cancel$query", window.selectFirst("form[data-cancel-form]")?.attr("action"))
      assertEquals("/visits/7001$query", window.selectFirst("[data-close-back]")?.attr("href"))
  }
  ```

  In `VisitControllerTest`, add:

  ```kotlin
  @Test
  fun `close cancel on a confirmed visit`() {
      doReturn(confirmed()).whenever(visitClient).get(7001)

      val result = mvc.perform(get("/visits/7001").param("close", "cancel")).andReturn()

      assertEquals(VisitController.CLOSE_CANCEL, model(result)[VisitController.CLOSE])
  }

  @Test
  fun `close problem before the no-show is ignored`() {
      doReturn(window().copy(scheduledAt = VisitFixtures.date("2026-11-05T09:50:00Z")))
          .whenever(visitClient).get(7001)

      val result = mvc.perform(get("/visits/7001").param("close", "problem")).andReturn()

      assertNull(model(result)[VisitController.CLOSE])
  }
  ```

- [ ] **Step 2: Implement the template.** In `templates/visit.html`:

  1. Update the header comment: CONFIRMED keeps the slot/address/code hint (no cancel form); WINDOW keeps the
     check-in form and the no-show declaration (no cancel form); add one line for the danger zone (CONFIRMED and
     WINDOW, last section, `?close=cancel` opens the form in its place, refusal and no-show stay in their panel).
  2. Remove the CONFIRMED panel's `.visit-close` block (its trigger « Annuler la visite… », `confirmed-cancel-form`
     and reason field).
  3. In the WINDOW panel, put `th:if="${p.canNoShow}"` on the `.visit-close` block; change its `data-close-buttons`
     hidden condition to `${close == 'no-show'}`; drop the `th:if="${p.canNoShow}"` from `.visit-problem__choice` and
     from `#close-form-no-show`; remove the « Je ne peux pas assurer cette visite » choice and its consequence; remove
     the `#close-form-cancel` form.
  4. Add the last-section danger zone after the NO_SHOW alert, still inside the `.visit` wrapper:

  ```html
                <!--/*
                    The danger zone: cancelling ends the visit, so it is the page's last section, away from the action
                    panel. "?close=cancel" replaces its sentence and link with the confirmation; the heading stays, the
                    link's anchor. Refusing a request and declaring a no-show stay in their panel.
                */-->
                <section class="section mandate-close" aria-labelledby="cancel-title"
                         th:if="${p.canCancel and (p.panel.name() == 'CONFIRMED' or p.panel.name() == 'WINDOW')}"
                         data-visit-cancel>
                    <h2 class="mandate-panel__title" id="cancel-title" tabindex="-1">Annuler la visite</h2>
                    <div data-visit-close>
                        <p data-close-lead th:attr="hidden=${close == 'cancel'} ? 'hidden' : null">La visite sera annulée&nbsp;; le client est prévenu par e-mail.</p>
                        <div class="mandate-panel__actions mandate-close__buttons" data-close-buttons
                             th:attr="hidden=${close == 'cancel'} ? 'hidden' : null">
                            <a class="btn btn--danger"
                               th:href="@{|/visits/${p.id}?close=cancel${backQuery}#cancel-title|}"
                               aria-controls="visit-cancel-form" data-close-open="cancel"
                               th:attr="aria-expanded=${close == 'cancel'} ? 'true' : 'false'">Annuler la visite</a>
                        </div>
                        <form id="visit-cancel-form" class="form mandate-close__form alert alert--warning" method="post" novalidate
                              th:action="@{|/visits/${p.id}/cancel${pageQuery}|}"
                              th:attr="hidden=${close == 'cancel'} ? null : 'hidden'"
                              aria-labelledby="cancel-title" data-close-form="cancel" data-cancel-form>
                            <svg th:replace="~{fragments/icon :: warning}"></svg>
                            <div>
                                <p>La visite sera annulée&nbsp;; le client est prévenu par e-mail.</p>
                                <div class="field">
                                    <label class="field__label" for="visit-cancel-reason">Raison <span class="field__optional">(facultatif, envoyée au client)</span></label>
                                    <textarea class="input input--textarea" id="visit-cancel-reason" name="reason" rows="3" maxlength="500"></textarea>
                                </div>
                                <div class="form__actions">
                                    <a class="btn btn--outline" th:href="@{|/visits/${p.id}${pageQuery}|}" data-close-back>Retour</a>
                                    <button type="submit" class="btn btn--danger">Annuler la visite</button>
                                </div>
                            </div>
                        </form>
                    </div>
                </section>
  ```

  5. In `assets/css/visit.css`, update the closure-actions comment only: the in-panel actions are refuse and no-show;
     cancelling a confirmed visit lives in `.section.mandate-close`.
  6. In `VisitController.kt`, change `closeFor`'s `CLOSE_PROBLEM` branch to
     `CLOSE_PROBLEM -> close.takeIf { page.panel == VisitRules.Panel.WINDOW && page.canNoShow }`.

- [ ] **Step 3: Run the focused template and controller tests.** They prove AC1, AC2, AC4, AC5 and AC6, and AC3
  without JavaScript:

  ```bash
  mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='VisitTemplateTest,VisitControllerTest'
  ```

### Task 2: Open the danger-zone confirmation in place with JavaScript (AC3)

**Files:** `npc/main/assets/js/visit.js`, `npc/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitTemplateTest.kt`,
`npc/test/js/page-scripts.test.mjs`.

- [ ] **Step 1: Add the AC3 JavaScript tests.** In `VisitTemplateTest`, add
  `import com.wutsi.ndopify.npc.ui.ScriptFixtures` and:

  ```kotlin
  @Test
  fun `AC3 - the danger zone opens in place with JavaScript`() {
      doReturn(confirmed()).whenever(visitClient).get(7001)
      val page = render(get("/visits/7001"))
      ScriptFixtures.write("visit-confirm", page)

      val zone = danger(page)!!
      val link = zone.selectFirst("[data-close-open=cancel]")!!
      assertEquals("visit-cancel-form", link.attr("aria-controls"))
      assertEquals("visit-cancel-form", zone.selectFirst("form[data-cancel-form]")?.id())
      assertTrue(zone.selectFirst("form[data-cancel-form]")!!.hasAttr("hidden"))
      assertNotNull(zone.selectFirst("[data-close-back]"))
  }
  ```

  In `page-scripts.test.mjs`, add `"visit-confirm"` to `ALL_FIXTURES` and:

  ```js
  test("AC3 - the visit danger zone opens its confirmation in place and Retour restores the link", async () => {
      const page = await load("visit-confirm");
      assert.deepEqual(page.errors, []);
      const { document } = page;
      const zone = document.querySelector("[data-visit-cancel]");
      const link = zone.querySelector("[data-close-open=cancel]");
      const form = zone.querySelector("#visit-cancel-form");

      link.dispatchEvent(new page.window.MouseEvent("click", { bubbles: true, cancelable: true }));
      assert.equal(zone.querySelector("[data-close-buttons]").hidden, true);
      assert.equal(zone.querySelector("[data-close-lead]").hidden, true);
      assert.equal(form.hidden, false);
      assert.equal(document.activeElement, form.querySelector("textarea[name=reason]"));

      form.querySelector("[data-close-back]")
          .dispatchEvent(new page.window.MouseEvent("click", { bubbles: true, cancelable: true }));
      assert.equal(form.hidden, true);
      assert.equal(zone.querySelector("[data-close-buttons]").hidden, false);
      assert.equal(zone.querySelector("[data-close-lead]").hidden, false);
      assert.equal(document.activeElement, link);
  });
  ```

- [ ] **Step 2: Implement the script enhancement.** In `assets/js/visit.js`, inside `$all("[data-visit-close]")`'s
  box loop, add `var lead = $("[data-close-lead]", box);`; in `open(link)` add `if (lead) lead.hidden = true;` after
  `buttons.hidden = true;`; in `close()` add `if (lead) lead.hidden = false;` after `buttons.hidden = false;`. Keep the
  existing openers, `aria-expanded`, focus on the first field and the back link handlers; the danger zone uses the
  same `[data-close-*]` contract, so no new script is added.

- [ ] **Step 3: Run the template and page-script tests.** The Kotlin test writes `target/script-fixtures/visit-confirm.html`;
  the page-script test reads it:

  ```bash
  mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='VisitTemplateTest,VisitControllerTest'
  cd modules/ndopify-partner-central && npm test
  ```

### Task 3: Fold the delta back into the design rule and standing prototype (AC7)

**Files:** `docs/references/design/patterns.md`, `docs/prototype/partner-central/v2/visit.html`,
`docs/prototype/partner-central/v2/assets/js/visit.js`, `docs/prototype/partner-central/v2/README.md`.

- [ ] **Step 1: Update the design rule.** In `docs/references/design/patterns.md`, under *Danger zone (placement)* >
  *Exceptions*, replace the sentence that lists « Annuler la visite » with the visit panel's remaining exceptions:

  ```markdown
  - **The page exists for that decision:** a visit request's *Refuser la demande* sits beside *Accepter*, and
    *Déclarer l'absence* stays in the visit's action panel while the visit is under way. Moving one answer to the
    bottom would hide half of the decision.
  ```

- [ ] **Step 2: Port the approved delta into the standing prototype.** In `docs/prototype/partner-central/v2/`:

  1. `visit.html`: apply the same delta as the production template, on the baseline's prototype markup — remove the
     CONFIRMED cancel block and the WINDOW cancel choice/form; keep only the no-show choice in the problem chooser and
     gate its visibility on the no-show threshold; add the danger zone as the last section before the prototype's
     « Autres visites (prototype) » details (or as the page's last element) with `#cancel-title`,
     `data-visit-cancel`, `data-visit-close`, `data-close-lead`, `data-close-buttons`, `data-close-open="cancel"`,
     `#visit-cancel-form` with `aria-labelledby="cancel-title"`, and `data-close-back`; the link is
     `visit.html?id=<id>&close=cancel&back=…#cancel-title`. Update the header comment's CONFIRMED and WINDOW
     descriptions and add the danger zone line.
  2. `assets/js/visit.js`: apply the approved record's delta over the baseline: `pageQuery`; set the danger-zone
     link, form action and Retour URLs from the visit id and `back`; hide/show `[data-close-lead]` on open/Retour;
     `preventDefault()` on the zone's link and back; show the danger zone only for CONFIRMED and WINDOW; show the
     problem chooser only from the no-show threshold and hide it while the no-show form is open; emulate the server's
     `?close=` routes (`cancel`, `refuse`, `no-show`, `problem`) through `openCloseFromQuery()`.
  3. `README.md`: add one row to *Changes from the current prototype* (after #860) naming `visit.html`,
     `assets/js/visit.js`, `README.md` (#887): the danger zone on CONFIRMED and WINDOW, the WINDOW problem chooser
     keeping only the no-show declaration from its threshold, and the moved confirmation with the kept heading. Update
     the origin row for `visit.html?id=7004&back=…` from « Annuler la visite… » to the danger-zone « Annuler la
     visite ».
  4. Do not copy the story record's comment-stripped pages wholesale; keep the baseline's existing comments and
     update only the ones this delta makes false. `docs/prototype/partner-central/visit.html` (v1) stays untouched.

- [ ] **Step 3: Verify the design docs and prototype.** Check the rule has one exception sentence without
  « Annuler la visite », and the v2 prototype has one `#cancel-title` heading, the danger zone, no old
  « Je ne peux pas assurer cette visite » or « Annuler la visite… »:

  ```bash
  grep -n "Annuler la visite" docs/references/design/patterns.md
  grep -n "cancel-title\|data-visit-cancel\|Je ne peux pas assurer cette visite\|Annuler la visite…" docs/prototype/partner-central/v2/visit.html docs/prototype/partner-central/v2/README.md
  grep -n "problem-chooser\|visit-cancel\|close-lead" docs/prototype/partner-central/v2/assets/js/visit.js
  ```

  `docs/references/design/patterns.md` has no « Annuler la visite » in the exception; the v2 page has
  `#cancel-title` and the danger zone, and the old panel-cancel strings are gone.

### Task 4: Full verification and scope guard

- [ ] **Step 1: Run the full Partner Central verification** (formatter, all tests, page scripts and the coverage
  gate):

  ```bash
  mvn -pl modules/ndopify-partner-central -am verify
  ```

- [ ] **Step 2: Check the scope guard.** The change stays in Partner Central and the standing design docs; no old
  cancel selector or copy remains:

  ```bash
  git diff --name-only 6f74afce9286c7bb2e4759012b65a2c02c89e97f -- modules/ndopify-server modules/ndopify-dto modules/ndopify-demo
  git grep -n "close-title-cancel\|confirmed-cancel\|window-cancel\|Je ne peux pas assurer cette visite\|Annuler la visite…" -- modules/ndopify-partner-central/src docs/prototype/partner-central/v2 docs/references/design/patterns.md
  ```

  The first command prints nothing (AC8); the second prints nothing (the moved cancel is fully gone). The approved
  story record `.bir/stories/887/prototype/` stays unchanged.

## QA

```yaml
- ac: AC1
  type: manual
  title: A confirmed visit shows the danger zone as its last section
  as: busy-agent
  start: "partner-central: /visits/<the id of a CONFIRMED visit before its check-in window>"
  steps:
    - Open the Visit page from the Espace agent home or from a Mandate
    - Scroll to the bottom of the page and read the last section
    - Open the same page on a phone and read it again
  expect:
    - The last section is headed "Annuler la visite" and says the Visit will be cancelled and the Customer told by e-mail
    - It has one danger-style link "Annuler la visite"
    - The CONFIRMED panel has no cancel link or form
    - The same at 390 px and 1440 px
  prototype: .bir/stories/887/prototype/partner-central/visit.html
  note: Review the prototype at visit.html?id=7004; the AC1 template test pins the same markup.
- ac: AC2
  type: manual
  title: A visit in its check-in window keeps the danger zone and only the no-show choice
  as: busy-agent
  start: "partner-central: /visits/<the id of a CONFIRMED visit in its check-in window>"
  steps:
    - Open the Visit page before 15 minutes after the scheduled time and scroll down
    - Wait until 15 minutes after the scheduled time, reload the page and scroll down
    - Open "Un problème avec cette visite ?"
  expect:
    - In both moments the last section is the danger zone headed "Annuler la visite", with its link
    - The action panel has no cancel option or form
    - Before the threshold "Un problème avec cette visite ?" is not shown
    - From the threshold it offers only the no-show choice, which opens "Déclarer l'absence"
    - For a video Visit the choice reads "Le client ne répond pas"; for an on-site Visit "Le client est absent ou ne répond pas"
    - The same at 390 px and 1440 px
  prototype: .bir/stories/887/prototype/partner-central/visit.html
  note: Review the prototype at visit.html?id=7006 (before) and visit.html?id=7007 or 7021 (after); the AC2 template test pins the same markup.
- ac: AC3
  type: manual
  title: The danger zone opens its confirmation in place
  as: busy-agent
  start: "partner-central: /visits/<the id of a CONFIRMED visit you can cancel for QA>"
  steps:
    - Scroll to the last section and click "Annuler la visite"
    - Read the confirmation, then click "Retour"
    - Turn JavaScript off in the browser, reload the page and click "Annuler la visite" again
    - Turn JavaScript back on, reload the page, click "Annuler la visite" and submit "Annuler la visite"
  expect:
    - With JavaScript on, the confirmation replaces the link in the same section without leaving the page and focus is in "Raison"
    - In both modes the section keeps its single "Annuler la visite" heading, with no second title, an optional "Raison", "Retour" and a danger-style "Annuler la visite" submit
    - "Retour" brings the link back
    - Submitting shows "Visite annulée : le client est prévenu par e-mail." and the Visit becomes "Annulée"
    - The same at 390 px and 1440 px
  prototype: .bir/stories/887/prototype/partner-central/visit.html
  note: Submitting consumes the confirmed Visit, so each run needs a confirmed Visit left to cancel. The prototype review uses visit.html?id=7004&close=cancel and visit-cancel.html for the no-JavaScript render; the AC3 template and page-script tests pin the markup and in-place open.
- ac: AC4
  type: covered
  title: Only a visit that can be cancelled has a danger zone
  note: VisitTemplateTest's AC4 test renders a REQUESTED, CHECKED_IN, COMPLETED, CANCELLED, EXPIRED and NO_SHOW Visit and asserts no danger zone, no cancel option and no "Annuler la visite"; CONFIRMED and WINDOW keep it.
- ac: AC5
  type: manual
  title: The danger zone keeps the origin from the home and a mandate
  as: busy-agent
  start: "partner-central: /"
  steps:
    - Open a CONFIRMED Visit from the Espace agent home's "Visites" section
    - Follow the danger-zone "Annuler la visite" link, read the confirmation, then click "Retour"
    - Open the same Visit from a Mandate's "Suivi des correspondances" and repeat
  expect:
    - The top "← Accueil" or "← Mandat" link and the danger-zone confirmation and "Retour" keep the same origin
    - Following the link, the confirmation and Retour never send the Agent to another origin
    - The same on a phone
  prototype: .bir/stories/887/prototype/partner-central/visit.html
  note: Review the prototype at visit.html?id=7004&back=mandate.html%3Fid%3D204%23matches-title; the AC5 template test pins the link, form action and Retour URLs for both origins.
- ac: AC6
  type: covered
  title: Refusal and no-show stay in their panel
  note: VisitTemplateTest pins "Refuser la demande" in the REQUESTED panel, the no-show declaration in the WINDOW panel from the threshold, and no problem chooser before it; VisitControllerTest ignores ?close=problem before the threshold. The AC2 manual script also sees the chooser.
- ac: AC7
  type: covered
  title: The design rule and standing prototype follow
  note: Checked in the PR: docs/references/design/patterns.md lists only "Refuser la demande" and "Déclarer l'absence" as visit-panel exceptions, and docs/prototype/partner-central/v2/visit.html (with its script and README) shows the same danger zone for CONFIRMED and WINDOW and only the no-show declaration; no runtime behaviour.
- ac: AC8
  type: covered
  title: No server or API change
  note: The plan touches no ndopify-server, ndopify-dto or ndopify-demo file; the scope check stays empty and the unchanged module suites stay green in mvn verify.
```
