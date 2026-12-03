package com.wutsi.ndopify.match.server.service

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.match.server.bot.MatchAutoProposedBotlet
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.match.server.mail.MatchAutoProposedMailet
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

/**
 * Tells the search agent that its own inventory was just proposed to its customer, without it acting: over Telegram
 * when #135's link gives it a chat ([MatchAutoProposedBotlet]), by e-mail otherwise ([MatchAutoProposedMailet]).
 *
 * The e-mail is also the fallback of a failed Telegram send (a blocked bot, a deleted chat, Telegram down), so that the
 * agent always hears the proposal. The failure is logged without the bot token, the Telegram URL nor the customer.
 */
@Service
class MatchAutoProposedNotifier(
    private val botlet: MatchAutoProposedBotlet,
    private val mailet: MatchAutoProposedMailet,
    private val telegramService: AgentTelegramService,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(MatchAutoProposedNotifier::class.java)
    }

    fun send(matches: List<MatchEntity>, customer: CustomerEntity, agent: AgentEntity) {
        val chatId = telegramService.chatId(agent.id!!)
        if (chatId == null) {
            mailet.send(matches, customer, agent)
            return
        }

        try {
            botlet.send(matches, customer, agent, chatId)
        } catch (ex: Exception) {
            // Any transport failure falls back, not only TelegramException: the agent is never left uninformed
            LOGGER.warn("Telegram auto-proposal notification failed for Mandate#${matches.first().mandate.id}", ex)
            mailet.send(matches, customer, agent)
        }
    }
}
