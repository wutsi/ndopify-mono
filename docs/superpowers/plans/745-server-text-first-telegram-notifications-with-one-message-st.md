# #745 Text-first Telegram notifications with one message structure — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make every agent Telegram notification except listing publication a plain text message, with one event-line / property-line / detail-lines structure, and fix the listing-side owner-expired copy.

**Architecture:** `ndopify-server` only. Eleven botlets stop injecting `ListingTelegramSender` and call `TelegramClient.sendMessage` (or `sendMessageRows` for the mandate offer) directly; `ListingTelegramSender` stays the publication-only photo-or-text sender used by `ListingPublishedBotlet`. The eight botlets that already split event and property lines keep their wording; the eight fused ones split into the three-part structure, with the `OWNER_EXPIRED` copy fix. No DTO, REST endpoint, database, configuration, e-mail, web-app or Telegram wire-format change.

**Tech Stack:** Kotlin 2.3, Spring Boot, JUnit 5 + `kotlin.test`, `mockito-kotlin`, Maven with ktlint and JaCoCo.

**Spec:** [story #745](https://github.com/wutsi/ndopify-mono/issues/745) — the enriched story, acceptance criteria AC1–AC5, assumptions and scope. `UI: no`: server-built Telegram notifications, no prototype.

## Global Constraints

- **BIND-1:** follow [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md). `ndopify-server` only; UI copy is French, code, comments, KDoc and docs are English; assertions use `kotlin.test` and mocks `mockito-kotlin`; tests mirror the main package.
- **DRY-1 / SOC-1 / KISS-1 / KISS-5:** shared labels (`ListingTelegramLabels`, `MandateTelegramLabels`, `VisitTelegramLabels`, `ListingSentBackCopy`, `MatchAnsweredLabels`, `VisitFeedbackLabels`) stay the single source of their wording; each botlet keeps composing its own message lines; add no shared message-builder abstraction. The e-mail copy (`ListingSentBackCopy`, MJML templates) is untouched.
- **TDD-1 / TDD-2 / TDD-3 / TDD-7 / TDD-8:** write each new or updated test first and see it fail; assert the outgoing Telegram call (`sendMessage` / `sendMessageRows` arguments: chat id, exact text, buttons) and that no `sendPhoto` is sent, not private helpers; tests carry the `AC<n> - …` label of the criterion they prove.
- **YAGNI-1 / YAGNI-2:** no DTO, endpoint, configuration, migration, feature flag, e-mail, template, web-app, button, label, URL or callback-data change. Exactly the 14 events listed in AC1 flip to text; listing publication keeps its photo-or-text behaviour.
- **DOC-2 / DOC-3:** update every KDoc this change makes false — `ListingTelegramSender`, `ListingPublishedBotlet`, `ListingPublishedNotifier`, `ListingTelegramLabels`, the eleven flipped botlets, `OfferAnsweredBotlet`, `MandateOfferBotlet` and `MatchAutoProposedBotlet`. Never narrate the feature in `AGENTS.md`.
- **TELEGRAM / PRIV:** the `Contacter sur WhatsApp` URL stays `PhoneNumberUtils.toWhatsappUrl(number)`; a null, blank or whitespace-only number keeps omitting the button; no phone number or chat id enters the message text or a log.
- **Out of scope — button order:** #744 owns placing `Contacter sur WhatsApp` last. Do not change button order, labels, URLs or callback data in any touched botlet.
- **Verification:**
  - focused: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='…' -Dsurefire.failIfNoSpecifiedTests=false`
  - final: `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo gate; endpoint tests need local MySQL, root without password, and SMTP on `localhost:1025`, lock `db`).

## Review Focus

1. **A botlet still wired to `ListingTelegramSender` sends a listing photo.** Check every one of the eleven flipped botlets injects `TelegramClient` and its tests assert `sendMessage` with no `sendPhoto`; the final sweep greps that only `ListingPublishedBotlet` still references `ListingTelegramSender`.
2. **Publication photo-or-text decision unchanged.** `ListingTelegramSender` keeps the cover, the 1,024-code-point caption limit, the URL/upload paths and every fallback; `ListingTelegramSenderTest` stays green and its AC2-labelled tests pin the behaviour. Do not touch its behaviour or signature.
3. **Exact copy and line order across all 19 events.** The eight fused messages split exactly as in the P1 table; the eight already-structured messages keep their wording byte-for-byte; no blank lines, no dangling colon, no lost emoji or detail line. Old-text tests in botlet, job and endpoint classes are updated to the exact new text, never loosened.
4. **`OWNER_EXPIRED` on the listing side says client, not propriétaire.** The search side (`Le propriétaire …`) and every other outcome and the e-mail copy stay unchanged; the relayed-refusal suffix becomes its own detail line with its exact wording `(refus relayé par l'agent du bien)`.
5. **`MandateOfferBotlet` stays text and its callbacks stay editable.** It still sends through `sendMessageRows` with the `Accepter` / `Refuser` rows and `Voir détails`; `TelegramAssignmentCallbackHandler` edits `message.text`.
6. **Shared copy and e-mail stay untouched.** `ListingSentBackCopy` constants/format and every MJML template are unchanged; only the botlet composes the three Telegram lines.

---

## File Structure

**Production (all under `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/`):**

- `listing/server/bot/ListingTelegramSender.kt` — KDoc narrowed to listing publication only; behaviour and signature unchanged.
- `listing/server/bot/ListingPublishedBotlet.kt` — two-line caption (`🏠 Votre annonce est publiée` then `{title} - {price}`); still sends through `ListingTelegramSender`.
- `listing/server/bot/ListingSentBackBotlet.kt` — three lines (event, property, next step); still `TelegramClient.sendMessage`.
- `listing/server/bot/ListingTelegramLabels.kt` — KDoc only (the shared `{title} - {price}` line).
- `match/server/bot/MatchAnsweredBotlet.kt` — injects `TelegramClient`; event line then property line then reason/comment.
- `match/server/bot/MatchInterestBotlet.kt` — injects `TelegramClient`; `👀 {customer} s'intéresse à une annonce` then property line.
- `match/server/bot/MatchVisitAgentNudgeBotlet.kt` — injects `TelegramClient`; wording unchanged.
- `match/server/bot/MatchAutoProposedBotlet.kt` — KDoc only (no longer a photo departure).
- `offer/server/bot/OfferAnsweredBotlet.kt` — injects `TelegramClient`; event line then `{title}` then relayed suffix line; `OWNER_EXPIRED` listing copy fix.
- `offer/server/bot/OfferForwardedBotlet.kt` — injects `TelegramClient`; event line, `{title}`, optional `Elle a été transmise au propriétaire.` line.
- `offer/server/bot/OfferWithdrawnBotlet.kt` — injects `TelegramClient`; event line, `{title}`, `Vous n'avez plus à la transmettre au propriétaire.` line.
- `mandate/server/bot/MandateOfferBotlet.kt` — event line `📋 Nouveau mandat`, mandate line, purchase-details line when present, expiry line; still `TelegramClient.sendMessageRows`.
- `visit/server/bot/CoBrokerageVisitBotlet.kt` — injects `TelegramClient`; wording and buttons unchanged.
- `visit/server/bot/VisitCancelledBotlet.kt` — injects `TelegramClient`; wording and buttons unchanged.
- `visit/server/bot/VisitFeedbackBotlet.kt` — injects `TelegramClient`; wording and buttons unchanged.
- `visit/server/bot/VisitReminderBotlet.kt` — injects `TelegramClient`; wording and buttons unchanged.
- `visit/server/bot/VisitRequestedBotlet.kt` — injects `TelegramClient`; wording and buttons unchanged.
- `listing/server/service/ListingPublishedNotifier.kt` — KDoc only (failed photo handled by `ListingTelegramSender`, text still sent).

**Tests (all under `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/`):**

- `listing/server/bot/ListingPublishedBotletTest.kt` — exact two-line caption.
- `listing/server/bot/ListingSentBackBotletTest.kt` — exact three-line send-back.
- `listing/server/bot/ListingTelegramSenderTest.kt` — same assertions, test names labelled AC2.
- `listing/server/job/TelegramPublishListingsJobTest.kt` — caption first line / second line.
- `match/server/bot/MatchAnsweredBotletTest.kt`, `MatchInterestBotletTest.kt`, `MatchVisitAgentNudgeBotletTest.kt` — mock `TelegramClient`, exact texts, AC1/AC3 tests.
- `offer/server/bot/OfferAnsweredBotletTest.kt`, `OfferForwardedBotletTest.kt`, `OfferWithdrawnBotletTest.kt` — mock `TelegramClient`, exact texts, AC1/AC3/AC4 tests.
- `mandate/server/bot/MandateOfferBotletTest.kt` — exact four/three-line offer, AC1/AC3 tests.
- `visit/server/bot/CoBrokerageVisitBotletTest.kt`, `VisitCancelledBotletTest.kt`, `VisitFeedbackBotletTest.kt`, `VisitReminderBotletTest.kt`, `VisitRequestedBotletTest.kt` — mock `TelegramClient`, same texts, AC1/AC3 tests.
- `platform/telegram/TelegramMatchAnsweredEndpointTest.kt` — updated exact match-answer text.
- `visit/server/bot/VisitTelegramLabelsTest.kt`, `mandate/server/bot/MandateApprovedBotletTest.kt`, `match/server/bot/MatchAutoProposedBotletTest.kt` — unchanged, must stay green (wording already structured).

---

### Task 1: Publication-only sender and the listing messages

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/bot/ListingTelegramSender.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/bot/ListingPublishedBotlet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/bot/ListingSentBackBotlet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/bot/ListingTelegramLabels.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingPublishedNotifier.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/bot/ListingPublishedBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/bot/ListingSentBackBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/bot/ListingTelegramSenderTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/job/TelegramPublishListingsJobTest.kt`

**Interfaces:**
- Consumes: existing `ListingTelegramSender.send(chatId: Long, listing: ListingEntity, text: String, buttons: List<TelegramButton> = emptyList())` unchanged; existing `TelegramClient.sendMessage`.
- Produces:
  - `ListingPublishedBotlet` caption = `listOf("🏠 Votre annonce est publiée", labels.titleAndPrice(listing, TenantFormatter(tenant))).joinToString("\n")`.
  - `ListingSentBackBotlet` text = `listOf("${ListingSentBackCopy.HEADLINE} ${ListingSentBackCopy.STATUS}", ListingSentBackCopy.property(listing.id!!, city, neighbourhood), ListingSentBackCopy.NEXT_STEP).joinToString("\n")`.
  - `ListingTelegramSender` stays the publication-only photo-or-text sender; no signature change.

- [ ] **Step 1: Update the failing listing tests first.**

In `ListingPublishedBotletTest.kt`, set the expected caption to two lines and update every exact expectation:

```kotlin
private val caption = "🏠 Votre annonce est publiée\nAppartement à louer, 3 chambres - 150K/mois"

@Test
fun `AC3 - the publication sends the event line then the property line with its button`() {
    botlet.send(listing, customer, agent, 1000L)

    verify(sender).send(1000L, listing, caption, listOf(button))
}
```

Update the other tests in that class:
- blank title expects `"🏠 Votre annonce est publiée\nBien à louer, Yaounde (Bastos) - 150K/mois"`;
- no price expects `"🏠 Votre annonce est publiée\nAppartement à louer, 3 chambres"`;
- the emoji test asserts `text.firstValue.lines()[0] == "🏠 Votre annonce est publiée"` and `text.firstValue.lines().size == 2`.

In `ListingSentBackBotletTest.kt`, set the expected text to three lines:

```kotlin
private val text = """
    Votre annonce a été renvoyée pour correction
    n° 101 — Bastos, Yaoundé
    Ouvrez-la dans Partner Central pour voir ce qui est à corriger, puis renvoyez-la.
""".trimIndent()

@Test
fun `AC3 - the send-back sends the event line, property line and next step`() {
    botlet.send(listing, 1000L)

    verify(client).sendMessage(
        1000L,
        text,
        listOf(TelegramButton("Corriger l'annonce", url = "https://partner.ndopify.com/listings/101")),
    )
}
```

Update `no place means the id alone` to assert `text.firstValue.startsWith("Votre annonce a été renvoyée pour correction\nn° 101\n")`.

In `TelegramPublishListingsJobTest.kt`, replace the old `startsWith("🏠 Votre annonce est publiée :")` assertion with the two-line structure while keeping the existing button and no-e-mail assertions:

```kotlin
assertEquals("🏠 Votre annonce est publiée", caption.firstValue.lines()[0])
assertEquals(2, caption.firstValue.lines().size)
assertTrue(caption.firstValue.lines()[1].startsWith("Appartement à louer, 3 chambres, Yaoundé (Bastos)"))
```

In `ListingTelegramSenderTest.kt`, rename the existing tests to carry the AC2 label without changing any assertion: `AC2 - a cover is uploaded as the photo with the text and the buttons`, `AC2 - no cover sends the text`, `AC2 - a text over 1024 characters is sent as text without reading the image`, `AC2 - a text of exactly 1024 characters fits the caption`, `AC2 - a storage failure sends the text`, `AC2 - a refused photo sends the text`, `AC2 - a refused text still throws`, `AC2 - a resized cover is given to Telegram as a URL`, `AC2 - a refused resized cover sends the text without reading the storage`, `AC2 - a failed resize sends the text without reading the storage`, `AC2 - the photo transformation fits 1280 by 1280 as a JPEG at quality 80`.

- [ ] **Step 2: Run the listing tests and see the text assertions fail.**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ListingPublishedBotletTest,ListingSentBackBotletTest,ListingTelegramSenderTest,TelegramPublishListingsJobTest' -Dsurefire.failIfNoSpecifiedTests=false`

Expected: FAIL on the listing publication and send-back text assertions; `ListingTelegramSenderTest` passes.

- [ ] **Step 3: Implement the listing message changes and KDoc updates.**

- `ListingPublishedBotlet.kt`: in `send`, build `val text = listOf("🏠 Votre annonce est publiée", labels.titleAndPrice(listing, TenantFormatter(tenant))).joinToString("\n")` and pass `text` to `sender.send(chatId, listing, text, buttons)`. Update its KDoc: the caption is the event line then the property line; `ListingTelegramSender` decides photo-or-text and serves publication only.
- `ListingSentBackBotlet.kt`: in `send`, replace `lines` with:
  ```kotlin
  val lines = listOf(
      "${ListingSentBackCopy.HEADLINE} ${ListingSentBackCopy.STATUS}",
      ListingSentBackCopy.property(listing.id!!, city, neighbourhood),
      ListingSentBackCopy.NEXT_STEP,
  )
  ```
  and keep `lines.joinToString("\n")`. Update its KDoc to the three parts (event, property `n° {id} — {place}`, next step) and that it sends plain text through `TelegramClient`, never the listing photo.
- `ListingTelegramSender.kt`: update only the class KDoc — it serves `ListingPublishedBotlet` (listing publication) only: every other agent notification sends plain text through `TelegramClient.sendMessage`; keep the photo-or-text behaviour, `CAPTION_MAX_LENGTH`, `PHOTO_TRANSFORMATION` and every method unchanged. Do not import anything new.
- `ListingTelegramLabels.kt`: update the class KDoc phrase `the one-line {title} - {price} that opens them` to the property line the messages share (no behaviour change).
- `ListingPublishedNotifier.kt`: update the KDoc line about a failed photo to say the publication sender handles a failed photo by still sending the text (plain words, no new import); no code change.

- [ ] **Step 4: Run the listing tests and see them pass.**

Run: the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/bot/ListingTelegramSender.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/bot/ListingPublishedBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/bot/ListingSentBackBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/bot/ListingTelegramLabels.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingPublishedNotifier.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/bot/ListingPublishedBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/bot/ListingSentBackBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/bot/ListingTelegramSenderTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/job/TelegramPublishListingsJobTest.kt
git commit -m "feat(server): split listing Telegram messages into event and property lines" -m "Refs #745"
```

---

### Task 2: Match messages flip to text and the three-part structure

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchAnsweredBotlet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchInterestBotlet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchVisitAgentNudgeBotlet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchAutoProposedBotlet.kt` (KDoc only)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchAnsweredBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchInterestBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchVisitAgentNudgeBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramMatchAnsweredEndpointTest.kt`

**Interfaces:**
- Consumes: `TelegramClient.sendMessage(chatId: Long, text: String, buttons: List<TelegramButton> = emptyList())`.
- Produces:
  - `MatchAnsweredBotlet(tenantService, labels, client: TelegramClient)` — `client.sendMessage(chatId, text, listOfNotNull(whatsapp, mandateButton))`. Event line `"${if (accepted) "✅" else "❌"} ${customer.party.fullName()} a ${if (accepted) "accepté" else "refusé"} la proposition"`; then `labels.titleAndPrice(match.listing, formatter)`; then the existing reason/comment detail lines.
  - `MatchInterestBotlet(tenantService, labels, client: TelegramClient)` — `client.sendMessage(...)`; text = `listOf("👀 ${customer.party.fullName()} s'intéresse à une annonce", labels.titleAndPrice(listing, formatter)).joinToString("\n")`.
  - `MatchVisitAgentNudgeBotlet(tenantService, labels, client: TelegramClient)` — `client.sendMessage(...)`; text unchanged (`⏰ Appelez …` / property line / `Proposition acceptée il y a plus de 48 h.`).

- [ ] **Step 1: Update the failing match tests first.**

In `MatchAnsweredBotletTest.kt`, `MatchInterestBotletTest.kt` and `MatchVisitAgentNudgeBotletTest.kt`, replace `private val sender = mock<ListingTelegramSender>()` with `private val client = mock<TelegramClient>()`, construct the botlet with `client`, and replace every `verify(sender).send(eq(1000L), eq(listing), …)` with `verify(client).sendMessage(eq(1000L), text.capture(), buttons.capture())`. Remove the `ListingTelegramSender` import and add `TelegramClient`.

Update exact expectations:
- `MatchAnsweredBotletTest`:
  - acceptance → `"✅ Ray Sponsible a accepté la proposition\nSmall apartment - 140K/mois"`
  - sale acceptance → `"✅ Ray Sponsible a accepté la proposition\nSmall apartment - 140K"`
  - sale rejection → `"❌ Ray Sponsible a refusé la proposition\nSmall apartment - 140K\nMotif : Trop cher"`
  - rejection with comment → `"❌ Ray Sponsible a refusé la proposition\nSmall apartment - 140K/mois\nMotif : Trop cher · « Trop loin du travail. »"`
  - rejection without comment → `"❌ Ray Sponsible a refusé la proposition\nSmall apartment - 140K/mois\nMotif : Autre raison"`
  - blank title → `"✅ Ray Sponsible a accepté la proposition\nBien à louer (Bastos) - 140K/mois"`
  - rename the primary acceptance test to `AC3 - the acceptance sends the event line, the property line and the buttons` and add:
    ```kotlin
    @Test
    fun `AC1 - the match answer is sent as a plain text message, never a photo`() {
        botlet.send(match, customer, agent, 1000L)

        verify(client).sendMessage(eq(1000L), any(), any())
        verifyNoMoreInteractions(client)
    }
    ```
- `MatchInterestBotletTest`:
  - interest → `"👀 Ray Sponsible s'intéresse à une annonce\nNice apartment - 150K/mois"`
  - sale listing → `"👀 Ray Sponsible s'intéresse à une annonce\nNice apartment - 150K"`
  - blank title → `"👀 Ray Sponsible s'intéresse à une annonce\nBien à louer (Bastos) - 150K/mois"`
  - rename the primary interest test to `AC3 - the interest sends the event line then the property line` and add `AC1 - the interest is sent as a plain text message, never a photo` with `verify(client).sendMessage(eq(1000L), any(), any()); verifyNoMoreInteractions(client)`.
- `MatchVisitAgentNudgeBotletTest`:
  - text stays exactly:
    ```
    ⏰ Appelez Ray Sponsible pour planifier la visite
    Nice apartment - 150K/mois
    Proposition acceptée il y a plus de 48 h.
    ```
  - rename the nudge test to `AC3 - the nudge keeps its event, property and 48 h lines` and add `AC1 - the nudge is sent as a plain text message, never a photo` (`verify(client).sendMessage(eq(1000L), any(), any()); verifyNoMoreInteractions(client)`). The blank-title test expects `"Bien à louer (Bastos) - 150K/mois"` on line 2 unchanged.

In `TelegramMatchAnsweredEndpointTest.kt` update the two text assertions:
- acceptance: `assertEquals("✅ Ray Sponsible a accepté la proposition\nSmall apartment - 140K/mois", text.firstValue)`
- rejection: `assertEquals("❌ Ray Sponsible a refusé la proposition\nSmall apartment - 140K/mois\nMotif : Trop cher · « Trop loin du travail. »", text.firstValue)`

- [ ] **Step 2: Run the match tests and see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MatchAnsweredBotletTest,MatchInterestBotletTest,MatchVisitAgentNudgeBotletTest,MatchAutoProposedBotletTest' -Dsurefire.failIfNoSpecifiedTests=false`

Expected: FAIL — unresolved `TelegramClient` constructor/mocks and the old fused texts.

- [ ] **Step 3: Implement the three match botlets and the KDoc updates.**

- `MatchAnsweredBotlet.kt`: replace the `ListingTelegramSender` import/parameter with `TelegramClient` (`private val client: TelegramClient`); replace `sender.send(...)` with `client.sendMessage(chatId, text(match, customer, TenantFormatter(tenant)), listOfNotNull(whatsapp, mandateButton))`; in `text` start with `lines = mutableListOf("${if (accepted) "✅" else "❌"} ${customer.party.fullName()} a ${if (accepted) "accepté" else "refusé"} la proposition", labels.titleAndPrice(match.listing, formatter))` and keep the existing reason/comment lines after it. Update its KDoc to the event line then property line then reason/comment, sent as plain text.
- `MatchInterestBotlet.kt`: replace the sender with `TelegramClient`; send `client.sendMessage(chatId, text(customer, listing, TenantFormatter(tenant)), listOfNotNull(whatsapp, mandateButton))`; `text` = `listOf("👀 ${customer.party.fullName()} s'intéresse à une annonce", labels.titleAndPrice(listing, formatter)).joinToString("\n")`. Update its KDoc (event line, property line, plain text).
- `MatchVisitAgentNudgeBotlet.kt`: replace the sender with `TelegramClient`; `client.sendMessage(chatId, text(match, customer, TenantFormatter(tenant)), listOfNotNull(whatsapp, mandateButton))`; leave the text builder's three lines unchanged. Update its KDoc to plain text.
- `MatchAutoProposedBotlet.kt`: delete the now-false paragraph saying the message is a deliberate photo departure from `ListingInterestBotlet` (all notifications are text); keep its wording and buttons unchanged.

- [ ] **Step 4: Run the match tests and see them pass.**

Run: the Step 2 command, plus `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramMatchAnsweredEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false` if the local MySQL/SMTP prerequisites are available. Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchAnsweredBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchInterestBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchVisitAgentNudgeBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchAutoProposedBotlet.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchAnsweredBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchInterestBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchVisitAgentNudgeBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramMatchAnsweredEndpointTest.kt
git commit -m "feat(server): send match Telegram notifications as structured text" -m "Refs #745"
```

---

### Task 3: Offer messages flip to text, split lines, and fix the listing-side expiry copy

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/bot/OfferAnsweredBotlet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/bot/OfferForwardedBotlet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/bot/OfferWithdrawnBotlet.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/bot/OfferAnsweredBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/bot/OfferForwardedBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/bot/OfferWithdrawnBotletTest.kt`

**Interfaces:**
- Consumes: `TelegramClient.sendMessage`.
- Produces:
  - `OfferAnsweredBotlet(tenantService, labels, client: TelegramClient)`: lines = `["$answer n° ${offer.number}", labels.title(offer.listing)]` plus `"(refus relayé par l'agent du bien)"` as a third line only when `relayed`. `OWNER_EXPIRED` on the listing side becomes `"⌛ Votre client n'a pas répondu à temps à l'offre"`; every other outcome string unchanged.
  - `OfferForwardedBotlet(tenantService, labels, client: TelegramClient)`: lines = `["📥 ${buyer.party.fullName()} a signé l'offre n° ${offer.number}", labels.title(offer.listing)]` plus `"Elle a été transmise au propriétaire."` when `toOwner`.
  - `OfferWithdrawnBotlet(labels, client: TelegramClient)`: lines = `["↩️ L'agent de l'acheteur a retiré l'offre n° ${offer.number}", labels.title(offer.listing), "Vous n'avez plus à la transmettre au propriétaire."]`.

- [ ] **Step 1: Update the failing offer tests first.**

Replace `ListingTelegramSender` with `TelegramClient` in all three test classes (mock `client`, construct botlet with `client`, `verify(client).sendMessage(eq(1000L), text.capture(), buttons.capture())` or `verify(client).sendMessage(eq(1000L), text.capture(), any())`). Update exact texts:
- `OfferAnsweredBotletTest`:
  - `AC3 - a signature` expects `"✅ Ray Sponsible a signé l'offre n° OFF-2026-000100\nSmall apartment"`
  - refusal: `"❌ Ray Sponsible a refusé l'offre n° OFF-2026-000100\nSmall apartment"`
  - expiry: `"⌛ Ray Sponsible n'a pas répondu à temps à l'offre n° OFF-2026-000100\nSmall apartment"`
  - search-side owner approval: `"✅ Le propriétaire a accepté l'offre n° OFF-2026-000100\nSmall apartment"`
  - search-side relayed refusal: `"❌ Le propriétaire a refusé l'offre n° OFF-2026-000100\nSmall apartment\n(refus relayé par l'agent du bien)"`
  - listing-side owner approval: `"✅ Votre client a accepté l'offre n° OFF-2026-000100\nSmall apartment"`
  - listing-side owner refusal: `"❌ Votre client a refusé l'offre n° OFF-2026-000100\nSmall apartment"`
  - search-side owner expiry: `"⌛ Le propriétaire n'a pas répondu à temps à l'offre n° OFF-2026-000100\nSmall apartment"`
  - listing-side owner expiry: `"⌛ Votre client n'a pas répondu à temps à l'offre n° OFF-2026-000100\nSmall apartment"` — rename this test to `AC4 - the listing-side owner expiry names the client`
  - blank title: `"✅ Ray Sponsible a signé l'offre n° OFF-2026-000100\nAppartement à louer, Yaounde"`
  - add `AC1 - the offer answer is sent as a plain text message, never a photo` (`verify(client).sendMessage(eq(1000L), any(), any()); verifyNoMoreInteractions(client)`).
- `OfferForwardedBotletTest`:
  - default: `"📥 Synthetic Customer a signé l'offre n° OFF-2026-000200\nSynthetic apartment 120"`
  - `toOwner = true`: `"📥 Synthetic Customer a signé l'offre n° OFF-2026-000200\nSynthetic apartment 120\nElle a été transmise au propriétaire."`
  - fallback keeps the default two-line text; rename the main test to `AC3 - forwarded offer sends event, property and optional owner line`; add `AC1 - the forwarded offer is sent as a plain text message, never a photo`.
- `OfferWithdrawnBotletTest`:
  - expected `"↩️ L'agent de l'acheteur a retiré l'offre n° OFF-2026-000200\nSynthetic apartment 120\nVous n'avez plus à la transmettre au propriétaire."`; rename the main test to `AC3 - withdrawn offer sends event, property and next-step lines`; add `AC1 - the withdrawn offer is sent as a plain text message, never a photo`.

Keep the "no figure nor comment" / "no figure nor contact" assertions unchanged (they still pass on the new lines).

- [ ] **Step 2: Run the offer tests and see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OfferAnsweredBotletTest,OfferForwardedBotletTest,OfferWithdrawnBotletTest' -Dsurefire.failIfNoSpecifiedTests=false`

Expected: FAIL — unresolved `TelegramClient`, old fused text and old `OWNER_EXPIRED` wording.

- [ ] **Step 3: Implement the offer botlets.**

- `OfferAnsweredBotlet.kt`: inject `TelegramClient` instead of `ListingTelegramSender`; `client.sendMessage(chatId, text(offer, outcome, customer, side, relayed), listOfNotNull(whatsapp, offerButton))`. Change `OWNER_EXPIRED` listing branch to `"⌛ Votre client n'a pas répondu à temps à l'offre"`. Build `text` as:
  ```kotlin
  val lines = mutableListOf("$answer n° ${offer.number}", labels.title(offer.listing))
  if (relayed) {
      lines.add("(refus relayé par l'agent du bien)")
  }
  return lines.joinToString("\n")
  ```
  Update its KDoc: event line / property line / relayed suffix line, plain text; keep the statement that no figure/document/comment/contact is sent and that the listing side says `Votre client`.
- `OfferForwardedBotlet.kt`: inject `TelegramClient`; `client.sendMessage(chatId, text(offer, buyer, toOwner), listOfNotNull(offerButton))`. Build lines:
  ```kotlin
  val lines = mutableListOf(
      "📥 ${buyer.party.fullName()} a signé l'offre n° ${offer.number}",
      labels.title(offer.listing),
  )
  if (toOwner) {
      lines.add("Elle a été transmise au propriétaire.")
  }
  return lines.joinToString("\n")
  ```
  Update its KDoc to the three-part plain-text message.
- `OfferWithdrawnBotlet.kt`: inject `TelegramClient`; `client.sendMessage(chatId, text(offer))` (no buttons); `text` = the three lines joined by `"\n"`. Update its KDoc to the three-part plain-text message.

- [ ] **Step 4: Run the offer tests and see them pass.**

Run: the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/bot/OfferAnsweredBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/bot/OfferForwardedBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/bot/OfferWithdrawnBotlet.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/bot/OfferAnsweredBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/bot/OfferForwardedBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/bot/OfferWithdrawnBotletTest.kt
git commit -m "feat(server): send offer Telegram notifications as structured text" -m "Refs #745"
```

---

### Task 4: Mandate offer message splits into event, mandate and detail lines

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotlet.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotletTest.kt`

**Interfaces:**
- Consumes: existing `TelegramClient.sendMessageRows(chatId, text, rows)`; `MandateTelegramLabels.line`, `MandateMailLabels.financingType`, `MandateMailLabels.titleDocuments`, `TenantFormatter`.
- Produces: `MandateOfferBotlet` text = `listOf("📋 Nouveau mandat", labels.line(mandate, formatter)) + listOfNotNull(purchaseLine) + "Expire le ${formatter.date(expiresAt)} à ${formatter.time(expiresAt)}."` joined by `"\n"`, where `private fun purchaseLine(mandate: MandateEntity): String? = listOfNotNull(MandateMailLabels.financingType(mandate)?.let { "Financement : $it" }, MandateMailLabels.titleDocuments(mandate)?.let { "Documents : $it" }).joinToString(" · ").ifBlank { null }`. Callback rows (`Accepter`, `Refuser`, `Voir détails`) are unchanged.

- [ ] **Step 1: Update the failing mandate offer tests first.**

In `MandateOfferBotletTest.kt` update the exact texts:
- search offer:
  ```
  📋 Nouveau mandat
  Location - Appartement (Bastos) - 150K/mois
  Expire le 15/01/2027 à 09:00.
  ```
- land purchase:
  ```
  📋 Nouveau mandat
  Achat - Terrain (Bastos) - 10M
  Financement : Comptant · Documents : Titre foncier · Plan de bornage
  Expire le 15/01/2027 à 09:00.
  ```
- listing offer:
  ```
  📋 Nouveau mandat
  Vente - Villa (Bastos) - 25M
  Expire le 15/01/2027 à 09:00.
  ```
- building sale offer:
  ```
  📋 Nouveau mandat
  Vente - Immeuble (Bastos) - 240M
  Expire le 15/01/2027 à 09:00.
  ```
- sale search test: assert `text.startsWith("📋 Nouveau mandat\nAchat - Appartement")` and `text.contains("\nAchat - Appartement (Bastos) - 250M\n")` or the existing contains ` - 250M`.
- sale listing test: assert `text.startsWith("📋 Nouveau mandat\nVente - Villa")`.
- no-neighbourhood test: assert `text.startsWith("📋 Nouveau mandat\nLocation - Appartement - 150K/mois")`.
- rename the search-offer test to `AC3 - a mandate offer sends the event line, the mandate line, the purchase detail and the expiry` and add `AC1 - the mandate offer stays a plain text message with its callback rows` verifying `client.sendMessageRows(eq(1000L), any(), any())` and `verifyNoMoreInteractions(client)`.

- [ ] **Step 2: Run the mandate offer test and see it fail.**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateOfferBotletTest' -Dsurefire.failIfNoSpecifiedTests=false`

Expected: FAIL on the old fused line.

- [ ] **Step 3: Implement the split in `MandateOfferBotlet.kt`.**

Replace `text(assignment, formatter)` and `purchase(mandate)` with the line list above. Keep the callbacks/rows construction unchanged. Update the KDoc: event line `📋 Nouveau mandat`, mandate line, purchase details line when present, expiry; plain text with the two callback rows (kept text-only so its callback can edit `message.text`).

- [ ] **Step 4: Run the mandate tests and see them pass.**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateOfferBotletTest,MandateApprovedBotletTest,MandateTelegramLabelsTest' -Dsurefire.failIfNoSpecifiedTests=false`

Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotlet.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateOfferBotletTest.kt
git commit -m "feat(server): split the mandate offer Telegram message into event and mandate lines" -m "Refs #745"
```

---

### Task 5: Visit messages flip to text with unchanged wording

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/bot/VisitRequestedBotlet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/bot/VisitReminderBotlet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/bot/VisitCancelledBotlet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/bot/VisitFeedbackBotlet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/bot/CoBrokerageVisitBotlet.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/bot/VisitRequestedBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/bot/VisitReminderBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/bot/VisitCancelledBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/bot/VisitFeedbackBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/bot/CoBrokerageVisitBotletTest.kt`

**Interfaces:**
- Consumes: `TelegramClient.sendMessage(chatId: Long, text: String, buttons: List<TelegramButton> = emptyList())`.
- Produces: each of the five botlets constructs `(tenantService, labels, client: TelegramClient[, clock])` in place of `(…, sender: ListingTelegramSender[, clock])` and sends `client.sendMessage(chatId, text, buttons)`; every message text and button list stays exactly as today (`VisitRequestedBotlet`, `VisitReminderBotlet`, `VisitCancelledBotlet`, `VisitFeedbackBotlet` and the four `CoBrokerageVisitBotlet` events: confirmed, reminder, cancelled, no-show).

- [ ] **Step 1: Update the failing visit tests first.**

In all five test classes replace `private val sender = mock<ListingTelegramSender>()` with `private val client = mock<TelegramClient>()`, construct the botlet with `client`, and replace every `verify(sender).send(eq(1000L), eq(listing), …)` with the same assertion on `client.sendMessage(eq(1000L), …)`, dropping the `eq(listing)` argument and keeping the existing matchers/captors (for example `verify(client).sendMessage(eq(1000L), text.capture(), buttons.capture())` or `verify(client).sendMessage(eq(1000L), any(), eq(emptyList<TelegramButton>()))`). Remove the `ListingTelegramSender` import and add `TelegramClient`.

Keep every existing expected text and button assertion byte-for-byte (the wording is unchanged), rename the primary exact-text test in each class to carry `AC3 - …`, and add one `AC1 - <message> is sent as a plain text message, never a photo` test per class:

```kotlin
@Test
fun `AC1 - the visit request is sent as a plain text message, never a photo`() {
    botlet.send(visit, customer, agent, listing, 1000L)

    verify(client).sendMessage(eq(1000L), any(), any())
    verifyNoMoreInteractions(client)
}
```

Use the same pattern in `VisitReminderBotletTest`, `VisitCancelledBotletTest`, `VisitFeedbackBotletTest` and in `CoBrokerageVisitBotletTest` for `sendConfirmed(visit, listing, searchAgent, 1000L)`.

- [ ] **Step 2: Run the visit tests and see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitRequestedBotletTest,VisitReminderBotletTest,VisitCancelledBotletTest,VisitFeedbackBotletTest,CoBrokerageVisitBotletTest,VisitTelegramLabelsTest' -Dsurefire.failIfNoSpecifiedTests=false`

Expected: FAIL — unresolved `TelegramClient` constructor/mocks.

- [ ] **Step 3: Implement the visit botlets.**

- In each of `VisitRequestedBotlet.kt`, `VisitReminderBotlet.kt`, `VisitCancelledBotlet.kt`, `VisitFeedbackBotlet.kt`: replace the `ListingTelegramSender` import/parameter with `TelegramClient` (`private val client: TelegramClient`) and `sender.send(...)` with `client.sendMessage(chatId, text, buttons)` (same arguments as today). Leave every text builder and button call unchanged. Keep their KDocs' wording description and remove any photo/sender claim if present.
- In `CoBrokerageVisitBotlet.kt`: replace the sender with `TelegramClient`; `sender.send(chatId, listing, text, buttons(visit, agent, tenant, withVisitLink))` becomes `client.sendMessage(chatId, text, buttons(visit, agent, tenant, withVisitLink))`; update the KDoc paragraph saying `[ListingTelegramSender]` sends the photo-as-caption to say the message is plain text through `TelegramClient.sendMessage`, with the same wording and buttons.

- [ ] **Step 4: Run the visit tests and see them pass.**

Run: the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/bot/VisitRequestedBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/bot/VisitReminderBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/bot/VisitCancelledBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/bot/VisitFeedbackBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/bot/CoBrokerageVisitBotlet.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/bot/VisitRequestedBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/bot/VisitReminderBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/bot/VisitCancelledBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/bot/VisitFeedbackBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/bot/CoBrokerageVisitBotletTest.kt
git commit -m "feat(server): send visit Telegram notifications as plain text" -m "Refs #745"
```

---

### Task 6: Sweep publication-only use, KDocs and verification (AC2, AC5)

**Files:** none expected; fix any leftover KDoc/import from the sweep.

- [ ] **Step 1: Grep that only listing publication uses the photo sender.**

Run:
```bash
git grep -n 'ListingTelegramSender' -- modules/ndopify-server/src/main/kotlin
git grep -n 'ListingTelegramSender' -- modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit || true
git grep -n 'ListingTelegramSender\|photo\|caption' -- modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/*/server/bot/*.kt
```
Expected: the main-source uses are `listing/server/bot/ListingTelegramSender.kt` and `listing/server/bot/ListingPublishedBotlet.kt`; the match/offer/mandate/visit grep prints nothing; the `photo|caption` grep hits only `ListingTelegramSender.kt` and `ListingPublishedBotlet.kt` KDoc (and no other botlet claims a photo/caption). If any other botlet appears, switch it to `TelegramClient` and update its tests as in its domain task.

- [ ] **Step 2: Check the shared copy and e-mail files are untouched.**

Run:
```bash
git diff --stat main...HEAD
git diff --name-only main...HEAD | grep -E '\.mjml$|ListingSentBackCopy|ndopify-dto|ndopify-web|ndopify-partner-central|ndopify-esignature|src/main/resources/db' || true
```
Expected: the diff is limited to `modules/ndopify-server` bot/label/notifier Kotlin sources and their tests; the second command prints nothing. `ListingSentBackCopy.kt`, every `.mjml` template, DTOs, endpoints, migrations, configuration and web apps are unchanged.

- [ ] **Step 3: Run the focused non-DB unit tests.**

Run:
```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ListingPublishedBotletTest,ListingSentBackBotletTest,ListingTelegramSenderTest,MatchAnsweredBotletTest,MatchInterestBotletTest,MatchVisitAgentNudgeBotletTest,MatchAutoProposedBotletTest,OfferAnsweredBotletTest,OfferForwardedBotletTest,OfferWithdrawnBotletTest,MandateOfferBotletTest,MandateApprovedBotletTest,VisitRequestedBotletTest,VisitReminderBotletTest,VisitCancelledBotletTest,VisitFeedbackBotletTest,CoBrokerageVisitBotletTest,VisitTelegramLabelsTest,TelegramClientTest' -Dsurefire.failIfNoSpecifiedTests=false
```
Expected: PASS.

- [ ] **Step 4: Run the full server verification (lock `db`).**

Run: `mvn -pl modules/ndopify-server -am verify`

Expected: BUILD SUCCESS — ktlint, the full test suite (local MySQL root/no password and SMTP on `localhost:1025` required) and the JaCoCo coverage gate.

- [ ] **Step 5: Commit any remaining change.**

If the sweep changed anything, commit only those files with `docs(server): update Telegram KDocs for the text-first notifications` and `Refs #745`; otherwise no commit.

## QA

The profile configures no `qa` block (`qa.ui` and `qa.api` are off), and this story changes only how `ndopify-server` composes the Telegram messages it sends through its own `TelegramClient`. The deployed environment cannot change the chosen message structure, the text-only decision or the publication photo-or-text decision; `ndopify-server`'s unit, job and endpoint tests prove them, and the full server verification proves the module.

```yaml
- ac: AC1
  type: covered
  title: The 14 flipped events are sent as plain text with no photo, image transform or storage read
  note: MatchAnsweredBotletTest, MatchInterestBotletTest, MatchVisitAgentNudgeBotletTest, OfferAnsweredBotletTest, OfferForwardedBotletTest, OfferWithdrawnBotletTest, VisitRequestedBotletTest, VisitReminderBotletTest, VisitCancelledBotletTest, VisitFeedbackBotletTest, CoBrokerageVisitBotletTest and MandateOfferBotletTest assert sendMessage/sendMessageRows and no sendPhoto or image collaborator; the botlets no longer depend on ListingTelegramSender or the image service, so TEST has nothing different to observe.

- ac: AC2
  type: covered
  title: Listing publication keeps its photo-or-text decision and is the only photo sender
  note: ListingTelegramSenderTest pins the cover photo under the 1,024-code-point caption limit and every fallback to text, ListingPublishedBotletTest pins the two-line publication caption and ListingTelegramSender is injected only by ListingPublishedBotlet; the decision is pure in-process logic the deployment cannot alter.

- ac: AC3
  type: covered
  title: Every notification uses the event-line, property-line, detail-lines structure with the specified wording
  note: Every botlet test pins its exact complete text, and TelegramPublishListingsJobTest and TelegramMatchAnsweredEndpointTest pin the new lines through the job/endpoint; the text is composed in Kotlin before the Telegram call, so no environment setting changes it.

- ac: AC4
  type: covered
  title: The listing-side owner-expired offer answer reads Votre client
  note: OfferAnsweredBotletTest asserts the listing-side OWNER_EXPIRED text (AC4-named test) and keeps the search-side outcome and other outcomes unchanged; it is a pure copy branch in the botlet.

- ac: AC5
  type: covered
  title: KDocs updated and ndopify-server verification passes
  note: Task 6 greps ListingTelegramSender usage and stale photo/caption KDocs and runs mvn -pl modules/ndopify-server -am verify (ktlint, full tests, JaCoCo gate); static docs and the build have no deployed behavior to check.
```
