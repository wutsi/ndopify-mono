package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.ui.mandate.MandateRules

/**
 * The newest offer of an accepted match, as the match card shows it: its linked number and its badge. [href] is the
 * offer's page; the card is absent from [MatchOfferViews.byMatch] when the match has no offer. An [open] offer
 * (draft, awaiting the buyer, signed, with the agent or the owner) holds the property: the card has no *Faire une
 * offre*. [reofferable] is true only for a refusal (the buyer's or the owner's), an expiry or a withdrawal: an
 * acceptance and a competing closure keep the card without an action; a search under offer has none anywhere.
 */
data class MatchOfferCardView(
    val offerId: Long,
    val number: String,
    val href: String,
    val tag: MandateRules.Tag,
    val open: Boolean = true,
    val reofferable: Boolean = false,
)
