package com.wutsi.ndopify.onboarding.server.endpoint

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.config.platform.TelegramConfiguration
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.onboarding.server.conversation.ChatCapabilities
import com.wutsi.ndopify.onboarding.server.conversation.ChatMenuCommand
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingMenu
import com.wutsi.ndopify.platform.image.Images
import com.wutsi.ndopify.platform.telegram.model.TelegramBotCommand
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import org.slf4j.LoggerFactory
import org.springframework.test.context.jdbc.Sql
import java.util.Base64
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingPhotoUploadEndpoint.sql"])
class TelegramPhotoUploadIsolationEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    companion object {
        private const val TENANT2_IDENTITY =
            "Appartement, Bastos · mandat n° 900 · Client Autre · 200K FCFA / mois"
        private const val TENANT2_CHOICE = "🔑 n° 900 · 200K · Client · Bastos"
        private const val TTL_MS = 48L * 3_600_000L
        private const val MORE_TEXT = "Envoyez d'autres photos, ou touchez Terminer."
    }

    private fun finishButton() = TelegramButton("Terminer", callbackData = "onb:photo-upload-cancel")

    private fun listingImages(listingId: Long, tenantId: Long = TENANT_ID) =
        inTenant(tenantId) { listingImageDao.findByListingIdOrderById(listingId) }

    @Test
    fun `AC10 - tenant 2's chat never lists, selects, cancels or writes tenant 1's listings or selection, and forged callbacks change nothing`() {
        tap(CHAT_ID, "onb:photo-upload-listing:1001")
        val tenant1Selection = assertNotNull(photoSelection(20L, 1L))

        val tenant2Chooser = sendText(OTHER_TENANT_CHAT_ID, "/photos")

        assertEquals(1, tenant2Chooser.size)
        assertEquals(
            "Ajouter des photos\n\nChoisissez le bien :\n\n" +
                "Un seul bien en brouillon — $TENANT2_IDENTITY (1 photo / 20).",
            tenant2Chooser.single().text,
        )
        assertEquals(
            listOf(
                TENANT2_CHOICE,
                "Annuler",
            ),
            tenant2Chooser.single().buttons.map { it.text },
        )
        val chooserLabels = tenant2Chooser.single().buttons.joinToString("\n") { it.text }
        for (tenant1 in listOf("203", "208", "197", "Étienne", "Chantal", "Mireille")) {
            assertFalse(chooserLabels.contains(tenant1), "tenant 1 listing leaked: $chooserLabels")
        }
        assertEquals(tenant1Selection, photoSelection(20L, 1L))
        assertNull(photoSelection(90L, 2L))

        val forged = tap(OTHER_TENANT_CHAT_ID, "onb:photo-upload-listing:1001")
        assertTrue(forged.isEmpty())
        assertEquals(tenant1Selection, photoSelection(20L, 1L))
        assertNull(photoSelection(90L, 2L))
        assertEquals(2, listingImages(1001L, 1L).size)
        assertEquals(1, listingImages(900L, 2L).size)

        val selected = tap(OTHER_TENANT_CHAT_ID, "onb:photo-upload-listing:900")
        assertEquals(1, selected.size)
        assertEquals(
            "Ajouter des photos\n\n$TENANT2_IDENTITY (1 photo / 20).\n\n" +
                "Envoyez les photos du bien. Images uniquement, 5 Mo au plus chacune, 20 photos au plus.",
            selected.single().text,
        )
        assertEquals(1, countTableForTenant("T_PHOTO_SELECTION", 1L))
        assertEquals(1, countTableForTenant("T_PHOTO_SELECTION", 2L))
        assertEquals(2, countTable("T_PHOTO_SELECTION"))

        val png = Images.png(1, 1)
        stubTelegramDownload("tenant-2-photo", "photos/tenant-2.png", png.size.toLong(), png)
        val added = sendPhotoMessage(OTHER_TENANT_CHAT_ID, "tenant-2-photo", png.size.toLong())

        assertEquals(1, added.size)
        assertEquals(
            "Photo ajoutée à $TENANT2_IDENTITY.\n\n2 photos sur 20 enregistrées. $MORE_TEXT",
            added.single().text,
        )
        assertEquals(listOf(finishButton()), added.single().buttons)
        assertEquals(2, listingImages(900L, 2L).size)
        assertEquals(2, listingImages(1001L, 1L).size)
        assertEquals(tenant1Selection, photoSelection(20L, 1L))
        assertNotNull(photoSelection(90L, 2L))
        assertTrue(storedFiles("listings/900/images").isNotEmpty())
        assertTrue(storedFiles("listings/1001/images").isEmpty())

        val finished = sendText(OTHER_TENANT_CHAT_ID, "/annuler")
        assertEquals(1, finished.size)
        assertEquals("Photo ajoutée à $TENANT2_IDENTITY.", finished.single().text)
        assertTrue(finished.single().buttons.isEmpty())
        assertNull(photoSelection(90L, 2L))
        assertEquals(tenant1Selection, photoSelection(20L, 1L))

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
        assertEquals(tenant1Selection, photoSelection(20L, 1L))
        assertEquals(1, countTableForTenant("T_PHOTO_SELECTION", 1L))
        assertEquals(0, countTableForTenant("T_PHOTO_SELECTION", 2L))
    }

    @Test
    fun `AC10 - captured upload logs over list, add, refusal, save-failure, expiry and left-draft contain no bytes, paths, URLs, owner names, e-mails, WhatsApp, message text or chat id`() {
        val logger = LoggerFactory.getLogger("com.wutsi.ndopify") as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        val previousLevel = logger.level
        logger.level = Level.DEBUG
        logger.addAppender(appender)
        var fail = true
        doAnswer { invocation ->
            if (fail) {
                fail = false
                throw IllegalStateException("storage down")
            }
            invocation.callRealMethod()
        }.whenever(listingImageService).addDraftPhotoForAgent(eq(1001L), eq(20L), anyOrNull(), any())
        val png = Images.png(1, 1)
        val jpg = Images.jpeg(1, 1)
        val pdf = "%PDF-1.7 not an image".toByteArray()
        try {
            sendText(CHAT_ID, "/photos")
            tap(CHAT_ID, "onb:photo-upload-listing:1001")
            stubTelegramDownload("ok", "photos/ok.png", png.size.toLong(), png)
            sendPhotoMessage(CHAT_ID, "ok", png.size.toLong())
            stubTelegramDownload("pdf", "files/dossier.pdf", pdf.size.toLong(), pdf)
            sendDocumentMessage(CHAT_ID, "pdf", "dossier.pdf", pdf.size.toLong())
            stubTelegramDownload("fail", "photos/fail.jpg", jpg.size.toLong(), jpg)
            sendPhotoMessage(CHAT_ID, "fail", jpg.size.toLong())
            sendPhotoMessage(CHAT_ID, "fail", jpg.size.toLong())
            agePhotoSelection(modifiedAt = Date(FIXED_DATE.time - TTL_MS - 60_000))
            stubTelegramDownload("expired", "photos/expired.png", png.size.toLong(), png)
            sendPhotoMessage(CHAT_ID, "expired", png.size.toLong())
            tap(CHAT_ID, "onb:photo-upload-listing:1002")
            inTenant(TENANT_ID) {
                val listing = listingDao.findById(1002L).orElseThrow()
                listingDao.save(listing.copy(status = ListingStatus.PUBLISHED))
            }
            stubTelegramDownload("left", "photos/left.png", png.size.toLong(), png)
            sendPhotoMessage(CHAT_ID, "left", png.size.toLong())
        } finally {
            logger.detachAppender(appender)
            logger.level = previousLevel
        }

        assertTrue(appender.list.isNotEmpty(), "upload logs should have been captured")
        assertTrue(appender.list.any { it.formattedMessage.contains("Photo upload SAVE_FAILED") })
        assertTrue(appender.list.any { it.formattedMessage.contains("TELEGRAM_CALLBACK") })
        val secrets = listOf(
            "listings/",
            "storage/",
            "http://",
            "https://",
            "cdn.example.test",
            "Étienne",
            "Nkoulou",
            "Chantal",
            "Mbarga",
            "Mireille",
            "Ebongue",
            "Propriétaire",
            "Unique",
            "Client Autre",
            "etienne.nkoulou@exemple.test",
            "chantal.mbarga@exemple.test",
            "mireille.ebongue@exemple.test",
            "+237",
            "6 90 00 00",
            "Appartement, Bastos",
            "Villa, maison",
            "150K",
            "45M",
            "90K",
            "200K",
            "Ajouter des photos",
            "Choisissez le bien",
            "Photo ajoutée à",
            "Photo refusée",
            "La photo n'a pas pu être enregistrée",
            "n'est plus en brouillon",
            "La sélection du bien a expiré",
            "Envoyez les photos du bien",
            "Aucune photo n'a été enregistrée",
            CHAT_ID.toString(),
            OTHER_TENANT_CHAT_ID.toString(),
            Base64.getEncoder().encodeToString(png),
            png.joinToString(","),
        )
        appender.list.forEach { event ->
            val message = event.formattedMessage
            secrets.forEach { secret ->
                assertFalse(message.contains(secret), "log leaked '$secret': $message")
            }
        }
        assertEquals(28, countTable("T_LISTING_IMAGE"))
        assertTrue(storedFiles("listings/1001/images").isNotEmpty())
    }

    @Test
    fun `AC1 - the Telegram menu carries add, cancel, photos, position and mandates in order`() {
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
