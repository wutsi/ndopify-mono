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
import org.jsoup.Jsoup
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
    companion object {
        const val LINK_COBROKERAGE = "00000000-0000-4000-8000-000000005005"
    }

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
        assertEquals(OfferStatus.WITH_OWNER, offer.status)
        assertNotNull(offer.transmittedAt)
        assertNull(offer.forwardedAt)
        assertNotNull(offer.ownerDeadline)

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
        assertEquals(listOf(5001L), handedOffRecorder.events.map { it.offerId })
        assertTrue(handedOffRecorder.events.single { it.offerId == 5001L }.toOwner)
    }

    @Test
    fun `the search agent hears the answer, the listing agent the transmission and the owner his link`() {
        assertEquals(HttpStatus.OK, sign(LINK_COBROKERAGE, request()).statusCode)
        sign(LINK_COBROKERAGE, request()) // The second tap: refused, nobody told again

        assertTrue(smtp.waitForIncomingEmail(5000, 3), "A, B and the owner should be told")
        assertFalse(smtp.waitForIncomingEmail(1000, 4), "only three emails expected")
        val answered = smtp.receivedMessages.single { it.allRecipients.single().toString().contains("kim.possible") }
        assertTrue(answered.content.toString().contains("Bonne nouvelle")) // ASCII only: the answered copy
        val handedOff = smtp.receivedMessages.single { it.allRecipients.single().toString().contains("john.doe") }
        // The mail body is HTML: decode it before matching the accented copy
        val handedOffText = Jsoup.parse(handedOff.content.toString()).text()
        assertTrue(handedOffText.contains("Elle a été transmise à votre propriétaire"))
        assertTrue(handedOff.content.toString().contains("/mandates/22/offers-received/5005"))
        assertFalse(handedOff.content.toString().contains("170 000"))
        val owner = smtp.receivedMessages.single { it.allRecipients.single().toString().contains("cobroker.owner") }
        assertTrue(owner.content.toString().contains("https://sign.ndopify.com/offers/"))
        // The owner is granted the e-signature portal, exactly as B's manual transmit does
        assertOwnerMaySignIn("cobroker.owner@example.com", 104L)
    }

    @Test
    fun `own inventory transmits to the owner like any other offer`() {
        assertEquals(HttpStatus.OK, sign(LINK, request()).statusCode)

        val offer = offerDao.findById(5001).orElseThrow()
        assertEquals(OfferStatus.WITH_OWNER, offer.status)
        assertNotNull(offer.transmittedAt)
        assertNull(offer.forwardedAt)
        // A is also the listing's agent: the answer and the hand-off reach her, and the owner gets his link
        assertTrue(smtp.waitForIncomingEmail(5000, 3), "the answer, the hand-off and the owner's link expected")
        assertTrue(
            smtp.receivedMessages.any { it.allRecipients.single().toString().contains("customer@example.com") },
            "the owner is e-mailed the offer's link",
        )
    }

    @Test
    fun `an unapproved search mandate leaves the offer buyer-signed`() {
        jdbc.update("UPDATE T_MANDATE SET status = 'CLOSED' WHERE id = 1")

        assertEquals(HttpStatus.OK, sign(LINK, request()).statusCode)

        assertEquals("BUYER_SIGNED", status(5001))
        assertEquals(1, signatureCount(5001))
        assertTrue(handedOffRecorder.events.isEmpty())
        assertFalse(
            smtp.receivedMessages.any { it.allRecipients.single().toString().contains("customer@example.com") },
            "a failed hand-off never e-mails the owner",
        )
    }

    @Test
    fun `an unapproved listing mandate leaves the offer buyer-signed`() {
        jdbc.update("UPDATE T_MANDATE SET status = 'CLOSED' WHERE id = 15")

        assertEquals(HttpStatus.OK, sign(LINK, request()).statusCode)

        assertEquals("BUYER_SIGNED", status(5001))
        assertEquals(1, signatureCount(5001))
        assertTrue(handedOffRecorder.events.isEmpty())
        assertFalse(
            smtp.receivedMessages.any { it.allRecipients.single().toString().contains("customer@example.com") },
            "a failed hand-off never e-mails the owner",
        )
    }

    @Test
    fun `an unpublished listing leaves the offer buyer-signed`() {
        jdbc.update("UPDATE T_LISTING SET status = 'RENTED' WHERE id = 107")

        assertEquals(HttpStatus.OK, sign(LINK, request()).statusCode)

        assertEquals("BUYER_SIGNED", status(5001))
        assertEquals(1, signatureCount(5001))
        assertTrue(handedOffRecorder.events.isEmpty())
        assertFalse(
            smtp.receivedMessages.any { it.allRecipients.single().toString().contains("customer@example.com") },
            "a failed hand-off never e-mails the owner",
        )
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
        assertEquals(1, handedOffRecorder.events.size)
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
