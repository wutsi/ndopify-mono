package com.wutsi.ndopify.offer.server.endpoint

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import com.wutsi.ndopify.contract.dto.UpdateLeaseAgreementRequest
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import com.wutsi.ndopify.contract.server.dao.LeaseAgreementRepository
import com.wutsi.ndopify.contract.server.service.ContractHasher
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.platform.storage.local.StorageServiceLocal
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.junit.jupiter.api.io.TempDir
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import java.io.File
import java.time.LocalDate
import java.util.Date
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Editing a draft Lease agreement: the same Lease agreement keeps its number and type, every editable field is
 * replaced (a blank optional field clears), a stale version or a non-draft is refused, and the field rules, access and
 * eligibility are the server's.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/LeaseAgreementEndpoint.sql",
    ]
)
class UpdateLeaseAgreementEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var contractDao: ContractRepository

    @Autowired
    private lateinit var leaseDao: LeaseAgreementRepository

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @MockitoBean
    private lateinit var storageProvider: StorageServiceProvider

    @TempDir
    lateinit var dir: File

    private var admin = false

    @BeforeTest
    fun setUpStorage() {
        doReturn(StorageServiceLocal(dir.absolutePath, "/storage", 8080)).whenever(storageProvider).get()
    }

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    @Test
    fun `AC4 - updates the same Lease agreement and clears a blank optional value`() {
        val request = UpdateLeaseAgreementRequest(
            leaseStartDate = LocalDate.of(2026, 4, 1),
            ownerIdType = ProofOfIdentityType.PASSPORT,
            ownerIdNumber = "NEW-1",
            renterIdType = ProofOfIdentityType.NATIONAL_ID,
            renterIdNumber = "NEW-2",
            permittedUse = " ",
            restrictions = "Nouvelles restrictions",
            taxesBearer = LeaseChargeBearer.OWNER,
            upkeepBearer = LeaseChargeBearer.OWNER,
            structureBearer = LeaseChargeBearer.RENTER,
            alterationsBearer = LeaseChargeBearer.OWNER,
            utilitiesBearer = LeaseChargeBearer.OWNER,
            specialConditions = "",
            autoRenewal = true,
            version = 0,
        )

        val response = update("ctr-lease-3014", request)

        assertEquals(HttpStatus.OK, response.statusCode)
        val contract = contractDao.findById("ctr-lease-3014").orElseThrow()
        assertEquals("BAIL-2020-000001", contract.number)
        assertEquals(ContractType.LEASE_AGREEMENT, contract.type)
        assertTrue(contract.autoRenewal)
        assertEquals(1L, contract.version)

        val lease = leaseDao.findByContractId("ctr-lease-3014")!!
        assertEquals(LocalDate.of(2026, 4, 1), lease.leaseStartDate)
        assertEquals(ProofOfIdentityType.PASSPORT, lease.ownerIdType)
        assertEquals("NEW-1", lease.ownerIdNumber)
        assertEquals(ProofOfIdentityType.NATIONAL_ID, lease.renterIdType)
        assertEquals("NEW-2", lease.renterIdNumber)
        assertNull(lease.permittedUse)
        assertEquals("Nouvelles restrictions", lease.restrictions)
        assertNull(lease.specialConditions)
        assertEquals(LeaseChargeBearer.OWNER, lease.taxesBearer)
        assertEquals(LeaseChargeBearer.OWNER, lease.upkeepBearer)
        assertEquals(LeaseChargeBearer.RENTER, lease.structureBearer)
        assertEquals(LeaseChargeBearer.OWNER, lease.alterationsBearer)
        assertEquals(LeaseChargeBearer.OWNER, lease.utilitiesBearer)
        assertEquals(3014L, lease.mandateId)
        assertEquals(9004L, lease.offerId)
    }

    @Test
    fun `AC5 - a stale version is refused and nothing changes`() {
        val response = update(
            "ctr-lease-3014",
            UpdateLeaseAgreementRequest(restrictions = "Tentative d'ecrasement", autoRenewal = true, version = 5),
        )

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.CONTRACT_VERSION_CONFLICT, response.body?.error?.code)
        val lease = leaseDao.findByContractId("ctr-lease-3014")!!
        assertEquals("Aucun commerce ni activite professionnelle dans le bien.", lease.restrictions)
        assertFalse(contractDao.findById("ctr-lease-3014").orElseThrow().autoRenewal)
    }

    @Test
    fun `AC5 - after a successful update, the previous version is stale`() {
        assertEquals(HttpStatus.OK, update("ctr-lease-3014", UpdateLeaseAgreementRequest(restrictions = "Premier", version = 0)).statusCode)

        val stale = update("ctr-lease-3014", UpdateLeaseAgreementRequest(restrictions = "Second", version = 0))

        assertEquals(HttpStatus.CONFLICT, stale.statusCode)
        assertEquals(ErrorCode.CONTRACT_VERSION_CONFLICT, stale.body?.error?.code)
        assertEquals("Premier", leaseDao.findByContractId("ctr-lease-3014")!!.restrictions)
    }

    @Test
    fun `AC4 - an awaiting agreement with one signature is not editable`() {
        val response = update("ctr-lease-3030", UpdateLeaseAgreementRequest(restrictions = "Essai", version = 0))

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_EDITABLE, response.body?.error?.code)
        assertEquals("Aucun commerce ni activite professionnelle dans le bien.", leaseDao.findByContractId("ctr-lease-3030")!!.restrictions)
    }

    @Test
    fun `AC5 - a signed, expired or cancelled Lease agreement is refused with its contract code`() {
        listOf(
            "ctr-lease-3028" to ErrorCode.CONTRACT_ALREADY_SIGNED,
            "ctr-lease-3026" to ErrorCode.CONTRACT_EXPIRED,
            "ctr-lease-3041" to ErrorCode.CONTRACT_CANCELLED,
        ).forEach { (leaseId, code) ->
            val response = update(leaseId, UpdateLeaseAgreementRequest(restrictions = "Essai", version = 0))
            assertEquals(HttpStatus.CONFLICT, response.statusCode, leaseId)
            assertEquals(code, response.body?.error?.code, leaseId)
        }
    }

    @Test
    fun `AC6 - updates an awaiting agreement before the first signature and regenerates its contract text`() {
        val deadlineBefore = contractDao.findById("ctr-lease-3027").orElseThrow().signatureDeadline
        val response = update(
            "ctr-lease-3027",
            UpdateLeaseAgreementRequest(
                leaseStartDate = LocalDate.of(2026, 5, 1),
                ownerIdType = ProofOfIdentityType.NATIONAL_ID,
                ownerIdNumber = "FICTIF-000011",
                renterIdType = ProofOfIdentityType.PASSPORT,
                renterIdNumber = "FICTIF-000012",
                permittedUse = "Habitation principale",
                restrictions = "Nouvelles restrictions",
                autoRenewal = true,
                version = 0,
            ),
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        val contract = contractDao.findById("ctr-lease-3027").orElseThrow()
        assertEquals(ContractStatus.PENDING_SIGNATURE, contract.status)
        assertEquals("BAIL-2020-000004", contract.number)
        assertEquals(deadlineBefore, contract.signatureDeadline)
        assertTrue(contract.autoRenewal)
        assertEquals(1L, contract.version)
        val lease = leaseDao.findByContractId("ctr-lease-3027")!!
        assertEquals(LocalDate.of(2026, 5, 1), lease.leaseStartDate)
        assertEquals("Nouvelles restrictions", lease.restrictions)
        assertTrue(contract.contentUrl != "https://storage.example.com/lease/ctr-lease-3027-old.html")
        val path = StorageServiceLocal(dir.absolutePath, "/storage", 8080).pathOf(contract.contentUrl!!)
        val bytes = File(dir, path!!).readBytes()
        assertEquals(ContractHasher.contentHash(bytes), contract.contentHash)
        val html = String(bytes, Charsets.UTF_8)
        assertTrue(html.contains("BAIL-2020-000004"))
        assertTrue(html.contains("Nouvelles restrictions"))
        assertTrue(html.contains("8. Renouvellement automatique"))
        assertFalse(smtp.waitForIncomingEmail(1000, 1), "no email expected on an edit")
    }

    @Test
    fun `AC5 - an invalid field answers 400 naming it and writes nothing`() {
        val invalid = listOf(
            "ownerIdNumber" to UpdateLeaseAgreementRequest(ownerIdNumber = "AB 1234", version = 0),
            "renterIdNumber" to UpdateLeaseAgreementRequest(renterIdNumber = "P.99", version = 0),
            "ownerIdNumber" to UpdateLeaseAgreementRequest(ownerIdNumber = "A".repeat(101), version = 0),
            "permittedUse" to UpdateLeaseAgreementRequest(permittedUse = "a".repeat(2001), version = 0),
            "restrictions" to UpdateLeaseAgreementRequest(restrictions = "a".repeat(2001), version = 0),
            "specialConditions" to UpdateLeaseAgreementRequest(specialConditions = "a".repeat(2001), version = 0),
            "ownerIdType" to UpdateLeaseAgreementRequest(ownerIdType = ProofOfIdentityType.UNKNOWN, version = 0),
            "renterIdType" to UpdateLeaseAgreementRequest(renterIdType = ProofOfIdentityType.UNKNOWN, version = 0),
            "taxesBearer" to UpdateLeaseAgreementRequest(taxesBearer = LeaseChargeBearer.UNKNOWN, version = 0),
            "upkeepBearer" to UpdateLeaseAgreementRequest(upkeepBearer = LeaseChargeBearer.UNKNOWN, version = 0),
            "structureBearer" to UpdateLeaseAgreementRequest(structureBearer = LeaseChargeBearer.UNKNOWN, version = 0),
            "alterationsBearer" to UpdateLeaseAgreementRequest(alterationsBearer = LeaseChargeBearer.UNKNOWN, version = 0),
            "utilitiesBearer" to UpdateLeaseAgreementRequest(utilitiesBearer = LeaseChargeBearer.UNKNOWN, version = 0),
        )

        invalid.forEach { (field, request) ->
            val response = update("ctr-lease-3014", request)
            assertEquals(HttpStatus.BAD_REQUEST, response.statusCode, field)
            assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code, field)
            assertEquals(field, response.body?.error?.parameter?.name, field)
        }
        assertEquals("Habitation principale", leaseDao.findByContractId("ctr-lease-3014")!!.permittedUse)
        assertEquals(0L, contractDao.findById("ctr-lease-3014").orElseThrow().version)
    }

    @Test
    fun `AC6 - anonymous is unauthorized`() {
        anonymousUser = true
        val response = rest.postForEntity(
            "/v1/lease-agreements/ctr-3014",
            UpdateLeaseAgreementRequest(version = 0),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
    }

    @Test
    fun `AC6 - unknown, another tenant's, non-lease and rowless Lease agreements are not found`() {
        listOf("ctr-unknown", "ctr-lease-9", "ctr-3014", "ctr-lease-empty").forEach { leaseId ->
            val response = update(leaseId, UpdateLeaseAgreementRequest(version = 0))
            assertEquals(HttpStatus.NOT_FOUND, response.statusCode, leaseId)
            assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_FOUND, response.body?.error?.code, leaseId)
        }
    }

    @Test
    fun `AC6 - another agent, an admin and both customers are denied`() {
        listOf(12L, 13L, 14L).forEach { id ->
            userId = id
            val response = update("ctr-lease-3014", UpdateLeaseAgreementRequest(version = 0))
            assertEquals(HttpStatus.FORBIDDEN, response.statusCode, "user $id")
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code, "user $id")
        }
        userId = USER_ID
        admin = true
        val response = update("ctr-lease-3014", UpdateLeaseAgreementRequest(version = 0))
        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `AC6 - once the mandate left Under offer, the update is refused`() {
        jdbc.update("UPDATE T_MANDATE SET status = 'APPROVED' WHERE id = 3014")

        val response = update("ctr-lease-3014", UpdateLeaseAgreementRequest(restrictions = "Essai", version = 0))

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, response.body?.error?.code)
        assertEquals("Aucun commerce ni activite professionnelle dans le bien.", leaseDao.findByContractId("ctr-lease-3014")!!.restrictions)
    }

    @Test
    fun `AC6 - once the accepted Offer is no longer current, the update is refused`() {
        jdbc.update("UPDATE T_OFFER SET closed_at = NOW() WHERE id = 9004")

        val response = update("ctr-lease-3014", UpdateLeaseAgreementRequest(restrictions = "Essai", version = 0))

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, response.body?.error?.code)
        assertEquals("Aucun commerce ni activite professionnelle dans le bien.", leaseDao.findByContractId("ctr-lease-3014")!!.restrictions)
    }

    private fun update(leaseId: String, request: UpdateLeaseAgreementRequest): ResponseEntity<ErrorResponse> =
        rest.postForEntity("/v1/lease-agreements/$leaseId", request, ErrorResponse::class.java)
}
