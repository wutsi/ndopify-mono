package com.wutsi.ndopify.listing.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.SearchListingCoBrokerageResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * What another agent earns on a listing: the listing's own mandate share, its contract's rate and its base. For any
 * signed-in agent; the customer and the anonymous public are refused.
 */
@Sql(value = ["/db/test/clean.sql", "/db/test/listing/ListingCoBrokerageEndpoint.sql"])
class ListingCoBrokerageEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Test
    fun `get - a sale listing's offer`() {
        val response = rest.getForEntity(
            "/v1/listings/co-brokerage?listing-id=1",
            SearchListingCoBrokerageResponse::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = response.body!!.offers.single()
        assertEquals(1, offer.listingId)
        assertEquals(50, offer.coBrokerage.rate)
        assertEquals(625_000, offer.coBrokerage.amount!!.amount)
        assertEquals(25_000_000, offer.coBrokerage.base!!.amount)
    }

    @Test
    fun `get - a rental's offer on the listing's rent times its lease term`() {
        val offer = offers(2).single().coBrokerage

        assertEquals(49_980, offer.amount!!.amount)
        assertEquals(1_200_000, offer.base!!.amount)
    }

    @Test
    fun `get - a listing without a lease term has the share alone`() {
        val offer = offers(3).single().coBrokerage

        assertEquals(50, offer.rate)
        assertNull(offer.amount)
        assertNull(offer.base)
    }

    @Test
    fun `get - several listings in one call`() {
        val offers = offers(1, 2)

        assertEquals(listOf(1L, 2L), offers.map { it.listingId })
    }

    @Test
    fun `get - an unknown listing is 404`() {
        val response = rest.getForEntity(
            "/v1/listings/co-brokerage?listing-id=99",
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.LISTING_NOT_FOUND, response.body!!.error.code)
    }

    @Test
    fun `get - a draft listing is 404`() {
        val response = rest.getForEntity(
            "/v1/listings/co-brokerage?listing-id=4",
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.LISTING_NOT_FOUND, response.body!!.error.code)
    }

    @Test
    fun `get - a customer is 403`() {
        // The customer's party holds no agent
        userId = 13
        val response = `as`(createAccessToken(application = ApplicationCode.PARTNER_CENTRAL)) {
            rest.getForEntity("/v1/listings/co-brokerage?listing-id=1", ErrorResponse::class.java)
        }

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.HTTP_ACCESS_DENIED, response.body!!.error.code)
    }

    @Test
    fun `get - no token is 401`() {
        anonymousUser = true
        val response = rest.getForEntity("/v1/listings/co-brokerage?listing-id=1", ErrorResponse::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
    }

    @Test
    fun `get - no listing-id is 400`() {
        val response = rest.getForEntity("/v1/listings/co-brokerage", ErrorResponse::class.java)

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_MISSING_PARAMETER, response.body!!.error.code)
        assertEquals("listing-id", response.body!!.error.parameter?.name)
    }

    private fun offers(vararg ids: Long) =
        rest.getForEntity(
            "/v1/listings/co-brokerage?" + ids.joinToString("&") { "listing-id=$it" },
            SearchListingCoBrokerageResponse::class.java,
        ).body!!.offers
}
