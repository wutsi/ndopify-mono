package com.wutsi.ndopify.npc.ui.telegram

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TelegramControllerTest {
    private val currentAgent = mock<CurrentAgent>()
    private val agentClient = mock<NdAgentClient>()
    private val now = Instant.parse("2026-11-15T10:00:00Z").toEpochMilli()
    private val clock: Clock = Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        doReturn(AGENT).whenever(currentAgent).get()

        val controller = TelegramController(currentAgent, agentClient, clock, 15)
        mvc = mockMvc(controller)
    }

    private fun mockMvc(controller: TelegramController): MockMvc =
        MockMvcBuilders.standaloneSetup(controller)
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .build()

    @Test
    fun `the page shows the three steps and the link action`() {
        val result = mvc.perform(get("/telegram")).andReturn()

        assertEquals("telegram", result.modelAndView!!.viewName)
        assertEquals(false, result.modelAndView!!.model["telegramConnected"])
        assertEquals(false, result.modelAndView!!.model["telegramLinkPending"])
        assertEquals(false, result.modelAndView!!.model["telegramDisconnect"])
    }

    @Test
    fun `a successful request remembers the link for its ttl`() {
        val result = mvc.perform(post("/telegram/link")).andReturn()

        assertEquals("/telegram", result.response.redirectedUrl)
        assertEquals(true, result.flashMap[TelegramRules.SENT])
        assertEquals(now + 15 * 60_000, result.request.getSession().getAttribute(TelegramRules.SENT_UNTIL))
        verify(agentClient).requestTelegramLink()
    }

    @Test
    fun `a pending link keeps the request demoted after a refresh`() {
        val result = mvc.perform(
            get("/telegram").sessionAttr(TelegramRules.SENT_UNTIL, now + 60_000),
        ).andReturn()

        assertEquals(true, result.modelAndView!!.model["telegramLinkPending"])
        assertNull(result.flashMap[TelegramRules.SENT])
    }

    @Test
    fun `an expired link closes the pending state again`() {
        val result = mvc.perform(
            get("/telegram").sessionAttr(TelegramRules.SENT_UNTIL, now - 1),
        ).andReturn()

        assertEquals(false, result.modelAndView!!.model["telegramLinkPending"])
        assertNull(result.request.getSession().getAttribute(TelegramRules.SENT_UNTIL))
    }

    @Test
    fun `a connected agent sees the connected state`() {
        whenever(currentAgent.get()).thenReturn(AGENT.copy(telegramConnected = true))

        val result = mvc.perform(get("/telegram")).andReturn()

        assertEquals(true, result.modelAndView!!.model["telegramConnected"])
    }

    @Test
    fun `disconnect asks for confirmation without changing anything`() {
        whenever(currentAgent.get()).thenReturn(AGENT.copy(telegramConnected = true))

        val result = mvc.perform(get("/telegram").param("disconnect", "1")).andReturn()

        assertEquals(true, result.modelAndView!!.model["telegramDisconnect"])
        verify(agentClient, never()).disconnectTelegram()
    }

    @Test
    fun `a disconnected agent's confirmation flag is ignored`() {
        val result = mvc.perform(get("/telegram").param("disconnect", "1")).andReturn()

        assertEquals(false, result.modelAndView!!.model["telegramDisconnect"])
    }

    @Test
    fun `disconnect calls the server and comes back`() {
        val result = mvc.perform(post("/telegram/disconnect")).andReturn()

        assertEquals("/telegram", result.response.redirectedUrl)
        assertEquals(TelegramRules.DISCONNECTED, result.flashMap[TelegramRules.OUTCOME])
        verify(agentClient).disconnectTelegram()
    }

    @Test
    fun `a failed disconnect is reported`() {
        doThrow(ResourceAccessException("down")).whenever(agentClient).disconnectTelegram()

        val result = mvc.perform(post("/telegram/disconnect")).andReturn()

        assertEquals(TelegramRules.DISCONNECT_FAILED, result.flashMap[TelegramRules.ERROR])
        assertNull(result.flashMap[TelegramRules.OUTCOME])
    }

    @Test
    fun `a connected agent gets the already-connected message`() {
        doThrow(conflict(ErrorCode.AGENT_TELEGRAM_ALREADY_CONNECTED)).whenever(agentClient).requestTelegramLink()

        val result = mvc.perform(post("/telegram/link")).andReturn()

        assertEquals("/telegram", result.response.redirectedUrl)
        assertEquals(TelegramRules.ALREADY_CONNECTED, result.flashMap[TelegramRules.ERROR])
        assertNull(result.flashMap[TelegramRules.SENT])
    }

    @Test
    fun `a server failure is reported`() {
        doThrow(ResourceAccessException("down")).whenever(agentClient).requestTelegramLink()

        val result = mvc.perform(post("/telegram/link")).andReturn()

        assertEquals(TelegramRules.SEND_FAILED, result.flashMap[TelegramRules.ERROR])
        assertNull(result.flashMap[TelegramRules.SENT])
    }

    @Test
    fun `another conflict is a server failure, not an already-connected account`() {
        doThrow(conflict(ErrorCode.AGENT_VERSION_CONFLICT)).whenever(agentClient).requestTelegramLink()

        val result = mvc.perform(post("/telegram/link")).andReturn()

        assertEquals(TelegramRules.SEND_FAILED, result.flashMap[TelegramRules.ERROR])
        assertNull(result.flashMap[TelegramRules.SENT])
    }

    private fun conflict(code: String): HttpClientErrorException {
        val ex = HttpClientErrorException(HttpStatus.CONFLICT)
        ex.setBodyConvertFunction { ErrorResponse(Error(code = code)) }
        return ex
    }
}
