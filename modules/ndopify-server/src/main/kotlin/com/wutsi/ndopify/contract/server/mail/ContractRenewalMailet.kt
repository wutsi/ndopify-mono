package com.wutsi.ndopify.contract.server.mail

import com.wutsi.ndopify.agent.server.mail.AgentMailContext
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.domain.ContractPartyEntity
import com.wutsi.ndopify.contract.server.service.MandateMailProvider
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service
import java.util.Date

/**
 * E-mails one renewal of a contract (PRD-007): the customer copy goes to a signing party, in the mandate agent's voice
 * and with its own contract-page link; the agent copy goes to the mandate's agent party, with the mandate's terms
 * link. A contract without a mandate (a lease agreement) has no agent copy and no mandate suffix.
 */
@Service
class ContractRenewalMailet(
    private val tenantService: TenantService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
    private val mailProvider: MandateMailProvider,
) {
    companion object {
        const val SUBJECT_CUSTOMER = "Votre contrat {{contract_number}} a été renouvelé"
        const val SUBJECT_AGENT = "{{tenant_name}}: Le contrat {{contract_number}} a été renouvelé"
    }

    fun sendToCustomer(
        contract: ContractEntity,
        contractParty: ContractPartyEntity,
        renewedAt: Date,
        validUntil: Date,
    ) {
        val tenant = tenantService.findById(contract.tenantId!!)
        val mail = mailProvider.of(contract.id)
        val agent = mail?.agent
        val formatter = TenantFormatter(tenant)
        val agentContext = agent?.let {
            AgentMailContext.customer(it, formatter) +
                mapOf("agent_whatsapp_reply_url" to AgentMailContext.replyUrl(it, "de votre contrat ${contract.number}"))
        } ?: emptyMap()
        val contractUrl = tenant.eSignaturePortalUrl?.trim()?.removeSuffix("/")?.ifBlank { null }
            ?.let { url -> "$url/contracts/${contractParty.id}" }
        val subject = SUBJECT_CUSTOMER.replace("{{contract_number}}", contract.number) + (mail?.subjectSuffix ?: "")
        mailService.send(
            Email(
                sender = agent?.let { AgentMailContext.from(it) },
                recipient = Receipient(email = contractParty.legalEmail, displayName = contractParty.legalName),
                subject = subject,
                body = mailBodyResolver.resolve(
                    path = "/mail/contract/renewal_customer.mjml",
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to contractParty.legalName,
                        "contract_type" to ContractMailLabels.type(contract.type),
                        "contract_number" to contract.number,
                        "renewed_at" to formatter.date(renewedAt),
                        "valid_until" to formatter.date(validUntil),
                        "contract_url" to contractUrl,
                    ) + agentContext,
                ),
            )
        )
    }

    fun sendToAgent(
        contract: ContractEntity,
        agentParty: ContractPartyEntity,
        customerParty: ContractPartyEntity?,
        renewedAt: Date,
        validUntil: Date,
        mandateId: Long?,
    ) {
        val tenant = tenantService.findById(contract.tenantId!!)
        val mail = mailProvider.of(contract.id)
        val formatter = TenantFormatter(tenant)
        val mandateUrl = mandateId?.let { id ->
            tenant.partnerCentralUrl?.trim()?.removeSuffix("/")?.ifBlank { null }
                ?.let { url -> "$url/mandates/$id#terms-title" }
        }
        val subject = SUBJECT_AGENT
            .replace("{{tenant_name}}", tenant.name)
            .replace("{{contract_number}}", contract.number) + (mail?.subjectSuffix ?: "")
        mailService.send(
            Email(
                sender = null,
                recipient = Receipient(email = agentParty.legalEmail, displayName = agentParty.legalName),
                subject = subject,
                body = mailBodyResolver.resolve(
                    path = "/mail/contract/renewal_agent.mjml",
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to agentParty.legalName,
                        "customer_name" to customerParty?.legalName,
                        "contract_type" to ContractMailLabels.type(contract.type),
                        "contract_number" to contract.number,
                        "renewed_at" to formatter.date(renewedAt),
                        "valid_until" to formatter.date(validUntil),
                        "mandate_url" to mandateUrl,
                    ),
                ),
            )
        )
    }
}
