package com.wutsi.ndopify.contract.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.GetContractResponse
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.server.service.AccessTokenService
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The Contract read of a Lease agreement: its proof of identity numbers and lease fields appear to its Contract
 * parties and read-only admins as any Contract, never in ContractSummary.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/LeaseAgreementEndpoint.sql",
    ]
)
class GetContractLeaseAgreementEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var tokenService: AccessTokenService

    private var admin = false

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    @Test
    fun `AC7 - a Contract party reads the lease fields and the links`() {
        userId = 14L // The Renter, a signing Contract party
        val response = rest.getForEntity("/v1/contracts/ctr-lease-3014", GetContractResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val contract = response.body!!.contract
        assertEquals("ctr-lease-3014", contract.id)
        assertEquals("BAIL-2020-000001", contract.number)
        assertEquals(ContractType.LEASE_AGREEMENT, contract.type)
        assertEquals(ContractStatus.DRAFT, contract.status)
        assertEquals(12, contract.durationMonths)
        assertFalse(contract.autoRenewal)
        assertNull(contract.commissionRate)
        assertEquals(3014L, contract.mandateId)
        assertEquals(9004L, contract.offerId)

        val lease = contract.leaseAgreement!!
        assertEquals(LocalDate.of(2026, 2, 1), lease.leaseStartDate)
        assertEquals(ProofOfIdentityType.NATIONAL_ID, lease.ownerIdType)
        assertEquals("FICTIF-000001", lease.ownerIdNumber)
        assertEquals(ProofOfIdentityType.PASSPORT, lease.renterIdType)
        assertEquals("FICTIF-000002", lease.renterIdNumber)
        assertEquals("Habitation principale", lease.permittedUse)
        assertEquals("Aucun commerce ni activite professionnelle dans le bien.", lease.restrictions)
        assertEquals(LeaseChargeBearer.RENTER, lease.taxesBearer)
        assertEquals(LeaseChargeBearer.RENTER, lease.upkeepBearer)
        assertEquals(LeaseChargeBearer.OWNER, lease.structureBearer)
        assertEquals(LeaseChargeBearer.RENTER, lease.alterationsBearer)
        assertEquals(LeaseChargeBearer.RENTER, lease.utilitiesBearer)
        assertEquals("Conditions particulieres synthetiques.", lease.specialConditions)

        val parties = contract.parties.sortedBy { party -> party.id }
        assertEquals(listOf("cp-agent-3014", "cp-owner-3014", "cp-renter-3014"), parties.map { party -> party.id })
        assertEquals(
            setOf(ContractPartyRole.OWNER, ContractPartyRole.RENTER, ContractPartyRole.AGENT),
            parties.map { party -> party.role }.toSet(),
        )
        assertTrue(parties.first { party -> party.role == ContractPartyRole.OWNER }.signatureRequired)
        assertTrue(parties.first { party -> party.role == ContractPartyRole.RENTER }.signatureRequired)
        assertFalse(parties.first { party -> party.role == ContractPartyRole.AGENT }.signatureRequired)
    }

    @Test
    fun `the Owner, also a Contract party, reads the lease`() {
        userId = 13L
        val response = rest.getForEntity("/v1/contracts/ctr-lease-3014", GetContractResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals("FICTIF-000001", response.body!!.contract.leaseAgreement?.ownerIdNumber)
    }

    @Test
    fun `AC7 - a read-only admin reads the lease fields and the evidence is redacted`() {
        val token = tokenService.create(
            application = ApplicationCode.ADMIN_CONSOLE,
            userId = USER_ID,
            roles = arrayOf(RoleCode.ADMIN),
            tenantId = TENANT_ID,
            nonRenewable = true,
            scope = ApiKeyScope.READ_ONLY,
            apiKeyId = 1L,
        )

        val contract = `as`(token) {
            rest.getForEntity("/v1/contracts/ctr-lease-3014", GetContractResponse::class.java)
        }.body!!.contract

        assertEquals("ctr-lease-3014", contract.id)
        assertNull(contract.contentUrl)
        assertNull(contract.signedContentUrl)
        assertTrue(contract.parties.all { party -> party.ipAddress == null && party.userAgent == null })
        assertEquals("FICTIF-000001", contract.leaseAgreement?.ownerIdNumber)
        assertEquals("FICTIF-000002", contract.leaseAgreement?.renterIdNumber)
    }

    @Test
    fun `an admin reads the lease fields`() {
        admin = true
        val response = rest.getForEntity("/v1/contracts/ctr-lease-3014", GetContractResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals("FICTIF-000001", response.body!!.contract.leaseAgreement?.ownerIdNumber)
        assertEquals(3014L, response.body!!.contract.mandateId)
    }

    @Test
    fun `another tenant's user gets not found`() {
        userId = 21L
        overrideTenantId = 2L
        val response = rest.getForEntity("/v1/contracts/ctr-lease-3014", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.CONTRACT_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `an unrelated party is denied`() {
        userId = 15L
        val response = rest.getForEntity("/v1/contracts/ctr-lease-3014", ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.CONTRACT_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `anonymous is unauthorized`() {
        anonymousUser = true
        val response = rest.getForEntity("/v1/contracts/ctr-lease-3014", ErrorResponse::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
    }

    @Test
    fun `AC7 - ContractSummary carries no lease field, link or proof number`() {
        userId = 14L
        val response = rest.getForEntity("/v1/contracts?id=ctr-lease-3014", String::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val body = response.body!!
        assertTrue(body.contains("ctr-lease-3014"))
        assertFalse(body.contains("leaseAgreement"))
        assertFalse(body.contains("mandateId"))
        assertFalse(body.contains("offerId"))
        assertFalse(body.contains("FICTIF-000001"))
        assertFalse(body.contains("FICTIF-000002"))
        assertFalse(body.contains("Habitation principale"))
    }

    @Test
    fun `a mandate Contract has no lease fields nor links`() {
        userId = 13L
        val response = rest.getForEntity("/v1/contracts/ctr-3014", GetContractResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val contract = response.body!!.contract
        assertEquals(ContractType.LISTING, contract.type)
        assertNull(contract.mandateId)
        assertNull(contract.offerId)
        assertNull(contract.leaseAgreement)
    }
}
