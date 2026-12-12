package com.wutsi.ndopify.mandate.dto

enum class MandateStatus {
    UNKNOWN,
    PENDING_CONFIRMATION, // Saved from a public form, waiting for its customer to confirm the e-mail address
    PENDING_ASSIGNMENT,
    ASSIGNED,
    PENDING_APPROVAL,
    APPROVED,
    CLOSED,
    CANCELLED,
    MANUAL_ASSIGNMENT, // Without an agent for too long: assigned by a human
    UNDER_OFFER, // Its offer was accepted by the owner, both mandates park until the sale
}
