package com.wutsi.ndopify.esignature.client.ndopify

import com.wutsi.ndopify.listing.dto.GetListingResponse
import com.wutsi.ndopify.listing.dto.Listing
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

/**
 * Client for ndopify-server's public listing read (`GET /v1/listings/{id}`), for the property line of the buyer's offer
 * page only: its type, rooms and place. Listings are tenant-scoped (`X-Tenant-ID`, see `RestConfiguration`).
 */
@Service
class NdListingClient(
    @param:Value("\${ndopify.server.api.base-url}") baseUrl: String,

    builder: RestClient.Builder,
) {
    private val rest: RestClient = builder
        .baseUrl(baseUrl)
        .build()

    fun get(id: Long): Listing =
        rest.get()
            .uri("/v1/listings/{id}", id)
            .retrieve()
            .body<GetListingResponse>()
            ?.listing
            ?: Listing()
}
