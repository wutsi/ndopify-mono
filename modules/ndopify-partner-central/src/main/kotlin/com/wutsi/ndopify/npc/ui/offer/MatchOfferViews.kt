package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.offer.dto.OfferSummary

/**
 * The accepted match cards' offers, keyed by the match they were made from: each match's newest offer (created last,
 * then the highest id), so that a closed offer followed by a new one shows the new one. The *Offres* thread and the
 * match cards read the same summaries, so a match with no offer is simply absent.
 */
object MatchOfferViews {
    fun byMatch(offers: List<OfferSummary>): Map<Long, MatchOfferCardView> =
        offers
            .filter { it.matchId > 0 }
            .groupBy { it.matchId }
            .mapValues { (_, ofMatch) ->
                val offer = ofMatch.maxWith(compareBy<OfferSummary> { it.createdAt.time }.thenBy { it.id })
                MatchOfferCardView(
                    offerId = offer.id,
                    number = offer.number,
                    href = "/offers/${offer.id}",
                    tag = OfferRules.tag(offer.status),
                    open = OfferRules.open(offer.status),
                )
            }
}
