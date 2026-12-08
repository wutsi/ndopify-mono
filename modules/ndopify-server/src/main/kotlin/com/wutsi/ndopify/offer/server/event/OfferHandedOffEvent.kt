package com.wutsi.ndopify.offer.server.event

/**
 * Published by `OfferHandoffService`, inside its transaction, when the buyer's signature hands the offer on:
 * straight to the owner ([toOwner] `true`) or to the listing's agent (B) when a handoff check failed ([toOwner]
 * `false`, A's fallback forward). Carries ids rather than the entity, so the listener reloads what it needs;
 * [tenantId] is the offer's, since the listener runs on a thread that has none. Its listener (notifying B) is
 * `@TransactionalEventListener(AFTER_COMMIT)`.
 */
data class OfferHandedOffEvent(
    val offerId: Long,
    val tenantId: Long,
    val toOwner: Boolean,
)
