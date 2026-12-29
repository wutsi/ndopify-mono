package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.offer.dto.CloseOfferRequest
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Closing an accepted deal neither creates nor requires a Lease agreement, and leaves a signed one untouched.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/OfferEndpoint.sql",
        "/db/test/offer/HandoffOfferEndpoint.sql",
        "/db/test/offer/CloseOfferEndpoint.sql",
        "/db/test/offer/CloseOfferLeaseAgreementEndpoint.sql",
    ],
)
class CloseOfferLeaseAgreementEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var contractDao: ContractRepository

    @Autowired
    private lateinit var mandateDao: MandateRepository

    @Autowired
    private lateinit var offerDao: OfferRepository

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Test
    fun `AC5 - closing leaves a signed Lease agreement SIGNED with its signed copy and creates none`() {
        val countBefore = leaseRowCount()
        val before = contractDao.findById("ctr-lease-6300").orElseThrow()

        val response = close()

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(MandateStatus.CLOSED, mandateDao.findById(1L).orElseThrow().status)
        assertEquals(MandateStatus.CLOSED, mandateDao.findById(20L).orElseThrow().status)
        assertEquals("RENTED", jdbc.queryForObject("SELECT status FROM T_LISTING WHERE id = 120", String::class.java))
        val after = contractDao.findById("ctr-lease-6300").orElseThrow()
        assertEquals(ContractStatus.SIGNED, after.status)
        assertEquals(before.signedContentUrl, after.signedContentUrl)
        assertEquals(before.signedAt, after.signedAt)
        assertEquals(before.validUntil, after.validUntil)
        assertEquals(before.version, after.version)
        assertEquals(countBefore, leaseRowCount())
    }

    @Test
    fun `AC5 - closing succeeds with no Lease agreement and creates none`() {
        jdbc.update("DELETE FROM T_LEASE_AGREEMENT WHERE contract_id = 'ctr-lease-6300'")
        jdbc.update("DELETE FROM T_CONTRACT_PARTY WHERE contract_id = 'ctr-lease-6300'")
        jdbc.update("DELETE FROM T_CONTRACT WHERE id = 'ctr-lease-6300'")
        assertEquals(0L, leaseRowCount())

        val response = close()

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(MandateStatus.CLOSED, mandateDao.findById(1L).orElseThrow().status)
        assertEquals(MandateStatus.CLOSED, mandateDao.findById(20L).orElseThrow().status)
        assertEquals("RENTED", jdbc.queryForObject("SELECT status FROM T_LISTING WHERE id = 120", String::class.java))
        assertEquals(0L, leaseRowCount())
        assertEquals(OfferStatus.OWNER_APPROVED, offerDao.findById(6300L).orElseThrow().status)
    }

    private fun close(version: Long = 0): ResponseEntity<Any> =
        rest.postForEntity("/v1/offers/6300/close", CloseOfferRequest(version = version), Any::class.java)

    private fun leaseRowCount(): Long =
        jdbc.queryForObject("SELECT COUNT(*) FROM T_LEASE_AGREEMENT", Long::class.java)!!
}
