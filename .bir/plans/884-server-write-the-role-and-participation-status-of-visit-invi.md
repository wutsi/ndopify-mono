# Write the role and participation status of Visit invitation attendees — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #884 · **Epic:** none · **Blocked by:** none
**Base:** b858ea0fbfb2ffacf0bbd74df29d06d71228e4a7
**Builds on:** none

**Goal:** Every attendee line of a Visit's calendar invitation is
`ATTENDEE;ROLE=REQ-PARTICIPANT;PARTSTAT=NEEDS-ACTION;RSVP=FALSE:mailto:<email>`; nothing else changes.

**Architecture:** `VisitCalendar.build` is the only writer of attendee lines, and `request` (confirmation, 24 h
reminder) and `cancel` (cancellation) both go through it. One string literal changes there. The existing `fold` already
wraps the longer line.

**Tech Stack:** Kotlin, JUnit 5 + `kotlin.test`, mockito-kotlin, Maven (ktlint + JaCoCo).

**Spec:** [story #884](https://github.com/wutsi/ndopify-mono/issues/884) (AC1–AC3, assumptions, out of scope). It
builds on the merged [#878 plan](878-server-add-native-calendar-invitations-to-visit-e-mails.md). `UI: no`.

## File Structure

`<main>` is `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail`, `<test>` is
`modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail`.

| Path | Change |
| --- | --- |
| [`<main>/VisitCalendar.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCalendar.kt) | **modify**; the attendee line literal and the class KDoc |
| [`<test>/VisitCalendarTest.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCalendarTest.kt) | **modify**; the old format's expectations, one AC1 and one AC3 test |

**Untouched:** `VisitCalendarAttendees` (who attends each copy), the mailets, `platform/mail/`, every e-mail template,
every other module.

## Global Constraints

- **Scope** (YAGNI-1, KISS-1): one literal; no new function, parameter, setting or dependency in the main code. No button
  or link in an e-mail, no `RSVP=TRUE`, no `CN`.
- **One writer** (SOC-1, DRY-1): only `VisitCalendar` formats attendee lines; no mailet does.
- **Tests** (TDD-2, TDD-8): unit tests at `VisitCalendar`, `kotlin.test` assertions, watched failing first.
- **Docs** (DOC-3): the class KDoc states the new parameters; no `AGENTS.md` line.

## Review Focus

- **Folding:** the text before the address is already 70 octets, so nearly every attendee line now folds, inside the
  address. A test on an attendee must read unfolded lines (`lines(...)`), never the raw text. The AC1 test pins the
  75-octet limit.
- **Cancellation:** it must carry the same attendee format as the request. The AC1 test covers both.
- **Anything else moving:** the organizer, the order of the properties or `SEQUENCE`. The AC3 test pins every line.

---

### Task 1: The attendee line format

**Files:**
- Modify: `<main>/VisitCalendar.kt` (the class KDoc; the `attendeeLines` mapping in `build`)
- Test: `<test>/VisitCalendarTest.kt`

**Interfaces:** `request` and `cancel` keep their signatures and return type.

- [ ] **Step 1: Write the failing tests**

In `VisitCalendarTest`, add this helper beside `text`:

```kotlin
    private fun attendeeLine(email: String): String =
        "ATTENDEE;ROLE=REQ-PARTICIPANT;PARTSTAT=NEEDS-ACTION;RSVP=FALSE:mailto:$email"
```

Replace each of the 7 literals `"ATTENDEE;RSVP=FALSE:mailto:<address>"` with `attendeeLine("<address>")`, keeping its
address. Then add:

```kotlin
    @Test
    fun `AC1 - request and cancel write each attendee's role and participation status, folded at 75 octets`() {
        listOf(
            assertNotNull(calendar.request(visit, listing, tenant, attendees)),
            assertNotNull(calendar.cancel(visit, listing, tenant, attendees)),
        ).forEach { invitation ->
            assertEquals(attendees.map { attendeeLine(it) }, lines(invitation).filter { it.startsWith("ATTENDEE") })
            val physical = text(invitation).split("\r\n")
            assertTrue(physical.all { it.toByteArray(StandardCharsets.UTF_8).size <= 75 })
        }
    }

    @Test
    fun `AC3 - request and cancel carry exactly the expected lines around the attendees`() {
        fun expected(method: String, sequence: Int, status: String) = listOf(
            "BEGIN:VCALENDAR",
            "VERSION:2.0",
            "PRODID:-//Ndopify//Visite//FR",
            "CALSCALE:GREGORIAN",
            "METHOD:$method",
            "BEGIN:VEVENT",
            "UID:visite-1-1@ndopify.com",
            "DTSTAMP:20261201T083000Z",
            "DTSTART:20261202T090000Z",
            "DTEND:20261202T100000Z",
            "SEQUENCE:$sequence",
            "STATUS:$status",
            "SUMMARY:Visite : Nice apartment",
            "LOCATION:Bastos\\, Yaounde — près de Rue 1.234\\, Bonapriso",
            "DESCRIPTION:Visite sur place du bien Nice apartment.",
            "ORGANIZER;CN=\"Ndopify\":mailto:${mailService.from}",
        ) + attendees.map { attendeeLine(it) } + listOf(
            "END:VEVENT",
            "END:VCALENDAR",
        )

        assertEquals(
            expected("REQUEST", 0, "CONFIRMED"),
            lines(assertNotNull(calendar.request(visit, listing, tenant, attendees))),
        )
        assertEquals(
            expected("CANCEL", 1, "CANCELLED"),
            lines(assertNotNull(calendar.cancel(visit, listing, tenant, attendees))),
        )
    }
```

AC2 needs no new test: `AC2 - one attendee line per address, without CN and with RSVP FALSE` pins the order and the
absence of `CN`, and `VisitCalendarAttendeesTest` pins the attendees of each copy.

- [ ] **Step 2: Run them to see them fail**

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitCalendarTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: 17 tests run, 6 failures: the two new tests and the four that use `attendeeLine`. Each failure shows the old
`ATTENDEE;RSVP=FALSE` line or misses the new one.

- [ ] **Step 3: Change the format**

In `VisitCalendar.build`, the `attendeeLines` mapping becomes:

```kotlin
            .map { "ATTENDEE;ROLE=REQ-PARTICIPANT;PARTSTAT=NEEDS-ACTION;RSVP=FALSE:mailto:$it" }
```

In the class KDoc, the sentence that starts "Each copy passes its own attendees" becomes:

```kotlin
 * same event and the cancellation targets it. Each copy passes its own attendees ([VisitCalendarAttendees]), each written
 * as a required participant who has not answered (`ROLE=REQ-PARTICIPANT`, `PARTSTAT=NEEDS-ACTION`), with no `CN` and
 * `RSVP=FALSE`, so no name is published and no reply is requested.
```

- [ ] **Step 4: Run the calendar and mailet tests**

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitCalendarTest,VisitCalendarAttendeesTest,VisitConfirmedMailetTest,VisitReminderMailetTest,VisitCancelledMailetTest,CoBrokerageVisitMailetTest,VisitOwnerMailetTest,MailServiceTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: PASS, 84 tests.

- [ ] **Step 5: Verify the module, then commit**

```bash
mvn -pl modules/ndopify-server -am verify
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCalendar.kt modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCalendarTest.kt
git commit -m "feat(server): write the role and participation status of visit invitation attendees" -m "Refs #884"
```

Expected: BUILD SUCCESS (ktlint, tests, coverage gate). Add the attribution trailers to the commit.

## QA

One module decides the text of the invitation, and its delivery path (MIME part, sender, recipients) does not change, so
no criterion needs a check on TEST. Whether Gmail shows its add-to-calendar button is not a criterion of this story.

```yaml
- ac: AC1
  type: covered
  title: Each attendee line carries its role, participation status and RSVP=FALSE
  note: "VisitCalendarTest pins the exact unfolded line and the 75-octet folding on the request (confirmation and reminder) and the cancellation; TEST adds nothing to a fixed text."

- ac: AC2
  type: covered
  title: The attendees of each copy, their order and the absence of a name do not change
  note: "VisitCalendarAttendeesTest pins who attends each copy, and VisitCalendarTest the order and the absence of CN; both are logic of one module."

- ac: AC3
  type: covered
  title: The rest of the invitation does not change
  note: "VisitCalendarTest pins every line of the request and the cancellation; the mailet and MailServiceTest tests pin the unchanged e-mails and MIME part."
```
