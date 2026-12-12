package com.wutsi.ndopify.mandate.dto

data class CreateMandateResponse(
    val mandateId: Long = -1,

    /** True when the mandate waits for its customer to confirm the submitted e-mail address before dispatch. */
    val confirmationRequired: Boolean = false,

    /** How long the confirmation link stays valid, in hours; 0 when no confirmation is required. */
    val confirmationTtlHours: Int = 0,

    /** The submitted address, masked for display (ex: `ra•••@gmail.com`); empty when unavailable. */
    val maskedEmail: String = "",
)
