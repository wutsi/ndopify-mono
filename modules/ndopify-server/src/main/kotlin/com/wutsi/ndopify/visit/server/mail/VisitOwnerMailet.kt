package com.wutsi.ndopify.visit.server.mail

import com.wutsi.ndopify.agent.server.mail.AgentMailContext
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.mandate.server.mail.MandateMailLabels
import com.wutsi.ndopify.platform.image.ImageService
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.EmailCalendar
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailImages
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.visit.server.domain.VisitEntity
import org.springframework.stereotype.Service

/**
 * Tells the Owner (the Listing mandate's Customer) about a scheduled Visit on their Listing: confirmed or cancelled,
 * own-inventory or co-brokerage. The e-mail is a Listing mandate Customer e-mail in the Listing agent's voice
 * ([AgentMailContext]: no Reply-To, the reply goes to WhatsApp), never the organizing Search agent's in co-brokerage.
 * Its context is an allow-list — the Listing, the Visit's date, time and type, and the Listing agent's signature — and
 * never the visiting Customer's name, e-mail, WhatsApp, check-in code, note, address, interest or feedback, nor a
 * cancellation's actor or reason (AGENTS.md anti-sautage and Privacy in outputs). The photo is resized through
 * [MailImages] (never the original URL) and left unlinked: the Owner has no Visit page.
 * The confirmation and the cancellation carry the Visit's native calendar invitation ([VisitCalendar]) with
 * `includeLocation = false` — the Owner's privacy allow-list excludes the place and landmark — and attendees the
 * Owner and the Listing's Agent only ([VisitCalendarAttendees]).
 */
@Service
class VisitOwnerMailet(
    private val tenantService: TenantService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
    private val listingImageService: ListingImageService,
    private val imageService: ImageService,
    private val visitCalendar: VisitCalendar,
) {
    companion object {
        const val TEMPLATE_CONFIRMED = "/mail/visit/owner_confirmed.mjml"
        const val TEMPLATE_CANCELLED = "/mail/visit/owner_cancelled.mjml"
        const val SUBJECT_CONFIRMED = "Une visite de votre bien est confirmée le {{visit_date}}"
        const val SUBJECT_CANCELLED = "La visite de votre bien du {{visit_date}} est annulée"
    }

    fun sendConfirmed(visit: VisitEntity, listing: ListingEntity, owner: CustomerEntity) =
        send(
            visit = visit,
            listing = listing,
            owner = owner,
            template = TEMPLATE_CONFIRMED,
            subjectTemplate = SUBJECT_CONFIRMED,
            calendar = { tenant ->
                visitCalendar.request(
                    visit,
                    listing,
                    tenant,
                    VisitCalendarAttendees.owner(owner, listing),
                    includeLocation = false,
                )
            },
        )

    fun sendCancelled(visit: VisitEntity, listing: ListingEntity, owner: CustomerEntity) =
        send(
            visit = visit,
            listing = listing,
            owner = owner,
            template = TEMPLATE_CANCELLED,
            subjectTemplate = SUBJECT_CANCELLED,
            calendar = { tenant ->
                visitCalendar.cancel(
                    visit,
                    listing,
                    tenant,
                    VisitCalendarAttendees.owner(owner, listing),
                    includeLocation = false,
                )
            },
        )

    private fun send(
        visit: VisitEntity,
        listing: ListingEntity,
        owner: CustomerEntity,
        template: String,
        subjectTemplate: String,
        calendar: (TenantEntity) -> EmailCalendar?,
    ) {
        val tenant = tenantService.findById(visit.tenantId!!)
        val formatter = TenantFormatter(tenant)
        val agent = listing.agent
        val scheduledAt = visit.scheduledAt!!
        val title = listingTitle(listing)
        val date = formatter.date(scheduledAt)
        val time = formatter.time(scheduledAt)
        val ownerName = owner.party.fullName()
        val subject = MandateMailLabels.mandateSubject(
            subjectTemplate.replace("{{visit_date}}", date),
            listing.mandate.id!!,
        )
        mailService.send(
            Email(
                sender = AgentMailContext.from(agent),
                recipient = Receipient(email = owner.party.email, displayName = ownerName),
                subject = subject,
                body = mailBodyResolver.resolve(
                    path = template,
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to ownerName,
                        "listing_title" to title,
                        "image_url" to MailImages.imageUrl(
                            listingImageService.cover(listing)?.url,
                            imageService,
                            MailImages.COVER,
                        ),
                        "visit_date" to date,
                        "visit_time" to time,
                        "type_label" to CoBrokerageVisitLabels.typeLabel(visit.type),
                        "on_site" to (visit.type == VisitType.ON_SITE),
                        "co_brokerage" to (visit.agentId != agent.id),
                        "agent_whatsapp_reply_url" to AgentMailContext.replyUrl(
                            agent,
                            "de la visite de votre bien $title le $date à $time",
                        ),
                    ) + AgentMailContext.customer(agent, formatter),
                ),
                calendar = calendar(tenant),
            ),
        )
    }

    private fun listingTitle(listing: ListingEntity): String =
        listing.title?.ifBlank { null } ?: "Bien n° ${listing.id}"
}
