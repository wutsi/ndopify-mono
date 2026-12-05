package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.offer.server.bot.OfferAnsweredBotlet
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.event.OfferAnswerOutcome
import com.wutsi.ndopify.offer.server.mail.OfferAnsweredMailet
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

/**
 * Tells the search mandate's agent how the buyer answered its offer — signed, refused, or let the deadline pass: over
 * Telegram when its chat is linked ([OfferAnsweredBotlet]), by e-mail otherwise ([OfferAnsweredMailet]).
 *
 * The e-mail is also the fallback of any failed Telegram send (a blocked bot, a deleted chat, Telegram down), so the
 * agent always hears the outcome. The failure is logged with the offer's id only: no token, URL nor buyer data.
 */
@Service
class OfferAnsweredNotifier(
    private val botlet: OfferAnsweredBotlet,
    private val mailet: OfferAnsweredMailet,
    private val telegramService: AgentTelegramService,
    private val agentService: AgentService,
    private val customerService: CustomerService,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OfferAnsweredNotifier::class.java)
    }

    /** Returns whether the agent was told: false only for a mandate without agent. */
    fun send(offer: OfferEntity, outcome: OfferAnswerOutcome): Boolean {
        val mandate = offer.mandate
        val agent = mandate.agentId?.let { agentId -> agentService.findByIdOrNull(agentId) } ?: return false
        val customer = customerService.findById(mandate.customerId)

        val chatId = telegramService.chatId(agent.id!!)
        if (chatId == null) {
            mailet.send(offer, outcome, customer, agent)
            return true
        }

        try {
            botlet.send(offer, outcome, customer, agent, chatId)
        } catch (ex: Exception) {
            // Any transport failure falls back, not only TelegramException: the agent is never left uninformed
            LOGGER.warn("Telegram offer answered notification failed for Offer#${offer.id}, falling back to e-mail", ex)
            mailet.send(offer, outcome, customer, agent)
        }
        return true
    }
}
