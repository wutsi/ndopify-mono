package com.wutsi.ndopify.listing.server.bot

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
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

class ListingPublishedBotletTest {
    private val tenantService = mock<TenantService>()
    private val locationService = mock<LocationService>()
    private val sender = mock<ListingTelegramSender>()
    private val labels = ListingTelegramLabels(locationService)
    private val botlet = ListingPublishedBotlet(
        tenantService,
        labels,
        sender,
    )

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        publicPortalUrl = "https://www.ndopify.com/",
        currencyCode = "XAF",
        monetaryFormat = "#,###,##0 FCFA",
    )
    private val listing = ListingEntity(
        id = 1L,
        tenantId = 1L,
        cityId = 2370201L,
        neighborhoodId = 111L,
        title = "Appartement à louer, 3 chambres",
        price = 150000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        url = "/yaounde/bastos/listing/1/appartement-a-louer-3-chambres-yaounde-bastos",
    )
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, firstName = "Ray", lastName = "Sponsible"),
    )
    private val agent = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible"),
    )

    private val caption = "🏠 Votre annonce est publiée\nAppartement à louer, 3 chambres - 150K/mois"
    private val button = TelegramButton(
        "Voir l'annonce",
        url = "https://www.ndopify.com/yaounde/bastos/listing/1/appartement-a-louer-3-chambres-yaounde-bastos",
    )

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn(LocationEntity(id = 2370201L, name = "Yaounde")).whenever(locationService).findByIdOrNull(2370201L)
        doReturn(LocationEntity(id = 111L, name = "Bastos")).whenever(locationService).findByIdOrNull(111L)
    }

    @Test
    fun `AC3 - the publication sends the event line then the property line with its button`() {
        botlet.send(listing, customer, agent, 1000L)

        verify(sender).send(1000L, listing, caption, listOf(button))
    }

    @Test
    fun `no public page means no button`() {
        doReturn(tenant.copy(publicPortalUrl = null)).whenever(tenantService).findById(1L)

        botlet.send(listing, customer, agent, 1000L)

        verify(sender).send(1000L, listing, caption, emptyList())
    }

    @Test
    fun `a blank title falls back to the usage and the place`() {
        val text = argumentCaptor<String>()

        botlet.send(listing.copy(title = null), customer, agent, 1000L)

        verify(sender).send(eq(1000L), any(), text.capture(), any())
        assertEquals(
            "🏠 Votre annonce est publiée\nBien à louer, Yaounde (Bastos) - 150K/mois",
            text.firstValue,
        )
    }

    @Test
    fun `no neighbourhood leaves no parenthesis`() {
        val text = argumentCaptor<String>()

        botlet.send(listing.copy(neighborhoodId = null), customer, agent, 1000L)

        verify(sender).send(eq(1000L), any(), text.capture(), any())
        assertFalse(text.firstValue.contains("("))
    }

    @Test
    fun `no price leaves no price suffix`() {
        val text = argumentCaptor<String>()

        botlet.send(listing.copy(price = -1), customer, agent, 1000L)

        verify(sender).send(eq(1000L), any(), text.capture(), any())
        assertEquals("🏠 Votre annonce est publiée\nAppartement à louer, 3 chambres", text.firstValue)
        assertFalse(text.firstValue.contains(" - "))
    }

    @Test
    fun `the message opens with the publication emoji`() {
        val text = argumentCaptor<String>()

        botlet.send(listing, customer, agent, 1000L)

        verify(sender).send(eq(1000L), any(), text.capture(), any())
        assertEquals("🏠 Votre annonce est publiée", text.firstValue.lines()[0])
        assertEquals(2, text.firstValue.lines().size)
    }
}
