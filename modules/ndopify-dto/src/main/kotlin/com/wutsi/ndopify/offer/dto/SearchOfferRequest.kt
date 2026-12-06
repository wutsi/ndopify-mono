package com.wutsi.ndopify.offer.dto

import org.springframework.web.bind.annotation.BindParam

data class SearchOfferRequest(
    @param:BindParam("mandate-id") val mandateId: Long? = null,
    @param:BindParam("listing-mandate-id") val listingMandateId: Long? = null,
    val limit: Int = 20,
    val offset: Int = 0,
)
