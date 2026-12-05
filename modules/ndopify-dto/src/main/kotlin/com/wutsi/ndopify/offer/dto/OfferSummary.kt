package com.wutsi.ndopify.offer.dto

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.refdata.dto.Money
import java.util.Date

/**
 * What the mandate's *Offres* thread shows; never a document, a path nor the terms.
 */
data class OfferSummary(
    val id: Long = -1,
    val number: String = "",
    val mandateId: Long = -1,
    val matchId: Long = -1,
    val listingId: Long = -1,
    val status: OfferStatus = OfferStatus.UNKNOWN,
    val listingType: ListingType = ListingType.UNKNOWN,
    val price: Money = Money(),

    /** The date the buyer must answer by, once sent. */
    val deadline: Date? = null,
    val createdAt: Date = Date(),
    val modifiedAt: Date = Date(),
)
