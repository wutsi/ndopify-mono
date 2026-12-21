package com.wutsi.ndopify.match.server.bot

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.verifyNoMoreInteractions
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.bot.ListingTelegramLabels
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantService
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class MatchInterestBotletTest {
    private val tenantService = mock<TenantService>()
    private val locationService = mock<LocationService>()
    private val client = mock<TelegramClient>()
    private val labels = ListingTelegramLabels(locationService)
    private val botlet = MatchInterestBotlet(tenantService, labels, client)

    private val tenant = TenantEntity(
        id = 1L,
        partnerCentralUrl = "https://partner.ndopify.com/",
        currencyCode = "XAF",
        monetaryFormat = "#,###,##0 FCFA",
    )
    private val agent = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible"),
    )
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, firstName = "Ray", lastName = "Sponsible"),
    )
    private val mandate = MandateEntity(id = 5L, tenantId = 1L)
    private val listing = ListingEntity(
        id = 101L,
        title = "Nice apartment",
        neighborhoodId = 1001L,
        price = 150000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
    )
    private val match = MatchEntity(id = 1L, tenantId = 1L, mandate = mandate, listing = listing, agentId = 20L)

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn(LocationEntity(id = 1001L, name = "Bastos")).whenever(locationService).findByIdOrNull(1001L)
    }

    @Test
    fun `AC7 - the nudge is sent as a plain text message, never a photo`() {
        botlet.send(listOf(match), customer, agent, 1000L)

        verify(client).sendMessage(eq(1000L), any(), any(), any())
        verifyNoMoreInteractions(client)
    }

    @Test
    fun `AC7 - one listing sends the event line then the property line`() {
        botlet.send(listOf(match), customer, agent, 1000L)

        val text = argumentCaptor<String>()
        val buttons = argumentCaptor<List<TelegramButton>>()
        verify(client).sendMessage(eq(1000L), text.capture(), buttons.capture(), any())
        assertEquals(
            "👀 Ray Sponsible s'intéresse à une annonce\nNice apartment - 150K/mois",
            text.firstValue,
        )
        assertEquals(
            listOf(TelegramButton("Voir le mandat", url = "https://partner.ndopify.com/mandates/5")),
            buttons.firstValue,
        )
    }

    @Test
    fun `AC2 - every liked listing of the search is listed in one message`() {
        val studio = listing.copy(id = 102L, title = "Studio", price = 75000)
        val second = match.copy(id = 2L, listing = studio)

        botlet.send(listOf(match, second), customer, agent, 1000L)

        val text = argumentCaptor<String>()
        verify(client).sendMessage(eq(1000L), text.capture(), any(), any())
        assertEquals(
            "👀 Ray Sponsible s'intéresse à 2 annonces\nNice apartment - 150K/mois\nStudio - 75K/mois",
            text.firstValue,
        )
    }

    @Test
    fun `a sale listing is named by its property line alone`() {
        val sale = listing.copy(listingType = ListingType.SALE, pricePeriodicityType = PeriodicityType.NONE)

        botlet.send(listOf(match.copy(listing = sale)), customer, agent, 1000L)

        val text = argumentCaptor<String>()
        verify(client).sendMessage(eq(1000L), text.capture(), any(), any())
        assertEquals(
            "👀 Ray Sponsible s'intéresse à une annonce\nNice apartment - 150K",
            text.firstValue,
        )
        listOf("location", "loyer", "logement").forEach { word ->
            assertFalse(text.firstValue.lowercase().contains(word), "no '$word' in a sale message")
        }
    }

    @Test
    fun `a blank title falls back to the usage and the neighbourhood`() {
        val withoutTitle = listing.copy(title = null)

        botlet.send(listOf(match.copy(listing = withoutTitle)), customer, agent, 1000L)

        val text = argumentCaptor<String>()
        verify(client).sendMessage(eq(1000L), text.capture(), any(), any())
        assertEquals(
            "👀 Ray Sponsible s'intéresse à une annonce\nBien à louer (Bastos) - 150K/mois",
            text.firstValue,
        )
    }

    @Test
    fun `AC7 - a customer with a WhatsApp number gets the contact button after the mandate`() {
        botlet.send(listOf(match), customer.copy(whatsappNumber = "+237600000001"), agent, 1000L)

        verify(client).sendMessage(
            eq(1000L),
            any(),
            eq(
                listOf(
                    TelegramButton("Voir le mandat", url = "https://partner.ndopify.com/mandates/5"),
                    TelegramButton("Contacter sur WhatsApp", url = "https://wa.me/237600000001"),
                ),
            ),
            any(),
        )
    }

    @Test
    fun `no WhatsApp number, no WhatsApp button`() {
        botlet.send(listOf(match), customer, agent, 1000L)

        verify(client).sendMessage(
            eq(1000L),
            any(),
            eq(listOf(TelegramButton("Voir le mandat", url = "https://partner.ndopify.com/mandates/5"))),
            any(),
        )
    }

    @Test
    fun `no partner central, only the WhatsApp button`() {
        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantService).findById(1L)

        botlet.send(listOf(match), customer.copy(whatsappNumber = "+237600000001"), agent, 1000L)

        verify(client).sendMessage(
            eq(1000L),
            any(),
            eq(listOf(TelegramButton("Contacter sur WhatsApp", url = "https://wa.me/237600000001"))),
            any(),
        )
    }
}
