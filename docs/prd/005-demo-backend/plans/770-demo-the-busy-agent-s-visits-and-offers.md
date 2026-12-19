# demo: the busy agent's visits and offers — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#770](https://github.com/wutsi/ndopify-mono/issues/770) · **Epic:** #766 ·
**PRD:** [PRD-005 — Demo backend](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/005-demo-backend/README.md) · **UI:** no

**Goal:** Give the busy agent (`busy-agent`, `1003`) a confirmed visit to come and a draft offer, both on the one
interested match of its rental search (`6001`, on the other agent's listing `5101`). Partner Central, unchanged, then
shows them on the Espace agent, on mandate `3003`, on `/visits/8001` and on `/offers/9001`.

**Architecture:** The world gets a new component, `DemoVisitsAndOffers`, built from `DemoWorld`, `DemoMandates` and
`DemoListings`. It holds visit `8001` and offer `9001`. Two new `@RestController`s mirror the server's `/v1/visits` and
`/v1/offers`. Their access checks copy the server's `VisitAccessService`, `VisitEndpoints` and `OfferAccessService`,
and reuse `MandateAccess` for the mandate checks. `GET /v1/visits`, `/v1/visits/co-brokerage`, `/v1/offers` and
`/v1/offers/home` move out of `HomeSearchEndpoints`. `GET /v1/mandates/stats` gets `3003`'s visit and offer counts.

**Tech Stack:** Kotlin, Spring Boot web MVC (already in the module), `ndopify-dto`, JUnit 5 + `kotlin.test`,
`TestRestTemplate` through `DemoTest`.

**Spec:** the story body of #770 (acceptance criteria `AC1`–`AC8`, the owner's answers Q1–Q6, assumptions) and
PRD-005 §5–§9. The module rules are in
[`modules/ndopify-demo/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-demo/AGENTS.md).
The base is #769's plan,
[769-demo-the-busy-agent-s-listings-and-matches.md](769-demo-the-busy-agent-s-listings-and-matches.md), and its merged
code (`DemoListings`, `ListingAccess`, `MatchEndpoints`). **Start only once #769 is merged**: this plan reads its
constants (`DemoListings.ACCEPTED_MATCH`, `OTHER_AGENT_ID`, `DemoMandates.TENANT_CUSTOMER`, `APPROVED_RENTAL`).

## Global Constraints

- `demo` only. No change to `ndopify-dto`, `ndopify-server` (its `routes.txt` included), a web app or
  `docs/prototype/` (`YAGNI-1`, `API-3`). Payloads and search parameters are the real DTO classes (`Visit`,
  `VisitSummary`, `CoBrokerageVisitSummary`, `SearchVisitRequest`, `Offer`, `OfferSummary`, `SearchOfferRequest`,
  `SearchAgentOffersResponse`, `UpdateOfferRequest`, `SendOfferRequest`, `CancelVisitRequest`). Never redeclare a wire
  type or a query parameter name (`DRY-4`, `API-2`).
- **Add, never change.** Every entity of #767, #768 and #769 keeps its id, fields and dates: their tests pass unchanged,
  except the assertions that pinned an empty answer this story fills (`HomeSearchEndpointsTest` for the busy agent's
  visits and offers, `MandatePageReadsTest`/`MandateEndpointsTest` for `3003`'s stats). Change those assertions, never
  the world (`DRY-1`).
- **Fixed values, each in one constant** (`DRY-1`):
  - visit `8001`: match `6001`, mandate `3003`, listing `5101`, agent `1003`, customer `2003`, `CONFIRMED`, `ON_SITE`,
    `visitFee` = `3003`'s contract visit fee (`Money(5_000, "XAF")`, read from `DemoMandates`, not copied), `note`
    "Je suis disponible en matinée." (or similar French), `requestedAt` = the slot, `createdAt` = 3 days before the start,
    `scheduledAt` = the start's date in `Africa/Douala` plus 2 days, at 10:00 there, `version` 1;
  - offer `9001`: mandate `3003`, match `6001`, listing `5101`, `DRAFT`, `listingType` `RENTAL`, `price` =
    `5101`'s rent (`Money(240_000, "XAF")`, read from `DemoListings`), `leaseTerm` 12, `advanceRent` 3,
    `securityDeposit` 2, `earnestMoney` null, a short French `comment`, no `documentIds` and no `documents` (Q6),
    `customerName` "Marc Locataire (démo)" (from customer `2003`), `sellerName` a synthetic "(démo)" name held on the
    offer only, `sellerAgentId` `1004`, `buyerAgentId` `1003`, `number` `OFF-<start year>-000001`, `createdAt` 1 day
    before the start, `modifiedAt` 3 hours before it, `version` 1, every sent/answered date null, no signature.
- **Dates through `DemoWorld`**, never a fixed date. Add `fun daysFromNowAt(days: Long, time: LocalTime, zone: ZoneId):
  Date` to `DemoWorld` for the visit slot, with `zone` the demo tenant's time zone (`DemoTenant`, `Africa/Douala`),
  never a literal.
- **Synthetic data** (`PRIV-19`): "(démo)" names, French text. The seller name lives on the offer only. Never add a
  customer to `3101` (#769's anti-sautage rule): no `GET /v1/customers` answer may grow from this story.
- **States are the server's.** A CONFIRMED visit on an ACCEPTED match of an APPROVED SEARCH mandate. A DRAFT offer on
  an ACCEPTED match with a PUBLISHED listing, terms inside `OfferService.validateTerms` (lease 1–12, its advance and
  deposit bounds: read them and stay inside). One open offer per mandate and listing. The draft never carries a
  `sentAt`, `deadline` or signature.
- **Access mirrors the server** (`AUTH-2`, `AUTH-3`). No persona is an admin, so no admin bypass is copied (`YAGNI-1`):
  - `GET /v1/visits` binds `SearchVisitRequest`: any `agent-id` other than the persona's own → `403 VISIT_ACCESS_DENIED`.
    The search is then restricted to the persona's agent id, and filters on `mandate-id`, `match-id`, `listing-id`,
    `status`, `ended-from` (EXPIRED and COMPLETED only, as the DTO says), `offset`/`limit`. Newest first.
  - `GET /v1/visits/{id}`: `404 VISIT_NOT_FOUND`, then its agent only (`403 VISIT_ACCESS_DENIED`). The agent's read
    carries no `code`, no `address`, no `latitude`/`longitude` (`VisitEndpoints.get`: the customer only).
  - `GET /v1/visits/co-brokerage`: without `listing-id`, the visits other agents organize on the persona's listings:
    none in the world (Q4), so an empty list. With `listing-id`: blank or ≤ 0 → `400 HTTP_INVALID_PARAMETER`, unknown
    → `404 LISTING_NOT_FOUND`, not the persona's listing → `403 VISIT_ACCESS_DENIED`, else empty.
  - `POST /v1/visits/{id}/cancel` (binds `CancelVisitRequest`): `404 VISIT_NOT_FOUND`, then the mandate's agent only
    (`MandateAccess.ownMandate` → `403 MANDATE_ACCESS_DENIED`), then an empty `200` that changes nothing.
  - `GET /v1/offers` binds `SearchOfferRequest`: neither `mandate-id` nor `listing-mandate-id` → `400
    HTTP_MISSING_PARAMETER` (`mandate-id`); both → `400 HTTP_MISSING_PARAMETER` (`listing-mandate-id`), as
    `OfferEndpoints.search` orders them. `mandate-id` → `MandateAccess.readMandate`, then its offers newest first.
    `listing-mandate-id` → the listing mandate's agent only, then the offers it received: none (Q4). Copy the server's
    refusal of a SEARCH mandate there.
  - `GET /v1/offers/home`: no `agent-id` → `400 HTTP_MISSING_PARAMETER`; another agent's id → `403
    MANDATE_ACCESS_DENIED`; else `sent` = the persona's offers in `OfferStatuses.HOME_SENT` (the draft for the busy
    agent), `received` = empty.
  - `GET /v1/offers/{id}`: `404 OFFER_NOT_FOUND`, then its search agent only (`403 MANDATE_ACCESS_DENIED`; a DRAFT is
    the search agent's alone, so the listing agent `1004` would be refused too).
  - `POST /v1/offers/{id}` (update), `POST /v1/offers/{id}/send`, `DELETE /v1/offers/{id}`: `404 OFFER_NOT_FOUND`, then
    `MandateAccess.ownMandate` (`403 MANDATE_ACCESS_DENIED`), then success that changes nothing: `200` for update and
    send, `204` for delete, as the server answers. Do not copy the 409s: the world never moves (as #769's match
    actions).
  - Every new route requires the demo token: none joins `DemoAuthenticationFilter`'s public lists (`AUTH-1`).
- **Writes not in scope stay `501`** (Q3, `YAGNI-1`): `POST /v1/visits`, `/{id}/schedule`, `/check-in`, `/no-show`,
  `/check-out`, `/feedback`, `POST /v1/matches/{id}/visits`, `POST /v1/offers`, `/{id}/withdraw`, `/forward`,
  `/transmit`, `/close`, `/fall-through`, `/relay-refusal`, and every `/v1/offers/links/...` and `/signatures/...` route
  (#771's).
- **The search's counts are the server's.** `GET /v1/mandates/stats` for `3003` adds what `MandateStatsService`
  computes: `upcomingVisits` (REQUESTED, CONFIRMED, CHECKED_IN still in their window: 1) and `offers` (every offer of
  the mandate: 1); `completedVisits` stays 0. Compute them from `DemoVisitsAndOffers`, not as literals.
- Every route the mock serves under `/v1/` is a server route (`ServerRouteParityTest`). Every one this plan adds is in
  `modules/ndopify-server/src/test/resources/openapi/routes.txt` today.
- Tests use `kotlin.test`, extend `DemoTest`, mirror the main package, are named after the behaviour, and each
  criterion's test name starts with its label (`AC3 - …`) (`TDD-2`, `TDD-3`, `TDD-7`, `TDD-8`).
- KDoc on each new class says what it serves and its non-obvious rule (who reads, why the agent's visit read has no code
  or address, why the seller name has no customer). `README.md` (badges kept, targeted edit) describes the new states.
  `AGENTS.md` does not change (`DOC-3`, `DOC-7`).
- `SOC-1`: one controller per server resource (`VisitEndpoints`, `OfferEndpoints` in the demo's `endpoint` package);
  the world data stays in `world/`; the visit and offer checks in a `VisitOfferAccess` beside `MandateAccess`, reusing
  it and never copying its rules (`DRY-1`).

## Review Focus

- **The visit code and address.** `GET /v1/visits/8001` as the busy agent must carry `code == null`, `address == null`
  and no position: the server gives them to the customer only, and no persona is the customer. Pinned in Task 2.
- **The draft reaching the listing agent.** The server hides a DRAFT from the listing's agent. No persona is `1004`,
  but `VisitOfferAccess` must read the offer through its search mandate's agent only, never through `sellerAgentId`.
- **A search that trusts `agent-id`.** `GET /v1/visits?agent-id=1003` and `GET /v1/offers/home?agent-id=1003` sent by
  `new-agent` must be `403`, never the busy agent's data; without `agent-id`, `new-agent`'s visit search is its own
  (empty). Pinned in Tasks 2 and 3.
- **A slot that slips into the check-in window.** The visit is at 10:00 two days after the start, so the visit page
  never offers check-in during a demo. A test asserts the slot is more than 24 h after the start and at 10:00 in
  `Africa/Douala`, whatever the start's hour.
- **The card on *Suivi des correspondances*.** `MatchViews` groups `6001` from the visit it reads through
  `NdVisitClient.searchByMatches` / the mandate's visit search and the offer from `NdOfferClient.search(3003)`. Both
  reads must answer for the busy agent, or the card silently falls back to #769's state. Pinned in Task 4.

---

### Task 1: The visit and the draft in the world

**Files:**
- Modify: `modules/ndopify-demo/src/main/kotlin/com/wutsi/ndopify/demo/world/DemoWorld.kt` — add `daysFromNowAt`
- Create: `modules/ndopify-demo/src/main/kotlin/com/wutsi/ndopify/demo/world/DemoVisitsAndOffers.kt`
- Test: `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/world/DemoVisitsAndOffersTest.kt`,
  `.../demo/world/DemoWorldTest.kt` (create it if absent)

**Interfaces:**
- Consumes: `DemoWorld`, `DemoTenant` (its time zone), `DemoMandates` (`APPROVED_RENTAL`, `TENANT_CUSTOMER`, the rental
  contract's `visitFee`, `customers`), `DemoListings` (`ACCEPTED_MATCH`, `OTHER_AGENT_ID`, `listing(5101)`), `Personas`.
- Produces: `@Component class DemoVisitsAndOffers(world, tenant, mandates, listings)` with
  `companion object { const val UPCOMING_VISIT = 8001L; const val DRAFT_OFFER = 9001L }`,
  `val visits: List<Visit>`, `val offers: List<Offer>`, `fun visit(id: Long): Visit?`, `fun offer(id: Long): Offer?`,
  `fun summary(visit: Visit): VisitSummary`, `fun summary(offer: Offer): OfferSummary` (the same-named fields).

- [ ] **Step 1: Write the failing tests**
  - `DemoWorldTest` `"daysFromNowAt sets the tenant's local time, days after the start"`: with a fixed clock at
    `2026-12-18T22:30:00Z`, `daysFromNowAt(2, 10:00, Africa/Douala)` is `2026-12-20T09:00:00Z`.
  - `DemoVisitsAndOffersTest` `"AC8 - the visit is confirmed, on site, two days ahead at 10:00"`: `8001` is
    `CONFIRMED`, `ON_SITE`, on `6001`/`3003`/`5101`, agent `1003`, customer `2003`. Its `scheduledAt` is more than
    24 h after `startedAt` and reads 10:00 in `Africa/Douala`. `createdAt` and `requestedAt` ≤ the slot, `createdAt`
    before the start. `visitFee` equals the rental contract's visit fee. `code`, `address`, `latitude`, `longitude`
    are null.
  - `"AC8 - the draft is a rental offer the server would accept"`: `9001` is `DRAFT`, `RENTAL`, on `6001` (ACCEPTED)
    and `5101` (PUBLISHED), price equals `5101`'s price, `leaseTerm` 12, `advanceRent` 3, `securityDeposit` 2, no
    document, no signature, `sentAt` and `deadline` null, `createdAt` and `modifiedAt` before the start, `number`
    matches `^OFF-\d{4}-\d{6}$` with the start's year, `customerName` "Marc Locataire (démo)", `sellerName` ends with
    "(démo)".
  - `"AC8 - nothing of #768 and #769 changed"`: `DemoMandates.customers` ids are still `2001`–`2004` (no customer for
    `3101`), and `DemoListings.matches` still has six entries with their #769 statuses.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='DemoWorldTest,DemoVisitsAndOffersTest' -Dsurefire.failIfNoSpecifiedTests=false` — FAIL.
- [ ] **Step 3:** Implement `DemoWorld.daysFromNowAt` and `DemoVisitsAndOffers` with the Global Constraints' values.
- [ ] **Step 4:** Run the same command — PASS.
- [ ] **Step 5:** Commit: `feat(demo): add the busy agent's upcoming visit and draft offer`.

### Task 2: The visit routes

**Files:**
- Create: `.../demo/endpoint/VisitOfferAccess.kt`, `.../demo/endpoint/VisitEndpoints.kt` (`/v1/visits`)
- Modify: `.../demo/endpoint/HomeSearchEndpoints.kt` — remove `GET /v1/visits` and `/v1/visits/co-brokerage`; update
  its KDoc
- Test: `.../demo/endpoint/VisitEndpointsTest.kt`, `HomeSearchEndpointsTest`

**Interfaces:**
- Consumes: `DemoVisitsAndOffers`, `MandateAccess` (`agentId()`, `ownMandate`), `DemoListings.listing`.
- Produces: `class VisitOfferAccess(current, mandates: MandateAccess, world: DemoVisitsAndOffers, listings: DemoListings)`
  with `fun readVisit(id: Long): Visit`, `fun ownVisit(id: Long): Visit` (for cancel), `fun restrict(request:
  SearchVisitRequest): SearchVisitRequest`, `fun ownListing(listingId: Long)`, and Task 3's `readOffer(id)`,
  `ownOffer(id)`. Exceptions are the module's `NotFoundException`, `AccessDeniedException`, `BadRequestException`;
  no new advice.

- [ ] **Step 1: Write the failing tests** (`VisitEndpointsTest`, query strings copied from `NdVisitClient`, the
  client method named in a comment)
  - `"AC1 - the Espace agent's visits"`: as `busy-agent`, the `search(1003, VisitRules.HOME, limit, endedFrom)` query
    (copy `VisitRules.HOME` and `HomeController.VISITS_LIMIT`) → `[8001]`, CONFIRMED, ON_SITE.
  - `"AC2 - the search's visits"`: the `search(1003, VisitRules.COUNTED, mandateId = 3003)` query and the
    `searchByMatches(1003, VisitRules.OPEN, [6001])` query → `[8001]`.
  - `"AC3 - the visit page's read"`: `GET /v1/visits/8001` → the visit with `visitFee` 5 000 XAF, `code`, `address`,
    `latitude`, `longitude` null.
  - `"AC5 - cancelling answers success and changes nothing"`: `POST /v1/visits/8001/cancel` with a
    `CancelVisitRequest` → `200`; `GET /v1/visits/8001` is still CONFIRMED.
  - `"AC7 - only its agent reads or cancels the visit"`: as `new-agent`, `GET /v1/visits/8001` → `403
    VISIT_ACCESS_DENIED`; `POST /8001/cancel` → `403 MANDATE_ACCESS_DENIED`; `?agent-id=1003` → `403
    VISIT_ACCESS_DENIED`; `?agent-id=1001` and no `agent-id` → empty. `GET /v1/visits/9` → `404 VISIT_NOT_FOUND`.
    Without a token → `401`. `POST /v1/visits/8001/check-in` → `501`.
  - `"AC7 - the co-brokerage visits are the caller's listings' only"`: as `busy-agent`, `GET /v1/visits/co-brokerage`
    and `?listing-id=5004` → empty; `?listing-id=5101` → `403 VISIT_ACCESS_DENIED`; `?listing-id=9` → `404
    LISTING_NOT_FOUND`; `?listing-id=0` → `400 HTTP_INVALID_PARAMETER`.
  - `HomeSearchEndpointsTest`: keep the `new-agent` empty-home test passing for `/v1/visits` and
    `/v1/visits/co-brokerage` (now served by `VisitEndpoints`).
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='VisitEndpointsTest,HomeSearchEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false` — FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the same command — PASS.
- [ ] **Step 5:** Commit: `feat(demo): serve the busy agent's visit`.

### Task 3: The offer routes and the search's counts

**Files:**
- Modify: `.../demo/endpoint/VisitOfferAccess.kt` — `readOffer`, `ownOffer`
- Create: `.../demo/endpoint/OfferEndpoints.kt` (`/v1/offers`)
- Modify: `.../demo/endpoint/HomeSearchEndpoints.kt` — remove `GET /v1/offers` and `/v1/offers/home` (the class goes
  if nothing is left in it; then delete its test's moved cases into the new tests)
- Modify: `.../demo/endpoint/MandateEndpoints.kt` — `stats` adds `upcomingVisits` and `offers` from
  `DemoVisitsAndOffers`
- Test: `.../demo/endpoint/OfferEndpointsTest.kt`, `MandateEndpointsTest`, `HomeSearchEndpointsTest`

**Interfaces:**
- Consumes: Task 1's `DemoVisitsAndOffers`, Task 2's `VisitOfferAccess`, `MandateAccess.readMandate`/`ownMandate`.
- Produces: `GET /v1/offers` → `SearchOfferResponse`, `/home` → `SearchAgentOffersResponse`, `/{id}` →
  `GetOfferResponse`, `POST /{id}` (binds `UpdateOfferRequest`) and `/{id}/send` (binds `SendOfferRequest`) → empty
  `200`, `DELETE /{id}` → `204`.

- [ ] **Step 1: Write the failing tests** (query strings copied from `NdOfferClient`)
  - `"AC1 - the Espace agent's offers"`: as `busy-agent`, `GET /v1/offers/home?agent-id=1003` → `sent == [9001]`
    (DRAFT), `received` empty.
  - `"AC2 - the search's offers thread"`: `GET /v1/offers?mandate-id=3003&limit=100` → `[9001]`;
    `?listing-mandate-id=3004&limit=100` → empty (Q4).
  - `"AC4 - the draft's page read"`: `GET /v1/offers/9001` → DRAFT, RENTAL, 240 000 XAF, 12/3/2, no documents,
    `sellerAgentId` 1004, `buyerAgentId` 1003.
  - `"AC5 - the draft's actions answer success and change nothing"`: `POST /v1/offers/9001` with an
    `UpdateOfferRequest` (version 1) → `200`; `POST /9001/send` with `SendOfferRequest(version = 1)` → `200`;
    `DELETE /9001` → `204`; `GET /9001` is still DRAFT, version 1.
  - `"AC7 - only its search agent reads or acts on the draft"`: as `new-agent`, `GET /9001`, `POST /9001`,
    `/9001/send`, `DELETE /9001` → `403 MANDATE_ACCESS_DENIED`; `?mandate-id=3003` → `403 MANDATE_ACCESS_DENIED`;
    `/home?agent-id=1003` → `403 MANDATE_ACCESS_DENIED`; `/home?agent-id=1001` → empty; `/home` without `agent-id`,
    `/v1/offers` with neither id, and with both → `400 HTTP_MISSING_PARAMETER`. `GET /v1/offers/9` → `404
    OFFER_NOT_FOUND`. As `busy-agent`, `POST /v1/offers` and `/9001/withdraw` → `501`.
  - `MandateEndpointsTest` `"AC1 - the search's activity counts the visit and the draft"`:
    `GET /v1/mandates/stats?mandate-id=3003` → `upcomingVisits == 1`, `completedVisits == 0`, `offers == 1`, and
    #769's `properties`/`interested` unchanged. Every other mandate's counts stay 0.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='OfferEndpointsTest,MandateEndpointsTest,HomeSearchEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false` — FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the same command — PASS.
- [ ] **Step 5:** Commit: `feat(demo): serve the busy agent's draft offer`.

### Task 4: Every read of the pages answers

**Files:**
- Modify: `.../demo/endpoint/MandatePageReadsTest.kt` (and #769's Espace agent reads test, wherever it lives)
- Create: `.../demo/endpoint/VisitOfferPageReadsTest.kt`

- [ ] **Step 1: Write the tests.** Copy each query from its Partner Central client and name the client and controller
  method in a comment.
  - `"AC6 - every read of the Espace agent answers"`: every query `HomeController.show` sends for `1003`, including
    `offerClient.home`, `listingClient.searchByIds` of the offers' and the visits' listings (`5101`),
    `customerClient.search([2003])`, `VisitAgents.ofVisits`' `GET /v1/agents/1004`, and `visitClient.coBrokerage()` →
    none `501`, and the visits and offers non-empty.
  - `"AC6 - every read of the rental search's page answers"`: for `3003`, `MandateController.render`'s reads
    (`offerClient.search`, `visitClient.search(COUNTED, mandateId)`, the match reads of #769) and
    `MandateVisitController`'s (`matchClient.search(ACCEPTED)`, `searchByMatches(OPEN)`, `listingClient.searchByIds`)
    → none `501`.
  - `"AC6 - every read of the visit page answers"`: `VisitController.show`'s reads for `8001`: the visit,
    `listingClient.get(5101)`, `images(5101)`, `agentClient.get(1004)`, `customerClient.get(2003)`, the location names
    → none `501`.
  - `"AC6 - every read of the draft's page and edit page answers"`: `OfferController`'s show and edit reads for `9001`:
    the offer, `mandateClient.get(3003)`, `matchClient.get(6001)`, `listingClient.get(5101)`,
    `documentClient.search(3003)` (Q6: answers, empty), `customerClient.get(2003)`, the location names,
    `agentClient.get(1004)` → none `501`.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='MandatePageReadsTest,VisitOfferPageReadsTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Fix any `501` by serving the read in its controller, never by loosening the test.
- [ ] **Step 3:** Commit: `test(demo): replay the visit and offer pages' reads`.

### Task 5: The README, and a run in the browser

**Files:**
- Modify: `modules/ndopify-demo/README.md` — the `busy-agent` row adds "an upcoming visit and a draft offer on its
  interested match". Targeted edit, badge lines kept.

- [ ] **Step 1:** Run `mvn -pl modules/ndopify-demo -am verify`: ktlint, every test (`ServerRouteParityTest` and
  `DemoIsolationTest` included) and the coverage gate — PASS.
- [ ] **Step 2:** Run `modules/ndopify-demo/demo.sh partner-central` and open the `busy-agent` link. Walk through the
  Espace agent, mandate `3003`, `/visits/8001` (cancel it), `/offers/9001` and its edit page (save, send, delete). The
  terminal must show no `not-implemented` line. This is the developer's own check, not QA (PRD-005 §9 #12). Fix what
  it shows before the PR.
- [ ] **Step 3:** Commit: `docs(demo): describe the busy agent's visit and draft offer`.

---

## QA

The demo is never deployed: these checks run on a local checkout, on the story's branch before the merge (PRD-005
§9 #12) or on `main` after it, with `modules/ndopify-demo/demo.sh partner-central`. Every script starts the demo
itself, so a restart resets the world and no script depends on another's run.

```yaml
- ac: AC1
  type: manual
  title: The Espace agent shows the upcoming visit and the draft offer
  as: the busy-agent persona
  start: "web: http://localhost:8081/, signed in as busy-agent through a fresh demo.sh run"
  steps:
    - Read the visits block
    - Read the offers block
    - Scroll to "Mes mandats" and read the rental search's card
  expect:
    - One visit is tagged "Confirmée" and "Sur place", two days ahead at 10:00, with the date in the tenant's format
    - The visit names "Marc Locataire (démo)" and the listing "Appartement meublé de 2 chambres près du Palais à Bonanjo"
    - Among the sent offers, one is a "Brouillon" for "Marc Locataire (démo)" on that listing, its rent ending in "FCFA"
    - The rental search's card reads "… 1 intéressé · 1 visite · 1 offre"
    - The script's terminal shows no "not-implemented" line

- ac: AC2
  type: manual
  title: The rental search shows the visit and the draft on its interested match
  as: the busy-agent persona
  start: "web: http://localhost:8081/mandates/3003, signed in as busy-agent through a fresh demo.sh run"
  steps:
    - Scroll to "Suivi des correspondances"
    - Scroll to the offers thread
  expect:
    - Five cards are shown
    - The "Intéressé" card, on Jean Collègue (démo)'s listing, shows a confirmed visit and a draft offer, under "À faire"
    - The four other cards show the stages they showed before ("Nouveau", "Retenu", "En attente", "Expirée")
    - The offers thread lists one "Brouillon" with its number and its rent ending in "FCFA"
    - The script's terminal shows no "not-implemented" line

- ac: AC3
  type: manual
  title: The visit page shows a confirmed on-site visit without the client's code or address
  as: the busy-agent persona
  start: "web: http://localhost:8081/mandates/3003, signed in as busy-agent through a fresh demo.sh run"
  steps:
    - Open the visit from the "Intéressé" card
  expect:
    - The page reads "Confirmée" and "Sur place", with its date and 10:00 in the tenant's format
    - It shows the visit fee, 5 000 ending in "FCFA"
    - It shows the listing with its photos, Jean Collègue (démo)'s agent card and the client "Marc Locataire (démo)"
    - It shows no visit code and no exact address
    - It offers cancelling, and no check-in, absence or check-out
    - The script's terminal shows no "not-implemented" line

- ac: AC4
  type: manual
  title: The draft offer page and its edit page show the rental terms
  as: the busy-agent persona
  start: "web: http://localhost:8081/mandates/3003, signed in as busy-agent through a fresh demo.sh run"
  steps:
    - Open the draft offer from the offers thread
    - Open its edit page
  expect:
    - The offer page reads "Brouillon", with a number starting "OFF-"
    - It shows the rent 240 000 ending in "FCFA", a 12-month lease, 3 months' advance and 2 months' deposit, and a comment
    - It names the buyer "Marc Locataire (démo)" and announces no document
    - The edit page opens with those terms, and its documents section shows its empty state, not an error
    - The script's terminal shows no "not-implemented" line

- ac: AC5
  type: manual
  title: Cancelling the visit and saving, sending or deleting the draft answer as if they worked and change nothing
  as: the busy-agent persona
  start: "web: http://localhost:8081/mandates/3003, signed in as busy-agent through a fresh demo.sh run"
  steps:
    - Open the visit, cancel it with a reason and confirm
    - Open the draft's edit page, change the comment and save
    - On the draft's page, send it to the client
    - On the draft's page, delete it and confirm
    - Reload mandate 3003
  expect:
    - Each action shows Partner Central's success message for it
    - After the reload, the visit is still "Confirmée" and the draft still "Brouillon", with its first comment
  note: Writes are not kept (PRD-005 §5.5). The e-mails, the buyer's signature link and every later offer step are checked on TEST; the e-signature side is #771.

- ac: AC6
  type: covered
  title: No page of the visit and offer journey hits an unknown route
  note: The mock's own routes, proven by the AC6 page-read replay tests; each manual script above also checks the terminal.

- ac: AC7
  type: covered
  title: Each persona reads and acts only on the visits and offers the server would let it
  note: The mock's own access rule, proven by the AC7 endpoint tests; Partner Central cannot change what the mock answers.

- ac: AC8
  type: covered
  title: The visit and the draft are synthetic, fixed, dated from the start, and #767–#769's entities are unchanged
  note: The world's construction, proven by the AC8 world tests.
```
