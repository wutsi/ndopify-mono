package com.wutsi.ndopify.contract.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.GetContractResponse
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.server.service.AccessTokenService
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.time.Instant
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/contract/GetContractEndpoint.sql"])
class GetContractEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    override val roles = arrayOf(RoleCode.ADMIN)

    @Autowired
    private lateinit var tokenService: AccessTokenService

    @Autowired
    private lateinit var dao: ContractRepository

    @Autowired
    private lateinit var transactionManager: PlatformTransactionManager

    companion object {
        // Set in GetContractEndpoint.sql
        private const val CONTENT_HASH = "1111111111111111111111111111111111111111111111111111111111111111"
        private const val SIGNATURE_HASH = "2222222222222222222222222222222222222222222222222222222222222222"
        private const val SIGNED_CONTENT_HASH = "4444444444444444444444444444444444444444444444444444444444444444"
        private const val SIGNATURE_SALT = "55555555555555555555555555555555"
    }

    @Test
    fun get() {
        val response = rest.getForEntity("/v1/contracts/c-1", GetContractResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)

        val contract = response.body!!.contract
        assertEquals("c-1", contract.id)
        assertEquals("MNDT-2024-000001", contract.number)
        assertEquals(ContractType.SEARCH, contract.type)
        assertEquals(ContractStatus.PENDING_SIGNATURE, contract.status)
        assertEquals("https://cdn.ndopify.com/contracts/c-1.pdf", contract.contentUrl)
        assertEquals("https://cdn.ndopify.com/contracts/MNDT-2024-000001.pdf", contract.signedContentUrl)
        assertEquals(6, contract.durationMonths)
        assertFalse(contract.autoRenewal)
        assertNull(contract.commissionRate) // A rental
        assertEquals(Date.from(Instant.parse("2099-05-25T00:00:00Z")), contract.signatureRequestedAt)
        assertNotNull(contract.signatureDeadline)
        assertNull(contract.validFrom)
        assertNull(contract.validUntil)
        assertNull(contract.signedAt)

        val parties = contract.parties.sortedBy { party -> party.id }
        assertEquals(listOf("cp-1", "cp-2"), parties.map { party -> party.id })

        assertEquals(100L, parties[0].partyId)
        assertEquals(ContractPartyRole.MANDATOR, parties[0].role)
        assertEquals("Ray Sponsible", parties[0].legalName)
        assertEquals("ray.sponsible@gmail.com", parties[0].legalEmail)
        assertTrue(parties[0].signed)
        assertEquals("10.0.0.1", parties[0].ipAddress)
        assertEquals("Mozilla/5.0", parties[0].userAgent)
        assertNotNull(parties[0].signedAt)

        assertEquals(101L, parties[1].partyId)
        assertEquals(ContractPartyRole.GUARANTOR, parties[1].role)
        assertFalse(parties[1].signed)
        assertNull(parties[1].signedAt)
    }

    @Test
    fun `AC2 - a contract answers no visitFee`() {
        val response = rest.getForEntity("/v1/contracts/c-1", String::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertFalse(response.body!!.contains("visitFee"))
    }

    @Test
    fun `a loaded contract with its parties prints the class and id only`() {
        // One transaction, one session: the lazy parties and their contract back-reference resolve to the same instance
        TransactionTemplate(transactionManager).executeWithoutResult {
            val contract = dao.findById("c-1").get()
            assertEquals(2, contract.contractParties.size) // Loads the parties in this transaction: the graph is cyclic

            assertEquals("ContractEntity(id=c-1)", contract.toString())
            assertEquals(
                listOf("ContractPartyEntity(id=cp-1)", "ContractPartyEntity(id=cp-2)"),
                contract.contractParties.map { party -> party.toString() }.sorted(),
            )
            contract.contractParties.forEach { party ->
                assertEquals("ContractEntity(id=c-1)", party.contract.toString())
            }

            val printed = contract.toString() + contract.contractParties.joinToString { party -> party.toString() }
            assertFalse(printed.contains(SIGNATURE_SALT))
            assertFalse(printed.contains(SIGNATURE_HASH))
            assertFalse(printed.contains("10.0.0.1"))
            assertFalse(printed.contains("Mozilla/5.0"))
        }
    }

    @Test
    fun `a key session reads the contract without its document URLs or signature evidence`() {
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
            rest.getForEntity("/v1/contracts/c-1", GetContractResponse::class.java)
        }.body!!.contract

        assertEquals("c-1", contract.id)
        assertNull(contract.contentUrl)
        assertNull(contract.signedContentUrl)
        assertTrue(contract.parties.all { it.ipAddress == null && it.userAgent == null })
        assertEquals(listOf("cp-1", "cp-2"), contract.parties.map { it.id }.sorted())
        assertNotNull(contract.parties.first { it.id == "cp-1" }.signedAt)
    }

    @Test
    fun `get - a sale contract's rate`() {
        val response = rest.getForEntity("/v1/contracts/c-2", GetContractResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(ContractType.SALE_SEARCH, response.body!!.contract.type)
        assertEquals(7.0, response.body!!.contract.commissionRate)
        assertTrue(response.body!!.contract.autoRenewal)
    }

    @Test
    fun `get - a legacy contract reads its rate`() {
        // c-5 is written by the previous release: the legacy commission_rate only
        val response = rest.getForEntity("/v1/contracts/c-5", GetContractResponse::class.java)

        assertEquals(7.0, response.body!!.contract.commissionRate)
    }

    @Test
    fun `get - a contract's decimal rate`() {
        // c-6 is a rental: the new column holds 8.33, the legacy one is null
        val response = rest.getForEntity("/v1/contracts/c-6", GetContractResponse::class.java)

        assertEquals(8.33, response.body!!.contract.commissionRate)
    }

    @Test
    fun `get - a rental without a rate has none`() {
        val response = rest.getForEntity("/v1/contracts/c-3", GetContractResponse::class.java)

        assertNull(response.body!!.contract.commissionRate)
    }

    @Test
    fun `AC5 - a renewed contract carries its renewals oldest first`() {
        val contract = rest.getForEntity("/v1/contracts/c-7", GetContractResponse::class.java).body!!.contract

        assertTrue(contract.autoRenewal)
        assertFalse(contract.renewalEnded)
        assertEquals(2, contract.renewalHistory.size)
        assertEquals(Date.from(Instant.parse("2026-05-29T00:00:00Z")), contract.renewalHistory[0].renewedAt)
        assertEquals(Date.from(Instant.parse("2026-11-29T00:00:00Z")), contract.renewalHistory[0].validUntil)
        assertEquals(Date.from(Instant.parse("2026-11-29T00:00:00Z")), contract.renewalHistory[1].renewedAt)
        assertEquals(Date.from(Instant.parse("2027-05-29T00:00:00Z")), contract.renewalHistory[1].validUntil)
    }

    @Test
    fun `AC4 AC6 - a cancelled contract reports renewalEnded`() {
        val contract = rest.getForEntity("/v1/contracts/c-8", GetContractResponse::class.java).body!!.contract

        assertTrue(contract.renewalEnded)
        assertTrue(contract.renewalHistory.isEmpty())
    }

    @Test
    fun `AC8 - an existing contract has no renewals and is not ended`() {
        val contract = rest.getForEntity("/v1/contracts/c-1", GetContractResponse::class.java).body!!.contract

        assertFalse(contract.autoRenewal)
        assertTrue(contract.renewalHistory.isEmpty())
        assertFalse(contract.renewalEnded)
    }

    @Test
    fun `hashes are never returned`() {
        val response = rest.getForEntity("/v1/contracts/c-1", String::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)

        val body = response.body!!
        assertFalse(body.contains("contentHash"))
        assertFalse(body.contains("signatureHash"))
        assertFalse(body.contains(CONTENT_HASH))
        assertFalse(body.contains(SIGNATURE_HASH))
        assertFalse(body.contains("signedContentHash"))
        assertFalse(body.contains(SIGNED_CONTENT_HASH))
        assertFalse(body.contains("signatureSalt"))
        assertFalse(body.contains(SIGNATURE_SALT))
    }

    @Test
    fun `contract not found`() {
        val response = rest.getForEntity("/v1/contracts/xxx", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.CONTRACT_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `contract from another tenant is not found`() {
        val response = rest.getForEntity("/v1/contracts/c-9", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.CONTRACT_NOT_FOUND, response.body?.error?.code)
    }
}
