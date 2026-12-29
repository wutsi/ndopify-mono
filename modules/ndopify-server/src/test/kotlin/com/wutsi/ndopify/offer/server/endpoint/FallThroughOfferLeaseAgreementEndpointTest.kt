package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.offer.dto.FallThroughOfferRequest
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * A fall-through on an accepted rental Offer cancels its unsigned Lease agreement in the same transaction, leaves a
 * signed, expired or cancelled one untouched, and rolls the cancellation back when a mandate refuses the fall-through.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/OfferEndpoint.sql",
        "/db/test/offer/AnswerOfferEndpoint.sql",
        "/db/test/offer/HandoffOfferEndpoint.sql",
        "/db/test/offer/OwnerAnswerEndpoint.sql",
        "/db/test/offer/FallThroughOfferEndpoint.sql",
        "/db/test/offer/FallThroughOfferLeaseAgreementEndpoint.sql",
    ],
)
class FallThroughOfferLeaseAgreementEndpointTest : AbstractOwnerAnswerEndpointTest() {
    @Autowired
    private lateinit var contractDao: ContractRepository

    @Autowired
    private lateinit var offerDao: OfferRepository

    @Autowired
    private lateinit var mandateDao: MandateRepository

    private val leaseId = "ctr-lease-6006"

    @BeforeEach
    fun asSearchAgent() {
        userId = AGENT
        app = ApplicationCode.ADMIN_CONSOLE
        admin = false
    }

    @Test
    fun `AC4 - declares and cancels the unsigned Lease agreement while both mandates return to approved`() {
        val response = fallThrough()

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = offerDao.findById(6006L).orElseThrow()
        assertEquals(OfferCloseReason.FALL_THROUGH, offer.closeReason)
        assertNotNull(offer.closedAt)
        assertEquals(MandateStatus.APPROVED, mandateDao.findById(1L).orElseThrow().status)
        assertEquals(MandateStatus.APPROVED, mandateDao.findById(20L).orElseThrow().status)
        assertEquals(ContractStatus.CANCELLED, contractDao.findById(leaseId).orElseThrow().status)
        assertFalse(smtp.waitForIncomingEmail(1000, 1), "no email expected")
    }

    @Test
    fun `AC4 - the listing Agent's Lease agreement read is refused once the mandate left Under offer`() {
        assertEquals(HttpStatus.OK, fallThrough().statusCode)

        userId = 12L // The listing mandate's Agent

        val response = rest.getForEntity("/v1/lease-agreements/$leaseId", ErrorResponse::class.java)
        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, response.body?.error?.code)
    }

    @Test
    fun `AC4 - an unsigned draft Lease agreement is cancelled too`() {
        jdbc.update("UPDATE T_CONTRACT SET status = 'DRAFT' WHERE id = ?", leaseId)

        assertEquals(HttpStatus.OK, fallThrough().statusCode)

        assertEquals(ContractStatus.CANCELLED, contractDao.findById(leaseId).orElseThrow().status)
    }

    @Test
    fun `AC4 - a signed Lease agreement stays SIGNED with its dates and signed copy unchanged`() {
        jdbc.update(
            """
            UPDATE T_CONTRACT SET status = 'SIGNED', signed_at = '2026-01-20 10:00:00',
                valid_from = '2026-01-20 10:00:00', valid_until = '2027-01-20 10:00:00',
                signed_content_url = 'https://storage.example.com/lease/ctr-lease-6006-signed.pdf'
            WHERE id = ?
            """.trimIndent(),
            leaseId,
        )
        val before = contractDao.findById(leaseId).orElseThrow()

        assertEquals(HttpStatus.OK, fallThrough().statusCode)

        val after = contractDao.findById(leaseId).orElseThrow()
        assertEquals(ContractStatus.SIGNED, after.status)
        assertEquals(before.signedAt, after.signedAt)
        assertEquals(before.validFrom, after.validFrom)
        assertEquals(before.validUntil, after.validUntil)
        assertEquals(before.signedContentUrl, after.signedContentUrl)
        assertEquals(before.version, after.version)
    }

    @Test
    fun `AC4 - an expired Lease agreement stays EXPIRED`() {
        assertUnchangedByFallThrough(ContractStatus.EXPIRED)
    }

    @Test
    fun `AC4 - an already cancelled Lease agreement stays CANCELLED`() {
        assertUnchangedByFallThrough(ContractStatus.CANCELLED)
    }

    private fun assertUnchangedByFallThrough(status: ContractStatus) {
        jdbc.update("UPDATE T_CONTRACT SET status = ? WHERE id = ?", status.name, leaseId)
        val before = contractDao.findById(leaseId).orElseThrow()

        assertEquals(HttpStatus.OK, fallThrough().statusCode)

        val after = contractDao.findById(leaseId).orElseThrow()
        assertEquals(status, after.status)
        assertEquals(before.version, after.version)
    }

    @Test
    fun `AC4 - a refused fall-through rolls the Lease agreement cancellation back`() {
        jdbc.update("UPDATE T_MANDATE SET status = 'APPROVED' WHERE id = 20")
        val before = contractDao.findById(leaseId).orElseThrow()

        val response = fallThrough()

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        val contract = contractDao.findById(leaseId).orElseThrow()
        assertEquals(ContractStatus.PENDING_SIGNATURE, contract.status)
        assertEquals(before.version, contract.version)
        assertNull(offerDao.findById(6006L).orElseThrow().closedAt)
    }

    private fun fallThrough(version: Long = 0): ResponseEntity<ErrorResponse> =
        rest.postForEntity(
            "/v1/offers/6006/fall-through",
            FallThroughOfferRequest(version = version, reason = OfferFallThroughReason.PROPERTY_UNAVAILABLE),
            ErrorResponse::class.java,
        )
}
