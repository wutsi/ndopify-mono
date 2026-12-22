package com.wutsi.ndopify.onboarding.server.endpoint

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.platform.image.Images
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import org.junit.jupiter.api.DisplayName
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingPhotoUploadEndpoint.sql"])
class TelegramPhotoUploadErrorEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    companion object {
        private const val ETIENNE_IDENTITY =
            "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        private const val SAVE_FAILED_TEXT = "La photo n'a pas pu être enregistrée. Renvoyez la photo pour réessayer."
        private const val MORE_TEXT = "Envoyez d'autres photos, ou touchez Terminer."
    }

    @MockitoSpyBean
    private lateinit var listingImageService: ListingImageService

    private fun cancelButton() = TelegramButton("Annuler", callbackData = "onb:photo-upload-cancel")

    private fun finishButton() = TelegramButton("Terminer", callbackData = "onb:photo-upload-cancel")

    private fun addPhotosButton() = TelegramButton("Ajouter des photos", callbackData = "onb:photo-upload")

    private fun listingImages(listingId: Long, tenantId: Long = TENANT_ID) =
        inTenant(tenantId) { listingImageDao.findByListingIdOrderById(listingId) }

    @Test
    fun `AC7 - a save failure keeps the selection and returns save-failed with Annuler, and a retry saves once`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val selection = assertNotNull(photoSelection())
        var fail = true
        doAnswer { invocation ->
            if (fail) {
                fail = false
                throw IllegalStateException("storage down")
            }
            invocation.callRealMethod()
        }.whenever(listingImageService).addDraftPhotoForAgent(eq(1001L), eq(20L), anyOrNull(), any())
        val png = Images.png(1, 1)
        stubTelegramDownload("retry", "photos/retry.png", png.size.toLong(), png)

        val failed = sendPhotoMessage(CHAT_ID, "retry", png.size.toLong())

        assertEquals(1, failed.size)
        assertEquals(SAVE_FAILED_TEXT, failed.single().text)
        assertEquals(listOf(cancelButton()), failed.single().buttons)
        val stillSelected = assertNotNull(photoSelection())
        assertEquals(selection.id, stillSelected.id)
        assertEquals(1001L, stillSelected.listingId)
        assertEquals(0, stillSelected.photoAckCount)
        assertNull(stillSelected.photoAckMessageId)
        assertEquals(FIXED_DATE, stillSelected.modifiedAt)
        assertEquals(2, listingImages(1001L).size)
        assertTrue(storedFiles("listings/1001/images").isEmpty())

        val retried = sendPhotoMessage(CHAT_ID, "retry", png.size.toLong())

        assertEquals(1, retried.size)
        assertEquals(
            "Photo ajoutée à $ETIENNE_IDENTITY.\n\n3 photos sur 20 enregistrées. $MORE_TEXT",
            retried.single().text,
        )
        assertEquals(listOf(finishButton()), retried.single().buttons)
        val afterRetry = assertNotNull(photoSelection())
        assertEquals(1, afterRetry.photoAckCount)
        assertEquals(lastSentMessageId, afterRetry.photoAckMessageId)
        assertEquals(1001L, afterRetry.listingId)
        assertEquals(3, listingImages(1001L).size)
        assertEquals(1, storedFiles("listings/1001/images").size)
        verify(listingImageService, times(2)).addDraftPhotoForAgent(eq(1001L), eq(20L), anyOrNull(), any())
    }

    @Test
    fun `AC5 - a save failure after a saved photo shows Terminer and keeps the selection`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val png = Images.png(1, 1)
        stubTelegramDownload("before-fail", "photos/before-fail.png", png.size.toLong(), png)
        val seed = sendPhotoMessage(CHAT_ID, "before-fail", png.size.toLong())
        assertEquals(1, seed.size)
        doThrow(IllegalStateException("storage down"))
            .whenever(listingImageService).addDraftPhotoForAgent(eq(1001L), eq(20L), anyOrNull(), any())
        stubTelegramDownload("after-fail", "photos/after-fail.png", png.size.toLong(), png)

        val failed = sendPhotoMessage(CHAT_ID, "after-fail", png.size.toLong())

        assertEquals(1, failed.size)
        assertEquals(SAVE_FAILED_TEXT, failed.single().text)
        assertEquals(listOf(finishButton()), failed.single().buttons)
        val selection = assertNotNull(photoSelection())
        assertEquals(1, selection.photoAckCount)
        assertEquals(3, listingImages(1001L).size)
    }

    @Test
    @DisplayName(
        "AC8 - /annuler in a group or unlinked chat follows the onboarding guidance with no selection or draft changes",
    )
    fun `AC8 - annuler in a group or unlinked chat follows the onboarding guidance with no selection or draft changes`() {
        sendText(CHAT_ID, "/ajouter")
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val draftBefore = assertNotNull(draft(20L))
        val selectionBefore = assertNotNull(photoSelection())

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

        val unlinked = sendText(9999L, "/annuler")
        assertEquals(1, unlinked.size)
        assertTrue(unlinked.single().text.startsWith("Ajouter un bien est réservé aux comptes agents liés à Ndopify."))
        assertTrue(unlinked.single().buttons.isEmpty())

        assertSameDraft(draftBefore, draft(20L))
        assertEquals(selectionBefore, photoSelection())
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))
        assertEquals(1, countTable("T_PHOTO_SELECTION"))
        assertEquals(26, countTable("T_LISTING_IMAGE"))
        assertTrue(storedFiles("listings").isEmpty())
    }

    @Test
    fun `AC8 - a selected listing that left draft is not written and the selection clears`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        inTenant(TENANT_ID) {
            val listing = listingDao.findById(1001L).orElseThrow()
            listingDao.save(listing.copy(status = ListingStatus.PUBLISHED))
        }
        assertEquals(ListingStatus.PUBLISHED, listing(1001)!!.status)
        val png = Images.png(1, 1)
        stubTelegramDownload("left", "photos/left.png", png.size.toLong(), png)

        val sent = sendPhotoMessage(CHAT_ID, "left", png.size.toLong())

        assertEquals(1, sent.size)
        assertEquals(
            "L'annonce $ETIENNE_IDENTITY n'est plus en brouillon. " +
                "Aucune photo n'a été enregistrée. Envoyez /photos pour choisir un autre bien.",
            sent.single().text,
        )
        assertEquals(listOf(addPhotosButton()), sent.single().buttons)
        assertNull(photoSelection())
        assertEquals(2, listingImages(1001L).size)
        assertTrue(storedFiles("listings/1001/images").isEmpty())
        assertEquals(ListingStatus.PUBLISHED, listing(1001)!!.status)
    }
}
