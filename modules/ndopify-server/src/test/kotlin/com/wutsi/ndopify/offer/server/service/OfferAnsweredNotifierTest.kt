package com.wutsi.ndopify.offer.server.service

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.verifyNoMoreInteractions
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.offer.server.bot.OfferAnsweredBotlet
import com.wutsi.ndopify.offer.server.domain.OfferAnswerSide
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.event.OfferAnswerOutcome
import com.wutsi.ndopify.offer.server.event.OfferOwnerOutcome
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

    private val searchAgent = AgentEntity(id = 20L, party = PartyEntity(firstName = "Kim", lastName = "Possible"))
    private val listingAgent = AgentEntity(id = 30L, party = PartyEntity(firstName = "John", lastName = "Doe"))
    private val listing = ListingEntity(id = 120L, mandate = MandateEntity(id = 20L), agent = listingAgent)
    private val offer = OfferEntity(
        id = 6006L,
        mandate = MandateEntity(id = 1L, customerId = 10L, agentId = 20L),
        listing = listing,
    )
    private val customer = CustomerEntity(id = 10L)

    @BeforeTest
    fun setUp() {
        doReturn(searchAgent).whenever(agentService).findByIdOrNull(20L)
        doReturn(customer).whenever(customerService).findById(10L)
    }

    @Test
    fun `a buyer outcome is e-mailed to the search agent`() {
        doReturn(null).whenever(telegramService).chatId(20L)

        assertTrue(notifier.send(offer, OfferAnswerOutcome.SIGNED))

        verify(mailet).send(offer, OfferAnswerOutcome.SIGNED, customer, searchAgent, OfferAnswerSide.SEARCH, false)
        verifyNoInteractions(botlet)
        verifyNoMoreInteractions(mailet)
    }

    @Test
    fun `a buyer outcome is messaged to the search agent`() {
        doReturn(1000L).whenever(telegramService).chatId(20L)

        assertTrue(notifier.send(offer, OfferAnswerOutcome.REFUSED))

        verify(botlet).send(
            offer,
            OfferAnswerOutcome.REFUSED,
            customer,
            searchAgent,
            1000L,
            OfferAnswerSide.SEARCH,
            false,
        )
        verifyNoInteractions(mailet)
    }

    @Test
    fun `a failed Telegram send falls back to the e-mail`() {
        doReturn(1000L).whenever(telegramService).chatId(20L)
        doThrow(TelegramException("Forbidden: bot was blocked by the user"))
            .whenever(botlet).send(
                offer,
                OfferAnswerOutcome.EXPIRED,
                customer,
                searchAgent,
                1000L,
                OfferAnswerSide.SEARCH,
                false,
            )

        assertTrue(notifier.send(offer, OfferAnswerOutcome.EXPIRED))

        verify(mailet).send(offer, OfferAnswerOutcome.EXPIRED, customer, searchAgent, OfferAnswerSide.SEARCH, false)
    }

    @Test
    fun `an owner approval goes to both agents`() {
        doReturn(null).whenever(telegramService).chatId(20L)
        doReturn(null).whenever(telegramService).chatId(30L)

        assertTrue(notifier.send(offer, OfferOwnerOutcome.OWNER_APPROVED))

        verify(mailet).send(
            offer,
            OfferOwnerOutcome.OWNER_APPROVED,
            customer,
            searchAgent,
            OfferAnswerSide.SEARCH,
            false,
        )
        verify(mailet).send(
            offer,
            OfferOwnerOutcome.OWNER_APPROVED,
            customer,
            listingAgent,
            OfferAnswerSide.LISTING,
            false,
        )
    }

    @Test
    fun `the owner's expiry goes to both agents`() {
        doReturn(null).whenever(telegramService).chatId(20L)
        doReturn(null).whenever(telegramService).chatId(30L)

        assertTrue(notifier.send(offer, OfferOwnerOutcome.OWNER_EXPIRED))

        verify(mailet).send(
            offer,
            OfferOwnerOutcome.OWNER_EXPIRED,
            customer,
            searchAgent,
            OfferAnswerSide.SEARCH,
            false,
        )
        verify(mailet).send(
            offer,
            OfferOwnerOutcome.OWNER_EXPIRED,
            customer,
            listingAgent,
            OfferAnswerSide.LISTING,
            false,
        )
    }

    @Test
    fun `an owner refusal goes to both agents`() {
        doReturn(null).whenever(telegramService).chatId(20L)
        doReturn(null).whenever(telegramService).chatId(30L)

        assertTrue(notifier.send(offer, OfferOwnerOutcome.OWNER_REFUSED))

        verify(mailet).send(
            offer,
            OfferOwnerOutcome.OWNER_REFUSED,
            customer,
            searchAgent,
            OfferAnswerSide.SEARCH,
            false,
        )
        verify(mailet).send(
            offer,
            OfferOwnerOutcome.OWNER_REFUSED,
            customer,
            listingAgent,
            OfferAnswerSide.LISTING,
            false,
        )
    }

    @Test
    fun `an owner outcome takes each agent's own channel`() {
        doReturn(1000L).whenever(telegramService).chatId(20L)
        doReturn(null).whenever(telegramService).chatId(30L)

        assertTrue(notifier.send(offer, OfferOwnerOutcome.OWNER_APPROVED))

        verify(botlet).send(
            offer,
            OfferOwnerOutcome.OWNER_APPROVED,
            customer,
            searchAgent,
            1000L,
            OfferAnswerSide.SEARCH,
            false,
        )
        verify(mailet).send(
            offer,
            OfferOwnerOutcome.OWNER_APPROVED,
            customer,
            listingAgent,
            OfferAnswerSide.LISTING,
            false,
        )
    }

    @Test
    fun `a relayed refusal goes to the search agent only`() {
        doReturn(null).whenever(telegramService).chatId(20L)

        assertTrue(notifier.send(offer, OfferOwnerOutcome.OWNER_REFUSED, relayed = true))

        verify(mailet).send(
            offer,
            OfferOwnerOutcome.OWNER_REFUSED,
            customer,
            searchAgent,
            OfferAnswerSide.SEARCH,
            true,
        )
        verifyNoMoreInteractions(mailet)
    }

    @Test
    fun `the same agent on both sides is told once`() {
        val both = offer.copy(listing = listing.copy(agent = searchAgent))
        doReturn(null).whenever(telegramService).chatId(20L)

        assertTrue(notifier.send(both, OfferOwnerOutcome.OWNER_APPROVED))

        verify(mailet).send(
            both,
            OfferOwnerOutcome.OWNER_APPROVED,
            customer,
            searchAgent,
            OfferAnswerSide.SEARCH,
            false,
        )
        verifyNoMoreInteractions(mailet)
    }

    @Test
    fun `a mandate without agent - the owner's agent hears it`() {
        val unassigned = offer.copy(mandate = MandateEntity(id = 1L, customerId = 10L, agentId = null))
        doReturn(null).whenever(telegramService).chatId(30L)

        assertTrue(notifier.send(unassigned, OfferOwnerOutcome.OWNER_APPROVED))

        verify(mailet).send(
            unassigned,
            OfferOwnerOutcome.OWNER_APPROVED,
            customer,
            listingAgent,
            OfferAnswerSide.LISTING,
            false,
        )
    }

    @Test
    fun `a mandate without agent - nobody to tell a buyer outcome`() {
        doReturn(null).whenever(agentService).findByIdOrNull(20L)

        assertFalse(notifier.send(offer, OfferAnswerOutcome.SIGNED))

        verifyNoInteractions(botlet, mailet, telegramService)
    }
}
