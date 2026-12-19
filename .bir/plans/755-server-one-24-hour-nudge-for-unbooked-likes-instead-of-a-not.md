# #755 One 24-hour nudge for unbooked likes instead of a notification on every like — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Stop telling the search's agent immediately on every public-page like; send one grouped 24-hour nudge per search for liked listings that still have no visit, over Telegram when linked and by e-mail otherwise, while keeping the customer booking-link e-mail, the mandate display and the existing proposal/48-hour notifications unchanged.

**Architecture:** `ndopify-server` only. A new nullable `T_MATCH.interest_at` marks matches accepted from a public-page interest; `MatchInterestService` stops calling `MatchInterestNotifier`. A new `MatchInterestNudgeService` finds due search mandates (at least one accepted interest with `interest_at`, no visit, answered at least `ndopify.match.interest-nudge.delay-hours` ago), loads every still-pending liked listing of each search in one transaction, and renders one grouped message through the evolved `MatchInterestNotifier` / `MatchInterestBotlet` / `MatchInterestMailet` (keeping the agent-mandate conversation thread). The existing 48-hour `MatchVisitAgentNudgeService` query excludes likes. No DTO, REST endpoint, web-app, template or customer e-mail change.

**Tech Stack:** Kotlin 2.3, Spring Boot, Spring Data JPA, Flyway, JUnit 5 + `kotlin.test`, `mockito-kotlin`, Maven with ktlint and JaCoCo.

**Spec:** [story #755](https://github.com/wutsi/ndopify-mono/issues/755) — original request, enriched context, acceptance criteria AC1–AC8, assumptions and scope. `UI: no`: server-built e-mail/Telegram notifications, no prototype.

## Global Constraints

- **BIND-1:** follow [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md). `ndopify-server` only; UI copy and messages are French, code, comments, KDoc and docs are English; assertions use `kotlin.test`, mocks use `mockito-kotlin`, tests mirror the main package.
- **SOC-1 / SOC-4 / DRY-1 / DRY-4 / KISS-1 / KISS-5:** `MatchInterestNudgeService` owns the nudge selection and marking; `MatchRepository` owns the queries; `MatchInterestNotifier` owns channel choice/fallback; `MatchInterestBotlet` and `MatchInterestMailet` own rendering. Reuse the existing notifier/botlet/mailet/conversation patterns and `MatchVisitReminderService.OPEN_VISIT_STATUSES` only where this plan names it; do not copy channel or formatting logic. No shared-module change.
- **TDD-1 / TDD-2 / TDD-7 / TDD-8:** write each new/updated test first and see it fail; assert observable behaviour (saved fields, selected rows, sent message/buttons, endpoint response/e-mails), not private helpers; every acceptance criterion has a test named `AC<n> - …` in the class that owns it; tests updated rather than loosened.
- **YAGNI-1 / YAGNI-2:** no DTO/endpoint/web/UI change, no new notification preference or channel, no backfill, no speculative config. Remove the now-unused immediate-notification dependency and dead code; evolve the existing interest notifier/botlet/mailet/template rather than adding a second notification stack.
- **DOC-2 / DOC-3 / DOC-7:** update every KDoc this change makes false (`MatchInterestService`, `MatchInterestNotifier`, `MatchInterestBotlet`, `MatchInterestMailet`, `MatchInterestEventListener`, `ExistingSearchInterestEvent`, `MatchService.acceptInterest`, `MatchEntity`, `MatchVisitAgentNudgeService`, `MatchRepository`, `MatchJobs`). Never narrate the feature in `AGENTS.md`.
- **TEN-1 / TEN-2 / TEN-3 / TEN-4 / TEN-6:** `MatchJobs` runs the nudge per active tenant with `TenantContext` set, removes it in `finally`; repository queries carry no manual `tenantId` predicate (Hibernate `@TenantId` filters); tests prove two tenants and an inactive tenant.
- **DATA-1 / DATA-2 / DATA-3 / DATA-7 / DATA-9:** new forward Flyway script adds the nullable `interest_at` column and its index, no backfill, compatible with the previous release; queries are bounded by `batch-size`, oldest due first.
- **OPS-7 / OPS-9 / OPS-10 / OPS-19:** the job is idempotent (`agentVisitNudgedAt`), processes a bounded batch per tenant, isolates one search's failure, has explicit defaults (`delay-hours: 24`, `batch-size: 100`, a cron enabled by default), and disables its cron in `application-qa.yml`.
- **SEC-4 / PRIV-2 / PRIV-13 / PRIV-19:** logs carry tenant/mandate/status/count identifiers, never customer personal data, bot token or Telegram URL; fixtures are synthetic.
- **Verification:**
  - focused: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='…' -Dsurefire.failIfNoSpecifiedTests=false`
  - final: `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo gate; endpoint tests need local MySQL with `root` and no password and SMTP on `localhost:1025`; lock `db`).

## Review Focus

1. **Likes excluded from the 48-hour job.** `findAgentVisitNudgeDue` must add `AND m.interestAt IS NULL`, and the new 24-hour path must only select `interestAt IS NOT NULL`; otherwise a like gets nudged twice or a proposal-accepted match gets the new 24-hour nudge.
2. **Any visit suppresses a like permanently.** The nudge queries use `NOT EXISTS (SELECT v.id FROM VisitEntity v WHERE v.matchId = m.id)` without a status filter; a requested, confirmed, completed, cancelled or expired visit all suppress, so a like that became a visit within 24 hours never nudges later. Do not use `OPEN_VISIT_STATUSES` here.
3. **Group boundary and batch.** Candidate search mandates are selected, bounded and ordered oldest first; then one transaction loads every pending unvisited liked match of that search (including a younger like of the same search) and sends one message and marks them together. A batch boundary must not split one search into two messages; a failure leaves all matches of that search unmarked for retry.
4. **Marking semantics.** Mark every included match with `agentVisitNudgedAt = now` and `modifiedAt = now` only after the notifier returns; mark even when it returns false (no channel), never when it throws. An optimistic-lock failure skips that search without failing the tenant run.
5. **No immediate notification, booking-link e-mail unchanged.** `MatchInterestService.registerInterest` must still publish `MatchInterestAcceptedEvent` when the match changed, and `proposeOrigin` must still publish it; it must not call the notifier, fetch the agent/customer for a notification, or send a second e-mail on an already accepted pair. The untrusted `proposeInterest` path is unchanged.
6. **Migration and pre-deployment rows.** `interest_at` is nullable with no backfill; existing rows stay null (they keep today's 48-hour behaviour) and a new like on an already-ACCEPTED match (`changed = false`) does not change it. Do not modify V43_0 or any earlier migration.
7. **Channel fallback and exact copy.** The notifier sends Telegram when a chat is linked, e-mail otherwise; a Telegram exception logs no bot token/URL and falls back to e-mail; a missing chat and blank agent e-mail returns false with no send. The botlet/mailet list every included listing with tenant-formatted prices; the e-mail keeps the `(agent, mandate)` conversation headers.

---

## File Structure

**Production (all under `modules/ndopify-server/src/main/`):**

- `resources/db/migration/common/V44_0__match-interest-at.sql` — new nullable `interest_at` column and index; expand-only, no backfill.
- `kotlin/com/wutsi/ndopify/match/server/domain/MatchEntity.kt` — `interestAt: Date?` and its comment.
- `kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt` — `accepted()` sets `interestAt = now`; KDoc notes like origin.
- `kotlin/com/wutsi/ndopify/match/server/service/MatchInterestService.kt` — stop notifying the agent on a like; keep customer `MatchInterestAcceptedEvent`; drop unused notifier/agent/customer dependencies.
- `kotlin/com/wutsi/ndopify/match/server/service/MatchInterestNotifier.kt` — grouped `send(matches, customer, agent): Boolean`, no-channel result and Telegram fallback.
- `kotlin/com/wutsi/ndopify/match/server/bot/MatchInterestBotlet.kt` — grouped Telegram text for one or several listings.
- `kotlin/com/wutsi/ndopify/match/server/mail/MatchInterestMailet.kt` + `resources/mail/match/interest.mjml` — grouped e-mail over the listing list, keeping conversation threading.
- `kotlin/com/wutsi/ndopify/match/server/dao/MatchRepository.kt` — two new interest-nudge queries; `findAgentVisitNudgeDue` excludes likes.
- `kotlin/com/wutsi/ndopify/match/server/service/MatchInterestNudgeService.kt` — new 24-hour nudge selection, grouping, marking and failure isolation.
- `kotlin/com/wutsi/ndopify/match/server/service/MatchVisitAgentNudgeService.kt` — KDoc reflects that likes are excluded from the 48-hour nudge.
- `kotlin/com/wutsi/ndopify/match/server/job/MatchJobs.kt` — new scheduled `nudgeInterestsWithoutVisit`.
- `resources/application.yml` — `ndopify.match.interest-nudge` defaults (`delay-hours: 24`, `batch-size: 100`, cron hourly).
- `kotlin/com/wutsi/ndopify/match/server/event/MatchInterestEventListener.kt`, `kotlin/com/wutsi/ndopify/mandate/server/event/ExistingSearchInterestEvent.kt` — KDoc only.

**Tests (all under `modules/ndopify-server/src/test/`):**

- `kotlin/com/wutsi/ndopify/match/server/service/MatchServiceTest.kt` — `AC1`/`AC6` marker assertions.
- `kotlin/com/wutsi/ndopify/match/server/service/MatchInterestServiceTest.kt` — immediate notification removed, customer event kept, origin/proposed paths unchanged.
- `kotlin/com/wutsi/ndopify/match/server/endpoint/CreateMandateEndpointTest.kt` — public-page existing-search flow no longer e-mails the agent; customer booking-link e-mail stays.
- `kotlin/com/wutsi/ndopify/match/server/service/MatchInterestNotifierTest.kt` — grouped signatures, channel fallback, no-channel result.
- `kotlin/com/wutsi/ndopify/match/server/bot/MatchInterestBotletTest.kt` — grouped Telegram text and buttons.
- `kotlin/com/wutsi/ndopify/match/server/mail/MatchInterestMailetTest.kt`, `MatchInterestTemplateTest.kt` — grouped e-mail context, template rendering and conversation threading.
- `kotlin/com/wutsi/ndopify/match/server/service/MatchInterestNudgeServiceTest.kt` — selection, grouping, visits, idempotence, no-channel/failure, batch and delay.
- `kotlin/com/wutsi/ndopify/match/server/job/InterestNudgeJobTest.kt` + `resources/db/test/match/InterestNudgeJob.sql` — end-to-end per-tenant job, one message per search, 48-hour exclusion, markers.
- `kotlin/com/wutsi/ndopify/match/server/job/MatchJobsTest.kt` — new job per active tenant.
- `resources/application-qa.yml` — new cron `-`.

---

### Task 1: Mark accepted public-page interests and stop the immediate agent notification

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V44_0__match-interest-at.sql`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/domain/MatchEntity.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchInterestService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchInterestServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/CreateMandateEndpointTest.kt`

**Interfaces:**
- Consumes: `MatchService.acceptInterest(mandateId: Long, listingId: Long): Interest?`, `MatchInterestService.registerInterest` / `proposeOrigin` / `proposeInterest`, `MatchInterestAcceptedEvent(matchId: Long, tenantId: Long)`, `ApplicationEventPublisher`.
- Produces:
  - `MatchEntity.interestAt: Date? = null` — set when `MatchService.acceptInterest` accepts/reopens the match; null on `proposeInterest` and on proposal acceptance.
  - `MatchInterestService(matchService, mandateService, eventPublisher, logger)` — no `MatchInterestNotifier`, `AgentService` or `CustomerService`.
  - Migration `V44_0__match-interest-at.sql`: `ALTER TABLE T_MATCH ADD COLUMN interest_at DATETIME DEFAULT NULL;` and `ALTER TABLE T_MATCH ADD INDEX IDX_MATCH_interest_nudge (status, interest_at, agent_visit_nudged_at);`

- [ ] **Step 1: Write the failing marker tests in `MatchServiceTest.kt`.**

Add to the existing accept/propose test class (use the existing `clock` and `givenInterest` helpers):

```kotlin
@Test
fun `AC1 - acceptInterest records when the customer liked the listing`() {
    givenInterest(score(0.9), null)

    service.acceptInterest(MANDATE_ID, LISTING_ID)

    val saved = argumentCaptor<MatchEntity>()
    verify(matchDao).save(saved.capture())
    assertEquals(Date(clock.millis()), saved.firstValue.interestAt)
}

@Test
fun `AC1 - proposeInterest does not mark an accepted like`() {
    givenInterest(score(0.9), null)

    service.proposeInterest(MANDATE_ID, LISTING_ID)

    val saved = argumentCaptor<MatchEntity>()
    verify(matchDao).save(saved.capture())
    assertNull(saved.firstValue.interestAt)
}
```

Also assert `assertNotNull(saved.firstValue.interestAt)` in an existing reopen test if useful; keep existing `answeredAt` assertions.

- [ ] **Step 2: Update `MatchInterestServiceTest.kt` and `CreateMandateEndpointTest.kt` tests first.**

In `MatchInterestServiceTest`, construct the service without `agentService`, `customerService` and `notifier`; remove the notifier mock and tests that verified the immediate notification. Keep/add:

```kotlin
@Test
fun `AC1 - a changed interest e-mails the customer and sends no agent notification`() {
    doReturn(Interest(match(), true)).whenever(matchService).acceptInterest(1L, 2L)

    assertEquals(9L, service.registerInterest(1L, 2L))

    verify(eventPublisher).publishEvent(MatchInterestAcceptedEvent(9L, 1L))
}
```

The removed `MatchInterestNotifier` dependency means the service has no notifier collaborator left to call; keep the existing `an already accepted match is neither notified nor e-mailed`, `proposeInterest e-mails the customer, never the agent`, and `proposeOrigin accepts the origin and e-mails the customer, never the agent` tests adjusted only for the removed constructor arguments, and label the booking-link/proposeOrigin cases `AC6 - …`.

In `CreateMandateEndpointTest`, change `the customer's own request accepts the listing on its existing search` to assert exactly one e-mail, to the customer, and none to the listing/search agent (the test currently waits for two and checks both recipients); name it with `AC1 - …` and keep the `ACCEPTED` assertion and `/match/` link assertion.

- [ ] **Step 3: Run the focused tests and see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MatchServiceTest,MatchInterestServiceTest,CreateMandateEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — `interestAt` unresolved, constructor mismatch, and the endpoint still sends the agent e-mail.

- [ ] **Step 4: Implement the marker and remove the immediate notification.**

Create the Flyway script with the nullable column and index above. Add `interestAt: Date? = null` to `MatchEntity` beside `answeredAt` with the comment:

```kotlin
// When the customer asked for the listing on its public page (MatchInterestService); null for a proposal-accepted match
val interestAt: Date? = null,
```

In `MatchService.accepted(...)` set `interestAt = now` and note it in `acceptInterest`'s KDoc. In `MatchInterestService`, delete `notify()`, the `notifier`, `agentService` and `customerService` constructor properties/imports; update the class/registerInterest/proposeOrigin KDoc to say the agent is not told immediately and the 24-hour nudge job owns that; keep the `MatchInterestAcceptedEvent` publish in `registerInterest` and `proposeOrigin` exactly when `interest.changed`.

- [ ] **Step 5: Run the focused tests and see them pass.**

Run: the Step 3 command. Expected: PASS.

- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-server/src/main/resources/db/migration/common/V44_0__match-interest-at.sql \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/domain/MatchEntity.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchInterestService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchInterestServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/CreateMandateEndpointTest.kt
git commit -m "feat(server): stop notifying the agent on every public-page like" -m "Refs #755"
```

---

### Task 2: Evolve the interest notifier, Telegram botlet, e-mail mailet and template into the grouped nudge

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchInterestNotifier.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchInterestBotlet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/mail/MatchInterestMailet.kt`
- Modify: `modules/ndopify-server/src/main/resources/mail/match/interest.mjml`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchInterestNotifierTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchInterestBotletTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/mail/MatchInterestMailetTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/mail/MatchInterestTemplateTest.kt`

**Interfaces:**
- Consumes: `AgentEntity`, `CustomerEntity`, `MatchEntity` (with `mandate` and `listing`), `AgentTelegramService.chatId(agentId): Long?`, `ListingTelegramLabels.titleAndPrice(listing, formatter)`, `TelegramClient.sendMessage(chatId, text, buttons)`, `MailService`, `MailBodyResolver`, `ListingImageService`, `LocationService`, `AgentConversationService.of(agentId, mandateId)` / `recordRoot(agentId, mandateId, messageId)`.
- Produces:
  - `MatchInterestNotifier.send(matches: List<MatchEntity>, customer: CustomerEntity, agent: AgentEntity): Boolean` — `true` when Telegram or e-mail was sent; `false` when the agent has no channel at all (no linked chat and `agent.party.email.isBlank()`, or Telegram fails and the agent has no e-mail); throws when Telegram fails and the e-mail fallback is also attempted and fails. Telegram failure is logged without token/URL and falls back to the e-mail.
  - `MatchInterestBotlet.send(matches: List<MatchEntity>, customer: CustomerEntity, agent: AgentEntity, chatId: Long)` — plain text via `TelegramClient`; all matches share one mandate; `tenant = tenantService.findById(matches.first().tenantId!!)`. Text: one match `👀 {customer} s'intéresse à une annonce` + one `labels.titleAndPrice` line; multiple `👀 {customer} s'intéresse à {n} annonces` + one `labels.titleAndPrice` line per match (in supplied order). Buttons: `Contacter sur WhatsApp` when the customer has a non-blank number, then `Voir le mandat` for `{partnerCentralUrl}/mandates/{mandate.id}` when non-blank, preserving the existing order and URLs.
  - `MatchInterestMailet.send(matches: List<MatchEntity>, customer: CustomerEntity, agent: AgentEntity)` — same `(agent, mandate)` conversation subject/message-id/in-reply-to/references and `recordRoot` behavior; context has `tenant_logo_url`, `tenant_name`, `recipient_name`, `customer_name`, `asset` (`un bien`/`un logement` for one match; `plusieurs biens`/`plusieurs logements` for several, from the first listing's type), `listings` = one map per match with `listing_title`, `image_url`, `price_label`, `price`, `place`, plus `mandate_url` and `whatsapp_url`.
  - `interest.mjml` loops `{{#listings}}` to render each listing's optional resized cover, title, `{{price_label}}` and place; keeps the existing greeting, `s'intéresse à {{asset}}.` wording, `Contactez-le pour organiser la visite.`, both buttons and sign-off.

- [ ] **Step 1: Write/update the failing unit tests first.**

In `MatchInterestNotifierTest`, build `matches = listOf(match, secondMatch)` and test:
- linked chat calls `botlet.send(matches, customer, agent, 99L)` and returns `true`, no mailet;
- unlinked chat e-mails through `mailet.send(matches, customer, agent)` and returns `true`;
- Telegram exception logs/falls back to `mailet.send(matches, customer, agent)` and returns `true`;
- no chat and blank `agent.party.email` returns `false` and calls neither `botlet` nor `mailet`.
Name the fallback test/relevant test with `AC7 - …` / `AC4 - …`.

In `MatchInterestBotletTest`, assert the exact outgoing `client.sendMessage` arguments for one listing (existing wording) and two listings:

```text
👀 Ray Sponsible s'intéresse à 2 annonces
Nice apartment - 150K/mois
Studio - 75K/mois
```

and assert the buttons (WhatsApp then mandate; no WhatsApp when absent; only WhatsApp without `partnerCentralUrl`), with `AC7 - …` / `AC2 - …` labels. Update all existing tests to pass `listOf(MatchEntity(..., mandate = mandate, listing = listing))` and the new `send(matches, customer, agent, chatId)` signature.

In `MatchInterestMailetTest`, assert the context's `listings` list for one and two matches (each with `listing_title`, `image_url`, `price_label`, `price`, `place`), `asset` (`un logement` / `un bien` / `plusieurs logements` / `plusieurs biens`), `mandate_url`/`whatsapp_url`, conversation headers and `recordRoot` on first/continuation; keep no-title, no-partner/no-WhatsApp and later-conversation tests. In `MatchInterestTemplateTest`, make `context` contain a `listings` list and keep/add single, multiple, sale, no-WhatsApp, no-photo/no-mandate tests; assert every listing's title and price appear for multiple matches. Label them `AC7 - …` (and `AC2 - …` for the grouped content).

- [ ] **Step 2: Run the focused tests and see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MatchInterestNotifierTest,MatchInterestBotletTest,MatchInterestMailetTest,MatchInterestTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — old signatures/context/one-listing assertions.

- [ ] **Step 3: Implement the grouped notifier, botlet, mailet and template.**

Update the three classes and `interest.mjml` to the interfaces above. Keep `MatchInterestNotifier`'s logging free of bot token/URL and customer personal data. Keep `MatchInterestMailet`'s KDoc stating the message lists every unbooked liked listing of the search and threads into the agent mandate conversation. Update each KDoc to the 24-hour grouped nudge semantics (no longer immediate).

- [ ] **Step 4: Run the focused tests and see them pass.**

Run: the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchInterestNotifier.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/bot/MatchInterestBotlet.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/mail/MatchInterestMailet.kt \
  modules/ndopify-server/src/main/resources/mail/match/interest.mjml \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchInterestNotifierTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/bot/MatchInterestBotletTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/mail/MatchInterestMailetTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/mail/MatchInterestTemplateTest.kt
git commit -m "feat(server): group unbooked likes into one interest nudge message" -m "Refs #755"
```

---

### Task 3: Add the 24-hour nudge queries and `MatchInterestNudgeService`

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/dao/MatchRepository.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchVisitAgentNudgeService.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchInterestNudgeService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchInterestNudgeServiceTest.kt`

**Interfaces:**
- Consumes: `MatchInterestNotifier.send(matches, customer, agent): Boolean` from Task 2; `MatchRepository`, `CustomerService.findById`, `AgentService.findById`, `TransactionTemplate`, `Clock`.
- Produces on `MatchRepository`:
  - `findAgentVisitNudgeDue(...)` gains `AND m.interestAt IS NULL` (KDoc: likes are handled by `MatchInterestNudgeService`).
  - `findInterestNudgeMandateIds(status: MatchStatus, before: Date, mandateStatus: MandateStatus, listingStatus: ListingStatus, page: Pageable): List<Long>` — distinct `m.mandate.id` where `m.status = :status`, `m.interestAt IS NOT NULL`, `m.agentVisitNudgedAt IS NULL`, `m.answeredAt <= :before`, mandate/listing statuses match, and `NOT EXISTS (SELECT v.id FROM VisitEntity v WHERE v.matchId = m.id)`; grouped by `m.mandate.id`, ordered `MIN(m.answeredAt) ASC, m.mandate.id ASC`, bounded by `page`.
  - `findInterestNudgeByMandate(mandateId: Long, status: MatchStatus, mandateStatus: MandateStatus, listingStatus: ListingStatus): List<MatchEntity>` — every match of that mandate with `status = :status`, `interestAt IS NOT NULL`, `agentVisitNudgedAt IS NULL`, matching mandate/listing statuses, no visit (any status), ordered `answeredAt ASC, m.id ASC`.
- Produces `MatchInterestNudgeService(dao, customerService, agentService, notifier, tx, clock, delayHours: Long, batchSize: Int)` with:
  - `fun nudgeDue(): Int` — computes `now`, selects candidate mandate ids with `before = Date(now.time - delayHours * HOUR_MILLIS)` and `PageRequest.of(0, batchSize)`, runs each in `tx.execute { nudgeMandate(id, now) }`, catches `ObjectOptimisticLockingFailureException` (info log) and any `Exception` (warn log), returns the count of `true` results.
  - `private fun nudgeMandate(mandateId: Long, now: Date): Boolean` — loads `dao.findInterestNudgeByMandate(...)` with `ACCEPTED`/`APPROVED`/`PUBLISHED`; returns false when empty; loads customer `matches.first().mandate.customerId` and agent `matches.first().agentId`; calls `notifier.send(matches, customer, agent)`; marks each match `copy(agentVisitNudgedAt = now, modifiedAt = now)` with `dao.save`; returns the notifier result. (Marking happens even when notifier returns false; an exception prevents marking.)

- [ ] **Step 1: Write `MatchInterestNudgeServiceTest.kt` first.**

Copy the `TransactionTemplate` mock pattern from `MatchVisitAgentNudgeServiceTest`; use a fixed `Clock` and `now = Date(clock.millis())`, `delayHours = 24`, `batchSize = 100`. Cover:
- `AC2 - nudges one search with every pending liked match in one message and marks them`: mock `findInterestNudgeMandateIds(ACCEPTED, now-24h, APPROVED, PUBLISHED, PageRequest.of(0, 100))` returning `[1L]`; `findInterestNudgeByMandate(1L, ACCEPTED, APPROVED, PUBLISHED)` returning `[match1, match2]`; assert `notifier.send([match1, match2], customer, agent)` once and both saved with `agentVisitNudgedAt = now`, `modifiedAt = now`, result `1`.
- `AC3 - a search with no eligible liked match is not selected / has its visited matches filtered by the query`: candidate query returns empty (no notifier/save) and separately mocked `findInterestNudgeByMandate` returns empty (result 0); the SQL integration test owns visit statuses.
- `AC4 - a notifier that reaches no channel still marks the search's matches`: notifier returns false; assert both saved and result 0.
- `AC4 - a failed send leaves every match of the search unmarked and other searches still go out`: first mandate notifier throws, second returns true; assert first's matches not saved, second saved, result 1, no exception escapes.
- `AC4 - an optimistic-lock failure skips one search and processes the next`: make first save throw `ObjectOptimisticLockingFailureException`; assert second still sent/marked and result 1.
- `AC8 - the configured delay moves the due boundary`: construct `MatchInterestNudgeService(..., delayHours = 48, ...)` and verify `findInterestNudgeMandateIds` is called with `Date(now.time - 48 * HOUR_MILLIS)`.
- `AC8 - a batch uses the configured batch size`: construct with `batchSize = 5` and verify `PageRequest.of(0, 5)`.
- Keep assertions on the notifier's arguments and `save` captures.

- [ ] **Step 2: Run the test and see it fail.**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MatchInterestNudgeServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — `MatchInterestNudgeService` and repository methods unresolved.

- [ ] **Step 3: Implement the repository queries, the 48-hour exclusion and `MatchInterestNudgeService`.**

Add the two `@Query` methods with named `@Param`s and KDoc, as in the interfaces above. Add `AND m.interestAt IS NULL` to `findAgentVisitNudgeDue` and refresh `MatchVisitAgentNudgeService`'s KDoc. Implement `MatchInterestNudgeService` exactly with the constructor/KDoc above; use `MatchVisitReminderService.OPEN_VISIT_STATUSES` only in the 48-hour service (not the new query); log only ids/statuses/counts.

- [ ] **Step 4: Run the test and see it pass.**

Run: the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/dao/MatchRepository.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchVisitAgentNudgeService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchInterestNudgeService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchInterestNudgeServiceTest.kt
git commit -m "feat(server): nudge unbooked likes once after 24 hours" -m "Refs #755"
```

---

### Task 4: Wire the scheduled job, add the integration job test and configuration, and finish the docs

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/job/MatchJobs.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml`
- Modify: `modules/ndopify-server/src/test/resources/application-qa.yml`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/event/MatchInterestEventListener.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/ExistingSearchInterestEvent.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/job/MatchJobsTest.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/job/InterestNudgeJobTest.kt`
- Create: `modules/ndopify-server/src/test/resources/db/test/match/InterestNudgeJob.sql`

**Interfaces:**
- Consumes: `MatchInterestNudgeService.nudgeDue(): Int` from Task 3; `MatchJobs.forEachTenant(job: String, unit: String, run: () -> Int)`.
- Produces:
  - `MatchJobs` constructor gains `private val interestNudgeService: MatchInterestNudgeService`; new method `@Scheduled(cron = "\${ndopify.match.interest-nudge.cron}") fun nudgeInterestsWithoutVisit() { forEachTenant("nudgeInterestsWithoutVisit", "mandate(s)") { interestNudgeService.nudgeDue() } }`.
  - `ndopify.match.interest-nudge`: `delay-hours: 24`, `batch-size: 100`, `cron: "0 0 * * * ?"` in `application.yml`; `cron: "-"` for `match.interest-nudge` in `application-qa.yml`.
  - `MatchInterestEventListener` and `ExistingSearchInterestEvent` KDocs describe the accepted match, the customer's booking-link e-mail and the delayed 24-hour agent nudge instead of an immediate agent message.

- [ ] **Step 1: Write the failing job/integration tests and fixture first.**

In `MatchJobsTest`, add `interestNudgeService = mock<MatchInterestNudgeService>()` to the `MatchJobs` constructor and add a test like the existing nudge test:

```kotlin
@Test
fun `AC8 - nudgeInterestsWithoutVisit - each active tenant, with its tenant set`() {
    doAnswer {
        tenants.add(TenantContext.get())
        3
    }.whenever(interestNudgeService).nudgeDue()

    jobs.nudgeInterestsWithoutVisit()

    assertEquals(listOf<Long?>(1L, 2L), tenants)
    assertNull(TenantContext.get())
}
```

Create `InterestNudgeJob.sql` (start from `NudgeAcceptedMatchesJob.sql`; keep clean.sql first in `@Sql`), with synthetic tenants/locations/parties/customers/agents/mandates/listings/matches, including:
- tenant 1, mandate 1 (APPROVED SEARCH, customer, agent): liked matches 1 and 2 on published listings, `interest_at` 25 h and 2 h ago, no visit (both must appear in one e-mail); liked match 3 on a published listing with a visit (keep one visited liked match per visit status REQUESTED, CONFIRMED, CHECKED_IN and COMPLETED, and an EXPIRED/CANCELLED one, all left out); liked match 4 already `agent_visit_nudged_at` set; liked match 5 on a RENTED listing; liked match 6 on a closed mandate; non-like match 7 (`interest_at` null) accepted 3 days ago with no visit (must not appear in the 24h job, must remain eligible for the 48h job);
- tenant 1 mandate 2 a liked match with its own visit only (no 24h e-mail);
- tenant 2 a due liked match (separate e-mail and mark);
- tenant 3 inactive a due liked match (never processed).
Use `DATE_SUB(UTC_TIMESTAMP(), INTERVAL …)` for times, as the existing nudge fixture does.

In `InterestNudgeJobTest` (`@SpringBootTest` through `BaseEndpointIntegrationTest`, autowire `MatchJobs` and `JdbcTemplate`), assert after `jobs.nudgeInterestsWithoutVisit()`:
- one e-mail to the tenant 1 agent (GreenMail), body names the customer, both included listing titles and tenant-formatted prices, mandate link and WhatsApp button/link; one e-mail to tenant 2; none to tenant 3;
- `agent_visit_nudged_at` is set on matches 1, 2 and tenant 2's match; null on visited, already-nudged, rented, closed, non-like and inactive matches;
- running the job twice sends no second e-mail;
- after the 24h job, `jobs.nudgeAcceptedWithoutVisitAgent()` does not nudge the liked matches (and does nudge the non-like due match), proving the 48h exclusion;
- add a fixture/test for one search with an old due like and a younger unvisited like of the same search: both appear in the single e-mail and both get marked.

Name the tests `AC2 - …`, `AC3 - …`, `AC4 - …`, `AC5 - …`, `AC8 - …`.

- [ ] **Step 2: Run the focused tests and see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MatchJobsTest,InterestNudgeJobTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — `MatchJobs` constructor/method and migration column/query setup missing.

- [ ] **Step 3: Implement the job, configuration and docs.**

Add the `MatchJobs` dependency/method and KDoc; add the `interest-nudge` block to `application.yml` (under `ndopify.match`, beside `agent-visit-nudge`) and the `cron: "-"` override to `application-qa.yml` (under `match`); update the two event KDocs; ensure no `AGENTS.md` narration.

- [ ] **Step 4: Run the focused tests and see them pass.**

Run: the Step 2 command. Expected: PASS.

- [ ] **Step 5: Run the full module verification and commit.**

Run: `mvn -pl modules/ndopify-server -am verify`
Expected: PASS (ktlint, all tests, JaCoCo coverage gate; local MySQL root/no password and SMTP on `localhost:1025`).

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/job/MatchJobs.kt \
  modules/ndopify-server/src/main/resources/application.yml \
  modules/ndopify-server/src/test/resources/application-qa.yml \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/event/MatchInterestEventListener.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/event/ExistingSearchInterestEvent.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/job/MatchJobsTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/job/InterestNudgeJobTest.kt \
  modules/ndopify-server/src/test/resources/db/test/match/InterestNudgeJob.sql
git commit -m "feat(server): schedule the 24-hour unbooked-likes nudge" -m "Refs #755"
```

---

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so no runner runs on TEST: the deployed 24-hour delivery and deployed configuration checks are `manual` with that reason, and the rest is pinned by the repository's tests (`covered`). Run the manual checks on TEST after deployment, using synthetic listings and an agent account with Telegram/e-mail as needed; the manual 24-hour check needs a search with liked listings and no visit.

```yaml
- ac: AC1
  type: covered
  title: A like no longer notifies the search's agent immediately
  note: CreateMandateEndpointTest (AC1), MatchInterestServiceTest and MatchServiceTest pin that a trusted existing-search interest records ACCEPTED, publishes the booking-link e-mail event and sends no immediate agent notification; the deployed environment cannot change that in-process decision.

- ac: AC2
  type: manual
  title: One 24-hour nudge per search lists every still-unbooked liked listing
  expect:
    - After a test customer likes one or more listings on the public page and no visit is booked on that search, the search agent receives no immediate Telegram or e-mail message.
    - After 24 hours the search agent receives exactly one message — over Telegram when linked, by e-mail otherwise — naming the customer and listing every liked listing of that search that still has no visit, with each title, tenant-formatted price and the applicable WhatsApp and Voir le mandat actions.
    - A liked listing on another search is not mixed into that message, and another search produces its own message.
  note: no runner on — the profile configures no qa.ui/qa.api; the 24-hour delay, the deployed scheduler and Telegram/SMTP delivery exist only on TEST and need 24 hours and real agent channels. InterestNudgeJobTest and MatchInterestNudgeServiceTest pin selection, grouping, content and fallback.

- ac: AC3
  type: covered
  title: A visit or an ineligible listing suppresses the nudge
  note: MatchInterestNudgeServiceTest and InterestNudgeJobTest pin that any visit status suppresses a like, a non-APPROVED mandate or non-PUBLISHED listing is excluded, and a search with no eligible liked listing sends no message; the deployed environment cannot alter the query's filters.

- ac: AC4
  type: covered
  title: The nudge is sent once and failures are isolated
  note: MatchInterestNudgeServiceTest and InterestNudgeJobTest pin idempotence across runs, marking for an agent with no channel, failed-send retry with other searches still processed, per-search isolation and the bounded oldest-first batch; this is deterministic job logic.

- ac: AC5
  type: covered
  title: Existing 48-hour agent nudge and proposal notifications stay as they are
  note: NudgeAcceptedMatchesJobTest and InterestNudgeJobTest pin that the 48-hour job excludes likes and still nudges non-like accepted matches; existing proposal/answer tests pin MatchAnsweredNotifier and the untrusted PROPOSED path unchanged.

- ac: AC6
  type: covered
  title: Customer booking-link e-mail and mandate display stay as they are
  note: MatchInterestServiceTest and CreateMandateEndpointTest (including the proposeOrigin case) pin MatchInterestAcceptedEvent and the ACCEPTED/answeredAt state for existing-search and origin likes; the customer e-mail template and mandate mapper are unchanged.

- ac: AC7
  type: covered
  title: Channel, content, actions and fallback of the nudge
  note: MatchInterestBotletTest, MatchInterestMailetTest, MatchInterestTemplateTest and MatchInterestNotifierTest pin the French event/property lines for one and several listings, tenant-formatted prices, conditional WhatsApp/Voir le mandat actions, e-mail conversation headers, Telegram-first/e-mail-otherwise channel choice and fallback; the notifier's log line carries only the mandate id, never the token or URL.

- ac: AC8
  type: manual
  title: The nudge job is scheduled, tenant-isolated and configurable
  expect:
    - On TEST the deployed ndopify.match.interest-nudge configuration has delay-hours 24, batch-size 100 and a live cron; the qa profile has cron disabled.
    - The job processes active tenants only, leaves inactive tenants untouched and never reads or writes another tenant's rows; changing the configured delay moves the due boundary.
  note: no runner on — the profile configures no qa.api/qa.ui; the deployed schedule and configured values are TEST's configuration. MatchJobsTest, MatchInterestNudgeServiceTest and InterestNudgeJobTest pin the defaults, delay override, batch size, tenant loop and isolation.
```
