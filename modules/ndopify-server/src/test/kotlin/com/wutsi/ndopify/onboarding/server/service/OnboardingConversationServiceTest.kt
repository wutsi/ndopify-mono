package com.wutsi.ndopify.onboarding.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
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
import com.wutsi.ndopify.onboarding.server.conversation.ChatSpan
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingAmenity
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingEdit
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingRules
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
import kotlin.test.assertFailsWith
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
        doReturn(unverifiedAgent).whenever(agentService).findWithNeighborhoodsById(UNVERIFIED_AGENT_ID)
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
    fun `AC1 - start sends the intro and transaction question and keeps a draft`() {
        val reply = service.start(AGENT_ID)

        assertEquals(OnboardingCopy.entry(48), reply)
        assertEquals(2, reply.messages.size)
        assertEquals("Ajouter un bien\n" + OnboardingCopy.intro(48), reply.messages[0].text)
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
    fun `AC1 - an agent no longer KYC-verified is refused on answer, edit and confirm without changing the draft`() {
        val draft = fullDraft(OnboardingStep.RECAP)
        val saves = saveCount
        doReturn(verifiedAgent.copy(party = verifiedAgent.party.copy(kycStatus = KycStatus.REJECTED)))
            .whenever(agentService).findWithNeighborhoodsById(AGENT_ID)

        val expected = OnboardingCopy.unverified(tenant.partnerCentralUrl)
        assertEquals(expected, service.onText(AGENT_ID, "3 mois"))
        assertEquals(expected, service.onAction(AGENT_ID, OnboardingActions.MODIFY))
        assertEquals(expected, service.onAction(AGENT_ID, OnboardingActions.CONFIRM))

        assertEquals(saves, saveCount)
        assertEquals(draft, drafts[AGENT_ID])
        verifyNoInteractions(creationService)
    }

    @Test
    fun `onText returns null without a draft or for commands and onAction ignores non-start actions without a draft`() {
        assertNull(service.onText(AGENT_ID, "Bonjour"))
        assertNull(service.onAction(AGENT_ID, OnboardingActions.MODIFY))
        assertNull(service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.APARTMENT)))
        assertTrue(drafts.isEmpty())
        assertEquals(0, saveCount)

        assertEquals(OnboardingCopy.entry(48), service.onAction(AGENT_ID, OnboardingActions.START))
        assertNotNull(drafts[AGENT_ID])
        val saves = saveCount

        assertNull(service.onText(AGENT_ID, "/annuler"))
        assertNull(service.onText(AGENT_ID, "/commande"))
        assertEquals(OnboardingCopy.transactionPrompt(), service.onText(AGENT_ID, "Location"))
        assertEquals(OnboardingCopy.transactionPrompt(), service.onAction(AGENT_ID, "unknown"))
        assertEquals(saves + 2, saveCount)
        assertEquals(OnboardingStep.TRANSACTION, drafts[AGENT_ID]!!.step)
    }

    @Test
    fun `START action offers Reprendre and Recommencer on an existing draft without resetting it`() {
        fullDraft(OnboardingStep.FACTS)
        drafts[AGENT_ID] = drafts[AGENT_ID]!!.copy(
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.HOUSE,
            cityId = DOUALA_ID,
            neighborhoodId = BONAPRISO_ID,
            changingTransaction = true,
        )
        val original = drafts[AGENT_ID]!!
        val originalCreatedAt = original.createdAt

        val reply = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.START))

        assertEquals(1, reply.messages.size)
        val message = reply.messages.single()
        assertEquals("Brouillon en cours", message.text.lines().first())
        assertEquals(
            OnboardingCopy.draftExists("Vente · Villa, maison · Douala — Bonapriso", 4),
            message.text.removePrefix("Brouillon en cours\n"),
        )
        assertEquals(
            listOf(
                ChatButton("Reprendre", action = OnboardingActions.RESUME),
                ChatButton("Recommencer", action = OnboardingActions.RESTART),
            ),
            message.buttons,
        )
        val draft = drafts[AGENT_ID]!!
        assertEquals(original.id, draft.id)
        assertEquals(OnboardingStep.FACTS, draft.step)
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(PropertyType.HOUSE, draft.propertyType)
        assertEquals(DOUALA_ID, draft.cityId)
        assertEquals(BONAPRISO_ID, draft.neighborhoodId)
        assertEquals("3", draft.rooms)
        assertEquals("Étienne", draft.ownerFirstName)
        assertEquals(originalCreatedAt, draft.createdAt)
        assertEquals(now, draft.modifiedAt)
        verify(discardService, never()).discard(any())
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC1 - start keeps the transaction step and the category prompt follows the transaction choice`() {
        val entry = service.start(AGENT_ID)
        assertEquals(OnboardingCopy.entry(48), entry)
        assertEquals("Étape 1 sur 8 · Transaction\nLocation ou vente ?", entry.messages[1].text)
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.TRANSACTION, draft.step)
        assertNull(draft.propertyCategory)
        assertNull(draft.propertyType)

        val category = service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.RENTAL))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.categoryPrompt(), "Location"), category)
        assertEquals(
            "Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?",
            category.messages.single().text,
        )
        assertEquals(
            listOf("Résidentiel", "Commercial"),
            category.messages.single().buttons.map { it.label },
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, draft.step)
        assertEquals(ListingType.RENTAL, draft.listingType)
        assertNull(draft.propertyCategory)
        assertNull(draft.propertyType)
        assertEquals(now, draft.modifiedAt)

        val saves = saveCount
        val invalid = service.onText(AGENT_ID, "Appartement")
        assertEquals(OnboardingCopy.categoryInvalidPrompt(), invalid)
        assertEquals(OnboardingCopy.CATEGORY_INVALID, invalid!!.messages[0].text)
        assertEquals(OnboardingCopy.categoryPrompt().messages.single(), invalid.messages[1])
        assertEquals(saves + 1, saveCount)
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, drafts[AGENT_ID]!!.step)

        val type = service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL))!!
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL), "Résidentiel"),
            type,
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(PropertyCategory.RESIDENTIAL, draft.propertyCategory)
        assertEquals(OnboardingStep.PROPERTY_TYPE, draft.step)
        assertNull(draft.propertyType)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC2 - residential and commercial type questions accept only their category's rental types`() {
        service.start(AGENT_ID)
        service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.RENTAL))
        val residential = service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL))!!
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL), "Résidentiel"),
            residential,
        )
        assertEquals(
            listOf("Appartement", "Villa, maison", "Chambre", "Studio", "Duplex", "Retour"),
            residential.messages.single().buttons.map { it.label },
        )

        val savesAtType = saveCount
        val invalidText = service.onText(AGENT_ID, "Appartement")
        assertEquals(OnboardingCopy.typeInvalidPrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL), invalidText)
        assertEquals(OnboardingCopy.INVALID_TYPE, invalidText!!.messages[0].text)
        assertEquals(savesAtType + 1, saveCount)
        assertEquals(OnboardingStep.PROPERTY_TYPE, drafts[AGENT_ID]!!.step)

        val saves = saveCount
        assertEquals(
            OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL),
            service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.OFFICE)),
        )
        assertEquals(
            OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL),
            service.onAction(AGENT_ID, "type:type-more"),
        )
        assertEquals(
            OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL),
            service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.UNKNOWN)),
        )
        assertEquals(saves + 3, saveCount)
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_TYPE, draft.step)
        assertEquals(PropertyCategory.RESIDENTIAL, draft.propertyCategory)
        assertNull(draft.propertyType)

        assertEquals(
            OnboardingCopy.categoryPrompt(),
            service.onAction(AGENT_ID, OnboardingActions.TYPE_BACK),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, draft.step)
        assertNull(draft.propertyCategory)
        assertNull(draft.propertyType)

        val commercial = service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.COMMERCIAL))!!
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.typePrompt(PropertyCategory.COMMERCIAL, ListingType.RENTAL), "Commercial"),
            commercial,
        )
        assertEquals(
            listOf("Bureau", "Boutique, local commercial", "Entrepôt, local industriel", "Retour"),
            commercial.messages.single().buttons.map { it.label },
        )
        assertEquals(
            OnboardingCopy.typePrompt(PropertyCategory.COMMERCIAL, ListingType.RENTAL),
            service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.APARTMENT)),
        )
        val selected = service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.OFFICE))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.cityPrompt(YAOUNDE_ID, "Yaoundé"), "Bureau"), selected)
        draft = drafts[AGENT_ID]!!
        assertEquals(PropertyCategory.COMMERCIAL, draft.propertyCategory)
        assertEquals(PropertyType.OFFICE, draft.propertyType)
        assertEquals(OnboardingStep.CITY, draft.step)
        assertEquals(now, draft.modifiedAt)

        restart()
        service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.RENTAL))
        service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL))
        val apartment = service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.APARTMENT))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.cityPrompt(YAOUNDE_ID, "Yaoundé"), "Appartement"), apartment)
        draft = drafts[AGENT_ID]!!
        assertEquals(PropertyCategory.RESIDENTIAL, draft.propertyCategory)
        assertEquals(PropertyType.APARTMENT, draft.propertyType)
        assertEquals(OnboardingStep.CITY, draft.step)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC2 - a transaction change keeps a fitting category and type and re-asks category for a rental Chambre to Vente`() {
        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.transactionPrompt(), "Transaction"),
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.TRANSACTION)),
        )
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.TRANSACTION, draft.step)
        assertTrue(draft.changingTransaction)
        assertEquals(PropertyCategory.RESIDENTIAL, draft.propertyCategory)
        assertEquals(PropertyType.APARTMENT, draft.propertyType)

        val salePrice = service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.SALE))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.salePricePrompt(formatter), "Vente"), salePrice)
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.SALE_PRICE, draft.step)
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(PropertyCategory.RESIDENTIAL, draft.propertyCategory)
        assertEquals(PropertyType.APARTMENT, draft.propertyType)
        assertTrue(draft.changingTransaction)
        assertNull(draft.price)

        fullDraft(OnboardingStep.RECAP)
        drafts[AGENT_ID] = drafts[AGENT_ID]!!.copy(
            listingType = ListingType.RENTAL,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.ROOM,
        )
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.TRANSACTION))
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.categoryPrompt(), "Vente"),
            service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.SALE)),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, draft.step)
        assertNull(draft.propertyCategory)
        assertNull(draft.propertyType)
        assertEquals(ListingType.SALE, draft.listingType)
        assertTrue(draft.changingTransaction)

        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.SALE),
                "Résidentiel",
            ),
            service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL)),
        )
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.salePricePrompt(formatter), "Villa, maison"),
            service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.HOUSE)),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.SALE_PRICE, draft.step)
        assertEquals(PropertyCategory.RESIDENTIAL, draft.propertyCategory)
        assertEquals(PropertyType.HOUSE, draft.propertyType)
        assertTrue(draft.changingTransaction)

        val recap = service.onText(AGENT_ID, "45M FCFA")!!
        assertEquals(OnboardingCopy.recap(drafts[AGENT_ID]!!, "Yaoundé", "Bastos", formatter), recap)
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.changingTransaction)
        assertEquals(45_000_000L, draft.price)

        fullDraft(OnboardingStep.RECAP)
        drafts[AGENT_ID] = drafts[AGENT_ID]!!.copy(
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.COMMERCIAL,
            propertyType = PropertyType.BUILDING,
        )
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.TRANSACTION))
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.categoryPrompt(), "Location"),
            service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.RENTAL)),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, draft.step)
        assertNull(draft.propertyCategory)
        assertNull(draft.propertyType)
        assertEquals(ListingType.RENTAL, draft.listingType)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC3 - editing Type de bien restarts at category and updates the recap`() {
        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val category = service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.TYPE))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.categoryPrompt(), "Type de bien"), category)
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, draft.step)
        assertTrue(draft.editing)
        assertNull(draft.propertyCategory)
        assertNull(draft.propertyType)

        val type = service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.COMMERCIAL))!!
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.typePrompt(PropertyCategory.COMMERCIAL, ListingType.RENTAL), "Commercial"),
            type,
        )
        val done = service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.OFFICE))!!
        assertEquals(3, done.messages.size)
        assertEquals(OnboardingCopy.UPDATED, done.messages[0].text)
        assertTrue(done.messages[1].text.contains("Type de bien : Bureau"))
        assertEquals(OnboardingCopy.confirmationPrompt(), done.messages[2])
        draft = drafts[AGENT_ID]!!
        assertEquals(PropertyCategory.COMMERCIAL, draft.propertyCategory)
        assertEquals(PropertyType.OFFICE, draft.propertyType)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC5 - existing invalid rental drafts return to the category question keeping other answers`() {
        storeDraft(OnboardingStep.CITY) {
            copy(propertyCategory = PropertyCategory.RESIDENTIAL, propertyType = PropertyType.LAND)
        }
        val land = service.onText(AGENT_ID, "Yaoundé")
        assertEquals(OnboardingCopy.categoryInvalidPrompt(), land)
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, draft.step)
        assertNull(draft.propertyCategory)
        assertNull(draft.propertyType)
        assertEquals(YAOUNDE_ID, draft.cityId)
        assertEquals(BASTOS_ID, draft.neighborhoodId)
        assertEquals(now, draft.modifiedAt)

        fullDraft(OnboardingStep.RECAP)
        drafts[AGENT_ID] = drafts[AGENT_ID]!!.copy(
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.BUILDING,
        )
        val building = service.onText(AGENT_ID, "bonjour")
        assertEquals(OnboardingCopy.categoryInvalidPrompt(), building)
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, draft.step)
        assertNull(draft.propertyCategory)
        assertNull(draft.propertyType)
        assertEquals("Étienne", draft.ownerFirstName)
        assertEquals(150_000L, draft.price)
        assertEquals(YAOUNDE_ID, draft.cityId)

        storeDraft(OnboardingStep.UNKNOWN) {
            copy(propertyCategory = null, propertyType = null)
        }
        assertEquals(OnboardingCopy.categoryInvalidPrompt(), service.onText(AGENT_ID, "bonjour"))
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, draft.step)
        assertNull(draft.propertyCategory)
        assertNull(draft.propertyType)

        storeDraft(OnboardingStep.PROPERTY_TYPE) {
            copy(propertyCategory = null, propertyType = null)
        }
        assertEquals(OnboardingCopy.categoryInvalidPrompt(), service.onText(AGENT_ID, "bonjour"))
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, draft.step)
        assertNull(draft.propertyCategory)
        assertNull(draft.propertyType)

        storeDraft(OnboardingStep.CITY)
        val valid = service.onAction(AGENT_ID, OnboardingActions.city(YAOUNDE_ID))!!
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.neighbourhoodSectorPrompt("Yaoundé", coveredYaounde), "Yaoundé"),
            valid,
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.NEIGHBOURHOOD_SECTOR, draft.step)
        assertEquals(PropertyCategory.RESIDENTIAL, draft.propertyCategory)
        assertEquals(PropertyType.APARTMENT, draft.propertyType)
    }

    @Test
    fun `AC2 - registered city is preselected and other city search works`() {
        toCity()
        assertEquals(OnboardingStep.CITY, drafts[AGENT_ID]!!.step)

        val cityListReply = service.onAction(AGENT_ID, OnboardingActions.CITY_OTHER)!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.cityListPrompt(cityList), "Autre ville"), cityListReply)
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
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.neighbourhoodSectorPrompt("Yaoundé", coveredYaounde), "Yaoundé"),
            registeredReply,
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(YAOUNDE_ID, draft.cityId)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_SECTOR, draft.step)
    }

    @Test
    fun `AC2 - covered neighbourhoods come first with Autre quartier`() {
        toCity()

        val sector = service.onAction(AGENT_ID, OnboardingActions.city(YAOUNDE_ID))!!

        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.neighbourhoodSectorPrompt("Yaoundé", coveredYaounde), "Yaoundé"),
            sector,
        )
        assertEquals(
            "Étape 3 sur 8 · Quartier\nVotre secteur à Yaoundé :",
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
        assertEquals(OnboardingCopy.answering(OnboardingCopy.roomsPrompt(), "Biyem-Assi"), selected)
        draft = drafts[AGENT_ID]!!
        assertEquals(BIYEM_ASSI_ID, draft.neighborhoodId)
        assertEquals(OnboardingStep.FACTS, draft.step)
        assertEquals(now, draft.modifiedAt)
    }

    @Test
    fun `AC2 - all neighbourhoods list shows the count and typed search filters it`() {
        toNeighbourhoodSector()

        val other = service.onAction(AGENT_ID, OnboardingActions.NEIGHBOURHOOD_OTHER)!!

        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.neighbourhoodOtherPrompt("Yaoundé", 8, yaoundeNeighbourhoods),
                "Autre quartier",
            ),
            other,
        )
        assertEquals(
            "Étape 3 sur 8 · Quartier\nTous les quartiers de Yaoundé (8). " +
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
            "Étape 3 sur 8 · Quartier\nQuartiers de Yaoundé pour « ek » :",
            searchReply!!.messages.single().text,
        )
        assertEquals(saves + 1, saveCount)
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
        assertEquals(OnboardingCopy.answering(OnboardingCopy.roomsPrompt(), "Ekié"), selected)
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

        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.neighbourhoodCityPrompt("Douala", 3, doualaNeighbourhoods), "Douala"),
            reply,
        )
        assertEquals(
            "Étape 3 sur 8 · Quartier\nChoisissez le quartier à Douala (3 quartiers). " +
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
        assertEquals(saves + 1, saveCount)

        val picked = service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BONAPRISO_ID))
        assertEquals(OnboardingCopy.answering(OnboardingCopy.roomsPrompt(), "Bonapriso"), picked)
        draft = drafts[AGENT_ID]!!
        assertEquals(BONAPRISO_ID, draft.neighborhoodId)
        assertEquals(OnboardingStep.FACTS, draft.step)
    }

    @Test
    fun `AC2 - invalid and no-match answers are re-asked without storing`() {
        service.start(AGENT_ID)
        service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.RENTAL))
        val atCategory = saveCount
        val invalidCategory = service.onText(AGENT_ID, "Résidentiel")
        assertEquals(OnboardingCopy.categoryInvalidPrompt(), invalidCategory)
        assertEquals(OnboardingCopy.CATEGORY_INVALID, invalidCategory!!.messages[0].text)
        assertEquals(OnboardingCopy.categoryPrompt().messages.single(), invalidCategory.messages[1])
        assertEquals(atCategory + 1, saveCount)
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, drafts[AGENT_ID]!!.step)
        assertEquals(
            OnboardingCopy.categoryPrompt(),
            service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.APARTMENT)),
        )
        assertEquals(
            OnboardingCopy.categoryPrompt(),
            service.onAction(AGENT_ID, OnboardingActions.TYPE_BACK),
        )
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, drafts[AGENT_ID]!!.step)

        service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL))
        val saves = saveCount
        val invalidType = service.onText(AGENT_ID, "Appartement")
        assertEquals(OnboardingCopy.typeInvalidPrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL), invalidType)
        assertEquals(OnboardingCopy.INVALID_TYPE, invalidType!!.messages[0].text)
        assertEquals(
            OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL).messages.single(),
            invalidType.messages[1],
        )
        assertEquals(
            listOf("Appartement", "Villa, maison", "Chambre", "Studio", "Duplex", "Retour"),
            invalidType.messages[1].buttons.map { it.label },
        )
        assertEquals(
            OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        assertEquals(saves + 2, saveCount)
        assertEquals(OnboardingStep.PROPERTY_TYPE, drafts[AGENT_ID]!!.step)

        assertEquals(
            OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL),
            service.onAction(AGENT_ID, "type:type-more"),
        )
        assertEquals(OnboardingStep.PROPERTY_TYPE, drafts[AGENT_ID]!!.step)

        service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.APARTMENT))
        service.onAction(AGENT_ID, OnboardingActions.CITY_OTHER)
        val atCityList = saveCount

        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.CITY_NO_MATCH)),
            service.onText(AGENT_ID, "Garoua"),
        )
        assertEquals(OnboardingCopy.cityListPrompt(cityList), service.onAction(AGENT_ID, OnboardingActions.city(MONTREAL_ID)))
        assertEquals(OnboardingCopy.cityListPrompt(cityList), service.onAction(AGENT_ID, OnboardingActions.city(9999L)))
        assertEquals(atCityList + 3, saveCount)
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
        assertEquals(atSector + 3, saveCount)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_SECTOR, drafts[AGENT_ID]!!.step)

        service.onAction(AGENT_ID, OnboardingActions.NEIGHBOURHOOD_OTHER)
        val atList = saveCount
        val listPrompt = OnboardingCopy.neighbourhoodOtherPrompt("Yaoundé", 8, yaoundeNeighbourhoods)
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.NEIGHBOURHOOD_NO_MATCH)),
            service.onText(AGENT_ID, "Bonapriso"),
        )
        assertEquals(listPrompt, service.onAction(AGENT_ID, OnboardingActions.neighbourhood(AKWA_ID)))
        assertEquals(atList + 2, saveCount)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_LIST, drafts[AGENT_ID]!!.step)

        assertNull(service.onText(AGENT_ID, "/annuler"))
        assertEquals(atList + 2, saveCount)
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
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.neighbourhoodCityPrompt("Douala", 3, doualaNeighbourhoods), "Douala"),
            selected,
        )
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
        assertEquals(OnboardingCopy.answering(OnboardingCopy.roomsPrompt(), "Ekié"), picked)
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
        assertEquals(saves + 2, saveCount)
        assertEquals(rentDraft, drafts[AGENT_ID])

        val atRecap = fullDraft(OnboardingStep.RECAP)
        val recapSaveCount = saveCount
        val expectedRecap = OnboardingCopy.recap(atRecap, "Yaoundé", "Bastos", formatter)
        for (action in listOf(
            OnboardingActions.edit(OnboardingEdit.RENT),
            OnboardingActions.RECAP,
        )) {
            assertEquals(expectedRecap, service.onAction(AGENT_ID, action))
        }
        assertEquals(recapSaveCount + 2, saveCount)
        assertEquals(atRecap, drafts[AGENT_ID])
    }

    @Test
    fun `AC1 - rooms prompt offers 1-4, 5 et plus and Passer, stores the count or 5+ and re-asks typed replies`() {
        toFacts()
        val atRooms = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.FACTS, atRooms.step)
        val prompt = OnboardingCopy.roomsPrompt()
        assertEquals(
            "Étape 4 sur 8 · Informations clés (optionnel)\nCombien de pièces ?",
            prompt.messages.single().text,
        )
        assertEquals(
            listOf("1", "2", "3", "4", "5 et +", "Passer"),
            prompt.messages.single().buttons.map { it.label },
        )
        assertEquals(
            listOf("rooms:1", "rooms:2", "rooms:3", "rooms:4", "rooms:5+", "skip"),
            prompt.messages.single().buttons.map { it.action },
        )

        val saves = saveCount
        assertEquals(prompt, service.onText(AGENT_ID, "trois"))
        assertEquals(prompt, service.onAction(AGENT_ID, OnboardingActions.rooms("9")))
        assertEquals(saves + 2, saveCount)
        assertEquals(atRooms, drafts[AGENT_ID])

        val bathrooms = service.onAction(AGENT_ID, OnboardingActions.rooms("3"))
        assertEquals(OnboardingCopy.answering(OnboardingCopy.bathroomsPrompt(), "3"), bathrooms)
        var draft = drafts[AGENT_ID]!!
        assertEquals("3", draft.rooms)
        assertEquals(OnboardingStep.FACTS_BATHROOMS, draft.step)
        assertEquals(now, draft.modifiedAt)

        toFacts()
        val fivePlus = service.onAction(AGENT_ID, OnboardingActions.rooms("5+"))
        assertEquals(OnboardingCopy.answering(OnboardingCopy.bathroomsPrompt(), "5 et +"), fivePlus)
        draft = drafts[AGENT_ID]!!
        assertEquals("5+", draft.rooms)
        assertEquals(OnboardingStep.FACTS_BATHROOMS, draft.step)
        assertNull(draft.bathrooms)
        assertNull(draft.area)
    }

    @Test
    fun `AC2 - bathrooms prompt offers 1-4 and Passer, stores the integer and re-asks typed replies`() {
        toBathrooms()
        val atBathrooms = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.FACTS_BATHROOMS, atBathrooms.step)
        val prompt = OnboardingCopy.bathroomsPrompt()
        assertEquals(
            "Étape 4 sur 8 · Informations clés (optionnel)\nCombien de salles de bain ?",
            prompt.messages.single().text,
        )
        assertEquals(
            listOf("1", "2", "3", "4", "Passer"),
            prompt.messages.single().buttons.map { it.label },
        )
        assertEquals(
            listOf("bathrooms:1", "bathrooms:2", "bathrooms:3", "bathrooms:4", "skip"),
            prompt.messages.single().buttons.map { it.action },
        )

        val saves = saveCount
        assertEquals(prompt, service.onText(AGENT_ID, "deux"))
        assertEquals(prompt, service.onAction(AGENT_ID, "bathrooms:5"))
        assertEquals(saves + 2, saveCount)
        assertEquals(atBathrooms, drafts[AGENT_ID])

        val area = service.onAction(AGENT_ID, OnboardingActions.bathrooms(2))
        assertEquals(OnboardingCopy.answering(OnboardingCopy.areaPrompt(), "2"), area)
        val draft = drafts[AGENT_ID]!!
        assertEquals("3", draft.rooms)
        assertEquals(2, draft.bathrooms)
        assertEquals(OnboardingStep.FACTS_AREA, draft.step)
        assertEquals(now, draft.modifiedAt)
    }

    @Test
    fun `AC3 - area prompt takes value only, validates and stores or re-asks`() {
        toArea()
        val atArea = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.FACTS_AREA, atArea.step)
        assertEquals(
            "Étape 4 sur 8 · Informations clés (optionnel)\nQuelle est la surface ? (en m²)",
            OnboardingCopy.areaPrompt().messages.single().text,
        )
        assertEquals(
            listOf(ChatButton("Passer", action = OnboardingActions.SKIP)),
            OnboardingCopy.areaPrompt().messages.single().buttons,
        )

        val saves = saveCount
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.AREA_INVALID)),
            service.onText(AGENT_ID, "100 mètres"),
        )
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.AREA_INVALID)),
            service.onText(AGENT_ID, "0"),
        )
        assertEquals(saves + 2, saveCount)
        assertEquals(atArea, drafts[AGENT_ID])

        val furniture = service.onText(AGENT_ID, "1 200 m²")
        assertEquals(OnboardingCopy.furniturePrompt(), furniture)
        val draft = drafts[AGENT_ID]!!
        assertEquals(1200, draft.area)
        assertEquals(OnboardingStep.FURNITURE, draft.step)
        assertEquals(now, draft.modifiedAt)
    }

    @Test
    fun `AC4 - Passer on each key fact leaves it empty, advances and all three are asked`() {
        service.start(AGENT_ID)
        service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.RENTAL))
        service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.COMMERCIAL))
        service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.OFFICE))
        service.onAction(AGENT_ID, OnboardingActions.city(YAOUNDE_ID))
        val rooms = service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BASTOS_ID))
        assertEquals(OnboardingCopy.answering(OnboardingCopy.roomsPrompt(), "Bastos"), rooms)
        assertEquals(OnboardingStep.FACTS, drafts[AGENT_ID]!!.step)

        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.bathroomsPrompt(), OnboardingCopy.SKIP_LABEL),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        var draft = drafts[AGENT_ID]!!
        assertNull(draft.rooms)
        assertEquals(OnboardingStep.FACTS_BATHROOMS, draft.step)

        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.areaPrompt(), OnboardingCopy.SKIP_LABEL),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        draft = drafts[AGENT_ID]!!
        assertNull(draft.rooms)
        assertNull(draft.bathrooms)
        assertEquals(OnboardingStep.FACTS_AREA, draft.step)

        val water = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        draft = drafts[AGENT_ID]!!
        assertNull(draft.rooms)
        assertNull(draft.bathrooms)
        assertNull(draft.area)
        assertEquals(OnboardingStep.AMENITIES_WATER, draft.step)
        assertEquals("Réponse : Passer", water.answerLine)
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, draft).messages, water.messages)

        val electricity = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.AMENITIES_ELECTRICITY, draft.step)
        assertEquals("Réponse : Passer", electricity.answerLine)
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ELECTRICITY, draft).messages, electricity.messages)

        val access = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.AMENITIES_ACCESS, draft.step)
        assertEquals("Réponse : Passer", access.answerLine)

        val rent = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        assertEquals("Réponse : Passer", rent.answerLine)
        assertEquals(OnboardingCopy.rentPrompt(formatter).messages, rent.messages)
        draft = drafts[AGENT_ID]!!
        assertNull(draft.rooms)
        assertNull(draft.bathrooms)
        assertNull(draft.area)
        assertEquals(OnboardingStep.RENT, draft.step)
        assertEquals(now, draft.modifiedAt)
    }

    @Test
    fun `AC5 - editing key facts re-walks the three prompts, Passer keeps existing answers and new answers replace them`() {
        fullDraft(OnboardingStep.RECAP)
        drafts[AGENT_ID] = drafts[AGENT_ID]!!.copy(furnitureType = FurnitureType.UNFURNISHED)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.roomsPrompt(), "Informations clés"),
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.FACTS)),
        )
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.FACTS, draft.step)
        assertTrue(draft.editing)
        assertEquals("3", draft.rooms)

        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.bathroomsPrompt(), OnboardingCopy.SKIP_LABEL),
            service.onAction(AGENT_ID, OnboardingActions.SKIP),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals("3", draft.rooms)
        assertEquals(OnboardingStep.FACTS_BATHROOMS, draft.step)
        assertTrue(draft.editing)

        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.areaPrompt(), "4"),
            service.onAction(AGENT_ID, OnboardingActions.bathrooms(4)),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(4, draft.bathrooms)
        assertEquals(OnboardingStep.FACTS_AREA, draft.step)
        assertTrue(draft.editing)

        val furniture = service.onText(AGENT_ID, "130")!!
        assertEquals(OnboardingCopy.furniturePrompt(), furniture)
        assertNull(furniture.answerLine)
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.FURNITURE, draft.step)
        assertTrue(draft.editing)
        assertEquals(130, draft.area)
        assertEquals(FurnitureType.UNFURNISHED, draft.furnitureType)

        val done = service.onAction(AGENT_ID, OnboardingActions.SKIP)!!
        assertEquals("Réponse : Passer", done.answerLine)
        assertEquals(3, done.messages.size)
        assertEquals(OnboardingCopy.FACTS_UPDATED, done.messages[0].text)
        assertTrue(done.messages[0].buttons.isEmpty())
        assertTrue(done.messages[1].text.contains("Pièces : 3"))
        assertTrue(done.messages[1].text.contains("Salles de bain : 4"))
        assertTrue(done.messages[1].text.contains("Surface : 130 m²"))
        assertTrue(done.messages[1].text.contains("Meublé : Non meublé"))
        assertEquals(OnboardingCopy.confirmationPrompt(), done.messages[2])
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        assertEquals("3", draft.rooms)
        assertEquals(4, draft.bathrooms)
        assertEquals(130, draft.area)
        assertEquals(FurnitureType.UNFURNISHED, draft.furnitureType)
        assertEquals(now, draft.modifiedAt)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC6 - a draft persisted at FACTS resumes at the rooms question without failure`() {
        storeDraft(OnboardingStep.FACTS)
        assertEquals(OnboardingCopy.roomsPrompt(), service.onText(AGENT_ID, "trois"))
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.FACTS, draft.step)
        assertNull(draft.rooms)

        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.bathroomsPrompt(), "5 et +"),
            service.onAction(AGENT_ID, OnboardingActions.rooms("5+")),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.FACTS_BATHROOMS, draft.step)
        assertEquals("5+", draft.rooms)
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
        assertEquals(saves + 3, saveCount)
        assertEquals(OnboardingStep.RENT, drafts[AGENT_ID]!!.step)

        val depositReply = service.onText(AGENT_ID, "150K FCFA")
        assertEquals(OnboardingCopy.depositPrompt(), depositReply)
        var draft = drafts[AGENT_ID]!!
        assertEquals(150_000L, draft.price)
        assertEquals(OnboardingStep.DEPOSIT, draft.step)
        assertEquals(now, draft.modifiedAt)
        assertEquals(saves + 4, saveCount)

        assertEquals(OnboardingCopy.advancePrompt(), service.onText(AGENT_ID, "2"))
        assertEquals(OnboardingCopy.leaseTermPrompt(), service.onText(AGENT_ID, "1"))
        assertEquals(OnboardingCopy.availabilityPrompt(), service.onText(AGENT_ID, "12 mois"))
        assertEquals(
            OnboardingCopy.answering(
                ChatReply.one(OnboardingCopy.ownerFirstNamePrompt(formatter, today)),
                "Maintenant",
            ),
            service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.NOW)),
        )
        assertEquals(ChatReply.one(OnboardingCopy.ownerLastNamePrompt()), service.onText(AGENT_ID, "Étienne"))
        assertEquals(ChatReply.one(OnboardingCopy.ownerEmailPrompt()), service.onText(AGENT_ID, "Nkoulou"))
        assertEquals(
            ChatReply.one(OnboardingCopy.ownerWhatsappPrompt(formatter)),
            service.onText(AGENT_ID, "etienne.nkoulou@exemple.test"),
        )
        val photoPrompt = service.onText(AGENT_ID, "+237 6 90 00 00 42")!!
        assertEquals(OnboardingCopy.photosPrompt(), photoPrompt)
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PHOTOS, draft.step)
        val recap = service.onAction(AGENT_ID, OnboardingActions.SKIP)!!
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertTrue(recap.messages[1].text.contains("Loyer : 150K FCFA / mois"))
        assertTrue(recap.messages[1].text.contains("Photos\nPhotos : Aucune"))
    }

    @Test
    fun `AC3 - deposit, advance and lease term validation`() {
        storeDraft(OnboardingStep.DEPOSIT) { copy(price = 150_000L) }
        val saves = saveCount

        assertEquals(ChatReply.one(ChatMessage(OnboardingCopy.MONTHS_INVALID)), service.onText(AGENT_ID, "25"))
        assertEquals(ChatReply.one(ChatMessage(OnboardingCopy.MONTHS_INVALID)), service.onText(AGENT_ID, "-1"))
        assertEquals(ChatReply.one(ChatMessage(OnboardingCopy.MONTHS_INVALID)), service.onText(AGENT_ID, "2,5"))
        assertEquals(saves + 3, saveCount)
        assertEquals(OnboardingStep.DEPOSIT, drafts[AGENT_ID]!!.step)

        assertEquals(OnboardingCopy.advancePrompt(), service.onText(AGENT_ID, "2 mois"))
        var draft = drafts[AGENT_ID]!!
        assertEquals(2, draft.securityDeposit)
        assertEquals(OnboardingStep.ADVANCE, draft.step)
        assertEquals(now, draft.modifiedAt)
        assertEquals(saves + 4, saveCount)

        val atAdvance = saveCount
        assertEquals(ChatReply.one(ChatMessage(OnboardingCopy.MONTHS_INVALID)), service.onText(AGENT_ID, "25"))
        assertEquals(atAdvance + 1, saveCount)
        assertEquals(OnboardingCopy.leaseTermPrompt(), service.onText(AGENT_ID, "1 mois"))
        draft = drafts[AGENT_ID]!!
        assertEquals(1, draft.advanceRent)
        assertEquals(OnboardingStep.LEASE_TERM, draft.step)
        assertEquals(now, draft.modifiedAt)

        val atLease = saveCount
        assertEquals(ChatReply.one(ChatMessage(OnboardingCopy.LEASE_TERM_INVALID)), service.onText(AGENT_ID, "0"))
        assertEquals(ChatReply.one(ChatMessage(OnboardingCopy.LEASE_TERM_INVALID)), service.onText(AGENT_ID, "13"))
        assertEquals(ChatReply.one(ChatMessage(OnboardingCopy.LEASE_TERM_INVALID)), service.onText(AGENT_ID, "12,5"))
        assertEquals(atLease + 3, saveCount)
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
            OnboardingCopy.answering(
                ChatReply.one(
                    OnboardingCopy.ownerFirstNamePrompt(formatter, LocalDate.of(2026, 12, 18)),
                ),
                "Maintenant",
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
            OnboardingCopy.answering(
                ChatReply.one(
                    OnboardingCopy.ownerFirstNamePrompt(formatter, LocalDate.of(2027, 1, 18)),
                ),
                "1 mois",
            ),
            oneMonth,
        )
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\nDisponible à partir du 18 janv. 2027.\nPrénom du propriétaire :",
            oneMonth!!.messages.single().text,
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(LocalDate.of(2027, 1, 18), draft.availableFrom)
        assertEquals(OnboardingStep.OWNER_FIRST_NAME, draft.step)

        draftThroughTerms(OnboardingStep.AVAILABILITY)
        val threeMonths = service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.THREE_MONTHS))
        assertEquals(
            OnboardingCopy.answering(
                ChatReply.one(
                    OnboardingCopy.ownerFirstNamePrompt(formatter, LocalDate.of(2027, 3, 18)),
                ),
                "3 mois",
            ),
            threeMonths,
        )
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\nDisponible à partir du 18 mars 2027.\nPrénom du propriétaire :",
            threeMonths!!.messages.single().text,
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(LocalDate.of(2027, 3, 18), draft.availableFrom)
        assertEquals(OnboardingStep.OWNER_FIRST_NAME, draft.step)

        draftThroughTerms(OnboardingStep.AVAILABILITY)
        val other = service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.OTHER))
        assertEquals(OnboardingCopy.answering(OnboardingCopy.availabilityDatePrompt(), "Autre date"), other)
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
        assertEquals(saves + 3, saveCount)
        assertEquals(atDateStep, drafts[AGENT_ID])

        val dated = service.onText(AGENT_ID, "15/01/2027")
        assertEquals(
            ChatReply.one(
                OnboardingCopy.ownerFirstNamePrompt(formatter, LocalDate.of(2027, 1, 15)),
            ),
            dated,
        )
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\nDisponible à partir du 15 janv. 2027.\nPrénom du propriétaire :",
            dated!!.messages.single().text,
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(LocalDate.of(2027, 1, 15), draft.availableFrom)
        assertEquals(OnboardingStep.OWNER_FIRST_NAME, draft.step)
        assertEquals(now, draft.modifiedAt)
        assertEquals(saves + 4, saveCount)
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

        val photoPrompt = service.onText(AGENT_ID, "6 90 00 00 42")
        assertEquals(OnboardingCopy.photosPrompt(), photoPrompt)
        draft = drafts[AGENT_ID]!!
        assertEquals("+237690000042", draft.ownerWhatsapp)
        assertEquals(OnboardingStep.PHOTOS, draft.step)
        assertEquals(now, draft.modifiedAt)

        val recap = service.onAction(AGENT_ID, OnboardingActions.SKIP)
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertEquals(now, draft.modifiedAt)
        assertNotNull(recap)
        assertEquals(3, recap.messages.size)
        assertEquals(ChatMessage(OnboardingCopy.PHOTOS_NONE), recap.messages[0])
        assertTrue(recap.messages[1].text.contains("Prénom : Étienne"))
        assertTrue(recap.messages[1].text.contains("Nom : Nkoulou"))
        assertTrue(recap.messages[1].text.contains("E-mail : etienne.nkoulou@exemple.test"))
        assertTrue(recap.messages[1].text.contains("Numéro WhatsApp : +237 6 90 00 00 42"))
        assertTrue(recap.messages[1].text.contains("Photos\nPhotos : Aucune"))
    }

    @Test
    fun `AC5 - blank and invalid answers re-ask`() {
        var draft = storeDraft(OnboardingStep.OWNER_FIRST_NAME) {
            copy(availableFrom = LocalDate.of(2027, 1, 15))
        }
        var saves = saveCount
        assertRejected(OnboardingCopy.requiredField(OnboardingCopy.FIRST_NAME_LABEL), service.onText(AGENT_ID, "   "))
        assertRejected(OnboardingCopy.NAME_INVALID, service.onText(AGENT_ID, "Étienne2"))
        assertEquals(saves + 2, saveCount)
        assertEquals(OnboardingStep.OWNER_FIRST_NAME, drafts[AGENT_ID]!!.step)
        assertEquals(draft, drafts[AGENT_ID])

        draft = storeDraft(OnboardingStep.OWNER_LAST_NAME) {
            copy(ownerFirstName = "Étienne", availableFrom = LocalDate.of(2027, 1, 15))
        }
        saves = saveCount
        assertRejected(OnboardingCopy.requiredField(OnboardingCopy.LAST_NAME_LABEL), service.onText(AGENT_ID, ""))
        assertRejected(OnboardingCopy.NAME_INVALID, service.onText(AGENT_ID, "N@koulou"))
        assertEquals(saves + 2, saveCount)
        assertEquals(OnboardingStep.OWNER_LAST_NAME, drafts[AGENT_ID]!!.step)
        assertEquals(draft, drafts[AGENT_ID])

        draft = storeDraft(OnboardingStep.OWNER_EMAIL) {
            copy(ownerFirstName = "Étienne", ownerLastName = "Nkoulou")
        }
        saves = saveCount
        assertRejected(OnboardingCopy.EMAIL_REQUIRED, service.onText(AGENT_ID, "  "))
        assertRejected(OnboardingCopy.EMAIL_INVALID, service.onText(AGENT_ID, "etienne.nkoulou@exemple"))
        assertEquals(saves + 2, saveCount)
        assertEquals(OnboardingStep.OWNER_EMAIL, drafts[AGENT_ID]!!.step)
        assertEquals(draft, drafts[AGENT_ID])

        draft = storeDraft(OnboardingStep.OWNER_WHATSAPP) {
            copy(ownerFirstName = "Étienne", ownerLastName = "Nkoulou", ownerEmail = "etienne.nkoulou@exemple.test")
        }
        saves = saveCount
        assertRejected(OnboardingCopy.WHATSAPP_REQUIRED, service.onText(AGENT_ID, " "))
        val invalidWhatsapp = service.onText(AGENT_ID, "abc")
        assertRejected(OnboardingCopy.whatsappInvalidMessage(formatter), invalidWhatsapp)
        assertEquals(
            "Ce numéro n'est pas un numéro mobile valide. Exemple : 6 7\u20601 2\u20603 4\u20605 6\u20607",
            invalidWhatsapp!!.messages.single().text,
        )
        assertEquals(saves + 2, saveCount)
        assertEquals(OnboardingStep.OWNER_WHATSAPP, drafts[AGENT_ID]!!.step)
        assertEquals(draft, drafts[AGENT_ID])
    }

    @Test
    fun `AC1 and AC2 - a Senegal tenant's WhatsApp question and refusal show the national example`() {
        val senegal = tenant.copy(countryCode = "SN")
        val senegalFormatter = TenantFormatter(senegal)
        doReturn(senegal).whenever(tenantService).findById(TENANT_ID)
        storeDraft(OnboardingStep.OWNER_EMAIL) {
            copy(ownerFirstName = "Étienne", ownerLastName = "Nkoulou")
        }

        val question = service.onText(AGENT_ID, "etienne.nkoulou@exemple.test")
        assertEquals(ChatReply.one(OnboardingCopy.ownerWhatsappPrompt(senegalFormatter)), question)
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\nNuméro WhatsApp du propriétaire : Ex. : 7\u20600 1\u20602\u20603 4\u20605 6\u20607",
            question!!.messages.single().text,
        )
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.OWNER_WHATSAPP, draft.step)
        assertEquals("etienne.nkoulou@exemple.test", draft.ownerEmail)

        val invalid = service.onText(AGENT_ID, "abc")
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.whatsappInvalidMessage(senegalFormatter))),
            invalid,
        )
        assertEquals(
            "Ce numéro n'est pas un numéro mobile valide. Exemple : 7\u20600 1\u20602\u20603 4\u20605 6\u20607",
            invalid!!.messages.single().text,
        )
        assertEquals(draft, drafts[AGENT_ID])

        val photoPrompt = service.onText(AGENT_ID, "70 123 45 67")
        assertEquals(OnboardingCopy.photosPrompt(), photoPrompt)
        draft = drafts[AGENT_ID]!!
        assertEquals("+221701234567", draft.ownerWhatsapp)
        assertEquals(OnboardingStep.PHOTOS, draft.step)

        val recap = service.onAction(AGENT_ID, OnboardingActions.SKIP)!!
        assertTrue(recap.messages[1].text.contains("Numéro WhatsApp : +221 70 123 45 67"))
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC3 - a rental number with narrow no-break spaces is accepted without prefix, stored and advances`() {
        storeDraft(OnboardingStep.OWNER_EMAIL) {
            copy(ownerFirstName = "Étienne", ownerLastName = "Nkoulou")
        }

        val question = service.onText(AGENT_ID, "etienne.nkoulou@exemple.test")
        assertEquals(ChatReply.one(OnboardingCopy.ownerWhatsappPrompt(formatter)), question)

        val photoPrompt = service.onText(AGENT_ID, "6\u202F90\u202F00\u202F00\u202F42")
        assertEquals(OnboardingCopy.photosPrompt(), photoPrompt)
        var draft = drafts[AGENT_ID]!!
        assertEquals("+237690000042", draft.ownerWhatsapp)
        assertEquals(OnboardingStep.PHOTOS, draft.step)

        val recap = service.onAction(AGENT_ID, OnboardingActions.SKIP)!!
        assertTrue(recap.messages[1].text.contains("Numéro WhatsApp : +237 6 90 00 00 42"))
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC4 - a plus-prefixed rental number is accepted as given and advances`() {
        storeDraft(OnboardingStep.OWNER_EMAIL) {
            copy(ownerFirstName = "Étienne", ownerLastName = "Nkoulou")
        }

        val question = service.onText(AGENT_ID, "etienne.nkoulou@exemple.test")
        assertEquals(ChatReply.one(OnboardingCopy.ownerWhatsappPrompt(formatter)), question)

        val photoPrompt = service.onText(AGENT_ID, "+237 6 90 00 00 45")
        assertEquals(OnboardingCopy.photosPrompt(), photoPrompt)
        val draft = drafts[AGENT_ID]!!
        assertEquals("+237690000045", draft.ownerWhatsapp)
        assertEquals(OnboardingStep.PHOTOS, draft.step)
    }

    @Test
    fun `AC5 - editing the owner WhatsApp from the recap shows the national example and accepts a prefix-less number`() {
        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        assertEquals(
            OnboardingCopy.answering(ChatReply.one(OnboardingCopy.ownerFirstNamePrompt(formatter)), "Propriétaire"),
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.OWNER)),
        )
        assertEquals(ChatReply.one(OnboardingCopy.ownerLastNamePrompt()), service.onText(AGENT_ID, "Étienne"))
        assertEquals(ChatReply.one(OnboardingCopy.ownerEmailPrompt()), service.onText(AGENT_ID, "Nkoulou"))
        val question = service.onText(AGENT_ID, "etienne.nkoulou@exemple.test")
        assertEquals(ChatReply.one(OnboardingCopy.ownerWhatsappPrompt(formatter)), question)
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\nNuméro WhatsApp du propriétaire : Ex. : 6 7\u20601 2\u20603 4\u20605 6\u20607",
            question!!.messages.single().text,
        )

        val invalid = service.onText(AGENT_ID, "abc")
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.whatsappInvalidMessage(formatter))),
            invalid,
        )
        assertEquals(
            "Ce numéro n'est pas un numéro mobile valide. Exemple : 6 7\u20601 2\u20603 4\u20605 6\u20607",
            invalid!!.messages.single().text,
        )

        val updated = service.onText(AGENT_ID, "6 90 00 00 43")!!
        assertEquals(3, updated.messages.size)
        assertEquals(OnboardingCopy.UPDATED, updated.messages[0].text)
        assertTrue(updated.messages[0].buttons.isEmpty())
        assertTrue(updated.messages[1].text.contains("Numéro WhatsApp : +237 6 90 00 00 43"))
        assertEquals(OnboardingCopy.confirmationPrompt(), updated.messages[2])
        val draft = drafts[AGENT_ID]!!
        assertEquals("+237690000043", draft.ownerWhatsapp)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC6 - recap lists every answer and the attestation with Confirmer and Modifier and creates nothing`() {
        fullDraft(OnboardingStep.OWNER_WHATSAPP)

        val photoPrompt = service.onText(AGENT_ID, "+237 6 90 00 00 42")
        assertEquals(OnboardingCopy.photosPrompt(), photoPrompt)
        assertEquals(OnboardingStep.PHOTOS, drafts[AGENT_ID]!!.step)
        val reply = service.onAction(AGENT_ID, OnboardingActions.SKIP)

        assertNotNull(reply)
        assertEquals(3, reply.messages.size)
        assertEquals(ChatMessage(OnboardingCopy.PHOTOS_NONE), reply.messages[0])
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
                "Équipements : Non renseignés",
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
        for (absent in listOf("/position", "position", "48 h")) {
            assertFalse(fullCopy.contains(absent, ignoreCase = true), "recap must not contain '$absent'")
        }

        val draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertEquals("+237690000042", draft.ownerWhatsapp)
        assertEquals(now, draft.modifiedAt)
        verify(draftDao, times(2)).findByAgentId(AGENT_ID)
        verify(draftDao, times(2)).save(any())
        verifyNoMoreInteractions(draftDao)

        fullDraft(
            OnboardingStep.OWNER_WHATSAPP,
            rooms = null,
            bathrooms = null,
            area = null,
            securityDeposit = null,
            advanceRent = null,
        )
        assertEquals(
            OnboardingCopy.photosPrompt(),
            service.onText(AGENT_ID, "+237 6 90 00 00 42")!!,
        )
        val emptyReply = service.onAction(AGENT_ID, OnboardingActions.SKIP)!!
        val emptyRecap = emptyReply.messages[1].text
        assertTrue(emptyRecap.contains("Informations clés : Non renseignées"))
        assertTrue(emptyRecap.contains("Dépôt de garantie : Aucun"))
        assertTrue(emptyRecap.contains("Avance : Aucune"))
        assertTrue(emptyRecap.contains("Loyer : 150K FCFA / mois"))
        assertTrue(emptyRecap.contains("Disponible à partir du : 15 janv. 2027"))
        assertTrue(emptyRecap.contains("Photos\nPhotos : Aucune"))
        assertFalse(emptyRecap.contains("Pièces :"))
        assertFalse(emptyRecap.contains("Salles de bain :"))
        assertFalse(emptyRecap.contains("Surface :"))
        assertFalse(emptyRecap.contains("/position"))
        assertFalse(emptyRecap.contains("Annuler"))
        assertEquals(
            listOf(
                ChatButton("Confirmer", action = OnboardingActions.CONFIRM),
                ChatButton("Modifier", action = OnboardingActions.MODIFY),
                ChatButton("Annuler", action = OnboardingActions.CANCEL),
            ),
            emptyReply.messages[2].buttons,
        )
    }

    @Test
    fun `AC6 - Modifier offers all rental answers and Retour au récapitulatif without creating`() {
        fullDraft(OnboardingStep.RECAP)
        val saves = saveCount

        val reply = service.onAction(AGENT_ID, OnboardingActions.MODIFY)!!

        assertEquals(OnboardingCopy.editPickerPrompt(amenities = true), reply)
        val picker = reply.messages.single()
        assertEquals("Récapitulatif\nQue voulez-vous modifier ?", picker.text)
        assertEquals(
            listOf(
                "Transaction",
                "Type de bien",
                "Ville",
                "Quartier",
                "Informations clés",
                "Équipements",
                "Loyer",
                "Dépôt de garantie",
                "Avance",
                "Durée du bail",
                "Disponible à partir du",
                "Propriétaire",
                "Photos",
                "Retour au récapitulatif",
            ),
            picker.buttons.map { it.label },
        )
        assertEquals(
            listOf(
                OnboardingActions.edit(OnboardingEdit.TRANSACTION),
                OnboardingActions.edit(OnboardingEdit.TYPE),
                OnboardingActions.edit(OnboardingEdit.CITY),
                OnboardingActions.edit(OnboardingEdit.NEIGHBOURHOOD),
                OnboardingActions.edit(OnboardingEdit.FACTS),
                OnboardingActions.edit(OnboardingEdit.AMENITIES),
                OnboardingActions.edit(OnboardingEdit.RENT),
                OnboardingActions.edit(OnboardingEdit.DEPOSIT),
                OnboardingActions.edit(OnboardingEdit.ADVANCE),
                OnboardingActions.edit(OnboardingEdit.LEASE_TERM),
                OnboardingActions.edit(OnboardingEdit.AVAILABILITY),
                OnboardingActions.edit(OnboardingEdit.OWNER),
                OnboardingActions.edit(OnboardingEdit.PHOTOS),
                OnboardingActions.RECAP,
            ),
            picker.buttons.map { it.action },
        )
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.EDIT_PICKER, draft.step)
        assertFalse(draft.editing)
        assertEquals(now, draft.modifiedAt)
        assertEquals(saves + 1, saveCount)

        val recap = service.onAction(AGENT_ID, OnboardingActions.RECAP)
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        assertEquals(OnboardingCopy.recap(draft, "Yaoundé", "Bastos", formatter), recap)
        assertEquals(saves + 2, saveCount)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `a typed answer at the edit picker re-sends the picker without changing state`() {
        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val picker = drafts[AGENT_ID]!!
        val saves = saveCount

        assertEquals(OnboardingCopy.editPickerPrompt(amenities = true), service.onText(AGENT_ID, "Loyer"))

        assertEquals(saves + 1, saveCount)
        assertEquals(picker, drafts[AGENT_ID])
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC6 - editing the rent shows the compact current rent, validates and returns the updated recap`() {
        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val saves = saveCount

        val question = service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.RENT))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.editRentPrompt(150_000L, formatter), "Loyer"), question)
        assertEquals(
            "Étape 5 sur 8 · Loyer\nNouveau loyer mensuel ? Actuel : 150K FCFA",
            question.messages.single().text,
        )
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RENT, draft.step)
        assertTrue(draft.editing)
        assertEquals(150_000L, draft.price)
        assertEquals(now, draft.modifiedAt)
        assertEquals(saves + 1, saveCount)

        val invalid = service.onText(AGENT_ID, "150 mille")
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.rentInvalidMessage(formatter))),
            invalid,
        )
        assertEquals(saves + 2, saveCount)
        assertEquals(draft.copy(modifiedAt = now), drafts[AGENT_ID])

        val updated = service.onText(AGENT_ID, "165K FCFA")!!
        assertEquals(3, updated.messages.size)
        assertEquals(OnboardingCopy.RENT_UPDATED, updated.messages[0].text)
        assertTrue(updated.messages[0].buttons.isEmpty())
        assertTrue(updated.messages[1].text.contains("Loyer : 165K FCFA / mois"))
        assertEquals(OnboardingCopy.confirmationPrompt(), updated.messages[2])
        draft = drafts[AGENT_ID]!!
        assertEquals(165_000L, draft.price)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        assertEquals(now, draft.modifiedAt)
        assertEquals(saves + 3, saveCount)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC6 - editing city reselects neighbourhood, editing owner walks the four fields, editing facts can skip`() {
        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val cityQuestion = service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.CITY))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.cityPrompt(YAOUNDE_ID, "Yaoundé"), "Ville"), cityQuestion)
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.CITY, draft.step)
        assertTrue(draft.editing)
        val savesAtCity = saveCount
        assertEquals(OnboardingCopy.cityPrompt(YAOUNDE_ID, "Yaoundé"), service.onAction(AGENT_ID, OnboardingActions.CONFIRM))
        assertEquals(savesAtCity + 1, saveCount)
        assertEquals(draft, drafts[AGENT_ID])

        val otherCity = service.onAction(AGENT_ID, OnboardingActions.CITY_OTHER)!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.cityListPrompt(cityList), "Autre ville"), otherCity)
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.CITY_LIST, draft.step)
        assertTrue(draft.editing)
        val doualaReply = service.onText(AGENT_ID, "Douala")!!
        assertEquals(OnboardingCopy.neighbourhoodCityPrompt("Douala", 3, doualaNeighbourhoods), doualaReply)
        draft = drafts[AGENT_ID]!!
        assertEquals(DOUALA_ID, draft.cityId)
        assertNull(draft.neighborhoodId)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_LIST, draft.step)
        assertTrue(draft.editing)

        val cityDone = service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BONAPRISO_ID))!!
        assertEquals(3, cityDone.messages.size)
        assertEquals(OnboardingCopy.UPDATED, cityDone.messages[0].text)
        assertTrue(cityDone.messages[0].buttons.isEmpty())
        assertTrue(cityDone.messages[1].text.contains("Ville : Douala"))
        assertTrue(cityDone.messages[1].text.contains("Quartier : Bonapriso"))
        assertEquals(OnboardingCopy.confirmationPrompt(), cityDone.messages[2])
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        assertEquals(DOUALA_ID, draft.cityId)
        assertEquals(BONAPRISO_ID, draft.neighborhoodId)
        assertEquals(now, draft.modifiedAt)

        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val ownerQuestion = service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.OWNER))!!
        assertEquals(
            OnboardingCopy.answering(ChatReply.one(OnboardingCopy.ownerFirstNamePrompt(formatter)), "Propriétaire"),
            ownerQuestion,
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.OWNER_FIRST_NAME, draft.step)
        assertTrue(draft.editing)
        assertEquals(ChatReply.one(OnboardingCopy.ownerLastNamePrompt()), service.onText(AGENT_ID, "  Jean "))
        draft = drafts[AGENT_ID]!!
        assertEquals("Jean", draft.ownerFirstName)
        assertEquals(OnboardingStep.OWNER_LAST_NAME, draft.step)
        assertTrue(draft.editing)
        assertEquals(ChatReply.one(OnboardingCopy.ownerEmailPrompt()), service.onText(AGENT_ID, "Dupont"))
        draft = drafts[AGENT_ID]!!
        assertEquals("Dupont", draft.ownerLastName)
        assertEquals(OnboardingStep.OWNER_EMAIL, draft.step)
        assertTrue(draft.editing)
        val atEmail = draft
        val savesAtEmail = saveCount
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.EMAIL_INVALID)),
            service.onText(AGENT_ID, "pas-un-email"),
        )
        assertEquals(savesAtEmail + 1, saveCount)
        assertEquals(atEmail, drafts[AGENT_ID])
        assertEquals(
            ChatReply.one(OnboardingCopy.ownerWhatsappPrompt(formatter)),
            service.onText(AGENT_ID, "  Jean.Dupont@Exemple.TEST "),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals("jean.dupont@exemple.test", draft.ownerEmail)
        assertEquals(OnboardingStep.OWNER_WHATSAPP, draft.step)
        assertTrue(draft.editing)
        val ownerDone = service.onText(AGENT_ID, "6 90 00 00 43")!!
        assertEquals(3, ownerDone.messages.size)
        assertEquals(OnboardingCopy.UPDATED, ownerDone.messages[0].text)
        assertTrue(ownerDone.messages[1].text.contains("Prénom : Jean"))
        assertTrue(ownerDone.messages[1].text.contains("Nom : Dupont"))
        assertTrue(ownerDone.messages[1].text.contains("E-mail : jean.dupont@exemple.test"))
        assertTrue(ownerDone.messages[1].text.contains("Numéro WhatsApp : +237 6 90 00 00 43"))
        assertEquals(OnboardingCopy.confirmationPrompt(), ownerDone.messages[2])
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        assertEquals("Jean", draft.ownerFirstName)
        assertEquals("Dupont", draft.ownerLastName)
        assertEquals("jean.dupont@exemple.test", draft.ownerEmail)
        assertEquals("+237690000043", draft.ownerWhatsapp)
        assertEquals(now, draft.modifiedAt)

        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val factsQuestion = service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.FACTS))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.roomsPrompt(), "Informations clés"), factsQuestion)
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.FACTS, draft.step)
        assertTrue(draft.editing)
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
        val factsDone = service.onAction(AGENT_ID, OnboardingActions.SKIP)!!
        assertEquals(3, factsDone.messages.size)
        assertEquals(OnboardingCopy.FACTS_UPDATED, factsDone.messages[0].text)
        assertTrue(factsDone.messages[1].text.contains("Pièces : 3"))
        assertTrue(factsDone.messages[1].text.contains("Salles de bain : 2"))
        assertTrue(factsDone.messages[1].text.contains("Surface : 120 m²"))
        assertEquals(OnboardingCopy.confirmationPrompt(), factsDone.messages[2])
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        assertEquals("3", draft.rooms)
        assertEquals(2, draft.bathrooms)
        assertEquals(120, draft.area)
        assertEquals(now, draft.modifiedAt)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC6 - editing type, neighbourhood, terms, availability and facts returns the updated recap without creating`() {
        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.categoryPrompt(), "Type de bien"),
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.TYPE)),
        )
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, draft.step)
        assertTrue(draft.editing)
        assertNull(draft.propertyCategory)
        assertNull(draft.propertyType)
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL),
                "Résidentiel",
            ),
            service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL)),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_TYPE, draft.step)
        assertTrue(draft.editing)
        val typeDone = service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.HOUSE))!!
        assertEquals(3, typeDone.messages.size)
        assertEquals(OnboardingCopy.UPDATED, typeDone.messages[0].text)
        assertTrue(typeDone.messages[1].text.contains("Type de bien : Villa, maison"))
        assertEquals(OnboardingCopy.confirmationPrompt(), typeDone.messages[2])
        draft = drafts[AGENT_ID]!!
        assertEquals(PropertyCategory.RESIDENTIAL, draft.propertyCategory)
        assertEquals(PropertyType.HOUSE, draft.propertyType)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)

        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val neighbourhoodQuestion = service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.NEIGHBOURHOOD))!!
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.neighbourhoodSectorPrompt("Yaoundé", coveredYaounde), "Quartier"),
            neighbourhoodQuestion,
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.NEIGHBOURHOOD_SECTOR, draft.step)
        assertTrue(draft.editing)
        val neighbourhoodDone = service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BIYEM_ASSI_ID))!!
        assertEquals(OnboardingCopy.UPDATED, neighbourhoodDone.messages[0].text)
        assertTrue(neighbourhoodDone.messages[1].text.contains("Quartier : Biyem-Assi"))
        draft = drafts[AGENT_ID]!!
        assertEquals(BIYEM_ASSI_ID, draft.neighborhoodId)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)

        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.depositPrompt(), "Dépôt de garantie"),
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.DEPOSIT)),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.DEPOSIT, draft.step)
        assertTrue(draft.editing)
        val atDeposit = draft
        val savesAtDeposit = saveCount
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.MONTHS_INVALID)),
            service.onText(AGENT_ID, "25"),
        )
        assertEquals(savesAtDeposit + 1, saveCount)
        assertEquals(atDeposit, drafts[AGENT_ID])
        val depositDone = service.onText(AGENT_ID, "3 mois")!!
        assertEquals(OnboardingCopy.UPDATED, depositDone.messages[0].text)
        assertTrue(depositDone.messages[1].text.contains("Dépôt de garantie : 3 mois"))
        draft = drafts[AGENT_ID]!!
        assertEquals(3, draft.securityDeposit)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)

        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.advancePrompt(), "Avance"),
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.ADVANCE)),
        )
        val advanceDone = service.onText(AGENT_ID, "0")!!
        assertEquals(OnboardingCopy.UPDATED, advanceDone.messages[0].text)
        assertTrue(advanceDone.messages[1].text.contains("Avance : Aucune"))
        draft = drafts[AGENT_ID]!!
        assertNull(draft.advanceRent)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)

        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.leaseTermPrompt(), "Durée du bail"),
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.LEASE_TERM)),
        )
        val leaseDone = service.onText(AGENT_ID, "6 mois")!!
        assertEquals(OnboardingCopy.UPDATED, leaseDone.messages[0].text)
        assertTrue(leaseDone.messages[1].text.contains("Durée du bail : 6 mois"))
        draft = drafts[AGENT_ID]!!
        assertEquals(6, draft.leaseTerm)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)

        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.availabilityPrompt(), "Disponible à partir du"),
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.AVAILABILITY)),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.AVAILABILITY, draft.step)
        assertTrue(draft.editing)
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.availabilityDatePrompt(), "Autre date"),
            service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.OTHER)),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.AVAILABILITY_DATE, draft.step)
        assertTrue(draft.editing)
        val atDate = draft
        val savesAtDate = saveCount
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.DATE_INVALID)),
            service.onText(AGENT_ID, "15 janvier"),
        )
        assertEquals(savesAtDate + 1, saveCount)
        assertEquals(atDate, drafts[AGENT_ID])
        val dateDone = service.onText(AGENT_ID, "15/02/2027")!!
        assertEquals(OnboardingCopy.UPDATED, dateDone.messages[0].text)
        assertTrue(dateDone.messages[1].text.contains("Disponible à partir du : ${formatter.date(LocalDate.of(2027, 2, 15))}"))
        draft = drafts[AGENT_ID]!!
        assertEquals(LocalDate.of(2027, 2, 15), draft.availableFrom)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)

        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.AVAILABILITY))
        val nowDone = service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.NOW))!!
        assertEquals(OnboardingCopy.UPDATED, nowDone.messages[0].text)
        draft = drafts[AGENT_ID]!!
        assertEquals(today, draft.availableFrom)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)

        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.FACTS))
        service.onAction(AGENT_ID, OnboardingActions.rooms("4"))
        service.onAction(AGENT_ID, OnboardingActions.bathrooms(1))
        val furniture = service.onText(AGENT_ID, "90")!!
        assertEquals(OnboardingCopy.furniturePrompt(), furniture)
        assertEquals(OnboardingStep.FURNITURE, drafts[AGENT_ID]!!.step)
        assertTrue(drafts[AGENT_ID]!!.editing)
        val factsDone = service.onAction(AGENT_ID, OnboardingActions.SKIP)!!
        assertEquals(OnboardingCopy.FACTS_UPDATED, factsDone.messages[0].text)
        assertTrue(factsDone.messages[1].text.contains("Pièces : 4"))
        assertTrue(factsDone.messages[1].text.contains("Salles de bain : 1"))
        assertTrue(factsDone.messages[1].text.contains("Surface : 90 m²"))
        draft = drafts[AGENT_ID]!!
        assertEquals("4", draft.rooms)
        assertEquals(1, draft.bathrooms)
        assertEquals(90, draft.area)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC7 - Confirmer calls creation and returns the handoff with the mandate link and add-another button`() {
        fullDraft(OnboardingStep.RECAP)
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
                PropertyType.APARTMENT,
                "Bastos",
                9L,
                tenant.partnerCentralUrl,
            ),
            reply,
        )
        val message = reply.messages.single()
        assertEquals(
            "Mandat créé.\n" +
                "Appartement, Bastos · Location\n" +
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
    }

    @Test
    fun `AC7 - a failing neighbourhood lookup on confirm fails before creating anything`() {
        fullDraft(OnboardingStep.RECAP)
        doThrow(RuntimeException("db down")).whenever(locationService).findByIdOrNull(BASTOS_ID)
        val saves = saveCount

        val exception = assertFailsWith<RuntimeException> {
            service.onAction(AGENT_ID, OnboardingActions.CONFIRM)
        }

        assertEquals("db down", exception.message)
        verifyNoInteractions(creationService)
        assertEquals(saves, saveCount)
        assertEquals(OnboardingStep.RECAP, drafts[AGENT_ID]!!.step)
        assertFalse(drafts[AGENT_ID]!!.editing)
    }

    @Test
    fun `AC7 - Confirmer does not create while editing or outside the recap`() {
        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val picker = drafts[AGENT_ID]!!
        val pickerSaves = saveCount
        assertEquals(OnboardingCopy.editPickerPrompt(amenities = true), service.onAction(AGENT_ID, OnboardingActions.CONFIRM))
        assertEquals(pickerSaves + 1, saveCount)
        assertEquals(picker, drafts[AGENT_ID])

        service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.RENT))
        val editing = drafts[AGENT_ID]!!
        val editingSaves = saveCount
        assertEquals(
            OnboardingCopy.editRentPrompt(150_000L, formatter),
            service.onAction(AGENT_ID, OnboardingActions.CONFIRM),
        )
        assertEquals(editingSaves + 1, saveCount)
        assertEquals(editing, drafts[AGENT_ID])

        storeDraft(OnboardingStep.DEPOSIT) { copy(price = 150_000L) }
        val deposit = drafts[AGENT_ID]!!
        val depositSaves = saveCount
        assertEquals(OnboardingCopy.depositPrompt(), service.onAction(AGENT_ID, OnboardingActions.CONFIRM))
        assertEquals(depositSaves + 1, saveCount)
        assertEquals(deposit, drafts[AGENT_ID])
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC8 - a failed confirmation propagates and confirmFailed offers Réessayer`() {
        fullDraft(OnboardingStep.RECAP)
        doThrow(IllegalStateException("boom"))
            .whenever(creationService)
            .create(verifiedAgent, tenant, 1L, "TELEGRAM")
        val saves = saveCount

        val exception = assertFailsWith<IllegalStateException> {
            service.onAction(AGENT_ID, OnboardingActions.CONFIRM)
        }

        assertEquals("boom", exception.message)
        verify(creationService).create(verifiedAgent, tenant, 1L, "TELEGRAM")
        assertEquals(saves, saveCount)
        assertEquals(OnboardingStep.RECAP, drafts[AGENT_ID]!!.step)
        assertFalse(drafts[AGENT_ID]!!.editing)

        val failed = service.confirmFailed()
        assertEquals(OnboardingCopy.confirmFailed(), failed)
        val message = failed.messages.single()
        assertEquals(
            "L'enregistrement a échoué. Rien n'a été créé ; vos réponses sont conservées. " +
                "Réessayez dans un instant.",
            message.text,
        )
        assertEquals(
            listOf(
                ChatButton("Réessayer", action = OnboardingActions.CONFIRM),
                ChatButton("Annuler", action = OnboardingActions.CANCEL),
            ),
            message.buttons,
        )
        assertEquals(saves, saveCount)
        verify(creationService).create(verifiedAgent, tenant, 1L, "TELEGRAM")
    }

    @Test
    fun `AC5 - a non-confirmation failure offers the unavailable copy and RETRY re-prompts the current question`() {
        val unavailable = service.unavailable()
        assertEquals(OnboardingCopy.unavailable(), unavailable)
        assertEquals(
            "Le service est indisponible pour le moment. Votre réponse n'a pas été enregistrée ; " +
                "renvoyez-la dans un instant.",
            unavailable.messages.single().text,
        )
        assertEquals(
            listOf(ChatButton("Réessayer", action = OnboardingActions.RETRY)),
            unavailable.messages.single().buttons,
        )

        fullDraft(OnboardingStep.RECAP)
        val saves = saveCount
        val atRecap = drafts[AGENT_ID]!!
        assertEquals(
            OnboardingCopy.recap(atRecap, "Yaoundé", "Bastos", formatter),
            service.onAction(AGENT_ID, OnboardingActions.RETRY),
        )
        assertEquals(saves + 1, saveCount)
        assertEquals(atRecap, drafts[AGENT_ID])

        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val picker = drafts[AGENT_ID]!!
        val pickerSaves = saveCount
        assertEquals(OnboardingCopy.editPickerPrompt(amenities = true), service.onAction(AGENT_ID, OnboardingActions.RETRY))
        assertEquals(pickerSaves + 1, saveCount)
        assertEquals(picker, drafts[AGENT_ID])

        service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.RENT))
        val editing = drafts[AGENT_ID]!!
        val editingSaves = saveCount
        assertEquals(
            OnboardingCopy.editRentPrompt(150_000L, formatter),
            service.onAction(AGENT_ID, OnboardingActions.RETRY),
        )
        assertEquals(editingSaves + 1, saveCount)
        assertEquals(editing, drafts[AGENT_ID])

        storeDraft(OnboardingStep.RENT) { copy(price = null) }
        val rentDraft = drafts[AGENT_ID]!!
        val rentSaves = saveCount
        assertEquals(OnboardingCopy.rentPrompt(formatter), service.onAction(AGENT_ID, OnboardingActions.RETRY))
        assertEquals(rentSaves + 1, saveCount)
        assertEquals(rentDraft, drafts[AGENT_ID])
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC2 - rental choice actions carry the tapped button label in answerLine`() {
        service.start(AGENT_ID)
        val location = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.RENTAL)))
        assertEquals("Réponse : Location", location.answerLine)
        assertEquals(OnboardingCopy.categoryPrompt().messages, location.messages)

        val residential = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL)))
        assertEquals("Réponse : Résidentiel", residential.answerLine)
        val apartment = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.APARTMENT)))
        assertEquals("Réponse : Appartement", apartment.answerLine)
        assertEquals("Réponse : Yaoundé", assertNotNull(service.onAction(AGENT_ID, OnboardingActions.city(YAOUNDE_ID))).answerLine)
        assertEquals(
            "Réponse : Bastos",
            assertNotNull(service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BASTOS_ID))).answerLine,
        )
        assertEquals("Réponse : 3", assertNotNull(service.onAction(AGENT_ID, OnboardingActions.rooms("3"))).answerLine)
        assertEquals("Réponse : 2", assertNotNull(service.onAction(AGENT_ID, OnboardingActions.bathrooms(2))).answerLine)
        assertEquals(
            "Réponse : Passer",
            assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP)).answerLine,
        )
    }

    @Test
    fun `AC2 - availability, branch and edit-picker choices carry their button label in answerLine`() {
        fullDraft(OnboardingStep.CITY)
        assertEquals(
            "Réponse : Autre ville",
            assertNotNull(service.onAction(AGENT_ID, OnboardingActions.CITY_OTHER)).answerLine,
        )
        fullDraft(OnboardingStep.NEIGHBOURHOOD_SECTOR)
        assertEquals(
            "Réponse : Autre quartier",
            assertNotNull(service.onAction(AGENT_ID, OnboardingActions.NEIGHBOURHOOD_OTHER)).answerLine,
        )
        fullDraft(OnboardingStep.AVAILABILITY)
        assertEquals(
            "Réponse : Autre date",
            assertNotNull(service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.OTHER))).answerLine,
        )
        fullDraft(OnboardingStep.AVAILABILITY)
        assertEquals(
            "Réponse : Maintenant",
            assertNotNull(service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.NOW))).answerLine,
        )
        fullDraft(OnboardingStep.EDIT_PICKER)
        assertEquals(
            "Réponse : Type de bien",
            assertNotNull(service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.TYPE))).answerLine,
        )
    }

    @Test
    fun `AC2 - draft resume and restart carry Reprendre and Recommencer in answerLine`() {
        fullDraft(OnboardingStep.FACTS)
        assertEquals("Réponse : Reprendre", assertNotNull(service.onAction(AGENT_ID, OnboardingActions.RESUME)).answerLine)
        fullDraft(OnboardingStep.FACTS)
        assertEquals("Réponse : Recommencer", assertNotNull(service.onAction(AGENT_ID, OnboardingActions.RESTART)).answerLine)
    }

    @Test
    fun `AC2 - a Passer tap on each key-fact question carries Passer and the next prompt`() {
        toFacts()
        val bathrooms = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        assertEquals("Réponse : Passer", bathrooms.answerLine)
        assertEquals(OnboardingCopy.bathroomsPrompt().messages, bathrooms.messages)

        val area = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        assertEquals("Réponse : Passer", area.answerLine)
        assertEquals(OnboardingCopy.areaPrompt().messages, area.messages)

        val furniture = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        assertEquals("Réponse : Passer", furniture.answerLine)
        assertEquals(OnboardingCopy.furniturePrompt().messages, furniture.messages)
    }

    @Test
    fun `AC3 - navigation, utility, typed and stale actions carry no answerLine`() {
        fullDraft(OnboardingStep.PROPERTY_TYPE)
        assertNull(service.onAction(AGENT_ID, OnboardingActions.TYPE_BACK)!!.answerLine)
        fullDraft(OnboardingStep.EDIT_PICKER)
        assertNull(service.onAction(AGENT_ID, OnboardingActions.RECAP)!!.answerLine)
        fullDraft(OnboardingStep.RECAP)
        assertNull(service.onAction(AGENT_ID, OnboardingActions.MODIFY)!!.answerLine)
        assertNull(service.onAction(AGENT_ID, OnboardingActions.CANCEL)!!.answerLine)
        fullDraft(OnboardingStep.PHOTOS)
        assertNull(service.onAction(AGENT_ID, OnboardingActions.SKIP)!!.answerLine)
        assertNull(service.onAction(AGENT_ID, OnboardingActions.CONTINUE)?.answerLine)
        fullDraft(OnboardingStep.TRANSACTION)
        assertNull(service.onText(AGENT_ID, "Location")!!.answerLine)
        assertNull(service.onAction(AGENT_ID, "unknown")!!.answerLine)
    }

    @Test
    fun `AC1 - the resumed prompt keeps Reprenons regular and only its question line emphasized`() {
        fullDraft(OnboardingStep.FACTS)
        val reply = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.RESUME))
        val message = reply.messages.single()
        assertEquals("Réponse : Reprendre", reply.answerLine)
        assertTrue(message.text.contains("Reprenons : Location · Appartement · Yaoundé — Bastos."))
        val question = "Combien de pièces ?"
        assertEquals(
            listOf(ChatSpan(message.text.length - question.length, message.text.length)),
            message.emphasis,
        )
        assertFalse(message.emphasis.single().start <= message.text.indexOf("Reprenons"))
    }

    @Test
    fun `AC4 - a changed key-fact or availability answer returns the new prompt's label and the updated recap`() {
        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val facts = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.FACTS)))
        assertEquals("Réponse : Informations clés", facts.answerLine)
        assertEquals(OnboardingCopy.roomsPrompt().messages, facts.messages)
        val rooms = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.rooms("4")))
        assertEquals("Réponse : 4", rooms.answerLine)
        assertEquals(OnboardingCopy.bathroomsPrompt().messages, rooms.messages)
        val bathrooms = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.bathrooms(1)))
        assertEquals("Réponse : 1", bathrooms.answerLine)
        assertEquals(OnboardingCopy.areaPrompt().messages, bathrooms.messages)
        val area = assertNotNull(service.onText(AGENT_ID, "90"))
        assertNull(area.answerLine)
        assertEquals(OnboardingCopy.furniturePrompt().messages, area.messages)
        val factsDone = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        assertEquals("Réponse : Passer", factsDone.answerLine)
        assertEquals(OnboardingCopy.FACTS_UPDATED, factsDone.messages[0].text)
        assertTrue(factsDone.messages[1].text.contains("Pièces : 4"))
        assertTrue(factsDone.messages[1].text.contains("Salles de bain : 1"))
        assertTrue(factsDone.messages[1].text.contains("Surface : 90 m²"))
        assertEquals(OnboardingCopy.confirmationPrompt(), factsDone.messages[2])

        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val availability = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.AVAILABILITY)))
        assertEquals("Réponse : Disponible à partir du", availability.answerLine)
        assertEquals(OnboardingCopy.availabilityPrompt().messages, availability.messages)
        val changed = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.ONE_MONTH)))
        assertEquals("Réponse : 1 mois", changed.answerLine)
        assertEquals(3, changed.messages.size)
        assertEquals(OnboardingCopy.UPDATED, changed.messages[0].text)
        assertTrue(
            changed.messages[1].text.contains("Disponible à partir du : ${formatter.date(LocalDate.of(2027, 1, 18))}"),
        )
        assertEquals(OnboardingCopy.confirmationPrompt(), changed.messages[2])
    }

    @Test
    fun `AC1 - an apartment asks Meuble after the area, stores the furnishing and answers its label`() {
        toArea()
        assertEquals(OnboardingStep.FACTS_AREA, drafts[AGENT_ID]!!.step)

        val prompt = assertNotNull(service.onText(AGENT_ID, "120"))
        assertEquals(OnboardingCopy.furniturePrompt(), prompt)
        assertNull(prompt.answerLine)
        assertEquals(
            "Étape 4 sur 8 · Informations clés (optionnel)\nMeublé\u00A0?",
            prompt.messages.single().text,
        )
        assertEquals(
            listOf("Meublé", "Non meublé", "Passer"),
            prompt.messages.single().buttons.map { it.label },
        )
        assertEquals(
            listOf("furniture:FULLY_FURNISHED", "furniture:UNFURNISHED", "skip"),
            prompt.messages.single().buttons.map { it.action },
        )
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.FURNITURE, draft.step)
        assertEquals(120, draft.area)
        assertNull(draft.furnitureType)
        assertEquals(now, draft.modifiedAt)

        val saves = saveCount
        for (action in listOf(
            OnboardingActions.amenity(OnboardingAmenity.WATER_METER),
            OnboardingActions.VALIDATE,
            "unknown",
        )) {
            val stale = assertNotNull(service.onAction(AGENT_ID, action))
            assertEquals(OnboardingCopy.furniturePrompt(), stale)
            assertNull(stale.answerLine)
        }
        val typed = assertNotNull(service.onText(AGENT_ID, "Meublé"))
        assertEquals(OnboardingCopy.furniturePrompt(), typed)
        assertNull(typed.answerLine)
        assertEquals(saves + 4, saveCount)
        assertEquals(draft, drafts[AGENT_ID])

        val chosen = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.furniture(FurnitureType.FULLY_FURNISHED)))
        assertEquals("Réponse : Meublé", chosen.answerLine)
        draft = drafts[AGENT_ID]!!
        assertEquals(FurnitureType.FULLY_FURNISHED, draft.furnitureType)
        assertEquals(OnboardingStep.AMENITIES_WATER, draft.step)
        assertEquals(now, draft.modifiedAt)
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, draft).messages, chosen.messages)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC1 - Passer on Meuble stores no furnishing, answers Passer and moves on to Eau`() {
        toFurniture()
        drafts[AGENT_ID] = drafts[AGENT_ID]!!.copy(furnitureType = FurnitureType.UNFURNISHED)

        val skipped = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))

        assertEquals("Réponse : Passer", skipped.answerLine)
        val draft = drafts[AGENT_ID]!!
        assertNull(draft.furnitureType)
        assertEquals(OnboardingStep.AMENITIES_WATER, draft.step)
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, draft).messages, skipped.messages)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC1 - a commercial rental office skips Meuble and asks Eau after the area`() {
        service.start(AGENT_ID)
        service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.RENTAL))
        service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.COMMERCIAL))
        service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.OFFICE))
        service.onAction(AGENT_ID, OnboardingActions.city(YAOUNDE_ID))
        service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BASTOS_ID))
        service.onAction(AGENT_ID, OnboardingActions.rooms("3"))
        service.onAction(AGENT_ID, OnboardingActions.bathrooms(2))

        val reply = assertNotNull(service.onText(AGENT_ID, "80"))

        val draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.AMENITIES_WATER, draft.step)
        assertNull(draft.furnitureType)
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, draft), reply)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC2 - water toggles edit the prompt in place, Valider moves on with the selection and typed text is refused`() {
        toWater()
        val initial = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.AMENITIES_WATER, initial.step)
        val prompt = OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, initial)
        assertEquals(
            "Étape 4 sur 8 · Équipements (optionnel)\nQuel accès à l'eau\u00A0? (plusieurs choix possibles)",
            prompt.messages.single().text,
        )
        assertEquals(
            listOf("Compteur d'eau", "Compteur d'eau individuel", "Citerne", "Forage", "Passer"),
            prompt.messages.single().buttons.map { it.label },
        )

        val saves = saveCount
        val tapped = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.amenity(OnboardingAmenity.WATER_METER)))
        assertTrue(tapped.inPlace)
        assertNull(tapped.answerLine)
        var draft = drafts[AGENT_ID]!!
        assertTrue(draft.waterMeter)
        assertEquals(OnboardingStep.AMENITIES_WATER, draft.step)
        assertEquals(now, draft.modifiedAt)
        assertEquals(
            listOf("✓ Compteur d'eau", "Compteur d'eau individuel", "Citerne", "Forage", "Valider"),
            tapped.messages.single().buttons.map { it.label },
        )
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, draft).messages, tapped.messages)
        assertEquals(saves + 1, saveCount)

        val untapped = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.amenity(OnboardingAmenity.WATER_METER)))
        assertTrue(untapped.inPlace)
        assertNull(untapped.answerLine)
        draft = drafts[AGENT_ID]!!
        assertFalse(draft.waterMeter)
        assertEquals(
            listOf("Compteur d'eau", "Compteur d'eau individuel", "Citerne", "Forage", "Passer"),
            untapped.messages.single().buttons.map { it.label },
        )
        assertEquals(saves + 2, saveCount)

        val atWater = draft
        val staleSaves = saveCount
        for (action in listOf(
            OnboardingActions.amenity(OnboardingAmenity.GENERATOR_SET),
            OnboardingActions.amenity(OnboardingAmenity.ROAD_PAVED),
            "amenity:unknown",
            OnboardingActions.furniture(FurnitureType.FULLY_FURNISHED),
            "unknown",
        )) {
            val stale = assertNotNull(service.onAction(AGENT_ID, action))
            assertFalse(stale.inPlace)
            assertNull(stale.answerLine)
            assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, atWater), stale)
        }
        assertEquals(staleSaves + 5, saveCount)
        assertEquals(atWater, drafts[AGENT_ID])

        assertNotNull(service.onAction(AGENT_ID, OnboardingActions.amenity(OnboardingAmenity.WATER_METER)))
        val atTyped = drafts[AGENT_ID]!!
        assertTrue(atTyped.waterMeter)
        val typedSaves = saveCount
        val refused = assertNotNull(service.onText(AGENT_ID, "Compteur d'eau"))
        assertFalse(refused.inPlace)
        assertNull(refused.answerLine)
        assertEquals(OnboardingCopy.amenitiesInvalidPrompt(OnboardingAmenity.Group.WATER, atTyped), refused)
        assertEquals(
            listOf("✓ Compteur d'eau", "Compteur d'eau individuel", "Citerne", "Forage", "Valider"),
            refused.messages.single().buttons.map { it.label },
        )
        assertTrue(refused.messages.single().text.endsWith("Quel accès à l'eau\u00A0? (plusieurs choix possibles)"))
        assertEquals(typedSaves + 1, saveCount)
        assertEquals(atTyped, drafts[AGENT_ID])

        val validated = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.VALIDATE))
        assertFalse(validated.inPlace)
        assertEquals("Réponse : Compteur d'eau", validated.answerLine)
        draft = drafts[AGENT_ID]!!
        assertTrue(draft.waterMeter)
        assertEquals(OnboardingStep.AMENITIES_ELECTRICITY, draft.step)
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ELECTRICITY, draft).messages, validated.messages)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC2 - Valider answers the ticked labels in button order`() {
        toWater()
        service.onAction(AGENT_ID, OnboardingActions.amenity(OnboardingAmenity.WATER_WELL))
        service.onAction(AGENT_ID, OnboardingActions.amenity(OnboardingAmenity.WATER_TANK))
        service.onAction(AGENT_ID, OnboardingActions.amenity(OnboardingAmenity.WATER_METER))

        val validated = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.VALIDATE))

        assertEquals("Réponse : Compteur d'eau, Citerne, Forage", validated.answerLine)
        val draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.AMENITIES_ELECTRICITY, draft.step)
        assertTrue(draft.waterMeter)
        assertTrue(draft.waterTank)
        assertTrue(draft.waterWell)
    }

    @Test
    fun `AC3 - electricity toggles in place and Passer with nothing ticked moves on to Acces`() {
        toElectricity()
        val initial = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.AMENITIES_ELECTRICITY, initial.step)
        assertEquals(
            listOf(
                "Compteur électrique",
                "Compteur électrique individuel",
                "Groupe électrogène",
                "Panneaux solaires",
                "Passer",
            ),
            OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ELECTRICITY, initial)
                .messages.single().buttons.map { it.label },
        )

        val ticked = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.amenity(OnboardingAmenity.GENERATOR_SET)))
        assertTrue(ticked.inPlace)
        assertNull(ticked.answerLine)
        var draft = drafts[AGENT_ID]!!
        assertTrue(draft.generatorSet)
        assertEquals(
            listOf(
                "Compteur électrique",
                "Compteur électrique individuel",
                "✓ Groupe électrogène",
                "Panneaux solaires",
                "Valider",
            ),
            ticked.messages.single().buttons.map { it.label },
        )

        val unticked = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.amenity(OnboardingAmenity.GENERATOR_SET)))
        assertTrue(unticked.inPlace)
        draft = drafts[AGENT_ID]!!
        assertFalse(draft.generatorSet)
        assertEquals(
            listOf(
                "Compteur électrique",
                "Compteur électrique individuel",
                "Groupe électrogène",
                "Panneaux solaires",
                "Passer",
            ),
            unticked.messages.single().buttons.map { it.label },
        )

        val passed = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        assertFalse(passed.inPlace)
        assertEquals("Réponse : Passer", passed.answerLine)
        draft = drafts[AGENT_ID]!!
        assertFalse(draft.generatorSet)
        assertEquals(OnboardingStep.AMENITIES_ACCESS, draft.step)
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ACCESS, draft).messages, passed.messages)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC3 - Valider on electricity moves on to Acces with the selection labels in button order`() {
        storeDraft(OnboardingStep.AMENITIES_ELECTRICITY) {
            copy(solarPanel = true, electricityMeter = true)
        }

        val validated = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.VALIDATE))

        assertEquals("Réponse : Compteur électrique, Panneaux solaires", validated.answerLine)
        val draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.AMENITIES_ACCESS, draft.step)
        assertTrue(draft.electricityMeter)
        assertTrue(draft.solarPanel)
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ACCESS, draft).messages, validated.messages)
    }

    @Test
    fun `AC4 - Acces chooses one, clears the others and leads to the rent`() {
        toAccess()
        val initial = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.AMENITIES_ACCESS, initial.step)
        val prompt = OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ACCESS, initial)
        assertEquals(
            "Étape 4 sur 8 · Équipements (optionnel)\nComment accède-t-on au bien\u00A0?",
            prompt.messages.single().text,
        )
        assertEquals(
            listOf("Route bitumée", "Piste accessible en voiture", "Piste accessible à pied seulement", "Passer"),
            prompt.messages.single().buttons.map { it.label },
        )
        assertEquals(
            listOf("amenity:roadPaved", "amenity:trackAccessibleByCar", "amenity:trackInaccessibleByCar", "skip"),
            prompt.messages.single().buttons.map { it.action },
        )

        val chosen = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.amenity(OnboardingAmenity.ROAD_PAVED)))
        assertFalse(chosen.inPlace)
        assertEquals(OnboardingCopy.answering(OnboardingCopy.rentPrompt(formatter), "Route bitumée"), chosen)
        var draft = drafts[AGENT_ID]!!
        assertTrue(draft.roadPaved)
        assertFalse(draft.trackAccessibleByCar)
        assertFalse(draft.trackInaccessibleByCar)
        assertEquals(OnboardingStep.RENT, draft.step)

        storeDraft(OnboardingStep.AMENITIES_ACCESS) { copy(roadPaved = true) }
        val switched = assertNotNull(
            service.onAction(AGENT_ID, OnboardingActions.amenity(OnboardingAmenity.TRACK_INACCESSIBLE_BY_CAR)),
        )
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.rentPrompt(formatter), "Piste accessible à pied seulement"),
            switched,
        )
        draft = drafts[AGENT_ID]!!
        assertFalse(draft.roadPaved)
        assertFalse(draft.trackAccessibleByCar)
        assertTrue(draft.trackInaccessibleByCar)
        assertEquals(OnboardingStep.RENT, draft.step)

        storeDraft(OnboardingStep.AMENITIES_ACCESS) { copy(roadPaved = true, trackAccessibleByCar = true) }
        val skipped = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        assertEquals(OnboardingCopy.answering(OnboardingCopy.rentPrompt(formatter), "Passer"), skipped)
        draft = drafts[AGENT_ID]!!
        assertFalse(draft.roadPaved)
        assertFalse(draft.trackAccessibleByCar)
        assertFalse(draft.trackInaccessibleByCar)
        assertEquals(OnboardingStep.RENT, draft.step)
        assertEquals(now, draft.modifiedAt)

        val atAccess = storeDraft(OnboardingStep.AMENITIES_ACCESS) { copy(roadPaved = true) }
        val saves = saveCount
        val stale = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.amenity(OnboardingAmenity.WATER_METER)))
        assertFalse(stale.inPlace)
        assertNull(stale.answerLine)
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ACCESS, atAccess), stale)
        val typed = assertNotNull(service.onText(AGENT_ID, "Route bitumée"))
        assertNull(typed.answerLine)
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ACCESS, atAccess), typed)
        assertEquals(saves + 2, saveCount)
        assertEquals(atAccess, drafts[AGENT_ID])
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC6 - editing key facts asks Meuble when it applies, keeps the furnishing on Passer and the recap shows it`() {
        fullDraft(OnboardingStep.RECAP)
        drafts[AGENT_ID] = drafts[AGENT_ID]!!.copy(furnitureType = FurnitureType.UNFURNISHED)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.FACTS))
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
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.FURNITURE, draft.step)
        assertTrue(draft.editing)
        assertEquals(FurnitureType.UNFURNISHED, draft.furnitureType)

        val done = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        assertEquals("Réponse : Passer", done.answerLine)
        assertEquals(3, done.messages.size)
        assertEquals(OnboardingCopy.FACTS_UPDATED, done.messages[0].text)
        assertTrue(done.messages[1].text.contains("Meublé : Non meublé"))
        assertEquals(OnboardingCopy.confirmationPrompt(), done.messages[2])
        draft = drafts[AGENT_ID]!!
        assertEquals(FurnitureType.UNFURNISHED, draft.furnitureType)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC6 - editing key facts replaces the furnishing when answered and ends after the area without Meuble`() {
        fullDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.FACTS))
        service.onAction(AGENT_ID, OnboardingActions.SKIP)
        service.onAction(AGENT_ID, OnboardingActions.SKIP)
        service.onAction(AGENT_ID, OnboardingActions.SKIP)
        val replaced = assertNotNull(
            service.onAction(AGENT_ID, OnboardingActions.furniture(FurnitureType.FULLY_FURNISHED)),
        )
        assertEquals("Réponse : Meublé", replaced.answerLine)
        assertEquals(OnboardingCopy.FACTS_UPDATED, replaced.messages[0].text)
        assertTrue(replaced.messages[1].text.contains("Meublé : Meublé"))
        var draft = drafts[AGENT_ID]!!
        assertEquals(FurnitureType.FULLY_FURNISHED, draft.furnitureType)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)

        fullDraft(OnboardingStep.RECAP)
        drafts[AGENT_ID] = drafts[AGENT_ID]!!.copy(
            propertyCategory = PropertyCategory.COMMERCIAL,
            propertyType = PropertyType.OFFICE,
        )
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.FACTS))
        service.onAction(AGENT_ID, OnboardingActions.SKIP)
        service.onAction(AGENT_ID, OnboardingActions.SKIP)
        val areaDone = assertNotNull(service.onText(AGENT_ID, "90"))
        assertNull(areaDone.answerLine)
        assertEquals(3, areaDone.messages.size)
        assertEquals(OnboardingCopy.FACTS_UPDATED, areaDone.messages[0].text)
        draft = drafts[AGENT_ID]!!
        assertEquals(90, draft.area)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC6 - Modifier offers Equipements and editing them walks Eau, Electricite and Acces back to the recap`() {
        fullDraft(OnboardingStep.RECAP)
        drafts[AGENT_ID] = drafts[AGENT_ID]!!.copy(
            waterMeter = true,
            waterWell = true,
            electricityMeter = true,
            roadPaved = true,
        )
        val picker = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.MODIFY))
        val labels = picker.messages.single().buttons.map { it.label }
        assertEquals("Équipements", labels[labels.indexOf("Informations clés") + 1])
        assertTrue(picker.messages.single().buttons.any { it.action == OnboardingActions.edit(OnboardingEdit.AMENITIES) })

        val water = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.AMENITIES)))
        assertEquals("Réponse : Équipements", water.answerLine)
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.AMENITIES_WATER, draft.step)
        assertTrue(draft.editing)
        assertEquals(
            listOf("✓ Compteur d'eau", "Compteur d'eau individuel", "Citerne", "✓ Forage", "Valider"),
            water.messages.single().buttons.map { it.label },
        )

        val electricity = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.VALIDATE))
        assertEquals("Réponse : Compteur d'eau, Forage", electricity.answerLine)
        assertEquals(
            listOf(
                "✓ Compteur électrique",
                "Compteur électrique individuel",
                "Groupe électrogène",
                "Panneaux solaires",
                "Valider",
            ),
            electricity.messages.single().buttons.map { it.label },
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.AMENITIES_ELECTRICITY, draft.step)
        assertTrue(draft.editing)
        assertTrue(draft.waterMeter)
        assertTrue(draft.waterWell)

        val toggled = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.amenity(OnboardingAmenity.SOLAR_PANEL)))
        assertTrue(toggled.inPlace)
        draft = drafts[AGENT_ID]!!
        assertTrue(draft.solarPanel)
        assertEquals(OnboardingStep.AMENITIES_ELECTRICITY, draft.step)

        val access = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.VALIDATE))
        assertEquals("Réponse : Compteur électrique, Panneaux solaires", access.answerLine)
        assertEquals(
            listOf("Route bitumée", "Piste accessible en voiture", "Piste accessible à pied seulement", "Passer"),
            access.messages.single().buttons.map { it.label },
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.AMENITIES_ACCESS, draft.step)
        assertTrue(draft.roadPaved)

        val done = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        assertEquals("Réponse : Passer", done.answerLine)
        assertEquals(3, done.messages.size)
        assertEquals(OnboardingCopy.AMENITIES_UPDATED, done.messages[0].text)
        assertTrue(done.messages[1].text.contains("Eau : Compteur d'eau, Forage"))
        assertTrue(done.messages[1].text.contains("Électricité : Compteur électrique, Panneaux solaires"))
        assertTrue(done.messages[1].text.contains("Accès : Route bitumée"))
        assertFalse(done.messages[1].text.contains("Meublé :"))
        assertEquals(OnboardingCopy.confirmationPrompt(), done.messages[2])
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        assertTrue(draft.roadPaved)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC6 - editing Equipements changes the access choice, clears the others and returns Equipements mis a jour`() {
        fullDraft(OnboardingStep.RECAP)
        drafts[AGENT_ID] = drafts[AGENT_ID]!!.copy(roadPaved = true)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.AMENITIES))
        service.onAction(AGENT_ID, OnboardingActions.SKIP)
        service.onAction(AGENT_ID, OnboardingActions.SKIP)

        val done = assertNotNull(
            service.onAction(AGENT_ID, OnboardingActions.amenity(OnboardingAmenity.TRACK_ACCESSIBLE_BY_CAR)),
        )

        assertEquals("Réponse : Piste accessible en voiture", done.answerLine)
        assertEquals(OnboardingCopy.AMENITIES_UPDATED, done.messages[0].text)
        assertTrue(done.messages[1].text.contains("Accès : Piste accessible en voiture"))
        assertFalse(done.messages[1].text.contains("Route bitumée"))
        val draft = drafts[AGENT_ID]!!
        assertFalse(draft.roadPaved)
        assertTrue(draft.trackAccessibleByCar)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC7 - Confirmer at the furnishing or amenity questions re-sends the prompt and creates nothing`() {
        toFurniture()
        val atFurniture = drafts[AGENT_ID]!!
        val saves = saveCount
        val confirm = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.CONFIRM))
        assertEquals(OnboardingCopy.furniturePrompt(), confirm)
        assertNull(confirm.answerLine)
        assertEquals(saves + 1, saveCount)
        assertEquals(atFurniture, drafts[AGENT_ID])

        service.onAction(AGENT_ID, OnboardingActions.SKIP)
        val atWater = drafts[AGENT_ID]!!
        val waterSaves = saveCount
        val waterConfirm = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.CONFIRM))
        assertEquals(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, atWater), waterConfirm)
        assertEquals(waterSaves + 1, saveCount)
        assertEquals(atWater, drafts[AGENT_ID])
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC8 - resume and RETRY render the stored ticks, typed text is refused without saving and legacy drafts still finish`() {
        storeDraft(OnboardingStep.AMENITIES_WATER) { copy(waterMeter = true, waterWell = true) }
        val resumed = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.RESUME))
        assertEquals("Réponse : Reprendre", resumed.answerLine)
        val message = resumed.messages.single()
        assertTrue(message.text.contains("Reprenons : Location · Appartement · Yaoundé — Bastos."))
        assertEquals(
            listOf("✓ Compteur d'eau", "Compteur d'eau individuel", "Citerne", "✓ Forage", "Valider"),
            message.buttons.map { it.label },
        )
        val asking = "Quel accès à l'eau\u00A0? (plusieurs choix possibles)"
        assertEquals(
            listOf(ChatSpan(message.text.length - asking.length, message.text.length)),
            message.emphasis,
        )

        storeDraft(OnboardingStep.AMENITIES_ELECTRICITY) { copy(solarPanel = true) }
        val retried = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.RETRY))
        assertEquals(
            listOf(
                "Compteur électrique",
                "Compteur électrique individuel",
                "Groupe électrogène",
                "✓ Panneaux solaires",
                "Valider",
            ),
            retried.messages.single().buttons.map { it.label },
        )

        val atElectricity = drafts[AGENT_ID]!!
        val saves = saveCount
        val refused = assertNotNull(service.onText(AGENT_ID, "Panneaux solaires"))
        assertFalse(refused.inPlace)
        assertNull(refused.answerLine)
        assertEquals(OnboardingCopy.amenitiesInvalidPrompt(OnboardingAmenity.Group.ELECTRICITY, atElectricity), refused)
        assertEquals(saves + 1, saveCount)
        assertEquals(atElectricity, drafts[AGENT_ID])
        assertTrue(drafts[AGENT_ID]!!.solarPanel)

        storeDraft(OnboardingStep.RENT) { copy(price = null) }
        service.onText(AGENT_ID, "150K FCFA")
        service.onText(AGENT_ID, "2")
        service.onText(AGENT_ID, "1")
        service.onText(AGENT_ID, "12 mois")
        service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.NOW))
        service.onText(AGENT_ID, "Étienne")
        service.onText(AGENT_ID, "Nkoulou")
        service.onText(AGENT_ID, "etienne.nkoulou@exemple.test")
        service.onText(AGENT_ID, "+237 6 90 00 00 42")
        val recap = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP))
        assertTrue(recap.messages[1].text.contains("Équipements : Non renseignés"))
        assertFalse(recap.messages[1].text.contains("Meublé :"))
        assertEquals(OnboardingStep.RECAP, drafts[AGENT_ID]!!.step)
        verifyNoInteractions(creationService)
    }

    private fun restart() {
        service.onAction(AGENT_ID, OnboardingActions.RESTART)
    }

    private fun toCity() {
        if (drafts[AGENT_ID] == null) {
            service.start(AGENT_ID)
        } else {
            restart()
        }
        service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.RENTAL))
        service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL))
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

    private fun toBathrooms() {
        toFacts()
        service.onAction(AGENT_ID, OnboardingActions.rooms("3"))
    }

    private fun toArea() {
        toBathrooms()
        service.onAction(AGENT_ID, OnboardingActions.bathrooms(2))
    }

    private fun toFurniture() {
        toArea()
        service.onAction(AGENT_ID, OnboardingActions.SKIP)
    }

    private fun toWater() {
        toFurniture()
        service.onAction(AGENT_ID, OnboardingActions.SKIP)
    }

    private fun toElectricity() {
        toWater()
        service.onAction(AGENT_ID, OnboardingActions.SKIP)
    }

    private fun toAccess() {
        toElectricity()
        service.onAction(AGENT_ID, OnboardingActions.SKIP)
    }

    private fun toRent() {
        toAccess()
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
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.APARTMENT,
            cityId = YAOUNDE_ID,
            neighborhoodId = BASTOS_ID,
            createdAt = Date(0),
            modifiedAt = now,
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

    @Test
    fun `AC7 - doneCommand with an active draft replies the draft reminder and keeps the draft`() {
        service.start(AGENT_ID)
        val before = assertNotNull(drafts[AGENT_ID])
        val saved = saveCount

        val reply = service.doneCommand(AGENT_ID)

        assertEquals(OnboardingCopy.draftNothingToFinish(), reply)
        assertEquals(before, drafts[AGENT_ID])
        assertEquals(saved, saveCount)
        verify(draftDao, never()).deleteById(any())
    }

    @Test
    fun `AC10 - doneCommand with nothing in progress returns the idle reply with Ajouter un bien and Ajouter des photos`() {
        val reply = service.doneCommand(AGENT_ID)

        assertEquals(OnboardingCopy.nothingToFinish(), reply)
        assertEquals(draftDao.findByAgentId(AGENT_ID), null)
        verify(draftDao, never()).save(any())
        verify(draftDao, never()).deleteById(any())
    }

    @Test
    fun `AC4 - doneCommand for an unverified agent with no draft sends no message`() {
        val reply = service.doneCommand(UNVERIFIED_AGENT_ID)

        assertEquals(ChatReply(emptyList()), reply)
        verify(draftDao, never()).save(any())
        verify(draftDao, never()).deleteById(any())
    }

    @Test
    fun `AC3 - nothingToCancel for a verified agent returns the idle reply with Ajouter un bien`() {
        val reply = service.nothingToCancel(AGENT_ID)

        assertEquals(OnboardingCopy.nothingToCancel(), reply)
        verify(draftDao, never()).save(any())
        verify(draftDao, never()).deleteById(any())
    }

    @Test
    fun `AC4 - nothingToCancel for an unverified agent sends no message`() {
        val reply = service.nothingToCancel(UNVERIFIED_AGENT_ID)

        assertEquals(ChatReply(emptyList()), reply)
        verify(draftDao, never()).save(any())
        verify(draftDao, never()).deleteById(any())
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
