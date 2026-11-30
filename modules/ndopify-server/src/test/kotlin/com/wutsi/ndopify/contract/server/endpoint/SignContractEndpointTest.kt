package com.wutsi.ndopify.contract.server.endpoint

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.SignContractRequest
import com.wutsi.ndopify.contract.server.dao.ContractPartyRepository
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import com.wutsi.ndopify.contract.server.service.ContractHasher
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.platform.storage.local.StorageServiceLocal
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import org.junit.jupiter.api.io.TempDir
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import java.io.ByteArrayInputStream
import java.io.File
import java.time.ZoneId
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Signed by the party itself: user 11 is party 100, user 12 party 101. */
@Sql(value = ["/db/test/clean.sql", "/db/test/contract/SignContractEndpoint.sql"])
class SignContractEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    companion object {
        private const val SIGNATURE_HASH = "3333333333333333333333333333333333333333333333333333333333333333" // cp-21's
        private const val CONTENT_HASH =
            "1111111111111111111111111111111111111111111111111111111111111111" // Of every contract but c-10
    }

    override val application = ApplicationCode.E_SIGNATURE

    @Autowired
    private lateinit var dao: ContractRepository

    @Autowired
    private lateinit var partyDao: ContractPartyRepository

    @Autowired
    private lateinit var mandateDao: MandateRepository

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    // The signed PDF goes into a local storage of a temporary directory
    @MockitoBean
    private lateinit var storageProvider: StorageServiceProvider

    @TempDir
    lateinit var dir: File

    private fun request(
        partyId: String,
        contentHash: String = CONTENT_HASH,
        ipAddress: String? = "192.168.1.10",
        userAgent: String? = "Mozilla/5.0 (iPhone)",
    ) = SignContractRequest(
        partyId = partyId,
        ipAddress = ipAddress,
        userAgent = userAgent,
        contentHash = contentHash,
    )

    @Test
    fun `first signature`() {
        val response = rest.postForEntity("/v1/contracts/c-1/sign", request("cp-11"), Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)

        val contract = dao.findById("c-1").get()
        assertEquals(ContractStatus.PENDING_SIGNATURE, contract.status)
        assertNull(contract.signedAt)
        assertNull(contract.validFrom) // Only from the last signature
        assertNull(contract.validUntil)

        val party = partyDao.findById("cp-11").get()
        assertTrue(party.signed)
        assertEquals("192.168.1.10", party.ipAddress)
        assertEquals("Mozilla/5.0 (iPhone)", party.userAgent)
        assertNotNull(party.signedAt)
        assertFalse(partyDao.findById("cp-12").get().signed)

        // Recomputable from what's stored: the contract's content hash and the party's signature, salted
        assertTrue(Regex("[0-9a-f]{32}").matches(party.signatureSalt!!))
        assertEquals(ContractHasher.signatureHash(contract, party), party.signatureHash)
        assertNull(partyDao.findById("cp-12").get().signatureHash)
        assertNull(contract.signedContentUrl) // Only once signed by all
        assertEquals(MandateStatus.PENDING_APPROVAL, mandateDao.findById(1L).get().status) // Not signed by all yet
    }

    @Test
    fun `last signature signs the contract`() {
        userId = 12L

        val response = rest.postForEntity("/v1/contracts/c-2/sign", request("cp-22"), Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)

        val contract = dao.findById("c-2").get()
        assertEquals(ContractStatus.SIGNED, contract.status)
        assertNotNull(contract.signedAt)
        assertTrue(partyDao.findByContract(contract).all { party -> party.signed })

        // The earlier signature's hash is left as it was
        val party = partyDao.findById("cp-22").get()
        assertEquals(ContractHasher.signatureHash(contract, party), party.signatureHash)
        assertEquals(SIGNATURE_HASH, partyDao.findById("cp-21").get().signatureHash)

        // Valid from the last signature, for its 6 months (in the tenant's time zone)
        assertEquals(contract.signedAt.time, contract.validFrom?.time)
        val validUntil = contract.validFrom!!.toInstant().atZone(ZoneId.of("Africa/Douala")).plusMonths(6).toInstant()
        assertEquals(Date.from(validUntil).time, contract.validUntil?.time)

        // ContractSignedEvent: its mandate is approved, and its agent told
        assertEquals(MandateStatus.APPROVED, mandateDao.findById(2L).get().status)

        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        val messages = smtp.receivedMessages
        assertEquals(1, messages.size)
        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 2", messages[0].subject)
        assertEquals("Kim Possible <kim.possible@gmail.com>", messages[0].allRecipients.single().toString())

        val body = messages[0].content.toString()
        assertTrue(body.contains("Ray Sponsible"))
        assertTrue(body.contains("MNDT-2024-000002"))
        assertTrue(body.contains("https://partner.ndopify.com/mandates/2"))
    }

    @Test
    fun `last signature generates the signed PDF`() {
        val storage = StorageServiceLocal(dir.absolutePath, "/storage", 8080)
        doReturn(storage).whenever(storageProvider).get()
        val content = "<html><body><p>Mandat</p></body></html>".toByteArray()
        storage.store("mandates/2/c-2.html", ByteArrayInputStream(content), "text/html")
        val contentHash = ContractHasher.contentHash(content)
        jdbc.update(
            "UPDATE T_CONTRACT SET content_url=?, content_hash=? WHERE id='c-2'",
            storage.publicUrl("mandates/2/c-2.html").toString(),
            contentHash,
        )
        userId = 12L

        rest.postForEntity("/v1/contracts/c-2/sign", request("cp-22", contentHash), Any::class.java)

        // Asynchronously, after the signature's commit
        var url: String? = null
        for (i in 1..50) {
            url = dao.findById("c-2").get().signedContentUrl
            if (url != null) break
            Thread.sleep(200)
        }
        val pdfPath = storage.pathOf(url!!)!!
        assertTrue(pdfPath.startsWith("mandates/2/MNDT-2024-000002-"), pdfPath)
        assertTrue(File(dir, pdfPath).exists())
    }

    @Test
    fun `salts differ`() {
        rest.postForEntity("/v1/contracts/c-1/sign", request("cp-11"), Any::class.java)
        userId = 12L
        rest.postForEntity("/v1/contracts/c-1/sign", request("cp-12"), Any::class.java)

        // Same IP address and user agent: only the salt keeps the hashes apart
        val first = partyDao.findById("cp-11").get()
        val second = partyDao.findById("cp-12").get()
        assertTrue(first.signed && second.signed)
        assertNotEquals(first.signatureSalt, second.signatureSalt)
    }

    @Test
    fun `mandate no longer waiting for approval`() {
        val response = rest.postForEntity("/v1/contracts/c-6/sign", request("cp-61"), Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(ContractStatus.SIGNED, dao.findById("c-6").get().status)
        assertEquals(MandateStatus.CANCELLED, mandateDao.findById(6L).get().status)
        assertFalse(smtp.waitForIncomingEmail(1000, 1), "no email expected")
    }

    @Test
    fun `contract without mandate`() {
        val response = rest.postForEntity("/v1/contracts/c-7/sign", request("cp-71"), Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(ContractStatus.SIGNED, dao.findById("c-7").get().status)
        assertNull(mandateDao.findByContractId("c-7"))
    }

    @Test
    fun `parties that don't sign are not waited for`() {
        val response = rest.postForEntity("/v1/contracts/c-8/sign", request("cp-81"), Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(ContractStatus.SIGNED, dao.findById("c-8").get().status)
        assertFalse(partyDao.findById("cp-82").get().signed)
    }

    @Test
    fun `party whose signature is not required`() {
        userId = 12L

        assertConflict("c-8", "cp-82", ErrorCode.CONTRACT_PARTY_SIGNATURE_NOT_REQUIRED)
        assertFalse(partyDao.findById("cp-82").get().signed)
    }

    @Test
    fun `party already signed`() {
        assertConflict("c-2", "cp-21", ErrorCode.CONTRACT_PARTY_ALREADY_SIGNED)

        assertEquals(SIGNATURE_HASH, partyDao.findById("cp-21").get().signatureHash)
    }

    @Test
    fun `content hash of the content shown, in any case`() {
        val response = rest.postForEntity(
            "/v1/contracts/c-1/sign",
            request("cp-11", " ${CONTENT_HASH.uppercase()} "),
            Any::class.java
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        assertTrue(partyDao.findById("cp-11").get().signed)
    }

    @Test
    fun `content hash of another content`() {
        assertConflict("c-1", "cp-11", ErrorCode.CONTRACT_CONTENT_MISMATCH, "2".repeat(64))
        assertFalse(partyDao.findById("cp-11").get().signed)
    }

    @Test
    fun `contract without content hash`() {
        assertConflict("c-10", "cp-101", ErrorCode.CONTRACT_CONTENT_MISMATCH)
        assertFalse(partyDao.findById("cp-101").get().signed)
    }

    @Test
    fun `without content hash`() {
        val response = rest.postForEntity("/v1/contracts/c-1/sign", request("cp-11", ""), ErrorResponse::class.java)

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
        assertFalse(partyDao.findById("cp-11").get().signed)
    }

    @Test
    fun `IPv6 address`() {
        val ipAddress = "2001:db8:85a3::8a2e:370:7334"
        val response =
            rest.postForEntity("/v1/contracts/c-1/sign", request("cp-11", ipAddress = ipAddress), Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(ipAddress, partyDao.findById("cp-11").get().ipAddress)
    }

    @Test
    fun `longest user agent`() {
        val userAgent = "a".repeat(1024)
        val response =
            rest.postForEntity("/v1/contracts/c-1/sign", request("cp-11", userAgent = userAgent), Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(userAgent, partyDao.findById("cp-11").get().userAgent)
    }

    @Test
    fun `without IP address nor user agent`() {
        val response = rest.postForEntity(
            "/v1/contracts/c-1/sign",
            request("cp-11", ipAddress = null, userAgent = null),
            Any::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        assertTrue(partyDao.findById("cp-11").get().signed)
    }

    @Test
    fun `IP address too long`() {
        assertInvalid(request("cp-11", ipAddress = "1".repeat(46)))
    }

    @Test
    fun `IPv6 address with a scope too long`() {
        assertInvalid(request("cp-11", ipAddress = "fe80::1%" + "e".repeat(45)))
    }

    @Test
    fun `not an IP address`() {
        assertInvalid(request("cp-11", ipAddress = "localhost"), "ipAddress")
        assertInvalid(request("cp-11", ipAddress = "256.1.1.1"), "ipAddress")
        assertInvalid(request("cp-11", ipAddress = ""), "ipAddress")
    }

    @Test
    fun `user agent too long`() {
        assertInvalid(request("cp-11", userAgent = "a".repeat(1025)))
    }

    @Test
    fun `contract already signed`() {
        assertConflict("c-3", "cp-31", ErrorCode.CONTRACT_NOT_PENDING)
    }

    @Test
    fun `draft contract`() {
        assertConflict("c-5", "cp-51", ErrorCode.CONTRACT_NOT_PENDING)
    }

    @Test
    fun `past the signature deadline`() {
        assertConflict("c-4", "cp-41", ErrorCode.CONTRACT_EXPIRED)
    }

    @Test
    fun `party of another contract`() {
        userId = 12L

        val response = rest.postForEntity("/v1/contracts/c-1/sign", request("cp-22"), ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.CONTRACT_PARTY_NOT_FOUND, response.body?.error?.code)
        assertFalse(partyDao.findById("cp-22").get().signed)
    }

    @Test
    fun `contract not found`() {
        val response = rest.postForEntity("/v1/contracts/xxx/sign", request("cp-11"), ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.CONTRACT_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `contract from another tenant is not found`() {
        val response = rest.postForEntity("/v1/contracts/c-9/sign", request("cp-91"), ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.CONTRACT_NOT_FOUND, response.body?.error?.code)
    }

    private fun assertConflict(contractId: String, partyId: String, code: String, contentHash: String = CONTENT_HASH) {
        val status = dao.findById(contractId).get().status
        val signedAt = partyDao.findById(partyId).get().signedAt

        val response = rest.postForEntity(
            "/v1/contracts/$contractId/sign",
            request(partyId, contentHash),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(code, response.body?.error?.code)
        assertEquals(status, dao.findById(contractId).get().status)
        assertEquals(signedAt, partyDao.findById(partyId).get().signedAt)
    }

    private fun assertInvalid(request: SignContractRequest, parameter: String? = null) {
        val response = rest.postForEntity("/v1/contracts/c-1/sign", request, ErrorResponse::class.java)

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
        parameter?.let { assertEquals(it, response.body?.error?.parameter?.name) }
        assertFalse(partyDao.findById(request.partyId).get().signed)
    }
}
