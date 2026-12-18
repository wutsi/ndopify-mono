package com.wutsi.ndopify.onboarding.server.telegram

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentTelegramEntity
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.service.OnboardingConversationService
import com.wutsi.ndopify.platform.telegram.TelegramReply
import com.wutsi.ndopify.platform.telegram.model.TelegramChat
import com.wutsi.ndopify.platform.telegram.model.TelegramMessage
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.platform.tenant.jpa.TenantSessionScope
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions
import org.slf4j.LoggerFactory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class OnboardingTelegramCommandTest {
    companion object {
        private const val CHAT_ID = 123456789L
        private const val AGENT_ID = 20L
        private const val TENANT_ID = 1L
        private const val BOT_USERNAME = "ndop_bot"
    }

    private val conversation = mock<OnboardingConversationService>()
    private val telegramService = mock<AgentTelegramService>()
    private val tenantSession = mock<TenantSessionScope>()
    private val command = OnboardingTelegramCommand(conversation, telegramService, tenantSession, BOT_USERNAME)

    private val link = AgentTelegramEntity(id = 9L, tenantId = TENANT_ID, agentId = AGENT_ID, chatId = CHAT_ID)

    private fun message(
        text: String?,
        chatId: Long = CHAT_ID,
        type: String = "private",
    ) = TelegramMessage(chat = TelegramChat(id = chatId, type = type), text = text)

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
    }

    @Test
    fun `AC1 - group ajouter is refused with the private chat link and creates nothing`() {
        val reply = command.replyTo(message("/ajouter", type = "group"))

        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.group(BOT_USERNAME)), reply)
        assertEquals(
            "https://t.me/$BOT_USERNAME",
            reply?.messages?.single()?.buttons?.single()?.url,
        )
        verifyNoInteractions(conversation)
        verifyNoInteractions(telegramService)
        verifyNoInteractions(tenantSession)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC1 - unlinked ajouter gets the linking steps without a tenant URL`() {
        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)

        val reply = command.replyTo(message("/ajouter"))

        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked()), reply)
        assertEquals(emptyList(), reply?.messages?.single()?.buttons)
        verifyNoInteractions(conversation)
        verifyNoInteractions(tenantSession)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC1 - linked ajouter runs in the chat's tenant context and removes it`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doAnswer {
            assertEquals(TENANT_ID, TenantContext.get())
            OnboardingCopy.entry()
        }.whenever(conversation).start(AGENT_ID)

        val reply = command.replyTo(message("/ajouter"))

        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.entry()), reply)
        verify(tenantSession).reopen()
        verify(conversation).start(AGENT_ID)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC1 - ajouter is matched case-insensitively with an optional bot suffix`() {
        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)

        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked()),
            command.replyTo(message("  /AJOUTER@$BOT_USERNAME  ")),
        )
        verify(telegramService).findByChatId(CHAT_ID)
        verifyNoInteractions(conversation)
    }

    @Test
    fun `AC1 - start and other slash commands are not consumed`() {
        assertNull(command.replyTo(message("/start")))
        assertNull(command.replyTo(message("/start abc")))
        assertNull(command.replyTo(message("/autre@$BOT_USERNAME")))
        assertNull(command.replyTo(message("   ")))
        assertNull(command.replyTo(message(null)))

        verifyNoInteractions(conversation)
        verifyNoInteractions(telegramService)
        verifyNoInteractions(tenantSession)
    }

    @Test
    fun `AC3 - a plain text answer is not consumed without a linked chat`() {
        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)

        assertNull(command.replyTo(message("120 m²")))

        verify(telegramService).findByChatId(CHAT_ID)
        verifyNoInteractions(conversation)
        verifyNoInteractions(tenantSession)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC3 - a plain text answer in a non-private chat is not consumed`() {
        assertNull(command.replyTo(message("120 m²", type = "supergroup")))

        verifyNoInteractions(telegramService)
        verifyNoInteractions(conversation)
        verifyNoInteractions(tenantSession)
    }

    @Test
    fun `AC3 - linked plain text runs in the chat's tenant context and maps the reply`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doAnswer {
            assertEquals(TENANT_ID, TenantContext.get())
            OnboardingCopy.confirmFailed()
        }.whenever(conversation).onText(AGENT_ID, "120 m²")

        val reply = command.replyTo(message("120 m²"))

        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.confirmFailed()), reply)
        verify(tenantSession).reopen()
        verify(conversation).onText(AGENT_ID, "120 m²")
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC3 - a null conversation reply stays unconsumed and clears the tenant`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(null).whenever(conversation).onText(AGENT_ID, "120 m²")

        assertNull(command.replyTo(message("120 m²")))

        verify(tenantSession).reopen()
        verify(conversation).onText(AGENT_ID, "120 m²")
        verifyNoMoreInteractions(conversation)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC5 - a failure replies with unavailable and logs no personal data`() {
        val personal = "Marie Ngo marie.ngo@example.test +237690000042"
        val failingChatId = 987654321L
        doReturn(link.copy(chatId = failingChatId)).whenever(telegramService).findByChatId(failingChatId)
        doThrow(RuntimeException("boom $personal")).whenever(conversation).onText(AGENT_ID, personal)
        doReturn(OnboardingCopy.unavailable()).whenever(conversation).unavailable()

        val logger = LoggerFactory.getLogger(OnboardingTelegramCommand::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        val previousLevel = logger.level
        logger.level = Level.DEBUG
        logger.addAppender(appender)
        try {
            val reply = command.replyTo(message(personal, chatId = failingChatId))

            assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.unavailable()), reply)
        } finally {
            logger.detachAppender(appender)
            logger.level = previousLevel
        }

        verify(tenantSession).reopen()
        assertNull(TenantContext.get())
        assertFalse(appender.list.isEmpty())
        appender.list.forEach { event ->
            listOf(
                failingChatId.toString(),
                personal,
                "Marie",
                "Ngo",
                "marie.ngo@example.test",
                "+237690000042",
            ).forEach { secret ->
                assertFalse(event.formattedMessage.contains(secret), event.formattedMessage)
            }
        }
    }

    @Test
    fun `AC5 - a failure during ajouter replies with unavailable and logs no personal data`() {
        val personal = "Marie Ngo marie.ngo@example.test"
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doThrow(RuntimeException("boom $personal")).whenever(conversation).start(AGENT_ID)
        doReturn(OnboardingCopy.unavailable()).whenever(conversation).unavailable()

        val logger = LoggerFactory.getLogger(OnboardingTelegramCommand::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            assertEquals(
                TelegramOnboardingMapping.toReply(OnboardingCopy.unavailable()),
                command.replyTo(message("/ajouter")),
            )
        } finally {
            logger.detachAppender(appender)
        }

        assertNull(TenantContext.get())
        appender.list.forEach { event ->
            listOf(CHAT_ID.toString(), personal, "Marie", "Ngo").forEach { secret ->
                assertFalse(event.formattedMessage.contains(secret), event.formattedMessage)
            }
        }
    }

    @Test
    fun `AC5 - a failing link lookup is contained in unavailable`() {
        doThrow(RuntimeException("db down")).whenever(telegramService).findByChatId(any())
        doReturn(OnboardingCopy.unavailable()).whenever(conversation).unavailable()

        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.unavailable()),
            command.replyTo(message("/ajouter")),
        )
        assertNull(TenantContext.get())
    }
}
