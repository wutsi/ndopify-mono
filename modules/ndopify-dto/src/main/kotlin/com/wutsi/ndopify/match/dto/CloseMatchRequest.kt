package com.wutsi.ndopify.match.dto

import com.wutsi.ndopify.refdata.dto.Money

/**
 * The close of an ACCEPTED match's deal, a typed price.
 *
 * @deprecated No mandate closes this way after #520: the accepted offer closes both mandates at its own price
 * ([com.wutsi.ndopify.offer.dto.CloseOfferRequest]). Kept in the published contract for a later release and never sent.
 */
@Deprecated("The accepted offer closes the deal; kept in the published contract until a later release")
data class CloseMatchRequest(
    val finalPrice: Money = Money(),
)
