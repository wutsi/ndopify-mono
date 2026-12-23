package com.wutsi.ndopify.onboarding.server.endpoint

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ImageStatus
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.server.domain.ImageKind
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.platform.image.Images
import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
import com.wutsi.ndopify.platform.telegram.TelegramException
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.telegram.model.TelegramMessageEntity
import org.junit.jupiter.api.DisplayName
import org.springframework.test.context.jdbc.Sql
import java.io.File
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingPhotoUploadEndpoint.sql"])
class TelegramPhotoUploadEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    companion object {
        private const val ETIENNE_IDENTITY =
            "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        private const val CHANTAL_IDENTITY =
            "Appartement, Bastos · mandat n° 208 · Chantal Mbarga · 175K FCFA / mois"
        private const val MIREILLE_IDENTITY =
            "Villa, maison, Bonapriso · mandat n° 197 · Mireille Ebongue · 45M FCFA"
        private const val SOLE_IDENTITY =
            "Studio, Bastos · mandat n° 210 · Propriétaire Unique · 90K FCFA / mois"
        private const val ETIENNE_CHOICE = "🔑 n° 203 · 150K · Étienne · Bastos"
        private const val CHANTAL_CHOICE = "🔑 n° 208 · 175K · Chantal · Bastos"
        private const val MIREILLE_CHOICE = "🔑 n° 197 · 45M · Mireille · Bonapriso"
        private const val SOLE_CHOICE = "🔑 n° 210 · 90K · Propriétaire · Bastos"
        private const val TTL_MS = 48L * 3_600_000L
        private const val PHOTO_PROMPT = "Envoyez les photos du bien. Images uniquement, 5 Mo au plus chacune, 20 photos au plus."
        private const val CHOOSER_PROMPT = "Choisissez le bien parmi tous vos biens en brouillon :"
        private const val NO_DRAFT_TEXT =
            "Ajouter des photos\n\n" +
                "Vous n'avez aucune annonce en brouillon pour le moment. Complétez vos annonces dans Partner Central."
        private const val UNSOLICITED_TEXT =
            "Aucune photo n'a été enregistrée. Sélectionnez d'abord un bien avec Ajouter des photos."
        private const val CANCELLED_TEXT =
            "Sélection annulée. Aucune photo n'a été modifiée. Envoyez /photos pour recommencer."
        private const val EXPIRED_TEXT =
            "La sélection du bien a expiré. Aucune photo n'a été modifiée. Envoyez /photos pour recommencer."
        private const val INVALID_TEXT = "Photo refusée : envoyez une image de 5 Mo au plus."
        private const val SAVE_FAILED_TEXT = "La photo n'a pas pu être enregistrée. Renvoyez la photo pour réessayer."
        private const val CAP_TEXT =
            "Vous avez atteint la limite de 20 photos. Pour en ajouter d'autres, complétez dans Partner Central."
        private const val MORE_TEXT = "Envoyez d'autres photos, ou touchez Terminer."
    }

    private fun cancelButton() = TelegramButton("Annuler", callbackData = "onb:photo-upload-cancel")

    private fun finishButton() = TelegramButton("Terminer", callbackData = "onb:photo-upload-cancel")

    private fun addPhotosButton() = TelegramButton("Ajouter des photos", callbackData = "onb:photo-upload")

    private fun chooserText() = "Ajouter des photos\n\n$CHOOSER_PROMPT"

    private fun listingButtons(
        label: String,
        listingId: Long,
    ) = TelegramButton(
        label,
        callbackData = "onb:photo-upload-listing:$listingId",
    )

    private fun promptText(identity: String, count: Int) =
        "Ajouter des photos\n\n$identity (${if (count <= 1) "$count photo" else "$count photos"} / 20).\n\n$PHOTO_PROMPT"

    private fun capText(identity: String, count: Int) =
        "Ajouter des photos\n\n$identity (${if (count <= 1) "$count photo" else "$count photos"} / 20).\n\n$CAP_TEXT"

    private fun ackText(identity: String, added: Int, total: Int): String {
        val batch = if (added == 1) "Photo ajoutée à $identity." else "$added photos ajoutées à $identity."
        val totalLine = when {
            total >= 20 -> "20 photos sur 20 enregistrées. $CAP_TEXT"
            total == 1 -> "1 photo sur 20 enregistrée. $MORE_TEXT"
            else -> "$total photos sur 20 enregistrées. $MORE_TEXT"
        }
        return "$batch\n\n$totalLine"
    }

    private fun refusedLine(refused: Int): String = when (refused) {
        1 -> "\n\n1 photo non enregistrée : limite de 20 photos atteinte."
        else -> "\n\n$refused photos non enregistrées : limite de 20 photos atteinte."
    }

    private fun seedListingImages(listingId: Long, count: Int) {
        for (index in 1..count) {
            jdbc.update(
                "INSERT INTO T_LISTING_IMAGE(tenant_id, listing_id, path, url, mime_type, status, kind, " +
                    "created_at, modified_at) VALUES (?, ?, ?, ?, 'image/png', 'VERIFIED', 'PHOTO', " +
                    "'2026-12-18 09:00:00', '2026-12-18 09:00:00')",
                TENANT_ID,
                listingId,
                "listings/$listingId/images/seed-$index.png",
                "https://cdn.example.test/listings/$listingId/images/seed-$index.png",
            )
        }
    }

    private fun listingImages(listingId: Long, tenantId: Long = TENANT_ID) =
        inTenant(tenantId) { listingImageDao.findByListingIdOrderById(listingId) }

    private fun upload(chatId: Long, fileId: String, path: String, bytes: ByteArray): List<SentMessage> {
        stubTelegramDownload(fileId, path, bytes.size.toLong(), bytes)
        return sendPhotoMessage(chatId, fileId, bytes.size.toLong())
    }

    private fun assertNoEmailSent() {
        awaitAsyncTasks()
        assertFalse(smtp.waitForIncomingEmail(500, 1), "no e-mail must be sent on a photo upload")
        assertEquals(0, smtp.receivedMessages.size)
    }

    @Test
    fun `AC1 - photos lists the agent's drafts and unlinked unverified and group chats get their guidance and change nothing`() {
        val sent = sendText(CHAT_ID, "/photos")

        assertEquals(1, sent.size)
        assertEquals(chooserText(), sent.single().text)
        assertEquals(
            listOf(
                TelegramButton(ETIENNE_CHOICE, callbackData = "onb:photo-upload-listing:1001"),
                TelegramButton(CHANTAL_CHOICE, callbackData = "onb:photo-upload-listing:1002"),
                TelegramButton(MIREILLE_CHOICE, callbackData = "onb:photo-upload-listing:1003"),
                cancelButton(),
            ),
            sent.single().buttons,
        )
        val chooserStart = sent.single().text.length - CHOOSER_PROMPT.length
        assertEquals(
            listOf(TelegramMessageEntity("bold", chooserStart, CHOOSER_PROMPT.length)),
            sent.single().entities,
        )

        val unlinked = sendText(9999L, "/photos")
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

        val unverified = sendText(UNVERIFIED_CHAT_ID, "/photos")
        assertEquals(1, unverified.size)
        assertEquals(
            "Votre compte agent doit être vérifié pour ajouter un bien.\n" +
                "Complétez votre vérification d'identité dans Partner Central, puis revenez dans cette conversation.",
            unverified.single().text,
        )
        assertEquals(
            listOf(TelegramButton("Vérifier mon identité", url = "https://npc.example/kyc")),
            unverified.single().buttons,
        )

        val group = sendText(CHAT_ID, "/photos", type = "group")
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

        assertEquals(0, countTable("T_PHOTO_SELECTION"))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertNull(photoSelection())
        assertEquals(26, countTable("T_LISTING_IMAGE"))
        assertTrue(storedFiles("listings").isEmpty())
        assertNoEmailSent()
    }

    @Test
    fun `AC2 - all the agent's draft listings are listed in ascending id order with identity and photo count, including similar and at-limit ones, excluding non-draft and foreign listings`() {
        val sent = sendText(CHAT_ID, "/photos")

        assertEquals(1, sent.size)
        assertEquals(chooserText(), sent.single().text)
        assertEquals(
            listOf(
                ETIENNE_CHOICE,
                CHANTAL_CHOICE,
                MIREILLE_CHOICE,
                "Annuler",
            ),
            sent.single().buttons.map { it.text },
        )
        assertEquals(
            listOf(
                "onb:photo-upload-listing:1001",
                "onb:photo-upload-listing:1002",
                "onb:photo-upload-listing:1003",
                "onb:photo-upload-cancel",
            ),
            sent.single().buttons.map { it.callbackData },
        )
        val labels = sent.single().buttons.joinToString("\n") { it.text }
        for (excluded in listOf("140K", "120K", "200K", "n° 204", "n° 209", "n° 900")) {
            assertFalse(labels.contains(excluded), "excluded listing must not be offered: $labels")
        }
        assertEquals(0, countTable("T_PHOTO_SELECTION"))
        assertEquals(26, countTable("T_LISTING_IMAGE"))
    }

    @Test
    fun `AC5 - a sole draft is offered directly and no draft gives the Partner Central fallback with the button only with a tenant URL`() {
        val sole = sendText(1002L, "/photos")
        assertEquals(1, sole.size)
        assertEquals(
            "Ajouter des photos\n\nChoisissez le bien :\n\n" +
                "Un seul bien en brouillon — $SOLE_IDENTITY (1 photo / 20).",
            sole.single().text,
        )
        val soleTitle = "Choisissez le bien :"
        val soleStart = sole.single().text.indexOf(soleTitle)
        assertEquals(
            listOf(TelegramMessageEntity("bold", soleStart, soleTitle.length)),
            sole.single().entities,
        )
        assertEquals(
            listOf(
                SOLE_CHOICE,
                "Annuler",
            ),
            sole.single().buttons.map { it.text },
        )
        assertEquals(
            listOf("onb:photo-upload-listing:1006", "onb:photo-upload-cancel"),
            sole.single().buttons.map { it.callbackData },
        )

        val emptyTenant1 = sendText(1003L, "/photos")
        assertEquals(1, emptyTenant1.size)
        assertEquals(NO_DRAFT_TEXT, emptyTenant1.single().text)
        assertEquals(
            listOf(TelegramButton("Ouvrir Partner Central", url = "https://npc.example")),
            emptyTenant1.single().buttons,
        )
        assertTrue(emptyTenant1.single().entities.isEmpty())

        val emptyTenant2 = sendText(2002L, "/photos")
        assertEquals(1, emptyTenant2.size)
        assertEquals(NO_DRAFT_TEXT, emptyTenant2.single().text)
        assertTrue(emptyTenant2.single().buttons.isEmpty())

        assertEquals(0, countTable("T_PHOTO_SELECTION"))
        assertEquals(26, countTable("T_LISTING_IMAGE"))
    }

    @Test
    @DisplayName(
        "AC4 - tapping a listing binds the selection and sends the photo request naming it; an at-cap listing gets " +
            "the cap notice with the Partner Central link; forged or foreign choices select nothing",
    )
    fun `AC4 - tapping a listing binds the selection and sends the photo request naming it, an at-cap listing gets the cap notice with the Partner Central link, and forged or foreign choices select nothing`() {
        val first = tap(CHAT_ID, "onb:photo-upload-listing:1001")

        val prompt = promptText(ETIENNE_IDENTITY, 2)
        assertEquals(1, first.size)
        assertEquals(prompt, first.single().text)
        assertEquals(
            listOf(TelegramMessageEntity("bold", prompt.length - PHOTO_PROMPT.length, PHOTO_PROMPT.length)),
            first.single().entities,
        )
        assertEquals(listOf(cancelButton()), first.single().buttons)
        val selection = assertNotNull(photoSelection())
        assertEquals(20L, selection.agentId)
        assertEquals(1001L, selection.listingId)
        assertEquals(TENANT_ID, selection.tenantId)
        assertNull(selection.photoAckMessageId)
        assertEquals(0, selection.photoAckCount)
        assertEquals(FIXED_DATE, selection.modifiedAt)
        assertEquals(26, countTable("T_LISTING_IMAGE"))

        val replaced = tap(CHAT_ID, "onb:photo-upload-listing:1002")
        assertEquals(1, replaced.size)
        assertEquals(promptText(CHANTAL_IDENTITY, 0), replaced.single().text)
        val reselected = assertNotNull(photoSelection())
        assertEquals(selection.id, reselected.id)
        assertEquals(1002L, reselected.listingId)
        assertNull(reselected.photoAckMessageId)
        assertEquals(0, reselected.photoAckCount)
        assertEquals(1, countTable("T_PHOTO_SELECTION"))

        val atCap = tap(CHAT_ID, "onb:photo-upload-listing:1003")
        assertEquals(1, atCap.size)
        assertEquals(capText(MIREILLE_IDENTITY, 20), atCap.single().text)
        assertTrue(atCap.single().entities.isEmpty())
        assertEquals(
            listOf(
                TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listings/1003/photos"),
                cancelButton(),
            ),
            atCap.single().buttons,
        )
        assertEquals(1003L, assertNotNull(photoSelection()).listingId)

        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        for (forged in listOf(
            "onb:photo-upload-listing:1004",
            "onb:photo-upload-listing:1005",
            "onb:photo-upload-listing:900",
            "onb:photo-upload-listing:999999",
            "onb:photo-upload-listing:abc",
        )) {
            val reply = tap(CHAT_ID, forged)
            assertTrue(reply.isEmpty(), "forged action $forged must send nothing")
        }
        assertEquals(1001L, assertNotNull(photoSelection()).listingId)
        assertEquals(1, countTable("T_PHOTO_SELECTION"))
        assertEquals(26, countTable("T_LISTING_IMAGE"))
        assertTrue(storedFiles("listings").isEmpty())
    }

    @Test
    fun `AC5 - sending photos attaches pending-verification rows to the chosen listing and updates one acknowledgement in place with the batch and total counts`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val listingBefore = assertNotNull(listing(1001))
        val png = Images.png(1, 1)
        val jpg = Images.jpeg(1, 1)

        val first = upload(CHAT_ID, "file-1", "photos/one.png", png)

        assertEquals(1, first.size)
        assertEquals(ackText(ETIENNE_IDENTITY, 1, 3), first.single().text)
        assertTrue(first.single().entities.isEmpty())
        assertEquals(listOf(finishButton()), first.single().buttons)
        val ackId = lastSentMessageId
        val afterFirst = assertNotNull(photoSelection())
        assertEquals(ackId, afterFirst.photoAckMessageId)
        assertEquals(1, afterFirst.photoAckCount)
        assertEquals(1001L, afterFirst.listingId)
        assertEquals(FIXED_DATE, afterFirst.modifiedAt)
        assertTrue(editedMessages().isEmpty())

        val second = upload(CHAT_ID, "file-2", "photos/two.jpg", jpg)

        assertTrue(second.isEmpty())
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    ackId,
                    ackText(ETIENNE_IDENTITY, 2, 4),
                    listOf(finishButton()),
                ),
            ),
            editedMessages(),
        )
        val afterSecond = assertNotNull(photoSelection())
        assertEquals(ackId, afterSecond.photoAckMessageId)
        assertEquals(2, afterSecond.photoAckCount)
        assertEquals(1001L, afterSecond.listingId)

        val rows = listingImages(1001L)
        assertEquals(4, rows.size)
        val addedRows = rows.drop(2)
        assertEquals(
            listOf(ImageStatus.PENDING_VERIFICATION, ImageStatus.PENDING_VERIFICATION),
            addedRows.map { it.status },
        )
        assertEquals(listOf(ImageKind.PHOTO, ImageKind.PHOTO), addedRows.map { it.kind })
        assertEquals(listOf("image/png", "image/jpeg"), addedRows.map { it.mimeType })
        assertTrue(
            addedRows[0].path.matches(Regex("listings/1001/images/[0-9a-f-]{36}\\.png")),
            addedRows[0].path,
        )
        assertTrue(
            addedRows[1].path.matches(Regex("listings/1001/images/[0-9a-f-]{36}\\.jpg")),
            addedRows[1].path,
        )
        addedRows.zip(listOf(png, jpg)).forEach { (row, bytes) ->
            assertEquals("http://localhost:8080/storage/${row.path}", row.url)
            assertEquals(TENANT_ID, row.tenantId)
            assertEquals(1001L, row.listingId)
            val file = File(storageDir, row.path)
            assertTrue(file.isFile, row.path)
            assertTrue(file.readBytes().contentEquals(bytes))
        }
        assertEquals(2, storedFiles("listings/1001/images").size)

        val listingAfter = assertNotNull(listing(1001))
        assertEquals(ListingStatus.DRAFT, listingAfter.status)
        assertEquals(listingBefore.price, listingAfter.price)
        assertEquals(listingBefore.mandate.id, listingAfter.mandate.id)
        assertEquals(listingBefore.modifiedAt, listingAfter.modifiedAt)
        assertEquals(listingBefore.version, listingAfter.version)
        assertTrue(listingImages(1002L).isEmpty())
        assertEquals(20, listingImages(1003L).size)
        assertEquals(26 + 2, countTable("T_LISTING_IMAGE"))

        assertEquals(7, countTable("T_LISTING"))
        assertEquals(7, countTable("T_MANDATE"))
        assertEquals(6, countTable("T_CUSTOMER"))
        assertEquals(14, countTable("T_PARTY"))
        assertEquals(0, countTable("T_ASSIGNMENT"))
        assertEquals(0, countTable("T_CONTRACT"))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertNoEmailSent()
    }

    @Test
    fun `AC5 - re-choosing the listing starts a new acknowledgement message`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val png = Images.png(1, 1)
        val first = upload(CHAT_ID, "batch-1", "photos/batch-1.png", png)
        assertEquals(1, first.size)
        assertEquals(ackText(ETIENNE_IDENTITY, 1, 3), first.single().text)
        val firstAckId = lastSentMessageId
        assertEquals(firstAckId, assertNotNull(photoSelection()).photoAckMessageId)

        val reselected = tap(CHAT_ID, "onb:photo-upload-listing:1001")
        assertEquals(1, reselected.size)
        assertEquals(promptText(ETIENNE_IDENTITY, 3), reselected.single().text)
        val fresh = assertNotNull(photoSelection())
        assertNull(fresh.photoAckMessageId)
        assertEquals(0, fresh.photoAckCount)

        val second = upload(CHAT_ID, "batch-2", "photos/batch-2.png", png)

        assertEquals(1, second.size)
        assertEquals(ackText(ETIENNE_IDENTITY, 1, 4), second.single().text)
        assertEquals(listOf(finishButton()), second.single().buttons)
        val secondAckId = lastSentMessageId
        assertTrue(secondAckId != firstAckId)
        assertTrue(editedMessages().isEmpty())
        val after = assertNotNull(photoSelection())
        assertEquals(secondAckId, after.photoAckMessageId)
        assertEquals(1, after.photoAckCount)
        assertEquals(4, listingImages(1001L).size)
    }

    @Test
    fun `AC6 - an invalid file keeps the selection and retries, and a listing at 20 photos acknowledges the cap with no 21st row`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val selectionBefore = assertNotNull(photoSelection())
        val pdf = "%PDF-1.7 not an image".toByteArray()
        stubTelegramDownload("pdf-1", "files/dossier.pdf", pdf.size.toLong(), pdf)

        val refusedPdf = sendDocumentMessage(CHAT_ID, "pdf-1", "dossier.pdf", pdf.size.toLong())

        assertEquals(1, refusedPdf.size)
        assertEquals(INVALID_TEXT, refusedPdf.single().text)
        assertEquals(listOf(cancelButton()), refusedPdf.single().buttons)
        assertTrue(editedMessages().isEmpty())
        val afterPdf = assertNotNull(photoSelection())
        assertEquals(selectionBefore.id, afterPdf.id)
        assertEquals(1001L, afterPdf.listingId)
        assertEquals(0, afterPdf.photoAckCount)
        assertNull(afterPdf.photoAckMessageId)
        assertEquals(2, listingImages(1001L).size)
        assertTrue(storedFiles("listings/1001/images").isEmpty())

        val oversize = sendPhotoMessage(CHAT_ID, "oversize", DirectUploadService.MAX_BYTES + 1)

        assertEquals(1, oversize.size)
        assertEquals(INVALID_TEXT, oversize.single().text)
        assertEquals(listOf(cancelButton()), oversize.single().buttons)
        verify(client, never()).getFile("oversize")
        assertEquals(2, listingImages(1001L).size)
        assertTrue(storedFiles("listings/1001/images").isEmpty())
        assertEquals(0, assertNotNull(photoSelection()).photoAckCount)

        val png = Images.png(1, 1)
        val valid = upload(CHAT_ID, "valid-1", "photos/valid.png", png)

        assertEquals(1, valid.size)
        assertEquals(ackText(ETIENNE_IDENTITY, 1, 3), valid.single().text)
        assertEquals(1, assertNotNull(photoSelection()).photoAckCount)
        assertEquals(3, listingImages(1001L).size)
        assertEquals(1, storedFiles("listings/1001/images").size)

        val atCap = tap(CHAT_ID, "onb:photo-upload-listing:1003")
        assertEquals(1, atCap.size)
        assertEquals(capText(MIREILLE_IDENTITY, 20), atCap.single().text)
        assertEquals(
            listOf(
                TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listings/1003/photos"),
                cancelButton(),
            ),
            atCap.single().buttons,
        )
        assertEquals(1003L, assertNotNull(photoSelection()).listingId)

        val overCap = upload(CHAT_ID, "over-cap", "photos/over-cap.png", png)

        assertEquals(1, overCap.size)
        assertEquals(capText(MIREILLE_IDENTITY, 20) + refusedLine(1), overCap.single().text)
        val overCapId = lastSentMessageId
        assertEquals(
            listOf(
                TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listings/1003/photos"),
                cancelButton(),
            ),
            overCap.single().buttons,
        )
        assertTrue(editedMessages().isEmpty())
        assertEquals(20, listingImages(1003L).size)
        assertEquals(3, listingImages(1001L).size)
        assertTrue(storedFiles("listings/1003/images").isEmpty())
        val stillSelected = assertNotNull(photoSelection())
        assertEquals(1003L, stillSelected.listingId)
        assertEquals(0, stillSelected.photoAckCount)
        assertEquals(overCapId, stillSelected.photoAckMessageId)
        assertEquals(1, stillSelected.photoRefusedCount)
        assertNoEmailSent()
    }

    @Test
    fun `AC1 - a photo past the cap edits the batch acknowledgement in place with one refused line and posts nothing`() {
        seedListingImages(1001L, 17)
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val png = Images.png(1, 1)
        val accepted = upload(CHAT_ID, "accepted-20", "photos/accepted-20.png", png)
        assertEquals(1, accepted.size)
        assertEquals(ackText(ETIENNE_IDENTITY, 1, 20), accepted.single().text)
        val ackId = lastSentMessageId
        assertEquals(20, listingImages(1001L).size)

        val refused = upload(CHAT_ID, "refused-1", "photos/refused-1.png", png)

        assertTrue(refused.isEmpty())
        val buttons = listOf(
            TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listings/1001/photos"),
            finishButton(),
        )
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    ackId,
                    ackText(ETIENNE_IDENTITY, 1, 20) + refusedLine(1),
                    buttons,
                ),
            ),
            editedMessages(),
        )
        assertEquals(20, listingImages(1001L).size)
        val selection = assertNotNull(photoSelection())
        assertEquals(ackId, selection.photoAckMessageId)
        assertEquals(1, selection.photoAckCount)
        assertEquals(1, selection.photoRefusedCount)
        assertNoEmailSent()
    }

    @Test
    fun `AC2 - further photos past the cap update the same message with the running count and never a second line`() {
        seedListingImages(1001L, 17)
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val png = Images.png(1, 1)
        val accepted = upload(CHAT_ID, "accepted-20", "photos/accepted-20.png", png)
        assertEquals(1, accepted.size)
        val ackId = lastSentMessageId
        assertEquals(20, listingImages(1001L).size)
        val buttons = listOf(
            TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listings/1001/photos"),
            finishButton(),
        )

        val first = upload(CHAT_ID, "refused-1", "photos/refused-1.png", png)
        assertTrue(first.isEmpty())
        assertEquals(ackId, editedMessages().single().messageId)
        assertEquals(ackText(ETIENNE_IDENTITY, 1, 20) + refusedLine(1), editedMessages().single().text)

        val second = upload(CHAT_ID, "refused-2", "photos/refused-2.png", png)
        assertTrue(second.isEmpty())
        assertEquals(ackId, editedMessages().single().messageId)
        assertEquals(ackText(ETIENNE_IDENTITY, 1, 20) + refusedLine(2), editedMessages().single().text)

        val third = upload(CHAT_ID, "refused-3", "photos/refused-3.png", png)
        assertTrue(third.isEmpty())
        assertEquals(ackId, editedMessages().single().messageId)
        val last = editedMessages().single().text
        assertEquals(ackText(ETIENNE_IDENTITY, 1, 20) + refusedLine(3), last)
        assertTrue(last.endsWith("3 photos non enregistrées : limite de 20 photos atteinte."))
        assertEquals(1, Regex("photos non enregistrées").findAll(last).count())
        assertEquals(buttons, editedMessages().single().buttons)
        val selection = assertNotNull(photoSelection())
        assertEquals(ackId, selection.photoAckMessageId)
        assertEquals(1, selection.photoAckCount)
        assertEquals(3, selection.photoRefusedCount)
        assertEquals(20, listingImages(1001L).size)
    }

    @Test
    fun `AC3 - a listing chosen at the cap gets one message for its refused photos, then edits it`() {
        val png = Images.png(1, 1)
        tap(CHAT_ID, "onb:photo-upload-listing:1003")
        val buttons = listOf(
            TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listings/1003/photos"),
            cancelButton(),
        )

        val first = upload(CHAT_ID, "cap-refused-1", "photos/cap-refused-1.png", png)

        assertEquals(1, first.size)
        assertEquals(capText(MIREILLE_IDENTITY, 20) + refusedLine(1), first.single().text)
        assertEquals(buttons, first.single().buttons)
        val ackId = lastSentMessageId
        val afterFirst = assertNotNull(photoSelection())
        assertEquals(ackId, afterFirst.photoAckMessageId)
        assertEquals(1, afterFirst.photoRefusedCount)
        assertTrue(editedMessages().isEmpty())

        val second = upload(CHAT_ID, "cap-refused-2", "photos/cap-refused-2.png", png)

        assertTrue(second.isEmpty())
        assertEquals(
            listOf(EditedMessage(CHAT_ID, ackId, capText(MIREILLE_IDENTITY, 20) + refusedLine(2), buttons)),
            editedMessages(),
        )
        val afterSecond = assertNotNull(photoSelection())
        assertEquals(ackId, afterSecond.photoAckMessageId)
        assertEquals(2, afterSecond.photoRefusedCount)
        assertEquals(0, afterSecond.photoAckCount)
        assertEquals(20, listingImages(1003L).size)
        assertNoEmailSent()
    }

    @Test
    fun `AC4 - a refused photo whose acknowledgement cannot be edited posts it anew and the next one edits the new message`() {
        val png = Images.png(1, 1)
        tap(CHAT_ID, "onb:photo-upload-listing:1003")
        val buttons = listOf(
            TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listings/1003/photos"),
            cancelButton(),
        )
        val first = upload(CHAT_ID, "cap-refused-1", "photos/cap-refused-1.png", png)
        assertEquals(1, first.size)
        assertEquals(capText(MIREILLE_IDENTITY, 20) + refusedLine(1), first.single().text)
        val firstAckId = assertNotNull(assertNotNull(photoSelection()).photoAckMessageId)
        assertEquals(lastSentMessageId, firstAckId)
        doThrow(TelegramException("Bad Request: message to edit not found"))
            .whenever(client).editMessageText(eq(CHAT_ID), eq(firstAckId), any(), any(), any())

        val second = upload(CHAT_ID, "cap-refused-2", "photos/cap-refused-2.png", png)

        assertEquals(1, second.size)
        assertEquals(capText(MIREILLE_IDENTITY, 20) + refusedLine(2), second.single().text)
        assertEquals(buttons, second.single().buttons)
        val secondAckId = assertNotNull(assertNotNull(photoSelection()).photoAckMessageId)
        assertTrue(secondAckId != firstAckId)
        assertEquals(lastSentMessageId, secondAckId)
        assertEquals(
            listOf(EditedMessage(CHAT_ID, firstAckId, capText(MIREILLE_IDENTITY, 20) + refusedLine(2), buttons)),
            editedMessages(),
        )

        val third = upload(CHAT_ID, "cap-refused-3", "photos/cap-refused-3.png", png)

        assertTrue(third.isEmpty())
        assertEquals(
            listOf(EditedMessage(CHAT_ID, secondAckId, capText(MIREILLE_IDENTITY, 20) + refusedLine(3), buttons)),
            editedMessages(),
        )
        val selection = assertNotNull(photoSelection())
        assertEquals(secondAckId, selection.photoAckMessageId)
        assertEquals(3, selection.photoRefusedCount)
    }

    @Test
    fun `AC5 - re-choosing the listing restarts the refused count on a new acknowledgement`() {
        val png = Images.png(1, 1)
        tap(CHAT_ID, "onb:photo-upload-listing:1003")
        val first = upload(CHAT_ID, "cap-refused-1", "photos/cap-refused-1.png", png)
        assertEquals(1, first.size)
        val firstAckId = lastSentMessageId
        val second = upload(CHAT_ID, "cap-refused-2", "photos/cap-refused-2.png", png)
        assertTrue(second.isEmpty())
        assertEquals(firstAckId, editedMessages().single().messageId)
        assertEquals(2, assertNotNull(photoSelection()).photoRefusedCount)

        val reselected = tap(CHAT_ID, "onb:photo-upload-listing:1003")
        assertEquals(1, reselected.size)
        assertEquals(capText(MIREILLE_IDENTITY, 20), reselected.single().text)
        val fresh = assertNotNull(photoSelection())
        assertNull(fresh.photoAckMessageId)
        assertEquals(0, fresh.photoRefusedCount)

        val third = upload(CHAT_ID, "cap-refused-3", "photos/cap-refused-3.png", png)

        assertEquals(1, third.size)
        assertEquals(capText(MIREILLE_IDENTITY, 20) + refusedLine(1), third.single().text)
        val newAckId = lastSentMessageId
        assertTrue(newAckId != firstAckId)
        assertTrue(editedMessages().isEmpty())
        val after = assertNotNull(photoSelection())
        assertEquals(newAckId, after.photoAckMessageId)
        assertEquals(1, after.photoRefusedCount)
    }

    @Test
    fun `AC1 - the acknowledgement after a saved photo shows Terminer and the new line`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val png = Images.png(1, 1)

        val added = upload(CHAT_ID, "term-1", "photos/term-1.png", png)

        assertEquals(1, added.size)
        assertEquals(ackText(ETIENNE_IDENTITY, 1, 3), added.single().text)
        assertTrue(added.single().text.endsWith("Envoyez d'autres photos, ou touchez Terminer."))
        assertEquals(listOf(finishButton()), added.single().buttons)
    }

    @Test
    fun `AC2 - tapping Terminer after a saved photo ends the selection and replies with the photo count and Partner Central link`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val png = Images.png(1, 1)
        upload(CHAT_ID, "term-photo", "photos/term-photo.png", png)

        val finished = tap(CHAT_ID, "onb:photo-upload-cancel")

        assertEquals(1, finished.size)
        assertEquals("Photo ajoutée à $ETIENNE_IDENTITY.", finished.single().text)
        assertEquals(
            listOf(TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listings/1001/photos")),
            finished.single().buttons,
        )
        assertNull(photoSelection())
        assertEquals(3, listingImages(1001L).size)
        assertEquals(1, storedFiles("listings/1001/images").size)
        assertNoEmailSent()
    }

    @Test
    fun `AC3 - annuler and an earlier annuler action after a saved photo finish the same way`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val png = Images.png(1, 1)
        upload(CHAT_ID, "command-photo", "photos/command-photo.png", png)

        val fromCommand = sendText(CHAT_ID, "/annuler")

        assertEquals(1, fromCommand.size)
        assertEquals("Photo ajoutée à $ETIENNE_IDENTITY.", fromCommand.single().text)
        assertEquals(
            listOf(TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listings/1001/photos")),
            fromCommand.single().buttons,
        )
        assertNull(photoSelection())

        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        upload(CHAT_ID, "button-photo", "photos/button-photo.png", png)
        val fromButton = tap(CHAT_ID, "onb:photo-upload-cancel")
        assertEquals("Photo ajoutée à $ETIENNE_IDENTITY.", fromButton.single().text)
        assertEquals(
            listOf(TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listings/1001/photos")),
            fromButton.single().buttons,
        )
        assertNull(photoSelection())
        assertEquals(4, listingImages(1001L).size)
    }

    @Test
    fun `AC4 - without a saved photo the chooser prompt and limit notice keep Annuler and cancel with today's reply`() {
        val chooser = sendText(CHAT_ID, "/photos")
        assertEquals(cancelButton(), chooser.single().buttons.last())
        val chooserCancelled = tap(CHAT_ID, "onb:photo-upload-cancel")
        assertEquals(CANCELLED_TEXT, chooserCancelled.single().text)
        assertEquals(listOf(addPhotosButton()), chooserCancelled.single().buttons)
        assertNull(photoSelection())

        val prompt = tap(CHAT_ID, "onb:photo-upload-listing:1001")
        assertEquals(listOf(cancelButton()), prompt.single().buttons)
        val promptCancelled = sendText(CHAT_ID, "/annuler")
        assertEquals(CANCELLED_TEXT, promptCancelled.single().text)
        assertNull(photoSelection())

        val atCap = tap(CHAT_ID, "onb:photo-upload-listing:1003")
        assertEquals(cancelButton(), atCap.single().buttons.last())
        val capCancelled = tap(CHAT_ID, "onb:photo-upload-cancel")
        assertEquals(CANCELLED_TEXT, capCancelled.single().text)
        assertNull(photoSelection())
    }

    @Test
    fun `AC5 - an invalid file after a saved photo shows Terminer and keeps the selection`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val png = Images.png(1, 1)
        upload(CHAT_ID, "saved-before-pdf", "photos/saved-before-pdf.png", png)
        val pdf = "%PDF-1.7 not an image".toByteArray()
        stubTelegramDownload("pdf-after", "files/dossier-after.pdf", pdf.size.toLong(), pdf)

        val refused = sendDocumentMessage(CHAT_ID, "pdf-after", "dossier-after.pdf", pdf.size.toLong())

        assertEquals(1, refused.size)
        assertEquals(INVALID_TEXT, refused.single().text)
        assertEquals(listOf(finishButton()), refused.single().buttons)
        val selection = assertNotNull(photoSelection())
        assertEquals(1, selection.photoAckCount)
        assertEquals(3, listingImages(1001L).size)
    }

    @Test
    fun `AC6 - a photo sent after finishing is not saved and gets the unsolicited guidance`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val png = Images.png(1, 1)
        upload(CHAT_ID, "finish-photo", "photos/finish-photo.png", png)
        tap(CHAT_ID, "onb:photo-upload-cancel")
        assertNull(photoSelection())

        val stray = upload(CHAT_ID, "after-finish", "photos/after-finish.png", png)

        assertEquals(1, stray.size)
        assertEquals(UNSOLICITED_TEXT, stray.single().text)
        assertEquals(listOf(addPhotosButton()), stray.single().buttons)
        assertEquals(3, listingImages(1001L).size)
        assertEquals(1, storedFiles("listings/1001/images").size)
    }

    @Test
    fun `AC7 - a photo with no selection and not at the onboarding photo step returns the unsolicited guidance and stores nothing, while an onboarding photo step keeps its photos`() {
        val png = Images.png(1, 1)
        stubTelegramDownload("stray", "photos/stray.png", png.size.toLong(), png)

        val stray = sendPhotoMessage(CHAT_ID, "stray", png.size.toLong())

        assertEquals(1, stray.size)
        assertEquals(UNSOLICITED_TEXT, stray.single().text)
        assertTrue(stray.single().entities.isEmpty())
        assertEquals(listOf(addPhotosButton()), stray.single().buttons)
        assertEquals(0, countTable("T_PHOTO_SELECTION"))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertEquals(26, countTable("T_LISTING_IMAGE"))
        assertTrue(storedFiles("listings").isEmpty())

        val chooser = tap(CHAT_ID, "onb:photo-upload")
        assertEquals(1, chooser.size)
        assertEquals(chooserText(), chooser.single().text)
        assertEquals(
            listOf(
                listingButtons(ETIENNE_CHOICE, 1001L),
                listingButtons(CHANTAL_CHOICE, 1002L),
                listingButtons(MIREILLE_CHOICE, 1003L),
                cancelButton(),
            ),
            chooser.single().buttons,
        )
        val chooserStart = chooser.single().text.length - CHOOSER_PROMPT.length
        assertEquals(
            listOf(TelegramMessageEntity("bold", chooserStart, CHOOSER_PROMPT.length)),
            chooser.single().entities,
        )
        assertNull(photoSelection())
        assertEquals(0, countTable("T_PHOTO_SELECTION"))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertEquals(26, countTable("T_LISTING_IMAGE"))
        assertTrue(storedFiles("listings").isEmpty())

        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        assertEquals(1001L, assertNotNull(photoSelection()).listingId)
        walkToPhotos()
        val draftAtPhotoStep = assertNotNull(draft(20L))

        val kept = upload(CHAT_ID, "onboarding-photo", "photos/onboarding.png", png)

        assertEquals(1, kept.size)
        assertEquals(OnboardingCopy.photoCount(1), kept.single().text)
        assertEquals(
            listOf(TelegramButton("Continuer", callbackData = "onb:continue")),
            kept.single().buttons,
        )
        assertEquals(1, draftPhotos().size)
        assertEquals(1, storedFiles("onboarding/drafts").size)
        assertEquals(2, listingImages(1001L).size)
        assertTrue(storedFiles("listings/1001/images").isEmpty())
        assertEquals(26, countTable("T_LISTING_IMAGE"))
        val draftAfter = assertNotNull(draft(20L))
        assertNotNull(draftAfter.photoAckMessageId)
        assertEquals(draftAtPhotoStep.id, draftAfter.id)
        assertEquals(1001L, assertNotNull(photoSelection()).listingId)
        assertNoEmailSent()
    }

    @Test
    @DisplayName(
        "AC8 - annuler, Annuler and the expiry window clear the selection without touching the listing; a listing " +
            "that left draft is refused with the left-draft copy",
    )
    fun `AC8 - annuler, Annuler and the expiry window clear the selection without touching the listing, and a listing that left draft is refused with the left-draft copy`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val commandCancelled = sendText(CHAT_ID, "/annuler")
        assertEquals(1, commandCancelled.size)
        assertEquals(CANCELLED_TEXT, commandCancelled.single().text)
        assertEquals(listOf(addPhotosButton()), commandCancelled.single().buttons)
        assertNull(photoSelection())
        assertEquals(2, listingImages(1001L).size)

        tap(CHAT_ID, "onb:photo-upload-listing:1002")
        val buttonCancelled = tap(CHAT_ID, "onb:photo-upload-cancel")
        assertEquals(1, buttonCancelled.size)
        assertEquals(CANCELLED_TEXT, buttonCancelled.single().text)
        assertEquals(listOf(addPhotosButton()), buttonCancelled.single().buttons)
        assertNull(photoSelection())

        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        agePhotoSelection(modifiedAt = Date(FIXED_DATE.time - TTL_MS - 60_000))
        val expired = sendText(CHAT_ID, "/photos")
        assertEquals(1, expired.size)
        assertEquals(EXPIRED_TEXT, expired.single().text)
        assertEquals(listOf(addPhotosButton()), expired.single().buttons)
        assertNull(photoSelection())

        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        agePhotoSelection(modifiedAt = Date(FIXED_DATE.time - TTL_MS))
        val png = Images.png(1, 1)
        val within = upload(CHAT_ID, "within", "photos/within.png", png)
        assertEquals(1, within.size)
        assertEquals(ackText(ETIENNE_IDENTITY, 1, 3), within.single().text)
        assertEquals(1, assertNotNull(photoSelection()).photoAckCount)
        assertEquals(3, listingImages(1001L).size)
        assertEquals(1, storedFiles("listings/1001/images").size)

        tap(CHAT_ID, "onb:photo-upload-listing:1002")
        inTenant(TENANT_ID) {
            val listing = listingDao.findById(1002L).orElseThrow()
            listingDao.save(listing.copy(status = ListingStatus.PUBLISHED))
        }
        assertEquals(ListingStatus.PUBLISHED, listing(1002)!!.status)
        val leftDraft = upload(CHAT_ID, "left-draft", "photos/left-draft.png", png)
        assertEquals(1, leftDraft.size)
        assertEquals(
            "L'annonce $CHANTAL_IDENTITY n'est plus en brouillon. " +
                "Aucune photo n'a été enregistrée. Envoyez /photos pour choisir un autre bien.",
            leftDraft.single().text,
        )
        assertEquals(listOf(addPhotosButton()), leftDraft.single().buttons)
        assertNull(photoSelection())
        assertEquals(0, listingImages(1002L).size)
        assertTrue(storedFiles("listings/1002/images").isEmpty())

        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val group = sendText(CHAT_ID, "/annuler", type = "group")
        assertEquals(1, group.size)
        assertEquals(
            "Ajouter un bien se fait en conversation privée avec le bot. " +
                "Ouvrez une discussion privée pour continuer.",
            group.single().text,
        )
        val unlinked = sendText(9999L, "/annuler")
        assertEquals(1, unlinked.size)
        assertTrue(unlinked.single().text.startsWith("Ajouter un bien est réservé aux comptes agents liés à Ndopify."))
        assertNotNull(photoSelection())
        assertNoEmailSent()
    }

    @Test
    fun `AC6 - done after a saved photo finishes the selection like Terminer and keeps the photos`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val png = Images.png(1, 1)
        upload(CHAT_ID, "done-photo", "photos/done-photo.png", png)

        val done = sendText(CHAT_ID, "/done")

        assertEquals(1, done.size)
        assertEquals("Photo ajoutée à $ETIENNE_IDENTITY.", done.single().text)
        assertEquals(
            listOf(TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listings/1001/photos")),
            done.single().buttons,
        )
        assertNull(photoSelection())
        assertEquals(3, listingImages(1001L).size)
        assertEquals(1, storedFiles("listings/1001/images").size)
        assertNoEmailSent()
    }

    @Test
    fun `AC3 and AC6 - cancel after a saved photo finishes like annuler and keeps the photos`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val png = Images.png(1, 1)
        upload(CHAT_ID, "cancel-saved-photo", "photos/cancel-saved-photo.png", png)

        val cancelled = sendText(CHAT_ID, "/cancel")

        assertEquals(1, cancelled.size)
        assertEquals("Photo ajoutée à $ETIENNE_IDENTITY.", cancelled.single().text)
        assertEquals(
            listOf(TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listings/1001/photos")),
            cancelled.single().buttons,
        )
        assertNull(photoSelection())
        assertEquals(3, listingImages(1001L).size)
        assertEquals(1, storedFiles("listings/1001/images").size)
        assertNoEmailSent()
    }

    @Test
    fun `AC10 - done with no saved photo keeps the selection and returns the photo guidance`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")

        val done = sendText(CHAT_ID, "/done")

        assertEquals(1, done.size)
        assertEquals(
            "Aucune photo à terminer. Envoyez une photo du bien, ou /cancel pour annuler la sélection.",
            done.single().text,
        )
        assertTrue(done.single().buttons.isEmpty())
        val selection = assertNotNull(photoSelection())
        assertEquals(1001L, selection.listingId)
        assertEquals(0, selection.photoAckCount)
        assertNull(selection.photoAckMessageId)
        assertEquals(2, listingImages(1001L).size)
        assertTrue(storedFiles("listings/1001/images").isEmpty())
        assertNoEmailSent()
    }

    @Test
    fun `AC3 - cancel with no saved photo clears the selection with today's reply`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")

        val cancelled = sendText(CHAT_ID, "/cancel")

        assertEquals(1, cancelled.size)
        assertEquals(CANCELLED_TEXT, cancelled.single().text)
        assertEquals(listOf(addPhotosButton()), cancelled.single().buttons)
        assertNull(photoSelection())
        assertEquals(2, listingImages(1001L).size)
    }

    @Test
    fun `AC1 - drafts whose mandate was cancelled or closed are left out of the photo chooser`() {
        jdbc.update("UPDATE T_MANDATE SET status = ? WHERE id = ?", "CANCELLED", 208L)
        jdbc.update("UPDATE T_MANDATE SET status = ? WHERE id = ?", "CLOSED", 197L)

        val sent = sendText(CHAT_ID, "/photos")

        assertEquals(1, sent.size)
        assertEquals(
            listOf("onb:photo-upload-listing:1001", "onb:photo-upload-cancel"),
            sent.single().buttons.map { it.callbackData },
        )
        assertEquals(0, countTable("T_PHOTO_SELECTION"))
        assertEquals(26, countTable("T_LISTING_IMAGE"))
    }

    @Test
    fun `AC2 - all drafts whose mandate ended leave the photo chooser with the no-draft fallback`() {
        jdbc.update("UPDATE T_MANDATE SET status = ? WHERE id = ?", "CANCELLED", 203L)
        jdbc.update("UPDATE T_MANDATE SET status = ? WHERE id = ?", "CLOSED", 208L)
        jdbc.update("UPDATE T_MANDATE SET status = ? WHERE id = ?", "CANCELLED", 197L)

        val sent = sendText(CHAT_ID, "/photos")

        assertEquals(1, sent.size)
        assertEquals(NO_DRAFT_TEXT, sent.single().text)
        assertEquals(
            listOf(TelegramButton("Ouvrir Partner Central", url = "https://npc.example")),
            sent.single().buttons,
        )
        assertEquals(0, countTable("T_PHOTO_SELECTION"))
    }

    @Test
    fun `AC3 - tapping a listing whose mandate ended sends nothing and creates no selection`() {
        jdbc.update("UPDATE T_MANDATE SET status = ? WHERE id = ?", "CANCELLED", 203L)

        val reply = tap(CHAT_ID, "onb:photo-upload-listing:1001")

        assertTrue(reply.isEmpty())
        assertNull(photoSelection())
        assertEquals(0, countTable("T_PHOTO_SELECTION"))
        assertEquals(26, countTable("T_LISTING_IMAGE"))
    }

    @Test
    fun `AC4 - a photo sent after the mandate ended is refused with the reason and stores nothing`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        jdbc.update("UPDATE T_MANDATE SET status = ? WHERE id = ?", "CANCELLED", 203L)
        val png = Images.png(1, 1)

        val sent = upload(CHAT_ID, "ended-photo", "photos/ended.png", png)

        assertEquals(1, sent.size)
        assertEquals(
            "Le mandat du bien $ETIENNE_IDENTITY est terminé. Cette photo n'a pas été enregistrée. " +
                "Envoyez /photos pour choisir un autre bien.",
            sent.single().text,
        )
        assertEquals(listOf(addPhotosButton()), sent.single().buttons)
        assertNull(photoSelection())
        assertEquals(26, countTable("T_LISTING_IMAGE"))
        assertTrue(storedFiles("listings/1001/images").isEmpty())
    }
}
