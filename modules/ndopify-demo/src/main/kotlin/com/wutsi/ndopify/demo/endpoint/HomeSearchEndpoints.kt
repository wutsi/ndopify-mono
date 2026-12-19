package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import com.wutsi.ndopify.offer.dto.SearchOfferResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The searches of Partner Central's home (Espace agent) and mandate page that no persona has data for yet: each answers
 * an empty list for every persona, whatever its filters, so the pages show their empty states. A story that gives one
 * of them data moves it to its own controller, which filters by the signed-in persona ([MandateEndpoints],
 * [AssignmentEndpoints], [CustomerEndpoints], [ListingEndpoints], [MatchEndpoints], [VisitEndpoints]).
 */
@RestController
class HomeSearchEndpoints {
    @GetMapping("/v1/offers")
    fun searchOffers() = SearchOfferResponse()

    @GetMapping("/v1/offers/home")
    fun offers() = SearchAgentOffersResponse()
}
