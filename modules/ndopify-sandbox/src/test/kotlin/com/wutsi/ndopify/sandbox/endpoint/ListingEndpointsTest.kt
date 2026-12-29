package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.agent.dto.GetAgentResponse
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.GetListingResponse
import com.wutsi.ndopify.listing.dto.ImageStatus
import com.wutsi.ndopify.listing.dto.ListingStats
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.SearchListingCoBrokerageResponse
import com.wutsi.ndopify.listing.dto.SearchListingImageResponse
import com.wutsi.ndopify.listing.dto.SearchListingResponse
import com.wutsi.ndopify.listing.dto.SearchListingStatsResponse
import com.wutsi.ndopify.mandate.dto.SearchMandateResponse
import com.wutsi.ndopify.match.dto.SearchMatchResponse
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.Personas
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListingEndpointsTest : SandboxTest() {
    @Test
    fun `AC2 - the busy agent reads its listing to fix`() {
        val token = signIn(Personas.BUSY_AGENT)

        val listing = get("/v1/listings/5002", token, GetListingResponse::class.java).body!!.listing
        assertEquals(ListingStatus.DRAFT, listing.status)
        assertEquals(listOf(ErrorCode.LISTING_NOT_ENOUGH_IMAGES, ErrorCode.LISTING_OUTSIDE_NEIGHBORHOOD), listing.errorCodes)
        assertNotNull(listing.latitude)

        val images = get("/v1/listings/5002/images", token, SearchListingImageResponse::class.java).body!!.images
        assertEquals(2, images.size)

        // NdListingClient.findIdByMandate
        val found = get("/v1/listings?mandate-id=3002&agent-id=1003&limit=1", token, SearchListingResponse::class.java)
        assertEquals(listOf(5002L), found.body!!.listings.map { it.id })
    }

    @Test
    fun `AC3 - the busy agent reads its published listing`() {
        val token = signIn(Personas.BUSY_AGENT)

        val listing = get("/v1/listings/5004", token, GetListingResponse::class.java).body!!.listing
        assertEquals(ListingStatus.PUBLISHED, listing.status)
        assertNotNull(listing.latitude)
        assertNotNull(listing.accessDirections)
        assertEquals(5, get("/v1/listings/5004/images", token, SearchListingImageResponse::class.java).body!!.images.size)

        val stats = get("/v1/listings/stats?listing-id=5004", token, SearchListingStatsResponse::class.java).body!!.stats
        assertEquals(listOf(5004L), stats.map { it.listingId })
    }

    @Test
    fun `AC3 - the own listing's activity counts its interested customers and their visits`() {
        val token = signIn(Personas.BUSY_AGENT)

        val stats = get("/v1/listings/stats?listing-id=5004", token, SearchListingStatsResponse::class.java).body!!.stats
        assertEquals(listOf(ListingStats(listingId = 5004, interested = 2, upcomingVisits = 2)), stats)
    }

    @Test
    fun `AC1 - Mes mandats reads the listings of the signed listing mandates`() {
        val token = signIn(Personas.BUSY_AGENT)

        // NdListingClient.searchByMandates, for the approved mandates of HomeController.show
        val response = get(
            "/v1/listings?mandate-id=3002&mandate-id=3003&mandate-id=3004&agent-id=1003&limit=3",
            token,
            SearchListingResponse::class.java,
        ).body!!
        assertEquals(mapOf(5004L to ListingStatus.PUBLISHED, 5002L to ListingStatus.DRAFT), response.listings.associate { it.id to it.status })
        assertEquals(listOf(3004L, 3002L), response.listings.map { it.mandateId })
        assertEquals(2, response.total)
    }

    @Test
    fun `AC6 - another agent's listing, read by the busy agent`() {
        val token = signIn(Personas.BUSY_AGENT)

        val listing = get("/v1/listings/5101", token, GetListingResponse::class.java).body!!.listing
        assertEquals(ListingStatus.PUBLISHED, listing.status)
        assertEquals(1004L, listing.agentId)
        assertNull(listing.latitude)
        assertNull(listing.longitude)
        assertNull(listing.accessDirections)

        val images = get("/v1/listings/5101/images", token, SearchListingImageResponse::class.java).body!!.images
        assertEquals(5, images.size)
        assertTrue(images.all { it.status == ImageStatus.VERIFIED })

        val offers = get("/v1/listings/co-brokerage?listing-id=5101", token, SearchListingCoBrokerageResponse::class.java)
        val share = offers.body!!.offers.single()
        assertEquals(5101L, share.listingId)
        assertEquals(50, share.coBrokerage.rate)
        assertNotNull(share.coBrokerage.amount)

        val agent = get("/v1/agents/1004", token, GetAgentResponse::class.java).body!!.agent
        assertEquals("Jean Collègue (démo)", "${agent.party.firstName} ${agent.party.lastName}")
    }

    @Test
    fun `AC7 - nobody else reads the draft`() {
        val token = signIn(Personas.NEW_AGENT)

        listOf("/v1/listings/5002", "/v1/listings/5002/images").forEach { path ->
            val response = get(path, token, ErrorResponse::class.java)
            assertEquals(404, response.statusCode.value(), path)
            assertEquals(ErrorCode.LISTING_NOT_FOUND, response.body!!.error.code, path)
        }

        val asked = get("/v1/listings?agent-id=1003&status=DRAFT", token, SearchListingResponse::class.java).body!!
        assertEquals(listOf(5121L, 5120L, 5119L, 5118L, 5117L, 5114L, 5113L, 5004L), asked.listings.map { it.id })
        assertEquals(
            SearchListingResponse(),
            get("/v1/listings?mandate-id=3002&agent-id=1003", token, SearchListingResponse::class.java).body,
        )
        val all = get("/v1/listings?limit=100", token, SearchListingResponse::class.java).body!!
        assertTrue(all.listings.all { it.status == ListingStatus.PUBLISHED })
        assertTrue(all.listings.none { it.id == 5002L })

        val published = get("/v1/listings/5004", token, GetListingResponse::class.java).body!!.listing
        assertEquals(ListingStatus.PUBLISHED, published.status)
        assertNull(published.latitude)
        assertNull(published.accessDirections)
        val images = get("/v1/listings/5004/images?status=REJECTED", token, SearchListingImageResponse::class.java)
        assertTrue(images.body!!.images.all { it.status == ImageStatus.VERIFIED })

        assertError(token, "/v1/listings/stats?listing-id=5004", 403, ErrorCode.HTTP_ACCESS_DENIED)
        assertError(token, "/v1/listings/stats?listing-id=9", 404, ErrorCode.LISTING_NOT_FOUND)
        assertError(token, "/v1/listings/9", 404, ErrorCode.LISTING_NOT_FOUND)
        assertError(token, "/v1/listings/co-brokerage", 400, ErrorCode.HTTP_MISSING_PARAMETER)
        assertError(token, "/v1/listings/co-brokerage?listing-id=9", 404, ErrorCode.LISTING_NOT_FOUND)
        assertError(token, "/v1/listings/co-brokerage?listing-id=5002", 404, ErrorCode.LISTING_NOT_FOUND)
        // The listing itself is public (AC9 of #772); its stats still need a token
        assertEquals(401, get("/v1/listings/stats?listing-id=5004", null, String::class.java).statusCode.value())
    }

    @Test
    fun `AC7 - the busy agent's draft stays hidden from the rejected agent too`() {
        val token = signIn(Personas.REJECTED_AGENT)

        assertError(token, "/v1/listings/5002", 404, ErrorCode.LISTING_NOT_FOUND)
    }

    @Test
    fun `AC7 - the empty personas own no listing`() {
        mapOf(Personas.NEW_AGENT to 1001L, Personas.REJECTED_AGENT to 1002L).forEach { (persona, id) ->
            val token = signIn(persona)
            listOf(
                "/v1/listings?agent-id=$id",
                "/v1/listings?agent-id=$id&status=PUBLISHED&limit=20&offset=0", // NdListingClient.searchByAgent
            ).forEach { path ->
                assertEquals(SearchListingResponse(), get(path, token, SearchListingResponse::class.java).body, path)
            }
        }
    }

    private fun assertError(token: String, path: String, status: Int, code: String) {
        val response = get(path, token, ErrorResponse::class.java)
        assertEquals(status, response.statusCode.value(), path)
        assertEquals(code, response.body!!.error.code, path)
    }

    @Test
    fun `AC3 - AC4 - AC5 - the sale, under-offer, sold and rented listings are read without a token`() {
        val statuses = (5107L..5110L).associateWith { id ->
            val listing = get("/v1/listings/$id", null, GetListingResponse::class.java)
            assertEquals(200, listing.statusCode.value(), "$id")
            assertNull(listing.body!!.listing.accessDirections, "$id")
            assertNull(listing.body!!.listing.latitude, "$id")
            assertNull(listing.body!!.listing.longitude, "$id")
            val images = get("/v1/listings/$id/images", null, SearchListingImageResponse::class.java)
            assertEquals(200, images.statusCode.value(), "$id")
            assertEquals(5, images.body!!.images.size, "$id")
            listing.body!!.listing.status to listing.body!!.listing.underOffer
        }
        assertEquals(
            mapOf(
                5107L to (ListingStatus.PUBLISHED to false),
                5108L to (ListingStatus.PUBLISHED to true),
                5109L to (ListingStatus.SOLD to false),
                5110L to (ListingStatus.RENTED to false),
            ),
            statuses,
        )
    }

    @Test
    fun `AC10 - the new listings reach no busy-agent read`() {
        val token = signIn(Personas.BUSY_AGENT)
        val newListings = (5107L..5110L).toSet()
        val newMandates = (3107L..3110L).toSet()

        val own = get("/v1/listings?agent-id=1003&limit=100", token, SearchListingResponse::class.java).body!!
        assertTrue(own.listings.none { it.id in newListings }, "${own.listings.map { it.id }}")

        val mandates = get("/v1/mandates?limit=100", token, SearchMandateResponse::class.java).body!!
        assertTrue(mandates.mandates.none { it.id in newMandates }, "${mandates.mandates.map { it.id }}")
        val offered = get("/v1/mandates?offered-to=1003&limit=100", token, SearchMandateResponse::class.java).body!!
        assertTrue(offered.mandates.none { it.id in newMandates })

        val matches = get("/v1/matches?mandate-id=3003&limit=100", token, SearchMatchResponse::class.java).body!!
        assertTrue(matches.matches.none { it.listingId in newListings })

        newMandates.forEach { id ->
            assertEquals(403, get("/v1/mandates/$id", token, String::class.java).statusCode.value(), "$id")
        }
    }
}
