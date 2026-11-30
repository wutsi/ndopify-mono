package com.wutsi.ndopify.listing.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.mandate.server.service.AgentConversation
import com.wutsi.ndopify.mandate.server.service.AgentConversationService
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.image.ImageService
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailImages
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.context.annotation.Lazy
import org.springframework.stereotype.Service

/**
 * Tells the agent of a listing that it's published, with its cover photo and a link to its public page: the tenant's
 * `publicPortalUrl` followed by the listing's `url`, none without either. The customer (the property's owner) isn't
 * e-mailed for now: its subject and template ([SUBJECT_CUSTOMER], [TEMPLATE_CUSTOMER]) are kept for when it is again.
 *
 * [listingImageService] is lazy: `ListingService` owns this mailet, and `ListingImageService` depends on `ListingService`.
 * The photo is resized through [MailImages] for the e-mail (never the original URL).
 */
@Service
class ListingPublishedMailet(
    private val tenantService: TenantService,
    private val locationService: LocationService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
    @Lazy private val listingImageService: ListingImageService,
    private val imageService: ImageService,
    private val conversationService: AgentConversationService,
) {
    companion object {
        const val SUBJECT_CUSTOMER = "{{tenant_name}}: Votre bien à {{city}} est en ligne"
        const val TEMPLATE_CUSTOMER = "/mail/listing/published_customer.mjml"
        const val TEMPLATE_AGENT = "/mail/listing/published_agent.mjml"
    }

    fun send(listing: ListingEntity, customer: CustomerEntity, agent: AgentEntity) {
        val tenant = tenantService.findById(listing.tenantId!!)
        val city = locationService.findByIdOrNull(listing.cityId)?.name ?: ""
        val context = mapOf(
            "tenant_logo_url" to tenant.logoUrl,
            "tenant_name" to tenant.name,
            "customer_name" to customer.party.fullName(),
            "agent_name" to agent.party.fullName(),
            "title" to listing.title,
            "city" to city,
            "neighbourhood" to listing.neighborhoodId?.let { id -> locationService.findByIdOrNull(id)?.name },
            "listing_url" to ListingUrls.publicUrl(tenant, listing),
            "image_url" to MailImages.imageUrl(listingImageService.cover(listing)?.url, imageService, MailImages.COVER),
            "sale" to (listing.listingType == ListingType.SALE),
        )

        val conversation = conversationService.of(agent.id!!, listing.mandate.id!!)
        val sentMessageId = send(tenant, agent.party, conversation, TEMPLATE_AGENT, context)
        if (conversation.inReplyTo == null) {
            conversationService.recordRoot(agent.id!!, listing.mandate.id!!, sentMessageId)
        }
    }

    private fun send(
        tenant: TenantEntity,
        party: PartyEntity,
        conversation: AgentConversation,
        template: String,
        context: Map<String, Any?>,
    ): String? {
        val fullName = party.fullName()
        return mailService.send(
            Email(
                recipient = Receipient(email = party.email, displayName = fullName),
                subject = conversation.subject,
                messageId = conversation.messageId,
                inReplyTo = conversation.inReplyTo,
                references = conversation.references,
                body = mailBodyResolver.resolve(
                    path = template,
                    context = context + ("recipient_name" to fullName),
                ),
            )
        )
    }
}
