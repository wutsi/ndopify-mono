package com.wutsi.ndopify.match.server.mail

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.atLeast
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.domain.ListingImageEntity
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.AgentConversation
import com.wutsi.ndopify.mandate.server.service.AgentConversationService
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.mockMailImageService
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantService
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MatchInterestMailetTest {
    private val tenantService = mock<TenantService>()
    private val mailService = mock<MailService>()
    private val mailBodyResolver = mock<MailBodyResolver>()
    private val listingImageService = mock<ListingImageService>()
    private val imageService = mockMailImageService()
    private val locationService = mock<LocationService>()
    private val conversationService = mock<AgentConversationService>()
    private val mailet = MatchInterestMailet(
        tenantService,
        mailService,
        mailBodyResolver,
        listingImageService,
        imageService,
        locationService,
        conversationService,
    )

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        logoUrl = "https://cdn.ndopify.com/logo.png",
        partnerCentralUrl = "https://partner.ndopify.com/",
        currencyCode = "XAF",
        monetaryFormat = "#,##0 FCFA",
    )
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, firstName = "Ray", lastName = "Sponsible", email = "ray.sponsible@gmail.com"),
        whatsappNumber = "+237600000001",
    )
    private val agent = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible", email = "kim.possible@gmail.com"),
    )
    private val mandate = MandateEntity(id = 1L, tenantId = 1L, agentId = 20L, listingType = ListingType.RENTAL)
    private val listing = ListingEntity(
        id = 101L,
        cityId = 100L,
        neighborhoodId = 200L,
        title = "Nice apartment",
        price = 175_000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
    )
    private val match = MatchEntity(id = 1L, tenantId = 1L, mandate = mandate, listing = listing, agentId = 20L)

    @BeforeTest
    fun setUp() {
        doReturn(ListingImageEntity(id = 7L, url = "https://cdn.ndopify.com/7.jpg")).whenever(listingImageService).cover(any())
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn(LocationEntity(id = 100L, name = "Douala")).whenever(locationService).findByIdOrNull(100L)
        doReturn(LocationEntity(id = 200L, name = "Bonapriso")).whenever(locationService).findByIdOrNull(200L)
        doReturn("<html>interest</html>").whenever(mailBodyResolver).resolve(any(), any())
        doReturn(
            AgentConversation(
                "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1",
                "agent-1-20-1@wutsi.com",
                null,
                emptyList(),
            ),
        ).whenever(conversationService).of(any(), any())
        doReturn("0101-abc@email.amazonses.com").whenever(mailService).send(any())
    }

    @Test
    fun `AC7 - send`() {
        mailet.send(listOf(match), customer, agent)

        assertEquals(
            mapOf(
                "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
                "tenant_name" to "Ndopify",
                "recipient_name" to "Kim Possible",
                "customer_name" to "Ray Sponsible",
                "asset" to "un bien",
                "listings" to listOf(
                    mapOf(
                        "listing_title" to "Nice apartment",
                        "image_url" to "https://ik.imagekit.io/key/tr:w-1200,h-800,f-jpg,q-75/7.jpg",
                        "price_label" to "Loyer",
                        "price" to "175 000 FCFA / mois",
                        "place" to "Bonapriso, Douala",
                    ),
                ),
                "mandate_url" to "https://partner.ndopify.com/mandates/1",
                "whatsapp_url" to "https://wa.me/237600000001",
            ),
            context(),
        )

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("kim.possible@gmail.com", email.firstValue.recipient.email)
        assertEquals("Kim Possible", email.firstValue.recipient.displayName)
        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", email.firstValue.subject)
        assertEquals("<html>interest</html>", email.firstValue.body)
    }

    @Test
    fun `AC2 - several liked listings are listed in one mail`() {
        val studio = listing.copy(id = 102L, title = "Studio", price = 75_000)
        val second = match.copy(id = 2L, listing = studio)

        mailet.send(listOf(match, second), customer, agent)

        val context = context()
        assertEquals("plusieurs biens", context["asset"])
        val listings = context["listings"] as List<*>
        assertEquals(2, listings.size)
        assertEquals("Nice apartment", (listings[0] as Map<*, *>)["listing_title"])
        assertEquals("175 000 FCFA / mois", (listings[0] as Map<*, *>)["price"])
        assertEquals("Studio", (listings[1] as Map<*, *>)["listing_title"])
        assertEquals("75 000 FCFA / mois", (listings[1] as Map<*, *>)["price"])
    }

    @Test
    fun `AC3 - the match-interest e-mail calls a rental's property un bien and several biens`() {
        mailet.send(listOf(match), customer, agent)
        assertEquals("un bien", context()["asset"])

        val studio = listing.copy(id = 102L, title = "Studio", price = 75_000)
        mailet.send(listOf(match, match.copy(id = 2L, listing = studio)), customer, agent)
        assertEquals("plusieurs biens", context()["asset"])
    }

    @Test
    fun `AC7 - a sale listing's interest mail speaks of a bien and its price`() {
        val sale = listing.copy(listingType = ListingType.SALE, pricePeriodicityType = PeriodicityType.NONE)

        mailet.send(listOf(match.copy(listing = sale)), customer, agent)

        val context = context()
        assertEquals("un bien", context["asset"])
        val listingContext = (context["listings"] as List<*>).single() as Map<*, *>
        assertEquals("Prix", listingContext["price_label"])
        assertEquals("175 000 FCFA", listingContext["price"])

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", email.firstValue.subject)
    }

    @Test
    fun `AC2 - several sale listings speak of plusieurs biens`() {
        val sale = listing.copy(listingType = ListingType.SALE, pricePeriodicityType = PeriodicityType.NONE)
        val secondSale = sale.copy(id = 102L, title = "Terrain", price = 25_000_000)

        mailet.send(listOf(match.copy(listing = sale), match.copy(id = 2L, listing = secondSale)), customer, agent)

        val context = context()
        assertEquals("plusieurs biens", context["asset"])
        val listings = context["listings"] as List<*>
        assertEquals(listOf("Prix", "Prix"), listings.map { (it as Map<*, *>)["price_label"] })
    }

    @Test
    fun `the interest opens the agent's conversation`() {
        mailet.send(listOf(match), customer, agent)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", email.firstValue.subject)
        assertEquals("agent-1-20-1@wutsi.com", email.firstValue.messageId)
        assertNull(email.firstValue.inReplyTo)
        assertEquals(emptyList(), email.firstValue.references)
        verify(conversationService).recordRoot(20L, 1L, "0101-abc@email.amazonses.com")
    }

    @Test
    fun `a later interest e-mail continues the conversation`() {
        doReturn(
            AgentConversation(
                "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1",
                "agent-1-20-1-6f0f@wutsi.com",
                "0101-abc@email.amazonses.com",
                listOf("0101-abc@email.amazonses.com"),
            ),
        ).whenever(conversationService).of(20L, 1L)

        mailet.send(listOf(match), customer, agent)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("agent-1-20-1-6f0f@wutsi.com", email.firstValue.messageId)
        assertEquals("0101-abc@email.amazonses.com", email.firstValue.inReplyTo)
        assertEquals(listOf("0101-abc@email.amazonses.com"), email.firstValue.references)
        verify(conversationService, never()).recordRoot(any(), any(), any())
    }

    @Test
    fun `listing without title`() {
        mailet.send(listOf(match.copy(listing = listing.copy(title = null))), customer, agent)

        val listingContext = (context()["listings"] as List<*>).single() as Map<*, *>
        assertEquals("Bien n° 101", listingContext["listing_title"])
    }

    @Test
    fun `no partner central - no link`() {
        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantService).findById(1L)

        mailet.send(listOf(match), customer, agent)

        assertNull(context()["mandate_url"])
    }

    @Test
    fun `no whatsapp number - no WhatsApp link`() {
        mailet.send(listOf(match), customer.copy(whatsappNumber = null), agent)

        assertNull(context()["whatsapp_url"])
    }

    private fun context(): Map<String, Any?> {
        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver, atLeast(1)).resolve(eq(MatchInterestMailet.TEMPLATE), context.capture())
        return context.lastValue
    }
}
