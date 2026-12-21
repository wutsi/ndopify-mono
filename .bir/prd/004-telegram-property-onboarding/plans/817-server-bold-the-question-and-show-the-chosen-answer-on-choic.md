# Server bold the question and show the chosen answer on choice prompts in chat onboarding (#817) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #817 · **Epic:** #748 (PRD-004) · **Prerequisites:** #749, #750, #751, #752, #753, #783, #786, #793, #818, #819 (all merged on `main`)
**Base:** 64f702a8f8881ad724a2f6467bddd5b9c4fa84fc
**Builds on:** none

**Goal:** In the Telegram chat onboarding conversation, every prompt that asks for an answer shows its asking text in
bold (progress/title and extra confirmation, resume or draft-summary lines regular); when the Agent taps an inline
button that answers the question, the bot edits that question message to append a regular `Réponse : <label>` line
with the tapped button's visible label and removes its keyboard while the question stays bold; navigation/back and
utility taps only remove the keyboard; typed answers and non-question messages stay unchanged; `/position` and the
server's other Telegram notifications are untouched.

**Architecture:** `modules/ndopify-server` only, extending the channel-neutral onboarding conversation
(`ChatModels`, `OnboardingCopy`, `OnboardingConversationService`) and its Telegram adapter
(`TelegramOnboardingMapping`, `OnboardingTelegramCallbackHandler`, `TelegramClient`, `TelegramUpdateHandler`).
`ChatMessage` gains emphasis spans (`ChatSpan`) mapped to Telegram **message entities** of type `bold` on
`sendMessage`; `ChatReply` gains an optional `answerLine` that the conversation service sets for accepted answer
actions; the callback handler edits the tapped message with the same text, the callback message's existing entities
(so the bold question survives) and the appended `Réponse : <label>` line, then removes the keyboard. No message-id
tracking or persistence is added: the tap carries the message text and entities; a typed answer is already the
Agent's own message.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Telegram Bot API message entities, JUnit 5 + `kotlin.test`,
`mockito-kotlin`, `MockitoBean`, Maven with ktlint and JaCoCo.

**Spec:** [story #817](https://github.com/wutsi/ndopify-mono/issues/817) — its enriched body (acceptance criteria
AC1–AC5, prototype mapping, dependencies, risks, assumptions) is the design artifact. `UI: yes` comes from
[PRD-004](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/README.md)
(status `ready`, Prototype column set). The approved prototype is
[`onboarding.html`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/prototype/onboarding.html),
with its design note
[`README.md`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/prototype/README.md)
and hub
[`index.html`](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/prototype/index.html).
The approved #817 delta maps AC1 to bold asking text on every onboarding question prompt (`entry`, `type`,
`type-more`, `city`, `city-list`, `neighbourhood*`, the `facts-*` chain, `rent`, deposit/advance/lease-term,
`availability*`, `sale-price`, `owner-*`, `photos`, `recap-modify*`, `draft-exists`, `resumed`), with progress/title,
`Disponible à partir du …`, `Reprenons : …` and draft-summary lines regular and non-question messages unchanged;
AC2 to the choice-tap states showing `Réponse : <label>` on the edited question message with its keyboard removed
(`type`, `city`, `city-list`, `neighbourhood*`, `facts-*`, `rent`, `availability-now/one-month/three-months/other`,
`sale-price`, `recap-edit-*`, `recap-edited*`, `recap-edit-sale-price`, `recap-change-transaction`,
`recap-to-location`, `recap-to-sale`, `resumed`, `draft-discarded`, `expired`); AC3 to the navigation/utility states
(`recap-modify*`, `photos-skipped`, `confirm-failed`, `handoff*`, `cancelled`, `expired`, `type-more`); AC4 to the new
representative state `recap-edit-answer-kept` and the edit walks (`recap-edit-facts-*`, `recap-edit-owner-*`,
`recap-edit-sale-price`, `recap-to-location`, `recap-to-sale`); AC5 to the untouched `position.html` and the
non-onboarding Telegram notifications. The PRD §9 Decisions table records `Prototype delta, #817`. The standing
prototype `docs/prototype/server/telegram-onboarding/` on `main` is mirrored from the approved PRD-004 prototype in
Task 5 (`onboarding.html`, `index.html`, `README.md`; `position.html`, CSS and JS unchanged). The previous slices'
plans are the baseline for every existing interface: [819
plan](819-server-show-a-single-acknowledgement-per-photo-batch-in-chat.md), [818
plan](818-server-show-a-national-whatsapp-example-and-unblock-numbers.md), [793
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
  `modules/ndopify-server` only — the channel-neutral chat models/copy, the onboarding conversation service, the
  Telegram mapping/client/update handler/callback handler, their tests, and the standing prototype sync
  `docs/prototype/server/telegram-onboarding/{onboarding.html,index.html,README.md}`. No `ndopify-dto`, REST endpoint,
  web app, e-mail template, Flyway migration, `TenantEntity`/`Tenant` field or configuration key, `AGENTS.md`,
  `GLOSSARY.md`, `pom.xml`, CLI, PRD `README.md` or PRD index change; never narrate the feature in `AGENTS.md`.
  Follow [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and
  [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md):
  UI copy French, code/comments/KDoc/tests English; `kotlin.test` assertions and `mockito-kotlin` mocks; tests mirror
  the main package. No new dependency.
- **Baseline #818 and #819 on `main` (DRY-1, API-5):** this plan is written against the code now on `main`, which
  already includes both merged slices (`#818`: commits `015ec90d8`, `1fc46f36a`, `3fc6fa1fb`, `3e2306237`; `#819`:
  commits `58de56b39`, `912bee684`, `1b0de851e`, `92bf26975`); do not reimplement their work. #818: the owner
  WhatsApp question and refusal use `TenantFormatter.phoneExample()` (national format) and the owner prompt inserts
  U+2060 word joiners (`OnboardingCopy.chatPhoneExample`); the bold asking line includes the example exactly as
  #818's copy renders it. #819: `TelegramClient.sendMessage` returns the sent message id (`Long?`) and gains this
  plan's optional `entities` parameter after `buttons` keeping that return; `ChatModels` keeps
  `PhotoReply`/`PhotoAcknowledgement`; `OnboardingConversationService.onPhoto` keeps returning `PhotoReply?` and its
  photo-step clearing of `photoAckMessageId`; `OnboardingDraftEntity.photoAckMessageId` and its migration are
  untouched; `OnboardingTelegramCommand`'s acknowledgement send/update/record path is untouched (its acknowledgement
  messages are not question prompts and carry no entities); the endpoint test helper keeps #819's
  `EditedMessage`/`editedMessages()` and its id-returning `sendMessage` stub, extended for the fourth `entities`
  argument. The #819 photo tests (`OnboardingPhotoConversationTest`,
  `TelegramOnboardingPhotosEndpointTest`, `TelegramOnboardingDraftLifecycleEndpointTest`) stay green: no assertion is
  loosened, only the accepted-action expectations and the mock arity are updated where this plan changes them.
- **Approved prototype and copy truth (DS-4, DS-5, DRY-1, WEB-5, PRIV-22, KISS-5):** port the approved delta's
  copy only; no prompt or state is redesigned. Exact user-visible strings:
  - the answer line is `Réponse : <label>` (one space after the colon), `<label>` the visible text of the tapped
    button (samples: `Réponse : Location`, `Réponse : Vente`, `Réponse : Résidentiel`, `Réponse : Commercial`,
    `Réponse : Appartement`, `Réponse : Yaoundé`, `Réponse : Autre ville`, `Réponse : Bastos`, `Réponse : Autre
    quartier`, `Réponse : 3`, `Réponse : 2`, `Réponse : Passer`, `Réponse : Maintenant`, `Réponse : 1 mois`,
    `Réponse : 3 mois`, `Réponse : Autre date`, `Réponse : Reprendre`, `Réponse : Recommencer`, `Réponse :
    Informations clés`, `Réponse : Propriétaire`, `Réponse : Loyer`, `Réponse : Prix de vente`, `Réponse :
    Transaction`);
  - every onboarding prompt that asks for an answer has its asking text in bold; the progress/title line
    (`Étape X sur 8 · …`, `Récapitulatif`, `Brouillon en cours`, `Ajouter un bien`) and any extra confirmation line
    (`Disponible à partir du … .`), `Reprenons : …` line and draft-summary lines stay regular; examples on the
    question line stay bold with it; the whole draft-resume line (`Reprendre ou recommencer ? Recommencer efface ce
    brouillon.`) is bold; the optional photos prompt, the edit-picker question (`Que voulez-vous modifier ?`) and
    the other-types prompt (`Autres types de bien :`) are bold;
  - acknowledgements/updates, refusals/errors, photo count/limit/invalid notices, the recap and attestation, and
    cancellation/expiry, unavailable/failed-confirmation and handoff messages stay regular and unchanged;
  - answer buttons (append `Réponse : <label>`): transaction, category, property type, city (registered or list),
    neighbourhood (sector/list/search), *Autre ville*, *Autre quartier*, rooms and bathrooms values, *Passer* on
    rooms/bathrooms/area, availability choices (including *Autre date*), *Reprendre*/*Recommencer*, edit-picker
    field choices;
  - navigation/utility buttons (remove the keyboard, append nothing, keep the message text/weight):
    *Retour*, *Retour au récapitulatif*, *Confirmer*, *Modifier*, *Annuler*, *Continuer*, *Réessayer*, *Passer* on
    the photos prompt, *Ajouter un bien*, *Ajouter un autre bien*, *Autre type* (opens the other-types list) and
    link buttons (*Voir le mandat*, *Vérifier mon identité*, *Ouvrir Partner Central*, *Ouvrir la discussion
    privée*); typed answers leave the bot's question message unedited.
  All user-visible strings live in `OnboardingCopy`; no label is duplicated between a button and its answer.
- **Formatting transport (SEC-2, KISS-1, DRY-1, DEEP-2):** carry bold as Telegram message **entities**
  (`type: "bold"`, UTF-16 `offset`/`length`) — never `parse_mode` HTML/Markdown and never markup characters in the
  plain text. `ChatMessage.text` stays the plain text every channel gets; `ChatMessage.emphasis` holds the bold
  spans; the Telegram mapping turns spans into entities on `sendMessage`, and the callback handler re-uses the
  tapped message's existing entities on `editMessageText` while appending the regular answer line (offsets of the
  original text stay valid). No escaping issue, no new dependency, no formatting leaks into `/position` or other
  botlets.
- **Layer boundaries and privacy (TEN-2, TEN-3, SEC-4, PRIV-13, PRIV-19, API-3, DATA-3, YAGNI-4):**
  `OnboardingCopy`, `ChatModels` and `OnboardingConversationService` import no Telegram type; the position capture
  (`PositionCaptureService`) is untouched and its replies keep no emphasis and a null `answerLine`; the callback
  handler keeps setting `TenantContext` and reopening the session as today; logs carry only action/outcome, never the
  chat id, message text, answer label, owner data or token; test fixtures stay synthetic; no schema, DTO, endpoint
  or configuration change; no message-id tracking, persisted field or idempotency store is added.
- **Tests and verification (TDD-1, TDD-2, TDD-4, TDD-8, KISS-5, DEEP-5):** every acceptance criterion AC1–AC5 has
  at least one unit, service or webhook integration test named `AC<n> - …`; update the existing assertions whose
  accepted-action reply now carries `answerLine` (wrap the expected reply with `OnboardingCopy.answering(expected,
  label)`) and every mock stub/verification of `TelegramClient.sendMessage`/`editMessageText` for the new optional
  `entities` parameter (grep both methods under `src/test/kotlin`: pass `outgoing.entities`, `emptyList()` or
  `any()` for the trailing list). Focused command:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`;
  final `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + JaCoCo; endpoint tests need local MySQL
  root/no password and GreenMail on 3025, lock `db`); format with
  `mvn -pl modules/ndopify-server antrun:run@ktlint-format` if ktlint complains. No new dependency.
- **Standing prototype baseline (DS-5, DOC-3):** Task 5 mirrors the approved PRD-004 prototype delta into
  `docs/prototype/server/telegram-onboarding/onboarding.html`, `index.html` and `README.md` from `origin/bir`
  (`.bir/prd/004-telegram-property-onboarding/prototype/`), copy-only. `position.html` and `assets/**` are unchanged;
  never serve or delete the baseline.
- **Domain language (DOC-2, DRY-1):** new identifiers use `GLOSSARY.md` terms — `Agent`, `Listing mandate`, `Listing
  type`, `Chat onboarding`, `Owner`, `Property`, `Listing`, `Attestation`; the existing approved UI copy
  (`Étape 1 sur 8 · Transaction`, `Location ou vente ?`, etc.) is kept verbatim because this story does not rename
  it. No glossary edit.

## Review Focus

1. **A bold range is off by one line or shifted.** Every prompt's emphasis must cover exactly its last line (the
   asking text), never the progress/title line, the `Disponible à partir du …` confirmation, `Reprenons : …` or the
   draft summary; resume's `withResumed` must shift the span past the inserted line; the photos prompt, edit picker,
   draft-resume line and category prompt follow the same rule. Pinned by the AC1 copy and resumed-prompt tests.
2. **An answer is appended on the wrong tap, missing, or on a typed answer.** The classification is per action:
   all answer buttons of AC2 (including *Autre ville*, *Autre quartier*, *Autre date*, *Passer* on key facts,
   *Reprendre*/*Recommencer*, edit-picker fields) set `answerLine` with the tapped button's own label; navigation
   and utility taps (AC3) and typed/invalid/stale replies leave `answerLine` null. Pinned by the AC2/AC3 service
   and callback handler tests.
3. **The edited question loses its bold or its answer line's weight.** The callback edits the tapped message with
   the callback message's text and its existing `bold` entities (offsets unchanged), appends `Réponse : <label>`
   after a newline outside every entity, and removes the keyboard; a message without entities still gets the plain
   answer line; callback message text null is handled. Pinned by the AC2 mapping/handler tests.
4. **Formatting leaks outside chat onboarding.** `PositionCaptureService` replies, other botlets' `TelegramOutgoing`
   and non-question onboarding messages carry no entities and no answer line; `TelegramClient` omits `entities`
   when empty so existing plain payloads are byte-for-byte unchanged. Pinned by AC5 and existing payload tests.
5. **Changing an answer rewrites history.** `Modifier` sends a new prompt; the earlier question message is never
   edited again, the new prompt's tap appends its own answer line, and the recap reflects the changed value with no
   creation before *Confirmer*. Pinned by AC4 service/handler/webhook tests.
6. **Two sources for a button label.** The label shown on a button and its `Réponse : <label>` come from one
   builder (`OnboardingCopy` label helpers, `OnboardingRules`/`transactionLabel`); a change to one must not leave
   the other stale. Pinned by the copy and service label tests.

---

## File Structure

**Production (under `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/`):**

- `onboarding/server/conversation/ChatModels.kt` — `ChatSpan(start, end)`, `ChatMessage.emphasis`,
  `ChatReply.answerLine`; clear KDoc that spans are channel-neutral bold ranges and `answerLine` is the line to
  append to the tapped prompt when the turn accepted an answer. Keeps #819's `PhotoReply`/`PhotoAcknowledgement`
  unchanged.
- `onboarding/server/conversation/OnboardingCopy.kt` — private `question(text, buttons)` prompt builder marking
  the asking (last) line; all prompt builders return emphasized messages; `answerLine(label)` / `answering(reply,
  label)`; shared label builders `availabilityLabel`, `editLabel`, `OTHER_CITY_LABEL`, `OTHER_NEIGHBOURHOOD_LABEL`;
  `draftExistsPrompt(summary, step)`; button builders reuse the same label helpers; non-question builders keep
  `ChatMessage(...)` with no emphasis. Keeps #818's national, U+2060-joined owner WhatsApp example
  (`chatPhoneExample`) and the refusal untouched; the bold asking line includes that example as rendered.
- `onboarding/server/service/OnboardingConversationService.kt` — attach `OnboardingCopy.answering(reply, label)`
  on every accepted answer action; reuse `OnboardingCopy.draftExistsPrompt`; `withResumed` shifts the emphasis span
  past the inserted `Reprenons : …` line; no Telegram import. Keeps #819's `PhotoReply?` `onPhoto` return,
  `recordPhotoAcknowledgement`, the `photoAckMessageId` clearing on leaving the photo step and the empty at-cap
  reply; no `onPhoto` reply gains an `answerLine`.
- `onboarding/server/telegram/TelegramOnboardingMapping.kt` — map `ChatMessage.emphasis` to
  `TelegramMessageEntity(type = "bold", offset = start, length = end - start)` in `toOutgoing`;
  `TelegramEditedMessage(text, entities)` + `editedMessage(message, answerLine)` (append the answer line after the
  message text, keep the message's entities).
- `onboarding/server/telegram/OnboardingTelegramCallbackHandler.kt` — edit the tapped message through
  `TelegramOnboardingMapping.editedMessage(message, reply.answerLine)` passing `emptyList()` buttons and the edited
  entities to `client.editMessageText`; send each mapped reply message with its `outgoing.entities` too
  (`client.sendMessage(chat.id, outgoing.text, outgoing.buttons, outgoing.entities)`); a failing edit is still only
  logged.
- `platform/telegram/model/TelegramModels.kt` — `TelegramMessageEntity(type, offset, length)` and
  `TelegramMessage.entities`.
- `platform/telegram/TelegramCommand.kt` — `TelegramOutgoing.entities` default empty.
- `platform/telegram/TelegramClient.kt` — optional `entities` parameter on `sendMessage` (keeping #819's `Long?`
  return) and `editMessageText`; payload includes `entities` only when non-empty (`type`, `offset`, `length` maps).
- `platform/telegram/TelegramUpdateHandler.kt` — pass `outgoing.entities` to `sendMessage`.

**Standing prototype (mirrored copy-only in Task 5):**

- `docs/prototype/server/telegram-onboarding/onboarding.html` — 95 states: bold asking text on every prompt,
  chosen-answer `Réponse : <label>` edits on choice taps, new representative state `recap-edit-answer-kept`.
- `docs/prototype/server/telegram-onboarding/index.html` — state index includes `recap-edit-answer-kept` and the
  bold/answer note.
- `docs/prototype/server/telegram-onboarding/README.md` — the #817 delta sections of the approved design note.
- `position.html`, `assets/**` — unchanged.

**Tests (under `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/`):**

- `onboarding/server/conversation/OnboardingCopyTest.kt` — AC1 emphasized prompts and regular non-prompts, AC2
  `answerLine`/`answering` and shared labels, `draftExistsPrompt`.
- `onboarding/server/service/OnboardingConversationServiceTest.kt` — AC1 resumed emphasis, AC2 rental/choice and
  edit-picker/draft labels, AC3 navigation/utility/typed no `answerLine`, AC4 changed answer.
- `onboarding/server/service/OnboardingSaleConversationServiceTest.kt` — AC2 sale choice labels (Vente, category,
  type, city/neighbourhood, availability, sale edit picker) and updated accepted-action expectations.
- `onboarding/server/service/OnboardingSaleEditTransactionTest.kt` — AC4 transaction change and sale edit walks
  carry the new prompt's answer line; updated expectations.
- `onboarding/server/service/OnboardingDraftLifecycleConversationTest.kt` — AC2 Reprendre/Recommencer labels and
  the resumed bold question; updated expectations (including the `rooms`/`bathrooms` accepted actions and the
  `RESTART` reply).
- `onboarding/server/service/OnboardingPhotoConversationTest.kt` — #819's photo tests; only the accepted-action
  expectations (`edit(TRANSACTION)`, `transaction(SALE)`, `edit(RENT)`, `edit(PHOTOS)`) are updated to
  `OnboardingCopy.answering(...)`; every #819 photo assertion stays as it is.
- `onboarding/server/service/PositionCaptureServiceTest.kt` — AC5 no emphasis or answer line on position replies.
- `onboarding/server/telegram/TelegramOnboardingMappingTest.kt` — AC1 emphasis → bold entity, AC2 edited message
  keeps entities + appends answer, AC5 plain/position mapping has no entities.
- `onboarding/server/telegram/OnboardingTelegramCallbackHandlerTest.kt` — AC2 answered tap edits text/entities,
  AC3/AC4 utility/stale tap edits no answer, bold entities preserved.
- `platform/telegram/TelegramClientTest.kt`, `platform/telegram/TelegramUpdateHandlerTest.kt` — AC1 `entities`
  payload and forwarding; existing plain payloads unchanged.
- `onboarding/server/endpoint/AbstractTelegramOnboardingEndpointTest.kt` + `TelegramOnboardingEntryEndpointTest.kt`,
  `TelegramOnboardingConversationEndpointTest.kt`, `TelegramOnboardingSaleEndpointTest.kt` and the other onboarding
  endpoint tests — `SentMessage.entities`, capture of the new argument, AC1/AC2/AC4 webhook flows.
- `mandate/server/bot/TelegramAssignmentCallbackHandlerTest.kt` and the assignment endpoint tests — matcher arity
  update for the optional `entities` parameter only.
- `onboarding/server/telegram/OnboardingTelegramCommandTest.kt` — expected outgoing built through the mapping;
  touch only if a hand-built expected reply misses the new bold entity.

---

### Task 1: Channel-neutral emphasis, answer line and shared labels in the copy

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/ChatModels.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt`

**Interfaces:**
- Produces `ChatSpan(start: Int, end: Int)`, `ChatMessage(text, buttons, emphasis: List<ChatSpan> = emptyList())`,
  `ChatReply(messages, answerLine: String? = null)`.
- Produces `OnboardingCopy.answerLine(label: String): String`,
  `OnboardingCopy.answering(reply: ChatReply, label: String): ChatReply`,
  `OnboardingCopy.availabilityLabel(choice: AvailabilityChoice): String`,
  `OnboardingCopy.editLabel(edit: OnboardingEdit): String`, `OnboardingCopy.OTHER_CITY_LABEL`,
  `OnboardingCopy.OTHER_NEIGHBOURHOOD_LABEL`, `OnboardingCopy.draftExistsPrompt(summary: String, step: Int): ChatMessage`.
- Consumes nothing new. The types are in-process pure values (DEEP-5: tested through the copy objects, no fake). Two
  alternatives were weighed (DEEP-7): embedding HTML/Markdown in `text` (rejected — the Telegram callback carries
  plain text, so an edited question would lose its bold and every channel would see markup) and a boolean "bold the
  last line" flag (rejected — it couples a channel to a line layout); explicit `ChatSpan` ranges keep the copy in
  control and the adapter generic, mapped to Telegram bold entities in Task 3.

- [ ] **Step 1: Write the failing `OnboardingCopyTest` cases.**

  Add to `OnboardingCopyTest`:

  ```kotlin
  private fun assertAskingLine(message: ChatMessage) {
      val lastLine = message.text.substringAfterLast('\n')
      assertEquals(listOf(ChatSpan(message.text.length - lastLine.length, message.text.length)), message.emphasis)
  }

  @Test
  fun `AC1 - every question prompt emphasizes only its asking line`() {
      val availableFrom = LocalDate.of(2027, 1, 15)
      val prompts = listOf(
          OnboardingCopy.transactionPrompt().messages.single(),
          OnboardingCopy.categoryPrompt().messages.single(),
          OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL).messages.single(),
          OnboardingCopy.cityPrompt(10L, "Yaoundé").messages.single(),
          OnboardingCopy.cityListPrompt(listOf(douala, yaounde)).messages.single(),
          OnboardingCopy.neighbourhoodSectorPrompt("Yaoundé", listOf(bastos)).messages.single(),
          OnboardingCopy.neighbourhoodOtherPrompt("Yaoundé", 81, listOf(LocationEntity(id = 103L, name = "Anguissa", country = "CM", parentId = 10L))).messages.single(),
          OnboardingCopy.neighbourhoodCityPrompt("Douala", 3, listOf(LocationEntity(id = 20L, name = "Akwa", country = "CM", parentId = 11L))).messages.single(),
          OnboardingCopy.neighbourhoodSearchPrompt("Yaoundé", "ek", listOf(LocationEntity(id = 103L, name = "Ekié", country = "CM", parentId = 10L))).messages.single(),
          OnboardingCopy.roomsPrompt().messages.single(),
          OnboardingCopy.bathroomsPrompt().messages.single(),
          OnboardingCopy.areaPrompt().messages.single(),
          OnboardingCopy.salePricePrompt(formatter).messages.single(),
          OnboardingCopy.rentPrompt(formatter).messages.single(),
          OnboardingCopy.depositPrompt().messages.single(),
          OnboardingCopy.advancePrompt().messages.single(),
          OnboardingCopy.leaseTermPrompt().messages.single(),
          OnboardingCopy.availabilityPrompt().messages.single(),
          OnboardingCopy.availabilityDatePrompt().messages.single(),
          OnboardingCopy.ownerFirstNamePrompt(formatter, availableFrom),
          OnboardingCopy.ownerLastNamePrompt(),
          OnboardingCopy.ownerEmailPrompt(),
          OnboardingCopy.ownerWhatsappPrompt(formatter),
          OnboardingCopy.photosPrompt().messages.single(),
          OnboardingCopy.editPickerPrompt().messages.single(),
          OnboardingCopy.editPickerPrompt(ListingType.SALE).messages.single(),
          OnboardingCopy.editRentPrompt(150_000L, formatter).messages.single(),
          OnboardingCopy.draftExistsPrompt("Location · Appartement · Yaoundé — Bastos", 4),
      )
      prompts.forEach { assertAskingLine(it) }

      val firstName = OnboardingCopy.ownerFirstNamePrompt(formatter, availableFrom)
      assertTrue(firstName.text.startsWith("Étape 6 sur 8 · Propriétaire\nDisponible à partir du "))
      assertTrue(firstName.emphasis.single().start == firstName.text.length - "Prénom du propriétaire :".length)

      val draft = OnboardingCopy.draftExistsPrompt("Location · Appartement · Yaoundé — Bastos", 4)
      assertTrue(draft.text.startsWith("Brouillon en cours\n"))
      assertTrue(draft.text.endsWith("\n\nReprendre ou recommencer ? Recommencer efface ce brouillon."))
  }

  @Test
  fun `AC1 - acknowledgement, refusal, recap, attestation and handoff messages carry no emphasis`() {
      val plain = listOf(
          OnboardingCopy.unlinked().messages.single(),
          OnboardingCopy.unverified(null).messages.single(),
          OnboardingCopy.group("@ndopify_bot").messages.single(),
          OnboardingCopy.categoryInvalidPrompt().messages[0],
          OnboardingCopy.typeInvalidPrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL).messages[0],
          OnboardingCopy.neighbourhoodInvalid("Yaoundé", listOf(bastos)).messages.single(),
          OnboardingCopy.photosCountPrompt(1).messages.single(),
          OnboardingCopy.photosLimitPrompt().messages.single(),
          OnboardingCopy.photosInvalidPrompt().messages.single(),
          OnboardingCopy.recap(draft(), "Yaoundé", "Bastos", formatter, photoCount = 2).messages[0],
          OnboardingCopy.recap(draft(), "Yaoundé", "Bastos", formatter, photoCount = 2).messages[1],
          OnboardingCopy.handoff(PropertyType.APARTMENT, "Bastos", 203L, "https://npc.example").messages.single(),
          OnboardingCopy.confirmFailed().messages.single(),
          OnboardingCopy.unavailable().messages.single(),
          ChatMessage("Réponse mise à jour."),
          ChatMessage("Loyer mis à jour."),
          ChatMessage("Adresse e-mail invalide. Exemple : nom@exemple.test."),
          ChatMessage(OnboardingCopy.expired()),
          ChatMessage(OnboardingCopy.cancelled("Location · Appartement · Yaoundé — Bastos")),
      )
      plain.forEach { assertTrue(it.emphasis.isEmpty(), it.text) }
  }

  @Test
  fun `AC2 - answerLine and answering carry the tapped button label without changing the messages`() {
      assertEquals("Réponse : Location", OnboardingCopy.answerLine("Location"))
      val prompt = OnboardingCopy.transactionPrompt()
      val answered = OnboardingCopy.answering(prompt, "Location")
      assertEquals("Réponse : Location", answered.answerLine)
      assertEquals(prompt.messages, answered.messages)

      assertEquals(
          listOf("Maintenant", "1 mois", "3 mois", "Autre date"),
          AvailabilityChoice.entries.map { OnboardingCopy.availabilityLabel(it) },
      )
      assertEquals(
          listOf("Transaction", "Type de bien", "Ville", "Quartier", "Informations clés", "Prix de vente", "Loyer",
              "Dépôt de garantie", "Avance", "Durée du bail", "Disponible à partir du", "Propriétaire", "Photos"),
          listOf(
              OnboardingEdit.TRANSACTION, OnboardingEdit.TYPE, OnboardingEdit.CITY, OnboardingEdit.NEIGHBOURHOOD,
              OnboardingEdit.FACTS, OnboardingEdit.SALE_PRICE, OnboardingEdit.RENT, OnboardingEdit.DEPOSIT,
              OnboardingEdit.ADVANCE, OnboardingEdit.LEASE_TERM, OnboardingEdit.AVAILABILITY, OnboardingEdit.OWNER,
              OnboardingEdit.PHOTOS,
          ).map { OnboardingCopy.editLabel(it) },
      )
      assertEquals("Autre ville", OnboardingCopy.OTHER_CITY_LABEL)
      assertEquals("Autre quartier", OnboardingCopy.OTHER_NEIGHBOURHOOD_LABEL)
      val values = OnboardingCopy.availabilityPrompt().messages.single().buttons.map { it.label }
      assertEquals(listOf("Maintenant", "1 mois", "3 mois", "Autre date"), values)
      val edits = OnboardingCopy.editPickerPrompt().messages.single().buttons.map { it.label }
      assertTrue(edits.containsAll(listOf("Transaction", "Type de bien", "Propriétaire", "Loyer", "Photos")))
  }
  ```

  Keep the existing copy assertions in `OnboardingCopyTest` (their `.text` values do not change).

- [ ] **Step 2: Run the focused test and expect FAIL.**

  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingCopyTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: compilation failure on `ChatSpan`, `emphasis`, `answerLine`, `answerLine(...)`, `answering(...)`,
  `availabilityLabel`, `editLabel`, `OTHER_CITY_LABEL`, `OTHER_NEIGHBOURHOOD_LABEL`, `draftExistsPrompt`.

- [ ] **Step 3: Implement the model and copy changes.**

  - In `ChatModels.kt`, add:

    ```kotlin
    /** A non-empty half-open range [start, end) of a [ChatMessage]'s text a channel renders emphasized (bold). */
    data class ChatSpan(val start: Int, val end: Int) {
        init { require(start in 0 until end) { "a span must be a non-empty range" } }
    }

    data class ChatMessage(
        val text: String,
        val buttons: List<ChatButton> = emptyList(),
        val emphasis: List<ChatSpan> = emptyList(),
    )

    data class ChatReply(
        val messages: List<ChatMessage>,
        val answerLine: String? = null,
    )
    ```

    Update the class KDocs: `emphasis` is channel-neutral (channels without emphasis render `text` alone);
    `answerLine` is the `Réponse : …` line a channel appends to the tapped prompt when the turn accepted a button
    that answered a question, null otherwise. Leave #819's `PhotoReply` and `PhotoAcknowledgement` in the file
    unchanged.

  - In `OnboardingCopy.kt`, add public constants/builders:

    ```kotlin
    const val OTHER_CITY_LABEL = "Autre ville"
    const val OTHER_NEIGHBOURHOOD_LABEL = "Autre quartier"

    fun answerLine(label: String): String = "Réponse : $label"

    fun answering(reply: ChatReply, label: String): ChatReply = reply.copy(answerLine = answerLine(label))

    fun availabilityLabel(choice: AvailabilityChoice): String = when (choice) {
        AvailabilityChoice.NOW -> "Maintenant"
        AvailabilityChoice.ONE_MONTH -> "1 mois"
        AvailabilityChoice.THREE_MONTHS -> "3 mois"
        AvailabilityChoice.OTHER -> "Autre date"
    }

    fun editLabel(edit: OnboardingEdit): String = when (edit) {
        OnboardingEdit.TRANSACTION -> "Transaction"
        OnboardingEdit.TYPE -> "Type de bien"
        OnboardingEdit.CITY -> "Ville"
        OnboardingEdit.NEIGHBOURHOOD -> "Quartier"
        OnboardingEdit.FACTS -> "Informations clés"
        OnboardingEdit.SALE_PRICE -> "Prix de vente"
        OnboardingEdit.RENT -> "Loyer"
        OnboardingEdit.DEPOSIT -> "Dépôt de garantie"
        OnboardingEdit.ADVANCE -> "Avance"
        OnboardingEdit.LEASE_TERM -> "Durée du bail"
        OnboardingEdit.AVAILABILITY -> "Disponible à partir du"
        OnboardingEdit.OWNER -> "Propriétaire"
        OnboardingEdit.PHOTOS -> "Photos"
    }

    private fun question(text: String, buttons: List<ChatButton> = emptyList()): ChatMessage {
        val lastLine = text.substringAfterLast('\n')
        return ChatMessage(
            text = text,
            buttons = buttons,
            emphasis = listOf(ChatSpan(text.length - lastLine.length, text.length)),
        )
    }

    /** The draft-resume prompt with *Reprendre* and *Recommencer*; its asking line is the last line. */
    fun draftExistsPrompt(summary: String, step: Int): ChatMessage = question(
        lines(DRAFT_META, draftExists(summary, step)),
        listOf(
            ChatButton(REPRENDRE, action = OnboardingActions.RESUME),
            ChatButton(RECOMMENCER, action = OnboardingActions.RESTART),
        ),
    )
    ```

    Convert every prompt builder to `question(lines(...), buttons)`: `transactionPrompt`, `categoryPrompt`,
    `typePrompt`, `cityPrompt`, `cityListPrompt`, `neighbourhoodSectorPrompt`, `neighbourhoodOtherPrompt`,
    `neighbourhoodCityPrompt`, `neighbourhoodSearchPrompt`, `roomsPrompt`, `bathroomsPrompt`, `areaPrompt`,
    `salePricePrompt`, `rentPrompt`, `depositPrompt`, `advancePrompt`, `leaseTermPrompt`, `availabilityPrompt`,
    `availabilityDatePrompt`, `ownerFirstNamePrompt`, `ownerLastNamePrompt`, `ownerEmailPrompt`,
    `ownerWhatsappPrompt`, `photosPrompt`, `editPickerPrompt`, `editRentPrompt`. Use `availabilityLabel(choice)` in
    `availabilityPrompt`'s buttons and `editLabel(edit)` in `editPickerPrompt`'s buttons; use
    `OTHER_CITY_LABEL`/`OTHER_NEIGHBOURHOOD_LABEL` in the button lists. Leave `intro`, `unlinked`, `unverified`,
    `group`, `recap`, `confirmationPrompt`, `handoff`, `confirmFailed`, `unavailable`, `photosCountPrompt`,
    `photosLimitPrompt`, `photosInvalidPrompt`, `neighbourhoodInvalid`, `draftDiscarded`/`cancelled`/`expired` texts
    as plain `ChatMessage(...)` with no emphasis. Keep #818's private `chatPhoneExample` and
    `whatsappInvalidMessage` unchanged; `ownerWhatsappPrompt` puts its last line — the question with the
    U+2060-joined national example when present — in `question(...)`, so the example stays bold with the question.
    Update the KDocs (`ownerFirstNamePrompt` says the confirmation line is regular and the question bold;
    `photosPrompt` says the instruction is bold; `draftExistsPrompt`).

- [ ] **Step 4: Run the focused test and expect PASS.**

  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingCopyTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: PASS.

- [ ] **Step 5: Commit.**

  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/ChatModels.kt \
    modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt
  git commit -m "feat(server): add prompt emphasis and answer lines to the onboarding copy"
  ```

---

### Task 2: Conversation service attaches answer labels and keeps the resumed prompt's bold

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingSaleConversationServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingSaleEditTransactionTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingDraftLifecycleConversationTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingPhotoConversationTest.kt`

**Interfaces:**
- Consumes `OnboardingCopy.answering`, `OnboardingCopy.answerLine`, `availabilityLabel`, `editLabel`, `OTHER_*`,
  `draftExistsPrompt`, `OnboardingRules.roomsLabel/typeLabel/categoryLabel`, `OnboardingCopy.transactionLabel/
  SKIP_LABEL/REPRENDRE/RECOMMENCER`.
- Produces: no public signature change — every `onAction` reply for an accepted answer carries
  `answerLine = "Réponse : <tapped label>"`; all other replies keep `answerLine = null`; `withResumed` shifts the
  first message's emphasis spans so the resumed line stays regular and the question last line stays bold. `onPhoto`
  keeps #819's `PhotoReply?` return and every `PhotoReply.reply` keeps `answerLine = null`; `onPhotosAction` keeps
  clearing `photoAckMessageId` when the photo step is left and the photo acknowledgement path in
  `OnboardingTelegramCommand` is untouched.
- Dependencies: in-process service logic with the existing mocked repository/tenant/location seams; tests cross the
  `OnboardingConversationService` public methods (`start`, `onText`, `onAction`, `onPhoto`, `cancel`) as today
  (DEEP-5). DEEP-7 alternative considered: a separate `ActionReply(reply, answerLine)` return type (rejected — it
  would widen the interface used by `onText`/`onPhoto`/position/command paths and every call site for one optional
  value); the optional `ChatReply.answerLine` keeps the existing factories and null default.

- [ ] **Step 1: Write the failing service tests.**

  In `OnboardingConversationServiceTest` add:

  ```kotlin
  @Test
  fun `AC2 - rental choice actions carry the tapped button label in answerLine`() {
      service.start(AGENT_ID)
      val location = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.transaction(ListingType.RENTAL)))
      assertEquals("Réponse : Location", location.answerLine)
      assertEquals(OnboardingCopy.categoryPrompt().messages, location.messages)

      val residential = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.category(PropertyCategory.RESIDENTIAL)))
      assertEquals("Réponse : Résidentiel", residential.answerLine)
      val apartment = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.type(PropertyType.APARTMENT)))
      assertEquals("Réponse : Appartement", apartment.answerLine)
      assertEquals("Réponse : Yaoundé", assertNotNull(service.onAction(AGENT_ID, OnboardingActions.city(YAOUNDE_ID))).answerLine)
      assertEquals(
          "Réponse : Bastos",
          assertNotNull(service.onAction(AGENT_ID, OnboardingActions.neighbourhood(BASTOS_ID))).answerLine,
      )
      assertEquals("Réponse : 3", assertNotNull(service.onAction(AGENT_ID, OnboardingActions.rooms("3"))).answerLine)
      assertEquals("Réponse : 2", assertNotNull(service.onAction(AGENT_ID, OnboardingActions.bathrooms(2))).answerLine)
      assertEquals(
          "Réponse : Passer",
          assertNotNull(service.onAction(AGENT_ID, OnboardingActions.SKIP)).answerLine,
      )
  }

  @Test
  fun `AC2 - availability, branch and edit-picker choices carry their button label in answerLine`() {
      fullDraft(OnboardingStep.CITY)
      assertEquals(
          "Réponse : Autre ville",
          assertNotNull(service.onAction(AGENT_ID, OnboardingActions.CITY_OTHER)).answerLine,
      )
      fullDraft(OnboardingStep.NEIGHBOURHOOD_SECTOR)
      assertEquals(
          "Réponse : Autre quartier",
          assertNotNull(service.onAction(AGENT_ID, OnboardingActions.NEIGHBOURHOOD_OTHER)).answerLine,
      )
      fullDraft(OnboardingStep.AVAILABILITY)
      assertEquals(
          "Réponse : Autre date",
          assertNotNull(service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.OTHER))).answerLine,
      )
      fullDraft(OnboardingStep.AVAILABILITY)
      assertEquals(
          "Réponse : Maintenant",
          assertNotNull(service.onAction(AGENT_ID, OnboardingActions.availability(AvailabilityChoice.NOW))).answerLine,
      )
      fullDraft(OnboardingStep.EDIT_PICKER)
      assertEquals(
          "Réponse : Type de bien",
          assertNotNull(service.onAction(AGENT_ID, OnboardingActions.edit(OnboardingEdit.TYPE))).answerLine,
      )
  }

  @Test
  fun `AC2 - draft resume and restart carry Reprendre and Recommencer in answerLine`() {
      fullDraft(OnboardingStep.FACTS)
      assertEquals("Réponse : Reprendre", assertNotNull(service.onAction(AGENT_ID, OnboardingActions.RESUME)).answerLine)
      fullDraft(OnboardingStep.FACTS)
      assertEquals("Réponse : Recommencer", assertNotNull(service.onAction(AGENT_ID, OnboardingActions.RESTART)).answerLine)
  }

  @Test
  fun `AC3 - navigation, utility, typed and stale actions carry no answerLine`() {
      fullDraft(OnboardingStep.PROPERTY_TYPE)
      assertNull(service.onAction(AGENT_ID, OnboardingActions.TYPE_BACK)!!.answerLine)
      fullDraft(OnboardingStep.EDIT_PICKER)
      assertNull(service.onAction(AGENT_ID, OnboardingActions.RECAP)!!.answerLine)
      fullDraft(OnboardingStep.RECAP)
      assertNull(service.onAction(AGENT_ID, OnboardingActions.MODIFY)!!.answerLine)
      assertNull(service.onAction(AGENT_ID, OnboardingActions.CANCEL)!!.answerLine)
      fullDraft(OnboardingStep.PHOTOS)
      assertNull(service.onAction(AGENT_ID, OnboardingActions.SKIP)!!.answerLine)
      assertNull(service.onAction(AGENT_ID, OnboardingActions.CONTINUE)?.answerLine)
      fullDraft(OnboardingStep.TRANSACTION)
      assertNull(service.onText(AGENT_ID, "Location")!!.answerLine)
      assertNull(service.onAction(AGENT_ID, "unknown")!!.answerLine)
  }

  @Test
  fun `AC1 - the resumed prompt keeps Reprenons regular and only its question line emphasized`() {
      fullDraft(OnboardingStep.FACTS)
      val reply = assertNotNull(service.onAction(AGENT_ID, OnboardingActions.RESUME))
      val message = reply.messages.single()
      assertEquals("Réponse : Reprendre", reply.answerLine)
      assertTrue(message.text.contains("Reprenons : Location · Appartement · Yaoundé — Bastos."))
      val question = "Combien de pièces ?"
      assertEquals(
          listOf(ChatSpan(message.text.length - question.length, message.text.length)),
          message.emphasis,
      )
      assertFalse(message.emphasis.single().start <= message.text.indexOf("Reprenons"))
  }
  ```

  Add the sale/edit tests: in `OnboardingSaleConversationServiceTest` add an `AC2 - sale choice actions carry the
  tapped button label in answerLine` test covering `Vente`, `Résidentiel`, the sale type, city/neighbourhood and an
  availability choice; in `OnboardingSaleEditTransactionTest` add an `AC4 - changing the transaction through Modifier
  returns a new answerLine and the updated recap` test (starting from a rental draft at `RECAP`, `MODIFY` → `edit:
  transaction` → `transaction:SALE` gives `answerLine = "Réponse : Vente"` and the sale prompt; the earlier location
  answer line remains as the earlier reply object). Test helpers (`fullDraft` in `OnboardingConversationServiceTest`,
  `saleDraft`/`rentalDraft`/`storeDraft` in the sale tests and `storeDraft` in `OnboardingPhotoConversationTest`)
  already exist in each class.

  Update existing assertions: every `service.onAction(...)` expectation for an accepted answer action now expects
  `OnboardingCopy.answering(expectedReply, "<label>")` (for example the category prompt after
  `transaction:RENTAL` is `OnboardingCopy.answering(OnboardingCopy.categoryPrompt(), "Location")`; the rooms prompt
  after `city(...)`; the bathrooms prompt after `rooms("3")`; the availability-date prompt after
  `availability(OTHER)`; the `finishEdit` replies after an edit field choice; the `RESUME`/`RESTART` replies), while
  non-answer actions keep the existing expectations. In `OnboardingDraftLifecycleConversationTest` update
  `rooms("3")`/`bathrooms(2)` to `answering(bathroomsPrompt(), "3")`/`answering(areaPrompt(), "2")` and the
  `RESTART` reply to `answering(ChatReply.of(...), OnboardingCopy.RECOMMENCER)` (the rest of its RESUME/CANCEL
  assertions read `.messages` or compare unverified/expired replies and stay unchanged). In #819's
  `OnboardingPhotoConversationTest` update only the accepted-action expectations: `edit(TRANSACTION)` →
  `answering(transactionPrompt(), "Transaction")`, `transaction(SALE)` →
  `answering(salePricePrompt(formatter), "Vente")`, `edit(RENT)` → `answering(editRentPrompt(150_000L, formatter),
  "Loyer")` and the reopened photo step `edit(PHOTOS)` →
  `answering(photosCountPrompt(2), "Photos")`; its photo acknowledgement assertions are untouched. Add
  `AC2 - a Passer tap on each key-fact question carries Passer and the next prompt` and
  `AC4 - a changed key-fact or availability answer returns the new prompt's label and the updated recap` tests as
  needed.

- [ ] **Step 2: Run the focused tests and expect FAIL.**

  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingConversationServiceTest,OnboardingSaleConversationServiceTest,OnboardingSaleEditTransactionTest,OnboardingDraftLifecycleConversationTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: FAIL — accepted actions have `answerLine = null` and the old exact replies do not match the wrapped
  expectations; the resumed prompt's emphasis is not shifted.

- [ ] **Step 3: Implement the service changes.**

  In `OnboardingConversationService`:

  - Wrap every accepted answer return with `OnboardingCopy.answering(reply, label)` using the tapped button's label:
    - `RESUME` → `REPRENDRE`; `RESTART` → `RECOMMENCER`.
    - `onTransactionAction` → `transactionLabel(listingType)` (both the normal path and the `changingTransaction`
      branches, including the fitting-type fallback to category).
    - `onPropertyCategoryAction` → `OnboardingRules.categoryLabel(category)`.
    - `onPropertyTypeAction` valid type → `OnboardingRules.typeLabel(type)` (wrap `selectType`'s reply); `TYPE_BACK`
      returns the category prompt with no `answerLine`.
    - `onCityAction`: `CITY_OTHER` → `OTHER_CITY_LABEL`; the registered city accepted → `registered.name`.
    - `onCityListAction` valid city → `city.name`.
    - `onNeighbourhoodSectorAction`: `NEIGHBOURHOOD_OTHER` → `OTHER_NEIGHBOURHOOD_LABEL`; valid covered
      neighbourhood → its `name` from `covered`.
    - `onNeighbourhoodListAction` valid neighbourhood → `neighbourhood.name`.
    - `onRoomsAction` → `SKIP_LABEL` when skipped, else `OnboardingRules.roomsLabel(rooms)`.
    - `onBathroomsAction` → `SKIP_LABEL` when skipped, else `bathrooms.toString()`.
    - `onAreaAction` accepted `SKIP` → `SKIP_LABEL` (other actions keep no answer line).
    - `onAvailabilityAction` valid choice → `OnboardingCopy.availabilityLabel(choice)` on every branch (including
      `OTHER` → date prompt, editing → `finishEdit` reply, transaction change → recap).
    - `onEditPickerAction` valid edit → `OnboardingCopy.editLabel(edit)` on `startEdit`'s reply.
    - Leave `START`, `CANCEL`, `RETRY`, `CONFIRM`, `MODIFY`, `RECAP`, `photos` `SKIP`/`CONTINUE`, invalid/stale
      actions, typed `onText` answers and `onPhoto` replies with `answerLine = null`.
  - Replace `draftExistsReply`'s manual `ChatMessage` with `ChatReply.one(OnboardingCopy.draftExistsPrompt(summary,
    OnboardingDraftSummary.stepNumber(draft.step)))` (text and buttons unchanged, now emphasized on the question
    line).
  - In `withResumed`, shift the first message's emphasis ranges past the inserted line:
    `val shift = resumed.length + 1; val emphasis = first.emphasis.map { ChatSpan(it.start + shift, it.end + shift) }`
    and use `first.copy(text = text, emphasis = emphasis)`; keep the rest of the reply unchanged and keep its
    `answerLine` (the caller wraps the result with *Reprendre*).
  - No Telegram imports; no change to position capture. Leave #819's `onPhoto` (`PhotoReply?`),
    `recordPhotoAcknowledgement`, the at-cap empty reply and `onPhotosAction`'s `photoAckMessageId = null` exactly
    as they are.

- [ ] **Step 4: Run the focused tests and expect PASS, then commit.**

  Run the focused command above; expected PASS. Format if ktlint complains, then:

  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationService.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationServiceTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingSaleConversationServiceTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingSaleEditTransactionTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingDraftLifecycleConversationTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingPhotoConversationTest.kt
  git commit -m "feat(server): carry the tapped answer label through the onboarding conversation"
  ```

---

### Task 3: Telegram entities on the channel model, client and mapping

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/model/TelegramModels.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramCommand.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramClient.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramUpdateHandler.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/TelegramOnboardingMapping.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/telegram/TelegramOnboardingMappingTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramClientTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramUpdateHandlerTest.kt`

**Interfaces:**
- Produces `TelegramMessageEntity(type: String, offset: Int, length: Int)` in
  `platform/telegram/model/TelegramModels.kt`; `TelegramMessage.entities: List<TelegramMessageEntity>? = null`;
  `TelegramOutgoing.entities: List<TelegramMessageEntity> = emptyList()`;
  `TelegramClient.sendMessage(chatId, text, buttons = emptyList(), entities = emptyList()): Long?` (keeping #819's
  `Long?` return) and `TelegramClient.editMessageText(chatId, messageId, text, buttons = emptyList(), entities =
  emptyList())`.
- Produces `TelegramOnboardingMapping.editedMessage(message: TelegramMessage, answerLine: String?):
  TelegramEditedMessage` and `TelegramEditedMessage(text: String, entities: List<TelegramMessageEntity> = emptyList())`.
- Consumes `ChatMessage.emphasis`, `ChatSpan` from Task 1. The Telegram Bot API is a third-party remote behind
  `TelegramClient` (mocked in mapping/client tests, DEEP-5); the mapping is in-process pure logic. Design weighed
  (DEEP-7): HTML/Markdown `parse_mode` (rejected — callback `message.text` is plain, so an edited question would
  lose its bold and every text would need escaping) versus message entities (chosen — plain text stays unchanged,
  the callback's entities are re-sent as-is on edit, bold is a UTF-16 range). Entities are only added to the payload
  when non-empty so every existing plain send/edit payload stays identical.

- [ ] **Step 1: Write the failing mapping, client and update-handler tests.**

  Add to `TelegramOnboardingMappingTest`:

  ```kotlin
  @Test
  fun `AC1 - a ChatMessage emphasis maps to a bold entity on the asked line and plain messages carry none`() {
      val text = "Étape 1 sur 8 · Transaction\nLocation ou vente ?"
      val start = text.length - "Location ou vente ?".length
      val mapped = TelegramOnboardingMapping.toReply(
          ChatReply.one(ChatMessage(text, emphasis = listOf(ChatSpan(start, text.length)))),
      )
      assertEquals(TelegramOutgoing(text, emptyList(), listOf(TelegramMessageEntity("bold", start, "Location ou vente ?".length))), mapped.messages.single())
      assertEquals(TelegramOutgoing("Réponse mise à jour."), TelegramOnboardingMapping.toReply(ChatReply.one(ChatMessage("Réponse mise à jour."))).messages.single())
  }

  @Test
  fun `AC2 - an edited answered message appends the answer line and keeps its bold entities`() {
      val text = "Étape 1 sur 8 · Transaction\nLocation ou vente ?"
      val start = text.length - "Location ou vente ?".length
      val entity = TelegramMessageEntity("bold", start, "Location ou vente ?".length)
      val message = TelegramMessage(messageId = 50L, chat = TelegramChat(id = 123L), text = text, entities = listOf(entity))

      val edited = TelegramOnboardingMapping.editedMessage(message, "Réponse : Location")
      assertEquals("$text\nRéponse : Location", edited.text)
      assertEquals(listOf(entity), edited.entities)

      assertEquals(TelegramEditedMessage(text, listOf(entity)), TelegramOnboardingMapping.editedMessage(message, null))
      assertEquals(TelegramEditedMessage("Réponse : Location"), TelegramOnboardingMapping.editedMessage(message.copy(text = null, entities = null), "Réponse : Location"))
  }

  @Test
  fun `AC5 - position capture messages carry no bold entity and no answer line`() {
      val reply = ChatReply.one(ChatMessage("Capturer la position d'un bien\n\nChoisissez le bien parmi tous vos biens en brouillon :", listOf(ChatButton("Annuler", action = OnboardingActions.POSITION_CANCEL))))
      val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
      assertTrue(outgoing.entities.isEmpty())
      assertNull(reply.answerLine)
  }
  ```

  Add to `TelegramClientTest`:

  ```kotlin
  @Test
  fun `AC1 - sendMessage posts the bold entities when present and omits the key when they are empty`() {
      doReturn(TelegramMessageResponse(ok = true, result = TelegramMessage(messageId = 77L)))
          .whenever(http).post(eq("$base/sendMessage"), any(), eq(TelegramMessageResponse::class.java), eq(emptyMap()))

      assertEquals(77L, client.sendMessage(123L, "Question", entities = listOf(TelegramMessageEntity("bold", 0, 8))))

      verify(http).post(
          eq("$base/sendMessage"),
          eq(mapOf("chat_id" to 123L, "text" to "Question", "entities" to listOf(mapOf("type" to "bold", "offset" to 0, "length" to 8)))),
          eq(TelegramMessageResponse::class.java),
          eq(emptyMap()),
      )
      // the existing `sendMessage` test still expects the payload without `entities`
  }

  @Test
  fun `AC1 - editMessageText posts the bold entities when present`() {
      doReturn(TelegramMessageResponse(ok = true))
          .whenever(http).post(eq("$base/editMessageText"), any(), eq(TelegramMessageResponse::class.java), eq(emptyMap()))

      client.editMessageText(123L, 50L, "Étape 1 sur 8 · Transaction\nLocation ou vente ?\nRéponse : Location", entities = listOf(TelegramMessageEntity("bold", 22, 16)))

      verify(http).post(
          eq("$base/editMessageText"),
          argThat { payload ->
              payload["entities"] == listOf(mapOf("type" to "bold", "offset" to 22, "length" to 16)) &&
                  payload["reply_markup"] == mapOf("inline_keyboard" to emptyList<Any>())
          },
          eq(TelegramMessageResponse::class.java),
          eq(emptyMap()),
      )
  }
  ```

  Add to `TelegramUpdateHandlerTest`:

  ```kotlin
  @Test
  fun `AC1 - an outgoing message carries its entities to sendMessage`() {
      val command = mock<TelegramCommand>()
      val message = TelegramMessage(chat = TelegramChat(id = 123L), text = "hello")
      val entity = TelegramMessageEntity("bold", 0, 4)
      doReturn(TelegramReply(listOf(TelegramOutgoing("bold", emptyList(), listOf(entity))))).whenever(command).replyTo(message)
      val handler = TelegramUpdateHandler(client, listOf(command))

      handler.handle(TelegramUpdate(updateId = 1L, message = message))

      verify(client).sendMessage(123L, "bold", emptyList(), listOf(entity))
  }
  ```

  Update the existing test stubs/verifications in this module for the new optional parameter: every
  `verify(client, ...).sendMessage(any(), any(), any())` / `editMessageText(any(), any(), any(), any())` that must
  match any entities becomes four/five matchers (the last for `entities`), and every plain stub/verify that passes a
  bold prompt uses `outgoing.entities` (or `any()`). The existing #819 `TelegramClientTest` cases (`sendMessage`
  returns the id / null) and plain-payload tests keep passing: entities are omitted when empty, so an existing plain
  payload is byte-for-byte unchanged. Existing `TelegramUpdateHandlerTest` plain cases need no change (their default
  `entities` is `emptyList()`); leave `OnboardingTelegramCommandTest`'s #819 photo tests as they are when they carry
  no entities, and update a stub/verify there only if it passes a bold prompt.

- [ ] **Step 2: Run the focused tests and expect FAIL.**

  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramOnboardingMappingTest,TelegramClientTest,TelegramUpdateHandlerTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: compilation failure on `TelegramMessageEntity`, `entities`, `editedMessage`, the new parameter.

- [ ] **Step 3: Implement the Telegram transport and mapping.**

  - In `TelegramModels.kt`:

    ```kotlin
    /** One Telegram message entity: a formatting range on [TelegramMessage.text] (offsets in UTF-16 code units). */
    data class TelegramMessageEntity(
        @get:JsonProperty("type") val type: String = "",
        @get:JsonProperty("offset") val offset: Int = 0,
        @get:JsonProperty("length") val length: Int = 0,
    )
    ```

    Add `@get:JsonProperty("entities") val entities: List<TelegramMessageEntity>? = null` to `TelegramMessage`.

  - In `TelegramCommand.kt`, add `val entities: List<TelegramMessageEntity> = emptyList()` to `TelegramOutgoing`
    after `buttons`; `TelegramReply.of` unchanged.

  - In `TelegramClient.kt`, add `entities: List<TelegramMessageEntity> = emptyList()` after `buttons` to `sendMessage`
    (keeping #819's `Long?` return) and to `editMessageText`; build the payload with `if (entities.isNotEmpty()) put("entities", entities.map { mapOf("type"
    to it.type, "offset" to it.offset, "length" to it.length) })`; update their KDocs. Keep `sendMessageRows`,
    `sendPhoto`, etc. unchanged.

  - In `TelegramUpdateHandler.kt`, let `send(chatId, text, buttons = emptyList(), entities = emptyList())` pass
    `entities` to `client.sendMessage`; the message loop calls `send(message.chat.id, outgoing.text,
    outgoing.buttons, outgoing.entities)`.

  - In `TelegramOnboardingMapping.kt`, map emphasis in `toOutgoing`:

    ```kotlin
    private fun toOutgoing(message: ChatMessage): TelegramOutgoing = TelegramOutgoing(
        text = message.text,
        buttons = message.buttons.map(::toButton),
        entities = message.emphasis.map {
            TelegramMessageEntity(type = "bold", offset = it.start, length = it.end - it.start)
        },
    )
    ```

    and add:

    ```kotlin
    /** A tapped message after its keyboard was removed: its plain text (with the answer line appended) and bold entities. */
    data class TelegramEditedMessage(val text: String, val entities: List<TelegramMessageEntity> = emptyList())

    /**
     * The edited text and entities of a tapped message: [answerLine] is appended on a new line after the message text
     * when non-null (a message without text edits to the answer line alone), and the message's existing entities are
     * kept so a bold question stays bold; the appended line lies outside every entity range.
     */
    fun editedMessage(message: TelegramMessage, answerLine: String?): TelegramEditedMessage {
        val base = message.text.orEmpty()
        val text = when {
            answerLine == null -> base
            base.isEmpty() -> answerLine
            else -> "$base\n$answerLine"
        }
        return TelegramEditedMessage(text, message.entities.orEmpty())
    }
    ```

    Update the file KDoc with the entities round trip and the appended answer line.

- [ ] **Step 4: Run the focused tests and expect PASS, then commit.**

  Run the focused command above; expected PASS. Format if needed, then:

  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/model/TelegramModels.kt \
    modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramCommand.kt \
    modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramClient.kt \
    modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/telegram/TelegramUpdateHandler.kt \
    modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/TelegramOnboardingMapping.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/telegram/TelegramOnboardingMappingTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramClientTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/telegram/TelegramUpdateHandlerTest.kt
  git commit -m "feat(server): carry bold question entities on Telegram messages"
  ```

---

### Task 4: Callback handler edits the tapped question with its answer line and bold entities

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCallbackHandler.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCallbackHandlerTest.kt`

**Interfaces:**
- Consumes `ChatReply.answerLine` (Task 1/2) and `TelegramOnboardingMapping.editedMessage` +
  `TelegramEditedMessage` (Task 3); `client.editMessageText(chatId, messageId, text, emptyList(), entities)`.
- Produces: after a successful `onAction`/`positionService.onAction`, the handler edits the tapped message with the
  appended answer line only when `reply.answerLine != null`, preserves the callback message's entities, and removes
  the keyboard; failing edits stay logged and never block sending the reply.
- Dependencies: `OnboardingConversationService`, `PositionCaptureService`, `AgentTelegramService` (owned in-process
  collaborators mocked in tests, DEEP-5) and `TelegramClient` (third-party remote, mocked); the handler stays the
  only place that maps a callback to an edit.

- [ ] **Step 1: Write the failing callback handler tests.**

  Add to `OnboardingTelegramCallbackHandlerTest` (import `ChatSpan`, `TelegramMessageEntity`):

  ```kotlin
  @Test
  fun `AC2 - an answered choice tap appends Réponse : label to the tapped message and keeps its bold entity`() {
      val question = "Étape 1 sur 8 · Transaction\nLocation ou vente ?"
      val start = question.length - "Location ou vente ?".length
      val entity = TelegramMessageEntity("bold", start, "Location ou vente ?".length)
      val tapped = TelegramMessage(
          messageId = MESSAGE_ID,
          chat = TelegramChat(id = CHAT_ID, type = "private"),
          text = question,
          entities = listOf(entity),
      )
      val reply = OnboardingCopy.answering(OnboardingCopy.categoryPrompt(), "Location")
      doReturn(reply).whenever(conversation).onAction(AGENT_ID, OnboardingActions.transaction(ListingType.RENTAL))

      handler.handle(callback("onb:${OnboardingActions.transaction(ListingType.RENTAL)}", tapped))

      verify(client).editMessageText(CHAT_ID, MESSAGE_ID, "$question\nRéponse : Location", emptyList(), listOf(entity))
      verify(client).answerCallbackQuery("cb-1", "")
      val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
      verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
      assertNull(TenantContext.get())
  }

  @Test
  fun `AC3 - a utility or navigation tap removes the keyboard without appending an answer line`() {
      val question = "Étape 1 sur 8 · Transaction\nLocation ou vente ?"
      val entity = TelegramMessageEntity("bold", question.length - "Location ou vente ?".length, "Location ou vente ?".length)
      val tapped = TelegramMessage(
          messageId = MESSAGE_ID,
          chat = TelegramChat(id = CHAT_ID, type = "private"),
          text = question,
          entities = listOf(entity),
      )
      val reply = OnboardingCopy.editPickerPrompt()
      doReturn(reply).whenever(conversation).onAction(AGENT_ID, OnboardingActions.MODIFY)

      handler.handle(callback("onb:${OnboardingActions.MODIFY}", tapped))

      verify(client).editMessageText(CHAT_ID, MESSAGE_ID, question, emptyList(), listOf(entity))
      assertFalse(kvLogger.toString().contains("Réponse :"))
      val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
      verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
  }

  @Test
  fun `AC4 - a stale reply without an answer line edits only the keyboard and keeps the bold entity`() {
      val question = "Étape 1 sur 8 · Transaction\nLocation ou vente ?"
      val entity = TelegramMessageEntity("bold", question.length - "Location ou vente ?".length, "Location ou vente ?".length)
      val tapped = TelegramMessage(
          messageId = MESSAGE_ID,
          chat = TelegramChat(id = CHAT_ID, type = "private"),
          text = question,
          entities = listOf(entity),
      )
      doReturn(OnboardingCopy.transactionPrompt()).whenever(conversation).onAction(AGENT_ID, "unknown")

      handler.handle(callback("onb:unknown", tapped))

      verify(client).editMessageText(CHAT_ID, MESSAGE_ID, question, emptyList(), listOf(entity))
      val outgoing = TelegramOnboardingMapping.toReply(OnboardingCopy.transactionPrompt()).messages.single()
      verify(client).sendMessage(CHAT_ID, outgoing.text, outgoing.buttons, outgoing.entities)
  }
  ```

  Update the existing callback tests' verifications: pass `outgoing.entities` when comparing a sent
  `TelegramOutgoing`, and add the trailing `emptyList()`/`any()` entities argument to every `editMessageText`/`sendMessage` verify or stub (including the `never()` ones). Keep the logging assertions (no chat id, message text or owner data in logs).

- [ ] **Step 2: Run the focused test and expect FAIL.**

  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingTelegramCallbackHandlerTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: FAIL — the handler still edits with plain `message.text` and `emptyList()` entities.

- [ ] **Step 3: Implement the handler change.**

  In `OnboardingTelegramCallbackHandler`:

  - After `answer(callback, "")`, replace `removeKeyboard(message)` with
    `editTappedMessage(message, reply.answerLine)`.
  - Replace the private helper:

    ```kotlin
    // A deleted message or a failing edit must not undo the state nor block sending the reply
    private fun editTappedMessage(message: TelegramMessage, answerLine: String?) {
        try {
            val edited = TelegramOnboardingMapping.editedMessage(message, answerLine)
            client.editMessageText(message.chat.id, message.messageId, edited.text, emptyList(), edited.entities)
        } catch (ex: Exception) {
            LOGGER.warn("Unable to edit Telegram message {}", message.messageId)
        }
    }
    ```

  - In the reply send loop, forward the mapped entities:
    `mapped.messages.forEach { outgoing -> client.sendMessage(chat.id, outgoing.text, outgoing.buttons, outgoing.entities) }`.
  - Update the class KDoc: the tapped message is edited to append the `Réponse : <label>` line when the action
    answered a question and to remove its keyboard, keeping the bold entities on the question; a utility or invalid
    tap only removes the keyboard; reply messages carry their bold entities; a failing edit is logged and does not
    block the reply. Never log the message text or answer line.
  - Position actions (`positionService.onAction`) return replies with `answerLine = null`, so the same edit removes
    the keyboard without appending anything (AC5); no change to position capture.

- [ ] **Step 4: Run the focused test and expect PASS, then commit.**

  Run the focused command above; expected PASS. Format if needed, then:

  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCallbackHandler.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCallbackHandlerTest.kt
  git commit -m "feat(server): record the chosen answer on the tapped onboarding message"
  ```

---

### Task 5: Webhook endpoint tests, position regression test, standing prototype sync and verifier

**Files:**
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/AbstractTelegramOnboardingEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingEntryEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingConversationEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingSaleEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/PositionCaptureServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCommandTest.kt` (only if a manual expected reply misses the new bold entity)
- Modify (standing prototype sync): `docs/prototype/server/telegram-onboarding/onboarding.html`
- Modify (standing prototype sync): `docs/prototype/server/telegram-onboarding/index.html`
- Modify (standing prototype sync): `docs/prototype/server/telegram-onboarding/README.md`

**Interfaces:**
- Consumes all earlier tasks through the real `POST /telegram/webhook` endpoint path (the webhook JSON update is
  the contract boundary; `TestRestTemplate` + MySQL + mocked `TelegramClient`, TDD-8/DEEP-5). The endpoint tests
  build on #819's helper (`sendMessage` stubbed to return increasing message ids, `EditedMessage`/`editedMessages()`
  for in-place updates) and capture the `sendMessage` arguments including the bold `entities`: `SentMessage` gains
  `val entities: List<TelegramMessageEntity> = emptyList()`, the id-returning stub adds a fourth `any()` matcher
  for entities, and `EditedMessage` captures the fifth `entities` argument so existing #819 assertions keep
  matching.
- Produces no production interface change; pins AC1/AC2/AC4 through the deployed webhook path and AC5 through
  `PositionCaptureServiceTest`.

- [ ] **Step 1: Update the endpoint helper and add the webhook tests.**

  In `AbstractTelegramOnboardingEndpointTest` (on top of #819's version):

  - Add `val entities: List<TelegramMessageEntity> = emptyList()` to `SentMessage` and to `EditedMessage` (the
    default keeps #819's existing 3-/4-argument constructors compiling); keep #819's per-test increasing id stub
    for `sendMessage` and add the fourth `any()` entities matcher to it:
    `.whenever(client).sendMessage(any(), any(), any(), any())`.
  - Capture the fourth argument in `sentMessages()`:

    ```kotlin
    val entities = argumentCaptor<List<TelegramMessageEntity>>()
    verify(client, atLeast(0)).sendMessage(chats.capture(), texts.capture(), buttons.capture(), entities.capture())
    return chats.allValues.indices.map {
        SentMessage(chats.allValues[it], texts.allValues[it], buttons.allValues[it], entities.allValues[it])
    }
    ```

  - Update #819's `editedMessages()` capture to the five-argument `editMessageText` (capturing `entities` too), and
    its `EditedMessage` data class accordingly (default `entities = emptyList()`); the existing photo-acknowledgement
    assertions match empty entities.
  - Update the #819 photo endpoint tests (`TelegramOnboardingPhotosEndpointTest`,
    `TelegramOnboardingDraftLifecycleEndpointTest`) only for the new mock arity where a stub or verification uses
    `any()` or a concrete argument; no assertion is loosened. Their photo/acknowledgement expectations stay the same
    (empty entities).
  - Update every direct `sendMessage`/`editMessageText` stub or verify in the endpoint tests to pass the new
    argument (`emptyList()` for plain messages, the captured `entities`/`any()` where a bold prompt is expected; e.g.
    the `TelegramOnboardingConversationEndpointTest` deposit failure stub uses the bold advance prompt's entities
    (`advancePromptText`'s last line `Combien de mois ? (0 pour aucune)`), and the `never()` checks in
    `TelegramOnboardingIsolationEndpointTest` add a fifth `any()` matcher).
  - Add in `TelegramOnboardingEntryEndpointTest`:

    ```kotlin
    @Test
    fun `AC1 - the transaction and category prompts carry a bold asking line entity`() {
        val sent = sendText(CHAT_ID, "/ajouter")
        val transaction = sent[1]
        val entityStart = transaction.text.length - "Location ou vente ?".length
        assertEquals(
            listOf(TelegramMessageEntity("bold", entityStart, "Location ou vente ?".length)),
            transaction.entities,
        )
        assertEquals("Étape 1 sur 8 · Transaction\nLocation ou vente ?", transaction.text)
        assertEquals(emptyList(), sent[0].entities)

        val category = tap(CHAT_ID, "onb:transaction:RENTAL")
        val prompt = category.single()
        assertEquals("Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?", prompt.text)
        assertEquals(
            listOf(TelegramMessageEntity("bold", prompt.text.length - "Le bien est-il pour y habiter ou pour une activité ?".length, "Le bien est-il pour y habiter ou pour une activité ?".length)),
            prompt.entities,
        )
    }

    @Test
    fun `AC2 - tapping a choice edits the question message with Réponse : label and keeps its bold`() {
        sendText(CHAT_ID, "/ajouter")
        val tappedText = "Étape 1 sur 8 · Transaction\nLocation ou vente ?"
        val start = tappedText.length - "Location ou vente ?".length
        val tapped = tap(
            CHAT_ID,
            "onb:transaction:RENTAL",
            text = tappedText,
            entities = listOf(TelegramMessageEntity("bold", start, "Location ou vente ?".length)),
        )
        // the tap helper's JSON must carry the callback message's text and entities (see helper below)
        verify(client).editMessageText(
            CHAT_ID,
            50L,
            "$tappedText\nRéponse : Location",
            emptyList(),
            listOf(TelegramMessageEntity("bold", start, "Location ou vente ?".length)),
        )
        val category = tapped.single()
        assertEquals("Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?", category.text)
        assertEquals(emptyList(), category.buttons)
        assertTrue(category.entities.isNotEmpty())
    }
    ```

    Extend the existing endpoint `tap(chatId, action, messageId = 50L, text = "…", type = "private", entities =
    emptyList())` helper so the callback JSON carries `"entities":[{"type":"bold","offset":…,"length":…}]` when
    given (the new parameter defaults to empty so the existing callers compile). `tap` calls
    `clearInvocations(client)` before posting the update, so the edits made during the tap stay verifiable after
    `tap` returns; assert them there. Import `TelegramMessageEntity` in the endpoint test classes that use it.

  In `TelegramOnboardingSaleEndpointTest` add an `AC2 - the sale branch appends the tapped label` test covering
  `Vente` (and a sale edit-picker field) through the webhook, and in `TelegramOnboardingConversationEndpointTest`
  add an `AC4 - Modifier then Transaction keeps the earlier answer line and records the new one` webhook test
  (it asserts the edit of the picker message shows `Réponse : Transaction`, the new transaction prompt's tap edits
  `Réponse : Vente`, and the recap reflects the sale branch; no mandate created before Confirmer). Use the existing
  helpers (`toCity`, `toSector`, `toDeposit`, etc.) and synthetic data.

  In `PositionCaptureServiceTest` add:

  ```kotlin
  @Test
  fun `AC5 - position capture replies carry no bold emphasis or answer line`() {
      val start = service.start(AGENT_ID, CAPS)
      val chooser = start.messages.single()
      assertTrue(chooser.emphasis.isEmpty())
      assertNull(start.answerLine)

      val selected = service.onAction(AGENT_ID, OnboardingActions.positionListing(203L), CAPS)
      assertNotNull(selected)
      assertTrue(selected.messages.single().emphasis.isEmpty())
      assertNull(selected.answerLine)
  }
  ```

  Use the test's existing draft listing/fixtures and adapt ids to its helpers.

- [ ] **Step 2: Sync the standing prototype from the approved PRD delta.**

  ```bash
  git fetch origin bir
  for f in onboarding.html index.html README.md; do
    git show origin/bir:.bir/prd/004-telegram-property-onboarding/prototype/$f > docs/prototype/server/telegram-onboarding/$f
  done
  git diff --stat -- docs/prototype/server/telegram-onboarding/
  ```

  Expected: only `onboarding.html`, `index.html` and `README.md` changed; `position.html` and `assets/**` unchanged.
  Check `grep -c '<strong>' docs/prototype/server/telegram-onboarding/onboarding.html` is `137` and
  `grep -c 'Réponse :' docs/prototype/server/telegram-onboarding/onboarding.html` is `51`, and
  `grep -c 'data-screen-state="recap-edit-answer-kept"' docs/prototype/server/telegram-onboarding/onboarding.html`
  prints `1`; the standing hub links the new state.

- [ ] **Step 3: Run the focused and full verification.**

  Run the focused endpoint/service/command tests (needs local MySQL root/no password and GreenMail on 3025; lock
  `db`):

  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramOnboardingEntryEndpointTest,TelegramOnboardingConversationEndpointTest,TelegramOnboardingSaleEndpointTest,TelegramOnboardingConfirmEndpointTest,TelegramOnboardingConfirmFailureEndpointTest,TelegramOnboardingPhotoConfirmEndpointTest,TelegramOnboardingSaleConfirmEndpointTest,TelegramOnboardingIsolationEndpointTest,TelegramOnboardingPhotosEndpointTest,TelegramOnboardingDraftLifecycleEndpointTest,OnboardingPhotoConversationTest,PositionCaptureServiceTest,OnboardingTelegramCommandTest' -Dsurefire.failIfNoSpecifiedTests=false`

  Expected: PASS. Then run `mvn -pl modules/ndopify-server -am verify` (ktlint + all tests + JaCoCo coverage gate);
  run `mvn -pl modules/ndopify-server antrun:run@ktlint-format` if formatting complains. Confirm no DTO, web app,
  migration, `AGENTS.md`, `GLOSSARY.md`, PRD file or `position.html`/`assets` change.

- [ ] **Step 4: Commit.**

  ```bash
  git add modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/AbstractTelegramOnboardingEndpointTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingEntryEndpointTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingConversationEndpointTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingSaleEndpointTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/PositionCaptureServiceTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCommandTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingPhotosEndpointTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingDraftLifecycleEndpointTest.kt \
    docs/prototype/server/telegram-onboarding/onboarding.html \
    docs/prototype/server/telegram-onboarding/index.html \
    docs/prototype/server/telegram-onboarding/README.md
  git commit -m "test(server): cover the bold question and chosen answer through the webhook and sync the standing prototype"
  ```

  (Only stage files that actually changed; the same applies to `OnboardingTelegramCommandTest.kt`, the #819 photo
  endpoint tests and any other test file touched for the new mock arity.)

---

## QA

```yaml
- ac: AC1
  type: manual
  title: "Every question prompt shows its question in bold and keeps progress and non-question messages regular"
  as: new-agent
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /annuler first to discard any draft from an earlier run (ignore the reply if there is none)."
    - "Send /ajouter."
    - "Read the transaction question, then tap \"Location\"."
    - "On the category question, tap \"Résidentiel\"."
    - "On the type question, tap \"Appartement\"."
    - "Tap \"Yaoundé\" on the city question, then \"Bastos\" on the neighbourhood question."
    - "On the rooms question, tap \"Passer\"."
    - "On the bathrooms question, tap \"Passer\"."
    - "On the area question, tap \"Passer\"."
    - "Send \"150K FCFA\" for the monthly rent."
    - "Send \"2\" for the deposit and \"1\" for the advance."
    - "Send \"12 mois\" for the lease term."
    - "On the availability question, tap \"Maintenant\"."
    - "Send \"Test\" for the first name, \"QA\" for the last name and \"qa.817-ac1@exemple.test\" for the e-mail."
    - "On the owner WhatsApp question, send \"6 90 00 00 42\"."
    - "On the photos question, tap \"Passer\"."
    - "Read the recap and attestation message."
  expect:
    - "On every question prompt the asking text is bold and the progress line (\"Étape X sur 8 · …\") stays normal weight."
    - "On the owner first-name question, \"Disponible à partir du … .\" is normal and \"Prénom du propriétaire :\" is bold; the owner WhatsApp question including its example is bold; the photos prompt is bold."
    - "The recap and attestation message are not bold; any acknowledgement, refusal or error message (for example a required-field or invalid-number refusal) is not bold."
    - "The conversation advances through the same steps as before with no step skipped or changed."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with the bold question states (for example `entry`, `owner-firstname`, `owner-whatsapp`, `photos`, `recap`); the answer lines and editing are checked in AC2–AC4."
- ac: AC2
  type: manual
  title: "A choice tap appends Réponse : label to the question message and removes its keyboard; typed answers leave the question"
  as: new-agent
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /annuler first to discard any draft from an earlier run (ignore the reply if there is none)."
    - "Send /ajouter."
    - "Tap \"Location\" on the transaction question."
    - "Tap \"Résidentiel\" on the category question."
    - "Tap \"Appartement\" on the type question."
    - "Tap \"Yaoundé\" on the city question."
    - "Tap \"Bastos\" on the neighbourhood question."
    - "On the rooms question, tap \"3\"."
    - "On the bathrooms question, tap \"2\"."
    - "On the area question, tap \"Passer\"."
    - "Send \"150K FCFA\" for the monthly rent."
    - "Send /annuler to discard the draft after reading the messages."
  expect:
    - "Each tapped question message is edited in place: the question stays bold, a new regular line appears (\"Réponse : Location\", \"Réponse : Résidentiel\", \"Réponse : Appartement\", \"Réponse : Yaoundé\", \"Réponse : Bastos\", \"Réponse : 3\", \"Réponse : 2\", \"Réponse : Passer\") and the inline keyboard on that message is gone."
    - "The typed \"150K FCFA\" appears as the agent's own message under its question; the bot's rent question is not edited and shows no \"Réponse :\" line."
    - "The conversation advances to the next prompt after each answer and no mandate is created."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with `type`, `city`, `neighbourhood`, `facts-bathrooms`, `facts-area` and `rent`. Every other answer button (availability choices, edit-picker fields, Reprendre/Recommencer) follows the same rule and is covered by the AC2 tests."
- ac: AC3
  type: manual
  title: "Navigation and utility buttons remove the keyboard and append no answer line"
  as: new-agent
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /annuler first to discard any draft from an earlier run (ignore the reply if there is none)."
    - "Send /ajouter."
    - "Tap \"Location\", then tap \"Résidentiel\"."
    - "On the type question, tap \"Retour\"."
    - "Tap \"Résidentiel\" again, then tap \"Appartement\" on the type question."
    - "Tap \"Yaoundé\", then tap \"Bastos\"."
    - "Tap \"Passer\" on the rooms, bathrooms and area questions."
    - "Send \"150K FCFA\" for the rent, \"2\" for the deposit, \"1\" for the advance and \"12 mois\" for the lease term."
    - "Tap \"Maintenant\"."
    - "Send \"Test\", \"QA\", \"qa.817-ac3@exemple.test\" and \"6 90 00 00 42\" for the owner fields."
    - "On the photos question, tap \"Passer\"."
    - "On the recap attestation message, tap \"Modifier\"."
    - "On the edit-picker question, tap \"Retour au récapitulatif\"."
    - "Send /annuler to discard the draft."
  expect:
    - "The message whose \"Retour\" was tapped loses its keyboard and shows no \"Réponse :\" line; the category question is sent."
    - "The photos message whose \"Passer\" was tapped loses its keyboard and shows no \"Réponse :\" line; the recap is sent."
    - "The attestation message whose \"Modifier\" was tapped loses its keyboard and shows no \"Réponse :\" line; the edit picker is sent."
    - "The edit-picker message whose \"Retour au récapitulatif\" was tapped loses its keyboard and shows no \"Réponse :\" line; the recap returns."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with `type-more`, `photos-skipped`, `recap-modify`, `recap`. Confirmer, Annuler, Réessayer, Ajouter un bien, Ajouter un autre bien and link buttons follow the same no-answer rule and are covered by the AC3 tests."
- ac: AC4
  type: manual
  title: "Changing an answer through Modifier keeps the earlier answer and shows the new value in the new prompt and recap"
  as: new-agent
  start: "server: Telegram bot private chat — send /ajouter"
  steps:
    - "Send /annuler first to discard any draft from an earlier run (ignore the reply if there is none)."
    - "Send /ajouter."
    - "Tap \"Location\", \"Résidentiel\", \"Appartement\", \"Yaoundé\", \"Bastos\"."
    - "Tap \"Passer\" on the rooms, bathrooms and area questions."
    - "Send \"150K FCFA\" for the rent, \"2\" for the deposit, \"1\" for the advance and \"12 mois\" for the lease term."
    - "Tap \"Maintenant\"."
    - "Send \"Test\", \"QA\", \"qa.817-ac4@exemple.test\" and \"6 90 00 00 42\" for the owner fields."
    - "On the photos question, tap \"Passer\"; read the recap showing \"Transaction : Location\"."
    - "Tap \"Modifier\", then tap \"Transaction\" on the edit-picker question."
    - "On the new \"Location ou vente ?\" question, tap \"Vente\"."
    - "If the category/type question appears, choose \"Résidentiel\" and a fitting type; then send \"45M FCFA\" for the sale price."
    - "Read the updated recap, then send /annuler to discard the draft."
  expect:
    - "The earlier \"Location ou vente ?\" message still shows \"Réponse : Location\" after the change."
    - "The edit-picker message shows \"Réponse : Transaction\"; the new \"Location ou vente ?\" question shows \"Réponse : Vente\"."
    - "The updated recap shows \"Transaction : Vente\" and no rental terms; no \"Mandat créé.\" message appears before \"Confirmer\"."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with `recap-edit-answer-kept` (earlier \"Réponse : Location\" kept, picker \"Réponse : Transaction\", new prompt \"Réponse : Vente\", then sale price prompt)."
- ac: AC5
  type: covered
  title: "Position capture prompts and the server's other Telegram messages keep their current formatting"
  note: "Position capture replies are built with no emphasis spans and a null answerLine (PositionCaptureServiceTest), and the Telegram mapping gives them no bold entity (TelegramOnboardingMappingTest); other botlets send plain TelegramOutgoing values with no entities through the unchanged sendMessage path (TelegramUpdateHandlerTest/TelegramClientTest), so a separate TEST check adds nothing."
```
