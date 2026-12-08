package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.npc.ui.mandate.MandateRules

/**
 * The offer received on a listing's mandate, as agent B's page shows it (`offer/received.html`): the property, the
 * buyer's frozen terms in full, one signature block per signed answer (buyer and, once he answered, owner) and the
 * owner's answer. [state] picks the panel: `with-owner` (the signature transmitted the offer: B's normal state),
 * `to-send` (the fallback: the automatic hand-off failed and A sent it on), `expired` (the owner's missed
 * deadline, still relayable), `owner-approved`, `owner-refused`, `closed-by-acceptance`, `closed` (an accepted offer
 * whose deal closed at its price), `sans-suite` (an accepted offer whose deal fell through), or `other`. B follows
 * the owner's answer, transmits a fallback offer and relays; he never accepts, edits, closes nor declares a
 * fall-through, and an admin ([transmittable] and [relayable] false) only reads.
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
    /** The buyer's frozen terms, in full amounts, and the documents it announced. */
    val terms: List<ReviewRowView>,
    val documents: List<OfferDocumentView>,
    /** The frozen price in full, the tenant's money; a monthly price adds " / mois". */
    val price: String,
    /**
     * The signed answers as B's page shows them: one block per signature ndopify-server returned, in its order, with
     * B's labels (*L'acheteur*, *Votre propriétaire*). The dates list keeps only the offer's own dates.
     */
    val signatures: List<OfferSignatureView>,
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
    /** With the agent or the owner: *Mon client refuse*. */
    val relayable: Boolean,
    val listingMandateId: Long,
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

/** The one offer waiting for B: the thread's next action, *Ouvrir et transmettre*. */
data class ReceivedOfferNextView(
    val id: Long,
    val number: String,
    val url: String,
)

/**
 * A listing mandate's *Offres reçues* thread. [offers] null is [unavailable], never an empty thread; [next] is the
 * newest offer with the listing's agent (B's next move), null when nothing waits.
 */
data class ReceivedOfferSectionView(
    val rows: List<ReceivedOfferRowView>,
    val unavailable: Boolean,
    val next: ReceivedOfferNextView? = null,
)
