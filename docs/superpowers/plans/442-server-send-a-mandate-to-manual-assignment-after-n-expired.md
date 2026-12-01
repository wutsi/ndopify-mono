# Send a Mandate to MANUAL_ASSIGNMENT After N Expired Offers — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Hand a `PENDING_ASSIGNMENT` mandate to a human (`MANUAL_ASSIGNMENT`) once it has `manual-after-expirations` (3) `EXPIRED` offers, with the reason carried by `MandateManualAssignmentEvent` and the dispatch logs.

**Architecture:** One more check in `MandateDispatcher.dispatchResult`, right after the existing `manual-after-days` check (so after the `ALREADY_PENDING` skip and before the night check), counting the mandate's `EXPIRED` assignments with a new derived query. Every dispatch path (creation, decline, expiry, the `dispatch` job, the ops endpoint) already goes through `dispatchResult`, so nothing else is wired. No listener, no DTO, no migration.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA / MySQL 8, JUnit 5 + `kotlin.test`, mockito-kotlin, `TestRestTemplate` endpoint tests.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/442 — the enriched story (the design artifact).

## Out of scope (decided by the product owner, 2026-12-01)

- **No admin notification of any kind** — no Telegram message, no e-mail, no listener for `MandateManualAssignmentEvent`, no message contents. #442 only sets `MANUAL_ASSIGNMENT` with its reason; a later story decides what happens to these mandates. The event's KDoc keeps saying it has no listener yet.
- Notifying the customer; the admin queue UI; re-offering expired agents (#443, which depends on this story).

## Global Constraints

- **Module:** `modules/ndopify-server` only (mandate domain). `ndopify-dto`, `ndopify-web-core` and the web apps are untouched; no release.
- **Config (OPS-19):** `ndopify.mandate.assignment.manual-after-expirations: 3` in `application.yml`, commented like its neighbours; no profile override; no "disabled" value.
- **Order of checks in `dispatchResult`:** `MANDATE_NOT_FOUND` → `NOT_PENDING` → `ALREADY_PENDING` → `OVERDUE_MANUAL` → `MAX_EXPIRATIONS_MANUAL` → `NIGHT` → candidates. `OVERDUE` wins a tie; a `PENDING` offer is never interrupted; the limit applies at night.
- **Count:** per mandate, `AssignmentStatus.EXPIRED` only (whichever agent; `DECLINED` doesn't count); reached when `expired >= manualAfterExpirations`.
- **Enums (API-3 / DATA-3):** `DispatchReason.MAX_EXPIRATIONS_MANUAL` is appended after `NO_CANDIDATE`; the new `ManualAssignmentReason { OVERDUE, MAX_EXPIRATIONS }` is never persisted (event only), so no `EnumConverters` entry.
- **SOC-1 / KISS-1 / YAGNI-1:** no new service, no listener, no notifier, no new status; the check stays in the dispatcher next to the days check.
- **DRY-1:** the limit lives in the config property only; tests pass it through the constructor.
- **TEN-2 / TEN-1:** the count runs through the tenant-filtered `AssignmentRepository`, inside the dispatch's tenant context; no hand-written tenant predicate.
- **OPS-14 / OPS-18:** the new skip logs `>>> Mandate#<id> - NO_OFFER reason=MAX_EXPIRATIONS_MANUAL expired=<n> manual_after_expirations=<limit>` at INFO (not a quiet reason) and `mandate_max_expirations=true` in the KV logger; `ASSIGN_BATCH`'s `skipped` map counts it apart from `OVERDUE_MANUAL`. No personal data in the line (SEC-4 / PRIV-2).
- **TDD-2:** every case is a `MandateDispatcherTest` unit test; the wiring (real query, expiry → re-dispatch) is pinned by endpoint tests. `kotlin.test` assertions, mockito-kotlin.
- **DOC-2 / DOC-3:** the `dispatchResult` / `MandateManualAssignmentEvent` KDoc and `modules/ndopify-server/CLAUDE.md` (*Dispatch*) change in the same PR.

## Review Focus

1. **A `PENDING` offer with 3 earlier expirations.** The mandate is not moved: `ALREADY_PENDING` must still come before the new check. Pinned by Task 1's `max expirations - a pending offer is never interrupted`.
2. **The tie.** A mandate past `manual-after-days` with 3 expirations reports `OVERDUE_MANUAL` / reason `OVERDUE`, published once. Pinned by Task 1's `max expirations - overdue wins a tie`.
3. **DECLINED counted by mistake.** Only `EXPIRED` counts; a `findByMandateAndStatusIn(DECLINED, EXPIRED)` reuse would count declines. Pinned by Task 1 (the stub answers only for `EXPIRED`) and Task 2's fixture (a mandate with 2 EXPIRED + 1 DECLINED is still offered).
4. **The 3rd expiry through the real path.** `POST /v1/assignments/{id}/expire` → `AssignmentClosedEvent` → re-dispatch after commit → `MANUAL_ASSIGNMENT`, no new `PENDING` offer. Pinned by Task 2's expire endpoint test.
5. **Night.** At the limit at night, the mandate moves anyway (the check precedes the night check). Pinned by Task 1's `max expirations - even at night`.

---

### Task 1: The expiration limit in `MandateDispatcher`

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/AssignmentRepository.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/DispatchResult.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/MandateManualAssignmentEvent.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml` (`ndopify.mandate.assignment`, after `manual-after-days`)
- Modify: `modules/ndopify-server/CLAUDE.md` (*Dispatch* paragraph, the `manual-after-days` sentence)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt`

**Interfaces:**
- Produces:
  - `AssignmentRepository.countByMandateAndStatus(mandate: MandateEntity, status: AssignmentStatus): Long`
  - `DispatchReason.MAX_EXPIRATIONS_MANUAL` (appended)
  - `enum class ManualAssignmentReason { OVERDUE, MAX_EXPIRATIONS }` in `MandateManualAssignmentEvent.kt`
  - `data class MandateManualAssignmentEvent(val mandateId: Long, val tenantId: Long, val reason: ManualAssignmentReason)`
  - `MandateDispatcher` constructor parameter `@param:Value("\${ndopify.mandate.assignment.manual-after-expirations}") private val manualAfterExpirations: Long`

- [ ] **Step 1: Write the failing tests** in `MandateDispatcherTest`

  Add `manualAfterExpirations = 3` to `dispatcher(...)`, a helper `expired(n: Long)` that stubs `doReturn(n).whenever(assignmentDao).countByMandateAndStatus(any(), eq(AssignmentStatus.EXPIRED))`, and update the two existing `MandateManualAssignmentEvent(...)` verifications to pass `reason = ManualAssignmentReason.OVERDUE`. New tests, under a `// --- Manual assignment after expired offers` header:

  - `max expirations - handed over to a human`: `expired(3)`, `inCity = listOf(agent(20))` → `dispatch` returns null; the saved mandate is `MANUAL_ASSIGNMENT` with `modifiedAt == now`; `verify(eventPublisher).publishEvent(MandateManualAssignmentEvent(MANDATE_ID, TENANT_ID, ManualAssignmentReason.MAX_EXPIRATIONS))`; `verify(assignmentDao, never()).save(any())`; `verify(agentService, never()).search(any(), any())`.
  - `max expirations - above the limit`: `expired(5)` → `assertEquals(DispatchReason.MAX_EXPIRATIONS_MANUAL, skipped())`.
  - `max expirations - under the limit, still offered`: `expired(2)`, `inCity = listOf(agent(20))` → `assertNotNull(dispatch)`, `verify(mandateDao, never()).save(any())`.
  - `max expirations - declines don't count`: stub `countByMandateAndStatus(any(), eq(AssignmentStatus.DECLINED))` to `3L`, `EXPIRED` to `0L`, `inCity = listOf(agent(20))` → offered.
  - `max expirations - even at night`: `now = time("2026-10-15T23:00")`, `mandate.createdAt = now - HOUR`, `expired(3)` → `skipped() == MAX_EXPIRATIONS_MANUAL`, `verify(mandateDao).save(any())`.
  - `max expirations - a pending offer is never interrupted`: `expired(3)` and `existsByMandateAndStatus(any(), eq(PENDING))` true → `skipped() == ALREADY_PENDING`, `verify(mandateDao, never()).save(any())`.
  - `max expirations - overdue wins a tie`: `createdAt = now - 4 * DAY`, `expired(3)` → `skipped() == OVERDUE_MANUAL`; `verify(eventPublisher).publishEvent(MandateManualAssignmentEvent(MANDATE_ID, TENANT_ID, ManualAssignmentReason.OVERDUE))` and `verify(eventPublisher, times(1)).publishEvent(any<Any>())`.
  - `dispatch result - too many expired offers`: `expired(3)` → the `DispatchResult.Skipped` has `reason == MAX_EXPIRATIONS_MANUAL` and `detail == "expired=3 manual_after_expirations=3"`.

- [ ] **Step 2: Run them to verify they fail**

  Run: `cd modules/ndopify-server && mvn test -Dtest=MandateDispatcherTest`
  Expected: compilation failure (`manualAfterExpirations`, `ManualAssignmentReason`, `countByMandateAndStatus`, `MAX_EXPIRATIONS_MANUAL` unresolved).

- [ ] **Step 3: Implement**

  - `AssignmentRepository`: the derived query `countByMandateAndStatus` (Interfaces).
  - `DispatchResult.kt`: append `MAX_EXPIRATIONS_MANUAL` after `NO_CANDIDATE`.
  - `MandateManualAssignmentEvent.kt`: add `ManualAssignmentReason` and the `reason` field; KDoc: why the mandate was handed over (`OVERDUE`: `manual-after-days` without an agent; `MAX_EXPIRATIONS`: `manual-after-expirations` expired offers), still "no listener yet".
  - `MandateDispatcher`: the new constructor parameter (after `manualAfterDays`); the existing days branch publishes `reason = ManualAssignmentReason.OVERDUE`; right after it, `val expired = assignmentDao.countByMandateAndStatus(mandate, AssignmentStatus.EXPIRED)` and, when `expired >= manualAfterExpirations`, `logger.add("mandate_max_expirations", true)`, the same save (`MANUAL_ASSIGNMENT`, `modifiedAt = now`), publish with `MAX_EXPIRATIONS`, and `return skip(mandateId, DispatchReason.MAX_EXPIRATIONS_MANUAL, "expired=$expired manual_after_expirations=$manualAfterExpirations")`. Comment it in the file's style: offers that keep expiring hand the mandate over sooner than the days limit; checked before the night, never while an offer is pending. Update `dispatch`'s KDoc ("is moved to MANUAL_ASSIGNMENT (too old, or too many expired offers)").
  - `application.yml`: `manual-after-expirations: 3  # After 3 expired offers (any agents), the mandate goes to MANUAL_ASSIGNMENT`.
  - `CLAUDE.md` *Dispatch*: "past `manual-after-days`, or once it has `manual-after-expirations` (3) EXPIRED offers (per mandate, checked before the night, never while an offer is PENDING), it moves the mandate to `MANUAL_ASSIGNMENT` instead (`MandateManualAssignmentEvent` with its `reason`, `OVERDUE` / `MAX_EXPIRATIONS`; no listener yet — the admin follow-up is a later story)".

- [ ] **Step 4: Run the tests to verify they pass**

  Run: `cd modules/ndopify-server && mvn test -Dtest='MandateDispatcherTest,AssignmentServiceTest'`
  Expected: PASS, every existing case unchanged.

- [ ] **Step 5: Commit**

  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server modules/ndopify-server/src/main/resources/application.yml modules/ndopify-server/CLAUDE.md modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt
  git commit -m "feat(server): send a mandate to MANUAL_ASSIGNMENT after 3 expired offers" -m "Refs #442"
  ```

### Task 2: The wiring, through the endpoints

**Files:**
- Modify: `modules/ndopify-server/src/test/resources/db/test/mandate/DispatchMandateEndpoint.sql`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/resources/db/test/mandate/ExpireAssignmentEndpoint.sql`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/ExpireAssignmentEndpointTest.kt`

**Interfaces:**
- Consumes: Task 1's `countByMandateAndStatus` (the real derived query, against MySQL) and the dispatcher check.

- [ ] **Step 1: Write the failing tests**

  - `DispatchMandateEndpoint.sql`: mandate `6` (`PENDING_ASSIGNMENT`, `NOW()`) with 3 `EXPIRED` assignments (agents 20, 30, 20; `expires_at '2020-01-01 00:00:00'`), and mandate `7` (`PENDING_ASSIGNMENT`, `NOW()`) with 2 `EXPIRED` (agent 20) and 1 `DECLINED` (agent 20). Update the fixture's comment line.
  - `DispatchMandateEndpointTest`:
    - `too many expired offers - moved to manual assignment`: `dispatch(6)` → 200, `assignmentId` null, `assignments(6)` are the 3 fixture rows only (no `PENDING`), and `GET /v1/mandates/6` is `MANUAL_ASSIGNMENT`.
    - `expired and declined offers under the limit - offered`: `dispatch(7)` → `assignmentId` not null, offered to agent `30` (20 declined / let it expire), mandate still `PENDING_ASSIGNMENT`.
  - `ExpireAssignmentEndpoint.sql`: mandate `4` (`PENDING_ASSIGNMENT`, `NOW()`) with assignments `4` and `5` `EXPIRED` (agents 30, 20) and `6` `PENDING` (agent 20, `expires_at '2099-01-01 00:00:00'`).
  - `ExpireAssignmentEndpointTest`: `the third expired offer - moved to manual assignment`: `POST /v1/assignments/6/expire`, `awaitAsyncTasks()` → `pending(4)` is empty, `GET /v1/mandates/4` is `MANUAL_ASSIGNMENT`, and no e-mail was sent (`smtp.receivedMessages` empty).

- [ ] **Step 2: Run them**

  Run: `cd modules/ndopify-server && mvn test -Dtest='DispatchMandateEndpointTest,ExpireAssignmentEndpointTest'` (local MySQL running)
  Expected: PASS, including every existing test of both classes (with Task 1's check commented out, the two
  `moved to manual assignment` tests fail — the proof they pin it).

- [ ] **Step 3: Commit**

  ```bash
  git add modules/ndopify-server/src/test
  git commit -m "test(server): pin the expired-offers limit through dispatch and expiry" -m "Refs #442"
  ```

### Task 3: Final verification

- [ ] **Step 1:** `cd modules/ndopify-server && mvn verify` — ktlint, all tests and the JaCoCo gate pass.
- [ ] **Step 2:** `git diff origin/main --stat` lists only the files of Tasks 1–2: no listener, notifier, mailet, botlet, DTO, migration or web app file.
