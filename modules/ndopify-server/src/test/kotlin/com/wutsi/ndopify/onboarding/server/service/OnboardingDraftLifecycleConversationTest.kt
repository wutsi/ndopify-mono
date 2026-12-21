package com.wutsi.ndopify.onboarding.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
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
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPhotoEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPolicy
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.dto.LocationType
import com.wutsi.ndopify.refdata.dto.SearchLocationRequest
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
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

class OnboardingDraftLifecycleConversationTest {
    private val clock: Clock = Clock.fixed(Instant.parse("2026-12-18T10:00:00Z"), ZoneOffset.UTC)
    private val now = Date(clock.millis())
    private val oldActive = Date(now.time - 3_600_000L)

    private val tenant48 = TenantEntity(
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
    private val discardService = OnboardingDraftDiscardService(draftDao, photoService)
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

    private fun serviceWithPolicy(ttlHours: Int) = OnboardingConversationService(
        draftDao,
        agentService,
        tenantService,
        locationService,
        creationService,
        photoService,
        discardService,
        OnboardingDraftPolicy(ttlHours),
        clock,
    )

    private var tenant = tenant48
    private val drafts = mutableMapOf<Long, OnboardingDraftEntity>()
    private val draftPhotos = mutableMapOf<Long, MutableList<OnboardingDraftPhotoEntity>>()
    private val storedFiles = mutableSetOf<String>()
    private var nextId = 1L
    private var saveCount = 0

    @BeforeTest
    fun setUp() {
        tenant = tenant48
        TenantContext.set(TENANT_ID)
        drafts.clear()
        draftPhotos.clear()
        storedFiles.clear()
        nextId = 1L
        saveCount = 0
        doAnswer { tenant }.whenever(tenantService).findById(TENANT_ID)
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
            draftPhotos.remove(id)
            Unit
        }.whenever(draftDao).deleteById(any())
        doAnswer { invocation ->
            val id = invocation.getArgument<Long>(0)
            draftPhotos[id]?.toList().orEmpty()
        }.whenever(photoService).list(any())
        doAnswer { invocation ->
            val id = invocation.getArgument<Long>(0)
            draftPhotos[id]?.size ?: 0
        }.whenever(photoService).count(any())
        doAnswer { invocation ->
            val paths = invocation.getArgument<List<String>>(0)
            storedFiles.removeAll(paths.toSet())
            Unit
        }.whenever(photoService).deleteStored(any())
        doAnswer { invocation ->
            val id = invocation.getArgument<Long>(0)
            locations.firstOrNull { it.id == id }
        }.whenever(locationService).findByIdOrNull(any())
        doAnswer { invocation ->
            val request = invocation.getArgument<SearchLocationRequest>(0)
            locations.filter { request.types.isEmpty() || it.type in request.types }
        }.whenever(locationService).search(any())
    }

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
    }

    @Test
    fun `AC1 - an interrupted rental draft resumes its saved step on the next message`() {
        val rental = draftFixture(OnboardingStep.FACTS, ListingType.RENTAL)
        store(rental)

        assertEquals(OnboardingCopy.roomsPrompt(), service.onText(AGENT_ID, "3 pièces, 2 salles de bain, 120 m²"))
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.bathroomsPrompt(), "3"),
            service.onAction(AGENT_ID, OnboardingActions.rooms("3")),
        )
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.areaPrompt(), "2"),
            service.onAction(AGENT_ID, OnboardingActions.bathrooms(2)),
        )
        assertEquals(OnboardingCopy.furniturePrompt(), service.onText(AGENT_ID, "120"))
        var saved = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.FURNITURE, saved.step)
        assertEquals("3", saved.rooms)
        assertEquals(2, saved.bathrooms)
        assertEquals(120, saved.area)
        assertEquals(PropertyType.APARTMENT, saved.propertyType)
        assertEquals(YAOUNDE_ID, saved.cityId)
        assertEquals(BASTOS_ID, saved.neighborhoodId)
        assertEquals(now, saved.modifiedAt)

        repeat(3) { service.onAction(AGENT_ID, OnboardingActions.SKIP) }
        val rentPrompt = service.onAction(AGENT_ID, OnboardingActions.SKIP)!!
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.rentPrompt(com.wutsi.ndopify.refdata.server.service.TenantFormatter(tenant)),
                OnboardingCopy.SKIP_LABEL,
            ),
            rentPrompt,
        )
        saved = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RENT, saved.step)
        assertEquals(now, saved.modifiedAt)
        verifyNoInteractions(creationService)

        val atPhotos = draftFixture(OnboardingStep.PHOTOS, ListingType.RENTAL)
        store(atPhotos)
        photoService.acceptStub(PhotoOutcome.Accepted(1))
        val photoReply = service.onPhoto(AGENT_ID, IncomingPhoto(declaredSize = 10))!!
        assertEquals(PhotoReply(OnboardingCopy.photosCountPrompt(1), PhotoAcknowledgement(null)), photoReply)
        assertEquals(OnboardingStep.PHOTOS, drafts[AGENT_ID]!!.step)
        verifyNoInteractions(creationService)

        val atRecap = draftFixture(OnboardingStep.RECAP, ListingType.RENTAL)
        store(atRecap)
        val recapReply = service.onText(AGENT_ID, "bonjour")!!
        assertTrue(recapReply.messages[0].text.startsWith("Récapitulatif\n"))
        assertTrue(recapReply.messages[0].text.contains("Pièces : 3"))
        assertEquals(OnboardingStep.RECAP, drafts[AGENT_ID]!!.step)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC1 - an interrupted sale draft resumes its saved step on the next message`() {
        val sale = draftFixture(OnboardingStep.SALE_PRICE, ListingType.SALE)
        store(sale)

        val ownerPrompt = service.onText(AGENT_ID, "45M FCFA")!!
        assertEquals(ChatReply.one(OnboardingCopy.ownerFirstNamePrompt(com.wutsi.ndopify.refdata.server.service.TenantFormatter(tenant))), ownerPrompt)
        var draft = drafts[AGENT_ID]!!
        assertEquals(45_000_000L, draft.price)
        assertEquals(OnboardingStep.OWNER_FIRST_NAME, draft.step)
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(PropertyType.HOUSE, draft.propertyType)
        assertEquals(DOUALA_ID, draft.cityId)
        assertEquals(BONAPRISO_ID, draft.neighborhoodId)

        service.onText(AGENT_ID, "Mireille")
        service.onText(AGENT_ID, "Ebongue")
        service.onText(AGENT_ID, "mireille.ebongue@exemple.test")
        val photosPrompt = service.onText(AGENT_ID, "+237 6 90 00 01 17")!!
        assertEquals(OnboardingCopy.photosPrompt(), photosPrompt)
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PHOTOS, draft.step)
        assertEquals("Mireille", draft.ownerFirstName)
        assertEquals("Ebongue", draft.ownerLastName)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC2 - start with an active draft offers Reprendre and Recommencer without resetting it`() {
        val draft = draftFixture(OnboardingStep.FACTS, ListingType.RENTAL)
        store(draft)
        val photos = listOf(photo(1L, "onboarding/drafts/1/one.jpg"))
        draftPhotos[DRAFT_ID] = photos.toMutableList()
        storedFiles += photos.single().path

        val reply = service.start(AGENT_ID)!!

        val message = reply.messages.single()
        assertEquals(
            "Brouillon en cours\n" +
                "Vous avez un brouillon en cours :\n\n" +
                "Location · Appartement · Yaoundé — Bastos (étape 4 sur 8).\n\n" +
                "Reprendre ou recommencer ? Recommencer efface ce brouillon.",
            message.text,
        )
        assertEquals(
            listOf(
                ChatButton("Reprendre", action = OnboardingActions.RESUME),
                ChatButton("Recommencer", action = OnboardingActions.RESTART),
            ),
            message.buttons,
        )
        val stored = drafts[AGENT_ID]!!
        assertEquals(draft.copy(modifiedAt = now), stored)
        assertEquals(now, stored.modifiedAt)
        assertEquals(1, drafts.size)
        assertEquals(photos, draftPhotos[DRAFT_ID].orEmpty().toList())
        assertEquals(setOf(photos.single().path), storedFiles)
        verify(draftDao, never()).deleteById(any())
        verify(photoService, never()).deleteStored(any<List<String>>())
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC2 - Reprendre re-sends the interrupted step with Reprenons and changes no answer`() {
        val cases = listOf(
            draftFixture(OnboardingStep.FACTS, ListingType.RENTAL) to
                "Étape 4 sur 8 · Informations clés (optionnel)\n" +
                "Reprenons : Location · Appartement · Yaoundé — Bastos.\n" +
                "Combien de pièces ?",
            draftFixture(OnboardingStep.TRANSACTION, ListingType.RENTAL) to
                "Étape 1 sur 8 · Transaction\nReprenons : Location · Appartement · Yaoundé — Bastos.\nLocation ou vente ?",
            draftFixture(OnboardingStep.SALE_PRICE, ListingType.SALE) to
                "Étape 5 sur 8 · Prix de vente\nReprenons : Vente · Villa, maison · Douala — Bonapriso.\n" +
                "Quel est le prix de vente ? Ex. : 45M FCFA",
        )
        for ((original, expectedText) in cases) {
            store(original)
            val reply = service.onAction(AGENT_ID, OnboardingActions.RESUME)!!
            assertEquals(expectedText, reply.messages.single().text)
            val stored = drafts[AGENT_ID]!!
            assertEquals(original.copy(modifiedAt = now), stored)
            verifyNoInteractions(creationService)
        }

        val atPhotos = draftFixture(OnboardingStep.PHOTOS, ListingType.RENTAL)
        store(atPhotos)
        draftPhotos[DRAFT_ID] = mutableListOf(photo(1L, "onboarding/drafts/1/one.jpg"), photo(2L, "onboarding/drafts/1/two.jpg"))
        val photosReply = service.onAction(AGENT_ID, OnboardingActions.RESUME)!!
        assertEquals(
            "Reprenons : Location · Appartement · Yaoundé — Bastos.\n" +
                "2 photos sur 20 enregistrées. Envoyez d'autres photos ou continuez.",
            photosReply.messages.single().text,
        )
        assertEquals(listOf(ChatButton("Continuer", action = OnboardingActions.CONTINUE)), photosReply.messages.single().buttons)
        assertEquals(atPhotos.copy(modifiedAt = now), drafts[AGENT_ID])

        val atRecap = draftFixture(OnboardingStep.RECAP, ListingType.RENTAL)
        store(atRecap)
        val recapReply = service.onAction(AGENT_ID, OnboardingActions.RESUME)!!
        assertEquals(2, recapReply.messages.size)
        assertTrue(recapReply.messages[0].text.startsWith("Récapitulatif\nReprenons : Location · Appartement · Yaoundé — Bastos.\nBien\n"))
        assertEquals(OnboardingCopy.confirmationPrompt(), recapReply.messages[1])
        assertEquals(atRecap.copy(modifiedAt = now), drafts[AGENT_ID])

        val atPicker = draftFixture(OnboardingStep.EDIT_PICKER, ListingType.RENTAL)
        store(atPicker)
        val pickerReply = service.onAction(AGENT_ID, OnboardingActions.RESUME)!!
        assertEquals(
            "Récapitulatif\nReprenons : Location · Appartement · Yaoundé — Bastos.\nQue voulez-vous modifier ?",
            pickerReply.messages.single().text,
        )
        assertEquals(OnboardingCopy.editPickerPrompt(ListingType.RENTAL, amenities = true).messages.single().buttons, pickerReply.messages.single().buttons)
        assertEquals(atPicker.copy(modifiedAt = now), drafts[AGENT_ID])
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC2 - Recommencer discards the draft and its photos and starts fresh at step one`() {
        val original = draftFixture(OnboardingStep.RECAP, ListingType.RENTAL)
        store(original)
        val photos = listOf(photo(1L, "onboarding/drafts/1/one.jpg"), photo(2L, "onboarding/drafts/1/two.jpg"))
        draftPhotos[DRAFT_ID] = photos.toMutableList()
        storedFiles += photos.map { it.path }

        val reply = service.onAction(AGENT_ID, OnboardingActions.RESTART)!!

        assertEquals(
            OnboardingCopy.answering(
                ChatReply.of(
                    ChatMessage(OnboardingCopy.draftDiscarded()),
                    OnboardingCopy.transactionPrompt().messages.single(),
                ),
                OnboardingCopy.RECOMMENCER,
            ),
            reply,
        )
        verify(draftDao).deleteById(DRAFT_ID)
        verify(photoService).deleteStored(photos.map { it.path })
        assertTrue(storedFiles.isEmpty())
        assertTrue(draftPhotos.values.all { it.isEmpty() })
        val fresh = assertNotNull(drafts[AGENT_ID])
        assertEquals(1, drafts.size)
        assertTrue(fresh.id != DRAFT_ID)
        assertEquals(OnboardingStep.TRANSACTION, fresh.step)
        assertEquals(ListingType.RENTAL, fresh.listingType)
        assertFalse(fresh.editing)
        assertFalse(fresh.changingTransaction)
        assertNull(fresh.propertyCategory)
        assertNull(fresh.propertyType)
        assertNull(fresh.cityId)
        assertNull(fresh.neighborhoodId)
        assertNull(fresh.price)
        assertNull(fresh.ownerFirstName)
        assertNull(fresh.ownerEmail)
        assertEquals(now, fresh.createdAt)
        assertEquals(now, fresh.modifiedAt)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC3 - cancel discards the active draft, summarizes it and creates nothing`() {
        for ((draft, expectedSummary) in listOf(
            draftFixture(OnboardingStep.RECAP, ListingType.RENTAL) to "Location · Appartement · Yaoundé — Bastos",
            draftFixture(OnboardingStep.RECAP, ListingType.SALE) to "Vente · Villa, maison · Douala — Bonapriso",
        )) {
            store(draft)
            val photos = listOf(photo(draft.id!!, "onboarding/drafts/${draft.id}/one.jpg"))
            draftPhotos[draft.id!!] = photos.toMutableList()
            storedFiles += photos.single().path

            val reply = service.cancel(AGENT_ID)

            assertEquals(
                ChatReply.one(
                    ChatMessage(
                        OnboardingCopy.cancelled(expectedSummary),
                        listOf(ChatButton(OnboardingCopy.AJOUTER_UN_BIEN, action = OnboardingActions.START)),
                    ),
                ),
                reply,
            )
            assertNull(drafts[AGENT_ID])
            assertTrue(draftPhotos[draft.id!!].isNullOrEmpty())
            assertTrue(storedFiles.isEmpty())
            verifyNoInteractions(creationService)
        }

        val partial = draftFixture(OnboardingStep.PHOTOS, ListingType.SALE).copy(
            cityId = null,
            neighborhoodId = null,
        )
        store(partial)
        val partialReply = service.onAction(AGENT_ID, OnboardingActions.CANCEL)!!
        assertEquals(
            "Brouillon supprimé : Vente · Villa, maison. Aucun mandat n'a été créé.\n\n" +
                "Envoyez /ajouter ou Ajouter un bien pour recommencer.",
            partialReply.messages.single().text,
        )

        val blank = OnboardingDraftEntity(
            id = 9L,
            agentId = AGENT_ID,
            step = OnboardingStep.TRANSACTION,
            listingType = ListingType.RENTAL,
            createdAt = now,
            modifiedAt = now,
        )
        store(blank)
        val blankReply = service.cancel(AGENT_ID)
        assertEquals(
            "Brouillon supprimé. Aucun mandat n'a été créé.\n\n" +
                "Envoyez /ajouter ou Ajouter un bien pour recommencer.",
            blankReply.messages.single().text,
        )
        assertNull(drafts[AGENT_ID])
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC3 - Annuler still discards the draft when the agent is no longer KYC-verified`() {
        val draft = draftFixture(OnboardingStep.RECAP, ListingType.RENTAL)
        store(draft)
        val photos = listOf(photo(draft.id!!, "onboarding/drafts/${draft.id}/one.jpg"))
        draftPhotos[draft.id!!] = photos.toMutableList()
        storedFiles += photos.single().path
        doReturn(verifiedAgent.copy(party = verifiedAgent.party.copy(kycStatus = KycStatus.REJECTED)))
            .whenever(agentService).findWithNeighborhoodsById(AGENT_ID)

        assertEquals(
            OnboardingCopy.unverified(tenant.partnerCentralUrl),
            service.onAction(AGENT_ID, OnboardingActions.RESUME),
        )
        assertNotNull(drafts[AGENT_ID])

        val reply = service.onAction(AGENT_ID, OnboardingActions.CANCEL)!!

        assertEquals(
            ChatReply.one(
                ChatMessage(
                    OnboardingCopy.cancelled("Location · Appartement · Yaoundé — Bastos"),
                    listOf(ChatButton(OnboardingCopy.AJOUTER_UN_BIEN, action = OnboardingActions.START)),
                ),
            ),
            reply,
        )
        assertNull(drafts[AGENT_ID])
        assertTrue(draftPhotos[draft.id!!].isNullOrEmpty())
        assertTrue(storedFiles.isEmpty())
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC3 - cancel with no draft returns no messages`() {
        assertEquals(ChatReply(emptyList()), service.cancel(AGENT_ID))
        verifyNoInteractions(creationService)
        verify(photoService, never()).list(any())
        verify(photoService, never()).deleteStored(any<List<String>>())
    }

    @Test
    fun `AC3 - recap variants and confirmation failure offer Annuler and cancel the draft`() {
        val annuler = ChatButton(OnboardingCopy.ANNULER, action = OnboardingActions.CANCEL)
        val recapButtons = listOf(
            ChatButton("Confirmer", action = OnboardingActions.CONFIRM),
            ChatButton("Modifier", action = OnboardingActions.MODIFY),
            annuler,
        )
        for (draft in listOf(
            draftFixture(OnboardingStep.RECAP, ListingType.RENTAL),
            draftFixture(OnboardingStep.RECAP, ListingType.SALE),
            draftFixture(OnboardingStep.RECAP, ListingType.RENTAL).copy(editing = false, changingTransaction = true),
        )) {
            store(draft)
            val reply = service.onAction(AGENT_ID, OnboardingActions.RESUME)!!
            val confirmation = reply.messages.last()
            assertEquals(recapButtons, confirmation.buttons)

            val cancelled = service.onAction(AGENT_ID, OnboardingActions.CANCEL)!!
            assertTrue(cancelled.messages.single().text.contains("Aucun mandat n'a été créé."))
            assertNull(drafts[AGENT_ID])
        }

        assertEquals(
            listOf(
                ChatButton("Réessayer", action = OnboardingActions.CONFIRM),
                annuler,
            ),
            OnboardingCopy.confirmFailed().messages.single().buttons,
        )

        store(draftFixture(OnboardingStep.RECAP, ListingType.RENTAL))
        val afterFailed = service.onAction(AGENT_ID, OnboardingActions.CANCEL)!!
        assertTrue(afterFailed.messages.single().text.startsWith("Brouillon supprimé :"))
        assertNull(drafts[AGENT_ID])
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC4 - a draft older than the configured window expires on the next message, photo, action or start`() {
        val stale = Date(now.time - 48L * 3_600_000L - 1)
        val expiredReply = ChatReply.one(
            ChatMessage(
                OnboardingCopy.expired(),
                listOf(ChatButton(OnboardingCopy.AJOUTER_UN_BIEN, action = OnboardingActions.START)),
            ),
        )

        // Next text message
        store(draftFixture(OnboardingStep.FACTS, ListingType.RENTAL, modifiedAt = stale))
        draftPhotos[DRAFT_ID] = mutableListOf(photo(1L, "onboarding/drafts/1/one.jpg"))
        storedFiles += "onboarding/drafts/1/one.jpg"
        assertEquals(expiredReply, service.onText(AGENT_ID, "3 pièces"))
        assertNull(drafts[AGENT_ID])
        assertTrue(draftPhotos.values.all { it.isEmpty() })
        assertTrue(storedFiles.isEmpty())

        // Next photo
        store(draftFixture(OnboardingStep.PHOTOS, ListingType.RENTAL, modifiedAt = stale))
        draftPhotos[DRAFT_ID] = mutableListOf(photo(1L, "onboarding/drafts/1/one.jpg"))
        storedFiles += "onboarding/drafts/1/one.jpg"
        assertEquals(expiredReply, service.onPhoto(AGENT_ID, IncomingPhoto(declaredSize = 10))!!.reply)
        assertNull(drafts[AGENT_ID])
        verify(photoService, never()).accept(any(), any())
        assertTrue(storedFiles.isEmpty())

        // Any inline action, including a stale or support action
        for (action in listOf(OnboardingActions.RESUME, OnboardingActions.RESTART, OnboardingActions.CANCEL, "forged")) {
            store(draftFixture(OnboardingStep.FACTS, ListingType.RENTAL, modifiedAt = stale))
            draftPhotos[DRAFT_ID] = mutableListOf(photo(1L, "onboarding/drafts/1/one.jpg"))
            storedFiles += "onboarding/drafts/1/one.jpg"
            assertEquals(expiredReply, service.onAction(AGENT_ID, action))
            assertNull(drafts[AGENT_ID])
            assertTrue(storedFiles.isEmpty())
        }

        // /annuler and /ajouter (start)
        store(draftFixture(OnboardingStep.FACTS, ListingType.RENTAL, modifiedAt = stale))
        assertEquals(expiredReply, service.cancel(AGENT_ID))
        assertNull(drafts[AGENT_ID])

        store(draftFixture(OnboardingStep.FACTS, ListingType.RENTAL, modifiedAt = stale))
        assertEquals(expiredReply, service.start(AGENT_ID))
        assertNull(drafts[AGENT_ID])
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC4 - a draft inside the configured window resumes normally`() {
        val inside = Date(now.time - 47L * 3_600_000L)
        store(draftFixture(OnboardingStep.FACTS, ListingType.RENTAL, modifiedAt = inside))

        service.onAction(AGENT_ID, OnboardingActions.rooms("3"))
        service.onAction(AGENT_ID, OnboardingActions.bathrooms(2))
        assertEquals(OnboardingCopy.furniturePrompt(), service.onText(AGENT_ID, "120"))
        assertEquals(OnboardingStep.FURNITURE, drafts[AGENT_ID]!!.step)
        assertEquals(now, drafts[AGENT_ID]!!.modifiedAt)

        repeat(3) { service.onAction(AGENT_ID, OnboardingActions.SKIP) }
        val reply = service.onAction(AGENT_ID, OnboardingActions.SKIP)!!
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.rentPrompt(com.wutsi.ndopify.refdata.server.service.TenantFormatter(tenant)),
                OnboardingCopy.SKIP_LABEL,
            ),
            reply,
        )
        assertEquals(OnboardingStep.RENT, drafts[AGENT_ID]!!.step)
        assertEquals(now, drafts[AGENT_ID]!!.modifiedAt)
    }

    @Test
    fun `AC5 - an expired draft drops its acknowledgement reference`() {
        val stale = Date(now.time - 48L * 3_600_000L - 1)
        store(
            draftFixture(OnboardingStep.PHOTOS, ListingType.RENTAL, modifiedAt = stale)
                .copy(photoAckMessageId = 501L),
        )
        draftPhotos[DRAFT_ID] = mutableListOf(photo(1L, "onboarding/drafts/1/one.jpg"))
        storedFiles += "onboarding/drafts/1/one.jpg"
        val expiredReply = ChatReply.one(
            ChatMessage(
                OnboardingCopy.expired(),
                listOf(ChatButton(OnboardingCopy.AJOUTER_UN_BIEN, action = OnboardingActions.START)),
            ),
        )

        val reply = service.onPhoto(AGENT_ID, IncomingPhoto(declaredSize = 10))!!

        assertEquals(expiredReply, reply.reply)
        assertNull(reply.acknowledgement)
        assertNull(drafts[AGENT_ID])
        assertTrue(draftPhotos.values.all { it.isEmpty() })
        assertTrue(storedFiles.isEmpty())
        verify(photoService, never()).accept(any(), any())
    }

    @Test
    fun `AC5 - intro and expiry use the configured ttl-hours`() {
        val service24 = serviceWithPolicy(24)
        val reply24 = service24.start(AGENT_ID)!!
        assertEquals(OnboardingCopy.entry(24), reply24)
        assertTrue(reply24.messages[0].text.contains("Vos réponses sont conservées 24 h ; envoyez /annuler pour effacer."))
        assertFalse(reply24.messages[0].text.contains("48 h"))

        store(draftFixture(OnboardingStep.FACTS, ListingType.RENTAL, modifiedAt = Date(now.time - 25L * 3_600_000L)))
        assertEquals(
            OnboardingCopy.expired(),
            service24.onText(AGENT_ID, "3 pièces")!!.messages.single().text,
        )
        assertNull(drafts[AGENT_ID])

        val service72 = serviceWithPolicy(72)
        val older = draftFixture(OnboardingStep.FACTS, ListingType.RENTAL, modifiedAt = Date(now.time - 50L * 3_600_000L))
        store(older)
        val draftExists = service72.start(AGENT_ID)!!
        assertTrue(draftExists.messages.single().text.startsWith("Brouillon en cours\n"))
        assertTrue(draftExists.messages.single().text.contains("(étape 4 sur 8)."))
        assertEquals(now, drafts[AGENT_ID]!!.modifiedAt)

        val service10 = serviceWithPolicy(10)
        store(draftFixture(OnboardingStep.FACTS, ListingType.RENTAL, modifiedAt = Date(now.time - 11L * 3_600_000L)))
        assertTrue(service10.start(AGENT_ID)!!.messages.single().text.contains("Ce brouillon a expiré."))
        assertNull(drafts[AGENT_ID])
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC6 - stale or forged resume, restart and cancel actions change nothing`() {
        for (action in listOf(OnboardingActions.RESUME, OnboardingActions.RESTART, OnboardingActions.CANCEL)) {
            assertNull(service.onAction(AGENT_ID, action))
        }
        assertEquals(ChatReply(emptyList()), service.cancel(AGENT_ID))
        assertTrue(drafts.isEmpty())

        val original = draftFixture(OnboardingStep.FACTS, ListingType.RENTAL)
        store(original)
        val photos = listOf(photo(1L, "onboarding/drafts/1/one.jpg"))
        draftPhotos[DRAFT_ID] = photos.toMutableList()
        storedFiles += photos.single().path
        val before = saveCount

        val forged = service.onAction(AGENT_ID, "forged:action")!!
        assertEquals(OnboardingCopy.roomsPrompt(), forged)
        assertEquals(before + 1, saveCount)
        val stored = drafts[AGENT_ID]!!
        assertEquals(original.copy(modifiedAt = now), stored)
        assertEquals(photos, draftPhotos[DRAFT_ID].orEmpty().toList())
        assertEquals(setOf(photos.single().path), storedFiles)

        // Another agent cannot see, resume, restart or cancel this agent's draft.
        val otherAgent = verifiedAgent.copy(id = OTHER_AGENT_ID)
        doReturn(otherAgent).whenever(agentService).findWithNeighborhoodsById(OTHER_AGENT_ID)
        for (action in listOf(OnboardingActions.RESUME, OnboardingActions.RESTART, OnboardingActions.CANCEL)) {
            assertNull(service.onAction(OTHER_AGENT_ID, action))
        }
        assertEquals(ChatReply(emptyList()), service.cancel(OTHER_AGENT_ID))
        assertEquals(original.copy(modifiedAt = now), drafts[AGENT_ID])
        assertEquals(photos, draftPhotos[DRAFT_ID].orEmpty().toList())
        verify(draftDao, never()).deleteById(any())
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC7 - no position reminder or proactive-reminder copy appears in draft lifecycle replies`() {
        val replies = mutableListOf<ChatReply>()
        replies += OnboardingCopy.entry(48)
        replies += OnboardingCopy.roomsPrompt()
        replies += ChatReply.one(
            ChatMessage(
                "${OnboardingCopy.DRAFT_META}\n${OnboardingCopy.draftExists("Location · Appartement · Yaoundé — Bastos", 4)}",
                listOf(
                    ChatButton(OnboardingCopy.REPRENDRE, action = OnboardingActions.RESUME),
                    ChatButton(OnboardingCopy.RECOMMENCER, action = OnboardingActions.RESTART),
                ),
            ),
        )
        store(draftFixture(OnboardingStep.FACTS, ListingType.RENTAL))
        replies += service.start(AGENT_ID)!!
        replies += service.onAction(AGENT_ID, OnboardingActions.RESUME)!!
        replies += service.onAction(AGENT_ID, OnboardingActions.CANCEL)!!
        store(draftFixture(OnboardingStep.FACTS, ListingType.RENTAL, modifiedAt = Date(now.time - 49L * 3_600_000L)))
        replies += service.onAction(AGENT_ID, OnboardingActions.RESUME)!!
        replies += OnboardingCopy.recap(
            draftFixture(OnboardingStep.RECAP, ListingType.RENTAL),
            "Yaoundé",
            "Bastos",
            com.wutsi.ndopify.refdata.server.service.TenantFormatter(tenant),
        )
        replies += OnboardingCopy.confirmFailed()

        val copy = replies.flatMap { reply ->
            reply.messages.flatMap { message -> listOf(message.text) + message.buttons.map { it.label } }
        }
        assertTrue(copy.isNotEmpty())
        for (text in copy) {
            for (word in listOf("/position", "rappel", "relance")) {
                assertFalse(text.contains(word, ignoreCase = true), "copy must not contain '$word': $text")
            }
        }
    }

    private fun store(draft: OnboardingDraftEntity) {
        drafts[AGENT_ID] = draft
        nextId = maxOf(nextId, (draft.id ?: 0L) + 1)
    }

    private fun photo(id: Long, path: String) = OnboardingDraftPhotoEntity(
        id = id,
        draftId = DRAFT_ID,
        path = path,
        mimeType = "image/jpeg",
        sizeBytes = 42L,
    )

    private fun OnboardingPhotoService.acceptStub(outcome: PhotoOutcome) {
        doAnswer { invocation ->
            val draft = invocation.getArgument<OnboardingDraftEntity>(0)
            if (outcome is PhotoOutcome.Accepted) {
                val id = draft.id!!
                draftPhotos.getOrPut(id) { mutableListOf() } += photo(100L, "onboarding/drafts/$id/new.jpg")
            }
            outcome
        }.whenever(this).accept(any(), any())
    }

    private fun draftFixture(
        step: OnboardingStep,
        listingType: ListingType = ListingType.RENTAL,
        modifiedAt: Date = oldActive,
    ): OnboardingDraftEntity {
        val sale = listingType == ListingType.SALE
        return OnboardingDraftEntity(
            id = DRAFT_ID,
            agentId = AGENT_ID,
            step = step,
            listingType = listingType,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = if (sale) PropertyType.HOUSE else PropertyType.APARTMENT,
            cityId = if (sale) DOUALA_ID else YAOUNDE_ID,
            neighborhoodId = if (sale) BONAPRISO_ID else BASTOS_ID,
            rooms = "3",
            bathrooms = 2,
            area = 120,
            price = if (sale) 45_000_000L else 150_000L,
            securityDeposit = if (sale) null else 2,
            advanceRent = if (sale) null else 1,
            leaseTerm = if (sale) null else 12,
            availableFrom = if (sale) null else LocalDate.of(2027, 1, 15),
            ownerFirstName = "Étienne",
            ownerLastName = "Nkoulou",
            ownerEmail = "etienne.nkoulou@exemple.test",
            ownerWhatsapp = "+237690000042",
            createdAt = oldActive,
            modifiedAt = modifiedAt,
        )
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
