package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import com.wutsi.ndopify.offer.dto.SearchOfferResponse
import com.wutsi.ndopify.offer.dto.SendOfferRequest
import com.wutsi.ndopify.offer.dto.UpdateOfferRequest
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.Personas
import com.wutsi.ndopify.sandbox.world.SandboxListings
import org.springframework.http.HttpMethod
import org.springframework.http.ResponseEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OfferEndpointsTest : SandboxTest() {
    // OfferRules.updateRequest of the draft's edit form, its comment changed (OfferController.update)
    private val update = UpdateOfferRequest(
        version = 1,
        price = 240_000,
        advanceRent = 3,
        securityDeposit = 2,
        leaseTerm = 12,
        comment = "Un autre commentaire",
    )

    @Test
    fun `AC1 - the Espace agent's offers`() {
        val token = signIn(Personas.BUSY_AGENT)

        // NdOfferClient.home (HomeController.loadHomeOffers)
        val home = get("/v1/offers/home?agent-id=1003", token, SearchAgentOffersResponse::class.java).body!!
        assertEquals(listOf(9013L, 9010L, 9002L, 9001L), home.sent.map { it.id })
        assertEquals(
            listOf(OfferStatus.OWNER_APPROVED, OfferStatus.OWNER_APPROVED, OfferStatus.AWAITING_BUYER, OfferStatus.DRAFT),
            home.sent.map { it.status },
        )
        assertEquals(
            listOf(
                "Sophie Locataire (démo)",
                "Sophie Locataire (démo)",
                "Marc Locataire (démo)",
                "Marc Locataire (démo)",
            ),
            home.sent.map { it.customerName },
        )
        assertTrue(home.received.isEmpty())
    }

    @Test
    fun `AC5 - a closed listing's Agent reads its received closed Offer`() {
        val token = signIn(Personas.BUSY_AGENT)

        val offer = get("/v1/offers/9011", token, GetOfferResponse::class.java).body!!.offer
        assertEquals(OfferStatus.OWNER_APPROVED, offer.status)
        assertEquals(OfferCloseReason.DEAL_CLOSED, offer.closeReason)
        assertEquals(
            listOf(9011L),
            get("/v1/offers?listing-mandate-id=3029&limit=100", token, SearchOfferResponse::class.java).body!!.offers.map { it.id },
        )

        val denied = signIn(Personas.NEW_AGENT)
        assertError(get("/v1/offers/9011", denied, ErrorResponse::class.java), 403, ErrorCode.MANDATE_ACCESS_DENIED)
    }

    @Test
    fun `AC2 - the search's offers thread`() {
        val token = signIn(Personas.BUSY_AGENT)

        // NdOfferClient.search (MandateController.render)
        val thread = get("/v1/offers?mandate-id=3003&limit=100", token, SearchOfferResponse::class.java).body!!
        assertEquals(listOf(9002L, 9001L), thread.offers.map { it.id })
        assertEquals(2L, thread.total)
        assertEquals(listOf(230_000L, 240_000L), thread.offers.map { it.price.amount })
        assertTrue(thread.offers.all { it.number.startsWith("OFF-") })

        // The page after the last offer is empty, its total still the thread's
        val next = get("/v1/offers?mandate-id=3003&offset=2", token, SearchOfferResponse::class.java).body!!
        assertEquals(SearchOfferResponse(total = 2), next)

        // The letting received nothing (Q4)
        assertEquals(
            SearchOfferResponse(),
            get("/v1/offers?listing-mandate-id=3004&limit=100", token, SearchOfferResponse::class.java).body,
        )
        // #934: the two lease mandates received their accepted Offer
        val empty = get("/v1/offers?listing-mandate-id=3013&limit=100", token, SearchOfferResponse::class.java).body!!
        assertEquals(listOf(9003L), empty.offers.map { it.id })
        assertEquals(OfferStatus.OWNER_APPROVED, empty.offers.single().status)
        assertEquals(1L, empty.total)
        val draft = get("/v1/offers?listing-mandate-id=3014&limit=100", token, SearchOfferResponse::class.java).body!!
        assertEquals(listOf(9004L), draft.offers.map { it.id })
        assertEquals(OfferStatus.OWNER_APPROVED, draft.offers.single().status)
        // #935/#936: the four lease states' mandates and the cancelled one received their accepted Offer
        listOf(3017L to 9005L, 3018L to 9006L, 3019L to 9007L, 3020L to 9008L, 3025L to 9009L).forEach { (mandateId, offerId) ->
            val response = get("/v1/offers?listing-mandate-id=$mandateId&limit=100", token, SearchOfferResponse::class.java).body!!
            assertEquals(listOf(offerId), response.offers.map { it.id }, "mandate $mandateId")
            assertEquals(OfferStatus.OWNER_APPROVED, response.offers.single().status)
        }
        assertError(get("/v1/offers?listing-mandate-id=3003", token, ErrorResponse::class.java), 400, ErrorCode.MANDATE_NOT_LISTING)
    }

    @Test
    fun `AC4 - the draft's page read`() {
        val token = signIn(Personas.BUSY_AGENT)

        // NdOfferClient.get (OfferController.show and edit)
        val offer = get("/v1/offers/9001", token, GetOfferResponse::class.java).body!!.offer
        assertEquals(OfferStatus.DRAFT, offer.status)
        assertEquals(ListingType.RENTAL, offer.listingType)
        assertEquals(240_000L, offer.price.amount)
        assertEquals("XAF", offer.price.currency)
        assertEquals(12, offer.leaseTerm)
        assertEquals(3, offer.advanceRent)
        assertEquals(2, offer.securityDeposit)
        assertTrue(offer.documentIds.isEmpty())
        assertTrue(offer.documents.isEmpty())
        assertEquals("Marc Locataire (démo)", offer.customerName)
        assertEquals(1004L, offer.sellerAgentId)
        assertEquals(1003L, offer.buyerAgentId)
    }

    @Test
    fun `AC5 - the draft's actions answer success and change nothing`() {
        val token = signIn(Personas.BUSY_AGENT)
        val before = get("/v1/offers/9001", token, GetOfferResponse::class.java).body

        // NdOfferClient.update, send and delete (OfferController.update, send and delete)
        assertEquals(200, post("/v1/offers/9001", token, update, String::class.java).statusCode.value())
        assertEquals(200, post("/v1/offers/9001/send", token, SendOfferRequest(version = 1), String::class.java).statusCode.value())
        assertEquals(204, delete("/v1/offers/9001", token).statusCode.value())

        val after = get("/v1/offers/9001", token, GetOfferResponse::class.java).body
        assertEquals(before, after)
        assertEquals(OfferStatus.DRAFT, after!!.offer.status)
        assertEquals(1L, after.offer.version)
    }

    @Test
    fun `AC7 - only its search agent reads or acts on the draft`() {
        val token = signIn(Personas.NEW_AGENT)
        val denied = ErrorCode.MANDATE_ACCESS_DENIED

        assertError(get("/v1/offers/9001", token, ErrorResponse::class.java), 403, denied)
        assertError(post("/v1/offers/9001", token, update, ErrorResponse::class.java), 403, denied)
        assertError(post("/v1/offers/9001/send", token, SendOfferRequest(1), ErrorResponse::class.java), 403, denied)
        assertEquals(403, delete("/v1/offers/9001", token).statusCode.value())
        assertError(get("/v1/offers?mandate-id=3003&limit=100", token, ErrorResponse::class.java), 403, denied)
        assertError(get("/v1/offers?listing-mandate-id=3004&limit=100", token, ErrorResponse::class.java), 403, denied)
        assertError(get("/v1/offers/home?agent-id=1003", token, ErrorResponse::class.java), 403, denied)

        val missing = ErrorCode.HTTP_MISSING_PARAMETER
        assertError(get("/v1/offers/home", token, ErrorResponse::class.java), 400, missing)
        assertError(get("/v1/offers?limit=100", token, ErrorResponse::class.java), 400, missing)
        assertError(get("/v1/offers?mandate-id=3003&listing-mandate-id=3004", token, ErrorResponse::class.java), 400, missing)

        assertError(get("/v1/offers/9", token, ErrorResponse::class.java), 404, ErrorCode.OFFER_NOT_FOUND)
        assertError(post("/v1/offers/9/send", token, SendOfferRequest(1), ErrorResponse::class.java), 404, ErrorCode.OFFER_NOT_FOUND)
        assertError(get("/v1/offers?mandate-id=9", token, ErrorResponse::class.java), 404, ErrorCode.MANDATE_NOT_FOUND)
        assertEquals(401, get("/v1/offers/9001", null, String::class.java).statusCode.value())
    }

    @Test
    fun `AC7 - the personas that own nothing read no offer`() {
        mapOf(Personas.NEW_AGENT to Personas.NEW_AGENT_ID, Personas.REJECTED_AGENT to Personas.REJECTED_AGENT_ID)
            .forEach { (persona, agentId) ->
                val token = signIn(persona)
                assertEquals(
                    SearchAgentOffersResponse(),
                    get("/v1/offers/home?agent-id=$agentId", token, SearchAgentOffersResponse::class.java).body,
                    persona,
                )
            }
    }

    @Test
    fun `AC7 - an offer step out of scope is not implemented`() {
        val token = signIn(Personas.BUSY_AGENT)

        listOf(
            "/v1/offers",
            "/v1/offers/9001/withdraw",
            "/v1/offers/9001/forward",
            "/v1/offers/9001/transmit",
            "/v1/offers/9001/close",
            "/v1/offers/9001/fall-through",
            "/v1/offers/9001/relay-refusal",
            "/v1/offers/9002/withdraw",
            "/v1/offers/links/abc/approve",
            "/v1/offers/links/abc/refuse-owner",
        ).forEach { path ->
            assertEquals(501, post(path, token, emptyMap<String, Any>(), String::class.java).statusCode.value(), path)
        }
    }

    @Test
    fun `AC7 - the busy agent's offers include the sent one`() {
        val token = signIn(Personas.BUSY_AGENT)

        // NdOfferClient.get (OfferController.show): the agent-side read, never the link's hash or role
        val offer = get("/v1/offers/9002", token, GetOfferResponse::class.java).body!!.offer
        assertEquals(OfferStatus.AWAITING_BUYER, offer.status)
        assertEquals(null, offer.contentHash)
        assertEquals(OfferSignatureRole.UNKNOWN, offer.callerRole)
        assertEquals(SandboxListings.OTHER_AGENT_ID, offer.sellerAgentId)

        assertError(get("/v1/offers/9002", signIn(Personas.CONTRACT_PARTY), ErrorResponse::class.java), 403, ErrorCode.HTTP_ACCESS_DENIED)
    }

    private fun delete(path: String, token: String): ResponseEntity<String> =
        rest.exchange(path, HttpMethod.DELETE, bearer(token), String::class.java)

    private fun assertError(response: ResponseEntity<ErrorResponse>, status: Int, code: String) {
        assertEquals(status, response.statusCode.value())
        assertEquals(code, response.body!!.error.code)
    }
}
