package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.offer.server.bot.OfferForwardedBotlet
import com.wutsi.ndopify.offer.server.bot.OfferWithdrawnBotlet
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.mail.OfferForwardedMailet
import com.wutsi.ndopify.offer.server.mail.OfferWithdrawnMailet
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

/**
 * Tells the listing's agent (B) that a forwarded offer reached him ([forwarded]) or was withdrawn by the buyer's agent
 * ([withdrawn]): over Telegram when his chat is linked ([OfferForwardedBotlet] / [OfferWithdrawnBotlet]), by e-mail
 * otherwise ([OfferForwardedMailet] / [OfferWithdrawnMailet]).
 *
 * The e-mail is also the fallback of any failed Telegram send (a blocked bot, a deleted chat, Telegram down), so B
 * always hears of the offer. The failure is logged with the offer's id only: no token, URL nor buyer data.
 */
@Service
class OfferHandoffNotifier(
    private val botlet: OfferForwardedBotlet,
    private val mailet: OfferForwardedMailet,
    private val withdrawnBotlet: OfferWithdrawnBotlet,
    private val withdrawnMailet: OfferWithdrawnMailet,
    private val telegramService: AgentTelegramService,
    private val customerService: CustomerService,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OfferHandoffNotifier::class.java)
    }

    /** Returns whether B was told: the listing always has an agent. */
    fun forwarded(offer: OfferEntity): Boolean {
        val agent = offer.listing.agent
        val buyer = customerService.findById(offer.mandate.customerId)

        val chatId = telegramService.chatId(agent.id!!)
        if (chatId == null) {
            mailet.send(offer, buyer, agent)
            return true
        }

        try {
            botlet.send(offer, buyer, agent, chatId)
        } catch (ex: Exception) {
            // Any transport failure falls back, not only TelegramException: B is never left uninformed
            LOGGER.warn("Telegram offer forwarded notification failed for Offer#${offer.id}, falling back to e-mail", ex)
            mailet.send(offer, buyer, agent)
        }
        return true
    }

    /** Tells B the buyer's agent withdrew the forwarded offer, over the same channel: the listing always has an agent. */
    fun withdrawn(offer: OfferEntity): Boolean {
        val agent = offer.listing.agent

        val chatId = telegramService.chatId(agent.id!!)
        if (chatId == null) {
            withdrawnMailet.send(offer, agent)
            return true
        }

        try {
            withdrawnBotlet.send(offer, agent, chatId)
        } catch (ex: Exception) {
            LOGGER.warn("Telegram offer withdrawn notification failed for Offer#${offer.id}, falling back to e-mail", ex)
            withdrawnMailet.send(offer, agent)
        }
        return true
    }
}
