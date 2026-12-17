package com.wutsi.ndopify.match.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.match.dto.SearchMatchResponse
import org.springframework.http.HttpStatus
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@TestPropertySource(properties = ["ndopify.match.closed-listing.days=5"])
@Sql(value = ["/db/test/clean.sql", "/db/test/match/SearchClosedListingMatch.sql"])
class SearchClosedListingMatchWindowEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Test
    fun `AC4 - the configured window changes the boundary`() {
        val response = rest.getForEntity(
            "/v1/matches?mandate-id=1&status=ACCEPTED",
            SearchMatchResponse::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        val ids = response.body!!.matches.map { it.id }
        assertTrue(108L in ids)
        assertEquals(listOf(106L, 105L, 104L, 103L, 102L, 101L, 113L, 108L, 114L), ids)
    }
}
