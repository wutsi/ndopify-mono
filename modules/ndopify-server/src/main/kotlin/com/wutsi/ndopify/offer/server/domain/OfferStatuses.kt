package com.wutsi.ndopify.offer.server.domain

import com.wutsi.ndopify.offer.dto.OfferStatus
import java.util.Date

/**
 * The groups of [OfferStatus] the server's rules read, and the one rule for a *late* offer: still `AWAITING_BUYER`
 * past its deadline, it is already expired for every read (the agent's, the thread's, the buyer's link) and every rule
 * (answer, withdrawal, the one-open-offer check), before the expiry job writes `EXPIRED`.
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

    /** The offers a listing received, whatever their outcome: B's received thread and its page. */
    val RECEIVED = setOf(
        OfferStatus.BUYER_SIGNED,
        OfferStatus.WITH_AGENT,
        OfferStatus.WITH_OWNER,
        OfferStatus.OWNER_APPROVED,
        OfferStatus.OWNER_REFUSED,
        OfferStatus.CLOSED_BY_ACCEPTANCE,
    )

    /** Still awaiting its buyer past its deadline: the expiry job has not closed it yet. */
    fun isLate(offer: OfferEntity, now: Date): Boolean =
        offer.status == OfferStatus.AWAITING_BUYER && offer.deadline?.before(now) == true

    /** The status the offer has at [now]: `EXPIRED` once [isLate], its stored one otherwise. */
    fun status(offer: OfferEntity, now: Date): OfferStatus =
        if (isLate(offer, now)) OfferStatus.EXPIRED else offer.status

    /** Whether the offer still holds its property at [now]: open ([OPEN]) and not [isLate]. */
    fun isOpen(offer: OfferEntity, now: Date): Boolean = status(offer, now) in OPEN
}
