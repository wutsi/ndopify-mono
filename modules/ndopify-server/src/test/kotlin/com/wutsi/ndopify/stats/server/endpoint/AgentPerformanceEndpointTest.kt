package com.wutsi.ndopify.stats.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.agent.dto.AgentPerformance
import com.wutsi.ndopify.agent.dto.AgentPerformancePeriod
import com.wutsi.ndopify.agent.dto.GetAgentPerformanceResponse
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingType
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals

@Sql(value = ["/db/test/clean.sql", "/db/test/agent/AgentPerformanceEndpointTest.sql"])
class AgentPerformanceEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Test
    fun `AC2 - assignment and mandate metrics follow their definitions per transaction type`() {
        val response = performance()

        assertEquals(AgentPerformancePeriod.LAST_12_MONTHS, response.period)
        assertEquals(listOf(ListingType.RENTAL, ListingType.SALE), response.performances.map { it.listingType })
        val rental = response.performances[0]
        assertEquals(6, rental.answeredOffers)
        assertEquals(4, rental.acceptedOffers)
        assertEquals(4, rental.mandatesTakenOn)
        assertEquals(2, rental.inProgressMandates)
        assertEquals(1, rental.cancelledMandates)
        assertEquals(1, rental.closedMandates)
        assertEquals(
            rental.mandatesTakenOn,
            rental.inProgressMandates + rental.cancelledMandates + rental.closedMandates,
        )
        val sale = response.performances[1]
        assertEquals(5, sale.answeredOffers)
        assertEquals(3, sale.acceptedOffers)
        assertEquals(3, sale.mandatesTakenOn)
        assertEquals(1, sale.inProgressMandates)
        assertEquals(1, sale.cancelledMandates)
        assertEquals(1, sale.closedMandates)
    }

    @Test
    fun `AC3 - visit metrics count every assigned visit in the denominator`() {
        val response = performance()

        assertEquals(7, response.performances[0].assignedVisits)
        assertEquals(1, response.performances[0].completedVisits)
        assertEquals(2, response.performances[1].assignedVisits)
        assertEquals(1, response.performances[1].completedVisits)
    }

    @Test
    fun `AC4 - the 12-month window selects start events with current state while all time includes everything`() {
        val recent = performance()
        val all = performance(period = "ALL_TIME")

        assertEquals(AgentPerformancePeriod.ALL_TIME, all.period)
        assertEquals(expected(ListingType.RENTAL, 6, 4, 4, 2, 1, 1, 7, 1), recent.performances[0])
        assertEquals(expected(ListingType.RENTAL, 7, 5, 5, 2, 1, 2, 8, 2), all.performances[0])
        assertEquals(expected(ListingType.SALE, 5, 3, 3, 1, 1, 1, 2, 1), recent.performances[1])
        assertEquals(expected(ListingType.SALE, 6, 4, 4, 1, 1, 2, 2, 1), all.performances[1])
    }

    @Test
    fun `both types are returned Location then Vente with zeros for an empty type`() {
        val response = performance(30L)

        assertEquals(listOf(ListingType.RENTAL, ListingType.SALE), response.performances.map { it.listingType })
        assertEquals(1, response.performances[0].answeredOffers)
        assertEquals(1, response.performances[0].acceptedOffers)
        assertEquals(1, response.performances[0].closedMandates)
        assertEquals(1, response.performances[0].assignedVisits)
        assertEquals(1, response.performances[0].completedVisits)
        assertEquals(AgentPerformance(listingType = ListingType.SALE), response.performances[1])
    }

    @Test
    fun `AC8 - another agent of the same tenant may read the aggregate`() {
        userId = 12L

        val response = performance()

        assertEquals(6, response.performances[0].answeredOffers)
        assertEquals(3, response.performances[1].acceptedOffers)
    }

    @Test
    fun `AC8 - unknown agent is not found`() {
        val response = rest.getForEntity("/v1/agents/999/performance", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.AGENT_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `AC8 - another tenant's agent is not found`() {
        val response = rest.getForEntity("/v1/agents/90/performance", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.AGENT_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `AC8 - anonymous is unauthorized`() {
        anonymousUser = true

        val response = rest.getForEntity("/v1/agents/20/performance", ErrorResponse::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
    }

    @Test
    fun `unknown period is a bad request`() {
        for (period in listOf("UNKNOWN", "BOGUS")) {
            val response = rest.getForEntity("/v1/agents/20/performance?period=$period", ErrorResponse::class.java)

            assertEquals(HttpStatus.BAD_REQUEST, response.statusCode, period)
            assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code, period)
        }
    }

    @Test
    fun `last 12 months is the default`() {
        val default = performance()
        val explicit = performance(period = "LAST_12_MONTHS")

        assertEquals(AgentPerformancePeriod.LAST_12_MONTHS, default.period)
        assertEquals(explicit, default)
    }

    private fun expected(
        listingType: ListingType,
        answered: Int,
        accepted: Int,
        took: Int,
        progress: Int,
        cancelled: Int,
        closed: Int,
        assigned: Int,
        completed: Int,
    ) = AgentPerformance(
        listingType = listingType,
        answeredOffers = answered,
        acceptedOffers = accepted,
        mandatesTakenOn = took,
        inProgressMandates = progress,
        cancelledMandates = cancelled,
        closedMandates = closed,
        assignedVisits = assigned,
        completedVisits = completed,
    )

    private fun performance(agentId: Long = 20L, period: String? = null): GetAgentPerformanceResponse {
        val url = if (period == null) {
            "/v1/agents/$agentId/performance"
        } else {
            "/v1/agents/$agentId/performance?period=$period"
        }
        val response = rest.getForEntity(url, GetAgentPerformanceResponse::class.java)
        assertEquals(HttpStatus.OK, response.statusCode)
        return response.body!!
    }
}
