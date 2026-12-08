package com.wutsi.ndopify.offer.server.event

/**
 * Published by `OfferHandoffService`, inside its transaction, once an offer reaches the owner: the buyer's
 * signature's automatic hand-off or B's manual transmit, never the fallback forward. Carries ids rather than the
 * entity, so the listener reloads what it needs; [tenantId] is the offer's, since the listener runs on a thread that
 * has none. Its listener (e-mailing the owner) is `@TransactionalEventListener(AFTER_COMMIT)`.
 */
data class OfferTransmittedEvent(
    val offerId: Long,
    val tenantId: Long,
)
