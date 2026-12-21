package com.wutsi.ndopify.mandate.server.service

/**
 * Whether a mandate's listing has been published. Declared by the mandate domain and implemented by the listing
 * domain ([com.wutsi.ndopify.listing.server.service.ListingMandatePublication]), so that the mandate never depends
 * on the listing one: the co-brokerage share and the visit fee freeze through this interface only.
 */
interface MandateListingPublication {
    /** True once the mandate's listing was published (PUBLISHED, SOLD or RENTED); false without a listing. */
    fun isPublished(mandateId: Long): Boolean
}
