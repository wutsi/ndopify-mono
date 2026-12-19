# Open a Cancelled Listing Mandate's Received Offer Read-Only — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #779 · **Epic:** none · **Blocked by:** none

**Goal:** A cancelled listing mandate's proposal-history offer link opens its received-offer page read-only — not « Cette offre n'est pas disponible » — with the approved past/neutral copy on an ended mandate, while active mandates keep their copy and *Transmettre au propriétaire* action and every other received-offer read or refusal stays unchanged.

**Architecture:** `MandateRules.receivedOffersShown(mandate)` becomes the single rule for which listing mandates show received offers (`APPROVED`, `UNDER_OFFER`, `CLOSED`, or `CANCELLED` with `approvedAt != null`), read by both `MandateController` (the received-offer read and proposal-history cards) and `ReceivedOfferController` (`GET /mandates/{id}/offers-received/{offerId}`). `ReceivedOfferController` passes `readOnly = mandate.status in MandateRules.ENDED` to `ReceivedOfferViews.of`, which suppresses `transmittable` and switches the ended tags; `templates/offer/received.html` renders the approved ended copy per offer state. No server, DTO, migration, endpoint or other page changes.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, Maven.

**Spec:** [story #779](https://github.com/wutsi/ndopify-mono/issues/779) — its enriched body, AC1–AC2 and the approved prototype/copy table are the design artifact.

**Approved prototype (2026-12-18, on `main`):** [offer/received.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/offer/received.html), [partner-central.js](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/assets/js/partner-central.js), [README.md](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/README.md) (row `#779`, *To review #779*, exact French copy).

## File Structure

- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateRules.kt` — `RECEIVED_SHOWN` and `receivedOffersShown(mandate)`: one rule for the listing mandates whose received offers are read; `MandateController` reads it too.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt` — uses `MandateRules.receivedOffersShown` and drops its private `RECEIVED_SHOWN`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferController.kt` — gates on the shared rule; computes `readOnly = mandate.status in MandateRules.ENDED`; passes it to the view; KDoc updated.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferView.kt` — `readOnly: Boolean = false`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt` — `of(..., readOnly = false)`; `transmittable = actor && !readOnly && offer.status == WITH_AGENT`; ended tags (*Non transmise* `neutral`, *Transmise* `info`).
- `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html` — approved ended copy per state, *Échéance de réponse*, *Voir l'annonce*, sale wording *vendeur*; active copy unchanged; comment updated.
- Tests: `ReceivedOfferViewsTest`, `ReceivedOfferTemplateTest`, `ReceivedOfferControllerTest`, `MandateRulesTest`, `MandateControllerTest`; existing tests stay green.

## Global Constraints

- **Scope** (YAGNI-1, YAGNI-2, API-3, BIND-1): `ndopify-partner-central` only. No `ndopify-dto`, `ndopify-server`, migration, endpoint, error code, message key, e-mail, listing/home/public/e-signature page change.
- **One rule, no copies** (DRY-1, SOC-1, KISS-1): `MandateRules.receivedOffersShown(mandate)` is the only "listing received offers shown" predicate; `MandateController` and `ReceivedOfferController` read it. "Approved before cancellation" is `approvedAt != null`, the #738 rule.
- **Approved prototype is the baseline** (DS-5, DS-1, DS-2, DS-4): port its ended read-only copy exactly — per-state past/neutral wording and tags (*Non transmise* `neutral`, *Transmise* `info`, *Offre non transmise*, *Offre transmise*, *Échéance de réponse*, *Offre acceptée*, *Voir l'annonce*, *Refus du propriétaire* / *Refus relayé*, *Offre fermée*, *Sans suite* past body; sale wording *vendeur* wherever the copy names the owner; `closed` / `closed-sale` unchanged). Reuse the shipped `.offer-state` alerts/panel, `.review` lists, `.status-tag` tones and icons; no new component, variant, token or CSS. Active (`APPROVED` / `UNDER_OFFER`) copy and *Transmettre au propriétaire* stay unchanged.
- **Access and refusal order** (AUTH-2, AUTH-3, AUTH-4, TRUST-4, TEN-2): the gate runs before the offer read; a `CANCELLED` mandate with `approvedAt == null`, a `SEARCH` mandate, another mandate's or another listing's offer, and ndopify-server's 403 / 404 / 5xx stay the existing denied / unknown / unavailable views with no offer data; `POST .../transmit` still lets ndopify-server refuse an ended mandate (`409 MANDATE_NOT_APPROVED` mapped to `changed`).
- **Web baseline, formatting, privacy** (WEB-1, WEB-2, WEB-5, A11Y-1, A11Y-2, A11Y-4, PRIV-13, PRIV-19): server-rendered without JavaScript; French copy; dates and amounts via `TenantFormatter`; status tags carry their word; synthetic fixtures only; no new log line carries personal data.
- **Docs and tests** (DOC-2, DOC-3, TDD-1, TDD-2, TDD-3, TDD-4, TDD-7, TDD-8): KDocs and the template comment updated; a failing test first for every behaviour (a regression test for the cancelled link), named after its `AC<n>`; `kotlin.test`, mockito-kotlin and existing fixtures.
- **Verification:** while editing `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`; final `mvn -pl modules/ndopify-partner-central -am verify` (ktlint + tests + coverage gate).

## Review Focus

1. **The widened gate opens the wrong mandates.** `receivedOffersShown` requires `MandateType.LISTING` + (`APPROVED` / `UNDER_OFFER` / `CLOSED`, or `CANCELLED` with `approvedAt != null`); a `CANCELLED` mandate never signed, a `SEARCH` mandate and an unapproved listing stay denied before any offer read. Pinned by AC2 controller and `MandateRulesTest` tests.
2. **An ended mandate still offers or invites a transmission.** `readOnly` sets `transmittable = false` for `WITH_AGENT` on `CLOSED` / `CANCELLED`, removes the *Transmettre au propriétaire* form and renders the past/neutral *Offre non transmise* alert; active `APPROVED` / `UNDER_OFFER` keeps its form and copy. Pinned by AC2 view, template and controller tests.
3. **The approved copy drifts or misses a state.** Every ended state (`to-send`/`to-send-own`/`with-agent`, `with-owner`, `expired`, `approved`, `refused` relayed and not, `closed-by-acceptance`, `sans-suite`, `closed`) renders the exact approved French copy and tags, with *vendeur* on a sale and the reworded *Échéance de réponse* / *Voir l'annonce*; active states keep their copy. Pinned by AC2 template and view tests plus the existing `ReceivedOfferTemplateTest` assertions.
4. **The two status rules drift or the mandate page changes.** `MandateController` keeps reading a cancelled-approved mandate's received offers and its proposal-history link and CTA gating unchanged; `ReceivedOfferController` drops its private `LISTING` copy. Pinned by AC1 `MandateControllerTest` tests and the existing #738 tests.
5. **Other paths and refusals regress.** `/offers/{offerId}`, the home's links, the CLOSED slim *Offres reçues* list, #765's `back` origin and the 403 / 404 / 5xx mapping stay as today; the offer read stays the only received gate. Pinned by the existing controller/template tests and the AC2 origin and refusal tests.

---

### Task 1: Port the approved ended read-only received-offer page (AC2)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferController.kt` (compute and pass `readOnly`; keep the gate unchanged in this task)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt`

**Interfaces:**
- Produces: `ReceivedOfferView.readOnly: Boolean = false`; `ReceivedOfferViews.of(offer, listing, locations, formatter, actor, sellerAgent = null, buyerAgent = null, agentId = -1, readOnly = false): ReceivedOfferView`; `ReceivedOfferController.showPage` passes `readOnly = mandate.status in MandateRules.ENDED`.
- Consumes: existing `OfferRules.receivedTag`, `MandateRules.ENDED`, `MandateRules.Tag`; `RECEIVED` (CLOSED) is already admitted by `ReceivedOfferController`'s status set, so the template tests can render the ended page through the controller with a CLOSED mandate.

- [ ] **Step 1: Write the failing view and template tests.**

In `ReceivedOfferViewsTest`, add `readOnly: Boolean = false` to the private `view(...)` helper and forward it to `ReceivedOfferViews.of`. Add:

```kotlin
@Test
fun `AC2 - an ended mandate's received offer reads read-only with past-neutral tags`() {
    val toSend = view(withAgent, readOnly = true)
    val withOwner = view(withAgent.copy(status = OfferStatus.WITH_OWNER, transmittedAt = OfferFixtures.DECIDED), readOnly = true)
    assertTrue(toSend.readOnly)
    assertEquals(MandateRules.Tag("Non transmise", "neutral"), toSend.tag)
    assertFalse(toSend.transmittable)
    assertEquals(MandateRules.Tag("Transmise", "info"), withOwner.tag)
    // refused, expired and closed states keep their labels:
    assertEquals(MandateRules.Tag("Expirée", "warning"), view(withAgent.copy(status = OfferStatus.EXPIRED), readOnly = true).tag)
    assertEquals(MandateRules.Tag("Acceptée", "success"), view(ownerApproved, readOnly = true).tag)
    assertEquals(MandateRules.Tag("Refusée", "neutral"), view(ownerRefused, readOnly = true).tag)
    assertEquals(MandateRules.Tag("Clôturée", "success"), view(ownerApproved.copy(closedAt = OfferFixtures.CLOSED), readOnly = true).tag)
    // the active page is unchanged:
    val active = view(withAgent)
    assertFalse(active.readOnly)
    assertTrue(active.transmittable)
    assertEquals(MandateRules.Tag("À transmettre", "warning"), active.tag)
    assertEquals(MandateRules.Tag("Attente du propriétaire", "info"), view(withAgent.copy(status = OfferStatus.WITH_OWNER, transmittedAt = OfferFixtures.DECIDED)).tag)
}
```

In `ReceivedOfferTemplateTest`, add a helper `private fun ended() { doReturn(listingMandate.copy(status = MandateStatus.CLOSED, approvedAt = OfferFixtures.DECIDED)).whenever(mandateClient).get(203) }` and these tests:

```kotlin
@Test
fun `AC2 - a closed listing mandate renders the ended read-only copy in every offer state`() {
    ended()
    // WITH_AGENT (default): tag Non transmise neutral; alert--info; Offre non transmise; no action
    val toSend = render(get("/mandates/203/offers-received/8002"))
    assertEquals("Non transmise", toSend.selectFirst("[data-received-tag]")?.text())
    assertTrue(toSend.selectFirst("[data-received-tag]")!!.hasClass("status-tag--neutral"))
    val panel = toSend.selectFirst("[data-received-state]")!!
    assertTrue(panel.hasClass("alert--info"))
    assertEquals("Offre non transmise", panel.selectFirst("h2.alert__title")?.text())
    assertTrue(plain(panel)!!.contains("Le mandat d'annonce s'est terminé avant la transmission de l'offre à votre propriétaire."))
    assertNull(panel.selectFirst("form[data-received-transmit]"))
    assertNull(panel.selectFirst("[data-received-transmit]"))
    // WITH_OWNER (deadline set): tag Transmise info; Offre transmise; Échéance de réponse row
    // EXPIRED: Délai dépassé; Votre propriétaire n'a pas répondu avant la fin du délai.
    // OWNER_APPROVED: Offre acceptée; Le mandat s'est terminé après l'acceptation du propriétaire.; link Voir l'annonce (never sous offre in the state panel)
    // OWNER_REFUSED: Refus du propriétaire / Refus relayé; L'agent de l'acheteur a été prévenu de ce refus. / Vous avez relayé ce refus, pour son compte : l'agent de l'acheteur en a été prévenu.
    // CLOSED_BY_ACCEPTANCE: Offre fermée; Votre propriétaire avait accepté une autre offre : cette offre a été fermée par cette acceptation.
    // SANS-SUITE: Sans suite; L'agent de l'acheteur avait mis fin au projet, puis le mandat d'annonce s'est terminé.
    // CLOSED: Location conclue and the unchanged close sentence
}

@Test
fun `AC2 - an ended sale's copy says vendeur`() {
    ended()
    // mock listingClient.get(3012) = OfferFixtures.SALE.copy(id = 3012, mandateId = 203, agentId = AGENT.id)
    // mock offerClient.get(8002) = withAgent.copy(listingType = ListingType.SALE, sellerName = "M. Etoundi")
    // WITH_AGENT -> "... à votre vendeur."; WITH_OWNER -> "... de votre vendeur."; OWNER_APPROVED -> "... l'acceptation du vendeur."; OWNER_REFUSED -> title "Refus du vendeur"
}

@Test
fun `AC2 - the active received-offer page keeps its copy and its transmit action`() {
    val page = render(get("/mandates/203/offers-received/8002"))
    val panel = page.selectFirst("[data-received-state]")!!
    assertEquals("Offre à transmettre", panel.selectFirst("h2")?.text())
    assertTrue(plain(panel)!!.contains("transmettez-la à votre propriétaire"))
    assertNotNull(panel.selectFirst("form[data-received-transmit]"))
}
```

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='ReceivedOfferViewsTest,ReceivedOfferTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — `readOnly` does not exist, the closed mandate renders the active *Offre à transmettre* panel and *Transmettre* form.

- [ ] **Step 2: Add `readOnly` to the view model and the ended tags.**

In `ReceivedOfferView.kt`, add after `transmittable`:

```kotlin
    /** An ended listing mandate's consult-only page (#779): no transmit action and the past/neutral ended wording. */
    val readOnly: Boolean = false,
```

In `ReceivedOfferViews.kt`:
- `of` gains `readOnly: Boolean = false` after `agentId`; pass `tag = tag(offer.status, closed, fellThrough, readOnly)`, `transmittable = actor && !readOnly && offer.status == OfferStatus.WITH_AGENT`, `readOnly = readOnly`.
- `tag(status, closed = false, fallThrough = false, readOnly = false)` adds, after the `fallThrough` and `closed` branches and before `else`:

```kotlin
        readOnly && status == OfferStatus.WITH_AGENT -> MandateRules.Tag("Non transmise", "neutral")
        readOnly && status == OfferStatus.WITH_OWNER -> MandateRules.Tag("Transmise", "info")
```

Update the KDoc of `of` and `tag`: an ended mandate (`readOnly`) reads past/neutral tags and never offers the transmission; the active page is unchanged.

In `ReceivedOfferController.kt`, compute `val readOnly = mandate.status in MandateRules.ENDED` next to `actor`, pass `readOnly = readOnly` to `ReceivedOfferViews.of`, import `com.wutsi.ndopify.npc.ui.mandate.MandateRules`, and note the ended read-only page in the controller KDoc.

- [ ] **Step 3: Port the approved ended copy into `templates/offer/received.html`.**

Update the template's top comment with the #779 rule. Change the state blocks exactly as follows (active branches stay byte-for-byte as today; the ended branches are the approved copy; sale wording applies wherever the copy names the owner):

| State | Ended copy added (`th:if="${received.readOnly}"` branches) |
| --- | --- |
| `to-send` | The active `section.mandate-panel` becomes `th:if="${received.state == 'to-send' and !received.readOnly}"`. New `div.alert.alert--info[data-received-state]` with the `info` icon, `h2.alert__title` *Offre non transmise*, then `<p th:unless="${received.sale}">Le mandat d'annonce s'est terminé avant la transmission de l'offre à votre propriétaire.</p>` and `<p th:if="${received.sale}">Le mandat d'annonce s'est terminé avant la transmission de l'offre à votre vendeur.</p>` — no action. |
| `with-owner` | The active `alert--info` becomes `th:if="${received.state == 'with-owner' and !received.readOnly}"`. New `alert--info[data-received-state]` (`th:if="${received.state == 'with-owner' and received.readOnly}"`): title *Offre transmise*, body *Le mandat s'est terminé avant la réponse de votre propriétaire.* / sale *… de votre vendeur.*, deadline row `<dt>Échéance de réponse</dt>` + the kept `received.ownerDeadline`. |
| `expired` | Body branches: ended rental *Votre propriétaire n'a pas répondu avant la fin du délai.*, ended sale *Votre vendeur n'a pas répondu avant la fin du délai.*, active *Votre propriétaire n'a pas répondu à temps.*; title and *Délai dépassé le* row unchanged. |
| `owner-approved` | Title `received.readOnly ? 'Offre acceptée' : 'Votre propriétaire a accepté'`; ended body *Le mandat s'est terminé après l'acceptation du propriétaire.* / sale *… du vendeur.*, active body unchanged; link text `received.readOnly ? 'Voir l'annonce' : 'Voir l'annonce sous offre'`. |
| `owner-refused` | Title ended: *Refus relayé* when `received.ownerRefusal?.relayed`, else *Refus du propriétaire* / sale *Refus du vendeur*; active title *Votre propriétaire a refusé* unchanged. Ended bodies: relayed *Vous avez relayé ce refus, pour son compte : l'agent de l'acheteur en a été prévenu.*, not relayed *L'agent de l'acheteur a été prévenu de ce refus.*; active bodies unchanged (*… en est prévenu.*). |
| `closed-by-acceptance` | Ended body rental *Votre propriétaire avait accepté une autre offre : cette offre a été fermée par cette acceptation.*, sale *Votre vendeur avait accepté une autre offre : cette offre a été fermée par cette acceptation.*; active body unchanged. |
| `sans-suite` | Ended body *L'agent de l'acheteur avait mis fin au projet, puis le mandat d'annonce s'est terminé.*; active body unchanged. |
| `closed` | Unchanged (`Location conclue` / `Vente conclue`, the close sentence, amounts, dates). |

Prefer paired `th:if` / `th:unless` paragraphs over ternary string literals containing apostrophes. No template change to the dates list, parties, terms, documents or *L'annonce*; no new CSS.

- [ ] **Step 4: Run the view and template tests.**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='ReceivedOfferViewsTest,ReceivedOfferTemplateTest,ReceivedOfferControllerTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferView.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferController.kt \
  modules/ndopify-partner-central/src/main/resources/templates/offer/received.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt
git commit -m "fix(npc): read an ended mandate's received offer read-only" -m "Refs #779"
```

### Task 2: One listing received-offer rule opens the cancelled mandate (AC1, AC2)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateRules.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferController.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateRulesTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferControllerTest.kt`

**Interfaces:**
- Produces: `MandateRules.RECEIVED_SHOWN: Set<MandateStatus>` (`APPROVED`, `UNDER_OFFER`, `CLOSED`) and `MandateRules.receivedOffersShown(mandate: Mandate): Boolean` = `mandate.mandateType == LISTING && (mandate.status in RECEIVED_SHOWN || (mandate.status == CANCELLED && mandate.approvedAt != null))`.
- Consumed by: `MandateController`'s received-offer read (`if (MandateRules.receivedOffersShown(mandate))`) and `ReceivedOfferController`'s gate (`if (!MandateRules.receivedOffersShown(mandate)) return denied(model)`).

- [ ] **Step 1: Write the failing tests.**

`MandateRulesTest`:

```kotlin
@Test
fun `AC2 - received offers show for approved, under-offer, closed and cancelled-after-approval listing mandates`() {
    val base = com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
        .copy(mandateType = MandateType.LISTING)
    assertEquals(setOf(MandateStatus.APPROVED, MandateStatus.UNDER_OFFER, MandateStatus.CLOSED), MandateRules.RECEIVED_SHOWN)
    listOf(MandateStatus.APPROVED, MandateStatus.UNDER_OFFER, MandateStatus.CLOSED).forEach {
        assertTrue(MandateRules.receivedOffersShown(base.copy(status = it, approvedAt = Date())))
    }
    assertTrue(MandateRules.receivedOffersShown(base.copy(status = MandateStatus.CANCELLED, approvedAt = Date())))
    assertFalse(MandateRules.receivedOffersShown(base.copy(status = MandateStatus.CANCELLED, approvedAt = null)))
    assertFalse(MandateRules.receivedOffersShown(base.copy(status = MandateStatus.ASSIGNED)))
    assertFalse(MandateRules.receivedOffersShown(base.copy(status = MandateStatus.PENDING_APPROVAL)))
    assertFalse(MandateRules.receivedOffersShown(base.copy(mandateType = MandateType.SEARCH, status = MandateStatus.CANCELLED, approvedAt = Date())))
}
```

`ReceivedOfferControllerTest`:

```kotlin
@Test
fun `AC2 - a cancelled listing mandate approved before reads its received offer read-only`() {
    doReturn(listingMandate.copy(status = MandateStatus.CANCELLED, approvedAt = OfferFixtures.DECIDED)).whenever(mandateClient).get(203)
    val result = mvc.perform(get("/mandates/203/offers-received/8002").param("back", "/mandates/203#proposals-title")).andReturn()
    assertEquals("offer/received", result.modelAndView?.viewName)
    assertNull(model(result)["denied"])
    val view = model(result)["received"] as ReceivedOfferView
    assertEquals("OFF-2026-000042", view.number)
    assertTrue(view.readOnly)
    assertFalse(view.transmittable)
    assertEquals(MandateRules.Tag("Non transmise", "neutral"), view.tag)
    assertEquals("/mandates/203#proposals-title", model(result)["back"])
    assertEquals("← Offres reçues", model(result)["backLabel"])
}

@Test
fun `AC2 - a cancelled listing mandate never approved stays denied before the offer read`() {
    doReturn(listingMandate.copy(status = MandateStatus.CANCELLED, approvedAt = null)).whenever(mandateClient).get(203)
    val result = mvc.perform(get("/mandates/203/offers-received/8002")).andReturn()
    assertEquals(true, model(result)["denied"])
    verify(offerClient, never()).get(8002)
}

@Test
fun `AC2 - a closed listing mandate reads its received offer read-only`() {
    doReturn(listingMandate.copy(status = MandateStatus.CLOSED, approvedAt = OfferFixtures.DECIDED)).whenever(mandateClient).get(203)
    val view = model(mvc.perform(get("/mandates/203/offers-received/8002")).andReturn())["received"] as ReceivedOfferView
    assertTrue(view.readOnly)
    assertFalse(view.transmittable)
}

@Test
fun `AC2 - an active listing mandate keeps the transmit action`() {
    listOf(MandateStatus.APPROVED, MandateStatus.UNDER_OFFER).forEach { status ->
        doReturn(listingMandate.copy(status = status)).whenever(mandateClient).get(203)
        val view = model(mvc.perform(get("/mandates/203/offers-received/8002")).andReturn())["received"] as ReceivedOfferView
        assertFalse(view.readOnly)
        assertTrue(view.transmittable)
        assertEquals(MandateRules.Tag("À transmettre", "warning"), view.tag)
    }
}

@Test
fun `AC2 - a hand-crafted transmit on an ended mandate gets the server's refusal as changed`() {
    doThrow(conflict(ErrorCode.MANDATE_NOT_APPROVED)).whenever(offerClient).transmit(any(), any())
    val result = mvc.perform(post("/mandates/203/offers-received/8002/transmit").param("version", "4")).andReturn()
    verify(offerClient).transmit(8002L, 4L)
    assertEquals("redirect:/mandates/203/offers-received/8002?outcome=changed", result.modelAndView?.viewName)
}
```

`MandateControllerTest`:

```kotlin
@Test
fun `AC1 - a cancelled listing mandate keeps its proposal-history offer link without a CTA`() {
    doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CANCELLED))
        .whenever(mandateClient).get(201)
    doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
    doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.CANCELLED)).whenever(listingClient).get(501)
    doReturn(ListingViewsTest.PROPOSALS.filter { it.status == MatchStatus.ACCEPTED })
        .whenever(matchClient).searchByListings(listOf(501), listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED))
    doReturn(ListingViewsTest.SEARCHES).whenever(mandateClient).searchByIds(any(), any())
    doReturn(ListingViewsTest.CUSTOMERS).whenever(customerClient).search(any())
    doReturn(emptyList<VisitSummary>()).whenever(visitClient).searchByListings(any(), any(), any(), any())
    doReturn(listOf(receivedSummary(OfferStatus.WITH_AGENT, matchId = 9002))).whenever(offerClient).searchByListingMandate(201L)

    val row = proposals()!!.rows.first { it.matchId == 9002L }

    verify(offerClient).searchByListingMandate(201L)
    assertEquals("/mandates/201/offers-received/8010?back=/mandates/201%23proposals-title", row.offer?.href)
    assertFalse(row.offer!!.transmittable)
}
```

Add the missing imports (`MandateRules` in `ReceivedOfferControllerTest`; `kotlin.test.assertTrue` and `kotlin.test.assertFalse` in `MandateRulesTest`). Note `MandateViewsTest.APPROVED` already carries `approvedAt`, so `APPROVED.copy(mandateType = LISTING, status = CANCELLED)` in the `MandateControllerTest` test has it set. Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateRulesTest,ReceivedOfferControllerTest,MandateControllerTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — `receivedOffersShown` / `RECEIVED_SHOWN` missing, the cancelled-approved mandate returns `denied`.

- [ ] **Step 2: Add the shared rule and switch both controllers to it.**

In `MandateRules.kt` add (near `ENDED` / `listed`):

```kotlin
    /** The statuses of a listing mandate whose listing may show received offers (#516, #738). */
    val RECEIVED_SHOWN: Set<MandateStatus> = setOf(
        MandateStatus.APPROVED,
        MandateStatus.UNDER_OFFER,
        MandateStatus.CLOSED,
    )

    /**
     * A listing mandate's received offers are shown — the mandate page's proposal-history offer boxes and the
     * received-offer page (#516): an APPROVED, UNDER_OFFER or CLOSED one, or a CANCELLED one whose customer signed
     * before cancellation (#738, #779). A mandate cancelled before approval, or a search mandate, reads none.
     */
    fun receivedOffersShown(mandate: Mandate): Boolean =
        mandate.mandateType == MandateType.LISTING &&
            (mandate.status in RECEIVED_SHOWN ||
                (mandate.status == MandateStatus.CANCELLED && mandate.approvedAt != null))
```

In `MandateController.kt`, remove the private `RECEIVED_SHOWN` set from the companion and replace the `receivedShown` / `received` block with:

```kotlin
        val received = if (MandateRules.receivedOffersShown(mandate)) {
            lookup("offers received by mandate ${mandate.id}") { offerClient.searchByListingMandate(mandate.id) }
        } else {
            null
        }
```

In `ReceivedOfferController.kt`, remove the private `LISTING` set and replace the gate with `if (!MandateRules.receivedOffersShown(mandate)) return denied(model)`. Keep the gate before `readOffer`. Update the controller KDoc: a cancelled listing mandate approved before cancellation reads its received offer too (the same rule as the mandate page's proposal history); its page is consult-only, and the transmit route still lets ndopify-server refuse an ended mandate (`MANDATE_NOT_APPROVED` → `changed`).

- [ ] **Step 3: Run the touched tests.**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateRulesTest,ReceivedOfferControllerTest,MandateControllerTest,ReceivedOfferViewsTest,ReceivedOfferTemplateTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 4: Run the module verification.**

Run: `mvn -pl modules/ndopify-partner-central -am verify`
Expected: PASS — ktlint, all tests and the coverage gate.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateRules.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferController.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateRulesTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferControllerTest.kt
git commit -m "fix(npc): let a cancelled listing mandate open its received offer" -m "Refs #779"
```

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so the browser checks are `manual` with the reason no runner checks them; the controller, view, template and rule tests pin the gate, the ended copy and the refusals. Run the manual checks on TEST after the deployment, signed in as the listing's agent, with the approved v2 prototype open for comparison; use synthetic data covering a cancelled listing mandate approved before cancellation (the #35 shape), a closed one, and an active (`APPROVED` / `UNDER_OFFER`) one carrying a requested visit and a `WITH_AGENT` offer. AC1 reuses the failing QA entry from #738 AC6 verbatim.

```yaml
- ac: AC1
  type: manual
  title: Ended mandates are consult-only, active mandates keep their actions, and links remain
  as: the listing's agent of an ended (CLOSED or CANCELLED) listing mandate and of an active (APPROVED or UNDER_OFFER) listing mandate, each carrying a requested visit and a WITH_AGENT offer
  start: "partner-central: /mandates/<id> of the ended listing mandate and of the active listing mandate, signed in as the listing's agent"
  steps:
    - Open the ended listing mandate's page without JavaScript and read its Suivi des correspondances cards.
    - Follow the visit title link, the offer link and the agent's own search-mandate link (for own clients) on a card that carries them.
    - Open the active listing mandate's page and check the requested visit's Confirmer la visite, a WITH_AGENT offer's Ouvrir et transmettre and the scheduling CTA.
  expect:
    - On a CLOSED or CANCELLED listing mandate no Confirmer la visite, no visit countdown, no Ouvrir et transmettre and no scheduling CTA appears on any card.
    - The visit title link, the offer link and the agent's own search-mandate link (for own clients) remain; on an APPROVED or UNDER_OFFER mandate a requested visit still confirms, a WITH_AGENT offer still opens and transmits, and the scheduling CTA is unchanged.
  note: was #738 AC6
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC2
  type: manual
  title: A cancelled listing mandate's received offer link opens the offer page, read-only
  as: the listing's agent of a cancelled listing mandate approved before cancellation (mandate #35 on TEST) carrying a received offer
  start: "partner-central: /mandates/35 (Suivi des correspondances), signed in as the listing's agent"
  steps:
    - Open the cancelled listing mandate's page, find a client card with an offer in Suivi des correspondances and open the offer link.
    - Read the offer page (number, type and status tag, terms, parties, documents, L'annonce, dates) and check for a Transmettre au propriétaire action.
    - Use the top back link to return to the mandate, then open the same offer from the Espace agent home's Offres section.
    - Open an active (APPROVED or UNDER_OFFER) listing mandate's received offer page with a WITH_AGENT offer.
  expect:
    - The mandate's offer link opens the received offer page for that offer instead of « Cette offre n'est pas disponible », with the offer's number, type and status tag, terms, parties, documents, L'annonce and the owner's answer or dates readable.
    - On the ended mandate there is no Transmettre au propriétaire button or form, even for a WITH_AGENT offer; the tag and state panel read the approved past/neutral wording (e.g. Non transmise / Offre non transmise; Transmise / Offre transmise with Échéance de réponse), and Voir l'annonce replaces Voir l'annonce sous offre.
    - The top back link reads « ← Offres reçues » and returns to the mandate's Suivi des correspondances when opened from there, and « ← Accueil » to the Espace agent home's Offres when opened from there.
    - The same offer opens from the Espace agent home's Offres section; on the active mandate the WITH_AGENT offer keeps Transmettre au propriétaire and the active copy.
  note: the AC2 tests pin the gate for a cancelled-before-approval or SEARCH mandate and the denied / unknown / unavailable views; this check proves the TEST mandate #35 link, the active session and the read-only page.
  prototype: docs/prototype/partner-central/v2/offer/received.html
```
