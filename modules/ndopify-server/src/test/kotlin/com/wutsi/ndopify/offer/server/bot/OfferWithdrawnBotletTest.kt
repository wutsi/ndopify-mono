package com.wutsi.ndopify.offer.server.bot

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.verifyNoMoreInteractions
import com.wutsi.ndopify.agent.server.domain.AgentEntity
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
import com.wutsi.ndopify.refdata.server.service.LocationService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** B's Telegram message when the buyer's agent withdraws the offer: the number and the property; no figure. */
class OfferWithdrawnBotletTest {
    private val locationService = mock<LocationService>()
    private val client = mock<TelegramClient>()
    private val labels = ListingTelegramLabels(locationService)
    private val botlet = OfferWithdrawnBotlet(labels, client)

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
        status = OfferStatus.WITHDRAWN,
        price = 150000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        comment = "Offre synthetique",
    )
    private val agent = AgentEntity(id = 30L, party = PartyEntity(id = 300L, firstName = "John", lastName = "Doe"))

    @Test
    fun `AC1 - the withdrawn offer is sent as a plain text message, never a photo`() {
        botlet.send(offer, agent, 1000L)

        verify(client).sendMessage(eq(1000L), any(), any(), any())
        verifyNoMoreInteractions(client)
    }

    @Test
    fun `AC3 - withdrawn offer sends event, property and next-step lines`() {
        botlet.send(offer, agent, 1000L)

        assertEquals(
            "↩️ L'agent de l'acheteur a retiré l'offre n° OFF-2026-000200\nSynthetic apartment 120\n" +
                "Vous n'avez plus à la transmettre au propriétaire.",
            text(),
        )
        assertEquals(emptyList(), buttons())
    }

    @Test
    fun `no figure nor contact`() {
        botlet.send(offer, agent, 1000L)

        listOf("150", "180", "K/mois", "FCFA", "Offre synthetique", "+237", "customer@example.com").forEach { word ->
            assertFalse(text().contains(word), "no '$word' in the message")
        }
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
