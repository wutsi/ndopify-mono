package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.web.core.service.TenantFormatter

/**
 * The offer line of a match card: the offer's compact price and the date of its relevant step, in the tenant's
 * format. The date is the deadline while the buyer must sign (*AWAITING_BUYER*, and the buyer-stage expiry:
 * *EXPIRED* with no owner deadline), the owner's answer for an approved or refused offer, the closure for a
 * competing closure, the declaration for a fall-through (*Sans suite le …*), and the offer's last change otherwise
 * — a summary carries no send nor withdrawal date of its own.
 */
object OfferLabels {
    /** The closed offers the agent may offer on again: a refusal (the buyer's or the owner's), an expiry, a withdrawal. */
    val REOPENING: Set<OfferStatus> = setOf(
        OfferStatus.BUYER_REFUSED,
        OfferStatus.EXPIRED,
        OfferStatus.WITHDRAWN,
        OfferStatus.OWNER_REFUSED,
    )

    /**
     * The offer's ending date (#731), mirroring ndopify-server's `OfferStatuses.endedAt` for a summary: the owner's
     * deadline (else the buyer's) for an expiry, the last change for a buyer refusal or withdrawal, the closure for
     * an owner refusal or a competing closure, and `closedAt` for an ended accepted deal; null while it is live.
     */
    fun endedAt(offer: OfferSummary): Long? =
        when (offer.status) {
            OfferStatus.EXPIRED -> (offer.ownerDeadline ?: offer.deadline ?: offer.modifiedAt).time
            OfferStatus.BUYER_REFUSED -> offer.modifiedAt.time
            OfferStatus.WITHDRAWN -> offer.modifiedAt.time
            OfferStatus.OWNER_REFUSED -> (offer.closedAt ?: offer.modifiedAt).time
            OfferStatus.CLOSED_BY_ACCEPTANCE -> (offer.closedAt ?: offer.modifiedAt).time
            OfferStatus.OWNER_APPROVED -> offer.closedAt?.time
            else -> null
        }

    /** On a stayed card, *Faire une offre* returns only for a refused (buyer or owner) or expired ended offer. */
    fun reofferableOnClosedListing(status: OfferStatus): Boolean =
        status in setOf(OfferStatus.BUYER_REFUSED, OfferStatus.OWNER_REFUSED, OfferStatus.EXPIRED)

    /** The offer's compact price ("235K FCFA / mois" on a rental, "240M FCFA" on a sale). */
    fun price(offer: OfferSummary, formatter: TenantFormatter): String = MandateLabels.price(offer.price, formatter)

    /**
     * Why another acceptance closed the offer, worded on the listing's side: the buyer accepting another of his
     * offers, or another buyer's offer being accepted on the same listing. Shared by the received thread and the
     * home's ended cards.
     */
    fun closeReasonText(reason: OfferCloseReason): String = when (reason) {
        OfferCloseReason.BUYER_ACCEPTED_OTHER_OFFER -> "votre client a accepté une autre offre"
        else -> "fermée par l'acceptation d'une autre offre"
    }

    /** The offer's step, worded for the card's one line, at the date that step carries (see the class doc). */
    fun date(offer: OfferSummary, formatter: TenantFormatter): String {
        val changed = formatter.date(offer.modifiedAt)
        if (OfferRules.fellThrough(offer.status, offer.closedAt, offer.closeReason)) {
            return "Sans suite le " + formatter.date(offer.closedAt ?: offer.modifiedAt)
        }
        return when (offer.status) {
            OfferStatus.AWAITING_BUYER ->
                offer.deadline?.let { "à signer avant le " + formatter.date(it) } ?: "modifiée le $changed"
            OfferStatus.BUYER_SIGNED -> "signée le $changed"
            OfferStatus.BUYER_REFUSED -> "refusée le $changed"
            OfferStatus.WITHDRAWN -> "retirée le $changed"
            OfferStatus.EXPIRED ->
                if (offer.ownerDeadline != null) {
                    "modifiée le $changed"
                } else {
                    offer.deadline?.let { "non signée avant le " + formatter.date(it) } ?: "modifiée le $changed"
                }
            OfferStatus.WITH_AGENT -> "envoyée à l'agent du bien le $changed"
            OfferStatus.OWNER_APPROVED ->
                "accord du propriétaire le " + formatter.date(offer.ownerDecidedAt ?: offer.modifiedAt)
            OfferStatus.OWNER_REFUSED ->
                "refusée le " + formatter.date(offer.ownerDecidedAt ?: offer.modifiedAt)
            OfferStatus.CLOSED_BY_ACCEPTANCE ->
                "fermée le " + formatter.date(offer.closedAt ?: offer.modifiedAt)
            else -> "modifiée le $changed"
        }
    }
}
