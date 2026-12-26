package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import com.wutsi.ndopify.offer.dto.SearchOfferResponse
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.Personas
import com.wutsi.ndopify.sandbox.world.SandboxLocations.AKWA
import com.wutsi.ndopify.sandbox.world.SandboxLocations.BONANJO
import com.wutsi.ndopify.sandbox.world.SandboxLocations.BONAPRISO
import com.wutsi.ndopify.sandbox.world.SandboxLocations.DOUALA
import com.wutsi.ndopify.visit.dto.SearchVisitResponse
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Replays the reads Partner Central's pages make for the busy agent's visit and draft offer, each copied from its
 * client (named beside it): every one must answer, none `501`, the not-implemented answer whose log line the sandbox's
 * terminal would show. The pages tolerate a failed secondary read, so only these replays catch a missing route.
 */
class VisitOfferPageReadsTest : SandboxTest() {
    private val since = Instant.now().minus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS)

    @Test
    fun `AC6 - every read of the Espace agent answers`() {
        val token = signIn(Personas.BUSY_AGENT)

        // HomeController.show, the visits and offers blocks
        // NdVisitClient.search, VisitRules.HOME and HomeController.VISITS_LIMIT
        val visits = "/v1/visits?agent-id=1003&status=REQUESTED&status=CONFIRMED&status=CHECKED_IN&status=EXPIRED" +
            "&status=COMPLETED&ended-from=$since&limit=100"
        val offers = "/v1/offers/home?agent-id=1003" // NdOfferClient.home
        listOf(
            visits,
            offers,
            "/v1/listings?id=5101&limit=1", // NdListingClient.searchByIds, the visits' and the offers' listings
            "/v1/customers?id=2003&limit=1", // NdCustomerClient.search, the visits' customers
            "/v1/agents/1004", // NdAgentClient.get, VisitAgents.ofVisits: the co-brokerage listing's agent
            "/v1/visits/co-brokerage", // NdVisitClient.coBrokerage
            "/v1/mandates/stats?mandate-id=3002&mandate-id=3003&mandate-id=3004", // NdMandateClient.stats
        ).forEach { path -> assertAnswered(path, token) }

        assertEquals(5, get(visits, token, SearchVisitResponse::class.java).body!!.visits.size)
        assertEquals(2, get(offers, token, SearchAgentOffersResponse::class.java).body!!.sent.size)
    }

    @Test
    fun `AC6 - every read of the rental search's page answers`() {
        val token = signIn(Personas.BUSY_AGENT)

        // MandateController.render for 3003
        val offers = "/v1/offers?mandate-id=3003&limit=100" // NdOfferClient.search
        // NdVisitClient.search, VisitRules.COUNTED
        val visits = "/v1/visits?agent-id=1003&mandate-id=3003&status=REQUESTED&status=CONFIRMED&status=CHECKED_IN" +
            "&status=COMPLETED&limit=20"
        listOf(
            offers,
            visits,
            "/v1/listings?id=5101&limit=1", // NdListingClient.searchByIds, MandateController.loadVisitListings
            "/v1/agents/1004", // NdAgentClient.get, VisitAgents.ofVisits
            "/v1/mandates/stats?mandate-id=3003", // NdMandateClient.stats
            "/v1/mandates/3003/documents", // NdMandateDocumentClient.search
            // MandateVisitController.schedulable: NdMatchClient.search (ACCEPTED), NdVisitClient.searchByMatches
            // (VisitRules.OPEN) and NdListingClient.searchByIds
            "/v1/matches?mandate-id=3003&status=ACCEPTED&limit=100",
            "/v1/visits?agent-id=1003&match-id=6001&status=REQUESTED&status=CONFIRMED&status=CHECKED_IN&limit=20",
        ).forEach { path -> assertAnswered(path, token) }

        assertEquals(2, get(offers, token, SearchOfferResponse::class.java).body!!.offers.size)
        assertEquals(3, get(visits, token, SearchVisitResponse::class.java).body!!.visits.size)
    }

    @Test
    fun `AC6 - every read of the visit page answers`() {
        val token = signIn(Personas.BUSY_AGENT)

        // VisitController.show for 8001
        listOf(
            "/v1/visits/8001", // NdVisitClient.get
            "/v1/listings/5101", // NdListingClient.get
            "/v1/listings/5101/images", // NdListingClient.images
            "/v1/agents/1004", // NdAgentClient.get, the listing's agent card
            "/v1/customers/2003", // NdCustomerClient.get
            "/v1/locations?id=$DOUALA&id=$BONANJO", // NdLocationClient, the listing's place
        ).forEach { path -> assertAnswered(path, token) }
    }

    @Test
    fun `AC6 - every read of the draft's page and edit page answers`() {
        val token = signIn(Personas.BUSY_AGENT)

        // OfferController.show and edit for 9001
        listOf(
            "/v1/offers/9001", // NdOfferClient.get
            "/v1/mandates/3003", // NdMandateClient.get
            "/v1/matches/6001", // NdMatchClient.get
            "/v1/listings/5101", // NdListingClient.get
            "/v1/mandates/3003/documents", // NdMandateDocumentClient.search, the edit form's documents (Q6: empty)
            "/v1/customers/2003", // NdCustomerClient.get, OfferController.customerName
            "/v1/agents/1004", // NdAgentClient.get, the seller's agent row
            "/v1/locations?id=$DOUALA&id=$BONANJO", // NdLocationClient, the property's place
        ).forEach { path -> assertAnswered(path, token) }
    }

    @Test
    fun `AC1 AC3 AC4 - every read of the requested visits' cards and pages answers`() {
        val token = signIn(Personas.BUSY_AGENT)

        val listings = listOf("5101", "5111", "5112")
        val both = listOf(8002L to 5111L, 8003L to 5112L)
        val shared = listOf(
            "/v1/listings?" + listings.joinToString("&") { "id=$it" } + "&limit=3", // NdListingClient.searchByIds
            "/v1/listings/co-brokerage?listing-id=5111&listing-id=5112", // NdListingClient.coBrokerage, the match cards
            "/v1/customers/2003", // NdCustomerClient.get, VisitController.schedule's confirmation text
            "/v1/agents/1004", // NdAgentClient.get, the listing's agent card
            "/v1/locations?id=$DOUALA&id=$BONAPRISO&id=$AKWA", // NdLocationClient, the cards' places
        )
        val pages = both.flatMap { (visit, listing) ->
            listOf(
                "/v1/visits/$visit", // NdVisitClient.get
                "/v1/listings/$listing", // NdListingClient.get
                "/v1/listings/$listing/images", // NdListingClient.images
            )
        }
        (shared + pages).forEach { path -> assertAnswered(path, token) }
    }

    @Test
    fun `AC5 - every read of the own listing's visits, searches and customers answers`() {
        val token = signIn(Personas.BUSY_AGENT)

        val customers = listOf(3006L to 2005L, 3007L to 2006L).flatMap { (mandate, customer) ->
            listOf(
                "/v1/mandates/$mandate", // NdMandateClient.get
                "/v1/mandates/$mandate/documents", // NdMandateDocumentClient.search
                "/v1/contracts/ctr-$mandate", // NdContractClient.get, the mandate page's contract
                "/v1/customers/$customer", // NdCustomerClient.get
                "/v1/matches?mandate-id=$mandate&status=ACCEPTED&limit=100", // NdMatchClient.search
            )
        }
        val pages = listOf(
            "/v1/visits/8004", // NdVisitClient.get
            "/v1/visits/8005",
            "/v1/listings/5004", // NdListingClient.get
            "/v1/listings/5004/images", // NdListingClient.images
            "/v1/listings/stats?listing-id=5004", // NdListingClient.stats
            "/v1/visits/co-brokerage?listing-id=5004", // NdVisitClient.coBrokerageOnListing
        )
        (customers + pages).forEach { path -> assertAnswered(path, token) }
    }

    private fun assertAnswered(path: String, token: String) {
        val status = get(path, token, String::class.java).statusCode.value()
        assertTrue(status in 200..299, "$path answered $status")
    }
}
