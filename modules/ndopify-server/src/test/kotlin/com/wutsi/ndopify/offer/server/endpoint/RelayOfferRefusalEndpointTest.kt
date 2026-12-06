package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.RelayOfferRefusalRequest
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.dao.OfferSignatureRepository
import com.wutsi.ndopify.offer.server.event.OfferAnsweredEventRecorder
import com.wutsi.ndopify.offer.server.event.OfferOwnerOutcome
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * B relays the refusal the owner gave on the phone: the offer closes as the owner's refusal, marked relayed, with B's
 * id and name and no signature evidence. Only B may, and only on an offer that reached him.
 */
@Sql(value = ["/db/test/clean.sql", "/db/test/offer/OfferEndpoint.sql", "/db/test/offer/HandoffOfferEndpoint.sql"])
class RelayOfferRefusalEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var offerDao: OfferRepository

    @Autowired
    private lateinit var signatureDao: OfferSignatureRepository

    @Autowired
    private lateinit var recorder: OfferAnsweredEventRecorder

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private var admin = false

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    @BeforeEach
    fun setUpListingAgent() {
        userId = 12L // B, the listing agent
        recorder.events.clear()
    }

    @Test
    fun `relays with the reason and the comment`() {
        val response = relay(6006, request(reason = OfferRefusalReason.PRICE, comment = "  Le prix est trop haut.  "))

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = offerDao.findById(6006).orElseThrow()
        assertEquals(OfferStatus.OWNER_REFUSED, offer.status)
        assertNotNull(offer.closedAt)

        val signature = signatureDao.findByOfferIdOrderByDecidedAtAsc(6006).single()
        assertEquals(OfferSignatureRole.OWNER, signature.role)
        assertEquals(OfferSignatureDecision.REFUSED, signature.decision)
        assertEquals(102L, signature.partyId)
        assertEquals("Synthetic Owner", signature.legalName)
        assertEquals("owner@example.com", signature.legalEmail)
        assertEquals(OfferRefusalReason.PRICE, signature.reason)
        assertEquals("Le prix est trop haut.", signature.comment)
        assertTrue(signature.relayed)
        assertEquals(30L, signature.relayedByAgentId)
        assertEquals("John Doe", signature.relayedByName)
        assertNull(signature.signatureHash)
        assertNull(signature.signatureSalt)
        assertNull(signature.qrCodeUrl)
        assertNull(signature.ipAddress)
        assertNull(signature.userAgent)

        assertEquals(
            listOf(OfferOwnerOutcome.OWNER_REFUSED),
            recorder.events.filter { it.offerId == 6006L }.map { it.outcome },
        )
    }

    @Test
    fun `relays from with-agent`() {
        val response = relay(6005, request(reason = OfferRefusalReason.TERMS))

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals("OWNER_REFUSED", status(6005))
        assertEquals(OfferRefusalReason.TERMS, signatureDao.findByOfferIdOrderByDecidedAtAsc(6005).single().reason)
    }

    @Test
    fun `a missing reason`() {
        assertInvalid(relay(6005, request(reason = OfferRefusalReason.UNKNOWN)), "reason")

        assertEquals("WITH_AGENT", status(6005))
        assertTrue(signatureDao.findByOfferIdOrderByDecidedAtAsc(6005).isEmpty())
    }

    @Test
    fun `a 1001-char comment`() {
        assertInvalid(relay(6005, request(reason = OfferRefusalReason.OTHER, comment = "x".repeat(1001))), "comment")

        assertEquals("WITH_AGENT", status(6005))
    }

    @Test
    fun `an answered offer`() {
        val response = relay(6007, request(reason = OfferRefusalReason.PRICE))

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_RELAYABLE, response.body?.error?.code)
        assertEquals("OWNER_REFUSED", status(6007))
    }

    @Test
    fun `relays after the owner's expiry`() {
        val response = relay(6008, request(reason = OfferRefusalReason.PRICE, comment = "Il a dit non au téléphone."))

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = offerDao.findById(6008).orElseThrow()
        assertEquals(OfferStatus.OWNER_REFUSED, offer.status)
        assertNotNull(offer.closedAt)

        // Recorded as the owner's refusal, relayed by B: no owner signature, no QR code
        val signature = signatureDao.findByOfferIdOrderByDecidedAtAsc(6008).single()
        assertEquals(OfferSignatureRole.OWNER, signature.role)
        assertEquals(OfferSignatureDecision.REFUSED, signature.decision)
        assertEquals("Synthetic Owner", signature.legalName)
        assertEquals(OfferRefusalReason.PRICE, signature.reason)
        assertEquals("Il a dit non au téléphone.", signature.comment)
        assertTrue(signature.relayed)
        assertEquals(30L, signature.relayedByAgentId)
        assertNull(signature.signatureHash)
        assertNull(signature.qrCodeUrl)

        assertEquals(
            listOf(OfferOwnerOutcome.OWNER_REFUSED),
            recorder.events.filter { it.offerId == 6008L }.map { it.outcome },
        )
    }

    @Test
    fun `refuses to relay a buyer-stage expired offer`() {
        val response = relay(6009, request(reason = OfferRefusalReason.PRICE))

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_RELAYABLE, response.body?.error?.code)
        assertEquals("EXPIRED", status(6009))
        assertTrue(signatureDao.findByOfferIdOrderByDecidedAtAsc(6009).isEmpty())
        assertTrue(recorder.events.isEmpty())
    }

    @Test
    fun `refuses the search agent and an admin`() {
        userId = 11L // A: the search agent
        assertRefused(relay(6006, request(reason = OfferRefusalReason.PRICE)), ErrorCode.MANDATE_ACCESS_DENIED)

        userId = 12L
        admin = true
        assertRefused(relay(6006, request(reason = OfferRefusalReason.PRICE)), ErrorCode.MANDATE_ACCESS_DENIED)

        assertEquals("WITH_OWNER", status(6006))
    }

    @Test
    fun `another tenant`() {
        val response = relay(5004, request(reason = OfferRefusalReason.PRICE))

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
    }

    private fun relay(id: Long, request: RelayOfferRefusalRequest): ResponseEntity<ErrorResponse> =
        rest.postForEntity("/v1/offers/$id/relay-refusal", request, ErrorResponse::class.java)

    private fun request(
        reason: OfferRefusalReason,
        version: Long = 0,
        comment: String? = null,
    ) = RelayOfferRefusalRequest(version = version, reason = reason, comment = comment)

    private fun status(offerId: Long): String =
        jdbc.queryForObject("SELECT status FROM T_OFFER WHERE id = ?", String::class.java, offerId)!!

    private fun assertInvalid(response: ResponseEntity<ErrorResponse>, parameter: String) {
        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
        assertEquals(parameter, response.body?.error?.parameter?.name)
        assertNull(response.body?.error?.parameter?.value)
        assertFalse(recorder.events.isNotEmpty(), "no event expected")
    }

    private fun assertRefused(response: ResponseEntity<ErrorResponse>, code: String) {
        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(code, response.body?.error?.code)
        assertTrue(recorder.events.isEmpty())
    }
}
