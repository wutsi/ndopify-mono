package com.wutsi.ndopify.onboarding.server.telegram

import com.wutsi.ndopify.agent.server.domain.AgentTelegramEntity
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.service.OnboardingConversationService
import com.wutsi.ndopify.platform.telegram.TelegramCommand
import com.wutsi.ndopify.platform.telegram.TelegramReply
import com.wutsi.ndopify.platform.telegram.model.TelegramMessage
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.platform.tenant.jpa.TenantSessionScope
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

/**
 * The Telegram entry point of the rental onboarding conversation: `/ajouter` (also `/ajouter@<bot>`, case-insensitive)
 * and the plain-text answers of a linked chat.
 *
 * The webhook carries no tenant: `/ajouter` refuses a group chat with the private-chat link before any lookup, tells
 * an unlinked chat how to link without naming a tenant, and otherwise runs [OnboardingConversationService.start] in
 * the chat link's tenant (set in [TenantContext], session reopened). A plain-text answer is never consumed in a group
 * chat or for an unlinked chat (it returns null, so the update handler answers `OK`); a linked chat runs
 * [OnboardingConversationService.onText] in the link's tenant and leaves a null reply unconsumed.
 *
 * Every failure is contained and answered with [OnboardingConversationService.unavailable]; logs carry only the
 * action and outcome, never the chat id, message text, owner data or token. [TenantContext] is always removed.
 */
@Component
class OnboardingTelegramCommand(
    private val conversation: OnboardingConversationService,
    private val telegramService: AgentTelegramService,
    private val tenantSession: TenantSessionScope,
    @Value("\${ndopify.telegram.username}") private val botUsername: String,
) : TelegramCommand {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OnboardingTelegramCommand::class.java)
        private const val ADD_COMMAND = "/ajouter"
        private const val PRIVATE_CHAT = "private"
        private const val ACTION_ADD = "AJOUTER"
        private const val ACTION_TEXT = "TEXT"
        private val WHITESPACE = Regex("\\s+")
    }

    override fun replyTo(message: TelegramMessage): TelegramReply? {
        val text = message.text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val head = text.split(WHITESPACE, limit = 2)[0].lowercase()
        if (head.startsWith("/")) {
            if (head != ADD_COMMAND && !head.startsWith("$ADD_COMMAND@")) {
                return null
            }
            return start(message)
        }
        return plainText(message, text)
    }

    private fun start(message: TelegramMessage): TelegramReply {
        if (message.chat.type != PRIVATE_CHAT) {
            return TelegramOnboardingMapping.toReply(OnboardingCopy.group(botUsername))
        }
        return try {
            val link = telegramService.findByChatId(message.chat.id)
            if (link == null) {
                TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked())
            } else {
                TelegramOnboardingMapping.toReply(inTenant(link) { conversation.start(link.agentId) })
            }
        } catch (ex: Exception) {
            logOutcome(ACTION_ADD, "UNAVAILABLE")
            TelegramOnboardingMapping.toReply(conversation.unavailable())
        }
    }

    private fun plainText(message: TelegramMessage, text: String): TelegramReply? {
        if (message.chat.type != PRIVATE_CHAT) {
            return null
        }
        return try {
            val link = telegramService.findByChatId(message.chat.id) ?: return null
            val reply = inTenant(link) { conversation.onText(link.agentId, text) } ?: return null
            TelegramOnboardingMapping.toReply(reply)
        } catch (ex: Exception) {
            logOutcome(ACTION_TEXT, "UNAVAILABLE")
            TelegramOnboardingMapping.toReply(conversation.unavailable())
        }
    }

    private fun <T> inTenant(link: AgentTelegramEntity, call: () -> T): T {
        try {
            TenantContext.set(link.tenantId)
            tenantSession.reopen()
            return call()
        } finally {
            TenantContext.remove()
        }
    }

    // Outcome only: never the chat id, the message text or owner data
    private fun logOutcome(action: String, outcome: String) {
        LOGGER.warn(">>> Onboarding TELEGRAM_COMMAND action=$action outcome=$outcome")
    }
}
