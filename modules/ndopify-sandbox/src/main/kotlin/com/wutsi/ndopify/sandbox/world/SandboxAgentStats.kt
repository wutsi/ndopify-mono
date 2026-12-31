package com.wutsi.ndopify.sandbox.world

import com.wutsi.ndopify.agent.dto.AgentStats
import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.visit.dto.VisitStatus
import org.springframework.stereotype.Component
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Date

/**
 * The signed-in persona's agent stats as `ndopify-server`'s `AgentStatsService` computes them (#708, #943), from the
 * world: the agent's answered assignments (ACCEPTED, DECLINED, EXPIRED) and their mandates' current status, the visits
 * assigned to it grouped by their listing's Listing type, the sum of `finalPrice` over its closed accepted mandates,
 * and the sum of the Earned commissions recorded at Closing (#942's `Mandate.earnedCommission`) selected by closing
 * date. `LAST_12_MONTHS` cuts at 12 calendar months before the start in UTC (inclusive); `ALL_TIME` passes no cutoff.
 * Location then Vente, always both, zero-filled; an unknown Listing type is ignored.
 */
@Component
class SandboxAgentStats(
    private val world: SandboxWorld,
    private val mandates: SandboxMandates,
    private val listings: SandboxListings,
    private val visitsAndOffers: SandboxVisitsAndOffers,
) {
    fun of(agentId: Long, period: AgentStatsPeriod): List<AgentStats> {
        val from = if (period == AgentStatsPeriod.ALL_TIME) {
            null
        } else {
            Date.from(ZonedDateTime.ofInstant(world.startedAt, ZoneOffset.UTC).minusMonths(12).toInstant())
        }
        val byType = mapOf(ListingType.RENTAL to Counts(), ListingType.SALE to Counts())
        val mandatesById = mandates.mandates.associateBy { it.id }
        mandates.assignments
            .filter {
                it.agentId == agentId && it.status in ANSWERED_STATUSES &&
                    (from == null || !it.modifiedAt.before(from))
            }
            .forEach { assignment ->
                val mandate = mandatesById[assignment.mandateId] ?: return@forEach
                val counts = byType[mandate.listingType] ?: return@forEach
                counts.answeredAssignments++
                if (assignment.status == AssignmentStatus.ACCEPTED) {
                    counts.acceptedAssignments++
                    counts.mandatesTakenOn++
                    when (mandate.status) {
                        MandateStatus.CLOSED -> {
                            counts.closedMandates++
                            counts.closedDealsValue += mandate.finalPrice ?: 0L
                        }
                        MandateStatus.CANCELLED -> counts.cancelledMandates++
                        else -> counts.inProgressMandates++
                    }
                }
            }
        visitsAndOffers.visits
            .filter { it.agentId == agentId && (from == null || !it.createdAt.before(from)) }
            .forEach { visit ->
                val type = listings.listing(visit.listingId)?.listingType ?: return@forEach
                val counts = byType[type] ?: return@forEach
                counts.assignedVisits++
                if (visit.status == VisitStatus.COMPLETED) {
                    counts.completedVisits++
                }
            }
        mandates.mandates
            .filter {
                it.agentId == agentId && it.status == MandateStatus.CLOSED &&
                    (from == null || it.closedAt?.let { closedAt -> !closedAt.before(from) } == true)
            }
            .forEach { mandate ->
                val counts = byType[mandate.listingType] ?: return@forEach
                counts.earnedCommissions += mandate.earnedCommission?.let { it.earned.amount } ?: 0L
            }
        return listOf(
            byType.getValue(ListingType.RENTAL).toStats(ListingType.RENTAL),
            byType.getValue(ListingType.SALE).toStats(ListingType.SALE),
        )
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
