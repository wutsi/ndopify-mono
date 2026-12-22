package com.wutsi.ndopify.mandate.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The mandate side of the contract's e-mail port: the agent and the subject suffix of a mandate contract, or none. */
class MandateContractMailProviderTest {
    private val dao = mock<MandateRepository>()
    private val agentService = mock<AgentService>()
    private val provider = MandateContractMailProvider(dao, agentService)

    @Test
    fun `a contract without mandate has no context`() {
        doReturn(null).whenever(dao).findByContractId("c-1")

        assertNull(provider.of("c-1"))
        verify(agentService, never()).findByIdOrNull(any())
    }

    @Test
    fun `a mandate contract carries its agent and its subject suffix`() {
        val agent = AgentEntity(
            id = 20L,
            party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible"),
        )
        doReturn(MandateEntity(id = 7L, tenantId = 1L, agentId = 20L)).whenever(dao).findByContractId("c-1")
        doReturn(agent).whenever(agentService).findByIdOrNull(20L)

        val mail = provider.of("c-1")

        assertEquals(agent, mail?.agent)
        assertEquals(" · mandat 7", mail?.subjectSuffix)
    }

    @Test
    fun `a mandate without agent keeps its subject suffix`() {
        doReturn(MandateEntity(id = 7L, tenantId = 1L)).whenever(dao).findByContractId("c-1")

        val mail = provider.of("c-1")

        assertNull(mail?.agent)
        assertEquals(" · mandat 7", mail?.subjectSuffix)
        verify(agentService, never()).findByIdOrNull(any())
    }
}
