package com.wutsi.ndopify.offer.dto

/**
 * The offer's stage. [DRAFT], [AWAITING_BUYER], [BUYER_SIGNED], [WITH_AGENT] and [WITH_OWNER] are open: at most one
 * open offer per mandate and listing. [BUYER_REFUSED], [WITHDRAWN], [EXPIRED], [OWNER_REFUSED] and
 * [CLOSED_BY_ACCEPTANCE] are closed and final: only the open statuses can change. [OWNER_APPROVED] is accepted: its
 * `closedAt` stays null until the Deal closes or falls through.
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

    /** Signed by the buyer and handed to the listing's agent, waiting for him to transmit it to the owner. */
    WITH_AGENT,

    /** Transmitted to the listing mandate's customer, the owner, waiting for his answer. */
    WITH_OWNER,

    /** Approved by the owner, who accepted the offer; both mandates go under offer. */
    OWNER_APPROVED,

    /** Refused by the owner, or relayed as refused by the listing's agent; closed. */
    OWNER_REFUSED,

    /** A system closure: another offer was accepted, either on the listing or by the buyer. */
    CLOSED_BY_ACCEPTANCE,
}
