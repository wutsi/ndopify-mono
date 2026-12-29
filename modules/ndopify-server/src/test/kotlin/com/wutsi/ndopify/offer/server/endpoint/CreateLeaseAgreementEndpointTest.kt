package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementRequest
import com.wutsi.ndopify.contract.dto.CreateLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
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
import java.time.LocalDate
import java.time.Year
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Creating a draft Lease agreement on a rental listing mandate's current accepted Offer: incomplete drafts save, the
 * Contract carries the links, roles, duration and renewal, one active agreement per accepted Offer, and the field
 * rules, access and eligibility are the server's.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/LeaseAgreementEndpoint.sql",
    ]
)
class CreateLeaseAgreementEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var contractDao: ContractRepository

    @Autowired
    private lateinit var leaseDao: LeaseAgreementRepository

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private var admin = false

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    private val year = Year.now(ZoneId.of("Africa/Douala")).value

    @Test
    fun `creates a numbered draft with every field empty and the approved defaults`() {
        val response = create(3029, CreateLeaseAgreementRequest())

        assertEquals(HttpStatus.OK, response.statusCode)
        val contractId = response.body!!.leaseAgreementId
        assertTrue(contractId.isNotBlank())

        val contract = contractDao.findById(contractId).orElseThrow()
        assertEquals("BAIL-$year-000001", contract.number)
        assertEquals(ContractType.LEASE_AGREEMENT, contract.type)
        assertEquals(ContractStatus.DRAFT, contract.status)
        assertEquals(12, contract.durationMonths)
        assertFalse(contract.autoRenewal)
        assertNull(contract.successCommissionRate)

        val lease = leaseDao.findByContractId(contractId)!!
        assertEquals(3029L, lease.mandateId)
        assertEquals(9011L, lease.offerId)
        assertNull(lease.leaseStartDate)
        assertNull(lease.ownerIdType)
        assertNull(lease.ownerIdNumber)
        assertNull(lease.renterIdType)
        assertNull(lease.renterIdNumber)
        assertNull(lease.permittedUse)
        assertNull(lease.restrictions)
        assertNull(lease.specialConditions)
        assertEquals(LeaseChargeBearer.RENTER, lease.taxesBearer)
        assertEquals(LeaseChargeBearer.RENTER, lease.upkeepBearer)
        assertEquals(LeaseChargeBearer.OWNER, lease.structureBearer)
        assertEquals(LeaseChargeBearer.RENTER, lease.alterationsBearer)
        assertEquals(LeaseChargeBearer.RENTER, lease.utilitiesBearer)

        val parties = jdbc.queryForList(
            "SELECT role, party_id, legal_name, legal_email, signature_required FROM T_CONTRACT_PARTY " +
                "WHERE contract_id = ? ORDER BY role",
            contractId,
        )
        assertEquals(3, parties.size)
        val byRole = parties.associateBy { row -> row["role"] as String }
        assertEquals(100L, (byRole.getValue("OWNER")["party_id"] as Number).toLong())
        assertEquals("Synthetic Owner", byRole.getValue("OWNER")["legal_name"])
        assertEquals("owner@example.com", byRole.getValue("OWNER")["legal_email"])
        assertTrue(byRole.getValue("OWNER")["signature_required"] as Boolean)
        assertEquals(101L, (byRole.getValue("RENTER")["party_id"] as Number).toLong())
        assertEquals("Synthetic Renter", byRole.getValue("RENTER")["legal_name"])
        assertEquals("renter@example.com", byRole.getValue("RENTER")["legal_email"])
        assertTrue(byRole.getValue("RENTER")["signature_required"] as Boolean)
        assertEquals(200L, (byRole.getValue("AGENT")["party_id"] as Number).toLong())
        assertEquals("Kim Possible", byRole.getValue("AGENT")["legal_name"])
        assertEquals("kim.possible@example.com", byRole.getValue("AGENT")["legal_email"])
        assertFalse(byRole.getValue("AGENT")["signature_required"] as Boolean)
        assertEquals(
            setOf(ContractPartyRole.OWNER, ContractPartyRole.RENTER, ContractPartyRole.AGENT),
            parties.map { row -> ContractPartyRole.valueOf(row["role"] as String) }.toSet(),
        )
    }

    @Test
    fun `creates a draft with the Agent's values, normalized, and the chosen renewal`() {
        val response = create(
            3029,
            CreateLeaseAgreementRequest(
                leaseStartDate = LocalDate.of(2026, 3, 1),
                ownerIdType = ProofOfIdentityType.NATIONAL_ID,
                ownerIdNumber = " AB-1234 ",
                renterIdType = ProofOfIdentityType.PASSPORT,
                renterIdNumber = "P-99",
                permittedUse = " Habitation principale ",
                restrictions = "Aucun commerce",
                taxesBearer = LeaseChargeBearer.OWNER,
                upkeepBearer = LeaseChargeBearer.OWNER,
                structureBearer = LeaseChargeBearer.OWNER,
                alterationsBearer = LeaseChargeBearer.OWNER,
                utilitiesBearer = LeaseChargeBearer.RENTER,
                specialConditions = "Conditions particulieres",
                autoRenewal = true,
            )
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        val contractId = response.body!!.leaseAgreementId
        val lease = leaseDao.findByContractId(contractId)!!
        assertEquals(LocalDate.of(2026, 3, 1), lease.leaseStartDate)
        assertEquals(ProofOfIdentityType.NATIONAL_ID, lease.ownerIdType)
        assertEquals("AB-1234", lease.ownerIdNumber)
        assertEquals(ProofOfIdentityType.PASSPORT, lease.renterIdType)
        assertEquals("P-99", lease.renterIdNumber)
        assertEquals("Habitation principale", lease.permittedUse)
        assertEquals("Aucun commerce", lease.restrictions)
        assertEquals(LeaseChargeBearer.OWNER, lease.taxesBearer)
        assertEquals(LeaseChargeBearer.OWNER, lease.upkeepBearer)
        assertEquals(LeaseChargeBearer.OWNER, lease.structureBearer)
        assertEquals(LeaseChargeBearer.OWNER, lease.alterationsBearer)
        assertEquals(LeaseChargeBearer.RENTER, lease.utilitiesBearer)
        assertEquals("Conditions particulieres", lease.specialConditions)
        assertTrue(contractDao.findById(contractId).orElseThrow().autoRenewal)
    }

    @Test
    fun `AC7 - a second creation for the same accepted Offer is refused`() {
        assertEquals(HttpStatus.OK, create(3029, CreateLeaseAgreementRequest()).statusCode)

        val second = createError(3029, CreateLeaseAgreementRequest())

        assertEquals(HttpStatus.CONFLICT, second.statusCode)
        assertEquals(ErrorCode.LEASE_AGREEMENT_ALREADY_EXISTS, second.body?.error?.code)
        assertEquals(1, leaseCountFor(9011))
    }

    @Test
    fun `AC7 - a cancelled or expired Lease agreement does not block a new one`() {
        assertEquals(HttpStatus.OK, create(3041, CreateLeaseAgreementRequest()).statusCode)
        assertEquals(HttpStatus.OK, create(3026, CreateLeaseAgreementRequest()).statusCode)
        assertEquals(2, leaseCountFor(9007))
        assertEquals(2, leaseCountFor(9008))
    }

    @Test
    fun `AC5 - an invalid field answers 400 naming it and writes nothing`() {
        val contracts = contractDao.count()
        val invalid = listOf(
            "ownerIdNumber" to CreateLeaseAgreementRequest(ownerIdNumber = "AB 1234"),
            "renterIdNumber" to CreateLeaseAgreementRequest(renterIdNumber = "P.99"),
            "ownerIdNumber" to CreateLeaseAgreementRequest(ownerIdNumber = "A".repeat(101)),
            "permittedUse" to CreateLeaseAgreementRequest(permittedUse = "a".repeat(2001)),
            "restrictions" to CreateLeaseAgreementRequest(restrictions = "a".repeat(2001)),
            "specialConditions" to CreateLeaseAgreementRequest(specialConditions = "a".repeat(2001)),
            "ownerIdType" to CreateLeaseAgreementRequest(ownerIdType = ProofOfIdentityType.UNKNOWN),
            "renterIdType" to CreateLeaseAgreementRequest(renterIdType = ProofOfIdentityType.UNKNOWN),
            "taxesBearer" to CreateLeaseAgreementRequest(taxesBearer = LeaseChargeBearer.UNKNOWN),
            "upkeepBearer" to CreateLeaseAgreementRequest(upkeepBearer = LeaseChargeBearer.UNKNOWN),
            "structureBearer" to CreateLeaseAgreementRequest(structureBearer = LeaseChargeBearer.UNKNOWN),
            "alterationsBearer" to CreateLeaseAgreementRequest(alterationsBearer = LeaseChargeBearer.UNKNOWN),
            "utilitiesBearer" to CreateLeaseAgreementRequest(utilitiesBearer = LeaseChargeBearer.UNKNOWN),
        )

        invalid.forEach { (field, request) ->
            val response = createError(3029, request)
            assertEquals(HttpStatus.BAD_REQUEST, response.statusCode, field)
            assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code, field)
            assertEquals(field, response.body?.error?.parameter?.name, field)
        }
        assertEquals(contracts, contractDao.count())
        assertEquals(0L, leaseCountFor(9011))
    }

    @Test
    fun `AC6 - anonymous is unauthorized`() {
        anonymousUser = true
        val response = rest.postForEntity(
            "/v1/mandates/3029/lease-agreement",
            CreateLeaseAgreementRequest(),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
    }

    @Test
    fun `AC6 - unknown and another tenant's mandates are not found`() {
        var response = createError(999999L, CreateLeaseAgreementRequest())
        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body?.error?.code)

        overrideTenantId = 2L
        userId = 21L
        response = createError(3029, CreateLeaseAgreementRequest())
        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `AC6 - another agent, an admin and both customers are denied`() {
        listOf(12L, 13L, 14L).forEach { id ->
            userId = id
            val response = createError(3029, CreateLeaseAgreementRequest())
            assertEquals(HttpStatus.FORBIDDEN, response.statusCode, "user $id")
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code, "user $id")
        }
        userId = USER_ID
        admin = true
        val response = createError(3029, CreateLeaseAgreementRequest())
        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `AC6 - a search mandate, a sale listing and an Offer without a lease term are refused`() {
        var response = createError(3018, CreateLeaseAgreementRequest())
        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_LISTING, response.body?.error?.code)

        response = createError(3017, CreateLeaseAgreementRequest())
        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED, response.body?.error?.code)

        response = createError(3019, CreateLeaseAgreementRequest())
        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED, response.body?.error?.code)
    }

    @Test
    fun `AC6 - a mandate not Under offer or without an unclosed accepted Offer is refused`() {
        listOf(3016L, 3021L, 3031L, 3020L, 3022L).forEach { mandateId ->
            val response = createError(mandateId, CreateLeaseAgreementRequest())
            assertEquals(HttpStatus.CONFLICT, response.statusCode, "mandate $mandateId")
            assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, response.body?.error?.code, "mandate $mandateId")
        }
    }

    private fun create(mandateId: Long, request: CreateLeaseAgreementRequest): ResponseEntity<CreateLeaseAgreementResponse> =
        rest.postForEntity("/v1/mandates/$mandateId/lease-agreement", request, CreateLeaseAgreementResponse::class.java)

    private fun createError(mandateId: Long, request: CreateLeaseAgreementRequest): ResponseEntity<ErrorResponse> =
        rest.postForEntity("/v1/mandates/$mandateId/lease-agreement", request, ErrorResponse::class.java)

    private fun leaseCountFor(offerId: Long): Long =
        jdbc.queryForObject("SELECT COUNT(*) FROM T_LEASE_AGREEMENT WHERE offer_id = ?", Long::class.java, offerId)!!
}
