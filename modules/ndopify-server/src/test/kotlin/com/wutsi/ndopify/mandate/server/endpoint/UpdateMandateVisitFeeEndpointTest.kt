package com.wutsi.ndopify.mandate.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.mandate.dto.GetMandateResponse
import com.wutsi.ndopify.mandate.dto.UpdateMandateVisitFeeRequest
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.refdata.dto.Money
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A mandate's own per-visit fee: its agent sets it, a SEARCH mandate never locks, and a LISTING mandate's fee is
 * frozen once its listing is published. It is a mandate condition, not a contract term.
 */
@Sql(value = ["/db/test/clean.sql", "/db/test/mandate/UpdateMandateVisitFeeEndpoint.sql"])
class UpdateMandateVisitFeeEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var dao: MandateRepository

    private fun update(id: Long, fee: Money, version: Long? = 0) =
        rest.postForEntity(
            "/v1/mandates/$id/visit-fee",
            UpdateMandateVisitFeeRequest(visitFee = fee, version = version),
            ErrorResponse::class.java,
        )

    private fun post(id: Long, fee: Money, version: Long? = 0) =
        rest.postForEntity(
            "/v1/mandates/$id/visit-fee",
            UpdateMandateVisitFeeRequest(visitFee = fee, version = version),
            Any::class.java,
        )

    private fun stored(id: Long) = dao.findById(id).get().let { it.visitFeeAmount to it.visitFeeCurrency }

    @Test
    fun `AC1 - a search mandate's fee is saved whatever the listings it was matched with`() {
        val response = post(1, Money(5000, "XAF"))

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(5000L to "XAF", stored(1))
        val mandate = rest.getForEntity("/v1/mandates/1", GetMandateResponse::class.java).body!!.mandate
        assertEquals(Money(5000, "XAF"), mandate.visitFee)
    }

    @Test
    fun `AC2 - a listing mandate whose listing is not published saves its fee`() {
        assertEquals(HttpStatus.OK, post(2, Money(4000, "XAF")).statusCode)
        assertEquals(4000L to "XAF", stored(2))

        // No listing at all is not published either
        assertEquals(HttpStatus.OK, post(4, Money(3000, "XAF")).statusCode)
        assertEquals(3000L to "XAF", stored(4))
    }

    @Test
    fun `AC3 - a published listing's mandate refuses a new fee`() {
        val response = update(3, Money(6000, "XAF"))

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_VISIT_FEE_LOCKED, response.body!!.error.code)
        assertEquals(5000L to "XAF", stored(3))
    }

    @Test
    fun `AC3 - a published listing's mandate refuses even its current fee`() {
        val response = update(3, Money(5000, "XAF"))

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_VISIT_FEE_LOCKED, response.body!!.error.code)
        assertEquals(5000L to "XAF", stored(3))
    }

    @Test
    fun `AC4 - a closed or cancelled mandate answers 409 MANDATE_ALREADY_CLOSED`() {
        for (id in listOf(5L, 6L)) {
            val response = update(id, Money(4000, "XAF"))

            assertEquals(HttpStatus.CONFLICT, response.statusCode, "mandate $id")
            assertEquals(ErrorCode.MANDATE_ALREADY_CLOSED, response.body!!.error.code, "mandate $id")
            assertEquals(3000L to "XAF", stored(id), "mandate $id")
        }
        // The closed check comes before the amount check, the locked check too
        assertEquals(ErrorCode.MANDATE_ALREADY_CLOSED, update(5, Money(-1, "XAF")).body!!.error.code)
        assertEquals(ErrorCode.MANDATE_VISIT_FEE_LOCKED, update(3, Money(-1, "XAF")).body!!.error.code)
    }

    @Test
    fun `AC4 - another agent's mandate answers 403 MANDATE_ACCESS_DENIED`() {
        val response = update(7, Money(4000, "XAF"))

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body!!.error.code)
        assertEquals(0L to "", stored(7))
    }

    @Test
    fun `AC4 - an unknown mandate answers 404 MANDATE_NOT_FOUND`() {
        for (id in listOf(999L, 9L)) { // unknown, and another tenant's
            val response = update(id, Money(4000, "XAF"))

            assertEquals(HttpStatus.NOT_FOUND, response.statusCode, "mandate $id")
            assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body!!.error.code, "mandate $id")
        }
    }

    @Test
    fun `AC5 - a negative amount answers 400 on the visit fee amount`() {
        val response = update(1, Money(-1, "XAF"))

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body!!.error.code)
        assertEquals("visitFee.amount", response.body!!.error.parameter?.name)
        assertEquals(0L to "", stored(1))
    }

    @Test
    fun `AC5 - a foreign currency answers 400 on the visit fee currency`() {
        val response = update(1, Money(5000, "EUR"))

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body!!.error.code)
        assertEquals("visitFee.currency", response.body!!.error.parameter?.name)
        assertEquals(0L to "", stored(1))
    }

    @Test
    fun `AC5 - zero removes the fee`() {
        val response = post(1, Money(0, ""))

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(0L to "XAF", stored(1))
        val mandate = rest.getForEntity("/v1/mandates/1", GetMandateResponse::class.java).body!!.mandate
        assertEquals(0L, mandate.visitFee.amount)
    }

    @Test
    fun `AC6 - a stale version answers 409 MANDATE_VERSION_CONFLICT and saves nothing`() {
        val response = update(1, Money(5000, "XAF"), version = 99)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_VERSION_CONFLICT, response.body!!.error.code)
        assertEquals(0L to "", stored(1))
    }

    @Test
    fun `no token is 401`() {
        anonymousUser = true

        val response = update(1, Money(5000, "XAF"))

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
    }
}
