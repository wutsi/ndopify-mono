package com.wutsi.ndopify.offer.server.domain

import com.wutsi.ndopify.offer.dto.OfferStatus

/** The groups of [OfferStatus] the server's rules read. */
object OfferStatuses {
    /** An open offer holds its property: at most one per mandate × listing. The others are closed and final. */
    val OPEN = setOf(OfferStatus.DRAFT, OfferStatus.AWAITING_BUYER, OfferStatus.BUYER_SIGNED)
}
