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
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.onboarding.server.conversation.ChatButton
import com.wutsi.ndopify.onboarding.server.conversation.ChatCapabilities
import com.wutsi.ndopify.onboarding.server.conversation.ChatMessage
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingAmenity
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.service.MandateListService
import com.wutsi.ndopify.onboarding.server.service.OnboardingConversationService
import com.wutsi.ndopify.onboarding.server.service.PhotoUploadService
import com.wutsi.ndopify.onboarding.server.service.PositionCaptureService
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.platform.logger.KVLogger
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.model.TelegramCallbackQuery
import com.wutsi.ndopify.platform.telegram.model.TelegramChat
import com.wutsi.ndopify.platform.telegram.model.TelegramMessage
import com.wutsi.ndopify.platform.telegram.model.TelegramMessageEntity
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.platform.tenant.jpa.TenantSessionScope
import org.mockito.Mockito.inOrder
import org.mockito.Mockito.times
import org.mockito.Mockito.verifyNoInteractions
import org.slf4j.LoggerFactory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OnboardingTelegramCallbackHandlerTest {
    companion object {
        private const val CHAT_ID = 123456789L
        private const val AGENT_ID = 20L
        private const val TENANT_ID = 1L
        private const val MESSAGE_ID = 50L
    }

    private val conversation = mock<OnboardingConversationService>()
    private val positionService = mock<PositionCaptureService>()
    private val photoUploadService = mock<PhotoUploadService>()
    private val mandateListService = mock<MandateListService>()
    private val telegramService = mock<AgentTelegramService>()
    private val tenantSession = mock<TenantSessionScope>()
    private val client = mock<TelegramClient>()
    private val kvLogger = DefaultKVLogger()
    private val handler = OnboardingTelegramCallbackHandler(
        conversation,
        positionService,
        photoUploadService,
        mandateListService,
        telegramService,
        tenantSession,
        client,
        kvLogger,
    )

    private val link = AgentTelegramEntity(id = 9L, tenantId = TENANT_ID, agentId = AGENT_ID, chatId = CHAT_ID)
    private val message = TelegramMessage(
        messageId = MESSAGE_ID,
        chat = TelegramChat(id = CHAT_ID, type = "private"),
        text = "Question",
    )

    private fun callback(data: String?, m: TelegramMessage? = message) =
        TelegramCallbackQuery(id = "cb-1", data = data, message = m)

    private val logger = LoggerFactory.getLogger(OnboardingTelegramCallbackHandler::class.java) as Logger
    private val appender = ListAppender<ILoggingEvent>()
    private var previousLevel: Level? = null

    @BeforeTest
    fun setUp() {
        previousLevel = logger.level
        logger.level = Level.DEBUG
        appender.start()
        logger.addAppender(appender)
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
    }

    @AfterTest
    fun tearDown() {
        // PRIV: no line nor KV field holds the chat id, the message text or owner data
        appender.list.forEach { event ->
            listOf(CHAT_ID.toString(), "Question", "Marie", "marie.ngo@example.test", "+237690000042")
                .forEach { secret -> assertFalse(event.formattedMessage.contains(secret), event.formattedMessage) }
        }
        assertFalse(kvLogger.toString().contains(CHAT_ID.toString()), kvLogger.toString())
        logger.detachAppender(appender)
        logger.level = previousLevel
        TenantContext.remove()
    }

    @Test
    fun `AC9 - handles only onb callbacks`() {
        assertTrue(handler.handles("onb:confirm"))
        assertTrue(handler.handles("onb:type:HOUSE"))
        assertFalse(handler.handles("accept:99"))
        assertFalse(handler.handles("onb"))
        assertFalse(handler.handles(""))
        assertFalse(handler.handles(null))
    }

    @Test
    fun `AC9 - the tapped keyboard is removed and the reply messages are sent in order`() {
        val reply = OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL)
        doAnswer {
            assertEquals(TENANT_ID, TenantContext.get())
            reply
        }.whenever(conversation).onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL))

        handler.handle(callback("onb:${OnboardingActions.category(PropertyCategory.RESIDENTIAL)}"))

        verify(tenantSession).reopen()
        verify(conversation).onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL))
        val expected = TelegramOnboardingMapping.toReply(reply)
        val outgoing = expected.messages.single()
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "Question", emptyList(), emptyList())
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        outgoing.buttons.forEach { button ->
            assertTrue(button.callbackData == null || button.callbackData!!.startsWith("onb:"))
        }
        val order = inOrder(client)
        order.verify(client).answerCallbackQuery("cb-1", "")
        order.verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "Question", emptyList(), emptyList())
        order.verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        verify(client, times(1)).answerCallbackQuery(any(), any())
        assertEquals("telegram_action=${OnboardingActions.category(PropertyCategory.RESIDENTIAL)} telegram_outcome=OK", kvLogger.toString())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC9 - a callback message without text edits it with an empty text`() {
        val reply = OnboardingCopy.confirmFailed()
        doReturn(reply).whenever(conversation).onAction(AGENT_ID, OnboardingActions.START)

        handler.handle(callback("onb:${OnboardingActions.START}", message.copy(text = null)))

        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "", emptyList(), emptyList())
        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
    }

    @Test
    fun `AC8 - a confirm exception replies with confirm-failed without escaping`() {
        val personal = "Marie Ngo marie.ngo@example.test"
        doThrow(RuntimeException("boom $personal")).whenever(conversation)
            .onAction(AGENT_ID, OnboardingActions.CONFIRM)
        doReturn(OnboardingCopy.confirmFailed()).whenever(conversation).confirmFailed()

        handler.handle(callback("onb:${OnboardingActions.CONFIRM}", message.copy(text = "Question")))

        verify(conversation).confirmFailed()
        verify(conversation, never()).unavailable()
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "Question", emptyList(), emptyList())
        val outgoing = TelegramOnboardingMapping.toReply(OnboardingCopy.confirmFailed()).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        assertEquals("telegram_action=${OnboardingActions.CONFIRM} telegram_outcome=CONFIRM_FAILED", kvLogger.toString())
        assertNull(TenantContext.get())
        appender.list.forEach { assertFalse(it.formattedMessage.contains(personal), it.formattedMessage) }
    }

    @Test
    fun `AC10 - a forged callback changes nothing and answers once`() {
        handler.handle(callback("onb:"))
        handler.handle(callback("accept:99"))

        verifyNoInteractions(conversation)
        verifyNoInteractions(tenantSession)
        verify(client, times(2)).answerCallbackQuery("cb-1", "Action impossible.")
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        verify(client, never()).sendMessage(any(), any(), any(), any())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC10 - an unlinked chat tap changes nothing and answers once`() {
        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)

        handler.handle(callback("onb:${OnboardingActions.CONFIRM}"))

        verifyNoInteractions(conversation)
        verifyNoInteractions(tenantSession)
        verify(client, times(1)).answerCallbackQuery("cb-1", "Action impossible.")
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        verify(client, never()).sendMessage(any(), any(), any(), any())
        assertEquals("telegram_action=${OnboardingActions.CONFIRM} telegram_outcome=IGNORED:NO_LINK", kvLogger.toString())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC10 - a group chat tap changes nothing and answers once`() {
        val groupMessage = message.copy(chat = TelegramChat(id = CHAT_ID, type = "group"))

        handler.handle(callback("onb:${OnboardingActions.CONFIRM}", groupMessage))

        verifyNoInteractions(conversation)
        verifyNoInteractions(tenantSession)
        verify(client, times(1)).answerCallbackQuery("cb-1", "Action impossible.")
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        verify(client, never()).sendMessage(any(), any(), any(), any())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC10 - a callback without a message changes nothing and answers once`() {
        handler.handle(callback("onb:${OnboardingActions.CONFIRM}", m = null))

        verifyNoInteractions(conversation)
        verify(client, times(1)).answerCallbackQuery("cb-1", "Action impossible.")
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        verify(client, never()).sendMessage(any(), any(), any(), any())
    }

    @Test
    fun `AC10 - an exception in a non-confirm action returns unavailable`() {
        doThrow(RuntimeException("boom")).whenever(conversation).onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL))
        doReturn(OnboardingCopy.unavailable()).whenever(conversation).unavailable()

        handler.handle(callback("onb:${OnboardingActions.category(PropertyCategory.RESIDENTIAL)}"))

        verify(conversation).unavailable()
        verify(conversation, never()).confirmFailed()
        verify(client, times(1)).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "Question", emptyList(), emptyList())
        val outgoing = TelegramOnboardingMapping.toReply(OnboardingCopy.unavailable()).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        assertEquals("telegram_action=${OnboardingActions.category(PropertyCategory.RESIDENTIAL)} telegram_outcome=UNAVAILABLE", kvLogger.toString())
        assertNull(TenantContext.get())
    }

    @Test
    fun `a null action reply is ignored without editing or sending`() {
        doReturn(null).whenever(conversation).onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL))

        handler.handle(callback("onb:${OnboardingActions.category(PropertyCategory.RESIDENTIAL)}"))

        verify(client, times(1)).answerCallbackQuery("cb-1", "Action impossible.")
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        verify(client, never()).sendMessage(any(), any(), any(), any())
        assertNull(TenantContext.get())
    }

    @Test
    fun `a failing keyboard edit does not block sending the reply`() {
        val reply = OnboardingCopy.confirmFailed()
        doReturn(reply).whenever(conversation).onAction(AGENT_ID, OnboardingActions.START)
        doThrow(RuntimeException("message to edit not found"))
            .whenever(client).editMessageText(any(), any(), any(), any(), any())

        handler.handle(callback("onb:${OnboardingActions.START}"))

        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        verify(client, times(1)).answerCallbackQuery("cb-1", "")
    }

    @Test
    fun `an unexpected failure is contained and the callback answered once with the failure toast`() {
        doThrow(RuntimeException("db down")).whenever(telegramService).findByChatId(CHAT_ID)

        handler.handle(callback("onb:${OnboardingActions.CONFIRM}"))

        verifyNoInteractions(conversation)
        verify(client, times(1)).answerCallbackQuery("cb-1", "Action impossible.")
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        verify(client, never()).sendMessage(any(), any(), any(), any())
        assertNull(TenantContext.get())
    }

    @Test
    fun `a failing answer callback is contained`() {
        val reply = OnboardingCopy.confirmFailed()
        doReturn(reply).whenever(conversation).onAction(AGENT_ID, OnboardingActions.START)
        doThrow(RuntimeException("Telegram down")).whenever(client).answerCallbackQuery(any(), any())

        handler.handle(callback("onb:${OnboardingActions.START}"))

        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
    }

    @Test
    fun `a failing KV logger does not escape and still clears the tenant`() {
        val failingLogger = mock<KVLogger>()
        doThrow(RuntimeException("kv down")).whenever(failingLogger)
            .add("telegram_action", OnboardingActions.category(PropertyCategory.RESIDENTIAL))
        val failingHandler = OnboardingTelegramCallbackHandler(
            conversation,
            positionService,
            photoUploadService,
            mandateListService,
            telegramService,
            tenantSession,
            client,
            failingLogger,
        )
        val reply = OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL)
        doReturn(reply).whenever(conversation).onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL))

        failingHandler.handle(callback("onb:${OnboardingActions.category(PropertyCategory.RESIDENTIAL)}"))

        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        assertNull(TenantContext.get())
    }

    @Test
    fun `a failing KV logger still answers the callback once with the failure toast`() {
        val failingLogger = mock<KVLogger>()
        doThrow(RuntimeException("kv down")).whenever(failingLogger).add("telegram_action", "UNKNOWN")
        val failingHandler = OnboardingTelegramCallbackHandler(
            conversation,
            positionService,
            photoUploadService,
            mandateListService,
            telegramService,
            tenantSession,
            client,
            failingLogger,
        )

        failingHandler.handle(callback("onb:"))

        verify(client, times(1)).answerCallbackQuery("cb-1", "Action impossible.")
        verifyNoInteractions(conversation)
        assertNull(TenantContext.get())
    }

    @Test
    fun `a start action runs without an existing draft`() {
        val reply = OnboardingCopy.entry(48)
        doReturn(reply).whenever(conversation).onAction(AGENT_ID, OnboardingActions.START)

        handler.handle(callback("onb:${OnboardingActions.START}"))

        val outgoing = TelegramOnboardingMapping.toReply(reply).messages
        outgoing.forEach { verify(client).sendMessage(CHAT_ID, it.text, it.buttons, it.entities) }
        verify(conversation).onAction(AGENT_ID, OnboardingActions.START)
    }

    @Test
    fun `AC2 - onb resume and onb restart call the conversation and remove the tapped keyboard`() {
        val resumed = OnboardingCopy.roomsPrompt()
        val restarted = ChatReply.of(
            ChatMessage(OnboardingCopy.draftDiscarded()),
            OnboardingCopy.transactionPrompt().messages.single(),
        )
        doReturn(resumed).whenever(conversation).onAction(AGENT_ID, OnboardingActions.RESUME)
        doReturn(restarted).whenever(conversation).onAction(AGENT_ID, OnboardingActions.RESTART)

        handler.handle(callback("onb:${OnboardingActions.RESUME}"))
        handler.handle(callback("onb:${OnboardingActions.RESTART}"))

        verify(conversation).onAction(AGENT_ID, OnboardingActions.RESUME)
        verify(conversation).onAction(AGENT_ID, OnboardingActions.RESTART)
        verify(tenantSession, times(2)).reopen()
        verify(client, times(2)).answerCallbackQuery("cb-1", "")
        verify(client, times(2)).editMessageText(CHAT_ID, MESSAGE_ID, "Question", emptyList(), emptyList())
        TelegramOnboardingMapping.toReply(resumed).messages.forEach {
            verify(client).sendMessage(CHAT_ID, it.text, it.buttons, it.entities)
        }
        TelegramOnboardingMapping.toReply(restarted).messages.forEach {
            verify(client).sendMessage(CHAT_ID, it.text, it.buttons, it.entities)
        }
        verify(client, times(3)).sendMessage(any(), any(), any(), any())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC3 - onb cancel cancels the draft and sends the cancelled reply`() {
        val cancelled = ChatReply.one(
            ChatMessage(
                OnboardingCopy.cancelled("Location · Appartement · Yaoundé — Bastos"),
                listOf(ChatButton(OnboardingCopy.AJOUTER_UN_BIEN, action = OnboardingActions.START)),
            ),
        )
        doReturn(cancelled).whenever(conversation).onAction(AGENT_ID, OnboardingActions.CANCEL)

        handler.handle(callback("onb:${OnboardingActions.CANCEL}"))

        verify(conversation).onAction(AGENT_ID, OnboardingActions.CANCEL)
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "Question", emptyList(), emptyList())
        val outgoing = TelegramOnboardingMapping.toReply(cancelled).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        assertEquals("telegram_action=${OnboardingActions.CANCEL} telegram_outcome=OK", kvLogger.toString())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC6 - resume, restart and cancel callbacks from another chat, group or no draft change nothing`() {
        for (action in listOf(
            OnboardingActions.RESUME,
            OnboardingActions.RESTART,
            OnboardingActions.CANCEL,
            "forged:action",
        )) {
            doReturn(null).whenever(conversation).onAction(AGENT_ID, action)

            handler.handle(callback("onb:$action"))
        }
        verify(conversation, never()).onAction(AGENT_ID, OnboardingActions.START)
        verify(client, times(4)).answerCallbackQuery("cb-1", "Action impossible.")
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        verify(client, never()).sendMessage(any(), any(), any(), any())
        assertNull(TenantContext.get())

        handler.handle(
            callback(
                "onb:${OnboardingActions.RESUME}",
                message.copy(chat = TelegramChat(id = CHAT_ID, type = "group")),
            ),
        )
        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)
        handler.handle(callback("onb:${OnboardingActions.CANCEL}"))
        verify(tenantSession, times(4)).reopen()
        verify(client, times(6)).answerCallbackQuery("cb-1", "Action impossible.")
        verify(client, never()).sendMessage(any(), any(), any(), any())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC4 - a callback on an expired draft sends the expired reply and creates nothing`() {
        val expired = ChatReply.one(
            ChatMessage(
                OnboardingCopy.expired(),
                listOf(ChatButton(OnboardingCopy.AJOUTER_UN_BIEN, action = OnboardingActions.START)),
            ),
        )
        doReturn(expired).whenever(conversation).onAction(AGENT_ID, OnboardingActions.RESUME)

        handler.handle(callback("onb:${OnboardingActions.RESUME}"))

        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "Question", emptyList(), emptyList())
        val outgoing = TelegramOnboardingMapping.toReply(expired).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        assertEquals("onb:start", outgoing.buttons.single().callbackData)
        assertEquals("telegram_action=${OnboardingActions.RESUME} telegram_outcome=OK", kvLogger.toString())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC4 - an exception in a draft action replies unavailable, answers once and clears TenantContext`() {
        doThrow(RuntimeException("boom")).whenever(conversation).onAction(AGENT_ID, OnboardingActions.CANCEL)
        doReturn(OnboardingCopy.unavailable()).whenever(conversation).unavailable()

        handler.handle(callback("onb:${OnboardingActions.CANCEL}"))

        verify(conversation).unavailable()
        verify(conversation, never()).confirmFailed()
        verify(client, times(1)).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "Question", emptyList(), emptyList())
        val outgoing = TelegramOnboardingMapping.toReply(OnboardingCopy.unavailable()).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        assertEquals("telegram_action=${OnboardingActions.CANCEL} telegram_outcome=UNAVAILABLE", kvLogger.toString())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC4 - onb position-listing selects the listing, answers the callback and sends the pin request`() {
        val reply = ChatReply.one(ChatMessage("Envoyer la position du bien\n\nAppartement, Bastos · mandat n° 203"))
        doAnswer {
            assertEquals(TENANT_ID, TenantContext.get())
            assertEquals(AGENT_ID, it.getArgument<Long>(0))
            assertEquals(OnboardingActions.positionListing(10L), it.getArgument<String>(1))
            assertEquals(TELEGRAM_CAPABILITIES, it.getArgument<ChatCapabilities>(2))
            reply
        }.whenever(positionService).onAction(AGENT_ID, OnboardingActions.positionListing(10L), TELEGRAM_CAPABILITIES)

        handler.handle(callback("onb:${OnboardingActions.positionListing(10L)}"))

        verify(tenantSession).reopen()
        verify(positionService).onAction(AGENT_ID, OnboardingActions.positionListing(10L), TELEGRAM_CAPABILITIES)
        verifyNoInteractions(conversation)
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "Question", emptyList(), emptyList())
        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        assertEquals("telegram_action=${OnboardingActions.positionListing(10L)} telegram_outcome=OK", kvLogger.toString())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC8 - onb position-cancel cancels the selection and sends the cancelled copy`() {
        val reply = ChatReply.one(
            ChatMessage(
                OnboardingCopy.POSITION_CANCELLED,
                listOf(ChatButton(OnboardingCopy.CAPTURER_POSITION, action = OnboardingActions.POSITION)),
            ),
        )
        doReturn(reply).whenever(positionService)
            .onAction(AGENT_ID, OnboardingActions.POSITION_CANCEL, TELEGRAM_CAPABILITIES)

        handler.handle(callback("onb:${OnboardingActions.POSITION_CANCEL}"))

        verify(positionService).onAction(AGENT_ID, OnboardingActions.POSITION_CANCEL, TELEGRAM_CAPABILITIES)
        verifyNoInteractions(conversation)
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "Question", emptyList(), emptyList())
        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        assertEquals("telegram_action=${OnboardingActions.POSITION_CANCEL} telegram_outcome=OK", kvLogger.toString())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC4 - a forged or foreign listing action changes nothing and sends nothing`() {
        doReturn(null).whenever(positionService)
            .onAction(AGENT_ID, OnboardingActions.positionListing(999L), TELEGRAM_CAPABILITIES)
        doReturn(null).whenever(positionService)
            .onAction(AGENT_ID, "position-listing:not-a-number", TELEGRAM_CAPABILITIES)

        handler.handle(callback("onb:${OnboardingActions.positionListing(999L)}"))
        handler.handle(callback("onb:position-listing:not-a-number"))

        verify(positionService).onAction(AGENT_ID, OnboardingActions.positionListing(999L), TELEGRAM_CAPABILITIES)
        verify(positionService).onAction(AGENT_ID, "position-listing:not-a-number", TELEGRAM_CAPABILITIES)
        verifyNoInteractions(conversation)
        verify(client, times(2)).answerCallbackQuery("cb-1", "Action impossible.")
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        verify(client, never()).sendMessage(any(), any(), any(), any())
        assertTrue(kvLogger.toString().contains("IGNORED:NO_ACTION"), kvLogger.toString())
        assertFalse(kvLogger.toString().contains("OK"), kvLogger.toString())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC9 - onb position starts the chooser with Telegram capabilities`() {
        val reply = ChatReply.one(ChatMessage(OnboardingCopy.positionChooserMessage()))
        doReturn(reply).whenever(positionService)
            .onAction(AGENT_ID, OnboardingActions.POSITION, TELEGRAM_CAPABILITIES)

        handler.handle(callback("onb:${OnboardingActions.POSITION}"))

        verify(positionService).onAction(AGENT_ID, OnboardingActions.POSITION, TELEGRAM_CAPABILITIES)
        verifyNoInteractions(conversation)
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "Question", emptyList(), emptyList())
        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        assertEquals("telegram_action=${OnboardingActions.POSITION} telegram_outcome=OK", kvLogger.toString())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC12 - an exception in a position action answers once, logs no coordinates or chat id and clears TenantContext`() {
        doThrow(RuntimeException("boom 3.8925 11.5114 $CHAT_ID Étienne"))
            .whenever(positionService)
            .onAction(AGENT_ID, OnboardingActions.positionListing(10L), TELEGRAM_CAPABILITIES)
        doReturn(OnboardingCopy.unavailable()).whenever(conversation).unavailable()

        handler.handle(callback("onb:${OnboardingActions.positionListing(10L)}"))

        verify(positionService).onAction(AGENT_ID, OnboardingActions.positionListing(10L), TELEGRAM_CAPABILITIES)
        verify(conversation).unavailable()
        verify(conversation, never()).onAction(any(), any())
        verify(client, times(1)).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "Question", emptyList(), emptyList())
        val outgoing = TelegramOnboardingMapping.toReply(OnboardingCopy.unavailable()).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        assertEquals("telegram_action=${OnboardingActions.positionListing(10L)} telegram_outcome=UNAVAILABLE", kvLogger.toString())
        assertNull(TenantContext.get())
        appender.list.forEach { event ->
            listOf("3.8925", "11.5114", CHAT_ID.toString(), "Étienne").forEach { secret ->
                assertFalse(event.formattedMessage.contains(secret), event.formattedMessage)
            }
        }
    }

    @Test
    fun `AC1 - onb photo-upload starts the chooser`() {
        val reply = OnboardingCopy.photoUploadChooser(
            listOf(ChatButton("Bien", action = OnboardingActions.photoUploadListing(10L))),
        )
        doReturn(reply).whenever(photoUploadService).onAction(AGENT_ID, OnboardingActions.PHOTO_UPLOAD)

        handler.handle(callback("onb:${OnboardingActions.PHOTO_UPLOAD}"))

        verify(photoUploadService).onAction(AGENT_ID, OnboardingActions.PHOTO_UPLOAD)
        verifyNoInteractions(conversation, positionService)
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "Question", emptyList(), emptyList())
        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        assertEquals("telegram_action=${OnboardingActions.PHOTO_UPLOAD} telegram_outcome=OK", kvLogger.toString())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC4 - onb photo-upload-listing selects the listing, answers the callback and sends the photo request`() {
        val reply = OnboardingCopy.photoUploadPrompt("Appartement, Bastos · mandat n° 203", 2)
        doAnswer {
            assertEquals(TENANT_ID, TenantContext.get())
            assertEquals(AGENT_ID, it.getArgument<Long>(0))
            assertEquals(OnboardingActions.photoUploadListing(10L), it.getArgument<String>(1))
            reply
        }.whenever(photoUploadService).onAction(AGENT_ID, OnboardingActions.photoUploadListing(10L))

        handler.handle(callback("onb:${OnboardingActions.photoUploadListing(10L)}"))

        verify(tenantSession).reopen()
        verify(photoUploadService).onAction(AGENT_ID, OnboardingActions.photoUploadListing(10L))
        verifyNoInteractions(conversation, positionService)
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "Question", emptyList(), emptyList())
        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        assertEquals(
            "telegram_action=${OnboardingActions.photoUploadListing(10L)} telegram_outcome=OK",
            kvLogger.toString(),
        )
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC8 - onb photo-upload-cancel cancels the selection and sends the cancelled copy`() {
        val reply = OnboardingCopy.photoUploadCancelled()
        doReturn(reply).whenever(photoUploadService).onAction(AGENT_ID, OnboardingActions.PHOTO_UPLOAD_CANCEL)

        handler.handle(callback("onb:${OnboardingActions.PHOTO_UPLOAD_CANCEL}"))

        verify(photoUploadService).onAction(AGENT_ID, OnboardingActions.PHOTO_UPLOAD_CANCEL)
        verifyNoInteractions(conversation, positionService)
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "Question", emptyList(), emptyList())
        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        assertEquals(
            "telegram_action=${OnboardingActions.PHOTO_UPLOAD_CANCEL} telegram_outcome=OK",
            kvLogger.toString(),
        )
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC4 - a forged or foreign photo listing action changes nothing and sends nothing`() {
        doReturn(null).whenever(photoUploadService).onAction(AGENT_ID, OnboardingActions.photoUploadListing(999L))
        doReturn(null).whenever(photoUploadService).onAction(AGENT_ID, "photo-upload-listing:not-a-number")

        handler.handle(callback("onb:${OnboardingActions.photoUploadListing(999L)}"))
        handler.handle(callback("onb:photo-upload-listing:not-a-number"))

        verify(photoUploadService).onAction(AGENT_ID, OnboardingActions.photoUploadListing(999L))
        verify(photoUploadService).onAction(AGENT_ID, "photo-upload-listing:not-a-number")
        verifyNoInteractions(conversation, positionService)
        verify(client, times(2)).answerCallbackQuery("cb-1", "Action impossible.")
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        verify(client, never()).sendMessage(any(), any(), any(), any())
        assertTrue(kvLogger.toString().contains("IGNORED:NO_ACTION"), kvLogger.toString())
        assertFalse(kvLogger.toString().contains("OK"), kvLogger.toString())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC10 - an exception in a photo action answers once, logs no path or chat id and clears TenantContext`() {
        doThrow(RuntimeException("boom listings/101/images/secret.png $CHAT_ID Étienne"))
            .whenever(photoUploadService).onAction(AGENT_ID, OnboardingActions.photoUploadListing(10L))
        doReturn(OnboardingCopy.unavailable()).whenever(conversation).unavailable()

        handler.handle(callback("onb:${OnboardingActions.photoUploadListing(10L)}"))

        verify(photoUploadService).onAction(AGENT_ID, OnboardingActions.photoUploadListing(10L))
        verify(conversation).unavailable()
        verify(conversation, never()).onAction(any(), any())
        verify(client, times(1)).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "Question", emptyList(), emptyList())
        val outgoing = TelegramOnboardingMapping.toReply(OnboardingCopy.unavailable()).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        assertEquals(
            "telegram_action=${OnboardingActions.photoUploadListing(10L)} telegram_outcome=UNAVAILABLE",
            kvLogger.toString(),
        )
        assertNull(TenantContext.get())
        appender.list.forEach { event ->
            listOf("listings/101/images/secret.png", CHAT_ID.toString(), "Étienne").forEach { secret ->
                assertFalse(event.formattedMessage.contains(secret), event.formattedMessage)
            }
        }
    }

    @Test
    fun `AC2 - an answered choice tap appends the Réponse label to the tapped message and keeps its bold entity`() {
        val question = "Étape 1 sur 8 · Transaction\nLocation ou vente ?"
        val start = question.length - "Location ou vente ?".length
        val entity = TelegramMessageEntity("bold", start, "Location ou vente ?".length)
        val tapped = TelegramMessage(
            messageId = MESSAGE_ID,
            chat = TelegramChat(id = CHAT_ID, type = "private"),
            text = question,
            entities = listOf(entity),
        )
        val reply = OnboardingCopy.answering(OnboardingCopy.categoryPrompt(), "Location")
        doReturn(reply).whenever(conversation).onAction(AGENT_ID, OnboardingActions.transaction(ListingType.RENTAL))

        handler.handle(callback("onb:${OnboardingActions.transaction(ListingType.RENTAL)}", tapped))

        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "$question\nRéponse : Location", emptyList(), listOf(entity))
        verify(client).answerCallbackQuery("cb-1", "")
        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC3 - a utility or navigation tap removes the keyboard without appending an answer line`() {
        val question = "Étape 1 sur 8 · Transaction\nLocation ou vente ?"
        val entity = TelegramMessageEntity("bold", question.length - "Location ou vente ?".length, "Location ou vente ?".length)
        val tapped = TelegramMessage(
            messageId = MESSAGE_ID,
            chat = TelegramChat(id = CHAT_ID, type = "private"),
            text = question,
            entities = listOf(entity),
        )
        val reply = OnboardingCopy.editPickerPrompt(amenities = true)
        doReturn(reply).whenever(conversation).onAction(AGENT_ID, OnboardingActions.MODIFY)

        handler.handle(callback("onb:${OnboardingActions.MODIFY}", tapped))

        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, question, emptyList(), listOf(entity))
        assertFalse(kvLogger.toString().contains("Réponse :"))
        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
    }

    @Test
    fun `AC2 - a toggle edits the tapped message in place and sends nothing else`() {
        val question = "Étape 4 sur 8 · Équipements (optionnel)\nQuel accès à l'eau ? (plusieurs choix possibles)"
        val ask = "Quel accès à l'eau ? (plusieurs choix possibles)"
        val entity = TelegramMessageEntity("bold", question.length - ask.length, ask.length)
        val tapped = TelegramMessage(
            messageId = MESSAGE_ID,
            chat = TelegramChat(id = CHAT_ID, type = "private"),
            text = question,
            entities = listOf(entity),
        )
        val reply = ChatReply(
            messages = OnboardingCopy.amenitiesPrompt(
                OnboardingAmenity.Group.WATER,
                OnboardingDraftEntity(waterMeter = true),
            ).messages,
            inPlace = true,
        )
        val action = OnboardingActions.amenity(OnboardingAmenity.WATER_METER)
        doReturn(reply).whenever(conversation).onAction(AGENT_ID, action)

        handler.handle(callback("onb:$action", tapped))

        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        verify(client, never()).sendMessage(any(), any(), any(), any())
        verify(client, times(1)).editMessageText(any(), any(), any(), any(), any())
        val order = inOrder(client)
        order.verify(client).answerCallbackQuery("cb-1", "")
        order.verify(client).editMessageText(CHAT_ID, MESSAGE_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        assertEquals("telegram_action=$action telegram_outcome=OK", kvLogger.toString())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC2 - a failing in-place edit is only logged and keeps the OK outcome`() {
        val reply = ChatReply(
            messages = OnboardingCopy.amenitiesPrompt(
                OnboardingAmenity.Group.WATER,
                OnboardingDraftEntity(waterMeter = true),
            ).messages,
            inPlace = true,
        )
        val action = OnboardingActions.amenity(OnboardingAmenity.WATER_METER)
        doReturn(reply).whenever(conversation).onAction(AGENT_ID, action)
        doThrow(RuntimeException("message to edit not found"))
            .whenever(client).editMessageText(any(), any(), any(), any(), any())

        handler.handle(callback("onb:$action"))

        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
        verify(client, times(1)).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        verify(client, never()).sendMessage(any(), any(), any(), any())
        assertEquals("telegram_action=$action telegram_outcome=OK", kvLogger.toString())
        assertTrue(appender.list.any { it.level == Level.WARN })
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC4 - a stale reply without an answer line edits only the keyboard and keeps the bold entity`() {
        val question = "Étape 1 sur 8 · Transaction\nLocation ou vente ?"
        val entity = TelegramMessageEntity("bold", question.length - "Location ou vente ?".length, "Location ou vente ?".length)
        val tapped = TelegramMessage(
            messageId = MESSAGE_ID,
            chat = TelegramChat(id = CHAT_ID, type = "private"),
            text = question,
            entities = listOf(entity),
        )
        doReturn(OnboardingCopy.transactionPrompt()).whenever(conversation).onAction(AGENT_ID, "unknown")

        handler.handle(callback("onb:unknown", tapped))

        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, question, emptyList(), listOf(entity))
        val outgoing = TelegramOnboardingMapping.toReply(OnboardingCopy.transactionPrompt()).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
    }

    @Test
    fun `AC4 - a mandate page action routes to the list service and edits the tapped message in place`() {
        val reply = OnboardingCopy.mandatesList(
            12,
            2,
            3,
            listOf(
                ChatButton("📋 n° 195 · 225K · Josiane · Biyem-Assi", url = "https://npc.example/mandates/195"),
                ChatButton(OnboardingCopy.MANDATES_PREVIOUS, action = OnboardingActions.mandatesPage(1)),
                ChatButton(OnboardingCopy.MANDATES_NEXT, action = OnboardingActions.mandatesPage(3)),
            ),
        ).copy(inPlace = true)
        doAnswer {
            assertEquals(TENANT_ID, TenantContext.get())
            assertEquals(AGENT_ID, it.getArgument<Long>(0))
            assertEquals(OnboardingActions.mandatesPage(2), it.getArgument<String>(1))
            reply
        }.whenever(mandateListService).onAction(AGENT_ID, OnboardingActions.mandatesPage(2))

        handler.handle(callback("onb:${OnboardingActions.mandatesPage(2)}"))

        verify(tenantSession).reopen()
        verify(mandateListService).onAction(AGENT_ID, OnboardingActions.mandatesPage(2))
        verifyNoInteractions(conversation, positionService, photoUploadService)
        verify(client).answerCallbackQuery("cb-1", "")
        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        verify(client, never()).sendMessage(any(), any(), any(), any())
        assertEquals(
            "telegram_action=${OnboardingActions.mandatesPage(2)} telegram_outcome=OK",
            kvLogger.toString(),
        )
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC4 - a malformed or ignored mandate action is answered once and changes nothing`() {
        for (action in listOf("mandates:abc", OnboardingActions.mandatesPage(0))) {
            doReturn(null).whenever(mandateListService).onAction(AGENT_ID, action)
            handler.handle(callback("onb:$action"))
        }

        verify(mandateListService).onAction(AGENT_ID, "mandates:abc")
        verify(mandateListService).onAction(AGENT_ID, OnboardingActions.mandatesPage(0))
        verifyNoInteractions(conversation, positionService, photoUploadService)
        verify(client, times(2)).answerCallbackQuery("cb-1", "Action impossible.")
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        verify(client, never()).sendMessage(any(), any(), any(), any())
        assertTrue(kvLogger.toString().contains("IGNORED:NO_ACTION"), kvLogger.toString())
        assertFalse(kvLogger.toString().contains("OK"), kvLogger.toString())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC4 - a failing mandate action replies unavailable on the normal path`() {
        doThrow(RuntimeException("boom mandates:2 $CHAT_ID")).whenever(mandateListService)
            .onAction(AGENT_ID, OnboardingActions.mandatesPage(2))
        doReturn(OnboardingCopy.unavailable()).whenever(conversation).unavailable()

        handler.handle(callback("onb:${OnboardingActions.mandatesPage(2)}"))

        verify(mandateListService).onAction(AGENT_ID, OnboardingActions.mandatesPage(2))
        verify(conversation).unavailable()
        verify(conversation, never()).onAction(any(), any())
        verify(client, times(1)).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "Question", emptyList(), emptyList())
        val outgoing = TelegramOnboardingMapping.toReply(OnboardingCopy.unavailable()).messages.single()
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
        assertEquals(
            "telegram_action=${OnboardingActions.mandatesPage(2)} telegram_outcome=UNAVAILABLE",
            kvLogger.toString(),
        )
        assertNull(TenantContext.get())
    }
}
