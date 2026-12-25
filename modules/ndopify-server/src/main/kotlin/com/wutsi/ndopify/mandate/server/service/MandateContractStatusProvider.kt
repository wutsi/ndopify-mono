package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.contract.server.service.MandateStatusProvider
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import org.springframework.stereotype.Service

/** The mandate domain's [MandateStatusProvider]: whether a contract's mandate ended, and its id. */
@Service
class MandateContractStatusProvider(
    private val dao: MandateRepository,
) : MandateStatusProvider {
    override fun isEnded(contractId: String): Boolean =
        dao.findStatusByContractId(contractId) in setOf(MandateStatus.CLOSED, MandateStatus.CANCELLED)

    override fun mandateId(contractId: String): Long? = dao.findIdByContractId(contractId)
}
