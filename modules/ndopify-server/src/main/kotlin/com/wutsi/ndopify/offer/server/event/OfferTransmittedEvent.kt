package com.wutsi.ndopify.offer.server.event

/**
 * Published by `OfferHandoffService`, inside its transaction, once an offer reaches the owner: either the forward's
 * own-inventory collapse (the search agent is also the listing's agent) or a transmit by the listing's agent. Carries
 * ids rather than the entity, so the listener reloads what it needs; [tenantId] is the offer's, since the listener
 * runs on a thread that has none. Its listener (e-mailing the owner) is `@TransactionalEventListener(AFTER_COMMIT)`.
 */
data class OfferTransmittedEvent(
    val offerId: Long,
    val tenantId: Long,
)
