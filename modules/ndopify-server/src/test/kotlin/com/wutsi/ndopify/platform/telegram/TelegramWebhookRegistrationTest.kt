package com.wutsi.ndopify.platform.telegram

import com.nhaarman.mockitokotlin2.verify
import com.wutsi.ndopify.BaseEndpointIntegrationTest
import com.wutsi.ndopify.platform.telegram.model.TelegramBotCommand
import org.junit.jupiter.api.Test
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean

@TestPropertySource(
    properties = [
        "ndopify.telegram.transport=webhook",
        "ndopify.telegram.webhook.url=https://test.example/telegram/webhook",
        "ndopify.telegram.webhook.secret=test-secret",
    ],
)
class TelegramWebhookRegistrationTest : BaseEndpointIntegrationTest() {
    @MockitoBean
    private lateinit var client: TelegramClient

    @Test
    fun `AC1 - bot menu registers ajouter photos position and mandates in order`() {
        verify(client).setWebhook("https://test.example/telegram/webhook", "test-secret")
        verify(client).setMyCommands(
            listOf(
                TelegramBotCommand("ajouter", "Ajouter un bien"),
                TelegramBotCommand("photos", "Ajouter des photos"),
                TelegramBotCommand("position", "Capturer la position d'un bien"),
                TelegramBotCommand("mandates", "Mes mandats"),
            ),
        )
    }
}
