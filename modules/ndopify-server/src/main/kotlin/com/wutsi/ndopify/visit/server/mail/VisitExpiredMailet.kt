package com.wutsi.ndopify.visit.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.mail.AgentMailContext
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.mandate.server.service.AgentConversationService
import com.wutsi.ndopify.mandate.server.service.MandateConversationService
import com.wutsi.ndopify.match.server.service.MatchLinkTokenService
import com.wutsi.ndopify.platform.image.ImageService
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailImages
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import com.wutsi.ndopify.visit.server.domain.VisitEntity
import org.springframework.stereotype.Service

/**
 * Tells both sides a request expired: the agent didn't schedule it in time. The customer can ask for another visit.
 * The photo is resized through [MailImages] for the e-mail (never the original URL).
 */
@Service
class VisitExpiredMailet(
    private val tenantService: TenantService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
    private val linkTokenService: MatchLinkTokenService,
    private val listingImageService: ListingImageService,
    private val imageService: ImageService,
    private val conversationService: MandateConversationService,
    private val agentConversationService: AgentConversationService,
) {
    companion object {
        const val TEMPLATE = "/mail/visit/expired.mjml"
    }

    fun send(visit: VisitEntity, customer: CustomerEntity, agent: AgentEntity, listing: ListingEntity) {
        val tenant = tenantService.findById(visit.tenantId!!)
        val customerName = customer.party.fullName()
        val agentName = agent.party.fullName()
        val token = tenant.publicPortalUrl?.let { linkTokenService.create(customer) }
        val customerUrl = tenant.publicPortalUrl?.removeSuffix("/")?.let { base ->
            val url = "$base/visits/${visit.id}"
            token?.let { "$url?token=$it" } ?: url
        }
        val agentUrl = tenant.partnerCentralUrl?.removeSuffix("/")?.let { "$it/visits/${visit.id}" }
        val conversation = conversationService.of(visit.mandateId)

        val sentMessageId = mailService.send(
            Email(
                sender = AgentMailContext.from(agent),
                recipient = Receipient(email = customer.party.email, displayName = customerName),
                subject = conversation.subject,
                messageId = conversation.messageId,
                inReplyTo = conversation.inReplyTo,
                references = conversation.references,
                body = mailBodyResolver.resolve(
                    path = TEMPLATE,
                    context = context(
                        tenant,
                        customerName,
                        agentName,
                        visit,
                        listing,
                        customerUrl,
                        agentRecipient = false,
                    ) + AgentMailContext.customer(agent, TenantFormatter(tenant)) + mapOf(
                        "agent_whatsapp_reply_url" to AgentMailContext.replyUrl(
                            agent,
                            "de votre demande de visite du bien ${listingTitle(listing)}",
                        ),
                    ),
                ),
            ),
        )
        if (conversation.inReplyTo == null) {
            conversationService.recordRoot(visit.mandateId, sentMessageId)
        }
        val agentConversation = agentConversationService.of(agent.id!!, visit.mandateId)
        val sentAgentMessageId = mailService.send(
            Email(
                recipient = Receipient(email = agent.party.email, displayName = agentName),
                subject = agentConversation.subject,
                messageId = agentConversation.messageId,
                inReplyTo = agentConversation.inReplyTo,
                references = agentConversation.references,
                body = mailBodyResolver.resolve(
                    path = TEMPLATE,
                    context = context(tenant, agentName, customerName, visit, listing, agentUrl, agentRecipient = true),
                ),
            ),
        )
        if (agentConversation.inReplyTo == null) {
            agentConversationService.recordRoot(agent.id!!, visit.mandateId, sentAgentMessageId)
        }
    }

    private fun listingTitle(listing: ListingEntity): String =
        listing.title?.ifBlank { null } ?: "Bien n° ${listing.id}"

    private fun context(
        tenant: TenantEntity,
        recipientName: String,
        otherParty: String,
        visit: VisitEntity,
        listing: ListingEntity,
        visitUrl: String?,
        agentRecipient: Boolean,
    ): Map<String, Any?> {
        val formatter = TenantFormatter(tenant)
        val imageUrl = MailImages.imageUrl(listingImageService.cover(listing)?.url, imageService, MailImages.COVER)
        return mapOf(
            "tenant_logo_url" to tenant.logoUrl,
            "tenant_name" to tenant.name,
            "recipient_name" to recipientName,
            "other_party" to otherParty,
            "listing_title" to listingTitle(listing),
            "image_url" to imageUrl,
            "requested_date" to formatter.date(visit.requestedAt),
            "requested_time" to formatter.time(visit.requestedAt),
            "agent_recipient" to agentRecipient,
            "visit_url" to visitUrl,
        )
    }
}
