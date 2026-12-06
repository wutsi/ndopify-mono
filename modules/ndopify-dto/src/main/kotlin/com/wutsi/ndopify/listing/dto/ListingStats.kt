package com.wutsi.ndopify.listing.dto

data class ListingStats(
    val listingId: Long = -1,
    val interested: Int = 0,
    val upcomingVisits: Int = 0,
    val completedVisits: Int = 0,

    /**
     * The offers the listing's mandate received, from the buyer's signature on whatever their outcome: the *Offres
     * reçues* set, never one still on the search agent's side.
     */
    val offers: Int = 0,
)
