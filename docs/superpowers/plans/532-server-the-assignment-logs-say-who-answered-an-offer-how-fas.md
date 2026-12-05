# Assignment answer logs Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** After a mandate is offered, the server logs show who answered, how fast, why an answer was refused, which
channel delivered the offer, and how the mandate was finally assigned.

**Architecture:** One small helper, `AssignmentLog`, formats the dispatcher-style line
`>>> Mandate#<m> Assignment#<a> - <EVENT> k=v ...` at INFO or DEBUG, and copies the fields to the injected `KVLogger`.
`AssignmentService` and `AssignmentOfferNotifier` call it. `TelegramAssignmentCallbackHandler` logs its own one-line
outcome. `AssignmentClosedEvent` carries the closed status, so the re-dispatch listener can log it. No schema change,
no DTO change, no API change.

**Tech Stack:** Kotlin, Spring Boot, SLF4J/Logback, `platform/logger` (`KVLogger`, `DynamicKVLogger`), JUnit +
`kotlin.test` + mockito-kotlin, Logback `ListAppender` for log assertions (as in `MandateDispatcherTest.captureLog`).

**Spec:** issue #532 (the story body: *Context*, *Acceptance criteria* 1–9, *Risks*, *Assumptions*, *Not in this
story*).

## Global Constraints

- Module: `modules/ndopify-server` only. `Shared code: none`: no `ndopify-dto` or `ndopify-web-core` change, no
  migration, no API status or error code change.
- Line format: `>>> Mandate#<mandateId> Assignment#<assignmentId> - <EVENT> key=value ...`, and for the mandate-level
  line `>>> Mandate#<mandateId> - ASSIGNED ...`. Keys are snake_case. Outcomes are INFO. `NOTIFY_SKIPPED` and the
  Telegram "nothing to do" lines are DEBUG.
- Minutes are wall-clock whole minutes, floored, and never negative (`overdue_minutes` is 0 when forced early).
- `attempt` = number of the mandate's assignments with `id <= ` this one.
- PRIV-13 / PRIV-2: ids, statuses, counts, scores and minutes only. No name, e-mail, phone, Telegram chat id, bot
  token or message text on any new line or `KVLogger` key.
- TEN-2 / TRUST: a 403 `ASSIGNMENT_ACCESS_DENIED` logs nothing about the assignment. The ownership check runs before
  any assignment field reaches a log line or the `KVLogger`.
- OPS-14 / OPS-18: one event per line, scoped by mandate and assignment ids. Each new outcome gets its line in the
  same task as the code path.
- `KVLogger` keys are appended, not overwritten (`DefaultKVLogger`): a key is added once per logger. The Telegram
  handler adds only `telegram_action` / `telegram_outcome`. The batch expiry (`expireDue`) adds no per-offer keys to
  the job's logger.
- SOC-1 / SOC-2: formatting lives in `AssignmentLog`, the decisions (what to log and when) stay in the service, the
  notifier and the handler. DRY-1: the line format is written once, in `AssignmentLog`. KISS-1 / YAGNI-1: no metrics,
  no new column, no `source` on `ASSIGNED` (out of scope). TDD-2: tests assert the emitted lines and `KVLogger`
  calls, not private methods. TDD-3: `kotlin.test` assertions, mockito-kotlin. DOC-2 / DOC-3: KDoc on the new class
  and the changed public methods, and the server `CLAUDE.md` *Dispatch* paragraph updated in the last task.

## Review Focus

- **The 403 path leaks the offer.** `accept()` calls `findById` first; nothing may log there. Pin: Task 3's test
  `another agent's offer logs no ANSWER_REFUSED and no assignment field`.
- **Duplicate `KVLogger` keys on the Telegram path.** The service and the handler share the request logger. Pin:
  Task 5's test verifies that the handler never calls `kvLogger.add("agent_id", …)` or `add("assignment_id", …)`.
- **The chat id reaching a log.** The handler holds `chatId` next to the logger. Pin: Task 5's test asserts no captured
  line contains the chat id value.
- **`attempt` / counts read before the save.** `agent_expired_on_mandate` and `ASSIGNED`'s `declined` / `expired`
  must count after the transition is saved, so the closed offer is included. Pin: Task 4's test expires the 2nd offer
  of an agent that already had one EXPIRED, and expects `agent_expired_on_mandate=2`.
- **`overdue_minutes` negative on a forced early expiry.** Pin: Task 4's test `forced expiry before the TTL logs
  overdue_minutes=0`.

---

### Task 1: The closed event carries its status, and the re-dispatch logs it (AC 8)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentClosedEvent.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/AssignmentEventListener.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentService.kt` (`close`)
- Test: `.../event/AssignmentEventListenerTest.kt`, `.../service/AssignmentServiceTest.kt`

**Interfaces:**
- Produces: `data class AssignmentClosedEvent(val assignmentId: Long, val mandateId: Long, val tenantId: Long, val status: AssignmentStatus)`.

- [ ] **Step 1: Failing tests.** In `AssignmentEventListenerTest`, give the listener's thread logger a spy (or read the
  `DefaultKVLogger` set in `KVLoggerThreadLocal` through a test `Logger`), then
  `onAssignmentClosed - logs closed_status next to new_assignment_id`: the event has `status = DECLINED`, and the
  emitted KV line contains `closed_status=DECLINED` and `new_assignment_id=<id>`. Same for `EXPIRED`. In
  `AssignmentServiceTest`, update the existing `publishEvent(AssignmentClosedEvent(...))` verifications to carry
  `status = AssignmentStatus.DECLINED` / `EXPIRED`.
- [ ] **Step 2:** Run `mvn test -Dtest='AssignmentEventListenerTest,AssignmentServiceTest'` and confirm they fail.
- [ ] **Step 3:** Add `status` to the event (KDoc: DECLINED or EXPIRED), set it in `AssignmentService.close`, and
  `logger.add("closed_status", event.status)` in `onAssignmentClosed` after `mandate_id`. `dispatch_reason` already
  comes from `MandateDispatcher.skip`, so nothing changes there.
- [ ] **Step 4:** Run the tests again and confirm they pass.
- [ ] **Step 5:** Commit: `feat(server): log the closed status on an assignment's re-dispatch`.

### Task 2: `AssignmentLog`, plus the ACCEPTED, DECLINED and ASSIGNED lines (AC 1, 2, 9)

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AssignmentLog.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AnswerChannel.kt`
- Modify: `.../service/AssignmentService.kt`, `.../dao/AssignmentRepository.kt`,
  `.../bot/TelegramAssignmentCallbackHandler.kt` (call sites only)
- Test: `.../service/AssignmentLogTest.kt`, `.../service/AssignmentServiceTest.kt`,
  `.../bot/TelegramAssignmentCallbackHandlerTest.kt` (signatures only), `AcceptAssignmentEndpointTest` /
  `DeclineAssignmentEndpointTest` unchanged and still green

**Interfaces:**
- Produces:
  - `enum class AnswerChannel { API, TELEGRAM }`. It is logged as `name.lowercase()`.
  - `@Component class AssignmentLog(private val kvLogger: KVLogger)` with
    `fun info(assignment: AssignmentEntity, event: String, fields: Map<String, Any?>, kv: Boolean = true)`,
    `fun debug(assignment: AssignmentEntity, event: String, fields: Map<String, Any?>)`, and
    `fun infoMandate(mandate: MandateEntity, event: String, fields: Map<String, Any?>, kvExcept: Set<String> = emptySet())`.
    `info` and `infoMandate` write the line (fields in map order, null values skipped) on `AssignmentLog`'s SLF4J
    logger. They also call `kvLogger.add(key, value)` for each field: for `info`, only when `kv` is true; for
    `infoMandate`, for every field except the keys in `kvExcept`.
    `debug` never touches the `KVLogger`. `AssignmentLog` never adds the ids itself: callers add `assignment_id` /
    `mandate_id` where the thread's logger does not already have them.
  - `AssignmentService.acceptForAgent(agentId: Long, id: Long, channel: AnswerChannel): AssignmentEntity` and
    `declineForAgent(agentId: Long, id: Long, channel: AnswerChannel): AssignmentEntity`. `accept` / `decline` pass
    `API`, and the handler passes `TELEGRAM`.
  - `AssignmentRepository.countByMandateAndIdLessThanEqual(mandate: MandateEntity, id: Long): Long` and
    `countByMandate(mandate: MandateEntity): Long`.

- [ ] **Step 1: Failing tests.**
  - `AssignmentLogTest` (ListAppender on `AssignmentLog`, mock `KVLogger`): `info writes the dispatcher format` →
    the line is `>>> Mandate#10 Assignment#1 - ACCEPTED agent_id=20 channel=api`, and `kvLogger.add("agent_id", 20L)`
    and `add("channel", "api")` are called. `info with kv=false leaves the KVLogger alone`. `debug logs at DEBUG
    only` (set the Logback logger level to DEBUG in the test). `infoMandate writes >>> Mandate#10 - ASSIGNED …`.
  - `AssignmentServiceTest` (a real `AssignmentLog` over a mock `KVLogger`, ListAppender on `AssignmentLog`). The
    clock is fixed at offer `createdAt` + 7 min 59 s, and the mandate's `createdAt` is 95 min earlier. The repository
    stubs give attempt=2, offers=2, declined=1, expired=0:
    - `acceptForAgent - logs ACCEPTED with channel, attempt, score and response_minutes`: the line is
      `>>> Mandate#10 Assignment#1 - ACCEPTED agent_id=20 channel=telegram attempt=2 score=0.75 response_minutes=7`.
      `kvLogger.add` is called with `assignment_id=1`, `mandate_id=10`, `agent_id=20`, `assignment_status=ACCEPTED`,
      `response_minutes=7`.
    - `acceptForAgent - logs ASSIGNED with the mandate's offer counts`:
      `>>> Mandate#10 - ASSIGNED agent_id=20 offers=2 declined=1 expired=0 time_to_assign_minutes=95`.
    - `declineForAgent - logs DECLINED without score`:
      `… - DECLINED agent_id=20 channel=api attempt=2 response_minutes=7`.
- [ ] **Step 2:** Run `mvn test -Dtest='AssignmentLogTest,AssignmentServiceTest'` and confirm they fail.
- [ ] **Step 3: Implement.** Add `AssignmentLog` and `AnswerChannel` (KDoc on both). Inject `AssignmentLog` into
  `AssignmentService`. After each save, add `assignment_id`, `mandate_id` and `assignment_status` to the `KVLogger`
  once (the request thread does not have them yet). Then log `ACCEPTED` / `DECLINED` with `agent_id`, `channel`,
  `attempt`, `score` (ACCEPTED only) and `response_minutes`, all through `AssignmentLog.info`. On accept, also log
  `ASSIGNED` through `infoMandate` with `agent_id`, `offers` (`countByMandate`), `declined` and `expired` (the
  existing `countByMandateAndStatus`) and `time_to_assign_minutes`, with `kvExcept = setOf("agent_id")` because
  ACCEPTED has already added `agent_id` to the KV. Keep a single `minutesSince(from: Date, now: Date): Long` private helper (floor, `coerceAtLeast(0)`).
  Update the two handler call sites to pass `AnswerChannel.TELEGRAM`. Update the existing tests' stubs and
  verifications to the 3-argument signatures.
- [ ] **Step 4:** Run `mvn test -Dtest='AssignmentLogTest,AssignmentServiceTest,TelegramAssignmentCallbackHandlerTest,AcceptAssignmentEndpointTest,DeclineAssignmentEndpointTest'`
  and confirm they pass.
- [ ] **Step 5:** Commit: `feat(server): log who accepted or declined an offer, and how fast`.

### Task 3: ANSWER_REFUSED, with its reason (AC 4)

**Files:**
- Modify: `.../service/AssignmentService.kt` (`findPendingForAgent`, `ensurePending`, the mandate-status check of
  `acceptForAgent`)
- Test: `.../service/AssignmentServiceTest.kt`

**Interfaces:**
- Consumes: `AssignmentLog.info` (Task 2).
- Produces: the reason strings `LATE`, `ALREADY_<AssignmentStatus>` and `MANDATE_<MandateStatus>`. No public change.

- [ ] **Step 1: Failing tests** (each still asserts the `ConflictException` with `ASSIGNMENT_NOT_PENDING`):
  - `an answer past the TTL logs ANSWER_REFUSED reason=LATE`: the line is
    `>>> Mandate#10 Assignment#1 - ANSWER_REFUSED agent_id=20 reason=LATE`.
  - `an answer to a declined offer logs reason=ALREADY_DECLINED`. The offer is also past its TTL, so this pins that
    the status wins over the TTL.
  - `accepting an offer whose mandate is cancelled logs reason=MANDATE_CANCELLED`.
  - `another agent's offer logs no ANSWER_REFUSED and no assignment field`: `ForbiddenException`, no captured line,
    `verifyNoInteractions(kvLogger)`.
  - `a forced expiry of a non-pending offer logs no ANSWER_REFUSED`.
- [ ] **Step 2:** Run `mvn test -Dtest=AssignmentServiceTest` and confirm they fail.
- [ ] **Step 3: Implement.** Have `ensurePending` compute the reason (`ALREADY_<status>` first, then `LATE`). Only
  the answer path (`findPendingForAgent`, after the ownership check) and the mandate check in `acceptForAgent` log
  `ANSWER_REFUSED`, through `AssignmentLog.info` with `agent_id` and `reason`, before they throw. `expire` keeps
  calling `ensurePending(..., ignoreTtl = true)` without logging. The refusal adds `reason` to the KV, because it
  goes through `info`.
- [ ] **Step 4:** Run `mvn test -Dtest='AssignmentServiceTest,AcceptAssignmentEndpointTest,DeclineAssignmentEndpointTest'`
  and confirm they pass.
- [ ] **Step 5:** Commit: `feat(server): log why an offer's answer is refused`.

### Task 4: EXPIRED per offer (AC 3)

**Files:**
- Modify: `.../service/AssignmentService.kt` (`expire`, `expireDue`, `close`), `.../dao/AssignmentRepository.kt`
- Test: `.../service/AssignmentServiceTest.kt`, `ExpireAssignmentEndpointTest` still green

**Interfaces:**
- Consumes: `AssignmentLog.info` (Task 2). It uses the existing
  `countByMandateAndIdLessThanEqual` (Task 2) and adds
  `AssignmentRepository.countByMandateAndAgentIdAndStatus(mandate: MandateEntity, agentId: Long, status: AssignmentStatus): Long`.

- [ ] **Step 1: Failing tests:**
  - `expireDue - logs EXPIRED per offer with overdue_minutes and agent_expired_on_mandate`. Two offers are due 12 and
    3 minutes ago. Each yields `>>> Mandate#… Assignment#… - EXPIRED agent_id=… attempt=… overdue_minutes=12|3
    agent_expired_on_mandate=2`, and the count stub is called after the save (use an `inOrder` verification).
    `ASSIGN_EXPIRE_SUMMARY` is unchanged, and no per-offer key is added to the `KVLogger`.
  - `forced expiry before the TTL logs overdue_minutes=0`, and it adds `assignment_id`, `mandate_id`,
    `assignment_status=EXPIRED` and the line's fields to the `KVLogger`.
  - `a failing expiry logs no EXPIRED line` (the existing `doThrow` case).
- [ ] **Step 2:** Run `mvn test -Dtest=AssignmentServiceTest` and confirm they fail.
- [ ] **Step 3: Implement.** After the EXPIRED save in `close`, log `EXPIRED` with `agent_id`, `attempt`,
  `overdue_minutes` (`minutesSince(expiresAt, now)`) and `agent_expired_on_mandate`. Pass `kv = false` from
  `expireDue` and `kv = true` from `expire`, through a `close` parameter. `expire` also adds the 3 ids/status keys.
- [ ] **Step 4:** Run `mvn test -Dtest='AssignmentServiceTest,ExpireAssignmentEndpointTest'` and confirm they pass.
- [ ] **Step 5:** Commit: `feat(server): log each expired offer and how overdue it was`.

### Task 5: OFFER_SENT, NOTIFY_SKIPPED and the Telegram callback outcome (AC 5, 6, 7)

**Files:**
- Modify: `.../service/AssignmentOfferNotifier.kt`, `.../service/AssignmentService.kt` (`sendOfferNotification`,
  `sendAssignedEmail`), `.../bot/TelegramAssignmentCallbackHandler.kt`
- Test: `.../service/AssignmentOfferNotifierTest.kt`, `.../service/AssignmentServiceTest.kt`,
  `.../bot/TelegramAssignmentCallbackHandlerTest.kt`

**Interfaces:**
- Consumes: `AssignmentLog` (Task 2), `AnswerChannel` (Task 2).
- Produces: `AssignmentOfferNotifier(botlet, mailet, telegramService, log: AssignmentLog)`, and
  `TelegramAssignmentCallbackHandler(..., kvLogger: KVLogger)`.

- [ ] **Step 1: Failing tests:**
  - Notifier: `an unlinked agent logs OFFER_SENT channel=email`, `a linked agent logs channel=telegram`, and `a
    failed Telegram send logs channel=email_fallback` (the existing WARN stays). The line is
    `>>> Mandate#10 Assignment#1 - OFFER_SENT agent_id=20 channel=…`, and `kvLogger.add("channel", …)` is called but
    `assignment_id` is not (the listener already adds it).
  - Service: `sendOfferNotification - a non-pending offer logs NOTIFY_SKIPPED at DEBUG` →
    `… - NOTIFY_SKIPPED status=ACCEPTED`. Same for `sendAssignedEmail` with `status=DECLINED`. Neither adds anything
    to the `KVLogger`.
  - Handler (ListAppender on the handler's logger, mock `KVLogger`): one INFO line
    `>>> Assignment#99 - TELEGRAM_CALLBACK action=ACCEPT agent_id=20 outcome=ACCEPTED`. Then `outcome=DECLINED`,
    `outcome=UNAVAILABLE` (ConflictException), `outcome=REFUSED:ASSIGNMENT_ACCESS_DENIED` (ForbiddenException) and
    `outcome=FAILED` (RuntimeException). `kvLogger.add` is called only with `telegram_action` and `telegram_outcome`.
    `unparseable data logs DEBUG and calls nothing` and `a chat without a link logs DEBUG`. Every case asserts that
    no captured line contains the chat id (ex: `"123456789"`).
- [ ] **Step 2:** Run `mvn test -Dtest='AssignmentOfferNotifierTest,AssignmentServiceTest,TelegramAssignmentCallbackHandlerTest'`
  and confirm they fail.
- [ ] **Step 3: Implement.** In the notifier, log `OFFER_SENT` through `AssignmentLog.info` after the successful send
  of each branch. In the service, replace the two silent `return`s with `AssignmentLog.debug(assignment,
  "NOTIFY_SKIPPED", mapOf("status" to assignment.status))`. In the handler, track `outcome` next to `toast` and log
  it in `finally`, only once `call` and `link` are known. The handler's own line keeps the
  `>>> Assignment#<id> - TELEGRAM_CALLBACK` shape, because the mandate is unknown on a refusal. Before it returns,
  it logs the DEBUG lines `TELEGRAM_CALLBACK_IGNORED reason=UNPARSEABLE|NO_CHAT|NO_LINK`. Update the KDoc of all
  three classes.
- [ ] **Step 4:** Run the same tests again and confirm they pass.
- [ ] **Step 5:** Commit: `feat(server): log the offer's channel and the Telegram tap's outcome`.

### Task 6: Document the lines, and verify the module

**Files:**
- Modify: `modules/ndopify-server/CLAUDE.md` (the *Dispatch* paragraph of the mandate domain)

- [ ] **Step 1:** Add one sentence to *Dispatch*. It names the answer and delivery lines (`ACCEPTED`, `DECLINED`,
  `EXPIRED`, `ANSWER_REFUSED`, `OFFER_SENT`, `NOTIFY_SKIPPED`, `ASSIGNED`, `TELEGRAM_CALLBACK`), points at
  `AssignmentLog` for their format, and says they carry ids only (DOC-3).
- [ ] **Step 2:** Run `cd modules/ndopify-server && mvn verify` (it needs the local MySQL). Expected: BUILD SUCCESS,
  with ktlint clean and coverage over the module threshold.
- [ ] **Step 3:** Commit: `docs(server): list the assignment log lines`.
