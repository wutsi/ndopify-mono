package com.wutsi.ndopify.offer.server.event

/**
 * Published by `OfferHandoffService.forward`, inside its transaction, once a buyer-signed offer is handed to the
 * listing's agent (B). Carries ids rather than the entity, so the listener reloads what it needs; [tenantId] is the
 * offer's, since the listener runs on a thread that has none. Its listener (notifying B) is
 * `@TransactionalEventListener(AFTER_COMMIT)`.
 */
data class OfferForwardedEvent(
    val offerId: Long,
    val tenantId: Long,
)
