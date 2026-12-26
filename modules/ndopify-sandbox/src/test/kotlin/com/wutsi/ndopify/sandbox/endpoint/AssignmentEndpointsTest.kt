package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.GetAssignmentResponse
import com.wutsi.ndopify.mandate.dto.SearchAssignmentResponse
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.Personas
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AssignmentEndpointsTest : SandboxTest() {
    // NdAssignmentClient.pending
    private fun pending(agentId: Long) = "/v1/assignments?agent-id=$agentId&status=PENDING"

    @Test
    fun `AC2 - the busy agent's pending assignment`() {
        val token = signIn(Personas.BUSY_AGENT)

        val offers = get(pending(1003), token, SearchAssignmentResponse::class.java).body!!.assignments

        assertEquals(listOf(4001L), offers.map { it.id })
        assertEquals(3001L, offers.single().mandateId)
        assertEquals(AssignmentStatus.PENDING, offers.single().status)
        assertTrue(offers.single().expiresAt.after(Date()))
    }

    @Test
    fun `AC3 - accepting answers success and changes nothing`() {
        val token = signIn(Personas.BUSY_AGENT)

        // NdAssignmentClient.get, then accept
        assertEquals(3001L, get("/v1/assignments/4001", token, GetAssignmentResponse::class.java).body!!.assignment.mandateId)
        assertEquals(200, post("/v1/assignments/4001/accept", token, null, String::class.java).statusCode.value())

        val offers = get(pending(1003), token, SearchAssignmentResponse::class.java).body!!.assignments
        assertEquals(listOf(4001L), offers.map { it.id })
        assertEquals(AssignmentStatus.PENDING, offers.single().status)
    }

    @Test
    fun `AC4 - declining answers success and changes nothing`() {
        val token = signIn(Personas.BUSY_AGENT)

        assertEquals(200, post("/v1/assignments/4001/decline", token, null, String::class.java).statusCode.value())

        val offers = get(pending(1003), token, SearchAssignmentResponse::class.java).body!!.assignments
        assertEquals(listOf(4001L), offers.map { it.id })
        assertEquals(AssignmentStatus.PENDING, offers.single().status)
    }

    @Test
    fun `AC6 - an approved mandate's accepted assignment`() {
        val token = signIn(Personas.BUSY_AGENT)

        // NdAssignmentClient.accepted
        listOf(3002L to 4002L, 3003L to 4003L).forEach { (mandateId, assignmentId) ->
            val accepted = get(
                "/v1/assignments?mandate-id=$mandateId&status=ACCEPTED",
                token,
                SearchAssignmentResponse::class.java,
            ).body!!.assignments
            assertEquals(listOf(assignmentId), accepted.map { it.id })
        }
        assertEquals(
            emptyList(),
            get("/v1/assignments?mandate-id=3001&status=ACCEPTED", token, SearchAssignmentResponse::class.java)
                .body!!.assignments,
        )
    }

    @Test
    fun `AC7 - another persona reads none of the busy agent's assignments`() {
        val token = signIn(Personas.NEW_AGENT)

        assertEquals(SearchAssignmentResponse(), get(pending(1003), token, SearchAssignmentResponse::class.java).body)
        assertEquals(
            SearchAssignmentResponse(),
            get("/v1/assignments?mandate-id=3002&status=ACCEPTED", token, SearchAssignmentResponse::class.java).body,
        )

        listOf(
            get("/v1/assignments/4001", token, ErrorResponse::class.java),
            post("/v1/assignments/4001/accept", token, null, ErrorResponse::class.java),
            post("/v1/assignments/4001/decline", token, null, ErrorResponse::class.java),
        ).forEach { response ->
            assertEquals(403, response.statusCode.value())
            assertEquals(ErrorCode.ASSIGNMENT_ACCESS_DENIED, response.body!!.error.code)
        }

        val unknown = get("/v1/assignments/9", token, ErrorResponse::class.java)
        assertEquals(404, unknown.statusCode.value())
        assertEquals(ErrorCode.ASSIGNMENT_NOT_FOUND, unknown.body!!.error.code)

        assertEquals(401, get(pending(1003), null, String::class.java).statusCode.value())
        assertEquals(401, get("/v1/assignments/4001", null, String::class.java).statusCode.value())
    }

    @Test
    fun `AC7 - the empty personas still have no assignment`() {
        mapOf(Personas.NEW_AGENT to 1001L, Personas.REJECTED_AGENT to 1002L).forEach { (persona, id) ->
            val token = signIn(persona)
            assertEquals(SearchAssignmentResponse(), get(pending(id), token, SearchAssignmentResponse::class.java).body)
        }
    }
}
