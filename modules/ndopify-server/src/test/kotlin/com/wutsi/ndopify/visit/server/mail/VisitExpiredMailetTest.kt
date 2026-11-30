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
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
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
import kotlin.test.assertNull

class VisitExpiredMailetTest {
    private val tenantService = mock<TenantService>()
    private val mailService = mock<MailService>()
    private val mailBodyResolver = mock<MailBodyResolver>()
    private val linkTokenService = mock<MatchLinkTokenService>()
    private val listingImageService = mock<ListingImageService>()
    private val imageService = mockMailImageService()
    private val conversationService = mock<MandateConversationService>()
    private val agentConversationService = mock<AgentConversationService>()
    private val mailet =
        VisitExpiredMailet(
            tenantService,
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
        publicPortalUrl = "https://www.ndopify.com/",
        partnerCentralUrl = "https://partner.ndopify.com/",
        dateFormat = "dd/MM/yyyy",
        timeFormat = "HH:mm",
    )
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, firstName = "Ray", lastName = "Sponsible", email = "ray.sponsible@gmail.com"),
    )
    private val agent = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible", email = "kim.possible@gmail.com"),
        whatsappNumber = "+237699000001",
    )
    private val listing = ListingEntity(id = 101L, title = "Nice apartment")
    private val visit = VisitEntity(
        id = 1L,
        tenantId = 1L,
        mandateId = 1L,
        listingId = 101L,
        agentId = 20L,
        customerId = 10L,
        status = VisitStatus.EXPIRED,
        type = VisitType.ON_SITE,
        requestedAt = Date.from(
            LocalDateTime.of(2026, 12, 2, 10, 0).atZone(ZoneId.of("Africa/Douala")).toInstant(),
        ),
    )

    @BeforeTest
    fun setUp() {
        doReturn(ListingImageEntity(id = 7L, url = "https://cdn.ndopify.com/7.jpg")).whenever(listingImageService).cover(any())
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn("xxx.yyy.zzz").whenever(linkTokenService).create(customer)
        doReturn("<html>expired</html>").whenever(mailBodyResolver).resolve(any(), any())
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
    fun send() {
        mailet.send(visit, customer, agent, listing)

        val captor = argumentCaptor<Email>()
        verify(mailService, times(2)).send(captor.capture())
        assertEquals("Votre recherche : appartement à Bastos (Yaounde) · mandat 1", captor.allValues[0].subject)
        assertEquals("mandate-1-1-abc@wutsi.com", captor.allValues[0].messageId)
        assertEquals("mandate-1-1@wutsi.com", captor.allValues[0].inReplyTo)
        assertEquals(listOf("mandate-1-1@wutsi.com"), captor.allValues[0].references)
        verify(conversationService).of(1L)
        verify(conversationService, never()).recordRoot(any(), any())
        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", captor.allValues[1].subject)
        assertEquals("Kim Possible", captor.allValues[0].sender?.displayName)
        assertEquals(null, captor.allValues[1].sender)
        assertEquals("agent-1-20-1@wutsi.com", captor.allValues[1].messageId)
        assertEquals(null, captor.allValues[1].inReplyTo, "the agent's copy opens its own conversation")
        assertEquals(emptyList(), captor.allValues[1].references)

        val customerContext = context("Ray Sponsible")
        assertEquals("02/12/2026", customerContext["requested_date"])
        assertEquals("10:00", customerContext["requested_time"])
        assertEquals("Kim Possible", customerContext["other_party"])
        assertEquals("https://ik.imagekit.io/key/tr:w-1200,h-800,f-jpg,q-75/7.jpg", customerContext["image_url"])
        assertEquals("https://www.ndopify.com/visits/1?token=xxx.yyy.zzz", customerContext["visit_url"])
        assertEquals(
            "Bonjour, je vous réponds au sujet de votre demande de visite du bien Nice apartment.",
            URLDecoder.decode(
                (customerContext["agent_whatsapp_reply_url"] as String).substringAfter("?text="),
                "UTF-8",
            ),
        )
        assertEquals(null, context("Kim Possible")["agent_whatsapp_reply_url"], "the agent copy has no reply")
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

        val captor = argumentCaptor<Email>()
        verify(mailService, times(2)).send(captor.capture())
        val agentEmail = captor.allValues.single { it.recipient.email == "kim.possible@gmail.com" }
        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", agentEmail.subject)
        assertEquals("agent-1-20-1@wutsi.com", agentEmail.messageId)
        assertNull(agentEmail.inReplyTo)
        assertEquals(emptyList(), agentEmail.references)
        verify(agentConversationService).recordRoot(20L, 1L, "0101-abc@email.amazonses.com")
    }

    @Test
    fun `a later agent expired e-mail continues the conversation`() {
        doReturn(
            AgentConversation(
                "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1",
                "agent-1-20-1-6f0f@wutsi.com",
                "0101-abc@email.amazonses.com",
                listOf("0101-abc@email.amazonses.com"),
            ),
        ).whenever(agentConversationService).of(20L, 1L)

        mailet.send(visit, customer, agent, listing)

        val captor = argumentCaptor<Email>()
        verify(mailService, times(2)).send(captor.capture())
        val agentEmail = captor.allValues.single { it.recipient.email == "kim.possible@gmail.com" }
        assertEquals("agent-1-20-1-6f0f@wutsi.com", agentEmail.messageId)
        assertEquals("0101-abc@email.amazonses.com", agentEmail.inReplyTo)
        assertEquals(listOf("0101-abc@email.amazonses.com"), agentEmail.references)
        verify(agentConversationService, never()).recordRoot(any(), any(), any())
    }

    private fun context(recipient: String): Map<*, *> {
        val captor = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver, times(2)).resolve(eq(VisitExpiredMailet.TEMPLATE), captor.capture())
        return captor.allValues.single { it["recipient_name"] == recipient }
    }
}
