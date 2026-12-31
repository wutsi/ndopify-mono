package com.wutsi.ndopify.listing.server.event

/**
 * Published by `ListingService.verify`, inside its transaction, when a listing is sent for verification
 * (UNDER_VERIFICATION). Carries ids rather than the entity, so listeners reload what they need. [tenantId] is the
 * listing's tenant, since listeners run on a thread that has none.
 */
data class ListingVerificationRequestedEvent(
    val listingId: Long,
    val tenantId: Long,
)
