package com.wutsi.ndopify.npc.ui.mandate

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingStats
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.CancelMandateRequest
import com.wutsi.ndopify.mandate.dto.DocumentStatus
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.mandate.dto.MandateCancellationCode
import com.wutsi.ndopify.mandate.dto.MandateDocument
import com.wutsi.ndopify.mandate.dto.MandateStats
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.OwnershipVerification
import com.wutsi.ndopify.mandate.dto.OwnershipVerificationStatus
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.mandate.dto.UpdateMandateRequest
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.client.ndopify.NdAssignmentClient
import com.wutsi.ndopify.npc.client.ndopify.NdContractClient
import com.wutsi.ndopify.npc.client.ndopify.NdCustomerClient
import com.wutsi.ndopify.npc.client.ndopify.NdLeaseAgreementClient
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateDocumentClient
import com.wutsi.ndopify.npc.client.ndopify.NdMatchClient
import com.wutsi.ndopify.npc.client.ndopify.NdOfferClient
import com.wutsi.ndopify.npc.client.ndopify.NdVisitClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.npc.ui.document.DocumentSectionView
import com.wutsi.ndopify.npc.ui.layout.HttpClientErrorHandler
import com.wutsi.ndopify.npc.ui.listing.ListingCards
import com.wutsi.ndopify.npc.ui.listing.ListingStatsView
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest
import com.wutsi.ndopify.npc.ui.listing.MandateListingView
import com.wutsi.ndopify.npc.ui.listing.ProposalGroup
import com.wutsi.ndopify.npc.ui.listing.ProposalsView
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.CONTRACT
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.NOW
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.ACCEPTED
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.APPROVED
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.CUSTOMER
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.PENDING
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.date
import com.wutsi.ndopify.npc.ui.match.MatchFixtures
import com.wutsi.ndopify.npc.ui.match.MatchGroup
import com.wutsi.ndopify.npc.ui.match.MatchRules
import com.wutsi.ndopify.npc.ui.match.MatchSectionView
import com.wutsi.ndopify.npc.ui.offer.MatchOfferCardView
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AKWA
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.BASTOS
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.BONAPRISO
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.DOUALA
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures
import com.wutsi.ndopify.npc.ui.visit.VisitRules
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferSignature
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.visit.dto.CoBrokerageVisitSummary
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitSummary
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.web.core.client.Parallel
import com.wutsi.ndopify.web.core.service.TenantContext
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyLong
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClientException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import java.time.Clock
import java.time.LocalDate
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MandateControllerTest {
    private val currentAgent = mock<CurrentAgent>()
    private val mandateClient = mock<NdMandateClient>()
    private val contractClient = mock<NdContractClient>()
    private val customerClient = mock<NdCustomerClient>()
    private val assignmentClient = mock<NdAssignmentClient>()
    private val listingClient = mock<NdListingClient>()
    private val agentClient = mock<NdAgentClient>()
    private val matchClient = mock<NdMatchClient>()
    private val visitClient = mock<NdVisitClient>()
    private val documentClient = mock<NdMandateDocumentClient>()
    private val offerClient = mock<NdOfferClient>()
    private val leaseClient = mock<NdLeaseAgreementClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private val clock = mock<Clock>()

    // An APPROVED LISTING mandate: the owner verification only renders on a LISTING mandate in flight.
    private val listingMandate = APPROVED.copy(mandateType = MandateType.LISTING, listingType = ListingType.SALE)
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        ProfileFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        // A Long? method of a mock answers 0, not null: no listing unless a test says so
        doReturn(null).whenever(listingClient).findIdByMandate(any(), any())
        doReturn(NOW).whenever(clock).millis()
        doReturn(PENDING).whenever(mandateClient).get(201)
        doReturn(CONTRACT).whenever(contractClient).get("c-201")
        doReturn(CUSTOMER).whenever(customerClient).get(555)
        doReturn(ACCEPTED).whenever(assignmentClient).accepted(201)
        doReturn(emptyList<MandateDocument>()).whenever(documentClient).search(anyLong())
        doReturn(emptyList<OfferSummary>()).whenever(offerClient).search(anyLong())

        val controller = MandateController(
            currentAgent,
            mandateClient,
            contractClient,
            customerClient,
            assignmentClient,
            listingClient,
            agentClient,
            matchClient,
            visitClient,
            documentClient,
            offerClient,
            leaseClient,
            locationClient,
            tenantContext,
            clock,
            MandateDealCandidates(matchClient, mandateClient, customerClient, listingClient),
            Parallel(),
        )
        mvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(HttpClientErrorHandler(mock()))
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .build()
    }

    private fun model(result: MvcResult) = result.modelAndView!!.model

    private fun mandate(result: MvcResult) = model(result)["mandate"] as MandateView

    @Test
    fun show() {
        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertEquals("mandate", result.modelAndView?.viewName)
        val view = mandate(result)
        assertEquals(201L, view.id)
        assertEquals("22 oct. 2026", view.signatureDeadline)
        assertEquals("ray@gmail.com", view.contact?.email)
        assertEquals("10 oct. 2026", view.acceptedAt)
        assertEquals(ReviewRowView("Secteurs", "Bonapriso, Akwa — Douala", multiline = true), view.keyCriteria[0])
        assertEquals("SN", model(result)["initials"])
        assertNull(model(result)["locked"])
        assertNull(model(result)["end"])
    }

    @Test
    fun `an expired document is marked in the Documents section`() {
        doReturn(
            listOf(
                MandateDocument(
                    id = 3103,
                    mandateId = 201,
                    type = DocumentType.NATIONAL_ID,
                    status = DocumentStatus.EXTRACTED,
                    expiresAt = LocalDate.of(2025, 1, 12),
                ),
            ),
        ).whenever(documentClient).search(201)

        val result = mvc.perform(get("/mandates/201")).andReturn()
        val section = model(result)["documentSection"] as DocumentSectionView

        assertTrue(section.rows.single().expired)
    }

    @Test
    fun `approved landlord - listing`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.LISTING).whenever(listingClient).get(501)

        val view = model(mvc.perform(get("/mandates/201")).andReturn())["mandateListing"] as MandateListingView

        assertEquals("/listings/501", view.card?.url)
        assertEquals("/listings/501", view.editUrl)
    }

    @Test
    fun `approved landlord - published listing - clients interested`() {
        publishedListing()
        doReturn(listOf(VisitFixtures.summary(VisitFixtures.confirmed()), VisitFixtures.summary(VisitFixtures.completed())))
            .whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)

        val result = mvc.perform(get("/mandates/201")).andReturn()
        val view = model(result)["mandateListing"] as MandateListingView

        assertEquals("2\u00A0intéressés · 2\u00A0visites", (model(result)["listingStats"] as ListingStatsView).label)
        assertTrue(model(result)["listingProposals"] is ProposalsView)
        verify(listingClient).stats(listOf(501L))
        verify(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)
        // The agent is resolved once for the whole page, not again for the listing's clients.
        verify(currentAgent, times(1)).get()
    }

    @Test
    fun `approved landlord - published listing - nothing to count - no activity line`() {
        publishedListing()
        doReturn(mapOf(501L to ListingStats(501))).whenever(listingClient).stats(listOf(501L))
        doReturn(emptyList<Match>()).whenever(matchClient).searchByListings(listOf(501), MatchRules.SENT)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertNull(model(result)["listingStats"])
    }

    @Test
    fun `approved landlord - published listing - the activity line counts the received offers`() {
        publishedListing()
        doReturn(mapOf(501L to ListingStats(501, interested = 2, upcomingVisits = 0, completedVisits = 2, offers = 2)))
            .whenever(listingClient).stats(listOf(501L))
        doReturn(listOf(VisitFixtures.summary(VisitFixtures.confirmed()), VisitFixtures.summary(VisitFixtures.completed())))
            .whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)
        doReturn(listOf(receivedSummary(OfferStatus.WITH_AGENT), receivedSummary(OfferStatus.WITH_OWNER, id = 8011)))
            .whenever(offerClient).searchByListingMandate(201L)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertEquals("2\u00A0intéressés · 2\u00A0visites · 2\u00A0offres", (model(result)["listingStats"] as ListingStatsView).label)
        verify(listingClient).stats(listOf(501L))
    }

    @Test
    fun `approved landlord - published listing - visits unavailable, interest still shown`() {
        publishedListing()
        doReturn(mapOf(501L to ListingStats(501, interested = 2))).whenever(listingClient).stats(listOf(501L))
        doThrow(ResourceAccessException("down"))
            .whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertEquals("2\u00A0intéressés", (model(result)["listingStats"] as ListingStatsView).label)
    }

    @Test
    fun `approved landlord - published listing - a hosted visit joins its proposal`() {
        publishedListing()
        doReturn(VisitFixtures.OTHER_AGENT).whenever(agentClient).get(VisitFixtures.OTHER_AGENT_ID)
        doReturn(
            listOf(
                CoBrokerageVisitSummary(
                    id = 8001, listingId = 501, matchId = 9003, agentId = VisitFixtures.OTHER_AGENT_ID,
                    status = VisitStatus.CONFIRMED, type = VisitType.ON_SITE, scheduledAt = Date(VisitFixtures.NOW),
                ),
            ),
        ).whenever(visitClient).coBrokerageOnListing(501)

        val result = mvc.perform(get("/mandates/201")).andReturn()
        val proposals = model(result)["listingProposals"] as ProposalsView
        val row = proposals.rows.first { it.matchId == 9003L }

        assertNotNull(row.hostedVisit)
        assertNull(row.visit)
        assertNull(row.hostedVisit?.agent)
        assertEquals("Clarisse Mbarga", row.agent?.name) // the card's footer still names the organizer
        assertFalse(proposals.visitsUnavailable)
        assertNull(model(result)["coBrokerageVisits"])
        verify(visitClient).coBrokerageOnListing(501)
    }

    @Test
    fun `approved landlord - a failed hosted read leaves every proposal`() {
        publishedListing()
        doThrow(ResourceAccessException("down")).whenever(visitClient).coBrokerageOnListing(501)

        val proposals = proposals()!!

        assertEquals(4, proposals.rows.size)
        assertTrue(proposals.rows.all { it.hostedVisit == null })
        assertFalse(proposals.visitsUnavailable)
        assertEquals("mandate", mvc.perform(get("/mandates/201")).andReturn().modelAndView?.viewName)
    }

    @Test
    fun `a search mandate does not read its co-brokerage offer`() {
        // The default mandate (PENDING) is a SEARCH one: its share is never consumed (#525)
        mvc.perform(get("/mandates/201")).andReturn()

        verify(mandateClient, never()).coBrokerage(any())
    }

    @Test
    fun `a listing mandate reads its co-brokerage offer`() {
        doReturn(listingMandate).whenever(mandateClient).get(201)

        mvc.perform(get("/mandates/201")).andReturn()

        verify(mandateClient).coBrokerage(201)
    }

    @Test
    fun `approved landlord - draft listing - no hosted visits`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.LISTING).whenever(listingClient).get(501)

        mvc.perform(get("/mandates/201")).andReturn()

        verify(visitClient, never()).coBrokerageOnListing(any())
    }

    @Test
    fun `closed listing mandate - read-only history and no hosted read without proposals`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CLOSED))
            .whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.RENTED)).whenever(listingClient).get(501)
        doReturn(emptyList<Match>())
            .whenever(matchClient).searchByListings(listOf(501), listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED))

        val view = proposals()!!
        assertTrue(view.readOnly)
        assertTrue(view.rows.isEmpty())
        verify(visitClient, never()).coBrokerageOnListing(any())
    }

    private fun publishedListing() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.PUBLISHED)).whenever(listingClient).get(501)
        doReturn(mapOf(501L to ListingStats(501, interested = 2, upcomingVisits = 0, completedVisits = 2, offers = 0)))
            .whenever(listingClient).stats(listOf(501L))
        doReturn(ListingViewsTest.PROPOSALS).whenever(matchClient).searchByListings(listOf(501), MatchRules.SENT)
        doReturn(ListingViewsTest.SEARCHES).whenever(mandateClient).searchByIds(listOf(207L, 204L, 305L), AGENT.id)
        doReturn(ListingViewsTest.CUSTOMERS).whenever(customerClient).search(listOf(14L, 17L))
        doReturn(emptyList<VisitSummary>())
            .whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)
    }

    @Test
    fun `AC3 - a cancelled listing mandate shows its listing's activity line and read-only history`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CANCELLED))
            .whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.CANCELLED)).whenever(listingClient).get(501)
        doReturn(mapOf(501L to ListingStats(501, interested = 1))).whenever(listingClient).stats(listOf(501L))
        doReturn(emptyList<Match>())
            .whenever(matchClient).searchByListings(listOf(501), listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED))

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertEquals("1\u00A0intéressé", (model(result)["listingStats"] as ListingStatsView).label)
        assertNull(model(result)["mandateListing"])
        val proposals = model(result)["listingProposals"] as ProposalsView
        assertTrue(proposals.readOnly)
        assertTrue(proposals.rows.isEmpty())
        verify(listingClient).stats(listOf(501L))
        verify(listingClient, never()).images(any())
        verify(offerClient).searchByListingMandate(201L)
        verify(visitClient, never()).searchByListings(any(), any(), any(), any())

        // A still-published listing of a cancelled mandate keeps its read-only history too
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.PUBLISHED)).whenever(listingClient).get(501)
        doReturn(mapOf(501L to ListingStats(501, interested = 1))).whenever(listingClient).stats(listOf(501L))

        val published = mvc.perform(get("/mandates/201")).andReturn()

        assertEquals("1\u00A0intéressé", (model(published)["listingStats"] as ListingStatsView).label)
        assertTrue((model(published)["listingProposals"] as ProposalsView).readOnly)
        val statuses = argumentCaptor<List<MatchStatus>>()
        verify(matchClient, times(2)).searchByListings(any(), statuses.capture(), any())
        assertTrue(statuses.allValues.all { it == listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED) })
    }

    @Test
    fun `AC3 - a closed listing mandate shows its listing's activity line`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CLOSED))
            .whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.RENTED)).whenever(listingClient).get(501)
        doReturn(mapOf(501L to ListingStats(501, interested = 1, upcomingVisits = 0, completedVisits = 1, offers = 1)))
            .whenever(listingClient).stats(listOf(501L))
        doReturn(emptyList<Match>())
            .whenever(matchClient).searchByListings(listOf(501), listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED))

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertEquals(
            "1\u00A0intéressé · 1\u00A0visite · 1\u00A0offre",
            (model(result)["listingStats"] as ListingStatsView).label,
        )
        assertNull(model(result)["mandateListing"])
        assertTrue((model(result)["listingProposals"] as ProposalsView).readOnly)
    }

    @Test
    fun `AC3 - a closed listing mandate shows its line when the listing cannot be read`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CLOSED))
            .whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doThrow(ResourceAccessException("down")).whenever(listingClient).get(501)
        doReturn(mapOf(501L to ListingStats(501, interested = 1, upcomingVisits = 0, completedVisits = 1, offers = 1)))
            .whenever(listingClient).stats(listOf(501L))

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertEquals(
            "1\u00A0intéressé · 1\u00A0visite · 1\u00A0offre",
            (model(result)["listingStats"] as ListingStatsView).label,
        )
        assertNull(model(result)["mandateListing"])
    }

    @Test
    fun `AC6 - a closed listing mandate whose listing is still published keeps its proposals`() {
        publishedListing()
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CLOSED))
            .whenever(mandateClient).get(201)
        doReturn(mapOf(501L to ListingStats(501, interested = 1))).whenever(listingClient).stats(listOf(501L))
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        doReturn(answered)
            .whenever(matchClient).searchByListings(listOf(501), listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED))
        doReturn(ListingViewsTest.SEARCHES).whenever(mandateClient).searchByIds(any(), any())
        doReturn(ListingViewsTest.CUSTOMERS).whenever(customerClient).search(any())
        doReturn(emptyList<VisitSummary>()).whenever(visitClient).searchByListings(any(), any(), any(), any())

        val result = mvc.perform(get("/mandates/201")).andReturn()
        val proposals = assertNotNull(model(result)["listingProposals"] as ProposalsView?)

        assertTrue(proposals.readOnly)
        assertEquals(3, proposals.rows.size)
        assertEquals(listOf("Intéressés", "Terminés"), proposals.groups.map { it.label })
        assertEquals("1\u00A0intéressé", (model(result)["listingStats"] as ListingStatsView).label)
        assertNull(model(result)["mandateListing"])
        verify(listingClient, never()).images(any())
    }

    @Test
    fun `AC4 - an ended listing mandate with no listing or all-zero stats shows no line`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CANCELLED))
            .whenever(mandateClient).get(201)

        val noListing = mvc.perform(get("/mandates/201")).andReturn()

        assertNull(model(noListing)["listingStats"])
        verify(listingClient, never()).stats(any())

        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.CANCELLED)).whenever(listingClient).get(501)
        doReturn(mapOf(501L to ListingStats(501))).whenever(listingClient).stats(listOf(501L))

        val zero = mvc.perform(get("/mandates/201")).andReturn()

        assertNull(model(zero)["listingStats"])
    }

    @Test
    fun `AC5 - a failed listing stats read leaves the page and its sections intact`() {
        publishedListing()
        doThrow(ResourceAccessException("down")).whenever(listingClient).stats(any())

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertNull(model(result)["listingStats"])
        assertEquals("mandate", result.modelAndView?.viewName)
        assertNotNull(model(result)["listingProposals"])
        assertNotNull((model(result)["mandateListing"] as MandateListingView).card)

        doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CANCELLED))
            .whenever(mandateClient).get(201)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.CANCELLED)).whenever(listingClient).get(501)

        val ended = mvc.perform(get("/mandates/201")).andReturn()

        assertNull(model(ended)["listingStats"])
        assertEquals("mandate", ended.modelAndView?.viewName)
    }

    private fun proposals(): ProposalsView? =
        model(mvc.perform(get("/mandates/201")).andReturn())["listingProposals"] as ProposalsView?

    @Test
    fun `approved landlord - published listing - its proposals`() {
        publishedListing()

        val view = proposals()!!

        assertFalse(view.readOnly)
        assertEquals(
            listOf("Client d'un autre agent", "Sandrine Eboa", "Carine Ndongo", "Sandrine Eboa"),
            view.rows.map { it.client },
        )
        assertEquals(listOf("Intéressés", "En attente", "Terminés"), view.groups.map { it.label })
    }

    @Test
    fun `approved landlord - published listing - another agent's client names that agent`() {
        publishedListing()
        doReturn(
            AGENT.copy(id = 30, party = AGENT.party.copy(id = 130, firstName = "Clarisse", lastName = "Mbarga")),
        ).whenever(agentClient).get(30)

        val view = proposals()!!

        assertTrue(view.rows[0].otherAgent)
        assertEquals("Clarisse Mbarga", view.rows[0].agent?.name)
        assertEquals("/agent?id=30&back=/mandates/203%23proposals-title", view.rows[0].agent?.profileUrl)
        verify(agentClient, never()).get(AGENT.id)
    }

    @Test
    fun `approved landlord - published listing - another agent that can't be read`() {
        publishedListing()
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(agentClient).get(30)

        val view = proposals()!!

        assertEquals("Client d'un autre agent", view.rows[0].client)
        assertTrue(view.rows[0].otherAgent)
        assertNull(view.rows[0].agent)
    }

    @Test
    fun `approved landlord - published listing - open visit stays in its proposal card`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        publishedListing()
        doReturn(
            listOf(
                VisitFixtures.summary(
                    VisitFixtures.requested().copy(matchId = 9002, mandateId = 204, listingId = 501, customerId = 14),
                ),
            ),
        ).whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)

        val result = mvc.perform(get("/mandates/201")).andReturn()
        val proposals = model(result)["listingProposals"] as ProposalsView

        assertEquals("Sandrine Eboa", proposals.rows.first().client)
        assertEquals(ProposalGroup.REQUESTED, proposals.rows.first().group)
        assertEquals(VisitStatus.REQUESTED, proposals.rows.first().visit?.status)
        verify(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)
    }

    @Test
    fun `approved landlord - published listing - visits unavailable - every proposal shown`() {
        publishedListing()
        doThrow(ResourceAccessException("down")).whenever(visitClient).searchByListings(any(), any(), any(), any())

        val result = mvc.perform(get("/mandates/201")).andReturn()
        val proposals = model(result)["listingProposals"] as ProposalsView

        assertTrue(proposals.visitsUnavailable)
        assertEquals(4, proposals.rows.size)
        assertTrue(proposals.rows.all { it.visit == null })
    }

    @Test
    fun `approved landlord - published listing - another agent's mandate returned anyway is protected`() {
        publishedListing()
        val other = ListingViewsTest.SEARCHES[1].copy(agentId = 999)
        doReturn(listOf(ListingViewsTest.SEARCHES[0], other)).whenever(mandateClient).searchByIds(any(), any())
        doReturn(ListingViewsTest.CUSTOMERS.take(1)).whenever(customerClient).search(listOf(14L))

        val view = proposals()!!

        verify(customerClient).search(listOf(14L))
        assertEquals(
            listOf("Client d'un autre agent", "Sandrine Eboa", "Client d'un autre agent", "Sandrine Eboa"),
            view.rows.map { it.client },
        )
    }

    @Test
    fun `approved landlord - published listing - proposals' matches unavailable - no section`() {
        publishedListing()
        doThrow(ResourceAccessException("down")).whenever(matchClient).searchByListings(listOf(501), MatchRules.SENT)

        assertNull(proposals())
    }

    @Test
    fun `approved landlord - published listing - proposals' mandates unavailable - no section`() {
        publishedListing()
        doThrow(ResourceAccessException("down")).whenever(mandateClient).searchByIds(any(), any())

        assertNull(proposals())
        verify(customerClient, never()).search(any())
    }

    @Test
    fun `approved landlord - published listing - proposals' customers unavailable - the mandates' numbers`() {
        publishedListing()
        doThrow(ResourceAccessException("down")).whenever(customerClient).search(any())

        assertEquals(
            listOf("Client d'un autre agent", "Mandat n° 204", "Mandat n° 207", "Mandat n° 204"),
            proposals()!!.rows.map { it.client },
        )
    }

    @Test
    fun `AC3 - an approved listing mandate with no listing yet has no section`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertNull(model(result)["listingProposals"])
        verify(matchClient, never()).searchByListings(any(), any(), any())
    }

    @Test
    fun `AC3 - an approved pre-publication draft listing shows the active section`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.LISTING).whenever(listingClient).get(501)
        doReturn(emptyList<Match>()).whenever(matchClient).searchByListings(listOf(501), MatchRules.SENT)

        val view = proposals()!!

        assertFalse(view.readOnly)
        assertTrue(view.rows.isEmpty())
        verify(matchClient).searchByListings(listOf(501), MatchRules.SENT)
    }

    @Test
    fun `AC3 - a mandate cancelled before approval has no section`() {
        doReturn(PENDING.copy(mandateType = MandateType.LISTING, status = MandateStatus.CANCELLED))
            .whenever(mandateClient).get(201)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertNull(model(result)["listingProposals"])
        verify(listingClient, never()).findIdByMandate(any(), any())
        verify(matchClient, never()).searchByListings(any(), any(), any())
        verify(listingClient, never()).images(any())
    }

    @Test
    fun `AC3 - a cancelled listing mandate with a cancelled listing shows its proposals`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CANCELLED))
            .whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.CANCELLED)).whenever(listingClient).get(501)
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        doReturn(answered)
            .whenever(matchClient).searchByListings(listOf(501), listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED))
        doReturn(ListingViewsTest.SEARCHES).whenever(mandateClient).searchByIds(any(), any())
        doReturn(ListingViewsTest.CUSTOMERS).whenever(customerClient).search(any())
        doReturn(emptyList<VisitSummary>()).whenever(visitClient).searchByListings(any(), any(), any(), any())
        doReturn(emptyList<OfferSummary>()).whenever(offerClient).searchByListingMandate(201L)

        val result = mvc.perform(get("/mandates/201")).andReturn()
        val view = model(result)["listingProposals"] as ProposalsView

        assertTrue(view.readOnly)
        assertEquals(answered.map { it.id }.sorted(), view.rows.map { it.matchId }.sorted())
        verify(offerClient).searchByListingMandate(201L)
        assertNull(model(result)["listingStats"])
        assertNull(model(result)["mandateListing"])
    }

    @Test
    fun `AC3 - failed matches or mandates reads leave the section out`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CANCELLED))
            .whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.CANCELLED)).whenever(listingClient).get(501)
        val statuses = listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED)
        doThrow(ResourceAccessException("down")).whenever(matchClient).searchByListings(listOf(501), statuses)

        assertNull(proposals())

        doReturn(emptyList<Match>()).whenever(matchClient).searchByListings(listOf(501), statuses)
        doThrow(ResourceAccessException("down")).whenever(mandateClient).searchByIds(any(), any())

        assertNull(proposals())
    }

    @Test
    fun `approved landlord - published listing - interest unavailable`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.PUBLISHED)).whenever(listingClient).get(501)
        doReturn(mapOf(501L to ListingStats(501, interested = 2))).whenever(listingClient).stats(listOf(501L))
        doThrow(ResourceAccessException("down")).whenever(matchClient).searchByListings(any(), any(), any())

        val result = mvc.perform(get("/mandates/201")).andReturn()
        val view = model(result)["mandateListing"] as MandateListingView

        assertEquals("/listings/501", view.card?.url)
        assertNull(model(result)["listingProposals"])
        assertEquals("2\u00A0intéressés", (model(result)["listingStats"] as ListingStatsView).label)
    }

    @Test
    fun `AC4 - an active listing mandate requests every sent status`() {
        publishedListing()
        val expired = Match(
            id = 9005,
            mandateId = 204,
            listingId = 501,
            agentId = AGENT.id,
            status = MatchStatus.EXPIRED,
            proposedAt = date("2026-10-24T10:00:00Z"),
        )
        doReturn(ListingViewsTest.PROPOSALS + expired)
            .whenever(matchClient).searchByListings(listOf(501), MatchRules.SENT)

        val view = proposals()!!

        verify(matchClient).searchByListings(listOf(501), MatchRules.SENT)
        assertEquals(listOf(9003L, 9002L, 9001L, 9004L, 9005L), view.rows.map { it.matchId })
        assertEquals(listOf("Intéressé", "Intéressé", "En attente", "Refusé", "Expirée"), view.rows.map { it.tag.label })
        assertEquals(listOf("Intéressés", "En attente", "Terminés"), view.groups.map { it.label })
        assertFalse(view.readOnly)
    }

    @Test
    fun `AC5 - an ended listing mandate requests accepted and rejected only`() {
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        val views = listOf(
            MandateStatus.CLOSED to ListingStatus.RENTED,
            MandateStatus.CANCELLED to ListingStatus.CANCELLED,
        ).map { (mandateStatus, listingStatus) ->
            doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = mandateStatus))
                .whenever(mandateClient).get(201)
            doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
            doReturn(ListingViewsTest.COMPLETE.copy(status = listingStatus)).whenever(listingClient).get(501)
            doReturn(answered)
                .whenever(matchClient).searchByListings(listOf(501), listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED))
            doReturn(ListingViewsTest.SEARCHES).whenever(mandateClient).searchByIds(any(), any())
            doReturn(ListingViewsTest.CUSTOMERS).whenever(customerClient).search(any())
            doReturn(emptyList<VisitSummary>()).whenever(visitClient).searchByListings(any(), any(), any(), any())
            doReturn(emptyList<OfferSummary>()).whenever(offerClient).searchByListingMandate(201L)
            proposals()!!
        }

        val statuses = argumentCaptor<List<MatchStatus>>()
        verify(matchClient, times(2)).searchByListings(any(), statuses.capture(), any())
        assertTrue(statuses.allValues.all { it == listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED) })
        views.forEach { view ->
            assertTrue(view.readOnly)
            assertEquals(answered.map { it.id }.sorted(), view.rows.map { it.matchId }.sorted())
            assertTrue(view.rows.none { it.tag.label == "En attente" || it.tag.label == "Expirée" })
        }
    }

    @Test
    fun `AC5 - a cancelled listing mandate reads received offers with no action`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CANCELLED))
            .whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.CANCELLED)).whenever(listingClient).get(501)
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        doReturn(answered)
            .whenever(matchClient).searchByListings(listOf(501), listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED))
        doReturn(ListingViewsTest.SEARCHES).whenever(mandateClient).searchByIds(any(), any())
        doReturn(ListingViewsTest.CUSTOMERS).whenever(customerClient).search(any())
        doReturn(emptyList<VisitSummary>()).whenever(visitClient).searchByListings(any(), any(), any(), any())
        doReturn(listOf(receivedSummary(OfferStatus.WITH_AGENT, matchId = 9002)))
            .whenever(offerClient).search(204L)

        val row = proposals()!!.rows.first { it.matchId == 9002L }

        assertNull(row.offerAction)
        assertEquals("/mandates/203/offers-received/8010?back=/mandates/203%23proposal-9002-title", row.offer?.href)
        verify(offerClient).search(204L)

        publishedListing()
        doReturn(listOf(receivedSummary(OfferStatus.WITH_AGENT, matchId = 9002)))
            .whenever(offerClient).search(204L)
        assertEquals(
            "Ouvrir et transmettre",
            proposals()!!.rows.first { it.matchId == 9002L }.offerAction?.label,
        )
    }

    @Test
    fun `AC1 - a cancelled listing mandate keeps its proposal-history offer link without a CTA`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CANCELLED))
            .whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.CANCELLED)).whenever(listingClient).get(501)
        doReturn(ListingViewsTest.PROPOSALS.filter { it.status == MatchStatus.ACCEPTED })
            .whenever(matchClient).searchByListings(listOf(501), listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED))
        doReturn(ListingViewsTest.SEARCHES).whenever(mandateClient).searchByIds(any(), any())
        doReturn(ListingViewsTest.CUSTOMERS).whenever(customerClient).search(any())
        doReturn(emptyList<VisitSummary>()).whenever(visitClient).searchByListings(any(), any(), any(), any())
        doReturn(listOf(receivedSummary(OfferStatus.WITH_AGENT, matchId = 9002)))
            .whenever(offerClient).search(204L)

        val row = proposals()!!.rows.first { it.matchId == 9002L }

        verify(offerClient).search(204L)
        assertEquals("/mandates/203/offers-received/8010?back=/mandates/203%23proposal-9002-title", row.offer?.href)
        assertNull(row.offerAction)
    }

    @Test
    fun `AC7 - an ended listing mandate gains no listing card or image`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CLOSED))
            .whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.RENTED)).whenever(listingClient).get(501)
        doReturn(emptyList<Match>())
            .whenever(matchClient).searchByListings(listOf(501), listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED))

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertNull(model(result)["mandateListing"])
        verify(listingClient, never()).images(any())
    }

    @Test
    fun `approved landlord - listing unavailable`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doThrow(ResourceAccessException("down")).whenever(listingClient).get(501)

        val view = model(mvc.perform(get("/mandates/201")).andReturn())["mandateListing"] as MandateListingView

        assertEquals(ListingCards.unavailable(501, "/listings/501"), view.card)
        assertNull(view.editUrl)
    }

    @Test
    fun `approved landlord - no listing yet`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)

        val view = model(mvc.perform(get("/mandates/201")).andReturn())["mandateListing"] as MandateListingView

        assertEquals("/mandates/201/listing", view.createUrl)
        assertNull(view.card)
        verify(listingClient, never()).get(any())
    }

    @Test
    fun `approved landlord - listing search unavailable`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)
        doThrow(ResourceAccessException("down")).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)

        val view = model(mvc.perform(get("/mandates/201")).andReturn())["mandateListing"] as MandateListingView

        assertNull(view.card)
    }

    @Test
    fun `approved landlord - the listing's images are read`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.LISTING).whenever(listingClient).get(501)

        mvc.perform(get("/mandates/201")).andReturn()

        verify(listingClient).images(501)
    }

    @Test
    fun `approved landlord - a failed images read keeps the card`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.LISTING).whenever(listingClient).get(501)
        doThrow(ResourceAccessException("down")).whenever(listingClient).images(501)

        val view = model(mvc.perform(get("/mandates/201")).andReturn())["mandateListing"] as MandateListingView

        assertEquals("Photo indisponible", view.card?.photoPlaceholder)
        assertNull(view.card?.photo)
    }

    @Test
    fun `a search mandate never reads the images`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)

        mvc.perform(get("/mandates/201")).andReturn()

        verify(listingClient, never()).images(any())
    }

    @Test
    fun `a closed landlord mandate never reads the images`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CLOSED))
            .whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.LISTING).whenever(listingClient).get(501)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertNull(model(result)["mandateListing"])
        verify(listingClient, never()).images(any())
    }

    @Test
    fun `approved search - no listing`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)

        assertNull(model(mvc.perform(get("/mandates/201")).andReturn())["mandateListing"])
        verify(listingClient, never()).findIdByMandate(any(), any())
        verify(listingClient, never()).get(any())
    }

    @Test
    fun `not found - locked`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(mandateClient).get(201)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertEquals("mandate", result.modelAndView?.viewName)
        assertEquals(true, model(result)["locked"])
        assertNull(model(result)["mandate"])
    }

    @Test
    fun `malformed id - locked`() {
        val result = mvc.perform(get("/mandates/abc")).andReturn()

        assertEquals(true, model(result)["locked"])
        verify(mandateClient, never()).get(any())
    }

    @Test
    fun `pending assignment - locked`() {
        doReturn(MANDATE.copy(status = MandateStatus.PENDING_ASSIGNMENT)).whenever(mandateClient).get(201)

        assertEquals(true, model(mvc.perform(get("/mandates/201")).andReturn())["locked"])
    }

    @Test
    fun `contract unavailable`() {
        doThrow(ResourceAccessException("timeout")).whenever(contractClient).get(any())

        val view = mandate(mvc.perform(get("/mandates/201")).andReturn())

        assertNull(view.signatureDeadline)
        assertEquals("ray@gmail.com", view.contact?.email)
    }

    @Test
    fun `no contract - not fetched`() {
        doReturn(MANDATE).whenever(mandateClient).get(201)

        mvc.perform(get("/mandates/201")).andReturn()

        verify(contractClient, never()).get(any())
    }

    @Test
    fun `customer unavailable`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(customerClient).get(any())

        val view = mandate(mvc.perform(get("/mandates/201")).andReturn())

        assertNull(view.contact)
        assertEquals("22 oct. 2026", view.signatureDeadline)
    }

    @Test
    fun `accepted assignment unavailable`() {
        doThrow(ResourceAccessException("timeout")).whenever(assignmentClient).accepted(any())

        assertNull(mandate(mvc.perform(get("/mandates/201")).andReturn()).acceptedAt)
    }

    @Test
    fun `no accepted assignment`() {
        doReturn(null).whenever(assignmentClient).accepted(any())

        assertNull(mandate(mvc.perform(get("/mandates/201")).andReturn()).acceptedAt)
    }

    @Test
    fun `location names unavailable`() {
        whenever(locationClient.locations(any())).thenThrow(ResourceAccessException("timeout"))

        val view = mandate(mvc.perform(get("/mandates/201")).andReturn())

        assertEquals(ReviewRowView("Secteurs", "—", multiline = true), view.keyCriteria[0])
    }

    @Test
    fun `end - cancel open`() {
        assertEquals("cancel", model(mvc.perform(get("/mandates/201?end=cancel")).andReturn())["end"])
    }

    @Test
    fun `end - close no longer opens a wizard`() {
        val result = mvc.perform(get("/mandates/201?end=close")).andReturn()

        assertEquals("mandate", result.modelAndView?.viewName)
        assertNull(model(result)["end"])
    }

    @Test
    fun `end - ignored once closed`() {
        doReturn(PENDING.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(201)

        assertNull(model(mvc.perform(get("/mandates/201?end=cancel")).andReturn())["end"])
    }

    @Test
    fun `end - unknown ignored`() {
        assertNull(model(mvc.perform(get("/mandates/201?end=xyz")).andReturn())["end"])
    }

    // Closed deal line

    @Test
    fun `a closed sale congratulates the sale`() {
        doReturn(
            APPROVED.copy(
                status = MandateStatus.CLOSED,
                listingType = ListingType.SALE,
                closedAt = MandateViewsTest.date("2026-11-01T10:00:00Z"),
                finalPrice = 15_000_000,
            ),
        ).whenever(mandateClient).get(201)

        val result = mvc.perform(get("/mandates/201").flashAttr(MandateController.OUTCOME, MandateController.CLOSED)).andReturn()

        assertEquals("Mandat fermé : félicitations pour cette vente !", model(result)["outcomeText"])
    }

    @Test
    fun `a closed rental congratulates the lease`() {
        doReturn(APPROVED.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(201)

        val result = mvc.perform(get("/mandates/201").flashAttr(MandateController.OUTCOME, MandateController.CLOSED)).andReturn()

        assertEquals("Mandat fermé : félicitations pour ce bail !", model(result)["outcomeText"])
    }

    @Test
    fun `closed - names the deal's offer`() {
        doReturn(APPROVED.copy(status = MandateStatus.CLOSED, dealOfferId = 8007)).whenever(mandateClient).get(201)
        doReturn(
            Offer(
                id = 8007,
                number = "OFF-2026-000042",
                status = OfferStatus.OWNER_APPROVED,
                price = Money(235000, "XAF", PeriodicityType.MONTHLY),
                closedAt = MandateViewsTest.date("2026-12-22T10:00:00Z"),
                closeReason = com.wutsi.ndopify.offer.dto.OfferCloseReason.DEAL_CLOSED,
                signatures = listOf(
                    OfferSignature(
                        role = OfferSignatureRole.BUYER,
                        decision = OfferSignatureDecision.SIGNED,
                        decidedAt = MandateViewsTest.date("2026-12-10T08:14:00Z"),
                    ),
                    OfferSignature(
                        role = OfferSignatureRole.OWNER,
                        decision = OfferSignatureDecision.SIGNED,
                        decidedAt = MandateViewsTest.date("2026-12-13T15:00:00Z"),
                    ),
                ),
            ),
        ).whenever(offerClient).get(8007)

        val view = mandate(mvc.perform(get("/mandates/201")).andReturn())

        assertEquals(
            MainOfferView(
                number = "OFF-2026-000042",
                href = "/offers/8007?back=/mandates/201",
                tag = MandateRules.Tag("Clôturée", "success"),
                price = "235K\u00A0FCFA / mois",
                date = "clôturée le 22 déc. 2026",
            ),
            view.mainOffer,
        )
    }

    @Test
    fun `closed - a legacy close reads no offer`() {
        doReturn(APPROVED.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(201)

        val view = mandate(mvc.perform(get("/mandates/201")).andReturn())

        assertNull(view.mainOffer)
        assertFalse(view.dealOfferUnavailable)
        verify(offerClient, never()).get(any())
    }

    @Test
    fun `closed - a failed offer read marks it unavailable`() {
        doReturn(APPROVED.copy(status = MandateStatus.CLOSED, dealOfferId = 8007)).whenever(mandateClient).get(201)
        doThrow(ResourceAccessException("down")).whenever(offerClient).get(8007)

        val view = mandate(mvc.perform(get("/mandates/201")).andReturn())

        assertNull(view.mainOffer)
        assertTrue(view.dealOfferUnavailable)
    }

    @Test
    fun `not an agent - sign out`() {
        doReturn(null).whenever(currentAgent).get()

        assertEquals("redirect:/login", mvc.perform(get("/mandates/201")).andReturn().modelAndView?.viewName)
    }

    // Matches

    private val matchA = MatchFixtures.MATCH_A.copy(mandateId = 201)
    private val matchB = MatchFixtures.MATCH_B.copy(mandateId = 201, status = MatchStatus.PROPOSED)
    private val listingA = MatchFixtures.LISTING_A.copy(cityId = DOUALA, neighborhoodId = BONAPRISO)
    private val listingB = MatchFixtures.LISTING_B.copy(cityId = DOUALA, neighborhoodId = AKWA)

    private fun section(result: MvcResult) = model(result)["matchSection"] as MatchSectionView

    private fun withMatches() {
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doReturn(listOf(matchB, matchA, matchA.copy(id = 9009, listingId = 3099, status = MatchStatus.DISMISSED)))
            .whenever(matchClient).search(any(), any(), any())
        doReturn(listOf(listingA, listingB)).whenever(listingClient).searchByIds(any())
    }

    @Test
    fun `approved search - matches`() {
        withMatches()
        doReturn(mapOf(201L to MandateStats(201, properties = 2))).whenever(mandateClient).stats(listOf(201))

        val result = mvc.perform(get("/mandates/201")).andReturn()

        val section = section(result)
        assertEquals(listOf(9001L, 9003L), section.matches.map { it.id })
        assertEquals(1, section.dismissed)
        assertEquals("Quartier" to "Bonapriso", section.matches[0].facts[1])
        assertEquals("Quartier" to "Akwa", section.matches[1].facts[1])
        verify(matchClient).search(
            listOf(201L),
            listOf(
                MatchStatus.ACCEPTED,
                MatchStatus.ACTIVE,
                MatchStatus.SHORTLISTED,
                MatchStatus.PROPOSED,
                MatchStatus.EXPIRED,
                MatchStatus.REJECTED,
                MatchStatus.DISMISSED,
            ),
            100,
        )
        verify(listingClient).searchByIds(listOf(3041L, 3012L))
        assertNull(model(result)["dismissing"])
        assertEquals("2\u00A0biens", (model(result)["searchStats"] as SearchStatsView).label)
    }

    @Test
    fun `AC1 - a closed listing's accepted match stays with its ended offer`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doReturn(listOf(matchA.copy(status = MatchStatus.ACCEPTED)))
            .whenever(matchClient).search(any(), any(), any())
        doReturn(listOf(listingA.copy(status = ListingStatus.CANCELLED)))
            .whenever(listingClient).searchOwnByIds(any(), any())
        doReturn(listOf(offerSummary(status = OfferStatus.EXPIRED))).whenever(offerClient).search(201L)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        val view = section(result).matches.single()
        assertEquals(MatchGroup.ENDED, view.group)
        assertTrue(view.stayed)
        assertFalse(view.listingUnreadable)
        assertEquals("/listings/3012", view.listingUrl)
        assertTrue((model(result)["matchOffers"] as Map<*, *>).values.single().let { (it as MatchOfferCardView).reofferableOnClosedListing })
        verify(listingClient).searchOwnByIds(listOf(3012L), AGENT.id)
    }

    @Test
    fun `AC7 - an unreadable listing falls back instead of dropping the card`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doReturn(listOf(matchA.copy(status = MatchStatus.ACCEPTED)))
            .whenever(matchClient).search(any(), any(), any())
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(listingClient).get(3012L)
        doReturn(listOf(offerSummary(status = OfferStatus.EXPIRED))).whenever(offerClient).search(201L)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        val view = section(result).matches.single()
        assertTrue(view.listingUnreadable)
        assertTrue(view.stayed)
        assertEquals("Annonce n° 3012", view.title)
        assertNull(view.listingUrl)
        assertTrue(view.facts.isEmpty())
        assertTrue(view.fit.isEmpty())
        assertTrue((model(result)["matchOffers"] as Map<*, *>).containsKey(9001L))
    }

    @Test
    fun `AC7 - a publicly readable closed listing is read by id`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doReturn(listOf(matchA.copy(status = MatchStatus.ACCEPTED)))
            .whenever(matchClient).search(any(), any(), any())
        doReturn(
            ListingViewsTest.LISTING.copy(
                id = 3012,
                agentId = 30,
                status = ListingStatus.RENTED,
                listingType = ListingType.RENTAL,
                cityId = DOUALA,
                neighborhoodId = BONAPRISO,
                propertyType = PropertyType.APARTMENT,
                rooms = 3,
                price = 240000,
                currencyCode = "XAF",
                pricePeriodicityType = PeriodicityType.MONTHLY,
            ),
        ).whenever(listingClient).get(3012L)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        val view = section(result).matches.single()
        assertTrue(view.stayed)
        assertFalse(view.listingUnreadable)
        assertTrue(view.title.isNotBlank())
        assertTrue(view.facts.isNotEmpty())
        assertEquals("/listings/3012", view.listingUrl)
        verify(listingClient).get(3012L)
    }

    @Test
    fun `AC1 - the search activity line shows the home card's figures, stayed match and ended offer included`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doReturn(listOf(matchA.copy(status = MatchStatus.ACCEPTED)))
            .whenever(matchClient).search(any(), any(), any())
        doReturn(listOf(listingA.copy(status = ListingStatus.CANCELLED)))
            .whenever(listingClient).searchOwnByIds(any(), any())
        doReturn(listOf(offerSummary(status = OfferStatus.EXPIRED))).whenever(offerClient).search(201L)
        doReturn(
            mapOf(
                201L to MandateStats(
                    201,
                    properties = 1,
                    interested = 1,
                    upcomingVisits = 0,
                    completedVisits = 0,
                    offers = 1,
                ),
            ),
        ).whenever(mandateClient).stats(listOf(201))

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertEquals(
            "1\u00A0bien · 1\u00A0intéressé · 1\u00A0offre",
            (model(result)["searchStats"] as SearchStatsView).label,
        )
        verify(mandateClient).stats(listOf(201))
    }

    @Test
    fun `AC2 - the search activity line shows the stats model's counts like the home card`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doReturn(emptyList<Match>()).whenever(matchClient).search(any(), any(), any())
        val sameStats = MandateStats(201, properties = 2, interested = 1, upcomingVisits = 2, completedVisits = 1, offers = 2)
        doReturn(mapOf(201L to sameStats)).whenever(mandateClient).stats(listOf(201))

        val result = mvc.perform(get("/mandates/201")).andReturn()
        val label = (model(result)["searchStats"] as SearchStatsView).label

        assertEquals("2\u00A0biens · 1\u00A0intéressé · 3\u00A0visites · 2\u00A0offres", label)
        assertEquals(SearchStatsView.of(APPROVED, sameStats)!!.label, label)
    }

    @Test
    fun `AC4 - a non-approved search has no search activity line and asks for no stats`() {
        listOf(
            MandateStatus.ASSIGNED,
            MandateStatus.PENDING_APPROVAL,
            MandateStatus.UNDER_OFFER,
            MandateStatus.CLOSED,
            MandateStatus.CANCELLED,
        ).forEach { status ->
            doReturn(APPROVED.copy(status = status)).whenever(mandateClient).get(201)
            doReturn(emptyList<Match>()).whenever(matchClient).search(any(), any(), any())
            doReturn(emptyList<VisitSummary>()).whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)

            val result = mvc.perform(get("/mandates/201")).andReturn()

            assertNull(model(result)["searchStats"], status.name)
            verify(mandateClient, never()).stats(any())
        }
    }

    @Test
    fun `approved search - no match`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doReturn(emptyList<Any>()).whenever(matchClient).search(any(), any(), any())
        doReturn(mapOf(201L to MandateStats(201))).whenever(mandateClient).stats(listOf(201))

        val result = mvc.perform(get("/mandates/201")).andReturn()
        val section = section(result)

        assertTrue(section.matches.isEmpty())
        assertEquals(false, section.unavailable)
        assertNull(model(result)["searchStats"])
    }

    @Test
    fun `approved search - search stats with visits`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doReturn(listOf(matchA.copy(status = MatchStatus.ACCEPTED), matchB))
            .whenever(matchClient).search(any(), any(), any())
        doReturn(listOf(listingA, listingB)).whenever(listingClient).searchByIds(any())
        doReturn(
            mapOf(
                201L to MandateStats(201, properties = 2, interested = 1, upcomingVisits = 1, completedVisits = 1),
            ),
        ).whenever(mandateClient).stats(listOf(201))

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertEquals("2\u00A0biens · 1\u00A0intéressé · 2\u00A0visites", (model(result)["searchStats"] as SearchStatsView).label)
    }

    @Test
    fun `approved search - the search stats count the offers`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doReturn(listOf(matchA.copy(status = MatchStatus.ACCEPTED), matchB))
            .whenever(matchClient).search(any(), any(), any())
        doReturn(listOf(listingA, listingB)).whenever(listingClient).searchByIds(any())
        doReturn(
            mapOf(
                201L to MandateStats(201, properties = 2, interested = 1, upcomingVisits = 0, completedVisits = 0, offers = 2),
            ),
        ).whenever(mandateClient).stats(listOf(201))

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertEquals(
            "2\u00A0biens · 1\u00A0intéressé · 2\u00A0offres",
            (model(result)["searchStats"] as SearchStatsView).label,
        )
    }

    @Test
    fun `AC5 - a failed search stats read leaves the page and the matches section intact`() {
        withMatches()
        doThrow(ResourceAccessException("down")).whenever(mandateClient).stats(any())

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertNull(model(result)["searchStats"])
        assertEquals(201L, mandate(result).id)
        assertFalse(section(result).unavailable)
    }

    @Test
    fun `approved search - matches unavailable`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doThrow(ResourceAccessException("down")).whenever(matchClient).search(any(), any(), any())
        doReturn(mapOf(201L to MandateStats(201, properties = 2))).whenever(mandateClient).stats(listOf(201))

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertEquals("mandate", result.modelAndView?.viewName)
        assertTrue(section(result).unavailable)
        assertEquals(201L, mandate(result).id)
        assertEquals("2\u00A0biens", (model(result)["searchStats"] as SearchStatsView).label)
        verify(listingClient, never()).searchByIds(any())
    }

    @Test
    fun `approved search - listings unavailable`() {
        withMatches()
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(listingClient).searchByIds(any())

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertTrue(section(result).unavailable)
        assertEquals(201L, mandate(result).id)
    }

    /** A signed search whose client has an open visit on [matchA], plus a proposal still awaiting an answer. */
    private fun withVisit(vararg visits: VisitSummary) {
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doReturn(
            listOf(
                matchB,
                matchA.copy(status = MatchStatus.ACCEPTED),
                matchA.copy(id = 9009, listingId = 3099, status = MatchStatus.DISMISSED),
            ),
        ).whenever(matchClient).search(any(), any(), any())
        doReturn(listOf(listingA, listingB)).whenever(listingClient).searchByIds(any())
        doReturn(visits.toList()).whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)
    }

    @Test
    fun `approved search - open visit stays in its match card`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        withVisit(VisitFixtures.summary(VisitFixtures.requested().copy(mandateId = 201, matchId = 9001)))

        val result = mvc.perform(get("/mandates/201")).andReturn()
        val section = section(result)

        assertEquals(listOf(9001L, 9003L), section.matches.map { it.id })
        assertEquals(VisitStatus.REQUESTED, section.matches[0].visit?.status)
        assertEquals(MatchGroup.REQUESTED, section.matches[0].group)
        assertTrue(section.hasPendingVisit)
        verify(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)
    }

    @Test
    fun `approved search - a co-brokerage visit names the listing agent`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doReturn(
            listOf(
                matchB,
                matchA.copy(status = MatchStatus.ACCEPTED, coBrokerage = true),
                matchA.copy(id = 9009, listingId = 3099, status = MatchStatus.DISMISSED),
            ),
        ).whenever(matchClient).search(any(), any(), any())
        doReturn(listOf(listingA.copy(agentId = VisitFixtures.OTHER_AGENT_ID), listingB))
            .whenever(listingClient).searchByIds(any())
        doReturn(listOf(VisitFixtures.summary(VisitFixtures.requested().copy(mandateId = 201, matchId = 9001))))
            .whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)
        doReturn(VisitFixtures.OTHER_AGENT).whenever(agentClient).get(VisitFixtures.OTHER_AGENT_ID)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        val view = section(result).matches.first { it.id == 9001L }
        assertEquals("Clarisse Mbarga", view.agent?.name)
        assertEquals("/agent?id=30&back=/mandates/201%23matches-title", view.agent?.profileUrl)
        // The agent appears once: in the card's footer, the visit block has no second one.
        assertFalse(view.visit!!.coBrokerage)
        assertNull(view.visit?.agent)
        // The visit and the match origin share the agent: one read for the page.
        verify(agentClient, times(1)).get(VisitFixtures.OTHER_AGENT_ID)
    }

    @Test
    fun `approved search - a co-brokerage visit keeps its card when the agent cannot be read`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doReturn(
            listOf(
                matchB,
                matchA.copy(status = MatchStatus.ACCEPTED, coBrokerage = true),
                matchA.copy(id = 9009, listingId = 3099, status = MatchStatus.DISMISSED),
            ),
        ).whenever(matchClient).search(any(), any(), any())
        doReturn(listOf(listingA.copy(agentId = VisitFixtures.OTHER_AGENT_ID), listingB))
            .whenever(listingClient).searchByIds(any())
        doReturn(listOf(VisitFixtures.summary(VisitFixtures.requested().copy(mandateId = 201, matchId = 9001))))
            .whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)
        doThrow(ResourceAccessException("down")).whenever(agentClient).get(VisitFixtures.OTHER_AGENT_ID)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        val view = section(result).matches.first { it.id == 9001L }
        assertNull(view.agent)
        assertFalse(view.visit!!.coBrokerage)
        assertNull(view.visit?.agent)
    }

    @Test
    fun `approved search - visits unavailable keeps every match`() {
        withMatches()
        doThrow(ResourceAccessException("timeout")).whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertTrue(section(result).visitsUnavailable)
        assertEquals(listOf(9001L, 9003L), section(result).matches.map { it.id })
    }

    @Test
    fun `approved search - stale visit leaves its match shown`() {
        withVisit(
            VisitFixtures.summary(
                VisitFixtures.requested().copy(
                    mandateId = 201,
                    matchId = 9001,
                    createdAt = VisitFixtures.date("2026-10-15T10:00:00Z"),
                    requestedAt = VisitFixtures.date("2026-10-10T10:00:00Z"),
                ),
            ),
        )

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertEquals(listOf(9001L, 9003L), section(result).matches.map { it.id })
        assertNull(section(result).matches[0].visit)
    }

    @Test
    fun `not a signed search - no matches`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)

        val landlord = mvc.perform(get("/mandates/201")).andReturn()
        doReturn(MANDATE).whenever(mandateClient).get(201)
        val assigned = mvc.perform(get("/mandates/201")).andReturn()

        assertNull(model(landlord)["matchSection"])
        assertNull(model(assigned)["matchSection"])
        assertNull(model(landlord)["searchStats"])
        assertNull(model(assigned)["searchStats"])
        verify(matchClient, never()).search(any(), any(), any())
    }

    @Test
    fun `not a signed search - no pending visit`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)
        val landlord = mvc.perform(get("/mandates/201")).andReturn()
        doReturn(MANDATE).whenever(mandateClient).get(201)
        val assigned = mvc.perform(get("/mandates/201")).andReturn()

        verify(visitClient, never()).search(any(), any(), any(), anyOrNull(), anyOrNull())
    }

    // The match offers (#514, #557: on the cards of Suivi des correspondances, no separate thread)

    private fun offerSummary(
        id: Long = 8002,
        number: String = "OFF-2026-000042",
        matchId: Long = 9001,
        listingId: Long = 3012,
        status: OfferStatus = OfferStatus.DRAFT,
    ) = OfferSummary(
        id = id,
        number = number,
        mandateId = 201,
        matchId = matchId,
        listingId = listingId,
        status = status,
        listingType = ListingType.RENTAL,
        price = Money(235_000, "XAF", PeriodicityType.MONTHLY),
    )

    @Test
    fun `approved search - the offers read fails - the page stays usable`() {
        withMatches()
        doThrow(ResourceAccessException("down")).whenever(offerClient).search(201L)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertEquals("mandate", result.modelAndView?.viewName)
        assertEquals(201L, mandate(result).id)
        assertTrue(section(result).offersUnavailable)
        assertTrue((model(result)["matchOffers"] as Map<*, *>).isEmpty())
    }

    @Test
    fun `an offers read failure keeps the section and marks offers unavailable`() {
        withMatches()
        doThrow(ResourceAccessException("down")).whenever(offerClient).search(201L)

        val section = section(mvc.perform(get("/mandates/201")).andReturn())

        assertTrue(section.offersUnavailable)
        assertEquals(listOf(9001L, 9003L), section.matches.map { it.id })
    }

    @Test
    fun `an under-offer search shows its match section`() {
        withMatches()
        doReturn(APPROVED.copy(status = MandateStatus.UNDER_OFFER)).whenever(mandateClient).get(201)
        doReturn(listOf(matchA.copy(status = MatchStatus.ACCEPTED))).whenever(matchClient).search(any(), any(), any())
        doReturn(listOf(offerSummary(status = OfferStatus.OWNER_APPROVED))).whenever(offerClient).search(201L)

        val section = section(mvc.perform(get("/mandates/201")).andReturn())

        assertEquals(MatchGroup.UNDER_OFFER, section.matches.single().group)
        assertFalse(section.offersUnavailable)
    }

    @Test
    fun `an approved search has no offers thread`() {
        withMatches()

        assertNull(model(mvc.perform(get("/mandates/201")).andReturn())["offerSection"])
    }

    @Test
    fun `not a signed search - no offers section and no offers read`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)
        val landlord = mvc.perform(get("/mandates/201")).andReturn()
        doReturn(MANDATE).whenever(mandateClient).get(201)
        val assigned = mvc.perform(get("/mandates/201")).andReturn()

        assertNull(model(landlord)["offerSection"])
        assertNull(model(assigned)["offerSection"])
        assertEquals(emptyMap<Long, MatchOfferCardView>(), model(landlord)["matchOffers"])
        assertEquals(emptyMap<Long, MatchOfferCardView>(), model(assigned)["matchOffers"])
        verify(offerClient, never()).search(anyLong())
    }

    @Test
    fun `approved search - the match offers map is keyed by the offer's match`() {
        withMatches()
        doReturn(listOf(offerSummary())).whenever(offerClient).search(201L)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        val offers = model(result)["matchOffers"] as Map<Long, MatchOfferCardView>
        assertEquals(setOf(9001L), offers.keys)
        assertEquals(8002L, offers.getValue(9001L).offerId)
        assertEquals("OFF-2026-000042", offers.getValue(9001L).number)
        assertEquals("/offers/8002?back=/mandates/201%23matches-title", offers.getValue(9001L).href)
        assertEquals(MandateRules.Tag("Brouillon", "neutral"), offers.getValue(9001L).tag)
        assertFalse(section(result).offersUnavailable)
    }

    @Test
    fun `dismiss confirmation open`() {
        withMatches()

        assertEquals(9001L, model(mvc.perform(get("/mandates/201?dismiss=9001")).andReturn())["dismissing"])
    }

    @Test
    fun `dismiss confirmation - not an active match of the page`() {
        withMatches()

        assertNull(model(mvc.perform(get("/mandates/201?dismiss=9999")).andReturn())["dismissing"])
        assertNull(model(mvc.perform(get("/mandates/201?dismiss=9003")).andReturn())["dismissing"])
        assertNull(model(mvc.perform(get("/mandates/201?dismiss=abc")).andReturn())["dismissing"])
    }

    @Test
    fun `match outcome - proposed`() {
        withMatches()

        val result = mvc.perform(get("/mandates/201").flashAttr("match", "proposed").flashAttr("matchListing", 3012L))
            .andReturn()

        assertEquals("Annonce n° 3012 envoyée à ray@gmail.com.", model(result)["matchOutcomeText"])
        assertEquals("success", model(result)["matchOutcomeStyle"])
        assertNull(model(result)["outcomeText"])
    }

    @Test
    fun `match outcome - proposed without contact`() {
        withMatches()
        doThrow(ResourceAccessException("timeout")).whenever(customerClient).get(any())

        val result = mvc.perform(get("/mandates/201").flashAttr("match", "proposed").flashAttr("matchListing", 3012L))
            .andReturn()

        assertEquals("Annonce n° 3012 envoyée au locataire.", model(result)["matchOutcomeText"])
    }

    @Test
    fun `match outcome - dismissed`() {
        withMatches()

        val result = mvc.perform(get("/mandates/201").flashAttr("match", "dismissed").flashAttr("matchListing", 3012L))
            .andReturn()

        assertEquals(
            "Annonce n° 3012 rejetée : elle ne vous sera plus proposée pour ce mandat.",
            model(result)["matchOutcomeText"],
        )
    }

    @Test
    fun `match outcome - resent`() {
        withMatches()

        val result = mvc.perform(get("/mandates/201").flashAttr("match", "resent").flashAttr("matchListing", 3012L))
            .andReturn()

        assertEquals("Annonce n° 3012 renvoyée à ray@gmail.com.", model(result)["matchOutcomeText"])
        assertEquals("success", model(result)["matchOutcomeStyle"])
    }

    @Test
    fun `match outcome - resent without contact`() {
        withMatches()
        doThrow(ResourceAccessException("timeout")).whenever(customerClient).get(any())

        val result = mvc.perform(get("/mandates/201").flashAttr("match", "resent").flashAttr("matchListing", 3012L))
            .andReturn()

        assertEquals("Annonce n° 3012 renvoyée au locataire.", model(result)["matchOutcomeText"])
    }

    @Test
    fun `match outcome - rate limited`() {
        withMatches()

        val result = mvc.perform(get("/mandates/201").flashAttr("match", "rate-limited")).andReturn()

        assertEquals(
            "Un lien vient d'être envoyé au client. Réessayez dans quelques minutes.",
            model(result)["matchOutcomeText"],
        )
        assertEquals("warning", model(result)["matchOutcomeStyle"])
    }

    @Test
    fun `match outcome - changed and error`() {
        withMatches()

        val changed = mvc.perform(get("/mandates/201").flashAttr("match", "changed")).andReturn()
        val failed = mvc.perform(get("/mandates/201").flashAttr("match", "error")).andReturn()

        assertEquals("Ce bien a changé entre-temps : vérifiez son état avant de recommencer.", model(changed)["matchOutcomeText"])
        assertEquals("warning", model(changed)["matchOutcomeStyle"])
        assertEquals("Action impossible pour le moment. Réessayez dans quelques instants.", model(failed)["matchOutcomeText"])
        assertEquals("error", model(failed)["matchOutcomeStyle"])
    }

    // Send for approval, close, cancel

    private fun outcome(result: MvcResult) = result.flashMap["outcome"]

    @Test
    fun `match outcome - unknown ignored`() {
        val result = mvc.perform(get("/mandates/201").flashAttr("match", "xyz")).andReturn()

        assertNull(model(result)["matchOutcomeText"])
    }

    @Test
    fun `forbidden - locked`() {
        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(mandateClient).get(201)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertEquals("mandate", result.modelAndView?.viewName)
        assertEquals(true, model(result)["locked"])
        assertNull(model(result)["mandate"])
    }

    @Test
    fun cancel() {
        val result = mvc.perform(
            post("/mandates/201/cancel")
                .param("cancellationCode", "CHANGE_OF_PLANS")
                .param("cancellationReason", "  Il reste chez lui  "),
        ).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals("cancelled", outcome(result))
        verify(mandateClient).cancel(201, CancelMandateRequest(MandateCancellationCode.CHANGE_OF_PLANS, "Il reste chez lui"))
    }

    @Test
    fun `cancel - blank reason sent as null`() {
        mvc.perform(post("/mandates/201/cancel").param("cancellationCode", "OTHER").param("cancellationReason", "  "))
            .andReturn()

        verify(mandateClient).cancel(201, CancelMandateRequest(MandateCancellationCode.OTHER, null))
    }

    @Test
    fun `cancel - conflict`() {
        doThrow(HttpClientErrorException(HttpStatus.CONFLICT)).whenever(mandateClient).cancel(any(), any())

        val result = mvc.perform(post("/mandates/201/cancel").param("cancellationCode", "OTHER")).andReturn()

        assertEquals("changed", outcome(result))
    }

    @Test
    fun `cancel - the mandate can't be read`() {
        doThrow(ResourceAccessException("timeout")).whenever(mandateClient).get(201)

        val result = mvc.perform(post("/mandates/201/cancel").param("cancellationCode", "OTHER")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals("error", outcome(result))
    }

    @Test
    fun `cancel - the call fails`() {
        doThrow(ResourceAccessException("timeout")).whenever(mandateClient).cancel(any(), any())

        val result = mvc.perform(post("/mandates/201/cancel").param("cancellationCode", "OTHER")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals("error", outcome(result))
    }

    @Test
    fun `cancel - no code`() {
        for (code in listOf(null, "UNKNOWN", "EXPIRED", "XYZ")) {
            val request = post("/mandates/201/cancel").param("cancellationReason", "Pourquoi pas")
            code?.let { request.param("cancellationCode", it) }

            val result = mvc.perform(request).andReturn()

            assertEquals("mandate", result.modelAndView?.viewName, code)
            assertEquals("cancel", model(result)["end"])
            assertEquals(mapOf("cancellationCode" to "Choisissez la raison de l'annulation."), model(result)["errors"])
            assertEquals("Pourquoi pas", (model(result)["form"] as MandateEndForm).cancellationReason)
        }
        verify(mandateClient, never()).cancel(any(), any())
    }

    @Test
    fun `cancel - reason too long`() {
        val result = mvc.perform(
            post("/mandates/201/cancel").param("cancellationCode", "OTHER").param("cancellationReason", "x".repeat(501)),
        ).andReturn()

        @Suppress("UNCHECKED_CAST")
        val errors = model(result)["errors"] as Map<String, String>
        assertTrue(errors.containsKey("cancellationReason"))
        verify(mandateClient, never()).cancel(any(), any())
    }

    @Test
    fun `cancel - already closed`() {
        doReturn(APPROVED.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(201)

        val result = mvc.perform(post("/mandates/201/cancel").param("cancellationCode", "")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals("changed", outcome(result))
    }

    @Test
    fun `actions - not an agent - sign out`() {
        doReturn(null).whenever(currentAgent).get()

        assertEquals(
            "redirect:/login",
            mvc.perform(post("/mandates/201/cancel")).andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `outcome - sent`() {
        val result = mvc.perform(get("/mandates/201").flashAttr("outcome", "sent")).andReturn()

        assertEquals("Mandat envoyé à ray@gmail.com pour signature.", model(result)["outcomeText"])
        assertEquals("success", model(result)["outcomeStyle"])
    }

    @Test
    fun `outcome - accepted`() {
        // What an acceptance leaves: the mandate is ASSIGNED (MANDATE's own status)
        doReturn(MANDATE).whenever(mandateClient).get(201)

        val result = mvc.perform(get("/mandates/201").flashAttr("outcome", MandateController.ACCEPTED)).andReturn()

        assertEquals(
            "Mandat accepté. Le locataire est prévenu et reçoit vos coordonnées : contactez-le dès maintenant pour démarrer " +
                "l'accompagnement.",
            model(result)["outcomeText"],
        )
        assertEquals("success", model(result)["outcomeStyle"])
    }

    @Test
    fun `outcome - accepted names the mandate's party`() {
        doReturn(MANDATE.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)
        val landlord = mvc.perform(get("/mandates/201").flashAttr("outcome", MandateController.ACCEPTED)).andReturn()

        doReturn(MANDATE.copy(listingType = ListingType.SALE)).whenever(mandateClient).get(201)
        val buyer = mvc.perform(get("/mandates/201").flashAttr("outcome", MandateController.ACCEPTED)).andReturn()

        doReturn(MANDATE.copy(mandateType = MandateType.LISTING, listingType = ListingType.SALE))
            .whenever(mandateClient).get(201)
        val seller = mvc.perform(get("/mandates/201").flashAttr("outcome", MandateController.ACCEPTED)).andReturn()

        assertTrue((model(landlord)["outcomeText"] as String).startsWith("Mandat accepté. Le propriétaire est prévenu"))
        assertTrue((model(buyer)["outcomeText"] as String).startsWith("Mandat accepté. L'acheteur est prévenu"))
        assertTrue((model(seller)["outcomeText"] as String).startsWith("Mandat accepté. Le propriétaire est prévenu"))
    }

    @Test
    fun `outcome - sent without contact`() {
        doThrow(ResourceAccessException("timeout")).whenever(customerClient).get(any())

        val result = mvc.perform(get("/mandates/201").flashAttr("outcome", "resent")).andReturn()

        assertEquals("Mandat renvoyé au locataire pour signature.", model(result)["outcomeText"])
    }

    @Test
    fun `outcome - saved while pending approval`() {
        val result = mvc.perform(get("/mandates/201").flashAttr("outcome", "saved-unsent")).andReturn()

        assertEquals(
            "Mandat modifié. L'ancienne version ne peut plus être signée : envoyez-le à nouveau pour que le locataire " +
                "signe la nouvelle.",
            model(result)["outcomeText"],
        )
    }

    @Test
    fun `customer edit page - gone`() {
        mvc.perform(get("/mandates/201/customer/edit"))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNotFound)
    }

    @Test
    fun `AC3 - the direct visit-fee page is gone`() {
        mvc.perform(get("/mandates/201/visit-fee"))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNotFound)
        mvc.perform(post("/mandates/201/visit-fee"))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNotFound)
    }

    @Test
    fun `outcome - email conflict`() {
        val result = mvc.perform(get("/mandates/201").flashAttr("outcome", "email-conflict")).andReturn()

        assertEquals(
            "L'adresse e-mail du locataire est déjà utilisée par un autre compte : corrigez-la avant de demander sa signature.",
            model(result)["outcomeText"],
        )
        assertEquals("error", model(result)["outcomeStyle"])
    }

    @Test
    fun `outcome - unknown ignored`() {
        val result = mvc.perform(get("/mandates/201").flashAttr("outcome", "xyz")).andReturn()

        assertNull(model(result)["outcomeText"])
    }

    @Test
    fun `outcome - changed on a locked mandate`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(mandateClient).get(201)

        val result = mvc.perform(get("/mandates/201").flashAttr("outcome", "changed")).andReturn()

        assertEquals(true, model(result)["locked"])
        assertNull(model(result)["outcomeText"])
    }

    // Edit

    private fun answers(result: MvcResult) = model(result)["answers"] as MandateEditForm

    private fun conflict(code: String): HttpClientErrorException {
        val ex = HttpClientErrorException(HttpStatus.CONFLICT)
        ex.setBodyConvertFunction { ErrorResponse(Error(code = code)) }
        return ex
    }

    @Suppress("UNCHECKED_CAST")
    private fun errors(result: MvcResult) = model(result)["errors"] as Map<String, String>

    /** A valid edit, [changes] replacing its values. */
    private fun edit(vararg changes: Pair<String, String>): MockHttpServletRequestBuilder {
        val params = mapOf(
            "neighborhoodIds" to BONAPRISO.toString(),
            "propertyCategory" to "RESIDENTIAL",
            "propertyType" to "APARTMENT",
            "rooms" to "3",
            "furnitureType" to "ANY",
            "parkings" to "1",
            "area" to "80",
            "amenities" to "waterWell",
            "priceAmount" to "150 000",
            "movingPeriod" to "WITHIN_1_MONTH",
            "leaseTerm" to "12",
            "comments" to "Près d'une école",
        ) + changes
        val request = post("/mandates/201/edit")
        params.forEach { (name, value) -> request.param(name, value) }
        return request
    }

    @Test
    fun `edit form`() {
        val result = mvc.perform(get("/mandates/201/edit")).andReturn()

        assertEquals("mandate/edit", result.modelAndView?.viewName)
        assertEquals("HOUSE", answers(result).propertyType)
        assertEquals("250\u00a0000", answers(result).priceAmount)
        assertEquals(emptyMap(), errors(result))
        assertEquals("Locataire · Maison", mandate(result).title)
        assertEquals("Douala", (model(result)["city"] as com.wutsi.ndopify.refdata.dto.Location).name)
        @Suppress("UNCHECKED_CAST")
        val neighborhoods = model(result)["neighborhoods"] as List<com.wutsi.ndopify.refdata.dto.Location>
        assertEquals(listOf("Bonapriso", "Akwa"), neighborhoods.map { it.name })
        assertEquals(false, model(result)["owner"])
        assertNull(model(result)["locked"])
    }

    @Test
    fun `edit form - location names unavailable`() {
        whenever(locationClient.locations(any())).thenThrow(ResourceAccessException("timeout"))

        val result = mvc.perform(get("/mandates/201/edit")).andReturn()

        assertEquals("mandate/edit", result.modelAndView?.viewName)
        assertNull(model(result)["city"])
    }

    @Test
    fun `edit form - approved - locked`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)

        val result = mvc.perform(get("/mandates/201/edit")).andReturn()

        assertEquals("mandate/edit", result.modelAndView?.viewName)
        assertEquals("approved", model(result)["locked"])
        assertNull(model(result)["answers"])
    }

    @Test
    fun `edit form - not found - locked`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(mandateClient).get(201)

        assertEquals("unavailable", model(mvc.perform(get("/mandates/201/edit")).andReturn())["locked"])
    }

    @Test
    fun `edit form - malformed id - locked`() {
        assertEquals("unavailable", model(mvc.perform(get("/mandates/abc/edit")).andReturn())["locked"])
    }

    @Test
    fun save() {
        val result = mvc.perform(edit()).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals("saved-unsent", outcome(result)) // Its contract cancelled by ndopify-server: to send again
        val request = argumentCaptor<UpdateMandateRequest>()
        verify(mandateClient).update(com.nhaarman.mockitokotlin2.eq(201L), request.capture())
        assertEquals(listOf(BONAPRISO), request.firstValue.neighbourhoodIds)
        assertEquals(150000L, request.firstValue.price.amount)
        assertEquals(MovingPeriod.WITHIN_1_MONTH, request.firstValue.movingPeriod)
        assertEquals(PropertyCategory.RESIDENTIAL, request.firstValue.propertyCategory)
        assertEquals(true, request.firstValue.waterWell)
        assertEquals(null, request.firstValue.furnitureType)
        assertEquals(12, request.firstValue.leaseTerm)
    }

    @Test
    fun `save - a rental sends the chosen lease term`() {
        doReturn(PENDING.copy(leaseTerm = 12)).whenever(mandateClient).get(201)

        mvc.perform(edit("leaseTerm" to "6")).andReturn()

        val request = argumentCaptor<UpdateMandateRequest>()
        verify(mandateClient).update(com.nhaarman.mockitokotlin2.eq(201L), request.capture())
        assertEquals(6, request.firstValue.leaseTerm)
    }

    @Test
    fun `save - a rental without a lease term is refused and opens the budget group`() {
        doReturn(PENDING.copy(leaseTerm = null, version = 5)).whenever(mandateClient).get(201)

        val result = mvc.perform(edit("leaseTerm" to "", "version" to "5")).andReturn()

        assertEquals("mandate/edit", result.modelAndView?.viewName)
        assertEquals("Indiquez la durée du bail.", errors(result)["leaseTerm"])
        assertEquals(setOf("budget"), model(result)["openGroups"])
        assertEquals("150 000", answers(result).priceAmount)
        assertEquals(5L, answers(result).version)
        verify(mandateClient, never()).update(any(), any())
    }

    @Test
    fun `save - a sale keeps its stored lease term, whatever is posted`() {
        doReturn(MANDATE.copy(listingType = ListingType.SALE, price = Money(15_000_000, "XAF", PeriodicityType.NONE)))
            .whenever(mandateClient).get(201)

        mvc.perform(edit("priceAmount" to "15 000 000", "furnitureType" to "UNFURNISHED", "leaseTerm" to "6")).andReturn()

        val request = argumentCaptor<UpdateMandateRequest>()
        verify(mandateClient).update(com.nhaarman.mockitokotlin2.eq(201L), request.capture())
        assertNull(request.firstValue.leaseTerm)
    }

    @Test
    fun `save - a sale's documents travel on its own list`() {
        doReturn(MANDATE.copy(listingType = ListingType.SALE, price = Money(15_000_000, "XAF", PeriodicityType.NONE)))
            .whenever(mandateClient).get(201)

        val result = mvc.perform(
            post("/mandates/201/edit")
                .param("neighborhoodIds", BONAPRISO.toString())
                .param("propertyCategory", "RESIDENTIAL")
                .param("propertyType", "HOUSE")
                .param("rooms", "3")
                .param("furnitureType", "UNFURNISHED")
                .param("priceAmount", "15 000 000")
                .param("movingPeriod", "WITHIN_1_MONTH")
                .param("documents", "LAND_TITLE")
                .param("documents", "SURVEY_PLAN"),
        ).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        val request = argumentCaptor<UpdateMandateRequest>()
        verify(mandateClient).update(com.nhaarman.mockitokotlin2.eq(201L), request.capture())
        assertEquals(
            listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN),
            request.firstValue.titleDocuments,
        )
    }

    @Test
    fun `save - a stored rental land is kept`() {
        doReturn(MANDATE.copy(propertyCategory = PropertyCategory.RESIDENTIAL, propertyType = PropertyType.LAND))
            .whenever(mandateClient).get(201)

        val result = mvc.perform(
            edit("propertyCategory" to "RESIDENTIAL", "propertyType" to "LAND", "rooms" to "", "furnitureType" to "", "parkings" to ""),
        ).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        val request = argumentCaptor<UpdateMandateRequest>()
        verify(mandateClient).update(com.nhaarman.mockitokotlin2.eq(201L), request.capture())
        assertEquals(PropertyType.LAND, request.firstValue.propertyType)
    }

    @Test
    fun `save - a stored rental land on a landlord's listing is kept`() {
        doReturn(
            MANDATE.copy(
                mandateType = MandateType.LISTING,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = PropertyType.LAND,
            ),
        ).whenever(mandateClient).get(201)

        val result = mvc.perform(
            edit("propertyCategory" to "RESIDENTIAL", "propertyType" to "LAND", "rooms" to "", "furnitureType" to "", "parkings" to ""),
        ).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        val request = argumentCaptor<UpdateMandateRequest>()
        verify(mandateClient).update(com.nhaarman.mockitokotlin2.eq(201L), request.capture())
        assertEquals(PropertyType.LAND, request.firstValue.propertyType)
    }

    @Test
    fun `save - a sale land under residential is kept`() {
        doReturn(
            MANDATE.copy(
                mandateType = MandateType.LISTING,
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = PropertyType.LAND,
                price = Money(15_000_000, "XAF", PeriodicityType.NONE),
            ),
        ).whenever(mandateClient).get(201)

        val result = mvc.perform(
            edit(
                "propertyCategory" to "RESIDENTIAL", "propertyType" to "LAND", "rooms" to "",
                "furnitureType" to "", "parkings" to "", "area" to "300", "priceAmount" to "15 000 000",
            ),
        ).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        val request = argumentCaptor<UpdateMandateRequest>()
        verify(mandateClient).update(com.nhaarman.mockitokotlin2.eq(201L), request.capture())
        assertEquals(PropertyCategory.RESIDENTIAL, request.firstValue.propertyCategory)
        assertEquals(PropertyType.LAND, request.firstValue.propertyType)
    }

    @Test
    fun `save - a rental land that isn't stored is refused`() {
        val result = mvc.perform(
            edit("propertyCategory" to "RESIDENTIAL", "propertyType" to "LAND", "rooms" to "", "furnitureType" to "", "parkings" to ""),
        ).andReturn()

        assertEquals("mandate/edit", result.modelAndView?.viewName)
        assertEquals("Choisissez un type de bien proposé.", errors(result)["propertyType"])
        verify(mandateClient, never()).update(any(), any())
    }

    @Test
    fun `save - sends the version the form was loaded with`() {
        doReturn(PENDING.copy(version = 5)).whenever(mandateClient).get(201)

        mvc.perform(edit("version" to "4")).andReturn()

        val request = argumentCaptor<UpdateMandateRequest>()
        verify(mandateClient).update(com.nhaarman.mockitokotlin2.eq(201L), request.capture())
        assertEquals(4L, request.firstValue.version)
    }

    @Test
    fun `save - changed since - the form again, with the answers, based on the new version`() {
        doReturn(PENDING.copy(version = 5)).whenever(mandateClient).get(201)
        doThrow(conflict(ErrorCode.MANDATE_VERSION_CONFLICT)).whenever(mandateClient).update(any(), any())

        val result = mvc.perform(edit("version" to "4")).andReturn()

        assertEquals("mandate/edit", result.modelAndView?.viewName)
        assertEquals(
            "Ce mandat a été modifié entre-temps. Vos réponses sont conservées : vérifiez-les, puis enregistrez à nouveau.",
            model(result)["error"],
        )
        assertEquals("150 000", answers(result).priceAmount)
        assertEquals(5L, answers(result).version)
        assertTrue(result.flashMap.isEmpty())
    }

    @Test
    fun `edit posts the nationality`() {
        mvc.perform(edit("nationality" to "fr")).andReturn()

        val request = argumentCaptor<UpdateMandateRequest>()
        verify(mandateClient).update(com.nhaarman.mockitokotlin2.eq(201L), request.capture())
        assertEquals("FR", request.firstValue.nationality)
    }

    @Test
    fun `edit - a version conflict keeps the posted nationality`() {
        doReturn(PENDING.copy(version = 5, nationality = "CM")).whenever(mandateClient).get(201)
        doThrow(conflict(ErrorCode.MANDATE_VERSION_CONFLICT)).whenever(mandateClient).update(any(), any())

        val result = mvc.perform(edit("version" to "4", "nationality" to "FR")).andReturn()

        assertEquals("mandate/edit", result.modelAndView?.viewName)
        assertEquals("FR", answers(result).nationality)
    }

    @Test
    fun `edit form lists the nationalities, the tenant's country first`() {
        val result = mvc.perform(get("/mandates/201/edit")).andReturn()

        @Suppress("UNCHECKED_CAST")
        val options = model(result)["nationalities"] as List<Nationalities.Option>
        assertEquals("CM", options.first().code)
    }

    @Test
    fun `save - other conflict - error`() {
        doThrow(conflict(ErrorCode.MANDATE_NOT_APPROVED)).whenever(mandateClient).update(any(), any())

        val result = mvc.perform(edit()).andReturn()

        assertEquals("mandate/edit", result.modelAndView?.viewName)
        assertEquals(
            "Enregistrement impossible pour le moment. Réessayez dans quelques instants.",
            model(result)["error"],
        )
    }

    @Test
    fun `save - assigned`() {
        doReturn(PENDING.copy(status = MandateStatus.ASSIGNED)).whenever(mandateClient).get(201)

        val result = mvc.perform(edit()).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals("saved", outcome(result))
    }

    @Test
    fun `save - signed or closed meanwhile - changed`() {
        listOf(ErrorCode.MANDATE_ALREADY_APPROVED, ErrorCode.MANDATE_ALREADY_CLOSED).forEach { code ->
            doThrow(conflict(code)).whenever(mandateClient).update(any(), any())

            val result = mvc.perform(edit()).andReturn()

            assertEquals("redirect:/mandates/201", result.modelAndView?.viewName, code)
            assertEquals("changed", outcome(result), code)
        }
    }

    @Test
    fun `save - approved since`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)

        val result = mvc.perform(edit()).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals("changed", outcome(result))
        verify(mandateClient, never()).update(any(), any())
    }

    @Test
    fun `save - mandate gone`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(mandateClient).get(201)

        val result = mvc.perform(edit()).andReturn()

        assertEquals("changed", outcome(result))
        verify(mandateClient, never()).update(any(), any())
    }

    @Test
    fun `save - no longer the agent's`() {
        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(mandateClient).get(201)

        val result = mvc.perform(edit()).andReturn()

        assertEquals("changed", outcome(result))
        verify(mandateClient, never()).update(any(), any())
    }

    @Test
    fun `save - invalid`() {
        val result = mvc.perform(edit("priceAmount" to "", "rooms" to "")).andReturn()

        assertEquals("mandate/edit", result.modelAndView?.viewName)
        assertEquals(setOf("priceAmount", "rooms"), errors(result).keys)
        assertEquals("80", answers(result).area)
        verify(mandateClient, never()).update(any(), any())
    }

    @Test
    fun `save - unknown enum - invalid, not a 400`() {
        val result = mvc.perform(edit("movingPeriod" to "SOON", "propertyCategory" to "XYZ")).andReturn()

        assertEquals(200, result.response.status)
        assertEquals(setOf("movingPeriod", "propertyCategory", "propertyType"), errors(result).keys)
    }

    @Test
    fun `save - neighbourhood outside the city`() {
        val result = mvc.perform(edit("neighborhoodIds" to BASTOS.toString())).andReturn()

        assertEquals("mandate/edit", result.modelAndView?.viewName)
        assertEquals("Choisissez des quartiers de la ville sélectionnée.", errors(result)["neighborhoodIds"])
        verify(mandateClient, never()).update(any(), any())
    }

    @Test
    fun `save - server error`() {
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(mandateClient).update(any(), any())

        val result = mvc.perform(edit()).andReturn()

        assertEquals("mandate/edit", result.modelAndView?.viewName)
        assertEquals(
            "Enregistrement impossible pour le moment. Réessayez dans quelques instants.",
            model(result)["error"],
        )
        assertEquals("150 000", answers(result).priceAmount)
    }

    @Test
    fun `edit - not an agent - sign out`() {
        doReturn(null).whenever(currentAgent).get()

        assertEquals("redirect:/login", mvc.perform(get("/mandates/201/edit")).andReturn().modelAndView?.viewName)
        assertEquals("redirect:/login", mvc.perform(edit()).andReturn().modelAndView?.viewName)
    }

    @Test
    fun `the owner verification is shown on an active listing mandate`() {
        doReturn(listingMandate).whenever(mandateClient).get(201)
        doReturn(OwnershipVerification(OwnershipVerificationStatus.VERIFIED)).whenever(mandateClient).ownership(201)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        val section = model(result)["ownershipSection"] as OwnershipSectionView
        assertEquals(OwnershipVerificationStatus.VERIFIED, section.status)
    }

    @Test
    fun `a search mandate never asks for a verdict`() {
        mvc.perform(get("/mandates/201")).andReturn()

        verify(mandateClient, never()).ownership(anyLong())
    }

    @Test
    fun `a closed listing mandate has no section and asks for no verdict`() {
        doReturn(listingMandate.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(201)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertNull(model(result)["ownershipSection"])
        verify(mandateClient, never()).ownership(anyLong())
    }

    @Test
    fun `a failed verdict read only makes the section unavailable`() {
        doReturn(listingMandate).whenever(mandateClient).get(201)
        doThrow(RestClientException("down")).whenever(mandateClient).ownership(201)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        val section = model(result)["ownershipSection"] as OwnershipSectionView
        assertTrue(section.unavailable)
        assertEquals("mandate", result.modelAndView!!.viewName)
    }

    // #516: a listing mandate's Offres reçues, and both mandates under offer.

    private fun receivedSummary(
        status: OfferStatus,
        id: Long = 8010,
        matchId: Long = 9002,
        buyer: String = "Ariane Tchouta",
        closeReason: com.wutsi.ndopify.offer.dto.OfferCloseReason = com.wutsi.ndopify.offer.dto.OfferCloseReason.UNKNOWN,
    ) = OfferSummary(
        id = id,
        number = "OFF-2026-000042",
        mandateId = 204,
        matchId = matchId,
        listingId = 501,
        status = status,
        listingType = ListingType.RENTAL,
        price = Money(235_000, "XAF", PeriodicityType.MONTHLY),
        customerName = buyer,
        buyerSignedAt = date("2026-12-10T09:14:00Z"),
        ownerDecision = when (status) {
            OfferStatus.OWNER_APPROVED -> com.wutsi.ndopify.offer.dto.OfferSignatureDecision.SIGNED
            OfferStatus.OWNER_REFUSED -> com.wutsi.ndopify.offer.dto.OfferSignatureDecision.REFUSED
            else -> com.wutsi.ndopify.offer.dto.OfferSignatureDecision.UNKNOWN
        },
        ownerDecidedAt = if (status == OfferStatus.OWNER_APPROVED || status == OfferStatus.OWNER_REFUSED) {
            date("2026-12-11T10:00:00Z")
        } else {
            null
        },
        modifiedAt = date("2026-12-10T09:14:00Z"),
        closeReason = closeReason,
    )

    @Test
    fun `a published listing gives its received offers to the client cards, not a thread`() {
        publishedListing()
        doReturn(listOf(receivedSummary(OfferStatus.WITH_OWNER, matchId = 9003))).whenever(offerClient)
            .searchByListingMandate(201L)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertNull(model(result)["receivedOfferSection"])
        val proposals = model(result)["listingProposals"] as ProposalsView
        assertEquals(
            "/mandates/201/offers-received/8010?back=/mandates/201%23proposals-title",
            proposals.rows.first { it.matchId == 9003L }.offer?.href,
        )
        verify(offerClient).searchByListingMandate(201L)
        verify(offerClient).search(204L)
        verify(offerClient).search(207L)
    }

    @Test
    fun `AC1 - a closed listing mandate renders no received offers list and reads its offers on the cards`() {
        doReturn(
            APPROVED.copy(
                mandateType = MandateType.LISTING,
                status = MandateStatus.CLOSED,
                closedAt = date("2026-12-22T10:00:00Z"),
            ),
        ).whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.RENTED)).whenever(listingClient).get(501)
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        doReturn(answered)
            .whenever(matchClient).searchByListings(listOf(501), listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED))
        doReturn(ListingViewsTest.SEARCHES).whenever(mandateClient).searchByIds(any(), any())
        doReturn(ListingViewsTest.CUSTOMERS).whenever(customerClient).search(any())
        doReturn(emptyList<VisitSummary>()).whenever(visitClient).searchByListings(any(), any(), any(), any())
        doReturn(listOf(receivedSummary(OfferStatus.OWNER_APPROVED))).whenever(offerClient)
            .searchByListingMandate(201L)
        doReturn(listOf(receivedSummary(OfferStatus.OWNER_APPROVED))).whenever(offerClient)
            .search(204L)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertNull(model(result)["receivedOfferSection"])
        val proposals = model(result)["listingProposals"] as ProposalsView
        assertTrue(proposals.readOnly)
        assertEquals(answered.map { it.id }.sorted(), proposals.rows.map { it.matchId }.sorted())
        assertEquals(listOf("Intéressés", "Sous offre", "Terminés"), proposals.groups.map { it.label })
        assertNotNull(proposals.rows.first { it.matchId == 9002L }.offer)
        verify(offerClient).searchByListingMandate(201L)
        assertNull(model(result)["mandateListing"])
    }

    @Test
    fun `an unreadable received read leaves the cards without offers, never an empty thread`() {
        publishedListing()
        doThrow(ResourceAccessException("down")).whenever(offerClient).searchByListingMandate(201L)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertNull(model(result)["receivedOfferSection"])
        val proposals = model(result)["listingProposals"] as ProposalsView
        assertTrue(proposals.offersUnavailable)
        assertTrue(proposals.rows.all { it.offer == null })
        assertEquals("mandate", result.modelAndView!!.viewName)
        assertEquals(201L, mandate(result).id)
    }

    @Test
    fun `an under-offer search reads its accepted offer and names it`() {
        withMatches()
        doReturn(APPROVED.copy(status = MandateStatus.UNDER_OFFER)).whenever(mandateClient).get(201)
        doReturn(listOf(matchA.copy(status = MatchStatus.ACCEPTED))).whenever(matchClient).search(any(), any(), any())
        doReturn(listOf(receivedSummary(OfferStatus.OWNER_APPROVED, matchId = 9001))).whenever(offerClient).search(201L)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        val view = mandate(result)
        assertEquals(MandateStatus.UNDER_OFFER, view.status)
        assertEquals(MandateRules.Tag("Sous offre", "success"), view.tag)
        assertEquals("OFF-2026-000042", view.mainOffer?.number)
        assertEquals("/offers/8010?back=/mandates/201%23matches-title", view.mainOffer?.href)
        assertEquals(MandateRules.Tag("Acceptée", "success"), view.mainOffer?.tag)
        assertEquals("235K\u00A0FCFA / mois", view.mainOffer?.price)
        assertEquals("accord du propriétaire le 11 déc. 2026", view.mainOffer?.date)
        // #557: the under-offer search keeps its Suivi des correspondances, the accepted offer's card under Sous offre.
        val section = section(result)
        assertEquals(MatchGroup.UNDER_OFFER, section.matches.single().group)
        val offers = model(result)["matchOffers"] as Map<Long, MatchOfferCardView>
        assertFalse(offers.getValue(9001L).reofferable)
    }

    @Test
    fun `an under-offer listing mandate names its accepted offer too`() {
        publishedListing()
        doReturn(listingMandate.copy(status = MandateStatus.UNDER_OFFER)).whenever(mandateClient).get(201)
        doReturn(listOf(receivedSummary(OfferStatus.OWNER_APPROVED))).whenever(offerClient).searchByListingMandate(201L)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertEquals("OFF-2026-000042", mandate(result).mainOffer?.number)
        assertEquals(
            "/mandates/201/offers-received/8010?back=/mandates/201%23proposals-title",
            mandate(result).mainOffer?.href,
        )
    }

    @Test
    fun `a search under offer offers no new offer on its match cards`() {
        val under = APPROVED.copy(status = MandateStatus.UNDER_OFFER)
        doReturn(under).whenever(mandateClient).get(201)
        doReturn(listOf(matchA.copy(status = MatchStatus.ACCEPTED))).whenever(matchClient).search(any(), any(), any())
        doReturn(listOf(listingA, listingB)).whenever(listingClient).searchByIds(any())
        doReturn(listOf(receivedSummary(OfferStatus.OWNER_REFUSED, matchId = 9001))).whenever(offerClient).search(201L)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        val cards = model(result)["matchOffers"] as Map<*, *>
        assertFalse((cards[9001L] as MatchOfferCardView).reofferable)
        // #557: the section is shown, but no card offers a new offer.
        assertEquals(MatchGroup.TO_DO, section(result).matches.single().group)
    }

    @Test
    fun `AC1 - the agent's stop posts the contract and redirects with the result`() {
        doReturn(CONTRACT.copy(autoRenewal = true)).whenever(contractClient).get("c-201")
        doReturn(APPROVED).whenever(mandateClient).get(201)

        val result = mvc.perform(post("/mandates/201/stop-renewal")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals(MandateController.RENEWAL_STOPPED, outcome(result))
        verify(contractClient).stopRenewal("c-201")
    }

    @Test
    fun `AC3 - a refused stop redirects with the failure copy`() {
        doReturn(CONTRACT.copy(autoRenewal = true)).whenever(contractClient).get("c-201")
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doThrow(HttpClientErrorException(HttpStatus.CONFLICT)).whenever(contractClient).stopRenewal("c-201")

        val result = mvc.perform(post("/mandates/201/stop-renewal")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals(MandateController.RENEWAL_STOP_FAILED, outcome(result))
    }

    @Test
    fun `AC3 - a mandate without a contract or no longer active calls nothing`() {
        doReturn(APPROVED.copy(contractId = null)).whenever(mandateClient).get(201)
        assertEquals(
            MandateController.RENEWAL_STOP_FAILED,
            outcome(mvc.perform(post("/mandates/201/stop-renewal")).andReturn()),
        )

        doReturn(APPROVED.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(201)
        val closed = mvc.perform(post("/mandates/201/stop-renewal")).andReturn()
        assertEquals(MandateController.CHANGED, outcome(closed))
        verify(contractClient, never()).stopRenewal(any())
    }

    @Test
    fun `AC1 - stop=1 opens the confirmation only when the renewal can be stopped`() {
        doReturn(CONTRACT.copy(autoRenewal = true)).whenever(contractClient).get("c-201")
        doReturn(APPROVED).whenever(mandateClient).get(201)
        assertEquals(true, model(mvc.perform(get("/mandates/201?stop=1")).andReturn())["stopOpen"])

        doReturn(CONTRACT.copy(autoRenewal = false)).whenever(contractClient).get("c-201")
        assertEquals(false, model(mvc.perform(get("/mandates/201?stop=1")).andReturn())["stopOpen"])
    }

    @Test
    fun `AC1 - a rental listing mandate under offer reads its lease agreement once and sets leaseSection`() {
        doReturn(
            APPROVED.copy(
                mandateType = MandateType.LISTING,
                listingType = ListingType.RENTAL,
                status = MandateStatus.UNDER_OFFER,
            ),
        ).whenever(mandateClient).get(201)
        doReturn(LeaseAgreementViewsTest.EMPTY).whenever(leaseClient).getForMandate(201)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        val section = model(result)["leaseSection"] as LeaseSectionView
        assertNull(section.id)
        assertEquals("/mandates/201/lease-agreement/new", section.createUrl)
        assertEquals("Emmanuel Tchoua", section.ownerName)
        assertEquals("Ariane Tchouta", section.renterName)
        verify(leaseClient).getForMandate(201)
    }

    @Test
    fun `AC1 - the draft lease section points at the agreement page`() {
        doReturn(
            APPROVED.copy(
                mandateType = MandateType.LISTING,
                listingType = ListingType.RENTAL,
                status = MandateStatus.UNDER_OFFER,
            ),
        ).whenever(mandateClient).get(201)
        doReturn(LeaseAgreementViewsTest.DRAFT).whenever(leaseClient).getForMandate(201)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        val section = model(result)["leaseSection"] as LeaseSectionView
        assertEquals("ctr-lease-3014", section.id)
        assertEquals("/mandates/201/lease-agreement/ctr-lease-3014", section.openUrl)
        assertEquals("BAIL-2026-000001", section.number)
        assertEquals(LeaseAgreementViews.DRAFT_TAG, section.tag)
        assertEquals(LeaseAgreementViews.UNSENT_TAG, section.ownerTag)
        assertEquals(LeaseAgreementViews.UNSENT_TAG, section.renterTag)
    }

    @Test
    fun `AC1 - no other mandate type or status reads the lease agreement`() {
        val cases = listOf(
            APPROVED.copy(mandateType = MandateType.LISTING, listingType = ListingType.SALE, status = MandateStatus.UNDER_OFFER),
            APPROVED.copy(mandateType = MandateType.LISTING, listingType = ListingType.RENTAL, status = MandateStatus.APPROVED),
            APPROVED.copy(
                mandateType = MandateType.LISTING,
                listingType = ListingType.RENTAL,
                status = MandateStatus.CLOSED,
                closedAt = date("2026-12-22T10:00:00Z"),
            ),
            APPROVED.copy(
                mandateType = MandateType.LISTING,
                listingType = ListingType.RENTAL,
                status = MandateStatus.CANCELLED,
                closedAt = date("2026-12-22T10:00:00Z"),
            ),
            APPROVED.copy(mandateType = MandateType.SEARCH, listingType = ListingType.RENTAL, status = MandateStatus.UNDER_OFFER),
        )
        for (mandate in cases) {
            doReturn(mandate).whenever(mandateClient).get(201)

            val result = mvc.perform(get("/mandates/201")).andReturn()

            assertEquals("mandate", result.modelAndView?.viewName, mandate.toString())
            assertNull(model(result)["leaseSection"], mandate.toString())
        }
        verify(leaseClient, never()).getForMandate(anyLong())
    }

    @Test
    fun `AC1 - a failed lease agreement read leaves its section out and the page otherwise intact`() {
        doReturn(
            APPROVED.copy(
                mandateType = MandateType.LISTING,
                listingType = ListingType.RENTAL,
                status = MandateStatus.UNDER_OFFER,
            ),
        ).whenever(mandateClient).get(201)
        doThrow(ResourceAccessException("down")).whenever(leaseClient).getForMandate(201)

        val result = mvc.perform(get("/mandates/201")).andReturn()

        assertEquals("mandate", result.modelAndView?.viewName)
        assertNull(model(result)["leaseSection"])
        assertNotNull(model(result)["mandate"])
        assertEquals(201L, mandate(result).id)
        verify(documentClient).search(201)
    }
}
