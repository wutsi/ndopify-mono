package com.wutsi.ndopify.npc.ui.performance

import com.wutsi.ndopify.agent.dto.AgentStats
import com.wutsi.ndopify.listing.dto.ListingType

/** Synthetic performance samples (PRIV-19): Serge's trailing-12-month and all-time rows, zeros and a visits-only type. */
object PerformanceViewFixtures {
    val RENTAL_12M = AgentStats(
        listingType = ListingType.RENTAL,
        answeredOffers = 9,
        acceptedOffers = 7,
        mandatesTakenOn = 7,
        inProgressMandates = 2,
        cancelledMandates = 1,
        closedMandates = 4,
        assignedVisits = 15,
        completedVisits = 11,
        closedDealsValue = 18_000_000L,
    )
    val SALE_12M = AgentStats(
        listingType = ListingType.SALE,
        answeredOffers = 6,
        acceptedOffers = 5,
        mandatesTakenOn = 5,
        inProgressMandates = 2,
        cancelledMandates = 1,
        closedMandates = 2,
        assignedVisits = 6,
        completedVisits = 4,
        closedDealsValue = 125_000_000L,
    )
    val RENTAL_ALL_TIME = AgentStats(
        listingType = ListingType.RENTAL,
        answeredOffers = 15,
        acceptedOffers = 12,
        mandatesTakenOn = 12,
        inProgressMandates = 4,
        cancelledMandates = 2,
        closedMandates = 6,
        assignedVisits = 24,
        completedVisits = 18,
        closedDealsValue = 27_000_000L,
    )
    val SALE_ALL_TIME = AgentStats(
        listingType = ListingType.SALE,
        answeredOffers = 8,
        acceptedOffers = 5,
        mandatesTakenOn = 5,
        inProgressMandates = 2,
        cancelledMandates = 1,
        closedMandates = 2,
        assignedVisits = 10,
        completedVisits = 6,
        closedDealsValue = 125_000_000L,
    )
    val ZERO_RENTAL = AgentStats(listingType = ListingType.RENTAL, closedDealsValue = 0L)
    val ZERO_SALE = AgentStats(listingType = ListingType.SALE, closedDealsValue = 0L)
    val VISITS_ONLY = AgentStats(
        listingType = ListingType.RENTAL,
        assignedVisits = 4,
        completedVisits = 2,
        closedDealsValue = 0L,
    )
}
