package com.wutsi.ndopify.esignature.ui.offer

/**
 * What `offer.html` shows (model attribute `view`), dates and amounts already in the tenant's formats. Only the `sign`,
 * `refuse` and `signed` steps carry the offer; the sign-in steps, `not-yours` and the closed states (`refused`,
 * `withdrawn`, `expired`) carry nothing of it. Never a contact detail nor the identity of the listing's agent or owner.
 */
data class OfferSignView(
    val step: String,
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
    /** The date the buyer answers by: a date only. */
    val deadline: String? = null,
    /** The hash of the terms shown, posted back by the sign and refuse forms: set on the `sign` and `refuse` steps only. */
    val contentHash: String? = null,
    /** The buyer's signature and its QR code, on the `signed` step. */
    val signature: OfferSignatureProofView? = null,
    val maskedEmail: String? = null,
    val codeExpiresAt: String? = null,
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

        /** `?step=done`: the page after an answer, which shows the offer's actual state. */
        const val STEP_DONE = "done"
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

/** The buyer's signature: the date and time, the hash, and the QR code to the public check. */
data class OfferSignatureProofView(
    val legalName: String,
    /** "10 déc. 2026 à 09:14". */
    val decidedAt: String,
    val hash: String,
    val qrCodeUrl: String?,
    val verifyUrl: String?,
)
