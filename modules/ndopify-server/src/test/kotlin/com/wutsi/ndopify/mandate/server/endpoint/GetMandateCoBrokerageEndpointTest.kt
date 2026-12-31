package com.wutsi.ndopify.mandate.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.mandate.dto.GetMandateCoBrokerageResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * A LISTING mandate's co-brokerage offer, for its agent (or an admin): the share and the estimate on the mandate's
 * own figures; a SEARCH mandate has none (#525). The customer, another agent and the anonymous public never read it.
 */
@Sql(value = ["/db/test/clean.sql", "/db/test/mandate/GetMandateCoBrokerageEndpoint.sql"])
class GetMandateCoBrokerageEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Test
    fun `get - a sale mandate's estimate`() {
        val response = rest.getForEntity("/v1/mandates/1/co-brokerage", GetMandateCoBrokerageResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = response.body!!.coBrokerage
        assertEquals(50, offer.rate)
        assertEquals(625_000, offer.amount!!.amount)
        assertEquals("XAF", offer.amount!!.currency)
        assertEquals(25_000_000, offer.base!!.amount)
    }

    @Test
    fun `get - a rental's estimate on its rent times its lease term`() {
        val offer = offer(2)

        assertEquals(50, offer.rate)
        assertEquals(50_000, offer.amount!!.amount)
        assertEquals(1_200_000, offer.base!!.amount)
    }

    @Test
    fun `AC2 - a closed listing reads its recorded Co-brokerage share`() {
        val offer = offer(3)

        assertEquals(50, offer.rate)
        assertEquals(750_000, offer.amount!!.amount)
        assertEquals(30_000_000, offer.base!!.amount)
    }

    @Test
    fun `AC2 - a closed listing with no record has the share alone`() {
        val offer = offer(10)

        assertEquals(50, offer.rate)
        assertNull(offer.amount)
        assertNull(offer.base)
    }

    @Test
    fun `AC2 - a same-Agent close has the share alone`() {
        val offer = offer(11)

        assertEquals(40, offer.rate)
        assertNull(offer.amount)
        assertNull(offer.base)
    }

    @Test
    fun `get - a rental without a lease term has the share alone`() {
        val offer = offer(4)

        assertEquals(50, offer.rate)
        assertNull(offer.amount)
        assertNull(offer.base)
    }

    @Test
    fun `get - a mandate without a contract has the share alone`() {
        val offer = offer(5)

        assertEquals(50, offer.rate)
        assertNull(offer.amount)
        assertNull(offer.base)
    }

    @Test
    fun `get - a zero share computes zero`() {
        val offer = offer(6)

        assertEquals(0, offer.rate)
        assertEquals(0, offer.amount!!.amount)
        assertEquals(25_000_000, offer.base!!.amount)
    }

    @Test
    fun `get - a mandate stored without a rate reads the default 50`() {
        assertEquals(50, offer(9).rate)
    }

    @Test
    fun `get - an unknown mandate is 404`() {
        val response = rest.getForEntity("/v1/mandates/999/co-brokerage", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body!!.error.code)
    }

    @Test
    fun `get - a search mandate is 400`() {
        val response = rest.getForEntity("/v1/mandates/12/co-brokerage", ErrorResponse::class.java)

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_LISTING, response.body!!.error.code)
    }

    @Test
    fun `get - another agent is 403`() {
        // Mandate 8 is agent 30's SEARCH mandate; the caller is agent 20: the 403 wins over the 400
        val response = rest.getForEntity("/v1/mandates/8/co-brokerage", ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body!!.error.code)
    }

    @Test
    fun `get - the customer is 403`() {
        userId = 13
        val response = `as`(createAccessToken(application = ApplicationCode.PARTNER_CENTRAL)) {
            rest.getForEntity("/v1/mandates/1/co-brokerage", ErrorResponse::class.java)
        }

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body!!.error.code)
    }

    @Test
    fun `get - no token is 401`() {
        anonymousUser = true
        val response = rest.getForEntity("/v1/mandates/1/co-brokerage", ErrorResponse::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
    }

    private fun offer(id: Long) =
        rest.getForEntity("/v1/mandates/$id/co-brokerage", GetMandateCoBrokerageResponse::class.java).body!!.coBrokerage
}
