package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary

/**
 * The accepted match cards' offers, keyed by the match they were made from: each match's newest offer (created last,
 * then the highest id), so that a closed offer followed by a new one shows the new one. The *Offres* thread and the
 * match cards read the same summaries, so a match with no offer is simply absent. [reoffer] false (a search under
 * offer) leaves *Faire une offre* out of every card; an accepted or a competing-closed offer never reopens it, except
 * an accepted one whose deal fell through.
 */
object MatchOfferViews {
    private val REOPENING = setOf(
        OfferStatus.BUYER_REFUSED,
        OfferStatus.EXPIRED,
        OfferStatus.WITHDRAWN,
        OfferStatus.OWNER_REFUSED,
    )

    fun byMatch(offers: List<OfferSummary>, reoffer: Boolean = true): Map<Long, MatchOfferCardView> =
        offers
            .filter { it.matchId > 0 }
            .groupBy { it.matchId }
            .mapValues { (_, ofMatch) ->
                val offer = ofMatch.maxWith(compareBy<OfferSummary> { it.createdAt.time }.thenBy { it.id })
                val fellThrough = OfferRules.fellThrough(offer.status, offer.closedAt, offer.closeReason)
                MatchOfferCardView(
                    offerId = offer.id,
                    number = offer.number,
                    href = "/offers/${offer.id}",
                    tag = OfferRules.tag(offer.status, fallThrough = fellThrough),
                    open = OfferRules.open(offer.status),
                    reofferable = reoffer && (offer.status in REOPENING || fellThrough),
                )
            }
}
