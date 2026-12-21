package com.wutsi.ndopify.match.server.bot

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.bot.ListingTelegramLabels
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantService
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class MatchAutoProposedBotletTest {
    private val tenantService = mock<TenantService>()
    private val locationService = mock<LocationService>()
    private val client = mock<TelegramClient>()
    private val labels = ListingTelegramLabels(locationService)
    private val botlet = MatchAutoProposedBotlet(tenantService, labels, client)

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        partnerCentralUrl = "https://partner.ndopify.com/",
        currencyCode = "XAF",
        monetaryFormat = "#,###,##0 FCFA",
    )
    private val mandate = MandateEntity(
        id = 1L,
        tenantId = 1L,
        customerId = 10L,
        agentId = 20L,
        mandateType = MandateType.SEARCH,
    )
    private val listing = ListingEntity(
        id = 101L,
        title = "Apartment A",
        price = 150000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
    )
    private val matches = listOf(
        match(id = 2L, listing = listing, score = 0.9),
        match(id = 3L, listing = listing.copy(id = 102L, title = "Apartment B"), score = 0.8),
        match(id = 4L, listing = listing.copy(id = 103L, title = "Apartment C"), score = 0.7),
    )
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, firstName = "Ray", lastName = "Sponsible"),
        whatsappNumber = "+237690000000",
    )
    private val agent = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible"),
    )

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
    }

    @Test
    fun `AC1 - one message names the customer and every property, with WhatsApp last`() {
        botlet.send(matches, customer, agent, 123L)

        val text = argumentCaptor<String>()
        val buttons = argumentCaptor<List<TelegramButton>>()
        verify(client).sendMessage(eq(123L), text.capture(), buttons.capture(), any())
        assertEquals(
            listOf(
                "📨 3 biens de votre portefeuille ont été proposés à Ray Sponsible :",
                "Apartment A - 150K/mois",
                "Apartment B - 150K/mois",
                "Apartment C - 150K/mois",
            ).joinToString("\n"),
            text.firstValue,
        )
        assertEquals(listOf("Voir le mandat", "Contacter sur WhatsApp"), buttons.firstValue.map { it.text })
        assertEquals("https://partner.ndopify.com/mandates/1", buttons.firstValue.first().url)
        assertEquals("https://wa.me/237690000000", buttons.firstValue.last().url)
    }

    @Test
    fun `one proposal is phrased in the singular`() {
        botlet.send(matches.take(1), customer, agent, 123L)

        assertEquals(
            listOf(
                "📨 1 bien de votre portefeuille a été proposé à Ray Sponsible :",
                "Apartment A - 150K/mois",
            ).joinToString("\n"),
            text(),
        )
    }

    @Test
    fun `a customer without a WhatsApp number leaves no WhatsApp button`() {
        botlet.send(matches, customer.copy(whatsappNumber = null), agent, 123L)

        assertEquals(listOf("Voir le mandat"), buttons().map { it.text })
        assertFalse(buttons().any { it.url?.startsWith("https://wa.me") == true })
    }

    @Test
    fun `a tenant without Partner Central gets no mandate button`() {
        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantService).findById(1L)

        botlet.send(matches, customer, agent, 123L)

        assertEquals(listOf("Contacter sur WhatsApp"), buttons().map { it.text })
        assertFalse(buttons().any { it.url?.contains("/mandates/") == true })
    }

    private fun match(id: Long, listing: ListingEntity, score: Double) = MatchEntity(
        id = id,
        tenantId = 1L,
        mandate = mandate,
        listing = listing,
        agentId = 20L,
        score = score,
        rankingScore = score,
    )

    private fun text(): String {
        val text = argumentCaptor<String>()
        verify(client).sendMessage(eq(123L), text.capture(), any(), any())
        return text.firstValue
    }

    private fun buttons(): List<TelegramButton> {
        val buttons = argumentCaptor<List<TelegramButton>>()
        verify(client).sendMessage(eq(123L), any(), buttons.capture(), any())
        return buttons.firstValue
    }
}
