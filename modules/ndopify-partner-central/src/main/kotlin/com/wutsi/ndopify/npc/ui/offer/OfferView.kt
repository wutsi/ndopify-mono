package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.npc.ui.mandate.MandateRules

/**
 * An offer as its page shows it: its number, its type, the fixed property and its terms, already formatted, then what
 * happened to it since it was sent. [state] picks the page's panel: `draft`, `awaiting`, `signed`, `refused`,
 * `withdrawn`, `expired`, or `other` for a status the page doesn't know. The actions ([editable], [deletable],
 * [sendable], [withdrawable], [reofferUrl]) are only the mandate's agent's: an admin reads, never writes.
 */
data class OfferView(
    val id: Long,
    val number: String,
    val tag: MandateRules.Tag,
    val state: String,
    /** "Location" or "Vente". */
    val typeLabel: String,
    /** The property's label, or "Annonce n° {listingId}" when the listing can't be read. */
    val listingTitle: String,
    /** "Bonapriso, Douala"; null when the listing can't be read. */
    val place: String?,
    val listingUrl: String,
    /** The listing's id, for the reference "annonce n° …". */
    val listingId: Long,
    /** The offer's conditions, in the prototype's order; the comment is multiline. Frozen once sent. */
    val terms: List<ReviewRowView>,
    val documents: List<OfferDocumentView>,
    val createdAt: String,
    val customerName: String?,
    /** "9 déc. 2026 à 14:32"; null for a draft. */
    val sentAt: String?,
    /** The date the buyer must answer by, a date only; null for a draft. */
    val deadline: String?,
    /** "11 déc. 2026 à 08:40"; null unless withdrawn. */
    val withdrawnAt: String?,
    val buyerSignature: OfferSignatureView?,
    val refusal: OfferRefusalView?,
    val editable: Boolean,
    val deletable: Boolean,
    /** A draft: *Envoyer au client*. */
    val sendable: Boolean,
    /** Awaiting the buyer and not past its deadline, or signed by him: *Retirer l'offre*. */
    val withdrawable: Boolean,
    /** A closed offer's *Faire une nouvelle offre*, back to the form of the same accepted match; null otherwise. */
    val reofferUrl: String?,
    val mandateId: Long,
)

/** The buyer's signature as A's page shows it: the signer, the date and time, the hash and the QR code's links. */
data class OfferSignatureView(
    val legalName: String,
    val decidedAt: String,
    val hash: String,
    /** The QR code's image; null when the server stored none. */
    val qrCodeUrl: String?,
    /** The public check page the QR code opens. */
    val verifyUrl: String?,
)

/** The buyer's refusal: its date and time, and his comment shown as *Précisions*, null without one. */
data class OfferRefusalView(
    val decidedAt: String,
    val comment: String?,
)
