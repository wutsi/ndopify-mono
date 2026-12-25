package com.wutsi.ndopify.contract.server.dao

import com.wutsi.ndopify.contract.server.domain.ContractRenewalEntity
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository

@Repository
interface ContractRenewalRepository : CrudRepository<ContractRenewalEntity, String> {
    // Oldest first, the order the contract renewed
    fun findByContractIdOrderByRenewedAtAsc(contractId: String): List<ContractRenewalEntity>
}
