package com.wutsi.ndopify.mandate.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.GetAssignmentResponse
import com.wutsi.ndopify.mandate.dto.GetMandateResponse
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.SearchAssignmentResponse
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/mandate/ExpireAssignmentEndpoint.sql"])
class ExpireAssignmentEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    // The fixture has no caller (user 11): the assertions are about the ops endpoint and the assignment's state,
    // not about the caller, so run as an admin to read that state.
    private var admin = true

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    private fun assertStatus(id: Long, status: AssignmentStatus) {
        val assignment = rest.getForEntity("/v1/assignments/$id", GetAssignmentResponse::class.java).body!!.assignment
        assertEquals(status, assignment.status)
    }

    private fun pending(mandateId: Long) =
        rest.getForEntity("/v1/assignments?mandate-id=$mandateId&status=PENDING", SearchAssignmentResponse::class.java)
            .body!!.assignments

    @Test
    fun expire() {
        val response = rest.postForEntity("/v1/assignments/1/expire", null, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertStatus(1, AssignmentStatus.EXPIRED)
    }

    @Test
    fun `the mandate goes to the next agent`() {
        rest.postForEntity("/v1/assignments/1/expire", null, Any::class.java)
        awaitAsyncTasks() // Re-dispatched after commit

        // Agent 20 let it expire: never offered it again
        assertEquals(30L, pending(1).single().agentId)
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertEquals("John Doe <john.doe@gmail.com>", smtp.receivedMessages.single().allRecipients.single().toString())
    }

    @Test
    fun `the only agent left let it expire - offered to it again`() {
        rest.postForEntity("/v1/assignments/52/expire", null, Any::class.java)
        awaitAsyncTasks() // Re-dispatched after commit

        // Agent 20 declined it: agent 30, whose assignment just expired, is offered it again
        val reoffer = pending(5).single()
        assertEquals(30L, reoffer.agentId)
        assertNotEquals(52L, reoffer.id)
        assertStatus(52, AssignmentStatus.EXPIRED)
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertEquals("John Doe <john.doe@gmail.com>", smtp.receivedMessages.single().allRecipients.single().toString())
    }

    @Test
    fun `the third expired assignment - moved to manual assignment`() {
        rest.postForEntity("/v1/assignments/6/expire", null, Any::class.java)
        awaitAsyncTasks() // Re-dispatched after commit

        assertTrue(pending(4).isEmpty())
        val mandate = rest.getForEntity("/v1/mandates/4", GetMandateResponse::class.java).body!!.mandate
        assertEquals(MandateStatus.MANUAL_ASSIGNMENT, mandate.status)
        assertTrue(smtp.receivedMessages.isEmpty(), "no offer e-mailed")
    }

    @Test
    fun `past its TTL, not expired by the job yet - expired`() {
        val response = rest.postForEntity("/v1/assignments/2/expire", null, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertStatus(2, AssignmentStatus.EXPIRED)
    }

    @Test
    fun `assignment not pending`() {
        val response = rest.postForEntity("/v1/assignments/3/expire", null, ErrorResponse::class.java)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.ASSIGNMENT_NOT_PENDING, response.body?.error?.code)
        assertStatus(3, AssignmentStatus.ACCEPTED)
    }

    @Test
    fun `assignment not found`() {
        val response = rest.postForEntity("/v1/assignments/999/expire", null, ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.ASSIGNMENT_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `assignment from another tenant is not found`() {
        val response = rest.postForEntity("/v1/assignments/9/expire", null, ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.ASSIGNMENT_NOT_FOUND, response.body?.error?.code)
    }
}
