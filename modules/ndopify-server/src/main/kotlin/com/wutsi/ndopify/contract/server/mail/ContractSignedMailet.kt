package com.wutsi.ndopify.contract.server.mail

import com.wutsi.ndopify.agent.server.mail.AgentMailContext
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.domain.ContractPartyEntity
import com.wutsi.ndopify.contract.server.service.MandateMailProvider
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.EmailAttachment
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Sends the signed PDF of a contract to one of its parties, as an attachment and never a link: the copy can be
 * archived or printed. A mandate's signing party joins the mandate's customer conversation in the agent's voice
 * ([MandateMailProvider]), exactly like the signature request; the agent party and a lease's parties keep the platform
 * subject and voice.
 */
@Service
class ContractSignedMailet(
    private val tenantService: TenantService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
    private val mailProvider: MandateMailProvider,
) {
    companion object {
        const val SUBJECT = "{{tenant_name}}: Votre contrat {{contract_number}} signé"
    }

    fun send(
        contract: ContractEntity,
        contractParty: ContractPartyEntity,
        attachment: EmailAttachment,
    ) {
        val tenant = tenantService.findById(contract.tenantId!!)
        val contractId = contract.id!!
        // A mandate's signing parties join its customer conversation; the agent party, and a lease, keep the platform copy
        val mail = if (contractParty.signatureRequired) mailProvider.of(contractId) else null
        val conversation = mail?.conversation
        val agent = mail?.agent
        val formatter = TenantFormatter(tenant)
        val agentContext = agent?.let {
            AgentMailContext.customer(it, formatter) +
                mapOf("agent_whatsapp_reply_url" to AgentMailContext.replyUrl(it, "de votre contrat ${contract.number}"))
        } ?: emptyMap()
        val sentMessageId = mailService.send(
            Email(
                sender = agent?.let { AgentMailContext.from(it) },
                recipient = Receipient(email = contractParty.legalEmail, displayName = contractParty.legalName),
                subject = conversation?.subject
                    ?: SUBJECT.replace("{{tenant_name}}", tenant.name).replace("{{contract_number}}", contract.number),
                messageId = conversation?.messageId,
                inReplyTo = conversation?.inReplyTo,
                references = conversation?.references ?: emptyList(),
                attachments = listOf(attachment),
                body = mailBodyResolver.resolve(
                    path = "/mail/contract/signed.mjml",
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to contractParty.legalName,
                        "contract_type" to ContractMailLabels.type(contract.type),
                        "contract_number" to contract.number,
                        "signed_at" to contract.signedAt?.let { formatter.date(it) },
                        "valid_from" to contract.validFrom?.let { formatter.date(it) },
                        "valid_until" to contract.validUntil?.let { formatter.date(it) },
                    ) + agentContext,
                ),
            )
        )
        if (conversation != null && conversation.inReplyTo == null) {
            mailProvider.recordRoot(contractId, sentMessageId)
        }
    }
}
