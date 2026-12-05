package com.wutsi.ndopify.offer.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.mail.OfferSentMailet
import java.util.Optional
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The buyer's e-mail after the send's commit: only for an offer still awaiting him, from its agent. */
class OfferSendServiceTest {
    private val dao = mock<OfferRepository>()
    private val customerService = mock<CustomerService>()
    private val agentService = mock<AgentService>()
    private val mailet = mock<OfferSentMailet>()
    private val service = OfferSendService(
        dao = dao,
        offerService = mock(),
        mandateService = mock(),
        access = mock(),
        customerService = customerService,
        agentService = agentService,
        signerService = mock(),
        mailet = mailet,
        json = mock(),
        eventPublisher = mock(),
        clock = mock(),
        buyerTtlDays = 7,
    )

    private val customer = CustomerEntity(id = 10L)
    private val agent = AgentEntity(id = 20L)
    private val offer = OfferEntity(
        id = 5001L,
        mandate = MandateEntity(id = 1L, customerId = 10L, agentId = 20L),
        status = OfferStatus.AWAITING_BUYER,
    )

    @Test
    fun `e-mails the buyer of an offer awaiting him`() {
        doReturn(Optional.of(offer)).whenever(dao).findById(5001L)
        doReturn(customer).whenever(customerService).findById(10L)
        doReturn(agent).whenever(agentService).findByIdOrNull(20L)

        assertTrue(service.sendSentEmail(5001L))

        verify(mailet).send(offer, customer, agent)
    }

    @Test
    fun `nothing for an offer withdrawn meanwhile`() {
        doReturn(Optional.of(offer.copy(status = OfferStatus.WITHDRAWN))).whenever(dao).findById(5001L)

        assertFalse(service.sendSentEmail(5001L))

        verify(mailet, never()).send(any(), any(), any())
    }

    @Test
    fun `nothing for a mandate without agent`() {
        doReturn(Optional.of(offer.copy(mandate = offer.mandate.copy(agentId = null)))).whenever(dao).findById(5001L)

        assertFalse(service.sendSentEmail(5001L))

        verify(mailet, never()).send(any(), any(), any())
    }

    @Test
    fun `nothing for an unknown offer`() {
        doReturn(Optional.empty<OfferEntity>()).whenever(dao).findById(5001L)

        assertFalse(service.sendSentEmail(5001L))
    }
}
