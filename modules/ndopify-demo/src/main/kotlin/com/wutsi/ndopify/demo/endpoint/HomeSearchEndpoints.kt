package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.customer.dto.SearchCustomerResponse
import com.wutsi.ndopify.listing.dto.SearchListingResponse
import com.wutsi.ndopify.listing.dto.SearchListingStatsResponse
import com.wutsi.ndopify.match.dto.SearchMatchResponse
import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import com.wutsi.ndopify.offer.dto.SearchOfferResponse
import com.wutsi.ndopify.visit.dto.SearchCoBrokerageVisitResponse
import com.wutsi.ndopify.visit.dto.SearchVisitResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The searches of Partner Central's home (Espace agent) and mandate page that no persona has data for yet: each answers
 * an empty list for every persona, whatever its filters, so the pages show their empty states. A story that gives one
 * of them data moves it to its own controller, which filters by the signed-in persona ([MandateEndpoints],
 * [AssignmentEndpoints]).
 */
@RestController
class HomeSearchEndpoints {
    @GetMapping("/v1/listings")
    fun listings() = SearchListingResponse()

    @GetMapping("/v1/listings/stats")
    fun listingStats() = SearchListingStatsResponse()

    @GetMapping("/v1/visits")
    fun visits() = SearchVisitResponse()

    @GetMapping("/v1/visits/co-brokerage")
    fun coBrokerageVisits() = SearchCoBrokerageVisitResponse()

    @GetMapping("/v1/matches")
    fun matches() = SearchMatchResponse()

    @GetMapping("/v1/offers")
    fun searchOffers() = SearchOfferResponse()

    @GetMapping("/v1/offers/home")
    fun offers() = SearchAgentOffersResponse()

    @GetMapping("/v1/customers")
    fun customers() = SearchCustomerResponse()
}
