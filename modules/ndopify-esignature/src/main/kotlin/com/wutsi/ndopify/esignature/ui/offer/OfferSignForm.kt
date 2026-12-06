package com.wutsi.ndopify.esignature.ui.offer

/**
 * An answer step's form: [action] is the button pressed (`sign`, `refuse` or `approve`; null on the owner's approval
 * confirmation), [consent] the box (`yes` when ticked or carried over from the review), [contentHash] the hash of the
 * terms the page showed, sent back to ndopify-server, which refuses any other. The offer is the link's, never a form
 * field.
 */
data class OfferSignForm(
    val action: String? = null,
    val consent: String? = null,
    val contentHash: String? = null,
)
