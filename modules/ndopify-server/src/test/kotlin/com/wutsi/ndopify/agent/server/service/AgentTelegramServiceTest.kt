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
    private val eventPublisher = mock<ApplicationEventPublisher>()
    private val membershipService = mock<MembershipService>()
    private val now = Instant.parse("2026-11-15T10:00:00Z").toEpochMilli()
    private val service = AgentTelegramService(
        dao = dao,
        generator = generator,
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
    fun `a valid code links the chat`() {
        doReturn(row(code = "123456", expiresAt = Date(now + 60_000))).whenever(dao).findByCode("123456")
        doReturn(null).whenever(dao).findByChatId(777L)
        doReturn(1).whenever(dao).link("123456", 777L, Date(now))

        assertEquals(AgentTelegramLinkResult.CONNECTED, service.connect("123456", 777L))

        verify(dao).link("123456", 777L, Date(now))
    }

    @Test
    fun `an expired code is invalid`() {
        doReturn(row(code = "123456", expiresAt = Date(now - 1))).whenever(dao).findByCode("123456")

        assertEquals(AgentTelegramLinkResult.INVALID_CODE, service.connect("123456", 777L))
        verify(dao, never()).link(any(), any(), any())
    }

    @Test
    fun `an unknown code is invalid`() {
        doReturn(null).whenever(dao).findByCode("000000")

        assertEquals(AgentTelegramLinkResult.INVALID_CODE, service.connect("000000", 777L))
        verify(dao, never()).link(any(), any(), any())
    }

    @Test
    fun `a code taken meanwhile is invalid`() {
        doReturn(row()).whenever(dao).findByCode("123456")
        doReturn(null).whenever(dao).findByChatId(777L)
        doReturn(0).whenever(dao).link("123456", 777L, Date(now))

        assertEquals(AgentTelegramLinkResult.INVALID_CODE, service.connect("123456", 777L))
    }

    @Test
    fun `a chat linked to another agent is refused`() {
        doReturn(row()).whenever(dao).findByCode("123456")
        doReturn(AgentTelegramEntity(id = 9L, agentId = 20L, chatId = 777L)).whenever(dao).findByChatId(777L)

        assertEquals(AgentTelegramLinkResult.CHAT_ALREADY_LINKED, service.connect("123456", 777L))
        verify(dao, never()).link(any(), any(), any())
    }

    @Test
    fun `a code of another tenant links that agent`() {
        doReturn(AgentTelegramEntity(id = 9L, tenantId = 2L, agentId = 20L, code = "123456", codeExpiresAt = Date(now + 60_000)))
            .whenever(dao).findByCode("123456")
        doReturn(null).whenever(dao).findByChatId(777L)
        doReturn(1).whenever(dao).link("123456", 777L, Date(now))

        assertEquals(AgentTelegramLinkResult.CONNECTED, service.connect("123456", 777L))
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

    private fun row(code: String? = "123456", expiresAt: Date? = Date(now + 60_000)) =
        AgentTelegramEntity(id = 9L, tenantId = 1L, agentId = 20L, code = code, codeExpiresAt = expiresAt)

    // --- chatId / findByChatId

    @Test
    fun `chatId - the linked chat`() {
        doReturn(AgentTelegramEntity(id = 9L, tenantId = 1L, agentId = 20L, chatId = 1000L))
            .whenever(dao).findByAgentId(20L)

        assertEquals(1000L, service.chatId(20L))
    }

    @Test
    fun `chatId - null while only a code is pending`() {
        doReturn(AgentTelegramEntity(id = 9L, tenantId = 1L, agentId = 20L, code = "123456"))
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
