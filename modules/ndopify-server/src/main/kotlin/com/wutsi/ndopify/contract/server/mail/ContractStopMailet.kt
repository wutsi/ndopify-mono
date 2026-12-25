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

/**
 * E-mails one stop of a contract's next renewal (PRD-007): the customer copy goes to a signing party when the
 * mandate's agent stopped it, naming the agent; the agent copy goes to the mandate's agent party when a signing party
 * stopped it, naming that customer. A contract without a mandate keeps the platform voice and no mandate suffix.
 */
@Service
class ContractStopMailet(
    private val tenantService: TenantService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
    private val mailProvider: MandateMailProvider,
) {
    companion object {
        const val SUBJECT_CUSTOMER = "Renouvellement automatique arrêté pour votre contrat"
        const val SUBJECT_AGENT = "{{tenant_name}}: Renouvellement automatique arrêté par votre client"
    }

    fun sendToCustomer(contract: ContractEntity, contractParty: ContractPartyEntity) {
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
        mailService.send(
            Email(
                sender = agent?.let { AgentMailContext.from(it) },
                recipient = Receipient(email = contractParty.legalEmail, displayName = contractParty.legalName),
                subject = SUBJECT_CUSTOMER + (mail?.subjectSuffix ?: ""),
                body = mailBodyResolver.resolve(
                    path = "/mail/contract/stop_customer.mjml",
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to contractParty.legalName,
                        "contract_type" to ContractMailLabels.type(contract.type),
                        "contract_number" to contract.number,
                        "valid_until" to contract.validUntil?.let { formatter.date(it) },
                        "contract_url" to contractUrl,
                    ) + agentContext,
                ),
            )
        )
    }

    fun sendToAgent(
        contract: ContractEntity,
        agentParty: ContractPartyEntity,
        customerParty: ContractPartyEntity,
        mandateId: Long,
    ) {
        val tenant = tenantService.findById(contract.tenantId!!)
        val mail = mailProvider.of(contract.id)
        val formatter = TenantFormatter(tenant)
        val mandateUrl = tenant.partnerCentralUrl?.trim()?.removeSuffix("/")?.ifBlank { null }
            ?.let { url -> "$url/mandates/$mandateId#terms-title" }
        val subject = SUBJECT_AGENT.replace("{{tenant_name}}", tenant.name) + (mail?.subjectSuffix ?: "")
        mailService.send(
            Email(
                sender = null,
                recipient = Receipient(email = agentParty.legalEmail, displayName = agentParty.legalName),
                subject = subject,
                body = mailBodyResolver.resolve(
                    path = "/mail/contract/stop_agent.mjml",
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to agentParty.legalName,
                        "customer_name" to customerParty.legalName,
                        "contract_type" to ContractMailLabels.type(contract.type),
                        "contract_number" to contract.number,
                        "valid_until" to contract.validUntil?.let { formatter.date(it) },
                        "mandate_url" to mandateUrl,
                    ),
                ),
            )
        )
    }
}
