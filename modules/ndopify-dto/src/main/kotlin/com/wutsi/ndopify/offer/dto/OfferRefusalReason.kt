package com.wutsi.ndopify.offer.dto

/** Why a customer refuses an offer; [UNKNOWN] when he gave no reason. */
enum class OfferRefusalReason {
    UNKNOWN,

    /** The price or the other amounts. */
    PRICE,

    /** The other terms: the deposit, the duration, the dates. */
    TERMS,

    /** The property is no longer available. */
    PROPERTY_UNAVAILABLE,

    /** Another reason, see the refusal's comment. */
    OTHER,
}
