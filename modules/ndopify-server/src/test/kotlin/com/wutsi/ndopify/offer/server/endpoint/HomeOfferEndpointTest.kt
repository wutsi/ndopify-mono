package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The agent home's offers (`GET /v1/offers/home`): the caller's own sent offers and the offers another agent's buyer
 * made on its listings, live plus ended within the default 3-day grace window, newest first, summaries only.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/OfferEndpoint.sql",
        "/db/test/offer/OfferReceivedEndpoint.sql",
    ]
)
class HomeOfferEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Test
    fun `requires agent-id`() {
        val response = rest.getForEntity("/v1/offers/home", ErrorResponse::class.java)

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_MISSING_PARAMETER, response.body?.error?.code)
        assertEquals("agent-id", response.body?.error?.parameter?.name)
    }

    @Test
    fun `lists the agent's sent offers newest first`() {
        val response = rest.getForEntity("/v1/offers/home?agent-id=20", SearchAgentOffersResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(listOf(7004L, 7003L, 7002L, 7001L, 5002L, 5001L), response.body!!.sent.map { it.id })
        assertEquals(emptyList(), response.body!!.received)
    }

    @Test
    fun `lists the offers received on the agent's listings`() {
        userId = 12L // Agent 30, the listing's agent

        val response = rest.getForEntity("/v1/offers/home?agent-id=30", SearchAgentOffersResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(listOf(7002L), response.body!!.received.map { it.id })
        assertEquals(listOf("Other Customer"), response.body!!.received.map { it.customerName })
        assertEquals(listOf(5003L), response.body!!.sent.map { it.id })
    }

    @Test
    fun `an own-inventory offer is sent only`() {
        // 5001/5002 are agent 20's own offers on its own listings: sent, never received
        val response = rest.getForEntity("/v1/offers/home?agent-id=20", SearchAgentOffersResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertTrue(response.body!!.received.none { it.id in listOf(5001L, 5002L) })
        assertTrue(response.body!!.sent.map { it.id }.containsAll(listOf(5001L, 5002L)))
    }

    @Test
    fun `excludes an ended offer older than the grace window`() {
        jdbc.update(
            "UPDATE T_OFFER SET status = 'EXPIRED', transmitted_at = '2026-01-13 10:00:00', " +
                "owner_deadline = '2026-01-20 10:00:00' WHERE id = 7002",
        )

        userId = 12L
        val received = rest.getForEntity("/v1/offers/home?agent-id=30", SearchAgentOffersResponse::class.java)
        assertEquals(emptyList(), received.body!!.received)

        val sent = rest.getForEntity("/v1/offers/home?agent-id=20", SearchAgentOffersResponse::class.java)
        // user 12 asking for agent 20 is refused; read agent 20's home as itself below instead
        assertEquals(HttpStatus.FORBIDDEN, sent.statusCode)
    }

    @Test
    fun `excludes an offer past its deadline older than the grace window`() {
        jdbc.update("UPDATE T_OFFER SET deadline = '2020-01-17 10:00:00' WHERE id = 7004")

        val response = rest.getForEntity("/v1/offers/home?agent-id=20", SearchAgentOffersResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertTrue(response.body!!.sent.none { it.id == 7004L })
    }

    @Test
    fun `excludes a received offer past the owner's deadline older than the grace window`() {
        jdbc.update(
            "UPDATE T_OFFER SET status = 'WITH_OWNER', owner_deadline = '2020-01-20 10:00:00' WHERE id = 7002",
        )

        userId = 12L
        val response = rest.getForEntity("/v1/offers/home?agent-id=30", SearchAgentOffersResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(emptyList(), response.body!!.received)
    }

    @Test
    fun `excludes an accepted deal that has ended older than the grace window`() {
        jdbc.update(
            "UPDATE T_OFFER SET status = 'OWNER_APPROVED', closed_at = '2026-02-10 10:00:00' WHERE id = 7002",
        )

        userId = 12L
        val response = rest.getForEntity("/v1/offers/home?agent-id=30", SearchAgentOffersResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(emptyList(), response.body!!.received)
    }

    @Test
    fun `AC4 - an ended accepted deal in the window is shown`() {
        jdbc.update(
            "UPDATE T_OFFER SET status = 'OWNER_APPROVED', closed_at = UTC_TIMESTAMP() - INTERVAL 2 DAY " +
                "WHERE id = 7002",
        )

        userId = 12L
        val response = rest.getForEntity("/v1/offers/home?agent-id=30", SearchAgentOffersResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(listOf(7002L), response.body!!.received.map { it.id })
    }

    @Test
    fun `never carries the terms or documents`() {
        val body = rest.getForEntity("/v1/offers/home?agent-id=20", String::class.java).body!!

        assertFalse(body.contains("advanceRent"))
        assertFalse(body.contains("securityDeposit"))
        assertFalse(body.contains("leaseTerm"))
        assertFalse(body.contains("comment"))
        assertFalse(body.contains("documentIds"))
        assertFalse(body.contains("other.customer@example.com"))
        assertFalse(body.contains("customer@example.com"))
    }

    @Test
    fun `refuses another agent`() {
        val response = rest.getForEntity("/v1/offers/home?agent-id=30", ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `refuses an anonymous caller`() {
        anonymousUser = true

        val response = rest.getForEntity("/v1/offers/home?agent-id=20", ErrorResponse::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
    }

    @Test
    fun `another tenant sees only its own offers`() {
        userId = 21L
        overrideTenantId = 2L

        val response = rest.getForEntity("/v1/offers/home?agent-id=90", SearchAgentOffersResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(listOf(5004L), response.body!!.sent.map { it.id })
        assertEquals(emptyList(), response.body!!.received)

        val refused = rest.getForEntity("/v1/offers/home?agent-id=20", ErrorResponse::class.java)
        assertEquals(HttpStatus.FORBIDDEN, refused.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, refused.body?.error?.code)
    }

    @Test
    fun `an admin reads another agent`() {
        val response = asAdmin {
            rest.getForEntity("/v1/offers/home?agent-id=30", SearchAgentOffersResponse::class.java)
        }

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(listOf(7002L), response.body!!.received.map { it.id })
    }
}
