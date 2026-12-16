package com.wutsi.ndopify.visit.dto

import org.springframework.web.bind.annotation.BindParam
import java.time.Instant

data class SearchVisitRequest(
    @param:BindParam("mandate-id") val mandateIds: List<Long> = emptyList(),
    @param:BindParam("match-id") val matchIds: List<Long> = emptyList(),
    @param:BindParam("listing-id") val listingIds: List<Long> = emptyList(),
    @param:BindParam("agent-id") val agentIds: List<Long> = emptyList(),
    @param:BindParam("customer-id") val customerIds: List<Long> = emptyList(),
    @param:BindParam("status") val statuses: List<VisitStatus> = emptyList(),

    @param:BindParam("scheduled-from") val scheduledFrom: Instant? = null,
    @param:BindParam("scheduled-to") val scheduledTo: Instant? = null,

    val limit: Int = 20,
    val offset: Int = 0,

    /**
     * Keeps recent ended visits from this instant (inclusive). Only `EXPIRED` (expiry at or after it) and `COMPLETED`
     * (checked out at or after it) are affected; other statuses are unaffected.
     */
    @param:BindParam("ended-from") val endedFrom: Instant? = null,
)
