package com.wutsi.ndopify.onboarding.server.telegram

import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.service.MandateListService
import com.wutsi.ndopify.onboarding.server.service.OnboardingConversationService
import com.wutsi.ndopify.onboarding.server.service.PhotoUploadService
import com.wutsi.ndopify.onboarding.server.service.PositionCaptureService
import com.wutsi.ndopify.platform.logger.KVLogger
import com.wutsi.ndopify.platform.telegram.TelegramCallbackHandler
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.TelegramOutgoing
import com.wutsi.ndopify.platform.telegram.model.TelegramCallbackQuery
import com.wutsi.ndopify.platform.telegram.model.TelegramMessage
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.platform.tenant.jpa.TenantSessionScope
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

/**
 * Answers the taps on the onboarding conversation's, the position capture's, the photo upload's and the
 * open-mandates list's inline buttons (`onb:` callback data): runs a position action (`position`, `position-cancel`,
 * `position-listing:<id>`) through [PositionCaptureService.onAction] with [TELEGRAM_CAPABILITIES], a photo-upload
 * action (`photo-upload`, `photo-upload-cancel`, `photo-upload-listing:<id>`) through [PhotoUploadService.onAction],
 * a mandate action (`mandates:<page>`) through [MandateListService.onAction], and any other action through
 * [OnboardingConversationService.onAction], in the chat link's tenant (set in [TenantContext], session reopened);
 * answers the callback with an empty toast, edits the tapped message with [TelegramOnboardingMapping.editedMessage]
 * to append the `Réponse : <label>` line when the action answered a question and to remove its keyboard, keeping the
 * bold entities on the question, then sends each mapped reply message with its buttons and bold entities.
 *
 * When the reply is in place ([ChatReply.inPlace], a water or electricity toggle or a mandate page tap), the tapped
 * message is instead replaced with the reply's single mapped message via [TelegramOnboardingMapping.toOutgoing] —
 * its text, its buttons with the new ticks or mandate rows and its bold entities — no answer line is appended and
 * nothing else is sent; a channel that cannot edit would send it as a new message. A failing in-place edit is only
 * logged (warn): the saved toggle or page stays, the outcome is `OK` and the callback is still answered with the
 * empty toast, never [FAILED].
 *
 * A forged, unparseable, chatless, non-private or unlinked callback changes nothing and sends nothing: it is answered
 * once with the generic [FAILED] toast so Telegram stops the spinner. A non-START action without a draft or selection
 * (null reply), including a forged or foreign listing choice, `resume`, `restart` or `cancel` from another chat or
 * with no draft, is ignored the same way. An expired draft or selection answers with the expired reply on the normal
 * send path. A failing confirmation replies with [OnboardingConversationService.confirmFailed]; any other failure
 * replies with [OnboardingConversationService.unavailable] on the same edit/answer/send path. A utility or invalid tap
 * carries no answer line and only removes the keyboard; position, photo-upload and mandate actions carry no answer
 * line either, so they only remove the keyboard or edit in place. A failing edit is only logged and never undoes the
 * state or
 * blocks sending the reply. The message text and answer line are never logged. No exception escapes [handle], the
 * callback is answered once, and [TenantContext] is always removed.
 *
 * Every tap logs one line, `>>> Onboarding TELEGRAM_CALLBACK action=… agent_id=… outcome=…`, and adds only
 * `telegram_action` / `telegram_outcome` to the request's [KVLogger] (`OK`, `CONFIRM_FAILED`, `UNAVAILABLE`,
 * `IGNORED:<reason>` or `FAILED`); the chat id, message text, answer line, coordinates, owner data and token are
 * never logged.
 */
@Service
class OnboardingTelegramCallbackHandler(
    private val conversation: OnboardingConversationService,
    private val positionService: PositionCaptureService,
    private val photoUploadService: PhotoUploadService,
    private val mandateListService: MandateListService,
    private val telegramService: AgentTelegramService,
    private val tenantSession: TenantSessionScope,
    private val client: TelegramClient,
    private val logger: KVLogger,
) : TelegramCallbackHandler {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OnboardingTelegramCallbackHandler::class.java)
        const val FAILED = "Action impossible."
        private const val PRIVATE_CHAT = "private"
        private const val UNKNOWN = "UNKNOWN"
    }

    override fun handles(data: String?): Boolean = data?.startsWith(TelegramOnboardingMapping.PREFIX) == true

    override fun handle(callback: TelegramCallbackQuery) {
        val action = TelegramOnboardingMapping.parseAction(callback.data)
        var agentId: Long? = null
        var outcome = "FAILED"
        var answered = false
        try {
            if (action == null) {
                outcome = "IGNORED:UNPARSEABLE"
                return
            }
            val message = callback.message
            val chat = message?.chat
            if (message == null || chat == null) {
                outcome = "IGNORED:NO_CHAT"
                return
            }
            if (chat.type != PRIVATE_CHAT) {
                outcome = "IGNORED:NOT_PRIVATE"
                return
            }
            val link = telegramService.findByChatId(chat.id)
            if (link == null) {
                outcome = "IGNORED:NO_LINK"
                return
            }
            agentId = link.agentId
            // The link is global; the request's session was opened before its tenant was known
            TenantContext.set(link.tenantId)
            tenantSession.reopen()

            val positionAction = OnboardingActions.isPosition(action)
            val photoAction = OnboardingActions.isPhotoUpload(action)
            val mandatesAction = OnboardingActions.isMandates(action)
            val reply: ChatReply? = try {
                val result = when {
                    positionAction -> positionService.onAction(link.agentId, action, TELEGRAM_CAPABILITIES)
                    photoAction -> photoUploadService.onAction(link.agentId, action)
                    mandatesAction -> mandateListService.onAction(link.agentId, action)
                    else -> conversation.onAction(link.agentId, action)
                }
                outcome = "OK"
                result
            } catch (ex: Exception) {
                if (action == OnboardingActions.CONFIRM) {
                    outcome = "CONFIRM_FAILED"
                    conversation.confirmFailed()
                } else {
                    outcome = "UNAVAILABLE"
                    conversation.unavailable()
                }
            }
            if (reply == null) {
                outcome = if (positionAction || photoAction || mandatesAction) {
                    "IGNORED:NO_ACTION"
                } else {
                    "IGNORED:NO_DRAFT"
                }
                return
            }

            if (reply.inPlace) {
                val outgoing = TelegramOnboardingMapping.toOutgoing(reply.messages.single())
                answered = true
                answer(callback, "")
                editInPlace(message, outgoing)
            } else {
                val mapped = TelegramOnboardingMapping.toReply(reply)
                answered = true
                answer(callback, "")
                editTappedMessage(message, reply.answerLine)
                mapped.messages.forEach { outgoing ->
                    client.sendMessage(chat.id, outgoing.text, outgoing.buttons, outgoing.entities)
                }
            }
        } catch (ex: Exception) {
            // The link lookup, the session, the transition, the sends: logged and contained so the webhook answers 200
            outcome = "FAILED"
        } finally {
            try {
                try {
                    logOutcome(action, agentId, outcome)
                } catch (ex: Exception) {
                    // A failing KV logger must not escape handle nor skip answering and tenant cleanup
                }
                if (!answered) {
                    answer(callback, FAILED)
                }
            } finally {
                TenantContext.remove()
            }
        }
    }

    private fun logOutcome(action: String?, agentId: Long?, outcome: String) {
        val actionName = action ?: UNKNOWN
        LOGGER.info(
            ">>> Onboarding TELEGRAM_CALLBACK action={} agent_id={} outcome={}",
            actionName,
            agentId ?: "-",
            outcome,
        )
        logger.add("telegram_action", actionName)
        logger.add("telegram_outcome", outcome)
    }

    // A failing toast is only logged: the webhook answers 200, and Telegram must not retry the update forever
    private fun answer(callback: TelegramCallbackQuery, toast: String) {
        try {
            client.answerCallbackQuery(callback.id, toast)
        } catch (ex: Exception) {
            LOGGER.warn("Unable to answer Telegram callback {}", callback.id)
        }
    }

    // A deleted message or a failing edit must not undo the state nor block sending the reply
    private fun editTappedMessage(message: TelegramMessage, answerLine: String?) {
        try {
            val edited = TelegramOnboardingMapping.editedMessage(message, answerLine)
            client.editMessageText(message.chat.id, message.messageId, edited.text, emptyList(), edited.entities)
        } catch (ex: Exception) {
            LOGGER.warn("Unable to edit Telegram message {}", message.messageId)
        }
    }

    // A deleted message or a failing edit only logs: the toggle is already saved and the outcome stays OK
    private fun editInPlace(message: TelegramMessage, outgoing: TelegramOutgoing) {
        try {
            client.editMessageText(message.chat.id, message.messageId, outgoing.text, outgoing.buttons, outgoing.entities)
        } catch (ex: Exception) {
            LOGGER.warn("Unable to edit Telegram message {}", message.messageId)
        }
    }
}
