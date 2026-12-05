package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.ui.mandate.MandateRules

/**
 * The newest offer of an accepted match, as the match card shows it: its linked number and its badge. [href] is the
 * offer's page; the card is absent from [MatchOfferViews.byMatch] when the match has no offer. An [open] offer
 * (draft, awaiting the buyer, signed) holds the property: the card has no *Faire une offre*; a closed one keeps its
 * number and badge and the card offers *Faire une offre* again.
 */
data class MatchOfferCardView(
    val offerId: Long,
    val number: String,
    val href: String,
    val tag: MandateRules.Tag,
    val open: Boolean = true,
)
