# Attach a calendar event to visit e-mails — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #861 · **Epic:** none · **Blocked by:** none
**Base:** ec89e93a27bbe7edff3e8b01c2e874a07aabbe3b
**Builds on:** none

**Goal:** Attach a minimal iCalendar (`.ics`) file to every e-mail of a scheduled Visit: `METHOD:PUBLISH` on the
confirmation and 24 h reminder (visiting Customer, organizing Agent, co-brokerage Listing agent), and `METHOD:CANCEL`
on the cancellation, with one UID per Visit so the reminder updates the same event and the cancellation targets it.
The event carries the Listing title, the UTC start and a 1 h length, the Visit type and — on-site only — the same
neighbourhood/city/landmark text as the e-mail; never the exact address, the Check-in code, the visit-page token or
any person's name. E-mails without a scheduled Visit (requested, expired, completed, no-show, feedback, match visit
nudges/reminders) carry none.

**Architecture:** A new `@Service VisitCalendar` in `visit/server/mail/` owns the RFC 5545 text writer (CRLF, 75-octet
folding without splitting a UTF-8 character, TEXT and parameter escaping), the UID/sequence/status rule, the French
summary/description, the Location text and the `EmailAttachment` content type. The four visit mailets inject it and
pass `attachments = listOfNotNull(visitCalendar.publish/cancel(visit, listing, tenant))` to their `Email`; their
bodies, templates, recipients, senders and subjects stay untouched. `MailService.from` becomes a public read-only
`val` for the `ORGANIZER` address; `MailService`'s attachment branch and `EmailAttachment` are unchanged. This plan
starts from the four visit mailets as #856 left them on `main` (no conversation service, no threading fields on
`Email`, `mailService.send` returns `Unit`, every subject built through `MandateMailLabels.mandateSubject`) and never
re-adds threading. #858 has landed too: its `VisitOwnerMailet` exists on `main` and is not wired here — the Owner copy
takes the same attachment with `includeLocation = false` as a follow-up.

**Tech Stack:** Kotlin, Spring Boot 4, Jakarta Mail / JavaMail (MIME attachment), JUnit 5 + `kotlin.test`,
mockito-kotlin, GreenMail, Maven (ktlint + JaCoCo).

**Spec:** [story #861](https://github.com/wutsi/ndopify-mono/issues/861) — its enriched body (AC1–AC5, assumptions,
out of scope) is the design artifact — and [the approved visit calendar design](../specs/2026-12-22-visit-calendar-design.md).
`UI: no` (server-only e-mail attachment; no page, prototype, endpoint, DTO or schema change; no PRD).
Glossary terms used: **Visit** (*Visite*), **On-site visit** (*Visite sur place*), **Video visit** (*Visite vidéo*),
**Listing** (*Annonce*), **Property** (*Bien*), **Customer** (*Client*), **Owner** (*Propriétaire*), **Agent**
(*Agent*), **Co-brokerage** (*Co-courtage*), **Check-in code** (*Code de visite*), **Location** (*Localité*),
**Tenant** (*Tenant*), **Listing mandate** (*Mandat de mise en vente / en location*).

## File Structure

**Main sources (`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/`):**

- `visit/server/mail/VisitCalendar.kt` — **create**; the iCalendar builder: `publish`, `cancel`, UID/sequence rule,
  French event text, Location text (neighbourhood, city, landmark), RFC 5545 writing helpers.
- `visit/server/mail/VisitConfirmedMailet.kt` — **modify**; inject `VisitCalendar`; add the PUBLISH attachment to the
  customer and the agent confirmation e-mails.
- `visit/server/mail/VisitReminderMailet.kt` — **modify**; inject `VisitCalendar`; add the PUBLISH attachment to
  `sendCustomer` and `sendAgent`.
- `visit/server/mail/VisitCancelledMailet.kt` — **modify**; inject `VisitCalendar`; add the CANCEL attachment to
  `sendToCustomer` and `sendToAgent`.
- `visit/server/mail/CoBrokerageVisitMailet.kt` — **modify**; inject `VisitCalendar`; add PUBLISH to `sendConfirmed`
  and `sendReminder`, CANCEL to `sendCancelled`, none to `sendNoShow`.
- `platform/mail/MailService.kt` — **modify**; make `from` a public read-only `val` (the `ORGANIZER` address). The
  constructor, the MIME attachment branch and `send` stay as #856 leaves them.

**Tests (`modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/`):**

- `visit/server/mail/VisitCalendarTest.kt` — **create**; AC1–AC4 unit tests of `publish`/`cancel` content, privacy,
  edge cases, escaping and folding.
- `visit/server/mail/VisitConfirmedMailetTest.kt` — **modify**; constructor and `VisitCalendar` mock; AC1 test that
  both confirmation copies carry the returned attachment.
- `visit/server/mail/VisitReminderMailetTest.kt` — **modify**; constructor and `VisitCalendar` mock; AC1 tests for
  `sendCustomer` and `sendAgent`.
- `visit/server/mail/VisitCancelledMailetTest.kt` — **modify**; constructor and `VisitCalendar` mock; AC2 tests for
  `sendToCustomer` and `sendToAgent`.
- `visit/server/mail/CoBrokerageVisitMailetTest.kt` — **modify**; constructor and `VisitCalendar` mock; AC1 tests for
  confirmed and reminder, AC2 for cancelled, AC5 for no-show.
- `visit/server/mail/VisitRequestedMailetTest.kt`, `VisitExpiredMailetTest.kt`, `VisitCompletedMailetTest.kt`,
  `VisitNoShowMailetTest.kt`, `VisitFeedbackMailetTest.kt`,
  `match/server/mail/MatchVisitReminderMailetTest.kt`, `MatchVisitAgentNudgeMailetTest.kt` — **modify**; one AC5 test
  each asserting the e-mail carries no attachment.
- `platform/mail/MailServiceTest.kt` — **modify**; AC1 test that a `text/calendar` attachment arrives as a
  `Content-Disposition: attachment` part with its type parameters and UTF-8 bytes intact.

**Untouched:** `ndopify-dto`, `ndopify-web-core`, `ndopify-partner-central`, `ndopify-web`, `ndopify-esignature`,
`ndopify-cli`, `ndopify-demo`; `Email.kt`, `EmailAttachment.kt`; every e-mail template under `resources/mail/`;
`VisitNotificationService`, the notifiers and botlets; every Flyway migration; `modules/ndopify-server/AGENTS.md`;
`GLOSSARY.md`.

## Global Constraints

- **Scope and compatibility** (YAGNI-1, YAGNI-2, API-3, DATA-2, DATA-3, BIND-1): `ndopify-server` only; no DTO,
  endpoint, route, job, event payload, migration or UI change. `EmailAttachment` and `MailService`'s attachment
  branch keep their behaviour and content types; the only platform change is exposing `MailService.from`. No new
  dependency: the RFC 5545 writer is a small private helper set inside `VisitCalendar`.
- **One calendar writer** (SOC-1, KISS-1, KISS-5, DRY-1): only `VisitCalendar` formats the iCalendar text, the UID
  `visite-<tenantId>-<visitId>@ndopify.com`, the sequence/status rule, the French summary/description, the combined
  Location text and the attachment name/type. Each mailet only adds the returned attachment to its `Email`; no
  template, subject, recipient or sender changes.
- **Privacy, anti-sautage and observability** (SEC-2, SEC-4, PRIV-2, PRIV-13, OPS-8, OPS-14): the event carries the
  Listing title (or `Bien n° <id>`), the Visit type, its UTC instants and — on-site only — the same neighbourhood,
  city and landmark text as the e-mail; never the exact address, `accessDirections`, coordinates, the Check-in code,
  the visit-page URL/token, or a Customer's or Agent's name. A video Visit has no `LOCATION`; a missing Location
  sets none; `includeLocation = false` omits it for the Owner copy of #858. No log line, metric or event payload is
  added; iCalendar timestamps are machine-readable UTC protocol values, never `TenantFormatter` dates or UI text.
- **Tenancy and domain boundaries** (TEN-2, TEN-3, SOC-2): `VisitCalendar` reads Locations through the existing
  tenant-scoped `LocationService` inside the mailet's `TenantContext`; no manual tenant predicate and no new storage.
  `visit` imports `listing`, `refdata` and `platform` exactly as the visit mailets already do
  (`DomainDependencyTest` stays green).
- **Tests and docs** (TDD-1, TDD-2, TDD-3, TDD-7, TDD-8, DOC-2, DOC-3, DOC-4): every behaviour starts with a failing
  test; tests assert through `VisitCalendar.publish`/`cancel`, the captured `Email` and GreenMail; every
  `AC<n>` has a test named `AC<n> - …` (no `:` in backtick names); French event and e-mail copy, English code,
  comments and docs; KDocs state why and the privacy line; no `AGENTS.md` or `GLOSSARY.md` edit.
- **Verification:** while editing
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='<TestClass>' -Dsurefire.failIfNoSpecifiedTests=false`;
  final `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo gate; endpoint tests need the local
  MySQL and SMTP of `modules/ndopify-server/AGENTS.md`).

## Review Focus

1. **Wrong UID, sequence or attachment coverage.** Every in-scope e-mail carries exactly the one attachment its
   `VisitCalendar` call returns; `UID` is `visite-<tenantId>-<visitId>@ndopify.com` on publish and cancel; publish is
   `SEQUENCE:0` / `STATUS:CONFIRMED` / `method=PUBLISH`, cancel is `SEQUENCE:1` / `STATUS:CANCELLED` /
   `method=CANCEL`; the reminder repeats the same PUBLISH event; `sendNoShow` and the out-of-scope mailets carry
   none; a Visit with no scheduled slot returns `null` and yields no attachment.
2. **A privacy or anti-sautage leak.** `LOCATION` is built only from the Location's neighbourhood and city names and
   `près de <landmark>`; it never contains `accessDirections`, coordinates, the Check-in code, the visit-page URL or
   token, or a Customer's / Agent's / Owner's name. A video Visit and `includeLocation = false` have no `LOCATION`;
   `VisitCalendar` takes no recipient, so every recipient of one Visit gets the same event.
3. **Malformed RFC 5545 text.** Every line ends with CRLF (the last one too); no physical line exceeds 75 octets and
   no fold splits a multi-byte UTF-8 character; `SUMMARY`, `LOCATION` and `DESCRIPTION` escape `\`, `;`, `,` and
   newlines; the quoted `ORGANIZER` `CN` is RFC 6868 caret-encoded (`^^`, `^'`, `^n`) with no raw `"` or CR/LF; the
   blank-title fallback is `Bien n° <listing id>`; the blank-place rule omits `LOCATION` even when a landmark exists.
4. **Wiring drift or a lost MIME part.** The four mailets keep #856's constructor/shape apart from the new last
   `visitCalendar` parameter and the `attachments` argument; `VisitConfirmedMailet` calls `publish` once and puts the
   same attachment on both copies; `CoBrokerageVisitMailet` passes `publish`/`cancel`/none to its private `send`;
   recipient, sender, subject, body and template stay byte-for-byte unchanged; `MailService` writes the calendar as a
   `Content-Disposition: attachment` `text/calendar` part with filename and UTF-8 bytes intact beside the HTML part.
5. **Merged #856 shape.** #856 merged off its plan: the four visit mailets on `main` build every subject through
   `MandateMailLabels.mandateSubject` (` · mandat <id>`) and their tests own that wording, and #858's
   `VisitOwnerMailet` sits beside them on `main`. Keep the merged subjects, constructors and tests; change only the
   `visitCalendar` constructor parameter, the `attachments` argument, the imports and the test fixtures.
6. **Existing place-helper duplication.** `placeOf`/`landmarkOf` already exist separately in `VisitConfirmedMailet`
   and `VisitReminderMailet`; `VisitCalendar` computes its own combined `LOCATION` text because the templates still
   need separate `place` and `landmark` keys. Do not rename or refactor the mailets' helpers in this story.

---

### Task 1: `VisitCalendar` and `MailService.from` (AC1, AC2, AC3, AC4)

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCalendar.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/MailService.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCalendarTest.kt`

**Interfaces:**
- Produces `VisitCalendar` in `com.wutsi.ndopify.visit.server.mail`:
  - constructor `(locationService: LocationService, mailService: MailService, clock: Clock)`;
  - `fun publish(visit: VisitEntity, listing: ListingEntity, tenant: TenantEntity, includeLocation: Boolean = true): EmailAttachment?`;
  - `fun cancel(visit: VisitEntity, listing: ListingEntity, tenant: TenantEntity, includeLocation: Boolean = true): EmailAttachment?`;
  - companion `val DURATION: Duration = Duration.ofHours(1)`.
- Exposes `MailService.from: String` as a public read-only `val`; the constructor and `MailConfiguration` are
  unchanged.
- Callers: the four visit mailets (Task 3) and, as a follow-up, #858's `VisitOwnerMailet` with
  `includeLocation = false`. Dependencies behind the seam: `LocationService` (tenant-scoped refdata lookup, mocked
  in unit tests), `MailService` (only its configured `from` address is read; a real instance with a mock
  `JavaMailSender` in tests), `Clock` (`Clock.fixed` in tests). Weighed against a pure `object` called from the
  mailets (rejected in the design: each mailet would inject the clock, the Location service and the sender) and
  against extending `MailService` with visit knowledge (rejected: it couples the platform layer to a business
  domain). `VisitCalendar` owns the RFC 5545 text so the mailets stay thin.

- [ ] **Step 1: Write the failing `VisitCalendarTest`**

Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCalendarTest.kt`:

```kotlin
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
```

- [ ] **Step 2: Create `VisitCalendar`**

Create `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCalendar.kt`:

```kotlin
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
```

- [ ] **Step 3: Expose `MailService.from`**

In `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/MailService.kt`, change the constructor
property (as #856 leaves it) from `private val from` to `val from`:

```kotlin
class MailService(
    private val mail: JavaMailSender,
    val from: String = "no-reply@wutsi.com",
) {
```

Keep the attachment branch, `createMessage`, `prepare` and `send` unchanged.

- [ ] **Step 4: Run the calendar unit tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitCalendarTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS (12 tests).

---

### Task 2: MIME attachment test and the out-of-scope no-attachment tests (AC1, AC5)

**Files:**
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailServiceTest.kt`
- Modify: `visit/server/mail/VisitRequestedMailetTest.kt`, `VisitExpiredMailetTest.kt`, `VisitCompletedMailetTest.kt`,
  `VisitNoShowMailetTest.kt`, `VisitFeedbackMailetTest.kt`,
  `match/server/mail/MatchVisitReminderMailetTest.kt`, `MatchVisitAgentNudgeMailetTest.kt`

**Interfaces:** none.

- [ ] **Step 1: Add the calendar MIME test to `MailServiceTest`**

In `MailServiceTest.kt` (as #856 leaves it; delete nothing else), add:

```kotlin
    @Test
    fun `AC1 - a text-calendar attachment is sent as a text-calendar part with its bytes intact`() {
        val content = "BEGIN:VCALENDAR\r\nSUMMARY:Visite à Bastos\r\nEND:VCALENDAR\r\n".toByteArray(Charsets.UTF_8)
        val attachment = EmailAttachment(
            name = "visite-1.ics",
            content = content,
            contentType = "text/calendar; charset=UTF-8; method=PUBLISH",
        )

        service.send(message.copy(attachments = listOf(attachment)))

        val multipart = smtp.receivedMessages[0].content as Multipart
        val part = (0 until multipart.count)
            .map { i -> multipart.getBodyPart(i) }
            .single { p -> p.disposition == Part.ATTACHMENT }
        assertEquals("visite-1.ics", part.fileName)
        assertEquals("text/calendar", part.contentType.substringBefore(";").trim())
        assertTrue(part.contentType.contains("method=PUBLISH"), "method parameter survives: ${part.contentType}")
        assertTrue(part.contentType.contains("charset=UTF-8"), "charset parameter survives: ${part.contentType}")
        assertContentEquals(content, part.inputStream.readBytes())
    }
```

- [ ] **Step 2: Add one AC5 no-attachment test to each out-of-scope mailet test**

In each file below, reuse the class's existing sending fixture and add one test that asserts the captured `Email`
carries no attachment (add `atLeastOnce`/`assertTrue` imports only if missing):

```kotlin
    @Test
    fun `AC5 - a requested visit e-mail carries no calendar attachment`() {
        mailet.send(visit, customer, agent, listing)

        val captor = argumentCaptor<Email>()
        verify(mailService, atLeastOnce()).send(captor.capture())
        assertTrue(captor.allValues.isNotEmpty())
        assertTrue(captor.allValues.all { it.attachments.isEmpty() }, "no calendar file on an out-of-scope e-mail")
    }
```

The exact names, one per file:

| Test file | Test name |
|---|---|
| `visit/server/mail/VisitRequestedMailetTest.kt` | `AC5 - a requested visit e-mail carries no calendar attachment` |
| `visit/server/mail/VisitExpiredMailetTest.kt` | `AC5 - an expired visit e-mail carries no calendar attachment` |
| `visit/server/mail/VisitCompletedMailetTest.kt` | `AC5 - a completed visit e-mail carries no calendar attachment` |
| `visit/server/mail/VisitNoShowMailetTest.kt` | `AC5 - a no-show visit e-mail carries no calendar attachment` |
| `visit/server/mail/VisitFeedbackMailetTest.kt` | `AC5 - a feedback visit e-mail carries no calendar attachment` |
| `match/server/mail/MatchVisitReminderMailetTest.kt` | `AC5 - a match visit reminder e-mail carries no calendar attachment` |
| `match/server/mail/MatchVisitAgentNudgeMailetTest.kt` | `AC5 - a match visit nudge e-mail carries no calendar attachment` |

Use each class's own sending arguments (for example `mailet.send(visit, customer, agent, listing)` in
`VisitRequestedMailetTest`, `mailet.send(match, customer, agent)` in the match mailets; for `VisitNoShowMailetTest`
reuse the scenario of its existing both-sides test so at least one e-mail is sent).

- [ ] **Step 3: Run the tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MailServiceTest,VisitRequestedMailetTest,VisitExpiredMailetTest,VisitCompletedMailetTest,VisitNoShowMailetTest,VisitFeedbackMailetTest,MatchVisitReminderMailetTest,MatchVisitAgentNudgeMailetTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

---

### Task 3: Wire the four visit mailets and update their tests (AC1, AC2, AC3, AC5)

**Files:**
- Modify: `visit/server/mail/VisitConfirmedMailet.kt`, `VisitReminderMailet.kt`, `VisitCancelledMailet.kt`,
  `CoBrokerageVisitMailet.kt`
- Modify: `visit/server/mail/VisitConfirmedMailetTest.kt`, `VisitReminderMailetTest.kt`, `VisitCancelledMailetTest.kt`,
  `CoBrokerageVisitMailetTest.kt`

**Interfaces:**
- Consumes `VisitCalendar.publish(visit, listing, tenant)` and `VisitCalendar.cancel(visit, listing, tenant)` with the
  default `includeLocation = true`; `VisitConfirmedMailet` calls `publish` once and puts the same `EmailAttachment`
  on both copies.
- Each mailet gains `private val visitCalendar: VisitCalendar` as its last constructor parameter (after
  `imageService`), leaving #856's constructor otherwise unchanged; their public method signatures do not change.
- `CoBrokerageVisitMailet`'s private `send` gains `calendar: (TenantEntity) -> EmailAttachment? = { null }` so
  confirmed/reminder pass `publish`, cancelled passes `cancel`, and no-show keeps the default; tests pass a mock
  `VisitCalendar` and assert the captured `Email.attachments`.

- [ ] **Step 1: Wire `VisitConfirmedMailet`**

In `visit/server/mail/VisitConfirmedMailet.kt` (as #856 leaves it), add `private val visitCalendar: VisitCalendar,`
as the last constructor parameter; in `send(...)`, after `val tenant = ...`, add:

```kotlin
        val calendar = visitCalendar.publish(visit, listing, tenant)
```

and add `attachments = listOfNotNull(calendar),` to both `Email(...)` calls (customer and agent). Change nothing
else (sender, recipient, subject, body, context).

- [ ] **Step 2: Wire `VisitReminderMailet`**

In `visit/server/mail/VisitReminderMailet.kt`, add `private val visitCalendar: VisitCalendar,` as the last
constructor parameter; in `sendCustomer` and in `sendAgent`, add `attachments = listOfNotNull(visitCalendar.publish(visit, listing, tenant)),`
to the `Email(...)` call.

- [ ] **Step 3: Wire `VisitCancelledMailet`**

In `visit/server/mail/VisitCancelledMailet.kt`, add `private val visitCalendar: VisitCalendar,` as the last
constructor parameter; in the private `send(...)`, add
`attachments = listOfNotNull(visitCalendar.cancel(visit, listing, tenant)),` to the `Email(...)` call (the cancelling
visitor's guard still returns before any call; a null `scheduledAt` yields no attachment).

- [ ] **Step 4: Wire `CoBrokerageVisitMailet`**

In `visit/server/mail/CoBrokerageVisitMailet.kt`, add `import com.wutsi.ndopify.platform.mail.EmailAttachment` and
`private val visitCalendar: VisitCalendar,` as the last constructor parameter; update the public methods and private
`send`:

```kotlin
    fun sendConfirmed(visit: VisitEntity, listing: ListingEntity, agent: AgentEntity) =
        send(
            visit,
            listing,
            agent,
            TEMPLATE_CONFIRMED,
            SUBJECT_CONFIRMED,
            withVisitLink = true,
            calendar = { visitCalendar.publish(visit, listing, it) },
        )

    fun sendReminder(visit: VisitEntity, listing: ListingEntity, agent: AgentEntity) =
        send(
            visit,
            listing,
            agent,
            TEMPLATE_REMINDER,
            SUBJECT_REMINDER,
            withVisitLink = true,
            calendar = { visitCalendar.publish(visit, listing, it) },
        )

    fun sendCancelled(visit: VisitEntity, listing: ListingEntity, agent: AgentEntity) =
        send(
            visit = visit,
            listing = listing,
            agent = agent,
            template = TEMPLATE_CANCELLED,
            subject = SUBJECT_CANCELLED,
            extra = mapOf(
                "cancelled_by_label" to CoBrokerageVisitLabels.cancelledBy(visit.cancelledBy),
                "cancellation_reason" to null,
            ),
            calendar = { visitCalendar.cancel(visit, listing, it) },
        )
```

`sendNoShow` stays as #856 leaves it (the default `calendar` yields no attachment). In the private `send`, add the
parameter `calendar: (TenantEntity) -> EmailAttachment? = { null },` after `withVisitLink`, and add
`attachments = listOfNotNull(calendar(tenant)),` to the `Email(...)` call.

- [ ] **Step 5: Update the four mailet tests**

In each of `VisitConfirmedMailetTest`, `VisitReminderMailetTest`, `VisitCancelledMailetTest` and
`CoBrokerageVisitMailetTest` (as #856 leaves them):

1. Add `private val visitCalendar = mock<VisitCalendar>()` and pass it as the last constructor argument.
2. Add a fixture attachment:
   ```kotlin
   private val attachment = EmailAttachment(
       name = "visite-1.ics",
       content = "BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n".toByteArray(),
       contentType = "text/calendar; charset=UTF-8; method=PUBLISH",
   )
   ```
   (import `com.wutsi.ndopify.platform.mail.EmailAttachment`).
3. Add the AC tests below (stub `visitCalendar` inside each new test with the exact visit, listing and tenant; leave
   the other existing tests unstubbed, their `attachments` are empty and unasserted; `CoBrokerageVisitMailetTest`
   also imports `org.mockito.Mockito.verifyNoInteractions`).

`VisitConfirmedMailetTest`:

```kotlin
    @Test
    fun `AC1 - both confirmation e-mails carry the published visit calendar`() {
        doReturn(attachment).whenever(visitCalendar).publish(visit, listing, tenant)

        mailet.send(visit, customer, agent, listing)

        verify(visitCalendar).publish(visit, listing, tenant)
        val customerEmail = email("ray.sponsible@gmail.com")
        val agentEmail = email("kim.possible@gmail.com")
        assertEquals(listOf(attachment), customerEmail.attachments)
        assertEquals(listOf(attachment), agentEmail.attachments)
        assertEquals(customerEmail.attachments, agentEmail.attachments)
    }
```

`VisitReminderMailetTest`:

```kotlin
    @Test
    fun `AC1 - the customer reminder carries the published visit calendar`() {
        doReturn(attachment).whenever(visitCalendar).publish(visit, listing, tenant)

        mailet.sendCustomer(visit, customer, agent, listing)

        assertEquals(listOf(attachment), email().attachments)
        verify(visitCalendar).publish(visit, listing, tenant)
    }

    @Test
    fun `AC1 - the agent reminder carries the published visit calendar`() {
        doReturn(attachment).whenever(visitCalendar).publish(visit, listing, tenant)

        mailet.sendAgent(visit, customer, agent, listing)

        assertEquals(listOf(attachment), email().attachments)
        verify(visitCalendar).publish(visit, listing, tenant)
    }
```

`VisitCancelledMailetTest`:

```kotlin
    @Test
    fun `AC2 - the customer cancellation e-mail carries the cancelled visit`() {
        val cancelled = visit.copy(cancelledBy = VisitParty.AGENT)
        doReturn(attachment).whenever(visitCalendar).cancel(cancelled, listing, tenant)

        mailet.sendToCustomer(cancelled, customer, agent, listing)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals(listOf(attachment), email.firstValue.attachments)
        verify(visitCalendar).cancel(cancelled, listing, tenant)
    }

    @Test
    fun `AC2 - the agent cancellation e-mail carries the cancelled visit`() {
        doReturn(attachment).whenever(visitCalendar).cancel(visit, listing, tenant)

        mailet.sendToAgent(visit, customer, agent, listing)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals(listOf(attachment), email.firstValue.attachments)
        verify(visitCalendar).cancel(visit, listing, tenant)
    }
```

`CoBrokerageVisitMailetTest`:

```kotlin
    @Test
    fun `AC1 - the co-brokerage confirmation carries the published visit calendar`() {
        doReturn(attachment).whenever(visitCalendar).publish(visit, listing, tenant)

        mailet.sendConfirmed(visit, listing, searchAgent)

        assertEquals(listOf(attachment), email("john.doe@gmail.com").attachments)
        verify(visitCalendar).publish(visit, listing, tenant)
    }

    @Test
    fun `AC1 - the co-brokerage reminder carries the published visit calendar`() {
        doReturn(attachment).whenever(visitCalendar).publish(visit, listing, tenant)

        mailet.sendReminder(visit, listing, searchAgent)

        assertEquals(listOf(attachment), email("john.doe@gmail.com").attachments)
        verify(visitCalendar).publish(visit, listing, tenant)
    }

    @Test
    fun `AC2 - the co-brokerage cancellation carries the cancelled visit calendar`() {
        val cancelled = visit.copy(cancelledBy = VisitParty.AGENT)
        doReturn(attachment).whenever(visitCalendar).cancel(cancelled, listing, tenant)

        mailet.sendCancelled(cancelled, listing, searchAgent)

        assertEquals(listOf(attachment), email("john.doe@gmail.com").attachments)
        verify(visitCalendar).cancel(cancelled, listing, tenant)
    }

    @Test
    fun `AC5 - the co-brokerage no-show carries no calendar attachment`() {
        mailet.sendNoShow(visit.copy(noShowReason = VisitNoShowReason.CUSTOMER_ABSENT), listing, searchAgent)

        assertEquals(emptyList(), email("john.doe@gmail.com").attachments)
        verifyNoInteractions(visitCalendar)
    }
```

- [ ] **Step 6: Run the mailet tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitConfirmedMailetTest,VisitReminderMailetTest,VisitCancelledMailetTest,CoBrokerageVisitMailetTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

---

### Task 4: Verification and commit

**Files:** none new.

- [ ] **Step 1: Check the tree and greps**

Run:
```bash
git status --porcelain
grep -rn "visitCalendar\|VisitCalendar" modules/ndopify-server/src/main/kotlin modules/ndopify-server/src/test/kotlin
```
Expected: `git status --porcelain` names only the files in the File Structure table (and no `.bir/`, no
`GLOSSARY.md`); every mailet that uses `VisitCalendar` passes `attachments = listOfNotNull(...)` or a
`calendar` lambda to its `Email`.

- [ ] **Step 2: Run the module verification**

Run: `mvn -pl modules/ndopify-server -am verify`
Expected: `BUILD SUCCESS` — ktlint clean, all unit/endpoint/job tests green (local MySQL and SMTP as described in
`modules/ndopify-server/AGENTS.md`), JaCoCo coverage gate met.

- [ ] **Step 3: Commit**

```bash
git add modules/ndopify-server
git commit -m "feat(server): attach a calendar event to visit e-mails" -m "Refs #861"
```
(The commit carries the branch attribution trailer; no record, PRD or prototype is committed.)

---

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1 | `VisitCalendarTest`: `AC1 - publish builds the on-site visit calendar attachment`; `VisitConfirmedMailetTest`: `AC1 - both confirmation e-mails carry the published visit calendar`; `VisitReminderMailetTest`: `AC1 - the customer reminder carries the published visit calendar`, `AC1 - the agent reminder carries the published visit calendar`; `CoBrokerageVisitMailetTest`: `AC1 - the co-brokerage confirmation carries the published visit calendar`, `AC1 - the co-brokerage reminder carries the published visit calendar`; `MailServiceTest`: `AC1 - a text-calendar attachment is sent as a text-calendar part with its bytes intact` |
| AC2 | `VisitCalendarTest`: `AC2 - cancel builds the matching cancellation attachment`, `AC2 - the reminder repeats the same published event`; `VisitCancelledMailetTest`: `AC2 - the customer cancellation e-mail carries the cancelled visit`, `AC2 - the agent cancellation e-mail carries the cancelled visit`; `CoBrokerageVisitMailetTest`: `AC2 - the co-brokerage cancellation carries the cancelled visit calendar` |
| AC3 | `VisitCalendarTest`: `AC3 - a video visit has no LOCATION and its video texts`, `AC3 - the calendar carries no address, check-in code, token or name`, `AC3 - a visit without a scheduled slot produces no attachment`, `AC3 - a blank Location and includeLocation false omit LOCATION`; `VisitConfirmedMailetTest`'s AC1 test asserts both copies carry the same returned attachment |
| AC4 | `VisitCalendarTest`: `AC4 - every line ends with CRLF`, `AC4 - TEXT values are escaped`, `AC4 - the ORGANIZER parameter is quoted and caret-encoded per RFC 6868`, `AC4 - long lines fold at 75 octets without splitting a UTF-8 character`, `AC4 - a blank title falls back to Bien n with its id` |
| AC5 | the seven out-of-scope mailet AC5 tests and `CoBrokerageVisitMailetTest`: `AC5 - the co-brokerage no-show carries no calendar attachment`; the in-scope mailet tests keep their recipient, sender, subject and context assertions with exactly one attachment; `DomainDependencyTest` passes; no DTO, endpoint, job, migration, template, web-app or Telegram change |

## QA

The delivered e-mail attachment crosses SES and the recipient's mailbox, which exist only on TEST; the calendar
content and the MIME part are pinned by the repository's tests. The manual script uses the `busy-agent` persona.

```yaml
- ac: AC1
  type: manual
  title: Visit confirmation and reminder e-mails carry the visit calendar
  as: busy-agent
  start: "partner-central: /home"
  steps:
    - With an agent account whose mailbox you can read, open a published Listing with an accepted match and no open Visit.
    - Book a future On-site Visit for that match, then read the agent's confirmation e-mail and open its attachments.
    - Open the `visite-<id>.ics` attachment in a calendar.
  expect:
    - The agent's confirmation e-mail carries a `visite-<id>.ics` attachment of type `text/calendar` with `method=PUBLISH`.
    - The calendar shows a one-hour event on the Visit's scheduled date and time, titled `Visite : <Listing title>` with description `Visite sur place du bien <Listing title>.`.
    - The event's location is the Listing's neighbourhood and city, with `près de <landmark>`, and no exact address or Check-in code appears in the event.
    - The event's organizer is the Tenant's name and the platform sender address.
  note: "Real delivery through SES and the recipient's calendar import exist only on TEST; VisitCalendarTest, MailServiceTest and the mailet tests pin the file, the MIME part and every copy (customer, agent, co-brokerage, video, reminder, cancellation)."

- ac: AC2
  type: covered
  title: Cancellation e-mails carry the matching cancel file for the same visit
  note: "VisitCalendarTest pins METHOD:CANCEL, SEQUENCE:1, STATUS:CANCELLED and the same UID, start, end, summary, Location and description as publish; the reminder repeats the PUBLISH event; VisitCancelledMailetTest and CoBrokerageVisitMailetTest pin the cancel file on the customer, agent and co-brokerage copies. The delivered MIME path is the one AC1's script checks."

- ac: AC3
  type: covered
  title: The calendar carries no address, code, token or name and skips absent locations
  note: "VisitCalendarTest asserts the absence of the access directions, check-in code, visit-page token/path and person names, no LOCATION for a video Visit or a missing Location, no attachment without a scheduled slot, and includeLocation false; VisitCalendar takes no recipient, so the event is identical for every recipient, and the confirmation mailet test asserts both copies carry the same attachment."

- ac: AC4
  type: covered
  title: The calendar text follows the iCalendar writing rules
  note: "VisitCalendarTest pins CRLF on every line, the 75-octet fold without splitting a UTF-8 character, TEXT escaping, RFC 6868 caret encoding of the ORGANIZER parameter and the `Bien n° <id>` fallback; the deployed environment cannot change in-process string generation."

- ac: AC5
  type: covered
  title: Out-of-scope e-mails carry no file and the existing e-mails and scope are unchanged
  note: "The seven out-of-scope mailet tests and CoBrokerageVisitMailetTest assert empty attachments; the in-scope mailet tests keep their recipient, sender, subject and context assertions with exactly one attachment; DomainDependencyTest passes and the diff touches no DTO, endpoint, job, migration, template, web page or Telegram message."
```
