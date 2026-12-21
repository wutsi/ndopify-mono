package com.wutsi.ndopify.npc.ui.mandate

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.UpdateMandateVisitFeeRequest
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.service.TenantFixtures
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.layout.HttpClientErrorHandler
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.web.core.service.TenantContext
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.eq
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.RestClientException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The visit-fee page of an active mandate: one field, one action, then back to the mandate page. */
class MandateVisitFeeControllerTest {
    private val currentAgent = mock<CurrentAgent>()
    private val mandateClient = mock<NdMandateClient>()
    private val listingClient = mock<NdListingClient>()
    private val tenantContext = mock<TenantContext>()

    private val searchMandate = MANDATE.copy(
        status = MandateStatus.APPROVED,
        visitFee = Money(5000, "XAF"),
        version = 7,
    )
    private val listingMandate = searchMandate.copy(mandateType = MandateType.LISTING)
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(searchMandate).whenever(mandateClient).get(201)
        doReturn(TenantFixtures.TENANT).whenever(tenantContext).getTenant()
        // A Long? method of a mock answers 0, not null: no listing unless a test says so
        doReturn(null).whenever(listingClient).findIdByMandate(any(), any())

        mvc = MockMvcBuilders
            .standaloneSetup(
                MandateVisitFeeController(
                    currentAgent,
                    mandateClient,
                    ListingPublicationLookup(listingClient),
                    tenantContext,
                ),
            )
            .setControllerAdvice(HttpClientErrorHandler(mock()))
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .build()
    }

    private fun model(result: MvcResult) = result.modelAndView!!.model

    private fun outcome(result: MvcResult) = result.flashMap[MandateController.VISIT_FEE_OUTCOME]

    private fun form(value: String? = "5000", version: String? = "7"): MockHttpServletRequestBuilder {
        val builder = post("/mandates/201/visit-fee")
        value?.let { builder.param("visitFee", it) }
        version?.let { builder.param("version", it) }
        return builder
    }

    @Test
    fun `AC1 - GET prefills the form for an active search mandate`() {
        val result = mvc.perform(get("/mandates/201/visit-fee")).andReturn()

        assertEquals("mandate/visit-fee", result.modelAndView?.viewName)
        val form = model(result)["form"] as MandateVisitFeeForm
        assertEquals("5 000", form.visitFee.replace('\u00A0', ' '))
        assertEquals(7L, form.version)
        assertEquals("FCFA", model(result)["currency"])
        assertEquals(searchMandate, model(result)["mandate"])
    }

    @Test
    fun `AC1 - POST saves and comes back with the saved flash`() {
        // The page's version is the form's, not the reloaded mandate's
        doReturn(searchMandate.copy(version = 99)).whenever(mandateClient).get(201)

        val result = mvc.perform(form("5000", "7")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals(MandateController.VISIT_FEE_SAVED, outcome(result))
        val request = argumentCaptor<UpdateMandateVisitFeeRequest>()
        verify(mandateClient).updateVisitFee(eq(201L), request.capture())
        assertEquals(Money(5000, "XAF"), request.firstValue.visitFee)
        assertEquals(7L, request.firstValue.version)
    }

    @Test
    fun `AC2 - an active listing mandate whose listing is not published shows the form`() {
        doReturn(listingMandate).whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, 20)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.DRAFT, publishedAt = null))
            .whenever(listingClient).get(501)

        val result = mvc.perform(get("/mandates/201/visit-fee")).andReturn()

        assertEquals("mandate/visit-fee", result.modelAndView?.viewName)
        assertEquals(listingMandate, model(result)["mandate"])
    }

    @Test
    fun `AC3 - a published listing's mandate redirects GET and POST to its page without a write`() {
        doReturn(listingMandate).whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, 20)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = Date()))
            .whenever(listingClient).get(501)

        val show = mvc.perform(get("/mandates/201/visit-fee")).andReturn()
        val save = mvc.perform(form()).andReturn()

        assertEquals("redirect:/mandates/201", show.modelAndView?.viewName)
        assertNull(outcome(show))
        assertEquals("redirect:/mandates/201", save.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, outcome(save))
        verify(mandateClient, never()).updateVisitFee(eq(201L), any())
    }

    @Test
    fun `AC4 - a mandate that is not active redirects to its page`() {
        doReturn(searchMandate.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(201)

        val show = mvc.perform(get("/mandates/201/visit-fee")).andReturn()
        val save = mvc.perform(form()).andReturn()

        assertEquals("redirect:/mandates/201", show.modelAndView?.viewName)
        assertEquals("redirect:/mandates/201", save.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, outcome(save))
        verify(mandateClient, never()).updateVisitFee(eq(201L), any())
    }

    @Test
    fun `AC5 - an invalid amount re-renders the form with its error and no write`() {
        val result = mvc.perform(form("abc")).andReturn()

        assertEquals("mandate/visit-fee", result.modelAndView?.viewName)
        assertEquals(
            mapOf("visitFee" to MandateVisitFeeRules.INVALID),
            model(result)["errors"],
        )
        assertEquals(MandateVisitFeeForm("abc", 7), model(result)["form"])
        verify(mandateClient, never()).updateVisitFee(eq(201L), any())
    }

    @Test
    fun `AC6 - a 409 from the server comes back with the changed flash`() {
        for (status in listOf(HttpStatus.CONFLICT, HttpStatus.FORBIDDEN, HttpStatus.NOT_FOUND)) {
            doThrow(HttpClientErrorException(status)).whenever(mandateClient).updateVisitFee(eq(201L), any())

            val result = mvc.perform(form()).andReturn()

            assertEquals("redirect:/mandates/201", result.modelAndView?.viewName, status.toString())
            assertEquals(MandateController.CHANGED, outcome(result), status.toString())
        }
    }

    @Test
    fun `AC6 - an other error comes back with the failed flash`() {
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR))
            .whenever(mandateClient).updateVisitFee(eq(201L), any())
        assertEquals(MandateController.FAILED, outcome(mvc.perform(form()).andReturn()))

        doThrow(RestClientException("down")).whenever(mandateClient).updateVisitFee(eq(201L), any())
        assertEquals(MandateController.FAILED, outcome(mvc.perform(form()).andReturn()))
    }

    @Test
    fun `a failed listing read goes back with a change`() {
        doReturn(listingMandate).whenever(mandateClient).get(201)
        doThrow(RestClientException("down")).whenever(listingClient).findIdByMandate(201, 20)

        val result = mvc.perform(get("/mandates/201/visit-fee")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, outcome(result))
    }

    @Test
    fun `an unloadable mandate goes to the message page`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(mandateClient).get(201)

        val result = mvc.perform(get("/mandates/201/visit-fee")).andReturn()

        assertEquals("redirect:/", result.modelAndView?.viewName)
        assertNull(outcome(result))
    }
}
