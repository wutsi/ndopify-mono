package com.wutsi.ndopify.listing.server.mail

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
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
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.AgentConversation
import com.wutsi.ndopify.mandate.server.service.AgentConversationService
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.mockMailImageService
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantService
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ListingPublishedMailetTest {
    private val tenantService = mock<TenantService>()
    private val locationService = mock<LocationService>()
    private val mailService = mock<MailService>()
    private val mailBodyResolver = mock<MailBodyResolver>()
    private val listingImageService = mock<ListingImageService>()
    private val imageService = mockMailImageService()
    private val conversationService = mock<AgentConversationService>()
    private val mailet = ListingPublishedMailet(
        tenantService,
        locationService,
        mailService,
        mailBodyResolver,
        listingImageService,
        imageService,
        conversationService,
    )

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        logoUrl = "https://cdn.ndopify.com/logo.png",
        publicPortalUrl = "https://www.ndopify.com/",
    )
    private val listing = ListingEntity(
        id = 1L,
        tenantId = 1L,
        cityId = 2370201L,
        neighborhoodId = 111L,
        title = "Appartement à louer, 3 chambres, Yaounde (Bastos)",
        url = "/yaounde/bastos/listing/1/appartement-a-louer-3-chambres-yaounde-bastos",
        mandate = MandateEntity(
            id = 11L,
            tenantId = 1L,
            customerId = 10L,
            mandateType = MandateType.LISTING,
            listingType = ListingType.RENTAL,
        ),
    )
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, firstName = "Ray", lastName = "Sponsible", email = "ray.sponsible@gmail.com"),
    )
    private val agent = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible", email = "kim.possible@gmail.com"),
    )

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn(LocationEntity(id = 2370201L, name = "Yaounde")).whenever(locationService).findByIdOrNull(2370201L)
        doReturn(LocationEntity(id = 111L, name = "Bastos")).whenever(locationService).findByIdOrNull(111L)
        doReturn(ListingImageEntity(id = 7L, url = "https://cdn.ndopify.com/7.jpg")).whenever(listingImageService).cover(any())
        doReturn("<html>published</html>").whenever(mailBodyResolver).resolve(any(), any())
        doReturn(
            AgentConversation(
                "Ndopify: Votre mandat de location - Ray Sponsible - Mandat 11",
                "agent-1-20-11@wutsi.com",
                null,
                emptyList(),
            ),
        ).whenever(conversationService).of(any(), any())
        doReturn("0101-abc@email.amazonses.com").whenever(mailService).send(any())
    }

    private fun context(template: String, listing: ListingEntity = this.listing): Map<String, Any?> {
        mailet.send(listing, customer, agent)
        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq(template), context.capture())
        return context.firstValue
    }

    @Test
    fun `send to the agent only`() {
        mailet.send(listing, customer, agent)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("kim.possible@gmail.com", email.firstValue.recipient.email)
        assertEquals("Kim Possible", email.firstValue.recipient.displayName)
        assertEquals("Ndopify: Votre mandat de location - Ray Sponsible - Mandat 11", email.firstValue.subject)
        assertEquals("<html>published</html>", email.firstValue.body)
        verify(mailBodyResolver, never()).resolve(eq(ListingPublishedMailet.TEMPLATE_CUSTOMER), any())
    }

    @Test
    fun `the offer opens the agent's conversation`() {
        mailet.send(listing, customer, agent)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("Ndopify: Votre mandat de location - Ray Sponsible - Mandat 11", email.firstValue.subject)
        assertEquals("agent-1-20-11@wutsi.com", email.firstValue.messageId)
        assertNull(email.firstValue.inReplyTo)
        assertEquals(emptyList(), email.firstValue.references)
        verify(conversationService).recordRoot(20L, 11L, "0101-abc@email.amazonses.com")
    }

    @Test
    fun `a later published e-mail continues the conversation`() {
        doReturn(
            AgentConversation(
                "Ndopify: Votre mandat de location - Ray Sponsible - Mandat 11",
                "agent-1-20-11-6f0f@wutsi.com",
                "0101-abc@email.amazonses.com",
                listOf("0101-abc@email.amazonses.com"),
            ),
        ).whenever(conversationService).of(20L, 11L)

        mailet.send(listing, customer, agent)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("agent-1-20-11-6f0f@wutsi.com", email.firstValue.messageId)
        assertEquals("0101-abc@email.amazonses.com", email.firstValue.inReplyTo)
        assertEquals(listOf("0101-abc@email.amazonses.com"), email.firstValue.references)
        verify(conversationService, never()).recordRoot(any(), any(), any())
    }

    @Test
    fun `agent e-mail`() {
        assertEquals(
            mapOf(
                "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
                "tenant_name" to "Ndopify",
                "customer_name" to "Ray Sponsible",
                "agent_name" to "Kim Possible",
                "title" to "Appartement à louer, 3 chambres, Yaounde (Bastos)",
                "city" to "Yaounde",
                "neighbourhood" to "Bastos",
                "listing_url" to "https://www.ndopify.com/yaounde/bastos/listing/1/appartement-a-louer-3-chambres-yaounde-bastos",
                "image_url" to "https://ik.imagekit.io/key/tr:w-1200,h-800,f-jpg,q-75/7.jpg",
                "recipient_name" to "Kim Possible",
                "sale" to false,
            ),
            context(ListingPublishedMailet.TEMPLATE_AGENT),
        )
    }

    @Test
    fun `a sale listing is flagged at sale`() {
        val sale = listing.copy(listingType = ListingType.SALE)

        assertEquals(true, context(ListingPublishedMailet.TEMPLATE_AGENT, sale)["sale"])
    }

    @Test
    fun `no neighbourhood nor title`() {
        val context = context(ListingPublishedMailet.TEMPLATE_AGENT, listing.copy(neighborhoodId = null, title = null))

        assertNull(context["neighbourhood"])
        assertNull(context["title"])
    }

    @Test
    fun `no public portal - no link`() {
        doReturn(tenant.copy(publicPortalUrl = null)).whenever(tenantService).findById(1L)

        assertNull(context(ListingPublishedMailet.TEMPLATE_AGENT)["listing_url"])
    }

    @Test
    fun `no url - no link`() {
        assertNull(context(ListingPublishedMailet.TEMPLATE_AGENT, listing.copy(url = null))["listing_url"])
    }

    @Test
    fun `no cover photo - no image`() {
        doReturn(null).whenever(listingImageService).cover(any())

        assertNull(context(ListingPublishedMailet.TEMPLATE_AGENT)["image_url"])
    }

    @Test
    fun `blank cover photo url - no image`() {
        doReturn(ListingImageEntity(id = 7L, url = " ")).whenever(listingImageService).cover(any())

        assertNull(context(ListingPublishedMailet.TEMPLATE_AGENT)["image_url"])
    }
}
