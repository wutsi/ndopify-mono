package com.wutsi.ndopify.stats.server.endpoint

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.listing.dto.SearchListingStatsRequest
import com.wutsi.ndopify.listing.dto.SearchListingStatsResponse
import com.wutsi.ndopify.listing.server.service.ListingAccessService
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.stats.server.service.ListingStatsService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The listing activity read model ([ListingStatsService]), downstream of the listing domain because it counts
 * matches, visits and received offers. Only the agent of every requested listing may read it
 * ([ListingAccessService.ensureAreAgent]). Errors, in order: 400 [ErrorCode.HTTP_MISSING_PARAMETER] without an id,
 * 404 [ErrorCode.LISTING_NOT_FOUND] for an unknown or another tenant's listing, 403 [ErrorCode.HTTP_ACCESS_DENIED]
 * otherwise.
 */
@RestController
@RequestMapping("/v1/listings")
class ListingStatsEndpoints(
    private val service: ListingService,
    private val accessService: ListingAccessService,
    private val statsService: ListingStatsService,
) {
    @GetMapping("/stats")
    fun stats(@ModelAttribute request: SearchListingStatsRequest): SearchListingStatsResponse {
        if (request.listingIds.isEmpty()) {
            throw BadRequestException(
                error = Error(
                    code = ErrorCode.HTTP_MISSING_PARAMETER,
                    parameter = Parameter(name = "listing-id", type = ParameterType.PARAMETER_TYPE_QUERY),
                )
            )
        }
        val ids = request.listingIds.distinct()
        val listings = service.findAllByIds(ids)
        if (listings.size != ids.size) {
            throw NotFoundException(error = Error(code = ErrorCode.LISTING_NOT_FOUND))
        }
        accessService.ensureAreAgent(listings)
        return SearchListingStatsResponse(stats = statsService.search(ids))
    }
}
