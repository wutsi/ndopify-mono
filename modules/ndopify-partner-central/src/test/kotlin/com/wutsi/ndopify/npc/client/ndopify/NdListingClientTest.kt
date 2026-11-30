package com.wutsi.ndopify.npc.client.ndopify

import com.wutsi.ndopify.listing.dto.GetListingResponse
import com.wutsi.ndopify.listing.dto.ImageStatus
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingCoBrokerage
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.ListingSection
import com.wutsi.ndopify.listing.dto.ListingStats
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.listing.dto.SearchListingCoBrokerageResponse
import com.wutsi.ndopify.listing.dto.SearchListingImageResponse
import com.wutsi.ndopify.listing.dto.SearchListingResponse
import com.wutsi.ndopify.listing.dto.SearchListingStatsResponse
import com.wutsi.ndopify.listing.dto.UpdateListingRequest
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.refdata.dto.Money
import org.hamcrest.Matchers
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NdListingClientTest {
    private lateinit var server: MockRestServiceServer
    private lateinit var client: NdListingClient

    @BeforeEach
    fun setUp() {
        val builder = RestClient.builder()
        server = MockRestServiceServer.bindTo(builder).build()
        client = NdListingClient("http://localhost:8080", builder)
    }

    @Test
    fun create() {
        server.expect(requestTo("http://localhost:8080/v1/listings"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(content().json("""{"mandateId":203}"""))
            .andRespond(withSuccess("""{"listingId":501}""", MediaType.APPLICATION_JSON))

        assertEquals(501L, client.create(203))
        server.verify()
    }

    @Test
    fun `create - conflict`() {
        server.expect(requestTo("http://localhost:8080/v1/listings"))
            .andRespond(withStatus(HttpStatus.CONFLICT))

        assertFailsWith<HttpClientErrorException> { client.create(203) }
    }

    @Test
    fun get() {
        server.expect(requestTo("http://localhost:8080/v1/listings/501"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(
                        GetListingResponse(
                            Listing(id = 501, mandateId = 203, agentId = 20, status = ListingStatus.UNDER_VERIFICATION, version = 3),
                        ),
                    ),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val listing = client.get(501)
        assertEquals(501L, listing.id)
        assertEquals(203L, listing.mandateId)
        assertEquals(20L, listing.agentId)
        assertEquals(ListingStatus.UNDER_VERIFICATION, listing.status)
        assertEquals(3L, listing.version)
        server.verify()
    }

    @Test
    fun findIdByMandate() {
        server.expect(requestTo("http://localhost:8080/v1/listings?mandate-id=203&agent-id=20&limit=1"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(SearchListingResponse(listOf(ListingSummary(id = 501, mandateId = 203)))),
                    MediaType.APPLICATION_JSON,
                ),
            )

        assertEquals(501L, client.findIdByMandate(203, 20))
        server.verify()
    }

    @Test
    fun `findIdByMandate - none`() {
        server.expect(requestTo("http://localhost:8080/v1/listings?mandate-id=203&agent-id=20&limit=1"))
            .andRespond(withSuccess(json(SearchListingResponse()), MediaType.APPLICATION_JSON))

        assertNull(client.findIdByMandate(203, 20))
    }

    @Test
    fun searchByMandates() {
        server.expect(requestTo("http://localhost:8080/v1/listings?mandate-id=203&mandate-id=205&agent-id=20&limit=2"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(SearchListingResponse(listOf(ListingSummary(id = 501, mandateId = 203, status = ListingStatus.DRAFT)))),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val listings = client.searchByMandates(listOf(203, 205), 20)

        assertEquals(listOf(501L), listings.map { it.id })
        assertEquals(ListingStatus.DRAFT, listings[0].status)
        server.verify()
    }

    @Test
    fun searchByAgent() {
        server.expect(
            requestTo("http://localhost:8080/v1/listings?agent-id=30&status=PUBLISHED&limit=3&offset=3"),
        )
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(
                        SearchListingResponse(
                            listings = listOf(ListingSummary(id = 5004, agentId = 30, status = ListingStatus.PUBLISHED)),
                            total = 6,
                        ),
                    ),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val page = client.searchByAgent(30, 3, 3)

        assertEquals(6L, page.total)
        assertEquals(listOf(5004L), page.listings.map { it.id })
        server.verify()
    }

    @Test
    fun searchByIds() {
        server.expect(requestTo("http://localhost:8080/v1/listings?id=3012&id=3044&limit=2"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(SearchListingResponse(listOf(ListingSummary(id = 3012, status = ListingStatus.PUBLISHED)))),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val listings = client.searchByIds(listOf(3012, 3044))

        assertEquals(listOf(3012L), listings.map { it.id })
        server.verify()
    }

    @Test
    fun `searchByIds - no id`() {
        assertEquals(emptyList(), client.searchByIds(emptyList()))
        server.verify()
    }

    @Test
    fun `searchOwnByIds`() {
        server.expect(requestTo("http://localhost:8080/v1/listings?id=501&id=502&agent-id=20&limit=2"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(SearchListingResponse(listOf(ListingSummary(id = 501, status = ListingStatus.RENTED)))),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val listings = client.searchOwnByIds(listOf(501, 502), 20)

        assertEquals(listOf(501L), listings.map { it.id })
        server.verify()
    }

    @Test
    fun `searchOwnByIds - no id`() {
        assertEquals(emptyList(), client.searchOwnByIds(emptyList(), 20))
        server.verify()
    }

    @Test
    fun verify() {
        server.expect(requestTo("http://localhost:8080/v1/listings/501/verify"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess())

        client.verify(501)
        server.verify()
    }

    @Test
    fun images() {
        server.expect(requestTo("http://localhost:8080/v1/listings/501/images"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(
                        SearchListingImageResponse(
                            listOf(ListingImage(id = 1, listingId = 501, url = "https://cdn/1.jpg", status = ImageStatus.REJECTED, errorMessage = "Floue")),
                        ),
                    ),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val images = client.images(501)
        assertEquals(1, images.size)
        assertEquals(ImageStatus.REJECTED, images[0].status)
        assertEquals("Floue", images[0].errorMessage)
        server.verify()
    }

    @Test
    fun update() {
        server.expect(requestTo("http://localhost:8080/v1/listings/501"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(content().json("""{"version":3,"section":"GPS","latitude":4.0335,"longitude":9.6942}"""))
            .andRespond(withSuccess())

        client.update(501, UpdateListingRequest(version = 3, section = ListingSection.GPS, latitude = 4.0335, longitude = 9.6942))
        server.verify()
    }

    @Test
    fun upload() {
        server.expect(requestTo("http://localhost:8080/v1/listings/501/images/upload"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().contentTypeCompatibleWith(MediaType.MULTIPART_FORM_DATA))
            .andExpect(content().string(Matchers.containsString("name=\"multipartFile\"")))
            .andExpect(content().string(Matchers.containsString("filename=\"salon.jpg\"")))
            .andExpect(content().string(Matchers.containsString("Content-Type: image/jpeg")))
            .andRespond(withSuccess())

        client.upload(501, byteArrayOf(1, 2, 3), "image/jpeg", "salon.jpg")
        server.verify()
    }

    @Test
    fun presignImage() {
        server.expect(requestTo("http://localhost:8080/v1/listings/501/images/presign"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().json("""{"contentType":"image/jpeg"}"""))
            .andRespond(
                withSuccess(
                    """{"url":"https://s3.example.com/put","path":"listings/501/images/a.jpg"}""",
                    MediaType.APPLICATION_JSON,
                ),
            )

        val response = client.presignImage(501, "image/jpeg")
        assertEquals("https://s3.example.com/put", response.url)
        assertEquals("listings/501/images/a.jpg", response.path)
        server.verify()
    }

    @Test
    fun `presignImage - local storage`() {
        server.expect(requestTo("http://localhost:8080/v1/listings/501/images/presign"))
            .andRespond(withSuccess("""{"url":null,"path":null}""", MediaType.APPLICATION_JSON))

        val response = client.presignImage(501, "image/png")
        assertNull(response.url)
        assertNull(response.path)
    }

    @Test
    fun attachImage() {
        server.expect(requestTo("http://localhost:8080/v1/listings/501/images/attach"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().json("""{"path":"listings/501/images/a.jpg"}"""))
            .andRespond(withSuccess("""{"imageId":7}""", MediaType.APPLICATION_JSON))

        assertEquals(7L, client.attachImage(501, "listings/501/images/a.jpg").imageId)
        server.verify()
    }

    @Test
    fun deleteImage() {
        server.expect(requestTo("http://localhost:8080/v1/listings/images/7"))
            .andExpect(method(HttpMethod.DELETE))
            .andRespond(withSuccess())

        client.deleteImage(7)
        server.verify()
    }

    @Test
    fun stats() {
        server.expect(requestTo("http://localhost:8080/v1/listings/stats?listing-id=501&listing-id=502"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(SearchListingStatsResponse(listOf(ListingStats(501, 2, 1, 2)))),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val stats = client.stats(listOf(501, 502))

        assertEquals(2, stats[501]?.interested)
        assertNull(stats[502])
        server.verify()
    }

    @Test
    fun `coBrokerage reads several listings in one call, by id`() {
        server.expect(requestTo("http://localhost:8080/v1/listings/co-brokerage?listing-id=501&listing-id=502"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(
                        SearchListingCoBrokerageResponse(
                            listOf(
                                ListingCoBrokerage(501, CoBrokerage(50, Money(150_000, "XAF"), Money(1_500_000, "XAF"))),
                                ListingCoBrokerage(502, CoBrokerage(40)),
                            ),
                        ),
                    ),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val offers = client.coBrokerage(listOf(501, 502))

        assertEquals(50, offers[501]?.rate)
        assertEquals(150_000, offers[501]?.amount?.amount)
        assertEquals(40, offers[502]?.rate)
        server.verify()
    }

    @Test
    fun `coBrokerage of no listing makes no call`() {
        assertTrue(client.coBrokerage(emptyList()).isEmpty())
        server.verify()
    }

    private fun json(value: Any): String = JsonMapper.builder().build().writeValueAsString(value)
}
