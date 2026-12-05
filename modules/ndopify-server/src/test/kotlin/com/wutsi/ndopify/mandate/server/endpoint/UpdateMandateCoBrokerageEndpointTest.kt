package com.wutsi.ndopify.mandate.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.mandate.dto.GetMandateCoBrokerageResponse
import com.wutsi.ndopify.mandate.dto.UpdateMandateCoBrokerageRequest
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * A LISTING mandate's own co-brokerage action (a SEARCH mandate has none, #525): its agent (or an admin) sets the share, 0..50. It is a mandate condition, not
 * a contract term: the contract keeps its status, its content and its signature request.
 */
@Sql(value = ["/db/test/clean.sql", "/db/test/mandate/UpdateMandateCoBrokerageEndpoint.sql"])
class UpdateMandateCoBrokerageEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var mandateDao: MandateRepository

    @Autowired
    private lateinit var contractDao: ContractRepository

    @Test
    fun `update - stores the share`() {
        val response = rest.postForEntity(
            "/v1/mandates/1/co-brokerage",
            UpdateMandateCoBrokerageRequest(rate = 30, version = 0),
            GetMandateCoBrokerageResponse::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(30, response.body!!.coBrokerage.rate)
        assertEquals(375_000, response.body!!.coBrokerage.amount!!.amount)
        assertEquals(30, mandateDao.findById(1).get().coBrokerageRate)
    }

    @Test
    fun `update - zero is accepted`() {
        val response = rest.postForEntity(
            "/v1/mandates/1/co-brokerage",
            UpdateMandateCoBrokerageRequest(rate = 0, version = 0),
            GetMandateCoBrokerageResponse::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(0, response.body!!.coBrokerage.rate)
        assertEquals(0, response.body!!.coBrokerage.amount!!.amount)
    }

    @Test
    fun `update - above 50 is 400`() {
        val response = rest.postForEntity(
            "/v1/mandates/1/co-brokerage",
            UpdateMandateCoBrokerageRequest(rate = 51),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body!!.error.code)
        assertEquals("rate", response.body!!.error.parameter?.name)
        assertEquals(50, mandateDao.findById(1).get().coBrokerageRate)
    }

    @Test
    fun `update - below 0 is 400`() {
        val response = rest.postForEntity(
            "/v1/mandates/1/co-brokerage",
            UpdateMandateCoBrokerageRequest(rate = -1),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals("rate", response.body!!.error.parameter?.name)
        assertEquals(50, mandateDao.findById(1).get().coBrokerageRate)
    }

    @Test
    fun `update - a closed mandate is 409`() {
        val response = rest.postForEntity(
            "/v1/mandates/3/co-brokerage",
            UpdateMandateCoBrokerageRequest(rate = 20, version = 0),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ALREADY_CLOSED, response.body!!.error.code)
        assertEquals(50, mandateDao.findById(3).get().coBrokerageRate)
    }

    @Test
    fun `update - a cancelled mandate is 409`() {
        val response = rest.postForEntity(
            "/v1/mandates/9/co-brokerage",
            UpdateMandateCoBrokerageRequest(rate = 20, version = 0),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ALREADY_CLOSED, response.body!!.error.code)
        assertEquals(50, mandateDao.findById(9).get().coBrokerageRate)
    }

    @Test
    fun `update - a stale version is 409`() {
        val response = rest.postForEntity(
            "/v1/mandates/1/co-brokerage",
            UpdateMandateCoBrokerageRequest(rate = 20, version = 99),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_VERSION_CONFLICT, response.body!!.error.code)
        assertEquals(50, mandateDao.findById(1).get().coBrokerageRate)
    }

    @Test
    fun `update - a pending approval mandate keeps its contract`() {
        val response = rest.postForEntity(
            "/v1/mandates/7/co-brokerage",
            UpdateMandateCoBrokerageRequest(rate = 20, version = 0),
            GetMandateCoBrokerageResponse::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        val contract = contractDao.findById("c-7").get()
        assertEquals(ContractStatus.PENDING_SIGNATURE, contract.status)
        assertEquals("hash-7", contract.contentHash)
        assertNotNull(contract.signatureRequestedAt)
        assertEquals(20, mandateDao.findById(7).get().coBrokerageRate)
    }

    @Test
    fun `update - a published listing is 409`() {
        val response = rest.postForEntity(
            "/v1/mandates/10/co-brokerage",
            UpdateMandateCoBrokerageRequest(rate = 20, version = 0),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_CO_BROKERAGE_LOCKED, response.body!!.error.code)
        assertEquals(50, mandateDao.findById(10).get().coBrokerageRate)
    }

    @Test
    fun `update - a published listing refuses an invalid share with the lock`() {
        val response = rest.postForEntity(
            "/v1/mandates/10/co-brokerage",
            UpdateMandateCoBrokerageRequest(rate = 51),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_CO_BROKERAGE_LOCKED, response.body!!.error.code)
    }

    @Test
    fun `update - an unpublished listing still stores the share`() {
        val response = rest.postForEntity(
            "/v1/mandates/11/co-brokerage",
            UpdateMandateCoBrokerageRequest(rate = 30, version = 0),
            GetMandateCoBrokerageResponse::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(30, response.body!!.coBrokerage.rate)
        assertEquals(30, mandateDao.findById(11).get().coBrokerageRate)
    }

    @Test
    fun `update - a cancelled search mandate is 400 and stores nothing`() {
        val response = rest.postForEntity(
            "/v1/mandates/12/co-brokerage",
            UpdateMandateCoBrokerageRequest(rate = 20, version = 0),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_LISTING, response.body!!.error.code)
        assertEquals(50, mandateDao.findById(12).get().coBrokerageRate)
    }

    @Test
    fun `update - an unknown mandate is 404`() {
        val response = rest.postForEntity(
            "/v1/mandates/999/co-brokerage",
            UpdateMandateCoBrokerageRequest(rate = 20, version = 0),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body!!.error.code)
    }

    @Test
    fun `update - another agent is 403`() {
        // Mandate 8 is agent 30's SEARCH mandate; the caller is agent 20: the 403 wins over the 400
        val response = rest.postForEntity(
            "/v1/mandates/8/co-brokerage",
            UpdateMandateCoBrokerageRequest(rate = 20, version = 0),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body!!.error.code)
        assertEquals(50, mandateDao.findById(8).get().coBrokerageRate)
    }

    @Test
    fun `update - no token is 401`() {
        anonymousUser = true
        val response = rest.postForEntity(
            "/v1/mandates/1/co-brokerage",
            UpdateMandateCoBrokerageRequest(rate = 20),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
    }
}
