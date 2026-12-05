package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.SearchOfferResponse
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** The mandate's *Offres* thread: its agent or an admin, newest first, summaries only. */
@Sql(value = ["/db/test/clean.sql", "/db/test/offer/OfferEndpoint.sql"])
class SearchOfferEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Test
    fun `requires mandate-id`() {
        val response = rest.getForEntity("/v1/offers", ErrorResponse::class.java)

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_MISSING_PARAMETER, response.body?.error?.code)
        assertEquals("mandate-id", response.body?.error?.parameter?.name)
    }

    @Test
    fun `returns the mandate's offers newest first`() {
        val response = rest.getForEntity("/v1/offers?mandate-id=1", SearchOfferResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val offers = response.body!!.offers
        assertEquals(listOf(5002L, 5001L), offers.map { it.id })
        assertEquals(listOf("OFF-2026-000101", "OFF-2026-000100"), offers.map { it.number })
        assertEquals(listOf(160000L, 150000L), offers.map { it.price.amount })
        assertEquals("XAF", offers[0].price.currency)
        assertEquals(PeriodicityType.MONTHLY, offers[0].price.periodicity)
        assertEquals(OfferStatus.DRAFT, offers[0].status)
        assertEquals(listOf(10L, 7L), offers.map { it.matchId })
        assertEquals(listOf(108L, 107L), offers.map { it.listingId })
        assertEquals(listOf(1L, 1L), offers.map { it.mandateId })
        assertEquals(2L, response.body!!.total)
    }

    @Test
    fun `an offer past its deadline reads expired in the thread`() {
        jdbc.update(
            "UPDATE T_OFFER SET status = 'AWAITING_BUYER', deadline = '2026-01-17 10:00:00' WHERE id = 5001",
        )

        val offers = rest.getForEntity("/v1/offers?mandate-id=1", SearchOfferResponse::class.java).body!!.offers

        assertEquals(OfferStatus.EXPIRED, offers.first { it.id == 5001L }.status)
    }

    @Test
    fun `never carries the terms`() {
        val body = rest.getForEntity("/v1/offers?mandate-id=1", String::class.java).body!!

        assertFalse(body.contains("advanceRent"))
        assertFalse(body.contains("securityDeposit"))
        assertFalse(body.contains("leaseTerm"))
        assertFalse(body.contains("comment"))
        assertFalse(body.contains("documentIds"))
    }

    @Test
    fun `the total is the whole count`() {
        val response = rest.getForEntity("/v1/offers?mandate-id=1&limit=1", SearchOfferResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(1, response.body!!.offers.size)
        assertEquals(2L, response.body!!.total)
    }

    @Test
    fun `refuses another agent`() {
        val response = rest.getForEntity("/v1/offers?mandate-id=4", ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `refuses another tenant`() {
        assertNotFound(rest.getForEntity("/v1/offers?mandate-id=9", ErrorResponse::class.java))

        userId = 21L
        overrideTenantId = 2L
        assertNotFound(rest.getForEntity("/v1/offers?mandate-id=1", ErrorResponse::class.java))
    }

    @Test
    fun `refuses an anonymous caller`() {
        anonymousUser = true

        val response = rest.getForEntity("/v1/offers?mandate-id=1", ErrorResponse::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
    }

    private fun assertNotFound(response: ResponseEntity<ErrorResponse>) {
        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body?.error?.code)
    }
}
