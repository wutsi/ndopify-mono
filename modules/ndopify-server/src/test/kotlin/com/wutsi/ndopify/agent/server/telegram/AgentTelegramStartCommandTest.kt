package com.wutsi.ndopify.agent.server.telegram

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.service.AgentTelegramLinkResult
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.agent.server.service.TelegramTokenGenerator
import com.wutsi.ndopify.platform.telegram.model.TelegramChat
import com.wutsi.ndopify.platform.telegram.model.TelegramMessage
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AgentTelegramStartCommandTest {
    private val service = mock<AgentTelegramService>()
    private val generator = mock<TelegramTokenGenerator>()
    private val now = Instant.parse("2026-11-15T10:00:00Z")
    private val command = AgentTelegramStartCommand(
        service = service,
        generator = generator,
        clock = Clock.fixed(now, ZoneOffset.UTC),
    )

    private val token = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFG"

    init {
        doReturn(true).whenever(generator).isToken(token)
    }

    @Test
    fun `start without a payload welcomes an unlinked chat`() {
        doReturn(false).whenever(service).isLinked(777L)

        assertEquals(AgentTelegramStartCommand.WELCOME, command.replyTo(message("/start"))?.messages?.single()?.text)
    }

    @Test
    fun `start without a payload tells a linked chat it is connected`() {
        doReturn(true).whenever(service).isLinked(777L)

        assertEquals(AgentTelegramStartCommand.ALREADY_CONNECTED, command.replyTo(message("/start"))?.messages?.single()?.text)
    }

    @Test
    fun `start with a token links the chat`() {
        doReturn(AgentTelegramLinkResult.Connected).whenever(service).connect(token, 777L)

        assertEquals(AgentTelegramStartCommand.CONNECTED, command.replyTo(message("/start $token"))?.messages?.single()?.text)
        assertEquals(
            AgentTelegramStartCommand.CONNECTED,
            command.replyTo(message("/start@ndopify_bot $token"))?.messages?.single()?.text,
        )
    }

    @Test
    fun `a connected chat is told it is already connected`() {
        doReturn(AgentTelegramLinkResult.AlreadyConnected).whenever(service).connect(token, 777L)

        assertEquals(AgentTelegramStartCommand.ALREADY_CONNECTED, command.replyTo(message("/start $token"))?.messages?.single()?.text)

        verify(service, never()).isLinked(any())
    }

    @Test
    fun `a malformed payload is refused without a lookup`() {
        assertEquals(AgentTelegramStartCommand.INVALID, command.replyTo(message("/start 123456"))?.messages?.single()?.text)
        assertEquals(
            AgentTelegramStartCommand.INVALID,
            command.replyTo(message("/start 0123456789abcdefghijklmnopqrstuvwxyzABCDEF"))?.messages?.single()?.text,
        )
        assertEquals(
            AgentTelegramStartCommand.INVALID,
            command.replyTo(message("/start 0123456789abcdefghijklmnopqrstuvwxyzABCDEF+"))?.messages?.single()?.text,
        )

        verify(service, never()).connect(any(), any())
        verify(service, never()).isLinked(any())
    }

    @Test
    fun `an invalid link says so`() {
        doReturn(AgentTelegramLinkResult.InvalidLink).whenever(service).connect(token, 777L)

        assertEquals(AgentTelegramStartCommand.INVALID, command.replyTo(message("/start $token"))?.messages?.single()?.text)
    }

    @Test
    fun `a chat linked elsewhere is refused`() {
        doReturn(AgentTelegramLinkResult.ChatAlreadyLinked).whenever(service).connect(token, 777L)

        assertEquals(AgentTelegramStartCommand.CHAT_LINKED, command.replyTo(message("/start $token"))?.messages?.single()?.text)
    }

    @Test
    fun `a locked chat is told when to retry`() {
        doReturn(AgentTelegramLinkResult.Locked(Date(now.toEpochMilli() + 61_000)))
            .whenever(service).connect(token, 777L)
        assertEquals(
            "Trop de tentatives. Réessayez dans 2 minutes.",
            command.replyTo(message("/start $token"))?.messages?.single()?.text,
        )

        doReturn(AgentTelegramLinkResult.Locked(Date(now.toEpochMilli() + 30_000)))
            .whenever(service).connect(token, 777L)
        assertEquals(
            "Trop de tentatives. Réessayez dans 1 minute.",
            command.replyTo(message("/start $token"))?.messages?.single()?.text,
        )

        doReturn(AgentTelegramLinkResult.Locked(Date(now.toEpochMilli() - 1)))
            .whenever(service).connect(token, 777L)
        assertEquals(AgentTelegramStartCommand.LOCKED_LATER, command.replyTo(message("/start $token"))?.messages?.single()?.text)
    }

    @Test
    fun `another message is not its command`() {
        assertNull(command.replyTo(message("bonjour")))
        assertNull(command.replyTo(TelegramMessage(chat = TelegramChat(id = 777L), text = null)))

        verify(service, never()).isLinked(any())
        verify(service, never()).connect(any(), any())
    }

    @Test
    fun `the command is case-insensitive and tolerates spaces`() {
        doReturn(AgentTelegramLinkResult.Connected).whenever(service).connect(token, 777L)

        assertEquals(
            AgentTelegramStartCommand.CONNECTED,
            command.replyTo(message("  /START  $token "))?.messages?.single()?.text,
        )
    }

    private fun message(text: String?) = TelegramMessage(chat = TelegramChat(id = 777L), text = text)
}
