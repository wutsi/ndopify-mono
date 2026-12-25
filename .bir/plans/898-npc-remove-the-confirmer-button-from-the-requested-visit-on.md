# #898 Remove the inline confirmation from the requested visit on a mandate page: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#898](https://github.com/wutsi/ndopify-mono/issues/898) (`UI: yes`)
**Base:** 35e11720279ea3bbb2ac0eb0b0768f9f269c59a6
**Builds on:** #890 ([its plan](../prd/007-contract-auto-renewal/plans/890-dto-esignature-npc-server-a-signed-contract-renews-at-its-en.md))
**Builds on:** #891 ([its plan](../prd/007-contract-auto-renewal/plans/891-dto-esignature-npc-server-the-agent-or-the-customer-stops-th.md))
**Builds on:** #893 ([its plan](893-npc-the-requested-visit-card-on-the-home-page-shows-two-ctas.md))
**Prototype (approved):** [`.bir/stories/898/prototype/`](../stories/898/prototype/index.html)

**Stands on:** #857, #860 and #862 (all merged), whose requested-visit cards, home form and *Planifier une visite*
state this change builds on; #887 (merged in the base). The plan assumes #890 and #891 merged their renewal rows and
stop block on the mandate page, and #893 merged its one-CTA home card; it plans none of their steps.

**Goal:** On either mandate page, a requested Visit's card in *Suivi des correspondances* shows the Visit and links its
date and hour to the Visit page, with no *Confirmer la visite* button and no inline confirmation form. The Visit page
still confirms the Visit and lands on the Visit's mandate page with the existing top flash; the Espace agent home's
requested Visit card and the *Planifier une visite* scheduling state stay unchanged.

**Architecture:** Partner Central only. `visit-detail.html` loses the requested-visit `visit-schedule` include and the
`pageUrl`, `anchor` and `openVisit` parameters; `mandate.html` calls it with four arguments and drops its in-card
outcome; `MandateController` drops `visit=`, `openVisit` and `visitAnsweredInCard`; `VisitController` drops the
`from=mandate` return path so only the home card's `from=home` inline confirmation remains; `mandate.js` stops calling
the shared schedule script and `visit.css` drops the dead form rule. The shared `visit-schedule` fragment and script
keep serving the Espace agent home as #893 leaves them. The approved prototype's delta is folded into
`docs/prototype/partner-central/v2/`.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain HTML/CSS/JS; `kotlin.test`, `mockito-kotlin`, standalone
`MockMvc`, jsoup; `node:test` with jsdom for page scripts; Maven.

**Spec:** the story body of #898 (AC1–AC6, *Dependencies, risks, assumptions and out of scope*) and the approved
prototype `.bir/stories/898/prototype/`.

Paths below are relative to `modules/ndopify-partner-central/` unless stated; `ui/` is
`src/main/kotlin/com/wutsi/ndopify/npc/ui/`, `templates/` is `src/main/resources/templates/`, and tests mirror `ui/`.

## File Structure

| File | Change |
| --- | --- |
| `templates/fragments/visit-detail.html` | Drop the requested-visit `visit-schedule` button/form block and the `pageUrl`, `anchor`, `openVisit` parameters; header comment |
| `templates/mandate.html` | Four-argument `detail(...)` calls; remove both `visitAnsweredInCard` outcome blocks; header comment |
| `ui/mandate/MandateController.kt` | Drop `visit` parameter, `openVisit`, `visitAnsweredInCard` and the in-card outcome placement; KDoc |
| `ui/visit/VisitController.kt` | Drop `FROM_MANDATE` and the `from=mandate` return path; KDoc |
| `ui/visit/VisitCardView.kt` | KDoc: `scheduleUrl` and the slot lists serve the home card's inline form |
| `templates/fragments/visit-schedule.html` | Header comment only: home card only (keep #893's `hide` and `submitLabel` markup) |
| `templates/fragments/visit-schedule.js` | No behavioral change; header comment only: home card only |
| `templates/fragments/visit-outcome.html` | Header comment only: home card only |
| `src/main/assets/js/mandate.js` | Drop the `NdVisitSchedule.init()` call and the header clause |
| `src/main/assets/css/visit.css` | Remove the dead `.match-fragment__form` rule; trim its neighbour's comment |
| `src/test/kotlin/.../ui/mandate/MandateTemplateTest.kt` | AC1, AC2, AC3, AC5 tests; remove #857's form/outcome-in-card tests and #893's mandate AC5 test; update two requested-visit tests |
| `src/test/kotlin/.../ui/visit/VisitControllerTest.kt` | Remove the `from=mandate` tests; AC5 fallback test |
| `src/test/kotlin/.../ui/visit/VisitTemplateTest.kt` | AC4 test: the requested panel keeps its confirmation form |
| `src/test/kotlin/.../ui/home/HomeTemplateTest.kt` | AC6 test: the home requested card keeps its button and form |
| `src/test/js/page-scripts.test.mjs` | Remove the `mandate-visit` fixture and test; home test unchanged |
| `docs/prototype/partner-central/v2/mandate.html`, `assets/js/partner-central.js`, `assets/css/visit.css`, `README.md` | Fold only #898's approved delta into the standing prototype and its README row; never revert #887, #862, #860 or #893 |
| `.bir/stories/898/prototype/` | Approved record only: read on the `bir` branch; never edited |

## Global Constraints

- **SOC-1, SOC-4, KISS-1, KISS-5, YAGNI-1, API-3.** Partner Central only. No server, DTO, demo, endpoint, migration,
  e-mail or configuration change. No new page, component, variant, token or CSS value. Dead #857 mandate plumbing leaves
  with the feature.
- **DRY-1, DS-2, DS-5.** Port the approved prototype's removal; do not redesign it. The request card keeps the shipped
  `.match-fragment` layout without the CTA/form; the *Aucune visite* / *Planifier une visite* fragment stays.
- **WEB-1, WEB-2, WEB-3, WEB-5.** Every page stays server-rendered and works without JavaScript; `visit=<id>` on a
  mandate page opens nothing and shows no error; UI copy stays French; dates use the module's formatter.
- **A11Y-1, A11Y-2, A11Y-3, A11Y-6.** The date-and-hour title link stays the fragment's only control for a requested
  Visit, with its visually hidden suffix naming the card and the medium; the home card's focus and target behaviour is
  unchanged.
- **SEC-1, SEC-2, AUTH-2, TEN-2.** No new input or endpoint. A stale `from=mandate` post falls back to the visit
  page's fixed destination without trusting `back`; the existing visit read and agent check are unchanged.
- **PRIV-2.** No visit code, note or address is added to a mandate card.
- **TDD-1, TDD-2, TDD-3, TDD-8.** Failing test first; each criterion AC1–AC6 has a test named after its label, at its
  level; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`, jsoup and the page-scripts fixtures.
- **DOC-2, DOC-3.** Update the KDoc and template/script comments whose statements stop being true; no comment restates
  the code. No `AGENTS.md`, `GLOSSARY.md`, `PRODUCT.md` or `docs/references/design/` edit.
- **Exact French copy kept:** *Confirmer la visite*, *Déplacer la visite*, *Confirmer*, *Retour*, *Aucune visite*,
  *Planifier une visite*, *Sur place*, *Visite vidéo*, *À confirmer*, *Suivi des correspondances*.
- **Do not change:** the Espace agent home's requested card and #893's `hide`/`submitLabel` behaviour;
  `visit-schedule.html` markup, `visit-card.html`, `visit-schedule.js` logic, `home.css`, `index.html`; the Visit page's
  controls; #862's scheduling state; #891's stop block and `stop`/`stopOpen`; #890's renewal rows; read-only history.

## Review Focus

- **Both mandate surfaces.** `visit-detail` serves the Search mandate's accepted-Match card and the Listing mandate's
  Proposal card; neither renders `[data-visit-schedule]` or `[data-visit-schedule-form]` for a requested Visit, while
  the date/title link (`?back=` origin), state badge, medium and countdown stay; a confirmed Visit keeps its no-CTA
  card and read-only history keeps no countdown and no action.
- **The home card survives #893.** `visit-schedule.html`/`.js` and `visit-card.html` keep #893's one-CTA home card;
  only their comments now name the home alone. `HomeTemplateTest`'s #893 tests and the home page-script test stay green.
- **No dead #857 plumbing.** Grep after the change for `visitAnsweredInCard`, `openVisit`, `fromMandate`,
  `FROM_MANDATE`, `data-visit-schedule` in the mandate templates/controller/class, `match-fragment__form`,
  `mandate-visit` (`ALL_FIXTURES` and fixtures) and `NdVisitSchedule` in `mandate.js` stays empty.
- **Stale and hand-edited input.** `?visit=<id>` on a mandate page renders the same card without a form or error; a
  manual `from=mandate` post to `POST /visits/{id}/schedule` lands on `/mandates/{visit.mandateId}` with the visit
  page's flash and no `visitOutcomeUrl`, never on `back`; a failure from a stale post returns to the visit page.
- **Top flash.** A confirmation from the Visit page still lands on the Visit's mandate page with *Visite confirmée…*
  in the page's top flash and no `[data-visit-outcome]` in *Suivi des correspondances*.
- **Standing prototype.** Fold only #898's delta into `docs/prototype/partner-central/v2/`: keep #887's danger zone and
  `visit.css` comment, #862's scheduling state and #860's home card; never copy a story-prototype file wholesale.
- **Shared error branches in `VisitController`.** Removing `fromMandate` leaves `fromHome` and the visit page's own
  path; every refusal from the visit page still returns to `/visits/{id}?back=…` with its outcome, and the home queue
  still returns to `/#visits-title` with its `visitOutcomeUrl`.

---

### Task 1: Remove the inline confirmation from both mandate cards (AC1, AC2, AC3, AC5)

**Files:**
- Modify: `templates/fragments/visit-detail.html`
- Modify: `templates/mandate.html`
- Modify: `ui/mandate/MandateController.kt`
- Modify: `ui/visit/VisitController.kt`
- Modify: `ui/visit/VisitCardView.kt`
- Test: `src/test/kotlin/.../ui/mandate/MandateTemplateTest.kt`,
  `src/test/kotlin/.../ui/visit/VisitControllerTest.kt`

**Interfaces:**
- Consumes: #891's `stop` parameter and `stopOpen` model attribute in `MandateController`; #893's `visit-detail`
  requested-visit block (which passes `hide = false` and `'Confirmer'` to `visit-schedule`).
- Produces: `fragments/visit-detail :: detail(v, label, scheduleUrl, readOnly)`; `MandateController.show` without the
  `visit` request parameter; `MandateController.render` without `openVisit`; no `visitAnsweredInCard` model attribute;
  `VisitController.schedule` treats every `from` other than `home` as the visit page's path.

- [ ] **Step 1: Failing tests.**

In `MandateTemplateTest`:

1. In `approved - landlord with listing published - an open visit stays in its card`, replace the three
   `[data-visit-schedule]` assertions with:

   ```kotlin
   assertNull(card.selectFirst("[data-visit-schedule]"))
   assertNull(card.selectFirst("[data-visit-schedule-form]"))
   ```

2. In `visits - a requested visit stays in its match card`, replace the three `[data-visit-schedule]` assertions with
   the same two `assertNull` lines.

3. Delete these tests: `AC1 AC8 - the card's form is closed, prefilled with the requested slot and bounded to the
   bookable days`, `AC7 AC11 - the visit parameter opens the form with its button disabled, and Retour closes it`,
   `AC3 - a slot that can no longer be booked reads Deplacer la visite and keeps the requested hour`,
   `AC4 - a listing mandate's card opens the same form and shows the outcome with the cards`,
   `AC5 AC6 - the outcome of a card's confirmation shows with the cards, not at the top of the page`,
   `the outcome of a card's confirmation shows at the top when the page no longer has the cards`,
   `the outcome of a card's confirmation shows at the top when the cards cannot be read`, and (from #893)
   `AC5 - the mandate card keeps its visible disabled button and Confirmer submit`.

4. Add the four tests:

   ```kotlin
   @Test
   fun `AC1 - a search mandate's requested visit card has no confirmation and links to the visit page`() {
       doReturn(VisitFixtures.NOW).whenever(clock).millis()
       withVisits(VisitFixtures.summary(VisitFixtures.requested().copy(mandateId = 201, matchId = 9001)))

       listOf(render(APPROVED), render(APPROVED, "/mandates/201?visit=7001")).forEach { page ->
           val card = page.selectFirst("[data-match-id=9001]")!!
           assertEquals(
               "/visits/7001?back=/mandates/201%23matches-title",
               card.selectFirst("a.match-fragment__title")?.attr("href"),
           )
           assertEquals("sam. 7 novembre 2026 à 10:30", card.selectFirst("[data-visit-when]")?.text())
           assertEquals("À confirmer", card.selectFirst(".match-fragment .status-tag--warning")?.text())
           assertEquals("Sur place", card.selectFirst("[data-visit-medium]")?.text())
           assertEquals("Il reste 47 h pour confirmer", card.selectFirst("[data-visit-timer]")?.text())
           assertNull(card.selectFirst("[data-visit-schedule]"))
           assertNull(card.selectFirst("[data-visit-schedule-form]"))
       }
   }

   @Test
   fun `AC2 - a listing mandate's requested visit card has no confirmation and links to the visit page`() {
       doReturn(VisitFixtures.NOW).whenever(clock).millis()
       publishedListing()
       doReturn(
           listOf(
               VisitFixtures.summary(
                   VisitFixtures.requested().copy(matchId = 9002, mandateId = 204, listingId = 501, customerId = 14),
               ),
           ),
       ).whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)
       val listing = APPROVED.copy(mandateType = MandateType.LISTING)

       listOf(render(listing), render(listing, "/mandates/201?visit=7001")).forEach { page ->
           val card = page.selectFirst("#proposal-9002")!!
           assertEquals(
               "/visits/7001?back=/mandates/203%23proposals-title",
               card.selectFirst("a.match-fragment__title")?.attr("href"),
           )
           assertEquals(
               "sam. 7 novembre 2026 à 10:30",
               card.selectFirst("a.match-fragment__title [data-visit-when]")?.text(),
           )
           assertEquals("À confirmer", card.selectFirst(".match-fragment .status-tag--warning")?.text())
           assertEquals("Sur place", card.selectFirst("[data-visit-medium]")?.text())
           assertEquals("Il reste 47 h pour confirmer", card.selectFirst("[data-visit-timer]")?.text())
           assertNull(card.selectFirst("[data-visit-schedule]"))
           assertNull(card.selectFirst("[data-visit-schedule-form]"))
       }
   }

   @Test
   fun `AC3 - the Planifier une visite state stays on a search match and a listing Proposal`() {
       withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED, proposedAt = proposedAt))
       doReturn(emptyList<VisitSummary>()).whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)
       val search = render(APPROVED).selectFirst("[data-match-id=9001]")!!
       val searchAction = search.selectFirst("[data-match-schedule-link]")!!
       assertEquals("Planifier une visite", searchAction.text())
       assertEquals("/mandates/201/visits?match=9001", searchAction.attr("href"))

       doReturn(VisitFixtures.NOW).whenever(clock).millis()
       publishedListingWithApprovedSearches()
       val listing = render(listingMandate()).selectFirst("#proposal-9002 [data-proposal-visit]")!!
       val action = listing.selectFirst("[data-match-schedule-link]")!!
       assertEquals("Planifier une visite", action.text())
       assertEquals(
           "/mandates/204/visits?match=9002&back=/mandates/203%23proposal-9002-title",
           action.attr("href"),
       )
   }

   @Test
   fun `AC5 - a visit confirmed from the visit page shows the top flash and no in-card outcome`() {
       doReturn(VisitFixtures.NOW).whenever(clock).millis()
       withVisits(VisitFixtures.summary(VisitFixtures.requested().copy(mandateId = 201, matchId = 9001)))
       doReturn(APPROVED).whenever(mandateClient).get(201)

       val page = render(
           get("/mandates/201")
               .flashAttr(VisitController.OUTCOME, VisitController.CONFIRMED)
               .flashAttr(VisitController.OUTCOME_VISIT_URL, "/visits/7001?back=/mandates/201%23matches-title"),
       )

       assertEquals(
           "Visite confirmée : le client a reçu date, adresse et code par e-mail.",
           page.selectFirst("[data-mandate-flash-text]")?.text(),
       )
       assertEquals("alert alert--success", page.selectFirst("[data-mandate-flash]")?.className())
       assertNull(page.selectFirst("[data-visit-outcome]"))
   }
   ```

In `VisitControllerTest`, delete these four tests:
`AC5 - a confirmation from a match card returns to the mandate it was made on`,
`AC1 AC2 - the chosen slot and the requested type are sent once`,
`AC6 AC8 - a failure from a match card returns to the same mandate with its reason and the visit's link`, and
`a match card's form with an invalid origin behaves as the visit page's`. Add:

```kotlin
    @Test
    fun `AC5 - an old mandate card form falls back to the visit page's destination`() {
        val result = mvc.perform(
            post("/visits/7001/schedule")
                .param("date", "2026-11-07").param("time", "10:30").param("type", "ON_SITE")
                .param("from", "mandate").param("back", "/mandates/203#proposals-title"),
        ).andReturn()

        assertEquals("/mandates/204", result.response.redirectedUrl)
        assertEquals(VisitController.CONFIRMED, result.flashMap[VisitController.OUTCOME])
        assertNull(result.flashMap[VisitController.OUTCOME_TEXT])
        assertNull(result.flashMap[VisitController.OUTCOME_VISIT_URL])
    }
```

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateTemplateTest,VisitControllerTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: FAIL — the requested-visit cards still have `[data-visit-schedule]` and `[data-visit-schedule-form]`, the
  in-card outcome hides the top flash (AC5), and the stale `from=mandate` post redirects to the mandate `back`.

- [ ] **Step 3: Implement.**

1. `templates/fragments/visit-detail.html`:
   - Replace its header comment with:

     ```html
     <!--/*
       The visit inside a card of Suivi des correspondances on either mandate (the prototype's `fillVisit`): one
       `.match-fragment` shared by the search and the listing card. Line 1: the calendar icon, the visit's date and
       hour as a linked title (a visually hidden suffix names the card and the medium), and the state badge
       ([stateTag], every status). Line 2: the medium with its icon, then the countdown while requested. The linked
       title opens the visit page, where the visit is confirmed. Without a visit but with a schedule URL, the same box
       is the scheduling state ("Aucune visite", unlinked, no badge) with "Planifier une visite"; with neither it
       renders nothing. Another agent's listing agent card follows, in the fragment's footer. #738: readOnly (an ended
       listing mandate's history) keeps the title link, the tag and the medium but omits the countdown and "Planifier
       une visite".
       v: VisitCardView or null (its `v.visitUrl` carries the origin back link); label: the card's name, for the
       card's screen-reader wording; scheduleUrl: the booking link of the scheduling state, or null when the visit is
       shown — then a null v renders nothing; a Listing Proposal card passes its own eligible Buyer's scheduleUrl
       (#862); readOnly: omit the CTA and the countdown.
     */-->
     <div th:fragment="detail(v, label, scheduleUrl, readOnly)" class="visit-detail visit-detail--match match-fragment"
     ```

   - Delete the requested-visit `<th:block th:if="${v != null and v.status.name() == 'REQUESTED' and !readOnly}" ...>`
     block containing the `visit-schedule` `button` and `form` includes (after #893 it passes `false` and `'Confirmer'`).
     Everything else in the fragment stays, including the scheduling `<a ... data-match-schedule-link>`.

2. `templates/mandate.html`:
   - Replace the `#857` header paragraph (the lines starting `#857: a requested visit's card opens...` through
     `...shows in the page's flash.`) with:

     ```
       A requested visit's card shows the visit and links its date and hour to the visit page, where it is confirmed.
     ```

   - Delete both `<th:block th:if="${visitAnsweredInCard}" th:insert="~{fragments/visit-outcome :: outcome(${visitOutcome}, ${visitOutcomeText}, ${visitOutcomeUrl})}"></th:block>` blocks (in the listing and search sections).
   - Change the two `visit-detail` calls to:

     ```html
     <div th:replace="~{fragments/visit-detail :: detail(${row.visit}, ${row.client}, ${row.scheduleUrl}, ${p.readOnly})}"></div>
     ```

     ```html
     <div th:replace="~{fragments/visit-detail :: detail(${match.visit}, ${match.title + ' · annonce n° ' + match.listingId}, ${scheduleUrl}, ${false})}"></div>
     ```

3. `ui/mandate/MandateController.kt`:
   - In the class KDoc, replace the paragraph `Each match's client may have asked for a visit: ... when the page no
     longer shows its cards.` with:

     ```
      * Each match's client may have asked for a visit: it sits in that match's card, orders the groups, and its linked
      * date opens the visit page where it is confirmed. The visits are another secondary read: failing, they leave the
      * section's "visits unavailable" and hide no match. Past visits aren't shown.
     ```

   - Update the two `VISIT_OUTCOME` comments: the outcome is booking for an accepted match
     (`MandateVisitController`) or confirming a requested one from the visit page (`VisitController`) only.
   - In `show`: delete `@RequestParam(required = false) visit: String?,`; in its `render(...)` call delete
     `, openVisit = visit?.toLongOrNull()` while keeping #891's `stop = stop`; remove the `[visit]` clause from the
     method's KDoc.
   - In `render`: delete the `openVisit: Long? = null,` parameter (keeping #891's `stop: String? = null,`), delete
     `model.addAttribute("openVisit", openVisit)`, and replace the `searchCards` / `answeredInCard` block:

     ```kotlin
             // Answered from a match card, the outcome shows with the cards; without them, at the top of the page.
             val searchCards = (model.getAttribute("matchSection") as? MatchSectionView)?.let { !it.unavailable } == true
             val answeredInCard = model.containsAttribute(VisitController.OUTCOME_VISIT_URL) &&
                 (searchCards || clients != null)
             model.addAttribute("visitAnsweredInCard", answeredInCard)
             (model.getAttribute(VISIT_OUTCOME) as? String)?.let { outcome ->
                 if (!answeredInCard) visitOutcome(outcome, model)
             }
     ```

     with:

     ```kotlin
             (model.getAttribute(VISIT_OUTCOME) as? String)?.let { outcome -> visitOutcome(outcome, model) }
     ```

   - In `visitOutcome`'s KDoc, say the outcome is shown *at the top of the page* (not "when the page no longer has the
     cards"). Keep `[VisitController]` in that KDoc; the import stays.

4. `ui/visit/VisitController.kt`:
   - Replace the KDoc paragraph from `submitted from a card's inline form` through `failure (the WhatsApp-missing video
     visit).` with:

     ```
      * form posting here, then back to the visit page with the [OUTCOME] flash attribute, except a successful
      * confirmation submitted from the Espace agent home card's inline form: it returns to `/#visits-title` with its
      * confirmation text and [OUTCOME_VISIT_URL] (the visit page back to the home visits section) so the home can offer
      * the visit link on a failure (the WhatsApp-missing video visit). A confirmation from the visit page itself still
      * redirects to the visit's mandate page `/mandates/{mandateId}` with that page's `visitOutcome` flash `confirmed`.
     ```

   - Delete `const val FROM_MANDATE = "mandate"` (keep `FROM_HOME`).
   - In `schedule`, replace the `fromMandate` / `when` block with:

     ```kotlin
             // An inline confirmation comes back to the home queue it was made on, not to the visit page.
             val fromHome = form.from == FROM_HOME
             val returnUrl = if (fromHome) "redirect:" + OriginRules.HOME_VISITS else null
     ```

     and delete the `if (fromMandate) { redirect.addFlashAttribute(OUTCOME_VISIT_URL, OriginRules.withBack(...)) }`
     block. Keep the `if (fromHome)` flash and the rest of `schedule` unchanged.

5. `ui/visit/VisitCardView.kt`: in `scheduleUrl`'s KDoc say it is where a requested visit's inline schedule form posts
   *on the Espace agent home*; in the slot-list comment say the lists are for the *Espace agent home's inline
   confirmation*.

- [ ] **Step 4: Run** the Step 2 command again. Expected: PASS.

- [ ] **Step 5: Commit.**

  ```bash
  git add modules/ndopify-partner-central/src/main/resources/templates/fragments/visit-detail.html \
    modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
    modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
    modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitController.kt \
    modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCardView.kt \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitControllerTest.kt
  git commit -m "fix(npc): remove the requested visit's inline confirmation on a mandate page"
  ```

### Task 2: Drop the mandate script call, the dead CSS and fixture, and prove the surfaces that stay (AC4, AC6)

**Files:**
- Modify: `src/main/assets/js/mandate.js`
- Modify: `src/main/assets/js/visit-schedule.js` (header comment only)
- Modify: `templates/fragments/visit-schedule.html` (header comment only)
- Modify: `templates/fragments/visit-outcome.html` (header comment only)
- Modify: `src/main/assets/css/visit.css`
- Test: `src/test/js/page-scripts.test.mjs`, `src/test/kotlin/.../ui/visit/VisitTemplateTest.kt`,
  `src/test/kotlin/.../ui/home/HomeTemplateTest.kt`

**Interfaces:**
- Consumes: Task 1's mandate page with no `[data-visit-schedule-form]`; #893's home card with `hide` and
  `submitLabel` unchanged.
- Produces: a home-only `visit-schedule` comment (markup and script behaviour unchanged); `mandate.js` no longer calls
  `window.NdVisitSchedule.init()`; no `.match-fragment__form` rule; no `mandate-visit` script fixture.

- [ ] **Step 1: Tests.**
  1. In `src/test/js/page-scripts.test.mjs`, delete the `/* #857: ... */` comment and `"mandate-visit",` entry from
     `ALL_FIXTURES`, and delete the test
     `AC1 AC7 - mandate page: the visit's button opens its form, Retour restores it and Confirmer goes busy`. Leave the
     `AC1 AC2 - home visit: ...` test and `"home-visit"` entry unchanged.
  2. In `VisitTemplateTest.kt`, add:

     ```kotlin
     @Test
     fun `AC4 - the requested panel still offers its confirmation form`() {
         val form = panel(render(requested()), "REQUESTED")!!.selectFirst("form[data-schedule-form]")!!

         assertEquals("post", form.attr("method"))
         assertEquals("/visits/7001/schedule", form.attr("action"))
         assertEquals("2026-11-07", form.selectFirst("input[name=date]")?.attr("value"))
         assertEquals("10:30", form.selectFirst("select[name=time] option[selected]")?.attr("value"))
         assertEquals(listOf("ON_SITE", "VIDEO"), form.select("input[name=type]").map { it.attr("value") })
         assertEquals("Confirmer la visite", form.selectFirst("h3")?.text())
         assertEquals("Confirmer", form.selectFirst("button[type=submit]")?.text())
     }
     ```

  3. In `HomeTemplateTest.kt`, add:

     ```kotlin
     @Test
     fun `AC6 - the home requested visit card keeps its button and inline form`() {
         doReturn(VisitFixtures.NOW).whenever(clock).millis()
         doReturn(emptyList<AssignmentSummary>()).whenever(assignmentClient).pending(AGENT.id)
         stubVisits(listOf(VisitFixtures.summary(VisitFixtures.requested())))

         val card = render(get("/")).selectFirst("[data-visit-group=requested] [data-visit-card]")!!
         val button = card.selectFirst("[data-visit-schedule]")!!
         assertEquals("Confirmer la visite", button.ownText().trim())
         assertTrue(button.attr("href").isNotEmpty())
         val form = card.selectFirst("[data-visit-schedule-form]")!!
         assertTrue(form.hasAttr("hidden"))
         assertEquals("/visits/7001/schedule?back=/%23visits-title", form.attr("action"))
     }
     ```

- [ ] **Step 2: Implement.**
  1. `src/main/assets/js/mandate.js`: remove `; a requested visit's button opens its confirmation form in place
     (?visit= without JS) and "Retour" closes it (the shared visit-schedule.js)` from the header comment, and delete
     `window.NdVisitSchedule.init();` from `initMandate()`.
  2. `src/main/assets/js/visit-schedule.js`: replace the header comment with:

     ```js
     /*
      * Requested visit's inline schedule form on the Espace agent home (fragments/visit-schedule.html,
      * fragments/visit-card.html): the card's button opens the form in place (?visit= without JS) and is hidden while
      * the form is open, "Retour" closes it, resets its fields and shows the button again, a submitted form's button
      * goes busy, and the outcome of the last action gets the focus. The form posts without this file.
      */
     ```

     Leave the script body unchanged.
  3. `templates/fragments/visit-schedule.html`: replace the header comment with:

     ```html
     <!--/*
       The requested visit's one action and its form, on the Espace agent home card (visit-card). The button is a link
       to the page with ?visit=<id> without JavaScript; the script opens the form in place and hides the button while
       the form is open (`hide`), and Retour closes the form, resets its fields and shows the button again. The fields
       name the card; the time stays a list, the day is a date field bounded to the 7 bookable days. The form posts
       v.scheduleUrl with the card's type and from=home; `submitLabel` is the submit's text and the formClass is
       visit-card__form.
     */-->
     ```

     Leave both fragment signatures and all markup unchanged.
  4. `templates/fragments/visit-outcome.html`: replace the header comment with:

     ```html
     <!--/*
       The outcome of confirming a requested visit from the Espace agent home card's inline form. `outcome` is
       VisitController's flash outcome, `text` its confirmation text (null on a failure), `visitUrl` where the "Changer
       le type de visite" link goes (the visit page with the home origin, set by the home card; only an outcome without
       a link leaves it null).
     */-->
     ```

  5. `src/main/assets/css/visit.css`: delete the `#857` `.match-fragment__form` rule and replace the comment above
     `.visit-detail--match a.match-fragment__title` with:

     ```css
     /* The slot is never cut: on a phone the date wraps beside its badge, inside the same 44px line. The offer's number
        keeps its ellipsis. */
     ```

- [ ] **Step 3: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='VisitTemplateTest,HomeTemplateTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`,
  then `mvn -pl modules/ndopify-partner-central -am test` (which runs the page-script tests). Expected: PASS.

- [ ] **Step 4: Commit.**

  ```bash
  git add modules/ndopify-partner-central/src/main/assets/js/mandate.js \
    modules/ndopify-partner-central/src/main/assets/js/visit-schedule.js \
    modules/ndopify-partner-central/src/main/resources/templates/fragments/visit-schedule.html \
    modules/ndopify-partner-central/src/main/resources/templates/fragments/visit-outcome.html \
    modules/ndopify-partner-central/src/main/assets/css/visit.css \
    modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitTemplateTest.kt \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt
  git commit -m "fix(npc): drop the mandate visit form's script call, styles and fixture"
  ```

### Task 3: Fold the approved delta into the standing prototype and verify (AC1, AC2, AC3)

**Files:**
- Modify: `docs/prototype/partner-central/v2/mandate.html`
- Modify: `docs/prototype/partner-central/v2/assets/js/partner-central.js`
- Modify: `docs/prototype/partner-central/v2/assets/css/visit.css`
- Modify: `docs/prototype/partner-central/v2/README.md`
- Reference only: `.bir/stories/898/prototype/` (approved record; never edited)

- [ ] **Step 1: Fold only #898's delta into `docs/prototype/partner-central/v2/`.**
  1. `mandate.html`: in both visit fragments (`data-match-visit` and `data-proposal-visit`), delete the
     `<a class="btn btn--secondary btn--compact match-fragment__cta" data-visit-schedule hidden></a>` and the
     `<form method="post" class="match-fragment__form" novalidate data-visit-schedule-form hidden> … </form>` blocks.
     Update the two comments above them to keep the #630 description and drop #857's sentence; the linked
     `data-visit-title`, status badge, facts/countdown and the `.match-fragment--empty` scheduling fragments stay.
  2. `assets/js/partner-central.js`: in `fillVisit`, delete the `#630`/`#857` CTA/form comment and the block from
     `var link = $("[data-visit-schedule]", box);` through the final
     `if (new URLSearchParams(window.location.search).get("visit") === String(visit.id)) { … }`; update the comment
     above `fillVisit` to drop the CTA sentence, and in `renderProposals` change the comment to
     `// visit stays readable (title link) without its countdown.` Leave `visit.js` and the home card untouched.
  3. `assets/css/visit.css`: delete the `#857` `.match-fragment__form` rule and replace the comment above
     `.visit-detail--match a.match-fragment__title` with:

     ```css
     /* The slot is never cut: on a phone the date wraps beside its badge, inside the same 44px line. The offer's number
        keeps its ellipsis. */
     ```

     Do not touch the `.visit-close` comment from #887.
  4. `README.md`: add one row after the `(#887)` row:

     ```
     | `mandate.html`, `assets/js/partner-central.js`, `assets/css/visit.css`, `README.md` (#898) | **A requested Visit is no longer confirmed from its card on a mandate page.** In both mandates' *Suivi des correspondances*, a requested Visit's `.match-fragment` card keeps its calendar icon, linked date-and-hour title to the Visit page, state badge, medium and countdown, and has no *Confirmer la visite* / *Déplacer la visite* button nor inline confirmation form; `mandate.html?id=204&visit=7001` opens nothing, and a confirmation from `visit.html` lands on the Visit's mandate page with the top success flash. The *Aucune visite* / *Planifier une visite* scheduling state, read-only history, #887's visit page, #862's schedule page and #860's home requested card are unchanged. Review with `mandate.html?id=204`, `mandate.html?id=203&listing=published`, both with `&visit=7001`, `mandate.html?id=204#match-9011` and `mandate.html?id=203&listing=published#proposal-2061`. |
     ```

  5. Do not copy any story-prototype file wholesale over v2: the approved copy predates #887's visit page/README
     changes, and #893 may have changed `index.html`, `assets/js/visit.js`, `assets/css/home.css` and README.

- [ ] **Step 2: Check in a browser** at 390 and 1440 px that `mandate.html?id=204` and
  `mandate.html?id=203&listing=published` show each requested Visit card with its title link, badge, medium and
  countdown and no button or form; both with `&visit=7001` open nothing; `#match-9011` and `#proposal-2061` keep
  *Planifier une visite*; `index.html`'s requested cards and `visit.html?id=7001` are unchanged; the render matches
  `.bir/stories/898/prototype/`.

- [ ] **Step 3: Run** `mvn -pl modules/ndopify-partner-central -am verify`. Expected: `BUILD SUCCESS` (ktlint, all
  tests, page scripts, the coverage gate).

- [ ] **Step 4: Commit.**

  ```bash
  git add docs/prototype/partner-central/v2/mandate.html \
    docs/prototype/partner-central/v2/assets/js/partner-central.js \
    docs/prototype/partner-central/v2/assets/css/visit.css \
    docs/prototype/partner-central/v2/README.md
  git commit -m "docs(prototype): remove the mandate card's inline visit confirmation"
  ```

## QA

```yaml
- ac: AC1
  type: manual
  title: A requested Visit card on a Search mandate has no confirmation
  as: busy-agent
  start: "partner-central: /mandates/<one of your Search mandates>"
  steps:
    - As the Customer, open the link of a proposal e-mail for this mandate, accept the property and request an on-site visit for the day after tomorrow at 10h30
    - As the Agent, reload the mandate page and find the card under "À confirmer"
    - Read the card, then add ?visit=<the requested Visit's id> to the page URL and reload
    - Click the date and hour of the requested Visit
  expect:
    - The card shows the date and hour, "À confirmer", "Sur place" or "Visite vidéo", and the countdown
    - The card has no "Confirmer la visite" nor "Déplacer la visite" button and no form, with or without ?visit= in the URL
    - The date and hour open the Visit page
  prototype: .bir/stories/898/prototype/partner-central/mandate.html
  note: Review the prototype at mandate.html?id=204 and mandate.html?id=204&visit=7001; each run needs a new Visit request on a property without an open Visit.
- ac: AC2
  type: manual
  title: A requested Visit card on a Listing mandate has no confirmation
  as: busy-agent
  start: "partner-central: /mandates/<one of your Listing mandates, published, with a sent Proposal to a Customer whose e-mail you can read>"
  steps:
    - As the Customer of that Proposal's Search mandate, accept this property from the proposal e-mail and request an on-site visit for the day after tomorrow at 10h30
    - As the Agent, reload the Listing mandate's page and find the Customer's card under "À confirmer"
    - Read the card, then add ?visit=<the requested Visit's id> to the page URL and reload
    - Click the date and hour of the requested Visit
  expect:
    - The card shows the date and hour, "À confirmer", the medium and the countdown
    - The card has no "Confirmer la visite" nor "Déplacer la visite" button and no form, with or without ?visit= in the URL
    - The date and hour open the Visit page
  prototype: .bir/stories/898/prototype/partner-central/mandate.html
  note: Review the prototype at mandate.html?id=203&listing=published and mandate.html?id=203&listing=published&visit=7301; each run needs a new Visit request on a property without an open Visit.
- ac: AC3
  type: covered
  title: The Planifier une visite state stays
  note: MandateTemplateTest's AC3 test pins the empty-visit fragment and its scheduling link on a Search match and a Listing Proposal; #862's tests stay green.
- ac: AC4
  type: covered
  title: The Visit page still confirms a requested Visit
  note: VisitTemplateTest's AC4 test pins the requested panel's form action, day, time, type and Confirmer submit; VisitControllerTest's schedule tests stay green.
- ac: AC5
  type: covered
  title: A confirmation from the Visit page lands on the Visit's mandate page
  note: MandateTemplateTest's AC5 test pins the top success flash and no in-card outcome; VisitControllerTest's AC5 test pins the stale mandate-post fallback to /mandates/{visit.mandateId}.
- ac: AC6
  type: covered
  title: The Espace agent home's requested Visit card keeps its confirmation
  note: HomeTemplateTest's AC6 test and #893's home template and page-script tests stay green; the shared fragment and script keep their home behaviour.
```
