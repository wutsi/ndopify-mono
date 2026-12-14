package com.wutsi.ndopify.npc.ui.performance

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.dto.AgentPerformancePeriod
import com.wutsi.ndopify.agent.dto.GetAgentPerformanceResponse
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.layout.HttpClientErrorHandler
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.RENTAL_12M
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.RENTAL_ALL_TIME
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.SALE_12M
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.SALE_ALL_TIME
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.web.core.service.TenantContext
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PerformanceControllerTest {
    private val currentAgent = mock<CurrentAgent>()
    private val agentClient = mock<NdAgentClient>()
    private val tenantContext = mock<TenantContext>()
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        val locationClient = mock<NdLocationClient>()
        ProfileFixtures.mockLocations(locationClient, tenantContext)
        doReturn(ProfileFixtures.AGENT).whenever(currentAgent).get()
        doReturn(GetAgentPerformanceResponse(AgentPerformancePeriod.LAST_12_MONTHS, listOf(RENTAL_12M, SALE_12M)))
            .whenever(agentClient).performance(20L, AgentPerformancePeriod.LAST_12_MONTHS)
        doReturn(GetAgentPerformanceResponse(AgentPerformancePeriod.ALL_TIME, listOf(RENTAL_ALL_TIME, SALE_ALL_TIME)))
            .whenever(agentClient).performance(20L, AgentPerformancePeriod.ALL_TIME)

        mvc = MockMvcBuilders
            .standaloneSetup(PerformanceController(currentAgent, agentClient, tenantContext))
            .setControllerAdvice(HttpClientErrorHandler(mock()))
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .build()
    }

    private fun model(result: MvcResult) = result.modelAndView!!.model

    @Test
    fun `default reads the trailing 12 months and sets the header and account current`() {
        val result = mvc.perform(get("/performance")).andReturn()

        assertEquals("performance", result.modelAndView?.viewName)
        val view = model(result)["view"] as PerformanceView
        assertEquals(AgentPerformancePeriod.LAST_12_MONTHS, view.period)
        assertEquals(listOf("Location", "Vente"), view.types.map { it.label })
        assertEquals("performance", model(result)["accountCurrent"])
        assertEquals(20L, model(result)["userAgentId"])
        assertEquals("Serge Ngono", model(result)["userName"])
        assertEquals("serge@gmail.com", model(result)["userEmail"])
        assertEquals("SN", model(result)["initials"])
        verify(agentClient).performance(20L, AgentPerformancePeriod.LAST_12_MONTHS)
    }

    @Test
    fun `?period=all reads all time`() {
        val result = mvc.perform(get("/performance?period=all")).andReturn()

        val view = model(result)["view"] as PerformanceView
        assertEquals(AgentPerformancePeriod.ALL_TIME, view.period)
        verify(agentClient).performance(20L, AgentPerformancePeriod.ALL_TIME)
    }

    @Test
    fun `?period=12m and an unknown value read the trailing 12 months`() {
        for (period in listOf("12m", "bogus")) {
            val result = mvc.perform(get("/performance?period=$period")).andReturn()

            val view = model(result)["view"] as PerformanceView
            assertEquals(AgentPerformancePeriod.LAST_12_MONTHS, view.period, period)
        }
        verify(agentClient, org.mockito.Mockito.times(2)).performance(20L, AgentPerformancePeriod.LAST_12_MONTHS)
    }

    @Test
    fun `a failed read renders the unavailable view with status 200`() {
        for (ex in listOf(ResourceAccessException("timeout"), HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR))) {
            doThrow(ex).whenever(agentClient).performance(20L, AgentPerformancePeriod.ALL_TIME)

            val result = mvc.perform(get("/performance?period=all")).andReturn()

            assertEquals(200, result.response.status)
            assertEquals("performance", result.modelAndView?.viewName)
            val view = model(result)["view"] as PerformanceView
            assertTrue(view.unavailable)
            assertEquals("/performance?period=all", view.retryUrl)
            assertEquals("performance", model(result)["accountCurrent"])
            assertEquals("SN", model(result)["initials"])
        }
    }

    @Test
    fun `not an agent - redirects to sign in without reading performance`() {
        doReturn(null).whenever(currentAgent).get()

        mvc.perform(get("/performance"))
            .andExpect(redirectedUrl("/login"))

        verify(agentClient, never()).performance(any(), any())
    }

    @Test
    fun `AC8 - a non-agent signs in and the page reads only the signed-in agent`() {
        doReturn(null).whenever(currentAgent).get()
        mvc.perform(get("/performance?id=30"))
            .andExpect(redirectedUrl("/login"))

        doReturn(ProfileFixtures.AGENT).whenever(currentAgent).get()
        mvc.perform(get("/performance?id=30&agentId=30")).andExpect(status().isOk)

        verify(agentClient).performance(20L, AgentPerformancePeriod.LAST_12_MONTHS)
        verify(agentClient, never()).performance(30L, AgentPerformancePeriod.LAST_12_MONTHS)
    }
}
