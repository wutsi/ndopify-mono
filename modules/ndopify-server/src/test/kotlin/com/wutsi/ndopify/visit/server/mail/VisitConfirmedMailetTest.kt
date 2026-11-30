package com.wutsi.ndopify.visit.server.mail

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.domain.ListingImageEntity
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.mandate.server.service.AgentConversation
import com.wutsi.ndopify.mandate.server.service.AgentConversationService
import com.wutsi.ndopify.mandate.server.service.MandateConversation
import com.wutsi.ndopify.mandate.server.service.MandateConversationService
import com.wutsi.ndopify.match.server.service.MatchLinkTokenService
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.mockMailImageService
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantService
import com.wutsi.ndopify.visit.dto.VisitParty
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.visit.server.domain.VisitEntity
import java.net.URLDecoder
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VisitConfirmedMailetTest {
    private val tenantService = mock<TenantService>()
    private val locationService = mock<LocationService>()
    private val mailService = mock<MailService>()
    private val mailBodyResolver = mock<MailBodyResolver>()
    private val linkTokenService = mock<MatchLinkTokenService>()
    private val listingImageService = mock<ListingImageService>()
    private val imageService = mockMailImageService()
    private val conversationService = mock<MandateConversationService>()
    private val agentConversationService = mock<AgentConversationService>()
    private val mailet =
        VisitConfirmedMailet(
            tenantService,
            locationService,
            mailService,
            mailBodyResolver,
            linkTokenService,
            listingImageService,
            imageService,
            conversationService,
            agentConversationService,
        )

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        logoUrl = "https://cdn.ndopify.com/logo.png",
        partnerCentralUrl = "https://partner.ndopify.com/",
        publicPortalUrl = "https://www.ndopify.com/",
        dateFormat = "dd/MM/yyyy",
        timeFormat = "HH:mm",
    )
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, firstName = "Ray", lastName = "Sponsible", email = "ray.sponsible@gmail.com"),
        whatsappNumber = "+237600000001",
    )
    private val agent = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible", email = "kim.possible@gmail.com"),
        whatsappNumber = "+237699000001",
    )
    private val listing = ListingEntity(
        id = 101L,
        title = "Nice apartment",
        cityId = 2370201L,
        neighborhoodId = 1001L,
        landmark = "Rue 1.234, Bonapriso",
        accessDirections = "Derrière la pharmacie",
    )
    private val visit = VisitEntity(
        id = 1L,
        tenantId = 1L,
        mandateId = 1L,
        matchId = 1L,
        listingId = 101L,
        agentId = 20L,
        customerId = 10L,
        status = VisitStatus.CONFIRMED,
        type = VisitType.ON_SITE,
        scheduledAt = date(2026, 12, 2, 10, 0),
        code = "1234",
    )

    @BeforeTest
    fun setUp() {
        doReturn(ListingImageEntity(id = 7L, url = "https://cdn.ndopify.com/7.jpg")).whenever(listingImageService).cover(any())
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn(LocationEntity(id = 2370201L, name = "Yaounde")).whenever(locationService).findByIdOrNull(2370201L)
        doReturn(LocationEntity(id = 1001L, name = "Bastos")).whenever(locationService).findByIdOrNull(1001L)
        doReturn("<html>confirmed</html>").whenever(mailBodyResolver).resolve(any(), any())
        doReturn("xxx.yyy.zzz").whenever(linkTokenService).create(customer)
        doReturn(
            MandateConversation(
                subject = "Votre recherche : appartement à Bastos (Yaounde) · mandat 1",
                messageId = "mandate-1-1-abc@wutsi.com",
                inReplyTo = "mandate-1-1@wutsi.com",
                references = listOf("mandate-1-1@wutsi.com"),
            ),
        ).whenever(conversationService).of(1L)
        doReturn(
            AgentConversation(
                "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1",
                "agent-1-20-1@wutsi.com",
                null,
                emptyList(),
            ),
        ).whenever(agentConversationService).of(any(), any())
        doReturn("0101-abc@email.amazonses.com").whenever(mailService).send(any())
    }

    @Test
    fun `the customer gets the code, never the address, the agent neither`() {
        mailet.send(visit, customer, agent, listing)

        val customerEmail = email("ray.sponsible@gmail.com")
        assertEquals("Ray Sponsible", customerEmail.recipient.displayName)
        assertEquals("Votre recherche : appartement à Bastos (Yaounde) · mandat 1", customerEmail.subject)
        assertEquals("mandate-1-1-abc@wutsi.com", customerEmail.messageId)
        assertEquals("mandate-1-1@wutsi.com", customerEmail.inReplyTo)
        assertEquals(listOf("mandate-1-1@wutsi.com"), customerEmail.references)
        verify(conversationService).of(1L)
        verify(conversationService, never()).recordRoot(any(), any())
        assertEquals("<html>confirmed</html>", customerEmail.body)

        assertEquals("Kim Possible", customerEmail.sender?.displayName)
        val agentEmail = email("kim.possible@gmail.com")
        assertEquals("Kim Possible", agentEmail.recipient.displayName)
        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", agentEmail.subject)
        assertEquals("agent-1-20-1@wutsi.com", agentEmail.messageId)
        assertNull(agentEmail.inReplyTo, "the agent's copy opens its own conversation")
        assertEquals(emptyList(), agentEmail.references)
        assertNull(agentEmail.sender)

        val customerContext = customerContext()
        val replyUrl = customerContext["agent_whatsapp_reply_url"] as String
        assertEquals(
            "Bonjour, je vous réponds au sujet de la visite du bien Nice apartment le 02/12/2026 à 10:00.",
            URLDecoder.decode(replyUrl.substringAfter("?text="), "UTF-8"),
        )
        assertNull(agentContext()["agent_whatsapp_reply_url"], "the agent copy has no reply button")

        assertEquals(
            mapOf(
                "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
                "tenant_name" to "Ndopify",
                "recipient_name" to "Ray Sponsible",
                "listing_title" to "Nice apartment",
                "place" to "Bastos, Yaounde",
                "landmark" to "près de Rue 1.234, Bonapriso",
                "image_url" to "https://ik.imagekit.io/key/tr:w-1200,h-800,f-jpg,q-75/7.jpg",
                "agent_full_name" to "Kim Possible",
                "agent_whatsapp" to "+237 6 99 00 00 01",
                "agent_photo_url" to null,
                "agent_whatsapp_url" to "https://wa.me/237699000001",
                "visit_date" to "02/12/2026",
                "visit_time" to "10:00",
                "on_site" to true,
                "code" to "1234",
                "by_agent" to false,
                "visit_url" to "https://www.ndopify.com/visits/1?token=xxx.yyy.zzz",
            ),
            customerContext - "agent_whatsapp_reply_url" - "agent_customer_email",
        )
        assertEquals(
            mapOf(
                "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
                "tenant_name" to "Ndopify",
                "recipient_name" to "Kim Possible",
                "customer_name" to "Ray Sponsible",
                "customer_whatsapp" to "+237 6 00 00 00 01",
                "customer_whatsapp_url" to "https://wa.me/237600000001",
                "listing_title" to "Nice apartment",
                "image_url" to "https://ik.imagekit.io/key/tr:w-1200,h-800,f-jpg,q-75/7.jpg",
                "visit_date" to "02/12/2026",
                "visit_time" to "10:00",
                "on_site" to true,
                "visit_url" to "https://partner.ndopify.com/visits/1",
            ),
            agentContext(),
        )
    }

    @Test
    fun `an agent copy without the customer number has no WhatsApp link`() {
        mailet.send(visit, customer.copy(whatsappNumber = null), agent, listing)

        val context = agentContext()
        assertNull(context["customer_whatsapp"])
        assertNull(context["customer_whatsapp_url"])
    }

    @Test
    fun `a visit the agent booked is flagged for the template`() {
        mailet.send(visit.copy(createdBy = VisitParty.AGENT), customer, agent, listing)

        assertEquals(true, customerContext()["by_agent"])
    }

    @Test
    fun `a VIDEO visit has no address in the e-mail`() {
        mailet.send(visit.copy(type = VisitType.VIDEO), customer, agent, listing)

        val context = customerContext()
        assertEquals(false, context["on_site"])
        assertFalse(context.containsKey("address"))
        assertTrue((context["agent_whatsapp"] as String).isNotBlank())
    }

    @Test
    fun `an agent without a WhatsApp number - no reply URL`() {
        mailet.send(visit, customer, agent.copy(whatsappNumber = null), listing)

        assertNull(customerContext()["agent_whatsapp_reply_url"])
    }

    @Test
    fun `no public portal - no customer link`() {
        doReturn(tenant.copy(publicPortalUrl = null)).whenever(tenantService).findById(1L)

        mailet.send(visit, customer, agent, listing)

        assertNull(customerContext()["visit_url"])
        verify(linkTokenService, never()).create(any())
    }

    @Test
    fun `the first customer e-mail records the relay's id`() {
        doReturn(
            MandateConversation(
                subject = "Votre recherche : appartement à Bastos (Yaounde) · mandat 1",
                messageId = "mandate-1-1@wutsi.com",
                inReplyTo = null,
                references = emptyList(),
            ),
        ).whenever(conversationService).of(1L)
        doReturn("0101-abc@email.amazonses.com").whenever(mailService).send(any())

        mailet.send(visit, customer, agent, listing)

        verify(conversationService).recordRoot(1L, "0101-abc@email.amazonses.com")
    }

    @Test
    fun `the agent's copy opens its own conversation`() {
        mailet.send(visit, customer, agent, listing)

        val agentEmail = email("kim.possible@gmail.com")
        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", agentEmail.subject)
        assertEquals("agent-1-20-1@wutsi.com", agentEmail.messageId)
        assertNull(agentEmail.inReplyTo)
        assertEquals(emptyList(), agentEmail.references)
        verify(agentConversationService).recordRoot(20L, 1L, "0101-abc@email.amazonses.com")
    }

    @Test
    fun `a later agent confirmation continues the conversation`() {
        doReturn(
            AgentConversation(
                "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1",
                "agent-1-20-1-6f0f@wutsi.com",
                "0101-abc@email.amazonses.com",
                listOf("0101-abc@email.amazonses.com"),
            ),
        ).whenever(agentConversationService).of(20L, 1L)

        mailet.send(visit, customer, agent, listing)

        val agentEmail = email("kim.possible@gmail.com")
        assertEquals("agent-1-20-1-6f0f@wutsi.com", agentEmail.messageId)
        assertEquals("0101-abc@email.amazonses.com", agentEmail.inReplyTo)
        assertEquals(listOf("0101-abc@email.amazonses.com"), agentEmail.references)
        verify(agentConversationService, never()).recordRoot(any(), any(), any())
    }

    private fun email(address: String): Email {
        val captor = argumentCaptor<Email>()
        verify(mailService, times(2)).send(captor.capture())
        return captor.allValues.single { it.recipient.email == address }
    }

    private fun customerContext(): Map<String, Any?> {
        val captor = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq(VisitConfirmedMailet.TEMPLATE_CUSTOMER), captor.capture())
        return captor.firstValue
    }

    private fun agentContext(): Map<String, Any?> {
        val captor = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq(VisitConfirmedMailet.TEMPLATE_AGENT), captor.capture())
        return captor.firstValue
    }

    private fun date(year: Int, month: Int, day: Int, hour: Int, minute: Int): Date =
        Date.from(
            LocalDateTime.of(year, month, day, hour, minute)
                .atZone(ZoneId.of("Africa/Douala"))
                .toInstant(),
        )
}
