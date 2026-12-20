# Server make the owner's WhatsApp question tenant-aware (#793) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #793 · **Epic:** #748 (PRD-004) · **Prerequisites:** #749, #750, #751, #752, #753, #783, #786 (merged)
**Base:** 21fadacf91e5669e985c0e6d0ccfc5e154748eea
**Builds on:** none

**Goal:** The owner's WhatsApp question and its invalid-number refusal in the Telegram onboarding conversation show a
mobile example number of the tenant's country instead of a fixed Cameroonian example, while a number typed without its
`+<country-code>` prefix is read in the tenant's country, stored E.164 and shown in international format — in the
rental and sale conversations and when the agent edits the number from the recap.

**Architecture:** `modules/ndopify-server` only, extending the channel-neutral `onboarding` domain delivered by
`#749`/`#750`/`#751` and extended by the merged follow-ups `#752`/`#753`/`#783`/`#786` (draft lifecycle, position
capture, the three structured key-facts prompts and the property-category question before the type).
`TenantFormatter` gains `phoneExample()` deriving the tenant country's mobile example from libphonenumber
(`getExampleNumberForType(region, MOBILE)` in `INTERNATIONAL` format); `OnboardingCopy.ownerWhatsappPrompt` and a new
`OnboardingCopy.whatsappInvalidMessage(formatter)` both call it, so one rule feeds the question and the refusal and no
fixed `+237` example remains. `OnboardingRules.cleanWhatsapp` keeps its validation, tenant-country reading and E.164
storage unchanged and returns the tenant-aware refusal. The rental and sale conversations, the prompt and the recap
edit already share `OnboardingCopy`/`OnboardingRules` through `OnboardingConversationService`; the work there is tests
that walk the current category-first flow and its three structured key-facts prompts. No DTO, REST endpoint, web page,
migration, `TenantEntity`/`Tenant` field or configuration key changes.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, libphonenumber 9.0.46, JUnit 5 + `kotlin.test`, `mockito-kotlin`,
`MockitoBean`/`MockitoSpyBean`, Maven with ktlint and JaCoCo.

**Spec:** [story #793](https://github.com/wutsi/ndopify-mono/issues/793) — its enriched body (acceptance criteria
AC1–AC5, dependencies, risks, assumptions and prototype mapping) is the design artifact. `UI: yes` comes from
[PRD-004](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/README.md)
(status `ready`, Prototype column set). The approved prototype is
[`onboarding.html`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/prototype/onboarding.html),
with its design note
[`README.md`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/prototype/README.md)
and hub
[`index.html`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/prototype/index.html).
The approved #793 delta maps AC1 `owner-whatsapp`, `owner-whatsapp-other-country`; AC2 `owner-whatsapp-invalid`,
`owner-whatsapp-other-country-invalid`, `owner-whatsapp-required`; AC3 `owner-whatsapp-no-prefix`,
`recap-whatsapp-no-prefix`; AC4 `recap-modify` → `recap-edit-owner-firstname`, `recap-edit-owner-lastname`,
`recap-edit-owner-email`, `recap-edit-owner-whatsapp`, `recap-edited-owner`; AC5 `owner-whatsapp-other-country`,
`owner-whatsapp-no-example`, `owner-whatsapp-no-example-invalid`; the PRD §9 Decisions table records `Prototype
delta, #793`. Follow the prototype's French strings verbatim. The standing prototype
`docs/prototype/server/telegram-onboarding/` on `main` was re-ported from the approved PRD-004 prototype in
`66db8e7df` and is identical to it on `bir` (the #793 delta states included); this story changes server chat copy only
(no production template or component), so no standing-prototype file is edited. The previous slices' plans are the
baseline for every existing interface: [749 plan](749-server-onboard-an-existing-rental-property-mandate-from-the.md),
[750 plan](750-server-onboard-an-existing-sale-property-mandate-from-the-ch.md), [751
plan](751-server-attach-optional-photos-during-the-chat-onboarding.md), [752
plan](752-server-resume-cancel-or-expire-an-onboarding-draft.md), [753
plan](753-server-capture-a-draft-listing-s-position-with-a-location-pi.md), [783
plan](783-server-enter-key-facts-as-structured-questions-in-chat-onboa.md), [786
plan](786-server-ask-the-property-category-before-the-type-in-chat-onb.md).

## Global Constraints

- **Scope and module rules (BIND-1, SOC-1, SOC-3, SOC-4, KISS-1, YAGNI-1, YAGNI-2, DOC-2, DOC-3):**
  `modules/ndopify-server` only — `TenantFormatter`, the `onboarding` conversation copy/rules and their tests. No
  `ndopify-dto`, REST endpoint, web app, e-mail template, Flyway migration, `TenantEntity`/`Tenant` field,
  `AGENTS.md`, `GLOSSARY.md`, `pom.xml`, CLI, PRD `README.md` or PRD index change; never narrate the feature in
  `AGENTS.md`. Follow [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and
  [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md):
  UI copy is French, code/comments/KDoc/tests are English; `kotlin.test` assertions and `mockito-kotlin` mocks; tests
  mirror the main package. The conversation crosses no REST contract boundary, so no new `ErrorCode`/`WutsiException`
  is invented.
- **Approved prototype and copy truth (DS-4, DS-5, PRIV-22, KISS-5, DRY-1):** port the approved delta's copy only; no
  screen is redesigned and no state is invented. Exact French strings:
  - question with example: `Numéro WhatsApp du propriétaire : Ex. : <tenant-country example>` — CM `+237 6 71 23 45 67`,
    SN `+221 70 123 45 67`;
  - question without example: `Numéro WhatsApp du propriétaire :`;
  - refusal with example: `Ce numéro n'est pas un numéro mobile valide. Exemple : <tenant-country example>`;
  - refusal without example: `Ce numéro n'est pas un numéro mobile valide.`;
  - blank answer: `Ce champ est obligatoire. Envoyez le numéro WhatsApp du propriétaire.` (unchanged);
  - recap value: `Numéro WhatsApp : <formatter.phone(ownerWhatsapp)>` in international format (unchanged).
  All user-visible strings stay in `OnboardingCopy`; no hard-coded phone example, pattern or country in the new logic.
- **Tenant-country example rule (DRY-1, DRY-2, KISS-1, SOC-1, DOC-2):** one method,
  `TenantFormatter.phoneExample(): String?`, derives the mobile example number of `tenant.countryCode` through
  libphonenumber (`PhoneNumberUtil.getInstance().getExampleNumberForType(region, PhoneNumberType.MOBILE)`) and formats
  it with `PhoneNumberFormat.INTERNATIONAL`. Return `null` when the tenant's country code is blank, unknown or has no
  mobile example (check `supportedRegions` or rely on libphonenumber's `null`; never throw). `OnboardingCopy.ownerWhatsappPrompt(formatter)`
  and `OnboardingCopy.whatsappInvalidMessage(formatter)` both call `formatter.phoneExample()`; remove the `PHONE_EXAMPLE`
  and `WHATSAPP_INVALID` constants. `OnboardingRules.cleanWhatsapp(value, tenant)` keeps its signature and returns
  `AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant)))` for an unreadable or non-mobile
  number. Keep `TenantFormatter.phone` unchanged for international display.
- **Validation, storage, tenancy and privacy unchanged (TEN-2, TEN-6, SEC-1, SEC-4, PRIV-13, PRIV-19, API-3, DATA-3,
  YAGNI-4):** a valid mobile number with or without its `+<country-code>` prefix is read in the tenant's country
  (`tenant.countryCode`), a number with another country's prefix is read as that country, non-mobile/unreadable numbers
  are refused, and the stored value stays E.164 in `T_ONBOARDING_DRAFT.owner_whatsapp`. No schema, DTO or REST change;
  the draft stays reachable only by its own tenant and agent; no personal data (owner numbers, answers, chat ids) enters
  logs or error messages; test fixtures stay synthetic (libphonenumber examples, reserved `6 90 00 00 xx` numbers,
  `.test` e-mails). No new network call, job, configuration key or dependency; the channel-neutral core imports no
  Telegram type.
- **Tests and verification (TDD-1, TDD-2, TDD-4, TDD-8, KISS-5):** every acceptance criterion AC1–AC5 has at least one
  unit or webhook integration test named `AC<n> - …`; update existing tests whose expected copy changes from the fixed
  `+237 6 90 00 00 42` example to the derived CM example while keeping sample entered numbers valid. The merged
  category-first (`#786`) and structured key-facts (`#783`) flows are already in the conversation: new tests starting
  from the transaction follow `category(RESIDENTIAL)` before the type and answer or skip the rooms, bathrooms and area
  prompts, reusing the existing test helpers. Endpoint tests drive the real `POST /telegram/webhook` with MySQL and a
  mocked `TelegramClient`. Focused command:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`;
  final `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo; endpoint tests need local MySQL root/no
  password and GreenMail on 3025, lock `db`); format with
  `mvn -pl modules/ndopify-server antrun:run@ktlint-format` if ktlint complains. No new dependency.

## Review Focus

1. **A fixed Cameroonian example survives in one path.** The question (`ownerWhatsappPrompt`), the refusal
   (`whatsappInvalidMessage`), the rental conversation, the sale conversation and the recap edit must all use
   `formatter.phoneExample()`; no `PHONE_EXAMPLE` or `+237 6 90 00 00 42` stays in the question/refusal constants, and a
   Senegal tenant's question, refusal and parse must show/read `+221`, never `+237`.
2. **The example is derived twice or wrongly.** One helper in `TenantFormatter`; CM returns `+237 6 71 23 45 67`, SN
   returns `+221 70 123 45 67`, blank/unknown country or no mobile example returns `null`; the question becomes
   `Numéro WhatsApp du propriétaire :` and the refusal `Ce numéro n'est pas un numéro mobile valide.` with no trailing
   `Ex. :`/`Exemple :`. Never fall back to a fixed country.
3. **Validation or storage regresses.** `cleanWhatsapp` still reads a number without prefix in the tenant's country,
   keeps foreign-prefixed numbers, accepts mobile numbers only (`FIXED_LINE`/invalid refused), returns E.164, and the
   blank answer keeps `WHATSAPP_REQUIRED`; the recap still shows `TenantFormatter.phone` in international format.
4. **Sale or recap edit regresses.** The sale conversation and the sale owner edit accept a prefix-less number,
   show the tenant example and refusal, store E.164 and return the updated recap without creating anything; the
   existing `#750` sale edit and `#752` draft resume/expiry flows still pass.
5. **Copy, scope or prototype drift.** Exact strings from the approved prototype; no new state/endpoint/column/flag;
   no PRD `README.md`, PRD index, `AGENTS.md`, `GLOSSARY.md`, standing prototype or unrelated owner copy edited;
   existing tests updated only where the example copy changed. The pre-existing step label *Transaction* for the
   listing type stays as the prototype and code show it (glossary drift recorded here, not renamed by this story).

---

## File Structure

**Production (under `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/`):**

- `refdata/server/service/TenantFormatter.kt` — add `phoneExample(): String?` deriving the tenant country's mobile
  example in international format; keep `phone` unchanged.
- `onboarding/server/conversation/OnboardingCopy.kt` — remove `PHONE_EXAMPLE` and `WHATSAPP_INVALID`; add
  `whatsappInvalidMessage(formatter)`; make `ownerWhatsappPrompt(formatter)` omit the example when none exists.
- `onboarding/server/conversation/OnboardingRules.kt` — `cleanWhatsapp` returns the tenant-aware refusal from
  `OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant))`; KDoc updated.

No production change in `OnboardingConversationService`: its owner prompt, answer, sale branch, prompt replay and recap
edit already go through `OnboardingCopy.ownerWhatsappPrompt(formatter)` and `OnboardingRules.cleanWhatsapp(text, tenant)`.

**Tests (under `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/`):**

- `refdata/server/service/TenantFormatterTest.kt` — `phoneExample` CM/SN and blank/unknown cases.
- `onboarding/server/conversation/OnboardingCopyTest.kt` — tenant-aware question/refusal copy and no-example copy.
- `onboarding/server/conversation/OnboardingRulesTest.kt` — tenant-aware refusal, CM/SN parsing and storage.
- `onboarding/server/service/OnboardingConversationServiceTest.kt` — Senegal tenant question/refusal/parse, recap and
  owner edit from the recap.
- `onboarding/server/service/OnboardingSaleConversationServiceTest.kt` — sale owner WhatsApp without prefix and
  tenant example/refusal.
- `onboarding/server/service/OnboardingSaleEditTransactionTest.kt` — editing the sale owner WhatsApp without prefix.
- `onboarding/server/endpoint/TelegramOnboardingConversationEndpointTest.kt` — updated CM example/refusal copy in the
  existing webhook flow (which already types `6 90 00 00 42` without prefix and checks E.164/recap).
- `onboarding/server/endpoint/TelegramOnboardingSaleEndpointTest.kt` — sale webhook owner WhatsApp prompt/refusal and
  prefix-less number.

No new test resource fixture, new production file or database migration is required. No production template,
component or standing-prototype file changes: `docs/prototype/server/telegram-onboarding/` on `main` already mirrors
the approved PRD-004 prototype on `bir`.

---

### Task 1: Derive the tenant country's mobile example in `TenantFormatter`

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatter.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatterTest.kt`

**Interfaces:**
- Produces `TenantFormatter.phoneExample(): String?` — the mobile example number of `tenant.countryCode` in
  `INTERNATIONAL` format, or `null` when the country is blank, unknown or has no mobile example. Callers stop knowing
  libphonenumber's example API or region rules; the dependency behind it is the bundled libphonenumber metadata
  (in-process, no fake needed).
- Consumes existing `TenantFormatter` tenant field and libphonenumber; `phone(number: String?)` is unchanged.

- [ ] **Step 1: Write the failing unit tests in `TenantFormatterTest.kt`.**
  - Add `AC1 - phone example is the tenant country's mobile example in international format`: the existing CM tenant
    returns `"+237 6 71 23 45 67"`; `tenant.copy(countryCode = "SN")` returns `"+221 70 123 45 67"`.
  - Add `AC5 - phone example is null when the tenant country has no mobile example`: `countryCode = ""`,
    `countryCode = "   "` and `countryCode = "ZZ"` return `null` (and do not throw).
  - Keep every existing `phone` test unchanged.
- [ ] **Step 2: Run the focused test and expect FAIL** (the method does not exist yet):
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TenantFormatterTest' -Dsurefire.failIfNoSpecifiedTests=false`
- [ ] **Step 3: Implement `phoneExample()` with its KDoc (DOC-2).** Import
  `com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberType`; trim `tenant.countryCode`; return `null` for a blank
  region or a region not in `PhoneNumberUtil.getInstance().supportedRegions`; call
  `getExampleNumberForType(region, PhoneNumberType.MOBILE)` and format with `PhoneNumberFormat.INTERNATIONAL`, returning
  `null` when the metadata has no mobile example. Update the class KDoc to mention the tenant phone example.
- [ ] **Step 4: Run the focused test and expect PASS.** (Optionally run
  `mvn -pl modules/ndopify-server antrun:run@ktlint-format` if formatting complains.)
- [ ] **Step 5: Commit** `feat(server): add the tenant phone example to TenantFormatter`.

---

### Task 2: Make the WhatsApp question and refusal tenant-aware in copy and rules

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingRules.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingRulesTest.kt`

**Interfaces:**
- Produces:
  - `OnboardingCopy.ownerWhatsappPrompt(formatter: TenantFormatter): ChatMessage` — unchanged signature; with
    `formatter.phoneExample()` non-null, `lines(OWNER_META, "Numéro WhatsApp du propriétaire : Ex. : $example")`,
    otherwise `lines(OWNER_META, "Numéro WhatsApp du propriétaire :")`.
  - `OnboardingCopy.whatsappInvalidMessage(formatter: TenantFormatter): String` — with the example,
    `"Ce numéro n'est pas un numéro mobile valide. Exemple : $example"`, otherwise
    `"Ce numéro n'est pas un numéro mobile valide."`.
  - `OnboardingRules.cleanWhatsapp(value: String?, tenant: TenantEntity): AnswerResult<String>` — unchanged signature;
    invalid/non-mobile returns `AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant)))`;
    parsing, mobile-only check and E.164 output unchanged.
- Removes `OnboardingCopy.PHONE_EXAMPLE` and `OnboardingCopy.WHATSAPP_INVALID`; `WHATSAPP_REQUIRED` stays.
- Consumes `TenantFormatter.phoneExample()`.

- [ ] **Step 1: Write the failing unit tests.**
  - In `OnboardingCopyTest.kt`:
    - Update `AC5 - owner copy matches the prototype and authored additions`: CM question becomes
      `Étape 6 sur 8 · Propriétaire\nNuméro WhatsApp du propriétaire : Ex. : +237 6 71 23 45 67`; replace the
      `WHATSAPP_INVALID` assertion with `OnboardingCopy.whatsappInvalidMessage(formatter) ==
      "Ce numéro n'est pas un numéro mobile valide. Exemple : +237 6 71 23 45 67"`.
    - In the all-copy catalog helper (`allCopy()`, which now also covers the category, type, key-facts and position
      copy), replace `OnboardingCopy.WHATSAPP_INVALID` with `OnboardingCopy.whatsappInvalidMessage(formatter)` and
      keep every copy entry.
    - Add `AC1 - owner WhatsApp question shows the tenant country example`: CM question exact text; SN tenant
      `tenant.copy(countryCode = "SN")` gives
      `Étape 6 sur 8 · Propriétaire\nNuméro WhatsApp du propriétaire : Ex. : +221 70 123 45 67` and contains no
      `+237`.
    - Add `AC2 - invalid WhatsApp refusal names the tenant country example`: CM refusal
      `Ce numéro n'est pas un numéro mobile valide. Exemple : +237 6 71 23 45 67`; SN refusal
      `Ce numéro n'est pas un numéro mobile valide. Exemple : +221 70 123 45 67` (no `+237`).
    - Add `AC5 - WhatsApp question and refusal omit the example without a mobile example`: for
      `tenant.copy(countryCode = "")` and `tenant.copy(countryCode = "ZZ")`, question is
      `Étape 6 sur 8 · Propriétaire\nNuméro WhatsApp du propriétaire :` and refusal is
      `Ce numéro n'est pas un numéro mobile valide.`.
  - In `OnboardingRulesTest.kt`:
    - Update `AC5 - names, e-mail and WhatsApp are validated and normalised` expected invalid WhatsApp messages to the
      CM refusal via `OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant))` or the exact new CM string; keep
      the `+237 6 90 00 00 42` and `690000042` accepted cases.
    - Add `AC3 - WhatsApp without country code is read in the tenant country and stored E.164`: CM
      `"6 90 00 00 42"`/`"690000042"` → `"+237690000042"`; SN tenant `"70 123 45 67"` → `"+221701234567"`; SN tenant
      `"+237 6 90 00 00 42"` → `"+237690000042"`; a fixed/invalid number is refused; blank/null keeps the required
      message.
    - Add `AC2 - invalid WhatsApp refusal names the tenant country example`: on an SN tenant, `"abc"` and `"6 90"`
      return `OnboardingCopy.whatsappInvalidMessage(TenantFormatter(snTenant))` naming `+221 70 123 45 67`; on a
      no-example tenant (`countryCode = ""`), the refusal is the example-less sentence (AC5).
- [ ] **Step 2: Run the focused tests and expect FAIL:**
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingCopyTest,OnboardingRulesTest' -Dsurefire.failIfNoSpecifiedTests=false`
- [ ] **Step 3: Implement the copy and rule changes.**
  - In `OnboardingCopy.kt` delete `PHONE_EXAMPLE` and `WHATSAPP_INVALID`; add `whatsappInvalidMessage(formatter)` with
    its KDoc beside the owner refusal constants; rewrite `ownerWhatsappPrompt(formatter)` with its KDoc to use
    `formatter.phoneExample()` and omit ` Ex. : …` when null; update the class KDoc from "authored validation
    messages" only if wording needs the tenant phone example (DOC-3).
  - In `OnboardingRules.kt` change the two invalid returns in `cleanWhatsapp` to
    `OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant))`; update its KDoc to say the refusal names the
    tenant country's mobile example (or omits it when none exists).
  - Do not change `OnboardingRules.cleanWhatsapp` parsing, `tenant.countryCode` region use, mobile checks or E.164
    output; do not add Telegram imports or any new dependency.
- [ ] **Step 4: Run the focused tests and expect PASS.**
- [ ] **Step 5: Commit** `feat(server): derive the owner WhatsApp copy from the tenant country`.

---

### Task 3: Prove the rental, sale and recap-edit flows and update the endpoint copy

**Files:**
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingSaleConversationServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingSaleEditTransactionTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingConversationEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingSaleEndpointTest.kt`

**Interfaces:**
- Consumes the existing `OnboardingConversationService`, `OnboardingCopy.ownerWhatsappPrompt(formatter)`,
  `OnboardingCopy.whatsappInvalidMessage(formatter)`, `OnboardingRules.cleanWhatsapp` and the existing endpoint test
  helpers (`/telegram/webhook`, MySQL fixture, mocked `TelegramClient`).
- No production interface change is expected; if a failing test exposes a path still calling fixed copy, fix it in
  `OnboardingCopy` only.

- [ ] **Step 1: Update existing tests whose expected example copy changed.**
  - `TelegramOnboardingConversationEndpointTest` (`AC5 and AC6 - owner fields validate and normalize, recap …`):
    expected WhatsApp question becomes `…Ex. : +237 6 71 23 45 67`; expected invalid refusal becomes
    `Ce numéro n'est pas un numéro mobile valide. Exemple : +237 6 71 23 45 67`; keep sending `6 90 00 00 42` without
    prefix and asserting `+237690000042` and recap `Numéro WhatsApp : +237 6 90 00 00 42` (AC3 rental path). Its
    `toOwnerFirstName()` helper already walks the category-first flow and the three key-facts prompts; keep it
    unchanged.
  - `OnboardingConversationServiceTest` (`AC5 - blank and invalid answers re-ask`): replace
    `OnboardingCopy.WHATSAPP_INVALID` with `OnboardingCopy.whatsappInvalidMessage(formatter)`.
  - Grep `Ex. : +237`, `Exemple : +237` and `WHATSAPP_INVALID` under `modules/ndopify-server/src/test` and update any
    remaining copy expectation to the new CM example or the helper; sample entered numbers stay valid.
- [ ] **Step 2: Add the AC1–AC5 conversation tests.**
  - `OnboardingConversationServiceTest`:
    - `AC1 - a Senegal tenant's WhatsApp question and refusal name the Senegal example`: stub
      `tenantService.findById(TENANT_ID)` with `tenant.copy(countryCode = "SN")` (file/draft setup still works because
      only the owner step and mocked locations are used); store a draft at `OWNER_EMAIL`; send the owner e-mail; expect
      the question `Étape 6 sur 8 · Propriétaire\nNuméro WhatsApp du propriétaire : Ex. : +221 70 123 45 67`; send
      `abc`, expect `Ce numéro n'est pas un numéro mobile valide. Exemple : +221 70 123 45 67` with the draft unchanged;
      send `70 123 45 67` without prefix, expect `+221701234567` stored, `PHOTOS` step, then recap
      `Numéro WhatsApp : +221 70 123 45 67` and no creation (AC1, AC2, AC3).
    - `AC4 - editing the owner WhatsApp from the recap keeps the tenant-aware question, refusal and prefix-less reading`:
      start from a completed recap draft (SN or CM tenant), `MODIFY` → `edit(OWNER)`, walk first name, last name,
      e-mail, assert the tenant example question, send `abc` and expect the tenant refusal, send `6 90 00 00 43` without
      prefix, expect `Réponse mise à jour.` + updated recap with `Numéro WhatsApp : +237 6 90 00 00 43` and
      `verifyNoInteractions(creationService)`.
  - `OnboardingSaleConversationServiceTest`:
    - `AC3 - the sale owner WhatsApp accepts a number without country code and shows the tenant example`: sale draft at
      `OWNER_EMAIL`, send the owner e-mail, assert `OnboardingCopy.ownerWhatsappPrompt(formatter)` (CM example), send
      `abc` and assert the CM refusal, send `6 90 00 01 17` without prefix, expect `+237690000117` stored and `PHOTOS`
      step; skip photos and assert the sale recap contains `Numéro WhatsApp : +237 6 90 00 01 17`.
  - `OnboardingSaleEditTransactionTest`:
    - `AC4 - editing the sale owner WhatsApp accepts a number without country code`: sale draft at `RECAP`, `MODIFY` →
      `edit(OWNER)`, walk first name, last name, e-mail, assert the tenant example question, send `6 90 00 01 18`
      without prefix, expect the updated recap with `Numéro WhatsApp : +237 6 90 00 01 18`, `Transaction : Vente` kept,
      and no creation.
  - `TelegramOnboardingSaleEndpointTest`:
    - Add a webhook test (e.g. `AC1 - the sale owner WhatsApp question and refusal use the tenant country example`)
      reaching the sale owner WhatsApp question through `/telegram/webhook` with the existing `toSalePrice()` helper
      (it walks `onb:transaction:SALE`, `onb:category:RESIDENTIAL`, `onb:type:HOUSE`, the Douala city and
      neighbourhood and the three key-facts prompts to the sale price), sending `45 000 000` and the owner's first
      name, last name and e-mail; assert the returned question text with `+237 6 71 23 45 67`, send `abc` and assert
      the refusal with the same example, then send `6 90 00 01 18` without prefix and assert draft
      `ownerWhatsapp == "+237690000118"` and the recap showing `Numéro WhatsApp : +237 6 90 00 01 18`.
- [ ] **Step 3: Run the focused service and endpoint tests and expect PASS** (needs local MySQL root/no password and
  GreenMail on port 3025; lock `db`):
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingConversationServiceTest,OnboardingSaleConversationServiceTest,OnboardingSaleEditTransactionTest,TelegramOnboardingConversationEndpointTest,TelegramOnboardingSaleEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
- [ ] **Step 4: Run the full verification** `mvn -pl modules/ndopify-server -am verify` (ktlint + all tests + JaCoCo
  coverage gate); run `mvn -pl modules/ndopify-server antrun:run@ktlint-format` if formatting complains. Confirm no
  production template, migration, PRD file, `AGENTS.md` or standing prototype changed.
- [ ] **Step 5: Commit** `test(server): cover the tenant-aware owner WhatsApp question and edit`.

---

## QA

```yaml
- ac: AC1
  type: manual
  title: "Owner WhatsApp question shows the tenant country's mobile example"
  as: new-agent
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /annuler first to discard any draft from an earlier run (ignore the reply if there is none)."
    - "Send /ajouter."
    - "Tap \"Location\"."
    - "On the category question, tap \"Résidentiel\"."
    - "On the type question, tap \"Appartement\"."
    - "Tap the proposed city (for example \"Yaoundé\")."
    - "Tap a neighbourhood (for example \"Bastos\")."
    - "On the rooms question \"Combien de pièces ?\", tap \"Passer\"."
    - "On the bathrooms question \"Combien de salles de bain ?\", tap \"Passer\"."
    - "On the area question \"Quelle est la surface ? (en m²)\", tap \"Passer\"."
    - "Send \"150K FCFA\" for the monthly rent."
    - "Send \"2\" for the deposit."
    - "Send \"1\" for the advance."
    - "Send \"12 mois\" for the lease term."
    - "Tap \"Maintenant\"."
    - "Send the owner's first name \"Test\"."
    - "Send the last name \"QA\"."
    - "Send the e-mail \"qa.793-ac1@exemple.test\"."
    - "Read the bot's owner WhatsApp question."
  expect:
    - "The bot sends \"Étape 6 sur 8 · Propriétaire\" and \"Numéro WhatsApp du propriétaire : Ex. : +237 6 71 23 45 67\" for the Cameroonian TEST tenant."
    - "The example is the mobile example of the TEST tenant's country, not the old fixed Cameroonian sample \"+237 6 90 00 00 42\"."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with owner-whatsapp (CM) and owner-whatsapp-other-country (a Senegal tenant shows +221 70 123 45 67)."
- ac: AC2
  type: manual
  title: "Invalid WhatsApp number is refused with the tenant country example"
  as: new-agent
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /annuler first to discard any draft from an earlier run (ignore the reply if there is none)."
    - "Send /ajouter."
    - "Tap \"Location\"."
    - "On the category question, tap \"Résidentiel\"."
    - "On the type question, tap \"Appartement\"."
    - "Tap the proposed city (for example \"Yaoundé\")."
    - "Tap a neighbourhood (for example \"Bastos\")."
    - "On the rooms question \"Combien de pièces ?\", tap \"Passer\"."
    - "On the bathrooms question \"Combien de salles de bain ?\", tap \"Passer\"."
    - "On the area question \"Quelle est la surface ? (en m²)\", tap \"Passer\"."
    - "Send \"150K FCFA\" for the monthly rent."
    - "Send \"2\" for the deposit."
    - "Send \"1\" for the advance."
    - "Send \"12 mois\" for the lease term."
    - "Tap \"Maintenant\"."
    - "Send the owner's first name \"Test\"."
    - "Send the last name \"QA\"."
    - "Send the e-mail \"qa.793-ac2@exemple.test\"."
    - "On the owner WhatsApp question, send \"abc\"."
    - "Then send \"6 90\"."
    - "Then send a valid mobile number without prefix, \"6 90 00 00 42\", to continue."
  expect:
    - "After \"abc\", the bot replies \"Ce numéro n'est pas un numéro mobile valide. Exemple : +237 6 71 23 45 67\"."
    - "After \"6 90\", the same refusal is sent again; the draft stays on the owner WhatsApp question."
    - "The valid number \"6 90 00 00 42\" advances to the optional photo question."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with owner-whatsapp-invalid and owner-whatsapp-other-country-invalid; the blank-answer message stays Ce champ est obligatoire. Envoyez le numéro WhatsApp du propriétaire."
- ac: AC3
  type: manual
  title: "A number without its country-code prefix is read in the tenant country and shown in international format"
  as: new-agent
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /annuler first to discard any draft from an earlier run (ignore the reply if there is none)."
    - "Send /ajouter."
    - "Tap \"Location\"."
    - "On the category question, tap \"Résidentiel\"."
    - "On the type question, tap \"Appartement\"."
    - "Tap the proposed city (for example \"Yaoundé\")."
    - "Tap a neighbourhood (for example \"Bastos\")."
    - "On the rooms question \"Combien de pièces ?\", tap \"Passer\"."
    - "On the bathrooms question \"Combien de salles de bain ?\", tap \"Passer\"."
    - "On the area question \"Quelle est la surface ? (en m²)\", tap \"Passer\"."
    - "Send \"150K FCFA\" for the monthly rent."
    - "Send \"2\" for the deposit."
    - "Send \"1\" for the advance."
    - "Send \"12 mois\" for the lease term."
    - "Tap \"Maintenant\"."
    - "Send the owner's first name \"Test\"."
    - "Send the last name \"QA\"."
    - "Send the e-mail \"qa.793-ac3@exemple.test\"."
    - "On the owner WhatsApp question, send \"6 90 00 00 42\" (without the +237 prefix)."
    - "On the optional photo question, tap \"Passer\"."
    - "Read the recap."
  expect:
    - "The bot accepts \"6 90 00 00 42\" and sends the optional photo question."
    - "The recap shows \"Numéro WhatsApp : +237 6 90 00 00 42\" in international format."
    - "The recap is followed by the attestation with \"Confirmer\" and \"Modifier\"; no \"Mandat créé.\" message appears before \"Confirmer\"."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with owner-whatsapp-no-prefix and recap-whatsapp-no-prefix."
- ac: AC4
  type: manual
  title: "Editing the owner's WhatsApp number from the recap keeps the tenant-aware behavior"
  as: new-agent
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /annuler first to discard any draft from an earlier run (ignore the reply if there is none)."
    - "Send /ajouter."
    - "Tap \"Location\"."
    - "On the category question, tap \"Résidentiel\"."
    - "On the type question, tap \"Appartement\"."
    - "Tap the proposed city (for example \"Yaoundé\")."
    - "Tap a neighbourhood (for example \"Bastos\")."
    - "On the rooms question \"Combien de pièces ?\", tap \"Passer\"."
    - "On the bathrooms question \"Combien de salles de bain ?\", tap \"Passer\"."
    - "On the area question \"Quelle est la surface ? (en m²)\", tap \"Passer\"."
    - "Send \"150K FCFA\" for the monthly rent."
    - "Send \"2\" for the deposit."
    - "Send \"1\" for the advance."
    - "Send \"12 mois\" for the lease term."
    - "Tap \"Maintenant\"."
    - "Send the owner's first name \"Test\"."
    - "Send the last name \"QA\"."
    - "Send the e-mail \"qa.793-ac4@exemple.test\"."
    - "Send the WhatsApp number \"6 90 00 00 42\"."
    - "On the optional photo question, tap \"Passer\" to reach the recap."
    - "Tap \"Modifier\", then tap \"Propriétaire\"."
    - "Send the first name \"Test\"."
    - "Send the last name \"QA\"."
    - "Send the e-mail \"qa.793-ac4@exemple.test\" again."
    - "On the owner WhatsApp question, send \"abc\"."
    - "Then send \"6 90 00 00 43\" without prefix."
    - "Read the bot's messages."
  expect:
    - "The owner WhatsApp question shows \"Numéro WhatsApp du propriétaire : Ex. : +237 6 71 23 45 67\"."
    - "After \"abc\", the bot replies \"Ce numéro n'est pas un numéro mobile valide. Exemple : +237 6 71 23 45 67\"."
    - "After \"6 90 00 00 43\", the bot sends \"Réponse mise à jour.\" followed by the updated recap showing \"Numéro WhatsApp : +237 6 90 00 00 43\"."
    - "No \"Mandat créé.\" message appears before \"Confirmer\"."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with recap-modify and the edit walk recap-edit-owner-firstname → recap-edit-owner-lastname → recap-edit-owner-email → recap-edit-owner-whatsapp → recap-edited-owner."
- ac: AC5
  type: covered
  title: "No fixed Cameroonian example remains and a country without a mobile example omits the example"
  note: "Deriving the example from the tenant country (CM, SN), omitting it for a blank/unknown country and the single shared rule behind the question and refusal are pure module logic proved by AC5 unit tests (TenantFormatterTest, OnboardingCopyTest, OnboardingRulesTest); TEST configures one real tenant country, so a TEST check adds nothing."
```
