package com.wutsi.ndopify.esignature.ui.verify

/** What `verify-offer.html` shows. Everything but [valid] is null when the signature isn't valid. */
data class VerifyOfferView(
    val valid: Boolean,
    val offerNumber: String? = null,
    val signerName: String? = null,
    val signedAt: String? = null, // "10 décembre 2026 à 09:14", by TenantFormatter
    val signatureHash: String? = null, // the URL's, normalized: only set when the server matched it
)
