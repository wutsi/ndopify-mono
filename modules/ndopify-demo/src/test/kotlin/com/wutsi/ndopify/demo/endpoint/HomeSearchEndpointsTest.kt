package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.customer.dto.SearchCustomerResponse
import com.wutsi.ndopify.demo.DemoTest
import com.wutsi.ndopify.demo.world.Personas
import com.wutsi.ndopify.listing.dto.SearchListingResponse
import com.wutsi.ndopify.listing.dto.SearchListingStatsResponse
import com.wutsi.ndopify.mandate.dto.SearchAssignmentResponse
import com.wutsi.ndopify.mandate.dto.SearchMandateResponse
import com.wutsi.ndopify.mandate.dto.SearchMandateStatsResponse
import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import com.wutsi.ndopify.visit.dto.SearchCoBrokerageVisitResponse
import com.wutsi.ndopify.visit.dto.SearchVisitResponse
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeSearchEndpointsTest : DemoTest() {
    @Test
    fun `AC2 - every home read is empty for the new agent`() {
        val token = signIn(Personas.NEW_AGENT)
        val reads = mapOf(
            "/v1/assignments?agent-id=1001&status=PENDING" to SearchAssignmentResponse(),
            "/v1/mandates?agent-id=1001&status=ACTIVE&limit=50" to SearchMandateResponse(),
            "/v1/mandates/stats?mandate-id=1" to SearchMandateStatsResponse(),
            "/v1/listings?agent-id=1001&limit=20&offset=0" to SearchListingResponse(),
            "/v1/listings/stats?listing-id=1" to SearchListingStatsResponse(),
            "/v1/visits?agent-id=1001&limit=20" to SearchVisitResponse(),
            "/v1/visits/co-brokerage" to SearchCoBrokerageVisitResponse(),
            "/v1/offers/home?agent-id=1001" to SearchAgentOffersResponse(),
            "/v1/customers?id=1&limit=1" to SearchCustomerResponse(),
        )

        reads.forEach { (path, empty) ->
            val response = get(path, token, empty.javaClass)
            assertEquals(200, response.statusCode.value(), path)
            assertEquals(empty, response.body, path)
        }
    }
}
