package com.wutsi.ndopify.offer.dto

/**
 * Why an offer closed without an answer; #519/#520 add their own endings.
 */
enum class OfferCloseReason {
    UNKNOWN,

    /** Another offer on the same listing was accepted. */
    OTHER_OFFER_ACCEPTED,

    /** Another offer of the buyer's own search mandate was accepted. */
    BUYER_ACCEPTED_OTHER_OFFER,

    /** The deal settled at this offer's price: both mandates closed on it (#520). */
    DEAL_CLOSED,

    /** The deal collapsed after the owner accepted: both mandates returned to approved (#519). */
    FALL_THROUGH,
}
