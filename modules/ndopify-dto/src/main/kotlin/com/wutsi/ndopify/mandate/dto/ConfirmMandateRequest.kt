package com.wutsi.ndopify.mandate.dto

data class ConfirmMandateRequest(
    /** The one-time token of the confirmation e-mail; a credential, never logged. */
    val token: String = "",
)
