# #920 An Offer's e-mail that fails is sent again: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#920](https://github.com/wutsi/ndopify-mono/issues/920) (`UI: yes`)
**Base:** 7bde5695f22d116fa6dbed7ba1d0c4d1f1f9c60f
**Builds on:** none
**Prototype (approved):** [`.bir/stories/920/prototype/index.html`](../stories/920/prototype/index.html) (review index; design note `../stories/920/prototype/README.md`; baseline `docs/prototype/partner-central/v2/` at the repository root)

**Stands on:** #918 and #919 (both merged; their work is on the default branch). This plan plans none of their steps: it uses #918's validated `back` origin on the Offer page (`OfferController.showPage`'s `origin` and `pageQuery`, `offerUrl(offerId, outcome, back)`) and #919's yellow one-step draft panel of `templates/offer/show.html` (it replaced `?send=1`; #919 also added `?as=admin` to the standing prototype `offer/show.html`, its script and its header comment). It touches only the awaiting panel of the Offer page and the with-owner alert of the received Offer page; the resend forms carry `${pageQuery}` and return through `offerUrl` / `back`.

**Goal:** Each of an Offer's two customer e-mails — the buyer's on send and the owner's on transmission — is sent again until it leaves: automatically by a scheduled job while the Offer still waits for that Customer before the deadline (`15m` between attempts by default, `1d` in PROD), and on demand by the side's Agent (*Renvoyer l'e-mail* on the Offer page for the buyer's, on the received Offer page for the owner's, throttled to one attempt per Customer every 15 minutes). The first e-mail that leaves anchors that Customer's deadline to seven days from that moment; the Offer records, per Customer, when the e-mail last left and when it was last attempted, so the job and the Agent never send it twice at once and the job stops once it left. The migration treats the Offers already waiting as already e-mailed.

**Architecture:** `ndopify-server` and `ndopify-partner-central`. Server: four nullable columns on `T_OFFER` hold the per-side delivery record (`OfferEmailRecordService` claims an attempt under the Offer lock before sending and records the first accepted send with the anchored deadline); `OfferEmailService` owns the two mailets, the immediate send after send/transmit (`OfferEventListener`), the retry job (`OfferJobs.emailRetry`, `OfferEmailService.retryFailed`) and the new `POST /v1/offers/{id}/resend-email` (the Agent's resend: the Offer's state names the side, its Agent is checked, the attempt is claimed and `OfferEmailResentEvent` sends the e-mail once committed). Partner Central: `OfferOutcomes`/`ReceivedOfferController` word the resend outcomes, `OfferView.resendable`/`ReceivedOfferView.resendable` gate the server-rendered POST forms of the two waiting panels, `NdOfferClient.resendEmail` calls the endpoint. No new DTO wire field.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain HTML/CSS; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`, jsoup, GreenMail; Maven; Flyway.

**Spec:** the story body of #920 (AC1–AC9, *Settled at grooming*, *Dependencies, risks and assumptions*, *Out of scope*) and the approved prototype `.bir/stories/920/prototype/`.

## File Structure

| File | Change |
| --- | --- |
| `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt` | `OFFER_NOT_AWAITING_ANSWER`, `OFFER_RATE_LIMITED` |
| `modules/ndopify-server/src/main/resources/db/migration/common/V<n>_0__offer-email-delivery.sql` | New migration (next free version — `V49_0` today): the four columns and the backfill of the waiting Offers |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/domain/OfferEntity.kt` | `buyerEmailSentAt`, `buyerEmailAttemptAt`, `ownerEmailSentAt`, `ownerEmailAttemptAt` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/domain/OfferEmailSide.kt` | New: `OfferEmailSide`, `OfferEntity.awaits` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferRepository.kt` | `findIdsAwaitingBuyerEmailRetry`, `findIdsAwaitingOwnerEmailRetry` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferEmailRecordService.kt` | New: `claim`, `recordSent` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferEmailService.kt` | New: `send`, `deliver`, `retryFailed`, `resendEmail` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferAccessService.kt` | `ensureIsOfferAgent` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferEmailResentEvent.kt` | New event |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferEventListener.kt` | `onSent`/`onTransmitted` call `OfferEmailService`; new `onEmailResent` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferSendService.kt` | Drop `sendSentEmail`, `mailet`, `agentService` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferHandoffService.kt` | Drop `notifyTransmitted`, `mailet` |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/job/OfferJobs.kt` | `emailRetry` (`ndopify.offer.email-retry.cron`) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt` | `POST /v1/offers/{id}/resend-email` |
| `modules/ndopify-server/src/main/resources/application.yml`, `application-prod.yml` | `ndopify.offer.resend.min-interval: 15m`, `email-retry.{cron,min-interval}`; PROD `email-retry.min-interval: 1d` |
| `modules/ndopify-server/src/test/kotlin/.../offer/server/domain/OfferEmailSideTest.kt`, `service/OfferEmailRecordServiceTest.kt`, `service/OfferEmailServiceTest.kt`, `service/OfferAccessServiceTest.kt`, `job/OfferJobsTest.kt` | New unit tests / additions |
| `modules/ndopify-server/src/test/kotlin/.../offer/server/endpoint/ResendOfferEmailEndpointTest.kt`, `job/GenerateOfferEmailRetryJobTest.kt` | New integration tests |
| `modules/ndopify-server/src/test/resources/db/test/offer/ResendOfferEmailEndpoint.sql`, `OfferEmailRetryJob.sql` | New fixtures |
| `modules/ndopify-server/src/test/kotlin/.../offer/server/endpoint/SendOfferEndpointTest.kt`, `TransmitOfferEndpointTest.kt` | Deadline anchored on the recorded sent time |
| `modules/ndopify-server/src/test/kotlin/.../offer/server/service/OfferSendServiceTest.kt` | Deleted (its cases live in `OfferEmailServiceTest`) |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClient.kt` | `resendEmail(id)` |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferOutcomes.kt` | `RESENT`, `RATE_LIMITED` and their wording |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt`, `OfferViews.kt` | `resendable` |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt` | `POST /offers/{id}/resend-email` |
| `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html` | The awaiting panel's *Renvoyer l'e-mail* POST form |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferView.kt`, `ReceivedOfferViews.kt` | `resendable` |
| `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferController.kt` | `POST /mandates/{id}/offers-received/{offerId}/resend-email`, the resend outcomes |
| `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html` | The with-owner alert's *Renvoyer l'e-mail* POST form |
| `modules/ndopify-partner-central/src/main/assets/css/offers.css` | The resend form `display: contents` rule |
| `docs/prototype/partner-central/v2/{offer/show.html,offer/received.html,assets/js/partner-central.js,assets/css/offers.css,assets/css/home.css,README.md}` (repository root) | Fold only #920's approved delta into the standing prototype |
| `modules/ndopify-partner-central/src/test/kotlin/.../npc/ui/offer/{OfferOutcomesTest,OfferViewsTest,OfferControllerTest,OfferTemplateTest,ReceivedOfferViewsTest,ReceivedOfferControllerTest,ReceivedOfferTemplateTest}.kt`, `client/ndopify/NdOfferClientTest.kt` | New tests |

Every repository path below is relative to the repository root. Paths inside `modules/ndopify-server/` and `modules/ndopify-partner-central/` shorten `src/main/kotlin/com/wutsi/ndopify/` and `src/test/kotlin/com/wutsi/ndopify/` as noted.

## Global Constraints

- **SOC-1, SOC-2, KISS-1, KISS-5, YAGNI-1.** The delivery record lives once in `OfferEmailRecordService`; the two mailets, the per-side checks and the attempt orchestration live once in `OfferEmailService` (the immediate listener, the retry job and the endpoint all call it). `OfferSendService` and `OfferHandoffService` keep only their transitions. No new abstraction, interface, flag or dependency.
- **DRY-1, DRY-4.** The retry interval, the resend interval and the TTLs come from `ndopify.offer.*` (never a literal in code); the two e-mail templates and mailets are reused unchanged; `awaits` is the one rule for "the offer still waits for that customer"; the resend outcomes are worded once per page (`OfferOutcomes`, `ReceivedOfferController`).
- **TDD-1, TDD-2, TDD-3, TDD-8.** Failing test first; each criterion has a test named after its `AC<n>` at its level (endpoint integration tests for the API, unit tests for the record and orchestration, standalone `MockMvc` + jsoup for the pages); `kotlin.test`, `mockito-kotlin`, `@Sql` fixtures, GreenMail as the modules already do.
- **API-3, API-4, API-6, DATA-1, DATA-2, DATA-3, DATA-7, DATA-9.** One new endpoint and two new error codes (`OFFER_RATE_LIMITED`, `OFFER_NOT_AWAITING_ANSWER`) with one meaning and the documented check order; no DTO wire change; the migration is a new forward-only file, expand-only (nullable columns, a backfill of the existing rows), compatible with the previous release; the retry batch is bounded (`BATCH_SIZE = 100`) and uses the existing `I_OFFER_status_deadline` / `I_OFFER_status_owner_deadline` indexes.
- **AUTH-2, AUTH-3, AUTH-4, AUTH-7, SEC-4, SEC-5, TEN-2, TEN-3, TEN-6.** The server checks the caller on every resend: the side's Agent only (`ensureIsSearchAgent` for the buyer, `ensureIsListingAgent` for the owner; an admin never acts), and for an Offer awaiting no answer `ensureIsOfferAgent`; a failure names `ErrorCode` only; the job sets `TenantContext` per tenant as `OfferJobs` does; tests prove another tenant's offer is left alone and not found.
- **OPS-7, OPS-8, OPS-9, OPS-10, OPS-12, OPS-14, OPS-19, OPS-22.** The job is idempotent (claim under the lock, sent time never overwritten, nothing once it left), at-least-once on a crash mid-send, bounded per tenant, has a cadence (`ndopify.offer.email-retry.cron`), and logs ids and the side only (never the customer's address or the e-mail body); no lock is held across SMTP; the new keys have documented defaults, and PROD overrides the retry interval to `1d`.
- **WEB-1, WEB-2, WEB-3, WEB-5, A11Y-1, A11Y-2, A11Y-3, A11Y-4, A11Y-6, DS-1, DS-2, DS-5.** Both resend actions are server-rendered `POST` forms working without JavaScript; French copy; the shipped `.btn--outline`, `.mandate-panel__actions` and `.alert--*` flashes; the approved prototype is ported, not redesigned; no new component, variant or token.
- **PRIV-2, PRIV-13, PRIV-19.** No new customer field or contact: the logs carry the offer id and the side only; the pages show nothing new but the action and its outcome; fixtures stay synthetic.
- **DOC-2, DOC-3.** Update the KDoc and template comments whose rule changes; no comment restates the code. No `AGENTS.md`, `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md` or module `AGENTS.md` edit.
- **Exact approved copy:** *Renvoyer l'e-mail* (both panels); *Un e-mail a été renvoyé au client.* (success, both pages, no title); *Un e-mail vient d'être envoyé au client. Réessayez dans quelques minutes.* (throttle, warning, no title); *Cette offre a changé entre-temps : vérifiez-la avant de recommencer.* and *Action impossible pour le moment. Réessayez dans quelques instants.* (the changed and error outcomes, as the pages already word them; no title on the received page's resend outcomes); the existing panel titles *Envoyée à votre client*, *Chez votre propriétaire*, *Offre transmise*.
- **Do not change:** the Offer's terms, form, validation, expiry job, `OfferStatuses.isLate` and other actions; the two Offer mailets' templates, subjects and links; the Match link resend; the Offer page's draft/signed/with-agent/with-owner/accepted/ended panels and the received page's other states; `docs/prototype/` outside the approved delta; `modules/ndopify-sandbox`.

## Review Focus

- **One attempt at a time.** `OfferEmailRecordService.claim` locks the Offer (`findByIdForUpdate`) and re-checks `awaits`, `sent == null` and the interval before setting `*_email_attempt_at`; `recordSent` locks again and never overwrites `*_email_sent_at`. A claim left by a crash mid-send stays, so the next retry waits its interval and sends because the sent time is still null. No SMTP call runs inside a transaction.
- **The deadline moves only on the first accepted send, and only while the Offer still waits.** `recordSent` anchors `deadline` / `ownerDeadline` to `at + ttl` only when the recorded sent time was null and `awaits(side, at)` still holds; a later resend keeps the deadline; an Offer already answered is left with its date.
- **The resend's refusals, in order.** 404 `OFFER_NOT_FOUND` → 403 `MANDATE_ACCESS_DENIED` (the other side's Agent, another Agent, an Admin; for an Offer awaiting no answer `ensureIsOfferAgent`: the search Agent, or the listing Agent only on a received Offer) → 409 `OFFER_NOT_AWAITING_ANSWER` (no waiting side; a late Offer the expiry job already closed is this) → 409 `OFFER_EXPIRED` (the stored `AWAITING_BUYER`/`WITH_OWNER` past its side's deadline, the job not run yet) → 409 `OFFER_RATE_LIMITED` (the last attempt to that side younger than `ndopify.offer.resend.min-interval`). Nothing is written on a refusal; the attempt timestamp is claimed in the resend's transaction and the e-mail leaves after commit.
- **The retry job's selection.** Only `AWAITING_BUYER` with `deadline > now` and `buyer_email_sent_at IS NULL`, and `WITH_OWNER` with `owner_deadline > now` and `owner_email_sent_at IS NULL`, with `*_email_attempt_at` null or before `now - min-interval`; then the claim re-checks under the lock. PROD's `1d` is `application-prod.yml` only; `application.yml` keeps `15m`; the cron is `0 */15 * * * ?`.
- **The page gates match the server.** A's `resendable` requires `actor`, `AWAITING_BUYER` and `deadline > now`; B's requires `actor`, `!readOnly` and `WITH_OWNER` (a late Offer arrives from the server as `EXPIRED`). Neither shows the action for an Admin, on a read-only ended mandate, nor in A's *Chez le propriétaire* panel.
- **The outcomes and the origin.** `OfferController` maps `OFFER_RATE_LIMITED` to `rate-limited`, any other 409 to `changed`, 403/404 to the bare page, anything else to `error`; `ReceivedOfferController` maps them to `resend-changed` / `resend-error` with no title, distinct from the transmit's titled `changed` / `error`; both forms carry `${pageQuery}` and the redirects keep the origin through `offerUrl` / `back`.
- **The CSS and the prototype fold.** Only the two new `data-*-resend-form` forms get `display: contents`; no other rule moves. Fold only #920's delta into `docs/prototype/partner-central/v2/` on top of #918/#919's merged changes: keep #918's origin handling (including `received.html`'s own-inventory parties) and its `?v=` bumps, #919's yellow one-step draft panel (`data-offer-draft-actions`, `syncDraftActions`, no `?send=1` or `sending`), its `?as=admin` reader on `offer/show.html` and its header comment, and their README rows; bump each page's script and changed CSS queries to the next free value. Never copy the story prototype's files or its `index.html`/`README.md` over the baseline: the story prototype was copied before #918 and #919.

---

### Task 1: Server — record each side's e-mail and retry what never left (AC5, AC6, AC7, AC8)

**Files:**
- Create `modules/ndopify-server/src/main/resources/db/migration/common/V49_0__offer-email-delivery.sql` (rename to the next free `V<n>_0__offer-email-delivery.sql` at implementation time; the Flyway sequence is `conflicts.ordered`)
- Modify `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/domain/OfferEntity.kt`
- Create `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/domain/OfferEmailSide.kt`
- Modify `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferRepository.kt`
- Create `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferEmailRecordService.kt`
- Create `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferEmailService.kt`
- Modify `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferEventListener.kt`
- Modify `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferSendService.kt`, `OfferHandoffService.kt`
- Modify `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/job/OfferJobs.kt`
- Modify `modules/ndopify-server/src/main/resources/application.yml`
- Delete `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/OfferSendServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/domain/OfferEmailSideTest.kt` (new), `service/OfferEmailRecordServiceTest.kt` (new), `service/OfferEmailServiceTest.kt` (new), `job/OfferJobsTest.kt`, `endpoint/SendOfferEndpointTest.kt`, `endpoint/TransmitOfferEndpointTest.kt`, `job/GenerateOfferEmailRetryJobTest.kt` (new) with `modules/ndopify-server/src/test/resources/db/test/offer/OfferEmailRetryJob.sql` (new)

**Interfaces:**
- Produces `OfferEmailSide { BUYER, OWNER }` and `OfferEntity.awaits(side, now)` (pure, in-process: unit-tested by `OfferEmailSideTest`).
- Produces `OfferEmailRecordService.claim(offerId, side, interval, at): Boolean` and `recordSent(offerId, side, at, deadline): Boolean` (in-process collaborators `OfferRepository`, its transaction boundary crossed by the Spring proxy; unit-tested with a mocked repository, and across the real database by `GenerateOfferEmailRetryJobTest`).
- Produces `OfferEmailService.send(offerId, side): Boolean` (claim + deliver + record; used by the listener and the retry job), `deliver(offerId, side): Boolean` (the send + record of an already claimed attempt, used by Task 2's resend listener) and `retryFailed(): Int` (the job's batch). Its dependencies: the repository and the three domain services (owned remote / database), the two mailets (owned SMTP), the record service and the clock — `OfferEmailServiceTest` mocks them in-process, and `GenerateOfferEmailRetryJobTest` / `SendOfferEndpointTest` / `TransmitOfferEndpointTest` cross the real database and GreenMail.
- Weighed and chosen (DEEP-7): a `OfferFinalPdfRecordService`-style record service next to an orchestration service, rather than putting the lock logic inside `OfferEmailService` or a new aggregate; it mirrors `OfferFinalPdfRecordService` / `OfferFinalPdfService` (KISS-5) and keeps the lock-then-send rule in one small class.

- [ ] **Step 1: Write the migration.** The next free `db/migration/common/V<n>_0__offer-email-delivery.sql` (expand-only; the previous release ignores the columns; the backfill mirrors #518's `owner_deadline` backfill):

```sql
-- #920: an offer's two e-mails are sent again until they leave (the retry job) or by the Agent (Renvoyer l'e-mail).
-- Additive and nullable: the previous release ignores the columns, and an offer already sent or transmitted counts as
-- already e-mailed to its buyer / owner, so the retry does not duplicate older offers (the Agent's resend covers a
-- customer who did not receive it).
ALTER TABLE T_OFFER
  ADD COLUMN buyer_email_sent_at    DATETIME NULL,
  ADD COLUMN buyer_email_attempt_at DATETIME NULL,
  ADD COLUMN owner_email_sent_at    DATETIME NULL,
  ADD COLUMN owner_email_attempt_at DATETIME NULL;

UPDATE T_OFFER
SET buyer_email_sent_at = sent_at
WHERE sent_at IS NOT NULL AND buyer_email_sent_at IS NULL;

UPDATE T_OFFER
SET owner_email_sent_at = transmitted_at
WHERE transmitted_at IS NOT NULL AND owner_email_sent_at IS NULL;
```

- [ ] **Step 2: Entity, side and queries.** In `OfferEntity.kt`, after `snapshot`, add:

```kotlin
    /**
     * When the buyer's e-mail first left (accepted by the mail server): the buyer's deadline runs from then (#920).
     * Null until it did; a backfilled offer carries its [sentAt].
     */
    val buyerEmailSentAt: Date? = null,

    /** When the buyer's e-mail was last attempted (the immediate send, the retry job or the Agent's resend). */
    val buyerEmailAttemptAt: Date? = null,

    /** When the owner's e-mail first left (accepted by the mail server): the owner's deadline runs from then. */
    val ownerEmailSentAt: Date? = null,

    /** When the owner's e-mail was last attempted. */
    val ownerEmailAttemptAt: Date? = null,
```

Create `domain/OfferEmailSide.kt`:

```kotlin
package com.wutsi.ndopify.offer.server.domain

import com.wutsi.ndopify.offer.dto.OfferStatus
import java.util.Date

/** The offer's two customer e-mails: the buyer's (on send) or the owner's (on transmission). */
enum class OfferEmailSide { BUYER, OWNER }

/** Whether the offer still waits for this side's customer to answer before the deadline: its e-mail is worth sending. */
fun OfferEntity.awaits(side: OfferEmailSide, now: Date): Boolean = when (side) {
    OfferEmailSide.BUYER -> status == OfferStatus.AWAITING_BUYER && deadline?.before(now) != true
    OfferEmailSide.OWNER -> status == OfferStatus.WITH_OWNER && ownerDeadline?.before(now) != true
}
```

In `dao/OfferRepository.kt`, after `findIdsByStatusAndOwnerDeadlineBefore`, add the two retry selections (same shape as the expiry job's, ids only):

```kotlin
    /**
     * The ids of the offers in [status] still waiting before their deadline whose buyer's e-mail never left and whose
     * last attempt is older than [before]: the e-mail retry job's batch (#920). Ids only: each offer is then claimed
     * under its lock in its own transaction.
     */
    @Query(
        "SELECT o.id FROM OfferEntity o WHERE o.status = :status AND o.deadline > :now " +
            "AND o.buyerEmailSentAt IS NULL AND (o.buyerEmailAttemptAt IS NULL OR o.buyerEmailAttemptAt < :before) " +
            "ORDER BY o.id ASC"
    )
    fun findIdsAwaitingBuyerEmailRetry(status: OfferStatus, now: Date, before: Date, page: Pageable): List<Long>

    /** As [findIdsAwaitingBuyerEmailRetry], on the owner's e-mail and deadline. */
    @Query(
        "SELECT o.id FROM OfferEntity o WHERE o.status = :status AND o.ownerDeadline > :now " +
            "AND o.ownerEmailSentAt IS NULL AND (o.ownerEmailAttemptAt IS NULL OR o.ownerEmailAttemptAt < :before) " +
            "ORDER BY o.id ASC"
    )
    fun findIdsAwaitingOwnerEmailRetry(status: OfferStatus, now: Date, before: Date, page: Pageable): List<Long>
```

- [ ] **Step 3: The record service.** Create `service/OfferEmailRecordService.kt`:

```kotlin
package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEmailSide
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.awaits
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.util.Date

/**
 * The offer's per-customer e-mail delivery record on `T_OFFER` (#920): every attempt claims its side under the offer
 * lock ([OfferRepository.findByIdForUpdate]) before sending, so the immediate send, the retry job and the Agent's
 * resend never send the same customer's e-mail twice; the first one the mail server accepts is recorded with its
 * anchored deadline. A claim stays in place when the process stops mid-send, so the next retry waits its interval and
 * sends again (at-least-once); the recorded sent time is never overwritten.
 */
@Service
class OfferEmailRecordService(private val offerDao: OfferRepository) {
    /**
     * Claims an automatic attempt to [side]'s e-mail at [at], unless the offer is unknown, no longer waits for that
     * side ([awaits]) before [at], its e-mail already left, or a claim is younger than [interval].
     */
    @Transactional
    fun claim(offerId: Long, side: OfferEmailSide, interval: Duration, at: Date): Boolean {
        val offer = offerDao.findByIdForUpdate(offerId) ?: return false
        if (!offer.awaits(side, at)) return false
        if (sent(offer, side) != null) return false
        val last = attempt(offer, side)
        if (last != null && last.after(Date(at.time - interval.toMillis()))) return false
        offerDao.save(
            when (side) {
                OfferEmailSide.BUYER -> offer.copy(buyerEmailAttemptAt = at)
                OfferEmailSide.OWNER -> offer.copy(ownerEmailAttemptAt = at)
            }
        )
        return true
    }

    /**
     * Records that [side]'s e-mail left at [at], unless the offer is unknown or already recorded one. The first
     * recorded send anchors that customer's deadline to [deadline] while the offer still waits for that side; a later
     * send never moves it.
     */
    @Transactional
    fun recordSent(offerId: Long, side: OfferEmailSide, at: Date, deadline: Date): Boolean {
        val offer = offerDao.findByIdForUpdate(offerId) ?: return false
        if (sent(offer, side) != null) return false
        offerDao.save(
            when (side) {
                OfferEmailSide.BUYER -> offer.copy(
                    buyerEmailSentAt = at,
                    deadline = if (offer.awaits(side, at)) deadline else offer.deadline,
                )
                OfferEmailSide.OWNER -> offer.copy(
                    ownerEmailSentAt = at,
                    ownerDeadline = if (offer.awaits(side, at)) deadline else offer.ownerDeadline,
                )
            }
        )
        return true
    }

    private fun sent(offer: OfferEntity, side: OfferEmailSide): Date? = when (side) {
        OfferEmailSide.BUYER -> offer.buyerEmailSentAt
        OfferEmailSide.OWNER -> offer.ownerEmailSentAt
    }

    private fun attempt(offer: OfferEntity, side: OfferEmailSide): Date? = when (side) {
        OfferEmailSide.BUYER -> offer.buyerEmailAttemptAt
        OfferEmailSide.OWNER -> offer.ownerEmailAttemptAt
    }
}
```

- [ ] **Step 4: Failing unit tests for the side rule and the record.** Create `domain/OfferEmailSideTest.kt` asserting `awaits` for the buyer (awaiting before its deadline, past it, another status) and the owner (with the owner before his deadline, past it, another status); create `service/OfferEmailRecordServiceTest.kt` with `claim` cases (buyer's first claim, owner's first claim, recent attempt kept, attempt older than the interval allowed, a sent time blocks, an offer that no longer awaits is not claimed, an unknown offer) and `recordSent` cases (buyer's first send anchors `deadline`, owner's first send anchors `ownerDeadline`, a recorded sent time is kept and its deadline with it, a no-longer-waiting offer keeps its deadline, an unknown offer). Use `OfferEmailRecordServiceTest`'s `at = Date(1_000_000_000_000L)` / `deadline = at + 7 days` pattern as in `OfferFinalPdfRecordServiceTest`.

- [ ] **Step 5: The delivery service.** Create `service/OfferEmailService.kt` (the `resendEmail` member arrives in Task 2; keep `access` and `resendMinInterval` out of this task's constructor):

```kotlin
package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEmailSide
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.awaits
import com.wutsi.ndopify.offer.server.mail.OfferSentMailet
import com.wutsi.ndopify.offer.server.mail.OfferTransmittedMailet
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.util.Date

/**
 * The offer's two customer e-mails and how they leave (#920): the buyer's on send ([OfferSentMailet]) and the owner's
 * on transmission ([OfferTransmittedMailet]). [send] is the immediate attempt after the send or the transmission and
 * the retry job's attempt: it claims the side ([OfferEmailRecordService.claim]) before sending and records it once the
 * mail server accepts it, anchoring that customer's deadline. [deliver] is the send and record of an attempt already
 * claimed (the Agent's resend, Task 2). A failure is logged with the offer's id and the side only, and leaves the
 * attempt recorded so the next retry waits its interval.
 */
@Service
class OfferEmailService(
    private val dao: OfferRepository,
    private val mandateService: MandateService,
    private val customerService: CustomerService,
    private val agentService: AgentService,
    private val recordService: OfferEmailRecordService,
    private val sentMailet: OfferSentMailet,
    private val transmittedMailet: OfferTransmittedMailet,
    private val clock: Clock,
    @param:Value("\${ndopify.offer.email-retry.min-interval}") private val retryMinInterval: Duration,
    @param:Value("\${ndopify.offer.buyer.ttl-days}") private val buyerTtlDays: Long,
    @param:Value("\${ndopify.offer.owner.ttl-days}") private val ownerTtlDays: Long,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OfferEmailService::class.java)

        /** How many offers one [retryFailed] run attempts per tenant and side. */
        const val BATCH_SIZE = 100
    }

    /**
     * Attempts [side]'s e-mail again when the offer still waits for that customer and no attempt was made inside
     * `ndopify.offer.email-retry.min-interval`: the immediate send after the send or the transmission, and the retry
     * job. Returns whether the e-mail left.
     */
    fun send(offerId: Long, side: OfferEmailSide): Boolean {
        if (!recordService.claim(offerId, side, retryMinInterval, now())) return false
        return deliver(offerId, side)
    }

    /**
     * Sends [side]'s e-mail of the offer that already claimed the attempt, and records it when the mail server accepts
     * it. Called with `TenantContext` set; returns whether the e-mail left.
     */
    fun deliver(offerId: Long, side: OfferEmailSide): Boolean {
        val offer = dao.findById(offerId).orElse(null) ?: return false
        val at = now()
        if (!offer.awaits(side, at)) return false
        val sent = try {
            sendMail(offer, side)
        } catch (ex: Exception) {
            LOGGER.warn("Offer#$offerId - Unable to e-mail the ${side.name.lowercase()} (#920)", ex)
            false
        }
        if (sent) {
            val ttlDays = if (side == OfferEmailSide.BUYER) buyerTtlDays else ownerTtlDays
            recordService.recordSent(offerId, side, at, Date(at.time + Duration.ofDays(ttlDays).toMillis()))
        }
        return sent
    }

    /**
     * The offers of this tenant the automatic retry sends again: each side's offers still waiting before their
     * deadline whose e-mail never left and whose last attempt is older than
     * `ndopify.offer.email-retry.min-interval`, in a bounded batch. Returns how many e-mails left.
     */
    fun retryFailed(): Int {
        val now = now()
        val before = Date(now.time - retryMinInterval.toMillis())
        val page = PageRequest.of(0, BATCH_SIZE)
        val offers = dao.findIdsAwaitingBuyerEmailRetry(OfferStatus.AWAITING_BUYER, now, before, page)
            .map { it to OfferEmailSide.BUYER } +
            dao.findIdsAwaitingOwnerEmailRetry(OfferStatus.WITH_OWNER, now, before, page)
                .map { it to OfferEmailSide.OWNER }
        return offers.count { (offerId, side) ->
            try {
                send(offerId, side)
            } catch (ex: Exception) {
                LOGGER.warn("Offer#$offerId - Unable to retry the ${side.name.lowercase()} e-mail (#920)", ex)
                false
            }
        }
    }

    private fun sendMail(offer: OfferEntity, side: OfferEmailSide): Boolean = when (side) {
        OfferEmailSide.BUYER -> {
            val mandate = offer.mandate
            val agent = mandate.agentId?.let { agentId -> agentService.findByIdOrNull(agentId) } ?: return false
            val customer = customerService.findById(mandate.customerId)
            sentMailet.send(offer, customer, agent)
            true
        }
        OfferEmailSide.OWNER -> {
            val listingMandate = mandateService.findById(offer.listing.mandate.id ?: -1)
            val owner = customerService.findById(listingMandate.customerId)
            transmittedMailet.send(offer, listingMandate, owner, offer.listing.agent)
        }
    }

    // To the second, as stored (DATETIME), so the recorded time is the one read back
    private fun now(): Date = Date(clock.millis() / 1000 * 1000)
}
```

- [ ] **Step 6: Failing unit tests for the delivery service.** Create `service/OfferEmailServiceTest.kt` (fixed clock at `2026-12-12T10:00:00Z`, mocked collaborators):
  - `send claims and e-mails the buyer of an offer awaiting him` — claim true, `sentMailet.send(offer, buyer, agent)`, `recordSent(5001L, BUYER, now, now + 7d)`.
  - `send sends nothing when the claim is refused`.
  - `send claims and e-mails the owner of an offer awaiting him` — `transmittedMailet.send(offer, listingMandate, owner, offer.listing.agent)`, `recordSent(…, OWNER, now, now + 7d)`.
  - `a failed send is logged and records no sent time` — `sentMailet.send` throws, `assertFalse`, `recordSent` never.
  - `the owner's mailet declining records no sent time` — `transmittedMailet.send` returns false, `recordSent` never.
  - `a mandate without agent sends nothing to the buyer`.
  - `deliver sends nothing when the offer no longer awaits that customer` (withdrawn) and `deliver an unknown offer sends nothing`.
  - `retryFailed attempts each side's waiting offers and counts the e-mails that left` — stub `findIdsAwaitingBuyerEmailRetry` → `[5001L]`, `findIdsAwaitingOwnerEmailRetry` → `[5002L]`, both claims true; `assertEquals(2, service.retryFailed())`. (Use `eq(5001L), eq(OfferEmailSide.BUYER)` wherever a matcher is mixed with values.)
  - `retryFailed counts only the e-mails that left` — claim false → 0.
  Delete `service/OfferSendServiceTest.kt` (its four cases are covered by `OfferEmailServiceTest` and `SendOfferEndpointTest`).

- [ ] **Step 7: Wire the immediate listeners and drop the old send methods.** In `OfferEventListener.kt`: replace `sendService: OfferSendService` with `emailService: OfferEmailService`; `onSent` calls `emailService.send(event.offerId, OfferEmailSide.BUYER)` and `onTransmitted` calls `emailService.send(event.offerId, OfferEmailSide.OWNER)` (same logging fields, `email_sent` / `success`). Add `OfferEmailSide` to the imports. In `OfferSendService.kt`, remove `sendSentEmail`, the `mailet: OfferSentMailet` and `agentService: AgentService` parameters and their imports (`OfferSendService.send` keeps publishing `OfferSentEvent`; `customerService` stays for `grantAccess`). In `OfferHandoffService.kt`, remove `notifyTransmitted`, the `mailet: OfferTransmittedMailet` parameter and its import (`transmitToOwner` keeps publishing `OfferTransmittedEvent`).

- [ ] **Step 8: The retry job and its config.** In `OfferJobs.kt`, add `emailService: OfferEmailService` to the constructor and the job:

```kotlin
    /**
     * Sends again the offers' e-mails that never left: each side's offers still waiting before their deadline whose
     * last attempt is older than `ndopify.offer.email-retry.min-interval` ([OfferEmailService.retryFailed]).
     * `ndopify.offer.email-retry.cron`.
     */
    @Scheduled(cron = "\${ndopify.offer.email-retry.cron}")
    fun emailRetry() {
        forEachTenant("emailRetry") { emailService.retryFailed() }
    }
```

  In `application.yml`, under `ndopify.offer.final-pdf`, add:

```yaml
        email-retry:
            cron: "0 */15 * * * ?"         # Every 15 minutes: the Offer e-mails that never left (#920)
            min-interval: 15m              # An Offer's e-mail is attempted again after this delay from the last attempt (#920)
```

  In `application-prod.yml`, under `ndopify:`, add:

```yaml
    offer:
        email-retry:
            min-interval: 1d               # In PROD an Offer's e-mail is attempted again after 1 day (#920)
```

  Update `OfferJobsTest.kt`: `OfferJobs(service, finalPdfService, emailService, tenantService)` with `private val emailService = mock<OfferEmailService>()`, and add `emailRetry - each active tenant, with its tenant set` and `emailRetry - a failing tenant doesn't stop the others` (mirroring the `finalPdf` cases).

- [ ] **Step 9: Adapt the send and transmit endpoint tests.** In `SendOfferEndpointTest.sends a draft`, replace the exact `deadline - sentAt` assertion with the anchor rule, and after the e-mail is received assert the recorded send:

```kotlin
        // #920: the deadline runs from the first e-mail that left, the send until then
        assertEquals(
            (offer.buyerEmailSentAt ?: offer.sentAt)!!.time + Duration.ofDays(7).toMillis(),
            offer.deadline!!.time,
        )
```

  and, right after `assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")`:

```kotlin
        val mailed = offerDao.findById(5001).orElseThrow()
        val buyerSentAt = assertNotNull(mailed.buyerEmailSentAt)
        assertNotNull(mailed.buyerEmailAttemptAt)
        assertEquals(buyerSentAt.time + Duration.ofDays(7).toMillis(), mailed.deadline!!.time)
```

  In `TransmitOfferEndpointTest.transmits to the owner`, assert the owner's deadline with `(offer.ownerEmailSentAt ?: offer.transmittedAt)!!`, and after the e-mail is received assert `mailed.ownerEmailSentAt` / `mailed.ownerEmailAttemptAt` are set and `mailed.ownerDeadline == ownerSentAt + 7 days`.

- [ ] **Step 10: The retry job's integration test.** Create `modules/ndopify-server/src/test/resources/db/test/offer/OfferEmailRetryJob.sql` (on top of `OfferEndpoint.sql` + `HandoffOfferEndpoint.sql`: 6201 awaiting the buyer, never e-mailed → sent; 6202 awaiting the buyer, attempted a minute ago → waits; 6203 awaiting the buyer, `buyer_email_sent_at` set → left alone; 6204 awaiting the buyer past its deadline → left to expire; 6205 with the owner, never e-mailed → sent; 6206 with the owner, `owner_email_sent_at` set → left alone; 6207 tenant 2's awaiting offer, never e-mailed → sent by tenant 2's run; use `UTC_TIMESTAMP() - INTERVAL …` for the relative timestamps, as the fixture in the repository's `OfferEmailRetryJob.sql` pattern). Create `job/GenerateOfferEmailRetryJobTest.kt` (`@Sql` with `clean.sql`, `OfferEndpoint.sql`, `HandoffOfferEndpoint.sql`, `OfferEmailRetryJob.sql`; extends `BaseEndpointIntegrationTest`, autowires `OfferJobs`, `OfferEmailService`, `JdbcTemplate`):

```kotlin
    @Test
    fun `AC5 - sends again each tenant's waiting e-mails that never left`() {
        val before = System.currentTimeMillis()

        jobs.emailRetry()

        assertTrue(smtp.waitForIncomingEmail(5000, 3), "three emails expected")
        assertFalse(smtp.waitForIncomingEmail(1000, 4), "only three emails expected")
        assertEquals(
            setOf(
                "Synthetic Customer <customer@example.com>", // 6201: tenant 1's buyer
                "Synthetic Owner <owner@example.com>", // 6205: tenant 1's owner
                "Two Customer <tenant2.customer@example.com>", // 6207: tenant 2's buyer
            ),
            smtp.receivedMessages.map { it.allRecipients.single().toString() }.toSet(),
        )
        val buyerSentAt = assertNotNull(date("buyer_email_sent_at", 6201L))
        assertTrue(buyerSentAt.time >= before - 1000)
        assertEquals(
            buyerSentAt.time + Duration.ofDays(7).toMillis(),
            assertNotNull(date("deadline", 6201L)).time,
        )
        val ownerSentAt = assertNotNull(date("owner_email_sent_at", 6205L))
        assertEquals(
            ownerSentAt.time + Duration.ofDays(7).toMillis(),
            assertNotNull(date("owner_deadline", 6205L)).time,
        )
        assertNull(date("buyer_email_sent_at", 6202L))
        assertNotNull(date("buyer_email_sent_at", 6203L))
        assertNull(date("buyer_email_sent_at", 6204L))
        assertNotNull(date("owner_email_sent_at", 6206L))
        assertNotNull(date("buyer_email_sent_at", 6207L))
    }
```

  plus `AC5 - attempts an offer again once the retry interval has passed` (set 6202's `buyer_email_attempt_at` to `UTC_TIMESTAMP() - INTERVAL 16 MINUTE`, run, expect 4 e-mails and the anchored deadline), `AC6 - nothing is sent on the next run`, `AC8 - an offer whose e-mail was already recorded is left alone` (run once, expect 3 e-mails; 6203's `buyer_email_attempt_at` unchanged; 6203 and 6206's sent times stay set) and `a tenant's run leaves the other tenant's offer alone` (`TenantContext.set(1L)` then `assertEquals(2, service.retryFailed())`, 6207's `buyer_email_sent_at` still null). Assert the columns through `jdbc` (`queryForObject("SELECT $column FROM T_OFFER WHERE id = ?", Date::class.java, id)`), since the test thread carries tenant 1 only.

- [ ] **Step 11: Run** `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OfferEmailSideTest,OfferEmailRecordServiceTest,OfferEmailServiceTest,OfferJobsTest,GenerateOfferEmailRetryJobTest,SendOfferEndpointTest,TransmitOfferEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: `BUILD SUCCESS` (the integration ones need the local MySQL of `AGENTS.md`). Commit `feat(server): record and retry the offer e-mails that never left`.

---

### Task 2: Server — the Agent's resend endpoint (AC2, AC3, AC4, AC6, AC7)

**Files:**
- Modify `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt`
- Create `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferEmailResentEvent.kt`
- Modify `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferAccessService.kt`
- Modify `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferEmailService.kt` (add `resendEmail`, `access`, `resendMinInterval`, `eventPublisher`, the two error helpers)
- Modify `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/event/OfferEventListener.kt` (add `onEmailResent`)
- Modify `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt`
- Modify `modules/ndopify-server/src/main/resources/application.yml` (`resend.min-interval`)
- Test: `service/OfferAccessServiceTest.kt`, `service/OfferEmailServiceTest.kt`, `endpoint/ResendOfferEmailEndpointTest.kt` (new) with `modules/ndopify-server/src/test/resources/db/test/offer/ResendOfferEmailEndpoint.sql` (new)

**Interfaces:**
- Produces `OfferEmailService.resendEmail(id: Long)` (the endpoint's service method; `@Transactional`, locks the Offer, checks access/state/deadline/throttle, claims the attempt and publishes `OfferEmailResentEvent`; its listener calls `OfferEmailService.deliver(event.offerId, event.side)`).
- Produces `OfferAccessService.ensureIsOfferAgent(offer)` (the search Agent, or the listing Agent only on a received Offer; 403 otherwise, an Admin included).
- Produces `POST /v1/offers/{id}/resend-email` (no body, 200; no DTO change).

- [ ] **Step 1: Error codes and event.** In `ErrorCode.kt`, after `OFFER_NOT_RELAYABLE`, add:

```kotlin
    /** The offer awaits no customer's answer: its e-mail cannot be sent again (#920). */
    val OFFER_NOT_AWAITING_ANSWER = "$PREFIX:offer:not-awaiting-answer"

    /** An offer's e-mail was last attempted inside the resend's minimum interval (#920). */
    val OFFER_RATE_LIMITED = "$PREFIX:offer:rate-limited"
```

  Create `event/OfferEmailResentEvent.kt`:

```kotlin
package com.wutsi.ndopify.offer.server.event

import com.wutsi.ndopify.offer.server.domain.OfferEmailSide

/**
 * Published by `OfferEmailService.resendEmail`, inside its transaction, when the Agent asks for the waiting customer's
 * e-mail to be sent again (#920). Carries ids and the side, never the entity; [tenantId] is the offer's, since the
 * listener runs on a thread that has none. Its listener (sending the e-mail) is `@TransactionalEventListener(AFTER_COMMIT)`.
 */
data class OfferEmailResentEvent(
    val offerId: Long,
    val tenantId: Long,
    val side: OfferEmailSide,
)
```

- [ ] **Step 2: `ensureIsOfferAgent`.** In `OfferAccessService.kt`, after `ensureIsListingAgent`, add:

```kotlin
    /**
     * For what either side of the offer may do where no customer's answer is waited for (the resend of an offer's
     * e-mail, #920): 401 without a token, 403 [ErrorCode.MANDATE_ACCESS_DENIED] for an admin, another agent, or the
     * listing's agent before the offer reached the listing side ([OfferStatuses.isReceived]).
     */
    fun ensureIsOfferAgent(offer: OfferEntity) {
        val principal = callerService.getPrincipal()
        if (callerService.isAdmin(principal)) {
            throw mandateAccessDenied()
        }
        val agentId = findAgentId(principal) ?: throw mandateAccessDenied()
        val allowed = agentId == offer.mandate.agentId ||
            (agentId == offer.listing.agent.id && OfferStatuses.isReceived(offer))
        if (!allowed) {
            throw mandateAccessDenied()
        }
    }
```

- [ ] **Step 3: Failing access tests.** In `OfferAccessServiceTest.kt`, add `import com.wutsi.ndopify.offer.dto.OfferStatus` and two tests: `either agent may resend the offer's e-mail once an answer is awaited` (search agent on `AWAITING_BUYER`, listing agent on `WITH_OWNER`, listing agent refused on `DRAFT` with `MANDATE_ACCESS_DENIED`) and `an admin and another agent may not resend the offer's e-mail`.

- [ ] **Step 4: The resend in the delivery service.** Add to `OfferEmailService` the parameters `access: OfferAccessService`, `eventPublisher: ApplicationEventPublisher`, `@param:Value("\${ndopify.offer.resend.min-interval}") private val resendMinInterval: Duration`, the imports (`Error`, `ErrorCode`, `ConflictException`, `NotFoundException`, `OfferStatuses`, `OfferEmailResentEvent`, `Transactional`, `ApplicationEventPublisher`), the method and the two helpers:

```kotlin
    /**
     * The Agent's *Renvoyer l'e-mail*: `AWAITING_BUYER` resends the buyer's e-mail (the search mandate's agent only),
     * `WITH_OWNER` the owner's (the listing mandate's agent only). Errors, in order: 404 [ErrorCode.OFFER_NOT_FOUND],
     * 403 [ErrorCode.MANDATE_ACCESS_DENIED], 409 [ErrorCode.OFFER_NOT_AWAITING_ANSWER], 409 [ErrorCode.OFFER_EXPIRED]
     * (past that customer's deadline, the expiry job not run yet), 409 [ErrorCode.OFFER_RATE_LIMITED] (the last
     * attempt to that customer younger than `ndopify.offer.resend.min-interval`). The attempt is claimed in this
     * transaction; [OfferEmailResentEvent] e-mails the customer once committed.
     */
    @Transactional
    fun resendEmail(id: Long) {
        val offer = dao.findByIdForUpdate(id) ?: throw notFound()
        val now = now()
        val side = when (offer.status) {
            OfferStatus.AWAITING_BUYER -> OfferEmailSide.BUYER
            OfferStatus.WITH_OWNER -> OfferEmailSide.OWNER
            else -> null
        }
        if (side == null) {
            access.ensureIsOfferAgent(offer)
            throw conflict(ErrorCode.OFFER_NOT_AWAITING_ANSWER)
        }
        if (side == OfferEmailSide.BUYER) {
            access.ensureIsSearchAgent(offer)
        } else {
            access.ensureIsListingAgent(offer)
        }
        if (OfferStatuses.isLate(offer, now)) {
            throw conflict(ErrorCode.OFFER_EXPIRED)
        }
        val last = if (side == OfferEmailSide.BUYER) offer.buyerEmailAttemptAt else offer.ownerEmailAttemptAt
        if (last?.after(Date(now.time - resendMinInterval.toMillis())) == true) {
            throw conflict(ErrorCode.OFFER_RATE_LIMITED)
        }
        val saved = dao.save(
            when (side) {
                OfferEmailSide.BUYER -> offer.copy(buyerEmailAttemptAt = now)
                OfferEmailSide.OWNER -> offer.copy(ownerEmailAttemptAt = now)
            }
        )
        eventPublisher.publishEvent(
            OfferEmailResentEvent(offerId = saved.id!!, tenantId = saved.tenantId!!, side = side)
        )
    }

    private fun notFound() = NotFoundException(Error(code = ErrorCode.OFFER_NOT_FOUND))

    private fun conflict(code: String) = ConflictException(Error(code = code))
```

  In `application.yml`, under `ndopify.offer.email-retry`, add:

```yaml
        resend:
            min-interval: 15m              # The Agent's resend of an Offer's e-mail to a Customer, at most once per this delay (#920)
```

- [ ] **Step 5: The listener for the resend.** In `OfferEventListener.kt`, add (same logger/TenantContext setup as `onSent`):

```kotlin
    /**
     * Sends the waiting customer's e-mail the Agent asked for again, once the resend is committed, so the Agent
     * doesn't wait for SMTP; the attempt was claimed by the resend's transaction. Set up as [onSent]; a failure is only
     * logged (ids and the side only) and leaves the attempt recorded, so the retry job sends it again (#920).
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onEmailResent(event: OfferEmailResentEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", OfferEmailResentEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("offer_id", event.offerId)
            logger.add("side", event.side.name)

            val sent = emailService.deliver(event.offerId, event.side)
            logger.add("email_sent", sent)
            logger.add("success", true)
        } catch (ex: Exception) {
            logger.add("success", false)
            logger.setException(ex)
        } finally {
            logger.log()
            TenantContext.remove()
            KVLoggerThreadLocal.remove()
        }
    }
```

- [ ] **Step 6: The endpoint.** In `OfferEndpoints.kt`, add `emailService: OfferEmailService` to the constructor and the route (import `OfferEmailService`):

```kotlin
    /**
     * Sends the waiting customer the offer's e-mail again (#920): `AWAITING_BUYER` resends the buyer's e-mail (the
     * search mandate's agent only), `WITH_OWNER` the owner's (the listing mandate's agent only); answers 200 with no
     * body. Errors, in order: 404 [ErrorCode.OFFER_NOT_FOUND], 403 [ErrorCode.MANDATE_ACCESS_DENIED], 409
     * [ErrorCode.OFFER_NOT_AWAITING_ANSWER], 409 [ErrorCode.OFFER_EXPIRED] (past that customer's deadline, the expiry
     * job not run yet), 409 [ErrorCode.OFFER_RATE_LIMITED] (see [OfferEmailService.resendEmail]).
     */
    @PostMapping("/{id}/resend-email")
    fun resendEmail(@PathVariable id: Long) {
        emailService.resendEmail(id)
    }
```

- [ ] **Step 7: Failing unit tests for the resend.** Add to `OfferEmailServiceTest.kt` (constructor gains `access`, `eventPublisher`, `resendMinInterval = Duration.ofMinutes(15)`): `resendEmail claims the buyer's attempt and publishes the event` (saved `buyerEmailAttemptAt == now`; event with `OfferEmailSide.BUYER`; stub `dao.save` to return its argument), `resendEmail claims the owner's side while the offer awaits the owner`, `resendEmail refuses an offer that awaits no answer` (`OFFER_NOT_AWAITING_ANSWER`, `ensureIsOfferAgent` called, no event), `resendEmail refuses a late offer` (`OFFER_EXPIRED`), `resendEmail refuses a send inside the minimum interval` (`OFFER_RATE_LIMITED`, never saves, no event), `resendEmail allows a send after the minimum interval`.

- [ ] **Step 8: The endpoint's integration test.** Create `modules/ndopify-server/src/test/resources/db/test/offer/ResendOfferEmailEndpoint.sql` on top of `OfferEndpoint.sql` + `HandoffOfferEndpoint.sql` (relative `UTC_TIMESTAMP()` dates): 6101 awaiting the buyer, never e-mailed, deadline in 4 days → A resends, the deadline moves to 7 days; 6102 awaiting the buyer, attempted a minute ago → 409 `OFFER_RATE_LIMITED`; 6103 awaiting the buyer, e-mail already left, deadline in 6 days → A resends again, the deadline unchanged; 6104 awaiting the buyer past its deadline, expiry job not run → 409 `OFFER_EXPIRED`; 6105 with the owner, never e-mailed, his deadline in 5 days → B resends, his deadline moves to 7 days; 6106 with the owner past his deadline → 409 `OFFER_EXPIRED`; 6107 with the listing's agent → 409 `OFFER_NOT_AWAITING_ANSWER`. Create `endpoint/ResendOfferEmailEndpointTest.kt` (`@Sql` with `clean.sql`, `OfferEndpoint.sql`, `HandoffOfferEndpoint.sql`, `ResendOfferEmailEndpoint.sql`; extends `AbstractOfferEndpointTest`; `userId = 11L` in a `@BeforeEach`; `roles` overridden with an `admin` flag as `TransmitOfferEndpointTest` does):

```kotlin
    @Test
    fun `AC3 - A resends the buyer's e-mail while the offer awaits the buyer`() {
        val before = System.currentTimeMillis()

        val response = resend(6101)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
        val message = smtp.receivedMessages.single()
        assertEquals("Synthetic Customer <customer@example.com>", message.allRecipients.single().toString())
        assertTrue(message.from.single().toString().startsWith("Kim Possible"))
        val body = message.content.toString()
        assertTrue(body.contains("OFF-2026-000301"))
        assertTrue(body.contains("https://sign.ndopify.com/offers/00000000-0000-4000-8000-000000006101"))
        val offer = offerDao.findById(6101).orElseThrow()
        assertNotNull(offer.buyerEmailAttemptAt)
        val sentAt = assertNotNull(offer.buyerEmailSentAt)
        assertTrue(sentAt.time >= before - 1000)
        assertEquals(sentAt.time + Duration.ofDays(7).toMillis(), offer.deadline!!.time)
    }
```

  and `AC2 - B resends the owner's e-mail while the offer awaits the owner` (`userId = 12L`, offer 6105, `owner@example.com`, from `John Doe`, `ownerEmailSentAt` / `ownerDeadline` anchored), `AC6 - a resend of an e-mail that already left sends it again and keeps the deadline` (6103: deadline read before, unchanged after), `AC4 - a resend inside the minimum interval is refused` (6102: `OFFER_RATE_LIMITED`, attempt unchanged, sent time null), `AC4 - a resend after the minimum interval is allowed` (6102 with `buyer_email_attempt_at = UTC_TIMESTAMP() - INTERVAL 16 MINUTE`), `AC3 - an offer awaiting no answer is refused` (6107 as A and as B, 5001 the draft as A), `AC3 - past the customer's deadline is refused expired` (6104 as A, 6106 as B), `AC3 - the other side's agent, another agent and an admin are refused` (B on 6101, A on 6105, an admin on 6101 and 6105, all 403 `MANDATE_ACCESS_DENIED`), `an unknown offer and another tenant's offer are not found` (9999, 5004), `no token` (401 `AUTH_UNAUTHORIZED`, no e-mail). Helpers: `rest.postForEntity("/v1/offers/$id/resend-email", null, ErrorResponse::class.java)`; `assertRefused` checks 409, the code and `assertFalse(smtp.waitForIncomingEmail(1000, 1))`.

- [ ] **Step 9: Run** `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OfferEmailServiceTest,OfferAccessServiceTest,ResendOfferEmailEndpointTest,GenerateOfferEmailRetryJobTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: `BUILD SUCCESS`. Commit `feat(server): send an offer's waiting e-mail again on the agent's request`.

---

### Task 3: Partner Central — fold the prototype and the Offer page's *Renvoyer l'e-mail* (AC1, AC3, AC4, AC9)

**Files:**
- Modify `docs/prototype/partner-central/v2/{offer/show.html,offer/received.html,assets/js/partner-central.js,assets/css/offers.css,assets/css/home.css,README.md}` (repository root)
- Modify `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClient.kt`
- Modify `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferOutcomes.kt`
- Modify `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt`, `OfferViews.kt`
- Modify `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt`
- Modify `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html`
- Modify `modules/ndopify-partner-central/src/main/assets/css/offers.css`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClientTest.kt`, `ui/offer/{OfferOutcomesTest,OfferViewsTest,OfferControllerTest,OfferTemplateTest}.kt`

**Interfaces:**
- Produces `NdOfferClient.resendEmail(id: Long)`.
- Produces `OfferOutcomes.RESENT` (`resent`) and `OfferOutcomes.RATE_LIMITED` (`rate-limited`), with their texts and styles.
- Produces `OfferView.resendable` and `POST /offers/{id}/resend-email` on Partner Central (anonymous-to-session, `CurrentAgent` required; redirects to `/offers/{id}?outcome=…` keeping the validated `back` origin).
- Produces the awaiting panel's `form[data-offer-resend-form]` with `button[data-offer-resend]` *Renvoyer l'e-mail*.

- [ ] **Step 1: Fold #920's approved delta into the standing prototype.** In the repository root, `git fetch origin bir`. The approved story prototype is `.bir/stories/920/prototype/` (read it with `git show origin/bir:.bir/stories/920/prototype/<file>`). It was copied from the v2 baseline before #918 and #919, so bring only its delta into `docs/prototype/partner-central/v2/` — never copy its pages, script or README wholesale — and keep what #918 and #919 left on that baseline (both are merged):
  - `offer/show.html` and `offer/received.html`: `offer/show.html` already has the three `data-offer-flash-icon` hooks (#919 left them) and #919's header comment (the one-step send and `?as=admin` note); keep it and extend it with #920's delta (the awaiting panel's *Renvoyer l'e-mail*, the `?state=awaiting` / `awaiting-overdue` samples, the `resent` / `rate-limited` / `changed` / `error` outcomes). In `offer/received.html`, put `data-received-flash-icon="success"` on the existing success icon and add the warning and error icons with their `hidden` attribute and `data-received-flash-icon` hooks, as the story prototype's flash has them, and add #920's note to the header comment (the with-owner *Renvoyer l'e-mail*, `?as=admin`, `?state=with-owner-overdue` and its `flash` outcomes). Bump the script query on both pages to the next free value (`offer/show.html` from #919's `?v=20261226b` to `?v=20261226c`; `offer/received.html` from #918's `?v=20261226a` to `?v=20261226b`) and the `home.css` / `offers.css` queries to `?v=20261226a` (both pages still carry `?v=20261218a`); no other markup change.
  - `assets/js/partner-central.js`, the offer page's delta over #919's code: `STATE_ALIASES` gains `awaiting` and `awaiting-overdue` with the `alias.overdue === "1"` sample dates inside the sample guard; `OUTCOME_FLASHES` gains `resent`, `rate-limited`, `changed` and `error`; `canResendBuyer` / `resendBuyerForm`; and `renderState` adds the resend action to #919's `stateActions` / `syncDraftActions` handling (`stateActions.hidden` includes `!resend` and keeps `(content.forward && forwarding)`; no `sending`, no `data-offer-send-form` — keep #919's yellow draft state content and its reader gates).
  - `assets/js/partner-central.js`, the received page's delta: the `admin` reader (`?as=admin`, `stateActions.hidden` adds `admin`), `with-owner-overdue` in `STATES` / `KEY_OF_STATE` with `alias.overdue` setting `ownerDeadline` in the past, the `FLASHES` entries as `[tone, text]` pairs (`forwarded` and `refused-relay` converted too, plus `resent` / `rate-limited` / `changed` / `error`, read from `?flash` or `?outcome`), toggling the `data-received-flash-icon` icons by their `hidden` attribute with the flash's `role` and focus, and the resend form (`!readOnly && !admin && key === "with-owner" && record.ownerDeadline > Date.now()`). Keep #918's origin handling (`backQuery` on the received link and *Faire une nouvelle offre*, the delete return, `received.html`'s `ownInventory` rule) and #919's `?as=admin` reader, default back, parties list and `syncPrototype` behaviour on the offer page, adding the story prototype's `reader.admin` guard in `syncPrototype`: the story prototype was copied before #918 and #919.
  - `assets/css/offers.css`: `.offer-state .mandate-panel__actions > form { display: contents; }`; `assets/css/home.css`: `.alert[tabindex="-1"]:focus { outline: none; }` (keep the existing `[data-mandate-flash]:focus` rule beside it).
  - `README.md`: one row after #919's row at the end of the *Changes from the current prototype* table (the story note's *Delta files* and *States named and covered*: the Offer page's awaiting panel and the received Offer page's with-owner panel gain *Renvoyer l'e-mail* with its success, throttle, changed and error flashes; the waiting panels keep the Offer's own dates) and a `## To review #920` section after `## To review #919`, before `## Out of scope, never promised here`, listing the review URLs as baseline-relative paths (`offer/show.html?state=awaiting`, `offer/show.html?state=awaiting&outcome=resent`, `offer/show.html?state=awaiting&outcome=rate-limited`, `offer/show.html?state=awaiting-overdue`, `offer/show.html?state=awaiting&as=admin`, `offer/show.html?state=with-owner`, `offer/received.html?state=with-owner`, `offer/received.html?state=with-owner&flash=resent`, `offer/received.html?state=with-owner&flash=rate-limited`, `offer/received.html?state=with-owner-overdue`, `offer/received.html?state=with-owner&as=admin`, `offer/received.html?id=8051&state=with-owner`). Never copy the story prototype's `index.html`, `readme.html` or `README.md` to the baseline. Commit `docs(prototype): send an offer's e-mail again from its page (#920)`.

- [ ] **Step 2: Failing client, outcome and view tests.**
  - `NdOfferClientTest.kt`: `resend the e-mail` (POST `/v1/offers/8002/resend-email`, no body, `server.verify()`), `resend - a conflict is thrown` (CONFLICT → `HttpClientErrorException`).
  - `OfferOutcomesTest.kt`: `resent says the e-mail left, and the throttle says to wait` — `RESENT` text *Un e-mail a été renvoyé au client.*, title null, style success; `RATE_LIMITED` text *Un e-mail vient d'être envoyé au client. Réessayez dans quelques minutes.*, title null, style warning.
  - `OfferViewsTest.kt`: `AC1 - an awaiting offer is resendable to its agent before the deadline only` — true for `AWAITING_OFFER`; false for `RENTAL_OFFER`, `SIGNED_OFFER`, `AWAITING_OFFER.copy(status = WITH_OWNER)`, `EXPIRED`, past `DEADLINE` (`now = Date(DEADLINE.time + 1)`), and `actor = false`.

- [ ] **Step 3: Implement the client, outcomes and view.** 
  - `NdOfferClient.kt`: add

```kotlin
    /**
     * Sends the customer the offer still awaits the offer's e-mail again (#920): the buyer's while the offer awaits
     * him, the owner's while it awaits him. ndopify-server answers 409 `OFFER_NOT_AWAITING_ANSWER`,
     * `OFFER_EXPIRED` or `OFFER_RATE_LIMITED` when it can't, and sends nothing.
     */
    fun resendEmail(id: Long) {
        rest.post()
            .uri("/v1/offers/{id}/resend-email", id)
            .retrieve()
            .toBodilessEntity()
    }
```

    and name the resend in the class KDoc.
  - `OfferOutcomes.kt`: add `const val RESENT = "resent"`, `const val RATE_LIMITED = "rate-limited"` with their KDoc; `text`: `RESENT -> "Un e-mail a été renvoyé au client."`, `RATE_LIMITED -> "Un e-mail vient d'être envoyé au client. Réessayez dans quelques minutes."`; `style`: add `RATE_LIMITED` to the `"warning"` branch; no title.
  - `OfferView.kt`: add `/** Awaiting the buyer before its deadline, its Agent may send the Buyer's e-mail again (#920). */ val resendable: Boolean = false,` after `withdrawable`. `OfferViews.of`: `resendable = actor && offer.status == OfferStatus.AWAITING_BUYER && (offer.deadline?.let { now.before(it) } ?: true),`.

- [ ] **Step 4: Failing controller and template tests.**
  - `OfferControllerTest.kt`: `AC1 - resend posts and comes back with resent` (POST `/offers/8002/resend-email` → `verify(offerClient).resendEmail(8002L)`, redirect `redirect:/offers/8002?outcome=resent`); `AC4 - a throttled resend comes back with rate-limited` (409 `OFFER_RATE_LIMITED` → `?outcome=rate-limited`); `AC3 - a resend refused because the offer moved on comes back with changed, a failure with error` (`OFFER_NOT_AWAITING_ANSWER` and `OFFER_EXPIRED` → `?outcome=changed`; 404 → bare `/offers/8002`; `ResourceAccessException` → `?outcome=error`); `AC9 - a resend keeps the origin it was opened from, and a non-numeric id goes home` (POST with `back=/mandates/204#matches-title` → `/offers/8002?outcome=resent&back=/mandates/204%23matches-title`; `/offers/abc/resend-email` → `redirect:/`); `resend needs a signed-in agent` (`redirect:/login`, never calls the client).
  - `OfferTemplateTest.kt`: `AC1 - an awaiting offer offers Renvoyer l'e-mail as a POST form` — on `AWAITING_OFFER`, `[data-offer-panel] form[data-offer-resend-form]` with `method="post"`, `action="/offers/8002/resend-email"`, `button[data-offer-resend]` text *Renvoyer l'e-mail* with `btn--outline`; with `back=/#home-offers-title` the action is `/offers/8002/resend-email?back=/%23home-offers-title`; `AC3 - no resend action in the other states, past the deadline or for an admin` (draft, signed, with-owner, past deadline, expired, withdrawn; and with `mandateClient` returning `mandate.copy(agentId = 99)`); `AC1 - AC4 - the resend outcomes are worded as approved` (`?outcome=resent` → success, no title, the sentence; `?outcome=rate-limited` → warning, `role="status"`, no title, the sentence).

- [ ] **Step 5: Implement the controller route.** In `OfferController.kt`, add after `withdraw`:

```kotlin
    /**
     * Sends the buyer the offer's e-mail again while it awaits him (#920): the answer says it left (`resent`), or
     * that an e-mail was just sent (`rate-limited`); any other 409 is the offer moved on (`changed`). A 403 / 404
     * goes back to the page, anything else is `error`.
     */
    @PostMapping("/offers/{id}/resend-email")
    fun resendEmail(
        @PathVariable id: String,
        @RequestParam(required = false) back: String?,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val offerId = id.toLongOrNull() ?: return "redirect:/"
        return try {
            offerClient.resendEmail(offerId)
            offerUrl(offerId, OfferOutcomes.RESENT, back)
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offerId e-mail not resent: ${ex.statusCode} ${errorCode(ex)}")
            when {
                ex.statusCode.value() in setOf(403, 404) -> offerUrl(offerId, null, back)
                ex.statusCode.value() == 409 && errorCode(ex) == ErrorCode.OFFER_RATE_LIMITED ->
                    offerUrl(offerId, OfferOutcomes.RATE_LIMITED, back)
                ex.statusCode.value() == 409 -> offerUrl(offerId, OfferOutcomes.CHANGED, back)
                else -> offerUrl(offerId, OfferOutcomes.ERROR, back)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offerId e-mail not resent", ex)
            offerUrl(offerId, OfferOutcomes.ERROR, back)
        }
    }
```

  and name the resend in the class KDoc.

- [ ] **Step 6: Port the awaiting panel and the CSS rule.** In `templates/offer/show.html`, inside the `offer.state == 'awaiting'` section, between the `<p>` and the `<dl class="review review--reference signature-list">`, add:

```html
                    <div class="mandate-panel__actions" th:if="${offer.resendable}">
                        <form method="post" th:action="@{|/offers/${offer.id}/resend-email${pageQuery}|}"
                              data-offer-resend-form>
                            <button type="submit" class="btn btn--outline" data-offer-resend>Renvoyer l'e-mail</button>
                        </form>
                    </div>
```

  and update the template's header comment (the awaiting bullet names *Renvoyer l'e-mail* while the offer awaits the buyer before its deadline). In `src/main/assets/css/offers.css`, after the `.offer-state__body > * + *` rule, add:

```css
/* #920: the resend form lays out its button as the panel's own action (the .assignment__actions form pattern), full
   width on phones and at least 10rem from 640px. */
[data-offer-resend-form],
[data-received-resend-form] {
    display: contents;
}
```

- [ ] **Step 7: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test` (the whole module: the page-script tests need the template fixtures every template test writes). Expected: `BUILD SUCCESS`. Commit `feat(npc): send the buyer's offer e-mail again from the offer page`.

---

### Task 4: Partner Central — the received Offer page's *Renvoyer l'e-mail* (AC2, AC3, AC4, AC9)

**Files:**
- Modify `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferView.kt`, `ReceivedOfferViews.kt`
- Modify `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferController.kt`
- Modify `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/{ReceivedOfferViewsTest,ReceivedOfferControllerTest,ReceivedOfferTemplateTest}.kt`

**Interfaces:**
- Produces `ReceivedOfferView.resendable` (actor, not read-only, `WITH_OWNER` — the server reads a late Offer as `EXPIRED`).
- Produces `POST /mandates/{id}/offers-received/{offerId}/resend-email` on Partner Central with the outcomes `resent`, `rate-limited`, `resend-changed`, `resend-error` (none with a flash title) and `back(...)` keeping the origin.
- Produces the with-owner alert's `form[data-received-resend-form]` with `button[data-received-resend]` *Renvoyer l'e-mail*.

- [ ] **Step 1: Failing view tests.** In `ReceivedOfferViewsTest.kt`: `AC2 - an offer awaiting the owner is resendable on an active mandate only` — true for a `WITH_OWNER` offer with an `ownerDeadline`; false with `readOnly = true`, `actor = false`, for `WITH_AGENT`, `EXPIRED`, `OWNER_APPROVED`.

- [ ] **Step 2: Failing controller tests.** In `ReceivedOfferControllerTest.kt`: `AC2 - resend posts and comes back with resent` (`verify(offerClient).resendEmail(8002L)`, `redirect:/mandates/203/offers-received/8002?outcome=resent`); `AC4 - a throttled resend comes back with rate-limited`; `AC3 - a resend refused because the offer moved on comes back as resend-changed, a failure as resend-error` (409 `OFFER_EXPIRED` → `resend-changed`; 403 → the bare page; `ResourceAccessException` → `resend-error`); `AC9 - a resend keeps the origin it was opened from` (`back=/#home-offers-title` → `/mandates/203/offers-received/8002?outcome=resent&back=/%23home-offers-title`); `resend needs a signed-in agent` (`redirect:/login`).

- [ ] **Step 3: Failing template tests.** In `ReceivedOfferTemplateTest.kt`: `AC2 - the with-owner alert offers Renvoyer l'e-mail as a POST form` (a `WITH_OWNER` offer with `ownerDeadline`: `[data-received-state] form[data-received-resend-form]`, `method="post"`, action `/mandates/203/offers-received/8002/resend-email`, `button[data-received-resend]` *Renvoyer l'e-mail* `btn--outline`; with `back=/#home-offers-title` the action carries `?back=/%23home-offers-title`); `AC3 - no resend action on a read-only mandate or in the other states` (`ended()` closes the mandate → no resend on the with-owner state; then the active mandate with `WITH_AGENT`, `EXPIRED`, `OWNER_APPROVED` → no resend); `AC2 - AC4 - the resend outcomes are worded without a title` (`?outcome=resent` success, `rate-limited` warning, `resend-changed` warning *Cette offre a changé entre-temps : vérifiez-la avant de recommencer.*, `resend-error` error `role="alert"` *Action impossible pour le moment. Réessayez dans quelques instants.* — all with no `.alert__title`). Update `with the owner the alert keeps no action and there is no relay` to `with the owner the alert keeps no relay and no danger zone` (same assertions: no relay link, no `.btn--danger`, no danger zone); add `assertNull(withOwnerPanel.selectFirst("form[data-received-resend-form]"))` to the closed-mandate read-only test and `assertNull(withOwner.selectFirst("form[data-received-resend-form]"))` to `an admin or observer reads both states without any action`.

- [ ] **Step 4: Implement the view and controller.** `ReceivedOfferView.kt`: add after `transmittable`: `/** Awaiting the owner before his deadline on an active listing mandate: *Renvoyer l'e-mail* (#920). */ val resendable: Boolean = false,`. `ReceivedOfferViews.kt` (`of`): `resendable = actor && !readOnly && offer.status == OfferStatus.WITH_OWNER,` after `transmittable` (with the comment: a late offer reads `EXPIRED` from ndopify-server, so `WITH_OWNER` is before the owner's deadline). `ReceivedOfferController.kt`: import `ErrorCode`; add the constants and texts:

```kotlin
        private const val RESENT = "resent"
        private const val RATE_LIMITED = "rate-limited"
        private const val RESEND_CHANGED = "resend-changed"
        private const val RESEND_ERROR = "resend-error"

        private const val RESENT_TEXT = "Un e-mail a été renvoyé au client."
        private const val RATE_LIMITED_TEXT = "Un e-mail vient d'être envoyé au client. Réessayez dans quelques minutes."
```

  the route (after `transmit`):

```kotlin
    /**
     * Sends the owner the offer's e-mail again while it awaits him (#920): `resent` when it left, `rate-limited`
     * when a send was just made (`OFFER_RATE_LIMITED`), `resend-changed` when the offer moved on, `resend-error` on
     * a failure — none with a flash title, as the approved prototype words them. A 403 / 404 goes back to the page.
     */
    @PostMapping("/mandates/{id}/offers-received/{offerId}/resend-email")
    fun resendEmail(
        @PathVariable id: String,
        @PathVariable offerId: String,
        @RequestParam(required = false) back: String?,
    ): String {
        currentAgent.get() ?: throw SignInRequiredException()
        val mandateId = id.toLongOrNull() ?: return "redirect:/"
        val offer = offerId.toLongOrNull() ?: return "redirect:/mandates/$mandateId"
        val origin = OriginRules.of(back)?.url
        return try {
            offerClient.resendEmail(offer)
            back(mandateId, offer, RESENT, origin)
        } catch (ex: HttpClientErrorException) {
            LOGGER.warn("Offer $offer e-mail not resent: ${ex.statusCode} ${errorCode(ex)}")
            when {
                ex.statusCode.value() in setOf(403, 404) -> back(mandateId, offer, originUrl = origin)
                ex.statusCode.value() == 409 && errorCode(ex) == ErrorCode.OFFER_RATE_LIMITED ->
                    back(mandateId, offer, RATE_LIMITED, origin)
                ex.statusCode.value() == 409 -> back(mandateId, offer, RESEND_CHANGED, origin)
                else -> back(mandateId, offer, RESEND_ERROR, origin)
            }
        } catch (ex: RestClientException) {
            LOGGER.error("Offer $offer e-mail not resent", ex)
            back(mandateId, offer, RESEND_ERROR, origin)
        }
    }
```

  and the wording maps: `outcomeText` adds `RESENT -> RESENT_TEXT`, `RATE_LIMITED -> RATE_LIMITED_TEXT`, `RESEND_CHANGED -> CHANGED_TEXT`, `RESEND_ERROR -> ERROR_TEXT`; `outcomeStyle` adds `RATE_LIMITED, RESEND_CHANGED -> "warning"`, `RESEND_ERROR -> "error"`; `outcomeTitle` stays (no title for the resend outcomes). Name the resend in the class KDoc.

- [ ] **Step 5: Port the with-owner alert.** In `templates/offer/received.html`, inside the `received.state == 'with-owner' and !received.readOnly` alert's content `<div>`, between the `<p>` and the `<dl class="review ...">`, add:

```html
                        <div class="mandate-panel__actions" th:if="${received.resendable}">
                            <form method="post"
                                  th:action="@{|/mandates/${listingMandateId}/offers-received/${received.id}/resend-email${pageQuery}|}"
                                  data-received-resend-form>
                                <button type="submit" class="btn btn--outline" data-received-resend>Renvoyer
                                    l'e-mail</button>
                            </form>
                        </div>
```

  and update the template's header comment (the with-owner alert's *Renvoyer l'e-mail*, none on a read-only mandate).

- [ ] **Step 6: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test`. Expected: `BUILD SUCCESS`. Commit `feat(npc): send the owner's offer e-mail again from the received offer page`.

---

### Task 5: Full verification

- [ ] **Step 1: Server.** `mvn -pl modules/ndopify-server -am verify` (from the repository root; ktlint, all tests with the local MySQL and embedded GreenMail, the JaCoCo gate). Expected: `BUILD SUCCESS`. Commit any formatter changes ktlint requires (`mvn antrun:run@ktlint-format`).
- [ ] **Step 2: Partner Central.** `mvn -pl modules/ndopify-partner-central -am verify` (ktlint, all tests, page-script tests, coverage gate). Expected: `BUILD SUCCESS`. Commit any formatter changes.
- [ ] **Step 3: DTO.** `mvn -pl modules/ndopify-dto -am verify`. Expected: `BUILD SUCCESS`.

## QA

```yaml
- ac: AC1
  type: manual
  title: The Buyer's Agent resends the Buyer's e-mail from the Offer page
  as: busy-agent
  start: "partner-central: /offers/9002"
  steps:
    - Sign in as the busy agent and open the Offer awaiting the Buyer at /offers/9002
    - Read the state panel under the property line
    - Open /offers/9002?outcome=resent and read the top flash
    - Open /offers/9002?outcome=rate-limited and read the top flash
  expect:
    - The panel is titled "Envoyée à votre client" and shows "Renvoyer l'e-mail" as a button under its sentence
    - The page still shows "À signer avant le" the same date as before
    - outcome=resent shows the success flash "Un e-mail a été renvoyé au client."
    - outcome=rate-limited shows the warning flash "Un e-mail vient d'être envoyé au client. Réessayez dans quelques minutes."
  prototype: .bir/stories/920/prototype/offer/show.html
  note: The sandbox mock serves Offer 9002 (awaiting the Buyer, deadline six days after the sandbox starts) but not the resend (it answers 501), so on the sandbox clicking the button answers the generic error flash; on TEST the click sends the Buyer the same e-mail again and lands on outcome=resent (OfferControllerTest AC1 and OfferTemplateTest AC1 pin the redirect and the form).
- ac: AC2
  type: manual
  title: The Listing's Agent resends the Owner's e-mail from the received Offer page
  as: busy-agent
  start: "partner-central: /mandates/<a listing mandate you hold>/offers-received/<an Offer awaiting the Owner before his deadline>"
  steps:
    - Sign in as the busy agent and open the received Offer page of an Offer awaiting the Owner before his deadline on an active listing mandate
    - Read the state panel under the property line
    - Open the same page with ?outcome=resent, then with ?outcome=rate-limited, and read the top flash
  expect:
    - The panel is titled "Chez votre propriétaire" and shows "Renvoyer l'e-mail" as a button under its sentence
    - outcome=resent shows the success flash "Un e-mail a été renvoyé au client." with no title
    - outcome=rate-limited shows the warning flash "Un e-mail vient d'être envoyé au client. Réessayez dans quelques minutes." with no title
    - The page still shows "Réponse attendue avant" the same date as before
  prototype: .bir/stories/920/prototype/offer/received.html
  note: The sandbox mock serves no Offer with the Owner and not the resend (it answers 501), so on the sandbox the page states are pinned by ReceivedOfferTemplateTest AC2 and ReceivedOfferControllerTest AC2; on TEST the Listing's Agent walks the script on an Offer awaiting the Owner before its deadline and receives the Owner's e-mail again with the same link and deadline.
- ac: AC3
  type: covered
  title: Only the side's Agent resends, and only while the Offer waits for that Customer
  note: ResendOfferEmailEndpointTest AC3 pins 403 MANDATE_ACCESS_DENIED for the other side's Agent, another Agent and an Admin, 409 OFFER_NOT_AWAITING_ANSWER for a draft, a with-agent and a received offer awaiting no answer, 409 OFFER_EXPIRED past the buyer's and the owner's deadlines, and 404 for another tenant's offer; OfferTemplateTest AC3 and ReceivedOfferTemplateTest AC3 pin the hidden actions in those states, for an Admin and on a read-only mandate; OfferViewsTest AC1 and ReceivedOfferViewsTest AC2 pin resendable.
- ac: AC4
  type: covered
  title: Renvoyer l'e-mail is throttled per Customer and Offer
  note: ResendOfferEmailEndpointTest AC4 pins the 409 OFFER_RATE_LIMITED inside the 15-minute interval (attempt unchanged, no e-mail), the allowed resend after it and its own window per side; OfferControllerTest AC4 and ReceivedOfferControllerTest AC4 pin the rate-limited outcome; OfferTemplateTest and ReceivedOfferTemplateTest pin the warning flash sentence; OfferEmailServiceTest pins the per-side check.
- ac: AC5
  type: covered
  title: The system retries a failed e-mail automatically while the Offer waits
  note: GenerateOfferEmailRetryJobTest AC5 pins the retry of each tenant's waiting buyer and owner e-mails that never left, the retry interval (an attempt one minute old is kept, one after sixteen minutes is attempted again), the late offer's skip and the bounded batch; OfferEmailServiceTest pins the claim-then-send and the failure left for the next run. No manual step can make the deployed SMTP fail on demand; the PROD 1d interval is application-prod.yml configuration.
- ac: AC6
  type: covered
  title: One e-mail at a time, and no automatic send after it left
  note: OfferEmailRecordServiceTest pins the claim under the Offer lock (a sent time blocks, a recent claim blocks, a crash's claim expires with the interval) and the never-overwritten sent time; GenerateOfferEmailRetryJobTest AC6 and AC8 pin that a recorded e-mail is not sent again on the next run; ResendOfferEmailEndpointTest AC6 pins that the Agent's resend of an e-mail that already left still sends and keeps the deadline.
- ac: AC7
  type: covered
  title: The deadline runs from the first e-mail that leaves
  note: OfferEmailRecordServiceTest pins the anchored deadline and its immutability; ResendOfferEmailEndpointTest AC3 and AC2 pin the anchored buyer and owner deadlines after a late first send (and AC6 the later resend keeping it); GenerateOfferEmailRetryJobTest AC5 pins the same for the retry; SendOfferEndpointTest and TransmitOfferEndpointTest pin the recorded send time and its deadline.
- ac: AC8
  type: covered
  title: Offers already waiting when this ships count as e-mailed
  note: The migration V<n>_0__offer-email-delivery.sql backfills buyer_email_sent_at from sent_at and owner_email_sent_at from transmitted_at, the columns OfferEmailRecordService and the retry query read; GenerateOfferEmailRetryJobTest AC8 and AC5 pin that an offer whose sent time is set is left alone by the retry and its sent time stays, and AC1 and AC2 remain the Agent's way to resend it.
- ac: AC9
  type: covered
  title: Outcomes, no JavaScript, and the rest unchanged
  note: OfferTemplateTest and ReceivedOfferTemplateTest render and post both pages without any script and pin the success, throttle, changed and error flashes (received resend outcomes without a title); OfferControllerTest AC9 and ReceivedOfferControllerTest AC9 pin the origin kept on the redirect and a non-numeric id; the existing OfferTemplateTest, ReceivedOfferTemplateTest, OfferControllerTest, ReceivedOfferControllerTest and OfferFormTemplateTest cases for the other panels, actions, form and e-mails stay green.
```
