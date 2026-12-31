package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.Personas
import com.wutsi.ndopify.sandbox.world.SandboxLocations.AKWA
import com.wutsi.ndopify.sandbox.world.SandboxLocations.BONANJO
import com.wutsi.ndopify.sandbox.world.SandboxLocations.BONAPRISO
import com.wutsi.ndopify.sandbox.world.SandboxLocations.DOUALA
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Replays the reads Partner Central's pages make for the busy agent, each copied from its client (named beside it):
 * none may answer `501`, the not-implemented answer whose log line the sandbox's terminal would show.
 */
class MandatePageReadsTest : SandboxTest() {
    private val since = Instant.now().minus(30, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS)

    @Test
    fun `AC6 - every read of an approved mandate's page answers`() {
        val token = signIn(Personas.BUSY_AGENT)

        // MandateController.render for the APPROVED sale listing 3002
        val sale = listOf(
            "/v1/mandates/3002", // NdMandateClient.get
            "/v1/mandates/3002/documents", // NdMandateDocumentClient.search
            "/v1/mandates/3002/ownership", // NdMandateClient.ownership (a LISTING in MandateRules.ACTIVE)
            "/v1/offers?listing-mandate-id=3002&limit=100", // NdOfferClient.searchByListingMandate
            "/v1/listings?mandate-id=3002&agent-id=1003&limit=1", // NdListingClient.findIdByMandate
            "/v1/mandates/3002/co-brokerage", // NdMandateClient.coBrokerage (a LISTING)
            "/v1/contracts/ctr-3002", // NdContractClient.get
            "/v1/customers/2002", // NdCustomerClient.get
            "/v1/assignments?mandate-id=3002&status=ACCEPTED", // NdAssignmentClient.accepted
            "/v1/locations?id=$DOUALA&id=$AKWA", // NdLocationClient, through the page's sector lookup
            "/v1/listings/5002", // NdListingClient.get, the listing card
            "/v1/listings/5002/images", // NdListingClient.images, the card's hero
        )
        // MandateController.render for the APPROVED rental search 3003 (MatchRules.tracked and matched)
        val rental = listOf(
            "/v1/mandates/3003", // NdMandateClient.get
            "/v1/mandates/3003/documents", // NdMandateDocumentClient.search
            // NdMatchClient.search, MatchRules.SEARCHED
            "/v1/matches?mandate-id=3003&status=ACCEPTED&status=ACTIVE&status=SHORTLISTED&status=PROPOSED" +
                "&status=EXPIRED&status=REJECTED&status=DISMISSED&limit=100",
            // NdVisitClient.search, VisitRules.COUNTED
            "/v1/visits?agent-id=1003&mandate-id=3003&status=REQUESTED&status=CONFIRMED&status=CHECKED_IN" +
                "&status=COMPLETED&limit=20",
            "/v1/mandates/stats?mandate-id=3003", // NdMandateClient.stats
            "/v1/offers?mandate-id=3003&limit=100", // NdOfferClient.search
            "/v1/contracts/ctr-3003", // NdContractClient.get
            "/v1/customers/2003", // NdCustomerClient.get
            "/v1/assignments?mandate-id=3003&status=ACCEPTED", // NdAssignmentClient.accepted
            "/v1/listings?id=5101&id=5102&id=5103&id=5004&id=5104&agent-id=1003&limit=5", // NdListingClient.searchOwnByIds
            "/v1/listings?id=5101&id=5102&id=5103&id=5004&id=5104&limit=5", // NdListingClient.searchByIds
            // NdListingClient.coBrokerage, the co-brokerage matches' listings
            "/v1/listings/co-brokerage?listing-id=5101&listing-id=5102&listing-id=5103&listing-id=5104",
            "/v1/agents/1004", // NdAgentClient.get, the co-brokerage listings' agent
        )

        (sale + rental).forEach { path -> assertAnswered(path, token) }
    }

    @Test
    fun `AC6 - every read of the new rental's page answers`() {
        val token = signIn(Personas.BUSY_AGENT)

        // MandateController.render for the APPROVED rental listing 3004 and its PUBLISHED listing
        listOf(
            "/v1/mandates/3004", // NdMandateClient.get
            "/v1/mandates/3004/documents", // NdMandateDocumentClient.search
            "/v1/mandates/3004/ownership", // NdMandateClient.ownership
            "/v1/offers?listing-mandate-id=3004&limit=100", // NdOfferClient.searchByListingMandate
            "/v1/listings?mandate-id=3004&agent-id=1003&limit=1", // NdListingClient.findIdByMandate
            "/v1/mandates/3004/co-brokerage", // NdMandateClient.coBrokerage
            "/v1/contracts/ctr-3004", // NdContractClient.get
            "/v1/customers/2004", // NdCustomerClient.get
            "/v1/assignments?mandate-id=3004&status=ACCEPTED", // NdAssignmentClient.accepted
            "/v1/listings/5004", // NdListingClient.get
            "/v1/listings/5004/images", // NdListingClient.images
            "/v1/listings/stats?listing-id=5004", // NdListingClient.stats, a PUBLISHED listing
            // MandateDealCandidates.clients: NdMatchClient.searchByListings (MatchRules.SENT), the searches, their customers
            "/v1/matches?listing-id=5004&status=PROPOSED&status=ACCEPTED&status=REJECTED&status=EXPIRED&limit=100",
            "/v1/mandates?id=3003&agent-id=1003&limit=1", // NdMandateClient.searchByIds
            "/v1/customers?id=2003&limit=1", // NdCustomerClient.search
            // NdVisitClient.searchByListings, VisitRules.COUNTED
            "/v1/visits?agent-id=1003&status=REQUESTED&status=CONFIRMED&status=CHECKED_IN&status=COMPLETED" +
                "&listing-id=5004&limit=100",
            "/v1/visits/co-brokerage?listing-id=5004", // NdVisitClient.coBrokerageOnListing
            "/v1/locations?id=$DOUALA&id=$BONANJO", // NdLocationClient
        ).forEach { path -> assertAnswered(path, token) }
    }

    @Test
    fun `AC2 - every read of the Espace agent answers for the busy agent`() {
        val token = signIn(Personas.BUSY_AGENT)

        // HomeController.show
        listOf(
            "/v1/agents/me", // NdAgentClient.me
            "/v1/assignments?agent-id=1003&status=PENDING", // NdAssignmentClient.pending
            "/v1/mandates?offered-to=1003", // NdMandateClient.offered
            // NdMandateClient.active, MandateRules.ACTIVE
            "/v1/mandates?agent-id=1003&status=ASSIGNED&status=PENDING_APPROVAL&status=APPROVED&status=UNDER_OFFER" +
                "&limit=100",
            // NdMandateClient.ended, MandateRules.ENDED
            "/v1/mandates?agent-id=1003&status=CLOSED&status=CANCELLED&closed-from=$since&limit=100",
            // NdListingClient.searchByMandates
            "/v1/listings?mandate-id=3002&mandate-id=3003&mandate-id=3004&agent-id=1003&limit=3",
            "/v1/mandates/stats?mandate-id=3002&mandate-id=3003&mandate-id=3004", // NdMandateClient.stats
            "/v1/listings/stats?listing-id=5004", // NdListingClient.stats, the PUBLISHED listings
            "/v1/offers/home?agent-id=1003", // NdOfferClient.home
            // NdCustomerClient.search, HomeController.loadMandateCustomers
            "/v1/customers?id=2002&id=2003&id=2004&limit=3",
            // NdVisitClient.search, VisitRules.HOME
            "/v1/visits?agent-id=1003&status=REQUESTED&status=CONFIRMED&status=CHECKED_IN&status=EXPIRED" +
                "&status=COMPLETED&ended-from=$since&limit=20",
            "/v1/visits/co-brokerage", // NdVisitClient.coBrokerage
            "/v1/locations?id=$DOUALA&id=$AKWA&id=$BONAPRISO&id=$BONANJO", // NdLocationClient
        ).forEach { path -> assertAnswered(path, token) }
    }

    @Test
    fun `AC3 - the pending assignment's mandate page answers after an accept`() {
        val token = signIn(Personas.BUSY_AGENT)

        // MandateController for the PENDING_ASSIGNMENT mandate 3001: the mandate is the only required read, the others
        // answer the server's 403 to the agent it is only offered to, which the page tolerates.
        assertEquals(200, get("/v1/mandates/3001", token, String::class.java).statusCode.value())
        listOf(
            "/v1/mandates/3001/documents",
            "/v1/customers/2001",
            "/v1/assignments?mandate-id=3001&status=ACCEPTED",
        ).forEach { path -> assertAnswered(path, token) }
    }

    @Test
    fun `AC7 - Partner Central's pages showing the new entities answer`() {
        val token = signIn(Personas.BUSY_AGENT)

        // HomeController.show, Mes mandats with the purchase search 3005
        val home = listOf(
            // NdMandateClient.active: MandateRules.ACTIVE
            "/v1/mandates?agent-id=1003&status=ASSIGNED&status=PENDING_APPROVAL&status=APPROVED&status=UNDER_OFFER&limit=100",
            "/v1/mandates/stats?mandate-id=3005&mandate-id=3003&mandate-id=3002&mandate-id=3004", // NdMandateClient.stats
            "/v1/customers?id=2003&id=2002&id=2004&limit=3", // NdCustomerClient.search
            "/v1/offers/home?agent-id=1003", // NdOfferClient.home: 9002 and 9001
            "/v1/listings?id=5106&id=5101&limit=2", // NdListingClient.searchByIds, the sent offers' listings
        )
        // MandateController.render for the PENDING_APPROVAL purchase search 3005
        val purchase = listOf(
            "/v1/mandates/3005", // NdMandateClient.get
            "/v1/mandates/3005/documents", // NdMandateDocumentClient.search
            "/v1/contracts/ctr-3005", // NdContractClient.get
            "/v1/customers/2003", // NdCustomerClient.get
            "/v1/assignments?mandate-id=3005&status=ACCEPTED", // NdAssignmentClient.accepted
            "/v1/mandates/stats?mandate-id=3005", // NdMandateClient.stats
            "/v1/offers?mandate-id=3005&limit=100", // NdOfferClient.search
            "/v1/locations?id=$DOUALA&id=$AKWA", // NdLocationClient, the page's sector lookup
        )
        // MandateController.render for 3003, its matches now with 6007 on 5106
        val rental = listOf(
            "/v1/matches?mandate-id=3003&status=ACCEPTED&status=ACTIVE&status=SHORTLISTED&status=PROPOSED" +
                "&status=EXPIRED&status=REJECTED&status=DISMISSED&limit=100", // NdMatchClient.search
            "/v1/listings?id=5101&id=5106&id=5102&id=5103&id=5004&id=5104&agent-id=1003&limit=6", // searchOwnByIds
            "/v1/listings?id=5101&id=5106&id=5102&id=5103&id=5004&id=5104&limit=6", // NdListingClient.searchByIds
            "/v1/listings/co-brokerage?listing-id=5101&listing-id=5106&listing-id=5102&listing-id=5103&listing-id=5104",
            "/v1/offers?mandate-id=3003&limit=100", // NdOfferClient.search: 9002 and 9001
            "/v1/mandates/stats?mandate-id=3003", // NdMandateClient.stats
        )
        // OfferController.show for the sent offer 9002
        val offer = listOf(
            "/v1/offers/9002", // NdOfferClient.get
            "/v1/mandates/3003", // NdMandateClient.get
            "/v1/matches/6007", // NdMatchClient.get
            "/v1/listings/5106", // NdListingClient.get
            "/v1/listings/5106/images", // NdListingClient.images
            "/v1/customers/2003", // NdCustomerClient.get
            "/v1/agents/1004", // NdAgentClient.get, the seller's agent row
            "/v1/locations?id=$DOUALA&id=$BONANJO", // NdLocationClient, the property's place
        )

        (home + purchase + rental + offer).forEach { path -> assertAnswered(path, token) }
    }

    @Test
    fun `AC8 - every read of the two lease mandates' pages answers`() {
        val token = signIn(Personas.BUSY_AGENT)

        // MandateController.render and the Lease agreement pages for the rental listings 3013 (empty), 3014 (draft),
        // the 4 lease states (3017-3020) and 3025 (cancelled)
        val reads = listOf(
            3013L to 5113L,
            3014L to 5114L,
            3017L to 5117L,
            3018L to 5118L,
            3019L to 5119L,
            3020L to 5120L,
            3025L to 5121L,
        ).flatMap { (mandateId, listingId) ->
            val contractId = "ctr-$mandateId"
            listOf(
                "/v1/mandates/$mandateId", // NdMandateClient.get
                "/v1/mandates/$mandateId/documents", // NdMandateDocumentClient.search
                "/v1/mandates/$mandateId/ownership", // NdMandateClient.ownership
                "/v1/offers?listing-mandate-id=$mandateId&limit=100", // NdOfferClient.searchByListingMandate
                "/v1/listings?mandate-id=$mandateId&agent-id=1003&limit=1", // NdListingClient.findIdByMandate
                "/v1/mandates/$mandateId/co-brokerage", // NdMandateClient.coBrokerage
                "/v1/contracts/$contractId", // NdContractClient.get
                "/v1/customers/2004", // NdCustomerClient.get
                "/v1/assignments?mandate-id=$mandateId&status=ACCEPTED", // NdAssignmentClient.accepted
                "/v1/mandates/$mandateId/lease-agreement", // NdLeaseAgreementClient.getForMandate
                "/v1/listings/$listingId", // NdListingClient.get
                "/v1/listings/$listingId/images", // NdListingClient.images
                "/v1/listings/stats?listing-id=$listingId", // NdListingClient.stats
                "/v1/mandates/stats?mandate-id=$mandateId", // NdMandateClient.stats
                "/v1/locations?id=$DOUALA&id=$BONANJO", // NdLocationClient
            )
        }
        (reads + listOf(
            "/v1/lease-agreements/ctr-lease-3014",
            "/v1/lease-agreements/ctr-lease-3017",
            "/v1/lease-agreements/ctr-lease-3018",
            "/v1/lease-agreements/ctr-lease-3019",
            "/v1/lease-agreements/ctr-lease-3020",
            "/v1/lease-agreements/ctr-lease-3025",
        )).forEach { path ->
            assertAnswered(path, token)
        }
    }

    @Test
    fun `AC5 - every read of a closed mandate's page answers`() {
        val token = signIn(Personas.BUSY_AGENT)

        // MandateController.render for the CLOSED search mandates 3027 (sale) and 3033 (rental)
        val searches = listOf(3027L to "ctr-3027", 3033L to "ctr-3033").flatMap { (mandateId, contractId) ->
            val offerId = if (mandateId == 3027L) 9010L else 9013L
            listOf(
                "/v1/mandates/$mandateId", // NdMandateClient.get
                "/v1/mandates/$mandateId/documents", // NdMandateDocumentClient.search
                "/v1/contracts/$contractId", // NdContractClient.get
                "/v1/customers/2005", // NdCustomerClient.get
                "/v1/assignments?mandate-id=$mandateId&status=ACCEPTED", // NdAssignmentClient.accepted
                "/v1/offers/$offerId", // NdOfferClient.get, the deal's Offer
            )
        }
        // MandateController.render for the CLOSED listing mandates 3028, 3029 and 3031
        val listings = listOf(
            Triple(3028L, 5122L, "ctr-3028"),
            Triple(3029L, 5123L, "ctr-3029"),
            Triple(3031L, 5124L, null),
        ).flatMap { (mandateId, listingId, contractId) ->
            val customerId = if (mandateId == 3028L) 2002L else 2004L
            val offerId = when (mandateId) {
                3028L -> 9010L
                3029L -> 9011L
                else -> 9012L
            }
            val searchId = when (mandateId) {
                3028L -> 3027L
                3029L -> 3030L
                else -> 3032L
            }
            val searchCustomerId = if (mandateId == 3028L) 2005L else 2003L
            listOf(
                "/v1/mandates/$mandateId", // NdMandateClient.get
                "/v1/mandates/$mandateId/documents", // NdMandateDocumentClient.search
                "/v1/customers/$customerId", // NdCustomerClient.get
                "/v1/assignments?mandate-id=$mandateId&status=ACCEPTED", // NdAssignmentClient.accepted
                "/v1/offers/$offerId", // NdOfferClient.get, the deal's Offer
                "/v1/mandates/$mandateId/co-brokerage", // NdMandateClient.coBrokerage
                "/v1/offers?listing-mandate-id=$mandateId&limit=100", // NdOfferClient.searchByListingMandate
                "/v1/listings?mandate-id=$mandateId&agent-id=1003&limit=1", // NdListingClient.findIdByMandate
                "/v1/listings/$listingId", // NdListingClient.get
                "/v1/listings/$listingId/images", // NdListingClient.images
                "/v1/listings/stats?listing-id=$listingId", // NdListingClient.stats
                "/v1/matches?listing-id=$listingId&status=ACCEPTED&status=REJECTED&limit=100", // descendants
                "/v1/mandates?id=$searchId&agent-id=1003&limit=1", // NdMandateClient.searchByIds
                "/v1/customers?id=$searchCustomerId&limit=1", // NdCustomerClient.search
                "/v1/visits?agent-id=1003&status=REQUESTED&status=CONFIRMED&status=CHECKED_IN&status=COMPLETED" +
                    "&listing-id=$listingId&limit=100",
                "/v1/visits/co-brokerage?listing-id=$listingId", // NdVisitClient.coBrokerageOnListing
            ) + listOfNotNull(contractId?.let { "/v1/contracts/$it" })
        }
        val home = listOf(
            "/v1/mandates?agent-id=1003&status=CLOSED&status=CANCELLED&closed-from=$since&limit=100",
        )
        val locations = listOf(
            "/v1/locations?id=$DOUALA&id=$AKWA&id=$BONANJO&id=$BONAPRISO",
        )

        (searches + listings + home + locations).forEach { path -> assertAnswered(path, token) }
    }

    private fun assertAnswered(path: String, token: String) {
        val status = get(path, token, String::class.java).statusCode.value()
        assertTrue(status != 501 && status < 500, "$path answered $status")
    }
}
