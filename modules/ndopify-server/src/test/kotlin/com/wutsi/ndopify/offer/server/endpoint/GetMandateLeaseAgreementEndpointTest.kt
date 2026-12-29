package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.GetLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.test.context.jdbc.Sql
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The listing mandate's Lease agreement read: the source facts of its current accepted Offer, its draft Lease
 * agreement when it has one, and the listing Agent's exclusive access while the mandate is Under offer.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/LeaseAgreementEndpoint.sql",
    ]
)
class GetMandateLeaseAgreementEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    private var admin = false

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    @Test
    fun `returns the source facts and the draft Lease agreement`() {
        val response = get(3014)

        assertEquals(HttpStatus.OK, response.statusCode)
        val body = response.body!!

        val contract = body.contract!!
        assertEquals("ctr-lease-3014", contract.id)
        assertEquals("BAIL-2020-000001", contract.number)
        assertEquals(ContractType.LEASE_AGREEMENT, contract.type)
        assertEquals(3014L, contract.mandateId)
        assertEquals(9004L, contract.offerId)
        val lease = contract.leaseAgreement!!
        assertEquals(LocalDate.of(2026, 2, 1), lease.leaseStartDate)
        assertEquals(ProofOfIdentityType.NATIONAL_ID, lease.ownerIdType)
        assertEquals("FICTIF-000001", lease.ownerIdNumber)
        assertEquals(ProofOfIdentityType.PASSPORT, lease.renterIdType)
        assertEquals("FICTIF-000002", lease.renterIdNumber)
        assertEquals("Habitation principale", lease.permittedUse)
        assertEquals(LeaseChargeBearer.OWNER, lease.structureBearer)

        val source = body.source
        assertEquals(3014L, source.mandateId)
        assertEquals(9004L, source.offerId)
        assertEquals("OFF-2026-000004", source.offerNumber)
        assertEquals("Synthetic Owner", source.owner.name)
        assertEquals("owner@example.com", source.owner.email)
        assertEquals("+237699000001", source.owner.phoneNumber)
        assertEquals("Synthetic Renter", source.renter.name)
        assertEquals("renter@example.com", source.renter.email)
        assertEquals("+237699000002", source.renter.phoneNumber)
        assertEquals("Kim Possible", source.agent.name)
        assertEquals("kim.possible@example.com", source.agent.email)
        assertEquals("+237699000020", source.agent.phoneNumber)
        assertEquals(295000, source.rent.amount)
        assertEquals("XAF", source.rent.currency)
        assertEquals(PeriodicityType.MONTHLY, source.rent.periodicity)
        assertEquals(2, source.advanceRent)
        assertEquals(3, source.securityDeposit)
        assertEquals(12, source.leaseTerm)
        assertFalse(source.toString().contains("FICTIF"))
    }

    @Test
    fun `returns the source facts and no Contract when the accepted Offer has no Lease agreement`() {
        val response = get(3029)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertNull(response.body!!.contract)
        val source = response.body!!.source
        assertEquals(3029L, source.mandateId)
        assertEquals(9011L, source.offerId)
        assertEquals("OFF-2026-000011", source.offerNumber)
        assertEquals(300000, source.rent.amount)
        assertTrue(source.owner.name.isNotBlank())
        assertTrue(source.renter.name.isNotBlank())
    }

    @Test
    fun `anonymous is unauthorized`() {
        anonymousUser = true
        val response = rest.getForEntity("/v1/mandates/3014/lease-agreement", ErrorResponse::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
    }

    @Test
    fun `AC6 - unknown mandate and another tenant's mandate are not found`() {
        var response = getError(999999L)
        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body?.error?.code)

        overrideTenantId = 2L
        userId = 21L
        response = getError(3014)
        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `AC6 - another agent is denied`() {
        userId = 12L
        val response = getError(3014)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `AC6 - an admin is denied`() {
        admin = true
        val response = getError(3014)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `AC6 - the Owner customer is denied`() {
        userId = 13L
        val response = getError(3014)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `AC6 - the Renter customer is denied`() {
        userId = 14L
        val response = getError(3014)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `AC6 - a search mandate is not a listing`() {
        val response = getError(3018)

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_LISTING, response.body?.error?.code)
    }

    @Test
    fun `AC6 - a sale listing mandate cannot carry a Lease agreement`() {
        val response = getError(3017)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED, response.body?.error?.code)
    }

    @Test
    fun `AC6 - an accepted Offer without a lease term cannot carry a Lease agreement`() {
        val response = getError(3019)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED, response.body?.error?.code)
    }

    @Test
    fun `AC6 - a mandate that is not Under offer is refused`() {
        listOf(3016L, 3021L, 3031L).forEach { mandateId ->
            val response = getError(mandateId)
            assertEquals(HttpStatus.CONFLICT, response.statusCode, "mandate $mandateId")
            assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, response.body?.error?.code, "mandate $mandateId")
        }
    }

    @Test
    fun `AC6 - an Under-offer mandate without an unclosed accepted Offer is refused`() {
        listOf(3020L, 3022L).forEach { mandateId ->
            val response = getError(mandateId)
            assertEquals(HttpStatus.CONFLICT, response.statusCode, "mandate $mandateId")
            assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, response.body?.error?.code, "mandate $mandateId")
        }
    }

    private fun get(id: Long): ResponseEntity<GetLeaseAgreementResponse> =
        rest.getForEntity("/v1/mandates/$id/lease-agreement", GetLeaseAgreementResponse::class.java)

    private fun getError(id: Long): ResponseEntity<ErrorResponse> =
        rest.getForEntity("/v1/mandates/$id/lease-agreement", ErrorResponse::class.java)
}
