package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.customer.dto.SearchCustomerResponse
import com.wutsi.ndopify.listing.dto.SearchListingResponse
import com.wutsi.ndopify.listing.dto.SearchListingStatsResponse
import com.wutsi.ndopify.mandate.dto.SearchAssignmentResponse
import com.wutsi.ndopify.mandate.dto.SearchMandateResponse
import com.wutsi.ndopify.mandate.dto.SearchMandateStatsResponse
import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import com.wutsi.ndopify.visit.dto.SearchCoBrokerageVisitResponse
import com.wutsi.ndopify.visit.dto.SearchVisitResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The searches of Partner Central's home (Espace agent). The two personas own nothing, so every search answers an
 * empty list, whatever its filters, and the home shows its empty states.
 */
@RestController
class HomeSearchEndpoints {
    @GetMapping("/v1/assignments")
    fun assignments() = SearchAssignmentResponse()

    @GetMapping("/v1/mandates")
    fun mandates() = SearchMandateResponse()

    @GetMapping("/v1/mandates/stats")
    fun mandateStats() = SearchMandateStatsResponse()

    @GetMapping("/v1/listings")
    fun listings() = SearchListingResponse()

    @GetMapping("/v1/listings/stats")
    fun listingStats() = SearchListingStatsResponse()

    @GetMapping("/v1/visits")
    fun visits() = SearchVisitResponse()

    @GetMapping("/v1/visits/co-brokerage")
    fun coBrokerageVisits() = SearchCoBrokerageVisitResponse()

    @GetMapping("/v1/offers/home")
    fun offers() = SearchAgentOffersResponse()

    @GetMapping("/v1/customers")
    fun customers() = SearchCustomerResponse()
}
