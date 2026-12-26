package com.wutsi.ndopify.offer.server.event

import com.wutsi.ndopify.offer.server.domain.OfferEmailSide

/**
 * Published by `OfferEmailService.resendEmail`, inside its transaction, when the Agent asks for the waiting customer's
 * e-mail to be sent again (#920). Carries ids and the side, never the entity; [tenantId] is the offer's, since the
 * listener runs on a thread that has none. Its listener (sending the e-mail) is `@TransactionalEventListener(AFTER_COMMIT)`.
 */
data class OfferEmailResentEvent(
    val offerId: Long,
    val tenantId: Long,
    val side: OfferEmailSide,
)
