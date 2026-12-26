package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.Personas
import com.wutsi.ndopify.visit.dto.CancelVisitRequest
import com.wutsi.ndopify.visit.dto.GetVisitResponse
import com.wutsi.ndopify.visit.dto.ScheduleVisitRequest
import com.wutsi.ndopify.visit.dto.SearchCoBrokerageVisitResponse
import com.wutsi.ndopify.visit.dto.SearchVisitResponse
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitType
import org.springframework.http.ResponseEntity
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VisitEndpointsTest : SandboxTest() {
    private val since = Instant.now().minus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS)

    // NdVisitClient.search with VisitRules.HOME and HomeController.VISITS_LIMIT (HomeController.loadVisits)
    private val home = "/v1/visits?agent-id=1003&status=REQUESTED&status=CONFIRMED&status=CHECKED_IN&status=EXPIRED" +
        "&status=COMPLETED&ended-from=$since&limit=100"

    @Test
    fun `AC1 - the Espace agent's visits`() {
        val token = signIn(Personas.BUSY_AGENT)

        val visits = get(home, token, SearchVisitResponse::class.java).body!!.visits
        assertEquals(listOf(8005L, 8002L, 8003L, 8004L, 8001L), visits.map { it.id })
        val confirmed = visits.filter { it.status == VisitStatus.CONFIRMED }
        assertEquals(listOf(8004L, 8001L), confirmed.map { it.id })
        assertTrue(confirmed.all { it.type == VisitType.ON_SITE })
    }

    @Test
    fun `AC2 - the search's visits`() {
        val token = signIn(Personas.BUSY_AGENT)

        // NdVisitClient.search with VisitRules.COUNTED and the mandate (MandateController.render)
        val counted = "/v1/visits?agent-id=1003&mandate-id=3003&status=REQUESTED&status=CONFIRMED&status=CHECKED_IN" +
            "&status=COMPLETED&limit=20"
        // NdVisitClient.searchByMatches with VisitRules.OPEN (MandateVisitController.schedulable, MatchViews)
        val open = "/v1/visits?agent-id=1003&match-id=6001&status=REQUESTED&status=CONFIRMED&status=CHECKED_IN&limit=20"

        mapOf(counted to listOf(8002L, 8003L, 8001L), open to listOf(8001L)).forEach { (path, ids) ->
            assertEquals(ids, get(path, token, SearchVisitResponse::class.java).body!!.visits.map { it.id }, path)
        }
        // The search's other filters: another mandate, match or listing, a status or an ended-from it isn't in
        listOf(
            "/v1/visits?agent-id=1003&mandate-id=3004",
            "/v1/visits?agent-id=1003&match-id=6002",
            "/v1/visits?agent-id=1003&status=COMPLETED",
            "/v1/visits?agent-id=1003&offset=5",
        ).forEach { path ->
            assertEquals(SearchVisitResponse(), get(path, token, SearchVisitResponse::class.java).body, path)
        }
    }

    @Test
    fun `AC3 - the visit page's read`() {
        val token = signIn(Personas.BUSY_AGENT)

        // NdVisitClient.get (VisitController.show)
        val visit = get("/v1/visits/8001", token, GetVisitResponse::class.java).body!!.visit
        assertEquals(VisitStatus.CONFIRMED, visit.status)
        assertEquals(VisitType.ON_SITE, visit.type)
        assertEquals(5_000L, visit.visitFee.amount)
        assertEquals("XAF", visit.visitFee.currency)
        assertNull(visit.code)
        assertNull(visit.address)
        assertNull(visit.latitude)
        assertNull(visit.longitude)
    }

    @Test
    fun `AC5 - cancelling answers success and changes nothing`() {
        val token = signIn(Personas.BUSY_AGENT)
        val before = get("/v1/visits/8001", token, GetVisitResponse::class.java).body

        // NdVisitClient.cancel (VisitController.cancel)
        val response = post("/v1/visits/8001/cancel", token, CancelVisitRequest(reason = "Client indisponible"), String::class.java)
        assertEquals(200, response.statusCode.value())

        val after = get("/v1/visits/8001", token, GetVisitResponse::class.java).body
        assertEquals(before, after)
        assertEquals(VisitStatus.CONFIRMED, after!!.visit.status)
    }

    @Test
    fun `AC2 AC3 - confirming or refusing a requested visit answers success and changes nothing`() {
        val token = signIn(Personas.BUSY_AGENT)

        listOf(8002L, 8003L, 8005L).forEach { id ->
            val before = get("/v1/visits/$id", token, GetVisitResponse::class.java).body!!
            assertEquals(VisitStatus.REQUESTED, before.visit.status)

            // NdVisitClient.schedule (VisitController.schedule)
            val slot = Date.from(Instant.now().plus(2, ChronoUnit.DAYS))
            val scheduled = post("/v1/visits/$id/schedule", token, ScheduleVisitRequest(slot, VisitType.ON_SITE), String::class.java)
            assertEquals(200, scheduled.statusCode.value(), "$id")
            // NdVisitClient.cancel, the visit page's refusal
            val refused = post("/v1/visits/$id/cancel", token, CancelVisitRequest(), String::class.java)
            assertEquals(200, refused.statusCode.value(), "$id")

            assertEquals(before, get("/v1/visits/$id", token, GetVisitResponse::class.java).body)
        }
    }

    @Test
    fun `AC5 - only the mandate's agent confirms a visit`() {
        val token = signIn(Personas.NEW_AGENT)
        val request = ScheduleVisitRequest(Date(), VisitType.ON_SITE)

        assertError(post("/v1/visits/8002/schedule", token, request, ErrorResponse::class.java), 403, ErrorCode.MANDATE_ACCESS_DENIED)
        assertError(post("/v1/visits/9/schedule", token, request, ErrorResponse::class.java), 404, ErrorCode.VISIT_NOT_FOUND)
        assertEquals(401, post("/v1/visits/8002/schedule", null, request, String::class.java).statusCode.value())
    }

    @Test
    fun `AC7 - only its agent reads or cancels the visit`() {
        val token = signIn(Personas.NEW_AGENT)

        assertError(get("/v1/visits/8001", token, ErrorResponse::class.java), 403, ErrorCode.VISIT_ACCESS_DENIED)
        assertError(
            post("/v1/visits/8001/cancel", token, CancelVisitRequest(), ErrorResponse::class.java),
            403,
            ErrorCode.MANDATE_ACCESS_DENIED,
        )
        assertError(get("/v1/visits?agent-id=1003", token, ErrorResponse::class.java), 403, ErrorCode.VISIT_ACCESS_DENIED)
        assertError(
            get("/v1/visits?agent-id=1001&agent-id=1003", token, ErrorResponse::class.java),
            403,
            ErrorCode.VISIT_ACCESS_DENIED,
        )
        assertError(get("/v1/visits/9", token, ErrorResponse::class.java), 404, ErrorCode.VISIT_NOT_FOUND)
        assertError(
            post("/v1/visits/9/cancel", token, CancelVisitRequest(), ErrorResponse::class.java),
            404,
            ErrorCode.VISIT_NOT_FOUND,
        )

        // Its own search, with or without its agent id, and for the persona that owns nothing either
        mapOf(Personas.NEW_AGENT to Personas.NEW_AGENT_ID, Personas.REJECTED_AGENT to Personas.REJECTED_AGENT_ID)
            .forEach { (persona, agentId) ->
                val own = signIn(persona)
                listOf("/v1/visits?agent-id=$agentId", "/v1/visits", "/v1/visits?mandate-id=3003").forEach { path ->
                    assertEquals(SearchVisitResponse(), get(path, own, SearchVisitResponse::class.java).body, "$persona $path")
                }
                assertEquals(
                    SearchCoBrokerageVisitResponse(),
                    get("/v1/visits/co-brokerage", own, SearchCoBrokerageVisitResponse::class.java).body,
                    persona,
                )
            }

        assertEquals(401, get("/v1/visits/8001", null, String::class.java).statusCode.value())
        assertEquals(401, get("/v1/visits", null, String::class.java).statusCode.value())
    }

    @Test
    fun `AC7 - a visit action out of scope is not implemented`() {
        val token = signIn(Personas.BUSY_AGENT)

        listOf(
            "/v1/visits",
            "/v1/visits/8001/check-in",
            "/v1/visits/8001/no-show",
            "/v1/visits/8001/check-out",
            "/v1/visits/8001/feedback",
            "/v1/matches/6001/visits",
        ).forEach { path ->
            assertEquals(501, post(path, token, emptyMap<String, Any>(), String::class.java).statusCode.value(), path)
        }
    }

    @Test
    fun `AC7 - the co-brokerage visits are the caller's listings' only`() {
        val token = signIn(Personas.BUSY_AGENT)

        // NdVisitClient.coBrokerage (HomeController) and coBrokerageOnListing (MandateController, a LISTING mandate)
        listOf("/v1/visits/co-brokerage", "/v1/visits/co-brokerage?listing-id=5004").forEach { path ->
            val response = get(path, token, SearchCoBrokerageVisitResponse::class.java)
            assertEquals(200, response.statusCode.value(), path)
            assertEquals(SearchCoBrokerageVisitResponse(), response.body, path)
        }

        val coBrokerage = "/v1/visits/co-brokerage?listing-id="
        assertError(get("${coBrokerage}5101", token, ErrorResponse::class.java), 403, ErrorCode.VISIT_ACCESS_DENIED)
        assertError(get("${coBrokerage}9", token, ErrorResponse::class.java), 404, ErrorCode.LISTING_NOT_FOUND)
        listOf("0", "-1", "abc", "%20").forEach { id ->
            assertError(get("$coBrokerage$id", token, ErrorResponse::class.java), 400, ErrorCode.HTTP_INVALID_PARAMETER)
        }
    }

    @Test
    fun `AC3 - the own listing's visits`() {
        val token = signIn(Personas.BUSY_AGENT)

        // NdVisitClient's search of a published listing's visits (MandateController, a LISTING mandate)
        val visits = get("/v1/visits?agent-id=1003&listing-id=5004", token, SearchVisitResponse::class.java).body!!.visits
        assertEquals(listOf(8005L, 8004L), visits.map { it.id })
        assertEquals(listOf(2006L, 2005L), visits.map { it.customerId })
    }

    @Test
    fun `AC5 - only the busy agent reaches the own listing's visits and searches`() {
        val token = signIn(Personas.NEW_AGENT)

        listOf(8004L, 8005L).forEach { id ->
            assertError(get("/v1/visits/$id", token, ErrorResponse::class.java), 403, ErrorCode.VISIT_ACCESS_DENIED)
        }
        val request = ScheduleVisitRequest(Date(), VisitType.ON_SITE)
        assertError(post("/v1/visits/8005/schedule", token, request, ErrorResponse::class.java), 403, ErrorCode.MANDATE_ACCESS_DENIED)
        listOf(3006L, 3007L).forEach { id ->
            assertError(get("/v1/mandates/$id", token, ErrorResponse::class.java), 403, ErrorCode.MANDATE_ACCESS_DENIED)
        }
    }

    private fun assertError(response: ResponseEntity<ErrorResponse>, status: Int, code: String) {
        assertEquals(status, response.statusCode.value())
        assertEquals(code, response.body!!.error.code)
    }
}
