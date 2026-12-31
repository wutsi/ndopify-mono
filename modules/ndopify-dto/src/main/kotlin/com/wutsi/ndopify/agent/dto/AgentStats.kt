package com.wutsi.ndopify.agent.dto

import com.wutsi.ndopify.listing.dto.ListingType

/**
 * An agent's aggregate stats for one transaction type and one period.
 *
 * Invariants: [acceptedAssignments] <= [answeredAssignments] (pending assignments are excluded);
 * [inProgressMandates] + [cancelledMandates] + [closedMandates] == [mandatesTakenOn]; conversion is
 * [closedMandates] / [mandatesTakenOn]; cancellation is [cancelledMandates] / [mandatesTakenOn];
 * [completedVisits] <= [assignedVisits] (every visit assigned to the agent counts in the denominator). A type whose
 * counts are all zero is inactive. [earnedCommissions] is the recorded commissions total.
 */
data class AgentStats(
    /** The transaction type this row reports: RENTAL (Location) or SALE (Vente). */
    val listingType: ListingType = ListingType.UNKNOWN,
    /** Assignments answered: accepted, declined or expired; pending assignments are excluded. */
    val answeredAssignments: Int = 0,
    /** Accepted assignments. */
    val acceptedAssignments: Int = 0,
    /** Mandates taken on: the agent's accepted assignments, whatever happened after. */
    val mandatesTakenOn: Int = 0,
    /** Mandates taken on that are neither cancelled nor closed. */
    val inProgressMandates: Int = 0,
    /** Mandates cancelled before closing. */
    val cancelledMandates: Int = 0,
    /** Mandates closed after an accepted assignment. */
    val closedMandates: Int = 0,
    /** Every visit assigned to the agent, whatever its status. */
    val assignedVisits: Int = 0,
    /** Visits assigned to the agent whose status is completed. */
    val completedVisits: Int = 0,
    /**
     * Raw sum of `finalPrice` over this type's closed mandates in the period, or `0` when the sum is zero or the
     * type is inactive; `null` only when an older server omits the field. A closed mandate with a legacy null
     * `finalPrice` counts as closed and contributes 0 to the sum.
     */
    val closedDealsValue: Long? = null,
    /**
     * Raw sum of `earnedAmount` over this type's recorded Earned commissions (#941) whose closing date is in the
     * period, or `0` when the sum is zero or the type is inactive; `null` only when an older server omits the field
     * or the caller may not read the agent's earnings (not the agent itself nor an admin). A closed mandate that
     * recorded none (its contract stated no rate, or it closed before the record existed) contributes nothing.
     */
    val earnedCommissions: Long? = null,
)
