package com.wutsi.ndopify.visit.server.mail

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.atLeast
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
import com.wutsi.ndopify.visit.dto.VisitNoShowReason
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
import kotlin.test.assertNull

class VisitNoShowMailetTest {
    private val tenantService = mock<TenantService>()
    private val mailService = mock<MailService>()
    private val mailBodyResolver = mock<MailBodyResolver>()
    private val linkTokenService = mock<MatchLinkTokenService>()
    private val listingImageService = mock<ListingImageService>()
    private val imageService = mockMailImageService()
    private val conversationService = mock<MandateConversationService>()
    private val agentConversationService = mock<AgentConversationService>()
    private val mailet =
        VisitNoShowMailet(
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
        status = VisitStatus.NO_SHOW,
        type = VisitType.ON_SITE,
        noShowParty = VisitParty.CUSTOMER,
        noShowReason = VisitNoShowReason.CUSTOMER_ABSENT,
        scheduledAt = Date.from(
            LocalDateTime.of(2026, 12, 2, 10, 0).atZone(ZoneId.of("Africa/Douala")).toInstant(),
        ),
    )

    @BeforeTest
    fun setUp() {
        doReturn(ListingImageEntity(id = 7L, url = "https://cdn.ndopify.com/7.jpg")).whenever(listingImageService).cover(any())
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn("xxx.yyy.zzz").whenever(linkTokenService).create(customer)
        doReturn("<html>no show</html>").whenever(mailBodyResolver).resolve(any(), any())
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
    fun `the customer caused it - only the customer is told`() {
        mailet.send(visit, customer, agent, listing)

        val email = argumentCaptor<Email>()
        verify(mailService, times(1)).send(email.capture())
        assertEquals("ray.sponsible@gmail.com", email.firstValue.recipient.email)
        assertEquals("Votre recherche : appartement à Bastos (Yaounde) · mandat 1", email.firstValue.subject)
        assertEquals("mandate-1-1-abc@wutsi.com", email.firstValue.messageId)
        assertEquals("mandate-1-1@wutsi.com", email.firstValue.inReplyTo)
        assertEquals(listOf("mandate-1-1@wutsi.com"), email.firstValue.references)
        verify(conversationService).of(1L)
        verify(conversationService, never()).recordRoot(any(), any())
        verify(agentConversationService, never()).of(any(), any())
        assertEquals("Kim Possible", email.firstValue.sender?.displayName)

        assertEquals(
            mapOf(
                "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
                "tenant_name" to "Ndopify",
                "recipient_name" to "Ray Sponsible",
                "other_party" to "Kim Possible",
                "listing_title" to "Nice apartment",
                "image_url" to "https://ik.imagekit.io/key/tr:w-1200,h-800,f-jpg,q-75/7.jpg",
                "visit_date" to "02/12/2026",
                "visit_time" to "10:00",
                "reason_label" to "Vous ne vous êtes pas présenté.",
                "agent_recipient" to false,
                "visit_url" to "https://www.ndopify.com/visits/1?token=xxx.yyy.zzz",
                "agent_full_name" to "Kim Possible",
                "agent_photo_url" to null,
                "agent_whatsapp" to "+237 6 99 00 00 01",
                "agent_whatsapp_url" to "https://wa.me/237699000001",
            ),
            contexts().single() - "agent_whatsapp_reply_url" - "agent_customer_email",
        )

        val replyUrl = contexts().single()["agent_whatsapp_reply_url"] as String
        assertEquals(
            "Bonjour, je vous réponds au sujet de notre visite du bien Nice apartment.",
            URLDecoder.decode(replyUrl.substringAfter("?text="), "UTF-8"),
        )
    }

    @Test
    fun `the agent caused it - both sides are told`() {
        mailet.send(
            visit.copy(noShowParty = VisitParty.AGENT, noShowReason = VisitNoShowReason.AGENT_ABSENT),
            customer,
            agent,
            listing,
        )

        val captor = argumentCaptor<Email>()
        verify(mailService, times(2)).send(captor.capture())
        assertEquals(
            setOf("ray.sponsible@gmail.com", "kim.possible@gmail.com"),
            captor.allValues.map { it.recipient.email }.toSet(),
        )
        assertEquals(
            "Kim Possible",
            captor.allValues.single { it.recipient.email == "ray.sponsible@gmail.com" }.sender?.displayName,
        )
        assertNull(captor.allValues.single { it.recipient.email == "kim.possible@gmail.com" }.sender)
        assertEquals(
            "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1",
            captor.allValues.single { it.recipient.email == "kim.possible@gmail.com" }.subject,
        )
        assertEquals(
            "agent-1-20-1@wutsi.com",
            captor.allValues.single { it.recipient.email == "kim.possible@gmail.com" }.messageId,
        )
        assertNull(
            captor.allValues.single { it.recipient.email == "kim.possible@gmail.com" }.inReplyTo,
            "the agent's copy opens its own conversation",
        )
        val contexts = contexts()
        assertEquals("Je ne me suis pas présenté.", contexts[0]["reason_label"])
        assertEquals("Vous ne vous êtes pas présenté.", contexts[1]["reason_label"])
        assertEquals(null, contexts[1]["agent_whatsapp_reply_url"], "the agent copy has no reply button")
        assertEquals("Kim Possible", contexts[1]["recipient_name"])
        assertEquals("Ray Sponsible", contexts[1]["other_party"])
        assertEquals("https://partner.ndopify.com/visits/1", contexts[1]["visit_url"])
    }

    @Test
    fun `no public portal - no customer link`() {
        doReturn(tenant.copy(publicPortalUrl = null)).whenever(tenantService).findById(1L)

        mailet.send(visit, customer, agent, listing)

        assertNull(contexts().single()["visit_url"])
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
        mailet.send(
            visit.copy(noShowParty = VisitParty.AGENT, noShowReason = VisitNoShowReason.AGENT_ABSENT),
            customer,
            agent,
            listing,
        )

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
    fun `a later agent no-show e-mail continues the conversation`() {
        doReturn(
            AgentConversation(
                "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1",
                "agent-1-20-1-6f0f@wutsi.com",
                "0101-abc@email.amazonses.com",
                listOf("0101-abc@email.amazonses.com"),
            ),
        ).whenever(agentConversationService).of(20L, 1L)

        mailet.send(
            visit.copy(noShowParty = VisitParty.AGENT, noShowReason = VisitNoShowReason.AGENT_ABSENT),
            customer,
            agent,
            listing,
        )

        val captor = argumentCaptor<Email>()
        verify(mailService, times(2)).send(captor.capture())
        val agentEmail = captor.allValues.single { it.recipient.email == "kim.possible@gmail.com" }
        assertEquals("agent-1-20-1-6f0f@wutsi.com", agentEmail.messageId)
        assertEquals("0101-abc@email.amazonses.com", agentEmail.inReplyTo)
        assertEquals(listOf("0101-abc@email.amazonses.com"), agentEmail.references)
        verify(agentConversationService, never()).recordRoot(any(), any(), any())
    }

    private fun contexts(): List<Map<String, Any?>> {
        val captor = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver, atLeast(1)).resolve(eq(VisitNoShowMailet.TEMPLATE), captor.capture())
        return captor.allValues
    }
}
