package com.wutsi.ndopify.offer.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.mandate.server.mail.MandateMailLabels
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
 * Tells an agent by e-mail how an offer was answered, with its own event-specific subject ending with the mandate
 * number. The search agent's buyer outcomes keep their #515 copy (the buyer's name, the outcome, the offer's number and
 * the property); the owner's answer reads *Le propriétaire a accepté / a refusé* for A and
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
) {
    companion object {
        const val TEMPLATE = "/mail/offer/answered.mjml"
        const val SUBJECT_SIGNED = "{{tenant_name}}: {{customer_name}} a signé l'offre n° {{offer_number}}"
        const val SUBJECT_REFUSED = "{{tenant_name}}: {{customer_name}} a refusé l'offre n° {{offer_number}}"
        const val SUBJECT_EXPIRED =
            "{{tenant_name}}: {{customer_name}} n'a pas répondu à temps à l'offre n° {{offer_number}}"
        const val SUBJECT_OWNER_ACCEPTED = "{{tenant_name}}: {{owner}} a accepté l'offre n° {{offer_number}}"
        const val SUBJECT_OWNER_REFUSED = "{{tenant_name}}: {{owner}} a refusé l'offre n° {{offer_number}}"
        const val SUBJECT_OWNER_EXPIRED =
            "{{tenant_name}}: {{owner}} n'a pas répondu à temps à l'offre n° {{offer_number}}"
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
        val listingSide = side == OfferAnswerSide.LISTING
        val mandateId = (if (listingSide) offer.listing.mandate.id else offer.mandate.id)!!
        val party = agent.party
        val fullName = party.fullName()
        val customerName = customer.party.fullName()
        val owner = if (listingSide) "Votre client" else "Le propriétaire"
        val subject = MandateMailLabels.mandateSubject(
            subject(tenant.name, outcome, customerName, owner, offer.number),
            mandateId,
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
                        "customer_name" to customerName,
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
    }

    private fun subject(
        tenantName: String,
        outcome: OfferAnsweredOutcome,
        customerName: String,
        owner: String,
        offerNumber: String,
    ): String {
        val template = when (outcome) {
            OfferAnswerOutcome.SIGNED -> SUBJECT_SIGNED
            OfferAnswerOutcome.REFUSED -> SUBJECT_REFUSED
            OfferAnswerOutcome.EXPIRED -> SUBJECT_EXPIRED
            OfferOwnerOutcome.OWNER_APPROVED -> SUBJECT_OWNER_ACCEPTED
            OfferOwnerOutcome.OWNER_REFUSED -> SUBJECT_OWNER_REFUSED
            OfferOwnerOutcome.OWNER_EXPIRED -> SUBJECT_OWNER_EXPIRED
        }
        return template.replace("{{tenant_name}}", tenantName)
            .replace("{{customer_name}}", customerName)
            .replace("{{owner}}", owner)
            .replace("{{offer_number}}", offerNumber)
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
