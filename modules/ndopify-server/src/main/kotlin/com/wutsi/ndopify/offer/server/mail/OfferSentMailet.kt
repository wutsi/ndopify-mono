package com.wutsi.ndopify.offer.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.mail.AgentMailContext
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.mandate.server.mail.MandateMailLabels
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Tells the buyer his agent sent him an offer to answer, in the agent's voice ([AgentMailContext]: no Reply-To, the
 * reply goes to WhatsApp), with its own offer-number subject. It names the
 * property, the offer's number and its deadline (a date only), with one button to the offer's page on the e-signature
 * portal, `{eSignaturePortalUrl}/offers/{linkId}` (none without the tenant's portal URL), and the same address below
 * it as copyable text, so a client that blocks the button's new window still has the link. Never a term, a figure, a
 * document nor the listing agent's or owner's identity: the page shows the offer once the buyer signed in.
 */
@Service
class OfferSentMailet(
    private val tenantService: TenantService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
) {
    companion object {
        const val TEMPLATE = "/mail/offer/sent.mjml"
        const val SUBJECT = "Offre n° {{offer_number}} : à signer ou refuser"
    }

    fun send(offer: OfferEntity, customer: CustomerEntity, agent: AgentEntity) {
        val tenant = tenantService.findById(offer.tenantId!!)
        val formatter = TenantFormatter(tenant)
        val mandateId = offer.mandate.id!!
        val party = customer.party
        val fullName = party.fullName()
        val offerUrl = tenant.eSignaturePortalUrl?.let { url ->
            url.removeSuffix("/") + "/offers/" + offer.linkId
        }
        val subject = MandateMailLabels.mandateSubject(SUBJECT.replace("{{offer_number}}", offer.number), mandateId)
        mailService.send(
            Email(
                sender = AgentMailContext.from(agent),
                recipient = Receipient(email = party.email, displayName = fullName),
                subject = subject,
                body = mailBodyResolver.resolve(
                    path = TEMPLATE,
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to fullName,
                        "listing_title" to (offer.listing.title?.ifBlank { null } ?: "Bien n° ${offer.listing.id}"),
                        "offer_number" to offer.number,
                        "deadline" to offer.deadline?.let { deadline -> formatter.date(deadline) },
                        "offer_url" to offerUrl,
                        "link_url" to offerUrl,
                        "agent_whatsapp_reply_url" to AgentMailContext.replyUrl(agent, "de l'offre ${offer.number}"),
                    ) + AgentMailContext.customer(agent, formatter),
                ),
            ),
        )
    }
}
