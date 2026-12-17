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

@Sql(value = ["/db/test/clean.sql", "/db/test/match/SearchMatchEndpoint.sql"])
class SearchMatchEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Test
    fun `active matches, best score first`() {
        val response = rest.getForEntity("/v1/matches?mandate-id=1", SearchMatchResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val matches = response.body!!.matches
        assertEquals(listOf(1L, 2L), matches.map { it.id }) // 3: its listing is rented   4: dismissed
        assertEquals(listOf(101L, 102L), matches.map { it.listingId })
        assertTrue(matches.all { it.status == MatchStatus.ACTIVE && it.mandateId == 1L })
        assertEquals(0.9, matches[0].score)
    }

    @Test
    fun `own inventory first, then co-brokerage`() {
        val matches = rest.getForEntity("/v1/matches?mandate-id=5", SearchMatchResponse::class.java).body!!.matches

        assertEquals(listOf(11L, 12L), matches.map { it.id })
        assertEquals(listOf(false, true), matches.map { it.coBrokerage })
        assertEquals(0.99, matches[1].score) // Higher score, but another agent's listing still comes second
        assertEquals(listOf(20L, 20L), matches.map { it.agentId }) // The search's agent, not listing 109's
    }

    @Test
    fun `several mandates`() {
        val matches = rest.getForEntity("/v1/matches?mandate-id=1&mandate-id=4", SearchMatchResponse::class.java)
            .body!!.matches

        assertEquals(listOf(1L, 7L, 2L), matches.map { it.id }) // Best score first, all mandates together
        assertEquals(listOf(1L, 4L, 1L), matches.map { it.mandateId })
    }

    @Test
    fun `several mandates, one of another agent`() {
        val response = rest.getForEntity("/v1/matches?mandate-id=1&mandate-id=2", ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `several mandates, one not found`() {
        val response = rest.getForEntity("/v1/matches?mandate-id=1&mandate-id=999", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `no mandate`() {
        val response = rest.getForEntity("/v1/matches", ErrorResponse::class.java)

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_MISSING_PARAMETER, response.body?.error?.code)
        assertEquals("mandate-id", response.body?.error?.parameter?.name)
    }

    @Test
    fun dismissed() {
        val matches = rest.getForEntity("/v1/matches?mandate-id=1&status=DISMISSED", SearchMatchResponse::class.java)
            .body!!.matches

        assertEquals(listOf(4L), matches.map { it.id })
    }

    @Test
    fun `closed search`() {
        val matches = rest.getForEntity("/v1/matches?mandate-id=3", SearchMatchResponse::class.java).body!!.matches

        assertTrue(matches.isEmpty())
    }

    @Test
    fun `an under-offer search keeps its accepted match`() {
        val matches = rest.getForEntity("/v1/matches?mandate-id=7&status=ACCEPTED", SearchMatchResponse::class.java)
            .body!!.matches

        assertEquals(listOf(13L), matches.map { it.id })
        assertEquals(listOf(7L), matches.map { it.mandateId })
        assertEquals(listOf(104L), matches.map { it.listingId })
        assertEquals(listOf(MatchStatus.ACCEPTED), matches.map { it.status })
    }

    @Test
    fun `an under-offer listing keeps its accepted client`() {
        val matches = rest.getForEntity("/v1/matches?listing-id=104&status=ACCEPTED", SearchMatchResponse::class.java)
            .body!!.matches

        assertEquals(listOf(13L), matches.map { it.id })
        assertEquals(listOf(7L), matches.map { it.mandateId })
        assertEquals(listOf(104L), matches.map { it.listingId })
    }

    @Test
    fun `limit and offset`() {
        val matches = rest.getForEntity("/v1/matches?mandate-id=1&limit=1&offset=1", SearchMatchResponse::class.java)
            .body!!.matches

        assertEquals(listOf(2L), matches.map { it.id })
    }

    @Test
    fun `search of another agent`() {
        val response = rest.getForEntity("/v1/matches?mandate-id=2", ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `by listing`() {
        val matches = rest.getForEntity("/v1/matches?listing-id=101", SearchMatchResponse::class.java).body!!.matches

        // #738: the listing's full proposal read drops the live-search filter — 1 (APPROVED search) and 6 (CLOSED search)
        // are both ACTIVE on the listing; 10 is ACCEPTED so out of the default status
        assertEquals(listOf(1L, 6L), matches.map { it.id })
    }

    @Test
    fun `by listing, accepted`() {
        val matches = rest.getForEntity("/v1/matches?listing-id=101&listing-id=102&status=ACCEPTED", SearchMatchResponse::class.java)
            .body!!.matches

        assertEquals(listOf(10L), matches.map { it.id })
        assertEquals(listOf(101L), matches.map { it.listingId })
        assertEquals(listOf(20L), matches.map { it.agentId })
    }

    @Test
    fun `by mandate and listing`() {
        val matches = rest.getForEntity("/v1/matches?mandate-id=1&listing-id=102", SearchMatchResponse::class.java)
            .body!!.matches

        assertEquals(listOf(2L), matches.map { it.id })
    }

    @Test
    fun `a verified owner's listing ranks above a better score`() {
        val matches = rest.getForEntity("/v1/matches?mandate-id=6", SearchMatchResponse::class.java).body!!.matches

        // 24 and 23 both rank 1.0 (the cap): the raw score orders them. 22 (rank 0.82) beats 21 (0.80) although it
        // scores less; 25 (0.70) loses to both; 26 (rank 0.99) is co-brokerage, so last whatever its rank
        assertEquals(listOf(24L, 23L, 22L, 21L, 25L, 26L), matches.map { it.id })
        assertEquals(listOf(1.0, 0.95, 0.72, 0.80, 0.60, 0.99), matches.map { it.score })
    }

    @Test
    fun `listing of another agent`() {
        val response = rest.getForEntity("/v1/matches?listing-id=101&listing-id=109", ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.HTTP_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `listing not found`() {
        val response = rest.getForEntity("/v1/matches?listing-id=999", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.LISTING_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `listing of another tenant is not found`() {
        val response = rest.getForEntity("/v1/matches?listing-id=901", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.LISTING_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun anonymous() {
        anonymousUser = true

        val response = rest.getForEntity("/v1/matches?mandate-id=1", ErrorResponse::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
    }

    @Test
    fun `mandate not found`() {
        val response = rest.getForEntity("/v1/matches?mandate-id=999", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `mandate of another tenant is not found`() {
        val response = rest.getForEntity("/v1/matches?mandate-id=9", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body?.error?.code)
    }
}
