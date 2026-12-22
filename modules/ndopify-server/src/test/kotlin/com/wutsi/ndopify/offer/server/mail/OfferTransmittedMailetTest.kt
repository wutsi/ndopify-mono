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
    private val mailBodyResolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull()),
    )
    private val mailet = OfferTransmittedMailet(tenantService, mailService, mailBodyResolver)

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
    }

    @Test
    fun `sends in the listing agent's voice with the offer subject`() {
        assertTrue(mailet.send(offer, listingMandate, owner, agent))

        val email = captured()
        assertEquals("owner@example.com", email.recipient.email)
        assertEquals("Synthetic Owner", email.recipient.displayName)
        assertEquals("John Doe", email.sender?.displayName)
        assertEquals("", email.sender?.email) // The tenant's address, filled by the mail service
        assertEquals("Une offre n° OFF-2026-000202 vous a été transmise · mandat 20", email.subject)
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

    private fun captured(): Email {
        val captor = argumentCaptor<Email>()
        verify(mailService).send(captor.capture())
        return captor.firstValue
    }
}
