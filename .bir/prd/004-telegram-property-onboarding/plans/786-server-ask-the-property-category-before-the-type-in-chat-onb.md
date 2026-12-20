# Server ask the property category before the type in chat onboarding (#786) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #786 · **Epic:** #748 (PRD-004) · **Blocked by:** none

**Goal:** In the Telegram onboarding — rental and sale alike — ask the agent whether the property is *Résidentiel*
or *Commercial* after the transaction and before the property type, offer only the types *Proposer un bien* allows
for that category and transaction, and store the chosen category on the draft and the created mandate/listing.

**Architecture:** `ndopify-server` only. `OnboardingRules` mirrors `OfferPropertyRules`'s category/type tables and
the offer wizard's labels for both transactions because the server cannot depend on `ndopify-partner-central`; the
channel-neutral conversation keeps the transaction-first eight-step flow (step 1 *Transaction*, step 2 carries the
new `PROPERTY_CATEGORY` sub-question then *Type de bien*), adds a nullable `OnboardingDraftEntity.propertyCategory`
column (new forward migration `V51_0`), validates the type against the saved category and the draft's transaction,
and passes the stored category to `OnboardingCreationTransaction`. The Telegram adapter keeps its `onb:` prefix
mapping and gains no domain logic. `OnboardingStep.PROPERTY_TYPE_MORE`, `OnboardingActions.TYPE_MORE` and the
*Autre type* prompt disappear; existing drafts are backfilled by type and transaction and normalized back to the
category question when their type no longer fits their transaction's rules.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, JPA/Hibernate multi-tenancy, MySQL/Flyway, JUnit 5 + `kotlin.test`,
`mockito-kotlin`, `MockitoBean`/`MockitoSpyBean`, Maven with ktlint and JaCoCo.

**Spec:** [story #786](https://github.com/wutsi/ndopify-mono/issues/786) — its enriched body (acceptance criteria
AC1–AC6, assumptions and scope) and the approved design spec
[2026-12-18-telegram-property-category-design.md](../../../specs/2026-12-18-telegram-property-category-design.md)
(approach A), read with the story's approved revision: the transaction-first eight-step flow, the eight-step
progress labels and the merged sale flow supersede the spec's earlier six-step and rental-only wording. `UI: yes`
comes from
[PRD-004](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/README.md)
(status `ready`, Prototype column set in the PRD index). **Prototype delta: none** — the category and
filtered-type questions use the PRD-004 prototype's existing inline-keyboard question card pattern (`transaction`
then `type` states); no designer dispatch and no prototype/PRD README edit. Follow the story's exact French copy
and `Proposer un bien`'s labels; the only authored validation strings are the two listed below.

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
  `SALE_CATEGORIES_BY_TYPE`, `propertyTypes`, `typeFits` and the offer wizard's `PROPERTY_TYPE_LABELS` for rental
  and sale, pinned by tests. Labels are exactly *Appartement* (`APARTMENT`), *Villa, maison* (`HOUSE`), *Chambre*
  (`ROOM`), *Studio* (`STUDIO`), *Duplex* (`DUPLEX`), *Bureau* (`OFFICE`), *Boutique, local commercial* (`RETAIL`),
  *Entrepôt, local industriel* (`INDUSTRIAL`), *Terrain* (`LAND`), *Immeuble entier* (`BUILDING`); category labels
  are *Résidentiel* (`RESIDENTIAL`) and *Commercial* (`COMMERCIAL`). A rental offers neither `LAND` nor `BUILDING`
  (residential: `APARTMENT, HOUSE, ROOM, STUDIO, DUPLEX`; commercial: `OFFICE, RETAIL, INDUSTRIAL`); a sale offers
  residential `APARTMENT, HOUSE, STUDIO, DUPLEX, LAND` and commercial `OFFICE, RETAIL, INDUSTRIAL, LAND, BUILDING`
  (no `ROOM`), with `LAND` under both categories and `BUILDING` under commercial only. Remove the old
  `OnboardingRules.MAIN_TYPES`, `MORE_TYPES` and `category(type)` derivation; legacy `VILLA`/`UNKNOWN` fit no
  category and keep a label fallback so stored data never throws.
- **Sale and rental share the step (SOC-4, DRY-1, API-3):** sale onboarding (#750) uses the same `PROPERTY_TYPE`
  step, `OnboardingCopy.typePrompt`, `OnboardingRules` maps and `OnboardingCreationTransaction`.
  `OnboardingRules.propertyTypes(category, listingType)` and `typeFits(category, type, listingType)`,
  `OnboardingCopy.typePrompt(category, listingType)` and `typeInvalidPrompt(category, listingType)` take the
  draft's transaction; the category question, type validation (`typeFits(..., draft.listingType)`), edit restart
  and the stored `draft.propertyCategory` apply to both rental and sale. A transaction change from the recap keeps
  the saved category and type when they fit the new transaction and otherwise clears both and asks the category
  question then the type question before the new branch's terms.
- **Channel-neutral core and thin adapter (SOC-1, KISS-1, KISS-5, DRY-1):** `com.wutsi.ndopify.onboarding.server`
  (`domain`, `dao`, `conversation`, `service`, `job`) imports no `com.wutsi.ndopify.platform.telegram.*` type. New
  semantic actions are `category:<PropertyCategory>`, `type:<PropertyType>` and `type-back`; only
  `onboarding.server.telegram` prefixes `onb:` and maps messages. Remove `TYPE_MORE`/`type-more` and
  `PROPERTY_TYPE_MORE`.
- **Copy and progress (DRY-1, DOC-2, PRIV-22):** the flow stays transaction-first and eight steps. `start` keeps
  `OnboardingStep.TRANSACTION`; `entry(ttlHours: Int)` keeps sending the introduction then *Étape 1 sur 8 ·
  Transaction* / *Location ou vente ?*. After the transaction is chosen, the category prompt is *Étape 2 sur 8 ·
  Catégorie* with *Le bien est-il pour y habiter ou pour une activité ?* and buttons *Résidentiel* / *Commercial*;
  the type prompt stays *Étape 2 sur 8 · Type de bien* / *Quel type de bien ?* with that category and transaction's
  allowed types (labels from `OnboardingRules.typeLabel`) and *Retour* last. Invalid answers use `Choisissez la
  catégorie du bien.` and `Choisissez le type de bien dans la liste.`. No category recap row, no new
  handoff/confirmation copy and no new copy for deferred slices; the recap keeps its `recap(draft, cityName,
  neighbourhoodName, formatter, photoCount = 0)` signature and labels through `OnboardingRules.typeLabel`.
  Dates/amounts continue through `TenantFormatter` (untouched).
- **Schema and compatibility (DATA-1, DATA-2, DATA-3, DATA-5, API-3):** a new forward migration
  `V51_0__property-onboarding-category.sql` — the next version above `main`'s highest `V50_0`; `V45_1` and `V49_0`
  both sort before `V50_0` and Flyway (`outOfOrder` unset) refuses them on deployed databases — adds a nullable
  `property_category VARCHAR(30) DEFAULT NULL` to `T_ONBOARDING_DRAFT` and backfills it by type and transaction
  (rental: residential for `APARTMENT`, `HOUSE`, `ROOM`, `STUDIO`, `DUPLEX`, `LAND`, `BUILDING`; commercial for
  `OFFICE`, `RETAIL`, `INDUSTRIAL`; sale: residential for `APARTMENT`, `HOUSE`, `STUDIO`, `DUPLEX`, `LAND`;
  commercial for `OFFICE`, `RETAIL`, `INDUSTRIAL`, `BUILDING`; no category for `ROOM`). No existing migration is
  edited and the previous release keeps reading/writing during deploy. Stored step values are not rewritten; a
  stored `PROPERTY_TYPE_MORE` reads as `UNKNOWN`.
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
   `type:APARTMENT`, and a saved *Résidentiel* draft `type:OFFICE`, for rental and sale alike; the removed
   `type:type-more`/`type-more` and unknown actions re-send the current prompt without saving; a typed answer at the
   type question re-sends it with `Choisissez le type de bien dans la liste.`; *Retour* and *Modifier → Type de
   bien* clear both category and type; only *Confirmer* on the recap creates.
2. **Terrain, Immeuble entier, Chambre or a wrong label/order leaks into a transaction:** every rental category
   map excludes `LAND` and `BUILDING`; the sale maps exclude `ROOM` and offer `LAND` under both categories and
   `BUILDING` only under commercial; every list, label and order equals *Proposer un bien*'s (`Villa, maison`,
   `Boutique, local commercial`, `Entrepôt, local industriel`, `Immeuble entier` included); no path hard-codes
   `ListingType.RENTAL` for the property type; the shared `typeLabel` change also updates the handoff, recap and
   position-capture labels (`Maison` → `Villa, maison`, etc.) wherever existing tests assert them.
3. **An existing draft is stranded or loses answers:** removing `PROPERTY_TYPE_MORE` from the enum makes stored old
   rows read `UNKNOWN`; normalization uses `draft.listingType` and sends a draft at `UNKNOWN`, at `PROPERTY_TYPE`
   without a category, or beyond the type question with no type or a type that does not fit its saved category for
   its transaction back to `PROPERTY_CATEGORY` with category and type cleared while keeping other answers (city,
   neighbourhood, facts, rent/price, owner, photos); a valid draft continues where it was, the corrected step is
   saved so no draft is stuck on an unknown step, and no turn throws for an old row. Sale drafts are covered: a
   backfilled sale *Immeuble entier* under commercial stays valid, a sale *Chambre* returns to the category
   question.
4. **The created mandate/listing still derives the category from the type:** `OnboardingCreationTransaction` must
   pass `draft.propertyCategory` (rental commercial + `OFFICE` stores `COMMERCIAL`; sale commercial + `BUILDING`
   stores `COMMERCIAL` and `BUILDING`, not a derived value) and refuse a draft missing a category or with a type
   that does not fit it for its transaction without creating anything or deleting the draft. No caller of the
   removed `OnboardingRules.category(type)` may remain.
5. **Copy, progress or scope drifts:** `start` stores `TRANSACTION`, `entry(ttlHours)` sends intro + *Étape 1 sur
   8 · Transaction*, the category prompt is *Étape 2 sur 8 · Catégorie*, the type prompt stays *Étape 2 sur 8 ·
   Type de bien*; no *Étape 1 sur 6* string, no *Autre type*, no category recap row and no new deferred-slice copy
   appears; `OnboardingDraftSummary.stepNumber` maps `PROPERTY_CATEGORY` and `PROPERTY_TYPE` to 2 and has no
   `PROPERTY_TYPE_MORE` branch; no prototype file, PRD README or PRD index is edited.
6. **A transaction change is left with a mismatched pair:** changing transaction from the recap keeps the saved
   category and type only when `typeFits(category, type, newListingType)`, and otherwise re-asks the category
   question (then type) before the new branch's terms, so a rental *Chambre* converted to *Vente* or a sale
   *Terrain*/*Immeuble entier* converted to *Location* can never reach confirmation with an invalid category/type.

---

## File Structure

**Production (under `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/`):**

- `onboarding/server/conversation/OnboardingRules.kt` — mirror the offer category/type maps, order, `propertyTypes`,
  `typeFits`, type/category labels for rental and sale; remove `MAIN_TYPES`, `MORE_TYPES` and `category(type)`.
- `onboarding/server/conversation/OnboardingActions.kt` — add `category(PropertyCategory)`, remove `TYPE_MORE`.
- `onboarding/server/conversation/OnboardingCopy.kt` — category prompt/invalid copy, category-and-transaction-aware
  type prompt with *Retour*, remove *Autre type* prompts; keep `entry(ttlHours)` and the recap/handoff signatures.
- `onboarding/server/conversation/OnboardingDraftSummary.kt` — map `PROPERTY_CATEGORY` and `PROPERTY_TYPE` to step 2,
  remove `PROPERTY_TYPE_MORE`.
- `onboarding/server/domain/OnboardingStep.kt`, `OnboardingDraftEntity.kt` — add `PROPERTY_CATEGORY`, remove
  `PROPERTY_TYPE_MORE`; add nullable `propertyCategory: PropertyCategory?`.
- `onboarding/server/service/OnboardingConversationService.kt` — transaction-first category/type state machine,
  validation against the draft's category and transaction, *Retour*, recap type edit starting at category,
  transaction-change handling and normalization of existing drafts.
- `onboarding/server/service/OnboardingCreationTransaction.kt` — store `draft.propertyCategory` for rental and sale
  and refuse a missing or mismatched category/type without side effects.
- `src/main/resources/db/migration/common/V51_0__property-onboarding-category.sql` — nullable column + backfill.

**Tests (under `modules/ndopify-server/src/test/`):**

- `kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingRulesTest.kt`, `OnboardingCopyTest.kt`,
  `OnboardingDraftSummaryTest.kt`.
- `kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationServiceTest.kt`,
  `OnboardingSaleConversationServiceTest.kt`, `OnboardingSaleEditTransactionTest.kt`,
  `OnboardingCreationTransactionTest.kt`, `OnboardingCreationServiceTest.kt` (fixture only if touched),
  `OnboardingPhotoConversationTest.kt`, `OnboardingDraftLifecycleConversationTest.kt`.
- `kotlin/com/wutsi/ndopify/onboarding/server/dao/OnboardingDraftRepositoryTest.kt`,
  `kotlin/com/wutsi/ndopify/util/jpa/EnumConverterTest.kt`.
- `kotlin/com/wutsi/ndopify/onboarding/server/endpoint/AbstractTelegramOnboardingEndpointTest.kt`,
  `TelegramOnboardingEntryEndpointTest.kt`, `TelegramOnboardingConversationEndpointTest.kt`,
  `TelegramOnboardingConfirmEndpointTest.kt`, `TelegramOnboardingConfirmFailureEndpointTest.kt`,
  `TelegramOnboardingIsolationEndpointTest.kt`, `TelegramOnboardingDraftLifecycleEndpointTest.kt`,
  `TelegramOnboardingPhotosEndpointTest.kt`, `TelegramOnboardingPhotoConfirmEndpointTest.kt`,
  `TelegramOnboardingSaleEndpointTest.kt`, `TelegramOnboardingSaleConfirmEndpointTest.kt`.
- `kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCallbackHandlerTest.kt`,
  `TelegramOnboardingMappingTest.kt`, `OnboardingTelegramCommandTest.kt`.
- `kotlin/com/wutsi/ndopify/onboarding/server/service/PositionCaptureServiceTest.kt`,
  `endpoint/TelegramPositionCaptureEndpointTest.kt`, `endpoint/TelegramPositionCaptureErrorEndpointTest.kt`,
  `endpoint/TelegramPositionCaptureIsolationEndpointTest.kt` — updated only where they assert the shared
  `OnboardingRules.typeLabel` labels (`Maison` → `Villa, maison`, etc.).
- `src/test/resources/db/test/onboarding/OnboardingFlowEndpoint.sql` — reviewed; it inserts no
  `T_ONBOARDING_DRAFT` row, so it needs no column change (an added legacy-draft fixture would set
  `property_category` NULL). `OnboardingDraftPhotoRepository.sql`'s existing nullable draft inserts stay valid.
  No other test resource fixture is required; Kotlin draft builders set a valid `propertyCategory`.

---

### Task 1: Mirror the offer category/type rules for rental and sale and semantic actions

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
- **Interface decision (DEEP-7):** weighed against a `typePrompt(category)` that assumes `RENTAL` plus a separate
  sale method (rejected: duplicates the transaction rule and ignores the merged #750 sale flow) and against a
  category-only helper (rejected: the type list needs the transaction for `LAND`/`BUILDING`/`ROOM`); one
  `propertyTypes(category, listingType)` and `typeFits(category, type, listingType)` mirror `OfferPropertyRules`
  and every caller passes the draft's `listingType`. Pure in-process logic: tests cross the interface with no fake
  (DEEP-5).

- [ ] **Step 1: Write the failing/updated rules test.** In `OnboardingRulesTest`, replace the old `AC2 - the
  approved type lists and categories are stable` test with `AC6 - category and type maps and labels mirror
  Proposer un bien`, asserting:
  - `propertyTypes(RESIDENTIAL, RENTAL)` is `[APARTMENT, HOUSE, ROOM, STUDIO, DUPLEX]` and
    `propertyTypes(COMMERCIAL, RENTAL)` is `[OFFICE, RETAIL, INDUSTRIAL]`; neither contains `LAND` or `BUILDING`.
  - `propertyTypes(RESIDENTIAL, SALE)` is `[APARTMENT, HOUSE, STUDIO, DUPLEX, LAND]` and
    `propertyTypes(COMMERCIAL, SALE)` is `[OFFICE, RETAIL, INDUSTRIAL, LAND, BUILDING]`; neither contains `ROOM`.
  - `typeFits(RESIDENTIAL, APARTMENT, RENTAL)` and `typeFits(COMMERCIAL, OFFICE, RENTAL)` are true;
    `typeFits(COMMERCIAL, APARTMENT, RENTAL)`, `typeFits(RESIDENTIAL, LAND, RENTAL)`,
    `typeFits(RESIDENTIAL, BUILDING, RENTAL)`, `typeFits(null, APARTMENT, RENTAL)`,
    `typeFits(RESIDENTIAL, UNKNOWN, RENTAL)`, `typeFits(RESIDENTIAL, VILLA, RENTAL)` are false; sale accepts `LAND`
    under both categories, `BUILDING` only under `COMMERCIAL`, and `ROOM` under neither.
  - `typeLabel` returns exactly `Appartement`, `Villa, maison`, `Chambre`, `Studio`, `Duplex`, `Bureau`,
    `Boutique, local commercial`, `Entrepôt, local industriel`, `Terrain`, `Immeuble entier` for those types and
    `categoryLabel` returns `Résidentiel` / `Commercial`.
  Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingRulesTest' -Dsurefire.failIfNoSpecifiedTests=false`
  and expect failure (missing members / old assertions).

- [ ] **Step 2: Implement the rules and actions.** In `OnboardingRules`, replace `MAIN_TYPES`, `MORE_TYPES`,
  `LABELS` and `category(type)` with the two ordered maps (`CATEGORIES_BY_TYPE` and the sale map built from it with
  `LAND` under both categories and `BUILDING` under commercial only, `ROOM` removed for sale), `propertyTypes`,
  `typeFits` (unknown/null/legacy type never fits), `typeLabel` and `categoryLabel` with the exact labels above
  (`typeLabel` keeps `?: type.name` for legacy types). In `OnboardingActions`, remove `TYPE_MORE` and add
  `category(PropertyCategory)`; import `PropertyCategory`.

- [ ] **Step 3: Run the focused test and expect PASS** with the command from Step 1.

- [ ] **Step 4: Commit.**
  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingRules.kt \
    modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingActions.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingRulesTest.kt
  git commit -m "feat(server): mirror offer category and type rules in onboarding"
  ```

---

### Task 2: Category prompt and category/transaction-filtered type prompt copy

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt`

**Interfaces:**
- Consumes: `OnboardingRules.propertyTypes`, `typeLabel`, `categoryLabel`; `OnboardingActions.category`, `type`,
  `TYPE_BACK`.
- Produces in `OnboardingCopy`:
  - keeps `fun entry(ttlHours: Int): ChatReply` (intro then `transactionPrompt()`, unchanged: *Étape 1 sur 8 ·
    Transaction*) and `fun transactionPrompt(): ChatReply`.
  - `const val PROPERTY_CATEGORY_META = "Étape 2 sur 8 · Catégorie"`
  - `const val CATEGORY_INVALID = "Choisissez la catégorie du bien."`
  - `fun categoryPrompt(): ChatReply` — one message with `lines(PROPERTY_CATEGORY_META, "Le bien est-il pour y
    habiter ou pour une activité ?")` and buttons `ChatButton("Résidentiel", OnboardingActions.category(RESIDENTIAL))`
    then `ChatButton("Commercial", OnboardingActions.category(COMMERCIAL))`.
  - `fun categoryInvalidPrompt(): ChatReply` — `ChatMessage(CATEGORY_INVALID)` followed by `categoryPrompt`'s message.
  - `fun typePrompt(category: PropertyCategory, listingType: ListingType): ChatReply` — `lines(TYPE_META, "Quel type
    de bien ?")` with `propertyTypes(category, listingType)` buttons (`typeLabel`, `OnboardingActions.type`) plus
    `ChatButton("Retour", OnboardingActions.TYPE_BACK)` last.
  - `fun typeInvalidPrompt(category: PropertyCategory, listingType: ListingType): ChatReply` —
    `ChatMessage(INVALID_TYPE)` followed by `typePrompt(category, listingType)`'s message.
  - Remove `typeMorePrompt()`, the no-argument `typePrompt()` and the old `typeInvalidPrompt(more: Boolean)`.
- `recap(draft, cityName, neighbourhoodName, formatter, photoCount = 0)` and `handoff(...)` keep their signatures
  and use `OnboardingRules.typeLabel` (labels now come from the offer table).

- [ ] **Step 1: Write the failing/updated copy tests.** In `OnboardingCopyTest`:
  - `AC1 - entry sends the transaction question and the category prompt is step 2 of 8`: assert `entry(48)` has 2
    messages, second text `Étape 1 sur 8 · Transaction\nLocation ou vente ?` with buttons `Location` and `Vente`
    (never the category question); assert `categoryPrompt()` text `Étape 2 sur 8 · Catégorie\nLe bien est-il pour
    y habiter ou pour une activité ?` and buttons
    `[ChatButton("Résidentiel", action = OnboardingActions.category(RESIDENTIAL)), ChatButton("Commercial",
    action = OnboardingActions.category(COMMERCIAL))]`; assert `categoryInvalidPrompt()` prepends
    `Choisissez la catégorie du bien.` then the same category message.
  - `AC2 - type prompt offers only the category's types for the transaction with Proposer un bien labels and
    Retour`: assert `typePrompt(RESIDENTIAL, RENTAL)` buttons are `Appartement`, `Villa, maison`, `Chambre`,
    `Studio`, `Duplex`, `Retour` with actions `type:APARTMENT`, `type:HOUSE`, `type:ROOM`, `type:STUDIO`,
    `type:DUPLEX`, `type-back`; `typePrompt(COMMERCIAL, RENTAL)` buttons are `Bureau`, `Boutique, local
    commercial`, `Entrepôt, local industriel`, `Retour` with `type:OFFICE`, `type:RETAIL`, `type:INDUSTRIAL`,
    `type-back`; `typePrompt(RESIDENTIAL, SALE)` buttons are `Appartement`, `Villa, maison`, `Studio`, `Duplex`,
    `Terrain`, `Retour`; `typePrompt(COMMERCIAL, SALE)` buttons are `Bureau`, `Boutique, local commercial`,
    `Entrepôt, local industriel`, `Terrain`, `Immeuble entier`, `Retour`; no `Terrain` or `Immeuble entier` for a
    rental and no `Chambre` for a sale; `typeInvalidPrompt(RESIDENTIAL, RENTAL)` prepends `Choisissez le type de
    bien dans la liste.`.
  - Update every existing assertion that calls `entry(48)`/`entry(24)` to the unchanged transaction entry, and
    every recap/handoff assertion for the offer labels (`Maison` → `Villa, maison`, etc.); assert no `Autre type`,
    no category recap row and no `Étape 1 sur 6`.
  - Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingCopyTest' -Dsurefire.failIfNoSpecifiedTests=false`
    and expect failure.

- [ ] **Step 2: Implement the copy changes.** Add the constants/functions above, remove the *Autre type* prompt and
  *Autre type* button; ensure no string promises the deferred slices and `entry` stays untouched.

- [ ] **Step 3: Re-run the focused test and expect PASS.**

- [ ] **Step 4: Commit.**
  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt
  git commit -m "feat(server): add the property category prompt and filtered type copy"
  ```

---

### Task 3: Draft category column, step enum, migration V51_0 and draft summary

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V51_0__property-onboarding-category.sql`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingStep.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingDraftEntity.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingDraftSummary.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingDraftSummaryTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/dao/OnboardingDraftRepositoryTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/util/jpa/EnumConverterTest.kt`

**Interfaces:**
- Produces: `OnboardingStep.PROPERTY_CATEGORY`; removes `OnboardingStep.PROPERTY_TYPE_MORE`;
  `OnboardingDraftEntity.propertyCategory: PropertyCategory? = null`;
  `OnboardingDraftSummary.stepNumber(PROPERTY_CATEGORY)` and `stepNumber(PROPERTY_TYPE)` are 2, no
  `PROPERTY_TYPE_MORE` branch, `UNKNOWN` stays 1.
- Produces schema: `T_ONBOARDING_DRAFT.property_category VARCHAR(30) DEFAULT NULL`, backfilled from
  `property_type` by `listing_type` as above; rows without a type stay `NULL`. Migration version must be `51_0`
  (not `45_1`, not `49_0`, both below the applied `V50_0`).

- [ ] **Step 1: Write the failing/updated persistence and summary tests.** In `OnboardingDraftRepositoryTest`:
  - extend the existing save/read test (or add `AC5 - property category, when chosen, is saved and read back`) to
    set `propertyCategory = PropertyCategory.COMMERCIAL`, assert it is read back, and add a test saving a draft
    without a category and asserting `null` (the column stays nullable for compatibility with the previous release).
  - In `EnumConverterTest`, assert `PROPERTY_CATEGORY` converts to/from database and that a stored old
    `"PROPERTY_TYPE_MORE"` reads as `OnboardingStep.UNKNOWN`.
  - In `OnboardingDraftSummaryTest`, replace `OnboardingStep.PROPERTY_TYPE_MORE to 2` with
    `OnboardingStep.PROPERTY_CATEGORY to 2` and keep `PROPERTY_TYPE to 2`, `UNKNOWN to 1`; update the summary
    assertions for the offer labels (`Maison` → `Villa, maison`).
  Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingDraftRepositoryTest,EnumConverterTest,OnboardingDraftSummaryTest' -Dsurefire.failIfNoSpecifiedTests=false`
  and expect failure.

- [ ] **Step 2: Implement the enum, entity, summary and migration.** Add `PROPERTY_CATEGORY` to `OnboardingStep`,
  remove `PROPERTY_TYPE_MORE`; add the nullable field/import to `OnboardingDraftEntity`; map `PROPERTY_CATEGORY`
  and `PROPERTY_TYPE` to step 2 in `OnboardingDraftSummary.stepNumber` (remove `PROPERTY_TYPE_MORE`); create
  `V51_0__property-onboarding-category.sql` with:
  ```sql
  ALTER TABLE T_ONBOARDING_DRAFT
      ADD COLUMN property_category VARCHAR(30) DEFAULT NULL;

  UPDATE T_ONBOARDING_DRAFT
  SET property_category = CASE
      WHEN listing_type = 'SALE' THEN CASE property_type
          WHEN 'APARTMENT' THEN 'RESIDENTIAL'
          WHEN 'HOUSE' THEN 'RESIDENTIAL'
          WHEN 'STUDIO' THEN 'RESIDENTIAL'
          WHEN 'DUPLEX' THEN 'RESIDENTIAL'
          WHEN 'LAND' THEN 'RESIDENTIAL'
          WHEN 'OFFICE' THEN 'COMMERCIAL'
          WHEN 'RETAIL' THEN 'COMMERCIAL'
          WHEN 'INDUSTRIAL' THEN 'COMMERCIAL'
          WHEN 'BUILDING' THEN 'COMMERCIAL'
          ELSE NULL
      END
      ELSE CASE property_type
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
  END
  WHERE property_type IS NOT NULL;
  ```
  The `PropertyCategoryConverter` (in `EnumConverters.kt`) already maps `PropertyCategory` by name.

- [ ] **Step 3: Run the focused tests and expect PASS** (Flyway clean/migrate applies the new column).

- [ ] **Step 4: Verify the ordering and backfill on a populated local database (`DATA-7`).** On a scratch local MySQL
  database apply the common migrations through `V50_0`, insert synthetic `T_ONBOARDING_DRAFT` rows — rental with
  `APARTMENT`, `ROOM`, `LAND`, `BUILDING`, `OFFICE`, `NULL`; sale with `HOUSE`, `STUDIO`, `LAND`, `BUILDING`, `ROOM`,
  `OFFICE`, `NULL` — then let Flyway apply `V51_0` (proving it is accepted after `V50_0` with `outOfOrder` unset).
  Assert rental categories `RESIDENTIAL, RESIDENTIAL, RESIDENTIAL, RESIDENTIAL, COMMERCIAL, NULL` and sale categories
  `RESIDENTIAL, RESIDENTIAL, RESIDENTIAL, COMMERCIAL, NULL, COMMERCIAL, NULL`; drop the scratch database. Do not
  edit any existing migration.

- [ ] **Step 5: Commit.**
  ```bash
  git add modules/ndopify-server/src/main/resources/db/migration/common/V51_0__property-onboarding-category.sql \
    modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingStep.kt \
    modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingDraftEntity.kt \
    modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingDraftSummary.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingDraftSummaryTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/dao/OnboardingDraftRepositoryTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/util/jpa/EnumConverterTest.kt
  git commit -m "feat(server): persist the onboarding property category"
  ```

---

### Task 4: Conversation state machine for rental and sale, validation, edits, transaction change and normalization

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationService.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingSaleConversationServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingSaleEditTransactionTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingDraftLifecycleConversationTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingPhotoConversationTest.kt`

**Interfaces:**
- Consumes: `OnboardingRules.propertyTypes/typeFits/categoryLabel/typeLabel`, `OnboardingActions.category/type/`
  `TYPE_BACK`, `OnboardingCopy.categoryPrompt/categoryInvalidPrompt/typePrompt/typeInvalidPrompt/entry(ttlHours)`,
  `OnboardingStep.PROPERTY_CATEGORY`, `OnboardingDraftEntity.propertyCategory`.
- Produces the state transitions:
  - `start` stays at `OnboardingStep.TRANSACTION` with `listingType = RENTAL` and returns
    `OnboardingCopy.entry(policy.ttlHours())`; `restart` stays at `TRANSACTION` and re-sends
    `transactionPrompt()`.
  - `onTransactionAction` (fresh draft): on *Location* or *Vente*, clears `propertyCategory` and `propertyType`,
    stores `listingType`, sets `step = PROPERTY_CATEGORY` and returns `categoryPrompt()`; it no longer returns
    `typePrompt()`. On a transaction change (`changingTransaction`, from the recap): clears the branch terms as
    today; keeps the saved category and type when `typeFits(propertyCategory, propertyType, newListingType)`,
    continuing to the new branch's price/terms (`rentPrompt` or `salePricePrompt`) as today; otherwise clears both
    and sets `step = PROPERTY_CATEGORY` returning `categoryPrompt()`, and after category then type continues to
    the new branch's price/terms (`rentPrompt` or `salePricePrompt`) instead of the city.
  - `onText` at `TRANSACTION` returns `transactionPrompt()`; at `PROPERTY_CATEGORY` returns
    `categoryInvalidPrompt()`; at `PROPERTY_TYPE` returns `typeInvalidPrompt(current.propertyCategory!!,
    current.listingType)`.
  - `onAction` at `PROPERTY_CATEGORY` accepts only `category:RESIDENTIAL` / `category:COMMERCIAL`, saves
    `propertyCategory` and `step = PROPERTY_TYPE` (clearing type) and returns
    `typePrompt(category, draft.listingType)`; any other action (stale, forged, type or type-back) re-sends
    `categoryPrompt()` without saving.
  - `onAction` at `PROPERTY_TYPE`: `type-back` clears `propertyCategory` and `propertyType`, sets
    `step = PROPERTY_CATEGORY` and returns `categoryPrompt()`; a `type:<PropertyType>` is accepted only when
    `typeFits(draft.propertyCategory, type, draft.listingType)`, otherwise re-sends the current type prompt (or the
    category prompt if category is null) without saving; an accepted type: in an edit finishes with
    `Réponse mise à jour.` and the updated recap; during a transaction change continues to the new branch's
    price/terms (`rentPrompt` or `salePricePrompt`); otherwise advances to the city step as today.
  - `startEdit(TYPE)` sets `editing = true`, `step = PROPERTY_CATEGORY`, `propertyCategory = null`,
    `propertyType = null` for both rental and sale; selecting category then a fitting type finishes the edit with
    `Réponse mise à jour.` and the updated recap.
  - `normalized` uses `draft.listingType`: sends a draft at `UNKNOWN`, a draft at `PROPERTY_TYPE` without a saved
    category, or a draft beyond the type question whose saved type is null or does not fit its saved category for
    its transaction (`typeFits(propertyCategory, propertyType, listingType)`) back to `PROPERTY_CATEGORY` with
    `propertyCategory = null` and `propertyType = null`, keeping all other answers and saving the corrected draft;
    a draft at `PROPERTY_CATEGORY` clears any stale category/type; drafts with a valid category/type keep their
    step and answers. `prompt()` never throws for a missing category (falls back to `categoryPrompt()`), so a
    resumed old draft cannot fail.
  - Removes `onPropertyTypeMoreAction`, the `PROPERTY_TYPE_MORE` branches and all `type-more` handling.

- [ ] **Step 1: Write the failing/updated service tests.** Update the existing helpers so every full walk uses
  `OnboardingActions.transaction(...)` then `OnboardingActions.category(RESIDENTIAL|COMMERCIAL)` before
  `OnboardingActions.type(...)`, and every draft builder (`storeDraft`, `fullDraft`, `saleDraft`, `rentalDraft`,
  `draftFixture`, etc.) sets a `propertyCategory` that fits its saved type and `listingType` (`APARTMENT` +
  `RESIDENTIAL`, `HOUSE` + `RESIDENTIAL`, `OFFICE` + `COMMERCIAL`, sale `BUILDING` + `COMMERCIAL`, sale `LAND` +
  `RESIDENTIAL` as chosen). Remove every `TYPE_MORE` / `PROPERTY_TYPE_MORE` assertion and old prompt assertion.
  Update expected labels for the offer labels (`Maison` → `Villa, maison`, etc.) on recap, handoff, summary,
  draft-exists and cancel assertions, and keep `entry(48)`/`entry(24)` and `recap(...)` calls with their current
  signatures. Add named tests:
  - `OnboardingConversationServiceTest`:
    - `AC1 - start keeps the transaction step and the category prompt follows the transaction choice` (entry/intro;
      draft at `TRANSACTION`; tapping RENTAL returns `categoryPrompt()` with *Étape 2 sur 8 · Catégorie*; draft at
      `PROPERTY_CATEGORY` with no category/type; typed text re-asks category with `Choisissez la catégorie du
      bien.`; tapping a category stores it and asks the type).
    - `AC2 - residential and commercial type questions accept only their category's rental types` (residential
      apartment/villa label/order, commercial office accepted; `type:APARTMENT` after commercial re-asked without
      saving; typed answer re-asked with `Choisissez le type de bien dans la liste.`; `type-back` clears
      category/type and returns category prompt; stale `type-more` re-asked without saving).
    - `AC3 - editing Type de bien restarts at category and updates the recap` (category+type cleared on edit start;
      choosing a new category then a fitting type stores both, returns `Réponse mise à jour.` + updated recap +
      attestation/buttons; no creation service call).
    - `AC5 - existing invalid rental drafts return to the category question keeping other answers` (pre-change
      `LAND`/`BUILDING` at `CITY`/`RECAP` with backfilled category -> category prompt, category/type null, city/
      owner kept and corrected step saved; `UNKNOWN` step from old `PROPERTY_TYPE_MORE` -> category prompt;
      `PROPERTY_TYPE` without category -> category prompt; valid apartment/category draft unchanged).
    - `AC2 - a transaction change keeps a fitting category and type and re-asks category for a rental Chambre to
      Vente` (recap edit Transaction, Vente keeps RESIDENTIAL+APARTMENT; a rental ROOM then Vente clears both,
      asks category, then sale type, then sale price before the sale recap).
  - `OnboardingSaleConversationServiceTest`: all walks and drafts updated for transaction -> category -> type;
    `AC1 - tapping Vente asks the category question before the sale type question` (category prompt, step
    `PROPERTY_CATEGORY`, no category/type; category then type step `PROPERTY_TYPE`); `AC2 - the sale branch offers
    the category's sale types and rejects Chambre and cross-category types` (residential `[APARTMENT, HOUSE,
    STUDIO, DUPLEX, LAND]`, commercial `[OFFICE, RETAIL, INDUSTRIAL, LAND, BUILDING]`, commercial BUILDING
    accepted, ROOM refused, cross-category re-asked, `type-back` clears both); recap/handoff labels
    (`Villa, maison`, `Immeuble entier`, etc.) in existing AC assertions.
  - `OnboardingSaleEditTransactionTest`: `AC5 - editing shared sale answers ...` (edit TYPE starts at the category
    question, choosing category then type stores both and returns `Réponse mise à jour.` + updated sale recap;
    city/neighbourhood/facts/owner unchanged); transaction-change tests updated for a fixture with
    `propertyCategory` (Vente → Location with HOUSE+RESIDENTIAL keeps them and asks rent; Location → Vente with
    APARTMENT+RESIDENTIAL keeps them and asks sale price); add `AC2 - changing Transaction from Vente to Location
    with a sale Terrain or Immeuble clears category and type and asks the category question before the rental
    terms`; update stale/wrong-step assertions.
  - `OnboardingDraftLifecycleConversationTest` and `OnboardingPhotoConversationTest`: fixtures set
    `propertyCategory`; summaries and recaps use the offer labels; transaction-change and edit tests walk
    category; `entry(24)` stays the intro + transaction question; `recap(..., photoCount)` calls keep their
    signature; no six-step strings.
  Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingConversationServiceTest,OnboardingSaleConversationServiceTest,OnboardingSaleEditTransactionTest,OnboardingDraftLifecycleConversationTest,OnboardingPhotoConversationTest' -Dsurefire.failIfNoSpecifiedTests=false`
  and expect failure.

- [ ] **Step 2: Implement the conversation transitions and normalization** in
  `OnboardingConversationService`, removing all old type-more methods/branches. Use
  `OnboardingRules.typeFits(draft.propertyCategory, type, draft.listingType)` for every accepted type action and
  `draft.listingType` for every type prompt; keep `formatter`, `save` and tenant/agent lookups unchanged.

- [ ] **Step 3: Run the focused test and expect PASS.**

- [ ] **Step 4: Commit.**
  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationService.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationServiceTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingSaleConversationServiceTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingSaleEditTransactionTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingDraftLifecycleConversationTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingPhotoConversationTest.kt
  git commit -m "feat(server): ask and filter the onboarding property category"
  ```

---

### Task 5: Confirmation stores the chosen category for rental and sale

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingCreationTransaction.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingCreationTransactionTest.kt`
- Check (unchanged unless its fixture needs the new field): `OnboardingCreationServiceTest.kt` (it mocks the
  transaction and asserts no category).

**Interfaces:**
- Consumes: `OnboardingDraftEntity.propertyCategory`, `OnboardingRules.typeFits`.
- Produces: `OnboardingCreationTransaction.create` passes `draft.propertyCategory` (never
  `OnboardingRules.category(...)`, which is removed) to `OnboardedMandate` for both rental and sale; a missing
  category or a type that does not fit the saved category for the draft's transaction throws `IllegalStateException`
  before any customer/mandate/listing write or draft deletion.

- [ ] **Step 1: Write the failing/updated creation tests.** In `OnboardingCreationTransactionTest` set
  `propertyCategory` on `draft()` (`RESIDENTIAL` for the rental `APARTMENT` and the sale `HOUSE`); change the
  captured `OnboardedMandate.propertyCategory` assertions to the draft's value and add `AC4 - confirmation stores
  the chosen commercial category instead of deriving it from the type` (rental `COMMERCIAL` + `OFFICE` ->
  `OnboardedMandate.propertyCategory == COMMERCIAL`; sale `COMMERCIAL` + `BUILDING` -> `COMMERCIAL` with
  `BUILDING`), plus `AC4 - a draft missing a category or with a mismatched type for its transaction creates
  nothing and keeps the draft` (null category; rental `RESIDENTIAL` + `LAND` / `COMMERCIAL` + `APARTMENT`; sale
  `RESIDENTIAL` + `BUILDING` / `RESIDENTIAL` + `ROOM` throw and never call customer/mandate/listing,
  `recordForOnboarded`, `deleteByDraftId` or `deleteById`). Remove the old `OnboardingRules.category` assertion
  and update the sale `AC6` test's expected category where needed.
  Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingCreationTransactionTest' -Dsurefire.failIfNoSpecifiedTests=false`
  and expect failure.

- [ ] **Step 2: Implement the creation change** in `OnboardingCreationTransaction` using `draft.propertyCategory`
  and the `typeFits(draft.propertyCategory, draft.propertyType, draft.listingType)` check before opening the
  customer/mandate/listing writes (still inside the single `@Transactional` method).

- [ ] **Step 3: Run the focused test and expect PASS.**

- [ ] **Step 4: Commit.**
  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingCreationTransaction.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingCreationTransactionTest.kt
  git commit -m "feat(server): store the chosen property category on confirmation"
  ```

---

### Task 6: Webhook endpoint, adapter and remaining shared-journey tests, final verification and scope audit

**Files:**
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/AbstractTelegramOnboardingEndpointTest.kt`
- Modify: `.../endpoint/TelegramOnboardingEntryEndpointTest.kt`, `TelegramOnboardingConversationEndpointTest.kt`,
  `TelegramOnboardingConfirmEndpointTest.kt`, `TelegramOnboardingConfirmFailureEndpointTest.kt`,
  `TelegramOnboardingIsolationEndpointTest.kt`, `TelegramOnboardingDraftLifecycleEndpointTest.kt`,
  `TelegramOnboardingPhotosEndpointTest.kt`, `TelegramOnboardingPhotoConfirmEndpointTest.kt`,
  `TelegramOnboardingSaleEndpointTest.kt`, `TelegramOnboardingSaleConfirmEndpointTest.kt`.
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCallbackHandlerTest.kt`,
  `TelegramOnboardingMappingTest.kt`, `OnboardingTelegramCommandTest.kt`.
- Modify where the shared `typeLabel` labels are asserted:
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/PositionCaptureServiceTest.kt`,
  `.../endpoint/TelegramPositionCaptureEndpointTest.kt`, `TelegramPositionCaptureErrorEndpointTest.kt`,
  `TelegramPositionCaptureIsolationEndpointTest.kt`.
- Review (no change expected): `modules/ndopify-server/src/test/resources/db/test/onboarding/OnboardingFlowEndpoint.sql`
  (no `T_ONBOARDING_DRAFT` row; if an AC5 endpoint fixture is added, include `property_category` NULL) and
  `OnboardingDraftPhotoRepository.sql` (nullable column keeps its existing draft inserts valid).

**Interfaces:**
- Consumes: the new actions `category:RESIDENTIAL`, `category:COMMERCIAL`, `type:APARTMENT`, `type:OFFICE`, etc.,
  the eight-step copy from Tasks 1–5 and the unchanged `OnboardingCopy.entry(ttlHours)` /
  `OnboardingCopy.recap(draft, cityName, neighbourhoodName, formatter, photoCount = 0)` signatures.
- Produces end-to-end webhook coverage through `POST /telegram/webhook` with MySQL and the mocked `TelegramClient`.

- [ ] **Step 1: Update and extend the webhook/adapter/shared-journey tests (write failing expectations first).**
  Update every draft fixture and walk helper to set `propertyCategory` and insert the category tap after the
  transaction (`onb:transaction:RENTAL` → `onb:category:RESIDENTIAL` → `onb:type:APARTMENT`; sale
  `onb:transaction:SALE` → `onb:category:RESIDENTIAL` → `onb:type:HOUSE`, and commercial `BUILDING` with
  `onb:category:COMMERCIAL`). Then:
  - `AbstractTelegramOnboardingEndpointTest`: `walkToPhotos`/`walkToSalePhotos` insert their category tap before
    the type tap; keep `recapAfterSkip` and labels.
  - `TelegramOnboardingEntryEndpointTest`: `/ajouter` still sends intro + *Étape 1 sur 8 · Transaction* with
    `onb:transaction:RENTAL`/`onb:transaction:SALE`; invalid text, unlinked, unverified and group cases still
    create nothing; add the assessment that a transaction tap leads to the category prompt.
  - `TelegramOnboardingConversationEndpointTest`: rewrite the property-type test to cover `AC1`/`AC2` — entry
    transaction prompt, transaction tap to category prompt, invalid category text, residential and commercial
    rental lists and labels/actions, `type-back` clearing category/type, cross-category, stale `type-more` and
    typed answers re-asking without saving, a commercial `OFFICE` walk; add `AC3` for Modifier → Type de bien
    restarting at category and returning the updated recap; assert `propertyCategory` stored on the draft at each
    step and no creation before confirm.
  - `TelegramOnboardingConfirmEndpointTest`: update reset-draft expectations after *Ajouter un autre bien* to
    `OnboardingStep.TRANSACTION` and the transaction prompt (*Étape 1 sur 8 · Transaction*), the existing main
    behavior; add `AC4 - confirming a commercial Bureau rental stores COMMERCIAL and OFFICE on the mandate and
    draft listing` (walk with `onb:category:COMMERCIAL`, `onb:type:OFFICE`; assert mandate/listing
    `propertyCategory == COMMERCIAL`, `propertyType == OFFICE`, handoff label `Bureau`), and keep the existing
    residential assertions updated for offer labels.
  - `TelegramOnboardingConfirmFailureEndpointTest` and `TelegramOnboardingIsolationEndpointTest`: update every
    direct type tap/fixture to the category-first flow and shared walks; keep failure rollback, tenant isolation
    and log-redaction assertions; use a legacy draft fixture (`property_category` absent/NULL, old type) where
    useful to exercise `AC5` normalization through the webhook.
  - `TelegramOnboardingDraftLifecycleEndpointTest`: update wrap/walk helpers and draft fixtures with
    `propertyCategory`; assert `/ajouter` and *Recommencer* land on `TRANSACTION`; keep resume at the saved step
    (including a draft saved at `PROPERTY_CATEGORY` or `PROPERTY_TYPE`), draft summary step numbers
    (`OnboardingDraftSummary.stepNumber`), offer labels (`Villa, maison`, etc.) and cancel/expiry/tenant cases.
  - `TelegramOnboardingPhotosEndpointTest` and `TelegramOnboardingPhotoConfirmEndpointTest`: update walks/fixtures
    with category and transaction-change paths; keep photo counts, AC6 no-deferred-copy assertions and handoff
    labels (`Villa, maison`).
  - `TelegramOnboardingSaleEndpointTest`: update `AC1` to expect the category question after
    `onb:transaction:SALE` (*Étape 2 sur 8 · Catégorie*, buttons `Résidentiel`/`Commercial`, draft at
    `PROPERTY_CATEGORY`) then, after a category tap, the sale type question (*Étape 2 sur 8 · Type de bien*) with
    the category's sale lists; update every walk and recap assertion for the offer labels; add `AC2` coverage for
    the sale commercial `BUILDING`/`TERRAIN` list and a refused `ROOM`; keep edit/transaction-change cases with
    category.
  - `TelegramOnboardingSaleConfirmEndpointTest`: update the sale walk with `onb:category:RESIDENTIAL` and
    offer-label expectations; assert the sale mandate/listing `propertyCategory` (`RESIDENTIAL` for the canonical
    *Maison* sale) and add a commercial `Immeuble entier` sale assertion (`COMMERCIAL` + `BUILDING`) if not
    already covered in the unit tests.
  - `OnboardingTelegramCallbackHandlerTest`: replace every `OnboardingActions.TYPE_MORE` sample action with
    `OnboardingActions.category(PropertyCategory.RESIDENTIAL)` (or `TYPE_BACK`) and keep forged/stale callback
    assertions; `TelegramOnboardingMappingTest`: add `AC6 - category, type and type-back actions round trip through
    the onb prefix` (e.g. `onb:category:COMMERCIAL`, `onb:type:OFFICE`, `onb:type-back`) and keep the 64-byte
    guard; `OnboardingTelegramCommandTest`: keep the `OnboardingCopy.entry(48)` transaction-prompt expectations
    unchanged.
  - `PositionCaptureServiceTest` and the `TelegramPositionCapture*EndpointTest` classes: update expected identity
    labels where they come from the shared `OnboardingRules.typeLabel` (`Maison` → `Villa, maison`,
    `Immeuble` → `Immeuble entier`, `Local commercial` → `Boutique, local commercial`, `Entrepôt` → `Entrepôt,
    local industriel`); no behavior change.
  Run the focused endpoint + adapter + shared-journey suite first to see failures:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingRulesTest,OnboardingCopyTest,OnboardingDraftSummaryTest,OnboardingConversationServiceTest,OnboardingSaleConversationServiceTest,OnboardingSaleEditTransactionTest,OnboardingCreationTransactionTest,OnboardingPhotoConversationTest,OnboardingDraftLifecycleConversationTest,OnboardingDraftRepositoryTest,EnumConverterTest,TelegramOnboardingEntryEndpointTest,TelegramOnboardingConversationEndpointTest,TelegramOnboardingConfirmEndpointTest,TelegramOnboardingConfirmFailureEndpointTest,TelegramOnboardingIsolationEndpointTest,TelegramOnboardingDraftLifecycleEndpointTest,TelegramOnboardingPhotosEndpointTest,TelegramOnboardingPhotoConfirmEndpointTest,TelegramOnboardingSaleEndpointTest,TelegramOnboardingSaleConfirmEndpointTest,OnboardingTelegramCallbackHandlerTest,TelegramOnboardingMappingTest,OnboardingTelegramCommandTest,PositionCaptureServiceTest,TelegramPositionCaptureEndpointTest,TelegramPositionCaptureErrorEndpointTest,TelegramPositionCaptureIsolationEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`.

- [ ] **Step 2: Fix only test expectations/helpers and any production bug the suite exposes** (never loosen an
  assertion to make a test pass). Re-run the focused suite and expect PASS.

- [ ] **Step 3: Run the full server verification.**
  `mvn -pl modules/ndopify-server -am verify` (format first with
  `mvn -pl modules/ndopify-server antrun:run@ktlint-format` if ktlint complains); expect BUILD SUCCESS including the
  JaCoCo gate.

- [ ] **Step 4: Scope and copy audit.** `git status --short` and `git diff --stat origin/main` must show only
  `modules/ndopify-server` (onboarding domain, `V51_0` migration, tests); assert no `ndopify-dto`, web app, PRD
  `README.md`/index, prototype or `AGENTS.md` change; grep
  `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/{domain,dao,conversation,service,job}`
  for `platform.telegram` and expect no matches; grep the main and test sources for `Étape 1 sur 6`, `Autre type`,
  `type-more`, `TYPE_MORE`, `PROPERTY_TYPE_MORE`, `MAIN_TYPES`, `MORE_TYPES` and `OnboardingRules.category(`
  and expect no matches (removed behavior); confirm `OnboardingCopy.recap` has no category row and no new
  handoff/confirmation copy beyond the existing main copy, and `OnboardingCopy.entry`/`recap` signatures are
  unchanged.

- [ ] **Step 5: Commit.**
  ```bash
  git add modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/telegram \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/PositionCaptureServiceTest.kt
  git commit -m "test(server): cover the category-first onboarding conversation end to end"
  ```

---

## QA

```yaml
- ac: AC1
  type: manual
  title: The bot opens onboarding with the transaction question and then asks the category before the type
  as: a linked, KYC-verified agent in a private chat with the TEST bot
  start: server: Telegram bot private chat, send /annuler then /ajouter
  steps:
    - Send /annuler.
    - Send /ajouter.
    - Tap "Location".
    - Send "Appartement" as a text answer.
    - Tap "Résidentiel".
  expect:
    - After /ajouter, the bot replies with the introduction and then "Étape 1 sur 8 · Transaction" and "Location ou vente ?" with the buttons "Location" and "Vente".
    - After tapping "Location", the bot asks "Étape 2 sur 8 · Catégorie" and "Le bien est-il pour y habiter ou pour une activité ?" with the buttons "Résidentiel" and "Commercial".
    - After sending "Appartement", the bot replies "Choisissez la catégorie du bien." and shows the category question and the same two buttons again.
    - After tapping "Résidentiel", the bot asks "Étape 2 sur 8 · Type de bien" and "Quel type de bien ?".
  note: Real Telegram delivery and inline keyboard are what TEST adds; storage and the absence of creation before confirmation are proved by AC1 unit and webhook tests. Sending /annuler first discards any active draft so the script is re-runnable.
- ac: AC2
  type: manual
  title: Type choices follow the chosen category for a rental and a sale with Proposer un bien labels and Retour
  as: a linked, KYC-verified agent in a private chat with the TEST bot
  start: server: Telegram bot private chat, send /annuler then /ajouter
  steps:
    - Send /annuler.
    - Send /ajouter.
    - Tap "Location".
    - Tap "Résidentiel".
    - Tap "Retour".
    - Tap "Commercial".
    - Send /annuler.
    - Send /ajouter.
    - Tap "Vente".
    - Tap "Résidentiel".
    - Tap "Retour".
    - Tap "Commercial".
  expect:
    - After "Location" then "Résidentiel", the bot asks "Étape 2 sur 8 · Type de bien" and "Quel type de bien ?" with the buttons "Appartement", "Villa, maison", "Chambre", "Studio", "Duplex", "Retour" in that order, and no "Terrain" or "Immeuble entier".
    - After "Retour", the bot shows "Étape 2 sur 8 · Catégorie" with "Résidentiel" and "Commercial" again.
    - After "Commercial" for the rental, the bot offers "Bureau", "Boutique, local commercial", "Entrepôt, local industriel", "Retour" in that order, with no residential type and no "Terrain".
    - After "Vente" then "Résidentiel", the bot offers "Appartement", "Villa, maison", "Studio", "Duplex", "Terrain", "Retour" in that order, with no "Chambre", no commercial type and no "Immeuble entier".
    - After "Retour" then "Commercial" for the sale, the bot offers "Bureau", "Boutique, local commercial", "Entrepôt, local industriel", "Terrain", "Immeuble entier", "Retour" in that order, with no residential type.
  note: Compare the question bubble with the PRD-004 prototype's existing question card; the category question is a sub-question of step 2 per the approved story. Rejection of cross-category, stale and typed answers is proved by AC2 tests.
- ac: AC3
  type: covered
  title: Editing Type de bien restarts at the category question and updates the recap
  note: The edit state machine (rental and sale), cleared answers and updated recap/attestation are module logic proved by AC3 unit and webhook integration tests; no deployed configuration changes them.
- ac: AC4
  type: covered
  title: Confirmation records the chosen category on the mandate and draft listing
  note: Transactional creation, stored category/type for rental and sale and refusal of a missing or mismatched category are proved by AC4 unit and webhook integration tests against MySQL; TEST configuration adds nothing.
- ac: AC5
  type: covered
  title: Existing drafts are migrated and invalid rental and sale types return to the category question
  note: The V51_0 forward migration/backfill by type and transaction and draft normalization are proved by AC5 repository, converter and service tests plus the populated-database migration check; no deployed runner changes them.
- ac: AC6
  type: covered
  title: Onboarding rules mirror Proposer un bien maps and the conversation stays channel-neutral
  note: The category/type maps, labels, actions and absence of Telegram types in the core are unit tested; no deployed environment changes them.
```
