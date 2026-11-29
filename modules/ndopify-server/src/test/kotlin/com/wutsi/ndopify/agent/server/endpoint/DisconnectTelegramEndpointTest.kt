package com.wutsi.ndopify.agent.server.endpoint

import com.wutsi.ndopify.agent.dto.GetAgentResponse
import com.wutsi.ndopify.agent.server.dao.AgentTelegramRepository
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

@Sql(
    scripts = [
        "/db/test/clean.sql",
        "/db/test/agent/GetAgentEndpoint.sql",
        "/db/test/agent/DisconnectTelegramEndpoint.sql",
    ],
    statements = [
        "INSERT INTO T_USER(id, email) VALUES (11, 'ray.sponsible@gmail.com'), (12, 'no.agent@example.com')",
        "INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES (101, 1, 'no.agent@example.com', 'No', 'Agent')",
        "INSERT INTO T_MEMBERSHIP(id, tenant_id, user_id, party_id) VALUES (11, 1, 11, 100), (12, 1, 12, 101)",
    ],
)
class DisconnectTelegramEndpointTest : AbstractAgentEndpointTest() {
    @Autowired
    private lateinit var dao: AgentTelegramRepository

    @Test
    fun `disconnect removes the link`() {
        val response = rest.exchange("/v1/agents/me/telegram", HttpMethod.DELETE, null, Void::class.java)

        assertEquals(HttpStatus.NO_CONTENT, response.statusCode)
        val link = dao.findByAgentId(1L)!!
        assertNull(link.chatId)
        assertNull(link.linkedAt)
        assertNull(link.code)
        assertNull(link.codeExpiresAt)

        val me = rest.getForEntity("/v1/agents/me", GetAgentResponse::class.java)
        assertFalse(me.body!!.agent.telegramConnected)
    }

    @Test
    @Sql(statements = ["DELETE FROM T_AGENT_TELEGRAM"])
    fun `disconnect when not connected is a no-op`() {
        val response = rest.exchange("/v1/agents/me/telegram", HttpMethod.DELETE, null, Void::class.java)

        assertEquals(HttpStatus.NO_CONTENT, response.statusCode)
        assertNull(dao.findByAgentId(1L))
    }

    @Test
    fun `not an agent`() {
        userId = 12L

        val response = rest.exchange("/v1/agents/me/telegram", HttpMethod.DELETE, null, ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.AGENT_NOT_FOUND, response.body!!.error.code)
    }

    @Test
    fun anonymous() {
        anonymousUser = true

        val response = rest.exchange("/v1/agents/me/telegram", HttpMethod.DELETE, null, ErrorResponse::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
    }
}
