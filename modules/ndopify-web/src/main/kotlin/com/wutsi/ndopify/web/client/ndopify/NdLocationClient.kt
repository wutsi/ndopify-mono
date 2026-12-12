package com.wutsi.ndopify.web.client.ndopify

import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.SearchLocationResponse
import com.wutsi.ndopify.web.core.service.LocationCache
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

/**
 * Client for the ndopify-server location endpoints (`/v1/locations`).
 * Locations are global reference data: the `X-Tenant-ID` header added by `RestConfiguration` is ignored by the server.
 */
@Service
class NdLocationClient(
    @Value("\${ndopify.server.api.base-url}") baseUrl: String,

    builder: RestClient.Builder,

    private val cache: LocationCache,
) {
    private val rest: RestClient = builder
        .baseUrl(baseUrl)
        .build()

    /** The locations of [ids], asking the server only for the ids the cache does not hold, in the requested order. */
    fun search(ids: List<Long>): List<Location> {
        val found = cache.lookup(ids) { missing ->
            rest.get()
                .uri { uri ->
                    missing.forEach { uri.queryParam("id", it) }
                    uri.path("/v1/locations")
                        .queryParam("limit", missing.size)
                        .build()
                }
                .retrieve()
                .body<SearchLocationResponse>()
                ?.locations
                ?: emptyList()
        }
        return ids.distinct().mapNotNull { found[it] }
    }
}
