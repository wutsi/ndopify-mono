package com.wutsi.ndopify.onboarding.server.dao

import com.wutsi.ndopify.onboarding.server.domain.PositionSelectionEntity
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository

@Repository
interface PositionSelectionRepository : CrudRepository<PositionSelectionEntity, Long> {
    /** The agent's pending selection in the current tenant, if any (tenant-filtered by `@TenantId`). */
    fun findByAgentId(agentId: Long): PositionSelectionEntity?
}
