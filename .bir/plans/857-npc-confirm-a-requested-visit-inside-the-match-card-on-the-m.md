# #857 Confirm a requested visit inside the match card: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#857](https://github.com/wutsi/ndopify-mono/issues/857) (`UI: yes`)
**Base:** fc24d3cd814408b60c85999d4019017d4271a3a4
**Builds on:** none
**Prototype (approved):** [`.bir/stories/857/prototype/`](../stories/857/prototype/index.html)

**Goal:** On a search or a listing mandate's page, an Agent answers a requested Visit from its match card: one button
opens a day and time form in the card, *Confirmer* confirms, and the outcome shows on that same page. The visit page
chooses the day with the same date field.

**Architecture:** Partner Central only. The shared fragment `visit-detail.html` gets the form, posted to the existing
`POST /visits/{id}/schedule` with `from=mandate` and the page as `back`. `VisitController` returns to that validated
origin; `MandateController` opens the form without JavaScript (`?visit=<id>`) and shows the outcome with the cards.
The home page's outcome alerts move, unchanged, to a fragment both pages use.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain JavaScript and CSS; `kotlin.test`, `mockito-kotlin`, standalone
`MockMvc`, jsoup; `node:test` with jsdom for the page script.

**Spec:** the story body of #857 (AC1–AC11, *Assumptions*) and the approved prototype.

Paths below are relative to `modules/ndopify-partner-central/`; `ui/` is
`src/main/kotlin/com/wutsi/ndopify/npc/ui/`, `templates/` is `src/main/resources/templates/`, and tests mirror `ui/`.

## File Structure

| File | Change |
| --- | --- |
| `templates/fragments/visit-outcome.html` (new) | The visit confirmation's outcome alerts, moved from `index.html` |
| `templates/index.html` | Uses that fragment |
| `templates/fragments/visit-detail.html` | The button and the form of a requested visit |
| `templates/mandate.html` | Passes the page, the card's anchor and the open visit; shows the outcome in both sections |
| `templates/visit.html` | The day becomes a date field |
| `ui/visit/VisitCardView.kt`, `ui/visit/VisitCards.kt` | `scheduleUrl` |
| `ui/visit/VisitController.kt`, `ui/visit/VisitForms.kt` | `from=mandate` |
| `ui/mandate/MandateController.kt` | `?visit=`, where the outcome shows |
| `src/main/assets/js/mandate.js`, `src/main/assets/css/visit.css` | Open and close in place; two rules |
| `docs/prototype/partner-central/v2/` (repository root) | The standing prototype |
| Tests | `VisitControllerTest`, `VisitCardsTest`, `VisitTemplateTest`, `MandateTemplateTest`, `src/test/js/page-scripts.test.mjs` |

## Global Constraints

- **SOC-1, SOC-4, YAGNI-1, API-3.** Partner Central only. No server, DTO, endpoint or configuration change.
- **DRY-1.** Slots and their prefill come from `VisitSlots` and `VisitCards` as today; the outcome copy has one home,
  `visit-outcome.html`; origins go through `OriginRules`.
- **DS-5.** Port the approved prototype; do not redesign it. The home card (`fragments/visit-card.html`) and
  *Planifier une visite* (`mandate/visit.html`) do not change.
- **Exact copy:** *Confirmer la visite*, *Déplacer la visite*, *Confirmer*, *Retour*, *Changer le type de visite*; the
  alerts keep the home page's words.
- **WEB-1, WEB-2.** Opening, closing, confirming and every outcome work without JavaScript; the script only does the
  same in place. `min` and `max` are hints: ndopify-server refuses any other day with `VISIT_INVALID_SLOT`.
- **SEC-1, SEC-2.** Redirect to `back` only when `OriginRules.of` accepts it as a `MANDATE` origin.
- **AUTH-2, TEN-2.** Unchanged: `current()` re-reads the visit and checks its agent before the call.
- **A11Y-2, A11Y-3, A11Y-6.** Each button and field names its card; the disabled button uses `aria-disabled`, never
  `disabled`; targets stay at 44 px.
- **PRIV-2.** The Customer's note is not on the card: `VisitCardView` gets no note.
- **TDD-1, TDD-2, TDD-8.** Failing test first; each criterion has a test named after its label. **DOC-2, DOC-3.** The
  KDoc and template comments named in each task change with the code.
- `docs/references/design/patterns.md` is edited by the user, not in this story.

## Review Focus

- **The mandate stopped being shown with its cards before the redirect** (closed meanwhile, matches or listing
  unreadable): the outcome must still show, at the top of the page. Test in Task 2.
- **A forged or missing `back` with `from=mandate`:** never an off-site redirect; it behaves as the visit page's form.
  Test in Task 1.
- **An Agent arriving from the Owner's listing mandate:** the redirect is to that mandate, never to
  `visit.mandateId`. Test in Task 1.
- **Retour after changing the day:** reopening shows the requested slot again, not the abandoned one. Test in Task 3.
- **Read-only history:** an ended listing mandate's card has neither button nor form, even with `?visit=`. Test in
  Task 2.
- `data-visit-link` disappears from the mandate cards: a negative assertion left on it would pass for nothing. Task 2
  moves them all.

---

### Task 1: A confirmation posted from a card returns to its mandate

**Files:** Modify `ui/visit/VisitController.kt`, `ui/visit/VisitForms.kt`, `ui/visit/VisitCardView.kt`,
`ui/visit/VisitCards.kt`. Test: `VisitControllerTest`, `VisitCardsTest`.

**Interfaces — produces:**
- `VisitCardView.scheduleUrl: String? = null`: `/visits/{id}/schedule?back=<encoded origin>` for a requested visit built
  with a `back`; null otherwise.
- `VisitController.OUTCOME_VISIT_URL = "visitOutcomeUrl"`: a flash, set only for `from=mandate` with a mandate origin,
  holding `/visits/{id}?back=<encoded origin>`.

- [ ] **Step 1: Failing tests** in `VisitControllerTest`, posting `date`, `time=10:30`, `type`, `from=mandate`, `back`:
  - `AC5 - a confirmation from a match card returns to the mandate it was made on`: for
    `/mandates/204#matches-title` and `/mandates/203#proposals-title` (the visit's own mandate is 204), the redirect is
    exactly `back`, the outcome `confirmed`, and `visitOutcomeText`
    `Sandrine Eboa, sam. 7 novembre 2026 à 10:30. Date, adresse et code envoyés au client.`
  - `AC1 AC2 - the chosen slot and the requested type are sent once`: with `date=2026-11-09`, `time=14:00`,
    `type=VIDEO`, `visitClient.schedule` is called once with `2026-11-09T13:00:00Z` and `VIDEO`.
  - `AC6 AC8 - a failure from a match card returns to the same mandate with its reason and the visit's link`: with
    `back=/mandates/203#proposals-title`, an empty date and the server's `VISIT_INVALID_SLOT` (400) give
    `invalid-slot`, `VISIT_WHATSAPP_MISSING` (409) `whatsapp-missing`, a 502 `error`, an already confirmed visit
    `changed`; each redirects to `back`, has no `visitOutcomeText`, and flashes `visitOutcomeUrl` =
    `/visits/7001?back=/mandates/203%23proposals-title`.
  - `a match card's form with an invalid origin behaves as the visit page's`: for
    `https://evil.example/mandates/203`, `//evil.example` and `/#visits-title`, the redirect is `/mandates/204` and
    `visitOutcomeUrl` is absent.

  And in `VisitCardsTest`, `a requested card carries where its form posts`: with `back = "/mandates/201#matches-title"`,
  `scheduleUrl` is `/visits/7001/schedule?back=/mandates/201%23matches-title`; null without `back`, and for a confirmed
  visit.
- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='VisitControllerTest,VisitCardsTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (repository root). Expected: compile errors on the new names.
- [ ] **Step 3: Implement.** In `VisitCards.of`, requested cards only:
  `scheduleUrl = back?.let { OriginRules.withBack("/visits/${visit.id}/schedule", it) }`. In `VisitController`, add the
  constants `OUTCOME_VISIT_URL`, `FROM_HOME = "home"`, `FROM_MANDATE = "mandate"`, and in `schedule`:

  ```kotlin
  val source = OriginRules.of(back)
  val origin = source?.url
  // An inline confirmation comes back to the page it was made on, not to the visit page.
  val fromHome = form.from == FROM_HOME
  val fromMandate = form.from == FROM_MANDATE && source?.kind == OriginRules.Kind.MANDATE
  val returnUrl = when {
      fromHome -> "redirect:" + OriginRules.HOME_VISITS
      fromMandate -> "redirect:$origin"
      else -> null
  }
  if (fromMandate) {
      redirect.addFlashAttribute(OUTCOME_VISIT_URL, OriginRules.withBack("/visits/$visitId", origin))
  }
  ```

  The confirmation text is built when `returnUrl != null`, and `successUrl` is null then too.
- [ ] **Step 4: Docs.** `VisitController`'s KDoc (a card's confirmation returns to its mandate page), `VisitForms.from`
  (`"home"` or `"mandate"`), and in `VisitCardView` the class KDoc and the slot fields' comment (now also the match
  card's form).
- [ ] **Step 5: Run** the Step 2 command. Expected: PASS, the existing home and visit-page tests unchanged. Commit
  `feat(npc): return a card's visit confirmation to its mandate page`.

### Task 2: The form in the match card, and its outcome with the cards

**Files:** Create `templates/fragments/visit-outcome.html`. Modify `templates/index.html`,
`templates/fragments/visit-detail.html`, `templates/mandate.html`, `ui/mandate/MandateController.kt`,
`src/main/assets/css/visit.css`. Test: `MandateTemplateTest`.

**Interfaces**
- Consumes: `VisitCardView.scheduleUrl`, `VisitController.OUTCOME_VISIT_URL` (Task 1).
- Produces: fragments `visit-outcome :: outcome(outcome, text, visitUrl)` and
  `visit-detail :: detail(v, label, scheduleUrl, readOnly, pageUrl, anchor, openVisit)`; model attributes
  `openVisit: Long?` and `visitAnsweredInCard: Boolean`; hooks for Task 3 `data-visit-schedule` (with `data-open-url`),
  `data-visit-schedule-form`, `data-visit-schedule-back`, `data-visit-outcome`; script fixture `mandate-visit`.

- [ ] **Step 1: Move the existing assertions.** In `MandateTemplateTest`, every `[data-visit-link]` becomes
  `[data-visit-schedule]`. On the requested cards its text now starts with `Confirmer la visite` and its `href` is
  `/mandates/201?visit=7001#match-9001-title` (search) or `/mandates/201?visit=7001#proposal-9002-title` (the
  published-listing test). The classes stay `btn btn--secondary btn--compact match-fragment__cta`, and the date link
  keeps its `/visits/7001?back=…` (AC9).
- [ ] **Step 2: Failing tests**, with `clock` at `VisitFixtures.NOW`:
  - `AC1 AC8 - the card's form is closed, prefilled with the requested slot and bounded to the bookable days`: the form
    has `hidden`, posts to `/visits/7001/schedule?back=/mandates/201%23matches-title`, `from` is `mandate`, `type`
    `ON_SITE`; `input[type=date]` is `2026-11-07` with `min` `2026-11-06` and `max` `2026-11-12`; the selected time is
    `10:30`; the submit is `btn--primary` and starts with `Confirmer`. Ends with
    `ScriptFixtures.write("mandate-visit", page)`.
  - `AC7 AC11 - the visit parameter opens the form with its button disabled, and Retour closes it`: with `?visit=7001`
    no `hidden`, `aria-disabled="true"` and no `href` on the button, *Retour* to `/mandates/201#match-9001-title`; with
    `7999`, `abc` or an empty value the form stays closed.
  - `AC3 - a slot that can no longer be booked reads Deplacer la visite and keeps the requested hour`: requested at
    `2026-11-05T17:00:00Z`, the button starts with `Déplacer la visite`, the day is `2026-11-06`, the time `18:00`.
  - `AC4 - a listing mandate's card opens the same form and shows the outcome with the cards`: the published-listing
    fixture with `?visit=7001`; the form is open and posts to
    `/visits/7001/schedule?back=/mandates/203%23proposals-title`; a flashed `changed` with `visitOutcomeUrl` shows in
    `[data-listing-proposals] [data-visit-outcome]`.
  - `AC5 AC6 - the outcome of a card's confirmation shows with the cards, not at the top of the page`: for `confirmed`
    (with its text), `invalid-slot`, `changed`, `error` and `whatsapp-missing` flashed with `visitOutcomeUrl`, the alert
    is in `[data-matches-section]` with the home page's title and `[data-mandate-flash]` is absent; `whatsapp-missing`
    has the link *Changer le type de visite* to `visitOutcomeUrl`.
  - `the outcome of a card's confirmation shows at the top when the page no longer has the cards`: a `CLOSED` search
    with the same flashes has no `[data-visit-outcome]`, and `[data-mandate-flash-text]` is
    `Visite confirmée : le client a reçu date, adresse et code par e-mail.`
  - `AC10 - an ended mandate's requested visit has no button and no form`: the ended-listing fixture with `?visit=7001`
    has neither `[data-visit-schedule]` nor `[data-visit-schedule-form]` in `#proposal-9002`.
- [ ] **Step 3: Run** the fast command with `-Dtest='MandateTemplateTest,HomeTemplateTest'`. Expected: the new tests
  and the moved assertions FAIL.
- [ ] **Step 4: The outcome fragment.** Move `index.html`'s `th:switch="${visitOutcome}"` block as is into
  `visit-outcome.html`, switching on `outcome` and `text`. Two additions: `tabindex="-1"` on each alert, and in
  `whatsapp-missing`
  `<p th:if="${visitUrl != null}"><a class="alert__link" th:href="${visitUrl}" data-visit-outcome-link>Changer le type de visite</a></p>`.
  The home page includes it with a null `visitUrl`.
- [ ] **Step 5: `visit-detail.html`.** Replace the *Confirmer la visite* link with:

  ```html
  <th:block th:if="${v != null and v.status.name() == 'REQUESTED' and !readOnly}"
            th:with="open=${openVisit == v.id}, openUrl=|${pageUrl}?visit=${v.id}#${anchor}|">
      <a class="btn btn--secondary btn--compact match-fragment__cta" data-visit-schedule
         th:attr="href=${open ? null : openUrl},data-open-url=${openUrl},role=${open ? 'link' : null},aria-disabled=${open ? 'true' : null}"><th:block
              th:text="${v.requestedSlotValid ? 'Confirmer la visite' : 'Déplacer la visite'}">Confirmer la visite</th:block><span
              class="visually-hidden" th:text="| — ${label} — ${v.whenLabel}|"></span></a>
      <form method="post" class="match-fragment__form" th:action="${v.scheduleUrl}" novalidate
            data-visit-schedule-form th:attr="hidden=${open ? null : 'hidden'}">
          <!--/* hidden from=mandate and type; .visit-slot: the date input, the time select; .form__actions */-->
      </form>
  </th:block>
  ```

  The form's content is the prototype's `mandate-search-form-open.html`, with `th:value="${v.selectedDay}"`,
  `min=${v.days[0].value}`, `max=${v.days[v.days.size() - 1].value}`, the options from `v.times` and `v.selectedTime`,
  and *Retour* to `|${pageUrl}#${anchor}|`.
- [ ] **Step 6: `mandate.html`.** Both calls add `|/mandates/${m.id}|`, the anchor (`|match-${match.id}-title|` or
  `|proposal-${row.matchId}-title|`) and `${openVisit}`. In both *Suivi des correspondances* sections — under the
  listing one's `<h2>`, above the search one's `matchOutcomeText` alert — add:

  ```html
  <th:block th:if="${visitAnsweredInCard}"
            th:insert="~{fragments/visit-outcome :: outcome(${visitOutcome}, ${visitOutcomeText}, ${visitOutcomeUrl})}"></th:block>
  ```
- [ ] **Step 7: `MandateController`.** `show` takes `@RequestParam(required = false) visit: String?` and sets
  `openVisit` to `visit?.toLongOrNull()`. In `render`, before wording `VISIT_OUTCOME`:

  ```kotlin
  // Answered from a match card, the outcome shows with the cards; without them, at the top of the page.
  val answeredInCard = model.containsAttribute(VisitController.OUTCOME_VISIT_URL) &&
      (model.containsAttribute("matchSection") || clients != null)
  model.addAttribute("visitAnsweredInCard", answeredInCard)
  ```

  Call `visitOutcome(…)` only when `answeredInCard` is false.
- [ ] **Step 8: CSS.** Copy the prototype's two rules marked `#857` from its `assets/css/visit.css` to the same place in
  ours, after `.match-fragment__footer`: `.match-fragment__form` (`grid-column: 1 / -1; margin: 0`) and
  `.visit-detail--match a.match-fragment__title` (`display: inline-flex; align-items: center; line-height: 1.3;
  white-space: normal`), which lets the date wrap.
- [ ] **Step 9: Docs.** The header comments of `visit-detail.html` and `mandate.html`, the KDoc of `MandateController`
  (its no-JavaScript routes) and of `show`, and the comments on the `VISIT_*` constants and `visitOutcome`.
- [ ] **Step 10: Run** the Step 3 command. Expected: PASS, with `HomeTemplateTest` unchanged. Commit
  `feat(npc): confirm a requested visit inside its match card`.

### Task 3: Open and close the form in place

**Files:** Modify `src/main/assets/js/mandate.js`. Test: `src/test/js/page-scripts.test.mjs`.

**Interfaces — consumes:** Task 2's hooks and its `mandate-visit` fixture.

- [ ] **Step 1: Failing test.** Add `"mandate-visit"` to `ALL_FIXTURES`, and the test
  `AC1 AC7 - mandate page: the visit's button opens its form, Retour restores it and Confirmer goes busy`:
  1. click the button: the form is shown, the button has `aria-disabled="true"` and no `href`, and
     `document.activeElement` is the date field;
  2. set the day to `2026-11-09` and click *Retour*: the form is hidden, the day is `2026-11-07` again, the button has
     its `href` back and no `aria-disabled`, and has the focus;
  3. reopen and submit: the submit button has `aria-disabled="true"`.
- [ ] **Step 2: Run** `mvn -pl modules/ndopify-partner-central -am test`. Expected: the new script test FAILS on step 1.
- [ ] **Step 3: Implement `initVisits()`**, called from `initMandate()` after `initMatches()`. It focuses
  `[data-visit-outcome]` when present. For each `[data-visit-schedule-form]`, its button is the `[data-visit-schedule]`
  of the same parent. Opening removes `href`, sets `role="link"` and `aria-disabled="true"`, shows the form and focuses
  the day; a click on a disabled button does nothing. *Retour* calls `form.reset()`, hides the form, restores `href`
  from `data-open-url`, removes `role` and `aria-disabled` and focuses the button. Then `guardSubmit(form, "Envoi…")`.
- [ ] **Step 4: Run** the Step 2 command. Expected: PASS. Commit `feat(npc): open the visit form in place`.

### Task 4: The visit page's date field

**Files:** Modify `templates/visit.html`. Test: `VisitTemplateTest`.

- [ ] **Step 1: Failing test.** In the test that counts `select[name=date] option`, replace the two date assertions:
  `input[name=date]` has type `date`, value `2026-11-07`, `min` `2026-11-06`, `max` `2026-11-12`, and is labelled
  *Jour*. Name it `AC8 AC9 - …`, and keep its assertions on the 25 times, the type choice and the refusal link (add the
  last two if missing).
- [ ] **Step 2: Run** the fast command with `-Dtest='VisitTemplateTest'`. Expected: FAIL.
- [ ] **Step 3: Implement.** Replace the `#visit-date` select with:

  ```html
  <input class="input input--date" id="visit-date" name="date" type="date"
         th:value="${p.selectedDay}" th:attr="min=${p.days[0].value},max=${p.days[p.days.size() - 1].value}">
  ```
- [ ] **Step 4: Run** the Step 2 command. Expected: PASS. Commit `feat(npc): choose the visit's day in a date field`.

### Task 5: The standing prototype and the full check

**Files:** Modify, in `docs/prototype/partner-central/v2/`: `mandate.html`, `visit.html`, `assets/js/partner-central.js`,
`assets/css/visit.css`, `README.md`.

- [ ] **Step 1: Fold the approved change in**, touching nothing else there:
  - `mandate.html`: in both `.match-fragment` visit blocks, the `[data-visit-link]` link becomes the prototype's button
    and form, hidden by default; update the comments that describe it.
  - `assets/js/partner-central.js`, `fillVisit`: the button reads *Confirmer la visite*, or *Déplacer la visite* when
    the requested day is before the form's `min`. It opens and closes the form as Task 3 does, and stays hidden for a
    read-only card or a visit that is not requested.
  - `visit.html`: `#visit-date` becomes the date input of the prototype's `visit.html`.
  - `assets/css/visit.css`: the two `#857` rules.
  - `README.md`: one row naming #857 and these files.
- [ ] **Step 2: Check in a browser** at 390 and 1440 px that `mandate.html?id=203&listing=published` and a search
  mandate with a requested visit open, close and look like the approved pages.
- [ ] **Step 3: Run** `mvn -pl modules/ndopify-partner-central -am verify`. Expected: `BUILD SUCCESS` (ktlint, all tests,
  the page scripts, the coverage gate). Commit `docs(prototype): show the visit form in the match card`.

## QA

```yaml
- ac: AC1
  type: manual
  title: Confirm the requested slot from the card of a search mandate
  as: busy-agent
  start: "partner-central: /mandates/<one of your Search mandates whose Customer uses an e-mail address you can read>"
  steps:
    - As the Customer, open the link of a proposal e-mail for this mandate, accept the property and request an on-site visit for the day after tomorrow at 10h30
    - As the Agent, reload the mandate page and find the card under "À confirmer"
    - Click "Confirmer la visite"
    - Without changing the day or the time, click "Confirmer"
  expect:
    - The form opens inside the card with the requested day and 10h30, and "Confirmer la visite" is grey
    - After "Confirmer", the page is still this mandate's, at "Suivi des correspondances"
    - The message "Visite confirmée" names the Customer, the date with its year, and 10:30
    - The card shows "Confirmée" and has no button
    - The Customer receives one confirmation e-mail with that date and time
  prototype: .bir/stories/857/prototype/mandate-search-form-open.html
  note: Each run needs a new visit request, on a property without an open visit.
- ac: AC2
  type: covered
  title: Confirm another slot
  note: The same request as AC1 with another day and time; the slot sent is the AC2 controller test's.
- ac: AC3
  type: covered
  title: A slot that can no longer be booked shows Déplacer la visite
  note: The label and the prefill are decided from the clock in one module; on TEST it takes a day of waiting.
- ac: AC4
  type: manual
  title: The same on a listing mandate, staying on that mandate
  as: busy-agent
  start: "partner-central: /mandates/<one of your Listing mandates, published, matched with one of your own Search mandates>"
  steps:
    - As the Customer of that Search mandate, accept this property from the proposal e-mail and request a visit for the day after tomorrow at 10h30
    - As the Agent, reload the Listing mandate's page
    - On the Customer's card, click "Confirmer la visite", choose 11h00, then click "Confirmer"
  expect:
    - The page is still the Listing mandate's, not the Search mandate's
    - The message "Visite confirmée" gives 11:00, and the card shows "Confirmée"
  prototype: .bir/stories/857/prototype/mandate-listing-confirmed.html
  note: Each run needs a new visit request, on a property without an open visit.
- ac: AC5
  type: covered
  title: A success stays on the same mandate page
  note: The redirect and the message are the AC5 controller and template tests'; the scripts of AC1 and AC4 also show it.
- ac: AC6
  type: covered
  title: A failure stays on the same mandate page and says why
  note: Each refusal is one mapping, tested with the server's error codes.
- ac: AC7
  type: covered
  title: Retour closes the form and changes nothing
  note: Tested without JavaScript in the template test and with it in the page-script test.
- ac: AC8
  type: manual
  title: The date field offers only the bookable days on a real phone
  as: busy-agent
  start: "partner-central: /mandates/<one of your mandates with a requested visit>"
  steps:
    - On a phone, tap "Confirmer la visite", then the date
    - Try to choose today, then a day more than 7 days ahead
    - Tap "Retour"
    - Tap the visit's date to open its page, and try the same days in "Jour"
  expect:
    - The phone's own calendar opens in both places
    - Today and the days after the 7th cannot be chosen; if the phone lets you, "Confirmer" answers "Créneau indisponible" on the mandate page and "Ce créneau n'est plus disponible. Choisissez-en un autre." on the visit page
    - Nothing is confirmed
  viewports: [mobile]
  prototype: .bir/stories/857/prototype/mandate-search-form-open.html
  note: Each phone draws its own calendar, which no test of the repository can check. Nothing is confirmed, so it can be run again on the same visit.
- ac: AC9
  type: covered
  title: The visit page still refuses and changes the type, and its confirmation leads where it did
  note: The visit page's and the home page's existing controller and template tests stay unchanged but for the date field.
- ac: AC10
  type: covered
  title: An ended mandate has no button
  note: One template condition, tested on the ended listing fixture.
- ac: AC11
  type: covered
  title: Everything works without JavaScript
  note: The template and controller tests run without any script.
```
