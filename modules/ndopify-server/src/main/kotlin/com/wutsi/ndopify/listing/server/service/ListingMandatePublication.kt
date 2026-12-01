package com.wutsi.ndopify.listing.server.service

import com.wutsi.ndopify.listing.server.dao.ListingRepository
import com.wutsi.ndopify.mandate.server.service.MandateListingPublication
import org.springframework.stereotype.Service

/** The listing domain's [MandateListingPublication]: the mandate's listing, once it has a `publishedAt`. */
@Service
class ListingMandatePublication(
    private val dao: ListingRepository,
) : MandateListingPublication {
    override fun isPublished(mandateId: Long): Boolean = dao.existsByMandateIdAndPublishedAtIsNotNull(mandateId)
}
