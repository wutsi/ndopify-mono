package com.wutsi.ndopify.visit.server.mail

import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.platform.mail.EmailAttachment
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.visit.server.domain.VisitEntity
import org.springframework.stereotype.Service
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.Duration
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Builds the iCalendar (`.ics`) file a scheduled visit's e-mails carry: `METHOD:PUBLISH` on the confirmation and the
 * 24 h reminder, `METHOD:CANCEL` on the cancellation. Every e-mail of one visit uses the same UID, so a calendar
 * updates the same event and the cancellation targets it.
 *
 * The event keeps the e-mail's privacy line: the listing's title (never a Customer's or Agent's name), the visit's
 * instant and 1 h length, and — on-site only — the same neighbourhood, city and landmark text as the e-mail; never the
 * exact address, the check-in code or the visit-page token. Times are UTC (no `VTIMEZONE`); the calendar displays the
 * reader's own time zone.
 *
 * [publish] and [cancel] return `null` when the visit has no scheduled slot; `includeLocation = false` omits the place
 * for a copy whose privacy allow-list excludes it.
 */
@Service
class VisitCalendar(
    private val locationService: LocationService,
    private val mailService: MailService,
    private val clock: Clock,
) {
    companion object {
        val DURATION: Duration = Duration.ofHours(1)

        private const val CRLF = "\r\n"
        private const val MAX_LINE_OCTETS = 75
        private val STAMP_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)
    }

    fun publish(
        visit: VisitEntity,
        listing: ListingEntity,
        tenant: TenantEntity,
        includeLocation: Boolean = true,
    ): EmailAttachment? = build(visit, listing, tenant, "PUBLISH", 0, "CONFIRMED", includeLocation)

    fun cancel(
        visit: VisitEntity,
        listing: ListingEntity,
        tenant: TenantEntity,
        includeLocation: Boolean = true,
    ): EmailAttachment? = build(visit, listing, tenant, "CANCEL", 1, "CANCELLED", includeLocation)

    private fun build(
        visit: VisitEntity,
        listing: ListingEntity,
        tenant: TenantEntity,
        method: String,
        sequence: Int,
        status: String,
        includeLocation: Boolean,
    ): EmailAttachment? {
        val scheduledAt = visit.scheduledAt ?: return null
        val title = listing.title?.ifBlank { null } ?: "Bien n° ${listing.id}"
        val video = visit.type == VisitType.VIDEO
        val summary = if (video) "Visite vidéo : $title" else "Visite : $title"
        val description = if (video) {
            "Visite vidéo (appel WhatsApp) du bien $title."
        } else {
            "Visite sur place du bien $title."
        }
        val location = if (includeLocation && !video) location(listing) else null
        val lines = listOfNotNull(
            "BEGIN:VCALENDAR",
            "VERSION:2.0",
            "PRODID:-//Ndopify//Visite//FR",
            "CALSCALE:GREGORIAN",
            "METHOD:$method",
            "BEGIN:VEVENT",
            "UID:visite-${visit.tenantId}-${visit.id}@ndopify.com",
            "DTSTAMP:${STAMP_FORMAT.format(clock.instant())}",
            "DTSTART:${STAMP_FORMAT.format(scheduledAt.toInstant())}",
            "DTEND:${STAMP_FORMAT.format(scheduledAt.toInstant().plus(DURATION))}",
            "SEQUENCE:$sequence",
            "STATUS:$status",
            "SUMMARY:${escapeText(summary)}",
            location?.let { "LOCATION:${escapeText(it)}" },
            "DESCRIPTION:${escapeText(description)}",
            "ORGANIZER;CN=\"${escapeParameter(tenant.name)}\":mailto:${mailService.from}",
            "END:VEVENT",
            "END:VCALENDAR",
        )
        val content = lines.joinToString(CRLF) { fold(it) } + CRLF
        return EmailAttachment(
            name = "visite-${visit.id}.ics",
            content = content.toByteArray(StandardCharsets.UTF_8),
            contentType = "text/calendar; charset=UTF-8; method=$method",
        )
    }

    /** "Bastos, Yaounde — près de Rue 1.234": the e-mail's neighbourhood/city/landmark text, never the address. */
    private fun location(listing: ListingEntity): String? {
        val place = listOfNotNull(
            listing.neighborhoodId?.let { locationService.findByIdOrNull(it)?.name?.ifBlank { null } },
            locationService.findByIdOrNull(listing.cityId)?.name?.ifBlank { null },
        ).joinToString(", ").ifBlank { null } ?: return null
        val landmark = listing.landmark?.trim()?.ifBlank { null }?.let { "près de $it" }
        return if (landmark != null) "$place — $landmark" else place
    }

    /** RFC 5545 TEXT escaping: `\`, `;`, `,` and newlines. */
    private fun escapeText(value: String): String = buildString(value.length) {
        value.replace("\r\n", "\n").replace('\r', '\n').forEach { char ->
            when (char) {
                '\\' -> append("\\\\")
                ';' -> append("\\;")
                ',' -> append("\\,")
                '\n' -> append("\\n")
                else -> append(char)
            }
        }
    }

    /** RFC 6868 caret encoding for a quoted parameter value: `^`, `"` and newlines. */
    private fun escapeParameter(value: String): String = value
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .replace("^", "^^")
        .replace("\"", "^'")
        .replace("\n", "^n")

    /** Folds one logical line at 75 octets per physical line, never inside a multi-byte UTF-8 character. */
    private fun fold(line: String): String {
        val out = StringBuilder(line.length)
        var lineOctets = 0
        var limit = MAX_LINE_OCTETS
        var index = 0
        while (index < line.length) {
            val codePoint = line.codePointAt(index)
            val chars = Character.charCount(codePoint)
            val octets = utf8Length(codePoint)
            if (lineOctets + octets > limit) {
                out.append(CRLF).append(' ')
                lineOctets = 0
                limit = MAX_LINE_OCTETS - 1
            }
            out.append(line, index, index + chars)
            lineOctets += octets
            index += chars
        }
        return out.toString()
    }

    private fun utf8Length(codePoint: Int): Int = when {
        codePoint < 0x80 -> 1
        codePoint < 0x800 -> 2
        codePoint < 0x10000 -> 3
        else -> 4
    }
}
