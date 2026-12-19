# Server enter key facts as structured questions in chat onboarding (#783) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #783 · **Epic:** #748 (PRD-004) · **Blocked by:** #749

**Goal:** Replace the single free-text key-facts question of the Telegram onboarding with three structured questions —
rooms and bathrooms chosen from inline buttons, area typed as the value alone in m² — each independently optional and
editable, storing the same draft, mandate and draft-listing fields as `#749`.

**Architecture:** `modules/ndopify-server` only, extending the channel-neutral `onboarding` domain delivered by `#749`.
`OnboardingStep.FACTS` stays the rooms question (so existing `FACTS` drafts resume there) and two new steps
(`FACTS_BATHROOMS`, `FACTS_AREA`) complete the key facts; `OnboardingFactsParser` is deleted and replaced by
`OnboardingAreaParser`; `OnboardingCopy` gains the three prompts, the invalid-area refusal and the edit confirmation
approved in the prototype delta. No DTO, REST endpoint, schema migration, web app, PRD `README.md` or PRD index change.
The approved prototype is mirrored verbatim in the server's standing prototype (`docs/prototype/server/telegram-onboarding/`).

**Tech Stack:** Kotlin 2.3, Spring Boot 4, JPA/Hibernate multi-tenancy, MySQL/Flyway, JUnit 5 + `kotlin.test`,
`mockito-kotlin`, `MockitoBean`/`MockitoSpyBean`, Maven with ktlint and JaCoCo.

**Spec:** [story #783](https://github.com/wutsi/ndopify-mono/issues/783) — its enriched body (acceptance criteria
AC1–AC6, risks and assumptions) is the design artifact. `UI: yes` comes from
[PRD-004](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/004-telegram-property-onboarding/README.md)
(status `ready`, Prototype column set). The approved prototype and its approved key-facts delta are
[`docs/prd/004-telegram-property-onboarding/prototype/onboarding.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/004-telegram-property-onboarding/prototype/onboarding.html)
with its design note
[`docs/prd/004-telegram-property-onboarding/prototype/README.md`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/004-telegram-property-onboarding/prototype/README.md),
the hub
[`docs/prd/004-telegram-property-onboarding/prototype/index.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/004-telegram-property-onboarding/prototype/index.html)
and the PRD §9 row `Prototype delta, #783`. The delta replaces `facts` with the rooms prompt, adds
`facts-bathrooms`, `facts-bathrooms-skipped`, `facts-area`, `facts-area-bathrooms-skipped`, `facts-area-skipped`,
`facts-area-invalid`, `recap-five-plus`, `recap-edit-facts-rooms`, `recap-edit-facts-bathrooms`,
`recap-edit-facts-area` and `recap-edited-facts`, and updates `facts-skipped`, `rent`, `resumed`, `expired`,
`recap-modify`, the state index and the hub. Follow the approved prototype's French strings verbatim for the three
prompts, the buttons, the recap labels and the invalid-area and edit copy. The previous slice's plan is the baseline
for the created interfaces:
[`749-server-onboard-an-existing-rental-property-mandate-from-the.md`](749-server-onboard-an-existing-rental-property-mandate-from-the.md).

## Global Constraints

- **Scope and module rules (BIND-1, SOC-1, SOC-3, SOC-4, KISS-1, YAGNI-1, YAGNI-2, DOC-2, DOC-3):**
  `modules/ndopify-server` only (the `onboarding` domain and its tests) plus the verbatim standing-prototype mirror
  `docs/prototype/server/telegram-onboarding/`; no `ndopify-dto`, REST endpoint, schema migration, web app, e-mail
  template, PRD `README.md`, PRD index, `AGENTS.md`, `pom.xml` or CLI change; never narrate the feature in `AGENTS.md`.
  Follow [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and
  [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md):
  UI copy is French, code/comments/KDoc/tests are English; `kotlin.test` assertions and `mockito-kotlin` mocks;
  tests mirror the main package. The conversation flow crosses no REST contract boundary, so no new `ErrorCode` or
  `WutsiException` is invented.
- **Approved prototype is the baseline (DS-4, DS-5, WEB-5, DRY-1, KISS-5):** port the approved prototype delta's copy
  and states into the existing central `OnboardingCopy`; no screen is designed again and no new prototype state is
  invented. Mirror `docs/prd/004-telegram-property-onboarding/prototype/` verbatim into
  `docs/prototype/server/telegram-onboarding/` (never served; `docs/prototype/server/mail/` untouched). All user-visible
  strings live once in `OnboardingCopy`; no hard-coded currency, date or phone format in the new logic.
- **Key-facts flow and copy (KISS-1, KISS-5, DRY-1, YAGNI-1):** the three prompts share the existing meta line
  `Étape 3 sur 6 · Informations clés (optionnel)` (`OnboardingCopy.FACTS_META`) in the server slice. The room buttons
  are exactly `1`, `2`, `3`, `4`, `5 et +`, `Passer`, matching `OfferPropertyRules.ROOMS` (`1`, `2`, `3`, `4`, `5+`);
  `5 et +` is stored as `"5+"`, 1–4 as `"1"`–`"4"`. The bathroom buttons are exactly `1`, `2`, `3`, `4`, `Passer`
  (no `5 et +` bucket). The area prompt is `Quelle est la surface ? (en m²)` with a single `Passer` button; the agent
  types the value alone, m² is stored as a positive integer and shown only in the prompt and recap. Each question is
  asked for every property type and is independently optional; `Passer` leaves that fact empty and advances. The recap
  keeps the existing `Pièces`, `Salles de bain`, `Surface : N m²` lines, shows the chosen room label
  (`Pièces : 5 et +` for the stored `"5+"`), and keeps `Informations clés : Non renseignées` when all three are empty.
  Authored approved copy: `Indiquez une surface en m², par exemple 120.` and `Informations clés mises à jour.`.
- **Persistence, legacy drafts and creation (DATA-1, DATA-2, DATA-3, API-3, YAGNI-4, TDD-1, TDD-2, TDD-8):** no schema
  migration: `T_ONBOARDING_DRAFT` already has `rooms VARCHAR(10)`, `bathrooms INT`, `area INT`. Keep
  `OnboardingStep.FACTS` as the rooms question and add `FACTS_BATHROOMS` and `FACTS_AREA`, so existing `FACTS` drafts
  resume at the rooms question without a rename or failure; never edit an existing migration. Delete
  `OnboardingFactsParser` and its test. Creation is unchanged and atomic; `draft.rooms` (`"5+"` included) goes to the
  mandate, `draft.bathrooms` to `ListingService.createForOnboarded`, `draft.area` to the mandate; existing
  `ListingService.count` maps `"5+"` to 5 and the contract keeps `5 chambres et +`. Every acceptance criterion has a
  test named `AC<n> - …` at its level (unit for copy, parser and state machine; webhook + MySQL integration for the
  observable conversation, legacy draft and creation).
- **Channel-neutral core and validation (SOC-1, SEC-1, DRY-1, TDD-8):** package
  `com.wutsi.ndopify.onboarding.server` (domain, dao, conversation, service, job) must not import
  `com.wutsi.ndopify.platform.telegram.*`; only `onboarding.server.telegram` does. The core accepts text or semantic
  action strings and returns `ChatReply` of `ChatMessage`/`ChatButton`; new actions are plain strings in
  `OnboardingActions`. Typed replies to the rooms or bathrooms buttons re-ask the current prompt without storing
  anything; an invalid area is refused with `OnboardingCopy.AREA_INVALID` and leaves the draft at the area question;
  stale/forged actions belonging to another step re-ask or are ignored without changing stored answers.
- **Edit path (KISS-1, DRY-1, TDD-2):** `Modifier` → `Informations clés` (`OnboardingEdit.FACTS`, callback key
  `edit:facts`) re-walks rooms, then bathrooms, then area; a new choice or valid area replaces that answer, `Passer`
  keeps the existing answer, and after the area question (or skipping it) the bot sends
  `Informations clés mises à jour.` followed by the updated recap, attestation and `Confirmer` / `Modifier` buttons.
  Nothing is created before `Confirmer`; `OnboardingEdit.FACTS` and the picker labels stay unchanged.
- **Tenant context, privacy and operations (TEN-1, TEN-2, TEN-6, SEC-4, PRIV-13, PRIV-19, OPS-4, OPS-14, OPS-18):**
  every webhook turn keeps resolving the linked chat to tenant/agent, setting `TenantContext`, reopening the session
  and clearing the context in `finally`; a draft stays reachable only by its own tenant and agent. Inputs are validated
  at the conversation boundary; outputs are French text; owner names, e-mail, WhatsApp, answers, message text and chat
  ids never enter logs or error messages (logs carry actions and outcomes only). Fixtures and tests use synthetic
  `.test` people. No new network call, job, configuration key or dependency; existing timeouts and failure replies
  stay unchanged.
- **Verification:** focused
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`;
  final `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo; endpoint tests need local MySQL
  root/no password and GreenMail on 3025, lock `db`). Format with
  `mvn -pl modules/ndopify-server antrun:run@ktlint-format`.

## Review Focus

1. **An existing `OnboardingStep.FACTS` draft fails or loses its place.** A persisted row with `step = 'FACTS'` must
   read back as `FACTS` and resume at the rooms prompt; no rename of the stored value and no migration is needed. A
   typed answer or wrong-step action at `FACTS`/`FACTS_BATHROOMS`/`FACTS_AREA` must re-ask or stay put without saving.
2. **`5 et +` is stored or displayed wrong.** The stored room value for the last choice is `"5+"`; the recap shows
   `Pièces : 5 et +` (not `5+`); 1–4 stay `"1"`–`"4"` with unchanged labels; the mandate keeps `"5+"`, the draft
   listing has `rooms = 5` and the contract label is unchanged; bathrooms never offer a `5 et +` bucket.
3. **The area parser is too permissive or too strict.** It accepts whole positive values with optional spaces or
   thousands separators (including NBSP/NNBSP, `.`, `,`, `'` groups of three) and an optional trailing `m²`/`m2`
   stripped; it refuses `0`, negatives, fractions, letters and values outside the `Int` range with the exact
   `Indiquez une surface en m², par exemple 120.` message and stores nothing; the stored value is the integer only.
4. **The key-facts edit contradicts the new rules.** `Passer` during an edit keeps the existing answer (the old test
   expected it cleared); a new answer replaces that fact; after the area question (answered or skipped) the bot sends
   `Informations clés mises à jour.` then the updated recap, attestation and buttons, with nothing created before
   `Confirmer`; the existing `#749` edit flow (rent, city, owner, etc.) is not regressed.
5. **Copy, step meta or neutrality drifts from the approved prototype and story.** All three prompts carry
   `Étape 3 sur 6 · Informations clés (optionnel)` and the exact French strings/buttons approved in the prototype
   delta; no `Combien de pièces, de salles de bain…` free-text copy or `OnboardingFactsParser` remains; the
   channel-neutral core imports no Telegram type; the standing-prototype mirror matches the PRD prototype verbatim.

---

## File Structure

**Production (under `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/`):**

- `onboarding/server/domain/OnboardingStep.kt` — keeps `FACTS` as the rooms question, adds `FACTS_BATHROOMS` and
  `FACTS_AREA`.
- `onboarding/server/conversation/OnboardingActions.kt` — room/bathroom semantic actions; `SKIP` reused for `Passer`.
- `onboarding/server/conversation/OnboardingRules.kt` — `ROOM_CHOICES`, `BATHROOM_CHOICES`, `roomsLabel`, KDoc.
- `onboarding/server/conversation/OnboardingAreaParser.kt` — new area parser replacing `OnboardingFactsParser.kt`
  (deleted).
- `onboarding/server/conversation/OnboardingCopy.kt` — three prompts, `AREA_INVALID`, `FACTS_UPDATED`, recap label.
- `onboarding/server/service/OnboardingConversationService.kt` — rooms/bathrooms/area transitions, typed re-asks,
  area answer, edit walk and confirmation message.
- `docs/prototype/server/telegram-onboarding/` — verbatim copy of the approved PRD-004 prototype (mirror, never served;
  `docs/prototype/server/mail/` untouched).

**Tests (under `modules/ndopify-server/src/test/`):**

- `kotlin/.../onboarding/server/conversation/OnboardingAreaParserTest.kt` — new parser tests (replaces
  `OnboardingFactsParserTest.kt`, deleted).
- `kotlin/.../onboarding/server/conversation/OnboardingCopyTest.kt` — three prompts, buttons, recap `5 et +`,
  constants and all-copy catalog.
- `kotlin/.../onboarding/server/service/OnboardingConversationServiceTest.kt` — rooms/bathrooms/area transitions,
  skips, typed re-asks, edit path, legacy `FACTS` draft.
- `kotlin/.../onboarding/server/endpoint/AbstractTelegramOnboardingEndpointTest.kt` — `walkToRecap` walks the three
  prompts.
- `kotlin/.../onboarding/server/endpoint/TelegramOnboardingConversationEndpointTest.kt` — webhook tests for AC1–AC6
  and updated helpers/constants.
- `kotlin/.../onboarding/server/endpoint/TelegramOnboardingConfirmEndpointTest.kt` — `5 et +` creation through the
  webhook.
- `kotlin/.../onboarding/server/endpoint/TelegramOnboardingIsolationEndpointTest.kt` — log-secret list and flow helper.
- `kotlin/.../onboarding/server/service/OnboardingCreationServiceTest.kt` — `5 et +` rooms/bathrooms/area passed to
  creation.
- `kotlin/.../listing/server/service/ListingServiceTest.kt` — `5+` rooms mapped to listing count 5.

---

### Task 1: Mirror the approved prototype and implement the structured key-facts conversation core

**Files:**
- Create (copy): `docs/prototype/server/telegram-onboarding/` — verbatim copy of
  `docs/prd/004-telegram-property-onboarding/prototype/` (never edit or delete `docs/prototype/server/mail/`).
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingAreaParser.kt`
- Modify: `.../onboarding/server/conversation/OnboardingRules.kt`, `.../OnboardingActions.kt`, `.../OnboardingCopy.kt`
- Modify: `.../onboarding/server/domain/OnboardingStep.kt`,
  `.../onboarding/server/service/OnboardingConversationService.kt`
- Delete: `.../onboarding/server/conversation/OnboardingFactsParser.kt`
- Delete: `modules/ndopify-server/src/test/kotlin/.../onboarding/server/conversation/OnboardingFactsParserTest.kt`
- Create: `modules/ndopify-server/src/test/kotlin/.../onboarding/server/conversation/OnboardingAreaParserTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/.../onboarding/server/conversation/OnboardingCopyTest.kt`,
  `.../onboarding/server/service/OnboardingConversationServiceTest.kt`

**Interfaces:**
- Consumes: existing `OnboardingConversationService`, `OnboardingDraftEntity`, `OnboardingStep`, `ChatReply`,
  `ChatMessage`, `ChatButton`, `OnboardingCopy`, `OnboardingActions`, `OnboardingRules`, `AnswerResult`, `reject`,
  `finishEdit`, `prompt`, `normalized`.
- Produces:
  - `OnboardingRules.ROOM_CHOICES: List<String> = listOf("1", "2", "3", "4", "5+")`,
    `OnboardingRules.BATHROOM_CHOICES: List<Int> = listOf(1, 2, 3, 4)`,
    `OnboardingRules.roomsLabel(rooms: String): String` (`"5 et +"` for `"5+"`, else `rooms`).
  - `OnboardingActions.rooms(value: String): String` → `"rooms:$value"` (values from `ROOM_CHOICES`);
    `OnboardingActions.bathrooms(count: Int): String` → `"bathrooms:$count"` (values from `BATHROOM_CHOICES`);
    `OnboardingActions.SKIP` (`"skip"`) reused as `Passer` on all three prompts; `OnboardingEdit.FACTS` unchanged.
  - `OnboardingAreaParser.parse(text: String): Int?` — positive whole m² or null. Normalize whitespace
    (`[\s\u00A0\u202F]+` → space) and trim, strip an optional trailing `m²` or `m2` (case-insensitive), accept plain
    digits or grouped thousands (`^\d{1,3}(?:[ .,'][0-9]{3})+$`), return `digits.toIntOrNull()?.takeIf { it > 0 }`.
  - `OnboardingCopy.roomsPrompt(): ChatReply` — meta `FACTS_META` (`Étape 3 sur 6 · Informations clés (optionnel)`),
    `Combien de pièces ?`, buttons `ROOM_CHOICES` labelled with `roomsLabel` and action `OnboardingActions.rooms`,
    plus `Passer` (`SKIP`).
  - `OnboardingCopy.bathroomsPrompt(): ChatReply` — meta `FACTS_META`, `Combien de salles de bain ?`, buttons
    `1`–`4` with action `OnboardingActions.bathrooms`, plus `Passer` (`SKIP`).
  - `OnboardingCopy.areaPrompt(): ChatReply` — meta `FACTS_META`, `Quelle est la surface ? (en m²)`, single
    `Passer` (`SKIP`).
  - `OnboardingCopy.AREA_INVALID = "Indiquez une surface en m², par exemple 120."`,
    `OnboardingCopy.FACTS_UPDATED = "Informations clés mises à jour."`; `factsPrompt()` removed; `recap` renders
    `Pièces : ${OnboardingRules.roomsLabel(it)}`.
  - `OnboardingStep`: `FACTS` (rooms question), `FACTS_BATHROOMS`, `FACTS_AREA`; `FACTS` value stays stored as
    `"FACTS"`.
  - `OnboardingConversationService`: on entering from `selectNeighbourhood` save `FACTS` and return
    `OnboardingCopy.roomsPrompt()`; `onText` at `FACTS`/`FACTS_BATHROOMS` returns `prompt(...)`, at `FACTS_AREA`
    parses the area (`reject(OnboardingCopy.AREA_INVALID)` on null; valid stores the integer, and in edit calls
    `finishEdit(updated, tenant, formatter, OnboardingCopy.FACTS_UPDATED)`, otherwise saves `step = RENT` and returns
    `rentPrompt(formatter)`); `onAction` at `FACTS` accepts `SKIP` or a `ROOM_CHOICES` action (skip keeps the existing
    answer in edit and leaves the fact empty otherwise; a choice stores it), saves `step = FACTS_BATHROOMS` and returns
    `bathroomsPrompt()`; at `FACTS_BATHROOMS` accepts `SKIP` or a `BATHROOM_CHOICES` action (same edit rule), saves
    `step = FACTS_AREA` and returns `areaPrompt()`; at `FACTS_AREA` accepts `SKIP` (keeps existing in edit; in edit
    `finishEdit(..., FACTS_UPDATED)`, otherwise advances to `RENT` returning `rentPrompt(formatter)`); any other
    action re-sends `prompt(...)`; `prompt` maps `FACTS` → `roomsPrompt()`, `FACTS_BATHROOMS` → `bathroomsPrompt()`,
    `FACTS_AREA` → `areaPrompt()`; `startEdit` maps `OnboardingEdit.FACTS` → `OnboardingStep.FACTS` unchanged.

- [ ] **Step 1: Mirror the approved prototype into the standing prototype.** Copy the contents of
  `docs/prd/004-telegram-property-onboarding/prototype/` to `docs/prototype/server/telegram-onboarding/` verbatim
  (keeping `docs/prototype/server/mail/` untouched; do not serve the mirror). Commit it with Task 1.
- [ ] **Step 2: Write the failing unit tests.**
  - Create `OnboardingAreaParserTest.kt` with:
    `AC3 - accepts whole square-metre values with optional spaces, separators or m²` (`"120"` → 120, `"1 200"` →
    1200, `"1\u00A0200"` → 1200, `"1.200"`, `"1,200"`, `"1'200"` → 1200, `"120 m²"`, `"120m2"`, `"1 200 M²"` →
    1200/120) and `AC3 - refuses zero, negative, decimal, unreadable and overflowing areas` (`""`, `"   "`, `"0"`,
    `"-12"`, `"12,5"`, `"12.5"`, `"100 mètres"`, `"120 m3"`, `"beaucoup"`, `"2147483648"` → null).
  - Update `OnboardingCopyTest.kt`: replace the old `factsPrompt` assertions with the rooms prompt
    (`Étape 3 sur 6 · Informations clés (optionnel)\nCombien de pièces ?`; labels `1`,`2`,`3`,`4`,`5 et +`,`Passer`;
    actions `rooms:1`…`rooms:5+`, `skip`), the bathrooms prompt (`…\nCombien de salles de bain ?`; labels `1`–`4`,
    `Passer`; actions `bathrooms:1`–`bathrooms:4`, `skip`) and the area prompt (`…\nQuelle est la surface ? (en m²)`;
    button `Passer` → `skip`); assert `AREA_INVALID` and `FACTS_UPDATED`; add
    `AC1 - recap shows the chosen 5 et + rooms label` (draft rooms `"5+"` → `Pièces : 5 et +`, not `Pièces : 5+`;
    rooms `"3"` stays `Pièces : 3`; all empty stays `Informations clés : Non renseignées`); update `allCopy()` to add
    the three prompts and constants and remove `factsPrompt()`.
  - Delete `OnboardingFactsParserTest.kt`.
  - Update `OnboardingConversationServiceTest.kt`: rename/replace `AC3 - facts parse or skip` with
    `AC1 - rooms prompt offers 1-4, 5 et + and Passer, stores the count or 5+ and re-asks typed replies`,
    `AC2 - bathrooms prompt offers 1-4 and Passer, stores the integer and re-asks typed replies`,
    `AC3 - area prompt takes value only, validates and stores or re-asks`,
    `AC4 - Passer on each key fact leaves it empty, advances and all three are asked` (include a non-default property
    type such as `PropertyType.OFFICE` or `LAND`), and
    `AC5 - editing key facts re-walks the three prompts, Passer keeps existing answers and new answers replace them`
    (assert `Informations clés mises à jour.`, recap `Pièces : 3`, `Salles de bain : 4`, `Surface : 130 m²`,
    confirmation prompt, `verifyNoInteractions(creationService)`), plus
    `AC6 - a draft persisted at FACTS resumes at the rooms question without failure`. Update `toRent()` to skip all
    three prompts (`toFacts()` → `SKIP` ×3); add `toBathrooms()`/`toArea()` helpers; replace
    `OnboardingCopy.factsPrompt()` assertions with `OnboardingCopy.roomsPrompt()`; update the existing edit test
    (`editing city reselects neighbourhood, editing owner walks the four fields, editing facts can skip`) so editing
    facts with `Passer` keeps `3` / `2` / `120` and expects `OnboardingCopy.FACTS_UPDATED` (not clearing to
    `Non renseignées`). Assert invalid area reply is `ChatReply.one(ChatMessage(OnboardingCopy.AREA_INVALID))` with
    no save and the draft unchanged; assert `"1 200 m²"` stores `1200`.
- [ ] **Step 3: Run the tests and see them fail.** Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingAreaParserTest,OnboardingCopyTest,OnboardingConversationServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`;
  expected: FAIL — new parser/prompts/steps absent and old free-text flow still active.
- [ ] **Step 4: Implement the core changes.** Add `OnboardingRules` constants/label and actions; create
  `OnboardingAreaParser`; update `OnboardingCopy` prompts, constants and recap label and remove `factsPrompt()`;
  delete `OnboardingFactsParser.kt`; add `FACTS_BATHROOMS`/`FACTS_AREA` to `OnboardingStep` keeping `FACTS` as the
  rooms question; update `OnboardingConversationService` per the Interfaces block; update KDoc to state the three
  prompts, the `FACTS` legacy mapping and the parser replacement. Do not touch Telegram adapter classes.
- [ ] **Step 5: Run the tests and expect PASS.** Run the focused command above; then verify the core stays free of
  Telegram imports with
  `grep -R "^import .*platform.telegram" modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/{domain,dao,conversation,service,job}`
  (expected: no output) and run `mvn -Pfast -pl modules/ndopify-server -am test-compile`.
- [ ] **Step 6: Commit.** `git add` the prototype mirror, the six production files (including the deleted parser) and
  the three test files (including the deleted parser test); commit
  `feat(server): capture structured key facts in the onboarding conversation`.

---

### Task 2: Cover the structured key-facts flow through the Telegram webhook, edit, legacy drafts and creation

**Files:**
- Modify: `modules/ndopify-server/src/test/kotlin/.../onboarding/server/endpoint/AbstractTelegramOnboardingEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/.../onboarding/server/endpoint/TelegramOnboardingConversationEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/.../onboarding/server/endpoint/TelegramOnboardingConfirmEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/.../onboarding/server/endpoint/TelegramOnboardingIsolationEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/.../onboarding/server/service/OnboardingCreationServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/.../listing/server/service/ListingServiceTest.kt`

**Interfaces:**
- Consumes: Task 1's `OnboardingStep.FACTS_BATHROOMS`/`FACTS_AREA`, `OnboardingActions.rooms`/`bathrooms`/`SKIP`,
  `OnboardingCopy.roomsPrompt`/`bathroomsPrompt`/`areaPrompt`/`AREA_INVALID`/`FACTS_UPDATED`, and the existing
  `TelegramOnboardingMapping` (`onb:` prefix) which needs no production change.
- Produces: updated endpoint helpers (`walkToRecap`, `toFacts`, `toRent`, `toAvailability`, `toRecap`), new webhook
  tests named for AC1–AC6 and creation tests for the `5+` room case.

- [ ] **Step 1: Update the webhook helpers and existing endpoint tests to walk the three prompts.**
  In `AbstractTelegramOnboardingEndpointTest.walkToRecap`, replace the old
  `sendText(chatId, "3 pièces, 2 salles de bain, 120 m²")` with `tap(chatId, "onb:rooms:3")`,
  `tap(chatId, "onb:bathrooms:2")`, `sendText(chatId, "120")` so the created records keep rooms `"3"`, bathrooms `2`,
  area `120`. In `TelegramOnboardingConversationEndpointTest`, replace `factsPromptText` with `roomsPromptText`,
  `bathroomsPromptText` and `areaPromptText` (including the expected button labels/callback data `onb:rooms:1`…`onb:rooms:5+`,
  `onb:bathrooms:1`…`onb:bathrooms:4`, `onb:skip`); update `toRent()` to skip the three prompts; update
  `toAvailability()` to tap `onb:rooms:3`, `onb:bathrooms:2`, send `"120"`; update every assertion expecting
  `factsPromptText`/one `Passer` button after a neighbourhood to the rooms prompt and its six buttons; update the
  all-skipped recap test to tap `onb:skip` three times; keep `AC6 - Modifier edits the rent…` and other flows walking
  the new helper.
- [ ] **Step 2: Write the new endpoint tests (AC1–AC6) and run them.**
  In `TelegramOnboardingConversationEndpointTest` add:
  `AC1 - rooms buttons store 1-4 or 5+ and typed replies re-ask` (tap `onb:rooms:3` → bathrooms prompt and
  `draft.rooms == "3"`, `step == FACTS_BATHROOMS`; tap `onb:rooms:5+` → `draft.rooms == "5+"`; `sendText("trois")`
  re-sends the rooms prompt with the six buttons and stores nothing), `AC2 - bathrooms buttons store the count and typed
  replies re-ask`, `AC3 - area accepts value alone and refuses invalid answers with the French message`
  (`sendText("100 mètres")` → `Indiquez une surface en m², par exemple 120.` and draft unchanged; `sendText("1 200 m²")`
  → `1200` stored and rent prompt), `AC4 - Passer walks the three optional questions to rent without storing facts`
  (all three skipped → rent prompt, rooms/bathrooms/area null), `AC5 - Modifier edits key facts and returns the updated
  recap without creating` (`Modifier` → `Informations clés` → rooms `Passer` keeps 3, bathrooms `4`, area `130` →
  `Informations clés mises à jour.`, updated recap `Pièces : 3`, `Salles de bain : 4`, `Surface : 130 m²`, attestation
  buttons; `assertNoConversationCreation()`), and
  `AC6 - a draft stored at FACTS resumes at the rooms question` (save a draft with
  `inTenant(TENANT_ID) { draftDao.save(OnboardingDraftEntity(agentId = 20, step = OnboardingStep.FACTS, propertyType = PropertyType.APARTMENT, cityId = 2370101, neighborhoodId = 237010101)) }`,
  then `sendText(CHAT_ID, "trois")` returns the rooms prompt and `tap(CHAT_ID, "onb:rooms:5+")` advances to the
  bathrooms prompt).
  In `TelegramOnboardingConfirmEndpointTest` add
  `AC6 - 5 et + rooms are stored on the mandate and map to 5 rooms on the draft listing`: start `/ajouter`, choose
  `onb:type:APARTMENT`, `onb:city:2370101`, `onb:neighbourhood:237010101`, tap `onb:rooms:5+`, tap
  `onb:bathrooms:4`, send `"130"`, complete the rent/owner steps (same sample values as `walkToRecap`), tap
  `onb:confirm`; assert `mandate.rooms == "5+"`, `mandate.area == 130`, `listing.rooms == 5`, `listing.bathrooms == 4`,
  `listing.area == 130`.
  In `OnboardingCreationServiceTest` add
  `AC6 - create passes 5 et + rooms, bathrooms and area to the mandate and listing` (draft with rooms `"5+"`,
  bathrooms `4`, area `130`; assert `OnboardedMandate.rooms == "5+"`, `area == 130`, and
  `verify(listingService).createForOnboarded(mandate, 4)`).
  In `ListingServiceTest` add `AC6 - createForOnboarded maps 5 et + rooms to 5 and keeps bathrooms` (mandate rooms
  `"5+"`, call `createForOnboarded(mandate, bathrooms = 3)`; assert saved `listing.rooms == 5`, `listing.bathrooms == 3`).
  In `TelegramOnboardingIsolationEndpointTest`, update the log-secrets list to the values actually sent by the new
  helper (drop the old `"3 pièces, 2 salles de bain, 120 m²"` string; keep owner data, chat id, `"120 m²"`,
  `"150K FCFA"`, `"2 mois"`, `"12 mois"`, `"15/01/2027"` and any other message text the new flow sends), so the
  log-capture test still proves no message text or chat id is logged.
- [ ] **Step 3: Run the focused webhook and creation tests and see them pass.** Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramOnboardingConversationEndpointTest,TelegramOnboardingConfirmEndpointTest,TelegramOnboardingConfirmFailureEndpointTest,TelegramOnboardingIsolationEndpointTest,OnboardingCreationServiceTest,ListingServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
  (lock `db`: needs local MySQL root/no password and GreenMail on 3025); expected: PASS.
- [ ] **Step 4: Run the full module verification.** Run
  `mvn -pl modules/ndopify-server -am verify` (ktlint, all tests, JaCoCo coverage gate); expected: PASS. If ktlint
  complains, run `mvn -pl modules/ndopify-server antrun:run@ktlint-format` and re-run `verify`.
- [ ] **Step 5: Commit.** `git add` the six test files; commit
  `test(server): cover the structured key-facts flow end to end`.

---

## QA

```yaml
- ac: AC1
  type: manual
  title: "Rooms offers 1–4 and 5 et + buttons, stores 5+, and the recap shows Pièces : 5 et +"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /ajouter."
    - "Tap \"Appartement\" (or any property type offered)."
    - "Tap the suggested city, then tap a neighbourhood (for the sample agent, Yaoundé then Bastos)."
    - "On \"Combien de pièces ?\", check the buttons, then send the typed text \"trois\"."
    - "Check the bot's reply, then tap \"5 et +\"."
    - "On \"Combien de salles de bain ?\", tap \"Passer\"."
    - "On \"Quelle est la surface ? (en m²)\", tap \"Passer\"."
    - "Complete the rent answers (e.g. \"150K FCFA\", \"2\", \"1\", \"12 mois\", then tap \"Maintenant\")."
    - "Enter the owner's Prénom \"Test\", Nom \"QA\", E-mail \"qa.783-ac1@exemple.test\", Numéro WhatsApp \"+237 6 90 00 00 43\"."
    - "Read the recap."
  expect:
    - "The bot sends \"Combien de pièces ?\" with the buttons \"1\", \"2\", \"3\", \"4\", \"5 et +\" and \"Passer\"."
    - "The typed reply \"trois\" is followed by the same \"Combien de pièces ?\" question with the same buttons."
    - "Tapping \"Passer\" on the next two questions advances to \"Quel est le loyer mensuel ? Ex. : 150K FCFA\"."
    - "The recap shows \"Pièces : 5 et +\" and does not show \"Pièces : 5+\"."
    - "The recap shows no \"Salles de bain :\" nor \"Surface :\" line, and shows the attestation with \"Confirmer\" and \"Modifier\"."
  prototype: docs/prd/004-telegram-property-onboarding/prototype/onboarding.html
  note: "Compare with the states facts (rooms prompt) and recap-five-plus."
- ac: AC2
  type: manual
  title: "Bathrooms offers 1–4 and Passer, stores the count, and the recap shows Salles de bain : N"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /ajouter."
    - "Tap \"Appartement\" (or any property type offered)."
    - "Tap the suggested city, then tap a neighbourhood (for the sample agent, Yaoundé then Bastos)."
    - "On \"Combien de pièces ?\", tap \"3\"."
    - "On \"Combien de salles de bain ?\", check the buttons, then send the typed text \"deux\"."
    - "Check the bot's reply, then tap \"2\"."
    - "On \"Quelle est la surface ? (en m²)\", tap \"Passer\"."
    - "Complete the rent answers (e.g. \"150K FCFA\", \"2\", \"1\", \"12 mois\", then tap \"Maintenant\")."
    - "Enter the owner's Prénom \"Test\", Nom \"QA\", E-mail \"qa.783-ac2@exemple.test\", Numéro WhatsApp \"+237 6 90 00 00 43\"."
    - "Read the recap."
  expect:
    - "The bot sends \"Combien de salles de bain ?\" with the buttons \"1\", \"2\", \"3\", \"4\" and \"Passer\"."
    - "The typed reply \"deux\" is followed by the same \"Combien de salles de bain ?\" question with the same buttons."
    - "Tapping \"2\" advances to \"Quelle est la surface ? (en m²)\"."
    - "The recap shows \"Pièces : 3\" and \"Salles de bain : 2\" and has no \"Surface :\" line."
  prototype: docs/prd/004-telegram-property-onboarding/prototype/onboarding.html
  note: "Compare with the states facts-bathrooms, facts-bathrooms-skipped and recap."
- ac: AC3
  type: manual
  title: "Area takes the value alone in m², refuses an invalid answer with the French message, and stores the integer"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /ajouter."
    - "Tap \"Appartement\" (or any property type offered)."
    - "Tap the suggested city, then tap a neighbourhood (for the sample agent, Yaoundé then Bastos)."
    - "On \"Combien de pièces ?\", tap \"3\"."
    - "On \"Combien de salles de bain ?\", tap \"2\"."
    - "On \"Quelle est la surface ? (en m²)\", check the buttons, then send \"100 mètres\"."
    - "Check the bot's reply, then send \"1 200 m²\"."
    - "Complete the rent answers (e.g. \"150K FCFA\", \"2\", \"1\", \"12 mois\", then tap \"Maintenant\")."
    - "Enter the owner's Prénom \"Test\", Nom \"QA\", E-mail \"qa.783-ac3@exemple.test\", Numéro WhatsApp \"+237 6 90 00 00 43\"."
    - "Read the recap."
  expect:
    - "The bot sends \"Quelle est la surface ? (en m²)\" with only the button \"Passer\"."
    - "After \"100 mètres\", the bot sends \"Indiquez une surface en m², par exemple 120.\" and the draft stays on the area question."
    - "After \"1 200 m²\", the bot sends \"Quel est le loyer mensuel ? Ex. : 150K FCFA\"."
    - "The recap shows \"Surface : 1200 m²\"."
  prototype: docs/prd/004-telegram-property-onboarding/prototype/onboarding.html
  note: "Compare with the states facts-area, facts-area-invalid, rent and recap."
- ac: AC4
  type: manual
  title: "Passer skips any key fact, all three questions are asked for any property type, and skipping all three shows Non renseignées"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /ajouter."
    - "Tap \"Autre type\", then tap \"Bureau\"."
    - "Tap the suggested city, then tap a neighbourhood."
    - "On \"Combien de pièces ?\", tap \"Passer\"."
    - "On \"Combien de salles de bain ?\", tap \"Passer\"."
    - "On \"Quelle est la surface ? (en m²)\", tap \"Passer\"."
    - "Check the next question, then complete the rent answers (e.g. \"150K FCFA\", \"2\", \"1\", \"12 mois\", then tap \"Maintenant\")."
    - "Enter the owner's Prénom \"Test\", Nom \"QA\", E-mail \"qa.783-ac4@exemple.test\", Numéro WhatsApp \"+237 6 90 00 00 43\"."
    - "Read the recap."
  expect:
    - "For the \"Bureau\" type the bot still asks \"Combien de pièces ?\", then \"Combien de salles de bain ?\", then \"Quelle est la surface ? (en m²)\"."
    - "After the third \"Passer\", the bot sends \"Quel est le loyer mensuel ? Ex. : 150K FCFA\"."
    - "The recap shows \"Informations clés : Non renseignées\" and no \"Pièces :\", \"Salles de bain :\" nor \"Surface :\" line."
  prototype: docs/prd/004-telegram-property-onboarding/prototype/onboarding.html
  note: "Compare with the states facts-bathrooms-skipped, facts-area-skipped, facts-skipped and recap-sale."
- ac: AC5
  type: manual
  title: "Modifier → Informations clés re-walks the three prompts, Passer keeps an answer, a new answer replaces it and nothing is created"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /ajouter."
    - "Tap \"Appartement\" (or any property type offered)."
    - "Tap the suggested city, then tap a neighbourhood (for the sample agent, Yaoundé then Bastos)."
    - "On \"Combien de pièces ?\", tap \"3\"."
    - "On \"Combien de salles de bain ?\", tap \"2\"."
    - "On \"Quelle est la surface ? (en m²)\", send \"120\"."
    - "Complete the rent answers (e.g. \"150K FCFA\", \"2\", \"1\", \"12 mois\", then tap \"Maintenant\")."
    - "Enter the owner's Prénom \"Test\", Nom \"QA\", E-mail \"qa.783-ac5@exemple.test\", Numéro WhatsApp \"+237 6 90 00 00 43\"."
    - "On the recap, tap \"Modifier\", then tap \"Informations clés\"."
    - "On \"Combien de pièces ?\", tap \"Passer\"."
    - "On \"Combien de salles de bain ?\", tap \"4\"."
    - "On \"Quelle est la surface ? (en m²)\", send \"130\"."
    - "Read the bot's messages."
  expect:
    - "The bot sends \"Combien de pièces ?\" with \"Passer\", then \"Combien de salles de bain ?\" with \"4\", then \"Quelle est la surface ? (en m²)\"."
    - "After \"130\", the bot sends \"Informations clés mises à jour.\" followed by the updated recap."
    - "The updated recap shows \"Pièces : 3\", \"Salles de bain : 4\" and \"Surface : 130 m²\", followed by the attestation with \"Confirmer\" and \"Modifier\"."
    - "No \"Mandat créé.\" message appears before \"Confirmer\"."
  prototype: docs/prd/004-telegram-property-onboarding/prototype/onboarding.html
  note: "Compare with the states recap-modify, recap-edit-facts-rooms, recap-edit-facts-bathrooms, recap-edit-facts-area and recap-edited-facts."
- ac: AC6
  type: covered
  title: "Confirmation stores the key facts (5 et + as listing count 5), removes the free-text parser and keeps FACTS drafts working"
  note: "Creation fields (rooms \"5+\", bathrooms integer, area), the \"5+\"-to-5 listing mapping, removal of OnboardingFactsParser, the Telegram-free core, legacy FACTS draft continuation, the approved prototype delta and the named tests are repository behaviour proved by AC6 unit, endpoint and repository tests; no deployed configuration changes them."
```
