# Server onboard an existing rental property mandate from the chat (#749) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #749 · **Epic:** #748 (PRD-004) · **Blocked by:** none

**Goal:** A linked, KYC-verified agent starts `/ajouter` in a private Telegram chat, answers the Location onboarding
conversation one French question at a time, reviews and corrects the recap, and confirms; the server creates atomically
(or reuses) the customer, an active LISTING rental mandate assigned to the agent with the recorded attestation, and its
prefilled DRAFT listing, then hands off to the mandate page with an option to add another property.

**Architecture:** `ndopify-server` only. A new channel-neutral `onboarding` domain owns the conversation state machine,
the temporary per-agent draft (`T_ONBOARDING_DRAFT`), French copy, validation parsers and the atomic creation service;
it returns plain message/button/link values and imports no Telegram type. A thin Telegram adapter implements the
existing `TelegramCommand` and `TelegramCallbackHandler` contracts, resolving the linked chat to tenant/agent and
translating updates and buttons; small additive extensions to `platform/telegram` add chat type, reply messages with
buttons, callback routing and `setMyCommands`. The mandate domain gains `createOnboarded` (status `APPROVED`, `agentId`
set, no contract, no events), the listing domain gains a system-facing DRAFT creation that accepts bathrooms, and the
mandate records the attestation text, timestamp and channel. No DTO, REST endpoint, web app, or contract change.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, JPA/Hibernate multi-tenancy, MySQL/Flyway, JUnit 5 + `kotlin.test`,
`mockito-kotlin`, `MockitoBean`/`MockitoSpyBean`, Maven with ktlint and JaCoCo.

**Spec:** [story #749](https://github.com/wutsi/ndopify-mono/issues/749) — its enriched body (acceptance criteria
AC1–AC10, assumptions and scope) is the design artifact. `UI: yes` comes from
[PRD-004](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/004-telegram-property-onboarding/README.md)
(status `ready`, Prototype column set in the PRD index). The approved prototype is
[`docs/prd/004-telegram-property-onboarding/prototype/onboarding.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/004-telegram-property-onboarding/prototype/onboarding.html),
with its design note
[`docs/prd/004-telegram-property-onboarding/prototype/README.md`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/004-telegram-property-onboarding/prototype/README.md);
every criterion maps to its states as recorded in the story (AC1 `entry`/`unlinked`/`unverified`/`group`/`menu`; AC2
type/place states; AC3 facts/terms/invalid states; AC4 availability states; AC5 owner/unavailable states; AC6
recap/modify/edited; AC7 no screen; AC8 handoff/confirm-failed; AC9/AC10 no screen). Slice-deferred prototype elements
(transaction/Vente `#750`, photos `#751`, draft/resume/cancel/expiry `#752`, position reminder `#753`) are omitted with
their copy; **prototype delta: none**, no designer dispatch. Follow the prototype's French strings verbatim for every
state it shows; the only authored additions are listed in Task 3.

## Global Constraints

- **Scope and module rules (BIND-1, SOC-1, SOC-3, SOC-4, YAGNI-1, YAGNI-2):** `modules/ndopify-server` only
  (`onboarding` domain, small additive changes to `mandate`, `listing`, `refdata` and `platform/telegram`), plus
  `application.yml` and `clean.sql`. No `ndopify-dto`, REST endpoint, web app, e-mail template, PRD `README.md`, PRD
  index, `AGENTS.md` or `pom.xml` change; never narrate the feature in `AGENTS.md`. Follow
  [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and
  [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md):
  errors are `WutsiException`/`ErrorCode` only where an API boundary is crossed (the Telegram flow has no REST
  contract); UI copy is French, code/comments/KDoc/tests are English; `kotlin.test` assertions and `mockito-kotlin`
  mocks; tests mirror the main package.
- **Channel-neutral core and thin adapter (SOC-1, KISS-1, KISS-5, DRY-1):** package `com.wutsi.ndopify.onboarding.server`
  (domain, dao, conversation, service, job) must not import `com.wutsi.ndopify.platform.telegram.*`; only
  `onboarding.server.telegram` does. The core accepts text or semantic action strings and returns `ChatReply` of
  `ChatMessage`/`ChatButton`/`ChatLink`; the adapter owns the `onb:` callback prefix and Telegram mapping only.
- **Scope of the conversation (YAGNI-1):** Location is implicit; the first question is the property type. There is no
  transaction question/Vente branch, no photos step/section, no `/annuler`/resume/discard/expired states, and no
  position reminder in this story. Copy must never promise them (`DS-4`): omit *Vos réponses sont conservées 48 h ;
  envoyez /annuler pour effacer.*, the *Annuler* buttons, the Photos recap row and the `/position` reminder. Progress
  labels count six Location steps (`Étape 1 sur 6 · Type de bien` … `Étape 5 sur 6 · Propriétaire`; recap has meta
  `Récapitulatif`), matching the prototype's 8-step sequence once `#750` and `#751` insert their steps.
  Type choices stay the approved prototype's verbatim list (including *Terrain* and *Immeuble*); category is derived
  (residential: Appartement, Maison, Villa, Studio, Chambre, Duplex, Immeuble, Terrain; commercial: Local commercial,
  Bureau, Entrepôt).
- **Tenant context and isolation (TEN-1, TEN-2, TEN-3, TEN-4, TEN-5, TEN-6, TEN-8, AUTH-1, AUTH-2, AUTH-3, AUTH-4,
  TRUST-4):** the webhook carries no JWT and no tenant; every Telegram handler resolves the global
  `T_AGENT_TELEGRAM` row by chat id, sets `TenantContext` and calls `TenantSessionScope.reopen()` before touching
  tenant data, and removes `TenantContext` in `finally`. Every new table carries `@TenantId`/`tenant_id` from its
  first migration with its unique `(tenant_id, agent_id)` and `modified_at` indexes. A draft is reachable only by its
  own linked tenant+agent; stale/forged callback actions change nothing; only cities/neighbourhoods of the tenant's
  country and neighbourhoods whose parent is the chosen city are storable.
- **Atomic creation and contract purity (API-1, API-2, API-3, API-6, DATA-1, DATA-2, DATA-3, DATA-5, TDD-1, TDD-2,
  TDD-8):** one new forward migration `V45_0` adds nullable columns/table only; no existing migration is edited. On
  confirm, party/customer + mandate + listing + draft deletion run in one `@Transactional(rollbackOn = [Exception::class])`
  creation service; any failure rolls all back and keeps the draft. The onboarded mandate is `APPROVED`, `agentId`
  set, `contractId = null`, `approvedAt` set, with no `MandateCreatedEvent`/`MandateApprovedEvent`, no assignment,
  dispatch, contract or notification; the listing is `DRAFT`. Every acceptance criterion has a test named
  `AC<n> - …` at its level (unit for parsers/rules/flow; integration through `/telegram/webhook` and MySQL for the
  observable conversation and creation). `AdminBadRequest`-style REST checks are not added to a non-REST flow.
- **Validation, formatting and copy (DRY-1, DOC-2, DOC-3, PRIV-1, PRIV-2, PRIV-13, PRIV-19, PRIV-22):** one central
  `OnboardingCopy` and one set of rules/parsers; dates and amounts in user-visible copy go through `TenantFormatter`
  (`compactMoney`, `date`, `phone`), never a hard-coded currency symbol/pattern; the `JJ/MM/AAAA` entry rule and its
  example are the PRD's. Owner e-mail is trimmed/lower-cased and matched with `CustomerService.findOrCreate`;
  WhatsApp is parsed with libphonenumber using `tenant.countryCode` and stored E.164. Owner details, answer text,
  chat ids and message bodies never enter logs or error messages; logs carry ids, steps and outcomes only. Fixtures
  and tests use synthetic people and `.test` e-mail addresses.
- **Privacy and retention (PRIV-2, PRIV-3, PRIV-4, PRIV-19):** the draft holds owner contact data only while the
  conversation is in progress; it is deleted in the confirmation transaction on success, and `OnboardingJobs` purges
  rows untouched beyond `ndopify.onboarding.draft.ttl-hours` (48 h default). No identity document or sensitive
  category is collected.
- **Operations (OPS-4, OPS-14, OPS-18):** reuse `TelegramClient`/`Http` with the existing configured timeouts (no
  unbounded call); Telegram failure never crashes the webhook — a failed answer save replies with the `unavailable`
  copy, a failed confirmation with the `confirm-failed` copy, both contain their exceptions and log ids/outcomes only;
  the cleanup job follows the existing per-tenant job pattern (each failure logged, run continues). No new dependency.
- **Verification:** focused
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`;
  final `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo; endpoint tests need local MySQL root/no
  password and GreenMail on 3025, lock `db`). Format with `mvn -pl modules/ndopify-server antrun:run@ktlint-format`.

## Review Focus

1. **A failed confirmation leaves a partial record or a created duplicate.** Customer/party creation, mandate creation,
   draft-listing creation and draft deletion must all be inside `OnboardingCreationService.create`'s single
   transaction, with no event published; a failure (simulated by a throwing `ListingService.createForOnboarded`) must
   leave no new party/customer/mandate/listing and the draft intact, and `Réessayer` must create exactly one set.
2. **The onboarded mandate enters dispatch, contract or notification flows.** It must be `APPROVED`, assigned to the
   linked agent, `contractId = null`, with no `MandateCreatedEvent`/`MandateApprovedEvent`, no assignment, no
   e-mail/Telegram notification, and its listing `DRAFT`; verify in tests that GreenMail stays empty and no assignment
   exists.
3. **Personal data or tenant data leaks across the tenant-less webhook or logs.** Every handler must set
   `TenantContext`, reopen the session before tenant reads/writes and clear the context in `finally`; a chat of tenant
   2 must only see/alter its own draft and records, a stale/forged action changes nothing, and captured logs must not
   contain owner names, e-mail, WhatsApp, chat ids or message text.
4. **Price/date/copy drift from PRD-004 decisions 18–20 and the approved prototype.** Venue the sample tenant's
   compact prices (`150K FCFA / mois`, `152,5K FCFA`, `45M FCFA` never full digits), optional tenant currency and
   `/ mois` on entry, foreign-currency/format/floor refusals, tenant-time-zone relative availability with month-end
   clamp and `dd MMM yyyy` display, `JJ/MM/AAAA` entry errors, and exact French copy — including the slice-deferred
   lines that must NOT appear yet.
5. **A callback action out of step or a re-tapped stale button corrupts the draft or creates before confirmation.**
   Actions valid only in their step; wrong/forged/stale actions re-send the current prompt or are ignored without
   changing stored answers; only `Confirmer` on the recap creates; `Modifier` edits validate and return to the recap
   without creating; `/ajouter` restarts the draft in this slice.
6. **Unlinked/unverified/group chats or the menu promise something they cannot do.** Unlinked has no tenant so no
   Partner Central URL button (linking steps only); unverified gets the KYC link only with a tenant URL; group gets
   the private-chat link from the configured bot username; the bot menu registers `/ajouter` = *Ajouter un bien*
   without registering `/position` yet.

---

## File Structure

**Production (under `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/`):**

- `onboarding/server/domain/OnboardingStep.kt`, `OnboardingDraftEntity.kt` — per-agent draft aggregate and step enum.
- `onboarding/server/dao/OnboardingDraftRepository.kt` — `findByAgentId`, `findByModifiedAtBefore`.
- `onboarding/server/conversation/ChatModels.kt`, `OnboardingActions.kt`, `OnboardingCopy.kt`, `OnboardingRules.kt`,
  `OnboardingPriceParser.kt`, `OnboardingFactsParser.kt`, `OnboardingAvailability.kt` — channel-neutral primitives,
  semantic actions, French copy, type/category/validators, rent parser, facts parser, availability/date rules.
- `onboarding/server/service/OnboardingConversationService.kt` — start/access gate, state machine, prompts, recap,
  edits, confirm handoff/failure replies.
- `onboarding/server/service/OnboardingCreationService.kt` — transactional all-or-nothing creation.
- `onboarding/server/service/OnboardingDraftCleanupService.kt`, `onboarding/server/job/OnboardingJobs.kt` — retention.
- `onboarding/server/telegram/TelegramOnboardingMapping.kt`, `OnboardingTelegramCommand.kt`,
  `OnboardingTelegramCallbackHandler.kt` — thin Telegram adapter.
- `mandate/server/service/OnboardedMandate.kt`, `MandateService.kt` — `createOnboarded`.
- `mandate/server/domain/MandateEntity.kt` — attestation fields.
- `listing/server/service/ListingService.kt` — `createForOnboarded` and shared draft mapping.
- `refdata/server/service/LocationService.kt` — `count(SearchLocationRequest)` (search spec shared).
- `platform/telegram/` — model chat type and bot command; `TelegramCommand`/`TelegramUpdateHandler` reply messages;
  `TelegramCallbackHandler.handles`; `TelegramClient.setMyCommands`; transport menu registration;
  `config/platform/TelegramConfiguration.kt`.
- `agent/server/telegram/AgentTelegramStartCommand.kt` — returns `TelegramReply` instead of `String`.
- `mandate/server/bot/TelegramAssignmentCallbackHandler.kt` — implements `handles`.
- `util/jpa/EnumConverters.kt` — `OnboardingStepConverter`.
- `src/main/resources/db/migration/common/V45_0__property-onboarding.sql`, `src/main/resources/application.yml`.

**Tests (under `modules/ndopify-server/src/test/`):**

- `kotlin/com/wutsi/ndopify/onboarding/...` unit tests for rules/parsers/availability/copy, conversation service,
  creation service, cleanup service/job, Telegram command/callback mapping; integration tests through
  `/telegram/webhook` and MySQL.
- `resources/db/test/onboarding/*.sql` fixtures and `resources/db/test/clean.sql`.
- Updated existing tests: `AgentTelegramStartCommandTest`, `TelegramUpdateHandlerTest`, `TelegramClientTest`,
  `TelegramWebhookRegistrationTest`, `TelegramWebhookTransportTest`, `TelegramPollingTransportTest`,
  `TelegramAssignmentCallbackEndpointTest` (if needed), `MandateServiceTest`, `ListingServiceTest`,
  `EnumConverterTest`, `OnboardingDraftRepositoryTest`.

---

### Task 1: Schema, draft persistence and attestation columns

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V45_0__property-onboarding.sql`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingStep.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingDraftEntity.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/dao/OnboardingDraftRepository.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/MandateEntity.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/util/jpa/EnumConverters.kt`
- Modify: `modules/ndopify-server/src/test/resources/db/test/clean.sql`
- Create: `modules/ndopify-server/src/test/resources/db/test/onboarding/OnboardingDraftRepository.sql`
- Create/Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/dao/OnboardingDraftRepositoryTest.kt`,
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/util/jpa/EnumConverterTest.kt`

**Interfaces:**
- Consumes: existing `EnumConverter`, `@TenantId`, `T_MANDATE`, `T_TENANT`, `T_AGENT`.
- Produces:
  - Migration `V45_0__property-onboarding.sql`: `ALTER TABLE T_MANDATE ADD COLUMN attestation_text VARCHAR(255) DEFAULT NULL, ADD COLUMN attestation_at DATETIME DEFAULT NULL, ADD COLUMN attestation_source VARCHAR(30) DEFAULT NULL;` plus `CREATE TABLE T_ONBOARDING_DRAFT(id BIGINT NOT NULL AUTO_INCREMENT, tenant_id BIGINT NOT NULL, agent_id BIGINT NOT NULL, version BIGINT NOT NULL DEFAULT 0, step VARCHAR(30) NOT NULL, editing BOOLEAN NOT NULL DEFAULT false, property_type VARCHAR(30) DEFAULT NULL, city_id BIGINT DEFAULT NULL, neighborhood_id BIGINT DEFAULT NULL, rooms VARCHAR(10) DEFAULT NULL, bathrooms INT DEFAULT NULL, area INT DEFAULT NULL, price BIGINT DEFAULT NULL, security_deposit INT DEFAULT NULL, advance_rent INT DEFAULT NULL, lease_term INT DEFAULT NULL, available_from DATE DEFAULT NULL, owner_first_name VARCHAR(255) DEFAULT NULL, owner_last_name VARCHAR(255) DEFAULT NULL, owner_email VARCHAR(255) DEFAULT NULL, owner_whatsapp VARCHAR(30) DEFAULT NULL, created_at DATETIME NOT NULL DEFAULT NOW(), modified_at DATETIME NOT NULL DEFAULT NOW(), UNIQUE (tenant_id, agent_id), CONSTRAINT FK_ONBOARDING_DRAFT_tenant FOREIGN KEY(tenant_id) REFERENCES T_TENANT(id), CONSTRAINT FK_ONBOARDING_DRAFT_agent FOREIGN KEY(agent_id) REFERENCES T_AGENT(id), CONSTRAINT FK_ONBOARDING_DRAFT_city FOREIGN KEY(city_id) REFERENCES T_LOCATION(id), CONSTRAINT FK_ONBOARDING_DRAFT_neighborhood FOREIGN KEY(neighborhood_id) REFERENCES T_LOCATION(id), PRIMARY KEY(id)) ENGINE = InnoDB;` and
    `CREATE INDEX I_ONBOARDING_DRAFT_tenant_modified ON T_ONBOARDING_DRAFT(tenant_id, modified_at);`.
  - `MandateEntity` gains `val attestationText: String? = null, val attestedAt: Date? = null, val attestationSource: String? = null` (nullable, appended before `@Version`; no DTO/mapper change).
  - `enum class OnboardingStep { UNKNOWN, PROPERTY_TYPE, PROPERTY_TYPE_MORE, CITY, CITY_LIST, NEIGHBOURHOOD_SECTOR, NEIGHBOURHOOD_LIST, FACTS, RENT, DEPOSIT, ADVANCE, LEASE_TERM, AVAILABILITY, AVAILABILITY_DATE, OWNER_FIRST_NAME, OWNER_LAST_NAME, OWNER_EMAIL, OWNER_WHATSAPP, RECAP, EDIT_PICKER }`; `OnboardingStepConverter : EnumConverter<OnboardingStep>(OnboardingStep::class.java, OnboardingStep.UNKNOWN)` with `@Converter(autoApply = true)`.
  - `OnboardingDraftEntity` mirrors the table columns with `@TenantId tenantId`, `@Version version`, `step: OnboardingStep = OnboardingStep.UNKNOWN`, `editing: Boolean = false`, the nullable answers, `createdAt`/`modifiedAt: Date`; KDoc: one active draft per tenant+agent, temporary personal data deleted on confirmation and purged after the TTL.
  - `OnboardingDraftRepository : CrudRepository<OnboardingDraftEntity, Long>`: `fun findByAgentId(agentId: Long): OnboardingDraftEntity?`, `fun findByModifiedAtBefore(at: Date): List<OnboardingDraftEntity>`, and `@Lock(LockModeType.PESSIMISTIC_WRITE) @Query("SELECT d FROM OnboardingDraftEntity d WHERE d.id = :id") fun findByIdForUpdate(id: Long): OnboardingDraftEntity?` (serializes two confirmations of the same draft).
- [ ] **Step 1: Write the failing persistence tests.** Create the fixture (tenant 1, VERIFIED party/agent 20, second tenant/agent 90) and `OnboardingDraftRepositoryTest` like
  `AgentConversationRepositoryTest`: saving a draft with every field reads it back by `findByAgentId(20)`; a second row
  for the same `(tenant, agent)` fails with `DataIntegrityViolationException`; tenant 2's draft is never returned under
  tenant 1; `findByModifiedAtBefore` returns only older rows. Add `OnboardingStepConverter` assertions to
  `EnumConverterTest`. Add `DELETE FROM T_ONBOARDING_DRAFT;` to `clean.sql` after `T_AGENT_CONVERSATION` (before
  `T_AGENT`/`T_TENANT`).
- [ ] **Step 2: Run it and see the migration/entity missing.** Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingDraftRepositoryTest,EnumConverterTest' -Dsurefire.failIfNoSpecifiedTests=false`;
  expected: FAIL — table/class/converter absent.
- [ ] **Step 3: Add the migration, entity, enum/converter, repository and clean-up entry.** Keep the migration
  expand-only (nullable columns, new table with tenant key, indexes and FKs); no existing migration change.
- [ ] **Step 4: Run the tests and expect PASS.** Then run `mvn -Pfast -pl modules/ndopify-server -am test-compile` to
  confirm the existing code still compiles.
- [ ] **Step 5: Commit.** `git add` the migration, onboarding domain/dao, `MandateEntity.kt`, `EnumConverters.kt`,
  `clean.sql`, fixture and tests; commit `feat(server): add onboarding draft storage and mandate attestation`.

---

### Task 2: Onboarded mandate and draft listing creation services

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/OnboardedMandate.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingService.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/service/ListingServiceTest.kt`

**Interfaces:**
- Consumes: `MandateEntity`, `ListingEntity`, `ListingService.count`, `ListingService.isNeighborhood`, `RentalTerms`.
- Produces:
  - `data class OnboardedMandate(val agentId: Long, val customerId: Long, val propertyCategory: PropertyCategory, val listingType: ListingType, val cityId: Long, val neighborhoodIds: List<Long>, val propertyType: PropertyType, val rooms: String?, val area: Int?, val price: Long, val currencyCode: String, val securityDeposit: Int?, val advanceRent: Int?, val leaseTerm: Int?, val availableFrom: LocalDate?, val attestationText: String, val attestationSource: String)`.
  - `MandateService.createOnboarded(request: OnboardedMandate, now: Date = Date(clock.millis())): MandateEntity`
    (`@Transactional`): validates rental terms (`validateRentalTerms`), saves a `MandateEntity` with
    `status = MandateStatus.APPROVED`, `approvedAt = now`, `mandateType = MandateType.LISTING`,
    `listingType = request.listingType`, `pricePeriodicityType = if (SALE) NONE else MONTHLY`, `coBrokerageRate = coBrokerageRate`,
    all answers, `contractId = null`, `attestationText = request.attestationText`, `attestedAt = now`,
    `attestationSource = request.attestationSource`, `createdAt/modifiedAt = now`; **publishes no event** and does not
    call the dispatcher/contract service. KDoc states the mandate is active on the agent's attestation, no dispatch,
    contract or signature.
  - `ListingService.createForOnboarded(mandate: MandateEntity, bathrooms: Int?): ListingEntity` (`@Transactional`):
    same errors as `create` after the access check — 409 `MANDATE_NOT_ASSIGNED` without agent, 409
    `LISTING_ALREADY_EXISTS` if the mandate has a listing — builds `DRAFT` with the mandate's fields and
    `bathrooms = bathrooms`, no `ListingAccessService` call (system-internal). `create(request)` delegates to the same
    private draft builder with `bathrooms = null` so existing endpoint behavior is byte-for-byte unchanged.
- [ ] **Step 1: Write the failing unit tests.** In `MandateServiceTest`, with `doAnswer` capturing `dao.save`, add:
  `AC7 - createOnboarded saves an active assigned LISTING rental mandate with attestation and no event` (assert
  `status = APPROVED`, `agentId`, `customerId`, `propertyCategory`, `propertyType`, `cityId`, `neighborhoodIds`,
  `rooms`, `area`, `price`, `currencyCode = "XAF"`, `pricePeriodicityType = MONTHLY`, `securityDeposit`, `advanceRent`,
  `leaseTerm`, `availableFrom`, `contractId = null`, `approvedAt = now`, attestation text/time/source,
  `verifyNoInteractions(eventPublisher, contractService, dispatcher)`), and
  `AC7 - createOnboarded refuses an invalid deposit or advance` (it throws the existing `BadRequestException`
  `HTTP_INVALID_PARAMETER` for `securityDeposit`/`advanceRent`). In `ListingServiceTest` add:
  `AC7 - createForOnboarded saves a DRAFT listing with the mandate fields and bathrooms` (capture saved entity:
  `status = DRAFT`, `mandate`, `agent`, `cityId`, `neighborhoodId`, `propertyCategory`, `listingType`, `propertyType`,
  `rooms` parsed from `"3"`, `bathrooms = 2`, `area`, `price`, `currencyCode`, `pricePeriodicityType`, deposit/advance/
  lease/availableFrom), `AC7 - createForOnboarded refuses a mandate without agent or with a listing`, and
  `AC7 - create still checks access and maps no bathrooms`.
- [ ] **Step 2: Run the tests and see them fail** (`mvn -Pfast ... -Dtest='MandateServiceTest,ListingServiceTest'`).
- [ ] **Step 3: Implement `OnboardedMandate`, `MandateService.createOnboarded`, the `ListingService` extraction and
  `createForOnboarded`.** Update the KDoc of both services; do not change existing `create` error order or response.
- [ ] **Step 4: Run the tests and expect PASS.**
- [ ] **Step 5: Commit.** `git add` the seven files; commit `feat(server): add onboarded mandate and draft listing creation`.

---

### Task 3: Channel-neutral conversation primitives, copy, rules and parsers

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/ChatModels.kt`
- Create: `.../conversation/OnboardingActions.kt`
- Create: `.../conversation/OnboardingCopy.kt`
- Create: `.../conversation/OnboardingRules.kt`
- Create: `.../conversation/OnboardingPriceParser.kt`
- Create: `.../conversation/OnboardingFactsParser.kt`
- Create: `.../conversation/OnboardingAvailability.kt`
- Create tests: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingPriceParserTest.kt`,
  `OnboardingFactsParserTest.kt`, `OnboardingAvailabilityTest.kt`, `OnboardingRulesTest.kt`, `OnboardingCopyTest.kt`

**Interfaces:**
- Produces:
  - `ChatModels.kt`:
    ```kotlin
    data class ChatButton(val label: String, val action: String? = null, val url: String? = null) {
        init { require((action == null) != (url == null)) { "a button has exactly one of action or url" } }
    }
    data class ChatMessage(val text: String, val buttons: List<ChatButton> = emptyList())
    data class ChatReply(val messages: List<ChatMessage>) { companion object { fun one(message: ChatMessage) = ChatReply(listOf(message)); fun of(vararg messages: ChatMessage) = ChatReply(messages.toList()) } }
    ```
    KDoc: channel-neutral reply values; no Telegram type.
  - `OnboardingActions`: plain string tokens used in `ChatButton.action` — `START = "start"`,
    `TYPE_MORE = "type-more"`, `TYPE_BACK = "type-back"`, `fun type(PropertyType) = "type:${it.name}"`,
    `CITY_OTHER = "city-other"`, `fun city(id: Long) = "city:$id"`, `NEIGHBOURHOOD_OTHER = "neighbourhood-other"`,
    `fun neighbourhood(id: Long) = "neighbourhood:$id"`, `SKIP = "skip"`,
    `fun availability(AvailabilityChoice) = "availability:${choice.name.lowercase()}"`, `CONFIRM = "confirm"`,
    `MODIFY = "modify"`, `RECAP = "recap"`, `RETRY = "retry"`, `fun edit(OnboardingEdit) = "edit:${edit.key}"` with
    `enum class OnboardingEdit(val key: String) { TYPE("type"), CITY("city"), NEIGHBOURHOOD("neighbourhood"), FACTS("facts"), RENT("rent"), DEPOSIT("deposit"), ADVANCE("advance"), LEASE_TERM("lease-term"), AVAILABILITY("availability"), OWNER("owner") }`.
  - `OnboardingCopy`: all French strings as functions/constants taking `TenantFormatter`/`TenantEntity`/names where
    needed. Copy verbatim from the approved prototype states listed in the story for the texts it shows (e.g.
    `entry` intro without the 48 h//annuler line, type/city/neighbourhood prompts and errors, facts/rent/terms/owner
    prompts and errors, availability prompts, `recap`, `recap-modify`, `recap-edited`, `confirm-failed`, `handoff`
    without the position reminder, `unlinked`/`unverified`/`group`, `unavailable`). Amounts/currency examples use
    `formatter.compactMoney(...)`; dates use `formatter.date(LocalDate)`; phone display uses `formatter.phone(...)`.
    Authored additions (not in the prototype): `Ce champ est obligatoire. Envoyez le nom du propriétaire.`,
    `Ce champ est obligatoire. Envoyez l'e-mail du propriétaire.`, `Ce champ est obligatoire. Envoyez le numéro WhatsApp du propriétaire.`,
    `Utilisez uniquement des lettres, des espaces, des tirets ou des apostrophes.`,
    `Ce numéro n'est pas un numéro mobile valide. Exemple : +237 6 90 00 00 42`,
    `Indiquez un nombre de mois entre 0 et 24.`, `Indiquez une durée du bail entre 1 et 12 mois.`,
    `Choisissez le type de bien dans la liste.`, `Réponse mise à jour.`, `Aucun` (deposit absent), `Aucune`
    (advance absent), `Non renseignées` (key facts absent), and `Réessayer` for the unavailable state.
  - `OnboardingRules`:
    ```kotlin
    object OnboardingRules {
        const val MIN_MONTHLY_RENT = 5_000L
        const val MAX_MONTHS = 24
        const val MIN_LEASE_MONTHS = 1
        const val MAX_LEASE_MONTHS = 12
        const val LIST_LIMIT = 10
        val MAIN_TYPES = listOf(APARTMENT, HOUSE, VILLA, STUDIO, LAND)
        val MORE_TYPES = listOf(ROOM, DUPLEX, BUILDING, RETAIL, OFFICE, INDUSTRIAL)
        fun typeLabel(type: PropertyType): String
        fun category(type: PropertyType): PropertyCategory
        fun cleanName(value: String?, fieldLabel: String): AnswerResult<String>
        fun cleanEmail(value: String?): AnswerResult<String>
        fun cleanWhatsapp(value: String?, tenant: TenantEntity): AnswerResult<String> // E.164 via libphonenumber (tenant.countryCode), invalid message
        fun parseMonths(value: String?): Int? // whole number or null
    }
    sealed interface AnswerResult<out T> { data class Valid<T>(val value: T) : AnswerResult<T>; data class Invalid(val message: String) : AnswerResult<Nothing> }
    ```
    `MAIN_TYPES` labels: Appartement, Maison, Villa, Studio, Terrain; `MORE_TYPES` labels: Chambre, Duplex,
    Immeuble, Local commercial, Bureau, Entrepôt; category map residential/commercial as in Global Constraints.
  - `OnboardingPriceParser.parseRent(text: String, tenant: TenantEntity, formatter: TenantFormatter): AnswerResult<Long>`:
    trims/collapses spaces/NBSP; strips trailing `/ mois` or `par mois`; accepts compact `K/M/G` with comma/dot decimal
    (e.g. `152,5K` → 152500) or plain digits with optional grouping spaces/dots/commas/apostrophes; accepts optional
    tenant currency symbol (`FCFA`) or ISO code (`XAF`), case-insensitive; refuses another currency (3-letter ISO code
    or foreign symbol) with `Indiquez le montant en FCFA, ou sans devise.` (tenant symbol formatted), unreadable input
    (`150 mille`, empty, negative, letters other than currency) with `Indiquez un loyer en chiffres, par exemple 150K FCFA.`,
    and amounts below `MIN_MONTHLY_RENT` with `Indiquez un loyer d'au moins 5K FCFA par mois.`; exact messages use
    `formatter.compactMoney`.
  - `OnboardingFactsParser.parse(text: String): Facts?` with `data class Facts(val rooms: String?, val bathrooms: Int?, val area: Int?)`:
    recognises positive rooms (`N pièce(s)`/`N chambre(s)`), non-negative bathrooms (`N salle(s) de bain`/`N salle(s) d'eau`),
    positive area (`N m²`/`N m2`/`N mètre(s) carré(s)`), case/space/accent tolerant; returns `null` when none of the
    three is recognised.
  - `OnboardingAvailability`: `enum class AvailabilityChoice { NOW, ONE_MONTH, THREE_MONTHS, OTHER }`;
    `fun today(tenant: TenantEntity, clock: Clock): LocalDate` (tenant time zone);
    `fun choice(kind: AvailabilityChoice, today: LocalDate): LocalDate?` (`NOW` → today, `ONE_MONTH` →
    `today.plusMonths(1)`, `THREE_MONTHS` → `today.plusMonths(3)`, `OTHER` → null; `plusMonths` clamps month-end);
    `fun parseDate(text: String, tenant: TenantEntity, today: LocalDate, formatter: TenantFormatter): DateResult`
    where `DateResult` is `Valid(LocalDate)` or `Invalid(message)` — accepts strict `dd/MM/uuuu` (and the tenant's
    numeric `dateFormat` when different), rejects non-real/bad format with `Indiquez une date au format JJ/MM/AAAA,
    par exemple 15/01/2027.` and dates outside `today..today.plusMonths(12)` with `Choisissez une date entre
    aujourd'hui et dans 12 mois.`.
- [ ] **Step 1: Write the failing unit tests** (all named with their AC):
  - `OnboardingPriceParserTest`: `AC3 - accepts plain, spaced, compact and tenant-currency rents` (`150 000`, `150000`,
    `150K`, `150 000 FCFA`, `150K FCFA`, `150 000 XAF`, `150 000 / mois`, `150K par mois`, `152,5K` → 152500);
    `AC3 - refuses a foreign currency, unreadable rent and rent below 5K` (exact messages for `150 000 EUR`,
    `150 mille`, `4 999`, `4K`, `0`, `-5`, empty); `AC3 - compact display uses the tenant formatter` (`150K FCFA / mois`,
    `152,5K FCFA`, with NBSP/spaces as formatter produces).
  - `OnboardingFactsParserTest`: `AC3 - parses rooms, bathrooms and area in any order`, partial values, and
    `AC3 - returns null when no fact is recognised`.
  - `OnboardingAvailabilityTest` with fixed `Clock` at `2026-12-18T10:00:00Z` and sample tenant (`Africa/Douala`):
    `AC4 - relative choices resolve in the tenant time zone` (2026-12-18, 2027-01-18, 2027-03-18), `AC4 - month-end
    clamps to the month's last day` (2026-01-31 → 2026-02-28, +3 → 2026-04-30; a UTC date that is already the next day
    in Douala), `AC4 - typed dates accept JJ/MM/AAAA within today and 12 months` and `AC4 - typed dates reject bad
    formats and out-of-range dates` (exact errors, `15/01/2027`, `15 janvier`, yesterday, today+12 months+1 day;
    tenant `formatter.date` output `15 janv. 2027`).
  - `OnboardingRulesTest`: `AC2 - the approved type lists and categories are stable`; `AC5 - names, e-mail and
    WhatsApp are validated and normalised` (blank/short/invalid/lower-case e-mail/E.164 WhatsApp);
    `AC3 - deposits, advances and lease terms accept only whole months in range`.
  - `OnboardingCopyTest`: assert the key exact strings and the absence of slice-deferred lines (`48 h`, `/annuler`,
    `/position`, `Photos`, `Vente`) in this slice's copy.
- [ ] **Step 2: Run the tests and see them fail.**
- [ ] **Step 3: Implement the primitives, copy, rules and parsers** as in Interfaces; no Telegram import in this
  package.
- [ ] **Step 4: Run the tests and expect PASS** (`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingPriceParserTest,OnboardingFactsParserTest,OnboardingAvailabilityTest,OnboardingRulesTest,OnboardingCopyTest'`).
- [ ] **Step 5: Commit.** `git add` the conversation files and tests; commit `feat(server): add channel-neutral onboarding copy, rules and parsers`.

---

### Task 4: Channel-neutral conversation service — forward flow

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/LocationService.kt`
- Create test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationServiceTest.kt`
- Create/Modify test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/service/LocationServiceTest.kt` (add `count` assertions)

**Interfaces:**
- Consumes: `OnboardingDraftRepository`, `AgentService.findWithNeighborhoodsById`, `TenantService.findById`,
  `LocationService.search`/`findByIdOrNull`/`findCity`/`count`, `OnboardingRules`, `OnboardingPriceParser`,
  `OnboardingFactsParser`, `OnboardingAvailability`, `OnboardingCopy`, `OnboardingActions`, `TenantFormatter`.
- Produces:
  - `LocationService.count(request: SearchLocationRequest): Long` using the same specification as `search`.
  - `OnboardingConversationService(draftDao, agentService, tenantService, locationService, clock)` (creation service is
    added in Task 5) with:
    ```kotlin
    fun start(agentId: Long): ChatReply
    fun onText(agentId: Long, text: String): ChatReply?
    fun onAction(agentId: Long, action: String): ChatReply?
    ```
    Tenant comes from `TenantContext.get()` (caller sets it); `start` loads the agent with neighbourhoods, checks
    `agent.party.kycStatus == KycStatus.VERIFIED` (refusal copy + KYC URL button only when the tenant has a
    `partnerCentralUrl`; no draft), otherwise resets/saves a draft at `PROPERTY_TYPE` and returns two messages (intro
    without slice-deferred lines + step 1 question with type buttons). `onText` returns null when no draft exists or
    the text starts with `/` (commands stay with `TelegramHandler`), otherwise advances the current step and saves;
    `onAction` returns null when no draft exists and the action is not `START`; `START` behaves like `start`; buttons
    valid only for the current step, any other/stale action re-sends the current prompt without changing state. Every
    answer save updates `modifiedAt = Date(clock.millis())`. Tenant formatter built from the tenant row; prompts use
    `OnboardingCopy`. Location search: cities by `country = tenant.countryCode`, `types = [CITY]`, limit
    `OnboardingRules.LIST_LIMIT`, total count for neighbourhood copy; exact city/neighbourhood name matching uses
    `LocationService.findCity`/`findByIdOrNull` (or `search` filtered) and validates country/parent; covered
    neighbourhoods filtered from `agent.neighborhoodIds` to children of the chosen city; typed city/neighbourhood
    search uses `LocationService.search(keyword, parentId = cityId, types = [NEIGHBORHOOD])` and re-asks with the
    prototype's no-match/invalid copy. Forward transitions: type → city (`CITY` if registered city resolves, else
    `CITY_LIST`) → neighbourhood (`NEIGHBOURHOOD_SECTOR` when covered children exist, else `NEIGHBOURHOOD_LIST`) →
    facts (skip action or parsed values; unrecognised text re-asks the facts question) → rent (valid → tenant currency,
    monthly) → deposit (0..24, 0 → null) → advance (0..24, 0 → null) → lease term (1..12) → availability (relative
    choices resolve and show *Disponible à partir du {date}.* combined with the first owner question; `OTHER` asks the
    date question; typed date errors re-ask) → owner first name → last name → e-mail → WhatsApp → `RECAP`. Progress
    metadata uses this slice's `Étape X sur 6` labels, recap meta `Récapitulatif`, and the prototype's combined
    availability-confirmation + owner prompt.
- [ ] **Step 1: Write the failing tests** using an in-memory draft store over a mocked `OnboardingDraftRepository`
  (`doAnswer` on save sets id and stores; `findByAgentId` returns the map row), a verified agent (`party.kycStatus =
  VERIFIED`, registered city and covered IDs), sample tenant 1 (`XAF`/`FCFA`, `dd MMM yyyy`, `fr-CM`,
  `Africa/Douala`, `partnerCentralUrl`), seeded locations (Yaoundé with 3+ neighbourhoods, Douala with others) and a
  fixed `Clock`. Cover:
  - `AC1 - start sends the intro and type question and keeps a draft` and `AC1 - start refuses an unverified agent
    without a draft`;
  - `AC2 - type, type-more, type-back and valid selection advance to city`, `AC2 - registered city is preselected and
    other city search works`, `AC2 - covered neighbourhoods come first with Autre quartier`, `AC2 - all neighbourhoods
    list shows the count and typed search filters it`, `AC2 - invalid/no-match answers are re-asked without storing`;
  - `AC3 - facts parse or skip`, `AC3 - rent validation and compact recap value`, `AC3 - deposit, advance and lease
    term validation` (0 stored null, invalid re-asked);
  - `AC4 - availability choices resolve and typed date errors re-ask`;
  - `AC5 - owner fields validate and normalize`, `AC5 - blank/invalid answers re-ask`;
  - `AC6 - recap lists every answer and the attestation with Confirmer/Modifier and creates nothing` (assert exact
    compact rent, tenant date, *Aucun* / *Aucune* / *Non renseignées* cases, absent *Annuler*/Photos/position lines).
  - Add `LocationServiceTest` for `count` with keyword/parent/type filters.
- [ ] **Step 2: Run and see them fail.**
- [ ] **Step 3: Implement `LocationService.count` and the forward conversation flow** with private prompt/transition
  helpers; keep all persistence in draft rows and save after each accepted answer.
- [ ] **Step 4: Run and expect PASS.**
- [ ] **Step 5: Commit.** `git add` both production files and tests; commit `feat(server): add the rental onboarding conversation flow`.

---

### Task 5: Recap edits, confirmation handoff and atomic creation service

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingCreationService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationService.kt`
- Create tests: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingCreationServiceTest.kt`,
  `OnboardingConversationEditConfirmTest.kt` (or extend `OnboardingConversationServiceTest`)

**Interfaces:**
- Consumes: `CustomerService.findOrCreate(CreateCustomerRequest)`, `MandateService.createOnboarded`,
  `ListingService.createForOnboarded`, `OnboardingDraftRepository.delete`, `OnboardingRules.category`.
- Produces:
  - `OnboardingCreationService(customerService, mandateService, listingService, draftDao, clock)`:
    ```kotlin
    data class Created(val customer: CustomerEntity, val mandate: MandateEntity, val listing: ListingEntity)
    @Transactional(rollbackOn = [Exception::class])
    fun create(agent: AgentEntity, tenant: TenantEntity, draftId: Long, channel: String): Created
    ```
    Steps: reload `draft = draftDao.findByIdForUpdate(draftId) ?: throw IllegalStateException("draft already confirmed")`
    (pessimistic lock serializes two confirmations; the loser creates nothing), validate it is at `RECAP` with
    `editing = false`, then `customer = customerService.findOrCreate(CreateCustomerRequest(firstName = draft.ownerFirstName!!,
    lastName = draft.ownerLastName!!, email = draft.ownerEmail!!, whatsappNumber = draft.ownerWhatsapp!!))`;
    `mandate = mandateService.createOnboarded(OnboardedMandate(...))` with category, listingType RENTAL, cityId,
    `neighborhoodIds = listOf(draft.neighborhoodId!!)`, propertyType, rooms, area, price, `currencyCode =
    tenant.currencyCode`, deposit/advance/lease/availableFrom, `attestationText = OnboardingCopy.ATTESTATION`,
    `attestationSource = channel`; `listing = listingService.createForOnboarded(mandate, draft.bathrooms)`;
    `draftDao.deleteById(draft.id!!)`; returns `Created`. No events, no notifications. KDoc documents atomicity and
    rollback.
  - `OnboardingConversationService` gains `creationService` dependency and:
    - `onAction` `MODIFY` (RECAP, not editing): draft `editing = false`, step `EDIT_PICKER`, reply *Que voulez-vous
      modifier ?* with the ten edit buttons plus *Retour au récapitulatif* (`RECAP` action).
    - `edit(...)` actions: set `editing = true`, target step, re-send that question (rent uses *Nouveau loyer mensuel ?
      Actuel : {compact}*); after a valid edited answer, update draft, set `editing = false`, step `RECAP`, and reply
      with *Loyer mis à jour.* (rent) or *Réponse mise à jour.* (others) followed by the updated recap + attestation
      messages; editing city asks the neighbourhood again for the new city; editing neighbourhood uses the current
      city; editing owner re-asks first name → last name → e-mail → WhatsApp then returns to the recap; editing facts
      allows *Passer* (clears facts). No creation.
    - `RECAP` `CONFIRM` (not editing): calls `creationService.create(agent, tenant, draft.id!!, "TELEGRAM")`; on success
      returns handoff messages (`Mandat créé.`, `{type label}, {neighbourhood} · Location`, the active/owner/draft line
      without the position reminder, buttons *Voir le mandat* URL `$partnerCentralUrl/mandates/${mandate.id}` only
      when configured and *Ajouter un autre bien* action `START`). A thrown exception propagates to the adapter.
    - `confirmFailed(): ChatReply` — exact confirm-failed copy + *Réessayer* button action `CONFIRM`;
      `unavailable(): ChatReply` — exact unavailable copy + *Réessayer* button action `RETRY`; `RETRY` re-sends the
      current prompt without changing state.
- [ ] **Step 1: Write the failing tests.**
  - `OnboardingCreationServiceTest` (mocks): `AC7 - create locks the draft, finds or creates the customer, saves the
    active mandate and draft listing and deletes the draft` (verify `findByIdForUpdate`, calls in order,
    `channel = "TELEGRAM"`, normalized owner values, bathrooms passed, draft deleted), `AC7 - a listing failure
    propagates and does not delete the draft` (the method is transactional; verify the exception escapes and test the
    rollback end-to-end in Task 9), `AC7 - a missing or already confirmed draft creates nothing`.
  - Extend `OnboardingConversationServiceTest` / new `OnboardingConversationEditConfirmTest`:
    `AC6 - Modifier offers all rental answers and Retour au récapitulatif without creating`;
    `AC6 - editing the rent shows the compact current rent, validates and returns the updated recap`;
    `AC6 - editing city reselects neighbourhood, editing owner walks the four fields, editing facts can skip` (assert
    updated recap values, `editing` reset, no creation service call);
    `AC7 - Confirmer calls creation and returns the handoff with the mandate link and add-another button` (assert exact
    messages, URL built from `partnerCentralUrl`, button action `START`, no position reminder);
    `AC8 - a failed confirmation propagates and confirmFailed offers Réessayer`; `AC5 - a non-confirmation failure
    offers the unavailable copy and RETRY re-prompts the current question`.
- [ ] **Step 2: Run and see them fail.**
- [ ] **Step 3: Implement `OnboardingCreationService` and the edit/confirm/failure branches of
  `OnboardingConversationService`.** Keep creation as the only multi-write transaction; no event publisher imported.
- [ ] **Step 4: Run and expect PASS.**
- [ ] **Step 5: Commit.** `git add` the two production files and new/updated tests; commit `feat(server): confirm onboarding atomically and hand off to the mandate`.

---

### Task 6: Draft retention cleanup job

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingDraftCleanupService.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/job/OnboardingJobs.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml` (add `ndopify.onboarding.draft.ttl-hours: 48` and `ndopify.onboarding.draft.expire.cron: "0 0 * * * ?"` with comments)
- Create tests: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingDraftCleanupServiceTest.kt`,
  `OnboardingJobsTest.kt`; extend `OnboardingDraftRepositoryTest` for `findByModifiedAtBefore` tenant scoping.

**Interfaces:**
- Produces:
  - `OnboardingDraftCleanupService(draftDao, clock)` with `@Transactional fun expire(cutoff: Date = Date(clock.millis() - ttlMillis)): Int`? Keep TTL injected:
    constructor `(draftDao, clock, @param:Value("\${ndopify.onboarding.draft.ttl-hours}") private val ttlHours: Long)`;
    `@Transactional fun expire(): Int` finds drafts `modifiedAt < Date(clock.millis() - ttlHours * 3_600_000)`, deletes
    them, returns count; logs only count.
  - `OnboardingJobs(cleanupService, tenantService)` with `@Scheduled(cron = "\${ndopify.onboarding.draft.expire.cron}") fun expireDrafts()`
    looping `tenantService.search(true)`, setting `TenantContext`, a `DefaultKVLogger`, adding `job`/`tenant_id`/
    `count`, calling cleanup, isolating per-tenant exceptions and clearing `TenantContext`/`KVLoggerThreadLocal` in
    `finally` (the `MandateJobs` pattern).
- [ ] **Step 1: Write failing tests:** cleanup deletes only rows older than 48 h and leaves fresh rows; job runs per
  active tenant with tenant context set and clears it; a failing tenant does not stop the next.
- [ ] **Step 2: Run and see them fail.**
- [ ] **Step 3: Implement the cleanup service, job and configuration defaults.**
- [ ] **Step 4: Run and expect PASS** (`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingDraftCleanupServiceTest,OnboardingJobsTest,OnboardingDraftRepositoryTest'`).
- [ ] **Step 5: Commit.** `git add` the files; commit `feat(server): purge stale onboarding drafts`.

---

### Task 7: Telegram platform extensions — chat type, typed replies, callback routing and bot menu

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/model/TelegramModels.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramCommand.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramUpdateHandler.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramCallbackHandler.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramClient.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramWebhookTransport.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramPollingTransport.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/platform/TelegramConfiguration.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/telegram/AgentTelegramStartCommand.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/bot/TelegramAssignmentCallbackHandler.kt`
- Modify tests: `TelegramUpdateHandlerTest`, `AgentTelegramStartCommandTest`, `TelegramClientTest`,
  `TelegramWebhookRegistrationTest`, `TelegramWebhookTransportTest`, `TelegramPollingTransportTest`,
  `TelegramAssignmentCallbackHandlerTest`, `TelegramWebhookEndpointTest` (as needed).

**Interfaces:**
- Produces:
  - `TelegramChat` gains `@get:JsonProperty("type") val type: String = "private"` (default keeps legacy updates/tests
    private; Telegram sends `private`/`group`/`supergroup`/`channel`).
  - `TelegramCommand.kt`:
    ```kotlin
    data class TelegramOutgoing(val text: String, val buttons: List<TelegramButton> = emptyList())
    data class TelegramReply(val messages: List<TelegramOutgoing>) { companion object { fun of(text: String, buttons: List<TelegramButton> = emptyList()) = TelegramReply(listOf(TelegramOutgoing(text, buttons))) } }
    interface TelegramCommand { fun replyTo(message: TelegramMessage): TelegramReply? }
    ```
    `AgentTelegramStartCommand.replyTo` wraps each constant in `TelegramReply.of(...)`.
  - `TelegramCallbackHandler` gains `fun handles(data: String?): Boolean`; `TelegramAssignmentCallbackHandler.handles(data) = TelegramOfferCallback.parse(data) != null` (existing behavior for unknown data stays a no-op).
  - `TelegramUpdateHandler(client, commands, callbackHandlers: List<TelegramCallbackHandler> = emptyList())`: callbacks go to the first handler whose `handles(data)` is true; a message gets the first command's `TelegramReply` and each outgoing message is sent with `client.sendMessage(chatId, message.text, message.buttons)`; when none answers, `client.sendMessage(chatId, "OK")` as before.
  - `TelegramClient.setMyCommands(commands: List<TelegramBotCommand>)` (`data class TelegramBotCommand(val command: String, val description: String)` in `TelegramModels.kt` or client file) posting `{"commands":[{"command":"...","description":"..."}]}` to `setMyCommands` through `TelegramBooleanResponse`.
  - Transport menu registration: both `TelegramWebhookTransport.start()` (after `setWebhook`) and `TelegramPollingTransport.start()` (after `deleteWebhook`) call `client.setMyCommands(listOf(TelegramBotCommand("ajouter", "Ajouter un bien")))`; a failure is logged without crashing (same policy as webhook registration). The list is exposed as `TelegramConfiguration.MENU_COMMANDS` so the domain requirement is one constant; only `/ajouter` is registered in this slice (`/position` arrives with `#753`).
  - `TelegramConfiguration.telegramUpdateHandler(client, commands, callbackHandlers: List<TelegramCallbackHandler>)`.
- [ ] **Step 1: Write the failing/updated tests.** `TelegramClientTest`: `AC1 - setMyCommands posts the bot menu`;
  `TelegramUpdateHandlerTest`: commands return `TelegramReply` with messages/buttons (assert multiple `sendMessage`
  calls), callbacks route by `handles(data)` to the first matching handler and ignore when none matches.
  `AgentTelegramStartCommandTest`: adapt assertions to `.messages.single().text` without changing behavior.
  `TelegramWebhookRegistrationTest`/`TelegramPollingTransportTest`/`TelegramWebhookTransportTest`: verify
  `setMyCommands` called with `/ajouter`/`Ajouter un bien` in the enabled transport and not when disabled; a failing
  menu call doesn't fail start. `TelegramAssignmentCallbackHandlerTest`: add `handles` cases for accept/decline and
  unknown data. Run them and see failures before implementing.
- [ ] **Step 2: Implement the model, command/callback/update-handler, client method, menu registration and config
  wiring.** Ensure existing callback endpoint tests still pass with the list injection.
- [ ] **Step 3: Run the focused Telegram tests and expect PASS**
  (`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramClientTest,TelegramUpdateHandlerTest,AgentTelegramStartCommandTest,TelegramWebhookRegistrationTest,TelegramWebhookTransportTest,TelegramPollingTransportTest,TelegramAssignmentCallbackHandlerTest,TelegramWebhookEndpointTest,TelegramAssignmentCallbackEndpointTest'`).
- [ ] **Step 4: Commit.** `git add` the platform/config/command files and tests; commit
  `feat(server): extend Telegram replies, callbacks and bot menu`.

---

### Task 8: Thin Telegram onboarding adapter

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/TelegramOnboardingMapping.kt`
- Create: `.../telegram/OnboardingTelegramCommand.kt`
- Create: `.../telegram/OnboardingTelegramCallbackHandler.kt`
- Create tests: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCommandTest.kt`,
  `OnboardingTelegramCallbackHandlerTest.kt`, `TelegramOnboardingMappingTest.kt`

**Interfaces:**
- Consumes: `TelegramCommand`, `TelegramCallbackHandler`, `TelegramClient`, `AgentTelegramService.findByChatId`,
  `TenantSessionScope.reopen`, `TenantContext`, `OnboardingConversationService`, `OnboardingCopy`, `OnboardingActions`,
  `@Value("\${ndopify.telegram.username}") botUsername`.
- Produces:
  - `TelegramOnboardingMapping` (`object`): `fun toReply(reply: ChatReply): TelegramReply` maps each `ChatMessage` to
    `TelegramOutgoing(text, buttons)`; a button with `action` becomes `TelegramButton(label, callbackData = "onb:${action}")`
    (assert callback data ≤ 64 UTF-8 bytes); a URL button becomes `TelegramButton(label, url = url)`. Also
    `fun parseAction(data: String?): String?` strips the `onb:` prefix; `fun encodeAction(action: String) = "onb:$action"`.
  - `OnboardingTelegramCommand(conversation, telegramService, tenantSession, botUsername) : TelegramCommand`:
    - returns null for non-text, blank text, or text starting with `/` other than a `/ajouter` command (head matched
      case-insensitively with optional `@bot` suffix like `AgentTelegramStartCommand`);
    - `/ajouter`: if `message.chat.type != "private"` → group refusal copy with `Ouvrir la discussion privée` URL
      `https://t.me/$botUsername`; else if `telegramService.findByChatId(chatId) == null` → unlinked copy (linking
      steps, no Partner Central button: no tenant is resolved); else in `TenantContext`+`reopen()` call
      `conversation.start(link.agentId)`, map reply; on exception log outcome only and return
      `conversation.unavailable()`;
    - plain text: resolve link (if none return null → default `OK`), run in tenant context+reopen
      `conversation.onText(link.agentId, text)`; null stays null (default `OK`); exception → `conversation.unavailable()`;
      always remove `TenantContext` in `finally`.
  - `OnboardingTelegramCallbackHandler(conversation, telegramService, tenantSession, client, logger) : TelegramCallbackHandler`:
    - `handles(data) = data?.startsWith("onb:") == true`;
    - `handle(callback)`: parse action, resolve chat/message; ignore silently (no state change) if unparseable, no chat,
      non-private chat, unlinked chat or no draft (action `START` still allowed); set `TenantContext`+reopen, call
      `conversation.onAction(link.agentId, action)`; on success map reply, answer the callback (`answerCallbackQuery(cb.id,
      "")`), remove the tapped message's keyboard with `editMessageText(chatId, messageId, message.text ?: "", emptyList())`
      (failures only logged, never undo state), then send each outgoing message with `sendMessage(chatId, text, buttons)`;
      if `action == OnboardingActions.CONFIRM` throws, return `conversation.confirmFailed()` (same edit/answer/send
      path); any other exception returns `conversation.unavailable()`; catch everything, log ids/action/outcome only
      (never chat id, message text, owner data or token), answer the callback with a generic failure toast if not yet
      answered, and clear `TenantContext` in `finally`. Use `KVLogger` fields for action/outcome only.
- [ ] **Step 1: Write the failing unit tests.**
  - `TelegramOnboardingMappingTest`: `AC9 - mapping encodes semantic actions with onb prefix and keeps URL buttons`,
    waits/forged long action rejected, no Telegram import in core (construct mapping only).
  - `OnboardingTelegramCommandTest`: `AC1 - group /ajouter is refused with the private chat link and creates nothing`,
    `AC1 - unlinked /ajouter gets the linking steps without a tenant URL`, `AC1 - linked /ajouter runs in the chat's
    tenant context and removes it`, `AC1 - /start and other slash commands are not consumed`, `AC3 - a plain text
    answer is not consumed without a linked chat`; `AC5 - a failure replies with unavailable and logs no personal data`.
  - `OnboardingTelegramCallbackHandlerTest`: `AC9 - handles only onb callbacks and removes the tapped keyboard`,
    `AC8 - a confirm exception replies with confirm-failed without escaping`, `AC10 - a forged/unlinked group chat tap
    changes nothing`, `AC10 - an exception in a non-confirm action returns unavailable`, callback answered once,
    TenantContext cleared.
- [ ] **Step 2: Run and see them fail.**
- [ ] **Step 3: Implement mapping, command and callback handler** (they are `@Component`/`@Service` beans picked up in
  `TelegramConfiguration`'s handler list; the command is another `TelegramCommand` beside `AgentTelegramStartCommand`).
- [ ] **Step 4: Run and expect PASS.**
- [ ] **Step 5: Commit.** `git add` the telegram files and tests; commit `feat(server): add the Telegram onboarding adapter`.

---

### Task 9: End-to-end webhook integration tests, fixtures and final verification

**Files:**
- Create: `modules/ndopify-server/src/test/resources/db/test/onboarding/OnboardingFlowEndpoint.sql`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/AbstractTelegramOnboardingEndpointTest.kt`
- Create: `.../endpoint/TelegramOnboardingEntryEndpointTest.kt`
- Create: `.../endpoint/TelegramOnboardingConversationEndpointTest.kt`
- Create: `.../endpoint/TelegramOnboardingConfirmEndpointTest.kt`
- Create: `.../endpoint/TelegramOnboardingIsolationEndpointTest.kt`
- Create: `.../endpoint/TelegramOnboardingConfirmFailureEndpointTest.kt`

**Interfaces:**
- Consumes: existing `TenantAwareEndpointIntegrationTest`/`BaseEndpointIntegrationTest`, `TelegramClient` mocked with
  `@MockitoBean`, `@Sql` fixture and `clean.sql`, `TestRestTemplate` `rest` posting Telegram update JSON with
  `X-Telegram-Bot-Api-Secret-Token` (like `TelegramAssignmentCallbackEndpointTest`), Spring Data repositories for
  assertions, `@MockitoBean Clock` fixed at `2026-12-18T10:00:00Z` (stub `instant()`, `millis()`, `withZone(...)`,
  `zone` as in `OnboardingConversationServiceTest`), GreenMail `smtp` for no-notification assertions.
- Fixture: tenants 1 and 2 (tenant 1 with `partnerCentralUrl`), cities Yaoundé/Douala and neighbourhoods Bastos,
  Biyem-Assi, Nlongkak, Bonapriso, Akwa etc. for `CM`; tenant 1 parties: agent 20 with KYC `VERIFIED`, city Yaoundé,
  covered Bastos/Biyem-Assi/Nlongkak; a tenant-1 unverified linked agent; an existing party+customer with
  `owner.existing@exemple.test`; tenant 2 agent 90 with KYC `VERIFIED`; linked chats 1000/1001/2000.
- Test helpers: `sendText(chatId, text)`, `tap(chatId, action, messageId = 50L, text = "…")` (assert HTTP 200),
  `onboardingUrl()` = `/telegram/webhook`; stub responses; inspect `TelegramClient` via `argumentCaptor` for sends.
- [ ] **Step 1: Write the failing integration tests** covering AC1–AC10 end to end:
  - `TelegramOnboardingEntryEndpointTest`: `AC1 - /ajouter from a linked verified agent starts with intro and type
    question and keeps a draft`, `AC1 - unlinked, unverified and group chats get their guidance and create nothing`
    (assert no `T_ONBOARDING_DRAFT`, `T_PARTY`, `T_CUSTOMER`, `T_MANDATE`, `T_LISTING`), exact copy/buttons/URLs,
    `AC1 - the bot menu registers only /ajouter as Ajouter un bien` (transport/client unit covered; assert no `/position`
    in menu list).
  - `TelegramOnboardingConversationEndpointTest`: drive the full Location path by webhook updates: type (main, more,
    invalid), city default/other/no-match, neighbourhood covered/other/search/invalid, facts skip/parse, rent accepted
    forms/foreign/invalid/below floor, deposit/advance 0..24/invalid, lease term, availability all choices and typed
    date errors, owner errors/normalisation, recap exact content, Modifier edits (rent + one other) returning the
    updated recap; assert stored draft values after each and that no mandate/customer/listing exists before confirm;
    cover AC2–AC6.
  - `TelegramOnboardingConfirmEndpointTest`: walk to recap, tap `Confirmer`; assert `AC7` mandate (`LISTING`,
    `RENTAL`, `APPROVED`, `agentId = 20`, `approvedAt` set, `contractId = null`, property category/type, city,
    neighbourhood, rooms/bathrooms/area on listing, price/currency `XAF`/periodicity `MONTHLY`, deposit, advance,
    lease, availability, attestation text/timestamp/source `TELEGRAM`), listing `DRAFT` with same fields including
    bathrooms, customer/party created with normalized owner details, draft deleted; assert no `T_ASSIGNMENT`, no
    `T_CONTRACT`, no e-mails (`smtp.waitForIncomingEmail` false / no messages), no `MandateCreatedEvent` side effect;
    re-run with `owner.existing@exemple.test` to prove customer reuse (one customer, no duplicate party); assert
    `AC8` handoff copy, `Voir le mandat` URL `https://npc.example/mandates/{id}` and `Ajouter un autre bien` action;
    assert listing still `DRAFT` in DB.
  - `TelegramOnboardingConfirmFailureEndpointTest`: `@MockitoSpyBean ListingService`, make
    `createForOnboarded` throw once then call real; tap `Confirmer` → `AC7`/`AC8` no new party/customer/mandate/listing
    and draft intact, reply *L'enregistrement a échoué…* + `Réessayer`; tap `Réessayer` → one set created, handoff sent.
  - `TelegramOnboardingIsolationEndpointTest`: chat 2000 (tenant 2) runs/keys its own draft and creates only in tenant
    2; a stale/forged `onb:` action from chat 2000 against tenant 1's message or a wrong-step action changes nothing;
    capture `com.wutsi.ndopify.onboarding` logs with a Logback `ListAppender` during a full flow and assert owner
    name/e-mail/WhatsApp, message text and chat id do not appear (`AC10`); expired draft purge test in Task 6 covers
    the TTL half.
- [ ] **Step 2: Run the focused endpoint tests** against local MySQL and GreenMail; first see missing wiring/failures,
  then fix production code if a test exposes a bug (never loosen an assertion to make it pass); expect PASS.
- [ ] **Step 3: Run the full server verification.**
  `mvn -pl modules/ndopify-server -am verify` (format first with `mvn -pl modules/ndopify-server antrun:run@ktlint-format`
  if ktlint complains); expect BUILD SUCCESS including JaCoCo gate.
- [ ] **Step 4: Scope audit.** `git status --short` and `git diff --stat origin/main` show only `modules/ndopify-server`,
  `application.yml`/migration/clean.sql and tests; no `ndopify-dto`, web app, PRD/AGENTS change; grep that
  `onboarding/server/{domain,dao,conversation,service,job}` imports no `platform.telegram` class; grep the copy for
  `48 h`, `/annuler`, `/position`, `Photos`, `Vente` in this slice's strings; verify `AGENTS.md` untouched.
- [ ] **Step 5: Commit.** `git add` fixtures/tests (and any production fix from Step 2); commit
  `test(server): cover the rental onboarding conversation end to end`.

---

## QA

```yaml
- ac: AC1
  type: manual
  title: /ajouter and the bot menu gate linked verified agents and refuse unlinked, unverified and group chats
  note: Real Telegram bot chat and menu registration are not exercised by the ui/api runners (both off in the profile); verify in TEST Telegram.
- ac: AC2
  type: manual
  title: Property type, city and neighbourhood are chosen from tenant reference data
  note: Telegram chat buttons/typed search and TEST reference data cannot be driven by the ui/api runners (both off in the profile).
- ac: AC3
  type: covered
  title: Key facts and rental terms are parsed, validated and stored in the tenant currency
  note: Parsing, validation and persistence are proved by AC3 unit and webhook integration tests; TEST configuration adds nothing.
- ac: AC4
  type: covered
  title: Availability resolves relative choices and validates typed dates in the tenant time zone
  note: Date resolution and validation depend only on the injected clock and tenant row, proved by AC4 tests against the sample tenant.
- ac: AC5
  type: covered
  title: Owner details are validated, normalized and stored in the draft
  note: Field validation and normalization are module logic proved by AC5 unit and webhook integration tests; no deployed dependency changes it.
- ac: AC6
  type: manual
  title: Recap lists every answer and Modifier changes any answer before confirmation
  note: Telegram message rendering and button flow cannot be exercised by the ui/api runners (both off in the profile).
- ac: AC7
  type: covered
  title: Confirmation atomically creates or reuses the customer, active mandate and draft listing with attestation
  note: Transactional creation, reuse and rollback are proved by AC7 webhook integration tests against MySQL; no deployed configuration changes them.
- ac: AC8
  type: manual
  title: Handoff opens the mandate page and a failed confirmation keeps the draft for retry
  note: Partner Central URL configuration and the Telegram handoff/retry screen need a real bot chat; no runner is active in the profile.
- ac: AC9
  type: covered
  title: The conversation core is channel-neutral and the Telegram adapter only translates updates and replies
  note: Core unit tests run without Telegram types and adapter tests cover the translation, so TEST adds no observable check.
- ac: AC10
  type: covered
  title: Drafts are tenant/agent isolated, logs exclude personal data and expired drafts are purged
  note: Tenant isolation, log capture and TTL purge are proved by AC10 integration and job tests; no deployed runner changes them.
```
