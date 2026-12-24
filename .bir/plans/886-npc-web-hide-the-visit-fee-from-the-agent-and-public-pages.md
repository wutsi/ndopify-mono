# #886 Hide the visit fee from the agent and public pages: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#886](https://github.com/wutsi/ndopify-mono/issues/886) (`UI: yes`)
**Base:** 6f74afce9286c7bb2e4759012b65a2c02c89e97f
**Builds on:** none
**Prototype (approved):** [`.bir/stories/886/prototype/`](../stories/886/prototype/index.html) — approved 2026-12-24.
The repository prototypes under `docs/prototype/` stay unchanged (the story's original request says so): this plan
has no prototype-port step.

**Goal:** No agent or customer sees or edits a visit fee in Partner Central or on the public site until the payment
module returns: the Partner Central mandate page has no *Frais de visite* section and no edit link, both visit pages
state no fee, the direct visit-fee page is gone, and the public match page, its visit-request form and its
confirmation popups carry no fee wording — not even "Aucun frais de visite". The API, DTOs, stored fees and the demo
stay unchanged.

**Architecture:** Partner Central and the public site only. Partner Central loses the visit-fee page
(`MandateVisitFeeController`, its form, rules, templates and fragment), the mandate page's fee section and its view
field, the visit page's fee line, the visit-fee flash outcome and the BFF client's `updateVisitFee` call; a GET or
POST to `/mandates/{id}/visit-fee` answers the app's 404 page. The public site drops `visitFee` from `MatchPage` and
`VisitPage`, the match-page terms-note override (`ListingPages`' own note stays), the price-card and popup fee
paragraphs and the visit notice. No server, DTO, endpoint, migration, e-mail, demo production code or configuration
changes.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain HTML/CSS; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`,
jsoup; `node:test` with jsdom for the Partner Central page scripts.

**Spec:** the story body of #886 (AC1–AC8, *Assumptions*, *Out of scope*) and the approved prototype
`.bir/stories/886/prototype/`.

Paths below are relative to the repository root unless a task says otherwise: `npc/` is
`modules/ndopify-partner-central/src/`, `web/` is `modules/ndopify-web/src/` (`main/` and `test/` under them).

## File Structure

| File | Change |
| --- | --- |
| `npc/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitFeeController.kt`, `MandateVisitFeeForm.kt`, `MandateVisitFeeRules.kt` | Delete — the visit-fee page is no longer reachable |
| `npc/main/resources/templates/mandate/visit-fee.html`, `fragments/mandate-visit-fee.html` | Delete |
| `npc/main/kotlin/.../ui/mandate/MandateController.kt` | Drop `VISIT_FEE_OUTCOME`, `VISIT_FEE_SAVED`, their flash read and `visitFeeOutcome`; KDoc |
| `npc/main/kotlin/.../ui/mandate/MandateView.kt` | Drop `visitFee` and `VisitFeeView` |
| `npc/main/kotlin/.../ui/mandate/MandateViews.kt` | Stop building `visitFee`; KDoc |
| `npc/main/kotlin/.../ui/visit/VisitPage.kt`, `VisitViews.kt` | Drop `visitFee` and its computation |
| `npc/main/kotlin/.../client/ndopify/NdMandateClient.kt` | Drop `updateVisitFee` and its import |
| `npc/main/kotlin/.../ui/mandate/MandateContractRules.kt`, `MandateContractController.kt`, `ListingPublicationLookup.kt` | Comments only: no visit-fee page |
| `npc/main/resources/templates/mandate.html`, `visit.html`, `mandate/contract.html` | Remove the fee section/line; comments |
| `npc/main/assets/css/home.css`, `visit.css` | Drop the fee-page and visit-fee rules; comment |
| `npc/test/kotlin/.../ui/mandate/MandateVisitFeeControllerTest.kt`, `MandateVisitFeeRulesTest.kt`, `MandateVisitFeeTemplateTest.kt` | Delete with the page |
| `npc/test/kotlin/.../ui/mandate/MandateTemplateTest.kt`, `MandateViewsTest.kt`, `MandateControllerTest.kt` | AC1, AC3, AC7 tests; drop the fee tests |
| `npc/test/kotlin/.../ui/visit/VisitTemplateTest.kt` | AC2, AC7 tests |
| `npc/test/kotlin/.../client/ndopify/NdMandateClientTest.kt` | Drop `updateVisitFee`'s test and import |
| `npc/test/js/page-scripts.test.mjs` | Drop the `mandate-visit-fee*` fixtures/tests; keep the 12-digit cap test on `offer-form` |
| `web/main/kotlin/.../ui/match/MatchPage.kt`, `MatchPages.kt` | Drop `visitFee`, keep `AcceptedConfirmation.canPlanVisit`; take `ListingPages`' note |
| `web/main/kotlin/.../ui/visit/VisitPage.kt`, `VisitPages.kt` | Drop `visitFee`, `OPEN_STATUSES` and the fee computation |
| `web/main/resources/templates/match.html`, `visit.html` | Remove the fee paragraphs and notice; hint copy; comments |
| `web/main/assets/css/proposal.css` | Drop the `.visit-request__fee` rules |
| `web/test/kotlin/.../ui/match/MatchPagesTest.kt`, `MatchTemplateTest.kt` | AC4, AC5, AC7 tests |
| `web/test/kotlin/.../ui/visit/VisitPagesTest.kt`, `VisitTemplateTest.kt` | AC6, AC7 tests; drop the fee tests |
| `web/test/kotlin/.../BundledAssetsTest.kt` | Drop the `.answer-sheet.visit-request__fee` assertion |
| `modules/ndopify-demo/src/test/kotlin/.../endpoint/MandateEndpointsTest.kt` | AC8 test: the demo still serves the stored fee and accepts its write |

## Global Constraints

- **SOC-1, SOC-4, KISS-1, YAGNI-1, YAGNI-2, YAGNI-4.** Partner Central and the public site only: no `ndopify-server`,
  `ndopify-dto`, endpoint (`POST /v1/mandates/{id}/visit-fee` stays), error code, migration, contract, e-mail,
  e-signature, demo production code or configuration change. No compatibility redirect for `/mandates/{id}/visit-fee`.
  Dead code in the touched files and their immediate callers leaves with the page: the visit-fee controller, form,
  rules, templates and fragment, `MandateController`'s visit-fee flash and `MandateView.visitFee`/`VisitFeeView`,
  `VisitPage.visitFee` in both apps, `NdMandateClient.updateVisitFee`, the CSS rules and the page-script fixtures.
- **DRY-1.** The public match page keeps `ListingPages`' own `termsNote` ("Les visites sont organisées par votre
  agent."); no second copy of that sentence. The price-card hint has one home in `match.html`.
- **KISS-5, DS-5.** Follow the modules' existing template, test and CSS patterns; port the approved prototype's delta
  by removal, add no component, variant, token, CSS value or script. The repository prototypes under
  `docs/prototype/` are not edited (`docs/prototype/` diff must stay empty).
- **TDD-1, TDD-2, TDD-3, TDD-8.** Failing test first; each criterion has a test named `AC<n> - <intent>` at its level;
  `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`, jsoup and the page-scripts fixtures as the modules already do.
- **WEB-1, WEB-2, WEB-3, WEB-5.** Every touched page stays server-rendered and works without JavaScript. UI copy stays
  French; code, comments and docs stay English.
- **A11Y-2.** Removing the fee section, line and paragraphs leaves no orphaned heading, `aria-labelledby`,
  `aria-describedby` nor hidden control; every remaining control keeps its programmatic name.
- **DOC-2, DOC-3.** Update the KDoc, template comments and script header comments that name the removed fee page,
  flash or field so no comment points at deleted code; no comment restates the code. No `AGENTS.md`, `GLOSSARY.md`,
  `PRODUCT.md` or `docs/references/design/` edit.
- **Exact French copy kept:** "Les visites sont organisées par votre agent." (conditions note) and
  "<Agent> vous confirme la date par e-mail." (price-card hint, agent name capitalised so "votre agent" reads
  "Votre agent vous confirme la date par e-mail."). No fee wording anywhere — not even "Aucun frais de visite".
- **Do not change:** the server API, DTOs, stored fees, the demo, the e-signature portal, contracts, e-mails, the
  public listing page's visites note and visit flow, the schedule page and the mandate's other sections and actions.

## Review Focus

- **No fee surface remains.** After the change,
  `git grep -n -i "frais de visite\|visitFee\|visit-fee\|data-visit-fee" -- modules/ndopify-partner-central/src/main modules/ndopify-web/src/main`
  returns only `MandateContractRules.kt`'s `visitFee = null` (the unchanged #835 contract request) and no template,
  view, CSS or script line. Tests must prove the absence with fee-carrying data (5 000 FCFA) and zero-fee data on
  every touched page.
- **AC3 is a removed route, not a hidden page.** `MandateVisitFeeController` and its templates are deleted; GET and
  POST `/mandates/201/visit-fee` answer 404 in `MandateControllerTest`'s standalone setup (the pattern of the removed
  customer-edit page there). No template, KDoc or script still links `/mandates/{id}/visit-fee`; check
  `git grep -n "visit-fee" -- modules/ndopify-partner-central/src/main` is empty.
- **Public match note and hint.** `MatchPages` no longer copies `ListingPages`' listing; the match page's
  `.terms-note` is "Les visites sont organisées par votre agent.". The price-card hint renders
  `th:text="|${#strings.capitalize(page.agentFirstName)} vous confirme la date par e-mail.|"` only while
  `page.visit?.form != null`; no other hint mentions a visit.
- **Popups after the removal.** `#accepted` keeps its title, listing title and price, *Planifier une visite* or
  *Contacter <Agent> sur WhatsApp*, and *Fermer*; `#visit` keeps its type, contact line, day, time, note, privacy line,
  submit and `data-visit-request-form`; only the `.visit-request__fee` paragraphs leave. `proposal.js` never mentions
  the fee (`grep -n -i fee modules/ndopify-web/src/main/assets/js/proposal.js` stays empty).
- **Dead code and the build gates.** Delete the three `MandateVisitFee*Test` classes, the four visit-fee flash tests in
  `MandateControllerTest`, `NdMandateClientTest`'s `updateVisitFee` test, the `mandate-visit-fee*` fixtures and tests in
  `page-scripts.test.mjs` and web `BundledAssetsTest`'s `.answer-sheet.visit-request__fee` assertion. Keep the shared
  12-digit cap test alive on `offer-form` `#rent`, and keep the other MONEY_FIXTURES entries. The JaCoCo coverage gate
  and `page-scripts` fail on any leftover dead code or missing fixture otherwise.
- **Views and fixtures.** `MandateView.visitFee`/`VisitFeeView` and `VisitPage.visitFee` (both apps) disappear with every
  caller and test; `MandateViews` no longer formats a fee while the DTO still carries one (test fixtures may keep it).
  `MandateContractRulesTest`'s `assertNull(request.visitFee)` stays — the contract request still sends none (#835).
- **Standing prototype.** Do not edit `docs/prototype/` (the story says the prototypes stay as they are); the approved
  story record `.bir/stories/886/prototype/` is the reference.

---

### Task 1: Partner Central — remove the visit-fee section, the visit fee line and the visit-fee page

**Files:** `modules/ndopify-partner-central/` — delete `src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitFeeController.kt`,
`MandateVisitFeeForm.kt`, `MandateVisitFeeRules.kt` and `src/main/resources/templates/mandate/visit-fee.html`,
`src/main/resources/templates/fragments/mandate-visit-fee.html`; modify `src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`,
`MandateView.kt`, `MandateViews.kt`, `MandateContractRules.kt`, `MandateContractController.kt`, `ListingPublicationLookup.kt`,
`src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt`, `src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitPage.kt`,
`VisitViews.kt`, `src/main/resources/templates/mandate.html`, `src/main/resources/templates/visit.html`,
`src/main/resources/templates/mandate/contract.html`, `src/main/assets/css/home.css`, `src/main/assets/css/visit.css`.
Tests: `MandateTemplateTest`, `MandateViewsTest`, `MandateControllerTest`, `VisitTemplateTest`, `NdMandateClientTest`,
`src/test/js/page-scripts.test.mjs`; delete `MandateVisitFeeControllerTest`, `MandateVisitFeeRulesTest`,
`MandateVisitFeeTemplateTest`.

- [ ] **Step 1: Failing tests first.** In `MandateTemplateTest`, replace the five visit-fee tests
  (`AC1 - the visit-fee section shows the amount and Modifier with its aria-label`, `AC5 - no fee reads Aucun frais de
  visite`, `AC3 - a locked fee shows no Modifier and no note`, `AC4 - a closed mandate's fee has no Modifier`) and the
  `visitFeeSection` helper with:

  ```kotlin
  @Test
  fun `AC1 - no mandate page shows a visit-fee section or wording`() {
      listOf(
          APPROVED.copy(visitFee = Money(5000, "XAF")),
          APPROVED.copy(visitFee = Money(0, "XAF")),
          MANDATE.copy(status = MandateStatus.CLOSED, visitFee = Money(5000, "XAF")),
      ).forEach { mandate ->
          val page = render(mandate)
          assertNull(page.selectFirst("[data-visit-fee]"), mandate.status.name)
          assertTrue(page.select("a[href\$='/visit-fee']").isEmpty(), mandate.status.name)
          assertFalse(page.text().lowercase().contains("frais de visite"), mandate.status.name)
      }
  }

  @Test
  fun `AC7 - the rest of the mandate page is unchanged without JavaScript`() {
      val page = render(APPROVED.copy(visitFee = Money(5000, "XAF")))

      val terms = page.selectFirst("[data-terms-section]")!!
      assertTrue(terms.text().contains("Termes du contrat"))
      assertNotNull(page.selectFirst("#search-title"))
      assertNotNull(page.selectFirst("nav.user-menu"))
      assertEquals("← Accueil", page.selectFirst(".back-link a")?.text())
  }
  ```

  In `VisitTemplateTest` (Partner Central), replace `open visits state the fee to collect`,
  `an ended visit states no fee` and `no fee reads aucun frais de visite` with:

  ```kotlin
  @Test
  fun `AC2 - no visit page states a fee`() {
      listOf(
          requested(),
          confirmed(),
          checkedIn(),
          completed(),
          confirmed().copy(status = VisitStatus.CANCELLED),
          requested().copy(status = VisitStatus.EXPIRED),
          confirmed().copy(status = VisitStatus.NO_SHOW),
          requested().copy(visitFee = Money()),
      ).forEach { visit ->
          val page = render(visit)
          assertNull(page.selectFirst("[data-visit-fee]"), visit.status.name)
          assertFalse(page.text().lowercase().contains("frais de visite"), visit.status.name)
      }
  }

  @Test
  fun `AC7 - the rest of the visit page is unchanged`() {
      val page = render(requested())

      assertEquals("Visite de Sandrine Eboa", page.selectFirst(".visit-intro h1")?.text())
      assertNotNull(panel(page, "REQUESTED")?.selectFirst("form[data-schedule-form]"))
      assertNotNull(panel(page, "REQUESTED")?.selectFirst("form[data-cancel-form]"))
      assertEquals("← Accueil", page.selectFirst(".back-link a")?.text())
  }
  ```

  In `MandateControllerTest`, delete the four visit-fee outcome tests (`AC1 - the saved visit fee flash reads Frais de
  visite enregistrés`, `visit fee outcome - changed`, `visit fee outcome - failed`, `visit fee outcome - unknown
  ignored`) and add, next to `customer edit page - gone`:

  ```kotlin
  @Test
  fun `AC3 - the direct visit-fee page is gone`() {
      mvc.perform(get("/mandates/201/visit-fee"))
          .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNotFound)
      mvc.perform(post("/mandates/201/visit-fee"))
          .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNotFound)
  }
  ```

  AC1 and AC2 fail on the fee wording while the section and line are still rendered; AC3 fails while a visit-fee
  route is mapped and passes once Step 3 removes it. Run `mvn -Pfast -pl modules/ndopify-partner-central -am test`
  (the module's whole test suite: the page-scripts goal in the `test` phase needs every template test's fixture) and
  report red → green.

- [ ] **Step 2: Remove the fee from the mandate and visit pages.** In `MandateView.kt` delete the `visitFee` property
  and its KDoc (/** The *Frais de visite* section… */) and the `VisitFeeView` data class. In `MandateViews.kt` delete
  the `visitFee = VisitFeeView(...)` argument and change the `of` KDoc to say `[listingPublished]` freezes the
  co-brokerage share (#440) only. In `MandateController.kt` delete `VISIT_FEE_OUTCOME`, `VISIT_FEE_SAVED`, the
  `(model.getAttribute(VISIT_FEE_OUTCOME) …)` line and the `visitFeeOutcome` method; change the class KDoc sentence
  "The visit fee is a mandate condition, edited on its own page (`MandateVisitFeeController`)." to "The visit fee is
  hidden until the payment module (#886).". In `VisitPage.kt` delete `visitFee` and its KDoc. In `VisitViews.kt` delete
  the `val visitFee = if (visit.status in VisitRules.OPEN) { … } else { null }` block and the `visitFee = visitFee,`
  argument. In `templates/mandate.html`, remove both `#835` `mandate-visit-fee` `th:block` includes and their
  comments (the two placements around the co-brokerage), and change the header comment "The visit fee is a mandate
  condition, edited on mandate/visit-fee.html (#835)." to "The visit fee is hidden from the page until the payment
  module (#886).". In `templates/visit.html`, remove the `<p class="visit-fee" data-visit-fee th:if="${p.visitFee}">`
  paragraph (icon and text). In `templates/mandate/contract.html`, `MandateContractRules.kt`,
  `MandateContractController.kt` and `ListingPublicationLookup.kt`, update the comments that say the fee lives on the
  mandate and is edited on the visit-fee page: say it is hidden from the agent app until the payment module (#886);
  `ListingPublicationLookup`'s KDoc names the co-brokerage share only. In `assets/css/home.css` change the
  `.mandate-terms__fields` comment to "(the contract's duration and commission, the co-brokerage share)" and delete
  the visit-fee-page rule and comment:

  ```css
  /* On the visit-fee page, the label already says "Frais de visite": the suffix is the currency alone, leaving the
     amount its room. */
  .mandate-terms__fields .input-unit .input {
      padding-right: 4.5rem;
  }
  ```

  In `assets/css/visit.css` delete the `.visit-fee` rule and `.visit-fee .icon` rule.

- [ ] **Step 3: Remove the visit-fee page and its client call.** Delete
  `src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitFeeController.kt`, `MandateVisitFeeForm.kt`,
  `MandateVisitFeeRules.kt`, `src/main/resources/templates/mandate/visit-fee.html` and
  `src/main/resources/templates/fragments/mandate-visit-fee.html`. In `NdMandateClient.kt` delete the
  `UpdateMandateVisitFeeRequest` import and the `updateVisitFee` method. Delete the test classes
  `MandateVisitFeeControllerTest.kt`, `MandateVisitFeeRulesTest.kt` and `MandateVisitFeeTemplateTest.kt`.

- [ ] **Step 4: Update the remaining tests and fixtures.** In `MandateViewsTest` delete the five visit-fee tests
  (`AC1 - the fee is the mandate's, compact`, `AC5 - a zero fee has no amount`, `AC3 - a published listing's mandate is
  not editable`, `AC4 - a closed mandate is not editable`, `AC1 - an active search mandate is editable`) and the
  `assertNull(view.visitFee.amount)` line in `contract terms - preview before the contract`; keep the co-brokerage
  `listingPublished` tests. In `NdMandateClientTest` delete `updateVisitFee posts the fee to the mandate action` and
  the `UpdateMandateVisitFeeRequest` import (`Money` stays used by other tests). In `src/test/js/page-scripts.test.mjs`:
  remove `"mandate-visit-fee", "mandate-visit-fee-error", "mandate-visit-fee-error-abc"` from `ALL_FIXTURES` and its
  `#845` comment; remove the tests `AC1 - the visit fee is grouped by thousands as it is typed` and
  `AC1 - an invalid visit fee the server sent back stays as typed`; remove `"mandate-visit-fee": ["#visitFee"]` from
  `MONEY_FIXTURES`; change `AC2 - the shared amount formatter caps a value at 12 digits` to load `"offer-form"` and
  type `#rent` instead of `mandate-visit-fee` / `#visitFee`. Do not touch `MandateContractRulesTest`,
  `MandateContractTemplateTest` (`AC7 - the contract page has no visit-fee field`) or `MandateContractControllerTest`.

- [ ] **Step 5: Verify Partner Central.** Run `mvn -Pfast -pl modules/ndopify-partner-central -am test` (the whole
  module suite: the page-scripts goal needs every template test's fixtures), then
  `mvn -pl modules/ndopify-partner-central -am verify` (ktlint, the whole suite, the coverage gate and the
  page-scripts tests). Commit `feat(npc): hide the visit fee from the agent pages` (`Refs #886`).

---

### Task 2: Public site — remove the fee from the match and visit pages

**Files:** `modules/ndopify-web/` — modify `src/main/kotlin/com/wutsi/ndopify/web/ui/match/MatchPage.kt`,
`MatchPages.kt`, `src/main/kotlin/com/wutsi/ndopify/web/ui/visit/VisitPage.kt`, `VisitPages.kt`,
`src/main/resources/templates/match.html`, `src/main/resources/templates/visit.html`,
`src/main/assets/css/proposal.css`; tests `MatchPagesTest`, `MatchTemplateTest`, `VisitPagesTest`, `VisitTemplateTest`,
`BundledAssetsTest`.

- [ ] **Step 1: Failing tests first.**
  - `MatchPagesTest`: change `confirmation - approved mandate plans a visit` to
    `assertEquals(AcceptedConfirmation(canPlanVisit = true), page.confirmation)`; delete `confirmation - no fee`;
    replace `the visit fee is stated before the request` and `no fee reads aucun frais de visite` with:

    ```kotlin
    @Test
    fun `AC4 - a fee-carrying mandate states no fee on the match page`() {
        val page = page(mandate = mandate.copy(visitFee = Money(5000, "XAF")))

        assertEquals("Les visites sont organisées par votre agent.", page.listing!!.termsNote)
    }

    @Test
    fun `AC4 - a zero fee states the same note`() {
        val page = page(mandate = mandate.copy(visitFee = Money(0, "XAF")))

        assertEquals("Les visites sont organisées par votre agent.", page.listing!!.termsNote)
    }
    ```

  - `MatchTemplateTest`: in the `page(...)` helper delete the `visitFee: String? = null` parameter, the `termsNote`
    local and the `visitFee`/`listing = built.listing?.copy(termsNote = termsNote)` copy (`return built.copy(visit =
    visitPanel, visitFlash = visitFlash)`). Replace `the visit fee is stated before the request` with:

    ```kotlin
    @Test
    fun `AC4 AC5 - a fee-carrying mandate states no fee on the match page, the visit form or the popup`() {
        val form = VisitPanel(
            open = null,
            form = VisitForm(
                days = VisitSlots.days(LocalDate.of(2026, 10, 31), FORMATTER),
                times = VisitSlots.times(),
                contact = "Sandrine",
                video = false,
            ),
        )
        val noFee = mandate.copy(status = MandateStatus.APPROVED, visitFee = Money(5000, "XAF"))
        val accepted = render(page(MatchStatus.ACCEPTED, mandate = noFee, visitPanel = form))

        assertEquals("Les visites sont organisées par votre agent.", accepted.selectFirst(".terms-note")!!.text())
        assertEquals(
            "Serge vous confirme la date par e-mail.",
            accepted.selectFirst(".answer[data-answer=ACCEPTED] .price-card__hint")!!.text(),
        )
        assertNull(accepted.selectFirst("#visit .visit-request__fee"))
        assertFalse(accepted.text().lowercase().contains("frais de visite"))
        assertFalse(accepted.text().contains("Pass Visite"))

        val fresh = render(page(MatchStatus.ACCEPTED, answer = "accepted", fresh = true, mandate = noFee))
        val popup = fresh.selectFirst("#accepted")!!
        assertNull(popup.selectFirst(".visit-request__fee"))
        assertFalse(popup.text().lowercase().contains("frais de visite"))
        assertEquals("C'est noté, Serge est prévenu", popup.selectFirst("#accepted-title")?.text())
        assertEquals("Planifier une visite", popup.selectFirst("a[data-modal-open]")?.text())
        assertEquals("Fermer", popup.select("a[data-modal-close]").last()?.text())
    }

    @Test
    fun `AC7 - the rest of the match page is unchanged without JavaScript`() {
        val form = VisitForm(VisitSlots.days(LocalDate.of(2026, 10, 31), FORMATTER), VisitSlots.times(), "Sandrine", false)
        val doc = render(page(MatchStatus.ACCEPTED, visitPanel = VisitPanel(null, form)))

        assertEquals("Serge vous propose ce bien", doc.selectFirst("#proposal-title")?.text())
        assertNotNull(doc.selectFirst("#visit form[action='/match/12/visit']"))
        assertEquals("Envoyer la demande", doc.selectFirst("#visit button[type=submit]")?.text())
        assertEquals("Demander une visite", doc.selectFirst(".answer[data-answer=ACCEPTED] a[data-modal-open]")?.text())
    }
    ```

    In `confirmation popup - mandate approved plans a visit` replace the `5K FCFA` assertion with
    `assertNull(popup.selectFirst(".visit-request__fee"))` and `assertFalse(popup.text().lowercase().contains("frais de visite"))`;
    delete `confirmation popup - no fee`.
  - `VisitPagesTest`: delete the four fee tests (`an open visit states the fee`, `an ended visit states no fee`,
    `no fee`, `a video visit states the same fee`) and the `Money` import. `VisitTemplateTest`: replace the two fee
    tests (`an open visit states the fee`, `an ended visit states no fee`) with:

    ```kotlin
    @Test
    fun `AC6 - no visit page states a fee`() {
        listOf(
            VisitStatus.REQUESTED,
            VisitStatus.CONFIRMED,
            VisitStatus.CHECKED_IN,
            VisitStatus.COMPLETED,
            VisitStatus.CANCELLED,
            VisitStatus.EXPIRED,
            VisitStatus.NO_SHOW,
        ).forEach { status ->
            val doc = render(of(visit(status, VisitType.ON_SITE).copy(visitFee = Money(5000, "XAF"))))
            assertNull(doc.selectFirst("[data-visit-fee]"), status.name)
            assertFalse(doc.text().lowercase().contains("frais de visite"), status.name)
        }
        val zero = render(of(visit(VisitStatus.CONFIRMED, VisitType.ON_SITE).copy(visitFee = Money())))
        assertFalse(zero.text().lowercase().contains("frais de visite"))
    }

    @Test
    fun `AC7 - the rest of the visit page is unchanged`() {
        val doc = render(of(visit(VisitStatus.CONFIRMED, VisitType.ON_SITE)))

        assertEquals("Votre visite", doc.selectFirst("h1")?.text())
        assertNotNull(doc.selectFirst("[data-visit-state=CONFIRMED]"))
        assertNotNull(doc.selectFirst("form[action='/visits/9/cancel']"))
    }
    ```

    Run
    `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='MatchPagesTest,MatchTemplateTest,VisitPagesTest,VisitTemplateTest,BundledAssetsTest' -Dsurefire.failIfNoSpecifiedTests=false`
    and report red → green.

- [ ] **Step 2: Remove the fee from the web code and templates.** In `MatchPage.kt` delete `val visitFee: String?`
  (with its KDoc) and change `AcceptedConfirmation` to `data class AcceptedConfirmation(val canPlanVisit: Boolean)`
  (KDoc updated). In `MatchPages.kt` delete the `visitFee` computation, the `termsNote` local and the
  `.copy(termsNote = termsNote)` on `ListingPages.of(...)` (the listing keeps `ListingPages`' own note), pass no
  `visitFee` to `AcceptedConfirmation` or `MatchPage`, and update the `of` KDoc that mentions the fee. In `VisitPage.kt`
  delete `val visitFee: String?` (with its KDoc). In `VisitPages.kt` delete `OPEN_STATUSES` and the `visitFee`
  computation, and stop passing `visitFee`. In `templates/match.html`: replace the two price-card hint paragraphs with
  one `<p class="price-card__hint" th:if="${page.visit?.form != null}" th:text="|${#strings.capitalize(page.agentFirstName)} vous confirme la date par e-mail.|">Serge vous confirme la date par e-mail.</p>`;
  delete both `.visit-request__fee` paragraphs in the `#accepted` popup and both `.visit-request__fee` paragraphs in
  the `#visit` form; update the header comment (drop "the visit fee, then") and the `#accepted` and `#visit` comments
  that mention the fee. In `templates/visit.html` delete the `<p class="notice notice--info" data-visit-fee …>` notice.
  In `assets/css/proposal.css` delete `.visit-request__fee`, `.visit-request__fee .icon` and
  `.answer-sheet .visit-request__fee`; update the `#653` comment above that block.

- [ ] **Step 3: Update the asset tests and verify.** In `BundledAssetsTest` delete the
  `assertTrue(css.contains(".answer-sheet.visit-request__fee{margin:0}"))` line (keep the `.answer-sheet__btn`
  assertions) and add `assertFalse(css.contains(".visit-request__fee"))` next to them. Run
  `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='MatchPagesTest,MatchTemplateTest,VisitPagesTest,VisitTemplateTest,BundledAssetsTest' -Dsurefire.failIfNoSpecifiedTests=false`
  then `mvn -pl modules/ndopify-web -am verify`. Commit `feat(web): hide the visit fee from the match and visit pages`
  (`Refs #886`).

---

### Task 3: Pin the unchanged demo fee contract and verify the scope (AC8, AC7)

**Files:** `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/endpoint/MandateEndpointsTest.kt` (test only).

- [ ] **Step 1: AC8 test.** In `MandateEndpointsTest`, next to `AC1 - the demo accepts a visit fee for the persona's own
  mandate`, add:

  ```kotlin
  @Test
  fun `AC8 - the demo still serves the stored visit fee and accepts its write`() {
      val token = signIn(Personas.BUSY_AGENT)
      val before = get("/v1/mandates/3003", token, GetMandateResponse::class.java).body!!.mandate.visitFee
      assertEquals(Money(5_000, "XAF"), before)

      val response = post(
          "/v1/mandates/3003/visit-fee",
          token,
          UpdateMandateVisitFeeRequest(Money(2_000, "XAF"), version = 0),
          String::class.java,
      )

      assertEquals(200, response.statusCode.value())
      assertEquals(before, get("/v1/mandates/3003", token, GetMandateResponse::class.java).body!!.mandate.visitFee)
  }
  ```

- [ ] **Step 2: Verify the demo and the scope.** Run
  `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='MandateEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Then run the sweep and the diff guard:
  `git grep -n -i "frais de visite\|visitFee\|visit-fee\|data-visit-fee" -- modules/ndopify-partner-central/src/main modules/ndopify-web/src/main`
  must show only `MandateContractRules.kt`'s `visitFee = null`; `git grep -n "visit-fee" -- modules/ndopify-partner-central/src/main`
  must be empty; `git diff --name-only origin/main...HEAD` must list no `modules/ndopify-server/src/main`,
  `modules/ndopify-dto/`, `modules/ndopify-demo/src/main`, `docs/prototype/`, `docs/prd/` or `GLOSSARY.md` path.
  Run `mvn -pl modules/ndopify-partner-central,modules/ndopify-web -am verify` one last time. Commit
  `test(demo): pin the unchanged visit-fee contract` (`Refs #886`).

## QA

```yaml
- ac: AC1
  type: manual
  title: The Partner Central mandate page has no visit fee
  as: busy-agent
  start: "partner-central: /mandates/<one of your mandates whose stored fee is 5 000 FCFA, and one with no fee>"
  steps:
    - Open the mandate page of a mandate that carries a stored visit fee
    - Read the page between "Termes du contrat", "Co-courtage" and "L'annonce", then the whole page
    - Repeat on a mandate with no stored fee
  expect:
    - No "Frais de visite" section, no "Modifier" link for a fee and no visit-fee wording anywhere, not even "Aucun frais de visite"
    - "Termes du contrat", "Co-courtage", "L'annonce", the matches and every other section and action are unchanged
    - The same at 390 px and 1440 px
  prototype: .bir/stories/886/prototype/partner-central/mandate-301.html
  note: The prototype review URLs are mandate.html?id=204 and mandate.html?id=301 (and 314 for a closed mandate).
- ac: AC2
  type: manual
  title: The Partner Central visit page states no fee
  as: busy-agent
  start: "partner-central: /visits/<an open visit whose mandate carries a stored fee>"
  steps:
    - Open the visit page
    - Read the block under the visit type
    - Open an ended visit of the same mandate and read the same block
  expect:
    - No fee line, neither an amount nor "Aucun frais de visite"
    - The listing card, the visit type, the status panels and every action are unchanged
    - The same at 390 px and 1440 px
  prototype: .bir/stories/886/prototype/partner-central/visit.html
- ac: AC3
  type: manual
  title: The direct visit-fee page is no longer reachable
  as: busy-agent
  start: "partner-central: /mandates/<a mandate id>/visit-fee"
  steps:
    - Type the address in the browser's address bar
    - Read the page
  expect:
    - The app's "Page introuvable" page shows, with "Retour à l'espace agent"
    - No "Frais de visite" form, no field and no visit-fee wording
    - No redirect to the mandate page
  prototype: .bir/stories/886/prototype/partner-central/404.html
  note: MandateControllerTest's AC3 pins that GET and POST both answer 404 and the removed controller and templates pin the route.
- ac: AC4
  type: manual
  title: The public match page states no fee
  as: contract-party
  start: "web: /match/<a TEST match link whose search mandate carries a stored fee>"
  steps:
    - Open the match link
    - Read the conditions note under the listing
    - On an accepted match whose mandate is approved, read the hint under "Demander une visite"
  expect:
    - The conditions note reads "Les visites sont organisées par votre agent." with no fee sentence and no "Aucun frais de visite"
    - The price-card hint reads "<Agent> vous confirme la date par e-mail." with no fee sentence
    - The answers, "Demander une visite" and the visit flow are unchanged
    - The same at 390 px and 1440 px
  prototype: .bir/stories/886/prototype/web/proposition.html
  note: Use a TEST match link from the customer's e-mail; the demo mock does not serve the match and visit link pages (ndopify-demo README).
- ac: AC5
  type: manual
  title: The public visit-request form and confirmation popups state no fee
  as: contract-party
  start: "web: /match/<a TEST match link of an approved search mandate>"
  steps:
    - On a proposed match, click "Ça m'intéresse" and read the confirmation popup
    - Close it, open the same page with the accepted state, click "Demander une visite" and read the form
  expect:
    - Neither the popup nor the form carries fee wording, not even "Aucun frais de visite"
    - The popup keeps its title, listing, price, "Planifier une visite" or "Contacter <Agent> sur WhatsApp", and "Fermer"
    - The form keeps its visit type, day, hour, note, contact line and "Envoyer la demande"
    - The same at 390 px and 1440 px
  prototype: .bir/stories/886/prototype/web/proposition.html
  note: Use a TEST match link from the customer's e-mail; the demo mock does not serve the match link page (ndopify-demo README).
- ac: AC6
  type: manual
  title: The public visit page states no fee
  as: contract-party
  start: "web: /visits/<a TEST visit link of an open visit whose mandate carries a stored fee>"
  steps:
    - Open the visit link
    - Read the summary under the listing and the agent
    - Open an ended visit link and read the same place
  expect:
    - No fee notice, neither an amount nor "Aucun frais de visite"
    - The listing, the agent, the status block and every action are unchanged
    - The same at 390 px and 1440 px
  prototype: .bir/stories/886/prototype/web/visite.html
  note: Use a TEST visit link from the customer's e-mail; the demo mock does not serve the visit link page (ndopify-demo README).
- ac: AC7
  type: covered
  title: The rest of the touched pages and flows is unchanged
  note: The AC7 tests in MandateTemplateTest, VisitTemplateTest (both modules) and MatchTemplateTest plus the existing template, controller and page-scripts suites pin the remaining sections, actions, forms and the server render without JavaScript; BundledAssetsTest pins the bundles without the removed fee rules.
- ac: AC8
  type: covered
  title: The API, DTOs, stored fees and demo stay unchanged
  note: MandateEndpointsTest's AC8 test pins the demo's stored visit fee and its write, and the unchanged server GetMandateEndpointTest, UpdateMandateVisitFeeEndpointTest and DTO/service tests pin the API with no production change outside Partner Central and the public site.
```
