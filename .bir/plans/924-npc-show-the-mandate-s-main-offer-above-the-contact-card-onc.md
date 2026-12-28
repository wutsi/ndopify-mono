# Show the mandate's main Offer above the contact card: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#924](https://github.com/wutsi/ndopify-mono/issues/924) (`UI: yes`)
**Base:** 3c22b843e87dd987745c6491514b7012281962e7
**Builds on:** none
**Prototype (approved):** [`.bir/stories/924/prototype/README.html`](../stories/924/prototype/README.html) (review index `../stories/924/prototype/index.html`; sample page `../stories/924/prototype/partner-central/mandate.html`; delta script `../stories/924/prototype/partner-central/assets/js/partner-central.js`)

**Goal:** On a mandate page that is under offer or closed on an Offer, show the mandate's main Offer as the shared Offer fragment above the contact card, replacing the *Sous offre* and *Location conclue* / *Vente conclue* alerts.

**Architecture:** Partner Central only. `MandateViews.mainOffer` builds a `MainOfferView` (the accepted Offer while `UNDER_OFFER`, the deal Offer while `CLOSED` on one) — number, link with the mandate origin, badge, compact price and date. `mandate.html` renders it above the contact card through the shared `fragments/match-offer-line` and drops the two alerts; `MandateView` loses the fields only the old closed panel used. No server, DTO, e-mail, schedule or Visit change. The approved prototype is folded into the standing `docs/prototype/partner-central/v2/` in the same PR.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain HTML/CSS; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`, jsoup.

**Spec:** the enriched body of story #924 (AC1–AC6, Decisions of 2026-12-28, assumptions and out of scope) and the approved prototype `.bir/stories/924/prototype/`. Paths below are relative to `modules/ndopify-partner-central/` unless noted; the standing prototype is `docs/prototype/partner-central/v2/` at the repository root.

## File Structure

| File | Change |
| --- | --- |
| `docs/prototype/partner-central/v2/mandate.html` | Fold #924: the `[data-main-offer]` fragment block above the contact card in place of the `[data-under-offer]` and `[data-panel="CLOSED"]` alerts; comments; script query string bumped |
| `docs/prototype/partner-central/v2/assets/js/partner-central.js` | Fold #924: `renderMainOffer`, remove the replaced alerts' rendering |
| `docs/prototype/partner-central/v2/README.md` | The #924 change row and its *To review #924* section |
| `src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateView.kt` | `MainOfferView`; `MandateView.mainOffer`; remove `UnderOfferView`, `finalPrice`, `age`, `dealOfferId`, `dealOfferNumber`, `dealBuyerApprovedAt`, `dealOwnerApprovedAt` |
| `src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt` | `mainOffer(...)`; remove `underOffer(...)`, `approvedAt(...)` and the removed fields' computations |
| `src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt` | KDoc only: the main Offer fragment replaces the alerts; `dealOffer`'s KDoc |
| `src/main/resources/templates/mandate.html` | `[data-main-offer]` wrapper carrying `fragments/match-offer-line :: line(${m.mainOffer}, null, null, null)` above the contact card; remove the *Sous offre* and *Location/Vente conclue* alerts; head/inline comments |
| `src/main/resources/templates/fragments/match-offer-line.html` | Doc comment: `MainOfferView` uses the shared line too |
| Tests | `MandateViewsTest`, `MandateControllerTest`, `MandateTemplateTest` |

## Global Constraints

- **SOC-1, SOC-4, KISS-1, KISS-5, YAGNI-1, API-3.** Partner Central only. No server, DTO, endpoint, configuration, e-mail or Visit change. Reuse the shared `match-offer-line` fragment, its `.match__offer.match-fragment` markup, `.status-tag--success`, `OriginRules`, `OfferRules`, `OfferLabels` and `MandateLabels`; add no new page, CSS, token, script or variant.
- **DRY-1.** The offer line renders once, in `fragments/match-offer-line`; the main Offer's link, badge, price and date rules live once in `MandateViews.mainOffer`; origin handling stays in `OriginRules`.
- **TDD-1, TDD-2, TDD-3, TDD-5, TDD-8.** Failing test first; each criterion has a test named after its `AC<n>` at its level; standalone `MockMvc`, `kotlin.test`, `mockito-kotlin` and jsoup as the module already does.
- **WEB-1, WEB-2, WEB-3, WEB-5.** The fragment and the page are server-rendered and work without any script; French copy; dates and amounts through `TenantFormatter` / `OfferLabels` / `MandateLabels`.
- **A11Y-2, A11Y-3, A11Y-6.** Reuse the fragment's linked Offer number, badge and facts in reading order; the link's own text is "Offre n° &lt;number&gt;"; no CTA is rendered.
- **SEC-1, SEC-2, AUTH-2, AUTH-4, TEN-2.** The link is built with `OriginRules.withBack`: `/mandates/{id}/offers-received/{offerId}` (Listing mandate) or `/offers/{offerId}` (Search mandate), with `OriginRules.mandate(id, "proposals-title" | "matches-title")` as origin while under offer and `/mandates/{id}` on a closed deal — as the replaced alerts did. No new endpoint; the Offer pages keep checking the reader; no new customer field.
- **DS-1, DS-2, DS-5.** Port the approved prototype; reuse the shipped `.match__offer.match-fragment`, `.match-fragment__body/__head/__icon/__title/__facts`, `.status-tag--success`; no new component, variant, token or CSS.
- **PRIV-2, PRIV-19.** The main Offer fragment names only the Offer's number, badge, compact price and date; no customer, contact or document.
- **DOC-2, DOC-3.** Update the template, fragment and controller comments whose rule changes; no comment restates the code.
- **Exact copy:** *Acceptée* (success) while under offer; *Clôturée* (success) on a closed deal; "Offre n° &lt;number&gt;"; "accord du propriétaire le &lt;date&gt;" (under offer); "clôturée le &lt;date&gt;" (closed deal). No *Sous offre* alert, no *Location conclue* / *Vente conclue* alert.
- **Do not change:** the status pill and step tracker, the activity lines, the contact card, *Suivi des correspondances* (cards, #918 grouping, the closed Listing mandate's slim *Offres reçues* list), *L'annonce*, the terms, the documents, the *Mandat annulé* alert of a `CANCELLED` mandate, the *Offre indisponible* warning, the Offer pages, the server, DTOs, e-mails and the glossary.

## Review Focus

- **Which Offer.** `UNDER_OFFER` shows the accepted Offer (`acceptedOffer` from the mandate's Offers read); `CLOSED` shows the deal Offer (`dealOfferId` read). An `APPROVED` or `CANCELLED` mandate, a legacy close (no `dealOfferId`), a failed deal Offer read and an under-offer mandate without an accepted Offer render no main Offer at all.
- **Side and origin.** A Listing mandate links `/mandates/{id}/offers-received/{offerId}`, a Search mandate `/offers/{offerId}`; under offer the origin is `/mandates/{id}#proposals-title` (Listing) or `/mandates/{id}#matches-title` (Search); a closed deal uses `?back=/mandates/{id}` as the old closed alert did. Never the other side's page, never a missing origin.
- **Both alerts gone.** No `[data-under-offer]`, no `[data-panel="CLOSED"]`, no `[data-closed-deal]`, no `[data-closed-offer-link]`, no "Sous offre" / "Location conclue" / "Vente conclue" alert title anywhere; the *Mandat annulé* alert and the *Offre indisponible* warning stay.
- **Placement.** The `[data-main-offer]` block sits before the contact card in the page flow (the old *Sous offre* alert slot, between the mandate intro and the outcome flash), outside the contact section and the Suivi sections.
- **Fragment shape.** The shared `match-offer-line` renders its filled state (`offer != null`): no `match-fragment--empty`, no *Aucune offre*, no CTA (`[data-match-offer-new]`, `[data-proposal-offer-send]` absent).
- **Closed sale price.** The compact price has no " / mois" (`PeriodicityType` other than `MONTHLY`).
- **Removed fields.** No production or test reference remains to `MandateView.underOffer`, `UnderOfferView`, `dealOfferId`, `dealOfferNumber`, `dealBuyerApprovedAt`, `dealOwnerApprovedAt`, `finalPrice`, `age`.

---

### Task 1: Fold the approved prototype and build the main Offer view model

**Files:**
- Modify: `docs/prototype/partner-central/v2/mandate.html`, `docs/prototype/partner-central/v2/assets/js/partner-central.js`, `docs/prototype/partner-central/v2/README.md` (repository root)
- Modify: `src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateView.kt`, `src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt`
- Test: `src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViewsTest.kt`, `src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`

**Interfaces:**
- Produces `MainOfferView(number: String, href: String, tag: MandateRules.Tag, price: String, date: String)` in `ui/mandate/MandateView.kt`.
- Produces `MandateView.mainOffer: MainOfferView? = null`; removes `MandateView.underOffer` / `UnderOfferView`, `finalPrice`, `age`, `dealOfferId`, `dealOfferNumber`, `dealBuyerApprovedAt`, `dealOwnerApprovedAt`; keeps `dealOfferUnavailable` and `closedAt`.
- Consumes `OriginRules.withBack`, `OriginRules.mandate`, `OfferRules.tag`, `OfferLabels.price`, `OfferLabels.date`, `MandateLabels.price` (existing).

- [ ] **Step 1: Fold #924 into the standing prototype.** In the repository root, `git fetch origin bir`, then read the approved story prototype with `git show origin/bir:.bir/stories/924/prototype/README.html`, `…/index.html`, `…/partner-central/mandate.html` and `…/partner-central/assets/js/partner-central.js`. Apply only the #924 delta to the baseline:
  - `docs/prototype/partner-central/v2/mandate.html`: replace the `[data-under-offer]` alert and the `[data-panel="CLOSED"]` alert with the story prototype's `[data-main-offer]` block (`.match__offer.match-fragment`: `match-fragment__body`, `match-fragment__head` with the Offer icon, `match-fragment__title` link, `status-tag`, `match-fragment__facts` price and date), placed after `.page-intro.mandate-intro` and before `[data-mandate-flash]`; keep the baseline's comments, updated for the new rule; bump the script URL to `assets/js/partner-central.js?v=20261228a`.
  - `docs/prototype/partner-central/v2/assets/js/partner-central.js`: bring in `renderMainOffer(state, underOffer, acceptedOffer)` and its call in `render()` from the story prototype (hidden unless the mandate is under offer with an accepted Offer, or `CLOSED` with a `dealOfferId` whose Offer is readable and not the `closed-offer-unavailable` sample; link `offer/received.html` on a listing side and `offer/show.html` on a search side, with the `#proposals-title`/`#matches-title` origin under offer and no anchor on a closed deal; "Offre n° …", *Acceptée* / *Clôturée* `status-tag--success`, compact price, "accord du propriétaire le …" / "clôturée le …"); remove the `[data-under-offer]` rendering and the closed alert's content rendering that the story prototype removed, while keeping `renderClosedOffer` (`[data-closed-offer-unavailable]`) and the `[data-panel="CANCELLED"]` alert.
  - `docs/prototype/partner-central/v2/README.md`: add one row at the end of the *Changes from the current prototype* table describing the #924 change (the mandate's main Offer fragment above the contact card in place of the *Sous offre* and *Location/Vente conclue* alerts), and a `## To review #924` section at the end listing the baseline-relative review URLs: `mandate.html?id=204&offers=under-offer`, `mandate.html?id=203&listing=published&offers=under-offer`, `mandate.html?id=314`, `mandate.html?id=321`, `mandate.html?id=313&state=closed`, `mandate.html?id=304&state=closed-sale`, `mandate.html?id=315&state=closed-legacy`, `mandate.html?id=314&state=closed-offer-unavailable`, `mandate.html?id=319`, `mandate.html?id=204`, `mandate.html?id=203&listing=published`, `mandate.html?state=fall-through`. Never copy the story prototype's `README.html` or `index.html` to the baseline.
  - Commit `docs(prototype): show the mandate's main Offer above the contact card (#924)`.

- [ ] **Step 2: Failing view tests in `MandateViewsTest`.**
  - In the companion, update `DEAL_OFFER` (`Offer`) to set `price = Money(235_000, "XAF", PeriodicityType.MONTHLY)`, `closedAt = date("2026-12-22T10:00:00Z")` and `closeReason = com.wutsi.ndopify.offer.dto.OfferCloseReason.DEAL_CLOSED`, and add `ownerDecidedAt = date("2026-12-11T10:00:00Z")` to `acceptedOffer()`.
  - Replace `closed()`, `a closed mandate names its deal offer`, `a legacy close has no deal offer`, `a failed deal offer read marks it unavailable`, `the deal offer only shows on a closed mandate`, `a closed sale shows its final price without a month`, `a closed rental is unchanged`, `a closed mandate without a final price leaves the line out`, `closed - one day`, `AC2 - the under-offer search offer link returns to the mandate` and `AC3 - the under-offer listing offer link returns to the mandate` with:

  ```kotlin
  @Test
  fun closed() {
      val view = view(APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-11-01T10:00:00Z")))

      assertEquals(3, view.currentStep)
      assertEquals(listOf(true, true, true, true), view.steps.map { it.done })
      assertEquals("Clôturé", view.steps.last().label)
      assertEquals("01 nov. 2026", view.closedAt)
      assertNull(view.mainOffer)
      assertFalse(view.editable)
      assertFalse(view.cancellable)
  }

  @Test
  fun `AC2 - a closed mandate names its deal offer line`() {
      val view = view(
          APPROVED.copy(status = MandateStatus.CLOSED, dealOfferId = 8002),
          dealOffer = DEAL_OFFER,
      )

      assertEquals(
          MainOfferView(
              number = "OFF-2026-000042",
              href = "/offers/8002?back=/mandates/201",
              tag = MandateRules.Tag("Clôturée", "success"),
              price = "235K\u00A0FCFA / mois",
              date = "clôturée le 22 déc. 2026",
          ),
          view.mainOffer,
      )
      assertFalse(view.dealOfferUnavailable)
  }

  @Test
  fun `AC2 - a closed listing mandate links its received offer page`() {
      val view = view(
          APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CLOSED, dealOfferId = 8002),
          dealOffer = DEAL_OFFER,
      )

      assertEquals("/mandates/201/offers-received/8002?back=/mandates/201", view.mainOffer?.href)
  }

  @Test
  fun `AC4 - a legacy close has no main offer`() {
      val view = view(APPROVED.copy(status = MandateStatus.CLOSED, dealOfferId = null))

      assertNull(view.mainOffer)
      assertFalse(view.dealOfferUnavailable)
  }

  @Test
  fun `AC4 - a failed deal offer read has no main offer and marks it unavailable`() {
      val view = view(
          APPROVED.copy(status = MandateStatus.CLOSED, dealOfferId = 8002),
          dealOfferUnavailable = true,
      )

      assertTrue(view.dealOfferUnavailable)
      assertNull(view.mainOffer)
  }

  @Test
  fun `AC5 - a deal offer only shows on a closed mandate`() {
      val view = view(APPROVED, dealOffer = DEAL_OFFER)

      assertNull(view.mainOffer)
      assertFalse(view.dealOfferUnavailable)
  }

  @Test
  fun `AC2 - a closed sale shows its deal offer without a month`() {
      val view = view(
          APPROVED.copy(status = MandateStatus.CLOSED, listingType = ListingType.SALE, dealOfferId = 8002),
          dealOffer = DEAL_OFFER.copy(price = Money(235_000_000, "XAF", PeriodicityType.NONE)),
      )

      assertTrue(view.sale)
      assertEquals("235M\u00A0FCFA", view.mainOffer?.price)
  }

  @Test
  fun `an unknown listing type reads as a rental`() {
      assertFalse(view(MANDATE.copy(listingType = ListingType.UNKNOWN)).sale)
  }

  @Test
  fun `closed - the last step is not cancelled`() {
      assertTrue(view(APPROVED.copy(status = MandateStatus.CLOSED)).steps.none { it.cancelled })
  }

  @Test
  fun `AC1 - an under-offer search mandate shows its accepted offer line`() {
      val view = view(
          APPROVED.copy(status = MandateStatus.UNDER_OFFER),
          acceptedOffer = acceptedOffer(),
      )

      assertEquals(
          MainOfferView(
              number = "OFF-2026-000042",
              href = "/offers/8010?back=/mandates/201%23matches-title",
              tag = MandateRules.Tag("Acceptée", "success"),
              price = "235K\u00A0FCFA / mois",
              date = "accord du propriétaire le 11 déc. 2026",
          ),
          view.mainOffer,
      )
  }

  @Test
  fun `AC1 - an under-offer listing mandate links its received offer page`() {
      val view = view(
          APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.UNDER_OFFER),
          acceptedOffer = acceptedOffer(),
      )

      assertEquals(
          "/mandates/201/offers-received/8010?back=/mandates/201%23proposals-title",
          view.mainOffer?.href,
      )
  }

  @Test
  fun `AC4 - an under-offer mandate without an accepted offer has no main offer`() {
      val view = view(APPROVED.copy(status = MandateStatus.UNDER_OFFER), acceptedOffer = null)

      assertNull(view.mainOffer)
  }
  ```

- [ ] **Step 3: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateViewsTest' -Dsurefire.failIfNoSpecifiedTests=false` (repository root). Expected: compile errors on `MainOfferView`, `mainOffer` and the removed fields.

- [ ] **Step 4: Implement the view model.**
  - In `MandateView.kt`, replace the removed fields (`finalPrice`, `age`, `dealOfferId`, `dealOfferNumber`, `dealBuyerApprovedAt`, `dealOwnerApprovedAt`) with nothing (keep `closedAt`, `dealOfferUnavailable`), and replace `val underOffer: UnderOfferView? = null` with:

  ```kotlin
      /** The mandate's main Offer (#924): its accepted Offer under offer, or the Offer a closed deal closed on. */
      val mainOffer: MainOfferView? = null,
  ```

  and replace `UnderOfferView` with:

  ```kotlin
  /**
   * The mandate's main Offer (#924), shown above the contact card as the shared offer line: its number, the page that
   * follows it with this mandate as origin, its badge, compact price and date.
   */
  data class MainOfferView(
      val number: String,
      val href: String,
      val tag: MandateRules.Tag,
      val price: String,
      val date: String,
  )
  ```

  - In `MandateViews.kt`, add the `OfferLabels` and `OfferRules` imports, drop the `OfferSignatureDecision` / `OfferSignatureRole` imports, remove the `finalPrice`, `age`, `dealOfferId`, `dealOfferNumber`, `dealBuyerApprovedAt`, `dealOwnerApprovedAt` and `underOffer` arguments from `MandateView(...)`, pass `mainOffer = mainOffer(mandate, deal, acceptedOffer, formatter)`, and replace `underOffer(...)` and `approvedAt(...)` with:

  ```kotlin
      /**
       * The mandate's main Offer (#924): the accepted Offer of an UNDER_OFFER mandate, the Offer a CLOSED mandate closed
       * on. Its shared offer line: the number linked to the page that follows it with the mandate as origin, the badge
       * (*Acceptée* / *Clôturée*), the compact price and the date. Null without one (another status, a legacy close, an
       * unreadable read).
       */
      private fun mainOffer(
          mandate: Mandate,
          deal: Offer?,
          acceptedOffer: OfferSummary?,
          formatter: TenantFormatter,
      ): MainOfferView? = when (mandate.status) {
          MandateStatus.UNDER_OFFER -> acceptedOffer?.let { offer ->
              val listing = mandate.mandateType == MandateType.LISTING
              MainOfferView(
                  number = offer.number,
                  href = OriginRules.withBack(
                      if (listing) "/mandates/${mandate.id}/offers-received/${offer.id}" else "/offers/${offer.id}",
                      OriginRules.mandate(mandate.id, if (listing) "proposals-title" else "matches-title"),
                  ),
                  tag = OfferRules.tag(offer.status),
                  price = OfferLabels.price(offer, formatter),
                  date = OfferLabels.date(offer, formatter),
              )
          }
          MandateStatus.CLOSED -> deal?.let { offer ->
              val owner = mandate.mandateType == MandateType.LISTING
              MainOfferView(
                  number = offer.number,
                  href = OriginRules.withBack(
                      if (owner) "/mandates/${mandate.id}/offers-received/${offer.id}" else "/offers/${offer.id}",
                      "/mandates/${mandate.id}",
                  ),
                  tag = OfferRules.tag(offer.status, closed = true),
                  price = MandateLabels.price(offer.price, formatter),
                  date = "clôturée le " + formatter.date(offer.closedAt ?: mandate.closedAt ?: offer.modifiedAt),
              )
          }
          else -> null
      }
  ```

  (`deal` is already `dealOffer.takeIf { status == MandateStatus.CLOSED }` in `of`; `mandate.closedAt` is a `Date?`, `offer.closedAt` and `offer.modifiedAt` are `Date`.)

- [ ] **Step 5: Update `MandateControllerTest`.**
  - `closed - names the deal's offer`: add `status = OfferStatus.OWNER_APPROVED`, `closedAt = MandateViewsTest.date("2026-12-22T10:00:00Z")`, `closeReason = com.wutsi.ndopify.offer.dto.OfferCloseReason.DEAL_CLOSED` to its `Offer`, and assert:

  ```kotlin
          assertEquals(
              MainOfferView(
                  number = "OFF-2026-000042",
                  href = "/offers/8007?back=/mandates/201",
                  tag = MandateRules.Tag("Clôturée", "success"),
                  price = "235K\u00A0FCFA / mois",
                  date = "clôturée le 22 déc. 2026",
              ),
              view.mainOffer,
          )
  ```

  - `closed - a legacy close reads no offer`: `assertNull(view.mainOffer)`, `assertFalse(view.dealOfferUnavailable)`, keep `verify(offerClient, never()).get(any())`.
  - `closed - a failed offer read marks it unavailable`: `assertNull(view.mainOffer)`, `assertTrue(view.dealOfferUnavailable)`.
  - `an under-offer search reads its accepted offer and names it`: replace the `underOffer` assertions with `view.mainOffer?.number == "OFF-2026-000042"`, `view.mainOffer?.href == "/offers/8010?back=/mandates/201%23matches-title"`, `view.mainOffer?.tag == MandateRules.Tag("Acceptée", "success")`, `view.mainOffer?.price == "235K\u00A0FCFA / mois"`, `view.mainOffer?.date == "accord du propriétaire le 11 déc. 2026"`.
  - `an under-offer listing mandate names its accepted offer too`: `mandate(result).mainOffer?.number == "OFF-2026-000042"` and `mandate(result).mainOffer?.href == "/mandates/201/offers-received/8010?back=/mandates/201%23proposals-title"`.

- [ ] **Step 6: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateViewsTest,MandateControllerTest' -Dsurefire.failIfNoSpecifiedTests=false` (repository root). Expected: PASS. Commit `feat(npc): build the mandate's main Offer line`.

---

### Task 2: Show the main Offer above the contact card and drop the alerts

**Files:**
- Modify: `src/main/resources/templates/mandate.html`, `src/main/resources/templates/fragments/match-offer-line.html`, `src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt` (KDoc only)
- Test: `src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes `MandateView.mainOffer` (Task 1) and `fragments/match-offer-line :: line(offer, ctaUrl, ctaLabel, ctaHook)` (existing).
- Produces `<div th:if="${m.mainOffer != null}" data-main-offer>` wrapping the shared fragment above the contact card; removes `[data-under-offer]` and `[data-panel="CLOSED"]`.

- [ ] **Step 1: Update/add the template tests in `MandateTemplateTest`.**
  - Update the `dealOffer(...)` fixture to set `status = OfferStatus.OWNER_APPROVED`, `closedAt = date("2026-12-22T10:00:00Z")`, `closeReason = com.wutsi.ndopify.offer.dto.OfferCloseReason.DEAL_CLOSED`, and add a `periodicity: PeriodicityType = PeriodicityType.MONTHLY` parameter used by its `Money`.
  - Replace the `closed`, `a closed sale reads Vente conclue with its sale price`, `a closed rental reads Location conclue with its rent`, `closed rental names the offer, full price and both dates`, `closed sale reads Vente conclue`, `closed listing names the offer with the buyer's label`, `closed-deal offer links return to the mandate`, `closed - a failed offer read shows it unavailable` and `an under-offer mandate reads Sous offre and names the accepted offer` tests with:

  ```kotlin
  @Test
  fun closed() {
      val page = render(
          APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-11-01T10:00:00Z")),
      )

      assertNull(page.selectFirst("[data-end]"))
      assertEquals(listOf("done", "done", "done", "done"), page.select("[data-mandate-steps] li").map { it.attr("data-state") })
      // A legacy close: no Offer to show, no *Location conclue* alert.
      assertNull(page.selectFirst("[data-main-offer]"))
      assertNull(page.selectFirst("[data-panel=CLOSED]"))
      assertNull(page.selectFirst("[data-closed-deal]"))
      assertFalse(page.text().contains("Location conclue"))
  }

  @Test
  fun `AC3 - a closed mandate renders no Location conclue or Vente conclue alert`() {
      val closed = APPROVED.copy(status = MandateStatus.CLOSED, dealOfferId = 8007, closedAt = date("2026-12-22T10:00:00Z"))
      doReturn(dealOffer()).whenever(offerClient).get(8007)

      listOf(closed, closed.copy(listingType = ListingType.SALE)).forEach { mandate ->
          val page = render(mandate)

          assertNull(page.selectFirst("[data-panel=CLOSED]"))
          assertNull(page.selectFirst("[data-closed-deal]"))
          assertNull(page.selectFirst("[data-closed-offer-link]"))
          assertTrue(page.select(".alert__title").none { it.text() == "Location conclue" || it.text() == "Vente conclue" })
      }
  }

  @Test
  fun `AC2 - a closed rental shows its deal Offer above the contact card`() {
      val closed = APPROVED.copy(
          status = MandateStatus.CLOSED,
          dealOfferId = 8007,
          closedAt = date("2026-12-22T10:00:00Z"),
      )
      doReturn(dealOffer()).whenever(offerClient).get(8007)

      val page = render(closed)
      val line = page.selectFirst("[data-main-offer] .match-fragment")!!

      assertTrue(line.hasClass("match__offer"))
      assertTrue(line.hasClass("match-fragment"))
      assertFalse(line.hasClass("match-fragment--empty"))
      assertTrue(page.body().html().indexOf("data-main-offer") < page.body().html().indexOf("contact-card"))
      assertEquals("Offre n° OFF-2026-000042", plain(line.selectFirst("[data-match-offer-link]")))
      assertEquals("/offers/8007?back=/mandates/201", line.selectFirst("[data-match-offer-link]")?.attr("href"))
      assertEquals("Clôturée", plain(line.selectFirst("[data-match-offer-tag]")))
      assertTrue(line.selectFirst("[data-match-offer-tag]")!!.hasClass("status-tag--success"))
      assertEquals("235K FCFA / mois", plain(line.selectFirst("[data-match-offer-price]")))
      assertEquals("· clôturée le 22 déc. 2026", plain(line.selectFirst("[data-match-offer-date]")))
      assertNull(line.selectFirst("[data-match-offer-new]"))
      assertNull(line.selectFirst("[data-proposal-offer-send]"))
      assertFalse(page.text().contains("Location conclue"))
  }

  @Test
  fun `AC2 - a closed sale shows its deal Offer without a month`() {
      val closed = APPROVED.copy(
          status = MandateStatus.CLOSED,
          listingType = ListingType.SALE,
          dealOfferId = 8020,
          closedAt = date("2026-12-22T10:00:00Z"),
      )
      doReturn(dealOffer(id = 8020, number = "OFF-2026-000041", price = 240000000, periodicity = PeriodicityType.NONE))
          .whenever(offerClient).get(8020)

      val page = render(closed)
      val line = page.selectFirst("[data-main-offer] .match-fragment")!!

      assertEquals("240M FCFA", plain(line.selectFirst("[data-match-offer-price]")))
      assertEquals("Clôturée", plain(line.selectFirst("[data-match-offer-tag]")))
      assertFalse(page.text().contains("Vente conclue"))
  }

  @Test
  fun `AC2 - a closed listing mandate links its received offer page`() {
      val closed = APPROVED.copy(
          status = MandateStatus.CLOSED,
          mandateType = MandateType.LISTING,
          dealOfferId = 8007,
          closedAt = date("2026-12-22T10:00:00Z"),
      )
      doReturn(dealOffer()).whenever(offerClient).get(8007)

      val page = render(closed)

      assertEquals(
          "/mandates/201/offers-received/8007?back=/mandates/201",
          page.selectFirst("[data-main-offer] [data-match-offer-link]")?.attr("href"),
      )
  }

  @Test
  fun `AC2 - closed deal Offer links return to the mandate`() {
      val closed = APPROVED.copy(
          status = MandateStatus.CLOSED,
          dealOfferId = 8007,
          closedAt = date("2026-12-22T10:00:00Z"),
      )
      doReturn(dealOffer()).whenever(offerClient).get(8007)

      val search = render(closed).selectFirst("[data-main-offer] [data-match-offer-link]")
      val listing = render(closed.copy(mandateType = MandateType.LISTING))
          .selectFirst("[data-main-offer] [data-match-offer-link]")

      assertEquals("/offers/8007?back=/mandates/201", search?.attr("href"))
      assertEquals("/mandates/201/offers-received/8007?back=/mandates/201", listing?.attr("href"))
  }

  @Test
  fun `AC4 - a failed deal Offer read shows it unavailable and no main Offer`() {
      val closed = APPROVED.copy(status = MandateStatus.CLOSED, dealOfferId = 8007)
      doThrow(ResourceAccessException("down")).whenever(offerClient).get(8007)

      val page = render(closed)

      assertEquals("Offre indisponible", page.selectFirst("[data-closed-offer-unavailable] .alert__title")?.text())
      assertNull(page.selectFirst("[data-main-offer]"))
      assertFalse(page.text().contains("Location conclue"))
  }
  ```

  and:

  ```kotlin
  @Test
  fun `AC1 - an under-offer mandate shows its accepted Offer above the contact card`() {
      doReturn(APPROVED.copy(status = MandateStatus.UNDER_OFFER)).whenever(mandateClient).get(201)
      doReturn(listOf(receivedSummary(OfferStatus.OWNER_APPROVED, matchId = 9001))).whenever(offerClient).search(201L)

      val page = render(get("/mandates/201"))
      val line = page.selectFirst("[data-main-offer] .match-fragment")!!

      assertEquals("Sous offre", page.selectFirst(".mandate-intro__tags .status-tag--success")?.text())
      assertNull(page.selectFirst("[data-under-offer]"))
      assertNull(page.selectFirst("[data-panel=CLOSED]"))
      assertTrue(page.select(".alert__title").none { it.text() == "Sous offre" })
      assertTrue(page.body().html().indexOf("data-main-offer") < page.body().html().indexOf("contact-card"))
      assertTrue(line.hasClass("match__offer"))
      assertTrue(line.hasClass("match-fragment"))
      assertFalse(line.hasClass("match-fragment--empty"))
      assertEquals("Offre n° OFF-2026-000042", plain(line.selectFirst("[data-match-offer-link]")))
      assertEquals(
          "/offers/8010?back=/mandates/201%23matches-title",
          line.selectFirst("[data-match-offer-link]")?.attr("href"),
      )
      assertEquals("Acceptée", plain(line.selectFirst("[data-match-offer-tag]")))
      assertTrue(line.selectFirst("[data-match-offer-tag]")!!.hasClass("status-tag--success"))
      assertEquals("235K FCFA / mois", plain(line.selectFirst("[data-match-offer-price]")))
      assertEquals("· accord du propriétaire le 11 déc. 2026", plain(line.selectFirst("[data-match-offer-date]")))
      assertNull(line.selectFirst("[data-match-offer-new]"))
      assertNull(line.selectFirst("[data-proposal-offer-send]"))
  }

  @Test
  fun `AC4 - an under-offer mandate whose Offers read fails shows no main Offer and keeps the section warning`() {
      withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
      doReturn(APPROVED.copy(status = MandateStatus.UNDER_OFFER)).whenever(mandateClient).get(201)
      doThrow(ResourceAccessException("down")).whenever(offerClient).search(201L)

      val page = render(get("/mandates/201"))

      assertNull(page.selectFirst("[data-main-offer]"))
      assertNull(page.selectFirst("[data-under-offer]"))
      assertNotNull(page.selectFirst("[data-offers-unavailable]"))
  }

  @Test
  fun `AC4 - an under-offer mandate without an accepted Offer shows no main Offer`() {
      doReturn(APPROVED.copy(status = MandateStatus.UNDER_OFFER)).whenever(mandateClient).get(201)
      doReturn(listOf(receivedSummary(OfferStatus.OWNER_REFUSED, matchId = 9001))).whenever(offerClient).search(201L)

      val page = render(get("/mandates/201"))

      assertNull(page.selectFirst("[data-main-offer]"))
      assertNull(page.selectFirst("[data-under-offer]"))
      assertNull(page.selectFirst("[data-panel=CLOSED]"))
  }

  @Test
  fun `AC4 - an under-offer listing whose received read fails shows no main Offer and keeps the section warning`() {
      publishedListing()
      doReturn(listingMandate.copy(status = MandateStatus.UNDER_OFFER)).whenever(mandateClient).get(201)
      doThrow(ResourceAccessException("down")).whenever(offerClient).searchByListingMandate(201L)

      val page = render(get("/mandates/201"))

      assertNull(page.selectFirst("[data-main-offer]"))
      assertNull(page.selectFirst("[data-under-offer]"))
      assertNotNull(page.selectFirst("[data-proposals-offers-unavailable]"))
  }

  @Test
  fun `AC5 - an approved or cancelled mandate renders no main Offer`() {
      assertNull(render(APPROVED).selectFirst("[data-main-offer]"))

      val page = render(
          APPROVED.copy(status = MandateStatus.CANCELLED, closedAt = date("2026-10-19T10:00:00Z")),
      )

      assertNull(page.selectFirst("[data-main-offer]"))
      assertEquals("Mandat annulé", page.selectFirst("[data-panel=CANCELLED] .alert__title")?.text())
  }
  ```

  - In `an under-offer listing keeps its cards and puts the accepted offer in Sous offre`, replace `[data-under-offer-link]` with `[data-main-offer] [data-match-offer-link]` (same href).
  - In `a search reopened after a fall-through has no Sous offre banner and its match cards are back`, add `assertNull(page.selectFirst("[data-main-offer]"))` after the existing `[data-under-offer]` assertion.

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false` (repository root). Expected: failures — no `[data-main-offer]`, the two alerts still rendered, `[data-closed-deal]` selector still present.

- [ ] **Step 3: Port the template.**
  - In `templates/mandate.html`, replace the whole `<div class="alert alert--success" th:if="${m.status.name() == 'UNDER_OFFER'}" data-under-offer> … </div>` block (its comment included) with:

  ```html
                  <!--/*
                      #924: the mandate's main Offer above the contact card: the accepted Offer of an UNDER_OFFER
                      mandate, or the Offer a CLOSED deal closed on. The shared offer line (fragments/match-offer-line)
                      renders the linked number, badge, compact price and date, with no CTA.
                  */-->
                  <div th:if="${m.mainOffer != null}" data-main-offer>
                      <div th:replace="~{fragments/match-offer-line :: line(${m.mainOffer}, null, null, null)}"></div>
                  </div>
  ```

  - Remove the whole `<div class="alert alert--success" th:if="${m.status.name() == 'CLOSED'}" data-panel="CLOSED"> … </div>` block; keep the `<div class="alert alert--warning" th:if="${m.status.name() == 'CLOSED' and m.dealOfferUnavailable}" data-closed-offer-unavailable> … </div>` warning and the `<div class="alert alert--info" th:if="${m.status.name() == 'CANCELLED'}" data-panel="CANCELLED"> … </div>` alert unchanged.
  - In the head comment, replace the closed-panel wording (the old "A CLOSED mandate words its panel as the deal…" sentence) with the main-Offer rule (`m.mainOffer`, the shared offer line above the contact card, no CTA, no alert for a legacy close or an unreadable deal Offer); change "the closed deal's offer link carries `?back=/mandates/{id}`" to "the closed deal's offer line carries `?back=/mandates/{id}`".
  - In `templates/fragments/match-offer-line.html`, update the doc comment's `offer:` line to name the mandate page's main Offer (`MainOfferView`, #924) among the views that include the same line.
  - In `MandateController.kt`, update the class KDoc sentence "An UNDER_OFFER mandate names the accepted offer and its two answer dates; a search parked under offer keeps…" to "An UNDER_OFFER mandate, and a CLOSED one closed on an Offer, show that Offer's shared offer line above the contact card ([MandateViews.of]'s main Offer, #924); a search parked under offer keeps…", and the `dealOffer` KDoc: "failing only marks the page's offer section unavailable" → "the page's *Offre indisponible* warning and leaves its main Offer line out".

- [ ] **Step 4: Run** the Step 2 command. Expected: PASS.

- [ ] **Step 5: Full verification.** Run `mvn -pl modules/ndopify-partner-central -am verify` (repository root) — ktlint on the changed Kotlin, all module tests, the page scripts (`page-script-tests`; no script or fixture changed, the page still renders without JS) and the coverage gate. Expected: `BUILD SUCCESS`. Commit `feat(npc): show the mandate's main Offer above the contact card`.

## QA

```yaml
- ac: AC1
  type: covered
  title: A mandate under offer shows its accepted Offer fragment above the contact card
  note: MandateViewsTest, MandateControllerTest and MandateTemplateTest pin the accepted Offer line (link to the received-offer or Offer page with the mandate origin, Acceptée badge, compact price, date) above the contact card for Search and Listing mandates; the page is server-rendered and no sandbox persona holds an under-offer mandate.
- ac: AC2
  type: covered
  title: A mandate closed on an Offer shows its Offer fragment above the contact card
  note: MandateViewsTest, MandateControllerTest and MandateTemplateTest pin the deal Offer line (received-offer or Offer page link with the mandate origin, Clôturée badge, compact price without a month on a sale, clôturée le date) above the contact card for Search and Listing mandates; no sandbox persona holds a closed mandate.
- ac: AC3
  type: covered
  title: The Sous offre and Location/Vente conclue alerts no longer render
  note: MandateTemplateTest pins no data-under-offer alert, no data-panel=CLOSED alert, no data-closed-deal nor data-closed-offer-link, and no Sous offre / Location conclue / Vente conclue alert title on under-offer and closed mandates.
- ac: AC4
  type: covered
  title: No Offer to show - legacy close, unreadable or missing Offer
  note: MandateViewsTest, MandateControllerTest and MandateTemplateTest pin no main Offer and no alert for a legacy close, for a failed deal Offer read (keeping the Offre indisponible warning), and for a missing accepted Offer on an under-offer mandate (keeping the section warning when the read failed).
- ac: AC5
  type: covered
  title: The rest of the page and the other statuses are unchanged
  note: MandateTemplateTest and the existing module suite pin the status pill, steps, activity lines, contact card, Suivi des correspondances, Offres reçues, L'annonce, terms, documents, the Mandat annulé alert, and no main Offer on an approved or cancelled mandate.
- ac: AC6
  type: covered
  title: No JavaScript required and the shared Offer line is reused
  note: MandateTemplateTest renders the page through Thymeleaf with no script; the fragment carries the shared match__offer match-fragment classes and data-match-offer-* hooks with no CTA and no empty state, and no CSS, token or script was added.
```
