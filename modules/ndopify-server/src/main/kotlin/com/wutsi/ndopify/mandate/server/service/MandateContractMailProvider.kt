package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.contract.server.service.MandateMail
import com.wutsi.ndopify.contract.server.service.MandateMailProvider
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.mail.MandateMailLabels
import org.springframework.stereotype.Service

/**
 * The mandate domain's [MandateMailProvider]: the agent in whose voice a mandate contract's customer e-mail is written
 * and the mandate subject suffix the contract's subject ends with.
 */
@Service
class MandateContractMailProvider(
    private val dao: MandateRepository,
    private val agentService: AgentService,
) : MandateMailProvider {
    override fun of(contractId: String): MandateMail? {
        val mandate = dao.findByContractId(contractId) ?: return null
        return MandateMail(
            agent = mandate.agentId?.let { agentService.findByIdOrNull(it) },
            subjectSuffix = MandateMailLabels.mandateSuffix(mandate.id!!),
        )
    }
}
