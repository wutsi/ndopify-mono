# Server list the agent's open mandates in the chat (#853) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #853 · **Epic:** #748 (PRD-004)

**Base:** e36bae54e165ebf83eb395e0badd05a485cf22d2

**Builds on:** none

**Goal:** In Telegram, `/mandates` (*Mes mandats*) lists the linked, verified agent's open Search and Listing
mandates in the linked tenant, newest first, five per page, each with the shared short label prefixed with `📋` and a
URL button opening `{partnerCentralUrl}/mandates/{id}`. *Précédent* and *Suivant* update the same message in place; an
agent with no open mandate gets the empty copy and *Ajouter un bien*; a tenant without `partnerCentralUrl` gets the
dedicated refusal; unlinked, unverified and group chats get the `/photos` guidance; sending `/mandates` keeps an
onboarding draft or a photo/position selection in progress.

**Architecture:** `modules/ndopify-server` only. A new pure `MandateListRules` (open statuses, five-per-page clamp),
a new `MandateListLabels` reusing #851's `DraftListingChoiceLabel` (prefixing its shared label with `📋 `) and
`TenantFormatter.compactNumber`, and a new `MandateListService` reading the agent's open mandates through a new
`MandateRepository.findOpenByAgentId` query and building the channel-neutral `ChatReply` (normal on `/mandates`,
`inPlace` on page taps). `OnboardingTelegramCommand` handles `/mandates`, `OnboardingTelegramCallbackHandler` routes
`mandates:<page>` taps to the service, and `OnboardingMenu`, `OnboardingActions` and `OnboardingCopy` gain the menu
entry, page action tokens and the approved French copy. The story #853 prototype delta is ported into the standing
prototype mirror. No DTO, REST endpoint, web app, Flyway migration, `TelegramClient` or `TelegramOnboardingMapping`
change.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, JPA/Hibernate multi-tenancy, JUnit 5 + `kotlin.test`, `mockito-kotlin`,
Maven with ktlint and JaCoCo.

**Spec:** [story #853](https://github.com/wutsi/ndopify-mono/issues/853). Its enriched body is the design artifact:
context, accepted decisions (both Search and Listing, newest first, `/mandates`, `📋` prefix, refusal without
`partnerCentralUrl`), acceptance criteria AC1–AC10, risks, assumptions and out of scope. `UI: yes` comes from
[PRD-004](../README.md) (status `ready`). The approved prototype delta is
[`prototype/mandates.html`](../prototype/mandates.html), [`prototype/index.html`](../prototype/index.html),
[`prototype/onboarding.html`](../prototype/onboarding.html), [`prototype/photos.html`](../prototype/photos.html),
[`prototype/position.html`](../prototype/position.html) and the design note
[`prototype/README.md`](../prototype/README.md) (assumption 17; approved 2026-12-22), plus the PRD §9 row
`Prototype delta, #853`. The PRD prototype folder is shared: it now also carries #854's later English-command delta
(`/add`, `/cancel`, `/done`, the `done-*` states), so read the #853 delta as published with this plan at commit
`d78205383` on the `bir` branch (`git show d78205383:.bir/prd/004-telegram-property-onboarding/prototype/<file>`), not
at the current tip, and port only #853's delta. Copy the approved French strings verbatim.

Both blockers merged on the base: [#851 (short chooser labels)](851-server-shorten-the-draft-listing-choices-in-the-chat.md)
in #859 and [#852 (Terminer)](852-server-end-a-photos-upload-with-terminer-instead-of-annuler.md) in #864. #851 merged
off its plan without the user-approved `📋 ` prefix on the shared chooser label (its sole-draft tests were named `AC5`,
the story criterion, instead of the plan's inherited `AC3`); `/photos` and `/position` carry its shared `n° …` label
without emoji, and #851 is now Done, so a `revise 851` is no longer possible. #853 prefixes its mandate buttons'
labels with `📋 ` in `MandateListLabels`; updating the shared label for the other choosers needs a new story and is out
of scope.

## Global Constraints

- **Scope (BIND-1, SOC-1, KISS-1, YAGNI-1):** `modules/ndopify-server` (the `onboarding` conversation, telegram and
  service packages, `MandateRepository`, and their tests) and this story's delta in the standing-prototype mirror
  `docs/prototype/server/telegram-onboarding/`. No `ndopify-dto`, REST endpoint, web app, Partner Central,
  `ndopify-demo`, Flyway script, `AGENTS.md`, `MEMORY.md`, `GLOSSARY.md`, PRD or `pom.xml` change. No change to the
  onboarding conversation, `/photos` and `/position` flows, their selections or expiry, or any other message.
- **Repository rules:** [root `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and
  [`ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md).
  French UI copy and English code/KDoc/tests (DOC-4); `kotlin.test` and `mockito-kotlin` (TDD-3); tests mirror the
  main package; every KDoc says what the class/method is for and the non-obvious rules (DOC-2, DOC-3).
- **One short label, one resolver (DRY-1, DEEP-5, KISS-5):** the four-detail short label lives once, in #851's
  merged `DraftListingChoiceLabel.of(mandateId, price, ownerFirstName, neighbourhood)`, which returns
  `n° <mandateId> · <compact price> · <first name> · <neighbourhood>` with no emoji. `MandateListLabels` calls it and
  prefixes the returned shared label with `📋 ` for the mandate buttons only; #853 never re-implements the four-detail
  format or changes #851's `DraftListingChoiceLabel`. `/photos` and `/position` keep the shared label without `📋`; a
  new story updates the shared label for those choosers, since #851 is Done. The compact amount is
  `TenantFormatter.compactNumber(price)`, with no currency and no `/ mois`; an unset price (`< 0`) or blank currency
  omits it.
- **Open mandates, order and tenancy (TEN-1, TEN-2, TEN-6, DRY-1):** open means the four statuses of
  `MandateListRules.ACTIVE` (`ASSIGNED`, `PENDING_APPROVAL`, `APPROVED`, `UNDER_OFFER`), matching Partner Central's
  `MandateRules.ACTIVE`. Both SEARCH and LISTING mandates, rent and sale, are listed, newest first (`createdAt`
  descending, then `id` descending). `MandateRepository.findOpenByAgentId` reads only the calling agent's rows for
  the current tenant through Hibernate's `@TenantId` (no manual tenant predicate), with the neighbourhoods loaded.
- **Paging and state (KISS-1, DEEP-1, YAGNI-1):** page size 5, pages numbered from 1; each `/mandates` or page
  tap re-reads the agent's current open mandates, so a page that no longer exists clamps to the current last page
  and an empty result returns the empty reply. No selection or state table is added. A page tap returns a single
  `ChatReply.inPlace` message edited into the tapped message; `/mandates` sends a new message.
- **Telegram adapter (KISS-5, TEN-3):** reuse the existing `onb:` callback prefix and `ChatReply.inPlace` path; the
  page action token is `mandates:<page>` (well under the 64-byte callback cap). No `TelegramClient` or
  `TelegramOnboardingMapping` change. `TelegramClient.toKeyboard` gives every button its own row, so *Précédent* and
  *Suivant* appear stacked in production; the prototype's two-up row is a preview only (as with #851's weight).
- **Copy and privacy (DOC-4, PRIV-2, PRIV-13, SEC-4):** the approved French strings live once in `OnboardingCopy`:
  title *Mes mandats en cours*, count line *N mandats · page P sur C* (or *N mandats* alone when five or fewer,
  *1 mandat* singular), *Précédent* / *Suivant*, empty *Vous n'avez aucun mandat en cours.* + *Ajouter un bien*, and
  the refusal *La liste de vos mandats n'est pas disponible dans cette conversation. Consultez vos mandats dans
  Partner Central.* (`MANDATES_UNAVAILABLE`). Logs carry ids and outcome only — never chat ids, mandate labels,
  customer names, prices, neighbourhoods or URLs.
- **Prototype port (DS-1, DS-2, UX-4):** bring only story #853's delta (as published at commit `d78205383` on `bir`)
  into `docs/prototype/server/telegram-onboarding/` on top of the merged #851 and #852 deltas; never copy a whole file
  over the standing one and keep the #848/#851/#852 README sections. Add story #853's assumption as **18** in the
  standing README (the PRD prototype README numbers it 17). Do not port #854's later English-command delta (`/add`,
  `/cancel`, `/done`, the `done-*` states) or touch the PRD README prose, the PRD index, `assets/` or the `/photos`
  and `/position` chooser labels.
- **Tests (TDD-1, TDD-2, TDD-7, TDD-8, DEEP-5):** every acceptance criterion has at least one test named
  `AC<n> - …`. Pure rules, labels and copy are unit-tested; the service is unit-tested with mocked collaborators; the
  Telegram messages are pinned through the webhook endpoint tests (including a second tenant for TEN-6). Update every
  existing test the new menu, constructor parameters or command change touches.

## Review Focus

1. **Label reuse and the `📋` prefix.** `MandateListLabels` calls `DraftListingChoiceLabel.of` (which returns
   `n° …`, no emoji) and prefixes the returned shared label with `📋 `, never re-implementing the four-detail format;
   #851's `DraftListingChoiceLabel` and the `/photos` and `/position` labels stay unchanged. Price uses
   `compactNumber` (no currency, no `/ mois`), omitted when `< 0` or blank currency; first name omitted when blank or
   the customer is missing; neighbourhoods are resolved in stored order, omitted when none, shown as first + ` +N` of
   the other resolved names; the mandate number always stays.
2. **Membership and order.** Only the calling agent's own mandates in the linked tenant, only the four open statuses;
   closed, cancelled, `PENDING_CONFIRMATION`, `PENDING_ASSIGNMENT`, another agent's and another tenant's are never
   listed. Both SEARCH and LISTING, rent and sale, are included; order is `createdAt` desc then `id` desc, not the
   Partner Central triage order.
3. **Paging, clamp and in-place edits.** First page shows *Suivant* only, a middle page *Précédent* then *Suivant*,
   the last page *Précédent* only; five or fewer show the total alone with no page number or controls. A page tap
   re-reads current data, clamps a vanished page to the current last page (or the empty reply when none remains),
   and always returns one `inPlace` message; `/mandates` never sets `inPlace`. The tapped message is edited once and
   nothing is sent.
4. **Access, refusals and no-URL tenants.** A group, unlinked or unverified chat gets exactly `/photos`' answer and no
   mandate. A tenant with a blank/null `partnerCentralUrl` gets the refusal on `/mandates` and on a stale page tap,
   never a mandate or button; the global bot menu still lists *Mes mandats*. `/mandates` and its page taps touch no
   onboarding draft, photo selection or position selection.
5. **Isolation and privacy.** Tenant 1 never lists tenant 3's mandate (and tenant 3 lists only its own); tenant 2's
   refusal shows no mandate. Logs contain no chat id, label, customer name, price, neighbourhood or URL. KDoc and
   tests stay in English/French as the repository requires.
6. **Prototype mirror drift.** Only #853's delta lands in the standing mirror: new `mandates.html` with 10 states and
   #853's `/ajouter` copy (not #854's `/add`, `/cancel`, `/done` or `done-*` states), menu entry added on all screens
   (including the pin-less `unsupported-menu`), hub links and README sections match the #853 delta; `assets/`
   unchanged; `/photos` and `/position` chooser labels untouched (no `📋`).

## Design of the interface change (DEEP-5, DEEP-7)

- **`MandateListService.start(agentId: Long): ChatReply` and `onAction(agentId: Long, action: String): ChatReply?`**
  in `onboarding/server/service`: channel-neutral; the Telegram command and callback handler are its callers and
  cross the seam through `ChatReply`/`ChatReply.inPlace`, while unit tests mock `MandateRepository`, `AgentService`,
  `TenantService` and `MandateListLabels`. `onAction` returns null for a non-mandates, malformed or unverified
  action, as the position and photo services do. Rejected alternative: putting the query and formatting in the
  Telegram command — it would mix transport and business rules.
- **`MandateListLabels.of(mandate: MandateEntity, tenant: TenantEntity): String`** reuses
  `DraftListingChoiceLabel.of` from #851's conversation package (the shared `n° …` label) and prefixes it with `📋 `
  for the mandate buttons; it reads `LocationService` and `CustomerService` in the caller's tenant context, mirroring
  `DraftListingIdentity`. Rejected alternative: a separate mandate label format — it would drift from the shared
  `/photos` and `/position` format. Rejected alternative: changing #851's `DraftListingChoiceLabel` to include `📋` —
  it would change `/photos` and `/position` buttons beyond this story's approved prototype and out of scope (#851 is
  Done; a new story would update those choosers).
- **`MandateListRules`** (pure object in `onboarding/server/conversation`): `ACTIVE`, `PAGE_SIZE`, `pageCount`,
  `clampPage`. Rejected alternative: importing Partner Central's `MandateRules.ACTIVE` — `ndopify-server` cannot
  depend on the web app, so the four statuses are named once here with the cross-reference in its KDoc.
- **`MandateRepository.findOpenByAgentId(agentId, statuses)`**: one `@EntityGraph` query with `ORDER BY createdAt
  DESC, id DESC`, matching the repository's existing neighbourhood fetch (`findByAgentIdAndMandateTypeAndStatus`) and
  the service reads outside a transaction. Rejected alternative: `MandateService.search` — it sorts by id and does
  not express the newest-first order or the neighbourhood load in one read.

## File Structure

| Path | Change |
| --- | --- |
| `docs/prototype/server/telegram-onboarding/mandates.html` | new approved #853 screen, 10 states (Task 1) |
| `docs/prototype/server/telegram-onboarding/onboarding.html` | *Mes mandats* menu entry, header flow link (Task 1) |
| `docs/prototype/server/telegram-onboarding/photos.html` | *Mes mandats* menu entry, header flow link (Task 1) |
| `docs/prototype/server/telegram-onboarding/position.html` | *Mes mandats* menu entry, pin-less `unsupported-menu`, header link (Task 1) |
| `docs/prototype/server/telegram-onboarding/index.html` | mandates hub cards and default entry link (Task 1) |
| `docs/prototype/server/telegram-onboarding/README.md` | story #853 delta sections, assumption 18 (Task 1) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/MandateListRules.kt` | new pure status set and page rules (Task 2) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingActions.kt` | `mandatesPage`, `parseMandatesPage`, `isMandates` (Task 2) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingMenu.kt` | `mandates` menu entry last (Task 2) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopy.kt` | approved mandates copy and builders (Task 2) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/MandateListLabels.kt` | new mandate choice-label resolver: #851's shared label prefixed with `📋 ` (Task 3) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/MandateRepository.kt` | `findOpenByAgentId` query (Task 3) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/MandateListService.kt` | new list flow service (Task 4) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCommand.kt` | `/mandates` command and service dependency (Task 5) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCallbackHandler.kt` | route mandate page actions (Task 5) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/MandateListRulesTest.kt` | new pure rules tests (Task 2) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingActionsTest.kt` | page action token tests (Task 2) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingMenuTest.kt` | menu list with mandates (Task 2) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/conversation/OnboardingCopyTest.kt` | mandates copy tests (Task 2) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/MandateListLabelsTest.kt` | new label resolver tests (Task 3) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/service/MandateListServiceTest.kt` | new service tests (Task 4) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCommandTest.kt` | constructor and `/mandates` tests (Task 5) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/telegram/OnboardingTelegramCallbackHandlerTest.kt` | constructor and routing tests (Task 5) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramOnboardingEntryEndpointTest.kt` | menu expectations with mandates (Task 5) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramPhotoUploadIsolationEndpointTest.kt` | menu expectations with mandates (Task 5) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramPositionCaptureIsolationEndpointTest.kt` | menu expectations with mandates (Task 5) |
| `modules/ndopify-server/src/test/resources/db/test/onboarding/OnboardingMandatesEndpoint.sql` | new webhook fixture (Task 6) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/onboarding/server/endpoint/TelegramMandatesEndpointTest.kt` | new webhook AC1–AC10 tests (Task 6) |

## Tasks

### Task 1: Port story #853's prototype delta into the standing prototype

**Component:** `docs/prototype/server/telegram-onboarding/` (no build).

Read the approved #853 delta as published with this plan on the `bir` branch:
`git fetch origin bir`, then `git show d78205383:.bir/prd/004-telegram-property-onboarding/prototype/<file>` for each
file below. Do not read those files at the current `origin/bir` tip: the shared PRD prototype folder now also carries
#854's later English-command delta (`/add`, `/cancel`, `/done`, the `done-*` states), which is out of scope here. The
standing mirror already carries the #851 and #852 deltas (both merged).

- [ ] Add `docs/prototype/server/telegram-onboarding/mandates.html` from the approved delta at `d78205383`: 10 states
  (`menu`, `list` default, `page-2`, `page-3`, `page-clamped`, `few`, `partial`, `mid-action`, `empty`,
  `no-partner-central`), the phone-chat frame, `📋` short-label mandate buttons, *Précédent*/*Suivant* in-place pages,
  the empty reply with *Ajouter un bien* and the no-`partnerCentralUrl` refusal. Copy it verbatim; its menu and
  `mid-action` caption name `/ajouter` (not #854's `/add`); do not change `assets/`.
- [ ] Add the *Mes mandats* / `/mandates` menu entry last in each menu sheet:
  - `onboarding.html`, `photos.html`: the `menu` state's `.menu-sheet`;
  - `position.html`: both the `menu` state's `.menu-sheet` and the pin-less `unsupported-menu` `.menu-sheet`
    (which lists *Ajouter un bien*, *Ajouter des photos*, *Mes mandats*);
  - `mandates.html`: its `menu` state.
  Keep the `/photos` and `/position` chooser button labels untouched: they carry #851's merged label without `📋`.
- [ ] Add the header flow link `<a class="proto-link proto-link--flow" href="mandates.html">Mandats</a>` to
  `onboarding.html`, `photos.html`, `position.html`, `mandates.html` and `index.html`, as in the `d78205383` delta.
- [ ] Update `index.html`: the description/intro for four screens, the two mandates hub cards with all ten
  `mandates.html?state=…` links, and the default entry link *Mes mandats*, from the `d78205383` delta. Keep every
  #848/#851/#852 hub card; do not port #854's `/add`, `/cancel`, `/done` notes or `done-*` links.
- [ ] Merge the story #853 sections from the `d78205383` README into the standing `README.md` on top of the existing
  #848/#851/#852 sections: four surfaces, the `mandates.html` screen bullet, the mandates state switch note, Flow 4,
  the risk row, UX-2 states, DS reuse, Copy, sample data, UX-4 critique, UX-5 walkthrough and the mandates assumption.
  Renumber the mandates assumption to **18** in the standing README (the PRD prototype README numbers it 17); keep
  assumptions 15–17 intact.
- [ ] Do not touch `assets/`, `partner-central.css`, `prototype.js`, the PRD README or the PRD index, and do not
  port #854's English commands (`/add`, `/cancel`, `/done`) or `done-*` states.

**Checks:**

- [ ] `grep -c 'data-screen-state=' docs/prototype/server/telegram-onboarding/mandates.html` prints `10`.
- [ ] `grep -o 'Mes mandats' docs/prototype/server/telegram-onboarding/onboarding.html | wc -l` prints `1`; for
  `photos.html` prints `1`; for `position.html` prints `2`.
- [ ] `grep -o 'mandates.html?state=' docs/prototype/server/telegram-onboarding/index.html | wc -l` prints `10`.
- [ ] `grep -l 'href="mandates.html"'` on `onboarding.html`, `photos.html`, `position.html` prints all three.
- [ ] `grep -n '^18\. \*\*Mandates-list delta (story #853)' docs/prototype/server/telegram-onboarding/README.md`
  prints one line.
- [ ] `grep -c '/add' docs/prototype/server/telegram-onboarding/mandates.html` prints `0` (the copied screen names
  `/ajouter`, not #854's `/add`).
- [ ] `git diff --name-only -- docs/prototype/server/telegram-onboarding/assets` prints nothing.

### Task 2: Add the pure mandates rules, action tokens, menu entry and copy

**Component:** `server` — `onboarding/server/conversation`.

- [ ] Add `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/MandateListRules.kt`:

```kotlin
package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.mandate.dto.MandateStatus

/**
 * Pure rules of the open-mandates list: the four mandate statuses Partner Central shows as in progress
 * (`MandateRules.ACTIVE` in ndopify-partner-central), the five-mandate page size, and the 1-based page clamp.
 */
object MandateListRules {
    val ACTIVE: Set<MandateStatus> = setOf(
        MandateStatus.ASSIGNED,
        MandateStatus.PENDING_APPROVAL,
        MandateStatus.APPROVED,
        MandateStatus.UNDER_OFFER,
    )

    const val PAGE_SIZE = 5

    fun pageCount(total: Int): Int = if (total <= 0) 0 else (total + PAGE_SIZE - 1) / PAGE_SIZE

    fun clampPage(requested: Int, total: Int): Int {
        val pages = pageCount(total)
        return if (pages <= 0) 1 else requested.coerceIn(1, pages)
    }
}
```

- [ ] In `OnboardingActions.kt`, add the mandate page action token after the photo-upload group:

```kotlin
    private const val MANDATES_PAGE_PREFIX = "mandates:"

    /** The page-change action of the open-mandates list; carries the 1-based target page. */
    fun mandatesPage(page: Int): String = "$MANDATES_PAGE_PREFIX$page"

    /** Parses a [mandatesPage] action back to its 1-based page, or null for another or non-positive action. */
    fun parseMandatesPage(action: String?): Int? =
        action?.takeIf { it.startsWith(MANDATES_PAGE_PREFIX) }
            ?.removePrefix(MANDATES_PAGE_PREFIX)
            ?.toIntOrNull()
            ?.takeIf { it > 0 }

    /**
     * True for every open-mandates action token, including a malformed page so the handler routes it to the list
     * flow (where it changes nothing) instead of the onboarding conversation.
     */
    fun isMandates(action: String?): Boolean = action?.startsWith(MANDATES_PAGE_PREFIX) == true
```

- [ ] In `OnboardingMenu.kt`, add the mandates command last after the optional position command, and update its KDoc
  to list `/mandates` (*Mes mandats*) on every channel:

```kotlin
        add(ChatMenuCommand("mandates", OnboardingCopy.MES_MANDATS))
```

- [ ] In `OnboardingCopy.kt`, add the approved mandates constants and builders (exact copy; update the class KDoc to
  mention the open-mandates list):

```kotlin
    const val MES_MANDATS = "Mes mandats"
    const val MANDATES_TITLE = "Mes mandats en cours"
    const val MANDATES_EMPTY = "Vous n'avez aucun mandat en cours."
    const val MANDATES_UNAVAILABLE =
        "La liste de vos mandats n'est pas disponible dans cette conversation. Consultez vos mandats dans Partner Central."
    const val MANDATES_PREVIOUS = "Précédent"
    const val MANDATES_NEXT = "Suivant"

    /** The open-mandates list text: title, then the total and, when more than one page, `· page P sur C`. */
    fun mandatesPageText(total: Int, page: Int, pageCount: Int): String {
        val count = if (total == 1) "1 mandat" else "$total mandats"
        val line = if (pageCount > 1) "$count · page $page sur $pageCount" else count
        return "$MANDATES_TITLE\n$line"
    }

    /** The open-mandates list reply: [buttons] are the mandate URL buttons then the page controls. */
    fun mandatesList(total: Int, page: Int, pageCount: Int, buttons: List<ChatButton>): ChatReply =
        ChatReply.one(ChatMessage(mandatesPageText(total, page, pageCount), buttons))

    /** The reply when the agent has no open mandate: the empty copy and *Ajouter un bien* starting onboarding. */
    fun mandatesEmpty(): ChatReply = ChatReply.one(
        ChatMessage(
            "$MANDATES_TITLE\n$MANDATES_EMPTY",
            listOf(ChatButton(AJOUTER_UN_BIEN, action = OnboardingActions.START)),
        ),
    )

    /** The refusal when the tenant has no Partner Central URL: no mandate, no button. */
    fun mandatesUnavailable(): ChatReply = ChatReply.one(ChatMessage(MANDATES_UNAVAILABLE))
```

- [ ] Tests, first failing then passing:
  - New `MandateListRulesTest`:
    - `AC2 - the open statuses are the four active mandate statuses`: `ACTIVE == setOf(ASSIGNED, PENDING_APPROVAL,
      APPROVED, UNDER_OFFER)`, size 4, and none of `CLOSED`, `CANCELLED`, `PENDING_CONFIRMATION`,
      `PENDING_ASSIGNMENT`, `MANUAL_ASSIGNMENT`, `UNKNOWN`.
    - `AC4 and AC5 - the page size is five and pages clamp to the current last page`: `PAGE_SIZE == 5`;
      `pageCount(0) == 0`, `pageCount(1) == 1`, `pageCount(5) == 1`, `pageCount(6) == 2`, `pageCount(11) == 3`;
      `clampPage(2, 6) == 2`, `clampPage(3, 6) == 2`, `clampPage(0, 7) == 1`, `clampPage(2, 0) == 1`.
  - Extend `OnboardingActionsTest`:
    - `AC4 and AC5 - mandate page actions carry the 1-based page and malformed tokens are recognised`:
      `mandatesPage(2) == "mandates:2"`, `parseMandatesPage("mandates:2") == 2`,
      `parseMandatesPage("mandates:0") == null`, `parseMandatesPage("mandates:abc") == null`,
      `parseMandatesPage("mandates:") == null`, `parseMandatesPage("start") == null`; `isMandates("mandates:2")`,
      `isMandates("mandates:abc")` true; `isMandates(OnboardingActions.START)`, `isMandates(null)` false.
  - Update `OnboardingMenuTest`:
    - Expected pin-capable list: `ajouter`, `photos`, `position`, `mandates` (*Mes mandats*) last; pin-less list:
      `ajouter`, `photos`, `mandates` last.
  - Extend `OnboardingCopyTest`:
    - `AC1 and AC2 - the menu label, title and count lines match the approved copy`: `MES_MANDATS == "Mes mandats"`;
      `mandatesPageText(12, 1, 3) == "Mes mandats en cours\n12 mandats · page 1 sur 3"`;
      `mandatesPageText(12, 2, 3) == "Mes mandats en cours\n12 mandats · page 2 sur 3"`;
      `mandatesPageText(5, 1, 1) == "Mes mandats en cours\n5 mandats"`;
      `mandatesPageText(1, 1, 1) == "Mes mandats en cours\n1 mandat"`.
    - `AC4 and AC5 - mandatesList keeps the buttons it is given`: `mandatesList(3, 1, 1, buttons).messages.single()`
      carries `mandatesPageText(3, 1, 1)` and the same buttons; `inPlace` is false.
    - `AC7 - the empty reply offers Ajouter un bien`: `mandatesEmpty().messages.single()` text is
      `"Mes mandats en cours\nVous n'avez aucun mandat en cours."` and its single button is
      `ChatButton("Ajouter un bien", action = OnboardingActions.START)`.
    - `AC10 - the no-Partner-Central refusal has the approved copy and no button`:
      `mandatesUnavailable().messages.single()` text is `MANDATES_UNAVAILABLE` and buttons are empty.
- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateListRulesTest,OnboardingActionsTest,OnboardingMenuTest,OnboardingCopyTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 3: Add the mandate choice-label resolver and the open-mandates query

**Component:** `server` — `onboarding/server/service` and `mandate/server/dao`.

- [ ] Add `MandateListLabels.kt` under
  `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/`. It reuses #851's merged
  shared `DraftListingChoiceLabel.of` (which returns `n° <mandateId> · <compact price> · <first name> ·
  <neighbourhood>`, no emoji) and prefixes the returned label with `📋 ` for the mandate buttons; import
  `com.wutsi.ndopify.onboarding.server.conversation.DraftListingChoiceLabel`. The four-detail format stays in
  `DraftListingChoiceLabel`, and `/photos` and `/position` keep their labels unchanged. It resolves the compact amount
  through `TenantFormatter.compactNumber` (omitted when `price < 0` or `currencyCode` is blank), the customer first
  name through `CustomerService`, and the neighbourhood through `LocationService` in stored order (first resolved name
  plus ` +N` for the other resolved names; null when none). KDoc states the shared label prefixed with `📋`, missing
  fragments and the caller's tenant context.

```kotlin
@Service
class MandateListLabels(
    private val locationService: LocationService,
    private val customerService: CustomerService,
) {
    fun of(mandate: MandateEntity, tenant: TenantEntity): String {
        val formatter = TenantFormatter(tenant)
        val price = if (mandate.price < 0 || mandate.currencyCode.isBlank()) {
            null
        } else {
            formatter.compactNumber(mandate.price)
        }
        val firstName = customerService.findByIdOrNull(mandate.customerId)?.party?.firstName
        return "📋 " + DraftListingChoiceLabel.of(mandate.id!!, price, firstName, neighbourhood(mandate))
    }

    private fun neighbourhood(mandate: MandateEntity): String? {
        val names = mandate.neighborhoodIds.mapNotNull { id ->
            locationService.findByIdOrNull(id)?.name?.trim()?.takeIf { it.isNotEmpty() }
        }
        val first = names.firstOrNull() ?: return null
        return if (names.size > 1) "$first +${names.size - 1}" else first
    }
}
```

- [ ] In `MandateRepository.kt`, add the open-mandates query (imports already include `EntityGraph`, `Query`, `Param`
  and `MandateStatus`; add any missing import):

```kotlin
    // The agent's open mandates for the Telegram list, newest first (ties by descending id), with their
    // neighbourhoods loaded: read outside a transaction by MandateListService.
    @EntityGraph(attributePaths = ["neighborhoodIds"])
    @Query(
        "SELECT m FROM MandateEntity m WHERE m.agentId = :agentId AND m.status IN :statuses " +
            "ORDER BY m.createdAt DESC, m.id DESC"
    )
    fun findOpenByAgentId(
        @Param("agentId") agentId: Long,
        @Param("statuses") statuses: Collection<MandateStatus>,
    ): List<MandateEntity>
```

- [ ] Add `MandateListLabelsTest` (mock `LocationService` and `CustomerService`, `TenantContext` not needed; follow
  `DraftListingIdentityTest`'s fixtures):
  - `AC2 - the mandate label is the shared short label with compact amount, customer first name and neighbourhood`:
    mandate 203 (price 150 000, XAF, customer first name `Étienne`, neighbourhood Bastos) →
    `📋 n° 203 · 150K · Étienne · Bastos`; mandate 197 (sale 45 000 000 XAF, `Mireille`, Bonapriso) →
    `📋 n° 197 · 45M · Mireille · Bonapriso`; mandate 203 at 152 500 XAF → `📋 n° 203 · 152,5K · Étienne · Bastos`.
  - `AC2 - several neighbourhoods show the first resolved name with the count of the others`: stored
    `[Bastos, Biyem-Assi, Nlongkak]` → `📋 n° 203 · 150K · Étienne · Bastos +2`; an unresolvable first id is skipped
    and the next resolved name becomes the first (`Biyem-Assi +1` for two remaining).
  - `AC2 - a missing first name, price or neighbourhood is omitted with its separator and the number stays`: blank
    first name → `📋 n° 205 · 150K · Bastos`; `price = -1` → `📋 n° 204 · Étienne · Bastos`; blank currency → same;
    empty neighbourhoods → `📋 n° 206 · 150K · Étienne`; all missing → `📋 n° 207`.
- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateListLabelsTest,DraftListingIdentityTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 4: Add the mandate list service

**Component:** `server` — `onboarding/server/service`.

- [ ] Add `MandateListService.kt` under
  `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/`, depending on
  `MandateRepository`, `AgentService`, `TenantService`, `MandateListLabels`. The class is channel-neutral (no
  Telegram type), reads in the caller's `TenantContext`, and its KDoc states:
  - `start(agentId)` loads the agent in the tenant; an unverified party returns
    `OnboardingCopy.unverified(tenant.partnerCentralUrl)`; a blank/null `partnerCentralUrl` returns
    `OnboardingCopy.mandatesUnavailable()`; otherwise it returns page 1 as a normal reply;
  - `onAction(agentId, action)` returns null for any non-mandates or malformed/non-positive action, loads the agent
    (an unverified party returns null), returns `OnboardingCopy.mandatesUnavailable().copy(inPlace = true)` when the
    tenant has no URL, otherwise returns the requested page as an `inPlace` reply;
  - each read calls `mandateDao.findOpenByAgentId(agentId, MandateListRules.ACTIVE)`; an empty list returns
    `OnboardingCopy.mandatesEmpty()` (in place for an action); otherwise `total`, `pageCount`, `clampPage`, the five
    rows of `(page - 1) * PAGE_SIZE`, one URL `ChatButton(labels.of(mandate, tenant), url = "${base}/mandates/${mandate.id}")`
    each, then *Précédent* when `page > 1` and *Suivant* when `page < pageCount`, built through
    `OnboardingCopy.mandatesList(...)`. `base` is `tenant.partnerCentralUrl!!.trim().trimEnd('/')`. The class reads
    no draft, photo or position repository.

Key shape:

```kotlin
@Service
class MandateListService(
    private val mandateDao: MandateRepository,
    private val agentService: AgentService,
    private val tenantService: TenantService,
    private val labels: MandateListLabels,
) {
    fun start(agentId: Long): ChatReply {
        val (agent, tenant) = load(agentId)
        if (agent.party.kycStatus != KycStatus.VERIFIED) return OnboardingCopy.unverified(tenant.partnerCentralUrl)
        if (!hasPartnerCentral(tenant)) return OnboardingCopy.mandatesUnavailable()
        return pageReply(agentId, tenant, page = 1, inPlace = false)
    }

    fun onAction(agentId: Long, action: String): ChatReply? {
        if (!OnboardingActions.isMandates(action)) return null
        val page = OnboardingActions.parseMandatesPage(action) ?: return null
        val (agent, tenant) = load(agentId)
        if (agent.party.kycStatus != KycStatus.VERIFIED) return null
        if (!hasPartnerCentral(tenant)) return OnboardingCopy.mandatesUnavailable().copy(inPlace = true)
        return pageReply(agentId, tenant, page, inPlace = true)
    }

    private fun pageReply(agentId: Long, tenant: TenantEntity, page: Int, inPlace: Boolean): ChatReply {
        val mandates = mandateDao.findOpenByAgentId(agentId, MandateListRules.ACTIVE)
        if (mandates.isEmpty()) return inPlace(OnboardingCopy.mandatesEmpty(), inPlace)
        val pageCount = MandateListRules.pageCount(mandates.size)
        val current = MandateListRules.clampPage(page, mandates.size)
        val base = tenant.partnerCentralUrl!!.trim().trimEnd('/')
        val rows = mandates.drop((current - 1) * MandateListRules.PAGE_SIZE)
            .take(MandateListRules.PAGE_SIZE)
            .map { ChatButton(labels.of(it, tenant), url = "$base/mandates/${it.id}") }
        val buttons = rows +
            (if (current > 1) listOf(ChatButton(OnboardingCopy.MANDATES_PREVIOUS, OnboardingActions.mandatesPage(current - 1))) else emptyList()) +
            (if (current < pageCount) listOf(ChatButton(OnboardingCopy.MANDATES_NEXT, OnboardingActions.mandatesPage(current + 1))) else emptyList())
        return inPlace(OnboardingCopy.mandatesList(mandates.size, current, pageCount, buttons), inPlace)
    }

    private fun inPlace(reply: ChatReply, inPlace: Boolean): ChatReply = if (inPlace) reply.copy(inPlace = true) else reply

    private fun hasPartnerCentral(tenant: TenantEntity): Boolean = !tenant.partnerCentralUrl.isNullOrBlank()

    private fun load(agentId: Long): Pair<AgentEntity, TenantEntity> {
        val tenantId = TenantContext.get() ?: throw IllegalStateException("No tenant in context")
        return agentService.findWithNeighborhoodsById(agentId) to tenantService.findById(tenantId)
    }
}
```

- [ ] Add `MandateListServiceTest` (mock `MandateRepository`, `AgentService`, `TenantService`, `MandateListLabels`;
  `TenantContext.set(TENANT_ID)` in setup and remove in `AfterTest`, like `PhotoUploadServiceTest`):
  - `AC2 - the list shows the agent's open mandates newest first five per page with URL buttons and Suivant`:
    seven open mandates in repository order → page 1 text `Mes mandats en cours\n7 mandats · page 1 sur 2`, five
    URL buttons for the first five mandates `https://npc.example/mandates/<id>` plus `Suivant`
    (`mandatesPage(2)`); verify `findOpenByAgentId(AGENT_ID, MandateListRules.ACTIVE)` and `labels.of` called for
    the five listed mandates only; `inPlace` false.
  - `AC3 - each mandate button opens the tenant Partner Central mandate page and trims a trailing slash`: tenant
    URL `https://npc.example/` gives `https://npc.example/mandates/203`; `action` null on mandate buttons.
  - `AC4 - the middle page shows Précédent then Suivant and page taps return one in-place message`: with 12 open
    mandates and `mandatesPage(2)` → single message `Mes mandats en cours\n12 mandats · page 2 sur 3`, buttons
    *Précédent* (`mandatesPage(1)`), *Suivant* (`mandatesPage(3)`) last, `inPlace == true`; page 1 has *Suivant* only;
    page 3 has *Précédent* only.
  - `AC5 - five mandates or fewer show the total alone with no page number or controls`: 3 open mandates → text
    `Mes mandats en cours\n3 mandats`, three URL buttons, no *Précédent*/*Suivant*; one mandate → `1 mandat`.
  - `AC6 - a page tap re-reads current mandates and clamps a vanished page to the current last page`: repository
    returns seven open mandates first, then four on the second call with `mandatesPage(2)` → `Mes mandats en cours\n4 mandats`
    page 1 rows and no page controls; repository empty on a page tap → `mandatesEmpty()` with `inPlace == true`.
  - `AC7 - no open mandate returns the empty reply with Ajouter un bien`: `start` returns the empty text and
    `ChatButton("Ajouter un bien", action = OnboardingActions.START)`, `inPlace == false`; no labels lookup.
  - `AC8 - an unverified agent gets the KYC reply on start and null on a page action`: unverified agent start →
    `OnboardingCopy.unverified(tenant.partnerCentralUrl)`, page action → null; no `findOpenByAgentId` call.
  - `AC10 - a tenant without Partner Central URL gets the refusal on start and in place on a page action`: null
    and blank URL → `mandatesUnavailable()` on start (`inPlace == false`) and `.copy(inPlace = true)` on action;
    no mandate query or label lookup.
- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateListServiceTest,MandateListLabelsTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 5: Wire `/mandates` and its page taps into the Telegram adapter

**Component:** `server` — `onboarding/server/telegram` and existing tests.

- [ ] In `OnboardingTelegramCommand.kt`:
  - inject `private val mandateListService: MandateListService` after `photoUploadService`;
  - add `MANDATES_COMMAND = "/mandates"` and `ACTION_MANDATES = "MANDATES"`;
  - in `replyTo`, handle `head == MANDATES_COMMAND || head.startsWith("$MANDATES_COMMAND@") -> mandates(message)`;
  - add `mandates(message)`: group chat → `OnboardingCopy.group(botUsername)`, unlinked → `OnboardingCopy.unlinked()`,
    linked → `inTenant(link) { mandateListService.start(link.agentId) }`; on exception log
    `ACTION_MANDATES` / `"UNAVAILABLE"` and return `TelegramOnboardingMapping.toReply(conversation.unavailable())`;
  - update the class KDoc to include `/mandates` in the command list and its group/unlinked behaviour.
- [ ] In `OnboardingTelegramCallbackHandler.kt`:
  - inject `private val mandateListService: MandateListService` after `photoUploadService`;
  - in `handle`, compute `val mandatesAction = OnboardingActions.isMandates(action)` and add the `when` branch
    `mandatesAction -> mandateListService.onAction(link.agentId, action)`;
  - include `mandatesAction` in the null-reply outcome (`IGNORED:NO_ACTION`) and update the class KDoc: mandate
    actions route to the list service, carry no answer line, and an `inPlace` reply edits the tapped message.
- [ ] Update `OnboardingTelegramCommandTest.kt`: add `private val mandateListService = mock<MandateListService>()`
  and pass it to the constructor; add:
  - `AC1 - mandates in a linked private chat runs in its tenant context and clears it`: stubbed
    `mandateListService.start(AGENT_ID)` returns a reply; assert the mapped reply, `tenantSession.reopen()`,
    `start(AGENT_ID)`, and `TenantContext.get() == null`.
  - `AC8 - mandates in a group or unlinked chat is refused like photos and creates nothing`: group → `group(botUsername)`,
    unlinked → `unlinked()`, no service or tenant-session interaction.
  - `AC1 - mandates is matched case-insensitively with an optional bot suffix`: `"  /MANDATES@$BOT_USERNAME  "` for an
    unlinked chat maps to `unlinked()`.
  - `AC8 - a mandates failure replies unavailable and logs no personal data`: stubbed exception → `unavailable()`,
    logs carry no chat id or secret.
- [ ] Update `OnboardingTelegramCallbackHandlerTest.kt`: add a mock `MandateListService` and pass it to all three
  constructor call sites; add:
  - `AC4 - a mandate page action routes to the list service and edits the tapped message in place`: stub
    `mandateListService.onAction(AGENT_ID, "mandates:2")` to return a single-message `inPlace` reply; assert
    `answerCallbackQuery("cb-1", "")`, `editMessageText(CHAT_ID, MESSAGE_ID, <text>, <buttons>, emptyList())`, no
    `sendMessage`, and no interaction with the conversation, position or photo services.
  - `AC4 - a malformed or ignored mandate action is answered once and changes nothing`: stub `onAction` to return
    null; assert no edit and no send, and the callback answered once with `FAILED` (mirror the existing position/photo
    ignored tests).
  - `AC4 - a failing mandate action replies unavailable on the normal path`: stub `onAction` to throw; assert
    `conversation.unavailable()` is mapped and sent.
- [ ] Update the menu assertions in `TelegramOnboardingEntryEndpointTest.kt`,
  `TelegramPhotoUploadIsolationEndpointTest.kt` and `TelegramPositionCaptureIsolationEndpointTest.kt`:
  `TelegramConfiguration.MENU_COMMANDS` gains `mandates` / *Mes mandats* last (and its size assertion `3` → `4` in
  `TelegramOnboardingEntryEndpointTest` and `TelegramPhotoUploadIsolationEndpointTest`); both
  `OnboardingMenu.commands(...)` lists gain `ChatMenuCommand("mandates", "Mes mandats")` last (pin-less: `ajouter`,
  `photos`, `mandates`; pin-capable: `ajouter`, `photos`, `position`, `mandates`).
- [ ] `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='OnboardingTelegramCommandTest,OnboardingTelegramCallbackHandlerTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 6: Prove AC1–AC10 through the Telegram webhook endpoint

**Component:** `server` — endpoint tests and fixture.

- [ ] Add `modules/ndopify-server/src/test/resources/db/test/onboarding/OnboardingMandatesEndpoint.sql` after
  `clean.sql`:
  - Tenants: 1 Ndopify (`https://npc.example`), 2 Other (`partner_central_url` NULL), 3 Tenance
    (`https://tenant3.example`), same locale/format columns as `OnboardingPositionEndpoint.sql`.
  - Reference data: country 237, cities 2370101 Yaoundé and 2370201 Douala, neighbourhoods 237010101 Bastos,
    237010102 Biyem-Assi, 237010103 Nlongkak, 237020103 Bonapriso, 237020104 Bonamoussadi, 237020105 Akwa.
  - Tenant 1 parties/agents/chats: agent 20 Aïcha T. VERIFIED (chat 1000), 21 unverified (chat 1001), 22 Agent Few
    VERIFIED (chat 1002), 23 Agent Empty VERIFIED (chat 1003), 30 Agent Autre VERIFIED; customer parties Sandrine,
    Boris, Chantal, Étienne, Mireille, Josiane, Landry and their `T_CUSTOMER` rows.
  - Tenant 1 agent 20's seven open mandates, created newest first; 203 and 208 share `created_at` so the tie proves
    `id` descending:
    - 216 SEARCH/RENTAL, 350000 XAF/MONTHLY, Sandrine, Yaoundé, `[Bastos, Biyem-Assi, Nlongkak]`, `created_at
      2026-12-18 12:00:00` → `📋 n° 216 · 350K · Sandrine · Bastos +2`
    - 214 SEARCH/SALE, 60000000 XAF/NONE, Boris, Douala, `[Bonamoussadi, Akwa]`, `11:00:00` →
      `📋 n° 214 · 60M · Boris · Bonamoussadi +1`
    - 208 LISTING/RENTAL, 175000 XAF/MONTHLY, Chantal, Yaoundé `[Bastos]`, `10:00:00` →
      `📋 n° 208 · 175K · Chantal · Bastos`
    - 203 LISTING/RENTAL, 150000 XAF/MONTHLY, Étienne, Yaoundé `[Bastos]`, `10:00:00` →
      `📋 n° 203 · 150K · Étienne · Bastos`
    - 197 LISTING/SALE, 45000000 XAF/NONE, Mireille, Douala `[Bonapriso]`, `08:00:00` →
      `📋 n° 197 · 45M · Mireille · Bonapriso`
    - 195 LISTING/RENTAL, 225000 XAF/MONTHLY, Josiane, Yaoundé `[Biyem-Assi]`, `2026-12-17 12:00:00` →
      `📋 n° 195 · 225K · Josiane · Biyem-Assi`
    - 193 SEARCH/SALE, 80000000 XAF/NONE, Landry, Yaoundé `[Biyem-Assi, Nlongkak]`, `2026-12-17 11:00:00` →
      `📋 n° 193 · 80M · Landry · Biyem-Assi +1`
    Give the seven the four open statuses spread across them. Add agent 20's excluded mandates `204` CLOSED,
    `205` CANCELLED, `206` PENDING_CONFIRMATION, `207` PENDING_ASSIGNMENT and another tenant-1 agent 30's open `209`
    (created `13:00:00` so a leak would appear first).
  - Agent 22's three open mandates `301`, `302`, `303` (AC5); agent 23's single `310` CLOSED (AC7).
  - Tenant 2: agent 90 VERIFIED (chat 2000) and open mandate `900` (AC10); tenant 3: agent 91 VERIFIED (chat 3000),
    customer Awa, open mandate `950` at 200000 XAF/MONTHLY in Bastos (label `📋 n° 950 · 200K · Awa · Bastos`).
  - `T_AGENT_TELEGRAM` rows for all chats; `T_MANDATE_NEIGHBORHOOD` rows as listed; two DRAFT `T_LISTING` rows
    `1001` (mandate 203) and `1002` (mandate 208) for agent 20 for AC9.
- [ ] Add `TelegramMandatesEndpointTest` extending `AbstractTelegramOnboardingEndpointTest` with
  `@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingMandatesEndpoint.sql"])`:
  - `AC1 - the bot menu carries Mes mandats last and /mandates matches case-insensitively with an optional bot suffix`:
    `TelegramConfiguration.MENU_COMMANDS.last() == TelegramBotCommand("mandates", "Mes mandats")`;
    `OnboardingMenu.commands(ChatCapabilities(supportsLocationPin = true)).last() == ChatMenuCommand("mandates", "Mes mandats")`;
    `sendText(1002, "/MANDATES@qa-bot")` returns the `3 mandats` list.
  - `AC2 - the list shows the agent's own open mandates newest first, both kinds, five per page, with short labels`:
    `sendText(1000, "/mandates")` gives one message `Mes mandats en cours\n7 mandats · page 1 sur 2`; its buttons
    are the five labels above (216, 214, 208, 203, 197) as URL buttons then `Suivant`; `entities` empty; no excluded
    mandate number (204–207, 209, 301–303, 310, 900, 950) or another tenant's customer name appears in text or
    buttons.
  - `AC2 - a tenant's list shows only its own mandates`: `sendText(3000, "/mandates")` gives
    `Mes mandats en cours\n1 mandat`, one button `📋 n° 950 · 200K · Awa · Bastos` with URL
    `https://tenant3.example/mandates/950` (TEN-6).
  - `AC3 - each mandate button is a URL to the tenant Partner Central mandate page`: every mandate button of
    `sendText(1000, "/mandates")` has `url` matching `https://npc.example/mandates/<id>` and `callbackData == null`.
  - `AC4 - more than five mandates show the total and page controls and tapping updates the same message in place`:
    send `/mandates`, then `tap(1000, "onb:${OnboardingActions.mandatesPage(2)}", messageId = 50, text = <page 1 text>)`;
    `editedMessages()` holds one edit on chat 1000 / message 50 with `Mes mandats en cours\n7 mandats · page 2 sur 2`
    and buttons `195`, `193`, `Précédent` (`onb:mandates:1`) and no `Suivant`; `sentMessages()` is empty; tap
    `onb:${OnboardingActions.mandatesPage(1)}` edits back to page 1 with `Suivant` and no `Précédent`.
  - `AC5 - five mandates or fewer show the total alone with no page number or page controls`:
    `sendText(1002, "/mandates")` gives `Mes mandats en cours\n3 mandats`, three URL buttons and no
    `Précédent`/`Suivant`.
  - `AC6 - changing page reflects current mandates and a vanished page shows the last page`:
    send `/mandates` on chat 1000, then
    `jdbc.update("UPDATE T_MANDATE SET status = 'CLOSED' WHERE id IN (203, 208, 197)")`, then tap
    `onb:${OnboardingActions.mandatesPage(2)}` on message 50: the edit reads `Mes mandats en cours\n4 mandats`
    with the four remaining URL buttons `216`, `214`, `195`, `193` and no page controls.
  - `AC7 - no open mandate replies the empty copy and offers Ajouter un bien`: `sendText(1003, "/mandates")` gives
    `Mes mandats en cours\nVous n'avez aucun mandat en cours.` and the single button
    `TelegramButton("Ajouter un bien", callbackData = "onb:start")`.
  - `AC8 - unlinked, unverified and group chats get the /photos guidance and show no mandate`: for chat 9999
    (unlinked, private), chat 1001 (unverified, private) and chat 1000 (`type = "group"`), `sendText(chat, "/mandates",
    type)` equals `sendText(chat, "/photos", type)` and none of its text or buttons carries a mandate number.
  - `AC9 - /mandates during /ajouter, /photos or /position keeps the action in progress`: send `/ajouter` (draft
    created), snapshot `draft(20)`, send `/mandates` and assert the draft is unchanged; send `/photos`, tap
    `onb:${OnboardingActions.photoUploadListing(1001)}`, snapshot `photoSelection(20)`, send `/mandates` and assert
    the photo selection is unchanged; send `/position`, tap `onb:${OnboardingActions.positionListing(1002)}`, snapshot
    `positionSelection(20)`, send `/mandates` and assert the position selection is unchanged.
  - `AC10 - a tenant without partnerCentralUrl gets the dedicated refusal and shows no mandate`:
    `sendText(2000, "/mandates")` gives one message `OnboardingCopy.MANDATES_UNAVAILABLE` with no buttons and no
    `900`/customer name.
- [ ] With local MySQL and GreenMail running:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TelegramMandatesEndpointTest,TelegramOnboardingEntryEndpointTest,TelegramPhotoUploadIsolationEndpointTest,TelegramPositionCaptureIsolationEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`

### Task 7: Full verification

- [ ] `mvn -pl modules/ndopify-server antrun:run@ktlint-format`, then
  `mvn -pl modules/ndopify-server -am verify` (ktlint, the whole suite, the JaCoCo gate; needs local MySQL and
  GreenMail as noted in the profile).
- [ ] Re-check the prototype mirror counts and the no-drift rules:
  - `grep -c 'data-screen-state=' docs/prototype/server/telegram-onboarding/mandates.html` = `10`;
  - `grep -o 'Mes mandats' docs/prototype/server/telegram-onboarding/onboarding.html | wc -l` = `1`,
    `photos.html` = `1`, `position.html` = `2`;
  - `grep -o 'mandates.html?state=' docs/prototype/server/telegram-onboarding/index.html | wc -l` = `10`;
  - `grep -n '^18\. \*\*Mandates-list delta (story #853)' docs/prototype/server/telegram-onboarding/README.md`
    prints one line;
  - `git diff --name-only -- docs/prototype/server/telegram-onboarding/assets` prints nothing;
  - `grep -R 'DraftListingChoiceLabel' modules/ndopify-server/src/main` shows `MandateListLabels` calling it;
  - `grep -R '📋' modules/ndopify-server/src/main` prints only `MandateListLabels.kt` (#851's shared label stays
    without emoji, and no other #853 file writes it);
  - `grep -R 'FCFA' modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/service/MandateList*.kt
    modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/onboarding/server/conversation/MandateListRules.kt` prints
    nothing (the mandate labels format through `TenantFormatter.compactNumber`, never a hard-coded currency).

## QA

```yaml
- ac: AC1
  type: manual
  title: "The bot menu offers Mes mandats (/mandates)"
  as: "busy-agent"
  start: "server: Telegram bot private chat — open the bot menu"
  steps:
    - "Open the private chat with the Ndopify bot linked to the test agent."
    - "Open the bot menu."
  expect:
    - "The menu lists *Mes mandats* with `/mandates`, after *Ajouter un bien*, *Ajouter des photos* and *Capturer la position d'un bien*."
    - "Choosing *Mes mandats* opens the list of the agent's open mandates."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/mandates.html"
  note: "Compare with the `menu` state. The bot menu is registered for the whole bot at startup."
- ac: AC2
  type: manual
  title: "The list shows the agent's open mandates newest first, five per page, with short labels"
  as: "busy-agent"
  start: "server: Telegram bot private chat — send /mandates"
  steps:
    - "Send /mandates in a private chat with the linked verified test agent that has open mandates, Search and Listing, rent and sale."
    - "Read the title, the total and page line, and the five choice buttons."
    - "Check the order and the mandates against the agent's open mandates in Partner Central."
  expect:
    - "The message reads *Mes mandats en cours* then *<N> mandats · page 1 sur <P>* when more than 5, or *<N> mandats* alone when 5 or fewer."
    - "At most five mandate buttons are shown, newest first; only the agent's own open mandates (ASSIGNED, PENDING_APPROVAL, APPROVED, UNDER_OFFER) appear — Search and Listing, rent and sale — never closed, cancelled, another agent's or another tenant's."
    - "Each button begins with 📋 and reads `📋 n° <mandate number> · <compact amount> · <customer first name> · <neighbourhood>`, with no currency, no `/ mois`, no status and no type; a missing detail is left out with its separator and the mandate number always stays; several neighbourhoods read like *Bastos +2*."
    - "Each button label is fully readable on a phone."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/mandates.html"
  viewports: [mobile]
  note: "Compare with the `list`, `partial` and `few` states. Search mandates are shown too (the PRD-scope addition approved at grooming)."
- ac: AC3
  type: manual
  title: "Tapping a mandate opens its Partner Central page, after sign-in when needed"
  as: "busy-agent"
  start: "server: Telegram bot private chat — send /mandates"
  steps:
    - "Send /mandates and tap a mandate button."
    - "If Partner Central asks you to sign in, sign in with the same agent account."
  expect:
    - "The browser opens `{partnerCentralUrl}/mandates/{id}` for the tapped mandate."
    - "When already signed in, the mandate page loads directly; when signed out, signing in lands on that same mandate page."
  note: "Use a mandate of a tenant with a Partner Central URL; the sign-in flow is Partner Central's existing one."
- ac: AC4
  type: manual
  title: "More than five mandates show the page controls, and tapping them updates the same message"
  as: "busy-agent"
  start: "server: Telegram bot private chat — send /mandates with more than five open mandates"
  steps:
    - "On an account with more than 5 open mandates, send /mandates."
    - "Read the total and page line and the buttons; tap Suivant."
    - "Tap Précédent."
  expect:
    - "Page 1 shows the total and *page 1 sur <P>*, with *Suivant* and no *Précédent*; a middle page shows both *Précédent* and *Suivant*; the last page shows *Précédent* and no *Suivant*."
    - "Tapping Suivant or Précédent updates the same bot message in place (no new message in the chat), with the rows of that page."
    - "The control buttons are labelled *Précédent* and *Suivant*."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/mandates.html"
  note: "Compare with the `list`, `page-2` and `page-3` states. Telegram shows each button on its own keyboard row in production."
- ac: AC5
  type: covered
  title: "Five mandates or fewer show the total alone with no page controls"
  note: "MandateListRulesTest, MandateListServiceTest and the mandates webhook test pin the total-only line and the absence of page number, Précédent and Suivant; TEST data adds no different formatting path."
- ac: AC6
  type: manual
  title: "Changing page reflects current mandates; a vanished page shows the last page"
  as: "busy-agent"
  start: "server: Telegram bot private chat — send /mandates with more than five open mandates"
  steps:
    - "Send /mandates on an account with more than 5 open mandates and note the page line."
    - "In Partner Central, close or cancel enough of the agent's open mandates that the displayed next page no longer exists."
    - "Back in the chat, tap Suivant or Précédent on that message."
  expect:
    - "The updated message shows the current open mandates, with the recalculated total and rows."
    - "Instead of an empty or stale page, the message shows the current last page (or the empty reply when no open mandate remains)."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/mandates.html"
  note: "Compare with the `page-clamped` state."
- ac: AC7
  type: manual
  title: "No open mandate says so and offers Ajouter un bien"
  as: "new-agent"
  start: "server: Telegram bot private chat — send /mandates with no open mandate"
  steps:
    - "With a linked verified agent that has no open mandate, send /mandates."
  expect:
    - "The bot replies *Mes mandats en cours* then *Vous n'avez aucun mandat en cours.*"
    - "The reply offers an *Ajouter un bien* button, and no mandate button is shown."
    - "Tapping *Ajouter un bien* opens the onboarding entry."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/mandates.html"
  note: "Compare with the `empty` state."
- ac: AC8
  type: covered
  title: "Unlinked, unverified and group chats get the /photos guidance and no mandate"
  note: "The mandates webhook test compares /mandates with /photos for an unlinked chat, an unverified agent and a group chat, and asserts no mandate appears; the guards and copy are shared with /photos."
- ac: AC9
  type: covered
  title: "Sending /mandates during /ajouter, /photos or /position keeps the action in progress"
  note: "The mandates webhook test sends /mandates while an onboarding draft, a photo selection and a position selection are active and asserts each is unchanged; the command reads no draft or selection table."
- ac: AC10
  type: manual
  title: "A tenant without Partner Central URL gets the dedicated refusal and no mandate"
  as: "busy-agent"
  start: "server: Telegram bot private chat — send /mandates in a tenant without partnerCentralUrl"
  steps:
    - "In a tenant whose Partner Central URL is not configured, use a linked verified agent and send /mandates."
    - "Open the bot menu."
  expect:
    - "The bot replies *La liste de vos mandats n'est pas disponible dans cette conversation. Consultez vos mandats dans Partner Central.*"
    - "No mandate is shown and the reply has no mandate button."
    - "The bot menu still lists *Mes mandats*."
  prototype: ".bir/prd/004-telegram-property-onboarding/prototype/mandates.html"
  note: "Compare with the `no-partner-central` state. If TEST has no tenant without a Partner Central URL, the tenant-2 webhook test covers this entry."
```
