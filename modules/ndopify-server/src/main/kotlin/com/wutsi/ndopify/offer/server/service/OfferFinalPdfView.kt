package com.wutsi.ndopify.offer.server.service

/**
 * What an offer's final PDF prints, already worded and formatted in French by [OfferFinalPdfLabels]: one document for
 * both customers. It names the two parties ([OfferFinalPdfParty]: full legal name, e-mail and the masked identity
 * their mandate holds — the only personal data it carries) and describes the property ([property] rows) — never a
 * phone number, a postal address other than the property's, an identity document, a full identity number, a file, a
 * path, a URL, an IP address, a user agent or a salt.
 */
data class OfferFinalPdfView(
    val tenantName: String,
    val title: String,
    val documentDate: String,
    val offerNumber: String,
    val parties: List<OfferFinalPdfParty>,
    val property: List<OfferFinalPdfRow>,
    val terms: List<OfferFinalPdfRow>,
    val documents: List<OfferFinalPdfDocument>,
    val hasDocuments: Boolean,
    val buyerSignature: OfferFinalPdfSignature,
    val ownerSignature: OfferFinalPdfSignature,
    val disclaimer: String,
    val documentsNote: String,
)

/** One party of the offer: the French role label, the full legal name, the e-mail address and the masked identity. */
data class OfferFinalPdfParty(
    val label: String,
    val name: String,
    val email: String,
    val identity: String?,
)

/** One `label : value` row of the offer's terms or of the property's description. */
data class OfferFinalPdfRow(
    val label: String,
    val value: String,
)

/** One announced document and the figures read from it, in the field order. */
data class OfferFinalPdfDocument(
    val type: String,
    val title: String?,
    val figures: List<String>,
)

/**
 * One signature's evidence as printed: the answer, its tone, the date, any refusal reason/comment, the relayed
 * refusal's declaration, the full fingerprint, and the QR code opening its public check page
 * ([qrCodeDataUri]). The party is named once, in *Parties*; no signature block repeats a name or prints a
 * verification-method line. A refusal has no fingerprint and no QR; a relayed refusal has neither a signature nor
 * a fingerprint, and names no agent.
 */
data class OfferFinalPdfSignature(
    val label: String,
    val decision: String?,
    val tone: String,
    val reason: String?,
    val comment: String?,
    val decidedAt: String,
    val declaration: String?,
    val hash: String?,
    val qrCodeDataUri: String?,
)
