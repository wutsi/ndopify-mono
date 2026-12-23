package com.wutsi.ndopify.visit.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.mail.AgentMailContext
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.mandate.server.mail.MandateMailLabels
import com.wutsi.ndopify.match.server.service.MatchLinkTokenService
import com.wutsi.ndopify.platform.image.ImageService
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailImages
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.platform.util.PhoneNumberUtils
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import com.wutsi.ndopify.visit.dto.VisitParty
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.visit.server.domain.VisitEntity
import org.springframework.stereotype.Service

/**
 * Confirms a visit to both sides. The customer gets the date, the property's city and neighbourhood (never its exact
 * address, which can be forwarded), the WhatsApp call (VIDEO), its agent's name and number, and **the code**: the agent
 * asks for it at check-in, so its e-mail never carries it. The customer's link signs it in to the public portal
 * ([MatchLinkTokenService]).
 * Both copies carry the visit's native calendar invitation ([VisitCalendar]) with their own attendees.
 * The photo is resized through [MailImages] for the e-mail (never the original URL).
 */
@Service
class VisitConfirmedMailet(
    private val tenantService: TenantService,
    private val locationService: LocationService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
    private val linkTokenService: MatchLinkTokenService,
    private val listingImageService: ListingImageService,
    private val imageService: ImageService,
    private val visitCalendar: VisitCalendar,
) {
    companion object {
        const val TEMPLATE_CUSTOMER = "/mail/visit/confirmed.mjml"
        const val TEMPLATE_AGENT = "/mail/visit/confirmed_agent.mjml"
        const val SUBJECT_CUSTOMER = "Votre visite du {{visit_date}} est confirmée"
        const val SUBJECT_AGENT = "{{tenant_name}}: visite confirmée avec {{customer_name}} le {{visit_date}}"
    }

    fun send(visit: VisitEntity, customer: CustomerEntity, agent: AgentEntity, listing: ListingEntity) {
        val tenant = tenantService.findById(visit.tenantId!!)
        val customerCalendar = visitCalendar.request(
            visit,
            listing,
            tenant,
            VisitCalendarAttendees.customer(customer, agent),
        )
        val agentCalendar = visitCalendar.request(
            visit,
            listing,
            tenant,
            VisitCalendarAttendees.agent(visit, customer, agent, listing),
        )
        val formatter = TenantFormatter(tenant)
        val imageUrl = MailImages.imageUrl(listingImageService.cover(listing)?.url, imageService, MailImages.COVER)
        val customerName = customer.party.fullName()
        val agentName = agent.party.fullName()
        val onSite = visit.type == VisitType.ON_SITE
        val visitDate = formatter.date(visit.scheduledAt!!)
        val place = placeOf(listing)
        val landmark = landmarkOf(listing)
        val event = "de la visite du bien ${listingTitle(listing)} le $visitDate à ${formatter.time(visit.scheduledAt)}"
        val token = tenant.publicPortalUrl?.let { linkTokenService.create(customer) }
        val customerUrl = tenant.publicPortalUrl?.removeSuffix("/")?.let { base ->
            val url = "$base/visits/${visit.id}"
            token?.let { "$url?token=$it" } ?: url
        }
        val agentUrl = tenant.partnerCentralUrl?.removeSuffix("/")?.let { "$it/visits/${visit.id}" }
        val customerSubject = MandateMailLabels.mandateSubject(
            SUBJECT_CUSTOMER.replace("{{visit_date}}", visitDate),
            visit.mandateId,
        )

        mailService.send(
            Email(
                sender = AgentMailContext.from(agent),
                recipient = Receipient(email = customer.party.email, displayName = customerName),
                subject = customerSubject,
                body = mailBodyResolver.resolve(
                    path = TEMPLATE_CUSTOMER,
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to customerName,
                        "listing_title" to listingTitle(listing),
                        "place" to place,
                        "landmark" to landmark,
                        "image_url" to imageUrl,
                        "agent_full_name" to agentName,
                        "agent_whatsapp" to formatter.phone(agent.whatsappNumber),
                        "visit_date" to visitDate,
                        "visit_time" to formatter.time(visit.scheduledAt),
                        "on_site" to onSite,
                        "code" to visit.code,
                        "by_agent" to (visit.createdBy == VisitParty.AGENT),
                        "visit_url" to customerUrl,
                        "agent_whatsapp_reply_url" to AgentMailContext.replyUrl(agent, event),
                    ) + AgentMailContext.customer(agent, formatter),
                ),
                calendar = customerCalendar,
            ),
        )
        val agentSubject = MandateMailLabels.mandateSubject(
            SUBJECT_AGENT.replace("{{tenant_name}}", tenant.name)
                .replace("{{customer_name}}", customerName)
                .replace("{{visit_date}}", visitDate),
            visit.mandateId,
        )
        mailService.send(
            Email(
                recipient = Receipient(email = agent.party.email, displayName = agentName),
                subject = agentSubject,
                body = mailBodyResolver.resolve(
                    path = TEMPLATE_AGENT,
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to agentName,
                        "customer_name" to customerName,
                        "customer_whatsapp" to formatter.phone(customer.whatsappNumber),
                        "customer_whatsapp_url" to PhoneNumberUtils.whatsappUrlOrNull(customer.whatsappNumber),
                        "listing_title" to listingTitle(listing),
                        "image_url" to imageUrl,
                        "visit_date" to visitDate,
                        "visit_time" to formatter.time(visit.scheduledAt),
                        "on_site" to onSite,
                        "visit_url" to agentUrl,
                    ),
                ),
                calendar = agentCalendar,
            ),
        )
    }

    private fun listingTitle(listing: ListingEntity): String =
        listing.title?.ifBlank { null } ?: "Bien n° ${listing.id}"

    /** "Bonapriso, Douala": the neighbourhood and the city, never the exact address. */
    private fun placeOf(listing: ListingEntity): String? =
        listOfNotNull(
            listing.neighborhoodId?.let { locationService.findByIdOrNull(it)?.name?.ifBlank { null } },
            locationService.findByIdOrNull(listing.cityId)?.name?.ifBlank { null },
        ).joinToString(", ").ifBlank { null }

    /** "près de la boulangerie Zepol": the nearby reference, as the public listing page shows it. */
    private fun landmarkOf(listing: ListingEntity): String? =
        listing.landmark?.trim()?.ifBlank { null }?.let { "près de $it" }
}
