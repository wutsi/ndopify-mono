package com.wutsi.ndopify.mandate.dto

import com.wutsi.ndopify.listing.dto.ListingType
import org.springframework.web.bind.annotation.BindParam
import java.time.Instant

data class SearchMandateRequest(
    @param:BindParam("id") val ids: List<Long> = emptyList(),
    @param:BindParam("agent-id") val agentIds: List<Long> = emptyList(),
    @param:BindParam("customer-id") val customerIds: List<Long> = emptyList(),
    @param:BindParam("city-id") val cityIds: List<Long> = emptyList(),
    @param:BindParam("neighborhood-id") val neighborhoodIds: List<Long> = emptyList(),
    @param:BindParam("mandate-type") val mandateType: MandateType? = null,
    @param:BindParam("listing-type") val listingType: ListingType? = null,
    @param:BindParam("status") val statuses: List<MandateStatus> = emptyList(),
    @param:BindParam("offered-to") val offeredTo: Long? = null, // The mandates with a PENDING offer to this agent

    /**
     * Keeps the recently ended mandates from this instant (inclusive): `CLOSED` and `CANCELLED` ones only when their
     * `closedAt` is at or after it. Every other status is unaffected.
     */
    @param:BindParam("closed-from") val closedFrom: Instant? = null,

    val limit: Int = 20,
    val offset: Int = 0,
)
