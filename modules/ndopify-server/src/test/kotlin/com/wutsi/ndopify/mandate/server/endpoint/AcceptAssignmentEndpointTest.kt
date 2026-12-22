package com.wutsi.ndopify.mandate.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.GetAssignmentResponse
import com.wutsi.ndopify.mandate.dto.GetMandateResponse
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/mandate/AcceptAssignmentEndpoint.sql"])
class AcceptAssignmentEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private var admin = false

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    @Test
    fun accept() {
        val response = rest.postForEntity("/v1/assignments/1/accept", null, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)

        val assignment = rest.getForEntity("/v1/assignments/1", GetAssignmentResponse::class.java).body!!.assignment
        assertEquals(AssignmentStatus.ACCEPTED, assignment.status)

        val mandate = rest.getForEntity("/v1/mandates/1", GetMandateResponse::class.java).body!!.mandate
        assertEquals(20L, mandate.agentId)
        assertEquals(MandateStatus.ASSIGNED, mandate.status)

        // The customer is told who its agent is, asynchronously, in the agent's voice
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        val messages = smtp.receivedMessages
        assertEquals(1, messages.size)
        val message = messages[0]
        assertEquals("Je prends en charge votre mandat à Yaounde · mandat 1", message.subject)
        assertNull(message.getHeader("In-Reply-To")?.first())
        assertNull(message.getHeader("References")?.first())
        assertNull(message.getHeader("Thread-Topic")?.first())
        assertTrue(message.getHeader("Message-ID")?.first().orEmpty().startsWith("<"))
        assertEquals("Ray Sponsible <ray.sponsible@gmail.com>", message.allRecipients.single().toString())

        val body = message.content.toString()
        assertTrue(body.contains("Ray Sponsible"))
        assertTrue(body.contains("Kim Possible"))
        assertTrue(body.contains("10 ans"))
        assertTrue(body.contains("https://cdn.ndopify.com/agents/200.jpg"))
    }

    @Test
    fun `AC4 - accepting an assignment stores no conversation state`() {
        val response = rest.postForEntity("/v1/assignments/1/accept", null, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM T_AGENT_CONVERSATION", Int::class.java))
        val row = jdbc.queryForMap("SELECT conversation_subject, conversation_message_id FROM T_MANDATE WHERE id = 1")
        assertNull(row["conversation_subject"])
        assertNull(row["conversation_message_id"])
    }

    @Test
    fun `assignment not found`() {
        val response = rest.postForEntity("/v1/assignments/999/accept", null, ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.ASSIGNMENT_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `assignment from another tenant is not found`() {
        val response = rest.postForEntity("/v1/assignments/9/accept", null, ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.ASSIGNMENT_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun anonymous() {
        anonymousUser = true

        val response = rest.postForEntity("/v1/assignments/1/accept", null, ErrorResponse::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
        assertStatus(1, AssignmentStatus.PENDING)
    }

    @Test
    fun `assignment of another agent`() {
        val response = rest.postForEntity("/v1/assignments/2/accept", null, ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.ASSIGNMENT_ACCESS_DENIED, response.body?.error?.code)
        assertStatus(2, AssignmentStatus.PENDING)
        assertNoEmail()
    }

    @Test
    fun `assignment of another agent no longer pending is forbidden, not conflict`() {
        val response = rest.postForEntity("/v1/assignments/5/accept", null, ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.ASSIGNMENT_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    @Sql(
        scripts = ["/db/test/clean.sql", "/db/test/mandate/AcceptAssignmentEndpoint.sql"],
        statements = ["UPDATE T_MEMBERSHIP SET party_id = NULL WHERE user_id = 11"],
    )
    fun `user without party`() {
        val response = rest.postForEntity("/v1/assignments/1/accept", null, ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.ASSIGNMENT_ACCESS_DENIED, response.body?.error?.code)
        assertStatus(1, AssignmentStatus.PENDING)
    }

    @Test
    fun `assignment not pending`() {
        val response = rest.postForEntity("/v1/assignments/3/accept", null, ErrorResponse::class.java)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.ASSIGNMENT_NOT_PENDING, response.body?.error?.code)
        assertStatus(3, AssignmentStatus.ACCEPTED)
        assertNoEmail()
    }

    @Test
    @Sql(
        scripts = ["/db/test/clean.sql", "/db/test/mandate/AcceptAssignmentEndpoint.sql"],
        statements = ["UPDATE T_MANDATE SET status = 'CANCELLED' WHERE id = 1"],
    )
    fun `mandate cancelled meanwhile`() {
        val response = rest.postForEntity("/v1/assignments/1/accept", null, ErrorResponse::class.java)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.ASSIGNMENT_NOT_PENDING, response.body?.error?.code)
        assertStatus(1, AssignmentStatus.PENDING)

        val mandate = rest.getForEntity("/v1/mandates/1", GetMandateResponse::class.java).body!!.mandate
        assertEquals(MandateStatus.CANCELLED, mandate.status)
        assertNoEmail()
    }

    @Test
    fun `assignment past its TTL`() {
        val response = rest.postForEntity("/v1/assignments/4/accept", null, ErrorResponse::class.java)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.ASSIGNMENT_NOT_PENDING, response.body?.error?.code)
        assertStatus(4, AssignmentStatus.PENDING)
    }

    private fun assertNoEmail() {
        // The email is sent asynchronously: give a wrongly sent one the time to arrive
        assertFalse(smtp.waitForIncomingEmail(1000, 1), "no email expected")
    }

    private fun assertStatus(id: Long, status: AssignmentStatus) {
        anonymousUser = false // reading the assignment needs a token
        admin = true // the read only observes the state: the caller under test may no longer read it
        try {
            val assignment =
                rest.getForEntity("/v1/assignments/$id", GetAssignmentResponse::class.java).body!!.assignment
            assertEquals(status, assignment.status)
        } finally {
            admin = false
        }
    }
}
