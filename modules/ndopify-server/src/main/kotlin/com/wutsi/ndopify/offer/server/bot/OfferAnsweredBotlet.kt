package com.wutsi.ndopify.offer.server.bot

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.bot.ListingTelegramLabels
import com.wutsi.ndopify.listing.server.bot.ListingTelegramSender
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.event.OfferAnswerOutcome
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.util.PhoneNumberUtils
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Tells the search agent over Telegram how its customer answered the offer sent to him: one line naming the buyer, the
 * outcome (`✅ … a signé l'offre`, `❌ … a refusé l'offre`, `⌛ … n'a pas répondu à temps à l'offre`), the offer's
 * number and the property's title ([ListingTelegramLabels.title], without its price). Never a figure of the offer or
 * of the listing, a document, nor the buyer's comment: those stay on the offer's page.
 *
 * The buttons contact the buyer on WhatsApp when he has a number, then open the offer on Partner Central,
 * `{partnerCentralUrl}/offers/{id}` (none without a `partnerCentralUrl`). Telegram refusing the message throws: the
 * notifier then falls back to the e-mail (`OfferAnsweredMailet`).
 */
@Service
class OfferAnsweredBotlet(
    private val tenantService: TenantService,
    private val labels: ListingTelegramLabels,
    private val sender: ListingTelegramSender,
) {
    fun send(offer: OfferEntity, outcome: OfferAnswerOutcome, customer: CustomerEntity, agent: AgentEntity, chatId: Long) {
        val tenant = tenantService.findById(offer.tenantId!!)
        val whatsapp = customer.whatsappNumber?.trim()?.ifBlank { null }?.let { number ->
            TelegramButton("Contacter sur WhatsApp", url = PhoneNumberUtils.toWhatsappUrl(number))
        }
        val offerButton = tenant.partnerCentralUrl?.removeSuffix("/")?.takeIf { it.isNotBlank() }?.let { url ->
            TelegramButton("Voir l'offre", url = "$url/offers/${offer.id}")
        }
        sender.send(chatId, offer.listing, text(offer, outcome, customer), listOfNotNull(whatsapp, offerButton))
    }

    private fun text(offer: OfferEntity, outcome: OfferAnswerOutcome, customer: CustomerEntity): String {
        val answer = when (outcome) {
            OfferAnswerOutcome.SIGNED -> "✅ ${customer.party.fullName()} a signé l'offre"
            OfferAnswerOutcome.REFUSED -> "❌ ${customer.party.fullName()} a refusé l'offre"
            OfferAnswerOutcome.EXPIRED -> "⌛ ${customer.party.fullName()} n'a pas répondu à temps à l'offre"
        }
        return "$answer n° ${offer.number} : ${labels.title(offer.listing)}"
    }
}
