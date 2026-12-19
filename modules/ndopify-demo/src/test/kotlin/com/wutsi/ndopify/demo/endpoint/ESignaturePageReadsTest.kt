package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.DemoTest
import com.wutsi.ndopify.demo.world.DemoLocations.BONANJO
import com.wutsi.ndopify.demo.world.DemoLocations.DOUALA
import com.wutsi.ndopify.demo.world.DemoVisitsAndOffers
import com.wutsi.ndopify.demo.world.Personas
import com.wutsi.ndopify.listing.dto.GetListingResponse
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Replays the reads the e-signature portal's pages make for the contract party, each copied from its client (named
 * beside it): every one must answer, none `501` (the not-implemented answer whose log line the demo's terminal would
 * show) and none `401` (which would sign the persona out).
 */
class ESignaturePageReadsTest : DemoTest() {
    @Test
    fun `AC7 - every read of the contract pages answers`() {
        val token = signIn(Personas.CONTRACT_PARTY)

        // SignController.show and sign, for /sign/ctr-3005-mandator and /sign/ctr-3003-mandator
        listOf(
            "/v1/tenants", // NdTenantClient, TenantContext's lookup of the portal's tenant
            "/v1/contracts?contract-party-id=ctr-3005-mandator&limit=1&offset=0", // NdContractClient.search (findContract)
            "/v1/contracts/ctr-3005", // NdContractClient.get (findContract)
            "/v1/contracts?contract-party-id=ctr-3003-mandator&limit=1&offset=0",
            "/v1/contracts/ctr-3003",
        ).forEach { path -> assertAnswered(path, token) }

        // ContractContentClient.fetch: the contract's contentUrl, without a token (the plain contentRestClient)
        assertAnswered("/demo/contracts/ctr-3005.html", null)
    }

    @Test
    fun `AC7 - every read of the offer page answers`() {
        val token = signIn(Personas.CONTRACT_PARTY)

        // OfferSignController.find and build, for /offers/<9002's link>
        listOf(
            "/v1/offers/links/${DemoVisitsAndOffers.SENT_OFFER_LINK}", // NdOfferClient.getByLink
            "/v1/listings/5106", // NdListingClient.get, the property line
            "/v1/locations?id=$BONANJO&id=$DOUALA&limit=2", // NdLocationClient.search, its neighbourhood and city
        ).forEach { path -> assertAnswered(path, token) }

        val listing = get("/v1/listings/5106", token, GetListingResponse::class.java).body!!.listing
        assertNull(listing.latitude)
        assertNull(listing.longitude)
        assertNull(listing.accessDirections)
    }

    private fun assertAnswered(path: String, token: String?) {
        val status = get(path, token, String::class.java).statusCode.value()
        assertTrue(status in 200..299, "$path answered $status")
    }
}
