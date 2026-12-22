# Visit calendar attachment — Design

**Date:** 2026-12-22
**Status:** approved (2026-12-22)
**Story:** #861 — plan: https://github.com/wutsi/ndopify-mono/blob/bir/.bir/plans/861-server-attach-a-calendar-event-to-visit-e-mails.md
**Size:** small project (server only: one calendar helper, four mailets, tests)
**Base:** `origin/main` at `fc24d3cd8` (fetched 2026-12-22); the visit mail sources are unchanged since `46133897c`
**In flight (not on `main`):** #856 removes e-mail threading from `Email`/`MailService`; #858 plans an owner e-mail
(`VisitOwnerMailet`). Neither changes `Email.attachments` or how a MIME attachment is written; see *Interaction with
in-flight stories*.

## Intent and why

A recipient of a visit e-mail — the customer, the organizing agent, or the co-brokerage listing agent — has to
remember the appointment. Today the date and time live only in the e-mail body (and for an agent possibly only in a
Telegram message). Adding a calendar file to the e-mails that describe a scheduled visit lets the recipient put the
visit in their phone's or computer's calendar in one tap, so the visit shows up where they already look at their day.

The product owner's brief: *help the recipient remember the visit; include it in all e-mails related to visits, for
customers and agents.*

## Goals

- Attach an iCalendar (`.ics`) file to every e-mail that announces or updates a scheduled visit:
  - customer and organizing agent: confirmation and 24 h reminder (`VisitConfirmedMailet`, `VisitReminderMailet`);
  - co-brokerage listing agent (B): confirmation and reminder (`CoBrokerageVisitMailet`);
  - and, on the cancellation e-mails of the same visits (`VisitCancelledMailet`, `CoBrokerageVisitMailet`), a
    matching cancellation file so a calendar that imported the event removes or flags it instead of reminding the
    recipient of a cancelled visit.
- The event carries what is needed to remember the visit: title, date and time, place for an on-site visit, and its
  type (on-site or video).
- One identity per visit across all of its e-mails: importing the reminder updates the same event rather than adding a
  second one, and the cancellation targets that event.
- Keep the privacy line of the e-mail it travels with: the same place text (neighbourhood, city, landmark), never the
  exact address or directions, never the check-in code, never the visit-page token.

## Non-goals

- Native calendar invitations with Accept / Decline / Maybe buttons, attendee tracking or RSVPs.
- An HTTP endpoint or a button serving `.ics` files (public portal, Partner Central), or provider deep links
  (Google Calendar / Outlook links).
- Rescheduling: a visit still moves by cancelling and re-booking; no UPDATE method, no update e-mail.
- Adding a visit duration, end time, address or location field to the schema, DTO or pages.
- Any change to Telegram messages, the visit page, `ndopify-web`, Partner Central, `ndopify-dto` or the database.
- Calendar attachments on e-mails with no scheduled visit (`REQUESTED`, `EXPIRED`) or sent after the visit
  (`COMPLETED`, `NO_SHOW`, `FEEDBACK`), and on the match "visit nudge" mails.
- Tracking whether a recipient actually added the event.

## Anti-goals

- An exact address, access directions, coordinates, check-in code, visit-page token or URL, or a person's name (the
  customer's, the agent's) inside the calendar event.
- An inline `text/calendar` part that makes mail clients show an invitation card the platform cannot honor.
- Changing `MailService`'s threading or multipart behaviour, or the wording/layout of any e-mail body.
- Attaching the event to an e-mail whose visit has no slot, or a different UID per e-mail.

## Constraints

- `VisitEntity.scheduledAt` is a `Date` (an instant); slots are 30-minute boundaries validated in the tenant's time
  zone (`VisitSlots`). An iCalendar event can therefore be written in UTC with no `VTIMEZONE`.
- A visit has a start but no end: the event length is a chosen default.
- The customer e-mail deliberately omits the exact address (`placeOf` / `landmarkOf` in `VisitConfirmedMailet` and
  `VisitReminderMailet`, duplicated); the visit DTO exposes `address = landmark + accessDirections` only to the
  customer (`VisitMapper`), behind the portal token. The `.ics` follows the e-mail, not the portal.
- The co-brokerage boundary (`AGENTS.md`, anti-sautage): the listing agent's copy never names or carries the visiting
  customer's data, nor anything about the search agent's customer. One content without names satisfies it.
- `Email` already carries `attachments: List<EmailAttachment>` and `MailService` already writes each as a
  `Content-Disposition: attachment` part with the given content type (`EmailAttachment(name, content, contentType)`).
- No calendar library is in the reactor; a minimal RFC 5545 writer is small and testable.
- French event text, like the templates; code, comments and docs in English.
- `ndopify-server` coverage gate: line 0.95, class 0.90.

## Decisions made with the product owner

1. **The purpose is remembering the visit** for whoever receives the e-mail.
2. **All visit e-mails, customers and agents**: the attachment rides the e-mails that carry a scheduled visit (both
   sides, including the co-brokerage listing agent), not just the customer's confirmation.
3. **Approach: an attached `.ics` file (`METHOD:PUBLISH`)** — no inline invitation, no hosted link (see *Approaches
   considered*).
4. **Cancellation e-mails carry a matching `METHOD:CANCEL` file** for the same UID, so a calendar does not keep a
   cancelled appointment.

## Calls made while designing (correctable)

- **No names in the event**: the event is the same for every recipient (title, time, place, type). The counterpart's
  name stays in the e-mail; this keeps the co-brokerage and anti-sautage rules trivially satisfied.
- **Duration: one hour, a constant** (`VisitCalendar.DURATION = Duration.ofHours(1)`), same for on-site and video; no
  new field.
- **No check-in code, no exact address, no visit-page link/token** in the event: a calendar event is forwardable and
  syncs to shared calendars; the code lives in the e-mail and the visit page, and the mail it travels with already
  states "Je vous communiquerai l'adresse exacte et l'itinéraire avant la visite".
- **The reminder re-attaches the same `PUBLISH` file** (same UID, `SEQUENCE:0`): the content is unchanged, so no
  sequence bump; clients that honor UID update/dedupe, the rare client that does not may offer a second copy.
- **Cancel uses `SEQUENCE:1`** and the same UID, the only sequence change.
- **UID is configuration-independent**: `visite-<tenantId>-<visitId>@ndopify.com`. It must not change with the mail
  sender or tenant URL, or a cancellation would miss an event created earlier.
- **Organizer is the authenticated sender address** (`ORGANIZER;CN="<tenant name>":mailto:<from>`), not the agent's
  display identity: the authenticated address is the only one the platform may send from (SPF/DKIM), and no
  `ATTENDEE` is declared, so nothing invites an RSVP. `MailService.from` becomes a public `val` for it.
- **Location only where the mail has it** — on-site visits for the customer and both agents; a video visit has no
  `LOCATION` (its description says WhatsApp video call). The owner copy (#858) passes `includeLocation = false`,
  because #858's privacy allow-list excludes place and landmark.
- **The place text is computed once in `VisitCalendar`** (city/neighbourhood names through `LocationService`, plus
  `près de <landmark>`), not copied a third time; the mailets may reuse it or keep their current private helpers
  untouched (no template change).
- **The event text is French** (`Visite : …`, `Visite vidéo : …`), no tenant-formatted dates: iCalendar times are
  machine-readable UTC, and the calendar displays them in the reader's own zone.

## Approaches considered

### 1. How the recipient gets the event

- **Attached `.ics` with `METHOD:PUBLISH` (chosen).** A `text/calendar` attachment named `visite-<id>.ics`. Gmail
  offers an "add to calendar" action on such an attachment, Apple Mail and Outlook open it as an event. No change to
  `MailService`, no new endpoint, works in every client, no promise of an RSVP. No automatic update: the cancellation
  mail carries the matching `METHOD:CANCEL` file.
- **Inline `text/calendar` part with `METHOD:REQUEST`.** Puts native Accept/Decline controls in the mail, but needs
  `MailService` to build an alternative multipart with `ORGANIZER`/`ATTENDEE`/`SEQUENCE`, and replies would land at
  an address the platform does not read: it would look like tracked answers the agent never sees. Rendering also
  depends on client trust in the sender. Rejected.
- **Hosted `.ics` link or button (public portal endpoint, or Google/Outlook deep links).** Does not touch the mail
  MIME and can always be current, but costs a new public token endpoint or covers only two providers, adds a tap and
  a round-trip, and browsers handle `.ics` links unevenly on mobile. Rejected: the attachment is simpler and covers
  every client.

### 2. What the cancellation e-mail carries

- **A `METHOD:CANCEL` `.ics` for the same UID (chosen).** A calendar that imported the confirmation or reminder
  removes or marks the event; one that did not is unaffected.
- **Nothing.** The recipient reads the cancellation and deletes the event themselves — the calendar still reminds
  them of a cancelled visit until they do. Rejected.

### 3. Where the code lives

- **A `@Service VisitCalendar` in `visit/server/mail/` (chosen)**, injected into the four visit mailets. It owns the
  RFC 5545 text, the UID/sequence rule, the place lookup and the content; each mailet adds
  `attachments = listOfNotNull(visitCalendar.publish(...))` (or `cancel(...)`) to its `Email`. Unit-testable on its
  own, mockable in the mailet tests, and the next visit e-mail (#858) calls the same service.
- **A pure `object` called from the mailets.** Follows `MailImages`, but each mailet would have to inject the clock,
  the location service and the sender address to pass them in. Rejected.
- **Extending `MailService` to know about visits.** Couples the platform layer to a business domain. Rejected.

## Design

### `VisitCalendar` — the event builder

`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCalendar.kt`

```kotlin
@Service
class VisitCalendar(
    private val locationService: LocationService,
    private val mailService: MailService,
    private val clock: Clock,
) {
    fun publish(
        visit: VisitEntity,
        listing: ListingEntity,
        tenant: TenantEntity,
        includeLocation: Boolean = true,
    ): EmailAttachment?

    fun cancel(
        visit: VisitEntity,
        listing: ListingEntity,
        tenant: TenantEntity,
        includeLocation: Boolean = true,
    ): EmailAttachment?
}
```

Both return `null` when `visit.scheduledAt == null` (no event without a slot; the mailets only call it for scheduled
visits, and `listOfNotNull` keeps the call safe). `tenant` supplies the organizer's display name (`tenant.name`).

**Attachment.** `EmailAttachment(name = "visite-${visit.id}.ics", content = bytes, contentType = "text/calendar;
charset=UTF-8; method=PUBLISH")` — `method=CANCEL` for `cancel`. The bytes are UTF-8 RFC 5545 text.

**Published event (`publish`):**

```
BEGIN:VCALENDAR
VERSION:2.0
PRODID:-//Ndopify//Visite//FR
CALSCALE:GREGORIAN
METHOD:PUBLISH
BEGIN:VEVENT
UID:visite-<tenantId>-<visitId>@ndopify.com
DTSTAMP:<clock.instant(), UTC>
DTSTART:<visit.scheduledAt, UTC>
DTEND:<visit.scheduledAt + 1 h, UTC>
SEQUENCE:0
STATUS:CONFIRMED
SUMMARY:Visite : <listing title>
LOCATION:<neighbourhood>, <city> — près de <landmark>      (ON_SITE only, when a place exists)
DESCRIPTION:Visite sur place du bien <listing title>.
ORGANIZER;CN="<tenant name>":mailto:<MailService.from>
END:VEVENT
END:VCALENDAR
```

- **Texts (French).** Summary: `Visite : <title>` for `ON_SITE`, `Visite vidéo : <title>` for `VIDEO`. Description:
  `Visite sur place du bien <title>.` or `Visite vidéo (appel WhatsApp) du bien <title>.` Title fallback:
  `listing.title?.ifBlank { null } ?: "Bien n° ${listing.id}"` (the mailets' existing fallback).
- **Location.** `place` = `"<neighbourhood name>, <city name>"` from `LocationService` (blank parts omitted), plus
  `" — près de <landmark>"` when the listing has a landmark — exactly the strings the customer confirmation e-mail
  shows, never `accessDirections`, coordinates or any street address. Omitted for `VIDEO`, for a blank place, and
  when `includeLocation = false`.
- **Times.** Always UTC with the `Z` suffix (`yyyyMMdd'T'HHmmss'Z'`), seconds precision, computed from the `Date`
  instants: `DTSTART` = `scheduledAt`, `DTEND` = `scheduledAt + 1 h`, `DTSTAMP` = `clock.instant()`. No `VTIMEZONE`.
- **Organizer.** `ORGANIZER;CN="<tenant name>":mailto:<from>`, where `from` is `MailService.from` (make the
  constructor property a public `val`; `MailConfiguration` remains its only source). `CN` is a quoted parameter
  (quotes/backslashes escaped, RFC 6868 `^` doubling if present). No `ATTENDEE`.
- **Content type parameters.** The attachment's `contentType` mirrors the calendar's `METHOD` (`PUBLISH` / `CANCEL`)
  and declares `charset=UTF-8`.

**Cancellation (`cancel`):** the same event with `METHOD:CANCEL`, `SEQUENCE:1`, `STATUS:CANCELLED` — same `UID`,
`DTSTART`, `DTEND`, `SUMMARY`, `LOCATION`, `DESCRIPTION`, `ORGANIZER`, `DTSTAMP` = now. The attachment is named the
same and typed `text/calendar; charset=UTF-8; method=CANCEL`.

**RFC 5545 writing rules (pure helpers, unit-tested):**

- every line ends with CRLF, including the last one;
- lines are folded so no physical line exceeds 75 octets (excluding CRLF); a continuation starts with one space; a
  fold never splits a multi-byte UTF-8 character (accented titles and place names are expected);
- TEXT properties (`SUMMARY`, `LOCATION`, `DESCRIPTION`) escape `\`, `;`, `,` and newlines (`\\`, `\;`, `\,`, `\n`);
- parameter values (`CN`) are quoted, with `"`/`\` escaped;
- nullability: unknown/missing place → no `LOCATION` line; blank title → the fallback title.

### Where the attachment goes

| Mailet / method                                        | Recipient                 | File                  |
|--------------------------------------------------------|---------------------------|-----------------------|
| `VisitConfirmedMailet.send` — customer copy           | customer                  | `publish`             |
| `VisitConfirmedMailet.send` — agent copy              | organizing agent (A)      | `publish`             |
| `VisitReminderMailet.sendCustomer`                     | customer                  | `publish` (same UID)  |
| `VisitReminderMailet.sendAgent`                        | organizing agent (A)      | `publish` (same UID)  |
| `CoBrokerageVisitMailet.sendConfirmed` / `sendReminder`| listing agent (B)         | `publish`             |
| `VisitCancelledMailet.sendToCustomer`                  | customer                  | `cancel`              |
| `VisitCancelledMailet.sendToAgent`                     | organizing agent (A)      | `cancel`              |
| `CoBrokerageVisitMailet.sendCancelled`                 | listing agent (B)         | `cancel`              |

- Each of the four mailets takes `visitCalendar: VisitCalendar` as a constructor dependency (Spring wiring; tests pass
  a mock, verify the call with the visit, the listing, the tenant and default `includeLocation`, and assert the `Email`
  carries the returned attachment).
- `Email(...)` gains `attachments = listOfNotNull(calendar)` — nothing else in the `Email` call changes. The body,
  templates and subject stay untouched.
- **Not attached** (`attachments` unchanged, no event to add or the visit is over): `VisitRequestedMailet`,
  `VisitExpiredMailet`, `VisitCompletedMailet`, `VisitNoShowMailet`, `VisitFeedbackMailet`,
  `MatchVisitReminderMailet`, `MatchVisitAgentNudgeMailet`.
- **No e-mail, no file:** the agent's reminder and cancellation, and the listing agent's confirmation, reminder and
  cancellation, go over Telegram when the agent has a linked chat (e-mail only when unlinked or as the Telegram
  fallback — unchanged routing). Those copies carry no attachment; see *Known limits*.

### Known limits (accepted)

- **Telegram-first agent notifications.** When A or B is reached over Telegram, no e-mail is sent, hence no `.ics`.
  An event the agent imported from an earlier e-mail reminder stays in their calendar when the visit is cancelled
  over Telegram; they delete it themselves. Changing the channel routing is out of scope.
- **Customer cannot cancel from the calendar.** Declining or deleting the event in a calendar app reaches nobody; the
  visit stays booked. The e-mail and the visit page remain the only ways to answer.
- **A calendar that ignores UID.** Reminder and cancellation both rely on the client matching the UID; an old or
  minimal client may show a second copy or keep a cancelled event. No workaround is added.

### Privacy and anti-sautage

The event never contains: the check-in code, the exact address (`accessDirections`), coordinates, the visit-page
URL or its token, the customer's or any agent's name, or the customer's contact details. It contains the listing
title, the visit instant and duration, the type, and — on an on-site visit — the same neighbourhood/city/landmark
text the customer e-mail shows. That is identical for every recipient, so the co-brokerage listing agent's copy
satisfies #858's privacy allow-list, and the owner copy (when wired) drops even the location.

### Interaction with in-flight stories

- **#856 (remove e-mail threading).** It trims `Email` (drops threading fields) and `MailService` (drops
  `fromDomain`, `send`'s return value, thread headers). `Email.attachments`, `EmailAttachment` and the multipart
  attachment branch are untouched; `from` stays. This change only adds an `attachments` value to `Email(...)`, so the
  two merge cleanly. Build on whichever of #856 is on `main` first; no dependency either way.
- **#858 (owner e-mail on confirmation and cancellation).** `VisitOwnerMailet` (`owner_confirmed.mjml`,
  `owner_cancelled.mjml`) is a visit e-mail too. When it lands, its `sendConfirmed` / `sendCancelled` add the same
  `publish` / `cancel` attachment with `includeLocation = false` (its privacy allow-list excludes place, landmark,
  address and the customer's and search agent's identities). If #858 is merged before this change, wire it here;
  otherwise it is a two-line follow-up in `VisitOwnerMailet`.

### Edge cases

- **Visitor has no Telegram / Telegram send fails:** the e-mail fallback carries the `.ics` (the existing fallback
  sends the same mailet).
- **Cancelled while `REQUESTED`:** `scheduledAt` is null; no cancellation e-mail is sent today, and `VisitCalendar`
  returns `null` defensively.
- **System cancellation (mandate ended):** the customer and A are not e-mailed today (no cancel `.ics`); the listing
  agent B gets the co-brokerage cancellation e-mail when the listing mandate is still live, with the cancel `.ics`.
- **Video visit:** no `LOCATION`; summary `Visite vidéo : <title>`; description names the WhatsApp call.
- **Missing refdata / blank title:** the place is omitted and the title falls back to `Bien n° <id>`; the event is
  still attached.
- **Timezone:** the file is UTC; each calendar shows the recipient's local time (a Douala 10:00 slot read in Paris
  shows 11:00, the same instant).
- **No attachment backfill:** visits already scheduled get the `.ics` with their next reminder; cancellations of
  older visits carry the cancel file harmlessly.

## Testing

**Unit — `VisitCalendarTest` (new):**

- `publish`: attachment name, type and `method=PUBLISH`; `VERSION`, `PRODID`, `METHOD`, `UID` =
  `visite-<tenantId>-<visitId>@ndopify.com`, `DTSTAMP` from a fixed clock, UTC `DTSTART`/`DTEND` (+1 h), `SEQUENCE:0`,
  `STATUS:CONFIRMED`, `SUMMARY`, `LOCATION`, `DESCRIPTION`, `ORGANIZER` with the tenant name and the sender address;
  CRLF on every line.
- `VIDEO`: no `LOCATION`, summary and description variants.
- `includeLocation = false`: no `LOCATION`.
- `cancel`: `METHOD:CANCEL`, `SEQUENCE:1`, `STATUS:CANCELLED`, same UID/DTSTART/SUMMARY/LOCATION as `publish`;
  attachment type `method=CANCEL`.
- `scheduledAt == null` → `null`; blank title → `Bien n° <id>`; blank place → no `LOCATION`.
- Escaping (`,`, `;`, `\`, newline in title, place, landmark), UTF-8 accents round-trip, folding of a long
  summary/description at ≤ 75 octets per physical line with the continuation space, and no split inside a multi-byte
  character.

**Mailets — `VisitConfirmedMailetTest`, `VisitReminderMailetTest`, `VisitCancelledMailetTest`,
`CoBrokerageVisitMailetTest`:** each in-scope e-mail carries exactly the one attachment returned by `VisitCalendar`
(customer and agent copies, co-brokerage confirmed/reminder/cancelled, the cancel copies); `includeLocation` default
passed; the out-of-scope mailets' existing tests assert no attachments.

**MIME — `MailServiceTest` (extend the existing `send with attachment`):** an `Email` with a `text/calendar;
charset=UTF-8; method=PUBLISH` attachment produces a `text/calendar` part with `Content-Disposition: attachment;
filename="visite-<id>.ics"` whose decoded bytes equal the generated UTF-8 calendar (accents intact), alongside the
HTML body part.

**Integration (optional, one endpoint test):** the GreenMail-delivered customer confirmation of a scheduled visit
carries the `.ics` with the right `DTSTART`; keep the assertions in the mailet tests if the endpoint test's message
selection becomes noisy.

## Rollout

- `ndopify-server` only: no DTO, migration, endpoint, feature flag or web-app change.
- After deploy, new confirmations, reminders and cancellations carry the file. Visits already scheduled get it on
  their next reminder; no backfill e-mail.
- Update the affected KDocs (`VisitCalendar`, the four mailets) and add no `AGENTS.md` line: the existing mailet
  rule holds and the privacy rules are in the KDoc and tests.

## What is left to the builder

- The final French wording of `SUMMARY` and `DESCRIPTION` within the meaning above, and the attachment file name
  (`visite-<id>.ics` proposed).
- The exact internal shape of the RFC 5545 writer (helpers, fold width counting) and whether `MailService` needs any
  adjustment for the UTF-8 content-transfer-encoding of the calendar part — keep `MailService`'s behaviour otherwise
  unchanged.
- Whether the mailets reuse `VisitCalendar`'s place lookup for their template context or keep their private
  `placeOf`/`landmarkOf` helpers.
- Test fixtures and how the mailet tests build the `VisitEntity`/`ListingEntity`/`TenantEntity` mocks.
