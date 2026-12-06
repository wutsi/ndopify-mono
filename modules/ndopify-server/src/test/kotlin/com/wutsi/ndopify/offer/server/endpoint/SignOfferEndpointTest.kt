package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.SignOfferRequest
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.dao.OfferSignatureRepository
import com.wutsi.ndopify.offer.server.event.OfferAnswerOutcome
import com.wutsi.ndopify.offer.server.service.OfferHasher
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The buyer signs the offer behind his link, with the evidence the portal saw. Only he may, while it awaits him and
 * before its deadline, on the content he was shown; every refusal writes nothing and publishes nothing.
 */
class SignOfferEndpointTest : AbstractAnswerOfferEndpointTest() {
    @Autowired
    private lateinit var offerDao: OfferRepository

    @Autowired
    private lateinit var signatureDao: OfferSignatureRepository

    @Test
    fun `signs with the evidence`() {
        val before = System.currentTimeMillis()

        val response = sign(LINK, request(contentHash = CONTENT_HASH.uppercase())) // Case-insensitive

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = offerDao.findById(5001).orElseThrow()
        assertEquals(OfferStatus.BUYER_SIGNED, offer.status)

        val signature = signatureDao.findByOfferIdOrderByDecidedAtAsc(5001).single()
        assertEquals(OfferSignatureRole.BUYER, signature.role)
        assertEquals(OfferSignatureDecision.SIGNED, signature.decision)
        assertEquals(100L, signature.partyId)
        assertEquals("Synthetic Customer", signature.legalName)
        assertEquals("customer@example.com", signature.legalEmail)
        assertEquals("192.168.1.10", signature.ipAddress)
        assertEquals("Mozilla/5.0 (iPhone)", signature.userAgent)
        assertTrue(signature.decidedAt.time >= before - 1000)
        assertNull(signature.comment)

        // Recomputable from what's stored: the offer's content hash and the answer, salted
        assertTrue(Regex("[0-9a-f]{32}").matches(signature.signatureSalt!!))
        assertEquals(OfferHasher.signatureHash(signature, offer), signature.signatureHash)

        // The QR code of the public check page, stored under a random name
        val qrCodeUrl = assertNotNull(signature.qrCodeUrl)
        val path = assertNotNull(storage.pathOf(qrCodeUrl))
        assertTrue(Regex("offer/OFF-2026-000100-[0-9a-f]{32}-signature-buyer\\.png").matches(path), path)
        assertNotNull(ImageIO.read(File(dir, path)))

        assertEquals(
            listOf(OfferAnswerOutcome.SIGNED),
            recorder.events.filter { it.offerId == 5001L && it.tenantId == 1L }.map { it.outcome },
        )
    }

    @Test
    fun `the agent is told once`() {
        assertEquals(HttpStatus.OK, sign(LINK, request()).statusCode)
        sign(LINK, request()) // The second tap: refused, nobody told again

        // Agent 20 has no Telegram chat: one e-mail, with the outcome and the link, never a figure
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
        val message = smtp.receivedMessages.single()
        assertEquals("Kim Possible <kim.possible@example.com>", message.allRecipients.single().toString())
        val body = message.content.toString()
        assertTrue(body.contains("Bonne nouvelle")) // ASCII only: the copy is OfferAnsweredMailetTest's
        assertTrue(body.contains("OFF-2026-000100"))
        assertTrue(body.contains("/offers/5001"))
        assertFalse(body.contains("150 000"))
    }

    @Test
    fun `requires the content hash`() {
        assertInvalid(sign(LINK, request(contentHash = "  ")), "contentHash")
    }

    @Test
    fun `rejects a mismatched hash`() {
        assertRefused(sign(LINK, request(contentHash = "b".repeat(64))), HttpStatus.CONFLICT, ErrorCode.OFFER_CONTENT_MISMATCH)
    }

    @Test
    fun `rejects an invalid IP`() {
        assertInvalid(sign(LINK, request(ipAddress = "not-an-ip")), "ipAddress")
        assertInvalid(sign(LINK, request(ipAddress = "")), "ipAddress")
    }

    @Test
    fun `accepts an IPv6 address`() {
        assertEquals(HttpStatus.OK, sign(LINK, request(ipAddress = "2001:db8::1")).statusCode)
    }

    @Test
    fun `rejects a 1025-char user agent`() {
        assertInvalid(sign(LINK, request(userAgent = "x".repeat(1025))), "userAgent")
    }

    @Test
    fun `sign past the deadline is refused`() {
        val response = sign(LINK_PAST_DEADLINE, request())

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_EXPIRED, response.body?.error?.code)
        assertEquals("AWAITING_BUYER", status(5002))
        assertEquals(0, signatureCount(5002))
        assertTrue(recorder.events.isEmpty())
    }

    @Test
    fun `a second sign is refused`() {
        assertEquals(HttpStatus.OK, sign(LINK, request()).statusCode)

        val response = sign(LINK, request())

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_AWAITING_BUYER, response.body?.error?.code)
        assertEquals(1, signatureCount(5001))
        assertEquals(1, recorder.events.size)
    }

    @Test
    fun `sign after a withdrawal is refused`() {
        jdbc.update("UPDATE T_OFFER SET status = 'WITHDRAWN', withdrawn_at = NOW() WHERE id = 5001")

        val response = sign(LINK, request())

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_AWAITING_BUYER, response.body?.error?.code)
        assertEquals("WITHDRAWN", status(5001))
        assertEquals(0, signatureCount(5001))
    }

    @Test
    fun `nobody else signs`() {
        userId = AGENT
        assertRefused(sign(LINK, request()), HttpStatus.FORBIDDEN, ErrorCode.OFFER_ACCESS_DENIED)

        app = ApplicationCode.ADMIN_CONSOLE
        admin = true
        assertRefused(sign(LINK, request()), HttpStatus.FORBIDDEN, ErrorCode.OFFER_ACCESS_DENIED)

        admin = false
        app = ApplicationCode.E_SIGNATURE
        userId = OTHER_CUSTOMER
        assertRefused(sign(LINK, request()), HttpStatus.FORBIDDEN, ErrorCode.OFFER_ACCESS_DENIED)

        userId = BUYER
        app = ApplicationCode.PARTNER_CENTRAL
        assertRefused(sign(LINK, request()), HttpStatus.FORBIDDEN, ErrorCode.OFFER_ACCESS_DENIED)
    }

    @Test
    fun `another tenant`() {
        val response = sign(LINK_OTHER_TENANT, request())

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM T_OFFER_SIGNATURE WHERE offer_id = 5004", Int::class.java))
    }

    @Test
    fun `a draft is not found`() {
        jdbc.update("UPDATE T_OFFER SET status = 'DRAFT' WHERE id = 5001")

        assertRefused(sign(LINK, request()), HttpStatus.NOT_FOUND, ErrorCode.OFFER_NOT_FOUND, expected = "DRAFT")
    }

    @Test
    fun `no token`() {
        anonymousUser = true

        assertRefused(sign(LINK, request()), HttpStatus.UNAUTHORIZED, ErrorCode.AUTH_UNAUTHORIZED)
    }

    private fun request(
        contentHash: String = CONTENT_HASH,
        ipAddress: String = "192.168.1.10",
        userAgent: String? = "Mozilla/5.0 (iPhone)",
    ) = SignOfferRequest(contentHash = contentHash, ipAddress = ipAddress, userAgent = userAgent)

    private fun sign(link: String, request: SignOfferRequest): ResponseEntity<ErrorResponse> =
        rest.postForEntity("/v1/offers/links/$link/sign", request, ErrorResponse::class.java)

    private fun assertInvalid(response: ResponseEntity<ErrorResponse>, parameter: String) {
        assertRefused(response, HttpStatus.BAD_REQUEST, ErrorCode.HTTP_INVALID_PARAMETER)
        assertEquals(parameter, response.body?.error?.parameter?.name)
        assertNull(response.body?.error?.parameter?.value) // Never the value: an IP or a browser string
    }

    // A refusal writes nothing and publishes nothing: the offer still awaits its buyer
    private fun assertRefused(
        response: ResponseEntity<ErrorResponse>,
        httpStatus: HttpStatus,
        code: String,
        expected: String = "AWAITING_BUYER",
    ) {
        assertEquals(httpStatus, response.statusCode)
        assertEquals(code, response.body?.error?.code)
        assertEquals(expected, status(5001))
        assertEquals(0, signatureCount(5001))
        assertTrue(recorder.events.isEmpty())
    }
}
