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
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.AgentConversation
import com.wutsi.ndopify.mandate.server.service.AgentConversationService
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.event.OfferAnswerOutcome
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The agent's e-mail, rendered by the real template: the buyer, the outcome, the offer's number, the property and the
 * link to the offer on Partner Central, on the agent's mandate conversation. Never a figure nor the buyer's comment.
 */
class OfferAnsweredMailetTest {
    private val tenantService = mock<TenantService>()
    private val mailService = mock<MailService>()
    private val conversationService = mock<AgentConversationService>()
    private val mailBodyResolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull()),
    )
    private val mailet = OfferAnsweredMailet(tenantService, mailService, mailBodyResolver, conversationService)

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        logoUrl = "https://cdn.ndopify.com/logo.png",
        partnerCentralUrl = "https://partner.ndopify.com/",
        currencyCode = "XAF",
        monetaryFormat = "#,###,##0 FCFA",
    )
    private val listing = ListingEntity(
        id = 107L,
        title = "Synthetic apartment",
        listingType = ListingType.RENTAL,
        price = 180000,
        currencyCode = "XAF",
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
        securityDeposit = 2,
        comment = "Offre synthetique",
    )
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, firstName = "Ray", lastName = "Sponsible", email = "ray@example.com"),
    )
    private val agent = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible", email = "kim.possible@example.com"),
    )
    private val subject = "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1"

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn(AgentConversation(subject, "agent-1-20-1@wutsi.com", null, emptyList()))
            .whenever(conversationService).of(20L, 1L)
        doReturn("0101-abc@email.amazonses.com").whenever(mailService).send(any())
    }

    @Test
    fun `a signature`() {
        val email = send(OfferAnswerOutcome.SIGNED)

        assertEquals("kim.possible@example.com", email.recipient.email)
        assertEquals("Kim Possible", email.recipient.displayName)
        assertEquals(subject, email.subject)
        assertEquals("agent-1-20-1@wutsi.com", email.messageId)
        assertNull(email.inReplyTo)

        val body = email.body
        assertTrue(body.contains("Ray Sponsible"))
        assertTrue(body.contains("a signé l'offre"))
        assertTrue(body.contains("OFF-2026-000100"))
        assertTrue(body.contains("Synthetic apartment"))
        assertTrue(body.contains("https://partner.ndopify.com/offers/5001"))
        assertTrue(body.contains("Voir l'offre"))
        assertFalse(body.contains("a refusé"))
        assertFalse(body.contains("à temps"))
        assertNoFigure(body)

        // The conversation's first message: its root recorded
        verify(conversationService).recordRoot(20L, 1L, "0101-abc@email.amazonses.com")
    }

    @Test
    fun `a refusal`() {
        val body = send(OfferAnswerOutcome.REFUSED).body

        assertTrue(body.contains("a refusé l'offre"))
        assertTrue(body.contains("OFF-2026-000100"))
        assertTrue(body.contains("https://partner.ndopify.com/offers/5001"))
        assertFalse(body.contains("a signé"))
        assertNoFigure(body)
    }

    @Test
    fun `an expiry`() {
        val body = send(OfferAnswerOutcome.EXPIRED).body

        assertTrue(body.contains("pas répondu à temps"))
        assertTrue(body.contains("OFF-2026-000100"))
        assertTrue(body.contains("https://partner.ndopify.com/offers/5001"))
        assertFalse(body.contains("a signé"))
        assertNoFigure(body)
    }

    @Test
    fun `a conversation already open is continued`() {
        doReturn(AgentConversation(subject, "m2@wutsi.com", "root@wutsi.com", listOf("root@wutsi.com")))
            .whenever(conversationService).of(20L, 1L)

        val email = send(OfferAnswerOutcome.SIGNED)

        assertEquals("root@wutsi.com", email.inReplyTo)
        verify(conversationService, never()).recordRoot(any(), any(), any())
    }

    @Test
    fun `no partner central - no button, and a blank title names the listing`() {
        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantService).findById(1L)

        mailet.send(offer.copy(listing = listing.copy(title = " ")), OfferAnswerOutcome.SIGNED, customer, agent)
        val body = captured().body

        assertFalse(body.contains("Voir l'offre"))
        assertFalse(body.contains("href=\"\""))
        assertTrue(body.contains("Bien n° 107"))
    }

    private fun send(outcome: OfferAnswerOutcome): Email {
        mailet.send(offer, outcome, customer, agent)
        return captured()
    }

    private fun captured(): Email {
        val captor = argumentCaptor<Email>()
        verify(mailService).send(captor.capture())
        return captor.firstValue
    }

    private fun assertNoFigure(body: String) {
        listOf("150", "180", "FCFA", "Offre synthetique").forEach { word ->
            assertFalse(body.contains(word), "no '$word' in the e-mail")
        }
    }
}
