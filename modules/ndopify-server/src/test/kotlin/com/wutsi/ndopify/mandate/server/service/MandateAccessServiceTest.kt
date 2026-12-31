package com.wutsi.ndopify.mandate.server.service

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.server.dao.AssignmentRepository
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.security.dto.JwtPrincipal
import com.wutsi.ndopify.security.server.service.CallerService
import org.junit.jupiter.api.BeforeEach
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Who may read the customer's nationality on a mandate: an admin, the mandate's agent or its customer. */
class MandateAccessServiceTest {
    private val callerService = mock<CallerService>()
    private val agentService = mock<AgentService>()
    private val assignmentDao = mock<AssignmentRepository>()
    private val customerService = mock<CustomerService>()
    private val principal = mock<JwtPrincipal>()
    private val service = MandateAccessService(callerService, agentService, assignmentDao, customerService)

    // Assigned to agent 20; its customer 10 is party 100
    private val mandate = MandateEntity(id = 1L, customerId = 10L, agentId = 20L)

    @BeforeEach
    fun setUp() {
        doReturn(principal).whenever(callerService).getPrincipal()
        doReturn(CustomerEntity(id = 10L, party = PartyEntity(id = 100L))).whenever(customerService).findByIdOrNull(10L)
        doReturn(AgentEntity(id = 20L)).whenever(agentService).findByPartyIdOrNull(200L)
        doReturn(AgentEntity(id = 30L)).whenever(agentService).findByPartyIdOrNull(300L)
    }

    @Test
    fun `canSeeNationality - admin`() {
        doReturn(true).whenever(callerService).isAdmin(principal)

        assertTrue(service.canSeeNationality(mandate))
    }

    @Test
    fun `canSeeNationality - the mandate's agent`() {
        caller(partyId = 200L)

        assertTrue(service.canSeeNationality(mandate))
    }

    @Test
    fun `canSeeNationality - its customer`() {
        caller(partyId = 100L)

        assertTrue(service.canSeeNationality(mandate))
    }

    @Test
    fun `canSeeNationality - not the agent it's only offered to`() {
        caller(partyId = 300L) // Agent 30, PENDING assignment: may read the mandate, not the nationality
        doReturn(true).whenever(assignmentDao).existsByMandateAndAgentIdAndStatus(
            mandate,
            30L,
            AssignmentStatus.PENDING,
        )

        assertFalse(service.canSeeNationality(mandate))
    }

    @Test
    fun `canSeeNationality - not another agent`() {
        caller(partyId = 300L)

        assertFalse(service.canSeeNationality(mandate))
    }

    @Test
    fun `canSeeCommission - admin`() {
        doReturn(true).whenever(callerService).isAdmin(principal)

        assertTrue(service.canSeeCommission(mandate))
    }

    @Test
    fun `canSeeCommission - the mandate's agent`() {
        caller(partyId = 200L)

        assertTrue(service.canSeeCommission(mandate))
    }

    @Test
    fun `canSeeCommission - not its customer`() {
        caller(partyId = 100L)

        assertFalse(service.canSeeCommission(mandate))
    }

    @Test
    fun `canSeeCommission - not the agent it's only offered to`() {
        caller(partyId = 300L)
        doReturn(true).whenever(assignmentDao).existsByMandateAndAgentIdAndStatus(mandate, 30L, AssignmentStatus.PENDING)

        assertFalse(service.canSeeCommission(mandate))
    }

    @Test
    fun `canSeeNationality - not a caller without a party`() {
        caller(partyId = null)

        assertFalse(service.canSeeNationality(mandate))
    }

    @Test
    fun `ensureIsAgent - accepts the mandate's agent`() {
        caller(partyId = 200L)

        service.ensureIsAgent(mandate)
    }

    @Test
    fun `ensureIsAgent - refuses another agent`() {
        caller(partyId = 300L)

        val ex = assertFailsWith<ForbiddenException> { service.ensureIsAgent(mandate) }

        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, ex.error.code)
    }

    @Test
    fun `ensureIsAgent - refuses an admin`() {
        caller(partyId = 200L) // Its party happens to be the mandate's agent
        doReturn(true).whenever(callerService).isAdmin(principal)

        val ex = assertFailsWith<ForbiddenException> { service.ensureIsAgent(mandate) }

        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, ex.error.code)
    }

    @Test
    fun `isAgent - true only for the mandate's agent`() {
        caller(partyId = 200L)

        assertTrue(service.isAgent(mandate))
    }

    @Test
    fun `isAgent - false for another agent`() {
        caller(partyId = 300L)

        assertFalse(service.isAgent(mandate))
    }

    @Test
    fun `isAgent - false for an admin`() {
        caller(partyId = 200L)
        doReturn(true).whenever(callerService).isAdmin(principal)

        assertFalse(service.isAgent(mandate))
    }

    private fun caller(partyId: Long?) {
        doReturn(partyId).whenever(callerService).findPartyIdOrNull(principal)
        doReturn(partyId).whenever(callerService).findPartyIdOrNull()
    }
}
