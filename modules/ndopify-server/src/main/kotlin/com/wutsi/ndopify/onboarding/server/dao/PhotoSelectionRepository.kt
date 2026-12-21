package com.wutsi.ndopify.onboarding.server.dao

import com.wutsi.ndopify.onboarding.server.domain.PhotoSelectionEntity
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository

@Repository
interface PhotoSelectionRepository : CrudRepository<PhotoSelectionEntity, Long> {
    /** The agent's pending photo-upload selection in the current tenant, if any (tenant-filtered by `@TenantId`). */
    fun findByAgentId(agentId: Long): PhotoSelectionEntity?
}
