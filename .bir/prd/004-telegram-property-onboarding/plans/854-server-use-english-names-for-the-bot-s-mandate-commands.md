# Server use English names for the bot's mandate commands (#854) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #854 · **Epic:** #748 (PRD-004)

**Base:** ec89e93a27bbe7edff3e8b01c2e874a07aabbe3b

**Builds on:** none

**Goal:** Rename the Telegram bot's typed mandate commands to English — `/add`, `/cancel`, `/done`, `/photos` and
`/position` — while keeping the menu descriptions, buttons and every other message in French: the bot menu lists
*Ajouter un bien* as `/add`; `/add` behaves as `/ajouter` did; `/cancel` behaves as `/annuler` did; the new typed
`/done` ends a `/photos` upload with at least one saved photo exactly as #852's *Terminer* button and otherwise
deletes nothing and replies *Aucune photo à terminer.* with the next step; every bot message naming a command names
the English one; `/ajouter` and `/annuler` keep working unlisted as aliases; #853's *Mes mandats* / `/mandates`
menu entry, command and screen stay unchanged; the standing prototype baseline and its design note name the English
commands.

**Architecture:** `modules/ndopify-server` only, plus the story #854 delta ported into the standing prototype
`docs/prototype/server/telegram-onboarding/` on top of #853's mandates delta. A new `OnboardingCommands` object holds
the slash commands and menu names once (including `/mandates`); `OnboardingMenu`, `OnboardingTelegramCommand` and
`OnboardingCopy` read it; the #853 `mandates` menu entry and `mandates(message)` handler stay in place.
`OnboardingTelegramCommand` dispatches `/add`, `/cancel` and `/done` (with the two legacy aliases) through the
existing `start`, `cancel` and a new `done` path. Each of the three services owns the pending state it knows: `PhotoUploadService.doneCommand` finishes a
`/photos` selection with saved photos through #852's `cancelCommand` and keeps a zero-photo selection,
`PositionCaptureService.doneCommand` reads a pending capture without touching it, and
`OnboardingConversationService.doneCommand` keeps an `/add` draft, returns the idle reply for a verified agent and no
message for an unverified one (as `/annuler` does today). `OnboardingCopy` holds the four new *Aucune photo à
terminer* replies. No DTO, REST endpoint, web app, Partner Central, demo mock, Flyway script or command action token
change.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, JPA/Hibernate multi-tenancy, JUnit 5 + `kotlin.test`, `mockito-kotlin`,
Maven with ktlint and JaCoCo.

**Spec:** [story #854](https://github.com/wutsi/ndopify-mono/issues/854). Its enriched body is the design artifact:
context, acceptance criteria AC1–AC10, assumptions settled at grooming, dependencies, risks and out of scope.
`UI: yes` comes from [PRD-004](../README.md) (status `ready`). The approved prototype delta is the PRD-004 prototype
[`prototype/onboarding.html`](../prototype/onboarding.html), [`prototype/photos.html`](../prototype/photos.html),
[`prototype/position.html`](../prototype/position.html), [`prototype/index.html`](../prototype/index.html) and the design
note [`prototype/README.md`](../prototype/README.md) (assumption 17; approved 2026-12-22), plus the PRD §9 row
`Prototype delta, #854`. Copy the approved French strings verbatim. The sibling plans are the baseline:
[#752 (cancel and expiry)](752-server-resume-cancel-or-expire-an-onboarding-draft.md),
[#753 (position capture)](753-server-capture-a-draft-listing-s-position-with-a-location-pi.md),
[#841 (photos from the chat)](841-server-add-photos-to-a-draft-listing-from-the-chat.md),
[#848 (photos past the limit)](848-server-report-photos-past-the-limit-in-the-photos-acknowledg.md), and the merged
baseline stories
[#851 (short chooser labels)](851-server-shorten-the-draft-listing-choices-in-the-chat.md),
[#852 (Terminer finish)](852-server-end-a-photos-upload-with-terminer-instead-of-annuler.md) and
[#853 (open mandates list)](853-server-list-the-agent-s-open-mandates-in-the-chat-each-openi.md), whose code is on the
base (#851, #852 and #853 all merged on the default branch). The PRD prototype also carries the later story #869's
`mandate-ended` delta: it is not part of this plan.

## Global Constraints

- **Scope (BIND-1, SOC-1, KISS-1, YAGNI-1):** `modules/ndopify-server` (the `onboarding` conversation, telegram and
  service packages and their tests) and this story's delta in the standing-prototype mirror
  `docs/prototype/server/telegram-onboarding/`. #853's open-mandates list — its command, menu entry, copy, service,
  tests and `mandates.html` states — stays unchanged apart from the menu command name and the old-command sweep in its
  prototype screen. No `ndopify-dto`, REST endpoint, web app, Partner Central,
  `ndopify-demo`, Flyway script, `AGENTS.md`, `MEMORY.md`, `GLOSSARY.md`, `PRODUCT.md`, PRD `README.md` prose or
  `pom.xml` change. The user updates `GLOSSARY.md` and `PRODUCT.md` outside bir; the PRD-004 prose belongs to the
  product owner.
- **Commands (AC1, AC2, AC3, AC9):** the typed commands are `/add`, `/cancel`, `/done`, `/photos`, `/position` and
  #853's `/mandates`; `/cancel` and `/done` are typed only, with no menu entry. The bot menu keeps its French
  descriptions and order and lists *Ajouter un bien* (`add`), *Ajouter des photos* (`photos`), on a pin-capable
  channel *Capturer la position d'un bien* (`position`), and last #853's *Mes mandats* (`mandates`), published
  without a leading slash. `/add` calls
  `OnboardingConversationService.start` as `/ajouter` did; `/cancel` calls the same combined position, photo and
  draft cancel as `/annuler` did, in that order. `/ajouter` and `/annuler` stay accepted unlisted as aliases of `/add`
  and `/cancel`. `<command>@<bot>` and any letter case are recognized; `/photos` and `/position` keep their
  behaviour.
- **`/done` (AC6, AC7, AC10):** `/done` finishes only a `/photos` selection with at least one saved photo
  (`photoAckCount > 0`): it returns exactly #852's finish reply, deletes the selection and touches no listing, image
  or stored file. In every other case it deletes and submits nothing and replies *Aucune photo à terminer.* followed by
  the approved next step in this precedence: a `/photos` selection with no saved photo keeps it and replies
  *Aucune photo à terminer. Envoyez une photo du bien, ou /cancel pour annuler la sélection.*; a pending `/position`
  capture keeps it and replies *Aucune photo à terminer. Envoyez la position du bien : pièce jointe › Position, ou
  /cancel pour annuler la sélection.*; an `/add` draft keeps it and replies *Aucune photo à terminer. Terminez l'étape
  en cours, ou envoyez /cancel pour abandonner le brouillon.*; with nothing in progress a verified agent gets *Aucune
  photo à terminer. Envoyez /add pour ajouter un bien, ou /photos pour ajouter des photos.* with *Ajouter un bien*
  (`OnboardingActions.START`) and *Ajouter des photos* (`OnboardingActions.PHOTO_UPLOAD`) buttons, while an unverified
  agent gets no message as `/annuler` does today. `/done` never runs its own KYC gate and follows `/annuler`'s
  group-chat and unlinked-chat refusals. `/done` touches neither a `/mandates` list nor any draft/selection it does not
  own.
- **Copy (AC5):** every bot message naming a command names the English one; no bot message mentions `/ajouter` or
  `/annuler`. Approved copy, verbatim: the intro line `Vos réponses sont conservées {ttl} h ; envoyez /cancel pour
  effacer.`; the cancelled line `Envoyez /add ou Ajouter un bien pour recommencer.`; the four *Aucune photo à
  terminer.* replies above. Menu descriptions and buttons (*Annuler*, *Terminer*, *Ajouter un bien*, *Ajouter des
  photos*) keep their French labels; `/photos`, `/position` and #853's `/mandates` copy is unchanged. One source for
  each command name (`OnboardingCommands`), read by the menu, the parser and the copy (DRY-1).
- **Repository rules:** [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and
  [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md).
  French UI copy and English code/KDoc/tests (DOC-4); `kotlin.test` and `mockito-kotlin` (TDD-3); tests mirror the
  main package; every KDoc says what the class/method is for and the non-obvious rules (DOC-2, DOC-3). Update the KDoc
  that names the old commands, including `TelegramConfiguration.MENU_COMMANDS`.
- **Tenancy and privacy (TEN-2, PRIV-2, PRIV-13, OPS-14):** every `/done` read runs in the caller's `TenantContext`
  and only reads the agent's own pending selection or draft; no new table, query, tenant predicate or log line, and
  no message text, identity, chat id or path is logged. `/done` reads state only; it never calls a delete or save in
  its no-finish paths.
- **Tests (TDD-1, TDD-2, TDD-7, TDD-8, DEEP-5):** every acceptance criterion has a test named `AC<n> - …` in this
  story's numbering; the ACs about copy pin exact strings; the ACs about behaviour pin the branch/refusal; update
  every existing assertion the new copy changes (the intro and cancelled copy) and keep the existing `/ajouter`,
  `/annuler`, #852 and #853 tests green as the alias and baseline coverage. In `PhotoUploadServiceTest` and
  `PositionCaptureServiceTest`, #851's sole-draft tests are named `AC5` (the story criterion #851 chose), not the
  inherited AC3 label: keep those names as merged. AC8 is a repository prototype baseline, not a runtime path: the
  prototype port and the Task 1 greps pin it.
- **Prototype port (DS-1, DS-2, UX-4):** only the story #854 delta goes into the standing mirror. Never copy a whole
  PRD prototype file over the standing one: keep the standing #848, #851, #852 and #853 content, and number this
  story's assumption **19** there (the PRD note numbers #853 as 17 and this story as 18, and its own assumption 19 is
  story #869's later delta). Keep #853's `mandates.html`
  (10 states), its *Mes mandats* / `/mandates` menu entry on all screens and its hub cards; apply this story's delta
  on top (including the `/add` menu command in `mandates.html`). The shared PRD prototype also carries #869's
  `mandate-ended` states (31 photo, 20 position states): port only #854's delta so the standing counts end at
  115/30/19/10. Do not touch `assets/` (CSS/JS), nor any state those stories own apart from the command names and the
  new `/done` states.

## Review Focus

1. **Command matching and aliases.** `/add`, `/cancel`, `/done`, `/ajouter` and `/annuler` match exactly or as
   `<command>@<bot>`, case-insensitively; a longer word such as `/addition` or `/cancelall` is not consumed;
   `/photos`, `/position` and #853's `/mandates` are unchanged; `/start` and unknown commands still return null.
   Pinned by the `OnboardingTelegramCommandTest` command-form tests and AC9 alias test.
2. **`/done` finishes only what has a saved photo.** A `/photos` selection with `photoAckCount > 0` goes through
   #852's `cancelCommand`/`finishOrCancel` (finish reply, selection deleted, listing and images untouched); a zero-photo
   selection, a pending `/position` capture and an `/add` draft are kept with their own guidance; the idle reply is
   reached only when none of the three exists; an unverified agent with no draft gets no message. Pinned by the
   service, command and endpoint AC6/AC7/AC10 tests.
3. **`/cancel` keeps `/annuler` semantics.** The combined order position, then photo, then draft is unchanged, an
   empty result sends no message, group and unlinked chats get today's refusal, and an unverified linked chat is not
   refused for KYC. Pinned by `OnboardingTelegramCommandTest` and the endpoint `/cancel` tests.
4. **Copy drift.** The intro says `/cancel`, the cancelled reply says `/add`, the four `/done` strings match the
   approved prototype character for character (including `›`), and no bot message mentions `/ajouter` or `/annuler`.
   The menu names carry no slash and keep their French descriptions; the *Annuler* and *Terminer* button labels stay
   French. Pinned by `OnboardingCopyTest` over every reply and the copy expectations updated across the tests.
5. **`/done` expiry and missing listing.** A saved-photo selection that expired, or whose listing is missing or
   foreign, follows #852's expired copy while the selection is discarded; a zero-photo selection is not expired or
   deleted by `/done`. Pinned by `PhotoUploadServiceTest`.
6. **Prototype mirror drift.** The standing README carries #848's section absent from the PRD note and numbers
   #851/#852/#853 as 16/17/18; merge only #854 changes, keep assumption 15 (#848), 16 (#851), 17 (#852) and 18 (#853),
   add this story's as 19, and end at 115 onboarding, 30 photo, 19 position and 10 mandates states. The shared PRD
   prototype also carries story #869's later `mandate-ended` delta (its assumption 19): do not port it. Never copy a
   whole PRD file over the standing one; no CSS/JS or unrelated state changes.
7. **#853's mandates flow stays intact.** `/mandates` stays a working command with its menu entry last, its copy,
   `MandateListService`, callback routing and `mandates.html` states; only its menu sheet's *Ajouter un bien* command
   changes to `/add` in the prototype and its command name comes from `OnboardingCommands` in code. Pinned by
   `OnboardingTelegramCommandTest`, `OnboardingMenuTest`, `TelegramMandatesEndpointTest` and the prototype checks.
8. **User-owned prose untouched.** `GLOSSARY.md`, `PRODUCT.md` and the PRD `README.md` keep the old names; no PR opens
   a change to them.

## Design of the interface change (DEEP-5, DEEP-7)

- **`OnboardingCommands`** (new singleton object in `onboarding/server/conversation`): `ADD = "/add"`,
  `CANCEL = "/cancel"`, `DONE = "/done"`, `PHOTOS = "/photos"`, `POSITION = "/position"`,
  `MANDATES = "/mandates"` (the value #853 introduces), `LEGACY_ADD = "/ajouter"`, `LEGACY_CANCEL = "/annuler"`,
  and `menuName(command): String = command.removePrefix("/")`.
  No dependency; unit tests and the menu/command/copy callers read it directly. Rejected alternative: keeping literal
  command strings in `OnboardingTelegramCommand`, `OnboardingMenu` and `OnboardingCopy` — three places to drift.
- **`OnboardingCopy`**: four new pure builders, `photoUploadNothingToFinish(): ChatReply`,
  `positionNothingToFinish(): ChatReply`, `draftNothingToFinish(): ChatReply` and `nothingToFinish(): ChatReply` (the
  last carrying the *Ajouter un bien* and *Ajouter des photos* buttons). Rejected alternative: one parameterised
  builder taking the whole next-step sentence — the callers would then hold the copy (DRY-1, SOC-1).
- **`PhotoUploadService.doneCommand(agentId: Long): ChatReply?`**: null without a selection; `photoAckCount > 0`
  delegates to `cancelCommand(agentId)` (which returns #852's finish summary and deletes the selection); a
  zero-photo selection returns `OnboardingCopy.photoUploadNothingToFinish()` unchanged. Rejected alternative: a
  new private finish helper duplicating #852's `finishOrCancel`.
- **`PositionCaptureService.doneCommand(agentId: Long): ChatReply?`**: null without a pending capture, otherwise
  `OnboardingCopy.positionNothingToFinish()` without touching the selection.
- **`OnboardingConversationService.doneCommand(agentId: Long): ChatReply`**: an active draft returns
  `OnboardingCopy.draftNothingToFinish()`; without a draft, an unverified agent returns `ChatReply(emptyList())` (as
  `/annuler` today) and a verified agent returns `OnboardingCopy.nothingToFinish()`. Rejected alternative: building
  the idle reply in `OnboardingTelegramCommand`, which does not see the agent's KYC status and would need a new
  service dependency (SOC-2).
- **`OnboardingTelegramCommand.done(message)`**: private-chat check, group refusal, link lookup, unlinked reply, then
  in the link's tenant `photoUploadService.doneCommand(agentId) ?: positionService.doneCommand(agentId) ?:
  conversation.doneCommand(agentId)`, with failures mapped to `unavailable` and logged `action=DONE outcome=UNAVAILABLE`.
  `OnboardingTelegramCommand` keeps one `matches(head, vararg commands)` helper for exact and `@<bot>` forms;
  its `mandates(message)` handler and `mandateListService` dependency from #853 stay, dispatched through
  `matches(head, OnboardingCommands.MANDATES)`.

Weighed alternatives for the `/done` dispatch: putting the pending-state checks in `OnboardingTelegramCommand` itself
(rejected: the adapter would read three repositories past the services, SOC-2/DEEP-1); a new `OnboardingDoneService`
(rejected: it would duplicate each flow's knowledge of its pending state and its copy, KISS-1/YAGNI-1).

## File Structure

| Path | Change |
| --- | --- |
| `docs/prototype/server/telegram-onboarding/README.md` | story #854 delta, assumption 18, counts 115/30/19 (Task 1) |
| `docs/prototype/server/telegram-onboarding/onboarding.html` | menu `/add`, `/add` bubbles, `/cancel` intro and cancelled, `done-draft`, `done-nothing`, 115 states (Task 1) |
| `docs/prototype/server/telegram-onboarding/photos.html` | menu `/add`, `/cancel` in `cancelled` and `finished-annuler`, `finished-done`, `done-nothing`, 30 states (Task 1) |
| `docs/prototype/server/telegram-onboarding/position.html` | menu `/add`, `/cancel` in `cancelled`, `done-nothing`, 19 states (Task 1) |
| `docs/prototype/server/telegram-onboarding/mandates.html` | #853's 10 states kept; menu *Ajouter un bien* `/add`, `mid-action` caption `/add` (Task 1) |
| `docs/prototype/server/telegram-onboarding/index.html` | hub notes and links `/add`, `/cancel`, the #853 hub cards kept and the new states (Task 1) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCommands.kt` | new slash-command constants and `menuName` (Task 2) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingMenu.kt` | menu command `add` via `OnboardingCommands`; KDoc (Task 2) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt` | English command names in copy, four `/done` builders; KDoc (Task 2) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/platform/TelegramConfiguration.kt` | menu KDoc `/add`, `/mandates` (Task 2) |
| `modules/ndopify-server/src/test/kotlin/.../conversation/OnboardingMenuTest.kt` | menu `add` (Task 2) |
| `modules/ndopify-server/src/test/kotlin/.../conversation/OnboardingCopyTest.kt` | copy expectations and AC5/AC10 copy tests (Task 2) |
| `modules/ndopify-server/src/test/kotlin/.../conversation/OnboardingDraftSummaryTest.kt` | cancelled reply `/add` (Task 2) |
| `modules/ndopify-server/src/test/kotlin/.../service/OnboardingDraftLifecycleConversationTest.kt` | intro `/cancel` and cancelled `/add` copy (Task 2) |
| `modules/ndopify-server/src/test/kotlin/.../service/OnboardingSaleConversationServiceTest.kt` | intro `/cancel` copy (Task 2) |
| `modules/ndopify-server/src/main/kotlin/.../service/PhotoUploadService.kt` | `doneCommand`; KDoc `/cancel` (Task 3) |
| `modules/ndopify-server/src/main/kotlin/.../service/PositionCaptureService.kt` | `doneCommand`; KDoc `/cancel` (Task 3) |
| `modules/ndopify-server/src/main/kotlin/.../service/OnboardingConversationService.kt` | `doneCommand`; KDoc `/cancel` (Task 3) |
| `modules/ndopify-server/src/test/kotlin/.../service/PhotoUploadServiceTest.kt` | AC6/AC10 `doneCommand` tests (Task 3) |
| `modules/ndopify-server/src/test/kotlin/.../service/PositionCaptureServiceTest.kt` | AC10 `doneCommand` tests (Task 3) |
| `modules/ndopify-server/src/test/kotlin/.../service/OnboardingConversationServiceTest.kt` | AC4/AC7/AC10 `doneCommand` tests (Task 3) |
| `modules/ndopify-server/src/main/kotlin/.../telegram/OnboardingTelegramCommand.kt` | `/add`, `/cancel`, `/done` and the aliases; `done`; KDoc (Task 4) |
| `modules/ndopify-server/src/test/kotlin/.../telegram/OnboardingTelegramCommandTest.kt` | AC2/AC3/AC4/AC6/AC7/AC9/AC10 command tests (Task 4) |
| `modules/ndopify-server/src/test/kotlin/.../endpoint/TelegramOnboardingEntryEndpointTest.kt` | menu `add`, `/add`, intro copy, AC4 refusals, idle `/done` (Task 5) |
| `modules/ndopify-server/src/test/kotlin/.../endpoint/TelegramOnboardingDraftLifecycleEndpointTest.kt` | copy updates, `/cancel`, AC7 `/done`, aliases (Task 5) |
| `modules/ndopify-server/src/test/kotlin/.../endpoint/TelegramOnboardingSaleConfirmEndpointTest.kt` | intro copy `/cancel` (Task 5) |
| `modules/ndopify-server/src/test/kotlin/.../endpoint/TelegramOnboardingConfirmEndpointTest.kt` | intro copy `/cancel` (Task 5) |
| `modules/ndopify-server/src/test/kotlin/.../endpoint/TelegramOnboardingIsolationEndpointTest.kt` | cancelled copy `/add` (Task 5) |
| `modules/ndopify-server/src/test/kotlin/.../endpoint/TelegramPhotoUploadEndpointTest.kt` | AC3/AC6/AC10 `/cancel` and `/done` webhook tests (Task 5) |
| `modules/ndopify-server/src/test/kotlin/.../endpoint/TelegramPositionCaptureEndpointTest.kt` | AC3/AC10 `/cancel` and `/done`, copy `/add` (Task 5) |
| `modules/ndopify-server/src/test/kotlin/.../endpoint/TelegramPhotoUploadIsolationEndpointTest.kt` | menu `add` (Task 5) |
| `modules/ndopify-server/src/test/kotlin/.../endpoint/TelegramPositionCaptureIsolationEndpointTest.kt` | menu `add` (Task 5) |
| `modules/ndopify-server/src/test/kotlin/.../platform/telegram/TelegramWebhookRegistrationTest.kt` | menu `add` (Task 5) |

## Tasks

### Task 1: Port story #854's prototype delta into the standing prototype

**Component:** `docs/prototype/server/telegram-onboarding/` (no build).

- [ ] Read the approved delta in the PRD prototype (`../prototype/onboarding.html`, `../prototype/photos.html`,
  `../prototype/position.html`, `../prototype/mandates.html`, `../prototype/index.html`, `../prototype/README.md`, on
  `bir` after publication or in the grooming worktree). The standing baseline is after #851, #852 and #853 merged
  (it already has `mandates.html` and the *Mes mandats* / `/mandates` menu entry); apply only the story #854 changes
  on top of it. The PRD prototype also carries story #869's later `mandate-ended` states (31 photo, 20 position
  states): do not copy them.
- [ ] Apply the #854 delta to the standing
  [`onboarding.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/telegram-onboarding/onboarding.html):
  - the bot menu sheet lists *Ajouter un bien* `/add`, *Ajouter des photos* `/photos`, *Capturer la position d'un bien*
    `/position`; every visible `/ajouter` bubble and caption becomes `/add`; the intro line becomes *Vos réponses sont
    conservées 48 h ; envoyez /cancel pour effacer.*; the `cancelled` state bubble and caption use `/cancel` and its
    reply says *Envoyez /add ou Ajouter un bien pour recommencer.*;
  - add the two states `done-draft` (*Aucune photo à terminer. Terminez l'étape en cours, ou envoyez /cancel pour
    abandonner le brouillon.*, keeping the draft and its keyboard) and `done-nothing` (*Aucune photo à terminer. Envoyez
    /add pour ajouter un bien, ou /photos pour ajouter des photos.*, with the *Ajouter un bien* and *Ajouter des
    photos* buttons), with their captions, `data-title`s and state-index links; 115 states.
- [ ] Apply the #854 delta to the standing
  [`photos.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/telegram-onboarding/photos.html):
  - the bot menu sheet uses `/add`; the `cancelled` and `finished-annuler` (id kept) bubbles and captions use `/cancel`;
  - add `finished-done` (`/done` after one saved photo, same finish reply as *Terminer* with *Ouvrir Partner Central*)
    and `done-nothing` (*Aucune photo à terminer. Envoyez une photo du bien, ou /cancel pour annuler la sélection.*,
    keeping the selection and its keyboard), with their captions, `data-title`s and state-index links; 30 states.
- [ ] Apply the #854 delta to the standing
  [`position.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/telegram-onboarding/position.html):
  the bot menu sheet uses `/add`; the `cancelled` bubble and caption use `/cancel`; add `done-nothing` (*Aucune photo à
  terminer. Envoyez la position du bien : pièce jointe › Position, ou /cancel pour annuler la sélection.*, keeping the
  capture and its keyboard) with its caption, `data-title` and state-index link; 19 states.
- [ ] Apply the #854 delta to the standing
  [`mandates.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/telegram-onboarding/mandates.html)
  (#853's screen, 10 states): keep every state, button, note and copy; change the menu sheet's *Ajouter un bien* to
  `/add` and the `mid-action` caption's old command to `/add`, and the header flow link/order stays; no `/annuler`
  copy in the screen.
- [ ] Apply the #854 hub changes to the standing
  [`index.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/telegram-onboarding/index.html):
  every `/ajouter` becomes `/add`, every `/annuler` becomes `/cancel`, add the links for the new states and update the
  onboarding, position, photo-upload and mandates notes; keep the existing #848, #851, #852 and #853 links, hub cards
  and notes.
- [ ] Merge the #854 sections into the standing
  [`README.md`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/telegram-onboarding/README.md) on
  top of the existing #848, #851, #852 and #853 sections: screen descriptions and counts (onboarding 115, photos 30,
  position 19, mandates 10), state-switch flow, flows, risk rows, screen table, copy, sample data, UX-4 record, UX-5
  note and handoff. Rename the old `/ajouter`/`/annuler` mentions in the standing prose to `/add`/`/cancel`, so only
  the assumption 19 sentence recording the aliases keeps the old names. Keep assumptions 1–18 and add the story #854
  assumption as **19** (the PRD note numbers #853 as 17 and this story as 18; its 19 is #869's).
- [ ] Do not copy a whole PRD file over a standing file; do not touch `assets/` (CSS/JS) or any state outside the
  changes above.
- [ ] Check:
  `for f in onboarding.html photos.html position.html mandates.html; do grep -c 'data-screen-state=' docs/prototype/server/telegram-onboarding/$f; done`
  prints `115`, `30`, `19`, `10`;
  `grep -rho 'data-screen-state="\(done-draft\|done-nothing\|finished-done\)"' docs/prototype/server/telegram-onboarding`
  finds `done-draft` once, `finished-done` once and `done-nothing` three times;
  `grep -rn -E '/ajouter|/annuler' docs/prototype/server/telegram-onboarding` prints only the README line recording the
  old aliases as accepted unlisted;
  `grep -o 'Mes mandats' docs/prototype/server/telegram-onboarding/onboarding.html | wc -l` prints `1`, `photos.html`
  `1`, `position.html` `2`, and `grep -c 'data-screen-state=' docs/prototype/server/telegram-onboarding/mandates.html`
  prints `10`; `git diff --name-only` for this task names only the six prototype files (including `mandates.html`).

### Task 2: One source for the command names and the English copy

**Component:** `server`.

- [ ] Add
  `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCommands.kt`:

```kotlin
package com.wutsi.ndopify.onboarding.server.conversation

/**
 * The slash commands of the Telegram bot's onboarding conversation, position capture and photo upload, with the
 * unlisted French aliases kept working after the rename. [menuName] gives the bare command the bot menu publishes.
 */
object OnboardingCommands {
    const val ADD = "/add"
    const val CANCEL = "/cancel"
    const val DONE = "/done"
    const val PHOTOS = "/photos"
    const val POSITION = "/position"
    const val MANDATES = "/mandates"

    /** The retired French command names, still accepted unlisted as aliases of [ADD] and [CANCEL]. */
    const val LEGACY_ADD = "/ajouter"
    const val LEGACY_CANCEL = "/annuler"

    fun menuName(command: String): String = command.removePrefix("/")
}
```

- [ ] In
  [`OnboardingMenu.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingMenu.kt):
  read the menu names through `OnboardingCommands.menuName(...)` (`ADD`, `PHOTOS`, `POSITION` only when
  `capabilities.supportsLocationPin`, and the #853 `MANDATES` entry last), keeping the same order and French
  descriptions; update the KDoc to `/add`, `/photos`, `/position`, `/mandates` and note `/cancel` and `/done` are typed
  only:

```kotlin
object OnboardingMenu {
    fun commands(capabilities: ChatCapabilities): List<ChatMenuCommand> = buildList {
        add(ChatMenuCommand(OnboardingCommands.menuName(OnboardingCommands.ADD), OnboardingCopy.AJOUTER_UN_BIEN))
        add(ChatMenuCommand(OnboardingCommands.menuName(OnboardingCommands.PHOTOS), OnboardingCopy.AJOUTER_DES_PHOTOS))
        if (capabilities.supportsLocationPin) {
            add(
                ChatMenuCommand(
                    OnboardingCommands.menuName(OnboardingCommands.POSITION),
                    OnboardingCopy.CAPTURER_POSITION,
                ),
            )
        }
        add(ChatMenuCommand(OnboardingCommands.menuName(OnboardingCommands.MANDATES), OnboardingCopy.MES_MANDATS))
    }
}
```

- [ ] In
  [`OnboardingCopy.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt):
  - keep #853's mandates copy and builders untouched;
  - replace the literal command names in `POSITION_CANCELLED`, `POSITION_EXPIRED`, `POSITION_REMINDER`,
    `PHOTO_UPLOAD_CANCELLED`, `PHOTO_UPLOAD_EXPIRED`, `photoUploadLeftDraft`, `intro` and `cancelled` with
    `OnboardingCommands.POSITION`, `OnboardingCommands.PHOTOS`, `OnboardingCommands.CANCEL` and
    `OnboardingCommands.ADD`; the strings' bytes do not change except the intro's `/annuler` → `/cancel` and the
    cancelled reply's `/ajouter` → `/add`;
  - keep `intro(ttlHours)`'s text `Vos réponses sont conservées $ttlHours h ; envoyez /cancel pour effacer.` and the
    cancelled text `Envoyez /add ou Ajouter un bien pour recommencer.`;
  - add the four `/done` builders before the `// --- Access and entry ---` section:

```kotlin
    // --- /done ---

    /** The `/done` reply when a `/photos` selection has no saved photo yet, keeping the selection. */
    fun photoUploadNothingToFinish(): ChatReply = ChatReply.one(
        ChatMessage(
            "Aucune photo à terminer. Envoyez une photo du bien, ou " + OnboardingCommands.CANCEL +
                " pour annuler la sélection.",
        ),
    )

    /** The `/done` reply while a `/position` capture is pending, keeping the capture. */
    fun positionNothingToFinish(): ChatReply = ChatReply.one(
        ChatMessage(
            "Aucune photo à terminer. Envoyez la position du bien : pièce jointe › Position, ou " +
                OnboardingCommands.CANCEL + " pour annuler la sélection.",
        ),
    )

    /** The `/done` reply during an `/add` draft, keeping the draft. */
    fun draftNothingToFinish(): ChatReply = ChatReply.one(
        ChatMessage(
            "Aucune photo à terminer. Terminez l'étape en cours, ou envoyez " + OnboardingCommands.CANCEL +
                " pour abandonner le brouillon.",
        ),
    )

    /** The `/done` reply when nothing is in progress, with *Ajouter un bien* and *Ajouter des photos*. */
    fun nothingToFinish(): ChatReply = ChatReply.one(
        ChatMessage(
            "Aucune photo à terminer. Envoyez " + OnboardingCommands.ADD + " pour ajouter un bien, ou " +
                OnboardingCommands.PHOTOS + " pour ajouter des photos.",
            listOf(
                ChatButton(AJOUTER_UN_BIEN, action = OnboardingActions.START),
                ChatButton(AJOUTER_DES_PHOTOS, action = OnboardingActions.PHOTO_UPLOAD),
            ),
        ),
    )
```

  - update the KDocs that name `/ajouter` or `/annuler` (`intro`, `cancelled`, `photoUploadLeftDraft`, class-level
    command mentions) to `/add`, `/cancel`.
- [ ] In
  [`TelegramConfiguration.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/platform/TelegramConfiguration.kt)
  update the `MENU_COMMANDS` KDoc to `/add`, `/photos`, `/mandates` and, on this pin-capable channel, `/position`.

**Tests, first failing then passing:**

- [ ] `OnboardingMenuTest`: expected commands become `ChatMenuCommand("add", "Ajouter un bien")`,
  `ChatMenuCommand("photos", "Ajouter des photos")`, on a pin-capable channel
  `ChatMenuCommand("position", "Capturer la position d'un bien")`, and always last #853's
  `ChatMenuCommand("mandates", "Mes mandats")`; rename the test to mention `add, photos, position and mandates`.
- [ ] `OnboardingCopyTest`:
  - update every intro expectation to `Vos réponses sont conservées 48 h ; envoyez /cancel pour effacer.` and every
    cancelled expectation to `Envoyez /add ou Ajouter un bien pour recommencer.` (also `OnboardingCopy.intro(24)`);
  - add the new builders to `allCopy()`;
  - add the AC5 copy sweep and the AC10 copy test:

```kotlin
    @Test
    fun `AC5 - every command-naming reply uses the English command`() {
        assertEquals(
            "Vos réponses sont conservées 48 h ; envoyez /cancel pour effacer.",
            OnboardingCopy.intro(48).substringAfter("\n\n"),
        )
        assertEquals(
            "Envoyez /add ou Ajouter un bien pour recommencer.",
            OnboardingCopy.cancelled("").substringAfter("\n\n"),
        )
        assertTrue(OnboardingCopy.PHOTO_UPLOAD_CANCELLED.contains("/photos"))
        assertTrue(OnboardingCopy.PHOTO_UPLOAD_EXPIRED.contains("/photos"))
        assertTrue(OnboardingCopy.photoUploadLeftDraft("Bien").messages.single().text.contains("/photos"))
        assertTrue(OnboardingCopy.POSITION_CANCELLED.contains("/position"))
        assertTrue(OnboardingCopy.POSITION_EXPIRED.contains("/position"))
        assertTrue(OnboardingCopy.POSITION_REMINDER.contains("/position"))
        val copy = allCopy() + listOf(
            OnboardingCopy.photoUploadNothingToFinish().messages.single().text,
            OnboardingCopy.positionNothingToFinish().messages.single().text,
            OnboardingCopy.draftNothingToFinish().messages.single().text,
            OnboardingCopy.nothingToFinish().messages.single().text,
        )
        assertTrue(copy.none { it.contains("/ajouter") || it.contains("/annuler") })
    }

    @Test
    fun `AC10 - done replies with nothing to finish keep the pending state and name the next step`() {
        assertEquals(
            "Aucune photo à terminer. Envoyez une photo du bien, ou /cancel pour annuler la sélection.",
            OnboardingCopy.photoUploadNothingToFinish().messages.single().text,
        )
        assertTrue(OnboardingCopy.photoUploadNothingToFinish().messages.single().buttons.isEmpty())
        assertEquals(
            "Aucune photo à terminer. Envoyez la position du bien : pièce jointe › Position, " +
                "ou /cancel pour annuler la sélection.",
            OnboardingCopy.positionNothingToFinish().messages.single().text,
        )
        assertTrue(OnboardingCopy.positionNothingToFinish().messages.single().buttons.isEmpty())
        assertEquals(
            "Aucune photo à terminer. Terminez l'étape en cours, ou envoyez /cancel pour abandonner le brouillon.",
            OnboardingCopy.draftNothingToFinish().messages.single().text,
        )
        assertTrue(OnboardingCopy.draftNothingToFinish().messages.single().buttons.isEmpty())
        val idle = OnboardingCopy.nothingToFinish().messages.single()
        assertEquals(
            "Aucune photo à terminer. Envoyez /add pour ajouter un bien, ou /photos pour ajouter des photos.",
            idle.text,
        )
        assertEquals(
            listOf(
                ChatButton("Ajouter un bien", action = OnboardingActions.START),
                ChatButton("Ajouter des photos", action = OnboardingActions.PHOTO_UPLOAD),
            ),
            idle.buttons,
        )
    }
```

- [ ] Update the changed copy expectations in `OnboardingDraftSummaryTest` (`Envoyez /add ou Ajouter un bien pour
  recommencer.`), `OnboardingDraftLifecycleConversationTest` (the same cancelled line and the intro line
  `Vos réponses sont conservées 24 h ; envoyez /cancel pour effacer.`) and `OnboardingSaleConversationServiceTest`
  (the intro line `Vos réponses sont conservées 48 h ; envoyez /cancel pour effacer.`).
- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingCopyTest,OnboardingMenuTest,OnboardingDraftSummaryTest,OnboardingDraftLifecycleConversationTest,OnboardingSaleConversationServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 3: `/done` in the three services

**Component:** `server`.

- [ ] In
  [`PhotoUploadService.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/PhotoUploadService.kt)
  add `doneCommand` beside `cancelCommand`, and update the class and `cancelCommand` KDocs to name `/cancel` and its
  `/annuler` alias:

```kotlin
    /**
     * Answers `/done` for the agent's pending photo selection: null when none exists; a selection with at least one
     * saved photo finishes exactly as the *Terminer* button (the finish reply, selection deleted, listing untouched);
     * a selection with no saved photo is kept and answered with the *Aucune photo à terminer* guidance. Never touches
     * a listing, its images or a stored file.
     */
    fun doneCommand(agentId: Long): ChatReply? {
        val selection = selectionDao.findByAgentId(agentId) ?: return null
        if (selection.photoAckCount > 0) return cancelCommand(agentId)
        return OnboardingCopy.photoUploadNothingToFinish()
    }
```

  On the base #852 is merged: with `photoAckCount > 0` `cancelCommand` returns the #852 finish reply (or the expired
  copy when the selection expired or its listing is missing or foreign) and deletes the selection; the zero-photo
  path returns `OnboardingCopy.photoUploadCancelled()`.
- [ ] In
  [`PositionCaptureService.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/PositionCaptureService.kt)
  add `doneCommand` beside `cancelCommand`, and update the class and `cancelCommand` KDocs to name `/cancel` and its
  `/annuler` alias:

```kotlin
    /**
     * Answers `/done` while the agent has a pending position capture: null when none exists, otherwise the *Aucune
     * photo à terminer* guidance inviting to send the location pin or `/cancel`, leaving the selection untouched.
     */
    fun doneCommand(agentId: Long): ChatReply? =
        if (selectionDao.findByAgentId(agentId) == null) null else OnboardingCopy.positionNothingToFinish()
```

- [ ] In
  [`OnboardingConversationService.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationService.kt)
  add `doneCommand` after `cancel`, and update `cancel`'s KDoc to name `/cancel` and its `/annuler` alias:

```kotlin
    /**
     * Answers `/done` once the photo-upload and position-capture flows have no pending state for the agent: an active
     * `/add` draft keeps it and returns the reminder to finish the current step or send `/cancel`; with no draft a
     * verified agent gets the idle reply offering `/add` and `/photos`; an unverified agent gets no message, as
     * `/annuler` does today. Never deletes or submits anything.
     */
    fun doneCommand(agentId: Long): ChatReply {
        if (draftDao.findByAgentId(agentId) != null) return OnboardingCopy.draftNothingToFinish()
        val agent = agentService.findWithNeighborhoodsById(agentId)
        if (agent.party.kycStatus != KycStatus.VERIFIED) return ChatReply(emptyList())
        return OnboardingCopy.nothingToFinish()
    }
```

**Tests, first failing then passing:**

- [ ] In `PhotoUploadServiceTest` add (beside #851's `AC5 - a sole draft is offered directly with its full identity
  body, photo count and short choice label`, on #852's `selection`/`stubSelection` helpers and `photoUploadFinished`):

```kotlin
    @Test
    fun `AC6 - doneCommand finishes a selection with saved photos like Terminer and keeps the photos`() {
        val active = selection(photoAckCount = 2, photoAckMessageId = 501L)
        stubSelection(active)
        doReturn(Optional.of(listing1001)).whenever(listingDao).findById(1001L)

        val reply = service.doneCommand(AGENT_ID)

        assertEquals(
            OnboardingCopy.photoUploadFinished(RENTER_IDENTITY, 2, 1001L, "https://npc.example"),
            reply,
        )
        verify(selectionDao).delete(active)
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingImageService)
    }

    @Test
    fun `AC10 - doneCommand with no saved photo keeps the selection and returns the photo guidance`() {
        val active = selection(photoAckCount = 0)
        stubSelection(active)

        val reply = service.doneCommand(AGENT_ID)

        assertEquals(OnboardingCopy.photoUploadNothingToFinish(), reply)
        verify(selectionDao, never()).delete(any())
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingDao, listingImageService)
    }

    @Test
    fun `AC10 - doneCommand without a selection returns null`() {
        stubSelection(null)

        assertNull(service.doneCommand(AGENT_ID))
        verify(selectionDao, never()).delete(any())
        verifyNoInteractions(listingDao, listingImageService)
    }
```

- [ ] In `PositionCaptureServiceTest` add (beside #851's `AC5 - a sole draft is offered directly and no draft listing
  returns the Partner Central fallback`):

```kotlin
    @Test
    fun `AC10 - doneCommand with a pending capture keeps it and returns the position guidance`() {
        val active = selection()
        stubSelection(active)

        val reply = service.doneCommand(AGENT_ID)

        assertEquals(OnboardingCopy.positionNothingToFinish(), reply)
        verify(selectionDao, never()).delete(any())
        verify(selectionDao, never()).save(any())
        verifyNoInteractions(listingDao, listingService)
    }

    @Test
    fun `AC10 - doneCommand without a pending capture returns null`() {
        stubSelection(null)

        assertNull(service.doneCommand(AGENT_ID))
        verify(selectionDao, never()).delete(any())
        verifyNoInteractions(listingDao, listingService)
    }
```

- [ ] In `OnboardingConversationServiceTest` add:

```kotlin
    @Test
    fun `AC7 - doneCommand with an active draft replies the draft reminder and keeps the draft`() {
        service.start(AGENT_ID)
        val before = assertNotNull(drafts[AGENT_ID])
        val saved = saveCount

        val reply = service.doneCommand(AGENT_ID)

        assertEquals(OnboardingCopy.draftNothingToFinish(), reply)
        assertEquals(before, drafts[AGENT_ID])
        assertEquals(saved, saveCount)
        verify(draftDao, never()).deleteById(any())
    }

    @Test
    fun `AC10 - doneCommand with nothing in progress returns the idle reply with Ajouter un bien and Ajouter des photos`() {
        val reply = service.doneCommand(AGENT_ID)

        assertEquals(OnboardingCopy.nothingToFinish(), reply)
        assertEquals(draftDao.findByAgentId(AGENT_ID), null)
        verify(draftDao, never()).save(any())
        verify(draftDao, never()).deleteById(any())
    }

    @Test
    fun `AC4 - doneCommand for an unverified agent with no draft sends no message`() {
        val reply = service.doneCommand(UNVERIFIED_AGENT_ID)

        assertEquals(ChatReply(emptyList()), reply)
        verify(draftDao, never()).save(any())
        verify(draftDao, never()).deleteById(any())
    }
```

- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='PhotoUploadServiceTest,PositionCaptureServiceTest,OnboardingConversationServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 4: Dispatch `/add`, `/cancel`, `/done` and the aliases in `OnboardingTelegramCommand`

**Component:** `server`.

- [ ] In
  [`OnboardingTelegramCommand.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCommand.kt):
  - import `OnboardingCommands`;
  - keep #853's `mandateListService` dependency, `ACTION_MANDATES` and `mandates(message)` unchanged, and remove its
    private `MANDATES_COMMAND` constant in favour of `OnboardingCommands.MANDATES`;
  - replace the private command constants and the command `when` with a `matches(head, vararg commands)` helper reading
    `OnboardingCommands.ADD`, `OnboardingCommands.LEGACY_ADD`, `OnboardingCommands.PHOTOS`,
    `OnboardingCommands.POSITION`, `OnboardingCommands.CANCEL`, `OnboardingCommands.LEGACY_CANCEL`,
    `OnboardingCommands.DONE` and `OnboardingCommands.MANDATES`;
  - add `private fun done(message: TelegramMessage): TelegramReply` beside `cancel`, with the same private-chat,
    group and unlinked checks as `cancel`, then in the link's tenant
    `photoUploadService.doneCommand(link.agentId) ?: positionService.doneCommand(link.agentId) ?:
    conversation.doneCommand(link.agentId)`, catching any exception as `logOutcome(ACTION_DONE, "UNAVAILABLE")` and
    `conversation.unavailable()`;
  - set `ACTION_ADD = "ADD"`, `ACTION_CANCEL = "CANCEL"`, add `ACTION_DONE = "DONE"`, keep `PHOTOS`, `POSITION`,
    `TEXT`, `LOCATION`, `MEDIA`;
  - update the class KDoc (commands, aliases, `/done` precedence and that `/cancel` clears position, photo then draft).

```kotlin
            if (head.startsWith("/")) {
                return when {
                    matches(head, OnboardingCommands.ADD, OnboardingCommands.LEGACY_ADD) -> start(message)
                    matches(head, OnboardingCommands.PHOTOS) -> photos(message)
                    matches(head, OnboardingCommands.POSITION) -> position(message)
                    matches(head, OnboardingCommands.CANCEL, OnboardingCommands.LEGACY_CANCEL) -> cancel(message)
                    matches(head, OnboardingCommands.DONE) -> done(message)
                    matches(head, OnboardingCommands.MANDATES) -> mandates(message)
                    else -> null
                }
            }
```

```kotlin
    private fun done(message: TelegramMessage): TelegramReply {
        if (message.chat.type != PRIVATE_CHAT) {
            return TelegramOnboardingMapping.toReply(OnboardingCopy.group(botUsername))
        }
        return try {
            val link = telegramService.findByChatId(message.chat.id)
            if (link == null) {
                TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked())
            } else {
                TelegramOnboardingMapping.toReply(
                    inTenant(link) {
                        photoUploadService.doneCommand(link.agentId)
                            ?: positionService.doneCommand(link.agentId)
                            ?: conversation.doneCommand(link.agentId)
                    },
                )
            }
        } catch (ex: Exception) {
            logOutcome(ACTION_DONE, "UNAVAILABLE")
            TelegramOnboardingMapping.toReply(conversation.unavailable())
        }
    }

    private fun matches(head: String, vararg commands: String): Boolean =
        commands.any { head == it || head.startsWith("$it@") }
```

**Tests, first failing then passing:**

- [ ] In `OnboardingTelegramCommandTest` (#853 has already added `mandateListService`) keep every existing
  `/ajouter` and `/annuler` test green as the alias coverage; add:

```kotlin
    @Test
    fun `AC2 - add in a linked private chat starts the conversation in its tenant context`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(OnboardingCopy.entry(48)).whenever(conversation).start(AGENT_ID)

        val reply = command.replyTo(message("/add"))

        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.entry(48)), reply)
        verify(tenantSession).reopen()
        verify(conversation).start(AGENT_ID)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC4 - add cancel and done are matched case-insensitively with an optional bot suffix`() {
        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)

        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked()),
            command.replyTo(message("  /ADD@$BOT_USERNAME  ")),
        )
        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked()),
            command.replyTo(message("  /CANCEL@$BOT_USERNAME  ")),
        )
        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked()),
            command.replyTo(message("  /DONE@$BOT_USERNAME  ")),
        )
        verify(telegramService, times(3)).findByChatId(CHAT_ID)
        verifyNoInteractions(conversation)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC4 - add cancel and done in a group or unlinked chat answer as annuler does`() {
        listOf("/add", "/cancel", "/done").forEach { text ->
            assertEquals(
                TelegramOnboardingMapping.toReply(OnboardingCopy.group(BOT_USERNAME)),
                command.replyTo(message(text, type = "group")),
            )
        }
        doReturn(null).whenever(telegramService).findByChatId(CHAT_ID)
        listOf("/add", "/cancel", "/done").forEach { text ->
            assertEquals(
                TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked()),
                command.replyTo(message(text)),
            )
        }
        verify(telegramService, times(3)).findByChatId(CHAT_ID)
        verifyNoInteractions(photoUploadService, positionService, conversation)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC3 - cancel clears the position selection, then the photo selection, then the onboarding draft`() {
        val photoCancelled = OnboardingCopy.photoUploadCancelled()
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(photoCancelled).whenever(photoUploadService).cancelCommand(AGENT_ID)
        doReturn(ChatReply(emptyList())).whenever(conversation).cancel(AGENT_ID)

        val reply = command.replyTo(message("/cancel"))

        assertEquals(TelegramOnboardingMapping.toReply(photoCancelled), reply)
        val order = inOrder(positionService, photoUploadService, conversation)
        order.verify(positionService).cancelCommand(AGENT_ID)
        order.verify(photoUploadService).cancelCommand(AGENT_ID)
        order.verify(conversation).cancel(AGENT_ID)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC6 - done finishes a saved photo selection through the photo service`() {
        val finished = ChatReply.one(
            ChatMessage(
                "Photo ajoutée à Bien.",
                listOf(ChatButton("Ouvrir Partner Central", url = "https://npc.example/listings/1001/photos")),
            ),
        )
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(finished).whenever(photoUploadService).doneCommand(AGENT_ID)

        assertEquals(TelegramOnboardingMapping.toReply(finished), command.replyTo(message("/done")))
        verify(photoUploadService).doneCommand(AGENT_ID)
        verifyNoInteractions(positionService)
        verify(conversation, never()).doneCommand(AGENT_ID)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC10 - done with a pending position capture returns the position guidance`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(OnboardingCopy.positionNothingToFinish()).whenever(positionService).doneCommand(AGENT_ID)

        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.positionNothingToFinish()),
            command.replyTo(message("/done")),
        )
        verify(positionService).doneCommand(AGENT_ID)
        verify(conversation, never()).doneCommand(AGENT_ID)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC7 - done with an active draft returns the draft guidance`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(OnboardingCopy.draftNothingToFinish()).whenever(conversation).doneCommand(AGENT_ID)

        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.draftNothingToFinish()),
            command.replyTo(message("/done")),
        )
        verify(conversation).doneCommand(AGENT_ID)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC10 - done with nothing in progress returns the idle reply with Ajouter un bien and Ajouter des photos`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(OnboardingCopy.nothingToFinish()).whenever(conversation).doneCommand(AGENT_ID)

        val reply = command.replyTo(message("/done"))

        assertEquals(TelegramOnboardingMapping.toReply(OnboardingCopy.nothingToFinish()), reply)
        assertEquals(
            listOf("onb:${OnboardingActions.START}", "onb:${OnboardingActions.PHOTO_UPLOAD}"),
            reply?.messages?.single()?.buttons?.map { it.callbackData },
        )
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC4 - done for an unverified agent with no pending state sends no message`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(ChatReply(emptyList())).whenever(conversation).doneCommand(AGENT_ID)

        assertEquals(
            TelegramReply(emptyList()),
            command.replyTo(message("/done")),
        )
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC9 - ajouter and annuler stay accepted as unlisted aliases`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doReturn(OnboardingCopy.entry(48)).whenever(conversation).start(AGENT_ID)
        doReturn(OnboardingCopy.photoUploadCancelled()).whenever(photoUploadService).cancelCommand(AGENT_ID)
        doReturn(ChatReply(emptyList())).whenever(conversation).cancel(AGENT_ID)

        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.entry(48)),
            command.replyTo(message("/ajouter")),
        )
        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.photoUploadCancelled()),
            command.replyTo(message("/annuler")),
        )
        verify(conversation).start(AGENT_ID)
        assertNull(TenantContext.get())
    }

    @Test
    fun `AC10 - a done failure replies with unavailable and clears the tenant`() {
        doReturn(link).whenever(telegramService).findByChatId(CHAT_ID)
        doThrow(RuntimeException("boom")).whenever(photoUploadService).doneCommand(AGENT_ID)
        doReturn(OnboardingCopy.unavailable()).whenever(conversation).unavailable()

        assertEquals(
            TelegramOnboardingMapping.toReply(OnboardingCopy.unavailable()),
            command.replyTo(message("/done")),
        )
        assertNull(TenantContext.get())
    }
```

- [ ] Also assert in `AC1 - start and other slash commands are not consumed` that `/addition` and `/cancelall` are
  not consumed.
- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingTelegramCommandTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 5: Update and extend the Telegram webhook endpoint tests

**Component:** `server` (MySQL needed).

- [ ] `TelegramOnboardingEntryEndpointTest`:
  - update the menu expectation to `TelegramBotCommand("add", "Ajouter un bien")`, `("photos", "Ajouter des photos")`,
    `("position", "Capturer la position d'un bien")`, `("mandates", "Mes mandats")` (the #853 entry last) and the
    expected menu size (and rename the menu test's `ajouter` to `add`);
  - change the main entry test to send `/add` (renaming it from `ajouter` to `add`) and expect the intro line
    `Vos réponses sont conservées 48 h ; envoyez /cancel pour effacer.`;
  - extend the unlinked, unverified and group test with `/add`, `/cancel` and `/done` for an unlinked chat and a group
    chat (same link steps / group prompt as today), `/add` from an unverified chat (KYC prompt), `/cancel` and `/done`
    from an unverified linked chat sending no message and changing nothing; assert `/ajouter` and `/annuler` still give
    the same answers;
  - add `AC10 - done with nothing in progress replies Aucune photo à terminer and offers Ajouter un bien and Ajouter des
    photos`: send `/done` from the linked verified chat with no draft or selection; expect one message
    `Aucune photo à terminer. Envoyez /add pour ajouter un bien, ou /photos pour ajouter des photos.` and
    `TelegramButton("Ajouter un bien", callbackData = "onb:start")`,
    `TelegramButton("Ajouter des photos", callbackData = "onb:photo-upload")`; no draft, selection or creation.
- [ ] `TelegramOnboardingDraftLifecycleEndpointTest`:
  - update the cancelled copy to `Envoyez /add ou Ajouter un bien pour recommencer.` and the intro copy to `envoyez
    /cancel pour effacer.`;
  - add `AC3 - cancel discards the active draft with the same summary and /add guidance` (send `/cancel` after
    `startDraft()`; same reply as `/annuler` with the `/add` line; draft deleted);
  - add `AC7 - done during a draft keeps it and replies Aucune photo à terminer`: send `/done` with the step 4 draft
    active; expect `Aucune photo à terminer. Terminez l'étape en cours, ou envoyez /cancel pour abandonner le
    brouillon.` with no buttons; assert the draft is unchanged and nothing is created;
  - keep the existing `/ajouter`/`/annuler` scenarios as the AC9 alias coverage; the existing
    `AC2 - a second ajouter offers Reprendre and Recommencer without changing the draft` already covers a second
    `/ajouter` with an existing draft (keep it, no new test needed).
- [ ] `TelegramOnboardingSaleConfirmEndpointTest`, `TelegramOnboardingConfirmEndpointTest` and
  `TelegramOnboardingIsolationEndpointTest`: update their intro and cancelled copy expectations to `/cancel` and
  `/add` (`TelegramOnboardingSaleConfirmEndpointTest` and `TelegramOnboardingConfirmEndpointTest` each pin the intro
  line in their restart assertion; `TelegramOnboardingIsolationEndpointTest` pins the cancelled line).
- [ ] `TelegramPhotoUploadEndpointTest` (#851's short labels `ETIENNE_CHOICE` etc. and #852's `finishButton()` helper
  and `CANCELLED_TEXT` are already on the base):
  - add `AC6 - done after a saved photo finishes the selection like Terminer and keeps the photos`: choose listing
    1001, upload one image, send `/done`; expect `Photo ajoutée à $ETIENNE_IDENTITY.` with
    `TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listings/1001/photos")`, no *Annuler*; assert
    `photoSelection()` is null and the listing's images still include the added photo;
  - add `AC3 and AC6 - cancel after a saved photo finishes like annuler and keeps the photos`: choose a listing, upload
    one image, send `/cancel`; expect the same finish reply and the photo kept;
  - add `AC10 - done with no saved photo keeps the selection and returns the photo guidance`: choose listing 1001, send
    `/done` before any photo; expect `Aucune photo à terminer. Envoyez une photo du bien, ou /cancel pour annuler la
    sélection.` with no buttons; assert `photoSelection()` still exists with `photoAckCount == 0`;
  - add `AC3 - cancel with no saved photo clears the selection with today's reply`: choose listing 1001, send `/cancel`;
    expect `CANCELLED_TEXT` and `photoSelection()` null.
- [ ] `TelegramPositionCaptureEndpointTest`:
  - update the draft-cancel expectation `Envoyez /ajouter…` to `Envoyez /add ou Ajouter un bien pour recommencer.` and
    drive the cancel scenario with `/cancel`, keeping an `/annuler` alias scenario;
  - add `AC10 - done with a pending capture keeps it and returns the position guidance`: tap a listing in `/position`
    (or send `/position` and choose one), then send `/done`; expect `Aucune photo à terminer. Envoyez la position du
    bien : pièce jointe › Position, ou /cancel pour annuler la sélection.` with no buttons; assert
    `positionSelection()` still exists and the listing's position is unchanged; then send `/cancel` and expect the
    position cancelled copy with the selection cleared.
- [ ] `TelegramPhotoUploadIsolationEndpointTest` and `TelegramPositionCaptureIsolationEndpointTest`: update the menu
  expectations to `TelegramBotCommand("add", "Ajouter un bien")` and `ChatMenuCommand("add", "Ajouter un bien")`
  (renaming `ajouter` to `add` in the photo isolation test name), keeping #853's `mandates` / *Mes mandats* entry last
  in the `TelegramConfiguration.MENU_COMMANDS` and both `OnboardingMenu.commands(...)` lists.
- [ ] `TelegramWebhookRegistrationTest`: update its `setMyCommands` expectation to
  `TelegramBotCommand("add", "Ajouter un bien")`, `("photos", "Ajouter des photos")`,
  `("position", "Capturer la position d'un bien")` and `("mandates", "Mes mandats")` (the #853 entry last), and rename
  the test to mention `add, photos, position and mandates`.
- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramOnboardingEntryEndpointTest,TelegramOnboardingDraftLifecycleEndpointTest,TelegramOnboardingSaleConfirmEndpointTest,TelegramOnboardingConfirmEndpointTest,TelegramOnboardingIsolationEndpointTest,TelegramPhotoUploadEndpointTest,TelegramPositionCaptureEndpointTest,TelegramPhotoUploadIsolationEndpointTest,TelegramPositionCaptureIsolationEndpointTest,TelegramWebhookRegistrationTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 6: Full verification

- [ ] `mvn -pl modules/ndopify-server antrun:run@ktlint-format`, then
  `mvn -pl modules/ndopify-server -am verify` (ktlint, the whole suite, the JaCoCo gate; needs local MySQL and
  GreenMail as noted in the profile).
- [ ] Re-check the copy and prototype sweeps:
  `grep -rn -E '/ajouter|/annuler' modules/ndopify-server/src/main docs/prototype/server/telegram-onboarding` prints
  only KDocs/README lines naming the aliases and no user-visible copy;
  `for f in onboarding.html photos.html position.html mandates.html; do grep -c 'data-screen-state=' docs/prototype/server/telegram-onboarding/$f; done`
  prints `115`, `30`, `19`, `10`;
  `grep -n '^19\. \*\*English command-name' docs/prototype/server/telegram-onboarding/README.md` prints one line and
  #853's assumption 18 stays;
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramMandatesEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
  stays green (the #853 list, paging and isolation tests);
  `git status --porcelain` names only the files in the File Structure table (and no `.bir/` record, no `GLOSSARY.md`
  or `PRODUCT.md` change).

## QA

```yaml
- ac: AC1
  type: manual
  title: "The bot menu lists /add, /photos, /position and /mandates with French descriptions"
  as: "busy-agent"
  start: "server: Telegram bot private chat — open the bot menu"
  steps:
    - "Open the private chat with the Ndopify bot on TEST and open the bot menu."
    - "Read the command list and its descriptions."
  expect:
    - "/add is listed with *Ajouter un bien*, /photos with *Ajouter des photos*, /position with *Capturer la position d'un bien* where the channel supports pins, and /mandates with *Mes mandats*, in that order."
    - "No menu entry shows /ajouter, /cancel or /done; /mandates keeps the #853 entry."
    - "Every description is in French."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with the `menu` state of onboarding.html, photos.html, position.html and mandates.html; a pin-less channel omits /position as before."
- ac: AC2
  type: manual
  title: "Sending /add starts onboarding exactly as /ajouter did"
  as: "busy-agent"
  start: "server: Telegram bot private chat — send /add"
  steps:
    - "Send /add in a private chat with no draft."
    - "Read the two bot messages."
    - "Send /add again while the draft exists."
    - "Read the bot's reply and its buttons."
  expect:
    - "The first message is the *Ajouter un bien* intro ending *Vos réponses sont conservées 48 h ; envoyez /cancel pour effacer.*, followed by *Étape 1 sur 8 · Transaction* and *Location ou vente ?*."
    - "The second /add offers *Reprendre* and *Recommencer*."
    - "No reply mentions /ajouter."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with `entry` and `draft-exists`."
- ac: AC3
  type: manual
  title: "Sending /cancel drops the draft or pending selection like /annuler"
  as: "busy-agent"
  start: "server: Telegram bot private chat — send /cancel"
  steps:
    - "Send /add, choose Location to start a draft, then send /cancel and read the reply."
    - "Send /position, choose a draft listing, then send /cancel and read the reply."
  expect:
    - "The draft reply names the discarded draft and ends *Envoyez /add ou Ajouter un bien pour recommencer.*; the draft is gone."
    - "The position reply reads *Sélection annulée. Aucune position n'a été modifiée. Envoyez /position pour recommencer.*; the pending selection is cleared."
    - "No reply mentions /annuler."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with `cancelled` on onboarding.html and position.html."
- ac: AC4
  type: covered
  title: "Unlinked, unverified and group chats answer as today and command forms are recognized"
  note: "The group and unlinked refusals, the unverified non-KYC answer, the <command>@<bot> and case forms are pinned by OnboardingTelegramCommandTest and the entry endpoint test; TEST adds no different path for those chats."
- ac: AC5
  type: covered
  title: "Every command-naming bot message names the English command"
  note: "OnboardingCopyTest pins every reply's copy and asserts no bot message contains /ajouter or /annuler; the webhook tests pin the same rendered messages, so TEST adds no other copy path."
- ac: AC6
  type: manual
  title: "/done after a saved photo finishes the upload like Terminer, and /cancel keeps the photos"
  as: "busy-agent"
  start: "server: Telegram bot private chat — send /photos"
  steps:
    - "Send /photos, choose a draft listing, and send one image."
    - "Send /done and read the reply."
    - "Send /photos, choose a listing with a draft, send one image, then send /cancel and read the reply."
    - "Open Partner Central from the reply's button and check the listing's photos."
  expect:
    - "The /done reply reads *Photo ajoutée à [bien].* (or *N photos ajoutées à [bien].*) with *Ouvrir Partner Central* and no *Annuler* button."
    - "The /cancel reply after a saved photo reads the same finish reply."
    - "The saved photos are still on the listing's photos page."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/photos.html"
  note: "Compare with `finished-done` and `finished-annuler` (the /cancel case)."
- ac: AC7
  type: covered
  title: "/done during an /add draft keeps it and reminds to finish or /cancel"
  note: "The draft reminder and the untouched draft are pinned by OnboardingConversationService.doneCommand, OnboardingTelegramCommandTest and the draft lifecycle endpoint test; TEST adds no different path."
- ac: AC8
  type: covered
  title: "The standing prototype baseline names the English commands"
  note: "The standing prototype is a repository artifact, not a deployed TEST surface: Task 1's prototype port and its grep checks pin /add, /cancel, /done across the four screens and the absence of the old commands, keeping #853's mandates screen."
- ac: AC9
  type: covered
  title: "/ajouter and /annuler keep working as unlisted aliases"
  note: "The existing /ajouter and /annuler tests stay green and the AC9 tests pin both aliases; the menu tests assert neither appears in the bot menu, so TEST adds no different path."
- ac: AC10
  type: covered
  title: "/done with nothing to finish deletes nothing and gives the next step"
  note: "The four /done replies and buttons and the untouched selection, capture and draft are pinned by OnboardingCopyTest, the three service tests, OnboardingTelegramCommandTest and the photo/position/entry endpoint tests; TEST adds no different path."
```
