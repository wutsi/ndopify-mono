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
import com.wutsi.ndopify.mandate.server.service.MandateConversation
import com.wutsi.ndopify.mandate.server.service.MandateConversationService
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
 * The owner's e-mail when the offer reaches him: B's voice, the property and the number, one button to the portal.
 * Never a term, a figure, a document, a buyer contact nor a deadline.
 */
class OfferTransmittedMailetTest {
    private val tenantService = mock<TenantService>()
    private val mailService = mock<MailService>()
    private val conversationService = mock<MandateConversationService>()
    private val mailBodyResolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull()),
    )
    private val mailet = OfferTransmittedMailet(tenantService, mailService, mailBodyResolver, conversationService)

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        logoUrl = "https://cdn.ndopify.com/logo.png",
        eSignaturePortalUrl = "https://sign.ndopify.com/",
        currencyCode = "XAF",
        monetaryFormat = "#,###,##0 FCFA",
        dateFormat = "dd/MM/yyyy",
        timeZone = "Africa/Douala",
    )
    private val searchMandate = MandateEntity(
        id = 1L,
        tenantId = 1L,
        customerId = 10L,
        agentId = 20L,
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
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
        title = "Synthetic apartment 120",
        listingType = ListingType.RENTAL,
        price = 180000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
    )
    private val offer = OfferEntity(
        id = 6003L,
        tenantId = 1L,
        mandate = searchMandate,
        listing = listing,
        number = "OFF-2026-000202",
        status = OfferStatus.WITH_OWNER,
        price = 150000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        securityDeposit = 2,
        comment = "Offre synthetique",
        linkId = "00000000-0000-4000-8000-000000006003",
    )
    private val owner = CustomerEntity(
        id = 11L,
        party = PartyEntity(id = 102L, firstName = "Synthetic", lastName = "Owner", email = "owner@example.com"),
    )
    private val agent = AgentEntity(
        id = 30L,
        party = PartyEntity(id = 300L, firstName = "John", lastName = "Doe"),
        whatsappNumber = "+237699000002",
    )

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn(
            MandateConversation(
                subject = "Votre bien : appartement · mandat 20",
                messageId = "mandate-1-20-abc@wutsi.com",
                inReplyTo = "mandate-1-20@wutsi.com",
                references = listOf("mandate-1-20@wutsi.com"),
            ),
        ).whenever(conversationService).of(20L)
        doReturn("0101-abc@email.amazonses.com").whenever(mailService).send(any())
    }

    @Test
    fun `sends in the listing agent's voice on the listing mandate's conversation`() {
        assertTrue(mailet.send(offer, listingMandate, owner, agent))

        val email = captured()
        assertEquals("owner@example.com", email.recipient.email)
        assertEquals("Synthetic Owner", email.recipient.displayName)
        assertEquals("John Doe", email.sender?.displayName)
        assertEquals("", email.sender?.email) // The tenant's address, filled by the mail service
        assertEquals("Votre bien : appartement · mandat 20", email.subject)
        assertEquals("mandate-1-20-abc@wutsi.com", email.messageId)
        assertEquals("mandate-1-20@wutsi.com", email.inReplyTo)
        verify(conversationService).of(20L)
        verify(conversationService, never()).recordRoot(any(), any())
    }

    @Test
    fun `names the property, the number and the portal button`() {
        mailet.send(offer, listingMandate, owner, agent)

        val body = captured().body
        assertTrue(body.contains("Synthetic apartment 120"))
        assertTrue(body.contains("OFF-2026-000202"))
        assertTrue(body.contains("https://sign.ndopify.com/offers/00000000-0000-4000-8000-000000006003"))
        assertTrue(body.contains("Lire l'offre"))
    }

    @Test
    fun `carries no term, figure, document, buyer contact nor deadline`() {
        mailet.send(offer, listingMandate, owner, agent)

        val body = captured().body
        listOf("150", "180", "FCFA", "Offre synthetique", "Synthetic Customer", "customer@example.com")
            .forEach { word -> assertFalse(body.contains(word), "no '$word' in the e-mail") }
        assertFalse(body.contains("jusqu'au")) // No deadline
    }

    @Test
    fun `no portal - nothing is sent`() {
        doReturn(tenant.copy(eSignaturePortalUrl = null)).whenever(tenantService).findById(1L)

        assertFalse(mailet.send(offer, listingMandate, owner, agent))

        verify(mailService, never()).send(any())
    }

    @Test
    fun `no owner e-mail - nothing is sent`() {
        assertFalse(mailet.send(offer, listingMandate, owner.copy(party = owner.party.copy(email = " ")), agent))

        verify(mailService, never()).send(any())
    }

    @Test
    fun `the first owner e-mail records the conversation's root`() {
        doReturn(
            MandateConversation("Votre bien : appartement · mandat 20", "mandate-1-20@wutsi.com", null, emptyList()),
        ).whenever(conversationService).of(20L)

        mailet.send(offer, listingMandate, owner, agent)

        verify(conversationService).recordRoot(20L, "0101-abc@email.amazonses.com")
    }

    private fun captured(): Email {
        val captor = argumentCaptor<Email>()
        verify(mailService).send(captor.capture())
        return captor.firstValue
    }
}
