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
 * Tells the listing's agent (B) where a buyer-signed offer was handed ([handedOff]): straight to the owner, or to B
 * when a handoff check failed. Also tells him a forwarded offer was withdrawn by the buyer's agent ([withdrawn]).
 * Over Telegram when his chat is linked ([OfferForwardedBotlet] / [OfferWithdrawnBotlet]), by e-mail otherwise
 * ([OfferForwardedMailet] / [OfferWithdrawnMailet]).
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

    /**
     * Returns whether B was told: the listing always has an agent. [toOwner] says where the offer went, so B reads
     * whether it reached the owner or still awaits his transmission.
     */
    fun handedOff(offer: OfferEntity, toOwner: Boolean): Boolean {
        val agent = offer.listing.agent
        val buyer = customerService.findById(offer.mandate.customerId)

        val chatId = telegramService.chatId(agent.id!!)
        if (chatId == null) {
            mailet.send(offer, buyer, agent, toOwner)
            return true
        }

        try {
            botlet.send(offer, buyer, agent, chatId, toOwner)
        } catch (ex: Exception) {
            // Any transport failure falls back, not only TelegramException: B is never left uninformed
            LOGGER.warn("Telegram offer handoff notification failed for Offer#${offer.id}, falling back to e-mail", ex)
            mailet.send(offer, buyer, agent, toOwner)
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
