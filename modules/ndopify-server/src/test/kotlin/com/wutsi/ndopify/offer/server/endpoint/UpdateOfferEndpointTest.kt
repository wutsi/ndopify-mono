package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.UpdateOfferRequest
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * An agent edits its DRAFT offer in place: the property never changes, only the terms, the comment and the announced
 * documents, and only from the version it read. Every refusal leaves the offer untouched.
 */
@Sql(value = ["/db/test/clean.sql", "/db/test/offer/OfferEndpoint.sql"])
class UpdateOfferEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private var admin = false

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    @Test
    fun `updates the draft in place`() {
        val response = updateOk(
            5001,
            UpdateOfferRequest(
                version = 0,
                price = 175000,
                advanceRent = 2,
                securityDeposit = 3,
                leaseTerm = 12,
                comment = "Prix revu",
                documentIds = listOf(1002),
            )
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = get(5001)
        assertEquals(5001L, offer.id)
        assertEquals("OFF-2026-000100", offer.number) // The number never changes
        assertEquals(1, offer.mandateId)
        assertEquals(7, offer.matchId)
        assertEquals(107, offer.listingId)
        assertEquals(175000, offer.price.amount)
        assertEquals(2, offer.advanceRent)
        assertEquals(3, offer.securityDeposit)
        assertEquals(12, offer.leaseTerm)
        assertEquals("Prix revu", offer.comment)
        assertEquals(listOf(1002L), offer.documentIds)
        assertEquals(1, offer.version) // One write on top of version 0
        assertEquals(1, documentRows(5001))
    }

    @Test
    fun `rejects a stale version`() {
        val response = update(
            5001,
            UpdateOfferRequest(version = 5, price = 175000, leaseTerm = 12, comment = "Perime"),
        )

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_VERSION_CONFLICT, response.body?.error?.code)
        assertUnchanged()
    }

    @Test
    fun `rejects a mandate no longer approved`() {
        jdbc.update("UPDATE T_MANDATE SET status = 'CANCELLED' WHERE id = 1")

        val response = update(5001, UpdateOfferRequest(version = 0, price = 175000, leaseTerm = 12))

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_APPROVED, response.body?.error?.code)
        assertUnchanged()
    }

    @Test
    fun `rejects a match no longer accepted`() {
        jdbc.update("UPDATE T_MATCH SET status = 'REJECTED' WHERE id = 7")

        val response = update(5001, UpdateOfferRequest(version = 0, price = 175000, leaseTerm = 12))

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MATCH_NOT_ACCEPTED, response.body?.error?.code)
        assertUnchanged()
    }

    @Test
    fun `rejects an identity document`() {
        assertRefused(
            update(5001, UpdateOfferRequest(version = 0, price = 175000, leaseTerm = 12, documentIds = listOf(1003))),
            "documentIds",
        )
    }

    @Test
    fun `rejects a foreign document`() {
        assertRefused(
            update(5001, UpdateOfferRequest(version = 0, price = 175000, leaseTerm = 12, documentIds = listOf(1005))),
            "documentIds",
        )
    }

    @Test
    fun `rejects a zero price`() {
        assertRefused(
            update(5001, UpdateOfferRequest(version = 0, price = 0, leaseTerm = 12)),
            "price",
        )
    }

    @Test
    fun `refuses another agent`() {
        userId = 12L // Agent 30's

        val response = update(5001, UpdateOfferRequest(version = 0, price = 175000, leaseTerm = 12))

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
        userId = USER_ID // Read the unchanged offer as its agent
        assertUnchanged()
    }

    @Test
    fun `refuses an admin`() {
        admin = true

        val response = update(5001, UpdateOfferRequest(version = 0, price = 175000, leaseTerm = 12))

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
        admin = false // Read the unchanged offer as its agent
        assertUnchanged()
    }

    @Test
    fun `refuses another tenant`() {
        val response = update(5004, UpdateOfferRequest(version = 0, price = 175000, leaseTerm = 12))

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `refuses an anonymous caller`() {
        assertUnchanged() // Read as the agent, before the token is dropped

        anonymousUser = true
        val response = update(5001, UpdateOfferRequest(version = 0, price = 175000, leaseTerm = 12))

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
    }

    // The success carries no body (the status alone answers); a refusal is an ErrorResponse
    private fun updateOk(id: Long, request: UpdateOfferRequest): ResponseEntity<Void> =
        rest.postForEntity("/v1/offers/$id", request, Void::class.java)

    private fun update(id: Long, request: UpdateOfferRequest): ResponseEntity<ErrorResponse> =
        rest.postForEntity("/v1/offers/$id", request, ErrorResponse::class.java)

    private fun get(id: Long): Offer =
        rest.getForEntity("/v1/offers/$id", GetOfferResponse::class.java).body!!.offer

    private fun documentRows(offerId: Long): Int =
        jdbc.queryForObject("SELECT COUNT(*) FROM T_OFFER_DOCUMENT WHERE offer_id = $offerId", Int::class.java)!!

    private fun assertRefused(response: ResponseEntity<ErrorResponse>, parameter: String) {
        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
        assertEquals(parameter, response.body?.error?.parameter?.name)
        assertUnchanged()
    }

    private fun assertUnchanged() {
        val offer = get(5001)
        assertEquals(150000, offer.price.amount)
        assertEquals(1, offer.advanceRent)
        assertEquals(2, offer.securityDeposit)
        assertEquals(6, offer.leaseTerm)
        assertEquals("Offre synthetique", offer.comment)
        assertEquals(setOf(1001L, 1002L), offer.documentIds.toSet())
        assertEquals(0, offer.version)
        assertEquals(2, documentRows(5001))
    }
}
