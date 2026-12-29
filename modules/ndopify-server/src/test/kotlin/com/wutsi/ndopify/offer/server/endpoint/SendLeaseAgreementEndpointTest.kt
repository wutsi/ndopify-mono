package com.wutsi.ndopify.offer.server.endpoint

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.contract.dto.ContractStatus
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
import java.util.Date
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Sending and resending a Lease agreement: only its listing Agent, only a complete draft or an awaiting agreement
 * with no signature, the frozen contract text, the deadline, and the signature e-mails to the Owner and the Renter.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/LeaseAgreementEndpoint.sql",
    ]
)
class SendLeaseAgreementEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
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

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    private val storage: StorageServiceLocal
        get() = StorageServiceLocal(dir.absolutePath, "/storage", 8080)

    @BeforeTest
    fun setUpStorage() {
        doReturn(storage).whenever(storageProvider).get()
    }

    @Test
    fun `AC1 - an incomplete draft names the first missing field in the fixed order and writes nothing`() {
        listOf(
            "ctr-lease-3037" to "leaseStartDate",
            "ctr-lease-3038" to "ownerIdType",
            "ctr-lease-3039" to "ownerIdNumber",
            "ctr-lease-3040" to "renterIdType",
            "ctr-lease-3042" to "renterIdNumber",
        ).forEach { (leaseId, field) ->
            val response = sendError(leaseId)
            assertEquals(HttpStatus.BAD_REQUEST, response.statusCode, leaseId)
            assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code, leaseId)
            assertEquals(field, response.body?.error?.parameter?.name, leaseId)
            val contract = contractDao.findById(leaseId).orElseThrow()
            assertEquals(ContractStatus.DRAFT, contract.status, leaseId)
            assertEquals(0L, contract.version, leaseId)
            assertEquals(null, contract.contentHash, leaseId)
        }
        assertFalse(smtp.waitForIncomingEmail(1000, 1), "no email expected")
    }

    @Test
    fun `AC1 - anonymous is unauthorized`() {
        anonymousUser = true
        val response = rest.postForEntity("/v1/lease-agreements/ctr-lease-3014/send", null, ErrorResponse::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
    }

    @Test
    fun `AC1 - unknown, non-lease and another tenant's Lease agreements are not found`() {
        listOf("ctr-unknown", "ctr-3014").forEach { leaseId ->
            val response = sendError(leaseId)
            assertEquals(HttpStatus.NOT_FOUND, response.statusCode, leaseId)
            assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_FOUND, response.body?.error?.code, leaseId)
        }

        overrideTenantId = 2L
        userId = 21L
        val response = sendError("ctr-lease-3014")
        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `AC1 - another agent, an admin and both customers are denied`() {
        listOf(12L, 13L, 14L).forEach { id ->
            userId = id
            val response = sendError("ctr-lease-3014")
            assertEquals(HttpStatus.FORBIDDEN, response.statusCode, "user $id")
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code, "user $id")
        }
        userId = USER_ID
        admin = true
        val response = sendError("ctr-lease-3014")
        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
        assertEquals(ContractStatus.DRAFT, contractDao.findById("ctr-lease-3014").orElseThrow().status)
    }

    @Test
    fun `AC1 - a search mandate, a sale listing and an Offer without a lease term are refused`() {
        var response = sendError("ctr-lease-3033")
        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_LISTING, response.body?.error?.code)

        response = sendError("ctr-lease-3034")
        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED, response.body?.error?.code)

        response = sendError("ctr-lease-3019")
        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.LEASE_AGREEMENT_NOT_ALLOWED, response.body?.error?.code)
    }

    @Test
    fun `AC1 - a mandate not Under offer or whose accepted Offer is not current is refused`() {
        listOf("ctr-lease-3035", "ctr-lease-3036").forEach { leaseId ->
            val response = sendError(leaseId)
            assertEquals(HttpStatus.CONFLICT, response.statusCode, leaseId)
            assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, response.body?.error?.code, leaseId)
        }
        assertEquals(ContractStatus.DRAFT, contractDao.findById("ctr-lease-3014").orElseThrow().status)
    }

    @Test
    fun `AC1 - a closed accepted Offer is refused`() {
        jdbc.update("UPDATE T_OFFER SET closed_at = NOW() WHERE id = 9004")

        val response = sendError("ctr-lease-3014")

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, response.body?.error?.code)
        assertEquals(ContractStatus.DRAFT, contractDao.findById("ctr-lease-3014").orElseThrow().status)
    }

    @Test
    fun `AC1 - a cancelled, expired, signed or one-signed agreement is refused and nothing changes`() {
        listOf(
            "ctr-lease-3041" to ErrorCode.CONTRACT_CANCELLED,
            "ctr-lease-3026" to ErrorCode.CONTRACT_EXPIRED,
            "ctr-lease-3028" to ErrorCode.CONTRACT_ALREADY_SIGNED,
            "ctr-lease-3030" to ErrorCode.LEASE_AGREEMENT_NOT_EDITABLE,
        ).forEach { (leaseId, code) ->
            val before = contractDao.findById(leaseId).orElseThrow()
            val response = sendError(leaseId)
            assertEquals(HttpStatus.CONFLICT, response.statusCode, leaseId)
            assertEquals(code, response.body?.error?.code, leaseId)
            val after = contractDao.findById(leaseId).orElseThrow()
            assertEquals(before.status, after.status, leaseId)
            assertEquals(before.version, after.version, leaseId)
            assertEquals(before.contentUrl, after.contentUrl, leaseId)
        }
        assertFalse(smtp.waitForIncomingEmail(1000, 1), "no email expected")
    }

    @Test
    fun `AC2 - sends a complete draft, freezes the contract text and e-mails the Owner and the Renter`() {
        val response = rest.postForEntity("/v1/lease-agreements/ctr-lease-3014/send", null, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val contract = contractDao.findById("ctr-lease-3014").orElseThrow()
        assertEquals(ContractStatus.PENDING_SIGNATURE, contract.status)
        assertNotNull(contract.signatureRequestedAt)
        val deadline = contract.signatureDeadline!!
        val sevenDays = 7L * 24 * 60 * 60 * 1000
        assertTrue(deadline.time - contract.signatureRequestedAt!!.time in (sevenDays - 1000)..(sevenDays + 1000))
        assertTrue(deadline.after(Date()))
        val url = contract.contentUrl
        assertNotNull(url)
        val path = storage.pathOf(url)
        assertNotNull(path)
        assertTrue(path.startsWith("lease-agreements/ctr-lease-3014/"), path)
        assertTrue(path.endsWith(".html"), path)
        val bytes = File(dir, path).readBytes()
        assertEquals(ContractHasher.contentHash(bytes), contract.contentHash)
        val html = String(bytes, Charsets.UTF_8)
        listOf(
            "Contrat de bail",
            "BAIL-2020-000001",
            "soussign",
            "FICTIF-000001",
            "FICTIF-000002",
            "1. Objet du bail",
            "2026-02-01",
        ).forEach { text -> assertTrue(html.contains(text), "missing in stored contract: $text") }

        assertTrue(smtp.waitForIncomingEmail(5000, 2), "no email received")
        assertFalse(smtp.waitForIncomingEmail(1000, 3), "only two emails expected")
        val messages = smtp.receivedMessages.sortedBy { message -> message.allRecipients.single().toString() }
        assertEquals(
            listOf("Synthetic Owner <owner@example.com>", "Synthetic Renter <renter@example.com>"),
            messages.map { message -> message.allRecipients.single().toString() },
        )
        messages.forEach { message ->
            assertEquals("Ndopify: Votre contrat BAIL-2020-000001 est prêt à être signé", message.subject)
            val body = message.content.toString()
            assertTrue(body.contains("Contrat de bail"))
            assertTrue(body.contains("BAIL-2020-000001"))
            assertFalse(body.contains("FICTIF-000001"))
            assertFalse(body.contains("FICTIF-000002"))
        }
        assertTrue(messages[0].content.toString().contains("https://sign.ndopify.com/sign/cp-owner-3014"))
        assertTrue(messages[1].content.toString().contains("https://sign.ndopify.com/sign/cp-renter-3014"))
        assertTrue(smtp.receivedMessages.none { message -> message.allRecipients.any { it.toString().contains("kim.possible") } })
    }

    @Test
    fun `AC2 AC6 - resending an awaiting agreement resets the deadline, keeps the contract text and re-emails the parties`() {
        assertEquals(HttpStatus.OK, rest.postForEntity("/v1/lease-agreements/ctr-lease-3014/send", null, Any::class.java).statusCode)
        assertTrue(smtp.waitForIncomingEmail(5000, 2), "no email received")
        val first = contractDao.findById("ctr-lease-3014").orElseThrow()
        val oldDeadline = Date.from(java.time.Instant.parse("2020-01-01T00:00:00Z"))
        jdbc.update("UPDATE T_CONTRACT SET signature_deadline = ? WHERE id = 'ctr-lease-3014'", oldDeadline)

        val response = rest.postForEntity("/v1/lease-agreements/ctr-lease-3014/send", null, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val contract = contractDao.findById("ctr-lease-3014").orElseThrow()
        assertEquals(ContractStatus.PENDING_SIGNATURE, contract.status)
        assertEquals(first.contentUrl, contract.contentUrl)
        assertEquals(first.contentHash, contract.contentHash)
        assertNotNull(contract.signatureDeadline)
        assertNotEquals(oldDeadline.time, contract.signatureDeadline!!.time)
        assertTrue(contract.signatureDeadline!!.after(Date(System.currentTimeMillis() + 6L * 24 * 60 * 60 * 1000)))

        assertTrue(smtp.waitForIncomingEmail(5000, 4), "two more emails expected")
        assertFalse(smtp.waitForIncomingEmail(1000, 5), "only two more emails expected")
        val messages = smtp.receivedMessages
        assertEquals(4, messages.size)
        assertEquals(2, messages.count { message -> message.allRecipients.single().toString().contains("owner@example.com") })
        assertEquals(2, messages.count { message -> message.allRecipients.single().toString().contains("renter@example.com") })
        messages.forEach { message ->
            assertEquals("Ndopify: Votre contrat BAIL-2020-000001 est prêt à être signé", message.subject)
        }
    }

    private fun sendError(leaseId: String): ResponseEntity<ErrorResponse> =
        rest.postForEntity("/v1/lease-agreements/$leaseId/send", null, ErrorResponse::class.java)
}
