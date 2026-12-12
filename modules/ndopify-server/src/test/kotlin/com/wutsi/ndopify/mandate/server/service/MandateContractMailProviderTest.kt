package com.wutsi.ndopify.mandate.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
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

/** The mandate side of the contract's e-mail port: the agent and the conversation of a mandate contract, or none. */
class MandateContractMailProviderTest {
    private val dao = mock<MandateRepository>()
    private val agentService = mock<AgentService>()
    private val conversationService = mock<MandateConversationService>()
    private val provider = MandateContractMailProvider(dao, agentService, conversationService)

    private val conversation = MandateConversation(
        subject = "Votre recherche : appartement à Yaounde · mandat 7",
        messageId = "mandate-1-7-abc@wutsi.com",
        inReplyTo = "mandate-1-7@wutsi.com",
        references = listOf("mandate-1-7@wutsi.com"),
    )

    @Test
    fun `a contract without mandate has no context`() {
        doReturn(null).whenever(dao).findByContractId("c-1")

        assertNull(provider.of("c-1"))
        verify(conversationService, never()).of(any())
    }

    @Test
    fun `a mandate contract carries its agent and conversation`() {
        val agent = AgentEntity(
            id = 20L,
            party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible"),
        )
        doReturn(MandateEntity(id = 7L, tenantId = 1L, agentId = 20L)).whenever(dao).findByContractId("c-1")
        doReturn(conversation).whenever(conversationService).of(7L)
        doReturn(agent).whenever(agentService).findByIdOrNull(20L)

        val mail = provider.of("c-1")

        assertEquals(agent, mail?.agent)
        assertEquals("Votre recherche : appartement à Yaounde · mandat 7", mail?.conversation?.subject)
        assertEquals("mandate-1-7-abc@wutsi.com", mail?.conversation?.messageId)
        assertEquals("mandate-1-7@wutsi.com", mail?.conversation?.inReplyTo)
        assertEquals(listOf("mandate-1-7@wutsi.com"), mail?.conversation?.references)
    }

    @Test
    fun `a mandate without agent keeps its conversation`() {
        doReturn(MandateEntity(id = 7L, tenantId = 1L)).whenever(dao).findByContractId("c-1")
        doReturn(conversation).whenever(conversationService).of(7L)

        val mail = provider.of("c-1")

        assertNull(mail?.agent)
        assertEquals("mandate-1-7-abc@wutsi.com", mail?.conversation?.messageId)
        verify(agentService, never()).findByIdOrNull(any())
    }

    @Test
    fun `the root is recorded on the mandate of the contract`() {
        doReturn(7L).whenever(dao).findIdByContractId("c-1")

        provider.recordRoot("c-1", "0101-abc@email.amazonses.com")

        verify(conversationService).recordRoot(7L, "0101-abc@email.amazonses.com")
    }

    @Test
    fun `a send the relay named no id records nothing`() {
        provider.recordRoot("c-1", null)

        verify(dao, never()).findIdByContractId(any())
        verify(conversationService, never()).recordRoot(any(), anyOrNull())
    }
}
