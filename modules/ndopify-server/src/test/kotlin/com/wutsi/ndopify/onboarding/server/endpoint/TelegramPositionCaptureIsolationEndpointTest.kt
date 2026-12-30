package com.wutsi.ndopify.onboarding.server.endpoint

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.config.platform.TelegramConfiguration
import com.wutsi.ndopify.onboarding.server.conversation.ChatCapabilities
import com.wutsi.ndopify.onboarding.server.conversation.ChatMenuCommand
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingMenu
import com.wutsi.ndopify.platform.telegram.model.TelegramBotCommand
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import org.slf4j.LoggerFactory
import org.springframework.test.context.jdbc.Sql
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingPositionEndpoint.sql"])
class TelegramPositionCaptureIsolationEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    companion object {
        private const val TENANT2_IDENTITY =
            "Appartement, Bastos · mandat n° 900 · Client Autre · 200K FCFA / mois"
        private const val TENANT2_CHOICE = "🔑 n° 900 · 200K · Client · Bastos"
        private const val LAT = 3.8925
        private const val LONG = 11.5114
        private const val OUT_LAT = 3.8480
        private const val OUT_LONG = 11.4990
        private const val TTL_MS = 48L * 3_600_000L
    }

    private fun capturerButton() =
        TelegramButton(OnboardingCopy.CAPTURER_POSITION, callbackData = "onb:${OnboardingActions.POSITION}")

    @Test
    fun `AC12 - tenant 2's chat never lists, selects, cancels or writes tenant 1's listings or selection, and forged callbacks change nothing`() {
        tap(CHAT_ID, "onb:position-listing:1001")
        val tenant1Selection = assertNotNull(positionSelection(20L, 1L))

        val tenant2Chooser = sendText(OTHER_TENANT_CHAT_ID, "/position")
        assertEquals(1, tenant2Chooser.size)
        assertEquals(
            "Capturer la position d'un bien\n\nChoisissez le bien :\n\n" +
                "Un seul bien en brouillon — $TENANT2_IDENTITY (position non enregistrée).",
            tenant2Chooser.single().text,
        )
        assertEquals(
            listOf(
                TENANT2_CHOICE,
                "Annuler",
            ),
            tenant2Chooser.single().buttons.map { it.text },
        )
        val chooserButtons = tenant2Chooser.single().buttons.joinToString("\n") { it.text }
        for (tenant1 in listOf("203", "208", "197", "Étienne", "Chantal", "Mireille")) {
            assertFalse(chooserButtons.contains(tenant1), "tenant 1 listing leaked: $chooserButtons")
        }

        // Tenant 2 cannot select, cancel or write tenant 1's listing or selection through a forged callback
        val forged = tap(OTHER_TENANT_CHAT_ID, "onb:position-listing:1001")
        assertTrue(forged.isEmpty())
        assertEquals(tenant1Selection, positionSelection(20L, 1L))
        assertNull(positionSelection(90L, 2L))
        assertNull(listing(1001)!!.latitude)

        // Tenant 2 selects and writes only its own draft listing
        val selected = tap(OTHER_TENANT_CHAT_ID, "onb:position-listing:900")
        assertEquals(1, selected.size)
        assertEquals(
            "Envoyer la position du bien\n\n$TENANT2_IDENTITY (position non enregistrée).\n\n" +
                "Envoyez la position du bien : pièce jointe › Position.",
            selected.single().text,
        )
        assertEquals(1, countTableForTenant("T_POSITION_SELECTION", 1L))
        assertEquals(1, countTableForTenant("T_POSITION_SELECTION", 2L))
        assertEquals(2, countTable("T_POSITION_SELECTION"))

        val saved = sendLocation(OTHER_TENANT_CHAT_ID, LAT, LONG)
        assertEquals(1, saved.size)
        assertEquals("Position du bien enregistrée pour $TENANT2_IDENTITY.", saved.single().text)
        assertNull(positionSelection(90L, 2L))
        assertEquals(LAT, listing(900, 2L)!!.latitude)
        assertEquals(LONG, listing(900, 2L)!!.longitude)
        assertEquals(tenant1Selection, positionSelection(20L, 1L))
        assertNull(listing(1001)!!.latitude)

        // Tenant 2's /annuler discards only its own selection; without one it replies the idle copy
        tap(OTHER_TENANT_CHAT_ID, "onb:position-listing:900")
        assertNotNull(positionSelection(90L, 2L))
        val cancelled = sendText(OTHER_TENANT_CHAT_ID, "/annuler")
        assertEquals(1, cancelled.size)
        assertEquals(OnboardingCopy.POSITION_CANCELLED, cancelled.single().text)
        assertNull(positionSelection(90L, 2L))
        assertEquals(tenant1Selection, positionSelection(20L, 1L))

        val nothing = sendText(OTHER_TENANT_CHAT_ID, "/annuler")
        assertEquals(1, nothing.size)
        assertEquals(
            "Aucune action en cours à annuler. Envoyez /add pour ajouter un bien.",
            nothing.single().text,
        )
        assertEquals(
            listOf(TelegramButton("Ajouter un bien", callbackData = "onb:start")),
            nothing.single().buttons,
        )
        assertEquals(tenant1Selection, positionSelection(20L, 1L))
        assertEquals(1, countTableForTenant("T_POSITION_SELECTION", 1L))
        assertEquals(0, countTableForTenant("T_POSITION_SELECTION", 2L))
        assertNull(listing(1001)!!.latitude)
    }

    @Test
    fun `AC12 - captured onboarding and position logs over list, capture, outside, save-failure and expiry contain no coordinates, owner names, e-mails, WhatsApp, chat id or message text`() {
        val logger = LoggerFactory.getLogger("com.wutsi.ndopify.onboarding") as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        val previousLevel = logger.level
        logger.level = Level.DEBUG
        logger.addAppender(appender)
        var fail = true
        doAnswer { invocation ->
            if (fail) {
                fail = false
                throw IllegalStateException("update failed 3.8925 11.5114 Étienne Nkoulou")
            }
            invocation.callRealMethod()
        }.whenever(listingService).updatePositionForAgent(1001L, 20L, LAT, LONG)
        try {
            // list, capture and outside pin
            sendText(CHAT_ID, "/position")
            tap(CHAT_ID, "onb:position-listing:1001")
            sendLocation(CHAT_ID, OUT_LAT, OUT_LONG)
            // capture then save failure
            tap(CHAT_ID, "onb:position-listing:1001")
            sendLocation(CHAT_ID, LAT, LONG)
            // retry succeeds
            sendLocation(CHAT_ID, LAT, LONG)
            // expiry
            tap(CHAT_ID, "onb:position-listing:1001")
            agePositionSelection(modifiedAt = Date(FIXED_DATE.time - TTL_MS - 60_000))
            sendLocation(CHAT_ID, LAT, LONG)
            // onboarding command
            sendText(CHAT_ID, "/ajouter")
        } finally {
            logger.detachAppender(appender)
            logger.level = previousLevel
        }

        assertTrue(appender.list.isNotEmpty(), "position logs should have been captured")
        assertTrue(appender.list.any { it.formattedMessage.contains("Position capture SAVE_FAILED") })
        assertTrue(appender.list.any { it.formattedMessage.contains("TELEGRAM_CALLBACK") })
        val secrets = listOf(
            LAT.toString(),
            LONG.toString(),
            OUT_LAT.toString(),
            OUT_LONG.toString(),
            "Étienne",
            "Nkoulou",
            "Chantal",
            "Mbarga",
            "Mireille",
            "Ebongue",
            "etienne.nkoulou@exemple.test",
            "chantal.mbarga@exemple.test",
            "+237",
            "6 90 00 00",
            CHAT_ID.toString(),
            OTHER_TENANT_CHAT_ID.toString(),
            "Appartement, Bastos",
            "150K",
            "Envoyer la position du bien",
            "Position du bien enregistrée",
            "hors du quartier",
        )
        appender.list.forEach { event ->
            val message = event.formattedMessage
            secrets.forEach { secret ->
                assertFalse(message.contains(secret), "log leaked '$secret': $message")
            }
        }
        assertEquals(7, countTable("T_LISTING"))
        assertEquals(7, countTable("T_MANDATE"))
        assertEquals(6, countTable("T_CUSTOMER"))
        assertEquals(14, countTable("T_PARTY"))
        assertEquals(0, countTable("T_ASSIGNMENT"))
        assertEquals(0, countTable("T_CONTRACT"))
    }

    @Test
    fun `AC1 - Telegram menu carries add, cancel, photos and position as Capturer la position d'un bien, while a pin-less capability omits it`() {
        assertEquals(
            listOf(
                TelegramBotCommand("add", "Ajouter un bien"),
                TelegramBotCommand("cancel", "Annuler l'ajout d'un bien"),
                TelegramBotCommand("photos", "Ajouter des photos"),
                TelegramBotCommand("position", "Capturer la position d'un bien"),
                TelegramBotCommand("mandates", "Mes mandats"),
            ),
            TelegramConfiguration.MENU_COMMANDS,
        )
        assertEquals(
            listOf(
                ChatMenuCommand("add", "Ajouter un bien"),
                ChatMenuCommand("cancel", "Annuler l'ajout d'un bien"),
                ChatMenuCommand("photos", "Ajouter des photos"),
                ChatMenuCommand("mandates", "Mes mandats"),
            ),
            OnboardingMenu.commands(ChatCapabilities(supportsLocationPin = false)),
        )
        assertEquals(
            listOf(
                ChatMenuCommand("add", "Ajouter un bien"),
                ChatMenuCommand("cancel", "Annuler l'ajout d'un bien"),
                ChatMenuCommand("photos", "Ajouter des photos"),
                ChatMenuCommand("position", "Capturer la position d'un bien"),
                ChatMenuCommand("mandates", "Mes mandats"),
            ),
            OnboardingMenu.commands(ChatCapabilities(supportsLocationPin = true)),
        )
    }
}
