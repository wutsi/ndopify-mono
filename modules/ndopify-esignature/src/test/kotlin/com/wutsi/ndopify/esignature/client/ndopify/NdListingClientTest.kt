package com.wutsi.ndopify.esignature.client.ndopify

import com.wutsi.ndopify.listing.dto.GetListingResponse
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.PropertyType
import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class NdListingClientTest {
    private val json = JsonMapper.builder().build()

    @Test
    fun get() {
        val builder = RestClient.builder()
        val server = MockRestServiceServer.bindTo(builder).build()
        server.expect(requestTo("http://localhost:8080/v1/listings/9008"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json.writeValueAsString(GetListingResponse(Listing(id = 9008, propertyType = PropertyType.APARTMENT))),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val listing = NdListingClient("http://localhost:8080", builder).get(9008)

        assertEquals(9008, listing.id)
        assertEquals(PropertyType.APARTMENT, listing.propertyType)
    }

    @Test
    fun `get - not found is thrown`() {
        val builder = RestClient.builder()
        val server = MockRestServiceServer.bindTo(builder).build()
        server.expect(requestTo("http://localhost:8080/v1/listings/9008")).andRespond(withStatus(HttpStatus.NOT_FOUND))

        assertFailsWith<HttpClientErrorException.NotFound> { NdListingClient("http://localhost:8080", builder).get(9008) }
    }
}
