package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.offer.dto.OfferSummary

/**
 * The accepted match cards' offers, keyed by the match they were made from. The *Offres* thread and the match cards
 * read the same summaries, so a match with no offer is simply absent.
 */
object MatchOfferViews {
    fun byMatch(offers: List<OfferSummary>): Map<Long, MatchOfferCardView> =
        offers
            .filter { it.matchId > 0 }
            .associate { offer ->
                offer.matchId to MatchOfferCardView(
                    offerId = offer.id,
                    number = offer.number,
                    href = "/offers/${offer.id}",
                    tag = OfferRules.tag(offer.status),
                )
            }
}
