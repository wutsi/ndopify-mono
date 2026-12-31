package com.wutsi.ndopify.mandate.server.dao

import com.wutsi.ndopify.mandate.server.domain.EarnedCommissionEntity
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository

@Repository
interface EarnedCommissionRepository : CrudRepository<EarnedCommissionEntity, Long> {
    /** The Earned commission recorded at Closing for [mandateId], filtered by the current Tenant; null when none. */
    fun findByMandateId(mandateId: Long): EarnedCommissionEntity?
}
