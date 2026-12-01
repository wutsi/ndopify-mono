# Re-offer a Mandate to Agents Whose Offer Expired — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** When nobody new is left for a `PENDING_ASSIGNMENT` mandate, offer it once more to the agent whose offer on it expired most recently, instead of letting it wait for `manual-after-days`.

**Architecture:** A fallback pass at the end of `MandateDispatcher.dispatchResult`, run only when the first pass (origin agent + ranking) finds nobody. The existing `findByMandateAndStatusIn(DECLINED, EXPIRED)` read is split into declined agents (always out) and expired assignments per agent (out of the first pass; the fallback's pool). The fallback looks its agents up by id, applies the same hard filters and caps, and offers the first one by most recent expiry. The offer itself (save, `markAssigned`, `AssignmentCreatedEvent`) is the existing code path, now tagged with its source.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA / MySQL 8, JUnit 5 + `kotlin.test`, mockito-kotlin, `TestRestTemplate` endpoint tests.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/443 — the enriched story (the design artifact).

**Builds on #442** (`docs/superpowers/plans/442-server-send-a-mandate-to-manual-assignment-after-n-expired.md`): start from `main` once #442 is merged. Its `manualAfterExpirations` constructor parameter, `countByMandateAndStatus` query and `MAX_EXPIRATIONS_MANUAL` check are there; this plan doesn't touch them.

## Global Constraints

- **Module:** `modules/ndopify-server` only (mandate domain). No DTO, `ndopify-web-core`, endpoint, migration or web app change; no release.
- **Config (OPS-19):** under `ndopify.mandate.assignment` in `application.yml`, commented like its neighbours:
  `expired-fallback.enabled: true` and `expired-fallback.max-reoffers: 1`. No profile override (`qa` inherits `true`).
- **OPS-22:** the `enabled` KDoc / yml comment names its removal condition — "remove once the post-launch numbers (`source=fallback_expired` offers and their acceptance) decide whether the fallback stays".
- **Order in `dispatchResult`:** `MANDATE_NOT_FOUND` → `NOT_PENDING` → `ALREADY_PENDING` → `OVERDUE_MANUAL` → `MAX_EXPIRATIONS_MANUAL` → `NIGHT` → first pass → fallback → `NO_CANDIDATE`. The fallback never runs when the first pass has a candidate.
- **Fallback pool:** agents with ≥ 1 `EXPIRED` assignment on the mandate, no `DECLINED` one, and `expiredCount <= maxReoffers`. Ordered by their latest `EXPIRED` assignment's `modifiedAt`, most recent first; the first that passes verified + the mandate's city (search by `ids`), not-the-customer, `max-load` and `max-pending` is offered. No scoring decides between them (the score is still computed by `score()` and stored on the assignment).
- **Enums (API-3):** `CandidateRuleOut` is in-memory only (logs, diagnostics, tests): `DECLINED_OR_EXPIRED` is renamed `DECLINED` in place; `EXPIRED` and `MAX_REOFFERS` are appended after `MAX_PENDING`. New `enum class OfferSource { PRIMARY, FALLBACK_EXPIRED }`, logged lowercase. Neither is persisted, so no `EnumConverters` entry.
- **First-pass rule-outs:** DECLINED wins over EXPIRED; an expired agent within `max-reoffers` reports `EXPIRED`, beyond it `MAX_REOFFERS`; with the fallback disabled, every expired agent reports `EXPIRED`.
- **SOC-1 / KISS-1 / YAGNI-1:** no new service or class; the fallback is one private function of `MandateDispatcher` next to `preferredCandidate`. No `ASSIGN_BATCH` change, no new notification, no new message wording.
- **DRY-1:** `enabled` and `max-reoffers` live in the config only; tests pass them through the constructor. The offer is saved by the one existing code path, never a second copy.
- **TEN-1 / TEN-2:** every read goes through the tenant-filtered repositories and `AgentService.search`, inside the dispatch's tenant context; no hand-written tenant predicate.
- **OPS-14 / OPS-18 / SEC-4 / PRIV-2:** `OFFER` and `DISPATCH_SUMMARY` lines append `source=primary|fallback_expired`; a fallback `DISPATCH_SUMMARY` also carries `fallback_excluded=<map>`; KV logger `offer_source`. Ids and counts only, no personal data.
- **TDD-2 / TDD-3:** every case is a `MandateDispatcherTest` unit test; the wiring is pinned by endpoint tests. `kotlin.test` assertions, mockito-kotlin.
- **DOC-2 / DOC-3:** `dispatch` / `dispatchResult` KDoc, the `CandidateRuleOut` KDoc and `modules/ndopify-server/CLAUDE.md` (*Dispatch*: "not an agent who declined / ignored it") change in the same PR.

## Review Focus

1. **A decline hidden by an expiry.** An agent with both an `EXPIRED` and a `DECLINED` assignment on the mandate must never be re-offered. Pinned by Task 1's `fallback - an agent who declined after an expiry is never re-offered`.
2. **The off-by-one on `max-reoffers`.** 1 `EXPIRED` → re-offerable; 2 → out (default `1`). Pinned by Task 1's `fallback - re-offers used up` and `fallback - once re-offered, not a third time`.
3. **A fallback run while the first pass had someone.** The ranking's pick must win even when an expired agent would "score" higher. Pinned by Task 1's `fallback - a new agent comes first`.
4. **Caps on the re-offered agent.** The most recent expiry at `max-load` / `max-pending` is skipped and the next one offered, not the whole fallback abandoned. Pinned by Task 1's `fallback - the most recent expiry at capacity is skipped`.
5. **Existing tests that relied on "expired = out".** `candidates - all declined or ignored - nothing offered` and `dispatch result - a declined agent is reported before self` use `EXPIRED` today; they must be rewritten to state the new rule, not deleted. Task 1, Step 1.

---

### Task 1: The fallback in `MandateDispatcher`

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/DispatchResult.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcher.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml` (`ndopify.mandate.assignment`, after `manual-after-expirations`)
- Modify: `modules/ndopify-server/CLAUDE.md` (*Dispatch* paragraph)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt`

**Interfaces:**
- Produces:
  - `enum class CandidateRuleOut { SELF, DECLINED, AT_CAPACITY, MAX_PENDING, EXPIRED, MAX_REOFFERS }`
  - `enum class OfferSource { PRIMARY, FALLBACK_EXPIRED }` in `DispatchResult.kt`
  - `DispatchResult.Offered(val assignment: AssignmentEntity, val diagnostics: DispatchDiagnostics, val source: OfferSource = OfferSource.PRIMARY)`
  - `MandateDispatcher` constructor parameters, after `manualAfterExpirations`:
    `@param:Value("\${ndopify.mandate.assignment.expired-fallback.enabled}") private val expiredFallbackEnabled: Boolean` and
    `@param:Value("\${ndopify.mandate.assignment.expired-fallback.max-reoffers}") private val maxReoffers: Int`

- [ ] **Step 1: Write the failing tests** in `MandateDispatcherTest`

  `dispatcher(...)` gains `expiredFallbackEnabled: Boolean = true` (passed through) and `maxReoffers = 1`. A helper
  `history(vararg rows: AssignmentEntity)` stubs `findByMandateAndStatusIn(any(), any())`, and
  `expiredAt(agentId: Long, at: Long) = AssignmentEntity(mandate = mandate, agentId = agentId, status = EXPIRED, modifiedAt = Date(at))`
  (and `declined(agentId)` alike). The `search` stub already filters by `request.ids`.

  Rewrite (Review Focus 5):
  - `candidates - all declined or ignored - nothing offered` → `candidates - all declined - nothing offered` (agent 20 `DECLINED`).
  - `dispatch result - a declined agent is reported before self` → agent 20 `DECLINED`, asserts `excluded[CandidateRuleOut.DECLINED] == 1`; add `dispatch result - an expired agent is reported as EXPIRED` (agent 20 one `EXPIRED`, 30 eligible → `excluded[EXPIRED] == 1`).
  - Any other test that stubs an `EXPIRED` row with nobody else left: keep its intent by making the row `DECLINED` or passing `expiredFallbackEnabled = false`.

  New tests, under `// --- Fallback: offered again to the agents whose offer expired`:
  - `fallback - a new agent comes first`: `inCity = [agent(20), agent(30)]`, `history(expiredAt(20, now - HOUR))` → offered to 30, `offered(result()).source == OfferSource.PRIMARY`.
  - `fallback - the most recent expiry is offered again`: `inCity = [agent(20), agent(30)]`, `history(expiredAt(20, now - 2 * HOUR), expiredAt(30, now - HOUR))` → offered to 30, `source == FALLBACK_EXPIRED`, `status == PENDING`, `expiresAt == now + 60 min`, `verify(agentService).markAssigned(eq(agent30), any())`, `verify(eventPublisher).publishEvent(AssignmentCreatedEvent(99L, TENANT_ID))`.
  - `fallback - the agents are looked up by id, verified, in the mandate's city`: same history, `inCity = []` → the fallback's `SearchAgentRequest` has `ids = [30, 20]` (most recent first), `kycStatus = [VERIFIED]`, `cityId = CITY_ID`; offered when the stub returns them for `ids`.
  - `fallback - an agent who declined is never re-offered`: `history(declined(20))`, `inCity = [agent(20)]` → nothing offered (`NO_CANDIDATE`).
  - `fallback - an agent who declined after an expiry is never re-offered`: `history(expiredAt(20, now - HOUR), declined(20))` → `NO_CANDIDATE`, `excluded[DECLINED] == 1`.
  - `fallback - once re-offered, not a third time`: `history(expiredAt(20, now - 3 * HOUR), expiredAt(20, now - HOUR))`, `inCity = [agent(20)]` → `NO_CANDIDATE`, `excluded[MAX_REOFFERS] == 1`.
  - `fallback - re-offers used up, the next expiry is offered`: 20 has 2 expirations (most recent `now - HOUR`), 30 one (`now - 2 * HOUR`) → offered to 30.
  - `fallback - the most recent expiry at capacity is skipped`: 30 (more recent) with `loads(30L to 5L)`, 20 older → offered to 20; same with `offers(30, pending = 3)` for `max-pending`.
  - `fallback - the customer is never re-offered`: expired agent with `partyId = CUSTOMER_PARTY_ID` only → `NO_CANDIDATE`.
  - `fallback - disabled`: `dispatcher(expiredFallbackEnabled = false)`, `history(expiredAt(20, now - HOUR))`, `inCity = [agent(20)]` → `assertNothingOffered`, `skipped() == NO_CANDIDATE`, `excluded[EXPIRED] == 1`, and only the first pass's searches ran (no search with `ids`).
  - `fallback - the origin's agent has no priority`: `givenOrigin(77L)`, 77 expired at `now - 2 * HOUR`, 20 at `now - HOUR`, `inCity = [agent(20), agent(77)]` → offered to 20.

- [ ] **Step 2: Run them to verify they fail**

  Run: `cd modules/ndopify-server && mvn test -Dtest=MandateDispatcherTest`
  Expected: compilation failure (`expiredFallbackEnabled`, `OfferSource`, `CandidateRuleOut.DECLINED` unresolved).

- [ ] **Step 3: Implement**

  - `DispatchResult.kt`: the enums and `Offered.source` (Interfaces); `CandidateRuleOut` KDoc: `EXPIRED` = left out of the first pass, re-offerable; `MAX_REOFFERS` = its `max-reoffers` are used up.
  - `MandateDispatcher.dispatchResult`: from the one `findByMandateAndStatusIn(DECLINED, EXPIRED)` read, build `declinedIds: Set<Long>` and `expired: Map<Long, List<AssignmentEntity>>`. The first pass excludes `declinedIds + expired.keys` (the origin agent too) and `findCandidates` reports `DECLINED` / `EXPIRED` / `MAX_REOFFERS` per the Global Constraints. When `best == null` and `expiredFallbackEnabled`, call
    `private fun fallbackCandidate(mandate: MandateEntity, distances: Map<Long, Double>, declinedIds: Set<Long>, expired: Map<Long, List<AssignmentEntity>>, customer: CustomerEntity, fallbackExcluded: MutableMap<CandidateRuleOut, Int>): CandidateScore?`
    — pool per the Global Constraints, one `agentService.search(SearchAgentRequest(ids = <ordered ids>, kycStatus = [VERIFIED], cityId = mandate.cityId, limit = <pool size>), SORT_LEAST_RECENTLY_ASSIGNED)` (skip the call on an empty pool), re-sort the result by the pool's order, drop the customer (`SELF`), then `score(mandate, agents, distances, fallbackExcluded)` and take the first in pool order. A non-null result is offered by the existing code path with `source = FALLBACK_EXPIRED`; null falls through to the existing `NO_CANDIDATE` return.
  - Logs: `logger.add("offer_source", source.name.lowercase())`; `OFFER ... source=<source>`; `DISPATCH_SUMMARY ... source=<source>` (and `fallback_excluded=$fallbackExcluded` when the fallback ran). Comment it in the file's style: an expired offer isn't a refusal; tried only when nobody new is left, at most `max-reoffers` times per agent; #442's limit stops the loop.
  - KDoc of `dispatch`: "…or it has no candidate left (nobody new, and nobody whose offer expired fewer than `max-reoffers` times)".
  - `application.yml`:
    ```yaml
            expired-fallback: # Nobody new left: offered again to the agent whose offer expired most recently
                enabled: true    # Off: as before. Remove once the post-launch numbers decide whether it stays
                max-reoffers: 1  # An agent is re-offered a mandate at most once
    ```
  - `CLAUDE.md` *Dispatch*: "not an agent who declined it; not an agent who ignored it, unless nobody new is left — then the agent whose offer expired most recently is offered it again, at most `expired-fallback.max-reoffers` (1) times, under the same filters (`source=fallback_expired` in the `OFFER` log; `expired-fallback.enabled` turns it off)". Fix the origin listing sentence ("no DECLINED / EXPIRED offer on it" stays true for the first pass).

- [ ] **Step 4: Run the tests to verify they pass**

  Run: `cd modules/ndopify-server && mvn test -Dtest='MandateDispatcherTest,AssignmentServiceTest'`
  Expected: PASS.

- [ ] **Step 5: Commit**

  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service modules/ndopify-server/src/main/resources/application.yml modules/ndopify-server/CLAUDE.md modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateDispatcherTest.kt
  git commit -m "feat(server): offer a mandate again to the agent whose offer expired when nobody else is left" -m "Refs #443"
  ```

### Task 2: The wiring, through the endpoints

**Files:**
- Modify: `modules/ndopify-server/src/test/resources/db/test/mandate/DispatchMandateEndpoint.sql`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/resources/db/test/mandate/ExpireAssignmentEndpoint.sql`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/ExpireAssignmentEndpointTest.kt`

**Interfaces:**
- Consumes: Task 1's fallback, through the real `findByMandateAndStatusIn` and `AgentService.search(ids)` against MySQL.

Mandate and assignment ids: take the next free ones after #442's fixture rows and the ids the tests insert themselves (`insertMandate(...)`), and say which in the fixture's comment line.

- [ ] **Step 1: Write the failing tests**

  - `DispatchMandateEndpoint.sql`: mandate `A` (`PENDING_ASSIGNMENT`, `NOW()`) with agent 30 `DECLINED` and agent 20 `EXPIRED` (`modified_at NOW()`); mandate `B` (`PENDING_ASSIGNMENT`, `NOW()`) with agent 30 `DECLINED` and agent 20 `EXPIRED` twice.
  - `DispatchMandateEndpointTest`:
    - `nobody new left - offered again to the agent whose offer expired`: `dispatch(A)` → `assignmentId` not null, the new assignment is agent 20, `PENDING`; agent 20 is e-mailed the offer.
    - `re-offers used up - nothing offered`: `dispatch(B)` → `assignmentId` null, no `PENDING` on `B`, mandate still `PENDING_ASSIGNMENT`.
  - `ExpireAssignmentEndpoint.sql`: mandate `C` (`PENDING_ASSIGNMENT`, `NOW()`) with agent 30 `DECLINED` and a `PENDING` offer to agent 20 (`expires_at '2099-01-01 00:00:00'`).
  - `ExpireAssignmentEndpointTest`: `the only agent left let it expire - offered to it again`: `POST /v1/assignments/<C's offer>/expire`, `awaitAsyncTasks()` → `pending(C).single().agentId == 20L`, its id differs from the expired one, and one e-mail to `Kim Possible <kim.possible@gmail.com>`.

- [ ] **Step 2: Run them**

  Run: `cd modules/ndopify-server && mvn test -Dtest='DispatchMandateEndpointTest,ExpireAssignmentEndpointTest,DeclineAssignmentEndpointTest,MandateJobsTest'` (local MySQL running)
  Expected: PASS, every existing test included (`the mandate goes to the next agent` still offers agent 30: the first pass wins). With `expired-fallback.enabled` set to `false` in `application-qa.yml` as a throwaway check, the two `offered again` tests fail — revert it.

- [ ] **Step 3: Commit**

  ```bash
  git add modules/ndopify-server/src/test
  git commit -m "test(server): pin the expired-offer fallback through dispatch and expiry" -m "Refs #443"
  ```

### Task 3: Final verification

- [ ] **Step 1:** `cd modules/ndopify-server && mvn verify` — ktlint, all tests and the JaCoCo gate pass.
- [ ] **Step 2:** `git diff origin/main --stat` lists only the files of Tasks 1–2: no DTO, migration, endpoint, mailet, botlet or web app file.
