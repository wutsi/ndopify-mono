package com.wutsi.ndopify.offer.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.mandate.server.service.AgentConversationService
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Tells the listing's agent (B) where a buyer-signed offer was handed, on his conversation about the listing mandate
 * ([AgentConversationService], whose subject names the owner): transmitted to the owner ([toOwner]), or awaiting B's
 * transmission when the automatic handoff failed. It names the buyer, the offer's number and the property,
 * with one button to B's page on Partner Central,
 * `{partnerCentralUrl}/mandates/{listingMandateId}/offers-received/{offerId}` (none without a `partnerCentralUrl`).
 * Never a figure, a document nor the buyer's contact: the offer's page shows them. The counterpart of
 * `OfferForwardedBotlet`, and its fallback.
 */
@Service
class OfferForwardedMailet(
    private val tenantService: TenantService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
    private val conversationService: AgentConversationService,
) {
    companion object {
        const val TEMPLATE = "/mail/offer/forwarded.mjml"
    }

    fun send(offer: OfferEntity, buyer: CustomerEntity, agent: AgentEntity, toOwner: Boolean = false) {
        val tenant = tenantService.findById(offer.tenantId!!)
        val agentId = agent.id!!
        val listingMandateId = offer.listing.mandate.id!!
        val conversation = conversationService.of(agentId, listingMandateId)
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
                        "buyer_name" to buyer.party.fullName(),
                        "offer_number" to offer.number,
                        "listing_title" to (offer.listing.title?.ifBlank { null } ?: "Bien n° ${offer.listing.id}"),
                        "transmitted_to_owner" to toOwner,
                        "offer_url" to tenant.partnerCentralUrl?.removeSuffix("/")?.ifBlank { null }?.let { url ->
                            "$url/mandates/$listingMandateId/offers-received/${offer.id}"
                        },
                    ),
                ),
            ),
        )
        if (conversation.inReplyTo == null) {
            conversationService.recordRoot(agentId, listingMandateId, sentMessageId)
        }
    }
}
