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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/match/SearchClosedListingMatch.sql"])
class SearchClosedListingMatchEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    private fun accepted() =
        rest.getForEntity("/v1/matches?mandate-id=1&status=ACCEPTED", SearchMatchResponse::class.java)

    @Test
    fun `AC1 - an accepted match on a closed listing with a recent ended offer is returned`() {
        val response = accepted()

        assertEquals(HttpStatus.OK, response.statusCode)
        val matches = response.body!!.matches
        val byId = matches.associateBy { it.id }
        listOf(101L, 102L, 103L, 104L, 105L, 106L).forEach { id ->
            assertTrue(byId.containsKey(id), "missing $id")
            assertEquals(MatchStatus.ACCEPTED, byId.getValue(id).status)
            assertEquals(1L, byId.getValue(id).mandateId)
            assertTrue(byId.getValue(id).listingId > 0)
        }
        assertEquals(setOf(201L, 202L, 203L, 204L, 205L, 206L), listOf(101L, 102L, 103L, 104L, 105L, 106L).map { byId.getValue(it).listingId }.toSet())
        assertEquals(20L, byId.getValue(101L).agentId)
        assertFalse(byId.getValue(101L).coBrokerage)
        assertTrue(byId.getValue(114L).coBrokerage)
    }

    @Test
    fun `AC2 - every ended outcome earns the window, older endings do not`() {
        val ids = accepted().body!!.matches.map { it.id }

        listOf(101L, 102L, 103L, 104L, 105L, 106L).forEach { assertTrue(it in ids, "missing $it") }
        assertFalse(108L in ids)
    }

    @Test
    fun `AC3 - accepted with no offer, an open newest offer or another status is excluded`() {
        val ids = accepted().body!!.matches.map { it.id }

        listOf(109L, 110L, 111L, 112L).forEach { assertFalse(it in ids, "should be excluded $it") }

        val active = rest.getForEntity("/v1/matches?mandate-id=1&status=ACTIVE", SearchMatchResponse::class.java)
            .body!!.matches
        assertEquals(listOf(115L), active.map { it.id })
    }

    @Test
    fun `AC5 - status filter, ordering and pagination are unchanged`() {
        val matches = accepted().body!!.matches
        assertEquals(listOf(106L, 105L, 104L, 103L, 102L, 101L, 113L, 114L), matches.map { it.id })
        assertTrue(matches.all { it.status == MatchStatus.ACCEPTED })

        val page = rest.getForEntity(
            "/v1/matches?mandate-id=1&status=ACCEPTED&limit=3&offset=2",
            SearchMatchResponse::class.java,
        ).body!!.matches
        assertEquals(listOf(104L, 103L, 102L), page.map { it.id })

        val active = rest.getForEntity("/v1/matches?mandate-id=1&status=ACTIVE", SearchMatchResponse::class.java)
            .body!!.matches
        assertEquals(listOf(115L), active.map { it.id })

        val forbidden = rest.getForEntity("/v1/matches?mandate-id=2&status=ACCEPTED", ErrorResponse::class.java)
        assertEquals(HttpStatus.FORBIDDEN, forbidden.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, forbidden.body?.error?.code)

        val unknown = rest.getForEntity("/v1/matches?mandate-id=999&status=ACCEPTED", ErrorResponse::class.java)
        assertEquals(HttpStatus.NOT_FOUND, unknown.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, unknown.body?.error?.code)

        val otherTenant = rest.getForEntity("/v1/matches?mandate-id=9&status=ACCEPTED", ErrorResponse::class.java)
        assertEquals(HttpStatus.NOT_FOUND, otherTenant.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, otherTenant.body?.error?.code)

        val missing = rest.getForEntity("/v1/matches", ErrorResponse::class.java)
        assertEquals(HttpStatus.BAD_REQUEST, missing.statusCode)
        assertEquals(ErrorCode.HTTP_MISSING_PARAMETER, missing.body?.error?.code)
        assertEquals("mandate-id", missing.body?.error?.parameter?.name)

        anonymousUser = true
        val anonymous = rest.getForEntity("/v1/matches?mandate-id=1&status=ACCEPTED", ErrorResponse::class.java)
        assertEquals(HttpStatus.UNAUTHORIZED, anonymous.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, anonymous.body?.error?.code)
    }
}
