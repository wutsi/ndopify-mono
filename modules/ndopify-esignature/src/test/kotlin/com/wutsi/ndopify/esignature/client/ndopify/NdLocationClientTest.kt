package com.wutsi.ndopify.esignature.client.ndopify

import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.SearchLocationResponse
import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals

class NdLocationClientTest {
    private val json = JsonMapper.builder().build()

    @Test
    fun `search locations`() {
        val builder = RestClient.builder()
        val server = MockRestServiceServer.bindTo(builder).build()
        server.expect(requestTo("http://localhost:8080/v1/locations?id=11&id=22&limit=2"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json.writeValueAsString(
                        SearchLocationResponse(listOf(Location(id = 11, name = "Bonapriso"), Location(id = 22, name = "Douala"))),
                    ),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val locations = NdLocationClient("http://localhost:8080", builder).search(listOf(11, 22))

        assertEquals(listOf("Bonapriso", "Douala"), locations.map { it.name })
    }
}
