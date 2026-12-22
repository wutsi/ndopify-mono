# E-mail the Owner when a Visit is confirmed or cancelled — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #858 · **Epic:** none · **Blocked by:** #856
**Base:** 08c1dd5d11fd7f59e806cf4f68d30b0f9641b388
**Builds on:** #856 ([Remove e-mail threading and give every e-mail its own subject](856-server-remove-e-mail-threading-and-give-every-e-mail-its-own.md))

**Goal:** E-mail the Owner of a Listing when a scheduled Visit on it is confirmed or cancelled, in the Listing agent's
voice, with only the Listing, the Visit's date, time and type and the Listing agent's signature — never the visiting
Customer, the check-in code, note, address, cancellation reason or a co-brokerage counterpart Agent. A reschedule is the
existing cancellation of a confirmed Visit followed by a new Visit, so both events notify the Owner.

**Architecture:** A new `visit` domain mailet `VisitOwnerMailet` builds the two Listing-mandate Customer e-mails
(`owner_confirmed.mjml`, `owner_cancelled.mjml`) in the Listing agent's voice (`AgentMailContext.customer`) and ends
their subjects with #856's `MandateMailLabels.mandateSubject` suffix using the Listing mandate id.
`VisitNotificationService` calls it after every committed confirmation of a scheduled Visit and after every committed
cancellation of a scheduled Visit on a Listing whose mandate is still live. The existing events, recipients, channels,
templates, DTOs, endpoints, jobs and schema are unchanged.

**Tech Stack:** Kotlin, Spring Boot 4, MJML + Mustache (`MailBodyResolver`), TenantFormatter, `kotlin.test` +
mockito-kotlin, `TestRestTemplate` + GreenMail, Maven (ktlint + JaCoCo).

**Spec:** [story #858](https://github.com/wutsi/ndopify-mono/issues/858) — its enriched body (AC1–AC5, assumptions, the
exact subject copy below) is the design artifact. `UI: no` (server-only e-mail; no page, theme, prototype, endpoint,
DTO or schema change; no PRD). Glossary terms used: **Owner** (*Propriétaire*), **Customer** (*Client*), **Agent**
(*Agent*), **Listing** (*Annonce*), **Property** (*Bien*), **Visit** (*Visite*), **On-site visit** (*Visite sur
place*), **Video visit** (*Visite vidéo*), **Co-brokerage** (*Co-courtage*), **Listing mandate** (*Mandat de mise en
vente / en location*), **Search mandate** (*Mandat de recherche*), **Check-in code** (*Code de visite*),
**Mandate** (*Mandat*). This plan builds on #856: it uses its no-threading `Email`/`MailService` and its
`MandateMailLabels.mandateSubject(subject, mandateId)` helper, and never a conversation service.

## Subject and copy

**Mandate suffix (from #856):** `MandateMailLabels.mandateSubject(subject, listingMandateId)` appends
` · mandat <listingMandateId>` as the last part of every subject. Never pass `visit.mandateId` (the Search mandate) —
the Owner's mandate is `listing.mandate.id`.

**Owner e-mail subjects (French, no tenant prefix, in the Listing agent's voice):**

- Confirmation: `Une visite de votre bien est confirmée le {{visit_date}}` + suffix → for a Visit scheduled on
  02/12/2026 on Listing mandate 11: `Une visite de votre bien est confirmée le 02/12/2026 · mandat 11`.
- Cancellation: `La visite de votre bien du {{visit_date}} est annulée` + suffix → for the same Visit:
  `La visite de votre bien du 02/12/2026 est annulée · mandat 11`.

**Placeholders in both templates:**

- `{{visit_date}}` = `TenantFormatter(tenant).date(visit.scheduledAt!!)`, `{{visit_time}}` =
  `TenantFormatter(tenant).time(visit.scheduledAt)` — always tenant-formatted, never a hard-coded pattern.
- `{{listing_title}}` = `listing.title?.ifBlank { null } ?: "Bien n° ${listing.id}"` (the existing fallback).
- `{{type_label}}` = `CoBrokerageVisitLabels.typeLabel(visit.type)` — `Sur place` or `Visite vidéo` (reused, DRY-1).
- `co_brokerage` = `visit.agentId != listing.agent.id`; `on_site` = `visit.type == VisitType.ON_SITE`.
- The sender, signature, photo, WhatsApp and reply URL use `AgentMailContext.from(listing.agent)` and
  `AgentMailContext.customer(listing.agent, formatter)` — the **Listing agent** (B), never the visiting Customer and
  never the organizing Search agent (A). No Reply-To; the reply button is
  `AgentMailContext.replyUrl(listing.agent, "de la visite de votre bien $title le $date à $time")`.
- The Listing photo goes through `MailImages.imageUrl(..., imageService, MailImages.COVER)`, never the original URL,
  and is **not linked** (the Owner has no Visit page). `visit_url` is never in the context.

**Owner confirmation copy (`owner_confirmed.mjml`), in the Listing agent's voice:**

- Own-inventory (`co_brokerage` false): `J'ai organisé une visite de votre bien <listing> le <date> à <time> (<type>).`
  Then on-site: `Je me présenterai sur place.` / video: `Je me déplacerai sur place pour la visite vidéo.`
- Co-brokerage (`co_brokerage` true): `Une visite de votre bien <listing> est confirmée le <date> à <time> (<type>).`
  Then on-site: `Un agent se présentera sur place.` / video: `Un agent se déplacera sur place pour la visite vidéo.`
  It never names nor profiles Agent A — AGENTS.md anti-sautage forbids a Customer learning the counterpart Agent's
  identity; the story's "at most" allows omitting it.
- Sign-off `Cordialement,` with `{{> mail/fragments/whatsapp-reply.mjml}}` and
  `{{> mail/fragments/agent-footer.mjml}}` (the agent-voice `agent_customer_email` layout, no logo).

**Owner cancellation copy (`owner_cancelled.mjml`), neutral for every actor:**

- `La visite de votre bien <listing> prévue le <date> à <time> (<type>) a été annulée.`
- No actor (`cancelledBy`), no cancellation reason, no `cancelled_by_label`, no visit link, no button. Same
  `Cordialement,`, `whatsapp-reply.mjml` and `agent-footer.mjml`.

**Privacy allow-list (AC4):** the context contains only `tenant_logo_url`, `tenant_name`, `recipient_name`,
`listing_title`, `image_url`, `visit_date`, `visit_time`, `type_label`, `on_site`, `co_brokerage`,
`agent_whatsapp_reply_url` and the `AgentMailContext.customer` keys. It never contains the visiting Customer's name,
e-mail, WhatsApp, check-in `code`, `note`, `place`/`landmark`/address, `interest`, `feedbackReasonCode`,
`feedbackComment`, `report`, `cancellationReason`, `cancelledBy`, `visit_url`, nor the Search agent's name, profile or
WhatsApp.

## File Structure

**Main sources (`modules/ndopify-server/src/main/`):**

- `resources/mail/visit/owner_confirmed.mjml` — **create**; the Owner's confirmation template.
- `resources/mail/visit/owner_cancelled.mjml` — **create**; the Owner's cancellation template.
- `kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerMailet.kt` — **create**; builds both Owner e-mails from the
  Listing, the Visit and the Owner, with the allow-list context and the #856 subject suffix.
- `kotlin/com/wutsi/ndopify/visit/server/service/VisitNotificationService.kt` — **modify**; inject `VisitOwnerMailet`,
  call it from `sendConfirmedEmails` and `sendCancelledNotification`, share the live-Listing-mandate guard.

**Tests (`modules/ndopify-server/src/test/`):**

- `kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerMailetTest.kt` — **create**; AC1, AC2, AC4 mailet tests.
- `kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerTemplateTest.kt` — **create**; renders both MJML templates and
  pins the own/co-brokerage/on-site/video copy and the privacy absence.
- `kotlin/com/wutsi/ndopify/visit/server/service/VisitNotificationServiceTest.kt` — **modify**; new constructor
  fixture, owner notifications for confirmation/cancellation/reschedule, no owner mail for other events or an ended
  Listing mandate.
- `kotlin/com/wutsi/ndopify/visit/server/endpoint/ScheduleVisitEndpointTest.kt` — **modify**; confirmation counts and
  Owner message assertions.
- `kotlin/com/wutsi/ndopify/visit/server/endpoint/CreateMatchVisitEndpointTest.kt` — **modify**; confirmation counts
  and Owner message assertions.
- `kotlin/com/wutsi/ndopify/visit/server/endpoint/CancelVisitEndpointTest.kt` — **modify**; cancellation counts, Owner
  message assertions and recipient selection.
- `kotlin/com/wutsi/ndopify/mandate/server/endpoint/CancelMandateVisitsEndpointTest.kt` — **modify**; search-mandate
  ending adds the Owner cancellation; Listing-mandate ending adds no Owner e-mail.
- `kotlin/com/wutsi/ndopify/visit/server/job/CancelEndedMandateVisitsJobTest.kt` — **modify**; asserts no Owner
  cancellation when the Listing mandate ended.
- `kotlin/com/wutsi/ndopify/platform/telegram/TelegramVisitCancelledEndpointTest.kt` — **modify**; the Owner e-mail
  adds a delivered message beside the Telegram path; selects the customer message by recipient.
- `kotlin/com/wutsi/ndopify/platform/telegram/TelegramCoBrokerageVisitEndpointTest.kt` — **modify**; the Owner e-mail
  adds a third delivered message.
- **Unchanged:** `ndopify-dto`, `ndopify-web-core`, `ndopify-partner-central`, `ndopify-web`, `ndopify-esignature`,
  `ndopify-cli`, `ndopify-demo`; `VisitConfirmedMailet`, `VisitCancelledMailet`, `CoBrokerageVisitMailet`,
  `VisitReminderMailet`, `VisitNoShowMailet`, `VisitCompletedMailet`, `VisitExpiredMailet`, `VisitFeedbackMailet`,
  `VisitRequestedMailet` and their templates; `VisitEventListener`; every existing Flyway migration;
  `modules/ndopify-server/AGENTS.md`; `GLOSSARY.md`.

## Global Constraints

- **Scope and contracts** (YAGNI-1, YAGNI-2, API-3, DATA-2, DATA-3): `ndopify-server` only; no DTO, endpoint, route,
  error code, job, event payload or UI change. No migration is added or edited. Only confirmation and cancellation
  notify the Owner; no reschedule endpoint, job or notification type is added.
- **One concern and the visit domain** (SOC-1, SOC-2, SOC-4): the new mailet sends the Owner's confirmation and
  cancellation e-mails; `VisitNotificationService` keeps choosing who is notified on each committed event. The new
  class stays in `visit/server/mail`; no other domain changes. `visit` importing `mandate.server.mail.MandateMailLabels`
  follows the existing one-way dependency (visit → mandate), so `DomainDependencyTest` stays green.
- **No duplicated knowledge** (DRY-1, KISS-1, KISS-5): the mandate suffix comes from #856's
  `MandateMailLabels.mandateSubject`; the type label from `CoBrokerageVisitLabels.typeLabel`; sender, signature,
  WhatsApp and reply URL from `AgentMailContext`; dates from `TenantFormatter`; photos from `MailImages`; the subject
  and copy live only in `VisitOwnerMailet` and its two templates. Follow the existing visit mailet and template pattern
  (`TenantService`, `MailService`, `MailBodyResolver`, `ListingImageService`, `ImageService`).
- **Privacy, anti-sautage and observability** (SEC-2, SEC-4, PRIV-2, PRIV-13, OPS-8, OPS-14): the template context is
  the allow-list above and never the visiting Customer's data or the organizing Search agent's identity in
  co-brokerage; the e-mail body is rendered through `MailBodyResolver` (HTML-escaped Mustache), the subject carries no
  personal data beyond the Visit date and Listing mandate id, and no personal data enters a log. No new personal field
  is stored; the `VisitConfirmedEvent` / `VisitCancelledEvent` payloads stay ids plus `tenantId`.
- **Tenancy** (TEN-2, TEN-3): the existing `@Async @TransactionalEventListener(AFTER_COMMIT)` listener sets
  `TenantContext` before `VisitNotificationService` reads the Visit, Listing, Listing agent and Owner; every lookup
  stays in that context through the existing tenant-scoped services, with no manual tenant predicate. The Owner is read
  as `customerService.findById(listing.mandate.customerId)` inside the same service transaction.
- **Tests and docs** (TDD-1, TDD-2, TDD-3, TDD-7, TDD-8, DOC-2, DOC-3, DOC-4, DOC-7): each new behaviour has a failing
  test first; tests assert observable e-mail recipient, sender, subject, template context and rendered copy, using
  `kotlin.test`, mockito-kotlin and the GreenMail/MJML fixtures; every AC has a test named `AC<n> - …` (no `:` in
  backtick names). KDocs explain why and the privacy allow-list; French copy, English code and docs; no `AGENTS.md`
  line changes (the behaviour lives in the plan and tests).
- **Verification:** while editing
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='<TestClass>' -Dsurefire.failIfNoSpecifiedTests=false`; final
  `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo gate; endpoint tests need the local MySQL and
  SMTP of `modules/ndopify-server/AGENTS.md`). Run `bash .github/scripts/check-agent-docs.sh` only if an agent doc is
  touched (none is).

## Review Focus

1. **Wrong recipient or wrong mandate suffix.** The Owner is `listing.mandate.customerId`; the sender is
   `listing.agent` (B). A test that uses the visiting `visit.customerId` (10), the Search mandate (`visit.mandateId =
   1`) or the Search agent (`visit.agentId = 20` in co-brokerage) as the Owner's target or suffix fails
   `VisitOwnerMailetTest` and `VisitNotificationServiceTest`; the Listing mandate id (11) is in every Owner subject.
2. **A privacy or anti-sautage leak.** The rendered template and context contain no visiting Customer name, e-mail,
   WhatsApp, check-in code, note, exact address/landmark, interest, feedback, report, cancellation reason or actor, no
   co-brokerage Search agent name/profile, and no `visit_url`; `VisitOwnerMailetTest` and `VisitOwnerTemplateTest`
   assert each absence, including the co-brokerage copy omitting Agent A (AGENTS.md anti-sautage).
3. **The Owner is notified on the wrong event or misses an event.** Confirmation only when `status == CONFIRMED` and
   `scheduledAt != null`; cancellation only when `status == CANCELLED`, `cancelledBy != null`, `scheduledAt != null`
   and `listing.mandate.status !in VisitStatuses.ENDED_MANDATE_STATUSES`; a SYSTEM cancellation from the Search
   mandate ending notifies the Owner, while the Listing mandate ending does not. No Owner mail for requested,
   reminder, no-show, completion, feedback or expiry. The existing guards and the other recipients' behaviour stay
   unchanged.
4. **Copy, subject or template drift.** Both subjects are exactly the two strings from *Subject and copy* with
   the tenant-formatted date and ` · mandat <listingMandateId>`; own-inventory and co-brokerage copy branch on
   `co_brokerage`; on-site and video copy branch on `on_site`/`type_label`; no hard-coded date pattern or currency;
   both templates render through `MailBodyResolver` with the agent-voice footer and WhatsApp reply, no button/visit
   link and an unlinked photo; `VisitOwnerTemplateTest` renders every state in MJML.
5. **Existing tests and wiring.** Every GreenMail count affected by the added Owner message is updated in the named
   endpoint/job tests, selecting messages by recipient instead of `.single()`; the co-brokerage Telegram and agent
   e-mail paths keep their existing assertions; no leftover `.single()` fails on the extra Owner message. Unused
   imports/KDoc references (`ktlint` does not fail on them) are grepped; `VisitNotificationServiceTest` mocks
   `VisitOwnerMailet` and loads no conversation service.

---

### Task 1: The Owner mailet and its MJML templates (AC1, AC2, AC4)

**Files:**
- Create: `modules/ndopify-server/src/main/resources/mail/visit/owner_confirmed.mjml`
- Create: `modules/ndopify-server/src/main/resources/mail/visit/owner_cancelled.mjml`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerMailet.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerMailetTest.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerTemplateTest.kt`

**Interfaces:**
- Produces `VisitOwnerMailet` in `com.wutsi.ndopify.visit.server.mail`:
  - constructor `(tenantService: TenantService, mailService: MailService, mailBodyResolver: MailBodyResolver,
    listingImageService: ListingImageService, imageService: ImageService)`;
  - `fun sendConfirmed(visit: VisitEntity, listing: ListingEntity, owner: CustomerEntity)`;
  - `fun sendCancelled(visit: VisitEntity, listing: ListingEntity, owner: CustomerEntity)`;
  - constants `TEMPLATE_CONFIRMED`, `TEMPLATE_CANCELLED`, `SUBJECT_CONFIRMED`, `SUBJECT_CANCELLED`.
- Consumes: `MandateMailLabels.mandateSubject(subject: String, mandateId: Long): String` (#856 Task 1),
  `CoBrokerageVisitLabels.typeLabel`, `AgentMailContext.from/customer/replyUrl`, `TenantFormatter`, `MailImages`,
  `Email(sender, recipient, subject, body)` (no threading fields, #856), `MailService.send(Email): Unit`.
- The mailet assumes `visit.scheduledAt != null` (the confirmation/cancellation service guards it); the Owner is passed
  in by `VisitNotificationService`.

- [ ] **Step 1: Create the two templates**

Create `modules/ndopify-server/src/main/resources/mail/visit/owner_confirmed.mjml`:

```xml
<mjml>
    <mj-head>
        {{> mail/fragments/styles.mjml}}
        <mj-preview>{{visit_date}} à {{visit_time}} · {{listing_title}}</mj-preview>
    </mj-head>
    <mj-body css-class="body">
        <mj-wrapper background-color="#ffffff" border-radius="30px" padding="20px">
            <mj-section padding="0">
                <mj-column>
                    <!-- Divider with class for CSS injection: the card's only brand mark -->
                    <mj-divider css-class="divider"/>

                    <!-- The listing's photo, if any, never linked: the Owner has no visit page -->
                    {{#image_url}}
                    <mj-image src="{{image_url}}" alt="{{listing_title}}" border-radius="8px" padding="10px 0"/>
                    {{/image_url}}

                    <!-- Body Text -->
                    <mj-text>
                        Bonjour <strong>{{recipient_name}}</strong>,
                    </mj-text>
                    {{#co_brokerage}}
                    <mj-text>
                        Une visite de votre bien <strong>{{listing_title}}</strong> est confirmée le
                        <strong>{{visit_date}} à {{visit_time}}</strong> ({{type_label}}).
                    </mj-text>
                    {{/co_brokerage}}
                    {{^co_brokerage}}
                    <mj-text>
                        J'ai organisé une visite de votre bien <strong>{{listing_title}}</strong> le
                        <strong>{{visit_date}} à {{visit_time}}</strong> ({{type_label}}).
                    </mj-text>
                    {{/co_brokerage}}
                    {{#on_site}}
                    <mj-text>
                        {{#co_brokerage}}Un agent se présentera sur place.{{/co_brokerage}}
                        {{^co_brokerage}}Je me présenterai sur place.{{/co_brokerage}}
                    </mj-text>
                    {{/on_site}}
                    {{^on_site}}
                    <mj-text>
                        {{#co_brokerage}}Un agent se déplacera sur place pour la visite vidéo.{{/co_brokerage}}
                        {{^co_brokerage}}Je me déplacerai sur place pour la visite vidéo.{{/co_brokerage}}
                    </mj-text>
                    {{/on_site}}

                    {{> mail/fragments/whatsapp-reply.mjml}}

                    <!-- Sign-off -->
                    <mj-text>
                        Cordialement,
                    </mj-text>
                </mj-column>
            </mj-section>
            {{> mail/fragments/agent-footer.mjml}}
        </mj-wrapper>
    </mj-body>
</mjml>
```

Create `modules/ndopify-server/src/main/resources/mail/visit/owner_cancelled.mjml`:

```xml
<mjml>
    <mj-head>
        {{> mail/fragments/styles.mjml}}
        <mj-preview>{{visit_date}} à {{visit_time}} · {{listing_title}}</mj-preview>
    </mj-head>
    <mj-body css-class="body">
        <mj-wrapper background-color="#ffffff" border-radius="30px" padding="20px">
            <mj-section padding="0">
                <mj-column>
                    <!-- Divider with class for CSS injection: the card's only brand mark -->
                    <mj-divider css-class="divider"/>

                    <!-- The listing's photo, if any, never linked: the Owner has no visit page -->
                    {{#image_url}}
                    <mj-image src="{{image_url}}" alt="{{listing_title}}" border-radius="8px" padding="10px 0"/>
                    {{/image_url}}

                    <!-- Body Text -->
                    <mj-text>
                        Bonjour <strong>{{recipient_name}}</strong>,
                    </mj-text>
                    <mj-text>
                        La visite de votre bien <strong>{{listing_title}}</strong> prévue le
                        <strong>{{visit_date}} à {{visit_time}}</strong> ({{type_label}}) a été annulée.
                    </mj-text>

                    {{> mail/fragments/whatsapp-reply.mjml}}

                    <!-- Sign-off -->
                    <mj-text>
                        Cordialement,
                    </mj-text>
                </mj-column>
            </mj-section>
            {{> mail/fragments/agent-footer.mjml}}
        </mj-wrapper>
    </mj-body>
</mjml>
```

- [ ] **Step 2: Create `VisitOwnerMailet`**

Create `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerMailet.kt`:

```kotlin
package com.wutsi.ndopify.visit.server.mail

import com.wutsi.ndopify.agent.server.mail.AgentMailContext
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.mandate.server.mail.MandateMailLabels
import com.wutsi.ndopify.platform.image.ImageService
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailImages
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.visit.server.domain.VisitEntity
import org.springframework.stereotype.Service

/**
 * Tells the Owner (the Listing mandate's Customer) about a scheduled Visit on their Listing: confirmed or cancelled,
 * own-inventory or co-brokerage. The e-mail is a Listing mandate Customer e-mail in the Listing agent's voice
 * ([AgentMailContext]: no Reply-To, the reply goes to WhatsApp), never the organizing Search agent's in co-brokerage.
 * Its context is an allow-list — the Listing, the Visit's date, time and type, and the Listing agent's signature — and
 * never the visiting Customer's name, e-mail, WhatsApp, check-in code, note, address, interest or feedback, nor a
 * cancellation's actor or reason (AGENTS.md anti-sautage and Privacy in outputs). The photo is resized through
 * [MailImages] (never the original URL) and left unlinked: the Owner has no Visit page.
 */
@Service
class VisitOwnerMailet(
    private val tenantService: TenantService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
    private val listingImageService: ListingImageService,
    private val imageService: ImageService,
) {
    companion object {
        const val TEMPLATE_CONFIRMED = "/mail/visit/owner_confirmed.mjml"
        const val TEMPLATE_CANCELLED = "/mail/visit/owner_cancelled.mjml"
        const val SUBJECT_CONFIRMED = "Une visite de votre bien est confirmée le {{visit_date}}"
        const val SUBJECT_CANCELLED = "La visite de votre bien du {{visit_date}} est annulée"
    }

    fun sendConfirmed(visit: VisitEntity, listing: ListingEntity, owner: CustomerEntity) =
        send(visit, listing, owner, TEMPLATE_CONFIRMED, SUBJECT_CONFIRMED)

    fun sendCancelled(visit: VisitEntity, listing: ListingEntity, owner: CustomerEntity) =
        send(visit, listing, owner, TEMPLATE_CANCELLED, SUBJECT_CANCELLED)

    private fun send(
        visit: VisitEntity,
        listing: ListingEntity,
        owner: CustomerEntity,
        template: String,
        subjectTemplate: String,
    ) {
        val tenant = tenantService.findById(visit.tenantId!!)
        val formatter = TenantFormatter(tenant)
        val agent = listing.agent
        val scheduledAt = visit.scheduledAt!!
        val title = listingTitle(listing)
        val date = formatter.date(scheduledAt)
        val time = formatter.time(scheduledAt)
        val ownerName = owner.party.fullName()
        val subject = MandateMailLabels.mandateSubject(
            subjectTemplate.replace("{{visit_date}}", date),
            listing.mandate.id!!,
        )
        mailService.send(
            Email(
                sender = AgentMailContext.from(agent),
                recipient = Receipient(email = owner.party.email, displayName = ownerName),
                subject = subject,
                body = mailBodyResolver.resolve(
                    path = template,
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to ownerName,
                        "listing_title" to title,
                        "image_url" to MailImages.imageUrl(
                            listingImageService.cover(listing)?.url,
                            imageService,
                            MailImages.COVER,
                        ),
                        "visit_date" to date,
                        "visit_time" to time,
                        "type_label" to CoBrokerageVisitLabels.typeLabel(visit.type),
                        "on_site" to (visit.type == VisitType.ON_SITE),
                        "co_brokerage" to (visit.agentId != agent.id),
                        "agent_whatsapp_reply_url" to AgentMailContext.replyUrl(
                            agent,
                            "de la visite de votre bien $title le $date à $time",
                        ),
                    ) + AgentMailContext.customer(agent, formatter),
                ),
            ),
        )
    }

    private fun listingTitle(listing: ListingEntity): String =
        listing.title?.ifBlank { null } ?: "Bien n° ${listing.id}"
}
```

- [ ] **Step 3: Create `VisitOwnerMailetTest` (AC1, AC2, AC4)**

Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerMailetTest.kt`.
Fixtures: tenant 1 (`Ndopify`, logo, `partnerCentralUrl = https://partner.ndopify.com`,
`publicPortalUrl = https://www.ndopify.com`, `dd/MM/yyyy`, `HH:mm`, `Africa/Douala`); listing agent B (id 30,
John Doe, `john.doe@gmail.com`, whatsapp `+237677889900`, no photo); Search agent A (id 20, Kim Possible,
`kim.possible@gmail.com`, whatsapp `+237699000001`); visiting Customer (id 10, Secret Client,
`secret@example.com`, whatsapp `+237600000001`); Owner (id 11, Alice Martin, `alice@gmail.com`); Listing 101
"Villa Bastos", `agent = B`, `mandate = MandateEntity(id = 11L, tenantId = 1L, customerId = 11L, mandateType =
MandateType.LISTING, listingType = ListingType.RENTAL)`; Visit 1 (`tenantId = 1L`, `mandateId = 1L` the Search
mandate, `listingId = 101L`, `agentId = 30L`, `customerId = 10L`, `status = CONFIRMED`, `type = ON_SITE`,
`scheduledAt = date(2026, 12, 2, 10, 0)`, `code = "1234"`, `note = "Client pressé"`). Stub tenant, cover image, body
resolver `<html>owner</html>`, `mockMailImageService()`.

Add these tests (capture `Email` via `argumentCaptor<Email>()` around `mailService.send(any())` and the template
context via `argumentCaptor<Map<String, Any?>>()` around `mailBodyResolver.resolve(eq(template), any())`, mirroring
`CoBrokerageVisitMailetTest`):

```kotlin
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
        assertFalse(serialized.contains("place"))
        assertFalse(serialized.contains("landmark"))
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
```

- [ ] **Step 4: Create `VisitOwnerTemplateTest` (AC1, AC2, AC4)**

Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerTemplateTest.kt`
mirroring `CoBrokerageVisitTemplateTest` with `MailBodyResolver(MjmlRenderer.create(), DefaultMustacheFactory(
ClasspathResolver()), listOf(MailFilterNull()))`. Context: `tenant_name = Ndopify`, `recipient_name = Alice Martin`,
`listing_title = Villa Bastos`, `image_url = https://cdn.ndopify.com/7.jpg`, `visit_date = 02/12/2026`,
`visit_time = 10:00`, `type_label = Sur place`, `on_site = true`, `co_brokerage = false`, `agent_full_name = John Doe`,
`agent_customer_email = true`, `agent_whatsapp_url = https://wa.me/237677889900`, `agent_whatsapp_reply_url = https://wa.me/237677889900?text=...`.

Add these tests:

```kotlin
    @Test
    fun `AC1 - confirmed own inventory renders the agent voice copy`() {
        val html = resolver.resolve(VisitOwnerMailet.TEMPLATE_CONFIRMED, context)

        assertTrue(html.contains("J'ai organisé une visite de votre bien"))
        assertTrue(html.contains("Je me présenterai sur place"))
        assertTrue(html.contains("Villa Bastos"))
        assertTrue(html.contains("02/12/2026"))
        assertTrue(html.contains("Sur place"))
        assertTrue(html.contains("John Doe"))
        assertNoVisitLink(html)
    }

    @Test
    fun `AC1 - confirmed co-brokerage renders the neutral copy without the organizing agent`() {
        val html = resolver.resolve(
            VisitOwnerMailet.TEMPLATE_CONFIRMED,
            context + mapOf("co_brokerage" to true, "agent_full_name" to "John Doe"),
        )

        assertTrue(html.contains("Une visite de votre bien"))
        assertTrue(html.contains("Un agent se présentera sur place"))
        assertFalse(html.contains("J'ai organisé"))
        assertFalse(html.contains("Je me présenterai"))
        assertFalse(html.contains("Kim Possible"))
        assertNoVisitLink(html)
    }

    @Test
    fun `AC1 - confirmed video says video on site`() {
        val html = resolver.resolve(
            VisitOwnerMailet.TEMPLATE_CONFIRMED,
            context + mapOf("on_site" to false, "type_label" to "Visite vidéo"),
        )

        assertTrue(html.contains("Je me déplacerai sur place pour la visite vidéo"))
        assertTrue(html.contains("Visite vidéo"))
        assertFalse(html.contains("Je me présenterai sur place"))
    }

    @Test
    fun `AC2 - cancelled has no actor, reason or visit link for every copy`() {
        val html = resolver.resolve(VisitOwnerMailet.TEMPLATE_CANCELLED, context)

        assertTrue(html.contains("La visite de votre bien"))
        assertTrue(html.contains("a été annulée"))
        assertTrue(html.contains("Villa Bastos"))
        assertTrue(html.contains("02/12/2026"))
        assertFalse(html.contains("Motif"))
        assertFalse(html.contains("Empêchement"))
        assertFalse(html.contains("annulé par"))
        assertNoVisitLink(html)
    }

    private fun assertNoVisitLink(html: String) {
        val doc = Jsoup.parse(html)
        assertFalse(html.contains("Voir la visite"))
        assertFalse(html.contains("Voir l'annonce"))
        assertFalse(html.contains("#co-visit"))
        assertNull(doc.selectFirst("img")?.closest("a"))
    }
```

- [ ] **Step 5: Run the mailet and template tests**

Run:
```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitOwnerMailetTest,VisitOwnerTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false
```
Expected: `BUILD SUCCESS` — AC1, AC2 and AC4 green (they need no MySQL).

---

### Task 2: Notify the Owner from the confirmation and cancellation events (AC1, AC2, AC3, AC5)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/service/VisitNotificationService.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/service/VisitNotificationServiceTest.kt`

**Interfaces:**
- Consumes: `VisitOwnerMailet.sendConfirmed(visit, listing, owner)` and `sendCancelled(visit, listing, owner)` (Task 1);
  `CustomerService.findById(listing.mandate.customerId)`; `VisitStatuses.ENDED_MANDATE_STATUSES`.
- Produces: `VisitNotificationService` constructor gains `ownerMailet: VisitOwnerMailet` after
  `coBrokerageVisitNotifier` and before `logger`. No other service, listener or job signature changes.

- [ ] **Step 1: Wire `VisitOwnerMailet` into `VisitNotificationService`**

In `VisitNotificationService.kt` add `import com.wutsi.ndopify.visit.server.mail.VisitOwnerMailet` beside the other
mailet imports and add the constructor parameter:

```kotlin
    private val coBrokerageVisitNotifier: CoBrokerageVisitNotifier,
    private val ownerMailet: VisitOwnerMailet,
    private val logger: KVLogger,
```

In `sendConfirmedEmails`, after the co-brokerage branch, add the Owner's copy and update the KDoc:

```kotlin
    /**
     * Notifies the customer, the agent and the Listing's Owner; the listing agent of a co-brokerage visit over
     * Telegram when B's chat is linked, the e-mail otherwise or as the fallback. Called by `VisitEventListener`;
     * nothing when no longer CONFIRMED.
     */
    @Transactional
    fun sendConfirmedEmails(visitId: Long) {
        val visit = dao.findById(visitId).orElse(null) ?: return
        if (visit.status != VisitStatus.CONFIRMED || visit.scheduledAt == null) {
            return
        }
        logger.add("visit_id", visitId)
        val agent = agentService.findById(visit.agentId)
        val listing = listingService.findById(visit.listingId)
        confirmedMailet.send(
            visit = visit,
            customer = customerService.findById(visit.customerId),
            agent = agent,
            listing = listing,
        )
        if (visit.agentId != listing.agent.id) {
            coBrokerageVisitNotifier.sendConfirmed(visit, listing, agent)
        }
        ownerMailet.sendConfirmed(
            visit = visit,
            listing = listing,
            owner = customerService.findById(listing.mandate.customerId),
        )
    }
```

In `sendCancelledNotification`, after the co-brokerage block, e-mail the Owner when the Listing mandate is live; add
the shared guard used by both notifications:

```kotlin
    /**
     * Notifies the side a party left behind, once the visit had a slot: a customer cancellation reaches the agent over
     * Telegram or e-mail, an agent cancellation reaches the customer by e-mail. A `SYSTEM` cancellation (the mandate
     * ended) notifies neither the customer nor the agent, while the Listing agent's co-brokerage e-mail is untouched.
     * The Listing's Owner is e-mailed whenever a scheduled visit is cancelled while the Listing's mandate is still
     * live (including a `SYSTEM` cancellation from the Search mandate ending); ending the Listing's own mandate mails
     * the Owner nothing. Called by `VisitEventListener`; nothing when the visit isn't `CANCELLED`.
     */
    @Transactional
    fun sendCancelledNotification(visitId: Long) {
        val visit = dao.findById(visitId).orElse(null) ?: return
        if (visit.status != VisitStatus.CANCELLED || visit.cancelledBy == null || visit.scheduledAt == null) {
            return
        }
        logger.add("visit_id", visitId)
        val agent = agentService.findById(visit.agentId)
        val listing = listingService.findById(visit.listingId)
        val customer = customerService.findById(visit.customerId)
        when (visit.cancelledBy) {
            VisitParty.CUSTOMER -> cancelledNotifier.send(visit, customer, agent, listing)
            VisitParty.AGENT -> cancelledMailet.sendToCustomer(visit, customer, agent, listing)
            else -> Unit // SYSTEM: the platform's own cancellation is not notified
        }
        if (notifyListingAgentOfCancellation(visit, listing)) {
            coBrokerageVisitNotifier.sendCancelled(visit, listing, agent)
        }
        if (listingMandateLive(listing)) {
            ownerMailet.sendCancelled(
                visit = visit,
                listing = listing,
                owner = customerService.findById(listing.mandate.customerId),
            )
        }
    }

    /**
     * Whether the Listing's mandate is still live: an ended one means there is nothing left to host, and the Owner is
     * party to that ending.
     */
    private fun listingMandateLive(listing: ListingEntity): Boolean =
        listing.mandate.status !in VisitStatuses.ENDED_MANDATE_STATUSES
```

Update `notifyListingAgentOfCancellation` to call `listingMandateLive(listing)` instead of repeating
`listing.mandate.status !in VisitStatuses.ENDED_MANDATE_STATUSES`:

```kotlin
    private fun notifyListingAgentOfCancellation(visit: VisitEntity, listing: ListingEntity): Boolean =
        visit.agentId != listing.agent.id &&
            visit.scheduledAt != null &&
            listingMandateLive(listing)
```

- [ ] **Step 2: Update `VisitNotificationServiceTest` fixtures and add the Owner tests**

In `VisitNotificationServiceTest.kt`:
- Add `import com.wutsi.ndopify.visit.server.mail.VisitOwnerMailet` and `import com.nhaarman.mockitokotlin2.times`
  (and `argumentCaptor` if absent), add `private val ownerMailet = mock<VisitOwnerMailet>()`, and pass it to
  `VisitNotificationService(...)` after `coBrokerageVisitNotifier,` and before `logger,`.
- Add fixture:
```kotlin
    private val ownerCustomer = CustomerEntity(
        id = 11L,
        party = PartyEntity(id = 400L, firstName = "Alice", lastName = "Martin", email = "alice@gmail.com"),
    )
    private val listingMandate = MandateEntity(id = 11L, customerId = 11L)
```
- Change `coBrokerageListing` to `ListingEntity(id = 101L, mandate = listingMandate, agent = owner)` and stub
  `doReturn(ownerCustomer).whenever(customerService).findById(11L)` in `setUp`.
- In `confirmed - an own-inventory visit does not mail the listing agent`, use
  `ListingEntity(id = 101L, mandate = listingMandate, agent = agent20)`.
- In `cancelled after the listing mandate ended - the listing agent is not mailed`, keep
  `MandateEntity(id = 11L, customerId = 11L, status = MandateStatus.CANCELLED)` and add
  `verify(ownerMailet, never()).sendCancelled(any(), any(), any())`.
- In `a visit never scheduled - nobody is notified`, add
  `verify(ownerMailet, never()).sendCancelled(any(), any(), any())`.
- Rename `system cancelled - neither side is notified` to
  `system cancelled - neither party is notified, the Owner is e-mailed` and add
  `verify(ownerMailet).sendCancelled(any(), eq(coBrokerageListing), eq(ownerCustomer))`.

Add these tests:

```kotlin
    @Test
    fun `AC1 - a confirmed visit e-mails the Owner`() {
        doReturn(Optional.of(visit.copy(status = VisitStatus.CONFIRMED, scheduledAt = date(2026, 12, 2, 10, 0))))
            .whenever(dao).findById(1L)

        service.sendConfirmedEmails(1L)

        verify(ownerMailet).sendConfirmed(
            eq(visit.copy(status = VisitStatus.CONFIRMED, scheduledAt = date(2026, 12, 2, 10, 0))),
            eq(coBrokerageListing),
            eq(ownerCustomer),
        )
    }

    @Test
    fun `AC2 - a cancelled scheduled visit e-mails the Owner while the listing mandate is live`() {
        listOf(VisitParty.CUSTOMER, VisitParty.AGENT, VisitParty.SYSTEM).forEach { party ->
            doReturn(
                Optional.of(
                    visit.copy(
                        status = VisitStatus.CANCELLED,
                        cancelledBy = party,
                        scheduledAt = date(2026, 12, 2, 10, 0),
                    ),
                ),
            ).whenever(dao).findById(1L)

            service.sendCancelledNotification(1L)
        }

        verify(ownerMailet, times(3)).sendCancelled(any(), eq(coBrokerageListing), eq(ownerCustomer))
    }

    @Test
    fun `AC3 - a reschedule e-mails the Owner the cancellation and the new confirmation`() {
        val old = visit.copy(
            id = 1L,
            status = VisitStatus.CANCELLED,
            cancelledBy = VisitParty.CUSTOMER,
            scheduledAt = date(2026, 12, 2, 10, 0),
        )
        val new = visit.copy(
            id = 2L,
            status = VisitStatus.CONFIRMED,
            scheduledAt = date(2026, 12, 4, 15, 0),
        )
        doReturn(Optional.of(old)).whenever(dao).findById(1L)
        doReturn(Optional.of(new)).whenever(dao).findById(2L)

        service.sendCancelledNotification(1L)
        service.sendConfirmedEmails(2L)

        verify(ownerMailet).sendCancelled(eq(old), eq(coBrokerageListing), eq(ownerCustomer))
        verify(ownerMailet).sendConfirmed(eq(new), eq(coBrokerageListing), eq(ownerCustomer))
    }

    @Test
    fun `AC5 - requested, reminder, no-show, completion and expiry never e-mail the Owner`() {
        doReturn(Optional.of(visit)).whenever(dao).findById(1L)
        service.sendRequestedNotification(1L)

        val confirmed = visit.copy(status = VisitStatus.CONFIRMED, scheduledAt = date(2026, 12, 2, 10, 0))
        doReturn(Optional.of(confirmed)).whenever(dao).findById(1L)
        service.sendReminderNotifications(1L)

        val noShow = confirmed.copy(status = VisitStatus.NO_SHOW, noShowParty = VisitParty.CUSTOMER)
        doReturn(Optional.of(noShow)).whenever(dao).findById(1L)
        service.sendNoShowEmails(1L)

        doReturn(Optional.of(visit.copy(status = VisitStatus.COMPLETED))).whenever(dao).findById(1L)
        service.sendCompletedEmail(1L)

        doReturn(Optional.of(visit.copy(status = VisitStatus.EXPIRED))).whenever(dao).findById(1L)
        service.sendExpiredEmails(1L)

        verifyNoInteractions(ownerMailet)
    }
```

Ensure the imports include `argumentCaptor`/`times` if not already there; the existing file already imports
`never`, `verify`, `whenever`, `eq`, `any`. Run:

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitNotificationServiceTest' -Dsurefire.failIfNoSpecifiedTests=false
```
Expected: `BUILD SUCCESS`.

---

### Task 3: Update the integration tests that see the extra GreenMail message (AC1, AC2, AC5)

**Files:**
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/endpoint/ScheduleVisitEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/endpoint/CreateMatchVisitEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/endpoint/CancelVisitEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/CancelMandateVisitsEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/job/CancelEndedMandateVisitsJobTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramVisitCancelledEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramCoBrokerageVisitEndpointTest.kt`

All existing subject/copy assertions for the customer, agent and co-brokerage copies stay as #856 leaves them; only
counts and message selection change and the Owner assertions are added. The Owner in `VisitFixtures.sql` is
`Alice Martin <alice@gmail.com>` (customer 11, Listing mandate 11; Listing 102 is mandate 12).

- [ ] **Step 1: Update `ScheduleVisitEndpointTest`**

In `schedule`:
- `assertTrue(smtp.waitForIncomingEmail(5000, 3), "customer, agent and owner emails expected")`
- After the agent assertions add:
```kotlin
        val ownerMessage = messages.single { it.allRecipients.single().toString() == "Alice Martin <alice@gmail.com>" }
        assertTrue(ownerMessage.subject.startsWith("Une visite de votre bien est confirmée le "), ownerMessage.subject)
        assertTrue(ownerMessage.subject.endsWith(" · mandat 11"), ownerMessage.subject)
        val ownerBody = ownerMessage.content.toString()
        assertTrue(ownerBody.contains("Nice apartment"), ownerBody)
        assertTrue(ownerBody.contains("Sur place"), ownerBody)
        assertFalse(ownerBody.contains(visit.code!!), "the owner must not receive the check-in code")
        assertFalse(ownerBody.contains("Ray Sponsible"), "the owner must not learn the visiting customer")
        assertFalse(ownerBody.contains("Voir la visite"))
```
- In `ON_SITE to VIDEO`: `assertTrue(smtp.waitForIncomingEmail(5000, 3), "three emails expected")`.

- [ ] **Step 2: Update `CreateMatchVisitEndpointTest`**

- In `create`: `assertTrue(smtp.waitForIncomingEmail(5000, 3), "customer, agent and owner e-mails")`; add:
```kotlin
        val owner = smtp.receivedMessages.single { it.allRecipients.single().toString() == "Alice Martin <alice@gmail.com>" }
        assertTrue(owner.subject.startsWith("Une visite de votre bien est confirmée le "), owner.subject)
        assertTrue(owner.subject.endsWith(" · mandat 11"), owner.subject)
        val ownerBody = owner.content.toString()
        assertTrue(ownerBody.contains("Nice apartment"), ownerBody)
        assertFalse(ownerBody.contains(visit.code!!), "the owner must not receive the check-in code")
        assertFalse(ownerBody.contains("Ray Sponsible"), "the owner must not learn the visiting customer")
```
- In `an open visit already exists`: first `waitForIncomingEmail(5000, 3)`, and the second refusal asserts
  `assertFalse(smtp.waitForIncomingEmail(1000, 4), "no second e-mail")`.

- [ ] **Step 3: Update `CancelVisitEndpointTest`**

- In `the customer cancels a confirmed visit`: `assertTrue(smtp.waitForIncomingEmail(5000, 2), "agent and owner emails expected")` and add:
```kotlin
        val owner = smtp.receivedMessages.single { it.allRecipients.single().toString() == "Alice Martin <alice@gmail.com>" }
        assertEquals("La visite de votre bien du 01/12/2026 est annulée · mandat 12", owner.subject)
        assertTrue(owner.content.toString().contains("Small apartment"))
        assertFalse(owner.content.toString().contains("Voir la visite"))
```
- In `the agent cancels`: wait for 2; replace `smtp.receivedMessages.single()` with
  `smtp.receivedMessages.single { it.allRecipients.single().toString() == "Ray Sponsible <ray.sponsible@gmail.com>" }`
  for the customer copy (keep the `Le bien est lou` assertion), and add:
```kotlin
        val owner = smtp.receivedMessages.single { it.allRecipients.single().toString() == "Alice Martin <alice@gmail.com>" }
        assertEquals("La visite de votre bien du 01/12/2026 est annulée · mandat 12", owner.subject)
        assertFalse(owner.content.toString().contains("Le bien est lou"), "the cancellation reason stays private")
```
- Leave `the customer cancels a requested visit` at zero e-mails (never scheduled).

- [ ] **Step 4: Update the two Telegram endpoint tests**

In `TelegramVisitCancelledEndpointTest`:
- First test (customer cancels visit 2, agent 20 linked to Telegram): replace
  `assertFalse(smtp.waitForIncomingEmail(1000, 1), ...)` with:
```kotlin
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "the owner cancellation is e-mailed")
        val owner = smtp.receivedMessages.single()
        assertEquals("Alice Martin <alice@gmail.com>", owner.allRecipients.single().toString())
        assertTrue(owner.subject.endsWith(" · mandat 12"), owner.subject)
        assertFalse(smtp.receivedMessages.any { "kim.possible@gmail.com" in it.allRecipients.single().toString() })
```
- `a visit never scheduled is not notified` stays zero e-mails.
- Third test (agent cancels visit 2, agent 20 linked): wait for 2; assert the customer message by recipient
  `"Ray Sponsible <ray.sponsible@gmail.com>"` and an owner message to `"Alice Martin <alice@gmail.com>"` whose subject
  ends ` · mandat 12`; keep `verifyNoInteractions(client)`.

In `TelegramCoBrokerageVisitEndpointTest` (`confirming a co-brokerage visit...`):
- Change `waitForIncomingEmail(5000, 2)` to `waitForIncomingEmail(5000, 3)` ("customer, organizing agent and owner
  are e-mailed"); add:
```kotlin
        val owner = smtp.receivedMessages.single { it.allRecipients.single().toString() == "Alice Martin <alice@gmail.com>" }
        assertTrue(owner.subject.startsWith("Une visite de votre bien est confirmée le "), owner.subject)
        assertTrue(owner.subject.endsWith(" · mandat 11"), owner.subject)
        assertFalse(owner.content.toString().contains("Ray Sponsible"))
        assertFalse(owner.content.toString().contains("secret@example.com"))
```
- Keep the existing assertion that `kim.possible@gmail.com` receives no e-mail (B is on Telegram) and the Telegram
  button/text assertions.

- [ ] **Step 5: Update `CancelMandateVisitsEndpointTest` and `CancelEndedMandateVisitsJobTest`**

In `CancelMandateVisitsEndpointTest` first test (cancelling Search mandate 1):
- Change `waitForIncomingEmail(5000, 1)` to `waitForIncomingEmail(5000, 2)` ("the co-brokerage cancellation to B and
  the owner cancellation").
- Keep the current B message assertion from #856; add:
```kotlin
        val owner = smtp.receivedMessages.single {
            it.allRecipients.single().toString() == "Secret Owner <owner@gmail.com>"
        }
        assertEquals("La visite de votre bien du 02/12/2026 est annulée · mandat 11", owner.subject)
        val ownerBody = owner.content.toString()
        assertFalse(ownerBody.contains("J'ai trouvé un appartement par un ami"))
        assertFalse(ownerBody.contains("Ray Sponsible"))
        assertFalse(ownerBody.contains("1234"))
        assertTrue(
            smtp.receivedMessages.all { message ->
                message.allRecipients.all { it.toString().contains("john.doe@gmail.com") || it.toString().contains("owner@gmail.com") }
            },
        )
```
- In the second test (cancelling Listing mandate 11): keep the no-`john.doe` assertion and add:
```kotlin
        assertFalse(
            smtp.receivedMessages.any { message ->
                message.allRecipients.any { it.toString().contains("owner@gmail.com") }
            },
            "ending the Listing mandate itself mails the Owner no cancellation",
        )
```

In `CancelEndedMandateVisitsJobTest`: after the existing no-`john.doe` assertion add:
```kotlin
        assertFalse(
            smtp.receivedMessages.any { message ->
                message.allRecipients.any { it.toString().contains("owner@gmail.com") }
            },
            "the Listing mandate ended: no owner cancellation",
        )
```

- [ ] **Step 6: Run the affected integration tests**

Run (needs the local MySQL and SMTP of `modules/ndopify-server/AGENTS.md`):
```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ScheduleVisitEndpointTest,CreateMatchVisitEndpointTest,CancelVisitEndpointTest,CancelMandateVisitsEndpointTest,CancelEndedMandateVisitsJobTest,TelegramVisitCancelledEndpointTest,TelegramCoBrokerageVisitEndpointTest,DomainDependencyTest' -Dsurefire.failIfNoSpecifiedTests=false
```
Expected: `BUILD SUCCESS`; `DomainDependencyTest` green (visit → mandate is allowed).

---

### Task 4: Review, full verification and commit (AC5)

**Files:**
- No production file other than Task 1–3's files; run the greps and the full module verification.

- [ ] **Step 1: Check the privacy allow-list and stale references**

Run:
```bash
grep -rn "agent_whatsapp_reply_url\|visit_url\|customerId\|Secret Client\|cancellationReason" modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitOwnerMailet.kt modules/ndopify-server/src/main/resources/mail/visit/owner_*.mjml
grep -rn "MandateConversation\|AgentConversation\|recordRoot" modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit
```
Expected: the first shows only the allowed `agent_whatsapp_reply_url` context (and no `visit_url`, no `customerId`
except the Owner read in the service); the second prints nothing on the post-#856 code. `VisitOwnerMailet.kt` has no
unused imports (`ktlint` does not catch them).

- [ ] **Step 2: Run the full module verification**

```bash
mvn -pl modules/ndopify-server -am verify
```
Expected: `BUILD SUCCESS` — ktlint clean, all unit, endpoint and job tests green (MySQL and SMTP as described in
`modules/ndopify-server/AGENTS.md`), JaCoCo coverage gate met. No migration file changed (`git status --short` names
only the files of Tasks 1–3).

- [ ] **Step 3: Commit**

```bash
git add modules/ndopify-server
git commit -m "feat(server): e-mail the owner when a visit is confirmed or cancelled" -m "Refs #858"
```
(The commit carries the branch attribution trailer; no record, PRD or prototype is committed.)

---

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1 | `VisitOwnerMailetTest`: `AC1 - the owner receives the confirmation from the listing agent with the listing mandate suffix`, `AC1 - a co-brokerage confirmation comes from the listing agent and never names the organizing agent`, `AC1 - a video confirmation says video on site`; `VisitOwnerTemplateTest`: `AC1 - confirmed own inventory renders the agent voice copy`, `AC1 - confirmed co-brokerage renders the neutral copy without the organizing agent`, `AC1 - confirmed video says video on site`; `VisitNotificationServiceTest`: `AC1 - a confirmed visit e-mails the Owner`; `ScheduleVisitEndpointTest`, `CreateMatchVisitEndpointTest`, `TelegramCoBrokerageVisitEndpointTest` Owner assertions |
| AC2 | `VisitOwnerMailetTest`: `AC2 - the owner receives the cancellation with no reason nor actor`; `VisitOwnerTemplateTest`: `AC2 - cancelled has no actor, reason or visit link for every copy`; `VisitNotificationServiceTest`: `AC2 - a cancelled scheduled visit e-mails the Owner while the listing mandate is live`, plus the never-scheduled and ended-Listing-mandate negatives; `CancelVisitEndpointTest`, `CancelMandateVisitsEndpointTest`, `CancelEndedMandateVisitsJobTest`, `TelegramVisitCancelledEndpointTest` |
| AC3 | `VisitNotificationServiceTest`: `AC3 - a reschedule e-mails the Owner the cancellation and the new confirmation` |
| AC4 | `VisitOwnerMailetTest`: `AC4 - the owner context carries no visiting customer nor counterpart agent detail`, plus the absence assertions in the `AC1`/`AC2` tests; `VisitOwnerTemplateTest`: `assertNoVisitLink` and the co-brokerage copy test |
| AC5 | `VisitNotificationServiceTest`: `AC5 - requested, reminder, no-show, completion and expiry never e-mail the Owner`; the unchanged customer/agent/co-brokerage assertions in the updated endpoint and job tests; `DomainDependencyTest`; no migration/DTO/web change |

## QA

The Owner e-mail's real delivery exists only on TEST; the template copy, recipient, privacy allow-list and event
selection are in-process logic the repository's tests pin. The manual scripts use the `busy-agent` persona on a
Listing whose Owner mailbox the tester can read (the Owner is a Customer with no login).

```yaml
- ac: AC1
  type: manual
  title: Owner receives a confirmation e-mail for every scheduled visit on their listing
  as: busy-agent
  start: "partner-central: /home"
  steps:
    - With an agent account whose Listing's Owner mailbox you can read, open a published Listing with an accepted match and no open visit.
    - Book a future Visit for that match (on-site or video), either from the mandate's visits page or by confirming a requested Visit.
    - Read the Owner's confirmation e-mail in that mailbox.
  expect:
    - The Owner receives an e-mail with subject `Une visite de votre bien est confirmée le <dd/MM/yyyy> · mandat <listing mandate id>` using the Listing mandate's number.
    - The e-mail names the Listing, the tenant-formatted Visit date and time, and the Visit type (`Sur place` or `Visite vidéo`).
    - The e-mail is signed with the Listing agent's name and WhatsApp contact and shows the reply button; it contains no button or link to a Visit page.
    - It contains no visiting customer name, e-mail, WhatsApp, check-in code, note or exact address.
  note: "Real delivery exists only on TEST; VisitOwnerMailetTest, VisitOwnerTemplateTest and the endpoint tests pin the composition. For a co-brokerage Visit, use a Listing owned by another agent's mandate and confirm the same absence of Agent A's identity."

- ac: AC2
  type: manual
  title: Owner receives a cancellation e-mail for a scheduled visit while the listing mandate is live
  as: busy-agent
  start: "partner-central: /home"
  steps:
    - With a confirmed Visit on a Listing whose Owner mailbox you can read, open the Visit page and cancel it as its agent (or have the visiting customer cancel it).
    - Read the Owner's cancellation e-mail.
    - Cancel a Visit that was only requested (never scheduled) and read that the Owner mailbox receives nothing new.
  expect:
    - The Owner receives an e-mail with subject `La visite de votre bien du <dd/MM/yyyy> est annulée · mandat <listing mandate id>` using the Listing mandate's number.
    - The e-mail names the Listing, the tenant-formatted Visit date and time, and the Visit type.
    - It names no cancellation actor or reason and no visiting customer detail, and has no Visit-page button or link.
    - Cancelling a never-scheduled Visit sends the Owner no e-mail.
  note: "Real delivery exists only on TEST; VisitOwnerMailetTest, VisitOwnerTemplateTest and VisitNotificationServiceTest pin the copy and the SYSTEM/ended-Listing-mandate rules."

- ac: AC3
  type: covered
  title: A reschedule notifies the Owner of the cancellation and the new confirmation
  note: "The existing cancel-then-book flow emits the same VisitCancelledEvent and VisitConfirmedEvent; VisitNotificationServiceTest's AC3 test calls both and verifies the Owner cancellation of the old slot and confirmation of the new slot. No reschedule endpoint or job is added."

- ac: AC4
  type: covered
  title: Owner e-mails carry no visiting-customer or counterpart-agent data
  note: "VisitOwnerMailetTest and VisitOwnerTemplateTest assert the allow-list context and the absence of the visiting customer's name, e-mail, WhatsApp, check-in code, note, address, interest, feedback, report, cancellation reason and actor, the co-brokerage Search agent's identity, and any visit link or button; the deployed environment cannot change that in-process template context."

- ac: AC5
  type: covered
  title: The Owner is not e-mailed for other events and other recipients' e-mails are unchanged
  note: "VisitNotificationServiceTest asserts no Owner interaction for requested, reminder, no-show, completion and expiry; the updated endpoint/job tests keep the customer, agent and co-brokerage assertions and the Telegram paths; DomainDependencyTest passes and no DTO, endpoint, job or migration changes."
```
