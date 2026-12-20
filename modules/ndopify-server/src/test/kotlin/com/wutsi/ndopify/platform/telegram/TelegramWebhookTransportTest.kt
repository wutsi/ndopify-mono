package com.wutsi.ndopify.platform.telegram

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.platform.telegram.model.TelegramBotCommand
import org.junit.jupiter.api.Test
import org.mockito.Mockito.verifyNoInteractions
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TelegramWebhookTransportTest {
    private val client = mock<TelegramClient>()
    private val menuCommands = listOf(
        TelegramBotCommand("ajouter", "Ajouter un bien"),
        TelegramBotCommand("position", "Capturer la position d'un bien"),
    )

    @Test
    fun `webhook mode registers the URL, the secret and the bot menu`() {
        val transport = TelegramWebhookTransport(
            client,
            "webhook",
            "https://host/telegram/webhook",
            "secret",
            menuCommands,
        )

        transport.start()

        verify(client).setWebhook("https://host/telegram/webhook", "secret")
        verify(client).setMyCommands(menuCommands)
        assertTrue(transport.isRunning())
        transport.stop()
        assertFalse(transport.isRunning())
    }

    @Test
    fun `not running before start`() {
        // Spring skips start() on a Lifecycle that already reports itself running
        assertFalse(
            TelegramWebhookTransport(client, "webhook", "https://host/telegram/webhook", "secret", menuCommands)
                .isRunning(),
        )
    }

    @Test
    fun `a blank URL fails fast`() {
        assertFailsWith<IllegalStateException> {
            TelegramWebhookTransport(client, "webhook", "", "secret", menuCommands).start()
        }
    }

    @Test
    fun `a blank secret fails fast`() {
        assertFailsWith<IllegalStateException> {
            TelegramWebhookTransport(client, "webhook", "https://host/telegram/webhook", "", menuCommands).start()
        }
    }

    @Test
    fun `polling mode does nothing`() {
        val transport = TelegramWebhookTransport(
            client,
            "polling",
            "https://host/telegram/webhook",
            "secret",
            menuCommands,
        )

        transport.start()

        verifyNoInteractions(client)
        verify(client, never()).setMyCommands(any())
        assertFalse(transport.isRunning())
    }

    @Test
    fun `a failed registration does not crash startup`() {
        doThrow(RuntimeException("Telegram is down")).whenever(client).setWebhook(any(), any())

        TelegramWebhookTransport(client, "webhook", "https://host/telegram/webhook", "secret", menuCommands).start()

        verify(client).setWebhook("https://host/telegram/webhook", "secret")
        verify(client).setMyCommands(menuCommands)
    }

    @Test
    fun `a failed menu registration does not crash startup`() {
        doThrow(RuntimeException("Telegram is down")).whenever(client).setMyCommands(any())

        val transport = TelegramWebhookTransport(
            client,
            "webhook",
            "https://host/telegram/webhook",
            "secret",
            menuCommands,
        )

        transport.start()

        verify(client).setWebhook("https://host/telegram/webhook", "secret")
        verify(client).setMyCommands(menuCommands)
        assertTrue(transport.isRunning())
    }
}
