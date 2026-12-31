package com.wutsi.ndopify.npc.ui.offer

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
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
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.DocumentField
import com.wutsi.ndopify.mandate.dto.DocumentStatus
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.mandate.dto.MandateDocument
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.client.ndopify.NdCustomerClient
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateDocumentClient
import com.wutsi.ndopify.npc.client.ndopify.NdMatchClient
import com.wutsi.ndopify.npc.client.ndopify.NdOfferClient
import com.wutsi.ndopify.npc.service.TenantFixtures
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.layout.HttpClientErrorHandler
import com.wutsi.ndopify.npc.ui.mandate.MandateController
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.CUSTOMER
import com.wutsi.ndopify.npc.ui.match.MatchFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.offer.dto.CreateOfferRequest
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.UpdateOfferRequest
import com.wutsi.ndopify.web.core.service.TenantContext
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import java.time.Clock
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OfferControllerTest {
    private val currentAgent = mock<CurrentAgent>()
    private val mandateClient = mock<NdMandateClient>()
    private val matchClient = mock<NdMatchClient>()
    private val listingClient = mock<NdListingClient>()
    private val documentClient = mock<NdMandateDocumentClient>()
    private val customerClient = mock<NdCustomerClient>()
    private val agentClient = mock<NdAgentClient>()
    private val offerClient = mock<NdOfferClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private val clock = Clock.fixed(OfferFixtures.NOW.toInstant(), ZoneOffset.UTC)
    private lateinit var mvc: MockMvc

    private val mandate = MatchFixtures.MANDATE
    private val match = MatchFixtures.MATCH_A.copy(
        id = 9008,
        mandateId = 204,
        listingId = 3012,
        status = MatchStatus.ACCEPTED,
    )
    private val offer = OfferFixtures.RENTAL_OFFER.copy(mandateId = 204, matchId = 9008, listingId = 3012)
    private val documents = listOf(
        document(1, DocumentType.PAY_SLIP, DocumentStatus.EXTRACTED),
        document(2, DocumentType.NATIONAL_ID, DocumentStatus.EXTRACTED),
        document(3, DocumentType.PROOF_OF_FUNDS, DocumentStatus.UPLOADED),
    )

    @BeforeEach
    fun setUp() {
        OfferFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(mandate).whenever(mandateClient).get(204)
        doReturn(match).whenever(matchClient).get(9008)
        doReturn(OfferFixtures.RENTAL).whenever(listingClient).get(3012)
        doReturn(OfferFixtures.RENTAL.copy(agentId = OfferFixtures.OTHER_AGENT.id))
            .whenever(listingClient).get(3012)
        doReturn(documents).whenever(documentClient).search(204)
        doReturn(CUSTOMER).whenever(customerClient).get(300)
        doReturn(offer).whenever(offerClient).get(8002)
        doReturn(OfferFixtures.OTHER_AGENT).whenever(agentClient).get(30)

        val controller = OfferController(
            currentAgent,
            mandateClient,
            matchClient,
            listingClient,
            documentClient,
            customerClient,
            agentClient,
            offerClient,
            locationClient,
            tenantContext,
            clock,
            7,
        )
        mvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(HttpClientErrorHandler(mock()))
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .build()
    }

    private fun model(result: MvcResult) = result.modelAndView!!.model

    @Suppress("UNCHECKED_CAST")
    private fun errors(result: MvcResult) = model(result)["errors"] as Map<String, String>

    private fun renderForm(vararg params: Pair<String, String>): MockHttpServletRequestBuilder {
        val builder = post("/mandates/204/offers").param("match", "9008")
        params.forEach { (name, value) -> builder.param(name, value) }
        return builder
    }

    private fun updateForm(vararg params: Pair<String, String>): MockHttpServletRequestBuilder {
        val builder = post("/mandates/204/offers/8002")
        params.forEach { (name, value) -> builder.param(name, value) }
        return builder
    }

    private fun badRequest(parameter: String): HttpClientErrorException {
        val ex = HttpClientErrorException(HttpStatus.BAD_REQUEST)
        ex.setBodyConvertFunction {
            ErrorResponse(
                Error(
                    code = ErrorCode.HTTP_INVALID_PARAMETER,
                    parameter = Parameter(name = parameter),
                ),
            )
        }
        return ex
    }

    private fun conflict(code: String, data: Map<String, Any>? = null): HttpClientErrorException {
        val ex = HttpClientErrorException(HttpStatus.CONFLICT)
        ex.setBodyConvertFunction { ErrorResponse(Error(code = code, data = data)) }
        return ex
    }

    // The form

    @Test
    fun `form is opened from the accepted match`() {
        val result = mvc.perform(get("/mandates/204/offers/new").param("match", "9008")).andReturn()

        assertEquals("offer/form", result.modelAndView?.viewName)
        assertEquals(mandate, model(result)["mandate"])
        assertEquals(match, model(result)["match"])
        assertEquals(OfferFixtures.RENTAL.copy(agentId = OfferFixtures.OTHER_AGENT.id), model(result)["listing"])
        assertNull(model(result)["locked"])
        verify(matchClient).get(9008)
        verify(listingClient).get(3012)
    }

    @Test
    fun `form is prefilled from the listing`() {
        val result = mvc.perform(get("/mandates/204/offers/new").param("match", "9008")).andReturn()

        val form = model(result)["form"] as OfferForm
        assertEquals(MandateLabels.formatNumber(300_000), form.rent)
        assertEquals("3", form.advanceRent)
        assertEquals("2", form.securityDeposit)
        assertEquals("12", form.leaseTerm)
        assertEquals("", form.price)
        assertFalse(model(result)["sale"] as Boolean)
        assertEquals("/mandates/204#matches-title", model(result)["back"])
    }

    @Test
    fun `a sale form`() {
        val saleMandate = mandate.copy(listingType = ListingType.SALE)
        val saleMatch = match.copy(id = 9007, listingId = 601)
        doReturn(saleMandate).whenever(mandateClient).get(204)
        doReturn(saleMatch).whenever(matchClient).get(9007)
        doReturn(OfferFixtures.SALE).whenever(listingClient).get(601)

        val result = mvc.perform(get("/mandates/204/offers/new").param("match", "9007")).andReturn()

        assertEquals("offer/form", result.modelAndView?.viewName)
        assertTrue(model(result)["sale"] as Boolean)
        val form = model(result)["form"] as OfferForm
        assertEquals(MandateLabels.formatNumber(250_000_000), form.price)
        assertEquals("", form.rent)
    }

    @Test
    fun `no eligible document`() {
        doReturn(
            listOf(
                document(2, DocumentType.NATIONAL_ID, DocumentStatus.EXTRACTED),
                document(3, DocumentType.PROOF_OF_FUNDS, DocumentStatus.UPLOADED),
            ),
        ).whenever(documentClient).search(204)

        val result = mvc.perform(get("/mandates/204/offers/new").param("match", "9008")).andReturn()

        assertTrue((model(result)["documents"] as List<*>).isEmpty())
    }

    @Test
    fun `match not accepted is the locked view`() {
        doReturn(match.copy(status = MatchStatus.ACTIVE)).whenever(matchClient).get(9008)

        val result = mvc.perform(get("/mandates/204/offers/new").param("match", "9008")).andReturn()

        assertEquals("offer/form", result.modelAndView?.viewName)
        assertEquals(OfferController.LOCKED_MATCH, model(result)["locked"])
    }

    @Test
    fun `listing no longer published is the locked view`() {
        doReturn(OfferFixtures.RENTAL.copy(status = ListingStatus.SOLD)).whenever(listingClient).get(3012)

        val result = mvc.perform(get("/mandates/204/offers/new").param("match", "9008")).andReturn()

        assertEquals("offer/form", result.modelAndView?.viewName)
        assertEquals(OfferController.LOCKED_LISTING, model(result)["locked"])
    }

    @Test
    fun `form - an under-offer listing is the locked view`() {
        doReturn(OfferFixtures.RENTAL.copy(underOffer = true)).whenever(listingClient).get(3012)

        val result = mvc.perform(get("/mandates/204/offers/new").param("match", "9008")).andReturn()

        assertEquals("offer/form", result.modelAndView?.viewName)
        assertEquals(OfferController.LOCKED_UNDER_OFFER, model(result)["locked"])
    }

    @Test
    fun `form of another agent's mandate is refused`() {
        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(mandateClient).get(204)

        assertEquals(
            "redirect:/",
            mvc.perform(get("/mandates/204/offers/new").param("match", "9008")).andReturn().modelAndView?.viewName,
        )
    }

    // The create

    @Test
    fun `creates a numbered draft`() {
        doReturn(8002L).whenever(offerClient).create(any())

        val result = mvc.perform(
            renderForm(
                "rent" to "235 000",
                "advanceRent" to "3",
                "securityDeposit" to "2",
                "leaseTerm" to "12",
                "comment" to "Le client propose 235 000 FCFA par mois.",
                "documentIds" to "1",
            ),
        ).andReturn()

        assertEquals("redirect:/offers/8002?outcome=created", result.modelAndView?.viewName)
        val request = argumentCaptor<CreateOfferRequest>()
        verify(offerClient).create(request.capture())
        assertEquals(204L, request.firstValue.mandateId)
        assertEquals(9008L, request.firstValue.matchId)
        assertEquals(235_000L, request.firstValue.price)
        assertEquals(3, request.firstValue.advanceRent)
        assertEquals(listOf(1L), request.firstValue.documentIds)
    }

    @Test
    fun `server 400 keeps the answers and the field error`() {
        doThrow(badRequest("price")).whenever(offerClient).create(any())

        val result = mvc.perform(
            renderForm(
                "rent" to "300 000",
                "advanceRent" to "0",
                "securityDeposit" to "0",
                "leaseTerm" to "12",
            ),
        ).andReturn()

        assertEquals("offer/form", result.modelAndView?.viewName)
        assertEquals(OfferRules.RENT_REQUIRED, errors(result)["rent"])
        assertEquals("300 000", (model(result)["form"] as OfferForm).rent)
    }

    @Test
    fun `conflict points to the existing offer`() {
        doThrow(conflict(ErrorCode.OFFER_ALREADY_EXISTS, mapOf("offerId" to 8002)))
            .whenever(offerClient).create(any())

        val result = mvc.perform(
            renderForm(
                "rent" to "300 000",
                "advanceRent" to "0",
                "securityDeposit" to "0",
                "leaseTerm" to "12",
            ),
        ).andReturn()

        assertEquals("offer/form", result.modelAndView?.viewName)
        assertEquals(8002L, model(result)["conflictOfferId"])
        assertEquals("OFF-2026-000042", model(result)["conflictNumber"])
    }

    @Test
    fun `a server conflict renders the matching locked view`() {
        val cases = listOf(
            ErrorCode.MATCH_NOT_ACCEPTED to OfferController.LOCKED_MATCH,
            ErrorCode.LISTING_NOT_PUBLISHED to OfferController.LOCKED_LISTING,
            ErrorCode.MANDATE_NOT_APPROVED to OfferController.LOCKED_MANDATE,
            ErrorCode.MANDATE_NOT_SEARCH to OfferController.LOCKED_MANDATE,
            ErrorCode.LISTING_UNDER_OFFER to OfferController.LOCKED_UNDER_OFFER,
        )
        cases.forEach { (code, locked) ->
            doThrow(conflict(code)).whenever(offerClient).create(any())

            val result = mvc.perform(
                renderForm(
                    "rent" to "300 000",
                    "advanceRent" to "0",
                    "securityDeposit" to "0",
                    "leaseTerm" to "12",
                ),
            ).andReturn()

            assertEquals("offer/form", result.modelAndView?.viewName)
            assertEquals(locked, model(result)["locked"], code)
        }
    }

    // The draft page, the edit and the delete

    @Test
    fun `draft page shows only Modifier and Supprimer`() {
        val result = mvc.perform(get("/offers/8002")).andReturn()

        assertEquals("offer/show", result.modelAndView?.viewName)
        val view = model(result)["offer"] as OfferView
        assertEquals("OFF-2026-000042", view.number)
        assertTrue(view.editable)
        assertTrue(view.deletable)
        assertEquals("Ray Sponsible", view.customerName)
        assertEquals(false, model(result)["deleting"])
    }

    @Test
    fun `edit prefills and the property is read-only`() {
        val result = mvc.perform(get("/mandates/204/offers/8002/edit")).andReturn()

        assertEquals("offer/form", result.modelAndView?.viewName)
        assertTrue(model(result)["editing"] as Boolean)
        assertEquals("OFF-2026-000042", model(result)["offerNumber"])
        assertEquals(OfferRules.forOffer(offer), model(result)["form"])
        assertEquals(OfferFixtures.RENTAL.copy(agentId = OfferFixtures.OTHER_AGENT.id), model(result)["listing"])
        assertEquals(OfferPriceDeltaView("-65K FCFA / mois", "below"), model(result)["priceDelta"])
        assertEquals(",", model(result)["decimalSeparator"])
    }

    @Test
    fun `updates the same offer`() {
        val result = mvc.perform(
            updateForm(
                "version" to "4",
                "rent" to "235 000",
                "advanceRent" to "3",
                "securityDeposit" to "2",
                "leaseTerm" to "12",
                "comment" to "Conditions revues.",
                "documentIds" to "1",
            ),
        ).andReturn()

        assertEquals("redirect:/offers/8002?outcome=updated", result.modelAndView?.viewName)
        val request = argumentCaptor<UpdateOfferRequest>()
        verify(offerClient).update(eq(8002L), request.capture())
        assertEquals(4L, request.firstValue.version)
        assertEquals(235_000L, request.firstValue.price)
        assertEquals("Conditions revues.", request.firstValue.comment)
        assertEquals(listOf(1L), request.firstValue.documentIds)
    }

    @Test
    fun `stale version keeps the answers and shows changed`() {
        doThrow(conflict(ErrorCode.OFFER_VERSION_CONFLICT)).whenever(offerClient).update(eq(8002L), any())
        doReturn(offer.copy(version = 5)).whenever(offerClient).get(8002)

        val result = mvc.perform(
            updateForm(
                "version" to "4",
                "rent" to "235 000",
                "advanceRent" to "3",
                "securityDeposit" to "2",
                "leaseTerm" to "12",
                "comment" to "Le client propose 235 000 FCFA par mois.",
            ),
        ).andReturn()

        assertEquals("offer/form", result.modelAndView?.viewName)
        assertEquals(true, model(result)["changed"])
        val form = model(result)["form"] as OfferForm
        assertEquals(5L, form.version)
        assertEquals("235 000", form.rent)
        assertEquals(emptyMap(), errors(result))
    }

    @Test
    fun `delete confirmation is rendered on delete 1`() {
        val result = mvc.perform(get("/offers/8002").param("delete", "1")).andReturn()

        assertEquals("offer/show", result.modelAndView?.viewName)
        assertEquals(true, model(result)["deleting"])
    }

    @Test
    fun `AC6 - deleting a draft offer returns to the search mandate's Suivi des correspondances`() {
        val result = mvc.perform(post("/offers/8002/delete")).andReturn()

        verify(offerClient).delete(8002L)
        assertEquals("redirect:/mandates/204#matches-title", result.modelAndView?.viewName)
        assertEquals(8002L, result.flashMap[MandateController.OFFER_DELETED])
    }

    @Test
    fun `unknown and denied offers`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(offerClient).get(999L)
        val unknown = mvc.perform(get("/offers/999")).andReturn()
        assertEquals("offer/show", unknown.modelAndView?.viewName)
        assertEquals(true, model(unknown)["unknown"])

        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(offerClient).get(8002)
        val denied = mvc.perform(get("/offers/8002")).andReturn()
        assertEquals("offer/show", denied.modelAndView?.viewName)
        assertEquals(true, model(denied)["denied"])
    }

    @Test
    fun `not signed in`() {
        doReturn(null).whenever(currentAgent).get()

        assertEquals("redirect:/login", mvc.perform(get("/offers/8002")).andReturn().modelAndView?.viewName)
    }

    // The defensive paths: the page never 500s on a moved-on mandate, a stale listing or an unreadable read.

    @Test
    fun `form - a mandate that isn't a signed search is the locked view`() {
        doReturn(mandate.copy(status = MandateStatus.ASSIGNED)).whenever(mandateClient).get(204)

        val result = mvc.perform(get("/mandates/204/offers/new").param("match", "9008")).andReturn()

        assertEquals("offer/form", result.modelAndView?.viewName)
        assertEquals(OfferController.LOCKED_MANDATE, model(result)["locked"])
    }

    @Test
    fun `form - a missing or unknown match goes back to the matches`() {
        assertEquals(
            "redirect:/mandates/204#matches-title",
            mvc.perform(get("/mandates/204/offers/new")).andReturn().modelAndView?.viewName,
        )
        assertEquals(
            "redirect:/mandates/204#matches-title",
            mvc.perform(get("/mandates/204/offers/new").param("match", "9999")).andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `form - another mandate's match goes back`() {
        doReturn(match.copy(mandateId = 205)).whenever(matchClient).get(9008)

        assertEquals(
            "redirect:/mandates/204#matches-title",
            mvc.perform(get("/mandates/204/offers/new").param("match", "9008")).andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `form - an unreadable location list leaves the property's place out`() {
        doThrow(ResourceAccessException("down")).whenever(locationClient).locations(any())

        val result = mvc.perform(get("/mandates/204/offers/new").param("match", "9008")).andReturn()

        assertEquals("offer/form", result.modelAndView?.viewName)
        assertEquals(null, (model(result)["property"] as OfferPropertyView).place)
    }

    @Test
    fun `create - a mandate that isn't a signed search is the locked view`() {
        doReturn(mandate.copy(status = MandateStatus.ASSIGNED)).whenever(mandateClient).get(204)

        val result = mvc.perform(
            renderForm("rent" to "300 000", "advanceRent" to "0", "securityDeposit" to "0", "leaseTerm" to "12"),
        ).andReturn()

        assertEquals(OfferController.LOCKED_MANDATE, model(result)["locked"])
    }

    @Test
    fun `create - an unknown match goes back to the matches`() {
        assertEquals(
            "redirect:/mandates/204#matches-title",
            mvc.perform(
                post("/mandates/204/offers").param("match", "9999")
                    .param("rent", "300 000")
                    .param("leaseTerm", "12"),
            ).andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `create - a match no longer accepted is the locked view`() {
        doReturn(match.copy(status = MatchStatus.ACTIVE)).whenever(matchClient).get(9008)

        val result = mvc.perform(
            renderForm("rent" to "300 000", "advanceRent" to "0", "securityDeposit" to "0", "leaseTerm" to "12"),
        ).andReturn()

        assertEquals(OfferController.LOCKED_MATCH, model(result)["locked"])
    }

    @Test
    fun `create - a listing no longer published is the locked view`() {
        doReturn(OfferFixtures.RENTAL.copy(status = ListingStatus.SOLD)).whenever(listingClient).get(3012)

        val result = mvc.perform(
            renderForm("rent" to "300 000", "advanceRent" to "0", "securityDeposit" to "0", "leaseTerm" to "12"),
        ).andReturn()

        assertEquals(OfferController.LOCKED_LISTING, model(result)["locked"])
    }

    @Test
    fun `create - an under-offer listing is the locked view without a call`() {
        doReturn(OfferFixtures.RENTAL.copy(underOffer = true)).whenever(listingClient).get(3012)

        val result = mvc.perform(
            renderForm("rent" to "300 000", "advanceRent" to "0", "securityDeposit" to "0", "leaseTerm" to "12"),
        ).andReturn()

        assertEquals(OfferController.LOCKED_UNDER_OFFER, model(result)["locked"])
        verify(offerClient, never()).create(any())
    }

    @Test
    fun `create - a server failure is the generic form error`() {
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR))
            .whenever(offerClient).create(any())

        val result = mvc.perform(
            renderForm("rent" to "300 000", "advanceRent" to "0", "securityDeposit" to "0", "leaseTerm" to "12"),
        ).andReturn()

        assertEquals("offer/form", result.modelAndView?.viewName)
        assertEquals(OfferOutcomes.text(OfferOutcomes.ERROR), model(result)["error"])
    }

    @Test
    fun `create - an unmapped field or an unknown conflict is the generic form error`() {
        doThrow(badRequest("matchId")).whenever(offerClient).create(any())
        var result = mvc.perform(
            renderForm("rent" to "300 000", "advanceRent" to "0", "securityDeposit" to "0", "leaseTerm" to "12"),
        ).andReturn()
        assertEquals(OfferOutcomes.text(OfferOutcomes.ERROR), model(result)["error"])

        doThrow(conflict("SOMETHING_ELSE")).whenever(offerClient).create(any())
        result = mvc.perform(
            renderForm("rent" to "300 000", "advanceRent" to "0", "securityDeposit" to "0", "leaseTerm" to "12"),
        ).andReturn()
        assertEquals(OfferOutcomes.text(OfferOutcomes.ERROR), model(result)["error"])
    }

    @Test
    fun `create - a 403 renders the mandate locked view`() {
        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(offerClient).create(any())

        val result = mvc.perform(
            renderForm("rent" to "300 000", "advanceRent" to "0", "securityDeposit" to "0", "leaseTerm" to "12"),
        ).andReturn()

        assertEquals(OfferController.LOCKED_MANDATE, model(result)["locked"])
    }

    @Test
    fun `create - a malformed error body is the generic form error`() {
        val ex = HttpClientErrorException(HttpStatus.BAD_REQUEST)
        ex.setBodyConvertFunction { throw IllegalStateException("bad body") }
        doThrow(ex).whenever(offerClient).create(any())

        val result = mvc.perform(
            renderForm("rent" to "300 000", "advanceRent" to "0", "securityDeposit" to "0", "leaseTerm" to "12"),
        ).andReturn()

        assertEquals(OfferOutcomes.text(OfferOutcomes.ERROR), model(result)["error"])
    }

    @Test
    fun `show - a server failure is the unavailable view`() {
        doThrow(ResourceAccessException("down")).whenever(offerClient).get(8002)

        val result = mvc.perform(get("/offers/8002")).andReturn()

        assertEquals("offer/show", result.modelAndView?.viewName)
        assertEquals(true, model(result)["unavailable"])
    }

    @Test
    fun `show - an unreadable customer leaves the name out`() {
        doThrow(ResourceAccessException("down")).whenever(customerClient).get(300)

        val result = mvc.perform(get("/offers/8002")).andReturn()

        assertEquals(null, (model(result)["offer"] as OfferView).customerName)
    }

    @Test
    fun `edit - another mandate's offer, or a mandate that moved on, goes back to the offer`() {
        assertEquals(
            "redirect:/offers/8002",
            mvc.perform(get("/mandates/205/offers/8002/edit")).andReturn().modelAndView?.viewName,
        )

        doReturn(mandate.copy(status = MandateStatus.ASSIGNED)).whenever(mandateClient).get(204)
        assertEquals(
            "redirect:/offers/8002",
            mvc.perform(get("/mandates/204/offers/8002/edit")).andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `edit - an unreadable listing keeps the property's number`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(listingClient).get(3012)

        val result = mvc.perform(get("/mandates/204/offers/8002/edit")).andReturn()

        val property = model(result)["property"] as OfferPropertyView
        assertEquals("Annonce n° 3012", property.label)
        assertEquals(null, property.askedPrice)
    }

    @Test
    fun `update - local errors keep the answers`() {
        val result = mvc.perform(
            updateForm("version" to "4", "rent" to "0", "leaseTerm" to "", "advanceRent" to "0", "securityDeposit" to "0"),
        ).andReturn()

        assertEquals("offer/form", result.modelAndView?.viewName)
        assertEquals(OfferRules.RENT_REQUIRED, errors(result)["rent"])
        verify(offerClient, never()).update(any(), any())
    }

    @Test
    fun `update - a mandate that moved on goes to the mandate with changed`() {
        doThrow(conflict(ErrorCode.MANDATE_NOT_APPROVED)).whenever(offerClient).update(eq(8002L), any())

        val result = mvc.perform(
            updateForm(
                "version" to "4",
                "rent" to "235 000",
                "advanceRent" to "3",
                "securityDeposit" to "2",
                "leaseTerm" to "12",
            ),
        ).andReturn()

        assertEquals("redirect:/mandates/204", result.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, result.flashMap[MandateController.OUTCOME])
    }

    @Test
    fun `update - an unknown offer goes home`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(offerClient).get(999L)

        assertEquals(
            "redirect:/mandates/204",
            mvc.perform(post("/mandates/204/offers/999").param("version", "1").param("rent", "235 000"))
                .andReturn().modelAndView?.viewName,
        )
        assertEquals(
            "redirect:/",
            mvc.perform(post("/mandates/abc/offers/999").param("version", "1").param("rent", "235 000"))
                .andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `update - a server failure is the generic form error`() {
        doThrow(ResourceAccessException("down")).whenever(offerClient).update(eq(8002L), any())

        val result = mvc.perform(
            updateForm(
                "version" to "4",
                "rent" to "235 000",
                "advanceRent" to "3",
                "securityDeposit" to "2",
                "leaseTerm" to "12",
            ),
        ).andReturn()

        assertEquals(OfferOutcomes.text(OfferOutcomes.ERROR), model(result)["error"])
    }

    @Test
    fun `update - an unmapped server refusal is the generic form error`() {
        doThrow(badRequest("comment")).whenever(offerClient).update(eq(8002L), any())

        val result = mvc.perform(
            updateForm(
                "version" to "4",
                "rent" to "235 000",
                "advanceRent" to "3",
                "securityDeposit" to "2",
                "leaseTerm" to "12",
            ),
        ).andReturn()

        assertEquals(OfferOutcomes.text(OfferOutcomes.ERROR), model(result)["error"])
    }

    @Test
    fun `update - a stale version whose offer can't be re-read goes to the mandate`() {
        doThrow(conflict(ErrorCode.OFFER_VERSION_CONFLICT)).whenever(offerClient).update(eq(8002L), any())
        doReturn(offer).doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(offerClient).get(8002)

        val result = mvc.perform(
            updateForm(
                "version" to "4",
                "rent" to "235 000",
                "advanceRent" to "3",
                "securityDeposit" to "2",
                "leaseTerm" to "12",
            ),
        ).andReturn()

        assertEquals("redirect:/mandates/204", result.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, result.flashMap[MandateController.OUTCOME])
    }

    @Test
    fun `delete - a refused or failed deletion comes back safely`() {
        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(offerClient).delete(8002L)
        assertEquals("redirect:/", mvc.perform(post("/offers/8002/delete")).andReturn().modelAndView?.viewName)

        doThrow(conflict("SOMETHING_ELSE")).whenever(offerClient).delete(8002L)
        var result = mvc.perform(post("/offers/8002/delete")).andReturn()
        assertEquals("redirect:/mandates/204#matches-title", result.modelAndView?.viewName)
        assertEquals(MandateController.FAILED, result.flashMap[MandateController.OUTCOME])

        doThrow(ResourceAccessException("down")).whenever(offerClient).delete(8002L)
        result = mvc.perform(post("/offers/8002/delete")).andReturn()
        assertEquals(MandateController.FAILED, result.flashMap[MandateController.OUTCOME])
    }

    // #918: the Listing Proposal card as the Offer flow's return origin

    @Test
    fun `form keeps a validated Listing Proposal card origin`() {
        val back = "/mandates/203#proposal-2061-title"
        val result = mvc.perform(get("/mandates/204/offers/new").param("match", "9008").param("back", back)).andReturn()

        assertEquals(back, model(result)["back"])
        assertEquals("← Suivi des correspondances", model(result)["backLabel"])
        assertEquals(back, model(result)["backOrigin"])
    }

    @Test
    fun `form ignores a foreign origin and keeps the search matches default`() {
        val result = mvc.perform(
            get("/mandates/204/offers/new").param("match", "9008").param("back", "https://evil.example/x"),
        ).andReturn()

        assertEquals("/mandates/204#matches-title", model(result)["back"])
        assertNull(model(result)["backOrigin"])
    }

    @Test
    fun `form on the home origin reads Accueil`() {
        val result = mvc.perform(
            get("/mandates/204/offers/new").param("match", "9008").param("back", "/#home-offers-title"),
        ).andReturn()

        assertEquals("/#home-offers-title", model(result)["back"])
        assertEquals("← Accueil", model(result)["backLabel"])
    }

    @Test
    fun `create keeps the Listing Proposal card origin on the new draft's page`() {
        doReturn(8002L).whenever(offerClient).create(any())

        val result = mvc.perform(
            renderForm(
                "rent" to "235 000",
                "advanceRent" to "3",
                "securityDeposit" to "2",
                "leaseTerm" to "12",
                "back" to "/mandates/203#proposal-2061-title",
            ),
        ).andReturn()

        assertEquals(
            "redirect:/offers/8002?outcome=created&back=/mandates/203%23proposal-2061-title",
            result.modelAndView?.viewName,
        )
    }

    @Test
    fun `create refused on a server error keeps the origin on the form`() {
        doThrow(badRequest("price")).whenever(offerClient).create(any())

        val result = mvc.perform(
            renderForm(
                "rent" to "300 000",
                "advanceRent" to "0",
                "securityDeposit" to "0",
                "leaseTerm" to "12",
                "back" to "/mandates/203#proposal-2061-title",
            ),
        ).andReturn()

        assertEquals("offer/form", result.modelAndView?.viewName)
        assertEquals("/mandates/203#proposal-2061-title", model(result)["back"])
        assertEquals("/mandates/203#proposal-2061-title", model(result)["backOrigin"])
    }

    @Test
    fun `edit and update keep the origin`() {
        val back = "/mandates/203#proposal-2061-title"
        val edit = mvc.perform(get("/mandates/204/offers/8002/edit").param("back", back)).andReturn()
        assertEquals("offer/form", edit.modelAndView?.viewName)
        assertEquals(back, model(edit)["back"])
        assertEquals(back, model(edit)["backOrigin"])

        val update = mvc.perform(
            updateForm(
                "version" to "4",
                "rent" to "235 000",
                "advanceRent" to "3",
                "securityDeposit" to "2",
                "leaseTerm" to "12",
                "back" to back,
            ),
        ).andReturn()
        assertEquals(
            "redirect:/offers/8002?outcome=updated&back=/mandates/203%23proposal-2061-title",
            update.modelAndView?.viewName,
        )
    }

    @Test
    fun `update on a moved-on mandate returns to the origin with changed`() {
        doThrow(conflict(ErrorCode.OFFER_VERSION_CONFLICT)).whenever(offerClient).update(eq(8002L), any())
        doReturn(null).whenever(offerClient).get(8002L)

        val result = mvc.perform(
            updateForm(
                "version" to "4",
                "rent" to "235 000",
                "advanceRent" to "3",
                "securityDeposit" to "2",
                "leaseTerm" to "12",
                "back" to "/mandates/203#proposal-2061-title",
            ),
        ).andReturn()

        assertEquals("redirect:/mandates/203#proposal-2061-title", result.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, result.flashMap[MandateController.OUTCOME])
    }

    @Test
    fun `delete returns to a validated mandate origin with the deleted draft flash`() {
        val result = mvc.perform(
            post("/offers/8002/delete").param("back", "/mandates/203#proposal-2061-title"),
        ).andReturn()

        verify(offerClient).delete(8002L)
        assertEquals("redirect:/mandates/203#proposal-2061-title", result.modelAndView?.viewName)
        assertEquals(8002L, result.flashMap[MandateController.OFFER_DELETED])
    }

    @Test
    fun `delete ignores a home or foreign origin and keeps today's destination`() {
        listOf("/#home-offers-title", "https://evil.example/mandates/203").forEach { back ->
            val result = mvc.perform(post("/offers/8002/delete").param("back", back)).andReturn()

            assertEquals("redirect:/mandates/204#matches-title", result.modelAndView?.viewName, back)
        }
    }

    private fun document(id: Long, type: DocumentType, status: DocumentStatus) = MandateDocument(
        id = id,
        mandateId = 204,
        type = type,
        title = "Bulletin de paie — octobre 2026",
        status = status,
        fields = listOf(DocumentField("netSalary", "450000"), DocumentField("currency", "XAF")),
    )

    // #515: the send, the withdrawal and who may act

    private fun withOffer(value: com.wutsi.ndopify.offer.dto.Offer) {
        doReturn(value.copy(mandateId = 204, matchId = 9008, listingId = 3012)).whenever(offerClient).get(8002)
    }

    @Test
    fun `AC1 - a sendable draft's page carries the signing deadline date and the version its send posts`() {
        val deadline = TenantFixtures.FORMATTER.date(Date(OfferFixtures.NOW.time + 7 * 86_400_000L))

        val page = mvc.perform(get("/offers/8002")).andReturn()
        assertTrue((model(page)["offer"] as OfferView).sendable)
        assertEquals(deadline, model(page)["sendDeadline"])
        assertEquals(4L, model(page)["offerVersion"])
        assertNull(model(page)["sending"])

        val withSend = mvc.perform(get("/offers/8002").param("send", "1")).andReturn()
        assertEquals("offer/show", withSend.modelAndView?.viewName)
        assertEquals(deadline, model(withSend)["sendDeadline"])
        assertEquals(4L, model(withSend)["offerVersion"])
        assertNull(model(withSend)["sending"])
    }

    @Test
    fun `AC3 - send=1 is ignored on a sent offer and on a blocked draft`() {
        withOffer(OfferFixtures.AWAITING_OFFER)
        val sent = mvc.perform(get("/offers/8002").param("send", "1")).andReturn()
        assertEquals("offer/show", sent.modelAndView?.viewName)
        assertNull(model(sent)["sendDeadline"])
        assertNull(model(sent)["offerVersion"])
        assertNull(model(sent)["sending"])

        withOffer(OfferFixtures.RENTAL_OFFER)
        val blocked = mvc.perform(
            get("/offers/8002").param("outcome", "send-unpublished").param("send", "1"),
        ).andReturn()
        assertEquals("offer/show", blocked.modelAndView?.viewName)
        assertEquals("send-unpublished", model(blocked)["blocked"])
        assertNull(model(blocked)["sendDeadline"])
        assertNull(model(blocked)["offerVersion"])
        assertNull(model(blocked)["sending"])
    }

    @Test
    fun `AC2 - send posts the version and comes back with sent`() {
        val result = mvc.perform(post("/offers/8002/send").param("version", "4")).andReturn()

        verify(offerClient).send(8002L, 4L)
        assertEquals("redirect:/offers/8002?outcome=sent", result.modelAndView?.viewName)
    }

    @Test
    fun `AC5 - each refused send comes back with its reason`() {
        mapOf(
            ErrorCode.OFFER_VERSION_CONFLICT to "send-changed",
            ErrorCode.OFFER_NOT_DRAFT to "already-sent",
            ErrorCode.LISTING_NOT_PUBLISHED to "send-unpublished",
            ErrorCode.MATCH_NOT_ACCEPTED to "send-match",
            ErrorCode.MANDATE_NOT_APPROVED to "send-mandate",
            "unknown-conflict" to "error",
        ).forEach { (code, outcome) ->
            doThrow(conflict(code)).whenever(offerClient).send(any(), any())

            val result = mvc.perform(post("/offers/8002/send").param("version", "4")).andReturn()

            assertEquals("redirect:/offers/8002?outcome=$outcome", result.modelAndView?.viewName, code)
        }
    }

    @Test
    fun `a send refused for access or failing comes back safely`() {
        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(offerClient).send(any(), any())
        assertEquals(
            "redirect:/offers/8002",
            mvc.perform(post("/offers/8002/send").param("version", "4")).andReturn().modelAndView?.viewName,
        )

        doThrow(badRequest("documentIds")).whenever(offerClient).send(any(), any())
        assertEquals(
            "redirect:/offers/8002?outcome=error",
            mvc.perform(post("/offers/8002/send").param("version", "4")).andReturn().modelAndView?.viewName,
        )

        doThrow(ResourceAccessException("down")).whenever(offerClient).send(any(), any())
        assertEquals(
            "redirect:/offers/8002?outcome=error",
            mvc.perform(post("/offers/8002/send").param("version", "4")).andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `a refused send's outcome names the blocked view, on a draft only`() {
        val result = mvc.perform(get("/offers/8002").param("outcome", "send-unpublished")).andReturn()
        assertEquals("send-unpublished", model(result)["blocked"])
        assertNull(model(result)["outcomeText"])

        withOffer(OfferFixtures.AWAITING_OFFER)
        val sent = mvc.perform(get("/offers/8002").param("outcome", "send-unpublished")).andReturn()
        assertNull(model(sent)["blocked"])
    }

    @Test
    fun `withdraw=1 opens the confirmation on an awaiting or a signed offer only`() {
        assertEquals(
            false,
            model(mvc.perform(get("/offers/8002").param("withdraw", "1")).andReturn())["withdrawing"],
        )

        listOf(OfferFixtures.AWAITING_OFFER, OfferFixtures.SIGNED_OFFER).forEach {
            withOffer(it)
            val result = mvc.perform(get("/offers/8002").param("withdraw", "1")).andReturn()
            assertEquals(true, model(result)["withdrawing"], it.status.name)
        }

        withOffer(OfferFixtures.AWAITING_OFFER.copy(deadline = Date(OfferFixtures.NOW.time - 1)))
        assertEquals(
            false,
            model(mvc.perform(get("/offers/8002").param("withdraw", "1")).andReturn())["withdrawing"],
        )
    }

    @Test
    fun `withdraw posts and comes back with withdrawn`() {
        withOffer(OfferFixtures.AWAITING_OFFER)

        val result = mvc.perform(post("/offers/8002/withdraw")).andReturn()

        verify(offerClient).withdraw(8002L)
        assertEquals("redirect:/offers/8002?outcome=withdrawn", result.modelAndView?.viewName)
    }

    @Test
    fun `a refused withdrawal comes back with changed, a failure with error`() {
        doThrow(conflict(ErrorCode.OFFER_NOT_WITHDRAWABLE)).whenever(offerClient).withdraw(any())
        assertEquals(
            "redirect:/offers/8002?outcome=changed",
            mvc.perform(post("/offers/8002/withdraw")).andReturn().modelAndView?.viewName,
        )

        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(offerClient).withdraw(any())
        assertEquals(
            "redirect:/offers/8002",
            mvc.perform(post("/offers/8002/withdraw")).andReturn().modelAndView?.viewName,
        )

        doThrow(ResourceAccessException("down")).whenever(offerClient).withdraw(any())
        assertEquals(
            "redirect:/offers/8002?outcome=error",
            mvc.perform(post("/offers/8002/withdraw")).andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `send and withdraw need a signed-in agent`() {
        doReturn(null).whenever(currentAgent).get()

        assertEquals("redirect:/login", mvc.perform(post("/offers/8002/send")).andReturn().modelAndView?.viewName)
        assertEquals("redirect:/login", mvc.perform(post("/offers/8002/withdraw")).andReturn().modelAndView?.viewName)
        verify(offerClient, never()).send(any(), any())
        verify(offerClient, never()).withdraw(any())
    }

    @Test
    fun `an admin reading another agent's mandate sees no action`() {
        doReturn(mandate.copy(agentId = 99)).whenever(mandateClient).get(204)

        val draft = mvc.perform(get("/offers/8002")).andReturn()
        val view = model(draft)["offer"] as OfferView
        assertFalse(view.editable)
        assertFalse(view.deletable)
        assertFalse(view.sendable)
        assertNull(model(draft)["sendDeadline"])
        assertNull(model(draft)["offerVersion"])

        withOffer(OfferFixtures.SIGNED_OFFER)
        val signed = mvc.perform(get("/offers/8002").param("withdraw", "1")).andReturn()
        assertFalse((model(signed)["offer"] as OfferView).withdrawable)
        assertEquals(false, model(signed)["withdrawing"])
    }

    @Test
    fun `the buyer's name comes from the offer`() {
        withOffer(OfferFixtures.AWAITING_OFFER)

        val result = mvc.perform(get("/offers/8002")).andReturn()

        assertEquals("Sandrine Eboa", (model(result)["offer"] as OfferView).customerName)
    }

    // #516: the handoff, the own-inventory transmission and the relayed refusal.

    private val ownerSignature = com.wutsi.ndopify.offer.dto.OfferSignature(
        role = com.wutsi.ndopify.offer.dto.OfferSignatureRole.OWNER,
        decision = com.wutsi.ndopify.offer.dto.OfferSignatureDecision.SIGNED,
        legalName = "Rodrigue Essomba",
        decidedAt = OfferFixtures.DECIDED,
        signatureHash = OfferFixtures.HASH,
    )

    private fun withAgent(offer: com.wutsi.ndopify.offer.dto.Offer) {
        withOffer(offer)
    }

    private fun withOwner(offer: com.wutsi.ndopify.offer.dto.Offer) {
        doReturn(offer.copy(mandateId = 204, matchId = 9008, listingId = 3012)).whenever(offerClient).get(8002)
    }

    @Test
    fun `forward=1 opens the confirmation on a buyer-signed offer of A`() {
        doReturn(OfferFixtures.RENTAL.copy(agentId = 30)).whenever(listingClient).get(3012)
        withAgent(OfferFixtures.SIGNED_OFFER)

        val result = mvc.perform(get("/offers/8002").param("forward", "1")).andReturn()

        assertEquals("offer/show", result.modelAndView?.viewName)
        assertEquals(true, model(result)["forwarding"])
        assertEquals(4L, model(result)["offerVersion"])
    }

    @Test
    fun `forward posts the version and comes back with forwarded`() {
        val result = mvc.perform(post("/offers/8002/forward").param("version", "4")).andReturn()

        verify(offerClient).forward(8002L, 4L)
        assertEquals("redirect:/offers/8002?outcome=forwarded", result.modelAndView?.viewName)
    }

    @Test
    fun `each refused forward comes back with its outcome`() {
        mapOf(
            ErrorCode.OFFER_NOT_BUYER_SIGNED to "already-sent",
            ErrorCode.OFFER_VERSION_CONFLICT to "changed",
            ErrorCode.OFFER_NOT_WITH_OWNER to "changed",
            "unknown-conflict" to "error",
        ).forEach { (code, outcome) ->
            doThrow(conflict(code)).whenever(offerClient).forward(any(), any())

            val result = mvc.perform(post("/offers/8002/forward").param("version", "4")).andReturn()

            assertEquals("redirect:/offers/8002?outcome=$outcome", result.modelAndView?.viewName, code)
        }
    }

    @Test
    fun `a forward refused for access or failing comes back safely`() {
        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(offerClient).forward(any(), any())
        assertEquals(
            "redirect:/offers/8002",
            mvc.perform(post("/offers/8002/forward").param("version", "4")).andReturn().modelAndView?.viewName,
        )

        doThrow(ResourceAccessException("down")).whenever(offerClient).forward(any(), any())
        assertEquals(
            "redirect:/offers/8002?outcome=error",
            mvc.perform(post("/offers/8002/forward").param("version", "4")).andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `the signed page reads the listing mandate to name the failed check`() {
        doReturn(OfferFixtures.SIGNED_OFFER).whenever(offerClient).get(8002)
        doReturn(mandate.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(204)
        doReturn(mandate.copy(id = 301, mandateType = MandateType.LISTING, status = MandateStatus.APPROVED))
            .whenever(mandateClient).get(301)

        val result = mvc.perform(get("/offers/8002")).andReturn()

        assertEquals("search-mandate", (result.modelAndView!!.model["offer"] as OfferView).forwardBlocked)
    }

    @Test
    fun `the page loads the seller's agent and omits A`() {
        val result = mvc.perform(get("/offers/8002")).andReturn()

        verify(agentClient).get(30)
        verify(agentClient, never()).get(20)
        val view = model(result)["offer"] as OfferView
        assertEquals("Marlyse Tchana", view.parties[1].name)
        assertEquals("https://wa.me/237677123456", view.parties[1].whatsappUrl)
    }

    @Test
    fun `an admin loads both agents`() {
        doReturn(AGENT.copy(id = 99)).whenever(currentAgent).get()
        doReturn(AGENT).whenever(agentClient).get(20)

        val result = mvc.perform(get("/offers/8002")).andReturn()

        verify(agentClient).get(30)
        verify(agentClient).get(20)
        assertEquals(4, (model(result)["offer"] as OfferView).parties.size)
    }

    @Test
    fun `a failed agent read still renders the page`() {
        doThrow(ResourceAccessException("down")).whenever(agentClient).get(30)

        val result = mvc.perform(get("/offers/8002")).andReturn()

        assertEquals("offer/show", result.modelAndView?.viewName)
        assertEquals("un autre agent", (model(result)["offer"] as OfferView).parties[1].name)
    }

    @Test
    fun `a relay query is ignored`() {
        val result = mvc.perform(get("/offers/8002").param("relay", "1")).andReturn()

        assertEquals("offer/show", result.modelAndView?.viewName)
        assertNull(model(result)["relaying"])
        assertNull(model(result)["relayForm"])
    }

    @Test
    fun `the relay route is gone`() {
        val result = mvc.perform(post("/offers/8002/relay-refusal").param("version", "4").param("reason", "PRICE")).andReturn()

        assertEquals(404, result.response.status)
    }

    @Test
    fun `an admin reads the handoff without any action`() {
        doReturn(mandate.copy(agentId = 99)).whenever(mandateClient).get(204)
        doReturn(OfferFixtures.RENTAL.copy(agentId = 30)).whenever(listingClient).get(3012)
        withAgent(OfferFixtures.SIGNED_OFFER)

        val result = mvc.perform(get("/offers/8002").param("forward", "1").param("relay", "1")).andReturn()

        val view = model(result)["offer"] as OfferView
        assertFalse(view.forwardable)
        assertEquals(false, model(result)["forwarding"])
        assertNull(model(result)["relaying"])
    }

    // #520: A closes the accepted offer at its price.

    private fun withAccepted() {
        doReturn(mandate.copy(status = MandateStatus.UNDER_OFFER)).whenever(mandateClient).get(204)
        withOffer(OfferFixtures.OWNER_APPROVED_OFFER)
    }

    @Test
    fun `close=1 opens the confirmation only for a closeable accepted offer`() {
        withAccepted()
        val page = mvc.perform(get("/offers/8002").param("close", "1")).andReturn()
        assertEquals(true, (model(page)["offer"] as OfferView).closing)
        assertEquals(4L, model(page)["offerVersion"])

        doReturn(mandate).whenever(mandateClient).get(204)
        val notUnderOffer = mvc.perform(get("/offers/8002").param("close", "1")).andReturn()
        assertEquals(false, (model(notUnderOffer)["offer"] as OfferView).closing)

        withAccepted()
        withOffer(OfferFixtures.CLOSED_OFFER)
        val closed = mvc.perform(get("/offers/8002").param("close", "1")).andReturn()
        assertEquals(false, (model(closed)["offer"] as OfferView).closing)

        withOffer(OfferFixtures.RENTAL_OFFER)
        val draft = mvc.perform(get("/offers/8002").param("close", "1")).andReturn()
        assertEquals(false, (model(draft)["offer"] as OfferView).closing)
    }

    @Test
    fun `close posts the version and comes back with closed`() {
        val result = mvc.perform(post("/offers/8002/close").param("version", "4")).andReturn()

        verify(offerClient).close(8002L, 4L)
        assertEquals("redirect:/offers/8002?outcome=closed", result.modelAndView?.viewName)
    }

    @Test
    fun `each refused close comes back with its outcome`() {
        mapOf(
            ErrorCode.OFFER_VERSION_CONFLICT to "close-changed",
            ErrorCode.OFFER_NOT_OWNER_APPROVED to "close-not-accepted",
            ErrorCode.MANDATE_NOT_UNDER_OFFER to "close-not-under-offer",
            "unknown-conflict" to "close-changed",
        ).forEach { (code, outcome) ->
            doThrow(conflict(code)).whenever(offerClient).close(any(), any())

            val result = mvc.perform(post("/offers/8002/close").param("version", "4")).andReturn()

            assertEquals("redirect:/offers/8002?outcome=$outcome", result.modelAndView?.viewName, code)
        }
    }

    @Test
    fun `a close refused for access goes back to the page and a failure is an error`() {
        listOf(HttpStatus.FORBIDDEN, HttpStatus.NOT_FOUND).forEach { status ->
            doThrow(HttpClientErrorException(status)).whenever(offerClient).close(any(), any())
            assertEquals(
                "redirect:/offers/8002",
                mvc.perform(post("/offers/8002/close").param("version", "4")).andReturn().modelAndView?.viewName,
                status.name,
            )
        }

        doThrow(ResourceAccessException("down")).whenever(offerClient).close(any(), any())
        assertEquals(
            "redirect:/offers/8002?outcome=error",
            mvc.perform(post("/offers/8002/close").param("version", "4")).andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `the listing agent gets no close`() {
        doReturn(mandate.copy(agentId = 99)).whenever(mandateClient).get(204)
        withOffer(OfferFixtures.OWNER_APPROVED_OFFER)

        val result = mvc.perform(get("/offers/8002").param("close", "1")).andReturn()

        val view = model(result)["offer"] as OfferView
        assertFalse(view.closeable)
        assertFalse(view.closing)
    }

    @Test
    fun `close needs a signed-in agent`() {
        doReturn(null).whenever(currentAgent).get()

        assertEquals(
            "redirect:/login",
            mvc.perform(post("/offers/8002/close").param("version", "4")).andReturn().modelAndView?.viewName,
        )
        verify(offerClient, never()).close(any(), any())
    }

    // #519: A declares the accepted deal sans suite.

    // The accepted deal with the listing held by another agent, as in production: A is only the search's agent
    private fun withAcceptedAsSearchAgent() {
        withAccepted()
        doReturn(OfferFixtures.RENTAL.copy(agentId = 9999)).whenever(listingClient).get(3012)
    }

    @Test
    fun `fall-through=1 opens the confirmation only for a fall-throughable offer`() {
        withAcceptedAsSearchAgent()
        val page = mvc.perform(get("/offers/8002").param("fall-through", "1")).andReturn()
        assertEquals(true, (model(page)["offer"] as OfferView).declaring)
        assertEquals(4L, model(page)["offerVersion"])

        doReturn(mandate).whenever(mandateClient).get(204)
        val notUnderOffer = mvc.perform(get("/offers/8002").param("fall-through", "1")).andReturn()
        assertEquals(false, (model(notUnderOffer)["offer"] as OfferView).declaring)

        withAccepted()
        withOffer(OfferFixtures.FALLEN_THROUGH_OFFER)
        val ended = mvc.perform(get("/offers/8002").param("fall-through", "1")).andReturn()
        assertEquals(false, (model(ended)["offer"] as OfferView).declaring)
    }

    @Test
    fun `declares and redirects with sans-suite`() {
        val result = mvc.perform(
            post("/offers/8002/fall-through")
                .param("version", "4")
                .param("reason", "BUYER_WITHDRAWS")
                .param("comment", "  Le client a trouvé ailleurs.  "),
        ).andReturn()

        verify(offerClient).fallThrough(
            8002L,
            4L,
            OfferFallThroughReason.BUYER_WITHDRAWS,
            "Le client a trouvé ailleurs.",
        )
        assertEquals("redirect:/offers/8002?outcome=sans-suite", result.modelAndView?.viewName)
    }

    @Test
    fun `keeps the answers on a missing reason`() {
        withAcceptedAsSearchAgent()

        val result = mvc.perform(
            post("/offers/8002/fall-through")
                .param("version", "4")
                .param("reason", "")
                .param("comment", "Le client hésite."),
        ).andReturn()

        assertEquals("offer/show", result.modelAndView?.viewName)
        assertEquals(mapOf("reason" to OfferController.FALL_THROUGH_REASON_REQUIRED), model(result)["fallThroughErrors"])
        assertEquals("Le client hésite.", (model(result)["fallThroughForm"] as FallThroughForm).comment)
        verify(offerClient, never()).fallThrough(any(), any(), any(), any())
    }

    @Test
    fun `keeps them on a comment over 1 000`() {
        withAcceptedAsSearchAgent()

        val result = mvc.perform(
            post("/offers/8002/fall-through")
                .param("version", "4")
                .param("reason", "OTHER")
                .param("comment", "x".repeat(1001)),
        ).andReturn()

        assertEquals("offer/show", result.modelAndView?.viewName)
        assertEquals(mapOf("comment" to OfferController.COMMENT_TOO_LONG), model(result)["fallThroughErrors"])
        verify(offerClient, never()).fallThrough(any(), any(), any(), any())
    }

    @Test
    fun `the server's 400 is re-rendered as the form words it`() {
        withAcceptedAsSearchAgent()
        doThrow(badRequest("comment"))
            .whenever(offerClient).fallThrough(8002L, 4L, OfferFallThroughReason.OTHER, null)

        val result = mvc.perform(
            post("/offers/8002/fall-through").param("version", "4").param("reason", "OTHER"),
        ).andReturn()

        assertEquals("offer/show", result.modelAndView?.viewName)
        assertEquals(mapOf("comment" to OfferController.COMMENT_TOO_LONG), model(result)["fallThroughErrors"])
    }

    @Test
    fun `a refused declaration is changed, an access refusal goes back, a failure is an error`() {
        listOf(ErrorCode.OFFER_VERSION_CONFLICT, ErrorCode.MANDATE_NOT_UNDER_OFFER).forEach { code ->
            doThrow(conflict(code))
                .whenever(offerClient).fallThrough(8002L, 4L, OfferFallThroughReason.OTHER, null)

            assertEquals(
                "redirect:/offers/8002?outcome=changed",
                mvc.perform(post("/offers/8002/fall-through").param("version", "4").param("reason", "OTHER"))
                    .andReturn().modelAndView?.viewName,
                code,
            )
        }

        listOf(HttpStatus.FORBIDDEN, HttpStatus.NOT_FOUND).forEach { status ->
            doThrow(HttpClientErrorException(status))
                .whenever(offerClient).fallThrough(8002L, 4L, OfferFallThroughReason.OTHER, null)
            assertEquals(
                "redirect:/offers/8002",
                mvc.perform(post("/offers/8002/fall-through").param("version", "4").param("reason", "OTHER"))
                    .andReturn().modelAndView?.viewName,
                status.name,
            )
        }

        doThrow(ResourceAccessException("down"))
            .whenever(offerClient).fallThrough(8002L, 4L, OfferFallThroughReason.OTHER, null)
        assertEquals(
            "redirect:/offers/8002?outcome=error",
            mvc.perform(post("/offers/8002/fall-through").param("version", "4").param("reason", "OTHER"))
                .andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `fall-through needs a signed-in agent`() {
        doReturn(null).whenever(currentAgent).get()

        assertEquals(
            "redirect:/login",
            mvc.perform(post("/offers/8002/fall-through").param("version", "4").param("reason", "OTHER"))
                .andReturn().modelAndView?.viewName,
        )
        verify(offerClient, never()).fallThrough(any(), any(), any(), any())
    }

    // #765: the offer page returns to its origin and keeps it while acting

    @Test
    fun `AC2 - the offer page opened from its mandate returns to that mandate`() {
        val expanded = mvc.perform(get("/offers/8002").param("back", "/mandates/204#matches-title")).andReturn()
        assertEquals("/mandates/204#matches-title", model(expanded)["back"])
        assertEquals("← Mandat", model(expanded)["backLabel"])
        assertEquals("?back=/mandates/204%23matches-title", model(expanded)["pageQuery"])
        assertEquals("&back=/mandates/204%23matches-title", model(expanded)["backQuery"])

        val absent = mvc.perform(get("/offers/8002")).andReturn()
        assertEquals("/mandates/204#matches-title", model(absent)["back"])
        assertEquals("← Mandat", model(absent)["backLabel"])
    }

    @Test
    fun `AC2 - the offer page opened from the home returns to the home Offres section`() {
        val result = mvc.perform(get("/offers/8002").param("back", "/#home-offers-title")).andReturn()

        assertEquals("/#home-offers-title", model(result)["back"])
        assertEquals("← Accueil", model(result)["backLabel"])
        assertEquals("?back=/%23home-offers-title", model(result)["pageQuery"])
        assertEquals("&back=/%23home-offers-title", model(result)["backQuery"])
    }

    @Test
    fun `AC7 - an invalid offer origin falls back to the mandate page`() {
        listOf(
            "https://evil.example/x",
            "javascript:alert(1)",
            "//evil",
            "/listings/501",
            "/mandates/abc",
        ).forEach { back ->
            val result = mvc.perform(get("/offers/8002").param("back", back)).andReturn()

            assertEquals("/mandates/204#matches-title", model(result)["back"], back)
            assertEquals("← Mandat", model(result)["backLabel"], back)
        }
    }

    @Test
    fun `AC7 - unknown and denied offers have no top back link`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(offerClient).get(999L)
        val unknown = mvc.perform(get("/offers/999").param("back", "/#home-offers-title")).andReturn()
        assertEquals(true, model(unknown)["unknown"])
        assertNull(model(unknown)["back"])

        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(offerClient).get(8002)
        val denied = mvc.perform(get("/offers/8002").param("back", "/#home-offers-title")).andReturn()
        assertEquals(true, model(denied)["denied"])
        assertNull(model(denied)["back"])
    }

    private val ownListing = OfferFixtures.RENTAL.copy(agentId = AGENT.id)
    private val otherMandate = MatchFixtures.MANDATE.copy(agentId = 30)
    private val listingMandate = MatchFixtures.MANDATE.copy(
        id = 301,
        agentId = 30,
        mandateType = MandateType.LISTING,
        status = MandateStatus.APPROVED,
    )

    @Test
    fun `AC1 - the reader's role comes from the Offer's mandates and listing, never the URL`() {
        val asBuyer = mvc.perform(get("/offers/8002")).andReturn()
        assertNotNull(model(asBuyer)["offer"])
        assertNull(model(asBuyer)["received"])
        assertNull((model(asBuyer)["offer"] as OfferView).listingSide)
        // A role-looking query parameter opens no other role's view.
        val withRoleParam = mvc.perform(get("/offers/8002").param("as", "listing")).andReturn()
        assertNotNull(model(withRoleParam)["offer"])
        assertNull(model(withRoleParam)["received"])

        doReturn(ownListing).whenever(listingClient).get(3012)
        doReturn(listingMandate).whenever(mandateClient).get(301)
        doReturn(OfferFixtures.RENTAL_OFFER.copy(status = OfferStatus.WITH_AGENT, mandateId = 204))
            .whenever(offerClient).get(8002)
        val both = mvc.perform(get("/offers/8002")).andReturn()
        assertNotNull(model(both)["offer"])
        assertNull(model(both)["received"])
        assertNotNull((model(both)["offer"] as OfferView).listingSide)
    }

    @Test
    fun `AC3 - the Listing's Agent reads the received Offer on the Offer page with its own default back`() {
        doReturn(otherMandate).whenever(mandateClient).get(204)
        doReturn(ownListing).whenever(listingClient).get(3012)
        doReturn(listingMandate).whenever(mandateClient).get(301)
        doReturn(OfferFixtures.RENTAL_OFFER.copy(status = OfferStatus.WITH_AGENT, mandateId = 204))
            .whenever(offerClient).get(8002)

        val result = mvc.perform(get("/offers/8002")).andReturn()

        val received = model(result)["received"] as ReceivedOfferView
        assertNull(model(result)["offer"])
        assertEquals("/mandates/301#proposals-title", model(result)["back"])
        assertEquals("← Offres reçues", model(result)["backLabel"])
        assertTrue(received.transmittable)
    }

    @Test
    fun `AC4 - the Listing's Agent keeps the listing mandate gates`() {
        doReturn(otherMandate).whenever(mandateClient).get(204)
        doReturn(ownListing).whenever(listingClient).get(3012)
        doReturn(OfferFixtures.RENTAL_OFFER.copy(status = OfferStatus.WITH_AGENT, mandateId = 204))
            .whenever(offerClient).get(8002)
        doReturn(listingMandate.copy(status = MandateStatus.CANCELLED, approvedAt = null))
            .whenever(mandateClient).get(301)
        val denied = mvc.perform(get("/offers/8002")).andReturn()
        assertEquals(true, model(denied)["denied"])
        assertEquals(
            "Elle concerne une autre annonce, ou l'agent de l'acheteur ne vous l'a pas encore transmise.",
            model(denied)["deniedText"],
        )

        doReturn(listingMandate.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(301)
        val ended = mvc.perform(get("/offers/8002")).andReturn()
        val received = model(ended)["received"] as ReceivedOfferView
        assertTrue(received.readOnly)
        assertTrue(!received.transmittable)
    }

    @Test
    fun `AC5 - the same Agent on both sides transmits from the Offer page and defaults to the search mandate`() {
        doReturn(ownListing).whenever(listingClient).get(3012)
        doReturn(listingMandate).whenever(mandateClient).get(301)
        val offer = OfferFixtures.RENTAL_OFFER.copy(status = OfferStatus.WITH_AGENT, mandateId = 204)
        doReturn(offer).whenever(offerClient).get(8002)

        val page = mvc.perform(get("/offers/8002")).andReturn()
        val view = model(page)["offer"] as OfferView
        assertEquals("Côté annonce", view.listingSide?.heading)
        assertEquals("transmit", view.listingSide?.action)
        assertEquals("← Suivi des correspondances", model(page)["backLabel"])

        val sent = mvc.perform(post("/offers/8002/transmit").param("version", "1")).andReturn()
        verify(offerClient).transmit(8002L, 1L)
        assertEquals("redirect:/offers/8002?outcome=transmitted", sent.modelAndView?.viewName)
    }

    @Test
    fun `AC6 - an Admin reads the Buyer's Agent's page and takes no action`() {
        doReturn(AGENT.copy(id = 99)).whenever(currentAgent).get()

        val result = mvc.perform(get("/offers/8002")).andReturn()

        val view = model(result)["offer"] as OfferView
        assertFalse(view.editable)
        assertFalse(view.sendable)
        assertFalse(view.closeable)
        assertNull(view.listingSide)
        assertNull(model(result)["received"])
    }

    @Test
    fun `AC7 - a transmit refused or failed comes back with its listing-side flash`() {
        doReturn(ownListing).whenever(listingClient).get(3012)
        doReturn(listingMandate).whenever(mandateClient).get(301)
        doThrow(conflict(ErrorCode.OFFER_NOT_WITH_AGENT)).whenever(offerClient).transmit(8002L, 1L)

        val result = mvc.perform(post("/offers/8002/transmit").param("version", "1")).andReturn()

        assertEquals("redirect:/offers/8002?outcome=transmit-changed", result.modelAndView?.viewName)
    }

    @Test
    fun `AC5 - the offer actions keep the origin they were opened from`() {
        val home = "/#home-offers-title"
        val homeBack = "&back=/%23home-offers-title"
        val homeQuery = "back=/%23home-offers-title"
        val mandate = "/mandates/204#matches-title"

        var result = mvc.perform(post("/offers/8002/send").param("version", "4").param("back", home)).andReturn()
        assertEquals("/offers/8002?outcome=sent$homeBack", result.response.redirectedUrl)

        doThrow(conflict(ErrorCode.OFFER_VERSION_CONFLICT)).whenever(offerClient).send(any(), any())
        result = mvc.perform(post("/offers/8002/send").param("version", "4").param("back", home)).andReturn()
        assertEquals("/offers/8002?outcome=send-changed$homeBack", result.response.redirectedUrl)

        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(offerClient).send(any(), any())
        result = mvc.perform(post("/offers/8002/send").param("version", "4").param("back", home)).andReturn()
        assertEquals("/offers/8002?$homeQuery", result.response.redirectedUrl)

        result = mvc.perform(post("/offers/8002/forward").param("version", "4").param("back", home)).andReturn()
        assertEquals("/offers/8002?outcome=forwarded$homeBack", result.response.redirectedUrl)

        doThrow(conflict(ErrorCode.OFFER_NOT_BUYER_SIGNED)).whenever(offerClient).forward(any(), any())
        result = mvc.perform(post("/offers/8002/forward").param("version", "4").param("back", home)).andReturn()
        assertEquals("/offers/8002?outcome=already-sent$homeBack", result.response.redirectedUrl)

        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(offerClient).forward(any(), any())
        result = mvc.perform(post("/offers/8002/forward").param("version", "4").param("back", home)).andReturn()
        assertEquals("/offers/8002?$homeQuery", result.response.redirectedUrl)

        result = mvc.perform(post("/offers/8002/withdraw").param("back", home)).andReturn()
        assertEquals("/offers/8002?outcome=withdrawn$homeBack", result.response.redirectedUrl)

        result = mvc.perform(post("/offers/8002/withdraw").param("back", mandate)).andReturn()
        assertEquals("/offers/8002?outcome=withdrawn&back=/mandates/204%23matches-title", result.response.redirectedUrl)

        doThrow(conflict(ErrorCode.OFFER_NOT_WITHDRAWABLE)).whenever(offerClient).withdraw(any())
        result = mvc.perform(post("/offers/8002/withdraw").param("back", home)).andReturn()
        assertEquals("/offers/8002?outcome=changed$homeBack", result.response.redirectedUrl)

        doThrow(ResourceAccessException("down")).whenever(offerClient).withdraw(any())
        result = mvc.perform(post("/offers/8002/withdraw").param("back", home)).andReturn()
        assertEquals("/offers/8002?outcome=error$homeBack", result.response.redirectedUrl)

        result = mvc.perform(post("/offers/8002/close").param("version", "4").param("back", home)).andReturn()
        assertEquals("/offers/8002?outcome=closed$homeBack", result.response.redirectedUrl)

        doThrow(conflict(ErrorCode.MANDATE_NOT_UNDER_OFFER)).whenever(offerClient).close(any(), any())
        result = mvc.perform(post("/offers/8002/close").param("version", "4").param("back", home)).andReturn()
        assertEquals("/offers/8002?outcome=close-not-under-offer$homeBack", result.response.redirectedUrl)

        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(offerClient).close(any(), any())
        result = mvc.perform(post("/offers/8002/close").param("version", "4").param("back", home)).andReturn()
        assertEquals("/offers/8002?$homeQuery", result.response.redirectedUrl)

        result = mvc.perform(
            post("/offers/8002/fall-through")
                .param("version", "4").param("reason", "BUYER_WITHDRAWS").param("back", home),
        ).andReturn()
        assertEquals("/offers/8002?outcome=sans-suite$homeBack", result.response.redirectedUrl)

        doThrow(conflict(ErrorCode.OFFER_VERSION_CONFLICT))
            .whenever(offerClient).fallThrough(8002L, 4L, OfferFallThroughReason.BUYER_WITHDRAWS, null)
        result = mvc.perform(
            post("/offers/8002/fall-through")
                .param("version", "4").param("reason", "BUYER_WITHDRAWS").param("back", home),
        ).andReturn()
        assertEquals("/offers/8002?outcome=changed$homeBack", result.response.redirectedUrl)

        result = mvc.perform(post("/offers/8002/delete").param("back", home)).andReturn()
        assertEquals("/mandates/204#matches-title", result.response.redirectedUrl)
    }

    @Test
    fun `AC5 - a fall-through validation re-render keeps the origin`() {
        withAcceptedAsSearchAgent()

        val result = mvc.perform(
            post("/offers/8002/fall-through")
                .param("version", "4")
                .param("reason", "")
                .param("comment", "Le client hésite.")
                .param("back", "/#home-offers-title"),
        ).andReturn()

        assertEquals("offer/show", result.modelAndView?.viewName)
        assertEquals(
            mapOf("reason" to OfferController.FALL_THROUGH_REASON_REQUIRED),
            model(result)["fallThroughErrors"],
        )
        assertEquals("/#home-offers-title", model(result)["back"])
        assertEquals("← Accueil", model(result)["backLabel"])
        assertEquals("?back=/%23home-offers-title", model(result)["pageQuery"])
        assertEquals("&back=/%23home-offers-title", model(result)["backQuery"])
    }

    @Test
    fun `AC5 - a fall-through server 400 re-render keeps the origin`() {
        withAcceptedAsSearchAgent()
        doThrow(badRequest("comment"))
            .whenever(offerClient).fallThrough(8002L, 4L, OfferFallThroughReason.OTHER, null)

        val result = mvc.perform(
            post("/offers/8002/fall-through")
                .param("version", "4").param("reason", "OTHER").param("back", "/#home-offers-title"),
        ).andReturn()

        assertEquals("offer/show", result.modelAndView?.viewName)
        assertEquals(mapOf("comment" to OfferController.COMMENT_TOO_LONG), model(result)["fallThroughErrors"])
        assertEquals("/#home-offers-title", model(result)["back"])
        assertEquals("← Accueil", model(result)["backLabel"])
        assertEquals("?back=/%23home-offers-title", model(result)["pageQuery"])
        assertEquals("&back=/%23home-offers-title", model(result)["backQuery"])
    }

    // #920: the agent sends the waiting customer the offer's e-mail again.

    @Test
    fun `AC1 - resend posts and comes back with resent`() {
        val result = mvc.perform(post("/offers/8002/resend-email")).andReturn()

        verify(offerClient).resendEmail(8002L)
        assertEquals("redirect:/offers/8002?outcome=resent", result.modelAndView?.viewName)
    }

    @Test
    fun `AC4 - a throttled resend comes back with rate-limited`() {
        doThrow(conflict(ErrorCode.OFFER_RATE_LIMITED)).whenever(offerClient).resendEmail(8002L)

        val result = mvc.perform(post("/offers/8002/resend-email")).andReturn()

        assertEquals("redirect:/offers/8002?outcome=rate-limited", result.modelAndView?.viewName)
    }

    @Test
    fun `AC3 - a resend refused because the offer moved on comes back with changed, a failure with error`() {
        listOf(ErrorCode.OFFER_NOT_AWAITING_ANSWER, ErrorCode.OFFER_EXPIRED).forEach { code ->
            doThrow(conflict(code)).whenever(offerClient).resendEmail(8002L)

            val result = mvc.perform(post("/offers/8002/resend-email")).andReturn()

            assertEquals("redirect:/offers/8002?outcome=changed", result.modelAndView?.viewName, code)
        }

        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(offerClient).resendEmail(8002L)
        assertEquals(
            "redirect:/offers/8002",
            mvc.perform(post("/offers/8002/resend-email")).andReturn().modelAndView?.viewName,
        )

        doThrow(ResourceAccessException("down")).whenever(offerClient).resendEmail(8002L)
        assertEquals(
            "redirect:/offers/8002?outcome=error",
            mvc.perform(post("/offers/8002/resend-email")).andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `AC9 - a resend keeps the origin it was opened from, and a non-numeric id goes home`() {
        val result = mvc.perform(
            post("/offers/8002/resend-email").param("back", "/mandates/204#matches-title"),
        ).andReturn()

        assertEquals(
            "redirect:/offers/8002?outcome=resent&back=/mandates/204%23matches-title",
            result.modelAndView?.viewName,
        )
        assertEquals("redirect:/", mvc.perform(post("/offers/abc/resend-email")).andReturn().modelAndView?.viewName)
    }

    @Test
    fun `resend needs a signed-in agent`() {
        doReturn(null).whenever(currentAgent).get()

        assertEquals(
            "redirect:/login",
            mvc.perform(post("/offers/8002/resend-email")).andReturn().modelAndView?.viewName,
        )
        verify(offerClient, never()).resendEmail(any())
    }
}
