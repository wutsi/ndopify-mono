package com.wutsi.ndopify.onboarding.server.service

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.clearInvocations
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
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.listing.server.dao.ListingRepository
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.listing.server.service.verifier.ListingVerifierGeoLocalization
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.onboarding.server.conversation.ChatButton
import com.wutsi.ndopify.onboarding.server.conversation.ChatCapabilities
import com.wutsi.ndopify.onboarding.server.conversation.ChatMessage
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.dao.PositionSelectionRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPolicy
import com.wutsi.ndopify.onboarding.server.domain.PositionSelectionEntity
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.dto.LocationType
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.mockito.Mockito.verifyNoInteractions
import org.slf4j.LoggerFactory
import java.time.Clock
import java.util.Date
import java.util.Optional
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PositionCaptureServiceTest {
    companion object {
        private const val TENANT_ID = 1L
        private const val OTHER_TENANT_ID = 2L
        private const val AGENT_ID = 20L
        private const val OTHER_AGENT_ID = 90L
        private const val BASTOS_ID = 100L
        private const val BIYEM_ID = 101L
        private const val BONAPRISO_ID = 200L
        private const val LAT = 3.8925
        private const val LONG = 11.5114
        private const val OUTSIDE_LAT = 3.8480
        private const val OUTSIDE_LONG = 11.4990
        private const val NOW = 1_800_000_000_000L
        private const val HOUR_MS = 3_600_000L
        private const val TTL_HOURS = 48
        private val PHONE_IDENTITY = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        private val PHONE_IDENTITY_2 = "Appartement, Bastos · mandat n° 208 · Chantal Mbarga · 175K FCFA / mois"
        private val HOUSE_IDENTITY = "Villa, maison, Bonapriso · mandat n° 197 · Mireille Ebongue · 45M FCFA"
        private const val PHONE_CHOICE = "🔑 n° 203 · 150K · Étienne · Bastos"
        private const val PHONE_CHOICE_2 = "🔑 n° 208 · 175K · Chantal · Bastos"
        private const val HOUSE_CHOICE = "🔑 n° 197 · 45M · Mireille · Bonapriso"
        private val CAPS = ChatCapabilities(supportsLocationPin = true)
        private val PIN_LESS = ChatCapabilities(supportsLocationPin = false)
    }

    private val selectionDao = mock<PositionSelectionRepository>()
    private val listingDao = mock<ListingRepository>()
    private val listingService = mock<ListingService>()
    private val agentService = mock<AgentService>()
    private val tenantService = mock<TenantService>()
    private val locationService = mock<LocationService>()
    private val customerService = mock<CustomerService>()
    private val geoLocalization = mock<ListingVerifierGeoLocalization>()
    private val clock = mock<Clock>()

    private val policy = OnboardingDraftPolicy(TTL_HOURS)
    private val service = PositionCaptureService(
        selectionDao,
        listingDao,
        listingService,
        agentService,
        tenantService,
        DraftListingIdentity(locationService, customerService),
        geoLocalization,
        policy,
        clock,
    )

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
    private val otherTenant = tenant.copy(id = OTHER_TENANT_ID, name = "Other", partnerCentralUrl = null)

    private val agent = AgentEntity(
        id = AGENT_ID,
        party = PartyEntity(id = 200, firstName = "Aïcha", lastName = "T.", kycStatus = KycStatus.VERIFIED),
    )
    private val otherAgent = AgentEntity(
        id = OTHER_AGENT_ID,
        party = PartyEntity(id = 900, firstName = "Agent", lastName = "Other", kycStatus = KycStatus.VERIFIED),
    )
    private val unverifiedAgent = agent.copy(
        party = agent.party.copy(kycStatus = KycStatus.PENDING_VERIFICATION),
    )

    private val listing203 = ListingEntity(
        id = 10L,
        tenantId = TENANT_ID,
        mandate = MandateEntity(id = 203L, customerId = 503L, mandateType = MandateType.LISTING),
        agent = agent,
        status = ListingStatus.DRAFT,
        cityId = 10L,
        neighborhoodId = BASTOS_ID,
        propertyType = PropertyType.APARTMENT,
        listingType = ListingType.RENTAL,
        price = 150_000L,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
    )
    private val listing208 = ListingEntity(
        id = 11L,
        tenantId = TENANT_ID,
        mandate = MandateEntity(id = 208L, customerId = 508L, mandateType = MandateType.LISTING),
        agent = agent,
        status = ListingStatus.DRAFT,
        cityId = 10L,
        neighborhoodId = BASTOS_ID,
        propertyType = PropertyType.APARTMENT,
        listingType = ListingType.RENTAL,
        price = 175_000L,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
    )
    private val listing197 = ListingEntity(
        id = 12L,
        tenantId = TENANT_ID,
        mandate = MandateEntity(id = 197L, customerId = 597L, mandateType = MandateType.LISTING),
        agent = agent,
        status = ListingStatus.DRAFT,
        cityId = 11L,
        neighborhoodId = BONAPRISO_ID,
        propertyType = PropertyType.HOUSE,
        listingType = ListingType.SALE,
        price = 45_000_000L,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.NONE,
        latitude = 4.0471,
        longitude = 9.7032,
    )

    @BeforeEach
    fun setUp() {
        TenantContext.set(TENANT_ID)
        doReturn(tenant).whenever(tenantService).findById(TENANT_ID)
        doReturn(otherTenant).whenever(tenantService).findById(OTHER_TENANT_ID)
        doReturn(agent).whenever(agentService).findWithNeighborhoodsById(AGENT_ID)
        doReturn(otherAgent).whenever(agentService).findWithNeighborhoodsById(OTHER_AGENT_ID)
        doReturn(NOW).whenever(clock).millis()
        doReturn(location(BASTOS_ID, "Bastos", 10L, LocationType.NEIGHBORHOOD))
            .whenever(locationService).findByIdOrNull(BASTOS_ID)
        doReturn(location(BIYEM_ID, "Biyem-Assi", 10L, LocationType.NEIGHBORHOOD))
            .whenever(locationService).findByIdOrNull(BIYEM_ID)
        doReturn(location(BONAPRISO_ID, "Bonapriso", 11L, LocationType.NEIGHBORHOOD))
            .whenever(locationService).findByIdOrNull(BONAPRISO_ID)
        doReturn(customer("Étienne", "Nkoulou")).whenever(customerService).findByIdOrNull(503L)
        doReturn(customer("Chantal", "Mbarga")).whenever(customerService).findByIdOrNull(508L)
        doReturn(customer("Mireille", "Ebongue")).whenever(customerService).findByIdOrNull(597L)
        doReturn(false).whenever(geoLocalization).isOutsideNeighborhood(any(), anyOrNull(), any(), any())
    }

    @AfterEach
    fun tearDown() {
        TenantContext.remove()
    }

    private fun location(id: Long, name: String, parentId: Long, type: LocationType = LocationType.NEIGHBORHOOD) =
        LocationEntity(id = id, name = name, parentId = parentId, type = type, country = "CM")

    private fun customer(firstName: String, lastName: String) = CustomerEntity(
        party = PartyEntity(firstName = firstName, lastName = lastName),
    )

    private fun selection(
        listingId: Long = 10L,
        modifiedAt: Date = Date(NOW - HOUR_MS),
        createdAt: Date = Date(NOW - 2 * HOUR_MS),
        id: Long? = 7L,
        agentId: Long = AGENT_ID,
    ) = PositionSelectionEntity(
        id = id,
        agentId = agentId,
        listingId = listingId,
        createdAt = createdAt,
        modifiedAt = modifiedAt,
    )

    private fun stubSelection(selection: PositionSelectionEntity?) {
        doReturn(selection).whenever(selectionDao).findByAgentId(selection?.agentId ?: AGENT_ID)
    }

    private fun stubListingFind(listing: ListingEntity?) {
        doReturn(if (listing == null) Optional.empty<ListingEntity>() else Optional.of(listing))
            .whenever(listingDao).findById(listing?.id ?: 10L)
    }

    private fun expiredReply() = ChatReply.one(
        ChatMessage(
            OnboardingCopy.POSITION_EXPIRED,
            listOf(ChatButton(OnboardingCopy.CAPTURER_POSITION, action = OnboardingActions.POSITION)),
        ),
    )

    private fun cancelledReply() = ChatReply.one(
        ChatMessage(
            OnboardingCopy.POSITION_CANCELLED,
            listOf(ChatButton(OnboardingCopy.CAPTURER_POSITION, action = OnboardingActions.POSITION)),
        ),
    )

    private fun unsolicitedReply() = ChatReply.one(
        ChatMessage(
            OnboardingCopy.POSITION_UNSOLICITED,
            listOf(ChatButton(OnboardingCopy.CAPTURER_POSITION, action = OnboardingActions.POSITION)),
        ),
    )

    @Test
    fun `AC1 - unverified agents are refused on start, action and pin without touching a selection or listing`() {
        doReturn(unverifiedAgent).whenever(agentService).findWithNeighborhoodsById(AGENT_ID)

        assertEquals(
            OnboardingCopy.unverified(tenant.partnerCentralUrl),
            service.start(AGENT_ID, CAPS),
        )
        assertNull(service.onAction(AGENT_ID, OnboardingActions.positionListing(10L), CAPS))
        assertEquals(
            OnboardingCopy.unverified(tenant.partnerCentralUrl),
            service.onPin(AGENT_ID, LAT, LONG, CAPS),
        )
        verifyNoInteractions(selectionDao, listingDao, listingService)
    }

    @Test
    fun `AC2 - lists all the agent's draft listings with the short choice label`() {
        stubSelection(null)
        doReturn(listOf(listing197, listing208, listing203))
            .whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.DRAFT)

        val reply = service.start(AGENT_ID, CAPS)

        assertEquals(
            ChatReply.one(
                ChatMessage(
                    "Capturer la position d'un bien\n\nChoisissez le bien parmi tous vos biens en brouillon :",
                    listOf(
                        ChatButton(PHONE_CHOICE, action = OnboardingActions.positionListing(10L)),
                        ChatButton(PHONE_CHOICE_2, action = OnboardingActions.positionListing(11L)),
                        ChatButton(HOUSE_CHOICE, action = OnboardingActions.positionListing(12L)),
                        ChatButton("Annuler", action = OnboardingActions.POSITION_CANCEL),
                    ),
                ),
            ),
            reply,
        )
        verify(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.DRAFT)
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingService)
    }

    @Test
    fun `AC4 - the chooser omits a missing owner first name price or neighbourhood from the short choice label`() {
        stubSelection(null)
        doReturn(customer("", "Nkoulou")).whenever(customerService).findByIdOrNull(603L)
        val withoutFirstName = listing203.copy(
            id = 13L,
            mandate = MandateEntity(id = 203L, customerId = 603L, mandateType = MandateType.LISTING),
        )
        val withoutPrice = listing203.copy(
            id = 14L,
            mandate = MandateEntity(id = 204L, customerId = 503L, mandateType = MandateType.LISTING),
            price = -1L,
        )
        val withoutNeighbourhood = listing203.copy(
            id = 15L,
            mandate = MandateEntity(id = 205L, customerId = 503L, mandateType = MandateType.LISTING),
            neighborhoodId = null,
        )
        doReturn(listOf(withoutFirstName, withoutPrice, withoutNeighbourhood))
            .whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.DRAFT)

        val reply = service.start(AGENT_ID, CAPS)

        assertEquals(
            listOf(
                ChatButton("🔑 n° 203 · 150K · Bastos", action = OnboardingActions.positionListing(13L)),
                ChatButton("🔑 n° 204 · Étienne · Bastos", action = OnboardingActions.positionListing(14L)),
                ChatButton("🔑 n° 205 · 150K · Étienne", action = OnboardingActions.positionListing(15L)),
                ChatButton("Annuler", action = OnboardingActions.POSITION_CANCEL),
            ),
            reply.messages.single().buttons,
        )
    }

    @Test
    fun `AC6 - the pin request replacement notice and confirmation keep the full identity and position status`() {
        stubSelection(null)
        stubListingFind(listing203)
        doAnswer { it.getArgument<PositionSelectionEntity>(0) }.whenever(selectionDao).save(any())

        val request = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.positionListing(10L), CAPS))
        assertTrue(request.messages.single().text.contains("$PHONE_IDENTITY (position non enregistrée)."))

        stubListingFind(listing197)
        val replace = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.positionListing(12L), CAPS))
        assertTrue(replace.messages.single().text.contains("$HOUSE_IDENTITY (position enregistrée)."))
        assertTrue(replace.messages.single().text.endsWith(OnboardingCopy.POSITION_REPLACE_REQUEST))

        val active = selection(listingId = 10L)
        stubSelection(active)
        stubListingFind(listing203)
        doReturn(listing203.copy(latitude = LAT, longitude = LONG))
            .whenever(listingService).updatePositionForAgent(10L, AGENT_ID, LAT, LONG)
        val saved = assertNotNull(service.onPin(AGENT_ID, LAT, LONG, CAPS))
        assertEquals("Position du bien enregistrée pour $PHONE_IDENTITY.", saved.messages.single().text)
    }

    @Test
    fun `AC7 - the chooser keeps the ascending listing order Annuler listing callbacks and cancel unchanged`() {
        stubSelection(null)
        doReturn(listOf(listing197, listing208, listing203))
            .whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.DRAFT)

        val chooser = service.start(AGENT_ID, CAPS).messages.single()

        assertEquals(
            listOf(
                ChatButton(PHONE_CHOICE, action = OnboardingActions.positionListing(10L)),
                ChatButton(PHONE_CHOICE_2, action = OnboardingActions.positionListing(11L)),
                ChatButton(HOUSE_CHOICE, action = OnboardingActions.positionListing(12L)),
                ChatButton("Annuler", action = OnboardingActions.POSITION_CANCEL),
            ),
            chooser.buttons,
        )
        stubSelection(selection())
        assertEquals(cancelledReply(), service.onAction(AGENT_ID, OnboardingActions.POSITION_CANCEL, CAPS))
        verify(selectionDao).delete(any())
    }

    @Test
    fun `AC5 - a sole draft is offered directly and no draft listing returns the Partner Central fallback`() {
        stubSelection(null)
        doReturn(listOf(listing203)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.DRAFT)

        val sole = service.start(AGENT_ID, CAPS)
        assertEquals(
            ChatReply.one(
                ChatMessage(
                    "Capturer la position d'un bien\n\nChoisissez le bien :\n\n" +
                        "Un seul bien en brouillon — $PHONE_IDENTITY (position non enregistrée).",
                    listOf(
                        ChatButton(PHONE_CHOICE, action = OnboardingActions.positionListing(10L)),
                        ChatButton("Annuler", action = OnboardingActions.POSITION_CANCEL),
                    ),
                ),
            ),
            sole,
        )
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingService)

        doReturn(emptyList<ListingEntity>()).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.DRAFT)
        assertEquals(
            ChatReply.one(
                ChatMessage(
                    OnboardingCopy.POSITION_EMPTY,
                    listOf(ChatButton(OnboardingCopy.OUVRIR_PARTNER_CENTRAL, url = "https://npc.example/listing/position")),
                ),
            ),
            service.start(AGENT_ID, CAPS),
        )
        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantService).findById(TENANT_ID)
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.POSITION_EMPTY)),
            service.start(AGENT_ID, CAPS),
        )
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingService)
    }

    @Test
    fun `AC4 - selecting a listing saves the pending selection and asks for the pin or replacement`() {
        stubSelection(null)
        stubListingFind(listing203)
        doAnswer { it.getArgument<PositionSelectionEntity>(0) }.whenever(selectionDao).save(any())

        val reply = service.onAction(AGENT_ID, OnboardingActions.positionListing(10L), CAPS)

        assertEquals(
            ChatReply.one(
                ChatMessage(
                    "Envoyer la position du bien\n\n" +
                        "$PHONE_IDENTITY (position non enregistrée).\n\n" +
                        "Envoyez la position du bien : pièce jointe › Position.",
                    listOf(ChatButton("Annuler", action = OnboardingActions.POSITION_CANCEL)),
                ),
            ),
            reply,
        )
        val captor = argumentCaptor<PositionSelectionEntity>()
        verify(selectionDao).save(captor.capture())
        assertEquals(AGENT_ID, captor.firstValue.agentId)
        assertEquals(10L, captor.firstValue.listingId)
        assertEquals(Date(NOW), captor.firstValue.createdAt)
        assertEquals(Date(NOW), captor.firstValue.modifiedAt)
        verifyNoInteractions(listingService)

        stubListingFind(listing197)
        val positioned = service.onAction(AGENT_ID, OnboardingActions.positionListing(12L), CAPS)
        assertEquals(
            ChatReply.one(
                ChatMessage(
                    "Envoyer la position du bien\n\n" +
                        "$HOUSE_IDENTITY (position enregistrée).\n\n" +
                        "Envoyez la nouvelle position du bien : elle remplacera la position enregistrée.",
                    listOf(ChatButton("Annuler", action = OnboardingActions.POSITION_CANCEL)),
                ),
            ),
            positioned,
        )

        // Reselecting another listing replaces the active selection and preserves createdAt
        val existing = selection(listingId = 10L, createdAt = Date(NOW - 5 * HOUR_MS), modifiedAt = Date(NOW - HOUR_MS))
        stubSelection(existing)
        stubListingFind(listing197)
        clearInvocations(selectionDao)
        doAnswer { it.getArgument<PositionSelectionEntity>(0) }.whenever(selectionDao).save(any())

        val replaced = service.onAction(AGENT_ID, OnboardingActions.positionListing(12L), CAPS)

        assertEquals(
            ChatReply.one(
                ChatMessage(
                    "Envoyer la position du bien\n\n" +
                        "$HOUSE_IDENTITY (position enregistrée).\n\n" +
                        "Envoyez la nouvelle position du bien : elle remplacera la position enregistrée.",
                    listOf(ChatButton("Annuler", action = OnboardingActions.POSITION_CANCEL)),
                ),
            ),
            replaced,
        )
        val replacedCaptor = argumentCaptor<PositionSelectionEntity>()
        verify(selectionDao).save(replacedCaptor.capture())
        assertEquals(existing.copy(listingId = 12L, modifiedAt = Date(NOW)), replacedCaptor.firstValue)
    }

    @Test
    fun `AC4 - a forged, foreign or non-draft listing choice selects nothing`() {
        stubSelection(null)
        doReturn(Optional.empty<ListingEntity>()).whenever(listingDao).findById(10L)
        assertNull(service.onAction(AGENT_ID, OnboardingActions.positionListing(10L), CAPS))

        doReturn(Optional.of(listing203.copy(agent = AgentEntity(id = 30L)))).whenever(listingDao).findById(10L)
        assertNull(service.onAction(AGENT_ID, OnboardingActions.positionListing(10L), CAPS))

        doReturn(Optional.of(listing203.copy(status = ListingStatus.PUBLISHED))).whenever(listingDao).findById(10L)
        assertNull(service.onAction(AGENT_ID, OnboardingActions.positionListing(10L), CAPS))

        doReturn(Optional.empty<ListingEntity>()).whenever(listingDao).findById(-1L)
        assertNull(service.onAction(AGENT_ID, OnboardingActions.positionListing(-1L), CAPS))
        assertNull(service.onAction(AGENT_ID, "position-listing:not-a-number", CAPS))
        assertNull(service.onAction(AGENT_ID, "something-else", CAPS))
        verify(selectionDao, never()).save(any())
        verify(selectionDao, never()).delete(any())
        verifyNoInteractions(listingService)

        // A forged choice with an active selection changes nothing either
        val active = selection(listingId = 10L)
        stubSelection(active)
        doReturn(Optional.of(listing203.copy(agent = AgentEntity(id = 30L)))).whenever(listingDao).findById(10L)
        clearInvocations(selectionDao)
        assertNull(service.onAction(AGENT_ID, OnboardingActions.positionListing(10L), CAPS))
        verify(selectionDao, never()).save(any())
        verify(selectionDao, never()).delete(any())
    }

    @Test
    fun `AC5 - a pin saves the position of the selected draft listing, clears the selection and confirms saved or replaced`() {
        val active = selection(listingId = 10L)
        stubSelection(active)
        stubListingFind(listing203)
        val updated = listing203.copy(latitude = LAT, longitude = LONG)
        doReturn(updated).whenever(listingService).updatePositionForAgent(10L, AGENT_ID, LAT, LONG)

        val saved = service.onPin(AGENT_ID, LAT, LONG, CAPS)

        assertEquals(
            ChatReply.one(ChatMessage("Position du bien enregistrée pour $PHONE_IDENTITY.")),
            saved,
        )
        verify(listingService).updatePositionForAgent(10L, AGENT_ID, LAT, LONG)
        verify(selectionDao).delete(active)
        verify(selectionDao, never()).save(any())
        verify(listingDao, never()).save(any())

        // A second pin for the same listing replaces its position and says so
        val second = selection(listingId = 10L, id = 8L)
        stubSelection(second)
        stubListingFind(updated)
        doReturn(updated.copy(latitude = OUTSIDE_LAT, longitude = OUTSIDE_LONG))
            .whenever(listingService).updatePositionForAgent(10L, AGENT_ID, OUTSIDE_LAT, OUTSIDE_LONG)
        val replaced = service.onPin(AGENT_ID, OUTSIDE_LAT, OUTSIDE_LONG, CAPS)
        assertEquals(
            ChatReply.one(ChatMessage("Position du bien remplacée pour $PHONE_IDENTITY.")),
            replaced,
        )
        verify(listingService).updatePositionForAgent(10L, AGENT_ID, OUTSIDE_LAT, OUTSIDE_LONG)
        verify(selectionDao).delete(second)
    }

    @Test
    fun `AC6 - an outside-neighbourhood pin is stored as sent with the verification notice and an inside pin has none`() {
        val active = selection(listingId = 10L)
        stubSelection(active)
        stubListingFind(listing203)
        doReturn(true).whenever(geoLocalization)
            .isOutsideNeighborhood(10L, BASTOS_ID, OUTSIDE_LAT, OUTSIDE_LONG)
        doReturn(listing203.copy(latitude = OUTSIDE_LAT, longitude = OUTSIDE_LONG))
            .whenever(listingService).updatePositionForAgent(10L, AGENT_ID, OUTSIDE_LAT, OUTSIDE_LONG)

        val outside = service.onPin(AGENT_ID, OUTSIDE_LAT, OUTSIDE_LONG, CAPS)

        assertEquals(
            ChatReply.one(
                ChatMessage(
                    "Position du bien enregistrée pour $PHONE_IDENTITY.\n\n${OnboardingCopy.POSITION_OUTSIDE}",
                ),
            ),
            outside,
        )
        verify(listingService).updatePositionForAgent(10L, AGENT_ID, OUTSIDE_LAT, OUTSIDE_LONG)
        verify(selectionDao).delete(active)

        val second = selection(listingId = 10L)
        stubSelection(second)
        stubListingFind(listing203)
        doReturn(false).whenever(geoLocalization)
            .isOutsideNeighborhood(10L, BASTOS_ID, LAT, LONG)
        doReturn(listing203.copy(latitude = LAT, longitude = LONG))
            .whenever(listingService).updatePositionForAgent(10L, AGENT_ID, LAT, LONG)

        val inside = service.onPin(AGENT_ID, LAT, LONG, CAPS)

        assertEquals(
            ChatReply.one(ChatMessage("Position du bien enregistrée pour $PHONE_IDENTITY.")),
            inside,
        )
        assertFalse(inside!!.messages.single().text.contains(OnboardingCopy.POSITION_OUTSIDE))
    }

    @Test
    fun `AC7 - an unsolicited pin attaches to nothing and returns the guidance and chooser button`() {
        stubSelection(null)

        val reply = service.onPin(AGENT_ID, LAT, LONG, CAPS)

        assertEquals(unsolicitedReply(), reply)
        verifyNoInteractions(listingDao, listingService, geoLocalization)
        verify(selectionDao, never()).save(any())
        verify(selectionDao, never()).delete(any())
    }

    @Test
    fun `AC7 - a save failure keeps the selection retryable and a second pin saves once`() {
        val active = selection(listingId = 10L)
        stubSelection(active)
        stubListingFind(listing203)
        doThrow(RuntimeException("db down"))
            .whenever(listingService).updatePositionForAgent(10L, AGENT_ID, LAT, LONG)
        val logger = LoggerFactory.getLogger(PositionCaptureService::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)

        val failed = service.onPin(AGENT_ID, LAT, LONG, CAPS)

        assertEquals(
            ChatReply.one(
                ChatMessage(
                    OnboardingCopy.POSITION_SAVE_FAILED,
                    listOf(ChatButton("Annuler", action = OnboardingActions.POSITION_CANCEL)),
                ),
            ),
            failed,
        )
        val captor = argumentCaptor<PositionSelectionEntity>()
        verify(selectionDao).save(captor.capture())
        assertEquals(active.copy(modifiedAt = Date(NOW)), captor.firstValue)
        assertTrue(
            appender.list.none { event ->
                val message = event.formattedMessage
                listOf(LAT.toString(), LONG.toString(), "Étienne", "Nkoulou", "Bastos", PHONE_IDENTITY)
                    .any { message.contains(it) }
            },
            "logs must never carry coordinates, owner or label: ${appender.list.map { it.formattedMessage }}",
        )

        // The selection survived the failure; retrying the pin saves it once
        val touched = captor.firstValue
        stubSelection(touched)
        stubListingFind(listing203)
        doReturn(listing203.copy(latitude = LAT, longitude = LONG))
            .whenever(listingService).updatePositionForAgent(10L, AGENT_ID, LAT, LONG)
        val retried = service.onPin(AGENT_ID, LAT, LONG, CAPS)
        logger.detachAppender(appender)

        assertEquals(
            ChatReply.one(ChatMessage("Position du bien enregistrée pour $PHONE_IDENTITY.")),
            retried,
        )
        verify(listingService, times(2)).updatePositionForAgent(10L, AGENT_ID, LAT, LONG)
        verify(selectionDao).delete(touched)
    }

    @Test
    fun `AC8 - cancel discards an active selection without touching the listing and returns the cancelled copy`() {
        val active = selection(listingId = 10L)
        stubSelection(active)

        val reply = service.onAction(AGENT_ID, OnboardingActions.POSITION_CANCEL, CAPS)

        assertEquals(cancelledReply(), reply)
        verify(selectionDao).delete(active)
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingDao, listingService)

        // The button still answers when no selection is left
        stubSelection(null)
        assertEquals(cancelledReply(), service.onAction(AGENT_ID, OnboardingActions.POSITION_CANCEL, CAPS))
        verify(selectionDao, never()).save(any())
    }

    @Test
    fun `AC8 - starting the chooser with an active selection refreshes its modifiedAt without creating another`() {
        val active = selection(listingId = 10L, modifiedAt = Date(NOW - HOUR_MS))
        stubSelection(active)
        doAnswer { it.getArgument<PositionSelectionEntity>(0) }.whenever(selectionDao).save(any())
        doReturn(listOf(listing203)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.DRAFT)

        val reply = service.onAction(AGENT_ID, OnboardingActions.POSITION, CAPS)

        assertEquals(
            ChatReply.one(
                ChatMessage(
                    "Capturer la position d'un bien\n\nChoisissez le bien :\n\n" +
                        "Un seul bien en brouillon — $PHONE_IDENTITY (position non enregistrée).",
                    listOf(
                        ChatButton(PHONE_CHOICE, action = OnboardingActions.positionListing(10L)),
                        ChatButton("Annuler", action = OnboardingActions.POSITION_CANCEL),
                    ),
                ),
            ),
            reply,
        )
        val captor = argumentCaptor<PositionSelectionEntity>()
        verify(selectionDao).save(captor.capture())
        assertEquals(active.copy(modifiedAt = Date(NOW)), captor.firstValue)
        verify(selectionDao, never()).delete(any())
        verifyNoInteractions(listingService)
    }

    @Test
    fun `AC8 - cancel with no selection returns no message`() {
        stubSelection(null)

        assertNull(service.cancelCommand(AGENT_ID))

        verify(selectionDao, never()).save(any())
        verify(selectionDao, never()).delete(any())
        verifyNoInteractions(listingDao, listingService)
    }

    @Test
    fun `AC8 - an expired selection is discarded with the expired copy on pin, action, start and cancel`() {
        val expiredAt = Date(NOW - TTL_HOURS * HOUR_MS - 1)
        val expired = selection(listingId = 10L, modifiedAt = expiredAt)
        stubSelection(expired)

        assertEquals(expiredReply(), service.onPin(AGENT_ID, LAT, LONG, CAPS))
        assertEquals(expiredReply(), service.onAction(AGENT_ID, OnboardingActions.POSITION_CANCEL, CAPS))
        assertEquals(expiredReply(), service.onAction(AGENT_ID, OnboardingActions.positionListing(10L), CAPS))
        assertEquals(expiredReply(), service.start(AGENT_ID, CAPS))
        assertEquals(expiredReply(), service.cancelCommand(AGENT_ID))

        verify(selectionDao, times(5)).delete(expired)
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingDao, listingService, geoLocalization)
    }

    @Test
    fun `AC8 - a selection inside the configured window stays active and saves normally`() {
        val cutoff = NOW - TTL_HOURS * HOUR_MS
        val atCutoff = selection(listingId = 10L, modifiedAt = Date(cutoff))
        stubSelection(atCutoff)
        stubListingFind(listing203)
        doReturn(listing203.copy(latitude = LAT, longitude = LONG))
            .whenever(listingService).updatePositionForAgent(10L, AGENT_ID, LAT, LONG)

        val reply = service.onPin(AGENT_ID, LAT, LONG, CAPS)

        assertEquals(
            ChatReply.one(ChatMessage("Position du bien enregistrée pour $PHONE_IDENTITY.")),
            reply,
        )
        verify(selectionDao).delete(atCutoff)
    }

    @Test
    fun `AC8 - expiry uses the configured system-wide window and the same boundary for every tenant`() {
        val service24 = PositionCaptureService(
            selectionDao,
            listingDao,
            listingService,
            agentService,
            tenantService,
            DraftListingIdentity(locationService, customerService),
            geoLocalization,
            OnboardingDraftPolicy(24),
            clock,
        )

        // Tenant 2: same window, a selection 24h + 1ms old is expired and at exactly 24h it is active
        TenantContext.set(OTHER_TENANT_ID)
        val expiredAt = Date(NOW - 24 * HOUR_MS - 1)
        val expired = selection(listingId = 900L, modifiedAt = expiredAt, id = 9L, agentId = OTHER_AGENT_ID)
        doReturn(expired).whenever(selectionDao).findByAgentId(OTHER_AGENT_ID)
        assertEquals(expiredReply(), service24.onPin(OTHER_AGENT_ID, LAT, LONG, CAPS))
        verify(selectionDao).delete(expired)

        val active = selection(listingId = 900L, modifiedAt = Date(NOW - 24 * HOUR_MS), id = 10L, agentId = OTHER_AGENT_ID)
        doReturn(active).whenever(selectionDao).findByAgentId(OTHER_AGENT_ID)
        assertEquals(cancelledReply(), service24.cancelCommand(OTHER_AGENT_ID))
        verify(selectionDao).delete(active)
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingService)
    }

    @Test
    fun `AC9 - a pin-less channel returns the unsupported explanation and optional Partner Central button and writes nothing`() {
        stubSelection(null)
        val unsupportedWithLink = ChatReply.one(
            ChatMessage(
                OnboardingCopy.POSITION_UNSUPPORTED,
                listOf(ChatButton(OnboardingCopy.OUVRIR_PARTNER_CENTRAL, url = "https://npc.example/listing/position")),
            ),
        )
        assertEquals(unsupportedWithLink, service.start(AGENT_ID, PIN_LESS))

        val active = selection(listingId = 10L)
        stubSelection(active)
        assertEquals(unsupportedWithLink, service.onPin(AGENT_ID, LAT, LONG, PIN_LESS))
        verify(selectionDao, never()).save(any())
        verify(selectionDao, never()).delete(any())
        verifyNoInteractions(listingDao, listingService, geoLocalization)

        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantService).findById(TENANT_ID)
        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.POSITION_UNSUPPORTED)),
            service.start(AGENT_ID, PIN_LESS),
        )
    }

    @Test
    fun `AC4 - a pin on a draft whose mandate ended clears the selection and replies with the mandate-ended copy`() {
        val active = selection(listingId = 10L)
        stubSelection(active)
        stubListingFind(
            listing203.copy(
                mandate = MandateEntity(
                    id = 203L,
                    customerId = 503L,
                    status = MandateStatus.CANCELLED,
                    mandateType = MandateType.LISTING,
                ),
            ),
        )

        val reply = service.onPin(AGENT_ID, LAT, LONG, CAPS)

        assertEquals(
            ChatReply.one(
                ChatMessage(
                    "Le mandat du bien $PHONE_IDENTITY est terminé. La position n'a pas été enregistrée. " +
                        "Envoyez /position pour choisir un autre bien.",
                    listOf(ChatButton(OnboardingCopy.CAPTURER_POSITION, action = OnboardingActions.POSITION)),
                ),
            ),
            reply,
        )
        verify(selectionDao).delete(active)
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingService, geoLocalization)
    }

    @Test
    fun `AC12 - a selected listing that left draft is not written and the selection clears with the expired copy`() {
        val active = selection(listingId = 10L)
        stubSelection(active)

        doReturn(Optional.empty<ListingEntity>()).whenever(listingDao).findById(10L)
        assertEquals(expiredReply(), service.onPin(AGENT_ID, LAT, LONG, CAPS))

        doReturn(Optional.of(listing203.copy(agent = AgentEntity(id = 30L)))).whenever(listingDao).findById(10L)
        assertEquals(expiredReply(), service.onPin(AGENT_ID, LAT, LONG, CAPS))

        doReturn(Optional.of(listing203.copy(status = ListingStatus.PUBLISHED))).whenever(listingDao).findById(10L)
        assertEquals(expiredReply(), service.onPin(AGENT_ID, LAT, LONG, CAPS))

        // The listing stopped being DRAFT in the race inside updatePositionForAgent
        doReturn(Optional.of(listing203)).whenever(listingDao).findById(10L)
        doReturn(null).whenever(listingService).updatePositionForAgent(10L, AGENT_ID, LAT, LONG)
        assertEquals(expiredReply(), service.onPin(AGENT_ID, LAT, LONG, CAPS))

        verify(selectionDao, times(4)).delete(active)
        verify(selectionDao, never()).save(any())
    }

    @Test
    fun `AC12 - selections are read and written only for the calling agent's tenant`() {
        TenantContext.set(OTHER_TENANT_ID)
        doReturn(null).whenever(selectionDao).findByAgentId(OTHER_AGENT_ID)
        doReturn(emptyList<ListingEntity>())
            .whenever(listingDao).findByAgentIdAndStatus(OTHER_AGENT_ID, ListingStatus.DRAFT)

        val reply = service.start(OTHER_AGENT_ID, CAPS)

        assertEquals(
            ChatReply.one(ChatMessage(OnboardingCopy.POSITION_EMPTY)),
            reply,
        )
        verify(tenantService).findById(OTHER_TENANT_ID)
        verify(tenantService, never()).findById(TENANT_ID)
        verify(selectionDao).findByAgentId(OTHER_AGENT_ID)
        verify(selectionDao, never()).findByAgentId(AGENT_ID)
        verify(listingDao).findByAgentIdAndStatus(OTHER_AGENT_ID, ListingStatus.DRAFT)
        verify(listingDao, never()).findByAgentIdAndStatus(AGENT_ID, ListingStatus.DRAFT)

        assertEquals(unsolicitedReply(), service.onPin(OTHER_AGENT_ID, LAT, LONG, CAPS))
        verifyNoInteractions(listingService)
    }

    @Test
    fun `AC5 - position capture replies carry no bold emphasis or answer line`() {
        stubSelection(null)
        doReturn(listOf(listing203)).whenever(listingDao).findByAgentIdAndStatus(AGENT_ID, ListingStatus.DRAFT)
        stubListingFind(listing203)
        doAnswer { it.getArgument<PositionSelectionEntity>(0) }.whenever(selectionDao).save(any())

        val start = service.start(AGENT_ID, CAPS)
        val chooser = start.messages.single()
        assertTrue(chooser.emphasis.isEmpty())
        assertNull(start.answerLine)

        val selected = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.positionListing(10L), CAPS))
        assertTrue(selected.messages.single().emphasis.isEmpty())
        assertNull(selected.answerLine)
    }

    @Test
    fun `AC10 - doneCommand with a pending capture keeps it and returns the position guidance`() {
        val active = selection()
        stubSelection(active)

        val reply = service.doneCommand(AGENT_ID)

        assertEquals(OnboardingCopy.positionNothingToFinish(), reply)
        verify(selectionDao, never()).delete(any())
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingDao, listingService)
    }

    @Test
    fun `AC10 - doneCommand without a pending capture returns null`() {
        stubSelection(null)

        assertNull(service.doneCommand(AGENT_ID))
        verify(selectionDao, never()).delete(any())
        verifyNoInteractions(listingDao, listingService)
    }
}
