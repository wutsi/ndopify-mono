package com.wutsi.ndopify.mandate.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.dao.AgentConversationRepository
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.AgentConversationEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.TransactionStatus
import org.springframework.transaction.support.SimpleTransactionStatus
import java.util.Optional
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentConversationServiceTest {
    private val dao = mock<AgentConversationRepository>()
    private val mandateDao = mock<MandateRepository>()
    private val customerService = mock<CustomerService>()
    private val tenantService = mock<TenantService>()
    private val mailService = mock<MailService>()
    private val transactionManager = object : PlatformTransactionManager {
        override fun getTransaction(definition: TransactionDefinition?) = SimpleTransactionStatus()
        override fun commit(status: TransactionStatus) {}
        override fun rollback(status: TransactionStatus) {}
    }
    private val service =
        AgentConversationService(dao, mandateDao, customerService, tenantService, mailService, transactionManager)

    private val mandate = MandateEntity(
        id = 12L,
        tenantId = 1L,
        customerId = 10L,
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
    )
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(firstName = "Ray", lastName = "Sponsible"),
    )

    @BeforeTest
    fun setUp() {
        doReturn(Optional.of(mandate)).whenever(mandateDao).findById(12L)
        doReturn(customer).whenever(customerService).findByIdOrNull(10L)
        doReturn(TenantEntity(id = 1L, name = "Ndopify")).whenever(tenantService).findByIdOrNull(1L)
        doReturn("wutsi.com").whenever(mailService).fromDomain
        doAnswer { invocation ->
            val row = invocation.arguments[0] as AgentConversationEntity
            row.copy(id = 1L, tenantId = 1L)
        }.whenever(dao).save(any())
    }

    @Test
    fun `the first e-mail carries the root id and the built subject`() {
        doReturn(null).whenever(dao).findByAgentIdAndMandateId(20L, 12L)

        val conversation = service.of(20L, 12L)

        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 12", conversation.subject)
        assertEquals("agent-1-20-12@wutsi.com", conversation.messageId)
        assertNull(conversation.inReplyTo)
        assertEquals(emptyList(), conversation.references)
    }

    @Test
    fun `a stored subject is never rebuilt`() {
        doReturn(
            AgentConversationEntity(
                id = 1L,
                tenantId = 1L,
                agentId = 20L,
                mandateId = 12L,
                subject = "Ndopify: Votre mandat de location - Alice Martin - Mandat 12",
            ),
        ).whenever(dao).findByAgentIdAndMandateId(20L, 12L)

        // The mandate's customer, type and place changed since the first e-mail: the stored subject wins
        val conversation = service.of(20L, 12L)

        assertEquals("Ndopify: Votre mandat de location - Alice Martin - Mandat 12", conversation.subject)
        assertEquals("agent-1-20-12@wutsi.com", conversation.inReplyTo)
        assertEquals(listOf("agent-1-20-12@wutsi.com"), conversation.references)
        assertTrue(conversation.messageId.startsWith("agent-1-20-12-"))
        assertTrue(conversation.messageId.endsWith("@wutsi.com"))
        verify(dao, never()).save(any())
    }

    @Test
    fun `a captured SES id is the continuation's root`() {
        doReturn(
            AgentConversationEntity(
                id = 1L,
                tenantId = 1L,
                agentId = 20L,
                mandateId = 12L,
                subject = "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 12",
                messageId = "0101-abc@email.amazonses.com",
            ),
        ).whenever(dao).findByAgentIdAndMandateId(20L, 12L)

        val conversation = service.of(20L, 12L)

        assertEquals("0101-abc@email.amazonses.com", conversation.inReplyTo)
        assertEquals(listOf("0101-abc@email.amazonses.com"), conversation.references)
    }

    @Test
    fun `a second call follows the stored row`() {
        doReturn(
            null,
            AgentConversationEntity(
                id = 1L,
                tenantId = 1L,
                agentId = 20L,
                mandateId = 12L,
                subject = "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 12",
            ),
        ).whenever(dao).findByAgentIdAndMandateId(20L, 12L)

        val first = service.of(20L, 12L)
        val second = service.of(20L, 12L)

        assertEquals("agent-1-20-12@wutsi.com", first.messageId)
        assertNull(first.inReplyTo)
        assertEquals("agent-1-20-12@wutsi.com", second.inReplyTo)
    }

    @Test
    fun `a listing mandate names the sale`() {
        doReturn(Optional.of(mandate.copy(mandateType = MandateType.LISTING, listingType = ListingType.SALE)))
            .whenever(mandateDao).findById(12L)
        doReturn(null).whenever(dao).findByAgentIdAndMandateId(20L, 12L)

        service.of(20L, 12L)

        val row = argumentCaptor<AgentConversationEntity>()
        verify(dao).save(row.capture())
        assertEquals("Ndopify: Votre mandat de vente - Ray Sponsible - Mandat 12", row.firstValue.subject)
    }

    @Test
    fun `a listing mandate names the rental`() {
        doReturn(Optional.of(mandate.copy(mandateType = MandateType.LISTING, listingType = ListingType.RENTAL)))
            .whenever(mandateDao).findById(12L)
        doReturn(null).whenever(dao).findByAgentIdAndMandateId(20L, 12L)

        service.of(20L, 12L)

        val row = argumentCaptor<AgentConversationEntity>()
        verify(dao).save(row.capture())
        assertEquals("Ndopify: Votre mandat de location - Ray Sponsible - Mandat 12", row.firstValue.subject)
    }

    @Test
    fun `two agents offered one mandate have two roots`() {
        doReturn(null).whenever(dao).findByAgentIdAndMandateId(any(), any())

        val first = service.of(20L, 12L)
        val second = service.of(30L, 12L)

        // The wording is the mandate's, so both texts match; the rows and the roots are distinct
        assertEquals(first.subject, second.subject)
        assertEquals("agent-1-20-12@wutsi.com", first.messageId)
        assertEquals("agent-1-30-12@wutsi.com", second.messageId)
        verify(dao, times(2)).save(any())
    }

    @Test
    fun `two mandates of one agent have two subjects`() {
        val other = mandate.copy(id = 13L)
        doReturn(Optional.of(mandate)).whenever(mandateDao).findById(12L)
        doReturn(Optional.of(other)).whenever(mandateDao).findById(13L)
        doReturn(null).whenever(dao).findByAgentIdAndMandateId(20L, 12L)
        doReturn(null).whenever(dao).findByAgentIdAndMandateId(20L, 13L)

        val first = service.of(20L, 12L)
        val second = service.of(20L, 13L)

        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 12", first.subject)
        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 13", second.subject)
    }

    @Test
    fun `the server id is recorded once, and never for a null id`() {
        service.recordRoot(20L, 12L, "0101-abc@email.amazonses.com")
        service.recordRoot(20L, 12L, null)

        verify(dao).markMessageId(20L, 12L, "0101-abc@email.amazonses.com")
        verify(dao, times(1)).markMessageId(any(), any(), any())
    }

    @Test
    fun `the loser of two first e-mails follows the winner's row`() {
        doReturn(
            null,
            AgentConversationEntity(
                id = 2L,
                tenantId = 1L,
                agentId = 20L,
                mandateId = 12L,
                subject = "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 12",
            ),
        ).whenever(dao).findByAgentIdAndMandateId(20L, 12L)
        doAnswer { throw DataIntegrityViolationException("duplicate") }.whenever(dao).save(any())

        val conversation = service.of(20L, 12L)

        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 12", conversation.subject)
        assertEquals("agent-1-20-12@wutsi.com", conversation.inReplyTo)
    }

    @Test
    fun `an unknown mandate fails`() {
        doReturn(null).whenever(dao).findByAgentIdAndMandateId(20L, 12L)
        doReturn(Optional.empty<MandateEntity>()).whenever(mandateDao).findById(12L)

        assertFailsWith<IllegalStateException> { service.of(20L, 12L) }
    }

    @Test
    fun `a mandate without its customer fails`() {
        doReturn(null).whenever(dao).findByAgentIdAndMandateId(20L, 12L)
        doReturn(null).whenever(customerService).findByIdOrNull(10L)

        assertFailsWith<IllegalStateException> { service.of(20L, 12L) }
    }

    @Test
    fun `a mandate without its tenant fails`() {
        doReturn(null).whenever(dao).findByAgentIdAndMandateId(20L, 12L)
        doReturn(null).whenever(tenantService).findByIdOrNull(1L)

        assertFailsWith<IllegalStateException> { service.of(20L, 12L) }
    }

    @Test
    fun `a stored row without a tenant fails`() {
        doReturn(
            AgentConversationEntity(
                id = 1L,
                tenantId = null,
                agentId = 20L,
                mandateId = 12L,
                subject = "s",
            ),
        ).whenever(dao).findByAgentIdAndMandateId(20L, 12L)

        assertFailsWith<IllegalStateException> { service.of(20L, 12L) }
    }
}
