package com.wutsi.ndopify.esignature.ui.offer

/**
 * The refusal's confirmation: the consent and the hash the sign step carried to it, and the buyer's optional
 * *Précisions* ([comment], 500 characters at most), shown to his agent only.
 */
data class OfferRefuseForm(
    val consent: String? = null,
    val contentHash: String? = null,
    val comment: String? = null,
)
