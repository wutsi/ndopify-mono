package com.wutsi.ndopify.match.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.mandate.server.mail.MandateMailLabels
import com.wutsi.ndopify.mandate.server.service.AgentConversationService
import com.wutsi.ndopify.match.server.domain.MatchEntity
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
import org.springframework.stereotype.Service

/**
 * Nudges the agent that its customer liked listings on their public pages and none has a visit yet: who, every
 * still-pending liked listing of the search (title, place, price — its photo resized through [MailImages], never the
 * original URL), how to reach the customer (a WhatsApp button when it has a number) and a link to the search's page on
 * Partner Central, where it organises the visit. The message lists every unbooked liked listing of the search and
 * threads into the (agent, mandate) conversation. The customer keeps its agent: this message never names another one.
 */
@Service
class MatchInterestMailet(
    private val tenantService: TenantService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
    private val listingImageService: ListingImageService,
    private val imageService: ImageService,
    private val locationService: LocationService,
    private val conversationService: AgentConversationService,
) {
    companion object {
        const val TEMPLATE = "/mail/match/interest.mjml"
    }

    fun send(matches: List<MatchEntity>, customer: CustomerEntity, agent: AgentEntity) {
        val mandate = matches.first().mandate
        val tenant = tenantService.findById(mandate.tenantId!!)
        val formatter = TenantFormatter(tenant)
        val sale = matches.first().listing.listingType == ListingType.SALE
        val asset = when {
            matches.size > 1 && sale -> "plusieurs biens"
            matches.size > 1 -> "plusieurs logements"
            sale -> "un bien"
            else -> "un logement"
        }
        val customerName = customer.party.fullName()
        val agentName = agent.party.fullName()
        val mandateUrl = tenant.partnerCentralUrl?.removeSuffix("/")?.let { "$it/mandates/${mandate.id}" }
        val conversation = conversationService.of(agent.id!!, mandate.id!!)
        val sentMessageId = mailService.send(
            Email(
                recipient = Receipient(email = agent.party.email, displayName = agentName),
                subject = conversation.subject,
                messageId = conversation.messageId,
                inReplyTo = conversation.inReplyTo,
                references = conversation.references,
                body = mailBodyResolver.resolve(
                    path = TEMPLATE,
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to agentName,
                        "customer_name" to customerName,
                        "asset" to asset,
                        "listings" to matches.map { match -> listingContext(match.listing, formatter) },
                        "mandate_url" to mandateUrl,
                        "whatsapp_url" to customer.whatsappNumber?.takeIf { it.isNotBlank() }
                            ?.let { PhoneNumberUtils.toWhatsappUrl(it) },
                    ),
                ),
            ),
        )
        if (conversation.inReplyTo == null) {
            conversationService.recordRoot(agent.id!!, mandate.id!!, sentMessageId)
        }
    }

    private fun listingContext(listing: ListingEntity, formatter: TenantFormatter): Map<String, Any?> {
        val sale = listing.listingType == ListingType.SALE
        return mapOf(
            "listing_title" to (listing.title?.ifBlank { null } ?: "Bien n° ${listing.id}"),
            "image_url" to MailImages.imageUrl(listingImageService.cover(listing)?.url, imageService, MailImages.COVER),
            "price_label" to (if (sale) "Prix" else "Loyer"),
            "price" to MandateMailLabels.price(
                listing.price,
                listing.currencyCode,
                listing.pricePeriodicityType,
                formatter,
            ),
            "place" to place(listing),
        )
    }

    // "Bonapriso, Douala", or only what the listing has
    private fun place(listing: ListingEntity): String {
        val city = locationService.findByIdOrNull(listing.cityId)?.name ?: ""
        val neighbourhood = listing.neighborhoodId?.let { id -> locationService.findByIdOrNull(id)?.name } ?: ""
        return listOfNotNull(neighbourhood.ifEmpty { null }, city.ifEmpty { null }).joinToString(", ")
    }
}
