# Add native calendar invitations to Visit e-mails — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #878 · **Epic:** none · **Blocked by:** none
**Base:** 078754f1cdcfe3a53e1068df4b10faab43b9a3df
**Builds on:** none

**Goal:** Every Visit e-mail that carries a scheduled Visit's calendar now carries a native iTIP calendar part
`REQUEST` (`METHOD:REQUEST`, beside the HTML body) on the confirmation and the 24 h reminder, and a matching
`METHOD:CANCEL` on the cancellation, with `ORGANIZER` the Tenant and per-copy `ATTENDEE;RSVP=FALSE`s — so Gmail,
Outlook and Yahoo show their native calendar card instead of an `.ics` attachment. The Owner's confirmation and
cancellation (#877, superseded) carry the same parts with no `LOCATION` and no visiting Customer data.

**Architecture:** `platform.mail` gains `EmailCalendar` (`content`, `method`, derived `contentType`) and an optional
`Email.calendar`; `MailService` writes it as a `text/calendar` alternative beside the HTML body (and keeps the existing
attachment branch when there is no calendar). `VisitCalendar` is rewritten from a `METHOD:PUBLISH` `EmailAttachment`
into an iTIP builder returning `EmailCalendar?`: `request(...)` and `cancel(...)` take the copy's attendees and write
the `#861` event with `ORGANIZER;CN="<tenant name>":mailto:<from>` and one `ATTENDEE;RSVP=FALSE:mailto:<address>` per
attendee. A small internal `VisitCalendarAttendees` holds the per-copy attendee rule so the four mailets and the Owner
mailet do not repeat it. The six visit mailets inject `VisitCalendar` (already wired on five; `VisitOwnerMailet`
gains it) and set `Email.calendar` instead of `Email.attachments`. Routing, templates, subjects, recipients and senders
are untouched.

**Accepted decisions (user, gate):**

- The native iTIP `REQUEST` / `CANCEL` calendar part **replaces** the `METHOD:PUBLISH` `.ics` attachment of
  `#861`/`#877`; no visit e-mail carries an `.ics` attachment any more.
- **Cancellation routing is unchanged:** only the copies that receive a cancellation e-mail today carry the `CANCEL`
  part — the Agent's copy when the Customer cancelled, the Customer's copy when the Agent cancelled, the co-brokerage
  Listing Agent's copy on the existing terms, and the Owner's copy while the Listing mandate is live. A `SYSTEM`
  cancellation, a cancellation delivered to an Agent only over Telegram, and a self-cancellation send no e-mail and
  therefore no `CANCEL`: **those calendars can keep a stale event.** No e-mail recipient is added, and the notifiers,
  `VisitNotificationService` and the botlets stay untouched.
- `#877` is closed as superseded; this plan replaces its Owner calendar wiring.

**Tech Stack:** Kotlin, Spring Boot 4, Jakarta Mail / JavaMail (multipart MIME), JUnit 5 + `kotlin.test`,
mockito-kotlin, GreenMail, Maven (ktlint + JaCoCo).

**Spec:** [story #878](https://github.com/wutsi/ndopify-mono/issues/878) — its enriched body (AC1–AC5, assumptions,
out of scope) is the design artifact — and the existing `#861` rules it keeps
([the approved visit calendar design](../specs/2026-12-22-visit-calendar-design.md)). `UI: no` (server-only e-mail
calendar part; no page, prototype, endpoint, DTO or schema change; no PRD).

## File Structure

`<main>` is `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify`, `<test>` is
`modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify`.

| Path | Change |
| --- | --- |
| `<main>/platform/mail/EmailCalendar.kt` | **create**; the iTIP calendar part value (`content`, `method`, derived `contentType`) |
| `<main>/platform/mail/Email.kt` | **modify**; optional `calendar: EmailCalendar? = null` after `attachments` |
| `<main>/platform/mail/MailService.kt` | **modify**; `multipart/alternative` of HTML body + calendar part (inline) when `calendar` is set; attachments stay in a `multipart/mixed` around it; no calendar or attachments keeps a single HTML part |
| `<main>/visit/server/mail/VisitCalendarAttendees.kt` | **create**; the per-copy attendee lists (Customer, A, B, Owner) |
| `<main>/visit/server/mail/VisitCalendar.kt` | **modify**; `request(...)` / `cancel(...)` return `EmailCalendar?` with `METHOD:REQUEST` / `METHOD:CANCEL`, `SEQUENCE:0`/`1`, `STATUS:CONFIRMED`/`CANCELLED`, `ATTENDEE;RSVP=FALSE:mailto:` lines, `ORGANIZER` the Tenant; drop `publish` and `EmailAttachment` |
| `<main>/visit/server/mail/VisitConfirmedMailet.kt` | **modify**; `request` per copy with its attendees; `Email.calendar`; no `attachments` |
| `<main>/visit/server/mail/VisitReminderMailet.kt` | **modify**; `request` with the customer's / agent's attendees; `Email.calendar` |
| `<main>/visit/server/mail/VisitCancelledMailet.kt` | **modify**; `cancel` with the customer's / agent's attendees; routing guards unchanged |
| `<main>/visit/server/mail/CoBrokerageVisitMailet.kt` | **modify**; `request` / `cancel` with B+A attendees; no-show keeps no calendar |
| `<main>/visit/server/mail/VisitOwnerMailet.kt` | **modify**; inject `VisitCalendar`; `request` / `cancel` with `includeLocation = false` and Owner + listing agent attendees |
| `<test>/platform/mail/MailServiceTest.kt` | **modify**; AC1 calendar-part MIME test (and a calendar + attachment test), old text-calendar attachment test loses its AC label |
| `<test>/visit/server/mail/VisitCalendarTest.kt` | **modify**; rewritten for `request` / `cancel`, attendees, privacy, writing rules (AC1–AC4) |
| `<test>/visit/server/mail/VisitCalendarAttendeesTest.kt` | **create**; AC2 tests of the four copy rules |
| `<test>/visit/server/mail/VisitConfirmedMailetTest.kt` | **modify**; constructor and `VisitCalendar` mock; AC1, AC2, AC5 tests |
| `<test>/visit/server/mail/VisitReminderMailetTest.kt` | **modify**; AC1, AC5 tests |
| `<test>/visit/server/mail/VisitCancelledMailetTest.kt` | **modify**; AC3, AC5 tests (guards unchanged) |
| `<test>/visit/server/mail/CoBrokerageVisitMailetTest.kt` | **modify**; AC1, AC2, AC3, AC5 tests |
| `<test>/visit/server/mail/VisitOwnerMailetTest.kt` | **modify**; `VisitCalendar` mock; AC4, AC5 tests |
| `<test>/visit/server/mail/VisitRequestedMailetTest.kt`, `VisitExpiredMailetTest.kt`, `VisitCompletedMailetTest.kt`, `VisitNoShowMailetTest.kt`, `VisitFeedbackMailetTest.kt`, `<test>/match/server/mail/MatchVisitReminderMailetTest.kt`, `MatchVisitAgentNudgeMailetTest.kt` | **modify**; AC5 tests assert no calendar part and no attachment |
| `<test>/platform/telegram/TelegramCoBrokerageVisitEndpointTest.kt` | **modify**; read the Owner e-mail body through `mailBodyOf` (it is multipart now) |
| `<test>/BaseEndpointIntegrationTest.kt` | **modify**; `mailBodyOf` KDoc names the calendar part |

**Untouched:** `visit/server/service/VisitNotificationService.kt` and its test, `VisitCancelledNotifier`,
`CoBrokerageVisitNotifier`, `VisitReminderNotifier` and their tests, the botlets under `visit/server/bot/`,
`match/server/mail/*` main sources, `platform/mail/EmailAttachment.kt`, every template under `resources/mail/`,
every Flyway migration, `modules/ndopify-server/AGENTS.md`, and every other module (`ndopify-dto`, `ndopify-web-core`,
`ndopify-partner-central`, `ndopify-web`, `ndopify-esignature`, `ndopify-cli`, `ndopify-demo`).

## Global Constraints

- **Scope and compatibility** (YAGNI-1, YAGNI-2, KISS-1, API-3, BIND-1): `ndopify-server` only; no DTO, endpoint,
  route, job, event payload, migration, template or UI change. `Email.calendar` is an optional field with a default so
  every existing `Email(...)` caller keeps compiling; `EmailAttachment` and the attachment branch keep their
  behaviour; no new dependency.
- **One calendar writer, one attendee rule** (SOC-1, DRY-1, KISS-5): only `VisitCalendar` formats the iCalendar text,
  the UID `visite-<tenantId>-<visitId>@ndopify.com`, the sequence/status/method rule, the French event text, the
  Location text, the `ORGANIZER` and the `ATTENDEE` lines. Only `VisitCalendarAttendees` decides who attends each copy;
  each mailet only asks it for its copy's list and passes the returned `EmailCalendar` to its `Email`.
- **Native card, not an attachment** (SEC-2, PRIV-2, PRIV-13): the calendar part is a `text/calendar; charset=UTF-8;
  method=REQUEST|CANCEL` alternative beside the HTML body, never a `Content-Disposition: attachment` part; every
  `ATTENDEE` carries `RSVP=FALSE` and no `CN`; no address, directions, Check-in code, visit-page URL/token, WhatsApp
  number or Customer/Agent name appears in the calendar content; a blank attendee address is dropped and CR/LF is
  stripped from an address before it becomes a `mailto:` line.
- **Per-copy attendees and anti-sautage** (SEC-4, PRIV-2, PRIV-13, TEN-2): the Customer's copy lists Customer + A;
  A's copy lists A + Customer + B (co-brokerage only); B's copy lists B + A only; the Owner's copy lists Owner + the
  listing Agent only. No copy to B or the Owner carries the visiting Customer's e-mail or other Customer data; the
  Owner's copy has no `LOCATION`.
- **Routing unchanged and accepted stale-event limit** (YAGNI-1, OPS-8): no new e-mail, recipient or channel;
  `VisitNotificationService`, the notifiers and the botlets keep their behaviour and tests. `SYSTEM`, Telegram-only
  and self-cancellations send no `CANCEL` and those calendars can keep a stale event.
- **Tests and docs** (TDD-1, TDD-2, TDD-3, TDD-7, TDD-8, DOC-2, DOC-3, DOC-4): every behaviour starts with a failing
  test; tests assert through `VisitCalendar.request`/`cancel`, the captured `Email` and GreenMail; every `AC<n>` has a
  test named `AC<n> - …` (no `:` in backtick names); French event and e-mail copy, English code, comments and docs;
  KDocs state why and the privacy line; no `AGENTS.md` edit.
- **Verification:** while editing
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='<TestClass>' -Dsurefire.failIfNoSpecifiedTests=false`;
  final `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo gate; endpoint tests need the local MySQL
  and SMTP of `modules/ndopify-server/AGENTS.md`).

## Review Focus

1. **The calendar is an attachment again.** `MailService` must put the calendar in a `multipart/alternative` beside the
   HTML body, inline, with `Content-Type` keeping `method=REQUEST` / `method=CANCEL` and `charset=UTF-8`, and no
   `Content-Disposition: attachment` part. The visit mailets must set `Email.calendar`, never `Email.attachments`.
2. **A Customer leak into B's or the Owner's copy.** `VisitCalendarAttendees.listingAgent` and `.owner` must never
   include `customer.party.email`; `VisitCalendar` must not write `CN` on an `ATTENDEE` or any name, address, code,
   token or WhatsApp number; the Owner calls must pass `includeLocation = false` on both `request` and `cancel`.
3. **Wrong method, UID, sequence or reminder.** `request` is `METHOD:REQUEST`, `SEQUENCE:0`, `STATUS:CONFIRMED`,
   `RSVP=FALSE`, `method=REQUEST`; `cancel` is `METHOD:CANCEL`, `SEQUENCE:1`, `STATUS:CANCELLED`, `method=CANCEL`; the
   UID is `visite-<tenantId>-<visitId>@ndopify.com` on both and the reminder repeats the same `REQUEST`; a Visit with no
   `scheduledAt` yields no calendar.
4. **Malformed RFC 5545 text.** CRLF on every line, 75-octet folding without splitting a UTF-8 character, TEXT escaping
   of `\`, `;`, `,` and newlines, RFC 6868 caret encoding of the quoted `ORGANIZER` `CN`, blank-title fallback
   `Bien n° <id>`, and a folded long `ATTENDEE` line.
5. **Routing or template drift.** No change to `VisitNotificationService`, the notifiers, the botlets, the templates,
   subjects, recipients or senders; `SYSTEM`, Telegram-only and self-cancellations still send no cancellation e-mail;
   the Owner mailet's recipient, sender, subject, body and template context stay byte-for-byte unchanged apart from the
   added calendar part.
6. **Existing `Email` callers and MIME readers.** `Email.calendar` defaults to `null`; the attachment branch keeps its
   parts and content types; every test reading a now-multipart visit e-mail uses `mailBodyOf`.
7. **Merged #861/#858 shape.** Keep the merged subjects, constructors and tests; replace only the calendar builder's
   output type, the `calendar` argument, the imports and the test fixtures. Do not rename the mailets' private
   `placeOf`/`landmarkOf` helpers.

---

### Task 1: `EmailCalendar`, `Email.calendar` and the calendar MIME part (AC1, AC5)

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/EmailCalendar.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/Email.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/MailService.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailServiceTest.kt`

**Interfaces:**
- Produces `EmailCalendar` in `com.wutsi.ndopify.platform.mail`: `EmailCalendar(content: ByteArray, method: String)`
  with a derived `contentType` `text/calendar; charset=UTF-8; method=<method>`.
- Adds `Email.calendar: EmailCalendar? = null` after `attachments`; callers that pass named arguments keep compiling.
- `MailService` writes a message with `calendar != null` as `multipart/alternative` (HTML body, calendar part), wrapped
  in `multipart/mixed` when it also has attachments; without `calendar` it keeps today's behaviour. The seam is
  crossed by `MailServiceTest` through GreenMail.

- [ ] **Step 1: Create `EmailCalendar`**

Create `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/EmailCalendar.kt`:

```kotlin
package com.wutsi.ndopify.platform.mail

/**
 * An e-mail's iTIP calendar part: `METHOD:REQUEST` beside the HTML body on an invitation, `METHOD:CANCEL` on its
 * cancellation. [MailService] writes it as a `text/calendar` alternative to the HTML body, never as an attachment, so
 * the recipient's mail client shows its native calendar card.
 */
data class EmailCalendar(
    val content: ByteArray,
    val method: String,
) {
    /** The content type with the method and UTF-8 charset the calendar body is written in. */
    val contentType: String get() = "text/calendar; charset=UTF-8; method=$method"
}
```

- [ ] **Step 2: Add `Email.calendar`**

In `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/Email.kt`, add the field after `attachments`:

```kotlin
data class Email(
    val sender: Receipient? = null,
    val recipient: Receipient = Receipient(),
    val subject: String = "",
    val body: String = "",
    val language: String? = null,
    val mimeType: String = "text/html",
    val attachments: List<EmailAttachment> = emptyList(),
    val calendar: EmailCalendar? = null,
)
```

- [ ] **Step 3: Write the calendar part in `MailService`**

In `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/MailService.kt`, add
`import jakarta.mail.Multipart` and replace the `// Body` block of `createMessage`, adding the helpers:

```kotlin
        // Body
        if (message.calendar == null && message.attachments.isEmpty()) {
            msg.setContent(message.body, message.mimeType)
        } else {
            msg.setContent(createContent(message))
        }
        return msg
    }

    /**
     * The message body: the HTML body alone, a `multipart/alternative` of the HTML body and the iTIP calendar part
     * when there is one (beside the HTML, never an attachment), and any attachments in a `multipart/mixed` around it.
     */
    private fun createContent(message: Email): Multipart {
        val body = MimeBodyPart()
        body.setContent(message.body, message.mimeType)
        body.setDisposition(Part.INLINE)

        val calendar = message.calendar
        val bodyPart = if (calendar != null) {
            val alternative = MimeMultipart("alternative")
            alternative.addBodyPart(body)
            alternative.addBodyPart(calendarPart(calendar))
            if (message.attachments.isEmpty()) {
                return alternative
            }
            MimeBodyPart().apply { setContent(alternative) }
        } else {
            body
        }

        val mixed = MimeMultipart()
        mixed.addBodyPart(bodyPart)
        message.attachments.forEach { mixed.addBodyPart(attachmentPart(it)) }
        return mixed
    }

    private fun calendarPart(calendar: EmailCalendar): MimeBodyPart =
        MimeBodyPart().apply {
            dataHandler = DataHandler(ByteArrayDataSource(calendar.content, calendar.contentType))
            disposition = Part.INLINE
        }

    private fun attachmentPart(attachment: EmailAttachment): MimeBodyPart =
        MimeBodyPart().apply {
            dataHandler = DataHandler(ByteArrayDataSource(attachment.content, attachment.contentType))
            fileName = attachment.name
            disposition = Part.ATTACHMENT
        }
```

Change nothing else in `MailService`.

- [ ] **Step 4: Add the MIME tests to `MailServiceTest`**

In `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailServiceTest.kt` (same package, no new
import), add the two tests and rename the old
`AC1 - a text-calendar attachment is sent as a text-calendar part with its bytes intact` test to
`a text-calendar attachment keeps its type and bytes` (the attachment branch is generic now; visit e-mails no longer
attach `.ics` files). Add:

```kotlin
    @Test
    fun `AC1 - a calendar part sits beside the HTML body, never as an attachment`() {
        val content = "BEGIN:VCALENDAR\r\nMETHOD:REQUEST\r\nSUMMARY:Visite à Bastos\r\nEND:VCALENDAR\r\n"
            .toByteArray(Charsets.UTF_8)
        val calendar = EmailCalendar(content = content, method = "REQUEST")

        service.send(message.copy(calendar = calendar))

        val multipart = smtp.receivedMessages[0].content as Multipart
        assertEquals(
            "alternative",
            multipart.contentType.substringBefore(";").trim().substringAfter("multipart/"),
        )
        val parts = (0 until multipart.count).map { multipart.getBodyPart(it) }
        assertEquals(message.body, parts.single { it.isMimeType("text/html") }.content.toString())
        val part = parts.single { it.isMimeType("text/calendar") }
        assertTrue(part.contentType.contains("method=REQUEST"), "method parameter survives: ${part.contentType}")
        assertTrue(part.contentType.contains("charset=UTF-8"), "charset parameter survives: ${part.contentType}")
        assertEquals(Part.INLINE, part.disposition)
        assertFalse(parts.any { it.disposition == Part.ATTACHMENT }, "the calendar is never an attachment")
        assertContentEquals(content, part.inputStream.readBytes())
    }

    @Test
    fun `a calendar part and an attachment share one message`() {
        val calendar = EmailCalendar(
            content = "BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n".toByteArray(),
            method = "CANCEL",
        )
        val attachment = EmailAttachment(
            name = "contrat-1.pdf",
            content = "Hello".toByteArray(),
            contentType = "application/pdf",
        )

        service.send(message.copy(calendar = calendar, attachments = listOf(attachment)))

        val mixed = smtp.receivedMessages[0].content as Multipart
        assertTrue(mixed.contentType.startsWith("multipart/mixed"))
        val parts = (0 until mixed.count).map { mixed.getBodyPart(it) }
        assertTrue(parts.any { it.disposition == Part.ATTACHMENT && it.fileName == "contrat-1.pdf" })
        val alternative = parts.single { it.isMimeType("multipart/alternative") }.content as Multipart
        val alternativeParts = (0 until alternative.count).map { alternative.getBodyPart(it) }
        assertTrue(alternativeParts.any { it.isMimeType("text/html") })
        assertTrue(alternativeParts.any { it.isMimeType("text/calendar") && it.contentType.contains("method=CANCEL") })
    }
```

- [ ] **Step 5: Run the MIME tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MailServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS (the test boots the `qa` Spring context with GreenMail on the configured port; if the local MySQL
required by `@SpringBootTest` is not up, run `mvn -Pfast -pl modules/ndopify-server -am test-compile` here and leave
the run to the final `verify`).

---

### Task 2: `VisitCalendarAttendees` (AC2, AC3)

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCalendarAttendees.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCalendarAttendeesTest.kt`

**Interfaces:**
- `internal object VisitCalendarAttendees` in `com.wutsi.ndopify.visit.server.mail`:
  `customer(customer, agent)`, `agent(visit, customer, agent, listing)`, `listingAgent(listing, agent)`,
  `owner(owner, listing)` — each returns the copy's attendee e-mail addresses, blanks dropped.
- Callers: the five visit mailets (Tasks 4–6). Tested directly here.

- [ ] **Step 1: Write the failing `VisitCalendarAttendeesTest`**

Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCalendarAttendeesTest.kt`:

```kotlin
package com.wutsi.ndopify.visit.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.visit.server.domain.VisitEntity
import kotlin.test.Test
import kotlin.test.assertEquals

class VisitCalendarAttendeesTest {
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, email = "ray.sponsible@gmail.com"),
    )
    private val agentA = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, email = "kim.possible@gmail.com"),
    )
    private val agentB = AgentEntity(
        id = 30L,
        party = PartyEntity(id = 300L, email = "john.doe@gmail.com"),
    )
    private val owner = CustomerEntity(
        id = 11L,
        party = PartyEntity(id = 400L, email = "alice@gmail.com"),
    )
    private val ownInventory = ListingEntity(id = 101L, agent = agentA)
    private val coBrokerage = ListingEntity(id = 101L, agent = agentB)
    private val visit = VisitEntity(id = 1L, tenantId = 1L, listingId = 101L, agentId = 20L, customerId = 10L)

    @Test
    fun `AC2 - the customer's copy lists the customer and their agent`() {
        assertEquals(
            listOf("ray.sponsible@gmail.com", "kim.possible@gmail.com"),
            VisitCalendarAttendees.customer(customer, agentA),
        )
    }

    @Test
    fun `AC2 - Agent A's copy lists A and the customer in own-inventory`() {
        assertEquals(
            listOf("kim.possible@gmail.com", "ray.sponsible@gmail.com"),
            VisitCalendarAttendees.agent(visit, customer, agentA, ownInventory),
        )
    }

    @Test
    fun `AC2 - Agent A's copy adds the listing agent in co-brokerage`() {
        assertEquals(
            listOf("kim.possible@gmail.com", "ray.sponsible@gmail.com", "john.doe@gmail.com"),
            VisitCalendarAttendees.agent(visit, customer, agentA, coBrokerage),
        )
    }

    @Test
    fun `AC2 - the listing agent's copy lists B and A only, never the customer`() {
        assertEquals(
            listOf("john.doe@gmail.com", "kim.possible@gmail.com"),
            VisitCalendarAttendees.listingAgent(coBrokerage, agentA),
        )
    }

    @Test
    fun `AC2 - the owner's copy lists the owner and the listing agent only`() {
        assertEquals(
            listOf("alice@gmail.com", "john.doe@gmail.com"),
            VisitCalendarAttendees.owner(owner, coBrokerage),
        )
    }

    @Test
    fun `AC2 - a blank address is left out`() {
        assertEquals(
            listOf("kim.possible@gmail.com", "ray.sponsible@gmail.com"),
            VisitCalendarAttendees.agent(visit, customer, agentA, ListingEntity(id = 101L)),
        )
    }
}
```

- [ ] **Step 2: Create `VisitCalendarAttendees`**

Create `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCalendarAttendees.kt`:

```kotlin
package com.wutsi.ndopify.visit.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.visit.server.domain.VisitEntity

/**
 * The attendees each copy of a scheduled Visit's calendar invitation lists: the visiting Customer and their Agent
 * (A) on the Customer's copy; A, the Customer and — in co-brokerage only — the listing Agent (B) on A's copy; B and A
 * only on B's copy; the Owner and the Listing's Agent (B) on the Owner's copy. No copy to B or the Owner ever carries
 * the visiting Customer, and no attendee gets a name (`CN`). A blank address is left out.
 */
internal object VisitCalendarAttendees {
    fun customer(customer: CustomerEntity, agent: AgentEntity): List<String> =
        addresses(customer.party.email, agent.party.email)

    fun agent(visit: VisitEntity, customer: CustomerEntity, agent: AgentEntity, listing: ListingEntity): List<String> =
        addresses(
            agent.party.email,
            customer.party.email,
            if (visit.agentId != listing.agent.id) listing.agent.party.email else null,
        )

    fun listingAgent(listing: ListingEntity, agent: AgentEntity): List<String> =
        addresses(listing.agent.party.email, agent.party.email)

    fun owner(owner: CustomerEntity, listing: ListingEntity): List<String> =
        addresses(owner.party.email, listing.agent.party.email)

    private fun addresses(vararg emails: String?): List<String> =
        emails.mapNotNull { it?.trim()?.ifBlank { null } }
}
```

- [ ] **Step 3: Run the attendee tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitCalendarAttendeesTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS (6 tests).

---

### Task 3: `VisitCalendar` writes iTIP `REQUEST` / `CANCEL` instead of a `PUBLISH` attachment (AC1–AC4)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCalendar.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCalendarTest.kt`

**Interfaces:**
- `VisitCalendar` keeps constructor `(locationService: LocationService, mailService: MailService, clock: Clock)` and
  exposes:
  - `fun request(visit: VisitEntity, listing: ListingEntity, tenant: TenantEntity, attendees: List<String>, includeLocation: Boolean = true): EmailCalendar?`
  - `fun cancel(...)` with the same signature, returning `METHOD:CANCEL`, `SEQUENCE:1`, `STATUS:CANCELLED`.
  - companion `val DURATION: Duration`, `const val REQUEST = "REQUEST"`, `const val CANCEL = "CANCEL"`.
- Both return `null` when `visit.scheduledAt == null`; both keep `#861`'s UID, UTC times, French copy, `LOCATION` rule,
  escaping and folding; `ORGANIZER;CN="<tenant name>":mailto:<MailService.from>` stays; each attendee is one
  `ATTENDEE;RSVP=FALSE:mailto:<address>` line with no `CN`.
- Callers: the five visit mailets (Tasks 4–6). Tested here and through the mailets' mocks.

- [ ] **Step 1: Rewrite `VisitCalendarTest` to the failing `request` / `cancel` API**

Replace `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCalendarTest.kt` with:

```kotlin
package com.wutsi.ndopify.visit.server.mail

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.platform.mail.EmailCalendar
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
    private val attendees = listOf("ray.sponsible@gmail.com", "kim.possible@gmail.com")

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
    fun `AC1 - request builds the on-site visit invitation`() {
        val request = assertNotNull(calendar.request(visit, listing, tenant, attendees))

        assertEquals("REQUEST", request.method)
        assertEquals("text/calendar; charset=UTF-8; method=REQUEST", request.contentType)
        val lines = lines(request)
        assertEquals("BEGIN:VCALENDAR", lines.first())
        assertEquals("END:VCALENDAR", lines.last())
        assertTrue(lines.contains("VERSION:2.0"))
        assertTrue(lines.contains("PRODID:-//Ndopify//Visite//FR"))
        assertTrue(lines.contains("CALSCALE:GREGORIAN"))
        assertTrue(lines.contains("METHOD:REQUEST"))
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
    fun `AC1 - the reminder repeats the same request event`() {
        val first = lines(assertNotNull(calendar.request(visit, listing, tenant, attendees)))
        val reminder = lines(assertNotNull(calendar.request(visit, listing, tenant, attendees)))

        assertEquals(first, reminder)
        assertTrue(reminder.contains("METHOD:REQUEST"))
        assertTrue(reminder.contains("UID:visite-1-1@ndopify.com"))
        assertTrue(reminder.contains("SEQUENCE:0"))
        assertTrue(reminder.contains("STATUS:CONFIRMED"))
        assertTrue(reminder.contains("ATTENDEE;RSVP=FALSE:mailto:ray.sponsible@gmail.com"))
    }

    @Test
    fun `AC1 - a video visit has no LOCATION and its video texts`() {
        val request = assertNotNull(calendar.request(visit.copy(type = VisitType.VIDEO), listing, tenant, attendees))

        val lines = lines(request)
        assertTrue(lines.none { it.startsWith("LOCATION:") })
        assertTrue(lines.contains("SUMMARY:Visite vidéo : Nice apartment"))
        assertTrue(lines.contains("DESCRIPTION:Visite vidéo (appel WhatsApp) du bien Nice apartment."))
    }

    @Test
    fun `AC1 - a visit without a scheduled slot produces no calendar`() {
        assertNull(calendar.request(visit.copy(scheduledAt = null), listing, tenant, attendees))
        assertNull(calendar.cancel(visit.copy(scheduledAt = null), listing, tenant, attendees))
    }

    @Test
    fun `AC1 - a blank Location omits LOCATION`() {
        val noLocation = listing.copy(neighborhoodId = null, cityId = -1L, landmark = null)
        val lines = lines(assertNotNull(calendar.request(visit, noLocation, tenant, attendees)))

        assertTrue(lines.none { it.startsWith("LOCATION:") })
    }

    @Test
    fun `AC1 - every line ends with CRLF`() {
        val raw = text(assertNotNull(calendar.request(visit, listing, tenant, attendees)))

        assertTrue(raw.endsWith("\r\n"))
        assertFalse(raw.replace("\r\n", "").contains("\n"), "no bare LF")
        assertFalse(raw.replace("\r\n", "").contains("\r"), "no bare CR")
    }

    @Test
    fun `AC1 - TEXT values are escaped`() {
        val tricky = listing.copy(
            title = "Appart, \"A\"; B\\C\nétage",
            landmark = "près; de, tout",
        )
        val lines = lines(assertNotNull(calendar.request(visit, tricky, tenant, attendees)))

        assertTrue(lines.contains("SUMMARY:Visite : Appart\\, \"A\"\\; B\\\\C\\nétage"))
        assertTrue(lines.contains("DESCRIPTION:Visite sur place du bien Appart\\, \"A\"\\; B\\\\C\\nétage."))
        assertTrue(lines.contains("LOCATION:Bastos\\, Yaounde — près de près\\; de\\, tout"))
    }

    @Test
    fun `AC1 - the ORGANIZER parameter is quoted and caret-encoded per RFC 6868`() {
        val lines = lines(assertNotNull(calendar.request(visit, listing, tenant.copy(name = "Ndo \"1\"^2\nB"), attendees)))

        assertTrue(lines.contains("ORGANIZER;CN=\"Ndo ^'1^'^^2^nB\":mailto:no-reply@wutsi.com"))
    }

    @Test
    fun `AC1 - long lines fold at 75 octets without splitting a UTF-8 character`() {
        val title = "é".repeat(60) + " " + "Appartement".repeat(12)
        val request = assertNotNull(calendar.request(visit, listing.copy(title = title), tenant, attendees))
        val raw = text(request)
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
    fun `AC1 - a blank title falls back to Bien n with its id`() {
        val lines = lines(assertNotNull(calendar.request(visit, listing.copy(title = " "), tenant, attendees)))

        assertTrue(lines.contains("SUMMARY:Visite : Bien n° 101"))
        assertTrue(lines.contains("DESCRIPTION:Visite sur place du bien Bien n° 101."))
    }

    @Test
    fun `AC2 - one attendee line per address, without CN and with RSVP FALSE`() {
        val lines = lines(
            assertNotNull(
                calendar.request(
                    visit,
                    listing,
                    tenant,
                    listOf("ray.sponsible@gmail.com", "kim.possible@gmail.com", "john.doe@gmail.com"),
                ),
            ),
        )

        assertEquals(
            listOf(
                "ATTENDEE;RSVP=FALSE:mailto:ray.sponsible@gmail.com",
                "ATTENDEE;RSVP=FALSE:mailto:kim.possible@gmail.com",
                "ATTENDEE;RSVP=FALSE:mailto:john.doe@gmail.com",
            ),
            lines.filter { it.startsWith("ATTENDEE") },
        )
        assertFalse(lines.any { it.startsWith("ATTENDEE") && it.contains("CN=") })
        assertFalse(lines.any { it.contains("RSVP=TRUE") })
    }

    @Test
    fun `AC2 - a blank attendee address is dropped`() {
        val lines = lines(assertNotNull(calendar.request(visit, listing, tenant, listOf("", "ray.sponsible@gmail.com", " "))))

        assertEquals(listOf("ATTENDEE;RSVP=FALSE:mailto:ray.sponsible@gmail.com"), lines.filter { it.startsWith("ATTENDEE") })
    }

    @Test
    fun `AC3 - cancel builds the matching cancellation`() {
        val request = assertNotNull(calendar.request(visit, listing, tenant, attendees))
        val cancel = assertNotNull(calendar.cancel(visit, listing, tenant, attendees))

        assertEquals("CANCEL", cancel.method)
        assertEquals("text/calendar; charset=UTF-8; method=CANCEL", cancel.contentType)
        val cancelledLines = lines(cancel)
        val requestLines = lines(request)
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
            "ATTENDEE;RSVP=FALSE:mailto:ray.sponsible@gmail.com",
            "ATTENDEE;RSVP=FALSE:mailto:kim.possible@gmail.com",
        ).forEach { line ->
            assertTrue(cancelledLines.contains(line), "cancel carries $line")
            assertTrue(requestLines.contains(line), "request carries $line")
        }
    }

    @Test
    fun `AC3 - the calendar carries no address, check-in code, token or name`() {
        val content = text(assertNotNull(calendar.request(visit, listing, tenant, attendees)))

        assertFalse(content.contains("Derrière la pharmacie"), "the access directions stay out")
        assertFalse(content.contains("1234"), "the check-in code stays out")
        assertFalse(content.contains("Ray"), "no customer name")
        assertFalse(content.contains("Kim"), "no agent name")
        assertFalse(content.contains("/visits/"), "no visit-page link")
        assertFalse(content.contains("token"))
    }

    @Test
    fun `AC4 - includeLocation false omits LOCATION on request and cancel`() {
        val hiddenRequest = assertNotNull(calendar.request(visit, listing, tenant, attendees, includeLocation = false))
        val hiddenCancel = assertNotNull(calendar.cancel(visit, listing, tenant, attendees, includeLocation = false))

        assertTrue(lines(hiddenRequest).none { it.startsWith("LOCATION:") })
        assertTrue(lines(hiddenCancel).none { it.startsWith("LOCATION:") })
    }

    private fun text(calendar: EmailCalendar): String = String(calendar.content, StandardCharsets.UTF_8)

    private fun unfold(raw: String): String = raw.removeSuffix("\r\n").replace("\r\n ", "")

    private fun lines(calendar: EmailCalendar): List<String> = unfold(text(calendar)).split("\r\n")

    private fun date(year: Int, month: Int, day: Int, hour: Int, minute: Int): Date =
        Date.from(
            LocalDateTime.of(year, month, day, hour, minute)
                .atZone(ZoneId.of("Africa/Douala"))
                .toInstant(),
        )
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitCalendarTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL at test-compile — `VisitCalendar` has no `request`/`cancel(..., attendees)` returning `EmailCalendar`.

- [ ] **Step 3: Rewrite `VisitCalendar`**

Replace `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCalendar.kt` with:

```kotlin
package com.wutsi.ndopify.visit.server.mail

import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.platform.mail.EmailCalendar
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
 * Builds the iTIP calendar part a scheduled visit's e-mails carry: `METHOD:REQUEST` on the confirmation and the 24 h
 * reminder, `METHOD:CANCEL` on the cancellation. Every e-mail of one visit uses the same UID, so a calendar updates the
 * same event and the cancellation targets it. Each copy passes its own attendees ([VisitCalendarAttendees]); they carry
 * no `CN` and `RSVP=FALSE`, so no name is published and no reply is requested.
 *
 * The event keeps the e-mail's privacy line: the listing's title (never a Customer's or Agent's name), the visit's
 * instant and 1 h length, and — on-site only — the same neighbourhood, city and landmark text as the e-mail; never the
 * exact address, the check-in code or the visit-page token. Times are UTC (no `VTIMEZONE`); the calendar displays the
 * reader's own time zone.
 *
 * [request] and [cancel] return `null` when the visit has no scheduled slot; `includeLocation = false` omits the place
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

        const val REQUEST = "REQUEST"
        const val CANCEL = "CANCEL"

        private const val CRLF = "\r\n"
        private const val MAX_LINE_OCTETS = 75
        private val STAMP_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)
    }

    fun request(
        visit: VisitEntity,
        listing: ListingEntity,
        tenant: TenantEntity,
        attendees: List<String>,
        includeLocation: Boolean = true,
    ): EmailCalendar? = build(visit, listing, tenant, REQUEST, 0, "CONFIRMED", attendees, includeLocation)

    fun cancel(
        visit: VisitEntity,
        listing: ListingEntity,
        tenant: TenantEntity,
        attendees: List<String>,
        includeLocation: Boolean = true,
    ): EmailCalendar? = build(visit, listing, tenant, CANCEL, 1, "CANCELLED", attendees, includeLocation)

    private fun build(
        visit: VisitEntity,
        listing: ListingEntity,
        tenant: TenantEntity,
        method: String,
        sequence: Int,
        status: String,
        attendees: List<String>,
        includeLocation: Boolean,
    ): EmailCalendar? {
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
        val attendeeLines = attendees
            .map { it.trim().replace("\r", "").replace("\n", "") }
            .filter { it.isNotBlank() }
            .map { "ATTENDEE;RSVP=FALSE:mailto:$it" }
        val lines = listOf(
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
        ) + listOfNotNull(
            location?.let { "LOCATION:${escapeText(it)}" },
            "DESCRIPTION:${escapeText(description)}",
            "ORGANIZER;CN=\"${escapeParameter(tenant.name)}\":mailto:${mailService.from}",
        ) + attendeeLines + listOf(
            "END:VEVENT",
            "END:VCALENDAR",
        )
        val content = lines.joinToString(CRLF) { fold(it) } + CRLF
        return EmailCalendar(content = content.toByteArray(StandardCharsets.UTF_8), method = method)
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

- [ ] **Step 4: Run the tests to verify they pass**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitCalendarTest,VisitCalendarAttendeesTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS (`VisitCalendarTest` 15 tests, `VisitCalendarAttendeesTest` 6 tests).

---

### Task 4: Wire the confirmation and reminder mailets (AC1, AC2, AC5)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitConfirmedMailet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitReminderMailet.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitConfirmedMailetTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitReminderMailetTest.kt`

**Interfaces:**
- `VisitConfirmedMailet.send` calls `visitCalendar.request(visit, listing, tenant, VisitCalendarAttendees.customer(customer, agent))`
  for the Customer's e-mail and `visitCalendar.request(visit, listing, tenant, VisitCalendarAttendees.agent(visit, customer, agent, listing))`
  for Agent A's e-mail; each `Email` carries `calendar = …` and no `attachments`.
- `VisitReminderMailet.sendCustomer` / `sendAgent` do the same with `request`.
- Public method signatures unchanged; constructor unchanged.

- [ ] **Step 1: Update `VisitConfirmedMailetTest` with the failing tests**

In `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitConfirmedMailetTest.kt`:

1. Replace the `EmailAttachment` import with `import com.wutsi.ndopify.platform.mail.EmailCalendar`.
2. Add a co-brokerage listing-agent fixture after `agent`:

```kotlin
    private val listingAgent = AgentEntity(
        id = 30L,
        party = PartyEntity(id = 300L, firstName = "John", lastName = "Doe", email = "john.doe@gmail.com"),
    )
```

3. Replace the `attachment` fixture with two calendars:

```kotlin
    private val customerCalendar = EmailCalendar(
        content = "BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n".toByteArray(),
        method = "REQUEST",
    )
    private val agentCalendar = EmailCalendar(
        content = "BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n".toByteArray(),
        method = "REQUEST",
    )
```

4. Replace `AC1 - both confirmation e-mails carry the published visit calendar` with:

```kotlin
    @Test
    fun `AC1 - both confirmation e-mails carry the visit's calendar invitation`() {
        val ownInventory = listing.copy(agent = agent)
        doReturn(customerCalendar).whenever(visitCalendar)
            .request(visit, ownInventory, tenant, listOf("ray.sponsible@gmail.com", "kim.possible@gmail.com"))
        doReturn(agentCalendar).whenever(visitCalendar)
            .request(visit, ownInventory, tenant, listOf("kim.possible@gmail.com", "ray.sponsible@gmail.com"))

        mailet.send(visit, customer, agent, ownInventory)

        verify(visitCalendar).request(
            visit,
            ownInventory,
            tenant,
            listOf("ray.sponsible@gmail.com", "kim.possible@gmail.com"),
        )
        verify(visitCalendar).request(
            visit,
            ownInventory,
            tenant,
            listOf("kim.possible@gmail.com", "ray.sponsible@gmail.com"),
        )
        val customerEmail = email("ray.sponsible@gmail.com")
        val agentEmail = email("kim.possible@gmail.com")
        assertEquals(customerCalendar, customerEmail.calendar)
        assertEquals(agentCalendar, agentEmail.calendar)
        assertEquals(emptyList(), customerEmail.attachments)
        assertEquals(emptyList(), agentEmail.attachments)
    }

    @Test
    fun `AC2 - in co-brokerage Agent A's copy lists Agent A, the Customer and the listing agent`() {
        val coBrokerage = listing.copy(agent = listingAgent)
        val expected = listOf("kim.possible@gmail.com", "ray.sponsible@gmail.com", "john.doe@gmail.com")
        doReturn(agentCalendar).whenever(visitCalendar).request(visit, coBrokerage, tenant, expected)

        mailet.send(visit, customer, agent, coBrokerage)

        verify(visitCalendar).request(visit, coBrokerage, tenant, expected)
        assertEquals(agentCalendar, email("kim.possible@gmail.com").calendar)
    }
```

- [ ] **Step 2: Update `VisitReminderMailetTest` with the failing tests**

In `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitReminderMailetTest.kt`:

1. Replace the `EmailAttachment` import with `import com.wutsi.ndopify.platform.mail.EmailCalendar`.
2. Replace the `attachment` fixture with:

```kotlin
    private val calendar = EmailCalendar(
        content = "BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n".toByteArray(),
        method = "REQUEST",
    )
```

3. Replace the two `AC1 - … carries the published visit calendar` tests with:

```kotlin
    @Test
    fun `AC1 - the customer reminder carries the customer's invitation`() {
        val ownInventory = listing.copy(agent = agent)
        doReturn(calendar).whenever(visitCalendar)
            .request(visit, ownInventory, tenant, listOf("ray.sponsible@gmail.com", "kim.possible@gmail.com"))

        mailet.sendCustomer(visit, customer, agent, ownInventory)

        val email = email()
        assertEquals(calendar, email.calendar)
        assertEquals(emptyList(), email.attachments)
        verify(visitCalendar).request(
            visit,
            ownInventory,
            tenant,
            listOf("ray.sponsible@gmail.com", "kim.possible@gmail.com"),
        )
    }

    @Test
    fun `AC1 - the agent reminder carries the agent's invitation`() {
        val ownInventory = listing.copy(agent = agent)
        doReturn(calendar).whenever(visitCalendar)
            .request(visit, ownInventory, tenant, listOf("kim.possible@gmail.com", "ray.sponsible@gmail.com"))

        mailet.sendAgent(visit, customer, agent, ownInventory)

        val email = email()
        assertEquals(calendar, email.calendar)
        assertEquals(emptyList(), email.attachments)
        verify(visitCalendar).request(
            visit,
            ownInventory,
            tenant,
            listOf("kim.possible@gmail.com", "ray.sponsible@gmail.com"),
        )
    }
```

- [ ] **Step 3: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitConfirmedMailetTest,VisitReminderMailetTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL at test-compile — the mock `VisitCalendar` has no `request`, and `Email` has no `calendar`.

- [ ] **Step 4: Wire `VisitConfirmedMailet`**

In `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitConfirmedMailet.kt`:

- Update the KDoc line `* Both copies carry the visit's calendar file ([VisitCalendar]).` to
  `* Both copies carry the visit's native calendar invitation ([VisitCalendar]) with their own attendees.`
- Replace `val calendar = visitCalendar.publish(visit, listing, tenant)` with:

```kotlin
        val customerCalendar = visitCalendar.request(
            visit,
            listing,
            tenant,
            VisitCalendarAttendees.customer(customer, agent),
        )
        val agentCalendar = visitCalendar.request(
            visit,
            listing,
            tenant,
            VisitCalendarAttendees.agent(visit, customer, agent, listing),
        )
```

- On the customer `Email(...)`, replace `attachments = listOfNotNull(calendar),` with `calendar = customerCalendar,`.
- On the agent `Email(...)`, replace `attachments = listOfNotNull(calendar),` with `calendar = agentCalendar,`.
- Change nothing else (sender, recipient, subject, body, context).

- [ ] **Step 5: Wire `VisitReminderMailet`**

In `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitReminderMailet.kt`:

- Update the KDoc line `* Both copies carry the visit's calendar file ([VisitCalendar]).` to
  `* Both copies carry the visit's native calendar invitation ([VisitCalendar]) with their own attendees.`
- In `sendCustomer`, replace `attachments = listOfNotNull(visitCalendar.publish(visit, listing, tenant)),` with:

```kotlin
                calendar = visitCalendar.request(
                    visit,
                    listing,
                    tenant,
                    VisitCalendarAttendees.customer(customer, agent),
                ),
```

- In `sendAgent`, replace `attachments = listOfNotNull(visitCalendar.publish(visit, listing, tenant)),` with:

```kotlin
                calendar = visitCalendar.request(
                    visit,
                    listing,
                    tenant,
                    VisitCalendarAttendees.agent(visit, customer, agent, listing),
                ),
```

- Change nothing else.

- [ ] **Step 6: Run the mailet tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitConfirmedMailetTest,VisitReminderMailetTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

---

### Task 5: Wire the cancellation and co-brokerage mailets (AC2, AC3, AC5)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCancelledMailet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/CoBrokerageVisitMailet.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCancelledMailetTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/CoBrokerageVisitMailetTest.kt`

**Interfaces:**
- `VisitCancelledMailet.sendToCustomer` / `sendToAgent` keep their guards (`cancelledBy` AGENT / CUSTOMER; `SYSTEM`
  sends nothing) and pass `VisitCalendarAttendees.customer(...)` / `.agent(...)` to `visitCalendar.cancel`.
  `Email.calendar` carries the result; no `attachments`.
- `CoBrokerageVisitMailet.sendConfirmed` / `sendReminder` pass
  `VisitCalendarAttendees.listingAgent(listing, agent)` to `visitCalendar.request`; `sendCancelled` passes it to
  `visitCalendar.cancel`; `sendNoShow` keeps `{ null }`. `Email.calendar` carries `calendar(tenant)`.

- [ ] **Step 1: Update `VisitCancelledMailetTest` with the failing tests**

In `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCancelledMailetTest.kt`:

1. Replace the `EmailAttachment` import with `import com.wutsi.ndopify.platform.mail.EmailCalendar`.
2. Replace the `attachment` fixture with:

```kotlin
    private val attachment = EmailCalendar(
        content = "BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n".toByteArray(),
        method = "CANCEL",
    )
```

3. Replace the two `AC2 - … cancellation e-mail carries the cancelled visit` tests with:

```kotlin
    @Test
    fun `AC3 - the customer cancellation e-mail carries the cancel invitation`() {
        val cancelled = visit.copy(cancelledBy = VisitParty.AGENT)
        val attendees = listOf("ray.sponsible@gmail.com", "kim.possible@gmail.com")
        doReturn(attachment).whenever(visitCalendar).cancel(cancelled, listing, tenant, attendees)

        mailet.sendToCustomer(cancelled, customer, agent, listing)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals(attachment, email.firstValue.calendar)
        assertEquals(emptyList(), email.firstValue.attachments)
        verify(visitCalendar).cancel(cancelled, listing, tenant, attendees)
    }

    @Test
    fun `AC3 - the agent cancellation e-mail carries the cancel invitation`() {
        val attendees = listOf("kim.possible@gmail.com", "ray.sponsible@gmail.com")
        doReturn(attachment).whenever(visitCalendar).cancel(visit, listing, tenant, attendees)

        mailet.sendToAgent(visit, customer, agent, listing)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals(attachment, email.firstValue.calendar)
        assertEquals(emptyList(), email.firstValue.attachments)
        verify(visitCalendar).cancel(visit, listing, tenant, attendees)
    }
```

- [ ] **Step 2: Update `CoBrokerageVisitMailetTest` with the failing tests**

In `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/CoBrokerageVisitMailetTest.kt`:

1. Replace the `EmailAttachment` import with `import com.wutsi.ndopify.platform.mail.EmailCalendar`.
2. Replace the `attachment` fixture with:

```kotlin
    private val requestCalendar = EmailCalendar(
        content = "BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n".toByteArray(),
        method = "REQUEST",
    )
    private val cancelCalendar = EmailCalendar(
        content = "BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n".toByteArray(),
        method = "CANCEL",
    )
```

3. Replace the four `AC1` / `AC2` / `AC5` calendar tests with:

```kotlin
    @Test
    fun `AC1 - the co-brokerage confirmation carries the request calendar for B and A`() {
        val attendees = listOf("john.doe@gmail.com", "kim.possible@gmail.com")
        doReturn(requestCalendar).whenever(visitCalendar).request(visit, listing, tenant, attendees)

        mailet.sendConfirmed(visit, listing, searchAgent)

        val email = email("john.doe@gmail.com")
        assertEquals(requestCalendar, email.calendar)
        assertEquals(emptyList(), email.attachments)
        verify(visitCalendar).request(visit, listing, tenant, attendees)
    }

    @Test
    fun `AC1 - the co-brokerage reminder carries the request calendar for B and A`() {
        val attendees = listOf("john.doe@gmail.com", "kim.possible@gmail.com")
        doReturn(requestCalendar).whenever(visitCalendar).request(visit, listing, tenant, attendees)

        mailet.sendReminder(visit, listing, searchAgent)

        val email = email("john.doe@gmail.com")
        assertEquals(requestCalendar, email.calendar)
        verify(visitCalendar).request(visit, listing, tenant, attendees)
    }

    @Test
    fun `AC2 - the co-brokerage cancellation carries the cancel calendar for B and A`() {
        val cancelled = visit.copy(cancelledBy = VisitParty.AGENT)
        val attendees = listOf("john.doe@gmail.com", "kim.possible@gmail.com")
        doReturn(cancelCalendar).whenever(visitCalendar).cancel(cancelled, listing, tenant, attendees)

        mailet.sendCancelled(cancelled, listing, searchAgent)

        val email = email("john.doe@gmail.com")
        assertEquals(cancelCalendar, email.calendar)
        verify(visitCalendar).cancel(cancelled, listing, tenant, attendees)
    }

    @Test
    fun `AC5 - the co-brokerage no-show carries no calendar and no attachment`() {
        mailet.sendNoShow(visit.copy(noShowReason = VisitNoShowReason.CUSTOMER_ABSENT), listing, searchAgent)

        val email = email("john.doe@gmail.com")
        assertEquals(null, email.calendar)
        assertEquals(emptyList(), email.attachments)
        verifyNoInteractions(visitCalendar)
    }
```

- [ ] **Step 3: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitCancelledMailetTest,CoBrokerageVisitMailetTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL at test-compile.

- [ ] **Step 4: Wire `VisitCancelledMailet`**

In `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCancelledMailet.kt`:

- Update the KDoc line `* The sent copy carries the matching cancellation calendar file ([VisitCalendar]).` to
  `* The sent copy carries the matching cancellation calendar invitation ([VisitCalendar]) with its own attendees.`
- Add a `attendees: List<String>,` parameter to the private `send(...)` after `listing`, and pass
  `attendees = VisitCalendarAttendees.customer(customer, agent),` in `sendToCustomer` and
  `attendees = VisitCalendarAttendees.agent(visit, customer, agent, listing),` in `sendToAgent`.
- In the private `send`, replace `attachments = listOfNotNull(visitCalendar.cancel(visit, listing, tenant)),` with
  `calendar = visitCalendar.cancel(visit, listing, tenant, attendees),`.
- Keep both `cancelledBy` guards unchanged (`SYSTEM`, self-cancellation send nothing).

- [ ] **Step 5: Wire `CoBrokerageVisitMailet`**

In `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/CoBrokerageVisitMailet.kt`:

- Replace the `EmailAttachment` import with `import com.wutsi.ndopify.platform.mail.EmailCalendar`.
- Update the KDoc sentence `* The confirmation, the reminder and the cancellation carry the visit's calendar file ([VisitCalendar]); the no-show` to `* The confirmation, the reminder and the cancellation carry the visit's calendar invitation ([VisitCalendar]); the no-show`.
- Replace the three `calendar = { visitCalendar.publish(...) }` / `cancel(...)` lambdas with:

```kotlin
            calendar = { tenant ->
                visitCalendar.request(visit, listing, tenant, VisitCalendarAttendees.listingAgent(listing, agent))
            },
```

for `sendConfirmed` and `sendReminder`, and:

```kotlin
            calendar = { tenant ->
                visitCalendar.cancel(visit, listing, tenant, VisitCalendarAttendees.listingAgent(listing, agent))
            },
```

for `sendCancelled`.
- In the private `send`, change the parameter type to `calendar: (TenantEntity) -> EmailCalendar? = { null },` and
  replace `attachments = listOfNotNull(calendar(tenant)),` with `calendar = calendar(tenant),`.
- `sendNoShow` keeps the default lambda and carries no calendar.

- [ ] **Step 6: Run the mailet tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitCancelledMailetTest,CoBrokerageVisitMailetTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

---

### Task 6: Wire the Owner mailet (replaces #877) (AC4, AC2, AC5)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerMailet.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerMailetTest.kt`

**Interfaces:**
- `VisitOwnerMailet` gains `private val visitCalendar: VisitCalendar,` as its last constructor parameter;
  `sendConfirmed` calls `visitCalendar.request(visit, listing, tenant, VisitCalendarAttendees.owner(owner, listing), includeLocation = false)`
  and `sendCancelled` calls `visitCalendar.cancel(...)` with the same attendees and `includeLocation = false`.
  Its `Email` carries `calendar = calendar(tenant)` and no attachments.
- Callers: Spring bean wiring and `VisitOwnerMailetTest`; `VisitOwnerTemplateTest` and `VisitNotificationServiceTest`
  mock the mailet and stay unchanged.

- [ ] **Step 1: Update `VisitOwnerMailetTest` with the failing tests**

In `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerMailetTest.kt`:

1. Add `import com.wutsi.ndopify.platform.mail.EmailCalendar`.
2. Add the mock and pass it to the mailet:

```kotlin
    private val imageService = mockMailImageService()
    private val visitCalendar = mock<VisitCalendar>()
    private val mailet =
        VisitOwnerMailet(tenantService, mailService, mailBodyResolver, listingImageService, imageService, visitCalendar)
```

3. Add the fixtures after `visit`:

```kotlin
    private val contactCalendar = EmailCalendar(
        content = "BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n".toByteArray(),
        method = "REQUEST",
    )
    private val cancelCalendar = EmailCalendar(
        content = "BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n".toByteArray(),
        method = "CANCEL",
    )
```

4. Add the AC4 tests after `no WhatsApp - no reply button`:

```kotlin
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
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitOwnerMailetTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL at test-compile — `VisitOwnerMailet` takes five constructor arguments, not six.

- [ ] **Step 3: Implement `VisitOwnerMailet`**

In `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerMailet.kt`:

- Add imports:

```kotlin
import com.wutsi.ndopify.platform.mail.EmailCalendar
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
```

- Add the calendar sentence to the class KDoc, right after the `MailImages` sentence:

```kotlin
 * The confirmation and the cancellation carry the Visit's native calendar invitation ([VisitCalendar]) with
 * `includeLocation = false` — the Owner's privacy allow-list excludes the place and landmark — and attendees the
 * Owner and the Listing's Agent only ([VisitCalendarAttendees]).
```

- Add the last constructor parameter:

```kotlin
    private val visitCalendar: VisitCalendar,
```

- Replace `sendConfirmed` and `sendCancelled` with:

```kotlin
    fun sendConfirmed(visit: VisitEntity, listing: ListingEntity, owner: CustomerEntity) =
        send(
            visit = visit,
            listing = listing,
            owner = owner,
            template = TEMPLATE_CONFIRMED,
            subjectTemplate = SUBJECT_CONFIRMED,
            calendar = { tenant ->
                visitCalendar.request(
                    visit,
                    listing,
                    tenant,
                    VisitCalendarAttendees.owner(owner, listing),
                    includeLocation = false,
                )
            },
        )

    fun sendCancelled(visit: VisitEntity, listing: ListingEntity, owner: CustomerEntity) =
        send(
            visit = visit,
            listing = listing,
            owner = owner,
            template = TEMPLATE_CANCELLED,
            subjectTemplate = SUBJECT_CANCELLED,
            calendar = { tenant ->
                visitCalendar.cancel(
                    visit,
                    listing,
                    tenant,
                    VisitCalendarAttendees.owner(owner, listing),
                    includeLocation = false,
                )
            },
        )
```

- Add the `calendar` parameter to the private `send`:

```kotlin
    private fun send(
        visit: VisitEntity,
        listing: ListingEntity,
        owner: CustomerEntity,
        template: String,
        subjectTemplate: String,
        calendar: (TenantEntity) -> EmailCalendar?,
    ) {
```

- In the `Email(...)` call inside `send`, after `body = ...`, add:

```kotlin
                calendar = calendar(tenant),
```

- Change nothing else in the file.

- [ ] **Step 4: Run the Owner mailet tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitOwnerMailetTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS (9 tests).

---

### Task 7: Out-of-scope mailet tests and multipart-aware MIME readers (AC5)

**Files:**
- Modify: `visit/server/mail/VisitRequestedMailetTest.kt`, `VisitExpiredMailetTest.kt`, `VisitCompletedMailetTest.kt`, `VisitNoShowMailetTest.kt`, `VisitFeedbackMailetTest.kt`, `match/server/mail/MatchVisitReminderMailetTest.kt`, `match/server/mail/MatchVisitAgentNudgeMailetTest.kt`
- Modify: `platform/telegram/TelegramCoBrokerageVisitEndpointTest.kt`
- Modify: `BaseEndpointIntegrationTest.kt`

- [ ] **Step 1: Update the seven out-of-scope mailet tests**

In each file below, rename the test `AC5 - … carries no calendar attachment` to `AC5 - … carries no calendar part` and
replace the assertion line

```kotlin
        assertTrue(captor.allValues.all { it.attachments.isEmpty() }, "no calendar file on an out-of-scope e-mail")
```

with:

```kotlin
        assertTrue(
            captor.allValues.all { it.calendar == null && it.attachments.isEmpty() },
            "no calendar part on an out-of-scope e-mail",
        )
```

The exact new test names:

| Test file | Test name |
|---|---|
| `visit/server/mail/VisitRequestedMailetTest.kt` | `AC5 - a requested visit e-mail carries no calendar part` |
| `visit/server/mail/VisitExpiredMailetTest.kt` | `AC5 - an expired visit e-mail carries no calendar part` |
| `visit/server/mail/VisitCompletedMailetTest.kt` | `AC5 - a completed visit e-mail carries no calendar part` |
| `visit/server/mail/VisitNoShowMailetTest.kt` | `AC5 - a no-show visit e-mail carries no calendar part` |
| `visit/server/mail/VisitFeedbackMailetTest.kt` | `AC5 - a feedback visit e-mail carries no calendar part` |
| `match/server/mail/MatchVisitReminderMailetTest.kt` | `AC5 - a match visit reminder e-mail carries no calendar part` |
| `match/server/mail/MatchVisitAgentNudgeMailetTest.kt` | `AC5 - a match visit nudge e-mail carries no calendar part` |

- [ ] **Step 2: Update the GreenMail body reader**

In `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/BaseEndpointIntegrationTest.kt`, update the `mailBodyOf`
KDoc:

```kotlin
    /**
     * The readable HTML body of a received e-mail: its inline part when the message is multipart (such as a visit
     * e-mail's HTML body beside its calendar part), the content itself otherwise.
     */
```

In `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramCoBrokerageVisitEndpointTest.kt`,
replace:

```kotlin
        assertFalse(owner.content.toString().contains("Ray Sponsible"))
        assertFalse(owner.content.toString().contains("secret@example.com"))
```

with:

```kotlin
        assertFalse(mailBodyOf(owner).contains("Ray Sponsible"))
        assertFalse(mailBodyOf(owner).contains("secret@example.com"))
```

- [ ] **Step 3: Run the affected unit tests**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitRequestedMailetTest,VisitExpiredMailetTest,VisitCompletedMailetTest,VisitNoShowMailetTest,VisitFeedbackMailetTest,MatchVisitReminderMailetTest,MatchVisitAgentNudgeMailetTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

---

### Task 8: Verification and commit (AC1–AC5)

**Files:** none new.

- [ ] **Step 1: Check the tree and greps**

Run:

```bash
git status --porcelain
grep -rn "visitCalendar\|VisitCalendar\|\.calendar\|EmailCalendar" modules/ndopify-server/src/main/kotlin modules/ndopify-server/src/test/kotlin
grep -rn "publish(visit\|method=PUBLISH\|EmailAttachment" modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit
```

Expected: `git status --porcelain` names only the files in the File Structure table (and no `.bir/`); every visit
mailet that carries a calendar passes `calendar = visitCalendar.request/cancel(...)` with its copy's
`VisitCalendarAttendees`; no visit source mentions `publish`, `method=PUBLISH` or `EmailAttachment`.

- [ ] **Step 2: Run the module verification**

Run: `mvn -pl modules/ndopify-server -am verify`
Expected: `BUILD SUCCESS` — ktlint clean, all unit/endpoint/job tests green (local MySQL and SMTP as described in
`modules/ndopify-server/AGENTS.md`), JaCoCo coverage gate met.

- [ ] **Step 3: Commit**

```bash
git add modules/ndopify-server
git commit -m "feat(server): add native calendar invitations to visit e-mails" -m "Refs #878"
```

(The commit carries the branch attribution trailer; no record, PRD or prototype is committed.)

---

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1 | `MailServiceTest`: `AC1 - a calendar part sits beside the HTML body, never as an attachment`; `VisitCalendarTest`: `AC1 - request builds the on-site visit invitation`, `AC1 - the reminder repeats the same request event`, `AC1 - a video visit has no LOCATION and its video texts`, `AC1 - a visit without a scheduled slot produces no calendar`, `AC1 - a blank Location omits LOCATION`, `AC1 - every line ends with CRLF`, `AC1 - TEXT values are escaped`, `AC1 - the ORGANIZER parameter is quoted and caret-encoded per RFC 6868`, `AC1 - long lines fold at 75 octets without splitting a UTF-8 character`, `AC1 - a blank title falls back to Bien n with its id`; `VisitConfirmedMailetTest`: `AC1 - both confirmation e-mails carry the visit's calendar invitation`; `VisitReminderMailetTest`: `AC1 - the customer reminder carries the customer's invitation`, `AC1 - the agent reminder carries the agent's invitation`; `CoBrokerageVisitMailetTest`: `AC1 - the co-brokerage confirmation carries the request calendar for B and A`, `AC1 - the co-brokerage reminder carries the request calendar for B and A` |
| AC2 | `VisitCalendarAttendeesTest`: all six `AC2 - …` tests (customer, A own-inventory, A co-brokerage, B, Owner, blank address); `VisitCalendarTest`: `AC2 - one attendee line per address, without CN and with RSVP FALSE`, `AC2 - a blank attendee address is dropped`; `VisitConfirmedMailetTest`: `AC2 - in co-brokerage Agent A's copy lists Agent A, the Customer and the listing agent`; `CoBrokerageVisitMailetTest`: `AC2 - the co-brokerage cancellation carries the cancel calendar for B and A`; `VisitOwnerMailetTest`: `AC4 - …` assertions of the Owner + listing agent attendee list |
| AC3 | `VisitCalendarTest`: `AC3 - cancel builds the matching cancellation`, `AC3 - the calendar carries no address, check-in code, token or name`; `VisitCancelledMailetTest`: `AC3 - the customer cancellation e-mail carries the cancel invitation`, `AC3 - the agent cancellation e-mail carries the cancel invitation`, `the agent is not told when it cancelled itself`, `the customer is not told when it cancelled itself`; `CoBrokerageVisitMailetTest`: `AC2 - the co-brokerage cancellation carries the cancel calendar for B and A`; `VisitNotificationServiceTest` and `VisitCancelledNotifierTest` stay green (routing unchanged) |
| AC4 | `VisitOwnerMailetTest`: `AC4 - the owner confirmation carries the request calendar without location for the owner and the listing agent`, `AC4 - the owner cancellation carries the cancel calendar without location`, plus its existing recipient, sender, subject, body and context tests; `VisitCalendarTest`: `AC4 - includeLocation false omits LOCATION on request and cancel`; `VisitOwnerTemplateTest` and `VisitNotificationServiceTest` stay green |
| AC5 | the seven out-of-scope mailet AC5 tests and `CoBrokerageVisitMailetTest`: `AC5 - the co-brokerage no-show carries no calendar and no attachment`; `MailServiceTest`: `a calendar part and an attachment share one message` and the attachment tests; all existing mailet recipient/sender/subject/context assertions stay green; `DomainDependencyTest` passes; no DTO, endpoint, job, migration, template, web-app or Telegram change |

## QA

The delivered calendar part crosses SES and the recipient's mail client (Gmail, Outlook, Yahoo), which exist only on
TEST; the calendar content, the MIME structure, the attendees and the routing are pinned by the repository's tests. The
manual scripts use the `busy-agent` persona on a Listing whose Owner and counterpart mailboxes the tester can read.

```yaml
- ac: AC1
  type: manual
  title: Visit e-mails show the native calendar card and add the Visit in one tap
  as: busy-agent
  start: "partner-central: /home"
  steps:
    - With an agent account whose mailbox you can read, open a published Listing with an accepted match and no open Visit.
    - Book a future On-site Visit for that match, then open the agent's confirmation e-mail in Gmail, Outlook or Yahoo.
    - Check the calendar card shown in the message, click "Add to calendar", then open the calendar.
    - When the 24 h reminder arrives, open it too.
  expect:
    - The confirmation e-mail shows the native calendar card (Add to calendar / Accept / Maybe / Decline) and no visite-<id>.ics attachment.
    - Adding it creates one one-hour event on the Visit's scheduled date and time, titled "Visite : <Listing title>" with description "Visite sur place du bien <Listing title>.".
    - The event's location is the Listing's neighbourhood and city with "près de <landmark>", and its organizer is the Tenant's name and sender address; no exact address or Check-in code appears.
    - The 24 h reminder shows the same event, does not create a second event, and does not ask for a reply.
  note: "Real delivery through SES and each client's native card exist only on TEST; MailServiceTest pins the multipart/alternative part and VisitCalendarTest pins the event, UID, SEQUENCE:0, RSVP=FALSE and the reminder's identical event."

- ac: AC2
  type: manual
  title: Each recipient's invitation lists the right attendees and never leaks Customer data
  as: busy-agent
  start: "partner-central: /home"
  steps:
    - Book a future On-site co-brokerage Visit on a Listing whose Owner and listing-agent mailboxes you can read.
    - Open the confirmation e-mail of the visiting Customer, of Agent A, of the listing Agent B and of the Owner, and open each event's attendee details.
  expect:
    - The Customer's invitation lists the Customer and Agent A only.
    - Agent A's invitation lists Agent A, the Customer and the listing Agent B.
    - The listing Agent B's invitation lists B and A only, with no Customer name, e-mail or other Customer data.
    - The Owner's invitation lists the Owner and the listing Agent B only, with no Customer data and no location.
    - No invitation shows an exact address, access directions, Check-in code, Visit page link or token, WhatsApp number, or a Customer's or Agent's name.
  note: "The delivered per-copy attendee lines and the absence of Customer data on B's and Owner's copies are pinned by VisitCalendarAttendeesTest, VisitCalendarTest and VisitOwnerMailetTest; the native card rendering itself is checked in AC1's script."

- ac: AC3
  type: covered
  title: Cancellation e-mails carry the matching cancel invitation for the same Visit
  note: "VisitCalendarTest pins METHOD:CANCEL, SEQUENCE:1, STATUS:CANCELLED, the shared UID, start, end, summary, Location, description, organizer and attendees; VisitCancelledMailetTest and CoBrokerageVisitMailetTest pin the cancel part on every cancellation e-mail sent today; VisitNotificationServiceTest and VisitCancelledNotifierTest pin the unchanged routing, including the accepted stale-event cases (SYSTEM, Telegram-only agent notice, self-cancellation). The delivered MIME path is the one AC1's script checks."

- ac: AC4
  type: manual
  title: Owner confirmation and cancellation show the native calendar card without location
  as: busy-agent
  start: "partner-central: /home"
  steps:
    - With an agent account on a Listing whose Owner's mailbox you can read, open a published Listing with an accepted match and no open Visit.
    - Book a future On-site Visit for that match, then read the Owner's confirmation e-mail in a mail client.
    - Cancel that Visit while the Listing mandate is still live, then read the Owner's cancellation e-mail.
  expect:
    - Both Owner e-mails show the native calendar card (request on the confirmation, cancellation on the cancellation) and no visite-<id>.ics attachment.
    - The event has no location: neither the Listing's neighbourhood, city or landmark nor the exact address appears.
    - The Owner's copies show or list only the Owner and the Listing's Agent as attendees, with no visiting Customer name or e-mail.
    - The Owner's recipient, sender, subject and body are the same as before.
  note: "Real delivery to the Owner's mailbox exists only on TEST; VisitOwnerMailetTest pins includeLocation=false, the Owner + Listing Agent attendees, the calendar as the only content and the unchanged e-mail, and VisitCalendarTest pins the omitted LOCATION."

- ac: AC5
  type: covered
  title: The other Visit e-mails, the Telegram notice and the scope are unchanged
  note: "The seven out-of-scope mailet tests and CoBrokerageVisitMailetTest assert no calendar part and no attachment; the in-scope mailet tests keep their recipient, sender, subject and body assertions; MailServiceTest pins the generic attachment branch and no attachment for a calendar part; DomainDependencyTest passes and the diff touches no DTO, endpoint, job, migration, template, web page or Telegram message."
```
