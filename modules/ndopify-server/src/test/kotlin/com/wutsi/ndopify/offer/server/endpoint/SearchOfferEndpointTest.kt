package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.SearchOfferResponse
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The mandate's *Offres* thread: its agent or an admin, newest first, summaries only. The search mandate's thread is the
 * buyer's offers; a listing mandate's thread is the offers it received, with each buyer's own name.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/OfferEndpoint.sql",
        "/db/test/offer/OfferReceivedEndpoint.sql",
    ]
)
class SearchOfferEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private var admin = false

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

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

    @Test
    fun `refuses both thread parameters`() {
        val response = rest.getForEntity("/v1/offers?mandate-id=1&listing-mandate-id=30", ErrorResponse::class.java)

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_MISSING_PARAMETER, response.body?.error?.code)
        assertEquals("listing-mandate-id", response.body?.error?.parameter?.name)
    }

    @Test
    fun `lists the offers received on a listing mandate`() {
        userId = 12L // B, the listing mandate's agent

        val response = rest.getForEntity("/v1/offers?listing-mandate-id=30", SearchOfferResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val offers = response.body!!.offers
        // Only the received statuses, newest first (7001 is buyer-signed, not yet forwarded; 7003 is a DRAFT, 7004
        // awaits its buyer, 7006 expired before reaching the owner); 7005 expired after it reached the owner
        assertEquals(listOf(7005L, 7002L), offers.map { it.id })
        assertEquals(listOf("OFF-2026-000304", "OFF-2026-000301"), offers.map { it.number })
        // Each row names its own buyer, never the listing mandate's customer (Synthetic Owner)
        assertEquals(listOf("Other Customer", "Other Customer"), offers.map { it.customerName })
        assertNotNull(offers[1].buyerSignedAt)
        assertEquals(OfferSignatureDecision.REFUSED, offers[1].ownerDecision)
        assertNotNull(offers[1].ownerDecidedAt)
        assertEquals(2L, response.body!!.total)
    }

    @Test
    fun `a buyer-signed offer is not received`() {
        userId = 12L // B, the listing mandate's agent

        val response = rest.getForEntity("/v1/offers?listing-mandate-id=30", SearchOfferResponse::class.java)

        assertTrue(response.body!!.offers.none { it.id == 7001L })
        assertEquals(2L, response.body!!.total)
        assertEquals(HttpStatus.FORBIDDEN, rest.getForEntity("/v1/offers/7001", ErrorResponse::class.java).statusCode)
    }

    @Test
    fun `an empty listing thread`() {
        userId = 12L // B, the listing mandate's agent

        val response = rest.getForEntity("/v1/offers?listing-mandate-id=31", SearchOfferResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(emptyList(), response.body!!.offers)
        assertEquals(0L, response.body!!.total)
    }

    @Test
    fun `refuses another agent on a listing mandate`() {
        val response = rest.getForEntity("/v1/offers?listing-mandate-id=30", ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `an admin reads a listing mandate`() {
        admin = true

        val response = rest.getForEntity("/v1/offers?listing-mandate-id=30", SearchOfferResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(listOf(7005L, 7002L), response.body!!.offers.map { it.id })
    }

    @Test
    fun `a search mandate is not a listing thread`() {
        val response = rest.getForEntity("/v1/offers?listing-mandate-id=6", ErrorResponse::class.java)

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_LISTING, response.body?.error?.code)
    }

    @Test
    fun `another tenant's listing mandate is not found`() {
        assertNotFound(rest.getForEntity("/v1/offers?listing-mandate-id=97", ErrorResponse::class.java))

        userId = 21L
        overrideTenantId = 2L
        assertNotFound(rest.getForEntity("/v1/offers?listing-mandate-id=30", ErrorResponse::class.java))
    }

    private fun assertNotFound(response: ResponseEntity<ErrorResponse>) {
        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body?.error?.code)
    }
}
