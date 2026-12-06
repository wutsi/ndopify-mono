package com.wutsi.ndopify.esignature.client.ndopify

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.GetOfferSignatureResponse
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferSignatureCheck
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OwnerRefuseOfferRequest
import com.wutsi.ndopify.offer.dto.RefuseOfferRequest
import com.wutsi.ndopify.offer.dto.SignOfferRequest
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
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.RestClient
import tools.jackson.databind.json.JsonMapper
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class NdOfferClientTest {
    private val json = JsonMapper.builder().build()
    private val linkId = "6f1c2a7e-0b3d-4c8e-9a5f-1b2c3d4e5f60"
    private val hash = "7d06aef8c977154cf1957c1fc783fddc9f9bc787642a9c2a1e28644acb2182dd"
    private lateinit var server: MockRestServiceServer
    private lateinit var client: NdOfferClient

    @BeforeEach
    fun setUp() {
        val builder = RestClient.builder()
        server = MockRestServiceServer.bindTo(builder).build()
        client = NdOfferClient("http://localhost:8080", builder)
    }

    @Test
    fun `get by link`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/links/$linkId"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json.writeValueAsString(
                        GetOfferResponse(Offer(id = 42, status = OfferStatus.AWAITING_BUYER, contentHash = hash)),
                    ),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val offer = client.getByLink(linkId)

        server.verify()
        assertEquals(42, offer?.id)
        assertEquals(OfferStatus.AWAITING_BUYER, offer?.status)
        assertEquals(hash, offer?.contentHash)
    }

    @Test
    fun `get by link - not found is null`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/links/$linkId"))
            .andRespond(withStatus(HttpStatus.NOT_FOUND))

        assertNull(client.getByLink(linkId))
    }

    @Test
    fun `get by link - another party's link is thrown`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/links/$linkId"))
            .andRespond(errorBody(HttpStatus.FORBIDDEN, ErrorCode.OFFER_ACCESS_DENIED))

        assertFailsWith<HttpClientErrorException.Forbidden> { client.getByLink(linkId) }
    }

    @Test
    fun sign() {
        val request = SignOfferRequest(contentHash = hash, ipAddress = "41.202.1.2", userAgent = "Mozilla/5.0")
        server.expect(requestTo("http://localhost:8080/v1/offers/links/$linkId/sign"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().json(json.writeValueAsString(request)))
            .andRespond(withSuccess())

        client.sign(linkId, request)

        server.verify()
    }

    @Test
    fun `sign - conflict is thrown`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/links/$linkId/sign"))
            .andRespond(errorBody(HttpStatus.CONFLICT, ErrorCode.OFFER_NOT_AWAITING_BUYER))

        assertFailsWith<HttpClientErrorException.Conflict> { client.sign(linkId, SignOfferRequest()) }
    }

    @Test
    fun refuse() {
        val request = RefuseOfferRequest(hash, "41.202.1.2", "Mozilla/5.0", "Trop cher")
        server.expect(requestTo("http://localhost:8080/v1/offers/links/$linkId/refuse"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().json(json.writeValueAsString(request)))
            .andRespond(withSuccess())

        client.refuse(linkId, request)

        server.verify()
    }

    @Test
    fun approve() {
        val request = SignOfferRequest(contentHash = hash, ipAddress = "41.202.1.2", userAgent = "Mozilla/5.0")
        server.expect(requestTo("http://localhost:8080/v1/offers/links/$linkId/approve"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().json(json.writeValueAsString(request)))
            .andRespond(withSuccess())

        client.approve(linkId, request)

        server.verify()
    }

    @Test
    fun `approve - conflict is thrown`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/links/$linkId/approve"))
            .andRespond(errorBody(HttpStatus.CONFLICT, ErrorCode.OFFER_NOT_WITH_OWNER))

        assertFailsWith<HttpClientErrorException.Conflict> { client.approve(linkId, SignOfferRequest()) }
    }

    @Test
    fun `refuse by owner`() {
        val request = OwnerRefuseOfferRequest(hash, "41.202.1.2", "Mozilla/5.0", OfferRefusalReason.PRICE, "Trop cher")
        server.expect(requestTo("http://localhost:8080/v1/offers/links/$linkId/refuse-owner"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().json(json.writeValueAsString(request)))
            .andRespond(withSuccess())

        client.refuseByOwner(linkId, request)

        server.verify()
    }

    @Test
    fun `refuse by owner - conflict is thrown`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/links/$linkId/refuse-owner"))
            .andRespond(errorBody(HttpStatus.CONFLICT, ErrorCode.OFFER_CONTENT_MISMATCH))

        assertFailsWith<HttpClientErrorException.Conflict> { client.refuseByOwner(linkId, OwnerRefuseOfferRequest()) }
    }

    @Test
    fun `get signature`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/42/signatures/$hash"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json.writeValueAsString(
                        GetOfferSignatureResponse(OfferSignatureCheck("OFF-2026-000042", "Sandrine Eboa", Date(1_000))),
                    ),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val check = client.getSignature(42, hash)

        assertEquals("OFF-2026-000042", check?.offerNumber)
        assertEquals("Sandrine Eboa", check?.legalName)
        assertEquals(1_000L, check?.signedAt?.time)
    }

    @Test
    fun `get signature - only the server's not found is null`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/42/signatures/$hash"))
            .andRespond(errorBody(HttpStatus.NOT_FOUND, ErrorCode.OFFER_SIGNATURE_NOT_FOUND))

        assertNull(client.getSignature(42, hash))
    }

    @Test
    fun `get signature - any other 404 is thrown`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/42/signatures/$hash"))
            .andRespond(errorBody(HttpStatus.NOT_FOUND, ErrorCode.OFFER_NOT_FOUND))

        assertFailsWith<HttpClientErrorException.NotFound> { client.getSignature(42, hash) }
    }

    @Test
    fun `get signature - a 404 without a body is thrown`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/42/signatures/$hash"))
            .andRespond(withStatus(HttpStatus.NOT_FOUND))

        assertFailsWith<HttpClientErrorException.NotFound> { client.getSignature(42, hash) }
    }

    @Test
    fun `get signature - a server error is thrown`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/42/signatures/$hash"))
            .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR))

        assertFailsWith<HttpServerErrorException> { client.getSignature(42, hash) }
    }

    private fun errorBody(status: HttpStatus, code: String) =
        withStatus(status)
            .contentType(MediaType.APPLICATION_JSON)
            .body(json.writeValueAsString(ErrorResponse(Error(code = code))))
}
