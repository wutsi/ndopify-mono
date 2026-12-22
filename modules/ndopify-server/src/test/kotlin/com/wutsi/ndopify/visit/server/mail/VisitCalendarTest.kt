package com.wutsi.ndopify.visit.server.mail

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.platform.mail.EmailAttachment
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.visit.server.domain.VisitEntity
import org.springframework.mail.javamail.JavaMailSender
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VisitCalendarTest {
    private val locationService = mock<LocationService>()
    private val mailService = MailService(mock<JavaMailSender>(), "no-reply@wutsi.com")
    private val clock = Clock.fixed(Instant.parse("2026-12-01T08:30:00Z"), ZoneOffset.UTC)
    private val calendar = VisitCalendar(locationService, mailService, clock)

    private val tenant = TenantEntity(id = 1L, name = "Ndopify")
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
        doReturn(LocationEntity(id = 2370201L, name = "Yaounde")).whenever(locationService).findByIdOrNull(2370201L)
        doReturn(LocationEntity(id = 1001L, name = "Bastos")).whenever(locationService).findByIdOrNull(1001L)
    }

    @Test
    fun `AC1 - publish builds the on-site visit calendar attachment`() {
        val attachment = assertNotNull(calendar.publish(visit, listing, tenant))

        assertEquals("visite-1.ics", attachment.name)
        assertEquals("text/calendar; charset=UTF-8; method=PUBLISH", attachment.contentType)
        val lines = lines(attachment)
        assertEquals("BEGIN:VCALENDAR", lines.first())
        assertEquals("END:VCALENDAR", lines.last())
        assertTrue(lines.contains("VERSION:2.0"))
        assertTrue(lines.contains("PRODID:-//Ndopify//Visite//FR"))
        assertTrue(lines.contains("CALSCALE:GREGORIAN"))
        assertTrue(lines.contains("METHOD:PUBLISH"))
        assertTrue(lines.contains("BEGIN:VEVENT"))
        assertTrue(lines.contains("END:VEVENT"))
        assertTrue(lines.contains("UID:visite-1-1@ndopify.com"))
        assertTrue(lines.contains("DTSTAMP:20261201T083000Z"))
        assertTrue(lines.contains("DTSTART:20261202T090000Z"))
        assertTrue(lines.contains("DTEND:20261202T100000Z"))
        assertTrue(lines.contains("SEQUENCE:0"))
        assertTrue(lines.contains("STATUS:CONFIRMED"))
        assertTrue(lines.contains("SUMMARY:Visite : Nice apartment"))
        assertTrue(lines.contains("LOCATION:Bastos\\, Yaounde — près de Rue 1.234\\, Bonapriso"))
        assertTrue(lines.contains("DESCRIPTION:Visite sur place du bien Nice apartment."))
        assertTrue(lines.contains("ORGANIZER;CN=\"Ndopify\":mailto:no-reply@wutsi.com"))
    }

    @Test
    fun `AC2 - cancel builds the matching cancellation attachment`() {
        val published = assertNotNull(calendar.publish(visit, listing, tenant))
        val cancelled = assertNotNull(calendar.cancel(visit, listing, tenant))

        assertEquals("visite-1.ics", cancelled.name)
        assertEquals("text/calendar; charset=UTF-8; method=CANCEL", cancelled.contentType)
        val cancelledLines = lines(cancelled)
        val publishedLines = lines(published)
        assertTrue(cancelledLines.contains("METHOD:CANCEL"))
        assertTrue(cancelledLines.contains("SEQUENCE:1"))
        assertTrue(cancelledLines.contains("STATUS:CANCELLED"))
        listOf(
            "UID:visite-1-1@ndopify.com",
            "DTSTART:20261202T090000Z",
            "DTEND:20261202T100000Z",
            "SUMMARY:Visite : Nice apartment",
            "LOCATION:Bastos\\, Yaounde — près de Rue 1.234\\, Bonapriso",
            "DESCRIPTION:Visite sur place du bien Nice apartment.",
            "ORGANIZER;CN=\"Ndopify\":mailto:no-reply@wutsi.com",
        ).forEach { line ->
            assertTrue(cancelledLines.contains(line), "cancel carries $line")
            assertTrue(publishedLines.contains(line), "publish carries $line")
        }
    }

    @Test
    fun `AC2 - the reminder repeats the same published event`() {
        val first = lines(assertNotNull(calendar.publish(visit, listing, tenant)))
        val reminder = lines(assertNotNull(calendar.publish(visit, listing, tenant)))

        assertEquals(first, reminder)
        assertTrue(reminder.contains("UID:visite-1-1@ndopify.com"))
        assertTrue(reminder.contains("SEQUENCE:0"))
        assertTrue(reminder.contains("STATUS:CONFIRMED"))
    }

    @Test
    fun `AC3 - a video visit has no LOCATION and its video texts`() {
        val attachment = assertNotNull(calendar.publish(visit.copy(type = VisitType.VIDEO), listing, tenant))

        val lines = lines(attachment)
        assertTrue(lines.none { it.startsWith("LOCATION:") })
        assertTrue(lines.contains("SUMMARY:Visite vidéo : Nice apartment"))
        assertTrue(lines.contains("DESCRIPTION:Visite vidéo (appel WhatsApp) du bien Nice apartment."))
    }

    @Test
    fun `AC3 - the calendar carries no address, check-in code, token or name`() {
        val content = text(assertNotNull(calendar.publish(visit, listing, tenant)))

        assertFalse(content.contains("Derrière la pharmacie"), "the access directions stay out")
        assertFalse(content.contains("1234"), "the check-in code stays out")
        assertFalse(content.contains("Ray"), "no customer name")
        assertFalse(content.contains("Kim"), "no agent name")
        assertFalse(content.contains("/visits/"), "no visit-page link")
        assertFalse(content.contains("token"))
    }

    @Test
    fun `AC3 - a visit without a scheduled slot produces no attachment`() {
        assertNull(calendar.publish(visit.copy(scheduledAt = null), listing, tenant))
        assertNull(calendar.cancel(visit.copy(scheduledAt = null), listing, tenant))
    }

    @Test
    fun `AC3 - a blank Location and includeLocation false omit LOCATION`() {
        val noLocation = listing.copy(neighborhoodId = null, cityId = -1L, landmark = null)
        assertTrue(lines(assertNotNull(calendar.publish(visit, noLocation, tenant))).none { it.startsWith("LOCATION:") })

        val hidden = assertNotNull(calendar.publish(visit, listing, tenant, includeLocation = false))
        assertTrue(lines(hidden).none { it.startsWith("LOCATION:") })
        val hiddenCancel = assertNotNull(calendar.cancel(visit, listing, tenant, includeLocation = false))
        assertTrue(lines(hiddenCancel).none { it.startsWith("LOCATION:") })
    }

    @Test
    fun `AC4 - every line ends with CRLF`() {
        val raw = text(assertNotNull(calendar.publish(visit, listing, tenant)))

        assertTrue(raw.endsWith("\r\n"))
        assertFalse(raw.replace("\r\n", "").contains("\n"), "no bare LF")
        assertFalse(raw.replace("\r\n", "").contains("\r"), "no bare CR")
    }

    @Test
    fun `AC4 - TEXT values are escaped`() {
        val tricky = listing.copy(
            title = "Appart, \"A\"; B\\C\nétage",
            landmark = "près; de, tout",
        )
        val lines = lines(assertNotNull(calendar.publish(visit, tricky, tenant)))

        assertTrue(lines.contains("SUMMARY:Visite : Appart\\, \"A\"\\; B\\\\C\\nétage"))
        assertTrue(lines.contains("DESCRIPTION:Visite sur place du bien Appart\\, \"A\"\\; B\\\\C\\nétage."))
        assertTrue(lines.contains("LOCATION:Bastos\\, Yaounde — près de près\\; de\\, tout"))
    }

    @Test
    fun `AC4 - the ORGANIZER parameter is quoted and caret-encoded per RFC 6868`() {
        val lines = lines(assertNotNull(calendar.publish(visit, listing, tenant.copy(name = "Ndo \"1\"^2\nB"))))

        assertTrue(lines.contains("ORGANIZER;CN=\"Ndo ^'1^'^^2^nB\":mailto:no-reply@wutsi.com"))
    }

    @Test
    fun `AC4 - long lines fold at 75 octets without splitting a UTF-8 character`() {
        val title = "é".repeat(60) + " " + "Appartement".repeat(12)
        val attachment = assertNotNull(calendar.publish(visit, listing.copy(title = title), tenant))
        val raw = text(attachment)
        val physical = raw.removeSuffix("\r\n").split("\r\n")

        physical.forEach { line ->
            assertTrue(line.toByteArray(StandardCharsets.UTF_8).size <= 75, "line exceeds 75 octets: $line")
        }
        assertTrue(physical.any { it.startsWith(" ") }, "a folded line continues with one space")
        assertFalse(raw.contains('\uFFFD'), "no character was split")
        val logical = unfold(raw)
        assertTrue(logical.contains("SUMMARY:Visite : $title"))
    }

    @Test
    fun `AC4 - a blank title falls back to Bien n with its id`() {
        val lines = lines(assertNotNull(calendar.publish(visit, listing.copy(title = " "), tenant)))

        assertTrue(lines.contains("SUMMARY:Visite : Bien n° 101"))
        assertTrue(lines.contains("DESCRIPTION:Visite sur place du bien Bien n° 101."))
    }

    private fun text(attachment: EmailAttachment): String = String(attachment.content, StandardCharsets.UTF_8)

    private fun unfold(raw: String): String = raw.removeSuffix("\r\n").replace("\r\n ", "")

    private fun lines(attachment: EmailAttachment): List<String> = unfold(text(attachment)).split("\r\n")

    private fun date(year: Int, month: Int, day: Int, hour: Int, minute: Int): Date =
        Date.from(
            LocalDateTime.of(year, month, day, hour, minute)
                .atZone(ZoneId.of("Africa/Douala"))
                .toInstant(),
        )
}
