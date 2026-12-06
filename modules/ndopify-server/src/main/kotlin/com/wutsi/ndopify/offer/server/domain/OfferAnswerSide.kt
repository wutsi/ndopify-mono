package com.wutsi.ndopify.offer.server.domain

/**
 * Which side of an offer's handoff a notification is for: [SEARCH] is the search mandate's agent (A), who made the offer
 * to his buyer; [LISTING] is the listing's agent (B), who received it for his owner. The side picks the copy and the
 * link of the Telegram message / e-mail ([com.wutsi.ndopify.offer.server.bot.OfferAnsweredBotlet],
 * [com.wutsi.ndopify.offer.server.mail.OfferAnsweredMailet]) — never the other side's data.
 */
enum class OfferAnswerSide {
    UNKNOWN,

    /** A, the search mandate's agent. */
    SEARCH,

    /** B, the listing's agent. */
    LISTING,
}
