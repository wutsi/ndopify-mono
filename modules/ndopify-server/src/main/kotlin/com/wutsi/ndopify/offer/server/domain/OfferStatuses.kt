package com.wutsi.ndopify.offer.server.domain

import com.wutsi.ndopify.offer.dto.OfferStatus
import java.util.Date

/**
 * The groups of [OfferStatus] the server's rules read, and the one rule for a *late* offer: still `AWAITING_BUYER`
 * past its deadline or `WITH_OWNER` past the owner's, it is already expired for every read (the agent's, the thread's,
 * the buyer's link) and every rule (answer, withdrawal, the one-open-offer check), before the expiry job writes
 * `EXPIRED`.
 */
object OfferStatuses {
    /** An open offer holds its property: at most one per mandate × listing. The others are closed and final. */
    val OPEN = setOf(
        OfferStatus.DRAFT,
        OfferStatus.AWAITING_BUYER,
        OfferStatus.BUYER_SIGNED,
        OfferStatus.WITH_AGENT,
        OfferStatus.WITH_OWNER,
    )

    /**
     * The offers a listing received, whatever their outcome: B's received thread, read access and the listing's count.
     * An offer enters B's world at the handoff, not at the buyer's signature: it is A's alone until the signature
     * transmits it to the owner, or until A forwards it after a failed automatic hand-off.
     */
    val RECEIVED = setOf(
        OfferStatus.WITH_AGENT,
        OfferStatus.WITH_OWNER,
        OfferStatus.OWNER_APPROVED,
        OfferStatus.OWNER_REFUSED,
        OfferStatus.CLOSED_BY_ACCEPTANCE,
    )

    /**
     * The search side's live offers on the agent home: its own, from the draft to the accepted deal. A late
     * `AWAITING_BUYER` is left out by [isLate], an accepted deal that [ended] by the close or the fall-through.
     */
    val LIVE_SENT = setOf(
        OfferStatus.DRAFT,
        OfferStatus.AWAITING_BUYER,
        OfferStatus.BUYER_SIGNED,
        OfferStatus.WITH_AGENT,
        OfferStatus.WITH_OWNER,
        OfferStatus.OWNER_APPROVED,
    )

    /**
     * The listing side's live received offers on the agent home: another agent's buyer on the agent's listings, from
     * the handoff to the accepted deal. [LIVE_SENT]'s late and [ended] rules apply the same way.
     */
    val LIVE_RECEIVED = setOf(
        OfferStatus.WITH_AGENT,
        OfferStatus.WITH_OWNER,
        OfferStatus.OWNER_APPROVED,
    )

    /** Whether an accepted deal has ended (closed at its price or fallen through): [OfferEntity.closedAt] says so. */
    fun ended(offer: OfferEntity): Boolean =
        offer.status == OfferStatus.OWNER_APPROVED && offer.closedAt != null

    /** Still awaiting its buyer or its owner past the side's deadline: the expiry job has not closed it yet. */
    fun isLate(offer: OfferEntity, now: Date): Boolean =
        (offer.status == OfferStatus.AWAITING_BUYER && offer.deadline?.before(now) == true) ||
            (offer.status == OfferStatus.WITH_OWNER && offer.ownerDeadline?.before(now) == true)

    /**
     * Whether the listing's agent may read the offer: [RECEIVED], or an `EXPIRED` one that reached the owner
     * (`transmittedAt`) — a buyer-stage expiry never did, and stays the search agent's alone.
     */
    fun isReceived(offer: OfferEntity): Boolean =
        offer.status in RECEIVED || (offer.status == OfferStatus.EXPIRED && offer.transmittedAt != null)

    /** The status the offer has at [now]: `EXPIRED` once [isLate], its stored one otherwise. */
    fun status(offer: OfferEntity, now: Date): OfferStatus =
        if (isLate(offer, now)) OfferStatus.EXPIRED else offer.status

    /** Whether the offer still holds its property at [now]: open ([OPEN]) and not [isLate]. */
    fun isOpen(offer: OfferEntity, now: Date): Boolean = status(offer, now) in OPEN
}
