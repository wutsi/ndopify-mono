package com.wutsi.ndopify.match.server.service

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.match.server.bot.MatchAutoProposedBotlet
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.match.server.mail.MatchAutoProposedMailet
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.telegram.TelegramException
import org.mockito.Mockito.verifyNoInteractions
import kotlin.test.Test

class MatchAutoProposedNotifierTest {
    private val botlet = mock<MatchAutoProposedBotlet>()
    private val mailet = mock<MatchAutoProposedMailet>()
    private val telegramService = mock<AgentTelegramService>()
    private val notifier = MatchAutoProposedNotifier(botlet, mailet, telegramService)

    private val matches = listOf(MatchEntity(id = 2L, agentId = 20L))
    private val customer = CustomerEntity(id = 10L)
    private val agent = AgentEntity(id = 20L, party = PartyEntity(firstName = "Kim", lastName = "Possible"))

    @Test
    fun `a linked agent is messaged on Telegram`() {
        doReturn(123L).whenever(telegramService).chatId(20L)

        notifier.send(matches, customer, agent)

        verify(botlet).send(matches, customer, agent, 123L)
        verifyNoInteractions(mailet)
    }

    @Test
    fun `an agent without a chat is e-mailed`() {
        doReturn(null).whenever(telegramService).chatId(20L)

        notifier.send(matches, customer, agent)

        verify(mailet).send(matches, customer, agent)
    }

    @Test
    fun `a failed Telegram message falls back to the e-mail`() {
        doReturn(123L).whenever(telegramService).chatId(20L)
        doThrow(TelegramException("blocked")).whenever(botlet).send(matches, customer, agent, 123L)

        notifier.send(matches, customer, agent)

        verify(mailet).send(matches, customer, agent)
    }
}
