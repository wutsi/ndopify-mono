package com.wutsi.ndopify.npc.ui.performance

import com.wutsi.ndopify.agent.dto.AgentPerformance
import com.wutsi.ndopify.listing.dto.ListingType

/** Synthetic performance samples (PRIV-19): Serge's trailing-12-month and all-time rows, zeros and a visits-only type. */
object PerformanceViewFixtures {
    val RENTAL_12M = AgentPerformance(
        listingType = ListingType.RENTAL,
        answeredOffers = 9,
        acceptedOffers = 7,
        mandatesTakenOn = 7,
        inProgressMandates = 2,
        cancelledMandates = 1,
        closedMandates = 4,
        assignedVisits = 15,
        completedVisits = 11,
    )
    val SALE_12M = AgentPerformance(
        listingType = ListingType.SALE,
        answeredOffers = 6,
        acceptedOffers = 5,
        mandatesTakenOn = 5,
        inProgressMandates = 2,
        cancelledMandates = 1,
        closedMandates = 2,
        assignedVisits = 6,
        completedVisits = 4,
    )
    val RENTAL_ALL_TIME = AgentPerformance(
        listingType = ListingType.RENTAL,
        answeredOffers = 15,
        acceptedOffers = 12,
        mandatesTakenOn = 12,
        inProgressMandates = 4,
        cancelledMandates = 2,
        closedMandates = 6,
        assignedVisits = 24,
        completedVisits = 18,
    )
    val SALE_ALL_TIME = AgentPerformance(
        listingType = ListingType.SALE,
        answeredOffers = 8,
        acceptedOffers = 5,
        mandatesTakenOn = 5,
        inProgressMandates = 2,
        cancelledMandates = 1,
        closedMandates = 2,
        assignedVisits = 10,
        completedVisits = 6,
    )
    val ZERO_RENTAL = AgentPerformance(listingType = ListingType.RENTAL)
    val ZERO_SALE = AgentPerformance(listingType = ListingType.SALE)
    val VISITS_ONLY = AgentPerformance(
        listingType = ListingType.RENTAL,
        assignedVisits = 4,
        completedVisits = 2,
    )
}
