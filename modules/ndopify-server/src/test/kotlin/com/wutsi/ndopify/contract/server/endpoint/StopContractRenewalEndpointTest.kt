package com.wutsi.ndopify.contract.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import java.time.Instant
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/contract/StopContractRenewalEndpoint.sql"])
class StopContractRenewalEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var dao: ContractRepository

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private var app = ApplicationCode.ADMIN_CONSOLE

    override val application: String
        get() = app

    @Test
    fun `AC1 - the mandate's agent stops the next renewal`() {
        app = ApplicationCode.PARTNER_CENTRAL
        userId = 11L

        val response = rest.postForEntity("/v1/contracts/c-1/stop-renewal", null, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val contract = dao.findById("c-1").get()
        assertFalse(contract.autoRenewal)
        assertEquals(Date.from(Instant.parse("2099-06-01T00:00:00Z")), contract.validUntil)
        assertEquals(Date.from(Instant.parse("2026-09-01T00:00:00Z")), contract.validFrom)
        assertEquals("https://cdn.ndopify.com/contracts/c-1.html", contract.contentUrl)
        assertEquals("https://cdn.ndopify.com/contracts/c-1.pdf", contract.signedContentUrl)
    }

    @Test
    fun `AC2 - a signing party stops the next renewal from e-signature`() {
        app = ApplicationCode.E_SIGNATURE
        userId = 12L

        val response = rest.postForEntity("/v1/contracts/c-1/stop-renewal", null, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val contract = dao.findById("c-1").get()
        assertFalse(contract.autoRenewal)
        assertEquals(Date.from(Instant.parse("2099-06-01T00:00:00Z")), contract.validUntil)
    }

    @Test
    fun `AC2 - any signing party of a multi-signer contract stops the next renewal`() {
        app = ApplicationCode.E_SIGNATURE
        userId = 15L

        val response = rest.postForEntity("/v1/contracts/c-9/stop-renewal", null, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertFalse(dao.findById("c-9").get().autoRenewal)
    }

    @Test
    fun `AC3 - another agent, another party and an admin cannot stop`() {
        app = ApplicationCode.PARTNER_CENTRAL
        userId = 13L
        assertDenied(rest.postForEntity("/v1/contracts/c-1/stop-renewal", null, ErrorResponse::class.java))

        app = ApplicationCode.E_SIGNATURE
        userId = 14L
        assertDenied(rest.postForEntity("/v1/contracts/c-1/stop-renewal", null, ErrorResponse::class.java))

        userId = 11L
        assertDenied(rest.postForEntity("/v1/contracts/c-1/stop-renewal", null, ErrorResponse::class.java))

        asAdmin {
            assertDenied(rest.postForEntity("/v1/contracts/c-1/stop-renewal", null, ErrorResponse::class.java))
        }

        anonymousUser = true
        assertUnauthorized(rest.postForEntity("/v1/contracts/c-1/stop-renewal", null, ErrorResponse::class.java))
        assertTrue(dao.findById("c-1").get().autoRenewal)
    }

    @Test
    fun `AC3 - a stop that cannot apply is refused and changes nothing`() {
        app = ApplicationCode.PARTNER_CENTRAL
        userId = 11L

        for (id in listOf("c-2", "c-3", "c-4", "c-5", "c-6", "c-7")) {
            val response = rest.postForEntity("/v1/contracts/$id/stop-renewal", null, ErrorResponse::class.java)

            assertEquals(HttpStatus.CONFLICT, response.statusCode, id)
            assertEquals(ErrorCode.CONTRACT_NOT_RENEWABLE, response.body?.error?.code, id)
        }

        for (id in listOf("c-2", "c-6", "c-7")) {
            assertTrue(dao.findById(id).get().autoRenewal, id)
        }
        assertFalse(dao.findById("c-3").get().autoRenewal)
    }

    @Test
    fun `AC3 - an unknown contract is not found`() {
        app = ApplicationCode.PARTNER_CENTRAL
        userId = 11L

        val response = rest.postForEntity("/v1/contracts/c-99/stop-renewal", null, ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.CONTRACT_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `AC3 - another tenant's contract is not found and never stopped`() {
        app = ApplicationCode.PARTNER_CENTRAL
        userId = 11L
        val agentResponse = rest.postForEntity("/v1/contracts/c-8/stop-renewal", null, ErrorResponse::class.java)
        assertEquals(HttpStatus.NOT_FOUND, agentResponse.statusCode)
        assertEquals(ErrorCode.CONTRACT_NOT_FOUND, agentResponse.body?.error?.code)

        app = ApplicationCode.E_SIGNATURE
        userId = 12L
        val customerResponse = rest.postForEntity("/v1/contracts/c-8/stop-renewal", null, ErrorResponse::class.java)
        assertEquals(HttpStatus.NOT_FOUND, customerResponse.statusCode)
        assertEquals(ErrorCode.CONTRACT_NOT_FOUND, customerResponse.body?.error?.code)

        assertTrue(jdbc.queryForObject("SELECT auto_renewal FROM T_CONTRACT WHERE id = 'c-8'", Boolean::class.java)!!)
    }

    private fun assertDenied(response: ResponseEntity<ErrorResponse>) {
        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.CONTRACT_ACCESS_DENIED, response.body?.error?.code)
    }

    private fun assertUnauthorized(response: ResponseEntity<ErrorResponse>) {
        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
    }
}
