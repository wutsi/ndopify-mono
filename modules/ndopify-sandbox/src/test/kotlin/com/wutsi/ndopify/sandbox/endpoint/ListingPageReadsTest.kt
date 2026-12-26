package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.Personas
import com.wutsi.ndopify.sandbox.world.SandboxLocations.AKWA
import com.wutsi.ndopify.sandbox.world.SandboxLocations.BONANJO
import com.wutsi.ndopify.sandbox.world.SandboxLocations.DOUALA
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Replays the reads Partner Central's listing pages make for the busy agent, each copied from its client (named beside
 * it): none may answer `501`, the not-implemented answer whose log line the sandbox's terminal would show.
 */
class ListingPageReadsTest : SandboxTest() {
    @Test
    fun `AC2 - every read of the listing to fix's pages answers`() {
        val token = signIn(Personas.BUSY_AGENT)

        listOf(
            // ListingController.show (PublishedListingAccess.load: the owner's)
            "/v1/listings/5002", // NdListingClient.get
            "/v1/listings/5002/images", // NdListingClient.images
            "/v1/locations?id=$DOUALA&id=$AKWA", // NdLocationClient, the listing's place
            // ListingSectionController.show, each section, and ListingPhotoController.show
            "/v1/mandates/3002", // NdMandateClient.get, the listing's mandate
            "/v1/locations?parent-id=$DOUALA&type=NEIGHBORHOOD&limit=100", // NdLocationClient.search, the city's quartiers
        ).forEach { path -> assertAnswered(path, token) }
    }

    @Test
    fun `AC3 - every read of the published listing's page answers`() {
        val token = signIn(Personas.BUSY_AGENT)

        listOf(
            "/v1/listings/5004", // NdListingClient.get
            "/v1/listings/5004/images", // NdListingClient.images
            "/v1/listings/stats?listing-id=5004", // NdListingClient.stats, the owner's PUBLISHED listing
            "/v1/locations?id=$DOUALA&id=$BONANJO", // NdLocationClient
        ).forEach { path -> assertAnswered(path, token) }
    }

    @Test
    fun `AC6 - every read of another agent's listing page answers`() {
        val token = signIn(Personas.BUSY_AGENT)

        // ListingController.show for /listings/5101?match=6001, PublishedListingAccess's reads included
        listOf(
            "/v1/listings/5101", // NdListingClient.get
            "/v1/matches/6001", // NdMatchClient.get, the ?match= hint
            "/v1/mandates/3003", // NdMandateClient.get, the match's search
            "/v1/listings/5101/images", // NdListingClient.images
            "/v1/listings/co-brokerage?listing-id=5101", // NdListingClient.coBrokerage
            "/v1/agents/1004", // NdAgentClient.get, the listing's agent card
            "/v1/locations?id=$DOUALA&id=$BONANJO", // NdLocationClient
        ).forEach { path -> assertAnswered(path, token) }
    }

    private fun assertAnswered(path: String, token: String) {
        val status = get(path, token, String::class.java).statusCode.value()
        assertTrue(status in 200..299, "$path answered $status")
    }
}
