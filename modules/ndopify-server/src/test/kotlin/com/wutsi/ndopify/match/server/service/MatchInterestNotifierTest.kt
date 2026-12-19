package com.wutsi.ndopify.match.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.match.server.bot.MatchInterestBotlet
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.match.server.mail.MatchInterestMailet
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.telegram.TelegramException
import org.mockito.Mockito.verifyNoInteractions
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MatchInterestNotifierTest {
    private val botlet = mock<MatchInterestBotlet>()
    private val mailet = mock<MatchInterestMailet>()
    private val telegramService = mock<AgentTelegramService>()
    private val notifier = MatchInterestNotifier(botlet, mailet, telegramService)

    private val customer = CustomerEntity(id = 10L, party = PartyEntity(firstName = "Ray", lastName = "Sponsible"))
    private val agent = AgentEntity(
        id = 20L,
        party = PartyEntity(firstName = "Kim", lastName = "Possible", email = "kim.possible@gmail.com"),
    )
    private val mandate = MandateEntity(id = 1L, tenantId = 1L, agentId = 20L)
    private val match = MatchEntity(
        id = 1L,
        tenantId = 1L,
        mandate = mandate,
        listing = ListingEntity(id = 101L),
        agentId = 20L,
    )
    private val secondMatch = MatchEntity(
        id = 2L,
        tenantId = 1L,
        mandate = mandate,
        listing = ListingEntity(id = 102L),
        agentId = 20L,
    )
    private val matches = listOf(match, secondMatch)

    @Test
    fun `AC7 - sends over Telegram when the agent is linked`() {
        doReturn(99L).whenever(telegramService).chatId(20L)

        assertTrue(notifier.send(matches, customer, agent))

        verify(botlet).send(matches, customer, agent, 99L)
        verifyNoInteractions(mailet)
    }

    @Test
    fun `AC7 - e-mails an agent without a chat`() {
        doReturn(null).whenever(telegramService).chatId(20L)

        assertTrue(notifier.send(matches, customer, agent))

        verify(mailet).send(matches, customer, agent)
        verifyNoInteractions(botlet)
    }

    @Test
    fun `AC7 - falls back to the e-mail when Telegram fails`() {
        doReturn(99L).whenever(telegramService).chatId(20L)
        doThrow(TelegramException("Forbidden: bot was blocked by the user"))
            .whenever(botlet).send(matches, customer, agent, 99L)

        assertTrue(notifier.send(matches, customer, agent))

        verify(mailet).send(matches, customer, agent)
    }

    @Test
    fun `AC4 - an agent with no chat and no e-mail has no channel`() {
        doReturn(null).whenever(telegramService).chatId(20L)
        val unreachable = agent.copy(party = agent.party.copy(email = ""))

        assertFalse(notifier.send(matches, customer, unreachable))

        verifyNoInteractions(botlet, mailet)
    }

    @Test
    fun `AC4 - Telegram failing with no e-mail leaves no channel`() {
        doReturn(99L).whenever(telegramService).chatId(20L)
        val unreachable = agent.copy(party = agent.party.copy(email = " "))
        doThrow(RuntimeException("down"))
            .whenever(botlet).send(eq(matches), eq(customer), any(), eq(99L))

        assertFalse(notifier.send(matches, customer, unreachable))

        verify(mailet, never()).send(any(), any(), any())
    }

    @Test
    fun `AC4 - a failed e-mail fallback throws so the nudge retries`() {
        doReturn(null).whenever(telegramService).chatId(20L)
        doThrow(RuntimeException("SMTP down")).whenever(mailet).send(matches, customer, agent)

        assertFailsWith<RuntimeException> { notifier.send(matches, customer, agent) }
    }
}
