# Server show a national WhatsApp example and unblock numbers without country code (#818) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #818 · **Epic:** #748 (PRD-004) · **Prerequisites:** #749, #750, #751, #752, #753, #783, #786, #793 (merged)
**Base:** 9609f1dc7a47ea6d5aff93e74f61ac6a718a1181
**Builds on:** none

**Goal:** The owner's WhatsApp question and its invalid-number refusal in the Telegram onboarding conversation show the
tenant country's mobile example without its country code, rendered so Telegram does not turn it into a clickable
phone/call link; a number sent without `+` and its country code is read in the tenant's country (with Unicode separators
normalised), validated as a mobile, stored E.164 and always advances the conversation; a `+<country-code>` number is
accepted as given; the recap keeps showing the stored number in international format.

**Architecture:** `modules/ndopify-server` only, extending the channel-neutral `onboarding` domain delivered by
`#749`/`#750`/`#751`/`#752`/`#753`/`#783`/`#786`/`#793`. `TenantFormatter.phoneExample()` returns the tenant country's
mobile example in `NATIONAL` format (no country code). `OnboardingCopy.ownerWhatsappPrompt(formatter)` and
`OnboardingCopy.whatsappInvalidMessage(formatter)` share one private helper that inserts a word joiner (U+2060) between
every two adjacent digits of the example, so Telegram does not auto-detect a phone number while the visible text stays
`6 71 23 45 67` / `70 123 45 67`. `OnboardingRules.cleanWhatsapp(value, tenant)` normalises Unicode
whitespace/format characters (NBSP, narrow no-break space, word joiner, zero-width space, BOM) to a plain space before
parsing with the tenant's `countryCode` as default region: libphonenumber prefixes the country's calling code for a
number without `+` and parses a `+`-prefixed number as given, then the existing mobile-only check and E.164 storage
apply. The rental conversation, the sale conversation and the recap owner edit already share these builders and rules
through `OnboardingConversationService`; the work there is tests that walk the current category-first flow and its
three structured key-facts prompts. The approved PRD-004 prototype delta (nine owner WhatsApp states with the national
copy) is mirrored into the standing prototype `docs/prototype/server/telegram-onboarding/onboarding.html` and
`README.md` in Task 1; there is no production template, the chat copy lives in Kotlin. No DTO, REST endpoint, web
page, migration, `TenantEntity`/`Tenant` field or configuration key changes.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, libphonenumber 9.0.46, JUnit 5 + `kotlin.test`, `mockito-kotlin`,
`MockitoBean`/`MockitoSpyBean`, Maven with ktlint and JaCoCo.

**Spec:** [story #818](https://github.com/wutsi/ndopify-mono/issues/818) — its enriched body (acceptance criteria
AC1–AC6, prototype mapping, dependencies, risks, assumptions) is the design artifact. `UI: yes` comes from
[PRD-004](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/README.md)
(status `ready`, Prototype column set). The approved prototype is
[`onboarding.html`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/prototype/onboarding.html),
with its design note
[`README.md`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/prototype/README.md)
and hub
[`index.html`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/prototype/index.html).
The approved #818 delta maps AC1 `owner-whatsapp`, `owner-whatsapp-other-country`, `owner-whatsapp-no-example`,
`owner-whatsapp-no-prefix` and `recap-edit-owner-whatsapp`; AC2 `owner-whatsapp-invalid`,
`owner-whatsapp-other-country-invalid`, `owner-whatsapp-required` and `owner-whatsapp-no-example-invalid`; AC3
`owner-whatsapp-no-prefix` → `recap-whatsapp-no-prefix`; AC4 `photos`; AC5 `photos`, `recap-sale`,
`recap-edit-owner-whatsapp` → `recap-edited-owner` and `owner-whatsapp-invalid`; AC6 `recap-whatsapp-no-prefix`,
`recap-sale` and `recap-edited-owner`. The PRD §9 Decisions table records `Prototype delta, #818`. Follow the
prototype's French strings verbatim; the example's visible text is the national copy and production breaks Telegram's
phone detection with U+2060 word joiners between adjacent digits (recorded in the prototype design note). The standing
prototype `docs/prototype/server/telegram-onboarding/` on `main` is mirrored from the approved PRD-004 prototype in
Task 1 (the nine #818 states and the design note; `index.html`, `position.html`, CSS and JS are unchanged). The
previous slices' plans are the baseline for every existing interface: [793
plan](793-server-make-the-owner-s-whatsapp-country-code-optional-in-ch.md), [786
plan](786-server-ask-the-property-category-before-the-type-in-chat-onb.md), [783
plan](783-server-enter-key-facts-as-structured-questions-in-chat-onboa.md), [753
plan](753-server-capture-a-draft-listing-s-position-with-a-location-pi.md), [752
plan](752-server-resume-cancel-or-expire-an-onboarding-draft.md), [751
plan](751-server-attach-optional-photos-during-the-chat-onboarding.md), [750
plan](750-server-onboard-an-existing-sale-property-mandate-from-the-ch.md), [749
plan](749-server-onboard-an-existing-rental-property-mandate-from-the.md).

## Global Constraints

- **Scope and module rules (BIND-1, SOC-1, SOC-3, SOC-4, KISS-1, YAGNI-1, YAGNI-2, DOC-2, DOC-3):**
  `modules/ndopify-server` only — `TenantFormatter.phoneExample`, the `onboarding` conversation copy/rules
  (`OnboardingCopy`, `OnboardingRules`), their tests, and the standing prototype
  `docs/prototype/server/telegram-onboarding/{onboarding.html,README.md}` (copy-only sync of the approved PRD
  prototype delta). No `ndopify-dto`, REST endpoint, web app, e-mail template, Flyway migration,
  `TenantEntity`/`Tenant` field, `AGENTS.md`, `GLOSSARY.md`, `pom.xml`, CLI, PRD `README.md` or PRD index change;
  never narrate the feature in `AGENTS.md`. Follow [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md)
  and [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md):
  UI copy French, code/comments/KDoc/tests English; `kotlin.test` assertions and `mockito-kotlin` mocks; tests mirror
  the main package. The conversation crosses no REST contract boundary, so no new `ErrorCode`/`WutsiException` and no
  new dependency are added.
- **Approved prototype and copy truth (DS-4, DS-5, PRIV-22, KISS-5, DRY-1):** port the approved delta's copy only; no
  screen is redesigned and no state is invented. Exact French strings (visible text):
  - question with example: `Numéro WhatsApp du propriétaire : Ex. : <national example>` — CM `6 71 23 45 67`, SN
    `70 123 45 67`;
  - question without example: `Numéro WhatsApp du propriétaire :`;
  - refusal with example: `Ce numéro n'est pas un numéro mobile valide. Exemple : <national example>`;
  - refusal without example: `Ce numéro n'est pas un numéro mobile valide.`;
  - blank answer: `Ce champ est obligatoire. Envoyez le numéro WhatsApp du propriétaire.` (unchanged);
  - recap value: `Numéro WhatsApp : <formatter.phone(ownerWhatsapp)>` in international format (unchanged).
  All user-visible strings stay in `OnboardingCopy`; no hard-coded phone example, pattern or country in the new logic.
- **Tenant-country example rule (DRY-1, DRY-2, KISS-1, SOC-1, DOC-2):** `TenantFormatter.phoneExample(): String?` derives
  the mobile example of `tenant.countryCode` through libphonenumber
  (`getExampleNumberForType(region, PhoneNumberType.MOBILE)`) and formats it with `PhoneNumberFormat.NATIONAL` (no
  country code: `6 71 23 45 67` for CM, `70 123 45 67` for SN). Return `null` when the country code is blank, unknown
  or has no mobile example (never throw, never fall back to a fixed country). `TenantFormatter.phone(number)` keeps
  `PhoneNumberFormat.INTERNATIONAL` for the recap and is unchanged.
- **Non-clickable example rendering (WEB-5, DRY-1, SEC-2):** one private helper in `OnboardingCopy` feeds both
  `ownerWhatsappPrompt(formatter)` and `whatsappInvalidMessage(formatter)`. It inserts a word joiner (`\u2060`)
  between every two adjacent digits of the national example and changes nothing else: `6 71 23 45 67` renders as the
  string `6 7\u20601 2\u20603 4\u20605 6\u20607` (visible text identical), so no contiguous digit run Telegram could
  detect as a phone number remains. No Telegram markup/`parse_mode` change, no `<a>`/tel link, no new dependency.
- **Validation, storage, tenancy and privacy (TEN-2, TEN-6, SEC-1, SEC-4, PRIV-13, PRIV-19, API-3, DATA-3,
  YAGNI-4):** `OnboardingRules.cleanWhatsapp(value, tenant)` keeps its signature. After trimming, replace runs of
  Unicode whitespace/format characters (`\s`, U+00A0, U+2007, U+2009, U+202F, U+200B, U+2060, U+FEFF) with a single
  plain space (`Regex("[\\s\\u00A0\\u2007\\u2009\\u202F\\u200B\\u2060\\uFEFF]+")`), then parse with
  `tenant.countryCode` as default region: a number without `+` is read in the tenant's country (libphonenumber prefixes
  its calling code) and a `+`-prefixed number is parsed as given, including another country's prefix. Keep mobile
  types only (`MOBILE`, `FIXED_LINE_OR_MOBILE`), `isValidNumber`, and return E.164; blank keeps `WHATSAPP_REQUIRED`;
  an unreadable or non-mobile number returns
  `AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant)))`; a trunk `0` national format
  stays refused (not valid in CM/SN). No schema, DTO or REST change; the draft stays reachable only by its own tenant
  and agent; no personal data (owner numbers, answers, chat ids) enters logs or error messages; test fixtures stay
  synthetic (libphonenumber examples, reserved `6 90 00 00 xx` numbers, `.test` e-mails). No new network call, job,
  configuration key or dependency; the channel-neutral core imports no Telegram type.
- **Standing prototype baseline (DS-5, DOC-3):** Task 1 mirrors the approved PRD-004 prototype delta into
  `docs/prototype/server/telegram-onboarding/onboarding.html` and `README.md` from `origin/bir`
  (`.bir/prd/004-telegram-property-onboarding/prototype/`), copy-only: the nine owner WhatsApp states show the
  national example as plain text and the design note records the U+2060 convention; no CSS/JS/markup/state change, no
  other prototype file.
- **Tests and verification (TDD-1, TDD-2, TDD-4, TDD-8, KISS-5):** every acceptance criterion AC1–AC6 has at least one
  unit, service or webhook integration test named `AC<n> - …`; update existing tests whose expected copy moves from
  the international example to the national word-joined copy while keeping sample entered numbers valid. The merged
  category-first (`#786`) and structured key-facts (`#783`) flows are already in the conversation: new tests starting
  from the transaction follow `category(RESIDENTIAL)` before the type and answer or skip the rooms, bathrooms and area
  prompts, reusing the existing test helpers. Endpoint tests drive the real `POST /telegram/webhook` with MySQL and a
  mocked `TelegramClient`. Focused command:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`;
  final `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo; endpoint tests need local MySQL
  root/no password and GreenMail on 3025, lock `db`); format with
  `mvn -pl modules/ndopify-server antrun:run@ktlint-format` if ktlint complains. No new dependency.

## Review Focus

1. **The example still contains a linkable digit run or an international prefix.** `TenantFormatter.phoneExample()`
   must return `NATIONAL` (`6 71 23 45 67`, `70 123 45 67`), and both `ownerWhatsappPrompt` and
   `whatsappInvalidMessage` must go through the shared helper that puts `\u2060` between every two adjacent digits;
   no `+237`/`+221` and no contiguous run of 5+ digits (with spaces/punctuation) survives in the question or refusal.
   Pinned by the AC1/AC2 copy tests.
2. **The no-example tenant or the blank/required copy regresses.** A blank or unknown country code still yields
   `Numéro WhatsApp du propriétaire :` and `Ce numéro n'est pas un numéro mobile valide.` with no example and no
   exception; the blank answer keeps `WHATSAPP_REQUIRED`; the recap still uses `TenantFormatter.phone` in
   international format. Pinned by the AC1/AC2/AC6 tests.
3. **A formatted valid number still stalls the question.** A national number whose groups are separated by NBSP
   (U+00A0), narrow no-break space (U+202F), word joiner (U+2060) or zero-width space (U+200B) must be read as the
   tenant-country mobile, stored E.164 and advance; letters or a trunk `0` still get the tenant national refusal and
   leave the draft at the question; a `+237` or another country's `+` number stays accepted as given. Pinned by the
   AC2/AC3/AC4 tests.
4. **A path keeps the old example or fails to advance.** The rental conversation, the sale conversation, the recap
   owner edit, the prompt replay after resume and both webhook endpoints must use the shared copy/rules: a valid
   prefix-less or prefixed number advances (photo step, or `Réponse mise à jour.` and updated recap in the edit) and
   stores E.164; an invalid answer keeps the agent at the question and changes nothing. Pinned by the AC1–AC5 service
   and endpoint tests.
5. **Scope or standing-prototype drift.** No production template, endpoint, DTO, migration, flag or copy outside the
   owner WhatsApp question/refusal changes; `docs/prototype/server/telegram-onboarding/{onboarding.html,README.md}`
   mirrors the approved delta only (no `index.html`, CSS or JS change), and the earlier `#793` PRD row keeps its
   wording. Pinned by the review diff and the prototype copy sweep.

---

## File Structure

**Production (under `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/`):**

- `refdata/server/service/TenantFormatter.kt` — `phoneExample()` returns the tenant country's mobile example in
  `NATIONAL` format; KDoc updated; `phone()` unchanged.
- `onboarding/server/conversation/OnboardingCopy.kt` — private `chatPhoneExample(formatter)` inserts `\u2060` between
  adjacent digits of the example; `ownerWhatsappPrompt(formatter)` and `whatsappInvalidMessage(formatter)` use it;
  KDocs updated; example-less and other copy unchanged.
- `onboarding/server/conversation/OnboardingRules.kt` — `cleanWhatsapp(value, tenant)` normalises Unicode
  whitespace/format characters to a plain space before parsing with the tenant's country as default region; KDoc
  updated; parsing, mobile-only check and E.164 output otherwise unchanged.

No production change in `OnboardingConversationService`: its owner prompt, answer, sale branch, prompt replay and
recap edit already go through `OnboardingCopy.ownerWhatsappPrompt(formatter)` and
`OnboardingRules.cleanWhatsapp(text, tenant)`.

**Standing prototype (mirrored copy-only from the approved PRD-004 delta in Task 1):**

- `docs/prototype/server/telegram-onboarding/onboarding.html` — the nine owner WhatsApp states'
  question/refusal example text (`owner-whatsapp`, `owner-whatsapp-required`, `owner-whatsapp-invalid`,
  `owner-whatsapp-other-country`, `owner-whatsapp-other-country-invalid`, `owner-whatsapp-no-prefix`,
  `recap-whatsapp-no-prefix`, `recap-edit-owner-whatsapp`, `recap-edited-owner`) becomes the national example.
- `docs/prototype/server/telegram-onboarding/README.md` — the #818 delta sections of the approved design note.
- `index.html`, `position.html`, `assets/**` — unchanged.

**Tests (under `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/`):**

- `refdata/server/service/TenantFormatterTest.kt` — AC1 national CM/SN example; no-example null cases (renamed).
- `onboarding/server/conversation/OnboardingCopyTest.kt` — AC1/AC2 national word-joined question and refusal, CM and
  SN; no-example copy (AC1/AC2); all-copy catalog updated; historical `#793` AC-named assertions renamed to the #818
  labels.
- `onboarding/server/conversation/OnboardingRulesTest.kt` — AC2 national refusal, AC3 national number with spaces,
  NBSP, narrow no-break spaces and word joiners, AC4 `+` numbers as given, trunk `0` refused, blank required.
- `onboarding/server/service/OnboardingConversationServiceTest.kt` — AC1/AC2 Senegal national question/refusal and
  AC3 SN store/recap; AC3 rental formatted prefix-less number advances to photos; AC4 `+`-prefixed number advances;
  AC5 recap owner edit with national copy, invalid then prefix-less valid updating the recap without creation.
- `onboarding/server/service/OnboardingSaleConversationServiceTest.kt` — AC5 sale national example, refusal,
  prefix-less number stored and sale recap international.
- `onboarding/server/service/OnboardingSaleEditTransactionTest.kt` — AC5 sale owner edit national question/refusal
  and prefix-less valid number returning the updated recap.
- `onboarding/server/endpoint/TelegramOnboardingConversationEndpointTest.kt` — updated CM national copy in the
  existing webhook flow; AC3 narrow no-break space number through `/telegram/webhook`; AC4 `+237` number through
  `/telegram/webhook`.
- `onboarding/server/endpoint/TelegramOnboardingSaleEndpointTest.kt` — updated sale owner national question/refusal
  in the webhook flow (AC5).

No new production file, test resource fixture or database migration is required.

---

### Task 1: Show the national example, rendered non-clickable, and sync the standing prototype

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatter.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatterTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt`
- Modify (standing prototype sync): `docs/prototype/server/telegram-onboarding/onboarding.html`
- Modify (standing prototype sync): `docs/prototype/server/telegram-onboarding/README.md`

**Interfaces:**
- Produces `TenantFormatter.phoneExample(): String?` — the mobile example number of `tenant.countryCode` in
  `NATIONAL` format (`"6 71 23 45 67"` for `CM`, `"70 123 45 67"` for `SN`), or `null` when the country is blank,
  unknown or has no mobile example. The dependency behind it is the bundled libphonenumber metadata (in-process, no
  fake needed).
- Produces `OnboardingCopy.ownerWhatsappPrompt(formatter: TenantFormatter): ChatMessage` and
  `OnboardingCopy.whatsappInvalidMessage(formatter: TenantFormatter): String` — unchanged signatures. With an
  example, the visible text is `… Ex. : <national example>` / `… Exemple : <national example>` and the example's
  returned string carries `\u2060` between every two adjacent digits; without an example the copy is unchanged
  (`Numéro WhatsApp du propriétaire :` / `Ce numéro n'est pas un numéro mobile valide.`).
- Consumes `formatter.phoneExample()`; `PhoneNumberFormat` from libphonenumber.

- [ ] **Step 1: Write the failing `TenantFormatterTest` cases.**

  Replace the `AC1 - phone example is the tenant country's mobile example in international format` test with:

  ```kotlin
  @Test
  fun `AC1 - phone example is the tenant country's mobile example in national format without country code`() {
      assertEquals("6 71 23 45 67", TenantFormatter(tenant).phoneExample())
      assertEquals("70 123 45 67", TenantFormatter(tenant.copy(countryCode = "SN")).phoneExample())
  }
  ```

  Rename the `AC5 - phone example is null when the tenant country has no mobile example` test to
  `phone example is null when the tenant country has no mobile example` and keep its blank, spaces and `ZZ` `assertNull`
  assertions. Keep every existing `phone` test unchanged.

- [ ] **Step 2: Write the failing `OnboardingCopyTest` cases.**

  Replace the `#793` tests `AC5 - owner copy matches the prototype and authored additions`,
  `AC1 - owner WhatsApp question shows the tenant country example`,
  `AC2 - invalid WhatsApp refusal names the tenant country example` and
  `AC5 - WhatsApp question and refusal omit the example without a mobile example` with:

  In `AC5 - owner copy matches the prototype and authored additions`, rename it to
  `owner copy matches the prototype and authored additions` and delete its two WhatsApp assertions (the prompt and
  the refusal); keep every other assertion in that test unchanged. Then add:

  ```kotlin
  @Test
  fun `AC1 - owner WhatsApp question shows the national example with word joiners and no country code`() {
      val question = OnboardingCopy.ownerWhatsappPrompt(formatter).text
      assertEquals(
          "Étape 6 sur 8 · Propriétaire\nNuméro WhatsApp du propriétaire : Ex. : 6 7\u20601 2\u20603 4\u20605 6\u20607",
          question,
      )
      assertEquals(
          "Étape 6 sur 8 · Propriétaire\nNuméro WhatsApp du propriétaire : Ex. : 6 71 23 45 67",
          question.replace("\u2060", ""),
      )
      assertFalse(question.contains("+237"))

      val senegal = tenant.copy(countryCode = "SN")
      val snQuestion = OnboardingCopy.ownerWhatsappPrompt(TenantFormatter(senegal)).text
      assertEquals(
          "Étape 6 sur 8 · Propriétaire\nNuméro WhatsApp du propriétaire : Ex. : 7\u20600 1\u20602\u20603 4\u20605 6\u20607",
          snQuestion,
      )
      assertFalse(snQuestion.contains("+221"))
      assertFalse(snQuestion.contains("+237"))
  }

  @Test
  fun `AC2 - invalid WhatsApp refusal repeats the national example with word joiners`() {
      val refusal = OnboardingCopy.whatsappInvalidMessage(formatter)
      assertEquals(
          "Ce numéro n'est pas un numéro mobile valide. Exemple : 6 7\u20601 2\u20603 4\u20605 6\u20607",
          refusal,
      )
      assertEquals(
          "Ce numéro n'est pas un numéro mobile valide. Exemple : 6 71 23 45 67",
          refusal.replace("\u2060", ""),
      )
      assertFalse(refusal.contains("+237"))

      val senegal = tenant.copy(countryCode = "SN")
      val snRefusal = OnboardingCopy.whatsappInvalidMessage(TenantFormatter(senegal))
      assertEquals(
          "Ce numéro n'est pas un numéro mobile valide. Exemple : 7\u20600 1\u20602\u20603 4\u20605 6\u20607",
          snRefusal,
      )
      assertFalse(snRefusal.contains("+221"))
      assertFalse(snRefusal.contains("+237"))
  }

  @Test
  fun `AC1 and AC2 - WhatsApp question and refusal omit the example without a mobile example`() {
      for (tenant in listOf(tenant.copy(countryCode = ""), tenant.copy(countryCode = "ZZ"))) {
          val formatter = TenantFormatter(tenant)
          assertEquals(
              "Étape 6 sur 8 · Propriétaire\nNuméro WhatsApp du propriétaire :",
              OnboardingCopy.ownerWhatsappPrompt(formatter).text,
          )
          assertEquals(
              "Ce numéro n'est pas un numéro mobile valide.",
              OnboardingCopy.whatsappInvalidMessage(formatter),
          )
      }
  }
  ```

  Update the all-copy catalog helper (`allCopy()`) wherever it added `OnboardingCopy.ownerWhatsappPrompt(formatter)`
  or `OnboardingCopy.whatsappInvalidMessage(formatter)` — those calls produce the new strings automatically, so the
  helper itself needs no change unless it also listed the old literal strings.

- [ ] **Step 3: Run the focused tests and expect FAIL.**

  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TenantFormatterTest,OnboardingCopyTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: FAIL on the new assertions (actual international examples `+237 6 71 23 45 67` / `+221 70 123 45 67`).

- [ ] **Step 4: Implement the national example in `TenantFormatter.phoneExample()`.**

  Change the format call to `PhoneNumberFormat.NATIONAL` and update the KDoc to: "The mobile example number of the
  tenant's `countryCode` in the national format, without its country code (ex: `6 71 23 45 67`); from libphonenumber's
  metadata; null when the country is blank, unknown or has no mobile example." Keep the blank/supported-region/mobile
  example checks unchanged and `phone(number)` untouched.

- [ ] **Step 5: Implement the non-clickable example rendering in `OnboardingCopy`.**

  Add one private helper in `OnboardingCopy` beside the WhatsApp copy:

  ```kotlin
  /**
   * The tenant country's mobile example formatted for chat copy: national format with a word joiner (U+2060) between
   * every two adjacent digits, so Telegram does not detect a phone number and make the example a tappable call link.
   * Null when the tenant country has no mobile example.
   */
  private fun chatPhoneExample(formatter: TenantFormatter): String? =
      formatter.phoneExample()?.let { example ->
          buildString {
              example.forEachIndexed { index, char ->
                  append(char)
                  if (char.isDigit() && example.getOrNull(index + 1)?.isDigit() == true) append('\u2060')
              }
          }
      }
  ```

  In `whatsappInvalidMessage(formatter)` and `ownerWhatsappPrompt(formatter)` replace `formatter.phoneExample()` with
  `chatPhoneExample(formatter)`; keep the example-less bodies and all other copy identical. Update both KDocs to the
  national copy: `Numéro WhatsApp du propriétaire : Ex. : 6 71 23 45 67` and
  `Ce numéro n'est pas un numéro mobile valide. Exemple : 6 71 23 45 67`, noting the U+2060 separators and the
  national format.

- [ ] **Step 6: Run the focused tests and expect PASS.**

  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TenantFormatterTest,OnboardingCopyTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: PASS.

- [ ] **Step 7: Sync the standing prototype from the approved PRD-004 prototype delta.**

  ```bash
  git fetch origin bir
  git show origin/bir:.bir/prd/004-telegram-property-onboarding/prototype/onboarding.html > docs/prototype/server/telegram-onboarding/onboarding.html
  git show origin/bir:.bir/prd/004-telegram-property-onboarding/prototype/README.md > docs/prototype/server/telegram-onboarding/README.md
  git diff --stat -- docs/prototype/server/telegram-onboarding/
  ```

  Expected: only `onboarding.html` and `README.md` changed; no `index.html`, `position.html`, CSS or JS. Check
  `grep -c '+237&nbsp;6&nbsp;71' docs/prototype/server/telegram-onboarding/onboarding.html` prints `0` and
  `grep -c 'Ex. : 6&nbsp;71&nbsp;23&nbsp;45&nbsp;67' docs/prototype/server/telegram-onboarding/onboarding.html` prints
  `7`; the SN question/refusal show `70&nbsp;123&nbsp;45&nbsp;67` without `+221`.

- [ ] **Step 8: Run the format check and commit.**

  Run `mvn -pl modules/ndopify-server antrun:run@ktlint-format` if ktlint complains; then:

  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatter.kt \
    modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/service/TenantFormatterTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt \
    docs/prototype/server/telegram-onboarding/onboarding.html docs/prototype/server/telegram-onboarding/README.md
  git commit -m "feat(server): show the tenant country's national WhatsApp example"
  ```

---

### Task 2: Normalise WhatsApp separators and keep the prefix-less and as-given validation

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingRules.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingRulesTest.kt`

**Interfaces:**
- Produces `OnboardingRules.cleanWhatsapp(value: String?, tenant: TenantEntity): AnswerResult<String>` — unchanged
  signature; normalises runs of Unicode whitespace/format characters to a plain space; parses a number without `+`
  in the tenant's `countryCode` (calling code prefixed) and a `+`-prefixed number as given; mobile types only;
  returns E.164; blank → `WHATSAPP_REQUIRED`; invalid/non-mobile →
  `AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant)))`.
- Consumes `OnboardingCopy.whatsappInvalidMessage(formatter)` (Task 1), `OnboardingCopy.WHATSAPP_REQUIRED`,
  `TenantFormatter`.

- [ ] **Step 1: Write the failing `OnboardingRulesTest` cases.**

  Replace the `#793` tests `AC5 - names, e-mail and WhatsApp are validated and normalised` (WhatsApp assertions only;
  keep the name/e-mail assertions), `AC3 - WhatsApp without country code is read in the tenant country and stored E164`
  and `AC2 - invalid WhatsApp refusal names the tenant country example` with:

  ```kotlin
  @Test
  fun `AC2 - invalid WhatsApp refusal names the tenant national example`() {
      assertEquals(
          "Ce numéro n'est pas un numéro mobile valide. Exemple : 6 7\u20601 2\u20603 4\u20605 6\u20607",
          OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant)),
      )
      assertEquals(
          AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant))),
          OnboardingRules.cleanWhatsapp("6 90", tenant),
      )
      assertEquals(
          AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant))),
          OnboardingRules.cleanWhatsapp("abc", tenant),
      )
      assertEquals(
          AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant))),
          OnboardingRules.cleanWhatsapp("06 90 00 00 42", tenant),
      )

      val senegal = tenant.copy(countryCode = "SN")
      val expected = OnboardingCopy.whatsappInvalidMessage(TenantFormatter(senegal))
      assertEquals(
          "Ce numéro n'est pas un numéro mobile valide. Exemple : 7\u20600 1\u20602\u20603 4\u20605 6\u20607",
          expected,
      )
      assertFalse(expected.contains("+237"))
      assertEquals(AnswerResult.Invalid(expected), OnboardingRules.cleanWhatsapp("abc", senegal))
      assertEquals(AnswerResult.Invalid(expected), OnboardingRules.cleanWhatsapp("6 90", senegal))

      val noExample = tenant.copy(countryCode = "")
      assertEquals(
          AnswerResult.Invalid("Ce numéro n'est pas un numéro mobile valide."),
          OnboardingRules.cleanWhatsapp("abc", noExample),
      )
  }

  @Test
  fun `AC3 - a national number is prefixed with the tenant country code, stored E164 and accepted with unicode spaces`() {
      assertEquals(AnswerResult.Valid("+237690000042"), OnboardingRules.cleanWhatsapp("6 90 00 00 42", tenant))
      assertEquals(AnswerResult.Valid("+237690000042"), OnboardingRules.cleanWhatsapp("690000042", tenant))
      assertEquals(
          AnswerResult.Valid("+237690000042"),
          OnboardingRules.cleanWhatsapp("6\u00A090\u00A000\u00A000\u00A042", tenant),
      )
      assertEquals(
          AnswerResult.Valid("+237690000042"),
          OnboardingRules.cleanWhatsapp("6\u202F90\u202F00\u202F00\u202F42", tenant),
      )
      assertEquals(
          AnswerResult.Valid("+237690000042"),
          OnboardingRules.cleanWhatsapp("6\u206090\u206000\u206000\u206042", tenant),
      )
      assertEquals(
          AnswerResult.Valid("+237671234567"),
          OnboardingRules.cleanWhatsapp("6 7\u20601 2\u20603 4\u20605 6\u20607", tenant),
      )
      assertEquals(
          AnswerResult.Invalid("Ce champ est obligatoire. Envoyez le numéro WhatsApp du propriétaire."),
          OnboardingRules.cleanWhatsapp("   ", tenant),
      )
      assertEquals(
          AnswerResult.Invalid("Ce champ est obligatoire. Envoyez le numéro WhatsApp du propriétaire."),
          OnboardingRules.cleanWhatsapp(null, tenant),
      )
      assertEquals(
          AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant))),
          OnboardingRules.cleanWhatsapp("2 22 00 00 00", tenant),
      )

      val senegal = tenant.copy(countryCode = "SN")
      assertEquals(AnswerResult.Valid("+221701234567"), OnboardingRules.cleanWhatsapp("70 123 45 67", senegal))
      assertEquals(
          AnswerResult.Valid("+221701234567"),
          OnboardingRules.cleanWhatsapp("70\u202F123\u202F45\u202F67", senegal),
      )
      assertEquals(
          AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(senegal))),
          OnboardingRules.cleanWhatsapp("6 90", senegal),
      )
  }

  @Test
  fun `AC4 - a plus-prefixed number is accepted as given and stored E164`() {
      assertEquals(AnswerResult.Valid("+237690000042"), OnboardingRules.cleanWhatsapp("+237 6 90 00 00 42", tenant))
      assertEquals(
          AnswerResult.Valid("+237690000042"),
          OnboardingRules.cleanWhatsapp("+237 6 90 00 00 42", tenant.copy(countryCode = "SN")),
      )
      assertEquals(AnswerResult.Valid("+221701234567"), OnboardingRules.cleanWhatsapp("+221 70 123 45 67", tenant))
      assertEquals(
          AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant))),
          OnboardingRules.cleanWhatsapp("+237 6 90", tenant),
      )
  }
  ```

  In the existing `AC5 - names, e-mail and WhatsApp are validated and normalised` test replace the two old
  `+237 6 71 23 45 67` refusal assertions with
  `OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant))`; keep the `+237 6 90 00 00 42` / `690000042`
  accepted assertions and the blank/null required assertions.

- [ ] **Step 2: Run the focused test and expect FAIL.**

  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingRulesTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: FAIL — the narrow no-break space and word joiner cases are refused (libphonenumber throws
  `NumberParseException`) and the refusal copy assertions carry the old international example.

- [ ] **Step 3: Implement the separator normalisation in `OnboardingRules.cleanWhatsapp`.**

  Add a private regex beside the other regexes:

  ```kotlin
  private val PHONE_SEPARATORS = Regex("[\\s\\u00A0\\u2007\\u2009\\u202F\\u200B\\u2060\\uFEFF]+")
  ```

  In `cleanWhatsapp`, after the empty-answer check, build `val normalized = trimmed.replace(PHONE_SEPARATORS, " ")`
  and call `util.parse(normalized, region)`. Keep the rest (throw → refusal via
  `OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant))`, mobile type check, `isValidNumber`, E.164
  formatting). Update the KDoc: a number without `+` is read in the tenant's country (its calling code prefixed) and a
  `+`-prefixed number as given; Unicode whitespace/format separators are normalised to a space; mobile numbers only
  as E.164; the refusal names the tenant country's national example (or omits it when none exists).

- [ ] **Step 4: Run the focused tests and expect PASS, then commit.**

  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingRulesTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: PASS. Format if ktlint complains, then:

  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingRules.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingRulesTest.kt
  git commit -m "feat(server): normalise WhatsApp separators and read national numbers in the tenant country"
  ```

---

### Task 3: Prove the rental, sale, recap-edit and webhook paths advance with the national copy

**Files:**
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingSaleConversationServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingSaleEditTransactionTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingConversationEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingSaleEndpointTest.kt`

**Interfaces:**
- Consumes the existing `OnboardingConversationService`, `OnboardingCopy.ownerWhatsappPrompt(formatter)`,
  `OnboardingCopy.whatsappInvalidMessage(formatter)`, `OnboardingRules.cleanWhatsapp`, `TenantFormatter.phoneExample()`
  and the existing endpoint test helpers (`/telegram/webhook`, MySQL fixture, mocked `TelegramClient`,
  `toOwnerFirstName()`, `toSalePrice()`, `toSaleOwner()`).
- No production interface change is expected; if a failing test exposes a path still calling fixed copy, fix it in
  `OnboardingCopy` only.

- [ ] **Step 1: Update the existing tests whose expected example copy changes.**

  Under `modules/ndopify-server/src/test`, replace every expectation of the international example
  (`Ex. : +237 6 71 23 45 67`, `Exemple : +237 6 71 23 45 67`, `Ex. : +221 70 123 45 67`,
  `Exemple : +221 70 123 45 67`) with the national word-joined copy from Task 1. The touched existing tests are:
  - `OnboardingConversationServiceTest`: `AC5 - blank and invalid answers re-ask`,
    `AC1 - a Senegal tenant's WhatsApp question and refusal name the Senegal example` (rename to
    `AC1 and AC2 - a Senegal tenant's WhatsApp question and refusal show the national example`),
    `AC4 - editing the owner WhatsApp from the recap keeps the tenant-aware question, refusal and prefix-less reading`
    (rename to `AC5 - editing the owner WhatsApp from the recap shows the national example and accepts a prefix-less number`).
  - `OnboardingSaleConversationServiceTest`: `AC3 - the sale owner WhatsApp accepts a number without country code and shows the tenant example`
    (rename to `AC5 - the sale owner WhatsApp shows the national example and accepts a number without country code`).
  - `OnboardingSaleEditTransactionTest`: `AC4 - editing the sale owner WhatsApp accepts a number without country code`
    (rename to `AC5 - editing the sale owner WhatsApp accepts a number without country code`).
  - `TelegramOnboardingConversationEndpointTest`: `AC5 and AC6 - owner fields validate and normalize, recap lists every answer with attestation`
    (its WhatsApp question/refusal expectations become the national CM strings; keep sending `6 90 00 00 42` and
    asserting `+237690000042` and recap `Numéro WhatsApp : +237 6 90 00 00 42`).
  - `TelegramOnboardingSaleEndpointTest`: `AC1 - the sale owner WhatsApp question and refusal use the tenant country example`
    (rename to `AC5 - the sale owner WhatsApp question and refusal use the national example`; expectations become the
    national CM strings; keep `6 90 00 01 18` accepted and `+237690000118`).

- [ ] **Step 2: Add the AC1–AC5 conversation tests.**

  - `OnboardingConversationServiceTest`:
    - In the renamed Senegal test, also assert the national SN refusal
      `Ce numéro n'est pas un numéro mobile valide. Exemple : 7\u20600 1\u20602\u20603 4\u20605 6\u20607`, then send
      `70 123 45 67`, expect `+221701234567` stored, `PHOTOS` step and the recap showing
      `Numéro WhatsApp : +221 70 123 45 67` (AC1, AC2, AC3).
    - Add `AC3 - a rental number with narrow no-break spaces is accepted without prefix, stored and advances`: start
      from a draft at `OWNER_EMAIL` (existing helper), send the owner e-mail, send
      `"6\u202F90\u202F00\u202F00\u202F42"`, expect `+237690000042` stored, the optional photo prompt (`PHOTOS`
      step), then skip photos and assert the recap contains `Numéro WhatsApp : +237 6 90 00 00 42` (AC3).
    - Add `AC4 - a plus-prefixed rental number is accepted as given and advances`: draft at `OWNER_EMAIL`, send the
      owner e-mail, send `"+237 6 90 00 00 45"`, expect `+237690000045` stored and `PHOTOS` step with the photo prompt
      (AC4).
    - In the renamed recap owner-edit test, assert the national question and refusal (CM word-joined strings), send
      `6 90 00 00 43` without prefix, expect `Réponse mise à jour.`, the updated recap containing
      `Numéro WhatsApp : +237 6 90 00 00 43`, and `verifyNoInteractions(creationService)` (AC5).
  - `OnboardingSaleConversationServiceTest`:
    - In the renamed sale owner test, assert `OnboardingCopy.ownerWhatsappPrompt(formatter)` (national copy), send
      `abc` and assert the national refusal, send `6 90 00 01 17` without prefix, expect `+237690000117` stored and
      `PHOTOS` step; skip photos and assert the sale recap contains `Numéro WhatsApp : +237 6 90 00 01 17` (AC5).
  - `OnboardingSaleEditTransactionTest`:
    - In the renamed sale owner-edit test, assert the national question, send `abc` and assert the national refusal,
      send `6 90 00 01 18` without prefix, expect the updated recap with `Numéro WhatsApp : +237 6 90 00 01 18`,
      `Transaction : Vente` kept and no creation (AC5).
  - `TelegramOnboardingConversationEndpointTest`:
    - Add `AC3 - a WhatsApp number formatted with narrow no-break spaces advances through the webhook`: walk the
      existing `toOwnerFirstName()` helper flow (or the current category-first walk) to the owner e-mail, send
      `"6\u202F90\u202F00\u202F00\u202F42"`, assert the photo prompt text and the draft's
      `ownerWhatsapp == "+237690000042"` (AC3).
    - Add `AC4 - a plus-prefixed WhatsApp number advances through the webhook`: same walk, send
      `"+237 6 90 00 00 42"`, assert the photo prompt and `ownerWhatsapp == "+237690000042"` (AC4).
  - `TelegramOnboardingSaleEndpointTest`:
    - Keep/extend the renamed sale owner webhook test to assert the national question and refusal and the prefix-less
      accepted number `6 90 00 01 18` → `+237690000118` and sale recap constant (AC5).

- [ ] **Step 3: Run the focused service and endpoint tests and expect PASS** (needs local MySQL root/no password and
  GreenMail on port 3025; lock `db`):

  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingConversationServiceTest,OnboardingSaleConversationServiceTest,OnboardingSaleEditTransactionTest,TelegramOnboardingConversationEndpointTest,TelegramOnboardingSaleEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`

- [ ] **Step 4: Run the full verification.**

  `mvn -pl modules/ndopify-server -am verify` (ktlint + all tests + JaCoCo coverage gate); run
  `mvn -pl modules/ndopify-server antrun:run@ktlint-format` if formatting complains. Confirm no production template,
  migration, PRD file, `AGENTS.md` or unrelated prototype changed.

- [ ] **Step 5: Commit.**

  ```bash
  git add modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationServiceTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingSaleConversationServiceTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingSaleEditTransactionTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingConversationEndpointTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingSaleEndpointTest.kt
  git commit -m "test(server): cover the national WhatsApp example and prefix-less flow"
  ```

---

## QA

```yaml
- ac: AC1
  type: manual
  title: "Owner WhatsApp question shows the national example without a country code and is not a call link"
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
    - "Send the e-mail \"qa.818-ac1@exemple.test\"."
    - "Read the bot's owner WhatsApp question."
  expect:
    - "The bot sends \"Étape 6 sur 8 · Propriétaire\" and \"Numéro WhatsApp du propriétaire : Ex. : 6 71 23 45 67\" for the Cameroonian TEST tenant."
    - "The example has no country code: no \"+\" and no \"+237\" appears in the message."
    - "The example is plain text and not a tappable phone/call link: tapping it opens no call/dialer screen and long-pressing it offers no call or phone-number action."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with owner-whatsapp (CM) and owner-whatsapp-other-country (a Senegal tenant shows 70 123 45 67, no +221); a tenant country without a mobile example shows Numéro WhatsApp du propriétaire : without an example."
- ac: AC2
  type: manual
  title: "Invalid WhatsApp number is refused with the national example and the agent stays at the question"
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
    - "Send the e-mail \"qa.818-ac2@exemple.test\"."
    - "On the owner WhatsApp question, send \"abc\"."
    - "Then send \"6 90\"."
    - "Then send a single space \" \" as the answer."
    - "Then send a valid mobile number without prefix, \"6 90 00 00 42\", to continue."
  expect:
    - "After \"abc\", the bot replies \"Ce numéro n'est pas un numéro mobile valide. Exemple : 6 71 23 45 67\" with no country code and no clickable phone link on the example."
    - "After \"6 90\", the same refusal is sent again; the draft stays on the owner WhatsApp question and nothing advances."
    - "After the single space, the bot replies \"Ce champ est obligatoire. Envoyez le numéro WhatsApp du propriétaire.\" and the draft stays on the owner WhatsApp question."
    - "The valid number \"6 90 00 00 42\" advances to the optional photo question."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with owner-whatsapp-invalid, owner-whatsapp-required and owner-whatsapp-other-country-invalid (a Senegal tenant shows the refusal with 70 123 45 67); a tenant country without a mobile example shows Ce numéro n'est pas un numéro mobile valide. without an example."
- ac: AC3
  type: manual
  title: "A number without + and its country code is accepted, stored and advances the flow"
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
    - "Send the e-mail \"qa.818-ac3@exemple.test\"."
    - "On the owner WhatsApp question, send \"6 90 00 00 42\" without the +237 prefix."
    - "On the optional photo question, tap \"Passer\"."
    - "Read the recap and the attestation."
  expect:
    - "The bot accepts \"6 90 00 00 42\" and sends the optional photo question \"Étape 7 sur 8 · Photos (optionnel)\"; the conversation does not stay at the WhatsApp question."
    - "The recap shows \"Numéro WhatsApp : +237 6 90 00 00 42\" in international format."
    - "The recap is followed by the attestation with \"Confirmer\" and \"Modifier\"; no \"Mandat créé.\" message appears before \"Confirmer\"."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with owner-whatsapp-no-prefix and recap-whatsapp-no-prefix. A number whose groups are separated by narrow no-break spaces, or the Senegal tenant's 70 123 45 67 → +221701234567, is accepted the same way (covered by tests)."
- ac: AC4
  type: manual
  title: "A number with + and its country code is accepted as given and advances"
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
    - "Send the e-mail \"qa.818-ac4@exemple.test\"."
    - "On the owner WhatsApp question, send \"+237 6 90 00 00 42\" with the +237 prefix."
    - "On the optional photo question, tap \"Passer\"."
    - "Read the recap."
  expect:
    - "The bot accepts \"+237 6 90 00 00 42\" as given and sends the optional photo question; the conversation does not stay at the WhatsApp question."
    - "The recap shows \"Numéro WhatsApp : +237 6 90 00 00 42\" in international format."
    - "No \"Mandat créé.\" message appears before \"Confirmer\"."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with photos (the +237-prefixed number typed → photo prompt) and recap-whatsapp-no-prefix (international recap). A valid mobile number of another country with its + prefix is accepted as given too (covered by tests)."
- ac: AC5
  type: manual
  title: "The sale conversation and the recap owner edit advance on a valid number and re-ask on an invalid one"
  as: new-agent
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /annuler first to discard any draft from an earlier run (ignore the reply if there is none)."
    - "Send /ajouter."
    - "Tap \"Vente\"."
    - "On the category question, tap \"Résidentiel\"."
    - "On the type question, tap \"Maison\"."
    - "On the city question, tap \"Autre ville\"."
    - "On the city list, send \"Douala\"."
    - "On the neighbourhood question, send \"Bonapriso\" and tap \"Bonapriso\"."
    - "On the rooms question \"Combien de pièces ?\", tap \"Passer\"."
    - "On the bathrooms question \"Combien de salles de bain ?\", tap \"Passer\"."
    - "On the area question \"Quelle est la surface ? (en m²)\", tap \"Passer\"."
    - "Send \"45M FCFA\" for the sale price."
    - "Send the owner's first name \"Test\"."
    - "Send the last name \"QA\"."
    - "Send the e-mail \"qa.818-ac5@exemple.test\"."
    - "On the owner WhatsApp question, send \"6 90 00 01 18\" without prefix."
    - "On the optional photo question, tap \"Passer\"."
    - "Read the sale recap."
    - "Tap \"Modifier\", then tap \"Propriétaire\"."
    - "Send the first name \"Test\"."
    - "Send the last name \"QA\"."
    - "Send the e-mail \"qa.818-ac5@exemple.test\"."
    - "On the owner WhatsApp question, send \"abc\"."
    - "Then send \"6 90 00 01 19\" without prefix."
    - "Read the bot's messages."
  expect:
    - "The sale owner WhatsApp question shows \"Numéro WhatsApp du propriétaire : Ex. : 6 71 23 45 67\" and after \"abc\" the bot replies \"Ce numéro n'est pas un numéro mobile valide. Exemple : 6 71 23 45 67\" and stays on the question."
    - "The sale conversation accepts \"6 90 00 01 18\" without prefix, advances to the optional photo question and the sale recap shows \"Numéro WhatsApp : +237 6 90 00 01 18\" in international format."
    - "In the owner edit, the valid prefix-less \"6 90 00 01 19\" sends \"Réponse mise à jour.\" followed by the updated recap showing \"Numéro WhatsApp : +237 6 90 00 01 19\"."
    - "No \"Mandat créé.\" message appears before \"Confirmer\"."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with owner-whatsapp-invalid, recap-edit-owner-whatsapp, recap-edited-owner and recap-sale; the sale shares the owner question/refusal bubbles and its recap shows the international number."
- ac: AC6
  type: covered
  title: "The recap keeps the international format and the rest of the owner block and conversation is unchanged"
  note: "The recap's international display, the unchanged owner copy, the mobile-only rule and the E.164 storage are pure formatter/copy/rule logic pinned by the AC6 tests (TenantFormatterTest, OnboardingCopyTest, OnboardingRulesTest, service and webhook tests); the AC3 and AC5 manual walks already read the recap on TEST, so a separate TEST check adds nothing."
```
