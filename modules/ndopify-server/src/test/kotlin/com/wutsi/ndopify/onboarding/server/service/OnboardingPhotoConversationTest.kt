package com.wutsi.ndopify.onboarding.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.onboarding.server.conversation.ChatButton
import com.wutsi.ndopify.onboarding.server.conversation.ChatMessage
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.onboarding.server.conversation.IncomingPhoto
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingEdit
import com.wutsi.ndopify.onboarding.server.conversation.PhotoAcknowledgement
import com.wutsi.ndopify.onboarding.server.conversation.PhotoReply
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPolicy
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.image.Images
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.dto.LocationType
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.mockito.Mockito.verifyNoInteractions
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OnboardingPhotoConversationTest {
    private val tenant = TenantEntity(
        id = TENANT_ID,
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
    private val formatter = TenantFormatter(tenant)
    private val clock: Clock = Clock.fixed(Instant.parse("2026-12-18T10:00:00Z"), ZoneOffset.UTC)
    private val now = Date(clock.millis())

    private val yaounde = LocationEntity(
        id = YAOUNDE_ID,
        type = LocationType.CITY,
        name = "Yaoundé",
        asciiName = "Yaounde",
        country = "CM",
    )
    private val douala = LocationEntity(
        id = DOUALA_ID,
        type = LocationType.CITY,
        name = "Douala",
        asciiName = "Douala",
        country = "CM",
    )
    private val bastos = LocationEntity(
        id = BASTOS_ID,
        parentId = YAOUNDE_ID,
        type = LocationType.NEIGHBORHOOD,
        name = "Bastos",
        asciiName = "Bastos",
        country = "CM",
    )
    private val bonapriso = LocationEntity(
        id = BONAPRISO_ID,
        parentId = DOUALA_ID,
        type = LocationType.NEIGHBORHOOD,
        name = "Bonapriso",
        asciiName = "Bonapriso",
        country = "CM",
    )
    private val locations = listOf(yaounde, douala, bastos, bonapriso)

    private val verifiedAgent = AgentEntity(
        id = AGENT_ID,
        party = PartyEntity(
            id = 70L,
            firstName = "Aïcha",
            lastName = "T.",
            email = "aicha@example.test",
            kycStatus = KycStatus.VERIFIED,
        ),
        cityId = YAOUNDE_ID,
        neighborhoodIds = listOf(BASTOS_ID),
    )

    private val draftDao = mock<OnboardingDraftRepository>()
    private val agentService = mock<AgentService>()
    private val tenantService = mock<TenantService>()
    private val locationService = mock<LocationService>()
    private val creationService = mock<OnboardingCreationService>()
    private val photoService = mock<OnboardingPhotoService>()
    private val discardService = mock<OnboardingDraftDiscardService>()
    private val service = OnboardingConversationService(
        draftDao,
        agentService,
        tenantService,
        locationService,
        creationService,
        photoService,
        discardService,
        OnboardingDraftPolicy(48),
        clock,
    )

    private val drafts = mutableMapOf<Long, OnboardingDraftEntity>()
    private var nextId = 1L
    private var saveCount = 0
    private var photoCount = 0

    @BeforeTest
    fun setUp() {
        TenantContext.set(TENANT_ID)
        drafts.clear()
        nextId = 1L
        saveCount = 0
        photoCount = 0
        doReturn(tenant).whenever(tenantService).findById(TENANT_ID)
        doReturn(verifiedAgent).whenever(agentService).findWithNeighborhoodsById(AGENT_ID)
        doAnswer { invocation ->
            val entity = invocation.getArgument<OnboardingDraftEntity>(0)
            saveCount++
            val saved = if (entity.id == null) entity.copy(id = nextId++) else entity
            drafts[saved.agentId] = saved
            saved
        }.whenever(draftDao).save(any())
        doAnswer { invocation -> drafts[invocation.getArgument<Long>(0)] }.whenever(draftDao).findByAgentId(any())
        doAnswer { invocation ->
            val id = invocation.getArgument<Long>(0)
            drafts.entries.removeIf { it.value.id == id }
            photoCount = 0
            Unit
        }.whenever(draftDao).deleteById(any())
        doAnswer { invocation ->
            photoCount = 0
            Unit
        }.whenever(discardService).discard(any())
        doAnswer { photoCount }.whenever(photoService).count(any())
        doAnswer { invocation ->
            val id = invocation.getArgument<Long>(0)
            locations.firstOrNull { it.id == id }
        }.whenever(locationService).findByIdOrNull(any())
    }

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
    }

    @Test
    fun `AC1 - owner whatsapp leads to the photo step with Passer and eight-step labels`() {
        for (listingType in listOf(ListingType.RENTAL, ListingType.SALE)) {
            storeDraft(OnboardingStep.OWNER_WHATSAPP, listingType)

            val reply = service.onText(AGENT_ID, "+237 6 90 00 00 42")

            assertEquals(OnboardingCopy.photosPrompt(), reply)
            val message = reply!!.messages.single()
            assertEquals(
                "Étape 7 sur 8 · Photos (optionnel)\n" +
                    "Envoyez les photos du bien. Images uniquement, 5 Mo au plus chacune, 20 photos au plus.",
                message.text,
            )
            assertEquals(listOf(ChatButton("Passer", action = OnboardingActions.SKIP)), message.buttons)
            val draft = drafts[AGENT_ID]!!
            assertEquals(OnboardingStep.PHOTOS, draft.step)
            assertEquals("+237690000042", draft.ownerWhatsapp)
            assertEquals(now, draft.modifiedAt)
            verify(photoService, never()).accept(any(), any())
            verifyNoInteractions(creationService)
        }
    }

    @Test
    fun `AC1 - Passer with no photo sends the none copy then the recap with Photos Aucune`() {
        storeDraft(OnboardingStep.PHOTOS, ListingType.RENTAL)
        photoCount = 0
        val saves = saveCount

        val reply = service.onAction(AGENT_ID, OnboardingActions.SKIP)!!

        assertEquals(3, reply.messages.size)
        assertEquals(ChatMessage(OnboardingCopy.PHOTOS_NONE), reply.messages[0])
        val recap = reply.messages[1].text
        assertTrue(recap.contains("Photos\nPhotos : Aucune"), recap)
        assertEquals(OnboardingCopy.confirmationPrompt(), reply.messages[2])
        val draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        assertEquals(now, draft.modifiedAt)
        assertEquals(saves + 1, saveCount)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC2 - accepted photos reply with the count and Continuer and then the recap with Photos 2 photos`() {
        storeDraft(OnboardingStep.PHOTOS, ListingType.RENTAL)
        photoCount = 0
        doAnswer {
            photoCount++
            PhotoOutcome.Accepted(photoCount)
        }.whenever(photoService).accept(any(), any())
        val saves = saveCount
        val png = Images.png(1, 1)

        val first = service.onPhoto(
            AGENT_ID,
            IncomingPhoto(bytes = png, declaredSize = png.size.toLong(), fileName = "one.png"),
        )!!

        assertEquals(OnboardingCopy.photosCountPrompt(1), first.reply)
        assertEquals(OnboardingStep.PHOTOS, drafts[AGENT_ID]!!.step)
        assertEquals(now, drafts[AGENT_ID]!!.modifiedAt)
        val second = service.onPhoto(
            AGENT_ID,
            IncomingPhoto(bytes = png, declaredSize = png.size.toLong(), fileName = "two.png"),
        )!!
        assertEquals(OnboardingCopy.photosCountPrompt(2), second.reply)
        assertEquals(
            "2 photos sur 20 enregistrées. Envoyez d'autres photos ou continuez.",
            second.reply.messages.single().text,
        )
        assertEquals(
            listOf(ChatButton("Continuer", action = OnboardingActions.CONTINUE)),
            second.reply.messages.single().buttons,
        )
        assertEquals(saves + 2, saveCount)
        assertEquals(2, photoCount)
        verify(photoService, times(2)).accept(any(), any())

        val recap = service.onAction(AGENT_ID, OnboardingActions.CONTINUE)!!

        assertEquals(2, recap.messages.size)
        assertTrue(recap.messages[0].text.contains("Photos\nPhotos : 2 photos"), recap.messages[0].text)
        assertEquals(OnboardingCopy.confirmationPrompt(), recap.messages[1])
        assertEquals(OnboardingStep.RECAP, drafts[AGENT_ID]!!.step)
        assertFalse(drafts[AGENT_ID]!!.editing)
        assertEquals(now, drafts[AGENT_ID]!!.modifiedAt)
        assertEquals(saves + 3, saveCount)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC2 - a single photo uses singular copy`() {
        storeDraft(OnboardingStep.PHOTOS, ListingType.RENTAL)
        photoCount = 0
        doAnswer {
            photoCount++
            PhotoOutcome.Accepted(photoCount)
        }.whenever(photoService).accept(any(), any())
        val png = Images.png(1, 1)

        val reply = service.onPhoto(AGENT_ID, IncomingPhoto(bytes = png, declaredSize = png.size.toLong()))!!

        assertEquals(
            "1 photo sur 20 enregistrée. Envoyez d'autres photos ou continuez.",
            reply.reply.messages.single().text,
        )
        assertEquals(
            listOf(ChatButton("Continuer", action = OnboardingActions.CONTINUE)),
            reply.reply.messages.single().buttons,
        )
        val recap = service.onAction(AGENT_ID, OnboardingActions.CONTINUE)!!
        assertTrue(recap.messages[0].text.contains("Photos\nPhotos : 1 photo"), recap.messages[0].text)
    }

    @Test
    fun `AC3 - invalid and over-limit replies keep earlier photos and the draft at PHOTOS`() {
        storeDraft(OnboardingStep.PHOTOS, ListingType.RENTAL)
        photoCount = 2
        val saves = saveCount
        doReturn(PhotoOutcome.Invalid).whenever(photoService).accept(any(), any())

        val invalid = service.onPhoto(
            AGENT_ID,
            IncomingPhoto(bytes = "%PDF-1.7".toByteArray(), declaredSize = 9, fileName = "dossier.pdf"),
        )!!

        assertEquals(OnboardingCopy.photosInvalidPrompt(), invalid.reply)
        assertEquals(
            "Photo refusée : envoyez une image de 5 Mo au plus, ou passez.",
            invalid.reply.messages.single().text,
        )
        assertEquals(listOf(ChatButton("Passer", action = OnboardingActions.SKIP)), invalid.reply.messages.single().buttons)
        assertEquals(saves + 1, saveCount)
        assertEquals(OnboardingStep.PHOTOS, drafts[AGENT_ID]!!.step)
        assertEquals(2, photoCount)

        doReturn(PhotoOutcome.Limit).whenever(photoService).accept(any(), any())
        val limit = service.onPhoto(AGENT_ID, IncomingPhoto(bytes = Images.png(1, 1), declaredSize = 10))!!
        assertEquals(OnboardingCopy.photosLimitPrompt(), limit.reply)
        assertEquals(
            "Vous avez atteint la limite de 20 photos. Continuez ; vous pourrez compléter dans Partner Central.",
            limit.reply.messages.single().text,
        )
        assertEquals(listOf(ChatButton("Continuer", action = OnboardingActions.CONTINUE)), limit.reply.messages.single().buttons)
        assertEquals(saves + 2, saveCount)
        assertEquals(OnboardingStep.PHOTOS, drafts[AGENT_ID]!!.step)

        photoCount = 19
        doReturn(PhotoOutcome.Accepted(20)).whenever(photoService).accept(any(), any())
        val twentieth = service.onPhoto(AGENT_ID, IncomingPhoto(bytes = Images.png(1, 1), declaredSize = 10))!!
        assertEquals(OnboardingCopy.photosLimitPrompt(), twentieth.reply)
        assertEquals(saves + 3, saveCount)
        photoCount = 20

        val stale = service.onAction(AGENT_ID, "unknown")!!
        assertEquals(OnboardingCopy.photosLimitPrompt(), stale)
        assertEquals(saves + 4, saveCount)
        assertEquals(OnboardingStep.PHOTOS, drafts[AGENT_ID]!!.step)

        val recap = service.onAction(AGENT_ID, OnboardingActions.CONTINUE)!!
        assertTrue(recap.messages[0].text.contains("Photos\nPhotos : 20 photos"), recap.messages[0].text)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC4 - Modifier offers Photos, reopens the step with existing photos and returns the updated recap without creating`() {
        for (listingType in listOf(ListingType.RENTAL, ListingType.SALE)) {
            storeDraft(OnboardingStep.RECAP, listingType)
            val picker = service.onAction(AGENT_ID, OnboardingActions.MODIFY)!!.messages.single()
            assertTrue(picker.buttons.any { it.label == "Photos" }, "picker $listingType must offer Photos")
        }

        storeDraft(OnboardingStep.RECAP, ListingType.RENTAL)
        photoCount = 2
        val pickerReply = service.onAction(AGENT_ID, OnboardingActions.MODIFY)!!
        val buttons = pickerReply.messages.single().buttons
        val photosIndex = buttons.indexOfFirst { it.label == "Photos" }
        assertTrue(photosIndex >= 0)
        assertEquals(OnboardingActions.edit(OnboardingEdit.PHOTOS), buttons[photosIndex].action)
        assertTrue(buttons.indexOfLast { it.label == "Retour au récapitulatif" } > photosIndex)

        val saves = saveCount
        val reopened = service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.PHOTOS))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.photosCountPrompt(2), "Photos"), reopened)
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PHOTOS, draft.step)
        assertTrue(draft.editing)
        assertEquals(saves + 1, saveCount)

        val finished = service.onAction(AGENT_ID, OnboardingActions.CONTINUE)!!
        assertEquals(2, finished.messages.size)
        assertTrue(finished.messages[0].text.contains("Photos : 2 photos"), finished.messages[0].text)
        assertEquals(OnboardingCopy.confirmationPrompt(), finished.messages[1])
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        assertEquals(now, draft.modifiedAt)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC4 - transaction change and other edits keep the photos and show them on the updated recap`() {
        storeDraft(OnboardingStep.RECAP, ListingType.RENTAL)
        photoCount = 2
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.transactionPrompt(), "Transaction"),
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.TRANSACTION)),
        )
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.salePricePrompt(formatter), "Vente"),
            service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.SALE)),
        )
        val saleRecap = service.onText(AGENT_ID, "45M FCFA")!!
        assertEquals(2, saleRecap.messages.size)
        assertTrue(saleRecap.messages[0].text.contains("Photos\nPhotos : 2 photos"), saleRecap.messages[0].text)
        assertEquals(OnboardingStep.RECAP, drafts[AGENT_ID]!!.step)
        assertEquals(2, photoCount)

        storeDraft(OnboardingStep.RECAP, ListingType.RENTAL)
        photoCount = 2
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.editRentPrompt(150_000L, formatter), "Loyer"),
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.RENT)),
        )
        val rentDone = service.onText(AGENT_ID, "165K FCFA")!!
        assertEquals(3, rentDone.messages.size)
        assertTrue(rentDone.messages[1].text.contains("Photos\nPhotos : 2 photos"), rentDone.messages[1].text)
        assertEquals(OnboardingStep.RECAP, drafts[AGENT_ID]!!.step)

        storeDraft(OnboardingStep.RECAP, ListingType.RENTAL)
        photoCount = 2
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.OWNER))
        service.onText(AGENT_ID, "Jean")
        service.onText(AGENT_ID, "Dupont")
        service.onText(AGENT_ID, "jean.dupont@exemple.test")
        val ownerDone = service.onText(AGENT_ID, "+237 6 90 00 00 43")!!
        assertEquals(3, ownerDone.messages.size)
        assertTrue(ownerDone.messages[1].text.contains("Photos\nPhotos : 2 photos"), ownerDone.messages[1].text)
        assertEquals(OnboardingStep.RECAP, drafts[AGENT_ID]!!.step)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC6 - a photo sent outside the photo step or with no draft stores nothing and re-sends the current prompt`() {
        assertNull(service.onPhoto(AGENT_ID, IncomingPhoto(bytes = Images.png(1, 1), declaredSize = 10)))
        verify(photoService, never()).count(any())
        verify(photoService, never()).accept(any(), any())
        assertEquals(0, saveCount)

        storeDraft(OnboardingStep.RENT, ListingType.RENTAL, price = 150_000L)
        photoCount = 0
        val atRent = drafts[AGENT_ID]!!
        val rentSaves = saveCount
        val rentReply = service.onPhoto(AGENT_ID, IncomingPhoto(bytes = Images.png(1, 1), declaredSize = 10))!!
        assertEquals(OnboardingCopy.rentPrompt(formatter), rentReply.reply)
        assertEquals(rentSaves + 1, saveCount)
        assertEquals(atRent, drafts[AGENT_ID])
        verify(photoService, never()).accept(any(), any())

        storeDraft(OnboardingStep.RECAP, ListingType.RENTAL)
        photoCount = 2
        val atRecap = drafts[AGENT_ID]!!
        val recapSaves = saveCount
        val recapReply = service.onPhoto(AGENT_ID, IncomingPhoto(bytes = Images.png(1, 1), declaredSize = 10))!!
        assertTrue(recapReply.reply.messages[0].text.contains("Photos\nPhotos : 2 photos"))
        assertEquals(recapSaves + 1, saveCount)
        assertEquals(atRecap, drafts[AGENT_ID])
        verify(photoService, never()).accept(any(), any())
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC2 - Recommencer discards the old draft photos and starts fresh at step one`() {
        storeDraft(OnboardingStep.RECAP, ListingType.RENTAL)
        photoCount = 2
        val saves = saveCount

        val reply = service.onAction(AGENT_ID, OnboardingActions.RESTART)!!

        assertEquals(2, reply.messages.size)
        assertEquals(ChatMessage(OnboardingCopy.draftDiscarded()), reply.messages[0])
        assertEquals(OnboardingCopy.transactionPrompt().messages.single(), reply.messages[1])
        verify(discardService).discard(DRAFT_ID)
        val draft = assertNotNull(drafts[AGENT_ID])
        assertEquals(OnboardingStep.TRANSACTION, draft.step)
        assertNull(draft.ownerFirstName)
        assertNull(draft.ownerEmail)
        assertEquals(now, draft.modifiedAt)
        assertEquals(saves + 1, saveCount)
        assertEquals(0, photoCount)
    }

    @Test
    fun `AC8 - no deferred copy appears in the photo replies`() {
        val draft = draftFixture(OnboardingStep.RECAP, ListingType.RENTAL)
        val replies = listOf(
            OnboardingCopy.photosPrompt(),
            OnboardingCopy.photosCountPrompt(1),
            OnboardingCopy.photosCountPrompt(2),
            OnboardingCopy.photosLimitPrompt(),
            OnboardingCopy.photosInvalidPrompt(),
            ChatReply.one(ChatMessage(OnboardingCopy.PHOTOS_NONE)),
            OnboardingCopy.recap(draft, "Yaoundé", "Bastos", formatter, 2),
        )
        val copy = replies.flatMap { reply ->
            reply.messages.flatMap { message -> listOf(message.text) + message.buttons.map { it.label } }
        }
        for (text in copy) {
            for (word in listOf("/position", "rappel", "relance")) {
                assertFalse(text.contains(word, ignoreCase = true), "photo reply must not contain '$word': $text")
            }
        }
    }

    @Test
    fun `AC1 - a batch of accepted photos returns the same acknowledgement reference on each photo`() {
        storeDraft(OnboardingStep.PHOTOS, ListingType.RENTAL)
        photoCount = 0
        doAnswer {
            photoCount++
            PhotoOutcome.Accepted(photoCount)
        }.whenever(photoService).accept(any(), any())
        val png = Images.png(1, 1)

        val first = service.onPhoto(
            AGENT_ID,
            IncomingPhoto(bytes = png, declaredSize = png.size.toLong(), fileName = "one.png"),
        )!!

        assertEquals(OnboardingCopy.photosCountPrompt(1), first.reply)
        assertEquals(PhotoAcknowledgement(previousMessageId = null), first.acknowledgement)
        assertEquals(OnboardingStep.PHOTOS, drafts[AGENT_ID]!!.step)
        assertNull(drafts[AGENT_ID]!!.photoAckMessageId)
        assertEquals(1, photoCount)

        service.recordPhotoAcknowledgement(AGENT_ID, 501L)
        assertEquals(501L, drafts[AGENT_ID]!!.photoAckMessageId)
        assertEquals(OnboardingStep.PHOTOS, drafts[AGENT_ID]!!.step)

        val second = service.onPhoto(
            AGENT_ID,
            IncomingPhoto(bytes = png, declaredSize = png.size.toLong(), fileName = "two.png"),
        )!!

        assertEquals(OnboardingCopy.photosCountPrompt(2), second.reply)
        assertEquals(PhotoAcknowledgement(previousMessageId = 501L), second.acknowledgement)
        val draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PHOTOS, draft.step)
        assertEquals(501L, draft.photoAckMessageId)
        assertEquals(2, photoCount)
        assertEquals(now, draft.modifiedAt)
    }

    @Test
    fun `AC2 - an invalid file is not an acknowledgement and leaves the batch reference untouched`() {
        storeDraft(OnboardingStep.PHOTOS, ListingType.RENTAL, photoAckMessageId = 501L)
        photoCount = 2
        doReturn(PhotoOutcome.Invalid).whenever(photoService).accept(any(), any())
        val saves = saveCount

        val result = service.onPhoto(
            AGENT_ID,
            IncomingPhoto(bytes = "%PDF-1.7".toByteArray(), declaredSize = 9, fileName = "dossier.pdf"),
        )!!

        assertEquals(PhotoReply(OnboardingCopy.photosInvalidPrompt()), result)
        assertNull(result.acknowledgement)
        assertEquals(501L, drafts[AGENT_ID]!!.photoAckMessageId)
        assertEquals(2, photoCount)
        assertEquals(saves + 1, saveCount)
        assertEquals(OnboardingStep.PHOTOS, drafts[AGENT_ID]!!.step)
        assertEquals(now, drafts[AGENT_ID]!!.modifiedAt)
    }

    @Test
    fun `AC3 - the 20th photo acknowledges with the cap notice and an extra photo at the cap replies nothing`() {
        storeDraft(OnboardingStep.PHOTOS, ListingType.RENTAL, photoAckMessageId = 501L)
        photoCount = 19
        doAnswer {
            photoCount++
            PhotoOutcome.Accepted(photoCount)
        }.whenever(photoService).accept(any(), any())
        val saves = saveCount

        val twentieth = service.onPhoto(AGENT_ID, IncomingPhoto(bytes = Images.png(1, 1), declaredSize = 10))!!
        assertEquals(
            PhotoReply(OnboardingCopy.photosLimitPrompt(), PhotoAcknowledgement(previousMessageId = 501L)),
            twentieth,
        )
        assertEquals(saves + 1, saveCount)
        assertEquals(now, drafts[AGENT_ID]!!.modifiedAt)
        assertEquals(20, photoCount)

        doReturn(PhotoOutcome.Limit).whenever(photoService).accept(any(), any())
        val capped = service.onPhoto(AGENT_ID, IncomingPhoto(bytes = Images.png(1, 1), declaredSize = 10))!!
        assertEquals(PhotoReply(ChatReply(emptyList())), capped)
        assertNull(capped.acknowledgement)
        assertEquals(saves + 2, saveCount)
        assertEquals(501L, drafts[AGENT_ID]!!.photoAckMessageId)
        assertEquals(20, photoCount)

        drafts[AGENT_ID] = drafts[AGENT_ID]!!.copy(photoAckMessageId = null)
        val uncapped = service.onPhoto(AGENT_ID, IncomingPhoto(bytes = Images.png(1, 1), declaredSize = 10))!!
        assertEquals(
            PhotoReply(OnboardingCopy.photosLimitPrompt(), PhotoAcknowledgement(previousMessageId = null)),
            uncapped,
        )
        assertEquals(saves + 3, saveCount)
        assertEquals(20, photoCount)
        assertEquals(now, drafts[AGENT_ID]!!.modifiedAt)
        assertEquals(OnboardingStep.PHOTOS, drafts[AGENT_ID]!!.step)
    }

    @Test
    fun `AC4 - leaving the photo step clears the acknowledgement reference so a later batch starts a new one`() {
        for (action in listOf(OnboardingActions.SKIP, OnboardingActions.CONTINUE)) {
            storeDraft(OnboardingStep.PHOTOS, ListingType.RENTAL, photoAckMessageId = 501L)
            photoCount = 2
            val saves = saveCount

            val reply = service.onAction(AGENT_ID, action)!!

            assertEquals(2, reply.messages.size)
            assertTrue(reply.messages[0].text.contains("Photos\nPhotos : 2 photos"), reply.messages[0].text)
            assertEquals(OnboardingCopy.confirmationPrompt(), reply.messages[1])
            val draft = drafts[AGENT_ID]!!
            assertEquals(OnboardingStep.RECAP, draft.step)
            assertFalse(draft.editing)
            assertFalse(draft.changingTransaction)
            assertNull(draft.photoAckMessageId)
            assertEquals(now, draft.modifiedAt)
            assertEquals(saves + 1, saveCount)
        }

        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.photosCountPrompt(2), "Photos"),
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.PHOTOS)),
        )
        doAnswer {
            photoCount++
            PhotoOutcome.Accepted(photoCount)
        }.whenever(photoService).accept(any(), any())
        val png = Images.png(1, 1)
        val reopened = service.onPhoto(AGENT_ID, IncomingPhoto(bytes = png, declaredSize = png.size.toLong()))!!
        assertEquals(OnboardingCopy.photosCountPrompt(3), reopened.reply)
        assertEquals(PhotoAcknowledgement(previousMessageId = null), reopened.acknowledgement)

        service.recordPhotoAcknowledgement(AGENT_ID, 777L)
        assertEquals(777L, drafts[AGENT_ID]!!.photoAckMessageId)
        assertEquals(OnboardingStep.PHOTOS, drafts[AGENT_ID]!!.step)

        val atRecap = drafts[AGENT_ID]!!.copy(step = OnboardingStep.RECAP, editing = false)
        drafts[AGENT_ID] = atRecap
        val recapSaves = saveCount
        service.recordPhotoAcknowledgement(AGENT_ID, 888L)
        assertEquals(atRecap, drafts[AGENT_ID])
        assertEquals(recapSaves, saveCount)

        drafts.clear()
        service.recordPhotoAcknowledgement(AGENT_ID, 999L)
        assertTrue(drafts.isEmpty())
        assertEquals(recapSaves, saveCount)
    }

    @Test
    fun `AC5 - another agent's draft and a photo outside the photo step neither hold nor change a reference`() {
        val noDraftSaves = saveCount
        service.recordPhotoAcknowledgement(OTHER_AGENT_ID, 501L)
        assertTrue(drafts.isEmpty())
        assertEquals(noDraftSaves, saveCount)

        storeDraft(OnboardingStep.PHOTOS, ListingType.RENTAL, photoAckMessageId = 501L)
        val otherAgentSaves = saveCount
        service.recordPhotoAcknowledgement(OTHER_AGENT_ID, 777L)
        assertEquals(501L, drafts[AGENT_ID]!!.photoAckMessageId)
        assertEquals(otherAgentSaves, saveCount)

        val stale = Date(now.time - 48L * 3_600_000L - 1)
        drafts[AGENT_ID] = draftFixture(OnboardingStep.PHOTOS, ListingType.RENTAL).copy(
            modifiedAt = stale,
            photoAckMessageId = 501L,
        )
        val expired = service.onPhoto(AGENT_ID, IncomingPhoto(declaredSize = 10))!!
        val expiredReply = ChatReply.one(
            ChatMessage(
                OnboardingCopy.expired(),
                listOf(ChatButton(OnboardingCopy.AJOUTER_UN_BIEN, action = OnboardingActions.START)),
            ),
        )
        assertEquals(expiredReply, expired.reply)
        assertNull(expired.acknowledgement)
        verify(discardService).discard(DRAFT_ID)
        verify(photoService, never()).accept(any(), any())

        storeDraft(OnboardingStep.RECAP, ListingType.RENTAL, photoAckMessageId = 501L)
        photoCount = 2
        val atRecap = service.onPhoto(AGENT_ID, IncomingPhoto(bytes = Images.png(1, 1), declaredSize = 10))!!
        assertNull(atRecap.acknowledgement)
        assertTrue(atRecap.reply.messages[0].text.contains("Photos\nPhotos : 2 photos"), atRecap.reply.messages[0].text)
        assertEquals(OnboardingCopy.confirmationPrompt(), atRecap.reply.messages[1])
        assertEquals(OnboardingStep.RECAP, drafts[AGENT_ID]!!.step)
        assertEquals(501L, drafts[AGENT_ID]!!.photoAckMessageId)
        verify(photoService, never()).accept(any(), any())

        storeDraft(OnboardingStep.PHOTOS, ListingType.RENTAL, photoAckMessageId = 501L)
        doReturn(verifiedAgent.copy(party = verifiedAgent.party.copy(kycStatus = KycStatus.REJECTED)))
            .whenever(agentService).findWithNeighborhoodsById(AGENT_ID)
        val unverifiedSaves = saveCount
        val unverified = service.onPhoto(AGENT_ID, IncomingPhoto(bytes = Images.png(1, 1), declaredSize = 10))!!
        assertEquals(PhotoReply(OnboardingCopy.unverified(tenant.partnerCentralUrl)), unverified)
        assertNull(unverified.acknowledgement)
        assertEquals(unverifiedSaves, saveCount)
        assertEquals(501L, drafts[AGENT_ID]!!.photoAckMessageId)
        verify(photoService, never()).accept(any(), any())
    }

    private fun draftFixture(
        step: OnboardingStep,
        listingType: ListingType,
        price: Long? = null,
        editing: Boolean = false,
        photoAckMessageId: Long? = null,
    ): OnboardingDraftEntity {
        val sale = listingType == ListingType.SALE
        return OnboardingDraftEntity(
            id = DRAFT_ID,
            agentId = AGENT_ID,
            step = step,
            editing = editing,
            listingType = listingType,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = if (sale) PropertyType.HOUSE else PropertyType.APARTMENT,
            cityId = if (sale) DOUALA_ID else YAOUNDE_ID,
            neighborhoodId = if (sale) BONAPRISO_ID else BASTOS_ID,
            rooms = "3",
            bathrooms = 2,
            area = 120,
            price = price ?: if (sale) 45_000_000L else 150_000L,
            securityDeposit = if (sale) null else 2,
            advanceRent = if (sale) null else 1,
            leaseTerm = if (sale) null else 12,
            availableFrom = if (sale) null else LocalDate.of(2027, 1, 15),
            ownerFirstName = "Étienne",
            ownerLastName = "Nkoulou",
            ownerEmail = "etienne.nkoulou@exemple.test",
            ownerWhatsapp = "+237690000042",
            createdAt = Date(0),
            modifiedAt = now,
            photoAckMessageId = photoAckMessageId,
        )
    }

    private fun storeDraft(
        step: OnboardingStep,
        listingType: ListingType = ListingType.RENTAL,
        price: Long? = null,
        photoAckMessageId: Long? = null,
    ): OnboardingDraftEntity {
        val draft = draftFixture(step, listingType, price, photoAckMessageId = photoAckMessageId)
        drafts[AGENT_ID] = draft
        return draft
    }

    companion object {
        private const val TENANT_ID = 1L
        private const val AGENT_ID = 7L
        private const val OTHER_AGENT_ID = 8L
        private const val DRAFT_ID = 1L
        private const val YAOUNDE_ID = 10L
        private const val DOUALA_ID = 20L
        private const val BASTOS_ID = 100L
        private const val BONAPRISO_ID = 202L
    }
}
