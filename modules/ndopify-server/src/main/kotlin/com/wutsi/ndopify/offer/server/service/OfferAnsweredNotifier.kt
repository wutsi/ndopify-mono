package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.offer.server.bot.OfferAnsweredBotlet
import com.wutsi.ndopify.offer.server.domain.OfferAnswerSide
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.event.OfferAnswerOutcome
import com.wutsi.ndopify.offer.server.event.OfferAnsweredOutcome
import com.wutsi.ndopify.offer.server.mail.OfferAnsweredMailet
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

/**
 * Tells the agent(s) how an offer was answered. The buyer's outcome goes to the search mandate's agent (A), as #515; the
 * owner's outcome goes to A and to the listing's agent (B), told once when they are the same agent, except a refusal B
 * relayed — B declared it, only A hears it then.
 *
 * Each agent gets Telegram when its chat is linked ([OfferAnsweredBotlet]), by e-mail otherwise ([OfferAnsweredMailet]);
 * the e-mail is also the fallback of any failed Telegram send. [OfferAnswerSide] picks the copy and the link, so no side
 * ever sees the other's data. The failure is logged with the offer's id only: no token, URL, figure nor buyer data.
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

    /** Returns whether at least one agent was told: false for a buyer outcome on a mandate without agent. */
    fun send(offer: OfferEntity, outcome: OfferAnsweredOutcome, relayed: Boolean = false): Boolean {
        val customer = customerService.findById(offer.mandate.customerId)
        val searchAgent = offer.mandate.agentId?.let { agentId -> agentService.findByIdOrNull(agentId) }

        if (outcome is OfferAnswerOutcome) {
            // #515: the agent who made the offer hears his buyer's answer
            return searchAgent?.let { agent -> tell(offer, outcome, customer, agent, OfferAnswerSide.SEARCH) } ?: false
        }

        // The owner's answer: A and B, deduplicated; B declared a relayed refusal, so only A hears it
        var told = false
        searchAgent?.let { agent ->
            told = tell(offer, outcome, customer, agent, OfferAnswerSide.SEARCH, relayed)
        }
        val listingAgent = offer.listing.agent
        if (!relayed && listingAgent.id != searchAgent?.id) {
            told = tell(offer, outcome, customer, listingAgent, OfferAnswerSide.LISTING) || told
        }
        return told
    }

    private fun tell(
        offer: OfferEntity,
        outcome: OfferAnsweredOutcome,
        customer: CustomerEntity,
        agent: AgentEntity,
        side: OfferAnswerSide,
        relayed: Boolean = false,
    ): Boolean {
        val chatId = telegramService.chatId(agent.id!!)
        if (chatId == null) {
            mailet.send(offer, outcome, customer, agent, side, relayed)
            return true
        }

        try {
            botlet.send(offer, outcome, customer, agent, chatId, side, relayed)
        } catch (ex: Exception) {
            // Any transport failure falls back, not only TelegramException: the agent is never left uninformed
            LOGGER.warn("Telegram offer answered notification failed for Offer#${offer.id}, falling back to e-mail", ex)
            mailet.send(offer, outcome, customer, agent, side, relayed)
        }
        return true
    }
}
