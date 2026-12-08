package com.wutsi.ndopify.offer.dto

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.refdata.dto.Money
import java.util.Date

/**
 * A proposal an agent records for its customer's accepted match: the property's rental or sale terms, an optional
 * comment and the mandate's documents whose figures it announces. The property never changes: another property means
 * another offer, made from that match once this one is closed or deleted. Once sent, its terms and [documents] are the
 * ones frozen at sending.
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

    /**
     * The type, title and extracted figures of those documents, in the mandate's order; never a page, path or URL. Live
     * for a [OfferStatus.DRAFT], frozen at sending afterwards.
     */
    val documents: List<OfferDocument> = emptyList(),

    /** The search mandate customer's name, the buyer. */
    val customerName: String = "",

    /**
     * The listing mandate customer's full name — the owner on a rental, the seller on a sale. Mapped only for the
     * offer's agent-side read; the e-signature buyer and owner reads carry none of the parties below.
     */
    val sellerName: String = "",

    /** The listing's agent — the seller's agent. Mapped only for the offer's agent-side read. */
    val sellerAgentId: Long = -1,

    /** The search mandate's agent — the buyer's agent. Mapped only for the offer's agent-side read. */
    val buyerAgentId: Long = -1,

    val sentAt: Date? = null,

    /** The date the buyer must answer by. */
    val deadline: Date? = null,

    /** The date the owner must answer by, set when the offer is transmitted to him; null until then. */
    val ownerDeadline: Date? = null,
    val withdrawnAt: Date? = null,
    val expiredAt: Date? = null,

    /**
     * The hash of the frozen terms shown on the e-signature link; only that read carries it, and the caller's sign,
     * approve or refuse sends it back.
     */
    val contentHash: String? = null,

    /** The customers' answers, oldest first. */
    val signatures: List<OfferSignature> = emptyList(),

    val createdAt: Date = Date(),
    val modifiedAt: Date = Date(),
    val version: Long = 0,

    /** When the search agent handed the offer to the listing's agent. */
    val forwardedAt: Date? = null,

    /** When the listing's agent sent the offer to the owner. */
    val transmittedAt: Date? = null,

    /**
     * The date the offer reached a terminal closure: an owner refusal (relayed by the listing's agent or not), a
     * closure by acceptance, or the end of an owner-approved deal (its close or its fall-through), [closeReason]
     * saying which. Null while the offer is open, on an owner approval, and on the buyer's own refusal, the withdrawal
     * and the expiry.
     */
    val closedAt: Date? = null,

    /**
     * Why it closed without an answer, or how an accepted deal ended ([OfferCloseReason.DEAL_CLOSED],
     * [OfferCloseReason.FALL_THROUGH]); [OfferCloseReason.UNKNOWN] otherwise.
     */
    val closeReason: OfferCloseReason = OfferCloseReason.UNKNOWN,

    /** Why the accepted deal fell through; [OfferFallThroughReason.UNKNOWN] unless it did. */
    val fallThroughReason: OfferFallThroughReason = OfferFallThroughReason.UNKNOWN,

    /** A's *Précisions* on the fall-through; null without one. */
    val fallThroughComment: String? = null,

    /** Which side of the offer the e-signature link's caller is; only the link read carries it. */
    val callerRole: OfferSignatureRole = OfferSignatureRole.UNKNOWN,
)
