# The listing's agent relays an offer — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Partner Central's agent B sees the offers its listing receives, forwards them to the owner, relays the owner's refusal, and follows the answer — never accepting in the owner's place.

**Architecture:** This story extends #486's `ui/offer/` feature: the B branch of `OfferController` (`GET /offers/{id}?decline=1`, `POST /offers/{id}/forward`, `POST /offers/{id}/decline`), `DeclineForm`, reader-aware `OfferRules`/`OfferViews`, `NdOfferClient.forward`/`decline`, the B side of `templates/offer/show.html`, and the shared *Offres* section's listing side in `MandateController`/`templates/mandate.html`. The approved prototype is ported, not redesigned; every flow is a server-rendered form or link.

**Tech Stack:** Kotlin, Spring Boot MVC + Thymeleaf, `RestClient` (web-core interceptors), `TenantFormatter`, `kotlin.test` + `mockito-kotlin` + `MockMvc` standalone + real-Thymeleaf template tests, esbuild bundle (`build-assets.mjs`), jsdom page-script test.

**Spec:** story [#487](https://github.com/wutsi/ndopify-mono/issues/487) — its enriched body is the design artifact (AC-1..AC-9, the dependencies and assumptions). The offer-management design of 2026-12-02 lives on the epic branch `feat/484-npc-offer-prototype`, not on the default branch; this plan restates every decision #487 needs. **Prototype (approved 2026-12-03):** `modules/ndopify-partner-central/src/main/html/v2/offer/show.html`, `v2/mandate.html`, `v2/assets/js/partner-central.js`, `v2/assets/css/offers.css`, `v2/README.md` (the #487 row). The A side and `v2/offer/new.html` are #486's approved prototype and are unchanged.

## Prerequisites and the contract this plan consumes

- **#485 merged** with its `ndopify-dto` release on the version `ndopify-partner-central` depends on. This grooming revises #485's Task 1 to add `Offer.submittedAt`, `Offer.forwardedAt`, `Offer.withdrawnAt` and the summary dates below; if the released package lacks them, stop and report — do not read an entity and do not invent a field. #487 changes no shared code (`Shared code: none`).
- **#493 merged**: the offer statuses, `POST /v1/offers/{id}/forward`, `POST /v1/offers/{id}/decline` and the read matrix. If the routes are absent, stop — #493 has not merged.
- **#486 merged**: the offer page, `NdOfferClient`, `OfferRules`, `OfferViews`, the shared `Offres` section's search side, the offer script/styles and the removed *Fermer le mandat*. If the files are absent, stop — do not rebuild them. This plan modifies them; it never forks them.
- **The released `com.wutsi.ndopify.offer.dto` this plan consumes:** `Offer` with `id`, `listingId`, `listingType`, `currencyCode`, `price`, `advanceRent`, `securityDeposit`, `leaseTerm`, `depositAmount`, `comment`, `status`, `submittedAt`, `buyerApprovedAt`, `forwardedAt`, `ownerApprovedAt`, `answeredAt`, `answeredBy`, `rejectionReason`, `rejectionComment`, `withdrawnAt`, `expiresAt`, `customerName`, `documents` (each `type`, `title`, `position`), `createdAt`, `version`; `OfferSummary` with `id`, `listingId`, `listingType`, `currencyCode`, `price`, `advanceRent`, `securityDeposit`, `leaseTerm`, `depositAmount`, `status`, `submittedAt`, `buyerApprovedAt`, `forwardedAt`, `expiresAt`, `answeredAt`, `rejectionReason`, `customerName`, `createdAt`, `version`; `DeclineOfferRequest` (`reason: OfferRejectionReason`, `comment`); `GetOfferResponse`, `SearchOfferResponse`; `OfferStatus`, `OfferRejectionReason`. The DTO carries no `matchId`, agent id, mandate id, customer id, e-mail, contact detail or document path — the pages never need them.
- The BFF calls the server, which enforces the role matrix: B reads an offer from `SUBMITTED`; a `DRAFT`/`PENDING_BUYER`/`REJECTED_BY_BUYER` offer is a 404 for B, another agent's offer a 403. The BFF's own check is a UX guard, never the permission.

## Global Constraints

- **Modules:** `ndopify-partner-central` only (`Shared code: none`). No `ndopify-dto`, `ndopify-server`, `ndopify-web`, `ndopify-esignature` or `ndopify-web-core` change. The server's forward/decline/close are #493's; the DTO dates are #485's release.
- **Rules this change commits to:** SOC-1, SOC-2, DRY-1, DRY-4, KISS-1, KISS-5, TDD-2, TDD-3, DOC-3, YAGNI-1, YAGNI-2; API-3, API-4; AUTH-2, AUTH-3, AUTH-7; TRUST-4; TEN-1, TEN-2; SEC-4, SEC-5; WEB-1, WEB-2, WEB-5; A11Y-4, A11Y-5; DS-1, DS-3, DS-5; PRIV-1, PRIV-2, PRIV-13, PRIV-19; OPS-1, OPS-4.
- **One section, two readers.** The shared *Offres* section is the #486 model (`OffersSectionView`/`OfferRowView`); a search reads its matches' offers (A's side), a listing its own offers (B's side). The rows' context differs (property vs buyer's name), never the markup.
- **The approved prototype is ported, not redesigned.** The B side's markup, classes and copy come from `v2/offer/show.html` (the forward, the *Mon client refuse* form, the B state, the buyer row, the documents sentence, the forward errors) and `v2/mandate.html` (the section's listing side). A deviation is named in the PR.
- **Every amount and date goes through `TenantFormatter`;** a page/list shows the tenant's compact money, a sheet or an input the full amount. No hard-coded `FCFA`, separator or date pattern. The B rows show the buyer's approval date for a submitted offer and the owner's deadline for a forwarded one.
- **Every flow works without JavaScript.** The forward and the refusal are real form posts; `GET /offers/{id}?decline=1` opens the refusal form server-side; a refused form keeps its reason and comment. The script only enhances (the confirmation toggle, the comment counter, the focus).
- **No *Accepter* for B.** The page's only B actions are forward and the refusal relay; an acceptance is the owner's, on the e-signature portal. No template renders a control the controller would refuse.
- **B sees the buyer's name deliberately** (the design's PRIV-13 deviation) and never the buyer's contact details, A's mandate, a document id, path, page or content, nor `REJECTED_BY_BUYER`.

## Review Focus

1. **B's page leaking A's side.** The B branch must render the buyer's name and the offer's terms only; no A's mandate id, no contact block, no document path, no `REJECTED_BY_BUYER`. The server's matrix is the authority; the BFF's `listing.agentId` check is the guard. Task 1/4's views and controller tests pin the absence.
2. **A forward or refusal on an offer B cannot act on.** A `DRAFT`/`PENDING_BUYER`/invisible offer, an ended offer, or another listing's offer is the locked view or `changed`, never a form; a stale forward is 409 `OFFER_NOT_SUBMITTED`, a stale relay 409 `OFFER_NOT_OPEN`, and the page re-renders with its message. Task 4's controller tests pin each.
3. **A refusal that loses what the agent typed.** A missing reason or a comment over 1 000 characters re-renders the page with the form open, the reason and comment kept, the field error and the group marked `aria-invalid`. Task 2/4's rules and controller tests pin it.
4. **The shared section's filter and count disagreeing.** It lists only the offers to follow (open and accepted); a rejected, expired, withdrawn or closed offer stays on its page; a failed read is unavailable, not empty, and the activity count is left out rather than a false zero. Task 5's views and controller tests pin both halves from one read.
5. **A forged context.** A `?match-id=` of another agent's match, a `?decline=1` on a non-relayable offer, or a hand-edited offer id must not unlock A's actions or the refusal form; the controller re-reads the match, the listing and the offer. Task 4's tests pin it.
6. **The own-inventory page.** B's side is the listing's agent; A's side needs #486's `?match-id=` context. Opened from the listing's *Offres* row the page shows B's side; opened from the search mandate's match card it shows both, with no duplicate or contradictory action. Task 4's test pins it.
7. **The no-JS path.** The forward and the refusal post as plain forms, the refusal opens from `?decline=1`, and every state is server-rendered — not only the scripted confirmation. Task 1/4/5's template tests and the page-script test pin it.

---

## File structure

| File | Responsibility |
|---|---|
| `src/main/kotlin/.../ui/offer/DeclineForm.kt` | The refusal form's raw answers (`reason`, `comment`), all Strings so a hand-edited value is a field error. |
| `src/main/kotlin/.../ui/offer/OfferRules.kt` | Extends #486's: reader-aware tags, the B gates, the refusal validation/request, the section filter, the B refusal messages. |
| `src/main/kotlin/.../ui/offer/OfferView.kt` / `OfferViews.kt` | Extends #486's: B's sheet/state/actions, the buyer row, the documents sentence, the forward errors, the listing-side rows. |
| `src/main/kotlin/.../ui/offer/OfferController.kt` | Extends #486's: `GET /offers/{id}?decline=1`, `POST /offers/{id}/forward`, `POST /offers/{id}/decline`, the B detection and the flash/409 mapping. |
| `src/main/resources/templates/offer/show.html` | The B side of the one offer page, ported from the prototype; the A side untouched. |
| `src/main/kotlin/.../client/ndopify/NdOfferClient.kt` | Adds `forward(id)` and `decline(id, request)` to #486's client. |
| `src/main/kotlin/.../ui/mandate/MandateController.kt` | Reads the listing's offers once and builds the listing side of the shared *Offres* section; passes the same count to the listing activity line. |
| `src/main/resources/templates/mandate.html` | The shared *Offres* section renders the listing's side after *Propositions et visites*. |
| `src/main/kotlin/.../ui/listing/ListingStatsView.kt` | #486's optional `offers` count; this story passes the same read to it (no file change expected). |
| `src/main/assets/js/offer.js` / `src/main/assets/css/offers.css` | The B enhancements (confirmation, counter, focus) and only the styles the port needs; tokens only. |
| `modules/ndopify-partner-central/CLAUDE.md` | The B page, its actions, the shared section's listing side and the no-accept rule. |
| `src/test/kotlin/.../ui/offer/OfferRulesTest.kt`, `OfferViewsTest.kt`, `OfferControllerTest.kt`, `OfferTemplateTest.kt` | The B rules, view, controller and template. |
| `src/test/kotlin/.../ui/mandate/MandateControllerTest.kt`, `MandateTemplateTest.kt` | The listing section and its count. |
| `src/test/kotlin/.../client/ndopify/NdOfferClientTest.kt` | The two new client calls. |
| `src/test/js/page-scripts.test.mjs` | The B page and its fixtures load with no script error. |

---

### Task 1: Port the B side of the approved offer page

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/DeclineForm.kt` (the raw answers only; Task 2 adds its rules)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRules.kt` (the reader-aware tag only; Task 2 adds the rest)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/offers.css` (only if the port needs a class missing there; tokens only)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRulesTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`

**Interfaces:**
- Consumes: #486's `OfferView`, `OfferViews.of`, `OfferRules.tag(status)`, `OffersSectionView`, `OfferRowView`, `OfferDocumentView`; the released `Offer`, `OfferSummary`, `OfferStatus`, `Listing`, `TenantFormatter`.
- Produces:
  - `OfferView` keeps #486's `buyerName` and gains `documentsNote: String? = null`, `pageError: String? = null`, `declineOpen: Boolean = false`, `declineForm: DeclineForm? = null`, `declineErrors: Map<String, String> = emptyMap()`, and `actions` gains `forward: Boolean = false`, `decline: Boolean = false`.
  - `OfferViews.of(offer, listing, formatter, matchId, b: Boolean = false, decline: DeclineForm? = null, declineErrors: Map<String, String> = emptyMap(), pageError: String? = null): OfferView` (the #486 four-argument call keeps compiling with `b = false`).
  - `OfferRules.tag(status, a: Boolean, b: Boolean): OfferRules.Tag` — added in this task with the B words: `SUBMITTED` + B → `À transmettre`/`warning`; `PENDING_OWNER` + B and not A → `Attente du propriétaire`/`info`; every other case falls back to #486's `tag(status)`.
  - The B state copy (from the prototype): `SUBMITTED` *Offre à transmettre* with the buyer's approval date and the forward action; `PENDING_OWNER` *Chez votre propriétaire* with the forward date and the deadline, and the refusal action; `ACCEPTED` *Offre acceptée* and the closed-mandate link; `REJECTED` *Offre refusée* with the reason, the comment and, when relayed, *Refus déclaré par l'agent du bien, pour le compte du propriétaire.*; `WITHDRAWN` *Offre retirée* with its date; `EXPIRED` *Offre expirée* with the deadline; `CLOSED` *Offre close*; no action on any answered/ended state.
  - The B sheet: the buyer's name row, the listing's terms, the documents as type + title, and the sentence *L'acheteur les présentera au propriétaire.* when at least one document is announced; only the available dates (`submittedAt`, `buyerApprovedAt`, `forwardedAt`, `withdrawnAt`, `answeredAt`, `ownerApprovedAt`, `expiresAt`).

- [ ] **Step 1: Write the failing rules, view and template tests**

In `OfferRulesTest`, add the two reader-aware tag cases:
```kotlin
fun `words the listing side's two actionable statuses`()   // SUBMITTED -> À transmettre/warning,
                                                           // PENDING_OWNER -> Attente du propriétaire/info (B only)
fun `keeps A's labels on an A-only page`()                 // SUBMITTED -> Transmise, PENDING_OWNER -> Chez le propriétaire
```
In `OfferViewsTest`, add (the exact values are the ones the prototype shows):
```kotlin
fun `B reads the buyer's name and the documents sentence, never A's`()
fun `states a submitted offer for B with forward and refuse`()
fun `states a pending-owner offer for B with the deadline and refuse, no forward`()
fun `states an accepted offer for B with the closed-mandate link and no action`()
fun `states a refused offer for B with its reason and the relayed sentence`()
fun `states a withdrawn, expired or closed offer for B with no action`()
fun `keeps A's labels on an own-inventory page`()   // SUBMITTED -> A transmettre, PENDING_OWNER -> Chez le propriétaire
```
In `OfferTemplateTest`, add (render `offer/show` with the `OfferView` model, like #486's test; no controller call yet):
```kotlin
fun `renders B's submitted sheet with the forward form and the refusal opener`()
fun `renders B's pending-owner sheet with the deadline and no forward`()
fun `renders the buyer row and the documents sentence only for B`()
fun `renders the four refusal reasons, the optional comment and the group's error`()
fun `renders the answered states with no forward, no refuse and no Accepter`()
fun `renders the forward errors`()                    // OFFER_OWNER_EMAIL_MISSING, OFFER_PARTY_MEMBERSHIP_CONFLICT,
                                                      // LISTING_NOT_PUBLISHED, OFFER_NOT_SUBMITTED, OFFER_NOT_OPEN
fun `every amount and date uses the tenant format`()
```
Each template test writes its `ScriptFixtures.write` fixtures for the page-script test.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='OfferRulesTest,OfferViewsTest,OfferTemplateTest'`
Expected: FAIL — the B fields, the B states, the B tags and the B markup do not exist.

- [ ] **Step 3: Port the B side into `OfferView`/`OfferViews` and `offer/show.html`**

Add the reader-aware `OfferRules.tag(status, a, b)` first (the B words above; every other case delegates to #486's `tag(status)`). Then follow the prototype's `v2/offer/show.html` and `v2/assets/js/partner-central.js` (`stateContent`, `renderTerms`, `renderDocuments`, `renderDates`, `offerTag`): keep its classes and copy. The template keeps `fragments/head :: head(...)` and `fragments/site-header :: header(...)` (as #486's A side does). The B blocks are rendered only when `offer.actions.forward`/`decline` or the reader is B; the A blocks stay exactly as #486 approved. The forward is a `<form method="post" th:action="@{/offers/{id}/forward(id=${offer.id})}">`; the refusal opener is a `GET /offers/{id}?decline=1` link (a real link, no JS), and the form is server-rendered when `declineOpen`. The B sheet's documents list is followed by the note when `documentsNote != null`. The template never computes a rule: the tags, states, dates and actions come from the view.

- [ ] **Step 4: Run them and make them pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='OfferRulesTest,OfferViewsTest,OfferTemplateTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/DeclineForm.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRules.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt \
        modules/ndopify-partner-central/src/main/resources/templates/offer/show.html \
        modules/ndopify-partner-central/src/main/assets/css/offers.css \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRulesTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt
git commit -m "feat(npc): port the listing agent's offer page" -m "Refs #487" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: deepseek/deepseek-flash'
```

---

### Task 2: The B gates, the refusal form and the shared filter

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRules.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRulesTest.kt`

**Interfaces:**
- Consumes: Task 1's `DeclineForm`, `OfferRules.tag`; #486's `OfferRules` (`MAX_COMMENT`, `message`, `tag`, `toFollow`), the released `OfferStatus`, `OfferRejectionReason`, `DeclineOfferRequest`.
- Produces:
```kotlin
object OfferRules {
    // #486's members stay (MAX_COMMENT included). New:
    val REFUSAL_REASONS: List<Pair<OfferRejectionReason, String>> // PRICE/Prix, TERMS/Conditions,
                                                                  // PROPERTY_UNAVAILABLE/Bien indisponible, OTHER/Autre
    fun visibleToB(status: OfferStatus): Boolean       // SUBMITTED, PENDING_OWNER, ACCEPTED, REJECTED, WITHDRAWN, EXPIRED, CLOSED
    fun forwardable(status: OfferStatus): Boolean      // SUBMITTED
    fun relayable(status: OfferStatus): Boolean        // SUBMITTED, PENDING_OWNER
    fun sectionFollow(status: OfferStatus): Boolean    // SUBMITTED, PENDING_OWNER, ACCEPTED — never REJECTED,
                                                       // REJECTED_BY_BUYER, EXPIRED, WITHDRAWN or CLOSED
    fun declineErrors(form: DeclineForm): Map<String, String> // reason required and known; comment <= 1 000
    fun declineRequest(form: DeclineForm): DeclineOfferRequest
    fun forwardError(code: String?): String?           // OFFER_OWNER_EMAIL_MISSING, OFFER_PARTY_MEMBERSHIP_CONFLICT,
                                                       // LISTING_NOT_PUBLISHED, OFFER_NOT_SUBMITTED, OFFER_NOT_OPEN
    fun declineError(code: String?): String?           // the same set, worded for a refusal
}
```
- The B tag words are Task 1's `tag(status, a, b)`; the `sectionFollow` filter also drops `CLOSED` (the approved prototype's `OFFER_SECTION_HIDDEN`), which #486's `toFollow` did not. `toFollow` delegates to `sectionFollow` so the count and the rows cannot disagree.

- [ ] **Step 1: Write the failing rules tests**

In `OfferRulesTest`, add:
```kotlin
fun `gates forward on submitted and relay on submitted or pending owner`()
fun `hides every ended offer from the section, closed included`()
fun `requires one of the four refusal reasons`()           // "Choisissez la raison du refus."
fun `refuses a refusal comment over one thousand characters`()
fun `maps the refusal to the released request`()            // reason = the chosen enum, blank comment -> null, trimmed
fun `words each forward and refusal refusal`()              // the prototype's five sentences
```
The exact sentences come from `v2/assets/js/partner-central.js`'s `OFFER_ERRORS` and the prototype's form copy.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='OfferRulesTest'`
Expected: FAIL — the form, the gates and the messages do not exist.

- [ ] **Step 3: Implement the rules on Task 1's `DeclineForm`**

Follow #486's `OfferRules` style: parse the strings, blank is null, an unknown reason is a field error, the request carries the enum. The messages are the prototype's French sentences, one place only. `toFollow` delegates to `sectionFollow`; no second filter. `visibleToB` is the server's read set (the BFF's page gate only).

- [ ] **Step 4: Run them and make them pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='OfferRulesTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRules.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRulesTest.kt
git commit -m "feat(npc): add the offer relay rules and refusal form" -m "Refs #487" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: deepseek/deepseek-flash'
```

---

### Task 3: The client's forward and refusal

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClient.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClientTest.kt`

**Interfaces:**
- Consumes: #486's `NdOfferClient` (`get`, `searchByListing`), the released `DeclineOfferRequest`.
- Produces:
```kotlin
fun forward(id: Long)                         // POST /v1/offers/{id}/forward, 200 empty body
fun decline(id: Long, request: DeclineOfferRequest) // POST /v1/offers/{id}/decline, 200 empty body
```
Both return `Unit`: the server's answer is a status, and the page re-reads the offer on the redirect. The tests use `MockRestServiceServer.bindTo(RestClient.builder())`, asserting the method, path, the `DeclineOfferRequest` JSON body and the empty 200.

- [ ] **Step 1: Write the failing client tests**

```kotlin
fun `forwards an offer at POST v1 offers id forward`()
fun `relays a refusal at POST v1 offers id decline`()   // body: {"reason":"PRICE","comment":"Le propriétaire veut plus"}
```
- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=NdOfferClientTest`
Expected: FAIL — the methods are unresolved.

- [ ] **Step 3: Implement the two calls**

Mirror #486's `send`/`withdraw` calls but return `Unit` (no body). KDoc: the paths, and that the controller maps 403/404/409/400 to the page.

- [ ] **Step 4: Run them and make them pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=NdOfferClientTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClient.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClientTest.kt
git commit -m "feat(npc): add the offer forward and refusal calls" -m "Refs #487" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: deepseek/deepseek-flash'
```

---

### Task 4: The offer page's B routes

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferControllerTest.kt`

**Interfaces:**
- Consumes: Task 1–3's `OfferView`/`OfferViews.of(..., b, decline, declineErrors, pageError)`, `DeclineForm`, `OfferRules`, `NdOfferClient.forward`/`decline`; #486's `OfferController` (`GET /offers/{id}`, `GET/POST /offers/{id}/edit`, `POST /offers/{id}/send|withdraw|delete`), `CurrentAgent`, `NdListingClient`, `NdMatchClient`, `TenantFormatter`.
- Produces:
  - `GET /offers/{id}?decline=1` (the existing `show` gains `decline: String?`): the reader is B when the offer's listing's `agentId` is the signed-in agent; A per #486's `?match-id=` check. A caller who is neither gets the locked view. `declineOpen = decline == "1" && b && OfferRules.relayable(status)`.
  - `POST /offers/{id}/forward`: re-reads the offer, requires B; `NdOfferClient.forward(id)`; `redirect:/offers/{id}?outcome=forwarded`; a 409 → `redirect:/offers/{id}?error=<code>`; a 403/404 → `redirect:/offers/{id}?error=changed`; a 5xx → `?error=error`.
  - `POST /offers/{id}/decline` with `@ModelAttribute DeclineForm`, `BindingResult`, `Model`: re-reads the offer, requires B and `relayable` (else `changed`); `OfferRules.declineErrors`; on errors re-renders `offer/show` with `declineOpen = true`, the form and the errors (the answers kept); otherwise `NdOfferClient.decline(id, OfferRules.declineRequest(form))` and `redirect:/offers/{id}?outcome=declined`; a server 400 (`HTTP_INVALID_PARAMETER`) re-renders with the field error; 409 → `?error=<code>`; 403/404 → `?error=changed`; 5xx → `?error=error`.
  - The page's `back` target: B's listing mandate `/mandates/{listing.mandateId}#offers-title`; A's #486 target (`/mandates/{searchMandateId}#matches-title` or `/`). The own-inventory page opened with `?match-id=` shows both action sets.

- [ ] **Step 1: Write the failing controller tests**

Extend `OfferControllerTest` (the `MockMvcBuilders.standaloneSetup` pattern with the mocked clients):
```kotlin
fun `renders B's submitted page with the forward and the refusal`()
fun `renders B's pending-owner page with the deadline and no forward`()
fun `renders the refusal form open from the decline query`()
fun `does not open the refusal form on an ended offer`()
fun `forwards and redirects with the forwarded flash`()
fun `keeps the page and words each forward refusal`()          // the four 409s
fun `relays a refusal and redirects with the declined flash`()
fun `reopens the refusal form with its answers on a field error`()
fun `keeps the page and words a stale relay`()                  // OFFER_NOT_OPEN / OFFER_NOT_SUBMITTED
fun `locks another listing's offer and another agent's context`()
fun `shows both sides on an own-inventory offer opened with the match`()
fun `never renders an accept action`()
```
Each test asserts the view name, the model (`result.modelAndView!!.model`), the redirect and the flash, and the call made to `NdOfferClient` (`argumentCaptor`/`verify`).

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferControllerTest`
Expected: FAIL — the routes are unresolved.

- [ ] **Step 3: Implement the B half of the controller**

Keep #486's form half untouched. Read the offer, then the listing (the property line and B's identity); the match only with `?match-id=` (#486's read). A failed listing read is the page's error, not a silent B action. The controller maps the server's `ErrorResponse` code (`OFFER_OWNER_EMAIL_MISSING`, `OFFER_PARTY_MEMBERSHIP_CONFLICT`, `LISTING_NOT_PUBLISHED`, `OFFER_NOT_SUBMITTED`, `OFFER_NOT_OPEN`, `HTTP_INVALID_PARAMETER`) through `OfferRules`; the template renders the words. Every action is post-redirect-get; a 400 from the refusal re-renders the page (the form is the page). No `Accepter` route or control exists.

- [ ] **Step 4: Run them and make them pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferControllerTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferControllerTest.kt
git commit -m "feat(npc): let the listing agent forward or relay an offer" -m "Refs #487" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: deepseek/deepseek-flash'
```

---

### Task 5: The listing's *Offres* section

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt` / `OfferViews.kt` (`listingSection`)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` (the shared section's listing side)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: #486's `OffersSectionView`, `OfferRowView`, `OfferViews.section`, `OfferViews.toFollow`, `MandateController`'s `listing`/`ListingStatsView`, `NdOfferClient.searchByListing`, the released `OfferSummary`.
- Produces:
  - `OffersSectionView` gains `intro: String? = null`, `empty: String? = null`, `unavailableText: String? = null`; `OfferRowView` gains `note: String? = null` (the accepted row's sentence). #486's `OfferViews.section` (A) fills the three strings from its approved copy, so the template reads them for both sides.
  - `OfferViews.listingSection(offers: List<OfferSummary>, formatter: TenantFormatter): OffersSectionView` — filters `OfferRules.sectionFollow`, newest first, each row: `label = "Offre n° {id} · {compact money}"`, `context = buyer's name` (`customerName`, "un client" when blank), `date` = `accord de l'acheteur le {date}` for `SUBMITTED`, `réponse attendue avant le {date/time}` for `PENDING_OWNER`, `le {last step}` otherwise, `tag = OfferRules.tag(status, a = false, b = true)`, `href = "/offers/{id}"`, `note` = the accepted row's *Le propriétaire a accepté : le mandat est clôturé et l'annonce retirée.* The empty/unavailable/intro strings are the prototype's (`Aucune offre à suivre…`, `Les offres de cette annonce sont indisponibles…`, the listing's intro).
  - `MandateController.render`: for a `LISTING` mandate whose listing is resolved (`listingId` non-null), read `offerClient.searchByListing(listing.id)` once; `offersSection = OfferViews.listingSection(offers, formatter)`; a failed read is `unavailable`; the same list feeds `ListingStatsView`'s `offers` count (#486's field) — no second call. A search keeps #486's section and count; a non-listing/non-search mandate has no section.
  - `templates/mandate.html`: the shared *Offres* block (#486's) renders `offersSection` on both sides, after *Propositions et visites* and before *Biens correspondants* (the listing side has no matches block); the listing's intro/empty/unavailable come from the view. No `Fermer le mandat` on the listing side; `Annuler le mandat` stays.

- [ ] **Step 1: Write the failing view, controller and template tests**

`OfferViewsTest`:
```kotlin
fun `lists a listing's offers to follow with the buyer, the price and the two actionable dates`()
fun `keeps an accepted offer and hides a rejected, expired, withdrawn or closed one`()
fun `orders the listing's rows newest first`()
fun `shows the listing's empty and unavailable states`()
```
`MandateControllerTest`:
```kotlin
fun `reads the offers of the listing once`()
fun `builds the listing's offers section`()
fun `marks the section unavailable when the offer read fails`()
fun `passes the same offers count to the listing activity line`()
fun `does not read the listing's offers for a search or a cancelled mandate`()
```
`MandateTemplateTest`:
```kotlin
fun `renders the listing's Offres section after Propositions et visites`()
fun `renders the buyer, the price, the deadline and the status of each row`()
fun `renders the empty and unavailable listing states`()
fun `no longer renders Fermer le mandat and keeps Annuler le mandat`()
```

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='OfferViewsTest,MandateControllerTest,MandateTemplateTest'`
Expected: FAIL — `listingSection`, the model attribute and the listing block do not exist.

- [ ] **Step 3: Implement the listing side**

Reuse #486's section block and row template; only the row's context/date/tag and the copy change. Read the listing's offers once, before the view is built (the page's parallel pattern for the independent reads); a failed read sets `unavailable` and leaves the activity segment out. `ListingStatsView`'s `offers` field is #486's; the same local list is passed to it, never a second `searchByListing`. The `MandateController`'s `listingStats` uses the local list.

- [ ] **Step 4: Run them and make them pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='OfferViewsTest,MandateControllerTest,MandateTemplateTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
        modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): show a listing's offers to relay" -m "Refs #487" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: deepseek/deepseek-flash'
```

---

### Task 6: Documentation, the no-JavaScript walk and verification

**Files:**
- Modify: `modules/ndopify-partner-central/CLAUDE.md`
- Test: `modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs` (the B fixtures)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt` (the fixtures are already written by Task 1)

**Interfaces:**
- Consumes: Tasks 1–5's pages, routes, section and view models.
- Produces: the module instructions and the verified no-JS flow.

- [ ] **Step 1: Write the module instructions**

In `modules/ndopify-partner-central/CLAUDE.md`'s offer paragraph, add: the B side of `/offers/{id}` (the forward, the *Mon client refuse* form with its four reasons and 1 000-character comment, the answered states, no *Accepter*); the reader-aware tags (*À transmettre*, *Attente du propriétaire*); the listing mandate page's shared *Offres* section (the offers to follow, the buyer's name, the owner's deadline, the empty/unavailable states, the activity count) and the date fields it reads (`submittedAt`, `buyerApprovedAt`, `forwardedAt`, `withdrawnAt`, `answeredAt`, `ownerApprovedAt`, `expiresAt`); the no-close rule. Name the prototype paths.

- [ ] **Step 2: Run the page-script test**

Run: `cd modules/ndopify-partner-central && mvn test` (surefire, then `page-script-tests`)
Expected: PASS, and the B fixtures raise no page error.

- [ ] **Step 3: Walk the no-JavaScript flow**

With `mvn spring-boot:run` and `ndopify-server` reachable, open a published listing's mandate: the *Offres* section's rows, a `SUBMITTED` offer's forward and its flash, the `PENDING_OWNER` deadline, `GET /offers/{id}?decline=1` (the refusal form), a missing reason, a comment over 1 000, a relayed refusal, an answered offer with no action. Disable JavaScript and repeat every path; no page may need the script. Try a forged `?match-id=`, an ended offer's `?decline=1` and a `DRAFT` offer id from the listing side: the locked view or `changed`, no form.

- [ ] **Step 4: Run the module's verification**

```bash
cd modules/ndopify-partner-central && mvn verify
```
Expected: ktlint clean, unit + template tests pass, the JaCoCo gate met, the page-script test passes after surefire.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/CLAUDE.md
git commit -m "docs(npc): document the listing agent's offer relay" -m "Refs #487" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: deepseek/deepseek-flash'
```

---

## Acceptance criteria → tasks

| AC | Pinned by |
|---|---|
| AC-1 the listing's *Offres* list, its filter, the empty/unavailable states and the activity count | Task 5: `OfferViewsTest`, `MandateControllerTest`, `MandateTemplateTest` |
| AC-2 the B sheet, the buyer's name, the documents sentence, the deadline and the absence of A's data | Task 1: `OfferViewsTest`, `OfferTemplateTest`; Task 2: `OfferRulesTest` |
| AC-3 the forward, the flash and the four 409s | Task 3: `NdOfferClientTest`; Task 4: `OfferControllerTest`; Task 1: `OfferTemplateTest` |
| AC-4 the refusal form, its reason list, the comment bound and the relayed sentence | Task 2: `OfferRulesTest`; Task 4: `OfferControllerTest`; Task 1: `OfferTemplateTest` |
| AC-5 no *Accepter* | Task 1: `OfferTemplateTest`; Task 4: `OfferControllerTest` |
| AC-6 the answered states and the stale 409s | Task 1: `OfferViewsTest`/`OfferTemplateTest`; Task 4: `OfferControllerTest` |
| AC-7 formatting and the no-JS flow | Task 1/5: the template tests; Task 6: the walk and `page-scripts.test.mjs` |
| AC-8 the approved prototype's states | Task 1/5: the ported markup and copy; Task 6: the walk |
| AC-9 no *Fermer le mandat*, *Annuler* kept | Task 5: `MandateTemplateTest` (the listing side; #486's search side is unchanged) |

## Self-review

- **Spec coverage:** every AC maps to a task; the dependencies (#485's revised dates, #493, #486) are named in the prerequisites; the shared contract is consumed, never changed.
- **Type consistency:** `OfferView`'s B fields, `OfferViews.of(..., b, decline, declineErrors, pageError)`, `OfferRules`' gates/messages and `NdOfferClient.forward`/`decline` are used with the same names across Tasks 1–5; `OffersSectionView`/`OfferRowView` keep #486's names and gain only optional fields.
- **Review Focus:** each of the seven conditions has a task and a test; the BFF's guard is tested separately from the server's matrix, which #485/#493 already pin.
- **Proportion:** the plan decides the files, signatures, copy sources and test names; it does not transcribe the templates or the controller bodies. The prototype is the look; the plan is the decisions the implementer cannot make alone.
