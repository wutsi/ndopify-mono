package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementRequest
import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.GetContractResponse
import com.wutsi.ndopify.contract.dto.GetLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.UpdateLeaseAgreementRequest
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import com.wutsi.ndopify.contract.server.dao.LeaseAgreementRepository
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Cancelling an unsigned Lease agreement: only its listing Agent, only while the mandate is Under offer, the
 * CANCELLED status with nothing else changed, the closed-state refusals, and a new agreement after a cancellation.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/LeaseAgreementEndpoint.sql",
    ]
)
class LeaseAgreementCancellationEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var contractDao: ContractRepository

    @Autowired
    private lateinit var leaseDao: LeaseAgreementRepository

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private var admin = false

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    @Test
    fun `AC1 - cancels a draft, awaiting and one-signed Lease agreement, changes nothing else and sends no e-mail`() {
        listOf("ctr-lease-3014", "ctr-lease-3027", "ctr-lease-3030").forEach { leaseId ->
            val before = contractDao.findById(leaseId).orElseThrow()
            val partiesBefore = parties(leaseId)
            val leaseBefore = leaseRow(leaseId)

            val response = cancel(leaseId)

            assertEquals(HttpStatus.OK, response.statusCode, leaseId)
            val after = contractDao.findById(leaseId).orElseThrow()
            assertEquals(ContractStatus.CANCELLED, after.status, leaseId)
            assertEquals(before.number, after.number, leaseId)
            assertEquals(before.type, after.type, leaseId)
            assertEquals(before.durationMonths, after.durationMonths, leaseId)
            assertEquals(before.autoRenewal, after.autoRenewal, leaseId)
            assertEquals(before.contentUrl, after.contentUrl, leaseId)
            assertEquals(before.contentHash, after.contentHash, leaseId)
            assertEquals(before.signatureRequestedAt, after.signatureRequestedAt, leaseId)
            assertEquals(before.signatureDeadline, after.signatureDeadline, leaseId)
            assertEquals(before.signedAt, after.signedAt, leaseId)
            assertEquals(before.signedContentUrl, after.signedContentUrl, leaseId)
            assertEquals((before.version ?: 0) + 1, after.version, leaseId)
            assertEquals(partiesBefore, parties(leaseId), leaseId)
            assertEquals(leaseBefore, leaseRow(leaseId), leaseId)
        }
        assertFalse(smtp.waitForIncomingEmail(1000, 1), "no email expected")
    }

    @Test
    fun `AC1 - a later update or send of a cancelled agreement is refused and nothing is written`() {
        assertEquals(HttpStatus.OK, cancel("ctr-lease-3014").statusCode)

        val update = rest.postForEntity(
            "/v1/lease-agreements/ctr-lease-3014",
            UpdateLeaseAgreementRequest(version = 1),
            ErrorResponse::class.java,
        )
        assertEquals(HttpStatus.CONFLICT, update.statusCode)
        assertEquals(ErrorCode.CONTRACT_CANCELLED, update.body?.error?.code)

        val send = rest.postForEntity("/v1/lease-agreements/ctr-lease-3014/send", null, ErrorResponse::class.java)
        assertEquals(HttpStatus.CONFLICT, send.statusCode)
        assertEquals(ErrorCode.CONTRACT_CANCELLED, send.body?.error?.code)

        val after = contractDao.findById("ctr-lease-3014").orElseThrow()
        assertEquals(ContractStatus.CANCELLED, after.status)
        assertEquals(1L, after.version)
        assertFalse(smtp.waitForIncomingEmail(1000, 1), "no email expected")
    }

    @Test
    fun `AC1 - a cancelled Lease agreement reads as CANCELLED for the listing Agent and its Contract party`() {
        assertEquals(HttpStatus.OK, cancel("ctr-lease-3027").statusCode)

        val read = rest.getForEntity("/v1/lease-agreements/ctr-lease-3027", GetLeaseAgreementResponse::class.java)
        assertEquals(HttpStatus.OK, read.statusCode)
        assertEquals(ContractStatus.CANCELLED, read.body!!.contract!!.status)

        userId = 14L // The Renter, a Contract party
        val contract = rest.getForEntity("/v1/contracts/ctr-lease-3027", GetContractResponse::class.java)
        assertEquals(HttpStatus.OK, contract.statusCode)
        assertEquals(ContractStatus.CANCELLED, contract.body!!.contract.status)
    }

    @Test
    fun `AC1 - a signed, expired or cancelled agreement is refused and nothing changes`() {
        listOf(
            "ctr-lease-3028" to ErrorCode.CONTRACT_ALREADY_SIGNED,
            "ctr-lease-3026" to ErrorCode.CONTRACT_EXPIRED,
            "ctr-lease-3041" to ErrorCode.CONTRACT_CANCELLED,
        ).forEach { (leaseId, code) ->
            val before = contractDao.findById(leaseId).orElseThrow()
            val response = cancelError(leaseId)
            assertEquals(HttpStatus.CONFLICT, response.statusCode, leaseId)
            assertEquals(code, response.body?.error?.code, leaseId)
            val after = contractDao.findById(leaseId).orElseThrow()
            assertEquals(before.status, after.status, leaseId)
            assertEquals(before.version, after.version, leaseId)
            assertEquals(before.signatureDeadline, after.signatureDeadline, leaseId)
        }
    }

    @Test
    fun `AC1 - anonymous is unauthorized`() {
        anonymousUser = true
        val response = rest.postForEntity("/v1/lease-agreements/ctr-lease-3014/cancel", null, ErrorResponse::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
    }

    @Test
    fun `AC1 - unknown, another tenant's, non-lease and rowless ids are not found`() {
        listOf("ctr-unknown", "ctr-3014", "ctr-lease-empty").forEach { leaseId ->
            val response = cancelError(leaseId)
            assertEquals(HttpStatus.NOT_FOUND, response.statusCode, leaseId)
            assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_FOUND, response.body?.error?.code, leaseId)
        }

        overrideTenantId = 2L
        userId = 21L
        val response = cancelError("ctr-lease-3014")
        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `AC1 - another agent, an admin and both customers are denied`() {
        listOf(12L, 13L, 14L).forEach { id ->
            userId = id
            val response = cancelError("ctr-lease-3014")
            assertEquals(HttpStatus.FORBIDDEN, response.statusCode, "user $id")
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code, "user $id")
        }
        userId = USER_ID
        admin = true
        val response = cancelError("ctr-lease-3014")
        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
        assertEquals(ContractStatus.DRAFT, contractDao.findById("ctr-lease-3014").orElseThrow().status)
    }

    @Test
    fun `AC1 - a search mandate, a sale listing and an Offer without a lease term are refused`() {
        var response = cancelError("ctr-lease-3033")
        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_LISTING, response.body?.error?.code)

        response = cancelError("ctr-lease-3034")
        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED, response.body?.error?.code)

        response = cancelError("ctr-lease-3019")
        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED, response.body?.error?.code)
        assertEquals(ContractStatus.DRAFT, contractDao.findById("ctr-lease-3014").orElseThrow().status)
    }

    @Test
    fun `AC1 - a mandate that left Under offer or whose Offer is not current is refused`() {
        listOf("ctr-lease-3035", "ctr-lease-3036").forEach { leaseId ->
            val response = cancelError(leaseId)
            assertEquals(HttpStatus.CONFLICT, response.statusCode, leaseId)
            assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, response.body?.error?.code, leaseId)
        }
        assertEquals(ContractStatus.DRAFT, contractDao.findById("ctr-lease-3014").orElseThrow().status)

        jdbc.update("UPDATE T_OFFER SET closed_at = NOW() WHERE id = 9004")
        var response = cancelError("ctr-lease-3014")
        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, response.body?.error?.code)
        assertEquals(ContractStatus.DRAFT, contractDao.findById("ctr-lease-3014").orElseThrow().status)
    }

    @Test
    fun `AC1 - a closed or cancelled mandate is refused`() {
        listOf("CLOSED", "CANCELLED").forEach { status ->
            jdbc.update("UPDATE T_MANDATE SET status = ? WHERE id = 3014", status)
            val response = cancelError("ctr-lease-3014")
            assertEquals(HttpStatus.CONFLICT, response.statusCode, status)
            assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, response.body?.error?.code, status)
            assertEquals(ContractStatus.DRAFT, contractDao.findById("ctr-lease-3014").orElseThrow().status, status)
            jdbc.update("UPDATE T_MANDATE SET status = 'UNDER_OFFER' WHERE id = 3014")
        }
    }

    @Test
    fun `AC3 - a new Lease agreement may follow a cancellation and becomes the section's agreement`() {
        val created = rest.postForEntity(
            "/v1/mandates/3041/lease-agreement",
            CreateLeaseAgreementRequest(),
            CreateLeaseAgreementResponse::class.java,
        )

        assertEquals(HttpStatus.OK, created.statusCode)
        val newId = created.body!!.leaseAgreementId
        val contract = contractDao.findById(newId).orElseThrow()
        assertEquals(ContractStatus.DRAFT, contract.status)
        assertEquals(ContractType.LEASE_AGREEMENT, contract.type)
        assertTrue(contract.number.startsWith("BAIL-"), contract.number)
        assertNotNull(leaseDao.findByContractId(newId))

        val section = rest.getForEntity("/v1/mandates/3041/lease-agreement", GetLeaseAgreementResponse::class.java)
        assertEquals(HttpStatus.OK, section.statusCode)
        assertEquals(newId, section.body!!.contract!!.id)
    }

    private fun cancel(leaseId: String): ResponseEntity<Any> =
        rest.postForEntity("/v1/lease-agreements/$leaseId/cancel", null, Any::class.java)

    private fun cancelError(leaseId: String): ResponseEntity<ErrorResponse> =
        rest.postForEntity("/v1/lease-agreements/$leaseId/cancel", null, ErrorResponse::class.java)

    private fun leaseRow(contractId: String): Map<String, Any?> =
        jdbc.queryForMap("SELECT * FROM T_LEASE_AGREEMENT WHERE contract_id = ?", contractId)

    private fun parties(contractId: String): List<Map<String, Any?>> =
        jdbc.queryForList(
            "SELECT id, party_id, role, legal_name, legal_email, signature_required, signed, signed_at " +
                "FROM T_CONTRACT_PARTY WHERE contract_id = ? ORDER BY id",
            contractId,
        )
}
