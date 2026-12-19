package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.world.DemoLocations
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.refdata.dto.GetLocationResponse
import com.wutsi.ndopify.refdata.dto.SearchLocationRequest
import com.wutsi.ndopify.refdata.dto.SearchLocationResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * `GET /v1/locations` and `GET /v1/locations/{id}` over [DemoLocations]: public reference data, like the server's.
 * The search applies the filters Partner Central sends (`q` as a case-insensitive name prefix, `id`, `parent-id`,
 * `type`, `country`), then `offset` and `limit`. An unknown id is a 404.
 */
@RestController
@RequestMapping("/v1/locations")
class LocationEndpoints {
    @GetMapping
    fun search(@ModelAttribute request: SearchLocationRequest): SearchLocationResponse {
        val locations = DemoLocations.all
            .filter { request.keyword.isNullOrEmpty() || it.name.startsWith(request.keyword!!, ignoreCase = true) }
            .filter { request.ids.isEmpty() || it.id in request.ids }
            .filter { request.parentId == null || it.parentId == request.parentId }
            .filter { request.types.isEmpty() || it.type in request.types }
            .filter { request.country.isNullOrEmpty() || it.country.equals(request.country, ignoreCase = true) }
            .drop(request.offset)
            .take(request.limit)
        return SearchLocationResponse(locations = locations)
    }

    @GetMapping("/{id}")
    fun get(@PathVariable id: Long): GetLocationResponse =
        GetLocationResponse(
            location = DemoLocations.all.firstOrNull { it.id == id } ?: throw NotFoundException(ErrorCode.LOCATION_NOT_FOUND),
        )
}
