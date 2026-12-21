package com.wutsi.ndopify.offer.server.bot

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
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.domain.OfferEntity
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

/** B's Telegram message: the buyer, the number and the property; never a figure nor the buyer's contact. */
class OfferForwardedBotletTest {
    private val tenantService = mock<TenantService>()
    private val locationService = mock<LocationService>()
    private val client = mock<TelegramClient>()
    private val labels = ListingTelegramLabels(locationService)
    private val botlet = OfferForwardedBotlet(tenantService, labels, client)

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        partnerCentralUrl = "https://partner.ndopify.com/",
        currencyCode = "XAF",
        monetaryFormat = "#,###,##0 FCFA",
    )
    private val listing = ListingEntity(
        id = 120L,
        mandate = MandateEntity(id = 20L, customerId = 11L, agentId = 30L),
        title = "Synthetic apartment 120",
        listingType = ListingType.RENTAL,
        price = 180000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
    )
    private val offer = OfferEntity(
        id = 6001L,
        tenantId = 1L,
        mandate = MandateEntity(id = 1L, customerId = 10L, agentId = 20L),
        listing = listing,
        number = "OFF-2026-000200",
        status = OfferStatus.WITH_AGENT,
        price = 150000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        comment = "Offre synthetique",
    )
    private val buyer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, firstName = "Synthetic", lastName = "Customer"),
        whatsappNumber = "+237600000001",
    )
    private val agent = AgentEntity(id = 30L, party = PartyEntity(id = 300L, firstName = "John", lastName = "Doe"))

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
    }

    @Test
    fun `AC1 - the forwarded offer is sent as a plain text message, never a photo`() {
        botlet.send(offer, buyer, agent, 1000L)

        verify(client).sendMessage(eq(1000L), any(), any(), any())
        verifyNoMoreInteractions(client)
    }

    @Test
    fun `AC3 - forwarded offer sends event, property and optional owner line`() {
        botlet.send(offer, buyer, agent, 1000L)

        assertEquals(
            "📥 Synthetic Customer a signé l'offre n° OFF-2026-000200\nSynthetic apartment 120",
            text(),
        )
        assertEquals(
            listOf(TelegramButton("Voir l'offre", url = "https://partner.ndopify.com/mandates/20/offers-received/6001")),
            buttons(),
        )
    }

    @Test
    fun `a transmitted offer says so`() {
        botlet.send(offer, buyer, agent, 1000L, toOwner = true)

        assertEquals(
            "📥 Synthetic Customer a signé l'offre n° OFF-2026-000200\nSynthetic apartment 120\n" +
                "Elle a été transmise au propriétaire.",
            text(),
        )
    }

    @Test
    fun `the fallback keeps the default two-line text`() {
        botlet.send(offer, buyer, agent, 1000L, toOwner = false)

        assertEquals(
            "📥 Synthetic Customer a signé l'offre n° OFF-2026-000200\nSynthetic apartment 120",
            text(),
        )
    }

    @Test
    fun `no figure nor contact`() {
        botlet.send(offer, buyer, agent, 1000L)

        listOf("150", "180", "K/mois", "FCFA", "Offre synthetique", "+237").forEach { word ->
            assertFalse(text().contains(word), "no '$word' in the message")
        }
    }

    @Test
    fun `no partner central - no button`() {
        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantService).findById(1L)

        botlet.send(offer, buyer, agent, 1000L)

        assertEquals(emptyList(), buttons())
    }

    private fun text(): String {
        val captor = argumentCaptor<String>()
        verify(client).sendMessage(eq(1000L), captor.capture(), any(), any())
        return captor.firstValue
    }

    private fun buttons(): List<TelegramButton> {
        val captor = argumentCaptor<List<TelegramButton>>()
        verify(client).sendMessage(eq(1000L), any(), captor.capture(), any())
        return captor.firstValue
    }
}
