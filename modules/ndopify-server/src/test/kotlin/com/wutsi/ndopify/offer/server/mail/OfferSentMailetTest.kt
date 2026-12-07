package com.wutsi.ndopify.offer.server.mail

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
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import java.net.URLDecoder
import java.time.Instant
import java.util.Date
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** The buyer's e-mail, in his agent's voice: the property, the number, the deadline and the link to the portal. */
class OfferSentMailetTest {
    private val tenantService = mock<TenantService>()
    private val mailService = mock<MailService>()
    private val mailBodyResolver = mock<MailBodyResolver>()
    private val conversationService = mock<MandateConversationService>()
    private val mailet = OfferSentMailet(tenantService, mailService, mailBodyResolver, conversationService)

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
    private val mandate = MandateEntity(
        id = 1L,
        tenantId = 1L,
        customerId = 10L,
        agentId = 20L,
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
    )
    private val listing = ListingEntity(id = 101L, title = "Synthetic apartment", listingType = ListingType.RENTAL)
    private val deadline = Date.from(Instant.parse("2026-12-12T10:00:00Z"))
    private val offer = OfferEntity(
        id = 5001L,
        tenantId = 1L,
        mandate = mandate,
        listing = listing,
        number = "OFF-2026-000100",
        status = OfferStatus.AWAITING_BUYER,
        price = 150000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        leaseTerm = 6,
        comment = "Offre synthetique",
        linkId = "5c4f3e2d-1b0a-4f9e-8d7c-6b5a4f3e2d1c",
        deadline = deadline,
    )
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, firstName = "Synthetic", lastName = "Customer", email = "customer@example.com"),
    )
    private val agent = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible"),
        whatsappNumber = "+237699000001",
    )

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn("<html>offer</html>").whenever(mailBodyResolver).resolve(any(), any())
        doReturn(
            MandateConversation(
                subject = "Votre recherche : appartement · mandat 1",
                messageId = "mandate-1-1-abc@wutsi.com",
                inReplyTo = "mandate-1-1@wutsi.com",
                references = listOf("mandate-1-1@wutsi.com"),
            ),
        ).whenever(conversationService).of(1L)
    }

    @Test
    fun `sends in the agent's voice on the mandate's conversation`() {
        mailet.send(offer, customer, agent)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("customer@example.com", email.firstValue.recipient.email)
        assertEquals("Synthetic Customer", email.firstValue.recipient.displayName)
        assertEquals("Kim Possible", email.firstValue.sender?.displayName)
        assertEquals("", email.firstValue.sender?.email) // The tenant's address, filled by the mail service
        assertEquals("Votre recherche : appartement · mandat 1", email.firstValue.subject)
        assertEquals("mandate-1-1-abc@wutsi.com", email.firstValue.messageId)
        assertEquals("mandate-1-1@wutsi.com", email.firstValue.inReplyTo)
        assertEquals(listOf("mandate-1-1@wutsi.com"), email.firstValue.references)
        assertEquals("<html>offer</html>", email.firstValue.body)
        verify(conversationService, never()).recordRoot(any(), any())
    }

    @Test
    fun `names the property, the number and the date-only deadline`() {
        mailet.send(offer, customer, agent)

        val context = context()
        assertEquals("Synthetic Customer", context["recipient_name"])
        assertEquals("Synthetic apartment", context["listing_title"])
        assertEquals("OFF-2026-000100", context["offer_number"])
        assertEquals(TenantFormatter(tenant).date(deadline), context["deadline"])
        assertEquals("12/12/2026", context["deadline"])
        assertEquals(true, context["agent_customer_email"])
        assertEquals("Kim Possible", context["agent_full_name"])
        assertEquals(
            "Bonjour, je vous réponds au sujet de l'offre OFF-2026-000100.",
            URLDecoder.decode((context["agent_whatsapp_reply_url"] as String).substringAfter("?text="), "UTF-8"),
        )
    }

    @Test
    fun `the button and its fallback point to the offer's page on the portal`() {
        mailet.send(offer, customer, agent)

        assertEquals("https://sign.ndopify.com/offers/5c4f3e2d-1b0a-4f9e-8d7c-6b5a4f3e2d1c", context()["offer_url"])
        assertEquals(context()["offer_url"], context()["link_url"])
    }

    @Test
    fun `no portal - no button nor fallback`() {
        doReturn(tenant.copy(eSignaturePortalUrl = null)).whenever(tenantService).findById(1L)

        mailet.send(offer, customer, agent)

        assertNull(context()["offer_url"])
        assertNull(context()["link_url"])
    }

    @Test
    fun `carries no term, figure nor document`() {
        mailet.send(offer, customer, agent)

        val values = context().values.map { it.toString() }
        assertFalse(values.any { it.contains("150") }, "no price")
        assertFalse(values.any { it.contains("Offre synthetique") }, "no comment")
        assertFalse(context().keys.any { it.contains("price") || it.contains("document") || it.contains("comment") })
    }

    @Test
    fun `blank title`() {
        mailet.send(offer.copy(listing = listing.copy(title = "")), customer, agent)

        assertEquals("Bien n° 101", context()["listing_title"])
    }

    @Test
    fun `the first customer e-mail records the relay's id`() {
        doReturn(
            MandateConversation("Votre recherche : appartement · mandat 1", "mandate-1-1@wutsi.com", null, emptyList()),
        ).whenever(conversationService).of(1L)
        doReturn("0101-abc@email.amazonses.com").whenever(mailService).send(any())

        mailet.send(offer, customer, agent)

        verify(conversationService).recordRoot(1L, "0101-abc@email.amazonses.com")
    }

    private fun context(): Map<String, Any?> {
        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq(OfferSentMailet.TEMPLATE), context.capture())
        return context.firstValue
    }
}
