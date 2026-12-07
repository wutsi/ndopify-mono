package com.wutsi.ndopify.offer.server.bot

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.listing.server.bot.ListingTelegramLabels
import com.wutsi.ndopify.listing.server.bot.ListingTelegramSender
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import org.springframework.stereotype.Service

/**
 * Tells the listing's agent (B) over Telegram that the buyer's agent withdrew a forwarded offer: one line naming the
 * offer's number and the property's title ([ListingTelegramLabels.title], without its price). Never a figure, a
 * document nor the buyer's contact. No button: a withdrawn offer is no longer on B's page.
 *
 * Telegram refusing the message throws: the notifier then falls back to the e-mail (`OfferWithdrawnMailet`).
 */
@Service
class OfferWithdrawnBotlet(
    private val labels: ListingTelegramLabels,
    private val sender: ListingTelegramSender,
) {
    fun send(offer: OfferEntity, agent: AgentEntity, chatId: Long) {
        sender.send(chatId, offer.listing, text(offer), emptyList())
    }

    private fun text(offer: OfferEntity): String =
        "↩️ L'agent de l'acheteur a retiré l'offre n° ${offer.number} : ${labels.title(offer.listing)}. " +
            "Vous n'avez plus à la transmettre au propriétaire."
}
