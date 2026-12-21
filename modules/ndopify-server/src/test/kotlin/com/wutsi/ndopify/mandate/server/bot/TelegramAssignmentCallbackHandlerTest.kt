package com.wutsi.ndopify.mandate.server.bot

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentTelegramEntity
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.server.domain.AssignmentEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.AnswerChannel
import com.wutsi.ndopify.mandate.server.service.AssignmentService
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.telegram.model.TelegramCallbackQuery
import com.wutsi.ndopify.platform.telegram.model.TelegramChat
import com.wutsi.ndopify.platform.telegram.model.TelegramMessage
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.platform.tenant.jpa.TenantSessionScope
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.mockito.Mockito.never
import org.mockito.Mockito.verifyNoInteractions
import org.slf4j.LoggerFactory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TelegramAssignmentCallbackHandlerTest {
    companion object {
        private const val CHAT_ID = 123456789L
    }

    private val client = mock<TelegramClient>()
    private val telegramService = mock<AgentTelegramService>()
    private val service = mock<AssignmentService>()
    private val tenantService = mock<TenantService>()
    private val tenantSession = mock<TenantSessionScope>()
    private val kvLogger = DefaultKVLogger()
    private val handler =
        TelegramAssignmentCallbackHandler(client, telegramService, service, tenantService, tenantSession, kvLogger)

    private val link = AgentTelegramEntity(id = 9L, tenantId = 1L, agentId = 20L, chatId = CHAT_ID)
    private val tenant = TenantEntity(id = 1L, name = "Ndopify", partnerCentralUrl = "https://npc.example")
    private val accepted = AssignmentEntity(
        id = 99L, agentId = 20L, status = AssignmentStatus.ACCEPTED,
        mandate = MandateEntity(id = 10L, tenantId = 1L),
    )
    private val message = TelegramMessage(messageId = 50L, chat = TelegramChat(id = CHAT_ID), text = "Offre")

    private fun callback(data: String?, m: TelegramMessage? = message) =
        TelegramCallbackQuery(id = "cb-1", data = data, message = m)

    private val logger = LoggerFactory.getLogger(TelegramAssignmentCallbackHandler::class.java) as Logger
    private val appender = ListAppender<ILoggingEvent>()
    private var previousLevel: Level? = null

    // The handler's TELEGRAM_CALLBACK lines at that level
    private fun handled(level: Level = Level.INFO): List<String> =
        appender.list.filter { it.level == level }.map { it.formattedMessage }.filter { "TELEGRAM_CALLBACK" in it }

    @BeforeTest
    fun setUp() {
        previousLevel = logger.level
        logger.level = Level.DEBUG
        appender.start()
        logger.addAppender(appender)

        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn(accepted).whenever(service).acceptForAgent(20L, 99L, AnswerChannel.TELEGRAM)
        doReturn(accepted.copy(status = AssignmentStatus.DECLINED)).whenever(service).declineForAgent(20L, 99L, AnswerChannel.TELEGRAM)
    }

    @AfterTest
    fun tearDown() {
        // PRIV: in every case, no line of the handler holds the chat id, nor does the request's logger
        appender.list.forEach { assertFalse(it.formattedMessage.contains(CHAT_ID.toString()), it.formattedMessage) }
        assertFalse(kvLogger.toString().contains(CHAT_ID.toString()), kvLogger.toString())
        logger.detachAppender(appender)
        logger.level = previousLevel
        TenantContext.remove()
    }

    @Test
    fun `handles the accept and decline callbacks`() {
        assertTrue(handler.handles("accept:99"))
        assertTrue(handler.handles("decline:99"))
    }

    @Test
    fun `does not handle unknown or malformed data`() {
        assertFalse(handler.handles("open:99"))
        assertFalse(handler.handles("accept:abc"))
        assertFalse(handler.handles(""))
        assertFalse(handler.handles(null))
    }

    @Test
    fun `accept answers the assignment and edits it with the mandate link`() {
        handler.handle(callback("accept:99"))

        verify(service).acceptForAgent(20L, 99L, AnswerChannel.TELEGRAM)
        verify(client).answerCallbackQuery("cb-1", "Mandat accepté.")
        verify(client).editMessageText(
            CHAT_ID,
            50L,
            "Offre\n\nMandat accepté.",
            listOf(TelegramButton("Voir le mandat", url = "https://npc.example/mandates/10")),
        )
        assertEquals(listOf(">>> Assignment#99 - TELEGRAM_CALLBACK action=ACCEPT agent_id=20 outcome=ACCEPTED"), handled())
        // The service adds the assignment's fields to the same request logger: the handler only adds its own
        assertEquals("telegram_action=ACCEPT telegram_outcome=ACCEPTED", kvLogger.toString())
    }

    @Test
    fun `an accept without a Partner Central URL adds no button`() {
        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantService).findById(1L)

        handler.handle(callback("accept:99"))

        verify(client).answerCallbackQuery("cb-1", "Mandat accepté.")
        verify(client).editMessageText(CHAT_ID, 50L, "Offre\n\nMandat accepté.")
    }

    @Test
    fun `decline answers the assignment and edits the message, without a button`() {
        handler.handle(callback("decline:99"))

        verify(service).declineForAgent(20L, 99L, AnswerChannel.TELEGRAM)
        verify(client).answerCallbackQuery("cb-1", "Mandat refusé.")
        verify(client).editMessageText(CHAT_ID, 50L, "Offre\n\nMandat refusé.")
        assertEquals(listOf(">>> Assignment#99 - TELEGRAM_CALLBACK action=DECLINE agent_id=20 outcome=DECLINED"), handled())
        assertEquals("telegram_action=DECLINE telegram_outcome=DECLINED", kvLogger.toString())
    }

    @Test
    fun `an assignment that is no longer pending says so and drops the buttons`() {
        doThrow(ConflictException(Error(code = ErrorCode.ASSIGNMENT_NOT_PENDING)))
            .whenever(service).acceptForAgent(20L, 99L, AnswerChannel.TELEGRAM)

        handler.handle(callback("accept:99"))

        verify(client).answerCallbackQuery("cb-1", "Ce mandat n'est plus disponible.")
        verify(client).editMessageText(CHAT_ID, 50L, "Offre\n\nCe mandat n'est plus disponible.")
        assertEquals(
            listOf(">>> Assignment#99 - TELEGRAM_CALLBACK action=ACCEPT agent_id=20 outcome=UNAVAILABLE"),
            handled(),
        )
    }

    @Test
    fun `another agent's assignment changes nothing and reveals nothing`() {
        doThrow(ForbiddenException(Error(code = ErrorCode.ASSIGNMENT_ACCESS_DENIED)))
            .whenever(service).acceptForAgent(20L, 99L, AnswerChannel.TELEGRAM)

        handler.handle(callback("accept:99"))

        verify(client).answerCallbackQuery("cb-1", "Action impossible.")
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        assertEquals(
            listOf(
                ">>> Assignment#99 - TELEGRAM_CALLBACK action=ACCEPT agent_id=20 " +
                    "outcome=REFUSED:${ErrorCode.ASSIGNMENT_ACCESS_DENIED}",
            ),
            handled(),
        )
        assertEquals(
            "telegram_action=ACCEPT telegram_outcome=REFUSED:${ErrorCode.ASSIGNMENT_ACCESS_DENIED}",
            kvLogger.toString(),
        )
    }

    @Test
    fun `an unknown chat id changes nothing`() {
        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)

        handler.handle(callback("accept:99"))

        verify(client).answerCallbackQuery("cb-1", "Action impossible.")
        verifyNoInteractions(service)
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        assertEquals(emptyList(), handled())
        assertEquals(listOf(">>> Assignment#99 - TELEGRAM_CALLBACK_IGNORED reason=NO_LINK"), handled(Level.DEBUG))
        assertEquals("", kvLogger.toString())
    }

    @Test
    fun `a failing link lookup is contained and the tap answered`() {
        doThrow(RuntimeException("db down")).whenever(telegramService).findByChatId(CHAT_ID)

        handler.handle(callback("accept:99"))

        verify(client).answerCallbackQuery("cb-1", "Action impossible.")
        verifyNoInteractions(service)
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
    }

    @Test
    fun `malformed data is only answered`() {
        handler.handle(callback("open:99"))

        verify(client).answerCallbackQuery("cb-1", "Action impossible.")
        verifyNoInteractions(service)
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        assertEquals(emptyList(), handled())
        assertEquals(listOf(">>> TELEGRAM_CALLBACK_IGNORED reason=UNPARSEABLE"), handled(Level.DEBUG))
    }

    @Test
    fun `a callback without a message is only answered`() {
        handler.handle(callback("accept:99", m = null))

        verify(client).answerCallbackQuery("cb-1", "Action impossible.")
        verifyNoInteractions(service)
        assertEquals(listOf(">>> Assignment#99 - TELEGRAM_CALLBACK_IGNORED reason=NO_CHAT"), handled(Level.DEBUG))
    }

    @Test
    fun `a failing edit does not undo the answer`() {
        doThrow(RuntimeException("message to edit not found"))
            .whenever(client).editMessageText(any(), any(), any(), any(), any())

        handler.handle(callback("accept:99"))

        verify(service).acceptForAgent(20L, 99L, AnswerChannel.TELEGRAM)
        verify(client).answerCallbackQuery("cb-1", "Mandat accepté.")
    }

    @Test
    fun `an unexpected failure is contained and the tap still answered`() {
        doThrow(RuntimeException("boom")).whenever(service).acceptForAgent(20L, 99L, AnswerChannel.TELEGRAM)

        handler.handle(callback("accept:99"))

        verify(client).answerCallbackQuery("cb-1", "Action impossible.")
        assertEquals(listOf(">>> Assignment#99 - TELEGRAM_CALLBACK action=ACCEPT agent_id=20 outcome=FAILED"), handled())
    }

    @Test
    fun `a failed toast is contained`() {
        doThrow(RuntimeException("Telegram down")).whenever(client).answerCallbackQuery(any(), any())

        handler.handle(callback("accept:99"))

        verify(service).acceptForAgent(20L, 99L, AnswerChannel.TELEGRAM)
    }
}
