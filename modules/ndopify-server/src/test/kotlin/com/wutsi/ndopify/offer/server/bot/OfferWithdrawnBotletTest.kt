package com.wutsi.ndopify.offer.server.bot

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.bot.ListingTelegramLabels
import com.wutsi.ndopify.listing.server.bot.ListingTelegramSender
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.service.LocationService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** B's Telegram message when the buyer's agent withdraws the offer: the number and the property; no figure. */
class OfferWithdrawnBotletTest {
    private val locationService = mock<LocationService>()
    private val sender = mock<ListingTelegramSender>()
    private val labels = ListingTelegramLabels(locationService)
    private val botlet = OfferWithdrawnBotlet(labels, sender)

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
    fun `names the offer and the property, and says B has nothing left to do`() {
        botlet.send(offer, agent, 1000L)

        assertEquals(
            "↩️ L'agent de l'acheteur a retiré l'offre n° OFF-2026-000200 : Synthetic apartment 120. " +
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
        verify(sender).send(eq(1000L), eq(listing), captor.capture(), any())
        return captor.firstValue
    }

    private fun buttons(): List<TelegramButton> {
        val captor = argumentCaptor<List<TelegramButton>>()
        verify(sender).send(eq(1000L), eq(listing), any(), captor.capture())
        return captor.firstValue
    }
}
