package com.wutsi.ndopify.offer.server.bot

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.verifyNoMoreInteractions
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.listing.server.bot.ListingTelegramLabels
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.domain.OfferAnswerSide
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.event.OfferAnswerOutcome
import com.wutsi.ndopify.offer.server.event.OfferAnsweredOutcome
import com.wutsi.ndopify.offer.server.event.OfferOwnerOutcome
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

/** The agent's Telegram message: the outcome, the offer's number and the property, never a figure nor a contact. */
class OfferAnsweredBotletTest {
    private val tenantService = mock<TenantService>()
    private val locationService = mock<LocationService>()
    private val client = mock<TelegramClient>()
    private val labels = ListingTelegramLabels(locationService)
    private val botlet = OfferAnsweredBotlet(tenantService, labels, client)

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        partnerCentralUrl = "https://partner.ndopify.com/",
        currencyCode = "XAF",
        monetaryFormat = "#,###,##0 FCFA",
    )
    private val listing = ListingEntity(
        id = 107L,
        mandate = MandateEntity(id = 20L),
        title = "Small apartment",
        listingType = ListingType.RENTAL,
        propertyType = PropertyType.APARTMENT,
        cityId = 2370201L,
        price = 180000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
    )
    private val offer = OfferEntity(
        id = 5001L,
        tenantId = 1L,
        mandate = MandateEntity(id = 1L, customerId = 10L, agentId = 20L),
        listing = listing,
        number = "OFF-2026-000100",
        status = OfferStatus.BUYER_SIGNED,
        price = 150000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        comment = "Offre synthetique",
    )
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, firstName = "Ray", lastName = "Sponsible"),
        whatsappNumber = "+237600000001",
    )
    private val agent = AgentEntity(id = 20L, party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible"))
    private val listingAgent = AgentEntity(id = 30L, party = PartyEntity(id = 300L, firstName = "John", lastName = "Doe"))

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn(LocationEntity(id = 2370201L, name = "Yaounde")).whenever(locationService).findByIdOrNull(2370201L)
    }

    @Test
    fun `AC1 - the offer answer is sent as a plain text message, never a photo`() {
        botlet.send(offer, OfferAnswerOutcome.SIGNED, customer, agent, 1000L)

        verify(client).sendMessage(eq(1000L), any(), any(), any())
        verifyNoMoreInteractions(client)
    }

    @Test
    fun `AC1 - a signature`() {
        botlet.send(offer, OfferAnswerOutcome.SIGNED, customer, agent, 1000L)

        assertEquals("✅ Ray Sponsible a signé l'offre n° OFF-2026-000100\nSmall apartment", text())
        assertEquals(
            listOf(
                TelegramButton("Voir l'offre", url = "https://partner.ndopify.com/offers/5001"),
                TelegramButton("Contacter sur WhatsApp", url = "https://wa.me/237600000001"),
            ),
            buttons(),
        )
    }

    @Test
    fun `a refusal - never the buyer's comment`() {
        botlet.send(offer, OfferAnswerOutcome.REFUSED, customer, agent, 1000L)

        assertEquals("❌ Ray Sponsible a refusé l'offre n° OFF-2026-000100\nSmall apartment", text())
    }

    @Test
    fun `an expiry`() {
        botlet.send(offer, OfferAnswerOutcome.EXPIRED, customer, agent, 1000L)

        assertEquals(
            "⌛ Ray Sponsible n'a pas répondu à temps à l'offre n° OFF-2026-000100\nSmall apartment",
            text(),
        )
    }

    @Test
    fun `an owner approval to the search agent`() {
        botlet.send(offer, OfferOwnerOutcome.OWNER_APPROVED, customer, agent, 1000L)

        assertEquals("✅ Le propriétaire a accepté l'offre n° OFF-2026-000100\nSmall apartment", text())
        // No WhatsApp button: A does not contact the owner on the phone
        assertEquals(
            listOf(TelegramButton("Voir l'offre", url = "https://partner.ndopify.com/offers/5001")),
            buttons(),
        )
    }

    @Test
    fun `a relayed refusal to the search agent`() {
        botlet.send(offer, OfferOwnerOutcome.OWNER_REFUSED, customer, agent, 1000L, relayed = true)

        assertEquals(
            "❌ Le propriétaire a refusé l'offre n° OFF-2026-000100\nSmall apartment\n" +
                "(refus relayé par l'agent du bien)",
            text(),
        )
    }

    @Test
    fun `an owner approval to the listing agent links his received offers`() {
        botlet.send(offer, OfferOwnerOutcome.OWNER_APPROVED, customer, listingAgent, 1000L, OfferAnswerSide.LISTING)

        assertEquals("✅ Votre client a accepté l'offre n° OFF-2026-000100\nSmall apartment", text())
        assertEquals(
            listOf(
                TelegramButton(
                    "Voir l'offre",
                    url = "https://partner.ndopify.com/mandates/20/offers-received/5001",
                ),
            ),
            buttons(),
        )
    }

    @Test
    fun `an owner refusal to the listing agent`() {
        botlet.send(offer, OfferOwnerOutcome.OWNER_REFUSED, customer, listingAgent, 1000L, OfferAnswerSide.LISTING)

        assertEquals("❌ Votre client a refusé l'offre n° OFF-2026-000100\nSmall apartment", text())
    }

    @Test
    fun `the owner's expiry`() {
        botlet.send(offer, OfferOwnerOutcome.OWNER_EXPIRED, customer, agent, 1000L)

        assertEquals(
            "⌛ Le propriétaire n'a pas répondu à temps à l'offre n° OFF-2026-000100\nSmall apartment",
            text(),
        )
    }

    @Test
    fun `AC4 - the listing-side owner expiry names the client`() {
        botlet.send(offer, OfferOwnerOutcome.OWNER_EXPIRED, customer, listingAgent, 1000L, OfferAnswerSide.LISTING)

        assertEquals(
            "⌛ Votre client n'a pas répondu à temps à l'offre n° OFF-2026-000100\nSmall apartment",
            text(),
        )
    }

    @Test
    fun `no figure nor comment`() {
        val outcomes: List<OfferAnsweredOutcome> = OfferAnswerOutcome.entries + OfferOwnerOutcome.entries
        outcomes.forEach { outcome ->
            botlet.send(offer, outcome, customer, agent, 1000L)
        }

        val captor = argumentCaptor<String>()
        verify(client, times(outcomes.size)).sendMessage(eq(1000L), captor.capture(), any(), any())
        captor.allValues.forEach { message ->
            listOf("150", "180", "K/mois", "FCFA", "Offre synthetique", "+237").forEach { word ->
                assertFalse(message.contains(word), "no '$word' in: $message")
            }
        }
        // An owner outcome never names the buyer
        captor.allValues.filter { message -> message.contains("propriétaire") }.forEach { message ->
            assertFalse(message.contains("Ray Sponsible"), "no buyer name in: $message")
        }
    }

    @Test
    fun `a blank title falls back to the property's type and city`() {
        botlet.send(offer.copy(listing = listing.copy(title = " ")), OfferAnswerOutcome.SIGNED, customer, agent, 1000L)

        assertEquals(
            "✅ Ray Sponsible a signé l'offre n° OFF-2026-000100\nAppartement à louer, Yaounde",
            text(),
        )
    }

    @Test
    fun `no WhatsApp number nor partner central - no button`() {
        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantService).findById(1L)

        botlet.send(offer, OfferAnswerOutcome.SIGNED, customer.copy(whatsappNumber = " "), agent, 1000L)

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
