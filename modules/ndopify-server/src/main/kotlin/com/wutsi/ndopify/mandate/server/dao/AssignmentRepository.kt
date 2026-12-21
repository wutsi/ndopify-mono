package com.wutsi.ndopify.mandate.server.dao

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.domain.AssignmentEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository
import java.util.Date

/** Number of assignments of an agent in a given status. */
interface AgentAssignmentCount {
    val agentId: Long
    val status: AssignmentStatus
    val total: Long
}

/**
 * Number of assignments of an agent, by listing type, assignment status and mandate status, and the raw sum of
 * `MandateEntity.finalPrice` over the matching rows (a legacy null price contributes 0).
 */
interface AgentStatsAssignmentCount {
    val listingType: ListingType
    val assignmentStatus: AssignmentStatus
    val mandateStatus: MandateStatus
    val total: Long
    val closedDealsValue: Long
}

@Repository
interface AssignmentRepository : CrudRepository<AssignmentEntity, Long>, JpaSpecificationExecutor<AssignmentEntity> {
    fun findByMandateAndStatusIn(mandate: MandateEntity, status: List<AssignmentStatus>): List<AssignmentEntity>

    fun existsByMandateAndStatus(mandate: MandateEntity, status: AssignmentStatus): Boolean

    fun countByMandateAndStatus(mandate: MandateEntity, status: AssignmentStatus): Long

    fun countByMandate(mandate: MandateEntity): Long

    /** The assignment's rank among its mandate's assignments: 1 for the first. */
    fun countByMandateAndIdLessThanEqual(mandate: MandateEntity, id: Long): Long

    fun countByMandateAndAgentIdAndStatus(mandate: MandateEntity, agentId: Long, status: AssignmentStatus): Long

    fun existsByMandateAndAgentIdAndStatus(mandate: MandateEntity, agentId: Long, status: AssignmentStatus): Boolean

    fun findByStatusAndExpiresAtBefore(status: AssignmentStatus, date: Date, page: Pageable): List<AssignmentEntity>

    // One query for all the candidates, instead of one per agent
    @Query(
        "SELECT a.agentId AS agentId, a.status AS status, COUNT(a) AS total FROM AssignmentEntity a " +
            "WHERE a.agentId IN :agentIds GROUP BY a.agentId, a.status"
    )
    fun countByAgentIds(agentIds: Collection<Long>): List<AgentAssignmentCount>

    /**
     * Counts the agent's assignments in [statuses], grouped by listing type, assignment status and mandate status, and
     * sums `m.finalPrice` per group (a legacy null price contributes 0). From [from] (the answer/acceptance
     * timestamp, [AssignmentEntity.modifiedAt]) is inclusive; null means all time. Both the assignment and its
     * mandate are tenant-filtered by Hibernate.
     */
    @Query(
        "SELECT m.listingType AS listingType, a.status AS assignmentStatus, m.status AS mandateStatus, " +
            "COUNT(a) AS total, COALESCE(SUM(COALESCE(m.finalPrice, 0)), 0) AS closedDealsValue " +
            "FROM AssignmentEntity a JOIN a.mandate m " +
            "WHERE a.agentId = :agentId AND a.status IN :statuses AND (:from IS NULL OR a.modifiedAt >= :from) " +
            "GROUP BY m.listingType, a.status, m.status"
    )
    fun countByAgentIdAndStatusInSince(
        agentId: Long,
        statuses: Collection<AssignmentStatus>,
        from: Date?,
    ): List<AgentStatsAssignmentCount>
}
