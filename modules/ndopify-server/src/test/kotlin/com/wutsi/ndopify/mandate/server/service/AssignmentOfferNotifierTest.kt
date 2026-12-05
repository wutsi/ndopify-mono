package com.wutsi.ndopify.mandate.server.service

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.server.bot.MandateOfferBotlet
import com.wutsi.ndopify.mandate.server.domain.AssignmentEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.mail.MandateOfferMailet
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.platform.telegram.TelegramException
import org.mockito.Mockito.verifyNoInteractions
import org.slf4j.LoggerFactory
import kotlin.test.Test
import kotlin.test.assertEquals

class AssignmentOfferNotifierTest {
    private val botlet = mock<MandateOfferBotlet>()
    private val mailet = mock<MandateOfferMailet>()
    private val telegramService = mock<AgentTelegramService>()
    private val kvLogger = DefaultKVLogger()
    private val notifier = AssignmentOfferNotifier(botlet, mailet, telegramService, AssignmentLog(kvLogger))

    private val assignment = AssignmentEntity(
        id = 99L,
        mandate = MandateEntity(id = 10L),
        agentId = 20L,
        status = AssignmentStatus.PENDING,
    )
    private val agent = AgentEntity(id = 20L, party = PartyEntity(firstName = "Kim", lastName = "Possible"))

    @Test
    fun `an unlinked agent is e-mailed, Telegram is not called`() {
        doReturn(null).whenever(telegramService).chatId(20L)

        val lines = captureLog { notifier.send(assignment, agent) }

        verify(mailet).send(assignment, agent)
        verifyNoInteractions(botlet)
        assertEquals(listOf(">>> Mandate#10 Assignment#99 - OFFER_SENT agent_id=20 channel=email"), lines)
        assertEquals("agent_id=20 channel=email", kvLogger.toString()) // no assignment_id: the listener has it
    }

    @Test
    fun `a linked agent is messaged, not e-mailed`() {
        doReturn(1000L).whenever(telegramService).chatId(20L)

        val lines = captureLog { notifier.send(assignment, agent) }

        verify(botlet).send(assignment, agent, 1000L)
        verifyNoInteractions(mailet)
        assertEquals(listOf(">>> Mandate#10 Assignment#99 - OFFER_SENT agent_id=20 channel=telegram"), lines)
        assertEquals("agent_id=20 channel=telegram", kvLogger.toString())
    }

    @Test
    fun `a failed Telegram send falls back to the e-mail`() {
        doReturn(1000L).whenever(telegramService).chatId(20L)
        doThrow(TelegramException("Forbidden: bot was blocked by the user"))
            .whenever(botlet).send(assignment, agent, 1000L)

        val lines = captureLog { notifier.send(assignment, agent) }

        verify(mailet).send(assignment, agent)
        assertEquals(listOf(">>> Mandate#10 Assignment#99 - OFFER_SENT agent_id=20 channel=email_fallback"), lines)
        assertEquals("agent_id=20 channel=email_fallback", kvLogger.toString())
    }

    @Test
    fun `a failed Telegram send keeps its WARN`() {
        doReturn(1000L).whenever(telegramService).chatId(20L)
        doThrow(TelegramException("Forbidden: bot was blocked by the user"))
            .whenever(botlet).send(assignment, agent, 1000L)
        val logger = LoggerFactory.getLogger(AssignmentOfferNotifier::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            notifier.send(assignment, agent)
        } finally {
            logger.detachAppender(appender)
        }

        assertEquals(
            listOf("Telegram offer failed for Assignment#99, falling back to e-mail"),
            appender.list.map { it.formattedMessage },
        )
    }

    private fun captureLog(block: () -> Unit): List<String> {
        val logger = LoggerFactory.getLogger(AssignmentLog::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            block()
        } finally {
            logger.detachAppender(appender)
        }
        return appender.list.map { it.formattedMessage }
    }
}
