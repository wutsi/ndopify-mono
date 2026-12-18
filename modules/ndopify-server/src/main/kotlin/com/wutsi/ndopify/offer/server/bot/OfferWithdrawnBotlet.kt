package com.wutsi.ndopify.offer.server.bot

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.listing.server.bot.ListingTelegramLabels
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.platform.telegram.TelegramClient
import org.springframework.stereotype.Service

/**
 * Tells the listing's agent (B) over Telegram, as plain text through [TelegramClient], that the buyer's agent withdrew
 * a forwarded offer: the event line naming the offer's number, then the property's title
 * ([ListingTelegramLabels.title], without its price), then `Vous n'avez plus à la transmettre au propriétaire.` Never a
 * figure, a document nor the buyer's contact. No button: a withdrawn offer is no longer on B's page.
 *
 * Telegram refusing the message throws: the notifier then falls back to the e-mail (`OfferWithdrawnMailet`).
 */
@Service
class OfferWithdrawnBotlet(
    private val labels: ListingTelegramLabels,
    private val client: TelegramClient,
) {
    fun send(offer: OfferEntity, agent: AgentEntity, chatId: Long) {
        client.sendMessage(chatId, text(offer))
    }

    private fun text(offer: OfferEntity): String =
        listOf(
            "↩️ L'agent de l'acheteur a retiré l'offre n° ${offer.number}",
            labels.title(offer.listing),
            "Vous n'avez plus à la transmettre au propriétaire.",
        ).joinToString("\n")
}
