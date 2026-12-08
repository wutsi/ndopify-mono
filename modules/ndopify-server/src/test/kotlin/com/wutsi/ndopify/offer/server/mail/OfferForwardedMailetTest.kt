package com.wutsi.ndopify.offer.server.mail

import com.github.mustachejava.DefaultMustacheFactory
import com.github.mustachejava.resolver.ClasspathResolver
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.AgentConversation
import com.wutsi.ndopify.mandate.server.service.AgentConversationService
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.filter.MailFilterNull
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import dev.jcputney.mjml.MjmlRenderer
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * B's e-mail when the offer reaches him: the buyer, the number, the property and his page on Partner Central. Never a
 * figure nor a document. The counterpart of `OfferForwardedBotlet`, and its fallback.
 */
class OfferForwardedMailetTest {
    private val tenantService = mock<TenantService>()
    private val mailService = mock<MailService>()
    private val conversationService = mock<AgentConversationService>()
    private val mailBodyResolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull()),
    )
    private val mailet = OfferForwardedMailet(tenantService, mailService, mailBodyResolver, conversationService)

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        logoUrl = "https://cdn.ndopify.com/logo.png",
        partnerCentralUrl = "https://partner.ndopify.com/",
        currencyCode = "XAF",
        monetaryFormat = "#,###,##0 FCFA",
    )
    private val listingMandate = MandateEntity(
        id = 20L,
        tenantId = 1L,
        customerId = 11L,
        agentId = 30L,
        mandateType = MandateType.LISTING,
        listingType = ListingType.RENTAL,
    )
    private val listing = ListingEntity(
        id = 120L,
        mandate = listingMandate,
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
    )
    private val agent = AgentEntity(
        id = 30L,
        party = PartyEntity(id = 300L, firstName = "John", lastName = "Doe", email = "john.doe@example.com"),
    )
    private val subject = "Ndopify: Votre mandat de vente - Synthetic Owner - Mandat 20"

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn(AgentConversation(subject, "agent-1-30-20@wutsi.com", null, emptyList()))
            .whenever(conversationService).of(30L, 20L)
        doReturn("0101-abc@email.amazonses.com").whenever(mailService).send(any())
    }

    @Test
    fun `sends the buyer, the number and the property to B`() {
        mailet.send(offer, buyer, agent)

        val email = captured()
        assertEquals("john.doe@example.com", email.recipient.email)
        assertEquals("John Doe", email.recipient.displayName)
        assertEquals(subject, email.subject)
        assertEquals("agent-1-30-20@wutsi.com", email.messageId)
        assertTrue(email.body.contains("Synthetic Customer"))
        assertTrue(email.body.contains("OFF-2026-000200"))
        assertTrue(email.body.contains("Synthetic apartment 120"))
        assertTrue(email.body.contains("https://partner.ndopify.com/mandates/20/offers-received/6001"))
        assertTrue(email.body.contains("Voir l'offre"))
        verify(conversationService).of(30L, 20L)
    }

    @Test
    fun `a transmitted offer says it reached the owner`() {
        mailet.send(offer, buyer, agent, toOwner = true)

        val body = captured().body
        assertTrue(body.contains("a été transmise à votre propriétaire"))
        assertTrue(body.contains("Suivez sa réponse"))
        assertFalse(body.contains("vous attend pour être transmise"))
        assertTrue(body.contains("https://partner.ndopify.com/mandates/20/offers-received/6001"))
    }

    @Test
    fun `the fallback still asks for the transmission`() {
        mailet.send(offer, buyer, agent, toOwner = false)

        assertTrue(captured().body.contains("Elle vous attend pour être transmise au propriétaire."))
    }

    @Test
    fun `carries no figure nor document`() {
        mailet.send(offer, buyer, agent)

        val body = captured().body
        listOf("150", "180", "FCFA", "Offre synthetique").forEach { word ->
            assertFalse(body.contains(word), "no '$word' in the e-mail")
        }
    }

    @Test
    fun `no partner central - no button`() {
        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantService).findById(1L)

        mailet.send(offer, buyer, agent)

        val body = captured().body
        assertFalse(body.contains("Voir l'offre"))
        assertFalse(body.contains("href=\"\""))
    }

    @Test
    fun `the first e-mail records the conversation's root`() {
        mailet.send(offer, buyer, agent)

        verify(conversationService).recordRoot(30L, 20L, "0101-abc@email.amazonses.com")
    }

    @Test
    fun `a conversation already open is continued`() {
        doReturn(AgentConversation(subject, "m2@wutsi.com", "root@wutsi.com", listOf("root@wutsi.com")))
            .whenever(conversationService).of(30L, 20L)

        mailet.send(offer, buyer, agent)

        val email = captured()
        assertEquals("root@wutsi.com", email.inReplyTo)
        verify(conversationService, never()).recordRoot(any(), any(), any())
    }

    private fun captured(): Email {
        val captor = argumentCaptor<Email>()
        verify(mailService).send(captor.capture())
        return captor.firstValue
    }
}
