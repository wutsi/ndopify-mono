package com.wutsi.ndopify.offer.server.bot

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.bot.ListingTelegramLabels
import com.wutsi.ndopify.listing.server.bot.ListingTelegramSender
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Tells the listing's agent (B) over Telegram where a buyer-signed offer was handed ([toOwner]): transmitted to the
 * owner, or awaiting B's transmission when the automatic handoff failed. One line naming the buyer, the offer's number
 * and the property's title ([ListingTelegramLabels.title], without its price). Never a figure of the offer or of the
 * listing, a document nor the buyer's contact: those stay on the offer's page.
 *
 * The one button opens the offer on Partner Central,
 * `{partnerCentralUrl}/mandates/{listingMandateId}/offers-received/{offerId}` (none without a `partnerCentralUrl`).
 * Telegram refusing the message throws: the notifier then falls back to the e-mail (`OfferForwardedMailet`).
 */
@Service
class OfferForwardedBotlet(
    private val tenantService: TenantService,
    private val labels: ListingTelegramLabels,
    private val sender: ListingTelegramSender,
) {
    fun send(offer: OfferEntity, buyer: CustomerEntity, agent: AgentEntity, chatId: Long, toOwner: Boolean = false) {
        val tenant = tenantService.findById(offer.tenantId!!)
        val listingMandateId = offer.listing.mandate.id
        val offerButton = tenant.partnerCentralUrl?.removeSuffix("/")?.takeIf { it.isNotBlank() }?.let { url ->
            TelegramButton("Voir l'offre", url = "$url/mandates/$listingMandateId/offers-received/${offer.id}")
        }
        sender.send(chatId, offer.listing, text(offer, buyer, toOwner), listOfNotNull(offerButton))
    }

    private fun text(offer: OfferEntity, buyer: CustomerEntity, toOwner: Boolean): String {
        val text = "📥 ${buyer.party.fullName()} a signé l'offre n° ${offer.number} : ${labels.title(offer.listing)}"
        return if (toOwner) "$text. Elle a été transmise au propriétaire." else text
    }
}
