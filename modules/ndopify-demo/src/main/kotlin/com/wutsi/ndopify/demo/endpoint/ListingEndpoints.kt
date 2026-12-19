package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.world.DemoListings
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.listing.dto.GetListingResponse
import com.wutsi.ndopify.listing.dto.ListingCoBrokerage
import com.wutsi.ndopify.listing.dto.SearchListingCoBrokerageRequest
import com.wutsi.ndopify.listing.dto.SearchListingCoBrokerageResponse
import com.wutsi.ndopify.listing.dto.SearchListingImageRequest
import com.wutsi.ndopify.listing.dto.SearchListingImageResponse
import com.wutsi.ndopify.listing.dto.SearchListingRequest
import com.wutsi.ndopify.listing.dto.SearchListingResponse
import com.wutsi.ndopify.listing.dto.SearchListingStatsRequest
import com.wutsi.ndopify.listing.dto.SearchListingStatsResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The listing reads of Partner Central's home, mandate and listing pages (`NdListingClient`), for the signed-in persona
 * ([ListingAccess]). Its writes (create, save a section, send, publish, the photo upload, presign, attach and delete)
 * are not served: they answer `501`, and the page shows its usual error message.
 *
 * The search applies the filters Partner Central sends after the access restriction: `id`, `mandate-id`, `agent-id`,
 * `status`, newest first, then `offset` and `limit`; its `total` is the whole filtered set's. The stats and the
 * co-brokerage shares answer, in their errors' order, `400 HTTP_MISSING_PARAMETER` without an id and
 * `404 LISTING_NOT_FOUND` when one is unknown, then the stats are its agent's only (`403 HTTP_ACCESS_DENIED`) and a
 * share needs each listing readable.
 */
@RestController
@RequestMapping("/v1/listings")
class ListingEndpoints(
    private val access: ListingAccess,
    private val world: DemoListings,
) {
    @GetMapping
    fun search(@ModelAttribute request: SearchListingRequest): SearchListingResponse {
        val restricted = access.restrict(request)
        val listings = world.listings
            .filter { restricted.ids.isEmpty() || it.id in restricted.ids }
            .filter { restricted.mandateIds.isEmpty() || it.mandateId in restricted.mandateIds }
            .filter { restricted.agentId == null || it.agentId == restricted.agentId }
            .filter { restricted.statuses.isEmpty() || it.status in restricted.statuses }
            .sortedByDescending { it.id }
        return SearchListingResponse(
            listings = listings.drop(request.offset).take(request.limit).map { world.summary(it) },
            total = listings.size.toLong(),
        )
    }

    @GetMapping("/{id}")
    fun get(@PathVariable id: Long): GetListingResponse = GetListingResponse(access.read(id))

    @GetMapping("/{id}/images")
    fun images(@PathVariable id: Long, @ModelAttribute request: SearchListingImageRequest): SearchListingImageResponse =
        SearchListingImageResponse(images = access.images(access.read(id), request))

    @GetMapping("/stats")
    fun stats(@ModelAttribute request: SearchListingStatsRequest): SearchListingStatsResponse {
        val ids = required(request.listingIds)
        ids.map { access.find(it) }.forEach { access.own(it) }
        return SearchListingStatsResponse(stats = ids.map { world.stats(it) })
    }

    @GetMapping("/co-brokerage")
    fun coBrokerage(@ModelAttribute request: SearchListingCoBrokerageRequest): SearchListingCoBrokerageResponse {
        val ids = required(request.listingIds)
        ids.forEach { access.find(it) }
        ids.forEach { access.read(it) }
        return SearchListingCoBrokerageResponse(offers = ids.map { ListingCoBrokerage(it, world.coBrokerage(it)) })
    }

    private fun required(ids: List<Long>): List<Long> {
        if (ids.isEmpty()) throw BadRequestException(ErrorCode.HTTP_MISSING_PARAMETER)
        return ids.distinct()
    }
}
