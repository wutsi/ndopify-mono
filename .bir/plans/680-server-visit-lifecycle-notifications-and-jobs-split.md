# Visit Services Split Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Split `VisitService`'s asynchronous notifications and its sweeps into their own services, leaving `VisitService` the visit lifecycle and reads, with no behaviour change.

**Architecture:** `VisitNotificationService` holds the eight `send*` methods the listener calls; `VisitSweepService` holds the expiry, reminder, no-show and ended-mandate cancellation sweeps the jobs and the mandate listener call. A small `VisitStatuses` object owns the visit status groups the three classes share, mirroring `offer/server/domain/OfferStatuses.kt`. The endpoints keep `VisitService`; only the listener, the mandate listener and `VisitJobs` change their injected type.

**Tech Stack:** Kotlin, Spring Boot, `kotlin.test` + `mockito-kotlin`, Maven (`ndopify-server`, port 8080).

**Spec:** https://github.com/wutsi/ndopify-mono/issues/680 (the enriched story; `UI: no`, no PRD — the epic #661 cites none)

## Global Constraints

- `SOC-1`: one concern per class — the lifecycle/reads, the notifications, the sweeps.
- `SOC-2`: keep the domain layering; endpoints still map to `VisitService`, listeners and jobs call the new services.
- `SOC-4`: every edit stays in `com.wutsi.ndopify.visit` (`modules/ndopify-server`); no other domain changes.
- `DRY-1`: the status groups (`OPEN`, `OPEN_TO_CANCEL`, `ENDED_MANDATE_STATUSES`) have one definition in `VisitStatuses`; the mandate-ended rule is not copied into two services.
- `KISS-1`, `KISS-5`: follow the offer domain's service-per-job pattern; add no abstraction beyond the shared `VisitStatuses`.
- `TDD-2`, `TDD-6`: the existing visit tests are the refactor's proof; their assertions do not change — only the constructed service and the test-class location do.
- `DOC-2`, `DOC-3`: every moved class and method keeps its KDoc; a KDoc that names a moved method is updated in the same task.
- `YAGNI-1`, `YAGNI-2`: move only; delete the emptied methods, their dependencies and their now-unused imports. No new behaviour, field, endpoint or flag.
- `TEN-3`: the listener keeps setting `TenantContext` (and the `KVLoggerThreadLocal`) before calling the service; the jobs keep setting it per tenant.
- `OPS-8`: events keep carrying ids plus `tenantId`, never entities.
- `OPS-14`, `SEC-4`: `KVLogger` lines keep ids, statuses and outcomes, never personal data.
- `PRIV-2`: no new stored personal data.

## Review Focus

1. A notification method copied with a dropped early return (a visit no longer `REQUESTED`, `CONFIRMED`, `COMPLETED`, `CANCELLED` or `NO_SHOW`) sends a stale or duplicate e-mail/Telegram; the per-status notification tests pin every early return.
2. A sweep copied without `update`'s per-visit transaction or its `ObjectOptimisticLockingFailureException` skip overwrites a visit changed meanwhile; the "changed meanwhile" sweep test and `VisitJobsTest` pin it.
3. A listener or job still wired to `VisitService` (a missed injection) fails to compile, but a same-named delegating wrapper left behind would hide the split; the plan removes the methods and greps the call sites.
4. The async thread has no request: if the listener stops setting `TenantContext`/`KVLoggerThreadLocal` around the new service call, the notification reads another tenant or throws; `VisitMandateEventListenerTest` and the endpoint/job integration tests pin the wiring.
5. Stale KDoc and unused imports after the move — `ktlint` fails on neither — are cleaned and grepped in Task 3.

---

## File Structure

**Production (all under `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/`):**

- `domain/VisitStatuses.kt` — new; the status groups shared by the three classes.
- `service/VisitNotificationService.kt` — new; the eight `send*` methods and the co-brokerage cancellation guard.
- `service/VisitSweepService.kt` — new; `expireDue`, `remindDue`, `markAgentNoShows`, `cancelForEndedMandate`, `cancelEndedMandateVisits` plus their private transaction/cancel helpers.
- `service/VisitService.kt` — reduced to the lifecycle (`create`, `createForAgent`, `schedule`, `checkIn`, `noShow`, `checkOut`, `cancel`, `feedback`) and the reads (`findById`, `findCoBrokerageOnListing`, `findCoBrokerageForAgent`, `search`).
- `event/VisitEventListener.kt` — injects `VisitNotificationService`.
- `event/VisitMandateEventListener.kt` — injects `VisitSweepService`.
- `job/VisitJobs.kt` — injects `VisitSweepService`.
- `event/VisitExpiredEvent.kt`, `event/VisitReminderEvent.kt`, `event/VisitNoShowEvent.kt`, `service/VisitCancelledNotifier.kt` — KDoc references updated.

**Tests (all under `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/`):**

- `service/VisitServiceTest.kt` — keeps the lifecycle/read tests.
- `service/VisitNotificationServiceTest.kt` — the notification tests moved from `VisitServiceTest`.
- `service/VisitSweepServiceTest.kt` — the sweep tests moved from `VisitServiceTest`.
- `event/VisitMandateEventListenerTest.kt` — mocks `VisitSweepService`.

`VisitJobsTest`, `RemindVisitsJobTest` and `CancelEndedMandateVisitsJobTest` are unchanged: they autowire `VisitJobs` and assert through the database and GreenMail.

---

### Task 1: `VisitStatuses` and `VisitNotificationService`

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/domain/VisitStatuses.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/service/VisitNotificationService.kt`
- Modify: [VisitService.kt](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/service/VisitService.kt)
- Modify: [VisitEventListener.kt](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/event/VisitEventListener.kt)
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/service/VisitNotificationServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/service/VisitServiceTest.kt`

**Interfaces:**
- Produces `VisitStatuses` in `com.wutsi.ndopify.visit.server.domain`:
  - `val OPEN: Set<VisitStatus>` = `REQUESTED`, `CONFIRMED`, `CHECKED_IN`
  - `val OPEN_TO_CANCEL: Set<VisitStatus>` = `REQUESTED`, `CONFIRMED`
  - `val ENDED_MANDATE_STATUSES: Set<MandateStatus>` = `CLOSED`, `CANCELLED`
- Produces `VisitNotificationService` in `com.wutsi.ndopify.visit.server.service`:
  - constructor `(dao: VisitRepository, customerService: CustomerService, agentService: AgentService, listingService: ListingService, requestedNotifier: VisitRequestedNotifier, feedbackNotifier: VisitFeedbackNotifier, confirmedMailet: VisitConfirmedMailet, completedMailet: VisitCompletedMailet, noShowMailet: VisitNoShowMailet, cancelledNotifier: VisitCancelledNotifier, cancelledMailet: VisitCancelledMailet, reminderMailet: VisitReminderMailet, reminderNotifier: VisitReminderNotifier, expiredMailet: VisitExpiredMailet, coBrokerageVisitNotifier: CoBrokerageVisitNotifier, logger: KVLogger)`
  - `fun sendRequestedNotification(visitId: Long)`, `sendFeedbackNotification(visitId: Long)`, `sendConfirmedEmails(visitId: Long)`, `sendCompletedEmail(visitId: Long)`, `sendNoShowEmails(visitId: Long)`, `sendCancelledNotification(visitId: Long)`, `sendReminderNotifications(visitId: Long)`, `sendExpiredEmails(visitId: Long)` — each `@Transactional` and returning `Unit`, bodies moved verbatim; `private fun notifyListingAgentOfCancellation(visit: VisitEntity, listing: ListingEntity): Boolean` moved verbatim.
- Consumes: the existing mailers, notifiers, `CustomerService`, `AgentService`, `ListingService`, `VisitRepository`, `KVLogger`.

- [ ] **Step 1: Record the baseline**

From the repository root:

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitServiceTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD SUCCESS` — the lifecycle, notification and sweep tests all pass before the refactor.

- [ ] **Step 2: Create `VisitStatuses`**

Create `domain/VisitStatuses.kt` with exactly this content (KDoc included):

```kotlin
package com.wutsi.ndopify.visit.server.domain

import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.visit.dto.VisitStatus

/**
 * The groups of [VisitStatus] the server's rules read, and the mandate statuses that end an agreement: its open
 * visits can't outlive it.
 */
object VisitStatuses {
    /** The statuses in which a match already has a visit: only one at a time. */
    val OPEN = setOf(VisitStatus.REQUESTED, VisitStatus.CONFIRMED, VisitStatus.CHECKED_IN)

    /** The visits an ended mandate makes moot; a CHECKED_IN visit is left alone. */
    val OPEN_TO_CANCEL = setOf(VisitStatus.REQUESTED, VisitStatus.CONFIRMED)

    /** The mandate statuses that end an agreement: its open visits can't outlive it. */
    val ENDED_MANDATE_STATUSES = setOf(MandateStatus.CLOSED, MandateStatus.CANCELLED)
}
```

- [ ] **Step 3: Point `VisitService` at `VisitStatuses`**

In `VisitService.kt`, delete the companion constants `OPEN_STATUSES`, `OPEN_TO_CANCEL` and `ENDED_MANDATE_STATUSES`; keep `LOGGER` for now (Task 2 moves it). Replace each use:

- `dao.existsByMatchIdAndStatusIn(match.id!!, OPEN_STATUSES)` → `VisitStatuses.OPEN` (two places, `create` and `createForAgent`).
- `listing.mandate.status !in ENDED_MANDATE_STATUSES` → `VisitStatuses.ENDED_MANDATE_STATUSES`.
- `dao.findOpenByMandateOrListingMandate(mandateId, OPEN_TO_CANCEL)` → `VisitStatuses.OPEN_TO_CANCEL`.
- `OPEN_TO_CANCEL,` and `ENDED_MANDATE_STATUSES,` in `cancelEndedMandateVisits` → the `VisitStatuses` members.

Add `import com.wutsi.ndopify.visit.server.domain.VisitStatuses`. Update the two `VisitService.OPEN_STATUSES` references in `VisitServiceTest.kt` to `VisitStatuses.OPEN`. Run the baseline command again: expected `BUILD SUCCESS` (the constant moved, behaviour did not).

- [ ] **Step 4: Create `VisitNotificationService` by moving the methods**

Create `service/VisitNotificationService.kt`. Move the following members from `VisitService.kt` verbatim, including their KDocs and annotations (only the receiver changes — they still read `dao.findById` and keep `@Transactional`):

- `sendRequestedNotification`
- `sendFeedbackNotification`
- `sendConfirmedEmails`
- `sendCompletedEmail`
- `sendNoShowEmails`
- `sendCancelledNotification`
- `notifyListingAgentOfCancellation` (private)
- `sendReminderNotifications`
- `sendExpiredEmails`

Class header:

```kotlin
@Service
class VisitNotificationService(
    private val dao: VisitRepository,
    private val customerService: CustomerService,
    private val agentService: AgentService,
    private val listingService: ListingService,
    private val requestedNotifier: VisitRequestedNotifier,
    private val feedbackNotifier: VisitFeedbackNotifier,
    private val confirmedMailet: VisitConfirmedMailet,
    private val completedMailet: VisitCompletedMailet,
    private val noShowMailet: VisitNoShowMailet,
    private val cancelledNotifier: VisitCancelledNotifier,
    private val cancelledMailet: VisitCancelledMailet,
    private val reminderMailet: VisitReminderMailet,
    private val reminderNotifier: VisitReminderNotifier,
    private val expiredMailet: VisitExpiredMailet,
    private val coBrokerageVisitNotifier: CoBrokerageVisitNotifier,
    private val logger: KVLogger,
)
```

Class KDoc:

```kotlin
/**
 * The visit's asynchronous notifications: the e-mails and Telegram messages sent after a visit change is committed.
 * Each method reads the visit again and sends only when it is still in the status the event announced; a visit that
 * moved on is not notified. Called by `VisitEventListener` with `TenantContext` already set.
 */
```

Use `VisitStatuses.ENDED_MANDATE_STATUSES` inside `notifyListingAgentOfCancellation`.

- [ ] **Step 5: Remove the moved code and their dependencies from `VisitService`**

In `VisitService.kt`:

- Delete the nine moved members listed in Step 4.
- Delete the constructor parameters `agentService`, `logger`, `requestedNotifier`, `feedbackNotifier`, `confirmedMailet`, `completedMailet`, `noShowMailet`, `cancelledNotifier`, `cancelledMailet`, `reminderMailet`, `reminderNotifier`, `expiredMailet` and `coBrokerageVisitNotifier` (the lifecycle no longer uses them).
- Delete the now-unused imports: `com.wutsi.ndopify.agent.server.service.AgentService`, `com.wutsi.ndopify.platform.logger.KVLogger`, `com.wutsi.ndopify.visit.server.mail.VisitCancelledMailet`, `VisitCompletedMailet`, `VisitConfirmedMailet`, `VisitExpiredMailet`, `VisitNoShowMailet`, `VisitReminderMailet` (keep the event imports and `LoggerFactory`: the sweeps still publish and log until Task 2).

`VisitService` then keeps: `dao`, `matchDao`, `customerService`, `listingService`, `tenantService`, `codeGenerator`, `eventPublisher`, `tx` (still used by the sweeps until Task 2), `clock` and `policy`.

- [ ] **Step 6: Point `VisitEventListener` at `VisitNotificationService`**

In `VisitEventListener.kt`, change the import from `com.wutsi.ndopify.visit.server.service.VisitService` to `com.wutsi.ndopify.visit.server.service.VisitNotificationService` and the constructor parameter type to `private val service: VisitNotificationService`. The eight handler bodies call the same method names and need no other change.

- [ ] **Step 7: Move the notification tests**

Create `VisitNotificationServiceTest.kt` from these methods in `VisitServiceTest.kt`, copied verbatim except for the constructed service and the mocks they need (the notifications need `dao`, `customerService`, `agentService`, `listingService`, the notifiers/mailers and a `DefaultKVLogger`):

- `requested - the agent is notified`
- `requested - nothing once no longer REQUESTED`
- `requested - nothing for an unknown visit`
- `feedback - the agent is notified`
- `feedback - nothing without an answer`
- `feedback - nothing when not COMPLETED`
- `confirmed - the listing agent is mailed when the visit belongs to another agent`
- `confirmed - an own-inventory visit does not mail the listing agent`
- `reminder - the customer is e-mailed and the agent notified`
- `reminder - nothing once no longer CONFIRMED`
- `reminder - nothing for an unknown visit`
- `reminder - the listing agent is mailed when the visit belongs to another agent`
- `cancelled after confirmed - the listing agent is mailed`
- `cancelled after the listing mandate ended - the listing agent is not mailed`
- `cancelled while requested - the listing agent was never told`
- `customer cancelled - the agent is notified, not e-mailed`
- `agent cancelled - the customer is e-mailed, Telegram is not used`
- `system cancelled - neither side is notified`
- `a visit never scheduled - nobody is notified`
- `customer no-show - the listing agent is mailed`
- `agent no-show, completion and expiry - no listing-agent mail`

Move the shared fixtures (`tenant`, `visit`, `agent20`, `owner`, `coBrokerageListing`, `customer`, the `setUp` stubs they use, `date`) into the new class as needed; do not change an assertion. In `VisitServiceTest.kt`, remove those methods and the notification-only mocks/imports, and construct the remaining `VisitService` with its reduced dependencies.

- [ ] **Step 8: Run the two unit suites**

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VisitServiceTest,VisitNotificationServiceTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD SUCCESS`; every moved assertion passes against `VisitNotificationService`.

- [ ] **Step 9: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/domain/VisitStatuses.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/service/VisitNotificationService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/service/VisitService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/event/VisitEventListener.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/service/VisitNotificationServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/service/VisitServiceTest.kt
git commit -m "refactor(server): move the visit notifications into VisitNotificationService"
```

---

### Task 2: `VisitSweepService`

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/service/VisitSweepService.kt`
- Modify: [VisitService.kt](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/service/VisitService.kt)
- Modify: [VisitJobs.kt](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/job/VisitJobs.kt)
- Modify: [VisitMandateEventListener.kt](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/event/VisitMandateEventListener.kt)
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/service/VisitSweepServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/service/VisitServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/event/VisitMandateEventListenerTest.kt`

**Interfaces:**
- Produces `VisitSweepService` in `com.wutsi.ndopify.visit.server.service`:
  - constructor `(dao: VisitRepository, eventPublisher: ApplicationEventPublisher, tx: TransactionTemplate, clock: Clock, policy: VisitPolicyProperties)`, with `@EnableConfigurationProperties(VisitPolicyProperties::class)` (the property is also enabled on `VisitService`; registering it twice is idempotent, as `AgentTelegramProperties` already is).
  - `fun expireDue(): Int`, `fun remindDue(): Int`, `fun markAgentNoShows(): Int`, `fun cancelForEndedMandate(mandateId: Long): Int`, `fun cancelEndedMandateVisits(limit: Int): Int` — bodies moved verbatim; `private fun update(...)`, `private fun cancel(...)` and the `LOGGER` companion moved verbatim.
- Consumes: `VisitStatuses.OPEN_TO_CANCEL`, `VisitStatuses.ENDED_MANDATE_STATUSES`.
- `VisitJobs` and `VisitMandateEventListener` consume `VisitSweepService`.

- [ ] **Step 1: Create `VisitSweepService`**

Create `service/VisitSweepService.kt`. Move from `VisitService.kt` verbatim: `expireDue`, `remindDue`, `markAgentNoShows`, `cancelForEndedMandate`, `cancelEndedMandateVisits`, the private `update(visit, block)` and `cancel(visits)` helpers, and the `LOGGER` companion. Use `VisitStatuses.OPEN_TO_CANCEL` / `VisitStatuses.ENDED_MANDATE_STATUSES`. Keep the KDocs exactly as they are.

Class header:

```kotlin
@Service
@EnableConfigurationProperties(VisitPolicyProperties::class)
class VisitSweepService(
    private val dao: VisitRepository,
    private val eventPublisher: ApplicationEventPublisher,
    private val tx: TransactionTemplate,
    private val clock: Clock,
    private val policy: VisitPolicyProperties,
)
```

Class KDoc:

```kotlin
/**
 * The visit sweeps: the visits a delay or an ended mandate makes moot. Called by `VisitJobs` (after `TenantContext`
 * is set) and by `VisitMandateEventListener`; each visit is written in its own transaction, so a visit changed
 * meanwhile is skipped and never overwritten.
 */
```

- [ ] **Step 2: Remove the sweep code from `VisitService`**

Delete the moved members from `VisitService.kt`. Keep the constructor parameter `policy` (`create`, `schedule`, `checkIn`, `noShow` and `checkOut` read it) and delete `tx` (only `update` used it). Delete the imports `org.slf4j.LoggerFactory`, `org.springframework.orm.ObjectOptimisticLockingFailureException`, `org.springframework.transaction.support.TransactionTemplate`, and the event imports `VisitExpiredEvent` and `VisitReminderEvent` (only the sweeps published them). Keep `@EnableConfigurationProperties(VisitPolicyProperties::class)` on `VisitService`.

- [ ] **Step 3: Point `VisitJobs` and `VisitMandateEventListener` at `VisitSweepService`**

In `VisitJobs.kt`, change the import and constructor parameter type to `VisitSweepService`; the four jobs call the same method names.
In `VisitMandateEventListener.kt`, change the import and constructor parameter type to `VisitSweepService`; the handler calls `cancelForEndedMandate` unchanged.

- [ ] **Step 4: Move the sweep tests and the listener test**

Create `VisitSweepServiceTest.kt` from these methods in `VisitServiceTest.kt`, copied verbatim except for the constructed service and its dependencies (`dao`, `eventPublisher`, `TransactionTemplate`, `clock`, `VisitPolicyProperties()`); keep the `transactionManager.getTransaction` stub and the `saved()` helper:

- `expire the requests at least 48h old whose slot passed`
- `a visit changed meanwhile is skipped when expiring`
- `remind the confirmed visits starting within 24h, once`
- `a missing check-in 4h later is the agent's no-show`
- `an ended mandate cancels the open visits the query returns`
- `the catch-up sweep cancels the open visits of ended mandates`

In `VisitMandateEventListenerTest.kt`, replace `mock<VisitService>()` with `mock<VisitSweepService>()` and update the import; the assertions stay.

In `VisitServiceTest.kt`, remove the moved methods and the now-unused `transactionManager`, `tx` and the fixture stubs the sweeps used, leaving only the lifecycle/read fixtures.

- [ ] **Step 5: Run the unit suites plus the listener test**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='VisitServiceTest,VisitNotificationServiceTest,VisitSweepServiceTest,VisitMandateEventListenerTest' \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD SUCCESS`.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/service/VisitSweepService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/service/VisitService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/job/VisitJobs.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/event/VisitMandateEventListener.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/service/VisitSweepServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/service/VisitServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/event/VisitMandateEventListenerTest.kt
git commit -m "refactor(server): move the visit sweeps into VisitSweepService"
```

---

### Task 3: KDoc, imports and full verification

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/event/VisitExpiredEvent.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/event/VisitReminderEvent.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/event/VisitNoShowEvent.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/service/VisitCancelledNotifier.kt`
- Modify: the three services and the two test files for unused imports

- [ ] **Step 1: Update the KDoc references**

- `VisitExpiredEvent.kt`: `VisitService.expireDue` → `VisitSweepService.expireDue`.
- `VisitReminderEvent.kt`: `VisitService.remindDue` → `VisitSweepService.remindDue`.
- `VisitNoShowEvent.kt`: "Published by `VisitService.noShow` / `markAgentNoShows`" → "Published by `VisitService.noShow` / `VisitSweepService.markAgentNoShows`".
- `VisitCancelledNotifier.kt`: "the caller (`VisitService`) routes" → "the caller (`VisitNotificationService`) routes".

Verify no stale reference remains:

```bash
grep -rnE 'VisitService\.(expireDue|remindDue|markAgentNoShows|cancelForEndedMandate|cancelEndedMandateVisits|send[A-Z])' \
  modules/ndopify-server/src
```

Expected: no output.

- [ ] **Step 2: Remove the unused imports (ktlint does not report them)**

In `VisitService.kt`, confirm these imports are gone (remove any left): `AgentService`, `KVLogger`, every `visit.server.mail.*` import, `LoggerFactory`, `ObjectOptimisticLockingFailureException`, `TransactionTemplate`, `VisitExpiredEvent`, `VisitReminderEvent`. Also grep the three service files and the three visit test files for an import whose symbol no longer appears in the file, and remove it:

```bash
grep -rn '^import ' modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/service/VisitService.kt
```

- [ ] **Step 3: Compile**

```bash
mvn -Pfast -pl modules/ndopify-server -am test-compile
```

Expected: `BUILD SUCCESS` (ktlint runs on `validate`; a formatting violation fails here).

- [ ] **Step 4: Run the whole server suite, coverage gate included**

```bash
mvn -pl modules/ndopify-server -am verify
```

Expected: `BUILD SUCCESS` — this needs the local MySQL (root, no password) and SMTP on `localhost:1025` the server's endpoint tests use; `VisitJobsTest`, `RemindVisitsJobTest` and `CancelEndedMandateVisitsJobTest` pass unchanged, and JaCoCo stays above the gate.

- [ ] **Step 5: Commit**

```bash
git add -u modules/ndopify-server/src
git commit -m "docs(server): point the visit KDoc at the split services"
```

---

## Self-Review

**Spec coverage:** criterion 1 (API unchanged) is proven by the untouched endpoint integration tests and `VisitServiceTest`'s lifecycle tests; criterion 2 by the moved `VisitNotificationService` tests; criterion 3 by the moved sweep tests plus the unchanged job tests; criteria 4–5 by the class/file split and the moved tests; criterion 6 by Task 3's KDoc and import checks. `UI: no`, so no prototype step.

**Step scan:** each step names its file, its exact members and a checkable result; the moved bodies are referenced by name and "verbatim" rather than transcribed, which is unambiguous because the source file is named.

**Type consistency:** the `VisitStatuses` members are used with the same names in all three tasks; `VisitNotificationService`'s eight method names are the ones `VisitEventListener` already calls; `VisitSweepService`'s five method names are the ones `VisitJobs` and `VisitMandateEventListener` already call.

**Review Focus:** every line has the test that pins it (per-status notification tests, the "changed meanwhile" sweep test, the unchanged job integration tests, the listener test, Task 3's grep).
