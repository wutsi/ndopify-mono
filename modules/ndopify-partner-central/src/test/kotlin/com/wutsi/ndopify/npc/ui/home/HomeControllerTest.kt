package com.wutsi.ndopify.npc.ui.home

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.customer.dto.CustomerSummary
import com.wutsi.ndopify.listing.dto.ListingStats
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.AssignmentSummary
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStats
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateSummary
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.client.ndopify.NdAssignmentClient
import com.wutsi.ndopify.npc.client.ndopify.NdCustomerClient
import com.wutsi.ndopify.npc.client.ndopify.NdKycClient
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.client.ndopify.NdOfferClient
import com.wutsi.ndopify.npc.client.ndopify.NdVisitClient
import com.wutsi.ndopify.npc.service.TenantFixtures
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.home.AssignmentViewsTest.Companion.ASSIGNMENT
import com.wutsi.ndopify.npc.ui.home.AssignmentViewsTest.Companion.MANDATE
import com.wutsi.ndopify.npc.ui.layout.HttpClientErrorHandler
import com.wutsi.ndopify.npc.ui.listing.ListingVisitView
import com.wutsi.ndopify.npc.ui.mandate.MandateCardView
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.mandate.MandateSummariesTest
import com.wutsi.ndopify.npc.ui.offer.HomeOffersView
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.npc.ui.visit.VisitCardsView
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures
import com.wutsi.ndopify.npc.ui.visit.VisitRules
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import com.wutsi.ndopify.party.dto.KycCase
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.dto.Party
import com.wutsi.ndopify.visit.dto.CoBrokerageVisitSummary
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitSummary
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.web.core.client.Parallel
import com.wutsi.ndopify.web.core.service.TenantContext
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.ui.ExtendedModelMap
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import java.time.Clock
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeControllerTest {
    private val currentAgent = mock<CurrentAgent>()
    private val kycClient = mock<NdKycClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private val assignmentClient = mock<NdAssignmentClient>()
    private val mandateClient = mock<NdMandateClient>()
    private val listingClient = mock<NdListingClient>()
    private val visitClient = mock<NdVisitClient>()
    private val customerClient = mock<NdCustomerClient>()
    private val agentClient = mock<NdAgentClient>()
    private val offerClient = mock<NdOfferClient>()
    private val clock = mock<Clock>()
    private val parallel = Parallel()
    private lateinit var mvc: MockMvc
    private lateinit var controller: HomeController

    @BeforeEach
    fun setUp() {
        ProfileFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(AssignmentViewsTest.NOW).whenever(clock).millis()
        doReturn(emptyList<AssignmentSummary>()).whenever(assignmentClient).pending(any())
        doReturn(emptyList<MandateSummary>()).whenever(mandateClient).active(any())
        doReturn(emptyList<MandateSummary>()).whenever(mandateClient).ended(any(), any())
        doReturn(emptyList<VisitSummary>()).whenever(visitClient).search(any(), any(), any(), anyOrNull(), anyOrNull())
        doReturn(emptyList<CustomerSummary>()).whenever(customerClient).search(any())
        doReturn(SearchAgentOffersResponse()).whenever(offerClient).home(any())

        controller = buildController()
        mvc = buildMvc(controller)
    }

    private fun buildController(endedDays: Long = 7L): HomeController = HomeController(
        currentAgent,
        kycClient,
        assignmentClient,
        mandateClient,
        listingClient,
        visitClient,
        customerClient,
        agentClient,
        offerClient,
        locationClient,
        tenantContext,
        clock,
        parallel,
        endedDays,
    )

    private fun buildMvc(controller: HomeController): MockMvc = MockMvcBuilders.standaloneSetup(controller)
        .setControllerAdvice(HttpClientErrorHandler(mock()))
        .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
        .build()

    @AfterEach
    fun closeParallel() = parallel.close()

    private fun model(result: MvcResult) = result.modelAndView!!.model

    @Test
    fun show() {
        val result = mvc.perform(get("/")).andReturn()

        assertEquals("index", result.modelAndView?.viewName)
        assertEquals("SN", model(result)["initials"])
        assertEquals(AGENT.id, model(result)["userAgentId"])
        assertEquals("Serge Ngono", model(result)["userName"])
        assertEquals("serge@gmail.com", model(result)["userEmail"])
        assertEquals("https://cdn.ndopify.com/party/100/photo/a.jpg", model(result)["userPhotoUrl"])
        assertEquals(false, model(result)["photoMissing"])
        assertEquals(false, model(result)["biographyMissing"])
        assertEquals(false, model(result)["telegramConnected"])
        assertNull(model(result)["kyc"])
        verify(kycClient, never()).current(any())
    }

    @Test
    fun `telegram connected`() {
        doReturn(AGENT.copy(telegramConnected = true)).whenever(currentAgent).get()

        val result = mvc.perform(get("/")).andReturn()

        assertEquals(true, model(result)["telegramConnected"])
    }

    @Test
    fun `incomplete profile`() {
        doReturn(AGENT.copy(party = AGENT.party.copy(photoUrl = " "), biography = "  ")).whenever(currentAgent).get()

        val result = mvc.perform(get("/")).andReturn()

        assertEquals(true, model(result)["photoMissing"])
        assertNull(model(result)["userPhotoUrl"])
        assertEquals(true, model(result)["biographyMissing"])
    }

    private fun notVerified(case: KycCase?): MvcResult {
        doReturn(AGENT.copy(party = AGENT.party.copy(kycStatus = KycStatus.PENDING_VERIFICATION))).whenever(currentAgent).get()
        doReturn(case).whenever(kycClient).current(100L)
        return mvc.perform(get("/")).andReturn()
    }

    @ParameterizedTest
    @EnumSource(value = KycStatus::class, names = ["PENDING_VERIFICATION", "CANCELLED"])
    fun `not verified - documents to send`(status: KycStatus) {
        val result = notVerified(KycCase(id = "case-1", status = status))

        assertEquals("index", result.modelAndView?.viewName)
        assertEquals(HomeController.KYC_TODO, model(result)["kyc"])
    }

    @Test
    fun `not verified - no case yet`() {
        assertEquals(HomeController.KYC_TODO, model(notVerified(null))["kyc"])
    }

    @ParameterizedTest
    @EnumSource(value = KycStatus::class, names = ["SUBMITTED", "UNDER_VERIFICATION", "REQUIRES_MANUAL_VERIFICATION"])
    fun `not verified - under review`(status: KycStatus) {
        assertEquals(HomeController.KYC_PENDING, model(notVerified(KycCase(id = "case-1", status = status)))["kyc"])
    }

    @Test
    fun `not verified - rejected`() {
        val result = notVerified(KycCase(id = "case-1", status = KycStatus.REJECTED))

        assertEquals(HomeController.KYC_REJECTED, model(result)["kyc"])
    }

    @Test
    fun `not verified - case unavailable - banner still shown`() {
        doReturn(AGENT.copy(party = AGENT.party.copy(kycStatus = KycStatus.PENDING_VERIFICATION))).whenever(currentAgent).get()
        whenever(kycClient.current(any())).thenThrow(ResourceAccessException("timeout"))

        val result = mvc.perform(get("/")).andReturn()

        assertEquals("index", result.modelAndView?.viewName)
        assertEquals(HomeController.KYC_TODO, model(result)["kyc"])
    }

    @Test
    fun `not an agent - sign out`() {
        doReturn(null).whenever(currentAgent).get()

        val result = mvc.perform(get("/")).andReturn()

        assertEquals("redirect:/login", result.modelAndView?.viewName)
    }

    // Offres (live and ended offers)

    private fun offerSummary(id: Long, status: OfferStatus, listingId: Long, buyer: String) = OfferSummary(
        id = id,
        number = "OFF-2026-0000$id",
        mandateId = 204,
        listingId = listingId,
        status = status,
        customerName = buyer,
        modifiedAt = Date(AssignmentViewsTest.NOW),
    )

    private fun listingSummary(id: Long, mandateId: Long) = ListingSummary(
        id = id,
        mandateId = mandateId,
        agentId = 30,
        propertyType = PropertyType.APARTMENT,
        cityId = ProfileFixtures.DOUALA,
        neighborhoodId = ProfileFixtures.BONAPRISO,
    )

    private fun homeOffers(): SearchAgentOffersResponse = SearchAgentOffersResponse(
        received = listOf(offerSummary(8100, OfferStatus.WITH_AGENT, 3012, "Léa Mballa")),
        sent = listOf(offerSummary(8101, OfferStatus.DRAFT, 3013, "Sandrine Eboa")),
    )

    @Test
    fun `live offers`() {
        doReturn(homeOffers()).whenever(offerClient).home(AGENT.id)
        doReturn(listOf(listingSummary(3012, 301), listingSummary(3013, 302)))
            .whenever(listingClient).searchByIds(any())

        val result = mvc.perform(get("/")).andReturn()
        val offers = model(result)["offers"] as HomeOffersView

        assertEquals("index", result.modelAndView?.viewName)
        assertEquals(2, model(result)["liveOfferCount"])
        assertEquals(listOf(8100L), offers.received.map { it.id })
        assertEquals(listOf(8101L), offers.sent.map { it.id })
        assertEquals("Léa Mballa · Appartement · Bonapriso", offers.received.single().context)
        verify(offerClient).home(AGENT.id)
        verify(listingClient).searchByIds(listOf(3012L, 3013L))
    }

    @Test
    fun `ended offers count toward the home count`() {
        val ended = offerSummary(8102, OfferStatus.OWNER_REFUSED, 3012, "Léa Mballa")
        val live = offerSummary(8101, OfferStatus.DRAFT, 3013, "Sandrine Eboa")
        doReturn(SearchAgentOffersResponse(received = listOf(ended), sent = listOf(live)))
            .whenever(offerClient).home(AGENT.id)
        doReturn(listOf(listingSummary(3012, 301), listingSummary(3013, 302)))
            .whenever(listingClient).searchByIds(any())

        val result = mvc.perform(get("/")).andReturn()
        val offers = model(result)["offers"] as HomeOffersView

        assertEquals(2, offers.count)
        assertEquals(2, model(result)["liveOfferCount"])
        assertEquals(listOf(8102L), offers.received.map { it.id })
        assertEquals(listOf(8101L), offers.sent.map { it.id })
        assertEquals("Léa Mballa · Appartement · Bonapriso", offers.received.single().context)
        verify(listingClient).searchByIds(listOf(3012L, 3013L))
    }

    @Test
    fun `no live offers`() {
        val result = mvc.perform(get("/")).andReturn()
        val offers = model(result)["offers"] as HomeOffersView

        assertTrue(offers.empty)
        assertEquals(0, model(result)["liveOfferCount"])
    }

    @Test
    fun `offers unavailable`() {
        whenever(offerClient.home(any())).thenThrow(ResourceAccessException("timeout"))

        val result = mvc.perform(get("/")).andReturn()
        val offers = model(result)["offers"] as HomeOffersView

        assertEquals("index", result.modelAndView?.viewName)
        assertTrue(offers.unavailable)
        assertEquals(0, model(result)["liveOfferCount"])
    }

    @Test
    fun `listings unavailable`() {
        doReturn(homeOffers()).whenever(offerClient).home(AGENT.id)
        whenever(listingClient.searchByIds(any())).thenThrow(ResourceAccessException("timeout"))

        val result = mvc.perform(get("/")).andReturn()
        val offers = model(result)["offers"] as HomeOffersView

        assertEquals(2, offers.count)
        assertEquals("Léa Mballa", offers.received.single().context)
        assertEquals("Sandrine Eboa", offers.sent.single().context)
    }

    @Test
    fun `not verified - the home offers are never read`() {
        val result = notVerified(null)
        val offers = model(result)["offers"]

        assertEquals(null, offers)
        assertEquals(0, model(result)["liveOfferCount"])
        verify(offerClient, never()).home(any())
    }

    // Mandats proposés

    private fun offered(vararg mandates: Mandate) {
        doReturn(mandates.map { MandateSummariesTest.summary(it) }).whenever(mandateClient).offered(AGENT.id)
    }

    @Test
    fun `assignments shown`() {
        val other = ASSIGNMENT.copy(id = 8, mandateId = 102)
        doReturn(listOf(ASSIGNMENT, other)).whenever(assignmentClient).pending(AGENT.id)
        offered(MANDATE.copy(id = 102), MANDATE)

        val result = mvc.perform(get("/")).andReturn()

        // Their mandates in one search, whatever its order
        verify(mandateClient).offered(AGENT.id)
        verify(mandateClient, never()).get(any())
        val assignments = assignments(result)
        assertEquals(listOf(7L, 8L), assignments.map { it.id })
        assertEquals("Bonapriso, Akwa", assignments[0].sector)
        assertEquals(false, model(result)["assignmentsUnavailable"])
        assertNull(model(result)["declining"])
    }

    @Test
    fun `assignments are sorted by expiry`() {
        val later = ASSIGNMENT.copy(id = 8, mandateId = 102, expiresAt = Date(AssignmentViewsTest.NOW + 52 * 60_000L))
        val sooner = ASSIGNMENT.copy(id = 9, mandateId = 103, expiresAt = Date(AssignmentViewsTest.NOW + 9 * 60_000L))
        doReturn(listOf(later, sooner)).whenever(assignmentClient).pending(AGENT.id)
        offered(MANDATE, MANDATE.copy(id = 102), MANDATE.copy(id = 103))

        val result = mvc.perform(get("/")).andReturn()

        assertEquals(listOf(9L, 8L), assignments(result).map { it.id })
    }

    @Test
    fun `triage header counts`() {
        doReturn(listOf(ASSIGNMENT.copy(expiresAt = Date(VisitFixtures.NOW + 9 * 60_000L))))
            .whenever(assignmentClient).pending(AGENT.id)
        offered(MANDATE)
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(
            listOf(
                VisitFixtures.summary(VisitFixtures.requested()),
                VisitFixtures.summary(VisitFixtures.window()),
            ),
        )

        val result = mvc.perform(get("/")).andReturn()

        assertEquals(1, model(result)["offerCount"])
        assertEquals(1, model(result)["urgentOfferCount"])
        assertEquals(1, model(result)["requestedCount"])
        assertEquals(1, model(result)["todayCount"])
        assertEquals("/#visits-title", model(result)["todayHref"])
        assertEquals("jeudi 5 novembre", model(result)["todayLabel"])
    }

    @Test
    fun `no assignment`() {
        val result = mvc.perform(get("/")).andReturn()

        assertEquals(emptyList(), assignments(result))
        verify(mandateClient, never()).offered(any())
    }

    @Test
    fun `expired assignment left out`() {
        doReturn(listOf(ASSIGNMENT.copy(expiresAt = Date(AssignmentViewsTest.NOW - 1))))
            .whenever(assignmentClient).pending(AGENT.id)

        val result = mvc.perform(get("/")).andReturn()

        assertEquals(emptyList(), assignments(result))
        verify(mandateClient, never()).offered(any())
    }

    @Test
    fun `mandate not returned - the other assignments still show`() {
        doReturn(listOf(ASSIGNMENT, ASSIGNMENT.copy(id = 8, mandateId = 102)))
            .whenever(assignmentClient).pending(AGENT.id)
        offered(MANDATE.copy(id = 102))

        val result = mvc.perform(get("/")).andReturn()

        assertEquals(listOf(8L), assignments(result).map { it.id })
    }

    @Test
    fun `assignments unavailable - page still shown`() {
        doThrow(ResourceAccessException("timeout")).whenever(assignmentClient).pending(any())

        val result = mvc.perform(get("/")).andReturn()

        assertEquals("index", result.modelAndView?.viewName)
        assertEquals(emptyList(), assignments(result))
        assertEquals(true, model(result)["assignmentsUnavailable"])
    }

    @Test
    fun `pending assignments' mandates unavailable - page still shown`() {
        doReturn(listOf(ASSIGNMENT)).whenever(assignmentClient).pending(AGENT.id)
        doThrow(ResourceAccessException("timeout")).whenever(mandateClient).offered(any())

        val result = mvc.perform(get("/")).andReturn()

        assertEquals("index", result.modelAndView?.viewName)
        assertEquals(emptyList(), assignments(result))
        assertEquals(true, model(result)["assignmentsUnavailable"])
    }

    @Test
    fun `location names unavailable - assignments still shown`() {
        doReturn(listOf(ASSIGNMENT)).whenever(assignmentClient).pending(AGENT.id)
        offered(MANDATE)
        whenever(locationClient.locations(any())).thenThrow(ResourceAccessException("timeout"))

        val result = mvc.perform(get("/")).andReturn()

        assertNull(assignments(result).single().sector)
    }

    @Test
    fun `not verified - no assignments section`() {
        doReturn(AGENT.copy(party = AGENT.party.copy(kycStatus = KycStatus.PENDING_VERIFICATION))).whenever(currentAgent).get()

        val result = mvc.perform(get("/")).andReturn()

        assertNull(model(result)["assignments"])
        verify(assignmentClient, never()).pending(any())
    }

    @Test
    fun `decline confirmation`() {
        doReturn(listOf(ASSIGNMENT)).whenever(assignmentClient).pending(AGENT.id)
        offered(MANDATE)

        val result = mvc.perform(get("/").param("decline", "7")).andReturn()

        assertEquals(7L, model(result)["declining"])
    }

    @Test
    fun `decline confirmation - unknown assignment ignored`() {
        doReturn(listOf(ASSIGNMENT)).whenever(assignmentClient).pending(AGENT.id)
        offered(MANDATE)

        val result = mvc.perform(get("/").param("decline", "999")).andReturn()

        assertNull(model(result)["declining"])
    }

    @Test
    fun `decline confirmation - malformed id ignored`() {
        doReturn(listOf(ASSIGNMENT)).whenever(assignmentClient).pending(AGENT.id)
        offered(MANDATE)

        val result = mvc.perform(get("/").param("decline", "abc")).andReturn()

        assertEquals(200, result.response.status)
        assertEquals("index", result.modelAndView?.viewName)
        assertNull(model(result)["declining"])
    }

    // Mes mandats

    private val assigned = MandateCardsTest.MANDATE
    private val pending = assigned.copy(id = 202, status = MandateStatus.PENDING_APPROVAL, contractId = "c-202")
    private val approved = assigned.copy(id = 203, status = MandateStatus.APPROVED, contractId = "c-203")
    private val underOffer = assigned.copy(id = 204, status = MandateStatus.UNDER_OFFER, contractId = "c-204")

    private fun active(vararg mandates: Mandate) {
        doReturn(mandates.map { MandateSummariesTest.summary(it) }).whenever(mandateClient).active(AGENT.id)
    }

    @Test
    fun `mandates shown`() {
        active(approved, assigned, pending)

        val result = mvc.perform(get("/")).andReturn()

        // The mandates aren't loaded one by one
        verify(mandateClient, never()).get(any())
        val mandates = mandates(result)
        assertEquals(listOf(201L, 202L, 203L), mandates.map { it.id })
        assertEquals("Secteurs" to "Bonapriso, Akwa", mandates[1].facts[0])
        assertEquals(false, model(result)["mandatesUnavailable"])
    }

    @Test
    fun `mandates - under offer listed`() {
        active(approved, underOffer)

        val result = mvc.perform(get("/")).andReturn()

        val card = mandates(result).first { it.id == 204L }
        assertEquals(MandateRules.Tag("Sous offre", "success"), card.tag)
    }

    @Test
    fun `mandates - under offer after approved`() {
        active(underOffer, approved)

        val result = mvc.perform(get("/")).andReturn()

        assertEquals(listOf(203L, 204L), mandates(result).map { it.id })
    }

    @Test
    fun `mandates - five cards, the rest folded`() {
        active(*(201L..207L).map { assigned.copy(id = it) }.toTypedArray())

        val result = mvc.perform(get("/")).andReturn()

        // All assigned with the same creation date: newest id first.
        assertEquals(listOf(207L, 206L, 205L, 204L, 203L), mandates(result).map { it.id })
        assertEquals(listOf(202L, 201L), foldedMandates(result).map { it.id })
    }

    @Test
    fun `mandate card titled with the client name`() {
        active(assigned)
        doReturn(listOf(CustomerSummary(id = 555, party = Party(firstName = "Sandrine", lastName = "Eboa"))))
            .whenever(customerClient).search(listOf(555L))

        val result = mvc.perform(get("/")).andReturn()

        assertEquals("Sandrine Eboa", mandates(result).single().clientName)
    }

    @Test
    fun `mandate stats - one call for the approved searches`() {
        active(approved, landlord, assigned.copy(id = 204, status = MandateStatus.APPROVED))
        doReturn(mapOf(203L to MandateStats(203, 2, 1, 0, 2), 204L to MandateStats(204, 0, 0, 0, 0)))
            .whenever(mandateClient).stats(any())

        val result = mvc.perform(get("/")).andReturn()

        verify(mandateClient).stats(listOf(203L, 204L))
        assertEquals("2\u00A0biens · 1\u00A0intéressé · 2\u00A0visites", mandates(result).first { it.id == 203L }.searchStats?.label)
        assertNull(mandates(result).first { it.id == 204L }.searchStats)
    }

    @Test
    fun `mandate stats unavailable - cards kept without the line`() {
        active(approved)
        doThrow(ResourceAccessException("timeout")).whenever(mandateClient).stats(any())

        val result = mvc.perform(get("/")).andReturn()

        assertNull(mandates(result).single().searchStats)
        assertEquals(false, model(result)["mandatesUnavailable"])
    }

    @Test
    fun `no approved search - no mandate stats call`() {
        active(assigned)

        mvc.perform(get("/")).andReturn()

        verify(mandateClient, never()).stats(any())
    }

    @Test
    fun `mandates unavailable - page still shown`() {
        doThrow(ResourceAccessException("timeout")).whenever(mandateClient).active(any())

        val result = mvc.perform(get("/")).andReturn()

        assertEquals("index", result.modelAndView?.viewName)
        assertEquals(emptyList(), mandates(result))
        assertEquals(true, model(result)["mandatesUnavailable"])
    }

    @Test
    fun `location names fetched once for assignments and mandates`() {
        doReturn(listOf(ASSIGNMENT)).whenever(assignmentClient).pending(AGENT.id)
        offered(MANDATE)
        active(assigned)

        val result = mvc.perform(get("/")).andReturn()

        verify(locationClient).locations(any())
        assertEquals("Bonapriso, Akwa", assignments(result).single().sector)
        assertEquals("Bonapriso, Akwa", mandates(result).single().facts[0].second)
    }

    private val landlord = approved.copy(id = 205, mandateType = MandateType.LISTING, contractId = null)

    @Test
    fun `listings of the landlords' signed mandates - one search`() {
        active(approved, landlord, landlord.copy(id = 206))
        doReturn(listOf(ListingSummary(id = 501, mandateId = 205, status = ListingStatus.DRAFT)))
            .whenever(listingClient).searchByMandates(any(), any())

        val result = mvc.perform(get("/")).andReturn()

        verify(listingClient).searchByMandates(listOf(205L, 206L), AGENT.id)
        val cards = mandates(result).associateBy { it.id }
        assertNull(cards[203L]?.listing)
        assertEquals("/listings/501", cards[205L]?.listing?.url)
        assertEquals("/mandates/206", cards[206L]?.listing?.url)
    }

    @Test
    fun `no landlord's signed mandate - no listing search`() {
        active(approved, landlord.copy(status = MandateStatus.ASSIGNED))

        mvc.perform(get("/")).andReturn()

        verify(listingClient, never()).searchByMandates(any(), any())
    }

    @Test
    fun `listings unavailable - cards kept without the listing line`() {
        active(landlord)
        doThrow(ResourceAccessException("timeout")).whenever(listingClient).searchByMandates(any(), any())

        val result = mvc.perform(get("/")).andReturn()

        val card = mandates(result).single()
        assertNull(card.listing)
        assertEquals(false, model(result)["mandatesUnavailable"])
    }

    @Test
    fun `published listings - one stats search`() {
        active(landlord, landlord.copy(id = 206), landlord.copy(id = 207))
        doReturn(
            listOf(
                ListingSummary(id = 501, mandateId = 205, status = ListingStatus.PUBLISHED),
                ListingSummary(id = 502, mandateId = 206, status = ListingStatus.PUBLISHED),
                ListingSummary(id = 503, mandateId = 207, status = ListingStatus.DRAFT),
            ),
        ).whenever(listingClient).searchByMandates(any(), any())
        doReturn(
            mapOf(501L to ListingStats(501, 2, 1, 2), 502L to ListingStats(502, 0, 0, 0)),
        ).whenever(listingClient).stats(listOf(501L, 502L))

        val result = mvc.perform(get("/")).andReturn()

        verify(listingClient).stats(listOf(501L, 502L))
        val cards = mandates(result).associateBy { it.id }
        assertEquals("2\u00A0intéressés · 3\u00A0visites", cards[205L]?.stats)
        assertNull(cards[206L]?.stats)
        assertNull(cards[207L]?.stats)
    }

    @Test
    fun `no published listing - no stats search`() {
        active(landlord)
        doReturn(listOf(ListingSummary(id = 501, mandateId = 205, status = ListingStatus.DRAFT)))
            .whenever(listingClient).searchByMandates(any(), any())

        val result = mvc.perform(get("/")).andReturn()

        verify(listingClient, never()).stats(any())
        assertNull(mandates(result).single().stats)
    }

    @Test
    fun `stats unavailable - cards kept without the line`() {
        active(landlord)
        doReturn(listOf(ListingSummary(id = 501, mandateId = 205, status = ListingStatus.PUBLISHED)))
            .whenever(listingClient).searchByMandates(any(), any())
        doThrow(ResourceAccessException("timeout")).whenever(listingClient).stats(any())

        val result = mvc.perform(get("/")).andReturn()

        assertNull(mandates(result).single().stats)
        assertEquals("/listings/501", mandates(result).single().listing?.url)
    }

    @Test
    fun `not verified - no mandates section`() {
        doReturn(AGENT.copy(party = AGENT.party.copy(kycStatus = KycStatus.PENDING_VERIFICATION))).whenever(currentAgent).get()

        val result = mvc.perform(get("/")).andReturn()

        assertNull(model(result)["mandates"])
        verify(mandateClient, never()).active(any())
    }

    // Terminés (#732)

    private fun closedMandate(id: Long, status: MandateStatus = MandateStatus.CLOSED, closedAt: Date? = Date(AssignmentViewsTest.NOW - 86_400_000L)) =
        assigned.copy(id = id, status = status, closedAt = closedAt)

    private fun ended(vararg mandates: Mandate) {
        doReturn(mandates.map { MandateSummariesTest.summary(it) })
            .whenever(mandateClient).ended(AGENT.id, HomeGrace.from(AssignmentViewsTest.NOW, 7))
    }

    @Test
    fun `AC5 - fold label and preview count active mandates only`() {
        active(*(201L..206L).map { assigned.copy(id = it) }.toTypedArray())
        ended(closedMandate(301), closedMandate(302, MandateStatus.CANCELLED, Date(AssignmentViewsTest.NOW - 2 * 86_400_000L)))

        val result = mvc.perform(get("/")).andReturn()

        assertEquals(5, mandates(result).size)
        assertEquals(1, foldedMandates(result).size)
        assertEquals("Voir l'autre mandat", model(result)["foldedMandatesLabel"])
        assertEquals(listOf(301L, 302L), endedMandates(result).map { it.id })
        assertEquals(7L, model(result)["endedDays"])
    }

    @Test
    fun `AC9 - configured days drive every cutoff and the copy`() {
        val fiveDayMvc = buildMvc(buildController(5L))

        val result = fiveDayMvc.perform(get("/")).andReturn()

        assertEquals(5L, model(result)["endedDays"])
        verify(visitClient).search(
            AGENT.id, VisitRules.HOME, HomeController.VISITS_LIMIT, null, HomeGrace.from(AssignmentViewsTest.NOW, 5),
        )
        verify(mandateClient).ended(AGENT.id, HomeGrace.from(AssignmentViewsTest.NOW, 5))
    }

    @Test
    fun `AC8 - visits read uses the configured cutoff`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        val fiveDaysAgo = VisitFixtures.expired().copy(
            id = 7010,
            createdAt = VisitFixtures.date("2026-10-25T10:00:00Z"),
            requestedAt = VisitFixtures.date("2026-10-31T10:00:00Z"),
        )
        val eightDaysAgo = VisitFixtures.expired().copy(
            id = 7011,
            createdAt = VisitFixtures.date("2026-10-22T10:00:00Z"),
            requestedAt = VisitFixtures.date("2026-10-28T10:00:00Z"),
        )
        stubVisits(listOf(VisitFixtures.summary(fiveDaysAgo), VisitFixtures.summary(eightDaysAgo)))

        val result = mvc.perform(get("/")).andReturn()

        verify(visitClient).search(
            AGENT.id, VisitRules.HOME, HomeController.VISITS_LIMIT, null, HomeGrace.from(VisitFixtures.NOW, 7),
        )
        assertEquals(listOf(7010L), visitCards(result).expired.map { it.id })
    }

    @Test
    fun `AC10 - failed ended read leaves Termines out`() {
        active(assigned)
        doThrow(ResourceAccessException("timeout")).whenever(mandateClient).ended(any(), any())

        val result = mvc.perform(get("/")).andReturn()

        assertTrue(endedMandates(result).isEmpty())
        assertEquals(false, model(result)["mandatesUnavailable"])
        assertEquals(listOf(201L), mandates(result).map { it.id })
    }

    @Test
    fun `AC10 - failed active read keeps Termines`() {
        doThrow(ResourceAccessException("timeout")).whenever(mandateClient).active(any())
        ended(closedMandate(301))

        val result = mvc.perform(get("/")).andReturn()

        assertTrue(mandates(result).isEmpty())
        assertEquals(true, model(result)["mandatesUnavailable"])
        assertEquals(listOf(301L), endedMandates(result).map { it.id })
    }

    @Test
    fun `ended mandates customers and locations join the existing reads`() {
        active(assigned)
        ended(closedMandate(301).copy(customerId = 777))
        doReturn(
            listOf(
                CustomerSummary(id = 555, party = Party(firstName = "Sandrine", lastName = "Eboa")),
                CustomerSummary(id = 777, party = Party(firstName = "Blaise", lastName = "Nkoulou")),
            ),
        ).whenever(customerClient).search(listOf(555L, 777L))

        val result = mvc.perform(get("/")).andReturn()

        verify(customerClient).search(listOf(555L, 777L))
        verify(locationClient).locations(
            listOf(ProfileFixtures.DOUALA, ProfileFixtures.BONAPRISO, ProfileFixtures.AKWA),
        )
        assertEquals("Sandrine Eboa", mandates(result).single().clientName)
        val endedCard = endedMandates(result).single()
        assertEquals("Blaise Nkoulou", endedCard.clientName)
        assertEquals("Secteurs" to "Bonapriso, Akwa", endedCard.facts[0])
        assertEquals(
            "Clôturé le " + TenantFixtures.FORMATTER.date(Date(AssignmentViewsTest.NOW - 86_400_000L)),
            endedCard.closedOn,
        )
    }

    // Visites

    private fun visitCards(result: MvcResult) = model(result)["visits"] as VisitCardsView

    private fun stubVisits(visits: List<VisitSummary>, now: Long = VisitFixtures.NOW) {
        doReturn(visits).whenever(visitClient)
            .search(AGENT.id, VisitRules.HOME, HomeController.VISITS_LIMIT, null, HomeGrace.from(now, 7))
    }

    @Test
    fun `AC4 - home visits read includes the grace window`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        val oldExpired = VisitFixtures.expired().copy(
            id = 7009,
            createdAt = VisitFixtures.date("2026-10-20T10:00:00Z"),
            requestedAt = VisitFixtures.date("2026-10-22T09:00:00Z"),
        )
        stubVisits(
            listOf(
                VisitFixtures.summary(VisitFixtures.requested()),
                VisitFixtures.summary(VisitFixtures.expired()),
                VisitFixtures.summary(VisitFixtures.completed()),
                VisitFixtures.summary(oldExpired),
            ),
        )

        val result = mvc.perform(get("/")).andReturn()

        verify(visitClient).search(
            AGENT.id, VisitRules.HOME, HomeController.VISITS_LIMIT, null, HomeGrace.from(VisitFixtures.NOW, 7),
        )
        val visits = visitCards(result)
        assertEquals(1, visits.requested.size)
        assertEquals(1, visits.expired.size)
        assertEquals(1, visits.completed.size)
        assertEquals(false, visits.unavailable)
    }

    @Test
    fun `visits`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(
            listOf(
                VisitFixtures.summary(VisitFixtures.requested()),
                VisitFixtures.summary(VisitFixtures.confirmed()),
            ),
        )
        doReturn(listOf(VisitFixtures.listingSummary())).whenever(listingClient).searchByIds(listOf(3012L))
        doReturn(listOf(VisitFixtures.customerSummary())).whenever(customerClient).search(listOf(300L))

        val result = mvc.perform(get("/")).andReturn()

        verify(visitClient).search(
            AGENT.id, VisitRules.HOME, HomeController.VISITS_LIMIT, null, HomeGrace.from(VisitFixtures.NOW, 7),
        )
        val visits = visitCards(result)
        assertEquals(1, visits.requested.size)
        assertEquals(1, visits.upcoming.size)
        assertEquals("Sandrine Eboa", visits.requested.single().customerName)
        assertEquals("Sur place · Appartement 3 chambres · Bonapriso", visits.requested.single().listing)
        assertEquals("Confirmée", visits.upcoming.single().tag?.label)
        assertEquals(false, visits.unavailable)
    }

    @Test
    fun `a co-brokerage visit names the listing agent`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.confirmed())))
        doReturn(listOf(VisitFixtures.listingSummary().copy(agentId = VisitFixtures.OTHER_AGENT_ID)))
            .whenever(listingClient).searchByIds(listOf(3012L))
        doReturn(VisitFixtures.OTHER_AGENT).whenever(agentClient).get(VisitFixtures.OTHER_AGENT_ID)

        val result = mvc.perform(get("/")).andReturn()

        val card = visitCards(result).upcoming.single()
        assertTrue(card.coBrokerage)
        assertEquals("Clarisse Mbarga", card.agent?.name)
        assertEquals("/agent?id=30&back=/%23visits-title", card.agent?.profileUrl)
        verify(agentClient).get(VisitFixtures.OTHER_AGENT_ID)
    }

    @Test
    fun `a co-brokerage visit keeps the card when the agent cannot be read`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.confirmed())))
        doReturn(listOf(VisitFixtures.listingSummary().copy(agentId = VisitFixtures.OTHER_AGENT_ID)))
            .whenever(listingClient).searchByIds(listOf(3012L))
        doThrow(ResourceAccessException("timeout")).whenever(agentClient).get(VisitFixtures.OTHER_AGENT_ID)

        val result = mvc.perform(get("/")).andReturn()

        val card = visitCards(result).upcoming.single()
        assertTrue(card.coBrokerage)
        assertNull(card.agent)
    }

    @Test
    fun `a hosted co-brokerage visit is on the home block`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        doReturn(
            listOf(
                CoBrokerageVisitSummary(
                    id = 8001,
                    listingId = 501,
                    agentId = VisitFixtures.OTHER_AGENT_ID,
                    status = VisitStatus.CONFIRMED,
                    type = VisitType.ON_SITE,
                    scheduledAt = Date(VisitFixtures.NOW),
                ),
            ),
        ).whenever(visitClient).coBrokerage()
        doReturn(listOf(VisitFixtures.listingSummary().copy(id = 501)))
            .whenever(listingClient).searchOwnByIds(listOf(501L), AGENT.id)
        doReturn(VisitFixtures.OTHER_AGENT).whenever(agentClient).get(VisitFixtures.OTHER_AGENT_ID)

        val result = mvc.perform(get("/")).andReturn()

        @Suppress("UNCHECKED_CAST")
        val visits = model(result)["coBrokerageVisits"] as List<ListingVisitView>
        val visit = visits.single()
        assertEquals("Clarisse Mbarga", visit.agent?.name)
        assertEquals("CM", visit.agent?.initials)
        assertEquals("/agent?id=30&back=/%23co-brokerage-visits-title", visit.agent?.profileUrl)
        assertEquals("https://wa.me/237699000002", visit.agent?.whatsappUrl)
        assertEquals(false, visit.video)
        assertEquals("Appartement 3 chambres · Bonapriso", visit.listingTitle)
        assertEquals(1, model(result)["todayCount"])
        assertEquals(0, model(result)["requestedCount"])
        assertEquals("/#co-brokerage-visits-title", model(result)["todayHref"])
    }

    @Test
    fun `an own visit today keeps the today link on the Visites section`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.window())))
        doReturn(listOf(hostedVisit())).whenever(visitClient).coBrokerage()
        doReturn(listOf(VisitFixtures.listingSummary())).whenever(listingClient).searchByIds(listOf(3012L))
        doReturn(listOf(VisitFixtures.listingSummary().copy(id = 501)))
            .whenever(listingClient).searchOwnByIds(listOf(501L), AGENT.id)
        doReturn(VisitFixtures.OTHER_AGENT).whenever(agentClient).get(VisitFixtures.OTHER_AGENT_ID)

        val result = mvc.perform(get("/")).andReturn()

        assertEquals(2, model(result)["todayCount"])
        assertEquals("/#visits-title", model(result)["todayHref"])
    }

    @Test
    fun `a failed co-brokerage read leaves the block out`() {
        doThrow(ResourceAccessException("timeout")).whenever(visitClient).coBrokerage()

        val result = mvc.perform(get("/")).andReturn()

        assertEquals("index", result.modelAndView?.viewName)
        @Suppress("UNCHECKED_CAST")
        assertTrue((model(result)["coBrokerageVisits"] as List<ListingVisitView>).isEmpty())
    }

    @Test
    fun `a co-brokerage visit keeps its row when the listing cannot be read`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        doReturn(listOf(hostedVisit())).whenever(visitClient).coBrokerage()
        doThrow(ResourceAccessException("down")).whenever(listingClient).searchOwnByIds(listOf(501L), AGENT.id)
        doReturn(VisitFixtures.OTHER_AGENT).whenever(agentClient).get(VisitFixtures.OTHER_AGENT_ID)

        val result = mvc.perform(get("/")).andReturn()

        @Suppress("UNCHECKED_CAST")
        val visits = model(result)["coBrokerageVisits"] as List<ListingVisitView>
        assertEquals(1, visits.size)
        assertEquals("Clarisse Mbarga", visits.single().agent?.name)
        assertNull(visits.single().listingTitle)
    }

    @Test
    fun `a co-brokerage visit keeps its row when the agent cannot be read`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        doReturn(listOf(hostedVisit())).whenever(visitClient).coBrokerage()
        doReturn(listOf(VisitFixtures.listingSummary().copy(id = 501)))
            .whenever(listingClient).searchOwnByIds(listOf(501L), AGENT.id)
        doThrow(ResourceAccessException("down")).whenever(agentClient).get(VisitFixtures.OTHER_AGENT_ID)

        val result = mvc.perform(get("/")).andReturn()

        @Suppress("UNCHECKED_CAST")
        val visits = model(result)["coBrokerageVisits"] as List<ListingVisitView>
        assertEquals(1, visits.size)
        assertNull(visits.single().agent)
    }

    private fun hostedVisit() = CoBrokerageVisitSummary(
        id = 8001,
        listingId = 501,
        agentId = VisitFixtures.OTHER_AGENT_ID,
        status = VisitStatus.CONFIRMED,
        type = VisitType.ON_SITE,
        scheduledAt = Date(VisitFixtures.NOW),
    )

    @Test
    fun `visits unavailable`() {
        doThrow(ResourceAccessException("timeout")).whenever(visitClient).search(any(), any(), any(), anyOrNull(), anyOrNull())

        val result = mvc.perform(get("/")).andReturn()

        assertEquals(true, visitCards(result).unavailable)
    }

    @Test
    fun `not verified - no visits`() {
        doReturn(AGENT.copy(party = AGENT.party.copy(kycStatus = KycStatus.PENDING_VERIFICATION))).whenever(currentAgent).get()

        val result = mvc.perform(get("/")).andReturn()

        assertNull(model(result)["visits"])
        verify(visitClient, never()).search(any(), any(), any(), anyOrNull(), anyOrNull())
    }

    @Test
    fun `no customers`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.requested())))
        doThrow(ResourceAccessException("timeout")).whenever(customerClient).search(any())

        val result = mvc.perform(get("/")).andReturn()

        assertEquals("Client", visitCards(result).requested.single().customerName)
    }

    @Suppress("UNCHECKED_CAST")
    private fun mandates(result: MvcResult) = model(result)["mandates"] as List<MandateCardView>

    @Suppress("UNCHECKED_CAST")
    private fun foldedMandates(result: MvcResult) = model(result)["foldedMandates"] as List<MandateCardView>

    @Suppress("UNCHECKED_CAST")
    private fun endedMandates(result: MvcResult) = model(result)["endedMandates"] as List<MandateCardView>

    @Suppress("UNCHECKED_CAST")
    private fun assignments(result: MvcResult) = model(result)["assignments"] as List<AssignmentView>

    @Test
    fun `model is written on the request thread`() {
        val model = RequestThreadModel(Thread.currentThread())

        controller.show(null, null, model)

        assertEquals("SN", model["initials"])
    }

    private class RequestThreadModel(private val requestThread: Thread) : ExtendedModelMap() {
        override fun addAttribute(attributeName: String, attributeValue: Any?): ExtendedModelMap {
            check(Thread.currentThread() === requestThread) { "Model written from ${Thread.currentThread()}" }
            return super.addAttribute(attributeName, attributeValue)
        }

        override fun addAttribute(attributeValue: Any): ExtendedModelMap {
            check(Thread.currentThread() === requestThread) { "Model written from ${Thread.currentThread()}" }
            return super.addAttribute(attributeValue)
        }
    }
}
