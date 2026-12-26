package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.offer.dto.OfferStatus

/**
 * The offer received on a listing's mandate, as agent B's page shows it (`offer/received.html`): the property, the
 * offer's parties (#629), the buyer's frozen terms in full, the listing as read now and the owner's answer.
 * [state] picks the panel: `with-owner` (the signature transmitted the offer: B's normal state),
 * `to-send` (the fallback: the automatic hand-off failed and A sent it on), `expired` (the owner's missed
 * deadline), `owner-approved`, `owner-refused`, `closed-by-acceptance`, `closed` (an accepted offer
 * whose deal closed at its price), `sans-suite` (an accepted offer whose deal fell through), or `other`. B follows
 * the owner's answer and transmits a fallback offer; he never accepts, edits, closes nor declares a
 * fall-through, and an admin ([transmittable] false) only reads.
 */
data class ReceivedOfferView(
    val id: Long,
    val number: String,
    val tag: MandateRules.Tag,
    val state: String,
    /** "Location" or "Vente". */
    val typeLabel: String,
    /** A sale: the close copy says price, never rent. */
    val sale: Boolean,
    val listingTitle: String,
    val place: String?,
    val listingUrl: String,
    val listingId: Long,
    /** The buyer's full name, as the offer carries it; never his contact. */
    val customerName: String?,
    /** The offer's parties (#629): the seller, the buyer and the buyer's agent — B, the seller's agent, omitted. */
    val parties: List<OfferPartyView> = emptyList(),
    /** The buyer's frozen terms, in full amounts, and the documents it announced. */
    val terms: List<ReviewRowView>,
    val documents: List<OfferDocumentView>,
    /**
     * The listing as read now, for the page's always-shown *L'annonce* section (#629): its current facts and
     * asking figures. Null when the listing can't be read — the section then says it is unavailable, and the
     * parties (whose ids travel in the offer) survive.
     */
    val listing: OfferListingView? = null,
    /** The frozen price in full, the tenant's money; a monthly price adds " / mois". */
    val price: String,
    /** "10 déc. 2026"; the buyer's approval date; null unless he signed. */
    val buyerApprovedAt: String? = null,
    /** "1 déc. 2026 à 09:14"; null until the offer reached the owner. */
    val transmittedAt: String?,
    /** The owner's answer deadline, a date only; null until the offer reaches him. */
    val ownerDeadline: String? = null,
    /** "13 déc. 2026"; the owner's approval date; null unless he accepted. */
    val ownerApprovedAt: String? = null,
    /** The owner's refusal, relayed or not; null unless he refused. */
    val ownerRefusal: OfferRefusalView?,
    /** "2 déc. 2026 à 10:00"; null unless a competing offer was closed or the accepted deal ended. */
    val closedAt: String?,
    /** A competing offer closed by an acceptance: the sentence naming the owner's other acceptance. */
    val closeReasonLabel: String?,
    /** #519: the fall-through's reason label and A's précisions; null unless the deal fell through. */
    val fallThroughReasonLabel: String? = null,
    val fallThroughComment: String? = null,
    /** The offer is with the listing's agent: *Transmettre au propriétaire*. */
    val transmittable: Boolean,
    /** Awaiting the owner before his deadline on an active listing mandate: *Renvoyer l'e-mail* (#920). */
    val resendable: Boolean = false,
    /** An ended listing mandate's consult-only page (#779): no transmit action and the past/neutral ended wording. */
    val readOnly: Boolean = false,
)

/** One row of a listing mandate's *Offres reçues*: its linked number, short price, buyer, B-tone badge and dates. */
data class ReceivedOfferRowView(
    val id: Long,
    val number: String,
    /** B's page of the offer. */
    val href: String,
    /** Short price, "235K FCFA / mois". */
    val price: String,
    val customerName: String?,
    val tag: MandateRules.Tag,
    /** "accord de l'acheteur le 10 déc. 2026 · réponse attendue". */
    val dateLine: String,
    /** The owner's acceptance or a competing closure's sentence; null otherwise. */
    val answer: String?,
)

/**
 * The received offer a match card carries, keyed by match in [ReceivedOfferViews.byMatch]: the match's newest offer,
 * its linked number, its compact price and its relevant date (the card's one line, the tenant's compact amount and
 * date), B's badge and the buyer. [href] is B's page of the offer. [status] is the card's group input, never
 * displayed; [ended] tells an accepted offer whose deal closed (or fell through) from one still under offer.
 * [transmittable] is true only for an offer with the listing's agent read by that agent: an admin reads the card
 * without *Transmettre au propriétaire*.
 */
data class ReceivedOfferCardView(
    val offerId: Long,
    val number: String,
    val href: String,
    val price: String,
    val date: String,
    val tag: MandateRules.Tag,
    val status: OfferStatus,
    val ended: Boolean,
    val buyerName: String?,
    val transmittable: Boolean,
)

/**
 * A listing mandate's *Offres reçues* thread. [offers] null is [unavailable], never an empty thread. The thread has no
 * next action any more: the offer waiting for B sits on its match card ([ReceivedOfferCardView.transmittable]).
 */
data class ReceivedOfferSectionView(
    val rows: List<ReceivedOfferRowView>,
    val unavailable: Boolean,
)
