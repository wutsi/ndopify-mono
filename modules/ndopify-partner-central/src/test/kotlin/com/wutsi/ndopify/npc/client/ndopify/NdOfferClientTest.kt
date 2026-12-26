package com.wutsi.ndopify.npc.client.ndopify

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.DocumentField
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.offer.dto.CreateOfferRequest
import com.wutsi.ndopify.offer.dto.CreateOfferResponse
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferDocument
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import com.wutsi.ndopify.offer.dto.SearchOfferResponse
import com.wutsi.ndopify.offer.dto.UpdateOfferRequest
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.not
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
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class NdOfferClientTest {
    private lateinit var server: MockRestServiceServer
    private lateinit var client: NdOfferClient

    @BeforeEach
    fun setUp() {
        val builder = RestClient.builder()
        server = MockRestServiceServer.bindTo(builder).build()
        client = NdOfferClient("http://localhost:8080", builder)
    }

    @Test
    fun create() {
        server.expect(requestTo("http://localhost:8080/v1/offers"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(
                content().json(
                    """
                    {
                      "mandateId": 204,
                      "matchId": 9008,
                      "price": 235000,
                      "advanceRent": 3,
                      "securityDeposit": 2,
                      "leaseTerm": 12,
                      "comment": "Le client propose 235 000 FCFA.",
                      "documentIds": [1]
                    }
                    """,
                ),
            )
            .andExpect(content().string(not(containsString("listingId"))))
            .andRespond(
                withSuccess(json(CreateOfferResponse(offerId = 8002)), MediaType.APPLICATION_JSON),
            )

        val id = client.create(
            CreateOfferRequest(
                mandateId = 204,
                matchId = 9008,
                price = 235_000,
                advanceRent = 3,
                securityDeposit = 2,
                leaseTerm = 12,
                comment = "Le client propose 235 000 FCFA.",
                documentIds = listOf(1),
            ),
        )

        server.verify()
        assertEquals(8002L, id)
    }

    @Test
    fun get() {
        val offer = Offer(
            id = 8002,
            number = "OFF-2026-000042",
            mandateId = 204,
            matchId = 9008,
            listingId = 3012,
            status = OfferStatus.DRAFT,
            listingType = ListingType.RENTAL,
            price = Money(235_000, "XAF", PeriodicityType.MONTHLY),
            advanceRent = 3,
            securityDeposit = 2,
            leaseTerm = 12,
            documents = listOf(
                OfferDocument(
                    type = DocumentType.PAY_SLIP,
                    title = "Bulletin de paie — octobre 2026",
                    fields = listOf(DocumentField("netSalary", "450000")),
                ),
            ),
            version = 4,
        )
        server.expect(requestTo("http://localhost:8080/v1/offers/8002"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess(json(GetOfferResponse(offer)), MediaType.APPLICATION_JSON))

        val found = client.get(8002)

        server.verify()
        assertEquals("OFF-2026-000042", found.number)
        assertEquals(9008L, found.matchId)
        assertEquals(3, found.advanceRent)
        assertEquals("Bulletin de paie — octobre 2026", found.documents.single().title)
        assertEquals(4L, found.version)
    }

    @Test
    fun `get - not found`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/8002"))
            .andRespond(withStatus(HttpStatus.NOT_FOUND))

        assertFailsWith<HttpClientErrorException> { client.get(8002) }
    }

    @Test
    fun search() {
        val offers = listOf(
            OfferSummary(id = 8002, number = "OFF-2026-000042", mandateId = 204, matchId = 9008, status = OfferStatus.DRAFT),
            OfferSummary(id = 8001, number = "OFF-2026-000041", mandateId = 204, matchId = 9007, status = OfferStatus.DRAFT),
        )
        server.expect(requestTo("http://localhost:8080/v1/offers?mandate-id=204&limit=100"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess(json(SearchOfferResponse(offers, total = 2)), MediaType.APPLICATION_JSON))

        val found = client.search(204)

        server.verify()
        assertEquals(listOf(8002L, 8001L), found.map { it.id })
        assertEquals(listOf(9008L, 9007L), found.map { it.matchId })
    }

    @Test
    fun home() {
        val received = OfferSummary(id = 8003, number = "OFF-2026-000051", mandateId = 301, listingId = 3012, status = OfferStatus.WITH_AGENT)
        val sent = OfferSummary(id = 8002, number = "OFF-2026-000042", mandateId = 204, listingId = 3012, status = OfferStatus.DRAFT)
        server.expect(requestTo("http://localhost:8080/v1/offers/home?agent-id=20"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(
                withSuccess(
                    json(SearchAgentOffersResponse(received = listOf(received), sent = listOf(sent))),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val found = client.home(20)

        server.verify()
        assertEquals(listOf(8003L), found.received.map { it.id })
        assertEquals(listOf(8002L), found.sent.map { it.id })
        assertEquals("OFF-2026-000051", found.received.single().number)
    }

    @Test
    fun `home maps an empty body to an empty response`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/home?agent-id=20"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess("", MediaType.APPLICATION_JSON))

        val found = client.home(20)

        server.verify()
        assertEquals(SearchAgentOffersResponse(), found)
    }

    @Test
    fun update() {
        server.expect(requestTo("http://localhost:8080/v1/offers/8002"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(
                content().json(
                    """
                    {
                      "version": 4,
                      "price": 240000,
                      "advanceRent": 2,
                      "securityDeposit": 1,
                      "leaseTerm": 9,
                      "comment": "Conditions revues.",
                      "documentIds": []
                    }
                    """,
                ),
            )
            .andExpect(content().string(not(containsString("mandateId"))))
            .andExpect(content().string(not(containsString("matchId"))))
            .andExpect(content().string(not(containsString("listingId"))))
            .andRespond(withSuccess())

        client.update(
            8002,
            UpdateOfferRequest(
                version = 4,
                price = 240_000,
                advanceRent = 2,
                securityDeposit = 1,
                leaseTerm = 9,
                comment = "Conditions revues.",
            ),
        )

        server.verify()
    }

    @Test
    fun delete() {
        server.expect(requestTo("http://localhost:8080/v1/offers/8002"))
            .andExpect(method(HttpMethod.DELETE))
            .andRespond(withStatus(HttpStatus.NO_CONTENT))

        client.delete(8002)

        server.verify()
    }

    @Test
    fun send() {
        server.expect(requestTo("http://localhost:8080/v1/offers/8002/send"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().json("""{"version": 4}"""))
            .andRespond(withSuccess())

        client.send(8002, 4)

        server.verify()
    }

    @Test
    fun `send - a conflict is thrown`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/8002/send"))
            .andRespond(withStatus(HttpStatus.CONFLICT))

        assertFailsWith<HttpClientErrorException> { client.send(8002, 4) }
    }

    @Test
    fun withdraw() {
        server.expect(requestTo("http://localhost:8080/v1/offers/8002/withdraw"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess())

        client.withdraw(8002)

        server.verify()
    }

    // #520: the accepted offer closes at its price.

    @Test
    fun close() {
        server.expect(requestTo("http://localhost:8080/v1/offers/8002/close"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().json("""{"version": 4}"""))
            .andRespond(withSuccess())

        client.close(8002, 4)

        server.verify()
    }

    @Test
    fun `close - a conflict is thrown`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/8002/close"))
            .andRespond(withStatus(HttpStatus.CONFLICT))

        assertFailsWith<HttpClientErrorException> { client.close(8002, 4) }
    }

    // #516: the handoff, the own-inventory transmission and the relayed refusal.

    @Test
    fun forward() {
        server.expect(requestTo("http://localhost:8080/v1/offers/8002/forward"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().json("""{"version": 4}"""))
            .andRespond(withSuccess())

        client.forward(8002, 4)

        server.verify()
    }

    @Test
    fun transmit() {
        server.expect(requestTo("http://localhost:8080/v1/offers/8002/transmit"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().json("""{"version": 4}"""))
            .andRespond(withSuccess())

        client.transmit(8002, 4)

        server.verify()
    }

    @Test
    fun `search by listing mandate`() {
        val offers = listOf(
            OfferSummary(id = 8002, number = "OFF-2026-000042", mandateId = 204, matchId = 9008, status = OfferStatus.BUYER_SIGNED),
        )
        server.expect(requestTo("http://localhost:8080/v1/offers?listing-mandate-id=203&limit=100"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess(json(SearchOfferResponse(offers, total = 1)), MediaType.APPLICATION_JSON))

        val found = client.searchByListingMandate(203)

        server.verify()
        assertEquals(listOf(8002L), found.map { it.id })
    }

    @Test
    fun `fall through`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/8002/fall-through"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(
                content().json(
                    """
                    {
                      "version": 4,
                      "reason": "BUYER_WITHDRAWS",
                      "comment": "Le client a trouvé ailleurs."
                    }
                    """,
                ),
            )
            .andRespond(withSuccess())

        client.fallThrough(8002, 4, OfferFallThroughReason.BUYER_WITHDRAWS, "Le client a trouvé ailleurs.")

        server.verify()
    }

    // #920: the agent sends the waiting customer the offer's e-mail again.

    @Test
    fun `resend the e-mail`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/8002/resend-email"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().string(""))
            .andRespond(withSuccess())

        client.resendEmail(8002)

        server.verify()
    }

    @Test
    fun `resend - a conflict is thrown`() {
        server.expect(requestTo("http://localhost:8080/v1/offers/8002/resend-email"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withStatus(HttpStatus.CONFLICT))

        assertFailsWith<HttpClientErrorException> { client.resendEmail(8002) }
    }

    private fun json(value: Any): String = JsonMapper.builder().build().writeValueAsString(value)
}
