# #860 Confirm a requested visit on the home card: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#860](https://github.com/wutsi/ndopify-mono/issues/860) (`UI: yes`)
**Base:** 8ce655f659283ba2485311dc154e9ff660c383b6
**Builds on:** none
**Prototype (approved):** [`.bir/stories/860/prototype/`](../stories/860/prototype/index.html)

**Stands on:** #857 and #862, both merged, at their merged code — #857's seven-argument `visit-detail` fragment, its
outcome fragment and `docs/prototype/partner-central/v2/assets/js/visit.js`'s date-field `fillSlots`; #862's validated
schedule-page origin, Proposal-card scheduling state and no-JavaScript booking test.

**Goal:** On the Espace agent home, a requested Visit card takes #857's controls: one right-hand button opens a
prefilled day-and-time form in the card, *Confirmer* confirms without leaving the home page, and *Retour* closes it.
The *Planifier une visite* page's day also becomes a date field.

**Architecture:** Partner Central only. A new shared `fragments/visit-schedule.html` renders the requested visit's
button and form for both #857's match card and the home card; a shared `assets/js/visit-schedule.js` opens and
closes it in place, replacing #857's mandate-only `initVisits`. The home card's two-column/two-row layout comes from
the approved prototype's CSS. `HomeController` renders the form open from `?visit=<id>` without JavaScript.
`VisitController` flashes the visit page URL for a home failure so the WhatsApp alert's *Changer le type de visite*
link works. `mandate/visit.html` gets a date field while preserving #862's origin links.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain JavaScript and CSS, jsoup; `kotlin.test`, `mockito-kotlin`,
standalone `MockMvc`; `node:test` with jsdom for the page scripts.

**Spec:** the story body of #860 (AC1–AC9, *Assumptions*) and the approved prototype. It builds on #857's merged
seven-argument `visit-detail` fragment and outcome fragment, and on #862's merged validated schedule-page origin and
Proposal-card scheduling.

Paths below are relative to `modules/ndopify-partner-central/` unless noted; `ui/` is
`src/main/kotlin/com/wutsi/ndopify/npc/ui/`, `templates/` is `src/main/resources/templates/`, and tests mirror `ui/`.

## File Structure

| File | Change |
| --- | --- |
| `templates/fragments/visit-schedule.html` (new) | Shared requested-visit button and form fragments |
| `templates/fragments/visit-detail.html` | Uses the shared button and form; keeps #857's signature and #862's comment |
| `templates/fragments/visit-card.html` | Requested home card: `.visit-card__body`, action, form; old picker removed |
| `templates/index.html` | Passes `openVisit` to the requested card; outcome fragment gets `visitOutcomeUrl` |
| `templates/fragments/visit-outcome.html` | Header comment: `visitUrl` is also set on the home page |
| `src/main/assets/css/home.css` | Two-column/two-row home card, form and column-span rules; old picker rules removed |
| `src/main/assets/js/visit-schedule.js` (new) | Shared in-place open/close, outcome focus and submit guard |
| `src/main/assets/js/util.js` | `NdUtil.guardSubmit`, moved from `mandate.js` |
| `src/main/assets/js/mandate.js` | Uses the shared schedule script and `NdUtil.guardSubmit` |
| `src/main/assets/js/home.js` | Initialises the shared schedule script on `agent-home` |
| `build-assets.mjs` | Concatenates `visit-schedule.js` |
| `ui/home/HomeController.kt` | `?visit=<id>` sets `openVisit` |
| `ui/visit/VisitController.kt` | Flashes `visitOutcomeUrl` for `from=home` too |
| `templates/mandate/visit.html` | Day is a date field; #862's back links and form action stay |
| `ui/mandate/MandateVisitRules.kt` | Missing-day error reads *Choisissez un jour.* |
| `docs/prototype/partner-central/v2/` (repository root) | Standing prototype: home card, schedule-page date field; keeps #857's and #862's deltas |
| Tests | `HomeTemplateTest`, `VisitControllerTest`, `MandateVisitTemplateTest` (two existing date assertions updated), `MandateVisitControllerTest`, `src/test/js/page-scripts.test.mjs` |

## Global Constraints

- **SOC-1, SOC-4, KISS-1, KISS-5, YAGNI-1, API-3.** Partner Central only. No server, DTO, endpoint, configuration or
  e-mail change. No new page, component or variant.
- **DRY-1.** The requested visit's button and form have one home, `visit-schedule.html`, used by both cards; the
  in-place script has one home, `visit-schedule.js`, used by both pages; labels and copy stay in the views/controller;
  slots and prefill come from `VisitCards` and `VisitSlots`; the submit guard has one home, `NdUtil.guardSubmit`.
- **DS-1, DS-2, DS-5.** Port the approved prototype; do not redesign it. The card is two columns from 640 px (CTA on
  the right), two rows below (CTA right-aligned below the visit information); reuse existing tokens and `.btn`, `.input`,
  `.select`, `.visit-slot`, `.form__actions`. Remove the obsolete inline-picker rules.
- **WEB-1, WEB-2, WEB-3, WEB-5.** Opening, closing, confirming and every outcome work without JavaScript
  (`?visit=<id>` opens the form); the script only does the same in place. French copy; dates use the tenant's format.
- **A11Y-2, A11Y-3, A11Y-5, A11Y-6.** Each button and field names its card; the disabled button uses `aria-disabled`
  (never `disabled`), opening focuses the day, *Retour* returns focus to the button, the outcome alert has
  `tabindex="-1"` and is focused, targets stay 44 px. The planifier page's date error uses `aria-invalid` and
  `aria-describedby`.
- **SEC-1, SEC-2, AUTH-2, TEN-2.** No new endpoint or data. The form posts the existing
  `POST /visits/{id}/schedule`; `from=home` stays a fixed server-side destination; `?visit=` is parsed as a `Long`
  (anything else ignored); the visit read and agent check are unchanged.
- **PRIV-2.** The Customer's note stays off the card.
- **TDD-1, TDD-2, TDD-3, TDD-8.** Failing test first; each criterion has a test named after its `AC<n>` label.
- **DOC-2, DOC-3.** Update the KDoc and template comments whose rule changes; no comment restates the code.
- **Exact copy:** *Confirmer la visite*, *Déplacer la visite*, *Confirmer*, *Retour*, *Changer le type de visite*,
  *Choisissez un jour.*; the alerts keep the home page's existing wording.
- **Do not change:** #857's mandate card behaviour, the visit page, #862's schedule-page origin links and redirects,
  the listing Proposal card's *Aucune visite* state, the schedule page's property/time/type fields, or other home
  sections.

## Review Focus

- **Building on #857 (merged).** Keep the seven-argument `visit-detail` fragment, #857's `openVisit` model attribute,
  its outcome fragment and its focus; do not remove #857's inline form from the mandate card, only move its markup to
  the shared fragment with the same hooks and output. The home card uses #857's `VisitCardView.scheduleUrl`; the
  section's outcome still follows #857's `answeredInCard` rule (with the cards only when the search section is
  readable or the listing clients are, otherwise at the top) — this story does not touch it.
- **Building on #862 (merged).** `mandate/visit.html` keeps `${back}`, `${backLabel}`, `${pageQuery}`, the top back
  link, *Annuler* and the `th:action="@{|/mandates/${mandate.id}/visits${pageQuery}|}"`; only the `Jour` field changes.
  The date field keeps the first bookable day preselected on GET and the posted value on an error (`form.date`), with
  `min`/`max` from the seven `days`. #862's origin tests and its `AC8 - the schedule page from a Proposal card works
  without JavaScript and books as before` test do not touch the day control and stay green.
- **Standing prototype.** The story prototype predates the merged #857 and #862: fold only #860's delta into
  `docs/prototype/partner-central/v2/`, keeping #857's (`visit.html`'s date field, `assets/js/visit.js`'s `fillSlots`
  for the visit page, `assets/js/partner-central.js`'s `fillVisit`, `mandate.html`'s inline requested-visit form and
  `visit.css`'s two rules) and #862's (`mandate.html`'s proposal scheduling state, `partner-central.js`'s
  `backOrigin`/`withQuery` and Match 9308 fixtures, its README row and review section). Never copy a story-prototype
  file wholesale over v2.
- **Button/form pairing.** The home form sits outside `.visit-card__actions` (a sibling under `article`), while the
  mandate form sits beside its button in `.match-fragment`. The script finds the button in the form's parent
  (`form.parentElement.querySelector("[data-visit-schedule]")`), never only a direct sibling. The card's title link
  covers the whole card (`.mandate-card__link::after`), so the home form needs `position: relative; z-index: 1` (as
  `.visit-card__actions` has): without it the overlay covers the fields and *Confirmer* opens the visit page.
- **Outcome comment.** `templates/fragments/visit-outcome.html`'s header comment says `visitUrl` is null on the home
  page; this story passes `visitOutcomeUrl` there, so update the comment.
- **Opening, Retour and double post.** Opening removes `href` and sets `role="link"` + `aria-disabled="true"`; a click
  on a disabled button does nothing. *Retour* calls `form.reset()`, hides the form, restores `href` from
  `data-open-url`, removes the disabled state and focuses the button. A submitted form's submit button goes busy.
- **Home outcome and WhatsApp link.** `from=home` flashes `visitOutcomeUrl` = `/visits/{id}?back=/%23visits-title`;
  the home outcome fragment receives it, so only the WhatsApp-missing alert shows *Changer le type de visite*, linking
  to the visit page that returns to the home Visits section. Other outcomes show no link.
- **Layout.** The requested card is two columns from 640 px and two rows below; the form spans both columns and the
  optional agent card spans both columns. Confirmed/no-button cards and other home lists keep their single-column look.
- **Hand-edited input.** An unknown, malformed or missing `?visit=` opens no form. A day outside the seven bookable
  days or an empty day still confirms nothing and keeps the server/rule error.
- **No scope creep.** Do not change the mandate page's or visit page's controls, the server, the schedule page's origin
  flow, or the listing Proposal card's scheduling state (#862).

---

### Task 1: The shared requested-visit action and form, and the home card

**Files:** Create `templates/fragments/visit-schedule.html`. Modify `templates/fragments/visit-detail.html`,
`templates/fragments/visit-card.html`, `templates/index.html`, `ui/home/HomeController.kt`,
`src/main/assets/css/home.css`. Test: `HomeTemplateTest`, `MandateTemplateTest`.

- [ ] **Step 1: Failing tests.** In `HomeTemplateTest`, replace the old `requested visit can be confirmed from the queue`
  and `requested slot outside the window opens the picker` tests with:

  ```kotlin
  @Test
  fun `AC1 AC6 AC7 - the requested card opens its prefilled form without JavaScript`() {
      doReturn(VisitFixtures.NOW).whenever(clock).millis()
      stubVisits(listOf(VisitFixtures.summary(VisitFixtures.requested())))
      doReturn(listOf(VisitFixtures.listingSummary())).whenever(listingClient).searchByIds(listOf(3012L))
      doReturn(listOf(VisitFixtures.customerSummary())).whenever(customerClient).search(listOf(300L))

      val page = render(get("/?visit=7001"))
      val card = page.selectFirst("[data-visit-group=requested] [data-visit-card]")!!

      val body = card.selectFirst(".visit-card__body")!!
      assertNotNull(body.selectFirst("[data-visit-link]"))
      assertNotNull(body.selectFirst("[data-visit-when]"))
      assertNotNull(body.selectFirst("[data-visit-listing]"))
      assertNotNull(body.selectFirst("[data-visit-timer]"))
      assertNull(card.selectFirst("details.visit-card__change"))
      assertNull(card.selectFirst(".visit-card__confirm-hint"))
      assertFalse(card.text().contains("Le client reçoit la date"))

      val button = card.selectFirst("[data-visit-schedule]")!!
      assertEquals("Confirmer la visite", button.ownText().trim())
      assertTrue(button.hasClass("btn--secondary"))
      assertFalse(button.hasAttr("href"))
      assertEquals("link", button.attr("role"))
      assertEquals("true", button.attr("aria-disabled"))

      val form = card.selectFirst("[data-visit-schedule-form]")!!
      assertFalse(form.hasAttr("hidden"))
      assertEquals("/visits/7001/schedule?back=/%23visits-title", form.attr("action"))
      val date = form.selectFirst("input[name=date]")!!
      assertEquals("date", date.attr("type"))
      assertEquals("2026-11-07", date.attr("value"))
      assertEquals("2026-11-06", date.attr("min"))
      assertEquals("2026-11-12", date.attr("max"))
      assertEquals("Jour — Sandrine Eboa", date.attr("aria-label"))
      val time = form.selectFirst("select[name=time]")!!
      assertEquals(25, time.select("option").size())
      assertEquals("10:30", time.selectFirst("option[selected]")?.attr("value"))
      assertEquals("ON_SITE", form.selectFirst("input[name=type]")?.attr("value"))
      assertEquals("home", form.selectFirst("input[name=from]")?.attr("value"))
      assertEquals("/#visit-7001-title", form.selectFirst("[data-visit-schedule-back]")?.attr("href"))
      assertEquals("Confirmer", form.selectFirst("button[type=submit]")?.ownText()?.trim())
  }

  @Test
  fun `AC6 - a closed requested card has one button and no old picker`() {
      doReturn(VisitFixtures.NOW).whenever(clock).millis()
      stubVisits(listOf(VisitFixtures.summary(VisitFixtures.requested())))

      val page = render(get("/"))
      val card = page.selectFirst("[data-visit-group=requested] [data-visit-card]")!!

      val button = card.selectFirst("[data-visit-schedule]")!!
      assertEquals("Confirmer la visite", button.ownText().trim())
      assertEquals("/?visit=7001#visit-7001-title", button.attr("href"))
      assertEquals(1, card.select("[data-visit-schedule]").size())
      assertNull(card.selectFirst("details"))
      assertTrue(card.selectFirst("[data-visit-schedule-form]")!!.hasAttr("hidden"))
      assertNull(card.selectFirst("select[name=date]"))

      ScriptFixtures.write("home-visit", page)
  }

  @Test
  fun `AC3 - a slot that can no longer be booked reads Deplacer la visite and keeps the requested hour`() {
      doReturn(VisitFixtures.NOW).whenever(clock).millis()
      stubVisits(
          listOf(
              VisitFixtures.summary(
                  VisitFixtures.requested().copy(requestedAt = VisitFixtures.date("2026-11-20T09:30:00Z")),
              ),
          ),
      )

      val page = render(get("/?visit=7001"))
      val card = page.selectFirst("[data-visit-group=requested] [data-visit-card]")!!
      val button = card.selectFirst("[data-visit-schedule]")!!

      assertTrue(button.text().startsWith("Déplacer la visite"))
      val form = card.selectFirst("[data-visit-schedule-form]")!!
      assertEquals("2026-11-06", form.selectFirst("input[name=date]")?.attr("value"))
      assertEquals("10:30", form.selectFirst("select[name=time] option[selected]")?.attr("value"))
  }

  @Test
  fun `AC3 - a requested hour outside the list falls back to the first bookable hour`() {
      doReturn(VisitFixtures.NOW).whenever(clock).millis()
      stubVisits(
          listOf(
              VisitFixtures.summary(
                  VisitFixtures.requested().copy(requestedAt = VisitFixtures.date("2026-11-20T22:15:00Z")),
              ),
          ),
      )

      val form = render(get("/?visit=7001")).selectFirst("[data-visit-schedule-form]")!!

      assertEquals("2026-11-06", form.selectFirst("input[name=date]")?.attr("value"))
      assertEquals("08:00", form.selectFirst("select[name=time] option[selected]")?.attr("value"))
  }

  @Test
  fun `an unknown or malformed visit parameter opens no form`() {
      doReturn(VisitFixtures.NOW).whenever(clock).millis()
      stubVisits(listOf(VisitFixtures.summary(VisitFixtures.requested())))

      for (query in listOf("visit=7999", "visit=abc", "visit=")) {
          val page = render(get("/?$query"))
          assertTrue(page.selectFirst("[data-visit-schedule-form]")!!.hasAttr("hidden"))
          assertEquals("/?visit=7001#visit-7001-title", page.selectFirst("[data-visit-schedule]")?.attr("href"))
      }
  }
  ```

  Add `import com.wutsi.ndopify.npc.ui.ScriptFixtures` to `HomeTemplateTest`. Also update the existing `visits`
  test to assert the confirmed card has no `.visit-card__body` (unchanged layout). The `MandateTemplateTest` suite from
  #857 and #862 stays unchanged and must stay green after the shared fragment replaces the inline markup.

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='HomeTemplateTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (repository root). Expected: the new home assertions FAIL on the old picker.

- [ ] **Step 3: Create `templates/fragments/visit-schedule.html`.**

  ```html
  <!doctype html>
  <html lang="fr" xmlns:th="http://www.thymeleaf.org">
  <body>
  <!--/*
    The requested visit's one action and its form, shared by the mandate card (visit-detail) and the Espace agent
    home card (visit-card). The button is a link to the page with ?visit=<id> without JavaScript, and the script
    opens the form in place; when open the button keeps its link role but has no href and aria-disabled. Retour
    closes the form and resets its fields. The fields name the card; the time stays a list, the day is a date field
    bounded to the 7 bookable days. The form posts v.scheduleUrl with the card's type and from (home or mandate);
    the formClass is match-fragment__form on a match card and visit-card__form on the home card.
  */-->
  <a th:fragment="button(v, label, openUrl, open, ctaClass)"
     class="btn btn--secondary btn--compact" th:classappend="${ctaClass}"
     th:attr="href=${open ? null : openUrl},data-open-url=${openUrl},role=${open ? 'link' : null},aria-disabled=${open ? 'true' : null}"
     data-visit-schedule><th:block
          th:text="${v.requestedSlotValid ? 'Confirmer la visite' : 'Déplacer la visite'}">Confirmer la visite</th:block><span
          class="visually-hidden" th:text="| — ${label} — ${v.whenLabel}|"></span></a>

  <form th:fragment="form(v, label, from, pageUrl, anchor, open, formClass)" method="post"
        th:class="${formClass}" th:action="${v.scheduleUrl}" novalidate
        data-visit-schedule-form th:attr="hidden=${open ? null : 'hidden'}">
      <input type="hidden" name="from" th:value="${from}">
      <input type="hidden" name="type" th:value="${v.video ? 'VIDEO' : 'ON_SITE'}">
      <div class="visit-slot">
          <input class="input input--date" th:id="|visit-date-${v.id}|" name="date" type="date"
                 th:value="${v.selectedDay}"
                 th:attr="min=${v.days[0].value},max=${v.days[v.days.size() - 1].value},aria-label=|Jour — ${label}|">
          <select class="input select" th:id="|visit-time-${v.id}|" name="time"
                  th:attr="aria-label=|Heure — ${label}|">
              <option th:each="t : ${v.times}" th:value="${t.first}" th:text="${t.second}"
                      th:selected="${t.first == v.selectedTime}">10h30</option>
          </select>
      </div>
      <div class="form__actions">
          <a class="btn btn--outline" th:href="|${pageUrl}#${anchor}|" data-visit-schedule-back>Retour<span
                  class="visually-hidden" th:text="| — ${label}|"></span></a>
          <button type="submit" class="btn btn--primary">Confirmer<span
                  class="visually-hidden" th:text="| — ${label}|"></span></button>
      </div>
  </form>
  </body>
  </html>
  ```

- [ ] **Step 4: Use the shared fragments in `visit-detail.html`.** Replace #857's inline `<a data-visit-schedule>`
  and `<form data-visit-schedule-form>` block inside the requested-visit `th:block` with:

  ```html
  <th:block th:replace="~{fragments/visit-schedule :: button(${v}, ${label}, ${openUrl}, ${open}, 'match-fragment__cta')}"></th:block>
  <th:block th:replace="~{fragments/visit-schedule :: form(${v}, ${label}, 'mandate', ${pageUrl}, ${anchor}, ${open}, 'match-fragment__form')}"></th:block>
  ```

  Keep #857's `th:with="open=${openVisit == v.id}, openUrl=|${pageUrl}?visit=${v.id}#${anchor}|"`, its date link
  (`data-visit-title`), its readOnly rules and #862's comment about a Listing Proposal's `scheduleUrl`. The output
  matches #857's tests: same classes, hooks, `hidden` attribute, fields and labels.

- [ ] **Step 5: Build the requested home card in `visit-card.html`.** Change the fragment signature to
  `requestedVisitCard(v, openVisit)` and its markup to:

  ```html
  <th:block th:fragment="requestedVisitCard(v, openVisit)">
      <li class="mandate-card visit-card" data-visit-card
          th:attr="data-visit-id=${v.id},data-visit-expires-at=${v.expiresAt},data-urgent=${v.urgent ? 'true' : null}" th:with="open=${openVisit == v.id}, openUrl=|/?visit=${v.id}#visit-${v.id}-title|">
          <article th:attr="aria-labelledby=|visit-${v.id}-title|">
              <div class="visit-card__body">
                  <!--/* the existing head, when, listing and timer lines, unchanged */-->
              </div>
              <div class="visit-card__actions" data-visit-actions>
                  <th:block th:replace="~{fragments/visit-schedule :: button(${v}, ${v.customerName}, ${openUrl}, ${open}, null)}"></th:block>
              </div>
              <th:block th:replace="~{fragments/visit-schedule :: form(${v}, ${v.customerName}, 'home', '/', |visit-${v.id}-title|, ${open}, 'visit-card__form')}"></th:block>
              <th:block th:if="${v.coBrokerage}"><div th:replace="~{fragments/agent-card :: agentCard(${v.agent}, false)}"></div></th:block>
          </article>
      </li>
  </th:block>
  ```

  The old `visit-card__confirm`, its hint, the `details.visit-card__change` and its selects go. The Customer link,
  when, listing, timer, `data-visit-*` hooks and agent footer stay. The other `visitCard(v)` fragment is untouched.

- [ ] **Step 6: `index.html` and `HomeController`.** In `index.html`, replace the requested card call with
  `th:replace="~{fragments/visit-card :: requestedVisitCard(${v}, ${openVisit})}"`. In `HomeController.show`, add
  `@RequestParam(required = false) visit: String?` and before the verified branch set
  `model.addAttribute("openVisit", visit?.toLongOrNull())`. Update the controller's KDoc and `index.html`'s header
  comment for `?visit=` and the new card. (The outcome include's third argument is changed in Task 2.)

- [ ] **Step 7: Port the layout to `home.css`.** Replace the old `.visit-card__actions` / `.visit-card__confirm` /
  `.visit-card__change*` rules with the approved prototype's rules:

  ```css
  .visit-card:has(.visit-card__body) article {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: var(--space-2);
  }

  .visit-card:has(.visit-card__body) article > * + * {
      margin-top: 0;
  }

  .visit-card__body {
      display: flex;
      flex-direction: column;
      gap: var(--space-1);
      min-width: 0;
  }

  .visit-card__actions {
      position: relative;
      z-index: 1;
      display: flex;
      flex-direction: column;
      align-items: flex-end;
      gap: var(--space-2);
      grid-column: 1;
      grid-row: 2;
      justify-self: end;
  }

  /* The card's title link covers the whole card (.mandate-card__link::after); the form sits above it, as the CTA
     does, so its fields and Confirmer receive the clicks. */
  .visit-card__form {
      position: relative;
      z-index: 1;
      grid-column: 1 / -1;
      margin: 0;
  }

  .visit-card:has(.visit-card__body) .agent-card {
      grid-column: 1 / -1;
  }

  @media (min-width: 640px) {
      .visit-card:has(.visit-card__body) article {
          grid-template-columns: minmax(0, 1fr) auto;
          column-gap: var(--space-3);
          align-items: center;
      }

      .visit-card__actions {
          grid-column: 2;
          grid-row: 1;
          align-self: center;
      }
  }
  ```

  Keep `.visit-more` and the outcome-spacing rules. The form's `position`/`z-index` is the one addition to the
  approved prototype's rules, keeping the fields and *Confirmer* above the card's title-link overlay. Do not add a
  token or variant.

- [ ] **Step 8: Run** the Step 2 command, then
  `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='HomeTemplateTest,MandateTemplateTest,VisitTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: PASS, including #857's mandate-card and visit-page tests unchanged. Commit
  `feat(npc): share the requested visit action and form on the home card`.

### Task 2: The home card's in-place script and WhatsApp outcome link

**Files:** Create `src/main/assets/js/visit-schedule.js`. Modify `src/main/assets/js/util.js`,
`src/main/assets/js/mandate.js`, `src/main/assets/js/home.js`, `build-assets.mjs`, `templates/index.html`,
`templates/fragments/visit-outcome.html`, `ui/visit/VisitController.kt`. Test: `VisitControllerTest`, `HomeTemplateTest`,
`src/test/js/page-scripts.test.mjs`.

- [ ] **Step 1: Failing tests.** In `VisitControllerTest`, extend the existing
  `AC5 - schedule from the home queue comes back to the queue` with:

  ```kotlin
  assertEquals("/visits/7001?back=/%23visits-title", result.flashMap[VisitController.OUTCOME_VISIT_URL])
  ```

  and add a failure test:

  ```kotlin
  @Test
  fun `AC5 AC8 - a failure from the home queue flashes the visit page link`() {
      doThrow(error(HttpStatus.CONFLICT, "VISIT_WHATSAPP_MISSING"))
          .whenever(visitClient).schedule(eq(7001), any())

      val result = mvc.perform(
          post("/visits/7001/schedule")
              .param("date", "2026-11-07").param("time", "10:30").param("type", "VIDEO")
              .param("from", "home"),
      ).andReturn()

      assertEquals("/#visits-title", result.response.redirectedUrl)
      assertEquals(VisitController.WHATSAPP_MISSING, outcome(result))
      assertEquals("/visits/7001?back=/%23visits-title", result.flashMap[VisitController.OUTCOME_VISIT_URL])
  }
  ```

  (Use the test's existing visit id and `error(...)` helper; if the id differs, pass `7001`.)

  In `HomeTemplateTest`, add:

  ```kotlin
  @Test
  fun `AC5 AC8 - the WhatsApp failure outcome links to the visit page`() {
      val text = "Le client n'a pas de numéro WhatsApp : choisissez une visite sur place."
      val page = render(
          get("/")
              .flashAttr(VisitController.OUTCOME, VisitController.WHATSAPP_MISSING)
              .flashAttr(VisitController.OUTCOME_VISIT_URL, "/visits/7001?back=/%23visits-title"),
      )

      val alert = page.selectFirst("[data-visit-outcome]")!!
      assertEquals("Visite vidéo impossible", alert.selectFirst(".alert__title")?.text())
      assertEquals(text, alert.selectFirst("p:not(.alert__title)")?.text())
      val link = alert.selectFirst("[data-visit-outcome-link]")!!
      assertEquals("Changer le type de visite", link.text())
      assertEquals("/visits/7001?back=/%23visits-title", link.attr("href"))
      assertEquals("-1", alert.attr("tabindex"))
  }
  ```

  In `src/test/js/page-scripts.test.mjs`, add `"home-visit"` to `ALL_FIXTURES` and add:

  ```js
  test("AC1 AC6 - home visit: the button opens its form, Retour resets it and Confirmer goes busy", async () => {
      const page = await load("home-visit");
      assert.deepEqual(page.errors, []);
      const card = page.document.querySelector("[data-visit-card]");
      const button = card.querySelector("[data-visit-schedule]");
      const form = card.querySelector("[data-visit-schedule-form]");
      const date = form.querySelector("input[name=date]");
      assert.equal(form.hidden, true);

      button.dispatchEvent(new page.window.MouseEvent("click", { bubbles: true, cancelable: true }));
      assert.equal(form.hidden, false);
      assert.equal(button.getAttribute("aria-disabled"), "true");
      assert.equal(button.hasAttribute("href"), false);
      assert.equal(page.document.activeElement, date);

      date.value = "2026-11-09";
      card.querySelector("[data-visit-schedule-back]").dispatchEvent(
          new page.window.MouseEvent("click", { bubbles: true, cancelable: true })
      );
      assert.equal(form.hidden, true);
      assert.equal(date.value, "2026-11-07");
      assert.equal(button.getAttribute("href"), "/?visit=7001#visit-7001-title");
      assert.equal(button.hasAttribute("aria-disabled"), false);
      assert.equal(page.document.activeElement, button);

      button.dispatchEvent(new page.window.MouseEvent("click", { bubbles: true, cancelable: true }));
      form.dispatchEvent(new page.window.Event("submit", { bubbles: true, cancelable: true }));
      assert.equal(form.querySelector('[type="submit"]').getAttribute("aria-disabled"), "true");
  });
  ```

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='VisitControllerTest,HomeTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`,
  then `mvn -pl modules/ndopify-partner-central -am test` (which runs the page-script tests). Expected: the new
  assertions FAIL.

- [ ] **Step 3: Move the submit guard to `util.js`.** Move `mandate.js`'s `guardSubmit(form, label)` into
  `util.js`'s IIFE and expose it as `guardSubmit` in `window.NdUtil`. In `mandate.js`, replace the local function
  with `var guardSubmit = window.NdUtil.guardSubmit;` (its existing calls stay).

- [ ] **Step 4: Create `src/main/assets/js/visit-schedule.js`.** Expose `window.NdVisitSchedule = { init: init }`:
  - focus `[data-visit-outcome]` when present;
  - for each `[data-visit-schedule-form]`, find `button = form.parentElement.querySelector("[data-visit-schedule]")`;
  - opening removes `href`, sets `role="link"` and `aria-disabled="true"`, shows the form and focuses the day;
    clicking a disabled button does nothing;
  - clicking `[data-visit-schedule-back]` calls `form.reset()`, hides the form, restores `href` from
    `data-open-url`, removes `role` and `aria-disabled`, and focuses the button;
  - `window.NdUtil.guardSubmit(form, "Envoi…")`.

  Add `"visit-schedule"` to the `JS` list in `build-assets.mjs` (after `"partner-central"`, before `"home"`).
  In `mandate.js`, replace #857's local `initVisits()` with `window.NdVisitSchedule.init()` called from
  `initMandate()` after `initMatches()`. In `home.js`, call `window.NdVisitSchedule.init()` from the
  `DOMContentLoaded` handler when `data-page` is `agent-home` (alongside `initAssignments()`).

- [ ] **Step 5: `VisitController` and the home outcome.** In `VisitController.schedule`, next to #857's
  `if (fromMandate)` flash, add:

  ```kotlin
  if (fromHome) {
      redirect.addFlashAttribute(OUTCOME_VISIT_URL, OriginRules.withBack("/visits/$visitId", OriginRules.HOME_VISITS))
  }
  ```

  Update the controller KDoc/comment to say the home queue also gets the visit page URL. In
  `templates/fragments/visit-outcome.html`, update the header comment: `visitUrl` is also set on the home page (only an
  outcome without a link leaves it null), not "null on the home page". In `index.html`, pass `${visitOutcomeUrl}` as
  the third argument of `fragments/visit-outcome :: outcome(...)` instead of `null`.

- [ ] **Step 6: Run** both commands from Step 2 and `mvn -pl modules/ndopify-partner-central -am verify`.
  Expected: PASS (ktlint, tests, page scripts, coverage gate). Commit
  `feat(npc): open the home visit form in place`.

### Task 3: The *Planifier une visite* page's day date field

**Files:** Modify `templates/mandate/visit.html`, `ui/mandate/MandateVisitRules.kt`. Test:
`MandateVisitTemplateTest`, `MandateVisitControllerTest`.

- [ ] **Step 1: Failing tests.** In `MandateVisitTemplateTest`, update two existing tests: in
  `the page, its pickers and its two buttons`, drop the two `select#date option` assertions (the 7 options and the
  first value `2026-10-19`; the new `AC7 AC8` test pins the date field) and keep the times assertions; in
  `the errors are shown under their field, with the agent's answers kept`, replace
  `assertEquals("2026-10-19", page.selectFirst("select#date option[selected]")?.attr("value"))` with
  `assertEquals("2026-10-19", page.selectFirst("input#date")?.attr("value"))`. Then add:

  ```kotlin
  @Test
  fun `AC7 AC8 - the day is a date field bounded to the seven bookable days`() {
      val page = render(get("/mandates/201/visits"))

      assertEquals(0, page.select("select#date").size)
      val day = page.selectFirst("input#date")!!
      assertEquals("date", day.attr("type"))
      assertEquals("2026-10-19", day.attr("value"))
      assertEquals("2026-10-19", day.attr("min"))
      assertEquals("2026-10-25", day.attr("max"))
  }

  @Test
  fun `AC7 - a missing day shows Choisissez un jour and keeps the answers`() {
      val page = render(
          post("/mandates/201/visits")
              .param("matchId", "9001")
              .param("date", "")
              .param("time", "10:30")
              .param("type", "ON_SITE"),
      )

      assertEquals("Choisissez un jour.", page.selectFirst("[data-date-error]")?.text())
      assertEquals("true", page.selectFirst("input#date")?.attr("aria-invalid"))
      assertEquals("date-error", page.selectFirst("input#date")?.attr("aria-describedby"))
      assertEquals("10:30", page.selectFirst("select#time option[selected]")?.attr("value"))
  }
  ```

  In `MandateVisitControllerTest`, assert `assertEquals("Choisissez un jour.", errors(result)["date"])` in
  `create - an invalid form shows the page again, nothing is sent`. Keep #862's origin tests and its
  `AC8 - the schedule page from a Proposal card works without JavaScript and books as before` test unchanged (they do
  not touch the day control).

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateVisitTemplateTest,MandateVisitControllerTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: FAIL on the select and the old message.

- [ ] **Step 3: Implement.** In `templates/mandate/visit.html`, replace the `Jour` field's select with:

  ```html
  <div class="field">
      <label class="field__label" for="date">Jour</label>
      <input class="input input--date" id="date" name="date" type="date"
             th:value="${form.date != null ? form.date : days[0].value}"
             th:attr="min=${days[0].value},max=${days[days.size() - 1].value},aria-invalid=${errors['date'] != null ? 'true' : null},aria-describedby=${errors['date'] != null ? 'date-error' : null}"
             data-visit-day>
      <p class="field__error" id="date-error" th:if="${errors['date']}" th:text="${errors['date']}"
         data-date-error></p>
  </div>
  ```

  Keep #862's header comment, `${back}`, `${backLabel}`, `${pageQuery}` and the form action
  `th:action="@{|/mandates/${mandate.id}/visits${pageQuery}|}"`. Update the header comment to mention the date field.
  In `MandateVisitRules.kt`, change the date error to `"Choisissez un jour."`; update `MandateVisitForm`'s KDoc
  ("a day from the seven bookable days and a time from the list") and the rules' comment about the hand-edited date.

- [ ] **Step 4: Run** the Step 2 command and `mvn -pl modules/ndopify-partner-central -am test`. Expected: PASS,
  including #862's origin tests and its `AC8 - the schedule page from a Proposal card works without JavaScript and
  books as before` test. Commit `feat(npc): choose the planifier day in a date field`.

### Task 4: The standing prototype and the full check

**Files:** Modify, in `docs/prototype/partner-central/v2/`: `index.html`, `mandate/visit.html`,
`assets/js/visit.js`, `assets/js/partner-central.js`, `assets/css/home.css`, `README.md`.

- [ ] **Step 1: Fold the approved #860 changes into the standing prototype**, touching nothing else there. The story
  prototype in `.bir/stories/860/prototype/` predates the merged #857 and #862, so fold only #860's delta into v2 and
  keep their deltas in place — #857's `visit.html` date field, `assets/js/visit.js`'s date-field `fillSlots` and
  `assets/js/partner-central.js`'s `fillVisit`, `mandate.html`'s requested-visit form and `visit.css`'s two rules;
  #862's `mandate.html` proposal scheduling state, `partner-central.js`'s `backOrigin`/`withQuery` and Match 9308
  fixtures, its README row and `## To review #862` section. Never copy a story-prototype file wholesale over v2.
  - `index.html`: update the requested visit card template and its rendered cards to `visit-card__body` +
    `visit-card__actions` (`[data-visit-schedule]`) + `[data-visit-schedule-form]` sibling with the date input,
    time select, *Retour* / *Confirmer* and no hint; add the WhatsApp outcome link if the standing prototype renders
    that state.
  - `assets/js/visit.js`: update `renderHomeVisits`/`card`/`fillHomeSlots` only to build the new card, compute
    *Confirmer la visite* or *Déplacer la visite* (and the first-day/requested-hour/first-hour prefill), open and
    close in place, reset on *Retour*, show the outcome and post the simulated confirmation; `fillHomeSlots` bounds the
    date input to `homeDays()` with the first day preselected; keep the existing fixture data and #857's `fillSlots`.
  - `mandate/visit.html` and `assets/js/partner-central.js` (`initMandateVisit`): the day becomes the date input of
    `docs/prototype/partner-central/v2/mandate/visit.html`, bounded to the seven days from `NpcVisits.days()` (min
    the first day, max the last, the first day preselected); keep #862's `backOrigin`/`withQuery`, the match
    preselection and the booking simulation.
  - `assets/css/home.css`: add the approved home-card grid rules, including the form's `position`/`z-index` stacking
    guard, and remove the old picker rules.
  - `README.md`: one row naming #860 and these files after #862's row, and a `## To review #860` section listing the
    home requested card's states (closed, form open, slot gone, first-hour fallback, video, the failure outcomes) and
    the *Planifier une visite* date field.
- [ ] **Step 2: Check in a browser** at 390 and 1440 px that a requested card on `index.html` is two columns on desktop
  (CTA on the right), two rows on a phone (CTA below, right-aligned), opens, submits and closes its form, and looks
  like the approved prototype; check `mandate/visit.html` at the same widths, and that #857's `mandate.html` match
  card form and `visit.html` date field and #862's `mandate.html?id=301&listing=published` proposal scheduling still
  work.
- [ ] **Step 3: Run** `mvn -pl modules/ndopify-partner-central -am verify`. Expected: `BUILD SUCCESS` (ktlint, all
  tests, page scripts, coverage gate). Commit `docs(prototype): show the home visit form and planifier date field`.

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
    - Without changing the day or the time, click "Confirmer"
  expect:
    - A form opens in the card with the requested day in a date field and 10h30 chosen, while the button is disabled
    - The page stays on the Espace agent home at "Visites"
    - The message "Visite confirmée" names the Customer, the date with its year, and 10:30
    - The card shows "Confirmée" and has no button
  prototype: .bir/stories/860/prototype/home-requested-form-open.html
  note: Each run needs a new visit request, on a property without an open visit. The prototype index is .bir/stories/860/prototype/index.html.
- ac: AC2
  type: covered
  title: Confirm another slot
  note: The form posts the chosen day and time with the requested type; VisitControllerTest and the home page-script test cover it.
- ac: AC3
  type: covered
  title: A slot that can no longer be booked shows Déplacer la visite
  note: VisitCards decides the label and prefill from the clock in one module; HomeTemplateTest pins the first day, requested hour and first-hour fallback.
- ac: AC4
  type: covered
  title: A success stays on the home page
  note: VisitControllerTest pins the redirect, confirmation text and flash; HomeTemplateTest and the page-script test pin the confirmed card without a button.
- ac: AC5
  type: covered
  title: A failure stays on the home page and says why
  note: VisitControllerTest maps each refusal and the home visit link; HomeTemplateTest pins the alerts, the WhatsApp link and the re-answerable card.
- ac: AC6
  type: covered
  title: Retour closes the form and changes nothing
  note: HomeTemplateTest opens the form without JavaScript and the home page-script test presses Retour after changing the day.
- ac: AC7
  type: manual
  title: The date fields offer only the bookable days on a real phone
  as: busy-agent
  start: "partner-central: /"
  steps:
    - On a phone, tap "Confirmer la visite" on a requested visit card, then tap the day field
    - Try to choose today, then a day more than 7 days ahead
    - Tap "Retour"
    - Open "Planifier une visite" for an accepted property from a mandate page and try the same days in "Jour"
  expect:
    - The phone's own calendar opens in both places
    - Today and the days after the 7th cannot be chosen; if the phone lets you, confirming answers "Créneau indisponible"
    - Nothing is confirmed
  viewports: [mobile]
  prototype: .bir/stories/860/prototype/mandate-visit.html
  note: The home card form is prototype .bir/stories/860/prototype/home-requested-form-open.html. Each phone draws its own calendar, which no test of the repository can check; nothing is confirmed, so both can be run again.
- ac: AC8
  type: covered
  title: The rest of the home card and the other pages stay as they are
  note: HomeTemplateTest pins the unchanged Customer link and card facts; #857's mandate and visit tests and #862's schedule-page origin tests stay green.
- ac: AC9
  type: covered
  title: Everything works without JavaScript
  note: HomeTemplateTest renders and opens every state without any script; the page-script test only covers the in-place enhancement.
```
