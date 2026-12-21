package com.wutsi.ndopify.npc.client.ndopify

import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.agent.dto.AgentType
import com.wutsi.ndopify.agent.dto.CreateAgentRequest
import com.wutsi.ndopify.agent.dto.ExperienceLevel
import com.wutsi.ndopify.agent.dto.UpdateAgentRequest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingType
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.RestClient
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class NdAgentClientTest {
    private lateinit var server: MockRestServiceServer
    private lateinit var client: NdAgentClient

    private val request = CreateAgentRequest(
        firstName = "Ray",
        lastName = "Sponsible",
        email = "ray@gmail.com",
        whatsappNumber = "+237670000001",
        mobileMoneyNumber = "+237670000002",
        agentType = AgentType.INDEPENDANT,
        experienceLevel = ExperienceLevel.JUNIOR,
        cityId = 2220957,
        neighborhoodIds = listOf(1001, 1002),
    )

    @BeforeEach
    fun setUp() {
        val builder = RestClient.builder()
        server = MockRestServiceServer.bindTo(builder).build()
        client = NdAgentClient("http://localhost:8080", builder)
    }

    @Test
    fun create() {
        server.expect(requestTo("http://localhost:8080/v1/agents"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(
                content().json(
                    """
                    {
                        "firstName":"Ray",
                        "lastName":"Sponsible",
                        "email":"ray@gmail.com",
                        "whatsappNumber":"+237670000001",
                        "mobileMoneyNumber":"+237670000002",
                        "agentType":"INDEPENDANT",
                        "experienceLevel":"JUNIOR",
                        "cityId":2220957,
                        "neighborhoodIds":[1001,1002]
                    }
                    """.trimIndent(),
                ),
            )
            .andRespond(withSuccess("""{"agentId":42}""", MediaType.APPLICATION_JSON))

        val response = client.create(request)

        server.verify()
        assertEquals(42L, response.agentId)
    }

    @Test
    fun agentAlreadyExists() {
        server.expect(requestTo("http://localhost:8080/v1/agents"))
            .andRespond(
                withStatus(HttpStatus.CONFLICT)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("""{"error":{"code":"${ErrorCode.AGENT_ALREADY_EXISTS}"}}"""),
            )

        val ex = assertFailsWith<HttpClientErrorException.Conflict> { client.create(request) }
        assertEquals(ErrorCode.AGENT_ALREADY_EXISTS, ex.getResponseBodyAs(ErrorResponse::class.java)?.error?.code)
    }

    @Test
    fun badRequest() {
        server.expect(requestTo("http://localhost:8080/v1/agents"))
            .andRespond(withStatus(HttpStatus.BAD_REQUEST))

        assertFailsWith<HttpClientErrorException.BadRequest> { client.create(CreateAgentRequest()) }
    }

    @Test
    fun serverError() {
        server.expect(requestTo("http://localhost:8080/v1/agents"))
            .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR))

        assertFailsWith<HttpServerErrorException> { client.create(request) }
    }

    @Test
    fun get() {
        server.expect(requestTo("http://localhost:8080/v1/agents/30"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    """{"agent":{"id":30,"party":{"id":300,"firstName":"Clarisse","lastName":"Mbarga","email":"clarisse@gmail.com","kycStatus":"VERIFIED","createdAt":0,"modifiedAt":0},""" +
                        """"agentType":"INDEPENDANT","experienceLevel":"SENIOR","biography":"Bio","cityId":1,"neighborhoodIds":[1,2],"whatsappNumber":"+237699123456","telegramConnected":false,""" +
                        """"createdAt":0,"modifiedAt":0,"rating":4.5,"version":1}}""",
                    MediaType.APPLICATION_JSON,
                ),
            )

        val agent = client.get(30)

        assertEquals(30L, agent?.id)
        assertEquals("Clarisse", agent?.party?.firstName)
        server.verify()
    }

    @Test
    fun `get - unknown agent`() {
        server.expect(requestTo("http://localhost:8080/v1/agents/99"))
            .andRespond(withStatus(HttpStatus.NOT_FOUND))

        assertNull(client.get(99))
    }

    @Test
    fun me() {
        server.expect(requestTo("http://localhost:8080/v1/agents/me"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    """{"agent":{"id":20,"party":{"id":100,"firstName":"Ray","lastName":"Sponsible","email":"ray@gmail.com","kycStatus":"VERIFIED","createdAt":0,"modifiedAt":0},"agentType":"INDEPENDANT","biography":"Bio","cityId":1,""" +
                        """"neighborhoodIds":[1,2],"experienceLevel":"SENIOR","whatsappNumber":"+237670000001","telegramConnected":false,""" +
                        """"createdAt":0,"modifiedAt":0,"rating":3.0,"version":2}}""",
                    MediaType.APPLICATION_JSON,
                ),
            )

        val agent = client.me()

        assertEquals(20L, agent?.id)
        assertEquals("Ray", agent?.party?.firstName)
        assertEquals("Bio", agent?.biography)
        assertEquals(listOf(1L, 2L), agent?.neighborhoodIds)
        assertEquals(2L, agent?.version)
        server.verify()
    }

    @Test
    fun `me - not an agent`() {
        server.expect(requestTo("http://localhost:8080/v1/agents/me"))
            .andRespond(
                withStatus(HttpStatus.NOT_FOUND)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("""{"error":{"code":"${ErrorCode.AGENT_NOT_FOUND}"}}"""),
            )

        assertNull(client.me())
    }

    @Test
    fun `me - unauthorized`() {
        server.expect(requestTo("http://localhost:8080/v1/agents/me"))
            .andRespond(withStatus(HttpStatus.UNAUTHORIZED))

        assertFailsWith<HttpClientErrorException.Unauthorized> { client.me() }
    }

    @Test
    fun `me - server error`() {
        server.expect(requestTo("http://localhost:8080/v1/agents/me"))
            .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR))

        assertFailsWith<HttpServerErrorException> { client.me() }
    }

    @Test
    fun `AC1 - stats parses the AgentStats contract from the stats path`() {
        server.expect(requestTo("http://localhost:8080/v1/agents/30/stats?period=ALL_TIME"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    """{"period":"ALL_TIME","performances":[""" +
                        """{"listingType":"RENTAL","answeredOffers":15,"acceptedOffers":12,"mandatesTakenOn":12,"inProgressMandates":4,"cancelledMandates":2,"closedMandates":6,"assignedVisits":24,"completedVisits":18},""" +
                        """{"listingType":"SALE","answeredOffers":8,"acceptedOffers":5,"mandatesTakenOn":5,"inProgressMandates":2,"cancelledMandates":1,"closedMandates":2,"assignedVisits":10,"completedVisits":6}]}""",
                    MediaType.APPLICATION_JSON,
                ),
            )

        val response = client.stats(30, AgentStatsPeriod.ALL_TIME)

        server.verify()
        assertEquals(AgentStatsPeriod.ALL_TIME, response.period)
        assertEquals(listOf(ListingType.RENTAL, ListingType.SALE), response.performances.map { it.listingType })
        assertEquals(15, response.performances[0].answeredOffers)
        assertEquals(12, response.performances[0].acceptedOffers)
        assertEquals(6, response.performances[0].closedMandates)
        assertEquals(18, response.performances[0].completedVisits)
        assertEquals(8, response.performances[1].answeredOffers)
    }

    @Test
    fun `AC4 - stats parses closedDealsValue and treats an omitted field as null`() {
        server.expect(requestTo("http://localhost:8080/v1/agents/30/stats?period=LAST_12_MONTHS"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    """{"period":"LAST_12_MONTHS","performances":[""" +
                        """{"listingType":"RENTAL","answeredOffers":9,"acceptedOffers":7,"mandatesTakenOn":7,"inProgressMandates":2,"cancelledMandates":1,"closedMandates":4,"assignedVisits":15,"completedVisits":11,"closedDealsValue":55000000}]}""",
                    MediaType.APPLICATION_JSON,
                ),
            )
        server.expect(requestTo("http://localhost:8080/v1/agents/30/stats?period=LAST_12_MONTHS"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    """{"period":"LAST_12_MONTHS","performances":[""" +
                        """{"listingType":"RENTAL","answeredOffers":9,"acceptedOffers":7,"mandatesTakenOn":7,"inProgressMandates":2,"cancelledMandates":1,"closedMandates":4,"assignedVisits":15,"completedVisits":11}]}""",
                    MediaType.APPLICATION_JSON,
                ),
            )

        val present = client.stats(30, AgentStatsPeriod.LAST_12_MONTHS)
        val omitted = client.stats(30, AgentStatsPeriod.LAST_12_MONTHS)

        server.verify()
        assertEquals(55_000_000L, present.performances.single().closedDealsValue)
        assertNull(omitted.performances.single().closedDealsValue)
    }

    @Test
    fun `AC2 - stats parses the assignment fields and leaves them null when an older server omits them`() {
        server.expect(requestTo("http://localhost:8080/v1/agents/30/stats?period=ALL_TIME"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    """{"period":"ALL_TIME","performances":[""" +
                        """{"listingType":"RENTAL","answeredOffers":15,"answeredAssignments":15,"acceptedOffers":12,"acceptedAssignments":12,"mandatesTakenOn":12,"inProgressMandates":4,"cancelledMandates":2,"closedMandates":6,"assignedVisits":24,"completedVisits":18}]}""",
                    MediaType.APPLICATION_JSON,
                ),
            )
        server.expect(requestTo("http://localhost:8080/v1/agents/30/stats?period=ALL_TIME"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    """{"period":"ALL_TIME","performances":[""" +
                        """{"listingType":"RENTAL","answeredOffers":9,"acceptedOffers":7,"mandatesTakenOn":7,"inProgressMandates":2,"cancelledMandates":1,"closedMandates":4,"assignedVisits":15,"completedVisits":11}]}""",
                    MediaType.APPLICATION_JSON,
                ),
            )

        val current = client.stats(30, AgentStatsPeriod.ALL_TIME)
        val legacy = client.stats(30, AgentStatsPeriod.ALL_TIME)

        server.verify()
        assertEquals(15, current.performances.single().answeredAssignments)
        assertEquals(12, current.performances.single().acceptedAssignments)
        assertEquals(15, current.performances.single().answeredOffers)
        assertNull(legacy.performances.single().answeredAssignments)
        assertNull(legacy.performances.single().acceptedAssignments)
        assertEquals(9, legacy.performances.single().answeredOffers)
    }

    @Test
    fun `AC2 - stats falls back to the performance path when the stats path answers 404`() {
        val body = """{"period":"LAST_12_MONTHS","performances":[""" +
            """{"listingType":"RENTAL","answeredOffers":9,"acceptedOffers":7,"mandatesTakenOn":7,"inProgressMandates":2,"cancelledMandates":1,"closedMandates":4,"assignedVisits":15,"completedVisits":11},""" +
            """{"listingType":"SALE","answeredOffers":6,"acceptedOffers":5,"mandatesTakenOn":5,"inProgressMandates":2,"cancelledMandates":1,"closedMandates":2,"assignedVisits":6,"completedVisits":4}]}"""
        server.expect(requestTo("http://localhost:8080/v1/agents/30/stats?period=LAST_12_MONTHS"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withStatus(HttpStatus.NOT_FOUND))
        server.expect(requestTo("http://localhost:8080/v1/agents/30/performance?period=LAST_12_MONTHS"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess(body, MediaType.APPLICATION_JSON))

        val response = client.stats(30, AgentStatsPeriod.LAST_12_MONTHS)

        server.verify()
        assertEquals(AgentStatsPeriod.LAST_12_MONTHS, response.period)
        assertEquals(listOf(ListingType.RENTAL, ListingType.SALE), response.performances.map { it.listingType })
        assertEquals(9, response.performances[0].answeredOffers)
        assertEquals(4, response.performances[0].closedMandates)
        assertEquals(4, response.performances[1].completedVisits)
    }

    @Test
    fun `AC2 - stats propagates a 404 when the alias also answers 404`() {
        server.expect(requestTo("http://localhost:8080/v1/agents/30/stats?period=LAST_12_MONTHS"))
            .andRespond(withStatus(HttpStatus.NOT_FOUND))
        server.expect(requestTo("http://localhost:8080/v1/agents/30/performance?period=LAST_12_MONTHS"))
            .andRespond(withStatus(HttpStatus.NOT_FOUND))

        assertFailsWith<HttpClientErrorException.NotFound> {
            client.stats(30, AgentStatsPeriod.LAST_12_MONTHS)
        }
        server.verify()
    }

    @Test
    fun `AC2 - stats propagates a non-404 error without falling back`() {
        server.expect(requestTo("http://localhost:8080/v1/agents/30/stats?period=LAST_12_MONTHS"))
            .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR))

        assertFailsWith<HttpServerErrorException> {
            client.stats(30, AgentStatsPeriod.LAST_12_MONTHS)
        }
        server.verify()
    }

    @Test
    fun update() {
        server.expect(requestTo("http://localhost:8080/v1/agents/20"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().json("""{"whatsappNumber":"+237670000001","biography":""}"""))
            .andRespond(withSuccess())

        client.update(20, UpdateAgentRequest(whatsappNumber = "+237670000001", biography = ""))
        server.verify()
    }
}
