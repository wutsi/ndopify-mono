package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.ui.mandate.MandateRules

/**
 * The offer of an accepted match, as the match card shows it: its linked number and its badge. [href] is the offer's
 * page; the card is absent from [MatchOfferViews.byMatch] when the match has no offer.
 */
data class MatchOfferCardView(
    val offerId: Long,
    val number: String,
    val href: String,
    val tag: MandateRules.Tag,
)
