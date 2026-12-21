package com.wutsi.ndopify.onboarding.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.onboarding.server.conversation.AvailabilityChoice
import com.wutsi.ndopify.onboarding.server.conversation.ChatMessage
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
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

class OnboardingSaleEditTransactionTest {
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
    private val doualaNeighbourhoods = listOf(akwa, bonanjo, bonapriso)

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
    fun `AC5 - Modifier on a sale offers sale answers, Prix de vente, Transaction and Retour without creating`() {
        saleDraft(OnboardingStep.RECAP)
        val saves = saveCount

        val reply = service.onAction(AGENT_ID, OnboardingActions.MODIFY)!!

        assertEquals(OnboardingCopy.editPickerPrompt(ListingType.SALE, amenities = true), reply)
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
                "Prix de vente",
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
                OnboardingActions.edit(OnboardingEdit.SALE_PRICE),
                OnboardingActions.edit(OnboardingEdit.OWNER),
                OnboardingActions.edit(OnboardingEdit.PHOTOS),
                OnboardingActions.RECAP,
            ),
            picker.buttons.map { it.action },
        )
        for (absent in listOf(
            "Loyer",
            "Dépôt de garantie",
            "Avance",
            "Durée du bail",
            "Disponible à partir du",
        )) {
            assertFalse(
                picker.buttons.any { it.label.contains(absent, ignoreCase = true) },
                "sale picker must not contain '$absent'",
            )
        }
        val draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.EDIT_PICKER, draft.step)
        assertFalse(draft.editing)
        assertFalse(draft.changingTransaction)
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(now, draft.modifiedAt)
        assertEquals(saves + 1, saveCount)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC5 - editing the sale price shows the current compact price, validates, confirms Prix de vente mis à jour and returns the updated sale recap`() {
        saleDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val saves = saveCount

        val question = service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.SALE_PRICE))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.salePricePrompt(formatter, 45_000_000L), "Prix de vente"), question)
        assertEquals(
            "Étape 5 sur 8 · Prix de vente\nNouveau prix de vente ? Actuel : 45M FCFA",
            question.messages.single().text,
        )
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.SALE_PRICE, draft.step)
        assertTrue(draft.editing)
        assertFalse(draft.changingTransaction)
        assertEquals(45_000_000L, draft.price)
        assertEquals(now, draft.modifiedAt)
        assertEquals(saves + 1, saveCount)

        assertEquals(OnboardingCopy.salePricePrompt(formatter, 45_000_000L), service.onAction(AGENT_ID, OnboardingActions.RETRY))
        assertEquals(saves + 2, saveCount)
        assertEquals(draft, drafts[AGENT_ID])

        val atPrice = draft
        val invalid = service.onText(AGENT_ID, "45 millions")!!
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.salePriceInvalid(formatter))),
            invalid,
        )
        assertEquals(saves + 3, saveCount)
        assertEquals(atPrice, drafts[AGENT_ID])
        assertEquals(45_000_000L, drafts[AGENT_ID]!!.price)

        val updated = service.onText(AGENT_ID, "50M FCFA")!!
        assertEquals(3, updated.messages.size)
        assertEquals(OnboardingCopy.SALE_PRICE_UPDATED, updated.messages[0].text)
        assertTrue(updated.messages[0].buttons.isEmpty())
        assertTrue(updated.messages[1].text.contains("Transaction : Vente"))
        assertTrue(updated.messages[1].text.contains("Prix de vente : 50M FCFA"))
        assertFalse(updated.messages[1].text.contains("Loyer"))
        assertEquals(OnboardingCopy.confirmationPrompt(), updated.messages[2])
        draft = drafts[AGENT_ID]!!
        assertEquals(50_000_000L, draft.price)
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        assertFalse(draft.changingTransaction)
        assertEquals(now, draft.modifiedAt)
        assertEquals(saves + 4, saveCount)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC5 - editing shared sale answers (type, city, neighbourhood, facts, owner) keeps the sale transaction and returns the updated sale recap`() {
        // Type
        saleDraft(OnboardingStep.RECAP)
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
                OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.SALE),
                "Résidentiel",
            ),
            service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL)),
        )
        val typeDone = service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.APARTMENT))!!
        assertEquals(3, typeDone.messages.size)
        assertEquals(OnboardingCopy.UPDATED, typeDone.messages[0].text)
        assertTrue(typeDone.messages[1].text.contains("Transaction : Vente"))
        assertTrue(typeDone.messages[1].text.contains("Type de bien : Appartement"))
        assertEquals(OnboardingCopy.confirmationPrompt(), typeDone.messages[2])
        draft = drafts[AGENT_ID]!!
        assertEquals(PropertyCategory.RESIDENTIAL, draft.propertyCategory)
        assertEquals(PropertyType.APARTMENT, draft.propertyType)
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)

        // City -> neighbourhood
        saleDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val cityQuestion = service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.CITY))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.cityPrompt(YAOUNDE_ID, "Yaoundé"), "Ville"), cityQuestion)
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.cityListPrompt(cityList), "Autre ville"),
            service.onAction(AGENT_ID, OnboardingActions.CITY_OTHER),
        )
        assertEquals(
            OnboardingCopy.neighbourhoodCityPrompt("Douala", 3, doualaNeighbourhoods),
            service.onText(AGENT_ID, "Douala"),
        )
        val cityDone = service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BONAPRISO_ID))!!
        assertEquals(3, cityDone.messages.size)
        assertEquals(OnboardingCopy.UPDATED, cityDone.messages[0].text)
        assertTrue(cityDone.messages[1].text.contains("Transaction : Vente"))
        assertTrue(cityDone.messages[1].text.contains("Ville : Douala"))
        assertTrue(cityDone.messages[1].text.contains("Quartier : Bonapriso"))
        assertTrue(cityDone.messages[1].text.contains("Prix de vente : 45M FCFA"))
        assertEquals(OnboardingCopy.confirmationPrompt(), cityDone.messages[2])
        draft = drafts[AGENT_ID]!!
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(DOUALA_ID, draft.cityId)
        assertEquals(BONAPRISO_ID, draft.neighborhoodId)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)

        // Neighbourhood
        saleDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val neighbourhoodQuestion =
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.NEIGHBOURHOOD))!!
        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.neighbourhoodCityPrompt("Douala", 3, doualaNeighbourhoods),
                "Quartier",
            ),
            neighbourhoodQuestion,
        )
        val neighbourhoodDone = service.onAction(AGENT_ID, OnboardingActions.neighbourhood(AKWA_ID))!!
        assertEquals(3, neighbourhoodDone.messages.size)
        assertEquals(OnboardingCopy.UPDATED, neighbourhoodDone.messages[0].text)
        assertTrue(neighbourhoodDone.messages[1].text.contains("Transaction : Vente"))
        assertTrue(neighbourhoodDone.messages[1].text.contains("Quartier : Akwa"))
        assertEquals(OnboardingCopy.confirmationPrompt(), neighbourhoodDone.messages[2])
        draft = drafts[AGENT_ID]!!
        assertEquals(AKWA_ID, draft.neighborhoodId)
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)

        // Facts skip keeps the existing answers
        saleDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.roomsPrompt(), "Informations clés"),
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.FACTS)),
        )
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
        assertTrue(factsDone.messages[1].text.contains("Transaction : Vente"))
        assertTrue(factsDone.messages[1].text.contains("Pièces : 3"))
        assertTrue(factsDone.messages[1].text.contains("Salles de bain : 2"))
        assertTrue(factsDone.messages[1].text.contains("Surface : 120 m²"))
        assertEquals(OnboardingCopy.confirmationPrompt(), factsDone.messages[2])
        draft = drafts[AGENT_ID]!!
        assertEquals("3", draft.rooms)
        assertEquals(2, draft.bathrooms)
        assertEquals(120, draft.area)
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)

        // Owner walk
        saleDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        assertEquals(
            OnboardingCopy.answering(ChatReply.one(OnboardingCopy.ownerFirstNamePrompt(formatter)), "Propriétaire"),
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.OWNER)),
        )
        assertEquals(ChatReply.one(OnboardingCopy.ownerLastNamePrompt()), service.onText(AGENT_ID, "Mireille"))
        assertEquals(ChatReply.one(OnboardingCopy.ownerEmailPrompt()), service.onText(AGENT_ID, "Ebongue"))
        assertEquals(
            ChatReply.one(OnboardingCopy.ownerWhatsappPrompt(formatter)),
            service.onText(AGENT_ID, "mireille.ebongue@exemple.test"),
        )
        val ownerDone = service.onText(AGENT_ID, "+237 6 90 00 01 17")!!
        assertEquals(3, ownerDone.messages.size)
        assertEquals(OnboardingCopy.UPDATED, ownerDone.messages[0].text)
        assertTrue(ownerDone.messages[1].text.contains("Transaction : Vente"))
        assertTrue(ownerDone.messages[1].text.contains("Prénom : Mireille"))
        assertTrue(ownerDone.messages[1].text.contains("Prix de vente : 45M FCFA"))
        assertEquals(OnboardingCopy.confirmationPrompt(), ownerDone.messages[2])
        draft = drafts[AGENT_ID]!!
        assertEquals("Mireille", draft.ownerFirstName)
        assertEquals("Ebongue", draft.ownerLastName)
        assertEquals("mireille.ebongue@exemple.test", draft.ownerEmail)
        assertEquals("+237690000117", draft.ownerWhatsapp)
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC5 - editing the sale owner WhatsApp accepts a number without country code`() {
        saleDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        assertEquals(
            OnboardingCopy.answering(ChatReply.one(OnboardingCopy.ownerFirstNamePrompt(formatter)), "Propriétaire"),
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.OWNER)),
        )
        assertEquals(ChatReply.one(OnboardingCopy.ownerLastNamePrompt()), service.onText(AGENT_ID, "Mireille"))
        assertEquals(ChatReply.one(OnboardingCopy.ownerEmailPrompt()), service.onText(AGENT_ID, "Ebongue"))
        val question = service.onText(AGENT_ID, "mireille.ebongue@exemple.test")
        assertEquals(ChatReply.one(OnboardingCopy.ownerWhatsappPrompt(formatter)), question)
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\nNuméro WhatsApp du propriétaire : Ex. : 6 7\u20601 2\u20603 4\u20605 6\u20607",
            question!!.messages.single().text,
        )
        val atQuestion = drafts[AGENT_ID]

        val invalid = service.onText(AGENT_ID, "abc")!!
        assertEquals(ChatReply.one(ChatMessage(OnboardingCopy.whatsappInvalidMessage(formatter))), invalid)
        assertEquals(
            "Ce numéro n'est pas un numéro mobile valide. Exemple : 6 7\u20601 2\u20603 4\u20605 6\u20607",
            invalid.messages.single().text,
        )
        assertEquals(atQuestion, drafts[AGENT_ID])

        val updated = service.onText(AGENT_ID, "6 90 00 01 18")!!
        assertEquals(3, updated.messages.size)
        assertEquals(OnboardingCopy.UPDATED, updated.messages[0].text)
        assertTrue(updated.messages[1].text.contains("Transaction : Vente"))
        assertTrue(updated.messages[1].text.contains("Numéro WhatsApp : +237 6 90 00 01 18"))
        assertEquals(OnboardingCopy.confirmationPrompt(), updated.messages[2])
        val draft = drafts[AGENT_ID]!!
        assertEquals("+237690000118", draft.ownerWhatsapp)
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.editing)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC5 - changing Transaction from Vente to Location clears the sale price and asks rent, deposit, advance, lease and availability before returning the Location recap`() {
        saleDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val saves = saveCount

        val transactionQuestion = service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.TRANSACTION))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.transactionPrompt(), "Transaction"), transactionQuestion)
        assertEquals(
            "Étape 1 sur 8 · Transaction\nLocation ou vente ?",
            transactionQuestion.messages.single().text,
        )
        assertEquals(
            listOf("Location", "Vente"),
            transactionQuestion.messages.single().buttons.map { it.label },
        )
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.TRANSACTION, draft.step)
        assertTrue(draft.changingTransaction)
        assertFalse(draft.editing)
        assertEquals(saves + 1, saveCount)

        val rentQuestion = service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.RENTAL))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.rentPrompt(formatter), "Location"), rentQuestion)
        assertEquals(
            "Étape 5 sur 8 · Loyer\nQuel est le loyer mensuel ? Ex. : 150K FCFA",
            rentQuestion.messages.single().text,
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(ListingType.RENTAL, draft.listingType)
        assertNull(draft.price)
        assertNull(draft.securityDeposit)
        assertNull(draft.advanceRent)
        assertNull(draft.leaseTerm)
        assertNull(draft.availableFrom)
        assertEquals(OnboardingStep.RENT, draft.step)
        assertTrue(draft.changingTransaction)
        assertFalse(draft.editing)
        assertEquals(PropertyType.HOUSE, draft.propertyType)
        assertEquals(DOUALA_ID, draft.cityId)
        assertEquals(BONAPRISO_ID, draft.neighborhoodId)
        assertEquals("3", draft.rooms)
        assertEquals(2, draft.bathrooms)
        assertEquals(120, draft.area)
        assertEquals("Étienne", draft.ownerFirstName)
        assertEquals("Nkoulou", draft.ownerLastName)
        assertEquals("etienne.nkoulou@exemple.test", draft.ownerEmail)
        assertEquals("+237690000042", draft.ownerWhatsapp)
        assertEquals(saves + 2, saveCount)

        assertEquals(OnboardingCopy.depositPrompt(), service.onText(AGENT_ID, "175K FCFA"))
        draft = drafts[AGENT_ID]!!
        assertEquals(175_000L, draft.price)
        assertEquals(OnboardingStep.DEPOSIT, draft.step)
        assertTrue(draft.changingTransaction)

        assertEquals(OnboardingCopy.advancePrompt(), service.onText(AGENT_ID, "2 mois"))
        draft = drafts[AGENT_ID]!!
        assertEquals(2, draft.securityDeposit)
        assertEquals(OnboardingStep.ADVANCE, draft.step)
        assertTrue(draft.changingTransaction)

        assertEquals(OnboardingCopy.leaseTermPrompt(), service.onText(AGENT_ID, "1 mois"))
        draft = drafts[AGENT_ID]!!
        assertEquals(1, draft.advanceRent)
        assertEquals(OnboardingStep.LEASE_TERM, draft.step)
        assertTrue(draft.changingTransaction)

        assertEquals(OnboardingCopy.availabilityPrompt(), service.onText(AGENT_ID, "12 mois"))
        draft = drafts[AGENT_ID]!!
        assertEquals(12, draft.leaseTerm)
        assertEquals(OnboardingStep.AVAILABILITY, draft.step)
        assertTrue(draft.changingTransaction)

        val recapReply = service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.NOW))!!
        assertEquals(2, recapReply.messages.size)
        val recap = recapReply.messages[0].text
        assertTrue(recap.startsWith("Récapitulatif\n"))
        assertTrue(recap.contains("Transaction : Location"))
        assertTrue(recap.contains("Type de bien : Villa, maison"))
        assertTrue(recap.contains("Ville : Douala"))
        assertTrue(recap.contains("Quartier : Bonapriso"))
        assertTrue(recap.contains("Pièces : 3"))
        assertTrue(recap.contains("Salles de bain : 2"))
        assertTrue(recap.contains("Surface : 120 m²"))
        assertTrue(recap.contains("Loyer : 175K FCFA / mois"))
        assertTrue(recap.contains("Dépôt de garantie : 2 mois"))
        assertTrue(recap.contains("Avance : 1 mois"))
        assertTrue(recap.contains("Durée du bail : 12 mois"))
        assertTrue(recap.contains("Disponible à partir du : ${formatter.date(today)}"))
        assertTrue(recap.contains("Prénom : Étienne"))
        assertFalse(recap.contains("Prix de vente"))
        assertFalse(recapReply.messages[1].text.contains(OnboardingCopy.UPDATED))
        assertEquals(OnboardingCopy.confirmationPrompt(), recapReply.messages[1])
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.changingTransaction)
        assertFalse(draft.editing)
        assertEquals(ListingType.RENTAL, draft.listingType)
        assertEquals(today, draft.availableFrom)
        assertEquals(now, draft.modifiedAt)

        // The typed-date availability path completes the change the same way, with no update line.
        saleDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.TRANSACTION))
        service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.RENTAL))
        service.onText(AGENT_ID, "175K FCFA")
        service.onText(AGENT_ID, "2 mois")
        service.onText(AGENT_ID, "1 mois")
        service.onText(AGENT_ID, "12 mois")
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.availabilityDatePrompt(), "Autre date"),
            service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.OTHER)),
        )
        val dateReply = service.onText(AGENT_ID, "15/02/2027")!!
        assertEquals(2, dateReply.messages.size)
        assertTrue(dateReply.messages[0].text.contains("Transaction : Location"))
        assertTrue(dateReply.messages[0].text.contains("Disponible à partir du : ${formatter.date(LocalDate.of(2027, 2, 15))}"))
        assertEquals(OnboardingCopy.confirmationPrompt(), dateReply.messages[1])
        draft = drafts[AGENT_ID]!!
        assertEquals(LocalDate.of(2027, 2, 15), draft.availableFrom)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.changingTransaction)
        assertFalse(draft.editing)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC5 - changing Transaction from Location to Vente clears rental terms and asks the sale price before returning the sale recap`() {
        rentalDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val saves = saveCount

        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.transactionPrompt(), "Transaction"),
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.TRANSACTION)),
        )
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.TRANSACTION, draft.step)
        assertTrue(draft.changingTransaction)
        assertFalse(draft.editing)
        assertEquals(saves + 1, saveCount)

        val salePriceQuestion = service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.SALE))!!
        assertEquals(OnboardingCopy.answering(OnboardingCopy.salePricePrompt(formatter), "Vente"), salePriceQuestion)
        assertEquals(
            "Étape 5 sur 8 · Prix de vente\nQuel est le prix de vente ? Ex. : 45M FCFA",
            salePriceQuestion.messages.single().text,
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(ListingType.SALE, draft.listingType)
        assertNull(draft.price)
        assertNull(draft.securityDeposit)
        assertNull(draft.advanceRent)
        assertNull(draft.leaseTerm)
        assertNull(draft.availableFrom)
        assertEquals(OnboardingStep.SALE_PRICE, draft.step)
        assertTrue(draft.changingTransaction)
        assertFalse(draft.editing)
        assertEquals(PropertyType.APARTMENT, draft.propertyType)
        assertEquals(YAOUNDE_ID, draft.cityId)
        assertEquals(BASTOS_ID, draft.neighborhoodId)
        assertEquals("3", draft.rooms)
        assertEquals(2, draft.bathrooms)
        assertEquals(120, draft.area)
        assertEquals("Étienne", draft.ownerFirstName)
        assertEquals("Nkoulou", draft.ownerLastName)
        assertEquals("etienne.nkoulou@exemple.test", draft.ownerEmail)
        assertEquals("+237690000042", draft.ownerWhatsapp)

        val atPrice = draft
        val atPriceSaves = saveCount
        val invalid = service.onText(AGENT_ID, "45 millions")!!
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.salePriceInvalid(formatter))),
            invalid,
        )
        assertEquals(atPriceSaves + 1, saveCount)
        assertEquals(atPrice, drafts[AGENT_ID])
        assertEquals(OnboardingStep.SALE_PRICE, drafts[AGENT_ID]!!.step)
        assertTrue(drafts[AGENT_ID]!!.changingTransaction)

        val recapReply = service.onText(AGENT_ID, "45M FCFA")!!
        assertEquals(2, recapReply.messages.size)
        val recap = recapReply.messages[0].text
        assertTrue(recap.startsWith("Récapitulatif\n"))
        assertTrue(recap.contains("Transaction : Vente"))
        assertTrue(recap.contains("Type de bien : Appartement"))
        assertTrue(recap.contains("Ville : Yaoundé"))
        assertTrue(recap.contains("Quartier : Bastos"))
        assertTrue(recap.contains("Prix de vente : 45M FCFA"))
        for (absent in listOf("Loyer", "Dépôt de garantie", "Avance", "Durée du bail", "Disponible à partir du")) {
            assertFalse(recap.contains(absent), "sale recap must not contain '$absent'")
        }
        assertEquals(OnboardingCopy.confirmationPrompt(), recapReply.messages[1])
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.changingTransaction)
        assertFalse(draft.editing)
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(45_000_000L, draft.price)
        assertNull(draft.securityDeposit)
        assertNull(draft.advanceRent)
        assertNull(draft.leaseTerm)
        assertNull(draft.availableFrom)
        assertEquals(now, draft.modifiedAt)
        assertEquals(atPriceSaves + 2, saveCount)
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC2 - changing Transaction from Vente to Location with a sale Terrain or Immeuble clears category and type and asks the category question before the rental terms`() {
        saleDraft(OnboardingStep.RECAP)
        drafts[AGENT_ID] = drafts[AGENT_ID]!!.copy(
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.LAND,
        )
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.TRANSACTION))
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.categoryPrompt(), "Location"),
            service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.RENTAL)),
        )
        var draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, draft.step)
        assertNull(draft.propertyCategory)
        assertNull(draft.propertyType)
        assertEquals(ListingType.RENTAL, draft.listingType)
        assertTrue(draft.changingTransaction)
        assertNull(draft.price)

        assertEquals(
            OnboardingCopy.answering(
                OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL),
                "Résidentiel",
            ),
            service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL)),
        )
        assertEquals(
            OnboardingCopy.answering(OnboardingCopy.rentPrompt(formatter), "Appartement"),
            service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.APARTMENT)),
        )
        draft = drafts[AGENT_ID]!!
        assertEquals(OnboardingStep.RENT, draft.step)
        assertEquals(PropertyCategory.RESIDENTIAL, draft.propertyCategory)
        assertEquals(PropertyType.APARTMENT, draft.propertyType)
        assertTrue(draft.changingTransaction)

        saleDraft(OnboardingStep.RECAP)
        drafts[AGENT_ID] = drafts[AGENT_ID]!!.copy(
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
    fun `AC5 - stale or wrong-step sale edit actions change nothing`() {
        // Sale picker rejects rental-only edits without saving.
        saleDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val salePicker = drafts[AGENT_ID]!!
        val salePickerSaves = saveCount
        for (action in listOf(
            OnboardingActions.edit(OnboardingEdit.RENT),
            OnboardingActions.edit(OnboardingEdit.DEPOSIT),
            OnboardingActions.edit(OnboardingEdit.ADVANCE),
            OnboardingActions.edit(OnboardingEdit.LEASE_TERM),
            OnboardingActions.edit(OnboardingEdit.AVAILABILITY),
            "edit:unknown",
        )) {
            assertEquals(OnboardingCopy.editPickerPrompt(ListingType.SALE, amenities = true), service.onAction(AGENT_ID, action))
        }
        assertEquals(salePickerSaves + 6, saveCount)
        assertEquals(salePicker, drafts[AGENT_ID])

        // Rental picker rejects the sale price edit without saving.
        rentalDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val rentalPicker = drafts[AGENT_ID]!!
        val rentalPickerSaves = saveCount
        assertEquals(
            OnboardingCopy.editPickerPrompt(ListingType.RENTAL, amenities = true),
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.SALE_PRICE)),
        )
        assertEquals(rentalPickerSaves + 1, saveCount)
        assertEquals(rentalPicker, drafts[AGENT_ID])

        // At the sale recap, edit actions re-send the recap without saving.
        val saleRecapDraft = saleDraft(OnboardingStep.RECAP)
        val recapSaves = saveCount
        for (action in listOf(
            OnboardingActions.edit(OnboardingEdit.SALE_PRICE),
            OnboardingActions.edit(OnboardingEdit.RENT),
            OnboardingActions.edit(OnboardingEdit.TRANSACTION),
            OnboardingActions.edit(OnboardingEdit.CITY),
        )) {
            assertEquals(
                OnboardingCopy.recap(saleRecapDraft, "Douala", "Bonapriso", formatter),
                service.onAction(AGENT_ID, action),
            )
        }
        assertEquals(recapSaves + 4, saveCount)
        assertEquals(saleRecapDraft, drafts[AGENT_ID])

        // Unknown actions at the Transaction step during a change re-ask without saving.
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.TRANSACTION))
        val changing = drafts[AGENT_ID]!!
        assertTrue(changing.changingTransaction)
        val changingSaves = saveCount
        for (action in listOf(
            "transaction:UNKNOWN",
            "transaction:OTHER",
            OnboardingActions.type(PropertyType.APARTMENT),
            OnboardingActions.CONFIRM,
            "unknown",
        )) {
            assertEquals(OnboardingCopy.transactionPrompt(), service.onAction(AGENT_ID, action))
        }
        assertEquals(changingSaves + 5, saveCount)
        assertEquals(changing, drafts[AGENT_ID])

        // A stale edit action while editing the sale price re-asks the edit question without saving.
        service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.SALE))
        service.onText(AGENT_ID, "45M FCFA")
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val priceQuestion = service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.SALE_PRICE))!!
        assertEquals("Réponse : Prix de vente", priceQuestion.answerLine)
        val editingDraft = drafts[AGENT_ID]!!
        val editingSaves = saveCount
        assertEquals(
            OnboardingCopy.salePricePrompt(formatter, 45_000_000L),
            service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.CITY)),
        )
        assertEquals(editingSaves + 1, saveCount)
        assertEquals(editingDraft, drafts[AGENT_ID])
        verifyNoInteractions(creationService)
    }

    @Test
    fun `AC4 - changing the transaction through Modifier returns a new answerLine and the updated recap`() {
        storeDraft(OnboardingStep.TRANSACTION, ListingType.RENTAL)
        val earlierLocation = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.RENTAL)))
        assertEquals("Réponse : Location", earlierLocation.answerLine)

        rentalDraft(OnboardingStep.RECAP)
        service.onAction(AGENT_ID, OnboardingActions.MODIFY)
        val transaction = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.TRANSACTION)))
        assertEquals("Réponse : Transaction", transaction.answerLine)
        assertEquals(OnboardingCopy.transactionPrompt().messages, transaction.messages)

        val salePrice = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.SALE)))
        assertEquals("Réponse : Vente", salePrice.answerLine)
        assertEquals(OnboardingCopy.salePricePrompt(formatter).messages, salePrice.messages)

        val recap = assertNotNull(service.onText(AGENT_ID, "45M FCFA"))
        assertTrue(recap.messages[0].text.contains("Transaction : Vente"))
        assertTrue(recap.messages[0].text.contains("Prix de vente : 45M FCFA"))
        assertEquals(OnboardingCopy.confirmationPrompt(), recap.messages[1])
        assertNull(recap.answerLine)
        assertEquals("Réponse : Location", earlierLocation.answerLine)
        assertEquals("Réponse : Transaction", transaction.answerLine)
        assertEquals("Réponse : Vente", salePrice.answerLine)
        val draft = drafts[AGENT_ID]!!
        assertEquals(ListingType.SALE, draft.listingType)
        assertEquals(OnboardingStep.RECAP, draft.step)
        assertFalse(draft.changingTransaction)
        assertEquals(45_000_000L, draft.price)
        verifyNoInteractions(creationService)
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

    private fun saleDraft(step: OnboardingStep): OnboardingDraftEntity = storeDraft(step) {
        copy(
            rooms = "3",
            bathrooms = 2,
            area = 120,
            price = 45_000_000L,
            ownerFirstName = "Étienne",
            ownerLastName = "Nkoulou",
            ownerEmail = "etienne.nkoulou@exemple.test",
            ownerWhatsapp = "+237690000042",
        )
    }

    private fun rentalDraft(step: OnboardingStep): OnboardingDraftEntity =
        storeDraft(step, ListingType.RENTAL) {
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
