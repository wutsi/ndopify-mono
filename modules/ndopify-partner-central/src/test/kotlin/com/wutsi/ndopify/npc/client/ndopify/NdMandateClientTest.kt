package com.wutsi.ndopify.npc.client.ndopify

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.mandate.dto.CancelMandateRequest
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.mandate.dto.GetMandateConfirmationResponse
import com.wutsi.ndopify.mandate.dto.GetMandateResponse
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateCancellationCode
import com.wutsi.ndopify.mandate.dto.MandateConfirmation
import com.wutsi.ndopify.mandate.dto.MandateConfirmationState
import com.wutsi.ndopify.mandate.dto.MandateStats
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateSummary
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.OwnershipVerificationStatus
import com.wutsi.ndopify.mandate.dto.RequestMandateApprovalRequest
import com.wutsi.ndopify.mandate.dto.SearchMandateResponse
import com.wutsi.ndopify.mandate.dto.SearchMandateStatsResponse
import com.wutsi.ndopify.mandate.dto.UpdateMandateCoBrokerageRequest
import com.wutsi.ndopify.mandate.dto.UpdateMandateRequest
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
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
import org.springframework.web.client.RestClient
import tools.jackson.databind.json.JsonMapper
import java.time.Instant
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NdMandateClientTest {
    private lateinit var server: MockRestServiceServer
    private lateinit var client: NdMandateClient

    private val request = CreateMandateRequest(
        mandateType = MandateType.LISTING,
        listingType = ListingType.RENTAL,
        propertyCategory = PropertyCategory.RESIDENTIAL,
        cityId = 2220957,
        neighbourhoodIds = listOf(1001),
        firstName = "Ray",
        lastName = "Sponsible",
        email = "ray@gmail.com",
        whatsappNumber = "+237670000001",
    )

    @BeforeEach
    fun setUp() {
        val builder = RestClient.builder()
        server = MockRestServiceServer.bindTo(builder).build()
        client = NdMandateClient("http://localhost:8080", builder)
    }

    @Test
    fun create() {
        server.expect(requestTo("http://localhost:8080/v1/mandates"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(
                content().json(
                    """
                    {
                        "mandateType":"LISTING",
                        "listingType":"RENTAL",
                        "propertyCategory":"RESIDENTIAL",
                        "cityId":2220957,
                        "neighbourhoodIds":[1001],
                        "email":"ray@gmail.com"
                    }
                    """.trimIndent(),
                ),
            )
            .andRespond(withSuccess("""{"mandateId":42}""", MediaType.APPLICATION_JSON))

        assertEquals(42L, client.create(request).mandateId)
        server.verify()
    }

    @Test
    fun `confirmation parses the link's state without consuming it`() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/confirmation?token=t"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    JsonMapper.builder().build().writeValueAsString(
                        GetMandateConfirmationResponse(
                            MandateConfirmation(
                                mandateId = 42,
                                state = MandateConfirmationState.READY,
                                maskedEmail = "ra•••@gmail.com",
                                ttlHours = 72,
                            ),
                        ),
                    ),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val confirmation = client.confirmation("t")

        assertEquals(42L, confirmation.mandateId)
        assertEquals(MandateConfirmationState.READY, confirmation.state)
        assertEquals("ra•••@gmail.com", confirmation.maskedEmail)
        assertEquals(72, confirmation.ttlHours)
        server.verify()
    }

    @Test
    fun `confirm posts the token and expects 204`() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/confirmation"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().json("""{"token":"t"}"""))
            .andRespond(withStatus(HttpStatus.NO_CONTENT))

        client.confirm("t")
        server.verify()
    }

    @Test
    fun createBadRequest() {
        server.expect(requestTo("http://localhost:8080/v1/mandates"))
            .andRespond(withStatus(HttpStatus.BAD_REQUEST))

        assertFailsWith<HttpClientErrorException> { client.create(request) }
    }

    @Test
    fun get() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/101"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                // Every field, as ndopify-server sends it
                withSuccess(
                    JsonMapper.builder().build().writeValueAsString(
                        GetMandateResponse(
                            Mandate(
                                id = 101,
                                mandateType = MandateType.LISTING,
                                cityId = 2232593,
                                neighborhoodIds = listOf(3001)
                            ),
                        ),
                    ),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val mandate = client.get(101)

        server.verify()
        assertEquals(101L, mandate.id)
        assertEquals(MandateType.LISTING, mandate.mandateType)
        assertEquals(listOf(3001L), mandate.neighborhoodIds)
    }

    @Test
    fun ownership() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/201/ownership"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    """
                    {"verification":{"status":"FAILED","reasons":[{"code":"OWNERSHIP_ID_EXPIRED","details":[]}],"location":{"mandateCity":"","documentLocality":"","status":"UNKNOWN"},"overridden":false}}
                    """.trimIndent(),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val verdict = client.ownership(201)

        assertEquals(OwnershipVerificationStatus.FAILED, verdict.status)
        assertEquals(listOf("OWNERSHIP_ID_EXPIRED"), verdict.reasons.map { it.code })
        assertFalse(verdict.overridden)
        server.verify()
    }

    @Test
    fun `an overridden ownership verdict`() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/201/ownership"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    """
                    {"verification":{"status":"VERIFIED","reasons":[],"location":{"mandateCity":"","documentLocality":"","status":"UNKNOWN"},"overridden":true}}
                    """.trimIndent(),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val verdict = client.ownership(201)

        assertEquals(OwnershipVerificationStatus.VERIFIED, verdict.status)
        assertTrue(verdict.overridden)
        server.verify()
    }

    @Test
    fun active() {
        server.expect(
            requestTo(
                "http://localhost:8080/v1/mandates?agent-id=20&status=ASSIGNED&status=PENDING_APPROVAL&status=APPROVED&status=UNDER_OFFER&limit=100",
            ),
        )
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(
                        SearchMandateResponse(
                            listOf(
                                MandateSummary(id = 101, status = MandateStatus.ASSIGNED),
                                MandateSummary(id = 102, status = MandateStatus.APPROVED),
                                MandateSummary(id = 103, status = MandateStatus.UNDER_OFFER),
                            ),
                        ),
                    ),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val mandates = client.active(20)

        server.verify()
        assertEquals(listOf(101L, 102L, 103L), mandates.map { it.id })
        assertEquals(MandateStatus.UNDER_OFFER, mandates[2].status)
    }

    @Test
    fun `AC6 - ended sends statuses, closed-from and limit`() {
        val closedFrom = Instant.parse("2026-12-10T00:00:00Z")
        val closedAt = Date.from(Instant.parse("2026-12-14T09:30:00Z"))
        server.expect(
            requestTo(
                "http://localhost:8080/v1/mandates?agent-id=7&status=CLOSED&status=CANCELLED&closed-from=2026-12-10T00:00:00Z&limit=100",
            ),
        )
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(
                        SearchMandateResponse(
                            listOf(
                                MandateSummary(id = 301, status = MandateStatus.CLOSED, closedAt = closedAt),
                                MandateSummary(id = 302, status = MandateStatus.CANCELLED, closedAt = closedAt),
                            ),
                        ),
                    ),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val mandates = client.ended(7, closedFrom)

        server.verify()
        assertEquals(listOf(301L, 302L), mandates.map { it.id })
        assertEquals(listOf(MandateStatus.CLOSED, MandateStatus.CANCELLED), mandates.map { it.status })
        assertEquals(listOf(closedAt, closedAt), mandates.map { it.closedAt })
    }

    @Test
    fun searchByIds() {
        server.expect(requestTo("http://localhost:8080/v1/mandates?id=204&id=305&agent-id=20&limit=2"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(SearchMandateResponse(listOf(MandateSummary(id = 204, customerId = 14, agentId = 20)))),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val mandates = client.searchByIds(listOf(204, 305), 20)

        server.verify()
        assertEquals(listOf(204L), mandates.map { it.id })
        assertEquals(14L, mandates[0].customerId)
    }

    @Test
    fun `searchByIds - none`() {
        assertEquals(emptyList(), client.searchByIds(emptyList(), 20))
        server.verify()
    }

    @Test
    fun stats() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/stats?mandate-id=201&mandate-id=203"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(
                        SearchMandateStatsResponse(
                            stats = listOf(
                                MandateStats(201, properties = 3, interested = 1, upcomingVisits = 2, completedVisits = 1),
                                MandateStats(203, properties = 0, interested = 0, upcomingVisits = 0, completedVisits = 0),
                            ),
                        ),
                    ),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val stats = client.stats(listOf(201, 203))

        assertEquals(3, stats[201]?.properties)
        assertEquals(1, stats[201]?.interested)
        assertEquals(0, stats[203]?.properties)
        assertEquals(setOf(201L, 203L), stats.keys)
        server.verify()
    }

    @Test
    fun `stats - no id`() {
        assertTrue(client.stats(emptyList()).isEmpty())
        server.verify()
    }

    @Test
    fun offered() {
        server.expect(requestTo("http://localhost:8080/v1/mandates?offered-to=20"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(SearchMandateResponse(listOf(MandateSummary(id = 101, status = MandateStatus.PENDING_ASSIGNMENT)))),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val mandates = client.offered(20)

        server.verify()
        assertEquals(listOf(101L), mandates.map { it.id })
    }

    @Test
    fun update() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/101"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(
                content().json(
                    """
                    {
                        "propertyCategory":"RESIDENTIAL",
                        "cityId":2232593,
                        "neighbourhoodIds":[3001],
                        "price":{"amount":150000,"currency":"XAF","periodicity":"MONTHLY"},
                        "movingPeriod":"WITHIN_1_MONTH"
                    }
                    """.trimIndent(),
                ),
            )
            .andRespond(withSuccess())

        client.update(
            101,
            UpdateMandateRequest(
                propertyCategory = PropertyCategory.RESIDENTIAL,
                cityId = 2232593,
                neighbourhoodIds = listOf(3001),
                price = Money(150000, "XAF", PeriodicityType.MONTHLY),
                movingPeriod = MovingPeriod.WITHIN_1_MONTH,
            ),
        )

        server.verify()
    }

    @Test
    fun requestApproval() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/101/request-approval"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().json("{}"))
            .andRespond(withSuccess())

        client.requestApproval(101)

        server.verify()
    }

    @Test
    fun `request approval - with terms`() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/101/request-approval"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(
                content().json("""{"durationMonths":3,"visitFee":{"amount":5000,"currency":"XAF","periodicity":"UNKNOWN"}}"""),
            )
            .andRespond(withSuccess())

        client.requestApproval(101, RequestMandateApprovalRequest(3, Money(5000, "XAF")))

        server.verify()
    }

    @Test
    fun `request approval - conflict`() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/101/request-approval"))
            .andRespond(withStatus(HttpStatus.CONFLICT))

        assertFailsWith<HttpClientErrorException> { client.requestApproval(101) }
    }

    @Test
    fun cancel() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/101/cancel"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(
                content().json(
                    """{"cancellationCode":"CHANGE_OF_PLANS","cancellationReason":"Il reste chez lui"}""",
                ),
            )
            .andRespond(withSuccess())

        client.cancel(101, CancelMandateRequest(MandateCancellationCode.CHANGE_OF_PLANS, "Il reste chez lui"))

        server.verify()
    }

    private fun json(value: Any): String = JsonMapper.builder().build().writeValueAsString(value)

    @Test
    fun `coBrokerage reads the offer`() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/201/co-brokerage"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    """
                    {"coBrokerage":{"rate":50,"amount":{"amount":625000,"currency":"XAF","periodicity":"UNKNOWN"},"base":{"amount":25000000,"currency":"XAF","periodicity":"UNKNOWN"}}}
                    """.trimIndent(),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val offer = client.coBrokerage(201)

        assertEquals(50, offer.rate)
        assertEquals(625_000, offer.amount!!.amount)
        assertEquals(25_000_000, offer.base!!.amount)
        server.verify()
    }

    @Test
    fun `updateCoBrokerage posts the share and reads the offer back`() {
        server.expect(requestTo("http://localhost:8080/v1/mandates/201/co-brokerage"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().json("""{"rate":30,"version":4}"""))
            .andRespond(
                withSuccess(
                    """
                    {"coBrokerage":{"rate":30,"amount":{"amount":375000,"currency":"XAF","periodicity":"UNKNOWN"},"base":{"amount":25000000,"currency":"XAF","periodicity":"UNKNOWN"}}}
                    """.trimIndent(),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val offer = client.updateCoBrokerage(201, UpdateMandateCoBrokerageRequest(rate = 30, version = 4))

        assertEquals(CoBrokerage(30), offer.copy(amount = null, base = null))
        assertEquals(375_000, offer.amount!!.amount)
        server.verify()
    }
}
