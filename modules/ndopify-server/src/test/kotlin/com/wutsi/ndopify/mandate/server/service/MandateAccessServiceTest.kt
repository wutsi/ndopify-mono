package com.wutsi.ndopify.mandate.server.service

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.server.dao.AssignmentRepository
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.security.dto.JwtPrincipal
import com.wutsi.ndopify.security.server.service.CallerService
import org.junit.jupiter.api.BeforeEach
import kotlin.test.Test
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
        caller(partyId = 300L) // Agent 30, PENDING offer: may read the mandate, not the nationality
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
    fun `canSeeNationality - not a caller without a party`() {
        caller(partyId = null)

        assertFalse(service.canSeeNationality(mandate))
    }

    private fun caller(partyId: Long?) {
        doReturn(partyId).whenever(callerService).findPartyIdOrNull(principal)
        doReturn(partyId).whenever(callerService).findPartyIdOrNull()
    }
}
