package com.wutsi.ndopify.stats.server.service

import com.wutsi.ndopify.agent.dto.AgentStats
import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.dao.AssignmentRepository
import com.wutsi.ndopify.mandate.server.dao.EarnedCommissionRepository
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.server.dao.VisitRepository
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Date

/**
 * The live agent-stats read model (#708, PRD-003 §5): aggregate counts per transaction type, from the existing
 * assignments and the visits assigned to the agent, in the current tenant.
 *
 * Definitions (one place for both surfaces): answered assignments are `ACCEPTED`, `DECLINED` and `EXPIRED`
 * assignments (`PENDING` is excluded); mandates taken on are the `ACCEPTED` assignments, split into mutually
 * exclusive *Clôturés* (`CLOSED`), *Annulés* (`CANCELLED`) and *En cours* (any other current mandate status).
 * Visits: every visit assigned to the agent counts in `assignedVisits`, and only `COMPLETED` in `completedVisits`;
 * the transaction type is the listing's `listingType`. The closed-deals value is the raw sum of `finalPrice` over
 * the `ACCEPTED` assignments whose mandate is `CLOSED`, grouped by transaction type: declined/expired assignments,
 * non-closed mandates and unknown listing types contribute nothing, and a legacy closed mandate with a null
 * `finalPrice` counts as closed while contributing 0. An inactive type returns `0`, never `null`. The commissions
 * total is the raw sum of `earnedAmount` over the agent's recorded Earned commissions (#941) of the Listing type,
 * selected by closing date (`closedAt`) at or after the period cutoff (the existing rows keep their start-event
 * cohorts) and `0` when none; another agent's, another Tenant's and an unknown Listing type's records never count.
 *
 * Period cohort: `LAST_12_MONTHS` selects assignments answered/mandates taken on by `AssignmentEntity.modifiedAt`
 * and visits by `VisitEntity.createdAt` at or after the clock's instant minus 12 calendar months in UTC
 * (inclusive), then reads each item's current state; `ALL_TIME` passes no cutoff. Only `RENTAL` then `SALE` are
 * returned, in that order, always both with zeros when empty; any other listing type is ignored.
 */
@Service
class AgentStatsService(
    private val assignmentDao: AssignmentRepository,
    private val visitDao: VisitRepository,
    private val earnedCommissionDao: EarnedCommissionRepository,
    private val clock: Clock,
) {
    /**
     * The agent's raw counts for Location then Vente, in that fixed order. [AssignmentRepository] and
     * [VisitRepository] are tenant-filtered by Hibernate: no row of another tenant is counted.
     */
    fun get(agentId: Long, period: AgentStatsPeriod): List<AgentStats> {
        val from = if (period == AgentStatsPeriod.ALL_TIME) {
            null
        } else {
            Date.from(
                ZonedDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)
                    .minusMonths(12)
                    .toInstant(),
            )
        }

        val assignments = assignmentDao.countByAgentIdAndStatusInSince(agentId, ANSWERED_STATUSES, from)
        val visits = visitDao.countByAgentIdSince(agentId, from)
        val rental = Counts()
        val sale = Counts()

        assignments.forEach { row ->
            val counts = counts(row.listingType, rental, sale) ?: return@forEach
            val total = row.total.toInt()
            counts.answeredAssignments += total
            if (row.assignmentStatus == AssignmentStatus.ACCEPTED) {
                counts.acceptedAssignments += total
                counts.mandatesTakenOn += total
                when (row.mandateStatus) {
                    MandateStatus.CLOSED -> {
                        counts.closedMandates += total
                        counts.closedDealsValue += row.closedDealsValue
                    }
                    MandateStatus.CANCELLED -> counts.cancelledMandates += total
                    else -> counts.inProgressMandates += total
                }
            }
        }
        visits.forEach { row ->
            val counts = counts(row.listingType, rental, sale) ?: return@forEach
            val total = row.total.toInt()
            counts.assignedVisits += total
            if (row.status == VisitStatus.COMPLETED) {
                counts.completedVisits += total
            }
        }
        earnedCommissionDao.sumEarnedAmountByAgentIdSince(agentId, from).forEach { row ->
            val counts = counts(row.listingType, rental, sale) ?: return@forEach
            counts.earnedCommissions += row.total
        }

        return listOf(rental.toStats(ListingType.RENTAL), sale.toStats(ListingType.SALE))
    }

    private fun counts(type: ListingType, rental: Counts, sale: Counts): Counts? =
        when (type) {
            ListingType.RENTAL -> rental
            ListingType.SALE -> sale
            else -> null
        }

    private class Counts {
        var answeredAssignments = 0
        var acceptedAssignments = 0
        var mandatesTakenOn = 0
        var inProgressMandates = 0
        var cancelledMandates = 0
        var closedMandates = 0
        var assignedVisits = 0
        var completedVisits = 0
        var closedDealsValue = 0L
        var earnedCommissions = 0L

        fun toStats(type: ListingType) = AgentStats(
            listingType = type,
            answeredAssignments = answeredAssignments,
            acceptedAssignments = acceptedAssignments,
            mandatesTakenOn = mandatesTakenOn,
            inProgressMandates = inProgressMandates,
            cancelledMandates = cancelledMandates,
            closedMandates = closedMandates,
            assignedVisits = assignedVisits,
            completedVisits = completedVisits,
            closedDealsValue = closedDealsValue,
            earnedCommissions = earnedCommissions,
        )
    }

    private companion object {
        val ANSWERED_STATUSES =
            listOf(AssignmentStatus.ACCEPTED, AssignmentStatus.DECLINED, AssignmentStatus.EXPIRED)
    }
}
