package com.wutsi.ndopify.offer.server.domain

import com.wutsi.ndopify.offer.dto.OfferStatus
import java.time.Duration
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
     * An offer enters B's world once the buyer's signature transmits it to the owner, or once A forwards it after a
     * failed automatic hand-off: a buyer-signed offer stays A's alone.
     */
    val RECEIVED = setOf(
        OfferStatus.WITH_AGENT,
        OfferStatus.WITH_OWNER,
        OfferStatus.OWNER_APPROVED,
        OfferStatus.OWNER_REFUSED,
        OfferStatus.CLOSED_BY_ACCEPTANCE,
    )

    /**
     * The search side's offers on the agent home: its own live offers, from the draft to the accepted deal, and
     * every ended outcome — [shownOnHome] keeps the ended ones within the configured grace window. A late
     * `AWAITING_BUYER` or `WITH_OWNER` reads [status]: `EXPIRED` at its passed deadline.
     */
    val HOME_SENT = setOf(
        OfferStatus.DRAFT,
        OfferStatus.AWAITING_BUYER,
        OfferStatus.BUYER_SIGNED,
        OfferStatus.WITH_AGENT,
        OfferStatus.WITH_OWNER,
        OfferStatus.OWNER_APPROVED,
        OfferStatus.BUYER_REFUSED,
        OfferStatus.WITHDRAWN,
        OfferStatus.EXPIRED,
        OfferStatus.OWNER_REFUSED,
        OfferStatus.CLOSED_BY_ACCEPTANCE,
    )

    /**
     * The listing side's received offers on the agent home: another agent's buyer on the agent's listings, live and
     * ended. An `EXPIRED` one is received only once it reached the owner (`transmittedAt`), so the repository admits
     * it separately; a buyer-stage refusal, a withdrawal and a buyer-stage expiry never reach the listing's agent.
     */
    val HOME_RECEIVED = setOf(
        OfferStatus.WITH_AGENT,
        OfferStatus.WITH_OWNER,
        OfferStatus.OWNER_APPROVED,
        OfferStatus.OWNER_REFUSED,
        OfferStatus.CLOSED_BY_ACCEPTANCE,
    )

    /** Whether an accepted deal has ended (closed at its price or fallen through): [OfferEntity.closedAt] says so. */
    fun ended(offer: OfferEntity): Boolean =
        offer.status == OfferStatus.OWNER_APPROVED && offer.closedAt != null

    /**
     * The offer's ending date for the home's grace window, or null while it is still live. It is the owner's deadline
     * for an owner-stage expiry and the buyer's for a buyer-stage one, the refusal date for a buyer refusal, the
     * withdrawal date for a withdrawal, the closure date for an owner refusal and a competing closure, and `closedAt`
     * for an ended accepted deal; a late offer reads [status] first, so its passed deadline is its ending date.
     */
    fun endedAt(offer: OfferEntity, now: Date): Date? =
        when (status(offer, now)) {
            OfferStatus.EXPIRED -> offer.ownerDeadline ?: offer.deadline ?: offer.expiredAt ?: offer.modifiedAt
            OfferStatus.BUYER_REFUSED -> offer.modifiedAt
            OfferStatus.WITHDRAWN -> offer.withdrawnAt ?: offer.modifiedAt
            OfferStatus.OWNER_REFUSED -> offer.closedAt ?: offer.modifiedAt
            OfferStatus.CLOSED_BY_ACCEPTANCE -> offer.closedAt ?: offer.modifiedAt
            OfferStatus.OWNER_APPROVED -> offer.closedAt
            else -> null
        }

    /**
     * Whether the agent home shows the offer: every live offer, and an ended one whose ending date ([endedAt]) is on
     * or after `now` minus [endedDays] days — the window's boundary is inclusive.
     */
    fun shownOnHome(offer: OfferEntity, now: Date, endedDays: Long): Boolean {
        val ending = endedAt(offer, now) ?: return true
        val since = Date(now.time - Duration.ofDays(endedDays).toMillis())
        return !ending.before(since)
    }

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
