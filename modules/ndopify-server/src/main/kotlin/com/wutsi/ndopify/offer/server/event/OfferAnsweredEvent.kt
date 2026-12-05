package com.wutsi.ndopify.offer.server.event

/** How an offer sent to its buyer ended: he signed it, refused it, or let its deadline pass. */
enum class OfferAnswerOutcome {
    SIGNED,
    REFUSED,
    EXPIRED,
}

/**
 * Published inside the transaction that closes the buyer's side of an offer: his signature or refusal
 * (`OfferAnswerService`), or its expiry. Carries ids rather than the entity, so a listener reloads what it needs;
 * [tenantId] is the offer's, since an after-commit listener runs on a thread that has none. Never the buyer's comment
 * nor his evidence.
 */
data class OfferAnsweredEvent(
    val offerId: Long,
    val tenantId: Long,
    val outcome: OfferAnswerOutcome,
)
