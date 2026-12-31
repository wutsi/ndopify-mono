# #959 One Offer page for every reader; the received-Offer URL redirects — implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#959](https://github.com/wutsi/ndopify-mono/issues/959) (Partner Central, `UI: yes`)
**Base:** 97cdd9a56d295aea899f1b322201d7f192d88f75
**Builds on:** none
**Prototype (approved):** [`.bir/stories/959/prototype/README.html`](prototype/README.html) — `prototype/offer/show.html`, `prototype/offer/received.html`, `prototype/index.html`, `prototype/assets/js/partner-central.js`, `prototype/README.md`; delta: one Offer page for every reader (Buyer's Agent, Listing's Agent, same Agent on both sides with its *Côté annonce* block, Admin read-only), the received-Offer URL reduced to a redirect to it, and every Offer link opening it with its return origin

**Stands on:** merged #516/#629/#779/#920/#924 (the Offer page, the received-Offer page and its gates, the resend and the mandate's main Offer), merged #936 (its `mandate.html` lease comment and README row), and the now-merged plans of its four former blockers: #958 (the closed Listing mandate lost its *Offres reçues* list; `fragments/mandate-offers-received.html`, `ReceivedOfferRowView`/`ReceivedOfferSectionView`, `ReceivedOfferViews.section`/`row`/`dateLine` and `.offer-row__answer` are gone; the received page's default back and `offer/show.html`'s listing-side default target `#proposals-title`, and `OfferController.delete` returns to `#matches-title`), #940 (`MandateContractRules.commission`/`roundCommission` and the standing prototype's `roundCommissionAmount`), #942 (`Mandate.earnedCommission`, `MandateViews`'s recorded Commission row and hint, the standing prototype's closed samples 322/324/325, `RECORDED_COMMISSIONS`, `recordedCommissionOf`, offers 8080–8082 and its README row) and #943 (its `README.md` row). Paths below are relative to the repository root.

**Goal:** `/offers/{id}` is the one Offer page for every reader — the Buyer's Agent (today's page and actions, never restricted by the listing mandate), the Listing's Agent (today's received-Offer wording and actions on the same page, keeping the listing-mandate gates), the same Agent on both sides (the Buyer's Agent's wording and actions plus the listing side's state/action in one *Côté annonce* block, *Transmettre au propriétaire* on this page) and an Admin (the Buyer's Agent's wording, no action) — with the reader's role resolved from ndopify-server's data; `GET /mandates/{id}/offers-received/{offerId}` redirects to it keeping a valid `back`; every Partner Central Offer link opens it with its return origin. The server's notification links stay unchanged (a later story).

**Architecture:** Partner Central only. `OfferController.show` resolves the reader from the Offer's search mandate and listing, routes the listing-only reader to the listing-side view (`ReceivedOfferViews.of`, kept) with `MandateRules.receivedOffersShown`/`ENDED` gates, and the Buyer's Agent / both sides / Admin to `OfferViews.of`, extended with an `OfferListingSideView` block for a same-Agent Offer. The listing-side transmit and resend actions post to `POST /offers/{id}/transmit` (new) and `POST /offers/{id}/resend-email` (existing, now serving both sides). `ReceivedOfferController` keeps only the redirect from the old URL; `templates/offer/received.html` is deleted and its body lives in `templates/offer/show.html` behind a role condition. Every Offer link in the mandate page, cards and home opens `/offers/{id}`. The approved prototype delta is folded into `docs/prototype/partner-central/v2/`. No server, DTO, sandbox, e-signature, web-core or web change.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain HTML/CSS/JS in the standing prototype; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`, jsoup; Maven.

**Spec:** the enriched body of story #959 (AC1–AC9, *Settled at grooming*, *Dependencies, risks and assumptions*, *Out of scope*) and the approved prototype `.bir/stories/959/prototype/`.

## File Structure

| File | Change |
| --- | --- |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferOutcomes.kt` | Add the listing-side transmission outcomes (`TRANSMITTED`, `TRANSMIT_CHANGED`, `TRANSMIT_ERROR`) with their sale/rental text, title and style |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt` | Add `OfferListingSideView`; replace `receivedOfferUrl` with `listingSide` |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt` | Build `listingSide` for a same-Agent Offer when the listing mandate allows it; drop `receivedOfferUrl` |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt` | `url` links `/offers/{offerId}` (with the listing mandate `#proposals-title` origin); KDoc |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt` | Role resolution on `/offers/{id}`; listing-side view and gates; `POST /offers/{id}/transmit`; back defaults per role; unavailable view; denied text |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferController.kt` | Reduced to the redirect from `/mandates/{id}/offers-received/{offerId}` to `/offers/{offerId}` |
| `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html` | The single page: role-routed body (Buyer's Agent / both / Admin, and the Listing's Agent's received body moved from `offer/received.html`), the *Côté annonce* block, denied/unavailable views, forms posting to `/offers/{id}/transmit` and `/offers/{id}/resend-email` |
| `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html` | Delete: the retired page has no template |
| `modules/ndopify-partner-central/src/main/assets/css/offers.css` | `[data-page="offer-received"] .field__hint` → `[data-received] .field__hint` (the listing-side body keeps its hint size on the single page) |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt` | `mainOffer` links `/offers/{id}` for both mandates (keep #940/#942's commission changes) |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt` | `offerBox` links `/offers/{id}` for both sides |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferViews.kt` | `receivedCard` links `/offers/{id}` with the home origin |
| `docs/prototype/partner-central/v2/` | Fold only #959's approved delta: `offer/show.html`, `offer/received.html` (redirect stub), `index.html`, `assets/js/partner-central.js`, `README.md` |
| Tests | `OfferOutcomesTest`, `OfferViewsTest`, `ReceivedOfferViewsTest`, `OfferControllerTest`, `OfferTemplateTest`, `OfferListingSideTemplateTest` (renamed from `ReceivedOfferTemplateTest`), `ReceivedOfferControllerTest`, `MandateViewsTest`, `MandateControllerTest`, `MandateTemplateTest`, `ListingViewsTest`, `ListingControllerTest`, `ListingTemplateTest`, `HomeOfferViewsTest`, `HomeTemplateTest` |

## Global Constraints

- **SOC-1, SOC-4, KISS-1, DRY-1, YAGNI-1.** One Offer page built from the existing two view builders (`OfferViews` for the Buyer's Agent, both sides and Admin; `ReceivedOfferViews` for the Listing's Agent); one transmit route, one resend route; reuse `OriginRules` and `OfferOutcomes`; add no endpoint, DTO field, configuration key, component, variant, token or CSS value beyond the outcome constants and the `data-received` hint selector.
- **DOC-2, DOC-3, DOC-4.** KDoc says what each page serves and why the gates are the listing side's alone; French UI copy stays the approved prototype's; English code, comments and docs; no `AGENTS.md`, `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, `ARCHITECTURE.md` or `MEMORY.md` edit.
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-8.** A failing test first; every criterion has an `AC<n>` test at its level: `OfferOutcomesTest`/`OfferViewsTest`/`ReceivedOfferViewsTest` (wordings and views), `OfferControllerTest` (role routing, model, redirects, transmit and resend), `OfferTemplateTest`/`OfferListingSideTemplateTest` (rendered HTML per role and state), `ReceivedOfferControllerTest` (the old URL's redirect), the link tests (`MandateViewsTest`, `ListingViewsTest`, `HomeOfferViewsTest` and the template tests).
- **WEB-1, WEB-2, WEB-3, WEB-5, A11Y-2, A11Y-3, DS-2, DS-3, DS-4, DS-5.** Every page works without JavaScript; actions are server-rendered POST forms with post-redirect-get flashes; the *Côté annonce* block reuses `.mandate-panel.offer-state`, `.offer-state__body` and `.mandate-panel__actions`; copy and amounts keep the tenant's formatter; no approved copy is reworded.
- **PRIV-19.** Fixtures stay synthetic.
- **Shared files.** `MandateViews.kt`, `docs/prototype/partner-central/v2/assets/js/partner-central.js` and `README.md` also carry #940/#942/#943's changes; keep every row, sample and helper they add; never revert their hunks. `OfferController.kt`, `ReceivedOfferController.kt`, `ReceivedOfferView.kt`, `ReceivedOfferViews.kt`, `OfferControllerTest`, `ReceivedOfferControllerTest`, `ReceivedOfferTemplateTest`, `ReceivedOfferViewsTest`, `assets/js/partner-central.js`, `docs/prototype/partner-central/v2/mandate.html` and `offer/received.html` carry #958's merged changes — plan against them; delete only what #958 left of the retired list and what this story retires.
- **Exact copy kept:** *Côté annonce*; *Transmettre au propriétaire* (sale: *Transmettre au vendeur*); *Renvoyer l'e-mail*; *Cette offre n'est pas disponible*; *Offre introuvable*; *Offre indisponible*; back labels « ← Mandat », « ← Accueil », « ← Offres reçues », « ← Suivi des correspondances »; the listing-side panels' French wording (sale: *vendeur* where the prototype's `ownerWord` says so).

**Landing order.** Tasks 1–5 change one another's callers and tests; between them a `-Pfast` run can stop at `test-compile` (Task 1 removes `OfferView.receivedOfferUrl` and changes `ReceivedOfferViews.url`) or on a template still referencing `offer.receivedOfferUrl` until Task 3 — land the tasks in order and let Task 7's `full` verify be the gate.

## Review Focus

- **The Listing's Agent's gates leaking onto the Buyer's Agent, or being dropped for the Listing's Agent.** `MandateRules.receivedOffersShown` (cancelled before approval → denied) and `MandateRules.ENDED` (closed/cancelled after approval → consult-only) apply only when `listingSide && !buyerSide`; the Buyer's Agent and a same-Agent reader are never denied or restricted by the listing mandate. Pinned by `AC2` and `AC4` tests.
- **A role from the URL.** The reader's role comes from the Offer's search mandate (`agentId`) and its listing (`agentId`); no query parameter or path selects it; the prototype's `?as=` is review-only. Pinned by `AC1` tests.
- **The same-Agent page keeping the detour.** No *Ouvrir l'offre reçue* link, no `/mandates/{id}/offers-received/{offerId}` link anywhere in Partner Central: *Transmettre au propriétaire* posts to `/offers/{id}/transmit` from the *Côté annonce* block. Pinned by `AC5` and `AC8` tests and the grep of Task 7.
- **A failed read reading as unknown.** 5xx / network on the Offer read shows the unavailable view (*Offre indisponible*), 404 the unknown one, 403 the denied one. Pinned by `AC4` tests.
- **An old link losing its origin.** `GET /mandates/{id}/offers-received/{offerId}` redirects to `/offers/{offerId}` keeping a valid `back` and dropping a foreign one. Pinned by `AC7` tests.
- **The prototype fold reverting a blocker's delta.** Folding whole `partner-central.js` or `README.md` from the story prototype would drop #940's `roundCommissionAmount`, #942's closed samples and `recordedCommissionOf` and #943's row; apply only #959's hunks and check the markers listed in Task 6.
- **The listing-side body left on the old page styles/links.** Its forms post to `/offers/{id}/transmit` and `/offers/{id}/resend-email`; its `.field__hint` style is kept through `data-received`; `offer/received.html` is deleted.

---

### Task 1: The view models and outcome wording

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferOutcomes.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt`
- Test: `.../test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferOutcomesTest.kt`, `OfferViewsTest.kt`, `ReceivedOfferViewsTest.kt`

**Interfaces:**
- Consumes: `OfferRules.fellThrough`, `OfferRules.ended`, `OriginRules.withBack`/`mandate` (unchanged).
- Produces: `OfferOutcomes.TRANSMITTED` (`"transmitted"`), `TRANSMIT_CHANGED` (`"transmit-changed"`), `TRANSMIT_ERROR` (`"transmit-error"`), with `text(outcome, sale)`, `title(outcome)`, `style(outcome)`; `OfferListingSideView(heading, body, action, actionLabel, linkLabel, linkUrl)`; `OfferViews.LISTING_SIDE_HEADING = "Côté annonce"`; `OfferViews.of(..., listingSideActive: Boolean = false)` and `OfferView.listingSide`; `ReceivedOfferViews.url(listingMandateId, offerId)` builds `/offers/{offerId}?back=/mandates/{listingMandateId}%23proposals-title`.

- [ ] **Step 1: Write the failing tests.**

In `OfferOutcomesTest`, add:

```kotlin
    @Test
    fun `TRANSMITTED - the listing's Agent's transmission wording follows the listing type`() {
        assertEquals("Offre transmise à votre propriétaire.", OfferOutcomes.text(OfferOutcomes.TRANSMITTED))
        assertEquals("Offre transmise à votre vendeur.", OfferOutcomes.text(OfferOutcomes.TRANSMITTED, sale = true))
        assertNull(OfferOutcomes.title(OfferOutcomes.TRANSMITTED))
        assertEquals("success", OfferOutcomes.style(OfferOutcomes.TRANSMITTED))
    }

    @Test
    fun `TRANSMIT_CHANGED and TRANSMIT_ERROR - the transmission outcome flashes`() {
        assertEquals(
            "Cette offre a changé entre-temps : vérifiez-la avant de recommencer.",
            OfferOutcomes.text(OfferOutcomes.TRANSMIT_CHANGED),
        )
        assertEquals("Offre non transmise", OfferOutcomes.title(OfferOutcomes.TRANSMIT_CHANGED))
        assertEquals("warning", OfferOutcomes.style(OfferOutcomes.TRANSMIT_CHANGED))
        assertEquals(
            "Action impossible pour le moment. Réessayez dans quelques instants.",
            OfferOutcomes.text(OfferOutcomes.TRANSMIT_ERROR),
        )
        assertEquals("Transmission impossible", OfferOutcomes.title(OfferOutcomes.TRANSMIT_ERROR))
        assertEquals("error", OfferOutcomes.style(OfferOutcomes.TRANSMIT_ERROR))
    }
```

In `OfferViewsTest`, replace the `receivedOfferUrl` tests: drop `assertNull(view.receivedOfferUrl)` from `a buyer-signed offer on A's side is forwardable` and `a buyer-signed offer on the own inventory is still forwardable` (assert `assertNull(view.listingSide)` there instead), add `listingSideActive: Boolean = false` to the `handoff` helper and pass it to `OfferViews.of` as `listingSideActive = listingSideActive`, and replace `a with-agent offer on the own inventory links the listing mandate's received page` and `a with-agent offer on another agent's listing has no received link` with:

```kotlin
    @Test
    fun `AC5 - a same-Agent offer carries the listing side's transmit action on the page`() {
        val view = handoff(withAgentOffer, listingAgent = true, listingSideActive = true)

        val side = view.listingSide!!
        assertEquals("Côté annonce", side.heading)
        assertEquals("transmit", side.action)
        assertEquals("Transmettre au propriétaire", side.actionLabel)
        assertTrue(side.body.contains("Sandrine Eboa"))
        assertTrue(side.body.contains("transmettez-la à votre propriétaire"))
        assertNull(view.forwardBlocked)
        assertFalse(view.forwardable)
    }

    @Test
    fun `AC5 - a same-Agent sale says vendeur and an awaiting offer offers the resend`() {
        val sale = OfferViews.of(
            SALE_OFFER.copy(status = OfferStatus.WITH_AGENT, signatures = listOf(OfferFixtures.SIGNATURE)),
            SALE,
            LOCATIONS,
            "Patrice Owona",
            FORMATTER,
            actor = true,
            now = NOW,
            listingAgent = true,
            listingSideActive = true,
        )

        assertEquals("transmit", sale.listingSide?.action)
        assertEquals("Transmettre au vendeur", sale.listingSide?.actionLabel)

        val awaiting = handoff(withOwnerOffer, listingAgent = true, listingSideActive = true)
        assertEquals("resend", awaiting.listingSide?.action)
        assertEquals("Renvoyer l'e-mail", awaiting.listingSide?.actionLabel)
        assertEquals("La réponse de votre propriétaire est attendue.", awaiting.listingSide?.body)
    }

    @Test
    fun `AC5 - the listing side's block is absent unless the reader holds both sides and the listing mandate allows it`() {
        val both = handoff(ownerApprovedOffer, listingAgent = true, listingSideActive = true)
        assertEquals("/listings/3012", both.listingSide?.linkUrl)
        assertEquals("Voir l'annonce sous offre", both.listingSide?.linkLabel)
        assertNull(both.listingSide?.action)
        val inactive = handoff(withAgentOffer, listingAgent = true, listingSideActive = false)
        assertNull(inactive.listingSide)
        val buyerOnly = handoff(withAgentOffer, listingAgent = false, listingSideActive = true)
        assertNull(buyerOnly.listingSide)
    }
```

In `ReceivedOfferViewsTest`, `byMatch` pins the card's href in two tests — `the card carries the offer's number, price, date and B's badge` and `AC3 - a received-offer card returns to its listing mandate` — both on `summary(...)`'s default Offer 8010 with listing mandate 203: update both expected hrefs to `/offers/8010?back=/mandates/203%23proposals-title`, and add:

```kotlin
    @Test
    fun `AC8 - a listing card links the one Offer page with the listing mandate origin`() {
        val cards = ReceivedOfferViews.byMatch(listOf(summary(OfferStatus.WITH_AGENT)), 203, FORMATTER)

        assertEquals("/offers/8010?back=/mandates/203%23proposals-title", cards.values.single().href)
    }
```

- [ ] **Step 2: See them fail.**

```bash
mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='OfferOutcomesTest,OfferViewsTest,ReceivedOfferViewsTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: the new outcome tests fail to compile (`TRANSMITTED`, `TRANSMIT_CHANGED`, `TRANSMIT_ERROR` unknown), `OfferViewsTest` fails on `listingSide`/`listingSideActive` and `ReceivedOfferViewsTest` on the old `/mandates/203/offers-received/...` href.

- [ ] **Step 3: Implement the views and outcomes.**

`OfferOutcomes.kt` companion constants, after `RATE_LIMITED`:

```kotlin
    /** #959: the listing's Agent transmitted the Offer to the Owner (sale and rental wording). */
    const val TRANSMITTED = "transmitted"

    /** #959: the transmission was refused because the Offer moved on. */
    const val TRANSMIT_CHANGED = "transmit-changed"

    /** #959: the transmission failed. */
    const val TRANSMIT_ERROR = "transmit-error"
```

in `text(outcome, sale)` after `RATE_LIMITED`:

```kotlin
        TRANSMITTED -> if (sale) "Offre transmise à votre vendeur." else "Offre transmise à votre propriétaire."
        TRANSMIT_CHANGED -> "Cette offre a changé entre-temps : vérifiez-la avant de recommencer."
        TRANSMIT_ERROR -> "Action impossible pour le moment. Réessayez dans quelques instants."
```

in `title(outcome)` after `CLOSE_NOT_ACCEPTED, CLOSE_NOT_UNDER_OFFER`:

```kotlin
        TRANSMIT_CHANGED -> "Offre non transmise"
        TRANSMIT_ERROR -> "Transmission impossible"
```

in `style(outcome)`:

```kotlin
        CHANGED, SEND_CHANGED, ALREADY_SENT, RATE_LIMITED,
        CLOSE_CHANGED, CLOSE_NOT_ACCEPTED, CLOSE_NOT_UNDER_OFFER, TRANSMIT_CHANGED -> "warning"
        ERROR, TRANSMIT_ERROR -> "error"
```

`OfferView.kt`: replace the `receivedOfferUrl` field with

```kotlin
    /** #959: the listing side's block on a same-Agent offer; null on any other offer. */
    val listingSide: OfferListingSideView? = null,
```

and add after `OfferView`:

```kotlin
/**
 * The listing side's block on a same-Agent offer (#959): the Buyer's Agent keeps the page; what the listing's Agent
 * would read or do sits in this labelled block while the listing mandate allows it. [action] is `"transmit"` while
 * the offer is with the listing's agent, `"resend"` while it awaits the Owner, or null; [linkLabel] and [linkUrl]
 * link the listing once the Owner accepted, under offer.
 */
data class OfferListingSideView(
    val heading: String,
    val body: String,
    val action: String? = null,
    val actionLabel: String? = null,
    val linkLabel: String? = null,
    val linkUrl: String? = null,
)
```

`OfferViews.kt`: add `listingSideActive: Boolean = false` after `agentId: Long = -1` in `of(...)`; replace the `receivedOfferUrl = ...` line with

```kotlin
            listingSide = listingSide(offer, sale, customerName, active = actor && listingAgent && listingSideActive),
```

replace the private `receivedOfferUrl(...)` function with:

```kotlin
    /**
     * The listing side's block on a same-Agent offer (#959): the listing's Agent's next step or answer, on the
     * Buyer's Agent's page, only while the listing mandate is active ([active]). The buyer is named as the page names
     * it ([buyerName]); the owner's word follows the listing type (*vendeur* on a sale, *propriétaire* on a rental).
     */
    private fun listingSide(
        offer: Offer,
        sale: Boolean,
        buyerName: String?,
        active: Boolean,
    ): OfferListingSideView? {
        if (!active) return null
        val owner = if (sale) "vendeur" else "propriétaire"
        val fallThrough = OfferRules.fellThrough(offer.status, offer.closedAt, offer.closeReason)
        return when {
            offer.status == OfferStatus.WITH_AGENT -> OfferListingSideView(
                heading = LISTING_SIDE_HEADING,
                body = "L'envoi automatique au propriétaire n'a pas eu lieu. L'acheteur " +
                    (buyerName ?: offer.customerName.trim()) +
                    " a signé l'offre : transmettez-la à votre $owner, qui répond depuis le lien reçu par e-mail.",
                action = "transmit",
                actionLabel = "Transmettre au $owner",
            )
            offer.status == OfferStatus.WITH_OWNER -> OfferListingSideView(
                heading = LISTING_SIDE_HEADING,
                body = "La réponse de votre $owner est attendue.",
                action = "resend",
                actionLabel = "Renvoyer l'e-mail",
            )
            offer.status == OfferStatus.OWNER_APPROVED && offer.closedAt == null && !fallThrough ->
                OfferListingSideView(
                    heading = LISTING_SIDE_HEADING,
                    body = "L'annonce reste visible et visitable sous offre, sans accepter d'offres.",
                    linkLabel = "Voir l'annonce sous offre",
                    linkUrl = "/listings/${offer.listingId}",
                )
            else -> null
        }
    }

    /** #959: the heading of the listing side's block on a same-Agent offer (the approved prototype's copy). */
    const val LISTING_SIDE_HEADING = "Côté annonce"
```

`ReceivedOfferViews.kt`: change `byMatch`'s `href = url(listingMandateId, offer.id, "proposals-title")` to `href = url(listingMandateId, offer.id)` and the private helper to

```kotlin
    private fun url(listingMandateId: Long, offerId: Long): String =
        OriginRules.withBack(
            "/offers/$offerId",
            OriginRules.mandate(listingMandateId, "proposals-title"),
        )
```

Update the object's KDoc (the page is the Listing's Agent's read of the one Offer page; cards link `/offers/{id}` with the listing mandate origin).

- [ ] **Step 4: See them pass.**

Run Step 2's command. Expected: `BUILD SUCCESS`.

---

### Task 2: One Offer page in `OfferController`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferControllerTest.kt`

**Interfaces:**
- Consumes: `MandateRules.receivedOffersShown`, `MandateRules.ENDED`, `ReceivedOfferViews.of`, `OfferViews.of(..., listingSideActive)`, `OfferOutcomes.TRANSMITTED/TRANSMIT_CHANGED/TRANSMIT_ERROR`, `OriginRules`.
- Produces: `GET /offers/{id}` routed by role; `POST /offers/{id}/transmit` (listing's Agent transmits; outcomes `transmitted`, `transmit-changed`, `transmit-error`; 403/404 back with no flash); `POST /offers/{id}/resend-email` serving both sides; model attributes `offer` (Buyer's Agent/both/Admin) or `received` (Listing's Agent only), `deniedText`, `unavailable`, `back`, `backLabel`, `pageQuery`, `backQuery`, `outcomeTitle`, `outcomeText`, `outcomeStyle`, `offerVersion`.

- [ ] **Step 1: Write the failing tests.**

In `OfferControllerTest`, the shared fixtures make `OfferFixtures.RENTAL.agentId = 20` and `MatchFixtures.MANDATE.agentId = 20` — the signed-in Agent is both sides. Make the default listing another Agent's so the existing Buyer's Agent tests stay A-only: in `setUp` add after `doReturn(OfferFixtures.RENTAL).whenever(listingClient).get(3012)`:

```kotlin
        doReturn(OfferFixtures.RENTAL.copy(agentId = OfferFixtures.OTHER_AGENT.id))
            .whenever(listingClient).get(3012)
```

Then update what that default changes: `form is opened from the accepted match` and `edit prefills and the property is read-only` assert the listing read in the model — expect `OfferFixtures.RENTAL.copy(agentId = OfferFixtures.OTHER_AGENT.id)` there (or stub `OfferFixtures.RENTAL` in them); the tests that stub `listingClient.get(3012)` with their own listing need no change. `show - a server failure is the unknown view` becomes `show - a server failure is the unavailable view` and expects `unavailable` instead of `unknown`. The tests of `delete`'s default redirect and `#958`'s `#matches-title` stay as #958 left them. Add the `kotlin.test.assertNotNull` and `com.wutsi.ndopify.offer.dto.OfferStatus` imports, then add to `OfferControllerTest`:

```kotlin
    private val ownListing = OfferFixtures.RENTAL.copy(agentId = AGENT.id)
    private val otherMandate = MatchFixtures.MANDATE.copy(agentId = 30)
    private val listingMandate = MatchFixtures.MANDATE.copy(
        id = 301,
        agentId = 30,
        mandateType = MandateType.LISTING,
        status = MandateStatus.APPROVED,
    )

    @Test
    fun `AC1 - the reader's role comes from the Offer's mandates and listing, never the URL`() {
        val asBuyer = mvc.perform(get("/offers/8002")).andReturn()
        assertNotNull(model(asBuyer)["offer"])
        assertNull(model(asBuyer)["received"])
        assertNull((model(asBuyer)["offer"] as OfferView).listingSide)
        // A role-looking query parameter opens no other role's view.
        val withRoleParam = mvc.perform(get("/offers/8002").param("as", "listing")).andReturn()
        assertNotNull(model(withRoleParam)["offer"])
        assertNull(model(withRoleParam)["received"])

        doReturn(ownListing).whenever(listingClient).get(3012)
        doReturn(listingMandate).whenever(mandateClient).get(301)
        doReturn(OfferFixtures.RENTAL_OFFER.copy(status = OfferStatus.WITH_AGENT, mandateId = 204))
            .whenever(offerClient).get(8002)
        val both = mvc.perform(get("/offers/8002")).andReturn()
        assertNotNull(model(both)["offer"])
        assertNull(model(both)["received"])
        assertNotNull((model(both)["offer"] as OfferView).listingSide)
    }

    @Test
    fun `AC3 - the Listing's Agent reads the received Offer on the Offer page with its own default back`() {
        doReturn(otherMandate).whenever(mandateClient).get(204)
        doReturn(ownListing).whenever(listingClient).get(3012)
        doReturn(listingMandate).whenever(mandateClient).get(301)
        doReturn(OfferFixtures.RENTAL_OFFER.copy(status = OfferStatus.WITH_AGENT, mandateId = 204))
            .whenever(offerClient).get(8002)

        val result = mvc.perform(get("/offers/8002")).andReturn()

        val received = model(result)["received"] as ReceivedOfferView
        assertNull(model(result)["offer"])
        assertEquals("/mandates/301#proposals-title", model(result)["back"])
        assertEquals("← Offres reçues", model(result)["backLabel"])
        assertTrue(received.transmittable)
    }

    @Test
    fun `AC4 - the Listing's Agent keeps the listing mandate gates`() {
        doReturn(otherMandate).whenever(mandateClient).get(204)
        doReturn(ownListing).whenever(listingClient).get(3012)
        doReturn(OfferFixtures.RENTAL_OFFER.copy(status = OfferStatus.WITH_AGENT, mandateId = 204))
            .whenever(offerClient).get(8002)
        doReturn(listingMandate.copy(status = MandateStatus.CANCELLED, approvedAt = null))
            .whenever(mandateClient).get(301)
        val denied = mvc.perform(get("/offers/8002")).andReturn()
        assertEquals(true, model(denied)["denied"])
        assertEquals(
            "Elle concerne une autre annonce, ou l'agent de l'acheteur ne vous l'a pas encore transmise.",
            model(denied)["deniedText"],
        )

        doReturn(listingMandate.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(301)
        val ended = mvc.perform(get("/offers/8002")).andReturn()
        val received = model(ended)["received"] as ReceivedOfferView
        assertTrue(received.readOnly)
        assertTrue(!received.transmittable)
    }

    @Test
    fun `AC5 - the same Agent on both sides transmits from the Offer page and defaults to the search mandate`() {
        doReturn(ownListing).whenever(listingClient).get(3012)
        doReturn(listingMandate).whenever(mandateClient).get(301)
        val offer = OfferFixtures.RENTAL_OFFER.copy(status = OfferStatus.WITH_AGENT, mandateId = 204)
        doReturn(offer).whenever(offerClient).get(8002)

        val page = mvc.perform(get("/offers/8002")).andReturn()
        val view = model(page)["offer"] as OfferView
        assertEquals("Côté annonce", view.listingSide?.heading)
        assertEquals("transmit", view.listingSide?.action)
        assertEquals("← Suivi des correspondances", model(page)["backLabel"])

        val sent = mvc.perform(post("/offers/8002/transmit").param("version", "1")).andReturn()
        verify(offerClient).transmit(8002L, 1L)
        assertEquals("redirect:/offers/8002?outcome=transmitted", sent.modelAndView?.viewName)
    }

    @Test
    fun `AC6 - an Admin reads the Buyer's Agent's page and takes no action`() {
        doReturn(AGENT.copy(id = 99)).whenever(currentAgent).get()

        val result = mvc.perform(get("/offers/8002")).andReturn()

        val view = model(result)["offer"] as OfferView
        assertFalse(view.editable)
        assertFalse(view.sendable)
        assertFalse(view.closeable)
        assertNull(view.listingSide)
        assertNull(model(result)["received"])
    }

    @Test
    fun `AC7 - a transmit refused or failed comes back with its listing-side flash`() {
        doReturn(ownListing).whenever(listingClient).get(3012)
        doReturn(listingMandate).whenever(mandateClient).get(301)
        doThrow(conflict(ErrorCode.OFFER_NOT_WITH_AGENT)).whenever(offerClient).transmit(8002L, 1L)

        val result = mvc.perform(post("/offers/8002/transmit").param("version", "1")).andReturn()

        assertEquals("redirect:/offers/8002?outcome=transmit-changed", result.modelAndView?.viewName)
    }
```

- [ ] **Step 2: See them fail.**

```bash
mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='OfferControllerTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: the new tests fail (no `/offers/{id}` listing-side route, no `listingSide`, no `/offers/{id}/transmit`), and the failed-read test expects `unavailable` while the controller returns `unknown`.

- [ ] **Step 3: Implement the role routing.**

In `OfferController.kt`: add the imports `com.wutsi.ndopify.npc.ui.mandate.MandateRules`; add in the companion:

```kotlin
        private const val DENIED_OFFER = "Elle concerne le mandat d'un autre agent."
        private const val DENIED_RECEIVED =
            "Elle concerne une autre annonce, ou l'agent de l'acheteur ne vous l'a pas encore transmise."
```

In `showPage`, replace the offer read, role resolution and model block with:

```kotlin
        val offer =
            try {
                offerClient.get(id.toLongOrNull() ?: -1)
            } catch (ex: HttpClientErrorException) {
                LOGGER.warn("Offer $id not read: ${ex.statusCode}")
                return when (ex.statusCode.value()) {
                    403 -> denied(model)
                    404 -> unknown(model)
                    else -> unavailable(model)
                }
            } catch (ex: RestClientException) {
                LOGGER.warn("Offer $id not read: ${ex.message}")
                return unavailable(model)
            }

        val formatter = formatter()
        val mandate = loadMandate(offer.mandateId)
        val listing = loadListing(offer.listingId)
        // #959: the search mandate's agent acts as the Buyer's Agent, the listing's agent as the Listing's Agent;
        // an admin (or anyone else ndopify-server lets read) only reads. Both roles come from the server's data,
        // never from the URL.
        val buyerSide = mandate?.agentId != null && mandate.agentId == agent.id
        val listingSide = listing?.agentId != null && listing.agentId == agent.id
        val listingMandate = listing?.mandateId?.takeIf { it > 0 }?.let { loadMandate(it) }
        if (listingSide && !buyerSide) {
            return showListingSide(agent, offer, listing, listingMandate, outcome, back, model)
        }

        val customerName = offer.customerName.trim().ifEmpty { null } ?: customerName(mandate)
        val now = Date.from(clock.instant())
        // The automatic hand-off to the owner failed: the page names the check the server refused, in the server's
        // order. Only the fallback's page reads the listing mandate.
        val forwardBlocked = if (offer.status == OfferStatus.BUYER_SIGNED && buyerSide) {
            OfferRules.forwardBlocked(mandate?.status, listingMandate?.status, listing?.status)
        } else {
            null
        }
```

then `agentView` stays as it is, and replace the `OfferViews.of(...)` call's role arguments and the back label:

```kotlin
        val listingSideActive = listingMandate != null &&
            MandateRules.receivedOffersShown(listingMandate) &&
            listingMandate.status !in MandateRules.ENDED
        val page = OfferViews.of(
            offer,
            listing,
            locations(listing),
            customerName,
            formatter,
            buyerSide,
            now,
            listingAgent = listingSide,
            searchActive = mandate?.status == MandateStatus.APPROVED,
            searchUnderOffer = mandate?.status == MandateStatus.UNDER_OFFER,
            forwardBlocked = forwardBlocked,
            sellerAgent = agentView(offer.sellerAgentId),
            buyerAgent = agentView(offer.buyerAgentId),
            agentId = agent.id,
            listingSideActive = listingSideActive,
        )
```

```kotlin
        val backLabel = when {
            origin?.kind == OriginRules.Kind.HOME -> OriginRules.ACCUEIL
            origin == null && buyerSide && listingSide -> BACK_LABEL
            else -> OriginRules.MANDAT
        }
```

```kotlin
        if (sendable || forwarding || closing || declaring || view.listingSide?.action == "transmit") {
            model.addAttribute("offerVersion", offer.version)
        }
```

Add the listing-side read and the transmit route after `showPage`:

```kotlin
    /**
     * #959: the Listing's Agent's read of the Offer — the received-Offer page's wording and actions on
     * `/offers/{id}`, with the listing mandate's gates: an Offer whose listing mandate shows no received offers
     * ([MandateRules.receivedOffersShown]) is denied, an ended one (`CLOSED` or `CANCELLED`) is consult-only
     * (#779). When the listing cannot be read its mandate is unknown: the page renders as on an active mandate and
     * ndopify-server's own read gate still applies.
     */
    private fun showListingSide(
        agent: Agent,
        offer: Offer,
        listing: Listing?,
        listingMandate: Mandate?,
        outcome: String?,
        back: String?,
        model: Model,
    ): String {
        if (listingMandate != null && !MandateRules.receivedOffersShown(listingMandate)) {
            return denied(model, received = true)
        }
        val readOnly = listingMandate != null && listingMandate.status in MandateRules.ENDED
        val listingMandateId = listingMandate?.id
        val profileBack = listingMandateId?.let { OriginRules.mandate(it, "proposals-title") }
            ?: OriginRules.HOME_OFFERS

        // #629: the parties' agents, read for the rows the listing's agent doesn't take himself; a failed secondary
        // read leaves the row to read "un autre agent" and the page renders.
        fun agentView(id: Long) =
            if (id > 0 && id != agent.id) {
                lookup("agent $id") { agentClient.get(id) }?.let {
                    AgentCardViews.of(it, profileBack)
                }
            } else {
                null
            }
        val view = ReceivedOfferViews.of(
            offer,
            listing,
            locations(listing),
            formatter(),
            true,
            sellerAgent = agentView(offer.sellerAgentId),
            buyerAgent = agentView(offer.buyerAgentId),
            agentId = agent.id,
            readOnly = readOnly,
        )
        val origin = OriginRules.of(back)
        val backUrl = origin?.url
            ?: listingMandateId?.let { OriginRules.mandate(it, "proposals-title") }
            ?: OriginRules.HOME_OFFERS
        val backLabel = if (origin == null && listingMandateId == null || origin?.kind == OriginRules.Kind.HOME) {
            OriginRules.ACCUEIL
        } else {
            OriginRules.OFFRES_RECUES
        }
        model.addAttribute("pageTitle", "Offre n° ${offer.number} — Ndopify Partner Central")
        model.addAttribute("received", view)
        model.addAttribute("back", backUrl)
        model.addAttribute("backLabel", backLabel)
        model.addAttribute("pageQuery", OriginRules.suffix(origin?.url, '?'))
        model.addAttribute("backQuery", OriginRules.suffix(origin?.url, '&'))
        model.addAttribute("outcomeTitle", outcome?.let { OfferOutcomes.title(it) })
        model.addAttribute("outcomeText", outcome?.let { OfferOutcomes.text(it, sale = view.sale) })
        model.addAttribute("outcomeStyle", outcome?.let { OfferOutcomes.style(it) } ?: "success")
        model.addAttribute("offerVersion", offer.version)
        return VIEW_SHOW
    }

    /**
     * #959: the listing's Agent transmits the Offer to the Owner (moved from the received-Offer page): `transmitted`
     * on success, `transmit-changed` on a 409 (the Offer moved on or a mandate is not approved), `transmit-error` on
     * a failure; a 403 / 404 goes back to the page with no flash.
     */
    @PostMapping("/offers/{id}/transmit")
    fun transmit(
        @PathVariable id: String,
        @RequestParam(required = false) version: String?,
        @RequestParam(required = false) back: String?,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val offerId = id.toLongOrNull() ?: return "redirect:/"
        return try {
            offerClient.transmit(offerId, version?.trim()?.toLongOrNull() ?: -1)
            offerUrl(offerId, OfferOutcomes.TRANSMITTED, back)
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offerId not transmitted: ${ex.statusCode} ${errorCode(ex)}")
            when {
                ex.statusCode.value() in setOf(403, 404) -> offerUrl(offerId, null, back)
                ex.statusCode.value() == 409 -> offerUrl(offerId, OfferOutcomes.TRANSMIT_CHANGED, back)
                else -> offerUrl(offerId, OfferOutcomes.TRANSMIT_ERROR, back)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offerId not transmitted", ex)
            offerUrl(offerId, OfferOutcomes.TRANSMIT_ERROR, back)
        }
    }
```

and replace `denied`/add `unavailable`:

```kotlin
    private fun denied(model: Model, received: Boolean = false): String {
        model.addAttribute("pageTitle", "Offre non disponible — Ndopify Partner Central")
        model.addAttribute("denied", true)
        model.addAttribute("deniedText", if (received) DENIED_RECEIVED else DENIED_OFFER)
        return VIEW_SHOW
    }

    private fun unavailable(model: Model): String {
        model.addAttribute("pageTitle", "Offre indisponible — Ndopify Partner Central")
        model.addAttribute("unavailable", true)
        return VIEW_SHOW
    }
```

Update the class KDoc: `GET /offers/{id}` is the Offer's page for the Buyer's Agent, the Listing's Agent, a same-Agent reader and an Admin (#959); its actions are the side's; the old received-Offer URL redirects here (`ReceivedOfferController`).

- [ ] **Step 4: See them pass.**

Run Step 2's command. Expected: `BUILD SUCCESS` (the template is still the old one, so the template tests are Task 3's; `OfferControllerTest` asserts the model only).

---

### Task 3: The merged template `offer/show.html`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html`
- Delete: `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/offers.css`
- Test: `.../test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`, `.../test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferListingSideTemplateTest.kt` (renamed from `ReceivedOfferTemplateTest.kt`)

**Interfaces:**
- Consumes: `offer` (`OfferView`, with `listingSide`), `received` (`ReceivedOfferView`), `denied`/`deniedText`, `unknown`, `unavailable`, `outcomeTitle/Text/Style`, `back`, `backLabel`, `pageQuery`, `backQuery`, `offerVersion`.
- Produces: one rendered page at `GET /offers/{id}`: the Buyer's Agent's body (also Admin, plus the *Côté annonce* block for a same-Agent Offer), or the Listing's Agent's body (`data-received`), with forms posting to `/offers/{id}/transmit` and `/offers/{id}/resend-email`.

- [ ] **Step 1: Write the failing tests.**

In `OfferTemplateTest`'s `setUp`, as in Task 2, default the listing to another Agent's (`OfferFixtures.RENTAL.copy(agentId = OfferFixtures.OTHER_AGENT.id)`). Update what that default changes on the tests that pinned the own-inventory *Ouvrir l'offre reçue* link: delete `the own-inventory with-agent panel opens the received offer` (the AC5 test below covers a same-Agent with-agent Offer), and in `AC5 - the offer page's confirmations, links and forms keep the origin` make the last block an own listing (`doReturn(OfferFixtures.RENTAL.copy(agentId = AGENT.id))` for 3012 and the listing mandate 301 APPROVED) and assert the *Côté annonce* block's transmit form there — `received.selectFirst("[data-offer-listing-side] form[action*=transmit]")?.attr("action")` is `/offers/8002/transmit?$query`. Add:

```kotlin
    @Test
    fun `AC5 - the same Agent on both sides gets the Cote annonce block and posts the transmit from this page`() {
        doReturn(OfferFixtures.RENTAL.copy(agentId = AGENT.id)).whenever(listingClient).get(3012)
        doReturn(
            MatchFixtures.MANDATE.copy(
                id = 301,
                agentId = 30,
                mandateType = MandateType.LISTING,
                status = MandateStatus.APPROVED,
            ),
        ).whenever(mandateClient).get(301)
        doReturn(OfferFixtures.RENTAL_OFFER.copy(status = OfferStatus.WITH_AGENT, mandateId = 204))
            .whenever(offerClient).get(8002)

        val page = render(get("/offers/8002"))

        val block = page.selectFirst("[data-offer-listing-side]")!!
        assertEquals("Côté annonce", block.selectFirst("h2")?.text())
        val form = block.selectFirst("form[action*=transmit]")!!
        assertEquals("/offers/8002/transmit", form.attr("action"))
        assertEquals("Transmettre au propriétaire", form.selectFirst("button")?.text())
        assertEquals("← Suivi des correspondances", page.selectFirst("[data-back-link]")?.text())
        assertNull(page.selectFirst("[data-offer-received]"))
        assertFalse(page.text().contains("Ouvrir l'offre reçue"))
    }

    @Test
    fun `AC4 - the same Agent's Cote annonce block is absent when the listing mandate is ended`() {
        doReturn(OfferFixtures.RENTAL.copy(agentId = AGENT.id)).whenever(listingClient).get(3012)
        doReturn(
            MatchFixtures.MANDATE.copy(
                id = 301,
                agentId = 30,
                mandateType = MandateType.LISTING,
                status = MandateStatus.CLOSED,
            ),
        ).whenever(mandateClient).get(301)
        doReturn(OfferFixtures.RENTAL_OFFER.copy(status = OfferStatus.WITH_AGENT, mandateId = 204))
            .whenever(offerClient).get(8002)

        val page = render(get("/offers/8002"))

        assertNull(page.selectFirst("[data-offer-listing-side]"))
        assertNotNull(page.selectFirst("[data-offer-panel]"))
        assertNotNull(page.selectFirst("[data-offer-danger]"))
    }

    @Test
    fun `AC6 - an Admin reads the Buyer's Agent's wording with no action`() {
        doReturn(mandate.copy(agentId = 99)).whenever(mandateClient).get(204)

        val page = render(get("/offers/8002"))

        assertNull(page.selectFirst("form[action*=delete]"))
        assertNull(page.selectFirst("form[action*=send]"))
        assertNull(page.selectFirst("[data-offer-listing-side]"))
        assertEquals("← Mandat", page.selectFirst("[data-back-link]")?.text())
    }

    @Test
    fun `AC4 - a failed Offer read shows the unavailable view`() {
        doThrow(ResourceAccessException("down")).whenever(offerClient).get(8002)

        val page = render(get("/offers/8002"))

        assertEquals("Offre indisponible", page.selectFirst("h1")?.text())
        assertNotNull(page.selectFirst("[data-offer-unavailable]"))
    }
```

Rename `ReceivedOfferTemplateTest.kt` to `OfferListingSideTemplateTest.kt` (class and KDoc: "Renders `templates/offer/show.html` for the Listing's Agent through [OfferController] with a real Thymeleaf engine"), change its `MockMvc` setup to `OfferController` (same mocked clients, plus `matchClient`, `documentClient`, `customerClient`, `clock = Clock.fixed(OfferFixtures.NOW.toInstant(), ZoneOffset.UTC)`, `buyerTtlDays = 7`) with `OfferFixtures.RENTAL.copy(agentId = AGENT.id)` for the listing and the listing mandate (`MatchFixtures.MANDATE.copy(id = 301, agentId = 30, mandateType = MandateType.LISTING, status = ...)`, `mandateClient.get(301)` returning it, and no search mandate for the Offer's 204) mocked; change every page URL from `/mandates/<id>/offers-received/<offerId>` to `/offers/<offerId>` (its `withAgent` fixture is Offer 8002) and the transmit and resend form actions to `/offers/8002/transmit` and `/offers/8002/resend-email`; delete the cases for the retired URL's own views (another mandate's Offer via the URL; `an admin or observer reads both states without any action` — a non-listing reader now reads the Buyer's Agent's page, covered by AC6 in `OfferControllerTest` and `OfferTemplateTest`; and the old page's own `[data-received-denied]` / `[data-received-unknown]` / `[data-received-unavailable]` assertions — the shared views are `[data-offer-denied]` / `[data-offer-unknown]` / `[data-offer-unavailable]`, covered by AC4 in `OfferTemplateTest`) and keep the listing-side state cases. Add:

```kotlin
    @Test
    fun `AC3 - the Listing's Agent's page offers only the listing side's actions`() {
        val page = render(get("/offers/8002"))

        assertEquals("Offre à transmettre", page.selectFirst("[data-received-state] h2")?.text())
        assertNotNull(page.selectFirst("form[action='/offers/8002/transmit']"))
        assertNull(page.selectFirst("[data-offer-danger]"))
        assertNull(page.selectFirst("form[action*=withdraw]"))
        assertNull(page.selectFirst("form[action*=forward]"))
        assertFalse(page.text().contains("Faire une nouvelle offre"))
        assertEquals("← Offres reçues", page.selectFirst("[data-back-link]")?.text())
    }

    @Test
    fun `AC9 - the Offer page works without JavaScript`() {
        val page = render(get("/offers/8002"))

        assertTrue(page.select("script[src]").none { it.attr("src").contains("offer") })
        assertNotNull(page.selectFirst("form[action='/offers/8002/transmit'] button[type=submit]"))
    }
```

- [ ] **Step 2: See them fail.**

```bash
mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='OfferTemplateTest,OfferListingSideTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: the new template assertions fail on the old template (no *Côté annonce* block, no `data-offer-unavailable`, the listing-side body is not on `/offers/{id}`, the forms still post to the old URLs).

- [ ] **Step 3: Merge the templates.**

In `templates/offer/show.html`:

1. Update the head description and the header comment (the page serves every reader: the Buyer's Agent's body, the *Côté annonce* block for a same-Agent Offer, the Listing's Agent's body from `received`, and the unknown / denied / unavailable views; the actions post to `/offers/{id}/...`; back labels per role).
2. Back link: `th:if="${offer != null or received != null}"`.
3. Denied view: replace the fixed sentence with `<p th:text="${deniedText}">Elle concerne le mandat d'un autre agent.</p>`. Add the unavailable view right after it:

```html
            <div th:if="${unavailable}" data-offer-unavailable>
                <div class="alert alert--warning">
                    <svg th:replace="~{fragments/icon :: warning}"></svg>
                    <div>
                        <h1 class="alert__title">Offre indisponible</h1>
                        <p>Réessayez dans quelques instants.</p>
                        <p><a th:href="@{/}">Retour à l'espace agent</a></p>
                    </div>
                </div>
            </div>
```

4. In the Buyer's Agent body's `with-agent` panel, drop the own-inventory detour: keep only the normal sentence and remove the `[data-offer-received]` link:

```html
                <section class="mandate-panel" aria-labelledby="with-agent-title" th:if="${offer.state == 'with-agent'}"
                         data-offer-panel>
                    <h2 class="mandate-panel__title" id="with-agent-title">Chez l'agent du bien</h2>
                    <p>Envoyée à l'agent du bien le <span th:text="${offer.forwardedAt}">1 déc. 2026 à 09:14</span>.
                        Il la transmet au propriétaire.<th:block th:if="${offer.withdrawable}"> Vous pouvez encore la
                            retirer tant qu'elle n'est pas chez le propriétaire.</th:block></p>
                    <dl class="review review--reference signature-list">
                        <div class="review__item" th:if="${offer.forwardedAt}">
                            <dt class="review__term">Transmise à l'agent du bien</dt>
                            <dd class="review__value" th:text="${offer.forwardedAt}">10 déc. 2026</dd>
                        </div>
                    </dl>
                </section>
```

5. Insert the *Côté annonce* block just before the Buyer's Agent body's `<div class="section-list">`:

```html
                <!--/* #959: the listing side of a same-Agent Offer, under the Buyer's Agent's wording; absent unless the
                     listing mandate allows it. */-->
                <section class="mandate-panel offer-state" aria-labelledby="offer-listing-side-title"
                         th:if="${offer.listingSide != null}" data-offer-listing-side>
                    <div class="offer-state__content">
                        <h2 class="mandate-panel__title" id="offer-listing-side-title"
                            th:text="${offer.listingSide.heading}">Côté annonce</h2>
                        <div class="offer-state__body">
                            <p th:text="${offer.listingSide.body}">La réponse de votre propriétaire est attendue.</p>
                            <p th:if="${offer.listingSide.linkLabel}"><a
                                    th:href="@{|${offer.listingSide.linkUrl}|}"
                                    th:text="${offer.listingSide.linkLabel}">Voir l'annonce sous offre</a></p>
                        </div>
                        <div class="mandate-panel__actions" th:if="${offer.listingSide.action != null}">
                            <form method="post" th:if="${offer.listingSide.action == 'transmit'}"
                                  th:action="@{|/offers/${offer.id}/transmit${pageQuery}|}" data-offer-transmit-form>
                                <input type="hidden" name="version" th:value="${offerVersion}">
                                <button type="submit" class="btn btn--primary"
                                        th:text="${offer.listingSide.actionLabel}">Transmettre au propriétaire</button>
                            </form>
                            <form method="post" th:if="${offer.listingSide.action == 'resend'}"
                                  th:action="@{|/offers/${offer.id}/resend-email${pageQuery}|}"
                                  data-received-resend-form>
                                <button type="submit" class="btn btn--outline"
                                        th:text="${offer.listingSide.actionLabel}">Renvoyer l'e-mail</button>
                            </form>
                        </div>
                    </div>
                </section>
```

6. Append the Listing's Agent's body as a second `<div class="stack" th:if="${received != null}" data-received>` inside `<div class="column">`, after the Buyer's Agent's stack: move the body of `templates/offer/received.html` from its back link's following blocks (the flash, head, meta, state panels, dates, `.section-list` with *Les parties* / *Conditions de l'offre* / *Documents* / *L'annonce*) into it, with these changes:
   - its flash keeps `data-received-flash` and the same `outcomeTitle` / `outcomeText` / `outcomeStyle` attributes;
   - the transmit form's action becomes `th:action="@{|/offers/${received.id}/transmit${pageQuery}|}"` and the resend form's `th:action="@{|/offers/${received.id}/resend-email${pageQuery}|}"` (keep `data-received-transmit` and `data-received-resend-form` / `data-received-resend`);
   - the stack carries `th:with="owner=${received.sale} ? 'vendeur' : 'propriétaire'"` and every sentence and row naming the owner uses `<span th:text="${owner}">propriétaire</span>` (the approved prototype's `ownerWord`): *transmettez-la à votre …*, *Chez votre …*, *La réponse de votre … est attendue.*, *Votre … n'a pas répondu à temps.*, *Délai dépassé* read-only sentence, *Votre … a accepté*, *Votre … a refusé*, *Refus du …*, *Votre … avait accepté une autre offre*, *Offre non transmise* read-only sentence, *Offre transmise* read-only sentence, *Le mandat s'est terminé après l'acceptation du …*, and the rows *Transmise au …*, *Accord du …*, *Refus du …*;
   - delete `templates/offer/received.html`.
7. In `assets/css/offers.css`, change `[data-page="offer-received"] .field__hint` to `[data-received] .field__hint`.

- [ ] **Step 4: See them pass.**

Run Step 2's command. Expected: `BUILD SUCCESS`.

---

### Task 4: Every Partner Central Offer link opens `/offers/{id}`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferViews.kt`
- Test: `MandateViewsTest`, `MandateControllerTest`, `MandateTemplateTest`, `ListingViewsTest`, `ListingControllerTest`, `ListingTemplateTest`, `HomeOfferViewsTest`, `HomeTemplateTest` (the tests that pin the old `/mandates/{id}/offers-received/{offerId}` hrefs)

**Interfaces:**
- Produces: `MandateViews.mainOffer` links `/offers/{offer.id}` (with `#proposals-title` / `#matches-title` or the closed mandate page as `back`); `ListingViews.offerBox` links `/offers/{offer.id}` with the listing mandate card origin; `HomeOfferViews.receivedCard` links `/offers/{offer.id}` with `/#home-offers-title`.

- [ ] **Step 1: Write the failing tests.**

Update every expectation that pins the retired URL, as merged #958 and #942 left the tests: in `MandateViewsTest` and `MandateControllerTest` (the main Offer line's href becomes `/offers/{id}?back=/mandates/{id}%23proposals-title` or `...%23matches-title` on a search mandate, and `/offers/{id}?back=/mandates/{id}` for the closed mandate — no anchor), in `MandateTemplateTest` (the rendered main Offer line — `/offers/8007?back=/mandates/201` on the closed listing 201 — the cards' offer lines and *Ouvrir et transmettre*), in `ListingViewsTest` (the Proposal card's offer line and *Ouvrir et transmettre* open `/offers/{id}` with the card's origin, `/offers/{id}?back=/mandates/{listingMandateId}%23proposal-{matchId}-title`; its `offer()` card helper's href becomes `/offers/$id` and its `ProposalOfferActionView` `/offers/8010`), and in `HomeOfferViewsTest` / `HomeTemplateTest` (the home's *Offres* Reçues cards open `/offers/{id}?back=/%23home-offers-title`). `ListingControllerTest` and `ListingTemplateTest` pin none of those hrefs. Name the new assertions `AC8 - ...` where a test is replaced (e.g. `AC8 - the home's received Offer card opens the one Offer page with the home origin`).

- [ ] **Step 2: See them fail.**

```bash
mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateViewsTest,MandateControllerTest,MandateTemplateTest,ListingViewsTest,ListingControllerTest,ListingTemplateTest,HomeOfferViewsTest,HomeTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: the link expectations fail on the `/mandates/.../offers-received/...` hrefs.

- [ ] **Step 3: Point the links at `/offers/{id}`.**

`MandateViews.kt` (`mainOffer`):

```kotlin
                href = OriginRules.withBack(
                    "/offers/${offer.id}",
                    OriginRules.mandate(mandate.id, if (listing) "proposals-title" else "matches-title"),
                ),
```

and for the closed mandate:

```kotlin
                href = OriginRules.withBack(
                    "/offers/${offer.id}",
                    "/mandates/${mandate.id}",
                ),
```

(`val owner = mandate.mandateType == MandateType.LISTING` leaves the CLOSED branch; keep `listing` in the under-offer branch for the anchor. Keep #940/#942's changes in `MandateViews.kt`.)

`ListingViews.kt` (`offerBox`):

```kotlin
                href = OriginRules.withBack("/offers/${it.id}", origin),
```

`HomeOfferViews.kt` (`receivedCard`):

```kotlin
            href = OriginRules.withBack("/offers/${offer.id}", OriginRules.HOME_OFFERS),
```

(`val listing = listings[offer.listingId]` stays: it feeds `context(...)`.)

- [ ] **Step 4: See them pass.**

Run Step 2's command. Expected: `BUILD SUCCESS`.

---

### Task 5: The retired received-Offer URL redirects

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferController.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferControllerTest.kt`

**Interfaces:**
- Produces: `GET /mandates/{id}/offers-received/{offerId}` → `redirect:/offers/{offerId}` with `OriginRules.suffix(OriginRules.of(back)?.url, '?')`; a non-numeric offer id → `redirect:/`.

- [ ] **Step 1: Write the failing tests.**

Replace `ReceivedOfferControllerTest` (its page tests moved to `OfferControllerTest` in Task 2) with a MockMvc setup on `ReceivedOfferController` (no mocks needed beyond `standaloneSetup`) and:

```kotlin
    @Test
    fun `AC7 - the old received-Offer URL redirects to the Offer page keeping a valid back`() {
        val result = mvc.perform(
            get("/mandates/203/offers-received/8002").param("back", "/mandates/203#proposals-title"),
        ).andReturn()

        assertEquals(
            "redirect:/offers/8002?back=/mandates/203%23proposals-title",
            result.modelAndView?.viewName,
        )
    }

    @Test
    fun `AC7 - the old received-Offer URL without a back redirects to the Offer page with its default`() {
        val result = mvc.perform(get("/mandates/203/offers-received/8002")).andReturn()

        assertEquals("redirect:/offers/8002", result.modelAndView?.viewName)
    }

    @Test
    fun `AC7 - an invalid or foreign back is dropped`() {
        listOf("https://evil.example/x", "javascript:alert(1)", "//evil", "/listings/501").forEach { back ->
            val result = mvc.perform(get("/mandates/203/offers-received/8002").param("back", back)).andReturn()

            assertEquals("redirect:/offers/8002", result.modelAndView?.viewName, back)
        }
    }

    @Test
    fun `AC7 - an unknown offer id redirects home`() {
        val result = mvc.perform(get("/mandates/203/offers-received/abc")).andReturn()

        assertEquals("redirect:/", result.modelAndView?.viewName)
    }
```

(keep any sign-in advice the other controller tests set up only if the standalone setup requires it; the redirect reads no session).

- [ ] **Step 2: See them fail.**

```bash
mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='ReceivedOfferControllerTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: the old `ReceivedOfferController` still renders the page (view `offer/received`, model attributes) instead of redirecting.

- [ ] **Step 3: Reduce `ReceivedOfferController` to the redirect.**

Replace the whole file with:

```kotlin
package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.ui.common.OriginRules
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestParam

/**
 * The retired received-Offer page's URL (#959): `/mandates/{id}/offers-received/{offerId}` renders no page — it
 * redirects to the one Offer page `/offers/{offerId}`, keeping a valid same-origin `back` and dropping any other, so
 * a link in an e-mail or Telegram message already sent still lands on the Offer. An unknown id redirects home.
 */
@Controller
class ReceivedOfferController {
    @GetMapping("/mandates/{id}/offers-received/{offerId}")
    fun show(
        @PathVariable id: String,
        @PathVariable offerId: String,
        @RequestParam(required = false) back: String?,
    ): String {
        val offer = offerId.toLongOrNull() ?: return "redirect:/"
        return "redirect:/offers/$offer" + OriginRules.suffix(OriginRules.of(back)?.url, '?')
    }
}
```

(The old POST routes `/mandates/{id}/offers-received/{offerId}/transmit` and `/resend-email` go with the page: the forms now post to `/offers/{id}/transmit` and `/offers/{id}/resend-email`; old e-mail and Telegram links are GETs and go through this redirect.)

- [ ] **Step 4: See them pass.**

Run Step 2's command. Expected: `BUILD SUCCESS`.

---

### Task 6: Fold the approved prototype's delta into the standing prototype

**Files:**
- Modify: `docs/prototype/partner-central/v2/offer/show.html`, `offer/received.html`, `index.html`, `assets/js/partner-central.js`, `README.md`
- Do not copy: `.bir/stories/959/prototype/README.html` (the story's review index), `.bir/stories/959/prototype/brief.md`.

- [ ] **Step 1:** Copy the delta files whole where #959 alone owns the file:

```bash
cp .bir/stories/959/prototype/offer/show.html docs/prototype/partner-central/v2/offer/show.html
cp .bir/stories/959/prototype/offer/received.html docs/prototype/partner-central/v2/offer/received.html
cp .bir/stories/959/prototype/index.html docs/prototype/partner-central/v2/index.html
```

- [ ] **Step 2:** Fold only #959's hunks into the two shared files, keeping the blockers' changes:
- `docs/prototype/partner-central/v2/assets/js/partner-central.js`: take #959's delta from `.bir/stories/959/prototype/assets/js/partner-central.js` — the reader resolution (`offerReader`, `?as=buyer|listing|both|admin`), the listing-side state panels (`listingKey`, `listingStateContent`), the *Côté annonce* block (`renderListingSide`, `transmitButton`, `resendListingForm`), the role back defaults and `setBackLink`, the link generators emitting `offer/show.html?id=…&back=…`, and `offer/received.html` as a redirect — **and keep** #958's removal of the closed listing mandate's list (no `renderOffers`, no `data-offers` node), #940's `roundCommissionAmount` and its call sites, #942's closed samples 322/324/325, `RECORDED_COMMISSIONS`, `recordedCommissionOf`, offers 8080–8082 and the CLOSED `renderTerms`/`renderCoBrokerage` branches, and #943's performance files.
- `docs/prototype/partner-central/v2/README.md`: add only the `#959` row in *Changes from the current prototype* and the `## To review #959` section (with its URL tables) before *Out of scope, never promised here*; keep the #958, #940, #942 and #943 rows and sections and merged #936's lease rows.

- [ ] **Step 3: Check the fold.**

```bash
git grep -n "received\.html" -- docs/prototype/partner-central/v2 | grep -v "README" | grep -v "offer/received.html" | grep -v "partner-central.js"
git grep -nE "roundCommissionAmount|recordedCommissionOf|RECORDED_COMMISSIONS|lease\.js" -- docs/prototype/partner-central/v2/assets/js/partner-central.js docs/prototype/partner-central/v2/README.md | head
git grep -n "To review #95[89]\|To review #94[0-3]" -- docs/prototype/partner-central/v2/README.md | head
```

Expected: the first command prints nothing (no page links the retired URL; the stub and the script's own route check are the only references); the second and third still find the blockers' markers — never a reverted file.

---

### Task 7: Verify the touched module and commit

**Files:** the files above.

- [ ] **Step 1:** Run:

```bash
python3 ~/.bir/kit/scripts/verify.py format partner-central
python3 ~/.bir/kit/scripts/verify.py compile partner-central
python3 ~/.bir/kit/scripts/verify.py full partner-central
```

Expected: ktlint applies cleanly, `test-compile` succeeds, and `verify` ends `All coverage checks have been met.` and `BUILD SUCCESS`.

- [ ] **Step 2:** Confirm the change stays inside the story:

```bash
git grep -n "offers-received" -- modules/ndopify-partner-central/src/main | grep -v "ReceivedOfferController.kt"
git grep -n "request\.getParameter\|\.param(\"as\")\|\"as\"" -- modules/ndopify-partner-central/src/main
git grep -n "receivedOfferUrl\|offers-received" -- modules/ndopify-partner-central/src/main/resources/templates
git status --short
```

Expected: the first, second and third commands print nothing (no production page links the retired URL — `ReceivedOfferController`'s own route and `ReceivedOfferControllerTest`'s AC7 cases are its only references; no role parameter in production; the old template is deleted); `git status` shows no `.bir/` record, no `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, `ARCHITECTURE.md` or `AGENTS.md` edit (the developer adds `MEMORY.md` only if this story taught a lesson with no other home).

- [ ] **Step 3:** Commit.

```bash
git add modules/ndopify-partner-central/src docs/prototype/partner-central/v2
git commit -m "feat(npc): one Offer page for every reader, the received-Offer URL redirects"
```

## Acceptance

| Criterion | Proven by |
| --- | --- |
| AC1 | `OfferControllerTest` `AC1 - the reader's role comes from the Offer's mandates and listing, never the URL`; `OfferTemplateTest` `AC6 - an Admin reads the Buyer's Agent's wording with no action` and `OfferListingSideTemplateTest` `AC3 - the Listing's Agent's page offers only the listing side's actions` |
| AC2 | Existing `OfferControllerTest`/`OfferTemplateTest` Buyer's Agent tests (unchanged expectations, listing mandate no restriction) |
| AC3 | `OfferControllerTest` `AC3 - the Listing's Agent reads the received Offer on the Offer page with its own default back`; `OfferListingSideTemplateTest` `AC3 - the Listing's Agent's page offers only the listing side's actions` and its kept listing-side state tests |
| AC4 | `OfferControllerTest` `AC4 - the Listing's Agent keeps the listing mandate gates`; `OfferTemplateTest` `AC4 - the same Agent's Cote annonce block is absent when the listing mandate is ended`, `AC4 - a failed Offer read shows the unavailable view`; `OfferListingSideTemplateTest` denied / consult-only cases |
| AC5 | `OfferViewsTest` `AC5 - ...` tests; `OfferControllerTest` `AC5 - the same Agent on both sides transmits from the Offer page and defaults to the search mandate`; `OfferTemplateTest` `AC5 - the same Agent on both sides gets the Cote annonce block and posts the transmit from this page` |
| AC6 | `OfferControllerTest` `AC6 - an Admin reads the Buyer's Agent's page and takes no action`; `OfferTemplateTest` `AC6 - an Admin reads the Buyer's Agent's wording with no action` |
| AC7 | `ReceivedOfferControllerTest` `AC7 - ...` tests; `OfferControllerTest` `AC7 - a transmit refused or failed comes back with its listing-side flash` |
| AC8 | `ReceivedOfferViewsTest` `AC8 - ...`; the link tests of `MandateViewsTest`, `MandateControllerTest`, `MandateTemplateTest`, `ListingViewsTest`, `ListingControllerTest`, `ListingTemplateTest`, `HomeOfferViewsTest`, `HomeTemplateTest` |
| AC9 | `OfferTemplateTest` `AC6 - ...`/`AC5 - ...` (server-rendered forms); `OfferListingSideTemplateTest` `AC9 - the Offer page works without JavaScript`; `verify.py full partner-central` (page-script and template suites) |

## QA

```yaml
- ac: AC1
  type: covered
  title: One Offer page, its reader's role resolved from the server's data
  note: OfferControllerTest and the template tests render /offers/{id} for the Buyer's Agent, the Listing's Agent, both sides and an Admin and assert that the role (and any query parameter) never changes the view; the role comes from the Offer's searches/listing as the existing server reads return them, so TEST adds no new integration.
- ac: AC2
  type: covered
  title: The Buyer's Agent keeps today's page and actions, and is not restricted by the listing mandate
  note: The existing OfferControllerTest and OfferTemplateTest Buyer's Agent cases still pass unchanged, and the new cases render a Buyer's Agent's Offer whose listing mandate is closed or cancelled; the rendering is one module's logic.
- ac: AC3
  type: manual
  title: The Listing's Agent reads the received Offer's page on the same URL
  as: busy-agent
  start: partner-central: /#home-offers-title
  steps:
    - Open the Espace agent home's *Offres* section and find *Reçues*.
    - Click the first Offer card.
    - Read the Offer's state panel, its meta line and the actions it offers.
    - Click the top back link.
  expect:
    - The Offer opens at /offers/<number> (the URL contains no /mandates/.../offers-received/...).
    - The meta line names the buyer next to the property and the listing.
    - The state panel shows one of the Listing's Agent's received states (Offre à transmettre, Chez votre propriétaire, Délai dépassé, Votre propriétaire a accepté, Votre propriétaire a refusé, Offre fermée, Location conclue, Vente conclue, Sans suite).
    - Only Transmettre au propriétaire (while the Offer is to transmit) and/or Renvoyer l'e-mail (while it awaits the owner before the deadline) appear among the actions; no Modifier, Supprimer le brouillon, Retirer l'offre, Clôturer or Déclarer Sans suite appears.
    - The top back link reads « ← Accueil » and returns to the Espace agent home's Offres section.
  note: needs at least one Offer on the signed-in Agent's own listing, visible in the home's Offres Reçues; read-only and re-runnable.
- ac: AC4
  type: covered
  title: The Listing's Agent keeps today's listing-mandate gates
  note: OfferControllerTest and the template tests render a cancelled-before-approval listing mandate (denied sentence, no Offer content) and a closed or cancelled approved one (consult-only past wording, no transmit or resend); MandateRules and the template decide it, so TEST adds nothing.
- ac: AC5
  type: covered
  title: The same Agent on both sides reads one page carrying both sides' actions
  note: OfferViewsTest, OfferControllerTest and OfferTemplateTest render a same-Agent Offer with an active, an ended and a cancelled-before-approval listing mandate and assert the Côté annonce block, Transmettre au propriétaire posting to /offers/{id}/transmit, no Ouvrir l'offre reçue and the search-mandate default back; the transmit call itself is the server's unchanged endpoint.
- ac: AC6
  type: covered
  title: An Admin reads the page and acts on nothing
  note: OfferControllerTest and OfferTemplateTest render an Admin's read of a draft and an awarded Offer and assert the Buyer's Agent's wording, the Buyer's Agent's back link and no action at all; one controller's logic.
- ac: AC7
  type: covered
  title: The old received-Offer URL redirects to the Offer page
  note: ReceivedOfferControllerTest pins the 302 to /offers/{offerId}, the valid back kept and the foreign or invalid one dropped; the redirect is one controller's logic and works without JavaScript.
- ac: AC8
  type: manual
  title: Every Partner Central link to an Offer opens /offers/{id}
  as: busy-agent
  start: partner-central: /
  steps:
    - On the Espace agent home, open the *Offres* section, click an Offer card under *Envoyées*, read the URL, then click the top back link.
    - Open one of the Agent's mandates that carries an Offer and, in *Suivi des correspondances*, click the Offer's number on a card or its main Offer line; read the URL and the top back link, then click that link.
  expect:
    - Each Offer opens at /offers/<number> (no /mandates/.../offers-received/... URL).
    - From the home, the top back link reads « ← Accueil » and returns to the Espace agent home's Offres section.
    - From a mandate, the top back link returns to that mandate's Suivi des correspondances section (label « ← Mandat » for a search mandate, « ← Offres reçues » for a listing mandate), and the page it returns to is the mandate the Offer came from.
  note: needs one Offer in the signed-in Agent's Offres and one on a mandate's Suivi des correspondances; read-only and re-runnable.
- ac: AC9
  type: covered
  title: No JavaScript, and the shipped components reused
  note: The template tests assert server-rendered POST forms with their flash and origin, no offer page script, and the shipped panel/alert/sheet classes and copy; the page works without JavaScript by construction and TEST adds no display beyond the tests.
```
