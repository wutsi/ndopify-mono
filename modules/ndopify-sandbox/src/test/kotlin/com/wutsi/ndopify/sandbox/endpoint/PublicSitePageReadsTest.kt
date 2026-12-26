package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.agent.dto.CreateAgentRequest
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.refdata.dto.SearchLocationResponse
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.SandboxListings
import com.wutsi.ndopify.sandbox.world.SandboxLocations.AKWA
import com.wutsi.ndopify.sandbox.world.SandboxLocations.BONANJO
import com.wutsi.ndopify.sandbox.world.SandboxLocations.DOUALA
import com.wutsi.ndopify.sandbox.world.SandboxTenant
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Replays, without a token and with the tenant header the web apps send, the server calls of the public site's pages
 * and of Partner Central's public wizards, each copied from its client (named beside it): none may answer `401`, `404`
 * or the `501` whose not-implemented line the sandbox's terminal would show.
 */
class PublicSitePageReadsTest : SandboxTest() {
    @Test
    fun `AC2 - AC3 - AC4 - AC5 - every read of a public listing's page answers`() {
        assertAnswered(HttpMethod.GET, "/v1/tenants?active=true") // NdTenantClient.search, the tenant from the URL

        // ListingController.index: NdListingClient.get and images, then NdLocationClient.search (city and quartier)
        val publicListings = listOf(SandboxListings.LETTING_LISTING) + SandboxListings.OTHER_LISTINGS + SandboxListings.PUBLIC_SITE_LISTINGS
        publicListings.forEach { id ->
            assertAnswered(HttpMethod.GET, "/v1/listings/$id")
            assertAnswered(HttpMethod.GET, "/v1/listings/$id/images")
        }
        assertAnswered(HttpMethod.GET, "/v1/locations?id=$DOUALA&id=$BONANJO&limit=2")
    }

    @Test
    fun `AC6 - the listing's interest form answers`() {
        assertAnswered(HttpMethod.GET, "/v1/listings/5101") // ListingController.interest reads the listing once
        assertAnswered(HttpMethod.POST, "/v1/mandates", mandate(MandateType.SEARCH, ListingType.RENTAL, 5101L)) // NdMandateClient.create
    }

    @Test
    fun `AC7 - every read of the mandate wizards answers`() {
        // The sector step: join.js / the wizards' city and quartier pickers through LocationController.search
        assertAnswered(HttpMethod.GET, "/v1/locations?q=dou&type=CITY&country=CM&limit=10&offset=0")
        val neighborhoods = "/v1/locations?parent-id=$DOUALA&type=NEIGHBORHOOD&country=CM&limit=50&offset=0"
        assertAnswered(HttpMethod.GET, neighborhoods)
        val names = call(HttpMethod.GET, neighborhoods, null, SearchLocationResponse::class.java).body!!.locations.map { it.name }
        assertEquals(setOf("Akwa", "Bonanjo", "Bonapriso"), names.toSet())

        // SectorValidator.locations (NdLocationClient.locations), then NdMandateClient.create for each wizard
        assertAnswered(HttpMethod.GET, "/v1/locations?id=$DOUALA&id=$AKWA&limit=2&offset=0")
        assertAnswered(HttpMethod.POST, "/v1/mandates", mandate(MandateType.SEARCH, ListingType.RENTAL)) // Trouver un bien
        assertAnswered(HttpMethod.POST, "/v1/mandates", mandate(MandateType.LISTING, ListingType.SALE)) // Proposer un bien
    }

    @Test
    fun `AC8 - every read of the join wizard answers`() {
        assertAnswered(HttpMethod.GET, "/v1/locations?q=dou&type=CITY&country=CM&limit=10&offset=0")
        assertAnswered(HttpMethod.GET, "/v1/locations?id=$DOUALA&id=$BONANJO&limit=2&offset=0") // SectorValidator
        val agent = CreateAgentRequest(
            firstName = "Nouvel",
            lastName = "Agent (démo)",
            email = "nouvel.agent@demo.invalid",
            whatsappNumber = "+237699000009",
            mobileMoneyNumber = "+237699000009",
            cityId = DOUALA,
            neighborhoodIds = listOf(BONANJO),
        )
        assertAnswered(HttpMethod.POST, "/v1/agents", agent) // NdAgentClient.create
    }

    private fun mandate(type: MandateType, listingType: ListingType, originListingId: Long? = null) = CreateMandateRequest(
        mandateType = type,
        listingType = listingType,
        originListingId = originListingId,
        cityId = DOUALA,
        neighbourhoodIds = listOf(BONANJO),
        movingPeriod = MovingPeriod.WITHIN_1_MONTH,
        firstName = "Visiteur",
        lastName = "(démo)",
        email = "visiteur@demo.invalid",
        whatsappNumber = "+237699000009",
    )

    private fun <T : Any> call(method: HttpMethod, path: String, body: Any?, type: Class<T>) =
        rest.exchange(path, method, HttpEntity(body, HttpHeaders().apply { set("X-Tenant-ID", "${SandboxTenant.ID}") }), type)

    private fun assertAnswered(method: HttpMethod, path: String, body: Any? = null) {
        val status = call(method, path, body, String::class.java).statusCode.value()
        assertTrue(status in 200..299, "$method $path answered $status")
    }
}
