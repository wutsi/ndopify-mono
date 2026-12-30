package com.wutsi.ndopify.onboarding.server.endpoint

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.platform.image.Images
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import org.mockito.Mockito.verify
import org.slf4j.LoggerFactory
import org.springframework.test.context.jdbc.Sql
import java.io.File
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingFlowEndpoint.sql"])
class TelegramOnboardingDraftLifecycleEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    private val entryIntro48 = "Ajouter un bien\n" + OnboardingCopy.intro(48)
    private val transactionText = "Étape 1 sur 8 · Transaction\nLocation ou vente ?"
    private val transactionButtons = listOf(
        TelegramButton("Location", callbackData = "onb:transaction:RENTAL"),
        TelegramButton("Vente", callbackData = "onb:transaction:SALE"),
    )
    private val roomsPromptText = OnboardingCopy.FACTS_META + "\nCombien de pièces ?"
    private val bathroomsPromptText = OnboardingCopy.FACTS_META + "\nCombien de salles de bain ?"
    private val areaPromptText = OnboardingCopy.FACTS_META + "\nQuelle est la surface ? (en m²)"
    private val roomsButtons = listOf(
        TelegramButton("1", callbackData = "onb:rooms:1"),
        TelegramButton("2", callbackData = "onb:rooms:2"),
        TelegramButton("3", callbackData = "onb:rooms:3"),
        TelegramButton("4", callbackData = "onb:rooms:4"),
        TelegramButton("5 et +", callbackData = "onb:rooms:5+"),
        TelegramButton("Passer", callbackData = "onb:skip"),
    )
    private val photoPromptText = OnboardingCopy.PHOTOS_META + "\n" + OnboardingCopy.PHOTOS_PROMPT
    private val rentPromptText = OnboardingCopy.RENT_META + "\nQuel est le loyer mensuel ? Ex. : 150K FCFA"

    private fun upload(
        chatId: Long = CHAT_ID,
        fileId: String,
        path: String,
        bytes: ByteArray = Images.png(1, 1),
    ): List<SentMessage> {
        stubTelegramDownload(fileId, path, bytes.size.toLong(), bytes)
        return sendPhotoMessage(chatId, fileId, bytes.size.toLong())
    }

    private fun startDraft(chatId: Long = CHAT_ID) {
        sendText(chatId, "/ajouter")
        tap(chatId, "onb:transaction:RENTAL")
        tap(chatId, "onb:category:RESIDENTIAL")
        tap(chatId, "onb:type:APARTMENT")
        tap(chatId, "onb:city:2370101")
        tap(chatId, "onb:neighbourhood:237010101")
    }

    private fun startSaleDraft(chatId: Long = CHAT_ID) {
        sendText(chatId, "/ajouter")
        tap(chatId, "onb:transaction:SALE")
        tap(chatId, "onb:category:RESIDENTIAL")
        tap(chatId, "onb:type:HOUSE")
        tap(chatId, "onb:city-other")
        tap(chatId, "onb:city:2370201")
        tap(chatId, "onb:neighbourhood:237020103")
        tap(chatId, "onb:rooms:3")
        tap(chatId, "onb:bathrooms:2")
        sendText(chatId, "120")
        repeat(4) { tap(chatId, "onb:skip") }
    }

    private fun expiredReply(): List<TelegramButton> =
        listOf(TelegramButton(OnboardingCopy.AJOUTER_UN_BIEN, callbackData = "onb:start"))

    @Test
    fun `AC1 - an interrupted rental draft resumes on the next webhook message at the saved step`() {
        startDraft()
        val atFacts = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.FACTS, atFacts.step)
        assertEquals(PropertyType.APARTMENT, atFacts.propertyType)
        assertEquals(2370101L, atFacts.cityId)
        assertEquals(237010101L, atFacts.neighborhoodId)

        assertEquals(1, tap(CHAT_ID, "onb:rooms:3").size)
        assertEquals(1, tap(CHAT_ID, "onb:bathrooms:2").size)
        val furniture = sendText(CHAT_ID, "120")

        assertEquals(
            OnboardingCopy.FACTS_META + "\nMeublé\u00A0?",
            furniture.single().text,
        )
        assertEquals(
            OnboardingCopy.AMENITIES_META + "\nQuel accès à l'eau\u00A0? (plusieurs choix possibles)",
            tap(CHAT_ID, "onb:skip").single().text,
        )
        assertEquals(
            OnboardingCopy.AMENITIES_META + "\nQuel accès à l'électricité\u00A0? (plusieurs choix possibles)",
            tap(CHAT_ID, "onb:skip").single().text,
        )
        assertEquals(
            OnboardingCopy.AMENITIES_META + "\nComment accède-t-on au bien\u00A0?",
            tap(CHAT_ID, "onb:skip").single().text,
        )
        val rent = tap(CHAT_ID, "onb:skip")

        assertEquals(1, rent.size)
        assertEquals(rentPromptText, rent.single().text)
        val stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RENT, stored.step)
        assertEquals("3", stored.rooms)
        assertEquals(2, stored.bathrooms)
        assertEquals(120, stored.area)
        assertEquals(PropertyType.APARTMENT, stored.propertyType)
        assertEquals(2370101L, stored.cityId)
        assertEquals(237010101L, stored.neighborhoodId)
        assertEquals(FIXED_DATE, stored.modifiedAt)
        assertNoConversationCreation()

        // Interrupted at the photo step, the next photo keeps earlier answers and advances the photo count.
        walkToPhotos()
        val png = Images.png(1, 1)
        val first = upload(fileId = "resume-photo-1", path = "photos/resume-1.png", bytes = png)
        assertEquals(1, first.size)
        assertEquals(OnboardingCopy.photoCount(1), first.single().text)
        val ackId = assertNotNull(assertNotNull(draft(20L)).photoAckMessageId)
        assertEquals(lastSentMessageId, ackId)
        val second = upload(fileId = "resume-photo-2", path = "photos/resume-2.png", bytes = png)
        assertTrue(second.isEmpty())
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    ackId,
                    OnboardingCopy.photoCount(2),
                    listOf(TelegramButton("Continuer", callbackData = "onb:continue")),
                ),
            ),
            editedMessages(),
        )
        assertEquals(ackId, assertNotNull(draft(20L)).photoAckMessageId)
        val atPhotos = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.PHOTOS, atPhotos.step)
        assertEquals(2, draftPhotos().size)
        assertEquals(OWNER_WHATSAPP_E164, atPhotos.ownerWhatsapp)
        assertNoConversationCreation()

        // Interrupted at the recap, the next text re-sends the recap with every earlier answer kept.
        tap(CHAT_ID, "onb:restart")
        walkToRecap()
        val recap = sendText(CHAT_ID, "bonjour")
        assertEquals(2, recap.size)
        assertTrue(recap[0].text.startsWith("Récapitulatif\n"))
        assertTrue(recap[0].text.contains("Type de bien : Appartement"))
        assertTrue(recap[0].text.contains("Quartier : Bastos"))
        assertEquals(OnboardingStep.RECAP, assertNotNull(draft(20L)).step)
        assertNoConversationCreation()
    }

    @Test
    fun `AC1 - an interrupted sale draft resumes on the next webhook message at the saved step`() {
        startSaleDraft()
        val atPrice = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.SALE_PRICE, atPrice.step)
        assertEquals(ListingType.SALE, atPrice.listingType)
        assertEquals(PropertyType.HOUSE, atPrice.propertyType)
        assertEquals(2370201L, atPrice.cityId)
        assertEquals(237020103L, atPrice.neighborhoodId)

        val owner = sendText(CHAT_ID, "45M FCFA")
        assertEquals(OnboardingCopy.ownerFirstNamePrompt(com.wutsi.ndopify.refdata.server.service.TenantFormatter(tenant1())).text, owner.single().text)
        var stored = assertNotNull(draft(20L))
        assertEquals(45_000_000L, stored.price)
        assertEquals(OnboardingStep.OWNER_FIRST_NAME, stored.step)
        assertEquals(PropertyType.HOUSE, stored.propertyType)
        assertEquals(2370201L, stored.cityId)
        assertEquals(237020103L, stored.neighborhoodId)

        sendText(CHAT_ID, "Mireille")
        sendText(CHAT_ID, "Ebongue")
        sendText(CHAT_ID, "mireille.ebongue@exemple.test")
        val photos = sendText(CHAT_ID, "+237 6 90 00 01 17")

        assertEquals(1, photos.size)
        assertEquals(photoPromptText, photos.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.PHOTOS, stored.step)
        assertEquals(ListingType.SALE, stored.listingType)
        assertEquals(45_000_000L, stored.price)
        assertEquals("Mireille", stored.ownerFirstName)
        assertEquals("Ebongue", stored.ownerLastName)
        assertEquals("mireille.ebongue@exemple.test", stored.ownerEmail)
        assertNoConversationCreation()
    }

    @Test
    fun `AC2 - a second ajouter offers Reprendre and Recommencer without changing the draft`() {
        walkToPhotos()
        val png = Images.png(1, 1)
        upload(fileId = "draft-photo", path = "photos/draft-photo.png", bytes = png)
        val oldModifiedAt = Date(FIXED_DATE.time - 3_600_000L)
        ageDraft(modifiedAt = oldModifiedAt)
        val before = assertNotNull(draft(20L))
        val photoRows = draftPhotos()
        val files = storedFiles("onboarding/drafts")
        assertEquals(1, photoRows.size)
        assertEquals(1, files.size)

        val reply = sendText(CHAT_ID, "/ajouter")

        val message = reply.single()
        assertEquals(
            "Brouillon en cours\n" +
                "Vous avez un brouillon en cours :\n\n" +
                "Location · Appartement · Yaoundé — Bastos (étape 7 sur 8).\n\n" +
                "Reprendre ou recommencer ? Recommencer efface ce brouillon.",
            message.text,
        )
        assertEquals(
            listOf(
                TelegramButton("Reprendre", callbackData = "onb:resume"),
                TelegramButton("Recommencer", callbackData = "onb:restart"),
            ),
            message.buttons,
        )
        val after = assertNotNull(draft(20L))
        assertEquals(before.copy(version = null, modifiedAt = FIXED_DATE), after.copy(version = null))
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))
        val photosAfter = draftPhotos()
        assertEquals(photoRows.map { it.path }, photosAfter.map { it.path })
        assertEquals(files.map { it.relativeTo(storageDir).path }, storedFiles("onboarding/drafts").map { it.relativeTo(storageDir).path })
        assertNoConversationCreation()
    }

    @Test
    fun `AC2 - Reprendre re-sends the interrupted step and Recommencer starts fresh`() {
        startDraft()
        ageDraft(modifiedAt = Date(FIXED_DATE.time - 3_600_000L))
        val atFacts = assertNotNull(draft(20L))
        val beforeSaves = atFacts.version
        val resumed = tap(CHAT_ID, "onb:resume")

        assertEquals(1, resumed.size)
        assertEquals(
            "Étape 4 sur 8 · Informations clés (optionnel)\n" +
                "Reprenons : Location · Appartement · Yaoundé — Bastos.\n" +
                "Combien de pièces ?",
            resumed.single().text,
        )
        assertEquals(roomsButtons, resumed.single().buttons)
        val afterResume = assertNotNull(draft(20L))
        assertEquals(atFacts.copy(version = null, modifiedAt = FIXED_DATE), afterResume.copy(version = null))
        assertTrue(afterResume.version!! > beforeSaves!!)
        assertNoConversationCreation()

        val restarted = tap(CHAT_ID, "onb:restart")
        assertEquals(2, restarted.size)
        assertEquals(OnboardingCopy.draftDiscarded(), restarted[0].text)
        assertTrue(restarted[0].buttons.isEmpty())
        assertEquals(transactionText, restarted[1].text)
        assertEquals(transactionButtons, restarted[1].buttons)
        val fresh = assertNotNull(draft(20L))
        assertTrue(fresh.id != atFacts.id)
        assertEquals(OnboardingStep.TRANSACTION, fresh.step)
        assertEquals(ListingType.RENTAL, fresh.listingType)
        assertFalse(fresh.editing)
        assertFalse(fresh.changingTransaction)
        assertNull(fresh.propertyType)
        assertNull(fresh.cityId)
        assertNull(fresh.neighborhoodId)
        assertNull(fresh.ownerEmail)
        assertNull(fresh.photoAckMessageId)
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))
        assertNoConversationCreation()

        // Recommencer on a draft with photos discards its photo rows and stored files.
        val old = assertNotNull(draft(20L))
        walkToPhotos()
        upload(fileId = "restart-photo", path = "photos/restart-photo.png")
        val withPhoto = assertNotNull(draft(20L))
        assertNotNull(withPhoto.photoAckMessageId)
        assertEquals(1, draftPhotos().size)
        assertEquals(1, storedFiles("onboarding/drafts").size)
        val withPhotoRestarted = tap(CHAT_ID, "onb:restart")
        assertEquals(2, withPhotoRestarted.size)
        assertEquals(OnboardingCopy.draftDiscarded(), withPhotoRestarted[0].text)
        assertEquals(transactionText, withPhotoRestarted[1].text)
        assertEquals(0, countTable("T_ONBOARDING_DRAFT_PHOTO"))
        assertTrue(storedFiles("onboarding/drafts").isEmpty())
        val freshAfterPhotos = assertNotNull(draft(20L))
        assertTrue(freshAfterPhotos.id != withPhoto.id)
        assertTrue(freshAfterPhotos.id != old.id)
        assertEquals(OnboardingStep.TRANSACTION, freshAfterPhotos.step)
        assertNull(freshAfterPhotos.photoAckMessageId)
        assertNull(freshAfterPhotos.ownerWhatsapp)
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))
        assertNoConversationCreation()
    }

    @Test
    fun `AC3 - annuler and the Annuler button discard the draft and its photos and create nothing`() {
        walkToPhotos()
        val png = Images.png(1, 1)
        upload(fileId = "cancel-photo", path = "photos/cancel-photo.png", bytes = png)
        val oldDraft = assertNotNull(draft(20L))
        assertNotNull(oldDraft.photoAckMessageId)
        val photoPath = draftPhotos().single().path
        val file = File(storageDir, photoPath)
        assertTrue(file.isFile)

        val cancelled = sendText(CHAT_ID, "/annuler")

        assertEquals(1, cancelled.size)
        assertEquals(
            "Brouillon supprimé : Location · Appartement · Yaoundé — Bastos. Aucun mandat n'a été créé.\n\n" +
                "Envoyez /add ou Ajouter un bien pour recommencer.",
            cancelled.single().text,
        )
        assertEquals(
            listOf(TelegramButton("Ajouter un bien", callbackData = "onb:start")),
            cancelled.single().buttons,
        )
        assertNull(draft(20L))
        assertNull(draft(20L)?.photoAckMessageId)
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT_PHOTO"))
        assertFalse(file.exists())
        assertTrue(storedFiles("onboarding/drafts").isEmpty())
        assertNoConversationCreation()

        val fresh = tap(CHAT_ID, "onb:start")
        assertEquals(2, fresh.size)
        assertEquals(entryIntro48, fresh[0].text)
        assertEquals(transactionText, fresh[1].text)
        val freshDraft = assertNotNull(draft(20L))
        assertTrue(freshDraft.id != oldDraft.id)
        assertEquals(OnboardingStep.TRANSACTION, freshDraft.step)
        assertNull(freshDraft.photoAckMessageId)
        assertNull(freshDraft.ownerEmail)
        assertNoConversationCreation()

        // Annuler on the recap discards the active draft and creates nothing.
        walkToRecap()
        val atRecap = assertNotNull(draft(20L))
        val fromRecap = tap(CHAT_ID, "onb:cancel")
        assertEquals(1, fromRecap.size)
        assertEquals(
            "Brouillon supprimé : Location · Appartement · Yaoundé — Bastos. Aucun mandat n'a été créé.\n\n" +
                "Envoyez /add ou Ajouter un bien pour recommencer.",
            fromRecap.single().text,
        )
        assertEquals(
            listOf(TelegramButton("Ajouter un bien", callbackData = "onb:start")),
            fromRecap.single().buttons,
        )
        assertNull(draft(20L))
        assertNotNull(atRecap.id)
        assertNoConversationCreation()
    }

    @Test
    fun `AC3 - the Annuler button on a failed confirmation discards the draft without creating anything`() {
        walkToPhotos()
        upload(fileId = "failed-confirm-photo", path = "photos/failed-confirm-photo.png")
        tap(CHAT_ID, "onb:continue")
        assertEquals(1, draftPhotos().size)
        assertEquals(1, storedFiles("onboarding/drafts").size)
        doAnswer { throw IllegalStateException("listing creation failed") }
            .whenever(listingService).createForOnboarded(any(), anyOrNull())

        val failed = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = "En appuyant sur Confirmer, vous attestez :\n$ATTESTATION")

        assertEquals(1, failed.size)
        assertEquals(
            listOf(
                TelegramButton("Réessayer", callbackData = "onb:confirm"),
                TelegramButton("Annuler", callbackData = "onb:cancel"),
            ),
            failed.single().buttons,
        )
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))
        assertNoConversationCreation()

        val cancelled = tap(CHAT_ID, "onb:cancel", messageId = 52L, text = failed.single().text)

        assertEquals(1, cancelled.size)
        assertTrue(cancelled.single().text.startsWith("Brouillon supprimé : Location · Appartement · Yaoundé — Bastos."))
        assertEquals(
            listOf(TelegramButton("Ajouter un bien", callbackData = "onb:start")),
            cancelled.single().buttons,
        )
        assertNull(draft(20L))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT_PHOTO"))
        assertTrue(storedFiles("onboarding/drafts").isEmpty())
        assertNoConversationCreation()
    }

    @Test
    fun `AC3 - annuler in a group, unlinked chat or with no draft changes nothing`() {
        val noDraft = sendText(CHAT_ID, "/annuler")
        assertEquals(1, noDraft.size)
        assertEquals(
            "Aucune action en cours à annuler. Envoyez /add pour ajouter un bien.",
            noDraft.single().text,
        )
        assertEquals(
            listOf(TelegramButton("Ajouter un bien", callbackData = "onb:start")),
            noDraft.single().buttons,
        )
        assertNull(draft(20L))
        assertNoConversationCreation()

        startDraft()
        val before = assertNotNull(draft(20L))

        val group = sendText(CHAT_ID, "/annuler", type = "group")
        assertEquals(1, group.size)
        assertEquals(
            "Ajouter un bien se fait en conversation privée avec le bot. " +
                "Ouvrez une discussion privée pour continuer.",
            group.single().text,
        )
        assertEquals(
            listOf(TelegramButton("Ouvrir la discussion privée", url = "https://t.me/qa-bot")),
            group.single().buttons,
        )
        assertSameDraft(before, draft(20L))

        val unlinked = sendText(9999L, "/annuler")
        assertEquals(1, unlinked.size)
        assertEquals(
            "Ajouter un bien est réservé aux comptes agents liés à Ndopify.\n" +
                "Pour lier ce compte :\n" +
                "1. Dans votre espace agent, ouvrez la page Telegram et demandez votre lien.\n" +
                "2. Ouvrez le lien reçu par e-mail depuis l'appareil où Telegram est installé.\n" +
                "3. Appuyez sur Démarrer.",
            unlinked.single().text,
        )
        assertTrue(unlinked.single().buttons.isEmpty())
        assertSameDraft(before, draft(20L))
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))
        assertNoConversationCreation()
    }

    @Test
    fun `AC3 - cancel discards the active draft with the same summary and add guidance`() {
        startDraft()
        val before = assertNotNull(draft(20L))

        val cancelled = sendText(CHAT_ID, "/cancel")

        assertEquals(1, cancelled.size)
        assertEquals(
            "Brouillon supprimé : Location · Appartement · Yaoundé — Bastos. Aucun mandat n'a été créé.\n\n" +
                "Envoyez /add ou Ajouter un bien pour recommencer.",
            cancelled.single().text,
        )
        assertEquals(
            listOf(TelegramButton("Ajouter un bien", callbackData = "onb:start")),
            cancelled.single().buttons,
        )
        assertNull(draft(20L))
        assertNotNull(before.id)
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertNoConversationCreation()
    }

    @Test
    fun `AC7 - done during a draft keeps it and replies Aucune photo à terminer`() {
        startDraft()
        val before = assertNotNull(draft(20L))

        val replied = sendText(CHAT_ID, "/done")

        assertEquals(1, replied.size)
        assertEquals(
            "Aucune photo à terminer. Terminez l'étape en cours, ou envoyez /cancel pour abandonner le brouillon.",
            replied.single().text,
        )
        assertTrue(replied.single().buttons.isEmpty())
        assertSameDraft(before, draft(20L))
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))
        assertNoConversationCreation()
    }

    @Test
    fun `AC4 - a draft untouched beyond the configured window expires on the next message with the French explanation`() {
        val stale = Date(FIXED_DATE.time - 48L * 3_600_000L - 60_000L)

        // Next text message
        startDraft()
        ageDraft(modifiedAt = stale)
        val expiredText = sendText(CHAT_ID, "3 pièces, 2 salles de bain, 120 m²")
        assertEquals(1, expiredText.size)
        assertEquals(OnboardingCopy.expired(), expiredText.single().text)
        assertEquals(expiredReply(), expiredText.single().buttons)
        assertNull(draft(20L))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertNoConversationCreation()

        // Next photo
        walkToPhotos()
        upload(fileId = "expired-photo-1", path = "photos/expired-1.png")
        assertNotNull(assertNotNull(draft(20L)).photoAckMessageId)
        assertEquals(1, countTable("T_ONBOARDING_DRAFT_PHOTO"))
        assertEquals(1, storedFiles("onboarding/drafts").size)
        ageDraft(modifiedAt = stale)
        val expiredPhoto = upload(fileId = "expired-photo-2", path = "photos/expired-2.png")
        assertEquals(OnboardingCopy.expired(), expiredPhoto.single().text)
        assertEquals(expiredReply(), expiredPhoto.single().buttons)
        assertNull(draft(20L))
        assertNull(draft(20L)?.photoAckMessageId)
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT_PHOTO"))
        assertTrue(storedFiles("onboarding/drafts").isEmpty())
        assertNoConversationCreation()

        // Next inline button action
        startDraft()
        ageDraft(modifiedAt = stale)
        val expiredAction = tap(CHAT_ID, "onb:skip")
        assertEquals(1, expiredAction.size)
        assertEquals(OnboardingCopy.expired(), expiredAction.single().text)
        assertEquals(expiredReply(), expiredAction.single().buttons)
        assertNull(draft(20L))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertNoConversationCreation()
    }

    @Test
    fun `AC4 - a draft inside the window resumes normally`() {
        startDraft()
        ageDraft(modifiedAt = Date(FIXED_DATE.time - 47L * 3_600_000L))

        tap(CHAT_ID, "onb:rooms:3")
        tap(CHAT_ID, "onb:bathrooms:2")
        sendText(CHAT_ID, "120")
        repeat(3) { tap(CHAT_ID, "onb:skip") }
        val reply = tap(CHAT_ID, "onb:skip")

        assertEquals(1, reply.size)
        assertEquals(rentPromptText, reply.single().text)
        val stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RENT, stored.step)
        assertEquals("3", stored.rooms)
        assertEquals(FIXED_DATE, stored.modifiedAt)
        assertNoConversationCreation()
    }

    @Test
    fun `AC5 - every tenant uses the same configured window`() {
        val justExpired = Date(FIXED_DATE.time - 48L * 3_600_000L - 60_000L)
        val almostExpired = Date(FIXED_DATE.time - 47L * 3_600_000L)
        val tenants = listOf(
            Triple(CHAT_ID, 20L, 1L),
            Triple(OTHER_TENANT_CHAT_ID, 90L, 2L),
        )

        for ((chatId, agentId, tenantId) in tenants) {
            startDraft(chatId)
            ageDraft(agentId = agentId, tenantId = tenantId, modifiedAt = justExpired)
            val expired = sendText(chatId, "3 pièces, 2 salles de bain, 120 m²")
            assertEquals(1, expired.size)
            assertEquals(OnboardingCopy.expired(), expired.single().text)
            assertEquals(expiredReply(), expired.single().buttons)
            assertNull(draft(agentId, tenantId))
            assertEquals(0, countTableForTenant("T_ONBOARDING_DRAFT", tenantId))
        }

        for ((chatId, agentId, tenantId) in tenants) {
            startDraft(chatId)
            ageDraft(agentId = agentId, tenantId = tenantId, modifiedAt = almostExpired)
            tap(chatId, "onb:rooms:3")
            tap(chatId, "onb:bathrooms:2")
            sendText(chatId, "120")
            repeat(3) { tap(chatId, "onb:skip") }
            val alive = tap(chatId, "onb:skip")
            assertEquals(1, alive.size)
            assertEquals(rentPromptText, alive.single().text)
            val stored = assertNotNull(draft(agentId, tenantId))
            assertEquals(OnboardingStep.RENT, stored.step)
        }
        assertNoConversationCreation()
    }

    @Test
    fun `AC6 - another tenant's chat and forged actions cannot resume restart cancel or expire a draft`() {
        walkToPhotos()
        val png = Images.png(1, 1)
        upload(fileId = "isolated-photo", path = "photos/isolated-photo.png", bytes = png)
        val tenant1Draft = assertNotNull(draft(20L))
        val tenant1PhotoRows = draftPhotos()
        val photoPath = tenant1PhotoRows.single().path
        val tenant1Files = storedFiles("onboarding/drafts")

        // Tenant 2 has no draft: resume/restart/cancel from its chat change nothing.
        val foreignCallback = tap(OTHER_TENANT_CHAT_ID, "onb:resume")
        assertTrue(foreignCallback.isEmpty())
        verify(client).answerCallbackQuery("cb-1", "Action impossible.")
        val foreignCancel = sendText(OTHER_TENANT_CHAT_ID, "/annuler")
        assertEquals(1, foreignCancel.size)
        assertEquals(
            "Aucune action en cours à annuler. Envoyez /add pour ajouter un bien.",
            foreignCancel.single().text,
        )
        assertSameDraft(tenant1Draft, draft(20L))
        assertEquals(tenant1PhotoRows.map { it.path }, draftPhotos().map { it.path })
        assertEquals(tenant1Files.map { it.name }, storedFiles("onboarding/drafts").map { it.name })
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))

        val logger = LoggerFactory.getLogger("com.wutsi.ndopify.onboarding") as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        val previousLevel = logger.level
        logger.level = Level.DEBUG
        logger.addAppender(appender)
        try {
            // Resume then cancel the tenant 1 draft while capturing every onboarding log line.
            tap(CHAT_ID, "onb:resume")
            sendText(CHAT_ID, "3 pièces, 2 salles de bain, 120 m²")
            sendText(CHAT_ID, "/annuler")
            assertNull(draft(20L))
            assertTrue(storedFiles("onboarding/drafts").isEmpty())

            // A fresh draft expires untouched; its input is not stored and no record is created.
            startDraft()
            ageDraft(modifiedAt = Date(FIXED_DATE.time - 48L * 3_600_000L - 60_000L))
            sendText(CHAT_ID, "trois")
            assertNull(draft(20L))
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
            "trois",
            "120",
            "150K FCFA",
            "2 mois",
            "12 mois",
            "15/01/2027",
            CHAT_ID.toString(),
            OTHER_TENANT_CHAT_ID.toString(),
            "onboarding/drafts",
            photoPath,
        )
        appender.list.forEach { event ->
            val message = event.formattedMessage
            secrets.forEach { secret ->
                assertFalse(message.contains(secret), "log leaked '$secret': $message")
            }
        }
        assertNoConversationCreation()
    }

    @Test
    fun `AC7 - entry intro, draft states, recap Annuler button and expired copy match the prototype`() {
        val tenant1Entry = sendText(CHAT_ID, "/ajouter")
        assertEquals(entryIntro48, tenant1Entry[0].text)
        assertEquals(transactionText, tenant1Entry[1].text)
        assertEquals(transactionButtons, tenant1Entry[1].buttons)

        val tenant2Entry = sendText(OTHER_TENANT_CHAT_ID, "/ajouter")
        assertEquals(entryIntro48, tenant2Entry[0].text)
        assertEquals(transactionText, tenant2Entry[1].text)
        assertEquals(transactionButtons, tenant2Entry[1].buttons)
        assertTrue(tenant2Entry[0].text.contains("Vos réponses sont conservées 48 h ; envoyez /cancel pour effacer."))

        tap(CHAT_ID, "onb:transaction:RENTAL")
        tap(CHAT_ID, "onb:category:RESIDENTIAL")
        tap(CHAT_ID, "onb:type:APARTMENT")
        tap(CHAT_ID, "onb:city:2370101")
        tap(CHAT_ID, "onb:neighbourhood:237010101")
        val draftExists = sendText(CHAT_ID, "/ajouter")
        assertEquals(
            "Brouillon en cours\n" +
                "Vous avez un brouillon en cours :\n\n" +
                "Location · Appartement · Yaoundé — Bastos (étape 4 sur 8).\n\n" +
                "Reprendre ou recommencer ? Recommencer efface ce brouillon.",
            draftExists.single().text,
        )
        assertEquals(
            listOf(
                TelegramButton("Reprendre", callbackData = "onb:resume"),
                TelegramButton("Recommencer", callbackData = "onb:restart"),
            ),
            draftExists.single().buttons,
        )

        val resumed = tap(CHAT_ID, "onb:resume")
        assertEquals(
            "Étape 4 sur 8 · Informations clés (optionnel)\n" +
                "Reprenons : Location · Appartement · Yaoundé — Bastos.\n" +
                "Combien de pièces ?",
            resumed.single().text,
        )
        assertEquals(roomsButtons, resumed.single().buttons)
        val restarted = tap(CHAT_ID, "onb:restart")
        assertEquals(OnboardingCopy.draftDiscarded(), restarted[0].text)
        assertEquals(transactionText, restarted[1].text)

        sendText(CHAT_ID, "/ajouter")
        tap(CHAT_ID, "onb:transaction:RENTAL")
        tap(CHAT_ID, "onb:category:RESIDENTIAL")
        tap(CHAT_ID, "onb:type:APARTMENT")
        tap(CHAT_ID, "onb:city:2370101")
        tap(CHAT_ID, "onb:neighbourhood:237010101")
        val cancelled = sendText(CHAT_ID, "/annuler")
        assertEquals(
            "Brouillon supprimé : Location · Appartement · Yaoundé — Bastos. Aucun mandat n'a été créé.\n\n" +
                "Envoyez /add ou Ajouter un bien pour recommencer.",
            cancelled.single().text,
        )
        assertEquals(
            listOf(TelegramButton("Ajouter un bien", callbackData = "onb:start")),
            cancelled.single().buttons,
        )

        startDraft()
        ageDraft(modifiedAt = Date(FIXED_DATE.time - 48L * 3_600_000L - 60_000L))
        val expired = sendText(CHAT_ID, "bonjour")
        assertEquals("Ce brouillon a expiré. Envoyez Ajouter un bien pour recommencer.", expired.single().text)
        assertEquals(expiredReply(), expired.single().buttons)

        val recap = walkToRecap()
        assertEquals(2, recap.size)
        assertEquals(
            listOf(
                TelegramButton("Confirmer", callbackData = "onb:confirm"),
                TelegramButton("Modifier", callbackData = "onb:modify"),
                TelegramButton("Annuler", callbackData = "onb:cancel"),
            ),
            recap[1].buttons,
        )

        val allCopy = listOf(
            tenant1Entry,
            tenant2Entry,
            draftExists,
            resumed,
            restarted,
            cancelled,
            expired,
            recap,
            OnboardingCopy.confirmFailed().let { reply ->
                listOf(SentMessage(CHAT_ID, reply.messages.single().text, emptyList()))
            },
        ).flatten()
        for (message in allCopy) {
            val text = message.text + " " + message.buttons.joinToString(" ") { it.text }
            for (word in listOf("/position", "rappel", "relance")) {
                assertFalse(text.contains(word, ignoreCase = true), "copy must not contain '$word': $text")
            }
        }
        assertNoConversationCreation()
    }

    private fun tenant1() = com.wutsi.ndopify.refdata.server.domain.TenantEntity(
        id = 1L,
        name = "Ndopify",
        countryCode = "CM",
        currencyCode = "XAF",
        currencySymbol = "FCFA",
        locales = listOf("fr-CM"),
        numberFormat = "#,##0",
        monetaryFormat = "#,##0 FCFA",
        dateFormat = "dd MMM yyyy",
        timeFormat = "HH:mm",
        timeZone = "Africa/Douala",
        partnerCentralUrl = "https://npc.example",
    )
}
