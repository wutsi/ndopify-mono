package com.wutsi.ndopify.offer.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Tells the listing's agent (B) by e-mail that the buyer's agent withdrew a forwarded offer. The subject names the
 * offer, the body its number and the property; never a figure, a document nor the buyer's contact. No link: a withdrawn
 * offer is no longer on B's page. The counterpart of `OfferWithdrawnBotlet`, and its fallback.
 */
@Service
class OfferWithdrawnMailet(
    private val tenantService: TenantService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
) {
    companion object {
        const val TEMPLATE = "/mail/offer/withdrawn.mjml"
    }

    fun send(offer: OfferEntity, agent: AgentEntity) {
        val tenant = tenantService.findById(offer.tenantId!!)
        val party = agent.party
        val fullName = party.fullName()
        mailService.send(
            Email(
                recipient = Receipient(email = party.email, displayName = fullName),
                subject = "${tenant.name} : l'offre n° ${offer.number} a été retirée",
                body = mailBodyResolver.resolve(
                    path = TEMPLATE,
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to fullName,
                        "offer_number" to offer.number,
                        "listing_title" to (offer.listing.title?.ifBlank { null } ?: "Bien n° ${offer.listing.id}"),
                    ),
                ),
            ),
        )
    }
}
