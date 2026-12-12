package com.wutsi.ndopify.mandate.dto

/** What a confirmation link resolves to: unknown/malformed, still open, expired, or already used. */
enum class MandateConfirmationState {
    UNKNOWN,
    READY,
    EXPIRED,
    ALREADY_CONFIRMED,
}
