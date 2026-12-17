package com.wutsi.ndopify.match.server.service

import java.util.Date

/** Whether an ended offer keeps its ACCEPTED match on the mandate page once the listing left the market (#731). */
fun interface ClosedListingOfferGrace {
    /** The ids of [matchIds] whose newest offer ended within the configured window at [now], inclusive. */
    fun keptMatchIds(matchIds: Collection<Long>, now: Date): Set<Long>
}
