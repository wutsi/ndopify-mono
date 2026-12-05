package com.wutsi.ndopify.offer.dto

/**
 * The offer's stage. This slice starts with [DRAFT] only; the negotiation's later stages arrive with their stories.
 */
enum class OfferStatus {
    UNKNOWN,
    DRAFT,
}
