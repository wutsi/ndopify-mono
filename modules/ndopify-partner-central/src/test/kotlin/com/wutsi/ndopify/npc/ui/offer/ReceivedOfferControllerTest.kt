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
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.client.ndopify.NdOfferClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.layout.HttpClientErrorHandler
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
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
    private val agentClient = mock<NdAgentClient>()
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
        // #629: B (20) is the seller's agent, the buyer's agent is 30.
        sellerAgentId = 20,
        buyerAgentId = 30,
    )

    @BeforeEach
    fun setUp() {
        OfferFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(listingMandate).whenever(mandateClient).get(203)
        doReturn(listing).whenever(listingClient).get(3012)
        doReturn(offer).whenever(offerClient).get(8002)
        doReturn(OfferFixtures.OTHER_AGENT).whenever(agentClient).get(30)

        val controller = ReceivedOfferController(
            currentAgent,
            mandateClient,
            listingClient,
            agentClient,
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
        assertEquals("/mandates/203#proposals-title", model(result)["back"])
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
    fun `an offer the server refuses is denied`() {
        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(offerClient).get(8002)

        val result = mvc.perform(get("/mandates/203/offers-received/8002")).andReturn()

        assertEquals(true, model(result)["denied"])
    }

    @Test
    fun `an owner-stage expired offer is read`() {
        doReturn(offer.copy(status = OfferStatus.EXPIRED, transmittedAt = OfferFixtures.DECIDED))
            .whenever(offerClient).get(8002)

        assertNull(model(mvc.perform(get("/mandates/203/offers-received/8002")).andReturn())["denied"])
    }

    @Test
    fun `the page loads the buyer's agent and omits B`() {
        val result = mvc.perform(get("/mandates/203/offers-received/8002")).andReturn()

        verify(agentClient).get(30)
        verify(agentClient, never()).get(20)
        val view = model(result)["received"] as ReceivedOfferView
        assertEquals("Marlyse Tchana", view.parties.last().name)
    }

    @Test
    fun `a failed listing read still renders with its parties`() {
        doThrow(ResourceAccessException("down")).whenever(listingClient).get(3012)

        val result = mvc.perform(get("/mandates/203/offers-received/8002")).andReturn()

        assertEquals("offer/received", result.modelAndView?.viewName)
        assertNull(model(result)["denied"])
        val view = model(result)["received"] as ReceivedOfferView
        assertNull(view.listing)
        assertEquals(3, view.parties.size)
    }

    @Test
    fun `a relay query is ignored`() {
        val result = mvc.perform(get("/mandates/203/offers-received/8002").param("relay", "1")).andReturn()

        assertEquals("offer/received", result.modelAndView?.viewName)
        assertNull(model(result)["relaying"])
        assertNull(model(result)["relayForm"])
    }

    @Test
    fun `the relay route is gone`() {
        val result = mvc.perform(
            post("/mandates/203/offers-received/8002/relay-refusal").param("version", "4").param("reason", "PRICE"),
        ).andReturn()

        assertEquals(404, result.response.status)
    }

    @Test
    fun `a refusal relayed before this change still reads as relayed`() {
        doReturn(
            offer.copy(
                status = OfferStatus.OWNER_REFUSED,
                transmittedAt = OfferFixtures.DECIDED,
                signatures = listOf(
                    OfferFixtures.SIGNATURE,
                    com.wutsi.ndopify.offer.dto.OfferSignature(
                        role = com.wutsi.ndopify.offer.dto.OfferSignatureRole.OWNER,
                        decision = com.wutsi.ndopify.offer.dto.OfferSignatureDecision.REFUSED,
                        legalName = "Mme Ngo Bassong",
                        decidedAt = OfferFixtures.DECIDED,
                        reason = OfferRefusalReason.PRICE,
                        comment = "Trop cher.",
                        relayed = true,
                        relayedBy = "Serge Ngono",
                    ),
                ),
            ),
        ).whenever(offerClient).get(8002)

        val view = model(mvc.perform(get("/mandates/203/offers-received/8002")).andReturn())["received"] as ReceivedOfferView

        assertTrue(view.ownerRefusal!!.relayed)
        assertEquals("Serge Ngono", view.ownerRefusal?.relayedBy)
    }

    @Test
    fun `an admin reads without any action`() {
        doReturn(listingMandate.copy(agentId = 99)).whenever(mandateClient).get(203)
        doReturn(listing.copy(agentId = 99)).whenever(listingClient).get(3012)

        val view = model(mvc.perform(get("/mandates/203/offers-received/8002")).andReturn())["received"] as ReceivedOfferView

        assertFalse(view.transmittable)
    }

    @Test
    fun `AC2 - a cancelled listing mandate approved before reads its received offer read-only`() {
        doReturn(listingMandate.copy(status = MandateStatus.CANCELLED, approvedAt = OfferFixtures.DECIDED))
            .whenever(mandateClient).get(203)
        val result = mvc.perform(
            get("/mandates/203/offers-received/8002").param("back", "/mandates/203#proposals-title"),
        ).andReturn()
        assertEquals("offer/received", result.modelAndView?.viewName)
        assertNull(model(result)["denied"])
        val view = model(result)["received"] as ReceivedOfferView
        assertEquals("OFF-2026-000042", view.number)
        assertTrue(view.readOnly)
        assertFalse(view.transmittable)
        assertEquals(MandateRules.Tag("Non transmise", "neutral"), view.tag)
        assertEquals("/mandates/203#proposals-title", model(result)["back"])
        assertEquals("← Offres reçues", model(result)["backLabel"])
    }

    @Test
    fun `AC2 - a cancelled listing mandate never approved stays denied before the offer read`() {
        doReturn(listingMandate.copy(status = MandateStatus.CANCELLED, approvedAt = null))
            .whenever(mandateClient).get(203)

        val result = mvc.perform(get("/mandates/203/offers-received/8002")).andReturn()

        assertEquals(true, model(result)["denied"])
        verify(offerClient, never()).get(8002)
    }

    @Test
    fun `AC2 - a closed listing mandate reads its received offer read-only`() {
        doReturn(listingMandate.copy(status = MandateStatus.CLOSED, approvedAt = OfferFixtures.DECIDED))
            .whenever(mandateClient).get(203)

        val view = model(mvc.perform(get("/mandates/203/offers-received/8002")).andReturn())["received"] as ReceivedOfferView

        assertTrue(view.readOnly)
        assertFalse(view.transmittable)
    }

    @Test
    fun `AC2 - an active listing mandate keeps the transmit action`() {
        listOf(MandateStatus.APPROVED, MandateStatus.UNDER_OFFER).forEach { status ->
            doReturn(listingMandate.copy(status = status)).whenever(mandateClient).get(203)

            val view = model(mvc.perform(get("/mandates/203/offers-received/8002")).andReturn())["received"] as ReceivedOfferView

            assertFalse(view.readOnly)
            assertTrue(view.transmittable)
            assertEquals(MandateRules.Tag("À transmettre", "warning"), view.tag)
        }
    }

    @Test
    fun `AC2 - a hand-crafted transmit on an ended mandate gets the server's refusal as changed`() {
        doThrow(conflict(ErrorCode.MANDATE_NOT_APPROVED)).whenever(offerClient).transmit(any(), any())

        val result = mvc.perform(post("/mandates/203/offers-received/8002/transmit").param("version", "4")).andReturn()

        verify(offerClient).transmit(8002L, 4L)
        assertEquals(
            "redirect:/mandates/203/offers-received/8002?outcome=changed",
            result.modelAndView?.viewName,
        )
    }

    @Test
    fun `a closed accepted offer is read without any close call`() {
        doReturn(offer.copy(status = OfferStatus.OWNER_APPROVED, closedAt = OfferFixtures.CLOSED))
            .whenever(offerClient).get(8002)

        val result = mvc.perform(get("/mandates/203/offers-received/8002")).andReturn()

        val view = model(result)["received"] as ReceivedOfferView
        assertEquals("closed", view.state)
        assertFalse(view.transmittable)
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

    // #765: the received-offer page returns to its origin and keeps it while transmitting

    @Test
    fun `AC5 - a card origin and the default back link target the listing mandate's Suivi des correspondances`() {
        val mandate = mvc.perform(
            get("/mandates/203/offers-received/8002").param("back", "/mandates/203#proposals-title"),
        ).andReturn()
        assertEquals("/mandates/203#proposals-title", model(mandate)["back"])
        assertEquals("← Offres reçues", model(mandate)["backLabel"])
        assertEquals("?back=/mandates/203%23proposals-title", model(mandate)["pageQuery"])
        assertEquals("&back=/mandates/203%23proposals-title", model(mandate)["backQuery"])

        val absent = mvc.perform(get("/mandates/203/offers-received/8002")).andReturn()
        assertEquals("/mandates/203#proposals-title", model(absent)["back"])
        assertEquals("← Offres reçues", model(absent)["backLabel"])
    }

    @Test
    fun `AC3 - the received-offer page opened from the home returns to the home Offres section`() {
        val result = mvc.perform(
            get("/mandates/203/offers-received/8002").param("back", "/#home-offers-title"),
        ).andReturn()

        assertEquals("/#home-offers-title", model(result)["back"])
        assertEquals("← Accueil", model(result)["backLabel"])
        assertEquals("?back=/%23home-offers-title", model(result)["pageQuery"])
        assertEquals("&back=/%23home-offers-title", model(result)["backQuery"])
    }

    @Test
    fun `AC5 - an invalid received-offer origin falls back to the listing mandate's Suivi des correspondances`() {
        listOf(
            "https://evil.example/x",
            "javascript:alert(1)",
            "//evil",
            "/listings/501",
            "/mandates/abc",
        ).forEach { back ->
            val result = mvc.perform(get("/mandates/203/offers-received/8002").param("back", back)).andReturn()

            assertEquals("/mandates/203#proposals-title", model(result)["back"], back)
            assertEquals("← Offres reçues", model(result)["backLabel"], back)
        }
    }

    @Test
    fun `AC6 - transmitting the offer keeps the origin it was opened from`() {
        val home = "/#home-offers-title"
        val homeBack = "&back=/%23home-offers-title"

        var result = mvc.perform(
            post("/mandates/203/offers-received/8002/transmit").param("version", "4").param("back", home),
        ).andReturn()
        assertEquals(
            "/mandates/203/offers-received/8002?outcome=transmitted$homeBack",
            result.response.redirectedUrl,
        )

        doThrow(conflict(ErrorCode.OFFER_NOT_WITH_AGENT)).whenever(offerClient).transmit(any(), any())
        result = mvc.perform(
            post("/mandates/203/offers-received/8002/transmit").param("version", "4").param("back", home),
        ).andReturn()
        assertEquals("/mandates/203/offers-received/8002?outcome=changed$homeBack", result.response.redirectedUrl)

        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(offerClient).transmit(any(), any())
        result = mvc.perform(
            post("/mandates/203/offers-received/8002/transmit").param("version", "4").param("back", home),
        ).andReturn()
        assertEquals("/mandates/203/offers-received/8002?back=/%23home-offers-title", result.response.redirectedUrl)

        doThrow(ResourceAccessException("down")).whenever(offerClient).transmit(any(), any())
        result = mvc.perform(
            post("/mandates/203/offers-received/8002/transmit").param("version", "4").param("back", home),
        ).andReturn()
        assertEquals("/mandates/203/offers-received/8002?outcome=error$homeBack", result.response.redirectedUrl)
    }

    @Test
    fun `not signed in`() {
        doReturn(null).whenever(currentAgent).get()

        assertEquals(
            "redirect:/login",
            mvc.perform(get("/mandates/203/offers-received/8002")).andReturn().modelAndView?.viewName,
        )
    }

    // #920: the agent sends the owner the awaiting offer's e-mail again.

    @Test
    fun `AC2 - resend posts and comes back with resent`() {
        val result = mvc.perform(post("/mandates/203/offers-received/8002/resend-email")).andReturn()

        verify(offerClient).resendEmail(8002L)
        assertEquals(
            "redirect:/mandates/203/offers-received/8002?outcome=resent",
            result.modelAndView?.viewName,
        )
    }

    @Test
    fun `AC4 - a throttled resend comes back with rate-limited`() {
        doThrow(conflict(ErrorCode.OFFER_RATE_LIMITED)).whenever(offerClient).resendEmail(8002L)

        val result = mvc.perform(post("/mandates/203/offers-received/8002/resend-email")).andReturn()

        assertEquals(
            "redirect:/mandates/203/offers-received/8002?outcome=rate-limited",
            result.modelAndView?.viewName,
        )
    }

    @Test
    fun `AC3 - a resend refused because the offer moved on comes back as resend-changed, a failure as resend-error`() {
        listOf(ErrorCode.OFFER_NOT_AWAITING_ANSWER, ErrorCode.OFFER_EXPIRED).forEach { code ->
            doThrow(conflict(code)).whenever(offerClient).resendEmail(8002L)

            val result = mvc.perform(post("/mandates/203/offers-received/8002/resend-email")).andReturn()

            assertEquals(
                "redirect:/mandates/203/offers-received/8002?outcome=resend-changed",
                result.modelAndView?.viewName,
                code,
            )
        }

        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(offerClient).resendEmail(8002L)
        assertEquals(
            "redirect:/mandates/203/offers-received/8002",
            mvc.perform(post("/mandates/203/offers-received/8002/resend-email")).andReturn().modelAndView?.viewName,
        )

        doThrow(ResourceAccessException("down")).whenever(offerClient).resendEmail(8002L)
        assertEquals(
            "redirect:/mandates/203/offers-received/8002?outcome=resend-error",
            mvc.perform(post("/mandates/203/offers-received/8002/resend-email")).andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `AC9 - a resend keeps the origin it was opened from`() {
        val result = mvc.perform(
            post("/mandates/203/offers-received/8002/resend-email").param("back", "/#home-offers-title"),
        ).andReturn()

        verify(offerClient).resendEmail(8002L)
        assertEquals(
            "/mandates/203/offers-received/8002?outcome=resent&back=/%23home-offers-title",
            result.response.redirectedUrl,
        )
    }

    @Test
    fun `resend needs a signed-in agent`() {
        doReturn(null).whenever(currentAgent).get()

        assertEquals(
            "redirect:/login",
            mvc.perform(post("/mandates/203/offers-received/8002/resend-email")).andReturn().modelAndView?.viewName,
        )
        verify(offerClient, never()).resendEmail(any())
    }
}
