package com.wutsi.ndopify.listing.server.event

/**
 * Published by `ListingService.publish`, inside its transaction, when a listing is sent for publication (PUBLISHING).
 * Carries ids rather than the entity, so listeners reload what they need. [tenantId] is the listing's tenant, since
 * listeners run on a thread that has none.
 */
data class ListingPublicationRequestedEvent(
    val listingId: Long,
    val tenantId: Long,
)
