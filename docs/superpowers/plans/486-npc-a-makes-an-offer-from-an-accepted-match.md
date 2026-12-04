# A makes an offer from an accepted match — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Partner Central's agent A records an offer from an accepted match — a draft or a sent offer — and follows it from the search mandate page and the offer page.

**Architecture:** A new `ui/offer/` feature in `modules/ndopify-partner-central` (controller, form, rules, views, `NdOfferClient`) consumes the `offer` API released by #485. The search mandate page gains an *Offres* section above *Biens correspondants* and a compact offer line on each accepted match card, built from one `GET /v1/offers?match-id=` per accepted match, in the page's existing parallel-read pattern. The offer page and form are ported from the approved prototype; every flow is a server-rendered form or link, the script only enhances.

**Tech Stack:** Kotlin, Spring Boot MVC + Thymeleaf, `RestClient` (web-core interceptors), `TenantFormatter`, `kotlin.test` + `mockito-kotlin` + `MockMvc` standalone + real-Thymeleaf template tests, esbuild bundle (`build-assets.mjs`), jsdom page-script test.

**Spec:** `docs/superpowers/specs/2026-12-02-offer-management-design.md` (on `feat/484-npc-offer-prototype`, approved 2026-12-02) and story #486. **Prototype (approved 2026-12-03):** `modules/ndopify-partner-central/src/main/html/v2/offer/new.html`, `v2/offer/show.html`, `v2/assets/css/offers.css`, `v2/assets/js/partner-central.js`, `v2/mandate.html` (the *Offres* section and the compact match line), `v2/README.md` (#486 row).

## Global Constraints

- **Prerequisite:** #485 is merged and its `ndopify-dto` release is on the version `modules/ndopify-partner-central` depends on. This plan consumes `com.wutsi.ndopify.offer.dto`; it never edits `ndopify-dto` or `ndopify-server`, and it stops if a DTO field the page needs is absent.
- Rules this change commits to: SOC-1, SOC-2, DRY-1, DRY-4, KISS-1, TDD-2, DOC-3, YAGNI-1; API-3, API-4; AUTH-2, AUTH-3, TEN-2; SEC-4, SEC-5; WEB-1, WEB-2, WEB-5, A11Y-4, A11Y-5; DS-1, DS-3, DS-5; PRIV-1, PRIV-2, PRIV-13, PRIV-19.
- Every amount and date shown to the user goes through `TenantFormatter`; an amount input shows the full grouped number; a card/list shows the tenant's compact money. No hard-coded `FCFA`, separator or date pattern.
- Every flow works without JavaScript; the script only enhances. No data is fetched only by script, and no route is reachable only by script.
- The reader is the search mandate's agent only: another agent's match, mandate or offer is the locked view; the BFF never forwards another agent's id and never trusts an id from the form.
- The offer is immutable once sent. Only the `DRAFT` status has edit/send/delete; the server re-checks every rule, the BFF re-checks the same rules before the POST.
- The documents announced are the search mandate's document ids, at most five; the type and title are snapshotted by the server, never posted free-form.
- The approved prototype is ported, not redesigned. A deviation is named in the PR: the prototype's free-form document type/title fields become the search mandate's picker (the API accepts ids), and a bare `/offers/{id}` without the in-app `?match-id=` context renders the sheet but not the *Faire une nouvelle offre* action.

**Contract this plan consumes from #485.** `com.wutsi.ndopify.offer.dto` must expose: `Offer` with `id`, `version`, `status`, `listingId`, `price`, `currencyCode`, `pricePeriodicityType`, `advanceRent`, `securityDeposit`, `leaseTerm`, `depositAmount`, `comment`, `documents` (each `type`, `title`), `buyerApprovedAt`, `ownerApprovedAt`, `answeredAt`, `expiresAt`, `customerName`, `rejectionReason`, `rejectionComment`; `OfferSummary` with `id`, `status`, `price`, `currencyCode`, `pricePeriodicityType`, `listingId`, and the status dates; `CreateOfferRequest` / `UpdateOfferRequest` (`version`) with the terms and `documentIds`; `OfferStatus`; the response envelopes. If the released DTO names or omits one of these, stop and report — do not invent a field or read the entity.

## Review Focus

1. **Another agent's offer is never readable.** An id from a forged URL or form must resolve to the locked view (403/404), not to a sheet; the page must disclose no agent id, e-mail, mandate id, document path or the other side's data.
2. **A refused submit never loses the agent's answers.** A create 409 re-renders the form with every answer; a send 409 after the draft exists shows on the draft's page; no double draft is created.
3. **The offer's numbers are the listing's, not the search's budget.** Rent/price, advance and deposit pre-fill from the listing; the lease term from the listing else the search mandate's desired term; a sale never carries rental terms nor the reverse.
4. **The *Offres* roll-up and the match line cannot disagree.** Both read the same per-match offer search; the open offer wins the card line, the section lists the offers to follow (open and accepted, never a rejected, expired or withdrawn one) newest first, and one failed read marks the section unavailable without hiding the matches.
5. **Nothing is lost without JavaScript, on a phone, or with a stale page.** The compact line and section rows are real links, the confirmations are `?withdraw=1` / `?delete=1`, the picker is a native control, the error summary links each field and receives focus, and a stale 409 is a message, not a dead end.
6. **The offer information is a box, and *Faire une offre* is at its right.** The line sits in a grey box like the match's visit detail, with the light blue secondary *Faire une offre* at its right, only when the match can take one (no offer, or only closed offers), hidden while an offer is open; with no offer the box reads *Aucune offre* with the action at its right.
7. **The activity line's offers count is the section's filtered count.** The search line adds *N offres* (omitted at zero), the listing line adds *N offres* / *Aucune offre*; both count only open and accepted offers, and a failed offers read leaves the segment out rather than showing a wrong 0.

---

## File structure

| File | Responsibility |
|---|---|
| `src/main/kotlin/.../client/ndopify/NdOfferClient.kt` | The offer API: create, update, delete, send, withdraw, get, search by match. |
| `src/main/kotlin/.../ui/offer/OfferForm.kt` | The form's raw answers (all Strings, so a hand-edited value is a field error). |
| `src/main/kotlin/.../ui/offer/OfferRules.kt` | Validation, status tags, state copy, request mapping, 409 messages, action gates. |
| `src/main/kotlin/.../ui/offer/OfferView.kt` | The offer page's view model, the match's one-line offer, the *Offres* section. |
| `src/main/kotlin/.../ui/offer/OfferViews.kt` | Builds the view models from the DTOs, listing and formatter. |
| `src/main/kotlin/.../ui/offer/OfferController.kt` | `GET/POST /offers/new`, `GET/POST /offers/{id}`, `GET /offers/{id}/edit`, `POST /offers/{id}/send|withdraw|delete`. |
| `src/main/resources/templates/offer/new.html` | The form, ported from the prototype. |
| `src/main/resources/templates/offer/show.html` | The offer sheet and its states, ported from the prototype. |
| `src/main/assets/css/offers.css` | The offer styles, tokens only; added to the CSS bundle. |
| `src/main/assets/js/offer.js` | The form/page enhancements, gated on `data-page`; added to the JS bundle. |
| `src/main/kotlin/.../ui/match/MatchView.kt`, `MatchViews.kt` | The match card gains `offer: MatchOfferView?`. |
| `src/main/kotlin/.../ui/mandate/MandateController.kt`, `MandateView.kt`, `MandateViews.kt` | Reads the page's offers, builds the *Offres* section, drops `closable`. |
| `src/main/resources/templates/mandate.html` | The *Offres* section above *Biens correspondants*, the offer line in a grey box like the visit detail, *Faire une offre* at its right, *Aucune offre* when there is none, no *Fermer le mandat*. |
| `modules/ndopify-partner-central/CLAUDE.md` | The new pages, section, bundle entries and removed close link (DOC-3). |

---

### Task 1: The offer client

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClient.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClientTest.kt`

**Interfaces:**
- Consumes: `com.wutsi.ndopify.offer.dto.*` released by #485, the module's `RestClient.Builder` pattern (`NdMatchClient`).
- Produces: `create(CreateOfferRequest): Offer`, `update(id, UpdateOfferRequest): Offer`, `delete(id)`, `send(id): Offer`, `withdraw(id): Offer`, `get(id): Offer`, `search(matchId: Long): List<OfferSummary>`, `searchByListing(listingId: Long): List<OfferSummary>`.

- [ ] **Step 1: Write the failing client tests**

Cover each call with `MockRestServiceServer.bindTo(RestClient.builder())`, asserting the method, path, query and body, and the response parsing. Test names:
```kotlin
fun `creates a draft at POST v1 offers`()
fun `updates a draft at POST v1 offers id`()
fun `deletes a draft at DELETE v1 offers id`()
fun `sends an offer at POST v1 offers id send`()
fun `withdraws an offer at POST v1 offers id withdraw`()
fun `reads an offer at GET v1 offers id`()
fun `searches the offers of a match at GET v1 offers match-id`()
fun `searches the offers of a listing at GET v1 offers listing-id`()
```
The create body asserts the terms the story pins (price, advance, deposit, lease term, comment, document ids); the search asserts `?match-id=<id>` and maps `SearchOfferResponse.offers`.

- [ ] **Step 2: Run the tests and watch them fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=NdOfferClientTest`
Expected: FAIL — `NdOfferClient` unresolved.

- [ ] **Step 3: Implement `NdOfferClient`**

One `@Service`, a private `RestClient` on the module's base URL, the same shape as `NdMatchClient`. Use the released paths and verbs: `POST /v1/offers`, `POST /v1/offers/{id}`, `DELETE /v1/offers/{id}`, `POST /v1/offers/{id}/send`, `POST /v1/offers/{id}/withdraw`, `GET /v1/offers/{id}`, `GET /v1/offers?match-id=`, `GET /v1/offers?listing-id=`. Map the released response envelopes to `Offer` / `List<OfferSummary>`; never expose an entity or a raw response. KDoc names the endpoints and the 409s the caller maps.

- [ ] **Step 4: Run the tests and make them pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=NdOfferClientTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClient.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClientTest.kt
git commit -m "feat(npc): add the offer client"
```

---

### Task 2: The form and the offer rules

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferForm.kt`
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRules.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRulesTest.kt`

**Interfaces:**
- Consumes: `ListingType`, `Listing` (`price`, `advanceRent`, `securityDeposit`, `leaseTerm`), `RentalTerms.LISTING_LEASE_TERMS`, `OfferStatus`, `CreateOfferRequest`, `UpdateOfferRequest`, `TenantFormatter`.
- Produces:
```kotlin
data class OfferForm(
    val price: String? = null,
    val advanceRent: String? = null,
    val securityDeposit: String? = null,
    val leaseTerm: String? = null,
    val depositAmount: String? = null,
    val comment: String? = null,
    val documentIds: List<Long> = emptyList(),
)

object OfferRules {
    const val MAX_COMMENT = 1_000
    const val MAX_DOCUMENTS = 5
    data class Tag(val label: String, val style: String)
    fun errors(form: OfferForm, listing: Listing, listingType: ListingType, allowedDocuments: Set<Long>): Map<String, String>
    fun createRequest(form: OfferForm, matchId: Long, listingType: ListingType): CreateOfferRequest
    fun updateRequest(form: OfferForm, version: Long, listingType: ListingType): UpdateOfferRequest
    fun tag(status: OfferStatus): Tag
    fun canEdit(status: OfferStatus): Boolean
    fun canWithdraw(status: OfferStatus): Boolean
    fun canDelete(status: OfferStatus): Boolean
    fun canReoffer(status: OfferStatus): Boolean
    fun message(code: String): String
}
```

- [ ] **Step 1: Write the failing rules tests**

The spec's exact values and copy:
```kotlin
fun `requires a positive rent for a rental`()          // blank/0 -> "Indiquez le loyer mensuel."
fun `requires a positive sale price`()                 // blank/0 -> "Indiquez le prix de vente."
fun `requires a rental advance and deposit from 0 to 12`()
fun `requires a rental lease term from 1 to 36`()      // "Indiquez la durée du bail."
fun `accepts an optional arrhes from 0 to the price on a sale`()  // blank ok; > price -> error
fun `refuses a comment over one thousand characters`()
fun `refuses more than five documents`()
fun `sends only the type's terms`()                    // a sale drops advance/deposit/lease; a rental drops arrhes
fun `tags every status with its label and tone`()      // DRAFT Brouillon/info, PENDING_BUYER Attente client/info,
                                                       // SUBMITTED Transmise/info, PENDING_OWNER Chez le propriétaire/info,
                                                       // ACCEPTED Acceptée/success, REJECTED_BY_BUYER Refusée/neutral,
                                                       // REJECTED Refusée/neutral, WITHDRAWN Retirée/neutral,
                                                       // EXPIRED Expirée/warning, CLOSED Close/neutral
fun `gates the actions on the status`()                // edit/send/delete DRAFT; withdraw open; reoffer ended
fun `words the server refusals`()                      // OFFER_ALREADY_OPEN, LISTING_NOT_PUBLISHED, MANDATE_NOT_APPROVED,
                                                       // OFFER_BUYER_EMAIL_MISSING, OFFER_PARTY_MEMBERSHIP_CONFLICT,
                                                       // OFFER_NOT_EDITABLE, OFFER_VERSION_CONFLICT
```

- [ ] **Step 2: Run the tests and watch them fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferRulesTest`
Expected: FAIL — the form and rules are unresolved.

- [ ] **Step 3: Implement `OfferForm` and `OfferRules`**

Follow `OfferPropertyRules` / `FindPropertyRules`: parse the Strings, blank is `null`, a blank required field is an error, an inapplicable field is dropped. The document ids must be a subset of the search mandate's documents (the controller passes the allowed ids), at most five. The 409 messages are the prototype's French sentences (README #486). No template computes a rule.

- [ ] **Step 4: Run the tests and make them pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferRulesTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferForm.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRules.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRulesTest.kt
git commit -m "feat(npc): add the offer form and rules"
```

---

### Task 3: The offer views and the match's offer line

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt`
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViews.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViewsTest.kt`

**Interfaces:**
- Consumes: `Offer`, `OfferSummary`, `Listing`, `ListingSummary`, `Match`, `TenantFormatter`, `OfferRules.Tag`.
- Produces:
```kotlin
data class OfferDocumentView(val type: String, val title: String)
data class OfferState(val title: String, val body: List<String>, val tone: String)
data class OfferActions(val edit: Boolean, val send: Boolean, val delete: Boolean, val withdraw: Boolean, val reoffer: Boolean)
data class OfferView(
    val id: Long, val status: OfferStatus, val tag: OfferRules.Tag,
    val property: String, val buyerName: String?, val listingType: ListingType,
    val terms: List<Pair<String, String>>, val documents: List<OfferDocumentView>,
    val state: OfferState, val actions: OfferActions,
)
data class MatchOfferView(val offerId: Long, val href: String, val tag: OfferRules.Tag)
data class OfferRowView(val offerId: Long, val label: String, val href: String, val tag: OfferRules.Tag, val date: String, val context: String)
data class OffersSectionView(val rows: List<OfferRowView> = emptyList(), val unavailable: Boolean = false)

object OfferViews {
    fun of(offer: Offer, listing: Listing, formatter: TenantFormatter, matchId: Long?): OfferView
    fun matchOffer(matchId: Long, offers: List<OfferSummary>, formatter: TenantFormatter): MatchOfferView?
    fun section(matches: List<Match>?, offers: Map<Long, List<OfferSummary>>?, listings: Map<Long, ListingSummary>?, formatter: TenantFormatter): OffersSectionView?
    fun toFollow(offers: List<OfferSummary>): Int
}
```
`MatchView` gains `val offer: MatchOfferView? = null`; `MatchViews.section(...)` gains `offers: Map<Long, List<OfferSummary>> = emptyMap()` and passes `OfferViews.matchOffer(match.id, offers[match.id].orEmpty(), formatter)`.

- [ ] **Step 1: Write the failing view tests**

`OfferViewsTest`:
```kotlin
fun `shows a rental's terms in full and a sale's price and arrhes`()
fun `shows the documents by type and title only`()
fun `states a draft with edit, send and delete`()
fun `states an open offer with withdraw`()
fun `states a rejected, withdrawn or expired offer with a new offer when the match is given`()
fun `states an accepted offer with no action`()
fun `links a match's open offer, else its latest closed one`()
fun `orders the offers to follow newest first and gives each row its date and context`()
fun `leaves a rejected, expired or withdrawn offer out of the section`()
fun `keeps an accepted offer in the section`()
fun `shows the empty section when only excluded offers exist`()
fun `counts the offers to follow, dropping the rejected, expired and withdrawn ones`()
fun `marks the section unavailable when the read failed`()
```
`MatchViewsTest`: `fun \`links a match's open offer, else its latest closed one\`()` and `fun \`leaves a match without one without an offer line\`()`.

- [ ] **Step 2: Run the tests and watch them fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferViewsTest,MatchViewsTest`
Expected: FAIL — the view types are unresolved.

- [ ] **Step 3: Implement the views**

Port the prototype's terms, state copy and tones (the #486 row and `offer/show.html`). The offer page's state copy is the A-side: DRAFT *Brouillon*; PENDING_BUYER *En attente de l'accord de votre client*; SUBMITTED *Transmise à l'agent du bien* (no forward on A's page); PENDING_OWNER *Chez le propriétaire*; ACCEPTED *Offre acceptée*; REJECTED_BY_BUYER *Refusée par votre client*; REJECTED *Offre refusée* with the reason and comment; WITHDRAWN *Offre retirée*; EXPIRED *Offre expirée*; CLOSED *Offre close*. The terms: a rental's *Loyer mensuel*, *Avance*, *Caution*, *Durée du bail*, *Commentaire*; a sale's *Prix*, *Arrhes*, *Commentaire*. The offer sheet shows the amounts full (`235 000 FCFA / mois`); the *Offres* rows show the tenant's compact money (`235K FCFA / mois`). Documents: type + title only. The reoffer action only when `matchId != null` and the status is ended. The match's one-line offer: the open one if any, else the latest closed; the view carries `href` and `tag`, the template labels the link *Offre* (the number is its visually hidden name), one line, no price — the card's facts line and the offer page carry it — and no top border. The *Offres* section keeps the offers to follow — open and accepted, never `REJECTED`, `REJECTED_BY_BUYER`, `EXPIRED` or `WITHDRAWN` — newest first, and its rows keep the full number-and-price label; the same filter feeds `toFollow(offers)`, the count the mandate page's activity line shows. The match's one-line offer still shows the latest closed, a refusal included. Do not duplicate the label rule in the template and the view.

- [ ] **Step 4: Run the tests and make them pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferViewsTest,MatchViewsTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchView.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViews.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViewsTest.kt
git commit -m "feat(npc): build the offer views and the match offer line"
```

---

### Task 4: The offer form controller

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferControllerTest.kt`

**Interfaces:**
- Consumes: `NdOfferClient`, `NdMatchClient`, `NdListingClient`, `NdMandateClient`, `NdMandateDocumentClient`, `CurrentAgent`, `TenantContext`, `Clock`, `TenantFormatter`, `OfferRules`, `OfferViews`.
- Produces: `GET /offers/new?match-id=`, `POST /offers/new?match-id=` with `action=draft|send`, `GET /offers/{id}/edit`, `POST /offers/{id}/edit` with the same action. Constants `OUTCOME=offerOutcome`, `ERROR=offerError`, views `offer/new`.

- [ ] **Step 1: Write the failing controller tests**

`MockMvcBuilders.standaloneSetup(controller)` with the mocked clients (the `MatchControllerTest` / `MandateContractControllerTest` pattern). Test names:
```kotlin
fun `renders the rental form pre-filled from the listing`()
fun `renders the sale form with arrhes and no rental terms`()
fun `renders the locked view for another agent's match`()
fun `renders the locked view for a match that is not accepted`()
fun `renders the locked view for a match that already has an open offer and links it`()
fun `re-renders the form with the field errors and every answer`()
fun `creates a draft and redirects to the offer page with the draft flash`()
fun `creates and sends in one action`()
fun `keeps the answers and the message when the create is refused`()   // 409 OFFER_ALREADY_OPEN
fun `opens a draft's edit form from the offer`()
fun `refuses an edit on a sent offer with the changed flash`()
fun `updates a draft and sends it when asked`()
fun `shows the send refusal on the saved draft's page`()                // create ok, send 409
```

- [ ] **Step 2: Run the tests and watch them fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferControllerTest`
Expected: FAIL — the controller is unresolved.

- [ ] **Step 3: Implement the controller's form half**

Read the match (`NdMatchClient.get`), check `match.agentId` is the signed-in agent and `match.status == ACCEPTED`; read the listing, both mandates and the search mandate's documents. The locked view is a small view model (`locked` code) rendered by `offer/new.html`, never a thrown exception for an expected refusal. Pre-fill: the listing's `price`, `advanceRent`, `securityDeposit`, `leaseTerm`, else the search mandate's `leaseTerm` for the term only. The documents offered are `NdMandateDocumentClient.search(match.mandateId)`. A refused create re-renders the form with `errors` (per field), `form`, and the French `message`; a refused send after the create redirects to `/offers/{id}` with `ERROR`. Every outcome is post-redirect-get; a 403/404/409 from a read is the locked view; a 5xx the error view. `GET /offers/{id}/edit` re-reads the offer and only opens a `DRAFT`.

- [ ] **Step 4: Run the tests and make them pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferControllerTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferControllerTest.kt
git commit -m "feat(npc): add the offer form controller"
```

---

### Task 5: The offer page and its actions

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferControllerTest.kt`

**Interfaces:**
- Consumes: Task 4's controller and `OfferViews.of`.
- Produces: `GET /offers/{id}` (optional `match-id`, `withdraw`, `delete`), `POST /offers/{id}/send`, `POST /offers/{id}/withdraw`, `POST /offers/{id}/delete`; view `offer/show`; flashes `draft`, `sent`, `withdrawn`; the mandate page's `?offer=deleted`.

- [ ] **Step 1: Write the failing controller tests**

```kotlin
fun `renders a draft with edit, send and delete`()
fun `renders an open offer with withdraw`()
fun `renders an ended offer with a new offer when the match context is given`()
fun `hides the new offer without the match context`()
fun `renders an accepted offer with no action`()
fun `renders the locked view for an offer of another agent`()          // 403/404
fun `opens the withdraw and delete confirmations without JavaScript`() // ?withdraw=1 / ?delete=1
fun `sends a draft and redirects with the sent flash`()
fun `withdraws an open offer and redirects with the withdrawn flash`()
fun `deletes a draft and returns to the mandate page with the deleted flash`()
fun `words a 409 on withdraw or delete as changed`()
```

- [ ] **Step 2: Run the tests and watch them fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferControllerTest`
Expected: FAIL — the routes are unresolved.

- [ ] **Step 3: Implement the offer page and actions**

`GET /offers/{id}` reads the offer and the listing; a 403/404 is the locked view, a 5xx the error view. The `match-id` is an untrusted context: read the match, require the agent, `ACCEPTED`, and `match.listingId == offer.listingId`; otherwise no reoffer action. Build `OfferView.of(offer, listing, formatter, validMatchId)`. The actions:
- `POST /offers/{id}/send` → `NdOfferClient.send`, then `redirect:/offers/{id}?outcome=sent`; a 409/403/404 → `redirect:/offers/{id}?error=<code>` (the page words it).
- `POST /offers/{id}/withdraw` → `NdOfferClient.withdraw`, then `redirect:/offers/{id}?outcome=withdrawn`; a 409/403/404 → `changed`.
- `POST /offers/{id}/delete` → `NdOfferClient.delete`, then `redirect:/mandates/{mandateId}#matches-title?offer=deleted` (the match context gives the mandate id; otherwise `/`); a 409/403/404 → `changed`.
Every action is a form post; the confirmations are `GET /offers/{id}?withdraw=1` / `?delete=1`, rendered server-side. The controller's `render` sets the header and the offer view; no template computes an action.

- [ ] **Step 4: Run the tests and make them pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferControllerTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferControllerTest.kt
git commit -m "feat(npc): add the offer page and its actions"
```

---

### Task 6: The offer templates, styles and script

**Files:**
- Create: `modules/ndopify-partner-central/src/main/resources/templates/offer/new.html`
- Create: `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html`
- Create: `modules/ndopify-partner-central/src/main/assets/css/offers.css`
- Create: `modules/ndopify-partner-central/src/main/assets/js/offer.js`
- Modify: `modules/ndopify-partner-central/build-assets.mjs`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs` (the module's shared page-script test, plus the fixtures)

**Interfaces:**
- Consumes: Tasks 4–5's model attributes (`form`, `errors`, `locked`, `offer`, `matchId`, `rental`, `documents`, `currency`, `flashText`, `flashStyle`, `confirm`).
- Produces: the served pages, the bundle entries.

- [ ] **Step 1: Write the failing template tests**

Real Thymeleaf (`SpringTemplateEngine` + `ClassLoaderTemplateResolver`), the `VisitTemplateTest` / `MandateContractTemplateTest` pattern. Test names:
```kotlin
fun `the rental form renders its terms, its documents and both actions`()
fun `the sale form renders the price and arrhes only`()
fun `the form renders a linked error summary and each field's message`()
fun `the form's locked view names why and links the open offer`()
fun `the draft page renders Modifier, Envoyer and Supprimer`()
fun `the open page renders Retirer`()
fun `the ended page renders its reason and a new offer`()
fun `the accepted page renders no action`()
fun `every amount and date uses the tenant format`()
```
Each test asserts on the rendered HTML (the prototype's copy and classes) and writes a `ScriptFixtures.write` fixture for the page-script test.

- [ ] **Step 2: Run the tests and watch them fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferTemplateTest`
Expected: FAIL — the templates are missing.

- [ ] **Step 3: Port the approved prototype into the production templates**

Use `fragments/head :: head(...)` and `fragments/site-header :: header(...)`; keep the prototype's markup, classes and copy. The form:
- `th:action="@{/offers/new(match-id=${matchId})}"` (create) or `@{/offers/{id}/edit(id=${offer.id})}` (edit); `method="post"`.
- The rental/sale terms from the controller (`rental`), never both; the listing's figures in the inputs.
- The comment with its counter; the search mandate's documents as a native `<select multiple name="documentIds">` (or checkbox rows), type and title as the option text, `OfferRules.MAX_DOCUMENTS` in the hint; the JS enhances it into the prototype's rows.
- The linked error summary above the form (each error an anchor to its field), the field messages, `aria-invalid`, the answers kept.
- The actions: `Annuler` (back to the match), `Enregistrer le brouillon` (`name="action" value="draft"`), `Envoyer à mon client` (`value="send"`).

The offer page:
- The header (the offer number, the type and status tags), the sheet (property, buyer, terms, documents, comment), the state panel, the dates, the confirmations.
- The actions as forms/links: `Modifier` (`/offers/{id}/edit`), `Envoyer` (`POST /offers/{id}/send`), `Supprimer` (`?delete=1` then the form), `Retirer` (`?withdraw=1` then the form), `Faire une nouvelle offre` (`/offers/new?match-id=`) only when `offer.actions.reoffer`.
- No *Accepter*: the customer's answer is the e-signature portal's.

CSS: copy the prototype's `offers.css` (tokens and aliases only) to `src/main/assets/css/offers.css`; add `"offers"` to the CSS list in `build-assets.mjs`, last (after `ownership`). The match line's `.match__offer` has no top border, its line is `nowrap`, and its link keeps `.mandate-card__listing a`'s weight and target height; there is no periodicity span. JS: a new `src/main/assets/js/offer.js` gated on `data-page` `offer-new` / `offer-show`, for the comment counter, the document picker enhancement, the confirmation toggles, the error-summary focus and the submit labels; add `"offer"` to the JS list after `offer-property`. The no-JS markup is complete: the picker is native, the confirmations are server-rendered.

- [ ] **Step 4: Run the template and page-script tests**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferTemplateTest`
Then run the page-script test (it needs the built bundle): `mvn test` (runs surefire, then `page-script-tests`).
Expected: PASS, and `node --test src/test/js/page-scripts.test.mjs` finds no page error on the offer fixtures.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/offer \
        modules/ndopify-partner-central/src/main/assets/css/offers.css \
        modules/ndopify-partner-central/src/main/assets/js/offer.js \
        modules/ndopify-partner-central/build-assets.mjs \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt \
        modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs
git commit -m "feat(npc): serve the offer form and page"
```

---

### Task 7: The mandate page's *Offres* section, the compact match line and the *Faire une offre* action

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/SearchStatsView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingStatsView.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Modify: `modules/ndopify-partner-central/CLAUDE.md`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/SearchStatsViewTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingStatsViewTest.kt`

**Interfaces:**
- Consumes: Task 1's `NdOfferClient.search` and `searchByListing`, Task 3's `MatchView.offer`, `OfferViews.section` and `OfferViews.toFollow`.
- Produces: the `offersSection` model attribute, the match card's `match.offer`, the `?offer=deleted` confirmation, and the activity lines' offers count: `SearchStatsView(offers: Int? = null)` (label `"… · N offres"` when > 0) and `ListingStatsView(offers: Int? = null)` (label `"… · N offres"` when > 0, `"… · Aucune offre"` at 0).

- [ ] **Step 1: Write the failing tests**

`MandateControllerTest`:
```kotlin
fun `reads the offers of every accepted match`()            // one search per ACCEPTED match
fun `shows the open offer over a closed one on the match card`()
fun `lists the mandate's offers newest first in the section`()
fun `marks the section unavailable when an offer read fails`()
fun `shows the empty section when the mandate has no offer`()
fun `does not read offers for a non-search mandate`()
fun `includes the search's offers to follow in the activity line`()
fun `includes the listing's offers to follow in the activity line`()
```
`SearchStatsViewTest`:
```kotlin
fun `adds the offers to follow to the label`()
fun `leaves the offers segment out at zero`()
```
`ListingStatsViewTest`:
```kotlin
fun `adds the offers to follow to the label`()
fun `shows Aucune offre at zero`()
```
`MandateTemplateTest`:
```kotlin
fun `renders the Offres section above Biens correspondants`()
fun `renders the compact match offer line with its link and badge`()
fun `puts the offer line in a grey box like the visit detail`()
fun `puts Faire une offre at the right of the offer line inside the box`()
fun `puts Faire une offre at the right of Aucune offre when there is no offer`()
fun `shows Aucune offre in the box when there is no offer`()
fun `hides Faire une offre on a match with an open offer`()
fun `renders the empty and unavailable offer states`()
fun `adds the offers segment to the search and listing activity lines`()
fun `no longer renders Fermer le mandat but keeps Annuler le mandat`()
fun `confirms a deleted draft from the offer flash`()
```

- [ ] **Step 2: Run the tests and watch them fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateControllerTest,MandateTemplateTest`
Expected: FAIL — the section and the model attribute are missing.

- [ ] **Step 3: Implement the page integration**

In `MandateController.render`, after the matches are read and the listings loaded, read the offers of every `ACCEPTED` match in the page's `parallel` pattern (`lookup("offers of match ${it.id}") { offerClient.search(it.id) }`); a failed read makes the map entry missing and the section unavailable, without hiding the matches. Pass the map to `MatchViews.section` and build `OfferViews.section(...)` into `offersSection` (null for a non-search mandate). The match card puts its offer information in a grey box like the visit detail: the link (`/offers/{id}?match-id={matchId}`) labelled *Offre* (the number is its visually hidden name) and the status badge, or *Aucune offre* when the match has none; no price. `Faire une offre` is a `btn--secondary btn--compact` link at the right of that line, inside the box, shown when the match can take one (`match.offer == null || !open`), hidden while an offer is open. The *Offres* section sits before the `matches-title` section, keeps the offers to follow — open and accepted, never a rejected, expired or withdrawn one — with its own empty (*Aucune offre à suivre…*, shown when only excluded offers exist) and unavailable states; each row links `/offers/{id}?match-id={matchId}`. Remove the *Fermer le mandat* link from the end block; keep the cancel form and the `?end=close` redirect; remove the now-unused `MandateView.closable` and its assignment. The mandate page words `?offer=deleted` as a short success flash. Add the offers to follow to the mandate page's activity lines: `SearchStatsView` gains an optional `offers`, and its `of(mandate, matches, visits, offers)` passes `OfferViews.toFollow(...)` from the offers it read; `ListingStatsView` gains an optional `offers`, and the listing mandate page's line passes `OfferViews.toFollow(offerClient.searchByListing(listing.id))` (a failed read leaves the segment out). The home card's `SearchStatsView.of(mandate, stats)` and the listing page's `ListingStatsView.of(stats)` pass null, so their lines keep their current segments. The search line leaves the segment out at zero; the listing line reads *Aucune offre* at zero. Update `modules/ndopify-partner-central/CLAUDE.md` with the offer pages, the *Offres* section, the compact line, the activity lines' offers count, the removed close link and the new bundle entries (DOC-3).

- [ ] **Step 4: Run the tests and make them pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateControllerTest,MandateTemplateTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateView.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/SearchStatsView.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingStatsView.kt \
        modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
        modules/ndopify-partner-central/CLAUDE.md \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/SearchStatsViewTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingStatsViewTest.kt
git commit -m "feat(npc): show the mandate's offers and the Faire une offre action"
```

---

### Task 8: Verification

- [ ] **Step 1: Run the module's verification**

```bash
cd modules/ndopify-partner-central && mvn verify
```
Expected: ktlint clean, unit + template tests pass, JaCoCo gate met, the page-script test passes after surefire.

- [ ] **Step 2: Walk the no-JavaScript flow**

With the module running (`mvn spring-boot:run`), open `mandate.html` for a signed search: *Faire une offre* opens the form; save a draft; edit it; send it; open the offer page; withdraw a second open offer; delete a draft; reach the *Offres* section and the compact match line. Then disable JavaScript and repeat the create, edit, send, withdraw and delete paths. No page may need the script.

- [ ] **Step 3: Check the formatting and the prototype parity**

Every amount and date follows the tenant's format; the offer page matches the approved prototype; the only deviations are the document picker (ids, not free text) and the bare-URL reoffer, both named in the PR.

- [ ] **Step 4: Commit any test-only follow-up, then report**

The PR body carries the Definition of Done of the web and coding rule sets, the deviations, and the story's `Refs #486`.
