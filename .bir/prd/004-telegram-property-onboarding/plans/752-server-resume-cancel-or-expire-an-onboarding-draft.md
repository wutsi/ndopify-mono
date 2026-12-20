# Server resume, cancel or expire an onboarding draft (#752) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #752 · **Epic:** #748 (PRD-004) · **Prerequisites:** #749, #750, #751 (merged)

**Goal:** An agent whose Telegram onboarding conversation was interrupted — at any step, for a Location or a Vente —
finds every answer kept, is offered *Reprendre* or *Recommencer* by a new `/ajouter` while the draft is active, can
return to the interrupted step on the next message, can discard it with `/annuler` or *Annuler*, and is told in French
when a draft untouched beyond the configured expiry window (48 h by default, set system-wide by
`ndopify.onboarding.draft.ttl-hours`) is discarded — creating nothing in every case and always leaving one active
draft per agent.

**Architecture:** `modules/ndopify-server` only, extending the channel-neutral `onboarding` domain delivered by
`#749`/`#750`/`#751`. The draft already stores each step and its answers; this slice adds an explicit expiry policy
from the system-wide `ndopify.onboarding.draft.ttl-hours` setting, one shared draft-discard path for
cancel/restart/expiry/cleanup that removes
the draft (and cascaded photo rows) then its temporary stored files, the draft-exists/resume/restart/cancel/expired
branches in
`OnboardingConversationService`, and `/annuler` plus the new semantic actions in the thin Telegram adapter. The
required copy and all new chat states are already in the approved PRD-004 prototype: **prototype delta: none**,
no designer dispatch. No DTO, REST endpoint, web app, PRD `README.md`/index, `AGENTS.md`, migration or `refdata` /
`TenantEntity` change.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, JPA/Hibernate multi-tenancy, MySQL/Flyway, JUnit 5 + `kotlin.test`,
`mockito-kotlin`, `MockitoBean`/`MockitoSpyBean`, Maven with ktlint and JaCoCo.

**Spec:** [story #752](https://github.com/wutsi/ndopify-mono/issues/752) — its enriched body (acceptance criteria
AC1–AC7, dependencies, risks, assumptions and prototype mapping) is the design artifact. `UI: yes` comes from
[PRD-004](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/README.md)
(status `ready`, Prototype column set in the PRD index). The approved prototype is
[`onboarding.html`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/prototype/onboarding.html),
with its design note
[`README.md`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/prototype/README.md);
every criterion maps to states already shown there — AC1 `resumed`; AC2 `draft-exists`, `resumed`, `draft-discarded`;
AC3 `cancelled` and *Annuler* on the `recap*`/`confirm-failed` states; AC4 `expired`; AC5/AC6 no screen; AC7 `entry`,
`recap*`, `confirm-failed`, `draft-exists`, `resumed`, `draft-discarded`, `cancelled`, `expired`. Follow the
prototype's French strings verbatim; the configured `ndopify.onboarding.draft.ttl-hours` hours replace the sample `48 h` in the `entry` intro,
and the `/position` reminder stays deferred to `#753`. The standing server prototype mirror
`docs/prototype/server/telegram-onboarding/` (created by `#750`, verified by `#751`) already contains these states; do
not edit `docs/prd/004-telegram-property-onboarding/prototype/` or `docs/prototype/server/mail/`. The previous slices'
plans are the baseline for every existing interface:
[749 plan](749-server-onboard-an-existing-rental-property-mandate-from-the.md),
[750 plan](750-server-onboard-an-existing-sale-property-mandate-from-the-ch.md),
[751 plan](751-server-attach-optional-photos-during-the-chat-onboarding.md).

## Global Constraints

- **Scope and module rules (BIND-1, SOC-1, SOC-3, SOC-4, KISS-1, YAGNI-1, YAGNI-2, DOC-2, DOC-3):**
  `modules/ndopify-server` only — the `onboarding` domain, `application.yml` and tests; no `refdata` change, no
  `T_TENANT` column/`TenantEntity` field and no Flyway migration; verify the standing prototype mirror is unchanged. No `ndopify-dto`, REST endpoint, web
  app, e-mail template, PRD `README.md`/index, `AGENTS.md`, `pom.xml` or CLI change; never narrate the feature in
  `AGENTS.md`. Follow [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and
  [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md):
  UI copy is French, code/comments/KDoc/tests are English; `kotlin.test` assertions and `mockito-kotlin` mocks; tests
  mirror the main package. The Telegram flow crosses no REST contract boundary, so no `ErrorCode`/`WutsiException` is
  invented.
- **Approved prototype and copy truth (DS-4, DS-5, PRIV-22, KISS-5):** the approved prototype is the baseline; no
  screen is redesigned and no new state is invented. Use the prototype's exact French strings for `draft-exists`,
  `resumed`, `draft-discarded`, `cancelled`, `expired`, *Reprendre*, *Recommencer*, *Annuler*, *Ajouter un bien* and
  the updated `entry` intro; the intro's `48 h` becomes the configured `ndopify.onboarding.draft.ttl-hours` hours. Copy must not promise the
  deferred `/position` reminder (`#753`) or proactive reminders. All new states live in the central `OnboardingCopy`,
  never in templates or the adapter.
- **Channel-neutral core and thin adapter (SOC-1, SOC-3, KISS-1, DRY-1):** package
  `com.wutsi.ndopify.onboarding.server` (`domain`, `dao`, `conversation`, `service`, `job`) must not import
  `com.wutsi.ndopify.platform.telegram.*`; only `onboarding.server.telegram` does. New semantic actions (`resume`,
  `restart`, `cancel`) are plain strings in `OnboardingActions`; the adapter keeps owning the `onb:` prefix, command
  parsing and Telegram mapping.
- **One draft per agent and system-wide expiry policy (OPS-19, DRY-1, KISS-1):** the global
  `ndopify.onboarding.draft.ttl-hours` key in `application.yml` (default `48`, documented there) is the single source
  of truth for the expiry window; the per-tenant `T_TENANT` column, its `TenantEntity` field and any migration for it
  are out of scope and must not be added. The existing `UNIQUE (tenant_id, agent_id)` on `T_ONBOARDING_DRAFT` remains
  the one-active-draft guarantee. A single `OnboardingDraftPolicy` reads the configured value and owns the
  cutoff/expiry rule used by the entry intro, every conversation interaction and the cleanup job; nothing hard-codes
  48 h in production code.
- **Resume, cancel, restart and expiry semantics (TDD-1, TDD-2, TDD-8, YAGNI-1, YAGNI-2):** every handled
  interaction on an active draft refreshes `modified_at` (last activity); a draft is expired when its `modified_at`
  is strictly before `now - policy.ttlHours()` (the configured `ndopify.onboarding.draft.ttl-hours` window). A next
  message, photo, button or `/ajouter` on an expired draft deletes
  it and its temporary photos, returns the French expired copy with *Ajouter un bien*, processes nothing and creates
  nothing. Cancelling/restarting/expiring never creates a customer, party, mandate or listing. `/ajouter` with an
  active draft offers *Reprendre*/*Recommencer* without resetting; *Reprendre* re-sends the interrupted step with
  `Reprenons : {summary}.` without changing state; *Recommencer* discards the draft and its photos and starts a fresh
  conversation at step 1 (no intro). `/annuler` with no draft sends no message; `/annuler` in a group or unlinked chat
  gets the same refusal/guidance as `/ajouter`.
- **Tenant context, isolation, privacy and deletion (TEN-1, TEN-2, TEN-3, TEN-4, TEN-5, TEN-6, AUTH-2, TRUST-4,
  SEC-1, SEC-4, PRIV-1, PRIV-2, PRIV-3, PRIV-13, PRIV-17, PRIV-19):** every webhook action still resolves the linked
  chat to tenant/agent, sets `TenantContext`, reopens the session and clears the context in `finally`; a draft,
  its resume/cancel/expiry and its temp photos are reachable only by that linked tenant+agent. Deleting a draft
  (cancel, restart, expiry, cleanup) removes the draft row (photo rows cascade), then its stored temp files
  best-effort; `#751`'s confirmation path already removes draft rows/temp files after commit; no file survives a
  discard. Owner data, answer text, chat ids, message text and photo
  paths/bytes never enter logs or error messages; fixtures use synthetic `.test` people. Every acceptance criterion
  has a unit or webhook integration test named `AC<n> - …` at its level.
- **Operations and configuration (OPS-4, OPS-7, OPS-14, OPS-18, OPS-19):** reuse `TelegramClient` and its configured
  timeouts; a failed interaction/command returns the existing `unavailable` copy, a failed confirmation the
  `confirm-failed` copy (both contain exceptions and log ids/outcomes only). The cleanup job keeps the per-tenant
  loop, catches each tenant's failure, logs ids/counts only and continues; `ndopify.onboarding.draft.ttl-hours` has a
  safe 48 h default in `application.yml`. The configured value applies to every tenant; no per-tenant override. No new
  dependency.
- **Verification:** focused
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`;
  final `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo; endpoint tests need local MySQL
  root/no password and GreenMail, lock `db`). Format with `mvn -pl modules/ndopify-server antrun:run@ktlint-format`.

## Review Focus

1. **A draft survives past its window, or is expired only by the job.** Every interaction (`start`, `onText`,
   `onAction`, `onPhoto`, `cancel`) must check the configured `ndopify.onboarding.draft.ttl-hours` window before
   processing input and discard an expired draft immediately; the cleanup job must use that same configured value
   through `OnboardingDraftPolicy` (not a hard-coded 48 or any per-tenant value), run per active tenant in its tenant
   context, and must keep fresh drafts/files of this and other tenants.
2. **A discard leaves an orphaned photo file, draft row or photo row.** Cancel, restart, expiry-on-interaction and
   cleanup must go through one deletion path: delete the draft row (cascading draft-photo rows), then delete stored
   temp files best-effort; a delete failure must not report success while the draft remains, and an interrupted
   restart cannot leave old answers/photos combined with a new draft. Confirmation keeps `#751`'s existing
   prepare/record/delete flow and deletes draft rows/temp files after commit.
3. **`/ajouter` still silently resets an active draft, or the stale path touches another draft.** A second
   `/ajouter` or *Ajouter un bien* with an active draft only offers *Reprendre*/*Recommencer*; nothing is changed
   until a choice; *Reprendre* changes no answer, step or photo; old draft answers/photos are gone only after
   *Recommencer*; forged or stale `resume`/`restart`/`cancel` actions from another tenant/chat/step change nothing.
4. **Resume works for the happy path only.** The next message must continue from every step of both Location and
   Vente (including the sale branch, photos, recap and edit picker) with earlier answers kept; *Reprendre* re-sends
   the current prompt (including step and buttons) with `Reprenons : {summary}.`; summary/cancel copy handles partial
   and empty drafts without showing `null`, IDs or another tenant's place names.
5. **Copy drifts from the approved prototype or promises deferred features.** Exact French strings must match the
   prototype states for `entry` (with the configured hours), `draft-exists`, `resumed`, `draft-discarded`, `cancelled`,
   `expired`, recap variants and `confirm-failed` (with *Annuler*); `Reprendre`/`Recommencer`/`Annuler` labels and
   eight-step labels stay exact; no `/position` reminder or proactive-reminder copy appears in this slice.
6. **Personal data or tenant data leaks through the new paths.** Captured onboarding logs over resume/cancel/expiry
   must contain no owner name/e-mail/WhatsApp, answer text, chat id, photo path or message body; `/annuler` in a
   group/unlinked chat resolves no tenant URL and changes nothing; a tenant-2 draft never appears in tenant 1's
   summary, resume, cancel or cleanup.

---

## File Structure

**Production (under `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/`):**

- `onboarding/server/domain/OnboardingDraftPolicy.kt` — configured `ndopify.onboarding.draft.ttl-hours` value and
  cutoff/expiry rule, shared by the intro copy, interactions and the cleanup job.
- `onboarding/server/conversation/OnboardingDraftSummary.kt` — summary fragment and eight-step number from a draft.
- `onboarding/server/conversation/OnboardingCopy.kt` — intro TTL line, draft-exists/resumed/draft-discarded/cancelled/
  expired strings, button labels.
- `onboarding/server/conversation/OnboardingActions.kt` — `RESUME`, `RESTART`, `CANCEL`.
- `onboarding/server/service/OnboardingDraftDiscardService.kt` — deletes the draft (photo rows cascade) then its
  stored temp photo files.
- `onboarding/server/service/OnboardingDraftCleanupService.kt` — configured expiry cutoff and discard via
  `OnboardingDraftDiscardService`, run for the active tenant in `TenantContext`.
- `onboarding/server/job/OnboardingJobs.kt` — per-active-tenant loop setting `TenantContext` and calling `expire()`.
- `onboarding/server/service/OnboardingConversationService.kt` — resume/restart/cancel/expiry branches, Annuler
  buttons on recap/confirm-failed, summary resolution, injected policy for intro TTL and expiry.
- `onboarding/server/telegram/OnboardingTelegramCommand.kt` — handles `/annuler` with the same chat gate.
- `onboarding/server/telegram/OnboardingTelegramCallbackHandler.kt` — verify draft-action routing/empty handling as
  needed (`onb:resume`, `onb:restart`, `onb:cancel`).
- `src/main/resources/application.yml` — keep `ndopify.onboarding.draft.ttl-hours: 48` as the single source of truth
  and the expiry cron; no tenant TTL column or migration.

**Tests (under `modules/ndopify-server/src/test/`):**

- `kotlin/com/wutsi/ndopify/onboarding/server/conversation/`: extend `OnboardingCopyTest.kt`; add
  `OnboardingDraftSummaryTest.kt`.
- `kotlin/com/wutsi/ndopify/onboarding/server/domain/`: add `OnboardingDraftPolicyTest.kt`.
- `kotlin/com/wutsi/ndopify/onboarding/server/service/`: add `OnboardingDraftDiscardServiceTest.kt`, update
  `OnboardingDraftCleanupServiceTest.kt`, extend/update the conversation sale/rental/edit/photo tests; add
  `OnboardingDraftLifecycleConversationTest.kt`.
- `kotlin/com/wutsi/ndopify/onboarding/server/job/OnboardingJobsTest.kt` — per-active-tenant cleanup isolation.
- `kotlin/com/wutsi/ndopify/onboarding/server/telegram/`: update `OnboardingTelegramCommandTest.kt`,
  `OnboardingTelegramCallbackHandlerTest.kt`, `TelegramOnboardingMappingTest.kt`.
- `kotlin/com/wutsi/ndopify/onboarding/server/endpoint/`: update the `#749`–`#751` endpoint tests/helpers and fixture;
  add `TelegramOnboardingDraftLifecycleEndpointTest.kt` (and a cancel/expiry isolation case in
  `TelegramOnboardingIsolationEndpointTest.kt`).
- `resources/db/test/onboarding/OnboardingFlowEndpoint.sql`, `OnboardingDraftRepository.sql` — remove any tenant TTL
  columns/values so every fixture tenant uses the configured default TTL; `clean.sql` already deletes draft photos
  before drafts from `#751`.

---

### Task 1: Port the approved draft, resume, cancel and expiry copy and summary formatting

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingDraftSummary.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingDraftSummaryTest.kt`
- Verify: `docs/prototype/server/telegram-onboarding/` matches the approved PRD-004 prototype (no edit expected).

**Interfaces:**
- Consumes: the `OnboardingCopy` style and helpers from `#749`/`#750`/`#751`, `OnboardingRules.typeLabel`,
  the transaction label helper delivered by `#750`, `OnboardingDraftEntity`, `OnboardingStep`, `ListingType`,
  `PropertyType`.
- Produces:
  - `OnboardingCopy` additions/replacements:
    ```kotlin
    const val DRAFT_META = "Brouillon en cours"
    const val REPRENDRE = "Reprendre"
    const val RECOMMENCER = "Recommencer"
    const val ANNULER = "Annuler"
    const val AJOUTER_UN_BIEN = "Ajouter un bien"

    fun intro(ttlHours: Int): String
    fun draftExists(summary: String, step: Int): String
    fun resumed(summary: String): String
    fun draftDiscarded(): String
    fun cancelled(summary: String): String
    fun expired(): String
    ```
    Exact strings (replacing `#749`'s intro constant):
    - `intro(48)` = `"Enregistrez le mandat d'un bien que vous gérez déjà pour un client. Votre client n'a rien à signer.\n\nVos réponses sont conservées 48 h ; envoyez /annuler pour effacer."`
      (`ttlHours` is interpolated, never hard-coded in production code).
    - `draftExists("Location · Appartement · Yaoundé — Bastos", 4)` = `"Vous avez un brouillon en cours :\n\nLocation · Appartement · Yaoundé — Bastos (étape 4 sur 8).\n\nReprendre ou recommencer ? Recommencer efface ce brouillon."`;
      blank summary → `"Vous avez un brouillon en cours (étape 4 sur 8).\n\nReprendre ou recommencer ? Recommencer efface ce brouillon."`
    - `resumed("Location · Appartement · Yaoundé — Bastos")` = `"Reprenons : Location · Appartement · Yaoundé — Bastos."`;
      blank summary → `"Reprenons."`
    - `draftDiscarded()` = `"Brouillon supprimé. Aucun mandat n'a été créé."`
    - `cancelled("Location · Appartement · Yaoundé — Bastos")` = `"Brouillon supprimé : Location · Appartement · Yaoundé — Bastos. Aucun mandat n'a été créé.\n\nEnvoyez /ajouter ou Ajouter un bien pour recommencer."`;
      blank summary → `"Brouillon supprimé. Aucun mandat n'a été créé.\n\nEnvoyez /ajouter ou Ajouter un bien pour recommencer."`
    - `expired()` = `"Ce brouillon a expiré. Envoyez Ajouter un bien pour recommencer."`
  - `OnboardingDraftSummary` (`object`):
    ```kotlin
    fun stepNumber(step: OnboardingStep): Int
    fun describe(
        draft: OnboardingDraftEntity,
        cityName: String?,
        neighbourhoodName: String?,
    ): String
    ```
    `stepNumber`: `TRANSACTION` → 1; `PROPERTY_TYPE`/`PROPERTY_TYPE_MORE` → 2;
    `CITY`/`CITY_LIST`/`NEIGHBOURHOOD_SECTOR`/`NEIGHBOURHOOD_LIST` → 3; `FACTS` → 4;
    `RENT`/`DEPOSIT`/`ADVANCE`/`LEASE_TERM`/`AVAILABILITY`/`AVAILABILITY_DATE`/`SALE_PRICE` → 5;
    `OWNER_FIRST_NAME`/`OWNER_LAST_NAME`/`OWNER_EMAIL`/`OWNER_WHATSAPP` → 6; `PHOTOS` → 7;
    `RECAP`/`EDIT_PICKER` → 8; `UNKNOWN` → 1. `describe` joins the answered parts in order: transaction label
    (`Location`/`Vente`) when `step != TRANSACTION` or any property/place answer is set (omitted for a brand-new
    draft still at `TRANSACTION`), type label from `OnboardingRules.typeLabel(propertyType)` when set, city and
    neighbourhood names when passed, with `" · "` between top-level parts and `" — "` between city and
    neighbourhood; absent parts are omitted; empty answers yield `""`. Reuse the `#750` transaction-label helper;
    do not add a second label map.
  - Tests:
    - `OnboardingCopyTest`: `AC7 - intro shows the configured conservation window and /annuler`
      (`intro(48)` equals the prototype sentence and `intro(24)` shows `24 h`); `AC7 - draft exists, resumed,
      discarded, cancelled and expired copy matches the prototype`; `AC7 - reopen, cancel and annuler labels are
      exact`; update the previous deferred-copy assertions to keep `/position` and proactive-reminder copy absent
      (remove the obsolete `48 h`/`/annuler`/`Annuler` absence assertions).
    - `OnboardingDraftSummaryTest`: `AC2 - a draft summary shows transaction, type, city and neighbourhood like the
      prototype` (`Location · Appartement · Yaoundé — Bastos`, `Vente · Maison · Douala — Bonapriso`); `AC2 -
      partial and empty drafts omit unanswered parts`; `AC3 - the cancelled summary drops the step suffix and all
      steps map to the eight-step numbers` (including `RECAP`/`EDIT_PICKER` → 8, `UNKNOWN` → 1).

- [ ] **Step 1: Verify the standing prototype mirror matches the approved prototype.** Run
  `diff -rq docs/prd/004-telegram-property-onboarding/prototype docs/prototype/server/telegram-onboarding`; if any
  approved state is missing, copy only the missing approved files from the PRD prototype into the standing mirror
  (never delete, never edit `docs/prd/.../prototype/` or `docs/prototype/server/mail/`). If it already matches, record
  that no prototype file changed. The states `draft-exists`, `resumed`, `draft-discarded`, `cancelled`, `expired`,
  `entry` and `Annuler` on recap/confirm-failed are already approved.
- [ ] **Step 2: Write the failing copy and summary tests** named above in `OnboardingCopyTest` and
  `OnboardingDraftSummaryTest`; run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingCopyTest,OnboardingDraftSummaryTest' -Dsurefire.failIfNoSpecifiedTests=false`;
  expected: FAIL — helpers/strings/object absent or old intro/deferred assertions.
- [ ] **Step 3: Implement `OnboardingCopy` additions and `OnboardingDraftSummary`** with the exact strings and
  mapping above; keep all existing progress and validation copy unchanged; no hard-coded TTL in production code.
- [ ] **Step 4: Run the tests and expect PASS** (same command).
- [ ] **Step 5: Commit.** `git add` the copy/summary files and tests (and mirror files only if missing and copied);
  commit `feat(server): port the draft resume, cancel and expiry onboarding copy`.

---

### Task 2: System-wide expiry window, draft discard and cleanup job

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingDraftPolicy.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingDraftDiscardService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingDraftCleanupService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/job/OnboardingJobs.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml` (keep/restore `ndopify.onboarding.draft.ttl-hours: 48`)
- Modify/Create tests: `onboarding/server/domain/OnboardingDraftPolicyTest.kt`,
  `onboarding/server/service/OnboardingDraftDiscardServiceTest.kt`,
  `onboarding/server/service/OnboardingDraftCleanupServiceTest.kt`,
  `onboarding/server/job/OnboardingJobsTest.kt`;
  `resources/db/test/onboarding/OnboardingDraftRepository.sql` (remove any tenant TTL column/values).

**Interfaces:**
- Consumes: the configured `ndopify.onboarding.draft.ttl-hours` key, `OnboardingDraftRepository.findByModifiedAtBefore`,
  `OnboardingPhotoService.list/deleteStored` from `#751`, `TenantService`, `TenantContext`, `DefaultKVLogger`/
  `KVLoggerThreadLocal`, the `#749` cleanup + job classes, and the `#751` file-deletion semantics.
- Produces:
  - `application.yml`: keep (or restore) the global key and cron:
    ```yaml
    onboarding:
        draft:
            ttl-hours: 48                  # An abandoned onboarding draft (and its temporary owner data) is purged after 48h
            expire:
                cron: "0 0 * * * ?"        # Every hour: purges the onboarding drafts abandoned past the configured TTL
    ```
    `ndopify.onboarding.draft.ttl-hours` is the single source of truth for every tenant; no tenant column or field.
  - `OnboardingDraftPolicy` (`@Service`, `onboarding.server.domain`):
    ```kotlin
    @Service
    class OnboardingDraftPolicy(
        @param:Value("\${ndopify.onboarding.draft.ttl-hours}") private val ttlHours: Int,
    ) {
        fun ttlHours(): Int = ttlHours
        fun cutoff(now: Date): Date = Date(now.time - ttlHours() * 3_600_000L)
        fun isExpired(draft: OnboardingDraftEntity, now: Date): Boolean =
            draft.modifiedAt.before(cutoff(now))
    }
    ```
    KDoc: the system-wide expiry window read from `ndopify.onboarding.draft.ttl-hours` (48 h in `application.yml`);
    a draft untouched strictly longer than that window is expired, at exactly the cutoff it is still active.
    Design choice (DEEP-7): one injected policy bean owns the configured value and rule so the entry intro,
    conversation and cleanup all read the same source; its dependency is pure in-process logic, so tests construct
    `OnboardingDraftPolicy(24/48/72)` directly without a fake (DEEP-5).
  - `OnboardingDraftDiscardService`:
    ```kotlin
    @Service
    class OnboardingDraftDiscardService(
        private val draftDao: OnboardingDraftRepository,
        private val photoService: OnboardingPhotoService,
    ) {
        /** Deletes the draft (draft-photo rows cascade), then its stored temp photo files best-effort. */
        fun discard(draftId: Long)
    }
    ```
    Implementation order: read `photoService.list(draftId)` paths, call `draftDao.deleteById(draftId)` (its
    repository transaction commits and cascades `T_ONBOARDING_DRAFT_PHOTO` rows), then
    `photoService.deleteStored(paths)`. A delete failure propagates before files are touched; never log paths/ids.
  - `OnboardingDraftCleanupService`:
    ```kotlin
    fun expire(): Int
    ```
    Constructor `(draftDao, discardService, policy, clock)`. Computes `policy.cutoff(Date(clock.millis()))`, loads
    `draftDao.findByModifiedAtBefore(cutoff)` for the tenant in `TenantContext`, discards each expired draft through
    `OnboardingDraftDiscardService.discard(draft.id!!)`, returns the purged count; one draft failure is logged with
    ids/count only and the run continues; no path/owner data in logs. **`expire()` is not wrapped in one outer
    transaction** — each `discard` calls `draftDao.deleteById` in its own committed repository transaction and only
    then deletes the temp files, preserving `#751`'s after-commit rule.
  - `OnboardingJobs`: keeps the active-tenant loop, per-tenant `TenantContext`, logger, failure isolation and
    `finally` cleanup unchanged; calls `cleanupService.expire()` once per active tenant. Every active tenant runs the
    same configured window in its own tenant context; the job does not read a tenant TTL.
  - Tests:
    - `OnboardingDraftPolicyTest`: `AC5 - the expiry cutoff is measured in the configured hours` (policy constructed
      with 48/24/72; `ttlHours()` returns the configured value; exact boundary not expired, one millisecond older
      expired; `cutoff` exact).
    - `OnboardingDraftDiscardServiceTest` (mock `OnboardingDraftRepository`/`OnboardingPhotoService`):
      `AC6 - discard deletes the draft then its stored photo files without logging paths` (order verified; delete
      failure propagates and `deleteStored` is never called).
    - `OnboardingDraftCleanupServiceTest` (update `#749`/`#751` tests, keep their file and log-privacy tests):
      `AC5 - cleanup purges drafts older than the configured window and keeps fresh drafts`;
      `AC5 - cleanup follows the configured window` (a service built with `OnboardingDraftPolicy(24)` purges a 30 h-old
      draft that a service built with `OnboardingDraftPolicy(48)` keeps); `AC5 - one draft discard failure does not
      stop the purge`; `AC6 - cleanup deletes stored photos of expired drafts and keeps fresh files`.
    - `OnboardingJobsTest`: `AC5 - the expiry job runs the cleanup once per active tenant in its tenant context and
      clears tenant context on failure` (tenants 1 and 2; verify `cleanupService.expire()` twice with each
      `TenantContext` set, failure on one tenant does not stop the other, no active tenant does nothing).
    - Drop any tenant TTL fixture rows (`OnboardingDraftRepository.sql`) and any tenant-column repository test; no
      Flyway migration or `TenantEntity` change.
- [ ] **Step 1: Write the failing unit tests** named above and clean the fixture of tenant TTL columns/values.
  Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingDraftPolicyTest,OnboardingDraftDiscardServiceTest,OnboardingDraftCleanupServiceTest,OnboardingJobsTest' -Dsurefire.failIfNoSpecifiedTests=false`;
  expected: FAIL — policy/config/signatures absent.
- [ ] **Step 2: Implement the configured policy, discard service, cleanup and job changes, and keep/restore
  `ndopify.onboarding.draft.ttl-hours: 48` in `application.yml`.** Add no migration, no `T_TENANT` column and no
  `TenantEntity` field; ensure `clean.sql` still deletes `T_ONBOARDING_DRAFT_PHOTO` before `T_ONBOARDING_DRAFT`
  (already true from `#751`).
- [ ] **Step 3: Run the focused tests and expect PASS** (same command), then
  `mvn -Pfast -pl modules/ndopify-server -am test-compile`.
- [ ] **Step 4: Commit.** `git add` the policy, services, job, config, fixtures and tests; commit
  `feat(server): use the configured onboarding draft expiry and share draft discard`.

---

### Task 3: Resume, restart, cancel and expiry in the channel-neutral conversation

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingActions.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationService.kt`
- Modify tests: `onboarding/server/service/OnboardingConversationServiceTest.kt`,
  `OnboardingSaleConversationServiceTest.kt`, `OnboardingConversationEditConfirmTest.kt`,
  `OnboardingSaleEditTransactionTest.kt`, `OnboardingPhotoConversationTest.kt`;
  create `onboarding/server/service/OnboardingDraftLifecycleConversationTest.kt`.

**Interfaces:**
- Consumes: `OnboardingDraftRepository`, `OnboardingDraftPolicy`, `OnboardingDraftDiscardService`,
  `OnboardingDraftSummary`, `OnboardingCopy` (`intro`, `draftExists`, `resumed`, `draftDiscarded`, `cancelled`,
  `expired`, labels), `OnboardingActions`, `LocationService.findByIdOrNull` (for city/neighbourhood summary names),
  `TenantService`, `OnboardingPhotoService`, `Clock`, and all `#749`/`#750`/`#751` step handlers/copy/recap builders.
- Produces:
  - `OnboardingActions` adds plain tokens: `const val RESUME = "resume"`, `const val RESTART = "restart"`,
    `const val CANCEL = "cancel"`; `START`, `CONFIRM`, `RETRY`, `SKIP`, `CONTINUE`, `MODIFY`, `RECAP` and edit/type/
    city/neighbourhood/transaction tokens stay unchanged.
  - `OnboardingConversationService` gains `discardService: OnboardingDraftDiscardService` and `policy: OnboardingDraftPolicy` (constructor) and keeps
    `start(agentId)`, `onText(agentId, text)`, `onAction(agentId, action)`, `onPhoto(agentId, photo)` signatures;
    adds `fun cancel(agentId: Long): ChatReply`. Shared private helpers:
    - `currentPrompt(agent, draft, tenant): ChatReply` re-sends the prompt for `draft.step` (including `PHOTOS`
      count/prompt state, `RECAP` recap+attestation with buttons, `EDIT_PICKER`, editing state and every question
      step) without changing the draft; use it for stale actions and `RESUME`.
    - `expireIfStale(draft): ChatReply?`: if `policy.isExpired(draft, Date(clock.millis()))`
      discard via `discardService.discard(draft.id!!)` and return the expired reply
      (`ChatMessage(OnboardingCopy.expired(), [ChatButton(OnboardingCopy.AJOUTER_UN_BIEN, action = START)])`);
      otherwise null.
    - `touch(draft): OnboardingDraftEntity` copies `modifiedAt = Date(clock.millis())` and saves; every handled
      interaction on an active draft (accepted answer/photo/edit, invalid/rejected answer re-prompt, stale action
      re-prompt, draft-exists/resume) refreshes it.
    - `summary(draft, tenant): String` resolves city/neighbourhood names with `LocationService.findByIdOrNull`
      (when ids set) and returns `OnboardingDraftSummary.describe(draft, cityName, neighbourhoodName)`.
    - `cancelDraft(draft, tenant): ChatReply`: computes summary and calls `discardService.discard(draft.id!!)`;
      returns one `ChatMessage(OnboardingCopy.cancelled(summary), [ChatButton(OnboardingCopy.AJOUTER_UN_BIEN,
      action = START)])`.
    - `start(agentId)`: keep the verified/KYC gate first; load existing draft for the agent:
      - expired → `discardService.discard`, expired reply (no new draft, nothing created);
      - active → touch (refreshes only `modifiedAt`), return `ChatMessage(OnboardingCopy.draftExists(summary,
        stepNumber), buttons = [Reprendre action RESUME, Recommencer action RESTART])` with meta `DRAFT_META`; no
        reset, no answer/step/photo change, no new row;
      - none → existing `#749`/`#750` creation of the draft at `TRANSACTION` (RENTAL default, no answers/photos)
        with `OnboardingCopy.intro(policy.ttlHours())` + transaction question.
    - `onText(agentId, text)`: keep slash-prefix null; null when no draft; expired → `expireIfStale` (do not process
      text); active → existing step processing with `touch`/saved `modifiedAt`.
    - `onAction(agentId, action)`: `START` → `start(agentId)`; no draft → null; load draft, check expiry first
      (expired → discard + expired reply for any action, including stale/unknown); active:
      - `RESUME` → touch and return `currentPrompt` with `OnboardingCopy.resumed(summary)` prepended to its first
        message text (state and answers unchanged);
      - `RESTART` → `discardService.discard(draft.id!!)`, save a fresh draft at `TRANSACTION` for the same agent
        (RENTAL default, all answers null, `editing=false`, `changingTransaction=false`, now timestamps), reply
        `ChatReply.of(ChatMessage(OnboardingCopy.draftDiscarded()), transactionPromptMessage)` (two messages, no
        intro, no old photos);
      - `CANCEL` → `cancelDraft(draft, tenant)`;
      - any other action → existing `#749`–`#751` behavior, expiry-checked and touched; stale/wrong-step actions
        re-send `currentPrompt` without other change.
    - `onPhoto(agentId, photo)`: null when no draft; expired → `expireIfStale` (nothing stored); active → existing
      `#751` photo flow with `touch`/saved `modifiedAt`.
    - `cancel(agentId)`: no draft → `ChatReply(emptyList())`; draft expired → discard + expired reply; active →
      `cancelDraft(draft, tenant)`.
    - Recap replies for Location, Vente, edited and transaction-converted recaps add
      `ChatButton(OnboardingCopy.ANNULER, action = CANCEL)` after *Modifier* (order *Confirmer*, *Modifier*,
      *Annuler*); `confirmFailed` adds *Annuler* after *Réessayer*; `unavailable` stays *Réessayer* only.
  - Tests:
    - `OnboardingDraftLifecycleConversationTest`:
      - `AC1 - an interrupted rental draft resumes its saved step on the next message` (walk to facts, interrupt,
        next answer advances to rent; earlier answers kept; no creation; repeat at photos and recap);
      - `AC1 - an interrupted sale draft resumes its saved step on the next message` (sale price/owner/photos path);
      - `AC2 - start with an active draft offers Reprendre and Recommencer without resetting it` (exact
        `draftExists` text with summary + `(étape 4 sur 8)`, buttons RESUME/RESTART, stored step/answers/photo
        rows unchanged with only `modifiedAt` refreshed, one draft row);
      - `AC2 - Reprendre re-sends the interrupted step with Reprenons and changes no answer` (Location and Vente;
        facts, photos, recap, edit picker; current prompt/buttons/meta preserved; only `modifiedAt` refreshed;
        no creation);
      - `AC2 - Recommencer discards the draft and its photos and starts fresh at step one` (old answers/photos
        cleared, `draftDiscarded` + transaction prompt, new draft only, no mandate/customer/listing);
      - `AC3 - cancel discards the active draft, summarizes it and creates nothing` (Location and Vente; partial
        summary fallback; `cancelled` copy + *Ajouter un bien* button action START; draft/photos gone);
      - `AC3 - cancel with no draft returns no messages` (`ChatReply(emptyList())`);
      - `AC3 - recap variants and confirmation failure offer Annuler and cancel the draft` (buttons
        *Confirmer*/*Modifier*/*Annuler* and *Réessayer*/*Annuler*; tapping CANCEL discards draft, nothing created);
      - `AC4 - a draft older than the configured window expires on the next message, photo, action or start`
        (each entry point returns exact `expired` copy + START button, processes nothing, deletes draft/photos,
        creates nothing);
      - `AC4 - a draft inside the configured window resumes normally`;
      - `AC5 - intro and expiry use the configured ttl-hours` (service built with `OnboardingDraftPolicy(24)` shows 24 h
        and expires a 25 h-old draft; with `OnboardingDraftPolicy(72)` a 50 h-old draft stays active; no hard-coded 48);
      - `AC6 - stale or forged resume, restart and cancel actions change nothing` (no draft → null/empty; wrong
        action does not alter draft/answers/photos);
      - `AC7 - no position reminder or proactive-reminder copy appears in draft lifecycle replies`.
    - Update `#749`–`#751` conversation/edit/photo tests: intro now includes the conservation/`/annuler` line;
      `start` with an existing draft now expects `draft-exists` (the old `#751` restart test drives RESTART instead of
      assuming `/ajouter` resets); recap/confirm-failed expected button lists include *Annuler*; deferred-copy
      assertions keep only `/position` absent.
- [ ] **Step 1: Write/update the failing unit tests** named above; run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingDraftLifecycleConversationTest,OnboardingConversationServiceTest,OnboardingSaleConversationServiceTest,OnboardingConversationEditConfirmTest,OnboardingSaleEditTransactionTest,OnboardingPhotoConversationTest' -Dsurefire.failIfNoSpecifiedTests=false`;
  expected: FAIL — actions/helpers/branch behaviors absent.
- [ ] **Step 2: Implement the actions, service helpers and branches** as in Interfaces; keep the core package free
  of Telegram imports; never create customer/mandate/listing outside `Confirmer`.
- [ ] **Step 3: Run the tests and expect PASS** (same command).
- [ ] **Step 4: Commit.** `git add` the two production files and tests; commit
  `feat(server): resume, restart, cancel or expire an onboarding draft`.

---

### Task 4: Telegram `/annuler` command and draft-action routing

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCommand.kt`
- Modify/verify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCallbackHandler.kt`
  and `TelegramOnboardingMapping.kt` (empty reply mapping and draft-action routing).
- Modify tests: `onboarding/server/telegram/OnboardingTelegramCommandTest.kt`,
  `OnboardingTelegramCallbackHandlerTest.kt`, `TelegramOnboardingMappingTest.kt`.

**Interfaces:**
- Consumes: the `#749` `OnboardingTelegramCommand` `/ajouter`/plain-text/media pattern (`TelegramCommand`,
  `AgentTelegramService.findByChatId`, `TenantSessionScope.reopen`, `TenantContext`), `TelegramOnboardingMapping`,
  `OnboardingTelegramCallbackHandler` (`handles(data)` for `onb:`), the new
  `OnboardingConversationService.cancel(agentId)` and `onAction` branches, `OnboardingActions`.
- Produces:
  - `OnboardingTelegramCommand.replyTo`: parse the command head case-insensitively with optional `@bot` suffix;
    handles `/ajouter` as delivered and adds `/annuler`:
    - non-private chat → existing group-refusal copy + `Ouvrir la discussion privée` URL
      `https://t.me/$botUsername`; nothing changed, nothing created;
    - private unlinked chat → existing unlinked linking-steps copy (no tenant URL); nothing changed;
    - private linked chat → run in `TenantContext` + `TenantSessionScope.reopen()`:
      `TelegramOnboardingMapping.toReply(conversation.cancel(link.agentId))`; map an empty `ChatReply` to an empty
      `TelegramReply` so no message (and no default `OK`) is sent; on any exception log ids/action/outcome only and
      return `TelegramOnboardingMapping.toReply(conversation.unavailable())`; always remove `TenantContext` in
      `finally`;
    - other slash commands (`/start`, etc.) stay unconsumed (return null); message text/caption is never logged.
  - `OnboardingTelegramCallbackHandler`: callbacks with `onb:` route to the conversation as delivered; a
    `resume`/`restart`/`cancel` callback with no draft is ignored silently (as other non-`START` actions), while
    `START` still starts; when the conversation returns the expired reply for an expired draft, the adapter sends it
    (keyboard removal/answer-callback flow unchanged); exceptions still return `unavailable` (confirm keeps its
    `confirm-failed` special case).
  - `TelegramOnboardingMapping.toReply` maps an empty `ChatReply` to `TelegramReply(emptyList())`; every new
    action's `onb:<action>` callback data stays ≤ 64 UTF-8 bytes.
  - Tests:
    - `OnboardingTelegramCommandTest`: `AC3 - /annuler in a linked private chat cancels the draft in its tenant
      context and clears the context`; `AC3 - /annuler in a group or unlinked chat changes nothing` (existing
      refusal/guidance copy, no tenant URL); `AC3 - /annuler with no draft sends no message` (empty reply, not
      default `OK`); `AC3 - a /annuler failure replies unavailable and logs no personal data`;
      `AC2 - /ajouter with an existing draft maps the Reprendre/Recommencer buttons`; existing `/ajouter`/text/media
      tests kept passing.
    - `OnboardingTelegramCallbackHandlerTest`: `AC2 - onb:resume and onb:restart call the conversation and remove the
      tapped keyboard`; `AC3 - onb:cancel cancels the draft and sends the cancelled reply`;
      `AC6 - resume, restart and cancel callbacks from another chat, group or no draft change nothing` (include forged
      unknown action); `AC4 - a callback on an expired draft sends the expired reply and creates nothing`;
      `AC4 - an exception in a draft action replies unavailable, answers once and clears TenantContext`; existing
      `AC8` confirm-failure tests preserved.
    - `TelegramOnboardingMappingTest`: `AC7 - an empty reply maps to no outgoing message and action callback data
      stays within 64 bytes`.
- [ ] **Step 1: Write/update the failing adapter tests** named above; run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingTelegramCommandTest,OnboardingTelegramCallbackHandlerTest,TelegramOnboardingMappingTest' -Dsurefire.failIfNoSpecifiedTests=false`;
  expected: FAIL — `/annuler`/empty mapping not implemented.
- [ ] **Step 2: Implement `/annuler` handling, empty mapping and any callback-routing adjustment**; keep the thin core/
  adapter boundary and log only ids/actions/outcomes.
- [ ] **Step 3: Run the tests and expect PASS** (same command).
- [ ] **Step 4: Commit.** `git add` the adapter files and tests; commit
  `feat(server): handle /annuler and draft actions in Telegram`.

---

### Task 5: End-to-end webhook tests, existing-flow regression and final verification

**Files:**
- Modify: `modules/ndopify-server/src/test/resources/db/test/onboarding/OnboardingFlowEndpoint.sql` (drop any tenant
  TTL columns/values; both fixture tenants use the configured default; do not edit migrations).
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingDraftLifecycleEndpointTest.kt`.
- Modify existing endpoint tests/helpers under
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/`:
  `AbstractTelegramOnboardingEndpointTest.kt`, `TelegramOnboardingEntryEndpointTest.kt`,
  `TelegramOnboardingConversationEndpointTest.kt`, `TelegramOnboardingConfirmEndpointTest.kt`,
  `TelegramOnboardingConfirmFailureEndpointTest.kt`, `TelegramOnboardingIsolationEndpointTest.kt`,
  `TelegramOnboardingSaleEndpointTest.kt`, `TelegramOnboardingSaleConfirmEndpointTest.kt`,
  `TelegramOnboardingPhotosEndpointTest.kt`, `TelegramOnboardingPhotoConfirmEndpointTest.kt`.
- Add helpers to `AbstractTelegramOnboardingEndpointTest` for setting a draft's `modified_at` (repository or SQL) and
  inspecting stored temp files through the test storage setup from `#751`.

**Interfaces:**
- Consumes: the `#749`–`#751` webhook test base/helpers (`sendText`, `tap`, `sendPhotoMessage`,
  `TelegramClient` captor, `@MockitoBean Clock` at `2026-12-18T10:00:00Z`, MySQL repositories, GreenMail, storage),
  fixture tenants 1 and 2 (both using the configured default 48 h), verified agents/chats, and production code from
  Tasks 1–4.
- Produces:
  - `TelegramOnboardingDraftLifecycleEndpointTest`:
    - `AC1 - an interrupted rental draft resumes on the next webhook message at the saved step` (walk to facts,
      assert saved draft, send facts answer → rent prompt, earlier answers kept, no party/customer/mandate/listing);
    - `AC1 - an interrupted sale draft resumes on the next webhook message at the saved step` (sale price → owner →
      photos flow across interrupted updates);
    - `AC2 - a second /ajouter offers Reprendre and Recommencer without changing the draft` (assert exact copy,
      summary + step, `onb:resume`/`onb:restart`, stored step/answers/photos unchanged, one row);
    - `AC2 - Reprendre re-sends the interrupted step and Recommencer starts fresh` (tap resume → `Reprenons : …` +
      current prompt and step/answers unchanged; tap restart → discard copy + transaction question, old draft/photos
      cleared, new draft only);
    - `AC3 - /annuler and the Annuler button discard the draft and its photos and create nothing` (from a mid-flow
      photo draft and from the recap/confirm-failed `Annuler` action; cancelled summary copy + `Ajouter un bien`
      action; draft/photo rows and stored temp files gone, no records; then START starts fresh);
    - `AC3 - /annuler in a group, unlinked chat or with no draft changes nothing` (no records, no reply for no draft);
    - `AC4 - a draft untouched beyond the configured window expires on the next message with the French explanation`
      (make draft older than the configured 48 h via repository/SQL; next text/photo/action returns exact `expired`
      reply + `Ajouter un bien`, input not processed, draft/photos/files deleted, no records);
    - `AC4 - a draft inside the configured window resumes normally` (47 h-old draft still resumes);
    - `AC5 - every tenant uses the same configured window` (a 48 h + 1 min-old draft expires for both tenant 1 and
      tenant 2 via webhook; a 47 h-old draft survives for both, proving the system-wide TTL and no per-tenant
      difference);
    - `AC6 - another tenant's chat and forged actions cannot resume, restart, cancel or expire a draft` (chat 2000
      cannot touch tenant 1 draft; captured onboarding logs during resume/cancel/expiry contain no owner
      name/e-mail/WhatsApp, answer text, chat id, message body or temp photo path);
    - `AC7 - entry intro, draft states, recap Annuler button and expired copy match the prototype` (exact French
      strings for the configured 48 h on both tenant 1 and tenant 2; no `/position` reminder or proactive-reminder
      copy).
  - Updated existing endpoint tests: `/ajouter` entry intro expects the conservation/`/annuler` line; the `#751`
    restart test now walks draft-exists → `onb:restart`; recap/confirm-failed button assertions include *Annuler*;
    all Location and Vente creation, photo, handoff, failure and isolation assertions remain.
  - Update `TelegramOnboardingIsolationEndpointTest` with the new resume/cancel/expiry paths and log capture.
- [ ] **Step 1: Clean the fixture of tenant TTL columns/values and write/update the endpoint tests** above; run the
  focused onboarding endpoint tests against local MySQL/GreenMail and see the missing behavior/failures.
- [ ] **Step 2: Fix production code only if a test exposes a bug** (never loosen an assertion to make it pass); run the
  focused onboarding endpoint tests and expect PASS.
- [ ] **Step 3: Run the full server verification** `mvn -pl modules/ndopify-server -am verify` (format first with
  `mvn -pl modules/ndopify-server antrun:run@ktlint-format` if ktlint complains); expect BUILD SUCCESS including
  the JaCoCo gate.
- [ ] **Step 4: Scope and copy audit.** `git status --short` and `git diff --stat origin/main` show only
  `modules/ndopify-server` (onboarding packages, `application.yml` with `ndopify.onboarding.draft.ttl-hours` kept,
  tests) and any verified standing-prototype files; no `ndopify-dto`, web app, PRD `README.md`/index, `AGENTS.md`,
  `pom.xml` or CLI change; no `refdata`/`TenantEntity` change and no Flyway migration; grep that
  `onboarding/{domain,dao,conversation,service,job}` imports no `platform.telegram` class; grep for
  `/position`/proactive-reminder copy and confirm none appear; grep logs for owner/chat/message/photo path fields;
  confirm no hard-coded `48 h` or TTL value in production code outside `application.yml` (intro and expiry come from
  `OnboardingDraftPolicy`), and no remaining `onboarding_draft_ttl_hours`/`onboardingDraftTtlHours` references.
- [ ] **Step 5: Commit.** `git add` the fixture/tests and any production fix; commit
  `test(server): cover onboarding draft resume, cancel and expiry end to end`.

---

## QA

```yaml
- ac: AC1
  type: manual
  title: An interrupted rental or sale conversation resumes at the interrupted step on the next message
  note: Telegram chat interruption and the next-message resume need a real bot conversation; the ui/api runners are off in the profile (verify in TEST Telegram).
  prototype: docs/prd/004-telegram-property-onboarding/prototype/onboarding.html
- ac: AC2
  type: manual
  title: Starting again while a draft is open offers Reprendre or Recommencer
  note: Telegram inline buttons and the resume/restart flow cannot be driven by the ui/api runners (both off); verify in TEST Telegram.
  prototype: docs/prd/004-telegram-property-onboarding/prototype/onboarding.html
- ac: AC3
  type: manual
  title: /annuler or Annuler discards the draft and explains what was discarded
  note: The Telegram /annuler command and inline Annuler action need a real bot chat; no runner is active in the profile.
  prototype: docs/prd/004-telegram-property-onboarding/prototype/onboarding.html
- ac: AC4
  type: manual
  title: A draft untouched beyond the expiry window is discarded on the next interaction and explained in French
  note: The bot's French expiry reply after the window needs a real Telegram chat; the server-side expiry logic and tests are covered by AC4 tests, and no runner is active in the profile.
  prototype: docs/prd/004-telegram-property-onboarding/prototype/onboarding.html
- ac: AC5
  type: covered
  title: The expiry window is 48 hours by default, configured system-wide, and enforced by the cleanup job
  note: The configured ndopify.onboarding.draft.ttl-hours key, the cutoff boundary, per-active-tenant cleanup isolation and the scheduled job are proved by AC5 unit, service and job tests; TEST configuration adds nothing the tests do not already exercise.
- ac: AC6
  type: covered
  title: Drafts stay tenant/agent isolated and deleted photos leave no data behind or in logs
  note: Tenant/agent isolation, forged/stale actions, temp file cleanup and personal-data-free logs are proved by AC6 unit and webhook integration tests; no deployed dependency changes them.
- ac: AC7
  type: manual
  title: French copy and buttons match the approved prototype across entry, draft, cancel and expiry states
  note: Bot message copy and inline button layout need a real Telegram chat; the ui/api runners are off in the profile (verify in TEST Telegram).
  prototype: docs/prd/004-telegram-property-onboarding/prototype/onboarding.html
```
