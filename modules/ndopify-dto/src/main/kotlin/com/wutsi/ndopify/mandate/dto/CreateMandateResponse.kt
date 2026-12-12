package com.wutsi.ndopify.mandate.dto

/**
 * The id of the created mandate, and whether its customer must confirm the submitted address.
 *
 * The three confirmation fields are nullable on purpose: a mandate response from a server deployed before this story
 * omits them, and an older reader of a newer response ignores them (API-3). A null [confirmationRequired] means "no
 * confirmation required", as [confirmationRequired] defaults to false on the server.
 */
data class CreateMandateResponse(
    val mandateId: Long = -1,

    /** True when the mandate waits for its customer to confirm the submitted e-mail address before dispatch. */
    val confirmationRequired: Boolean? = null,

    /** How long the confirmation link stays valid, in hours; null when no confirmation is required. */
    val confirmationTtlHours: Int? = null,

    /** The submitted address, masked for display (ex: `ra•••@gmail.com`); null when unavailable. */
    val maskedEmail: String? = null,
)
