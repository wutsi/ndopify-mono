package com.wutsi.ndopify.offer.server.mail

import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferSignatureEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.EmailAttachment
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Sends an offer's final PDF to one of its two customers, as an attachment and never a link, in the platform's
 * voice (no agent, no conversation, no button): the buyer's copy says the owner approved or that the offer was
 * refused — never the owner's identity in the e-mail body; the attached PDF names both parties with their e-mails
 * and masked identities (#562, #600) — and the owner's copy says he approved or refused, or that his agent declared
 * the refusal for his account. The subject carries the tenant's name and the offer's number only.
 */
@Service
class OfferFinalMailet(
    private val tenantService: TenantService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
) {
    companion object {
        const val TEMPLATE = "/mail/offer/final.mjml"
        private const val SUBJECT = "{{tenant_name}}: le document final de l'offre n° {{offer_number}}"
    }

    fun send(
        offer: OfferEntity,
        recipient: OfferSignatureEntity,
        role: OfferSignatureRole,
        owner: OfferSignatureEntity,
        attachment: EmailAttachment,
    ) {
        val tenant = tenantService.findById(offer.tenantId!!)
        val approved = owner.decision == OfferSignatureDecision.SIGNED
        mailService.send(
            Email(
                recipient = Receipient(email = recipient.legalEmail, displayName = recipient.legalName),
                subject = SUBJECT.replace("{{tenant_name}}", tenant.name).replace("{{offer_number}}", offer.number),
                attachments = listOf(attachment),
                body = mailBodyResolver.resolve(
                    path = TEMPLATE,
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to recipient.legalName,
                        "offer_number" to offer.number,
                        "listing_title" to (offer.listing.title?.ifBlank { null } ?: "Bien n° ${offer.listing.id}"),
                        "buyer" to (role == OfferSignatureRole.BUYER),
                        "owner" to (role == OfferSignatureRole.OWNER),
                        "approved" to approved,
                        "refused" to !approved,
                        "relayed" to owner.relayed,
                    ),
                ),
            ),
        )
    }
}
