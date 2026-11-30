package com.wutsi.ndopify.listing.dto

import com.wutsi.ndopify.mandate.dto.CoBrokerage

/** One listing's mandate co-brokerage offer, as another agent reads it. */
data class ListingCoBrokerage(
    val listingId: Long = -1,
    val coBrokerage: CoBrokerage = CoBrokerage(),
)
