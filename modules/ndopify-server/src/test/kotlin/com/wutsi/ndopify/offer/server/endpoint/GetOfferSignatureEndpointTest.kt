package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.GetOfferSignatureResponse
import org.springframework.http.HttpStatus
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * The public check of a buyer's signature, opened from its QR code: no token, the tenant from the header. Only the
 * offer's number, the signer and when; never the terms.
 */
class GetOfferSignatureEndpointTest : AbstractAnswerOfferEndpointTest() {
    private val hash = "b".repeat(64) // Offer 5003's

    @BeforeTest
    fun anonymous() {
        anonymousUser = true
    }

    @Test
    fun `returns the check without a token`() {
        val response = rest.getForEntity("/v1/offers/5003/signatures/$hash", GetOfferSignatureResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val signature = response.body!!.signature
        assertEquals("OFF-2026-000102", signature.offerNumber)
        assertEquals("Synthetic Customer", signature.legalName)
        assertEquals(
            Date.from(LocalDateTime.of(2026, 1, 11, 9, 30).toInstant(ZoneOffset.UTC)),
            signature.signedAt,
        )
    }

    @Test
    fun `never carries the terms nor the evidence`() {
        val body = rest.getForEntity("/v1/offers/5003/signatures/$hash", String::class.java).body!!

        listOf("170000", "Offre agent 30", "192.168.1.10", "Mozilla", "customer@example.com", "0123456789abcdef")
            .forEach { text -> assertFalse(body.contains(text), text) }
    }

    @Test
    fun `an upper-case hash is the same`() {
        val response = rest.getForEntity("/v1/offers/5003/signatures/${hash.uppercase()}", GetOfferSignatureResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
    }

    @Test
    fun `a refusal has no check`() {
        jdbc.update("UPDATE T_OFFER_SIGNATURE SET decision = 'REFUSED' WHERE id = 1")

        assertNotFound(5003, hash)
    }

    @Test
    fun `an unknown hash`() {
        assertNotFound(5003, "d".repeat(64))
    }

    @Test
    fun `another offer's hash`() {
        assertNotFound(5001, hash)
    }

    @Test
    fun `another tenant`() {
        assertNotFound(5004, "c".repeat(64))
    }

    private fun assertNotFound(offerId: Long, hash: String) {
        val response = rest.getForEntity("/v1/offers/$offerId/signatures/$hash", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_SIGNATURE_NOT_FOUND, response.body?.error?.code)
    }
}
