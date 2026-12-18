package com.wutsi.ndopify.onboarding.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.onboarding.server.conversation.AvailabilityChoice
import com.wutsi.ndopify.onboarding.server.conversation.ChatButton
import com.wutsi.ndopify.onboarding.server.conversation.ChatMessage
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingEdit
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingRules
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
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
import org.mockito.Mockito.verifyNoMoreInteractions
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

class OnboardingConversationServiceTest {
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
    private val today = LocalDate.of(2026, 12, 18)

    private val yaounde = city(YAOUNDE_ID, "Yaoundé")
    private val douala = city(DOUALA_ID, "Douala")
    private val bamenda = city(BAMENDA_ID, "Bamenda")
    private val kribi = city(KRIBI_ID, "Kribi")
    private val montreal = city(MONTREAL_ID, "Montreal", "CA")

    private val bastos = neighbourhood(BASTOS_ID, YAOUNDE_ID, "Bastos")
    private val biyemAssi = neighbourhood(BIYEM_ASSI_ID, YAOUNDE_ID, "Biyem-Assi")
    private val nlongkak = neighbourhood(NLONGKAK_ID, YAOUNDE_ID, "Nlongkak")
    private val anguissa = neighbourhood(ANGUISSA_ID, YAOUNDE_ID, "Anguissa")
    private val ekie = neighbourhood(EKIE_ID, YAOUNDE_ID, "Ekié")
    private val ekoudou = neighbourhood(EKOUDOU_ID, YAOUNDE_ID, "Ekoudou")
    private val ekounou = neighbourhood(EKOUNOU_ID, YAOUNDE_ID, "Ekounou")
    private val mvogMbi = neighbourhood(MVOG_MBI_ID, YAOUNDE_ID, "Mvog-Mbi")
    private val akwa = neighbourhood(AKWA_ID, DOUALA_ID, "Akwa")
    private val bonanjo = neighbourhood(BONANJO_ID, DOUALA_ID, "Bonanjo")
    private val bonapriso = neighbourhood(BONAPRISO_ID, DOUALA_ID, "Bonapriso")
    private val mpalla = neighbourhood(MPALLA_ID, KRIBI_ID, "Mpalla")

    private val locations = listOf(
        LocationEntity(id = 1L, type = LocationType.COUNTRY, name = "Cameroun", asciiName = "Cameroun", country = "CM"),
        yaounde,
        douala,
        bamenda,
        kribi,
        montreal,
        bastos,
        biyemAssi,
        nlongkak,
        anguissa,
        ekie,
        ekoudou,
        ekounou,
        mvogMbi,
        akwa,
        bonanjo,
        bonapriso,
        mpalla,
    )

    private val cityList = listOf(bamenda, douala, kribi, yaounde)
    private val yaoundeNeighbourhoods = listOf(
        anguissa,
        bastos,
        biyemAssi,
        ekie,
        ekoudou,
        ekounou,
        mvogMbi,
        nlongkak,
    )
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
        neighborhoodIds = listOf(BASTOS_ID, BIYEM_ASSI_ID, NLONGKAK_ID, MPALLA_ID),
    )
    private val unverifiedAgent = verifiedAgent.copy(
        id = UNVERIFIED_AGENT_ID,
        party = verifiedAgent.party.copy(id = 80L, kycStatus = KycStatus.PENDING_VERIFICATION),
    )

    private val draftDao = mock<OnboardingDraftRepository>()
    private val agentService = mock<AgentService>()
    private val tenantService = mock<TenantService>()
    private val locationService = mock<LocationService>()
    private val service = OnboardingConversationService(draftDao, agentService, tenantService, locationService, clock)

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
        doReturn(unverifiedAgent).whenever(agentService).findWithNeighborhoodsById(UNVERIFIED_AGENT_ID)
        doAnswer { invocation ->
            val entity = invocation.getArgument<OnboardingDraftEntity>(0)
            saveCount++
            val saved = if (entity.id == null) entity.copy(id = nextId++) else entity
            drafts[saved.agentId] = saved
            saved
        }.whenever(draftDao).save(any())
        doAnswer { invocation -> drafts[invocation.getArgument<Long>(0)] }.whenever(draftDao).findByAgentId(any())
        stubLocations()
    }

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
    }

    @Test
    fun `AC1 - start sends the intro and type question and keeps a draft`() {
        val reply = service.start(AGENT_ID)

        assertEquals(OnboardingCopy.entry(), reply)
        assertEquals(2, reply.messages.size)
        assertEquals(OnboardingCopy.intro().text, reply.messages[0].text)
        assertEquals(
            "Étape 1 sur 6 · Type de bien\nQuel type de bien ?",
            reply.messages[1].text,
        )
        assertEquals(
            listOf("Appartement", "Maison", "Villa", "Studio", "Terrain", "Autre type"),
            reply.messages[1].buttons.map { it.label },
        )

        val draft = assertNotNull(drafts[AGENT_ID])
        assertNotNull(draft.id)
        assertEquals(AGENT_ID, draft.agentId)
        assertEquals(OnboardingStep.PROPERTY_TYPE, draft.step)
        assertFalse(draft.editing)
        assertNull(draft.propertyType)
        assertNull(draft.cityId)
        assertNull(draft.ownerEmail)
        assertEquals(now, draft.createdAt)
        assertEquals(now, draft.modifiedAt)
        assertEquals(1, saveCount)
        verify(tenantService).findById(TENANT_ID)
        verify(agentService).findWithNeighborhoodsById(AGENT_ID)
    }

    @Test
    fun `AC1 - start refuses an unverified agent without a draft`() {
        val reply = service.start(UNVERIFIED_AGENT_ID)

        assertEquals(OnboardingCopy.unverified(tenant.partnerCentralUrl), reply)
        assertEquals(
            "Votre compte agent doit être vérifié pour ajouter un bien.\n" +
                "Complétez votre vérification d'identité dans Partner Central, puis revenez dans cette conversation.",
            reply.messages.single().text,
        )
        assertEquals(
            listOf(ChatButton("Vérifier mon identité", url = "https://npc.example/kyc")),
            reply.messages.single().buttons,
        )
        assertTrue(drafts.isEmpty())
        assertEquals(0, saveCount)
        verify(draftDao, never()).save(any())
        verify(draftDao, never()).findByAgentId(any())
    }

    @Test
    fun `AC1 - unverified refusal omits the KYC button without a partner central URL`() {
        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantService).findById(TENANT_ID)

        val reply = service.start(UNVERIFIED_AGENT_ID)

        assertEquals(OnboardingCopy.unverified(null), reply)
        assertTrue(reply.messages.single().buttons.isEmpty())
        assertTrue(drafts.isEmpty())
        verify(draftDao, never()).save(any())
    }

    @Test
    fun `onText returns null without a draft or for commands and onAction ignores non-start actions without a draft`() {
        assertNull(service.onText(AGENT_ID, "Bonjour"))
        assertNull(service.onAction(AGENT_ID, OnboardingActions.MODIFY))
        assertNull(service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.APARTMENT)))
        assertTrue(drafts.isEmpty())
        assertEquals(0, saveCount)

        assertEquals(OnboardingCopy.entry(), service.onAction(AGENT_ID, OnboardingActions.START))
        assertNotNull(drafts[AGENT_ID])
        val saves = saveCount

        assertNull(service.onText(AGENT_ID, "/annuler"))
        assertNull(service.onText(AGENT_ID, "/commande"))
        assertEquals(saves, saveCount)
        assertEquals(OnboardingStep.PROPERTY_TYPE, drafts[AGENT_ID]!!.step)
    }

    @Test
    fun `START action resets an existing draft to the property type`() {
        fullDraft(OnboardingStep.RECAP)
        val originalCreatedAt = drafts[AGENT_ID]!!.createdAt

        val reply = service.onAction(AGENT_ID, OnboardingActions.START)

        assertEquals(OnboardingCopy.entry(), reply)
        val draft = drafts[AGENT_ID]!!
        assertEquals(1L, draft.id)
        assertEquals(OnboardingStep.PROPERTY_TYPE, draft.step)
        assertFalse(draft.editing)
        assertNull(draft.propertyType)
        assertNull(draft.cityId)
        assertNull(draft.neighborhoodId)
        assertNull(draft.rooms)
        assertNull(draft.price)
        assertNull(draft.ownerEmail)
        assertEquals(originalCreatedAt, draft.createdAt)
        assertEquals(now, draft.modifiedAt)
    }

    @Test
    fun `AC2 - type, type-more, type-back and valid selection advance to city`() {
        assertEquals(OnboardingCopy.entry(), service.start(AGENT_ID))

        val more = service.onAction(AGENT_ID, OnboardingActions.TYPE_MORE)
        assertEquals(OnboardingCopy.typeMorePrompt(), more)
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_TYPE_MORE, draft.step)
        assertEquals(now, draft.modifiedAt)

        val back = service.onAction(AGENT_ID, OnboardingActions.TYPE_BACK)
        assertEquals(OnboardingCopy.typePrompt(), back)
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_TYPE, draft.step)
        assertEquals(now, draft.modifiedAt)

        val selected = service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.APARTMENT))
        assertEquals(OnboardingCopy.cityPrompt(YAOUNDE_ID, "Yaoundé"), selected)
        draft = drafts[AGENT_ID]!!
        assertEquals(PropertyType.APARTMENT, draft.propertyType)
        assertEquals(OnboardingStep.CITY, draft.step)
        assertEquals(now, draft.modifiedAt)

        service.start(AGENT_ID)
        service.onAction(AGENT_ID, OnboardingActions.TYPE_MORE)
        val moreSelected = service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.ROOM))
        assertEquals(OnboardingCopy.cityPrompt(YAOUNDE_ID, "Yaoundé"), moreSelected)
        draft = drafts[AGENT_ID]!!
        assertEquals(PropertyType.ROOM, draft.propertyType)
        assertEquals(OnboardingStep.CITY, draft.step)
    }

    @Test
    fun `AC2 - registered city is preselected and other city search works`() {
        toCity()
        assertEquals(OnboardingStep.CITY, drafts[AGENT_ID]!!.step)

        val cityListReply = service.onAction(AGENT_ID, OnboardingActions.CITY_OTHER)!!
        assertEquals(OnboardingCopy.cityListPrompt(cityList), cityListReply)
        assertEquals(
            listOf("Bamenda", "Douala", "Kribi", "Yaoundé"),
            cityListReply.messages.single().buttons.map { it.label },
        )
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.CITY_LIST, draft.step)
        assertEquals(now, draft.modifiedAt)
        verify(locationService).search(
            SearchLocationRequest(
                country = "CM",
                types = listOf(LocationType.CITY),
                limit = OnboardingRules.LIST_LIMIT,
            ),
        )

        val doualaReply = service.onText(AGENT_ID, " douala ")
        assertEquals(OnboardingCopy.neighbourhoodCityPrompt("Douala", 3, doualaNeighbourhoods), doualaReply)
        draft = drafts[AGENT_ID]!!
        assertEquals(DOUALA_ID, draft.cityId)
        assertNull(draft.neighborhoodId)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_LIST, draft.step)
        assertEquals(now, draft.modifiedAt)

        toCity()
        val registeredReply = service.onAction(AGENT_ID, OnboardingActions.city(YAOUNDE_ID))
        assertEquals(OnboardingCopy.neighbourhoodSectorPrompt("Yaoundé", coveredYaounde), registeredReply)
        draft = drafts[AGENT_ID]!!
        assertEquals(YAOUNDE_ID, draft.cityId)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_SECTOR, draft.step)
    }

    @Test
    fun `AC2 - covered neighbourhoods come first with Autre quartier`() {
        toCity()

        val sector = service.onAction(AGENT_ID, OnboardingActions.city(YAOUNDE_ID))!!

        assertEquals(OnboardingCopy.neighbourhoodSectorPrompt("Yaoundé", coveredYaounde), sector)
        assertEquals(
            "Étape 2 sur 6 · Quartier\nVotre secteur à Yaoundé :",
            sector.messages.single().text,
        )
        assertEquals(
            listOf("Bastos", "Biyem-Assi", "Nlongkak", "Autre quartier"),
            sector.messages.single().buttons.map { it.label },
        )
        assertEquals(
            listOf(
                OnboardingActions.neighbourhood(BASTOS_ID),
                OnboardingActions.neighbourhood(BIYEM_ASSI_ID),
                OnboardingActions.neighbourhood(NLONGKAK_ID),
                OnboardingActions.NEIGHBOURHOOD_OTHER,
            ),
            sector.messages.single().buttons.map { it.action },
        )
        assertFalse(sector.messages.single().buttons.any { it.label == "Mpalla" })
        var draft = drafts[AGENT_ID]!!
        assertEquals(YAOUNDE_ID, draft.cityId)
        assertNull(draft.neighborhoodId)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_SECTOR, draft.step)
        assertEquals(now, draft.modifiedAt)

        val selected = service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BIYEM_ASSI_ID))
        assertEquals(OnboardingCopy.factsPrompt(), selected)
        draft = drafts[AGENT_ID]!!
        assertEquals(BIYEM_ASSI_ID, draft.neighborhoodId)
        assertEquals(OnboardingStep.FACTS, draft.step)
        assertEquals(now, draft.modifiedAt)
    }

    @Test
    fun `AC2 - all neighbourhoods list shows the count and typed search filters it`() {
        toNeighbourhoodSector()

        val other = service.onAction(AGENT_ID, OnboardingActions.NEIGHBOURHOOD_OTHER)!!

        assertEquals(OnboardingCopy.neighbourhoodOtherPrompt("Yaoundé", 8, yaoundeNeighbourhoods), other)
        assertEquals(
            "Étape 2 sur 6 · Quartier\nTous les quartiers de Yaoundé (8). " +
                "Écrivez le nom du quartier pour le rechercher, ou choisissez dans la liste :",
            other.messages.single().text,
        )
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.NEIGHBOURHOOD_LIST, draft.step)
        assertEquals(now, draft.modifiedAt)
        verify(locationService).count(
            SearchLocationRequest(
                parentId = YAOUNDE_ID,
                types = listOf(LocationType.NEIGHBORHOOD),
                country = "CM",
            ),
        )

        val saves = saveCount
        val searchReply = service.onText(AGENT_ID, "ek")
        assertEquals(
            OnboardingCopy.neighbourhoodSearchPrompt("Yaoundé", "ek", listOf(ekie, ekoudou, ekounou)),
            searchReply,
        )
        assertEquals(
            "Étape 2 sur 6 · Quartier\nQuartiers de Yaoundé pour « ek » :",
            searchReply!!.messages.single().text,
        )
        assertEquals(saves, saveCount)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_LIST, drafts[AGENT_ID]!!.step)
        assertEquals(draft, drafts[AGENT_ID])
        verify(locationService).search(
            SearchLocationRequest(
                keyword = "ek",
                parentId = YAOUNDE_ID,
                types = listOf(LocationType.NEIGHBORHOOD),
                country = "CM",
                limit = OnboardingRules.LIST_LIMIT,
            ),
        )

        val selected = service.onAction(AGENT_ID, OnboardingActions.neighbourhood(EKIE_ID))
        assertEquals(OnboardingCopy.factsPrompt(), selected)
        draft = drafts[AGENT_ID]!!
        assertEquals(EKIE_ID, draft.neighborhoodId)
        assertEquals(OnboardingStep.FACTS, draft.step)
        assertEquals(now, draft.modifiedAt)
    }

    @Test
    fun `AC2 - a city without covered neighbourhoods offers all neighbourhoods with the count`() {
        toCity()
        service.onAction(AGENT_ID, OnboardingActions.CITY_OTHER)

        val reply = service.onAction(AGENT_ID, OnboardingActions.city(DOUALA_ID))!!

        assertEquals(OnboardingCopy.neighbourhoodCityPrompt("Douala", 3, doualaNeighbourhoods), reply)
        assertEquals(
            "Étape 2 sur 6 · Quartier\nChoisissez le quartier à Douala (3 quartiers). " +
                "Écrivez son nom ou choisissez dans la liste :",
            reply.messages.single().text,
        )
        var draft = drafts[AGENT_ID]!!
        assertEquals(DOUALA_ID, draft.cityId)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_LIST, draft.step)
        assertEquals(now, draft.modifiedAt)
        verify(locationService).count(
            SearchLocationRequest(
                parentId = DOUALA_ID,
                types = listOf(LocationType.NEIGHBORHOOD),
                country = "CM",
            ),
        )

        val saves = saveCount
        val filtered = service.onText(AGENT_ID, "bo")
        assertEquals(
            OnboardingCopy.neighbourhoodSearchPrompt("Douala", "bo", listOf(bonanjo, bonapriso)),
            filtered,
        )
        assertEquals(saves, saveCount)

        val picked = service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BONAPRISO_ID))
        assertEquals(OnboardingCopy.factsPrompt(), picked)
        draft = drafts[AGENT_ID]!!
        assertEquals(BONAPRISO_ID, draft.neighborhoodId)
        assertEquals(OnboardingStep.FACTS, draft.step)
    }

    @Test
    fun `AC2 - invalid and no-match answers are re-asked without storing`() {
        service.start(AGENT_ID)
        val saves = saveCount

        val invalidType = service.onText(AGENT_ID, "Appartement")
        assertEquals(OnboardingCopy.typeInvalidPrompt(), invalidType)
        assertEquals(OnboardingCopy.INVALID_TYPE, invalidType!!.messages[0].text)
        assertEquals(OnboardingCopy.typePrompt().messages.single(), invalidType.messages[1])
        assertEquals(
            listOf("Appartement", "Maison", "Villa", "Studio", "Terrain", "Autre type"),
            invalidType.messages[1].buttons.map { it.label },
        )
        assertEquals(OnboardingCopy.typePrompt(), service.onAction(AGENT_ID, OnboardingActions.SKIP))
        assertEquals(saves, saveCount)
        assertEquals(OnboardingStep.PROPERTY_TYPE, drafts[AGENT_ID]!!.step)

        service.onAction(AGENT_ID, OnboardingActions.TYPE_MORE)
        val atMore = saveCount
        val invalidMore = service.onText(AGENT_ID, "Chambre")
        assertEquals(OnboardingCopy.typeInvalidPrompt(more = true), invalidMore)
        assertEquals(OnboardingCopy.INVALID_TYPE, invalidMore!!.messages[0].text)
        assertEquals(OnboardingCopy.typeMorePrompt().messages.single(), invalidMore.messages[1])
        assertEquals(
            listOf("Chambre", "Duplex", "Immeuble", "Local commercial", "Bureau", "Entrepôt", "Retour"),
            invalidMore.messages[1].buttons.map { it.label },
        )
        assertEquals(atMore, saveCount)
        assertEquals(OnboardingStep.PROPERTY_TYPE_MORE, drafts[AGENT_ID]!!.step)
        service.onAction(AGENT_ID, OnboardingActions.TYPE_BACK)

        service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.APARTMENT))
        service.onAction(AGENT_ID, OnboardingActions.CITY_OTHER)
        val atCityList = saveCount

        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.CITY_NO_MATCH)),
            service.onText(AGENT_ID, "Garoua"),
        )
        assertEquals(OnboardingCopy.cityListPrompt(cityList), service.onAction(AGENT_ID, OnboardingActions.city(MONTREAL_ID)))
        assertEquals(OnboardingCopy.cityListPrompt(cityList), service.onAction(AGENT_ID, OnboardingActions.city(9999L)))
        assertEquals(atCityList, saveCount)
        assertEquals(OnboardingStep.CITY_LIST, drafts[AGENT_ID]!!.step)

        toNeighbourhoodSector()
        val atSector = saveCount
        assertEquals(
            OnboardingCopy.neighbourhoodInvalid("Yaoundé", coveredYaounde),
            service.onText(AGENT_ID, "Akwa"),
        )
        assertEquals(
            "Choisissez un quartier dans la liste, ou Autre quartier pour tous les quartiers de Yaoundé.",
            service.onText(AGENT_ID, "Akwa")!!.messages.single().text,
        )
        assertEquals(
            OnboardingCopy.neighbourhoodSectorPrompt("Yaoundé", coveredYaounde),
            service.onAction(AGENT_ID, OnboardingActions.neighbourhood(ANGUISSA_ID)),
        )
        assertEquals(atSector, saveCount)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_SECTOR, drafts[AGENT_ID]!!.step)

        service.onAction(AGENT_ID, OnboardingActions.NEIGHBOURHOOD_OTHER)
        val atList = saveCount
        val listPrompt = OnboardingCopy.neighbourhoodOtherPrompt("Yaoundé", 8, yaoundeNeighbourhoods)
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.NEIGHBOURHOOD_NO_MATCH)),
            service.onText(AGENT_ID, "Bonapriso"),
        )
        assertEquals(listPrompt, service.onAction(AGENT_ID, OnboardingActions.neighbourhood(AKWA_ID)))
        assertEquals(atList, saveCount)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_LIST, drafts[AGENT_ID]!!.step)

        assertNull(service.onText(AGENT_ID, "/annuler"))
        assertEquals(atList, saveCount)
    }

    @Test
    fun `agent changes mid-draft fall back to the available step and keep actions working`() {
        toCity()
        assertEquals(OnboardingStep.CITY, drafts[AGENT_ID]!!.step)
        doReturn(verifiedAgent.copy(cityId = null)).whenever(agentService).findWithNeighborhoodsById(AGENT_ID)

        val fallback = service.onAction(AGENT_ID, "unknown")
        assertEquals(OnboardingCopy.cityListPrompt(cityList), fallback)
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.CITY_LIST, draft.step)
        assertEquals(now, draft.modifiedAt)

        val selected = service.onAction(AGENT_ID, OnboardingActions.city(DOUALA_ID))
        assertEquals(OnboardingCopy.neighbourhoodCityPrompt("Douala", 3, doualaNeighbourhoods), selected)
        draft = drafts[AGENT_ID]!!
        assertEquals(DOUALA_ID, draft.cityId)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_LIST, draft.step)

        doReturn(verifiedAgent).whenever(agentService).findWithNeighborhoodsById(AGENT_ID)
        toNeighbourhoodSector()
        assertEquals(OnboardingStep.NEIGHBOURHOOD_SECTOR, drafts[AGENT_ID]!!.step)
        doReturn(verifiedAgent.copy(neighborhoodIds = emptyList()))
            .whenever(agentService).findWithNeighborhoodsById(AGENT_ID)

        val sectorFallback = service.onAction(AGENT_ID, "unknown")
        assertEquals(OnboardingCopy.neighbourhoodCityPrompt("Yaoundé", 8, yaoundeNeighbourhoods), sectorFallback)
        draft = drafts[AGENT_ID]!!
        assertEquals(YAOUNDE_ID, draft.cityId)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_LIST, draft.step)
        assertEquals(now, draft.modifiedAt)

        val picked = service.onAction(AGENT_ID, OnboardingActions.neighbourhood(EKIE_ID))
        assertEquals(OnboardingCopy.factsPrompt(), picked)
        draft = drafts[AGENT_ID]!!
        assertEquals(EKIE_ID, draft.neighborhoodId)
        assertEquals(OnboardingStep.FACTS, draft.step)
    }

    @Test
    fun `stale or wrong-step actions re-send the current prompt without changing state`() {
        toRent()
        val rentDraft = drafts[AGENT_ID]!!
        val saves = saveCount

        assertEquals(
            OnboardingCopy.rentPrompt(formatter),
            service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.NOW)),
        )
        assertEquals(OnboardingCopy.rentPrompt(formatter), service.onAction(AGENT_ID, "unknown"))
        assertEquals(saves, saveCount)
        assertEquals(rentDraft, drafts[AGENT_ID])

        val atRecap = fullDraft(OnboardingStep.RECAP)
        val recapSaveCount = saveCount
        val expectedRecap = OnboardingCopy.recap(atRecap, "Yaoundé", "Bastos", formatter)
        for (action in listOf(
            OnboardingActions.CONFIRM,
            OnboardingActions.MODIFY,
            OnboardingActions.edit(OnboardingEdit.RENT),
            OnboardingActions.RECAP,
        )) {
            assertEquals(expectedRecap, service.onAction(AGENT_ID, action))
        }
        assertEquals(recapSaveCount, saveCount)
        assertEquals(atRecap, drafts[AGENT_ID])
    }

    @Test
    fun `AC3 - facts parse or skip`() {
        toFacts()
        val atFacts = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.FACTS, atFacts.step)

        val saves = saveCount
        assertEquals(OnboardingCopy.factsPrompt(), service.onText(AGENT_ID, "j'ai trois pièces peut-être"))
        assertEquals(saves, saveCount)
        assertEquals(atFacts, drafts[AGENT_ID])

        val rentReply = service.onText(AGENT_ID, "3 pièces, 2 salles de bain, 120 m²")
        assertEquals(OnboardingCopy.rentPrompt(formatter), rentReply)
        var draft = drafts[AGENT_ID]!!
        assertEquals("3", draft.rooms)
        assertEquals(2, draft.bathrooms)
        assertEquals(120, draft.area)
        assertEquals(OnboardingStep.RENT, draft.step)
        assertEquals(now, draft.modifiedAt)
        assertEquals(saves + 1, saveCount)

        toFacts()
        val skipped = service.onAction(AGENT_ID, OnboardingActions.SKIP)
        assertEquals(OnboardingCopy.rentPrompt(formatter), skipped)
        draft = drafts[AGENT_ID]!!
        assertNull(draft.rooms)
        assertNull(draft.bathrooms)
        assertNull(draft.area)
        assertEquals(OnboardingStep.RENT, draft.step)
        assertEquals(now, draft.modifiedAt)
    }

    @Test
    fun `AC3 - rent validation and compact recap value`() {
        toRent()
        val saves = saveCount

        assertEquals(
            ChatReply.one(ChatMessage("Indiquez un loyer en chiffres, par exemple 150K FCFA.")),
            service.onText(AGENT_ID, "150 mille"),
        )
        assertEquals(
            ChatReply.one(ChatMessage("Indiquez le montant en FCFA, ou sans devise.")),
            service.onText(AGENT_ID, "150 000 EUR"),
        )
        assertEquals(
            ChatReply.one(ChatMessage("Indiquez un loyer d'au moins 5K FCFA par mois.")),
            service.onText(AGENT_ID, "4 999"),
        )
        assertEquals(saves, saveCount)
        assertEquals(OnboardingStep.RENT, drafts[AGENT_ID]!!.step)

        val depositReply = service.onText(AGENT_ID, "150K FCFA")
        assertEquals(OnboardingCopy.depositPrompt(), depositReply)
        var draft = drafts[AGENT_ID]!!
        assertEquals(150_000L, draft.price)
        assertEquals(OnboardingStep.DEPOSIT, draft.step)
        assertEquals(now, draft.modifiedAt)
        assertEquals(saves + 1, saveCount)

        assertEquals(OnboardingCopy.advancePrompt(), service.onText(AGENT_ID, "2"))
        assertEquals(OnboardingCopy.leaseTermPrompt(), service.onText(AGENT_ID, "1"))
        assertEquals(OnboardingCopy.availabilityPrompt(), service.onText(AGENT_ID, "12 mois"))
        assertEquals(
            ChatReply.one(OnboardingCopy.ownerFirstNamePrompt(formatter, today)),
            service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.NOW)),
        )
        assertEquals(ChatReply.one(OnboardingCopy.ownerLastNamePrompt()), service.onText(AGENT_ID, "Étienne"))
        assertEquals(ChatReply.one(OnboardingCopy.ownerEmailPrompt()), service.onText(AGENT_ID, "Nkoulou"))
        assertEquals(
            ChatReply.one(OnboardingCopy.ownerWhatsappPrompt(formatter)),
            service.onText(AGENT_ID, "etienne.nkoulou@exemple.test"),
        )
        val recap = service.onText(AGENT_ID, "+237 6 90 00 00 42")!!
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertTrue(recap.messages[0].text.contains("Loyer : 150K FCFA / mois"))
    }

    @Test
    fun `AC3 - deposit, advance and lease term validation`() {
        storeDraft(OnboardingStep.DEPOSIT) { copy(price = 150_000L) }
        val saves = saveCount

        assertEquals(ChatReply.one(ChatMessage(OnboardingCopy.MONTHS_INVALID)), service.onText(AGENT_ID, "25"))
        assertEquals(ChatReply.one(ChatMessage(OnboardingCopy.MONTHS_INVALID)), service.onText(AGENT_ID, "-1"))
        assertEquals(ChatReply.one(ChatMessage(OnboardingCopy.MONTHS_INVALID)), service.onText(AGENT_ID, "2,5"))
        assertEquals(saves, saveCount)
        assertEquals(OnboardingStep.DEPOSIT, drafts[AGENT_ID]!!.step)

        assertEquals(OnboardingCopy.advancePrompt(), service.onText(AGENT_ID, "2 mois"))
        var draft = drafts[AGENT_ID]!!
        assertEquals(2, draft.securityDeposit)
        assertEquals(OnboardingStep.ADVANCE, draft.step)
        assertEquals(now, draft.modifiedAt)
        assertEquals(saves + 1, saveCount)

        val atAdvance = saveCount
        assertEquals(ChatReply.one(ChatMessage(OnboardingCopy.MONTHS_INVALID)), service.onText(AGENT_ID, "25"))
        assertEquals(atAdvance, saveCount)
        assertEquals(OnboardingCopy.leaseTermPrompt(), service.onText(AGENT_ID, "1 mois"))
        draft = drafts[AGENT_ID]!!
        assertEquals(1, draft.advanceRent)
        assertEquals(OnboardingStep.LEASE_TERM, draft.step)
        assertEquals(now, draft.modifiedAt)

        val atLease = saveCount
        assertEquals(ChatReply.one(ChatMessage(OnboardingCopy.LEASE_TERM_INVALID)), service.onText(AGENT_ID, "0"))
        assertEquals(ChatReply.one(ChatMessage(OnboardingCopy.LEASE_TERM_INVALID)), service.onText(AGENT_ID, "13"))
        assertEquals(ChatReply.one(ChatMessage(OnboardingCopy.LEASE_TERM_INVALID)), service.onText(AGENT_ID, "12,5"))
        assertEquals(atLease, saveCount)
        assertEquals(OnboardingStep.LEASE_TERM, drafts[AGENT_ID]!!.step)

        assertEquals(OnboardingCopy.availabilityPrompt(), service.onText(AGENT_ID, "12 mois"))
        draft = drafts[AGENT_ID]!!
        assertEquals(12, draft.leaseTerm)
        assertEquals(OnboardingStep.AVAILABILITY, draft.step)
        assertEquals(now, draft.modifiedAt)

        storeDraft(OnboardingStep.DEPOSIT) { copy(price = 150_000L) }
        assertEquals(OnboardingCopy.advancePrompt(), service.onText(AGENT_ID, "0"))
        draft = drafts[AGENT_ID]!!
        assertNull(draft.securityDeposit)
        assertEquals(OnboardingStep.ADVANCE, draft.step)
        assertEquals(OnboardingCopy.leaseTermPrompt(), service.onText(AGENT_ID, "0"))
        draft = drafts[AGENT_ID]!!
        assertNull(draft.advanceRent)
        assertEquals(OnboardingStep.LEASE_TERM, draft.step)
        assertEquals(now, draft.modifiedAt)
    }

    @Test
    fun `AC4 - availability choices resolve and typed date errors re-ask`() {
        draftThroughTerms(OnboardingStep.AVAILABILITY)
        assertEquals(
            ChatReply.one(
                OnboardingCopy.ownerFirstNamePrompt(formatter, LocalDate.of(2026, 12, 18)),
            ),
            service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.NOW)),
        )
        var draft = drafts[AGENT_ID]!!
        assertEquals(LocalDate.of(2026, 12, 18), draft.availableFrom)
        assertEquals(OnboardingStep.OWNER_FIRST_NAME, draft.step)
        assertEquals(now, draft.modifiedAt)

        draftThroughTerms(OnboardingStep.AVAILABILITY)
        val oneMonth = service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.ONE_MONTH))
        assertEquals(
            ChatReply.one(
                OnboardingCopy.ownerFirstNamePrompt(formatter, LocalDate.of(2027, 1, 18)),
            ),
            oneMonth,
        )
        assertEquals(
            "Étape 5 sur 6 · Propriétaire\nDisponible à partir du 18 janv. 2027.\nPrénom du propriétaire :",
            oneMonth!!.messages.single().text,
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(LocalDate.of(2027, 1, 18), draft.availableFrom)
        assertEquals(OnboardingStep.OWNER_FIRST_NAME, draft.step)

        draftThroughTerms(OnboardingStep.AVAILABILITY)
        val threeMonths = service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.THREE_MONTHS))
        assertEquals(
            ChatReply.one(
                OnboardingCopy.ownerFirstNamePrompt(formatter, LocalDate.of(2027, 3, 18)),
            ),
            threeMonths,
        )
        assertEquals(
            "Étape 5 sur 6 · Propriétaire\nDisponible à partir du 18 mars 2027.\nPrénom du propriétaire :",
            threeMonths!!.messages.single().text,
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(LocalDate.of(2027, 3, 18), draft.availableFrom)
        assertEquals(OnboardingStep.OWNER_FIRST_NAME, draft.step)

        draftThroughTerms(OnboardingStep.AVAILABILITY)
        val other = service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.OTHER))
        assertEquals(OnboardingCopy.availabilityDatePrompt(), other)
        draft = drafts[AGENT_ID]!!
        assertNull(draft.availableFrom)
        assertEquals(OnboardingStep.AVAILABILITY_DATE, draft.step)
        assertEquals(now, draft.modifiedAt)
        val atDateStep = draft

        val saves = saveCount
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.DATE_INVALID)),
            service.onText(AGENT_ID, "15 janvier"),
        )
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.DATE_OUT_OF_RANGE)),
            service.onText(AGENT_ID, "15/01/2028"),
        )
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.DATE_OUT_OF_RANGE)),
            service.onText(AGENT_ID, "17/12/2026"),
        )
        assertEquals(saves, saveCount)
        assertEquals(atDateStep, drafts[AGENT_ID])

        val dated = service.onText(AGENT_ID, "15/01/2027")
        assertEquals(
            ChatReply.one(
                OnboardingCopy.ownerFirstNamePrompt(formatter, LocalDate.of(2027, 1, 15)),
            ),
            dated,
        )
        assertEquals(
            "Étape 5 sur 6 · Propriétaire\nDisponible à partir du 15 janv. 2027.\nPrénom du propriétaire :",
            dated!!.messages.single().text,
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(LocalDate.of(2027, 1, 15), draft.availableFrom)
        assertEquals(OnboardingStep.OWNER_FIRST_NAME, draft.step)
        assertEquals(now, draft.modifiedAt)
        assertEquals(saves + 1, saveCount)
    }

    @Test
    fun `AC5 - owner fields validate and normalize`() {
        storeDraft(OnboardingStep.OWNER_FIRST_NAME) {
            copy(
                rooms = "3",
                bathrooms = 2,
                area = 120,
                price = 150_000L,
                securityDeposit = 2,
                advanceRent = 1,
                leaseTerm = 12,
                availableFrom = LocalDate.of(2027, 1, 15),
            )
        }
        assertEquals(
            OnboardingStep.OWNER_FIRST_NAME,
            drafts[AGENT_ID]!!.step,
        )

        assertEquals(ChatReply.one(OnboardingCopy.ownerLastNamePrompt()), service.onText(AGENT_ID, "  Étienne  "))
        var draft = drafts[AGENT_ID]!!
        assertEquals("Étienne", draft.ownerFirstName)
        assertEquals(OnboardingStep.OWNER_LAST_NAME, draft.step)
        assertEquals(now, draft.modifiedAt)

        assertEquals(ChatReply.one(OnboardingCopy.ownerEmailPrompt()), service.onText(AGENT_ID, "  Nkoulou "))
        draft = drafts[AGENT_ID]!!
        assertEquals("Nkoulou", draft.ownerLastName)
        assertEquals(OnboardingStep.OWNER_EMAIL, draft.step)
        assertEquals(now, draft.modifiedAt)

        assertEquals(
            ChatReply.one(OnboardingCopy.ownerWhatsappPrompt(formatter)),
            service.onText(AGENT_ID, "  Etienne.Nkoulou@Exemple.TEST "),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals("etienne.nkoulou@exemple.test", draft.ownerEmail)
        assertEquals(OnboardingStep.OWNER_WHATSAPP, draft.step)
        assertEquals(now, draft.modifiedAt)

        val recap = service.onText(AGENT_ID, "6 90 00 00 42")
        draft = drafts[AGENT_ID]!!
        assertEquals("+237690000042", draft.ownerWhatsapp)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertEquals(now, draft.modifiedAt)
        assertNotNull(recap)
        assertEquals(2, recap.messages.size)
        assertTrue(recap.messages[0].text.contains("Prénom : Étienne"))
        assertTrue(recap.messages[0].text.contains("Nom : Nkoulou"))
        assertTrue(recap.messages[0].text.contains("E-mail : etienne.nkoulou@exemple.test"))
        assertTrue(recap.messages[0].text.contains("Numéro WhatsApp : +237 6 90 00 00 42"))
    }

    @Test
    fun `AC5 - blank and invalid answers re-ask`() {
        var draft = storeDraft(OnboardingStep.OWNER_FIRST_NAME) {
            copy(availableFrom = LocalDate.of(2027, 1, 15))
        }
        var saves = saveCount
        assertRejected(OnboardingCopy.requiredField(OnboardingCopy.FIRST_NAME_LABEL), service.onText(AGENT_ID, "   "))
        assertRejected(OnboardingCopy.NAME_INVALID, service.onText(AGENT_ID, "Étienne2"))
        assertEquals(saves, saveCount)
        assertEquals(OnboardingStep.OWNER_FIRST_NAME, drafts[AGENT_ID]!!.step)
        assertEquals(draft, drafts[AGENT_ID])

        draft = storeDraft(OnboardingStep.OWNER_LAST_NAME) {
            copy(ownerFirstName = "Étienne", availableFrom = LocalDate.of(2027, 1, 15))
        }
        saves = saveCount
        assertRejected(OnboardingCopy.requiredField(OnboardingCopy.LAST_NAME_LABEL), service.onText(AGENT_ID, ""))
        assertRejected(OnboardingCopy.NAME_INVALID, service.onText(AGENT_ID, "N@koulou"))
        assertEquals(saves, saveCount)
        assertEquals(OnboardingStep.OWNER_LAST_NAME, drafts[AGENT_ID]!!.step)
        assertEquals(draft, drafts[AGENT_ID])

        draft = storeDraft(OnboardingStep.OWNER_EMAIL) {
            copy(ownerFirstName = "Étienne", ownerLastName = "Nkoulou")
        }
        saves = saveCount
        assertRejected(OnboardingCopy.EMAIL_REQUIRED, service.onText(AGENT_ID, "  "))
        assertRejected(OnboardingCopy.EMAIL_INVALID, service.onText(AGENT_ID, "etienne.nkoulou@exemple"))
        assertEquals(saves, saveCount)
        assertEquals(OnboardingStep.OWNER_EMAIL, drafts[AGENT_ID]!!.step)
        assertEquals(draft, drafts[AGENT_ID])

        draft = storeDraft(OnboardingStep.OWNER_WHATSAPP) {
            copy(ownerFirstName = "Étienne", ownerLastName = "Nkoulou", ownerEmail = "etienne.nkoulou@exemple.test")
        }
        saves = saveCount
        assertRejected(OnboardingCopy.WHATSAPP_REQUIRED, service.onText(AGENT_ID, " "))
        assertRejected(OnboardingCopy.WHATSAPP_INVALID, service.onText(AGENT_ID, "abc"))
        assertEquals(saves, saveCount)
        assertEquals(OnboardingStep.OWNER_WHATSAPP, drafts[AGENT_ID]!!.step)
        assertEquals(draft, drafts[AGENT_ID])
    }

    @Test
    fun `AC6 - recap lists every answer and the attestation with Confirmer and Modifier and creates nothing`() {
        fullDraft(OnboardingStep.OWNER_WHATSAPP)

        val reply = service.onText(AGENT_ID, "+237 6 90 00 00 42")

        assertNotNull(reply)
        assertEquals(2, reply.messages.size)
        assertEquals(
            listOf(
                "Récapitulatif",
                "Bien",
                "Transaction : Location",
                "Type de bien : Appartement",
                "Ville : Yaoundé",
                "Quartier : Bastos",
                "Pièces : 3",
                "Salles de bain : 2",
                "Surface : 120 m²",
                "Loyer : 150K FCFA / mois",
                "Dépôt de garantie : 2 mois",
                "Avance : 1 mois",
                "Durée du bail : 12 mois",
                "Disponible à partir du : 15 janv. 2027",
                "Propriétaire",
                "Prénom : Étienne",
                "Nom : Nkoulou",
                "E-mail : etienne.nkoulou@exemple.test",
                "Numéro WhatsApp : +237 6 90 00 00 42",
            ).joinToString("\n"),
            reply.messages[0].text,
        )
        assertTrue(reply.messages[0].buttons.isEmpty())
        assertEquals(
            "En appuyant sur Confirmer, vous attestez :\n" +
                "Je confirme avoir l'accord de mon client pour enregistrer ce mandat.",
            reply.messages[1].text,
        )
        assertEquals(
            listOf(
                ChatButton("Confirmer", action = OnboardingActions.CONFIRM),
                ChatButton("Modifier", action = OnboardingActions.MODIFY),
            ),
            reply.messages[1].buttons,
        )
        val fullCopy = reply.messages.joinToString("\n") { it.text } +
            reply.messages.flatMap { it.buttons }.joinToString("\n") { it.label }
        for (absent in listOf("Annuler", "Photos", "/position", "position", "48 h")) {
            assertFalse(fullCopy.contains(absent, ignoreCase = true), "recap must not contain '$absent'")
        }

        val draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertEquals("+237690000042", draft.ownerWhatsapp)
        assertEquals(now, draft.modifiedAt)
        verify(draftDao).findByAgentId(AGENT_ID)
        verify(draftDao).save(any())
        verifyNoMoreInteractions(draftDao)

        fullDraft(
            OnboardingStep.OWNER_WHATSAPP,
            rooms = null,
            bathrooms = null,
            area = null,
            securityDeposit = null,
            advanceRent = null,
        )
        val emptyReply = service.onText(AGENT_ID, "+237 6 90 00 00 42")!!
        val emptyRecap = emptyReply.messages[0].text
        assertTrue(emptyRecap.contains("Informations clés : Non renseignées"))
        assertTrue(emptyRecap.contains("Dépôt de garantie : Aucun"))
        assertTrue(emptyRecap.contains("Avance : Aucune"))
        assertTrue(emptyRecap.contains("Loyer : 150K FCFA / mois"))
        assertTrue(emptyRecap.contains("Disponible à partir du : 15 janv. 2027"))
        assertFalse(emptyRecap.contains("Pièces :"))
        assertFalse(emptyRecap.contains("Salles de bain :"))
        assertFalse(emptyRecap.contains("Surface :"))
        assertFalse(emptyRecap.contains("Photos"))
        assertFalse(emptyRecap.contains("/position"))
        assertFalse(emptyRecap.contains("Annuler"))
    }

    private fun toCity() {
        service.start(AGENT_ID)
        service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.APARTMENT))
    }

    private fun toNeighbourhoodSector() {
        toCity()
        service.onAction(AGENT_ID, OnboardingActions.city(YAOUNDE_ID))
    }

    private fun toFacts() {
        toNeighbourhoodSector()
        service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BASTOS_ID))
    }

    private fun toRent() {
        toFacts()
        service.onAction(AGENT_ID, OnboardingActions.SKIP)
    }

    private fun storeDraft(
        step: OnboardingStep,
        transform: OnboardingDraftEntity.() -> OnboardingDraftEntity = { this },
    ): OnboardingDraftEntity {
        val draft = OnboardingDraftEntity(
            id = 1L,
            agentId = AGENT_ID,
            step = step,
            propertyType = PropertyType.APARTMENT,
            cityId = YAOUNDE_ID,
            neighborhoodId = BASTOS_ID,
            createdAt = Date(0),
            modifiedAt = Date(0),
        ).transform()
        drafts[AGENT_ID] = draft
        return draft
    }

    private fun draftThroughTerms(step: OnboardingStep): OnboardingDraftEntity = storeDraft(step) {
        copy(
            rooms = "3",
            bathrooms = 2,
            area = 120,
            price = 150_000L,
            securityDeposit = 2,
            advanceRent = 1,
            leaseTerm = 12,
        )
    }

    private fun fullDraft(
        step: OnboardingStep,
        rooms: String? = "3",
        bathrooms: Int? = 2,
        area: Int? = 120,
        securityDeposit: Int? = 2,
        advanceRent: Int? = 1,
    ): OnboardingDraftEntity = storeDraft(step) {
        copy(
            rooms = rooms,
            bathrooms = bathrooms,
            area = area,
            price = 150_000L,
            securityDeposit = securityDeposit,
            advanceRent = advanceRent,
            leaseTerm = 12,
            availableFrom = LocalDate.of(2027, 1, 15),
            ownerFirstName = "Étienne",
            ownerLastName = "Nkoulou",
            ownerEmail = "etienne.nkoulou@exemple.test",
            ownerWhatsapp = "+237690000042",
        )
    }

    private fun assertRejected(message: String, reply: ChatReply?) {
        assertEquals(ChatReply.one(ChatMessage(message)), reply)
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
        private const val UNVERIFIED_AGENT_ID = 8L

        private const val YAOUNDE_ID = 10L
        private const val DOUALA_ID = 20L
        private const val BAMENDA_ID = 30L
        private const val KRIBI_ID = 40L
        private const val MONTREAL_ID = 50L

        private const val BASTOS_ID = 100L
        private const val BIYEM_ASSI_ID = 101L
        private const val NLONGKAK_ID = 102L
        private const val ANGUISSA_ID = 103L
        private const val EKIE_ID = 104L
        private const val EKOUDOU_ID = 105L
        private const val EKOUNOU_ID = 106L
        private const val MVOG_MBI_ID = 107L

        private const val AKWA_ID = 200L
        private const val BONANJO_ID = 201L
        private const val BONAPRISO_ID = 202L

        private const val MPALLA_ID = 300L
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
