package com.wutsi.ndopify.onboarding.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.onboarding.server.conversation.AvailabilityChoice
import com.wutsi.ndopify.onboarding.server.conversation.ChatButton
import com.wutsi.ndopify.onboarding.server.conversation.ChatMessage
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingAmenity
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingEdit
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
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
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.mockito.Mockito.verifyNoInteractions
import java.text.Normalizer
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OnboardingSaleConversationServiceTest {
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

    private val yaounde = city(YAOUNDE_ID, "Yaoundé")
    private val douala = city(DOUALA_ID, "Douala")
    private val bastos = neighbourhood(BASTOS_ID, YAOUNDE_ID, "Bastos")
    private val biyemAssi = neighbourhood(BIYEM_ASSI_ID, YAOUNDE_ID, "Biyem-Assi")
    private val nlongkak = neighbourhood(NLONGKAK_ID, YAOUNDE_ID, "Nlongkak")
    private val akwa = neighbourhood(AKWA_ID, DOUALA_ID, "Akwa")
    private val bonanjo = neighbourhood(BONANJO_ID, DOUALA_ID, "Bonanjo")
    private val bonapriso = neighbourhood(BONAPRISO_ID, DOUALA_ID, "Bonapriso")

    private val locations = listOf(
        LocationEntity(id = 1L, type = LocationType.COUNTRY, name = "Cameroun", asciiName = "Cameroun", country = "CM"),
        yaounde,
        douala,
        bastos,
        biyemAssi,
        nlongkak,
        akwa,
        bonanjo,
        bonapriso,
    )

    private val cityList = listOf(douala, yaounde)
    private val yaoundeNeighbourhoods = listOf(bastos, biyemAssi, nlongkak)
    private val doualaNeighbourhoods = listOf(akwa, bonanjo, bonapriso)
    private val coveredYaounde = listOf(bastos, biyemAssi, nlongkak)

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
        neighborhoodIds = listOf(BASTOS_ID, BIYEM_ASSI_ID, NLONGKAK_ID),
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

    @BeforeTest
    fun setUp() {
        TenantContext.set(TENANT_ID)
        drafts.clear()
        nextId = 1L
        saveCount = 0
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
            Unit
        }.whenever(draftDao).deleteById(any())
        stubLocations()
    }

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
    }

    @Test
    fun `AC1 - start asks Location ou vente and keeps a transaction draft`() {
        val reply = service.start(AGENT_ID)

        assertEquals(OnboardingCopy.entry(48), reply)
        assertEquals(2, reply.messages.size)
        assertEquals("Ajouter un bien\n" + OnboardingCopy.intro(48), reply.messages[0].text)
        assertEquals(
            "Ajouter un bien\n" +
                "Enregistrez le mandat d'un bien que vous gérez déjà pour un client. Votre client n'a rien à signer.\n\n" +
                "Vos réponses sont conservées 48 h ; envoyez /annuler pour effacer.",
            reply.messages[0].text,
        )
        assertEquals(
            "Étape 1 sur 8 · Transaction\nLocation ou vente ?",
            reply.messages[1].text,
        )
        assertEquals(
            listOf("Location", "Vente"),
            reply.messages[1].buttons.map { it.label },
        )
        assertEquals(
            listOf(
                OnboardingActions.transaction(ListingType.RENTAL),
                OnboardingActions.transaction(ListingType.SALE),
            ),
            reply.messages[1].buttons.map { it.action },
        )

        val draft = assertNotNull(drafts[AGENT_ID])
        assertNotNull(draft.id)
        assertEquals(AGENT_ID, draft.agentId)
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
        assertEquals(now, draft.createdAt)
        assertEquals(now, draft.modifiedAt)
        assertEquals(1, saveCount)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC1 - tapping Location keeps the rental path and tapping Vente enters the sale path`() {
        service.start(AGENT_ID)
        val rental = service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.RENTAL))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.categoryPrompt(), "Location"), rental)
        assertEquals("Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?", rental.messages.single().text)
        var draft = drafts[AGENT_ID]!!
        assertEquals(ListingType.RENTAL, draft.listingType)
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, draft.step)
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL),
                "Résidentiel",
            ),
            service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL)),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_TYPE, draft.step)
        assertEquals("Étape 2 sur 8 · Type de bien\nQuel type de bien ?", service.onAction(AGENT_ID, "unknown")!!.messages.single().text)

        service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.APARTMENT))
        service.onAction(AGENT_ID, OnboardingActions.city(YAOUNDE_ID))
        service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BASTOS_ID))
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.bathroomsPrompt(), OnboardingCopy.SKIP_LABEL),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.areaPrompt(), OnboardingCopy.SKIP_LABEL),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.furniturePrompt(), OnboardingCopy.SKIP_LABEL),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, drafts[AGENT_ID]!!),
                OnboardingCopy.SKIP_LABEL,
            ),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ELECTRICITY, drafts[AGENT_ID]!!),
                OnboardingCopy.SKIP_LABEL,
            ),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ACCESS, drafts[AGENT_ID]!!),
                OnboardingCopy.SKIP_LABEL,
            ),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.rentPrompt(formatter), OnboardingCopy.SKIP_LABEL),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(ListingType.RENTAL, draft.listingType)
        assertEquals(OnboardingStep.RENT, draft.step)

        val existing = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.START))
        assertEquals("Brouillon en cours", existing.messages.single().text.lines().first())
        assertEquals(
            listOf(
                ChatButton("Reprendre", action = OnboardingActions.RESUME),
                ChatButton("Recommencer", action = OnboardingActions.RESTART),
            ),
            existing.messages.single().buttons,
        )
        val restarted = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.RESTART))
        assertEquals(ChatMessage(OnboardingCopy.draftDiscarded()), restarted.messages[0])
        assertEquals(OnboardingCopy.transactionPrompt().messages.single(), restarted.messages[1])
        val sale = service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.SALE))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.categoryPrompt(), "Vente"), sale)
        draft = drafts[AGENT_ID]!!
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, draft.step)
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.SALE),
                "Résidentiel",
            ),
            service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL)),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_TYPE, draft.step)

        service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.HOUSE))
        service.onAction(AGENT_ID, OnboardingActions.city(YAOUNDE_ID))
        service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BASTOS_ID))
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.bathroomsPrompt(), OnboardingCopy.SKIP_LABEL),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.areaPrompt(), OnboardingCopy.SKIP_LABEL),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.furniturePrompt(), OnboardingCopy.SKIP_LABEL),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, drafts[AGENT_ID]!!),
                OnboardingCopy.SKIP_LABEL,
            ),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ELECTRICITY, drafts[AGENT_ID]!!),
                OnboardingCopy.SKIP_LABEL,
            ),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ACCESS, drafts[AGENT_ID]!!),
                OnboardingCopy.SKIP_LABEL,
            ),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.salePricePrompt(formatter), OnboardingCopy.SKIP_LABEL),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(OnboardingStep.SALE_PRICE, draft.step)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC1 - tapping Vente asks the category question before the sale type question`() {
        service.start(AGENT_ID)
        val category = service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.SALE))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.categoryPrompt(), "Vente"), category)
        assertEquals(
            "Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?",
            category.messages.single().text,
        )
        assertEquals(listOf("Résidentiel", "Commercial"), category.messages.single().buttons.map { it.label })
        var draft = drafts[AGENT_ID]!!
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, draft.step)
        assertNull(draft.propertyCategory)
        assertNull(draft.propertyType)

        val type = service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL))!!
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.SALE), "Résidentiel"),
            type,
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_TYPE, draft.step)
        assertEquals(PropertyCategory.RESIDENTIAL, draft.propertyCategory)
        assertEquals(ListingType.SALE, draft.listingType)
        assertNull(draft.propertyType)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC2 - the sale branch offers the category's sale types and rejects Chambre and cross-category types`() {
        service.start(AGENT_ID)
        service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.SALE))
        val residential = service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL))!!
        assertEquals(
            listOf("Appartement", "Villa, maison", "Studio", "Duplex", "Terrain", "Retour"),
            residential.messages.single().buttons.map { it.label },
        )
        assertEquals(
            listOf(
                OnboardingActions.type(PropertyType.APARTMENT),
                OnboardingActions.type(PropertyType.HOUSE),
                OnboardingActions.type(PropertyType.STUDIO),
                OnboardingActions.type(PropertyType.DUPLEX),
                OnboardingActions.type(PropertyType.LAND),
                OnboardingActions.TYPE_BACK,
            ),
            residential.messages.single().buttons.map { it.action },
        )
        assertEquals(
            OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.SALE),
            service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.ROOM)),
        )
        assertEquals(
            OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.SALE),
            service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.OFFICE)),
        )
        assertEquals(
            OnboardingCopy.categoryPrompt(),
            service.onAction(AGENT_ID, OnboardingActions.TYPE_BACK),
        )
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, drafts[AGENT_ID]!!.step)
        assertNull(drafts[AGENT_ID]!!.propertyCategory)
        assertNull(drafts[AGENT_ID]!!.propertyType)

        val commercial = service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.COMMERCIAL))!!
        assertEquals(
            listOf(
                "Bureau",
                "Boutique, local commercial",
                "Entrepôt, local industriel",
                "Terrain",
                "Immeuble entier",
                "Retour",
            ),
            commercial.messages.single().buttons.map { it.label },
        )
        val selected = service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.BUILDING))!!
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.cityPrompt(YAOUNDE_ID, "Yaoundé"), "Immeuble entier"),
            selected,
        )
        val draft = drafts[AGENT_ID]!!
        assertEquals(PropertyCategory.COMMERCIAL, draft.propertyCategory)
        assertEquals(PropertyType.BUILDING, draft.propertyType)
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(OnboardingStep.CITY, draft.step)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC1 - a stale or unknown transaction action re-asks without changing the draft`() {
        service.start(AGENT_ID)
        val atStart = drafts[AGENT_ID]!!
        val saves = saveCount

        for (action in listOf(
            OnboardingActions.type(PropertyType.APARTMENT),
            OnboardingActions.city(YAOUNDE_ID),
            "transaction:UNKNOWN",
            "transaction:OTHER",
            OnboardingActions.CONFIRM,
            "unknown",
        )) {
            assertEquals(OnboardingCopy.transactionPrompt(), service.onAction(AGENT_ID, action))
        }
        assertEquals(saves + 6, saveCount)
        assertEquals(atStart, drafts[AGENT_ID])
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC2 - the sale branch reuses type, city, neighbourhood and key facts rules`() {
        service.start(AGENT_ID)
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.categoryPrompt(), "Vente"),
            service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.SALE)),
        )
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.SALE),
                "Résidentiel",
            ),
            service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL)),
        )
        val atType = saveCount
        assertEquals(
            OnboardingCopy.typeInvalidPrompt(PropertyCategory.RESIDENTIAL, ListingType.SALE),
            service.onText(AGENT_ID, "Appartement"),
        )
        assertEquals(
            OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.SALE),
            service.onAction(AGENT_ID, "unknown"),
        )
        assertEquals(atType + 2, saveCount)
        assertEquals(OnboardingStep.PROPERTY_TYPE, drafts[AGENT_ID]!!.step)

        assertEquals(
            OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.SALE),
            service.onAction(AGENT_ID, "type:type-more"),
        )
        val otherType = service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.DUPLEX))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.cityPrompt(YAOUNDE_ID, "Yaoundé"), "Duplex"), otherType)
        var draft = drafts[AGENT_ID]!!
        assertEquals(PropertyType.DUPLEX, draft.propertyType)
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(OnboardingStep.CITY, draft.step)

        val atCity = saveCount
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.CITY_NO_MATCH)),
            service.onText(AGENT_ID, "Garoua"),
        )
        assertEquals(atCity + 1, saveCount)
        assertEquals(OnboardingStep.CITY, drafts[AGENT_ID]!!.step)

        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.neighbourhoodSectorPrompt("Yaoundé", coveredYaounde), "Yaoundé"),
            service.onAction(AGENT_ID, OnboardingActions.city(YAOUNDE_ID)),
        )
        assertEquals(OnboardingStep.NEIGHBOURHOOD_SECTOR, drafts[AGENT_ID]!!.step)
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.neighbourhoodOtherPrompt("Yaoundé", 3, yaoundeNeighbourhoods),
                "Autre quartier",
            ),
            service.onAction(AGENT_ID, OnboardingActions.NEIGHBOURHOOD_OTHER),
        )
        assertEquals(OnboardingStep.NEIGHBOURHOOD_LIST, drafts[AGENT_ID]!!.step)

        val atList = saveCount
        val listPrompt = OnboardingCopy.neighbourhoodOtherPrompt("Yaoundé", 3, yaoundeNeighbourhoods)
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.NEIGHBOURHOOD_NO_MATCH)),
            service.onText(AGENT_ID, "zz"),
        )
        assertEquals(
            OnboardingCopy.neighbourhoodSearchPrompt("Yaoundé", "ba", listOf(bastos)),
            service.onText(AGENT_ID, "ba"),
        )
        assertEquals(
            listPrompt,
            service.onAction(AGENT_ID, OnboardingActions.neighbourhood(AKWA_ID)),
        )
        assertEquals(atList + 3, saveCount)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_LIST, drafts[AGENT_ID]!!.step)

        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.roomsPrompt(), "Bastos"),
            service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BASTOS_ID)),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(BASTOS_ID, draft.neighborhoodId)
        assertEquals(OnboardingStep.FACTS, draft.step)

        service.onAction(AGENT_ID, OnboardingActions.RESTART)
        service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.SALE))
        service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL))
        service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.HOUSE))
        service.onAction(AGENT_ID, OnboardingActions.CITY_OTHER)
        val doualaReply = service.onText(AGENT_ID, " douala ")!!
        assertEquals(OnboardingCopy.neighbourhoodCityPrompt("Douala", 3, doualaNeighbourhoods), doualaReply)
        draft = drafts[AGENT_ID]!!
        assertEquals(DOUALA_ID, draft.cityId)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_LIST, draft.step)
        val atDoualaList = saveCount
        assertEquals(
            OnboardingCopy.neighbourhoodSearchPrompt("Douala", "bo", listOf(bonanjo, bonapriso)),
            service.onText(AGENT_ID, "bo"),
        )
        assertEquals(atDoualaList + 1, saveCount)
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.roomsPrompt(), "Bonapriso"),
            service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BONAPRISO_ID)),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(BONAPRISO_ID, draft.neighborhoodId)
        assertEquals(OnboardingStep.FACTS, draft.step)

        val atFacts = saveCount
        assertEquals(OnboardingCopy.roomsPrompt(), service.onText(AGENT_ID, "j'ai trois pièces peut-être"))
        assertEquals(atFacts + 1, saveCount)
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.bathroomsPrompt(), "3"),
            service.onAction(AGENT_ID, OnboardingActions.rooms("3")),
        )
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.areaPrompt(), "2"),
            service.onAction(AGENT_ID, OnboardingActions.bathrooms(2)),
        )
        val furniture = service.onText(AGENT_ID, "120")!!
        assertEquals(OnboardingCopy.furniturePrompt(), furniture)
        draft = drafts[AGENT_ID]!!
        assertEquals("3", draft.rooms)
        assertEquals(2, draft.bathrooms)
        assertEquals(120, draft.area)
        assertEquals(OnboardingStep.FURNITURE, draft.step)
        assertEquals(ListingType.SALE, draft.listingType)

        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, drafts[AGENT_ID]!!),
                OnboardingCopy.SKIP_LABEL,
            ),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ELECTRICITY, drafts[AGENT_ID]!!),
                OnboardingCopy.SKIP_LABEL,
            ),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ACCESS, drafts[AGENT_ID]!!),
                OnboardingCopy.SKIP_LABEL,
            ),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        val saleNext = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        assertEquals("Réponse : Passer", saleNext.answerLine)
        assertEquals(OnboardingCopy.salePricePrompt(formatter).messages, saleNext.messages)
        assertFalse(saleNext == OnboardingCopy.rentPrompt(formatter))
        assertEquals("Étape 5 sur 8 · Prix de vente\nQuel est le prix de vente ? Ex. : 45M FCFA", saleNext.messages.single().text)
        draft = drafts[AGENT_ID]!!
        assertEquals("3", draft.rooms)
        assertEquals(2, draft.bathrooms)
        assertEquals(120, draft.area)
        assertEquals(OnboardingStep.SALE_PRICE, draft.step)
        assertEquals(ListingType.SALE, draft.listingType)

        service.onAction(AGENT_ID, OnboardingActions.RESTART)
        service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.SALE))
        service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL))
        service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.HOUSE))
        service.onAction(AGENT_ID, OnboardingActions.city(YAOUNDE_ID))
        service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BASTOS_ID))
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.bathroomsPrompt(), OnboardingCopy.SKIP_LABEL),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.areaPrompt(), OnboardingCopy.SKIP_LABEL),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.furniturePrompt(), OnboardingCopy.SKIP_LABEL),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, drafts[AGENT_ID]!!),
                OnboardingCopy.SKIP_LABEL,
            ),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ELECTRICITY, drafts[AGENT_ID]!!),
                OnboardingCopy.SKIP_LABEL,
            ),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ACCESS, drafts[AGENT_ID]!!),
                OnboardingCopy.SKIP_LABEL,
            ),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        val skipped = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        assertEquals("Réponse : Passer", skipped.answerLine)
        assertEquals(OnboardingCopy.salePricePrompt(formatter).messages, skipped.messages)
        draft = drafts[AGENT_ID]!!
        assertNull(draft.rooms)
        assertNull(draft.bathrooms)
        assertNull(draft.area)
        assertEquals(OnboardingStep.SALE_PRICE, draft.step)
        assertEquals(ListingType.SALE, draft.listingType)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC3 - sale price accepts plain, spaced, compact and tenant-currency forms and advances to the owner`() {
        val forms = listOf(
            "45 000 000" to 45_000_000L,
            "45M" to 45_000_000L,
            "45 000 000 FCFA" to 45_000_000L,
        )
        for ((input, expected) in forms) {
            storeDraft(OnboardingStep.SALE_PRICE)
            val saves = saveCount
            val reply = service.onText(AGENT_ID, input)!!
            assertEquals(ChatReply.one(OnboardingCopy.ownerFirstNamePrompt(formatter)), reply)
            assertEquals(
                "Étape 6 sur 8 · Propriétaire\nPrénom du propriétaire :",
                reply.messages.single().text,
            )
            val draft = drafts[AGENT_ID]!!
            assertEquals(expected, draft.price)
            assertEquals(OnboardingStep.OWNER_FIRST_NAME, draft.step)
            assertEquals(ListingType.SALE, draft.listingType)
            assertEquals(now, draft.modifiedAt)
            assertEquals(saves + 1, saveCount)
        }

        val invalid = listOf(
            "45 millions" to OnboardingCopy.salePriceInvalid(formatter),
            "45 000 000 EUR" to OnboardingCopy.rentForeignCurrencyMessage(formatter),
            "500 000" to OnboardingCopy.salePriceBelowMinimum(formatter),
            "0" to OnboardingCopy.salePriceInvalid(formatter),
        )
        for ((input, message) in invalid) {
            storeDraft(OnboardingStep.SALE_PRICE)
            val draft = drafts[AGENT_ID]!!
            val saves = saveCount
            val reply = service.onText(AGENT_ID, input)!!
            assertEquals(ChatReply.one(ChatMessage(message)), reply)
            assertEquals(message, reply.messages.single().text)
            assertTrue(reply.messages.single().buttons.isEmpty())
            assertEquals(saves + 1, saveCount)
            val stored = drafts[AGENT_ID]!!
            assertEquals(now, stored.modifiedAt)
            assertNull(stored.price)
            assertEquals(OnboardingStep.SALE_PRICE, stored.step)
            assertEquals(draft.ownerEmail, stored.ownerEmail)
        }
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC5 - the sale owner WhatsApp shows the national example and accepts a number without country code`() {
        saleDraft(OnboardingStep.OWNER_EMAIL)

        val question = service.onText(AGENT_ID, "etienne.nkoulou@exemple.test")
        assertEquals(ChatReply.one(OnboardingCopy.ownerWhatsappPrompt(formatter)), question)
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\nNuméro WhatsApp du propriétaire : Ex. : 6 7\u20601 2\u20603 4\u20605 6\u20607",
            question!!.messages.single().text,
        )

        val invalid = service.onText(AGENT_ID, "abc")
        assertEquals(ChatReply.one(ChatMessage(OnboardingCopy.whatsappInvalidMessage(formatter))), invalid)
        assertEquals(
            "Ce numéro n'est pas un numéro mobile valide. Exemple : 6 7\u20601 2\u20603 4\u20605 6\u20607",
            invalid!!.messages.single().text,
        )

        val photoPrompt = service.onText(AGENT_ID, "6 90 00 01 17")
        assertEquals(OnboardingCopy.photosPrompt(), photoPrompt)
        var draft = drafts[AGENT_ID]!!
        assertEquals("+237690000117", draft.ownerWhatsapp)
        assertEquals(OnboardingStep.PHOTOS, draft.step)

        val recap = service.onAction(AGENT_ID, OnboardingActions.SKIP)!!
        assertTrue(recap.messages[1].text.contains("Numéro WhatsApp : +237 6 90 00 01 17"))
        assertTrue(recap.messages[1].text.contains("Transaction : Vente"))
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC4 - the sale recap lists sale answers and the attestation without rental lines and creates nothing`() {
        saleDraft(
            OnboardingStep.OWNER_WHATSAPP,
            rooms = null,
            bathrooms = null,
            area = null,
        )

        val photoPrompt = service.onText(AGENT_ID, "+237 6 90 00 00 42")
        assertEquals(OnboardingCopy.photosPrompt(), photoPrompt)
        assertEquals(OnboardingStep.PHOTOS, drafts[AGENT_ID]!!.step)
        val reply = service.onAction(AGENT_ID, OnboardingActions.SKIP)!!

        assertNotNull(reply)
        assertEquals(3, reply.messages.size)
        assertEquals(ChatMessage(OnboardingCopy.PHOTOS_NONE), reply.messages[0])
        assertEquals(
            listOf(
                "Récapitulatif",
                "Bien",
                "Transaction : Vente",
                "Type de bien : Villa, maison",
                "Ville : Douala",
                "Quartier : Bonapriso",
                "Informations clés : Non renseignées",
                "Équipements : Non renseignés",
                "Prix de vente : 45M FCFA",
                "Propriétaire",
                "Prénom : Étienne",
                "Nom : Nkoulou",
                "E-mail : etienne.nkoulou@exemple.test",
                "Numéro WhatsApp : +237 6 90 00 00 42",
                "Photos",
                "Photos : Aucune",
            ).joinToString("\n"),
            reply.messages[1].text,
        )
        assertTrue(reply.messages[1].buttons.isEmpty())
        assertEquals(
            "En appuyant sur Confirmer, vous attestez :\n" +
                "Je confirme avoir l'accord de mon client pour enregistrer ce mandat.",
            reply.messages[2].text,
        )
        assertEquals(
            listOf(
                ChatButton("Confirmer", action = OnboardingActions.CONFIRM),
                ChatButton("Modifier", action = OnboardingActions.MODIFY),
                ChatButton("Annuler", action = OnboardingActions.CANCEL),
            ),
            reply.messages[2].buttons,
        )
        val fullCopy = reply.messages.joinToString("\n") { it.text } +
            reply.messages.flatMap { it.buttons }.joinToString("\n") { it.label }
        for (absent in listOf(
            "Loyer",
            "Dépôt de garantie",
            "Avance",
            "Durée du bail",
            "Disponible à partir du",
        )) {
            assertFalse(fullCopy.contains(absent, ignoreCase = true), "sale recap must not contain '$absent'")
        }

        val draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(45_000_000L, draft.price)
        assertEquals(now, draft.modifiedAt)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC7 - sale handoff names Vente and keeps the mandate link and add-another button`() {
        saleDraft(OnboardingStep.RECAP)
        val created = OnboardingCreationService.Created(
            customer = CustomerEntity(id = 5L),
            mandate = MandateEntity(id = 9L),
            listing = ListingEntity(id = 11L),
        )
        doReturn(created)
            .whenever(creationService)
            .create(verifiedAgent, tenant, 1L, "TELEGRAM")
        val saves = saveCount

        val reply = service.onAction(AGENT_ID, OnboardingActions.CONFIRM)!!

        assertEquals(
            OnboardingCopy.handoff(
                PropertyType.HOUSE,
                "Bonapriso",
                9L,
                tenant.partnerCentralUrl,
                ListingType.SALE,
            ),
            reply,
        )
        val message = reply.messages.single()
        assertEquals(
            "Mandat créé.\n" +
                "Villa, maison, Bonapriso · Vente\n" +
                "Le mandat est actif, le propriétaire est enregistré et l'annonce est en brouillon " +
                "jusqu'à sa soumission pour vérification.\n" +
                OnboardingCopy.POSITION_REMINDER,
            message.text,
        )
        assertEquals(
            listOf(
                ChatButton("Voir le mandat", url = "https://npc.example/mandates/9"),
                ChatButton("Ajouter un autre bien", action = OnboardingActions.START),
            ),
            message.buttons,
        )
        assertTrue(message.text.contains(OnboardingCopy.POSITION_REMINDER))
        verify(creationService).create(verifiedAgent, tenant, 1L, "TELEGRAM")
        assertEquals(saves, saveCount)
        assertEquals(OnboardingStep.RECAP, drafts[AGENT_ID]!!.step)
        assertFalse(drafts[AGENT_ID]!!.editing)

        rentalDraft(OnboardingStep.RECAP)
        val rentalReply = service.onAction(AGENT_ID, OnboardingActions.CONFIRM)!!
        assertEquals(
            OnboardingCopy.handoff(
                PropertyType.APARTMENT,
                "Bastos",
                9L,
                tenant.partnerCentralUrl,
                ListingType.RENTAL,
            ),
            rentalReply,
        )
        assertTrue(rentalReply.messages.single().text.contains("Appartement, Bastos · Location"))
        verify(creationService, times(2)).create(verifiedAgent, tenant, 1L, "TELEGRAM")
    }

    @Test
    fun `AC2 - sale choice actions carry the tapped button label in answerLine`() {
        service.start(AGENT_ID)
        val vente = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.SALE)))
        assertEquals("Réponse : Vente", vente.answerLine)
        assertEquals(OnboardingCopy.categoryPrompt().messages, vente.messages)

        val residential = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL)))
        assertEquals("Réponse : Résidentiel", residential.answerLine)
        val house = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.HOUSE)))
        assertEquals("Réponse : Villa, maison", house.answerLine)
        assertEquals("Réponse : Yaoundé", assertNotNull(service.onAction(AGENT_ID, OnboardingActions.city(YAOUNDE_ID))).answerLine)
        assertEquals(
            "Réponse : Bastos",
            assertNotNull(service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BASTOS_ID))).answerLine,
        )

        rentalDraft(OnboardingStep.AVAILABILITY)
        val availability = assertNotNull(
            service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.ONE_MONTH)),
        )
        assertEquals("Réponse : 1 mois", availability.answerLine)
        assertEquals(
            ChatReply.one(OnboardingCopy.ownerFirstNamePrompt(formatter, LocalDate.of(2027, 1, 18))).messages,
            availability.messages,
        )

        saleDraft(OnboardingStep.EDIT_PICKER)
        val salePrice = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.SALE_PRICE)))
        assertEquals("Réponse : Prix de vente", salePrice.answerLine)
    }

    @Test
    fun `AC1 - a house sale asks Meuble after the area and then Eau, Electricite and Acces before the sale price`() {
        toSaleArea(PropertyType.HOUSE)

        val prompt = assertNotNull(service.onText(AGENT_ID, "120"))
        assertEquals(OnboardingCopy.furniturePrompt(), prompt)
        assertEquals(
            "Étape 4 sur 8 · Informations clés (optionnel)\nMeublé\u00A0?",
            prompt.messages.single().text,
        )
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.FURNITURE, draft.step)
        assertEquals(120, draft.area)

        val chosen = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.furniture(FurnitureType.UNFURNISHED)))
        assertEquals("Réponse : Non meublé", chosen.answerLine)
        draft = drafts[AGENT_ID]!!
        assertEquals(FurnitureType.UNFURNISHED, draft.furnitureType)
        assertEquals(OnboardingStep.AMENITIES_WATER, draft.step)
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, draft).messages, chosen.messages)

        val electricity = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.AMENITIES_ELECTRICITY, draft.step)
        assertEquals("Réponse : Passer", electricity.answerLine)
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ELECTRICITY, draft).messages, electricity.messages)

        val access = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.AMENITIES_ACCESS, draft.step)
        assertEquals("Réponse : Passer", access.answerLine)

        val price = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        assertEquals("Réponse : Passer", price.answerLine)
        assertEquals(OnboardingCopy.salePricePrompt(formatter).messages, price.messages)
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.SALE_PRICE, draft.step)
        assertEquals(ListingType.SALE, draft.listingType)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC2 - sale water toggles edit the prompt in place and Valider answers the selection before electricity`() {
        storeDraft(OnboardingStep.AMENITIES_WATER)

        val ticked = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.amenity(OnboardingAmenity.WATER_TANK)))
        assertTrue(ticked.inPlace)
        assertNull(ticked.answerLine)
        var draft = drafts[AGENT_ID]!!
        assertTrue(draft.waterTank)
        assertEquals("✓ Citerne", ticked.messages.single().buttons[2].label)
        assertEquals("Valider", ticked.messages.single().buttons.last().label)
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, draft).messages, ticked.messages)

        val validated = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.VALIDATE))
        assertFalse(validated.inPlace)
        assertEquals("Réponse : Citerne", validated.answerLine)
        draft = drafts[AGENT_ID]!!
        assertTrue(draft.waterTank)
        assertEquals(OnboardingStep.AMENITIES_ELECTRICITY, draft.step)
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ELECTRICITY, draft).messages, validated.messages)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC3 - sale electricity toggles in place and Passer with nothing ticked moves on to Acces`() {
        storeDraft(OnboardingStep.AMENITIES_ELECTRICITY)
        val passed = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        assertEquals("Réponse : Passer", passed.answerLine)
        assertEquals(
            "Étape 4 sur 8 · Équipements (optionnel)\nComment accède-t-on au bien\u00A0?",
            passed.messages.single().text,
        )
        assertEquals(OnboardingStep.AMENITIES_ACCESS, drafts[AGENT_ID]!!.step)

        storeDraft(OnboardingStep.AMENITIES_ELECTRICITY)
        val ticked = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.amenity(OnboardingAmenity.ELECTRICITY_METER)))
        assertTrue(ticked.inPlace)
        assertNull(ticked.answerLine)
        var draft = drafts[AGENT_ID]!!
        assertTrue(draft.electricityMeter)
        assertEquals("✓ Compteur électrique", ticked.messages.single().buttons.first().label)
        assertEquals("Valider", ticked.messages.single().buttons.last().label)

        val validated = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.VALIDATE))
        assertEquals("Réponse : Compteur électrique", validated.answerLine)
        draft = drafts[AGENT_ID]!!
        assertTrue(draft.electricityMeter)
        assertEquals(OnboardingStep.AMENITIES_ACCESS, draft.step)
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ACCESS, draft).messages, validated.messages)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC4 - sale Acces sets one, clears the others and leads to the sale price`() {
        storeDraft(OnboardingStep.AMENITIES_ACCESS) { copy(roadPaved = true) }

        val chosen = assertNotNull(
            service.onAction(AGENT_ID, OnboardingActions.amenity(OnboardingAmenity.TRACK_ACCESSIBLE_BY_CAR)),
        )

        assertEquals("Réponse : Piste accessible en voiture", chosen.answerLine)
        assertEquals(OnboardingCopy.salePricePrompt(formatter).messages, chosen.messages)
        var draft = drafts[AGENT_ID]!!
        assertFalse(draft.roadPaved)
        assertTrue(draft.trackAccessibleByCar)
        assertFalse(draft.trackInaccessibleByCar)
        assertEquals(OnboardingStep.SALE_PRICE, draft.step)

        storeDraft(OnboardingStep.AMENITIES_ACCESS) { copy(roadPaved = true) }
        val skipped = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        assertEquals("Réponse : Passer", skipped.answerLine)
        assertEquals(OnboardingCopy.salePricePrompt(formatter).messages, skipped.messages)
        draft = drafts[AGENT_ID]!!
        assertFalse(draft.roadPaved)
        assertFalse(draft.trackAccessibleByCar)
        assertFalse(draft.trackInaccessibleByCar)
        assertEquals(OnboardingStep.SALE_PRICE, draft.step)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC5 - a building sale skips the four questions and asks the sale price after the area`() {
        toSaleArea(PropertyType.BUILDING, PropertyCategory.COMMERCIAL)

        val reply = assertNotNull(service.onText(AGENT_ID, "200"))

        assertEquals(OnboardingCopy.salePricePrompt(formatter), reply)
        assertNull(reply.answerLine)
        val draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.SALE_PRICE, draft.step)
        assertEquals(PropertyType.BUILDING, draft.propertyType)
        assertEquals(ListingType.SALE, draft.listingType)
        assertNull(draft.furnitureType)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC5 - a residential land sale asks the amenities but not Meuble`() {
        toSaleArea(PropertyType.LAND)

        val reply = assertNotNull(service.onText(AGENT_ID, "500"))

        val draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.AMENITIES_WATER, draft.step)
        assertNull(draft.furnitureType)
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, draft), reply)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC6 - the sale recap shows the furnishing and amenity lines and the Equipements edit walk returns Equipements mis a jour`() {
        saleDraft(OnboardingStep.RECAP)
        drafts[AGENT_ID] = drafts[AGENT_ID]!!.copy(
            furnitureType = FurnitureType.FULLY_FURNISHED,
            waterMeter = true,
            waterWell = true,
            electricityMeter = true,
            generatorSet = true,
            roadPaved = true,
        )
        val recap = assertNotNull(service.onText(AGENT_ID, "bonjour"))
        val text = recap.messages.first().text
        assertTrue(text.contains("Meublé : Meublé"))
        assertTrue(text.contains("Eau : Compteur d'eau, Forage"))
        assertTrue(text.contains("Électricité : Compteur électrique, Groupe électrogène"))
        assertTrue(text.contains("Accès : Route bitumée"))

        val picker = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.MODIFY))
        val labels = picker.messages.single().buttons.map { it.label }
        assertEquals("Équipements", labels[labels.indexOf("Informations clés") + 1])

        val water = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.AMENITIES)))
        assertEquals("Réponse : Équipements", water.answerLine)
        assertEquals(
            listOf("✓ Compteur d'eau", "Compteur d'eau individuel", "Citerne", "✓ Forage", "Valider"),
            water.messages.single().buttons.map { it.label },
        )
        val electricity = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.VALIDATE))
        assertEquals("Réponse : Compteur d'eau, Forage", electricity.answerLine)
        val access = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.VALIDATE))
        assertEquals("Réponse : Compteur électrique, Groupe électrogène", access.answerLine)
        val done = assertNotNull(
            service.onAction(AGENT_ID, OnboardingActions.amenity(OnboardingAmenity.TRACK_INACCESSIBLE_BY_CAR)),
        )
        assertEquals("Réponse : Piste accessible à pied seulement", done.answerLine)
        assertEquals(3, done.messages.size)
        assertEquals(OnboardingCopy.AMENITIES_UPDATED, done.messages[0].text)
        assertTrue(done.messages[1].text.contains("Meublé : Meublé"))
        assertTrue(done.messages[1].text.contains("Accès : Piste accessible à pied seulement"))
        assertFalse(done.messages[1].text.contains("Route bitumée"))
        val draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        assertFalse(draft.roadPaved)
        assertTrue(draft.trackInaccessibleByCar)
        assertTrue(draft.waterWell)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC6 - a building sale hides Equipements from the picker and refuses an edit of it`() {
        storeDraft(OnboardingStep.RECAP) {
            copy(propertyCategory = PropertyCategory.COMMERCIAL, propertyType = PropertyType.BUILDING)
        }

        val picker = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.MODIFY))
        assertEquals(OnboardingCopy.editPickerPrompt(ListingType.SALE, amenities = false), picker)
        assertFalse(picker.messages.single().buttons.any { it.label == "Équipements" })
        val atPicker = drafts[AGENT_ID]!!
        val saves = saveCount

        val refused = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.AMENITIES)))

        assertEquals(OnboardingCopy.editPickerPrompt(ListingType.SALE, amenities = false), refused)
        assertNull(refused.answerLine)
        assertEquals(saves + 1, saveCount)
        assertEquals(atPicker, drafts[AGENT_ID])
        assertEquals(OnboardingStep.EDIT_PICKER, drafts[AGENT_ID]!!.step)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC6 - editing the type to a building sale drops the furnishing and amenity lines from the recap`() {
        saleDraft(OnboardingStep.RECAP)
        drafts[AGENT_ID] = drafts[AGENT_ID]!!.copy(
            furnitureType = FurnitureType.FULLY_FURNISHED,
            waterMeter = true,
            roadPaved = true,
        )
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.TYPE))
        service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.COMMERCIAL))

        val done = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.BUILDING)))

        assertEquals(OnboardingCopy.UPDATED, done.messages[0].text)
        val text = done.messages[1].text
        assertFalse(text.contains("Meublé"))
        assertFalse(text.contains("Équipements"))
        assertFalse(text.contains("Eau :"))
        assertEquals(OnboardingStep.RECAP, drafts[AGENT_ID]!!.step)
        assertFalse(drafts[AGENT_ID]!!.editing)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC8 - sale resume keeps the ticks and a typed answer at Eau and Electricite is refused without saving`() {
        storeDraft(OnboardingStep.AMENITIES_WATER) { copy(waterMeter = true) }
        val resumed = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.RESUME))
        assertEquals("Réponse : Reprendre", resumed.answerLine)
        assertEquals(
            listOf("✓ Compteur d'eau", "Compteur d'eau individuel", "Citerne", "Forage", "Valider"),
            resumed.messages.single().buttons.map { it.label },
        )
        val atWater = drafts[AGENT_ID]!!
        val saves = saveCount
        val refused = assertNotNull(service.onText(AGENT_ID, "oui"))
        assertEquals(OnboardingCopy.amenitiesInvalidPrompt(OnboardingAmenity.Group.WATER, atWater), refused)
        assertEquals(saves + 1, saveCount)
        assertEquals(atWater, drafts[AGENT_ID])
        assertTrue(drafts[AGENT_ID]!!.waterMeter)

        val passed = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        assertEquals("Réponse : Compteur d'eau", passed.answerLine)
        assertEquals(OnboardingStep.AMENITIES_ELECTRICITY, drafts[AGENT_ID]!!.step)

        storeDraft(OnboardingStep.AMENITIES_ELECTRICITY) { copy(generatorSet = true) }
        val retried = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.RETRY))
        assertEquals(
            listOf(
                "Compteur électrique",
                "Compteur électrique individuel",
                "✓ Groupe électrogène",
                "Panneaux solaires",
                "Valider",
            ),
            retried.messages.single().buttons.map { it.label },
        )
        val atElectricity = drafts[AGENT_ID]!!
        val electricitySaves = saveCount
        val typed = assertNotNull(service.onText(AGENT_ID, "groupe"))
        assertEquals(OnboardingCopy.amenitiesInvalidPrompt(OnboardingAmenity.Group.ELECTRICITY, atElectricity), typed)
        assertEquals(electricitySaves + 1, saveCount)
        assertEquals(atElectricity, drafts[AGENT_ID])
        verifyNoInteractions(creationService)
    }

    private fun toSaleArea(type: PropertyType, category: PropertyCategory = PropertyCategory.RESIDENTIAL) {
        service.start(AGENT_ID)
        service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.SALE))
        service.onAction(AGENT_ID, OnboardingActions.category(category))
        service.onAction(AGENT_ID, OnboardingActions.type(type))
        service.onAction(AGENT_ID, OnboardingActions.city(YAOUNDE_ID))
        service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BASTOS_ID))
        service.onAction(AGENT_ID, OnboardingActions.rooms("3"))
        service.onAction(AGENT_ID, OnboardingActions.bathrooms(2))
    }

    private fun storeDraft(
        step: OnboardingStep,
        listingType: ListingType = ListingType.SALE,
        transform: OnboardingDraftEntity.() -> OnboardingDraftEntity = { this },
    ): OnboardingDraftEntity {
        val draft = OnboardingDraftEntity(
            id = 1L,
            agentId = AGENT_ID,
            step = step,
            listingType = listingType,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.HOUSE,
            cityId = DOUALA_ID,
            neighborhoodId = BONAPRISO_ID,
            createdAt = Date(0),
            modifiedAt = now,
        ).transform()
        drafts[AGENT_ID] = draft
        return draft
    }

    private fun saleDraft(
        step: OnboardingStep,
        rooms: String? = "3",
        bathrooms: Int? = 2,
        area: Int? = 120,
    ): OnboardingDraftEntity = storeDraft(step) {
        copy(
            rooms = rooms,
            bathrooms = bathrooms,
            area = area,
            price = 45_000_000L,
            ownerFirstName = "Étienne",
            ownerLastName = "Nkoulou",
            ownerEmail = "etienne.nkoulou@exemple.test",
            ownerWhatsapp = "+237690000042",
        )
    }

    private fun rentalDraft(step: OnboardingStep): OnboardingDraftEntity = storeDraft(step, ListingType.RENTAL) {
        copy(
            propertyType = PropertyType.APARTMENT,
            cityId = YAOUNDE_ID,
            neighborhoodId = BASTOS_ID,
            rooms = "3",
            bathrooms = 2,
            area = 120,
            price = 150_000L,
            securityDeposit = 2,
            advanceRent = 1,
            leaseTerm = 12,
            availableFrom = LocalDate.of(2027, 1, 15),
            ownerFirstName = "Étienne",
            ownerLastName = "Nkoulou",
            ownerEmail = "etienne.nkoulou@exemple.test",
            ownerWhatsapp = "+237690000042",
        )
    }

    private fun stubLocations() {
        doAnswer { invocation ->
            val id = invocation.getArgument<Long>(0)
            locations.firstOrNull { it.id == id }
        }.whenever(locationService).findByIdOrNull(any())

        doAnswer { invocation ->
            val name = invocation.getArgument<String?>(0)
            val country = invocation.getArgument<String?>(1)
            if (name.isNullOrBlank() || country.isNullOrBlank()) return@doAnswer null
            val wanted = normalize(name)
            locations.firstOrNull {
                it.type == LocationType.CITY &&
                    it.country.equals(country, ignoreCase = true) &&
                    normalize(it.name) == wanted
            }
        }.whenever(locationService).findCity(anyOrNull(), anyOrNull())

        doAnswer { invocation ->
            val request = invocation.getArgument<SearchLocationRequest>(0)
            locations
                .filter { matches(it, request) }
                .sortedWith(compareBy({ it.name }, { it.id }))
                .drop(request.offset.coerceAtLeast(0))
                .take(request.limit.coerceAtLeast(0))
        }.whenever(locationService).search(any())

        doAnswer { invocation ->
            val request = invocation.getArgument<SearchLocationRequest>(0)
            locations.count { matches(it, request) }.toLong()
        }.whenever(locationService).count(any())
    }

    private fun matches(location: LocationEntity, request: SearchLocationRequest): Boolean =
        (request.keyword.isNullOrEmpty() ||
            location.asciiName.uppercase(Locale.ROOT).startsWith(ascii(request.keyword!!).uppercase(Locale.ROOT))) &&
            (request.ids.isEmpty() || location.id in request.ids) &&
            (request.parentId == null || location.parentId == request.parentId) &&
            (request.types.isEmpty() || location.type in request.types) &&
            (request.country.isNullOrEmpty() || location.country.equals(request.country, ignoreCase = true))

    private fun city(id: Long, name: String, country: String = "CM") = LocationEntity(
        id = id,
        type = LocationType.CITY,
        name = name,
        asciiName = ascii(name),
        country = country,
    )

    private fun neighbourhood(id: Long, parentId: Long, name: String) = LocationEntity(
        id = id,
        parentId = parentId,
        type = LocationType.NEIGHBORHOOD,
        name = name,
        asciiName = ascii(name),
        country = "CM",
    )

    companion object {
        private const val TENANT_ID = 1L
        private const val AGENT_ID = 7L

        private const val YAOUNDE_ID = 10L
        private const val DOUALA_ID = 20L

        private const val BASTOS_ID = 100L
        private const val BIYEM_ASSI_ID = 101L
        private const val NLONGKAK_ID = 102L

        private const val AKWA_ID = 200L
        private const val BONANJO_ID = 201L
        private const val BONAPRISO_ID = 202L
    }
}

private fun ascii(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .replace(" ", "-")

private fun normalize(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), "")
