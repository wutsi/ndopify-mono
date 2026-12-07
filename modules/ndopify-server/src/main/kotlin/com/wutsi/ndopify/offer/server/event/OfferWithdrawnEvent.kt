package com.wutsi.ndopify.offer.server.event

/**
 * Published by `OfferSendService.withdraw`, inside its transaction, when a forwarded offer (`WITH_AGENT`) is withdrawn
 * by the buyer's agent. Carries ids rather than the entity, so the listener reloads what it needs; [tenantId] is the
 * offer's, since the listener runs on a thread that has none. Its listener (notifying the listing's agent) is
 * `@TransactionalEventListener(AFTER_COMMIT)`.
 */
data class OfferWithdrawnEvent(
    val offerId: Long,
    val tenantId: Long,
)
