package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.ui.common.OriginRules
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.web.core.service.TenantFormatter

/**
 * The accepted match cards' offers, keyed by the match they were made from: each match's newest offer (created last,
 * then the highest id), so that a closed offer followed by a new one shows the new one. The match cards read these
 * summaries, so a match with no offer is simply absent. [reoffer] false (a search under offer) leaves *Faire une
 * offre* out of every card; an accepted or a competing-closed offer never reopens it, except an accepted one whose
 * deal fell through. When given, [back] is the origin carried by each offer's link so the offer page returns there.
 */
object MatchOfferViews {
    /**
     * A Match's newest Offer: created last, then the highest id, so a closed Offer followed by a new one shows the
     * new one. Shared with the listing Proposal card's own-Buyer Offer (#918).
     */
    fun newest(offers: Collection<OfferSummary>): OfferSummary? =
        offers.maxWithOrNull(compareBy<OfferSummary> { it.createdAt.time }.thenBy { it.id })

    fun byMatch(
        offers: List<OfferSummary>,
        formatter: TenantFormatter,
        reoffer: Boolean = true,
        back: String? = null,
    ): Map<Long, MatchOfferCardView> =
        offers
            .filter { it.matchId > 0 }
            .groupBy { it.matchId }
            .mapValues { (_, ofMatch) ->
                val offer = newest(ofMatch)!!
                val fellThrough = OfferRules.fellThrough(offer.status, offer.closedAt, offer.closeReason)
                MatchOfferCardView(
                    offerId = offer.id,
                    number = offer.number,
                    href = OriginRules.withBack("/offers/${offer.id}", back),
                    tag = OfferRules.tag(offer.status, fallThrough = fellThrough),
                    status = offer.status,
                    price = OfferLabels.price(offer, formatter),
                    date = OfferLabels.date(offer, formatter),
                    open = OfferRules.open(offer.status),
                    reofferable = reoffer && (offer.status in OfferLabels.REOPENING || fellThrough),
                    endedAt = OfferLabels.endedAt(offer),
                    reofferableOnClosedListing = reoffer && OfferLabels.reofferableOnClosedListing(offer.status),
                )
            }
}
