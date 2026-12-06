package com.wutsi.ndopify.offer.server.service

/**
 * What an offer's final PDF prints, already worded and formatted in French by [OfferFinalPdfLabels]: one document
 * for both customers, so the owner's block is his role only — [OfferFinalPdfSignature.legalName] is null for him —
 * and no contact detail, identity document, file, path, IP address, user agent or salt is ever carried.
 */
data class OfferFinalPdfView(
    val tenantName: String,
    val title: String,
    val documentDate: String,
    val offerNumber: String,
    val listingType: String,
    val propertyLine: String,
    val buyerName: String,
    val ownerRole: String,
    val terms: List<OfferFinalPdfRow>,
    val documents: List<OfferFinalPdfDocument>,
    val hasDocuments: Boolean,
    val buyerSignature: OfferFinalPdfSignature,
    val ownerSignature: OfferFinalPdfSignature,
    val disclaimer: String,
    val documentsNote: String,
)

/** One `label : value` row of the offer's terms. */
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
 * One signature's evidence as printed: who (the buyer only — the owner's `legalName` is null), the decision and
 * refusal reason/comment when there are any, when, how, and the full fingerprint. A refusal has no fingerprint;
 * a relayed refusal has neither a signature nor a fingerprint.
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
)
