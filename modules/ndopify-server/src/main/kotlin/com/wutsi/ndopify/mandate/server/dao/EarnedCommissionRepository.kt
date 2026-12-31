package com.wutsi.ndopify.mandate.server.dao

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.server.domain.EarnedCommissionEntity
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository
import java.util.Date

/** Sum of an agent's recorded Earned commissions, by Listing type. */
interface AgentStatsCommissionTotal {
    val listingType: ListingType
    val total: Long
}

@Repository
interface EarnedCommissionRepository : CrudRepository<EarnedCommissionEntity, Long> {
    /** The Earned commission recorded at Closing for [mandateId], filtered by the current Tenant; null when none. */
    fun findByMandateId(mandateId: Long): EarnedCommissionEntity?

    /**
     * Sums `earnedAmount` of the agent's recorded Earned commissions in [from] (the closing timestamp,
     * [EarnedCommissionEntity.closedAt]) or later; null means all time. Grouped by Listing type; tenant-filtered by
     * Hibernate (no row of another Tenant is counted).
     */
    @Query(
        "SELECT e.listingType AS listingType, COALESCE(SUM(e.earnedAmount), 0) AS total " +
            "FROM EarnedCommissionEntity e " +
            "WHERE e.agentId = :agentId AND (:from IS NULL OR e.closedAt >= :from) " +
            "GROUP BY e.listingType",
    )
    fun sumEarnedAmountByAgentIdSince(agentId: Long, from: Date?): List<AgentStatsCommissionTotal>
}
