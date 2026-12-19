package com.wutsi.ndopify.match.server.service

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.match.server.bot.MatchInterestBotlet
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.match.server.mail.MatchInterestMailet
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

/**
 * Nudges an agent that its customer liked listings on their public pages that still have no visit, listing every
 * still-pending liked listing of the search: over Telegram when #135's link gives it a chat
 * ([MatchInterestBotlet]), by e-mail otherwise ([MatchInterestMailet]).
 *
 * The e-mail is also the fallback of a failed Telegram send (a blocked bot, a deleted chat, Telegram down), so that the
 * agent always hears it. The failure is logged without the bot token nor the Telegram URL. [send] returns false only
 * when the agent has no channel at all (no chat, no e-mail): there is nothing to retry then. When both channels fail,
 * it throws, and the caller leaves the search's matches unmarked for the next run.
 */
@Service
class MatchInterestNotifier(
    private val botlet: MatchInterestBotlet,
    private val mailet: MatchInterestMailet,
    private val telegramService: AgentTelegramService,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(MatchInterestNotifier::class.java)
    }

    /** True when the agent was reached (Telegram or e-mail), false when it has no channel at all. */
    fun send(matches: List<MatchEntity>, customer: CustomerEntity, agent: AgentEntity): Boolean {
        val chatId = telegramService.chatId(agent.id!!)
        if (chatId != null) {
            try {
                botlet.send(matches, customer, agent, chatId)
                return true
            } catch (ex: Exception) {
                // Any transport failure falls back, not only TelegramException: the agent must learn it
                val fallback = if (agent.party.email.isBlank()) "no e-mail channel" else "falling back to e-mail"
                LOGGER.warn(
                    "Telegram interest nudge failed for Mandate#${matches.first().mandate.id}, $fallback",
                    ex,
                )
            }
        }

        if (agent.party.email.isBlank()) {
            return false
        }
        mailet.send(matches, customer, agent)
        return true
    }
}
