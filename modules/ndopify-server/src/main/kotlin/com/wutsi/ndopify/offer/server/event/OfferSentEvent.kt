package com.wutsi.ndopify.offer.server.event

/**
 * Published by `OfferSendService.send`, inside its transaction, once a DRAFT offer is sent to its buyer. Carries ids
 * rather than the entity, so the listener reloads what it needs; [tenantId] is the offer's, since the listener runs
 * on a thread that has none. Its listener (e-mailing the buyer) is `@TransactionalEventListener(AFTER_COMMIT)`.
 */
data class OfferSentEvent(
    val offerId: Long,
    val tenantId: Long,
)
