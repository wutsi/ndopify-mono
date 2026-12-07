package com.wutsi.ndopify.offer.dto

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.refdata.dto.Money
import java.util.Date

/**
 * What a thread shows; the buyer's name and the two answers' dates, never a document nor the terms.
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

    /** The owner's answer deadline; null until the offer reaches him. */
    val ownerDeadline: Date? = null,
    val createdAt: Date = Date(),
    val modifiedAt: Date = Date(),

    /** The search mandate customer's name, the buyer. */
    val customerName: String = "",

    /** When the buyer signed, if he did. */
    val buyerSignedAt: Date? = null,

    /** The owner's answer, [OfferSignatureDecision.UNKNOWN] until he answers. */
    val ownerDecision: OfferSignatureDecision = OfferSignatureDecision.UNKNOWN,

    /** When the owner answered, or when his refusal was relayed. */
    val ownerDecidedAt: Date? = null,

    /** When the offer closed without an answer, or when its accepted deal ended. */
    val closedAt: Date? = null,
    val closeReason: OfferCloseReason = OfferCloseReason.UNKNOWN,

    /** Why the accepted deal fell through; [OfferFallThroughReason.UNKNOWN] unless it did. */
    val fallThroughReason: OfferFallThroughReason = OfferFallThroughReason.UNKNOWN,
)
