package com.wutsi.ndopify.contract.server.endpoint

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.GetContractResponse
import com.wutsi.ndopify.contract.dto.GetContractSignatureResponse
import com.wutsi.ndopify.contract.dto.SignContractRequest
import com.wutsi.ndopify.contract.server.dao.ContractPartyRepository
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import com.wutsi.ndopify.contract.server.event.ContractExpiredEvent
import com.wutsi.ndopify.contract.server.event.ContractRenewalReminderEvent
import com.wutsi.ndopify.contract.server.event.ContractRenewedEvent
import com.wutsi.ndopify.contract.server.job.ContractJobs
import com.wutsi.ndopify.contract.server.service.ContractHasher
import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.platform.storage.local.StorageServiceLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import jakarta.mail.Multipart
import jakarta.mail.internet.MimeMessage
import org.junit.jupiter.api.io.TempDir
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.event.ApplicationEvents
import org.springframework.test.context.event.RecordApplicationEvents
import org.springframework.test.context.jdbc.Sql
import java.io.ByteArrayInputStream
import java.io.File
import java.time.ZoneId
import java.util.Date
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The lifecycle of a signed Lease agreement: the last signature generates the signed PDF and e-mails it to the Owner,
 * the Renter and the listing Agent; an unsigned one expires at its deadline; a signed one renews, reminds and can stop
 * renewing, its e-mails reaching its signing parties only.
 */
@RecordApplicationEvents
@Sql(value = ["/db/test/clean.sql", "/db/test/contract/LeaseAgreementLifecycleEndpoint.sql"])
class LeaseAgreementLifecycleEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var contractDao: ContractRepository

    @Autowired
    private lateinit var partyDao: ContractPartyRepository

    @Autowired
    private lateinit var contractService: ContractService

    @Autowired
    private lateinit var jobs: ContractJobs

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Autowired
    private lateinit var events: ApplicationEvents

    @MockitoBean
    private lateinit var storageProvider: StorageServiceProvider

    @TempDir
    lateinit var dir: File

    private var app = ApplicationCode.E_SIGNATURE

    override val application: String
        get() = app

    private lateinit var storage: StorageServiceLocal

    private val content = "<html><body><p>Contrat de bail BAIL-2026-000001</p></body></html>".toByteArray()

    @BeforeTest
    override fun setUp() {
        super.setUp()
        storage = StorageServiceLocal(dir.absolutePath, "/storage", 8080)
        doReturn(storage).whenever(storageProvider).get()

        val path = "lease-agreements/c-lease-1/content.html"
        storage.store(path, ByteArrayInputStream(content), "text/html")
        jdbc.update(
            "UPDATE T_CONTRACT SET content_url=?, content_hash=? WHERE id='c-lease-1'",
            storage.publicUrl(path).toString(),
            ContractHasher.contentHash(content),
        )
    }

    @Test
    fun `AC5 - the last signature signs the lease agreement, generates its signed PDF and e-mails it to the three parties`() {
        userId = 12L
        val response = rest.postForEntity(
            "/v1/contracts/c-lease-1/sign",
            SignContractRequest(
                partyId = "cp-renter-1",
                ipAddress = "10.0.0.20",
                userAgent = "Mozilla/5.0",
                contentHash = ContractHasher.contentHash(content),
            ),
            Any::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        val contract = contractDao.findById("c-lease-1").orElseThrow()
        assertEquals(ContractStatus.SIGNED, contract.status)
        assertNotNull(contract.signedAt)
        assertNotNull(contract.validFrom)
        val expectedUntil = Date.from(
            contract.validFrom!!.toInstant().atZone(ZoneId.of("Africa/Douala")).plusMonths(12).toInstant()
        )
        assertEquals(expectedUntil.time, contract.validUntil!!.time)

        var signedUrl: String? = null
        for (i in 1..50) {
            signedUrl = contractDao.findById("c-lease-1").orElseThrow().signedContentUrl
            if (signedUrl != null) break
            Thread.sleep(200)
        }
        assertNotNull(signedUrl)
        val pdfPath = storage.pathOf(signedUrl)
        assertNotNull(pdfPath)
        assertTrue(pdfPath.startsWith("lease-agreements/c-lease-1/BAIL-2026-000001-"), pdfPath)
        assertTrue(pdfPath.endsWith(".pdf"), pdfPath)
        val pdf = File(dir, pdfPath).readBytes()
        assertEquals("%PDF", String(pdf.copyOfRange(0, 4), Charsets.US_ASCII))
        assertEquals(ContractHasher.contentHash(pdf), contractDao.findById("c-lease-1").orElseThrow().signedContentHash)

        assertTrue(smtp.waitForIncomingEmail(5000, 3), "three emails expected")
        assertFalse(smtp.waitForIncomingEmail(1000, 4), "only three emails expected")
        val messages = smtp.receivedMessages
        assertEquals(3, messages.size)
        assertEquals(
            setOf("owner@example.com", "renter@example.com", "agent@example.com"),
            messages.map { message -> recipientEmail(message) }.toSet(),
        )
        messages.forEach { message ->
            assertEquals("Ndopify: Votre contrat BAIL-2026-000001 signé", message.subject)
            assertEquals(listOf("contrat-BAIL-2026-000001.pdf"), attachmentNames(message))
            val body = mailBodyOf(message)
            assertTrue(body.contains("Contrat de bail"))
            assertFalse(body.contains("FICTIF"))
        }

        val renter = partyDao.findById("cp-renter-1").get()
        val check = rest.getForEntity(
            "/v1/contracts/c-lease-1/signatures/${renter.signatureHash}",
            GetContractSignatureResponse::class.java,
        )
        assertEquals(HttpStatus.OK, check.statusCode)
        assertEquals("BAIL-2026-000001", check.body!!.signature.contractNumber)
        assertEquals("Synthetic Renter", check.body!!.signature.legalName)

        val again = rest.postForEntity(
            "/v1/contracts/c-lease-1/sign",
            SignContractRequest(partyId = "cp-renter-1", contentHash = ContractHasher.contentHash(content)),
            ErrorResponse::class.java,
        )
        assertEquals(HttpStatus.CONFLICT, again.statusCode)
        assertEquals(ErrorCode.CONTRACT_NOT_PENDING, again.body?.error?.code)
    }

    @Test
    fun `AC7 - an unsigned lease agreement expires at its deadline and the signed auto-renewal-off one at its end date`() {
        userId = 12L
        val late = rest.postForEntity(
            "/v1/contracts/c-lease-2/sign",
            SignContractRequest(
                partyId = "cp-renter-2",
                contentHash = "1".repeat(64),
            ),
            ErrorResponse::class.java,
        )
        assertEquals(HttpStatus.CONFLICT, late.statusCode)
        assertEquals(ErrorCode.CONTRACT_EXPIRED, late.body?.error?.code)

        jobs.expire()

        assertEquals(
            mapOf(
                "c-lease-1" to ContractStatus.PENDING_SIGNATURE,
                "c-lease-2" to ContractStatus.EXPIRED,
                "c-lease-3" to ContractStatus.PENDING_SIGNATURE,
                "c-lease-4" to ContractStatus.EXPIRED,
                "c-lease-5" to ContractStatus.SIGNED,
                "c-lease-6" to ContractStatus.SIGNED,
            ),
            statuses(),
        )
        assertEquals(
            setOf("c-lease-2", "c-lease-4"),
            events.stream(ContractExpiredEvent::class.java).map { event -> event.contractId }.toList().toSet(),
        )

        val refund = rest.postForEntity(
            "/v1/contracts/c-lease-2/sign",
            SignContractRequest(partyId = "cp-renter-2", contentHash = "1".repeat(64)),
            ErrorResponse::class.java,
        )
        assertEquals(HttpStatus.CONFLICT, refund.statusCode)
        assertEquals(ErrorCode.CONTRACT_EXPIRED, refund.body?.error?.code)
    }

    @Test
    fun `AC8 - a signed lease agreement renews for the same term and e-mails its signing parties only`() {
        jobs.renew()
        TenantContext.set(TENANT_ID)

        assertEquals(
            listOf("c-lease-5"),
            events.stream(ContractRenewedEvent::class.java).map { event -> event.contractId }.toList(),
        )
        val contract = contractDao.findById("c-lease-5").orElseThrow()
        val renewals = contractService.findRenewals(contract)
        assertEquals(1, renewals.size)
        val renewal = renewals.single()
        val expectedUntil = Date.from(
            renewal.renewedAt.toInstant().atZone(ZoneId.of("Africa/Douala")).plusMonths(12).toInstant()
        )
        assertEquals(expectedUntil.time, renewal.validUntil.time)
        assertEquals(expectedUntil.time, contract.validUntil!!.time)

        assertTrue(smtp.waitForIncomingEmail(5000, 2), "two emails expected")
        assertFalse(smtp.waitForIncomingEmail(1000, 3), "only two emails expected")
        val messages = smtp.receivedMessages
        assertEquals(setOf("owner@example.com", "renter@example.com"), messages.map { message -> recipientEmail(message) }.toSet())
        messages.forEach { message ->
            assertEquals("Votre contrat BAIL-2026-000005 a été renouvelé", message.subject)
        }

        events.clear()
        jobs.renew()
        TenantContext.set(TENANT_ID)
        assertEquals(0, events.stream(ContractRenewedEvent::class.java).count())
        assertEquals(1, contractService.findRenewals(contractDao.findById("c-lease-5").orElseThrow()).size)
    }

    @Test
    fun `AC8 - a due lease agreement reminds its signing parties only, once per term`() {
        jobs.remind()

        assertEquals(
            listOf("c-lease-6"),
            events.stream(ContractRenewalReminderEvent::class.java).map { event -> event.contractId }.toList(),
        )
        assertTrue(smtp.waitForIncomingEmail(5000, 2), "two emails expected")
        assertFalse(smtp.waitForIncomingEmail(1000, 3), "only two emails expected")
        val messages = smtp.receivedMessages
        assertEquals(setOf("owner@example.com", "renter@example.com"), messages.map { message -> recipientEmail(message) }.toSet())
        messages.forEach { message ->
            assertTrue(message.subject.startsWith("Votre contrat BAIL-2026-000006 arrive à échéance le "), message.subject)
        }

        events.clear()
        jobs.remind()
        assertEquals(0, events.stream(ContractRenewalReminderEvent::class.java).count())
    }

    @Test
    fun `AC8 - a signing party stops the lease agreement's renewal and its signing parties are told and an admin cannot`() {
        userId = 12L
        val before = contractDao.findById("c-lease-6").orElseThrow()
        val view = rest.getForEntity("/v1/contracts/c-lease-6", GetContractResponse::class.java)
        assertEquals(HttpStatus.OK, view.statusCode)
        assertFalse(view.body!!.contract.renewalEnded)

        asAdmin {
            val denied = rest.postForEntity("/v1/contracts/c-lease-6/stop-renewal", null, ErrorResponse::class.java)
            assertEquals(HttpStatus.FORBIDDEN, denied.statusCode)
            assertEquals(ErrorCode.CONTRACT_ACCESS_DENIED, denied.body?.error?.code)
        }
        assertTrue(contractDao.findById("c-lease-6").orElseThrow().autoRenewal)

        val response = rest.postForEntity("/v1/contracts/c-lease-6/stop-renewal", null, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val after = contractDao.findById("c-lease-6").orElseThrow()
        assertFalse(after.autoRenewal)
        assertEquals(before.validUntil!!.time, after.validUntil!!.time)
        assertEquals(before.validFrom!!.time, after.validFrom!!.time)
        assertEquals(before.status, after.status)

        assertTrue(smtp.waitForIncomingEmail(5000, 2), "two emails expected")
        assertFalse(smtp.waitForIncomingEmail(1000, 3), "only two emails expected")
        val messages = smtp.receivedMessages
        assertEquals(setOf("owner@example.com", "renter@example.com"), messages.map { message -> recipientEmail(message) }.toSet())
        messages.forEach { message ->
            assertEquals("Renouvellement automatique arrêté pour votre contrat", message.subject)
        }
    }

    private fun statuses(): Map<String, ContractStatus> =
        jdbc.queryForList("SELECT id, status FROM T_CONTRACT").associate { row ->
            row["id"] as String to ContractStatus.valueOf(row["status"] as String)
        }

    private fun recipientEmail(message: MimeMessage): String =
        message.allRecipients.single().toString().substringAfter("<").substringBefore(">")

    private fun attachmentNames(message: MimeMessage): List<String> {
        val content = message.content
        if (content !is Multipart) return emptyList()
        return (0 until content.count).mapNotNull { content.getBodyPart(it).fileName }
    }
}
