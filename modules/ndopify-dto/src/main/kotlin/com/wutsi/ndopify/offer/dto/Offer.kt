package com.wutsi.ndopify.offer.dto

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.refdata.dto.Money
import java.util.Date

/**
 * A proposal an agent records for its customer's accepted match: the property's rental or sale terms, an optional
 * comment and the mandate's documents whose figures it announces. The property never changes: another property means
 * another offer, made from that match once this one is deleted.
 */
data class Offer(
    val id: Long = -1,
    val number: String = "",
    val mandateId: Long = -1,
    val matchId: Long = -1,
    val listingId: Long = -1,
    val status: OfferStatus = OfferStatus.UNKNOWN,
    val listingType: ListingType = ListingType.UNKNOWN,
    val price: Money = Money(),
    val advanceRent: Int? = null,
    val securityDeposit: Int? = null,
    val leaseTerm: Int? = null,
    val earnestMoney: Money? = null,
    val comment: String? = null,

    /** The mandate documents announced; only an agent who may edit the offer receives them. */
    val documentIds: List<Long> = emptyList(),

    /** The current type, title and extracted figures of those documents, in the mandate's order; never a page, path or URL. */
    val documents: List<OfferDocument> = emptyList(),

    val createdAt: Date = Date(),
    val modifiedAt: Date = Date(),
    val version: Long = 0,
)
