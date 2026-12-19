# demo: the busy agent's listings and matches — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#769](https://github.com/wutsi/ndopify-mono/issues/769) · **Epic:** #766 ·
**PRD:** [PRD-005 — Demo backend](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/005-demo-backend/README.md) · **UI:** no

**Goal:** Give the busy agent (`busy-agent`, `1003`) a listing to fix, a published listing and a signed search with a
match at every stage Partner Central shows or counts. Partner Central, unchanged, then shows them on *Mes mandats*,
on the mandate pages of `3002`, `3003` and a new `3004`, and on the listing pages.

**Architecture:** The world gets a new component, `DemoListings`. It holds the listings, their photos, their stats
and co-brokerage shares, the matches of the rental search `3003`, and one other agent held as data
(`Jean Collègue (démo)`, `1004`, never a sign-in persona) with his five published rentals and their mandates.
`DemoMandates` gains one approved rental listing mandate (`3004`), its customer, accepted assignment and signed
contract, all added: no existing entity changes. New `@RestController`s mirror the server's `/v1/listings` and
`/v1/matches`. Their access checks copy the server's `ListingAccessService` and `MatchEndpoints`. The photos are
committed synthetic images that the mock serves under `/demo/images/`. `GET /v1/listings`, `/v1/listings/stats` and
`/v1/matches` move out of `HomeSearchEndpoints`. `GET /v1/mandates/stats` gets the search's real counts.

**Tech Stack:** Kotlin, Spring Boot web MVC (already in the module), `ndopify-dto`, JUnit 5 + `kotlin.test`,
`TestRestTemplate` through `DemoTest`.

**Spec:** the story body of #769 (acceptance criteria `AC1`–`AC8`, the owner's answers Q1–Q5, assumptions) and
PRD-005 §5–§9. The module rules are in
[`modules/ndopify-demo/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-demo/AGENTS.md).
The base is #768's plan,
[768-demo-the-busy-agent-s-assignments-and-mandates.md](768-demo-the-busy-agent-s-assignments-and-mandates.md).

## Global Constraints

- `demo` only. No change to `ndopify-dto`, `ndopify-server` (its `routes.txt` included), a web app or
  `docs/prototype/` (`YAGNI-1`, `API-3`). Payloads and search parameters are the real DTO classes (`SearchListingRequest`,
  `SearchMatchRequest`, `SearchListingStatsRequest`, `SearchListingCoBrokerageRequest`, `SearchListingImageRequest`).
  Never redeclare a wire type or a query parameter name (`DRY-4`, `API-2`).
- **Add, never change.** Every entity of #767 and #768 keeps its id, fields and dates (`PersonasTest`'s and
  `DemoMandatesTest`'s existing tests pass unchanged). The tests of #768 that asserted an empty answer this story fills
  change only where the story says so: *Mes mandats* gains `3004`, and the reads of `3002`/`3003` in
  `MandatePageReadsTest` now answer data. Change those assertions, and never the world, to keep them. Every new entity
  belongs to the busy agent, its new customer, or the other agent (`DRY-1`: one world, one owner per entity).
- **Fixed values, each in one constant** (`DRY-1`):
  - other agent `1004` ("Jean" "Collègue (démo)", `jean.collegue@demo.invalid`, `+237699000008`, `VERIFIED`, Douala);
  - customer `2004` ("Nadine Bailleur (démo)", `+237699000007`), the owner of the new rental;
  - mandate `3004` (LISTING, RENTAL, apartment, Douala/Bonanjo, agent `1003`, `APPROVED`, contract `ctr-3004`,
    accepted assignment `4004`), and the other agent's approved LISTING/RENTAL mandates `3101`–`3105`, which have no
    contract or customer in the world because no persona may read them;
  - listings `5002` (on `3002`, DRAFT sent back), `5004` (on `3004`, PUBLISHED), and `5101`–`5105` (on `3101`–`3105`,
    PUBLISHED, agent `1004`);
  - photos `7001`… (one id per listing photo), pointing at the shared image files;
  - matches on `3003`: `6001` ACCEPTED → `5101`, `6002` ACTIVE → `5102`, `6003` SHORTLISTED → `5103`,
    `6004` PROPOSED → `5004` (the busy agent's own, `coBrokerage = false`), `6005` EXPIRED → `5104`,
    `6006` REJECTED → `5105` (`rejectionReasonCode = PRICE`). Every match on `510x` is `coBrokerage = true`. No
    DISMISSED match (Q2).
- Dates go through `DemoWorld` (`daysAgo`, `hoursAgo`), never a fixed date. A published listing's `publishedAt`,
  a match's `proposedAt`/`answeredAt` and the expired proposal's dates are all before the start.
- **Synthetic data** (`PRIV-19`): "(démo)" last names, `@demo.invalid` e-mails, `+23769900000x` phones, French text.
  Place names only from `DemoLocations` (Akwa, Bonapriso, Bonanjo). The photos are generated pictures with no real
  property, person, plate or text (Task 1). They are committed with a line in the module `README.md` saying they are
  generated.
- **Listing states are the server's** (root `AGENTS.md`, *Listings have no REJECTED status*): `5002` is a `DRAFT`
  with `errorCodes = [LISTING_NOT_ENOUGH_IMAGES, LISTING_OUTSIDE_NEIGHBORHOOD]`, an `errorMessage`, a checklist
  (`sections`) where LOCATION, PROPERTY, AMENITIES, TERMS and REMARKS are `VERIFIED`, and GPS and PHOTOS are
  `TO_VERIFY`, with 2 photos (one `VERIFIED`, one `REJECTED` with an `errorMessage`). A published listing has 5
  `VERIFIED` photos, a `heroImageId`, `title`, `summary`, `description`, `url` (`/douala/<quartier>/listing/<id>/<slug>`),
  `publishedAt`, `verifiedAt` and every section `VERIFIED`. Read the server's `ListingVerifier*` and `ListingService`
  for the `errorMessage` wording and the required sections; copy them, never invent a rule.
- **Access mirrors the server** (`AUTH-2`, `AUTH-3`):
  - `GET /v1/listings/{id}` and `/{id}/images`: a PUBLISHED listing is readable by any signed-in persona, with
    `VERIFIED` images only for anyone but its agent. Any other status is readable by its agent only, and anyone else
    gets `404 LISTING_NOT_FOUND` (`ListingAccessService.ensureCanRead`, `restrict`). The exact location
    (`accessDirections`, `latitude`, `longitude`) is left out for anyone but its agent (`canSeeExactLocation`).
  - `GET /v1/listings`: the persona's own listings, as asked, when `agent-id` is its own agent id; anything else is
    restricted to PUBLISHED, whatever `status` asks (`restrict(SearchListingRequest)`). Then the filters Partner
    Central sends: `id`, `mandate-id`, `agent-id`, `status`, newest first (id descending), `offset`/`limit`, and the
    total the response carries.
  - `GET /v1/listings/stats`: the asked listings' `ListingStats`, its agent's only (`403 HTTP_ACCESS_DENIED`
    otherwise, `404 LISTING_NOT_FOUND` for an unknown id). Check `ListingEndpoints` for the exact rule and copy it.
  - `GET /v1/listings/co-brokerage`: `400 HTTP_MISSING_PARAMETER` without an id, `404 LISTING_NOT_FOUND` when any id
    is unknown, then each listing's read check, then the caller must be an agent (every persona is). It answers each
    listing's mandate share.
  - `GET /v1/matches`: `400 HTTP_MISSING_PARAMETER` (`mandate-id`) without a `mandate-id` or `listing-id`. Each
    `mandate-id` must be readable (`MandateAccess.readMandate`: `404 MANDATE_NOT_FOUND`, `403 MANDATE_ACCESS_DENIED`).
    Each `listing-id` must be readable and the caller's own (`404 LISTING_NOT_FOUND`, then `403 HTTP_ACCESS_DENIED`).
    An empty `status` means ACTIVE. Best score first, then `offset`/`limit`.
  - `GET /v1/matches/{id}`: `404 MATCH_NOT_FOUND` (check the code in `ErrorCode`), then the mandate's read check.
  - `POST /v1/matches/{id}/propose`, `/resend`, `/dismiss`: the same checks with the mandate's agent only
    (`MandateAccess.ownMandate`), then an empty `200` that changes nothing (Q5). Do not copy the server's 409s: the
    world never moves, so the action Partner Central offers is always the one the card shows.
  - `GET /v1/agents/{id}`: the other agent `1004` for any signed-in persona, as the server answers any agent. A
    sign-in persona's agent stays readable only by itself, as #767 left it (`AgentEndpoints`).
  - Every new `/v1/` route requires the demo token: none joins `DemoAuthenticationFilter`'s public lists (`AUTH-1`).
    The one exception is `GET /demo/images/{name}`, which the browser loads without a token (Task 1). It is the only
    route this plan adds to `PUBLIC_GET_PATHS`, and its pattern matches only the committed file names.
- **Writes not in scope stay `501`** (Q5, `YAGNI-1`): `POST /v1/listings`, `POST /v1/listings/{id}`,
  `/{id}/verify`, `/{id}/publish`, `/{id}/images/upload`, `/presign`, `/attach`, `DELETE /v1/listings/images/{id}`,
  `POST /v1/matches/{id}/shortlist`, `POST /v1/matches/propose`, `/{id}/accept`, `/{id}/reject`, `/{id}/visits`.
- **The search's counts are the server's.** `GET /v1/mandates/stats` for `3003` answers what `MandateStatsService`
  computes from the world's matches: `properties` (the matches in its `MATCHED_STATUSES`, copied) and `interested`
  (the ACCEPTED ones, 1). Every other count stays 0 until #770. The other mandates keep their zero records.
- **No not-implemented line on the pages in scope** (AC6): every read the pages of AC1–AC6 make answers. Pinned by
  Task 5's page-read tests.
- Every route the mock serves under `/v1/` is a server route (`ServerRouteParityTest`). Every one this plan adds is in
  `modules/ndopify-server/src/test/resources/openapi/routes.txt` today. `/demo/images/` is skipped by the test's
  `/demo/` filter.
- Tests use `kotlin.test`, extend `DemoTest`, mirror the main package and are named after the behaviour. Each
  criterion's test name starts with its label (`AC4 - …`) (`TDD-2`, `TDD-3`, `TDD-7`, `TDD-8`).
- KDoc on each new class says what it serves and its non-obvious rule (who may read, why a search ignores a filter,
  why the other agent is data). `README.md` (badges kept, targeted edit) and `demo.sh`'s comment describe the new
  states. `AGENTS.md` changes only to add "an agent held as data, never a persona" to *The world*, if the KDoc
  cannot hold it, within its 6,000 B budget (`DOC-3`, `DOC-7`).
- `SOC-1`: one controller per server resource (listings, matches). The world data stays in `world/`, and the access
  checks in the endpoint package, in a `ListingAccess` beside `MandateAccess`. Reuse `MandateAccess` for the mandate
  checks, and never copy them (`DRY-1`).

## Review Focus

- **A leak of the draft.** `GET /v1/listings?agent-id=1003` sent by `new-agent` must answer PUBLISHED listings only,
  never `5002`. `GET /v1/listings/5002` by anyone but the busy agent must answer `404`, not `403`: the server hides that
  the listing exists. Pinned by Task 2's AC7 tests.
- **Photos a stranger should not see.** `GET /v1/listings/5002/images` by another persona is a `404`, and the REJECTED
  photo of a listing never reaches anyone but its agent.
- **The exact location.** `5101`'s `latitude`/`longitude`/`accessDirections` must not reach the busy agent: the
  co-brokerage listing is another agent's.
- **Anti-sautage.** Nothing the busy agent reads about `5101`–`5105` names the other agent's customers. The world
  holds none, so no field can carry one. Do not add a customer to `3101`–`3105`.
- **A match on an unpublished listing.** The matcher only matches PUBLISHED listings: every matched listing is
  PUBLISHED. A test asserts it, so that a later story cannot close `5101` and keep its ACCEPTED match by accident
  (that "stayed" state has its own rule, #731).
- **The listing's *Propositions*.** `MandateController.listingClients` reads `GET /v1/matches?listing-id=5004&status=…`
  (`NdMatchClient.searchByListings`) for the mandate page of `3004`. A `listing-id` search ignores the mandate's
  live-only rule (server KDoc, #738). It must answer `6004` for the busy agent.
- **Card titles on *Mes mandats*.** The customer search the home sends now carries `2004` too
  (`HomeController.loadMandateCustomers`). Extend `MandateAccess.readCustomer`'s data, never the rule.
- **Image URLs.** A photo's `url` is absolute (`http://127.0.0.1:8090/demo/images/<file>`), built from the mock's own
  port constant and never from a request header. The variants and `socialUrl` point at the same file. Check what
  `ListingViews` reads (`variants`, `srcset`) and fill it so the card shows the picture, not its placeholder.

---

### Task 1: The photos and the other agent

**Files:**
- Create: `modules/ndopify-demo/src/main/resources/static/demo/images/` — 6 generated pictures (`logement-1.jpg` …
  `logement-6.jpg`, 3:2, ≤ 150 KB each). Draw them with a short script you write and run once, not commit (flat
  illustrations of rooms or façades, no text, no people). Never use a downloaded photo.
- Create: `.../demo/endpoint/DemoImageEndpoints.kt` — `GET /demo/images/{name}`, serving only those files with their
  content type, else `404`. Alternatively use Spring's static resources if `NotImplementedAdvice` and the filter allow
  it: pick one, and say why in the KDoc.
- Modify: `.../demo/security/DemoAuthenticationFilter.kt` — add `Regex("/demo/images/logement-[1-6]\\.jpg")` to
  `PUBLIC_GET_PATHS`, with the reason (the browser loads it without a token).
- Modify: `.../demo/world/Personas.kt` — nothing. The other agent is not a persona: he lives in `DemoListings` (Task 2).
- Test: `.../demo/endpoint/DemoImageEndpointsTest.kt`

- [ ] **Step 1: Write the failing tests**
  - `"AC3 - a demo photo is served without a token"`: `GET /demo/images/logement-1.jpg` → `200`, `image/jpeg`, a
    non-empty body.
  - `"AC7 - nothing else is served under the photo path"`: `GET /demo/images/../application.yml` and
    `/demo/images/logement-9.jpg` → `404` or `401`, never a file.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='DemoImageEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false` — FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the same command — PASS.
- [ ] **Step 5:** Commit: `feat(demo): serve the demo's listing photos`.

### Task 2: The listings in the world, and the listing routes

**Files:**
- Modify: `.../demo/world/DemoMandates.kt` — add customer `2004`, mandate `3004`, assignment `4004`, contract
  `ctr-3004` (as `ctr-3003`: `SIGNED`, 6 months, a commission, a small visit fee, `MANDATOR` and `AGENT` parties) and
  `3004`'s co-brokerage share (rate 50, the server's `base`/`amount` for its rent and commission, copied as
  constants as for `3002`). Add the other agent's mandates `3101`–`3105` (agent `1004`, `APPROVED`, LISTING/RENTAL,
  no contract, no customer). Update the class KDoc.
- Create: `.../demo/world/DemoListings.kt` (a `@Component`, built from `DemoWorld` and `DemoMandates`)
- Create: `.../demo/endpoint/ListingAccess.kt`, `.../demo/endpoint/ListingEndpoints.kt` (`/v1/listings`)
- Modify: `.../demo/endpoint/HomeSearchEndpoints.kt` — remove `GET /v1/listings` and `GET /v1/listings/stats`, and
  update its KDoc
- Modify: `.../demo/endpoint/AgentEndpoints.kt` — `GET /v1/agents/{id}` also answers `DemoListings.otherAgent`
- Test: `.../demo/world/DemoListingsTest.kt`, `.../demo/endpoint/ListingEndpointsTest.kt`, and
  `AgentEndpointsTest` (one new test)

**Interfaces:**
- `class DemoListings(world: DemoWorld, mandates: DemoMandates)`: `otherAgent: Agent`, `listings: List<Listing>`,
  `fun images(listingId: Long): List<ListingImage>`, `fun stats(listingId: Long): ListingStats`,
  `fun coBrokerage(listingId: Long): CoBrokerage`, `fun summary(listing: Listing): ListingSummary` (the same-named
  fields), and the matches (Task 3). The ids are constants on its companion.
- The listings: `5002` is the apartment for sale in Akwa (from `3002`'s criteria and price, with GPS outside Akwa).
  `5004` is an apartment for rent in Bonanjo (2 bedrooms, 240 000 XAF a month, `3004`'s terms). `5101`–`5105` are
  apartments for rent: two in Bonanjo, two in Akwa and one in Bonapriso, with 1 to 3 bedrooms and rents from 200 000
  to 320 000 XAF a month. Vary them so that `3003`'s "Pourquoi ce bien ?" lines vary (in or near the sector, in or over
  the budget, the bedrooms as asked or not). French titles and descriptions, visibly fictitious.
- `ListingStats`: `5004` 0 interested (its match is PROPOSED). The others are zero. #770 adds visits and offers.
- `GET /v1/listings` → `SearchListingResponse` (summaries and the filtered total), `GET /v1/listings/{id}` →
  `GetListingResponse`, `GET /v1/listings/{id}/images` (binds `SearchListingImageRequest`) →
  `SearchListingImageResponse`, oldest first, `GET /v1/listings/stats` → `SearchListingStatsResponse`,
  `GET /v1/listings/co-brokerage` → `SearchListingCoBrokerageResponse`, each with the access in the Global
  Constraints.

- [ ] **Step 1: Write the failing tests**
  - `DemoListingsTest` `"AC8 - the listings are synthetic and dated from the start"`: the other agent's name ends with
    "(démo)", e-mail `@demo.invalid`, phone `^\+23769900000[0-9]$`. Every `publishedAt` and `verifiedAt` is before
    `startedAt`. Every city and neighbourhood id is in `DemoLocations.all`. Every photo URL starts with
    `http://127.0.0.1:8090/demo/images/`.
  - `"AC8 - each listing is in a state the server produces"`: `5002` is DRAFT with the two codes and 2 photos, one
    REJECTED. Every PUBLISHED listing has 5 VERIFIED photos, a hero among them, a `url` and every section VERIFIED.
    Each listing's `mandateId` is a LISTING mandate of its agent, one listing per mandate.
  - `DemoMandatesTest` `"AC8 - the new rental is signed and nothing of #768 changed"`: `3004` is `APPROVED` with
    `ctr-3004` `SIGNED` and assignment `4004` `ACCEPTED`. `3001`–`3003`, `2001`–`2003`, `4001`–`4003` equal their
    #768 values (compare the fields the existing tests pin).
  - `ListingEndpointsTest` `"AC2 - the busy agent reads its listing to fix"`: as `busy-agent`, `GET /v1/listings/5002` →
    DRAFT, both codes. `/5002/images` → 2. `GET /v1/listings?mandate-id=3002&agent-id=1003&limit=1`
    (`NdListingClient.findIdByMandate`) → `5002`.
  - `"AC3 - the busy agent reads its published listing"`: `/5004` → PUBLISHED, its exact location present. `/5004/images`
    → 5. `/v1/listings/stats?listing-id=5004` → one record.
  - `"AC1 - Mes mandats reads the listings of the signed listing mandates"`: the query `NdListingClient.searchByMandates`
    sends for `3002` and `3004` → `5002` (DRAFT) and `5004` (PUBLISHED).
  - `"AC6 - another agent's listing, read by the busy agent"`: `/5101` → PUBLISHED, `latitude`, `longitude`,
    `accessDirections` null. `/5101/images` → 5 VERIFIED. `/v1/listings/co-brokerage?listing-id=5101` → rate and
    estimate. `GET /v1/agents/1004` → "Jean Collègue (démo)".
  - `"AC7 - nobody else reads the draft"`: as `new-agent`, `/5002` and `/5002/images` → `404 LISTING_NOT_FOUND`.
    `?agent-id=1003&status=DRAFT` → only PUBLISHED listings. `?mandate-id=3002&agent-id=1003` → empty. `/5004` →
    PUBLISHED without exact location, and its images VERIFIED only. `/v1/listings/stats?listing-id=5004` →
    `403 HTTP_ACCESS_DENIED`. `/9` → `404`. `co-brokerage` without an id → `400 HTTP_MISSING_PARAMETER`, with an
    unknown id → `404`. Without a token → `401`.
  - `"AC7 - the empty personas own no listing"`: as `new-agent` and `rejected-agent`, `?agent-id=<own id>` and the
    `searchByAgent` query for their own id → `SearchListingResponse()`.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='DemoListingsTest,DemoMandatesTest,ListingEndpointsTest,AgentEndpointsTest,HomeSearchEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false` — FAIL.
- [ ] **Step 3:** Implement. `ListingAccess` throws the module's `NotFoundException`, `AccessDeniedException` and
  `BadRequestException`. Add no new advice.
- [ ] **Step 4:** Run the same command — PASS.
- [ ] **Step 5:** Commit: `feat(demo): serve the busy agent's listings`.

### Task 3: The matches of the rental search, and their actions

**Files:**
- Modify: `.../demo/world/DemoListings.kt` — add `matches: List<Match>` (`6001`–`6006`, Global Constraints)
- Create: `.../demo/endpoint/MatchEndpoints.kt` (`/v1/matches`)
- Modify: `.../demo/endpoint/HomeSearchEndpoints.kt` — remove `GET /v1/matches`
- Modify: `.../demo/endpoint/MandateEndpoints.kt` — `stats` counts `3003`'s matches as the server does
- Test: `.../demo/world/DemoListingsTest.kt`, `.../demo/endpoint/MatchEndpointsTest.kt`, `MandateEndpointsTest`

**Interfaces:**
- Each match: its `mandateId` `3003`, `agentId` `1003` (the search's agent, per the DTO comment), `listingId`,
  `listingPrice` = its listing's price, a `score` and partial scores consistent with its listing and `3003`'s criteria
  (in the sector: `neighborhoodScore` 1.0; Akwa/Bonapriso: a partial one and a `distanceKm`; over budget: a
  `priceScore` under 1). Read `Matcher` in the server for what each score means, and set values that it could have
  produced. Do not port its formula.
  - `proposedAt` on PROPOSED, ACCEPTED, REJECTED, EXPIRED. `answeredAt` on ACCEPTED and REJECTED. The EXPIRED one was
    proposed longer ago than the server's answer window: read its expiry policy and stay well past it.
- `GET /v1/matches` binds `SearchMatchRequest` → `SearchMatchResponse`. `GET /v1/matches/{id}` → `GetMatchResponse`.
  `POST /v1/matches/{id}/propose`, `/resend` and `/dismiss` → empty `200`, nothing changes.

- [ ] **Step 1: Write the failing tests**
  - `DemoListingsTest` `"AC4 - one match per stage, each on a published listing"`: the statuses are exactly
    ACCEPTED, ACTIVE, SHORTLISTED, PROPOSED, EXPIRED and REJECTED. Every listing is PUBLISHED. Only `6004` is
    `coBrokerage = false`, and it is on the busy agent's `5004`. `"AC8 - the match dates are before the start"`.
  - `MatchEndpointsTest` `"AC4 - the search's matches"`: as `busy-agent`, the query the mandate page sends
    (`NdMatchClient.search` with `MatchRules.SEARCHED`, copied from Partner Central with the client named in a comment)
    → all six, best score first. With no `status` → ACTIVE only (`6002`).
  - `"AC3 - the published listing's proposals"`: the `searchByListings` query for `5004` with `MatchRules.SENT` →
    `6004`.
  - `"AC5 - the actions answer success and change nothing"`: `POST /v1/matches/6002/propose`, `/6004/resend`,
    `/6002/dismiss` → `200`. The search still answers the same six with the same statuses.
  - `"AC7 - only the search's agent reads or acts on its matches"`: as `new-agent`, `?mandate-id=3003` → `403
    MANDATE_ACCESS_DENIED`. `?listing-id=5004` → `403 HTTP_ACCESS_DENIED`. `?listing-id=5002` → `404
    LISTING_NOT_FOUND`. `GET /v1/matches/6001` and `POST /6002/propose` → `403`. No `mandate-id` nor `listing-id` →
    `400 HTTP_MISSING_PARAMETER`. `GET /v1/matches/9` → `404`. `POST /v1/matches/6002/shortlist` → `501`.
  - `MandateEndpointsTest` `"AC1 - the search's activity"`: `GET /v1/mandates/stats?mandate-id=3003` →
    `interested == 1` and `properties` as the server's `MATCHED_STATUSES` count gives.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='DemoListingsTest,MatchEndpointsTest,MandateEndpointsTest,HomeSearchEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false` — FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the same command — PASS.
- [ ] **Step 5:** Commit: `feat(demo): serve the busy agent's matches`.

### Task 4: The customer and the mandate reads of the new rental

**Files:**
- Modify: `.../demo/endpoint/MandateAccess.kt` — nothing in the rules. Check that `3004`, `ctr-3004`, `4004` and
  `2004` pass through the existing checks.
- Test: `MandateEndpointsTest`, `CustomerEndpointsTest`, `ContractEndpointsTest` (one new test each)

- [ ] **Step 1: Write the failing tests**
  - `MandateEndpointsTest` `"AC1 - Mes mandats holds the three approved mandates"`: the query `NdMandateClient.active`
    sends for `1003` → `3002`, `3003`, `3004`. As `new-agent`, `GET /v1/mandates/3004` → `403`.
  - `CustomerEndpointsTest` `"AC1 - Mes mandats titles the new rental's card"`: the `NdCustomerClient.search` query
    for `2002`, `2003`, `2004` → all three. `"AC7 - the other agent's mandates have no readable customer"`.
  - `ContractEndpointsTest` `"AC3 - the new rental's signed contract"`: `ctr-3004` → `SIGNED`, 6 months.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='MandateEndpointsTest,CustomerEndpointsTest,ContractEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false` — FAIL where the data is missing (Task 2 adds it), then PASS.
- [ ] **Step 3:** Commit: `test(demo): pin the new rental's mandate reads`.

### Task 5: Every read of the pages answers

**Files:**
- Modify: `.../demo/endpoint/MandatePageReadsTest.kt`
- Create: `.../demo/endpoint/ListingPageReadsTest.kt`

- [ ] **Step 1: Write the tests.** Copy each query string from its Partner Central client, and name the client
  method in a comment beside it.
  - `MandatePageReadsTest` `"AC6 - every read of the listing and search mandates' pages answers"`: as `busy-agent`,
    for `3002`, `3003` and `3004`, replay the reads `MandateController.render` makes for an `APPROVED` mandate (the
    existing list, plus `findIdByMandate`, `get` of the listing, `images`, `stats` of a PUBLISHED listing,
    `searchByListings` for *Propositions*, `searchOwnByIds` + `searchByIds` of the match listings, `coBrokerage` of
    the co-brokerage match listings, and `GET /v1/agents/1004`). None answers `501`. Update #768's assertions that
    expected these reads to be empty (Global Constraints, *Add, never change*).
  - The Espace agent's test: every query `HomeController.show` sends for `1003` (`searchByMandates`, `stats` of the
    PUBLISHED listings, `mandateClient.stats`) → none `501`.
  - `ListingPageReadsTest` `"AC2 - every read of the listing to fix's pages answers"`: the reads
    `ListingController.show`, `ListingSectionController.show` (each section slug) and `ListingPhotoController.show` make
    for `5002` → none `501`. `"AC3 - … of the published listing"` for `5004`. `"AC6 - … of another agent's listing"`
    for `5101` with `?match=6001` (`PublishedListingAccess`'s reads included) → none `501`.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='MandatePageReadsTest,ListingPageReadsTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Fix any `501` by serving the read in its controller, never by loosening the test.
- [ ] **Step 3:** Commit: `test(demo): replay the listing and match pages' reads`.

### Task 6: The start script, the README, and a run in the browser

**Files:**
- Modify: `modules/ndopify-demo/README.md` — the `busy-agent` row becomes "A verified agent with an offer to answer,
  three signed mandates, a listing to fix, a published listing and a search with matches at every stage; the
  sales-demo persona". Add a line saying the photos under `src/main/resources/static/demo/images/` are generated and
  show no real property. Use a targeted edit, so the badge lines stay.
- Modify: `modules/ndopify-demo/demo.sh` — nothing unless its header comment lists states.
- Modify: `modules/ndopify-demo/AGENTS.md` — only as the Global Constraints say.

- [ ] **Step 1:** Run `mvn -pl modules/ndopify-demo -am verify`: ktlint, every test (`ServerRouteParityTest` and
  `DemoIsolationTest` included), and the coverage gate — PASS.
- [ ] **Step 2:** Run `modules/ndopify-demo/demo.sh partner-central` and open the `busy-agent` link. Walk through
  *Mes mandats*, mandates `3002`, `3003` and `3004`, the three listing pages, the checklist pages of `5002`, and
  propose, resend and dismiss a match. The terminal must show no `not-implemented` line except for the writes the
  Global Constraints leave at `501`. Check that the photos show. This is the developer's own check, not QA (PRD-005
  §9 #12). Fix what it shows before the PR.
- [ ] **Step 3:** Commit: `docs(demo): describe the busy agent's listings and matches`.

---

## QA

The demo is never deployed: these checks run on a local checkout, on the story's branch before the merge (PRD-005
§9 #12) or on `main` after it, with `modules/ndopify-demo/demo.sh partner-central`. Every script starts the demo
itself, so a restart resets the world and no script depends on another's run.

```yaml
- ac: AC1
  type: manual
  title: Mes mandats shows the three signed mandates with their listing and match lines
  as: the busy-agent persona
  start: "web: http://localhost:8081/, signed in as busy-agent through a fresh demo.sh run"
  steps:
    - Scroll to "Mes mandats"
  expect:
    - "Mes mandats" shows three mandates, an apartment for sale in Akwa, an apartment to rent in Bonanjo for its owner, and a rental search in Bonanjo
    - The sale's card shows its listing as a draft ("Brouillon")
    - The rental's card shows its listing as published, with its activity line if any
    - The search's card shows one interested client
    - Each card's title names its customer, ending in "(démo)"
    - The script's terminal shows no "not-implemented" line

- ac: AC2
  type: manual
  title: The sale's listing reads "À corriger" with the verification's two reasons
  as: the busy-agent persona
  start: "web: http://localhost:8081/mandates/3002, signed in as busy-agent through a fresh demo.sh run"
  steps:
    - Open the listing from the mandate page
    - Open the photos page, then one section that is done, from the listing's checklist
  expect:
    - The listing reads "À corriger"
    - It names two reasons, not enough accepted photos and a GPS position outside the neighbourhood
    - The checklist shows the GPS and photos sections still to do and the others done
    - The photos page shows two photos, one of them refused with its reason
    - No page shows an error, and the script's terminal shows no "not-implemented" line
  note: Saving a section, sending the listing or adding a photo is not in this story and shows Partner Central's error message (story, Q5).

- ac: AC3
  type: manual
  title: The rental's listing is published, with its photos and one proposal sent
  as: the busy-agent persona
  start: "web: http://localhost:8081/mandates/3004, signed in as busy-agent through a fresh demo.sh run"
  steps:
    - Read the mandate page
    - Open the listing from its card
  expect:
    - The mandate page shows the listing card with a photo, not a placeholder
    - Under "Propositions", one client is listed, sent and not yet answered
    - The listing page reads "Publiée", with its title, its rent in the tenant's format ending in "FCFA", and five photos
    - The script's terminal shows no "not-implemented" line

- ac: AC4
  type: manual
  title: The rental search shows a match at every stage
  as: the busy-agent persona
  start: "web: http://localhost:8081/mandates/3003, signed in as busy-agent through a fresh demo.sh run"
  steps:
    - Scroll to "Suivi des correspondances"
  expect:
    - Five cards are shown, tagged "Intéressé", "Nouveau", "Retenu", "En attente" and "Expirée"
    - Each card has a score, "Pourquoi ce bien ?" lines, a rent in the tenant's format and a photo
    - The section's outcomes line reads "1 refusé · 1 sans réponse"
    - The "En attente" card is the busy agent's own listing; the four others name "Jean Collègue (démo)" and show a co-brokerage share
    - The script's terminal shows no "not-implemented" line

- ac: AC5
  type: manual
  title: Sending, resending and setting aside a match answer as if they worked and change nothing
  as: the busy-agent persona
  start: "web: http://localhost:8081/mandates/3003, signed in as busy-agent through a fresh demo.sh run"
  steps:
    - On the "Nouveau" card, send it to the client
    - On the "En attente" card, resend it
    - On the "Nouveau" card, set it aside and confirm
    - Reload the page
  expect:
    - Each action shows its success message ("… envoyée …", "… renvoyée …", "… écartée …")
    - After the reload, the five cards are back in their first states
  note: Writes are not kept (PRD-005 §5.5). The e-mail to the customer and their answer are checked on TEST.

- ac: AC6
  type: manual
  title: Another agent's matched listing opens read-only and returns to the matches
  as: the busy-agent persona
  start: "web: http://localhost:8081/mandates/3003, signed in as busy-agent through a fresh demo.sh run"
  steps:
    - On the "Intéressé" card, open its listing
    - Use the page's back link
  expect:
    - The listing page is read-only, with five photos, "Jean Collègue (démo)"'s agent card and a co-brokerage line
    - It shows no exact address or GPS position
    - The back link reads "← Suivi des correspondances" and returns to mandate 3003's matches
    - The script's terminal shows no "not-implemented" line

- ac: AC7
  type: covered
  title: Each persona reads only the listings and matches the server would let it read
  note: The mock's own access rule, proven by the AC7 endpoint tests; Partner Central cannot change what the mock answers.

- ac: AC8
  type: covered
  title: The new entities are synthetic, fixed, dated from the start, and #767 and #768's are unchanged
  note: The world's construction, proven by the AC8 world tests; the photos' origin is stated in the README and checked in review.
```
