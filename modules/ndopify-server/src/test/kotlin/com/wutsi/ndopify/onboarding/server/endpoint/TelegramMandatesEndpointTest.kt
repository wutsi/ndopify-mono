package com.wutsi.ndopify.onboarding.server.endpoint

import com.wutsi.ndopify.config.platform.TelegramConfiguration
import com.wutsi.ndopify.onboarding.server.conversation.ChatCapabilities
import com.wutsi.ndopify.onboarding.server.conversation.ChatMenuCommand
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingMenu
import com.wutsi.ndopify.platform.telegram.model.TelegramBotCommand
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingMandatesEndpoint.sql"])
class TelegramMandatesEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    private fun mandateButton(label: String, id: Long) =
        TelegramButton(label, url = "https://npc.example/mandates/$id")

    private fun nextButton(page: Int) =
        TelegramButton(OnboardingCopy.MANDATES_NEXT, callbackData = "onb:${OnboardingActions.mandatesPage(page)}")

    private fun previousButton(page: Int) =
        TelegramButton(
            OnboardingCopy.MANDATES_PREVIOUS,
            callbackData = "onb:${OnboardingActions.mandatesPage(page)}",
        )

    private fun pageOneButtons() = listOf(
        mandateButton("📋 n° 216 · 350K · Sandrine · Bastos +2", 216L),
        mandateButton("📋 n° 214 · 60M · Boris · Bonamoussadi +1", 214L),
        mandateButton("📋 n° 208 · 175K · Chantal · Bastos", 208L),
        mandateButton("📋 n° 203 · 150K · Étienne · Bastos", 203L),
        mandateButton("📋 n° 197 · 45M · Mireille · Bonapriso", 197L),
        nextButton(2),
    )

    @Test
    fun `AC1 - the bot menu carries Mes mandats last and mandates matches case-insensitively with an optional bot suffix`() {
        assertEquals(
            TelegramBotCommand("mandates", "Mes mandats"),
            TelegramConfiguration.MENU_COMMANDS.last(),
        )
        assertEquals(
            ChatMenuCommand("mandates", "Mes mandats"),
            OnboardingMenu.commands(ChatCapabilities(supportsLocationPin = true)).last(),
        )

        val sent = sendText(1002, "/MANDATES@qa-bot")

        assertEquals(1, sent.size)
        assertEquals(1002L, sent.single().chatId)
        assertEquals("Mes mandats en cours\n3 mandats", sent.single().text)
    }

    @Test
    fun `AC2 - the list shows the agent's own open mandates newest first, both kinds, five per page, with short labels`() {
        val sent = sendText(1000, "/mandates")

        assertEquals(1, sent.size)
        val message = sent.single()
        assertEquals(1000L, message.chatId)
        assertEquals("Mes mandats en cours\n7 mandats · page 1 sur 2", message.text)
        assertEquals(pageOneButtons(), message.buttons)
        assertTrue(message.entities.isEmpty())
        val rendered = message.text + "\n" + message.buttons.joinToString("\n") {
            "${it.text}|${it.url}|${it.callbackData}"
        }
        for (forbidden in listOf("204", "205", "206", "207", "209", "301", "302", "303", "310", "900", "950")) {
            assertFalse(rendered.contains(forbidden), "leaked mandate $forbidden: $rendered")
        }
        for (forbiddenName in listOf("Awa", "Client Autre", "Tenance", "Other")) {
            assertFalse(rendered.contains(forbiddenName), "leaked another tenant's data '$forbiddenName': $rendered")
        }
    }

    @Test
    fun `AC2 - a tenant's list shows only its own mandates`() {
        val sent = sendText(3000, "/mandates")

        assertEquals(1, sent.size)
        val message = sent.single()
        assertEquals("Mes mandats en cours\n1 mandat", message.text)
        assertEquals(
            listOf(TelegramButton("📋 n° 950 · 200K · Awa · Bastos", url = "https://tenant3.example/mandates/950")),
            message.buttons,
        )
    }

    @Test
    fun `AC3 - each mandate button is a URL to the tenant Partner Central mandate page`() {
        val sent = sendText(1000, "/mandates")
        val mandateButtons = sent.single().buttons.filter { it.text.startsWith("📋 ") }

        assertEquals(5, mandateButtons.size)
        for (button in mandateButtons) {
            assertNotNull(button.url, button.text)
            assertTrue(Regex("https://npc\\.example/mandates/\\d+").matches(button.url!!), button.url!!)
            assertNull(button.callbackData, button.text)
        }
        assertEquals("https://npc.example/mandates/216", mandateButtons.first().url)
        assertEquals("https://npc.example/mandates/197", mandateButtons.last().url)
    }

    @Test
    fun `AC4 - more than five mandates show the total and page controls and tapping updates the same message in place`() {
        sendText(1000, "/mandates")
        val pageOneText = "Mes mandats en cours\n7 mandats · page 1 sur 2"

        val sent = tap(
            1000,
            "onb:${OnboardingActions.mandatesPage(2)}",
            messageId = 50L,
            text = pageOneText,
        )

        assertTrue(sent.isEmpty())
        val pageTwo = editedMessages().single()
        assertEquals(1000L, pageTwo.chatId)
        assertEquals(50L, pageTwo.messageId)
        assertEquals("Mes mandats en cours\n7 mandats · page 2 sur 2", pageTwo.text)
        assertEquals(
            listOf(
                mandateButton("📋 n° 195 · 225K · Josiane · Biyem-Assi", 195L),
                mandateButton("📋 n° 193 · 80M · Landry · Biyem-Assi +1", 193L),
                previousButton(1),
            ),
            pageTwo.buttons,
        )
        assertTrue(pageTwo.entities.isEmpty())
        assertFalse(pageTwo.buttons.any { it.text == OnboardingCopy.MANDATES_NEXT })

        val back = tap(
            1000,
            "onb:${OnboardingActions.mandatesPage(1)}",
            messageId = 50L,
            text = "Mes mandats en cours\n7 mandats · page 2 sur 2",
        )

        assertTrue(back.isEmpty())
        val pageOne = editedMessages().single()
        assertEquals("Mes mandats en cours\n7 mandats · page 1 sur 2", pageOne.text)
        assertEquals(pageOneButtons(), pageOne.buttons)
        assertFalse(pageOne.buttons.any { it.text == OnboardingCopy.MANDATES_PREVIOUS })
    }

    @Test
    fun `AC5 - five mandates or fewer show the total alone with no page number or page controls`() {
        val sent = sendText(1002, "/mandates")

        assertEquals(1, sent.size)
        val message = sent.single()
        assertEquals("Mes mandats en cours\n3 mandats", message.text)
        assertEquals(3, message.buttons.size)
        assertTrue(message.buttons.all { it.text.startsWith("📋 ") && it.url != null && it.callbackData == null })
        assertFalse(
            message.buttons.any {
                it.text == OnboardingCopy.MANDATES_PREVIOUS || it.text == OnboardingCopy.MANDATES_NEXT
            },
        )
    }

    @Test
    fun `AC6 - changing page reflects current mandates and a vanished page shows the last page`() {
        sendText(1000, "/mandates")
        jdbc.update("UPDATE T_MANDATE SET status = 'CLOSED' WHERE id IN (203, 208, 197)")

        val sent = tap(
            1000,
            "onb:${OnboardingActions.mandatesPage(2)}",
            messageId = 50L,
            text = "Mes mandats en cours\n7 mandats · page 1 sur 2",
        )

        assertTrue(sent.isEmpty())
        val edit = editedMessages().single()
        assertEquals("Mes mandats en cours\n4 mandats", edit.text)
        assertEquals(
            listOf(
                mandateButton("📋 n° 216 · 350K · Sandrine · Bastos +2", 216L),
                mandateButton("📋 n° 214 · 60M · Boris · Bonamoussadi +1", 214L),
                mandateButton("📋 n° 195 · 225K · Josiane · Biyem-Assi", 195L),
                mandateButton("📋 n° 193 · 80M · Landry · Biyem-Assi +1", 193L),
            ),
            edit.buttons,
        )
        assertFalse(
            edit.buttons.any {
                it.text == OnboardingCopy.MANDATES_PREVIOUS || it.text == OnboardingCopy.MANDATES_NEXT
            },
        )
    }

    @Test
    fun `AC7 - no open mandate replies the empty copy and offers Ajouter un bien`() {
        val sent = sendText(1003, "/mandates")

        assertEquals(1, sent.size)
        val message = sent.single()
        assertEquals("Mes mandats en cours\nVous n'avez aucun mandat en cours.", message.text)
        assertEquals(
            listOf(
                TelegramButton(
                    OnboardingCopy.AJOUTER_UN_BIEN,
                    callbackData = "onb:${OnboardingActions.START}",
                ),
            ),
            message.buttons,
        )
    }

    @Test
    fun `AC8 - unlinked, unverified and group chats get the photos guidance and show no mandate`() {
        for ((chatId, type, label) in listOf(
            Triple(9999L, "private", "unlinked"),
            Triple(1001L, "private", "unverified"),
            Triple(1000L, "group", "group"),
        )) {
            val mandates = sendText(chatId, "/mandates", type)
            val photos = sendText(chatId, "/photos", type)

            assertEquals(photos, mandates, label)
            val rendered = mandates.joinToString("\n") { message ->
                message.text + "\n" + message.buttons.joinToString("\n") {
                    "${it.text}|${it.url}|${it.callbackData}"
                }
            }
            for (forbidden in listOf(
                "216",
                "214",
                "208",
                "203",
                "197",
                "195",
                "193",
                "204",
                "205",
                "206",
                "207",
                "209",
                "301",
                "302",
                "303",
                "310",
                "900",
                "950",
                "Mandats",
            )) {
                assertFalse(rendered.contains(forbidden), "$label leaked $forbidden: $rendered")
            }
        }
    }

    @Test
    fun `AC9 - sends mandates during ajouter, photos or position keeps the action in progress`() {
        sendText(1000, "/ajouter")
        val draft = assertNotNull(draft(20L))
        sendText(1000, "/mandates")
        assertSameDraft(draft, draft(20L))

        sendText(1000, "/photos")
        tap(1000, "onb:${OnboardingActions.photoUploadListing(1001L)}")
        val photo = assertNotNull(photoSelection(20L))
        sendText(1000, "/mandates")
        assertEquals(photo, photoSelection(20L))

        sendText(1000, "/position")
        tap(1000, "onb:${OnboardingActions.positionListing(1002L)}")
        val position = assertNotNull(positionSelection(20L))
        sendText(1000, "/mandates")
        assertEquals(position, positionSelection(20L))
    }

    @Test
    fun `AC10 - a tenant without partnerCentralUrl gets the dedicated refusal and shows no mandate`() {
        val sent = sendText(2000, "/mandates")

        assertEquals(1, sent.size)
        val message = sent.single()
        assertEquals(OnboardingCopy.MANDATES_UNAVAILABLE, message.text)
        assertTrue(message.buttons.isEmpty())
        val rendered = message.text + "\n" + message.buttons.joinToString("\n") {
            "${it.text}|${it.url}|${it.callbackData}"
        }
        for (forbidden in listOf("900", "Client", "Autre", "Bastos", "200K")) {
            assertFalse(rendered.contains(forbidden), "leaked '$forbidden': $rendered")
        }
    }
}
