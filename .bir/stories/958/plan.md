# #958 A closed Listing mandate has no separate *Offres reçues* section: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#958](https://github.com/wutsi/ndopify-mono/issues/958) (bug, `UI: yes`)
**Base:** f5232df704e8e24b2d0171dd3bc56ab2445c214c
**Builds on:** none
**Prototype (approved):** [`.bir/stories/958/prototype/README.html`](prototype/README.html) — `prototype/mandate.html`, `prototype/offer/received.html`, `prototype/assets/js/partner-central.js`, `prototype/assets/css/offers.css`, `prototype/README.md`; delta: a `CLOSED` Listing mandate loses its separate *Offres reçues* section (its received Offers stay on the Buyers' cards of *Suivi des correspondances*, the main Offer above the contact card unchanged), and the received-offer page's default back link and `offer/show.html`'s listing-side default back target `#proposals-title` instead of the removed `#offers-title`

**Stands on:** merged #516/#596/#738/#924 (the closed Listing mandate's slim list, the cards, the read-only history and the main Offer line), merged #936 (its `mandate.html` lease comment, its lease tests and prototype delta, its `README.md` row), and the formerly blocking plans now merged: #940 (`partner-central.js`'s `roundCommissionAmount`, its `MandateTemplateTest` commission test, its `README.md` row); #942 (`partner-central.js`'s closed samples 322/324/325, `RECORDED_COMMISSIONS`, `recordedCommissionOf`, its closed `MandateTemplateTest` `AC1`/`AC3` assertions and `README.md` row, and its `## To review #942` section — off its plan, its Task 3 also updated `SandboxPublicListingEndpointsTest` and `VisitOfferPageReadsTest` expectations for the new public closed listings and the busy Agent's home sent offers); and #943 (`performance.html`, `performance.css`, its `README.md` row and its `## To review #943` section — off its plan, its Task 2 also updated the Thymeleaf comment in `performance.html` since `total` now marks the closed-deals and commissions totals (DOC-3)). Paths below are relative to the repository root.

**Goal:** A `CLOSED` Listing mandate's page shows no separate *Offres reçues* section: its received Offers are read on their Buyers' cards in *Suivi des correspondances*, as on an `APPROVED`, `UNDER_OFFER` or `CANCELLED` Listing mandate; each card carries its Match's newest Offer with no action; the deal Offer above the contact card stays; the removed list's empty and competing-closure sentences leave with it; and the received-offer page's default back link and a deleted draft Offer's default redirect target an existing *Suivi des correspondances* heading instead of the removed `#offers-title`.

**Architecture:** Partner Central only. `MandateController` stops building `receivedOfferSection`; `mandate.html` stops rendering `fragments/mandate-offers-received.html` (deleted), the list view models (`ReceivedOfferRowView`, `ReceivedOfferSectionView`) and `ReceivedOfferViews.section`/`row`/`dateLine` leave, and `.offer-row__answer` leaves `offers.css`. The received Offers read (`offerClient.searchByListingMandate`), `ReceivedOfferViews.byMatch` and the `Suivi des correspondances` cards are unchanged, so a `CLOSED` Listing mandate's cards carry their offers as the other statuses do. `ReceivedOfferController.BACK` moves from `/mandates/%d#offers-title` to `/mandates/%d#proposals-title`; `OfferController.delete`'s default redirect uses its existing `BACK` (`/mandates/%d#matches-title`). The approved prototype delta is folded into `docs/prototype/partner-central/v2/` for the mandate page, the received-offer page, the script, the stylesheet and the README. No server, DTO, sandbox, e-signature or other module change.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain HTML/CSS/JS in the standing prototype; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`, jsoup, `node:test` with jsdom (page-script tests); Maven.

**Spec:** the enriched body of story #958 (AC1–AC6, decisions of 2026-12-29, dependencies/risks/assumptions, out of scope) and the approved prototype `.bir/stories/958/prototype/`.

## File Structure

| File | Change |
| --- | --- |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt` | Remove the `receivedOfferSection` model attribute and update the KDoc that says a `CLOSED` Listing mandate keeps the slim list |
| `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` | Remove the *Offres reçues* `th:block` and its comment, and the header comment's `receivedOfferSection` lines |
| `modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-offers-received.html` | Delete: the list-only fragment has no caller |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferView.kt` | Delete `ReceivedOfferRowView` and `ReceivedOfferSectionView` |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt` | Delete `section`, `row`, `dateLine` and the unused `Mandate` and `MandateLabels` imports; update the KDoc; keep `of`, `byMatch`, `url`, `tag` |
| `modules/ndopify-partner-central/src/main/assets/css/offers.css` | Remove the `.offer-row__answer` rule |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferController.kt` | `BACK` → `/mandates/%d#proposals-title`; update its KDoc |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt` | `delete`'s default destination uses `BACK.format(offer.mandateId)`; update its KDoc |
| `docs/prototype/partner-central/v2/mandate.html`, `offer/received.html`, `assets/js/partner-central.js`, `assets/css/offers.css`, `README.md` | Fold only #958's approved prototype delta |
| Tests | `MandateControllerTest`, `MandateTemplateTest`, `ReceivedOfferViewsTest`, `ReceivedOfferControllerTest`, `ReceivedOfferTemplateTest`, `OfferControllerTest` |

## Global Constraints

- **SOC-1, SOC-4, KISS-1, DRY-1, YAGNI-1.** Remove the list and its view models once; keep the single received-offers read and `ReceivedOfferViews.byMatch` as the cards' only source; no new endpoint, DTO field, configuration key, component, variant, token or CSS value. `OfferController.delete` reuses its `BACK` constant.
- **DOC-2, DOC-3, DOC-4.** KDoc says what remains and why no status keeps a separate list (the cards are the one place); French UI copy stays verbatim from the approved prototype; English code, comments and docs; no `AGENTS.md`, `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, `ARCHITECTURE.md` or `MEMORY.md` edit.
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-8.** Failing tests first; each criterion has an `AC<n>` test at its level: `MandateTemplateTest` and `MandateControllerTest` (page and model), `ReceivedOfferViewsTest` (card views), `ReceivedOfferControllerTest` and `ReceivedOfferTemplateTest` (default back link), `OfferControllerTest` (draft-deletion redirect).
- **WEB-1, WEB-2, WEB-3, WEB-5, A11Y-2, A11Y-3, DS-2, DS-3, DS-4, DS-5.** Pages stay server-rendered and work without JavaScript; the removed section's copy leaves (never hidden with CSS or a script); the cards, main Offer and back links reuse the shipped components and classes with the tenant's formatter; an approved prototype is ported, not redesigned.
- **PRIV-19.** Fixtures stay synthetic.
- **Shared files.** `mandate.html`, `docs/prototype/partner-central/v2/mandate.html`, `assets/js/partner-central.js`, `README.md`, `MandateTemplateTest` and `MandateControllerTest` also carry merged #936's and merged #940's, #942's and #943's changes — `MandateTemplateTest` its #942 recorded-Commission `AC1`/`AC3` tests and `EarnedCommission` import, `partner-central.js` its #940 `roundCommissionAmount` and #942 closed samples, `RECORDED_COMMISSIONS` and `recordedCommissionOf`, `README.md` its #940/#942/#943 rows and `## To review #942`/`## To review #943` sections; keep them and never revert their rows, hunks or assertions.
- **Exact copy kept:** *Suivi des correspondances*, *Offres indisponibles*, *Les offres de cette annonce ne peuvent pas être lues pour le moment.*, *Ce mandat s'est terminé sans proposition acceptée ou refusée.*, *Offre fermée*, « ← Offres reçues », « ← Accueil »; the removed sentences are *Offre fermée par l'acceptation d'une autre offre.* and *Aucune offre reçue : ce mandat a été clôturé sans offre.*
- **Removed-rule check.** `.offer-row__answer` goes; the `.offer-list` and `.offer-row` rules stay (the Espace agent home's *Offres* cards use them).

## Review Focus

- **A Matchless Offer or an older Offer of a Match resurfacing on the page.** An Offer with no Match id or an older Offer of a Match must stay off the page: only each Match's newest Offer is on its Buyer's card, and no list row returns. Pinned by `MandateTemplateTest` `AC2 - ...`.
- **A back link or redirect still pointing at the removed heading.** Any remaining `#offers-title` target on a Listing mandate breaks the return from a received Offer or a deleted draft. Pinned by `AC5`/`AC6` tests and the grep of Task 3.
- **The cards losing their Offers or an action reappearing on the closed mandate.** A `CLOSED` Listing mandate's cards keep their offer lines and carry no *Faire une offre* nor *Ouvrir et transmettre*. Pinned by `AC1` and `AC2` tests and `MandateControllerTest` `AC1 - ...`.
- **A failed received-offers read reading as empty.** The cards keep the *Offres indisponibles* warning and no Offer line, never *Aucune offre*. Pinned by `AC4` test.
- **The standing prototype fold reverting a merged story's delta.** Folding from the story prototype whole would drop #940's `roundCommissionAmount`, #942's closed samples and `recordedCommissionOf`, #936's lease comment/tests and #943's *Commissions* row; the fold applies only the #958 diff and Task 3 checks them.

---

### Task 1: Remove the closed Listing mandate's *Offres reçues* list and fold the page's prototype delta

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Delete: `modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-offers-received.html`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/offers.css`
- Fold: `docs/prototype/partner-central/v2/mandate.html`, `offer/received.html`, `assets/js/partner-central.js`, `assets/css/offers.css`, `README.md`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`, `.../mandate/MandateTemplateTest.kt`, `.../offer/ReceivedOfferViewsTest.kt`

**Interfaces:**
- Consumes: `MandateRules.receivedOffersShown`, `ReceivedOfferViews.byMatch`, `ListingViews.clients`/`ProposalRowView.offer` (all unchanged).
- Produces: `MandateController` adds no `receivedOfferSection`; `ReceivedOfferView.kt` no longer declares `ReceivedOfferRowView` or `ReceivedOfferSectionView`; `ReceivedOfferViews` no longer declares `section`, `row` or `dateLine`; `of` and `byMatch` keep their signatures.

- [ ] **Step 1: Write the failing tests.**

In `MandateTemplateTest`, replace the test `a closed listing mandate shows its read-only history beside the slim Offres recues list` with:

```kotlin
    @Test
    fun `AC1 - a closed listing mandate has no Offres recues section and keeps its cards`() {
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        endedListing(
            MandateStatus.CLOSED,
            ListingStatus.RENTED,
            answered,
            offers = listOf(receivedSummary(OfferStatus.OWNER_APPROVED)),
        )
        doReturn(listOf(receivedSummary(OfferStatus.OWNER_APPROVED))).whenever(offerClient).search(204L)

        val page = render(get("/mandates/201"))

        assertNull(page.selectFirst("[data-offers-received-section]"))
        assertNull(page.selectFirst("#offers-title"))
        assertFalse(page.text().contains("Offres reçues"))
        val proposals = page.selectFirst("[data-listing-proposals]")!!
        assertEquals(3, proposals.select("[data-proposal]").size)
        assertEquals(
            listOf("Intéressés", "Sous offre", "Terminés"),
            proposals.select("h3.assignments__group-title").map { it.text() },
        )
        assertEquals("Acceptée", plain(page.selectFirst("#proposal-9002 [data-match-offer-tag]")))
        assertNull(proposals.selectFirst("[data-proposal-offer-send]"))
        assertNull(page.selectFirst("[data-listing-section]"))
    }
```

Replace the test `the listing thread reads Annulee in error and Cloturee in success`, the test `AC6 - the mandate page offer rows stay plain cards` and the test `a closed listing mandate without offers says it closed without one` with:

```kotlin
    @Test
    fun `AC2 - a closed listing mandate's cards carry each Match's newest Offer and no matchless Offer`() {
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        val older = receivedSummary(OfferStatus.OWNER_REFUSED, id = 8010, matchId = 9003)
            .copy(modifiedAt = date("2026-12-10T09:14:00Z"))
        val newer = receivedSummary(OfferStatus.OWNER_APPROVED, id = 8011, matchId = 9003)
            .copy(modifiedAt = date("2026-12-11T10:00:00Z"))
        val matchless = receivedSummary(OfferStatus.OWNER_REFUSED, id = 8012, matchId = 0)
        endedListing(
            MandateStatus.CLOSED,
            ListingStatus.RENTED,
            answered,
            offers = listOf(older, newer, matchless),
        )

        val page = render(get("/mandates/201"))
        val card = page.selectFirst("#proposal-9003")!!

        assertNull(page.selectFirst("[data-offers-received-section]"))
        assertNull(page.selectFirst("a[href*='/offers-received/8010']"))
        assertNull(page.selectFirst("a[href*='/offers-received/8012']"))
        assertEquals(
            "/mandates/201/offers-received/8011?back=/mandates/201%23proposals-title",
            card.selectFirst("[data-proposal-offer] [data-match-offer-link]")?.attr("href"),
        )
        assertEquals("Acceptée", plain(card.selectFirst("[data-match-offer-tag]")))
        assertNull(card.selectFirst("[data-proposal-offer-send]"))
    }

    @Test
    fun `AC3 - a closed listing mandate shows no list-only sentence and keeps the ended empty sentence`() {
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        endedListing(
            MandateStatus.CLOSED,
            ListingStatus.RENTED,
            answered,
            offers = listOf(receivedSummary(OfferStatus.CLOSED_BY_ACCEPTANCE, id = 8011, matchId = 9003)),
        )

        val closed = render(get("/mandates/201"))

        assertFalse(closed.text().contains("Offre fermée par l'acceptation d'une autre offre."))
        assertFalse(closed.text().contains("Aucune offre reçue"))

        endedListing(MandateStatus.CLOSED, ListingStatus.RENTED, emptyList())
        val empty = render(get("/mandates/201"))

        assertNull(empty.selectFirst("[data-offers-received-section]"))
        assertEquals(
            "Ce mandat s'est terminé sans proposition acceptée ou refusée.",
            plain(empty.selectFirst("[data-proposals-empty]")),
        )
    }

    @Test
    fun `AC4 - a failed received-offers read on a closed listing mandate shows the warning and no section`() {
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        endedListing(MandateStatus.CLOSED, ListingStatus.RENTED, answered)
        doThrow(ResourceAccessException("down")).whenever(offerClient).searchByListingMandate(201L)

        val page = render(get("/mandates/201"))

        assertNull(page.selectFirst("[data-offers-received-section]"))
        assertNull(page.selectFirst("[data-proposal-offer]"))
        val warning = page.selectFirst("[data-proposals-offers-unavailable]")!!
        assertTrue(warning.text().contains("Offres indisponibles"))
        assertTrue(warning.text().contains("Les offres de cette annonce ne peuvent pas être lues pour le moment."))
        assertEquals(3, page.select("[data-proposal]").size)
    }
```

In `MandateTemplateTest`, in `AC5 - an ended listing mandate renders only answered proposals with history-neutral empty copy`, replace:

```kotlin
        assertEquals(1, closed.select("[data-offers-received-list] .offer-row").size)
```

with:

```kotlin
        assertNull(closed.selectFirst("[data-offers-received-section]"))
```

and in `AC7 - the search side and other listing sections are unchanged`, replace:

```kotlin
        assertNotNull(page.selectFirst("[data-offers-received-section]"))
        assertEquals(1, page.select("[data-offers-received-list] .offer-row").size)
```

with:

```kotlin
        assertNull(page.selectFirst("[data-offers-received-section]"))
```

In `MandateControllerTest`, delete the import `com.wutsi.ndopify.npc.ui.offer.ReceivedOfferSectionView` and replace the test `a closed listing mandate shows its read-only history beside the slim offers list` with:

```kotlin
    @Test
    fun `AC1 - a closed listing mandate renders no received offers list and reads its offers on the cards`() {
        doReturn(
            APPROVED.copy(
                mandateType = MandateType.LISTING,
                status = MandateStatus.CLOSED,
                closedAt = date("2026-12-22T10:00:00Z"),
            ),
        ).whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.RENTED)).whenever(listingClient).get(501)
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        doReturn(answered)
            .whenever(matchClient).searchByListings(listOf(501), listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED))
        doReturn(ListingViewsTest.SEARCHES).whenever(mandateClient).searchByIds(any(), any())
        doReturn(ListingViewsTest.CUSTOMERS).whenever(customerClient).search(any())
        doReturn(emptyList<VisitSummary>()).whenever(visitClient).searchByListings(any(), any(), any(), any())
        doReturn(listOf(receivedSummary(OfferStatus.OWNER_APPROVED))).whenever(offerClient)
            .searchByListingMandate(201L)
        doReturn(listOf(receivedSummary(OfferStatus.OWNER_APPROVED))).whenever(offerClient)
            .search(204L)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertNull(model(result)["receivedOfferSection"])
        val proposals = model(result)["listingProposals"] as ProposalsView
        assertTrue(proposals.readOnly)
        assertEquals(answered.map { it.id }.sorted(), proposals.rows.map { it.matchId }.sorted())
        assertEquals(listOf("Intéressés", "Sous offre", "Terminés"), proposals.groups.map { it.label })
        assertNotNull(proposals.rows.first { it.matchId == 9002L }.offer)
        verify(offerClient).searchByListingMandate(201L)
        assertNull(model(result)["mandateListing"])
    }
```

In `ReceivedOfferViewsTest`, delete the tests that exercise the removed list view: `the thread row dates the fall-through with its reason`, `the thread lists the received offers newest first with B's tone`, `AC3 - a closed listing's received-offer row returns to its offers list`, `the closed list has no next action`, `an owner-refused row keeps its date and carries no reason segment`, `the with-owner row reads the deadline, the expired one the missed deadline` and `offers null is unavailable, empty is not`. Replace `the closure wording is shared with the offer labels` with:

```kotlin
    @Test
    fun `the closure wording is shared with the offer labels`() {
        assertEquals("fermée par l'acceptation d'une autre offre", OfferLabels.closeReasonText(OfferCloseReason.OTHER_OFFER_ACCEPTED))
        assertEquals("votre client a accepté une autre offre", OfferLabels.closeReasonText(OfferCloseReason.BUYER_ACCEPTED_OTHER_OFFER))
    }
```

and replace `a match keeps its newest offer` with:

```kotlin
    @Test
    fun `AC2 - a match keeps its newest offer and ignores an Offer with no Match`() {
        val older = summary(OfferStatus.OWNER_REFUSED).copy(id = 8001, createdAt = OfferFixtures.DECIDED, modifiedAt = OfferFixtures.DECIDED)
        val newer = summary(OfferStatus.WITH_OWNER).copy(id = 8020)
        val matchless = summary(OfferStatus.WITH_AGENT).copy(id = 8030, matchId = 0)

        val cards = ReceivedOfferViews.byMatch(listOf(newer, older, matchless), 203, FORMATTER)

        assertEquals(1, cards.size)
        assertEquals(8020L, cards.values.single().offerId)
        assertFalse(cards.containsKey(0L))
    }
```

- [ ] **Step 2: See them fail.**

From the repository root:

```bash
mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='*TemplateTest,MandateControllerTest,ReceivedOfferViewsTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: the new `AC1`–`AC4` tests fail on the existing list (`[data-offers-received-section]` / `#offers-title` present, `receivedOfferSection` in the model, the list-only sentences rendered) and no other test does. `*TemplateTest` is kept in the selection so the template tests write every page fixture the page-script phase needs after the fix.

- [ ] **Step 3: Remove the list from production.**

`MandateController.kt`: delete the `model.addAttribute("receivedOfferSection", ...)` block, and in the class KDoc replace:

```text
 * proposal card, an under-offer search and a stayed card with no offer render none (#741). A LISTING mandate's
 * received offers sit on its clients' cards instead ([ReceivedOfferViews.byMatch], #596) — a failed read leaves every
 * card without its offer line and the section says so — and only a CLOSED one keeps the slim *Offres reçues* list
 * ([ReceivedOfferViews.section], #516). An UNDER_OFFER mandate, and a CLOSED one closed on an Offer, show that Offer's
```

with:

```text
 * proposal card, an under-offer search and a stayed card with no offer render none (#741). A LISTING mandate's
 * received offers sit on its clients' cards ([ReceivedOfferViews.byMatch], #596, #958) — a failed read leaves every
 * card without its offer line and the section says so; no status keeps a separate *Offres reçues* list. An
 * UNDER_OFFER mandate, and a CLOSED one closed on an Offer, show that Offer's
```

`templates/mandate.html`: delete the header comment's two lines:

```text
  "receivedOfferSection" is a CLOSED listing mandate's slim Offres reçues list (ReceivedOfferSectionView, #516): its
  rows newest first, or its "unavailable"; null on any other mandate.
```

and delete the section block:

```html
                <!--/*
                    #516/#596: a CLOSED listing mandate's slim *Offres reçues* list; a published or under-offer listing
                    has no thread, its received offers sit on its clients' cards. "receivedOfferSection" is null on any
                    other mandate, unavailable when the offers can't be read (never "Aucune offre").
                */-->
                <th:block th:if="${receivedOfferSection != null}">
                    <th:block th:replace="~{fragments/mandate-offers-received :: offers(${receivedOfferSection}, ${m.id})}"></th:block>
                </th:block>
```

Delete `templates/fragments/mandate-offers-received.html`.

`ReceivedOfferView.kt`: delete `ReceivedOfferRowView` and `ReceivedOfferSectionView` with their KDoc blocks; keep `ReceivedOfferView`, `ReceivedOfferCardView`.

`ReceivedOfferViews.kt`: delete `section`, `row` and `dateLine` (with the thread's KDoc); keep `url` (used by `byMatch`) and `tag`; remove the imports `com.wutsi.ndopify.mandate.dto.Mandate` and `com.wutsi.ndopify.npc.ui.mandate.MandateLabels`; replace the object's KDoc with:

```kotlin
/**
 * Builds agent B's offer page and a listing mandate's received-offer card lines from ndopify-server's offer(s).
 *
 * The page shows the offer's parties (#629), then the buyer's frozen terms in full amounts and the listing as read
 * now. The owner's answer adds its date, its reason and its *Précisions*; the dates list keeps the handoff, the
 * owner's decision, the refusal and the close. B follows the owner's answer and transmits a fallback offer (one
 * still with the listing's agent because the automatic hand-off failed); he never accepts for him and never edits
 * (an admin only reads). An ended listing mandate's page (`readOnly`, #779) is consult-only: it keeps its past/neutral
 * tags and never offers the transmission, while the active page is unchanged. Each match card carries its Match's
 * newest Offer ([byMatch]); its link carries the listing mandate origin as `back` (#765), `#proposals-title`
 * (#596, #958).
 */
```

`assets/css/offers.css`: delete:

```css
.offer-row__answer {
    margin-top: var(--space-1);
    font-size: var(--step-hint);
}
```

- [ ] **Step 4: See them pass.**

Run Step 2's command. Expected: `BUILD SUCCESS`, the page-script tests included.

- [ ] **Step 5: Fold the approved prototype's #958 delta into the standing prototype.**

From the repository root, fetch the records and read the approved delta against the story's base (the story prototype is the same folder as the baseline at the story's base `731bb6085` plus #958):

```bash
git fetch origin bir
for f in mandate.html offer/received.html assets/js/partner-central.js assets/css/offers.css README.md; do
  echo "== $f"
  diff -u <(git show 731bb6085:docs/prototype/partner-central/v2/$f) \
          <(git show origin/bir:.bir/stories/958/prototype/$f) || true
done
```

Apply those #958 hunks to the current `docs/prototype/partner-central/v2/` files, keeping every delta merged there — merged #936's `mandate.html` lease comment and README row, #940's `partner-central.js` `roundCommissionAmount` and README row, #942's `partner-central.js` closed samples 322/324/325, `RECORDED_COMMISSIONS`, `recordedCommissionOf`, closed `renderTerms`/`renderCoBrokerage` branches, offers 8080–8082, README row and `## To review #942` section, and #943's `performance.html`/`performance.css`, README row and `## To review #943` section. Concretely:

- `docs/prototype/partner-central/v2/mandate.html`: delete the `<section class="section" aria-labelledby="offers-title" hidden data-offers>` block and its comment (leave the match section's `data-offers-unavailable` alert untouched).
- `docs/prototype/partner-central/v2/offer/received.html`: the static default back link `#offers-title` becomes `#proposals-title`.
- `docs/prototype/partner-central/v2/assets/css/offers.css`: delete `.offer-row__answer`.
- `docs/prototype/partner-central/v2/assets/js/partner-central.js`: update the #738 closed-mandate comment to read *Their cards are the only received offers (#958).*; delete `renderOffers` and its call; in the listing proposals' `offersUnavailable` flag add `|| params.get("state") === "closed-offer-unavailable"` and keep `state=closed-offer-unavailable` on its *Recharger* link; in the `offer/show.html` default back change `&listing=published#offers-title` to `&listing=published#proposals-title`; in `defaultReceivedBack` (and its static fallback) change `#offers-title` to `#proposals-title`.
- `docs/prototype/partner-central/v2/README.md`: apply only #958's edits — the #958 row in *Changes from the current prototype*, the updated clauses of the #596/#738/#765/#779/#924 rows and #516 state tables, and the `## To review #958` section after `## To review #943` and before *Out of scope, never promised here* — keeping the rows and notes of every other story, #942's and #943's rows and `## To review` sections and #934–#936's merged wording included.

Do **not** copy the story prototype's `README.html` into the baseline (it is the story's review index, not part of the standing prototype), and never replace a baseline file whole.

- [ ] **Step 6: Check the fold.**

```bash
git grep -n "#offers-title" -- docs/prototype/partner-central/v2/mandate.html docs/prototype/partner-central/v2/offer/received.html docs/prototype/partner-central/v2/assets/js/partner-central.js | grep -v "home-offers-title"
git grep -nE "renderOffers|data-offers-title|data-offers-template|data-offers-empty|data-offers-error|offer-row__answer" -- docs/prototype/partner-central/v2/mandate.html docs/prototype/partner-central/v2/assets/js/partner-central.js docs/prototype/partner-central/v2/assets/css/offers.css
git grep -n "roundCommissionAmount\|recordedCommissionOf\|lease.js" -- docs/prototype/partner-central/v2/assets/js/partner-central.js docs/prototype/partner-central/v2/README.md | head
```

Expected: the first two commands print nothing; the third still finds the merged #940/#942/#943 markers (for the README/sections that landed at implementation time) — never a reverted file.

---

### Task 2: The remaining back links target *Suivi des correspondances*

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferControllerTest.kt`, `.../offer/ReceivedOfferTemplateTest.kt`, `.../offer/OfferControllerTest.kt`

**Interfaces:**
- Consumes: `OriginRules.of` / `OriginRules.mandate` (unchanged), `OfferController.BACK` (`/mandates/%d#matches-title`).
- Produces: `ReceivedOfferController.BACK` is `/mandates/%d#proposals-title`; the label stays `← Offres reçues` (`OriginRules.OFFRES_RECUES`) and `← Accueil` from the home; `OfferController.delete`'s default redirect is `/mandates/{offer.mandateId}#matches-title`.

- [ ] **Step 1: Write the failing tests.**

In `ReceivedOfferControllerTest`, in `the page reads the offer received on the listing`, replace:

```kotlin
        assertEquals("/mandates/203#offers-title", model(result)["back"])
```

with:

```kotlin
        assertEquals("/mandates/203#proposals-title", model(result)["back"])
```

Replace the test `AC3 - the received-offer page opened from its listing mandate returns to that mandate` with:

```kotlin
    @Test
    fun `AC5 - a card origin and the default back link target the listing mandate's Suivi des correspondances`() {
        val mandate = mvc.perform(
            get("/mandates/203/offers-received/8002").param("back", "/mandates/203#proposals-title"),
        ).andReturn()
        assertEquals("/mandates/203#proposals-title", model(mandate)["back"])
        assertEquals("← Offres reçues", model(mandate)["backLabel"])
        assertEquals("?back=/mandates/203%23proposals-title", model(mandate)["pageQuery"])
        assertEquals("&back=/mandates/203%23proposals-title", model(mandate)["backQuery"])

        val absent = mvc.perform(get("/mandates/203/offers-received/8002")).andReturn()
        assertEquals("/mandates/203#proposals-title", model(absent)["back"])
        assertEquals("← Offres reçues", model(absent)["backLabel"])
    }
```

Replace the test `AC7 - an invalid received-offer origin falls back to the listing mandate` with:

```kotlin
    @Test
    fun `AC5 - an invalid received-offer origin falls back to the listing mandate's Suivi des correspondances`() {
        listOf(
            "https://evil.example/x",
            "javascript:alert(1)",
            "//evil",
            "/listings/501",
            "/mandates/abc",
        ).forEach { back ->
            val result = mvc.perform(get("/mandates/203/offers-received/8002").param("back", back)).andReturn()

            assertEquals("/mandates/203#proposals-title", model(result)["back"], back)
            assertEquals("← Offres reçues", model(result)["backLabel"], back)
        }
    }
```

In `ReceivedOfferTemplateTest`, replace the test `AC2 - the received offer page's top back link reads Offres reçues` with:

```kotlin
    @Test
    fun `AC5 - the received offer page's default back link returns to the listing mandate's Suivi des correspondances`() {
        val page = render(get("/mandates/203/offers-received/8002"))
        val back = page.selectFirst("[data-back-link]")!!
        assertEquals("/mandates/203#proposals-title", back.attr("href"))
        assertEquals("← Offres reçues", back.text())
    }
```

and in `AC7 - an invalid received-offer origin renders the mandate default`, replace the test name and the expected href:

```kotlin
    @Test
    fun `AC5 - an invalid received-offer origin renders the listing mandate's Suivi des correspondances`() {
        listOf("https://evil.example/x", "javascript:alert(1)", "//evil", "/listings/501", "/mandates/abc")
            .forEach { back ->
                val page = render(get("/mandates/203/offers-received/8002").param("back", back))

                val link = page.selectFirst("[data-back-link]")!!
                assertEquals("/mandates/203#proposals-title", link.attr("href"), back)
```

In `OfferControllerTest`, replace the test `delete posts and returns to the mandate` with:

```kotlin
    @Test
    fun `AC6 - deleting a draft offer returns to the search mandate's Suivi des correspondances`() {
        val result = mvc.perform(post("/offers/8002/delete")).andReturn()

        verify(offerClient).delete(8002L)
        assertEquals("redirect:/mandates/204#matches-title", result.modelAndView?.viewName)
        assertEquals(8002L, result.flashMap[MandateController.OFFER_DELETED])
    }
```

and replace every remaining `redirect:/mandates/204#offers-title` in `OfferControllerTest` (in `delete - a refused or failed deletion comes back safely`, `delete ignores a home or foreign origin and keeps today's destination` and the origin-keeping test near the end) with `redirect:/mandates/204#matches-title`, and `/mandates/204#offers-title` (the `redirectedUrl` assertion) with `/mandates/204#matches-title`.

- [ ] **Step 2: See them fail.**

```bash
mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='*TemplateTest,ReceivedOfferControllerTest,OfferControllerTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: the `AC5` and `AC6` tests fail because the pages and redirects still carry `#offers-title`; no other test does.

- [ ] **Step 3: Change the two defaults.**

`ReceivedOfferController.kt`: change `const val BACK = "/mandates/%d#offers-title"` to `const val BACK = "/mandates/%d#proposals-title"`, and update its KDoc: `reached from the mandate's *Offres reçues* thread` becomes `reached from the listing mandate's *Suivi des correspondances* cards`, and the back-link sentence's `the listing mandate's Offres reçues thread; anything else falls back to `/mandates/{id}#offers-title`` becomes `the listing mandate's *Suivi des correspondances*; anything else falls back to `/mandates/{id}#proposals-title``. Keep the labels (`OriginRules.OFFRES_RECUES` / `OriginRules.ACCUEIL`).

`OfferController.kt`: in `delete`, replace `val destination = origin?.url ?: "/mandates/${offer.mandateId}#offers-title"` with `val destination = origin?.url ?: BACK.format(offer.mandateId)`, and in its KDoc replace `/mandates/{mandateId}#offers-title` with `/mandates/{mandateId}#matches-title`.

- [ ] **Step 4: See them pass.**

Run Step 2's command. Expected: `BUILD SUCCESS`, the page-script tests included.

---

### Task 3: Verify the touched module

**Files:** the six main files, the standing prototype files and the six test files above.

- [ ] **Step 1:** Run:

```bash
python3 ~/.bir/kit/scripts/verify.py format partner-central
python3 ~/.bir/kit/scripts/verify.py compile partner-central
python3 ~/.bir/kit/scripts/verify.py full partner-central
```

Expected: ktlint applies cleanly, `test-compile` succeeds, and `verify` ends `All coverage checks have been met.` and `BUILD SUCCESS` (the page-script tests follow surefire).

- [ ] **Step 2:** Confirm the change stays inside the story:

```bash
git grep -n "#offers-title" -- modules/ndopify-partner-central/src/main docs/prototype/partner-central/v2/mandate.html docs/prototype/partner-central/v2/offer/received.html docs/prototype/partner-central/v2/assets/js/partner-central.js | grep -v "home-offers-title"
git grep -nE "receivedOfferSection|ReceivedOfferSectionView|ReceivedOfferRowView|mandate-offers-received|offer-row__answer" -- modules/ndopify-partner-central/src
git status --short
```

Expected: the first two commands print nothing; `git status` shows no `.bir/` record, no `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, `ARCHITECTURE.md` or `AGENTS.md` edit (the developer adds `MEMORY.md` only if this story taught a lesson with no other home).

- [ ] **Step 3: Commit.**

```bash
git add modules/ndopify-partner-central/src modules/ndopify-partner-central/src/main/assets/css/offers.css docs/prototype/partner-central/v2
git commit -m "fix(npc): drop the closed listing mandate's Offres reçues list"
```

## Acceptance

| Criterion | Proven by |
| --- | --- |
| AC1 | `MandateTemplateTest` `AC1 - a closed listing mandate has no Offres recues section and keeps its cards`; `MandateControllerTest` `AC1 - a closed listing mandate renders no received offers list and reads its offers on the cards` |
| AC2 | `MandateTemplateTest` `AC2 - a closed listing mandate's cards carry each Match's newest Offer and no matchless Offer`; `ReceivedOfferViewsTest` `AC2 - a match keeps its newest offer and ignores an Offer with no Match` |
| AC3 | `MandateTemplateTest` `AC3 - a closed listing mandate shows no list-only sentence and keeps the ended empty sentence`; `ReceivedOfferTemplateTest` `AC2 - a closed listing mandate renders the ended read-only copy in every offer state` (the closed Offer's own page keeps *Offre fermée*) |
| AC4 | `MandateTemplateTest` `AC4 - a failed received-offers read on a closed listing mandate shows the warning and no section` |
| AC5 | `ReceivedOfferControllerTest` `AC5 - a card origin and the default back link target the listing mandate's Suivi des correspondances` and `AC5 - an invalid received-offer origin falls back to the listing mandate's Suivi des correspondances`; `ReceivedOfferTemplateTest` `AC5 - the received offer page's default back link returns to the listing mandate's Suivi des correspondances` and `AC5 - an invalid received-offer origin renders the listing mandate's Suivi des correspondances` (card and home origins in `AC3 - the received-offer page's top back link returns to its origin`) |
| AC6 | `OfferControllerTest` `AC6 - deleting a draft offer returns to the search mandate's Suivi des correspondances` and the updated deletion-origin assertions |

## QA

```yaml
- ac: AC1
  type: covered
  title: A closed Listing mandate has no Offres reçues section and keeps its cards and main Offer
  note: MandateTemplateTest and MandateControllerTest render a CLOSED Listing mandate through the controller and assert no received-offers list, no #offers-title, the read-only Buyer cards carrying their Offer, the deal Offer line and no action; the page is server-rendered and no server, configuration or data flow changes, so TEST adds nothing.
- ac: AC2
  type: covered
  title: A closed Listing mandate's cards carry each Match's newest Offer and no action, never older or matchless Offers
  note: MandateTemplateTest renders a closed Listing mandate with an older Offer, a newer Offer of the same Match and an Offer with no Match and asserts only the newest Offer is linked on the card, with no action and no row for the others; ReceivedOfferViewsTest pins byMatch's newest-Offer and matchless filtering; the rendering is one module's logic.
- ac: AC3
  type: covered
  title: The list-only sentences leave with the list and the ended empty sentence stays
  note: MandateTemplateTest asserts the removed list's sentences no longer render and a closed Listing mandate with no accepted or refused Match shows Ce mandat s'est terminé sans proposition acceptée ou refusée.; ReceivedOfferTemplateTest pins the closed Offer's own page still saying Offre fermée with its reason; TEST adds nothing to rendered copy.
- ac: AC4
  type: covered
  title: A failed received-offers read leaves the cards without Offer lines and no section
  note: MandateTemplateTest renders a closed Listing mandate whose received-offers read fails and asserts the Suivi des correspondances warning, no Offer line on the cards and no separate section; the failed read is mocked at the client seam, so TEST adds nothing.
- ac: AC5
  type: covered
  title: The received-offer page's default back link returns to the listing mandate's Suivi des correspondances
  note: ReceivedOfferControllerTest and ReceivedOfferTemplateTest pin the default and invalid-origin back links to /mandates/{id}#proposals-title with the ← Offres reçues label, the home origin to /#home-offers-title with ← Accueil and the card origin kept; the redirect and label are one controller's logic.
- ac: AC6
  type: covered
  title: Deleting a draft Offer returns to the search mandate's Suivi des correspondances
  note: OfferControllerTest pins the default, failed and invalid-origin draft deletion redirect to /mandates/{id}#matches-title with the draft-deleted flash and the fail outcome, and a valid mandate origin kept; the redirect is one controller's logic.
```
