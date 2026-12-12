package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.contract.server.service.ContractConversation
import com.wutsi.ndopify.contract.server.service.MandateMail
import com.wutsi.ndopify.contract.server.service.MandateMailProvider
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import org.springframework.stereotype.Service

/**
 * The mandate domain's [MandateMailProvider]: the agent in whose voice a mandate contract's customer e-mails are written,
 * and the mandate's customer conversation they join. The conversation itself is opened by [MandateConversationService],
 * never rebuilt here, so a later e-mail of the mandate keeps its subject and its thread.
 */
@Service
class MandateContractMailProvider(
    private val dao: MandateRepository,
    private val agentService: AgentService,
    private val conversationService: MandateConversationService,
) : MandateMailProvider {
    override fun of(contractId: String): MandateMail? {
        val mandate = dao.findByContractId(contractId) ?: return null
        val conversation = conversationService.of(mandate.id!!)
        return MandateMail(
            agent = mandate.agentId?.let { agentService.findByIdOrNull(it) },
            conversation = ContractConversation(
                subject = conversation.subject,
                messageId = conversation.messageId,
                inReplyTo = conversation.inReplyTo,
                references = conversation.references,
            ),
        )
    }

    override fun recordRoot(contractId: String, messageId: String?) {
        if (messageId == null) return
        dao.findIdByContractId(contractId)?.let { conversationService.recordRoot(it, messageId) }
    }
}
