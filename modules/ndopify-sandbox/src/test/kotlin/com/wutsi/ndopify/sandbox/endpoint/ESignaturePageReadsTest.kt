package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.listing.dto.GetListingResponse
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.Personas
import com.wutsi.ndopify.sandbox.world.SandboxLocations.BONANJO
import com.wutsi.ndopify.sandbox.world.SandboxLocations.DOUALA
import com.wutsi.ndopify.sandbox.world.SandboxVisitsAndOffers
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Replays the reads the e-signature portal's pages make for the contract party, each copied from its client (named
 * beside it): every one must answer, none `501` (the not-implemented answer whose log line the sandbox's terminal would
 * show) and none `401` (which would sign the persona out).
 */
class ESignaturePageReadsTest : SandboxTest() {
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
        assertAnswered("/sandbox/contracts/ctr-3005.html", null)
    }

    @Test
    fun `AC9 - every read of the lease contract pages answers`() {
        val token = signIn(Personas.CONTRACT_PARTY)

        listOf(
            "/v1/contracts?contract-party-id=ctr-lease-3017-renter&limit=1&offset=0", // NdContractClient.search
            "/v1/contracts/ctr-lease-3017", // NdContractClient.get
            "/v1/contracts?contract-party-id=ctr-lease-3019-renter&limit=1&offset=0", // already signed
            "/v1/contracts/ctr-lease-3019",
            "/v1/contracts?contract-party-id=ctr-lease-3025-renter&limit=1&offset=0", // cancelled (#936)
            "/v1/contracts/ctr-lease-3025",
            "/sandbox/contracts/ctr-lease-3017.html", // ContractContentClient.fetch
            "/sandbox/contracts/ctr-lease-3018.html",
            "/sandbox/contracts/ctr-lease-3019.html",
            "/sandbox/contracts/ctr-lease-3020.html",
            "/sandbox/contracts/ctr-lease-3019-signed.pdf",
        ).forEach { path -> assertAnswered(path, if (path.startsWith("/sandbox/")) null else token) }
    }

    @Test
    fun `AC7 - every read of the offer page answers`() {
        val token = signIn(Personas.CONTRACT_PARTY)

        // OfferSignController.find and build, for /offers/<9002's link>
        listOf(
            "/v1/offers/links/${SandboxVisitsAndOffers.SENT_OFFER_LINK}", // NdOfferClient.getByLink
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
