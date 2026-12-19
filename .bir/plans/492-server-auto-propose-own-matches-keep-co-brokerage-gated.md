# Auto-propose own matches, keep co-brokerage gated — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Propose an agent's own matches to its customer on the next auto-proposal run, never a co-brokerage one, and tell the agent once per proposal batch over Telegram or e-mail.

**Architecture:** `ndopify-server` only, match domain. `MatchRepository.findStalled` gains `AND m.coBrokerage = FALSE` and `ndopify.match.auto-propose.after-hours` drops to `0`, so `MatchAutoProposalService` proposes every own `ACTIVE` match through the existing `MatchProposalService.propose` on each run. After that proposal commits, the service publishes a new `MatchesAutoProposedEvent(matchIds, tenantId)`; `MatchEventListener` picks it up on the tenant executor and `MatchProposalService.sendAutoProposedNotification` hands the batch to a new `MatchAutoProposedNotifier`, which messages a linked agent (`MatchAutoProposedBotlet`) and falls back to e-mail (`MatchAutoProposedMailet` + `mail/match/auto_proposed.mjml`). No new status, DTO, migration or web-app change.

**Tech Stack:** Kotlin 2 / Spring Boot, Spring Data JPA, Spring events (`@Async`, `@TransactionalEventListener`), MJML (`jcputney`) + Mustache, Telegram Bot API through `platform/telegram`, `kotlin.test`, Mockito-Kotlin, GreenMail, MySQL/Flyway. Run everything from `modules/ndopify-server`.

**Spec:** story [#492](https://github.com/wutsi/ndopify-mono/issues/492) — the enriched issue body is the design document (context, acceptance criteria, design decisions, assumptions, out of scope). `UI: no`, `Shared code: none`.

## Global Constraints

- `modules/ndopify-server` only: no `ndopify-dto`, no `ndopify-web-core`, no web app, no endpoint, no dependency, no `pom.xml` change.
- No new `MatchStatus`, entity field, DTO field, Flyway migration or config key: an auto-proposal looks like a manual one apart from the notification. YAGNI-1.
- The stalled query is the gate: `MatchRepository.findStalled` filters `m.coBrokerage = FALSE` besides `status`, `createdAt <= now - after-hours`, mandate `APPROVED` and listing `PUBLISHED`. A service-side filter would still read co-brokerage rows into the batch and starve it.
- `ndopify.match.auto-propose.after-hours` is `0` (the run is the only delay), `batch-size` stays 100, prod's cron stays hourly. The `after-hours` and prod-cron comments state the new policy.
- The customer's e-mail is `MatchProposedEvent`'s (`MatchProposedMailet`), unchanged. The agent's notification is a second, dedicated event published only by `MatchAutoProposalService`: a manual `POST /propose` must never notify the agent (SOC-1, DRY-2).
- `MatchAutoProposalService` publishes the event after `proposalService.propose(ids)` returns — the batch's transaction is committed. The listener is `@Async @TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true)`, the shape `AssignmentEventListener.onAssignmentClosed` already uses; without the flag Spring drops an event published outside a transaction.
- The listener sets and removes `TenantContext` and the `KVLoggerThreadLocal` itself, and catches every exception (a failed notification is logged; the proposal stands) — TEN-3, OPS-18.
- Agent-facing copy is French, amounts and dates through `TenantFormatter` / `MandateMailLabels` / `ListingTelegramLabels` — never a hard-coded pattern, currency or number format (DRY-1).
- A Telegram message carries one property line per listing (`{title} - {price}`, `ListingTelegramLabels.titleAndPrice`), `Contacter sur WhatsApp` when the customer has a number, then `Voir le mandat`; no listing photo (`ListingTelegramSender` carries one listing, a batch does not).
- Nothing in a log names the customer, a listing or an amount: ids only (SEC-4).
- SOC-4 — the change stays in `match/server` (`dao`, `service`, `event`, `bot`, `mail`, `resources/mail/match` excepted for the template), plus `modules/ndopify-server/CLAUDE.md`.
- KISS-1, KISS-5 — every class mirrors an existing one: `MatchAutoProposedNotifier` → `MatchAnsweredNotifier`, `MatchAutoProposedBotlet` → `MatchInterestBotlet`, `MatchAutoProposedMailet` → `MatchAnsweredMailet`; `propose` and `MatchJobs.autoPropose` are reused, not wrapped.
- TDD-1, TDD-2, TDD-4 — each task's test is written and seen failing first; the integration test asserts observable state (match statuses, received e-mails) through `kotlin.test`, as `AutoProposeMatchesJobTest` does.
- OPS-7, OPS-9, OPS-10 — a second run proposes and notifies nothing; the batch stays bounded (100 matches, 20 per proposal); the job keeps its cadence and its logged catch-up (the next run).
- BIND-1 — the existing event/listener, notifier, botlet, mailet and template patterns are used as they are; no new mechanism.
- DOC-3 — `modules/ndopify-server/CLAUDE.md`'s *Auto-proposal* paragraph and the config comments state the new policy in the same change.

## Review Focus

- **A co-brokerage row is still auto-proposed.** The gate is the query predicate, not a service check: fixture match 20 (`co_brokerage = true`, 25 h old) must stay `ACTIVE`, its `/match/20` link must leave the customer's e-mail and the `Co-brokerage apartment` title must disappear — Task 1's `AutoProposeMatchesJobTest.autoPropose` and its `assertFalse` pair.
- **`after-hours: 0` proposes a match the agent just created.** `createdAt <= now` is inclusive; a 23 h old row and a row created seconds ago are both due. Task 1's fixture match 3 (23 h) proves the old delay is gone, and its unit test pins `before == now`.
- **A manual `POST /propose` notifying the agent.** Only `MatchAutoProposalService` publishes `MatchesAutoProposedEvent`; `MatchProposalService.propose` still publishes `MatchProposedEvent` alone. A test that drives `propose` and verifies `autoProposedNotifier` is never called — Task 2's `propose never notifies the agent on its own`.
- **A notification that fails un-proposes nothing.** The proposal is committed before the event; the listener catches everything. Task 2's `auto-proposed - a failure is only logged` and the integration test's statuses prove the match stays `PROPOSED`.
- **A tenant-less executor thread.** The listener sets `TenantContext` from the event and removes it; the jobs loop keeps one failing tenant from stopping the others. Task 2's listener test asserts the tenant and its removal, Task 1 keeps fixture match 31 (inactive tenant) untouched.
- **A batch of many properties on Telegram.** Twenty property lines plus the header must stay one text message, without a cover photo, under Telegram's text limit. Task 2's botlet test pins the exact multi-line text, the one-match wording and the two buttons.
- **A linked agent whose Telegram send fails.** The fallback is the e-mail, not silence. Task 2's `a failed Telegram message falls back to the e-mail`.

---

### Task 1: Only own matches are auto-proposed, on the next run

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/dao/MatchRepository.kt` (`findStalled` and its comment)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchAutoProposalService.kt` (class KDoc only)
- Modify: `modules/ndopify-server/src/main/resources/application.yml` (`ndopify.match.auto-propose`)
- Modify: `modules/ndopify-server/src/main/resources/application-prod.yml` (`ndopify.match.auto-propose.cron` comment)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchAutoProposalServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/job/AutoProposeMatchesJobTest.kt`
- Test: `modules/ndopify-server/src/test/resources/db/test/match/AutoProposeMatchesJob.sql` (comment lines only)

**Interfaces:**
- Consumes: `MatchProposalService.propose(ids: List<Long>): List<MatchEntity>`; `MatchRepository.findStalled(status: MatchStatus, before: Date, mandateStatus: MandateStatus, listingStatus: ListingStatus, page: Pageable): List<MatchEntity>` (signature unchanged).
- Produces: `findStalled` returns own matches only (`coBrokerage = false`); `autoProposeDue()` proposes every due own match, `before` being `now` when `after-hours` is 0.

- [ ] **Step 1: Write the failing integration test and its fixture**

In `db/test/match/AutoProposeMatchesJob.sql`, replace the comment block above the `T_MATCH` insert with:

```sql
-- 1, 2, 3, 10: own matches to auto-propose (3 is 23h old: the run is the only delay); 4: shortlisted;
-- 5: dismissed; 6: already proposed; 7: expired; 8: listing rented; 9: search closed;
-- 20: co-brokerage, never auto-proposed; 31: inactive tenant
```

In `AutoProposeMatchesJobTest.autoPropose`, change the expected statuses and the body assertions:

```kotlin
        assertEquals(
            mapOf(
                1L to MatchStatus.PROPOSED,
                2L to MatchStatus.PROPOSED,
                3L to MatchStatus.PROPOSED, // 23h old: no delay for own inventory
                4L to MatchStatus.SHORTLISTED,
                5L to MatchStatus.DISMISSED,
                6L to MatchStatus.PROPOSED, // already proposed
                7L to MatchStatus.EXPIRED,
                8L to MatchStatus.ACTIVE, // listing rented
                9L to MatchStatus.ACTIVE, // search closed
                10L to MatchStatus.PROPOSED,
                20L to MatchStatus.ACTIVE, // co-brokerage: the agent's call
                31L to MatchStatus.ACTIVE, // inactive tenant
            ),
            statuses(),
        )
```

and, in the mandate-1 body, replace the `/match/20` assertion:

```kotlin
        assertTrue(body.contains("https://www.ndopify.com/match/1"))
        assertTrue(body.contains("https://www.ndopify.com/match/2"))
        assertTrue(body.contains("https://www.ndopify.com/match/3"))
        assertFalse(body.contains("https://www.ndopify.com/match/20")) // co-brokerage is not proposed
        assertFalse(body.contains("Co-brokerage apartment"))
```

Keep `assertTrue(body.contains("Kim Possible"))` and `assertFalse(body.contains("John Doe"))` (anti-sautage, unchanged), and keep the two-e-mail assertions of both tests as they are: this task adds no agent e-mail.

- [ ] **Step 2: Run it and watch it fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=AutoProposeMatchesJobTest`
Expected: FAIL on `autoPropose` — match 3 is `ACTIVE` (the 24 h delay) and match 20 is `PROPOSED` (still auto-proposed), so the status map and the e-mail body both differ.

- [ ] **Step 3: Exclude co-brokerage from the stalled query**

In `MatchRepository.findStalled`, add the predicate and update the comment above it:

```kotlin
    // The own matches an agent left untouched for too long (MatchAutoProposalService): a co-brokerage listing is never
    // proposed without the agent. Oldest first, tenant-filtered
    @Query(
        "SELECT m FROM MatchEntity m WHERE m.status = :status AND m.createdAt <= :before " +
            "AND m.coBrokerage = FALSE " +
            "AND m.mandate.status = :mandateStatus AND m.listing.status = :listingStatus " +
            "ORDER BY m.createdAt ASC, m.id ASC"
    )
    fun findStalled(
```

In `MatchAutoProposalService`'s class KDoc, after "Auto-proposes the matches an agent left untouched for `after-hours`", state that only the agent's own inventory is proposed and co-brokerage waits for its explicit decision.

- [ ] **Step 4: Zero the delay and restate the config**

In `application.yml`:

```yaml
        auto-propose:
            after-hours: 0                  # Own matches are proposed at the next run: co-brokerage waits for the agent
            batch-size: 100                 # Matches examined per run
            cron: "30 */15 * * * ?"         # Every 15 minutes, offset from the other 15-minute jobs
```

In `application-prod.yml`, keep the cron and replace its comment:

```yaml
        auto-propose:
            cron: "0 45 * * * ?"        # Every hour at 45 minutes: an own match waits for the next run, at most an hour
```

Do not touch `src/test/resources/application-qa.yml`: its `cron: "-"` turns the job off for the tests that call it explicitly, which is still right.

- [ ] **Step 5: Update the unit test**

In `MatchAutoProposalServiceTest`, change the fixture to `afterHours = 0` and the first test's expectations:

```kotlin
    private val service = MatchAutoProposalService(
        dao = dao,
        proposalService = proposalService,
        clock = clock,
        afterHours = 0,
        batchSize = 100,
    )

    @Test
    fun `proposes every own match on the next run, best score first`() {
        doReturn(
            listOf(
                match(id = 11, mandateId = 1, score = 0.5),
                match(id = 10, mandateId = 1, score = 0.9),
                match(id = 21, mandateId = 2, score = 0.7),
            ),
        ).whenever(dao).findStalled(
            status = MatchStatus.ACTIVE,
            before = Date.from(Instant.parse("2026-11-14T12:00:00Z")), // after-hours = 0: now, not 24 h ago
            mandateStatus = MandateStatus.APPROVED,
            listingStatus = ListingStatus.PUBLISHED,
            page = PageRequest.of(0, 100),
        )
        doReturn(emptyList<MatchEntity>()).whenever(proposalService).propose(any())

        assertEquals(3, service.autoProposeDue())

        verify(proposalService).propose(listOf(10L, 11L))
        verify(proposalService).propose(listOf(21L))
    }
```

Every other test in the class keeps its assertions (`any()` stubs make the changed `before` harmless).

- [ ] **Step 6: Run the unit and integration tests and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='MatchAutoProposalServiceTest,AutoProposeMatchesJobTest'`
Expected: PASS, both classes, against the local MySQL; the mandate-1 customer e-mail carries links 1, 2 and 3, never 20.

- [ ] **Step 7: Run the module's verification**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS — ktlint, the tests and the coverage gate. The endpoint tests need the local MySQL of the module's test setup.

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/dao/MatchRepository.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchAutoProposalService.kt \
  modules/ndopify-server/src/main/resources/application.yml \
  modules/ndopify-server/src/main/resources/application-prod.yml \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchAutoProposalServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/job/AutoProposeMatchesJobTest.kt \
  modules/ndopify-server/src/test/resources/db/test/match/AutoProposeMatchesJob.sql
git commit -m "feat(server): auto-propose own matches without delay" -m "Refs #492" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 2: Tell the agent its own inventory was proposed

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/event/MatchesAutoProposedEvent.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/event/MatchEventListener.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchAutoProposalService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchProposalService.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchAutoProposedNotifier.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchAutoProposedBotlet.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/mail/MatchAutoProposedMailet.kt`
- Create: `modules/ndopify-server/src/main/resources/mail/match/auto_proposed.mjml`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchAutoProposalServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchProposalServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/event/MatchEventListenerTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchAutoProposedNotifierTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchAutoProposedBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/mail/MatchAutoProposedMailetTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/mail/MatchAutoProposedTemplateTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/job/AutoProposeMatchesJobTest.kt`

**Interfaces:**
- Consumes: `MatchProposalService.propose(ids: List<Long>): List<MatchEntity>`; `AgentTelegramService.chatId(agentId: Long): Long?`; `TelegramClient.sendMessage(chatId: Long, text: String, buttons: List<TelegramButton> = emptyList())`; `MailService.send(email: Email): String?`; `AgentConversationService.of(agentId: Long, mandateId: Long): AgentConversation` and `recordRoot(agentId: Long, mandateId: Long, messageId: String?)`; `ListingTelegramLabels.titleAndPrice(listing: ListingEntity, formatter: TenantFormatter): String`; `MandateMailLabels.price(amount: Long, currencyCode: String, periodicity: PeriodicityType?, formatter: TenantFormatter): String`.
- Produces:
  - `data class MatchesAutoProposedEvent(val matchIds: List<Long>, val tenantId: Long)`
  - `MatchAutoProposalService` publishes one event per proposed mandate batch.
  - `MatchProposalService.sendAutoProposedNotification(matchIds: List<Long>)`
  - `MatchAutoProposedNotifier.send(matches: List<MatchEntity>, customer: CustomerEntity, agent: AgentEntity)`
  - `MatchAutoProposedBotlet.send(matches: List<MatchEntity>, customer: CustomerEntity, agent: AgentEntity, chatId: Long)`
  - `MatchAutoProposedMailet.send(matches: List<MatchEntity>, customer: CustomerEntity, agent: AgentEntity)`, `TEMPLATE = "/mail/match/auto_proposed.mjml"`

- [ ] **Step 1: Write the failing integration test first**

In `AutoProposeMatchesJobTest.autoPropose`, change the e-mail expectations to the four messages (two customer proposals, two agent notifications):

```kotlin
        assertTrue(smtp.waitForIncomingEmail(5000, 4), "proposal and notification e-mails not received")
        assertEquals(4, smtp.receivedMessages.size)
        val subjects = smtp.receivedMessages.map { it.subject }
        assertTrue(subjects.any { it == "Votre recherche : appartement à Yaounde · mandat 1" })
        assertTrue(subjects.any { it == "Votre recherche : appartement à Yaounde · mandat 2" })
        assertTrue(subjects.any { it == "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1" })
        assertTrue(subjects.any { it == "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 2" })

        val notifications = smtp.receivedMessages.filter { it.subject.startsWith("Ndopify: Votre mandat") }
        assertEquals(2, notifications.size)
        assertTrue(notifications.all { message -> message.allRecipients.any { it.toString().contains("kim.possible@gmail.com") } })
        val mandateOne = notifications.first { it.subject.endsWith("Mandat 1") }
        assertTrue(mandateOne.content.toString().contains("Apartment A"))
        assertTrue(mandateOne.content.toString().contains("Apartment C")) // 23h old, proposed too
        assertFalse(mandateOne.content.toString().contains("Co-brokerage apartment"))
```

In `nothing left on the next run`, change `assertEquals(2, smtp.receivedMessages.size)` to `assertEquals(4, smtp.receivedMessages.size)`: the second run proposes and notifies nothing.

- [ ] **Step 2: Run it and watch it fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=AutoProposeMatchesJobTest`
Expected: FAIL — `proposal and notification e-mails not received` / `expected:<4> but was:<2>`: nothing notifies the agent yet.

- [ ] **Step 3: Publish the auto-proposal event**

Create `MatchesAutoProposedEvent.kt`:

```kotlin
package com.wutsi.ndopify.match.server.event

/**
 * Published by `MatchAutoProposalService` once it proposed a mandate's own matches to its customer without the agent
 * acting ([matchIds], of one mandate, one notification). Carries ids rather than the entities, so the listener reloads
 * what it needs. [tenantId] is the matches' tenant, since the listener runs on a thread that has none.
 */
data class MatchesAutoProposedEvent(
    val matchIds: List<Long>,
    val tenantId: Long,
)
```

In `MatchAutoProposalService`, inject `private val eventPublisher: ApplicationEventPublisher` (last constructor parameter) and publish once the proposal is committed:

```kotlin
        return try {
            proposalService.propose(ids)
            LOGGER.info("Mandate#$mandateId - Auto-proposed ${ids.size} match(es)")
            eventPublisher.publishEvent(
                MatchesAutoProposedEvent(matchIds = ids, tenantId = matches.first().tenantId!!),
            )
            ids.size
        } catch (ex: Exception) {
```

The existing catch keeps a failed mandate from stopping the others and logs it without the customer.

- [ ] **Step 4: Listen on the tenant executor**

In `MatchEventListener`, add (with the class KDoc gaining "and tells the agent when its own matches were proposed without it"):

```kotlin
    /**
     * Tells the agent its own inventory was proposed to its customer; the auto-proposal job publishes outside a
     * transaction, once the proposal is committed, hence `fallbackExecution`.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    fun onMatchesAutoProposed(event: MatchesAutoProposedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", MatchesAutoProposedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("match_ids", event.matchIds)

            proposalService.sendAutoProposedNotification(event.matchIds)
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

- [ ] **Step 5: Hand the batch to the notifier**

In `MatchProposalService`, add `private val autoProposedNotifier: MatchAutoProposedNotifier` right after `answeredNotifier`, and:

```kotlin
    /**
     * Tells the matches' agent that its own inventory was just proposed to its customer, without it acting: called by
     * `MatchEventListener` once the proposal is committed. Leaves out those no longer PROPOSED (answered, expired
     * meanwhile); nothing when none is. Best rank first.
     */
    @Transactional
    fun sendAutoProposedNotification(matchIds: List<Long>) {
        val matches = dao.findAllById(matchIds).filter { it.status == MatchStatus.PROPOSED }
        val match = matches.firstOrNull() ?: return
        autoProposedNotifier.send(
            matches.sortedWith(
                compareByDescending<MatchEntity> { it.rankingScore }
                    .thenByDescending { it.score }
                    .thenBy { it.id ?: Long.MAX_VALUE },
            ),
            customerService.findById(match.mandate.customerId),
            agentService.findById(match.agentId),
        )
    }
```

- [ ] **Step 6: Write the failing notifier, botlet, mailet and template tests**

`MatchAutoProposedNotifierTest` mirrors `MatchAnsweredNotifierTest`:

```kotlin
    @Test
    fun `a linked agent is messaged on Telegram`() {
        doReturn(123L).whenever(telegramService).chatId(20L)

        notifier.send(matches, customer, agent)

        verify(botlet).send(matches, customer, agent, 123L)
        verifyNoInteractions(mailet)
    }

    @Test
    fun `an agent without a chat is e-mailed`() {
        doReturn(null).whenever(telegramService).chatId(20L)

        notifier.send(matches, customer, agent)

        verify(mailet).send(matches, customer, agent)
    }

    @Test
    fun `a failed Telegram message falls back to the e-mail`() {
        doReturn(123L).whenever(telegramService).chatId(20L)
        doThrow(TelegramException("blocked")).whenever(botlet).send(matches, customer, agent, 123L)

        notifier.send(matches, customer, agent)

        verify(mailet).send(matches, customer, agent)
    }
```

`MatchAutoProposedBotletTest`, with the tenant, customer ("Ray Sponsible", `whatsappNumber = "+237690000000"`), agent and three matches of one mandate (titles `Apartment A`, `Apartment B`, `Apartment C`; `150000` XAF monthly), asserts the captured text and buttons:

```kotlin
    @Test
    fun `one message names the customer and every property, with the two buttons`() {
        botlet.send(matches, customer, agent, 123L)

        val text = argumentCaptor<String>()
        val buttons = argumentCaptor<List<TelegramButton>>()
        verify(client).sendMessage(eq(123L), text.capture(), buttons.capture())
        assertEquals(
            listOf(
                "📨 3 biens de votre portefeuille ont été proposés à Ray Sponsible :",
                "Apartment A - 150K/mois",
                "Apartment B - 150K/mois",
                "Apartment C - 150K/mois",
            ).joinToString("\n"),
            text.firstValue,
        )
        assertEquals(listOf("Contacter sur WhatsApp", "Voir le mandat"), buttons.firstValue.map { it.text })
        assertEquals("https://partner.ndopify.com/mandates/1", buttons.firstValue.last().url)
    }
```

Add a second test with one match ("1 bien … a été proposé à"), and a third with a customer without a `whatsappNumber` (only `Voir le mandat`, no `https://wa.me`). The compact price is `MandateMailLabels.compactPrice(150000, MONTHLY, formatter)` — assert whatever the tenant's `monetaryFormat`/`compactNumber` produce for the fixture, e.g. `150K/mois`; if the formatter yields `150 K/mois`, use its exact output (never a hard-coded value in the production code).

`MatchAutoProposedMailetTest` mirrors `MatchAnsweredMailetTest`: stub `AgentConversationService.of(20L, 1L)` with subject `Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1`, `AgentConversation("…", "agent-1-20-1@wutsi.com", null, emptyList())`, then assert the captured `Email`:

```kotlin
    @Test
    fun `the notice names the customer and every proposed property, in the agent's conversation`() {
        mailet.send(matches, customer, agent)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("kim.possible@gmail.com", email.firstValue.recipient.email)
        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", email.firstValue.subject)
        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq("/mail/match/auto_proposed.mjml"), context.capture())
        assertEquals("Ray Sponsible", context.firstValue["customer_name"])
        assertEquals(
            listOf(
                mapOf("title" to "Apartment A", "price" to "150 000 FCFA / mois"),
                mapOf("title" to "Apartment B", "price" to "150 000 FCFA / mois"),
            ),
            context.firstValue["listings"],
        )
        assertEquals("https://partner.ndopify.com/mandates/1", context.firstValue["mandate_url"])
        verify(conversationService).recordRoot(20L, 1L, "0101-abc@email.amazonses.com")
    }
```

plus a test for a tenant without `partnerCentralUrl` (`mandate_url` null) and one for a listing without a title (`Bien n° 102`).

`MatchAutoProposedTemplateTest` renders `MatchAutoProposedMailet.TEMPLATE` with a `MailBodyResolver` as `MatchAnsweredTemplateTest` does, asserting the intro names the customer, both property titles and prices are present, `Voir le mandat` and its URL are present, and a missing `mandate_url` leaves no link.

- [ ] **Step 7: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='MatchAutoProposed*Test,MatchEventListenerTest,MatchProposalServiceTest,MatchAutoProposalServiceTest'`
Expected: FAIL — the classes `MatchAutoProposedNotifier`, `MatchAutoProposedBotlet`, `MatchAutoProposedMailet` do not exist; `MatchProposalService` has no `autoProposedNotifier`.

- [ ] **Step 8: Implement the notifier, the botlet, the mailet and its template**

`MatchAutoProposedNotifier` mirrors `MatchAnsweredNotifier` (KDoc: the agent is told its own inventory was proposed; Telegram when the chat is linked, e-mail otherwise and as the fallback of any Telegram failure, logged without the token, the URL or the customer):

```kotlin
fun send(matches: List<MatchEntity>, customer: CustomerEntity, agent: AgentEntity) {
    val chatId = telegramService.chatId(agent.id!!)
    if (chatId == null) {
        mailet.send(matches, customer, agent)
        return
    }
    try {
        botlet.send(matches, customer, agent, chatId)
    } catch (ex: Exception) {
        LOGGER.warn("Telegram auto-proposal notification failed for Mandate#${matches.first().mandate.id}", ex)
        mailet.send(matches, customer, agent)
    }
}
```

`MatchAutoProposedBotlet` takes `tenantService`, `labels: ListingTelegramLabels`, `client: TelegramClient`:

```kotlin
    fun send(matches: List<MatchEntity>, customer: CustomerEntity, agent: AgentEntity, chatId: Long) {
        val tenant = tenantService.findById(matches.first().tenantId!!)
        val whatsapp = customer.whatsappNumber?.trim()?.ifBlank { null }?.let { number ->
            TelegramButton("Contacter sur WhatsApp", url = PhoneNumberUtils.toWhatsappUrl(number))
        }
        val mandateButton = tenant.partnerCentralUrl?.removeSuffix("/")?.takeIf { it.isNotBlank() }?.let { url ->
            TelegramButton("Voir le mandat", url = "$url/mandates/${matches.first().mandate.id}")
        }
        client.sendMessage(
            chatId,
            text(matches, customer, TenantFormatter(tenant)),
            listOfNotNull(whatsapp, mandateButton),
        )
    }

    private fun text(matches: List<MatchEntity>, customer: CustomerEntity, formatter: TenantFormatter): String =
        listOf(
            if (matches.size == 1) {
                "📨 1 bien de votre portefeuille a été proposé à ${customer.party.fullName()} :"
            } else {
                "📨 ${matches.size} biens de votre portefeuille ont été proposés à ${customer.party.fullName()} :"
            },
        ).plus(matches.map { labels.titleAndPrice(it.listing, formatter) }).joinToString("\n")
```

`MatchAutoProposedMailet` takes `tenantService`, `mailService`, `mailBodyResolver`, `conversationService: AgentConversationService`:

```kotlin
    fun send(matches: List<MatchEntity>, customer: CustomerEntity, agent: AgentEntity) {
        val tenant = tenantService.findById(matches.first().tenantId!!)
        val formatter = TenantFormatter(tenant)
        val party = agent.party
        val fullName = party.fullName()
        val conversation = conversationService.of(agent.id!!, matches.first().mandate.id!!)
        val sentMessageId = mailService.send(
            Email(
                recipient = Receipient(email = party.email, displayName = fullName),
                subject = conversation.subject,
                messageId = conversation.messageId,
                inReplyTo = conversation.inReplyTo,
                references = conversation.references,
                body = mailBodyResolver.resolve(
                    path = TEMPLATE,
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to fullName,
                        "customer_name" to customer.party.fullName(),
                        "listings" to matches.map { match ->
                            mapOf(
                                "title" to (match.listing.title?.ifBlank { null } ?: "Bien n° ${match.listing.id}"),
                                "price" to MandateMailLabels.price(
                                    match.listing.price,
                                    match.listing.currencyCode,
                                    match.listing.pricePeriodicityType,
                                    formatter,
                                ),
                            )
                        },
                        "mandate_url" to tenant.partnerCentralUrl?.removeSuffix("/")
                            ?.let { url -> "$url/mandates/${matches.first().mandate.id}" },
                    ),
                ),
            ),
        )
        if (conversation.inReplyTo == null) {
            conversationService.recordRoot(agent.id!!, matches.first().mandate.id!!, sentMessageId)
        }
    }
```

`auto_proposed.mjml` mirrors `answered.mjml`'s chrome (logo, divider, sign-off) with this body:

```html
                <mj-text>
                    Bonjour <strong>{{recipient_name}}</strong>,
                </mj-text>
                <mj-text>
                    Nous avons proposé en votre nom à <strong>{{customer_name}}</strong> les biens suivants, qui
                    correspondent à sa recherche :
                </mj-text>
                <!-- In an mj-text: MJML drops raw HTML outside of it -->
                <mj-text>
                    <ul>
                        {{#listings}}
                        <li>
                            <b>{{title}}</b> — {{price}}
                        </li>
                        {{/listings}}
                    </ul>
                </mj-text>
                <mj-text>
                    La proposition a été envoyée à votre client. Suivez sa réponse depuis le mandat.
                </mj-text>
                {{#mandate_url}}
                <mj-spacer/>
                <mj-button mj-class="button-primary" href="{{mandate_url}}" align="center">
                    Voir le mandat
                </mj-button>
                <mj-spacer/>
                {{/mandate_url}}
```

- [ ] **Step 9: Complete the service and listener tests**

In `MatchAutoProposalServiceTest`, add the event publisher mock, pass it to the constructor (`eventPublisher = eventPublisher`), give `match(...)` a `tenantId = 1L`, and assert one event per mandate:

```kotlin
    @Test
    fun `publishes one auto-proposal event per mandate`() {
        doReturn(listOf(match(id = 10, mandateId = 1, score = 0.9), match(id = 20, mandateId = 2, score = 0.8)))
            .whenever(dao).findStalled(any(), any(), any(), any(), any())
        doReturn(emptyList<MatchEntity>()).whenever(proposalService).propose(any())

        service.autoProposeDue()

        val events = argumentCaptor<MatchesAutoProposedEvent>()
        verify(eventPublisher, times(2)).publishEvent(events.capture())
        assertEquals(listOf(10L), events.firstValue.matchIds)
        assertEquals(listOf(20L), events.secondValue.matchIds)
        assertEquals(listOf(1L, 1L), events.allValues.map { it.tenantId })
    }

    @Test
    fun `a failed proposal publishes nothing`() {
        doReturn(listOf(match(id = 10, mandateId = 1, score = 0.9)))
            .whenever(dao).findStalled(any(), any(), any(), any(), any())
        doThrow(ObjectOptimisticLockingFailureException(MatchEntity::class.java, 10L))
            .whenever(proposalService).propose(listOf(10L))

        assertEquals(0, service.autoProposeDue())

        verifyNoInteractions(eventPublisher)
    }
```

In `MatchProposalServiceTest`, add `private val autoProposedNotifier = mock<MatchAutoProposedNotifier>()` next to `notifier`, and pass it to the positional constructor call right after `notifier` (the 6th argument). Then add:

```kotlin
    @Test
    fun `auto-proposed - the agent hears about the proposed matches, best rank first`() {
        val best = match.copy(rankingScore = 0.9)
        val lower = match.copy(id = 3L, rankingScore = 0.5)
        doReturn(listOf(lower, best)).whenever(dao).findAllById(listOf(2L, 3L))
        doReturn(customer).whenever(customerService).findById(10L)
        doReturn(agent).whenever(agentService).findById(20L)

        service.sendAutoProposedNotification(listOf(2L, 3L))

        verify(autoProposedNotifier).send(listOf(best, lower), customer, agent)
    }

    @Test
    fun `auto-proposed - nothing once the matches are no longer proposed`() {
        doReturn(listOf(match.copy(status = MatchStatus.ACCEPTED))).whenever(dao).findAllById(listOf(2L))

        service.sendAutoProposedNotification(listOf(2L))

        verifyNoInteractions(autoProposedNotifier)
    }

    @Test
    fun `propose never notifies the agent on its own`() {
        doReturn(match.copy(status = MatchStatus.ACTIVE)).whenever(matchService).findById(2L)

        service.propose(listOf(2L))

        verifyNoInteractions(autoProposedNotifier)
    }
```

In `MatchEventListenerTest`, add the two listener tests mirroring the `answered` pair:

```kotlin
    @Test
    fun `auto-proposed - the agent is told, in its tenant`() {
        var tenantId: Long? = null
        doAnswer { tenantId = TenantContext.get() }.whenever(proposalService).sendAutoProposedNotification(listOf(30L, 31L))

        listener.onMatchesAutoProposed(MatchesAutoProposedEvent(matchIds = listOf(30L, 31L), tenantId = 7L))

        verify(proposalService).sendAutoProposedNotification(listOf(30L, 31L))
        assertEquals(7L, tenantId)
        assertNull(TenantContext.get())
        assertNull(KVLoggerThreadLocal.get())
    }

    @Test
    fun `auto-proposed - a failure is only logged`() {
        doThrow(IllegalStateException("boom")).whenever(proposalService).sendAutoProposedNotification(listOf(30L, 31L))

        listener.onMatchesAutoProposed(MatchesAutoProposedEvent(matchIds = listOf(30L, 31L), tenantId = 7L))

        assertNull(TenantContext.get())
        assertNull(KVLoggerThreadLocal.get())
    }
```

- [ ] **Step 10: Run the tests and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='MatchAutoProposed*Test,MatchEventListenerTest,MatchProposalServiceTest,MatchAutoProposalServiceTest'`
Expected: PASS, all classes.

- [ ] **Step 11: Run the integration test and the module's verification**

Run: `cd modules/ndopify-server && mvn test -Dtest=AutoProposeMatchesJobTest`
Expected: PASS — four e-mails, the two agent notices naming the customer and the properties, co-brokerage absent, and the second run silent.

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS, ktlint, tests and coverage gate.

- [ ] **Step 12: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/event/MatchesAutoProposedEvent.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/event/MatchEventListener.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchAutoProposalService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchProposalService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchAutoProposedNotifier.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchAutoProposedBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/mail/MatchAutoProposedMailet.kt \
  modules/ndopify-server/src/main/resources/mail/match/auto_proposed.mjml \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchAutoProposalServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchProposalServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchAutoProposedNotifierTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/event/MatchEventListenerTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchAutoProposedBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/mail/MatchAutoProposedMailetTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/mail/MatchAutoProposedTemplateTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/job/AutoProposeMatchesJobTest.kt
git commit -m "feat(server): notify the agent of its auto-proposed matches" -m "Refs #492" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 3: Document the new auto-proposal policy

**Files:**
- Modify: `modules/ndopify-server/CLAUDE.md` (the `match` domain, *Auto-proposal* paragraph, around the `MatchJobs.autoPropose` sentence)

**Interfaces:**
- Consumes: the behaviour of Tasks 1 and 2.
- Produces: the module instructions state the policy the code implements.

- [ ] **Step 1: Rewrite the *Auto-proposal* paragraph**

Keep the paragraph's place and line wrapping, and replace it with (keeping the existing sentences for the mechanics: `batch-size`, grouping by mandate, the 20 best-ranked, `@Version` skip, no new status):

```text
  **Auto-proposal**: `MatchJobs.autoPropose` (every 15 minutes, hourly in prod, `ndopify.match.auto-propose.cron`)
  has `MatchAutoProposalService.autoProposeDue` propose the `ACTIVE` matches of an `APPROVED` search whose listing is
  `PUBLISHED` and that the agent owns (`coBrokerage = FALSE`: a co-brokerage listing is proposed only when the agent
  decides to, `after-hours` being 0 so own inventory goes out at the next run): `batch-size` (100) matches per run,
  grouped by mandate, the 20 best-ranked per proposal (ties by score then id), through `MatchProposalService.propose` —
  so the customer gets the normal proposal e-mail and can accept/reject it. Once a mandate's proposal is committed,
  `MatchesAutoProposedEvent` → `MatchEventListener.onMatchesAutoProposed` has `MatchAutoProposedNotifier` tell its agent
  once, naming the customer and the proposed properties with a link to the mandate: Telegram through
  `MatchAutoProposedBotlet` when its chat is linked, `MatchAutoProposedMailet` otherwise and as the fallback of a failed
  send. A manual `POST /propose` sends no such notification. `SHORTLISTED`, `DISMISSED`, `PROPOSED`, `ACCEPTED`,
  `REJECTED` and `EXPIRED` are never touched; an agent answering meanwhile fails on `@Version` and skips that mandate.
  No new status nor flag: auto-proposals look like manual ones apart from the notification (logged per mandate).
```

- [ ] **Step 2: Check the paragraph against the code**

Run: `cd modules/ndopify-server && grep -n "Auto-proposal" -A14 CLAUDE.md`
Expected: the paragraph names `coBrokerage = FALSE`, `after-hours` 0, `MatchesAutoProposedEvent`, `MatchAutoProposedNotifier`, both classes and the manual-propose exception, all of which exist in the diff.

- [ ] **Step 3: Run the module's verification once more**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS — the doc change cannot break the build, but the step proves the branch's final state.

- [ ] **Step 4: Commit**

```bash
git add modules/ndopify-server/CLAUDE.md
git commit -m "docs(server): document own-only auto-proposal" -m "Refs #492" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```
