package com.wutsi.ndopify.offer.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.mail.AgentMailContext
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateConversationService
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Tells the owner a buyer-signed offer reached him, in the listing's agent's voice ([AgentMailContext]: no Reply-To,
 * the reply goes to WhatsApp), on the listing mandate's customer conversation ([MandateConversationService]). It names
 * the property and the offer's number, with one button to the offer's page on the e-signature portal,
 * `{eSignaturePortalUrl}/offers/{linkId}`. Never a term, a figure, a document, a buyer contact nor a deadline: the page
 * shows the offer once the owner signed in. Nothing is sent without the tenant's portal URL nor the owner's e-mail.
 */
@Service
class OfferTransmittedMailet(
    private val tenantService: TenantService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
    private val conversationService: MandateConversationService,
) {
    companion object {
        const val TEMPLATE = "/mail/offer/transmitted.mjml"
    }

    /** Returns whether the owner was e-mailed: false without the portal URL or the owner's e-mail. */
    fun send(offer: OfferEntity, listingMandate: MandateEntity, owner: CustomerEntity, agent: AgentEntity): Boolean {
        val tenant = tenantService.findById(offer.tenantId!!)
        val portalUrl = tenant.eSignaturePortalUrl?.removeSuffix("/")?.ifBlank { null } ?: return false
        val party = owner.party
        val email = party.email.takeIf { it.isNotBlank() } ?: return false

        val formatter = TenantFormatter(tenant)
        val mandateId = listingMandate.id!!
        val conversation = conversationService.of(mandateId)
        val fullName = party.fullName()
        val sentMessageId = mailService.send(
            Email(
                sender = AgentMailContext.from(agent),
                recipient = Receipient(email = email, displayName = fullName),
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
                        "listing_title" to (offer.listing.title?.ifBlank { null } ?: "Bien n° ${offer.listing.id}"),
                        "offer_number" to offer.number,
                        "offer_url" to "$portalUrl/offers/${offer.linkId}",
                        "agent_whatsapp_reply_url" to AgentMailContext.replyUrl(agent, "de l'offre ${offer.number}"),
                    ) + AgentMailContext.customer(agent, formatter),
                ),
            ),
        )
        if (conversation.inReplyTo == null) {
            conversationService.recordRoot(mandateId, sentMessageId)
        }
        return true
    }
}
