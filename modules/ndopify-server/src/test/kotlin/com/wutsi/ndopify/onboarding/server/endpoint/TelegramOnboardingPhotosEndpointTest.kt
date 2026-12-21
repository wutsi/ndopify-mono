package com.wutsi.ndopify.onboarding.server.endpoint

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.platform.image.Images
import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
import com.wutsi.ndopify.platform.telegram.TelegramException
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.slf4j.LoggerFactory
import org.springframework.test.context.jdbc.Sql
import java.io.File
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingFlowEndpoint.sql"])
class TelegramOnboardingPhotosEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    private val photoPromptText = "Étape 7 sur 8 · Photos (optionnel)\n" +
        "Envoyez les photos du bien. Images uniquement, 5 Mo au plus chacune, 20 photos au plus."
    private val confirmationText = "En appuyant sur Confirmer, vous attestez :\n$ATTESTATION"

    private fun upload(fileId: String, path: String, bytes: ByteArray): List<SentMessage> {
        stubTelegramDownload(fileId, path, bytes.size.toLong(), bytes)
        return sendPhotoMessage(CHAT_ID, fileId, bytes.size.toLong())
    }

    @Test
    fun `AC1 - owner answer leads to the photo step and Passer sends none copy then recap with Aucune`() {
        val photo = walkToPhotos()

        assertEquals(1, photo.size)
        assertEquals(photoPromptText, photo.single().text)
        assertEquals(listOf(TelegramButton("Passer", callbackData = "onb:skip")), photo.single().buttons)
        val stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.PHOTOS, stored.step)
        assertEquals(OWNER_WHATSAPP_E164, stored.ownerWhatsapp)
        assertNoConversationCreation()
        assertEquals(0, countTable("T_ONBOARDING_DRAFT_PHOTO"))

        val skipped = tap(CHAT_ID, "onb:skip")

        assertEquals(3, skipped.size)
        assertEquals("Aucune photo ajoutée. Vous pourrez en ajouter dans Partner Central.", skipped[0].text)
        assertTrue(skipped[0].buttons.isEmpty())
        assertTrue(skipped[1].text.contains("Photos\nPhotos : Aucune"), skipped[1].text)
        assertEquals(confirmationText, skipped[2].text)
        assertEquals(OnboardingStep.RECAP, assertNotNull(draft(20L)).step)
        assertNoConversationCreation()
        assertEquals(0, countTable("T_ONBOARDING_DRAFT_PHOTO"))
        assertTrue(storedFiles("onboarding/drafts").isEmpty())
    }

    @Test
    fun `AC2 - valid photos are accepted in order acknowledged with count and Continuer and the recap shows the count`() {
        walkToPhotos()
        val png = Images.png(1, 1)
        val jpg = Images.jpeg(1, 1)

        val first = upload("file-1", "photos/one.jpg", png)
        assertEquals(1, first.size)
        assertEquals(OnboardingCopy.photoCount(1), first.single().text)
        assertEquals(listOf(TelegramButton("Continuer", callbackData = "onb:continue")), first.single().buttons)
        assertEquals(OnboardingStep.PHOTOS, assertNotNull(draft(20L)).step)
        val ackId = assertNotNull(assertNotNull(draft(20L)).photoAckMessageId)
        assertEquals(lastSentMessageId, ackId)
        assertTrue(editedMessages().isEmpty())

        val second = upload("file-2", "photos/two.png", jpg)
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

        val draft = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.PHOTOS, draft.step)
        val photos = draftPhotos()
        assertEquals(2, photos.size)
        assertEquals(listOf("image/png", "image/jpeg"), photos.map { it.mimeType })
        assertTrue(photos[0].path.matches(Regex("onboarding/drafts/${draft.id}/[0-9a-f-]{36}\\.png")), photos[0].path)
        assertTrue(photos[1].path.matches(Regex("onboarding/drafts/${draft.id}/[0-9a-f-]{36}\\.jpg")), photos[1].path)
        assertEquals(listOf(png.size.toLong(), jpg.size.toLong()), photos.map { it.sizeBytes })
        photos.zip(listOf(png, jpg)).forEach { (row, bytes) ->
            val file = File(storageDir, row.path)
            assertTrue(file.isFile, row.path)
            assertTrue(file.readBytes().contentEquals(bytes))
        }
        assertEquals(0, countTable("T_LISTING_IMAGE"))
        assertNoConversationCreation()

        val recap = tap(CHAT_ID, "onb:continue")

        assertEquals(2, recap.size)
        assertTrue(recap[0].text.contains("Photos\nPhotos : 2 photos"), recap[0].text)
        assertEquals(confirmationText, recap[1].text)
        assertEquals(OnboardingStep.RECAP, assertNotNull(draft(20L)).step)
        assertNull(assertNotNull(draft(20L)).photoAckMessageId)
        assertEquals(2, draftPhotos().size)
        assertNoConversationCreation()
    }

    @Test
    fun `AC3 - a PDF oversize or invalid-pixel file is refused without storing and the 20-photo cap replies the limit copy without a 21st row`() {
        walkToPhotos()
        val png = Images.png(1, 1)
        val first = upload("valid-1", "photos/valid.png", png)
        assertEquals(1, first.size)
        assertEquals(OnboardingCopy.photoCount(1), first.single().text)
        val ackId = assertNotNull(assertNotNull(draft(20L)).photoAckMessageId)
        assertEquals(lastSentMessageId, ackId)

        val pdf = "%PDF-1.7 not an image".toByteArray()
        val refusedPdf = upload("pdf-1", "files/dossier.pdf", pdf)
        assertEquals(1, refusedPdf.size)
        assertEquals(OnboardingCopy.PHOTOS_INVALID, refusedPdf.single().text)
        assertEquals(listOf(TelegramButton("Passer", callbackData = "onb:skip")), refusedPdf.single().buttons)
        assertEquals(1, draftPhotos().size)
        assertEquals(1, storedFiles("onboarding/drafts").size)
        assertEquals(ackId, assertNotNull(draft(20L)).photoAckMessageId)
        assertTrue(editedMessages().isEmpty())

        val declaredOversize = sendPhotoMessage(
            CHAT_ID,
            "oversize-declared",
            DirectUploadService.MAX_BYTES + 1,
        )
        assertEquals(1, declaredOversize.size)
        assertEquals(OnboardingCopy.PHOTOS_INVALID, declaredOversize.single().text)
        verify(client, never()).getFile("oversize-declared")
        assertEquals(1, draftPhotos().size)
        assertEquals(1, storedFiles("onboarding/drafts").size)
        assertEquals(ackId, assertNotNull(draft(20L)).photoAckMessageId)
        assertTrue(editedMessages().isEmpty())

        val pixelBomb = Images.headerOnlyPng(100_000, 100_000)
        val refusedPixels = upload("pixel-bomb", "photos/bomb.png", pixelBomb)
        assertEquals(1, refusedPixels.size)
        assertEquals(OnboardingCopy.PHOTOS_INVALID, refusedPixels.single().text)
        assertEquals(1, draftPhotos().size)
        assertEquals(1, storedFiles("onboarding/drafts").size)
        assertEquals(ackId, assertNotNull(draft(20L)).photoAckMessageId)
        assertTrue(editedMessages().isEmpty())

        stubTelegramDownload("bulk", "photos/bulk.png", png.size.toLong(), png)
        repeat(19) { index ->
            val sent = sendPhotoMessage(CHAT_ID, "bulk", png.size.toLong())
            assertTrue(sent.isEmpty())
            val edited = editedMessages().single()
            assertEquals(CHAT_ID, edited.chatId)
            assertEquals(ackId, edited.messageId)
            if (index < 18) {
                assertEquals(OnboardingCopy.photoCount(index + 2), edited.text)
            } else {
                assertEquals(OnboardingCopy.PHOTOS_LIMIT, edited.text)
            }
            assertEquals(listOf(TelegramButton("Continuer", callbackData = "onb:continue")), edited.buttons)
        }
        assertEquals(20, draftPhotos().size)
        assertEquals(20, storedFiles("onboarding/drafts").size)
        assertEquals(ackId, assertNotNull(draft(20L)).photoAckMessageId)

        val over = sendPhotoMessage(CHAT_ID, "bulk", png.size.toLong())

        assertTrue(over.isEmpty())
        assertTrue(editedMessages().isEmpty())
        assertEquals(ackId, assertNotNull(draft(20L)).photoAckMessageId)
        assertEquals(20, draftPhotos().size)
        assertEquals(20, storedFiles("onboarding/drafts").size)

        val recap = tap(CHAT_ID, "onb:continue")
        assertTrue(recap[0].text.contains("Photos\nPhotos : 20 photos"), recap[0].text)
        assertNull(assertNotNull(draft(20L)).photoAckMessageId)
        assertNoConversationCreation()
    }

    @Test
    fun `AC4 - Modifier reopens Photos and returns the updated recap, transaction changes and other edits keep photos and both recaps show the Photos row`() {
        walkToPhotos()
        val first = upload("p1", "photos/1.png", Images.png(1, 1))
        assertEquals(1, first.size)
        assertEquals(OnboardingCopy.photoCount(1), first.single().text)
        val firstAckId = assertNotNull(assertNotNull(draft(20L)).photoAckMessageId)
        assertEquals(lastSentMessageId, firstAckId)
        val second = upload("p2", "photos/2.jpg", Images.jpeg(1, 1))
        assertTrue(second.isEmpty())
        val secondEdit = editedMessages().single()
        assertEquals(firstAckId, secondEdit.messageId)
        assertEquals(OnboardingCopy.photoCount(2), secondEdit.text)

        val rentalRecap = tap(CHAT_ID, "onb:continue")
        assertTrue(rentalRecap[0].text.contains("Transaction : Location"))
        assertTrue(rentalRecap[0].text.contains("Photos\nPhotos : 2 photos"))
        assertNull(assertNotNull(draft(20L)).photoAckMessageId)
        assertNoConversationCreation()

        tap(CHAT_ID, "onb:modify")
        val editPhotos = tap(CHAT_ID, "onb:edit:photos")
        assertEquals(OnboardingCopy.photosCountPrompt(2).messages.single().text, editPhotos.single().text)
        assertEquals(listOf(TelegramButton("Continuer", callbackData = "onb:continue")), editPhotos.single().buttons)
        val storedEdit = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.PHOTOS, storedEdit.step)
        assertTrue(storedEdit.editing)
        assertNull(storedEdit.photoAckMessageId)
        val p3 = upload("p3", "photos/3.png", Images.png(1, 1))
        assertEquals(1, p3.size)
        assertEquals(OnboardingCopy.photoCount(3), p3.single().text)
        assertEquals(listOf(TelegramButton("Continuer", callbackData = "onb:continue")), p3.single().buttons)
        assertTrue(editedMessages().isEmpty())
        val newAckId = assertNotNull(assertNotNull(draft(20L)).photoAckMessageId)
        assertTrue(newAckId != firstAckId)
        assertEquals(lastSentMessageId, newAckId)
        val finished = tap(CHAT_ID, "onb:continue")
        assertEquals(2, finished.size)
        assertTrue(finished[0].text.contains("Photos\nPhotos : 3 photos"), finished[0].text)
        assertFalse(finished.any { it.text == "Réponse mise à jour." })
        assertEquals(confirmationText, finished[1].text)
        val afterEdit = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RECAP, afterEdit.step)
        assertFalse(afterEdit.editing)
        assertNull(afterEdit.photoAckMessageId)
        assertEquals(3, draftPhotos().size)
        assertNoConversationCreation()

        tap(CHAT_ID, "onb:modify")
        val transactionQuestion = tap(CHAT_ID, "onb:edit:transaction")
        assertEquals("Étape 1 sur 8 · Transaction\nLocation ou vente ?", transactionQuestion.single().text)
        val salePriceQuestion = tap(CHAT_ID, "onb:transaction:SALE")
        assertEquals(
            "Étape 5 sur 8 · Prix de vente\nQuel est le prix de vente ? Ex. : 45M FCFA",
            salePriceQuestion.single().text,
        )
        val saleRecap = sendText(CHAT_ID, "45M FCFA")
        assertEquals(2, saleRecap.size)
        assertTrue(saleRecap[0].text.contains("Transaction : Vente"))
        assertTrue(saleRecap[0].text.contains("Photos\nPhotos : 3 photos"), saleRecap[0].text)
        val saleDraft = assertNotNull(draft(20L))
        assertEquals(ListingType.SALE, saleDraft.listingType)
        assertEquals(OnboardingStep.RECAP, saleDraft.step)
        assertEquals(3, draftPhotos().size)

        tap(CHAT_ID, "onb:modify")
        val typeEdit = tap(CHAT_ID, "onb:edit:type")
        assertEquals(
            "Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?",
            typeEdit.single().text,
        )
        tap(CHAT_ID, "onb:category:RESIDENTIAL")
        val typeDone = tap(CHAT_ID, "onb:type:APARTMENT")
        assertEquals(3, typeDone.size)
        assertEquals("Réponse mise à jour.", typeDone[0].text)
        assertTrue(typeDone[1].text.contains("Transaction : Vente"))
        assertTrue(typeDone[1].text.contains("Photos\nPhotos : 3 photos"), typeDone[1].text)
        assertEquals(3, draftPhotos().size)
        assertNoConversationCreation()
    }

    @Test
    fun `AC1 - consecutive photos of one batch update one acknowledgement message to the final count`() {
        walkToPhotos()
        val first = upload("batch-1", "photos/batch-1.png", Images.png(1, 1))
        assertEquals(1, first.size)
        assertEquals(OnboardingCopy.photoCount(1), first.single().text)
        assertEquals(listOf(TelegramButton("Continuer", callbackData = "onb:continue")), first.single().buttons)
        val ackId = assertNotNull(assertNotNull(draft(20L)).photoAckMessageId)
        assertEquals(lastSentMessageId, ackId)

        val second = upload("batch-2", "photos/batch-2.jpg", Images.jpeg(1, 1))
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

        val recap = tap(CHAT_ID, "onb:continue")
        assertEquals(2, recap.size)
        assertTrue(recap[0].text.contains("Photos\nPhotos : 2 photos"), recap[0].text)
        assertNull(assertNotNull(draft(20L)).photoAckMessageId)
        assertNoConversationCreation()
    }

    @Test
    fun `AC4 - a new batch after leaving the photo step gets its own acknowledgement`() {
        walkToPhotos()
        val first = upload("new-batch-1", "photos/new-batch-1.png", Images.png(1, 1))
        assertEquals(1, first.size)
        assertEquals(OnboardingCopy.photoCount(1), first.single().text)
        val firstAckId = assertNotNull(assertNotNull(draft(20L)).photoAckMessageId)
        assertEquals(lastSentMessageId, firstAckId)
        val second = upload("new-batch-2", "photos/new-batch-2.jpg", Images.jpeg(1, 1))
        assertTrue(second.isEmpty())
        val update = editedMessages().single()
        assertEquals(firstAckId, update.messageId)
        assertEquals(OnboardingCopy.photoCount(2), update.text)

        val recap = tap(CHAT_ID, "onb:continue")
        assertEquals(2, recap.size)
        assertTrue(recap[0].text.contains("Photos\nPhotos : 2 photos"), recap[0].text)
        tap(CHAT_ID, "onb:modify")
        val editPhotos = tap(CHAT_ID, "onb:edit:photos")
        assertEquals(OnboardingCopy.photosCountPrompt(2).messages.single().text, editPhotos.single().text)
        assertEquals(listOf(TelegramButton("Continuer", callbackData = "onb:continue")), editPhotos.single().buttons)
        assertNull(assertNotNull(draft(20L)).photoAckMessageId)

        val third = upload("new-batch-3", "photos/new-batch-3.png", Images.png(1, 1))
        assertEquals(1, third.size)
        assertEquals(OnboardingCopy.photoCount(3), third.single().text)
        assertEquals(listOf(TelegramButton("Continuer", callbackData = "onb:continue")), third.single().buttons)
        assertTrue(editedMessages().isEmpty())
        val newAckId = assertNotNull(assertNotNull(draft(20L)).photoAckMessageId)
        assertTrue(newAckId != firstAckId)
        assertEquals(lastSentMessageId, newAckId)

        val finalRecap = tap(CHAT_ID, "onb:continue")
        assertEquals(2, finalRecap.size)
        assertTrue(finalRecap[0].text.contains("Photos\nPhotos : 3 photos"), finalRecap[0].text)
        assertTrue(editedMessages().none { it.messageId == firstAckId })
        assertNull(assertNotNull(draft(20L)).photoAckMessageId)
        assertNoConversationCreation()
    }

    @Test
    fun `AC5 - another tenant's chat neither updates nor inherits the acknowledgement reference`() {
        val png = Images.png(1, 1)
        walkToPhotos()
        val first = upload("tenant-1-photo", "photos/tenant-1.png", png)
        assertEquals(1, first.size)
        assertEquals(OnboardingCopy.photoCount(1), first.single().text)
        val tenant1Draft = assertNotNull(draft(20L))
        val ackId = assertNotNull(tenant1Draft.photoAckMessageId)
        val photoPaths = draftPhotos().map { it.path }

        stubTelegramDownload("tenant-2-photo", "photos/tenant-2.png", png.size.toLong(), png)
        val foreign = sendPhotoMessage(OTHER_TENANT_CHAT_ID, "tenant-2-photo", png.size.toLong())
        assertEquals(1, foreign.size)
        assertEquals(OnboardingCopy.photoUploadUnsolicited().messages.single().text, foreign.single().text)
        assertEquals(
            listOf(TelegramButton("Ajouter des photos", callbackData = "onb:photo-upload")),
            foreign.single().buttons,
        )
        assertSameDraft(tenant1Draft, draft(20L))
        assertEquals(ackId, assertNotNull(draft(20L)).photoAckMessageId)
        assertNull(draft(90L, 2L))
        assertEquals(photoPaths, draftPhotos().map { it.path })
        assertTrue(editedMessages().isEmpty())
        verify(client, never()).editMessageText(eq(CHAT_ID), eq(ackId), any(), any(), any())
        assertNoConversationCreation()
    }

    @Test
    fun `AC6 - a deleted acknowledgement message is replaced by a new one and later photos keep updating the new message`() {
        val png = Images.png(1, 1)
        walkToPhotos()
        val first = upload("deleted-1", "photos/deleted-1.png", png)
        assertEquals(1, first.size)
        assertEquals(OnboardingCopy.photoCount(1), first.single().text)
        val firstAckId = assertNotNull(assertNotNull(draft(20L)).photoAckMessageId)
        assertEquals(lastSentMessageId, firstAckId)
        doThrow(TelegramException("Bad Request: message to edit not found"))
            .whenever(client).editMessageText(eq(CHAT_ID), eq(firstAckId), any(), any(), any())

        val second = upload("deleted-2", "photos/deleted-2.png", png)
        assertEquals(listOf(OnboardingCopy.photoCount(2)), second.map { it.text })
        assertEquals(listOf(TelegramButton("Continuer", callbackData = "onb:continue")), second.single().buttons)
        val secondAckId = assertNotNull(assertNotNull(draft(20L)).photoAckMessageId)
        assertTrue(secondAckId != firstAckId)
        assertEquals(lastSentMessageId, secondAckId)
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    firstAckId,
                    OnboardingCopy.photoCount(2),
                    listOf(TelegramButton("Continuer", callbackData = "onb:continue")),
                ),
            ),
            editedMessages(),
        )

        val third = upload("deleted-3", "photos/deleted-3.png", png)
        assertTrue(third.isEmpty())
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    secondAckId,
                    OnboardingCopy.photoCount(3),
                    listOf(TelegramButton("Continuer", callbackData = "onb:continue")),
                ),
            ),
            editedMessages(),
        )
        assertEquals(secondAckId, assertNotNull(draft(20L)).photoAckMessageId)
        assertEquals(3, draftPhotos().size)

        val recap = tap(CHAT_ID, "onb:continue")
        assertEquals(2, recap.size)
        assertTrue(recap[0].text.contains("Photos\nPhotos : 3 photos"), recap[0].text)
        assertNoConversationCreation()
    }

    @Test
    fun `AC6 - photos from another tenant chat group unlinked or outside the photo step store nothing and leave other drafts untouched`() {
        val png = Images.png(1, 1)
        stubTelegramDownload("no-draft", "photos/no-draft.png", png.size.toLong(), png)
        val noDraft = sendPhotoMessage(CHAT_ID, "no-draft", png.size.toLong())
        assertEquals(1, noDraft.size)
        assertEquals(OnboardingCopy.photoUploadUnsolicited().messages.single().text, noDraft.single().text)
        assertEquals(
            listOf(TelegramButton("Ajouter des photos", callbackData = "onb:photo-upload")),
            noDraft.single().buttons,
        )
        assertNull(draft(20L))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT_PHOTO"))
        assertEquals(0, countTable("T_LISTING_IMAGE"))
        assertEquals(0, countTable("T_PHOTO_SELECTION"))

        walkToPhotos()
        sendText(OTHER_TENANT_CHAT_ID, "/ajouter")
        val tenant1Before = assertNotNull(draft(20L))
        val tenant2Before = assertNotNull(draft(90L, 2L))

        stubTelegramDownload("other-tenant", "photos/other.png", png.size.toLong(), png)
        val otherTenant = sendPhotoMessage(OTHER_TENANT_CHAT_ID, "other-tenant", png.size.toLong())
        assertEquals(1, otherTenant.size)
        assertEquals(OnboardingCopy.photoUploadUnsolicited().messages.single().text, otherTenant.single().text)
        assertEquals(
            listOf(TelegramButton("Ajouter des photos", callbackData = "onb:photo-upload")),
            otherTenant.single().buttons,
        )
        assertEquals(tenant2Before, draft(90L, 2L))
        assertSameDraft(tenant1Before, draft(20L))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT_PHOTO"))

        stubTelegramDownload("group-photo", "photos/group.png", png.size.toLong(), png)
        val group = sendPhotoSizes(CHAT_ID, listOf(PhotoSize("group-photo", png.size.toLong())), type = "group")
        assertEquals(listOf("OK"), group.map { it.text })
        assertSameDraft(tenant1Before, draft(20L))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT_PHOTO"))

        stubTelegramDownload("unlinked", "photos/unlinked.png", png.size.toLong(), png)
        val unlinked = sendPhotoMessage(9999L, "unlinked", png.size.toLong())
        assertEquals(listOf("OK"), unlinked.map { it.text })
        assertSameDraft(tenant1Before, draft(20L))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT_PHOTO"))

        upload("valid", "photos/valid.png", png)
        assertEquals(1, draftPhotos().size)
        tap(CHAT_ID, "onb:continue")
        val atRecap = assertNotNull(draft(20L))
        stubTelegramDownload("outside", "photos/outside.png", png.size.toLong(), png)
        val outside = sendPhotoMessage(CHAT_ID, "outside", png.size.toLong())
        assertEquals(1, outside.size)
        assertEquals(OnboardingCopy.photoUploadUnsolicited().messages.single().text, outside.single().text)
        assertEquals(
            listOf(TelegramButton("Ajouter des photos", callbackData = "onb:photo-upload")),
            outside.single().buttons,
        )
        assertSameDraft(atRecap, draft(20L))
        assertEquals(1, draftPhotos().size)
        assertEquals(1, storedFiles("onboarding/drafts").size)
        assertEquals(0, countTable("T_LISTING_IMAGE"))
        assertNoConversationCreation()
    }

    @Test
    fun `AC6 - captured onboarding logs contain no file id path name storage URL bytes chat id or owner data during a photo flow`() {
        val fileId = "secret-file-id"
        val filePath = "photos/secret-path.png"
        val bytes = Images.png(1, 1)
        val pdfId = "secret-pdf-id"
        val pdfPath = "files/secret-path.pdf"
        val pdf = "%PDF-1.7".toByteArray()
        val logger = LoggerFactory.getLogger("com.wutsi.ndopify.onboarding") as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            walkToPhotos()
            stubTelegramDownload(fileId, filePath, bytes.size.toLong(), bytes)
            sendPhotoMessage(CHAT_ID, fileId, bytes.size.toLong())
            stubTelegramDownload(pdfId, pdfPath, pdf.size.toLong(), pdf)
            sendPhotoMessage(CHAT_ID, pdfId, pdf.size.toLong())
            tap(CHAT_ID, "onb:continue")
        } finally {
            logger.detachAppender(appender)
        }

        assertTrue(appender.list.isNotEmpty())
        val forbidden = listOf(
            fileId,
            filePath,
            pdfId,
            pdfPath,
            "secret-path",
            "onboarding/drafts",
            "localhost:8080/storage",
            Base64.getEncoder().encodeToString(bytes),
            bytes.joinToString(","),
            CHAT_ID.toString(),
            OWNER_EMAIL,
            OWNER_WHATSAPP,
            OWNER_WHATSAPP_E164,
            OWNER_FIRST_NAME,
            OWNER_LAST_NAME,
        )
        appender.list.forEach { event ->
            forbidden.forEach { secret ->
                assertFalse(
                    event.formattedMessage.contains(secret),
                    "log leaks '$secret': ${event.formattedMessage}",
                )
            }
        }
    }
}
