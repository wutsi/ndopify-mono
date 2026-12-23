package com.wutsi.ndopify.visit.server.mail

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.atLeastOnce
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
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
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.EmailCalendar
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.mockMailImageService
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import com.wutsi.ndopify.visit.dto.VisitParty
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.visit.server.domain.VisitEntity
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VisitOwnerMailetTest {
    private val tenantService = mock<TenantService>()
    private val mailService = mock<MailService>()
    private val mailBodyResolver = mock<MailBodyResolver>()
    private val listingImageService = mock<ListingImageService>()
    private val imageService = mockMailImageService()
    private val visitCalendar = mock<VisitCalendar>()
    private val mailet =
        VisitOwnerMailet(tenantService, mailService, mailBodyResolver, listingImageService, imageService, visitCalendar)

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        logoUrl = "https://cdn.ndopify.com/logo.png",
        partnerCentralUrl = "https://partner.ndopify.com",
        publicPortalUrl = "https://www.ndopify.com",
        dateFormat = "dd/MM/yyyy",
        timeFormat = "HH:mm",
        timeZone = "Africa/Douala",
    )

    // The listing agent, B: the sender the Owner's e-mail speaks in the voice of
    private val listingAgent = AgentEntity(
        id = 30L,
        party = PartyEntity(id = 300L, firstName = "John", lastName = "Doe", email = "john.doe@gmail.com"),
        whatsappNumber = "+237677889900",
    )

    // The search agent, A: never named in the Owner's e-mail, even in co-brokerage
    private val searchAgent = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible", email = "kim.possible@gmail.com"),
        whatsappNumber = "+237699000001",
    )

    // The Owner: the Listing mandate's customer
    private val owner = CustomerEntity(
        id = 11L,
        party = PartyEntity(id = 400L, firstName = "Alice", lastName = "Martin", email = "alice@gmail.com"),
    )

    private val listing = ListingEntity(
        id = 101L,
        title = "Villa Bastos",
        agent = listingAgent,
        mandate = MandateEntity(
            id = 11L,
            tenantId = 1L,
            customerId = 11L,
            mandateType = MandateType.LISTING,
            listingType = ListingType.RENTAL,
        ),
    )
    private val visit = VisitEntity(
        id = 1L,
        tenantId = 1L,
        mandateId = 1L,
        listingId = 101L,
        agentId = 30L,
        customerId = 10L,
        status = VisitStatus.CONFIRMED,
        type = VisitType.ON_SITE,
        scheduledAt = date(2026, 12, 2, 10, 0),
        code = "1234",
        note = "Client pressé",
    )
    private val contactCalendar = EmailCalendar(
        content = "BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n".toByteArray(),
        method = "REQUEST",
    )
    private val cancelCalendar = EmailCalendar(
        content = "BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n".toByteArray(),
        method = "CANCEL",
    )

    @BeforeTest
    fun setUp() {
        doReturn(ListingImageEntity(id = 7L, url = "https://cdn.ndopify.com/7.jpg"))
            .whenever(listingImageService).cover(any())
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn("<html>owner</html>").whenever(mailBodyResolver).resolve(any(), any())
    }

    @Test
    fun `AC1 - the owner receives the confirmation from the listing agent with the listing mandate suffix`() {
        mailet.sendConfirmed(visit, listing, owner)

        val email = email("alice@gmail.com")
        assertEquals("Alice Martin", email.recipient.displayName)
        assertEquals("John Doe", email.sender?.displayName)
        assertEquals("Une visite de votre bien est confirmée le 02/12/2026 · mandat 11", email.subject)
        assertEquals("<html>owner</html>", email.body)
        val context = context(VisitOwnerMailet.TEMPLATE_CONFIRMED)
        assertEquals("Villa Bastos", context["listing_title"])
        assertEquals("02/12/2026", context["visit_date"])
        assertEquals("10:00", context["visit_time"])
        assertEquals("Sur place", context["type_label"])
        assertEquals(true, context["on_site"])
        assertEquals(false, context["co_brokerage"])
        assertEquals("John Doe", context["agent_full_name"])
        assertEquals(true, context["agent_customer_email"])
        assertTrue((context["agent_whatsapp_reply_url"] as String).startsWith("https://wa.me/237677889900"))
        assertNull(context["visit_url"])
        assertFalse(context.toString().contains("Secret Client"))
        assertFalse(context.toString().contains("secret@example.com"))
        assertFalse(context.toString().contains("1234"))
        assertFalse(context.toString().contains("Client pressé"))
    }

    @Test
    fun `AC1 - a co-brokerage confirmation comes from the listing agent and never names the organizing agent`() {
        mailet.sendConfirmed(visit.copy(agentId = 20L), listing, owner)

        val email = email("alice@gmail.com")
        assertEquals("John Doe", email.sender?.displayName)
        assertEquals("Une visite de votre bien est confirmée le 02/12/2026 · mandat 11", email.subject)
        val context = context(VisitOwnerMailet.TEMPLATE_CONFIRMED)
        assertEquals(true, context["co_brokerage"])
        assertEquals("John Doe", context["agent_full_name"])
        assertFalse(context.toString().contains("Kim Possible"))
        assertFalse(context.toString().contains("kim.possible@gmail.com"))
        assertFalse(context.toString().contains("Secret Client"))
    }

    @Test
    fun `AC1 - a video confirmation says video on site`() {
        mailet.sendConfirmed(visit.copy(type = VisitType.VIDEO), listing, owner)

        val context = context(VisitOwnerMailet.TEMPLATE_CONFIRMED)
        assertEquals("Visite vidéo", context["type_label"])
        assertEquals(false, context["on_site"])
    }

    @Test
    fun `AC2 - the owner receives the cancellation with no reason nor actor`() {
        mailet.sendCancelled(
            visit.copy(
                status = VisitStatus.CANCELLED,
                cancelledBy = VisitParty.CUSTOMER,
                cancellationReason = "Empêchement",
            ),
            listing,
            owner,
        )

        val email = email("alice@gmail.com")
        assertEquals("John Doe", email.sender?.displayName)
        assertEquals("La visite de votre bien du 02/12/2026 est annulée · mandat 11", email.subject)
        val context = context(VisitOwnerMailet.TEMPLATE_CANCELLED)
        assertEquals("Villa Bastos", context["listing_title"])
        assertEquals("02/12/2026", context["visit_date"])
        assertEquals("10:00", context["visit_time"])
        assertEquals("Sur place", context["type_label"])
        assertNull(context["visit_url"])
        assertFalse(context.toString().contains("Empêchement"))
        assertFalse(context.toString().contains("cancelled_by_label"))
        assertFalse(context.toString().contains("Secret Client"))
        assertFalse(context.toString().contains("1234"))
    }

    @Test
    fun `AC4 - the owner context carries no visiting customer nor counterpart agent detail`() {
        mailet.sendConfirmed(visit.copy(agentId = 20L), listing, owner)

        val context = context(VisitOwnerMailet.TEMPLATE_CONFIRMED)
        val serialized = context.toString()
        assertFalse(serialized.contains("Ray"))
        assertFalse(serialized.contains("Secret Client"))
        assertFalse(serialized.contains("secret@example.com"))
        assertFalse(serialized.contains("+237600000001"))
        assertFalse(serialized.contains("1234"))
        assertFalse(serialized.contains("Client pressé"))
        assertFalse(serialized.contains("Kim Possible"))
        assertFalse(serialized.contains("agent_profile_url"))
        assertFalse(context.containsKey("place"))
        assertFalse(context.containsKey("landmark"))
    }

    @Test
    fun `a listing without title falls back to its id`() {
        mailet.sendConfirmed(visit, listing.copy(title = null), owner)

        assertEquals("Bien n° 101", context(VisitOwnerMailet.TEMPLATE_CONFIRMED)["listing_title"])
    }

    @Test
    fun `no WhatsApp - no reply button`() {
        mailet.sendConfirmed(visit, listing.copy(agent = listingAgent.copy(whatsappNumber = null)), owner)

        assertNull(context(VisitOwnerMailet.TEMPLATE_CONFIRMED)["agent_whatsapp_reply_url"])
    }

    @Test
    fun `AC4 - the owner confirmation carries the request calendar without location for the owner and the listing agent`() {
        val onSiteListing = listing.copy(neighborhoodId = 1001L, cityId = 2370201L, landmark = "Rue 1.234, Bonapriso")
        val attendees = listOf("alice@gmail.com", "john.doe@gmail.com")
        doReturn(contactCalendar).whenever(visitCalendar)
            .request(visit, onSiteListing, tenant, attendees, includeLocation = false)

        mailet.sendConfirmed(visit, onSiteListing, owner)

        verify(visitCalendar).request(visit, onSiteListing, tenant, attendees, includeLocation = false)
        val email = email("alice@gmail.com")
        assertEquals(contactCalendar, email.calendar)
        assertEquals(emptyList(), email.attachments)
    }

    @Test
    fun `AC4 - the owner cancellation carries the cancel calendar without location`() {
        val cancelled = visit.copy(
            status = VisitStatus.CANCELLED,
            cancelledBy = VisitParty.CUSTOMER,
            cancellationReason = "Empêchement",
        )
        val attendees = listOf("alice@gmail.com", "john.doe@gmail.com")
        doReturn(cancelCalendar).whenever(visitCalendar)
            .cancel(cancelled, listing, tenant, attendees, includeLocation = false)

        mailet.sendCancelled(cancelled, listing, owner)

        verify(visitCalendar).cancel(cancelled, listing, tenant, attendees, includeLocation = false)
        val email = email("alice@gmail.com")
        assertEquals(cancelCalendar, email.calendar)
        assertEquals(emptyList(), email.attachments)
    }

    private fun email(recipient: String): Email {
        val captor = argumentCaptor<Email>()
        verify(mailService, atLeastOnce()).send(captor.capture())
        return captor.allValues.single { it.recipient.email == recipient }
    }

    private fun context(template: String): Map<String, Any?> {
        val captor = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver, atLeastOnce()).resolve(eq(template), captor.capture())
        return captor.lastValue
    }

    private fun date(year: Int, month: Int, day: Int, hour: Int, minute: Int): Date =
        Date.from(
            LocalDateTime.of(year, month, day, hour, minute)
                .atZone(ZoneId.of("Africa/Douala"))
                .toInstant(),
        )
}
