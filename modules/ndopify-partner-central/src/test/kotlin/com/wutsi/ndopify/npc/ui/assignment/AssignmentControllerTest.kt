package com.wutsi.ndopify.npc.ui.assignment

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.mandate.dto.Assignment
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.npc.client.ndopify.NdAssignmentClient
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AssignmentControllerTest {
    private val client = mock<NdAssignmentClient>()
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        mvc = MockMvcBuilders.standaloneSetup(AssignmentController(client)).build()
    }

    private fun outcome(result: MvcResult) = result.flashMap["assignment"]

    private fun offer(mandateId: Long) = Assignment(id = 7, mandateId = mandateId, agentId = 20, status = AssignmentStatus.PENDING)

    @Test
    fun accept() {
        doReturn(offer(201)).whenever(client).get(7)

        val result = mvc.perform(post("/assignments/7/accept")).andReturn()

        verify(client).accept(7)
        assertEquals("/mandates/201", result.response.redirectedUrl)
        assertEquals("accepted", result.flashMap["outcome"])
        assertNull(result.flashMap["assignment"])
    }

    @Test
    fun decline() {
        val result = mvc.perform(post("/assignments/7/decline")).andReturn()

        verify(client).decline(7)
        verify(client, never()).get(7)
        assertEquals("/#assignments-title", result.response.redirectedUrl)
        assertEquals("declined", result.flashMap["assignment"])
    }

    @Test
    fun `accept - a read that says the assignment is gone does not accept it`() {
        for (status in listOf(HttpStatus.FORBIDDEN, HttpStatus.NOT_FOUND, HttpStatus.CONFLICT)) {
            doThrow(HttpClientErrorException(status)).whenever(client).get(7)

            val result = mvc.perform(post("/assignments/7/accept")).andReturn()

            assertEquals("/#assignments-title", result.response.redirectedUrl)
            assertEquals("closed", outcome(result))
        }
        verify(client, never()).accept(7)
    }

    @Test
    fun `accept - an unreadable assignment is an error and is not accepted`() {
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(client).get(7)
        assertEquals("error", outcome(mvc.perform(post("/assignments/7/accept")).andReturn()))

        doThrow(ResourceAccessException("timeout")).whenever(client).get(7)
        assertEquals("error", outcome(mvc.perform(post("/assignments/7/accept")).andReturn()))

        verify(client, never()).accept(7)
    }

    @Test
    fun `accept - a response without a mandate is an error and is not accepted`() {
        doReturn(Assignment(id = 7, mandateId = -1, agentId = 20)).whenever(client).get(7)

        val result = mvc.perform(post("/assignments/7/accept")).andReturn()

        assertEquals("/#assignments-title", result.response.redirectedUrl)
        assertEquals("error", outcome(result))
        verify(client, never()).accept(7)
    }

    @Test
    fun `accept - no longer pending`() {
        doReturn(offer(201)).whenever(client).get(7)
        doThrow(HttpClientErrorException(HttpStatus.CONFLICT)).whenever(client).accept(7)

        assertEquals("closed", outcome(mvc.perform(post("/assignments/7/accept")).andReturn()))
    }

    @Test
    fun `decline - not the assignee`() {
        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(client).decline(7)

        assertEquals("closed", outcome(mvc.perform(post("/assignments/7/decline")).andReturn()))
    }

    @Test
    fun `accept - unknown assignment`() {
        doReturn(offer(201)).whenever(client).get(7)
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(client).accept(7)

        assertEquals("closed", outcome(mvc.perform(post("/assignments/7/accept")).andReturn()))
    }

    @Test
    fun `accept - bad request`() {
        doReturn(offer(201)).whenever(client).get(7)
        doThrow(HttpClientErrorException(HttpStatus.BAD_REQUEST)).whenever(client).accept(7)

        assertEquals("error", outcome(mvc.perform(post("/assignments/7/accept")).andReturn()))
    }

    @Test
    fun `accept - server error`() {
        doReturn(offer(201)).whenever(client).get(7)
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(client).accept(7)

        val result = mvc.perform(post("/assignments/7/accept")).andReturn()

        assertEquals("/#assignments-title", result.response.redirectedUrl)
        assertEquals("error", outcome(result))
    }

    @Test
    fun `decline - unreachable`() {
        doThrow(ResourceAccessException("timeout")).whenever(client).decline(7)

        assertEquals("error", outcome(mvc.perform(post("/assignments/7/decline")).andReturn()))
    }
}
