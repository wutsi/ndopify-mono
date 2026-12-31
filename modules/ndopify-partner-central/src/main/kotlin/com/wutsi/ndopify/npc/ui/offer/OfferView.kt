package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.npc.ui.listing.FactView
import com.wutsi.ndopify.npc.ui.listing.SpecView
import com.wutsi.ndopify.npc.ui.mandate.MandateRules

/**
 * An offer as its page shows it: its number, its type, the fixed property and its terms, already formatted, then what
 * happened to it since it was sent. [state] picks the page's panel: `draft`, `awaiting`, `signed`, `refused`,
 * `withdrawn`, `expired`, `with-agent`, `with-owner`, `owner-approved`, `owner-refused`, `closed-by-acceptance`,
 * `closed` (an accepted offer whose deal was closed at its price), `sans-suite` (an accepted offer whose deal fell
 * through), or `other` for a status the page doesn't know.
 *
 * The actions are the side's that may take them: [editable], [deletable], [sendable], [withdrawable] and
 * [resendable] are A's (the search mandate's agent), [forwardable] hands the signed offer to the listing's agent when
 * the automatic hand-off to the owner failed, and [closeable] closes the accepted deal.
 * An admin
 * reads, never writes. A same-Agent Offer carries the listing side's block ([listingSide]): the listing's Agent's
 * next step or answer on the Buyer's Agent's page (#959).
 */
data class OfferView(
    val id: Long,
    val number: String,
    val tag: MandateRules.Tag,
    val state: String,
    /** "Location" or "Vente". */
    val typeLabel: String,
    /** A sale: the close copy says price, never rent. */
    val sale: Boolean,
    /** The property's label, or "Annonce n° {listingId}" when the listing can't be read. */
    val listingTitle: String,
    /** "Bonapriso, Douala"; null when the listing can't be read. */
    val place: String?,
    val listingUrl: String,
    /** The listing's id, for the reference "annonce n° …". */
    val listingId: Long,
    /** The offer's parties (#629): the seller, both agents and the buyer in that order — the signed-in agent omitted. */
    val parties: List<OfferPartyView> = emptyList(),
    /** The offer's conditions, in the prototype's order; the comment is multiline. Frozen once sent. */
    val terms: List<ReviewRowView>,
    val documents: List<OfferDocumentView>,
    /**
     * The listing as read now, for the page's *L'annonce* comparison (#591): its current facts and asking figures,
     * never part of the offer's frozen record above. Null when the listing can't be read — the section stays and
     * says it is unavailable (#629), and the property line keeps the listing number.
     */
    val listing: OfferListingView? = null,
    /** The frozen price in full, the tenant's money; a monthly price adds " / mois". */
    val price: String,
    val createdAt: String,
    val customerName: String?,
    /** "9 déc. 2026 à 14:32"; null for a draft. */
    val sentAt: String?,
    /** The date the buyer must answer by, a date only; null for a draft. */
    val deadline: String?,
    /** The date the owner must answer by, a date only; null until the offer reaches him. */
    val ownerDeadline: String? = null,
    /** The expiry was the owner's missed deadline: the page says so instead of the buyer's sentence. */
    val expiredByOwner: Boolean = false,
    /** "11 déc. 2026 à 08:40"; null unless withdrawn. */
    val withdrawnAt: String?,
    /** "10 déc. 2026"; the buyer's approval date; null unless he signed. */
    val buyerApprovedAt: String? = null,
    val refusal: OfferRefusalView?,
    /** "1 déc. 2026 à 09:14"; null until A hands the offer over. */
    val forwardedAt: String? = null,
    /** "1 déc. 2026 à 09:14"; null until the offer reached the owner. */
    val transmittedAt: String? = null,
    /** The owner's approval; null unless he accepted. */
    val ownerSignature: OfferSignatureView? = null,
    /** "13 déc. 2026"; the owner's approval date; null unless he accepted. */
    val ownerApprovedAt: String? = null,
    /** The owner's refusal, relayed or not; null unless he refused. */
    val ownerRefusal: OfferRefusalView? = null,
    /** A competing offer closed by an acceptance: the sentence naming the side that accepted. */
    val closeReasonLabel: String? = null,
    /** "2 déc. 2026 à 10:00"; the closure's date, or the fall-through's declaration date. */
    val closedAt: String? = null,
    /** "22 déc. 2026"; the deal's close date, a date only; null unless the accepted offer's deal closed. */
    val closedOn: String? = null,
    /** #519: the accepted deal fell through; the reason's label and A's précisions, null otherwise. */
    val fallThroughReasonLabel: String? = null,
    val fallThroughComment: String? = null,
    val editable: Boolean,
    val deletable: Boolean,
    /** A draft: *Envoyer au client*. */
    val sendable: Boolean,
    /** Awaiting the buyer and not past its deadline, or signed by him or forwarded: *Retirer l'offre*. */
    val withdrawable: Boolean,
    /** Awaiting the buyer before its deadline, its Agent may send the Buyer's e-mail again (#920). */
    val resendable: Boolean = false,
    /** Signed by the buyer and the automatic hand-off to the owner failed: *Envoyer à l'agent du bien*. */
    val forwardable: Boolean = false,
    /** The handoff check that failed, in the server's order; `"unknown"` when the page can't name one. */
    val forwardBlocked: String? = null,
    /** #959: the listing side's block on a same-Agent offer; null on any other offer. */
    val listingSide: OfferListingSideView? = null,
    /** The accepted offer may be closed: A reads it, it is not closed and both mandates are under offer. */
    val closeable: Boolean = false,
    /** The close confirmation is open on the page. */
    val closing: Boolean = false,
    /** #519: A may declare the accepted deal sans suite: the same conditions as [closeable]. */
    val fallThroughable: Boolean = false,
    /** The *Sans suite* confirmation is open on the page. */
    val declaring: Boolean = false,
    /** A's own inventory: the search's agent is the listing's agent too. */
    val selfListing: Boolean = false,
    /** A closed offer's *Faire une nouvelle offre*, back to the form of the same accepted match; null otherwise. */
    val reofferUrl: String?,
    val mandateId: Long,
)

/**
 * The listing side's block on a same-Agent offer (#959): the Buyer's Agent keeps the page; what the listing's Agent
 * would read or do sits in this labelled block while the listing mandate allows it. [action] is `"transmit"` while
 * the offer is with the listing's agent, `"resend"` while it awaits the Owner, or null; [linkLabel] and [linkUrl]
 * link the listing once the Owner accepted, under offer.
 */
data class OfferListingSideView(
    val heading: String,
    val body: String,
    val action: String? = null,
    val actionLabel: String? = null,
    val linkLabel: String? = null,
    val linkUrl: String? = null,
)

/**
 * The listing as the offer page reads it now (#591): the property's key facts, the asking figures beside the
 * offer's frozen terms (each read as the listing's current figure, never as part of the offer's record), and the
 * listing page the *Voir l'annonce* link opens.
 */
data class OfferListingView(
    val facts: List<FactView>,
    val asks: List<SpecView>,
    val url: String,
)

/**
 * One party of the offer (#629): its role in the offer's words, its full name, and — for an agent — the tenant's
 * WhatsApp link. A plain info-list row, never the boxed agent card, and never a phone number.
 */
data class OfferPartyView(
    val role: String,
    val name: String,
    val whatsappUrl: String? = null,
)

/**
 * The owner's approval as the offer page shows it: his legal name and the date and time he approved. The signed
 * answers' proofs (hash, QR code) stay on the e-signature portal; the agent pages carry no *Signature* section (#629).
 */
data class OfferSignatureView(
    val legalName: String,
    val decidedAt: String,
)

/**
 * A refusal: its date and time, and the comment shown as *Précisions*, null without one. The owner's refusal also
 * carries its reason's label and, when B declared it for him, the relayed mark and B's name ([relayedBy]).
 */
data class OfferRefusalView(
    val decidedAt: String,
    val comment: String?,
    val reasonLabel: String? = null,
    val relayed: Boolean = false,
    val relayedBy: String? = null,
)
