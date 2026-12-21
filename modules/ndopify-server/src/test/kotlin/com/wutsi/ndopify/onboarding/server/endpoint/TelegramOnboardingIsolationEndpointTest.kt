package com.wutsi.ndopify.onboarding.server.endpoint

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.any
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.slf4j.LoggerFactory
import org.springframework.test.context.jdbc.Sql
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingFlowEndpoint.sql"])
class TelegramOnboardingIsolationEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    @Test
    fun `AC10 - tenant 2 chat keys its own draft and creates only in tenant 2`() {
        sendText(CHAT_ID, "/ajouter")
        assertEquals(OnboardingStep.TRANSACTION, assertNotNull(draft(20L, 1L)).step)
        assertEquals(0, countTableForTenant("T_ONBOARDING_DRAFT", 2L))

        walkToRecap(chatId = OTHER_TENANT_CHAT_ID)
        val tenant2Draft = assertNotNull(draft(90L, 2L))
        assertEquals(OnboardingStep.RECAP, tenant2Draft.step)
        assertNull(draft(90L, 1L))
        assertEquals(1, countTableForTenant("T_ONBOARDING_DRAFT", 1L))
        assertEquals(1, countTableForTenant("T_ONBOARDING_DRAFT", 2L))

        val handoff = tap(OTHER_TENANT_CHAT_ID, "onb:confirm", messageId = 51L, text = "Récapitulatif")
        verify(client).answerCallbackQuery("cb-1", "")
        assertEquals(1, handoff.size)
        assertEquals(OTHER_TENANT_CHAT_ID, handoff.single().chatId)
        assertEquals(
            "Mandat créé.\n" +
                "Appartement, Bastos · Location\n" +
                "Le mandat est actif, le propriétaire est enregistré et l'annonce est en brouillon " +
                "jusqu'à sa soumission pour vérification.\n" +
                "Quand vous serez sur place, envoyez /position pour relever la position GPS du bien, ou complétez-la dans Partner Central.",
            handoff.single().text,
        )
        assertEquals(
            listOf(TelegramButton("Ajouter un autre bien", callbackData = "onb:start")),
            handoff.single().buttons,
        )

        val tenant2 = inTenant(2L) {
            val mandate = mandateDao.findAll().single()
            val listing = listingDao.findAll().single()
            val customer = customerDao.findAll().single()
            listOf(
                mandate.tenantId,
                mandate.status,
                mandate.agentId,
                listing.tenantId,
                listing.status,
                listing.agent.id,
                customer.tenantId,
                customer.party.email,
                customer.party.firstName,
                customer.party.lastName,
                customer.whatsappNumber,
            )
        }
        assertEquals(2L, tenant2[0])
        assertEquals(MandateStatus.APPROVED, tenant2[1])
        assertEquals(90L, tenant2[2])
        assertEquals(2L, tenant2[3])
        assertEquals(ListingStatus.DRAFT, tenant2[4])
        assertEquals(90L, tenant2[5])
        assertEquals(2L, tenant2[6])
        assertEquals(OWNER_EMAIL, tenant2[7])
        assertEquals(OWNER_FIRST_NAME, tenant2[8])
        assertEquals(OWNER_LAST_NAME, tenant2[9])
        assertEquals(OWNER_WHATSAPP_E164, tenant2[10])

        assertTrue(inTenant(1L) { mandateDao.findAll().toList() }.isEmpty())
        assertTrue(inTenant(1L) { listingDao.findAll().toList() }.isEmpty())
        assertEquals(listOf(30L), inTenant(1L) { customerDao.findAll().map { it.id } })
        assertNull(inTenant(1L) { partyDao.findByEmail(OWNER_EMAIL) })
        assertEquals(OnboardingStep.TRANSACTION, assertNotNull(draft(20L, 1L)).step)
        assertNull(draft(90L, 2L))
        assertEquals(1, countTableForTenant("T_ONBOARDING_DRAFT", 1L))
        assertEquals(0, countTableForTenant("T_ONBOARDING_DRAFT", 2L))
        assertEquals(INITIAL_TENANT1_PARTY_COUNT, countTableForTenant("T_PARTY", 1L))
        assertEquals(INITIAL_CUSTOMER_COUNT, countTableForTenant("T_CUSTOMER", 1L))
        assertEquals(0, countTableForTenant("T_MANDATE", 1L))
        assertEquals(0, countTableForTenant("T_LISTING", 1L))
        assertEquals(INITIAL_TENANT2_PARTY_COUNT + 1, countTableForTenant("T_PARTY", 2L))
        assertEquals(1, countTableForTenant("T_CUSTOMER", 2L))
        assertEquals(1, countTableForTenant("T_MANDATE", 2L))
        assertEquals(1, countTableForTenant("T_LISTING", 2L))
        assertEquals(0, countTable("T_ASSIGNMENT"))
        assertEquals(0, countTable("T_CONTRACT"))

        awaitAsyncTasks()
        assertFalse(smtp.waitForIncomingEmail(500, 1), "no e-mail must be sent on onboarding confirmation")
        assertEquals(0, smtp.receivedMessages.size)
    }

    @Test
    fun `AC10 - stale and forged callbacks from another chat or wrong step change nothing`() {
        walkToRecap(CHAT_ID)
        val tenant1Draft = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RECAP, tenant1Draft.step)

        val forged = tap(OTHER_TENANT_CHAT_ID, "onb:confirm", messageId = 51L, text = "Récapitulatif")
        assertTrue(forged.isEmpty())
        verify(client).answerCallbackQuery("cb-1", "Action impossible.")
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        assertSameDraft(tenant1Draft, draft(20L))
        assertNoConversationCreation()

        val wrongStep = tap(CHAT_ID, "onb:type:VILLA")
        assertEquals(2, wrongStep.size)
        assertTrue(wrongStep[0].text.startsWith("Récapitulatif\n"))
        assertEquals("En appuyant sur Confirmer, vous attestez :\n$ATTESTATION", wrongStep[1].text)
        assertSameDraft(tenant1Draft, draft(20L))

        val unknown = tap(CHAT_ID, "onb:forged:action")
        assertEquals(2, unknown.size)
        assertTrue(unknown[0].text.startsWith("Récapitulatif\n"))
        assertSameDraft(tenant1Draft, draft(20L))
        assertNoConversationCreation()
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))

        sendText(OTHER_TENANT_CHAT_ID, "/ajouter")
        val tenant2Draft = assertNotNull(draft(90L, 2L))
        assertEquals(OnboardingStep.TRANSACTION, tenant2Draft.step)
        val wrongTenant2 = tap(OTHER_TENANT_CHAT_ID, "onb:confirm")
        assertEquals("Étape 1 sur 8 · Transaction\nLocation ou vente ?", wrongTenant2.single().text)
        assertEquals(tenant2Draft, draft(90L, 2L))
        assertSameDraft(tenant1Draft, draft(20L))
        assertNoConversationCreation()
    }

    @Test
    fun `AC6 - cancel and expiry stay tenant scoped`() {
        sendText(CHAT_ID, "/ajouter")
        sendText(OTHER_TENANT_CHAT_ID, "/ajouter")
        val tenant1Draft = assertNotNull(draft(20L, 1L))
        val tenant2Draft = assertNotNull(draft(90L, 2L))

        val cancelled = tap(OTHER_TENANT_CHAT_ID, "onb:cancel")
        assertEquals(1, cancelled.size)
        assertEquals(
            "Brouillon supprimé. Aucun mandat n'a été créé.\n\n" +
                "Envoyez /ajouter ou Ajouter un bien pour recommencer.",
            cancelled.single().text,
        )
        assertNull(draft(90L, 2L))
        assertSameDraft(tenant1Draft, draft(20L))
        assertEquals(1, countTableForTenant("T_ONBOARDING_DRAFT", 1L))
        assertEquals(0, countTableForTenant("T_ONBOARDING_DRAFT", 2L))

        sendText(OTHER_TENANT_CHAT_ID, "/ajouter")
        val freshTenant2 = assertNotNull(draft(90L, 2L))
        assertTrue(tenant2Draft.id != freshTenant2.id)
        ageDraft(agentId = 20L, tenantId = 1L, modifiedAt = Date(FIXED_DATE.time - 48L * 3_600_000L - 60_000L))

        val expired = sendText(CHAT_ID, "/ajouter")
        assertEquals(OnboardingCopy.expired(), expired.single().text)
        assertNull(draft(20L))
        assertSameDraft(freshTenant2, draft(90L, 2L))
        assertNoConversationCreation()
    }

    @Test
    fun `AC10 - logs exclude owner data, message text and chat id during a full flow`() {
        val logger = LoggerFactory.getLogger("com.wutsi.ndopify.onboarding") as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        val previousLevel = logger.level
        logger.level = Level.DEBUG
        logger.addAppender(appender)
        try {
            walkToRecap(CHAT_ID)
            val handoff = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = "Récapitulatif")
            assertEquals(1, handoff.size)
        } finally {
            logger.detachAppender(appender)
            logger.level = previousLevel
        }

        assertTrue(appender.list.isNotEmpty(), "onboarding logs should have been captured")
        assertTrue(appender.list.any { it.formattedMessage.contains("TELEGRAM_CALLBACK") })
        val secrets = listOf(
            OWNER_FIRST_NAME,
            OWNER_LAST_NAME,
            OWNER_EMAIL,
            OWNER_WHATSAPP,
            OWNER_WHATSAPP_E164,
            "6 90 00 00 42",
            "120",
            "120 m²",
            "150K FCFA",
            "2 mois",
            "12 mois",
            "15/01/2027",
            CHAT_ID.toString(),
        )
        appender.list.forEach { event ->
            val message = event.formattedMessage
            secrets.forEach { secret ->
                assertFalse(message.contains(secret), "log leaked '$secret': $message")
            }
        }
    }

    @Test
    fun `AC9 - sale actions and drafts stay tenant and agent scoped and logs exclude personal data`() {
        val logger = LoggerFactory.getLogger("com.wutsi.ndopify.onboarding") as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        val previousLevel = logger.level
        logger.level = Level.DEBUG
        logger.addAppender(appender)
        try {
            sendText(CHAT_ID, "/ajouter")
            tap(CHAT_ID, "onb:transaction:SALE")
            tap(CHAT_ID, "onb:category:RESIDENTIAL")
            tap(CHAT_ID, "onb:type:HOUSE")
            tap(CHAT_ID, "onb:city-other")
            tap(CHAT_ID, "onb:city:2370201")
            tap(CHAT_ID, "onb:neighbourhood:237020103")
            tap(CHAT_ID, "onb:skip")
            tap(CHAT_ID, "onb:skip")
            tap(CHAT_ID, "onb:skip")
            repeat(4) { tap(CHAT_ID, "onb:skip") }
            val tenant1Draft = assertNotNull(draft(20L))
            assertEquals(OnboardingStep.SALE_PRICE, tenant1Draft.step)
            assertEquals(ListingType.SALE, tenant1Draft.listingType)
            assertNull(tenant1Draft.price)
            assertNull(draft(90L, 2L))

            for (action in listOf("onb:transaction:SALE", "onb:edit:sale-price", "onb:confirm")) {
                val other = tap(OTHER_TENANT_CHAT_ID, action)
                assertTrue(other.isEmpty(), "tenant 2 has no draft so '$action' must send nothing")
                verify(client).answerCallbackQuery("cb-1", "Action impossible.")
                assertNull(draft(90L, 2L))
                assertSameDraft(tenant1Draft, draft(20L))
            }
            verify(client, never()).editMessageText(any(), any(), any(), any(), any())

            for (action in listOf(
                "onb:transaction:RENTAL",
                "onb:type:VILLA",
                "onb:edit:sale-price",
                "onb:confirm",
                "onb:forged:action",
            )) {
                val stale = tap(CHAT_ID, action)
                assertEquals(1, stale.size, "stale '$action' re-asks the sale price")
                assertEquals(
                    "Étape 5 sur 8 · Prix de vente\nQuel est le prix de vente ? Ex. : 45M FCFA",
                    stale.single().text,
                )
                assertSameDraft(tenant1Draft, draft(20L))
            }
            assertEquals(OnboardingStep.SALE_PRICE, assertNotNull(draft(20L)).step)
            assertEquals(ListingType.SALE, assertNotNull(draft(20L)).listingType)
            assertNull(assertNotNull(draft(20L)).price)
            assertNoConversationCreation()
            assertEquals(1, countTable("T_ONBOARDING_DRAFT"))

            val recap = walkToSaleRecap(
                CHAT_ID,
                ownerEmail = "mireille.ebongue@exemple.test",
                ownerFirstName = "Mireille",
                ownerLastName = "Ebongue",
                ownerWhatsapp = "+237 6 90 00 01 17",
            )
            assertEquals(2, recap.size)
            assertTrue(recap[0].text.startsWith("Récapitulatif\n"))
            assertTrue(recap[0].text.contains("Transaction : Vente"))
            assertTrue(recap[0].text.contains("Prix de vente : 45M FCFA"))
            assertEquals(
                "En appuyant sur Confirmer, vous attestez :\n$ATTESTATION",
                recap[1].text,
            )
            val confirmed = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = recap[1].text)
            assertEquals(1, confirmed.size)
            assertEquals(CHAT_ID, confirmed.single().chatId)
            assertTrue(confirmed.single().text.contains("Villa, maison, Bonapriso · Vente"))
            assertTrue(
                inTenant(1L) { mandateDao.findAll().toList() }.any { it.listingType == ListingType.SALE },
            )
            assertTrue(inTenant(2L) { mandateDao.findAll().toList() }.isEmpty())
            assertTrue(inTenant(2L) { listingDao.findAll().toList() }.isEmpty())
            assertNull(draft(20L))
            assertNull(draft(90L, 2L))
        } finally {
            logger.detachAppender(appender)
            logger.level = previousLevel
        }

        assertTrue(appender.list.isNotEmpty(), "onboarding logs should have been captured")
        assertTrue(appender.list.any { it.formattedMessage.contains("TELEGRAM_CALLBACK") })
        val secrets = listOf(
            OWNER_FIRST_NAME,
            OWNER_LAST_NAME,
            OWNER_EMAIL,
            OWNER_WHATSAPP,
            OWNER_WHATSAPP_E164,
            "6 90 00 00 42",
            "Mireille",
            "Ebongue",
            "mireille.ebongue@exemple.test",
            "+237 6 90 00 01 17",
            "+237690000117",
            "120",
            "120 m²",
            "45 000 000",
            "45M FCFA",
            "15/01/2027",
            CHAT_ID.toString(),
            OTHER_TENANT_CHAT_ID.toString(),
        )
        appender.list.forEach { event ->
            val message = event.formattedMessage
            secrets.forEach { secret ->
                assertFalse(message.contains(secret), "log leaked '$secret': $message")
            }
        }
    }
}
