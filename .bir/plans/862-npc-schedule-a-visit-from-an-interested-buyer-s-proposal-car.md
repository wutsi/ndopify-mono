# #862 Schedule a Visit from an interested Buyer's Proposal card: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#862](https://github.com/wutsi/ndopify-mono/issues/862) (`UI: yes`)
**Base:** e36bae54e165ebf83eb395e0badd05a485cf22d2
**Builds on:** none
**Prototype (approved):** [`.bir/stories/862/prototype/`](../stories/862/prototype/README.md)

**Goal:** On a Listing mandate's *Suivi des correspondances*, an accepted own Buyer's Proposal card with no open Visit
shows the same *Aucune visite* / *Planifier une visite* scheduling state as the Search mandate's Match card. The action
opens the existing schedule page for the Buyer's Search mandate with that Property preselected, and the page's back
links, Annuler and outcome redirects return to that Proposal card.

**Architecture:** Partner Central only. `ListingViews.clients` builds the schedule URL for an eligible own-Buyer
Proposal row; `MandateController.listingClients` passes the Listing's publication and mandate id; `mandate.html` renders
the shared `visit-detail` fragment with that URL. `MandateVisitController` gains the validated `back` origin
(`OriginRules`) for its schedule page and redirects; `mandate/visit.html` follows it on *← Mandat*, *Annuler* and the
form action. No server, DTO, e-mail, schedule field, validation or resulting Visit changes.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain HTML/CSS; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`,
jsoup.

**Spec:** the story body of #862 (AC1–AC8, *Assumptions*) and the approved prototype
`.bir/stories/862/prototype/`. It builds on #857, already merged: the shared Visit fragment takes
`detail(v, label, scheduleUrl, readOnly, pageUrl, anchor, openVisit)` and the mandate page model carries `openVisit`
and `visitAnsweredInCard`. This plan starts from that merged signature and does not re-plan any #857 step.

Paths below are relative to `modules/ndopify-partner-central/` unless noted; the standing prototype is under the
repository root (`docs/prototype/partner-central/v2/`).

## File Structure

| File | Change |
| --- | --- |
| `src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt` | `ProposalRow.scheduleUrl` |
| `src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt` | Eligibility and schedule URL for an accepted own Buyer's Proposal card |
| `src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt` | Passes the Listing's publication and mandate id to `ListingViews.clients` |
| `src/main/resources/templates/mandate.html` | Listing Proposal card renders the shared scheduling state; comments updated |
| `src/main/resources/templates/fragments/visit-detail.html` | Comment: a Listing Proposal card passes a `scheduleUrl` for its own Buyer (#862) |
| `src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitController.kt` | Validated `back` origin on the schedule page and its return redirects |
| `src/main/resources/templates/mandate/visit.html` | *← Mandat*, *Annuler* and the form action follow the validated origin |
| `docs/prototype/partner-central/v2/{mandate.html,assets/js/partner-central.js,README.md}` (repository root) | Fold the approved #862 delta into the standing prototype, keeping #857's delta (including `assets/js/visit.js`'s date-field `fillSlots`) |
| Tests | `ListingViewsTest`, `MandateTemplateTest`, `MandateVisitControllerTest`, `MandateVisitTemplateTest` |

## Global Constraints

- **SOC-1, SOC-4, KISS-1, KISS-5, YAGNI-1, API-3.** Partner Central only. No server, DTO, endpoint, configuration,
  e-mail or Visit-lifecycle change. Reuse the shared `visit-detail` fragment, `VisitCards`, `VisitSlots`,
  `MandateVisitRules` and `OriginRules`; add no new page, component, CSS, token or variant.
- **DRY-1.** Eligibility lives once in `ListingViews.clients`; origin validation and encoding live in `OriginRules`;
  the outcome copy stays in `MandateController.visitOutcome`; the schedule page's fields and validation stay in
  `MandateVisitRules`.
- **TDD-1, TDD-2, TDD-3, TDD-8.** Failing test first; each criterion has a test named after its `AC<n>` at its level;
  standalone `MockMvc`, `kotlin.test`, `mockito-kotlin` and jsoup as the module already does.
- **WEB-1, WEB-2, WEB-3, WEB-5.** The schedule state is a server-rendered link and the schedule page's existing form
  posts without any script. French copy; no date or amount formatting is added by this story.
- **A11Y-2, A11Y-3, A11Y-6.** Reuse the fragment's labelled `Planifier une visite` link in reading order; no new
  target or visual style.
- **SEC-1, SEC-2, AUTH-2, TEN-2.** `OriginRules.of` accepts only a same-origin home or `/mandates/<id>` path with a
  safe fragment and query; anything else falls back to the Buyer's Search mandate. Another Agent's Buyer is never
  read, linked or given a schedule URL. No new endpoint or data write.
- **DS-1, DS-2, DS-5.** Port the approved prototype; reuse the shipped `.visit-detail--match.match-fragment` /
  `.match-fragment--empty` layout and `btn btn--secondary btn--compact` CTA. Do not redesign; add no component.
- **PRIV-2.** The card names only what it already names; no new customer field, note, code, address or contact is
  shown.
- **DOC-2, DOC-3.** Update the KDoc and template comments whose rule changes; no comment restates the code.
- **Exact copy:** *Aucune visite*, *Planifier une visite*, *← Mandat*, *Annuler*; the mandate page's existing outcome
  wording stays unchanged.
- **Do not change:** the schedule page's fields, validation, `CreateMatchVisitRequest`, the resulting Visit, the
  Search mandate's Match card, the Espace agent home, offer pages, e-mails, or the glossary.

## Review Focus

- **Building on #857 (merged).** Use #857's seven-parameter `visit-detail` call, `${openVisit}` model attribute and
  its `answeredInCard` rule (a card's inline confirmation outcome shows with the cards only when the search section is
  readable or the listing clients are, otherwise at the top); do not remove or re-add #857's inline requested-visit
  form or outcome fragment. #862's *Planifier une visite* sets only `VISIT_OUTCOME`, never
  `VisitController.OUTCOME_VISIT_URL`, so its booking outcome stays in the existing top mandate flash.
- **Two mandate ids.** The schedule page is `/mandates/{buyer-search-mandate-id}/visits?match={matchId}`; the return
  origin is `/mandates/{listing-mandate-id}#proposal-{matchId}-title` (the Listing's `mandateId`). Never use the
  Search mandate id in the return origin or the Listing mandate id in the schedule page path.
- **Eligibility.** Own Buyer only (`mandate != null`), Search mandate `APPROVED`, Match `ACCEPTED`, no open Visit
  (`visit == null` in the requested/upcoming map), no hosted Visit, active Listing mandate (`!readOnly`),
  `listingPublished`, and the visits read available (`!cards.unavailable`). A completed Visit does not block a new
  booking. A failed visits read must show no scheduling state. An ended Listing mandate stays read-only.
- **Origin safety.** A forged, external or malformed `back` never becomes an off-site redirect; it falls back to the
  Buyer's Search mandate. A validation error keeps the validated origin on the re-rendered form. Success and every
  refusal map return to the same validated origin.
- **Existing search flow.** With no `back`, `MandateVisitController` and `mandate/visit.html` behave exactly as today
  (`/mandates/{search-id}#contact-title` on booking, `/mandates/{search-id}` on the page). The ended Listing mandate
  still has no `[data-match-schedule-link]`.
- **Standing prototype.** Fold only the #862 delta into `docs/prototype/partner-central/v2/`, keeping #857's merged
  delta: its inline requested-visit form and `fillVisit`, its two `visit.css` rules, `visit.html`'s date field and
  `assets/js/visit.js`'s date-field `fillSlots` (which #857 shipped outside its plan). The story prototype was captured
  on the pre-#857 baseline: never copy its `mandate.html`, `partner-central.js`, `visit.html`, `visit.css` or
  `visit.js` wholesale over v2. Add #862's row and review section to `README.md` after #857's row, dropping the
  story-prototype-only sentences that say #857's inline confirmation is not reproduced and that the prototype carries
  only #862's delta.
- **No scope creep.** Do not move the booking outcome into the card, alter the schedule page's fields or validation,
  or add scheduling for another Agent's Buyer.

---

### Task 1: The approved prototype port and the Proposal card's scheduling state

**Files:** Modify `src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt`,
`src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt`,
`src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`,
`src/main/resources/templates/mandate.html`, `src/main/resources/templates/fragments/visit-detail.html`,
and `docs/prototype/partner-central/v2/{mandate.html,assets/js/partner-central.js,README.md}` at the repository root.
Test: `ListingViewsTest`, `MandateTemplateTest`.

- [ ] **Step 1: Fold #862 into the standing prototype.** The standing `docs/prototype/partner-central/v2/` already
  carries #857, while the story prototype in `.bir/stories/862/prototype/` (on the `bir` branch: `git fetch origin bir`,
  then `git show origin/bir:<file>`) was captured on the pre-#857 baseline. Fold only #862's delta into the current
  `mandate.html`, `assets/js/partner-central.js` and `README.md`, keeping every #857 change in place:
  - `mandate.html`: add the `data-proposal-schedule` *Aucune visite* / *Planifier une visite* block after the
    proposal template's `data-proposal-visit` block; leave #857's `data-visit-schedule` button and
    `data-visit-schedule-form` in both `data-match-visit` and `data-proposal-visit` blocks.
  - `assets/js/partner-central.js`: add #862's hunks only — `withQuery`, the Match 9308 fixture on Search mandate 206
    (Listing 501), `proposalSearchMatch`, `savedProposalVisit`, `savedProposalVisitBySearchMatch`,
    `renderListingProposals(..., currentListing)` with the saved-visit and schedule-box handling and its call site's
    `listing` argument, `scrollToHash`, the planned listing flash, and `initMandateVisit`'s `backOrigin` handling with
    `withQuery`; keep #857's `fillVisit`.
  - `README.md`: add #862's row after #857's row and its review section, dropping the story-prototype-only sentences
    that say #857's inline requested-visit confirmation form is not reproduced and that the prototype carries only
    #862's delta.
  Never copy `mandate.html`, `partner-central.js`, `visit.html`, `visit.css` or `assets/js/visit.js` wholesale from the
  story prototype: its `visit.css`, `visit.html` and `visit.js` predate #857 (whose `fillSlots` date field is now in
  `assets/js/visit.js`). Check at 390 px and 1440 px that
  `mandate.html?id=301&listing=published` and `mandate/visit.html?id=303&match=9301&back=mandate.html%3Fid%3D301%26listing%3Dpublished%23proposal-3031-title`
  show the approved look and that #857's inline form and `visit.html` date field still work. Commit
  `docs(prototype): show the #862 visit scheduling state`.
- [ ] **Step 2: Failing tests.** In `ListingViewsTest`, extend the `clients(...)` helper with `mandates`, `listingPublished`
  and `listingMandateId` parameters (defaults keep existing calls unchanged), then add:

  ```kotlin
  private val approvedSearches = SEARCHES.map { it.copy(status = MandateStatus.APPROVED) }

  @Test
  fun `AC1 AC2 - an eligible own-buyer Proposal card links to the schedule page with its origin`() {
      val view = clients(mandates = approvedSearches, listingPublished = true, listingMandateId = 203).proposals

      val row = view.rows.first { it.matchId == 9002L }
      assertEquals(
          "/mandates/204/visits?match=9002&back=/mandates/203%23proposal-9002-title",
          row.scheduleUrl,
      )
      assertNull(view.rows.first { it.matchId == 9001L }.scheduleUrl)
      assertNull(view.rows.first { it.matchId == 9004L }.scheduleUrl)
  }

  @Test
  fun `AC5 - another agent's accepted Buyer has no schedule link`() {
      val view = clients(mandates = approvedSearches, listingPublished = true, listingMandateId = 203).proposals

      val other = view.rows.first { it.matchId == 9003L }
      assertTrue(other.otherAgent)
      assertNull(other.scheduleUrl)
  }

  @Test
  fun `AC6 - ineligible Proposal cards have no schedule link`() {
      val withVisit = clients(
          visits = listOf(visit()),
          mandates = approvedSearches,
          listingPublished = true,
          listingMandateId = 203,
      ).proposals
      assertNull(withVisit.rows.first { it.matchId == 9002L }.scheduleUrl)

      val completed = clients(
          visits = listOf(visit(status = VisitStatus.COMPLETED)),
          mandates = approvedSearches,
          listingPublished = true,
          listingMandateId = 203,
      ).proposals
      assertNotNull(completed.rows.first { it.matchId == 9002L }.scheduleUrl)

      val hostedVisit = clients(
          hostedVisits = listOf(hosted()),
          mandates = approvedSearches,
          listingPublished = true,
          listingMandateId = 203,
      ).proposals
      assertNull(hostedVisit.rows.first { it.matchId == 9002L }.scheduleUrl)

      val notApproved = clients(
          mandates = SEARCHES.map { it.copy(status = MandateStatus.UNDER_OFFER) },
          listingPublished = true,
          listingMandateId = 203,
      ).proposals
      assertNull(notApproved.rows.first { it.matchId == 9002L }.scheduleUrl)

      val unpublished = clients(
          mandates = approvedSearches,
          listingPublished = false,
          listingMandateId = 203,
      ).proposals
      assertNull(unpublished.rows.first { it.matchId == 9002L }.scheduleUrl)

      val unavailable = clients(
          visits = null,
          mandates = approvedSearches,
          listingPublished = true,
          listingMandateId = 203,
      ).proposals
      assertNull(unavailable.rows.first { it.matchId == 9002L }.scheduleUrl)
  }

  @Test
  fun `AC7 - an ended Listing mandate has no schedule link`() {
      val view = clients(
          mandates = approvedSearches,
          listingPublished = true,
          listingMandateId = 203,
          readOnly = true,
      ).proposals

      assertNull(view.rows.first { it.matchId == 9002L }.scheduleUrl)
  }
  ```

  In `MandateTemplateTest`, add the helper and tests after `publishedListing()`; they use the post-#857
  `visit-detail` fragment:

  ```kotlin
  private fun publishedListingWithApprovedSearches() {
      publishedListing()
      doReturn(ListingViewsTest.SEARCHES.map { it.copy(status = MandateStatus.APPROVED) })
          .whenever(mandateClient).searchByIds(listOf(207L, 204L, 305L), AGENT.id)
  }

  @Test
  fun `AC1 AC2 - a Listing Proposal card schedules its own Buyer's Visit`() {
      doReturn(VisitFixtures.NOW).whenever(clock).millis()
      publishedListingWithApprovedSearches()

      val page = render(listingMandate())
      val box = page.selectFirst("#proposal-9002 [data-proposal-visit]")!!

      assertTrue(box.selectFirst(".match-fragment")!!.hasClass("match-fragment--empty"))
      assertEquals("Aucune visite", box.selectFirst(".match-fragment__title")?.text())
      assertNull(box.selectFirst("[data-visit-when]"))
      val action = box.selectFirst("[data-match-schedule-link]")!!
      assertEquals("Planifier une visite", action.text())
      assertEquals(
          "/mandates/204/visits?match=9002&back=/mandates/203%23proposal-9002-title",
          action.attr("href"),
      )
      assertTrue(action.hasClass("btn--secondary"))
      assertTrue(action.hasClass("btn--compact"))
  }

  @Test
  fun `AC3 - a booked Visit replaces the scheduling state on the Proposal card`() {
      doReturn(VisitFixtures.NOW).whenever(clock).millis()
      publishedListingWithApprovedSearches()
      doReturn(
          listOf(
              VisitFixtures.summary(
                  VisitFixtures.confirmed().copy(matchId = 9002, mandateId = 204, listingId = 501, customerId = 14),
              ),
          ),
      ).whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)

      doReturn(listingMandate()).whenever(mandateClient).get(201)
      val page = render(
          get("/mandates/201").flashAttr(MandateController.VISIT_OUTCOME, MandateController.VISIT_SCHEDULED),
      )
      val card = page.selectFirst("#proposal-9002")!!

      assertEquals(
          "Visite planifiée : le client a reçu par e-mail la date, l'adresse et son code.",
          page.selectFirst("[data-mandate-flash-text]")?.text(),
      )
      assertNotNull(card.selectFirst("[data-proposal-visit] [data-visit-title]"))
      assertNull(card.selectFirst("[data-match-schedule-link]"))
  }

  @Test
  fun `AC5 - another agent's Buyer keeps its Proposal card unchanged`() {
      publishedListingWithApprovedSearches()

      val card = render(listingMandate()).selectFirst("#proposal-9003")!!

      assertNull(card.selectFirst("[data-proposal-visit]"))
      assertNull(card.selectFirst("[data-match-schedule-link]"))
      assertNull(card.selectFirst("[data-proposal-link]"))
      assertNotNull(card.selectFirst("[data-proposal-protected]"))
  }

  @Test
  fun `AC6 - ineligible Listing Proposal cards show no scheduling state`() {
      publishedListingWithApprovedSearches()
      val proposed = render(listingMandate()).selectFirst("#proposal-9001")!!
      assertNull(proposed.selectFirst("[data-proposal-visit]"))
      assertNull(proposed.selectFirst("[data-match-schedule-link]"))

      publishedListing()
      assertNull(render(listingMandate()).selectFirst("[data-listing-proposals] [data-match-schedule-link]"))

      publishedListingWithApprovedSearches()
      doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.DRAFT)).whenever(listingClient).get(501)
      assertNull(render(listingMandate()).selectFirst("[data-listing-proposals] [data-match-schedule-link]"))

      publishedListingWithApprovedSearches()
      doReturn(
          listOf(
              VisitFixtures.summary(
                  VisitFixtures.requested().copy(matchId = 9002, mandateId = 204, listingId = 501, customerId = 14),
              ),
          ),
      ).whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)
      val open = render(listingMandate()).selectFirst("#proposal-9002")!!
      assertNotNull(open.selectFirst("[data-proposal-visit]"))
      assertNull(open.selectFirst("[data-match-schedule-link]"))

      doThrow(ResourceAccessException("down")).whenever(visitClient).searchByListings(any(), any(), any(), any())
      val unavailable = render(listingMandate())
      assertEquals(4, unavailable.select("[data-proposal]").size)
      assertNull(unavailable.selectFirst("[data-listing-proposals] [data-match-schedule-link]"))
  }

  @Test
  fun `AC7 - an ended Listing mandate keeps its Proposal cards read-only`() {
      val answered = ListingViewsTest.PROPOSALS.filter {
          it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
      }
      endedListing(MandateStatus.CLOSED, ListingStatus.RENTED, answered)

      val page = render(get("/mandates/201"))

      assertNotNull(page.selectFirst("[data-listing-proposals] [data-proposal]"))
      assertNull(page.selectFirst("[data-listing-proposals] [data-proposal-visit]"))
      assertNull(page.selectFirst("[data-listing-proposals] [data-match-schedule-link]"))
  }
  ```

  (The `clients(...)` helper keeps its existing defaults; add `mandates: Collection<MandateSummary> = SEARCHES`,
  `listingPublished: Boolean = false`, `listingMandateId: Long? = null` and pass all three to `ListingViews.clients`.)
- [ ] **Step 3: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='ListingViewsTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (repository root). Expected: compile errors on `ProposalRow.scheduleUrl` and the new parameters.
- [ ] **Step 4: Implement the view rule.** In `ListingView.kt`, add to `ProposalRow` after `visit`:

  ```kotlin
  /**
   * The schedule page of the Buyer's Search mandate, with the Property preselected and this Proposal card as the
   * origin; null when the card offers no scheduling state (#862).
   */
  val scheduleUrl: String? = null,
  ```

  In `ListingViews.kt`, import `MandateStatus` and `OriginRules`, add `listingPublished: Boolean = false` and
  `listingMandateId: Long? = null` to `clients(...)`, and before `rows` build:

  ```kotlin
  val scheduleListing = listingMandateId?.takeIf { !readOnly && listingPublished && !cards.unavailable }
  ```

  Inside the row mapping, after `val hostedVisit = ...`, compute and pass:

  ```kotlin
  val scheduleUrl = if (
      scheduleListing != null && mandate != null && mandate.status == MandateStatus.APPROVED &&
      match.status == MatchStatus.ACCEPTED && visit == null && hostedVisit == null
  ) {
      OriginRules.withBack(
          "/mandates/${mandate.id}/visits?match=${match.id}",
          OriginRules.mandate(scheduleListing, "proposal-${match.id}-title"),
      )
  } else {
      null
  }
  ```

  and add `scheduleUrl = scheduleUrl,` to the `ProposalRow(...)` call. Update the `clients` KDoc: a Listing mandate's
  active published page passes `listingPublished` and `listingMandateId`; only its own Buyer's accepted Match with no
  open Visit gets `scheduleUrl`, never another Agent's Buyer, an ended mandate or a failed visits read.
- [ ] **Step 5: Wire the Listing page.** In `MandateController.listingClients`, add to the `ListingViews.clients(...)`
  call:

  ```kotlin
  listingPublished = listing.status == ListingStatus.PUBLISHED,
  listingMandateId = listing.mandateId,
  ```

- [ ] **Step 6: Port the template.** In `templates/mandate.html`, replace the listing Proposal card's Visit block
  (the #857 call carries seven arguments) with:

  ```html
  <div th:if="${row.interested and (row.visit != null or row.scheduleUrl != null)}" data-proposal-visit>
      <div th:replace="~{fragments/visit-detail :: detail(${row.visit}, ${row.client}, ${row.scheduleUrl}, ${p.readOnly}, |/mandates/${m.id}|, |proposal-${row.matchId}-title|, ${openVisit})}"></div>
  </div>
  ```

  Update the listing *Suivi des correspondances* template comment (#738 block and header comment) to say an own
  Buyer's accepted Proposal card with no open Visit and an active published Listing shows the shared scheduling state
  (#862), while another Agent's Buyer, an ended mandate and a failed visits read show none. In
  `templates/fragments/visit-detail.html`, update the header comment sentence that says the listing card never books:
  a Listing Proposal card passes a `scheduleUrl` for its own eligible Buyer (#862). Do not change the fragment's HTML.
- [ ] **Step 7: Run** the Step 3 command. Expected: PASS. Also run the full partner-central tests
  `mvn -pl modules/ndopify-partner-central -am test`. Commit `feat(npc): schedule a visit from a listing proposal card`.

### Task 2: The schedule page's validated origin and return to the Proposal card

**Files:** Modify `src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitController.kt` and
`src/main/resources/templates/mandate/visit.html`. Test: `MandateVisitControllerTest`, `MandateVisitTemplateTest`.

- [ ] **Step 1: Failing tests.** In `MandateVisitControllerTest`, add after the show tests and create tests:

  ```kotlin
  @Test
  fun `AC2 - show keeps a validated origin for the back links and form action`() {
      val result = mvc.perform(
          get("/mandates/201/visits")
              .param("match", "9002")
              .param("back", "/mandates/203#proposal-9002-title"),
      ).andReturn()

      assertEquals("/mandates/203#proposal-9002-title", model(result)["back"])
      assertEquals("← Mandat", model(result)["backLabel"])
      assertEquals("?back=/mandates/203%23proposal-9002-title", model(result)["pageQuery"])
  }

  @Test
  fun `a forged, missing or home origin follows the shared back convention`() {
      val forged = mvc.perform(
          get("/mandates/201/visits").param("back", "https://evil.example/mandates/203"),
      ).andReturn()
      assertEquals("/mandates/201", model(forged)["back"])
      assertEquals("← Mandat", model(forged)["backLabel"])
      assertEquals("", model(forged)["pageQuery"])

      val home = mvc.perform(get("/mandates/201/visits").param("back", "/")).andReturn()
      assertEquals("/", model(home)["back"])
      assertEquals("← Accueil", model(home)["backLabel"])
  }

  @Test
  fun `AC3 - create with a validated origin returns to the Proposal card`() {
      val result = mvc.perform(
          validForm("ON_SITE").param("back", "/mandates/203#proposal-9002-title"),
      ).andReturn()

      assertEquals("redirect:/mandates/203#proposal-9002-title", result.modelAndView?.viewName)
      assertEquals(MandateController.VISIT_SCHEDULED, outcome(result))
      verify(visitClient).createForMatch(any(), any())
  }

  @Test
  fun `AC4 - a refused booking with a validated origin returns to the Proposal card`() {
      doThrow(conflict(ErrorCode.VISIT_INVALID_SLOT)).whenever(visitClient).createForMatch(any(), any())

      val result = mvc.perform(
          validForm().param("back", "/mandates/203#proposal-9002-title"),
      ).andReturn()

      assertEquals("redirect:/mandates/203#proposal-9002-title", result.modelAndView?.viewName)
      assertEquals(MandateController.VISIT_INVALID_SLOT, outcome(result))
  }

  @Test
  fun `create keeps the origin when the form has errors`() {
      val result = mvc.perform(
          form("matchId" to "9999", "date" to "", "time" to "", "type" to "")
              .param("back", "/mandates/203#proposal-9002-title"),
      ).andReturn()

      assertEquals("mandate/visit", result.modelAndView?.viewName)
      assertEquals("/mandates/203#proposal-9002-title", model(result)["back"])
  }

  @Test
  fun `an invalid origin falls back to the Search mandate's contact`() {
      val result = mvc.perform(
          validForm().param("back", "https://evil.example/mandates/203"),
      ).andReturn()

      assertEquals("redirect:/mandates/201#contact-title", result.modelAndView?.viewName)
      assertEquals(MandateController.VISIT_SCHEDULED, outcome(result))
  }
  ```

  In `MandateVisitTemplateTest`, add:

  ```kotlin
  @Test
  fun `AC2 - the schedule page opened from a Proposal card returns to it`() {
      val page = render(
          get("/mandates/201/visits")
              .param("match", "9002")
              .param("back", "/mandates/203#proposal-9002-title"),
      )

      val back = page.selectFirst(".back-link a")!!
      assertEquals("/mandates/203#proposal-9002-title", back.attr("href"))
      assertEquals("← Mandat", back.text())
      assertEquals("/mandates/203#proposal-9002-title", page.selectFirst("form a.btn--outline")?.attr("href"))
      assertEquals(
          "/mandates/201/visits?back=/mandates/203%23proposal-9002-title",
          page.selectFirst("form[data-visit-form]")?.attr("action"),
      )
      assertEquals("9002", page.selectFirst("select#matchId option[selected]")?.attr("value"))
  }

  @Test
  fun `a forged or missing origin keeps the Search mandate's back links`() {
      val page = render(get("/mandates/201/visits").param("back", "https://evil.example/x"))

      assertEquals("/mandates/201", page.selectFirst(".back-link a")?.attr("href"))
      assertEquals("← Mandat", page.selectFirst(".back-link a")?.text())
      assertEquals("/mandates/201", page.selectFirst("form a.btn--outline")?.attr("href"))
      assertEquals("/mandates/201/visits", page.selectFirst("form[data-visit-form]")?.attr("action"))

      val home = render(get("/mandates/201/visits").param("back", "/"))
      assertEquals("/", home.selectFirst(".back-link a")?.attr("href"))
      assertEquals("← Accueil", home.selectFirst(".back-link a")?.text())
  }
  ```

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateVisitControllerTest,MandateVisitTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (repository root). Expected: compile errors on the missing model attributes/back behavior, or the new assertions
  fail.
- [ ] **Step 3: Implement the controller.** In `MandateVisitController.kt`, import `OriginRules`. Add
  `@RequestParam(required = false) back: String?` to `show` and `create`; use:

  ```kotlin
  val origin = OriginRules.of(back)
  ```

  In `show`, compute the fallback `/mandates/${mandate.id}` and use
  `origin?.url ?: "/mandates/${mandate.id}"` on the not-approved and no-schedulable-match redirects; pass `origin`
  to `render`. In `create`, use `val destination = origin?.url ?: BACK.format(id)` and return `"redirect:$destination"`
  on the moved-on branch and after every outcome, keeping the `VISIT_OUTCOME` flash; pass `origin` to `render` when the
  form has field errors. Replace the old `back(id)` helper with:

  ```kotlin
  private fun back(id: Long, origin: OriginRules.Origin? = null): String =
      "redirect:" + (origin?.url ?: BACK.format(id))
  ```

  In `render`, add the origin parameter and set:

  ```kotlin
  model.addAttribute("back", origin?.url ?: "/mandates/${mandate.id}")
  model.addAttribute("backLabel", if (origin?.kind == OriginRules.Kind.HOME) OriginRules.ACCUEIL else OriginRules.MANDAT)
  model.addAttribute("pageQuery", OriginRules.suffix(origin?.url, '?'))
  ```

  Update the controller KDoc: the schedule page follows a validated same-origin `back` origin (home or mandate), its
  *← Mandat* / *Annuler* and its outcome redirects return there; a missing or invalid origin keeps today's Buyer's
  Search mandate destination; fields, validation and the resulting Visit are unchanged.
- [ ] **Step 4: Implement the template.** In `templates/mandate/visit.html`, update the header comment to mention the
  validated origin (`back`, `backLabel`, `pageQuery`), then change the top back link, the Annuler link and the form
  action:

  ```html
  <p class="back-link"><a th:href="${back}" data-back-link th:text="${backLabel}">← Mandat</a></p>
  ```

  ```html
  <form class="form" method="post" novalidate th:action="@{|/mandates/${mandate.id}/visits${pageQuery}|}"
        data-visit-form>
  ```

  ```html
  <a class="btn btn--outline" th:href="${back}">Annuler</a>
  ```

- [ ] **Step 5: Run** the Step 2 command, then `mvn -pl modules/ndopify-partner-central -am test`. Expected: PASS, with
  the existing no-origin assertions unchanged. Commit `feat(npc): return the schedule page to its proposal card`.
- [ ] **Step 6: Full verification.** Run `mvn -pl modules/ndopify-partner-central -am verify` (ktlint, all tests, page
  scripts, coverage gate). Expected: `BUILD SUCCESS`. Commit any formatter changes if ktlint requires them (none
  should be needed).

## QA

```yaml
- ac: AC1
  type: manual
  title: The eligible Proposal card offers Planifier une visite
  as: busy-agent
  start: "partner-central: /mandates/<one of your Listing mandates, published, whose Suivi des correspondances has an accepted Buyer who is your own client and has no Visit>"
  steps:
    - Open the Listing mandate page
    - Scroll to "Suivi des correspondances"
    - Find the Proposal card of that accepted Buyer
  expect:
    - The card shows "Aucune visite" with the calendar icon
    - The card shows "Planifier une visite" in the same compact light-blue style as on the Buyer's Search mandate
    - No other visit block appears on that card
  prototype: .bir/stories/862/prototype/mandate.html
  note: The prototype review URLs are mandate.html?id=301&listing=published (cards 3031 and 3041) and mandate.html?id=203&listing=published (card 2061).
- ac: AC2
  type: manual
  title: The schedule page opens with that Property and returns to the card
  as: busy-agent
  start: "partner-central: /mandates/<the Listing mandate of AC1>"
  steps:
    - On the accepted Buyer's Proposal card, click "Planifier une visite"
    - Read the selected Property on the schedule page
    - Click "← Mandat"
    - On the Listing mandate page, click "Planifier une visite" again, then click "Annuler"
  expect:
    - The schedule page is the Buyer's Search mandate and names the Buyer
    - "Bien accepté par le client" shows that Property preselected
    - "← Mandat" and "Annuler" both return to the Listing mandate at that Proposal card
  prototype: .bir/stories/862/prototype/mandate/visit.html
- ac: AC3
  type: manual
  title: Booking a Visit returns to the Proposal card with the Visit
  as: busy-agent
  start: "partner-central: /mandates/<the Listing mandate of AC1>"
  steps:
    - On the accepted Buyer's Proposal card, click "Planifier une visite"
    - Choose a day, an hour and "Sur place"
    - Click "Confirmer la visite"
  expect:
    - The page is the Listing mandate page, at that Proposal card
    - The outcome message "Visite planifiée" appears
    - The Proposal card shows the booked Visit as "Confirmée" with its date, hour and "Sur place"
    - The card no longer shows "Aucune visite" nor "Planifier une visite"
  prototype: .bir/stories/862/prototype/mandate.html
  note: Each run needs a new accepted Buyer without an open Visit; the booked Visit stays open and blocks a second run on the same Buyer.
- ac: AC4
  type: covered
  title: A refused booking returns to the same Proposal card and keeps Planifier une visite
  note: The validated back origin and each refusal mapping are asserted in MandateVisitControllerTest and MandateVisitTemplateTest; the normal form cannot produce a refused slot itself.
- ac: AC5
  type: covered
  title: Another Agent's Buyer keeps the card as it is
  note: ListingViewsTest and MandateTemplateTest pin the other Agent's Proposal card without a scheduling state or action.
- ac: AC6
  type: covered
  title: Ineligible cards show no scheduling state
  note: ListingViewsTest and MandateTemplateTest cover the non-accepted Match, open Visit, unapproved Search mandate, unpublished Listing, failed visits read and completed Visit cases.
- ac: AC7
  type: covered
  title: An ended Listing mandate stays read-only
  note: ListingViewsTest and MandateTemplateTest pin readOnly and the CLOSED / CANCELLED Proposal cards without a scheduling state or action, keeping their links.
- ac: AC8
  type: covered
  title: The flow works without JavaScript and the booking flow is unchanged
  note: The template and controller tests render and post without any script; the schedule page's field, validation and booking tests stay unchanged.
```
