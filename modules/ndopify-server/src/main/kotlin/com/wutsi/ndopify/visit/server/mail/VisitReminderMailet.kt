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
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.visit.server.domain.VisitEntity
import org.springframework.stereotype.Service

/**
 * The 24 h reminder, one copy per recipient, as the confirmation: type, date, the property's city and neighbourhood
 * (never its exact address, which can be forwarded), the WhatsApp call and the code.
 *
 * [sendCustomer] is the customer's copy, the only one with the code, the exact address and the public-portal link;
 * [sendAgent] mirrors it for the agent, without them. A channel that fails for one side must never resend the other
 * side's copy, hence two methods rather than one shared one.
 * Both copies carry the visit's native calendar invitation ([VisitCalendar]) with their own attendees.
 * The photo is resized through [MailImages] for the e-mail (never the original URL).
 */
@Service
class VisitReminderMailet(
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
        const val TEMPLATE_CUSTOMER = "/mail/visit/reminder.mjml"
        const val TEMPLATE_AGENT = "/mail/visit/reminder_agent.mjml"
        const val SUBJECT_CUSTOMER = "Votre visite du {{visit_date}}, c'est demain"
        const val SUBJECT_AGENT = "{{tenant_name}}: rappel de la visite avec {{customer_name}} le {{visit_date}}"
    }

    fun sendCustomer(visit: VisitEntity, customer: CustomerEntity, agent: AgentEntity, listing: ListingEntity) {
        val tenant = tenantService.findById(visit.tenantId!!)
        val formatter = TenantFormatter(tenant)
        val imageUrl = MailImages.imageUrl(listingImageService.cover(listing)?.url, imageService, MailImages.COVER)
        val customerName = customer.party.fullName()
        val visitDate = formatter.date(visit.scheduledAt!!)
        val token = tenant.publicPortalUrl?.let { linkTokenService.create(customer) }
        val customerUrl = tenant.publicPortalUrl?.removeSuffix("/")?.let { base ->
            val url = "$base/visits/${visit.id}"
            token?.let { "$url?token=$it" } ?: url
        }
        val subject = MandateMailLabels.mandateSubject(
            SUBJECT_CUSTOMER.replace("{{visit_date}}", visitDate),
            visit.mandateId,
        )

        mailService.send(
            Email(
                sender = AgentMailContext.from(agent),
                recipient = Receipient(email = customer.party.email, displayName = customerName),
                subject = subject,
                body = mailBodyResolver.resolve(
                    path = TEMPLATE_CUSTOMER,
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to customerName,
                        "listing_title" to listingTitle(listing),
                        "place" to placeOf(listing),
                        "landmark" to landmarkOf(listing),
                        "image_url" to imageUrl,
                        "agent_full_name" to agent.party.fullName(),
                        "agent_whatsapp" to formatter.phone(agent.whatsappNumber),
                        "visit_date" to visitDate,
                        "visit_time" to formatter.time(visit.scheduledAt),
                        "on_site" to (visit.type == VisitType.ON_SITE),
                        "code" to visit.code,
                        "visit_url" to customerUrl,
                        "agent_whatsapp_reply_url" to AgentMailContext.replyUrl(
                            agent,
                            "de la visite du bien ${listingTitle(listing)} le $visitDate " +
                                "à ${formatter.time(visit.scheduledAt)}",
                        ),
                    ) + AgentMailContext.customer(agent, formatter),
                ),
                calendar = visitCalendar.request(
                    visit,
                    listing,
                    tenant,
                    VisitCalendarAttendees.customer(customer, agent),
                ),
            ),
        )
    }

    fun sendAgent(visit: VisitEntity, customer: CustomerEntity, agent: AgentEntity, listing: ListingEntity) {
        val tenant = tenantService.findById(visit.tenantId!!)
        val formatter = TenantFormatter(tenant)
        val imageUrl = MailImages.imageUrl(listingImageService.cover(listing)?.url, imageService, MailImages.COVER)
        val customerName = customer.party.fullName()
        val agentName = agent.party.fullName()
        val visitDate = formatter.date(visit.scheduledAt!!)
        val agentUrl = tenant.partnerCentralUrl?.removeSuffix("/")?.let { "$it/visits/${visit.id}" }
        val subject = MandateMailLabels.mandateSubject(
            SUBJECT_AGENT.replace("{{tenant_name}}", tenant.name)
                .replace("{{customer_name}}", customerName)
                .replace("{{visit_date}}", visitDate),
            visit.mandateId,
        )

        mailService.send(
            Email(
                recipient = Receipient(email = agent.party.email, displayName = agentName),
                subject = subject,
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
                        "on_site" to (visit.type == VisitType.ON_SITE),
                        "visit_url" to agentUrl,
                    ),
                ),
                calendar = visitCalendar.request(
                    visit,
                    listing,
                    tenant,
                    VisitCalendarAttendees.agent(visit, customer, agent, listing),
                ),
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
