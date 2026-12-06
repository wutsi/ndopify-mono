package com.wutsi.ndopify.esignature.ui.offer

/**
 * The refusal's confirmation: the consent and the hash the answer step carried to it; the buyer's optional
 * *Précisions* ([comment], 500 characters at most); the owner's [reason] (one of [OfferLabels.refusalReasons], required)
 * and optional *Précisions* (1 000 at most), shown to the agents only.
 */
data class OfferRefuseForm(
    val consent: String? = null,
    val contentHash: String? = null,
    val comment: String? = null,
    val reason: String? = null,
)
