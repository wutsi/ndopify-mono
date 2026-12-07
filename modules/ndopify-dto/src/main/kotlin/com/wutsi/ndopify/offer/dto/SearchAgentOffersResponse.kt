package com.wutsi.ndopify.offer.dto

/**
 * The signed-in agent's live offers for its home page, each list newest first and summaries only: [received], the offers
 * another agent's buyer made on its listings, and [sent], its own offers from the draft to the accepted deal. An ended
 * offer (refused, withdrawn, expired or closed) is never carried: it stays on its mandate.
 */
data class SearchAgentOffersResponse(
    val received: List<OfferSummary> = emptyList(),
    val sent: List<OfferSummary> = emptyList(),
)
