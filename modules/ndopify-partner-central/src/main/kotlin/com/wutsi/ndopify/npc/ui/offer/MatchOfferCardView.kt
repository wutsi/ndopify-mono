package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.offer.dto.OfferStatus

/**
 * The newest offer of an accepted match, as the match card shows it: its linked number, its compact price and its
 * relevant date (the card's one line, the tenant's compact amount and date), and its badge. [href] is the offer's
 * page; the card is absent from [MatchOfferViews.byMatch] when the match has no offer. [status] is the card's group
 * input, never displayed. An [open] offer (draft, awaiting the buyer, signed, with the agent or the owner) holds the
 * property: the card has no *Faire une offre*. [reofferable] is true only for a refusal (the buyer's or the owner's),
 * an expiry or a withdrawal — or a fall-through: an acceptance and a competing closure keep the card without an
 * action; a search under offer has none anywhere.
 */
data class MatchOfferCardView(
    val offerId: Long,
    val number: String,
    val href: String,
    val tag: MandateRules.Tag,
    val status: OfferStatus,
    val price: String,
    val date: String,
    val open: Boolean = true,
    val reofferable: Boolean = false,

    /** The ended offer's ending date in millis (#731): orders the stayed cards newest ending first; null while live. */
    val endedAt: Long? = null,

    /** A refused (buyer or owner) or expired offer keeps its *Faire une offre* CTA on a stayed card (#731). */
    val reofferableOnClosedListing: Boolean = false,
)
