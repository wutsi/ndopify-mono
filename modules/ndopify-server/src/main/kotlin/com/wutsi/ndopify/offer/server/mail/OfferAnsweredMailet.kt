package com.wutsi.ndopify.offer.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.mandate.server.service.AgentConversationService
import com.wutsi.ndopify.offer.server.domain.OfferAnswerSide
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.event.OfferAnswerOutcome
import com.wutsi.ndopify.offer.server.event.OfferAnsweredOutcome
import com.wutsi.ndopify.offer.server.event.OfferOwnerOutcome
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Tells an agent by e-mail how an offer was answered, on the agent's conversation about the mandate it answered on
 * ([AgentConversationService]). The search agent's buyer outcomes keep their #515 copy (the buyer's name, the outcome,
 * the offer's number and the property); the owner's answer reads *Le propriétaire a accepté / a refusé* for A and
 * *Votre client a accepté / a refusé* for B, a relayed refusal naming the relay. One button: the offer's page for A
 * (`{partnerCentralUrl}/offers/{id}`), the received-offer page of the listing mandate for B
 * (`{partnerCentralUrl}/mandates/{listingMandateId}/offers-received/{id}`). Never a figure, a document, a buyer comment
 * nor a contact: the offer's page shows them. The counterpart of `OfferAnsweredBotlet`, and its fallback.
 */
@Service
class OfferAnsweredMailet(
    private val tenantService: TenantService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
    private val conversationService: AgentConversationService,
) {
    companion object {
        const val TEMPLATE = "/mail/offer/answered.mjml"
    }

    fun send(
        offer: OfferEntity,
        outcome: OfferAnsweredOutcome,
        customer: CustomerEntity,
        agent: AgentEntity,
        side: OfferAnswerSide = OfferAnswerSide.SEARCH,
        relayed: Boolean = false,
    ) {
        val tenant = tenantService.findById(offer.tenantId!!)
        val agentId = agent.id!!
        val listingSide = side == OfferAnswerSide.LISTING
        val mandateId = (if (listingSide) offer.listing.mandate.id else offer.mandate.id)!!
        val conversation = conversationService.of(agentId, mandateId)
        val party = agent.party
        val fullName = party.fullName()
        val sentMessageId = mailService.send(
            Email(
                recipient = Receipient(email = party.email, displayName = fullName),
                subject = conversation.subject,
                messageId = conversation.messageId,
                inReplyTo = conversation.inReplyTo,
                references = conversation.references,
                body = mailBodyResolver.resolve(
                    path = TEMPLATE,
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to fullName,
                        "customer_name" to customer.party.fullName(),
                        "offer_number" to offer.number,
                        "listing_title" to (offer.listing.title?.ifBlank { null } ?: "Bien n° ${offer.listing.id}"),
                        "signed" to (outcome == OfferAnswerOutcome.SIGNED),
                        "refused" to (outcome == OfferAnswerOutcome.REFUSED),
                        "expired" to (outcome == OfferAnswerOutcome.EXPIRED),
                        "owner_approved" to (outcome == OfferOwnerOutcome.OWNER_APPROVED),
                        "owner_refused" to (outcome == OfferOwnerOutcome.OWNER_REFUSED),
                        "owner_expired" to (outcome == OfferOwnerOutcome.OWNER_EXPIRED),
                        "relayed" to relayed,
                        "listing_side" to listingSide,
                        "offer_url" to offerUrl(tenant.partnerCentralUrl, offer, side),
                    ),
                ),
            ),
        )
        if (conversation.inReplyTo == null) {
            conversationService.recordRoot(agentId, mandateId, sentMessageId)
        }
    }

    private fun offerUrl(partnerCentralUrl: String?, offer: OfferEntity, side: OfferAnswerSide): String? =
        partnerCentralUrl?.removeSuffix("/")?.ifBlank { null }?.let { baseUrl ->
            if (side == OfferAnswerSide.LISTING) {
                offer.listing.mandate.id?.let { mandateId -> "$baseUrl/mandates/$mandateId/offers-received/${offer.id}" }
            } else {
                "$baseUrl/offers/${offer.id}"
            }
        }
}
