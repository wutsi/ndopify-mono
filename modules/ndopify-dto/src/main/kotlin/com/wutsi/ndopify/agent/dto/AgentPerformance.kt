package com.wutsi.ndopify.agent.dto

import com.wutsi.ndopify.listing.dto.ListingType

/**
 * An agent's aggregate performance for one transaction type and one period.
 *
 * Invariants: [acceptedOffers] <= [answeredOffers] (pending offers are excluded); [inProgressMandates] +
 * [cancelledMandates] + [closedMandates] == [mandatesTakenOn]; conversion is [closedMandates] / [mandatesTakenOn];
 * cancellation is [cancelledMandates] / [mandatesTakenOn]; [completedVisits] <= [assignedVisits] (every visit
 * assigned to the agent counts in the denominator). A type whose counts are all zero is inactive.
 */
data class AgentPerformance(
    /** The transaction type this row reports: RENTAL (Location) or SALE (Vente). */
    val listingType: ListingType = ListingType.UNKNOWN,
    /** Assignment offers answered: accepted, declined or expired; pending offers are excluded. */
    val answeredOffers: Int = 0,
    /** Accepted assignment offers. */
    val acceptedOffers: Int = 0,
    /** Mandates the agent took on: its accepted assignment offers, whatever happened after. */
    val mandatesTakenOn: Int = 0,
    /** Mandates took on that are neither cancelled nor closed. */
    val inProgressMandates: Int = 0,
    /** Mandates cancelled before closing. */
    val cancelledMandates: Int = 0,
    /** Mandates closed after an accepted offer. */
    val closedMandates: Int = 0,
    /** Every visit assigned to the agent, whatever its status. */
    val assignedVisits: Int = 0,
    /** Visits assigned to the agent whose status is completed. */
    val completedVisits: Int = 0,
)
