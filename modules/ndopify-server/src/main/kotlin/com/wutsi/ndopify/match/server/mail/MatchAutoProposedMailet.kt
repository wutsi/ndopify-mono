package com.wutsi.ndopify.match.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.mandate.server.mail.MandateMailLabels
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
) {
    companion object {
        const val TEMPLATE = "/mail/match/auto_proposed.mjml"
        const val SUBJECT_ONE =
            "{{tenant_name}}: Votre bien « {{listing_title}} » a été proposé à {{customer_name}}"
        const val SUBJECT_MANY =
            "{{tenant_name}}: {{count}} de vos biens ont été proposés à {{customer_name}}, dont « {{listing_title}} »"
    }

    fun send(matches: List<MatchEntity>, customer: CustomerEntity, agent: AgentEntity) {
        val tenant = tenantService.findById(matches.first().tenantId!!)
        val formatter = TenantFormatter(tenant)
        val party = agent.party
        val fullName = party.fullName()
        val customerName = customer.party.fullName()
        val listingTitle = matches.first().listing.title?.ifBlank { null }
            ?: "Bien n° ${matches.first().listing.id}"
        val baseSubject = if (matches.size == 1) SUBJECT_ONE else SUBJECT_MANY.replace("{{count}}", "${matches.size}")
        val subject = MandateMailLabels.mandateSubject(
            baseSubject.replace("{{tenant_name}}", tenant.name)
                .replace("{{listing_title}}", listingTitle)
                .replace("{{customer_name}}", customerName),
            matches.first().mandate.id!!,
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
    }
}
