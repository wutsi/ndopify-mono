package com.wutsi.ndopify.npc.ui.confirmmandate

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateConfirmation
import com.wutsi.ndopify.mandate.dto.MandateConfirmationState
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.service.TenantFixtures.TENANT
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.web.core.service.TenantContext
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpSession
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import kotlin.test.assertEquals

class ConfirmMandateControllerTest {
    private val client = mock<NdMandateClient>()
    private val tenantContext = mock<TenantContext>()
    private lateinit var mvc: MockMvc
    private lateinit var session: MockHttpSession

    @BeforeEach
    fun setUp() {
        doReturn(TENANT).whenever(tenantContext).getTenant()
        mvc = MockMvcBuilders.standaloneSetup(ConfirmMandateController(client, tenantContext))
            .setViewResolvers(
                InternalResourceViewResolver().apply {
                    setPrefix("/templates/")
                    setSuffix(".html")
                },
            )
            .build()
        session = MockHttpSession()
    }

    @Test
    fun `no token renders invalid`() {
        val result = mvc.perform(get("/confirm-mandate")).andReturn()

        assertEquals(ConfirmMandateController.VIEW, result.modelAndView?.viewName)
        assertEquals(ConfirmMandateController.STATE_INVALID, model(result)["state"])
        verify(client, never()).confirmation(any())
        verify(client, never()).confirm(any())
    }

    @Test
    fun `AC2 - a lookup without navigation headers renders ready and does not consume the token`() {
        doReturn(ready()).whenever(client).confirmation("t")

        val result = mvc.perform(get("/confirm-mandate?token=t")).andReturn()

        assertEquals(ConfirmMandateController.STATE_READY, model(result)["state"])
        assertEquals("t", model(result)["token"])
        assertEquals("ra•••@gmail.com", (model(result)["confirmation"] as MandateConfirmation).maskedEmail)
        verify(client).confirmation("t")
        verify(client, never()).confirm(any())
    }

    @Test
    fun `AC2 - a non-navigate Sec-Fetch-Mode renders ready and does not consume the token`() {
        doReturn(ready()).whenever(client).confirmation("t")

        val result = mvc.perform(get("/confirm-mandate?token=t").header("Sec-Fetch-Mode", "cors")).andReturn()

        assertEquals(ConfirmMandateController.STATE_READY, model(result)["state"])
        verify(client).confirmation("t")
        verify(client, never()).confirm(any())
    }

    @Test
    fun `AC2 - prefetch and prerender hints keep the ready fallback`() {
        doReturn(ready()).whenever(client).confirmation("t")

        val prefetch = mvc.perform(
            get("/confirm-mandate?token=t")
                .header("Sec-Fetch-Mode", "navigate")
                .header("Purpose", "prefetch"),
        ).andReturn()
        val prerender = mvc.perform(
            get("/confirm-mandate?token=t")
                .header("Sec-Fetch-Mode", "navigate")
                .header("Sec-Purpose", "prefetch;prerender"),
        ).andReturn()

        assertEquals(ConfirmMandateController.STATE_READY, model(prefetch)["state"])
        assertEquals(ConfirmMandateController.STATE_READY, model(prerender)["state"])
        verify(client, times(2)).confirmation("t")
        verify(client, never()).confirm(any())
    }

    @Test
    fun `AC2 - a HEAD request never consumes the token`() {
        doReturn(ready()).whenever(client).confirmation("t")

        val result = mvc.perform(
            head("/confirm-mandate?token=t").header("Sec-Fetch-Mode", "navigate"),
        ).andReturn()

        assertEquals(ConfirmMandateController.STATE_READY, model(result)["state"])
        verify(client).confirmation("t")
        verify(client, never()).confirm(any())
    }

    @Test
    fun `AC1 - a navigation without Sec-Fetch-User confirms and redirects to the token-free success URL`() {
        val result = mvc.perform(
            get("/confirm-mandate?token=t").header("Sec-Fetch-Mode", "navigate"),
        ).andReturn()

        verify(client).confirm("t")
        verify(client, never()).confirmation(any())
        assertEquals(303, result.response.status)
        assertEquals("/confirm-mandate?done=1", result.response.getHeader("Location"))
    }

    @Test
    fun `AC1 - a navigation with Sec-Fetch-User still confirms and redirects`() {
        val result = mvc.perform(
            get("/confirm-mandate?token=t")
                .header("Sec-Fetch-Mode", "navigate")
                .header("Sec-Fetch-User", "?1"),
        ).andReturn()

        verify(client).confirm("t")
        verify(client, never()).confirmation(any())
        assertEquals(303, result.response.status)
        assertEquals("/confirm-mandate?done=1", result.response.getHeader("Location"))
    }

    @Test
    fun `the lookup states map to the page's states`() {
        doReturn(ready().copy(state = MandateConfirmationState.ALREADY_CONFIRMED)).whenever(client).confirmation("used")
        doReturn(ready().copy(state = MandateConfirmationState.EXPIRED)).whenever(client).confirmation("expired")

        val used = mvc.perform(get("/confirm-mandate?token=used")).andReturn()
        val expired = mvc.perform(get("/confirm-mandate?token=expired")).andReturn()

        assertEquals(ConfirmMandateController.STATE_ALREADY_CONFIRMED, model(used)["state"])
        assertEquals(ConfirmMandateController.STATE_EXPIRED, model(expired)["state"])
    }

    @Test
    fun `a 404 lookup renders invalid, any other failure unavailable`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(client).confirmation("unknown")
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(client).confirmation("down")

        val invalid = mvc.perform(get("/confirm-mandate?token=unknown")).andReturn()
        val unavailable = mvc.perform(get("/confirm-mandate?token=down")).andReturn()

        assertEquals(ConfirmMandateController.STATE_INVALID, model(invalid)["state"])
        assertEquals(ConfirmMandateController.STATE_UNAVAILABLE, model(unavailable)["state"])
    }

    @Test
    fun `AC2 - the POST confirms and redirects 303`() {
        val result = mvc.perform(post("/confirm-mandate").param("token", "t")).andReturn()

        verify(client).confirm("t")
        assertEquals(303, result.response.status)
        assertEquals("/confirm-mandate?done=1", result.response.getHeader("Location"))
    }

    @Test
    fun `a used or expired link on POST renders its state`() {
        doThrow(conflict(ErrorCode.MANDATE_ALREADY_CONFIRMED)).whenever(client).confirm("used")
        doThrow(conflict(ErrorCode.MANDATE_CONFIRMATION_EXPIRED)).whenever(client).confirm("expired")
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(client).confirm("unknown")
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(client).confirm("down")

        assertEquals(
            ConfirmMandateController.STATE_ALREADY_CONFIRMED,
            model(mvc.perform(post("/confirm-mandate").param("token", "used")).andReturn())["state"],
        )
        assertEquals(
            ConfirmMandateController.STATE_EXPIRED,
            model(mvc.perform(post("/confirm-mandate").param("token", "expired")).andReturn())["state"],
        )
        assertEquals(
            ConfirmMandateController.STATE_INVALID,
            model(mvc.perform(post("/confirm-mandate").param("token", "unknown")).andReturn())["state"],
        )
        assertEquals(
            ConfirmMandateController.STATE_UNAVAILABLE,
            model(mvc.perform(post("/confirm-mandate").param("token", "down")).andReturn())["state"],
        )
    }

    @Test
    fun `done renders success without any call`() {
        val result = mvc.perform(get("/confirm-mandate?done=1")).andReturn()

        assertEquals(ConfirmMandateController.STATE_SUCCESS, model(result)["state"])
        verify(client, never()).confirmation(any())
        verify(client, never()).confirm(any())
    }

    private fun ready() = MandateConfirmation(
        mandateId = 42,
        state = MandateConfirmationState.READY,
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
        cityName = "Douala",
        neighborhoodName = "Bonapriso",
        price = Money(250_000, "XAF", PeriodicityType.MONTHLY),
        maskedEmail = "ra•••@gmail.com",
        ttlHours = 72,
    )

    private fun conflict(code: String): HttpClientErrorException {
        val ex = HttpClientErrorException(HttpStatus.CONFLICT)
        ex.setBodyConvertFunction { ErrorResponse(Error(code = code)) }
        return ex
    }

    @Suppress("UNCHECKED_CAST")
    private fun model(result: MvcResult): Map<String, Any?> = result.modelAndView!!.model
}
