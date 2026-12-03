package com.wutsi.ndopify.match.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.mandate.server.mail.MandateMailLabels
import com.wutsi.ndopify.mandate.server.service.AgentConversationService
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Tells the search agent that its own inventory was proposed to its customer without it acting: the customer, then
 * every proposed property and its price. The counterpart of the Telegram message (`MatchAutoProposedBotlet`), and its
 * fallback when the agent's chat isn't linked or Telegram fails.
 */
@Service
class MatchAutoProposedMailet(
    private val tenantService: TenantService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
    private val conversationService: AgentConversationService,
) {
    companion object {
        const val TEMPLATE = "/mail/match/auto_proposed.mjml"
    }

    fun send(matches: List<MatchEntity>, customer: CustomerEntity, agent: AgentEntity) {
        val tenant = tenantService.findById(matches.first().tenantId!!)
        val formatter = TenantFormatter(tenant)
        val party = agent.party
        val fullName = party.fullName()
        val conversation = conversationService.of(agent.id!!, matches.first().mandate.id!!)
        val sentMessageId = mailService.send(
            Email(
                recipient = Receipient(email = party.email, displayName = fullName),
                subject = conversation.subject,
                messageId = conversation.messageId,
                inReplyTo = conversation.inReplyTo,
                references = conversation.references,
                body = mailBodyResolver.resolve(
                    path = TEMPLATE,
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to fullName,
                        "customer_name" to customer.party.fullName(),
                        "listings" to matches.map { match ->
                            mapOf(
                                "title" to (match.listing.title?.ifBlank { null } ?: "Bien n° ${match.listing.id}"),
                                "price" to MandateMailLabels.price(
                                    match.listing.price,
                                    match.listing.currencyCode,
                                    match.listing.pricePeriodicityType,
                                    formatter,
                                ),
                            )
                        },
                        "mandate_url" to tenant.partnerCentralUrl?.removeSuffix("/")?.takeIf { it.isNotBlank() }
                            ?.let { url -> "$url/mandates/${matches.first().mandate.id}" },
                    ),
                ),
            ),
        )
        if (conversation.inReplyTo == null) {
            conversationService.recordRoot(agent.id!!, matches.first().mandate.id!!, sentMessageId)
        }
    }
}
