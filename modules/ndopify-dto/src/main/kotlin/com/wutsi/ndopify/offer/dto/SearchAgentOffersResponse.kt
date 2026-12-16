package com.wutsi.ndopify.offer.dto

/**
 * The signed-in agent's offers for its home page, each list newest first and summaries only: [received], the offers
 * another agent's buyer made on its listings, and [sent], its own offers from the draft to the accepted deal. It carries
 * live offers and ended offers whose ending date is within the server's configured grace window (3 days by default);
 * [received] never carries a buyer refusal, a withdrawal or a buyer-stage expiry, and an own-inventory offer appears
 * only in [sent].
 */
data class SearchAgentOffersResponse(
    val received: List<OfferSummary> = emptyList(),
    val sent: List<OfferSummary> = emptyList(),
)
