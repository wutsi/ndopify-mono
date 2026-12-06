package com.wutsi.ndopify.offer.server.mail

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferSignatureEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.EmailAttachment
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** The final PDF to both customers, in the platform's voice: one attachment, no link, no figure, no other side. */
class OfferFinalMailetTest {
    private val tenantService = mock<TenantService>()
    private val mailService = mock<MailService>()
    private val mailBodyResolver = mock<MailBodyResolver>()
    private val mailet = OfferFinalMailet(tenantService, mailService, mailBodyResolver)

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        logoUrl = "https://cdn.ndopify.com/logo.png",
        currencyCode = "XAF",
        monetaryFormat = "#,###,##0 FCFA",
        dateFormat = "dd/MM/yyyy",
        timeZone = "Africa/Douala",
    )
    private val listing = ListingEntity(id = 101L, title = "Appartement meublé", listingType = ListingType.RENTAL)
    private val offer = OfferEntity(
        id = 12L,
        tenantId = 1L,
        listing = listing,
        number = "OFF-2026-000042",
        price = 235000,
        currencyCode = "XAF",
    )
    private val buyer = OfferSignatureEntity(
        offerId = 12L,
        role = OfferSignatureRole.BUYER,
        decision = OfferSignatureDecision.SIGNED,
        legalName = "Sandrine Eboa",
        legalEmail = "buyer@example.com",
    )
    private val owner = OfferSignatureEntity(
        offerId = 12L,
        role = OfferSignatureRole.OWNER,
        decision = OfferSignatureDecision.SIGNED,
        legalName = "Proprietaire Secret",
        legalEmail = "owner@example.com",
    )
    private val pdf = "%PDF-final".toByteArray()
    private val attachment = EmailAttachment("offre-OFF-2026-000042.pdf", pdf, "application/pdf")

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn("<html>final</html>").whenever(mailBodyResolver).resolve(any(), any())
    }

    @Test
    fun `the buyer's approved copy`() {
        mailet.send(offer, buyer, OfferSignatureRole.BUYER, owner, attachment)

        val email = email()
        assertEquals("buyer@example.com", email.recipient.email)
        assertEquals("Sandrine Eboa", email.recipient.displayName)
        assertEquals("Ndopify: le document final de l'offre n° OFF-2026-000042", email.subject)
        assertEquals(1, email.attachments.size)
        assertEquals("offre-OFF-2026-000042.pdf", email.attachments[0].name)
        assertEquals("application/pdf", email.attachments[0].contentType)
        assertContentEquals(pdf, email.attachments[0].content)

        val context = context()
        assertEquals(true, context["buyer"])
        assertEquals(true, context["approved"])
        assertEquals("Sandrine Eboa", context["recipient_name"])
        assertFalse(context.values.any { it.toString().contains("Proprietaire Secret") }, "no owner name")
    }

    @Test
    fun `the buyer's refused copy`() {
        mailet.send(offer, buyer, OfferSignatureRole.BUYER, owner.copy(decision = OfferSignatureDecision.REFUSED), attachment)

        val context = context()
        assertEquals("Sandrine Eboa", context["recipient_name"])
        assertEquals("buyer@example.com", email().recipient.email)
        assertEquals(true, context["buyer"])
        assertEquals(true, context["refused"])
        assertFalse(context.values.any {
            it.toString().contains("Proprietaire Secret") || it.toString().contains("Kim Possible")
        }, "no owner nor agent name")
    }

    @Test
    fun `the owner's approved copy`() {
        mailet.send(offer, owner, OfferSignatureRole.OWNER, owner, attachment)

        val context = context()
        assertEquals("owner@example.com", email().recipient.email)
        assertEquals("Proprietaire Secret", context["recipient_name"])
        assertEquals(true, context["owner"])
        assertEquals(true, context["approved"])
    }

    @Test
    fun `the owner's relayed refusal`() {
        val relayed = owner.copy(decision = OfferSignatureDecision.REFUSED, relayed = true, relayedByName = "Kim Possible")

        mailet.send(offer, owner, OfferSignatureRole.OWNER, relayed, attachment)

        val context = context()
        assertEquals(true, context["owner"])
        assertEquals(true, context["refused"])
        assertEquals(true, context["relayed"])
        assertFalse(context.values.any { it.toString().contains("Kim Possible") }, "no agent name")
    }

    @Test
    fun `no link, no figure`() {
        mailet.send(offer, buyer, OfferSignatureRole.BUYER, owner, attachment)

        val context = context()
        assertNull(context["offer_url"])
        assertFalse(context.keys.any { it.contains("url") && it != "tenant_logo_url" }, "no link")
        assertFalse(context.values.any { it.toString().contains("235") }, "no figure")
        assertFalse(context.keys.any { it.contains("price") || it.contains("amount") }, "no figure")
    }

    private fun email(): Email {
        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        return email.firstValue
    }

    private fun context(): Map<String, Any?> {
        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq(OfferFinalMailet.TEMPLATE), context.capture())
        return context.firstValue
    }
}
