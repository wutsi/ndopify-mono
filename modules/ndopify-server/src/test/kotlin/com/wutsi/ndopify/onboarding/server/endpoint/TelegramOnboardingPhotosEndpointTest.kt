package com.wutsi.ndopify.onboarding.server.endpoint

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.any
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.platform.image.Images
import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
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
        assertEquals(OnboardingCopy.photoCount(1), first.single().text)
        assertEquals(listOf(TelegramButton("Continuer", callbackData = "onb:continue")), first.single().buttons)
        assertEquals(OnboardingStep.PHOTOS, assertNotNull(draft(20L)).step)

        val second = upload("file-2", "photos/two.png", jpg)
        assertEquals(OnboardingCopy.photoCount(2), second.single().text)
        assertEquals(listOf(TelegramButton("Continuer", callbackData = "onb:continue")), second.single().buttons)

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
        assertEquals(2, draftPhotos().size)
        assertNoConversationCreation()
    }

    @Test
    fun `AC3 - a PDF oversize or invalid-pixel file is refused without storing and the 20-photo cap replies the limit copy without a 21st row`() {
        walkToPhotos()
        val png = Images.png(1, 1)
        assertEquals(OnboardingCopy.photoCount(1), upload("valid-1", "photos/valid.png", png).single().text)

        val pdf = "%PDF-1.7 not an image".toByteArray()
        val refusedPdf = upload("pdf-1", "files/dossier.pdf", pdf)
        assertEquals(OnboardingCopy.PHOTOS_INVALID, refusedPdf.single().text)
        assertEquals(listOf(TelegramButton("Passer", callbackData = "onb:skip")), refusedPdf.single().buttons)
        assertEquals(1, draftPhotos().size)

        val declaredOversize = sendPhotoMessage(
            CHAT_ID,
            "oversize-declared",
            DirectUploadService.MAX_BYTES + 1,
        )
        assertEquals(OnboardingCopy.PHOTOS_INVALID, declaredOversize.single().text)
        verify(client, never()).getFile("oversize-declared")
        assertEquals(1, draftPhotos().size)

        val pixelBomb = Images.headerOnlyPng(100_000, 100_000)
        val refusedPixels = upload("pixel-bomb", "photos/bomb.png", pixelBomb)
        assertEquals(OnboardingCopy.PHOTOS_INVALID, refusedPixels.single().text)
        assertEquals(1, draftPhotos().size)
        assertEquals(1, storedFiles("onboarding/drafts").size)

        stubTelegramDownload("bulk", "photos/bulk.png", png.size.toLong(), png)
        repeat(19) { index ->
            val sent = sendPhotoMessage(CHAT_ID, "bulk", png.size.toLong())
            if (index < 18) {
                assertEquals(OnboardingCopy.photoCount(index + 2), sent.single().text)
            } else {
                assertEquals(OnboardingCopy.PHOTOS_LIMIT, sent.single().text)
                assertEquals(
                    listOf(TelegramButton("Continuer", callbackData = "onb:continue")),
                    sent.single().buttons,
                )
            }
        }
        assertEquals(20, draftPhotos().size)
        assertEquals(20, storedFiles("onboarding/drafts").size)

        val over = sendPhotoMessage(CHAT_ID, "bulk", png.size.toLong())

        assertEquals(OnboardingCopy.PHOTOS_LIMIT, over.single().text)
        assertEquals(listOf(TelegramButton("Continuer", callbackData = "onb:continue")), over.single().buttons)
        assertEquals(20, draftPhotos().size)
        assertEquals(20, storedFiles("onboarding/drafts").size)

        val recap = tap(CHAT_ID, "onb:continue")
        assertTrue(recap[0].text.contains("Photos\nPhotos : 20 photos"), recap[0].text)
        assertNoConversationCreation()
    }

    @Test
    fun `AC4 - Modifier reopens Photos and returns the updated recap, transaction changes and other edits keep photos and both recaps show the Photos row`() {
        walkToPhotos()
        upload("p1", "photos/1.png", Images.png(1, 1))
        upload("p2", "photos/2.jpg", Images.jpeg(1, 1))

        val rentalRecap = tap(CHAT_ID, "onb:continue")
        assertTrue(rentalRecap[0].text.contains("Transaction : Location"))
        assertTrue(rentalRecap[0].text.contains("Photos\nPhotos : 2 photos"))
        assertNoConversationCreation()

        tap(CHAT_ID, "onb:modify")
        val editPhotos = tap(CHAT_ID, "onb:edit:photos")
        assertEquals(OnboardingCopy.photosCountPrompt(2).messages.single().text, editPhotos.single().text)
        assertEquals(listOf(TelegramButton("Continuer", callbackData = "onb:continue")), editPhotos.single().buttons)
        val storedEdit = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.PHOTOS, storedEdit.step)
        assertTrue(storedEdit.editing)
        assertEquals(OnboardingCopy.photoCount(3), upload("p3", "photos/3.png", Images.png(1, 1)).single().text)
        val finished = tap(CHAT_ID, "onb:continue")
        assertEquals(2, finished.size)
        assertTrue(finished[0].text.contains("Photos\nPhotos : 3 photos"), finished[0].text)
        assertFalse(finished.any { it.text == "Réponse mise à jour." })
        assertEquals(confirmationText, finished[1].text)
        val afterEdit = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RECAP, afterEdit.step)
        assertFalse(afterEdit.editing)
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
    fun `AC6 - photos from another tenant chat group unlinked or outside the photo step store nothing and leave other drafts untouched`() {
        val png = Images.png(1, 1)
        stubTelegramDownload("no-draft", "photos/no-draft.png", png.size.toLong(), png)
        val noDraft = sendPhotoMessage(CHAT_ID, "no-draft", png.size.toLong())
        assertEquals(listOf("OK"), noDraft.map { it.text })
        assertNull(draft(20L))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT_PHOTO"))

        walkToPhotos()
        sendText(OTHER_TENANT_CHAT_ID, "/ajouter")
        val tenant1Before = assertNotNull(draft(20L))
        val tenant2Before = assertNotNull(draft(90L, 2L))

        stubTelegramDownload("other-tenant", "photos/other.png", png.size.toLong(), png)
        val otherTenant = sendPhotoMessage(OTHER_TENANT_CHAT_ID, "other-tenant", png.size.toLong())
        assertTrue(otherTenant.single().text.startsWith("Étape 1 sur 8 · Transaction\nLocation ou vente ?"))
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
        assertEquals(2, outside.size)
        assertTrue(outside[0].text.startsWith("Récapitulatif\n"), outside[0].text)
        assertTrue(outside[0].text.contains("Photos\nPhotos : 1 photo"), outside[0].text)
        assertEquals(confirmationText, outside[1].text)
        assertSameDraft(atRecap, draft(20L))
        assertEquals(1, draftPhotos().size)
        assertEquals(1, storedFiles("onboarding/drafts").size)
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
