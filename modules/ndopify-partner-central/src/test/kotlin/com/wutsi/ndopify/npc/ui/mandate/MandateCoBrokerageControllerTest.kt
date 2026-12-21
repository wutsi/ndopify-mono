package com.wutsi.ndopify.npc.ui.mandate

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.UpdateMandateCoBrokerageRequest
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

/** The co-brokerage form page of an active mandate: one field, one action, then back to the mandate page. */
class MandateCoBrokerageControllerTest {
    private val currentAgent = mock<CurrentAgent>()
    private val mandateClient = mock<NdMandateClient>()
    private val listingClient = mock<NdListingClient>()
    private val tenantContext = mock<TenantContext>()

    // The form only exists for a LISTING mandate (#525); MANDATE itself is a SEARCH one.
    private val listingMandate = MANDATE.copy(mandateType = MandateType.LISTING)
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(listingMandate).whenever(mandateClient).get(201)
        doReturn(CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")))
            .whenever(mandateClient).coBrokerage(201)
        doReturn(TenantFixtures.TENANT).whenever(tenantContext).getTenant()
        // A Long? method of a mock answers 0, not null: no listing unless a test says so
        doReturn(null).whenever(listingClient).findIdByMandate(any(), any())

        mvc = MockMvcBuilders.standaloneSetup(MandateCoBrokerageController(currentAgent, mandateClient, ListingPublicationLookup(listingClient), tenantContext))
            .setControllerAdvice(HttpClientErrorHandler(mock()))
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .build()
    }

    private fun model(result: MvcResult) = result.modelAndView!!.model

    private fun outcome(result: MvcResult) = result.flashMap[MandateController.CO_BROKERAGE_OUTCOME]

    private fun form(value: String?): MockHttpServletRequestBuilder {
        val builder = post("/mandates/201/co-brokerage")
        value?.let { builder.param("rate", it) }
        return builder
    }

    @Test
    fun `the form opens pre-filled with the share`() {
        val result = mvc.perform(get("/mandates/201/co-brokerage")).andReturn()

        assertEquals("mandate/co-brokerage", result.modelAndView?.viewName)
        assertEquals(MandateCoBrokerageForm(rate = "50"), model(result)["form"])
        assertEquals(listingMandate, model(result)["mandate"])
    }

    @Test
    fun `a wrong share keeps the answer`() {
        val result = mvc.perform(form("51")).andReturn()

        assertEquals("mandate/co-brokerage", result.modelAndView?.viewName)
        assertEquals(mapOf("rate" to "Indiquez un nombre entier de 0 à 50."), model(result)["errors"])
        assertEquals(MandateCoBrokerageForm(rate = "51"), model(result)["form"])
        verify(mandateClient, com.nhaarman.mockitokotlin2.never())
            .updateCoBrokerage(org.mockito.ArgumentMatchers.eq(201L), any())
    }

    @Test
    fun `a valid share is sent to the co-brokerage action`() {
        val result = mvc.perform(form("30")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals(MandateController.CO_BROKERAGE_SAVED, outcome(result))
        val request = argumentCaptor<UpdateMandateCoBrokerageRequest>()
        verify(mandateClient).updateCoBrokerage(org.mockito.ArgumentMatchers.eq(201L), request.capture())
        assertEquals(30, request.firstValue.rate)
        assertEquals(listingMandate.version, request.firstValue.version)
    }

    @Test
    fun `a search mandate's form URL goes back to its page`() {
        doReturn(MANDATE).whenever(mandateClient).get(201)

        val result = mvc.perform(get("/mandates/201/co-brokerage")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertNull(outcome(result))
        verify(mandateClient, com.nhaarman.mockitokotlin2.never()).coBrokerage(any())
    }

    @Test
    fun `a search mandate's form post goes back and writes nothing`() {
        doReturn(MANDATE).whenever(mandateClient).get(201)

        val result = mvc.perform(form("30")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertNull(outcome(result))
        verify(mandateClient, com.nhaarman.mockitokotlin2.never())
            .updateCoBrokerage(org.mockito.ArgumentMatchers.eq(201L), any())
    }

    @Test
    fun `a search mandate's invalid form post goes back too`() {
        doReturn(MANDATE).whenever(mandateClient).get(201)

        val result = mvc.perform(form("51")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertNull(outcome(result))
        verify(mandateClient, com.nhaarman.mockitokotlin2.never()).coBrokerage(any())
    }

    @Test
    fun `a closed mandate goes back to its page`() {
        doReturn(listingMandate.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(201)

        val result = mvc.perform(get("/mandates/201/co-brokerage")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        verify(mandateClient, com.nhaarman.mockitokotlin2.never()).coBrokerage(any())
    }

    @Test
    fun `an invalid share on a closed mandate goes back to its page`() {
        doReturn(listingMandate.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(201)

        val result = mvc.perform(form("51")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, outcome(result))
    }

    @Test
    fun `a valid share on a closed mandate is not sent`() {
        doReturn(listingMandate.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(201)

        val result = mvc.perform(form("30")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, outcome(result))
        verify(mandateClient, com.nhaarman.mockitokotlin2.never())
            .updateCoBrokerage(org.mockito.ArgumentMatchers.eq(201L), any())
    }

    @Test
    fun `an unreachable server goes back with a failure`() {
        doThrow(org.springframework.web.client.RestClientException("down"))
            .whenever(mandateClient).updateCoBrokerage(org.mockito.ArgumentMatchers.eq(201L), any())

        val result = mvc.perform(form("30")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals(MandateController.FAILED, outcome(result))
    }

    @Test
    fun `a stale share goes back to the mandate page`() {
        val ex = HttpClientErrorException(HttpStatus.CONFLICT)
        ex.setBodyConvertFunction { ErrorResponse(Error(code = ErrorCode.MANDATE_VERSION_CONFLICT)) }
        doThrow(ex).whenever(mandateClient).updateCoBrokerage(org.mockito.ArgumentMatchers.eq(201L), any())

        val result = mvc.perform(form("30")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, outcome(result))
    }

    @Test
    fun `a failed read goes back to the mandate page`() {
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(mandateClient).coBrokerage(201)

        val result = mvc.perform(get("/mandates/201/co-brokerage")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals(MandateController.FAILED, outcome(result))
    }

    @Test
    fun `a published listing goes back to its page`() {
        doReturn(MANDATE.copy(status = MandateStatus.APPROVED, mandateType = MandateType.LISTING))
            .whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, 20)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = Date()))
            .whenever(listingClient).get(501)

        val result = mvc.perform(get("/mandates/201/co-brokerage")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        verify(mandateClient, com.nhaarman.mockitokotlin2.never()).coBrokerage(any())
    }

    @Test
    fun `a failed listing read goes back with a change`() {
        doReturn(MANDATE.copy(status = MandateStatus.APPROVED, mandateType = MandateType.LISTING))
            .whenever(mandateClient).get(201)
        doThrow(RestClientException("down")).whenever(listingClient).findIdByMandate(201, 20)

        val result = mvc.perform(get("/mandates/201/co-brokerage")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, outcome(result))
    }

    @Test
    fun `a failed listing read after its id goes back with a change`() {
        doReturn(MANDATE.copy(status = MandateStatus.APPROVED, mandateType = MandateType.LISTING))
            .whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, 20)
        doThrow(RestClientException("down")).whenever(listingClient).get(501)

        val result = mvc.perform(get("/mandates/201/co-brokerage")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals(MandateController.CHANGED, outcome(result))
    }

    @Test
    fun `an unpublished listing keeps the form open`() {
        doReturn(MANDATE.copy(status = MandateStatus.APPROVED, mandateType = MandateType.LISTING))
            .whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, 20)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.DRAFT, publishedAt = null))
            .whenever(listingClient).get(501)

        val result = mvc.perform(get("/mandates/201/co-brokerage")).andReturn()

        assertEquals("mandate/co-brokerage", result.modelAndView?.viewName)
        assertEquals(CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")), model(result)["offer"])
    }

    @Test
    fun `the form model carries the current offer parts`() {
        val result = mvc.perform(get("/mandates/201/co-brokerage")).andReturn()

        val parts = model(result)["parts"] as CoBrokerageParts
        assertEquals("50 %", parts.share)
        assertEquals("6,25M FCFA", parts.amount?.replace('\u00A0', ' '))
        assertEquals("250M FCFA", parts.base?.replace('\u00A0', ' '))
    }

    @Test
    fun `an unloadable mandate goes to the message page`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(mandateClient).get(201)

        val result = mvc.perform(form("30")).andReturn()

        assertEquals("redirect:/", result.modelAndView?.viewName)
        assertNull(outcome(result))
    }
}
