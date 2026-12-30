package com.wutsi.ndopify.config.platform

import com.wutsi.ndopify.onboarding.server.conversation.OnboardingMenu
import com.wutsi.ndopify.onboarding.server.telegram.TELEGRAM_CAPABILITIES
import com.wutsi.ndopify.platform.telegram.TelegramCallbackHandler
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.TelegramCommand
import com.wutsi.ndopify.platform.telegram.TelegramHealthIndicator
import com.wutsi.ndopify.platform.telegram.TelegramPollingTransport
import com.wutsi.ndopify.platform.telegram.TelegramUpdateHandler
import com.wutsi.ndopify.platform.telegram.TelegramWebhookTransport
import com.wutsi.ndopify.platform.telegram.model.TelegramBotCommand
import com.wutsi.ndopify.platform.util.http.Http
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.http.client.HttpClientSettings
import org.springframework.boot.http.client.JdkHttpClientBuilder
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import tools.jackson.databind.json.JsonMapper
import java.net.http.HttpClient
import java.time.Clock
import java.time.Duration

/**
 * Wires the Telegram bot: the client over its own [Http] (HTTP/1.1, no JDK read timeout: [Http] sets the configured
 * one on each request, and a long poll takes up to `ndopify.telegram.polling.timeout-seconds`).
 */
@Configuration
class TelegramConfiguration(
    @param:Value("\${ndopify.telegram.token}") private val token: String,
    @param:Value("\${ndopify.telegram.transport}") private val transport: String,
    @param:Value("\${ndopify.telegram.polling.enabled:true}") private val pollingEnabled: Boolean,
    @param:Value("\${ndopify.telegram.polling.timeout-seconds:20}") private val pollingTimeoutSeconds: Int,
    @param:Value("\${ndopify.telegram.webhook.url:}") private val webhookUrl: String,
    @param:Value("\${ndopify.telegram.webhook.secret:}") private val webhookSecret: String,
    @param:Value("\${ndopify.telegram.health.up-ttl-minutes:5}") private val healthUpTtlMinutes: Long,
    @param:Value("\${ndopify.telegram.health.down-ttl-minutes:1}") private val healthDownTtlMinutes: Long,
    private val clock: Clock,
    private val objectMapper: JsonMapper,
    private val httpClientSettings: HttpClientSettings,
) {
    companion object {
        /**
         * The bot menu published at startup: `/add`, `/cancel`, `/photos`, `/mandates` and, on this pin-capable
         * channel, `/position`.
         */
        val MENU_COMMANDS: List<TelegramBotCommand> = OnboardingMenu.commands(TELEGRAM_CAPABILITIES)
            .map { TelegramBotCommand(it.command, it.description) }
    }

    @Bean
    fun telegramClient(): TelegramClient = TelegramClient(token, telegramHttp())

    @Bean
    fun telegramUpdateHandler(
        client: TelegramClient,
        commands: List<TelegramCommand>,
        callbackHandlers: List<TelegramCallbackHandler>,
    ): TelegramUpdateHandler = TelegramUpdateHandler(client, commands, callbackHandlers)

    @Bean
    fun telegramPollingTransport(
        client: TelegramClient,
        handler: TelegramUpdateHandler,
    ): TelegramPollingTransport = TelegramPollingTransport(
        client,
        handler,
        pollingEnabled && transport == "polling",
        pollingTimeoutSeconds,
        MENU_COMMANDS,
    )

    @Bean
    fun telegramWebhookTransport(client: TelegramClient): TelegramWebhookTransport =
        TelegramWebhookTransport(client, transport, webhookUrl, webhookSecret, MENU_COMMANDS)

    /**
     * The `telegram` health indicator is a plain `HealthIndicator` bean: Spring Boot registers every such bean in the
     * health registry whatever `management.health.<id>.enabled` says (that property only gates its own
     * auto-configured indicators). So it's gated here instead, and the `qa` profile's `false` really keeps the test
     * suite offline: every `/actuator/health` would otherwise call Telegram.
     */
    @Bean
    @ConditionalOnProperty(name = ["management.health.telegram.enabled"], havingValue = "true", matchIfMissing = true)
    fun telegramHealthIndicator(client: TelegramClient): TelegramHealthIndicator =
        TelegramHealthIndicator(
            client,
            clock,
            Duration.ofMinutes(healthUpTtlMinutes),
            Duration.ofMinutes(healthDownTtlMinutes),
        )

    private fun telegramHttp() = Http(
        client = JdkHttpClientBuilder()
            .withCustomizer { builder -> builder.version(HttpClient.Version.HTTP_1_1) }
            .build(httpClientSettings.withReadTimeout(null)),
        objectMapper = objectMapper,
        readTimeout = httpClientSettings.readTimeout(),
    )
}
