package com.wutsi.ndopify.offer.server.service

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.bot.OfferForwardedBotlet
import com.wutsi.ndopify.offer.server.bot.OfferWithdrawnBotlet
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.mail.OfferForwardedMailet
import com.wutsi.ndopify.offer.server.mail.OfferWithdrawnMailet
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.telegram.TelegramException
import org.mockito.Mockito.verifyNoInteractions
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * B's notification when an offer reaches him or is withdrawn: Telegram when his chat is linked, by e-mail otherwise and
 * on any failed Telegram send. The notifier passes the offer untouched — no figure is added here.
 */
class OfferHandoffNotifierTest {
    private val botlet = mock<OfferForwardedBotlet>()
    private val mailet = mock<OfferForwardedMailet>()
    private val withdrawnBotlet = mock<OfferWithdrawnBotlet>()
    private val withdrawnMailet = mock<OfferWithdrawnMailet>()
    private val telegramService = mock<AgentTelegramService>()
    private val customerService = mock<CustomerService>()
    private val notifier = OfferHandoffNotifier(
        botlet,
        mailet,
        withdrawnBotlet,
        withdrawnMailet,
        telegramService,
        customerService,
    )

    private val agent = AgentEntity(
        id = 30L,
        party = PartyEntity(id = 300L, firstName = "John", lastName = "Doe"),
    )
    private val offer = OfferEntity(
        id = 6001L,
        tenantId = 1L,
        mandate = MandateEntity(id = 1L, customerId = 10L, agentId = 20L),
        listing = ListingEntity(id = 120L, mandate = MandateEntity(id = 20L, customerId = 11L, agentId = 30L), agent = agent),
        number = "OFF-2026-000200",
        status = OfferStatus.WITH_AGENT,
    )
    private val buyer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, firstName = "Synthetic", lastName = "Customer"),
    )

    @BeforeTest
    fun setUp() {
        doReturn(buyer).whenever(customerService).findById(10L)
    }

    @Test
    fun `an unlinked agent is e-mailed, Telegram is not called`() {
        doReturn(null).whenever(telegramService).chatId(30L)

        assertTrue(notifier.handedOff(offer, toOwner = false))

        verify(mailet).send(offer, buyer, agent, toOwner = false)
        verifyNoInteractions(botlet)
    }

    @Test
    fun `a transmitted offer e-mails the flag to an unlinked agent`() {
        doReturn(null).whenever(telegramService).chatId(30L)

        assertTrue(notifier.handedOff(offer, toOwner = true))

        verify(mailet).send(offer, buyer, agent, toOwner = true)
        verifyNoInteractions(botlet)
    }

    @Test
    fun `a linked agent is messaged, not e-mailed`() {
        doReturn(1000L).whenever(telegramService).chatId(30L)

        assertTrue(notifier.handedOff(offer, toOwner = false))

        verify(botlet).send(offer, buyer, agent, 1000L, toOwner = false)
        verifyNoInteractions(mailet)
    }

    @Test
    fun `a linked agent gets the destination flag`() {
        doReturn(1000L).whenever(telegramService).chatId(30L)

        assertTrue(notifier.handedOff(offer, toOwner = true))

        verify(botlet).send(offer, buyer, agent, 1000L, toOwner = true)
        verifyNoInteractions(mailet)
    }

    @Test
    fun `a failed Telegram send falls back to the e-mail`() {
        doReturn(1000L).whenever(telegramService).chatId(30L)
        doThrow(TelegramException("Forbidden: bot was blocked by the user"))
            .whenever(botlet).send(offer, buyer, agent, 1000L, toOwner = false)

        assertTrue(notifier.handedOff(offer, toOwner = false))

        verify(mailet).send(offer, buyer, agent, toOwner = false)
    }

    @Test
    fun `a withdrawn offer e-mails an unlinked agent`() {
        doReturn(null).whenever(telegramService).chatId(30L)

        assertTrue(notifier.withdrawn(offer))

        verify(withdrawnMailet).send(offer, agent)
        verifyNoInteractions(withdrawnBotlet)
    }

    @Test
    fun `a withdrawn offer messages a linked agent, not e-mailed`() {
        doReturn(1000L).whenever(telegramService).chatId(30L)

        assertTrue(notifier.withdrawn(offer))

        verify(withdrawnBotlet).send(offer, agent, 1000L)
        verifyNoInteractions(withdrawnMailet)
    }

    @Test
    fun `a failed Telegram withdrawal falls back to the e-mail`() {
        doReturn(1000L).whenever(telegramService).chatId(30L)
        doThrow(TelegramException("Forbidden: bot was blocked by the user"))
            .whenever(withdrawnBotlet).send(offer, agent, 1000L)

        assertTrue(notifier.withdrawn(offer))

        verify(withdrawnMailet).send(offer, agent)
    }
}
