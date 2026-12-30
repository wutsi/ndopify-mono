package com.wutsi.ndopify.onboarding.server.endpoint

import com.wutsi.ndopify.config.platform.TelegramConfiguration
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.platform.telegram.model.TelegramBotCommand
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.telegram.model.TelegramMessageEntity
import org.mockito.Mockito.verify
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingFlowEndpoint.sql"])
class TelegramOnboardingEntryEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    @Test
    fun `AC1 - add from a linked verified agent starts with intro and transaction question and keeps a draft`() {
        val sent = sendText(CHAT_ID, "/add")

        assertEquals(2, sent.size)
        assertTrue(sent.all { it.chatId == CHAT_ID })
        assertEquals(
            "Ajouter un bien\n" +
                "Enregistrez le mandat d'un bien que vous gérez déjà pour un client. Votre client n'a rien à signer.\n\n" +
                "Vos réponses sont conservées 48 h ; envoyez /cancel pour effacer.",
            sent[0].text,
        )
        assertTrue(sent[0].buttons.isEmpty())
        assertEquals("Étape 1 sur 8 · Transaction\nLocation ou vente ?", sent[1].text)
        assertEquals(
            listOf("Location", "Vente"),
            sent[1].buttons.map { it.text },
        )
        assertEquals(
            listOf(
                "onb:transaction:RENTAL",
                "onb:transaction:SALE",
            ),
            sent[1].buttons.map { it.callbackData },
        )

        val draft = assertNotNull(draft(20L))
        assertNotNull(draft.id)
        assertEquals(20L, draft.agentId)
        assertEquals(OnboardingStep.TRANSACTION, draft.step)
        assertEquals(ListingType.RENTAL, draft.listingType)
        assertFalse(draft.changingTransaction)
        assertFalse(draft.editing)
        assertNull(draft.propertyCategory)
        assertNull(draft.propertyType)
        assertNull(draft.cityId)
        assertNull(draft.neighborhoodId)
        assertNull(draft.price)
        assertNull(draft.ownerEmail)
        assertEquals(FIXED_DATE, draft.createdAt)
        assertEquals(FIXED_DATE, draft.modifiedAt)
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))
        assertNoConversationCreation()

        val category = tap(CHAT_ID, "onb:transaction:RENTAL")
        assertEquals(1, category.size)
        assertEquals(
            "Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?",
            category.single().text,
        )
        assertEquals(listOf("Résidentiel", "Commercial"), category.single().buttons.map { it.text })
        assertEquals(
            listOf("onb:category:RESIDENTIAL", "onb:category:COMMERCIAL"),
            category.single().buttons.map { it.callbackData },
        )
        val atCategory = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, atCategory.step)
        assertEquals(ListingType.RENTAL, atCategory.listingType)
        assertNull(atCategory.propertyCategory)
        assertNull(atCategory.propertyType)
        assertEquals(FIXED_DATE, atCategory.modifiedAt)
        assertNoConversationCreation()
    }

    @Test
    fun `AC1 - unlinked, unverified and group chats get their guidance and create nothing`() {
        val unlinkedText =
            "Ajouter un bien est réservé aux comptes agents liés à Ndopify.\n" +
                "Pour lier ce compte :\n" +
                "1. Dans votre espace agent, ouvrez la page Telegram et demandez votre lien.\n" +
                "2. Ouvrez le lien reçu par e-mail depuis l'appareil où Telegram est installé.\n" +
                "3. Appuyez sur Démarrer."
        for (command in listOf("/ajouter", "/add", "/cancel", "/annuler", "/done")) {
            val unlinked = sendText(9999L, command)
            assertEquals(1, unlinked.size, command)
            assertEquals(9999L, unlinked.single().chatId)
            assertEquals(unlinkedText, unlinked.single().text, command)
            assertTrue(unlinked.single().buttons.isEmpty())
        }

        val unverified = sendText(UNVERIFIED_CHAT_ID, "/add")
        assertEquals(1, unverified.size)
        assertEquals(UNVERIFIED_CHAT_ID, unverified.single().chatId)
        assertEquals(
            "Votre compte agent doit être vérifié pour ajouter un bien.\n" +
                "Complétez votre vérification d'identité dans Partner Central, puis revenez dans cette conversation.",
            unverified.single().text,
        )
        assertEquals(
            listOf(TelegramButton("Vérifier mon identité", url = "https://npc.example/kyc")),
            unverified.single().buttons,
        )
        val unverifiedLegacy = sendText(UNVERIFIED_CHAT_ID, "/ajouter")
        assertEquals(unverified.single(), unverifiedLegacy.single())
        assertTrue(sendText(UNVERIFIED_CHAT_ID, "/cancel").isEmpty())
        assertTrue(sendText(UNVERIFIED_CHAT_ID, "/annuler").isEmpty())
        assertTrue(sendText(UNVERIFIED_CHAT_ID, "/done").isEmpty())

        val unverifiedWithoutUrl = sendText(OTHER_TENANT_UNVERIFIED_CHAT_ID, "/ajouter")
        assertEquals(1, unverifiedWithoutUrl.size)
        assertEquals(OTHER_TENANT_UNVERIFIED_CHAT_ID, unverifiedWithoutUrl.single().chatId)
        assertEquals(
            "Votre compte agent doit être vérifié pour ajouter un bien.\n" +
                "Complétez votre vérification d'identité dans Partner Central, puis revenez dans cette conversation.",
            unverifiedWithoutUrl.single().text,
        )
        assertTrue(unverifiedWithoutUrl.single().buttons.isEmpty())

        val groupText =
            "Ajouter un bien se fait en conversation privée avec le bot. " +
                "Ouvrez une discussion privée pour continuer."
        for (command in listOf("/ajouter", "/add", "/cancel", "/annuler", "/done")) {
            val group = sendText(CHAT_ID, command, type = "group")
            assertEquals(1, group.size, command)
            assertEquals(CHAT_ID, group.single().chatId)
            assertEquals(groupText, group.single().text, command)
            assertEquals(
                listOf(TelegramButton("Ouvrir la discussion privée", url = "https://t.me/qa-bot")),
                group.single().buttons,
            )
        }

        val plainUnlinked = sendText(9999L, "Bonjour")
        assertEquals(1, plainUnlinked.size)
        assertEquals("OK", plainUnlinked.single().text)
        assertTrue(plainUnlinked.single().buttons.isEmpty())

        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertEquals(0, countTable("T_PHOTO_SELECTION"))
        assertEquals(0, countTable("T_POSITION_SELECTION"))
        assertNull(draft(20L))
        assertNull(draft(21L))
        assertNull(draft(91L, 2L))
        assertNoConversationCreation()
    }

    @Test
    fun `AC10 - done with nothing in progress replies Aucune photo à terminer and offers Ajouter un bien and Ajouter des photos`() {
        val sent = sendText(CHAT_ID, "/done")

        assertEquals(1, sent.size)
        assertEquals(
            "Aucune photo à terminer. Envoyez /add pour ajouter un bien, ou /photos pour ajouter des photos.",
            sent.single().text,
        )
        assertEquals(
            listOf(
                TelegramButton("Ajouter un bien", callbackData = "onb:start"),
                TelegramButton("Ajouter des photos", callbackData = "onb:photo-upload"),
            ),
            sent.single().buttons,
        )
        assertTrue(sent.single().entities.isEmpty())
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertEquals(0, countTable("T_PHOTO_SELECTION"))
        assertEquals(0, countTable("T_POSITION_SELECTION"))
        assertNull(draft(20L))
        assertNoConversationCreation()
    }

    @Test
    fun `AC3 - cancel with nothing in progress replies the idle copy with Ajouter un bien and changes nothing`() {
        for (command in listOf("/cancel", "/annuler")) {
            val sent = sendText(CHAT_ID, command)
            assertEquals(1, sent.size, command)
            assertEquals(
                "Aucune action en cours à annuler. Envoyez /add pour ajouter un bien.",
                sent.single().text,
                command,
            )
            assertEquals(
                listOf(TelegramButton("Ajouter un bien", callbackData = "onb:start")),
                sent.single().buttons,
                command,
            )
            assertTrue(sent.single().entities.isEmpty())
        }
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertEquals(0, countTable("T_PHOTO_SELECTION"))
        assertEquals(0, countTable("T_POSITION_SELECTION"))
        assertNull(draft(20L))
        assertNoConversationCreation()
    }

    @Test
    fun `AC1 - the bot menu registers add cancel photos position and mandates in order and position answers on a linked chat`() {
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
        assertEquals(5, TelegramConfiguration.MENU_COMMANDS.size)
        assertTrue(TelegramConfiguration.MENU_COMMANDS.none { it.command.startsWith("/") })
        assertTrue(TelegramConfiguration.MENU_COMMANDS.none { it.command == "done" })

        val position = sendText(CHAT_ID, "/position")
        assertEquals(1, position.size)
        assertEquals(OnboardingCopy.POSITION_EMPTY, position.single().text)
        assertEquals(
            listOf(TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listing/position")),
            position.single().buttons,
        )
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertNull(draft(20L))
        assertNoConversationCreation()
    }

    @Test
    fun `AC1 - the transaction and category prompts carry a bold asking line entity`() {
        val sent = sendText(CHAT_ID, "/ajouter")
        val transaction = sent[1]
        val entityStart = transaction.text.length - "Location ou vente ?".length
        assertEquals(
            listOf(TelegramMessageEntity("bold", entityStart, "Location ou vente ?".length)),
            transaction.entities,
        )
        assertEquals("Étape 1 sur 8 · Transaction\nLocation ou vente ?", transaction.text)
        assertEquals(emptyList(), sent[0].entities)

        val category = tap(CHAT_ID, "onb:transaction:RENTAL")
        val prompt = category.single()
        assertEquals("Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?", prompt.text)
        assertEquals(
            listOf(
                TelegramMessageEntity(
                    "bold",
                    prompt.text.length - "Le bien est-il pour y habiter ou pour une activité ?".length,
                    "Le bien est-il pour y habiter ou pour une activité ?".length,
                ),
            ),
            prompt.entities,
        )
    }

    @Test
    fun `AC2 - tapping a choice edits the question message with the answer line and keeps its bold`() {
        sendText(CHAT_ID, "/ajouter")
        val tappedText = "Étape 1 sur 8 · Transaction\nLocation ou vente ?"
        val start = tappedText.length - "Location ou vente ?".length
        val tapped = tap(
            CHAT_ID,
            "onb:transaction:RENTAL",
            text = tappedText,
            entities = listOf(TelegramMessageEntity("bold", start, "Location ou vente ?".length)),
        )
        verify(client).editMessageText(
            CHAT_ID,
            50L,
            "$tappedText\nRéponse : Location",
            emptyList(),
            listOf(TelegramMessageEntity("bold", start, "Location ou vente ?".length)),
        )
        val category = tapped.single()
        assertEquals("Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?", category.text)
        assertEquals(
            listOf(
                TelegramButton("Résidentiel", callbackData = "onb:category:RESIDENTIAL"),
                TelegramButton("Commercial", callbackData = "onb:category:COMMERCIAL"),
            ),
            category.buttons,
        )
        assertTrue(category.entities.isNotEmpty())
    }
}
