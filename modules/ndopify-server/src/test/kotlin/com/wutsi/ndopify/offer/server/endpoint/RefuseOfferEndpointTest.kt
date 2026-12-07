package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.RefuseOfferRequest
import com.wutsi.ndopify.offer.dto.SignOfferRequest
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.dao.OfferSignatureRepository
import com.wutsi.ndopify.offer.server.event.OfferAnswerOutcome
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The buyer refuses the offer behind his link, with his optional *Précisions*: the offer is closed. Only he may, as
 * for a signature; every refusal of the request writes nothing and publishes nothing.
 */
class RefuseOfferEndpointTest : AbstractAnswerOfferEndpointTest() {
    @Autowired
    private lateinit var offerDao: OfferRepository

    @Autowired
    private lateinit var signatureDao: OfferSignatureRepository

    @Test
    fun `refuses with the comment`() {
        val response = refuse(LINK, request(comment = "  Le loyer est trop eleve.  "))

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(OfferStatus.BUYER_REFUSED, offerDao.findById(5001).orElseThrow().status)

        val signature = signatureDao.findByOfferIdOrderByDecidedAtAsc(5001).single()
        assertEquals(OfferSignatureRole.BUYER, signature.role)
        assertEquals(OfferSignatureDecision.REFUSED, signature.decision)
        assertEquals(100L, signature.partyId)
        assertEquals("Synthetic Customer", signature.legalName)
        assertEquals("customer@example.com", signature.legalEmail)
        assertEquals("192.168.1.10", signature.ipAddress)
        assertEquals("Mozilla/5.0 (iPhone)", signature.userAgent)
        assertEquals("Le loyer est trop eleve.", signature.comment)
        assertNull(signature.signatureHash) // A refusal has no public proof
        assertNull(signature.signatureSalt)
        assertNull(signature.qrCodeUrl)

        assertEquals(
            listOf(OfferAnswerOutcome.REFUSED),
            recorder.events.filter { it.offerId == 5001L && it.tenantId == 1L }.map { it.outcome },
        )
    }

    @Test
    fun `refuses without a comment`() {
        assertEquals(HttpStatus.OK, refuse(LINK, request(comment = "   ")).statusCode)

        assertNull(signatureDao.findByOfferIdOrderByDecidedAtAsc(5001).single().comment)
    }

    @Test
    fun `a 501-char comment`() {
        assertInvalid(refuse(LINK, request(comment = "x".repeat(501))), "comment")
    }

    @Test
    fun `a 500-char comment`() {
        assertEquals(HttpStatus.OK, refuse(LINK, request(comment = "x".repeat(500))).statusCode)
    }

    @Test
    fun `requires the content hash`() {
        assertInvalid(refuse(LINK, request(contentHash = "")), "contentHash")
    }

    @Test
    fun `rejects an invalid IP and a long user agent`() {
        assertInvalid(refuse(LINK, request(ipAddress = "999.1.1.1")), "ipAddress")
        assertInvalid(refuse(LINK, request(userAgent = "x".repeat(1025))), "userAgent")
    }

    @Test
    fun `rejects a mismatched hash`() {
        assertRefused(refuse(LINK, request(contentHash = "b".repeat(64))), HttpStatus.CONFLICT, ErrorCode.OFFER_CONTENT_MISMATCH)
    }

    @Test
    fun `refuse past the deadline is refused`() {
        val response = refuse(LINK_PAST_DEADLINE, request())

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_EXPIRED, response.body?.error?.code)
        assertEquals(0, signatureCount(5002))
    }

    @Test
    fun `refuse after a signature is refused`() {
        val signed = rest.postForEntity(
            "/v1/offers/links/$LINK/sign",
            SignOfferRequest(contentHash = CONTENT_HASH, ipAddress = "192.168.1.10"),
            Any::class.java,
        )
        assertEquals(HttpStatus.OK, signed.statusCode)

        val response = refuse(LINK, request())

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_AWAITING_BUYER, response.body?.error?.code)
        assertEquals("WITH_AGENT", status(5001)) // The signature forwarded it to the listing's agent
        assertEquals(OfferSignatureDecision.SIGNED, signatureDao.findByOfferIdOrderByDecidedAtAsc(5001).single().decision)
        assertEquals(listOf(OfferAnswerOutcome.SIGNED), recorder.events.map { it.outcome })
    }

    @Test
    fun `nobody else refuses`() {
        userId = AGENT
        assertRefused(refuse(LINK, request()), HttpStatus.FORBIDDEN, ErrorCode.OFFER_ACCESS_DENIED)

        app = ApplicationCode.ADMIN_CONSOLE
        admin = true
        assertRefused(refuse(LINK, request()), HttpStatus.FORBIDDEN, ErrorCode.OFFER_ACCESS_DENIED)

        admin = false
        app = ApplicationCode.E_SIGNATURE
        userId = OTHER_CUSTOMER
        assertRefused(refuse(LINK, request()), HttpStatus.FORBIDDEN, ErrorCode.OFFER_ACCESS_DENIED)

        userId = BUYER
        app = ApplicationCode.PARTNER_CENTRAL
        assertRefused(refuse(LINK, request()), HttpStatus.FORBIDDEN, ErrorCode.OFFER_ACCESS_DENIED)
    }

    @Test
    fun `another tenant`() {
        val response = refuse(LINK_OTHER_TENANT, request())

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `no token`() {
        anonymousUser = true

        assertRefused(refuse(LINK, request()), HttpStatus.UNAUTHORIZED, ErrorCode.AUTH_UNAUTHORIZED)
    }

    private fun request(
        contentHash: String = CONTENT_HASH,
        ipAddress: String = "192.168.1.10",
        userAgent: String? = "Mozilla/5.0 (iPhone)",
        comment: String? = null,
    ) = RefuseOfferRequest(contentHash = contentHash, ipAddress = ipAddress, userAgent = userAgent, comment = comment)

    private fun refuse(link: String, request: RefuseOfferRequest): ResponseEntity<ErrorResponse> =
        rest.postForEntity("/v1/offers/links/$link/refuse", request, ErrorResponse::class.java)

    private fun assertInvalid(response: ResponseEntity<ErrorResponse>, parameter: String) {
        assertRefused(response, HttpStatus.BAD_REQUEST, ErrorCode.HTTP_INVALID_PARAMETER)
        assertEquals(parameter, response.body?.error?.parameter?.name)
        assertNull(response.body?.error?.parameter?.value) // Never the value: a comment, an IP or a browser string
    }

    private fun assertRefused(response: ResponseEntity<ErrorResponse>, httpStatus: HttpStatus, code: String) {
        assertEquals(httpStatus, response.statusCode)
        assertEquals(code, response.body?.error?.code)
        assertEquals("AWAITING_BUYER", status(5001))
        assertEquals(0, signatureCount(5001))
        assertTrue(recorder.events.isEmpty())
    }
}
