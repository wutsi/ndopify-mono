package com.wutsi.ndopify.platform.telegram

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.telegram.model.TelegramCallbackQuery
import com.wutsi.ndopify.platform.telegram.model.TelegramChat
import com.wutsi.ndopify.platform.telegram.model.TelegramMessage
import com.wutsi.ndopify.platform.telegram.model.TelegramMessageEntity
import com.wutsi.ndopify.platform.telegram.model.TelegramUpdate
import org.junit.jupiter.api.Test
import org.mockito.Mockito.verifyNoInteractions

class TelegramUpdateHandlerTest {
    private val client = mock<TelegramClient>()
    private val handler = TelegramUpdateHandler(client, emptyList())

    @Test
    fun `a message gets OK`() {
        handler.handle(TelegramUpdate(updateId = 1L, message = TelegramMessage(chat = TelegramChat(id = 123L), text = "hello")))

        verify(client).sendMessage(123L, "OK")
    }

    @Test
    fun `a message without text gets OK`() {
        handler.handle(TelegramUpdate(updateId = 1L, message = TelegramMessage(chat = TelegramChat(id = 123L), text = null)))

        verify(client).sendMessage(123L, "OK")
    }

    @Test
    fun `an update without a message is ignored`() {
        handler.handle(TelegramUpdate(updateId = 1L, message = null))

        verifyNoInteractions(client)
    }

    @Test
    fun `a callback goes to the first handler that handles its data, not to OK`() {
        val skipped = mock<TelegramCallbackHandler>()
        val callbacks = mock<TelegramCallbackHandler>()
        val later = mock<TelegramCallbackHandler>()
        doReturn(false).whenever(skipped).handles("accept:9")
        doReturn(true).whenever(callbacks).handles("accept:9")
        doReturn(true).whenever(later).handles("accept:9")
        val routed = TelegramUpdateHandler(client, emptyList(), listOf(skipped, callbacks, later))
        val callback = TelegramCallbackQuery(id = "cb-1", data = "accept:9")

        routed.handle(TelegramUpdate(updateId = 1L, callbackQuery = callback))

        verify(skipped).handles("accept:9")
        verify(callbacks).handle(callback)
        verifyNoInteractions(later)
        verifyNoInteractions(client)
    }

    @Test
    fun `a callback that no handler handles is ignored`() {
        val callbacks = mock<TelegramCallbackHandler>()
        doReturn(false).whenever(callbacks).handles("open:9")
        val routed = TelegramUpdateHandler(client, emptyList(), listOf(callbacks))

        routed.handle(TelegramUpdate(updateId = 1L, callbackQuery = TelegramCallbackQuery(id = "cb-1", data = "open:9")))

        verify(callbacks).handles("open:9")
        verify(callbacks, never()).handle(any())
        verifyNoInteractions(client)
    }

    @Test
    fun `the first command that answers wins and every message of its reply is sent`() {
        val ignored = mock<TelegramCommand>()
        val command = mock<TelegramCommand>()
        val message = TelegramMessage(chat = TelegramChat(id = 123L), text = "/connect 123456")
        val button = TelegramButton("Ouvrir", url = "https://npc.example")
        doReturn(null).whenever(ignored).replyTo(message)
        doReturn(
            TelegramReply(
                listOf(
                    TelegramOutgoing("reçu"),
                    TelegramOutgoing("à bientôt", listOf(button)),
                ),
            ),
        ).whenever(command).replyTo(message)
        val handler = TelegramUpdateHandler(client, listOf(ignored, command))

        handler.handle(TelegramUpdate(updateId = 1L, message = message))

        verify(ignored).replyTo(message)
        verify(command).replyTo(message)
        verify(client).sendMessage(123L, "reçu", emptyList())
        verify(client).sendMessage(123L, "à bientôt", listOf(button))
        verify(client, never()).sendMessage(123L, "OK")
    }

    @Test
    fun `a failing send is contained and the other messages are still sent`() {
        val command = mock<TelegramCommand>()
        val message = TelegramMessage(chat = TelegramChat(id = 123L), text = "hello")
        doReturn(
            TelegramReply(
                listOf(
                    TelegramOutgoing("premier"),
                    TelegramOutgoing("second"),
                ),
            ),
        ).whenever(command).replyTo(message)
        doThrow(IllegalStateException("Telegram down"))
            .whenever(client).sendMessage(123L, "premier", emptyList())
        val handler = TelegramUpdateHandler(client, listOf(command))

        handler.handle(TelegramUpdate(updateId = 1L, message = message))

        verify(client).sendMessage(123L, "premier", emptyList())
        verify(client).sendMessage(123L, "second", emptyList())
    }

    @Test
    fun `AC1 - an outgoing message carries its entities to sendMessage`() {
        val command = mock<TelegramCommand>()
        val message = TelegramMessage(chat = TelegramChat(id = 123L), text = "hello")
        val entity = TelegramMessageEntity("bold", 0, 4)
        doReturn(TelegramReply(listOf(TelegramOutgoing("bold", emptyList(), listOf(entity))))).whenever(command).replyTo(message)
        val handler = TelegramUpdateHandler(client, listOf(command))

        handler.handle(TelegramUpdate(updateId = 1L, message = message))

        verify(client).sendMessage(123L, "bold", emptyList(), listOf(entity))
    }

    @Test
    fun `a failing OK send is contained`() {
        doThrow(IllegalStateException("Telegram down"))
            .whenever(client).sendMessage(123L, "OK", emptyList())

        handler.handle(TelegramUpdate(updateId = 1L, message = TelegramMessage(chat = TelegramChat(id = 123L), text = "hello")))

        verify(client).sendMessage(123L, "OK", emptyList())
    }
}
