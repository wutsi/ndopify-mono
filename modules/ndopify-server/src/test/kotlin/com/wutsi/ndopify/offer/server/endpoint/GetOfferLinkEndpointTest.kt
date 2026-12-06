package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import org.springframework.http.HttpStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The buyer reads the frozen offer behind his link; nobody else does, and no tenant reads another's. */
class GetOfferLinkEndpointTest : AbstractAnswerOfferEndpointTest() {
    @Test
    fun `returns the frozen offer to its buyer`() {
        val response = rest.getForEntity("/v1/offers/links/$LINK", GetOfferResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = response.body!!.offer
        assertEquals(5001L, offer.id)
        assertEquals("OFF-2026-000100", offer.number)
        assertEquals(OfferStatus.AWAITING_BUYER, offer.status)
        assertEquals(150000L, offer.price.amount)
        assertEquals("Offre synthetique", offer.comment)
        assertEquals("Synthetic Customer", offer.customerName)
        assertEquals(CONTENT_HASH, offer.contentHash)
        assertEquals(107L, offer.listingId)
        assertTrue(offer.documentIds.isEmpty())
        assertTrue(offer.signatures.isEmpty())

        // The snapshot, never the live documents (1001 and 1002 are announced, the snapshot froze a single one)
        assertEquals(listOf(DocumentType.PAY_SLIP), offer.documents.map { it.type })
        assertEquals("500000", offer.documents[0].fields.single { it.key == "grossSalary" }.value)
    }

    @Test
    fun `past the deadline is expired`() {
        val response = rest.getForEntity("/v1/offers/links/$LINK_PAST_DEADLINE", GetOfferResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(OfferStatus.EXPIRED, response.body!!.offer.status)
        assertEquals("AWAITING_BUYER", status(5002)) // Read only: the job expires it
    }

    @Test
    fun `a signed offer carries its proof`() {
        val response = rest.getForEntity("/v1/offers/links/$LINK_SIGNED", GetOfferResponse::class.java)

        val offer = response.body!!.offer
        assertEquals(OfferStatus.BUYER_SIGNED, offer.status)
        val signature = offer.signatures.single()
        assertEquals(OfferSignatureRole.BUYER, signature.role)
        assertEquals(OfferSignatureDecision.SIGNED, signature.decision)
        assertEquals("Synthetic Customer", signature.legalName)
        assertEquals("b".repeat(64), signature.signatureHash)
        assertEquals("https://storage.example.com/offer/qr-5003.png", signature.qrCodeUrl)
        assertEquals("https://sign.ndopify.com/verify/offers/5003/${"b".repeat(64)}", signature.verifyUrl)
        assertNull(signature.comment)
    }

    @Test
    fun `never carries`() {
        listOf(LINK, LINK_SIGNED).forEach { link ->
            val body = rest.getForEntity("/v1/offers/links/$link", String::class.java).body!!

            listOf(
                "\"documentIds\":[1",
                "email",
                "phone",
                "\"path\"",
                "\"pages\"",
                "ipAddress",
                "192.168.1.10",
                "userAgent",
                "Mozilla",
                "salt",
                "0123456789abcdef0123456789abcdef",
            ).forEach { text -> assertFalse(body.contains(text), "$link: $text") }
        }
    }

    @Test
    fun `refuses another party`() {
        userId = OTHER_CUSTOMER

        assertDenied()
    }

    @Test
    fun `refuses the agent`() {
        userId = AGENT

        assertDenied()
    }

    @Test
    fun `refuses an admin`() {
        userId = AGENT
        app = ApplicationCode.ADMIN_CONSOLE
        admin = true

        assertDenied()
    }

    @Test
    fun `refuses a partner-central token`() {
        app = ApplicationCode.PARTNER_CENTRAL

        assertDenied()
    }

    @Test
    fun `refuses an anonymous caller`() {
        anonymousUser = true

        val response = rest.getForEntity("/v1/offers/links/$LINK", ErrorResponse::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
    }

    @Test
    fun `a draft link is not found`() {
        jdbc.update("UPDATE T_OFFER SET status = 'DRAFT' WHERE id = 5001")

        assertNotFound(LINK)
    }

    @Test
    fun `an unknown link is not found`() {
        assertNotFound("00000000-0000-4000-8000-000000009999")
    }

    @Test
    fun `another tenant`() {
        assertNotFound(LINK_OTHER_TENANT)
    }

    private fun assertDenied() {
        val response = rest.getForEntity("/v1/offers/links/$LINK", String::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertTrue(response.body!!.contains(ErrorCode.OFFER_ACCESS_DENIED))
        assertFalse(response.body!!.contains("OFF-2026")) // No offer data
    }

    private fun assertNotFound(link: String) {
        val response = rest.getForEntity("/v1/offers/links/$link", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
    }
}
