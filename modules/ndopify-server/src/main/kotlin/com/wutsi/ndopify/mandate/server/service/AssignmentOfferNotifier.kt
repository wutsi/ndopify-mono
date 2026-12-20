package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.mandate.server.bot.MandateOfferBotlet
import com.wutsi.ndopify.mandate.server.domain.AssignmentEntity
import com.wutsi.ndopify.mandate.server.mail.MandateOfferMailet
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

/**
 * Tells an agent about the mandate it's offered: over Telegram when #135's link gives it a chat, by e-mail otherwise.
 *
 * The e-mail is also the fallback of a failed Telegram send (a blocked bot, a deleted chat, Telegram down), so that
 * an assignment is never lost. The failure is logged without the bot token nor the Telegram URL. No retry, no delivery
 * tracking: the assignment's own deadline and re-dispatch are the only safety net.
 *
 * Each delivery logs `OFFER_SENT channel=telegram|email|email_fallback` (`email`: the agent has no chat;
 * `email_fallback`: Telegram failed), never the chat id.
 */
@Service
class AssignmentOfferNotifier(
    private val botlet: MandateOfferBotlet,
    private val mailet: MandateOfferMailet,
    private val telegramService: AgentTelegramService,
    private val log: AssignmentLog,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(AssignmentOfferNotifier::class.java)
    }

    fun send(assignment: AssignmentEntity, agent: AgentEntity) {
        val chatId = telegramService.chatId(agent.id!!)
        if (chatId == null) {
            mailet.send(assignment, agent)
            sent(assignment, agent, "email")
            return
        }

        try {
            botlet.send(assignment, agent, chatId)
        } catch (ex: Exception) {
            // Any transport failure falls back, not only TelegramException: an assignment is never lost
            LOGGER.warn("Telegram offer failed for Assignment#${assignment.id}, falling back to e-mail", ex)
            mailet.send(assignment, agent)
            sent(assignment, agent, "email_fallback")
            return
        }
        sent(assignment, agent, "telegram")
    }

    // The listener's logger already has assignment_id
    private fun sent(assignment: AssignmentEntity, agent: AgentEntity, channel: String) {
        log.info(assignment, "OFFER_SENT", mapOf("agent_id" to agent.id, "channel" to channel))
    }
}
