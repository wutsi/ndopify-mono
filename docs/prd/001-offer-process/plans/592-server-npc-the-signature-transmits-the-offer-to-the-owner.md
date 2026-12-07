# The Buyer's Signature Transmits the Offer to the Owner — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The buyer's signature moves a signed offer straight to the owner (`WITH_OWNER`): the owner gets his link, B is told that the offer was transmitted (not that he must transmit it), and B's manual transmit remains only when a handoff check fails and A sends the offer on.

**Architecture:** `ndopify-server` owns the transition: `OfferAnswerService.sign` calls `OfferHandoffService.autoTransmit`, which reuses the three handoff checks, grants the owner's access, sets `WITH_OWNER`/`transmittedAt`/the owner deadline and publishes the owner's e-mail event plus one B notification. The B notification reuses the existing event/listener/notifier/mailet/botlet pattern: the handoff event gains a `toOwner` flag and the existing forwarded message carries two bodies. `ndopify-partner-central` only changes B's and A's copy and keeps #590's danger zone as the refusal's only place. No DTO, endpoint, error code, migration or other module changes.

**Tech Stack:** Kotlin, Spring Boot, Spring Data JPA, Spring events and `@TransactionalEventListener`, Thymeleaf 3, MJML/mustache mail templates, JUnit 5 with `kotlin.test` and `mockito-kotlin`, jsoup on the real Thymeleaf render, MySQL for the server endpoint tests.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/592 — the enriched story (its *Context*, *Acceptance criteria*, *Dependencies*, *Risks*, *Assumptions* and *Prototype* sections) is the design artifact. The approved prototype is the baseline to port, never to redesign:

- [PRD-001 — Offers on a mandate](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/README.md) — §4, §5.4–5.5, §6 *Buyer signs / Relay / Follow*, §7, decisions 12 and 14;
- [prototype/offer-b.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/offer-b.html) — `with-owner` default, `to-send*` fallback, `denied`/`unknown`/`unavailable`;
- [prototype/offer-a.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/offer-a.html) — `with-owner`/`with-owner-own` normal, `signed*`/`with-b*` fallback;
- [prototype/mandate-listing.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/mandate-listing.html) — the *Offres reçues* thread, its intro, its empty copy and its fallback state;
- [prototype/README.md](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/README.md) — the #592 story record, including the two notification texts. It builds on #590's approved danger zone.

**Dependency and sequencing.** #592 is blocked by [#590](https://github.com/wutsi/ndopify-mono/issues/590) and ships after it. Start from `main` with #590 merged; if `templates/offer/received.html` has no `section[data-received-danger]`, stop and report. This plan never moves, rewords, duplicates or re-hosts #590's danger zone: the refusal stays the page's last section in every relayable state (`to-send`, `forward-error`, `with-owner`, `expired` and the sale variants), once, with the approved heading, sentence, one `btn--danger` link and the form opening in that section. #591's approved listing comparison is already in the PRD prototype (`L'annonce`, the form's asks and deltas) and may already be ported into the standing prototype and `offer/show.html`/`offer-form.html`; this plan keeps it whole and changes only the states and copy it names. #589 may add the relay form's warning first; this plan touches the relay form's placement nowhere and its inner content not at all. #591 is not a prerequisite; whichever of #589/#591 lands second rebases.

## Global Constraints

- **Modules:** `modules/ndopify-server` and `modules/ndopify-partner-central`, plus the approved PRD prototype (already committed by this groom) and the standing prototype under `src/main/html/v2/`. No `ndopify-dto`, `ndopify-web-core`, `ndopify-esignature`, `ndopify-web`, `pom.xml` or migration change; `Shared code: none`, no release.
- **SOC-1, SOC-2, SOC-4:** the handoff checks and the transition stay in `OfferHandoffService`; the signature evidence stays in `OfferAnswerService`; the controller maps HTTP to the service and its view; a template computes no business rule. The B notification is one notifier/mailet/botlet path, reused for both messages.
- **DRY-1, DRY-2:** the three handoff checks exist once (`OfferHandoffService.handoffError`); the received statuses exist once (`OfferStatuses.RECEIVED`); the notification's routing exists once (`OfferHandoffNotifier.handedOff(offer, toOwner)`); no page keeps a copy of the server's status set.
- **KISS-1, KISS-5:** follow the existing event → after-commit listener → notifier → mailet/botlet pattern; one `toOwner` flag, no second event pipeline, no new dependency, no feature flag.
- **YAGNI-1, YAGNI-2:** no DTO field, endpoint, error code or migration; no backfill of existing `BUYER_SIGNED`/`WITH_AGENT` offers; no owner-e-mail pre-check (customers always carry an e-mail, and `transmit` already behaves this way); no new view field to tell own inventory apart.
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-7:** write the failing test first, assert the observable behaviour through the public surface (HTTP status, persisted status, e-mail recipient and body, rendered HTML), use `kotlin.test` assertions and `mockito-kotlin`; every changed sign, forward, transmit and notification path is a regression.
- **DOC-2, DOC-3, DOC-4:** update the KDocs whose rules the change makes false (`OfferHandoffService`, `OfferAnswerService.sign`, `OfferStatuses.RECEIVED`, `OfferAccessService`, `OfferTransmittedEvent`, `OfferHandedOffEvent`, `OfferHandoffNotifier`, the two mailet/botlet KDocs, `ReceivedOfferController`, `ReceivedOfferViews`, `OfferRules`, `OfferViews`) and the touched template header comments; feature behaviour never goes into `CLAUDE.md`; French UI, English code and docs.
- **AUTH-2, AUTH-3, AUTH-4:** the server still enforces every access check — the buyer/owner on the link, the listing agent on the received offer, A on the fallback forward; the signature grants the owner's e-signature access exactly as a manual transmit does; nobody else acts.
- **TRUST-1, TRUST-2:** Partner Central renders what ndopify-server returns; it never derives the offer's status, the handoff result or the owner's answer locally.
- **TEN-2, TEN-3:** both new events carry the offer's `tenantId`; the after-commit listeners set and clear `TenantContext` and the KV logger, exactly like `onSent`/`onAnswered`.
- **SEC-4, SEC-5, PRIV-2, PRIV-7, PRIV-13, PRIV-19:** the new notification names the buyer, the offer and the property only — never an amount, a document, a contact, an IP address, a salt or a hash; the prototype and fixtures stay synthetic.
- **API-3, API-4:** the offer DTOs, endpoints and error codes are unchanged; `OFFER_NOT_WITH_AGENT`, `OFFER_NOT_BUYER_SIGNED`, `OFFER_NOT_RELAYABLE`, `MANDATE_NOT_APPROVED`, `LISTING_NOT_PUBLISHED` keep their meanings.
- **DATA-3:** no migration; `forwardedAt`, `transmittedAt`, `ownerDeadline` and every status already exist.
- **OPS-7, OPS-8:** every event is published in the transition's transaction and handled after its commit; a rolled-back signature sends nothing, and a duplicate notification is the existing at-least-once behaviour.
- **WEB-1, WEB-2, WEB-3, A11Y-1, A11Y-3, A11Y-8, DS-1, DS-2, DS-6:** server-rendered pages, existing components and tokens only, no new CSS, one column at 390 px and 200 % zoom, the anchor and headings unchanged, no empty section and no disabled `btn--danger`. #590's danger zone keeps its placement and copy verbatim; #591's listing comparison keeps its sections and form; the fallback's `to-send` panel keeps only its sentence and *Transmettre au propriétaire*.

## Review Focus

1. **A failed check still records the signature and sends nothing the handoff should not send.** The signature is written before `autoTransmit`; a check failure must leave `BUYER_SIGNED` with no `transmittedAt`, no owner e-mail and no "transmise au propriétaire" message, and A must still be able to forward. Pinned by Task 2's three failed-check tests and their e-mail assertions.
2. **B is told exactly once on the automatic path, and never on the manual transmit.** `autoTransmit` publishes both the owner e-mail event and the handoff notification; `forward` (the fallback) publishes the notification with `toOwner = false`; `transmit` (B's own action) publishes only the owner's e-mail. Pinned by Task 1's notifier tests and Task 2's endpoint tests.
3. **The notification reports the wrong destination.** A `toOwner = true` message that still says "elle vous attend pour être transmise", or a fallback that says it reached the owner, misleads B. Pinned by the mailet and botlet tests' exact copy.
4. **#590's danger zone moves, duplicates or gets re-hosted.** The B page task changes the `to-send` panel sentence only; the refusal stays the page's last section, once, with the approved heading/sentence/link, in every relayable state. Pinned by #590's `ReceivedOfferTemplateTest` cases and the diff's file list (no relay markup is removed or added in Task 4).
5. **The received thread promises a forward that no longer happens.** The intro/empty copy must say the offer appears when the buyer signs it; `next` stays only for the `WITH_AGENT` fallback. Pinned by Task 5's `MandateTemplateTest` assertions and `ReceivedOfferViewsTest`.
6. **The shared `to-send` copy lies on own inventory.** `offer/received.html` serves B and A on his own listing; the sentence must not say "the buyer's agent sent it to you". Pinned by Task 4's copy and the own-inventory controller/template fixtures.
7. **A's own-inventory fallback still reads as if nothing failed.** The `with-agent` panel must name the failed automatic hand-off and keep *Ouvrir l'offre reçue*. Pinned by Task 6's `OfferTemplateTest`.

---

### Task 1: Server — B's handoff notification learns where the offer went

The event that tells B a buyer-signed offer was handed on gains a destination flag. No transition changes yet: the automatic forward still leaves the offer `WITH_AGENT` and both callers publish `toOwner = false`, so the endpoint behaviour and its tests stay as they are.

**Files:**
- Rename: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferForwardedEvent.kt` → `OfferHandedOffEvent.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferEventListener.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferHandoffService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferHandoffNotifier.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferForwardedMailet.kt`
- Modify: `modules/ndopify-server/src/main/resources/mail/offer/forwarded.mjml`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/bot/OfferForwardedBotlet.kt`
- Rename/test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/event/OfferForwardedEventRecorder.kt` → `OfferHandedOffEventRecorder.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferHandoffNotifierTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/OfferForwardedMailetTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/bot/OfferForwardedBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/AbstractAnswerOfferEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/SignOfferEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/ForwardOfferEndpointTest.kt`

**Interfaces:**
- Consumes: the existing `OfferForwardedEvent`/`OfferEventListener`/`OfferHandoffNotifier`/`OfferForwardedMailet`/`OfferForwardedBotlet` pipeline and the after-commit listener setup.
- Produces:
  - `OfferHandedOffEvent(offerId: Long, tenantId: Long, toOwner: Boolean)`;
  - `OfferEventListener.onHandedOff(event: OfferHandedOffEvent)`;
  - `OfferHandoffService.notifyHandedOff(offerId: Long, toOwner: Boolean): Boolean`;
  - `OfferHandoffNotifier.handedOff(offer: OfferEntity, toOwner: Boolean): Boolean`;
  - `OfferForwardedMailet.send(offer: OfferEntity, buyer: CustomerEntity, agent: AgentEntity, toOwner: Boolean = false)`;
  - `OfferForwardedBotlet.send(offer: OfferEntity, buyer: CustomerEntity, agent: AgentEntity, chatId: Long, toOwner: Boolean = false)`.

- [ ] **Step 1: Write the failing notifier tests.** In `OfferHandoffNotifierTest`, replace the `forwarded` calls with `handedOff(offer, toOwner)` and add the destination cases:

```kotlin
@Test
fun `a transmitted offer e-mails the flag to an unlinked agent`() {
    doReturn(null).whenever(telegramService).chatId(30L)

    assertTrue(notifier.handedOff(offer, toOwner = true))

    verify(mailet).send(offer, buyer, agent, toOwner = true)
    verifyNoInteractions(botlet)
}

@Test
fun `a linked agent gets the destination flag`() {
    doReturn(1000L).whenever(telegramService).chatId(30L)

    assertTrue(notifier.handedOff(offer, toOwner = false))

    verify(botlet).send(offer, buyer, agent, 1000L, toOwner = false)
    verifyNoInteractions(mailet)
}
```

- [ ] **Step 2: Write the failing mailet and botlet tests.** In `OfferForwardedMailetTest`:

```kotlin
@Test
fun `a transmitted offer says it reached the owner`() {
    mailet.send(offer, buyer, agent, toOwner = true)

    val body = captured().body
    assertTrue(body.contains("a été transmise à votre propriétaire"))
    assertTrue(body.contains("Suivez sa réponse"))
    assertFalse(body.contains("vous attend pour être transmise"))
    assertTrue(body.contains("https://partner.ndopify.com/mandates/20/offers-received/6001"))
}

@Test
fun `the fallback still asks for the transmission`() {
    mailet.send(offer, buyer, agent, toOwner = false)

    assertTrue(captured().body.contains("Elle vous attend pour être transmise au propriétaire."))
}
```

In `OfferForwardedBotletTest`:

```kotlin
@Test
fun `a transmitted offer says so`() {
    botlet.send(offer, buyer, agent, 1000L, toOwner = true)

    assertEquals(
        "📥 Synthetic Customer a signé l'offre n° OFF-2026-000200 : Synthetic apartment 120. " +
            "Elle a été transmise au propriétaire.",
        text(),
    )
}

@Test
fun `the fallback keeps today's text`() {
    botlet.send(offer, buyer, agent, 1000L, toOwner = false)

    assertEquals(
        "📥 Synthetic Customer a signé l'offre n° OFF-2026-000200 : Synthetic apartment 120",
        text(),
    )
}
```

- [ ] **Step 3: Run the tests to verify they fail.** `cd modules/ndopify-server && mvn test -Dtest=OfferHandoffNotifierTest,OfferForwardedMailetTest,OfferForwardedBotletTest` — expected: compilation failures on `handedOff` and the new `toOwner` parameters.

- [ ] **Step 4: Rename the event and the recorder, and thread the flag.** Rename the event class to `OfferHandedOffEvent` with `val toOwner: Boolean`; update its KDoc to say it is published when the buyer's signature hands the offer on, straight to the owner (`toOwner = true`) or to B when a handoff check failed (`toOwner = false`). Rename `OfferForwardedEventRecorder` to `OfferHandedOffEventRecorder` (its list and listener follow) and the base-test field `forwardedRecorder` to `handedOffRecorder`; update `SignOfferEndpointTest` and `ForwardOfferEndpointTest` references. Rename `OfferEventListener.onForwarded` to `onHandedOff` and pass `event.toOwner` to `handoffService.notifyHandedOff`. In `OfferHandoffService`, rename `notifyForwarded(offerId)` to `notifyHandedOff(offerId, toOwner)`, gate on `WITH_OWNER` when `toOwner` and `WITH_AGENT` otherwise, and make `autoForward`/`forward` publish `OfferHandedOffEvent(..., toOwner = false)`. In `OfferHandoffNotifier`, rename `forwarded(offer)` to `handedOff(offer, toOwner)` and pass the flag to the botlet/mailet (with the existing Telegram → e-mail fallback).

- [ ] **Step 5: Give the e-mail and Telegram message the second body.** In `mail/offer/forwarded.mjml`, keep the existing body for `{{^transmitted_to_owner}}` and add the transmitted sentence for `{{#transmitted_to_owner}}`:

```html
<mj-preview>Offre {{offer_number}} · {{buyer_name}} a signé, {{#transmitted_to_owner}}transmise au
    propriétaire{{/transmitted_to_owner}}{{^transmitted_to_owner}}à transmettre au propriétaire{{/transmitted_to_owner}}</mj-preview>
```

```html
<mj-text>
    <strong>{{buyer_name}}</strong> a signé l'offre n° <strong>{{offer_number}}</strong> pour le bien
    <strong>{{listing_title}}</strong>.
    {{#transmitted_to_owner}}Elle a été transmise à votre propriétaire, qui répond depuis le lien reçu par e-mail.
    Suivez sa réponse.{{/transmitted_to_owner}}
    {{^transmitted_to_owner}}Elle vous attend pour être transmise au propriétaire.{{/transmitted_to_owner}}
</mj-text>
```

Pass `"transmitted_to_owner" to toOwner` in the mailet's context. The e-mail subject stays the listing-mandate conversation's (`AgentConversationService`), never a new one: the prototype's message title becomes this preview line. In `OfferForwardedBotlet`, append `. Elle a été transmise au propriétaire.` when `toOwner`, and keep today's exact text otherwise.

- [ ] **Step 6: Run the focused tests to verify they pass.** `cd modules/ndopify-server && mvn test -Dtest=OfferHandoffNotifierTest,OfferForwardedMailetTest,OfferForwardedBotletTest,ForwardOfferEndpointTest,SignOfferEndpointTest` — expected: PASS; the sign endpoint still reaches `WITH_AGENT` and two e-mails (the A answer and the B forward).

- [ ] **Step 7: Update the KDocs** of `OfferHandoffNotifier`, `OfferForwardedMailet` and `OfferForwardedBotlet`: one path, two destinations, the e-mail on the listing-mandate conversation, no figure/document/contact.

- [ ] **Step 8: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer \
        modules/ndopify-server/src/main/resources/mail/offer/forwarded.mjml \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer
git commit -m "feat(server): tell B where the buyer's signature handed the offer" -m "Refs #592"
```

### Task 2: Server — the signature transmits the offer to the owner

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferHandoffService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferAnswerService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/domain/OfferStatuses.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferAccessService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferTransmittedEvent.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/SignOfferEndpointTest.kt`

**Interfaces:**
- Consumes: `OfferRepository.findByIdForUpdate`, `MandateService.findById`, `CustomerService.findById`, `ContractSignerService.grantAccess`, `OfferHandoffService.handoffError`, `OfferTransmittedEvent`, `OfferHandedOffEvent(..., toOwner = true)`.
- Produces: `OfferHandoffService.autoTransmit(offer: OfferEntity, now: Date): Boolean` — the three checks, then `WITH_OWNER`, `transmittedAt`, `ownerDeadline`, the owner's access and the two after-commit events; `false` with no write when a check fails. `OfferAnswerService.sign` calls it after recording the signature.

- [ ] **Step 1: Rewrite the sign endpoint tests to the new contract.** In `SignOfferEndpointTest`:

```kotlin
@Test
fun `the signature transmits the offer to the owner`() {
    val response = sign(LINK, request(contentHash = CONTENT_HASH.uppercase()))

    assertEquals(HttpStatus.OK, response.statusCode)
    val offer = offerDao.findById(5001).orElseThrow()
    assertEquals(OfferStatus.WITH_OWNER, offer.status)
    assertNotNull(offer.transmittedAt)
    assertNull(offer.forwardedAt)
    assertNotNull(offer.ownerDeadline)
    assertTrue(handedOffRecorder.events.single { it.offerId == 5001L }.toOwner)
}
```

Keep the evidence/signature assertions of the existing `signs with the evidence` test and make them follow this status. Replace `the search agent hears the answer, the listing agent the forward` with:

```kotlin
@Test
fun `the search agent hears the answer, the listing agent the transmission and the owner his link`() {
    assertEquals(HttpStatus.OK, sign(LINK_COBROKERAGE, request()).statusCode)
    sign(LINK_COBROKERAGE, request()) // The second tap: refused, nobody told again

    assertTrue(smtp.waitForIncomingEmail(5000, 3), "A, B and the owner should be told")
    assertFalse(smtp.waitForIncomingEmail(1000, 4), "only three emails expected")
    val answered = smtp.receivedMessages.single { it.allRecipients.single().toString().contains("kim.possible") }
    assertTrue(answered.content.toString().contains("Bonne nouvelle"))
    val handedOff = smtp.receivedMessages.single { it.allRecipients.single().toString().contains("john.doe") }
    assertTrue(handedOff.content.toString().contains("Elle a été transmise à votre propriétaire"))
    assertTrue(handedOff.content.toString().contains("/mandates/22/offers-received/5005"))
    assertFalse(handedOff.content.toString().contains("170 000"))
    val owner = smtp.receivedMessages.single { it.allRecipients.single().toString().contains("cobroker.owner") }
    assertTrue(owner.content.toString().contains("https://sign.ndopify.com/offers/"))
}
```

Replace `own inventory goes to the listing agent` with:

```kotlin
@Test
fun `own inventory transmits to the owner like any other offer`() {
    assertEquals(HttpStatus.OK, sign(LINK, request()).statusCode)

    val offer = offerDao.findById(5001).orElseThrow()
    assertEquals(OfferStatus.WITH_OWNER, offer.status)
    assertNotNull(offer.transmittedAt)
    assertNull(offer.forwardedAt)
    // A is also the listing's agent: the answer and the hand-off reach her, and the owner gets his link
    assertTrue(smtp.waitForIncomingEmail(5000, 3), "the answer, the hand-off and the owner's link expected")
    assertTrue(
        smtp.receivedMessages.any { it.allRecipients.single().toString().contains("customer@example.com") },
        "the owner is e-mailed the offer's link",
    )
}
```

In each of the three failed-check tests, keep `assertEquals("BUYER_SIGNED", status(5001))`, `assertEquals(1, signatureCount(5001))`, `assertTrue(handedOffRecorder.events.isEmpty())`, and add:

```kotlin
assertFalse(
    smtp.receivedMessages.any { it.allRecipients.single().toString().contains("customer@example.com") },
    "a failed hand-off never e-mails the owner",
)
```

- [ ] **Step 2: Run the tests to verify they fail.** `cd modules/ndopify-server && mvn test -Dtest=SignOfferEndpointTest` — expected: FAIL on `WITH_AGENT` versus `WITH_OWNER` and on the missing owner e-mail.

- [ ] **Step 3: Implement `autoTransmit` and call it from `sign`.** Rename `autoForward` to `autoTransmit`; keep `handoffError` as the only check. On success:

```kotlin
val listingMandate = mandateService.findById(offer.listing.mandate.id ?: -1)
val owner = customerService.findById(listingMandate.customerId)
signerService.grantAccess(owner.party.id ?: -1, owner.party.email)
val saved = dao.save(
    offer.copy(
        status = OfferStatus.WITH_OWNER,
        transmittedAt = now,
        ownerDeadline = ownerDeadline(now),
        modifiedAt = now,
    )
)
eventPublisher.publishEvent(OfferTransmittedEvent(offerId = saved.id!!, tenantId = saved.tenantId!!))
eventPublisher.publishEvent(OfferHandedOffEvent(offerId = saved.id!!, tenantId = saved.tenantId!!, toOwner = true))
return true
```

`OfferAnswerService.sign` calls `handoff.autoTransmit(signed, now)` after `close(...)`; a `false` return changes nothing (the signature and `BUYER_SIGNED` stay). `forward` keeps publishing `OfferHandedOffEvent(..., toOwner = false)`, and `transmit` keeps publishing only `OfferTransmittedEvent` (B acted; he needs no notification).

- [ ] **Step 4: Run the tests to verify they pass.** `cd modules/ndopify-server && mvn test -Dtest=SignOfferEndpointTest,ForwardOfferEndpointTest,TransmitOfferEndpointTest,GetOfferEndpointTest,OfferHandoffNotifierTest` — expected: PASS, including the existing buyer-signed 403 that keeps a fallback offer out of B's read (story AC 6).

- [ ] **Step 5: Update the KDocs.**
  - `OfferHandoffService`: the class doc and `autoTransmit` say the signature transmits to the owner, own inventory included; `forward` and `transmit` are the fallback; the errors and lock order are unchanged.
  - `OfferAnswerService.sign`: the signature publishes `OfferAnsweredEvent(SIGNED)` and calls `autoTransmit`; a failed check leaves `BUYER_SIGNED`.
  - `OfferStatuses.RECEIVED`: an offer enters B's world when the signature transmits it to the owner, or when A forwards it after a failed hand-off.
  - `OfferAccessService`: the listing agent reads it once it was transmitted or forwarded.
  - `OfferTransmittedEvent`: published by the signature's automatic hand-off or by B's manual transmit, never by the fallback forward.

- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/SignOfferEndpointTest.kt
git commit -m "feat(server): the buyer's signature transmits the offer to the owner" -m "Refs #592"
```

### Task 3: Standing prototype — port the delta onto #590's danger zone

The standing prototype is the design record the templates are derived from. Port the approved PRD delta into it first; `src/main/html/` is never served and nothing tests it, so the verification is a render check, not a test. #590's danger zone is already there and stays byte-for-byte as #590 approved it.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/received.html`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/show.html`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js` (`initReceivedOffer`, `renderOffers`)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/README.md`

**Interfaces:**
- Consumes: the approved `docs/prd/001-offer-process/prototype/offer-b.html`, `offer-a.html`, `mandate-listing.html` and `README.md`; #590's relocated `[data-received-danger]` section.
- Produces: the standing prototype the production templates mirror — `with-owner` as B's default, `to-send` as the fallback, the thread's new copy, A's own-inventory fallback sentence, and #590's zone untouched.

- [ ] **Step 1: B's page — the default and the fallback copy.** In `v2/offer/received.html`, change the header comment's state list to `with-owner (default), to-send (fallback), …` and make the `to-send` panel read: `L'envoi automatique au propriétaire n'a pas eu lieu. L'acheteur {buyer} a signé l'offre : transmettez-la à votre propriétaire, qui répond depuis le lien reçu par e-mail.` Keep its one *Transmettre au propriétaire* action and #590's zone exactly where it is (last section, `[data-received-danger]`, one *Mon client refuse*). In `partner-central.js`'s `initReceivedOffer`, default to the `with-owner` sample (`id = params.get("id") || alias.id || "8011"`), keep `to-send` reachable by `?state=to-send`, and update the `BUYER_SIGNED` lock comment: B now reads a signed offer once it reached the owner, or once A forwarded it.

- [ ] **Step 2: A's own-inventory fallback sentence.** In `v2/offer/show.html`, the `with-b-own` panel reads: `L'envoi automatique au propriétaire n'a pas eu lieu. Vous êtes aussi l'agent de l'annonce n° 4025 : ouvrez l'offre reçue pour la transmettre à votre propriétaire.` Keep *Ouvrir l'offre reçue* and the received page it opens; `with-owner-own` stays the normal post-signature state.

- [ ] **Step 3: The *Offres reçues* thread.** In `v2/mandate.html` and `renderOffers`, the thread's intro becomes `Les offres reçues sur votre annonce, de la plus récente à la plus ancienne. Une offre apparaît dès que son acheteur la signe ; une offre retirée avant d'être transmise au propriétaire quitte ce fil. Aucune ne s'accepte ici : le propriétaire répond depuis le lien reçu par e-mail.` and its empty state `Aucune offre reçue. Une offre apparaît ici dès que son acheteur la signe, pas quand l'agent de l'acheteur la transmet.` The `?offers=none` listing sample carries the same empty copy. If #591's listing comparison is already in `v2/offer/show.html` and `v2/offer-form.html`, keep it; this task changes only the offer states and copy named above.

- [ ] **Step 4: Record it.** Add a `#592` row after the `#590` row in `v2/README.md`, naming the files above, the `with-owner` default, the fallback copies, the thread copy and the fact that #590's danger zone is unchanged. Add the review URLs `offer/received.html?state=with-owner`, `?state=to-send`, `mandate.html?id=203&listing=published`, `mandate.html?id=203&listing=published&offers=none`, `offer/show.html?state=with-b-own`.

- [ ] **Step 5: Render-check.** Open `v2/offer/received.html?state=with-owner`, `?state=to-send`, the locked buyer-signed view, `v2/mandate.html?id=203&listing=published` and `?offers=none`, and `v2/offer/show.html?state=with-b-own` at 390 and 1440 px, with JavaScript off where the mock supports it. Check: one refusal, in the last section; `to-send` keeps one transmission; no horizontal overflow; the default is the owner-awaited state.

- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/html/v2
git commit -m "docs(npc): port the signature-transmits-offer prototype into the standing prototype" -m "Refs #592"
```

### Task 4: Partner Central — B's received offer page says the automatic hand-off failed

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt`

**Interfaces:**
- Consumes: #590's `section[data-received-danger]` (last section, one refusal) and the existing model (`received.transmittable`, `received.relayable`, `relaying`, `offerVersion`); no new flag.
- Produces: the `to-send` panel's new sentence, the page's header comment and the view/controller KDocs; no markup move, no new action.

- [ ] **Step 1: Change the tests first.** In `ReceivedOfferTemplateTest`, in `the page shows the buyer, the full sheet and one action, never Accepter`, keep #590's assertions (panel has no `a[data-received-relay-open]`, no `.btn--danger`, only *Transmettre au propriétaire*) and add:

```kotlin
assertTrue(plain(panel)!!.contains("L'envoi automatique au propriétaire n'a pas eu lieu."))
assertTrue(plain(panel)!!.contains("a signé l'offre"))
assertTrue(plain(panel)!!.contains("transmettez-la à votre propriétaire"))
```

Add the guard that #592 did not move #590's zone:

```kotlin
@Test
fun `the refusal stays the page's last section after the hand-off copy changes`() {
    val page = render(get("/mandates/203/offers-received/8002"))

    val zone = page.selectFirst("section[data-received-danger]")!!
    assertEquals("Déclarer le refus de mon client", zone.selectFirst("h2")?.text())
    assertEquals("Mon client refuse", zone.selectFirst(".mandate-close__buttons a")?.text())
    assertNull(zone.nextElementSibling())
    assertEquals(1, page.select("section[data-received-danger]").size)
}
```

- [ ] **Step 2: Run the tests to verify they fail.** `cd modules/ndopify-partner-central && mvn test -Dtest=ReceivedOfferTemplateTest` — expected: FAIL on the missing sentence.

- [ ] **Step 3: Implement the copy.** In `templates/offer/received.html`, replace the `to-send` panel's sentence with:

```html
<p>L'envoi automatique au propriétaire n'a pas eu lieu. L'acheteur <span
        th:text="${received.customerName} ?: 'du bien'">Sandrine Eboa</span> a signé l'offre :
    transmettez-la à votre propriétaire, qui répond depuis le lien reçu par e-mail.</p>
```

Keep the transmission form, the panel title and the no-refusal state exactly as #590 left them. Update the template's header comment (`#592`: `with-owner` is B's normal state; `to-send` is the fallback; the refusal is #590's danger zone). Update the KDocs: `ReceivedOfferController` (the offer read's gate is the transmission to the owner, or A's fallback forward), `ReceivedOfferView` (`to-send` is the fallback) and `ReceivedOfferViews` (the page's states).

- [ ] **Step 4: Run the tests to verify they pass.** `cd modules/ndopify-partner-central && mvn test -Dtest=ReceivedOfferTemplateTest,ReceivedOfferControllerTest,ReceivedOfferViewsTest` — expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/offer/received.html \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt
git commit -m "feat(npc): B's received offer says the automatic hand-off failed" -m "Refs #592"
```

### Task 5: Partner Central — the *Offres reçues* thread follows the signature

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-offers-received.html`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt`

**Interfaces:**
- Consumes: the existing `ReceivedOfferSectionView` (`rows`, `unavailable`, `next`) and `OfferStatuses` returned by the server; no new field.
- Produces: the thread's intro and empty copy; `next` still set only for a `WITH_AGENT` offer.

- [ ] **Step 1: Change the test first.** In `MandateTemplateTest`, where the empty *Offres reçues* is asserted, expect:

```kotlin
assertEquals(
    "Aucune offre reçue. Une offre apparaît ici dès que son acheteur la signe, pas quand l'agent de l'acheteur la " +
        "transmet.",
    plain(section.selectFirst("[data-offers-received-empty]")),
)
```

In the test that renders the thread with a received row, add:

```kotlin
assertTrue(
    plain(section.selectFirst("[data-offers-received-intro]"))!!
        .contains("Une offre apparaît dès que son acheteur la signe"),
)
```

In `ReceivedOfferViewsTest`, keep the `next` assertion that only a `WITH_AGENT` offer produces the *Ouvrir et transmettre* action.

- [ ] **Step 2: Run the tests to verify they fail.** `cd modules/ndopify-partner-central && mvn test -Dtest=MandateTemplateTest` — expected: FAIL on the old empty copy.

- [ ] **Step 3: Implement the copy.** In `templates/fragments/mandate-offers-received.html`, the intro becomes `Les offres reçues sur votre annonce, de la plus récente à la plus ancienne. Une offre apparaît dès que son acheteur la signe ; une offre retirée avant d'être transmise au propriétaire quitte ce fil. Aucune ne s'accepte ici : le propriétaire répond depuis le lien reçu par e-mail.` and the empty state `Aucune offre reçue. Une offre apparaît ici dès que son acheteur la signe, pas quand l'agent de l'acheteur la transmet.` Keep the unavailable copy and the `next` panel (it is the fallback's action). Update `ReceivedOfferViews`'s KDoc: the thread lists an offer once it reached the owner, and only a fallback offer is B's next move.

- [ ] **Step 4: Run the tests to verify they pass.** `cd modules/ndopify-partner-central && mvn test -Dtest=MandateTemplateTest,ReceivedOfferViewsTest` — expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-offers-received.html \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt
git commit -m "feat(npc): the received offers thread follows the buyer's signature" -m "Refs #592"
```

### Task 6: Partner Central — A's own-inventory fallback names the failure

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRules.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRulesTest.kt`

**Interfaces:**
- Consumes: `OfferView.receivedOfferUrl` and `OfferView.state` (both unchanged); `OfferRules.forwardBlocked` (unchanged values).
- Produces: the own-inventory `with-agent` panel's new first sentence; KDoc wording that the automatic hand-off is to the owner.

- [ ] **Step 1: Change the test first.** In `OfferTemplateTest`'s `the own-inventory with-agent panel opens the received offer`, add:

```kotlin
val panel = render(get("/offers/8002")).selectFirst("[data-offer-panel]")!!
assertTrue(plain(panel)!!.contains("L'envoi automatique au propriétaire n'a pas eu lieu."))
assertTrue(plain(panel)!!.contains("Vous êtes aussi l'agent de l'annonce n° 3012"))
```

Keep the link's assertion (`/mandates/301/offers-received/8002`, *Ouvrir l'offre reçue*) and the existing fallback tests for `signed*`, whose copy does not change.

- [ ] **Step 2: Run the tests to verify they fail.** `cd modules/ndopify-partner-central && mvn test -Dtest=OfferTemplateTest` — expected: FAIL on the missing sentence.

- [ ] **Step 3: Implement the copy.** In `templates/offer/show.html`, the `with-agent` panel's own-inventory paragraph (`th:if="${offer.receivedOfferUrl}"`) becomes:

```html
<p th:if="${offer.receivedOfferUrl}">L'envoi automatique au propriétaire n'a pas eu lieu. Vous êtes aussi l'agent de
    l'annonce n° <span th:text="${offer.listingId}">3012</span> : ouvrez l'offre reçue pour la transmettre à votre
    propriétaire.</p>
```

Keep the non-own `th:unless` paragraph, the *Ouvrir l'offre reçue* link, the withdrawal copy and #590's own-page states. If #591's three-section sheet and *L'annonce* comparison are already in `offer/show.html`, keep them whole; this task changes only the own-inventory `with-agent` paragraph. Update the template's header comment and the KDocs of `OfferRules.forwardBlocked`, `OfferView.forwardable` and `OfferViews` to say the automatic hand-off goes to the owner and the manual *Envoyer à l'agent du bien* is its fallback.

- [ ] **Step 4: Run the tests to verify they pass.** `cd modules/ndopify-partner-central && mvn test -Dtest=OfferTemplateTest,OfferViewsTest,OfferRulesTest` — expected: PASS.

- [ ] **Step 5: Run the two modules' full gates.** `cd modules/ndopify-server && mvn verify` (needs local MySQL) and `cd modules/ndopify-partner-central && mvn verify` — expected: green, ktlint and the coverage gates included.

- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/offer/show.html \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRulesTest.kt
git commit -m "feat(npc): A's own-inventory fallback names the failed hand-off" -m "Refs #592"
```
