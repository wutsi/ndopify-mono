package com.wutsi.ndopify.npc.ui.mandate

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.RequestMandateApprovalRequest
import com.wutsi.ndopify.npc.client.ndopify.NdContractClient
import com.wutsi.ndopify.npc.client.ndopify.NdCustomerClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.layout.HttpClientErrorHandler
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.CONTRACT
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.APPROVED
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.CUSTOMER
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.PENDING
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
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
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MandateContractControllerTest {
    private val currentAgent = mock<CurrentAgent>()
    private val mandateClient = mock<NdMandateClient>()
    private val contractClient = mock<NdContractClient>()
    private val customerClient = mock<NdCustomerClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        ProfileFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(MANDATE).whenever(mandateClient).get(201)
        doReturn(CUSTOMER).whenever(customerClient).get(CUSTOMER.id!!)

        val controller = MandateContractController(
            currentAgent,
            mandateClient,
            contractClient,
            customerClient,
            locationClient,
            tenantContext,
        )
        mvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(HttpClientErrorHandler(mock()))
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .build()
    }

    private fun model(result: MvcResult) = result.modelAndView!!.model

    private fun outcome(result: MvcResult) = result.flashMap[MandateController.OUTCOME]

    private fun form(vararg params: Pair<String, String>): MockHttpServletRequestBuilder {
        val builder = post("/mandates/201/contract")
        params.forEach { (name, value) -> builder.param(name, value) }
        return builder
    }

    private fun conflict(code: String? = null): HttpClientErrorException {
        val ex = HttpClientErrorException(HttpStatus.CONFLICT)
        ex.setBodyConvertFunction { ErrorResponse(Error(code = code ?: ErrorCode.MANDATE_VERSION_CONFLICT)) }
        return ex
    }

    // Show

    @Test
    fun `show - pre-fills from the contract`() {
        doReturn(PENDING).whenever(mandateClient).get(201)
        doReturn(CONTRACT.copy(durationMonths = 3, visitFee = Money(5000, "XAF"))).whenever(contractClient).get("c-201")

        val result = mvc.perform(get("/mandates/201/contract")).andReturn()

        assertEquals("mandate/contract", result.modelAndView?.viewName)
        assertEquals(MandateContractForm("3", "5000", "8,33"), model(result)["form"])
        assertEquals(true, model(result)["resend"])
        assertEquals("ray@gmail.com", model(result)["email"])
    }

    @Test
    fun `the send page of a sale shows the commission pre-filled`() {
        doReturn(MANDATE.copy(listingType = ListingType.SALE)).whenever(mandateClient).get(201)

        val result = mvc.perform(get("/mandates/201/contract")).andReturn()

        assertEquals("mandate/contract", result.modelAndView?.viewName)
        assertEquals("5", (model(result)["form"] as MandateContractForm).commissionRate)
        assertEquals(true, model(result)["sale"])
    }

    @Test
    fun `the send page of a rental has no sale terms`() {
        val result = mvc.perform(get("/mandates/201/contract")).andReturn()

        assertEquals(false, model(result)["sale"])
    }

    @Test
    fun `the send page of a rental shows the 8,33 default`() {
        val result = mvc.perform(get("/mandates/201/contract")).andReturn()

        assertEquals("mandate/contract", result.modelAndView?.viewName)
        assertEquals("8,33", (model(result)["form"] as MandateContractForm).commissionRate)
    }

    @Test
    fun `a sale without a commission is a field error`() {
        doReturn(MANDATE.copy(listingType = ListingType.SALE)).whenever(mandateClient).get(201)

        val result = mvc.perform(form("durationMonths" to "6", "visitFee" to "0", "commissionRate" to ""))
            .andReturn()

        assertEquals("mandate/contract", result.modelAndView?.viewName)
        assertEquals(
            "Indiquez un pourcentage de 1 à 20, avec deux décimales au plus.",
            errors(result)["commissionRate"],
        )
        verify(mandateClient, never()).requestApproval(any(), any())
    }

    @Test
    fun `a sale at 7 percent sends the rate`() {
        doReturn(MANDATE.copy(listingType = ListingType.SALE)).whenever(mandateClient).get(201)

        val result = mvc.perform(form("durationMonths" to "6", "visitFee" to "0", "commissionRate" to "7"))
            .andReturn()

        assertEquals("redirect:/mandates/201/contract", result.modelAndView?.viewName)
        verify(mandateClient).requestApproval(201, RequestMandateApprovalRequest(6, Money(0, "XAF"), 7.0))
    }

    @Test
    fun `a rental sends its rate`() {
        doReturn(MANDATE.copy(listingType = ListingType.RENTAL)).whenever(mandateClient).get(201)

        val result = mvc.perform(form("durationMonths" to "6", "visitFee" to "0", "commissionRate" to "7"))
            .andReturn()

        assertEquals("redirect:/mandates/201/contract", result.modelAndView?.viewName)
        verify(mandateClient).requestApproval(201, RequestMandateApprovalRequest(6, Money(0, "XAF"), 7.0))
    }

    @Test
    fun `a wrong rate keeps the answers`() {
        doReturn(MANDATE.copy(listingType = ListingType.RENTAL)).whenever(mandateClient).get(201)

        val result = mvc.perform(form("durationMonths" to "3", "visitFee" to "5000", "commissionRate" to "8,333"))
            .andReturn()

        assertEquals("mandate/contract", result.modelAndView?.viewName)
        assertTrue(errors(result).containsKey("commissionRate"), errors(result).toString())
        val formModel = model(result)["form"] as MandateContractForm
        assertEquals("3", formModel.durationMonths)
        assertEquals("5000", formModel.visitFee)
        assertEquals("8,333", formModel.commissionRate)
    }

    @Test
    fun `show - 6 months and no fee without a contract`() {
        val result = mvc.perform(get("/mandates/201/contract")).andReturn()

        assertEquals("mandate/contract", result.modelAndView?.viewName)
        assertEquals(MandateContractForm("6", "0", "8,33"), model(result)["form"])
        assertEquals(false, model(result)["resend"])
        assertNull(model(result)["signatureTtlDays"])
    }

    @Test
    fun `show - a contract from before the visit fee`() {
        doReturn(PENDING).whenever(mandateClient).get(201)
        doReturn(CONTRACT).whenever(contractClient).get("c-201")

        val result = mvc.perform(get("/mandates/201/contract")).andReturn()

        assertEquals(MandateContractForm("6", "0", "8,33"), model(result)["form"])
    }

    @Test
    fun `show - redirects a mandate that can't be sent`() {
        doReturn(PENDING.copy(status = MandateStatus.APPROVED)).whenever(mandateClient).get(201)

        assertEquals(
            "redirect:/mandates/201",
            mvc.perform(get("/mandates/201/contract")).andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `show - a contract that can't be read doesn't offer the defaults`() {
        doReturn(PENDING).whenever(mandateClient).get(201)
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(contractClient).get("c-201")

        val result = mvc.perform(get("/mandates/201/contract")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals("error", outcome(result))
    }

    @Test
    fun `show - a send whose contract can't be read on the way back still says sent`() {
        doReturn(PENDING).whenever(mandateClient).get(201)
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(contractClient).get("c-201")

        val result = mvc.perform(get("/mandates/201/contract").flashAttr(MandateController.OUTCOME, MandateController.SENT))
            .andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals("sent", outcome(result))
    }

    @Test
    fun `show - an unknown or non-numeric id goes to the home page`() {
        assertEquals("redirect:/", mvc.perform(get("/mandates/abc/contract")).andReturn().modelAndView?.viewName)

        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(mandateClient).get(202)
        assertEquals("redirect:/", mvc.perform(get("/mandates/202/contract")).andReturn().modelAndView?.viewName)
    }

    @Test
    fun `show - previews the mandate's terms`() {
        val result = mvc.perform(get("/mandates/201/contract")).andReturn()

        val preview = model(result)["preview"] as ContractPreviewView
        assertEquals("Loyer maximum", preview.terms.first().term)
        assertEquals("Maison · Douala — Bonapriso, Akwa · Ray Sponsible", preview.identity)
        assertEquals(false, preview.warning)
    }

    @Test
    fun `show - a customer that can't be read leaves the name out of the preview`() {
        doThrow(ResourceAccessException("down")).whenever(customerClient).get(CUSTOMER.id!!)

        val result = mvc.perform(get("/mandates/201/contract")).andReturn()

        assertEquals("mandate/contract", result.modelAndView?.viewName)
        assertEquals("Maison · Douala — Bonapriso, Akwa", (model(result)["preview"] as ContractPreviewView).identity)
    }

    @Test
    fun `show - locations that can't be read leave the sector out`() {
        doThrow(ResourceAccessException("timeout")).whenever(locationClient).search(any())

        val result = mvc.perform(get("/mandates/201/contract")).andReturn()

        assertEquals("mandate/contract", result.modelAndView?.viewName)
        assertEquals("Maison · Ray Sponsible", (model(result)["preview"] as ContractPreviewView).identity)
    }

    // Send

    @Test
    fun `send - posts the terms and comes back to the contract page`() {
        val result = mvc.perform(form("durationMonths" to "3", "visitFee" to "5 000", "commissionRate" to "8,33")).andReturn()

        assertEquals("redirect:/mandates/201/contract", result.modelAndView?.viewName)
        assertEquals("sent", outcome(result))
        verify(mandateClient).requestApproval(201, RequestMandateApprovalRequest(3, Money(5000, "XAF"), 8.33))
    }

    @Test
    fun `send - sending again says resent on the contract page`() {
        doReturn(PENDING).whenever(mandateClient).get(201)

        val result = mvc.perform(form("durationMonths" to "6", "visitFee" to "0", "commissionRate" to "8,33")).andReturn()

        assertEquals("redirect:/mandates/201/contract", result.modelAndView?.viewName)
        assertEquals("resent", outcome(result))
    }

    @Test
    fun `send - keeps a duration set through the API`() {
        doReturn(PENDING).whenever(mandateClient).get(201)
        doReturn(CONTRACT.copy(durationMonths = 24)).whenever(contractClient).get("c-201")

        val result = mvc.perform(form("durationMonths" to "24", "visitFee" to "0", "commissionRate" to "8,33")).andReturn()

        assertEquals("resent", outcome(result))
        verify(mandateClient).requestApproval(201, RequestMandateApprovalRequest(24, Money(0, "XAF"), 8.33))
    }

    @Test
    fun `send - a blank duration is a field error`() {
        mvc.perform(form("durationMonths" to "", "visitFee" to "")).andReturn()

        verify(mandateClient, never()).requestApproval(any(), any())
    }

    @Test
    fun `send - invalid terms show the page again`() {
        val result = mvc.perform(form("durationMonths" to "13", "visitFee" to "abc", "commissionRate" to "8,33")).andReturn()

        assertEquals("mandate/contract", result.modelAndView?.viewName)
        assertEquals(MandateContractForm("13", "abc", "8,33"), model(result)["form"])
        assertTrue(errors(result).containsKey("durationMonths"))
        assertTrue(errors(result).containsKey("visitFee"))
        verify(mandateClient, never()).requestApproval(any(), any())
    }

    @Test
    fun `send - a mandate gone while the form was shown is changed`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(mandateClient).get(201)

        val result = mvc.perform(form("durationMonths" to "13", "visitFee" to "0")).andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals("changed", outcome(result))
    }

    @Test
    fun `send - conflict, server error and e-mail conflict`() {
        doThrow(conflict()).whenever(mandateClient).requestApproval(any(), any())
        assertEquals("changed", outcome(mvc.perform(form("durationMonths" to "6", "visitFee" to "0", "commissionRate" to "8,33")).andReturn()))

        doThrow(conflict(ErrorCode.CONTRACT_PARTY_MEMBERSHIP_CONFLICT))
            .whenever(mandateClient).requestApproval(any(), any())
        assertEquals(
            "email-conflict",
            outcome(mvc.perform(form("durationMonths" to "6", "visitFee" to "0", "commissionRate" to "8,33")).andReturn()),
        )

        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR))
            .whenever(mandateClient).requestApproval(any(), any())
        assertEquals("error", outcome(mvc.perform(form("durationMonths" to "6", "visitFee" to "0", "commissionRate" to "8,33")).andReturn()))

        doThrow(ResourceAccessException("down")).whenever(mandateClient).requestApproval(any(), any())
        assertEquals("error", outcome(mvc.perform(form("durationMonths" to "6", "visitFee" to "0", "commissionRate" to "8,33")).andReturn()))
    }

    @Test
    fun `send - an e-mail conflict comes back to the contract page`() {
        doThrow(conflict(ErrorCode.CONTRACT_PARTY_MEMBERSHIP_CONFLICT)).whenever(mandateClient).requestApproval(any(), any())

        val result = mvc.perform(form("durationMonths" to "6", "visitFee" to "0", "commissionRate" to "8,33")).andReturn()

        assertEquals("redirect:/mandates/201/contract", result.modelAndView?.viewName)
        assertEquals("email-conflict", outcome(result))
    }

    @Test
    fun `send - a server error comes back to the contract page`() {
        doThrow(HttpServerErrorException(HttpStatus.BAD_GATEWAY)).whenever(mandateClient).requestApproval(any(), any())
        val failed = mvc.perform(form("durationMonths" to "6", "visitFee" to "0", "commissionRate" to "8,33")).andReturn()
        assertEquals("redirect:/mandates/201/contract", failed.modelAndView?.viewName)
        assertEquals("error", outcome(failed))

        doThrow(ResourceAccessException("down")).whenever(mandateClient).requestApproval(any(), any())
        val down = mvc.perform(form("durationMonths" to "6", "visitFee" to "0", "commissionRate" to "8,33")).andReturn()
        assertEquals("redirect:/mandates/201/contract", down.modelAndView?.viewName)
        assertEquals("error", outcome(down))
    }

    @Test
    fun `send - a mandate that moved on goes to the mandate page`() {
        for (status in listOf(HttpStatus.CONFLICT, HttpStatus.FORBIDDEN, HttpStatus.NOT_FOUND)) {
            doThrow(HttpClientErrorException(status)).whenever(mandateClient).requestApproval(any(), any())

            val result = mvc.perform(form("durationMonths" to "6", "visitFee" to "0", "commissionRate" to "8,33")).andReturn()

            assertEquals("redirect:/mandates/201", result.modelAndView?.viewName, status.toString())
            assertEquals("changed", outcome(result), status.toString())
        }
    }

    @Test
    fun `show - renders the outcome flash`() {
        val result = mvc.perform(get("/mandates/201/contract").flashAttr(MandateController.OUTCOME, MandateController.SENT))
            .andReturn()

        assertEquals("mandate/contract", result.modelAndView?.viewName)
        assertEquals("Mandat envoyé à ray@gmail.com pour signature.", model(result)["outcomeText"])
        assertEquals("success", model(result)["outcomeStyle"])
    }

    @Test
    fun `show - an e-mail conflict is an error worded for the party`() {
        val result = mvc.perform(
            get("/mandates/201/contract").flashAttr(MandateController.OUTCOME, MandateController.EMAIL_CONFLICT),
        ).andReturn()

        assertEquals(
            "L'adresse e-mail du client est déjà utilisée par un autre compte : corrigez-la avant de demander sa signature.",
            model(result)["outcomeText"],
        )
        assertEquals("error", model(result)["outcomeStyle"])
    }

    @Test
    fun `show - passes the outcome on to the mandate page when the mandate can't be sent any more`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)

        val result = mvc.perform(get("/mandates/201/contract").flashAttr(MandateController.OUTCOME, MandateController.SENT))
            .andReturn()

        assertEquals("redirect:/mandates/201", result.modelAndView?.viewName)
        assertEquals("sent", outcome(result))
    }

    @Test
    fun `show - without an outcome there is no flash`() {
        val result = mvc.perform(get("/mandates/201/contract")).andReturn()

        assertNull(model(result)["outcomeText"])
        assertNull(model(result)["outcomeStyle"])
    }

    @Test
    fun `send - a conflict whose body can't be read is changed`() {
        val ex = HttpClientErrorException(HttpStatus.CONFLICT)
        ex.setBodyConvertFunction { throw IllegalStateException("unreadable") }
        doThrow(ex).whenever(mandateClient).requestApproval(any(), any())

        val result = mvc.perform(form("durationMonths" to "6", "visitFee" to "0", "commissionRate" to "8,33")).andReturn()

        assertEquals("changed", outcome(result))
    }

    @Test
    fun `send - not signed in`() {
        doReturn(null).whenever(currentAgent).get()

        assertEquals(
            "redirect:/login",
            mvc.perform(form("durationMonths" to "6", "visitFee" to "0", "commissionRate" to "8,33")).andReturn().modelAndView?.viewName,
        )
    }

    @Test
    fun `show - not signed in`() {
        doReturn(null).whenever(currentAgent).get()

        assertEquals("redirect:/login", mvc.perform(get("/mandates/201/contract")).andReturn().modelAndView?.viewName)
    }

    @Suppress("UNCHECKED_CAST")
    private fun errors(result: MvcResult) = model(result)["errors"] as Map<String, String>
}
