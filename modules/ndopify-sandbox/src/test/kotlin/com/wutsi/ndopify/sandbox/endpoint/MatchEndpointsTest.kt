package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.match.dto.GetMatchResponse
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.match.dto.SearchMatchResponse
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.Personas
import kotlin.test.Test
import kotlin.test.assertEquals

class MatchEndpointsTest : SandboxTest() {
    // NdMatchClient.search with MatchRules.SEARCHED (Partner Central's MandateController.matches)
    private val searched = "/v1/matches?mandate-id=3003&status=ACCEPTED&status=ACTIVE&status=SHORTLISTED" +
        "&status=PROPOSED&status=EXPIRED&status=REJECTED&status=DISMISSED&limit=100"

    // NdMatchClient.searchByListings with MatchRules.SENT (MandateDealCandidates.clients)
    private val sent = "/v1/matches?listing-id=5004&status=PROPOSED&status=ACCEPTED&status=REJECTED&status=EXPIRED&limit=100"

    @Test
    fun `AC4 - the search's matches`() {
        val token = signIn(Personas.BUSY_AGENT)

        val matches = get(searched, token, SearchMatchResponse::class.java).body!!.matches
        assertEquals(listOf(6004L, 6001L, 6007L, 6009L, 6008L, 6003L, 6002L, 6005L, 6006L), matches.map { it.id })

        val active = get("/v1/matches?mandate-id=3003", token, SearchMatchResponse::class.java).body!!.matches
        assertEquals(listOf(6002L), active.map { it.id })

        val match = get("/v1/matches/6001", token, GetMatchResponse::class.java).body!!.match
        assertEquals(MatchStatus.ACCEPTED, match.status)
    }

    @Test
    fun `AC3 - the published listing's proposals`() {
        val token = signIn(Personas.BUSY_AGENT)

        val matches = get(sent, token, SearchMatchResponse::class.java).body!!.matches
        assertEquals(
            listOf(6004L to MatchStatus.PROPOSED, 6010L to MatchStatus.ACCEPTED, 6011L to MatchStatus.ACCEPTED),
            matches.map { it.id to it.status },
        )
    }

    @Test
    fun `AC5 - the actions answer success and change nothing`() {
        val token = signIn(Personas.BUSY_AGENT)
        val before = get(searched, token, SearchMatchResponse::class.java).body

        listOf("/v1/matches/6002/propose", "/v1/matches/6004/resend", "/v1/matches/6002/dismiss").forEach { path ->
            assertEquals(200, post(path, token, null, String::class.java).statusCode.value(), path)
        }

        assertEquals(before, get(searched, token, SearchMatchResponse::class.java).body)
    }

    @Test
    fun `AC7 - only the search's agent reads or acts on its matches`() {
        val token = signIn(Personas.NEW_AGENT)

        assertError(token, "/v1/matches?mandate-id=3003", 403, ErrorCode.MANDATE_ACCESS_DENIED)
        assertError(token, "/v1/matches?listing-id=5004", 403, ErrorCode.HTTP_ACCESS_DENIED)
        assertError(token, "/v1/matches?listing-id=5002", 404, ErrorCode.LISTING_NOT_FOUND)
        assertError(token, "/v1/matches/6001", 403, ErrorCode.MANDATE_ACCESS_DENIED)
        assertError(token, "/v1/matches?status=ACTIVE", 400, ErrorCode.HTTP_MISSING_PARAMETER)
        assertError(token, "/v1/matches/9", 404, ErrorCode.MATCH_NOT_FOUND)
        assertError(token, "/v1/matches?mandate-id=9", 404, ErrorCode.MANDATE_NOT_FOUND)

        listOf("/v1/matches/6002/propose", "/v1/matches/6004/resend", "/v1/matches/6002/dismiss").forEach { path ->
            val response = post(path, token, null, ErrorResponse::class.java)
            assertEquals(403, response.statusCode.value(), path)
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body!!.error.code, path)
        }
        assertEquals(404, post("/v1/matches/9/propose", token, null, String::class.java).statusCode.value())
        assertEquals(401, get("/v1/matches/6001", null, String::class.java).statusCode.value())
    }

    @Test
    fun `AC7 - a match action out of scope is not implemented`() {
        val token = signIn(Personas.BUSY_AGENT)

        listOf("/v1/matches/6002/shortlist", "/v1/matches/6004/accept", "/v1/matches/propose").forEach { path ->
            assertEquals(501, post(path, token, null, String::class.java).statusCode.value(), path)
        }
    }

    private fun assertError(token: String, path: String, status: Int, code: String) {
        val response = get(path, token, ErrorResponse::class.java)
        assertEquals(status, response.statusCode.value(), path)
        assertEquals(code, response.body!!.error.code, path)
    }
}
