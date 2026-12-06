package com.wutsi.ndopify.offer.server.service

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.offer.server.bot.OfferAnsweredBotlet
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.event.OfferAnswerOutcome
import com.wutsi.ndopify.offer.server.mail.OfferAnsweredMailet
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.telegram.TelegramException
import org.mockito.Mockito.verifyNoInteractions
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OfferAnsweredNotifierTest {
    private val botlet = mock<OfferAnsweredBotlet>()
    private val mailet = mock<OfferAnsweredMailet>()
    private val telegramService = mock<AgentTelegramService>()
    private val agentService = mock<AgentService>()
    private val customerService = mock<CustomerService>()
    private val notifier = OfferAnsweredNotifier(botlet, mailet, telegramService, agentService, customerService)

    private val offer = OfferEntity(id = 5001L, mandate = MandateEntity(id = 1L, customerId = 10L, agentId = 20L))
    private val customer = CustomerEntity(id = 10L)
    private val agent = AgentEntity(id = 20L, party = PartyEntity(firstName = "Kim", lastName = "Possible"))

    @BeforeTest
    fun setUp() {
        doReturn(agent).whenever(agentService).findByIdOrNull(20L)
        doReturn(customer).whenever(customerService).findById(10L)
    }

    @Test
    fun `an unlinked agent is e-mailed, Telegram is not called`() {
        doReturn(null).whenever(telegramService).chatId(20L)

        assertTrue(notifier.send(offer, OfferAnswerOutcome.SIGNED))

        verify(mailet).send(offer, OfferAnswerOutcome.SIGNED, customer, agent)
        verifyNoInteractions(botlet)
    }

    @Test
    fun `a linked agent is messaged, not e-mailed`() {
        doReturn(1000L).whenever(telegramService).chatId(20L)

        assertTrue(notifier.send(offer, OfferAnswerOutcome.REFUSED))

        verify(botlet).send(offer, OfferAnswerOutcome.REFUSED, customer, agent, 1000L)
        verifyNoInteractions(mailet)
    }

    @Test
    fun `a failed Telegram send falls back to the e-mail`() {
        doReturn(1000L).whenever(telegramService).chatId(20L)
        doThrow(TelegramException("Forbidden: bot was blocked by the user"))
            .whenever(botlet).send(offer, OfferAnswerOutcome.EXPIRED, customer, agent, 1000L)

        assertTrue(notifier.send(offer, OfferAnswerOutcome.EXPIRED))

        verify(mailet).send(offer, OfferAnswerOutcome.EXPIRED, customer, agent)
    }

    @Test
    fun `a mandate without agent - nobody to tell`() {
        doReturn(null).whenever(agentService).findByIdOrNull(20L)

        assertFalse(notifier.send(offer, OfferAnswerOutcome.SIGNED))

        verifyNoInteractions(botlet, mailet, telegramService)
    }
}
