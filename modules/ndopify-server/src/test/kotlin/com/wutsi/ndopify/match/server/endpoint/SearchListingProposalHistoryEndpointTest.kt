package com.wutsi.ndopify.match.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.match.dto.SearchMatchResponse
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/match/SearchListingProposalHistory.sql"])
class SearchListingProposalHistoryEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    private fun search(path: String) = rest.getForEntity(path, SearchMatchResponse::class.java)

    @Test
    fun `AC1 - a cancelled listing returns its matches across search-mandate and listing statuses`() {
        val response = search(
            "/v1/matches?listing-id=201&status=PROPOSED&status=ACCEPTED&status=REJECTED&status=EXPIRED",
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        val matches = response.body!!.matches
        assertEquals(listOf(301L, 302L, 303L, 304L, 305L, 307L), matches.map { it.id })
        assertEquals(
            listOf(
                MatchStatus.PROPOSED,
                MatchStatus.ACCEPTED,
                MatchStatus.REJECTED,
                MatchStatus.EXPIRED,
                MatchStatus.ACCEPTED,
                MatchStatus.ACCEPTED,
            ),
            matches.map { it.status },
        )
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L, 6L), matches.map { it.mandateId })
        assertEquals(listOf(20L, 20L, 20L, 20L, 30L, 20L), matches.map { it.agentId })
        assertTrue(matches.all { it.listingId == 201L })
        assertEquals(0.80, matches[0].score)

        val rented = search("/v1/matches?listing-id=202&status=ACCEPTED").body!!.matches
        assertEquals(listOf(311L), rented.map { it.id })
        assertEquals(listOf(202L), rented.map { it.listingId })
    }

    @Test
    fun `AC1 - listing status filter and pagination stay contract`() {
        val accepted = search("/v1/matches?listing-id=201&status=ACCEPTED").body!!.matches
        assertEquals(listOf(302L, 305L, 307L), accepted.map { it.id })
        assertTrue(accepted.all { it.status == MatchStatus.ACCEPTED })

        val page = search(
            "/v1/matches?listing-id=201&status=PROPOSED&status=ACCEPTED&status=REJECTED&status=EXPIRED&limit=1&offset=1",
        ).body!!.matches
        assertEquals(listOf(302L), page.map { it.id })

        val limited = search(
            "/v1/matches?listing-id=201&status=PROPOSED&status=ACCEPTED&status=REJECTED&status=EXPIRED&limit=1000",
        ).body!!.matches
        assertEquals(6, limited.size)
    }

    @Test
    fun `AC2 - a mandate-id-only read stays live-only`() {
        // Match 304 is EXPIRED on cancelled search 4, 322 REJECTED on closed search 3 (listing 203 published)
        assertTrue(search("/v1/matches?mandate-id=4&status=EXPIRED").body!!.matches.isEmpty())
        assertTrue(search("/v1/matches?mandate-id=3&status=REJECTED").body!!.matches.isEmpty())
        // Matches 307 and 311 are ACCEPTED on APPROVED searches but their listings left the market with no ended offer
        assertTrue(search("/v1/matches?mandate-id=1&status=ACCEPTED").body!!.matches.isEmpty())
        assertTrue(search("/v1/matches?mandate-id=6&status=ACCEPTED").body!!.matches.isEmpty())
        // The live-only path still returns the published listing's match
        assertEquals(listOf(321L), search("/v1/matches?mandate-id=1&status=ACTIVE").body!!.matches.map { it.id })
    }

    @Test
    fun `AC2 - a listing read stays restricted to the listing's agent or an admin`() {
        val forbidden = rest.getForEntity("/v1/matches?listing-id=205", ErrorResponse::class.java)
        assertEquals(HttpStatus.FORBIDDEN, forbidden.statusCode)
        assertEquals(ErrorCode.HTTP_ACCESS_DENIED, forbidden.body?.error?.code)

        val otherAgentClosed = rest.getForEntity("/v1/matches?listing-id=204", ErrorResponse::class.java)
        assertEquals(HttpStatus.NOT_FOUND, otherAgentClosed.statusCode)
        assertEquals(ErrorCode.LISTING_NOT_FOUND, otherAgentClosed.body?.error?.code)

        val otherTenant = rest.getForEntity("/v1/matches?listing-id=901", ErrorResponse::class.java)
        assertEquals(HttpStatus.NOT_FOUND, otherTenant.statusCode)
        assertEquals(ErrorCode.LISTING_NOT_FOUND, otherTenant.body?.error?.code)

        val unknown = rest.getForEntity("/v1/matches?listing-id=999", ErrorResponse::class.java)
        assertEquals(HttpStatus.NOT_FOUND, unknown.statusCode)
        assertEquals(ErrorCode.LISTING_NOT_FOUND, unknown.body?.error?.code)

        val missing = rest.getForEntity("/v1/matches", ErrorResponse::class.java)
        assertEquals(HttpStatus.BAD_REQUEST, missing.statusCode)
        assertEquals(ErrorCode.HTTP_MISSING_PARAMETER, missing.body?.error?.code)
        assertEquals("mandate-id", missing.body?.error?.parameter?.name)

        anonymousUser = true
        val anonymous = rest.getForEntity("/v1/matches?listing-id=201", ErrorResponse::class.java)
        assertEquals(HttpStatus.UNAUTHORIZED, anonymous.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, anonymous.body?.error?.code)
        anonymousUser = false

        val admin = asAdmin {
            rest.getForEntity("/v1/matches?listing-id=205&status=PROPOSED", SearchMatchResponse::class.java)
        }
        assertEquals(HttpStatus.OK, admin.statusCode)
        assertEquals(listOf(331L), admin.body!!.matches.map { it.id })
    }
}
