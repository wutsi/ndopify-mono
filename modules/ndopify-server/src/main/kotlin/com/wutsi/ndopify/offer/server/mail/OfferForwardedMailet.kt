package com.wutsi.ndopify.offer.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.mandate.server.mail.MandateMailLabels
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Tells the listing's agent (B) where a buyer-signed offer was handed, with its own offer-number subject: transmitted
 * to the owner ([toOwner]), or awaiting B's transmission when the automatic handoff failed. It names the buyer, the
 * offer's number and the property,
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
) {
    companion object {
        const val TEMPLATE = "/mail/offer/forwarded.mjml"
        const val SUBJECT = "{{tenant_name}}: l'offre n° {{offer_number}} a été signée"
    }

    fun send(offer: OfferEntity, buyer: CustomerEntity, agent: AgentEntity, toOwner: Boolean = false) {
        val tenant = tenantService.findById(offer.tenantId!!)
        val agentId = agent.id!!
        val listingMandateId = offer.listing.mandate.id!!
        val party = agent.party
        val fullName = party.fullName()
        val subject = MandateMailLabels.mandateSubject(
            SUBJECT.replace("{{tenant_name}}", tenant.name).replace("{{offer_number}}", offer.number),
            listingMandateId,
        )
        mailService.send(
            Email(
                recipient = Receipient(email = party.email, displayName = fullName),
                subject = subject,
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
    }
}
