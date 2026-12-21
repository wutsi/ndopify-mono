# Server ask furnishing, water, electricity and access in chat onboarding (#834) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #834 · **Epic:** #748 (PRD-004)

**Base:** 3b8f55c47187a2475328610260e4adf6d1086fbb

**Builds on:** none

**Goal:** Add four optional questions to step 4 of the Telegram Chat onboarding: *Meublé ?* after the key facts, then
*Eau* and *Électricité* (several choices, ticked in place) and *Accès* (single choice) under *Équipements
(optionnel)*. Show them in the recap, make them editable from *Modifier*, and store them on the onboarded Mandate and
its draft Listing.

**Architecture:** `modules/ndopify-server` only. The channel-neutral `onboarding` domain gains four steps, the draft
columns (one new Flyway script), one rule pair mirroring *Proposer un bien* (`asksFurniture`, `asksAmenities`), the
amenity catalogue (`OnboardingAmenity`) and the copy. The channel-neutral reply gets one new kind, an **in-place**
reply that replaces the tapped message (its text and keyboard) instead of sending a new one; the Telegram callback
handler honours it with `editMessageText`. `OnboardedMandate` / `MandateService.createOnboarded` carry the furnishing
and the eleven amenity booleans; the draft Listing already copies them from the Mandate (`ListingService.createDraft`).
No `ndopify-dto`, REST endpoint, web app or e-mail change. The approved prototype is mirrored verbatim into the
server's standing prototype (`docs/prototype/server/telegram-onboarding/`).

**Tech Stack:** Kotlin 2.3, Spring Boot 4, JPA/Hibernate multi-tenancy, MySQL/Flyway, JUnit 5 + `kotlin.test`,
`mockito-kotlin`, Maven with ktlint and JaCoCo.

**Spec:** [story #834](https://github.com/wutsi/ndopify-mono/issues/834). Its enriched body is the design artifact:
*Grooming decisions*, acceptance criteria AC1–AC8, *Prototype* mapping, assumptions and out of scope. `UI: yes` comes
from [PRD-004](../README.md) (status `ready`). The approved delta is
[`prototype/onboarding.html`](../prototype/onboarding.html), with its design note
[`prototype/README.md`](../prototype/README.md) (assumption 13, approved) and the PRD §9 row `Prototype delta, #834`.
Port its French strings verbatim. The earlier slices' plans are the baseline for the conversation:
[783 (key facts)](783-server-enter-key-facts-as-structured-questions-in-chat-onboa.md),
[786 (category)](786-server-ask-the-property-category-before-the-type-in-chat-onb.md) and
[817 (bold question, `Réponse :` line)](817-server-bold-the-question-and-show-the-chosen-answer-on-choic.md).

## Global Constraints

- **Scope (BIND-1, SOC-1, SOC-4, KISS-1, YAGNI-1, YAGNI-2):** `modules/ndopify-server` (the `onboarding` domain, the
  `mandate` domain's `OnboardedMandate` / `createOnboarded`, one Flyway script) and the verbatim standing-prototype
  mirror `docs/prototype/server/telegram-onboarding/`. No `ndopify-dto`, REST endpoint, web app, Partner Central,
  `ndopify-demo`, `AGENTS.md`, `MEMORY.md`, `GLOSSARY.md`, PRD or `pom.xml` change. No *Sécurité* amenity, parking or
  any other Partner Central question (story *Out of scope*).
- **Repository rules:** [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and
  [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md).
  French UI copy and English code/KDoc/tests (DOC-4); `kotlin.test` and `mockito-kotlin` (TDD-3); tests mirror the
  main package. Every entity enum is stored by name: `FurnitureType` already has its optional
  `FurnitureTypeConverter` (`util/jpa/EnumConverters.kt`); no new enum is persisted.
- **The approved prototype is the baseline (WEB-1, DRY-1, KISS-5):** every string lives once in `OnboardingCopy`,
  copied verbatim from the approved states. The asking lines are `Meublé ?`,
  `Quel accès à l'eau ? (plusieurs choix possibles)`, `Quel accès à l'électricité ? (plusieurs choix possibles)` and
  `Comment accède-t-on au bien ?`, each with **U+00A0 before `?`** (the prototype's `&nbsp;?`, which stops a lone `?`
  from wrapping). Metas: `Étape 4 sur 8 · Informations clés (optionnel)` (`FACTS_META`) for *Meublé ?*, and a new
  `AMENITIES_META = "Étape 4 sur 8 · Équipements (optionnel)"` for the three others. The flow keeps 8 steps:
  `OnboardingDraftSummary.stepNumber` maps the four new steps to 4. Other copy: `Choisissez une ou plusieurs réponses
  avec les boutons.`, `Équipements mis à jour.`, `Équipements : Non renseignés`, the picker label `Équipements`, the
  button labels `Valider` and `Passer` (`SKIP_LABEL`), and the `✓ ` prefix (U+2713 then a space) on a ticked choice.
- **Partner Central's values and rules, kept in sync (DRY-1, KISS-5):** the server cannot depend on the web app.
  `OnboardingRules` mirrors `OfferPropertyRules`, as it already does for the types, with a KDoc naming the web
  source. `asksFurniture(category, type)` is `category == RESIDENTIAL && type !in {LAND, BUILDING}`
  (`OfferPropertyRules.needsFurniture`). `asksAmenities(listingType, type)` is
  `!(listingType == SALE && type == BUILDING)` (`needsAmenities`). The furnishing choices are `FULLY_FURNISHED`
  *Meublé* and `UNFURNISHED` *Non meublé*, in that order (`MandateLabels.FURNITURE_TYPE_LABELS`). The amenity
  catalogue `OnboardingAmenity` follows `npc/ui/mandate/Amenity.kt` (key = the DTO field name, label verbatim), in
  this button order:
  - water: `waterMeter` *Compteur d'eau*, `dedicatedWaterMeter` *Compteur d'eau individuel*, `waterTank` *Citerne*,
    `waterWell` *Forage*;
  - electricity: `electricityMeter` *Compteur électrique*, `dedicatedElectricityMeter` *Compteur électrique
    individuel*, `generatorSet` *Groupe électrogène*, `solarPanel` *Panneaux solaires*;
  - access: `roadPaved` *Route bitumée*, `trackAccessibleByCar` *Piste accessible en voiture*,
    `trackInaccessibleByCar` *Piste accessible à pied seulement*.
- **Channel-neutral core (SOC-1, SOC-2, DEEP-2):** nothing under `onboarding.server` except `onboarding.server.telegram`
  imports `platform.telegram.*`. New actions are plain strings in `OnboardingActions`: `furniture:<FurnitureType
  name>`, `amenity:<key>` and `VALIDATE = "validate"`; `SKIP` stays *Passer*. Each one stays within Telegram's
  64-byte callback limit once prefixed with `onb:` (the longest, `onb:amenity:dedicatedElectricityMeter`, is
  37 bytes); `TelegramOnboardingMappingTest` pins it.
- **Persistence and change safety (DATA-1, DATA-2, DATA-3, API-3):** one new forward migration in
  `db/migration/common/`, versioned **the next free `V<n>_0__` when implemented** (after the highest version on the
  default branch then; today `V52_0`), named `property-onboarding-amenities`. It adds to `T_ONBOARDING_DRAFT`:
  `furniture_type VARCHAR(30) DEFAULT NULL` and eleven `BOOLEAN NOT NULL DEFAULT FALSE` columns named after the
  fields (`water_meter`, …, `track_inaccessible_by_car`). The migration is expand-only, so the code on either side of
  the deploy reads the table, and no existing migration is edited. `OnboardingStep` gains `FURNITURE`,
  `AMENITIES_WATER`, `AMENITIES_ELECTRICITY` and `AMENITIES_ACCESS`, stored by name; no stored value is renamed, so
  every in-flight draft resumes at its saved step.
- **What is stored (AC7, YAGNI-1):** an unanswered question stores nothing (`furnitureType = null`, booleans `false`).
  `OnboardingCreationTransaction` sends the furnishing only when `asksFurniture` holds for the draft's final category
  and type, and the amenities only when `asksAmenities` holds; otherwise null / all false. This covers a type changed
  from *Modifier* after the answers, as Partner Central's `PendingListing.toCreateMandateRequest` does. The listing
  copy needs no change: `ListingService.createDraft` already copies `furnitureType` and every amenity from the
  Mandate.
- **Tests (TDD-1, TDD-2, TDD-7, TDD-8, DEEP-5):** every acceptance criterion has at least one test named `AC<n> - …`,
  at its level:
  - unit: rules, catalogue, copy, mapping, the conversation state machine with mocked collaborators, the callback
    handler with a mocked `TelegramClient`;
  - integration through the webhook against MySQL: the observable conversation, resume, the legacy draft and the
    creation, reloading the Mandate and the Listing.

  Write the failing test first and report red → green in the PR.

## Review Focus

1. **The in-place reply leaks or misfires.** Only a toggle tap at *Eau* / *Électricité* returns an in-place reply.
   The handler must then edit the tapped message: text, the new keyboard and the bold entity. It sends no other
   message and appends no answer line. Every other reply keeps today's path (answer line, keyboard removed, messages
   sent). `onText` and `onPhoto` never return one. A failing edit is only logged, and the toggle stays saved
   (`OnboardingTelegramCallbackHandler` KDoc).
2. **The type rules drift from Partner Central.**
   - *Meublé ?* is asked for `APARTMENT`, `HOUSE`, `ROOM`, `STUDIO` and `DUPLEX` (rental and sale), never for a
     commercial type or `LAND`.
   - The three amenity questions are asked for every type but a `BUILDING` sale. A residential `LAND` sale is asked
     them.
   - After a type change from *Modifier*, no answer the final type does not ask is shown in the recap or stored.
3. **The edit walk.**
   - *Informations clés* ends with *Meublé ?* only when it applies.
   - *Passer* while editing keeps the current answer on *Meublé ?* and *Accès*, as the key facts do.
   - *Équipements* opens *Eau* with the stored ticks. It is offered by the picker and accepted by `allowsEdit` only
     when `asksAmenities` holds.
   - The edit returns `Équipements mis à jour.` and the recap. Nothing is created before *Confirmer*.
4. **Stale and typed input.** A toggle from an older copy of the prompt, tapped while the draft is still at that
   question, toggles the draft's value; any action that does not belong to the current step re-sends the current
   prompt (today's rule). A typed message at *Eau* / *Électricité* answers the refusal plus the prompt with the ticks
   kept; at *Meublé ?* / *Accès* it re-sends the prompt; none of them saves an answer.
5. **Copy drift.** Watch for a plain space instead of U+00A0 before `?` in the four new asking lines; the old
   `facts → rent` / `facts → sale-price` transitions left in tests; `Étape … sur 8` changed anywhere; the answer line
   on *Valider* not in button order, or not `Réponse : Passer` when nothing is ticked.
6. **Naming.** The code keeps its existing words: `Amenity`, `furnitureType`, *Équipements* / *Meublé* in the UI. The
   glossary has no entry for them yet; the user adds it. Do not rename and do not edit `GLOSSARY.md`.

## Design of the new interfaces (DEEP-5, DEEP-7)

- **`ChatReply.inPlace: Boolean = false`.** When true, the reply carries exactly one message (an `init` check) and no
  `answerLine`. A channel replaces the message the agent tapped with it (text, buttons, emphasis) and sends nothing
  else; a channel that cannot edit sends it as a new message. Callers learn one flag. The dependency behind it is
  in-process: the conversation service's tests assert the flag and the message, and the handler's unit test asserts
  the `editMessageText` call on a mocked `TelegramClient` (a remote dependency, mocked at its port).
  Rejected alternatives:
  - re-send the prompt on each tap and remove the old keyboard: one message per tap, against the approved prototype;
  - a separate return type (`ChatUpdate`) from `onAction`: it widens every caller and the position-capture path for a
    single use (KISS-1, DEEP-2).
- **`OnboardingAmenity` (enum, `conversation/`).** Fields: `key`, `label`, `group` (`WATER`, `ELECTRICITY`,
  `ACCESS`). It also has `isSet(draft): Boolean` and `set(draft, value): OnboardingDraftEntity`, each one `when` over
  the entries that reads or `copy()`s the matching draft field (DEEP-4: it returns a copy, never mutates).
  Companion: `of(group)` (button order) and `byKey(key)`. Callers (copy, service, creation) never touch the eleven
  booleans one by one, apart from the creation mapping to `OnboardedMandate`. Tests are in-process
  (`OnboardingAmenityTest`). Rejected alternative: storing the ticks as one comma-separated column. It needs a parser,
  diverges from the Mandate's columns, and the creation would have to split it again.

## File Structure

**Production (under `modules/ndopify-server/src/main/`):**

- `resources/db/migration/common/V<next>_0__property-onboarding-amenities.sql` — the twelve draft columns.
- `kotlin/com/wutsi/ndopify/onboarding/server/domain/OnboardingStep.kt` — `FURNITURE`, `AMENITIES_WATER`,
  `AMENITIES_ELECTRICITY`, `AMENITIES_ACCESS` (KDoc updated).
- `kotlin/.../onboarding/server/domain/OnboardingDraftEntity.kt` — `furnitureType: FurnitureType?` and the eleven
  booleans, KDoc.
- `kotlin/.../onboarding/server/conversation/OnboardingAmenity.kt` — new catalogue (above).
- `kotlin/.../onboarding/server/conversation/OnboardingRules.kt` — `asksFurniture`, `asksAmenities`,
  `FURNITURE_CHOICES`, `furnitureLabel`.
- `kotlin/.../onboarding/server/conversation/OnboardingActions.kt` — `furniture(type)`, `amenity(amenity)`, `VALIDATE`,
  `OnboardingEdit.AMENITIES("amenities")`.
- `kotlin/.../onboarding/server/conversation/ChatModels.kt` — `ChatReply.inPlace`.
- `kotlin/.../onboarding/server/conversation/OnboardingCopy.kt` — `AMENITIES_META`, the four prompts, the toggle
  prompt rendering, `AMENITIES_INVALID`, `AMENITIES_UPDATED`, `AMENITIES_NONE`, recap lines, picker entry,
  `editLabel(AMENITIES) = "Équipements"`, class KDoc.
- `kotlin/.../onboarding/server/conversation/OnboardingDraftSummary.kt` — the four steps count as step 4.
- `kotlin/.../onboarding/server/service/OnboardingConversationService.kt` — transitions, toggles, typed re-asks, edit
  walks, picker, KDoc.
- `kotlin/.../onboarding/server/service/OnboardingCreationTransaction.kt` — maps the answers through the rules.
- `kotlin/.../onboarding/server/telegram/OnboardingTelegramCallbackHandler.kt` — the in-place path, KDoc.
- `kotlin/.../onboarding/server/telegram/TelegramOnboardingMapping.kt` — a public `toOutgoing(message)` (or
  `toInPlace(reply)`) for the edit, KDoc.
- `kotlin/.../mandate/server/service/OnboardedMandate.kt` and `MandateService.createOnboarded` — `furnitureType` and
  the eleven booleans (defaults null / false), mapped onto `MandateEntity`.
- `docs/prototype/server/telegram-onboarding/` (repo root) — verbatim copy of the approved PRD-004 prototype folder
  (`onboarding.html`, `index.html`, `README.md`; `assets/` unchanged unless it differs).

**Tests (under `modules/ndopify-server/src/test/`):**

- `kotlin/.../onboarding/server/conversation/OnboardingAmenityTest.kt` (new), `OnboardingRulesTest.kt`,
  `OnboardingActionsTest.kt`, `OnboardingCopyTest.kt`, `OnboardingDraftSummaryTest.kt`.
- `kotlin/.../onboarding/server/service/OnboardingConversationServiceTest.kt` (rental),
  `OnboardingSaleConversationServiceTest.kt` (sale, building sale), `OnboardingCreationTransactionTest.kt`.
- `kotlin/.../onboarding/server/telegram/OnboardingTelegramCallbackHandlerTest.kt`, `TelegramOnboardingMappingTest.kt`.
- `kotlin/.../mandate/server/service/MandateServiceTest.kt` — `createOnboarded` stores the new fields.
- `kotlin/.../onboarding/server/endpoint/AbstractTelegramOnboardingEndpointTest.kt` — the walk helpers
  (`walkToPhotos`, `walkToRecap`, the sale walks) pass the four new questions (*Passer* by default, parameters to
  answer them).
- `kotlin/.../onboarding/server/endpoint/TelegramOnboardingAmenitiesEndpointTest.kt` (new) — AC1–AC8 through the
  webhook; `TelegramOnboardingConfirmEndpointTest.kt` / `TelegramOnboardingSaleConfirmEndpointTest.kt` — the stored
  Mandate and Listing fields.
- `resources/db/test/onboarding/OnboardingFlowEndpoint.sql` — a legacy draft row at `RENT` without the new columns'
  values (defaults) for AC8, if no existing row serves.

---

### Task 1: Mirror the prototype, add the draft columns and the rules

- [ ] Copy `.bir/prd/004-telegram-property-onboarding/prototype/` from the `bir` branch
  (`git fetch origin bir && git show origin/bir:<path>` per file, or `record.py fetch`) over
  `docs/prototype/server/telegram-onboarding/`, verbatim (the approved delta: 113 onboarding states). Never serve it.
- [ ] Write the migration (Global Constraints) at the next free version.
- [ ] `OnboardingStep`: the four steps. `OnboardingDraftEntity`: the twelve fields with KDoc (a skipped question
  leaves null / false; the owner-data deletion rule is unchanged).
- [ ] Failing tests first: `OnboardingRulesTest` `AC1 - asks furniture for residential types but land` and
  `AC5 - asks amenities for every type but a building sale`, over every `(category, type, listingType)` that
  `propertyTypes` offers. `OnboardingAmenityTest`: the group order and labels (verbatim list above), `byKey`, and
  `set`/`isSet` round-tripping each entry on a draft without touching another field.
- [ ] Implement `OnboardingRules.asksFurniture`, `asksAmenities`, `FURNITURE_CHOICES`, `furnitureLabel`, and
  `OnboardingAmenity`.
- [ ] Verify: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingRulesTest,OnboardingAmenityTest'
  -Dsurefire.failIfNoSpecifiedTests=false`.

### Task 2: Copy, actions and the in-place reply

- [ ] `OnboardingActions`: `furniture(type)` → `furniture:FULLY_FURNISHED`, `amenity(a)` → `amenity:<key>`,
  `VALIDATE`. Add `OnboardingEdit.AMENITIES("amenities")` after `FACTS`. `OnboardingActionsTest` /
  `TelegramOnboardingMappingTest`: the round trip and the 64-byte bound for every new action.
- [ ] `ChatReply.inPlace` with its `init` check (one message, no answer line) and KDoc.
- [ ] Failing `OnboardingCopyTest` cases, then `OnboardingCopy`:
  - `AC1 - furniture prompt`: `FACTS_META`, `Meublé ?`, buttons *Meublé* (`furniture:FULLY_FURNISHED`),
    *Non meublé*, *Passer* (`SKIP`); the asking line is emphasized (`question(...)`).
  - `AC2 / AC3 - toggle prompt` (`amenitiesPrompt(group, draft)`): `AMENITIES_META`, the asking line, one button per
    `OnboardingAmenity.of(group)` labelled `✓ <label>` when `isSet`, else `<label>`, then *Valider* (`VALIDATE`) when
    any is set, else *Passer* (`SKIP`).
  - `AC8 - toggle refusal`: one message `AMENITIES_META\nChoisissez une ou plusieurs réponses avec les boutons.\n<asking
    line>`, with the asking line still the emphasized last line and the ticks kept (`amenities-water-typed`).
  - `AC4 - access prompt`: `AMENITIES_META`, `Comment accède-t-on au bien ?`, the three access buttons, *Passer*.
  - The answer line of a toggle question: `selectedLabels(group, draft)` joined with `, ` in button order, or
    `SKIP_LABEL`.
  - `AC6 - recap` (`recap`): after the key-facts lines (or `Informations clés : Non renseignées`):
    - `Meublé : <label>` when `asksFurniture` and answered;
    - when `asksAmenities`: `Eau : …`, `Électricité : …`, `Accès : …` for the groups answered, or the single line
      `Équipements : Non renseignés` when none of the three is;
    - nothing for a question the type does not ask.

    Compare with the states `recap`, `recap-amenities-none` and `recap-sale`.
  - `AC6 - picker` (`editPickerPrompt(listingType, amenities: Boolean)`): `Équipements` right after
    `Informations clés` when `amenities` (`recap-modify`, `recap-modify-sale`); every caller passes
    `OnboardingRules.asksAmenities(draft.listingType, draft.propertyType)`.
  - `AMENITIES_UPDATED = "Équipements mis à jour."`, `editLabel(AMENITIES) = "Équipements"`.
- [ ] `OnboardingDraftSummary.stepNumber`: the four steps → 4 (`OnboardingDraftSummaryTest`).
- [ ] Verify with the fast command on `OnboardingCopyTest,OnboardingActionsTest,TelegramOnboardingMappingTest,
  OnboardingDraftSummaryTest`.

### Task 3: The conversation

In `OnboardingConversationService`, failing unit tests first (`OnboardingConversationServiceTest` for the rental,
`OnboardingSaleConversationServiceTest` for the sale), each named after its criterion:

- [ ] **After the key facts.** Replace `advanceFromFacts` with one helper that picks the next question from the rules:
  `FURNITURE` when `asksFurniture`, else `AMENITIES_WATER` when `asksAmenities`, else the price (`SALE_PRICE` or
  `RENT`, as today). The furnishing answer goes on to the amenities-or-price helper, and the access answer to the
  price. Today's `area → rent` / `area → sale price` tests change accordingly (AC1, AC5).
- [ ] **`FURNITURE` (AC1).**
  - `furniture:<name>` of `FURNITURE_CHOICES` stores the furnishing and answers `Réponse : <label>`; `SKIP` stores
    null (keeps the current one while editing) and answers `Réponse : Passer`.
  - Any other action is stale: touch and re-send the prompt. Typed text: touch and re-send the prompt.
- [ ] **`AMENITIES_WATER` / `AMENITIES_ELECTRICITY` (AC2, AC3, AC8).**
  - `amenity:<key>` of the step's group flips that boolean, saves, and returns `inPlace = true` with the prompt
    re-rendered from the saved draft. A key of another group is stale.
  - `VALIDATE` or `SKIP` keeps the selection and moves on (water → electricity → access) with the answer line of the
    selection.
  - Typed text: touch, then the refusal prompt (nothing saved).
  - Resume (`RESUME`) and `prompt()` render the stored ticks.
- [ ] **`AMENITIES_ACCESS` (AC4).**
  - `amenity:<key>` of the access group sets that one and clears the other two; `SKIP` clears all three (keeps them
    while editing). Then the price, or the recap while editing.
  - Typed text re-sends the prompt.
- [ ] **Edits (AC6).**
  - *Informations clés*: after the area (answered or *Passer*), `FURNITURE` (`editing`) when `asksFurniture`, else
    `finishEdit(FACTS_UPDATED)`. `FURNITURE` while editing ends with `finishEdit(FACTS_UPDATED)` (`recap-edited-facts`).
  - `OnboardingEdit.AMENITIES` → `AMENITIES_WATER` (`editing`). The walk goes water → electricity → access, then
    `finishEdit(AMENITIES_UPDATED)` (`recap-edited-amenities`).
  - `allowsEdit` also requires `asksAmenities` for `AMENITIES`, and the picker is built with the same flag.
- [ ] `changingTransaction` and the type edit keep today's paths. They never walk the new questions. The recap and the
  creation apply the rules to the final type (Review Focus 2).
- [ ] Update the class KDoc: the four questions, the in-place toggle reply, the rules.
- [ ] Verify with the fast command on the two conversation tests.

### Task 4: Telegram adapter and creation

- [ ] `OnboardingTelegramCallbackHandler`, failing test first (`AC2 - a toggle edits the tapped message in place and
  sends nothing else`):
  - when `reply.inPlace`, answer the callback with an empty toast, then call
    `client.editMessageText(chat.id, message.messageId, outgoing.text, outgoing.buttons, outgoing.entities)` with the
    mapped single message, and send no message;
  - otherwise today's path, unchanged;
  - a failing edit is only logged, with the `OK` outcome kept.

  Update its KDoc.
- [ ] `OnboardedMandate` gets `furnitureType: FurnitureType? = null` and the eleven booleans (`= false`).
  `MandateService.createOnboarded` maps them onto `MandateEntity`. Update its KDoc. Test in `MandateServiceTest`:
  `AC7 - createOnboarded stores the furnishing and amenities`.
- [ ] `OnboardingCreationTransaction` passes `draft.furnitureType` when `asksFurniture(draft.propertyCategory,
  draft.propertyType)`, else null, and each `OnboardingAmenity.isSet(draft)` when `asksAmenities(draft.listingType,
  draft.propertyType)`, else false. Update its KDoc. Tests in `OnboardingCreationTransactionTest`:
  - `AC7 - stores the answers on the mandate`;
  - `AC7 - drops answers the final type does not ask`: a draft with `furnitureType` and `waterWell`, whose type
    became `OFFICE`, then a `BUILDING` sale.

### Task 5: Through the webhook (MySQL)

- [ ] Update `AbstractTelegramOnboardingEndpointTest`'s walks to pass the new questions (parameters for the answers,
  *Passer* by default), so every existing endpoint test still reaches its recap.
- [ ] `TelegramOnboardingAmenitiesEndpointTest`: one test per criterion, asserting the sent / edited Telegram payloads
  (mocked `TelegramClient`, as the sibling tests do) and the saved draft:
  - `AC1 - an apartment asks Meublé after the area, an office does not`;
  - `AC2 - water toggles edit the same message and Valider moves on`;
  - `AC3 - electricity toggles then access`;
  - `AC4 - access answers and asks the rent`;
  - `AC5 - a building sale goes from the area to the sale price`;
  - `AC6 - recap lines and the Équipements edit walk`;
  - `AC8 - resume keeps the ticks, typed text is refused, a legacy draft at RENT reaches the recap with Équipements :
    Non renseignés`.
- [ ] `TelegramOnboardingConfirmEndpointTest` / `TelegramOnboardingSaleConfirmEndpointTest`:
  `AC7 - the confirmed mandate and its draft listing carry the answers`. Reload `MandateEntity` and `ListingEntity`:
  `furnitureType`, the ticked booleans true, every other amenity false. Add a skipped-everything case: null / false.
- [ ] Full verification: `mvn -pl modules/ndopify-server -am verify` (ktlint, the whole suite with MySQL and SMTP, the
  JaCoCo gate).

## QA

```yaml
- ac: AC1
  type: manual
  title: "Meublé ? is asked after the area for an apartment, not for an office"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /ajouter, tap \"Location\", \"Résidentiel\", \"Appartement\"."
    - "Tap the suggested city, then a neighbourhood."
    - "Tap \"3\", \"2\", then type \"120\"."
    - "Check the bot's question, then tap \"Non meublé\"."
    - "Send /annuler. Send /ajouter, tap \"Location\", \"Commercial\", \"Bureau\", the city, a neighbourhood."
    - "Tap \"Passer\" on the rooms and bathrooms questions and type \"80\" for the area."
  expect:
    - "After \"120\", the bot asks \"Meublé ?\" under \"Étape 4 sur 8 · Informations clés (optionnel)\" with the buttons \"Meublé\", \"Non meublé\" and \"Passer\"."
    - "After the tap, the question shows \"Réponse : Non meublé\" and has no buttons, and the bot asks \"Quel accès à l'eau ? (plusieurs choix possibles)\"."
    - "For the office, after \"80\" the bot asks \"Quel accès à l'eau ? (plusieurs choix possibles)\" directly: no \"Meublé ?\" question."
  prototype: docs/prd/004-telegram-property-onboarding/prototype/onboarding.html
  note: "Compare with the states facts-furniture and amenities-water-commercial."
- ac: AC2
  type: manual
  title: "Eau ticks choices in place on the same message, and Valider moves on"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /ajouter, tap \"Location\", \"Résidentiel\", \"Appartement\", the city, a neighbourhood, then \"Passer\" three times and \"Passer\" on \"Meublé ?\"."
    - "On \"Quel accès à l'eau ? (plusieurs choix possibles)\", tap \"Compteur d'eau\"."
    - "Tap \"Forage\", then tap \"Forage\" again, then tap \"Forage\" once more."
    - "Tap \"Valider\"."
  expect:
    - "The question first offers \"Compteur d'eau\", \"Compteur d'eau individuel\", \"Citerne\", \"Forage\" and \"Passer\"."
    - "Each tap changes the same message: no new bot message appears; the tapped choice reads \"✓ Compteur d'eau\" and the last button reads \"Valider\"."
    - "The second tap on \"Forage\" removes its \"✓\"; the third puts it back."
    - "After \"Valider\", the question shows \"Réponse : Compteur d'eau, Forage\" and has no buttons, and the bot asks \"Quel accès à l'électricité ? (plusieurs choix possibles)\"."
  prototype: docs/prd/004-telegram-property-onboarding/prototype/onboarding.html
  note: "Compare with amenities-water, amenities-water-ticked and amenities-water-unticked."
- ac: AC3
  type: manual
  title: "Électricité ticks choices in place, and Passer with nothing ticked moves on to Accès"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /ajouter, tap \"Location\", \"Résidentiel\", \"Appartement\", the city, a neighbourhood, then \"Passer\" on every question up to \"Quel accès à l'électricité ? (plusieurs choix possibles)\"."
    - "Tap \"Groupe électrogène\", then tap it again."
    - "Tap \"Passer\"."
  expect:
    - "The question offers \"Compteur électrique\", \"Compteur électrique individuel\", \"Groupe électrogène\", \"Panneaux solaires\" and \"Passer\"."
    - "The first tap shows \"✓ Groupe électrogène\" and \"Valider\" on the same message; the second tap brings back \"Groupe électrogène\" and \"Passer\"."
    - "After \"Passer\", the question shows \"Réponse : Passer\" and the bot asks \"Comment accède-t-on au bien ?\"."
  prototype: docs/prd/004-telegram-property-onboarding/prototype/onboarding.html
  note: "Compare with amenities-electricity and amenities-electricity-ticked."
- ac: AC4
  type: manual
  title: "Accès is a single choice and leads to the price"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /ajouter, tap \"Location\", \"Résidentiel\", \"Appartement\", the city, a neighbourhood, then \"Passer\" on every question up to \"Comment accède-t-on au bien ?\"."
    - "Tap \"Piste accessible à pied seulement\"."
  expect:
    - "The question offers \"Route bitumée\", \"Piste accessible en voiture\", \"Piste accessible à pied seulement\" and \"Passer\", one per row, each label readable in full."
    - "After the tap, the question shows \"Réponse : Piste accessible à pied seulement\" and has no buttons, and the bot asks \"Quel est le loyer mensuel ? Ex. : 150K FCFA\"."
  prototype: docs/prd/004-telegram-property-onboarding/prototype/onboarding.html
  note: "Compare with amenities-access and rent. Run it on a phone: the long labels must not be cut off."
  viewports: [mobile]
- ac: AC5
  type: covered
  title: "A building sold as a whole skips the four questions"
  note: "The rule is the server's alone (OnboardingRules.asksFurniture / asksAmenities); the webhook test AC5 proves the transition and nothing on TEST can change it."
- ac: AC6
  type: manual
  title: "The recap shows the answers, and Modifier › Équipements edits them"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot"
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /ajouter, tap \"Location\", \"Résidentiel\", \"Appartement\", the city, a neighbourhood; tap \"3\", \"2\", type \"120\"; tap \"Non meublé\"."
    - "On Eau tap \"Compteur d'eau\", \"Forage\", \"Valider\"; on Électricité tap \"Compteur électrique\", \"Groupe électrogène\", \"Valider\"; on Accès tap \"Route bitumée\"."
    - "Complete the rent answers (\"150K FCFA\", \"2\", \"1\", \"12 mois\", \"Maintenant\"), the owner (Prénom \"Test\", Nom \"QA\", E-mail \"qa.834-ac6@exemple.test\", Numéro WhatsApp \"6 90 00 00 43\") and tap \"Passer\" on the photos."
    - "Read the recap, tap \"Modifier\", then \"Équipements\"."
    - "On Eau tap \"Valider\"; on Électricité tap \"Valider\"; on Accès tap \"Piste accessible en voiture\"."
    - "Tap \"Annuler\" on the attestation."
  expect:
    - "The recap shows, after \"Surface : 120 m²\": \"Meublé : Non meublé\", \"Eau : Compteur d'eau, Forage\", \"Électricité : Compteur électrique, Groupe électrogène\", \"Accès : Route bitumée\"."
    - "The Modifier picker shows \"Équipements\" right after \"Informations clés\"."
    - "\"Équipements\" opens the water question with \"✓ Compteur d'eau\", \"✓ Forage\" and \"Valider\"."
    - "After the access tap, the bot sends \"Équipements mis à jour.\" and a recap with \"Accès : Piste accessible en voiture\" and the other lines unchanged."
  prototype: docs/prd/004-telegram-property-onboarding/prototype/onboarding.html
  note: "Compare with recap, recap-modify, recap-edit-amenities-water and recap-edited-amenities. Annuler discards the draft, so nothing is created."
- ac: AC7
  type: manual
  title: "The confirmed mandate shows the furnishing and amenities in Partner Central"
  as: "a linked, KYC-verified agent of the TEST tenant, in a private chat with the Ndopify bot, signed in to Partner Central on TEST as the same agent"
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /ajouter and answer as in AC6 up to the recap (owner E-mail \"qa.834-ac7-<today's date and time>@exemple.test\")."
    - "Tap \"Confirmer\", then \"Voir le mandat\"."
    - "On the mandate page, open the property's details."
  expect:
    - "The bot answers \"Mandat créé.\" with \"Voir le mandat\"."
    - "The mandate page shows the property as \"Non meublé\"."
    - "Its amenities list \"Compteur d'eau\", \"Forage\", \"Compteur électrique\", \"Groupe électrogène\" and \"Route bitumée\", and no other water, electricity or access item."
  note: "A new owner e-mail each run keeps it re-runnable. The listing's own sections are checked by the confirm webhook test (AC7); this check is about the Mandate as Partner Central reads it on TEST."
- ac: AC8
  type: covered
  title: "Resume keeps the ticks, typed text is refused, earlier drafts still finish"
  note: "Draft persistence and step logic decided by the server; covered by the AC8 webhook test against MySQL (resume, typed refusal, legacy draft at RENT). TEST adds no behaviour of its own."
```
