package com.wutsi.ndopify.offer.server.service

/**
 * What an offer's final PDF prints, already worded and formatted in French by [OfferFinalPdfLabels]: one document for
 * both customers. It names the two parties ([OfferFinalPdfParty]: full legal name and e-mail, the only personal
 * contact data it carries) and describes the property ([property] rows) — never a phone number, a postal address
 * other than the property's, an identity document, a file, a path, a URL, an IP address, a user agent or a salt.
 */
data class OfferFinalPdfView(
    val tenantName: String,
    val title: String,
    val documentDate: String,
    val offerNumber: String,
    val listingType: String,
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

/** One party of the offer: the French role label, the full legal name and the e-mail address. */
data class OfferFinalPdfParty(
    val label: String,
    val name: String,
    val email: String,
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
 * One signature's evidence as printed: who signed, the decision and refusal reason/comment when there are any,
 * when, how, the full fingerprint, and the QR code opening its public check page ([qrCodeDataUri]). A refusal has
 * no fingerprint and no QR; a relayed refusal has neither a signature nor a fingerprint, and names no agent.
 */
data class OfferFinalPdfSignature(
    val label: String,
    val legalName: String?,
    val decision: String?,
    val reason: String?,
    val comment: String?,
    val decidedAt: String,
    val method: String,
    val hash: String?,
    val relayed: Boolean,
    val qrCodeDataUri: String?,
)
