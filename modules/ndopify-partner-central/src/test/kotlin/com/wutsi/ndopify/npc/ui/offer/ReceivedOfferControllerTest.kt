package com.wutsi.ndopify.npc.ui.offer

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.client.ndopify.NdOfferClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.layout.HttpClientErrorHandler
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.web.core.service.TenantContext
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReceivedOfferControllerTest {
    private val currentAgent = mock<CurrentAgent>()
    private val mandateClient = mock<NdMandateClient>()
    private val listingClient = mock<NdListingClient>()
    private val offerClient = mock<NdOfferClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private lateinit var mvc: MockMvc

    private val listingMandate: Mandate = MANDATE.copy(
        id = 203,
        mandateType = MandateType.LISTING,
        listingType = ListingType.RENTAL,
        status = MandateStatus.APPROVED,
    )
    private val listing: Listing = OfferFixtures.RENTAL.copy(id = 3012, mandateId = 203, agentId = AGENT.id)
    private val offer = OfferFixtures.SIGNED_OFFER.copy(
        mandateId = 204,
        listingId = 3012,
        customerName = "Ariane Tchouta",
        status = OfferStatus.WITH_AGENT,
        forwardedAt = OfferFixtures.DECIDED,
        modifiedAt = OfferFixtures.DECIDED,
    )

    @BeforeEach
    fun setUp() {
        OfferFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(listingMandate).whenever(mandateClient).get(203)
        doReturn(listing).whenever(listingClient).get(3012)
        doReturn(offer).whenever(offerClient).get(8002)

        val controller = ReceivedOfferController(
            currentAgent,
            mandateClient,
            listingClient,
            offerClient,
            locationClient,
            tenantContext,
        )
        mvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(HttpClientErrorHandler(mock()))
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .build()
    }

    private fun model(result: MvcResult) = result.modelAndView!!.model

    private fun conflict(code: String): HttpClientErrorException {
        val ex = HttpClientErrorException(HttpStatus.CONFLICT)
        ex.setBodyConvertFunction { ErrorResponse(Error(code = code)) }
        return ex
    }

    private fun badRequest(parameter: String): HttpClientErrorException {
        val ex = HttpClientErrorException(HttpStatus.BAD_REQUEST)
        ex.setBodyConvertFunction {
            ErrorResponse(Error(code = ErrorCode.HTTP_INVALID_PARAMETER, parameter = Parameter(name = parameter)))
        }
        return ex
    }

    @Test
    fun `the page reads the offer received on the listing`() {
        val result = mvc.perform(get("/mandates/203/offers-received/8002")).andReturn()

        assertEquals("offer/received", result.modelAndView?.viewName)
        val view = model(result)["received"] as ReceivedOfferView
        assertEquals("OFF-2026-000042", view.number)
        assertEquals("Ariane Tchouta", view.customerName)
        assertTrue(view.transmittable)
        assertTrue(view.relayable)
        assertEquals("/mandates/203#offers-title", model(result)["back"])
        assertNull(model(result)["denied"])
    }

    @Test
    fun `another listing's offer is denied by the server's 403`() {
        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(offerClient).get(8002)

        val result = mvc.perform(get("/mandates/203/offers-received/8002")).andReturn()

        assertEquals("offer/received", result.modelAndView?.viewName)
        assertEquals(true, model(result)["denied"])
    }

    @Test
    fun `a mandate that is not the offer's listing is denied`() {
        doReturn(listing.copy(mandateId = 204)).whenever(listingClient).get(3012)

        val result = mvc.perform(get("/mandates/203/offers-received/8002")).andReturn()

        assertEquals(true, model(result)["denied"])
    }

    @Test
    fun `a search mandate or a mandate that can't be read is locked`() {
        doReturn(listingMandate.copy(mandateType = MandateType.SEARCH)).whenever(mandateClient).get(203)
        assertEquals(true, model(mvc.perform(get("/mandates/203/offers-received/8002")).andReturn())["denied"])

        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(mandateClient).get(203)
        assertEquals(true, model(mvc.perform(get("/mandates/203/offers-received/8002")).andReturn())["denied"])
    }

    @Test
    fun `the offer read's 403 is denied, its 404 unknown and its 500 unavailable`() {
        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(offerClient).get(8002)
        assertEquals(true, model(mvc.perform(get("/mandates/203/offers-received/8002")).andReturn())["denied"])

        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(offerClient).get(8002)
        assertEquals(true, model(mvc.perform(get("/mandates/203/offers-received/8002")).andReturn())["unknown"])

        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(offerClient).get(8002)
        assertEquals(true, model(mvc.perform(get("/mandates/203/offers-received/8002")).andReturn())["unavailable"])
    }

    @Test
    fun `an offer that is not received is denied`() {
        doReturn(offer.copy(status = OfferStatus.AWAITING_BUYER)).whenever(offerClient).get(8002)

        val result = mvc.perform(get("/mandates/203/offers-received/8002")).andReturn()

        assertEquals(true, model(result)["denied"])
    }

    @Test
    fun `an owner-stage expired offer is read, a buyer-stage one is denied`() {
        doReturn(offer.copy(status = OfferStatus.EXPIRED, transmittedAt = OfferFixtures.DECIDED))
            .whenever(offerClient).get(8002)
        assertNull(model(mvc.perform(get("/mandates/203/offers-received/8002")).andReturn())["denied"])

        doReturn(offer.copy(status = OfferStatus.EXPIRED)).whenever(offerClient).get(8002)
        assertEquals(true, model(mvc.perform(get("/mandates/203/offers-received/8002")).andReturn())["denied"])
    }

    @Test
    fun `a relay on an owner-stage expired offer posts`() {
        doReturn(offer.copy(status = OfferStatus.EXPIRED, transmittedAt = OfferFixtures.DECIDED))
            .whenever(offerClient).get(8002)

        val result = mvc.perform(
            post("/mandates/203/offers-received/8002/relay-refusal")
                .param("version", "4")
                .param("reason", "PRICE"),
        ).andReturn()

        verify(offerClient).relayRefusal(8002L, 4L, OfferRefusalReason.PRICE, null)
        assertEquals("redirect:/mandates/203/offers-received/8002?outcome=relayed", result.modelAndView?.viewName)
    }

    @Test
    fun `an admin reads without any action`() {
        doReturn(listingMandate.copy(agentId = 99)).whenever(mandateClient).get(203)
        doReturn(listing.copy(agentId = 99)).whenever(listingClient).get(3012)

        val view = model(mvc.perform(get("/mandates/203/offers-received/8002")).andReturn())["received"] as ReceivedOfferView

        assertFalse(view.transmittable)
        assertFalse(view.relayable)
    }

    @Test
    fun `a closed accepted offer is read without any close call`() {
        doReturn(offer.copy(status = OfferStatus.OWNER_APPROVED, closedAt = OfferFixtures.CLOSED))
            .whenever(offerClient).get(8002)

        val result = mvc.perform(get("/mandates/203/offers-received/8002")).andReturn()

        val view = model(result)["received"] as ReceivedOfferView
        assertEquals("closed", view.state)
        assertFalse(view.transmittable)
        assertFalse(view.relayable)
        verify(offerClient, never()).close(any(), any())
    }

    @Test
    fun `transmit posts the version and comes back with transmitted`() {
        val result = mvc.perform(
            post("/mandates/203/offers-received/8002/transmit").param("version", "4"),
        ).andReturn()

        verify(offerClient).transmit(8002L, 4L)
        assertEquals("redirect:/mandates/203/offers-received/8002?outcome=transmitted", result.modelAndView?.viewName)
    }

    @Test
    fun `a refused transmit comes back changed`() {
        doThrow(conflict(ErrorCode.OFFER_NOT_WITH_AGENT)).whenever(offerClient).transmit(any(), any())

        val result = mvc.perform(post("/mandates/203/offers-received/8002/transmit").param("version", "4")).andReturn()

        assertEquals("redirect:/mandates/203/offers-received/8002?outcome=changed", result.modelAndView?.viewName)
    }

    @Test
    fun `a relay posts its version, reason and comment`() {
        val result = mvc.perform(
            post("/mandates/203/offers-received/8002/relay-refusal")
                .param("version", "4")
                .param("reason", "PROPERTY_UNAVAILABLE")
                .param("comment", "Le bien vient d'être loué."),
        ).andReturn()

        verify(offerClient).relayRefusal(
            8002L,
            4L,
            OfferRefusalReason.PROPERTY_UNAVAILABLE,
            "Le bien vient d'être loué.",
        )
        assertEquals("redirect:/mandates/203/offers-received/8002?outcome=relayed", result.modelAndView?.viewName)
    }

    @Test
    fun `a relay without a reason or with a server 400 re-renders the form`() {
        val noReason = mvc.perform(
            post("/mandates/203/offers-received/8002/relay-refusal").param("version", "4"),
        ).andReturn()
        assertEquals("offer/received", noReason.modelAndView?.viewName)
        assertEquals(true, model(noReason)["relaying"])
        assertEquals("Choisissez la raison du refus.", (model(noReason)["relayErrors"] as Map<*, *>)["reason"])
        verify(offerClient, never()).relayRefusal(any(), any(), any(), any())

        doThrow(badRequest("comment")).whenever(offerClient)
            .relayRefusal(8002L, 4L, OfferRefusalReason.PRICE, null)
        val server = mvc.perform(
            post("/mandates/203/offers-received/8002/relay-refusal")
                .param("version", "4")
                .param("reason", "PRICE"),
        ).andReturn()
        assertEquals("offer/received", server.modelAndView?.viewName)
        assertEquals(
            "Les précisions dépassent 1 000 caractères.",
            (model(server)["relayErrors"] as Map<*, *>)["comment"],
        )
    }

    @Test
    fun `a relayed refusal's 409 is changed and its 403 goes back to the page`() {
        doThrow(conflict(ErrorCode.OFFER_NOT_RELAYABLE)).whenever(offerClient)
            .relayRefusal(8002L, 4L, OfferRefusalReason.PRICE, null)
        assertEquals(
            "redirect:/mandates/203/offers-received/8002?outcome=changed",
            mvc.perform(
                post("/mandates/203/offers-received/8002/relay-refusal").param("version", "4").param("reason", "PRICE"),
            ).andReturn().modelAndView?.viewName,
        )

        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(offerClient)
            .relayRefusal(8002L, 4L, OfferRefusalReason.PRICE, null)
        assertEquals(
            "redirect:/mandates/203/offers-received/8002",
            mvc.perform(
                post("/mandates/203/offers-received/8002/relay-refusal").param("version", "4").param("reason", "PRICE"),
            ).andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `not signed in`() {
        doReturn(null).whenever(currentAgent).get()

        assertEquals(
            "redirect:/login",
            mvc.perform(get("/mandates/203/offers-received/8002")).andReturn().modelAndView?.viewName,
        )
    }
}
