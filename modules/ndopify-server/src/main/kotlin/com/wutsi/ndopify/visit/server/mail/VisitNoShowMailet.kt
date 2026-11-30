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
import com.wutsi.ndopify.visit.dto.VisitNoShowReason
import com.wutsi.ndopify.visit.dto.VisitParty
import com.wutsi.ndopify.visit.server.domain.VisitEntity
import org.springframework.stereotype.Service

/**
 * Tells a visit didn't happen. When the customer caused it (reported by its agent), only the customer is told; when the
 * agent didn't come (marked by a job), both sides are. The customer's link lets it ask for another visit.
 * The photo is resized through [MailImages] for the e-mail (never the original URL).
 */
@Service
class VisitNoShowMailet(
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
        const val TEMPLATE = "/mail/visit/no_show.mjml"

        // The customer's copy speaks as the agent; the agent's copy, from the platform, speaks in the second person
        const val LABEL_CUSTOMER_ABSENT = "Vous ne vous êtes pas présenté."
        const val LABEL_CUSTOMER_ABSENT_TO_AGENT = "Le client ne s'est pas présenté."
        const val LABEL_CODE_REFUSED = "Le code de visite n'a pas pu être vérifié."
        const val LABEL_AGENT_ABSENT = "Je ne me suis pas présenté."
        const val LABEL_AGENT_ABSENT_TO_AGENT = "Vous ne vous êtes pas présenté."
    }

    fun send(visit: VisitEntity, customer: CustomerEntity, agent: AgentEntity, listing: ListingEntity) {
        val tenant = tenantService.findById(visit.tenantId!!)
        val customerName = customer.party.fullName()
        val agentName = agent.party.fullName()
        val reason = reasonLabel(visit.noShowReason, agentRecipient = false)

        val token = tenant.publicPortalUrl?.let { linkTokenService.create(customer) }
        val customerUrl = tenant.publicPortalUrl?.removeSuffix("/")?.let { base ->
            val url = "$base/visits/${visit.id}"
            token?.let { "$url?token=$it" } ?: url
        }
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
                        tenant = tenant,
                        recipientName = customerName,
                        otherParty = agentName,
                        visit = visit,
                        listing = listing,
                        reason = reason,
                        visitUrl = customerUrl,
                        agentRecipient = false,
                    ) + AgentMailContext.customer(agent, TenantFormatter(tenant)) + mapOf(
                        "agent_whatsapp_reply_url" to AgentMailContext.replyUrl(
                            agent,
                            "de notre visite du bien ${listingTitle(listing)}",
                        ),
                    ),
                ),
            ),
        )
        if (conversation.inReplyTo == null) {
            conversationService.recordRoot(visit.mandateId, sentMessageId)
        }

        if (visit.noShowParty == VisitParty.AGENT) {
            val agentUrl = tenant.partnerCentralUrl?.removeSuffix("/")?.let { "$it/visits/${visit.id}" }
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
                        context = context(
                            tenant = tenant,
                            recipientName = agentName,
                            otherParty = customerName,
                            visit = visit,
                            listing = listing,
                            reason = reasonLabel(visit.noShowReason, agentRecipient = true),
                            visitUrl = agentUrl,
                            agentRecipient = true,
                        ),
                    ),
                ),
            )
            if (agentConversation.inReplyTo == null) {
                agentConversationService.recordRoot(agent.id!!, visit.mandateId, sentAgentMessageId)
            }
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
        reason: String,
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
            "visit_date" to formatter.date(visit.scheduledAt!!),
            "visit_time" to formatter.time(visit.scheduledAt),
            "reason_label" to reason,
            "agent_recipient" to agentRecipient,
            "visit_url" to visitUrl,
        )
    }

    private fun reasonLabel(reason: VisitNoShowReason?, agentRecipient: Boolean): String =
        when (reason) {
            VisitNoShowReason.CODE_REFUSED -> LABEL_CODE_REFUSED
            VisitNoShowReason.AGENT_ABSENT ->
                if (agentRecipient) LABEL_AGENT_ABSENT_TO_AGENT else LABEL_AGENT_ABSENT
            else -> if (agentRecipient) LABEL_CUSTOMER_ABSENT_TO_AGENT else LABEL_CUSTOMER_ABSENT
        }
}
