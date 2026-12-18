# #744 Always show "Contacter sur WhatsApp" as the last Telegram button — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every Telegram message the server sends places the `Contacter sur WhatsApp` button last in its keyboard, after every other button, through one shared button-building structure that existing and future messages use.

**Architecture:** `ndopify-server` only. A new `platform/telegram/TelegramButtons` helper owns the WhatsApp button label, builds the button, and orders any keyboard so `Contacter sur WhatsApp` is last. `TelegramClient` routes every outgoing keyboard (flat button lists, grouped rows, edited messages, photo captions) through the same ordering, and the botlets that currently build WhatsApp first — plus the visit button builders that already order it last — build through the helper. No DTO, REST API, database, configuration, e-mail, web-app or Telegram wire-format change.

**Tech Stack:** Kotlin 2.3, Spring Boot, JUnit 5 + `kotlin.test`, `mockito-kotlin`, Maven with ktlint and JaCoCo.

**Spec:** [story #744](https://github.com/wutsi/ndopify-mono/issues/744) — the original request, enriched context, acceptance criteria AC1–AC4, assumptions and scope. `UI: no`: server-built Telegram notifications, no prototype.

## Global Constraints

- **BIND-1:** follow [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md). `ndopify-server` only; UI copy and button labels are French, code, comments, KDoc and docs are English; assertions use `kotlin.test` and mocks `mockito-kotlin`; tests mirror the main package.
- **DRY-1 / SOC-1 / KISS-1 / KISS-5:** the label `Contacter sur WhatsApp`, its `PhoneNumberUtils.toWhatsappUrl` construction and the ordering rule each exist once, in `platform/telegram/TelegramButtons`. Botlets call the helper; no botlet keeps its own `TelegramButton("Contacter sur WhatsApp", …)` literal. `TelegramClient` uses the same ordering function, not a second copy of it.
- **TDD-1 / TDD-2 / TDD-3 / TDD-7 / TDD-8:** write each new test first and see it fail; assert the observable button list and the outgoing keyboard payload, not private helpers; tests carry the `AC<n> - …` label of the criterion they prove.
- **YAGNI-1 / YAGNI-2:** no DTO, endpoint, configuration, migration, feature flag, message copy, URL, label, callback-data or web-app change. Do not add a WhatsApp button to a message that does not carry one, and do not reorder buttons other than moving `Contacter sur WhatsApp` last.
- **DOC-3:** update every botlet KDoc and template comment this change makes false (several say WhatsApp then Partner Central); do not narrate the feature in `AGENTS.md`.
- **TELEGRAM / PRIV:** the `Contacter sur WhatsApp` URL stays `PhoneNumberUtils.toWhatsappUrl(number)` → `https://wa.me/<digits>`; a null, blank or whitespace-only number omits the button; no phone number enters the message text or a log.
- **Verification:**
  - focused: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='…' -Dsurefire.failIfNoSpecifiedTests=false`
  - final: `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo; endpoint tests need local MySQL, root without password, and SMTP on `localhost:1025`, lock `db`).

## Review Focus

1. **One source of the rule, two enforcement points.** `TelegramButtons` owns the label, construction and ordering; the botlets use it, and `TelegramClient` applies `TelegramButtons.keyboard` / `TelegramButtons.rows` to every keyboard it posts. A botlet calling `TelegramButton("Contacter sur WhatsApp", …)` directly, a client method bypassing the ordering, or an ordering function copied elsewhere is a DRY-1 finding.
2. **The exact label, not a URL guess.** Ordering matches the exact text constant `TelegramButtons.WHATSAPP`; other links (including a `wa.me` URL under another label) stay in place. `whatsapp(number)` trims, treats null/blank as absent, and never produces `https://wa.me/`.
3. **Grouped rows, edits and photos.** `sendMessageRows` keeps the other rows and buttons in order, drops empty rows as before, and moves a WhatsApp button to its own new final row. `editMessageText` and both `sendPhoto` overloads use the same `toKeyboard` ordering; an empty keyboard keeps today's empty-list behavior.
4. **Six botlets and their tests.** `OfferAnsweredBotlet`, `MatchAnsweredBotlet`, `MatchAutoProposedBotlet`, `MatchVisitAgentNudgeBotlet`, `MatchInterestBotlet` and `MandateApprovedBotlet` produce the Partner Central button first and WhatsApp last. Tests that pinned the old order are updated (not loosened): labels and URLs still asserted, single-button and missing-URL/number cases still asserted.
5. **Visit messages stay exactly as they were.** `VisitTelegramLabels.buttons` and `CoBrokerageVisitBotlet.buttons` produce the same ordered lists as today through the shared helper; visit tests must pass unchanged except for new `AC2` coverage.
6. **Stale KDoc.** Botlet KDocs that describe "contact WhatsApp then open the mandate/offer" must describe the new order (Partner Central first, WhatsApp last).

---

### Task 1: Shared `TelegramButtons` builder and ordering

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramButtons.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramButtonsTest.kt`

**Interfaces:**
- Consumes: `TelegramButton`, `PhoneNumberUtils.toWhatsappUrl`.
- Produces:
  - `TelegramButtons.WHATSAPP: String` = `"Contacter sur WhatsApp"`
  - `TelegramButtons.whatsapp(number: String?): TelegramButton?` — trims; null/blank returns null; else `TelegramButton(WHATSAPP, url = PhoneNumberUtils.toWhatsappUrl(number))`
  - `TelegramButtons.keyboard(buttons: List<TelegramButton?>): List<TelegramButton>` — drops nulls, keeps non-WhatsApp buttons in supplied order, appends every WhatsApp button last in supplied order
  - `TelegramButtons.rows(rows: List<List<TelegramButton>>): List<List<TelegramButton>>` — drops empty rows; without WhatsApp returns the non-empty rows unchanged; with WhatsApp removes WhatsApp buttons from their rows, drops rows left empty, and appends each WhatsApp button as its own final row

- [ ] **Step 1: Write the failing tests in `TelegramButtonsTest.kt`.**

```kotlin
package com.wutsi.ndopify.platform.telegram

import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TelegramButtonsTest {
    private val whatsapp = TelegramButton("Contacter sur WhatsApp", url = "https://wa.me/237600000001")
    private val mandate = TelegramButton("Voir le mandat", url = "https://partner.ndopify.com/mandates/1")
    private val offer = TelegramButton("Voir l'offre", url = "https://partner.ndopify.com/offers/5001")
    private val accept = TelegramButton("Accepter", callbackData = "accept:9")
    private val decline = TelegramButton("Refuser", callbackData = "decline:9")

    @Test
    fun `AC3 - the WhatsApp button is ordered last whatever its supplied position`() {
        assertEquals(listOf(mandate, offer, whatsapp), TelegramButtons.keyboard(listOf(whatsapp, mandate, offer)))
        assertEquals(listOf(mandate, offer, whatsapp), TelegramButtons.keyboard(listOf(mandate, whatsapp, offer)))
        assertEquals(listOf(mandate, offer), TelegramButtons.keyboard(listOf(mandate, offer)))
        assertEquals(listOf(mandate, offer), TelegramButtons.keyboard(listOf(mandate, null, offer)))
    }

    @Test
    fun `AC3 - a grouped keyboard moves the WhatsApp button to its own last row`() {
        assertEquals(
            listOf(listOf(accept, decline), listOf(offer), listOf(whatsapp)),
            TelegramButtons.rows(listOf(listOf(accept, decline), listOf(whatsapp, offer))),
        )
        assertEquals(
            listOf(listOf(accept, decline), listOf(offer)),
            TelegramButtons.rows(listOf(listOf(accept, decline), listOf(offer))),
        )
    }

    @Test
    fun `AC3 - the WhatsApp button is built from a number or omitted when blank`() {
        assertEquals(whatsapp, TelegramButtons.whatsapp("+237 6 00 00 00 01"))
        assertEquals(whatsapp, TelegramButtons.whatsapp("  +237 6 00 00 00 01  "))
        assertNull(TelegramButtons.whatsapp(null))
        assertNull(TelegramButtons.whatsapp(""))
        assertNull(TelegramButtons.whatsapp("   "))
    }
}
```

- [ ] **Step 2: Run the test and see it fail.**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramButtonsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — unresolved `TelegramButtons`.

- [ ] **Step 3: Implement `TelegramButtons.kt`.**

```kotlin
package com.wutsi.ndopify.platform.telegram

import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.util.PhoneNumberUtils

/**
 * The one place Telegram keyboards are assembled: it owns the contact button's label, builds it, and orders every
 * keyboard so `Contacter sur WhatsApp` is always the last button (#744).
 */
object TelegramButtons {
    const val WHATSAPP = "Contacter sur WhatsApp"

    /** The WhatsApp contact button for [number], or null when the number is null or blank. */
    fun whatsapp(number: String?): TelegramButton? =
        number?.trim()?.ifBlank { null }?.let { TelegramButton(WHATSAPP, url = PhoneNumberUtils.toWhatsappUrl(it)) }

    /**
     * Drops nulls, keeps every other button in its supplied order, and moves each `Contacter sur WhatsApp` button to
     * the end.
     */
    fun keyboard(buttons: List<TelegramButton?>): List<TelegramButton> {
        val present = buttons.filterNotNull()
        val (whatsapp, others) = present.partition { it.text == WHATSAPP }
        return others + whatsapp
    }

    /**
     * Orders grouped rows for `sendMessageRows`: drops empty rows, keeps the other buttons in their rows and order,
     * and puts each `Contacter sur WhatsApp` button in its own final row.
     */
    fun rows(rows: List<List<TelegramButton>>): List<List<TelegramButton>> {
        val present = rows.filter { it.isNotEmpty() }
        val whatsapp = present.flatten().filter { it.text == WHATSAPP }
        if (whatsapp.isEmpty()) {
            return present
        }
        val others = present.map { row -> row.filterNot { it.text == WHATSAPP } }.filter { it.isNotEmpty() }
        return others + whatsapp.map { listOf(it) }
    }
}
```

- [ ] **Step 4: Run the test and see it pass.**

Run: the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramButtons.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramButtonsTest.kt
git commit -m "feat(server): add one Telegram button builder that places WhatsApp last" -m "Refs #744"
```

---

### Task 2: Order every keyboard at the `TelegramClient` boundary

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramClient.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramClientTest.kt`

**Interfaces:**
- Consumes: `TelegramButtons.keyboard`, `TelegramButtons.rows` from Task 1.
- Produces: `sendMessage`, `sendMessageRows`, `editMessageText` and both `sendPhoto` overloads post keyboards with `Contacter sur WhatsApp` last; every other keyboard and empty-keyboard payload is unchanged.

- [ ] **Step 1: Add the failing tests to `TelegramClientTest.kt`.**

```kotlin
@Test
fun `AC3 - sendMessage posts the WhatsApp button last`() {
    doReturn(TelegramMessageResponse(ok = true))
        .whenever(http).post(eq("$base/sendMessage"), any(), eq(TelegramMessageResponse::class.java), eq(emptyMap()))

    client.sendMessage(
        123L,
        "Offre",
        listOf(
            TelegramButton("Contacter sur WhatsApp", url = "https://wa.me/237600000001"),
            TelegramButton("Voir le mandat", url = "https://pc.example/mandates/11"),
        ),
    )

    verify(http).post(
        eq("$base/sendMessage"),
        eq(
            mapOf(
                "chat_id" to 123L,
                "text" to "Offre",
                "reply_markup" to mapOf(
                    "inline_keyboard" to listOf(
                        listOf(mapOf("text" to "Voir le mandat", "url" to "https://pc.example/mandates/11")),
                        listOf(mapOf("text" to "Contacter sur WhatsApp", "url" to "https://wa.me/237600000001")),
                    ),
                ),
            ),
        ),
        eq(TelegramMessageResponse::class.java),
        eq(emptyMap()),
    )
}

@Test
fun `AC3 - sendMessageRows moves the WhatsApp button to its own final row`() {
    doReturn(TelegramMessageResponse(ok = true))
        .whenever(http).post(eq("$base/sendMessage"), any(), eq(TelegramMessageResponse::class.java), eq(emptyMap()))

    client.sendMessageRows(
        123L,
        "Digest",
        listOf(
            listOf(TelegramButton("Accepter", "accept:9"), TelegramButton("Refuser", "decline:9")),
            listOf(
                TelegramButton("Contacter sur WhatsApp", url = "https://wa.me/237600000001"),
                TelegramButton("Voir le mandat", url = "https://pc.example/mandates/11"),
            ),
        ),
    )

    verify(http).post(
        eq("$base/sendMessage"),
        eq(
            mapOf(
                "chat_id" to 123L,
                "text" to "Digest",
                "reply_markup" to mapOf(
                    "inline_keyboard" to listOf(
                        listOf(
                            mapOf("text" to "Accepter", "callback_data" to "accept:9"),
                            mapOf("text" to "Refuser", "callback_data" to "decline:9"),
                        ),
                        listOf(mapOf("text" to "Voir le mandat", "url" to "https://pc.example/mandates/11")),
                        listOf(
                            mapOf("text" to "Contacter sur WhatsApp", "url" to "https://wa.me/237600000001"),
                        ),
                    ),
                ),
            ),
        ),
        eq(TelegramMessageResponse::class.java),
        eq(emptyMap()),
    )
}

@Test
fun `AC3 - editMessageText posts the WhatsApp button last`() {
    doReturn(TelegramMessageResponse(ok = true))
        .whenever(http).post(eq("$base/editMessageText"), any(), eq(TelegramMessageResponse::class.java), eq(emptyMap()))

    client.editMessageText(
        123L,
        50L,
        "Mandat accepté.",
        listOf(
            TelegramButton("Contacter sur WhatsApp", url = "https://wa.me/237600000001"),
            TelegramButton("Voir le mandat", url = "https://npc.example/mandates/10"),
        ),
    )

    verify(http).post(
        eq("$base/editMessageText"),
        eq(
            mapOf(
                "chat_id" to 123L,
                "message_id" to 50L,
                "text" to "Mandat accepté.",
                "reply_markup" to mapOf(
                    "inline_keyboard" to listOf(
                        listOf(mapOf("text" to "Voir le mandat", "url" to "https://npc.example/mandates/10")),
                        listOf(mapOf("text" to "Contacter sur WhatsApp", "url" to "https://wa.me/237600000001")),
                    ),
                ),
            ),
        ),
        eq(TelegramMessageResponse::class.java),
        eq(emptyMap()),
    )
}

@Test
fun `AC3 - sendPhoto posts the WhatsApp button last`() {
    val photoUrl = "https://ik.imagekit.io/key/photo.jpg"
    doReturn(TelegramMessageResponse(ok = true))
        .whenever(http).post(eq("$base/sendPhoto"), any(), eq(TelegramMessageResponse::class.java), eq(emptyMap()))

    client.sendPhoto(
        123L,
        photoUrl,
        "En ligne",
        listOf(
            TelegramButton("Contacter sur WhatsApp", url = "https://wa.me/237600000001"),
            TelegramButton("Voir l'annonce", url = "https://www.ndopify.com/listing"),
        ),
    )

    verify(http).post(
        eq("$base/sendPhoto"),
        eq(
            mapOf(
                "chat_id" to 123L,
                "photo" to photoUrl,
                "caption" to "En ligne",
                "reply_markup" to mapOf(
                    "inline_keyboard" to listOf(
                        listOf(mapOf("text" to "Voir l'annonce", "url" to "https://www.ndopify.com/listing")),
                        listOf(mapOf("text" to "Contacter sur WhatsApp", "url" to "https://wa.me/237600000001")),
                    ),
                ),
            ),
        ),
        eq(TelegramMessageResponse::class.java),
        eq(emptyMap()),
    )
}
```

- [ ] **Step 2: Run the tests and see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramClientTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — WhatsApp stays first in the posted keyboards.

- [ ] **Step 3: Apply the ordering in `TelegramClient.kt`.**

- In `sendMessageRows`, replace `val keyboard = rows.filter { row -> row.isNotEmpty() }.map { row -> row.map { button -> button.toPayload() } }` with `val keyboard = TelegramButtons.rows(rows).map { row -> row.map { button -> button.toPayload() } }`.
- In the private `List<TelegramButton>.toKeyboard()`, replace `map { button -> listOf(button.toPayload()) }` with `TelegramButtons.keyboard(this).map { button -> listOf(button.toPayload()) }`.
- Leave the empty-keyboard guards in `sendMessage`, `sendPhoto` and `sendMessageRows`, and the empty `inline_keyboard` in `editMessageText`, as they are; `TelegramButtons.keyboard(emptyList())` and `TelegramButtons.rows(emptyList())` return empty lists.
- Update `TelegramClient` KDoc only if it describes keyboard ordering; do not add a second ordering implementation.

- [ ] **Step 4: Run the tests and see them pass.**

Run: the Step 2 command. Expected: PASS — the existing keyboard tests stay green.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramClient.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramClientTest.kt
git commit -m "feat(server): order every Telegram keyboard with WhatsApp last" -m "Refs #744"
```

---

### Task 3: Six botlets build their WhatsApp keyboard through the shared helper

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/bot/OfferAnsweredBotlet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchAnsweredBotlet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchAutoProposedBotlet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchVisitAgentNudgeBotlet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchInterestBotlet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateApprovedBotlet.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/bot/OfferAnsweredBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchAnsweredBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchAutoProposedBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchVisitAgentNudgeBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchInterestBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateApprovedBotletTest.kt`

**Interfaces:**
- Consumes: `TelegramButtons.whatsapp(number: String?): TelegramButton?` and `TelegramButtons.keyboard(buttons: List<TelegramButton?>): List<TelegramButton>` from Task 1.
- Produces: each botlet's keyboard is the Partner Central button (`Voir l'offre` / `Voir le mandat`) when available, then `Contacter sur WhatsApp` when available; a missing tenant URL or party number yields exactly the remaining button(s) as today; no botlet builds the WhatsApp label or URL itself.

- [ ] **Step 1: Write the failing tests in the six botlet test classes.**

Update the existing order-pinning tests (rename them to carry `AC1 - ` and keep their text/other assertions):

- `OfferAnsweredBotletTest.kt`: `AC1 - a signature` expects `listOf(TelegramButton("Voir l'offre", url = "https://partner.ndopify.com/offers/5001"), TelegramButton("Contacter sur WhatsApp", url = "https://wa.me/237600000001"))`.
- `MatchAnsweredBotletTest.kt`: rename `a customer with a WhatsApp number is contacted before the mandate is opened` to `AC1 - a customer with a WhatsApp number gets the mandate button then WhatsApp`, expecting `listOf(TelegramButton("Voir le mandat", url = "https://partner.ndopify.com/mandates/1"), TelegramButton("Contacter sur WhatsApp", url = "https://wa.me/237600000001"))`.
- `MatchAutoProposedBotletTest.kt`: rename `one message names the customer and every property, with the two buttons` to `AC1 - one message names the customer and every property, with WhatsApp last`; assert `listOf("Voir le mandat", "Contacter sur WhatsApp")`, `buttons.firstValue.first().url == "https://partner.ndopify.com/mandates/1"` and `buttons.firstValue.last().url == "https://wa.me/237690000000"`.
- `MatchVisitAgentNudgeBotletTest.kt`: rename the nudge test to `AC1 - the nudge names the customer, the property and the two next steps, with WhatsApp last`; expect `TelegramButton("Voir le mandat", url = "https://partner.ndopify.com/mandates/204#match-9001")` then `TelegramButton("Contacter sur WhatsApp", url = "https://wa.me/237699000001")`.
- `MatchInterestBotletTest.kt`: rename `a customer with a WhatsApp number gets a contact button` to `AC1 - a customer with a WhatsApp number gets the contact button after the mandate`; expect `TelegramButton("Voir le mandat", url = "https://partner.ndopify.com/mandates/5")` then `TelegramButton("Contacter sur WhatsApp", url = "https://wa.me/237600000001")`.
- `MandateApprovedBotletTest.kt`: rename `a search approval carries its criteria and the two buttons` to `AC1 - a search approval carries its criteria, with WhatsApp last`; expect `[Voir le mandat, Contacter sur WhatsApp]`.

Keep every existing single-button, missing-number, missing-Partner-Central and no-button assertion unchanged.

- [ ] **Step 2: Run the six tests and see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OfferAnsweredBotletTest,MatchAnsweredBotletTest,MatchAutoProposedBotletTest,MatchVisitAgentNudgeBotletTest,MatchInterestBotletTest,MandateApprovedBotletTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — WhatsApp is still first in each two-button list.

- [ ] **Step 3: Update the six botlets.**

In each botlet, replace the `customer.whatsappNumber?.trim()?.ifBlank { null }?.let { … TelegramButton("Contacter sur WhatsApp", …) }` block with `TelegramButtons.whatsapp(customer.whatsappNumber)` (keep `OfferAnsweredBotlet`'s `if (side == OfferAnswerSide.SEARCH && outcome is OfferAnswerOutcome)` guard), replace its `listOfNotNull(whatsapp, …Button)` with `TelegramButtons.keyboard(listOf(…Button, whatsapp))`, remove the now-unused `PhoneNumberUtils` import, and add `import com.wutsi.ndopify.platform.telegram.TelegramButtons`:

- `OfferAnsweredBotlet`: `TelegramButtons.keyboard(listOf(offerButton, whatsapp))`.
- `MatchAnsweredBotlet`: `TelegramButtons.keyboard(listOf(mandateButton, whatsapp))`.
- `MatchAutoProposedBotlet`: `TelegramButtons.keyboard(listOf(mandateButton, whatsapp))`.
- `MatchVisitAgentNudgeBotlet`: `TelegramButtons.keyboard(listOf(mandateButton, whatsapp))`.
- `MatchInterestBotlet`: `TelegramButtons.keyboard(listOf(mandateButton, whatsapp))`.
- `MandateApprovedBotlet`: `TelegramButtons.keyboard(listOf(mandateButton, whatsapp))`.

Update the KDocs that describe the old order: `MatchAnsweredBotlet`, `MatchAutoProposedBotlet` and `MandateApprovedBotlet` say the buttons open the mandate on Partner Central, then contact the customer on WhatsApp; `MatchVisitAgentNudgeBotlet` says the buttons open the match on its mandate's page, then contact the customer on WhatsApp; `MatchInterestBotlet` says the `Voir le mandat` button opens the search's page on Partner Central and, last, the `Contacter sur WhatsApp` button appears when the customer has a number.

- [ ] **Step 4: Run the six tests and see them pass.**

Run: the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/bot/OfferAnsweredBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchAnsweredBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchAutoProposedBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchVisitAgentNudgeBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchInterestBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateApprovedBotlet.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/bot/OfferAnsweredBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchAnsweredBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchAutoProposedBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchVisitAgentNudgeBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchInterestBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/bot/MandateApprovedBotletTest.kt
git commit -m "feat(server): build the WhatsApp button last in offer, match and mandate botlets" -m "Refs #744"
```

---

### Task 4: Visit button builders use the shared helper and keep their order (AC2)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/bot/VisitTelegramLabels.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/bot/CoBrokerageVisitBotlet.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/bot/VisitTelegramLabelsTest.kt`

**Interfaces:**
- Consumes: `TelegramButtons.whatsapp` and `TelegramButtons.keyboard` from Task 1.
- Produces: `VisitTelegramLabels.buttons` and `CoBrokerageVisitBotlet.buttons` return the same ordered lists as today (`Voir la visite` then `Contacter sur WhatsApp`, or whichever one exists), built through the helper.

- [ ] **Step 1: Add the failing/pinning test to `VisitTelegramLabelsTest.kt`.**

Add `import com.wutsi.ndopify.platform.telegram.model.TelegramButton` and:

```kotlin
@Test
fun `AC2 - the visit buttons keep the WhatsApp button last`() {
    val tenantWithUrl = tenant.copy(partnerCentralUrl = "https://partner.ndopify.com/")

    assertEquals(
        listOf(
            TelegramButton("Voir la visite", url = "https://partner.ndopify.com/visits/1"),
            TelegramButton("Contacter sur WhatsApp", url = "https://wa.me/237600000001"),
        ),
        visitLabels.buttons(visit, listing, customer, tenantWithUrl),
    )
    assertEquals(
        listOf(TelegramButton("Contacter sur WhatsApp", url = "https://wa.me/237600000001")),
        visitLabels.buttons(visit, listing, customer, tenant.copy(partnerCentralUrl = null)),
    )
}
```

- [ ] **Step 2: Run the visit tests and see the new test pass on the current behavior.**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitTelegramLabelsTest,VisitRequestedBotletTest,VisitReminderBotletTest,VisitCancelledBotletTest,VisitFeedbackBotletTest,CoBrokerageVisitBotletTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS — these messages already place WhatsApp last; this test pins the unchanged behavior.

- [ ] **Step 3: Route the visit buttons through `TelegramButtons`.**

- `VisitTelegramLabels.buttons`: wrap its `listOfNotNull(…)` in `TelegramButtons.keyboard(…)`, replace the WhatsApp `let { number -> TelegramButton("Contacter sur WhatsApp", url = PhoneNumberUtils.toWhatsappUrl(number)) }` with `TelegramButtons.whatsapp(whatsappNumber(visit, listing, customer))`, remove the unused `PhoneNumberUtils` import and add `TelegramButtons`. Keep the KDoc statement of order (`Voir la visite`, then `Contacter sur WhatsApp`).
- `CoBrokerageVisitBotlet.buttons`: wrap its `listOfNotNull(…)` in `TelegramButtons.keyboard(…)`, replace its WhatsApp `let { number -> … }` with `TelegramButtons.whatsapp(agent.whatsappNumber)`, remove the unused `PhoneNumberUtils` import and add `TelegramButtons`. Keep its KDoc (it already says `Voir la visite` plus `Contacter sur WhatsApp`).

- [ ] **Step 4: Run the visit tests and see them pass.**

Run: the Step 2 command. Expected: PASS — all existing expected lists stay exactly as they were.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/bot/VisitTelegramLabels.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/bot/CoBrokerageVisitBotlet.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/bot/VisitTelegramLabelsTest.kt
git commit -m "refactor(server): build visit Telegram buttons through the shared helper" -m "Refs #744"
```

---

### Task 5: Verify the server change (AC4)

**Files:** none (verification only).

- [ ] **Step 1: Check one source of the rule.**
  Run:
  ```bash
  git grep -n 'TelegramButton("Contacter sur WhatsApp"' -- modules/ndopify-server/src/main/kotlin || true
  git grep -n 'toWhatsappUrl' -- modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/bot modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/bot || true
  ```
  Expected: no output from either — no botlet builds the WhatsApp label or URL directly; `TelegramButtons.kt` is the only Telegram source using `toWhatsappUrl`.

- [ ] **Step 2: Run the focused Telegram, offer, match, mandate and visit tests.**
  Run:
  ```bash
  mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramButtonsTest,TelegramClientTest,OfferAnsweredBotletTest,MatchAnsweredBotletTest,MatchAutoProposedBotletTest,MatchVisitAgentNudgeBotletTest,MatchInterestBotletTest,MandateApprovedBotletTest,VisitTelegramLabelsTest,VisitRequestedBotletTest,VisitReminderBotletTest,VisitCancelledBotletTest,VisitFeedbackBotletTest,CoBrokerageVisitBotletTest' -Dsurefire.failIfNoSpecifiedTests=false
  ```
  Expected: PASS.

- [ ] **Step 3: Run the full server verification (lock `db`).**
  Run: `mvn -pl modules/ndopify-server -am verify`
  Expected: BUILD SUCCESS — ktlint, the full test suite (with the local MySQL root/no-password and SMTP on `localhost:1025` required by `ndopify-server/AGENTS.md`) and the JaCoCo coverage gate.

- [ ] **Step 4: Review the diff.**
  Run: `git diff --stat main...HEAD`
  Expected: only `platform/telegram` (`TelegramButtons.kt`, `TelegramClient.kt`), the six offer/match/mandate botlets, `VisitTelegramLabels.kt`, `CoBrokerageVisitBotlet.kt` and their tests; no DTO, endpoint, migration, configuration, mail template, web app or `docs/prototype/` change.

- [ ] **Step 5: Commit any remaining change.**
  If Tasks 1–4 already committed everything, no commit is needed; otherwise commit only the files listed in Step 4 with `feat(server): always place the WhatsApp button last on Telegram` and `Refs #744`.

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), and this story changes only the order of buttons in server-built Telegram keyboards. The deployed environment cannot change that ordering, so every criterion is `covered` by `ndopify-server`'s unit tests and build; a check on TEST would add nothing.

```yaml
- ac: AC1
  type: covered
  title: Offer, match and mandate messages put the WhatsApp button last after the Partner Central button
  note: OfferAnsweredBotletTest, MatchAnsweredBotletTest, MatchAutoProposedBotletTest, MatchVisitAgentNudgeBotletTest, MatchInterestBotletTest and MandateApprovedBotletTest assert the exact ordered button lists (with the AC1-named tests); order is pure Kotlin logic the deployed environment cannot change.

- ac: AC2
  type: covered
  title: Visit messages keep the WhatsApp button last after Voir la visite
  note: VisitTelegramLabelsTest and the visit botlet tests (VisitRequestedBotletTest, VisitReminderBotletTest, VisitCancelledBotletTest, VisitFeedbackBotletTest, CoBrokerageVisitBotletTest) assert the exact ordered lists for request, reminder, cancellation, feedback and co-brokerage visit messages; the deployed environment cannot alter an in-memory list.

- ac: AC3
  type: covered
  title: TelegramClient sends every keyboard with Contacter sur WhatsApp last, rows and photo/edit keyboards included
  note: TelegramButtonsTest and TelegramClientTest assert the ordering for flat keyboards, grouped rows, edited messages and photo captions in the posted payload; the payload is assembled deterministically before the HTTP call.

- ac: AC4
  type: covered
  title: The old-order tests now assert WhatsApp last and mvn verify passes
  note: Task 5 runs the whole ndopify-server suite, ktlint and the JaCoCo coverage gate, and the AC1-AC3 tests pin the new order; the deployed environment cannot alter test sources or the build.
```
