package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.DemoTest
import com.wutsi.ndopify.demo.world.DemoLocations
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.GetLocationResponse
import com.wutsi.ndopify.refdata.dto.SearchLocationResponse
import kotlin.test.Test
import kotlin.test.assertEquals

class LocationEndpointsTest : DemoTest() {
    private fun search(query: String): List<String> =
        rest.getForEntity("/v1/locations?$query", SearchLocationResponse::class.java).body!!.locations.map { it.name }

    @Test
    fun `serves the cities and their neighbourhoods without a token`() {
        assertEquals(listOf("Douala", "Yaoundé"), search("type=CITY&country=CM"))
        assertEquals(listOf("Akwa", "Bonapriso", "Bonanjo"), search("parent-id=${DemoLocations.DOUALA}"))
        assertEquals(listOf("Bonapriso", "Bonanjo"), search("q=bon"))
        assertEquals(listOf("Bastos"), search("id=${DemoLocations.BASTOS}&id=1"))
        assertEquals(listOf("Yaoundé", "Akwa"), search("limit=2&offset=1"))
        assertEquals(emptyList(), search("country=FR"))
    }

    @Test
    fun `gets a location by id, and an unknown id is not found`() {
        val found = rest.getForEntity("/v1/locations/${DemoLocations.YAOUNDE}", GetLocationResponse::class.java)
        assertEquals("Yaoundé", found.body!!.location.name)

        val missing = rest.getForEntity("/v1/locations/1", ErrorResponse::class.java)
        assertEquals(404, missing.statusCode.value())
        assertEquals(ErrorCode.LOCATION_NOT_FOUND, missing.body!!.error.code)
    }
}
