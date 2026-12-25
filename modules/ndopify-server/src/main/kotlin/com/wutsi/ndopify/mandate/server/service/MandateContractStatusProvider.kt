package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.contract.server.service.MandateStatusProvider
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import org.springframework.stereotype.Service

/** The mandate domain's [MandateStatusProvider]: whether a contract's mandate ended, its id and its agent. */
@Service
class MandateContractStatusProvider(
    private val dao: MandateRepository,
    private val agentService: AgentService,
) : MandateStatusProvider {
    override fun isEnded(contractId: String): Boolean =
        dao.findStatusByContractId(contractId) in setOf(MandateStatus.CLOSED, MandateStatus.CANCELLED)

    override fun mandateId(contractId: String): Long? = dao.findIdByContractId(contractId)

    override fun isAgent(contractId: String, partyId: Long): Boolean {
        val agentId = dao.findAgentIdByContractId(contractId) ?: return false
        return agentService.findByIdOrNull(agentId)?.party?.id == partyId
    }
}
