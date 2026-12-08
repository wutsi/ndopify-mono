package com.wutsi.ndopify.esignature.ui.offer

/**
 * What `offer.html` shows (model attribute `view`), dates and amounts already in the tenant's formats. The offer's
 * terms and documents are carried by the steps that show or prove the frozen offer: the buyer's `sign`, `refuse`,
 * `signed`, `buyer-approved` and `buyer-refused-owner`, and the owner's `owner-review`, `owner-approve-confirm`,
 * `owner-refuse-form`, `owner-approved` and `owner-refused`. The sign-in steps, `not-yours` and the closed states
 * (`refused`, `withdrawn`, `expired`, `owner-expired`, `buyer-closed`, `owner-closed`) carry nothing of it, and
 * `signed-out` carries only the outcome and the side. [owner]
 * says which side is reading, so the page words its errors and flashes for that side. Never a contact detail nor the
 * identity of the other party.
 */
data class OfferSignView(
    val step: String,
    /** True when the link's caller is the offer's owner; false for its buyer. */
    val owner: Boolean = false,
    val number: String? = null,
    /** "Location" or "Vente". */
    val typeLabel: String? = null,
    val sale: Boolean = false,
    /** "Appartement · 2 chambres · Bonapriso, Douala", or "Annonce n° 9008" when the listing can't be read. */
    val propertyLabel: String? = null,
    val customerName: String? = null,
    /** The frozen terms, the buyer first, in the prototype's order. */
    val terms: List<OfferTermView> = emptyList(),
    /** The frozen figures of the documents announced. */
    val documents: List<OfferDocumentView> = emptyList(),
    val signerName: String? = null,
    val signDate: String? = null,
    /** The date the buyer answers by: a date only; null on the owner's steps, which have [ownerDeadline]. */
    val deadline: String? = null,

    /** The owner's answer deadline, a date only; set on his review, never on the buyer's steps. */
    val ownerDeadline: String? = null,
    /** The hash of the terms shown, posted back by the sign, approve and refuse forms: set on the answer steps only. */
    val contentHash: String? = null,
    /** The signature and its QR code, on the buyer's `signed` step and the owner's `owner-approved` step. */
    val signature: OfferSignatureProofView? = null,
    /** The owner's review: the day the buyer answered, a date only. */
    val buyerDecidedDate: String? = null,
    /** The buyer's `buyer-approved`: the day the owner accepted, a date only. */
    val decidedDate: String? = null,
    /** The `buyer-closed` alert's sentence: whose acceptance closed this offer; null on every other step. */
    val closeReasonLabel: String? = null,
    /** The owner's refusal lists these reasons, in the prototype's order. */
    val reasons: List<OfferReasonView> = emptyList(),
    /** True when the listing's agent declared the owner's refusal for him: the owner has no action then. */
    val relayed: Boolean = false,
    /** The relaying agent's name, for a relayed refusal only. */
    val relayedBy: String? = null,
    val maskedEmail: String? = null,
    val codeExpiresAt: String? = null,
    /** The completed answer's outcome on `signed-out`; null on every other step. */
    val outcome: String? = null,
) {
    companion object {
        const val STEP_INTRO = "intro"
        const val STEP_CODE = "code"
        const val STEP_NOT_YOURS = "not-yours"
        const val STEP_SIGN = "sign"
        const val STEP_REFUSE = "refuse"
        const val STEP_SIGNED = "signed"
        const val STEP_REFUSED = "refused"
        const val STEP_WITHDRAWN = "withdrawn"
        const val STEP_EXPIRED = "expired"

        /** The owner's decision on the transmitted offer: the review, then the answer's confirmation. */
        const val STEP_OWNER_REVIEW = "owner-review"
        const val STEP_OWNER_APPROVE_CONFIRM = "owner-approve-confirm"
        const val STEP_OWNER_REFUSE_FORM = "owner-refuse-form"
        const val STEP_OWNER_APPROVED = "owner-approved"
        const val STEP_OWNER_REFUSED = "owner-refused"

        /** An offer the owner received that another acceptance closed: no action, the page says why. */
        const val STEP_OWNER_CLOSED = "owner-closed"

        /** The owner's deadline passed, or the offer expired after it reached him: shared by both sides. */
        const val STEP_OWNER_EXPIRED = "owner-expired"

        /** The buyer's read once the owner answered. */
        const val STEP_BUYER_APPROVED = "buyer-approved"
        const val STEP_BUYER_REFUSED_OWNER = "buyer-refused-owner"

        /** An offer the buyer can no longer answer because another offer was accepted. */
        const val STEP_BUYER_CLOSED = "buyer-closed"

        /** `?step=done`: the page after an answer, which shows the offer's actual state. */
        const val STEP_DONE = "done"

        /** After a completed answer cleared the session: only the outcome and the side are carried. */
        const val STEP_SIGNED_OUT = "signed-out"
    }
}

/** One row of the offer's conditions; a comment keeps its line breaks. */
data class OfferTermView(
    val label: String,
    val value: String,
    val multiline: Boolean = false,
)

/** One document the offer announces: its type, its title and its frozen figures, never a file, a page or a URL. */
data class OfferDocumentView(
    val typeLabel: String,
    val title: String,
    /** "Salaire net : 450 000 FCFA", in the server's order. */
    val figures: List<String>,
)

/** One reason the owner may refuse for: the posted value and its French label. */
data class OfferReasonView(
    val value: String,
    val label: String,
)

/** One side's signature: the date and time, the hash, and the QR code to the public check. */
data class OfferSignatureProofView(
    val legalName: String,
    /** "10 déc. 2026 à 09:14". */
    val decidedAt: String,
    val hash: String,
    val qrCodeUrl: String?,
    val verifyUrl: String?,
)
