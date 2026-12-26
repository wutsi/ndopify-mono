package com.wutsi.ndopify.offer.server.domain

import com.wutsi.ndopify.offer.dto.OfferStatus
import java.util.Date

/** The offer's two customer e-mails: the buyer's (on send) or the owner's (on transmission). */
enum class OfferEmailSide { BUYER, OWNER }

/** Whether the offer still waits for this side's customer to answer before the deadline: its e-mail is worth sending. */
fun OfferEntity.awaits(side: OfferEmailSide, now: Date): Boolean = when (side) {
    OfferEmailSide.BUYER -> status == OfferStatus.AWAITING_BUYER && deadline?.before(now) != true
    OfferEmailSide.OWNER -> status == OfferStatus.WITH_OWNER && ownerDeadline?.before(now) != true
}
