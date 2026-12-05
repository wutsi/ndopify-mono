package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import org.junit.jupiter.api.BeforeEach
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A withdraws his offer sent to the buyer (`AnswerOfferEndpoint.sql`): while it awaits the buyer before its deadline,
 * or once the buyer signed it. Only the search mandate's agent may; the buyer gets no e-mail, nor the agent a
 * notification, and every refusal writes nothing.
 */
class WithdrawOfferEndpointTest : AbstractAnswerOfferEndpointTest() {
    @BeforeEach
    fun setUpAgent() {
        userId = AGENT
        app = ApplicationCode.PARTNER_CENTRAL
    }

    @Test
    fun `withdraws an offer awaiting the buyer`() {
        val before = System.currentTimeMillis()

        val response = withdraw(5001)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals("WITHDRAWN", status(5001))
        val withdrawnAt = assertNotNull(withdrawnAt(5001))
        assertTrue(withdrawnAt.time >= before - 1000)

        // Nobody is told: no e-mail to the buyer, no answer for the agent
        awaitAsyncTasks()
        assertFalse(smtp.waitForIncomingEmail(1000, 1), "no e-mail on a withdrawal")
        assertTrue(recorder.events.isEmpty())
    }

    @Test
    fun `withdraw after a signature by the buyer is still allowed`() {
        userId = 12L // Agent 30, whose mandate 4 holds 5003

        val response = withdraw(5003)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals("WITHDRAWN", status(5003))
        assertNotNull(withdrawnAt(5003))
        assertEquals(1, signatureCount(5003)) // The signature stays: the record of what the buyer did
    }

    @Test
    fun `a second withdraw is refused`() {
        assertEquals(HttpStatus.OK, withdraw(5001).statusCode)

        assertRefused(withdraw(5001), HttpStatus.CONFLICT, ErrorCode.OFFER_NOT_WITHDRAWABLE, 5001, "WITHDRAWN")
    }

    @Test
    fun `a draft is not withdrawable`() {
        jdbc.update("UPDATE T_OFFER SET status = 'DRAFT' WHERE id = 5001")

        assertRefused(withdraw(5001), HttpStatus.CONFLICT, ErrorCode.OFFER_NOT_WITHDRAWABLE, 5001, "DRAFT")
    }

    @Test
    fun `withdraw after expiry is refused`() {
        // 5002: past its deadline, the job has not run yet
        assertRefused(withdraw(5002), HttpStatus.CONFLICT, ErrorCode.OFFER_NOT_WITHDRAWABLE, 5002, "AWAITING_BUYER")
    }

    @Test
    fun `an expired offer is not withdrawable`() {
        jdbc.update("UPDATE T_OFFER SET status = 'EXPIRED', expired_at = NOW() WHERE id = 5002")

        assertRefused(withdraw(5002), HttpStatus.CONFLICT, ErrorCode.OFFER_NOT_WITHDRAWABLE, 5002, "EXPIRED")
    }

    @Test
    fun `a refused offer is not withdrawable`() {
        jdbc.update("UPDATE T_OFFER SET status = 'BUYER_REFUSED' WHERE id = 5001")

        assertRefused(withdraw(5001), HttpStatus.CONFLICT, ErrorCode.OFFER_NOT_WITHDRAWABLE, 5001, "BUYER_REFUSED")
    }

    @Test
    fun `refuses another agent and an admin`() {
        userId = 12L // Agent 30: not mandate 1's agent
        assertRefused(withdraw(5001), HttpStatus.FORBIDDEN, ErrorCode.MANDATE_ACCESS_DENIED, 5001, "AWAITING_BUYER")

        // An admin reads, never withdraws
        userId = AGENT
        app = ApplicationCode.ADMIN_CONSOLE
        admin = true
        assertRefused(withdraw(5001), HttpStatus.FORBIDDEN, ErrorCode.MANDATE_ACCESS_DENIED, 5001, "AWAITING_BUYER")

        // Nor the buyer
        admin = false
        app = ApplicationCode.E_SIGNATURE
        userId = BUYER
        assertRefused(withdraw(5001), HttpStatus.FORBIDDEN, ErrorCode.MANDATE_ACCESS_DENIED, 5001, "AWAITING_BUYER")
    }

    @Test
    fun `another tenant`() {
        assertRefused(withdraw(5004), HttpStatus.NOT_FOUND, ErrorCode.OFFER_NOT_FOUND, 5004, "BUYER_SIGNED")
    }

    @Test
    fun `an unknown offer`() {
        val response = withdraw(9999)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `no token`() {
        anonymousUser = true

        assertRefused(withdraw(5001), HttpStatus.UNAUTHORIZED, ErrorCode.AUTH_UNAUTHORIZED, 5001, "AWAITING_BUYER")
    }

    private fun withdraw(id: Long): ResponseEntity<ErrorResponse> =
        rest.postForEntity("/v1/offers/$id/withdraw", null, ErrorResponse::class.java)

    private fun withdrawnAt(id: Long): Date? =
        jdbc.queryForObject("SELECT withdrawn_at FROM T_OFFER WHERE id = ?", Date::class.java, id)

    // A refusal writes nothing
    private fun assertRefused(
        response: ResponseEntity<ErrorResponse>,
        httpStatus: HttpStatus,
        code: String,
        offerId: Long,
        expected: String,
    ) {
        assertEquals(httpStatus, response.statusCode)
        assertEquals(code, response.body?.error?.code)
        assertEquals(expected, status(offerId))
        if (expected != "WITHDRAWN") {
            assertNull(withdrawnAt(offerId))
        }
    }
}
