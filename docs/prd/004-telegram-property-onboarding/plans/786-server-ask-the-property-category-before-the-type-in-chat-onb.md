# Server ask the property category before the type in chat onboarding (#786) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #786 · **Epic:** #748 (PRD-004) · **Blocked by:** none

**Goal:** In the rental Telegram onboarding, ask the agent whether the property is *Résidentiel* or *Commercial*
before the property type, offer only the types *Proposer un bien* allows for that category and the rental
transaction, and store the chosen category on the draft and the created mandate/listing.

**Architecture:** `ndopify-server` only. `OnboardingRules` mirrors `OfferPropertyRules`'s category/type tables and
labels because the server cannot depend on `ndopify-partner-central`; the channel-neutral conversation learns a
`PROPERTY_CATEGORY` step and a nullable `OnboardingDraftEntity.propertyCategory` column (new forward migration
`V45_1`), accepts only a type fitting the saved category, and passes the stored category to
`OnboardingCreationService`. The Telegram adapter keeps its `onb:` prefix mapping and gains no domain logic.
`OnboardingStep.PROPERTY_TYPE_MORE`, `OnboardingActions.TYPE_MORE` and the *Autre type* prompt disappear; existing
drafts are backfilled and normalized back to the category question when their type no longer fits the rental rules.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, JPA/Hibernate multi-tenancy, MySQL/Flyway, JUnit 5 + `kotlin.test`,
`mockito-kotlin`, `MockitoBean`/`MockitoSpyBean`, Maven with ktlint and JaCoCo.

**Spec:** [story #786](https://github.com/wutsi/ndopify-mono/issues/786) — its enriched body (acceptance criteria
AC1–AC6, assumptions and scope) and the approved design spec
[2026-12-18-telegram-property-category-design.md](../../../superpowers/specs/2026-12-18-telegram-property-category-design.md)
(approach A). `UI: yes` comes from
[PRD-004](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/004-telegram-property-onboarding/README.md)
(status `ready`, Prototype column set in the PRD index). **Prototype delta: none** — the PRD-004 prototype is being
edited by #783 and the approved design spec supersedes its old type list for this flow; no designer dispatch and no
prototype/PRD README edit. Follow the spec's exact French copy and `Proposer un bien`'s labels; the only authored
validation strings are the two listed below.

## Global Constraints

- **Scope and module rules (SOC-1, SOC-3, SOC-4, YAGNI-1, YAGNI-2, DOC-2, DOC-3, KISS-1, KISS-5, BIND-1):**
  `modules/ndopify-server` only (`onboarding` domain, its Flyway migration and its tests). No `ndopify-dto`, REST
  endpoint, web app, e-mail template, `AGENTS.md`, `pom.xml`, PRD `README.md` or PRD index change. Follow
  [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and
  [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md):
  UI copy is French, code/comments/KDoc/tests are English; `kotlin.test` assertions and `mockito-kotlin` mocks;
  tests mirror the main package. Do not narrate the feature in `AGENTS.md`.
- **Rules mirror *Proposer un bien* (DRY-1, DRY-2, SOC-4, YAGNI-5):** `ndopify-server` cannot depend on
  `ndopify-partner-central`; `OnboardingRules` mirrors `OfferPropertyRules`'s `CATEGORIES_BY_TYPE`,
  `SALE_CATEGORIES_BY_TYPE`, `propertyTypes`, `typeFits` and `PROPERTY_TYPE_LABELS` for rental and sale, pinned by
  tests. Labels are exactly *Appartement* (`APARTMENT`), *Villa, maison* (`HOUSE`), *Chambre* (`ROOM`), *Studio*
  (`STUDIO`), *Duplex* (`DUPLEX`), *Bureau* (`OFFICE`), *Boutique, local commercial* (`RETAIL`), *Entrepôt, local
  industriel* (`INDUSTRIAL`), *Terrain* (`LAND`), *Immeuble entier* (`BUILDING`); category labels are
  *Résidentiel* (`RESIDENTIAL`) and *Commercial* (`COMMERCIAL`). A rental offers neither `LAND` nor `BUILDING`; its
  residential list is `APARTMENT, HOUSE, ROOM, STUDIO, DUPLEX` and its commercial list is
  `OFFICE, RETAIL, INDUSTRIAL`, in that order; the sale lists are `APARTMENT, HOUSE, STUDIO, DUPLEX, LAND` for
  residential and `OFFICE, RETAIL, INDUSTRIAL, LAND, BUILDING` for commercial. Remove the old
  `OnboardingRules.category(type)` derivation.
- **Channel-neutral core and thin adapter (SOC-1, KISS-1, KISS-5, DRY-1):** `com.wutsi.ndopify.onboarding.server`
  (`domain`, `dao`, `conversation`, `service`, `job`) imports no `com.wutsi.ndopify.platform.telegram.*` type. New
  semantic actions are `category:<PropertyCategory>`, `type:<PropertyType>` and `type-back`; only
  `onboarding.server.telegram` prefixes `onb:` and maps messages. Remove `TYPE_MORE`/`type-more` and
  `PROPERTY_TYPE_MORE`.
- **Copy and progress (DRY-1, DOC-2, PRIV-22):** category prompt is `Étape 1 sur 6 · Catégorie` with the question
  `Le bien est-il pour y habiter ou pour une activité ?` and buttons `Résidentiel` / `Commercial`; type prompt stays
  `Étape 1 sur 6 · Type de bien` / `Quel type de bien ?` with the category's allowed types and `Retour`; invalid
  answers use `Choisissez la catégorie du bien.` and `Choisissez le type de bien dans la liste.`. No category recap
  row, no new handoff/confirmation copy, no sale/transaction/photos/48 h/position copy; the recap and handoff type
  label comes from `OnboardingRules.typeLabel`. Dates/amounts continue through `TenantFormatter` (untouched).
- **Schema and compatibility (DATA-1, DATA-2, DATA-3, DATA-5, API-3):** a new forward migration
  `V45_1__property-onboarding-category.sql` adds a nullable `property_category VARCHAR(30) DEFAULT NULL` to
  `T_ONBOARDING_DRAFT` and backfills it from `property_type` with the old mapping (residential: `APARTMENT`,
  `HOUSE`, `ROOM`, `STUDIO`, `DUPLEX`, `LAND`, `BUILDING`; commercial: `OFFICE`, `RETAIL`, `INDUSTRIAL`); no
  existing migration is edited and the previous release keeps reading/writing during deploy. Stored step values are
  not rewritten; a stored `PROPERTY_TYPE_MORE` reads as `UNKNOWN`.
- **Tenant isolation and privacy (TEN-1, TEN-2, TEN-5, TEN-6, PRIV-1, PRIV-3, PRIV-13, PRIV-19):** the draft keeps
  `@TenantId` and its unique `(tenant_id, agent_id)`; `propertyCategory` lives on the existing per-agent draft and is
  copied into the mandate/listing; no new personal data, log line or fixture containing real data; existing
  isolation, TTL purge and log-redaction behaviour from #749 is unchanged.
- **Tests and verification (TDD-1, TDD-2, TDD-4, TDD-8, OPS-4, OPS-14):** every criterion AC1–AC6 has at least one
  unit or webhook integration test named `AC<n> - …`; endpoint tests drive the real `/telegram/webhook` endpoint
  with MySQL and mocked `TelegramClient`. Focused run:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`;
  final `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo; endpoint tests need local MySQL root
  without password and GreenMail on 3025, lock `db`); format with
  `mvn -pl modules/ndopify-server antrun:run@ktlint-format` if ktlint complains. No new dependency, no unbounded
  external call (Telegram failure containment stays as #749 built it).

## Review Focus

1. **A cross-category, stale or removed action is accepted:** a saved *Commercial* draft must reject
   `type:APARTMENT`, `type:type-more`/removed `type-more` and unknown actions by re-sending the current prompt
   without saving; a typed answer at the type question re-sends it with `Choisissez le type de bien dans la liste.`;
   *Retour* and *Modifier → Type de bien* clear both category and type; only *Confirmer* on the recap creates.
2. **Terrain, Immeuble entier or a wrong label/order leaks into rental:** every rental category map must exclude
   `LAND` and `BUILDING`; the residential and commercial button labels/order must equal *Proposer un bien*'s
   (`Villa, maison`, `Boutique, local commercial`, `Entrepôt, local industriel` included); sale maps are pinned in
   unit tests but never rendered by this rental conversation.
3. **An existing draft is stranded or loses answers:** removing `PROPERTY_TYPE_MORE` from the enum makes stored old
   rows read `UNKNOWN`; normalization must send a draft at `UNKNOWN`, at `PROPERTY_TYPE` without a category, or
   with a type not fitting the rental category back to the category question with its type cleared while keeping
   other answers (city, neighbourhood, facts, rent, owner); a valid draft must continue where it was, and no turn
   may throw for an old row.
4. **The created mandate/listing still derives the category from the type:** `OnboardingCreationService` must pass
   `draft.propertyCategory` (commercial + `OFFICE` stores `COMMERCIAL`, not a derived value) and refuse a draft
   missing a category or with a type that does not fit it without creating anything or deleting the draft.
5. **Copy, progress or scope drifts into later slices / prototype:** the category prompt is *Étape 1 sur 6 ·
   Catégorie*, the type prompt stays *Étape 1 sur 6 · Type de bien*, the recap gains no category row and no
   Vente/photos/48 h/position copy appears; no prototype file, PRD README or PRD index is edited.

---

## File Structure

**Production (under `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/`):**

- `onboarding/server/conversation/OnboardingRules.kt` — mirror the offer category/type maps, order, `propertyTypes`,
  `typeFits`, type/category labels; remove `MAIN_TYPES`, `MORE_TYPES` and `category(type)`.
- `onboarding/server/conversation/OnboardingActions.kt` — add `category(PropertyCategory)`, remove `TYPE_MORE`.
- `onboarding/server/conversation/OnboardingCopy.kt` — category prompt/invalid copy, category-aware type prompt with
  *Retour*, remove *Autre type* prompts, update `entry()`.
- `onboarding/server/domain/OnboardingStep.kt`, `OnboardingDraftEntity.kt` — add `PROPERTY_CATEGORY`, remove
  `PROPERTY_TYPE_MORE`; add nullable `propertyCategory: PropertyCategory?`.
- `onboarding/server/service/OnboardingConversationService.kt` — category/type state machine, validation, *Retour*,
  recap type edit starting at category, normalization of existing drafts.
- `onboarding/server/service/OnboardingCreationService.kt` — store `draft.propertyCategory`, refuse missing/invalid
  category/type without side effects.
- `src/main/resources/db/migration/common/V45_1__property-onboarding-category.sql` — nullable column + backfill.

**Tests (under `modules/ndopify-server/src/test/`):**

- `kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingRulesTest.kt`, `OnboardingCopyTest.kt`.
- `kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationServiceTest.kt`,
  `OnboardingCreationServiceTest.kt`.
- `kotlin/com/wutsi/ndopify/onboarding/server/dao/OnboardingDraftRepositoryTest.kt`,
  `kotlin/com/wutsi/ndopify/util/jpa/EnumConverterTest.kt`.
- `kotlin/com/wutsi/ndopify/onboarding/server/endpoint/AbstractTelegramOnboardingEndpointTest.kt`,
  `TelegramOnboardingEntryEndpointTest.kt`, `TelegramOnboardingConversationEndpointTest.kt`,
  `TelegramOnboardingConfirmEndpointTest.kt`, `TelegramOnboardingConfirmFailureEndpointTest.kt`,
  `TelegramOnboardingIsolationEndpointTest.kt`.
- `kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCallbackHandlerTest.kt`,
  `TelegramOnboardingMappingTest.kt`.

No new test resource fixture is required; existing `T_ONBOARDING_DRAFT` rows in tests use the nullable column.

---

### Task 1: Mirror the offer category/type rules and semantic actions

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingRules.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingActions.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingRulesTest.kt`

**Interfaces:**
- Produces in `OnboardingRules`:
  - `fun propertyTypes(category: PropertyCategory, listingType: ListingType): List<PropertyType>`
  - `fun typeFits(category: PropertyCategory?, type: PropertyType?, listingType: ListingType): Boolean`
  - `fun typeLabel(type: PropertyType): String`
  - `fun categoryLabel(category: PropertyCategory): String`
- Produces in `OnboardingActions`:
  - `fun category(category: PropertyCategory) = "category:${category.name}"`
  - keeps `fun type(type: PropertyType) = "type:${type.name}"` and `const val TYPE_BACK = "type-back"`;
    removes `TYPE_MORE`.
- Consumes nothing new; imports `PropertyCategory` and `ListingType` from `ndopify-dto`.

- [ ] **Step 1: Write the failing/updated rules test.** In `OnboardingRulesTest`, replace the old `AC2 - the
  approved type lists and categories are stable` test with `AC6 - category and type maps and labels mirror
  Proposer un bien`, asserting:
  - `propertyTypes(RESIDENTIAL, RENTAL)` is `[APARTMENT, HOUSE, ROOM, STUDIO, DUPLEX]` and
    `propertyTypes(COMMERCIAL, RENTAL)` is `[OFFICE, RETAIL, INDUSTRIAL]`; neither contains `LAND` or `BUILDING`.
  - `propertyTypes(RESIDENTIAL, SALE)` is `[APARTMENT, HOUSE, STUDIO, DUPLEX, LAND]` and
    `propertyTypes(COMMERCIAL, SALE)` is `[OFFICE, RETAIL, INDUSTRIAL, LAND, BUILDING]`.
  - `typeFits(RESIDENTIAL, APARTMENT, RENTAL)` and `typeFits(COMMERCIAL, OFFICE, RENTAL)` are true;
    `typeFits(COMMERCIAL, APARTMENT, RENTAL)`, `typeFits(RESIDENTIAL, LAND, RENTAL)`,
    `typeFits(RESIDENTIAL, BUILDING, RENTAL)`, `typeFits(null, APARTMENT, RENTAL)`,
    `typeFits(RESIDENTIAL, UNKNOWN, RENTAL)` are false; sale accepts `LAND` under both categories, `BUILDING`
    only under `COMMERCIAL`, and `ROOM` under neither.
  - `typeLabel` returns exactly `Appartement`, `Villa, maison`, `Chambre`, `Studio`, `Duplex`, `Bureau`,
    `Boutique, local commercial`, `Entrepôt, local industriel`, `Terrain`, `Immeuble entier` for those types and
    `categoryLabel` returns `Résidentiel` / `Commercial`.
  Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingRulesTest' -Dsurefire.failIfNoSpecifiedTests=false`
  and expect failure (missing members / old assertions).

- [ ] **Step 2: Implement the rules and actions.** In `OnboardingRules`, replace `MAIN_TYPES`, `MORE_TYPES`,
  `LABELS` and `category(type)` with the two ordered maps (`CATEGORIES_BY_TYPE` and the sale map built from it with
  `LAND` under both categories and `BUILDING` under commercial only, `ROOM` removed for sale), `propertyTypes`,
  `typeFits` (unknown/null type never fits), `typeLabel` and `categoryLabel` with the exact labels above. In
  `OnboardingActions`, remove `TYPE_MORE` and add `category(PropertyCategory)`; import `PropertyCategory`.

- [ ] **Step 3: Run the focused test and expect PASS** with the command from Step 1.

- [ ] **Step 4: Commit.**
  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingRules.kt \
    modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingActions.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingRulesTest.kt
  git commit -m "feat(server): mirror offer category and type rules in onboarding"
  ```

---

### Task 2: Category prompt and category-filtered type prompt copy

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt`

**Interfaces:**
- Consumes: `OnboardingRules.propertyTypes`, `typeLabel`, `categoryLabel`; `OnboardingActions.category`, `type`,
  `TYPE_BACK`.
- Produces in `OnboardingCopy`:
  - `const val PROPERTY_CATEGORY_META = "Étape 1 sur 6 · Catégorie"`
  - `const val CATEGORY_INVALID = "Choisissez la catégorie du bien."`
  - `fun categoryPrompt(): ChatReply` — one message with `lines(PROPERTY_CATEGORY_META, "Le bien est-il pour y
    habiter ou pour une activité ?")` and buttons `ChatButton("Résidentiel", OnboardingActions.category(RESIDENTIAL))`
    then `ChatButton("Commercial", OnboardingActions.category(COMMERCIAL))`.
  - `fun categoryInvalidPrompt(): ChatReply` — `ChatMessage(CATEGORY_INVALID)` followed by `categoryPrompt`'s message.
  - `fun typePrompt(category: PropertyCategory): ChatReply` — `lines(TYPE_META, "Quel type de bien ?")` with
    `propertyTypes(category, ListingType.RENTAL)` buttons (`typeLabel`, `OnboardingActions.type`) plus
    `ChatButton("Retour", OnboardingActions.TYPE_BACK)` last.
  - `fun typeInvalidPrompt(category: PropertyCategory): ChatReply` — `ChatMessage(INVALID_TYPE)` followed by
    `typePrompt(category)`'s message.
  - `fun entry(): ChatReply` — intro then `categoryPrompt().messages.single()`.
  - Remove `typeMorePrompt()` and the old `typeInvalidPrompt(more: Boolean)`.
- `recap` and `handoff` keep their lines and use `OnboardingRules.typeLabel` (labels now come from the offer table).

- [ ] **Step 1: Write the failing/updated copy tests.** In `OnboardingCopyTest`:
  - `AC1 - entry sends the category question with Résidentiel and Commercial`: assert `entry()` has 2 messages,
    second text `Étape 1 sur 6 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?`, buttons
    `[ChatButton("Résidentiel", action = OnboardingActions.category(RESIDENTIAL)), ChatButton("Commercial",
    action = OnboardingActions.category(COMMERCIAL))]`, and `categoryInvalidPrompt()` prepends
    `Choisissez la catégorie du bien.` then the same category message.
  - `AC2 - type prompt offers only the category's rental types with Proposer un bien labels and Retour`: assert
    `typePrompt(RESIDENTIAL)` buttons are `Appartement`, `Villa, maison`, `Chambre`, `Studio`, `Duplex`, `Retour`
    with actions `type:APARTMENT`, `type:HOUSE`, `type:ROOM`, `type:STUDIO`, `type:DUPLEX`, `type-back`;
    `typePrompt(COMMERCIAL)` buttons are `Bureau`, `Boutique, local commercial`, `Entrepôt, local industriel`,
    `Retour` with `type:OFFICE`, `type:RETAIL`, `type:INDUSTRIAL`, `type-back`; no `Terrain` or `Immeuble entier`;
    `typeInvalidPrompt(RESIDENTIAL)` prepends `Choisissez le type de bien dans la liste.`.
  - Keep the recap/handoff assertions updated for the new `typeLabel` labels where touched; assert no `Autre type`
    or category recap row is emitted.
  - Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingCopyTest' -Dsurefire.failIfNoSpecifiedTests=false`
    and expect failure.

- [ ] **Step 2: Implement the copy changes.** Add the constants/functions above, remove the *Autre type* prompt and
  *Autre type* button; ensure no string promises the deferred slices.

- [ ] **Step 3: Re-run the focused test and expect PASS.**

- [ ] **Step 4: Commit.**
  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt
  git commit -m "feat(server): add the property category prompt and filtered type copy"
  ```

---

### Task 3: Draft category column, step enum and forward migration

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V45_1__property-onboarding-category.sql`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingStep.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingDraftEntity.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/dao/OnboardingDraftRepositoryTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/util/jpa/EnumConverterTest.kt`

**Interfaces:**
- Produces: `OnboardingStep.PROPERTY_CATEGORY`; removes `OnboardingStep.PROPERTY_TYPE_MORE`;
  `OnboardingDraftEntity.propertyCategory: PropertyCategory? = null`.
- Produces schema: `T_ONBOARDING_DRAFT.property_category VARCHAR(30) DEFAULT NULL`, backfilled from
  `property_type` for existing rows with the old category mapping; rows without a type stay `NULL`.

- [ ] **Step 1: Write the failing/updated persistence tests.** In `OnboardingDraftRepositoryTest`:
  - extend the existing save/read test (or add `AC5 - property category, when chosen, is saved and read back`) to
    set `propertyCategory = PropertyCategory.COMMERCIAL`, assert it is read back, and add a test saving a draft
    without a category and asserting `null` (the column stays nullable for compatibility with the previous release).
  - In `EnumConverterTest`, assert `PROPERTY_CATEGORY` converts to/from database and that a stored old
    `"PROPERTY_TYPE_MORE"` reads as `OnboardingStep.UNKNOWN`.
  Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingDraftRepositoryTest,EnumConverterTest' -Dsurefire.failIfNoSpecifiedTests=false`
  and expect failure.

- [ ] **Step 2: Implement the enum, entity and migration.** Add `PROPERTY_CATEGORY` to `OnboardingStep`, remove
  `PROPERTY_TYPE_MORE`; add the nullable field/import to `OnboardingDraftEntity`; create
  `V45_1__property-onboarding-category.sql` with:
  ```sql
  ALTER TABLE T_ONBOARDING_DRAFT
      ADD COLUMN property_category VARCHAR(30) DEFAULT NULL;

  UPDATE T_ONBOARDING_DRAFT
  SET property_category = CASE property_type
      WHEN 'APARTMENT' THEN 'RESIDENTIAL'
      WHEN 'HOUSE' THEN 'RESIDENTIAL'
      WHEN 'ROOM' THEN 'RESIDENTIAL'
      WHEN 'STUDIO' THEN 'RESIDENTIAL'
      WHEN 'DUPLEX' THEN 'RESIDENTIAL'
      WHEN 'LAND' THEN 'RESIDENTIAL'
      WHEN 'BUILDING' THEN 'RESIDENTIAL'
      WHEN 'OFFICE' THEN 'COMMERCIAL'
      WHEN 'RETAIL' THEN 'COMMERCIAL'
      WHEN 'INDUSTRIAL' THEN 'COMMERCIAL'
      ELSE NULL
  END
  WHERE property_type IS NOT NULL;
  ```
  The `CHECK`/JPA converter already maps `PropertyCategory` by name (`PropertyCategoryConverter`).

- [ ] **Step 3: Run the focused tests and expect PASS** (Flyway clean/migrate applies the new column).

- [ ] **Step 4: Verify the backfill on a populated local database (`DATA-7`).** Before committing, on a scratch
  local MySQL database run the migrations up to `V45_0`, insert synthetic `T_ONBOARDING_DRAFT` rows with types
  `APARTMENT`, `LAND`, `BUILDING`, `OFFICE` and `NULL`, then apply `V45_1` and assert the backfilled categories are
  `RESIDENTIAL, RESIDENTIAL, RESIDENTIAL, COMMERCIAL, NULL`; drop the scratch database. Do not edit any existing
  migration.

- [ ] **Step 5: Commit.**
  ```bash
  git add modules/ndopify-server/src/main/resources/db/migration/common/V45_1__property-onboarding-category.sql \
    modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingStep.kt \
    modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingDraftEntity.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/dao/OnboardingDraftRepositoryTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/util/jpa/EnumConverterTest.kt
  git commit -m "feat(server): persist the onboarding property category"
  ```

---

### Task 4: Conversation state machine, category/type validation, edits and normalization

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationService.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationServiceTest.kt`

**Interfaces:**
- Consumes: `OnboardingRules.propertyTypes/typeFits/categoryLabel/typeLabel`, `OnboardingActions.category/type/`
  `TYPE_BACK`, `OnboardingCopy.categoryPrompt/categoryInvalidPrompt/typePrompt/typeInvalidPrompt`, `OnboardingStep.
  PROPERTY_CATEGORY`, `OnboardingDraftEntity.propertyCategory`.
- Produces the state transitions:
  - `start` resets to `PROPERTY_CATEGORY` with `propertyCategory = null`, `propertyType = null` (and clears all
    other answers as today) and returns `OnboardingCopy.entry()`.
  - `onText` at `PROPERTY_CATEGORY` returns `categoryInvalidPrompt()`; at `PROPERTY_TYPE` returns
    `typeInvalidPrompt(current.propertyCategory!!)`.
  - `onAction` at `PROPERTY_CATEGORY` accepts only `category:RESIDENTIAL` / `category:COMMERCIAL`, saves
    `propertyCategory` and `step = PROPERTY_TYPE` (clearing type) and returns `typePrompt(category)`; any other
    action re-sends `categoryPrompt()` without saving.
  - `onAction` at `PROPERTY_TYPE`: `type-back` clears `propertyCategory` and `propertyType`, sets
    `step = PROPERTY_CATEGORY` and returns `categoryPrompt()`; a `type:<PropertyType>` is accepted only when
    `typeFits(draft.propertyCategory, type, ListingType.RENTAL)`, otherwise re-sends the current type prompt (or
    category prompt if category is null) without saving; an accepted type advances to the city step (or finishes
    an edit).
  - `startEdit(TYPE)` sets `editing = true`, `step = PROPERTY_CATEGORY`, `propertyCategory = null`,
    `propertyType = null`; selecting category then a fitting type finishes the edit with `Réponse mise à jour.` and
    the updated recap.
  - `normalized` sends a draft at `UNKNOWN`, a draft at `PROPERTY_TYPE` with no category, or any draft beyond the
    type question whose saved type is null or does not fit its saved category for `RENTAL` back to
    `PROPERTY_CATEGORY` with `propertyType = null`, keeping all other answers and saving the fix; drafts with a
    valid category/type keep their step and answers.
- Removes `onPropertyTypeMoreAction`, the `PROPERTY_TYPE_MORE` branches and all `type-more` handling.

- [ ] **Step 1: Write the failing/updated service tests.** Update the existing helpers so every full walk uses
  `OnboardingActions.category(RESIDENTIAL)` before `OnboardingActions.type(APARTMENT)` (and update/remove every
  `TYPE_MORE` / `PROPERTY_TYPE_MORE` assertion and old prompt assertion). Add named tests:
  - `AC1 - start sends the category prompt and stores no category or type`; typed text re-asks category with
    `Choisissez la catégorie du bien.`; tapping a category stores it and asks the type.
  - `AC2 - residential and commercial type questions accept only their category's rental types` (residential
    apartment/villa label, commercial office accepted; `type:APARTMENT` after commercial re-asked without saving;
    typed answer re-asked with `Choisissez le type de bien dans la liste.`; `type-back` clears category/type and
    returns category prompt; stale `type-more` re-asked without saving).
  - `AC3 - editing Type de bien restarts at category and updates the recap` (category+type cleared on edit start;
    choosing a new category then a fitting type stores both, returns `Réponse mise à jour.` + updated recap +
    attestation/buttons; no creation service call).
  - `AC5 - existing invalid drafts return to the category question keeping other answers` (pre-change
    `LAND`/`BUILDING` type at `CITY`/`RECAP` with backfilled category -> category prompt, type null, city/owner
    kept; `UNKNOWN` step from old `PROPERTY_TYPE_MORE` -> category prompt; `PROPERTY_TYPE` without category ->
    category prompt; valid apartment/category draft unchanged).
  Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingConversationServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
  and expect failure.

- [ ] **Step 2: Implement the conversation transitions and normalization** in
  `OnboardingConversationService`, removing all old type-more methods/branches. Use
  `OnboardingRules.typeFits(draft.propertyCategory, type, ListingType.RENTAL)` for every accepted type action; keep
  `formatter`, `save` and tenant/agent lookups unchanged.

- [ ] **Step 3: Run the focused test and expect PASS.**

- [ ] **Step 4: Commit.**
  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationService.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationServiceTest.kt
  git commit -m "feat(server): ask and filter the onboarding property category"
  ```

---

### Task 5: Confirmation stores the chosen category

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingCreationService.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingCreationServiceTest.kt`

**Interfaces:**
- Consumes: `OnboardingDraftEntity.propertyCategory`.
- Produces: `create` passes `draft.propertyCategory` (never `OnboardingRules.category(...)`) to
  `OnboardedMandate`; a missing category or a type that does not fit the saved rental category throws
  `IllegalStateException` before any customer/mandate/listing write or draft deletion.

- [ ] **Step 1: Write the failing/updated creation tests.** In `OnboardingCreationServiceTest` set
  `propertyCategory` on `draft()`; change the captured `OnboardedMandate.propertyCategory` assertion to the draft's
  value and add `AC4 - confirmation stores the chosen commercial category instead of deriving it from the type`
  (draft `COMMERCIAL` + `OFFICE` -> `OnboardedMandate.propertyCategory == COMMERCIAL`), plus
  `AC4 - a draft missing a category or with a mismatched type creates nothing and keeps the draft` (null category
  or `RESIDENTIAL` + `LAND` / `COMMERCIAL` + `APARTMENT` throws and never calls customer/mandate/listing or
  `deleteById`). Remove the old `OnboardingRules.category` assertion.
  Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingCreationServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
  and expect failure.

- [ ] **Step 2: Implement the creation change** using `draft.propertyCategory` and the rental `typeFits` check
  before opening the customer/mandate/listing writes (still inside the single `@Transactional` method).

- [ ] **Step 3: Run the focused test and expect PASS.**

- [ ] **Step 4: Commit.**
  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingCreationService.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingCreationServiceTest.kt
  git commit -m "feat(server): store the chosen property category on confirmation"
  ```

---

### Task 6: Webhook endpoint and Telegram adapter tests, final verification and scope audit

**Files:**
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/AbstractTelegramOnboardingEndpointTest.kt`
- Modify: `.../endpoint/TelegramOnboardingEntryEndpointTest.kt`, `TelegramOnboardingConversationEndpointTest.kt`,
  `TelegramOnboardingConfirmEndpointTest.kt`, `TelegramOnboardingConfirmFailureEndpointTest.kt`,
  `TelegramOnboardingIsolationEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCallbackHandlerTest.kt`,
  `TelegramOnboardingMappingTest.kt`

**Interfaces:**
- Consumes: the new actions `category:RESIDENTIAL`, `category:COMMERCIAL`, `type:APARTMENT`, `type:OFFICE`, etc.,
  and the new copy from Tasks 1–5.
- Produces end-to-end webhook coverage through `POST /telegram/webhook` with MySQL and the mocked `TelegramClient`.

- [ ] **Step 1: Update and extend the webhook/adapter tests (write failing expectations first).**
  - In `AbstractTelegramOnboardingEndpointTest.walkToRecap`, insert `tap(chatId, "onb:category:RESIDENTIAL")` before
    `tap(chatId, "onb:type:APARTMENT")`; keep the rest of the rental walk unchanged.
  - `TelegramOnboardingEntryEndpointTest`: assert `/ajouter` sends intro + `Étape 1 sur 6 · Catégorie` with
    `onb:category:RESIDENTIAL` / `onb:category:COMMERCIAL`; invalid text, unlinked, unverified and group cases still
    create nothing.
  - `TelegramOnboardingConversationEndpointTest`: rewrite the property-type test to cover `AC1`/`AC2` — category
    prompt, invalid category text, residential list and labels/actions, commercial list and labels/actions,
    `type-back` clearing category/type, cross-category and stale `type-more`/typed answers re-asking without
    saving, and a commercial `OFFICE` walk; add `AC3` for Modifier → Type de bien restarting at category and
    returning the updated recap; assert `propertyCategory` stored on the draft at each step and no creation before
    confirm.
  - `TelegramOnboardingConfirmEndpointTest`: update the reset-draft expectations after *Ajouter un autre bien* to
    `OnboardingStep.PROPERTY_CATEGORY` and the category prompt; add `AC4 - confirming a commercial Bureau rental
    stores COMMERCIAL and OFFICE on the mandate and draft listing` (walk with `onb:category:COMMERCIAL`,
    `onb:type:OFFICE`; assert mandate/listing `propertyCategory == COMMERCIAL`, `propertyType == OFFICE`, handoff
    label `Bureau`), and keep the existing residential assertions.
  - `TelegramOnboardingConfirmFailureEndpointTest` and `TelegramOnboardingIsolationEndpointTest`: update every
    direct type tap/fixture to the category-first flow and help `walkToRecap`; keep failure rollback, tenant
    isolation and log-redaction assertions (`AC5` normalization via a fixture draft with a legacy type where
    useful).
  - `OnboardingTelegramCallbackHandlerTest`: replace every `OnboardingActions.TYPE_MORE` sample action with
    `OnboardingActions.category(PropertyCategory.RESIDENTIAL)` (or `TYPE_BACK`) and keep forged/stale callback
    assertions; `TelegramOnboardingMappingTest`: add `AC6 - category, type and type-back actions round trip through
    the onb prefix` (e.g. `onb:category:COMMERCIAL`, `onb:type:OFFICE`, `onb:type-back`) and keep the 64-byte
    guard.
  - Run the focused endpoint + adapter suite first to see failures:
    `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramOnboardingEntryEndpointTest,TelegramOnboardingConversationEndpointTest,TelegramOnboardingConfirmEndpointTest,TelegramOnboardingConfirmFailureEndpointTest,TelegramOnboardingIsolationEndpointTest,OnboardingTelegramCallbackHandlerTest,OnboardingTelegramMappingTest,OnboardingTelegramCommandTest' -Dsurefire.failIfNoSpecifiedTests=false`.

- [ ] **Step 2: Fix only test expectations/helpers and any production bug the suite exposes** (never loosen an
  assertion to make a test pass). Re-run the focused suite and expect PASS.

- [ ] **Step 3: Run the full server verification.**
  `mvn -pl modules/ndopify-server -am verify` (format first with
  `mvn -pl modules/ndopify-server antrun:run@ktlint-format` if ktlint complains); expect BUILD SUCCESS including the
  JaCoCo gate.

- [ ] **Step 4: Scope and copy audit.** `git status --short` and `git diff --stat origin/main` must show only
  `modules/ndopify-server` (onboarding domain, `V45_1` migration, tests); assert no `ndopify-dto`, web app, PRD
  `README.md`/index, prototype or `AGENTS.md` change; grep
  `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/{domain,dao,conversation,service,job}`
  for `platform.telegram` and expect no matches; grep the onboarding copy for `Autre type`, `type-more`, `Vente`,
  `Photos`, `48 h`, `/annuler`, `/position` and expect none (except intentional tests).

- [ ] **Step 5: Commit.**
  ```bash
  git add modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/telegram
  git commit -m "test(server): cover the category-first onboarding conversation end to end"
  ```

---

## QA

```yaml
- ac: AC1
  type: manual
  title: The bot opens onboarding with the category question before the type
  as: a linked, KYC-verified agent in a private chat with the TEST bot
  start: server: Telegram bot private chat, send /ajouter
  steps:
    - Send /ajouter.
    - Send "Appartement" as a text answer.
    - Tap "Résidentiel".
  expect:
    - The bot replies with the introduction and then "Étape 1 sur 6 · Catégorie" and "Le bien est-il pour y habiter ou pour une activité ?" with the buttons "Résidentiel" and "Commercial".
    - After "Appartement", the bot replies "Choisissez la catégorie du bien." and shows the category question and the same two buttons again.
    - After tapping "Résidentiel", the bot asks "Étape 1 sur 6 · Type de bien" with "Quel type de bien ?".
  note: Real Telegram delivery and inline keyboard are what TEST adds; storage and the absence of creation before confirmation are proved by AC1 unit and webhook tests.
- ac: AC2
  type: manual
  title: Type choices follow the chosen category with Proposer un bien labels and Retour
  as: a linked, KYC-verified agent in a private chat with the TEST bot
  start: server: Telegram bot private chat, send /ajouter
  steps:
    - Send /ajouter.
    - Tap "Résidentiel".
    - Tap "Retour".
    - Tap "Commercial".
  expect:
    - After "Résidentiel", the bot asks "Étape 1 sur 6 · Type de bien" and "Quel type de bien ?" with the buttons "Appartement", "Villa, maison", "Chambre", "Studio", "Duplex", "Retour" in that order, and no "Terrain" or "Immeuble entier".
    - After "Retour", the bot shows "Étape 1 sur 6 · Catégorie" with "Résidentiel" and "Commercial" again.
    - After "Commercial", the bot offers "Bureau", "Boutique, local commercial", "Entrepôt, local industriel", "Retour" in that order, with no residential type and no "Terrain".
  note: The user-approved design spec supersedes the PRD-004 prototype's old type list for this flow (its prototype folder is being extended by #783); compare against the AC2 checklist rather than the prototype's old type state. Rejection of cross-category, stale and typed answers is proved by AC2 tests.
- ac: AC3
  type: covered
  title: Editing Type de bien restarts at the category question and updates the recap
  note: The edit state machine, cleared answers and updated recap/attestation are module logic proved by AC3 unit and webhook integration tests; no deployed configuration changes them.
- ac: AC4
  type: covered
  title: Confirmation records the chosen category on the mandate and draft listing
  note: Transactional creation, stored category/type and refusal of missing/mismatched category are proved by AC4 unit and webhook integration tests against MySQL; TEST configuration adds nothing.
- ac: AC5
  type: covered
  title: Existing drafts are migrated and invalid rental types return to the category question
  note: The forward migration/backfill and draft normalization are proved by AC5 repository, converter and service tests plus the populated-database migration check; no deployed runner changes them.
- ac: AC6
  type: covered
  title: Onboarding rules mirror Proposer un bien maps and the conversation stays channel-neutral
  note: The category/type maps, labels, actions and absence of Telegram types in the core are unit tested; no deployed environment changes them.
```
