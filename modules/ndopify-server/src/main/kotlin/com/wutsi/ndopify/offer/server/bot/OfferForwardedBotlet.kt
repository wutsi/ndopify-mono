package com.wutsi.ndopify.offer.server.bot

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.bot.ListingTelegramLabels
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Tells the listing's agent (B) over Telegram, as plain text through [TelegramClient], where a buyer-signed offer was
 * handed ([toOwner]): the event line naming the buyer, the offer's number, then the property's title
 * ([ListingTelegramLabels.title], without its price), then `Elle a été transmise au propriétaire.` when transmitted to
 * the owner, or no third line when awaiting B's transmission because the automatic handoff failed. Never a figure of
 * the offer or of the listing, a document nor the buyer's contact: those stay on the offer's page.
 *
 * The one button opens the offer on Partner Central,
 * `{partnerCentralUrl}/mandates/{listingMandateId}/offers-received/{offerId}` (none without a `partnerCentralUrl`).
 * Telegram refusing the message throws: the notifier then falls back to the e-mail (`OfferForwardedMailet`).
 */
@Service
class OfferForwardedBotlet(
    private val tenantService: TenantService,
    private val labels: ListingTelegramLabels,
    private val client: TelegramClient,
) {
    fun send(offer: OfferEntity, buyer: CustomerEntity, agent: AgentEntity, chatId: Long, toOwner: Boolean = false) {
        val tenant = tenantService.findById(offer.tenantId!!)
        val listingMandateId = offer.listing.mandate.id
        val offerButton = tenant.partnerCentralUrl?.removeSuffix("/")?.takeIf { it.isNotBlank() }?.let { url ->
            TelegramButton("Voir l'offre", url = "$url/mandates/$listingMandateId/offers-received/${offer.id}")
        }
        client.sendMessage(chatId, text(offer, buyer, toOwner), listOfNotNull(offerButton))
    }

    private fun text(offer: OfferEntity, buyer: CustomerEntity, toOwner: Boolean): String {
        val lines = mutableListOf(
            "📥 ${buyer.party.fullName()} a signé l'offre n° ${offer.number}",
            labels.title(offer.listing),
        )
        if (toOwner) {
            lines.add("Elle a été transmise au propriétaire.")
        }
        return lines.joinToString("\n")
    }
}
