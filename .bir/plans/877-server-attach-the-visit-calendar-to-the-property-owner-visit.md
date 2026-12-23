# Attach the visit calendar to the Owner's visit e-mails — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #877 · **Epic:** none · **Blocked by:** none
**Base:** 078754f1cdcfe3a53e1068df4b10faab43b9a3df
**Builds on:** none

**Goal:** The Owner's confirmation and cancellation e-mails for a scheduled Visit carry the same visit calendar file
as the other recipients, `METHOD:PUBLISH` on the confirmation and `METHOD:CANCEL` on the cancellation, with no
`LOCATION` line because the Owner's privacy allow-list excludes the place and landmark.

**Architecture:** Reuse #861's `VisitCalendar` service, unchanged. `VisitOwnerMailet` injects it as its last Spring
dependency and passes a `calendar` lambda to its private `send`, mirroring `CoBrokerageVisitMailet`: `sendConfirmed`
calls `visitCalendar.publish(visit, listing, tenant, includeLocation = false)`, `sendCancelled` calls
`visitCalendar.cancel(visit, listing, tenant, includeLocation = false)`, and the e-mail carries
`attachments = listOfNotNull(calendar(tenant))`. Recipient, sender, subject, body, template context and routing stay
untouched.

**Tech Stack:** Kotlin, Spring Boot 4, Jakarta Mail / JavaMail (MIME attachment), JUnit 5 + `kotlin.test`,
mockito-kotlin, Maven (ktlint + JaCoCo).

**Spec:** [story #877](https://github.com/wutsi/ndopify-mono/issues/877) — its enriched body (AC1–AC3, dependencies,
risks, assumptions, out of scope) is the design artifact — and [the approved visit calendar design](../specs/2026-12-22-visit-calendar-design.md).
`UI: no` (server-only e-mail attachment; no page, prototype, endpoint, DTO or schema change; no PRD).
Glossary terms used: **Visit** (*Visite*), **On-site visit** (*Visite sur place*), **Video visit** (*Visite vidéo*),
**Listing** (*Annonce*), **Property** (*Bien*), **Owner** (*Propriétaire*), **Customer** (*Client*), **Agent**
(*Agent*), **Co-brokerage** (*Co-courtage*), **Listing mandate** (*Mandat de mise en vente / en location*).

## File Structure

`<main>` is `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify`, `<test>` is
`modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify`.

| Path | Change |
| --- | --- |
| `<main>/visit/server/mail/VisitOwnerMailet.kt` | inject `VisitCalendar`; `sendConfirmed` / `sendCancelled` pass `calendar` lambdas with `includeLocation = false`; private `send` adds `attachments = listOfNotNull(calendar(tenant))`; KDoc notes the calendar and hidden Location |
| `<test>/visit/server/mail/VisitOwnerMailetTest.kt` | constructor and `VisitCalendar` mock; AC1, AC2, AC3 tests |

**Untouched:** `visit/server/mail/VisitCalendar.kt` and its test, `visit/server/service/VisitNotificationService.kt`
and its test, `visit/server/mail/VisitOwnerTemplateTest.kt`, the other visit mailets and their tests,
`platform/mail/Email.kt`, `EmailAttachment.kt`, `MailService.kt`, every e-mail template under
`resources/mail/`, every Flyway migration, `modules/ndopify-server/AGENTS.md`, `GLOSSARY.md`, and every other
module (`ndopify-dto`, `ndopify-web-core`, the three web apps, `ndopify-cli`, `ndopify-demo`).

## Global Constraints

- **Scope and compatibility** (YAGNI-1, YAGNI-2, KISS-1, API-3, BIND-1): `ndopify-server` only; change
  `VisitOwnerMailet.kt` and its test only. No DTO, endpoint, route, job, event payload, migration, template or UI
  change; `VisitCalendar` and `MailService` keep their behaviour and signatures; no new dependency.
- **One calendar writer** (SOC-1, DRY-1, KISS-5): only `VisitCalendar` formats the iCalendar text, the UID
  `visite-<tenantId>-<visitId>@ndopify.com`, the sequence/status rule, the French summary/description and the
  attachment name/type. The Owner mailet only calls `publish` / `cancel` with `includeLocation = false` and adds the
  returned attachment to its `Email`, using the `calendar` lambda pattern of `CoBrokerageVisitMailet`.
- **Privacy, anti-sautage and observability** (SEC-2, SEC-4, PRIV-2, PRIV-13, OPS-14): both Owner calls pass
  `includeLocation = false` — the Owner's privacy allow-list excludes the place and landmark, so no `LOCATION` line
  even for an On-site Visit with a place. The e-mail's recipient, sender, subject, body and template context stay
  unchanged; the calendar is its only attachment. No log line, metric or event payload is added.
- **Tenancy and domain boundaries** (TEN-2, TEN-3, SOC-2): `VisitOwnerMailet` keeps its existing
  `tenantService.findById(visit.tenantId!!)` lookup inside the mailet's `TenantContext`; `visit` imports `listing`,
  `refdata` and `platform` exactly as the visit mailets already do (`DomainDependencyTest` stays green).
- **Tests and docs** (TDD-1, TDD-2, TDD-3, TDD-7, TDD-8, DOC-2, DOC-3, DOC-4): write the failing test first;
  assert through the captured `Email` and the `VisitCalendar` mock; every `AC<n>` has a test named `AC<n> - …` (no
  `:` in backtick names); French e-mail copy, English code, comments and docs; KDocs state why and the privacy line;
  no `AGENTS.md` or `GLOSSARY.md` edit.
- **Verification:** while editing
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitOwnerMailetTest' -Dsurefire.failIfNoSpecifiedTests=false`;
  final `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo gate; endpoint tests need the local
  MySQL and SMTP of `modules/ndopify-server/AGENTS.md`).

## Review Focus

1. **Location leaked into the Owner's event.** Both `sendConfirmed` and `sendCancelled` must pass
   `includeLocation = false`; a call with the default `true` writes the Listing's neighbourhood, city and landmark
   into a copy whose privacy allow-list excludes them. The AC1 test's Listing carries a neighbourhood, city and
   landmark, and stubs only the `false` call, so a default call leaves the attachment off and fails.
2. **Wrong calendar method.** The confirmation must call `publish` (`METHOD:PUBLISH`, `SEQUENCE:0`,
   `STATUS:CONFIRMED`) and the cancellation must call `cancel` (`METHOD:CANCEL`, `SEQUENCE:1`, `STATUS:CANCELLED`);
   the mailet must not build or alter calendar text itself, so the UID and times stay identical to the other
   recipients' copies.
3. **A changed Owner e-mail.** Recipient, sender (`AgentMailContext.from(agent)`), subject through
   `MandateMailLabels.mandateSubject`, body/template context and the privacy allow-list stay byte-for-byte unchanged;
   the calendar is the only attachment; the co-brokerage and video variants keep their existing context.
4. **Wiring drift.** `visitCalendar` is added as the last constructor parameter (Spring wires the `@Service` bean);
   `VisitOwnerMailetTest` passes it as the sixth argument; `VisitOwnerTemplateTest` and `VisitNotificationServiceTest`
   stay untouched and green.
5. **Routing or scope drift.** The "Owner is e-mailed only while the Listing mandate is live" rule and the event
   routing stay in `VisitNotificationService`; no reminder or reschedule method is added to the mailet; no other
   mailet, template, DTO, endpoint, job, migration, web app or Telegram message changes; the other visit mailets keep
   #861's attachments.

---

### Task 1: Wire `VisitCalendar` into `VisitOwnerMailet` (AC1, AC2, AC3)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerMailet.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerMailetTest.kt`

**Interfaces:**
- Consumes `VisitCalendar` in `com.wutsi.ndopify.visit.server.mail` (shipped by #861):
  `publish(visit: VisitEntity, listing: ListingEntity, tenant: TenantEntity, includeLocation: Boolean = true): EmailAttachment?`
  and `cancel(...)` with the same signature.
- Changes `VisitOwnerMailet`'s constructor to
  `VisitOwnerMailet(tenantService, mailService, mailBodyResolver, listingImageService, imageService, visitCalendar: VisitCalendar)`.
  Callers: Spring bean wiring (in-process `@Service`) and `VisitOwnerMailetTest`. The seam is crossed with a
  Mockito mock of `VisitCalendar` in the unit test, which stubs the returned `EmailAttachment` and verifies the call
  arguments; `VisitCalendar`'s own behaviour is pinned by `VisitCalendarTest` (#861).
- Weighed against reimplementing the calendar text in `VisitOwnerMailet` (rejected: duplicates the RFC 5545 writer,
  the UID/sequence rule and the privacy line — DRY-1, SOC-1) and against a pure `object` helper (it would need the
  clock, the Location service and the sender address passed in). Reusing the injected service follows the four
  mailets #861 wired.

- [ ] **Step 1: Update `VisitOwnerMailetTest` with the failing tests**

In `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerMailetTest.kt`, add the
import:

```kotlin
import com.wutsi.ndopify.platform.mail.EmailAttachment
```

Add the mock and pass it to the mailet (replace the field declaration):

```kotlin
    private val imageService = mockMailImageService()
    private val visitCalendar = mock<VisitCalendar>()
    private val mailet =
        VisitOwnerMailet(tenantService, mailService, mailBodyResolver, listingImageService, imageService, visitCalendar)
```

Add the attachment fixtures after the `visit` fixture:

```kotlin
    private val attachment = EmailAttachment(
        name = "visite-1.ics",
        content = "BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n".toByteArray(),
        contentType = "text/calendar; charset=UTF-8; method=PUBLISH",
    )
    private val cancelAttachment = attachment.copy(
        contentType = "text/calendar; charset=UTF-8; method=CANCEL",
    )
```

Add the four tests after `no WhatsApp - no reply button` (keep every existing test unchanged):

```kotlin
    @Test
    fun `AC1 - the owner confirmation carries the published calendar without location`() {
        val onSiteListing = listing.copy(
            neighborhoodId = 1001L,
            cityId = 2370201L,
            landmark = "Rue 1.234, Bonapriso",
        )
        doReturn(attachment)
            .whenever(visitCalendar).publish(visit, onSiteListing, tenant, includeLocation = false)

        mailet.sendConfirmed(visit, onSiteListing, owner)

        verify(visitCalendar).publish(visit, onSiteListing, tenant, includeLocation = false)
        val email = email("alice@gmail.com")
        assertEquals(listOf(attachment), email.attachments)
    }

    @Test
    fun `AC1 - a co-brokerage video confirmation also hides the location`() {
        val videoVisit = visit.copy(agentId = 20L, type = VisitType.VIDEO)
        doReturn(attachment)
            .whenever(visitCalendar).publish(videoVisit, listing, tenant, includeLocation = false)

        mailet.sendConfirmed(videoVisit, listing, owner)

        verify(visitCalendar).publish(videoVisit, listing, tenant, includeLocation = false)
        assertEquals(listOf(attachment), email("alice@gmail.com").attachments)
    }

    @Test
    fun `AC2 - the owner cancellation carries the cancelled calendar without location`() {
        val cancelled = visit.copy(
            status = VisitStatus.CANCELLED,
            cancelledBy = VisitParty.CUSTOMER,
            cancellationReason = "Empêchement",
        )
        doReturn(cancelAttachment)
            .whenever(visitCalendar).cancel(cancelled, listing, tenant, includeLocation = false)

        mailet.sendCancelled(cancelled, listing, owner)

        verify(visitCalendar).cancel(cancelled, listing, tenant, includeLocation = false)
        val email = email("alice@gmail.com")
        assertEquals(listOf(cancelAttachment), email.attachments)
        assertEquals("La visite de votre bien du 02/12/2026 est annulée · mandat 11", email.subject)
    }

    @Test
    fun `AC3 - the owner e-mail carries the calendar as its only attachment`() {
        doReturn(attachment)
            .whenever(visitCalendar).publish(visit, listing, tenant, includeLocation = false)

        mailet.sendConfirmed(visit, listing, owner)

        val email = email("alice@gmail.com")
        assertEquals("Alice Martin", email.recipient.displayName)
        assertEquals("John Doe", email.sender?.displayName)
        assertEquals("Une visite de votre bien est confirmée le 02/12/2026 · mandat 11", email.subject)
        assertEquals("<html>owner</html>", email.body)
        assertEquals(listOf(attachment), email.attachments)
    }
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitOwnerMailetTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL at test-compile — `VisitOwnerMailet` takes five constructor arguments, not six, and `VisitCalendar` is
not yet injected.

- [ ] **Step 3: Implement `VisitOwnerMailet`**

In `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerMailet.kt`:

Add the imports:

```kotlin
import com.wutsi.ndopify.platform.mail.EmailAttachment
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
```

Add the calendar sentence to the class KDoc, right after the `MailImages` sentence:

```kotlin
 * The confirmation and cancellation carry the Visit's calendar file ([VisitCalendar]) with `includeLocation = false`:
 * the Owner's privacy allow-list excludes the place and landmark.
```

Add the last constructor parameter:

```kotlin
    private val visitCalendar: VisitCalendar,
```

Replace `sendConfirmed` and `sendCancelled` with:

```kotlin
    fun sendConfirmed(visit: VisitEntity, listing: ListingEntity, owner: CustomerEntity) =
        send(
            visit = visit,
            listing = listing,
            owner = owner,
            template = TEMPLATE_CONFIRMED,
            subjectTemplate = SUBJECT_CONFIRMED,
            calendar = { tenant -> visitCalendar.publish(visit, listing, tenant, includeLocation = false) },
        )

    fun sendCancelled(visit: VisitEntity, listing: ListingEntity, owner: CustomerEntity) =
        send(
            visit = visit,
            listing = listing,
            owner = owner,
            template = TEMPLATE_CANCELLED,
            subjectTemplate = SUBJECT_CANCELLED,
            calendar = { tenant -> visitCalendar.cancel(visit, listing, tenant, includeLocation = false) },
        )
```

Add the `calendar` parameter to the private `send`:

```kotlin
    private fun send(
        visit: VisitEntity,
        listing: ListingEntity,
        owner: CustomerEntity,
        template: String,
        subjectTemplate: String,
        calendar: (TenantEntity) -> EmailAttachment?,
    ) {
```

In the `Email(...)` call inside `send`, after `body = ...`, add:

```kotlin
                attachments = listOfNotNull(calendar(tenant)),
```

Change nothing else in the file.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitOwnerMailetTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS — 11 tests (`VisitOwnerMailetTest`).

- [ ] **Step 5: Check the tree and run the module verification**

Run:
```bash
git status --porcelain
mvn -pl modules/ndopify-server -am verify
```
Expected: `git status --porcelain` names only the two files in *File Structure* (no `.bir/`, no `GLOSSARY.md`);
`BUILD SUCCESS` — ktlint clean, all unit/endpoint/job tests green (local MySQL and SMTP as described in
`modules/ndopify-server/AGENTS.md`), JaCoCo coverage gate met.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerMailet.kt modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerMailetTest.kt
git commit -m "feat(server): attach the visit calendar to the owner visit e-mails" -m "Refs #877"
```
(The commit carries the branch attribution trailer; no record, PRD or prototype is committed.)

---

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1 | `VisitOwnerMailetTest`: `AC1 - the owner confirmation carries the published calendar without location`, `AC1 - a co-brokerage video confirmation also hides the location`; `VisitCalendarTest` (#861): `AC1 - publish builds the on-site visit calendar attachment`, `AC3 - a blank Location and includeLocation false omit LOCATION` |
| AC2 | `VisitOwnerMailetTest`: `AC2 - the owner cancellation carries the cancelled calendar without location`; `VisitCalendarTest` (#861): `AC2 - cancel builds the matching cancellation attachment`; `VisitNotificationServiceTest` (#858): the live Listing-mandate rule |
| AC3 | `VisitOwnerMailetTest`: `AC3 - the owner e-mail carries the calendar as its only attachment` plus its existing recipient, sender, subject, body and context tests unchanged; the other mailet tests keep #861's attachments; `DomainDependencyTest` passes; the diff touches only `VisitOwnerMailet.kt` and `VisitOwnerMailetTest.kt` |

## QA

The Owner e-mail's real delivery exists only on TEST; the calendar content, the MIME part and the mailet wiring are
in-process logic the repository's tests pin. The manual script uses the `busy-agent` persona on a Listing whose Owner
mailbox the tester can read (the Owner is a Customer with no login).

```yaml
- ac: AC1
  type: manual
  title: Owner confirmation e-mail carries the visit calendar without location
  as: busy-agent
  start: "partner-central: /home"
  steps:
    - With an agent account whose Listing's Owner mailbox you can read, open a published Listing with an accepted match and no open Visit.
    - Book a future On-site Visit for that match, then read the Owner's confirmation e-mail and open its attachment in a calendar.
  expect:
    - The Owner's confirmation e-mail carries exactly one attachment named `visite-<visit id>.ics` of type `text/calendar` with `method=PUBLISH`, and no other attachment.
    - The calendar shows a one-hour event on the Visit's scheduled date and time, titled `Visite : <Listing title>` with description `Visite sur place du bien <Listing title>.`.
    - The event has no location: neither the Listing's neighbourhood, city or landmark nor the exact address appears.
  note: "Real delivery to the Owner's mailbox exists only on TEST; VisitOwnerMailetTest pins `publish(..., includeLocation = false)` and exactly one attachment on the Owner e-mail, and VisitCalendarTest pins the published event text, UID, times and the omitted LOCATION. The same absence of location holds for a co-brokerage or Video Visit."

- ac: AC2
  type: covered
  title: Owner cancellation e-mail carries the matching cancel calendar without location
  note: "VisitOwnerMailetTest pins `cancel(..., includeLocation = false)` and the cancel attachment as the e-mail's only attachment; VisitCalendarTest pins METHOD:CANCEL, SEQUENCE:1, STATUS:CANCELLED, the shared UID, DTSTART, DTEND, summary and description, and no LOCATION; VisitNotificationServiceTest pins the Owner cancellation for a live Listing mandate. The delivered MIME path is the one AC1's script checks."

- ac: AC3
  type: covered
  title: Owner e-mails and the other Visit e-mails are unchanged apart from the calendar
  note: "VisitOwnerMailetTest's existing recipient, sender, subject, body and context assertions stay green, the AC3 test asserts the calendar is the e-mail's only attachment, the other visit mailet tests keep #861's attachments, DomainDependencyTest passes, and the diff touches only VisitOwnerMailet and its test: no DTO, endpoint, route, job, migration, web-app page or Telegram change."
```
