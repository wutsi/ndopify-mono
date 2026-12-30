package com.wutsi.ndopify.onboarding.server.telegram

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentTelegramEntity
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.onboarding.server.conversation.ChatButton
import com.wutsi.ndopify.onboarding.server.conversation.ChatCapabilities
import com.wutsi.ndopify.onboarding.server.conversation.ChatMessage
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.onboarding.server.conversation.IncomingPhoto
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.conversation.PhotoAcknowledgement
import com.wutsi.ndopify.onboarding.server.conversation.PhotoReply
import com.wutsi.ndopify.onboarding.server.service.MandateListService
import com.wutsi.ndopify.onboarding.server.service.OnboardingConversationService
import com.wutsi.ndopify.onboarding.server.service.PhotoUploadService
import com.wutsi.ndopify.onboarding.server.service.PositionCaptureService
import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.TelegramException
import com.wutsi.ndopify.platform.telegram.TelegramReply
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.telegram.model.TelegramChat
import com.wutsi.ndopify.platform.telegram.model.TelegramDocument
import com.wutsi.ndopify.platform.telegram.model.TelegramFile
import com.wutsi.ndopify.platform.telegram.model.TelegramLocation
import com.wutsi.ndopify.platform.telegram.model.TelegramMessage
import com.wutsi.ndopify.platform.telegram.model.TelegramPhotoSize
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.platform.tenant.jpa.TenantSessionScope
import org.mockito.Mockito.inOrder
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions
import org.slf4j.LoggerFactory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OnboardingTelegramCommandTest {
    companion object {
        private const val CHAT_ID = 123456789L
        private const val AGENT_ID = 20L
        private const val TENANT_ID = 1L
        private const val BOT_USERNAME = "ndop_bot"
    }

    private val conversation = mock<OnboardingConversationService>()
    private val positionService = mock<PositionCaptureService>()
    private val photoUploadService = mock<PhotoUploadService>()
    private val mandateListService = mock<MandateListService>()
    private val telegramService = mock<AgentTelegramService>()
    private val tenantSession = mock<TenantSessionScope>()
    private val client = mock<TelegramClient>()
    private val command = OnboardingTelegramCommand(
        conversation,
        positionService,
        photoUploadService,
        mandateListService,
        telegramService,
        tenantSession,
        client,
        BOT_USERNAME,
    )

    private val link = AgentTelegramEntity(id = 9L, tenantId = TENANT_ID, agentId = AGENT_ID, chatId = CHAT_ID)

    private fun message(
        text: String?,
        chatId: Long = CHAT_ID,
        type: String = "private",
    ) = TelegramMessage(chat = TelegramChat(id = chatId, type = type), text = text)

    private fun photoMessage(
        photos: List<TelegramPhotoSize>,
        chatId: Long = CHAT_ID,
        type: String = "private",
        caption: String? = null,
    ) = TelegramMessage(chat = TelegramChat(id = chatId, type = type), photo = photos, caption = caption)

    private fun documentMessage(
        document: TelegramDocument,
        chatId: Long = CHAT_ID,
        type: String = "private",
        caption: String? = null,
    ) = TelegramMessage(chat = TelegramChat(id = chatId, type = type), document = document, caption = caption)

    private fun locationMessage(
        latitude: Double,
        longitude: Double,
        chatId: Long = CHAT_ID,
        type: String = "private",
    ) = TelegramMessage(
        chat = TelegramChat(id = chatId, type = type),
        location = TelegramLocation(latitude = latitude, longitude = longitude),
    )

    private fun continueButtons(): List<TelegramButton> = listOf(
        TelegramButton(
            OnboardingCopy.CONTINUE_LABEL,
            callbackData = TelegramOnboardingMapping.encodeAction(OnboardingActions.CONTINUE),
        ),
    )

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
            OnboardingCopy.entry(48)
        }.whenever(conversation).start(AGENT_ID)

        val reply = command.replyTo(message("/ajouter"))

        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.entry(48)), reply)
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
        assertNull(command.replyTo(message("/addition")))
        assertNull(command.replyTo(message("/cancelall")))
        assertNull(command.replyTo(message("   ")))
        assertNull(command.replyTo(message(null)))

        verifyNoInteractions(conversation)
        verifyNoInteractions(telegramService)
        verifyNoInteractions(tenantSession)
    }

    @Test
    fun `AC3 - annuler in a linked private chat cancels the draft in its tenant context and clears the context`() {
        val cancelled = ChatReply.one(
            ChatMessage(
                OnboardingCopy.cancelled("Location · Appartement · Yaoundé — Bastos"),
                listOf(ChatButton(OnboardingCopy.AJOUTER_UN_BIEN, action = OnboardingActions.START)),
            ),
        )
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doAnswer {
            assertEquals(TENANT_ID, TenantContext.get())
            cancelled
        }.whenever(conversation).cancel(AGENT_ID)

        val reply = command.replyTo(message("/annuler"))

        assertEquals(TelegramOnboardingMapping.toReply(cancelled), reply)
        verify(tenantSession).reopen()
        verify(conversation).cancel(AGENT_ID)
        assertNull(TenantContext.get())

        doReturn(ChatReply(emptyList())).whenever(conversation).cancel(AGENT_ID)
        doReturn(OnboardingCopy.nothingToCancel()).whenever(conversation).nothingToCancel(AGENT_ID)
        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.nothingToCancel()).messages,
            command.replyTo(message("  /ANNULER@$BOT_USERNAME  "))?.messages,
        )
        verify(conversation, times(2)).cancel(AGENT_ID)
    }

    @Test
    fun `AC3 - annuler in a group or unlinked chat changes nothing`() {
        val group = command.replyTo(message("/annuler", type = "group"))
        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.group(BOT_USERNAME)), group)
        assertEquals("https://t.me/$BOT_USERNAME", group?.messages?.single()?.buttons?.single()?.url)

        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)
        val unlinked = command.replyTo(message("/annuler"))
        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked()), unlinked)
        assertEquals(emptyList(), unlinked?.messages?.single()?.buttons)

        verifyNoInteractions(conversation)
        verifyNoInteractions(tenantSession)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC3 - cancel with nothing in progress returns the idle reply with Ajouter un bien`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(ChatReply(emptyList())).whenever(conversation).cancel(AGENT_ID)
        doReturn(OnboardingCopy.nothingToCancel()).whenever(conversation).nothingToCancel(AGENT_ID)

        val reply = command.replyTo(message("/annuler"))

        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.nothingToCancel()), reply)
        assertEquals(
            "onb:start",
            reply?.messages?.single()?.buttons?.single()?.callbackData,
        )
        verify(tenantSession).reopen()
        verify(conversation).cancel(AGENT_ID)
        verify(conversation).nothingToCancel(AGENT_ID)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC3 - a annuler failure replies unavailable and logs no personal data`() {
        val personal = "Marie Ngo marie.ngo@example.test +237690000042"
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doThrow(RuntimeException("boom $personal")).whenever(conversation).cancel(AGENT_ID)
        doReturn(OnboardingCopy.unavailable()).whenever(conversation).unavailable()
        val logger = LoggerFactory.getLogger(OnboardingTelegramCommand::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            assertEquals(
                TelegramOnboardingMapping.toReply(OnboardingCopy.unavailable()),
                command.replyTo(message("/annuler")),
            )
        } finally {
            logger.detachAppender(appender)
        }

        assertNull(TenantContext.get())
        appender.list.forEach { event ->
            listOf(CHAT_ID.toString(), personal, "Marie", "Ngo", "marie.ngo@example.test").forEach { secret ->
                assertFalse(event.formattedMessage.contains(secret), event.formattedMessage)
            }
        }
    }

    @Test
    fun `AC2 - add in a linked private chat starts the conversation in its tenant context`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(OnboardingCopy.entry(48)).whenever(conversation).start(AGENT_ID)

        val reply = command.replyTo(message("/add"))

        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.entry(48)), reply)
        verify(tenantSession).reopen()
        verify(conversation).start(AGENT_ID)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC4 - add cancel and done are matched case-insensitively with an optional bot suffix`() {
        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)

        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked()),
            command.replyTo(message("  /ADD@$BOT_USERNAME  ")),
        )
        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked()),
            command.replyTo(message("  /CANCEL@$BOT_USERNAME  ")),
        )
        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked()),
            command.replyTo(message("  /DONE@$BOT_USERNAME  ")),
        )
        verify(telegramService, times(3)).findByChatId(CHAT_ID)
        verifyNoInteractions(conversation)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC4 - add cancel and done in a group or unlinked chat answer as annuler does`() {
        listOf("/add", "/cancel", "/done").forEach { text ->
            assertEquals(
                TelegramOnboardingMapping.toReply(OnboardingCopy.group(BOT_USERNAME)),
                command.replyTo(message(text, type = "group")),
            )
        }
        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)
        listOf("/add", "/cancel", "/done").forEach { text ->
            assertEquals(
                TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked()),
                command.replyTo(message(text)),
            )
        }
        verify(telegramService, times(3)).findByChatId(CHAT_ID)
        verifyNoInteractions(photoUploadService, positionService, conversation)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC2 - cancel clears the position selection, then the photo selection, then the draft and sends their replies in order`() {
        val positionCancelled = ChatReply.one(
            ChatMessage(
                OnboardingCopy.POSITION_CANCELLED,
                listOf(ChatButton(OnboardingCopy.CAPTURER_POSITION, action = OnboardingActions.POSITION)),
            ),
        )
        val photoCancelled = OnboardingCopy.photoUploadCancelled()
        val draftCancelled = ChatReply.one(
            ChatMessage(
                OnboardingCopy.cancelled("Location · Appartement · Yaoundé — Bastos"),
                listOf(ChatButton(OnboardingCopy.AJOUTER_UN_BIEN, action = OnboardingActions.START)),
            ),
        )
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(positionCancelled).whenever(positionService).cancelCommand(AGENT_ID)
        doReturn(photoCancelled).whenever(photoUploadService).cancelCommand(AGENT_ID)
        doReturn(draftCancelled).whenever(conversation).cancel(AGENT_ID)

        val reply = command.replyTo(message("/cancel"))

        assertEquals(
            TelegramOnboardingMapping.toReply(
                ChatReply(positionCancelled.messages + photoCancelled.messages + draftCancelled.messages),
            ),
            reply,
        )
        val order = inOrder(positionService, photoUploadService, conversation)
        order.verify(positionService).cancelCommand(AGENT_ID)
        order.verify(photoUploadService).cancelCommand(AGENT_ID)
        order.verify(conversation).cancel(AGENT_ID)
        verify(conversation, never()).nothingToCancel(AGENT_ID)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC3 - cancel clears the position selection, then the photo selection, then the onboarding draft`() {
        val photoCancelled = OnboardingCopy.photoUploadCancelled()
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(photoCancelled).whenever(photoUploadService).cancelCommand(AGENT_ID)
        doReturn(ChatReply(emptyList())).whenever(conversation).cancel(AGENT_ID)

        val reply = command.replyTo(message("/cancel"))

        assertEquals(TelegramOnboardingMapping.toReply(photoCancelled), reply)
        val order = inOrder(positionService, photoUploadService, conversation)
        order.verify(positionService).cancelCommand(AGENT_ID)
        order.verify(photoUploadService).cancelCommand(AGENT_ID)
        order.verify(conversation).cancel(AGENT_ID)
        verify(conversation, never()).nothingToCancel(AGENT_ID)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC4 - cancel for an unverified agent with nothing in progress sends no message`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(ChatReply(emptyList())).whenever(conversation).cancel(AGENT_ID)
        doReturn(ChatReply(emptyList())).whenever(conversation).nothingToCancel(AGENT_ID)

        val reply = command.replyTo(message("/cancel"))

        assertEquals(TelegramReply(emptyList()), reply)
        verify(conversation).nothingToCancel(AGENT_ID)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC6 - done finishes a saved photo selection through the photo service`() {
        val finished = ChatReply.one(
            ChatMessage(
                "Photo ajoutée à Bien.",
                listOf(ChatButton("Ouvrir Partner Central", url = "https://npc.example/listings/1001/photos")),
            ),
        )
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(finished).whenever(photoUploadService).doneCommand(AGENT_ID)

        assertEquals(TelegramOnboardingMapping.toReply(finished), command.replyTo(message("/done")))
        verify(photoUploadService).doneCommand(AGENT_ID)
        verifyNoInteractions(positionService)
        verify(conversation, never()).doneCommand(AGENT_ID)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC10 - done with a pending position capture returns the position guidance`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(OnboardingCopy.positionNothingToFinish()).whenever(positionService).doneCommand(AGENT_ID)

        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.positionNothingToFinish()),
            command.replyTo(message("/done")),
        )
        verify(positionService).doneCommand(AGENT_ID)
        verify(conversation, never()).doneCommand(AGENT_ID)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC7 - done with an active draft returns the draft guidance`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(OnboardingCopy.draftNothingToFinish()).whenever(conversation).doneCommand(AGENT_ID)

        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.draftNothingToFinish()),
            command.replyTo(message("/done")),
        )
        verify(conversation).doneCommand(AGENT_ID)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC10 - done with nothing in progress returns the idle reply with Ajouter un bien and Ajouter des photos`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(OnboardingCopy.nothingToFinish()).whenever(conversation).doneCommand(AGENT_ID)

        val reply = command.replyTo(message("/done"))

        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.nothingToFinish()), reply)
        assertEquals(
            listOf("onb:${OnboardingActions.START}", "onb:${OnboardingActions.PHOTO_UPLOAD}"),
            reply?.messages?.single()?.buttons?.map { it.callbackData },
        )
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC4 - done for an unverified agent with no pending state sends no message`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(ChatReply(emptyList())).whenever(conversation).doneCommand(AGENT_ID)

        assertEquals(
            TelegramReply(emptyList()),
            command.replyTo(message("/done")),
        )
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC9 - ajouter and annuler stay accepted as unlisted aliases`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(OnboardingCopy.entry(48)).whenever(conversation).start(AGENT_ID)
        doReturn(OnboardingCopy.photoUploadCancelled()).whenever(photoUploadService).cancelCommand(AGENT_ID)
        doReturn(ChatReply(emptyList())).whenever(conversation).cancel(AGENT_ID)

        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.entry(48)),
            command.replyTo(message("/ajouter")),
        )
        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.photoUploadCancelled()),
            command.replyTo(message("/annuler")),
        )
        verify(conversation).start(AGENT_ID)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC10 - a done failure replies with unavailable and clears the tenant`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doThrow(RuntimeException("boom")).whenever(photoUploadService).doneCommand(AGENT_ID)
        doReturn(OnboardingCopy.unavailable()).whenever(conversation).unavailable()

        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.unavailable()),
            command.replyTo(message("/done")),
        )
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC2 - ajouter with an existing draft maps the Reprendre and Recommencer buttons`() {
        val draftExists = ChatReply.one(
            ChatMessage(
                text = "${OnboardingCopy.DRAFT_META}\n${OnboardingCopy.draftExists("Location · Appartement · Yaoundé — Bastos", 4)}",
                buttons = listOf(
                    ChatButton(OnboardingCopy.REPRENDRE, action = OnboardingActions.RESUME),
                    ChatButton(OnboardingCopy.RECOMMENCER, action = OnboardingActions.RESTART),
                ),
            ),
        )
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(draftExists).whenever(conversation).start(AGENT_ID)

        val reply = command.replyTo(message("/ajouter"))!!

        assertEquals(TelegramOnboardingMapping.toReply(draftExists), reply)
        assertEquals(listOf("Reprendre", "Recommencer"), reply.messages.single().buttons.map { it.text })
        assertEquals(
            listOf("onb:${OnboardingActions.RESUME}", "onb:${OnboardingActions.RESTART}"),
            reply.messages.single().buttons.map { it.callbackData },
        )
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

    @Test
    fun `AC7 - a photo message maps the largest PhotoSize to a neutral IncomingPhoto and maps the reply`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        val bytes = byteArrayOf(1, 2, 3, 4)
        doReturn(TelegramFile(fileId = "large-b", fileSize = 300L, filePath = "photos/big.jpg"))
            .whenever(client).getFile("large-b")
        doReturn(bytes).whenever(client).downloadFile("photos/big.jpg", DirectUploadService.MAX_BYTES.toInt())
        doAnswer {
            assertEquals(TENANT_ID, TenantContext.get())
            assertEquals(AGENT_ID, it.getArgument<Long>(0))
            PhotoReply(OnboardingCopy.photosCountPrompt(1))
        }.whenever(conversation).onPhoto(any(), any())

        val response = command.replyTo(
            photoMessage(
                listOf(
                    TelegramPhotoSize("small", 100L, 640, 480),
                    TelegramPhotoSize("large-a", 200L, 1280, 720),
                    TelegramPhotoSize("large-b", 300L, 1280, 720),
                ),
            ),
        )

        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.photosCountPrompt(1)), response)
        assertEquals(listOf("onb:continue"), response?.messages?.single()?.buttons?.map { it.callbackData })
        val captor = argumentCaptor<IncomingPhoto>()
        verify(conversation).onPhoto(eq(AGENT_ID), captor.capture())
        val photo = captor.firstValue
        assertTrue(photo.bytes!!.contentEquals(bytes))
        assertEquals(300L, photo.declaredSize)
        assertNull(photo.fileName)
        verify(client).getFile("large-b")
        verify(client).downloadFile("photos/big.jpg", DirectUploadService.MAX_BYTES.toInt())
        verify(client, never()).getFile("small")
        verify(client, never()).getFile("large-a")
        verify(tenantSession).reopen()
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC7 - a document message maps its file id size name and downloads within the cap`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        val bytes = byteArrayOf(9, 8)
        doReturn(TelegramFile(fileId = "doc-1", fileSize = 123L, filePath = "/docs/dossier.pdf"))
            .whenever(client).getFile("doc-1")
        doReturn(bytes).whenever(client).downloadFile("/docs/dossier.pdf", DirectUploadService.MAX_BYTES.toInt())
        doAnswer {
            assertEquals(TENANT_ID, TenantContext.get())
            PhotoReply(OnboardingCopy.photosInvalidPrompt())
        }.whenever(conversation).onPhoto(any(), any())

        val response = command.replyTo(
            documentMessage(
                TelegramDocument(
                    fileId = "doc-1",
                    fileSize = 123L,
                    fileName = "dossier.pdf",
                    mimeType = "application/pdf",
                ),
                caption = "ignored caption",
            ),
        )

        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.photosInvalidPrompt()), response)
        val captor = argumentCaptor<IncomingPhoto>()
        verify(conversation).onPhoto(eq(AGENT_ID), captor.capture())
        val photo = captor.firstValue
        assertTrue(photo.bytes!!.contentEquals(bytes))
        assertEquals(123L, photo.declaredSize)
        assertEquals("dossier.pdf", photo.fileName)
        verify(client).getFile("doc-1")
        verify(client).downloadFile("/docs/dossier.pdf", DirectUploadService.MAX_BYTES.toInt())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC7 - a declared oversize photo or document is refused without getFile or download`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(PhotoReply(OnboardingCopy.photosInvalidPrompt())).whenever(conversation).onPhoto(any(), any())
        val oversize = DirectUploadService.MAX_BYTES + 1

        val photoReply = command.replyTo(photoMessage(listOf(TelegramPhotoSize("big-photo", oversize, 100, 100))))
        val documentReply = command.replyTo(
            documentMessage(TelegramDocument(fileId = "big-doc", fileSize = oversize, fileName = "big.pdf")),
        )

        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.photosInvalidPrompt()), photoReply)
        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.photosInvalidPrompt()), documentReply)
        val captor = argumentCaptor<IncomingPhoto>()
        verify(conversation, times(2)).onPhoto(eq(AGENT_ID), captor.capture())
        val instances = captor.allValues
        assertEquals(oversize, instances[0].declaredSize)
        assertNull(instances[0].bytes)
        assertNull(instances[0].fileName)
        assertEquals(oversize, instances[1].declaredSize)
        assertNull(instances[1].bytes)
        assertEquals("big.pdf", instances[1].fileName)
        verify(client, never()).getFile(any())
        verify(client, never()).downloadFile(any(), any())
        verify(tenantSession, times(2)).reopen()
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC7 - a getFile file_path failure or download failure replies unavailable and clears TenantContext`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(OnboardingCopy.unavailable()).whenever(conversation).unavailable()
        val unavailable = TelegramOnboardingMapping.toReply(OnboardingCopy.unavailable())
        doThrow(TelegramException("getFile failed")).whenever(client).getFile("f1")

        assertEquals(
            unavailable,
            command.replyTo(photoMessage(listOf(TelegramPhotoSize("f1", 10L, 10, 10)))),
        )
        assertNull(TenantContext.get())

        doReturn(TelegramFile(fileId = "f2", fileSize = 10L, filePath = null)).whenever(client).getFile("f2")
        assertEquals(
            unavailable,
            command.replyTo(photoMessage(listOf(TelegramPhotoSize("f2", 10L, 10, 10)))),
        )
        assertNull(TenantContext.get())

        doReturn(TelegramFile(fileId = "f3", fileSize = 10L, filePath = "photos/x.jpg")).whenever(client).getFile("f3")
        doThrow(TelegramException("download failed"))
            .whenever(client).downloadFile("photos/x.jpg", DirectUploadService.MAX_BYTES.toInt())
        assertEquals(
            unavailable,
            command.replyTo(photoMessage(listOf(TelegramPhotoSize("f3", 10L, 10, 10)))),
        )
        assertNull(TenantContext.get())
        verify(conversation, never()).onPhoto(any(), any())
        verify(tenantSession, times(3)).reopen()
    }

    @Test
    fun `AC6 - a media message in a group is ignored and stores nothing`() {
        val reply = command.replyTo(photoMessage(listOf(TelegramPhotoSize("f1", 10L, 10, 10)), type = "group"))

        assertNull(reply)
        verifyNoInteractions(telegramService, conversation, tenantSession, client)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC6 - a media message in an unlinked chat is ignored and stores nothing`() {
        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)

        val reply = command.replyTo(photoMessage(listOf(TelegramPhotoSize("f1", 10L, 10, 10))))

        assertNull(reply)
        verify(telegramService).findByChatId(CHAT_ID)
        verifyNoInteractions(conversation, tenantSession, client)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC7 - media when neither an onboarding photo step nor an upload selection consumes it returns the unsolicited photo reply`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(TelegramFile(fileId = "f1", fileSize = 4L, filePath = "photos/x.jpg")).whenever(client).getFile("f1")
        doReturn(byteArrayOf(1, 2, 3, 4)).whenever(client).downloadFile("photos/x.jpg", DirectUploadService.MAX_BYTES.toInt())
        doReturn(null).whenever(conversation).onPhoto(any(), any())
        doReturn(PhotoReply(OnboardingCopy.photoUploadUnsolicited()))
            .whenever(photoUploadService).onPhoto(any(), any())

        val reply = command.replyTo(photoMessage(listOf(TelegramPhotoSize("f1", 4L, 10, 10))))

        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.photoUploadUnsolicited()), reply)
        verify(tenantSession).reopen()
        verify(conversation).onPhoto(any(), any())
        verify(photoUploadService).onPhoto(eq(AGENT_ID), any())
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC6 - logs contain no file id path name bytes or chat id during a photo flow`() {
        val fileId = "secret-file-id"
        val filePath = "photos/secret-path.jpg"
        val fileName = "secret-name.pdf"
        val bytes = byteArrayOf(65, 66, 67)
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(TelegramFile(fileId = fileId, fileSize = bytes.size.toLong(), filePath = filePath))
            .whenever(client).getFile(fileId)
        doReturn(bytes).whenever(client).downloadFile(filePath, DirectUploadService.MAX_BYTES.toInt())
        doThrow(RuntimeException("storage failure $filePath $fileName $fileId"))
            .whenever(conversation).onPhoto(any(), any())
        doReturn(OnboardingCopy.unavailable()).whenever(conversation).unavailable()
        val logger = LoggerFactory.getLogger(OnboardingTelegramCommand::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        val previousLevel = logger.level
        logger.level = Level.DEBUG
        logger.addAppender(appender)
        try {
            val reply = command.replyTo(
                documentMessage(
                    TelegramDocument(fileId = fileId, fileSize = bytes.size.toLong(), fileName = fileName),
                ),
            )

            assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.unavailable()), reply)
        } finally {
            logger.detachAppender(appender)
            logger.level = previousLevel
        }

        assertTrue(appender.list.isNotEmpty())
        appender.list.forEach { event ->
            for (secret in listOf(
                fileId,
                filePath,
                fileName,
                "secret-path",
                "secret-name",
                bytes.joinToString(","),
                CHAT_ID.toString(),
            )) {
                assertFalse(event.formattedMessage.contains(secret), event.formattedMessage)
            }
        }
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC1 - the first accepted photo sends one acknowledgement and records its message id`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(TelegramFile(fileId = "f1", fileSize = 4L, filePath = "photos/x.jpg")).whenever(client).getFile("f1")
        doReturn(byteArrayOf(1, 2, 3, 4))
            .whenever(client).downloadFile("photos/x.jpg", DirectUploadService.MAX_BYTES.toInt())
        doReturn(PhotoReply(OnboardingCopy.photosCountPrompt(1), PhotoAcknowledgement(null)))
            .whenever(conversation).onPhoto(any(), any())
        val ackText = OnboardingCopy.photoCount(1)
        val buttons = continueButtons()
        doReturn(77L).whenever(client).sendMessage(CHAT_ID, ackText, buttons)
        doAnswer {
            assertEquals(TENANT_ID, TenantContext.get())
        }.whenever(conversation).recordPhotoAcknowledgement(AGENT_ID, 77L)

        val reply = command.replyTo(photoMessage(listOf(TelegramPhotoSize("f1", 4L, 10, 10))))

        assertEquals(TelegramReply(emptyList()), reply)
        verify(client).sendMessage(CHAT_ID, ackText, buttons)
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        verify(conversation).recordPhotoAcknowledgement(AGENT_ID, 77L)
        verify(conversation, never()).unavailable()
        verify(tenantSession).reopen()
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC1 - a following photo updates the recorded acknowledgement instead of sending`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(TelegramFile(fileId = "f1", fileSize = 4L, filePath = "photos/x.jpg")).whenever(client).getFile("f1")
        doReturn(byteArrayOf(1, 2, 3, 4))
            .whenever(client).downloadFile("photos/x.jpg", DirectUploadService.MAX_BYTES.toInt())
        doReturn(PhotoReply(OnboardingCopy.photosCountPrompt(2), PhotoAcknowledgement(501L)))
            .whenever(conversation).onPhoto(any(), any())

        val reply = command.replyTo(photoMessage(listOf(TelegramPhotoSize("f1", 4L, 10, 10))))

        assertEquals(TelegramReply(emptyList()), reply)
        verify(client).editMessageText(CHAT_ID, 501L, OnboardingCopy.photoCount(2), continueButtons())
        verify(client, never()).sendMessage(any(), any(), any(), any())
        verify(conversation, never()).recordPhotoAcknowledgement(any(), any())
        verify(conversation, never()).unavailable()
        verify(tenantSession).reopen()
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC2 - a refusal is sent as its own message and leaves the acknowledgement alone`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(TelegramFile(fileId = "f1", fileSize = 4L, filePath = "photos/x.jpg")).whenever(client).getFile("f1")
        doReturn(byteArrayOf(1, 2, 3, 4))
            .whenever(client).downloadFile("photos/x.jpg", DirectUploadService.MAX_BYTES.toInt())
        doReturn(PhotoReply(OnboardingCopy.photosInvalidPrompt()))
            .whenever(conversation).onPhoto(any(), any())

        val reply = command.replyTo(photoMessage(listOf(TelegramPhotoSize("f1", 4L, 10, 10))))

        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.photosInvalidPrompt()), reply)
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        verify(client, never()).sendMessage(any(), any(), any(), any())
        verify(conversation, never()).recordPhotoAcknowledgement(any(), any())
        verify(conversation, never()).unavailable()
        verify(tenantSession).reopen()
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC3 - the cap notice is updated as the acknowledgement and an extra photo at the cap sends nothing`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(TelegramFile(fileId = "f1", fileSize = 4L, filePath = "photos/x.jpg")).whenever(client).getFile("f1")
        doReturn(byteArrayOf(1, 2, 3, 4))
            .whenever(client).downloadFile("photos/x.jpg", DirectUploadService.MAX_BYTES.toInt())
        doReturn(PhotoReply(OnboardingCopy.photosLimitPrompt(), PhotoAcknowledgement(501L)))
            .whenever(conversation).onPhoto(any(), any())
        val first = command.replyTo(photoMessage(listOf(TelegramPhotoSize("f1", 4L, 10, 10))))
        doReturn(PhotoReply(ChatReply(emptyList()))).whenever(conversation).onPhoto(any(), any())
        val second = command.replyTo(photoMessage(listOf(TelegramPhotoSize("f1", 4L, 10, 10))))

        assertEquals(TelegramReply(emptyList()), first)
        assertEquals(TelegramReply(emptyList()), second)
        verify(client).editMessageText(CHAT_ID, 501L, OnboardingCopy.PHOTOS_LIMIT, continueButtons())
        verify(client, never()).sendMessage(any(), any(), any(), any())
        verify(conversation, never()).recordPhotoAcknowledgement(any(), any())
        verify(conversation, never()).unavailable()
        verify(tenantSession, times(2)).reopen()
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC4 - a later batch without a recorded reference sends a new acknowledgement`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(TelegramFile(fileId = "f1", fileSize = 4L, filePath = "photos/x.jpg")).whenever(client).getFile("f1")
        doReturn(byteArrayOf(1, 2, 3, 4))
            .whenever(client).downloadFile("photos/x.jpg", DirectUploadService.MAX_BYTES.toInt())
        doReturn(PhotoReply(OnboardingCopy.photosCountPrompt(1), PhotoAcknowledgement(null)))
            .whenever(conversation).onPhoto(any(), any())
        val ackText = OnboardingCopy.photoCount(1)
        val buttons = continueButtons()
        doReturn(77L).whenever(client).sendMessage(CHAT_ID, ackText, buttons)
        val first = command.replyTo(photoMessage(listOf(TelegramPhotoSize("f1", 4L, 10, 10))))
        doReturn(101L).whenever(client).sendMessage(CHAT_ID, ackText, buttons)
        val second = command.replyTo(photoMessage(listOf(TelegramPhotoSize("f1", 4L, 10, 10))))

        assertEquals(TelegramReply(emptyList()), first)
        assertEquals(TelegramReply(emptyList()), second)
        verify(client, times(2)).sendMessage(CHAT_ID, ackText, buttons)
        verify(conversation).recordPhotoAcknowledgement(AGENT_ID, 77L)
        verify(conversation).recordPhotoAcknowledgement(AGENT_ID, 101L)
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        verify(conversation, never()).unavailable()
        verify(tenantSession, times(2)).reopen()
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC6 - a deleted acknowledgement falls back to a new message and records the new id`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(TelegramFile(fileId = "f1", fileSize = 4L, filePath = "photos/x.jpg")).whenever(client).getFile("f1")
        doReturn(byteArrayOf(1, 2, 3, 4))
            .whenever(client).downloadFile("photos/x.jpg", DirectUploadService.MAX_BYTES.toInt())
        doReturn(PhotoReply(OnboardingCopy.photosCountPrompt(2), PhotoAcknowledgement(501L)))
            .whenever(conversation).onPhoto(any(), any())
        val ackText = OnboardingCopy.photoCount(2)
        val buttons = continueButtons()
        doThrow(TelegramException("Bad Request: message to edit not found"))
            .whenever(client).editMessageText(CHAT_ID, 501L, ackText, buttons)
        doReturn(88L).whenever(client).sendMessage(CHAT_ID, ackText, buttons)

        val reply = command.replyTo(photoMessage(listOf(TelegramPhotoSize("f1", 4L, 10, 10))))

        assertEquals(TelegramReply(emptyList()), reply)
        verify(client).editMessageText(CHAT_ID, 501L, ackText, buttons)
        verify(client).sendMessage(CHAT_ID, ackText, buttons)
        verify(conversation).recordPhotoAcknowledgement(AGENT_ID, 88L)
        verify(conversation, never()).unavailable()
        verify(tenantSession).reopen()
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC6 - a failed acknowledgement send is contained and never replies unavailable`() {
        val fileId = "secret-file-id"
        val filePath = "photos/secret-path.jpg"
        val fileName = "secret-name.pdf"
        val owner = "Marie Ngo marie.ngo@example.test +237690000042"
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(TelegramFile(fileId = fileId, fileSize = 3L, filePath = filePath))
            .whenever(client).getFile(fileId)
        doReturn(byteArrayOf(65, 66, 67))
            .whenever(client).downloadFile(filePath, DirectUploadService.MAX_BYTES.toInt())
        doReturn(PhotoReply(OnboardingCopy.photosCountPrompt(1), PhotoAcknowledgement(null)))
            .whenever(conversation).onPhoto(any(), any())
        val ackText = OnboardingCopy.photoCount(1)
        doThrow(TelegramException("send failed $owner $CHAT_ID $fileId $ackText"))
            .whenever(client).sendMessage(CHAT_ID, ackText, continueButtons())
        val logger = LoggerFactory.getLogger(OnboardingTelegramCommand::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        val reply = try {
            command.replyTo(
                documentMessage(TelegramDocument(fileId = fileId, fileSize = 3L, fileName = fileName)),
            )
        } finally {
            logger.detachAppender(appender)
        }

        assertEquals(TelegramReply(emptyList()), reply)
        verify(conversation, never()).unavailable()
        verify(conversation, never()).recordPhotoAcknowledgement(any(), any())
        verify(tenantSession).reopen()
        assertNull(TenantContext.get())
        val event = appender.list.single()
        assertEquals(Level.WARN, event.level)
        assertEquals(">>> Onboarding TELEGRAM_COMMAND action=MEDIA outcome=ACK_FAILED", event.formattedMessage)
        listOf(CHAT_ID.toString(), fileId, filePath, fileName, owner, ackText, "77").forEach { secret ->
            assertFalse(event.formattedMessage.contains(secret), event.formattedMessage)
        }
    }

    @Test
    fun `AC5 - media logs carry no chat id, message id, file id, path, name, bytes or owner data`() {
        val fileId = "secret-file-id"
        val filePath = "photos/secret-path.jpg"
        val fileName = "secret-name.pdf"
        val bytes = byteArrayOf(65, 66, 67)
        val owner = "Marie Ngo marie.ngo@example.test +237690000042"
        val previousMessageId = 501L
        val sentId = 88L
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(TelegramFile(fileId = fileId, fileSize = bytes.size.toLong(), filePath = filePath))
            .whenever(client).getFile(fileId)
        doReturn(bytes).whenever(client).downloadFile(filePath, DirectUploadService.MAX_BYTES.toInt())
        val photo = documentMessage(TelegramDocument(fileId = fileId, fileSize = bytes.size.toLong(), fileName = fileName))
        val buttons = continueButtons()
        val logger = LoggerFactory.getLogger(OnboardingTelegramCommand::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            doReturn(PhotoReply(OnboardingCopy.photosCountPrompt(1), PhotoAcknowledgement(null)))
                .whenever(conversation).onPhoto(any(), any())
            doThrow(RuntimeException("send failed $owner $CHAT_ID $fileId $filePath $fileName"))
                .whenever(client).sendMessage(CHAT_ID, OnboardingCopy.photoCount(1), buttons)
            assertEquals(TelegramReply(emptyList()), command.replyTo(photo))

            doReturn(PhotoReply(OnboardingCopy.photosCountPrompt(2), PhotoAcknowledgement(previousMessageId)))
                .whenever(conversation).onPhoto(any(), any())
            doThrow(TelegramException("message to edit not found $previousMessageId $owner"))
                .whenever(client).editMessageText(CHAT_ID, previousMessageId, OnboardingCopy.photoCount(2), buttons)
            doReturn(sentId).whenever(client).sendMessage(CHAT_ID, OnboardingCopy.photoCount(2), buttons)
            assertEquals(TelegramReply(emptyList()), command.replyTo(photo))

            doReturn(PhotoReply(OnboardingCopy.photosCountPrompt(3), PhotoAcknowledgement(previousMessageId)))
                .whenever(conversation).onPhoto(any(), any())
            assertEquals(TelegramReply(emptyList()), command.replyTo(photo))

            doReturn(PhotoReply(OnboardingCopy.photosCountPrompt(4), PhotoAcknowledgement(null)))
                .whenever(conversation).onPhoto(any(), any())
            doReturn(sentId + 1).whenever(client).sendMessage(CHAT_ID, OnboardingCopy.photoCount(4), buttons)
            doThrow(RuntimeException("record failed $owner $previousMessageId $sentId"))
                .whenever(conversation).recordPhotoAcknowledgement(AGENT_ID, sentId + 1)
            assertEquals(TelegramReply(emptyList()), command.replyTo(photo))
        } finally {
            logger.detachAppender(appender)
        }

        verify(conversation).recordPhotoAcknowledgement(AGENT_ID, sentId)
        verify(conversation).recordPhotoAcknowledgement(AGENT_ID, sentId + 1)
        verify(conversation, never()).unavailable()
        assertNull(TenantContext.get())
        assertTrue(appender.list.isNotEmpty())
        val secrets = listOf(
            CHAT_ID.toString(),
            previousMessageId.toString(),
            sentId.toString(),
            (sentId + 1).toString(),
            fileId,
            filePath,
            fileName,
            bytes.joinToString(","),
            "Marie",
            "Ngo",
            "marie.ngo@example.test",
            "+237690000042",
            OnboardingCopy.photoCount(1),
            OnboardingCopy.photoCount(2),
            OnboardingCopy.photoCount(3),
            OnboardingCopy.photoCount(4),
        )
        appender.list.forEach { event ->
            assertEquals(
                ">>> Onboarding TELEGRAM_COMMAND action=MEDIA outcome=ACK_FAILED",
                event.formattedMessage,
            )
            secrets.forEach { secret ->
                assertFalse(event.formattedMessage.contains(secret), event.formattedMessage)
            }
        }
    }

    @Test
    fun `AC1 - photos in a linked private chat runs in its tenant context and clears it`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        val chooser = OnboardingCopy.photoUploadChooser(
            listOf(ChatButton("Bien", action = OnboardingActions.photoUploadListing(10L))),
        )
        doAnswer {
            assertEquals(TENANT_ID, TenantContext.get())
            assertEquals(AGENT_ID, it.getArgument<Long>(0))
            chooser
        }.whenever(photoUploadService).start(AGENT_ID)

        val reply = command.replyTo(message("/photos"))

        assertEquals(TelegramOnboardingMapping.toReply(chooser), reply)
        verify(tenantSession).reopen()
        verify(photoUploadService).start(AGENT_ID)
        verifyNoInteractions(conversation, positionService)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC1 - photos in a group or unlinked chat changes nothing`() {
        val group = command.replyTo(message("/photos", type = "group"))
        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.group(BOT_USERNAME)), group)
        assertEquals("https://t.me/$BOT_USERNAME", group?.messages?.single()?.buttons?.single()?.url)

        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)
        val unlinked = command.replyTo(message("/photos"))
        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked()), unlinked)

        verifyNoInteractions(photoUploadService, conversation, tenantSession)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC1 - photos is matched case-insensitively with an optional bot suffix`() {
        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)

        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked()),
            command.replyTo(message("  /PHOTOS@$BOT_USERNAME  ")),
        )
        verify(telegramService).findByChatId(CHAT_ID)
        verifyNoInteractions(photoUploadService)
    }

    @Test
    fun `AC1 - a photos failure replies unavailable and logs no personal data`() {
        val personal = "Marie Ngo marie.ngo@example.test +237690000042"
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doThrow(RuntimeException("boom $personal")).whenever(photoUploadService).start(AGENT_ID)
        doReturn(OnboardingCopy.unavailable()).whenever(conversation).unavailable()
        val logger = LoggerFactory.getLogger(OnboardingTelegramCommand::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            assertEquals(
                TelegramOnboardingMapping.toReply(OnboardingCopy.unavailable()),
                command.replyTo(message("/photos")),
            )
        } finally {
            logger.detachAppender(appender)
        }

        assertNull(TenantContext.get())
        assertTrue(
            appender.list.any {
                it.formattedMessage == ">>> Onboarding TELEGRAM_COMMAND action=PHOTOS outcome=UNAVAILABLE"
            },
        )
        appender.list.forEach { event ->
            listOf(CHAT_ID.toString(), personal, "Marie", "Ngo", "marie.ngo@example.test").forEach { secret ->
                assertFalse(event.formattedMessage.contains(secret), event.formattedMessage)
            }
        }
    }

    @Test
    fun `AC5 - a photo without an onboarding photo-step reply is handled by the photo upload flow and its acknowledgement is recorded on the photo selection`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(TelegramFile(fileId = "f1", fileSize = 4L, filePath = "photos/x.jpg")).whenever(client).getFile("f1")
        doReturn(byteArrayOf(1, 2, 3, 4))
            .whenever(client).downloadFile("photos/x.jpg", DirectUploadService.MAX_BYTES.toInt())
        doReturn(null).whenever(conversation).onPhoto(any(), any())
        val ack = OnboardingCopy.photoUploadAcknowledgement(
            "Appartement, Bastos · mandat n° 203",
            1,
            3,
            1001L,
            "https://npc.example",
        )
        doAnswer {
            assertEquals(TENANT_ID, TenantContext.get())
            PhotoReply(ack, PhotoAcknowledgement(previousMessageId = null))
        }.whenever(photoUploadService).onPhoto(eq(AGENT_ID), any())
        val outgoing = TelegramOnboardingMapping.toReply(ack).messages.single()
        doReturn(77L).whenever(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons)
        doAnswer {
            assertEquals(TENANT_ID, TenantContext.get())
        }.whenever(photoUploadService).recordPhotoAcknowledgement(AGENT_ID, 77L)

        val reply = command.replyTo(photoMessage(listOf(TelegramPhotoSize("f1", 4L, 10, 10))))

        assertEquals(TelegramReply(emptyList()), reply)
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons)
        verify(client, never()).editMessageText(any(), any(), any(), any(), any())
        verify(photoUploadService).recordPhotoAcknowledgement(AGENT_ID, 77L)
        verify(conversation, never()).recordPhotoAcknowledgement(any(), any())
        verify(conversation, never()).unavailable()
        verify(tenantSession).reopen()
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC5 - a following upload photo edits the recorded acknowledgement instead of sending`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(TelegramFile(fileId = "f1", fileSize = 4L, filePath = "photos/x.jpg")).whenever(client).getFile("f1")
        doReturn(byteArrayOf(1, 2, 3, 4))
            .whenever(client).downloadFile("photos/x.jpg", DirectUploadService.MAX_BYTES.toInt())
        doReturn(null).whenever(conversation).onPhoto(any(), any())
        val ack = OnboardingCopy.photoUploadAcknowledgement(
            "Appartement, Bastos · mandat n° 203",
            2,
            4,
            1001L,
            "https://npc.example",
        )
        doReturn(PhotoReply(ack, PhotoAcknowledgement(previousMessageId = 501L)))
            .whenever(photoUploadService).onPhoto(any(), any())
        val outgoing = TelegramOnboardingMapping.toReply(ack).messages.single()

        val reply = command.replyTo(photoMessage(listOf(TelegramPhotoSize("f1", 4L, 10, 10))))

        assertEquals(TelegramReply(emptyList()), reply)
        verify(client).editMessageText(CHAT_ID, 501L, outgoing.text, outgoing.buttons)
        verify(client, never()).sendMessage(any(), any(), any(), any())
        verify(photoUploadService, never()).recordPhotoAcknowledgement(any(), any())
        verify(conversation, never()).unavailable()
        verify(tenantSession).reopen()
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC6 - a deleted upload acknowledgement falls back to a new message and records the new id`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(TelegramFile(fileId = "f1", fileSize = 4L, filePath = "photos/x.jpg")).whenever(client).getFile("f1")
        doReturn(byteArrayOf(1, 2, 3, 4))
            .whenever(client).downloadFile("photos/x.jpg", DirectUploadService.MAX_BYTES.toInt())
        doReturn(null).whenever(conversation).onPhoto(any(), any())
        val ack = OnboardingCopy.photoUploadAcknowledgement(
            "Appartement, Bastos · mandat n° 203",
            2,
            4,
            1001L,
            "https://npc.example",
        )
        doReturn(PhotoReply(ack, PhotoAcknowledgement(previousMessageId = 501L)))
            .whenever(photoUploadService).onPhoto(any(), any())
        val outgoing = TelegramOnboardingMapping.toReply(ack).messages.single()
        doThrow(TelegramException("message to edit not found"))
            .whenever(client).editMessageText(CHAT_ID, 501L, outgoing.text, outgoing.buttons)
        doReturn(88L).whenever(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons)

        val reply = command.replyTo(photoMessage(listOf(TelegramPhotoSize("f1", 4L, 10, 10))))

        assertEquals(TelegramReply(emptyList()), reply)
        verify(client).editMessageText(CHAT_ID, 501L, outgoing.text, outgoing.buttons)
        verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons)
        verify(photoUploadService).recordPhotoAcknowledgement(AGENT_ID, 88L)
        verify(conversation, never()).unavailable()
        verify(tenantSession).reopen()
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC7 - a photo at the onboarding photo step stays with the onboarding conversation even with a selection`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(TelegramFile(fileId = "f1", fileSize = 4L, filePath = "photos/x.jpg")).whenever(client).getFile("f1")
        doReturn(byteArrayOf(1, 2, 3, 4))
            .whenever(client).downloadFile("photos/x.jpg", DirectUploadService.MAX_BYTES.toInt())
        val ack = OnboardingCopy.photosCountPrompt(1)
        doReturn(PhotoReply(ack, PhotoAcknowledgement(previousMessageId = 77L)))
            .whenever(conversation).onPhoto(any(), any())
        val outgoing = TelegramOnboardingMapping.toReply(ack).messages.single()

        val reply = command.replyTo(photoMessage(listOf(TelegramPhotoSize("f1", 4L, 10, 10))))

        assertEquals(TelegramReply(emptyList()), reply)
        verify(conversation).onPhoto(eq(AGENT_ID), any())
        verify(client).editMessageText(CHAT_ID, 77L, outgoing.text, outgoing.buttons)
        verifyNoInteractions(photoUploadService)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC10 - upload media logs carry no chat id, message id, file id, path, name, bytes or owner data`() {
        val fileId = "secret-file-id"
        val filePath = "photos/secret-path.jpg"
        val fileName = "secret-name.png"
        val bytes = byteArrayOf(65, 66, 67)
        val owner = "Marie Ngo marie.ngo@example.test +237690000042"
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(TelegramFile(fileId = fileId, fileSize = bytes.size.toLong(), filePath = filePath))
            .whenever(client).getFile(fileId)
        doReturn(bytes).whenever(client).downloadFile(filePath, DirectUploadService.MAX_BYTES.toInt())
        doReturn(null).whenever(conversation).onPhoto(any(), any())
        val ack = OnboardingCopy.photoUploadAcknowledgement(identity, 1, 3, 1001L, "https://npc.example")
        val outgoing = TelegramOnboardingMapping.toReply(ack).messages.single()
        doReturn(PhotoReply(ack, PhotoAcknowledgement(previousMessageId = null)))
            .whenever(photoUploadService).onPhoto(any(), any())
        doThrow(RuntimeException("send failed $owner $CHAT_ID $fileId $filePath $fileName $identity"))
            .whenever(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons)
        val logger = LoggerFactory.getLogger(OnboardingTelegramCommand::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        val previousLevel = logger.level
        logger.level = Level.DEBUG
        logger.addAppender(appender)
        val reply = try {
            command.replyTo(
                documentMessage(
                    TelegramDocument(fileId = fileId, fileSize = bytes.size.toLong(), fileName = fileName),
                ),
            )
        } finally {
            logger.detachAppender(appender)
            logger.level = previousLevel
        }

        assertEquals(TelegramReply(emptyList()), reply)
        verify(photoUploadService, never()).recordPhotoAcknowledgement(any(), any())
        verify(conversation, never()).unavailable()
        assertNull(TenantContext.get())
        assertTrue(appender.list.isNotEmpty())
        appender.list.forEach { event ->
            assertEquals(
                ">>> Onboarding TELEGRAM_COMMAND action=MEDIA outcome=ACK_FAILED",
                event.formattedMessage,
            )
            listOf(
                CHAT_ID.toString(),
                fileId,
                filePath,
                fileName,
                bytes.joinToString(","),
                owner,
                identity,
                outgoing.text,
            ).forEach { secret ->
                assertFalse(event.formattedMessage.contains(secret), event.formattedMessage)
            }
        }
    }

    @Test
    fun `AC1 - position in a linked private chat runs in its tenant context and clears it`() {
        val chooser = ChatReply.one(
            ChatMessage(
                OnboardingCopy.positionChooserMessage(),
                listOf(ChatButton("Annuler", action = OnboardingActions.POSITION_CANCEL)),
            ),
        )
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doAnswer {
            assertEquals(TENANT_ID, TenantContext.get())
            assertEquals(AGENT_ID, it.getArgument<Long>(0))
            assertEquals(TELEGRAM_CAPABILITIES, it.getArgument<ChatCapabilities>(1))
            chooser
        }.whenever(positionService).start(eq(AGENT_ID), eq(TELEGRAM_CAPABILITIES))

        val reply = command.replyTo(message("/position"))

        assertEquals(TelegramOnboardingMapping.toReply(chooser), reply)
        verify(tenantSession).reopen()
        verify(positionService).start(AGENT_ID, TELEGRAM_CAPABILITIES)
        verifyNoInteractions(conversation)
        assertNull(TenantContext.get())

        assertEquals(
            TelegramOnboardingMapping.toReply(chooser),
            command.replyTo(message("  /POSITION@$BOT_USERNAME  ")),
        )
        verify(positionService, times(2)).start(AGENT_ID, TELEGRAM_CAPABILITIES)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC1 - position in a group or unlinked chat changes nothing`() {
        val group = command.replyTo(message("/position", type = "group"))
        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.group(BOT_USERNAME)), group)
        assertEquals("https://t.me/$BOT_USERNAME", group?.messages?.single()?.buttons?.single()?.url)

        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)
        val unlinked = command.replyTo(message("/position"))
        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked()), unlinked)
        assertEquals(emptyList(), unlinked?.messages?.single()?.buttons)

        verifyNoInteractions(positionService, conversation, tenantSession)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC1 - a position failure replies unavailable and logs no personal data`() {
        val personal = "Marie Ngo marie.ngo@example.test"
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doThrow(RuntimeException("boom $personal")).whenever(positionService)
            .start(AGENT_ID, TELEGRAM_CAPABILITIES)
        doReturn(OnboardingCopy.unavailable()).whenever(conversation).unavailable()
        val logger = LoggerFactory.getLogger(OnboardingTelegramCommand::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            assertEquals(
                TelegramOnboardingMapping.toReply(OnboardingCopy.unavailable()),
                command.replyTo(message("/position")),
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
    fun `AC5 - a location message maps coordinates to onPin and maps the reply`() {
        val saved = ChatReply.one(ChatMessage("Position du bien enregistrée pour Appartement, Bastos · mandat n° 203."))
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doAnswer {
            assertEquals(TENANT_ID, TenantContext.get())
            assertEquals(AGENT_ID, it.getArgument<Long>(0))
            assertEquals(3.8925, it.getArgument<Double>(1))
            assertEquals(11.5114, it.getArgument<Double>(2))
            assertEquals(TELEGRAM_CAPABILITIES, it.getArgument<ChatCapabilities>(3))
            saved
        }.whenever(positionService).onPin(AGENT_ID, 3.8925, 11.5114, TELEGRAM_CAPABILITIES)

        val reply = command.replyTo(locationMessage(3.8925, 11.5114))

        assertEquals(TelegramOnboardingMapping.toReply(saved), reply)
        verify(tenantSession).reopen()
        verify(positionService).onPin(AGENT_ID, 3.8925, 11.5114, TELEGRAM_CAPABILITIES)
        verifyNoInteractions(conversation)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC7 - a location message in a group or unlinked chat is ignored and stores nothing`() {
        assertNull(command.replyTo(locationMessage(3.8925, 11.5114, type = "group")))

        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)
        assertNull(command.replyTo(locationMessage(3.8925, 11.5114)))

        verifyNoInteractions(positionService, conversation, tenantSession, client)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC12 - a location failure replies unavailable and logs no coordinates or chat id`() {
        val personal = "Marie Ngo marie.ngo@example.test"
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doThrow(RuntimeException("boom 3.8925 11.5114 $CHAT_ID $personal")).whenever(positionService)
            .onPin(AGENT_ID, 3.8925, 11.5114, TELEGRAM_CAPABILITIES)
        doReturn(OnboardingCopy.unavailable()).whenever(conversation).unavailable()
        val logger = LoggerFactory.getLogger(OnboardingTelegramCommand::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        val previousLevel = logger.level
        logger.level = Level.DEBUG
        logger.addAppender(appender)
        try {
            assertEquals(
                TelegramOnboardingMapping.toReply(OnboardingCopy.unavailable()),
                command.replyTo(locationMessage(3.8925, 11.5114)),
            )
        } finally {
            logger.detachAppender(appender)
            logger.level = previousLevel
        }

        assertNull(TenantContext.get())
        assertTrue(appender.list.isNotEmpty())
        appender.list.forEach { event ->
            listOf("3.8925", "11.5114", CHAT_ID.toString(), personal, "Marie", "Ngo").forEach { secret ->
                assertFalse(event.formattedMessage.contains(secret), event.formattedMessage)
            }
        }
    }

    @Test
    fun `AC8 - annuler clears the position selection, then the photo selection, then the onboarding draft, and replies the idle copy when all are empty`() {
        val selectionCancelled = ChatReply.one(
            ChatMessage(
                OnboardingCopy.POSITION_CANCELLED,
                listOf(ChatButton(OnboardingCopy.CAPTURER_POSITION, action = OnboardingActions.POSITION)),
            ),
        )
        val photoCancelled = OnboardingCopy.photoUploadCancelled()
        val draftCancelled = ChatReply.one(
            ChatMessage(
                OnboardingCopy.cancelled("Location · Appartement · Yaoundé — Bastos"),
                listOf(ChatButton(OnboardingCopy.AJOUTER_UN_BIEN, action = OnboardingActions.START)),
            ),
        )
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(selectionCancelled).whenever(positionService).cancelCommand(AGENT_ID)
        doReturn(photoCancelled).whenever(photoUploadService).cancelCommand(AGENT_ID)
        doReturn(draftCancelled).whenever(conversation).cancel(AGENT_ID)

        val reply = command.replyTo(message("/annuler"))

        assertEquals(
            TelegramOnboardingMapping.toReply(
                ChatReply(
                    selectionCancelled.messages + photoCancelled.messages + draftCancelled.messages,
                ),
            ),
            reply,
        )
        verify(positionService).cancelCommand(AGENT_ID)
        verify(photoUploadService).cancelCommand(AGENT_ID)
        verify(conversation).cancel(AGENT_ID)
        val order = inOrder(positionService, photoUploadService, conversation)
        order.verify(positionService).cancelCommand(AGENT_ID)
        order.verify(photoUploadService).cancelCommand(AGENT_ID)
        order.verify(conversation).cancel(AGENT_ID)
        assertNull(TenantContext.get())

        doReturn(null).whenever(positionService).cancelCommand(AGENT_ID)
        doReturn(null).whenever(photoUploadService).cancelCommand(AGENT_ID)
        doReturn(ChatReply(emptyList())).whenever(conversation).cancel(AGENT_ID)
        doReturn(OnboardingCopy.nothingToCancel()).whenever(conversation).nothingToCancel(AGENT_ID)
        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.nothingToCancel()),
            command.replyTo(message("/annuler")),
        )
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC1 - mandates in a linked private chat runs in its tenant context and clears it`() {
        val reply = OnboardingCopy.mandatesList(
            3,
            1,
            1,
            listOf(ChatButton("🔑 n° 203 · 150K · Étienne · Bastos", url = "https://npc.example/mandates/203")),
        )
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doAnswer {
            assertEquals(TENANT_ID, TenantContext.get())
            assertEquals(AGENT_ID, it.getArgument<Long>(0))
            reply
        }.whenever(mandateListService).start(AGENT_ID)

        val response = command.replyTo(message("/mandates"))

        assertEquals(TelegramOnboardingMapping.toReply(reply), response)
        assertEquals("https://npc.example/mandates/203", response?.messages?.single()?.buttons?.single()?.url)
        verify(tenantSession).reopen()
        verify(mandateListService).start(AGENT_ID)
        verifyNoInteractions(conversation, positionService, photoUploadService)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC8 - mandates in a group or unlinked chat is refused like photos and creates nothing`() {
        val group = command.replyTo(message("/mandates", type = "group"))
        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.group(BOT_USERNAME)), group)
        assertEquals("https://t.me/$BOT_USERNAME", group?.messages?.single()?.buttons?.single()?.url)

        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)
        val unlinked = command.replyTo(message("/mandates"))
        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked()), unlinked)

        verifyNoInteractions(mandateListService, conversation, positionService, photoUploadService, tenantSession)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC1 - mandates is matched case-insensitively with an optional bot suffix`() {
        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)

        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked()),
            command.replyTo(message("  /MANDATES@$BOT_USERNAME  ")),
        )
        verify(telegramService).findByChatId(CHAT_ID)
        verifyNoInteractions(mandateListService)
    }

    @Test
    fun `AC8 - a mandates failure replies unavailable and logs no personal data`() {
        val personal = "Marie Ngo marie.ngo@example.test +237690000042"
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doThrow(RuntimeException("boom $personal")).whenever(mandateListService).start(AGENT_ID)
        doReturn(OnboardingCopy.unavailable()).whenever(conversation).unavailable()
        val logger = LoggerFactory.getLogger(OnboardingTelegramCommand::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            assertEquals(
                TelegramOnboardingMapping.toReply(OnboardingCopy.unavailable()),
                command.replyTo(message("/mandates")),
            )
        } finally {
            logger.detachAppender(appender)
        }

        assertNull(TenantContext.get())
        assertTrue(
            appender.list.any {
                it.formattedMessage == ">>> Onboarding TELEGRAM_COMMAND action=MANDATES outcome=UNAVAILABLE"
            },
        )
        appender.list.forEach { event ->
            listOf(CHAT_ID.toString(), personal, "Marie", "Ngo", "marie.ngo@example.test").forEach { secret ->
                assertFalse(event.formattedMessage.contains(secret), event.formattedMessage)
            }
        }
    }
}
