package com.wutsi.ndopify.offer.dto

/**
 * The offer's stage. [DRAFT], [AWAITING_BUYER] and [BUYER_SIGNED] are open: at most one open offer per mandate and
 * listing. [BUYER_REFUSED], [WITHDRAWN] and [EXPIRED] are closed and final: the agent makes a new offer instead.
 */
enum class OfferStatus {
    UNKNOWN,
    DRAFT,

    /** Sent to the search mandate's customer, frozen, until he signs, refuses, the agent withdraws it or it expires. */
    AWAITING_BUYER,

    /** Signed by the buyer; read-only. */
    BUYER_SIGNED,

    /** Refused by the buyer; closed. */
    BUYER_REFUSED,

    /** Withdrawn by its agent; closed. */
    WITHDRAWN,

    /** Not answered by the buyer before its deadline; closed. */
    EXPIRED,
}
