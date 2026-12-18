package com.wutsi.ndopify.offer.server.bot

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.bot.ListingTelegramLabels
import com.wutsi.ndopify.offer.server.domain.OfferAnswerSide
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.event.OfferAnswerOutcome
import com.wutsi.ndopify.offer.server.event.OfferAnsweredOutcome
import com.wutsi.ndopify.offer.server.event.OfferOwnerOutcome
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.util.PhoneNumberUtils
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Tells an agent over Telegram, as plain text through [TelegramClient], how an offer was answered: an event line naming
 * the outcome, the offer's number, then the property's title ([ListingTelegramLabels.title], without its price), then a
 * relayed-refusal suffix line when relevant. The search agent's buyer outcomes keep their #515 copy and their WhatsApp
 * button; the owner's answer reads *Le propriétaire a accepté / a refusé* for A and *Votre client a accepté / a refusé*
 * (and *Votre client* on expiry) for B, with no WhatsApp button. A relayed refusal adds
 * `(refus relayé par l'agent du bien)` as its own detail line. Never a figure, a document, a comment nor a contact:
 * those stay on the offer's page.
 *
 * The buttons open the offer on Partner Central — `{partnerCentralUrl}/offers/{id}` for A,
 * `{partnerCentralUrl}/mandates/{listingMandateId}/offers-received/{id}` for B — none without a `partnerCentralUrl`.
 * Telegram refusing the message throws: the notifier then falls back to the e-mail (`OfferAnsweredMailet`).
 */
@Service
class OfferAnsweredBotlet(
    private val tenantService: TenantService,
    private val labels: ListingTelegramLabels,
    private val client: TelegramClient,
) {
    fun send(
        offer: OfferEntity,
        outcome: OfferAnsweredOutcome,
        customer: CustomerEntity,
        agent: AgentEntity,
        chatId: Long,
        side: OfferAnswerSide = OfferAnswerSide.SEARCH,
        relayed: Boolean = false,
    ) {
        val tenant = tenantService.findById(offer.tenantId!!)
        val whatsapp = if (side == OfferAnswerSide.SEARCH && outcome is OfferAnswerOutcome) {
            customer.whatsappNumber?.trim()?.ifBlank { null }?.let { number ->
                TelegramButton("Contacter sur WhatsApp", url = PhoneNumberUtils.toWhatsappUrl(number))
            }
        } else {
            null
        }
        val offerButton = tenant.partnerCentralUrl?.removeSuffix("/")?.takeIf { it.isNotBlank() }?.let { url ->
            offerUrl(url, offer, side)?.let { link -> TelegramButton("Voir l'offre", url = link) }
        }
        client.sendMessage(
            chatId,
            text(offer, outcome, customer, side, relayed),
            listOfNotNull(whatsapp, offerButton),
        )
    }

    private fun offerUrl(baseUrl: String, offer: OfferEntity, side: OfferAnswerSide): String? =
        if (side == OfferAnswerSide.LISTING) {
            val mandateId = offer.listing.mandate.id ?: return null
            "$baseUrl/mandates/$mandateId/offers-received/${offer.id}"
        } else {
            "$baseUrl/offers/${offer.id}"
        }

    private fun text(
        offer: OfferEntity,
        outcome: OfferAnsweredOutcome,
        customer: CustomerEntity,
        side: OfferAnswerSide,
        relayed: Boolean,
    ): String {
        val listing = side == OfferAnswerSide.LISTING
        val answer = when (outcome) {
            OfferAnswerOutcome.SIGNED -> "✅ ${customer.party.fullName()} a signé l'offre"
            OfferAnswerOutcome.REFUSED -> "❌ ${customer.party.fullName()} a refusé l'offre"
            OfferAnswerOutcome.EXPIRED -> "⌛ ${customer.party.fullName()} n'a pas répondu à temps à l'offre"
            OfferOwnerOutcome.OWNER_APPROVED ->
                if (listing) "✅ Votre client a accepté l'offre" else "✅ Le propriétaire a accepté l'offre"
            OfferOwnerOutcome.OWNER_REFUSED ->
                if (listing) "❌ Votre client a refusé l'offre" else "❌ Le propriétaire a refusé l'offre"
            OfferOwnerOutcome.OWNER_EXPIRED ->
                if (listing) {
                    "⌛ Votre client n'a pas répondu à temps à l'offre"
                } else {
                    "⌛ Le propriétaire n'a pas répondu à temps à l'offre"
                }
        }
        val lines = mutableListOf("$answer n° ${offer.number}", labels.title(offer.listing))
        if (relayed) {
            lines.add("(refus relayé par l'agent du bien)")
        }
        return lines.joinToString("\n")
    }
}
