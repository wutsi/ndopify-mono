# The Buyer's Signature Forwards the Offer to B — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Move the A→B handoff of a buyer-signed offer into the buyer's signature: the signature leaves the offer `WITH_AGENT` (own inventory included), B is notified, the manual forward remains only as the fallback when a handoff check fails, and A may withdraw the offer until it reaches the owner.

**Architecture:** `ndopify-server` owns the transition (`OfferAnswerService.sign` calls `OfferHandoffService.autoForward`; the forward's three checks live once; `OfferSendService.withdraw` accepts `WITH_AGENT` and publishes a withdrawal notification; `OfferStatuses.RECEIVED` starts at `WITH_AGENT`). `ndopify-partner-central` ports the approved prototype: A's page shows the automatic success, the fallback reason and the own-inventory link to the listing mandate's received page; B's page and thread drop the buyer-signed state and the local copy of the received set. PRD-001 and the two module-level records follow in the same branch. No `ndopify-dto` change and no release.

**Tech Stack:** Kotlin, Spring Boot, Spring Data JPA, Thymeleaf 3, JUnit 5 with `kotlin.test` and `mockito-kotlin`, jsoup on the real Thymeleaf render, Thymeleaf `MockMvc` standalone; MySQL for the server's endpoint tests.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/552. The enriched story body and its *Prototype approved (2026-12-06)* section are the design artifact. The approved prototype is the baseline to port, never to redesign:
- `docs/prd/001-offer-process/prototype/offer-a.html` — `with-b`, `with-b-own`, the four fallbacks `signed`, `signed-listing`, `signed-unpublished`, `signed-generic`, and `withdraw-form-with-b`;
- `docs/prd/001-offer-process/prototype/offer-b.html` — `to-send-own`;
- `docs/prd/001-offer-process/prototype/mandate-listing.html` — the received thread and its empty copy;
- `docs/prd/001-offer-process/prototype/mandate-search.html` — the `offers-signed` row and card;
- `docs/prd/001-offer-process/prototype/README.md` — the #552 section, journey, state record and critique;
- `docs/prd/001-offer-process/README.md` — PRD-001, the product input.

The story's original text, its reporter's context and its `UI: yes` / `Shared code: none` lines stay as they are. There is no open story-level prerequisite: the plan builds on merged work only (#515 and #516; #549 is closed and superseded by item 6). #543 is a concurrent edit of `templates/offer/show.html`, not a `blockedBy`; whichever lands second rebases. #534's listing offer count is not in the baseline: this story changes the received set that #534 will read, not #534's count code.

## Global Constraints

- **Modules:** `modules/ndopify-server`, `modules/ndopify-partner-central`, the approved PRD prototype, PRD-001 and the module records. No `ndopify-dto`, `ndopify-web-core`, `ndopify-esignature` or `ndopify-web` change; `Shared code: none`, no release.
- **SOC-1, SOC-2, SOC-4:** the handoff's checks and transitions stay in `OfferHandoffService`; the answer's evidence stays in `OfferAnswerService`; a page controller maps HTTP to the service and its view; a template computes no business rule.
- **DRY-1, DRY-2:** the three handoff checks exist once (`OfferHandoffService`), the received statuses exist once (`OfferStatuses.RECEIVED`), and Partner Central deletes its copy; the withdrawal notification's copy is its own message, never folded into the forward's.
- **KISS-1, KISS-5:** follow the existing event/listener/botlet/mailet pattern; no new abstraction without a second real case, no new dependency, no feature flag.
- **YAGNI-1, YAGNI-2:** remove the own-inventory collapse, the A-page transmit route, `transmittable`, `OfferOutcomes.TRANSMITTED` and the buyer-signed received state; do not back-fill existing `BUYER_SIGNED` offers, add a DTO field, or build #534's count.
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-7:** write the failing test first, assert the observable behaviour through the public surface, use `kotlin.test` assertions and `mockito-kotlin`, and name the test after the behaviour; the changed sign and withdraw paths are regressions.
- **DOC-2, DOC-3, DOC-4:** update the KDocs of the changed services and the PRD in the same branch; feature behaviour never goes into `CLAUDE.md` except the one domain summary that becomes false; French UI, English code and docs.
- **AUTH-2, AUTH-3, AUTH-4:** the server enforces the access checks (A's search agent, B's listing agent, the buyer/owner on the link); a BUYER_SIGNED offer is 403 for B, not a page-level guess.
- **TRUST-1, TRUST-2:** Partner Central acts only on what ndopify-server returns; its local status set goes, its 403 handling stays.
- **TEN-2, TEN-3:** every new event carries the offer's `tenantId`; the after-commit listener sets and clears `TenantContext`, like `OfferEventListener.onSent`.
- **SEC-4, SEC-5, PRIV-13:** never log or return the signature's IP, user agent, salt or hash where it did not already; a notification names the offer and the property, never a contact or a figure.
- **API-3, API-4:** the contract is unchanged (no DTO field, no new endpoint, no new error code); the existing `OFFER_NOT_BUYER_SIGNED`, `MANDATE_NOT_APPROVED`, `LISTING_NOT_PUBLISHED`, `OFFER_NOT_WITHDRAWABLE` keep their meanings.
- **DATA-3:** no migration: `forwardedAt`, `transmittedAt`, `withdrawnAt` and the statuses already exist.
- **OPS-7, OPS-8:** the forward and withdrawal events are published in the transaction and handled after the commit; a duplicate notification is the existing at-least-once behaviour, and a rolled-back transition sends nothing.
- **WEB-1, WEB-2, WEB-3, A11Y-2, A11Y-3, A11Y-4, DS-1, DS-2, DS-5:** server-rendered pages, one column at 390 px, existing components and tokens only; the approved prototype is ported, not redesigned; a deviation is named in the PR and shown to the approver.
- **PRIV-2, PRIV-7, PRIV-19:** the pages and fixtures show no contact detail, no identity document and no real person; the buyer's name and the frozen terms only.

## Review Focus

1. **A failed check still rolls back the signature.** `OfferAnswerService.sign` records the signature before it asks `OfferHandoffService` to forward; a check failure must return a success with the offer left `BUYER_SIGNED`, not a 409 and not a lost signature. Pinned by Task 2's three failed-check tests.
2. **The own-inventory collapse survives somewhere.** `forward` no longer branches on the listing agent, `transmit` is not called from A's page for a `BUYER_SIGNED` offer, and the old `transmittable` state is gone. Pinned by Task 2's `own inventory forwards to the listing agent` and Task 1's own-page tests.
3. **B reads a buyer-signed offer through a second path.** The listing thread, the direct GET and the listing count all read `OfferStatuses.RECEIVED`; one forgotten query or a Partner Central copy lets B see it. Pinned by Task 3's thread/get/repository tests and Task 5's controller denied test.
4. **A withdrawal of a `WITH_AGENT` offer leaves B's list and tells B once.** The event is published only for `WITH_AGENT`, the listener re-checks the status, and `RECEIVED` excludes `WITHDRAWN`. Pinned by Task 4's endpoint/notifier tests.
5. **The fallback reason misreports a passing check.** A page that reads the listing mandate stale, or treats a pre-existing `BUYER_SIGNED` offer as a failure, shows a false sentence. Pinned by Task 1's `OfferRules.forwardBlocked` cases and the generic template test.
6. **Signature evidence or customer contact leaks into the new notification.** The withdrawal message names the offer and the property, never the buyer's contact or figure; the new botlet/mailet tests assert the absence. Pinned by Task 4's notification tests.

---

### Task 1: A's offer page — the automatic success, the fallback and the own-inventory link

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRules.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferOutcomes.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRulesTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferOutcomesTest.kt`
- Modify (standing prototype): `modules/ndopify-partner-central/src/main/html/v2/offer/show.html`
- Modify (standing prototype): `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`
- Modify (standing prototype): `modules/ndopify-partner-central/src/main/html/v2/README.md`

**Interfaces:**
- Consumes: `Offer` (`status`, `forwardedAt`, `listingId`, `mandateId`), `Mandate` (`status`), `Listing` (`status`, `mandateId`, `agentId`), `OfferStatus.BUYER_SIGNED`, `OfferStatus.WITH_AGENT`, `MandateStatus.APPROVED`, `ListingStatus.PUBLISHED`.
- Produces: `OfferRules.forwardBlocked(search: MandateStatus?, listingMandate: MandateStatus?, listing: ListingStatus?): String?` returning `"search-mandate"`, `"listing-mandate"`, `"listing-unpublished"` or `"unknown"`; `OfferView.forwardBlocked: String?`; `OfferView.receivedOfferUrl: String?`; `OfferView.forwardable` true for an actor on `BUYER_SIGNED` even on the own inventory; `OfferView.transmittable` and `OfferOutcomes.TRANSMITTED` removed; `OfferOutcomes.text(outcome: String, sale: Boolean = false)`.

- [ ] **Step 1: Write the failing rules test.** In `OfferRulesTest`, add:

```kotlin
@Test
fun `a buyer-signed offer names the first failed handoff check`() {
    assertEquals(
        "search-mandate",
        OfferRules.forwardBlocked(MandateStatus.CLOSED, MandateStatus.APPROVED, ListingStatus.PUBLISHED),
    )
    assertEquals(
        "listing-mandate",
        OfferRules.forwardBlocked(MandateStatus.APPROVED, MandateStatus.CLOSED, ListingStatus.PUBLISHED),
    )
    assertEquals(
        "listing-unpublished",
        OfferRules.forwardBlocked(MandateStatus.APPROVED, MandateStatus.APPROVED, ListingStatus.RENTED),
    )
    assertEquals(
        "unknown",
        OfferRules.forwardBlocked(MandateStatus.APPROVED, MandateStatus.APPROVED, ListingStatus.PUBLISHED),
    )
    assertEquals(
        "unknown",
        OfferRules.forwardBlocked(MandateStatus.APPROVED, null, ListingStatus.PUBLISHED),
    )
}
```

- [ ] **Step 2: Run it to verify it fails.** `cd modules/ndopify-partner-central && mvn test -Dtest=OfferRulesTest` — expected: compilation failure on `forwardBlocked`.

- [ ] **Step 3: Write the failing view and template tests.** In `OfferViewsTest`, replace the signed/own-inventory assertions with:

```kotlin
@Test
fun `a buyer-signed offer on A's side is forwardable`() {
    val view = of(OfferFixtures.SIGNED_OFFER, forwardBlocked = "search-mandate")

    assertTrue(view.forwardable)
    assertEquals("search-mandate", view.forwardBlocked)
    assertNull(view.receivedOfferUrl)
}

@Test
fun `a buyer-signed offer on the own inventory is still forwardable`() {
    val view = of(OfferFixtures.SIGNED_OFFER, listingAgent = true)

    assertTrue(view.forwardable)
    assertNull(view.receivedOfferUrl)
}

@Test
fun `a with-agent offer on the own inventory links the listing mandate's received page`() {
    val view = of(
        OfferFixtures.SIGNED_OFFER.copy(status = OfferStatus.WITH_AGENT, forwardedAt = OfferFixtures.DECIDED),
        listingAgent = true,
    )

    assertEquals("/mandates/301/offers-received/8002", view.receivedOfferUrl)
    assertNull(view.forwardBlocked)
}

@Test
fun `a with-agent offer on another agent's listing has no received link`() {
    val view = of(
        OfferFixtures.SIGNED_OFFER.copy(status = OfferStatus.WITH_AGENT, forwardedAt = OfferFixtures.DECIDED),
        listingAgent = false,
    )

    assertNull(view.receivedOfferUrl)
}
```

Keep the existing `withdrawable` tests for `AWAITING_BUYER` / `BUYER_SIGNED`; Task 4 adds `WITH_AGENT`.

In `OfferTemplateTest`, add:

```kotlin
@Test
fun `the fallback names the failed check and offers Envoyer a l'agent du bien`() {
    withOffer(OfferFixtures.SIGNED_OFFER)
    doReturn(mandate.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(204)
    stubListingMandate(MandateStatus.APPROVED)

    val panel = render(get("/offers/8002")).selectFirst("[data-offer-panel]")!!

    assertTrue(plain(panel)!!.contains("L'envoi automatique n'a pas eu lieu : le mandat de recherche n'est plus actif."))
    assertEquals("/offers/8002?forward=1#forward-title", panel.selectFirst("a[data-offer-forward]")?.attr("href"))
    assertNull(panel.selectFirst("[data-offer-transmit]"))
}

@Test
fun `a pre-existing signed offer whose checks pass reads the generic sentence`() {
    withOffer(OfferFixtures.SIGNED_OFFER)
    stubListingMandate(MandateStatus.APPROVED)

    val panel = render(get("/offers/8002")).selectFirst("[data-offer-panel]")!!

    assertTrue(plain(panel)!!.contains("L'envoi automatique n'a pas eu lieu."))
    assertFalse(plain(panel)!!.contains("n'est plus actif"))
}

@Test
fun `the own-inventory with-agent panel opens the received offer`() {
    withOffer(
        OfferFixtures.SIGNED_OFFER.copy(status = OfferStatus.WITH_AGENT, forwardedAt = OfferFixtures.DECIDED),
        listingAgent = true,
    )

    val link = render(get("/offers/8002")).selectFirst("a[data-offer-received]")!!

    assertEquals("/mandates/301/offers-received/8002", link.attr("href"))
    assertEquals("Ouvrir l'offre reçue", link.text())
}
```

The `stubListingMandate(status)` helper is `doReturn(mandate.copy(id = 301, mandateType = MandateType.LISTING, status = status)).whenever(mandateClient).get(301)`; add it next to the existing mandate stubs. In `OfferControllerTest`, add the model-level test and delete its `transmit` tests:

```kotlin
@Test
fun `the signed page reads the listing mandate to name the failed check`() {
    doReturn(OfferFixtures.SIGNED_OFFER).whenever(offerClient).get(8002)
    doReturn(mandate.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(204)
    doReturn(mandate.copy(id = 301, mandateType = MandateType.LISTING, status = MandateStatus.APPROVED))
        .whenever(mandateClient).get(301)

    val result = mvc.perform(get("/offers/8002")).andReturn()

    assertEquals("search-mandate", (result.modelAndView!!.model["offer"] as OfferView).forwardBlocked)
}
```

In `OfferOutcomesTest`, keep `a forward to the listing's agent says so` and delete `a forward on the own inventory went to the owner`; the `FORWARDED` text has one meaning now.

- [ ] **Step 4: Run the tests to verify they fail.** `mvn test -Dtest=OfferRulesTest,OfferViewsTest,OfferTemplateTest` — expected: compilation failures on `forwardBlocked`, `receivedOfferUrl`, and the template hooks.

- [ ] **Step 5: Implement the rules and the view model.**
  - In `OfferRules.kt`, add:

```kotlin
/**
 * The first handoff check a buyer-signed offer fails, in the server's order: the search mandate, the listing mandate,
 * the listing. `null` when all pass; `"unknown"` when a read failed (the page then says only that the automatic
 * forward did not happen).
 */
fun forwardBlocked(
    search: MandateStatus?,
    listingMandate: MandateStatus?,
    listing: ListingStatus?,
): String? = when {
    search == null || listingMandate == null || listing == null -> "unknown"
    search != MandateStatus.APPROVED -> "search-mandate"
    listingMandate != MandateStatus.APPROVED -> "listing-mandate"
    listing != ListingStatus.PUBLISHED -> "listing-unpublished"
    else -> "unknown"
}
```

  - In `OfferView.kt`, add `val forwardBlocked: String? = null` and `val receivedOfferUrl: String? = null`; remove `transmittable`. Update the KDoc: the fallback is the only buyer-signed state; the own-inventory with-agent page links the received page.
  - In `OfferViews.kt`, add a `forwardBlocked: String? = null` parameter; set `forwardBlocked = if (offer.status == OfferStatus.BUYER_SIGNED) forwardBlocked else null`; set `forwardable = actor && offer.status == OfferStatus.BUYER_SIGNED` (drop `!listingAgent`); remove `transmittable`; set `receivedOfferUrl = if (selfListing && offer.status == OfferStatus.WITH_AGENT) "/mandates/${listing?.mandateId ?: offer.mandateId}/offers-received/${offer.id}" else null`. Keep `withdrawable` as it is (Task 4 adds `WITH_AGENT`).
  - In `OfferController.kt`, in `showPage`:
    - load the listing mandate: `val listingMandate = listing?.mandateId?.takeIf { it > 0 }?.let { loadMandate(it) }`;
    - compute `val forwardBlocked = if (offer.status == OfferStatus.BUYER_SIGNED && actor) OfferRules.forwardBlocked(mandate?.status, listingMandate?.status, listing?.status) else null`;
    - pass `forwardBlocked` to `OfferViews.of`;
    - remove the `transmit` query parameter, `transmitting`, the `POST /offers/{id}/transmit` method and its `data-offer-transmit-form` model; the own-inventory action is now the received page.
    - change the outcome call to `OfferOutcomes.text(it, sale = offer.listingType == ListingType.SALE)`.
  - In `OfferOutcomes.kt`, remove `TRANSMITTED` and the `selfListing` parameter of `text`; `FORWARDED` always reads *Offre envoyée à l'agent du bien.*
  - In `templates/offer/show.html`, replace the signed panel's transmit/forward branches with:
    - a warning paragraph naming the reason, by `data-offer-forward-blocked` and `th:if="${offer.forwardBlocked == 'search-mandate'}"` etc. (the three named sentences and the generic one from the approved prototype);
    - the *Envoyer à l'agent du bien* link `th:if="${offer.forwardable}"` and the existing forward form;
    - no `[data-offer-transmit]` and no transmit form;
    - in the with-agent panel, `th:if="${offer.receivedOfferUrl}"` a primary link `data-offer-received` *Ouvrir l'offre reçue*;
    - change *Il la transmet au propriétaire, et l'offre ne se retire plus.* to *Il la transmet au propriétaire.* (Task 4 adds the withdrawal sentence).
  - Update the `OfferController` KDoc and the `OfferView`/`OfferViews` KDocs.

- [ ] **Step 6: Run the focused tests to verify they pass.** `mvn test -Dtest=OfferRulesTest,OfferViewsTest,OfferTemplateTest,OfferControllerTest,OfferOutcomesTest` — expected: PASS.

- [ ] **Step 7: Port the same states into the standing prototype.** In `modules/ndopify-partner-central/src/main/html/v2/offer/show.html` and `v2/assets/js/partner-central.js`, follow the approved `offer-a.html`: replace the pre-forward `signed-own` sample with `with-b-own` (the *Ouvrir l'offre reçue* link to `offer-b.html?state=to-send-own`), keep `signed` as the fallback with the reason, and add the `with-b` state's withdrawal sentence. Update `v2/README.md`'s #552 row. Do not edit the PRD prototype here; it is already committed with this plan.

- [ ] **Step 8: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer \
  modules/ndopify-partner-central/src/main/resources/templates/offer/show.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer \
  modules/ndopify-partner-central/src/main/html/v2/offer/show.html \
  modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js \
  modules/ndopify-partner-central/src/main/html/v2/README.md
git commit -m "feat(npc): show the buyer's signature forwarding the offer" -m "Refs #552"
```

### Task 2: Server — the signature forwards

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferAnswerService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferHandoffService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/SignOfferEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/ForwardOfferEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/event/OfferForwardedEventRecorder.kt`
- Test fixture: `modules/ndopify-server/src/test/resources/db/test/offer/AnswerOfferEndpoint.sql`
- Test fixture: `modules/ndopify-server/src/test/resources/db/test/offer/HandoffOfferEndpoint.sql`

**Interfaces:**
- Consumes: `OfferRepository.findByLinkIdForUpdate`, `MandateService.findById`, `ListingStatus.PUBLISHED`, `OfferForwardedEvent(offerId, tenantId)`.
- Produces: `OfferHandoffService.autoForward(offer: OfferEntity, now: Date): Boolean` — the three checks then `WITH_AGENT`, `forwardedAt`, `OfferForwardedEvent`; returns false and writes nothing when a check fails; `OfferHandoffService.forward` no longer collapses to `WITH_OWNER`; `OfferAnswerService.sign` calls `autoForward` after `close` and before the transaction commits.

- [ ] **Step 1: Write the failing forward recorder.** Add `OfferForwardedEventRecorder` next to `OfferAnsweredEventRecorder`:

```kotlin
@Component
class OfferForwardedEventRecorder {
    val events: MutableList<OfferForwardedEvent> = Collections.synchronizedList(mutableListOf())

    @EventListener
    fun onForwarded(event: OfferForwardedEvent) {
        events.add(event)
    }
}
```

Autowire and clear it in `AbstractAnswerOfferEndpointTest` like `OfferAnsweredEventRecorder`.

- [ ] **Step 2: Add a co-brokerage offer to `AnswerOfferEndpoint.sql`.** On top of the existing fixture, add a listing (110) whose listing mandate (22) is agent 30, a match (13) on search mandate 1, and offer 5005 `AWAITING_BUYER` on it with a buyer link (`00000000-0000-4000-8000-000000005005`), content hash `a`×64, deadline 2099, and the owner customer 12 / party 102. This is the non-own-inventory case: A is agent 20, B is agent 30.

- [ ] **Step 3: Write the failing sign tests.** In `SignOfferEndpointTest`, add `const val LINK_COBROKERAGE = "00000000-0000-4000-8000-000000005005"` and:

```kotlin
@Test
fun `signs and forwards the offer to the listing agent`() {
    val response = sign(LINK_COBROKERAGE, request())

    assertEquals(HttpStatus.OK, response.statusCode)
    val offer = offerDao.findById(5005).orElseThrow()
    assertEquals(OfferStatus.WITH_AGENT, offer.status)
    assertNotNull(offer.forwardedAt)
    assertNull(offer.transmittedAt)
    assertEquals(1, signatureCount(5005))
    assertEquals(listOf(5005L), forwardedRecorder.events.map { it.offerId })
}

@Test
fun `the listing agent is told once after the commit`() {
    assertEquals(HttpStatus.OK, sign(LINK_COBROKERAGE, request()).statusCode)

    assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
    assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
    val message = smtp.receivedMessages.single()
    assertEquals("John Doe <john.doe@example.com>", message.allRecipients.single().toString())
    assertTrue(message.content.toString().contains("OFF-2026-000205"))
    assertTrue(message.content.toString().contains("/mandates/22/offers-received/5005"))
}

@Test
fun `own inventory goes to the listing agent`() {
    assertEquals(HttpStatus.OK, sign(LINK, request()).statusCode)

    val offer = offerDao.findById(5001).orElseThrow()
    assertEquals(OfferStatus.WITH_AGENT, offer.status)
    assertNotNull(offer.forwardedAt)
    assertNull(offer.transmittedAt)
    assertTrue(smtp.waitForIncomingEmail(5000, 1), "no notification received")
    assertFalse(
        smtp.receivedMessages.any { it.allRecipients.single().toString().contains("owner@example.com") },
        "the signature never e-mails the owner",
    )
}

@Test
fun `an unapproved search mandate leaves the offer buyer-signed`() {
    jdbc.update("UPDATE T_MANDATE SET status = 'CLOSED' WHERE id = 1")

    assertEquals(HttpStatus.OK, sign(LINK, request()).statusCode)

    assertEquals("BUYER_SIGNED", status(5001))
    assertEquals(1, signatureCount(5001))
    assertTrue(forwardedRecorder.events.isEmpty())
}
```

Add the same shape for `an unapproved listing mandate` (`UPDATE T_MANDATE SET status = 'CLOSED' WHERE id = 15`) and `an unpublished listing` (`UPDATE T_LISTING SET status = 'RENTED' WHERE id = 107`). Update `a second sign is refused` — the first sign forwards to `WITH_AGENT`; the second answers `OFFER_NOT_AWAITING_BUYER`, one signature. `sign after a withdrawal` and `sign past the deadline` keep their `WITHDRAWN` / `AWAITING_BUYER` expectations.

- [ ] **Step 4: Run the tests to verify they fail.** `cd modules/ndopify-server && mvn test -Dtest=SignOfferEndpointTest` — expected: the first sign still leaves `BUYER_SIGNED`; no forwarded event.

- [ ] **Step 5: Implement `autoForward` and the single check.** In `OfferHandoffService`:
  - Add `fun autoForward(offer: OfferEntity, now: Date): Boolean` that returns false unless `handoffError(offer) == null`, else saves `offer.copy(status = WITH_AGENT, forwardedAt = now, modifiedAt = now)` and publishes `OfferForwardedEvent(saved.id!!, saved.tenantId!!)`.
  - Add `private fun handoffError(offer): String?` returning `MANDATE_NOT_APPROVED` for a non-APPROVED search mandate, then listing mandate, then `LISTING_NOT_PUBLISHED`; `forward` calls it after the version check and throws `conflict(code)`.
  - Remove the `if (offer.listing.agent.id == offer.mandate.agentId)` branch from `forward`; it always writes `WITH_AGENT` and publishes `OfferForwardedEvent`.
  - Update the KDoc: the signature forwards; the forward is the fallback; no collapse.
  In `OfferAnswerService`:
  - Inject `OfferHandoffService` (no cycle: the handoff service does not depend on the answer service).
  - Change the private `close` to return the saved `OfferEntity`.
  - In `sign`, after `val signed = close(offer, BUYER_SIGNED, SIGNED, now)`, call `handoffService.autoForward(signed, now)`; the signature is already saved, so a failed check leaves it and the `BUYER_SIGNED` state.
  - Update the `sign` KDoc: the signature forwards when the checks pass; the buyer is never refused for the agents' side.

- [ ] **Step 6: Update `ForwardOfferEndpointTest` for the fallback only.**
  - `forwards to the listing agent` stays (6001 → `WITH_AGENT`).
  - Replace `own inventory goes straight to the owner` with `own inventory forwards to the listing agent too`: forward 6002, assert `WITH_AGENT`, `forwardedAt` set, `transmittedAt` null; the forward notification goes to A (agent 20) as the listing agent, so expect one e-mail to `kim.possible@example.com`, not the owner.
  - Keep the second-forward, stale-version, unapproved, unpublished, access, tenant and no-token tests; update the comments to say this is the fallback.

- [ ] **Step 7: Run the focused tests to verify they pass.** `mvn test -Dtest=SignOfferEndpointTest,ForwardOfferEndpointTest` — expected: PASS.

- [ ] **Step 8: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferAnswerService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferHandoffService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/SignOfferEndpointTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/ForwardOfferEndpointTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/event/OfferForwardedEventRecorder.kt \
  modules/ndopify-server/src/test/resources/db/test/offer/AnswerOfferEndpoint.sql \
  modules/ndopify-server/src/test/resources/db/test/offer/HandoffOfferEndpoint.sql
git commit -m "feat(server): the buyer's signature forwards the offer to the listing agent" -m "Refs #552"
```

### Task 3: Server — B sees the offer once it is forwarded

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/domain/OfferStatuses.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferAccessService.kt` (KDoc)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt` (KDoc)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferRepository.kt` (KDoc)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/SearchOfferEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/GetOfferEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/dao/OfferRepositoryTest.kt`
- Test fixture: `modules/ndopify-server/src/test/resources/db/test/offer/OfferReceivedEndpoint.sql` (only if a status change is needed)

**Interfaces:**
- Produces: `OfferStatuses.RECEIVED = setOf(WITH_AGENT, WITH_OWNER, OWNER_APPROVED, OWNER_REFUSED, CLOSED_BY_ACCEPTANCE)`; the listing thread, the direct GET's `LISTING_AGENT` gate and the repository counts all read it.

- [ ] **Step 1: Write the failing tests.**
  In `SearchOfferEndpointTest`, change `lists the offers received on a listing mandate`:

```kotlin
@Test
fun `lists the offers received on a listing mandate`() {
    userId = 12L // B, the listing mandate's agent

    val response = rest.getForEntity("/v1/offers?listing-mandate-id=30", SearchOfferResponse::class.java)

    assertEquals(HttpStatus.OK, response.statusCode)
    val offer = response.body!!.offers.single()
    assertEquals(7002L, offer.id)
    assertEquals("OFF-2026-000301", offer.number)
    assertEquals("Other Customer", offer.customerName)
    assertEquals(OfferSignatureDecision.REFUSED, offer.ownerDecision)
    assertEquals(1L, response.body!!.total)
}
```

Add:

```kotlin
@Test
fun `a buyer-signed offer is not received`() {
    userId = 12L

    val response = rest.getForEntity("/v1/offers?listing-mandate-id=30", SearchOfferResponse::class.java)

    assertTrue(response.body!!.offers.none { it.id == 7001L })
    assertEquals(1L, response.body!!.total)
    assertEquals(HttpStatus.FORBIDDEN, rest.getForEntity("/v1/offers/7001", ErrorResponse::class.java).statusCode)
}
```

Update `an admin reads a listing mandate` to `[7002]`. In `GetOfferEndpointTest`, add:

```kotlin
@Test
fun `B is refused a buyer-signed offer`() {
    userId = 12L

    val response = rest.getForEntity("/v1/offers/7001", ErrorResponse::class.java)

    assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
    assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    assertNoOfferData(rest.getForEntity("/v1/offers/7001", String::class.java).body!!)
}
```

In `OfferRepositoryTest`, add `5006` as a `WITH_AGENT` offer on listing 107 in the `statements`, and change the received expectations:

```kotlin
@Test
fun `received offers on a listing - only the received statuses, newest first`() {
    TenantContext.set(TENANT_ID)

    val offers = dao.findByListingIdAndStatusInOrderByIdDesc(107L, OfferStatuses.RECEIVED, PageRequest.of(0, 10))

    // 5005 (OWNER_APPROVED) and 5006 (WITH_AGENT); 5001 (BUYER_SIGNED) is not received
    assertEquals(listOf(5006L, 5005L), offers.map { it.id })
}

@Test
fun `received offers on a listing - the whole filtered set, not the page`() {
    TenantContext.set(TENANT_ID)

    assertEquals(setOf(5005L, 5006L), dao.findByListingIdAndStatusIn(107L, OfferStatuses.RECEIVED).map { it.id }.toSet())
    assertEquals(2L, dao.countByListingIdAndStatusIn(107L, OfferStatuses.RECEIVED))
}
```

- [ ] **Step 2: Run them to verify they fail.** `mvn test -Dtest=SearchOfferEndpointTest,GetOfferEndpointTest,OfferRepositoryTest` — expected: 7001 still appears, 5001 still counted, B still reads 7001.

- [ ] **Step 3: Change the set and the docs.** In `OfferStatuses.kt`, remove `BUYER_SIGNED` from `RECEIVED`; update its KDoc to say an offer enters B's world at the handoff, not at the signature. Update the KDocs of `OfferAccessService.ensureCanRead` (`LISTING_AGENT` reads only from `WITH_AGENT`), `OfferService.find`/`searchByListingMandate` and `OfferRepository.findByListingIdAndStatusInOrderByIdDesc`.

- [ ] **Step 4: Run the focused tests to verify they pass.** `mvn test -Dtest=SearchOfferEndpointTest,GetOfferEndpointTest,OfferRepositoryTest` — expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/domain/OfferStatuses.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferAccessService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferRepository.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/SearchOfferEndpointTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/GetOfferEndpointTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/dao/OfferRepositoryTest.kt
git commit -m "feat(server): B sees an offer only once it is forwarded" -m "Refs #552"
```

### Task 4: Server — withdrawal to `WITH_AGENT` and B's notification

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferSendService.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferWithdrawnEvent.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferEventListener.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferHandoffService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferHandoffNotifier.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/bot/OfferWithdrawnBotlet.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferWithdrawnMailet.kt`
- Create: `modules/ndopify-server/src/main/resources/mail/offer/withdrawn.mjml`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt` (`withdrawable` adds `WITH_AGENT`)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html` (the with-agent danger zone and its sentence)
- Modify (standing prototype): `modules/ndopify-partner-central/src/main/html/v2/offer/show.html`
- Modify (standing prototype): `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/WithdrawOfferEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferHandoffNotifierTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/bot/OfferWithdrawnBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/OfferWithdrawnMailetTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`

**Interfaces:**
- Consumes: `OfferStatus.WITH_AGENT`, `OfferRepository.findByIdForUpdate`, `OfferHandoffNotifier`'s Telegram/e-mail fallback.
- Produces: `OfferWithdrawnEvent(offerId: Long, tenantId: Long)`; `OfferHandoffService.notifyWithdrawn(offerId: Long): Boolean`; `OfferHandoffNotifier.withdrawn(offer: OfferEntity): Boolean`; `OfferSendService.withdraw` accepts `WITH_AGENT` and publishes the event only when the previous status was `WITH_AGENT`.

- [ ] **Step 1: Write the failing withdrawal tests.** In `WithdrawOfferEndpointTest`, add:

```kotlin
@Test
fun `withdraws an offer with the listing agent`() {
    jdbc.update("UPDATE T_OFFER SET status = 'WITH_AGENT', forwarded_at = NOW() WHERE id = 5005")

    assertEquals(HttpStatus.OK, withdraw(5005).statusCode)
    assertEquals("WITHDRAWN", status(5005))
}

@Test
fun `a withdrawal with the listing agent tells B`() {
    jdbc.update("UPDATE T_OFFER SET status = 'WITH_AGENT', forwarded_at = NOW() WHERE id = 5005")

    assertEquals(HttpStatus.OK, withdraw(5005).statusCode)
    assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
    assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
    val message = smtp.receivedMessages.single()
    assertEquals("John Doe <john.doe@example.com>", message.allRecipients.single().toString())
    assertTrue(message.content.toString().contains("OFF-2026-000205"))
}

@Test
fun `an offer with the owner is not withdrawable`() {
    jdbc.update("UPDATE T_OFFER SET status = 'WITH_OWNER', transmitted_at = NOW() WHERE id = 5005")

    assertRefused(withdraw(5005), HttpStatus.CONFLICT, ErrorCode.OFFER_NOT_WITHDRAWABLE, 5005, "WITH_OWNER")
}
```

Keep `withdraw after a signature by the buyer is still allowed`, the second withdrawal, draft, expired, refused, access, tenant, unknown and no-token tests.

In `OfferHandoffNotifierTest`, add the three `withdrawn` cases mirroring `forwarded`:

```kotlin
@Test
fun `a withdrawn offer e-mails an unlinked agent`() {
    doReturn(null).whenever(telegramService).chatId(30L)

    assertTrue(notifier.withdrawn(offer))

    verify(mailet).send(offer, agent)
    verifyNoInteractions(botlet)
}
```

Use an `OfferWithdrawnBotlet` / `OfferWithdrawnMailet` mock in the test (the notifier's constructor gains them). In `OfferWithdrawnBotletTest` / `OfferWithdrawnMailetTest`, assert the message names the offer number, says the buyer's agent withdrew it, and carries no buyer contact or figure (`listOf("150", "180", "FCFA", "+237", "customer@example.com")`); for the e-mail, assert the subject names the offer. In `OfferViewsTest`, add `a with-agent offer is withdrawable` and `a with-owner offer is not`. In `OfferTemplateTest`, add `a with-agent offer keeps Retirer l'offre in the danger zone` and `a with-owner offer has no danger zone`.

- [ ] **Step 2: Run them to verify they fail.** `mvn test -Dtest=WithdrawOfferEndpointTest,OfferHandoffNotifierTest,OfferViewsTest,OfferTemplateTest` — expected: `WITH_AGENT` still refused; no notification.

- [ ] **Step 3: Implement the transition.**
  - `OfferWithdrawnEvent.kt`: one `data class` with `offerId` and `tenantId`, KDoc: published by `OfferSendService.withdraw` when a `WITH_AGENT` offer is withdrawn; its listener is after-commit.
  - `OfferSendService.withdraw`: inject nothing new (the event publisher is already there); compute `val previous = OfferStatuses.status(offer, now)`; allow `AWAITING_BUYER`, `BUYER_SIGNED`, `WITH_AGENT`; after the save, `if (previous == OfferStatus.WITH_AGENT) eventPublisher.publishEvent(OfferWithdrawnEvent(saved.id!!, saved.tenantId!!))`.
  - `OfferEventListener`: add `onWithdrawn`, set up exactly like `onForwarded`, calling `handoffService.notifyWithdrawn(event.offerId)`; log only ids.
  - `OfferHandoffService.notifyWithdrawn`: load the offer, return false unless `status == WITHDRAWN` and `forwardedAt != null`; call `notifier.withdrawn(offer)`.
  - `OfferHandoffNotifier.withdrawn`: same channel selection as `forwarded` (Telegram when linked, e-mail otherwise, any transport failure falls back to e-mail); log only the offer id.
  - `OfferWithdrawnBotlet` / `OfferWithdrawnMailet` / `withdrawn.mjml`: the copy from the approved prototype, e.g. *L'offre n° {number} a été retirée par l'agent de l'acheteur. Vous n'avez plus à la transmettre au propriétaire.* The e-mail subject names the offer; no buyer contact, no figure. The mailet resolves the tenant's `partnerCentralUrl` for a link to the listing mandate's *Offres reçues* only if the existing forward mail does; otherwise no link.
  - Update the `withdraw` KDoc with the new status and error order.

- [ ] **Step 4: Implement the A-page withdrawal.** In `OfferViews.kt`, `withdrawable` adds `OfferStatus.WITH_AGENT -> true`; in `templates/offer/show.html`, the with-agent panel sentence becomes the approved *Vous pouvez encore la retirer tant qu'elle n'est pas chez le propriétaire.* and the danger zone already renders on `offer.withdrawable`; the `with-owner` state keeps no zone. Update the `v2/offer/show.html` + `partner-central.js` states the same way.

- [ ] **Step 5: Run the focused tests to verify they pass.** `mvn test -Dtest=WithdrawOfferEndpointTest,OfferHandoffNotifierTest,OfferWithdrawnBotletTest,OfferWithdrawnMailetTest` and, in Partner Central, `mvn test -Dtest=OfferViewsTest,OfferTemplateTest` — expected: PASS.

- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server \
  modules/ndopify-server/src/main/resources/mail/offer/withdrawn.mjml \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt \
  modules/ndopify-partner-central/src/main/resources/templates/offer/show.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt \
  modules/ndopify-partner-central/src/main/html/v2/offer/show.html \
  modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js
git commit -m "feat(server): withdraw a forwarded offer and tell the listing agent" -m "Refs #552"
```

### Task 5: B's received page — drop the buyer-signed state and the local set

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferView.kt` (KDoc)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferControllerTest.kt`
- Modify (standing prototype): `modules/ndopify-partner-central/src/main/html/v2/offer/received.html`
- Modify (standing prototype): `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`
- Modify (standing prototype): `modules/ndopify-partner-central/src/main/html/v2/README.md`

**Interfaces:**
- Consumes: the server's 403 for a `BUYER_SIGNED` offer; `ReceivedOfferView.STATES` without `BUYER_SIGNED`.
- Produces: `ReceivedOfferController` without its `RECEIVED` constant or the `offer.status !in RECEIVED` gate; `ReceivedOfferViews.STATES` maps `WITH_AGENT` to `to-send` and has no `buyer-signed`; `templates/offer/received.html` has no `buyer-signed` block.

- [ ] **Step 1: Write the failing tests.** In `ReceivedOfferViewsTest`, delete `a buyer-signed offer is read-only until the listing's agent receives it` and add:

```kotlin
@Test
fun `a buyer-signed offer has no received state`() {
    val view = ReceivedOfferViews.of(
        OfferFixtures.SIGNED_OFFER,
        203,
        OfferFixtures.RENTAL,
        OfferFixtures.LOCATIONS,
        FORMATTER,
        actor = true,
    )

    assertEquals("other", view.state)
    assertFalse(view.transmittable)
    assertFalse(view.relayable)
}
```

In `ReceivedOfferTemplateTest`, add:

```kotlin
@Test
fun `a buyer-signed offer has no dedicated panel`() {
    doReturn(OfferFixtures.SIGNED_OFFER).whenever(offerClient).get(8002)

    val page = render(get("/mandates/203/offers-received/8002"))

    assertNull(page.selectFirst("[data-received-state] h2"))
}
```

In `ReceivedOfferControllerTest`, keep the existing denied test and remove any test that asserts the controller's local `RECEIVED` gate; the server's 403 is the gate. If the test currently simulates a `BUYER_SIGNED` offer returned by the client, change it to a 403 and assert the denied view.

- [ ] **Step 2: Run them to verify they fail.** `cd modules/ndopify-partner-central && mvn test -Dtest=ReceivedOfferViewsTest,ReceivedOfferTemplateTest,ReceivedOfferControllerTest` — expected: the `buyer-signed` state still exists.

- [ ] **Step 3: Remove the local set and the state.**
  - `ReceivedOfferController`: delete the `RECEIVED` companion set and the `offer.status !in RECEIVED` condition; the server's 403 is the gate. Keep the `listing.mandateId != mandate.id` check. Remove the now-unused `OfferStatus` import.
  - `ReceivedOfferViews`: remove `OfferStatus.BUYER_SIGNED to "buyer-signed"` from `STATES`; fold the `dateLine` branch to `OfferStatus.WITH_AGENT ->`. Update the KDoc: B receives an offer only once A forwards it.
  - `templates/offer/received.html`: delete the `received.state == 'buyer-signed'` block and update the denied sentence to say the offer was not forwarded to the listing's agent.
  - Update the `ReceivedOfferController`/`ReceivedOfferView` KDocs.

- [ ] **Step 4: Run the focused tests to verify they pass.** `mvn test -Dtest=ReceivedOfferViewsTest,ReceivedOfferTemplateTest,ReceivedOfferControllerTest` — expected: PASS.

- [ ] **Step 5: Port the standing prototype.** In `v2/offer/received.html` and `v2/assets/js/partner-central.js`, remove the buyer-signed state from the received page and its scripts; the received set starts at `WITH_AGENT`; the empty copy says the buyer's agent forwards the offer. The approved `offer-b.html` has no pre-forward state. Update `v2/README.md`.

- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferController.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferView.kt \
  modules/ndopify-partner-central/src/main/resources/templates/offer/received.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferControllerTest.kt \
  modules/ndopify-partner-central/src/main/html/v2/offer/received.html \
  modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js \
  modules/ndopify-partner-central/src/main/html/v2/README.md
git commit -m "feat(npc): show B an offer only once it is forwarded" -m "Refs #552"
```

### Task 6: PRD-001, the module record and the full verification

**Files:**
- Modify: `docs/prd/001-offer-process/README.md`
- Modify: `modules/ndopify-server/CLAUDE.md` (the one `offer` domain summary line)
- Modify: `modules/ndopify-partner-central/CLAUDE.md` only if a sentence it carries is now false; otherwise leave it (DOC-3)
- Modify: `modules/ndopify-server/src/main/kotlin/.../offer/server/**` KDocs if Task 2–4 left a stale sentence (they are part of those commits; this task checks the diff)
- Verify: both modules

**Interfaces:**
- Consumes: Tasks 1–5's behaviour.
- Produces: PRD-001's decisions 9, 11 and 12, scope item 4, §6 *Relay* and §7 matching the shipped behaviour; the module record no longer says the signature leaves the offer on A's side.

- [ ] **Step 1: Update PRD-001.**
  - Scope item 4: *Buyer signs with link and code; the signature forwards the offer to the listing's agent (A keeps the manual forward only when a handoff check fails); a refusal returns the offer to A, editable.*
  - §6 *Relay*: *The buyer's signature sends the offer to B (or, when a handoff check fails, A sends it on) → B e-mails the owner a link…*
  - §7: *B sees an offer once the buyer's agent has forwarded it; …*
  - Decision 9: *B → owner stays manual; the buyer's signature forwards the offer to B, because A already chose to submit it. The agents call before the offer is sent; the signature is a click with no decision behind it. `offre` is the buyer's, the agent's mandate offer is `mandat proposé`.* Alternatives rejected: *A manual A→B click after the signature; one word for both.*
  - Decision 11: *A buyer-signed offer is locked: the signature forwards it to B; until it reaches the owner, A may only forward it (when the automatic forward failed) or withdraw it. Changing a term needs a new offer, signed again by the buyer.*
  - Decision 12: *When A is also B (own inventory), the signature also leaves the offer with B; A transmits it from the listing mandate's *Offres reçues* like any B. No collapse to `WITH_OWNER`, no self-acceptance; the buyer-signed terms stay read-only.*
  - Do not add a new decision for #534's count; the received set is defined here, the count is #534's.

- [ ] **Step 2: Update the server's domain summary.** In `modules/ndopify-server/CLAUDE.md`, change the `offer` line to: *an offer on an ACCEPTED match: the buyer's signature forwards it to the listing's agent, who relays it to the owner; an acceptance puts both mandates *Sous offre*.* Keep the file within its 300-line budget (replace the line, do not append).

- [ ] **Step 3: Check the module record.** Read `modules/ndopify-partner-central/CLAUDE.md`'s offer rows; if a sentence still says A forwards a signed offer or B sees it from the signature, delete or correct it in place. Its page table (`OfferController`: draft, send, forward, transmit, relay, withdraw, close or delete) still describes the routes; the received row still says transmit/relay. No new feature narration.

- [ ] **Step 4: Run the full verification.**
  - `cd modules/ndopify-partner-central && mvn verify` — expected: PASS (ktlint, the offer tests, the bundle, the JaCoCo gate; no MySQL).
  - `cd modules/ndopify-server && mvn verify` — expected: PASS with a local MySQL (the endpoint tests' `TestRestTemplate`); if MySQL is unavailable, run the focused suite from Tasks 2–4 and say so in the PR.
  - `git diff --stat origin/main` (from the worktree root) shows only the files this plan names; no DTO, migration, `ndopify-web-core`, `ndopify-esignature` or `ndopify-web` change.

- [ ] **Step 5: Commit.**

```bash
git add docs/prd/001-offer-process/README.md modules/ndopify-server/CLAUDE.md
# plus modules/ndopify-partner-central/CLAUDE.md only if Step 3 changed it
git commit -m "docs(prd): the signature forwards the offer to B" -m "Refs #552"
```

## Definition of Done

- [ ] AC "the signature forwards": the buyer's signature on an approved/published offer leaves it `WITH_AGENT` with `forwardedAt`, records the signature, tells A once and tells B once after the commit (Task 2).
- [ ] AC "own inventory is no longer special": the signature leaves it `WITH_AGENT`; A opens the received page and transmits from there; no owner e-mail from the signature; the forward no longer collapses (Tasks 1, 2).
- [ ] AC "checks at signing": the search mandate, listing mandate and listing checks run at signing; a failure records the signature and leaves `BUYER_SIGNED` with the page's reason; the buyer is never refused (Tasks 1, 2).
- [ ] AC "withdrawal moves": `AWAITING_BUYER`, `BUYER_SIGNED` and `WITH_AGENT` are withdrawable; a `WITH_AGENT` withdrawal tells B and leaves B's thread; `WITH_OWNER` is not; A's page/thread show *Retirée* (Tasks 1, 4).
- [ ] AC "Partner Central": A's fallback is the only `signed` state; the automatic success is *Chez l'agent du bien*; the own-inventory link replaces `signed-own`; the danger zone stops at `WITH_AGENT` (Tasks 1, 4).
- [ ] AC "B sees an offer once it is forwarded": `RECEIVED` starts at `WITH_AGENT`; B's thread, GET and count exclude a buyer-signed offer; the Partner Central copy and buyer-signed state are gone (Tasks 3, 5).
- [ ] AC "docs and prototypes": PRD-001 and the module record follow; the approved prototype is ported to production and the standing prototype (Tasks 1, 4, 5, 6).
- [ ] The full `mvn verify` passes for both modules (or the server's focused suite is run and the MySQL gap named in the PR); no production file outside the plan is touched; no DTO or migration.
