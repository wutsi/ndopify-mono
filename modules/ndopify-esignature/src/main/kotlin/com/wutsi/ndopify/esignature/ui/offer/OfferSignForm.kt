package com.wutsi.ndopify.esignature.ui.offer

/**
 * The sign step's one form: [action] is the button pressed (`sign` or `refuse`), [consent] the box (`yes` when ticked),
 * [contentHash] the hash of the terms the page showed, sent back to ndopify-server, which refuses any other. The offer
 * is the link's, never a form field.
 */
data class OfferSignForm(
    val action: String? = null,
    val consent: String? = null,
    val contentHash: String? = null,
)
