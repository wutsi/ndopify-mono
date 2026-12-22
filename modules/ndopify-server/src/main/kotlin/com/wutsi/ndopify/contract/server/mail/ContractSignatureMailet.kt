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
 * Asks a party of a contract to read and sign it. A mandate's contract signing party gets the agent's voice and the
 * customer subject suffixed with the mandate number ([MandateMailProvider]). A lease agreement keeps the platform
 * subject, and the agent party of a mandate contract keeps the platform voice with the mandate suffix.
 */
@Service
class ContractSignatureMailet(
    private val tenantService: TenantService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
    private val mailProvider: MandateMailProvider,
) {
    companion object {
        const val SUBJECT = "{{tenant_name}}: Votre contrat {{contract_number}} est prêt à être signé"
        const val SUBJECT_CUSTOMER = "Votre contrat {{contract_number}} est prêt à être signé"
    }

    fun send(contract: ContractEntity, contractParty: ContractPartyEntity) {
        val tenant = tenantService.findById(contract.tenantId!!)
        val contractId = contract.id!!
        val mail = mailProvider.of(contractId)
        val agent = mail?.agent
        val agentContext = agent?.let {
            AgentMailContext.customer(it, TenantFormatter(tenant)) +
                mapOf("agent_whatsapp_reply_url" to AgentMailContext.replyUrl(it, "de votre contrat ${contract.number}"))
        } ?: emptyMap()
        val signUrl = tenant.eSignaturePortalUrl?.let { url -> "$url/sign/${contractParty.id}" }
        val subject = if (mail != null) {
            SUBJECT_CUSTOMER.replace("{{contract_number}}", contract.number) + mail.subjectSuffix
        } else {
            SUBJECT.replace("{{tenant_name}}", tenant.name).replace("{{contract_number}}", contract.number)
        }
        mailService.send(
            Email(
                sender = agent?.let { AgentMailContext.from(it) },
                recipient = Receipient(email = contractParty.legalEmail, displayName = contractParty.legalName),
                subject = subject,
                body = mailBodyResolver.resolve(
                    path = "/mail/contract/signature_request.mjml",
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to contractParty.legalName,
                        "contract_type" to ContractMailLabels.type(contract.type),
                        "contract_number" to contract.number,
                        // The party reads it in its local time
                        "deadline" to contract.signatureDeadline?.let { TenantFormatter(tenant).date(it) },
                        // Shows the contract and signs it: the e-mail never links the document itself
                        "sign_url" to signUrl,
                        "link_url" to signUrl,
                    ) + agentContext,
                ),
            )
        )
    }
}
