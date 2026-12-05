package com.wutsi.ndopify.offer.dto

data class SearchOfferResponse(
    val offers: List<OfferSummary> = emptyList(),
    val total: Long = 0,
)
