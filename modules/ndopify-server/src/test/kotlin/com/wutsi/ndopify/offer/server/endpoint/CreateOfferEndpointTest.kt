package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.offer.dto.CreateOfferRequest
import com.wutsi.ndopify.offer.dto.CreateOfferResponse
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import java.time.Year
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * An agent records a proposal from an ACCEPTED match of an APPROVED SEARCH mandate of its own: the property is the
 * match's PUBLISHED listing, never a client id, and the terms and documents are validated before anything is written.
 */
@Sql(value = ["/db/test/clean.sql", "/db/test/offer/OfferEndpoint.sql"])
class CreateOfferEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var offerDao: OfferRepository

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private var admin = false

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    // Tenant 1's year, the tenant's time zone (Africa/Douala): the number's year segment
    private val year = Year.now(ZoneId.of("Africa/Douala")).value

    // The fixture seeds 3 offers in tenant 1
    private val seedOffers = 3L

    @Test
    fun `creates a numbered draft`() {
        val response = create(
            CreateOfferRequest(
                mandateId = 1,
                matchId = 1,
                price = 250000,
                advanceRent = 2,
                securityDeposit = 3,
                leaseTerm = 12,
                comment = "Bel appartement",
                documentIds = listOf(1001, 1002),
            )
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = get(response.body!!.offerId)
        assertEquals("OFF-$year-000001", offer.number)
        assertEquals(OfferStatus.DRAFT, offer.status)
        assertEquals(1, offer.mandateId)
        assertEquals(1, offer.matchId)
        assertEquals(101, offer.listingId) // Derived from the match, never sent
        assertEquals(ListingType.RENTAL, offer.listingType)
        assertEquals(250000, offer.price.amount)
        assertEquals("XAF", offer.price.currency) // The tenant's
        assertEquals(PeriodicityType.MONTHLY, offer.price.periodicity)
        assertEquals(2, offer.advanceRent)
        assertEquals(3, offer.securityDeposit)
        assertEquals(12, offer.leaseTerm)
        assertNull(offer.earnestMoney)
        assertEquals("Bel appartement", offer.comment)
        assertEquals(setOf(1001L, 1002L), offer.documentIds.toSet())
        assertEquals(seedOffers + 1, offerDao.count())
    }

    @Test
    fun `creates a sale draft`() {
        val response = create(
            CreateOfferRequest(
                mandateId = 5,
                matchId = 8,
                price = 50000000,
                advanceRent = 2,
                securityDeposit = 3,
                leaseTerm = 12,
                earnestMoney = 5000000,
            )
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = get(response.body!!.offerId)
        assertEquals(ListingType.SALE, offer.listingType)
        assertEquals(PeriodicityType.NONE, offer.price.periodicity)
        assertEquals(50000000, offer.price.amount)
        assertNull(offer.advanceRent)
        assertNull(offer.securityDeposit)
        assertNull(offer.leaseTerm)
        assertEquals(5000000, offer.earnestMoney?.amount)
        assertEquals(PeriodicityType.NONE, offer.earnestMoney?.periodicity)
    }

    @Test
    fun `increments the number per tenant and year`() {
        val first = create(CreateOfferRequest(mandateId = 1, matchId = 1, price = 200000, leaseTerm = 12))
        val second = create(CreateOfferRequest(mandateId = 1, matchId = 2, price = 200000, leaseTerm = 12))

        assertEquals("OFF-$year-000001", get(first.body!!.offerId).number)
        assertEquals("OFF-$year-000002", get(second.body!!.offerId).number)

        // The other tenant has its own sequence, and its own currency
        userId = 21L
        overrideTenantId = 2L
        val other = create(CreateOfferRequest(mandateId = 98, matchId = 12, price = 120000, leaseTerm = 12))
        val offer = get(other.body!!.offerId)
        assertEquals("OFF-$year-000001", offer.number)
        assertEquals("EUR", offer.price.currency)
    }

    @Test
    fun `rejects an unapproved mandate`() {
        assertRefused(
            createError(CreateOfferRequest(mandateId = 2, matchId = 4, price = 200000, leaseTerm = 12)),
            HttpStatus.CONFLICT,
            ErrorCode.MANDATE_NOT_APPROVED,
        )
    }

    @Test
    fun `rejects a listing mandate`() {
        assertRefused(
            createError(CreateOfferRequest(mandateId = 3, matchId = 1, price = 200000, leaseTerm = 12)),
            HttpStatus.CONFLICT,
            ErrorCode.MANDATE_NOT_SEARCH,
        )
    }

    @Test
    fun `rejects an unknown match`() {
        assertRefused(
            createError(CreateOfferRequest(mandateId = 1, matchId = 9999, price = 200000, leaseTerm = 12)),
            HttpStatus.NOT_FOUND,
            ErrorCode.MATCH_NOT_FOUND,
        )
    }

    @Test
    fun `rejects another mandate's match`() {
        assertRefused(
            createError(CreateOfferRequest(mandateId = 1, matchId = 4, price = 200000, leaseTerm = 12)),
            HttpStatus.NOT_FOUND,
            ErrorCode.MATCH_NOT_FOUND,
        )
    }

    @Test
    fun `rejects a non-accepted match`() {
        assertRefused(
            createError(CreateOfferRequest(mandateId = 1, matchId = 3, price = 200000, leaseTerm = 12)),
            HttpStatus.CONFLICT,
            ErrorCode.MATCH_NOT_ACCEPTED,
        )
    }

    @Test
    fun `rejects an unpublished listing`() {
        assertRefused(
            createError(CreateOfferRequest(mandateId = 1, matchId = 5, price = 200000, leaseTerm = 12)),
            HttpStatus.CONFLICT,
            ErrorCode.LISTING_NOT_PUBLISHED,
        )
    }

    @Test
    fun `a listing under offer refuses a new offer`() {
        jdbc.update("UPDATE T_MANDATE SET status = 'UNDER_OFFER' WHERE id = 10")

        assertRefused(
            createError(CreateOfferRequest(mandateId = 1, matchId = 1, price = 200000, leaseTerm = 12)),
            HttpStatus.CONFLICT,
            ErrorCode.LISTING_UNDER_OFFER,
        )
    }

    @Test
    fun `rejects another type`() {
        assertRefused(
            createError(CreateOfferRequest(mandateId = 1, matchId = 6, price = 200000, leaseTerm = 12)),
            HttpStatus.BAD_REQUEST,
            ErrorCode.HTTP_INVALID_PARAMETER,
            "matchId",
        )
    }

    @Test
    fun `rejects a second offer on the same listing`() {
        val response = createError(CreateOfferRequest(mandateId = 1, matchId = 7, price = 200000, leaseTerm = 12))

        assertRefused(response, HttpStatus.CONFLICT, ErrorCode.OFFER_ALREADY_EXISTS)
        assertEquals(5001L, (response.body!!.error.data!!["offerId"] as Number).toLong())
    }

    @Test
    fun `accepts a new offer after deletion`() {
        jdbc.update("DELETE FROM T_OFFER_DOCUMENT WHERE offer_id = 5001")
        jdbc.update("DELETE FROM T_OFFER WHERE id = 5001")

        val response = create(CreateOfferRequest(mandateId = 1, matchId = 7, price = 200000, leaseTerm = 12))

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(seedOffers, offerDao.count())
    }

    @Test
    fun `a withdrawn, refused or expired offer frees the listing`() {
        listOf("WITHDRAWN", "BUYER_REFUSED", "EXPIRED").forEach { status ->
            jdbc.update("UPDATE T_OFFER SET status = ? WHERE id = 5001", status)

            val response = create(CreateOfferRequest(mandateId = 1, matchId = 7, price = 200000, leaseTerm = 12))

            assertEquals(HttpStatus.OK, response.statusCode, status)
            assertEquals(OfferStatus.DRAFT, get(response.body!!.offerId).status)
            jdbc.update("DELETE FROM T_OFFER WHERE id = ?", response.body!!.offerId)
        }
    }

    @Test
    fun `a new offer after the owner's expiry`() {
        jdbc.update(
            "UPDATE T_OFFER SET status = 'EXPIRED', transmitted_at = '2026-01-13 10:00:00', " +
                "owner_deadline = '2026-01-20 10:00:00' WHERE id = 5001",
        )

        val response = create(CreateOfferRequest(mandateId = 1, matchId = 7, price = 200000, leaseTerm = 12))

        // The expired offer keeps its number and its row; the new draft is numbered on its own
        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(OfferStatus.DRAFT, get(response.body!!.offerId).status)
        assertEquals(OfferStatus.EXPIRED, get(5001).status)
    }

    @Test
    fun `an offer awaiting the buyer or signed still holds the listing`() {
        listOf("AWAITING_BUYER", "BUYER_SIGNED").forEach { status ->
            jdbc.update("UPDATE T_OFFER SET status = ? WHERE id = 5001", status)

            val response = createError(CreateOfferRequest(mandateId = 1, matchId = 7, price = 200000, leaseTerm = 12))

            assertRefused(response, HttpStatus.CONFLICT, ErrorCode.OFFER_ALREADY_EXISTS)
            assertEquals(5001L, (response.body!!.error.data!!["offerId"] as Number).toLong())
        }
    }

    @Test
    fun `an offer past its deadline frees the listing before the job runs`() {
        jdbc.update(
            "UPDATE T_OFFER SET status = 'AWAITING_BUYER', deadline = '2026-01-17 10:00:00' WHERE id = 5001",
        )

        val response = create(CreateOfferRequest(mandateId = 1, matchId = 7, price = 200000, leaseTerm = 12))

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(OfferStatus.DRAFT, get(response.body!!.offerId).status)
        assertEquals(OfferStatus.EXPIRED, get(5001).status)
    }

    @Test
    fun `an offer awaiting the buyer before its deadline holds the listing`() {
        jdbc.update(
            "UPDATE T_OFFER SET status = 'AWAITING_BUYER', deadline = '2099-01-17 10:00:00' WHERE id = 5001",
        )

        val response = createError(CreateOfferRequest(mandateId = 1, matchId = 7, price = 200000, leaseTerm = 12))

        assertRefused(response, HttpStatus.CONFLICT, ErrorCode.OFFER_ALREADY_EXISTS)
        assertEquals(5001L, (response.body!!.error.data!!["offerId"] as Number).toLong())
    }

    @Test
    fun `rejects an identity document`() {
        assertRefused(
            createError(
                CreateOfferRequest(mandateId = 1, matchId = 1, price = 200000, leaseTerm = 12, documentIds = listOf(1003)),
            ),
            HttpStatus.BAD_REQUEST,
            ErrorCode.HTTP_INVALID_PARAMETER,
            "documentIds",
        )
    }

    @Test
    fun `rejects a foreign document`() {
        assertRefused(
            createError(
                CreateOfferRequest(mandateId = 1, matchId = 1, price = 200000, leaseTerm = 12, documentIds = listOf(1005)),
            ),
            HttpStatus.BAD_REQUEST,
            ErrorCode.HTTP_INVALID_PARAMETER,
            "documentIds",
        )
    }

    @Test
    fun `rejects a non-extracted document`() {
        assertRefused(
            createError(
                CreateOfferRequest(mandateId = 1, matchId = 1, price = 200000, leaseTerm = 12, documentIds = listOf(1004)),
            ),
            HttpStatus.BAD_REQUEST,
            ErrorCode.HTTP_INVALID_PARAMETER,
            "documentIds",
        )
    }

    @Test
    fun `rejects a zero price`() {
        assertRefused(
            createError(CreateOfferRequest(mandateId = 1, matchId = 1, price = 0, leaseTerm = 12)),
            HttpStatus.BAD_REQUEST,
            ErrorCode.HTTP_INVALID_PARAMETER,
            "price",
        )
    }

    @Test
    fun `rejects a negative earnest money`() {
        assertRefused(
            createError(CreateOfferRequest(mandateId = 5, matchId = 8, price = 50000000, earnestMoney = -1)),
            HttpStatus.BAD_REQUEST,
            ErrorCode.HTTP_INVALID_PARAMETER,
            "earnestMoney",
        )
    }

    @Test
    fun `rejects a missing lease term`() {
        assertRefused(
            createError(CreateOfferRequest(mandateId = 1, matchId = 1, price = 200000)),
            HttpStatus.BAD_REQUEST,
            ErrorCode.HTTP_INVALID_PARAMETER,
            "leaseTerm",
        )
    }

    @Test
    fun `rejects an advance over 24`() {
        assertRefused(
            createError(CreateOfferRequest(mandateId = 1, matchId = 1, price = 200000, advanceRent = 25, leaseTerm = 12)),
            HttpStatus.BAD_REQUEST,
            ErrorCode.HTTP_INVALID_PARAMETER,
            "advanceRent",
        )
    }

    @Test
    fun `rejects a comment over 1000 characters`() {
        assertRefused(
            createError(
                CreateOfferRequest(
                    mandateId = 1,
                    matchId = 1,
                    price = 200000,
                    leaseTerm = 12,
                    comment = "a".repeat(1001),
                ),
            ),
            HttpStatus.BAD_REQUEST,
            ErrorCode.HTTP_INVALID_PARAMETER,
            "comment",
        )
    }

    @Test
    fun `refuses another agent`() {
        userId = 12L // Agent 30's

        assertRefused(
            createError(CreateOfferRequest(mandateId = 1, matchId = 1, price = 200000, leaseTerm = 12)),
            HttpStatus.FORBIDDEN,
            ErrorCode.MANDATE_ACCESS_DENIED,
        )
    }

    @Test
    fun `refuses an admin`() {
        admin = true

        assertRefused(
            createError(CreateOfferRequest(mandateId = 1, matchId = 1, price = 200000, leaseTerm = 12)),
            HttpStatus.FORBIDDEN,
            ErrorCode.MANDATE_ACCESS_DENIED,
        )
    }

    @Test
    fun `refuses another tenant`() {
        assertRefused(
            createError(CreateOfferRequest(mandateId = 9, matchId = 9, price = 120000, leaseTerm = 12)),
            HttpStatus.NOT_FOUND,
            ErrorCode.MANDATE_NOT_FOUND,
        )
        assertRefused(
            createError(CreateOfferRequest(mandateId = 1, matchId = 9, price = 200000, leaseTerm = 12)),
            HttpStatus.NOT_FOUND,
            ErrorCode.MATCH_NOT_FOUND,
        )
    }

    @Test
    fun `refuses an anonymous caller`() {
        anonymousUser = true

        val response = createError(CreateOfferRequest(mandateId = 1, matchId = 1, price = 200000, leaseTerm = 12))

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
        assertEquals(seedOffers, offerDao.count())
    }

    private fun create(request: CreateOfferRequest) =
        rest.postForEntity("/v1/offers", request, CreateOfferResponse::class.java)

    private fun createError(request: CreateOfferRequest) =
        rest.postForEntity("/v1/offers", request, ErrorResponse::class.java)

    private fun get(id: Long): Offer =
        rest.getForEntity("/v1/offers/$id", GetOfferResponse::class.java).body!!.offer

    private fun assertRefused(
        response: ResponseEntity<ErrorResponse>,
        status: HttpStatus,
        code: String,
        parameter: String? = null,
    ) {
        assertEquals(status, response.statusCode)
        assertEquals(code, response.body?.error?.code)
        if (parameter != null) {
            assertEquals(parameter, response.body?.error?.parameter?.name)
        }
        assertEquals(seedOffers, offerDao.count())
    }
}
