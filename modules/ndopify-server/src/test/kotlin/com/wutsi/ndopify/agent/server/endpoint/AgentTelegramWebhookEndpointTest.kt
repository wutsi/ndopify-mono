package com.wutsi.ndopify.agent.server.endpoint

import com.wutsi.ndopify.BaseEndpointIntegrationTest
import com.wutsi.ndopify.agent.server.dao.AgentTelegramAttemptRepository
import com.wutsi.ndopify.agent.server.dao.AgentTelegramRepository
import com.wutsi.ndopify.agent.server.domain.AgentTelegramEntity
import com.wutsi.ndopify.agent.server.telegram.AgentTelegramStartCommand
import com.wutsi.ndopify.platform.telegram.TelegramClient
import org.mockito.Mockito.verify
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.MediaType
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@TestPropertySource(
    properties = [
        "ndopify.telegram.transport=webhook",
        "ndopify.telegram.webhook.url=https://test.example/telegram/webhook",
        "ndopify.telegram.webhook.secret=test-secret",
    ],
)
@Sql(
    scripts = ["/db/test/clean.sql", "/db/test/agent/GetAgentEndpoint.sql"],
    statements = [
        // Agent 2 belongs to tenant 2; the webhook below carries no token and no tenant. The digest is the SHA-256
        // of 0123456789abcdefghijklmnopqrstuvwxyzABCDEFG.
        "INSERT INTO T_AGENT_TELEGRAM(tenant_id, agent_id, code, code_expires_at) " +
            "VALUES (2, 2, '834b6e67aab8d76ccef4846478052cf0737a3107973ec19c7b7ec9dd1b1cf304', " +
            "DATE_ADD(UTC_TIMESTAMP(), INTERVAL 10 MINUTE))",
    ],
)
class AgentTelegramWebhookEndpointTest : BaseEndpointIntegrationTest() {
    @MockitoBean
    private lateinit var client: TelegramClient

    @Autowired
    private lateinit var dao: AgentTelegramRepository

    @Autowired
    private lateinit var attempts: AgentTelegramAttemptRepository

    @Test
    fun `a start-link from another tenant links its agent`() {
        val response = post("""{"update_id":1,"message":{"message_id":2,"chat":{"id":777},"text":"/start 0123456789abcdefghijklmnopqrstuvwxyzABCDEFG"}}""")

        assertEquals(HttpStatus.OK, response)
        val link = dao.findByAgentId(2L)!!
        assertEquals(777L, link.chatId)
        assertNotNull(link.linkedAt)
        assertNull(link.code)
        assertNull(link.codeExpiresAt)
        verify(client).sendMessage(777L, AgentTelegramStartCommand.CONNECTED)
    }

    @Test
    fun `a used link is refused, and the chat stays unlinked`() {
        post("""{"update_id":3,"message":{"message_id":4,"chat":{"id":778},"text":"/start 0123456789abcdefghijklmnopqrstuvwxyzABCDEFG"}}""")

        val response = post("""{"update_id":2,"message":{"message_id":3,"chat":{"id":777},"text":"/start 0123456789abcdefghijklmnopqrstuvwxyzABCDEFG"}}""")

        assertEquals(HttpStatus.OK, response)
        assertNull(dao.findByChatId(777L))
        verify(client).sendMessage(777L, AgentTelegramStartCommand.INVALID)
    }

    @Test
    fun `an unknown token gets the invalid message and writes nothing`() {
        val response = post("""{"update_id":2,"message":{"message_id":3,"chat":{"id":777},"text":"/start AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"}}""")

        assertEquals(HttpStatus.OK, response)
        val link = dao.findByAgentId(2L)!!
        assertNull(link.chatId)
        assertEquals("834b6e67aab8d76ccef4846478052cf0737a3107973ec19c7b7ec9dd1b1cf304", link.code)
        verify(client).sendMessage(777L, AgentTelegramStartCommand.INVALID)
    }

    /**
     * Story AC 8: a chat linked to one agent opening another agent's valid link is refused with the *linked
     * elsewhere* copy; neither link is consumed nor the attempt counted.
     */
    @Test
    fun `a chat linked to another agent is refused and keeps both links`() {
        dao.save(AgentTelegramEntity(tenantId = 1L, agentId = 1L, chatId = 777L, linkedAt = Date()))

        val response = post("""{"update_id":2,"message":{"message_id":3,"chat":{"id":777},"text":"/start 0123456789abcdefghijklmnopqrstuvwxyzABCDEFG"}}""")

        assertEquals(HttpStatus.OK, response)
        assertEquals(777L, dao.findByAgentId(1L)!!.chatId)
        val pending = dao.findByAgentId(2L)!!
        assertNull(pending.chatId)
        assertEquals("834b6e67aab8d76ccef4846478052cf0737a3107973ec19c7b7ec9dd1b1cf304", pending.code)
        assertNull(attempts.findByChatId(777L))
        verify(client).sendMessage(777L, AgentTelegramStartCommand.CHAT_LINKED)
    }

    @Test
    fun `the removed connect command is ignored`() {
        val response = post("""{"update_id":2,"message":{"message_id":3,"chat":{"id":777},"text":"/connect 123456"}}""")

        assertEquals(HttpStatus.OK, response)
        val link = dao.findByAgentId(2L)!!
        assertNull(link.chatId)
        verify(client).sendMessage(777L, "OK")
    }

    private fun post(body: String): HttpStatusCode {
        val headers = HttpHeaders().apply {
            contentType = MediaType.APPLICATION_JSON
            set("X-Telegram-Bot-Api-Secret-Token", "test-secret")
        }
        return rest.postForEntity("/telegram/webhook", HttpEntity(body, headers), Void::class.java).statusCode
    }
}
