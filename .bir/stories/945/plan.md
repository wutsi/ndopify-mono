# Server cancel any pending action from the bot menu (#945) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**PRD:** PRD-004
**Story:** [#945](https://github.com/wutsi/ndopify-mono/issues/945) (`UI: yes` · Epic #944)
**Base:** cd27aaaff824fea2c928a2a331db35eba2474c35
**Builds on:** none
**Prototype (approved):** reused unchanged from PRD-004 (status `ready`, PRD decisions 22–24) —
[`.bir/prd/004-telegram-property-onboarding/prototype/onboarding.html`](../../prd/004-telegram-property-onboarding/prototype/onboarding.html)
(`menu`, `cancel-idle`, `cancelled`),
[`photos.html`](../../prd/004-telegram-property-onboarding/prototype/photos.html) (`menu`, `cancelled`,
`finished-annuler`),
[`position.html`](../../prd/004-telegram-property-onboarding/prototype/position.html) (`menu`, `unsupported-menu`,
`cancelled`),
[`mandates.html`](../../prd/004-telegram-property-onboarding/prototype/mandates.html) (`menu`) and the design note's
assumption 21 (standing prototype assumption 22); delta: none

**Stands on:** merged #749–#753, #783, #786, #793, #817, #818, #819, #834, #841, #848, #851, #852, #853, #854, #869
and #871 (PRD-004 capabilities 1–12, closed epic #748): the bot menu, the `/cancel` command and its unlisted
`/annuler` alias, the position capture, the photo upload, the open mandates list, the English command names and the
standing prototype `docs/prototype/server/telegram-onboarding/` are on the base. This story adds the `/cancel` menu
entry and the idle reply for `/cancel`; it changes no cancellation reply nor clearing order.

**Goal:** The bot menu lists *Annuler l'ajout d'un bien* (`/cancel`) right after *Ajouter un bien* (`/add`) on every
channel — order `/add`, `/cancel`, `/photos`, `/position` (where the channel supports pins), `/mandates`, `/done`
typed only. The menu entry sends `/cancel` like the typed command: it clears a pending `/position` selection, then a
pending `/photos` selection, then an `/add` draft, each with its flow's existing cancellation reply, in that order.
With nothing in progress a linked KYC-verified agent gets *Aucune action en cours à annuler. Envoyez /add pour ajouter
un bien.* with an *Ajouter un bien* button; a group is refused, an unlinked chat gets the link guidance and an
unverified agent gets no message, as today.

**Architecture:** `modules/ndopify-server` only, plus this story's delta in the standing prototype
`docs/prototype/server/telegram-onboarding/`. `OnboardingMenu` adds the `cancel` entry after `add`; `OnboardingCopy`
holds the menu label and the idle reply; `OnboardingTelegramCommand.cancel` keeps calling
`PositionCaptureService.cancelCommand`, `PhotoUploadService.cancelCommand` and `OnboardingConversationService.cancel`
in that order, concatenating their messages, and asks `OnboardingConversationService.nothingToCancel` only when all
three produced no message. `nothingToCancel` reads the agent's KYC status — the service already owns the agent lookup
— and answers the idle reply for a verified agent or no message for an unverified one. No DTO, REST endpoint, Flyway
script, web app, sandbox, e-mail, `AGENTS.md`, `GLOSSARY.md`, `PRODUCT.md` or PRD change.

**Tech Stack:** Kotlin, Spring Boot, JUnit 5 + `kotlin.test`, `mockito-kotlin`, Maven with ktlint and JaCoCo; static
HTML prototype with no build.

**Spec:** the enriched body of story #945 (AC1–AC4, *Decisions*, *Dependencies, risks and assumptions*, *Out of
scope*) and the approved PRD-004 prototype:

- `onboarding.html`: `menu` (the five-entry menu), `cancel-idle`, `cancelled`;
- `photos.html`: `menu`, `cancelled`, `finished-annuler`;
- `position.html`: `menu`, `unsupported-menu` (pin-less channel: `/position` omitted), `cancelled`;
- `mandates.html`: `menu`;
- the design note's *Cancel from the menu* passages and assumption 21.

Copy the approved French strings verbatim. Paths below are relative to the repository root.

## Global Constraints

- **Scope (BIND-1, SOC-1, SOC-4, KISS-1, KISS-5, YAGNI-1, DRY-1).** `modules/ndopify-server` (the `onboarding`
  conversation, telegram and service packages and their tests) and this story's delta in
  `docs/prototype/server/telegram-onboarding/`. No `ndopify-dto`, REST endpoint, Flyway script, web app,
  `ndopify-sandbox`, `ndopify-mail`, `AGENTS.md`, `MEMORY.md`, `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md` or PRD
  `README.md` change. No new class, dependency, table, query, endpoint, action token or log line.
- **The bot menu (AC1).** The menu lists *Ajouter un bien* (`add`), *Annuler l'ajout d'un bien* (`cancel`), *Ajouter
  des photos* (`photos`), *Capturer la position d'un bien* (`position`, only when `capabilities.supportsLocationPin`)
  and *Mes mandats* (`mandates`) in that order, with the French descriptions; `/done` has no menu entry. The command
  names come from `OnboardingCommands.menuName(...)`, published without a leading slash (DRY-1).
  `TelegramConfiguration.MENU_COMMANDS` is built from `OnboardingMenu.commands(TELEGRAM_CAPABILITIES)`, so the
  published startup menu follows the same order.
- **Clearing on `/cancel` (AC2).** The existing order and replies stay unchanged: `PositionCaptureService.cancelCommand`
  first, then `PhotoUploadService.cancelCommand`, then `OnboardingConversationService.cancel`, their non-empty
  messages concatenated in that order. Each flow owns its pending state and reply; `/cancel` never touches a listing,
  image, stored file or mandate and never creates a customer, mandate or listing. The unlisted `/annuler` alias keeps
  routing to the same handler (and so gets the idle reply too; decision recorded at grooming).
- **The idle reply (AC3).** Only when all three flows produced no message: a linked KYC-verified agent gets
  `Aucune action en cours à annuler. Envoyez /add pour ajouter un bien.` with one *Ajouter un bien* button
  (`ChatButton(OnboardingCopy.AJOUTER_UN_BIEN, action = OnboardingActions.START)`); an unverified agent gets no
  message. A non-empty reply from any flow — including an expired selection/draft, a left-draft or mandate-ended
  refusal, or the saved-photo finish reply — suppresses the idle reply. The KYC check lives in
  `OnboardingConversationService.nothingToCancel` (it already owns `AgentService`), never in the Telegram adapter
  (SOC-2).
- **Access gates (AC4).** A group chat gets the existing private-chat refusal with its link, an unlinked chat gets the
  existing link guidance, and an unverified agent with nothing in progress gets no message. The clearing paths keep
  today's behaviour for a linked agent, verified or not: no KYC gate is added before clearing a pending selection or
  draft (decision recorded at grooming).
- **Copy (DRY-1, DOC-4).** One source for the menu label `ANNULER_AJOUT_UN_BIEN = "Annuler l'ajout d'un bien"` and
  the idle reply `nothingToCancel()` in `OnboardingCopy`; the copy names `/add` through `OnboardingCommands.ADD`;
  every UI string, button and menu description is French, code, KDoc and tests English; no bot message mentions
  `/ajouter` or `/annuler`.
- **Repository rules (DOC-2, DOC-3).** [Root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md)
  and [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md).
  Update every KDoc that names the menu entries or the `/cancel` behaviour: `OnboardingMenu`,
  `OnboardingTelegramCommand` (class KDoc), `OnboardingConversationService.cancel` and `TelegramConfiguration`.
- **Tenancy, privacy, security and operations (TEN-2, PRIV-2, PRIV-13, SEC-4, OPS-14).** Every `/cancel` read and write
  runs in the link's tenant context (`inTenant` sets and removes it; the idle check is inside it); no new personal
  field, storage read or query; no new log line and no chat id, message text or identity logged — the existing
  `action=CANCEL outcome=UNAVAILABLE` path covers the failure of the new call too.
- **Tests (TDD-1, TDD-2, TDD-3, TDD-8).** Every acceptance criterion is pinned by a test named `AC<n> - …` in this
  story's numbering at its level: unit tests for the menu, the copy and the services; command tests for the ordering
  and idle dispatch; webhook endpoint tests for the real flows and gates. Update every existing assertion this story
  changes (listed in Tasks 2 and 3) and keep the earlier stories' aliases, ordering and per-flow cancellation tests
  green.
- **Prototype port (DS-1, DS-2, DS-5, UX-4).** Port only this story's delta into the standing prototype, never a
  whole PRD file over a standing one: keep the standing-only #848, #869 and #871 passages and states, copy the
  approved `cancel-idle` state and the five menu-sheet entries verbatim, and number this story's assumption **22**
  there (the PRD note numbers it 21). The CSS/JS assets do not change.

## Review Focus

1. **Menu order and the pin-less channel.** On a pin-capable channel the menu is `add`, `cancel`, `photos`,
   `position`, `mandates`; on a pin-less channel it is `add`, `cancel`, `photos`, `mandates`. `cancel` sits directly
   after `add` on every channel, its description is *Annuler l'ajout d'un bien*, no entry is `/done`, and no command
   carries a leading slash. Pinned by `OnboardingMenuTest`, the menu assertions of the entry, photo-upload,
   position-capture and webhook-registration endpoint tests, and the standing prototype greps (Task 1, Task 2).
2. **Idle only when all three flows are empty.** A `/cancel` with any non-empty reply from position, photo or draft
   must not call `nothingToCancel` and must return exactly today's concatenation. An unverified agent with nothing
   pending gets an empty `ChatReply` (no message); a verified one gets the idle copy with the `start` button. Pinned
   by the command tests (`AC2`, `AC3`, `AC4`), the service tests and the entry endpoint test (Task 3).
3. **Existing `/cancel` semantics untouched.** The order position → photos → draft, each flow's reply and side
   effects, the saved-photo finish reply (`finished-annuler`), the expired replies, `/annuler` and the
   `<command>@<bot>`/case forms, and the group/unlinked refusals stay as merged. No listing field, image or stored
   file changes on a cancel. Pinned by #752/#753/#841/#852/#854's existing tests plus this story's `AC2` test.
4. **KYC gate placement and unverified behaviour.** The adapter never reads KYC; `nothingToCancel` does. An unverified
   agent's pending selection or draft is still cleared with the flow's reply (as today); only the idle reply is
   withheld. Pinned by `OnboardingConversationServiceTest` (`AC3`, `AC4`) and `TelegramOnboardingEntryEndpointTest`
   (unverified `/cancel` and `/annuler` stay empty).
5. **Copy drift.** Exact strings: `Annuler l'ajout d'un bien`;
   `Aucune action en cours à annuler. Envoyez /add pour ajouter un bien.`; button *Ajouter un bien*. No bot message
   names `/ajouter` or `/annuler`; `OnboardingCopyTest`'s `allCopy()` sweep covers the new reply and the label.
6. **Prototype mirror drift.** Counts end at onboarding 116 (`+cancel-idle`), photos 31, position 20, mandates 10;
   the five menu sheets (onboarding 1, photos 1, position 2 including `unsupported-menu`, mandates 1) gain the
   `/cancel` entry; `index.html` gains the `cancel-idle` link and the updated hub notes; the standing `README.md`
   merges the PRD's cancel-menu passages (counts, flows, risk rows, state table, copy, UX-4/UX-5 notes,
   accessibility, assumption **22**) without losing #848, #869 or #871; `assets/` is untouched.
7. **Tests updated, not deleted.** The old no-message expectations for a linked verified agent with nothing pending
   become the idle reply; the unverified and gate expectations stay. Every test file named in Task 2 and Task 3 is
   updated; no existing cancellation test is weakened.

## Design of the interface change (DEEP-5, DEEP-7)

- **`OnboardingCopy.ANNULER_AJOUT_UN_BIEN`** — the menu description *Annuler l'ajout d'un bien*, one constant read by
  `OnboardingMenu` and pinned by `OnboardingCopyTest` (DRY-1).
- **`OnboardingCopy.nothingToCancel(): ChatReply`** — one pure builder for the idle reply: the approved sentence
  using `OnboardingCommands.ADD` and one *Ajouter un bien* button with `OnboardingActions.START`. Rejected
  alternative: assembling the message in `OnboardingTelegramCommand` — the copy belongs with the other replies
  (SOC-1).
- **`OnboardingMenu.commands(capabilities)`** — adds `ChatMenuCommand(OnboardingCommands.menuName(CANCEL),
  OnboardingCopy.ANNULER_AJOUT_UN_BIEN)` right after `add`; the existing `photos`, conditional `position` and
  `mandates` entries follow unchanged.
- **`OnboardingConversationService.nothingToCancel(agentId: Long): ChatReply`** — loads the agent through
  `AgentService.findWithNeighborhoodsById`; `KycStatus.VERIFIED` returns `OnboardingCopy.nothingToCancel()`, any
  other status `ChatReply(emptyList())`; it reads and writes no draft and no selection. It sits beside
  `cancel(agentId)` and mirrors `doneCommand(agentId)`'s idle-reply role. Rejected alternative: building the idle
  reply in `OnboardingTelegramCommand`, which does not see KYC status and would need a new `AgentService` dependency
  (SOC-2). Rejected alternative: returning the idle reply from `cancel(agentId)` itself — it cannot tell whether the
  position or photo flow already replied, so it would emit the idle reply beside a real cancellation message.
- **`OnboardingTelegramCommand.cancel(message)`** — unchanged group/unlinked gates and tenant context; inside
  `inTenant`: position cancel, photo cancel, draft cancel; concatenate their messages; when the list is empty call
  `conversation.nothingToCancel(link.agentId)`, otherwise return `ChatReply(messages)`. A throwing call still maps to
  `conversation.unavailable()` and logs `action=CANCEL outcome=UNAVAILABLE`, clearing `TenantContext` in `finally`.

## File Structure

`<main>` is `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify`; `<test>` is
`modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify`.

| Path | Change |
| --- | --- |
| `docs/prototype/server/telegram-onboarding/onboarding.html` | `/cancel` menu entry, `cancel-idle` state, state-index link; 116 states (Task 1) |
| `docs/prototype/server/telegram-onboarding/photos.html` | `/cancel` menu entry; 31 states kept (Task 1) |
| `docs/prototype/server/telegram-onboarding/position.html` | `/cancel` menu entry in both menu sheets (`menu` and `unsupported-menu`); 20 states kept (Task 1) |
| `docs/prototype/server/telegram-onboarding/mandates.html` | `/cancel` menu entry; 10 states kept (Task 1) |
| `docs/prototype/server/telegram-onboarding/index.html` | hub notes and the `cancel-idle` state link (Task 1) |
| `docs/prototype/server/telegram-onboarding/README.md` | cancel-menu delta merged, counts, flows, risk rows, state table, copy, UX-4/UX-5, accessibility, assumption 22 (Task 1) |
| `<main>/onboarding/server/conversation/OnboardingCopy.kt` | `ANNULER_AJOUT_UN_BIEN`, `nothingToCancel()`; KDoc (Tasks 2, 3) |
| `<main>/onboarding/server/conversation/OnboardingMenu.kt` | `cancel` entry after `add`; KDoc (Task 2) |
| `<main>/config/platform/TelegramConfiguration.kt` | `MENU_COMMANDS` KDoc (Task 2) |
| `<main>/onboarding/server/service/OnboardingConversationService.kt` | `nothingToCancel`; `cancel` KDoc (Task 3) |
| `<main>/onboarding/server/telegram/OnboardingTelegramCommand.kt` | idle dispatch in `cancel`; class KDoc (Task 3) |
| `<test>/onboarding/server/conversation/OnboardingMenuTest.kt` | AC1 menu order and no `/done` (Task 2) |
| `<test>/onboarding/server/conversation/OnboardingCopyTest.kt` | AC1 label, AC3 idle copy, `allCopy()` additions (Tasks 2, 3) |
| `<test>/platform/telegram/TelegramWebhookRegistrationTest.kt` | menu order (Task 2) |
| `<test>/onboarding/server/endpoint/TelegramOnboardingEntryEndpointTest.kt` | menu order (Task 2); AC3 idle endpoint test (Task 3) |
| `<test>/onboarding/server/endpoint/TelegramPhotoUploadIsolationEndpointTest.kt` | menu order (Task 2); idle `/annuler` (Task 3) |
| `<test>/onboarding/server/endpoint/TelegramPositionCaptureIsolationEndpointTest.kt` | menu order (Task 2); idle `/annuler` (Task 3) |
| `<test>/onboarding/server/service/OnboardingConversationServiceTest.kt` | AC3 and AC4 `nothingToCancel` tests (Task 3) |
| `<test>/onboarding/server/telegram/OnboardingTelegramCommandTest.kt` | AC2, AC3, AC4 tests; updated no-message expectations (Task 3) |
| `<test>/onboarding/server/endpoint/TelegramOnboardingDraftLifecycleEndpointTest.kt` | idle `/annuler` expectation (Task 3) |

## Tasks

### Task 1: Port the story's delta into the standing prototype

**Component:** `docs/prototype/server/telegram-onboarding/` (no build). The source is the PRD-004 prototype on the
`bir` branch, `.bir/prd/004-telegram-property-onboarding/prototype/` (also in the grooming worktree on `bir` after
publication; read it with `git show origin/bir:.bir/prd/004-telegram-property-onboarding/prototype/<file>`).

- [ ] Apply the story's delta to the standing
  [`onboarding.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/telegram-onboarding/onboarding.html):
  - the single `.menu-sheet` list gains, right after the *Ajouter un bien* (`/add`) item and before *Ajouter des
    photos*:

    ```html
    <li><a class="menu-item" href="?state=cancel-idle"><span class="menu-item__name">Annuler l'ajout d'un bien</span><span class="menu-item__cmd">/cancel</span></a></li>
    ```

  - add the `cancel-idle` `<section>` verbatim from the PRD prototype (caption *Annuler — aucune action en cours*,
    `data-screen-state="cancel-idle"`, `data-title`, `hidden`, the `msg--me` `/cancel` bubble and the
    `msg--bot msg--has-keys` bubble `Aucune action en cours à annuler. Envoyez /add pour ajouter un bien.` with one
    `btn--secondary` *Ajouter un bien* link to `?state=entry`) after the `cancelled` section;
  - add its state-index link `<li><a href="?state=cancel-idle">Annuler — aucune action en cours</a></li>` after
    `cancelled`.
- [ ] Apply the delta to the standing
  [`photos.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/telegram-onboarding/photos.html):
  its single `.menu-sheet` gains the same `/cancel` item right after `/add`, linking to
  `onboarding.html?state=cancel-idle`. No state is added (31 states).
- [ ] Apply the delta to the standing
  [`position.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/telegram-onboarding/position.html):
  **both** `.menu-sheet` lists gain the same `/cancel` item right after `/add`, linking to
  `onboarding.html?state=cancel-idle` — the `menu` state's five-entry sheet and the pin-less `unsupported-menu`
  state's four-entry sheet (`/add`, `/cancel`, `/photos`, `/mandates`, no `/position`). No state is added (20 states).
- [ ] Apply the delta to the standing
  [`mandates.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/telegram-onboarding/mandates.html):
  its single `.menu-sheet` gains the same `/cancel` item right after `/add`, linking to
  `onboarding.html?state=cancel-idle`. No state is added (10 states).
- [ ] Apply the delta to the standing
  [`index.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/telegram-onboarding/index.html):
  copy verbatim from the PRD prototype's `index.html` the updated *Ajouter un bien — accès et entrée* hub note (the
  five-entry menu order, `/done` typed only) and the updated *récapitulatif, confirmation et sortie* hub note (the
  `/cancel` menu entry and idle reply), and add the `cancel-idle` state link
  `<li><a href="onboarding.html?state=cancel-idle">Annuler — aucune action en cours (réponse inactive)</a> <code>cancel-idle</code></li>`
  after the `cancelled` link. Keep every existing hub card, note and link.
- [ ] Merge the cancel-menu delta into the standing
  [`README.md`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/server/telegram-onboarding/README.md)
  from the PRD prototype's `README.md`:
  - the `onboarding.html` description: "cancel from the menu or typed (with the idle reply when nothing is in
    progress)" and **116 pre-rendered states**;
  - the "Since story #854 …" paragraph: the menu lists *Ajouter un bien* (`/add`), *Annuler l'ajout d'un bien*
    (`/cancel`), *Ajouter des photos* (`/photos`), *Capturer la position d'un bien* (`/position`, where the channel
    supports pins) and *Mes mandats* (`/mandates`) in that order; `/done` stays typed only (PRD decisions 22–23,
    assumption 22); aliases sentence kept;
  - the state-switch/hub paragraph: every menu's *Annuler l'ajout d'un bien* links to
    `onboarding.html?state=cancel-idle`; `cancelled` and `finished-annuler` show the same `/cancel` bubble when an
    action is pending;
  - UX-1 *Flows*: replace "`/cancel` and `/done` are typed only." with the five-entry menu and `/done` typed only, and
    add the bullet **Cancel from the menu (PRD decisions 22–24)** (the menu order, the clearing order and four replies,
    the idle reply, and the unchanged gates);
  - the risk table: update the *The agent does not know which action adds photos…* row and the *Command names mix
    French and English… (story #854)* row to the five-entry menu with `/cancel` after `/add`; keep every other row;
  - the state table: the **Cancel, expiry, `/done` without photos** row gains `cancel-idle` (`/cancel`, menu entry
    or typed, with the idle copy and *Ajouter un bien*); the **Position — entry and selection** row reads "five
    commands; the pin-less `unsupported-menu` lists four without `/position`", its **capture and outcomes** row says
    `cancelled` (`/cancel`, menu entry or typed); the **Photo upload entry** row lists the five commands; the **Open
    mandates** row says the menu sheet has the five commands with `/cancel` second and `/mandates` last; keep
    #848/#869/#871's states, emojis and notes;
  - the section for the cancel-menu delta from PRD decisions 22–24: *Empty, loading and denied*, *Design system
    reuse*, *Copy* (exact idle sentence and button; existing replies unchanged), and the accessibility/UX-4/UX-5
    passages naming the changed menu states and `cancel-idle` (`onboarding.html?state=menu`,
    `onboarding.html?state=cancel-idle`, `photos.html?state=menu`, `position.html?state=menu`,
    `position.html?state=unsupported-menu`, `mandates.html?state=menu`); add the **Cancel from the menu** persona
    bullet; keep the standing-only #848 detector section and its counts;
  - assumptions: keep 1–21; add **22. Cancel-menu delta (PRD decisions 22–24).** with the PRD note's assumption 21
    text (items (a)–(e)) adapted to the standing note.
- [ ] Do not copy a whole PRD file over a standing file; do not touch `assets/` (CSS/JS) or any state outside the
  changes above; do not add `README.html` to the standing folder.
- [ ] Check:
  `for f in onboarding photos position mandates; do grep -c 'data-screen-state=' docs/prototype/server/telegram-onboarding/$f.html; done`
  prints `116`, `31`, `20`, `10`;
  `for f in onboarding photos position mandates; do grep -c "Annuler l'ajout d'un bien" docs/prototype/server/telegram-onboarding/$f.html; done`
  prints `1`, `1`, `2`, `1`;
  `grep -c 'data-screen-state="cancel-idle"' docs/prototype/server/telegram-onboarding/onboarding.html` prints `1`;
  `grep -c 'menu-item__cmd">/cancel' docs/prototype/server/telegram-onboarding/onboarding.html` — in one line — and
  the same per file prints `1`, `1`, `2`, `1`;
  `grep -c 'cancel-idle' docs/prototype/server/telegram-onboarding/index.html` prints at least `2`;
  `grep -n '/cancel' docs/prototype/server/telegram-onboarding/index.html` shows the menu order with `/cancel` second;
  `git diff --name-only` for this task names only the six prototype files.
- [ ] Commit: `docs(prototype): port the cancel menu entry and idle reply`.

### Task 2: Offer *Annuler l'ajout d'un bien* right after *Ajouter un bien* in the bot menu

**Component:** `server`. **Produces:** the `cancel` menu entry on every channel.

- [ ] In
  [`OnboardingCopy.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt),
  beside `AJOUTER_UN_BIEN` and `AJOUTER_DES_PHOTOS`:

  ```kotlin
      const val ANNULER_AJOUT_UN_BIEN = "Annuler l'ajout d'un bien"
  ```

- [ ] In
  [`OnboardingMenu.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingMenu.kt),
  add the `cancel` entry right after `add`, keep the rest unchanged, and update the KDoc to name `/cancel` (*Annuler
  l'ajout d'un bien*) and `/done` typed only:

  ```kotlin
  object OnboardingMenu {
      fun commands(capabilities: ChatCapabilities): List<ChatMenuCommand> = buildList {
          add(ChatMenuCommand(OnboardingCommands.menuName(OnboardingCommands.ADD), OnboardingCopy.AJOUTER_UN_BIEN))
          add(
              ChatMenuCommand(
                  OnboardingCommands.menuName(OnboardingCommands.CANCEL),
                  OnboardingCopy.ANNULER_AJOUT_UN_BIEN,
              ),
          )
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
  [`TelegramConfiguration.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/platform/TelegramConfiguration.kt),
  update the `MENU_COMMANDS` KDoc to "`/add`, `/cancel`, `/photos`, `/mandates` and, on this pin-capable channel,
  `/position`". No code change: `MENU_COMMANDS` already maps `OnboardingMenu.commands(TELEGRAM_CAPABILITIES)`.
- [ ] **Tests, first failing then passing:**
  - `OnboardingMenuTest`: expect `ChatMenuCommand("add", "Ajouter un bien")`,
    `ChatMenuCommand("cancel", "Annuler l'ajout d'un bien")`, `ChatMenuCommand("photos", "Ajouter des photos")`,
    `ChatMenuCommand("position", "Capturer la position d'un bien")` (pin-capable) and
    `ChatMenuCommand("mandates", "Mes mandats")` in that order; the pin-less list omits only `position`; assert no
    `done` entry:

    ```kotlin
    @Test
    fun `AC1 - the menu lists cancel right after add on every channel, while a pin-less channel omits only position`() {
        assertEquals(
            listOf(
                ChatMenuCommand("add", "Ajouter un bien"),
                ChatMenuCommand("cancel", "Annuler l'ajout d'un bien"),
                ChatMenuCommand("photos", "Ajouter des photos"),
                ChatMenuCommand("position", "Capturer la position d'un bien"),
                ChatMenuCommand("mandates", "Mes mandats"),
            ),
            OnboardingMenu.commands(ChatCapabilities(supportsLocationPin = true)),
        )
        assertEquals(
            listOf(
                ChatMenuCommand("add", "Ajouter un bien"),
                ChatMenuCommand("cancel", "Annuler l'ajout d'un bien"),
                ChatMenuCommand("photos", "Ajouter des photos"),
                ChatMenuCommand("mandates", "Mes mandats"),
            ),
            OnboardingMenu.commands(ChatCapabilities(supportsLocationPin = false)),
        )
        assertTrue(
            OnboardingMenu.commands(ChatCapabilities(supportsLocationPin = true)).none { it.command == "done" },
        )
    }
    ```

  - `OnboardingCopyTest`: add `AC1 - the cancel menu label matches the approved prototype` asserting
    `OnboardingCopy.ANNULER_AJOUT_UN_BIEN == "Annuler l'ajout d'un bien"`, and add the constant to `allCopy()`'s
    labels list.
  - `TelegramWebhookRegistrationTest`: update the expected `setMyCommands` list and rename the test to `AC1 - bot
    menu registers add cancel photos position and mandates in order`.
  - `TelegramOnboardingEntryEndpointTest`: update `TelegramConfiguration.MENU_COMMANDS` to the five entries, its size
    to `5`, keep the no-leading-slash check and assert no `done` entry; rename the test accordingly.
  - `TelegramPhotoUploadIsolationEndpointTest` and `TelegramPositionCaptureIsolationEndpointTest`: update each menu
    assertion (`TelegramConfiguration.MENU_COMMANDS`, both capability lists) and the photo test's size to `5`; rename
    each menu test with its `AC1` label.
- [ ] Run, expect red before the code and green after:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingMenuTest,OnboardingCopyTest,TelegramWebhookRegistrationTest,TelegramOnboardingEntryEndpointTest,TelegramPhotoUploadIsolationEndpointTest,TelegramPositionCaptureIsolationEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
- [ ] Commit: `feat(server): offer cancel right after add in the bot menu`.

### Task 3: Reply to `/cancel` with the idle message when nothing is in progress

**Component:** `server`. **Consumes:** `OnboardingCopy.ANNULER_AJOUT_UN_BIEN`.

- [ ] In
  [`OnboardingCopy.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt),
  add the `/cancel` section beside `/done`:

  ```kotlin
      // --- /cancel ---

      /** The `/cancel` reply when nothing is in progress, with *Ajouter un bien* starting onboarding. */
      fun nothingToCancel(): ChatReply = ChatReply.one(
          ChatMessage(
              "Aucune action en cours à annuler. Envoyez " + OnboardingCommands.ADD + " pour ajouter un bien.",
              listOf(ChatButton(AJOUTER_UN_BIEN, action = OnboardingActions.START)),
          ),
      )
  ```

  and mention `/cancel`'s idle reply in the class KDoc.
- [ ] In
  [`OnboardingConversationService.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/OnboardingConversationService.kt),
  add `nothingToCancel` beside `cancel` and update `cancel`'s KDoc to say the `/cancel` command answers
  [nothingToCancel] when no flow had anything to cancel:

  ```kotlin
      /**
       * Answers `/cancel` once the position-capture, photo-upload and onboarding-draft flows have nothing to cancel for
       * the agent: a verified agent gets the idle reply offering *Ajouter un bien*; an unverified agent gets no message,
       * as `/done`'s idle reply does. Reads only the agent's KYC status; never deletes or saves anything.
       */
      fun nothingToCancel(agentId: Long): ChatReply {
          val agent = agentService.findWithNeighborhoodsById(agentId)
          if (agent.party.kycStatus != KycStatus.VERIFIED) return ChatReply(emptyList())
          return OnboardingCopy.nothingToCancel()
      }
  ```

- [ ] In
  [`OnboardingTelegramCommand.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCommand.kt),
  make `cancel` answer the idle reply only when all three flows produced no message, and update the class KDoc's
  `/cancel` sentence to say `[OnboardingConversationService.nothingToCancel]` answers the idle reply for a verified
  agent when all three are empty:

  ```kotlin
                      inTenant(link) {
                          val positionReply = positionService.cancelCommand(link.agentId)
                          val photoReply = photoUploadService.cancelCommand(link.agentId)
                          val draftReply = conversation.cancel(link.agentId)
                          val messages = positionReply?.messages.orEmpty() +
                              photoReply?.messages.orEmpty() + draftReply.messages
                          if (messages.isEmpty()) conversation.nothingToCancel(link.agentId) else ChatReply(messages)
                      },
  ```

- [ ] **Tests, first failing then passing:**
  - `OnboardingCopyTest`: add `AC3 - cancel with nothing in progress replies the idle copy with Ajouter un bien`
    asserting the exact text
    `Aucune action en cours à annuler. Envoyez /add pour ajouter un bien.`, one
    `ChatButton("Ajouter un bien", action = OnboardingActions.START)` button and no emphasis; add
    `OnboardingCopy.nothingToCancel().messages` to `allCopy()`'s messages list so the existing copy sweeps cover it.
  - `OnboardingConversationServiceTest`: add
    `AC3 - nothingToCancel for a verified agent returns the idle reply with Ajouter un bien` (equals
    `OnboardingCopy.nothingToCancel()`, never saves or deletes a draft) and
    `AC4 - nothingToCancel for an unverified agent sends no message` (equals `ChatReply(emptyList())`, never saves or
    deletes a draft).
  - `OnboardingTelegramCommandTest`:
    - add `AC2 - cancel clears the position selection, then the photo selection, then the draft and sends their
      replies in order`: stub all three with non-empty replies, assert the mapped concatenation in order
      `positionService.cancelCommand` → `photoUploadService.cancelCommand` → `conversation.cancel`, and
      `verify(conversation, never()).nothingToCancel(AGENT_ID)`;
    - add `AC3 - cancel with nothing in progress returns the idle reply with Ajouter un bien`: stub the three calls
      empty/null and `nothingToCancel(AGENT_ID)` to `OnboardingCopy.nothingToCancel()`, assert the mapped idle reply
      and its button callback data `onb:start`, `TenantContext` cleared;
    - add `AC4 - cancel for an unverified agent with nothing in progress sends no message`: stub the three empty and
      `nothingToCancel(AGENT_ID)` to `ChatReply(emptyList())`, assert `TelegramReply(emptyList())`;
    - add `verify(conversation, never()).nothingToCancel(AGENT_ID)` to
      `AC3 - cancel clears the position selection, then the photo selection, then the onboarding draft`;
    - update the no-message expectations for a linked verified agent: in
      `AC3 - annuler in a linked private chat cancels the draft in its tenant context and clears the context` and
      `AC8 - annuler clears the position selection, then the photo selection, then the onboarding draft, and sends no
      message when all are empty` (rename the trailing clause), stub `nothingToCancel(AGENT_ID)` to
      `OnboardingCopy.nothingToCancel()` and expect the mapped idle reply; replace
      `AC3 - annuler with no draft sends no message` with the new `AC3` test above. Keep the group/unlinked tests
      unchanged (`AC4 - add cancel and done in a group or unlinked chat answer as annuler does`).
  - Endpoint tests:
    - `TelegramOnboardingEntryEndpointTest`: add
      `AC3 - cancel with nothing in progress replies the idle copy with Ajouter un bien and changes nothing`:
      `sendText(CHAT_ID, "/cancel")` returns one message with the exact idle text and
      `TelegramButton("Ajouter un bien", callbackData = "onb:start")`, no draft and no conversation creation; the
      unlisted `/annuler` returns the same. Keep the existing unverified `/cancel` and `/annuler` empty assertions and
      the unlinked/group loop.
    - `TelegramOnboardingDraftLifecycleEndpointTest`: in
      `AC3 - annuler in a group, unlinked chat or with no draft changes nothing`, the no-draft `/annuler` now returns
      the idle reply (exact text and *Ajouter un bien* button `onb:start`), still changing nothing.
    - `TelegramPhotoUploadIsolationEndpointTest` and `TelegramPositionCaptureIsolationEndpointTest`: the trailing
      `/annuler` with no pending selection now returns the idle reply (one message, exact text, *Ajouter un bien*
      button) while the other tenant's selection stays untouched; update the comment that says it sends no message.
- [ ] Run, expect red before the code and green after:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingCopyTest,OnboardingConversationServiceTest,OnboardingTelegramCommandTest,TelegramOnboardingEntryEndpointTest,TelegramOnboardingDraftLifecycleEndpointTest,TelegramPhotoUploadIsolationEndpointTest,TelegramPositionCaptureIsolationEndpointTest,TelegramPhotoUploadEndpointTest,TelegramPositionCaptureEndpointTest,TelegramOnboardingIsolationEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
- [ ] Run the whole module verify before the push:
  `python3 ~/.bir/kit/scripts/verify.py full server` (ktlint, tests, JaCoCo).
- [ ] Commit: `feat(server): reply to cancel when nothing is in progress`.

## QA

```yaml
- ac: AC1
  type: manual
  title: "The bot menu lists Annuler l'ajout d'un bien (/cancel) right after Ajouter un bien (/add)"
  as: "busy-agent"
  start: "server: Telegram bot private chat — open the bot menu"
  steps:
    - "Open the private chat with the Ndopify bot linked to a verified test agent and open the bot menu."
    - "Read the command list and its descriptions."
  expect:
    - "*Annuler l'ajout d'un bien* is listed with `/cancel`, directly after *Ajouter un bien* (`/add`) and before *Ajouter des photos* (`/photos`), *Capturer la position d'un bien* (`/position`, where the channel supports pins) and *Mes mandats* (`/mandates`)."
    - "No menu entry shows `/done`; every description is in French."
    - "On a channel without location pins, only `/position` is omitted; `/cancel` is still second."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with the `menu` states of onboarding.html, photos.html, position.html (also `unsupported-menu`) and mandates.html; the bot menu is registered for the whole bot at startup."
- ac: AC2
  type: manual
  title: "/cancel or its menu entry clears a pending /position selection, then a /photos selection, then an /add draft, with each flow's existing reply in that order"
  as: "busy-agent"
  start: "server: Telegram bot private chat — with a draft listing, start the three pending actions and send /cancel"
  steps:
    - "Send `/position`, choose a draft listing (do not send a pin)."
    - "Send `/photos`, choose a draft listing (do not send a photo)."
    - "Send `/add` to start an onboarding draft and answer nothing."
    - "Tap *Annuler l'ajout d'un bien* in the bot menu (or send `/cancel`)."
  expect:
    - "Three bot messages arrive in this order: the position selection cancelled (*Sélection annulée. Aucune position n'a été modifiée. Envoyez /position pour recommencer.* with *Capturer la position d'un bien*), the photo selection cancelled (*Sélection annulée. Aucune photo n'a été modifiée. Envoyez /photos pour recommencer.* with *Ajouter des photos*), then the draft cancelled naming its summary (*Brouillon supprimé : … Aucun mandat n'a été créé. Envoyez /add ou Ajouter un bien pour recommencer.* with *Ajouter un bien*)."
    - "No listing position, listing photo or mandate changed; nothing remains pending."
    - "With a photo already saved in the `/photos` selection, its message is the finish reply (*Photo ajoutée à [bien].* / *N photos ajoutées à [bien].* with *Ouvrir Partner Central*) instead of the cancelled reply."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with `cancelled` on onboarding.html, position.html and photos.html, and `finished-annuler` on photos.html."
- ac: AC3
  type: manual
  title: "/cancel with nothing in progress replies Aucune action en cours à annuler with an Ajouter un bien button"
  as: "busy-agent"
  start: "server: Telegram bot private chat — send /cancel with no draft and no pending selection"
  steps:
    - "With a linked verified agent and nothing pending, send `/cancel`."
    - "Tap the *Ajouter un bien* button of the reply."
    - "Open the bot menu and tap *Annuler l'ajout d'un bien* with nothing pending."
  expect:
    - "The reply reads *Aucune action en cours à annuler. Envoyez /add pour ajouter un bien.* with an *Ajouter un bien* button."
    - "Tapping that button starts the onboarding entry (intro then the transaction question)."
    - "The menu entry sends the same `/cancel` and gets the same idle reply; no draft, selection, listing or mandate is created or changed."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/onboarding.html"
  note: "Compare with the `cancel-idle` state. An unverified linked agent gets no message, as before."
- ac: AC4
  type: covered
  title: "Group, unlinked and unverified chats keep their /cancel answers and pending actions still clear"
  note: "OnboardingTelegramCommandTest and TelegramOnboardingEntryEndpointTest pin the group refusal, the unlinked link guidance and the unverified agent's empty reply; the position, photo and draft endpoint tests and the service tests pin that a pending selection or draft is still cleared with its flow's reply for a linked agent, verified or not. TEST adds no different path."
```
