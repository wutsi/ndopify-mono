package com.wutsi.ndopify.npc.client.ndopify

import com.wutsi.ndopify.offer.dto.CreateOfferRequest
import com.wutsi.ndopify.offer.dto.CreateOfferResponse
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.offer.dto.SearchOfferResponse
import com.wutsi.ndopify.offer.dto.SendOfferRequest
import com.wutsi.ndopify.offer.dto.UpdateOfferRequest
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

/**
 * Client for the ndopify-server offer endpoints (`/v1/offers`). Offers are tenant-scoped (`X-Tenant-ID`, see
 * `RestConfiguration`); ndopify-server lets the search mandate's agent create, update, delete and send a draft and
 * withdraw a sent offer, and its agent or an admin read it. [search] reads the mandate's thread, newest first.
 */
@Service
class NdOfferClient(
    @Value("\${ndopify.server.api.base-url}") baseUrl: String,

    builder: RestClient.Builder,
) {
    private val rest: RestClient = builder
        .baseUrl(baseUrl)
        .build()

    /** Creates the draft from the accepted match's listing; returns the new offer's id. */
    fun create(request: CreateOfferRequest): Long =
        rest.post()
            .uri("/v1/offers")
            .body(request)
            .retrieve()
            .body<CreateOfferResponse>()
            ?.offerId
            ?: -1

    fun get(id: Long): Offer =
        rest.get()
            .uri("/v1/offers/{id}", id)
            .retrieve()
            .body<GetOfferResponse>()
            ?.offer
            ?: Offer()

    /** The mandate's offers, newest first; never their terms nor their documents. */
    fun search(mandateId: Long): List<OfferSummary> =
        rest.get()
            .uri { uri ->
                uri.path("/v1/offers")
                    .queryParam("mandate-id", mandateId)
                    .queryParam("limit", 100)
                    .build()
            }
            .retrieve()
            .body<SearchOfferResponse>()
            ?.offers
            ?: emptyList()

    /** Updates the draft in place; [UpdateOfferRequest.version] is the one the agent read. */
    fun update(id: Long, request: UpdateOfferRequest) {
        rest.post()
            .uri("/v1/offers/{id}", id)
            .body(request)
            .retrieve()
            .toBodilessEntity()
    }

    /** Deletes the draft and its document references; the property may then receive a new offer. */
    fun delete(id: Long) {
        rest.delete()
            .uri("/v1/offers/{id}", id)
            .retrieve()
            .toBodilessEntity()
    }

    /**
     * Sends the draft to the buyer at the [version] the agent read, freezing its terms. ndopify-server answers 409
     * `OFFER_NOT_DRAFT`, `OFFER_VERSION_CONFLICT`, `MANDATE_NOT_APPROVED`, `MATCH_NOT_ACCEPTED` or
     * `LISTING_NOT_PUBLISHED` when it can't, and sends nothing.
     */
    fun send(id: Long, version: Long) {
        rest.post()
            .uri("/v1/offers/{id}/send", id)
            .body(SendOfferRequest(version = version))
            .retrieve()
            .toBodilessEntity()
    }

    /** Withdraws an offer awaiting the buyer or signed by him; 409 `OFFER_NOT_WITHDRAWABLE` otherwise. */
    fun withdraw(id: Long) {
        rest.post()
            .uri("/v1/offers/{id}/withdraw", id)
            .retrieve()
            .toBodilessEntity()
    }
}
