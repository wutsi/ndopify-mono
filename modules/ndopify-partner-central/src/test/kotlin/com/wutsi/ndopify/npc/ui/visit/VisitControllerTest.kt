package com.wutsi.ndopify.npc.ui.visit

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.client.ndopify.NdCustomerClient
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdVisitClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.layout.SignedInAdvice
import com.wutsi.ndopify.npc.ui.layout.SignedInAdviceTest
import com.wutsi.ndopify.npc.ui.listing.ListingCards
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.CUSTOMER
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.LISTING
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.checkedIn
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.confirmed
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.requested
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.window
import com.wutsi.ndopify.visit.dto.CancelVisitRequest
import com.wutsi.ndopify.visit.dto.CheckInVisitRequest
import com.wutsi.ndopify.visit.dto.CheckOutVisitRequest
import com.wutsi.ndopify.visit.dto.NoShowVisitRequest
import com.wutsi.ndopify.visit.dto.ScheduleVisitRequest
import com.wutsi.ndopify.visit.dto.VisitNoShowReason
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.web.core.service.TenantContext
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpSession
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import java.time.Clock
import java.time.Instant
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VisitControllerTest {
    private val currentAgent = mock<CurrentAgent>()
    private val visitClient = mock<NdVisitClient>()
    private val listingClient = mock<NdListingClient>()
    private val customerClient = mock<NdCustomerClient>()
    private val agentClient = mock<NdAgentClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private val clock = mock<Clock>()
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        ProfileFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        doReturn(requested()).whenever(visitClient).get(7001)
        doReturn(LISTING).whenever(listingClient).get(3012)
        doReturn(CUSTOMER).whenever(customerClient).get(300)
        doReturn(VisitFixtures.IMAGES).whenever(listingClient).images(3012)

        mvc = MockMvcBuilders
            .standaloneSetup(
                VisitController(
                    currentAgent,
                    visitClient,
                    listingClient,
                    customerClient,
                    agentClient,
                    locationClient,
                    tenantContext,
                    clock,
                ),
            )
            .setControllerAdvice(SignedInAdvice())
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .build()
    }

    @AfterEach
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    private fun model(result: MvcResult) = result.modelAndView!!.model

    private fun outcome(result: MvcResult) = result.flashMap[VisitController.OUTCOME]

    private fun error(status: HttpStatus, code: String): HttpClientErrorException {
        val ex = HttpClientErrorException(status)
        ex.setBodyConvertFunction { ErrorResponse(Error(code = code)) }
        return ex
    }

    @Test
    fun page() {
        val result = mvc.perform(get("/visits/7001")).andReturn()

        assertEquals("visit", result.modelAndView?.viewName)
        val page = model(result)["page"] as VisitPage
        assertEquals(7001L, page.id)
        assertEquals("Sandrine Eboa", page.customerName)
        assertEquals("Appartement, Bonapriso", page.listing.title)
        assertEquals("240K\u00A0FCFA", page.listing.amount)
        verify(listingClient).get(3012)
        verify(listingClient).images(3012)
        verify(customerClient).get(300)
    }

    @Test
    fun `a co-brokerage visit loads the listing agent`() {
        doReturn(LISTING.copy(agentId = 30)).whenever(listingClient).get(3012)
        doReturn(VisitFixtures.OTHER_AGENT).whenever(agentClient).get(30L)

        val result = mvc.perform(get("/visits/7001")).andReturn()

        val page = model(result)["page"] as VisitPage
        assertEquals("Clarisse Mbarga", page.agent?.name)
        assertEquals("CM", page.agent?.initials)
        verify(agentClient).get(30)
    }

    @Test
    fun `an own-inventory visit does not load another agent`() {
        val result = mvc.perform(get("/visits/7001")).andReturn()

        assertNull((model(result)["page"] as VisitPage).agent)
        verify(agentClient, never()).get(any())
    }

    @Test
    fun `an unreadable listing agent leaves the page without the card`() {
        doReturn(LISTING.copy(agentId = 30)).whenever(listingClient).get(3012)
        doThrow(ResourceAccessException("down")).whenever(agentClient).get(30L)

        val result = mvc.perform(get("/visits/7001")).andReturn()

        assertEquals("visit", result.modelAndView?.viewName)
        assertNull((model(result)["page"] as VisitPage).agent)
    }

    @Test
    fun `another agent`() {
        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(visitClient).get(7001)

        val result = mvc.perform(get("/visits/7001")).andReturn()

        assertEquals(VisitController.LOCKED_NOT_YOURS, model(result)["locked"])
        assertNull(model(result)["page"])
        verify(listingClient, never()).get(any())
        verify(customerClient, never()).get(any())
    }

    @Test
    fun `visit of another agent`() {
        doReturn(requested().copy(agentId = 99)).whenever(visitClient).get(7001)

        val result = mvc.perform(get("/visits/7001")).andReturn()

        assertEquals(VisitController.LOCKED_NOT_YOURS, model(result)["locked"])
        assertNull(model(result)["page"])
    }

    @Test
    fun `listing gone`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(listingClient).get(3012)

        val result = mvc.perform(get("/visits/7001")).andReturn()

        val page = model(result)["page"] as VisitPage
        assertEquals(ListingCards.unavailable(3012, "/listings/3012?match=9001"), page.listing)
        assertNull(page.address)
        assertNull(page.mapUrl)
        verify(listingClient, never()).images(any())
        verify(customerClient).get(300)
    }

    @Test
    fun `AC12 - unreadable listing images leave the placeholder and the page renders`() {
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(listingClient).images(3012)

        val result = mvc.perform(get("/visits/7001")).andReturn()

        assertEquals("visit", result.modelAndView?.viewName)
        val page = model(result)["page"] as VisitPage
        assertEquals("Photo indisponible", page.listing.photoPlaceholder)
        assertNull(page.listing.photo)
    }

    @Test
    fun `customer gone`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(customerClient).get(300)

        val result = mvc.perform(get("/visits/7001")).andReturn()

        val page = model(result)["page"] as VisitPage
        assertNull(page.phone)
        assertEquals("Client", page.customerName)
    }

    @Test
    fun `server unavailable`() {
        doThrow(ResourceAccessException("timeout")).whenever(visitClient).get(7001)

        val result = mvc.perform(get("/visits/7001")).andReturn()

        assertEquals(VisitController.LOCKED_UNAVAILABLE, model(result)["locked"])
    }

    @Test
    fun `malformed id`() {
        val result = mvc.perform(get("/visits/abc")).andReturn()

        assertEquals(VisitController.LOCKED_UNAVAILABLE, model(result)["locked"])
        verify(visitClient, never()).get(any())
    }

    @Test
    fun `code locked flash`() {
        val result = mvc.perform(get("/visits/7001").flashAttr(VisitController.OUTCOME, VisitController.CODE_LOCKED)).andReturn()

        assertEquals(true, model(result)[VisitController.CHECK_IN_LOCKED])
        assertEquals("warning", model(result)[VisitController.FLASH_STYLE])
    }

    @Test
    fun `AC1 - confirming a visit from the visit page redirects to its mandate page`() {
        val result = mvc.perform(
            post("/visits/7001/schedule")
                .param("date", "2026-11-07").param("time", "10:30").param("type", "ON_SITE"),
        ).andReturn()

        assertEquals("/mandates/204", result.response.redirectedUrl)
        assertEquals("confirmed", result.flashMap["visitOutcome"])
        assertNull(result.flashMap[VisitController.OUTCOME_TEXT])
    }

    @Test
    fun `AC3 - confirming a visit sends the same schedule request once`() {
        val result = mvc.perform(
            post("/visits/7001/schedule")
                .param("date", "2026-11-07").param("time", "10:30").param("type", "ON_SITE"),
        ).andReturn()

        verify(visitClient, times(1)).schedule(
            7001,
            ScheduleVisitRequest(Date.from(Instant.parse("2026-11-07T09:30:00Z")), VisitType.ON_SITE),
        )
        verify(visitClient, times(1)).get(7001)
        assertEquals("/mandates/204", result.response.redirectedUrl)
    }

    @Test
    fun `AC5 - schedule from the home queue comes back to the queue`() {
        val result = mvc.perform(
            post("/visits/7001/schedule")
                .param("date", "2026-11-07").param("time", "10:30").param("type", "ON_SITE")
                .param("from", "home"),
        ).andReturn()

        assertEquals("/#visits-title", result.response.redirectedUrl)
        assertEquals("confirmed", result.flashMap["visitOutcome"])
        assertEquals(
            "Sandrine Eboa, sam. 7 novembre 2026 à 10:30. Date, adresse et code envoyés au client.",
            result.flashMap[VisitController.OUTCOME_TEXT],
        )
        assertEquals("/visits/7001?back=/%23visits-title", result.flashMap[VisitController.OUTCOME_VISIT_URL])
    }

    @Test
    fun `AC5 AC8 - a failure from the home queue flashes the visit page link`() {
        doThrow(error(HttpStatus.CONFLICT, "VISIT_WHATSAPP_MISSING"))
            .whenever(visitClient).schedule(eq(7001), any())

        val result = mvc.perform(
            post("/visits/7001/schedule")
                .param("date", "2026-11-07").param("time", "10:30").param("type", "VIDEO")
                .param("from", "home"),
        ).andReturn()

        assertEquals("/#visits-title", result.response.redirectedUrl)
        assertEquals(VisitController.WHATSAPP_MISSING, outcome(result))
        assertEquals("/visits/7001?back=/%23visits-title", result.flashMap[VisitController.OUTCOME_VISIT_URL])
    }

    @Test
    fun `AC4 - schedule - stale slot`() {
        val result = mvc.perform(
            post("/visits/7001/schedule").param("date", "x").param("time", "10:30").param("type", "ON_SITE"),
        ).andReturn()

        assertEquals("/visits/7001", result.response.redirectedUrl)
        assertEquals(VisitController.INVALID_SLOT, outcome(result))
        assertNull(result.flashMap[VisitController.OUTCOME_TEXT])
        verify(visitClient, never()).schedule(any(), any())
    }

    @Test
    fun `AC4 - schedule - status moved`() {
        doReturn(confirmed()).whenever(visitClient).get(7001)

        val result = mvc.perform(
            post("/visits/7001/schedule").param("date", "2026-11-07").param("time", "10:30").param("type", "ON_SITE"),
        ).andReturn()

        assertEquals("/visits/7001", result.response.redirectedUrl)
        assertEquals(VisitController.CHANGED, outcome(result))
        assertNull(result.flashMap[VisitController.OUTCOME_TEXT])
        verify(visitClient, never()).schedule(any(), any())
    }

    @Test
    fun `AC4 - schedule - server slot`() {
        doThrow(error(HttpStatus.CONFLICT, "VISIT_INVALID_SLOT")).whenever(visitClient).schedule(eq(7001), any())

        val result = mvc.perform(
            post("/visits/7001/schedule").param("date", "2026-11-07").param("time", "10:30").param("type", "ON_SITE"),
        ).andReturn()

        assertEquals("/visits/7001", result.response.redirectedUrl)
        assertEquals(VisitController.INVALID_SLOT, outcome(result))
        assertNull(result.flashMap[VisitController.OUTCOME_TEXT])
    }

    @Test
    fun `schedule - unreadable customer still confirms with le client`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(customerClient).get(300)

        val result = mvc.perform(
            post("/visits/7001/schedule")
                .param("date", "2026-11-07").param("time", "10:30").param("type", "ON_SITE")
                .param("from", "home"),
        ).andReturn()

        assertEquals(VisitController.CONFIRMED, outcome(result))
        assertEquals(
            "Le client, sam. 7 novembre 2026 à 10:30. Date, adresse et code envoyés au client.",
            result.flashMap[VisitController.OUTCOME_TEXT],
        )
    }

    @Test
    fun `AC4 - schedule - video without whatsapp`() {
        doThrow(error(HttpStatus.CONFLICT, "VISIT_WHATSAPP_MISSING")).whenever(visitClient).schedule(eq(7001), any())

        val result = mvc.perform(
            post("/visits/7001/schedule").param("date", "2026-11-07").param("time", "10:30").param("type", "VIDEO"),
        ).andReturn()

        assertEquals("/visits/7001", result.response.redirectedUrl)
        assertEquals(VisitController.WHATSAPP_MISSING, outcome(result))
    }

    @Test
    fun `AC4 - schedule - server error`() {
        doThrow(HttpServerErrorException(HttpStatus.BAD_GATEWAY)).whenever(visitClient).schedule(eq(7001), any())

        val result = mvc.perform(
            post("/visits/7001/schedule").param("date", "2026-11-07").param("time", "10:30").param("type", "ON_SITE"),
        ).andReturn()

        assertEquals("/visits/7001", result.response.redirectedUrl)
        assertEquals(VisitController.FAILED, outcome(result))
    }

    @Test
    fun `cancel - requested`() {
        val result = mvc.perform(post("/visits/7001/cancel").param("reason", "  Empêchement  ")).andReturn()

        verify(visitClient).cancel(7001, CancelVisitRequest("Empêchement"))
        assertEquals(VisitController.REFUSED, outcome(result))
    }

    @Test
    fun `cancel - confirmed`() {
        doReturn(confirmed()).whenever(visitClient).get(7001)

        val result = mvc.perform(post("/visits/7001/cancel")).andReturn()

        assertEquals(VisitController.CANCELLED, outcome(result))
    }

    @Test
    fun `cancel - blank reason`() {
        val result = mvc.perform(post("/visits/7001/cancel").param("reason", "  ")).andReturn()

        verify(visitClient).cancel(7001, CancelVisitRequest(null))
        assertEquals(VisitController.REFUSED, outcome(result))
    }

    @Test
    fun `cancel - checked in`() {
        doReturn(checkedIn()).whenever(visitClient).get(7001)

        val result = mvc.perform(post("/visits/7001/cancel")).andReturn()

        assertEquals(VisitController.CHANGED, outcome(result))
        verify(visitClient, never()).cancel(any(), any())
    }

    @Test
    fun `cancel - conflict`() {
        doThrow(HttpClientErrorException(HttpStatus.CONFLICT)).whenever(visitClient).cancel(eq(7001), any())

        val result = mvc.perform(post("/visits/7001/cancel")).andReturn()

        assertEquals(VisitController.CHANGED, outcome(result))
    }

    @Test
    fun `check in`() {
        doReturn(window()).whenever(visitClient).get(7001)

        val result = mvc.perform(
            post("/visits/7001/check-in")
                .param("code", "4827")
                .param("latitude", "4.0247")
                .param("longitude", "9.6943")
                .param("accuracyMeters", "12"),
        ).andReturn()

        verify(visitClient).checkIn(7001, CheckInVisitRequest("4827", 4.0247, 9.6943, 12.0))
        assertEquals(VisitController.CHECKED_IN, outcome(result))
    }

    @Test
    fun `check in - without position`() {
        doReturn(window()).whenever(visitClient).get(7001)

        val result = mvc.perform(post("/visits/7001/check-in").param("code", "4827")).andReturn()

        verify(visitClient).checkIn(7001, CheckInVisitRequest("4827", null, null, null))
        assertEquals(VisitController.CHECKED_IN, outcome(result))
    }

    @Test
    fun `check in - short code`() {
        doReturn(window()).whenever(visitClient).get(7001)

        val result = mvc.perform(post("/visits/7001/check-in").param("code", "12")).andReturn()

        assertEquals(VisitController.CODE_MISSING, outcome(result))
        verify(visitClient, never()).checkIn(any(), any())
    }

    @Test
    fun `check in - invalid`() {
        doReturn(window()).whenever(visitClient).get(7001)
        doThrow(error(HttpStatus.CONFLICT, "VISIT_CODE_INVALID")).whenever(visitClient).checkIn(eq(7001), any())

        val result = mvc.perform(post("/visits/7001/check-in").param("code", "4827")).andReturn()

        assertEquals(VisitController.CODE_INVALID, outcome(result))
    }

    @Test
    fun `check in - locked`() {
        doReturn(window()).whenever(visitClient).get(7001)
        doThrow(error(HttpStatus.CONFLICT, "VISIT_CODE_LOCKED")).whenever(visitClient).checkIn(eq(7001), any())

        val result = mvc.perform(post("/visits/7001/check-in").param("code", "4827")).andReturn()

        assertEquals(VisitController.CODE_LOCKED, outcome(result))
        assertEquals(true, result.request.getSession().getAttribute("npc.visit.code-locked.7001"))
    }

    @Test
    fun `check in - locked again`() {
        doReturn(window()).whenever(visitClient).get(7001)
        doThrow(error(HttpStatus.CONFLICT, "VISIT_CODE_LOCKED")).whenever(visitClient).checkIn(eq(7001), any())
        val session = MockHttpSession()

        mvc.perform(post("/visits/7001/check-in").param("code", "4827").session(session)).andReturn()
        val result = mvc.perform(post("/visits/7001/check-in").param("code", "4827").session(session)).andReturn()

        assertEquals(VisitController.CODE_LOCKED, outcome(result))
        verify(visitClient, times(1)).checkIn(eq(7001), any())
    }

    @Test
    fun `check in - locked survives a reload`() {
        doReturn(window()).whenever(visitClient).get(7001)
        doThrow(error(HttpStatus.CONFLICT, "VISIT_CODE_LOCKED")).whenever(visitClient).checkIn(eq(7001), any())
        val session = MockHttpSession()

        mvc.perform(post("/visits/7001/check-in").param("code", "4827").session(session)).andReturn()
        val result = mvc.perform(get("/visits/7001").session(session)).andReturn()

        assertEquals(true, model(result)[VisitController.CHECK_IN_LOCKED])
    }

    @Test
    fun `check in - outside the window`() {
        doReturn(window()).whenever(visitClient).get(7001)
        doThrow(error(HttpStatus.CONFLICT, "VISIT_OUTSIDE_WINDOW")).whenever(visitClient).checkIn(eq(7001), any())

        val result = mvc.perform(post("/visits/7001/check-in").param("code", "4827")).andReturn()

        assertEquals(VisitController.CHANGED, outcome(result))
    }

    @Test
    fun `no show`() {
        doReturn(window()).whenever(visitClient).get(7001)

        val result = mvc.perform(post("/visits/7001/no-show").param("reason", "CUSTOMER_ABSENT")).andReturn()

        verify(visitClient).noShow(7001, NoShowVisitRequest(VisitNoShowReason.CUSTOMER_ABSENT, null, null, null))
        assertEquals(VisitController.NO_SHOW, outcome(result))
    }

    @Test
    fun `no show - no reason`() {
        doReturn(window()).whenever(visitClient).get(7001)

        val result = mvc.perform(post("/visits/7001/no-show")).andReturn()

        assertEquals(VisitController.REASON_MISSING, outcome(result))
        verify(visitClient, never()).noShow(any(), any())
    }

    @Test
    fun `no show - too early`() {
        doReturn(window().copy(scheduledAt = Date(VisitFixtures.NOW - 5 * 60_000))).whenever(visitClient).get(7001)

        val result = mvc.perform(post("/visits/7001/no-show").param("reason", "CUSTOMER_ABSENT")).andReturn()

        assertEquals(VisitController.CHANGED, outcome(result))
        verify(visitClient, never()).noShow(any(), any())
    }

    @Test
    fun `check out`() {
        doReturn(checkedIn().copy(checkedInAt = Date(VisitFixtures.NOW - 20 * 60_000))).whenever(visitClient).get(7001)

        val result = mvc.perform(post("/visits/7001/check-out").param("comment", "  Client intéressé.  ")).andReturn()

        verify(visitClient).checkOut(7001, CheckOutVisitRequest("Client intéressé.", null, null, null))
        assertEquals(VisitController.COMPLETED, outcome(result))
    }

    @Test
    fun `check out - blank`() {
        doReturn(checkedIn()).whenever(visitClient).get(7001)

        val result = mvc.perform(post("/visits/7001/check-out").param("comment", "  ")).andReturn()

        assertEquals(VisitController.COMMENT_MISSING, outcome(result))
        verify(visitClient, never()).checkOut(any(), any())
    }

    @Test
    fun `check out - too long`() {
        doReturn(checkedIn()).whenever(visitClient).get(7001)

        val result = mvc.perform(post("/visits/7001/check-out").param("comment", "a".repeat(2001))).andReturn()

        assertEquals(VisitController.COMMENT_TOO_LONG, outcome(result))
        verify(visitClient, never()).checkOut(any(), any())
    }

    @Test
    fun `check out - too early`() {
        doReturn(checkedIn().copy(checkedInAt = Date(VisitFixtures.NOW - 5 * 60_000))).whenever(visitClient).get(7001)

        val result = mvc.perform(post("/visits/7001/check-out").param("comment", "Client intéressé.")).andReturn()

        assertEquals(VisitController.TOO_EARLY, outcome(result))
        verify(visitClient, never()).checkOut(any(), any())
    }

    @Test
    fun `check out - not checked in`() {
        doReturn(confirmed()).whenever(visitClient).get(7001)

        val result = mvc.perform(post("/visits/7001/check-out").param("comment", "Client intéressé.")).andReturn()

        assertEquals(VisitController.CHANGED, outcome(result))
        verify(visitClient, never()).checkOut(any(), any())
    }

    @Test
    fun `unknown visit`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(visitClient).get(7001)

        val result = mvc.perform(post("/visits/7001/cancel")).andReturn()

        assertEquals(VisitController.CHANGED, outcome(result))
    }

    @Test
    fun `another agent's visit`() {
        doReturn(requested().copy(agentId = 99)).whenever(visitClient).get(7001)

        val result = mvc.perform(post("/visits/7001/cancel")).andReturn()

        assertEquals(VisitController.CHANGED, outcome(result))
        verify(visitClient, never()).cancel(any(), any())
    }

    @Test
    fun `malformed id action`() {
        val result = mvc.perform(post("/visits/abc/cancel")).andReturn()

        assertEquals("/", result.response.redirectedUrl)
        verify(visitClient, never()).cancel(any(), any())
    }

    @Test
    fun `close refuse`() {
        val result = mvc.perform(get("/visits/7001").param("close", "refuse")).andReturn()

        assertEquals(VisitController.CLOSE_REFUSE, model(result)[VisitController.CLOSE])
    }

    @Test
    fun `close ignored on the wrong panel`() {
        val result = mvc.perform(get("/visits/7001").param("close", "cancel")).andReturn()

        assertNull(model(result)[VisitController.CLOSE])
    }

    @Test
    fun `close cancel on a window`() {
        doReturn(window()).whenever(visitClient).get(7001)

        val result = mvc.perform(get("/visits/7001").param("close", "cancel")).andReturn()

        assertEquals(VisitController.CLOSE_CANCEL, model(result)[VisitController.CLOSE])
    }

    @Test
    fun `close cancel on a confirmed visit`() {
        doReturn(confirmed()).whenever(visitClient).get(7001)

        val result = mvc.perform(get("/visits/7001").param("close", "cancel")).andReturn()

        assertEquals(VisitController.CLOSE_CANCEL, model(result)[VisitController.CLOSE])
    }

    @Test
    fun `close problem before the no-show is ignored`() {
        doReturn(window().copy(scheduledAt = VisitFixtures.date("2026-11-05T09:50:00Z")))
            .whenever(visitClient).get(7001)

        val result = mvc.perform(get("/visits/7001").param("close", "problem")).andReturn()

        assertNull(model(result)[VisitController.CLOSE])
    }

    @Test
    fun `close no show`() {
        doReturn(window()).whenever(visitClient).get(7001)

        val result = mvc.perform(get("/visits/7001").param("close", "no-show")).andReturn()

        assertEquals(VisitController.CLOSE_NO_SHOW, model(result)[VisitController.CLOSE])
    }

    @Test
    fun `close no show before the time is ignored`() {
        doReturn(window().copy(scheduledAt = VisitFixtures.date("2026-11-05T09:50:00Z")))
            .whenever(visitClient).get(7001)

        val result = mvc.perform(get("/visits/7001").param("close", "no-show")).andReturn()

        assertNull(model(result)[VisitController.CLOSE])
    }

    @Test
    fun `close problem on a window`() {
        doReturn(window()).whenever(visitClient).get(7001)

        val result = mvc.perform(get("/visits/7001").param("close", "problem")).andReturn()

        assertEquals(VisitController.CLOSE_PROBLEM, model(result)[VisitController.CLOSE])
    }

    @Test
    fun `close problem is ignored outside a window`() {
        val result = mvc.perform(get("/visits/7001").param("close", "problem")).andReturn()

        assertNull(model(result)[VisitController.CLOSE])
    }

    @Test
    fun `unknown close is ignored`() {
        val result = mvc.perform(get("/visits/7001").param("close", "hack")).andReturn()

        assertNull(model(result)[VisitController.CLOSE])
    }

    @Test
    fun `AC6 - the other visit actions still come back to the visit page`() {
        var result = mvc.perform(post("/visits/7001/cancel")).andReturn()
        assertEquals("/visits/7001", result.response.redirectedUrl)
        assertEquals(VisitController.REFUSED, outcome(result))

        doReturn(confirmed()).whenever(visitClient).get(7001)
        result = mvc.perform(post("/visits/7001/cancel")).andReturn()
        assertEquals("/visits/7001", result.response.redirectedUrl)
        assertEquals(VisitController.CANCELLED, outcome(result))

        doReturn(window()).whenever(visitClient).get(7001)
        result = mvc.perform(post("/visits/7001/check-in").param("code", "4827")).andReturn()
        assertEquals("/visits/7001", result.response.redirectedUrl)
        assertEquals(VisitController.CHECKED_IN, outcome(result))

        result = mvc.perform(post("/visits/7001/no-show").param("reason", "CUSTOMER_ABSENT")).andReturn()
        assertEquals("/visits/7001", result.response.redirectedUrl)
        assertEquals(VisitController.NO_SHOW, outcome(result))

        doReturn(checkedIn().copy(checkedInAt = Date(VisitFixtures.NOW - 20 * 60_000)))
            .whenever(visitClient).get(7001)
        result = mvc.perform(post("/visits/7001/check-out").param("comment", "Client intéressé.")).andReturn()
        assertEquals("/visits/7001", result.response.redirectedUrl)
        assertEquals(VisitController.COMPLETED, outcome(result))
    }

    @Test
    fun `AC1 - the visit page opened from a mandate returns to that mandate`() {
        val result = mvc.perform(get("/visits/7001").param("back", "/mandates/204#matches-title")).andReturn()

        assertEquals("/mandates/204#matches-title", model(result)["back"])
        assertEquals("← Mandat", model(result)["backLabel"])
    }

    @Test
    fun `AC1 - the visit page opened from the home returns to the home visits section`() {
        val home = mvc.perform(get("/visits/7001").param("back", "/#visits-title")).andReturn()
        assertEquals("/#visits-title", model(home)["back"])
        assertEquals("← Accueil", model(home)["backLabel"])

        val absent = mvc.perform(get("/visits/7001")).andReturn()
        assertEquals("/#visits-title", model(absent)["back"])
        assertEquals("← Accueil", model(absent)["backLabel"])
    }

    @Test
    fun `AC7 - an invalid visit origin falls back to the home visits section`() {
        listOf(
            "https://evil.example/x",
            "javascript:alert(1)",
            "//evil",
            "/listings/501",
            "/mandates/abc",
        ).forEach { back ->
            val result = mvc.perform(get("/visits/7001").param("back", back)).andReturn()

            assertEquals("/#visits-title", model(result)["back"], back)
            assertEquals("← Accueil", model(result)["backLabel"], back)
        }
    }

    @Test
    fun `AC4 - the visit actions keep the origin they were opened from`() {
        val back = "/mandates/204#matches-title"
        val expected = "/visits/7001?back=/mandates/204%23matches-title"

        var result = mvc.perform(post("/visits/7001/cancel").param("back", back)).andReturn()
        assertEquals(expected, result.response.redirectedUrl)
        assertEquals(VisitController.REFUSED, outcome(result))

        doReturn(confirmed()).whenever(visitClient).get(7001)
        result = mvc.perform(post("/visits/7001/cancel").param("back", back)).andReturn()
        assertEquals(expected, result.response.redirectedUrl)
        assertEquals(VisitController.CANCELLED, outcome(result))

        doReturn(window()).whenever(visitClient).get(7001)
        result = mvc.perform(post("/visits/7001/check-in").param("code", "4827").param("back", back)).andReturn()
        assertEquals(expected, result.response.redirectedUrl)
        assertEquals(VisitController.CHECKED_IN, outcome(result))

        result = mvc.perform(
            post("/visits/7001/no-show").param("reason", "CUSTOMER_ABSENT").param("back", back),
        ).andReturn()
        assertEquals(expected, result.response.redirectedUrl)
        assertEquals(VisitController.NO_SHOW, outcome(result))

        doReturn(checkedIn().copy(checkedInAt = Date(VisitFixtures.NOW - 20 * 60_000))).whenever(visitClient).get(7001)
        result = mvc.perform(
            post("/visits/7001/check-out").param("comment", "Client intéressé.").param("back", back),
        ).andReturn()
        assertEquals(expected, result.response.redirectedUrl)
        assertEquals(VisitController.COMPLETED, outcome(result))
    }

    @Test
    fun `AC4 - a wrong or locked check-in keeps the origin`() {
        val back = "/mandates/204#matches-title"
        val expected = "/visits/7001?back=/mandates/204%23matches-title"
        doReturn(window()).whenever(visitClient).get(7001)

        doThrow(error(HttpStatus.CONFLICT, "VISIT_CODE_INVALID")).whenever(visitClient).checkIn(eq(7001), any())
        var result = mvc.perform(post("/visits/7001/check-in").param("code", "0000").param("back", back)).andReturn()
        assertEquals(expected, result.response.redirectedUrl)
        assertEquals(VisitController.CODE_INVALID, outcome(result))

        doThrow(error(HttpStatus.CONFLICT, "VISIT_CODE_LOCKED")).whenever(visitClient).checkIn(eq(7001), any())
        result = mvc.perform(post("/visits/7001/check-in").param("code", "4827").param("back", back)).andReturn()
        assertEquals(expected, result.response.redirectedUrl)
        assertEquals(VisitController.CODE_LOCKED, outcome(result))

        val session = MockHttpSession()
        session.setAttribute(VisitController.SESSION_CODE_LOCKED + 7001L, true)
        result = mvc.perform(
            post("/visits/7001/check-in").param("code", "4827").param("back", back).session(session),
        ).andReturn()
        assertEquals(expected, result.response.redirectedUrl)
        assertEquals(VisitController.CODE_LOCKED, outcome(result))
    }

    @Test
    fun `AC4 - the visit page keeps the origin on its close confirmation`() {
        val result = mvc.perform(
            get("/visits/7001").param("close", "refuse").param("back", "/mandates/204#matches-title"),
        ).andReturn()

        assertEquals(VisitController.CLOSE_REFUSE, model(result)[VisitController.CLOSE])
        assertEquals("/mandates/204#matches-title", model(result)["back"])
        assertEquals("← Mandat", model(result)["backLabel"])
    }

    @Test
    fun `AC4 - a failed schedule from the visit page keeps the origin`() {
        val result = mvc.perform(
            post("/visits/7001/schedule")
                .param("date", "x").param("time", "10:30").param("type", "ON_SITE")
                .param("back", "/mandates/204#matches-title"),
        ).andReturn()

        assertEquals("/visits/7001?back=/mandates/204%23matches-title", result.response.redirectedUrl)
        assertEquals(VisitController.INVALID_SLOT, outcome(result))
        verify(visitClient, never()).schedule(any(), any())
    }

    @Test
    fun `AC4 - the successful confirmation from the visit page still lands on the mandate without a back`() {
        val result = mvc.perform(
            post("/visits/7001/schedule")
                .param("date", "2026-11-07").param("time", "10:30").param("type", "ON_SITE")
                .param("back", "/mandates/204#matches-title"),
        ).andReturn()

        assertEquals("/mandates/204", result.response.redirectedUrl)
        assertEquals("confirmed", result.flashMap["visitOutcome"])
    }

    @Test
    fun `AC5 - a confirmation from a match card returns to the mandate it was made on`() {
        listOf("/mandates/204#matches-title", "/mandates/203#proposals-title").forEach { back ->
            val result = mvc.perform(
                post("/visits/7001/schedule")
                    .param("date", "2026-11-07").param("time", "10:30").param("type", "ON_SITE")
                    .param("from", "mandate").param("back", back),
            ).andReturn()

            assertEquals(back, result.response.redirectedUrl)
            assertEquals(VisitController.CONFIRMED, result.flashMap[VisitController.OUTCOME])
            assertEquals(
                "Sandrine Eboa, sam. 7 novembre 2026 à 10:30. Date, adresse et code envoyés au client.",
                result.flashMap[VisitController.OUTCOME_TEXT],
            )
            assertEquals(
                "/visits/7001?back=${back.replace("#", "%23")}",
                result.flashMap[VisitController.OUTCOME_VISIT_URL],
            )
        }
    }

    @Test
    fun `AC1 AC2 - the chosen slot and the requested type are sent once`() {
        val result = mvc.perform(
            post("/visits/7001/schedule")
                .param("date", "2026-11-09").param("time", "14:00").param("type", "VIDEO")
                .param("from", "mandate").param("back", "/mandates/204#matches-title"),
        ).andReturn()

        verify(visitClient, times(1)).schedule(
            7001,
            ScheduleVisitRequest(Date.from(Instant.parse("2026-11-09T13:00:00Z")), VisitType.VIDEO),
        )
        verify(visitClient, times(1)).get(7001)
        assertEquals("/mandates/204#matches-title", result.response.redirectedUrl)
    }

    @Test
    fun `AC6 AC8 - a failure from a match card returns to the same mandate with its reason and the visit's link`() {
        val back = "/mandates/203#proposals-title"
        val visitUrl = "/visits/7001?back=/mandates/203%23proposals-title"
        fun form(date: String, type: String = "ON_SITE") = post("/visits/7001/schedule")
            .param("date", date).param("time", "10:30").param("type", type)
            .param("from", "mandate").param("back", back)

        var result = mvc.perform(form(date = "")).andReturn()
        assertEquals(back, result.response.redirectedUrl)
        assertEquals(VisitController.INVALID_SLOT, outcome(result))
        assertNull(result.flashMap[VisitController.OUTCOME_TEXT])
        assertEquals(visitUrl, result.flashMap[VisitController.OUTCOME_VISIT_URL])
        verify(visitClient, never()).schedule(any(), any())

        doThrow(error(HttpStatus.BAD_REQUEST, "VISIT_INVALID_SLOT")).whenever(visitClient).schedule(eq(7001), any())
        result = mvc.perform(form(date = "2026-11-07")).andReturn()
        assertEquals(back, result.response.redirectedUrl)
        assertEquals(VisitController.INVALID_SLOT, outcome(result))
        assertNull(result.flashMap[VisitController.OUTCOME_TEXT])
        assertEquals(visitUrl, result.flashMap[VisitController.OUTCOME_VISIT_URL])

        doThrow(error(HttpStatus.CONFLICT, "VISIT_WHATSAPP_MISSING")).whenever(visitClient).schedule(eq(7001), any())
        result = mvc.perform(form(date = "2026-11-07", type = "VIDEO")).andReturn()
        assertEquals(back, result.response.redirectedUrl)
        assertEquals(VisitController.WHATSAPP_MISSING, outcome(result))
        assertNull(result.flashMap[VisitController.OUTCOME_TEXT])
        assertEquals(visitUrl, result.flashMap[VisitController.OUTCOME_VISIT_URL])

        doThrow(HttpServerErrorException(HttpStatus.BAD_GATEWAY)).whenever(visitClient).schedule(eq(7001), any())
        result = mvc.perform(form(date = "2026-11-07")).andReturn()
        assertEquals(back, result.response.redirectedUrl)
        assertEquals(VisitController.FAILED, outcome(result))
        assertNull(result.flashMap[VisitController.OUTCOME_TEXT])
        assertEquals(visitUrl, result.flashMap[VisitController.OUTCOME_VISIT_URL])

        doReturn(confirmed()).whenever(visitClient).get(7001)
        result = mvc.perform(form(date = "2026-11-07")).andReturn()
        assertEquals(back, result.response.redirectedUrl)
        assertEquals(VisitController.CHANGED, outcome(result))
        assertNull(result.flashMap[VisitController.OUTCOME_TEXT])
        assertEquals(visitUrl, result.flashMap[VisitController.OUTCOME_VISIT_URL])
    }

    @Test
    fun `a match card's form with an invalid origin behaves as the visit page's`() {
        listOf("https://evil.example/mandates/203", "//evil.example", "/#visits-title").forEach { back ->
            val result = mvc.perform(
                post("/visits/7001/schedule")
                    .param("date", "2026-11-07").param("time", "10:30").param("type", "ON_SITE")
                    .param("from", "mandate").param("back", back),
            ).andReturn()

            assertEquals("/mandates/204", result.response.redirectedUrl, back)
            assertNull(result.flashMap[VisitController.OUTCOME_VISIT_URL], back)
        }
    }
}
