package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.GetLeaseAgreementResponse
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The Lease agreement read by id: its Contract, the source facts of its mandate's current accepted Offer, and the
 * listing Agent's exclusive access while the mandate is Under offer.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/LeaseAgreementEndpoint.sql",
    ]
)
class GetLeaseAgreementEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private var admin = false

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    @Test
    fun `returns the draft and its source facts`() {
        val response = get("ctr-lease-3014")

        assertEquals(HttpStatus.OK, response.statusCode)
        val contract = response.body!!.contract!!
        assertEquals("ctr-lease-3014", contract.id)
        assertEquals(ContractType.LEASE_AGREEMENT, contract.type)
        assertEquals(3014L, contract.mandateId)
        assertEquals(9004L, contract.offerId)
        assertEquals("FICTIF-000001", contract.leaseAgreement?.ownerIdNumber)

        val source = response.body!!.source
        assertEquals(3014L, source.mandateId)
        assertEquals(9004L, source.offerId)
        assertEquals("OFF-2026-000004", source.offerNumber)
        assertEquals("Synthetic Owner", source.owner.name)
        assertEquals("+237699000001", source.owner.phoneNumber)
        assertEquals("Synthetic Renter", source.renter.name)
        assertEquals("+237699000002", source.renter.phoneNumber)
        assertEquals("Kim Possible", source.agent.name)
        assertEquals("+237699000020", source.agent.phoneNumber)
        assertEquals(295000, source.rent.amount)
        assertEquals("XAF", source.rent.currency)
        assertEquals(PeriodicityType.MONTHLY, source.rent.periodicity)
        assertEquals(2, source.advanceRent)
        assertEquals(3, source.securityDeposit)
        assertEquals(12, source.leaseTerm)
    }

    @Test
    fun `anonymous is unauthorized`() {
        anonymousUser = true
        val response = rest.getForEntity("/v1/lease-agreements/ctr-lease-3014", ErrorResponse::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
    }

    @Test
    fun `AC6 - unknown, another tenant's, non-lease and rowless ids are not found`() {
        assertEquals(HttpStatus.NOT_FOUND, getError("ctr-unknown").statusCode)
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_FOUND, getError("ctr-unknown").body?.error?.code)
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_FOUND, getError("ctr-3014").body?.error?.code)
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_FOUND, getError("ctr-lease-9").body?.error?.code)
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_FOUND, getError("ctr-lease-empty").body?.error?.code)
    }

    @Test
    fun `AC6 - another agent, an admin and both customers are denied`() {
        listOf(12L, 13L, 14L).forEach { id ->
            userId = id
            val response = getError("ctr-lease-3014")
            assertEquals(HttpStatus.FORBIDDEN, response.statusCode, "user $id")
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code, "user $id")
        }
        userId = USER_ID
        admin = true
        val response = getError("ctr-lease-3014")
        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `AC6 - a search mandate is not a listing`() {
        val response = getError("ctr-lease-3033")

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_LISTING, response.body?.error?.code)
    }

    @Test
    fun `AC6 - a sale listing mandate cannot carry a Lease agreement`() {
        val response = getError("ctr-lease-3034")

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED, response.body?.error?.code)
    }

    @Test
    fun `AC6 - a mandate that left Under offer is refused`() {
        val response = getError("ctr-lease-3035")

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, response.body?.error?.code)
    }

    @Test
    fun `AC6 - a Contract whose Offer is not the current accepted one is refused`() {
        val response = getError("ctr-lease-3036")

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, response.body?.error?.code)
    }

    @Test
    fun `AC6 - once the accepted Offer closed, the Lease agreement read is refused`() {
        jdbc.update("UPDATE T_OFFER SET closed_at = NOW() WHERE id = 9004")

        val response = getError("ctr-lease-3014")

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, response.body?.error?.code)
    }

    private fun get(id: String): ResponseEntity<GetLeaseAgreementResponse> =
        rest.getForEntity("/v1/lease-agreements/$id", GetLeaseAgreementResponse::class.java)

    private fun getError(id: String): ResponseEntity<ErrorResponse> =
        rest.getForEntity("/v1/lease-agreements/$id", ErrorResponse::class.java)
}
