package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.GetLocationResponse
import com.wutsi.ndopify.refdata.dto.SearchLocationResponse
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.SandboxLocations
import kotlin.test.Test
import kotlin.test.assertEquals

class LocationEndpointsTest : SandboxTest() {
    private fun search(query: String): List<String> =
        rest.getForEntity("/v1/locations?$query", SearchLocationResponse::class.java).body!!.locations.map { it.name }

    @Test
    fun `serves the cities and their neighbourhoods without a token`() {
        assertEquals(listOf("Douala", "Yaoundé"), search("type=CITY&country=CM"))
        assertEquals(listOf("Akwa", "Bonapriso", "Bonanjo"), search("parent-id=${SandboxLocations.DOUALA}"))
        assertEquals(listOf("Bonapriso", "Bonanjo"), search("q=bon"))
        assertEquals(listOf("Bastos"), search("id=${SandboxLocations.BASTOS}&id=1"))
        assertEquals(listOf("Yaoundé", "Akwa"), search("limit=2&offset=1"))
        assertEquals(emptyList(), search("country=FR"))
    }

    @Test
    fun `gets a location by id, and an unknown id is not found`() {
        val found = rest.getForEntity("/v1/locations/${SandboxLocations.YAOUNDE}", GetLocationResponse::class.java)
        assertEquals("Yaoundé", found.body!!.location.name)

        val missing = rest.getForEntity("/v1/locations/1", ErrorResponse::class.java)
        assertEquals(404, missing.statusCode.value())
        assertEquals(ErrorCode.LOCATION_NOT_FOUND, missing.body!!.error.code)
    }
}
