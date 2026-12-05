package com.wutsi.ndopify.offer.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.mandate.server.service.AgentConversationService
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.event.OfferAnswerOutcome
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Tells the search agent how its customer answered the offer sent to him — signed, refused, or let its deadline pass —
 * on the agent's conversation about the mandate ([AgentConversationService], whose subject names the customer). It
 * names the buyer, the outcome, the offer's number and the property, with one button to the offer on Partner Central,
 * `{partnerCentralUrl}/offers/{id}` (none without a `partnerCentralUrl`). Never a figure, a document nor the buyer's
 * comment: the offer's page shows them. The counterpart of `OfferAnsweredBotlet`, and its fallback.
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

    fun send(offer: OfferEntity, outcome: OfferAnswerOutcome, customer: CustomerEntity, agent: AgentEntity) {
        val tenant = tenantService.findById(offer.tenantId!!)
        val agentId = agent.id!!
        val mandateId = offer.mandate.id!!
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
                        "offer_url" to tenant.partnerCentralUrl?.removeSuffix("/")?.ifBlank { null }
                            ?.let { url -> "$url/offers/${offer.id}" },
                    ),
                ),
            ),
        )
        if (conversation.inReplyTo == null) {
            conversationService.recordRoot(agentId, mandateId, sentMessageId)
        }
    }
}
