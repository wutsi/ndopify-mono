package com.wutsi.ndopify.mandate.server.bot

import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.WutsiException
import com.wutsi.ndopify.mandate.server.domain.AssignmentEntity
import com.wutsi.ndopify.mandate.server.service.AnswerChannel
import com.wutsi.ndopify.mandate.server.service.AssignmentService
import com.wutsi.ndopify.platform.logger.KVLogger
import com.wutsi.ndopify.platform.telegram.TelegramCallbackHandler
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.telegram.model.TelegramCallbackQuery
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.platform.tenant.jpa.TenantSessionScope
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

/**
 * Answers an assignment from the chat: the tap on `Accepter` / `Refuser` accepts or declines the assignment through the
 * agent-scoped entry points of [AssignmentService], then edits the assignment's message with the outcome.
 *
 * The bot has no JWT and no `X-Tenant-ID`: the chat id names #135's global link, whose row gives the tenant the action
 * runs in and the agent it runs for. A tap therefore only ever answers the assignment of that agent, in that tenant, and a
 * wrong chat id, an unknown assignment or another agent's assignment changes nothing and reveals nothing: the toast is the
 * same generic one, and the message isn't edited.
 *
 * No exception escapes [handle] (the webhook answers 200 whatever happens); a failing edit never undoes the
 * transition, and the toast is answered once per tap.
 *
 * Each tap of a linked chat logs one line, `>>> Assignment#<id> - TELEGRAM_CALLBACK action=… agent_id=… outcome=…`
 * (`ACCEPTED`, `DECLINED`, `UNAVAILABLE`, `REFUSED:<code>` or `FAILED`); the others log a DEBUG
 * `TELEGRAM_CALLBACK_IGNORED`. The chat id is never logged. Only `telegram_action` / `telegram_outcome` go to the
 * request's [KVLogger]: [AssignmentService] adds the assignment's fields to the same logger.
 */
@Service
class TelegramAssignmentCallbackHandler(
    private val client: TelegramClient,
    private val telegramService: AgentTelegramService,
    private val service: AssignmentService,
    private val tenantService: TenantService,
    private val tenantSession: TenantSessionScope,
    private val logger: KVLogger,
) : TelegramCallbackHandler {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(TelegramAssignmentCallbackHandler::class.java)

        const val ACCEPTED = "Mandat accepté."
        const val DECLINED = "Mandat refusé."
        const val UNAVAILABLE = "Ce mandat n'est plus disponible."
        const val FAILED = "Action impossible."
        const val SEE_MANDATE = "Voir le mandat"
    }

    override fun handles(data: String?): Boolean = TelegramAssignmentCallback.parse(data) != null

    override fun handle(callback: TelegramCallbackQuery) {
        var toast = FAILED
        var call: TelegramAssignmentCallback.Call? = null
        var agentId: Long? = null
        var outcome = "FAILED"
        try {
            call = TelegramAssignmentCallback.parse(callback.data) ?: return ignored(null, "UNPARSEABLE")
            val chatId = callback.message?.chat?.id ?: return ignored(call, "NO_CHAT")
            val link = telegramService.findByChatId(chatId) ?: return ignored(call, "NO_LINK")
            agentId = link.agentId
            // The link is global; the request's session was opened before its tenant was known
            TenantContext.set(link.tenantId)
            tenantSession.reopen()

            when (call.action) {
                TelegramAssignmentCallback.Action.ACCEPT -> {
                    val accepted = service.acceptForAgent(link.agentId, call.assignmentId, AnswerChannel.TELEGRAM)
                    toast = ACCEPTED
                    outcome = "ACCEPTED"
                    edit(callback, toast, mandateButtons(link.tenantId, accepted))
                }

                TelegramAssignmentCallback.Action.DECLINE -> {
                    service.declineForAgent(link.agentId, call.assignmentId, AnswerChannel.TELEGRAM)
                    toast = DECLINED
                    outcome = "DECLINED"
                    edit(callback, toast)
                }
            }
        } catch (ex: ConflictException) {
            // Expired, already answered, mandate cancelled: the assignment's buttons go, nothing changes
            toast = UNAVAILABLE
            outcome = "UNAVAILABLE"
            edit(callback, toast)
        } catch (ex: WutsiException) {
            // 404 / 403: changing or editing anything would reveal that the assignment exists
            outcome = "REFUSED:${ex.error.code}"
            LOGGER.warn("Telegram callback refused: ${ex.error.code}")
        } catch (ex: Exception) {
            // The link lookup, the session, the transition: logged and contained, so the webhook answers 200
            LOGGER.error("Telegram callback failed", ex)
        } finally {
            if (call != null && agentId != null) {
                logOutcome(call, agentId, outcome)
            }
            answer(callback, toast)
            TenantContext.remove()
        }
    }

    private fun logOutcome(call: TelegramAssignmentCallback.Call, agentId: Long, outcome: String) {
        LOGGER.info(
            ">>> Assignment#${call.assignmentId} - TELEGRAM_CALLBACK action=${call.action} agent_id=$agentId " +
                "outcome=$outcome",
        )
        logger.add("telegram_action", call.action.name)
        logger.add("telegram_outcome", outcome)
    }

    // Nothing to answer for: the data isn't ours, or the chat isn't linked. Never the data, nor the chat id
    private fun ignored(call: TelegramAssignmentCallback.Call?, reason: String) {
        val prefix = call?.let { "Assignment#${it.assignmentId} - " } ?: ""
        LOGGER.debug(">>> ${prefix}TELEGRAM_CALLBACK_IGNORED reason=$reason")
    }

    // A failing toast is only logged: the webhook answers 200, and Telegram must not retry the update forever
    private fun answer(callback: TelegramCallbackQuery, toast: String) {
        try {
            client.answerCallbackQuery(callback.id, toast)
        } catch (ex: Exception) {
            LOGGER.warn("Unable to answer Telegram callback ${callback.id}", ex)
        }
    }

    // A deleted message must not undo the transition
    private fun edit(callback: TelegramCallbackQuery, outcome: String, buttons: List<TelegramButton> = emptyList()) {
        val message = callback.message ?: return
        try {
            client.editMessageText(
                message.chat.id,
                message.messageId,
                listOfNotNull(message.text, outcome).joinToString("\n\n"),
                buttons,
            )
        } catch (ex: Exception) {
            LOGGER.warn("Unable to edit Telegram message ${message.messageId}", ex)
        }
    }

    /** One `Voir le mandat` button to the tenant's mandate page, or none without a `partnerCentralUrl`. */
    private fun mandateButtons(tenantId: Long, accepted: AssignmentEntity): List<TelegramButton> =
        tenantService.findById(tenantId).partnerCentralUrl
            ?.takeIf { it.isNotBlank() }
            ?.removeSuffix("/")
            ?.let { url -> listOf(TelegramButton(SEE_MANDATE, url = "$url/mandates/${accepted.mandate.id}")) }
            ?: emptyList()
}
