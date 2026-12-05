package com.wutsi.ndopify.npc.client.ndopify

import com.wutsi.ndopify.offer.dto.CreateOfferRequest
import com.wutsi.ndopify.offer.dto.CreateOfferResponse
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.offer.dto.SearchOfferResponse
import com.wutsi.ndopify.offer.dto.UpdateOfferRequest
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

/**
 * Client for the ndopify-server offer endpoints (`/v1/offers`). Offers are tenant-scoped (`X-Tenant-ID`, see
 * `RestConfiguration`); ndopify-server lets the search mandate's agent create, update and delete a draft, and its agent
 * or an admin read it. [search] reads the mandate's thread, newest first.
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
}
