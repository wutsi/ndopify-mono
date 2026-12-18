# Server onboard an existing sale property mandate from the chat (#750) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #750 · **Epic:** #748 (PRD-004) · **Blocked by:** #749

**Goal:** A linked, KYC-verified agent who chooses *Vente* at the first question of the Telegram onboarding conversation
answers the sale branch (shared property type, city and neighbourhood from tenant reference data, optional key facts,
sale price with the 1M FCFA floor and optional tenant currency, owner details), reviews and corrects the sale recap,
attests the client agreement and confirms; the server creates atomically (or reuses) the customer, an active LISTING
`SALE` mandate assigned to the agent with `pricePeriodicityType = NONE` and no rental terms, and its prefilled DRAFT
listing, then hands off to the mandate page. The Location (rental) path delivered by `#749` keeps working unchanged.

**Architecture:** `modules/ndopify-server` only, extending the channel-neutral `onboarding` domain delivered by `#749`
plus one expand-only migration on `T_ONBOARDING_DRAFT`. The transaction (`ListingType`: `RENTAL` = *Location*,
`SALE` = *Vente*) and a transaction-change flag are stored on the draft; the shared property/place/key-facts/owner
steps are reused by both branches; the sale branch asks the sale price instead of the rental terms; the existing
atomic creation service reads the draft's transaction and clears rental fields for a sale before calling the existing
`MandateService.createOnboarded` and `ListingService.createForOnboarded`. No DTO, REST endpoint, web app, PRD
`README.md` or CLI change; the approved prototype delta is the visual and copy baseline.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, JPA/Hibernate multi-tenancy, MySQL/Flyway, JUnit 5 + `kotlin.test`,
`mockito-kotlin`, `MockitoBean`/`MockitoSpyBean`, Maven with ktlint and JaCoCo.

**Spec:** [story #750](https://github.com/wutsi/ndopify-mono/issues/750) — its enriched body (acceptance criteria
AC1–AC9, assumptions and scope) is the design artifact. `UI: yes` comes from
[PRD-004](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/004-telegram-property-onboarding/README.md)
(status `ready`, Prototype column set). The approved prototype and its approved delta are
[`docs/prd/004-telegram-property-onboarding/prototype/onboarding.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/004-telegram-property-onboarding/prototype/onboarding.html),
its design note
[`docs/prd/004-telegram-property-onboarding/prototype/README.md`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/004-telegram-property-onboarding/prototype/README.md),
[`index.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/004-telegram-property-onboarding/prototype/index.html)
and the PRD §9 row `Prototype delta, #750`. The story's AC table records every criterion's state mapping; the
delta adds `sale-price-invalid`, `sale-price-foreign-currency`, `sale-price-below-minimum`, `recap-modify-sale`,
`recap-edit-sale-price`, `recap-edited-sale`, `recap-change-transaction`, `recap-to-location`,
`recap-to-location-recap`, `recap-to-sale`, `recap-to-sale-recap`. Follow the prototype's French strings verbatim;
slice-deferred elements (Photos row/step, *Annuler* buttons, 48 h/`/annuler` line, `/position` reminder) stay out of
this slice's copy as `#749` did. The previous slice's plan is the baseline for all created interfaces:
[`749-server-onboard-an-existing-rental-property-mandate-from-the.md`](749-server-onboard-an-existing-rental-property-mandate-from-the.md).

## Global Constraints

- **Scope and module rules (BIND-1, SOC-1, SOC-3, SOC-4, KISS-1, YAGNI-1, YAGNI-2, DOC-2, DOC-3):** `modules/ndopify-server`
  only (the `onboarding` domain, `docs/prototype/server/telegram-onboarding/` for the standing prototype mirror, and
  tests); no `ndopify-dto`, REST endpoint, web app, e-mail template, PRD `README.md`, PRD index, `AGENTS.md`,
  `pom.xml` or CLI change; never narrate the feature in `AGENTS.md`. Follow
  [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and
  [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md):
  UI copy is French, code/comments/KDoc/tests are English; `kotlin.test` assertions and `mockito-kotlin` mocks;
  tests mirror the main package. The transaction flow crosses no REST contract boundary, so no new `ErrorCode` or
  `WutsiException` is invented.
- **Approved prototype is the baseline (DS-5, WEB-5, DRY-1, KISS-5):** the first implementation task mirrors the
  approved PRD-004 prototype in the server's standing prototype (`docs/prototype/server/telegram-onboarding/`, never
  served, `mail/` untouched) and ports the sale strings into the existing central `OnboardingCopy`; no screen is
  designed again. All user-visible amounts and dates go through `TenantFormatter` (`compactMoney`, `date`,
  `phone`); no hard-coded currency symbol, example number or date pattern in the copy logic. No new dependency.
- **Channel-neutral core and thin adapter (SOC-1, SOC-3, KISS-1, DRY-1):** package
  `com.wutsi.ndopify.onboarding.server` (domain, dao, conversation, service, job) must not import
  `com.wutsi.ndopify.platform.telegram.*`; only `onboarding.server.telegram` does. The core accepts text or semantic
  action strings and returns `ChatReply` of `ChatMessage`/`ChatButton`; the adapter keeps owning the `onb:` callback
  prefix and Telegram mapping. New transaction/edit actions are plain strings in `OnboardingActions`.
- **Slice scope and copy truth (YAGNI-1, DS-4, PRIV-22):** Location is rental, Vente is sale. A sale asks the sale
  price after the shared key-facts step and skips deposit, advance, lease term and availability; it collects no
  financing or ownership documents. Copy must never promise deferred elements: no *Photos*, no `/annuler`, no `48 h`
  line, no `/position` reminder, no *Annuler* button in this slice. Step progress counts this slice's seven steps
  (`Étape 1 sur 7 · Transaction`, `Étape 2 sur 7 · Type de bien`, `Étape 3 sur 7 · Ville/Quartier`, `Étape 4 sur 7 ·
  Informations clés (optionnel)`, `Étape 5 sur 7 · Loyer / Prix de vente`, `Étape 6 sur 7 · Propriétaire`, recap
  meta `Récapitulatif`); `#751` adds photos and restores the prototype's eight-step labels (`sur 8`).
- **Transaction data integrity (DATA-1, DATA-3, API-3, TDD-1, TDD-2, TDD-8):** one new forward migration
  `V45_1__property-onboarding-sale.sql` adds only columns with safe defaults to `T_ONBOARDING_DRAFT` (no existing
  migration edited, old `#749` rows read as `RENTAL` and `changing_transaction = false`). A sale is stored with
  `listingType = SALE`, `pricePeriodicityType = NONE`, `securityDeposit = advanceRent = leaseTerm = availableFrom =
  null`, and no financing/documents; a rental keeps `RENTAL`/`MONTHLY` and its rental terms. Changing transaction at
  the recap clears branch-specific fields that no longer apply. Every acceptance criterion has a test named
  `AC<n> - …` at its level (unit for copy/rules/parsers/state machine; webhook + MySQL integration for the
  observable conversation, creation and handoff).
- **Tenant context, isolation and privacy (TEN-1, TEN-2, TEN-4, TEN-5, TEN-6, AUTH-2, TRUST-4, SEC-1, SEC-4, PRIV-1,
  PRIV-2, PRIV-3, PRIV-13, PRIV-19):** every webhook action still resolves the linked chat to tenant/agent, sets
  `TenantContext`, reopens the session, and clears the context in `finally`; a sale draft belongs to one linked
  tenant and agent; stale/forged transaction or sale actions, or another chat's actions, change nothing. Inputs are
  validated at the conversation boundary (sale price rules, reference data), outputs are French text; owner names,
  e-mail, WhatsApp, answers, message text and chat ids never enter logs or error messages. Drafts stay temporary,
  deleted on success and purged after the TTL; fixtures use synthetic `.test` people.
- **Operations (OPS-4, OPS-14, OPS-18):** reuse the existing `TelegramClient`/timeouts; no new network call, job or
  configuration key. A failed answer save still returns the `unavailable` reply, a failed confirmation the
  `confirm-failed` reply, containing exceptions and logging ids/outcomes only; the cleanup job and its per-tenant
  pattern stay unchanged.
- **Formatting and verification (DOC-2, SOC-1, DRY-1, TDD-2, TDD-8):** one `OnboardingCopy`, one set of rules/parsers;
  sale floor `1_000_000L` lives once in `OnboardingRules.MIN_SALE_PRICE` (matching Partner Central's
  `OfferPropertyRules.MIN_SALE_PRICE`; the server cannot depend on the web app). Focused
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`;
  final `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo; endpoint tests need local MySQL
  root/no password and GreenMail on 3025, lock `db`). Format with
  `mvn -pl modules/ndopify-server antrun:run@ktlint-format`.

## Review Focus

1. **A sale is created with rental fields or `MONTHLY` periodicity (or a rental after a transaction change)**: the
   creation service must clear/reject rental terms for `SALE`, set `pricePeriodicityType = NONE`, and store `SALE` on
   both mandate and DRAFT listing; `MandateService.createOnboarded`/`ListingService.createForOnboarded` tests and the
   sale webhook confirm test must pin both directions.
2. **Sale floor and price format drift from PRD-004 decisions 18–19**: 1 000 000 FCFA accepted, 999 999 refused with
   *Indiquez un prix d'au moins 1M FCFA.*; optional tenant currency (*FCFA*/*XAF*), foreign currency refused with
   *Indiquez le montant en FCFA, ou sans devise.*, compact K/M/G and spaces accepted, compact display *45M FCFA* (no
   */ mois*), unreadable amount with *Indiquez un prix de vente en chiffres, par exemple 45M FCFA.*
3. **Transaction change leaves stale answers or skips a branch question**: switching *Vente* → *Location* must keep
   shared answers, clear the sale price, ask rent/deposit/advance/lease/availability and return the Location recap;
   switching *Location* → *Vente* must clear rental terms and ask the sale price then return the sale recap; no
   creation before *Confirmer*; the edit picker shows sale entries only for a sale (no rental terms, no Photos).
4. **A deferred element or wrong transaction label leaks into the copy**: *Photos*, *Annuler*, `48 h`, `/annuler` and
   `/position` must be absent; sale recap has *Prix de vente* and no rental lines; handoff says *· Vente* and omits
   the position reminder; the Location path still says *· Location* and stores rental terms.
5. **Existing `#749` Location flow regresses after inserting the transaction step**: every webhook helper now taps
   *Location* first; progress labels are `sur 7`; the edit picker adds *Transaction* (and *Prix de vente* only on a
   sale); `#749` unit and endpoint tests are updated, not weakened; the existing Location creation/handoff still
   produces `RENTAL`/`MONTHLY`/rental terms.
6. **Tenant/agent leakage or forged action on the new steps**: transaction and sale actions from another chat/tenant
   or at the wrong step change nothing; captured logs contain no owner/answer data; a `#749` draft with null/default
   `listing_type` behaves as `RENTAL`; confirmation failure rolls back all writes and keeps the sale draft for retry.

---

## File Structure

**Production (under `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/`):**

- `onboarding/server/domain/OnboardingStep.kt` — adds `TRANSACTION` and `SALE_PRICE`.
- `onboarding/server/domain/OnboardingDraftEntity.kt` — adds `listingType: ListingType = RENTAL` and
  `changingTransaction: Boolean = false`.
- `onboarding/server/conversation/OnboardingActions.kt` — adds `transaction(ListingType)` and the
  `OnboardingEdit.TRANSACTION` / `OnboardingEdit.SALE_PRICE` keys.
- `onboarding/server/conversation/OnboardingCopy.kt` — sale copy, sale recap/handoff, transaction picker labels and
  `sur 7` progress labels from the approved prototype.
- `onboarding/server/conversation/OnboardingRules.kt` — `MIN_SALE_PRICE = 1_000_000L`, `transactionLabel`.
- `onboarding/server/conversation/OnboardingPriceParser.kt` — shared amount/currency parsing and `parseSalePrice`.
- `onboarding/server/service/OnboardingConversationService.kt` — transaction step, sale forward flow, sale recap,
  sale edit picker, sale price edit, transaction change both ways and location rental-terms re-ask.
- `onboarding/server/service/OnboardingCreationService.kt` — passes the draft transaction and clears rental fields
  for `SALE`.
- `src/main/resources/db/migration/common/V45_1__property-onboarding-sale.sql` — adds `listing_type` and
  `changing_transaction` columns.
- `docs/prototype/server/telegram-onboarding/` — mirrored approved PRD-004 prototype (not served; `mail/` untouched).

**Tests (under `modules/ndopify-server/src/test/`):**

- `kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt`,
  `OnboardingPriceParserTest.kt`, `OnboardingRulesTest.kt` — extend for sale strings, sale price and floor.
- `kotlin/com/wutsi/ndopify/onboarding/server/dao/OnboardingDraftRepositoryTest.kt` and
  `kotlin/com/wutsi/ndopify/util/jpa/EnumConverterTest.kt` — new columns and step values.
- `kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationServiceTest.kt`,
  new `OnboardingSaleConversationServiceTest.kt`, new `OnboardingSaleEditTransactionTest.kt` — forward sale flow,
  recap, edits and transaction change; update existing `#749` conversation/edit tests for the transaction step and
  `sur 7`.
- `kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingCreationServiceTest.kt`,
  `mandate/server/service/MandateServiceTest.kt`, `listing/server/service/ListingServiceTest.kt` — sale creation fields.
- `kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingEntryEndpointTest.kt`,
  `TelegramOnboardingConversationEndpointTest.kt`, `TelegramOnboardingConfirmEndpointTest.kt`,
  `TelegramOnboardingConfirmFailureEndpointTest.kt`, `TelegramOnboardingIsolationEndpointTest.kt`,
  new `TelegramOnboardingSaleEndpointTest.kt` and `TelegramOnboardingSaleConfirmEndpointTest.kt` — update `#749`
  helpers for the transaction step and add end-to-end sale coverage; fixture `resources/db/test/onboarding/
  OnboardingFlowEndpoint.sql` updated only if a sale seed is needed (existing tenants/locations/agents/customer reused).

---

### Task 1: Port the approved sale prototype into copy and mirror the standing prototype

**Files:**
- Create (copy): `docs/prototype/server/telegram-onboarding/` — copy of
  `docs/prd/004-telegram-property-onboarding/prototype/` (index, onboarding, position, assets, README); never serve,
  never edit or delete `docs/prototype/server/mail/`.
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt`
- Modify test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt`

**Interfaces:**
- Consumes: the existing `OnboardingCopy` style from `#749`, `TenantFormatter.compactMoney`, `TenantEntity`.
- Produces (exact French strings and helpers to use in Tasks 3–5):
  - Transaction: `TRANSACTION_PROMPT = "Location ou vente ?"`, `TRANSACTION_META = "Étape 1 sur 7 · Transaction"`,
    `fun transactionLabel(listingType: ListingType): String` (`RENTAL` → `"Location"`, `SALE` → `"Vente"`).
  - Progress updates on all existing prompts to `sur 7` with the indices shifted by one:
    `Étape 2 sur 7 · Type de bien`, `Étape 3 sur 7 · Ville`, `Étape 3 sur 7 · Quartier`,
    `Étape 4 sur 7 · Informations clés (optionnel)`, `Étape 5 sur 7 · Loyer`, `Étape 5 sur 7 · Dépôt de garantie`,
    `Étape 5 sur 7 · Avance`, `Étape 5 sur 7 · Durée du bail`, `Étape 5 sur 7 · Disponible à partir du`,
    `Étape 6 sur 7 · Propriétaire`; recap meta remains `Récapitulatif`. Keep the existing copy wording otherwise.
  - Sale price: `SALE_PRICE_META = "Étape 5 sur 7 · Prix de vente"`;
    `fun salePricePrompt(formatter: TenantFormatter, current: Long? = null): String` returns
    `"Quel est le prix de vente ? Ex. : ${formatter.compactMoney(45_000_000L)}"` when `current == null` and
    `"Nouveau prix de vente ? Actuel : ${formatter.compactMoney(current)}"` otherwise;
    `SALE_PRICE_UPDATED = "Prix de vente mis à jour."`;
    `fun salePriceInvalid(formatter: TenantFormatter): String` returns
    `"Indiquez un prix de vente en chiffres, par exemple ${formatter.compactMoney(45_000_000L)}."`;
    `fun salePriceBelowMinimum(formatter: TenantFormatter): String` returns
    `"Indiquez un prix d'au moins ${formatter.compactMoney(1_000_000L)}."`;
    reuse the existing rent foreign-currency message builder (`"Indiquez le montant en FCFA, ou sans devise."` for the
    sample tenant) rather than a second copy.
  - Sale recap (`recap` generalized on `draft.listingType`): meta `Récapitulatif`; fields
    `Transaction : Vente`, `Type de bien : {label}`, `Ville : {city}`, `Quartier : {neighbourhood}`, key facts
    (`Pièces`/`Salles de bain`/`Surface` when given, else `Informations clés : Non renseignées`),
    `Prix de vente : {compactMoney(price)}` with **no** `Loyer`, `Dépôt de garantie`, `Avance`, `Durée du bail`,
    `Disponible à partir du`, `Photos` or `Annuler`; owner block and attestation/buttons as `#749`; rental recap gains
    `Transaction : Location` as its first field.
  - Sale edit picker: `Que voulez-vous modifier ?` with labels `Transaction`, `Type de bien`, `Ville`, `Quartier`,
    `Informations clés`, `Prix de vente`, `Propriétaire`, `Retour au récapitulatif` (no rental entries, no `Photos`);
    rental picker gains `Transaction` alongside its existing entries.
  - Handoff generalized on transaction: `{typeLabel}, {neighbourhood} · Vente` (or `· Location`), the active/owner/
    draft line from `#749`, no position reminder; confirmation failure unchanged.

- [ ] **Step 1: Mirror the approved prototype in the server's standing prototype.** Copy the contents of
  `docs/prd/004-telegram-property-onboarding/prototype/` to `docs/prototype/server/telegram-onboarding/` (keep
  `docs/prototype/server/mail/` untouched; do not change any state or token). Commit this mirror with Task 1.
- [ ] **Step 2: Write the failing copy tests.** Extend `OnboardingCopyTest` for `AC1`, `AC3`, `AC4`, `AC5`, `AC7`:
  assert `TRANSACTION_PROMPT`, `TRANSACTION_META`, both transaction labels and the `sur 7` labels (type 2/7, place
  3/7, facts 4/7, rent/sale price 5/7, owner 6/7); assert sale price prompt/edit prompt/`SALE_PRICE_UPDATED`,
  `salePriceInvalid`, `salePriceBelowMinimum` with the sample formatter (values and currency from the formatter,
  never a hard-coded `FCFA`); assert the sale recap lines and the absence of rental lines; assert the sale picker
  labels include `Prix de vente`, exclude `Loyer`/`Dépôt de garantie`/`Avance`/`Durée du bail`/`Disponible à partir du`;
  assert the handoff line contains `· Vente` for a sale and `· Location` for a rental; assert the slice's copy still
  contains none of `48 h`, `/annuler`, `/position`, `Photos`, `Annuler` (remove the old `#749` assertion that `Vente`
  is absent).
- [ ] **Step 3: Run the copy test and see it fail** (`mvn -Pfast -pl modules/ndopify-server -am test -Dtest=
  'OnboardingCopyTest' -Dsurefire.failIfNoSpecifiedTests=false`); expected: missing sale helpers/strings.
- [ ] **Step 4: Implement the `OnboardingCopy` additions** using the existing helper style and the exact strings above.
- [ ] **Step 5: Run the copy test and expect PASS.** Then `git add` the mirrored prototype and copy/test files; commit
  `feat(server): port the approved sale onboarding copy and prototype`.

---

### Task 2: Store the transaction and transaction-change state on the draft

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V45_1__property-onboarding-sale.sql`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingDraftEntity.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingStep.kt`
- Modify tests: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/dao/OnboardingDraftRepositoryTest.kt`,
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/util/jpa/EnumConverterTest.kt`
- Modify fixture if needed: `modules/ndopify-server/src/test/resources/db/test/onboarding/OnboardingDraftRepository.sql`

**Interfaces:**
- Consumes: `T_ONBOARDING_DRAFT` and `OnboardingStepConverter` from `#749`; `ListingType` enum and its existing
  `ListingTypeConverter`.
- Produces:
  - Migration `V45_1__property-onboarding-sale.sql`:
    ```sql
    ALTER TABLE T_ONBOARDING_DRAFT
        ADD COLUMN listing_type VARCHAR(30) NOT NULL DEFAULT 'RENTAL',
        ADD COLUMN changing_transaction BOOLEAN NOT NULL DEFAULT false;
    ```
    (expand-only; no existing migration edited; old `#749` drafts read as `RENTAL`/`false`).
  - `OnboardingStep` gains `TRANSACTION` and `SALE_PRICE` (stored by name; `UNKNOWN` default stays).
  - `OnboardingDraftEntity` gains `val listingType: ListingType = ListingType.RENTAL` and
    `val changingTransaction: Boolean = false` (KDoc: the draft's transaction and whether a recap transaction change
    is being walked).

- [ ] **Step 1: Write the failing persistence tests.** In `OnboardingDraftRepositoryTest` add
  `AC1 - a draft stores its listing type and reads back by agent` (save a draft with `listingType = SALE`,
  `changingTransaction = true`, read it back; a freshly saved draft without an explicit type reads `RENTAL`,
  `changingTransaction = false`; tenant 2's draft is still never returned under tenant 1). In `EnumConverterTest`
  assert `OnboardingStep.TRANSACTION` and `SALE_PRICE` round-trip by name (optional but keeps the converter list
  honest). Run the tests and see them fail.
- [ ] **Step 2: Implement the migration, entity fields and enum values.** Do not change `clean.sql` (no new table).
- [ ] **Step 3: Run focused tests and expect PASS**
  (`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingDraftRepositoryTest,EnumConverterTest'
  -Dsurefire.failIfNoSpecifiedTests=false`), then `mvn -Pfast -pl modules/ndopify-server -am test-compile`.
- [ ] **Step 4: Commit.** `git add` migration, entity, enum, tests; commit
  `feat(server): store the onboarding transaction on the draft`.

---

### Task 3: Sale price parser, floor and action tokens

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingRules.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingPriceParser.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingActions.kt`
- Modify tests: `OnboardingPriceParserTest.kt`, `OnboardingRulesTest.kt`

**Interfaces:**
- Consumes: `AnswerResult`/`AnswerResult.Valid`/`AnswerResult.Invalid` from `OnboardingRules`, `TenantEntity`,
  `TenantFormatter`, `OnboardingCopy` sale messages.
- Produces:
  - `OnboardingRules.MIN_SALE_PRICE = 1_000_000L` (KDoc: the Partner Central sale-form floor, kept in sync with
    `OfferPropertyRules.MIN_SALE_PRICE`; the server cannot depend on the web app) and
    `fun transactionLabel(listingType: ListingType): String` (or reuse `OnboardingCopy.transactionLabel` if the
    existing style puts labels in `OnboardingRules` — one home only).
  - `OnboardingPriceParser.parseSalePrice(text: String, tenant: TenantEntity, formatter: TenantFormatter):
    AnswerResult<Long>`: shares the existing number/currency tokenising with `parseRent`; accepts plain digits with
    optional separators/spaces and compact K/M/G with comma/dot decimals, with or without the tenant's currency symbol
    or ISO code (case-insensitive); **does not** accept a trailing `/ mois` / `par mois` on a sale price (refused as
    unreadable); another currency returns the existing foreign-currency message; an empty/negative/zero/unreadable
    amount returns `OnboardingCopy.salePriceInvalid(formatter)`; a positive amount below `MIN_SALE_PRICE` returns
    `OnboardingCopy.salePriceBelowMinimum(formatter)`; `1_000_000L` is valid. `parseRent` behaviour and messages are
    unchanged.
  - `OnboardingActions.transaction(listingType: ListingType): String = "transaction:${listingType.name}"`;
    `OnboardingEdit` adds `TRANSACTION("transaction")` and `SALE_PRICE("sale-price")` (existing keys unchanged).
- [ ] **Step 1: Write the failing tests.**
  - `OnboardingPriceParserTest`: `AC3 - sale price accepts plain, spaced, compact and tenant-currency amounts`
    (`45 000 000`, `45000000`, `45M`, `45 000 000 FCFA`, `45M FCFA`, `45 000 000 XAF`, `1,5M` → 1 500 000, `1M` →
    1 000 000); `AC3 - sale price refuses foreign currency, unreadable amounts and amounts below 1M FCFA` (exact
    messages for `45 000 000 EUR`, `45 millions`, `45 000 000 / mois`, `999 999`, `0`, `-1`, empty; `999 999` gets
    the floor message; `1_000_000` accepted); `AC3 - sale price compact display uses the tenant formatter` (recap
    price `45M FCFA` through `formatter.compactMoney`). Keep every existing rent test passing.
  - `OnboardingRulesTest`: `AC3 - the sale floor is 1M FCFA` (`MIN_SALE_PRICE == 1_000_000L`) and
    `AC1 - transaction labels are Location and Vente`; `OnboardingActionsTest` (or assertions in the conversation
    test) for the new action tokens if none exists yet.
- [ ] **Step 2: Run the tests and see them fail.**
- [ ] **Step 3: Implement the shared parser helper, `parseSalePrice`, the rule constant and the action tokens.** Follow
  the existing `OnboardingPriceParser` style; use `OnboardingCopy` for every message.
- [ ] **Step 4: Run the tests and expect PASS**
  (`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingPriceParserTest,OnboardingRulesTest'
  -Dsurefire.failIfNoSpecifiedTests=false`).
- [ ] **Step 5: Commit.** `git add` the three production files and tests; commit
  `feat(server): add the sale price parser and onboarding transaction actions`.

---

### Task 4: Channel-neutral conversation — transaction choice and sale forward flow

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationService.kt`
- Modify tests: `OnboardingConversationServiceTest.kt` (existing `#749` start/forward-flow tests),
  create `OnboardingSaleConversationServiceTest.kt`

**Interfaces:**
- Consumes: `OnboardingConversationService` from `#749` (`start`, `onText`, `onAction`, draft store, tenant/location
  services, `OnboardingCopy`, `OnboardingActions`, `OnboardingPriceParser`, `OnboardingRules`, `OnboardingAvailability`);
  new actions/copy/rules from Tasks 1–3.
- Produces:
  - `start(agentId)` keeps the verified gate and draft reset, saves `step = TRANSACTION`, `listingType = RENTAL`
    default, `changingTransaction = false`, returns the intro message (unchanged, without 48 h/`/annuler`) followed by
    the transaction question `TRANSACTION_PROMPT` with meta `Étape 1 sur 7 · Transaction` and buttons *Location*
    (`transaction:RENTAL`) and *Vente* (`transaction:SALE`). Unverified/refused behaviour unchanged.
  - `onAction` at `TRANSACTION` accepts only `transaction:RENTAL`/`transaction:SALE`; sets `draft.listingType` to the
    chosen `ListingType`, saves, sets `step = PROPERTY_TYPE` and returns the property-type prompt (*Étape 2 sur 7 ·
    Type de bien*); any other/stale action re-sends the transaction prompt without changing the draft.
  - Shared steps (`PROPERTY_TYPE`, city/neighbourhood, `FACTS`) keep `#749` behaviour for both transactions. After
    `FACTS` (or *Passer*), if `draft.listingType == SALE` the next step is `SALE_PRICE` (question
    `salePricePrompt(formatter)` with meta `Étape 5 sur 7 · Prix de vente`); if `RENTAL` it continues to `RENT`
    unchanged. `SALE_PRICE` text validation uses `OnboardingPriceParser.parseSalePrice`; an invalid/foreign/below-floor
    answer re-sends the sale price prompt with the parser message and stores nothing; a valid answer stores
    `draft.price`, sets `step = OWNER_FIRST_NAME` and returns the owner first-name prompt (*Étape 6 sur 7 ·
    Propriétaire*). Owner and recap continue through the shared `#749` steps; a sale skips `DEPOSIT`, `ADVANCE`,
    `LEASE_TERM`, `AVAILABILITY`.
  - `recap` for a sale emits the sale recap from Task 1 with Confirmer/Modifier and attestation, nothing created;
    `Modifier` opens the sale edit picker (Task 5). Handoff for a sale uses `· Vente` and the same mandate link/add-
    another behaviour; `confirmFailed`/`unavailable` stay as `#749`.
- [ ] **Step 1: Write the failing tests.** Update the existing `#749` tests in `OnboardingConversationServiceTest`
  for the new first step (after `start`, tap `transaction:RENTAL` before the previous type answer; all progress
  assertions are `sur 7`; rental recap includes `Transaction : Location`; existing creation/handoff tests keep
  `Location` and `MONTHLY`). Add `OnboardingSaleConversationServiceTest` using the same in-memory draft mock, sample
  tenant 1 (`XAF`/`FCFA`, `dd MMM yyyy`, `fr-CM`, `Africa/Douala`, `partnerCentralUrl`) and seeded locations:
  - `AC1 - start asks Location ou vente and keeps a transaction draft` (exact intro, transaction question, *Location*
    / *Vente* buttons, draft `step = TRANSACTION`, no mandate/customer/listing); `AC1 - tapping Location keeps the
    rental path and tapping Vente enters the sale path`; `AC1 - a stale or unknown transaction action re-asks without
    changing the draft`.
  - `AC2 - the sale branch reuses type, city, neighbourhood and key facts rules` (valid type/city/neighbourhood,
    *Autre type*, covered neighbourhoods/*Autre quartier*, typed search, invalid re-asks; facts *Passer* and parsed
    values stored on the sale draft; a sale advancing from facts asks the sale price, never the rent).
  - `AC3 - sale price accepts plain, spaced, compact and tenant-currency forms and advances to the owner` (draft
    price stored in tenant currency, next prompt is owner *Étape 6 sur 7*; invalid, foreign and below-floor replies
    re-ask with the exact `OnboardingCopy` messages and store nothing; `45 000 000`, `45M`, `45 000 000 FCFA`).
  - `AC4 - the sale recap lists sale answers and the attestation without rental lines and creates nothing` (exact
    *Transaction : Vente*, *Prix de vente : 45M FCFA*, *Informations clés : Non renseignées*, no *Loyer*/*Dépôt de
    garantie*/*Avance*/*Durée du bail*/*Disponible à partir du*/Photos/Annuler, attestation and Confirmer/Modifier).
  - `AC7 - sale handoff names Vente and keeps the mandate link and add-another button` (generalized capture of the
    handoff; also assert rental handoff still says *Location*).
- [ ] **Step 2: Run the focused test class and see it fail.**
- [ ] **Step 3: Implement the transaction step and sale forward flow in `OnboardingConversationService`** using
  private prompt/transition helpers; keep all persistence in draft rows and save after each accepted answer; no
  Telegram import in the core.
- [ ] **Step 4: Run the tests and expect PASS**
  (`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingConversationServiceTest,
  OnboardingSaleConversationServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`).
- [ ] **Step 5: Commit.** `git add` the service and tests; commit
  `feat(server): add the transaction choice and sale onboarding conversation`.

---

### Task 5: Sale recap correction, sale price edit and transaction change

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationService.kt`
- Modify tests: `OnboardingConversationEditConfirmTest.kt` (or the existing `#749` edit cases in
  `OnboardingConversationServiceTest.kt`), create `OnboardingSaleEditTransactionTest.kt`

**Interfaces:**
- Consumes: `OnboardingConversationService` from Task 4, `OnboardingActions.OnboardingEdit` new keys
  `TRANSACTION`/`SALE_PRICE`, `OnboardingCopy` sale edit/question/recap helpers, draft `changingTransaction`.
- Produces:
  - `Modifier` on a sale recap → `EDIT_PICKER` with the sale picker buttons from Task 1 (actions
    `edit:transaction`, `edit:type`, `edit:city`, `edit:neighbourhood`, `edit:facts`, `edit:sale-price`,
    `edit:owner`, plus `recap`); `Modifier` on a rental recap keeps its `#749` entries plus `edit:transaction`; no
    creation.
  - `edit:sale-price` on a sale: sets `editing = true`, `step = SALE_PRICE`, sends `salePricePrompt(formatter,
    draft.price)` with meta `Étape 5 sur 7 · Prix de vente`; the next valid text updates the price, clears `editing`,
    sets `step = RECAP`, replies `SALE_PRICE_UPDATED` followed by the updated sale recap + attestation; invalid text
    re-asks with the sale-price validation message and stores nothing.
  - `edit:transaction` at the picker: sets `editing = false`, `changingTransaction = true`, `step = TRANSACTION`,
    sends the transaction question (*Étape 1 sur 7 · Transaction*, *Location ou vente ?* with *Location*/*Vente*).
    Choosing *Vente*: sets `listingType = SALE`, clears `price`, `securityDeposit`, `advanceRent`, `leaseTerm`,
    `availableFrom`, sets `step = SALE_PRICE`, sends the normal sale price prompt; a valid price clears
    `changingTransaction`, sets `step = RECAP` and returns the updated sale recap + attestation (no extra update
    line). Choosing *Location*: sets `listingType = RENTAL`, clears `price`, `securityDeposit`, `advanceRent`,
    `leaseTerm`, `availableFrom`, sets `step = RENT`, sends the normal rent prompt; the rental-terms chain
    (`DEPOSIT` → `ADVANCE` → `LEASE_TERM` → `AVAILABILITY`/`AVAILABILITY_DATE`) continues with normal prompts, and
    completing availability clears `changingTransaction`, sets `step = RECAP` and returns the updated Location recap
    + attestation (no extra update line). Shared answers (type, city, neighbourhood, key facts, owner) are kept in
    both directions; each branch-specific answer is saved as usual; no creation before *Confirmer*.
  - Existing single-field edits from `#749` (type, city→neighbourhood, neighbourhood, facts including *Passer*,
    rent, deposit, advance, lease term, availability, owner walk) keep their behaviour and confirmation messages;
    `edit:type/city/neighbourhood/facts/owner` work for a sale as for a rental (shared answers); stale/unknown edit
    actions re-send the current prompt or the picker without changing the draft.
- [ ] **Step 1: Write the failing tests.**
  - `OnboardingSaleEditTransactionTest`:
    `AC5 - Modifier on a sale offers sale answers, Prix de vente, Transaction and Retour without creating`;
    `AC5 - editing the sale price shows the current compact price, validates, confirms Prix de vente mis à jour and
    returns the updated sale recap` (assert new compact price, `editing` reset, no creation call);
    `AC5 - editing shared sale answers (type/city/neighbourhood/facts/owner) keeps the sale transaction and returns
    the updated sale recap` (at least city→neighbourhood and owner walk + facts skip);
    `AC5 - changing Transaction from Vente to Location clears the sale price and asks rent, deposit, advance, lease
    and availability before returning the Location recap` (assert `listingType = RENTAL`, rental terms saved,
    updated recap has *Transaction : Location* and compact rent).
    `AC5 - changing Transaction from Location to Vente clears rental terms and asks the sale price before returning
    the sale recap` (assert `listingType = SALE`, rental fields null, updated recap *Transaction : Vente*, *Prix de
    vente*, no rental lines).
    `AC5 - stale or wrong-step sale edit actions change nothing`.
  - Update the existing `#749` edit tests for the added `Transaction` picker button and `sur 7` labels; keep their
    Location assertions.
- [ ] **Step 2: Run the tests and see them fail.**
- [ ] **Step 3: Implement the sale edit picker, sale price edit and transaction-change branches.** Keep
  `changingTransaction` cleared on completion or restart; never call creation from an edit or transaction change.
- [ ] **Step 4: Run the tests and expect PASS**
  (`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingSaleEditTransactionTest,
  OnboardingConversationEditConfirmTest,OnboardingConversationServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`).
- [ ] **Step 5: Commit.** `git add` the service and tests; commit
  `feat(server): edit sale answers and change the onboarding transaction`.

---

### Task 6: Atomic sale creation and rollback path

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingCreationService.kt`
- Modify tests: `OnboardingCreationServiceTest.kt`, `MandateServiceTest.kt`, `ListingServiceTest.kt`

**Interfaces:**
- Consumes: `OnboardedMandate`, `MandateService.createOnboarded`, `ListingService.createForOnboarded`,
  `CustomerService.findOrCreate`, `OnboardingDraftRepository.findByIdForUpdate/delete`, `OnboardingCopy.ATTESTATION`
  from `#749`; draft `listingType` from Task 2.
- Produces:
  - `OnboardingCreationService.create(agent, tenant, draftId, channel)` reads `draft.listingType`: builds
    `OnboardedMandate` with `listingType = draft.listingType`, `price = draft.price!!`, `currencyCode =
    tenant.currencyCode`, and `securityDeposit`/`advanceRent`/`leaseTerm`/`availableFrom` only when
    `draft.listingType == RENTAL` (all `null` for `SALE`); still creates/reuses the customer, creates the mandate,
    creates the listing with `draft.bathrooms`, deletes the draft, in one
    `@Transactional(rollbackOn = [Exception::class])` with no events/notifications. `MandateService.createOnboarded`
    already stores `listingType`, `pricePeriodicityType = if (SALE) NONE else MONTHLY` and the nullable rental terms;
    `ListingService.createForOnboarded` already copies the mandate's listing type, periodicity, price and rental
    fields — add/keep the tests that pin these for `SALE` (no production change to those two services unless a test
    exposes a missing copy; if so fix the copy in `ListingService`).
- [ ] **Step 1: Write the failing tests.** Extend `OnboardingCreationServiceTest`:
  `AC6 - create saves a SALE mandate with NONE periodicity and no rental terms and its DRAFT sale listing` (capture
  the `OnboardedMandate` passed to `mandateService`: `listingType = SALE`, price, currency `XAF`, deposit/advance/
  lease/availableFrom null, attestation text/channel `"TELEGRAM"`; verify `listingService.createForOnboarded(mandate,
  draft.bathrooms)` and draft deletion, `findByIdForUpdate` lock, customer find-or-create, no event interactions) and
  `AC6 - a sale listing failure propagates and keeps the draft` (exception escapes; draft not deleted; end-to-end
  rollback pinned in Task 7). Keep the existing rental creation test (assert `RENTAL`, `MONTHLY`, rental terms).
  In `MandateServiceTest` add `AC6 - createOnboarded stores a SALE LISTING mandate with NONE periodicity and null
  rental terms`; in `ListingServiceTest` add `AC6 - createForOnboarded copies a SALE mandate with NONE periodicity
  and null rental terms to the DRAFT listing`.
- [ ] **Step 2: Run the tests and see them fail** (`mvn -Pfast ... -Dtest='OnboardingCreationServiceTest,
  MandateServiceTest,ListingServiceTest'`).
- [ ] **Step 3: Implement the `listingType`-driven `OnboardedMandate` mapping** in `OnboardingCreationService`.
  Update the KDoc to state the sale/rental branch and atomicity.
- [ ] **Step 4: Run the tests and expect PASS.**
- [ ] **Step 5: Commit.** `git add` the creation service and tests; commit
  `feat(server): create sale mandates atomically from the onboarding draft`.

---

### Task 7: Webhook integration tests for the sale path, regression and final verification

**Files:**
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/`
  `TelegramOnboardingEntryEndpointTest.kt`, `TelegramOnboardingConversationEndpointTest.kt`,
  `TelegramOnboardingConfirmEndpointTest.kt`, `TelegramOnboardingConfirmFailureEndpointTest.kt`,
  `TelegramOnboardingIsolationEndpointTest.kt`
- Create: `.../endpoint/TelegramOnboardingSaleEndpointTest.kt`,
  `.../endpoint/TelegramOnboardingSaleConfirmEndpointTest.kt`
- Modify fixture only if needed: `modules/ndopify-server/src/test/resources/db/test/onboarding/OnboardingFlowEndpoint.sql`

**Interfaces:**
- Consumes: the `#749` webhook test base/helpers (`sendText`, `tap`, `TelegramClient` captor, MySQL assertions,
  GreenMail `smtp`, `Clock` fixed at `2026-12-18T10:00:00Z`), fixture tenants 1/2, agent 20 verified, locations
  Yaoundé/Douala, existing customer `owner.existing@exemple.test`; production code from Tasks 1–6.
- Produces:
  - Updated `#749` endpoint helpers: after `/ajouter`, tap `transaction:RENTAL` before the previous type answer;
    update expected copy to the transaction question and `sur 7` labels; entry test asserts *Location*/*Vente*
    buttons; all Location assertions (create/handoff/isolation) keep passing.
  - New `TelegramOnboardingSaleEndpointTest`: `AC1 - /ajouter then Vente enters the sale property-type question`;
    `AC2 - sale type, city, neighbourhood and key facts advance from webhook answers`; `AC3 - sale price answers are
    validated, stored and refused when foreign/invalid/below 1M`; `AC4 - the sale recap is sent with attestation and
    creates nothing`; `AC5 - Modifier edits the sale price and transaction and returns updated recaps`; assert the
    draft row values after each step (`listing_type = SALE`, price, null rental fields) and that no
    `T_PARTY`/`T_CUSTOMER`/`T_MANDATE`/`T_LISTING` exists before confirm.
  - New `TelegramOnboardingSaleConfirmEndpointTest`: drive a sale to recap and tap `Confirmer`; assert `AC6` mandate
    `LISTING`/`SALE`/`APPROVED`, `agentId = 20`, `approvedAt` set, `contractId = null`, category/type/city/
    neighbourhood/rooms/area, price/currency `XAF`/`pricePeriodicityType = NONE`, `securityDeposit`/`advanceRent`/
    `leaseTerm`/`availableFrom` null, attestation text/timestamp/source `TELEGRAM`; listing `DRAFT`, `SALE`, price/
    currency/periodicity `NONE`, same fields including bathrooms and null rental terms; customer/party normalised,
    existing e-mail reused, draft deleted; no `T_ASSIGNMENT`, `T_CONTRACT`, e-mails or notification side effects;
    `AC7` handoff copy with *Maison, Bonapriso · Vente*, *Voir le mandat* URL `https://npc.example/mandates/{id}` and
    *Ajouter un autre bien* action `START`, no position reminder. Add `AC6`/`AC7` failure case in
    `TelegramOnboardingConfirmFailureEndpointTest` (or the new class with `@MockitoSpyBean ListingService`): make
    `createForOnboarded` throw once, tap `Confirmer` → no new party/customer/mandate/listing, draft intact,
    *L'enregistrement a échoué…* + `Réessayer`; tap `Réessayer` → one sale set created, sale handoff sent.
  - Update `TelegramOnboardingIsolationEndpointTest`: `AC9 - sale actions and drafts stay tenant/agent scoped and logs
    exclude personal data` (chat 2000 cannot tap/change tenant 1's sale draft or transaction; a forged/stale
    transaction/sale action changes nothing; log capture contains no owner name/e-mail/WhatsApp, answer text or chat
    id during a sale flow).
  - `AC8 - the Location path still creates its rental mandate and handoff after the transaction step` (existing
    `TelegramOnboardingConfirmEndpointTest` updated: tap *Location* first, assert `RENTAL`/`MONTHLY`/rental terms and
    *· Location* handoff; `#749` tests updated only for the transaction step and `sur 7`).
- [ ] **Step 1: Update the `#749` webhook tests and add the sale endpoint tests** as above; run them first and see
  the missing behaviour/failures.
- [ ] **Step 2: Fix production code only if a test exposes a bug** (never loosen an assertion); run the focused
  endpoint tests against local MySQL and GreenMail and expect PASS.
- [ ] **Step 3: Run the full server verification:**
  `mvn -pl modules/ndopify-server -am verify` (format first with `mvn -pl modules/ndopify-server
  antrun:run@ktlint-format` if ktlint complains); expect BUILD SUCCESS including the JaCoCo gate.
- [ ] **Step 4: Scope and copy audit.** `git status --short` and `git diff --stat origin/main` show only
  `modules/ndopify-server`, the new migration, tests and the mirrored `docs/prototype/server/telegram-onboarding/`
  (no `ndopify-dto`, web app, `docs/prd`, `AGENTS.md`, `pom.xml` or CLI change; `docs/prototype/server/mail/` and the
  PRD prototype untouched); grep that `onboarding/server/{domain,dao,conversation,service,job}` imports no
  `platform.telegram` class; grep the slice's copy for `48 h`, `/annuler`, `/position`, `Photos`, `Annuler` and
  confirm none appear; grep for hard-coded `FCFA`/date patterns in copy code.
- [ ] **Step 5: Commit.** `git add` fixtures/tests and any production fix; commit
  `test(server): cover the sale onboarding conversation end to end`.

---

## QA

```yaml
- ac: AC1
  type: manual
  title: The first question chooses Location or Vente and stores the transaction in the draft
  note: Telegram chat buttons and the bot conversation cannot be driven by the ui/api runners (both off in the profile); verify in TEST Telegram.
- ac: AC2
  type: manual
  title: Sale property type, city, neighbourhood and key facts use tenant reference data and validation
  note: Telegram chat buttons, typed search and TEST reference data cannot be driven by the ui/api runners (both off in the profile).
- ac: AC3
  type: covered
  title: Sale price accepts optional tenant currency, refuses foreign/unreadable amounts and enforces the 1M FCFA floor
  note: Parsing, floor, currency handling and compact formatting are module logic proved by AC3 unit and webhook integration tests; TEST configuration adds nothing.
- ac: AC4
  type: manual
  title: The sale recap shows sale answers and the attestation with no rental lines and creates nothing yet
  note: Telegram message rendering cannot be exercised by the ui/api runners (both off in the profile); verify in TEST Telegram.
- ac: AC5
  type: manual
  title: Modifier edits sale answers or changes the transaction before confirmation
  note: Telegram buttons, edit flow and transaction-change prompts cannot be exercised by the ui/api runners (both off in the profile).
- ac: AC6
  type: covered
  title: Confirmation atomically creates or reuses the customer, active sale mandate and draft sale listing with attestation
  note: Transactional creation, customer reuse, no rental fields and rollback are proved by AC6 webhook integration tests against MySQL; no deployed configuration changes them.
- ac: AC7
  type: manual
  title: The sale handoff opens the mandate page and a failed confirmation keeps the draft for retry
  note: Partner Central URL configuration and the Telegram handoff/retry screen need a real bot chat; no runner is active in the profile.
- ac: AC8
  type: covered
  title: The Location rental path still works after the transaction step
  note: The rental flow, creation and handoff are proved by the updated #749 unit and webhook integration tests; no deployed dependency changes the regression.
- ac: AC9
  type: covered
  title: The sale flow stays channel-neutral, tenant/agent-isolated and free of personal data in logs
  note: Channel-neutral core tests, tenant-isolation and log-capture integration tests prove these invariants; TEST adds no observable check.
```
