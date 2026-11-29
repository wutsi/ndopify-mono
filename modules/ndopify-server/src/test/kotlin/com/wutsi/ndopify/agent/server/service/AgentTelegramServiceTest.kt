package com.wutsi.ndopify.agent.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.dao.AgentTelegramRepository
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.domain.AgentTelegramAttemptEntity
import com.wutsi.ndopify.agent.server.domain.AgentTelegramEntity
import com.wutsi.ndopify.agent.server.event.AgentTelegramLinkCreatedEvent
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.security.server.service.MembershipService
import org.springframework.context.ApplicationEventPublisher
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentTelegramServiceTest {
    private val dao = mock<AgentTelegramRepository>()
    private val generator = mock<TelegramTokenGenerator>()
    private val attempts = mock<AgentTelegramAttemptService>()
    private val eventPublisher = mock<ApplicationEventPublisher>()
    private val membershipService = mock<MembershipService>()
    private val now = Instant.parse("2026-11-15T10:00:00Z").toEpochMilli()
    private val service = AgentTelegramService(
        dao = dao,
        generator = generator,
        attempts = attempts,
        eventPublisher = eventPublisher,
        clock = Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC),
        membershipService = membershipService,
        properties = AgentTelegramProperties(tokenTtlMinutes = 15),
    )

    private val agent = AgentEntity(id = 10L, party = PartyEntity(id = 100L))

    init {
        doReturn(1L).whenever(membershipService).currentTenantId()
        doReturn("T").whenever(generator).generate()
        doReturn("hash").whenever(generator).hash("T")
        whenever(dao.save(any())).thenAnswer { it.arguments[0] as AgentTelegramEntity }
    }

    @Test
    fun `request stores the token's hash valid 15 minutes and publishes the token`() {
        doReturn(null).whenever(dao).findByAgentId(10L)
        val saved = argumentCaptor<AgentTelegramEntity>()

        service.requestLink(agent)

        verify(dao).save(saved.capture())
        assertEquals(1L, saved.firstValue.tenantId)
        assertEquals(10L, saved.firstValue.agentId)
        assertEquals("hash", saved.firstValue.code)
        assertEquals(Date(now + 15 * 60_000), saved.firstValue.codeExpiresAt)
        assertNull(saved.firstValue.chatId)
        verify(eventPublisher).publishEvent(AgentTelegramLinkCreatedEvent(1L, 10L, "T", 15))
    }

    @Test
    fun `a new request replaces the previous hash`() {
        val existing = AgentTelegramEntity(id = 3L, tenantId = 1L, agentId = 10L, code = "old", codeExpiresAt = Date(now))
        doReturn(existing).whenever(dao).findByAgentId(10L)

        service.requestLink(agent)

        val saved = argumentCaptor<AgentTelegramEntity>()
        verify(dao).save(saved.capture())
        assertEquals(3L, saved.firstValue.id)
        assertEquals("hash", saved.firstValue.code)
    }

    @Test
    fun `an already connected agent is refused`() {
        doReturn(AgentTelegramEntity(id = 3L, tenantId = 1L, agentId = 10L, chatId = 555L)).whenever(dao).findByAgentId(10L)

        val ex = assertFailsWith<ConflictException> { service.requestLink(agent) }

        assertEquals(ErrorCode.AGENT_TELEGRAM_ALREADY_CONNECTED, ex.error.code)
        verify(dao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any())
    }

    @Test
    fun `a valid link links the chat and resets the chat's failures`() {
        val state = state()
        doReturn(null).whenever(dao).findByChatId(777L)
        doReturn(state).whenever(attempts).lock(777L)
        doReturn(row()).whenever(dao).findByCode("hash")
        doReturn(1).whenever(dao).link("hash", 777L, Date(now))

        assertEquals(AgentTelegramLinkResult.Connected, service.connect("T", 777L))

        verify(attempts).reset(state)
    }

    @Test
    fun `an unknown link is invalid and counts`() {
        val state = state()
        doReturn(null).whenever(dao).findByChatId(777L)
        doReturn(state).whenever(attempts).lock(777L)
        doReturn(null).whenever(dao).findByCode("hash")

        assertEquals(AgentTelegramLinkResult.InvalidLink, service.connect("T", 777L))

        verify(attempts).recordFailure(state)
    }

    @Test
    fun `an expired link is invalid and counts`() {
        val state = state()
        doReturn(null).whenever(dao).findByChatId(777L)
        doReturn(state).whenever(attempts).lock(777L)
        doReturn(row(expiresAt = Date(now - 1))).whenever(dao).findByCode("hash")

        assertEquals(AgentTelegramLinkResult.InvalidLink, service.connect("T", 777L))

        verify(attempts).recordFailure(state)
    }

    @Test
    fun `a link used meanwhile is invalid and counts`() {
        val state = state()
        doReturn(null).whenever(dao).findByChatId(777L)
        doReturn(state).whenever(attempts).lock(777L)
        doReturn(row()).whenever(dao).findByCode("hash")
        doReturn(0).whenever(dao).link("hash", 777L, Date(now))

        assertEquals(AgentTelegramLinkResult.InvalidLink, service.connect("T", 777L))

        verify(attempts).recordFailure(state)
    }

    @Test
    fun `a locked chat is refused without a lookup`() {
        val retryAt = Date(now + 60_000)
        doReturn(null).whenever(dao).findByChatId(777L)
        doReturn(state(retryAt = retryAt)).whenever(attempts).lock(777L)

        assertEquals(AgentTelegramLinkResult.Locked(retryAt), service.connect("T", 777L))

        verify(dao, never()).findByCode(any())
        verify(attempts, never()).recordFailure(any())
    }

    @Test
    fun `a chat linked to another agent is refused without a lock`() {
        doReturn(AgentTelegramEntity(id = 9L, agentId = 20L, chatId = 777L)).whenever(dao).findByChatId(777L)
        doReturn(row(agentId = 10L)).whenever(dao).findByCode("hash")

        assertEquals(AgentTelegramLinkResult.ChatAlreadyLinked, service.connect("T", 777L))

        verify(attempts, never()).lock(any())
        verify(dao, never()).link(any(), any(), any())
    }

    @Test
    fun `a chat linked to the token's own agent is already connected`() {
        doReturn(AgentTelegramEntity(id = 9L, agentId = 20L, chatId = 777L)).whenever(dao).findByChatId(777L)
        doReturn(row(agentId = 20L)).whenever(dao).findByCode("hash")

        assertEquals(AgentTelegramLinkResult.AlreadyConnected, service.connect("T", 777L))

        verify(attempts, never()).lock(any())
        verify(dao, never()).link(any(), any(), any())
    }

    @Test
    fun `a linked chat opening an unusable link is already connected`() {
        doReturn(AgentTelegramEntity(id = 9L, agentId = 20L, chatId = 777L)).whenever(dao).findByChatId(777L)
        doReturn(null).whenever(dao).findByCode("hash")

        assertEquals(AgentTelegramLinkResult.AlreadyConnected, service.connect("T", 777L))

        verify(attempts, never()).lock(any())
    }

    @Test
    fun `the token is looked up by its hash`() {
        doReturn(null).whenever(dao).findByChatId(777L)
        doReturn(state()).whenever(attempts).lock(777L)
        doReturn(row()).whenever(dao).findByCode("hash")
        doReturn(1).whenever(dao).link("hash", 777L, Date(now))

        service.connect("T", 777L)

        verify(dao).findByCode("hash")
        verify(dao, never()).findByCode("T")
    }

    @Test
    fun `a token of another tenant links that agent`() {
        doReturn(null).whenever(dao).findByChatId(777L)
        doReturn(state()).whenever(attempts).lock(777L)
        doReturn(AgentTelegramEntity(id = 9L, tenantId = 2L, agentId = 20L, code = "hash", codeExpiresAt = Date(now + 60_000)))
            .whenever(dao).findByCode("hash")
        doReturn(1).whenever(dao).link("hash", 777L, Date(now))

        assertEquals(AgentTelegramLinkResult.Connected, service.connect("T", 777L))
    }

    @Test
    fun `a linked chat is recognized`() {
        doReturn(AgentTelegramEntity(id = 9L, tenantId = 1L, agentId = 20L, chatId = 777L))
            .whenever(dao).findByChatId(777L)

        assertTrue(service.isLinked(777L))
    }

    @Test
    fun `an unknown chat is not linked`() {
        doReturn(null).whenever(dao).findByChatId(777L)

        assertFalse(service.isLinked(777L))
    }

    private fun state(retryAt: Date? = null) = AgentTelegramAttemptState(
        chatId = 777L,
        now = Date(now),
        global = AgentTelegramAttemptEntity(id = 1L, chatId = AgentTelegramAttemptService.GLOBAL_CHAT_ID),
        chat = null,
        retryAt = retryAt,
    )

    private fun row(agentId: Long = 20L, expiresAt: Date? = Date(now + 60_000)) =
        AgentTelegramEntity(id = 9L, tenantId = 1L, agentId = agentId, code = "hash", codeExpiresAt = expiresAt)

    // --- chatId / findByChatId

    @Test
    fun `chatId - the linked chat`() {
        doReturn(AgentTelegramEntity(id = 9L, tenantId = 1L, agentId = 20L, chatId = 1000L))
            .whenever(dao).findByAgentId(20L)

        assertEquals(1000L, service.chatId(20L))
    }

    @Test
    fun `chatId - null while only a token is pending`() {
        doReturn(AgentTelegramEntity(id = 9L, tenantId = 1L, agentId = 20L, code = "hash"))
            .whenever(dao).findByAgentId(20L)

        assertNull(service.chatId(20L))
    }

    @Test
    fun `chatId - null without a link row`() {
        doReturn(null).whenever(dao).findByAgentId(20L)

        assertNull(service.chatId(20L))
    }

    @Test
    fun `findByChatId - the link of the chat, with its tenant`() {
        val row = AgentTelegramEntity(id = 9L, tenantId = 2L, agentId = 90L, chatId = 2000L, linkedAt = Date(now))
        doReturn(row).whenever(dao).findByChatId(2000L)

        assertEquals(row, service.findByChatId(2000L))
    }
}
