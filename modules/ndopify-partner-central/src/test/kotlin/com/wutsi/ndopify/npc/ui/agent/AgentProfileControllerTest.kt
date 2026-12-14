package com.wutsi.ndopify.npc.ui.agent

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.atLeastOnce
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.dto.AgentPerformancePeriod
import com.wutsi.ndopify.agent.dto.GetAgentPerformanceResponse
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.SearchListingResponse
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.service.security.SignInRequiredException
import com.wutsi.ndopify.npc.ui.agent.AgentProfileFixtures.LISTINGS
import com.wutsi.ndopify.npc.ui.layout.HttpClientErrorHandler
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.web.core.client.Parallel
import com.wutsi.ndopify.web.core.service.TenantContext
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.ui.ExtendedModelMap
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentProfileControllerTest {
    private val currentAgent = mock<CurrentAgent>()
    private val agentClient = mock<NdAgentClient>()
    private val listingClient = mock<NdListingClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private lateinit var parallel: Parallel
    private lateinit var controller: AgentProfileController
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        ProfileFixtures.mockLocations(locationClient, tenantContext)
        doReturn(ProfileFixtures.AGENT).whenever(currentAgent).get()
        doReturn(AgentProfileFixtures.AGENT).whenever(agentClient).get(30)
        doReturn(SearchListingResponse(listings = LISTINGS, total = 6)).whenever(listingClient).searchByAgent(any(), any(), any())
        doReturn(emptyList<ListingImage>()).whenever(listingClient).images(any())
        doReturn(
            GetAgentPerformanceResponse(
                period = AgentPerformancePeriod.LAST_12_MONTHS,
                performances = AgentProfileFixtures.PERFORMANCES,
            ),
        ).whenever(agentClient).performance(any(), any())
        parallel = Parallel()

        controller = AgentProfileController(
            currentAgent,
            agentClient,
            listingClient,
            locationClient,
            tenantContext,
            parallel,
        )
        mvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(HttpClientErrorHandler(mock()))
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .build()
    }

    @AfterEach
    fun tearDown() {
        parallel.close()
    }

    private fun model(result: MvcResult) = result.modelAndView!!.model

    @Test
    fun show() {
        val result = mvc.perform(get("/agent?id=30")).andReturn()

        assertEquals("agent", result.modelAndView?.viewName)
        val view = model(result)["profile"] as AgentProfileView
        assertEquals("Clarisse Mbarga", view.name)
        assertEquals(1, view.page)
        assertEquals(2, view.pages)
        assertEquals(false, model(result)["missing"])
        verify(listingClient).searchByAgent(30, 3, 0)
        verify(listingClient).images(5001)
    }

    @Test
    fun `show - the viewer's header, not the viewed agent's`() {
        val result = mvc.perform(get("/agent?id=30")).andReturn()

        assertEquals("https://cdn.ndopify.com/party/100/photo/a.jpg", model(result)["userPhotoUrl"])
        assertEquals("SN", model(result)["initials"])
    }

    @Test
    fun `missing agent - 404 and the panel`() {
        doReturn(null).whenever(agentClient).get(99)

        val result = mvc.perform(get("/agent?id=99")).andReturn()

        assertEquals(404, result.response.status)
        assertEquals(true, model(result)["missing"])
        assertNull(model(result)["profile"])
    }

    @Test
    fun `missing id - 404 and the panel`() {
        for (url in listOf("/agent", "/agent?id=abc")) {
            val result = mvc.perform(get(url)).andReturn()

            assertEquals(404, result.response.status, url)
            assertEquals(true, model(result)["missing"], url)
            assertNull(model(result)["profile"], url)
        }
    }

    @Test
    fun `page 99 clamps to the last page`() {
        doReturn(SearchListingResponse(emptyList(), total = 6)).whenever(listingClient).searchByAgent(30, 3, 294)
        doReturn(SearchListingResponse(LISTINGS, total = 6)).whenever(listingClient).searchByAgent(30, 3, 3)

        val view = model(mvc.perform(get("/agent?id=30&page=99")).andReturn())["profile"] as AgentProfileView

        assertEquals(2, view.page)
        assertEquals(2, view.pages)
        assertEquals("/agent?id=30&page=1", view.prevUrl)
        verify(listingClient).searchByAgent(30, 3, 294)
        verify(listingClient).searchByAgent(30, 3, 3)
    }

    @Test
    fun `page 0 clamps to the first page`() {
        val view = model(mvc.perform(get("/agent?id=30&page=0")).andReturn())["profile"] as AgentProfileView

        assertEquals(1, view.page)
        verify(listingClient).searchByAgent(30, 3, 0)
    }

    @Test
    fun `huge page never sends a negative offset`() {
        val offset = argumentCaptor<Int>()

        mvc.perform(get("/agent?id=30&page=1000000000")).andReturn()

        verify(listingClient, atLeastOnce()).searchByAgent(eq(30), eq(3), offset.capture())
        assertTrue(offset.allValues.all { it >= 0 }, offset.allValues.toString())
    }

    @Test
    fun `unsafe back is ignored`() {
        val result = mvc.perform(get("/agent?id=30&back=javascript:alert(1)")).andReturn()

        assertEquals("/", model(result)["backUrl"])
        assertEquals("← Retour à l'espace agent", model(result)["backLabel"])
    }

    @Test
    fun `valid back is kept`() {
        val result = mvc.perform(get("/agent?id=30&back=/listings/501")).andReturn()

        assertEquals("/listings/501", model(result)["backUrl"])
        assertEquals("← Retour", model(result)["backLabel"])
        val view = model(result)["profile"] as AgentProfileView
        assertEquals("/agent?id=30&page=2&back=/listings/501", view.nextUrl)
    }

    @Test
    fun `listings unavailable - the profile still renders`() {
        doThrow(ResourceAccessException("down")).whenever(listingClient).searchByAgent(any(), any(), any())

        val result = mvc.perform(get("/agent?id=30")).andReturn()

        val view = model(result)["profile"] as AgentProfileView
        assertTrue(view.listingsUnavailable)
        assertEquals(emptyList(), view.listings)
        assertEquals("Clarisse Mbarga", view.name)
    }

    @Test
    fun `agent read failure propagates`() {
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(agentClient).get(30)

        val error = runCatching {
            mvc.perform(get("/agent?id=30"))
        }.exceptionOrNull()

        assertTrue(error != null)
        assertTrue(generateSequence(error) { it.cause }.any { it is HttpServerErrorException })
    }

    @Test
    fun `AC1 - the default period reads the trailing 12 months while ?period=all reads all time`() {
        val defaultResult = mvc.perform(get("/agent?id=30")).andReturn()

        verify(agentClient).performance(30L, AgentPerformancePeriod.LAST_12_MONTHS)
        val defaultView = model(defaultResult)["profile"] as AgentProfileView
        assertEquals("Performance", defaultView.performance.heading)
        assertEquals("12 derniers mois", defaultView.performance.periods.single { it.current }.label)

        val allResult = mvc.perform(get("/agent?id=30&period=all")).andReturn()

        verify(agentClient).performance(30L, AgentPerformancePeriod.ALL_TIME)
        val allView = model(allResult)["profile"] as AgentProfileView
        assertEquals("Tout le temps", allView.performance.periods.single { it.current }.label)

        for (value in listOf("12m", "unknown")) {
            mvc.perform(get("/agent?id=30&period=$value")).andReturn()
        }
        verify(agentClient, times(3)).performance(30L, AgentPerformancePeriod.LAST_12_MONTHS)
        verify(agentClient, times(1)).performance(30L, AgentPerformancePeriod.ALL_TIME)
    }

    @Test
    fun `AC1 - the own profile is marked own while a peer profile is not`() {
        doReturn(ProfileFixtures.AGENT).whenever(agentClient).get(20)

        val own = model(mvc.perform(get("/agent?id=20")).andReturn())["profile"] as AgentProfileView
        val peer = model(mvc.perform(get("/agent?id=30")).andReturn())["profile"] as AgentProfileView

        assertEquals("Ma performance", own.performance.heading)
        assertEquals("Performance", peer.performance.heading)
    }

    @Test
    fun `AC5 - a failed performance read leaves the profile rendered`() {
        for (ex in listOf(ResourceAccessException("down"), HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR))) {
            doThrow(ex).whenever(agentClient).performance(any(), any())

            val result = mvc.perform(get("/agent?id=30")).andReturn()

            assertEquals(200, result.response.status)
            val view = model(result)["profile"] as AgentProfileView
            assertEquals(false, model(result)["missing"])
            assertEquals("Clarisse Mbarga", view.name)
            assertEquals(
                listOf("Appartement 2 chambres", "Studio", "Maison 3 chambres"),
                view.listings.map { it.title },
            )
            assertTrue(view.performance.unavailable)
            assertEquals("Performance", view.performance.heading)
        }
    }

    @Test
    fun `AC6 - an unknown agent renders the 404 panel without reading performance`() {
        doReturn(null).whenever(agentClient).get(99)

        val result = mvc.perform(get("/agent?id=99")).andReturn()

        assertEquals(404, result.response.status)
        assertEquals(true, model(result)["missing"])
        assertNull(model(result)["profile"])
        verify(agentClient, never()).performance(eq(99L), any())
    }

    @Test
    fun `AC6 - another agent of the tenant is readable by the signed-in agent`() {
        val view = model(mvc.perform(get("/agent?id=30")).andReturn())["profile"] as AgentProfileView

        assertEquals(30L, view.id)
        assertEquals("Performance", view.performance.heading)
        verify(agentClient).performance(30L, AgentPerformancePeriod.LAST_12_MONTHS)
        verify(agentClient, never()).performance(eq(20L), any())
    }

    @Test
    fun `AC6 - signed-out requests redirect to sign-in`() {
        doReturn(null).whenever(currentAgent).get()

        mvc.perform(get("/agent?id=30")).andExpect(redirectedUrl("/login"))

        verify(agentClient, never()).performance(any(), any())
    }

    @Test
    fun `not an agent - the controller throws`() {
        doReturn(null).whenever(currentAgent).get()

        val error = runCatching {
            controller.show("30", null, null, null, ExtendedModelMap(), MockHttpServletResponse())
        }.exceptionOrNull()

        assertTrue(error is SignInRequiredException)
    }
}
