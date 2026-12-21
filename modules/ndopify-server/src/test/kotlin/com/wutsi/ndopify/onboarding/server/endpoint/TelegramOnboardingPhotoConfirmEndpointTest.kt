package com.wutsi.ndopify.onboarding.server.endpoint

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ImageStatus
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.platform.image.Images
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.springframework.test.context.jdbc.Sql
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingFlowEndpoint.sql"])
class TelegramOnboardingPhotoConfirmEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    @MockitoSpyBean
    private lateinit var listingImageService: ListingImageService

    private fun upload(fileId: String, path: String, bytes: ByteArray): List<SentMessage> {
        stubTelegramDownload(fileId, path, bytes.size.toLong(), bytes)
        return sendPhotoMessage(CHAT_ID, fileId, bytes.size.toLong())
    }

    @Test
    fun `AC5 - confirming a Location with photos attaches them as ordered PENDING_VERIFICATION images and deletes temp data`() {
        walkToPhotos()
        val png = Images.png(1, 1)
        val jpg = Images.jpeg(1, 1)
        upload("loc-1", "photos/one.png", png)
        upload("loc-2", "photos/two.jpg", jpg)
        val recap = tap(CHAT_ID, "onb:continue")
        assertTrue(recap[0].text.contains("Photos\nPhotos : 2 photos"), recap[0].text)
        assertNoConversationCreation()
        val tempPaths = draftPhotos().map { it.path }
        assertEquals(2, tempPaths.size)

        val attestationMessage = "En appuyant sur Confirmer, vous attestez :\n$ATTESTATION"
        val handoff = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = attestationMessage)

        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, 51L, attestationMessage, emptyList(), emptyList())
        assertEquals(1, handoff.size)
        assertEquals(CHAT_ID, handoff.single().chatId)
        assertEquals(
            "Mandat créé.\n" +
                "Appartement, Bastos · Location\n" +
                "Le mandat est actif, le propriétaire est enregistré et l'annonce est en brouillon " +
                "jusqu'à sa soumission pour vérification.\n" +
                "Quand vous serez sur place, envoyez /position pour relever la position GPS du bien, ou complétez-la dans Partner Central.",
            handoff.single().text,
        )
        assertFalse(handoff.single().text.contains("photo", ignoreCase = true))
        assertTrue(handoff.single().text.contains("Quand vous serez sur place, envoyez /position"))

        val mandate = mandateDao.findAll().single()
        val listing = listingDao.findAll().single()
        assertEquals(1, countTable("T_MANDATE"))
        assertEquals(1, countTable("T_LISTING"))
        assertEquals(INITIAL_PARTY_COUNT + 1, countTable("T_PARTY"))
        assertEquals(INITIAL_CUSTOMER_COUNT + 1, countTable("T_CUSTOMER"))
        assertEquals(ListingStatus.DRAFT, listing.status)
        assertEquals(ListingType.RENTAL, mandate.listingType)
        assertEquals(ListingStatus.DRAFT, listing.status)

        val images = inTenant(TENANT_ID) { listingImageDao.findByListingIdOrderById(listing.id!!) }
        assertEquals(2, images.size)
        assertEquals(listOf("image/png", "image/jpeg"), images.map { it.mimeType })
        assertTrue(
            images[0].path.matches(Regex("listings/onboarded/[0-9a-f-]{36}\\.png")),
            images[0].path,
        )
        assertTrue(
            images[1].path.matches(Regex("listings/onboarded/[0-9a-f-]{36}\\.jpg")),
            images[1].path,
        )
        images.zip(listOf(png, jpg)).forEach { (image, bytes) ->
            assertEquals(TENANT_ID, image.tenantId)
            assertEquals(listing.id, image.listingId)
            assertEquals("http://localhost:8080/storage/${image.path}", image.url)
            assertEquals(ImageStatus.PENDING_VERIFICATION, image.status)
            assertEquals(FIXED_DATE, image.createdAt)
            assertEquals(FIXED_DATE, image.modifiedAt)
            val file = File(storageDir, image.path)
            assertTrue(file.isFile, image.path)
            assertTrue(file.readBytes().contentEquals(bytes))
        }
        assertEquals(0, countTable("T_ONBOARDING_DRAFT_PHOTO"))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        tempPaths.forEach { assertFalse(File(storageDir, it).exists(), it) }
        assertEquals(2, storedFiles("listings/onboarded").size)

        awaitAsyncTasks()
        assertFalse(smtp.waitForIncomingEmail(500, 1), "no e-mail must be sent on onboarding confirmation")
        assertEquals(0, smtp.receivedMessages.size)
    }

    @Test
    fun `AC5 - confirming a sale with photos attaches them in order and keeps the unchanged sale handoff`() {
        walkToSalePhotos()
        val png = Images.png(1, 1)
        val webp = javaClass.getResourceAsStream("/files/identity/cm/passport.webp")!!.readBytes()
        upload("sale-1", "photos/sale1.png", png)
        upload("sale-2", "photos/sale2.webp", webp)
        val recap = tap(CHAT_ID, "onb:continue")
        assertTrue(recap[0].text.contains("Transaction : Vente"))
        assertTrue(recap[0].text.contains("Photos\nPhotos : 2 photos"), recap[0].text)
        val tempPaths = draftPhotos().map { it.path }
        assertEquals(2, tempPaths.size)

        val handoff = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = "Récapitulatif")

        assertEquals(1, handoff.size)
        assertEquals(
            "Mandat créé.\n" +
                "Villa, maison, Bonapriso · Vente\n" +
                "Le mandat est actif, le propriétaire est enregistré et l'annonce est en brouillon " +
                "jusqu'à sa soumission pour vérification.\n" +
                "Quand vous serez sur place, envoyez /position pour relever la position GPS du bien, ou complétez-la dans Partner Central.",
            handoff.single().text,
        )
        assertEquals(
            listOf(
                TelegramButton(
                    "Voir le mandat",
                    url = "https://npc.example/mandates/${assertNotNull(listingDao.findAll().single().mandate.id)}",
                ),
                TelegramButton("Ajouter un autre bien", callbackData = "onb:start"),
            ),
            handoff.single().buttons,
        )
        assertFalse(handoff.single().text.contains("photo", ignoreCase = true))
        assertTrue(handoff.single().text.contains("Quand vous serez sur place, envoyez /position"))

        val mandate = mandateDao.findAll().single()
        val listing = listingDao.findAll().single()
        assertEquals(ListingType.SALE, mandate.listingType)
        assertEquals(ListingStatus.DRAFT, listing.status)
        assertEquals(1, countTable("T_MANDATE"))
        assertEquals(1, countTable("T_LISTING"))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT_PHOTO"))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))

        val images = inTenant(TENANT_ID) { listingImageDao.findByListingIdOrderById(listing.id!!) }
        assertEquals(2, images.size)
        assertEquals(listOf("image/png", "image/webp"), images.map { it.mimeType })
        images.zip(listOf(png, webp)).forEach { (image, bytes) ->
            assertEquals("http://localhost:8080/storage/${image.path}", image.url)
            assertEquals(ImageStatus.PENDING_VERIFICATION, image.status)
            val file = File(storageDir, image.path)
            assertTrue(file.isFile, image.path)
            assertTrue(file.readBytes().contentEquals(bytes))
        }
        tempPaths.forEach { assertFalse(File(storageDir, it).exists(), it) }
        assertEquals(2, storedFiles("listings/onboarded").size)
    }

    @Test
    fun `AC5 - confirming with no photos creates the listing with no images`() {
        walkToRecap()

        val handoff = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = "Récapitulatif")

        assertEquals(1, handoff.size)
        val listing = listingDao.findAll().single()
        assertEquals(ListingStatus.DRAFT, listing.status)
        val images = inTenant(TENANT_ID) { listingImageDao.findByListingIdOrderById(listing.id!!) }
        assertTrue(images.isEmpty())
        assertEquals(0, countTable("T_LISTING_IMAGE"))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT_PHOTO"))
        assertTrue(storedFiles("listings/onboarded").isEmpty())
    }

    @Test
    fun `AC5 - a photo attach failure rolls back, keeps the draft and its photos, discards copies and Réessayer creates once with all photos`() {
        walkToPhotos()
        val png = Images.png(1, 1)
        val jpg = Images.jpeg(1, 1)
        upload("fail-1", "photos/fail1.png", png)
        upload("fail-2", "photos/fail2.jpg", jpg)
        tap(CHAT_ID, "onb:continue")
        val draftBefore = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RECAP, draftBefore.step)
        val tempPaths = draftPhotos().map { it.path }
        assertEquals(2, tempPaths.size)
        var fail = true
        doAnswer { invocation ->
            if (fail) {
                fail = false
                throw IllegalStateException("record failed")
            }
            invocation.callRealMethod()
        }.whenever(listingImageService).recordForOnboarded(any(), any())

        val attestationMessage = "En appuyant sur Confirmer, vous attestez :\n$ATTESTATION"
        val failed = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = attestationMessage)

        assertEquals(1, failed.size)
        assertEquals(
            "L'enregistrement a échoué. Rien n'a été créé ; vos réponses sont conservées. " +
                "Réessayez dans un instant.",
            failed.single().text,
        )
        assertEquals(
            listOf(
                TelegramButton("Réessayer", callbackData = "onb:confirm"),
                TelegramButton("Annuler", callbackData = "onb:cancel"),
            ),
            failed.single().buttons,
        )
        assertNoConversationCreation()
        assertEquals(0, countTable("T_LISTING_IMAGE"))
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))
        assertEquals(2, countTable("T_ONBOARDING_DRAFT_PHOTO"))
        assertSameDraft(draftBefore, draft(20L))
        tempPaths.forEach { assertTrue(File(storageDir, it).isFile, it) }
        assertTrue(storedFiles("listings/onboarded").isEmpty())

        val retry = tap(CHAT_ID, "onb:confirm", messageId = 52L, text = failed.single().text)

        assertEquals(1, retry.size)
        assertTrue(retry.single().text.startsWith("Mandat créé.\nAppartement, Bastos · Location"))
        val listing = listingDao.findAll().single()
        assertEquals(ListingStatus.DRAFT, listing.status)
        assertEquals(INITIAL_PARTY_COUNT + 1, countTable("T_PARTY"))
        assertEquals(INITIAL_CUSTOMER_COUNT + 1, countTable("T_CUSTOMER"))
        assertEquals(1, countTable("T_MANDATE"))
        assertEquals(1, countTable("T_LISTING"))
        val images = inTenant(TENANT_ID) { listingImageDao.findByListingIdOrderById(listing.id!!) }
        assertEquals(2, images.size)
        assertEquals(listOf("image/png", "image/jpeg"), images.map { it.mimeType })
        images.zip(listOf(png, jpg)).forEach { (image, bytes) ->
            assertEquals(ImageStatus.PENDING_VERIFICATION, image.status)
            val file = File(storageDir, image.path)
            assertTrue(file.isFile, image.path)
            assertTrue(file.readBytes().contentEquals(bytes))
        }
        assertEquals(0, countTable("T_ONBOARDING_DRAFT_PHOTO"))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        tempPaths.forEach { assertFalse(File(storageDir, it).exists(), it) }
        assertEquals(2, storedFiles("listings/onboarded").size)
        verify(listingImageService, times(2)).recordForOnboarded(any(), any())
    }
}
